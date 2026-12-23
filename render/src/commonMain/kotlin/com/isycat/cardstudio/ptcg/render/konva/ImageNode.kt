package com.isycat.cardstudio.ptcg.render.konva

import org.jetbrains.skia.Canvas
import org.jetbrains.skia.ColorFilter
import org.jetbrains.skia.ColorMatrix
import org.jetbrains.skia.FilterMipmap
import org.jetbrains.skia.FilterMode
import org.jetbrains.skia.Image
import org.jetbrains.skia.ImageFilter
import org.jetbrains.skia.MipmapMode
import org.jetbrains.skia.Paint
import org.jetbrains.skia.Rect
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.log2
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

/** Konva's Image: a picture stretched to the node's size, with colour filters and a blur. */
class ImageNode(var image: Image? = null) : Node() {
    /** Colour filters, applied in order. */
    var colorFilters: List<ColorFilter> = emptyList()

    /** A Gaussian blur, in this node's own units (its standard deviation). */
    var blur = 0.0

    /** Rounds the picture's corners (999 makes a square picture round). */
    var cornerRadius = 0.0

    private var explicitWidth: Double? = null
    private var explicitHeight: Double? = null

    override var width: Double
        get() = explicitWidth ?: image?.width?.toDouble() ?: 0.0
        set(v) {
            explicitWidth = v
        }

    override var height: Double
        get() = explicitHeight ?: image?.height?.toDouble() ?: 0.0
        set(v) {
            explicitHeight = v
        }

    override fun drawSelf(canvas: Canvas, alpha: Double) {
        val img = image ?: return
        val paint =
            Paint().apply {
                isAntiAlias = true
                this.alpha = (alpha * 255).toInt().coerceIn(0, 255)
                colorFilter = colorFilters.reduceOrNull { inner, outer -> ColorFilter.makeComposed(outer, inner) }
                if (blur > 0) imageFilter = ImageFilter.makeBlur(blur.toFloat(), blur.toFloat(), org.jetbrains.skia.FilterTileMode.DECAL)
            }
        if (cornerRadius > 0) {
            val r = minOf(cornerRadius, width / 2, height / 2).toFloat()
            canvas.clipRRect(org.jetbrains.skia.RRect.makeXYWH(0f, 0f, width.toFloat(), height.toFloat(), r), true)
        }
        canvas.drawImageRect(
            img,
            Rect.makeWH(img.width.toFloat(), img.height.toFloat()),
            Rect.makeWH(width.toFloat(), height.toFloat()),
            FilterMipmap(FilterMode.LINEAR, MipmapMode.LINEAR),
            paint,
            true,
        )
    }

    override fun clone(): ImageNode {
        val n = copyBase(ImageNode(image))
        n.explicitWidth = explicitWidth
        n.explicitHeight = explicitHeight
        n.colorFilters = colorFilters
        n.blur = blur
        n.cornerRadius = cornerRadius
        return n
    }

    /** Scales the node to [h] tall, keeping its shape (the site's `scaleImageToHeight`). */
    fun scaleToHeight(h: Double) {
        val w0 = width
        val h0 = height
        height = h
        width = if (h0 > 0) h / h0 * w0 else 0.0
    }

    /** Scales the node to [w] wide, keeping its shape (the site's `scaleImageToWidth`). */
    fun scaleToWidth(w: Double) {
        val w0 = width
        val h0 = height
        width = w
        height = if (w0 > 0) w / w0 * h0 else 0.0
    }
}

/** The colour filters the designs put on pictures and frames, as Skia colour filters. */
object Filters {
    /**
     * Konva's HSL filter, which the site tints frames with: [hue] in degrees, [saturation] as Konva's exponent (the
     * site's multiplier m is log2(m), or -20 for none).
     */
    fun hsl(hue: Double, saturation: Double, luminance: Double = 0.0): ColorFilter {
        val s = 2.0.pow(saturation)
        val h = abs(hue + 360) % 360
        val l = 127 * luminance / 255
        val d = s * cos(h * PI / 180)
        val c = s * sin(h * PI / 180)
        return matrix(
            doubleArrayOf(
                0.299 + 0.701 * d + 0.167 * c, 0.587 - 0.587 * d + 0.33 * c, 0.114 - 0.114 * d - 0.497 * c,
                0.299 - 0.299 * d - 0.328 * c, 0.587 + 0.413 * d + 0.035 * c, 0.114 - 0.114 * d + 0.293 * c,
                0.299 - 0.3 * d + 1.25 * c, 0.587 - 0.586 * d - 1.05 * c, 0.114 + 0.886 * d - 0.2 * c,
            ),
            l,
        )
    }

    /** The site's multiplier for frame saturation as Konva's exponent. */
    fun saturationToKonva(multiplier: Double): Double = if (multiplier <= 0) -20.0 else log2(multiplier)

