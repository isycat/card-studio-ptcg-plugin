package com.isycat.cardstudio.ptcg.render

import androidx.compose.ui.geometry.Rect
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.Canvas
import org.jetbrains.skia.ImageInfo
import org.jetbrains.skia.SurfaceProps
import kotlin.math.ceil
import kotlin.math.floor

/** Where a drawing puts ink: found by drawing it, as it's drawn on the card, and looking where it isn't see-through. */
internal object Ink {
    /**
     * The box round what [draw] draws (in card units, one unit a pixel) inside [area], or null when it draws nothing
     * there: its letters, symbols, outlines and shadows, to the pixel, whatever the box its text was laid out in.
     */
    fun bounds(area: Rect, draw: (Canvas) -> Unit): Rect? {
        val left = floor(area.left).toInt()
        val top = floor(area.top).toInt()
        val width = ceil(area.right).toInt() - left
        val height = ceil(area.bottom).toInt() - top
        if (width <= 0 || height <= 0) return null
        val bitmap = Bitmap()
        try {
            val alpha = if (bitmap.allocPixels(ImageInfo.makeA8(width, height))) drawn(bitmap, left, top, draw) else null
            return alpha?.let { covered(it, bitmap.rowBytes, width, height) }?.translate(left.toFloat(), top.toFloat())
        } finally {
            bitmap.close()
        }
    }

    // [draw] drawn on [bitmap], whose top left is at ([left], [top]) on the card: its pixels, one byte each.
    private fun drawn(bitmap: Bitmap, left: Int, top: Int, draw: (Canvas) -> Unit): ByteArray? {
        val canvas = Canvas(bitmap, SurfaceProps())
        try {
            canvas.clear(0)
            canvas.translate(-left.toFloat(), -top.toFloat())
            draw(canvas)
        } finally {
            canvas.close()
        }
        return bitmap.readPixels(bitmap.imageInfo, bitmap.rowBytes, 0, 0)
    }

    // The box round the pixels of [alpha] (one byte a pixel, [rowBytes] a row) that aren't see-through.
    private fun covered(alpha: ByteArray, rowBytes: Int, width: Int, height: Int): Rect? {
        var minX = width
        var minY = height
        var maxX = -1
        var maxY = -1
        for (y in 0 until height) {
            val row = y * rowBytes
            for (x in 0 until width) {
                if (alpha[row + x].toInt() == 0) continue
                if (x < minX) minX = x
                if (x > maxX) maxX = x
                if (y < minY) minY = y
                maxY = y
            }
        }
        if (maxX < 0) return null
        return Rect(minX.toFloat(), minY.toFloat(), maxX + 1f, maxY + 1f)
    }
}
