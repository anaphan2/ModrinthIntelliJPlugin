package dev.modrinthkt.dsl

import dev.modrinthkt.ModrinthDsl
import dev.modrinthkt.internal.Payload
import dev.modrinthkt.internal.jsonStringArray
import dev.modrinthkt.model.Environment
import dev.modrinthkt.model.FileType
import dev.modrinthkt.model.ImageFormat
import dev.modrinthkt.model.ProjectType
import dev.modrinthkt.model.ReportItemType
import dev.modrinthkt.model.SideSupport
import dev.modrinthkt.model.VersionStatus
import dev.modrinthkt.model.VersionType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.nio.file.Files
import java.nio.file.Path

// ---------------------------------------------------------------------------------------------
// Files
// ---------------------------------------------------------------------------------------------

internal sealed interface FileSource {
    val fileName: String

    class InMemory(override val fileName: String, val bytes: ByteArray) : FileSource

    class OnDisk(val path: Path) : FileSource {
        override val fileName: String get() = path.fileName.toString()
    }
}

internal suspend fun FileSource.readBytes(): ByteArray = when (this) {
    is FileSource.InMemory -> bytes
    is FileSource.OnDisk -> withContext(Dispatchers.IO) { Files.readAllBytes(path) }
}

internal class PendingFile(val partName: String, val source: FileSource, val primary: Boolean, val type: FileType?)

internal fun contentTypeForFile(fileName: String): String = when (fileName.substringAfterLast('.', "").lowercase()) {
    "jar" -> "application/java-archive"
    "mrpack" -> "application/x-modrinth-modpack+zip"
    "zip" -> "application/zip"
    else -> "application/octet-stream"
}

/** Options of a single uploaded file. */
@ModrinthDsl
class FileOptions internal constructor() {
    internal var isPrimary: Boolean = false
    internal var chosenType: FileType? = null

    /** Marks this file as the version's primary file. */
    fun primary(value: Boolean = true) {
        isPrimary = value
    }

    /** Sets the [FileType], e.g. [FileType.SOURCES_JAR] for a sources jar. */
    fun type(value: FileType) {
        chosenType = value
    }
}

/** Shared by every DSL that uploads files to a version. */
@ModrinthDsl
abstract class FilesBuilder internal constructor() {
    internal val pending = mutableListOf<PendingFile>()

    /** Uploads the file at [path]; it is read from disk off the caller's thread when the request is sent. */
    fun file(path: Path, block: FileOptions.() -> Unit = {}) {
        register(FileSource.OnDisk(path), block)
    }

    /** Uploads in-memory content under the name [fileName]. */
    fun file(fileName: String, bytes: ByteArray, block: FileOptions.() -> Unit = {}) {
        register(FileSource.InMemory(fileName, bytes), block)
    }

    private fun register(source: FileSource, block: FileOptions.() -> Unit) {
        val options = FileOptions().apply(block)
        pending.add(PendingFile("file${pending.size}", source, options.isPrimary, options.chosenType))
    }

    internal suspend fun fileParts(): List<Payload.Part> = pending.map {
        Payload.Part(it.partName, contentTypeForFile(it.source.fileName), it.source.fileName, it.source.readBytes())
    }

