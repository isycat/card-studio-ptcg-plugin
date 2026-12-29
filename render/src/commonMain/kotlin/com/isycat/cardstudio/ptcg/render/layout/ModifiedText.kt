package com.isycat.cardstudio.ptcg.render.layout

import com.isycat.cardstudio.ptcg.render.RecentlyUsed
import com.isycat.cardstudio.ptcg.render.konva.Group
import com.isycat.cardstudio.ptcg.render.konva.ImageNode
import com.isycat.cardstudio.ptcg.render.konva.Node
import com.isycat.cardstudio.ptcg.render.konva.Text
import org.jetbrains.skia.Image
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * One run of card text after markup: a word, a space, or a styled piece (`**bold**`, `==small==`, `[P]` in the symbol
 * font). The flags are the designs' own.
 */
data class TextPart(
    val text: String,
    val isWhitespace: Boolean = false,
    val isSmall: Boolean = false,
    val isRuleBox: Boolean = false,
    val isSymbolFont: Boolean = false,
    val isUnownFont: Boolean = false,
    val isBig: Boolean = false,
    val isBold: Boolean = false,
    val isItalic: Boolean = false,
    val isStrikethrough: Boolean = false,
    val isUnderline: Boolean = false,
) {
    /** [inner]'s text with this part's styles added (the site's `mergeNested`). */
    fun mergeInto(inner: TextPart) = TextPart(
        text = inner.text,
        isWhitespace = inner.isWhitespace,
        isSmall = inner.isSmall || isSmall,
        isRuleBox = inner.isRuleBox || isRuleBox,
        isSymbolFont = inner.isSymbolFont || isSymbolFont,
        isUnownFont = inner.isUnownFont || isUnownFont,
        isBig = inner.isBig || isBig,
        isBold = inner.isBold || isBold,
        isItalic = inner.isItalic || isItalic,
        isStrikethrough = inner.isStrikethrough || isStrikethrough,
        isUnderline = inner.isUnderline || isUnderline,
    )
}

/** The designs' text markup reader: whitespace and escapes, then its styles, each read again inside. */
object TextParser {
    /** The rule box mark: the rule text a description starts with sits between two of these. */
    const val RULE_BOX_MARK = '\u0011'

    private class Pattern(val regex: Regex, val parse: (MatchResult) -> TextPart)

    private val whitespace = Pattern(Regex("\\s+")) { TextPart(it.value, isWhitespace = true) }
    private val escape = Pattern(Regex("\\\\([\\s\\S])")) { TextPart(it.groupValues[1]) }
    private val styles =
        listOf(
            Pattern(Regex("$RULE_BOX_MARK([\\s\\S]+?)$RULE_BOX_MARK")) { TextPart(it.groupValues[1], isSmall = true, isRuleBox = true) },
            Pattern(Regex("\\[([^\\]]+?)\\]")) { TextPart(it.groupValues[1], isSymbolFont = true) },
            Pattern(Regex("!!(.+?)!!")) { TextPart(it.groupValues[1], isUnownFont = true) },
            Pattern(Regex("==(.+?)==")) { TextPart(it.groupValues[1], isSmall = true) },
            Pattern(Regex("\\+\\+(.+?)\\+\\+")) { TextPart(it.groupValues[1], isBig = true) },
            Pattern(Regex("\\*\\*(.+?)\\*\\*")) { TextPart(it.groupValues[1], isBold = true) },
            Pattern(Regex("__(.+?)__")) { TextPart(it.groupValues[1], isItalic = true) },
            Pattern(Regex("~~(.+?)~~")) { TextPart(it.groupValues[1], isStrikethrough = true) },
            Pattern(Regex("--(.+?)--")) { TextPart(it.groupValues[1], isUnderline = true) },
        )
    private val all = listOf(whitespace, escape) + styles

    private val parsed = RecentlyUsed<String, List<TextPart>>(KEPT)

