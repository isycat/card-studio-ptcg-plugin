package com.isycat.cardstudio.ptcg.render.konva

import com.isycat.cardstudio.ptcg.render.codePoints
import org.jetbrains.skia.Canvas
import org.jetbrains.skia.Font
import org.jetbrains.skia.Paint
import org.jetbrains.skia.PaintMode
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Konva's Text: one or more lines in one font, measured and wrapped the way Konva does it (binary search for what fits,
 * then back to the last space or hyphen), drawn on an alphabetic baseline Konva centres in each line, and drawn letter
 * by letter when it has letter spacing or is justified.
 */
class Text(text: String = "") : Shape() {
    var text: String = text
        set(v) {
            field = v
            dirty = true
        }
    var fontFamily: String = "Arial"
        set(v) {
            field = v
            dirty = true
        }
    var fontSize: Double = 12.0
        set(v) {
            field = v
            dirty = true
        }
    var fontStyle: String = "normal"
        set(v) {
            field = v
            dirty = true
        }
    var lineHeight: Double = 1.0
        set(v) {
            field = v
            dirty = true
        }
    var letterSpacing: Double = 0.0
        set(v) {
            field = v
            dirty = true
        }
    var padding: Double = 0.0
        set(v) {
            field = v
            dirty = true
        }

    /** `left`, `center`, `right` or `justify`. */
    var align: String = "left"

    /** `top`, `middle` or `bottom`. */
    var verticalAlign: String = "top"

    /** `word`, `char` or `none`. */
    var wrap: String = "word"
        set(v) {
            field = v
            dirty = true
        }
    var ellipsis = false
    var textDecoration: String = ""

    /** The width set on the node; null measures the text. */
    var fixedWidth: Double? = null
        set(v) {
            field = v
            dirty = true
        }

    /** The height set on the node; null is the lines' own height. */
    var fixedHeight: Double? = null
        set(v) {
            field = v
            dirty = true
        }

    init {
        fill = Fill.Solid(0xFF000000.toInt())
    }

    private class Line(var text: String, var width: Double, var lastInParagraph: Boolean)

    private var dirty = true
    private var lines = listOf<Line>()
    private var measuredWidth = 0.0

    override var width: Double
        get() = fixedWidth ?: (textWidth + 2 * padding)
        set(v) {
            fixedWidth = v
        }

    override var height: Double
        get() = fixedHeight ?: (fontSize * lineCount * lineHeight + 2 * padding)
        set(v) {
            fixedHeight = v
        }

    /** The widest line's width (Konva's `textWidth`). */
    val textWidth: Double
        get() {
            layout()
            return measuredWidth
        }

    val lineCount: Int
        get() {
            layout()
            return lines.size
        }

    private val fontKey get() = "$fontFamily|$fontSize|$fontStyle"

    fun font(): Font = Fonts.font(fontFamily, fontSize, fontStyle)

    /** [s]'s width in this font, without letter spacing (the canvas's `measureText`). */
    fun measure(s: String): Double = if (s.isEmpty()) 0.0 else Fonts.line(s, font(), fontKey).width.toDouble()

    private fun textWidthOf(s: String) = measure(s) + letterSpacing * codePoints(s).size

    private fun chars(s: String): List<String> = codePoints(s)

    private fun addLine(s: String) {
        val t = if (align == "justify") s.trim() else s
        lines = lines + Line(t, textWidthOf(t), false)
    }

    private fun layout() {
        if (!dirty) return
        dirty = false
        lines = emptyList()
        val lh = lineHeight * fontSize
        val fixedW = fixedWidth
        val fixedH = fixedHeight
        val maxW = (fixedW ?: 0.0) - 2 * padding
        val maxH = (fixedH ?: 0.0) - 2 * padding
        var currentHeight = 0.0
        var widest = 0.0
        val wordWrap = wrap != "char" && wrap != "none"
        val ellipsisWidth = if (ellipsis) textWidthOf("…") else 0.0
        val paragraphs = text.split("\n")
        for ((pi, paragraph) in paragraphs.withIndex()) {
            var line = paragraph
            var lineWidth = textWidthOf(line)
            if (fixedW != null && lineWidth > maxW) {
                while (line.isNotEmpty()) {
                    val cs = chars(line)
                    var low = 0
                    var high = cs.size
                    var match = ""
                    var matchWidth = 0.0
                    while (low < high) {
                        val mid = (low + high) ushr 1
                        val sub = cs.subList(0, mid + 1).joinToString("")
                        val w = textWidthOf(sub)
                        val limitW = if (ellipsis && fixedH != null && currentHeight + lh > maxH) w + ellipsisWidth else w
                        if (limitW <= maxW) {
                            low = mid + 1
                            match = sub
                            matchWidth = w
                        } else {
                            high = mid
                        }
                    }
                    if (match.isEmpty()) break
                    if (wordWrap) {
                        val mc = chars(match)
                        val next = cs.getOrNull(mc.size)
                        val wrapIndex =
                            if ((next == " " || next == "-") && matchWidth <= maxW) {
                                mc.size
                            } else {
                                max(mc.lastIndexOf(" "), mc.lastIndexOf("-")) + 1
                            }
                        if (wrapIndex > 0) {
                            low = wrapIndex
                            match = cs.subList(0, low).joinToString("")
                            matchWidth = textWidthOf(match)
                        }
                    }
                    match = match.trimEnd()
                    addLine(match)
                    widest = max(widest, matchWidth)
                    currentHeight += lh
                    if (shouldHandleEllipsis(currentHeight)) {
                        addEllipsis()
                        break
                    }
                    line = cs.subList(low, cs.size).joinToString("").trimStart()
                    if (line.isNotEmpty()) {
                        lineWidth = textWidthOf(line)
                        if (lineWidth <= maxW) {
                            addLine(line)
                            currentHeight += lh
                            widest = max(widest, lineWidth)
                            break
                        }
                    }
                }
            } else {
                addLine(line)
                currentHeight += lh
                widest = max(widest, lineWidth)
                if (shouldHandleEllipsis(currentHeight) && pi < paragraphs.size - 1) addEllipsis()
            }
            lines.lastOrNull()?.lastInParagraph = true
            if (fixedH != null && currentHeight + lh > maxH) break
        }
        measuredWidth = widest
    }