    internal fun fileTypesJson(): JsonObject? {
        val typed = pending.filter { it.type != null }
        if (typed.isEmpty()) return null
        return buildJsonObject {
            for (file in typed) put(file.partName, file.type?.wire)
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Versions
// ---------------------------------------------------------------------------------------------

/**
 * DSL for `POST /version`.
 *
 * ```kotlin
 * client.versions.create {
 *     projectId = "AABBCCDD"
 *     versionNumber = "1.2.0"
 *     name = "Release 1.2.0"
 *     changelog = "Added a thing"
 *     versionType = VersionType.RELEASE
 *     loaders("fabric")
 *     gameVersions("1.21.4")
 *     dependencies { required(projectId = "P7dR8mSH") }
 *     file(Path.of("build/libs/mod-1.2.0.jar")) { primary() }
 * }
 * ```
 */
@ModrinthDsl
class VersionCreateBuilder internal constructor() : FilesBuilder() {
    /** **Required.** ID of the project the version belongs to. */
    var projectId: String? = null

    /** **Required.** The version number, e.g. `1.2.0`. */
    var versionNumber: String? = null

    /** Display name; defaults to [versionNumber]. */
    var name: String? = null

    /** Markdown changelog. */
    var changelog: String? = null
    var versionType: VersionType = VersionType.RELEASE
    var featured: Boolean = false

    /** Initial status, e.g. [VersionStatus.DRAFT] to upload without files. */
    var status: VersionStatus? = null
    var requestedStatus: VersionStatus? = null
    var environment: Environment? = null

    private var loaders: List<String> = emptyList()
    private var gameVersions: List<String> = emptyList()
    private val dependencyList = DependenciesBuilder()

    /** **Required.** Loaders the version supports, e.g. `"fabric"`. */
    fun loaders(vararg names: String) {
        loaders = names.asList()
    }

    /** **Required.** Minecraft versions the version supports, e.g. `"1.21.4"`. */
    fun gameVersions(vararg versions: String) {
        gameVersions = versions.asList()
    }

    fun dependencies(block: DependenciesBuilder.() -> Unit) {
        dependencyList.apply(block)
    }

    internal suspend fun toPayload(): Payload.Multipart {
        val project = requireNotNull(projectId) { "projectId is required" }
        val number = requireNotNull(versionNumber) { "versionNumber is required" }
        require(loaders.isNotEmpty()) { "at least one loader is required, e.g. loaders(\"fabric\")" }
        require(gameVersions.isNotEmpty()) { "at least one game version is required, e.g. gameVersions(\"1.21.4\")" }
        if (status != VersionStatus.DRAFT) require(pending.isNotEmpty()) { "a version needs at least one file unless its status is DRAFT" }

        val data = buildJsonObject {
            put("project_id", project)
            put("version_number", number)
            put("name", name ?: number)
            changelog?.let { put("changelog", it) }
            put("version_type", versionType.wire)
            put("featured", featured)
            put("loaders", jsonStringArray(loaders))
            put("game_versions", jsonStringArray(gameVersions))
            put("dependencies", dependencyList.toJson())
            put("file_parts", jsonStringArray(pending.map { it.partName }))
            pending.firstOrNull { it.primary }?.let { put("primary_file", it.partName) }
            status?.let { put("status", it.wire) }
            requestedStatus?.let { put("requested_status", it.wire) }
            environment?.let { put("environment", it.wire) }
            fileTypesJson()?.let { put("file_types", it) }
        }
        val parts = listOf(jsonPart(data)) + fileParts()
        return Payload.Multipart(parts)
    }
}

/**
 * DSL for `POST /version/{id}/file`.
 *
 * ```kotlin
 * client.versions.addFiles("IIJJKKLL") {
 *     file("mod-1.2.0-sources.jar", bytes) { type(FileType.SOURCES_JAR) }
 * }
 * ```
 */
@ModrinthDsl
class AddFilesBuilder internal constructor() : FilesBuilder() {
    internal suspend fun toPayload(): Payload.Multipart {
        require(pending.isNotEmpty()) { "add at least one file" }
        val data = buildJsonObject {
            fileTypesJson()?.let { put("file_types", it) }
        }
        return Payload.Multipart(listOf(jsonPart(data)) + fileParts())
    }
}

internal fun jsonPart(data: JsonObject): Payload.Part =
    Payload.Part("data", "application/json", null, data.toString().encodeToByteArray())

// ---------------------------------------------------------------------------------------------
// Projects
// ---------------------------------------------------------------------------------------------

/**
 * DSL for `POST /project`.
 *
 * Projects are always created as **drafts**, as the API recommends; upload versions and gallery images
 * afterwards and then submit the project for review with
 * `client.projects.edit(id) { requestedStatus(ProjectStatus.APPROVED) }`.
 *
 * ```kotlin
 * client.projects.create {
 *     slug = "my-mod"
 *     title = "My Mod"
 *     description = "Does cool things"
 *     body = "# My Mod\nLong description"
 *     projectType = ProjectType.MOD
 *     clientSide = SideSupport.REQUIRED
 *     serverSide = SideSupport.OPTIONAL
 *     licenseId = "MIT"
 *     categories("adventure")
 *     icon(Path.of("icon.png"))
 * }
 * ```
 */
@ModrinthDsl
class ProjectCreateBuilder internal constructor() {
    /** **Required.** URL slug. */
    var slug: String? = null

    /** **Required.** */
    var title: String? = null

    /** **Required.** Short summary. */
    var description: String? = null

    /** **Required.** Long Markdown description. */
    var body: String? = null

    /** `MOD` or `MODPACK`. */
    var projectType: ProjectType = ProjectType.MOD

    /** **Required.** */
    var clientSide: SideSupport? = null

    /** **Required.** */
    var serverSide: SideSupport? = null

    /** **Required.** SPDX license id, e.g. `"MIT"`. */
    var licenseId: String? = null
    var licenseUrl: String? = null
    var issuesUrl: String? = null
    var sourceUrl: String? = null
    var wikiUrl: String? = null
    var discordUrl: String? = null

    private var categories: List<String> = emptyList()
    private var additionalCategories: List<String> = emptyList()
    private var donationUrls: DonationUrlsBuilder? = null
    private var iconSource: FileSource? = null
    private var iconFormat: ImageFormat? = null

    fun categories(vararg names: String) {
        categories = names.asList()
    }

    fun additionalCategories(vararg names: String) {
        additionalCategories = names.asList()
    }

    fun donations(block: DonationUrlsBuilder.() -> Unit) {
        donationUrls = DonationUrlsBuilder().apply(block)
    }

    /** Uses in-memory image content as the icon. */
    fun icon(bytes: ByteArray, format: ImageFormat) {
        iconSource = FileSource.InMemory("icon.${format.extension}", bytes)
        iconFormat = format
    }

    /** Uses an image file as the icon; the format is derived from the file extension. */
    fun icon(path: Path) {
        val format = requireNotNull(ImageFormat.fromFileName(path.fileName.toString())) {
            "Unsupported icon format: ${path.fileName}"
        }
        iconSource = FileSource.OnDisk(path)
        iconFormat = format
    }

    internal suspend fun toPayload(): Payload.Multipart {
        val data = buildJsonObject {
            put("slug", requireNotNull(slug) { "slug is required" })
            put("title", requireNotNull(title) { "title is required" })
            put("description", requireNotNull(description) { "description is required" })
            put("body", requireNotNull(body) { "body is required" })
            put("project_type", projectType.wire)
            put("client_side", requireNotNull(clientSide) { "clientSide is required" }.wire)
            put("server_side", requireNotNull(serverSide) { "serverSide is required" }.wire)
            put("license_id", requireNotNull(licenseId) { "licenseId is required" })
            licenseUrl?.let { put("license_url", it) }
            issuesUrl?.let { put("issues_url", it) }
            sourceUrl?.let { put("source_url", it) }
            wikiUrl?.let { put("wiki_url", it) }
            discordUrl?.let { put("discord_url", it) }
            put("categories", jsonStringArray(categories))
            put("additional_categories", jsonStringArray(additionalCategories))
            put("donation_urls", donationUrls?.toJson() ?: JsonArray(emptyList()))
            put("initial_versions", JsonArray(emptyList()))
            put("is_draft", true)
        }
        val parts = mutableListOf(jsonPart(data))
        val icon = iconSource
        val format = iconFormat
        if (icon != null && format != null) {
            parts.add(Payload.Part("icon", format.mimeType, icon.fileName, icon.readBytes()))
        }
        return Payload.Multipart(parts)
    }
}

// ---------------------------------------------------------------------------------------------
// Reports
// ---------------------------------------------------------------------------------------------

/**
 * DSL for `POST /report`.
 *
 * ```kotlin
 * client.reports.submit {
 *     reportType = "spam"            // see client.tags.reportTypes()
 *     project("AABBCCDD")
 *     body = "This project is spam."
 * }
 * ```
 */
@ModrinthDsl
class ReportBuilder internal constructor() {
    /** **Required.** One of `client.tags.reportTypes()`. */
    var reportType: String? = null

    /** **Required.** Explanation shown to moderators. */
    var body: String? = null

    private var itemId: String? = null
    private var itemType: ReportItemType? = null

    /** Report a project (ID, not slug). */
    fun project(id: String) {
        itemId = id
        itemType = ReportItemType.PROJECT
    }

    /** Report a user (ID, not username). */
    fun user(id: String) {
        itemId = id
        itemType = ReportItemType.USER
    }

    /** Report a version. */
    fun version(id: String) {
        itemId = id
        itemType = ReportItemType.VERSION
    }

    internal fun toJson(): JsonObject = buildJsonObject {
        put("report_type", requireNotNull(reportType) { "reportType is required" })
        put("item_id", requireNotNull(itemId) { "choose what to report with project(), user() or version()" })
        put("item_type", requireNotNull(itemType) { "choose what to report with project(), user() or version()" }.wire)
        put("body", requireNotNull(body) { "body is required" })
    }
}
