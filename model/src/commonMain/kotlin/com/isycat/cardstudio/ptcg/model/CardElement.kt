package com.isycat.cardstudio.ptcg.model

/**
 * The parts of a card that are drawn, picked in the preview and printed on layers. Each goes on its [defaultTags]
 * unless the card says otherwise ([PtcgCard.layers]). The tags are cardSTUDIO's layer tags: every element with a tag
 * lands on that tag's image, so "White" is the white-ink layer and "Color" the colour print.
 *
 * The defaults put the name, HP, type symbol, moves, weakness, resistance, retreat and the small print in the bottom
 * left on both layers, so they print bright over the white ink; the rest is colour only, the copyright line too, as
 * its black ink needs no white under it. The frame's own wording (the words printed in the frame picture) is white
 * only, as the frame already prints it in colour.
 */
enum class CardElement(val id: String, val displayName: String, val defaultTags: List<String>) {
    BACKGROUND("background", "Background", COLOR_ONLY),
    ART("art", "Artwork", COLOR_ONLY),
    FRAME("frame", "Frame", COLOR_ONLY),

    /** The words printed in the frame picture (`weakness`, `resistance`, `retreat`), for the white ink under them. */
    FRAME_WORDING("frame-wording", "Frame wording", WHITE_ONLY),
    NAME("name", "Name", WHITE_AND_COLOR),
    HP("hp", "HP", WHITE_AND_COLOR),
    TYPE("type", "Type symbol", WHITE_AND_COLOR),
    EVOLVES_FROM("evolves-from", "Evolves from", COLOR_ONLY),
    EVOLVES_FROM_ART("evolves-from-art", "Evolves-from picture", COLOR_ONLY),
    TAG("tag", "Tag line", COLOR_ONLY),

    /** The battle style marks (Single, Rapid, Fusion Strike), whose printed words want white ink under them. */
    BATTLE_STYLES("battle-styles", "Battle style marks", WHITE_AND_COLOR),
    DEX("dex", "Pokédex line", COLOR_ONLY),
    MOVES("moves", "Moves", WHITE_AND_COLOR),
    EFFECT("effect", "Effect text", WHITE_AND_COLOR),
    WEAKNESS("weakness", "Weakness", WHITE_AND_COLOR),
    RESISTANCE("resistance", "Resistance", WHITE_AND_COLOR),
    RETREAT("retreat", "Retreat", WHITE_AND_COLOR),
    ILLUSTRATOR("illustrator", "Illustrator", WHITE_AND_COLOR),
    REGULATION("regulation", "Regulation mark", WHITE_AND_COLOR),
    SET("set", "Set symbol", WHITE_AND_COLOR),
    NUMBER("number", "Card number", WHITE_AND_COLOR),
    RARITY("rarity", "Rarity symbol", WHITE_AND_COLOR),
    FLAVOR("flavor", "Flavour text", COLOR_ONLY),

    /** The copyright line along the bottom, which the plugin draws in place of the one printed in the frame picture. */
    COPYRIGHT("copyright", "Copyright line", COLOR_ONLY),
    ;

    companion object {
        fun of(id: String): CardElement? = entries.firstOrNull { it.id == id }
    }
}

/** cardSTUDIO's built-in layer tag names, as the sheet shows them. */
object LayerTags {
    const val COLOR = "Color"
    const val WHITE = "White"
}

private val COLOR_ONLY = listOf(LayerTags.COLOR)
private val WHITE_ONLY = listOf(LayerTags.WHITE)
private val WHITE_AND_COLOR = listOf(LayerTags.WHITE, LayerTags.COLOR)
