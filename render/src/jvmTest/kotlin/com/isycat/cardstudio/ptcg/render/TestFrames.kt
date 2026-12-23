package com.isycat.cardstudio.ptcg.render

import com.isycat.cardstudio.ptcg.model.PtcgCard
import com.isycat.cardstudio.ptcg.render.layout.DesignCatalog
import org.jetbrains.skia.Color
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Paint
import org.jetbrains.skia.RRect
import org.jetbrains.skia.Surface

/**
 * A pack of drawn frame layers for [cards], in place of the real frames: for each card's frame (by the bundled
 * [FrameLayerIndex]), a strip [BAND] px deep with rounded corners, a fill inside it, parts with a bar near the top, the
 * card's outline, and clear prints. Small and fast, for tests that need a frame's layers but not its picture.
 */
object TestFrames {
    const val BAND = 24f
    private const val PACK = "pack:"
    private const val W = 745
    private const val H = 1040
    private const val CORNER = 30f
    private const val BAR_TOP = 40f
    private const val BAR_H = 60f
    private val YELLOW = Color.makeRGB(240, 200, 40)
    private val FACE = Color.makeRGB(150, 110, 200)
    private val BAR = Color.makeRGB(60, 60, 60)

    fun pack(vararg cards: PtcgCard): AssetPack {
        val catalog = DesignCatalog.bundled
        val pictures = HashMap<String, ByteArray>()
        for (card in cards) {
            val layers = checkNotNull(FrameLayerIndex.of(catalog.templateUrl(catalog.ids(card)))) { "no layers for $card" }
            // The index gives each layer's address in the pack (`pack:layers/<id>.png`); the pack is asked by its path.
            layers.strip?.let { pictures[it.removePrefix(PACK)] = draw(::strip) }
            layers.fill?.let { pictures[it.removePrefix(PACK)] = draw(::fill) }
            pictures[layers.parts.removePrefix(PACK)] = draw(::parts)
            layers.outline?.let { pictures[it.removePrefix(PACK)] = draw(::outline) }
            // The drawn strip carries no element: its prints are clear.
            layers.prints?.let { pictures[it.removePrefix(PACK)] = draw {} }
        }
        return AssetPack(listOf(AssetPack.Root { path -> pictures[path] }))
    }

    private fun draw(paint: (Surface) -> Unit): ByteArray {
        val surface = Surface.makeRasterN32Premul(W, H)
        paint(surface)
        return checkNotNull(surface.makeImageSnapshot().encodeToData(EncodedImageFormat.PNG)).bytes
    }

    private fun paint(color: Int) = Paint().apply {
        this.color = color
        isAntiAlias = true
    }

    private fun card() = RRect.makeXYWH(0f, 0f, W.toFloat(), H.toFloat(), CORNER)

    private fun face() = RRect.makeXYWH(BAND, BAND, W - 2 * BAND, H - 2 * BAND, CORNER - BAND / 2)

    private fun strip(surface: Surface) = surface.canvas.drawDRRect(card(), face(), paint(YELLOW))

    private fun fill(surface: Surface) = surface.canvas.drawRRect(face(), paint(FACE))

    private fun parts(surface: Surface) = surface.canvas.drawRRect(RRect.makeXYWH(BAND, BAR_TOP, W - 2 * BAND, BAR_H, 0f), paint(BAR))

    private fun outline(surface: Surface) = surface.canvas.drawRRect(card(), paint(Color.BLACK))
}
