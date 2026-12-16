package dev.modrinthkt

/**
 * Marks every builder of the SDK's DSL so that a nested lambda cannot accidentally call
 * members of an outer builder (for example `title(...)` inside a `facets { }` block).
 */
@DslMarker
@Target(AnnotationTarget.CLASS)
annotation class ModrinthDsl
