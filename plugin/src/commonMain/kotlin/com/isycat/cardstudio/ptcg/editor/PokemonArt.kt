package com.isycat.cardstudio.ptcg.editor

import com.isycat.cardstudio.kit.io.LocalFile
import com.isycat.cardstudio.kit.io.isFile
import com.isycat.cardstudio.kit.io.localFile
import com.isycat.cardstudio.kit.io.mkdirs
import com.isycat.cardstudio.kit.io.parentFile
import com.isycat.cardstudio.kit.io.readBytes
import com.isycat.cardstudio.kit.io.writeThroughTemp
import com.isycat.cardstudio.kit.platform.fetchBytes
import com.isycat.cardstudio.ptcg.model.Pokedex
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.ColorType
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.IRect
import org.jetbrains.skia.ImageInfo
import org.jetbrains.skia.Surface
import org.jetbrains.skia.Image as SkiaImage

/**
 * The official artwork of every Pokémon, for evolves-from pictures: fetched the first time it's needed (from PokeAPI's
 * copy on GitHub) and kept in [folder] where there's one, cut down to the Pokémon itself ([trim]), so the design's little
 * window can show it whole at the size real cards do. [fetch] does the fetching, so tests can do without the web.
 */
class PokemonArt(private val folder: LocalFile?, private val fetch: suspend (url: String) -> ByteArray = ::download) {
    /** The picture of [entry], from the folder, or null when it isn't there yet. */
    fun cached(entry: Pokedex.Entry): ByteArray? = file(entry)?.takeIf { it.isFile }?.readBytes()

    /**
     * The picture of [entry], fetched and kept when it isn't there yet, and trimmed. Slow: call it off the UI thread.
     * Fails with the reason when it can't be fetched.
     */
    suspend fun load(entry: Pokedex.Entry): ByteArray {
        cached(entry)?.let { return it }
        val image = SkiaImage.makeFromEncoded(fetch(url(entry)))
        val png = trim(image)
        file(entry)?.let { target ->
            target.parentFile?.mkdirs()
            writeThroughTemp(target, png)
        }
        return png
    }

    // In a folder of their own, apart from the head-and-shoulders cuts kept before.
    private fun file(entry: Pokedex.Entry): LocalFile? = folder?.let { localFile(it, "$WHOLE/${entry.id}.png") }

    companion object {
        /** Where the official artwork is: PokeAPI's sprites, by artwork number. */
        fun url(entry: Pokedex.Entry) = "$ARTWORK/${entry.artwork}.png"

        private const val ARTWORK = "https://raw.githubusercontent.com/PokeAPI/sprites/master/sprites/pokemon/other/official-artwork"

        /** [image] cut to the Pokémon, without the empty margin the artwork has round it. */
        fun trim(image: SkiaImage): ByteArray {
            val bounds = opaqueBounds(image) ?: IRect.makeWH(image.width, image.height)
            val surface = Surface.makeRasterN32Premul(bounds.width, bounds.height)
            surface.canvas.drawImage(image, -bounds.left.toFloat(), -bounds.top.toFloat())
            val data = surface.makeImageSnapshot().encodeToData(EncodedImageFormat.PNG)
            return checkNotNull(data) { "Couldn't make the picture" }.bytes
        }

        /** The smallest box round [image]'s pixels that aren't (nearly) see-through, or null when they all are. */
        private fun opaqueBounds(image: SkiaImage): IRect? {
            val info = ImageInfo(image.width, image.height, ColorType.RGBA_8888, ColorAlphaType.UNPREMUL)
            val pixels = Bitmap.makeFromImage(image).readPixels(info, image.width * BYTES, 0, 0) ?: return null
            fun solid(x: Int, y: Int) = (pixels[(y * image.width + x) * BYTES + ALPHA].toInt() and BYTE) > SOLID
            val columns = 0 until image.width
            val rows = (0 until image.height).filter { y -> columns.any { x -> solid(x, y) } }
            if (rows.isEmpty()) return null
            val left = rows.minOf { y -> columns.first { x -> solid(x, y) } }
            val right = rows.maxOf { y -> columns.last { x -> solid(x, y) } }
            return IRect.makeLTRB(left, rows.first(), right + 1, rows.last() + 1)
        }

        private suspend fun download(url: String): ByteArray = fetchBytes(url)
        private const val BYTES = 4
        private const val ALPHA = 3
        private const val BYTE = 0xFF
        private const val SOLID = 16
        private const val WHOLE = "whole"
    }
}
