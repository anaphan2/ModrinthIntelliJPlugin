package dev.remotezip

import io.ktor.client.*
import io.ktor.client.request.*
import io.ktor.client.statement.*
import io.ktor.http.*
import io.ktor.utils.io.*

internal sealed class ByteRange {
    abstract fun toHeader(): String

    /** The last [length] bytes of the resource (`bytes=-N`). */
    class Suffix(val length: Long) : ByteRange() {
        override fun toHeader() = "bytes=-$length"
    }

    /** Bytes [first]..[last], both inclusive. */
    class Absolute(val first: Long, val last: Long) : ByteRange() {
        override fun toHeader() = "bytes=$first-$last"
    }
}

/** What the server told us in `Content-Range`. */
internal class RangeInfo(val first: Long, val last: Long, val total: Long?) {
    val length: Long get() = last - first + 1
}

/** A contiguous slice of the remote file held in memory. */
internal class Chunk(val start: Long, val bytes: ByteArray) {
    val end: Long get() = start + bytes.size

    fun contains(first: Long, endExclusive: Long) = first >= start && endExclusive <= end

    fun slice(first: Long, endExclusive: Long): ByteArray =
        bytes.copyOfRange((first - start).toInt(), (endExclusive - start).toInt())
}

internal class RangeFetcher(
    private val client: HttpClient,
    private val url: String,
    private val customize: (HttpRequestBuilder) -> Unit,
) {
    suspend fun contentLength(): Long {
        val response = client.head(url) {
            header(HttpHeaders.AcceptEncoding, "identity")
            customize(this)
        }
        if (!response.status.isSuccess()) {
            throw RemoteIOException("HEAD $url failed: HTTP ${response.status.value}", response.status.value)
        }
        return response.headers[HttpHeaders.ContentLength]?.toLongOrNull()
            ?: throw RemoteZipException("Cannot get file size: Content-Length header missing")
    }

    /** Runs [block] on the (still streaming) body of a ranged GET. The connection is released afterwards. */
    suspend fun <T> fetch(range: ByteRange, block: suspend (ByteReadChannel, RangeInfo) -> T): T =
        client.prepareGet(url) {
            header(HttpHeaders.AcceptEncoding, "identity") // compressing a partial body would corrupt the zip
            customize(this)
            header(HttpHeaders.Range, range.toHeader())
        }.execute { response ->
            if (!response.status.isSuccess()) {
                throw RemoteIOException("GET $url (${range.toHeader()}) failed: HTTP ${response.status.value}", response.status.value)
            }
            val header = response.headers[HttpHeaders.ContentRange] ?: throw RangeNotSupportedException()
            val info = parseContentRange(header)
            if (range is ByteRange.Absolute && info.first != range.first) {
                throw RemoteIOException("Asked for ${range.toHeader()} but the server answered with '$header'")
            }
            block(response.bodyAsChannel(), info)
        }

    /** Fetches a range fully into memory, reading no more than the server announced. */
    suspend fun fetchBytes(range: ByteRange): Chunk = fetch(range) { channel, info ->
        if (info.length > Int.MAX_VALUE) throw UnsupportedZipException("Range of ${info.length} bytes is too large to buffer")
        Chunk(info.first, channel.readExactly(info.length.toInt()))
    }
}

/** Parses `bytes 0-1023/4096` (total may be `*`). */
internal fun parseContentRange(header: String): RangeInfo {
    fun bad(): Nothing = throw RemoteZipException("Malformed Content-Range returned by the server: $header")
    val spec = header.trim().removePrefix("bytes").trim()
    val slash = spec.indexOf('/')
    val range = if (slash >= 0) spec.substring(0, slash) else spec
    val dash = range.indexOf('-')
    if (dash <= 0) bad()
    val first = range.substring(0, dash).trim().toLongOrNull() ?: bad()
    val last = range.substring(dash + 1).trim().toLongOrNull() ?: bad()
    if (last < first) throw RemoteZipException("Invalid Content-Range returned by the server: $header")
    val total = if (slash >= 0) spec.substring(slash + 1).trim().toLongOrNull() else null
    return RangeInfo(first, last, total)
}
