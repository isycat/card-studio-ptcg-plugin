package com.isycat.cardstudio.ptcg.editor

import com.isycat.cardstudio.ptcg.model.CardKind
import com.isycat.cardstudio.ptcg.model.Design
import com.isycat.cardstudio.ptcg.model.PtcgCard
import com.isycat.cardstudio.ptcg.render.layout.DesignCatalog
import kotlin.concurrent.Volatile

/**
 * The design pickers' choices, from the designs the catalogue offers. The choices form a cascade, in the order the
 * panel shows them: era, kind, type, second type, subtype (for a Pokémon, its stage and mechanic), variation, rarity.
 * Each picker offers what exists under the choices above it, and picking one keeps as much of the rest as still exists
 * ([with]), so the card is always on a design there's a frame for. The look (variation and rarity) is freer: any the
 * era has for the type goes with any stage and mechanic, borrowing the frame of the nearest card that has it
 * ([DesignCatalog.borrowedFrame]), so a Mega ex can have the 30th Futuristic frame.
 */
class DesignChoices(val catalog: DesignCatalog = DesignCatalog.bundled) {
    /** One picker of the cascade, and how it reads and sets its part of a design. */
    enum class Field(val category: String?, val get: (Design) -> Any?) {
        ERA("baseSets", { it.era }),
        KIND(null, { it.kind }),
        TYPE("types", { it.type }),
        DUAL_TYPE("types", { it.dualType }),
        SUBTYPE("subtypes", { it.subtype }),
        VARIATION("variations", { it.variation }),
        RARITY("rarities", { it.rarity }),
    }

    private val designs = catalog.designs

    /** The values [field] can take for [design]: those of the designs that match it in every field above [field]. */
    fun options(design: Design, field: Field): List<Any?> {
        val (of, before) = offered
        val known = if (of == design) before else emptyMap()
        return known[field] ?: found(design, field).also { offered = design to known + (field to it) }
    }

    // What was found for the design asked about last: the panel asks for the same again at every change of the card.
    @Volatile
    private var offered: Pair<Design?, Map<Field, List<Any?>>> = null to emptyMap()

    private fun found(design: Design, field: Field): List<Any?> {
        // A look is offered when the era has it for the type at any stage (a rarity, with the chosen variation).
        val above = when (field) {
            Field.VARIATION -> LOOK_BASIS
            Field.RARITY -> LOOK_BASIS + Field.VARIATION
            else -> Field.entries.take(field.ordinal)
        }
        val values = designs.filter { d -> above.all { it.get(d) == it.get(design) } }.map(field.get).distinct()
        return when (field) {
            Field.ERA -> catalog.eras.filter { it in values }
            Field.KIND -> CardKind.entries.filter { it in values }
            // Unset first, then the catalogue's own order.
            else -> values.sortedWith(compareBy({ it != null }, { order(field, it as String?) }))
        }
    }

    /**
     * [design] with [field] set to [value]: the offered design that has it and the same choices above it, keeping as
     * many of the choices below it as it can (the type and stage before the rest), and plain ones where it can't.
     */
    fun with(design: Design, field: Field, value: Any?): Design {
        val above = Field.entries.take(field.ordinal)
        val candidates = designs.filter { d -> field.get(d) == value && above.all { it.get(d) == it.get(design) } }
        if (candidates.isEmpty()) {
            // A look no card has here: borrowed, giving up the other look (a rarity the variation lacks) if it must.
            val picked = set(design, field, value)
            return listOf(picked, picked.copy(rarity = null)).map(catalog::resolve).firstOrNull { field.get(it) == value }
                ?: catalog.resolve(picked)
        }
        val best = candidates.maxBy { d ->
            Field.entries.drop(field.ordinal + 1).sumOf { f -> if (f.get(d) == f.get(design)) WEIGHTS.getValue(f) else 0 } +
                (if (d.variation == null && d.rarity == null && d.dualType == null) 1 else 0)
        }
        if (field in LOOK) return best
        // The look stays when it can, on a borrowed frame where no card has it at the new stage.
        val kept = best.copy(variation = design.variation, rarity = design.rarity)
        return if (kept != best && catalog.resolve(kept) == kept) kept else best
    }

    /**
     * Whether the design panel offers a Pokémon [card] a frame other than its [type]'s. Every type's frame is a picture
     * of its own, so on a design that has a frame for every type the era has, the type picker already picks the frame
     * and a Frame picker changes nothing the type picker doesn't. It's offered where the design lacks a frame for some
     * of the era's types (the futuristic look comes in six), so such a type can borrow one, and on a card that already
     * has another type's frame, so it can go back.
     */
    fun frameMatters(card: PtcgCard, type: String): Boolean {
        if (card.design.kind != CardKind.POKEMON) return false
        if (type != card.design.type) return true
        val design = card.design
        val eraTypes = designs.filter { it.era == design.era && it.kind == design.kind }.map { it.type }.toSet()
        val lookTypes = designs.filter { it.copy(type = design.type) == design.copy(dualType = it.dualType) }.map { it.type }.toSet()
        return !lookTypes.containsAll(eraTypes)
    }

