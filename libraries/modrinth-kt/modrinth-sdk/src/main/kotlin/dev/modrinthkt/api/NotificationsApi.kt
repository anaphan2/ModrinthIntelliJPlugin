package dev.modrinthkt.api

import dev.modrinthkt.internal.Transport
import dev.modrinthkt.internal.get
import dev.modrinthkt.internal.query
import dev.modrinthkt.internal.sendUnit
import dev.modrinthkt.model.Notification
import io.ktor.http.HttpMethod

/** Everything under `/notification` and `/notifications`. All calls require a token. */
class NotificationsApi internal constructor(private val transport: Transport) {

    /** `GET /user/{id|username}/notifications`. */
    suspend fun forUser(idOrUsername: String): List<Notification> =
        transport.get(listOf("user", idOrUsername, "notifications"))

    /** `GET /notification/{id}`. */
    suspend fun get(id: String): Notification = transport.get(listOf("notification", id))

    /** `GET /notifications`. */
    suspend fun getMany(ids: Collection<String>): List<Notification> {
        if (ids.isEmpty()) return emptyList()
        return transport.get(listOf("notifications"), query { jsonArray("ids", ids) })
    }

    /** `PATCH /notification/{id}` – marks the notification as read. */
    suspend fun markRead(id: String) {
        transport.sendUnit(HttpMethod.Patch, listOf("notification", id))
    }

    /** `PATCH /notifications` – marks several notifications as read. */
    suspend fun markManyRead(ids: Collection<String>) {
        if (ids.isEmpty()) return
        transport.sendUnit(HttpMethod.Patch, listOf("notifications"), query { jsonArray("ids", ids) })
    }

    /** `DELETE /notification/{id}`. */
    suspend fun delete(id: String) {
        transport.sendUnit(HttpMethod.Delete, listOf("notification", id))
    }

    /** `DELETE /notifications`. */
    suspend fun deleteMany(ids: Collection<String>) {
        if (ids.isEmpty()) return
        transport.sendUnit(HttpMethod.Delete, listOf("notifications"), query { jsonArray("ids", ids) })
    }
}
