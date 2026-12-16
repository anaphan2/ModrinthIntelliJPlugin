package dev.modrinthkt.api

import dev.modrinthkt.internal.Payload
import dev.modrinthkt.internal.Transport
import dev.modrinthkt.internal.get
import dev.modrinthkt.internal.query
import dev.modrinthkt.internal.send
import dev.modrinthkt.internal.sendUnit
import dev.modrinthkt.model.MessageThread
import io.ktor.http.HttpMethod
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** Everything under `/thread`, `/threads` and `/message`. */
class ThreadsApi internal constructor(private val transport: Transport) {

    /** `GET /thread/{id}`. */
    suspend fun get(id: String): MessageThread = transport.get(listOf("thread", id))

    /** `GET /threads`. */
    suspend fun getMany(ids: Collection<String>): List<MessageThread> {
        if (ids.isEmpty()) return emptyList()
        return transport.get(listOf("threads"), query { jsonArray("ids", ids) })
    }

    /**
     * `POST /thread/{id}` – posts a text message and returns the updated thread.
     *
     * @param replyingTo ID of the message this one answers.
     * @param isPrivate whether only moderators may see it (moderators only).
     */
    suspend fun sendMessage(
        threadId: String,
        text: String,
        replyingTo: String? = null,
        isPrivate: Boolean = false,
    ): MessageThread {
        val body = buildJsonObject {
            put("type", "text")
            put("body", text)
            if (replyingTo != null) put("replying_to", replyingTo)
            if (isPrivate) put("private", true)
        }
        return transport.send(HttpMethod.Post, listOf("thread", threadId), payload = Payload.Json(body.toString()))
    }

    /** `DELETE /message/{id}`. */
    suspend fun deleteMessage(messageId: String) {
        transport.sendUnit(HttpMethod.Delete, listOf("message", messageId))
    }
}
