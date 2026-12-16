package dev.remotezip

import io.ktor.utils.io.*
import java.util.zip.DataFormatException
import java.util.zip.Inflater

internal typealias ChunkSink = suspend (buffer: ByteArray, offset: Int, length: Int) -> Unit

/**
 * Streams raw DEFLATE data (RFC 1951) from [channel] through `java.util.zip.Inflater`.
 *
 * At most [remaining] compressed bytes are read from the channel; decompressed output is handed to [sink]
 * in chunks of up to 32 KiB. The sink receives a view of a reused buffer: copy what you keep.
 */
internal class StreamingInflater(
    private val channel: ByteReadChannel,
    private var remaining: Long,
    private val sink: ChunkSink,
) {
    suspend fun run() {
        val inflater = Inflater(true) // true = raw deflate, no zlib header
        try {
            val input = ByteArray(16 * 1024)
            val output = ByteArray(32 * 1024)
            var fedDummyByte = false

            while (!inflater.finished()) {
                if (inflater.needsInput()) {
                    if (remaining > 0) {
                        val n = channel.readAvailable(input, 0, minOf(input.size.toLong(), remaining).toInt())
                        if (n < 0) throw RemoteIOException("The server closed the connection before the announced range was complete")
                        remaining -= n
                        inflater.setInput(input, 0, n)
                    } else if (!fedDummyByte) {
                        // Documented requirement of Inflater(nowrap = true): one extra byte after the real input.
                        fedDummyByte = true
                        inflater.setInput(ByteArray(1))
                    } else {
                        throw CorruptZipException("Unexpected end of compressed data")
                    }
                }
                val produced = try {
                    inflater.inflate(output)
                } catch (e: DataFormatException) {
                    throw CorruptZipException("Invalid compressed data: ${e.message}")
                }
                if (produced > 0) {
                    sink(output, 0, produced)
                } else if (inflater.needsDictionary()) {
                    throw UnsupportedZipException("Compressed data requires a preset dictionary")
                }
            }
        } finally {
            inflater.end()
        }
    }
}
