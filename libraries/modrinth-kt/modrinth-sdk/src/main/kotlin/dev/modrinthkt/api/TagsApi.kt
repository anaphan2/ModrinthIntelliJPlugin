package dev.modrinthkt.api

import dev.modrinthkt.internal.Transport
import dev.modrinthkt.internal.get
import dev.modrinthkt.model.CategoryTag
import dev.modrinthkt.model.DonationPlatformTag
import dev.modrinthkt.model.GameVersionTag
import dev.modrinthkt.model.License
import dev.modrinthkt.model.LicenseTag
import dev.modrinthkt.model.LoaderTag

/**
 * Everything under `/tag`: the vocabularies you need to build valid facets, filters and uploads.
 * These lists change rarely, so cache them in your application.
 */
class TagsApi internal constructor(private val transport: Transport) {

    /** `GET /tag/category`. */
    suspend fun categories(): List<CategoryTag> = transport.get(listOf("tag", "category"))

    /** `GET /tag/loader`. */
    suspend fun loaders(): List<LoaderTag> = transport.get(listOf("tag", "loader"))

    /** `GET /tag/game_version` – every Minecraft version Modrinth knows. */
    suspend fun gameVersions(): List<GameVersionTag> = transport.get(listOf("tag", "game_version"))

    /** `GET /tag/license`. Deprecated by Modrinth in favour of SPDX identifiers, still useful for display names. */
    suspend fun licenses(): List<LicenseTag> = transport.get(listOf("tag", "license"))

    /** `GET /tag/license/{id}` – title and text of a license. */
    suspend fun licenseText(id: String): License = transport.get(listOf("tag", "license", id))

    /** `GET /tag/donation_platform`. */
    suspend fun donationPlatforms(): List<DonationPlatformTag> = transport.get(listOf("tag", "donation_platform"))

    /** `GET /tag/report_type` – valid values for `reportType` when reporting. */
    suspend fun reportTypes(): List<String> = transport.get(listOf("tag", "report_type"))

    /** `GET /tag/project_type`. */
    suspend fun projectTypes(): List<String> = transport.get(listOf("tag", "project_type"))

    /** `GET /tag/side_type`. */
    suspend fun sideTypes(): List<String> = transport.get(listOf("tag", "side_type"))
}
