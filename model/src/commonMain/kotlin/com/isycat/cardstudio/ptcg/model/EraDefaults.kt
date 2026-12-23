package com.isycat.cardstudio.ptcg.model

/**
 * The small marks each era prints when a card leaves the choice to it (null in [Misc.raritySymbol],
 * [Misc.setSymbol] and [Misc.regulationMark]): each era's defaults.
 */
object EraDefaults {
    /** The era's own picture for that mark (the set symbol of its time), which the asset pack supplies. */
    const val ERA_PICTURE = "era"

    /** [battleStyles]: whether the era's cards print battle style marks (Single, Rapid and Fusion Strike). */
    data class Marks(val raritySymbol: String, val setSymbol: String, val regulationMark: String, val battleStyles: Boolean = false)

    private val OLDER = Marks(raritySymbol = "rare", setSymbol = ERA_PICTURE, regulationMark = "none")

    private val BY_ERA =
        mapOf(
            "scarlet-and-violet" to Marks(raritySymbol = "rare", setSymbol = "rectangle", regulationMark = "rectangle"),
            "pocket" to Marks(raritySymbol = ERA_PICTURE, setSymbol = "none", regulationMark = "none"),
            "sword-and-shield" to Marks(raritySymbol = "rare", setSymbol = ERA_PICTURE, regulationMark = "octagon", battleStyles = true),
            "prototype" to Marks(raritySymbol = "none", setSymbol = "none", regulationMark = "none"),
        )

    fun of(era: String): Marks = BY_ERA[era] ?: OLDER
}
