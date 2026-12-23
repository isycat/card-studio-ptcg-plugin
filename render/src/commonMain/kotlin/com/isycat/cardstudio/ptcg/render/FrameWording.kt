package com.isycat.cardstudio.ptcg.render

import com.isycat.cardstudio.kit.pictures.pixelsOf
import com.isycat.cardstudio.ptcg.model.CardKind
import com.isycat.cardstudio.ptcg.model.Design
import com.isycat.cardstudio.ptcg.render.konva.Node
import org.jetbrains.skia.BlendMode
import org.jetbrains.skia.Canvas
import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.ColorType
import org.jetbrains.skia.IRect
import org.jetbrains.skia.Image
import org.jetbrains.skia.ImageInfo
import org.jetbrains.skia.Paint
import org.jetbrains.skia.Rect
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * The words printed in a frame picture: the weakness strip's `weakness`, `resistance` and `retreat`. They're part of
 * the frame, which prints in colour only, so they're found in the picture to print white ink under them too
 * ([com.isycat.cardstudio.ptcg.model.CardElement.FRAME_WORDING]).
 *
 * Each word has a box on its strip. On a strip of its own colour, a pixel is the word as far as its colour goes from
 * the strip's (the box's edge) towards the word's (the box's most different pixels), so dark words on a light strip
 * and light words on a dark one both come out exactly, with their soft edges. On a see-through strip (the full arts),
 * the word is wherever the frame draws.
 */
object FrameWording {
    /** A frame's words as a picture: white, with the words' coverage as its alpha, over [bounds] of the card. */
    class Mask(val image: Image, val bounds: Rect)

    /** Where [design]'s frames print words, in card units (745 × 1040); none where that isn't known. */
    fun boxes(design: Design): List<Rect> = if (design.era == SCARLET_AND_VIOLET && design.kind == CardKind.POKEMON) STRIP else emptyList()

    /**
     * The words of [frame] (drawn [cardWidth] card units wide) in [boxes], or null when there are none. [between] runs
     * after each step of a box, for a caller that pauses there.
     */
    internal inline fun mask(frame: Image, boxes: List<Rect>, cardWidth: Double, between: () -> Unit = {}): Mask? {
        val scale = frame.width / cardWidth
        val bounds = IRect.makeWH(frame.width, frame.height)
        val pixelBoxes = boxes.mapNotNull { b ->
            IRect.makeLTRB(
                (b.left * scale).roundToInt(),
                (b.top * scale).roundToInt(),
                (b.right * scale).roundToInt(),
                (b.bottom * scale).roundToInt(),
            ).intersect(bounds)?.takeIf { it.width > 0 && it.height > 0 }
        }
        if (pixelBoxes.isEmpty()) return null
        val union = pixelBoxes.reduce { a, b ->
            IRect.makeLTRB(minOf(a.left, b.left), minOf(a.top, b.top), maxOf(a.right, b.right), maxOf(a.bottom, b.bottom))
        }
        val out = ByteArray(union.width * union.height * BYTES)
        var any = false
        for (box in pixelBoxes) {
            val info = ImageInfo(box.width, box.height, ColorType.RGBA_8888, ColorAlphaType.UNPREMUL)
            val pixels = pixelsOf(frame, box.left, box.top, info) ?: continue
            between()
            val coverage = coverage(pixels, box.width, box.height) ?: continue
            paint(out, union, box, coverage)
            any = true
            between()
        }
        if (!any) return null
        val info = ImageInfo(union.width, union.height, ColorType.RGBA_8888, ColorAlphaType.UNPREMUL)
        val image = Image.makeRaster(info, out, union.width * BYTES)
        val card = Rect.makeLTRB(
            union.left / scale.toFloat(),
            union.top / scale.toFloat(),
            union.right / scale.toFloat(),
            union.bottom / scale.toFloat(),
        )
        return Mask(image, card)
    }

    /** Puts [coverage] (of [box]) into [out], white pixels over [union], keeping what's there where it covers more. */
    private fun paint(out: ByteArray, union: IRect, box: IRect, coverage: FloatArray) {
        for (i in coverage.indices) {
            if (coverage[i] <= 0f) continue
            val o = ((box.top - union.top + i / box.width) * union.width + box.left - union.left + i % box.width) * BYTES
            out.fill(BYTE.toByte(), o, o + RGB)
            out[o + ALPHA] = maxOf((coverage[i] * BYTE).roundToInt(), out[o + ALPHA].toInt() and BYTE).toByte()
        }
    }

