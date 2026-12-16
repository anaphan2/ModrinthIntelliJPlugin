package dev.modrinthkt.api

import dev.modrinthkt.dsl.BulkProjectEditBuilder
import dev.modrinthkt.dsl.GalleryImageEditBuilder
import dev.modrinthkt.dsl.ProjectCreateBuilder
import dev.modrinthkt.dsl.ProjectEditBuilder
import dev.modrinthkt.dsl.SearchQueryBuilder
import dev.modrinthkt.error.ModrinthApiException
import dev.modrinthkt.internal.Payload
import dev.modrinthkt.internal.Transport
import dev.modrinthkt.internal.get
import dev.modrinthkt.internal.query
import dev.modrinthkt.internal.send
import dev.modrinthkt.internal.sendUnit
import dev.modrinthkt.model.ImageFormat
import dev.modrinthkt.model.Project
import dev.modrinthkt.model.ProjectDependencyList
import dev.modrinthkt.model.ProjectIdentifier
import dev.modrinthkt.model.ProjectResult
import dev.modrinthkt.model.ProjectStatus
import dev.modrinthkt.model.SearchResults
import io.ktor.http.HttpMethod
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.time.Instant

/**
 * Everything under `/search`, `/project` and `/projects`.
 *
 * Parameters named `idOrSlug` accept either the 8-character project ID or the slug. Prefer the ID for
 * anything you store long-term, because slugs can change.
 */
class ProjectsApi internal constructor(private val transport: Transport) {

    private fun project(idOrSlug: String, vararg more: String): List<String> = listOf("project", idOrSlug, *more)

    // ----- Search ---------------------------------------------------------------------------

    /** Searches projects. See [SearchQueryBuilder] and [dev.modrinthkt.dsl.FacetVocabulary] for the DSL. */
    suspend fun search(block: SearchQueryBuilder.() -> Unit = {}): SearchResults =
        transport.get(listOf("search"), SearchQueryBuilder().apply(block).toQuery())

    /**
     * Cold [Flow] over *all* results of a search, fetching [pageSize] hits at a time while it is collected.
     * `offset` and `limit` set inside [block] are ignored. Combine with `take(n)` to stop early.
     *
     * ```kotlin
     * client.projects.searchAll { facets { category("fabric") } }.take(250).collect { println(it.title) }
     * ```
     */
    fun searchAll(pageSize: Int = 100, block: SearchQueryBuilder.() -> Unit = {}): Flow<ProjectResult> {
        require(pageSize in 1..100) { "pageSize must be between 1 and 100" }
        return flow {
            var cursor = 0
            while (true) {
                val page = search {
                    block()
                    offset = cursor
                    limit = pageSize
                }
                for (hit in page.hits) emit(hit)
                cursor += page.hits.size
                if (page.hits.isEmpty() || cursor >= page.totalHits) break
            }
        }
    }

    // ----- Read -----------------------------------------------------------------------------

    /** `GET /project/{id|slug}`. Throws [ModrinthApiException.NotFound] if it does not exist. */
    suspend fun get(idOrSlug: String): Project = transport.get(project(idOrSlug))

    /** Like [get] but returns `null` instead of throwing when the project does not exist. */
    suspend fun getOrNull(idOrSlug: String): Project? = try {
        get(idOrSlug)
    } catch (e: ModrinthApiException.NotFound) {
        null
    }

    /** `GET /projects` – several projects (IDs or slugs) in one request. */
    suspend fun getMany(idsOrSlugs: Collection<String>): List<Project> {
        if (idsOrSlugs.isEmpty()) return emptyList()
        return transport.get(listOf("projects"), query { jsonArray("ids", idsOrSlugs) })
    }

    /** `GET /projects_random` – [count] random projects (max 100). */
    suspend fun random(count: Int): List<Project> {
        require(count in 0..100) { "count must be between 0 and 100" }
        return transport.get(listOf("projects_random"), query { param("count", count) })
    }

    /** `GET /project/{id|slug}/check` – resolves a slug or ID to the canonical project ID. */
    suspend fun checkValidity(idOrSlug: String): ProjectIdentifier = transport.get(project(idOrSlug, "check"))

    /** `GET /project/{id|slug}/dependencies` – all projects and versions this project depends on. */
    suspend fun dependencies(idOrSlug: String): ProjectDependencyList = transport.get(project(idOrSlug, "dependencies"))

    // ----- Write ----------------------------------------------------------------------------

