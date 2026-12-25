package com.isycat.cardstudio.ptcg.render

import androidx.compose.ui.graphics.asSkiaBitmap
import com.isycat.cardstudio.ptcg.model.ArtLayer
import com.isycat.cardstudio.ptcg.model.ArtPlacement
import com.isycat.cardstudio.ptcg.model.Design
import com.isycat.cardstudio.ptcg.model.LayerTags
import com.isycat.cardstudio.ptcg.model.Misc
import com.isycat.cardstudio.ptcg.model.PtcgCard
import com.isycat.cardstudio.ptcg.render.layout.CardViewer
import com.isycat.cardstudio.ptcg.render.layout.DesignCatalog
import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.ColorType
import org.jetbrains.skia.ImageInfo
import org.jetbrains.skia.Paint
import org.jetbrains.skia.Rect
import org.jetbrains.skia.Surface
import kotlin.math.abs
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The border strip left out (Omit frame) or see-through (its opacity): the border prints the strip at its opacity and
 * nothing else, so what's under the strip (the background colour, the pictures behind the frame and over the face, the
 * frame's fill) is erased there, on every layer and in the layered file; what's over the border stays. At full opacity
 * the card is drawn as before, and just under it differs by no more than rounding. Drawn on frame layers made here: a
 * yellow strip whose inner edge fades out over [SOFT] pixels, a green fill, a black name bar.
 */
class BorderCutTest {
    @BeforeTest
    fun graphics() = useComposeGraphics()

    private val w = DesignCatalog.CARD_WIDTH.toInt()
    private val h = DesignCatalog.CARD_HEIGHT.toInt()

    private fun layer(draw: (org.jetbrains.skia.Canvas) -> Unit) = Surface.makeRasterN32Premul(w, h).run {
        draw(canvas)
        makeImageSnapshot()
    }

    // Opaque for BAND pixels from each edge, then fading to nothing over the next SOFT pixels.
    private val strip = layer { c ->
        for (d in 0 until BAND + SOFT) {
            val alpha = if (d < BAND) OPAQUE else OPAQUE * (BAND + SOFT - d) / (SOFT + 1)
            val paint = Paint().apply {
                color = (alpha shl ALPHA_SHIFT) or (YELLOW and RGB)
                mode = org.jetbrains.skia.PaintMode.STROKE
                strokeWidth = 1f
            }
            c.drawRect(Rect.makeLTRB(d + HALF, d + HALF, w - d - HALF, h - d - HALF), paint)
        }
    }
    private val fill = layer { c -> c.clear(GREEN) }
    private val parts = layer { c -> c.drawRect(Rect.makeLTRB(0f, BAR_TOP, w.toFloat(), BAR_BOTTOM), Paint().apply { color = BLACK }) }
    private val art = layer { c -> c.clear(BLUE) }
    private val pictures = mapOf("strip.png" to strip, "fill.png" to fill, "parts.png" to parts, "art.png" to art)
    private val viewer = CardViewer(
        { src -> pictures[src] },
        layerIndex = { FrameLayerIndex.Layers(strip = "strip.png", fill = "fill.png", parts = "parts.png") },
    )

    private val card = PtcgCard(
        design = Design(type = "grass", subtype = "basic"),
        art = listOf(ArtLayer("art.png", placement = ArtPlacement.BEHIND_FRAME), ArtLayer("art.png", placement = ArtPlacement.OVER_FACE)),
        misc = Misc(background = "#FF0000"),
    )

    private fun with(misc: Misc.() -> Misc, of: PtcgCard = card) = of.copy(misc = of.misc.misc())

    // [card] drawn at the card's own size ([tag]: one layer of it, as a white-ink mask for the white layer), straight RGBA.
    private fun pixels(card: PtcgCard, tag: String? = null): ByteArray {
        val image = CardExport.draw(CardScene.of(card, viewer), h, tag, asMask = tag == LayerTags.WHITE)
        val info = ImageInfo(w, h, ColorType.RGBA_8888, ColorAlphaType.UNPREMUL)
        return image.asSkiaBitmap().readPixels(info, w * BYTES, 0, 0)!!
    }

    private fun ByteArray.at(x: Int, y: Int, channel: Int) = this[(y * w + x) * BYTES + channel].toInt() and OPAQUE

    @Test
    fun `left out, the border is unprinted on every layer and nothing under it shows`() {
        val omitted = with({ copy(omitFrame = true) })
        for (tag in listOf(null, LayerTags.COLOR, LayerTags.WHITE)) {
            val px = pixels(omitted, tag)
            for ((x, y) in BORDER) assertEquals(0, px.at(x, y, ALPHA), "$tag at $x,$y")
        }
        // The face and what the frame prints over it stay.
        assertEquals(OPAQUE, pixels(omitted, LayerTags.COLOR).at(w / 2, h / 2, ALPHA), "inside")
        val px = pixels(omitted)
        assertEquals(0, px.at(w / 2, (BAR_TOP + BAR_BOTTOM).toInt() / 2, RED), "the name bar is printed")
        // Where the strip fades out, what's under it is erased as much as the strip covers.
        val x = BAND + SOFT / 2
        val covered = strip.peekAlpha(x, h / 2)
        assertTrue(abs(px.at(x, h / 2, ALPHA) - (OPAQUE - covered)) <= 1, "${px.at(x, h / 2, ALPHA)} vs ${OPAQUE - covered}")
    }

