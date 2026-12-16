package dev.remotezip

private const val EOCD_SIG = 0x06054b50L
private const val ZIP64_LOCATOR_SIG = 0x07064b50L
private const val ZIP64_EOCD_SIG = 0x06064b50L
private const val CEN_SIG = 0x02014b50L
private const val EOCD_SIZE = 22
private const val ZIP64_EOCD_SIZE = 56
private const val ZIP64_LOCATOR_SIZE = 20

/** Largest tail that can possibly hold the end records: max comment + EOCD + Zip64 locator. */
private const val MAX_EOCD_SEARCH = (EOCD_SIZE + 0xFFFF + ZIP64_LOCATOR_SIZE).toLong()

/** Upper bound for a local header: fixed part + maximal file name + maximal extra field. */
private const val MAX_LOCAL_HEADER = 30L + 0xFFFF + 0xFFFF

internal class ZipDirectory(val entries: List<ZipEntry>, val comment: String, val archiveSize: Long)

/**
 * Locates and parses the central directory using as few requests as possible:
 * one for the tail of the file (which usually already contains the whole directory),
 * plus one more when the directory is bigger than the tail.
 */
internal suspend fun readDirectory(fetcher: RangeFetcher, tailSize: Int, suffixRange: Boolean): ZipDirectory {
    var tail = fetchTail(fetcher, tailSize.toLong(), suffixRange)
    var eocd = findEocd(tail.bytes)
    if (eocd < 0 && tail.start > 0) { // long archive comment: retry with the maximal tail
        tail = fetchTail(fetcher, MAX_EOCD_SEARCH, suffixRange)
        eocd = findEocd(tail.bytes)
    }
    if (eocd < 0) throw CorruptZipException("End of central directory record not found: not a zip file")

    suspend fun bytesAt(first: Long, endExclusive: Long): ByteArray =
        if (tail.contains(first, endExclusive)) tail.slice(first, endExclusive)
        else fetcher.fetchBytes(ByteRange.Absolute(first, endExclusive - 1)).bytes

    val t = tail.bytes
    val eocdAbs = tail.start + eocd
    var cdSize = t.u32(eocd + 12)
    var cdOffset = t.u32(eocd + 16)
    var cdEnd = eocdAbs
    val commentLen = t.u16(eocd + 20)
    val comment = t.decodeToString(eocd + EOCD_SIZE, eocd + EOCD_SIZE + commentLen)

    if (eocd >= ZIP64_LOCATOR_SIZE && t.u32(eocd - ZIP64_LOCATOR_SIZE) == ZIP64_LOCATOR_SIG) {
        val locatorAbs = eocdAbs - ZIP64_LOCATOR_SIZE
        val declared = t.u64(eocd - ZIP64_LOCATOR_SIZE + 8)
        var record: ByteArray? = null
        var recordAbs = -1L
        // Usually the record sits right before the locator (also true when data is prepended to the zip).
        for (candidate in longArrayOf(locatorAbs - ZIP64_EOCD_SIZE, declared)) {
            if (candidate < 0 || candidate + ZIP64_EOCD_SIZE > locatorAbs) continue
            val r = bytesAt(candidate, candidate + ZIP64_EOCD_SIZE)
            if (r.u32(0) == ZIP64_EOCD_SIG) { record = r; recordAbs = candidate; break }
        }
        if (record == null) throw CorruptZipException("Zip64 end of central directory record not found")
        cdSize = record.u64(32)
        cdOffset = record.u64(40)
        cdEnd = recordAbs
    }

    val cdStart = cdEnd - cdSize
    val base = cdStart - cdOffset // non-zero when something was prepended to the zip (e.g. a self-extractor)
    if (cdStart < 0 || base < 0) throw CorruptZipException("Bad central directory offsets")
    if (cdSize > Int.MAX_VALUE) throw UnsupportedZipException("Central directory larger than 2 GiB")

    val entries = parseCentralDirectory(bytesAt(cdStart, cdStart + cdSize), base)
    assignRanges(entries, cdStart)
    return ZipDirectory(entries, comment, tail.end)
}

