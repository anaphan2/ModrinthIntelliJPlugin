package dev.modrinthkt.model

import kotlinx.serialization.KSerializer
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder

/** An enum whose JSON representation is a fixed string. */
interface WireEnum {
    /** The exact string used on the wire, e.g. `"client_and_server"`. */
    val wire: String
}

/**
 * Serializer for [WireEnum]s that never fails on values it does not know: new values added by Modrinth
 * decode to [fallback] (conventionally `UNKNOWN`) instead of breaking the whole response.
 */
abstract class WireEnumSerializer<E>(
    serialName: String,
    entries: List<E>,
    private val fallback: E,
) : KSerializer<E> where E : Enum<E>, E : WireEnum {

    private val byWire: Map<String, E> = entries.associateBy { it.wire }

    override val descriptor: SerialDescriptor = PrimitiveSerialDescriptor(serialName, PrimitiveKind.STRING)

    override fun deserialize(decoder: Decoder): E = byWire[decoder.decodeString()] ?: fallback

    override fun serialize(encoder: Encoder, value: E) {
        encoder.encodeString(value.wire)
    }
}