    /** What the catalogue calls [value] of [field]. */
    fun label(field: Field, value: Any?): String = when {
        value == null -> NONE
        value is CardKind -> value.displayName
        else -> field.category?.let { catalog.displayName(it, value as String) } ?: value.toString()
    }

    private fun order(field: Field, value: String?): Int = field.category?.let { catalog.idOf(it, value)?.toIntOrNull() } ?: Int.MAX_VALUE

    private fun set(design: Design, field: Field, value: Any?): Design = when (field) {
        Field.ERA -> design.copy(era = value as String)
        Field.KIND -> design.copy(kind = value as CardKind)
        Field.TYPE -> design.copy(type = value as String)
        Field.DUAL_TYPE -> design.copy(dualType = value as String?)
        Field.SUBTYPE -> design.copy(subtype = value as String?)
        Field.VARIATION -> design.copy(variation = value as String?)
        Field.RARITY -> design.copy(rarity = value as String?)
    }

    /**
     * A Pokémon's subtype as the panel splits it, so the mechanics aren't hidden in a long list of stages: its
     * [mechanic] (`ex`, `ex-mega`, `gx`, or a whole subtype with no stage of its own, like `v`), null for none, and its
     * [stage] (`basic`, `stage-1`, `stage-2`), null when the mechanic has none.
     */
    data class StageParts(val mechanic: String?, val stage: String?) {
        /** The subtype these make. */
        val subtype: String? get() = if (mechanic == null || stage == null) mechanic ?: stage else "$mechanic-$stage"
    }

    /** The mechanics [design]'s era, kind and types offer, none first. */
    fun mechanics(design: Design): List<String?> = subtypes(design).map { split(it).mechanic }.distinct()

    /** The stages [design]'s mechanic comes in. */
    fun stages(design: Design): List<String?> {
        val mechanic = split(design.subtype).mechanic
        return subtypes(design).map(::split).filter { it.mechanic == mechanic }.map { it.stage }.distinct()
    }

    /** [design] with [mechanic], keeping its stage where the mechanic has it, and its first stage where not. */
    fun withMechanic(design: Design, mechanic: String?): Design {
        val stage = split(design.subtype).stage
        val offered = subtypes(design).filter { split(it).mechanic == mechanic }
        val subtype = offered.firstOrNull { split(it).stage == stage } ?: offered.firstOrNull() ?: return design
        return with(design, Field.SUBTYPE, subtype)
    }

    /** [design] at [stage], with the same mechanic. */
    fun withStage(design: Design, stage: String?): Design =
        with(design, Field.SUBTYPE, StageParts(split(design.subtype).mechanic, stage).subtype)

    /** A mechanic's name: `ex`, `Mega ex`, `GX`, or the whole subtype's (`VMax`). */
    fun mechanicLabel(mechanic: String?): String = MECHANICS[mechanic] ?: label(Field.SUBTYPE, mechanic)

    private fun subtypes(design: Design): List<String?> = options(design, Field.SUBTYPE).map { it as String? }

    companion object {
        /** What an unset choice is called. */
        const val NONE = "None"

        private val LOOK = setOf(Field.VARIATION, Field.RARITY)
        private val LOOK_BASIS = listOf(Field.ERA, Field.KIND, Field.TYPE)

        private val STAGED = Regex("(?:(ex-mega|ex|gx)-)?(basic|stage-1|stage-2)")
        private val MECHANICS = mapOf(null to NONE, "ex" to "ex", "ex-mega" to "Mega ex", "gx" to "GX")

        /** [subtype] split into its mechanic and stage ([StageParts]). */
        fun split(subtype: String?): StageParts {
            val m = subtype?.let(STAGED::matchEntire) ?: return StageParts(subtype, null)
            return StageParts(m.groupValues[1].ifEmpty { null }, m.groupValues[2])
        }

        // How much keeping each choice is worth when another changes: the type and stage say most about the card.
        private val WEIGHTS =
            mapOf(
                Field.ERA to 128,
                Field.KIND to 64,
                Field.TYPE to 32,
                Field.SUBTYPE to 16,
                Field.DUAL_TYPE to 8,
                Field.VARIATION to 4,
                Field.RARITY to 2,
            )
    }
}
