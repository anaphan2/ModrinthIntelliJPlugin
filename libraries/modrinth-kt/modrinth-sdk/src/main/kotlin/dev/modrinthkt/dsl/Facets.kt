package dev.modrinthkt.dsl

import dev.modrinthkt.ModrinthDsl
import dev.modrinthkt.internal.jsonStringArray
import dev.modrinthkt.model.DisclosureType
import dev.modrinthkt.model.Environment
import dev.modrinthkt.model.ProjectType
import kotlinx.serialization.json.JsonArray

/** Comparison operators usable in a facet. */
enum class FacetOperator(val symbol: String) {
    EQ(":"), NE("!="), GTE(">="), GT(">"), LTE("<="), LT("<"),
}

/**
 * The vocabulary shared by [FacetsBuilder] (top level) and [FacetGroupBuilder] (inside `anyOf { }`).
 *
 * Modrinth combines facets like this: elements of one group are joined with **OR**, separate groups are
 * joined with **AND**. At the top level every call below creates its own group, so
 *
 * ```kotlin
 * facets {
 *     projectType(ProjectType.MOD)          // AND
 *     category("fabric", "quilt")           // (fabric OR quilt) AND
 *     version("1.21.4")
 * }
 * ```
 *
 * means "a mod, for fabric or quilt, supporting 1.21.4". Use `anyOf { }` to OR *different kinds* of facet.
 */
@ModrinthDsl
abstract class FacetVocabulary internal constructor() {

    internal abstract fun add(terms: List<String>)

    /** Project type, e.g. [ProjectType.MOD]. Several values are OR-ed. */
    fun projectType(vararg types: ProjectType) = add(types.map { "project_type:${it.wire}" })

    /** Matches projects that have *any* project type [types] across all of their versions. */
    fun anyProjectType(vararg types: ProjectType) = add(types.map { "all_project_types:${it.wire}" })

    /** Category or loader (Modrinth lumps loaders in with categories), e.g. `"fabric"`, `"adventure"`. */
    fun category(vararg names: String) = add(names.map { "categories:$it" })

    /** Alias of [category] that reads better for loaders: `loader("fabric")`. */
    fun loader(vararg names: String) = category(*names)

    /** Supported Minecraft versions, e.g. `"1.21.4"`. */
    fun version(vararg versions: String) = add(versions.map { "versions:$it" })

    /** SPDX license id, e.g. `"MIT"`. */
    fun license(vararg ids: String) = add(ids.map { "license:$it" })

    /** Only open-source (or only closed-source) projects. */
    fun openSource(value: Boolean = true) = add(listOf("open_source:$value"))

    /** Client/server environment. */
    fun environment(vararg environments: Environment) = add(environments.map { "environment:${it.wire}" })

    /** Projects carrying any of the given disclosure flags. */
    fun disclosure(vararg types: DisclosureType) = add(types.map { "disclosure_types:${it.wire}" })

    /** Author (username). */
    fun author(vararg names: String) = add(names.map { "author:$it" })

    /** Escape hatch for any facet type, e.g. `filter("downloads", FacetOperator.GTE, 10_000)`. */
    fun filter(type: String, operator: FacetOperator, value: Any) = add(listOf("$type${operator.symbol}$value"))

    /** Escape hatch for a raw facet string such as `"categories:forge"`. */
    fun raw(vararg terms: String) = add(terms.asList())
}

/** Top-level facet builder; each call adds a new AND-ed group. */
@ModrinthDsl
class FacetsBuilder internal constructor() : FacetVocabulary() {
    private val groups = mutableListOf<List<String>>()

    override fun add(terms: List<String>) {
        if (terms.isNotEmpty()) groups.add(terms)
    }

    /** One AND-ed group whose members – possibly of different kinds – are OR-ed together. */
    fun anyOf(block: FacetGroupBuilder.() -> Unit) {
        add(FacetGroupBuilder().apply(block).terms())
    }

    internal fun isEmpty(): Boolean = groups.isEmpty()

    /** The value of the `facets` query parameter: a JSON array of arrays of strings. */
    internal fun toJson(): JsonArray = JsonArray(groups.map { jsonStringArray(it) })

    /** The raw groups, mainly useful for tests. */
    internal fun groups(): List<List<String>> = groups.toList()
}

/** Collects the OR-ed members of a single group inside `anyOf { }`. */
@ModrinthDsl
class FacetGroupBuilder internal constructor() : FacetVocabulary() {
    private val collected = mutableListOf<String>()

    override fun add(terms: List<String>) {
        collected.addAll(terms)
    }

    internal fun terms(): List<String> = collected.toList()
}