    /** [line] (one line: no newlines) as parts. */
    fun parse(line: String): List<TextPart> = parsed.getOrPut(line) { read(line) }

    private const val KEPT = 500

    private fun read(line: String): List<TextPart> {
        val out = mutableListOf<TextPart>()
        var rest = line
        while (rest.isNotEmpty()) {
            var best: MatchResult? = null
            var bestPattern: Pattern? = null
            for (p in all) {
                val m = p.regex.find(rest) ?: continue
                if (best == null || m.range.first < best.range.first) {
                    best = m
                    bestPattern = p
                }
            }
            if (best == null || bestPattern == null) {
                out.add(TextPart(rest))
                break
            }
            if (best.range.first != 0) out.add(TextPart(rest.substring(0, best.range.first)))
            val part = bestPattern.parse(best)
            if (bestPattern === whitespace || bestPattern === escape) {
                out.add(part)
            } else {
                val inner = read(part.text)
                if (inner.size > 1 || inner.firstOrNull()?.text != part.text) {
                    inner.forEach { out.add(part.mergeInto(it)) }
                } else {
                    out.add(part)
                }
            }
            rest = rest.substring(best.range.last + 1)
        }
        return out
    }
}

/** What a part became when laid out: its node and how much of the line it takes. */
class RenderedPart(
    val node: Node,
    val width: Double,
    val wrapWidth: Double? = null,
    val xOffset: Double? = null,
    val lineHeight: Double? = null,
    val fitToLine: ((Double) -> Unit)? = null,
)

/** Where a part is being laid: the font scale being tried and where on the line it starts. */
class PartContext(val fontScale: Double, val lineX: Double, val isLineStart: Boolean, val previousPart: TextPart?)

class TextLayout(val width: Double, val height: Double, val fontScale: Double)

/** The site's sizes for `==small==`, `++big++` and rule box text. */
data class ModifiedTextOptions(
    val smallSize: Double? = null,
    val smallScaleX: Double? = null,
    val smallSizeLineHeight: Double? = null,
    val bigSize: Double? = null,
    val ruleBoxSize: Double? = null,
    val ruleBoxLineHeight: Double? = null,
    /** Ours: `==small==` words stand on the line's baseline, as the level's "LV." does, not at the foot of the line. */
    val smallOnBaseline: Boolean = false,
) {
    fun smallLineHeight(part: TextPart): Double? = if (part.isRuleBox &&
        ruleBoxLineHeight != null
    ) {
        ruleBoxLineHeight
    } else {
        smallSizeLineHeight
    }

    fun smallFontSize(part: TextPart): Double? = if (part.isRuleBox && ruleBoxSize != null) ruleBoxSize else smallSize

    companion object {
        /** What texts get when their component sets nothing. */
        val DEFAULT = ModifiedTextOptions(smallSize = 18.0, smallScaleX = 1.0, smallSizeLineHeight = 1.0, bigSize = 40.0)
    }
}

/** The font settings every word of a text shares (the site's `wordConfig`). */
data class WordConfig(
    val name: String = "",
    val fontFamily: String? = null,
    val fontSize: Double? = null,
    val fontStyle: String? = null,
    val scaleX: Double? = null,
    val scaleY: Double? = null,
    val letterSpacing: Double? = null,
    val lineHeight: Double? = null,
    val fill: String? = null,
    val y: Double? = null,
    val apply: (Text) -> Unit = {},
)

/**
 * The site's text layout: lays [text]'s parts along lines in [parent] (one group per line), wrapping at [maxWidth],
 * aligning, and shrinking the font (by binary search) until it fits [maxHeight] or, with [shrinkFontToFitWidth],
 * [maxWidth]. An [outlineColor] draws a copy of every word behind it with a thick stroke.
 *
 * Unlike the site, text is set the way the real cards are: a justified paragraph's lines are broken for the paragraph
 * as a whole ([ParagraphComposer]), so a line may squeeze its spaces and letters a little to take one more word, and
 * justifying widens its letters a little as well as its spaces; a line's trailing space doesn't count towards its width (so
 * right-aligned lines end at the edge); and [balance]d text evens its lines out, wrapping a little wider than the
 * narrowest width that still takes no more lines (flavour text).
 */
