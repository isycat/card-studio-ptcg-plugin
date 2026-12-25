package com.isycat.cardstudio.ptcg.editor

import com.isycat.cardstudio.kit.dev.useComposeGraphics
import com.isycat.cardstudio.kit.print.PrintSize
import com.isycat.cardstudio.ptcg.model.Design
import com.isycat.cardstudio.ptcg.model.PtcgCard
import com.isycat.cardstudio.ptcg.render.CardExport
import com.isycat.cardstudio.ptcg.render.CardScene
import com.isycat.cardstudio.ptcg.render.layout.CardViewer
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals

class CardLayersTest {
    @BeforeTest
    fun graphics() = useComposeGraphics()

    /** "pokemon and magic cards might be 88.9x63.5/64/64.2 in our creators instead of 88x63, fix it". */
    @Test
    fun `a card sent to the sheet prints 63 by 88 mm`() {
        val card = PtcgCard(design = Design(type = "psychic", subtype = "basic"), name = "Mew", hp = "60")
        val scene = CardScene.of(card, CardViewer({ null }))
        val sent = CardLayers.generatorCard(card, scene, "Mew", source = null)
        for (layer in sent.layers) {
            assertEquals(63.0, PrintSize.mm(layer.image.width), HALF_PIXEL_MM, "${layer.tag}'s width")
            assertEquals(88.0, PrintSize.mm(layer.image.height), HALF_PIXEL_MM, "${layer.tag}'s height")
        }
        val png = CardExport.draw(scene)
        assertEquals(PrintSize.CARD_WIDTH_PX to PrintSize.CARD_HEIGHT_PX, png.width to png.height, "the PNG export too")
    }

    private companion object {
        val HALF_PIXEL_MM = 0.5 / PrintSize.PX_PER_MM
    }
}
