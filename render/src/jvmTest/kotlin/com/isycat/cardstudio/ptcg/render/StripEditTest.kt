package com.isycat.cardstudio.ptcg.render

import com.isycat.cardstudio.ptcg.model.CardElement
import com.isycat.cardstudio.ptcg.model.CardInfo
import com.isycat.cardstudio.ptcg.model.Design
import com.isycat.cardstudio.ptcg.model.Misc
import com.isycat.cardstudio.ptcg.model.PtcgCard
import com.isycat.cardstudio.ptcg.render.layout.CardViewer
import com.isycat.cardstudio.ptcg.render.layout.DesignCatalog
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * The frame's outer border strip edited where it's printed, on drawn frame layers ([TestFrames]): clicked along each side
 * and nowhere inside the card, and its own settings ([Misc.stripOpacity] and the rest) changing it and no other layer;
 * and the copyright line, left off, still clicked where it would print.
 */
class StripEditTest {
    private val era = DesignCatalog.bundled.eras.first { "scarlet" in it }
    private val card = PtcgCard(
        design = DesignCatalog.bundled.normalise(Design(era = era, type = "psychic", subtype = "basic")),
        name = "Espurr",
        hp = "60",
    )
    private val viewer = CardViewer(TestFrames.pack(card).images())

    @Test
    fun `the border strip is clicked along each side and nowhere inside the card`() {
        val scene = CardScene.of(card, viewer)
        val hits = scene.hits
        val (w, h) = scene.size.width to scene.size.height
        for (side in SIDES) assertNotNull(hits.of("strip:$side"), "the strip's $side side")
        assertEquals("strip:left", hits.at(2f, h / 2)?.id)
        assertEquals("strip:right", hits.at(w - 2f, h / 2)?.id)
        assertEquals("strip:bottom", hits.at(w / 2, h - 2f)?.id)
        assertTrue(hits.at(w / 2, h / 2)?.id?.startsWith("strip") != true, "the middle of the card isn't the strip")
        // Each side's box is a band, not the card.
        for (side in SIDES) {
            val box = hits.of("strip:$side")!!
            assertTrue(minOf(box.width, box.height) < minOf(w, h) / 4, "the $side band is ${box.width} x ${box.height}")
        }
    }

    /** An opaque strip's ink is known without drawing it; one barely see-through is drawn to find it. Both are the same. */
    @Test
    fun `the border strip's outline is the ink it draws`() {
        val known = CardScene.of(card, viewer)
        val drawn = CardScene.of(card.copy(misc = Misc(stripOpacity = 0.99)), viewer)
        for (side in SIDES) assertEquals(assertNotNull(drawn.inkOf("strip:$side")), known.inkOf("strip:$side"), side)
    }

    @Test
    fun `the strip's own settings change the strip and no other layer`() {
        val plain = assertNotNull(viewer.build(card).frameLayers)
        val set = assertNotNull(
            viewer.build(
                card.copy(misc = Misc(stripOpacity = 0.4, stripHue = 40.0, stripSaturation = 0.0, stripBrightness = 1.3)),
            ).frameLayers,
        )
        val plainStrip = assertNotNull(plain.strip)
        val setStrip = assertNotNull(set.strip)
        assertEquals(1.0, plainStrip.opacity)
        assertEquals(0.4, setStrip.opacity)
        assertEquals(plainStrip.colorFilters.size + 1, setStrip.colorFilters.size)
        assertEquals(plain.parts.colorFilters.size, set.parts.colorFilters.size)
        assertEquals(1.0, set.parts.opacity)
        assertEquals(plain.fill?.colorFilters?.size, set.fill?.colorFilters?.size)
    }

    @Test
    fun `a copyright line left off prints nothing but is still clicked where it would print`() {
        val shown = CardScene.of(card, viewer)
        val printed = assertNotNull(shown.hits.of("copyright"), "the copyright line is printed")
        val hidden = CardScene.of(card.copy(info = CardInfo(hideCopyright = true)), viewer)
        val kept = assertNotNull(hidden.hits.of("copyright"), "the copyright line left off is still clicked")
        assertEquals(printed.left, kept.left, 1f)
        assertEquals(printed.top, kept.top, 1f)
        assertNull(hidden.parts.firstOrNull { it.element == CardElement.COPYRIGHT }, "nothing is printed")
    }

    private companion object {
        val SIDES = listOf("left", "top", "right", "bottom")
    }
}
