package com.isycat.cardstudio.ptcg.render

import com.isycat.cardstudio.kit.pictures.pixelsOf
import com.isycat.cardstudio.kit.pictures.rasterOf
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.Color
import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.ColorType
import org.jetbrains.skia.Image
import org.jetbrains.skia.ImageInfo
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class TypeIconsTest {
    private fun pixel(image: Image, x: Int, y: Int): Int {
        val bitmap = Bitmap()
        bitmap.allocN32Pixels(image.width, image.height)
        image.readPixels(bitmap)
        return bitmap.getColor(x, y)
    }

    @Test
    fun `draws the site's icons sharp, in its place`() {
        val path = "cdn.customcardmaker.net/web/pokecardmaker/assets/icons/types/scarletAndViolet/fire.png"
        val image = Image.makeFromEncoded(assertNotNull(TypeIcons.read(path)))
        assertEquals(TypeIcons.SIZE, image.width)
        // The flame's black middle on a red ball, and nothing outside the ball.
        assertEquals(Color.BLACK, pixel(image, TypeIcons.SIZE / 2, TypeIcons.SIZE * 2 / 5))
        val rim = pixel(image, TypeIcons.SIZE / 2, 4)
        assertTrue(Color.getR(rim) > 150 && Color.getG(rim) < 120, "red rim")
        assertEquals(0, Color.getA(pixel(image, 2, 2)))
    }

    @Test
    fun `knocks the glyph out of a monochrome icon`() {
        val image = assertNotNull(TypeIcons.draw("monochromeBlack", "colorless", 200))
        assertEquals(0, Color.getA(pixel(image, 100, 100)))
        assertEquals(255, Color.getA(pixel(image, 100, 8)))
    }

    /** Handed over as drawn, an icon has exactly the pixels of its PNG decoded. */
    @Test
    fun `hands over the same pixels as its picture file`() {
        for (set in listOf("scarletAndViolet", "solid", "monochromeBlack", "monochromeWhite")) {
            for (type in "grass fire water lightning psychic fighting dark metal dragon colorless fairy".split(' ')) {
                val path = "cdn.customcardmaker.net/web/pokecardmaker/assets/icons/types/$set/$type.png"
                val drawn = assertNotNull(TypeIcons.picture(path), "$set $type")
                val decoded = assertNotNull(rasterOf(assertNotNull(TypeIcons.read(path))))
                assertContentEquals(premultiplied(decoded), premultiplied(drawn), "$set $type")
            }
        }
    }

    private fun premultiplied(image: Image): ByteArray? =
        pixelsOf(image, 0, 0, ImageInfo(image.width, image.height, ColorType.RGBA_8888, ColorAlphaType.PREMUL))

    @Test
    fun `leaves other pictures to the pack`() {
        assertNull(TypeIcons.read("cdn.customcardmaker.net/web/pokecardmaker/assets/icons/types/swordAndShield/fire.png"))
        assertNull(TypeIcons.read("cdn.customcardmaker.net/web/pokecardmaker/assets/cards/baseSets/x.png"))
    }
}
