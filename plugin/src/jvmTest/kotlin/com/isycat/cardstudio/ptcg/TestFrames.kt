package com.isycat.cardstudio.ptcg

import com.isycat.cardstudio.ptcg.model.Design
import com.isycat.cardstudio.ptcg.model.PtcgCard
import com.isycat.cardstudio.ptcg.render.FrameLayerIndex
import com.isycat.cardstudio.ptcg.render.layout.DesignCatalog
import java.awt.Color
import java.awt.Graphics2D
import java.awt.RenderingHints
import java.awt.geom.Area
import java.awt.geom.RoundRectangle2D
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO

/** Drawn frame layers in place of the real frames: a border strip, a face inside it, a bar under the name and the card's outline. */
internal object TestFrames {
    private const val W = 745
    private const val H = 1040
    private const val BAND = 24.0

    /** Writes the layers of [design]'s frame into [folder], where a pack looks for them. */
    fun write(design: Design, folder: File) {
        val catalog = DesignCatalog.bundled
        val layers =
            checkNotNull(FrameLayerIndex.of(catalog.templateUrl(catalog.ids(PtcgCard(design = design))))) { "No layers for $design" }
        val card = RoundRectangle2D.Double(0.0, 0.0, W.toDouble(), H.toDouble(), 60.0, 60.0)
        val face = RoundRectangle2D.Double(BAND, BAND, W - 2 * BAND, H - 2 * BAND, 36.0, 36.0)
        layers.strip?.let { save(folder, it, Color(0xF0C828)) { fill(Area(card).apply { subtract(Area(face)) }) } }
        layers.fill?.let { save(folder, it, Color(0x966EC8)) { fill(face) } }
        save(folder, layers.parts, Color(0x7850AA)) { fillRect(BAND.toInt(), 110, W - 2 * BAND.toInt(), 6) }
        layers.outline?.let { save(folder, it, Color.BLACK) { fill(card) } }
        layers.prints?.let { save(folder, it, Color.BLACK) {} }
    }

    private fun save(folder: File, address: String, color: Color, draw: Graphics2D.() -> Unit) {
        val image = BufferedImage(W, H, BufferedImage.TYPE_INT_ARGB)
        image.createGraphics().apply {
            setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
            this.color = color
            draw()
            dispose()
        }
        ImageIO.write(image, "png", folder.resolve(address.removePrefix("pack:")).apply { parentFile.mkdirs() })
    }
}
