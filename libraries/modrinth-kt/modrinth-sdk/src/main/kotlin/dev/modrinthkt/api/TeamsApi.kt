package dev.modrinthkt.api

import dev.modrinthkt.dsl.TeamMemberEditBuilder
import dev.modrinthkt.internal.Payload
import dev.modrinthkt.internal.Transport
import dev.modrinthkt.internal.get
import dev.modrinthkt.internal.query
import dev.modrinthkt.internal.sendUnit
import dev.modrinthkt.model.TeamMember
import io.ktor.http.HttpMethod
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** Everything under `/team` and `/teams`, plus `/project/{id|slug}/members`. */
class TeamsApi internal constructor(private val transport: Transport) {

    /** `GET /project/{id|slug}/members`. */
    suspend fun projectMembers(projectIdOrSlug: String): List<TeamMember> =
        transport.get(listOf("project", projectIdOrSlug, "members"))

    /** `GET /team/{id}/members`. */
    suspend fun members(teamId: String): List<TeamMember> = transport.get(listOf("team", teamId, "members"))

    /** `GET /teams` – the members of several teams; the result has one list per requested team. */
    suspend fun getMany(teamIds: Collection<String>): List<List<TeamMember>> {
        if (teamIds.isEmpty()) return emptyList()
        return transport.get(listOf("teams"), query { jsonArray("ids", teamIds) })
    }

    /** `POST /team/{id}/members` – invites the user with ID [userId]. */
    suspend fun addMember(teamId: String, userId: String) {
        transport.sendUnit(HttpMethod.Post, listOf("team", teamId, "members"), payload = userIdPayload(userId))
    }

    /** `POST /team/{id}/join` – accepts your invitation to the team. */
    suspend fun join(teamId: String) {
        transport.sendUnit(HttpMethod.Post, listOf("team", teamId, "join"))
    }

    /** `PATCH /team/{id}/members/{id|username}` – changes only the fields set inside [block]. */
    suspend fun editMember(teamId: String, idOrUsername: String, block: TeamMemberEditBuilder.() -> Unit) {
        transport.sendUnit(
            HttpMethod.Patch,
            listOf("team", teamId, "members", idOrUsername),
            payload = TeamMemberEditBuilder().apply(block).toPayload(),
        )
    }

    /** `DELETE /team/{id}/members/{id|username}`. */
    suspend fun removeMember(teamId: String, idOrUsername: String) {
        transport.sendUnit(HttpMethod.Delete, listOf("team", teamId, "members", idOrUsername))
    }

    /** `PATCH /team/{id}/owner` – hands ownership of the team to the user with ID [userId]. */
    suspend fun transferOwnership(teamId: String, userId: String) {
        transport.sendUnit(HttpMethod.Patch, listOf("team", teamId, "owner"), payload = userIdPayload(userId))
    }

    private fun userIdPayload(userId: String): Payload.Json =
        Payload.Json(buildJsonObject { put("user_id", userId) }.toString())
}