    /** Draws [frame] where [mask] has its words: the frame's own pixels of them, nothing else. */
    fun draw(canvas: Canvas, frame: Node, mask: Mask) {
        val n = canvas.saveLayer(mask.bounds, null)
        frame.draw(canvas)
        canvas.drawImageRect(mask.image, mask.bounds, Paint().apply { blendMode = BlendMode.DST_IN })
        canvas.restoreToCount(n)
    }

    /**
     * How much each pixel of a box ([pixels]: [width] x [height] straight RGBA) is its word, from 0 to 1, or null when
     * the box shows no word.
     */
    private fun coverage(pixels: ByteArray, width: Int, height: Int): FloatArray? {
        val n = width * height
        fun channel(i: Int, c: Int) = (pixels[i * BYTES + c].toInt() and BYTE) / BYTE.toFloat()
        val edge = (0 until width).flatMap { listOf(it, n - width + it) } +
            (1 until height - 1).flatMap { listOf(it * width, it * width + width - 1) }
        if (median(edge.map { channel(it, ALPHA) }) < HALF) return ramped(FloatArray(n) { channel(it, ALPHA) })
        // Colours premultiplied, so a soft edge into see-through counts as far from the strip as it is.
        val colours = FloatArray(n * RGB)
        for (i in 0 until n) {
            val alpha = channel(i, ALPHA)
            for (c in 0 until RGB) colours[i * RGB + c] = channel(i, c) * alpha
        }
        val strip = FloatArray(RGB) { c -> median(edge.map { colours[it * RGB + c] }) }
        val distances = FloatArray(n) { i -> distance(colours, i * RGB, strip) }
        val far = distances.copyOf().apply { sort() }[((n - 1) * WORD_SHARE).roundToInt()]
        val word = FloatArray(RGB)
        var count = 0
        for (i in 0 until n) {
            if (distances[i] < far) continue
            for (c in 0 until RGB) word[c] += colours[i * RGB + c]
            count++
        }
        val towards = FloatArray(RGB) { c -> word[c] / count - strip[c] }
        val length = towards.sumOf { (it * it).toDouble() }.toFloat()
        if (length < MIN_CONTRAST) return null
        return ramped(
            FloatArray(n) { i ->
                var along = 0.0
                for (c in 0 until RGB) along += ((colours[i * RGB + c] - strip[c]) * towards[c]).toDouble()
                along.toFloat() / length
            },
        )
    }

    // Faint differences (the strip's texture) count as none, and nearly the word's colour as all of it.
    private fun ramped(values: FloatArray): FloatArray? {
        for (i in values.indices) values[i] = ((values[i] - NONE) / (ALL - NONE)).coerceIn(0f, 1f)
        return values.takeIf { v -> v.any { it > 0f } }
    }

    private fun median(values: List<Float>): Float = values.sorted().let { it[it.size / 2] }

    // From the colour in [colours] at [at] to [b].
    private fun distance(colours: FloatArray, at: Int, b: FloatArray): Float {
        var sum = 0.0
        for (c in 0 until RGB) sum += ((colours[at + c] - b[c]) * (colours[at + c] - b[c])).toDouble()
        return sqrt(sum).toFloat()
    }

    private const val SCARLET_AND_VIOLET = "scarlet-and-violet"

    // The weakness strip's three words on every Scarlet & Violet Pokémon frame: standard, ex, Mega, Tera, full art,
    // gold and 30th.
    private val STRIP = listOf(
        Rect.makeLTRB(42f, 897f, 117f, 921f),
        Rect.makeLTRB(230f, 897f, 312f, 921f),
        Rect.makeLTRB(461f, 897f, 523f, 921f),
    )

    private const val BYTES = 4
    private const val RGB = 3
    private const val ALPHA = 3
    private const val BYTE = 0xFF
    private const val HALF = 0.5f

    // The share of a box's pixels that are surely its word, whose colour is the word's.
    private const val WORD_SHARE = 0.97
    private const val MIN_CONTRAST = 0.05f
    private const val NONE = 0.2f
    private const val ALL = 0.75f
}