    /** `POST /project` – creates a draft project. Requires the `PROJECT_CREATE` scope. */
    suspend fun create(block: ProjectCreateBuilder.() -> Unit): Project {
        val payload = ProjectCreateBuilder().apply(block).toPayload()
        return transport.send(HttpMethod.Post, listOf("project"), payload = payload)
    }

    /** `PATCH /project/{id|slug}` – changes only the fields set inside [block]. */
    suspend fun edit(idOrSlug: String, block: ProjectEditBuilder.() -> Unit) {
        transport.sendUnit(HttpMethod.Patch, project(idOrSlug), payload = ProjectEditBuilder().apply(block).toPayload())
    }

    /** `PATCH /projects` – applies one set of changes to many projects. */
    suspend fun bulkEdit(idsOrSlugs: Collection<String>, block: BulkProjectEditBuilder.() -> Unit) {
        require(idsOrSlugs.isNotEmpty()) { "idsOrSlugs must not be empty" }
        transport.sendUnit(
            HttpMethod.Patch,
            listOf("projects"),
            query { jsonArray("ids", idsOrSlugs) },
            BulkProjectEditBuilder().apply(block).toPayload(),
        )
    }

    /** `DELETE /project/{id|slug}`. */
    suspend fun delete(idOrSlug: String) {
        transport.sendUnit(HttpMethod.Delete, project(idOrSlug))
    }

    // ----- Icon -----------------------------------------------------------------------------

    /** `PATCH /project/{id|slug}/icon` – icons may be up to 256 KiB. */
    suspend fun changeIcon(idOrSlug: String, image: ByteArray, format: ImageFormat) {
        transport.sendUnit(
            HttpMethod.Patch,
            project(idOrSlug, "icon"),
            query { param("ext", format.extension) },
            Payload.Bytes(image, format.mimeType),
        )
    }

    /** `DELETE /project/{id|slug}/icon`. */
    suspend fun deleteIcon(idOrSlug: String) {
        transport.sendUnit(HttpMethod.Delete, project(idOrSlug, "icon"))
    }

    // ----- Gallery --------------------------------------------------------------------------

    /** `POST /project/{id|slug}/gallery` – images may be up to 5 MiB. */
    suspend fun addGalleryImage(
        idOrSlug: String,
        image: ByteArray,
        format: ImageFormat,
        featured: Boolean = false,
        title: String? = null,
        description: String? = null,
        ordering: Int? = null,
    ) {
        transport.sendUnit(
            HttpMethod.Post,
            project(idOrSlug, "gallery"),
            query {
                param("ext", format.extension)
                param("featured", featured)
                param("title", title)
                param("description", description)
                param("ordering", ordering)
            },
            Payload.Bytes(image, format.mimeType),
        )
    }

    /** `PATCH /project/{id|slug}/gallery` – [imageUrl] is the `url` of the [dev.modrinthkt.model.GalleryImage]. */
    suspend fun editGalleryImage(idOrSlug: String, imageUrl: String, block: GalleryImageEditBuilder.() -> Unit) {
        val edit = GalleryImageEditBuilder().apply(block)
        transport.sendUnit(
            HttpMethod.Patch,
            project(idOrSlug, "gallery"),
            query {
                param("url", imageUrl)
                edit.applyTo(this)
            },
        )
    }

    /** `DELETE /project/{id|slug}/gallery`. */
    suspend fun deleteGalleryImage(idOrSlug: String, imageUrl: String) {
        transport.sendUnit(HttpMethod.Delete, project(idOrSlug, "gallery"), query { param("url", imageUrl) })
    }

    // ----- Following & scheduling -----------------------------------------------------------

    /** `POST /project/{id|slug}/follow`. */
    suspend fun follow(idOrSlug: String) {
        transport.sendUnit(HttpMethod.Post, project(idOrSlug, "follow"))
    }

    /** `DELETE /project/{id|slug}/follow`. */
    suspend fun unfollow(idOrSlug: String) {
        transport.sendUnit(HttpMethod.Delete, project(idOrSlug, "follow"))
    }

    /** `POST /project/{id|slug}/schedule` – switches the project to [status] at [time]. */
    suspend fun schedule(idOrSlug: String, time: Instant, status: ProjectStatus) {
        val body = buildJsonObject {
            put("time", time.toString())
            put("requested_status", status.wire)
        }
        transport.sendUnit(HttpMethod.Post, project(idOrSlug, "schedule"), payload = Payload.Json(body.toString()))
    }
}
