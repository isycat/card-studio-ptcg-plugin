package com.isycat.cardstudio.ptcg.ui

import com.isycat.cardstudio.kit.ui.PartMap
import com.isycat.cardstudio.kit.ui.PicturePanelKeys

/** Where each part of the card is edited, as the kit's [com.isycat.cardstudio.kit.ui.PartFields] looks it up. */
object Parts : PartMap {
    /**
     * The part whose field edits [part] as the scene names it: the frame and background are chosen by the design,
     * the type symbol and rarity mark by their pickers.
     */
    override fun fieldOf(part: String): String = when (part) {
        "background", "frame" -> "frame"
        else -> part
    }

    /** Whether picking [field] focuses it; a move's or picture's box is only scrolled to and outlined. */
    override fun focusesOnPick(field: String): Boolean = !WHOLE_ITEM.matches(field)

    private val WHOLE_ITEM = Regex("(move|art):\\d+")

    /** The panel section [part] is edited in. */
    override fun sectionOf(part: String): String = when {
        part.startsWith("move:") -> Sections.MOVES
        part.startsWith("art:") -> Sections.ART
        part.startsWith("name:") -> Sections.CARD
        else ->
            when (part) {
                "frame", "type", "rarity" -> Sections.DESIGN
                "name", "hp", "evolves-from", "tag", "dex" -> Sections.CARD
                "effect" -> Sections.EFFECT
                "weakness", "resistance", "retreat" -> Sections.STATS
                "illustrator", "regulation", "set", "number", "flavor", "copyright" -> Sections.INFO
                else -> Sections.MISC
            }
    }
}

/** The panels' sections, by id. */
object Sections {
    const val DESIGN = "design"
    const val ART = PicturePanelKeys.ARTWORK
    const val VARIATION = "variation"
    const val CARD = "card"
    const val MOVES = "moves"
    const val EFFECT = "effect"
    const val STATS = "stats"
    const val INFO = "info"
    const val MISC = "misc"
}
