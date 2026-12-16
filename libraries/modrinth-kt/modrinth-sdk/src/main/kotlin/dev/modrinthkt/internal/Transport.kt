package dev.modrinthkt.internal

import dev.modrinthkt.ModrinthConfig
import dev.modrinthkt.error.ModrinthApiException
import dev.modrinthkt.error.ModrinthDecodingException
import dev.modrinthkt.error.ModrinthNetworkException
import dev.modrinthkt.model.RateLimit
import io.ktor.client.HttpClient
import io.ktor.client.engine.cio.CIO
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.forms.MultiPartFormDataContent
import io.ktor.client.request.forms.formData
import io.ktor.client.request.header
import io.ktor.client.request.request
import io.ktor.client.request.setBody
import io.ktor.client.request.url
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.Headers
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.URLBuilder
import io.ktor.http.appendPathSegments
import io.ktor.http.contentType
import kotlinx.coroutines.delay
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.serializer
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

/** Raw, already-read HTTP response. */
internal class ApiResponse(
    val status: Int,
    val body: String,
    val rateLimit: RateLimit?,
    val retryAfter: Duration?,
)

/**
 * The only class that talks to Ktor. It builds requests, attaches authentication and the user agent,
 * retries transient failures, waits out rate limits and maps errors to [ModrinthApiException].
 */
internal class Transport(private val settings: ModrinthConfig) : AutoCloseable {

    private val http: HttpClient = HttpClient(settings.engine ?: CIO.create()) {
        // Status codes are mapped to our own exception hierarchy below.
        expectSuccess = false
        install(HttpTimeout) {
            requestTimeoutMillis = settings.requestTimeout.inWholeMilliseconds
            connectTimeoutMillis = settings.connectTimeout.inWholeMilliseconds
            socketTimeoutMillis = settings.requestTimeout.inWholeMilliseconds
        }
    }

    /** Rate-limit headers of the most recent response. */
    @Volatile
    var lastRateLimit: RateLimit? = null
        private set

    val json: Json get() = ModrinthJson

    /** Executes [request], retrying where appropriate, and returns the successful response. */
    suspend fun execute(request: ApiRequest): ApiResponse {
        var attempt = 0
        while (true) {
            val response: ApiResponse = try {
                performOnce(request)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (isIdempotent(request.method) && attempt < settings.maxRetries) {
                    delay(backoff(attempt))
                    attempt++
                    continue
                }
                throw ModrinthNetworkException("Request ${request.method.value} ${request.path.joinToString("/")} failed: ${e.message}", e)
            }

            response.rateLimit?.let { lastRateLimit = it }
            if (response.status in 200..299) return response

            val wait = retryDelay(request, response, attempt)
            if (wait != null) {
                delay(wait)
                attempt++
                continue
            }
            throw toApiException(response)
        }
    }