    /** The site's picture adjustments: hue turn and saturation (unless colourised), brightness and contrast. */
    fun adjustments(hue: Double, saturation: Double, brightness: Double, contrast: Double, colorize: Boolean): ColorFilter {
        val identity = doubleArrayOf(1.0, 0.0, 0.0, 0.0, 1.0, 0.0, 0.0, 0.0, 1.0)
        val base =
            if (colorize) {
                identity
            } else {
                val t = hue * PI / 180
                val n = cos(t)
                val i = sin(t)
                val hueM =
                    doubleArrayOf(
                        0.213 + 0.787 * n - 0.213 * i, 0.715 - 0.715 * n - 0.715 * i, 0.072 - 0.072 * n + 0.928 * i,
                        0.213 - 0.213 * n + 0.143 * i, 0.715 + 0.285 * n + 0.14 * i, 0.072 - 0.072 * n - 0.283 * i,
                        0.213 - 0.213 * n - 0.787 * i, 0.715 - 0.715 * n + 0.715 * i, 0.072 + 0.928 * n + 0.072 * i,
                    )
                val s = saturation
                val satM =
                    doubleArrayOf(
                        0.213 + 0.787 * s, 0.715 - 0.715 * s, 0.072 - 0.072 * s,
                        0.213 - 0.213 * s, 0.715 + 0.285 * s, 0.072 - 0.072 * s,
                        0.213 - 0.213 * s, 0.715 - 0.715 * s, 0.072 + 0.928 * s,
                    )
                DoubleArray(9) { k ->
                    val r = k / 3
                    val a = k % 3
                    hueM[3 * r] * satM[a] + hueM[3 * r + 1] * satM[3 + a] + hueM[3 * r + 2] * satM[6 + a]
                }
            }
        val l = brightness * contrast
        return matrix(DoubleArray(9) { base[it] * l }, 0.5 - 0.5 * contrast)
    }

    /** True when [adjustments] would change anything. */
    fun hasAdjustments(hue: Double, saturation: Double, brightness: Double, contrast: Double, colorize: Boolean) =
        (!colorize && (hue != 0.0 || saturation != 1.0)) || brightness != 1.0 || contrast != 1.0

    /** The site's colourise: every pixel in one hue, its luminance kept (dark to the hue's colour to white). */
    fun colorize(hue: Double, saturation: Double): ColorFilter {
        val t = ((hue % 360) + 360) % 360
        val n = if (saturation <= 0) 0.0 else min(1.0, max(0.0, (log2(saturation) / 3.6 + 1) / 2))
        val a = t / 60
        val i = 1 - abs((a % 2) - 1)
        val rgb =
            listOf(
                doubleArrayOf(1.0, i, 0.0),
                doubleArrayOf(i, 1.0, 0.0),
                doubleArrayOf(0.0, 1.0, i),
                doubleArrayOf(0.0, i, 1.0),
                doubleArrayOf(i, 0.0, 1.0),
                doubleArrayOf(1.0, 0.0, i),
            )[min(5, floor(a).toInt())].map { 255 * (0.5 + n * (it - 0.5)) }
        val tables =
            rgb.map { c ->
                ByteArray(256) { lum ->
                    val e = lum.toDouble()
                    val v = if (e <= 127.5) e / 127.5 * c else c + (e - 127.5) / 127.5 * (255 - c)
                    v.toInt().coerceIn(0, 255).toByte()
                }
            }
        return ColorFilter.makeComposed(ColorFilter.makeTableARGB(null, tables[0], tables[1], tables[2]), luminance(0.213, 0.715, 0.072))
    }

    /** The site's gold recolour: dark to brown, middle to yellow, light to bronze. */
    val golden: ColorFilter by lazy {
        fun ramp(lo: Double, mid: Double, hi: Double) = ByteArray(256) { v ->
            val s = v / 255.0
            val out = if (s < 0.5) lo + (mid - lo) * (s / 0.5) else mid + (hi - mid) * ((s - 0.5) / 0.5)
            out.toInt().coerceIn(0, 255).toByte()
        }
        ColorFilter.makeComposed(
            ColorFilter.makeTableARGB(null, ramp(119.0, 255.0, 98.0), ramp(51.0, 255.0, 42.0), ramp(0.0, 0.0, 0.0)),
            luminance(0.2126, 0.7152, 0.0722),
        )
    }

    private fun luminance(r: Double, g: Double, b: Double) = matrix(doubleArrayOf(r, g, b, r, g, b, r, g, b), 0.0)

    /** A 3 × 3 colour matrix (on 0–255 values) with [offset] (0–1) added to each channel; alpha is kept. */
    fun matrix(m: DoubleArray, offset: Double): ColorFilter {
        val o = offset.toFloat()
        val f = m.map { it.toFloat() }
        return ColorFilter.makeMatrix(
            ColorMatrix(
                f[0], f[1], f[2], 0f, o,
                f[3], f[4], f[5], 0f, o,
                f[6], f[7], f[8], 0f, o,
                0f, 0f, 0f, 1f, 0f,
            ),
        )
    }
}