    @Test
    fun `see-through, the border is the strip at its opacity over nothing`() {
        val px = pixels(with({ copy(stripOpacity = 0.4) }))
        for ((x, y) in BORDER) {
            assertTrue(abs(px.at(x, y, ALPHA) - (OPAQUE * 0.4).toInt()) <= 1, "alpha ${px.at(x, y, ALPHA)} at $x,$y")
            for ((c, v) in listOf(RED to 0xF5, GREEN_CHANNEL to 0xD5, BLUE_CHANNEL to 0x47)) {
                assertTrue(abs(px.at(x, y, c) - v) <= 2, "channel $c ${px.at(x, y, c)} at $x,$y")
            }
        }
        assertEquals(OPAQUE, px.at(w / 2, h / 2, ALPHA))
    }

    @Test
    fun `a picture placed over the border still prints there with the strip left out`() {
        val over = card.copy(art = listOf(ArtLayer("art.png", placement = ArtPlacement.OVER_BORDER)))
        val px = pixels(with({ copy(omitFrame = true) }, over))
        for ((x, y) in BORDER) {
            assertEquals(OPAQUE, px.at(x, y, ALPHA))
            assertEquals(BLUE and BYTE_MASK, px.at(x, y, BLUE_CHANNEL))
        }
    }

    @Test
    fun `at full opacity the card is as before, and just under it differs by rounding only`() {
        val full = pixels(card)
        val nearly = pixels(with({ copy(stripOpacity = 0.999) }))
        val most = full.indices.maxOf { abs((full[it].toInt() and OPAQUE) - (nearly[it].toInt() and OPAQUE)) }
        assertTrue(most <= 2, "differs by $most levels")
    }

    @Test
    fun `in the layered file, each part under the strip is erased where the strip is`() {
        val scene = CardScene.of(with({ copy(omitFrame = true) }), viewer)
        val drawn = CardExport.drawParts(scene, h)
        val under = drawn.filter { it.part.underBorder }
        assertTrue(under.map { it.part.key }.containsAll(listOf("art:0", "art:1", CardScene.BODY)), "${under.map { it.part.key }}")
        for (part in under) {
            // Cut to what it draws: nothing within the opaque band.
            assertTrue(part.x >= BAND && part.y >= BAND && part.x + part.width <= w - BAND, "${part.part.key}: ${part.x},${part.y}")
        }
    }

    // A tab of the frame's own, printed onto the band in the strip, as its prints layer has it (the strip's pixels there).
    private val prints =
        layer { c -> c.drawRect(Rect.makeLTRB(0f, TAB_TOP, BAND.toFloat(), TAB_BOTTOM), Paint().apply { color = RED_TAB }) }
    private val printed = CardViewer(
        { src -> (pictures + ("prints.png" to prints))[src] },
        layerIndex = { FrameLayerIndex.Layers(strip = "strip.png", fill = "fill.png", parts = "parts.png", prints = "prints.png") },
    )

    @Test
    fun `left out, what the frame prints onto the band stays whole and the rest of the band goes`() {
        val omitted = with({ copy(omitFrame = true) })
        val image = CardExport.draw(CardScene.of(omitted, printed), h, null, asMask = false)
        val px = image.asSkiaBitmap().readPixels(ImageInfo(w, h, ColorType.RGBA_8888, ColorAlphaType.UNPREMUL), w * BYTES, 0, 0)!!
        val y = ((TAB_TOP + TAB_BOTTOM) / 2).toInt()
        assertEquals(OPAQUE, px.at(BAND / 2, y, ALPHA), "the tab is printed")
        assertEquals(OPAQUE, px.at(BAND / 2, y, RED), "the tab is red")
        assertEquals(0, px.at(BAND / 2, y, GREEN_CHANNEL), "the tab is red")
        for ((x, yy) in BORDER) assertEquals(0, px.at(x, yy, ALPHA), "the band is unprinted at $x,$yy")
        // With the strip in, the prints aren't drawn: the card is as it was without them.
        val drawn = CardExport.draw(CardScene.of(card, printed), h, null, asMask = false)
            .asSkiaBitmap().readPixels(ImageInfo(w, h, ColorType.RGBA_8888, ColorAlphaType.UNPREMUL), w * BYTES, 0, 0)!!
        assertTrue(drawn.contentEquals(pixels(card)), "the strip in, the prints change nothing")
    }

