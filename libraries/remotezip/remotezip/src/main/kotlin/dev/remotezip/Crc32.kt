package dev.remotezip

import java.util.zip.CRC32

internal class Crc32 {
    private val crc = CRC32()

    fun update(b: ByteArray, off: Int, len: Int) = crc.update(b, off, len)

    /** Unsigned CRC-32 value (0..2^32-1). */
    val value: Long get() = crc.value
}