    private suspend fun performOnce(request: ApiRequest): ApiResponse {
        val target = buildUrl(request)
        val response: HttpResponse = http.request {
            url(target)
            method = request.method
            header(HttpHeaders.UserAgent, settings.userAgent)
            header(HttpHeaders.Accept, ContentType.Application.Json.toString())
            settings.token?.let { header(HttpHeaders.Authorization, it) }
            when (val payload = request.payload) {
                null -> Unit
                is Payload.Json -> {
                    contentType(ContentType.Application.Json)
                    setBody(payload.text)
                }
                is Payload.Bytes -> {
                    contentType(ContentType.parse(payload.contentType))
                    setBody(payload.bytes)
                }
                is Payload.Multipart -> {
                    setBody(MultiPartFormDataContent(formData {
                        for (part in payload.parts) {
                            val headers = Headers.build {
                                append(HttpHeaders.ContentType, part.contentType)
                                if (part.filename != null) {
                                    append(HttpHeaders.ContentDisposition, "filename=\"${part.filename.replace('"', '_')}\"")
                                }
                            }
                            append(part.name, part.content, headers)
                        }
                    }))
                }
            }
        }
        val text = response.bodyAsText()
        val h = response.headers
        val limit = h["X-Ratelimit-Limit"]?.toIntOrNull()
        val remaining = h["X-Ratelimit-Remaining"]?.toIntOrNull()
        val reset = h["X-Ratelimit-Reset"]?.toLongOrNull()?.seconds
        val retryAfter = h["Retry-After"]?.toLongOrNull()?.seconds ?: reset
        val rate = if (limit != null || remaining != null || reset != null) RateLimit(limit, remaining, reset) else null
        return ApiResponse(response.status.value, text, rate, retryAfter)
    }

    private fun buildUrl(request: ApiRequest): String {
        val builder = URLBuilder(if (request.rootRelative) settings.host else settings.baseUrl)
        if (request.path.isNotEmpty()) builder.appendPathSegments(request.path, encodeSlash = true)
        for ((name, value) in request.query) builder.parameters.append(name, value)
        return builder.buildString()
    }

    /** Returns how long to wait before retrying, or `null` if the response must be surfaced as an error. */
    private fun retryDelay(request: ApiRequest, response: ApiResponse, attempt: Int): Duration? {
        if (attempt >= settings.maxRetries) return null
        return when (response.status) {
            429 -> {
                val wait = (response.retryAfter ?: backoff(attempt)).coerceAtLeast(1.seconds)
                if (wait <= settings.maxRateLimitWait) wait else null
            }
            502, 503, 504 -> if (isIdempotent(request.method)) backoff(attempt) else null
            else -> null
        }
    }

    private fun isIdempotent(method: HttpMethod): Boolean = method == HttpMethod.Get || method == HttpMethod.Delete

    private fun backoff(attempt: Int): Duration = (500L shl attempt.coerceAtMost(6)).milliseconds

    private fun toApiException(response: ApiResponse): ModrinthApiException {
        var error: String? = null
        var description: String? = null
        try {
            val obj = json.parseToJsonElement(response.body) as? JsonObject
            error = obj?.get("error")?.jsonPrimitive?.contentOrNull
            description = obj?.get("description")?.jsonPrimitive?.contentOrNull
        } catch (ignored: Exception) {
            // Body is not a JSON error object (HTML error page, empty body, ...).
        }
        val body = response.body
        val rate = response.rateLimit
        return when (response.status) {
            400 -> ModrinthApiException.BadRequest(error, description, body, rate)
            401 -> ModrinthApiException.Unauthorized(error, description, body, rate)
            403 -> ModrinthApiException.Forbidden(error, description, body, rate)
            404 -> ModrinthApiException.NotFound(error, description, body, rate)
            410 -> ModrinthApiException.Gone(error, description, body, rate)
            429 -> ModrinthApiException.RateLimited(error, description, body, rate, response.retryAfter)
            in 500..599 -> ModrinthApiException.ServerError(response.status, error, description, body, rate)
            else -> ModrinthApiException.Other(response.status, error, description, body, rate)
        }
    }

    fun <T> decode(serializer: KSerializer<T>, response: ApiResponse): T = try {
        json.decodeFromString(serializer, response.body)
    } catch (e: SerializationException) {
        throw ModrinthDecodingException("Could not decode response: ${e.message}. Body starts with: ${response.body.take(200)}", e)
    } catch (e: IllegalArgumentException) {
        throw ModrinthDecodingException("Could not decode response: ${e.message}. Body starts with: ${response.body.take(200)}", e)
    }

    override fun close() {
        http.close()
    }
}

// ---------------------------------------------------------------------------------------------
// Small typed helpers used by the API classes.
// ---------------------------------------------------------------------------------------------

/** Executes the request and decodes the JSON body as [T]. */
internal suspend inline fun <reified T> Transport.send(
    method: HttpMethod,
    path: List<String>,
    query: List<Pair<String, String>> = emptyList(),
    payload: Payload? = null,
    rootRelative: Boolean = false,
): T = decode(serializer<T>(), execute(ApiRequest(method, path, query, payload, rootRelative)))

/** Executes the request and ignores the (usually empty, HTTP 204) body. */
internal suspend fun Transport.sendUnit(
    method: HttpMethod,
    path: List<String>,
    query: List<Pair<String, String>> = emptyList(),
    payload: Payload? = null,
) {
    execute(ApiRequest(method, path, query, payload))
}

internal suspend inline fun <reified T> Transport.get(
    path: List<String>,
    query: List<Pair<String, String>> = emptyList(),
    rootRelative: Boolean = false,
): T = send(HttpMethod.Get, path, query, null, rootRelative)
