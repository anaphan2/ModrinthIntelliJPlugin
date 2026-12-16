package dev.remotezip

/** MS-DOS style timestamp stored in zip headers (local time, no zone, 2 s resolution). */
data class DosDateTime(
    val year: Int, val month: Int, val day: Int,
    val hour: Int, val minute: Int, val second: Int,
) {
    override fun toString(): String =
        "${year.pad(4)}-${month.pad(2)}-${day.pad(2)}T${hour.pad(2)}:${minute.pad(2)}:${second.pad(2)}"

    private fun Int.pad(n: Int) = toString().padStart(n, '0')

    internal companion object {
        fun fromDos(date: Int, time: Int) = DosDateTime(
            year = 1980 + (date shr 9), month = (date shr 5) and 0xF, day = date and 0x1F,
            hour = time shr 11, minute = (time shr 5) and 0x3F, second = (time and 0x1F) * 2,
        )
    }
}

/** One member of the archive, as described by the central directory. Immutable and safe to share. */
class ZipEntry internal constructor(
    val name: String,
    val comment: String,
    /** Compression method id: [METHOD_STORED] or [METHOD_DEFLATED] are supported. */
    val method: Int,
    val compressedSize: Long,
    /** Uncompressed size in bytes. */
    val size: Long,
    /** CRC-32 of the uncompressed data (unsigned, 0..2^32-1). */
    val crc32: Long,
    val lastModified: DosDateTime,
    val externalAttributes: Long,
    internal val flags: Int,
    /** Absolute offset of the local header inside the remote file. */
    internal val headerOffset: Long,
) {
    /** Exclusive end of the byte range that surely contains this entry's local header + data. */
    internal var rangeEnd: Long = -1

    val isDirectory: Boolean get() = name.endsWith("/")
    val isEncrypted: Boolean get() = flags and 1 != 0

    override fun toString(): String = "ZipEntry($name, $size bytes, compressed=$compressedSize, method=$method)"

    companion object {
        const val METHOD_STORED = 0
        const val METHOD_DEFLATED = 8
    }
}
