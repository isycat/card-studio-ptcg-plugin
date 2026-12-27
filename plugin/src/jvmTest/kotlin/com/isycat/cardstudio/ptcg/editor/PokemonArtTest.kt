package com.isycat.cardstudio.ptcg.editor

import com.isycat.cardstudio.ptcg.model.Pokedex
import kotlinx.coroutines.runBlocking
import org.jetbrains.skia.Color
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Paint
import org.jetbrains.skia.Rect
import org.jetbrains.skia.Surface
import toolkit.files.FilePath
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.jetbrains.skia.Image as SkiaImage

class PokemonArtTest {
    /** A picture [size] pixels square, see-through but for an opaque [box]. */
    private fun picture(size: Int, box: Rect): ByteArray {
        val surface = Surface.makeRasterN32Premul(size, size)
        surface.canvas.drawRect(box, Paint().apply { color = Color.RED })
        return checkNotNull(surface.makeImageSnapshot().encodeToData(EncodedImageFormat.PNG)).bytes
    }

    @Test
    fun `the empty margin round the artwork is cut away, and a tall Pokémon stays whole`() {
        val trimmed = SkiaImage.makeFromEncoded(
            PokemonArt.trim(SkiaImage.makeFromEncoded(picture(400, Rect.makeXYWH(100f, 150f, 200f, 200f)))),
        )
        assertEquals(200, trimmed.width)
        assertEquals(200, trimmed.height)
        val tall = SkiaImage.makeFromEncoded(
            PokemonArt.trim(SkiaImage.makeFromEncoded(picture(400, Rect.makeXYWH(150f, 0f, 100f, 400f)))),
        )
        assertEquals(100, tall.width)
        assertEquals(400, tall.height)
    }

    @Test
    fun `artwork is fetched once and kept`() {
        val folder = FilePath.of(Files.createTempDirectory("ptcg-pokemon").toString())
        val fetched = mutableListOf<String>()
        val art = PokemonArt(folder) { url ->
            fetched += url
            picture(40, Rect.makeXYWH(10f, 10f, 20f, 20f))
        }
        val lampent = checkNotNull(Pokedex.of("lampent"))
        assertEquals(null, art.cached(lampent))
        val first = runBlocking { art.load(lampent) }
        assertContentEquals(first, runBlocking { art.load(lampent) })
        assertContentEquals(first, PokemonArt(folder) { error("Not again") }.cached(lampent))
        assertEquals(listOf(PokemonArt.url(lampent)), fetched)
        assertTrue(PokemonArt.url(lampent).endsWith("/608.png"))
    }
}
