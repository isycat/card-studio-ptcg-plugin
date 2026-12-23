package com.isycat.cardstudio.ptcg.render.layout

import kotlin.math.abs
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sign

/**
 * Where to break a justified paragraph's lines, chosen for the paragraph as a whole the way the printed cards are set
 * (a paragraph composer, after Knuth and Plass) rather than filling each line in turn as the site does. Every line is
 * scored by how far its spaces and letters must stretch or squeeze from their natural width, and the breaks with the
 * lowest total win: a line squeezes to take one more word only when that spares the lines after it a worse fate.
 *
 * A line is fitted to its width as the Scarlet & Violet scans show ([fit]): its spaces alone take the first
 * [freeSpace] of their width either way, then its letters take [glyphShare] of the rest, as far as [minGlyph] and
 * [maxGlyph], and its spaces the remainder (a line 30px short of the box prints its letters about 3% wider). Spaces
 * never squeeze below [minWordSpace] of their width, so a line that would has to break sooner; a line counts as loose
 * once its spaces are [maxWordSpace] of their width and its letters [maxGlyph] (at a growing cost). The last line never
 * stretches. Each line costs [linePenalty] besides, so a paragraph squeezes rather than run to a line more, as the
 * print does.
 */
class ParagraphComposer(
    val minWordSpace: Double = 0.6,
    val minGlyph: Double = 0.97,
    val maxGlyph: Double = 1.06,
    val freeSpace: Double = 0.15,
    val glyphShare: Double = 0.8,
    private val maxWordSpace: Double = 2.0,
    private val linePenalty: Double = 100.0,
) {
    /** How far a line's spaces (together) and letters (together) are widened, or with negative widths narrowed. */
    data class Fit(val spaces: Double, val letters: Double)

    /**
     * How a line of words [ink] wide (together) with [space] between them takes [extra] more width, or with a negative
     * [extra] gives it up; null when it can't give up that much.
     */
    fun fit(ink: Double, space: Double, extra: Double): Fit? {
        val squeeze = extra < 0
        var left = abs(extra)
        val spaceRoom = if (squeeze) space * (1 - minWordSpace) else Double.POSITIVE_INFINITY
        val glyphRoom = ink * if (squeeze) 1 - minGlyph else maxGlyph - 1
        var s = min(left, min(space * freeSpace, spaceRoom))
        left -= s
        var g = min(left * glyphShare, glyphRoom)
        left -= g
        // Whatever one can't take, the other does, as far as it may.
        val more = min(left, spaceRoom - s)
        s += more
        left -= more
        val rest = min(left, glyphRoom - g)
        g += rest
        left -= rest
        if (left > EPSILON) return null
        return Fit(extra.sign * s, extra.sign * g)
    }

    /**
     * The words that start a new line, by index, for words [boxes] wide with [glues] between them (glue `i` sits after
     * word `i`), on lines [width] wide, starting lines only at words [canBreak] allows. The first word, which starts the
     * first line, isn't listed.
     */
    fun breaks(boxes: List<Double>, glues: List<Double>, width: Double, canBreak: List<Boolean> = emptyList()): List<Int> {
        fun breakable(i: Int) = canBreak.getOrElse(i) { true }
        val n = boxes.size
        if (n <= 1) return emptyList()
        // best[j]: the least total for words 0 until j set on whole lines; from[j]: where the last of those lines starts.
        val best = DoubleArray(n + 1) { Double.POSITIVE_INFINITY }
        val from = IntArray(n + 1)
        best[0] = 0.0
        for (j in 1..n) {
            if (j < n && !breakable(j)) continue
            var ink = 0.0
            var space = 0.0
            var shortest = true
            for (i in j - 1 downTo 0) {
                ink += boxes[i]
                if (i < j - 1) space += glues[i]
                if (i > 0 && !breakable(i)) continue
                val cost = cost(ink, space, width, last = j == n, single = shortest) ?: break
                shortest = false
                val total = best[i] + cost
                if (total < best[j]) {
                    best[j] = total
                    from[j] = i
                }
            }
        }
        val starts = mutableListOf<Int>()
        var j = n
        while (j > 0) {
            val i = from[j]
            if (i > 0) starts += i
            j = i
        }
        return starts.reversed()
    }

    /**
     * A line's demerits, or null when it can't fit even squeezed all it may (and longer lines won't either). The
     * [single] shortest line that may end where it does has to go somewhere, however full.
     */
    private fun cost(ink: Double, space: Double, width: Double, last: Boolean, single: Boolean): Double? {
        val extra = width - ink - space
        val badness =
            if (extra < 0) {
                fit(ink, space, extra) ?: return if (single) OVERFULL else null
                SCALE * (-extra / (space * (1 - minWordSpace) + ink * (1 - minGlyph))).pow(3)
            } else if (last) {
                0.0
            } else {
                // A short line with no spaces to widen is as bad as a line gets (TeX's underfull box).
                val stretch = space * (maxWordSpace - 1) + ink * (maxGlyph - 1)
                if (space <= 0 || stretch <= 0) MAX_BADNESS else minOf(MAX_BADNESS, SCALE * (extra / stretch).pow(3))
            }
        return (linePenalty + badness).pow(2)
    }

    private companion object {
        const val SCALE = 100.0
        const val MAX_BADNESS = 10_000.0
        const val OVERFULL = 1e12
        const val EPSILON = 1e-6
    }
}
