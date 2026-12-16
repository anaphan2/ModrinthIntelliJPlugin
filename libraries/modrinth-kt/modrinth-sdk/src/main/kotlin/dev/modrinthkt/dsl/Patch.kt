package dev.modrinthkt.dsl

import dev.modrinthkt.ModrinthDsl
import dev.modrinthkt.internal.Payload
import dev.modrinthkt.internal.jsonStringArray
import dev.modrinthkt.model.DependencyType
import dev.modrinthkt.model.FileType
import dev.modrinthkt.model.HashAlgorithm
import dev.modrinthkt.model.ProjectStatus
import dev.modrinthkt.model.SideSupport
import dev.modrinthkt.model.TeamPermission
import dev.modrinthkt.model.VersionStatus
import dev.modrinthkt.model.VersionType
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/**
 * Base of every "edit" DSL (`PATCH` requests).
 *
 * Only the fields you call are sent, so everything else stays untouched. Fields that can be cleared
 * accept `null`, which is sent as an explicit JSON `null` – this is why edits are *functions* instead of
 * properties: "not set" and "set to null" are different things.
 */
@ModrinthDsl
abstract class JsonPatchBuilder internal constructor() {
    private val fields = linkedMapOf<String, JsonElement>()

    protected fun putString(key: String, value: String?) {
        fields[key] = if (value == null) JsonNull else JsonPrimitive(value)
    }

    protected fun putBoolean(key: String, value: Boolean) {
        fields[key] = JsonPrimitive(value)
    }

    protected fun putNumber(key: String, value: Number) {
        fields[key] = JsonPrimitive(value)
    }

    protected fun putStrings(key: String, values: Collection<String>) {
        fields[key] = jsonStringArray(values)
    }

    protected fun putElement(key: String, value: JsonElement) {
        fields[key] = value
    }

    internal fun toJson(): JsonObject = JsonObject(fields)

    /** The JSON request body; refuses to send a patch that changes nothing. */
    internal fun toPayload(): Payload.Json {
        require(fields.isNotEmpty()) { "The edit block did not change anything" }
        return Payload.Json(toJson().toString())
    }
}

/** Donation links, used by project edit DSLs. */
@ModrinthDsl
class DonationUrlsBuilder internal constructor() {
    private val items = mutableListOf<JsonObject>()

    /**
     * @param platformId short name from `client.tags.donationPlatforms()`, e.g. `"patreon"`.
     * @param url the link itself.
     * @param platformName optional display name; defaults to the id on the server.
     */
    fun donation(platformId: String, url: String, platformName: String? = null) {
        items.add(buildJsonObject {
            put("id", platformId)
            put("platform", platformName ?: platformId)
            put("url", url)
        })
    }

    internal fun toJson(): JsonArray = JsonArray(items.toList())
}

/**
 * DSL for `PATCH /project/{id|slug}`.
 *
 * ```kotlin
 * client.projects.edit("my-mod") {
 *     title("My Mod")
 *     description("A short summary")
 *     categories("adventure", "technology")
 *     issuesUrl(null)                       // clears the link
 *     donations { donation("patreon", "https://patreon.com/me") }
 * }
 * ```
 */
@ModrinthDsl
class ProjectEditBuilder internal constructor() : JsonPatchBuilder() {
    fun slug(value: String) = putString("slug", value)
    fun title(value: String) = putString("title", value)
    fun description(value: String) = putString("description", value)

    /** The long Markdown description. */
    fun body(value: String) = putString("body", value)
    fun categories(vararg names: String) = putStrings("categories", names.asList())
    fun additionalCategories(vararg names: String) = putStrings("additional_categories", names.asList())
    fun status(value: ProjectStatus) = putString("status", value.wire)
    fun requestedStatus(value: ProjectStatus?) = putString("requested_status", value?.wire)
    fun issuesUrl(value: String?) = putString("issues_url", value)
    fun sourceUrl(value: String?) = putString("source_url", value)
    fun wikiUrl(value: String?) = putString("wiki_url", value)
    fun discordUrl(value: String?) = putString("discord_url", value)
    fun clientSide(value: SideSupport) = putString("client_side", value.wire)
    fun serverSide(value: SideSupport) = putString("server_side", value.wire)