private suspend fun fetchTail(fetcher: RangeFetcher, size: Long, suffixRange: Boolean): Chunk {
    if (suffixRange) return fetcher.fetchBytes(ByteRange.Suffix(size))
    // Server can't do `bytes=-N`: learn the size with HEAD and ask for an absolute range instead.
    val total = fetcher.contentLength()
    if (total <= 0) throw CorruptZipException("The remote file is empty")
    return fetcher.fetchBytes(ByteRange.Absolute(maxOf(0L, total - size), total - 1))
}

private fun findEocd(b: ByteArray): Int {
    val lowest = maxOf(0, b.size - EOCD_SIZE - 0xFFFF)
    var i = b.size - EOCD_SIZE
    while (i >= lowest) {
        if (b.u32(i) == EOCD_SIG && i + EOCD_SIZE + b.u16(i + 20) <= b.size) return i
        i--
    }
    return -1
}

internal fun parseCentralDirectory(b: ByteArray, base: Long): List<ZipEntry> {
    val out = ArrayList<ZipEntry>()
    var p = 0
    while (p + 46 <= b.size) {
        if (b.u32(p) != CEN_SIG) throw CorruptZipException("Bad central directory header at offset $p")
        val flags = b.u16(p + 8)
        val method = b.u16(p + 10)
        val time = b.u16(p + 12)
        val date = b.u16(p + 14)
        val crc = b.u32(p + 16)
        var compressed = b.u32(p + 20)
        var size = b.u32(p + 24)
        val nameLen = b.u16(p + 28)
        val extraLen = b.u16(p + 30)
        val commentLen = b.u16(p + 32)
        val attrs = b.u32(p + 38)
        var offset = b.u32(p + 42)

        val nameStart = p + 46
        val extraStart = nameStart + nameLen
        val commentStart = extraStart + extraLen
        val next = commentStart + commentLen
        if (next > b.size) throw CorruptZipException("Truncated central directory entry at offset $p")

        // Zip64 extended information (id 0x0001): only the saturated fields are present, in this fixed order.
        var q = extraStart
        while (q + 4 <= commentStart) {
            val id = b.u16(q)
            val len = b.u16(q + 2)
            val end = q + 4 + len
            if (end > commentStart) break
            if (id == 1) {
                var d = q + 4
                fun take(): Long {
                    if (d + 8 > end) throw CorruptZipException("Truncated Zip64 extra field")
                    return b.u64(d).also { d += 8 }
                }
                if (size == 0xFFFFFFFFL) size = take()
                if (compressed == 0xFFFFFFFFL) compressed = take()
                if (offset == 0xFFFFFFFFL) offset = take()
            }
            q = end
        }

        out += ZipEntry(
            name = b.decodeToString(nameStart, extraStart),
            comment = b.decodeToString(commentStart, next),
            method = method,
            compressedSize = compressed,
            size = size,
            crc32 = crc,
            lastModified = DosDateTime.fromDos(date, time),
            externalAttributes = attrs,
            flags = flags,
            headerOffset = base + offset,
        )
        p = next
    }
    return out
}

/**
 * Like the original `remotezip`, each entry is fetched with a single request whose end is the start of the next
 * local header (or of the central directory). That covers the local header, the data and any data descriptor.
 * The end is additionally capped so a gap in the archive can't make us announce a needlessly huge range.
 */
private fun assignRanges(entries: List<ZipEntry>, cdStart: Long) {
    val starts = (entries.map { it.headerOffset } + cdStart).distinct().sorted()
    val nextStart = HashMap<Long, Long>()
    starts.zipWithNext { a, b -> nextStart[a] = b }
    for (e in entries) {
        val next = nextStart[e.headerOffset]
            ?: throw CorruptZipException("Entry '${e.name}' starts beyond the central directory")
        e.rangeEnd = minOf(next, e.headerOffset + MAX_LOCAL_HEADER + e.compressedSize)
    }
}
