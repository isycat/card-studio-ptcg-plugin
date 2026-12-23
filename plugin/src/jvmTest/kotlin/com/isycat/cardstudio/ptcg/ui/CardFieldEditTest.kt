package com.isycat.cardstudio.ptcg.ui

import com.isycat.cardstudio.ptcg.model.PtcgCard
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Which of the renderer's fields open an editor on the card ([editsOnCard]). */
class CardFieldEditTest {
    private val card = PtcgCard()

    @Test
    fun `the border strip is edited on the card from every side`() {
        for (side in listOf("left", "top", "right", "bottom")) assertTrue(editsOnCard(card, "strip:$side"), side)
    }

    @Test
    fun `the copyright line is edited on the card, and the frame isn't`() {
        assertTrue(editsOnCard(card, "copyright"))
        assertFalse(editsOnCard(card, "frame"))
        assertFalse(editsOnCard(card, "stripes"))
    }
}