    /** SPDX id, e.g. `"MIT"`, or `"LicenseRef-Custom"` together with [licenseUrl]. */
    fun licenseId(value: String) = putString("license_id", value)
    fun licenseUrl(value: String?) = putString("license_url", value)

    /** Replaces *all* donation links. */
    fun donations(block: DonationUrlsBuilder.() -> Unit) = putElement("donation_urls", DonationUrlsBuilder().apply(block).toJson())

    /** Moderator-only. */
    fun moderationMessage(value: String?) = putString("moderation_message", value)

    /** Moderator-only. */
    fun moderationMessageBody(value: String?) = putString("moderation_message_body", value)
}

/**
 * DSL for `PATCH /projects?ids=...`: applies the same changes to several projects at once.
 *
 * ```kotlin
 * client.projects.bulkEdit(listOf("AABBCCDD", "EEFFGGHH")) {
 *     addCategories("technology")
 *     removeCategories("magic")
 *     sourceUrl("https://github.com/me/mods")
 * }
 * ```
 */
@ModrinthDsl
class BulkProjectEditBuilder internal constructor() : JsonPatchBuilder() {
    fun categories(vararg names: String) = putStrings("categories", names.asList())
    fun addCategories(vararg names: String) = putStrings("add_categories", names.asList())
    fun removeCategories(vararg names: String) = putStrings("remove_categories", names.asList())
    fun additionalCategories(vararg names: String) = putStrings("additional_categories", names.asList())
    fun addAdditionalCategories(vararg names: String) = putStrings("add_additional_categories", names.asList())
    fun removeAdditionalCategories(vararg names: String) = putStrings("remove_additional_categories", names.asList())
    fun issuesUrl(value: String?) = putString("issues_url", value)
    fun sourceUrl(value: String?) = putString("source_url", value)
    fun wikiUrl(value: String?) = putString("wiki_url", value)
    fun discordUrl(value: String?) = putString("discord_url", value)

    /** Replaces the donation links of every selected project. */
    fun donations(block: DonationUrlsBuilder.() -> Unit) = putElement("donation_urls", DonationUrlsBuilder().apply(block).toJson())

    /** Adds donation links to every selected project. */
    fun addDonations(block: DonationUrlsBuilder.() -> Unit) = putElement("add_donation_urls", DonationUrlsBuilder().apply(block).toJson())

    /** Removes donation links (matched by platform id) from every selected project. */
    fun removeDonations(block: DonationUrlsBuilder.() -> Unit) = putElement("remove_donation_urls", DonationUrlsBuilder().apply(block).toJson())
}

/** Dependency list shared by the version create and edit DSLs. */
@ModrinthDsl
class DependenciesBuilder internal constructor() {
    private val items = mutableListOf<JsonObject>()

    /**
     * Declares a dependency. Give a [projectId], a [versionId], or both; [fileName] is for
     * dependencies that are not on Modrinth.
     */
    fun dependency(
        type: DependencyType,
        projectId: String? = null,
        versionId: String? = null,
        fileName: String? = null,
    ) {
        require(projectId != null || versionId != null || fileName != null) {
            "A dependency needs at least a projectId, versionId or fileName"
        }
        items.add(buildJsonObject {
            put("dependency_type", type.wire)
            projectId?.let { put("project_id", it) }
            versionId?.let { put("version_id", it) }
            fileName?.let { put("file_name", it) }
        })
    }

    fun required(projectId: String? = null, versionId: String? = null) = dependency(DependencyType.REQUIRED, projectId, versionId)
    fun optional(projectId: String? = null, versionId: String? = null) = dependency(DependencyType.OPTIONAL, projectId, versionId)
    fun incompatible(projectId: String? = null, versionId: String? = null) = dependency(DependencyType.INCOMPATIBLE, projectId, versionId)
    fun embedded(projectId: String? = null, versionId: String? = null) = dependency(DependencyType.EMBEDDED, projectId, versionId)

    internal fun toJson(): JsonArray = JsonArray(items.toList())
}

