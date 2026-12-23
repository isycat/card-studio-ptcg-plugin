package com.isycat.cardstudio.ptcg.render.layout

import com.isycat.cardstudio.kit.text.MarkupText
import com.isycat.cardstudio.kit.text.MarkupToken
import com.isycat.cardstudio.ptcg.model.CardSymbols
import com.isycat.cardstudio.ptcg.model.EnergyType
import com.isycat.cardstudio.ptcg.model.Markup

/**
 * Card text in the site's markup. Icon tokens become the site's symbol-font characters (`[type:psychic]` and `[P]` as
 * `[P]`, `[ex]` as `[e]`); a token nothing knows, and any other bracket or backslash, is escaped so it prints as typed.
 * The site's text styles (`**bold**`, `__italic__`, `==small==`…) pass through. An apostrophe after a letter is printed
 * as the cards print it, curly (`opponent’s`), and so are double quotes (`“Last-Ditch”`); after a digit (`5'11"`) they
 * stay foot and inch marks.
 */
object ViewerText {
    private val APOSTROPHE = Regex("""(?<=\p{L})'""")

    fun of(text: String): String {
        if (text.isEmpty()) return text
        return buildString {
            for (part in Markup.parse(text)) {
                when (part) {
                    is MarkupText -> append(escape(quotes(part.text.replace(APOSTROPHE, "\u2019"), lastOrNull())))
                    is MarkupToken -> {
                        val c = EnergyType.of(part)?.code ?: CardSymbols.of(part)?.char
                        if (c != null) append('[').append(c).append(']') else append(escape(part.source))
                    }
                }
            }
        }
    }

    /** [s] with its double quotes curled: opening at the start of a word, closing after one; [before] precedes it. */
    private fun quotes(s: String, before: Char?): String {
        if ('"' !in s) return s
        return buildString {
            var previous = before
            for (c in s) {
                append(
                    when {
                        c != '"' || previous?.isDigit() == true -> c
                        previous == null || previous.isWhitespace() || previous in "([{" -> '\u201C'
                        else -> '\u201D'
                    },
                )
                previous = c
            }
        }
    }

    private fun escape(s: String): String = buildString {
        for (c in s) {
            if (c == '\\' || c == '[' || c == ']') append('\\')
            append(c)
        }
    }
}
