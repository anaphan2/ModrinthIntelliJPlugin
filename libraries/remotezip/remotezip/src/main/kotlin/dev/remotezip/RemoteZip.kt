package dev.remotezip

import io.ktor.client.*
import io.ktor.utils.io.readAvailable
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

/**
 * A zip archive living behind an HTTP(S) URL. Only the parts you actually read are downloaded, using
 * HTTP `Range` requests (the server must support them).
 *
 * ```
 * RemoteZip.open("https://example.com/big.zip") {
 *     bearerAuth(token)
 * }.use { zip ->
 *     zip.entries.forEach { println("${it.name}  ${it.size}") }
 *     val bytes = zip.read("docs/readme.txt")
 * }
 * ```
 *
 * Instances are immutable after [open]; every read is an independent request, so reading several entries
 * concurrently from different coroutines is safe.
 */
class RemoteZip private constructor(
    val url: String,
    private val fetcher: RangeFetcher,
    private val client: HttpClient,
    private val ownsClient: Boolean,
    private val verifyChecksums: Boolean,
    directory: ZipDirectory,
) : AutoCloseable {

    /** All entries in central directory order. */
    val entries: List<ZipEntry> = directory.entries

    /** The archive comment (empty if none). */
    val comment: String = directory.comment

    /** Total size of the remote file in bytes. */
    val archiveSize: Long = directory.archiveSize

    private val byName: Map<String, ZipEntry> = entries.associateBy { it.name }

    val names: List<String> get() = entries.map { it.name }

    /** Entry lookup by exact name, or null. */
    operator fun get(name: String): ZipEntry? = byName[name]

    operator fun contains(name: String): Boolean = name in byName

    /** Entry lookup by exact name, or [EntryNotFoundException]. */
    fun entry(name: String): ZipEntry = byName[name] ?: throw EntryNotFoundException(name)

    // ------------------------------------------------------------------ reading

    /** Downloads and decompresses an entry into memory. */
    suspend fun read(entry: ZipEntry): ByteArray {
        if (entry.size > Int.MAX_VALUE) {
            throw UnsupportedZipException("'${entry.name}' is ${entry.size} bytes; use stream() for entries over 2 GiB")
        }
        val out = ByteArray(entry.size.toInt())
        var pos = 0
        readInto(entry) { buf, off, len ->
            if (pos + len > out.size) throw CorruptZipException("'${entry.name}' is larger than its header claims")
            buf.copyInto(out, pos, off, off + len)
            pos += len
        }
        return out
    }

    suspend fun read(name: String): ByteArray = read(entry(name))

    /** Convenience: [read] decoded as UTF-8. */
    suspend fun readText(entry: ZipEntry): String = read(entry).decodeToString()

    suspend fun readText(name: String): String = readText(entry(name))

    /**
     * Streams an entry as a cold [Flow] of chunks (up to 32 KiB each), without ever holding the whole entry in
     * memory. The HTTP request starts on collection and is released when the flow completes or is cancelled.
     * Checksums are verified at the end, so a failure surfaces as an exception after the last chunk.
     */
    fun stream(entry: ZipEntry): Flow<ByteArray> = flow {
        readInto(entry) { buf, off, len -> emit(buf.copyOfRange(off, off + len)) }
    }

    fun stream(name: String): Flow<ByteArray> = flow { emitAll(stream(entry(name))) }

    /**
     * Reads many entries with at most [concurrency] requests in flight. [action] is invoked concurrently,
     * once per non-directory entry, in no particular order.
     */
    suspend fun readEach(
        entries: Iterable<ZipEntry> = this.entries,
        concurrency: Int = 4,
        action: suspend (entry: ZipEntry, data: ByteArray) -> Unit,
    ) {
        require(concurrency > 0) { "concurrency must be positive" }
        val gate = Semaphore(concurrency)
        coroutineScope {
            for (e in entries) {
                if (e.isDirectory) continue
                launch { gate.withPermit { action(e, read(e)) } }
            }
        }
    }

    override fun close() {
        if (ownsClient) client.close()
    }

    // ------------------------------------------------------------------ internals

    private suspend fun readInto(entry: ZipEntry, out: ChunkSink) {
        if (entry.isEncrypted) throw UnsupportedZipException("'${entry.name}' is encrypted")
        if (entry.method != ZipEntry.METHOD_STORED && entry.method != ZipEntry.METHOD_DEFLATED) {
            throw UnsupportedZipException("'${entry.name}' uses unsupported compression method ${entry.method}")
        }
        if (entry.size == 0L) return // directories and empty files: nothing to download

        fetcher.fetch(ByteRange.Absolute(entry.headerOffset, entry.rangeEnd - 1)) { channel, _ ->
            val header = channel.readExactly(30)
            if (header.u32(0) != 0x04034b50L) throw CorruptZipException("Bad local file header for '${entry.name}'")
            channel.skipExactly((header.u16(26) + header.u16(28)).toLong())

            val crc = if (verifyChecksums) Crc32() else null
            var produced = 0L
            val sink: ChunkSink = { buf, off, len ->
                crc?.update(buf, off, len)
                produced += len
                out(buf, off, len)
            }

            if (entry.method == ZipEntry.METHOD_STORED) {
                val scratch = ByteArray(16 * 1024)
                var left = entry.compressedSize
                while (left > 0) {
                    val n = channel.readAvailable(scratch, 0, minOf(left, scratch.size.toLong()).toInt())
                    if (n < 0) throw RemoteIOException("The server closed the connection before the announced range was complete")
                    sink(scratch, 0, n)
                    left -= n
                }
            } else {
                StreamingInflater(channel, entry.compressedSize, sink).run()
            }

            if (produced != entry.size) {
                throw CorruptZipException("'${entry.name}' decompressed to $produced bytes, expected ${entry.size}")
            }
            if (crc != null && crc.value != entry.crc32) throw ChecksumException(entry.name, entry.crc32, crc.value)
            Unit
        }
    }

    companion object {
        /**
         * Opens the archive at [url]: reads the end of the file and parses the central directory.
         * Close the result (or use [use]) to release the HTTP client if the library created it.
         */
        suspend fun open(url: String, configure: RemoteZipConfig.() -> Unit = {}): RemoteZip {
            val config = RemoteZipConfig().apply(configure)
            val [client, owns] = config.createClient()
            try {
                val fetcher = RangeFetcher(client, url, config.requestCustomizer())
                val directory = readDirectory(fetcher, config.initialBufferSize, config.supportsSuffixRange)
                return RemoteZip(url, fetcher, client, owns, config.verifyChecksums, directory)
            } catch (t: Throwable) {
                if (owns) client.close()
                throw t
            }
        }
    }
}

/** Opens [url], runs [block] and always closes the archive. */
suspend fun <R> withRemoteZip(
    url: String,
    configure: RemoteZipConfig.() -> Unit = {},
    block: suspend RemoteZip.() -> R,
): R {
    return RemoteZip.open(url, configure).use { zip ->
        zip.block()
    }
}
