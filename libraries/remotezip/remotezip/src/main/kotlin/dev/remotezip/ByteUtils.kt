package dev.remotezip

import io.ktor.utils.io.*

internal fun ByteArray.u8(i: Int): Int = this[i].toInt() and 0xFF
internal fun ByteArray.u16(i: Int): Int = u8(i) or (u8(i + 1) shl 8)
internal fun ByteArray.u32(i: Int): Long = u16(i).toLong() or (u16(i + 2).toLong() shl 16)
internal fun ByteArray.u64(i: Int): Long {
    val v = u32(i) or (u32(i + 4) shl 32)
    if (v < 0) throw CorruptZipException("64-bit value out of supported range")
    return v
}

/** Reads exactly [n] bytes or fails. */
internal suspend fun ByteReadChannel.readExactly(n: Int): ByteArray {
    val out = ByteArray(n)
    var off = 0
    while (off < n) {
        val r = readAvailable(out, off, n - off)
        if (r < 0) throw RemoteIOException("The server closed the connection before the announced range was complete")
        off += r
    }
    return out
}

/** Discards exactly [n] bytes or fails. */
internal suspend fun ByteReadChannel.skipExactly(n: Long) {
    if (n <= 0) return
    val scratch = ByteArray(minOf(n, 8192L).toInt())
    var left = n
    while (left > 0) {
        val r = readAvailable(scratch, 0, minOf(left, scratch.size.toLong()).toInt())
        if (r < 0) throw RemoteIOException("The server closed the connection before the announced range was complete")
        left -= r
    }
}
