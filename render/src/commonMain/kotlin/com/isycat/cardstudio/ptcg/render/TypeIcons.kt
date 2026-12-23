package com.isycat.cardstudio.ptcg.render

import com.isycat.cardstudio.kit.io.BundledFiles
import com.isycat.cardstudio.ptcg.render.konva.Fonts
import com.isycat.cardstudio.ptcg.render.konva.gradient
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.double
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.jetbrains.skia.BlendMode
import org.jetbrains.skia.Canvas
import org.jetbrains.skia.Color
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Font
import org.jetbrains.skia.Image
import org.jetbrains.skia.Paint
import org.jetbrains.skia.Point
import org.jetbrains.skia.Shader
import org.jetbrains.skia.Surface
import kotlin.math.hypot

/**
 * Our own drawings of the designs' type icons (`ptcg/icons.json`), sharp at any size where the original pictures are
 * 40px across: a shaded ball, a flat disc, or a disc with the type's glyph knocked out, and the glyph itself from the
 * cards' symbol font. As an [AssetPack.Root] it answers for the site's pictures of the sets it draws, [SIZE] across.
 */
object TypeIcons : AssetPack.Root {
    const val SIZE = 320

    private const val PREFIX = "${AssetPack.CDN_HOST}/web/pokecardmaker/assets/icons/types/"
    private const val SYMBOL_FONT = "PkmnTCGSpecialCharacters"

    private val sets: JsonObject by lazy {
        val text = BundledFiles.read("ptcg/icons.json")?.decodeToString()
        text?.let { Json.parseToJsonElement(it).jsonObject["sets"]?.jsonObject } ?: JsonObject(emptyMap())
    }

    override fun read(path: String): ByteArray? = picture(path)?.encodeToData(EncodedImageFormat.PNG)?.bytes

    /** The icon as it's drawn: encoding it as a PNG and decoding that again takes several times as long as drawing it. */
    override fun picture(path: String): Image? {
        if (!path.startsWith(PREFIX) || !path.endsWith(".png")) return null
        val parts = path.removePrefix(PREFIX).removeSuffix(".png").split('/')
        if (parts.size != 2) return null
        return draw(parts[0], parts[1], SIZE)
    }

    /** The [type]'s icon in [set], [size] across, or null when we don't draw that one. */
    fun draw(set: String, type: String, size: Int): Image? {
        val look = sets[set]?.jsonObject ?: return null
        val icon = look["types"]?.jsonObject?.get(type)?.jsonObject ?: return null
        val r = size / 2f
        val (disc, glyph) = paints(look, icon, r) ?: return null
        val surface = Surface.makeRasterN32Premul(size, size)
        surface.canvas.drawCircle(r, r, r, disc)
        drawGlyph(surface.canvas, icon, size.toFloat(), glyph)
        return surface.makeImageSnapshot()
    }

    /** How an icon of [look]'s style paints its disc and its glyph, [r] being the disc's radius. */
    private fun paints(look: JsonObject, icon: JsonObject, r: Float): Pair<Paint, Paint>? = when (look.str("style")) {
        "ball" -> ball(icon, r) to paint(Color.BLACK)
        "flat" -> icon.str("color")?.let { paint(color(it)) to paint(Color.BLACK) }
        "knockout" -> look.str("color")?.let { paint(color(it)) to paint(Color.BLACK).apply { blendMode = BlendMode.CLEAR } }
        else -> null
    }

    private fun paint(color: Int) = Paint().apply {
        isAntiAlias = true
        this.color = color
    }

    /** A ball's shading: a radial gradient lit from `light` (fractions of the radius [r] off the middle). */
    private fun ball(icon: JsonObject, r: Float): Paint {
        val light = icon["light"]!!.jsonArray.map { it.jsonPrimitive.double }
        val stops = icon["stops"]!!.jsonArray.map { it.jsonArray }
        return paint(Color.BLACK).apply {
            shader = Shader.makeRadialGradient(
                Point(r + light[0].toFloat() * r, r + light[1].toFloat() * r),
                r * (1 + hypot(light[0], light[1])).toFloat(),
                gradient(
                    stops.map { color(it[1].jsonPrimitive.content) }.toIntArray(),
                    stops.map { it[0].jsonPrimitive.double.toFloat() }.toFloatArray(),
                ),
            )
        }
    }

    private fun drawGlyph(canvas: Canvas, icon: JsonObject, size: Float, paint: Paint) {
        val face = Fonts.typeface(SYMBOL_FONT) ?: return
        val char = icon.str("glyph") ?: return
        val font = Font(face, 100f)
        val path = font.getPath(font.getStringGlyphs(char).firstOrNull() ?: return) ?: return
        val box = path.bounds
        if (box.height <= 0f) return
        val scale = icon.num("height") * size / box.height
        canvas.save()
        canvas.translate(size / 2 + icon.num("dx") * size, size / 2 + icon.num("dy") * size)
        canvas.scale(scale, scale)
        canvas.translate(-(box.left + box.right) / 2, -(box.top + box.bottom) / 2)
        canvas.drawPath(path, paint)
        canvas.restore()
    }

    private fun JsonObject.str(key: String) = this[key]?.jsonPrimitive?.content

    private fun JsonObject.num(key: String) = this[key]?.jsonPrimitive?.double?.toFloat() ?: 0f

    private fun color(hex: String): Int = (OPAQUE or hex.removePrefix("#").toLong(HEX)).toInt()

    private const val OPAQUE = 0xFF000000
    private const val HEX = 16
}
