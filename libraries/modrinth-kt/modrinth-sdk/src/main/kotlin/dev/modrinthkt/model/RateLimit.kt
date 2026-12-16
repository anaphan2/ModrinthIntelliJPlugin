package dev.modrinthkt.model

import kotlin.time.Duration

/** Values of the `X-Ratelimit-*` headers of the most recent response. */
data class RateLimit(
    /** Maximum number of requests per minute. */
    val limit: Int?,
    /** Requests left in the current window. */
    val remaining: Int?,
    /** Time until the window resets. */
    val resetIn: Duration?,
)
