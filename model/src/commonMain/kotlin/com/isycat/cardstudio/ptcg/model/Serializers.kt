package com.isycat.cardstudio.ptcg.model

import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerializationException
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder

/*
 * The compact forms .ptcgcard files write, so a card reads like what's printed on it:
 *   type: psychic          (a type by name; a code or an alias like `dark` reads too)
 *   weakness: darkness x2  (the types, then the amount as typed)
 */

/** A type as its slug (`psychic`). */
object EnergyTypeSerializer : KSerializer<EnergyType> {
    override val descriptor: SerialDescriptor = PrimitiveSerialDescriptor("ptcg.EnergyType", PrimitiveKind.STRING)

    override fun serialize(encoder: Encoder, value: EnergyType) = encoder.encodeString(value.slug)

    override fun deserialize(decoder: Decoder): EnergyType {
        val text = decoder.decodeString()
        return EnergyType.parse(text) ?: throw SerializationException("'$text' isn't a Pokémon type")
    }
}

/** A weakness or resistance as one line: its types by name, then its amount as typed (`darkness x2`, `fighting -30`). */
object TypedAmountSerializer : KSerializer<TypedAmount> {
    override val descriptor: SerialDescriptor = PrimitiveSerialDescriptor("ptcg.TypedAmount", PrimitiveKind.STRING)

    override fun serialize(encoder: Encoder, value: TypedAmount) =
        encoder.encodeString((value.types.map { it.slug } + listOfNotNull(value.amount.trim().ifEmpty { null })).joinToString(" "))

    override fun deserialize(decoder: Decoder): TypedAmount = parse(decoder.decodeString())

    /** Reads `darkness x2`: every word that names a type is a type, the rest is the amount. */
    fun parse(text: String): TypedAmount {
        val words = text.split(' ', ',', '\t').filter { it.isNotBlank() }
        val (types, amount) = words.partition { EnergyType.parse(it) != null }
        return TypedAmount(types.mapNotNull(EnergyType::parse), amount.joinToString(""))
    }
}