object ModifiedText {
    private val SPACES = Regex("\\s+")

    private const val MANUAL_LINE_BREAK = "manualLineBreak"
    private const val SPACE = "space"

    /** Marks the nodes of a rule box's words. */
    const val RULE_BOX = "ruleBox"

    /** How justified text is broken into lines, and how far its spaces and letters may squeeze. */
    val composer = ParagraphComposer()

    private const val BALANCE_STEPS = 12
    private const val BALANCE_SLACK = 1.05
    private const val LEADING_STEPS = 6

    /** A text node's drawn width (the site's `getTextWidth`); for anything else its width times its scale. */
    fun widthOf(node: Node): Double = if (node is Text) node.textWidth * node.scaleX else node.width * node.scaleX

    fun textWidth(t: Text) = t.textWidth * t.scaleX

    /** Konva's `fitNodeInWidth`: squeezes [node] across to [max] (never wider than [base]). */
    fun fitNodeInWidth(node: Node, max: Double, base: Double = 1.0) = fitWidth(node, node.width, max, base)

    fun fitTextInWidth(node: Text, max: Double, base: Double = 1.0) = fitWidth(node, node.textWidth, max, base)

    private fun fitWidth(node: Node, width: Double, max: Double, base: Double) {
        node.scaleX = if (width > max) max(0.0, min(base, max / width)) else base
    }