    private fun shouldHandleEllipsis(currentHeight: Double): Boolean {
        if (wrap == "none") return true
        val h = fixedHeight ?: return false
        return currentHeight + lineHeight * fontSize > h - 2 * padding
    }

    private fun addEllipsis() {
        if (!ellipsis) return
        val last = lines.lastOrNull() ?: return
        var t = last.text
        val w = fixedWidth
        if (w != null && textWidthOf("$t…") >= w - 2 * padding) t = t.dropLast(3)
        lines = lines.dropLast(1)
        addLine("$t…")
    }

    /** The first line's baseline, down from the node's top. */
    val firstBaseline: Double
        get() {
            layout()
            return linesTop() + padding + baselineInLine(font())
        }

    /** Where the lines start, down from the node's top: [verticalAlign] places them in a set height. */
    private fun linesTop(): Double {
        val block = lines.size * lineHeight * fontSize + 2 * padding
        return when (verticalAlign) {
            "middle" -> (height - block) / 2
            "bottom" -> height - block
            else -> 0.0
        }
    }

    /** Konva centres the alphabetic baseline in each line. */
    private fun baselineInLine(font: Font): Double {
        val (ascent, descent) = Fonts.ascentDescent(font)
        return (ascent - descent) / 2 + lineHeight * fontSize / 2
    }

    override fun drawSelf(canvas: Canvas, alpha: Double) {
        if (text.isEmpty()) return
        layout()
        val font = font()
        val lh = lineHeight * fontSize
        var baseline = baselineInLine(font)
        val count = lines.size
        val totalW = width
        val dy = linesTop()
        canvas.save()
        canvas.translate(padding.toFloat(), (dy + padding).toFloat())
        for (line in lines) {
            var lx = 0.0
            if (align == "right") {
                lx += totalW - line.width - 2 * padding
            } else if (align == "center") {
                lx += (totalW - line.width - 2 * padding) / 2
            }
            val decorationWidth = if (align != "justify" || line.lastInParagraph) line.width else totalW - 2 * padding
            if ("underline" in textDecoration) {
                decoration(canvas, alpha, lx, baseline + (fontSize / 4).roundToInt(), decorationWidth)
            }
            val startX = lx
            if (letterSpacing != 0.0 || align == "justify") {
                val spaces = line.text.split(" ").size - 1
                for (c in chars(line.text)) {
                    if (c == " " && !line.lastInParagraph && align == "justify") lx += (totalW - 2 * padding - line.width) / spaces
                    drawRun(canvas, alpha, c, font, lx, baseline)
                    lx += measure(c) + letterSpacing
                }
            } else {
                drawRun(canvas, alpha, line.text, font, lx, baseline)
            }
            if ("line-through" in textDecoration) {
                decoration(canvas, alpha, startX, baseline - (fontSize / 4).roundToInt(), decorationWidth)
            }
            if (count > 1) baseline += lh
        }
        canvas.restore()
    }

    private fun drawRun(canvas: Canvas, alpha: Double, s: String, font: Font, x: Double, y: Double) {
        if (s.isEmpty()) return
        val tl = Fonts.line(s, font, fontKey)
        fillStroke(
            alpha,
            { canvas.drawTextLine(tl, x.toFloat(), y.toFloat(), it) },
            { canvas.drawTextLine(tl, x.toFloat(), y.toFloat(), it) },
        )
    }

    private fun decoration(canvas: Canvas, alpha: Double, x: Double, y: Double, w: Double) {
        val f = fill ?: return
        val p: Paint = paintFor(f, alpha, stroke = false, shadow = false)
        p.mode = PaintMode.STROKE
        p.strokeWidth = (fontSize / 15).toFloat()
        canvas.drawLine(x.toFloat(), y.toFloat(), (x + w.roundToInt()).toFloat(), y.toFloat(), p)
    }

    override fun clone(): Text {
        val t = copyShape(Text(text))
        t.fontFamily = fontFamily
        t.fontSize = fontSize
        t.fontStyle = fontStyle
        t.lineHeight = lineHeight
        t.letterSpacing = letterSpacing
        t.padding = padding
        t.align = align
        t.verticalAlign = verticalAlign
        t.wrap = wrap
        t.ellipsis = ellipsis
        t.textDecoration = textDecoration
        t.fixedWidth = fixedWidth
        t.fixedHeight = fixedHeight
        return t
    }
}
