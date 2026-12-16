package dev.modrinthkt.api

import dev.modrinthkt.internal.Transport
import dev.modrinthkt.internal.get
import dev.modrinthkt.model.ApiInfo
import dev.modrinthkt.model.ForgeUpdates
import dev.modrinthkt.model.Statistics

/** Endpoints that do not belong to a resource: API info, statistics and the Forge update checker. */
class MiscApi internal constructor(private val transport: Transport) {

    /** `GET /` – name and version of the Modrinth backend; handy as a connectivity check. */
    suspend fun apiInfo(): ApiInfo = transport.get(emptyList(), rootRelative = true)

    /** `GET /v2/statistics` – counts of projects, versions, files and authors. */
    suspend fun statistics(): Statistics = transport.get(listOf("statistics"))

    /**
     * `GET /updates/{id|slug}/forge_updates.json` – the data Forge's update checker reads. This endpoint is
     * documented *without* the `/v2` prefix, so the request goes to the host root.
     */
    suspend fun forgeUpdates(idOrSlug: String): ForgeUpdates =
        transport.get(listOf("updates", idOrSlug, "forge_updates.json"), rootRelative = true)
}
