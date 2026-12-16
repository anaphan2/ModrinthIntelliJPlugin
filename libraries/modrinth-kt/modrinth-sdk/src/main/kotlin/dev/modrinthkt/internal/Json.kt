package dev.modrinthkt.internal

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.json.Json

/**
 * The single [Json] configuration used by the whole SDK.
 *
 *  - unknown keys are ignored, so new Modrinth fields never break existing clients
 *  - `null` for a non-nullable property with a default falls back to that default
 *  - absent values are never written back as explicit `null`
 */
@OptIn(ExperimentalSerializationApi::class)
internal val ModrinthJson: Json = Json {
    ignoreUnknownKeys = true
    coerceInputValues = true
    explicitNulls = false
    encodeDefaults = false
}
