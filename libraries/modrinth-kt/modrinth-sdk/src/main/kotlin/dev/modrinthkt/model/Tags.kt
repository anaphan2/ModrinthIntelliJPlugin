@file:UseSerializers(InstantSerializer::class)

package dev.modrinthkt.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import java.time.Instant

@Serializable
data class CategoryTag(
    /** SVG markup of the category icon. */
    val icon: String,
    val name: String,
    @SerialName("project_type") val projectType: ProjectType,
    val header: String,
)

@Serializable
data class LoaderTag(
    val icon: String,
    val name: String,
    @SerialName("supported_project_types") val supportedProjectTypes: List<ProjectType> = emptyList(),
)

@Serializable
data class GameVersionTag(
    val version: String,
    @SerialName("version_type") val versionType: GameVersionType,
    val date: Instant,
    val major: Boolean = false,
)

@Serializable
data class DonationPlatformTag(val short: String, val name: String)

@Serializable
data class LicenseTag(val short: String, val name: String)

/** Title and full text of a license (`GET /tag/license/{id}`). */
@Serializable
data class License(
    val title: String? = null,
    val body: String? = null,
)
