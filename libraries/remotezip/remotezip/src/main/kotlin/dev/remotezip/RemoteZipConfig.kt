package dev.remotezip

import io.ktor.client.*
import io.ktor.client.request.*
import io.ktor.http.*
import kotlin.io.encoding.Base64

@DslMarker
annotation class RemoteZipDsl

/** Configuration DSL for [RemoteZip.open]. */
@RemoteZipDsl
class RemoteZipConfig internal constructor() {

    /**
     * Your own Ktor client (shared connection pool, proxies, timeouts, auth plugins...). It is *not* closed
     * when the archive is closed. If null, a client is created from the engine found on the classpath.
     */
    var client: HttpClient? = null

    /**
     * How many bytes to read from the end of the file on open. The central directory usually fits in there,
     * which keeps opening an archive down to a single request. Default 64 KiB.
     */
    var initialBufferSize: Int = 64 * 1024
        set(value) { field = value.coerceAtLeast(22) }

    /** Set to false for servers that reject `Range: bytes=-N`; a HEAD request is then used to learn the size. */
    var supportsSuffixRange: Boolean = true

    /** Verify CRC-32 and size of every entry that is read. */
    var verifyChecksums: Boolean = true

    private val customizers = mutableListOf<(HttpRequestBuilder) -> Unit>()
    private var clientSetup: (HttpClientConfig<*>.() -> Unit)? = null

    /** Adds a header to every request. */
    fun header(name: String, value: String) {
        customizers += { it.header(name, value) }
    }

    /** Adds several headers to every request. */
    fun headers(block: HeadersBuilder.() -> Unit) {
        customizers += { it.headers.block() }
    }

    fun bearerAuth(token: String) = header(HttpHeaders.Authorization, "Bearer $token")

    fun basicAuth(user: String, password: String) =
        header(HttpHeaders.Authorization, "Basic " + Base64.encode("$user:$password".encodeToByteArray()))

    /** Arbitrary customization of every request (query parameters, cookies, attributes...). */
    fun request(block: HttpRequestBuilder.() -> Unit) {
        customizers += { it.block() }
    }

    /** Configures the Ktor client that will be created for you. Mutually exclusive with [client]. */
    fun http(block: HttpClientConfig<*>.() -> Unit) {
        clientSetup = block
    }

    internal fun createClient(): Pair<HttpClient, Boolean> {
        val given = client
        val setup = clientSetup
        require(given == null || setup == null) { "Use either `client = ...` or `http { ... }`, not both" }
        return if (given != null) given to false
        else HttpClient { setup?.invoke(this) } to true
    }

    internal fun requestCustomizer(): (HttpRequestBuilder) -> Unit {
        val all = customizers.toList()
        return { req -> all.forEach { it(req) } }
    }
}
