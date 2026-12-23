package com.isycat.cardstudio.ptcg.render

import com.isycat.cardstudio.kit.pictures.alphaOf
import org.jetbrains.skia.Image
import kotlin.math.sqrt

/**
 * How round a frame picture's corners are: where it rounds off the card's corner itself, the radius of that curve, so
 * what's drawn over the frame (foils, effects, pictures set over it) is cut to the card's own edge and nothing shows
 * outside it. The eras round their cards differently, from about 31 pixels (X & Y) to 44 (Sun & Moon, Pocket) in the
 * frames' 745 pixels across.
 */
object FrameCorners {
    /**
     * Each of [frame]'s corners' radius (top left, top right, bottom right, bottom left), in [frame]'s own pixels, or
     * null for a corner the frame doesn't round off itself: one it leaves see-through (a full-art window), or square.
     */
    fun of(frame: Image): List<Double?> = measured(frame)

    /**
     * Each of [frame]'s corners' own outline, as far into the card as [of] looks: for each line in from the card's top or
     * bottom edge (the first the edge itself), how far in from its side the frame first draws at all, in [frame]'s own
     * pixels, never further in than the line before it (a corner's outline only comes out towards the card's side), and
     * smoothed to its convex hull ([hull]: no steps);
     * null for a corner the frame leaves see-through (a full-art window: it draws nothing on its first line there, nor
     * on its last). What's cut to it covers every pixel the frame draws, its soft edge too, whatever the curve's shape.
     */
    fun outline(frame: Image): List<DoubleArray?> = outlines.getOrPut(frame) {
        val reach = (minOf(frame.width, frame.height) * REACH).toInt().coerceAtLeast(MIN_REACH)
        listOf(false to false, true to false, true to true, false to true).map { (right, bottom) ->
            val px = cornerAlpha(frame, reach, right, bottom) ?: return@map null
            fun alpha(i: Int, j: Int): Int {
                val x = if (right) reach - 1 - i else i
                val y = if (bottom) reach - 1 - j else j
                return px[y * reach + x].toInt() and BYTE
            }
            val first = IntArray(reach) { j -> (0 until reach).firstOrNull { alpha(it, j) > 0 } ?: reach }
            if (first[0] == reach && first[reach - 1] == reach) return@map null
            for (j in 1 until reach) first[j] = minOf(first[j], first[j - 1])
            hull(first)
        }
    }

    private val outlines = RecentlyUsed<Image, List<DoubleArray?>>(KEPT)

    /**
     * The outline [first] (each line's first drawn pixel) smoothed to its convex hull, from the card's outer side: for
     * each line, the least of the hull's x across the line, so the hull passes outside every drawn pixel, with no steps.
     */
    private fun hull(first: IntArray): DoubleArray {
        // Each line's outer corners: (first, j) and (first, j + 1); the hull's outer chain, top to bottom.
        val points = first.indices.flatMap { j -> listOf(first[j].toDouble() to j.toDouble(), first[j].toDouble() to j + 1.0) }
        val chain = ArrayList<Pair<Double, Double>>()
        for (p in points) {
            while (chain.size >= 2) {
                val (ax, ay) = chain[chain.size - 2]
                val (bx, by) = chain[chain.size - 1]
                // Keep only turns that bend away from the card (towards x = 0).
                if ((bx - ax) * (p.second - ay) - (by - ay) * (p.first - ax) >= 0) chain.removeAt(chain.size - 1) else break
            }
            chain += p
        }
        fun xAt(y: Double): Double {
            val i = chain.indexOfFirst { it.second >= y }.coerceAtLeast(1)
            val (ax, ay) = chain[i - 1]
            val (bx, by) = chain[i]
            return if (by == ay) minOf(ax, bx) else ax + (bx - ax) * (y - ay) / (by - ay)
        }
        return DoubleArray(first.size) { j -> minOf(xAt(j.toDouble()), xAt(j + 1.0)) }
    }

    private fun measured(frame: Image): List<Double?> = measured.getOrPut(frame) {
        val reach = (minOf(frame.width, frame.height) * REACH).toInt().coerceAtLeast(MIN_REACH)
        listOf(false to false, true to false, true to true, false to true).map { (right, bottom) ->
            cornerAlpha(frame, reach, right, bottom)?.let { corner(it, reach, right, bottom) }
        }
    }

    // The alpha of [frame]'s [reach] × [reach] corner pixels, one byte each ([alphaOf]).
    private fun cornerAlpha(frame: Image, reach: Int, right: Boolean, bottom: Boolean): ByteArray? =
        alphaOf(frame, if (right) frame.width - reach else 0, if (bottom) frame.height - reach else 0, reach, reach)

    /**
     * The radius of the curve a corner of a frame (its [reach] × [reach] pixels' alpha) rounds off with, measured
     * from the corner as if it were the top left one: where its opacity reaches half along the diagonal (between pixels,
     * in proportion), the curve's radius being that over 1 - 1/√2. Null when the corner pixel is already half opaque,
     * the diagonal never gets there, or the frame isn't solid (SOLID) along both edges for EDGE pixels past the curve.
     */
    private fun corner(px: ByteArray, reach: Int, right: Boolean, bottom: Boolean): Double? {
        fun alpha(i: Int, j: Int): Int {
            val x = if (right) reach - 1 - i else i
            val y = if (bottom) reach - 1 - j else j
            return px[y * reach + x].toInt() and BYTE
        }
        if (alpha(0, 0) >= HALF) return null
        val i = (1 until reach).firstOrNull { alpha(it, it) >= HALF } ?: return null
        val before = alpha(i - 1, i - 1)
        val across = i - 1 + (HALF - before).toDouble() / (alpha(i, i) - before)
        val radius = (across + 0.5) / (1 - 1 / sqrt(2.0))
        val past = radius.toInt() + 1
        val solid = past + EDGE <= reach && (past until past + EDGE).all { alpha(it, INSIDE) >= SOLID && alpha(INSIDE, it) >= SOLID }
        return radius.takeIf { solid }
    }

    private val measured = RecentlyUsed<Image, List<Double?>>(KEPT)

    // How far into each corner it's looked at, as a share of the picture's shorter side (real cards round theirs at
    // about 6%), and at least.
    private const val REACH = 0.12
    private const val MIN_REACH = 16

    // Half opaque, where the curve is; solid, as the edges past it must be, for EDGE pixels, INSIDE the edge (the
    // outermost pixels may be soft).
    private const val HALF = 128
    private const val SOLID = 224
    private const val EDGE = 8
    private const val INSIDE = 2

    // How many frames' corners are kept measured.
    private const val KEPT = 16

    private const val BYTE = 0xFF
}
