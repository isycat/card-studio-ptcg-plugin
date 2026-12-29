package com.isycat.cardstudio.ptcg.render

import com.isycat.cardstudio.kit.pictures.alphaOf
import com.isycat.cardstudio.ptcg.model.CardElement
import com.isycat.cardstudio.ptcg.model.CardInfo
import com.isycat.cardstudio.ptcg.model.Design
import com.isycat.cardstudio.ptcg.model.Misc
import com.isycat.cardstudio.ptcg.model.PtcgCard
import com.isycat.cardstudio.ptcg.render.layout.CardViewer
import com.isycat.cardstudio.ptcg.render.layout.DesignCatalog
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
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
        for ((x, y) in listOf(
            2f to h / 2,
            w - 2f to h / 2,
            w / 2 to 2f,
            w / 4 to h - 2f,
        )) {
            assertEquals("strip", hits.at(x, y)?.id, "$x, $y")
        }
        assertTrue(hits.at(w / 2, h / 2)?.id != "strip", "the middle of the card isn't the strip")
        assertEquals("copyright", hits.of("copyright")!!.let { hits.at((it.left + it.right) / 2, (it.top + it.bottom) / 2) }?.id)
        assertEquals(1, hits.fields.count { it.label == hits.of("strip")!!.label }, "the strip is one area")
    }

    /** The outline is the card's edge and the strip's own inner edge: nothing of the card's face. */
    @Test
    fun `the border strip's outline is the ink it draws`() {
        val scene = CardScene.of(card, viewer)
        val field = scene.hits.of("strip")!!
        val hole = assertNotNull(field.hole)
        val strip = assertNotNull(viewer.build(card).frameLayers?.strip?.image)
        val scale = strip.width / scene.size.width
        fun drawn(x: Float, y: Float) = alphaOf(strip, (x * scale).toInt(), (y * scale).toInt(), 1, 1)!![0].toInt() != 0
        val (across, down) = scene.size.width / 2 to scene.size.height / 2
        assertEquals(listOf(0f, 0f, scene.size.width, scene.size.height), listOf(field.left, field.top, field.right, field.bottom))
        val inside = listOf(hole.left - 1 to down, hole.right + 1 to down, across to hole.top - 1, across to hole.bottom + 1)
        val past = listOf(hole.left + 1 to down, hole.right - 1 to down, across to hole.top + 1, across to hole.bottom - 1)
        for ((x, y) in inside) assertTrue(drawn(x, y), "the strip reaches $x, $y")
        for ((x, y) in past) assertFalse(drawn(x, y), "the strip stops before $x, $y")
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
}
