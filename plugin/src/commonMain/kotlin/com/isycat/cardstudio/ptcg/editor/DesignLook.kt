package com.isycat.cardstudio.ptcg.editor

import com.isycat.cardstudio.ptcg.model.CardKind
import com.isycat.cardstudio.ptcg.model.EnergyType
import com.isycat.cardstudio.ptcg.model.EraDefaults
import com.isycat.cardstudio.ptcg.model.PtcgCard
import com.isycat.cardstudio.ptcg.render.CopyrightLine
import com.isycat.cardstudio.ptcg.render.layout.DesignCatalog
import com.isycat.cardstudio.ptcg.render.layout.Styles

/**
 * What a card's design prints, read from its merged styles: which texts it has a place for, so the panels offer only
 * those, and the era's type pictures for the type symbols in text fields. [copyright] is the copyright line its frame
 * prints, which the card can reword, or null when it prints none the plugin knows.
 */
class DesignLook(private val styles: Styles, private val card: PtcgCard, val copyright: String? = null) {
    private fun visible(key: String) = styles[key].isVisible && styles.has(key)

    // Trainers' designs keep a place for HP and attacks for the few that have them (fossils); the rest never do.
    private val trainerWithStats = card.kind != CardKind.TRAINER || card.design.variation == "fossil"

    val prefix: Boolean get() = styles["name"]["subname"].bool("isVisible")
    val suffix: Boolean get() = styles["name"]["surname"].let { it.bool("isVisible") && !it.bool("isLevel") }

    /** Whether the design prints a level after the name (`LV.76`), where others print a suffix. */
    val level: Boolean get() = styles["name"]["surname"].let { it.bool("isVisible") && it.bool("isLevel") }
    val hp: Boolean get() = visible("hp") && trainerWithStats
    val evolvesFrom: Boolean get() = visible("prevolveName")
    val evolvesFromArt: Boolean get() = visible("prevolveImage")
    val tag: Boolean get() = visible("megaTag") || visible("genericTag") || visible("speciesTag")
    val dex: Boolean get() = visible("dexStats")

    /**
     * Whether the design's era prints battle style marks (Sword & Shield); on others a card can still have them, set
     * under Misc, as they're drawn in the same place.
     */
    val battleStyles: Boolean get() = EraDefaults.of(card.design.era).battleStyles && visible("battleStyles")
    val moves: Boolean get() = visible("moves") && trainerWithStats
    val effect: Boolean get() = visible("description") && card.kind != CardKind.POKEMON
    val weakness: Boolean get() = visible("weakness")
    val resistance: Boolean get() = visible("resistance")
    val retreat: Boolean get() = visible("retreatCost")
    val illustrator: Boolean get() = visible("illustrator")
    val regulation: Boolean get() = visible("regulationMark")
    val setSymbol: Boolean get() = visible("setIcon")
    val number: Boolean get() = visible("setNumerals")
    val flavor: Boolean get() = visible("flavorText")
    val typeSymbol: Boolean get() = visible("typeImage")

    /** How many type symbols the design has room for; most have one, some energies print a row. */
    val typeSymbolMax: Int get() = styles["typeImage"].num("maxAmount", 1.0).toInt()

    /** The address of the era's picture for [type] in text, if the era has one. */
    fun typeIcon(type: EnergyType): String? = styles["typeIcons"]["map"].str("${type.ordinal + 1}")

    companion object {
        /** [card]'s design as the catalogue draws it. */
        fun of(card: PtcgCard, catalog: DesignCatalog = DesignCatalog.bundled): DesignLook {
            val ids = catalog.ids(card)
            return DesignLook(catalog.styles(ids), card, CopyrightLine.of(catalog.templateUrl(ids))?.text)
        }
    }
}
