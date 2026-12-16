package dev.modrinthkt.api

import dev.modrinthkt.dsl.LatestVersionFilter
import dev.modrinthkt.error.ModrinthApiException
import dev.modrinthkt.internal.Payload
import dev.modrinthkt.internal.Transport
import dev.modrinthkt.internal.get
import dev.modrinthkt.internal.jsonStringArray
import dev.modrinthkt.internal.query
import dev.modrinthkt.internal.send
import dev.modrinthkt.internal.sendUnit
import dev.modrinthkt.model.HashAlgorithm
import dev.modrinthkt.model.Version
import dev.modrinthkt.util.FileHashes
import io.ktor.http.HttpMethod
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.nio.file.Path

/**
 * Everything under `/version_file` and `/version_files`: identifying and updating mods by the hash of
 * their files. This is what launchers and mod managers use to check installed files for updates.
 */
class VersionFilesApi internal constructor(private val transport: Transport) {

    /** `GET /version_file/{hash}` – the version that contains the file with this [hash]. */
    suspend fun fromHash(hash: String, algorithm: HashAlgorithm = HashAlgorithm.SHA512): Version =
        transport.get(listOf("version_file", hash), query { param("algorithm", algorithm.wire) })

    /**
     * Hashes the file at [path] (SHA-512) and looks it up. Returns `null` if Modrinth does not know the file.
     */
    suspend fun fromFile(path: Path): Version? {
        val hash = FileHashes.of(path, HashAlgorithm.SHA512)
        return try {
            fromHash(hash, HashAlgorithm.SHA512)
        } catch (e: ModrinthApiException.NotFound) {
            null
        }
    }

    /** `DELETE /version_file/{hash}` – deletes a file; [versionId] disambiguates if several versions share it. */
    suspend fun deleteFile(hash: String, algorithm: HashAlgorithm = HashAlgorithm.SHA512, versionId: String? = null) {
        transport.sendUnit(
            HttpMethod.Delete,
            listOf("version_file", hash),
            query {
                param("algorithm", algorithm.wire)
                param("version_id", versionId)
            },
        )
    }

    /**
     * `POST /version_file/{hash}/update` – the newest version of the same project that matches the
     * constraints in [filter].
     *
     * ```kotlin
     * val newest = client.versionFiles.latestFromHash(installedHash) {
     *     loaders("fabric")
     *     gameVersions("1.21.4")
     * }
     * ```
     */
    suspend fun latestFromHash(
        hash: String,
        algorithm: HashAlgorithm = HashAlgorithm.SHA512,
        filter: LatestVersionFilter.() -> Unit,
    ): Version = transport.send(
        HttpMethod.Post,
        listOf("version_file", hash, "update"),
        query { param("algorithm", algorithm.wire) },
        Payload.Json(LatestVersionFilter().apply(filter).toJson().toString()),
    )

    /** `POST /version_files` – looks up many files at once. The result maps each known hash to its version. */
    suspend fun fromHashes(hashes: Collection<String>, algorithm: HashAlgorithm = HashAlgorithm.SHA512): Map<String, Version> {
        if (hashes.isEmpty()) return emptyMap()
        val body = buildJsonObject {
            put("hashes", jsonStringArray(hashes))
            put("algorithm", algorithm.wire)
        }
        return transport.send(HttpMethod.Post, listOf("version_files"), payload = Payload.Json(body.toString()))
    }

    /**
     * `POST /version_files/update` – the newest matching version for each of many files. The result maps
     * each known hash to its update; hashes without a matching update are absent.
     */
    suspend fun latestFromHashes(
        hashes: Collection<String>,
        algorithm: HashAlgorithm = HashAlgorithm.SHA512,
        filter: LatestVersionFilter.() -> Unit,
    ): Map<String, Version> {
        if (hashes.isEmpty()) return emptyMap()
        val fields = LatestVersionFilter().apply(filter).toJsonFields()
        val base: Map<String, JsonElement> = linkedMapOf(
            "hashes" to jsonStringArray(hashes),
            "algorithm" to JsonPrimitive(algorithm.wire),
        )
        val body = JsonObject(base + fields)
        return transport.send(HttpMethod.Post, listOf("version_files", "update"), payload = Payload.Json(body.toString()))
    }
}
