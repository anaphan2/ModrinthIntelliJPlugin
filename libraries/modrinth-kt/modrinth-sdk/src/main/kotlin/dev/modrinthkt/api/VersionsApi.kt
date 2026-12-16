package dev.modrinthkt.api

import dev.modrinthkt.dsl.AddFilesBuilder
import dev.modrinthkt.dsl.VersionCreateBuilder
import dev.modrinthkt.dsl.VersionEditBuilder
import dev.modrinthkt.dsl.VersionListFilter
import dev.modrinthkt.error.ModrinthApiException
import dev.modrinthkt.internal.Payload
import dev.modrinthkt.internal.Transport
import dev.modrinthkt.internal.get
import dev.modrinthkt.internal.query
import dev.modrinthkt.internal.send
import dev.modrinthkt.internal.sendUnit
import dev.modrinthkt.model.Version
import dev.modrinthkt.model.VersionStatus
import io.ktor.http.HttpMethod
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.time.Instant

/** Everything under `/version`, `/versions` and `/project/{id|slug}/version`. */
class VersionsApi internal constructor(private val transport: Transport) {

    /**
     * `GET /project/{id|slug}/version` – versions of a project, newest first.
     *
     * ```kotlin
     * client.versions.listForProject("sodium") { loaders("fabric"); gameVersions("1.21.4") }
     * ```
     */
    suspend fun listForProject(idOrSlug: String, filter: VersionListFilter.() -> Unit = {}): List<Version> {
        val f = VersionListFilter().apply(filter)
        return transport.get(listOf("project", idOrSlug, "version"), query { f.applyTo(this) })
    }

    /** `GET /project/{id|slug}/version/{id|number}` – a version by its ID or version number. */
    suspend fun getFromProject(projectIdOrSlug: String, versionIdOrNumber: String): Version =
        transport.get(listOf("project", projectIdOrSlug, "version", versionIdOrNumber))

    /** `GET /version/{id}`. */
    suspend fun get(id: String): Version = transport.get(listOf("version", id))

    /** Like [get] but returns `null` if the version does not exist. */
    suspend fun getOrNull(id: String): Version? = try {
        get(id)
    } catch (e: ModrinthApiException.NotFound) {
        null
    }

    /** `GET /versions` – several versions in one request. */
    suspend fun getMany(ids: Collection<String>): List<Version> {
        if (ids.isEmpty()) return emptyList()
        return transport.get(listOf("versions"), query { jsonArray("ids", ids) })
    }

    /**
     * `POST /version` – uploads a new version together with its files.
     * Files are read from disk (or taken from memory) and sent as `multipart/form-data`.
     */
    suspend fun create(block: VersionCreateBuilder.() -> Unit): Version {
        val payload = VersionCreateBuilder().apply(block).toPayload()
        return transport.send(HttpMethod.Post, listOf("version"), payload = payload)
    }

    /** `PATCH /version/{id}` – changes only the fields set inside [block]. */
    suspend fun edit(id: String, block: VersionEditBuilder.() -> Unit) {
        transport.sendUnit(HttpMethod.Patch, listOf("version", id), payload = VersionEditBuilder().apply(block).toPayload())
    }

    /** `POST /version/{id}/file` – attaches additional files to an existing version. */
    suspend fun addFiles(id: String, block: AddFilesBuilder.() -> Unit) {
        val payload = AddFilesBuilder().apply(block).toPayload()
        transport.sendUnit(HttpMethod.Post, listOf("version", id, "file"), payload = payload)
    }

    /** `DELETE /version/{id}`. */
    suspend fun delete(id: String) {
        transport.sendUnit(HttpMethod.Delete, listOf("version", id))
    }

    /** `POST /version/{id}/schedule` – switches the version to [status] at [time]. */
    suspend fun schedule(id: String, time: Instant, status: VersionStatus) {
        val body = buildJsonObject {
            put("time", time.toString())
            put("requested_status", status.wire)
        }
        transport.sendUnit(HttpMethod.Post, listOf("version", id, "schedule"), payload = Payload.Json(body.toString()))
    }
}
