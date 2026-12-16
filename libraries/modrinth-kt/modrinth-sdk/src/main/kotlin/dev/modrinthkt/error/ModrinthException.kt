package dev.modrinthkt.error

import dev.modrinthkt.model.RateLimit
import kotlin.time.Duration

/** Base type of everything this SDK throws on purpose. */
open class ModrinthException(message: String, cause: Throwable? = null) : RuntimeException(message, cause)

/** The request never produced an HTTP response (DNS failure, connection reset, timeout, ...). */
class ModrinthNetworkException(message: String, cause: Throwable?) : ModrinthException(message, cause)

/** The server answered successfully, but the body could not be decoded into the expected model. */
class ModrinthDecodingException(message: String, cause: Throwable?) : ModrinthException(message, cause)

/**
 * The server answered with a non-2xx status code. Use a `when` over the subclasses for
 * exhaustive handling:
 *
 * ```kotlin
 * try { client.projects.get("nope") }
 * catch (e: ModrinthApiException) {
 *     when (e) {
 *         is ModrinthApiException.NotFound -> println("missing")
 *         is ModrinthApiException.RateLimited -> delay(e.retryAfter ?: 5.seconds)
 *         else -> throw e
 *     }
 * }
 * ```
 */
sealed class ModrinthApiException(
    /** HTTP status code. */
    val status: Int,
    /** The `error` field of Modrinth's JSON error body, when present. */
    val error: String?,
    /** The `description` field of Modrinth's JSON error body, when present. */
    val description: String?,
    /** Raw response body. */
    val body: String,
    /** Rate-limit headers of the failing response, when present. */
    val rateLimit: RateLimit?,
) : ModrinthException(buildMessage(status, error, description, body)) {

    /** 400 – the request was malformed or failed validation. */
    class BadRequest(error: String?, description: String?, body: String, rateLimit: RateLimit?) :
        ModrinthApiException(400, error, description, body, rateLimit)

    /** 401 – missing/invalid token or the token lacks the required scope. */
    class Unauthorized(error: String?, description: String?, body: String, rateLimit: RateLimit?) :
        ModrinthApiException(401, error, description, body, rateLimit)

    /** 403 – authenticated, but not allowed. */
    class Forbidden(error: String?, description: String?, body: String, rateLimit: RateLimit?) :
        ModrinthApiException(403, error, description, body, rateLimit)

    /** 404 – the resource does not exist (or is private to you). */
    class NotFound(error: String?, description: String?, body: String, rateLimit: RateLimit?) :
        ModrinthApiException(404, error, description, body, rateLimit)

    /** 410 – this API version has been retired; the SDK must be updated. */
    class Gone(error: String?, description: String?, body: String, rateLimit: RateLimit?) :
        ModrinthApiException(410, error, description, body, rateLimit)

    /** 429 – rate limit exceeded and automatic waiting was not possible. */
    class RateLimited(
        error: String?,
        description: String?,
        body: String,
        rateLimit: RateLimit?,
        /** How long the server asked us to wait, when known. */
        val retryAfter: Duration?,
    ) : ModrinthApiException(429, error, description, body, rateLimit)

    /** 5xx – Modrinth failed to process the request. */
    class ServerError(status: Int, error: String?, description: String?, body: String, rateLimit: RateLimit?) :
        ModrinthApiException(status, error, description, body, rateLimit)

    /** Any other non-2xx status. */
    class Other(status: Int, error: String?, description: String?, body: String, rateLimit: RateLimit?) :
        ModrinthApiException(status, error, description, body, rateLimit)

    private companion object {
        fun buildMessage(status: Int, error: String?, description: String?, body: String): String = buildString {
            append("Modrinth API responded with HTTP ").append(status)
            if (error != null) append(" (").append(error).append(')')
            when {
                description != null -> append(": ").append(description)
                body.isNotBlank() -> append(": ").append(body.take(300))
            }
        }
    }
}