    fun layout(
        text: String,
        parent: Group,
        parseLine: (String) -> List<TextPart>,
        renderPart: (TextPart, PartContext) -> RenderedPart?,
        fontSize: Double = 16.0,
        lineHeight: Double = 1.0,
        wrap: Boolean = false,
        maxWidth: Double = 0.0,
        align: String? = null,
        outlineColor: String? = null,
        outlineWidth: Double = 5.0,
        lineStartFillWidths: List<Double> = emptyList(),
        lineEndFillWidths: List<Double> = emptyList(),
        maxLines: Int? = null,
        emptyLineHeight: Double? = null,
        manualLineBreakGap: Double = 0.0,
        maxHeight: Double? = null,
        shrinkFontToFitWidth: Boolean = false,
        shrinkXToFit: Boolean = false,
        balance: Boolean = false,
    ): TextLayout {
        val parsed = text.split("\n").map(parseLine)
        var wrapWidth = maxWidth
        fun lineLimit(i: Int) = wrapWidth - lineEndFillWidths.getOrElse(i) { 0.0 }
        // Justified text is composed paragraph by paragraph (on plain lines: wrapping round pictures stays greedy).
        val compose = wrap && align == "justify" && lineStartFillWidths.isEmpty() && lineEndFillWidths.isEmpty()

        /** The parts (paragraph, index) that start a line, as the composer breaks the text at [scale]. */
        fun lineStarts(scale: Double): Set<Pair<Int, Int>> {
            val starts = HashSet<Pair<Int, Int>>()
            for ((p, parts) in parsed.withIndex()) {
                val boxes = mutableListOf<Double>()
                val glues = mutableListOf<Double>()
                val firstPart = mutableListOf<Int>()
                val canBreak = mutableListOf<Boolean>()
                var inBox = false
                var previous: TextPart? = null
                var last: TextPart? = null
                for ((k, part) in parts.withIndex()) {
                    val r = renderPart(part, PartContext(scale, 0.0, boxes.isEmpty(), previous))
                    previous = part
                    val w = r?.let { it.wrapWidth ?: it.width } ?: 0.0
                    r?.node?.destroy()
                    if (part.isWhitespace) {
                        if (boxes.isNotEmpty()) glues[glues.size - 1] += w
                        inBox = false
                    } else if (r != null) {
                        if (inBox) {
                            boxes[boxes.size - 1] += w
                        } else {
                            boxes += w
                            glues += 0.0
                            firstPart += k
                            canBreak += last?.let { !bindsNext(it) && !bindsPrevious(part) } ?: true
                            inBox = true
                        }
                        last = part
                    }
                }
                for (b in composer.breaks(boxes, glues, maxWidth, canBreak)) starts += p to firstPart[b]
            }
            return starts
        }

        class Placed(val node: Node, val part: TextPart, val fitToLine: ((Double) -> Unit)?)

        fun build(scale: Double): Double {
            val starts = if (compose) lineStarts(scale) else null
            parent.destroyChildren()
            parent.width = 0.0
            val lh = fontSize * lineHeight * scale
            val emptyLh = (emptyLineHeight ?: (fontSize * lineHeight)) * scale
            val gap = manualLineBreakGap * scale
            var lineX = lineStartFillWidths.getOrElse(0) { 0.0 }
            var widest = 0.0
            var y = 0.0
            var lineMax = 0.0
            var lastGap = 0.0
            var line = Group()
            var placed = mutableListOf<Placed>()

            fun endLine(manual: Boolean = false) {
                val h = if (lineMax != 0.0) lineMax else emptyLh
                for (p in placed) p.fitToLine?.invoke(h)
                if (maxLines != null && parent.children.size + 1 >= maxLines) {
                    if (line.parent !== parent) {
                        parent.add(line)
                        y += h
                    }
                    return
                }
                val last = placed.lastOrNull()
                if (last != null && last.part.isWhitespace) {
                    last.node.destroy()
                    placed.removeAt(placed.size - 1)
                    line.width = lineRight(line)
                }
                if (manual) line.attrs[MANUAL_LINE_BREAK] = true
                parent.add(line)
                lastGap = if (manual) gap else 0.0
                y += h + lastGap
                lineMax = 0.0
                line = Group().also { it.y = y }
                placed = mutableListOf()
                lineX = lineStartFillWidths.getOrElse(parent.children.size) { 0.0 }
            }

            for ((p, parts) in parsed.withIndex()) {
                var previous: TextPart? = null
                for ((k, part) in parts.withIndex()) {
                    val before = previous
                    previous = part
                    fun context() = PartContext(scale, lineX, placed.isEmpty(), before)
                    var rendered = renderPart(part, context()) ?: continue
                    if (wrap) {
                        val w = rendered.wrapWidth ?: rendered.width
                        val breakHere =
                            if (starts != null) (p to k) in starts else lineX + w > lineLimit(parent.children.size)
                        if (placed.isNotEmpty() && breakHere) {
                            rendered.node.destroy()
                            endLine()
                            rendered = renderPart(part, context()) ?: continue
                        }
                        if (part.isWhitespace && placed.isEmpty()) {
                            rendered.node.destroy()
                            continue
                        }
                    }
                    rendered.node.x = lineX + (rendered.xOffset ?: 0.0)
                    if (part.isWhitespace) rendered.node.attrs[SPACE] = true
                    if (part.isRuleBox) rendered.node.attrs[RULE_BOX] = true
                    line.add(rendered.node)
                    placed.add(Placed(rendered.node, part, rendered.fitToLine))
                    lineX += rendered.width
                    line.width = lineX
                    widest = max(widest, lineX)
                    lineMax = max(lineMax, rendered.lineHeight ?: lh)
                }
                endLine(manual = true)
            }
            y -= lastGap
            // Lines the composer gave one more word to are squeezed now.
            widest = 0.0
            for ((i, l) in parent.children.withIndex()) {
                val over = lineRight(l as Group) - lineLimit(i)
                if (compose && over > 0) composer.fitLine(l, -over)
                widest = max(widest, l.width)
            }
            parent.width = widest
            parent.height = if (y != 0.0) y else lh
            when (align) {
                "right" -> parent.children.forEach { it.x = maxWidth - it.width }
                "center" -> parent.children.forEach { it.x = (maxWidth - it.width) / 2 }
                "justify" ->
                    for (i in 0 until parent.children.size - 1) {
                        val l = parent.children[i] as Group
                        if (l.attrs[MANUAL_LINE_BREAK] == true || l.children.size <= 1) continue
                        val spare = maxWidth - lineRight(l)
                        if (spare > 0 && compose) {
                            composer.fitLine(l, spare)
                        } else if (spare > 0) {
                            spread(l, spare)
                        }
                    }
            }
            return parent.height
        }

        var height = build(1.0)
        var fontScale = 1.0
        val widthLimit = if (shrinkFontToFitWidth && maxWidth > 0) maxWidth else null
        fun tooTall() = maxHeight != null && height > maxHeight + 0.5
        fun tooWide() = widthLimit != null && parent.width > widthLimit + 0.5
        if (tooTall() || tooWide()) {
            val floor = min(0.5, max(11 / (if (fontSize != 0.0) fontSize else 11.0), 0.2))
            var low = floor
            var high = 1.0
            var best = floor
            var n = 1.0
            if (tooTall()) n = min(n, sqrt(maxHeight!! / height))
            if (tooWide()) n = min(n, widthLimit!! / parent.width)
            n = min(high, max(low, n))
            var last = 1.0
            for (i in 0 until 8) {
                height = build(n)
                last = n
                if (tooTall() || tooWide()) {
                    high = n
                } else {
                    best = n
                    low = n
                    val room = min(
                        if (maxHeight !=
                            null
                        ) {
                            maxHeight - height
                        } else {
                            Double.POSITIVE_INFINITY
                        },
                        if (widthLimit !=
                            null
                        ) {
                            widthLimit - parent.width
                        } else {
                            Double.POSITIVE_INFINITY
                        },
                    )
                    if (room <= 4) break
                }
                if (high - low <= 0.01) break
                n = (low + high) / 2
            }
            if (last != best) height = build(best)
            fontScale = best
        }
        val lines = parent.children.size
        if (balance && wrap && lines > 1) {
            var low = 0.0
            var high = maxWidth
            repeat(BALANCE_STEPS) {
                wrapWidth = (low + high) / 2
                build(fontScale)
                if (parent.children.size > lines) low = wrapWidth else high = wrapWidth
            }
            // The printed cards fill the earlier lines a little fuller than that narrowest width would.
            wrapWidth = minOf(maxWidth, high * BALANCE_SLACK)
            height = build(fontScale)
        }
        if (outlineColor != null) {
            for (copy in parent.children.map { it.clone() }) {
                copy.name = ""
                val g = copy as Group
                g.find { it !is Text && it !is Group }.forEach { it.destroy() }
                g.find { it is Text }.forEach { n ->
                    val t = n as Text
                    t.fill(outlineColor)
                    t.outline(outlineColor, outlineWidth)
                    t.moveToBottom()
                    t.fillAfterStrokeEnabled = false
                }
                parent.add(g)
                g.moveToBottom()
            }
        }
        if (shrinkXToFit && maxWidth != 0.0) fitNodeInWidth(parent, maxWidth)
        return TextLayout(parent.width, parent.height, fontScale)
    }

