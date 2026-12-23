package com.isycat.cardstudio.ptcg.render

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asSkiaBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import com.isycat.cardstudio.kit.print.PrintSize
import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.ColorType
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.ImageInfo
import kotlin.math.roundToInt
import org.jetbrains.skia.Image as SkiaImage

/**
 * Cards drawn to pictures for export: the whole card, one layer of it, or each of its parts, at a given size. A size is
 * the card's long side (its height, or a landscape card's width); the short side is 63/88 of it, a real card's shape, so
 * at [HEIGHT] the card prints 63 × 88 mm on cardSTUDIO's sheet.
 */
object CardExport {
    /** cardSTUDIO's full-resolution card length, in pixels: 88 mm on its sheet. */
    val HEIGHT: Int = PrintSize.CARD_HEIGHT_PX

    /**
     * [scene] drawn with its long side [height] pixels, transparent where nothing is drawn. [tag] draws one layer's
     * parts; [asMask] draws them solid white, as the white-ink layer prints.
     */
    fun draw(scene: CardScene, height: Int = HEIGHT, tag: String? = null, asMask: Boolean = false): ImageBitmap {
        val image = ImageBitmap(width(scene, height), height(scene, height))
        drawOn(image, scene) { scene.draw(this, tag, asMask) }
        return image
    }

    /**
     * One part of a card drawn on its own: [width] x [height] pixels of straight (not premultiplied) RGBA, rows top to
     * bottom, at ([x], [y]) on the card, cut to what it draws.
     */
    class DrawnPart(val part: CardScene.Part, val x: Int, val y: Int, val width: Int, val height: Int, val rgba: ByteArray)

    /**
     * Each of [scene]'s parts drawn on its own [height] pixels tall, bottom first, cut to what it draws: the layers of
     * a layered file. Only the parts [shown] picks are drawn, and those that draw nothing are left out. Slow at full size
     * (a second or two): call it off the UI thread.
     */
    fun drawParts(scene: CardScene, length: Int = HEIGHT, shown: (CardScene.Part) -> Boolean = { true }): List<DrawnPart> {
        val width = width(scene, length)
        val height = height(scene, length)
        val image = ImageBitmap(width, height)
        val bitmap = image.asSkiaBitmap()
        val info = ImageInfo(width, height, ColorType.RGBA_8888, ColorAlphaType.UNPREMUL)
        val card = scene.size
        return scene.parts.filter(shown).mapNotNull { part ->
            drawOn(image, scene) {
                drawRect(Color.Transparent, size = card, blendMode = BlendMode.Clear)
                clipRect(0f, 0f, card.width, card.height) { scene.cut(this) { scene.drawAlone(this, part) } }
            }
            val pixels = bitmap.readPixels(info, width * BYTES, 0, 0) ?: return@mapNotNull null
            cropped(part, pixels, width, height)
        }
    }

    /** [pixels] ([width] x [height] RGBA) cut to the box round those that aren't see-through, or null when all are. */
    private fun cropped(part: CardScene.Part, pixels: ByteArray, width: Int, height: Int): DrawnPart? {
        fun solid(x: Int, y: Int) = pixels[(y * width + x) * BYTES + ALPHA].toInt() != 0
        val rows = (0 until height).filter { y -> (0 until width).any { x -> solid(x, y) } }
        if (rows.isEmpty()) return null
        val top = rows.first()
        val bottom = rows.last() + 1
        val left = (top until bottom).minOf { y -> (0 until width).firstOrNull { solid(it, y) } ?: width }
        val right = (top until bottom).maxOf { y -> (width - 1 downTo 0).firstOrNull { solid(it, y) } ?: -1 } + 1
        val w = right - left
        val h = bottom - top
        val rgba = ByteArray(w * h * BYTES)
        for (y in 0 until h) {
            val from = ((top + y) * width + left) * BYTES
            pixels.copyInto(rgba, y * w * BYTES, from, from + w * BYTES)
        }
        return DrawnPart(part, left, top, w, h, rgba)
    }

    /** How wide [scene] is drawn with its long side [length] pixels. */
    fun width(scene: CardScene, length: Int = HEIGHT): Int = if (scene.isLandscape) length else shortSide(length)

    /** How tall [scene] is drawn with its long side [length] pixels. */
    fun height(scene: CardScene, length: Int = HEIGHT): Int = if (scene.isLandscape) shortSide(length) else length

    /** Export pixels per card unit, drawn at [HEIGHT], for a card [size] units: along its long side. */
    fun scale(size: Size): Float = HEIGHT / maxOf(size.width, size.height)

    private val CardScene.isLandscape: Boolean get() = size.width > size.height

    private fun shortSide(length: Int): Int = (length * PrintSize.CARD_WIDTH_MM / PrintSize.CARD_HEIGHT_MM).roundToInt()

    /**
     * Runs [draw] on [image] in card units, scaled to fill it: the card's frames are a hair off a real card's shape, so
     * across and down differ by a fraction of a percent.
     */
    private fun drawOn(image: ImageBitmap, scene: CardScene, draw: DrawScope.() -> Unit) {
        val scaleX = image.width / scene.size.width
        val scaleY = image.height / scene.size.height
        CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(image), Size(image.width.toFloat(), image.height.toFloat())) {
            scale(scaleX, scaleY, pivot = Offset.Zero) { draw() }
        }
    }

    /** [image] as PNG bytes. */
    fun png(image: ImageBitmap): ByteArray {
        val encoded = SkiaImage.makeFromBitmap(image.asSkiaBitmap()).encodeToData(EncodedImageFormat.PNG)
        return checkNotNull(encoded) { "The picture couldn't be encoded" }.bytes
    }

    private const val BYTES = 4
    private const val ALPHA = 3
}
