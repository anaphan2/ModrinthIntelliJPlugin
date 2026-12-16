package dev.modrinthkt.model

import kotlinx.serialization.Serializable

@Serializable
data class Statistics(
    val projects: Long? = null,
    val versions: Long? = null,
    val files: Long? = null,
    val authors: Long? = null,
)

/**
 * Update information consumed by Forge's update checker.
 *
 * [promos] maps keys such as `1.20.1-latest` and `1.20.1-recommended` to a mod version number.
 */
@Serializable
data class ForgeUpdates(
    val homepage: String? = null,
    val promos: Map<String, String> = emptyMap(),
)

/** Response of the API root (`GET /`). */
@Serializable
data class ApiInfo(
    val about: String? = null,
    val documentation: String? = null,
    val name: String? = null,
    val version: String? = null,
)
