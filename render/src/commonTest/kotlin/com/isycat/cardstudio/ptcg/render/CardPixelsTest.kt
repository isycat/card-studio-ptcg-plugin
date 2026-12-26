package com.isycat.cardstudio.ptcg.render

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asSkiaBitmap
import com.isycat.cardstudio.ptcg.model.CardCodec
import com.isycat.cardstudio.ptcg.model.PtcgCard
import com.isycat.cardstudio.ptcg.render.layout.CardViewer
import com.isycat.cardstudio.ptcg.render.layout.ImageSource
import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.ColorType
import org.jetbrains.skia.Image
import org.jetbrains.skia.ImageInfo
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * The native program draws a card to the same pixels as the JVM, where the plugins ran at first. Only checked on Linux:
 * other systems draw letters' edges their own way.
 */
class CardPixelsTest {
    @Test
    fun `cards are drawn to the same pixels as ever`() {
        if (!runsOnLinux) return
        useComposeGraphics()
        assertEquals(PIXELS, CARDS.mapValues { (_, card) -> hash(CardExport.draw(sceneOf(CardCodec.decode(card)), LONG_SIDE)) })
    }

    private fun sceneOf(card: PtcgCard): CardScene =
        CardScene.of(card, CardViewer(Pictures(TestFrames.pack(card))))

    private inner class Pictures(private val pack: AssetPack) : ImageSource {
        override fun image(src: String): Image? = if (src == "art.png") picture else pack.image(src)
    }

    /** A picture with every colour and a soft edge, so the artwork's placing, colour and blur settings all show. */
    private val picture: Image = run {
        val pixels = ByteArray(SIDE * SIDE * BYTES)
        for (y in 0 until SIDE) {
            for (x in 0 until SIDE) {
                val at = (y * SIDE + x) * BYTES
                pixels[at] = x.toByte()
                pixels[at + 1] = y.toByte()
                pixels[at + 2] = (x xor y).toByte()
                pixels[at + 3] = minOf(x * 4, 255).toByte()
            }
        }
        Image.makeRaster(ImageInfo(SIDE, SIDE, ColorType.RGBA_8888, ColorAlphaType.UNPREMUL), pixels, SIDE * BYTES)
    }

    // FNV-1a over the picture's pixels, as eight hex digits a card.
    private fun hash(image: ImageBitmap): String {
        val info = ImageInfo(image.width, image.height, ColorType.RGBA_8888, ColorAlphaType.PREMUL)
        val pixels = checkNotNull(image.asSkiaBitmap().readPixels(info, image.width * BYTES, 0, 0))
        val hash = pixels.fold(FNV_OFFSET) { hash, byte -> (hash xor byte.toUByte().toUInt()) * FNV_PRIME }
        return hash.toString(HEX).padStart(HEX_DIGITS, '0')
    }

    private companion object {
        const val LONG_SIDE = 1400
        const val SIDE = 256
        const val BYTES = 4
        const val FNV_OFFSET = 2166136261u
        const val FNV_PRIME = 16777619u
        const val HEX = 16
        const val HEX_DIGITS = 8

        /** Each card's pixels, by [hash]. */
        val PIXELS = mapOf(
            "basic" to "19782cd8",
            "full art, recoloured" to "906f795d",
        )

        val CARDS = mapOf(
            "basic" to """
                version: 4
                design:
                  era: scarlet-and-violet
                  kind: pokemon
                  type: grass
                  subtype: basic
                name: Test Sprout
                hp: "80"
                moves:
                - name: Gathering
                  cost: grass colorless
                  damage: 30+
                  text: Search your deck for 1 Pokémon that has "Sprout" in its name, reveal it, and put it into your hand. Then, shuffle your deck.
                weakness: fire x2
                retreat: 2
                flavor: It waits for the sun.
                info:
                  illustrator: a tester
                  regulation: J
                  setText: TST ==EN==
                art:
                - source: art.png
                  x: 0.1
                  y: -0.05
                  scale: 0.8
                  rotation: 12.0
                """.trimIndent(),
            "full art, recoloured" to """
                version: 4
                design:
                  era: scarlet-and-violet
                  kind: pokemon
                  type: water
                  subtype: basic
                  rarity: full-art
                prefix: Tester's
                name: Droplet
                hp: "110"
                moves:
                - name: Drip
                  cost: water
                  damage: "10"
                - name: Pour
                  cost: water water
                  damage: "90"
                  text: Heal 30 damage from this Pokémon.
                weakness: lightning x2
                retreat: 1
                art:
                - source: art.png
                  hue: 40.0
                  saturation: 1.4
                  blur: 6.0
                misc:
                  frameHue: 100.0
                  frameSaturation: 1.5
                """.trimIndent(),
        )
    }
}
