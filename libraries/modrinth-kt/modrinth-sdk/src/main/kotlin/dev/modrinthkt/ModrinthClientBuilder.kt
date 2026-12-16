package dev.modrinthkt

import io.ktor.client.engine.HttpClientEngine
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/** The Modrinth deployments an SDK client can talk to. */
enum class Server(val host: String) {
    /** `https://api.modrinth.com` */
    PRODUCTION("https://api.modrinth.com"),

    /** `https://staging-api.modrinth.com` – safe place to experiment with write operations. */
    STAGING("https://staging-api.modrinth.com"),
}

/** Immutable, validated client settings produced by [ModrinthClientBuilder]. */
internal data class ModrinthConfig(
    val host: String,
    val userAgent: String,
    val token: String?,
    val requestTimeout: Duration,
    val connectTimeout: Duration,
    val maxRetries: Int,
    val maxRateLimitWait: Duration,
    val engine: HttpClientEngine?,
) {
    /** Root of API v2. */
    val baseUrl: String get() = "$host/v2"
}

/**
 * Configuration DSL for [ModrinthClient].
 *
 * ```kotlin
 * val client = ModrinthClient {
 *     userAgent = "alice/my-launcher/1.0.0 (alice@example.com)"
 *     token = System.getenv("MODRINTH_TOKEN")
 *     server = Server.PRODUCTION
 *     maxRetries = 3
 * }
 * ```
 */
@ModrinthDsl
class ModrinthClientBuilder internal constructor() {
    /**
     * **Required.** Modrinth blocks anonymous or library-only user agents, so identify your
     * application, ideally as `github_user/project/version (contact)`.
     */
    var userAgent: String? = null

    /** Personal access token (`mrp_...`) or OAuth token; only needed for private or write operations. */
    var token: String? = null

    /** Which Modrinth deployment to use. Defaults to [Server.PRODUCTION]. */
    var server: Server = Server.PRODUCTION

    /** Overrides [server] with an arbitrary scheme + host, e.g. a local test server. No trailing slash, no `/v2`. */
    var customHost: String? = null

    /** Maximum time a whole request may take. */
    var requestTimeout: Duration = 30.seconds

    /** Maximum time to establish a connection. */
    var connectTimeout: Duration = 10.seconds

    /**
     * How often a failed request is retried. Applies to HTTP 429 (all methods) and to network errors and
     * HTTP 502/503/504 (idempotent methods `GET` and `DELETE` only). Set to `0` to disable retries.
     */
    var maxRetries: Int = 2

    /**
     * Longest time the client will sleep to honour a rate limit. If the server asks for more,
     * [dev.modrinthkt.error.ModrinthApiException.RateLimited] is thrown instead.
     */
    var maxRateLimitWait: Duration = 60.seconds

    /** Replaces the default CIO engine, e.g. with a `MockEngine` in tests. */
    var engine: HttpClientEngine? = null

    internal fun build(): ModrinthConfig {
        val agent = userAgent?.trim().orEmpty()
        require(agent.isNotEmpty()) {
            "ModrinthClient requires a user agent, e.g. userAgent = \"github_user/project/1.0.0 (contact@example.com)\". " +
                "Modrinth blocks clients that only identify their HTTP library."
        }
        require(maxRetries >= 0) { "maxRetries must be >= 0" }
        require(requestTimeout.isPositive() && connectTimeout.isPositive()) { "timeouts must be positive" }
        val host = (customHost ?: server.host).trimEnd('/')
        return ModrinthConfig(
            host = host,
            userAgent = agent,
            token = token?.trim()?.takeIf { it.isNotEmpty() },
            requestTimeout = requestTimeout,
            connectTimeout = connectTimeout,
            maxRetries = maxRetries,
            maxRateLimitWait = maxRateLimitWait,
            engine = engine,
        )
    }
}
