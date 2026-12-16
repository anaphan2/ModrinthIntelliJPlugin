package dev.modrinthkt.dsl

import dev.modrinthkt.ModrinthDsl
import dev.modrinthkt.internal.query as buildQuery
import dev.modrinthkt.model.SearchIndex

/**
 * DSL for `GET /search`.
 *
 * ```kotlin
 * client.projects.search {
 *     query = "sodium"
 *     sortBy = SearchIndex.DOWNLOADS
 *     limit = 20
 *     facets {
 *         projectType(ProjectType.MOD)
 *         loader("fabric", "quilt")
 *         version("1.21.4")
 *     }
 * }
 * ```
 */
@ModrinthDsl
class SearchQueryBuilder internal constructor() {
    /** Free-text query. Leave empty to browse. */
    var query: String? = null

    /** Sorting method; server default is [SearchIndex.RELEVANCE]. */
    var sortBy: SearchIndex? = null

    /** Number of results to skip. */
    var offset: Int? = null

    /** Page size, 0–100; server default is 10. */
    var limit: Int? = null

    private val facetsBuilder = FacetsBuilder()

    /** Filters the results; see [FacetVocabulary] for the AND/OR semantics. */
    fun facets(block: FacetsBuilder.() -> Unit) {
        facetsBuilder.apply(block)
    }

    internal fun toQuery(): List<Pair<String, String>> {
        limit?.let { require(it in 0..100) { "limit must be between 0 and 100, was $it" } }
        offset?.let { require(it >= 0) { "offset must be >= 0, was $it" } }
        return buildQuery {
            param("query", query)
            param("facets", if (facetsBuilder.isEmpty()) null else facetsBuilder.toJson().toString())
            param("index", sortBy?.wire)
            param("offset", offset)
            param("limit", limit)
        }
    }
}