/**
 * DSL for `PATCH /version/{id}`.
 *
 * ```kotlin
 * client.versions.edit("IIJJKKLL") {
 *     name("1.0.1")
 *     changelog("Fixed a crash")
 *     dependencies { required(projectId = "P7dR8mSH") }
 *     primaryFile(HashAlgorithm.SHA1, "aaaabbbbccccddddeeeeffffgggghhhhiiiijjjj")
 * }
 * ```
 */
@ModrinthDsl
class VersionEditBuilder internal constructor() : JsonPatchBuilder() {
    fun name(value: String) = putString("name", value)
    fun versionNumber(value: String) = putString("version_number", value)
    fun changelog(value: String?) = putString("changelog", value)
    fun versionType(value: VersionType) = putString("version_type", value.wire)
    fun loaders(vararg names: String) = putStrings("loaders", names.asList())
    fun gameVersions(vararg versions: String) = putStrings("game_versions", versions.asList())
    fun featured(value: Boolean) = putBoolean("featured", value)
    fun status(value: VersionStatus) = putString("status", value.wire)
    fun requestedStatus(value: VersionStatus?) = putString("requested_status", value?.wire)

    /** Replaces the dependency list. */
    fun dependencies(block: DependenciesBuilder.() -> Unit) = putElement("dependencies", DependenciesBuilder().apply(block).toJson())

    /** Chooses a different primary file, identified by one of its hashes. */
    fun primaryFile(algorithm: HashAlgorithm, hash: String) =
        putElement("primary_file", jsonStringArray(listOf(algorithm.wire, hash)))

    /** Sets the [FileType] of an existing file, identified by one of its hashes; may be called repeatedly. */
    fun fileType(algorithm: HashAlgorithm, hash: String, type: FileType?) {
        val entry = buildJsonObject {
            put("algorithm", algorithm.wire)
            put("hash", hash)
            put("file_type", type?.wire)
        }
        val existing = (toJson()["file_types"] as? JsonArray)?.toList().orEmpty()
        putElement("file_types", JsonArray(existing + entry))
    }
}

/** DSL for `PATCH /user/{id|username}`. */
@ModrinthDsl
class UserEditBuilder internal constructor() : JsonPatchBuilder() {
    fun username(value: String) = putString("username", value)
    fun name(value: String?) = putString("name", value)
    fun email(value: String?) = putString("email", value)
    fun bio(value: String?) = putString("bio", value)
}

/** DSL for `PATCH /report/{id}`. */
@ModrinthDsl
class ReportEditBuilder internal constructor() : JsonPatchBuilder() {
    fun body(value: String) = putString("body", value)

    /** Closes (`true`) or reopens (`false`) the report. */
    fun closed(value: Boolean) = putBoolean("closed", value)
}

/** DSL for `PATCH /team/{id}/members/{id|username}`. */
@ModrinthDsl
class TeamMemberEditBuilder internal constructor() : JsonPatchBuilder() {
    fun role(value: String) = putString("role", value)

    /** Replaces the member's permissions. */
    fun permissions(vararg permissions: TeamPermission) =
        putNumber("permissions", permissions.fold(0L) { bits, permission -> bits or permission.bit })

    /** Raw permission bitfield, see [TeamPermission]. */
    fun permissionBits(bits: Long) = putNumber("permissions", bits)

    /** Share of the payouts: the member gets `split / sum of all splits`. */
    fun payoutsSplit(value: Int) = putNumber("payouts_split", value)

    /** Position of the member in the team list. */
    fun ordering(value: Int) = putNumber("ordering", value)
}

/** DSL for `PATCH /project/{id|slug}/gallery?url=...`. Only the fields you call are changed. */
@ModrinthDsl
class GalleryImageEditBuilder internal constructor() {
    private var featured: Boolean? = null
    private var title: String? = null
    private var description: String? = null
    private var ordering: Int? = null

    fun featured(value: Boolean) {
        featured = value
    }

    fun title(value: String) {
        title = value
    }

    fun description(value: String) {
        description = value
    }

    fun ordering(value: Int) {
        ordering = value
    }

    internal fun applyTo(q: dev.modrinthkt.internal.QueryBuilder) {
        q.param("featured", featured)
        q.param("title", title)
        q.param("description", description)
        q.param("ordering", ordering)
    }
}
