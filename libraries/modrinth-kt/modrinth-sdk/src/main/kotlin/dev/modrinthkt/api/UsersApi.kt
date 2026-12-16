package dev.modrinthkt.api

import dev.modrinthkt.dsl.UserEditBuilder
import dev.modrinthkt.error.ModrinthApiException
import dev.modrinthkt.internal.Payload
import dev.modrinthkt.internal.Transport
import dev.modrinthkt.internal.get
import dev.modrinthkt.internal.query
import dev.modrinthkt.internal.sendUnit
import dev.modrinthkt.model.ImageFormat
import dev.modrinthkt.model.Project
import dev.modrinthkt.model.User
import dev.modrinthkt.model.UserPayoutHistory
import io.ktor.http.HttpMethod

/**
 * Everything under `/user` and `/users`. Parameters named `idOrUsername` accept either the user ID or
 * the username.
 */
class UsersApi internal constructor(private val transport: Transport) {

    /** `GET /user/{id|username}`. */
    suspend fun get(idOrUsername: String): User = transport.get(listOf("user", idOrUsername))

    /** Like [get] but returns `null` if the user does not exist. */
    suspend fun getOrNull(idOrUsername: String): User? = try {
        get(idOrUsername)
    } catch (e: ModrinthApiException.NotFound) {
        null
    }

    /** `GET /user` – the user the configured token belongs to. Requires a token. */
    suspend fun current(): User = transport.get(listOf("user"))

    /** `GET /users` – several users (IDs) in one request. */
    suspend fun getMany(ids: Collection<String>): List<User> {
        if (ids.isEmpty()) return emptyList()
        return transport.get(listOf("users"), query { jsonArray("ids", ids) })
    }

    /** `PATCH /user/{id|username}` – changes only the fields set inside [block]. */
    suspend fun edit(idOrUsername: String, block: UserEditBuilder.() -> Unit) {
        transport.sendUnit(HttpMethod.Patch, listOf("user", idOrUsername), payload = UserEditBuilder().apply(block).toPayload())
    }

    /** `PATCH /user/{id|username}/icon` – avatars may be up to 2 MiB. */
    suspend fun changeAvatar(idOrUsername: String, image: ByteArray, format: ImageFormat) {
        transport.sendUnit(
            HttpMethod.Patch,
            listOf("user", idOrUsername, "icon"),
            query { param("ext", format.extension) },
            Payload.Bytes(image, format.mimeType),
        )
    }

    /** `DELETE /user/{id|username}/icon`. */
    suspend fun deleteAvatar(idOrUsername: String) {
        transport.sendUnit(HttpMethod.Delete, listOf("user", idOrUsername, "icon"))
    }

    /** `GET /user/{id|username}/projects`. */
    suspend fun projects(idOrUsername: String): List<Project> = transport.get(listOf("user", idOrUsername, "projects"))

    /** `GET /user/{id|username}/follows` – projects the user follows. Requires a token. */
    suspend fun followedProjects(idOrUsername: String): List<Project> = transport.get(listOf("user", idOrUsername, "follows"))

    /** `GET /user/{id|username}/payouts`. Requires a token with the `PAYOUTS_READ` scope. */
    suspend fun payoutHistory(idOrUsername: String): UserPayoutHistory = transport.get(listOf("user", idOrUsername, "payouts"))

    /**
     * `POST /user/{id|username}/payouts` – withdraws [amount] to the connected PayPal or Venmo account.
     * Certain amounts are withheld for fees, so only call this after reading the warnings on modrinth.com.
     */
    suspend fun withdrawPayout(idOrUsername: String, amount: Int) {
        transport.sendUnit(HttpMethod.Post, listOf("user", idOrUsername, "payouts"), query { param("amount", amount) })
    }
}