    // The print keeps a number or an Energy symbol with the word after it ("1 of", "[R] Energy"), and a mark such as
    // [ex] with the word before it.
    private val NUMBER = Regex("""[+-]?\d+[+x×-]?""")

    private fun bindsNext(part: TextPart) =
        if (part.isSymbolFont) part.text.length == 1 && part.text[0].isUpperCase() else part.text.matches(NUMBER)

    private fun bindsPrevious(part: TextPart) = part.isSymbolFont && !(part.text.length == 1 && part.text[0].isUpperCase())

    /** Widens [line] by [extra] (or narrows it, when negative), sharing that between its spaces and letters as the print does. */
    private fun ParagraphComposer.fitLine(line: Group, extra: Double) {
        val ink = line.children.filter { it is Text && it.attrs[SPACE] != true }.sumOf(::widthOf)
        val space = spaceWidth(line)
        // A line fuller than it may be squeezes all it may.
        val f = fit(ink, space, extra) ?: ParagraphComposer.Fit(-space * (1 - minWordSpace), -ink * (1 - minGlyph))
        if (f.spaces != 0.0) spread(line, f.spaces)
        if (f.letters == 0.0 || ink <= 0) return
        val g = 1 + f.letters / ink
        var shift = 0.0
        for (n in line.children) {
            n.x += shift
            if (n is Text && n.attrs[SPACE] != true) {
                val before = widthOf(n)
                n.scaleX *= g
                shift += widthOf(n) - before
            }
        }
        line.width = lineRight(line)
    }