    // The strip with that tab printed on it, as the frames' own strips have their elements' pieces.
    private val tabbed = layer { c ->
        c.drawImage(strip, 0f, 0f)
        c.drawImage(prints, 0f, 0f)
    }
    private fun tabbedViewer(withPrints: Boolean) = CardViewer(
        { src -> (pictures + ("strip.png" to tabbed) + ("prints.png" to prints))[src] },
        layerIndex = {
            FrameLayerIndex.Layers(strip = "strip.png", fill = "fill.png", parts = "parts.png", prints = "prints.png".takeIf { withPrints })
        },
    )

    private fun drawn(card: PtcgCard, viewer: CardViewer) = CardExport.draw(CardScene.of(card, viewer), h, null, asMask = false)
        .asSkiaBitmap().readPixels(ImageInfo(w, h, ColorType.RGBA_8888, ColorAlphaType.UNPREMUL), w * BYTES, 0, 0)!!

    @Test
    fun `see-through, what the frame prints onto the band stays opaque and only the band is see-through`() {
        val px = drawn(with({ copy(stripOpacity = 0.4) }), tabbedViewer(true))
        val y = ((TAB_TOP + TAB_BOTTOM) / 2).toInt()
        assertEquals(OPAQUE, px.at(BAND / 2, y, ALPHA), "the tab is opaque")
        assertEquals(OPAQUE, px.at(BAND / 2, y, RED), "the tab is red")
        assertEquals(0, px.at(BAND / 2, y, GREEN_CHANNEL), "the tab is red, nothing under it")
        for ((x, yy) in BORDER) {
            assertTrue(abs(px.at(x, yy, ALPHA) - (OPAQUE * 0.4).toInt()) <= 1, "the band at $x,$yy: alpha ${px.at(x, yy, ALPHA)}")
        }
        // At full opacity the prints change nothing.
        val full = drawn(card, tabbedViewer(true))
        assertTrue(full.contentEquals(drawn(card, tabbedViewer(false))), "at full opacity, the prints change nothing")
    }

    // The index names prints (and an outline) that the pack doesn't have, as when a plugin is newer than its pack folder.
    private fun lackingViewer() = CardViewer(
        { src -> pictures[src] },
        layerIndex = {
            FrameLayerIndex.Layers(
                strip = "strip.png",
                fill = "fill.png",
                parts = "parts.png",
                prints = "prints.png",
                outline = "outline.png",
            )
        },
    )

    @Test
    fun `a pack lacking the prints or the outline still draws the frame, with Omit frame and with see-through`() {
        for (misc in listOf<Misc.() -> Misc>({ this }, { copy(omitFrame = true) }, { copy(stripOpacity = 0.5) })) {
            val scene = CardScene.of(with(misc), lackingViewer())
            val px = CardExport.draw(scene, h, null, asMask = false).asSkiaBitmap()
                .readPixels(ImageInfo(w, h, ColorType.RGBA_8888, ColorAlphaType.UNPREMUL), w * BYTES, 0, 0)!!
            // The parts' bar shows in every case: a frame left out would leave it clear.
            val y = ((BAR_TOP + BAR_BOTTOM) / 2).toInt()
            assertEquals(OPAQUE, px.at(w / 2, y, ALPHA), "the frame's parts are drawn")
            assertEquals(0, px.at(w / 2, y, RED) + px.at(w / 2, y, GREEN_CHANNEL), "the bar is black")
        }
    }

    private fun org.jetbrains.skia.Image.peekAlpha(x: Int, y: Int): Int {
        val bitmap = org.jetbrains.skia.Bitmap.makeFromImage(this)
        return bitmap.getColor(x, y) ushr ALPHA_SHIFT
    }

    private companion object {
        const val BAND = 30
        const val SOFT = 8
        const val HALF = 0.5f
        const val BAR_TOP = 60f
        const val BAR_BOTTOM = 100f
        const val TAB_TOP = 400f
        const val TAB_BOTTOM = 440f
        const val RED_TAB = 0xFFFF0000.toInt()
        const val GREEN = 0xFF8CC63F.toInt()
        const val BLUE = 0xFF2F7FD9.toInt()
        const val YELLOW = 0xFFF5D547.toInt()
        const val BLACK = 0xFF000000.toInt()
        const val RGB = 0xFFFFFF
        const val BYTE_MASK = 0xFF
        const val OPAQUE = 0xFF
        const val ALPHA_SHIFT = 24
        const val BYTES = 4
        const val RED = 0
        const val GREEN_CHANNEL = 1
        const val BLUE_CHANNEL = 2
        const val ALPHA = 3

        // Points well inside the opaque band, one on each side.
        val BORDER = listOf(10 to 500, 734 to 500, 372 to 10, 372 to 1030)
    }
}
