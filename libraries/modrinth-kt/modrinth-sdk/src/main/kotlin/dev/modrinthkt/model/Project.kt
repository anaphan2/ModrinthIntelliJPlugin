@file:UseSerializers(InstantSerializer::class)

package dev.modrinthkt.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import java.time.Instant

/** A full project as returned by `GET /project/{id|slug}`. */
@Serializable
data class Project(
    val id: String,
    val slug: String? = null,
    /** ID of the [Team] that owns the project. */
    val team: String,
    val title: String,
    val description: String,
    /** Long Markdown description. */
    val body: String,
    @SerialName("body_url") val bodyUrl: String? = null,
    val status: ProjectStatus,
    @SerialName("requested_status") val requestedStatus: ProjectStatus? = null,
    @SerialName("project_type") val projectType: ProjectType,
    val categories: List<String> = emptyList(),
    @SerialName("additional_categories") val additionalCategories: List<String> = emptyList(),
    @SerialName("client_side") val clientSide: SideSupport = SideSupport.UNKNOWN,
    @SerialName("server_side") val serverSide: SideSupport = SideSupport.UNKNOWN,
    val environment: List<Environment> = emptyList(),
    @SerialName("game_versions") val gameVersions: List<String> = emptyList(),
    val loaders: List<String> = emptyList(),
    /** IDs of all versions of this project. */
    val versions: List<String> = emptyList(),
    val license: ProjectLicense? = null,
    val published: Instant,
    val updated: Instant,
    val approved: Instant? = null,
    val queued: Instant? = null,
    val downloads: Long = 0,
    val followers: Long = 0,
    @SerialName("icon_url") val iconUrl: String? = null,
    @SerialName("raw_icon_url") val rawIconUrl: String? = null,
    /** Dominant icon colour as an RGB integer. */
    val color: Int? = null,
    @SerialName("issues_url") val issuesUrl: String? = null,
    @SerialName("source_url") val sourceUrl: String? = null,
    @SerialName("wiki_url") val wikiUrl: String? = null,
    @SerialName("discord_url") val discordUrl: String? = null,
    @SerialName("donation_urls") val donationUrls: List<DonationUrl> = emptyList(),
    val gallery: List<GalleryImage> = emptyList(),
    @SerialName("thread_id") val threadId: String? = null,
    @SerialName("monetization_status") val monetizationStatus: MonetizationStatus? = null,
    val organization: String? = null,
    @SerialName("moderator_message") val moderatorMessage: ModeratorMessage? = null,
) {
    /** Canonical page of this project on modrinth.com. */
    val webUrl: String get() = "https://modrinth.com/${projectType.wire}/${slug ?: id}"
}

@Serializable
data class ProjectLicense(
    val id: String? = null,
    val name: String? = null,
    val url: String? = null,
)

@Serializable
data class DonationUrl(
    /** Platform short name, e.g. `patreon` (see [DonationPlatformTag]). */
    val id: String? = null,
    /** Human-readable platform name. */
    val platform: String? = null,
    val url: String? = null,
)

@Serializable
data class GalleryImage(
    val url: String,
    val featured: Boolean = false,
    val title: String? = null,
    val description: String? = null,
    val created: Instant? = null,
    val ordering: Int = 0,
)

@Serializable
data class ModeratorMessage(
    val message: String? = null,
    val body: String? = null,
)

/** Result of `GET /project/{id|slug}/check`. */
@Serializable
data class ProjectIdentifier(val id: String? = null)

/** Result of `GET /project/{id|slug}/dependencies`. */
@Serializable
data class ProjectDependencyList(
    val projects: List<Project> = emptyList(),
    val versions: List<Version> = emptyList(),
)