    private fun lineRight(line: Group): Double = line.children.lastOrNull()?.let { it.x + widthOf(it) } ?: 0.0

    private fun spaceWidth(line: Group): Double = line.children.filter { it.attrs[SPACE] == true }.sumOf(::widthOf)

    /** Widens (or with a negative [extra], narrows) [line] by [extra], shared between its spaces. */
    private fun spread(line: Group, extra: Double) {
        val nodes = line.children
        val spaces = nodes.count { it.attrs[SPACE] == true }
        // A line without spaces (symbols side by side) opens up between everything, as the site does.
        val gaps = if (spaces > 0) spaces else nodes.size - 1
        if (gaps <= 0 || (spaces == 0 && extra < 0)) return
        val each = extra / gaps
        var shift = 0.0
        for ((k, n) in nodes.withIndex()) {
            n.x += shift
            if (if (spaces > 0) n.attrs[SPACE] == true else k < nodes.size - 1) shift += each
        }
        line.width = lineRight(line)
    }

    /**
     * The site's `createModifiedText`: [text] with its markup, each word a text node with [wordConfig]'s font, small
     * and big runs sized from [options], and `[X]` symbols as pictures where [textIcons] has one, or as lettering where
     * [marks] has one.
     */
    fun create(
        text: String,
        parent: Group,
        wordConfig: WordConfig = WordConfig(),
        wrap: Boolean = false,
        maxWidth: Double = 0.0,
        align: String? = null,
        options: ModifiedTextOptions = ModifiedTextOptions.DEFAULT,
        outlineColor: String? = null,
        strokeWidth: Double = 5.0,
        lineStartFillWidths: List<Double> = emptyList(),
        lineEndFillWidths: List<Double> = emptyList(),
        maxLines: Int? = null,
        maxHeight: Double? = null,
        emptyLineHeight: Double? = null,
        shrinkXToFit: Boolean = false,
        shrinkFontToFitWidth: Boolean = false,
        textIcons: TextIcons? = null,
        marks: Map<String, TextMark> = emptyMap(),
        balance: Boolean = false,
        paragraphGap: Double = 0.0,
        minLineHeight: Double? = null,
    ): TextLayout {
        val baseSize = wordConfig.fontSize ?: 16.0
        val fullLh = wordConfig.lineHeight ?: 1.0
        var baseLh = fullLh
        var scaledFor = Double.NaN
        var scaled = options

        fun at(lineHeight: Double): TextLayout {
            baseLh = lineHeight
            return layout(
                text = text,
                parent = parent,
                parseLine = TextParser::parse,
                renderPart = render@{ part, ctx ->
                    val p = baseSize * ctx.fontScale
                    val m = p * baseLh
                    if (ctx.fontScale != scaledFor) {
                        scaledFor = ctx.fontScale
                        scaled =
                            options.copy(
                                smallSize = (options.smallSize?.takeIf { it != 0.0 } ?: 18.0) * ctx.fontScale,
                                ruleBoxSize = options.ruleBoxSize?.times(ctx.fontScale),
                                bigSize = (options.bigSize?.takeIf { it != 0.0 } ?: 40.0) * ctx.fontScale,
                            )
                    }
                    val u = scaled
                    val family = (if (wordConfig.fontFamily != null) "${wordConfig.fontFamily}, " else "") + "Arial, sans-serif"
                    val mark = if (part.isSymbolFont) marks[part.text] else null
                    if (mark != null) return@render mark.render(p, m, family, wordConfig)
                    val icon = if (part.isSymbolFont) textIcons?.sources?.invoke(part.text) else null
                    if (icon != null) {
                        val size = p * textIcons!!.scale
                        val node = ImageNode(icon)
                        node.name = "textIcon"
                        node.y = (m - size) / 2 + textIcons.offsetY * ctx.fontScale
                        node.width = size
                        node.height = size
                        val gap = textIcons.gap * ctx.fontScale
                        return@render RenderedPart(node, size + gap, xOffset = gap / 2, lineHeight = p * baseLh)
                    }
                    val node = Text(part.text)
                    node.name = wordConfig.name
                    wordConfig.fontStyle?.let { node.fontStyle = it }
                    wordConfig.scaleX?.let { node.scaleX = it }
                    wordConfig.scaleY?.let { node.scaleY = it }
                    wordConfig.letterSpacing?.let { node.letterSpacing = it }
                    wordConfig.lineHeight?.let { node.lineHeight = it }
                    wordConfig.fill?.let { node.fill(it) }
                    wordConfig.y?.let { node.y = it }
                    wordConfig.apply(node)
                    node.fontFamily = family
                    node.fontSize = p
                    // The part's own styles, over the word's.
                    if (part.isBig) u.bigSize?.let { node.fontSize = it }
                    val decorations = listOfNotNull("underline".takeIf { part.isUnderline }, "line-through".takeIf { part.isStrikethrough })
                    node.textDecoration = decorations.joinToString(" ")
                    val partStyle = listOfNotNull("bold".takeIf { part.isBold || part.isUnownFont }, "italic".takeIf { part.isItalic })
                    val styles = (partStyle + listOfNotNull(wordConfig.fontStyle)).flatMap {
                        it.split(SPACES)
                    }.filter { it.isNotEmpty() }.distinct()
                    node.fontStyle = if (styles.isEmpty()) "normal" else styles.joinToString(" ")
                    if (part.isUnownFont) {
                        node.fontFamily = "Unown"
                        node.text = part.text.uppercase()
                    }
                    if (part.isSymbolFont) {
                        node.fontFamily = "PkmnTCGSpecialCharacters"
                        node.y = 0.05 * m
                        node.scaleX = 1.0
                    }
                    if (part.isSmall) {
                        u.smallFontSize(part)?.let { node.fontSize = it }
                        node.verticalAlign = "bottom"
                        node.scaleX = u.smallScaleX?.takeIf { it != 0.0 } ?: 1.0
                        node.lineHeight = u.smallLineHeight(part) ?: 1.0
                    } else {
                        node.verticalAlign = "middle"
                    }
                    val h = u.smallFontSize(part) ?: p
                    val big = u.bigSize ?: p
                    val f = u.smallLineHeight(part) ?: 1.0
                    val v = if (part.isSmall) p * (baseLh + 1) / 2 + h * (f - 1) / 2 else p * baseLh
                    val smallLh = u.smallLineHeight(part)
                    val b =
                        when {
                            part.isSmall -> if (smallLh != null && smallLh != 0.0) p * smallLh else h * baseLh
                            part.isBig -> big * baseLh
                            else -> p * baseLh
                        }
                    node.height = v
                    val onBaseline = part.isSmall && u.smallOnBaseline
                    if (onBaseline) {
                        val words = Text("x").also {
                            it.fontFamily = family
                            it.fontSize = p
                            wordConfig.lineHeight?.let { lh -> it.lineHeight = lh }
                            it.height = v
                            it.verticalAlign = "middle"
                        }
                        node.verticalAlign = "top"
                        node.y = (wordConfig.y ?: 0.0) + (words.firstBaseline - node.firstBaseline) * node.scaleY
                    }
                    RenderedPart(
                        node,
                        textWidth(node),
                        lineHeight = b,
                        fitToLine = if (part.isSmall && !onBaseline) {
                            (
                                { line ->
                                    node.height = min(v, line)
                                }
                                )
                        } else {
                            null
                        },
                    )
                },
                fontSize = baseSize,
                lineHeight = baseLh,
                wrap = !shrinkXToFit && wrap,
                maxWidth = maxWidth,
                align = align,
                outlineColor = outlineColor,
                outlineWidth = strokeWidth,
                lineStartFillWidths = lineStartFillWidths,
                lineEndFillWidths = lineEndFillWidths,
                maxLines = maxLines,
                emptyLineHeight = emptyLineHeight,
                maxHeight = if (shrinkXToFit) null else maxHeight,
                shrinkFontToFitWidth = !shrinkXToFit && shrinkFontToFitWidth,
                shrinkXToFit = shrinkXToFit,
                balance = balance,
                manualLineBreakGap = paragraphGap,
            )
        }
        val full = at(fullLh)
        val closeUp = minLineHeight ?: return full
        if (closeUp >= fullLh || full.fontScale >= 1.0) return full
        // Ours: a text too long for its box has its lines closed up, as the print does, before it's set smaller.
        val closest = at(closeUp)
        if (closest.fontScale < 1.0) return closest
        var low = closeUp
        var high = fullLh
        repeat(LEADING_STEPS) {
            val mid = (low + high) / 2
            if (at(mid).fontScale >= 1.0) low = mid else high = mid
        }
        return at(low)
    }
}

