package com.isycat.cardstudio.ptcg.render.konva

import com.isycat.cardstudio.kit.platform.ConcurrentMap
import com.isycat.cardstudio.kit.platform.getOrPut
import com.isycat.cardstudio.kit.platform.systemTypeface
import com.isycat.cardstudio.ptcg.model.PTCG_FILES
import com.isycat.cardstudio.ptcg.render.RecentlyUsed
import org.jetbrains.skia.Data
import org.jetbrains.skia.Font
import org.jetbrains.skia.FontEdging
import org.jetbrains.skia.FontHinting
import org.jetbrains.skia.FontMgr
import org.jetbrains.skia.TextLine
import org.jetbrains.skia.Typeface
import kotlin.math.roundToInt

/**
 * The card fonts, by the family names the designs use (`GillSansStdRegularBold`), bundled under `ptcg/fonts/`. A family
 * list (`"GillSansStdRegular, Arial, sans-serif"`) uses its first family there is a font for, as a browser does, and
 * anything else falls back to the system's Arial (or its nearest match).
 */
object Fonts {
    private val FILES =
        mapOf(
            "FrutigerLT55Roman" to "FrutigerLT_Roman.ttf",
            "FrutigerLT66BoldItalic" to "FrutigerLT_BoldItalic.ttf",
            "FuturaLTMediumBold" to "FuturaLT_Heavy.ttf",
            "FuturaStdBoldOblique" to "FuturaStd_BoldOblique.ttf",
            "FuturaStdBookOblique" to "FuturaStd_BookOblique.otf",
            "FuturaStdHeavy" to "FuturaStd_Heavy.ttf",
            "FuturaStdHeavyOblique" to "FuturaStd_HeavyOblique.ttf",
            "FuturaLTProHeavy" to "FuturaLTPro_Heavy.otf",
            "FuturaStdBold" to "FuturaStd_Bold.ttf",
            "GillSansStdBoldCondensed" to "GillSans_CondensedBold.ttf",
            "GillSansStdRegularBold" to "GillSans_Bold.ttf",
            "GillSansStdRegularItalic" to "GillSans_Italic.ttf",
            "GillSansStdRegular" to "GillSans.ttf",
            "GillSansStdUltraBold" to "GillSans_ExtraBold.ttf",
            "GillSansNovaBold" to "GillSansNova_Bold.ttf",
            "GillSansNovaMedium" to "GillSansNova_Medium.ttf",
            "OptimaMedium" to "Optima_Medium.ttf",
            "SanvitoProSemiboldCapt" to "SanvitoPro_SemiboldCapt.ttf",
            "SanvitoProRegular" to "SanvitoPro_Regular.otf",
            "PkmnTCGSpecialCharacters" to "PKMN_TCG_SYM18.ttf",
            "Unown" to "Unown.ttf",
            "Humanist521BT" to "Humanist521BT_Roman.ttf",
            "Eurostile" to "eurostile.ttf",
            "EurostileExtd" to "EurostileExtended_Black.ttf",
        )

    /** The families there are bundled fonts for. */
    val families: Set<String> get() = FILES.keys

    private class Loaded(val typeface: Typeface?)

    private val typefaces = ConcurrentMap<String, Loaded>()

    /** The bundled font for [family], or null when there isn't one. */
    fun typeface(family: String): Typeface? = typefaces.getOrPut(family) {
        val file = FILES[family] ?: return@getOrPut Loaded(null)
        val bytes = PTCG_FILES.read("ptcg/fonts/$file")
        Loaded(bytes?.let { runCatching { FontMgr.default.makeFromData(Data.makeFromBytes(it)) }.getOrNull() })
    }.typeface

    /** The system's Arial, or what stands in for it, for families there's no font for. */
    val fallback: Typeface by lazy { systemTypeface("Arial", "Liberation Sans", "Helvetica", "DejaVu Sans") }

    /** The first family in a CSS family list that there's a font for. */
    fun resolve(familyList: String): Typeface = family(familyList)?.let(::typeface) ?: fallback

    private class Family(val name: String?)

    private val firstOf = ConcurrentMap<String, Family>()

    private fun family(familyList: String): String? = firstOf.getOrPut(familyList) {
        Family(familyList.split(',').map { it.trim().trim('"', '\'') }.firstOrNull { typeface(it) != null })
    }.name

    /**
     * A font for a CSS font style (`"bold"`, `"italic"`, `"italic bold"`). A family with its own italic face
     * (`GillSansStdRegularItalic`) uses it, as the printed cards do; the rest are made up the way browsers make them:
     * thickened, and slanted a quarter. (Bold keeps the made-up face the designs were measured with.)
     */
    fun font(familyList: String, size: Double, style: String = ""): CardFont =
        fonts.getOrPut(FontLook(familyList, size, style)) { CardFont(made(familyList, size, style)) }

    private data class FontLook(val families: String, val size: Double, val style: String)

    private val fonts = RecentlyUsed<FontLook, CardFont>(KEPT_FONTS)

    private fun made(familyList: String, size: Double, style: String): Font {
        val words = style.lowercase().split(' ')
        val bold = "bold" in words || words.any { it.toIntOrNull()?.let { w -> w >= 600 } == true }
        val italic = "italic" in words || "oblique" in words
        val base = family(familyList)
        val face = if (base != null && italic && !bold) "${base}Italic".takeIf { typeface(it) != null } else null
        return Font(face?.let(::typeface) ?: resolve(familyList), size.toFloat()).apply {
            isEmboldened = bold && face == null
            skewX = if (italic && face == null) -0.25f else 0f
            edging = FontEdging.ANTI_ALIAS
            hinting = FontHinting.NONE
            isSubpixel = true
            isLinearMetrics = true
        }
    }

    private const val KEPT_FONTS = 200
}

/** A [font], which nothing changes, and the text shaped in it lately. */
class CardFont(val font: Font) {
    private val lines = RecentlyUsed<String, TextLine>(KEPT_LINES)

    /** [text] shaped in this font (kerned, with fallback fonts for what it lacks). */
    fun line(text: String): TextLine = lines.getOrPut(text) { TextLine.make(text, font) }

    /** A browser's ascent and descent, rounded to whole pixels as Chrome reports them. */
    val ascentDescent: Pair<Double, Double> = font.metrics.let { m ->
        (-m.ascent).roundToInt().toDouble() to m.descent.roundToInt().toDouble()
    }

    private companion object {
        const val KEPT_LINES = 500
    }
}
