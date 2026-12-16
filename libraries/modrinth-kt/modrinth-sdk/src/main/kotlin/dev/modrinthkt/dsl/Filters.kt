package dev.modrinthkt.dsl

import dev.modrinthkt.ModrinthDsl
import dev.modrinthkt.internal.QueryBuilder
import dev.modrinthkt.internal.jsonStringArray
import dev.modrinthkt.model.VersionType
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

/**
 * Filters for listing the versions of a project.
 *
 * ```kotlin
 * client.versions.listForProject("sodium") {
 *     loaders("fabric")
 *     gameVersions("1.21.4")
 *     featured = true
 *     includeChangelog = false
 * }
 * ```
 */
@ModrinthDsl
class VersionListFilter internal constructor() {
    private var loaders: List<String>? = null
    private var gameVersions: List<String>? = null

    /** Only featured (`true`) or only non-featured (`false`) versions. */
    var featured: Boolean? = null

    /** Set to `false` to omit changelogs, which makes large lists much smaller. */
    var includeChangelog: Boolean? = null

    /** Only versions for these loaders, e.g. `"fabric"`. */
    fun loaders(vararg names: String) {
        loaders = names.asList()
    }

    /** Only versions for these Minecraft versions, e.g. `"1.21.4"`. */
    fun gameVersions(vararg versions: String) {
        gameVersions = versions.asList()
    }

    internal fun applyTo(q: QueryBuilder) {
        q.jsonArray("loaders", loaders)
        q.jsonArray("game_versions", gameVersions)
        q.param("featured", featured)
        q.param("include_changelog", includeChangelog)
    }
}

/**
 * Constraints for "latest version" lookups by file hash: which loaders and game versions the result
 * must support, and optionally which release channels are acceptable.
 *
 * ```kotlin
 * client.versionFiles.latestFromHash(hash) {
 *     loaders("fabric")
 *     gameVersions("1.21.4")
 *     versionTypes(VersionType.RELEASE)
 * }
 * ```
 */
@ModrinthDsl
class LatestVersionFilter internal constructor() {
    private var loaders: List<String> = emptyList()
    private var gameVersions: List<String> = emptyList()
    private var versionTypes: List<VersionType>? = null

    fun loaders(vararg names: String) {
        loaders = names.asList()
    }

    fun gameVersions(vararg versions: String) {
        gameVersions = versions.asList()
    }

    /** Restrict the release channel, e.g. only [VersionType.RELEASE]. */
    fun versionTypes(vararg types: VersionType) {
        versionTypes = types.asList()
    }

    /** Fields shared by the single- and multi-hash request bodies. */
    internal fun toJsonFields(): Map<String, JsonElement> {
        val fields = linkedMapOf<String, JsonElement>()
        fields["loaders"] = jsonStringArray(loaders)
        fields["game_versions"] = jsonStringArray(gameVersions)
        versionTypes?.let { types -> fields["version_types"] = jsonStringArray(types.map { it.wire }) }
        return fields
    }

    internal fun toJson(): JsonObject = JsonObject(toJsonFields())
}
