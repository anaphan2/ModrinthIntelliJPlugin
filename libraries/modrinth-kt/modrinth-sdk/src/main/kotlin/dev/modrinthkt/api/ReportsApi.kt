package dev.modrinthkt.api

import dev.modrinthkt.dsl.ReportBuilder
import dev.modrinthkt.dsl.ReportEditBuilder
import dev.modrinthkt.internal.Payload
import dev.modrinthkt.internal.Transport
import dev.modrinthkt.internal.get
import dev.modrinthkt.internal.query
import dev.modrinthkt.internal.send
import dev.modrinthkt.internal.sendUnit
import dev.modrinthkt.model.Report
import io.ktor.http.HttpMethod

/** Everything under `/report` and `/reports`. All calls require a token. */
class ReportsApi internal constructor(private val transport: Transport) {

    /** `POST /report` – reports a project, user or version. See [ReportBuilder]. */
    suspend fun submit(block: ReportBuilder.() -> Unit): Report {
        val body = ReportBuilder().apply(block).toJson()
        return transport.send(HttpMethod.Post, listOf("report"), payload = Payload.Json(body.toString()))
    }

    /** `GET /report` – your open reports. */
    suspend fun listOpen(count: Int? = null): List<Report> =
        transport.get(listOf("report"), query { param("count", count) })

    /** `GET /report/{id}`. */
    suspend fun get(id: String): Report = transport.get(listOf("report", id))

    /** `GET /reports`. */
    suspend fun getMany(ids: Collection<String>): List<Report> {
        if (ids.isEmpty()) return emptyList()
        return transport.get(listOf("reports"), query { jsonArray("ids", ids) })
    }

    /** `PATCH /report/{id}` – edit the body or close the report. */
    suspend fun edit(id: String, block: ReportEditBuilder.() -> Unit) {
        transport.sendUnit(HttpMethod.Patch, listOf("report", id), payload = ReportEditBuilder().apply(block).toPayload())
    }
}
