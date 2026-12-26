package com.isycat.cardstudio.ptcg.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.isycat.cardstudio.kit.platform.ConcurrentMap
import com.isycat.cardstudio.kit.platform.getOrPut
import com.isycat.cardstudio.kit.platform.ioDispatcher
import com.isycat.cardstudio.kit.platform.set
import com.isycat.cardstudio.kit.text.MarkupToken
import com.isycat.cardstudio.kit.ui.ControlIconSize
import com.isycat.cardstudio.kit.ui.FieldIcon
import com.isycat.cardstudio.kit.ui.TokenIcons
import com.isycat.cardstudio.kit.text.inkOf
import com.isycat.cardstudio.ptcg.editor.DesignLook
import com.isycat.cardstudio.ptcg.model.CardSymbols
import com.isycat.cardstudio.ptcg.model.EnergyType
import com.isycat.cardstudio.ptcg.model.Markup
import com.isycat.cardstudio.ptcg.model.PtcgCard
import com.isycat.cardstudio.ptcg.render.AssetPack
import com.isycat.cardstudio.ptcg.render.TypeIcons
import com.isycat.cardstudio.ptcg.render.konva.Fonts
import kotlinx.coroutines.withContext
import org.jetbrains.skia.Font
import org.jetbrains.skia.FontEdging
import org.jetbrains.skia.Image
import org.jetbrains.skia.Paint
import org.jetbrains.skia.Surface
import org.jetbrains.skia.TextLine
import kotlin.math.ceil
import kotlin.math.roundToInt

/**
 * The icons the editor's text fields and type pickers show: the type pictures of the card's design (the Scarlet & Violet
 * symbols, which the plugin draws itself, where they aren't there), and the symbol font's marks for `[ex]`, `[star]`…
 */
@Immutable
class FieldIcons(private val types: Map<EnergyType, FieldIcon>) : TokenIcons {
    override fun resolve(token: MarkupToken): FieldIcon? = EnergyType.of(token)?.let(::type) ?: CardSymbols.of(token)?.let(::symbol)

    /** [type]'s symbol. */
    fun type(type: EnergyType): FieldIcon = types[type] ?: drawn(type)

    override fun equals(other: Any?): Boolean = other is FieldIcons && other.types == types

    override fun hashCode(): Int = types.hashCode()

    companion object {
        /** The symbols the plugin draws itself, before the era's pictures are in. */
        val DRAWN = FieldIcons(emptyMap())

        private val drawn = ConcurrentMap<EnergyType, FieldIcon>()
        private val symbols = ConcurrentMap<Char, FieldIcon>()

        /** [symbol] drawn with the symbol font, white for tinting, or null without the font. */
        fun symbol(symbol: CardSymbols.Symbol): FieldIcon? = symbols[symbol.char] ?: drawSymbol(symbol)?.also { symbols[symbol.char] = it }

        private fun drawSymbol(symbol: CardSymbols.Symbol): FieldIcon? {
            val typeface = Fonts.typeface(SYMBOL_FONT) ?: return null
            val font = Font(typeface, GLYPH_PX).apply { edging = FontEdging.ANTI_ALIAS }
            val line = TextLine.make(symbol.char.toString(), font)
            val bounds = font.inkOf(symbol.char.toString())
            if (bounds.width <= 0f) return null
            // As tall as the font's line, so marks sit in text as letters would; as wide as the mark's ink.
            val metrics = font.metrics
            val height = ceil(metrics.descent - metrics.ascent).toInt()
            val width = ceil(bounds.width + 2 * GLYPH_PAD).toInt()
            val surface = Surface.makeRasterN32Premul(width, height)
            surface.canvas.drawTextLine(line, GLYPH_PAD - bounds.left, -metrics.ascent, Paint().apply { color = WHITE })
            return FieldIcon(surface.makeImageSnapshot().toComposeImageBitmap(), tinted = true)
        }

        /** [type]'s Scarlet & Violet symbol. */
        private fun drawn(type: EnergyType): FieldIcon = drawn.getOrPut(type) {
            val image = checkNotNull(TypeIcons.draw(DRAWN_SET, type.slug, DRAWN_PX)) { "no $DRAWN_SET symbol for ${type.slug}" }
            FieldIcon(image.toComposeImageBitmap(), tinted = false)
        }

        /**
         * The type pictures of [card]'s design, read from [pack]; [DRAWN] until they're in, or the last design's. They're
         * read off the UI thread, and one an animation frame: in the browser that's the UI thread too, which drawing all of
         * them at once would hold up. Those the pack has to fetch are waited for.
         */
        @Composable
        fun remember(card: PtcgCard?, pack: AssetPack): FieldIcons {
            val sources = remember(card?.design, card?.misc?.typeSymbol) {
                val look = card?.let { DesignLook.of(it) }
                EnergyType.entries.mapNotNull { type -> look?.typeIcon(type)?.let { type to it } }
            }
            val icons =
                produceState(DRAWN, sources, pack) {
                    val pictures = mutableMapOf<EnergyType, FieldIcon>()

                    suspend fun read(from: List<Pair<EnergyType, String>>, image: suspend (String) -> Image?) {
                        for ((type, source) in from) {
                            withFrameNanos {}
                            withContext(ioDispatcher) {
                                image(source)?.let { pictures[type] = FieldIcon(it.toComposeImageBitmap(), tinted = false) }
                            }
                        }
                    }
                    // Asks for them all before waiting for any, so that they're fetched together.
                    read(sources) { pack.image(it) }
                    read(sources.filter { it.first !in pictures }) { pack.arrivedImage(it) }
                    value = FieldIcons(pictures)
                }
            return icons.value
        }

        private const val SYMBOL_FONT = "PkmnTCGSpecialCharacters"
        private const val GLYPH_PX = 64f
        private const val GLYPH_PAD = 2f
        private const val DRAWN_SET = "scarletAndViolet"
        private const val DRAWN_PX = 128
        private const val WHITE = 0xFFFFFFFF.toInt()
    }
}

/** A type's symbol as a small icon, for pickers and lists. */
@Composable
fun TypeIcon(type: EnergyType, icons: FieldIcons, size: Dp = ControlIconSize, modifier: Modifier = Modifier) {
    val icon = icons.type(type)
    val tint = LocalContentColor.current
    Canvas(modifier.size(size)) { icon.draw(this, Rect(0f, 0f, this.size.width, this.size.height), tint) }
}
