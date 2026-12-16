@file:UseSerializers(InstantSerializer::class)

package dev.modrinthkt.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import java.time.Instant

/** One page of search results. */
@Serializable
data class SearchResults(
    val hits: List<ProjectResult>,
    val offset: Int,
    val limit: Int,
    @SerialName("total_hits") val totalHits: Int,
)

/** A project as it appears in search results (a lighter shape than [Project]). */
@Serializable
data class ProjectResult(
    @SerialName("project_id") val projectId: String,
    val slug: String? = null,
    @SerialName("project_type") val projectType: ProjectType,
    @SerialName("all_project_types") val allProjectTypes: List<ProjectType> = emptyList(),
    val title: String,
    val description: String,
    val author: String? = null,
    @SerialName("author_id") val authorId: String? = null,
    val organization: String? = null,
    @SerialName("organization_id") val organizationId: String? = null,
    val categories: List<String> = emptyList(),
    @SerialName("display_categories") val displayCategories: List<String> = emptyList(),
    /** Game versions supported by the project. */
    val versions: List<String> = emptyList(),
    val downloads: Long = 0,
    val follows: Long = 0,
    @SerialName("icon_url") val iconUrl: String? = null,
    @SerialName("date_created") val dateCreated: Instant? = null,
    @SerialName("date_modified") val dateModified: Instant? = null,
    @SerialName("latest_version") val latestVersion: String? = null,
    val license: String? = null,
    val environment: List<Environment> = emptyList(),
    @SerialName("disclosure_types") val disclosureTypes: List<DisclosureType> = emptyList(),
    @SerialName("client_side") val clientSide: SideSupport = SideSupport.UNKNOWN,
    @SerialName("server_side") val serverSide: SideSupport = SideSupport.UNKNOWN,
    val gallery: List<String> = emptyList(),
    @SerialName("featured_gallery") val featuredGallery: String? = null,
    val color: Int? = null,
) {
    /** Canonical page of this project on modrinth.com. */
    val webUrl: String get() = "https://modrinth.com/${projectType.wire}/${slug ?: projectId}"
}