/**
 * Ours: a `[X]` symbol printed as lettering in its own font, sat on the words' baseline: the Scarlet & Violet cards print
 * `[ex]` in text as a big slanted Futura Heavy "ex". [scale] is its size in the words' size, [slant] how far it leans
 * (across per down), and [letterSpacing] in its own size.
 */
class TextMark(
    val text: String,
    val fontFamily: String,
    val scale: Double = 1.0,
    val slant: Double = 0.0,
    val letterSpacing: Double = 0.0,
) {
    /** The mark in a line of words [size] big in [family], [lineHeight] apart. */
    fun render(size: Double, lineHeight: Double, family: String, word: WordConfig): RenderedPart {
        val words = Text("x").also {
            it.fontFamily = family
            it.fontSize = size
            it.height = lineHeight
            it.verticalAlign = "middle"
        }
        val node = Text(text)
        node.name = word.name
        node.fontFamily = fontFamily
        node.fontSize = size * scale
        node.letterSpacing = node.fontSize * letterSpacing
        node.wrap = "none"
        word.fill?.let { node.fill(it) }
        val baseline = node.firstBaseline
        node.y = (word.y ?: 0.0) + words.firstBaseline - baseline
        node.skewX = -slant
        // The lean turns about the top; the print leans it about the baseline, so it's moved back to stand there.
        return RenderedPart(node, node.textWidth - node.letterSpacing, xOffset = slant * baseline, lineHeight = lineHeight)
    }

    companion object {
        /** The marks a part's `textMarks` styles give, by symbol. */
        fun of(s: Styles?): Map<String, TextMark> = s?.json?.keys.orEmpty().mapNotNull { key ->
            val m = s!![key]
            val text = m.str("text") ?: return@mapNotNull null
            val family = m.str("fontFamily") ?: return@mapNotNull null
            key to TextMark(text, family, m.num("scale", 1.0), m.num("slant", 0.0), m.num("letterSpacing", 0.0))
        }.toMap()
    }
}

/** Pictures for `[X]` symbols in text (the design's type icons), and how they sit in a line. */
class TextIcons(val sources: (String) -> Image?, val scale: Double = 1.0, val offsetY: Double = 0.0, val gap: Double = 0.0)
