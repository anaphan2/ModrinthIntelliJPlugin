@file:UseSerializers(InstantSerializer::class)

package dev.modrinthkt.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import java.time.Instant

@Serializable
data class Version(
    val id: String,
    @SerialName("project_id") val projectId: String,
    @SerialName("author_id") val authorId: String,
    val name: String = "",
    @SerialName("version_number") val versionNumber: String = "",
    /** Markdown changelog; `null` if omitted (`include_changelog = false`) or empty. */
    val changelog: String? = null,
    @SerialName("changelog_url") val changelogUrl: String? = null,
    val dependencies: List<VersionDependency> = emptyList(),
    @SerialName("game_versions") val gameVersions: List<String> = emptyList(),
    @SerialName("version_type") val versionType: VersionType = VersionType.UNKNOWN,
    val loaders: List<String> = emptyList(),
    val featured: Boolean = false,
    val status: VersionStatus = VersionStatus.UNKNOWN,
    @SerialName("requested_status") val requestedStatus: VersionStatus? = null,
    @SerialName("date_published") val datePublished: Instant,
    val downloads: Long = 0,
    val environment: Environment = Environment.UNKNOWN,
    val files: List<VersionFile> = emptyList(),
) {
    /** The file flagged `primary`, or the first file if none is flagged. */
    val primaryFile: VersionFile? get() = files.firstOrNull { it.primary } ?: files.firstOrNull()
}

@Serializable
data class VersionDependency(
    @SerialName("version_id") val versionId: String? = null,
    @SerialName("project_id") val projectId: String? = null,
    @SerialName("file_name") val fileName: String? = null,
    @SerialName("dependency_type") val dependencyType: DependencyType,
)

@Serializable
data class VersionFile(
    val hashes: VersionFileHashes = VersionFileHashes(),
    val url: String,
    val filename: String,
    val primary: Boolean = false,
    /** Size in bytes. */
    val size: Long = 0,
    @SerialName("file_type") val fileType: FileType? = null,
)

@Serializable
data class VersionFileHashes(
    val sha512: String? = null,
    val sha1: String? = null,
)
