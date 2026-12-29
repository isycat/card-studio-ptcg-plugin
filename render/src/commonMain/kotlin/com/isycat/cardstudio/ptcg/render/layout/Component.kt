package com.isycat.cardstudio.ptcg.render.layout

import com.isycat.cardstudio.ptcg.render.codePoints
import com.isycat.cardstudio.ptcg.render.konva.CircleNode
import com.isycat.cardstudio.ptcg.render.konva.Group
import com.isycat.cardstudio.ptcg.render.konva.ImageNode
import com.isycat.cardstudio.ptcg.render.konva.Text
import org.jetbrains.skia.Image
import org.jetbrains.skia.Rect

/** Where a card's pictures come from: frames, icons, symbols and the card's own art, by address. Null while missing. */
fun interface ImageSource {
    fun image(src: String): Image?

    /** Whether [src]'s picture is on its way (being fetched), so that null from [image] means not yet, not missing. */
    fun pending(src: String): Boolean = false
}

/**
 * One part of the card as the site's viewer lays it out (its `ViewerComponent`): a group of nodes that redraws from
 * its styles and values. Hidden styles hide it; [refresh] lays it out again from what it was last given.
 */
abstract class Component(name: String, styles: Styles, protected val viewer: CardViewer) {
    val group = Group(name)

    var styles: Styles = styles
        private set

    /** False for parts that stay up when their styles say `isHidden` (the name, which hides only some of itself). */
    protected open val hidesOnHiddenStyles = true

    /** When this part refreshes, among the others (lower first). */
    open val refreshPriority = 0

    protected val cardWidth get() = viewer.width
    protected val cardHeight get() = viewer.height

    protected fun image(src: String?): Image? = src?.let { viewer.images.image(it) }

    open fun reposition() {}

    protected open fun applyStyles(s: Styles) {}

    open fun refresh() {}

    protected open fun onStylesUpdated(s: Styles) = refresh()

    open fun setStyles(s: Styles) {
        styles = s
        if (!s.isVisible) {
            hide()
            return
        }
        show()
        applyStyles(s)
        if (hidesOnHiddenStyles && s.isHidden) {
            hide()
            reposition()
            return
        }
        onStylesUpdated(s)
    }

    open fun hide() = group.hide()

    open fun show() = group.show()

    protected val isVisible get() = styles.isVisible

    /**
     * The box the part is laid out in, in the card's space, whether or not it has anything to print: where a click finds
     * a field that's empty. Null where the design doesn't print the part, or gives it no box.
     */
    open fun slot(): Rect? = if (isVisible && !(hidesOnHiddenStyles && styles.isHidden)) slotOf(styles) else null

    /** The pieces of the part that are edited apart, each where it's printed; empty where the part is edited as one. */
    open fun pieces(): List<CardStage.Piece> = emptyList()

    /**
     * The box [s] lays a part out in: from its left ([x]) or right edge, or centred, and its top or its bottom, as wide as
     * its width, its widest or its size (or [EMPTY_WIDTH]), as tall as its height, its size or a line of its font.
     */
    protected fun slotOf(s: Styles, x: Double? = s.positive("x")): Rect? {
        val h = s.positive("height") ?: s.positive("size") ?: s.positive("fontSize")?.times(LINE) ?: return null
        val w = s.positive("width") ?: s.positive("maxWidth") ?: s.positive("size") ?: EMPTY_WIDTH
        val top = s.num("y") ?: s.num("bottom")?.let { cardHeight - it - h } ?: return null
        val left = x ?: s.num("right")?.let { cardWidth - it - w } ?: ((cardWidth - w) / 2)
        return Rect.makeXYWH(left.toFloat(), top.toFloat(), w.toFloat(), h.toFloat())
    }

    private fun Styles.positive(key: String) = num(key)?.takeIf { it > 0 }

    protected companion object {
        /** The width of an empty part's box where the design gives it none: a short word's. */
        const val EMPTY_WIDTH = 120.0

        /** A line's height, for a font size. */
        const val LINE = 1.2
    }
}

/** Small helpers the site's components share. */
object Parts {
    /** The site's `createCircleOutline`: a disc [outlineSize] wider than an icon of [size] all round. */
    fun circleOutline(size: Double, color: String?, outlineSize: Double = 1.25, x: Double = 0.0, y: Double = 0.0, name: String = "") =
        CircleNode((size + 2 * outlineSize) / 2).apply {
            this.name = name
            this.x = x
            this.y = y
            fill(color)
        }

    class Digits(val chars: List<Text>, val outlines: List<Text>, val width: Double)

    /**
     * The site's `createDigitTexts`: big numbers set digit by digit, each advanced by its width times the config's
     * letter spacing, with the narrow "1" pulled in and closer to the next.
     */
    fun digitTexts(
        value: String,
        config: (Text) -> Unit,
        oneLetterSpacing: Double,
        oneOffsetX: Double = -3.0,
        outlineColor: String? = null,
        outlineStrokeWidth: Double = 5.0,
        outlineName: String = "",
    ): Digits {
        val chars = mutableListOf<Text>()
        val outlines = mutableListOf<Text>()
        var x = 0.0
        var width = 0.0
        for (c in codePoints(value)) {
            val t = Text(c)
            config(t)
            t.text = c
            if (c == "1") {
                t.x = x + oneOffsetX
                t.letterSpacing = oneLetterSpacing
            } else {
                t.x = x
            }
            if (outlineColor != null) {
                val o = t.clone()
                o.name = outlineName
                o.outline(outlineColor, outlineStrokeWidth)
                o.fill(outlineColor)
                o.fillAfterStrokeEnabled = false
                outlines.add(o)
            }
            val advance = t.textWidth * t.letterSpacing
            x += advance
            width += advance
            chars.add(t)
        }
        return Digits(chars, outlines, width)
    }

    /** An image node for [image], or null without one. */
    fun imageNode(image: Image?, name: String = ""): ImageNode? = image?.let { ImageNode(it).also { n -> n.name = name } }
}
