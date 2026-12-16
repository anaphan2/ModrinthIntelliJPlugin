package dev.modrinthkt

import dev.modrinthkt.api.MiscApi
import dev.modrinthkt.api.NotificationsApi
import dev.modrinthkt.api.ProjectsApi
import dev.modrinthkt.api.ReportsApi
import dev.modrinthkt.api.TagsApi
import dev.modrinthkt.api.TeamsApi
import dev.modrinthkt.api.ThreadsApi
import dev.modrinthkt.api.UsersApi
import dev.modrinthkt.api.VersionFilesApi
import dev.modrinthkt.api.VersionsApi
import dev.modrinthkt.internal.Transport
import dev.modrinthkt.model.RateLimit

/**
 * Asynchronous client for the Modrinth API (v2).
 *
 * Every call is a `suspend` function backed by a Ktor client with the CIO engine, so it never blocks a
 * thread and can be cancelled with its coroutine. A client is thread-safe and meant to be created once
 * and shared; it must be [close]d when no longer needed (`use { }` does that for you).
 *
 * ```kotlin
 * ModrinthClient {
 *     userAgent = "alice/my-launcher/1.0.0 (alice@example.com)"
 * }.use { client ->
 *     val sodium = client.projects.get("sodium")
 *     val versions = client.versions.listForProject(sodium.id) { loaders("fabric") }
 * }
 * ```
 */
class ModrinthClient private constructor(private val transport: Transport) : AutoCloseable {

    /** Search, read, create, edit and delete projects, gallery images and icons. */
    val projects: ProjectsApi = ProjectsApi(transport)

    /** List, upload, edit and delete versions of a project. */
    val versions: VersionsApi = VersionsApi(transport)

    /** Identify and update files by their hash. */
    val versionFiles: VersionFilesApi = VersionFilesApi(transport)

    /** Users, avatars and payouts. */
    val users: UsersApi = UsersApi(transport)

    /** The notifications of a user. */
    val notifications: NotificationsApi = NotificationsApi(transport)

    /** Submit and manage reports. */
    val reports: ReportsApi = ReportsApi(transport)

    /** Conversation threads of projects and reports. */
    val threads: ThreadsApi = ThreadsApi(transport)

    /** Teams and their members. */
    val teams: TeamsApi = TeamsApi(transport)

    /** Categories, loaders, game versions, licenses and other vocabularies. */
    val tags: TagsApi = TagsApi(transport)

    /** API info, statistics and the Forge update checker. */
    val misc: MiscApi = MiscApi(transport)

    /** Rate-limit headers of the most recent response, or `null` before the first request. */
    val rateLimit: RateLimit? get() = transport.lastRateLimit

    /** Releases the underlying HTTP client and its connections. */
    override fun close() {
        transport.close()
    }

    companion object {
        /** Creates a client; see [ModrinthClientBuilder] for the available settings. */
        operator fun invoke(configure: ModrinthClientBuilder.() -> Unit): ModrinthClient {
            val config = ModrinthClientBuilder().apply(configure).build()
            return ModrinthClient(Transport(config))
        }
    }
}
