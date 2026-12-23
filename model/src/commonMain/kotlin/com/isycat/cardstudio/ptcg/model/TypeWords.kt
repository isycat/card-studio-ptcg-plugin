package com.isycat.cardstudio.ptcg.model

import com.isycat.cardstudio.kit.text.MarkupPart
import com.isycat.cardstudio.kit.text.MarkupText
import com.isycat.cardstudio.kit.text.MarkupToken

/**
 * The types in a short typed value, an attack's cost or a weakness: type tokens (`[P]`, `{D}`, `[fire]`), and type
 * names and their short forms written without brackets ([EnergyType.match]), apart or run together and up to the
 * amount (`fire`, `psy`, `firex2`, `fire water`, `psypsycol`). A run of letters is read as types to its end where it
 * can be (`psypsycol` as psy, psy, col, not psyc, psy and a stray `ol`), taking the longest word at each step.
 */
object TypeWords {
    /**
     * [text] as plain runs and tokens, a type written without brackets being a [MarkupToken.bare] token. With
     * [codes], a run of capital type codes reads as one type each (`PPC`), as attack costs used to be written.
     */
    fun parse(text: String, codes: Boolean = false): List<MarkupPart> = Markup.parse(text).flatMap { part ->
        if (part is MarkupText) words(text, part.range, codes) else listOf(part)
    }

    /** The types [text] names, in order. */
    fun types(text: String, codes: Boolean = false): List<EnergyType> =
        parse(text, codes).filterIsInstance<MarkupToken>().mapNotNull(EnergyType::of)

    private fun words(text: String, range: IntRange, codes: Boolean): List<MarkupPart> {
        val parts = mutableListOf<MarkupPart>()
        var plainStart = range.first
        fun word(from: Int, until: Int) {
            if (from > plainStart) parts += MarkupText(text.substring(plainStart, from), plainStart until from)
            parts += MarkupToken(text.substring(from, until), from until until, bare = true)
            plainStart = until
        }
        var i = range.first
        while (i <= range.last) {
            if (!text[i].isLetter()) {
                i++
                continue
            }
            var end = i
            while (end <= range.last && text[end].isLetter()) end++
            if (codes && (i until end).all { text[it] in CODES }) {
                for (c in i until end) word(c, c + 1)
            } else {
                for (w in runWords(text, i, end)) word(w.first, w.last + 1)
            }
            i = end
        }
        if (plainStart <= range.last) parts += MarkupText(text.substring(plainStart, range.last + 1), plainStart..range.last)
        return parts
    }

    /** The type words in the run of letters from [start] until [end], from its start; any rest isn't a type (`firex`). */
    private fun runWords(text: String, start: Int, end: Int): List<IntRange> {
        // Where the rest of the run reads as types to its end, from each point.
        val whole = BooleanArray(end - start + 1)
        whole[end - start] = true
        for (at in end - 1 downTo start) {
            whole[at - start] = (at + 2..end).any { whole[it - start] && EnergyType.match(text.substring(at, it)) != null }
        }
        val words = mutableListOf<IntRange>()
        var at = start
        while (at < end) {
            val fits = (end downTo at + 2).filter { EnergyType.match(text.substring(at, it)) != null }
            // The longest word that leaves the rest readable, else the longest (the rest is the amount: `firex`).
            val until = fits.firstOrNull { whole[it - start] } ?: fits.firstOrNull() ?: break
            words += at until until
            at = until
        }
        return words
    }

    private val CODES = EnergyType.entries.map { it.code }.toSet()
}
