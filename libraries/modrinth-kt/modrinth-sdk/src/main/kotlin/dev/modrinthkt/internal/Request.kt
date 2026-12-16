package dev.modrinthkt.internal

import io.ktor.http.HttpMethod
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive

/** Description of one HTTP call; turned into a Ktor request by [Transport]. */
internal class ApiRequest(
    val method: HttpMethod,
    /** Path segments below the API root, e.g. `["project", "sodium"]`. */
    val path: List<String>,
    val query: List<Pair<String, String>> = emptyList(),
    val payload: Payload? = null,
    /** When true, [path] is resolved against the host instead of `<host>/v2`. */
    val rootRelative: Boolean = false,
)

internal sealed interface Payload {
    class Json(val text: String) : Payload
    class Bytes(val bytes: ByteArray, val contentType: String) : Payload
    class Multipart(val parts: List<Part>) : Payload

    class Part(val name: String, val contentType: String, val filename: String?, val content: ByteArray)
}

/** Collects query parameters, skipping `null` values. */
internal class QueryBuilder {
    private val items = mutableListOf<Pair<String, String>>()

    fun param(name: String, value: Any?) {
        if (value != null) items.add(Pair(name, value.toString()))
    }

    /** Modrinth encodes list parameters as a JSON array inside the query string. */
    fun jsonArray(name: String, values: Collection<String>?) {
        if (values != null) items.add(Pair(name, jsonStringArray(values).toString()))
    }

    fun build(): List<Pair<String, String>> = items.toList()
}

internal fun query(block: QueryBuilder.() -> Unit): List<Pair<String, String>> = QueryBuilder().apply(block).build()

internal fun jsonStringArray(values: Collection<String>): JsonArray = JsonArray(values.map { JsonPrimitive(it) })
