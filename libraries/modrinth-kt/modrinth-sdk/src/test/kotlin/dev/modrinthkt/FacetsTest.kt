package dev.modrinthkt

import dev.modrinthkt.dsl.FacetOperator
import dev.modrinthkt.dsl.FacetsBuilder
import dev.modrinthkt.dsl.SearchQueryBuilder
import dev.modrinthkt.model.DisclosureType
import dev.modrinthkt.model.Environment
import dev.modrinthkt.model.ProjectType
import dev.modrinthkt.model.SearchIndex
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class FacetsTest {
    @Test
    fun `each top-level call is an AND group and varargs are OR`() {
        val facets = FacetsBuilder().apply {
            projectType(ProjectType.MOD)
            category("fabric", "quilt")
            version("1.21.4")
        }
        assertEquals(
            listOf(listOf("project_type:mod"), listOf("categories:fabric", "categories:quilt"), listOf("versions:1.21.4")),
            facets.groups(),
        )
        assertEquals("""[["project_type:mod"],["categories:fabric","categories:quilt"],["versions:1.21.4"]]""", facets.toJson().toString())
    }

    @Test
    fun `anyOf mixes different facet kinds into one OR group`() {
        val facets = FacetsBuilder().apply {
            anyOf {
                category("adventure")
                environment(Environment.CLIENT_ONLY)
                disclosure(DisclosureType.TELEMETRY)
            }
            openSource()
            filter("downloads", FacetOperator.GTE, 100)
        }
        assertEquals(
            listOf(
                listOf("categories:adventure", "environment:client_only", "disclosure_types:telemetry"),
                listOf("open_source:true"),
                listOf("downloads>=100"),
            ),
            facets.groups(),
        )
    }

    @Test
    fun `search query omits unset parameters`() {
        val query = SearchQueryBuilder().apply {
            query = "sodium"
            sortBy = SearchIndex.DOWNLOADS
            limit = 5
            facets { projectType(ProjectType.MOD) }
        }.toQuery()
        assertEquals(
            listOf("query" to "sodium", "facets" to """[["project_type:mod"]]""", "index" to "downloads", "limit" to "5"),
            query,
        )
        assertEquals(emptyList(), SearchQueryBuilder().toQuery())
    }

    @Test
    fun `limit is validated`() {
        assertFailsWith<IllegalArgumentException> { SearchQueryBuilder().apply { limit = 101 }.toQuery() }
    }
}
