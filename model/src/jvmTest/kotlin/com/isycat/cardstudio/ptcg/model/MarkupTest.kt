package com.isycat.cardstudio.ptcg.model

import com.isycat.cardstudio.kit.text.MarkupText
import com.isycat.cardstudio.kit.text.MarkupToken
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class MarkupTest {
    @Test
    fun `splits text and tokens with their ranges`() {
        val parts = Markup.parse("Attach a [P] Energy, [type:psychic] too")
        assertEquals(
            listOf(
                MarkupText("Attach a ", 0..8),
                MarkupToken("P", 9..11),
                MarkupText(" Energy, ", 12..20),
                MarkupToken("type", 21..34, argument = "psychic"),
                MarkupText(" too", 35..38),
            ),
            parts,
        )
    }

    @Test
    fun `a token's inner range is what's between its brackets`() {
        val token = Markup.tokens("Mega Lucario [mega-ex]").single()
        assertEquals("mega-ex", "Mega Lucario [mega-ex]".substring(token.inner.first, token.inner.last + 1))
    }

    @Test
    fun `escaped and unclosed brackets are plain text`() {
        assertEquals("[P] and [ open", Markup.plainText("\\[P\\] and [ open"))
        assertEquals(emptyList(), Markup.tokens("[] [ ] [a\nb]"))
    }

    @Test
    fun `escape makes any text read back as itself`() {
        val text = "50% [odd] \\ text"
        assertEquals(text, Markup.plainText(Markup.escape(text)))
    }

    @Test
    fun `the caret is inside a token only between its brackets`() {
        val text = "a [P] b"
        assertNull(Markup.tokenAround(text, 2)) // before [
        assertEquals("P", Markup.tokenAround(text, 3)?.name) // after [
        assertEquals("P", Markup.tokenAround(text, 4)?.name) // before ]
        assertNull(Markup.tokenAround(text, 5)) // after ]
    }

    @Test
    fun `type tokens resolve short and long forms`() {
        // Single letters are capitals: a lowercase one is another symbol ([c] is the champion mark).
        val tokens = Markup.tokens("[P][type:darkness][energy:dark][C][c][ex]")
        assertEquals(
            listOf(EnergyType.PSYCHIC, EnergyType.DARKNESS, EnergyType.DARKNESS, EnergyType.COLORLESS, null, null),
            tokens.map(EnergyType::of),
        )
    }

    @Test
    fun `curly brackets make tokens too, as pkmncards writes them`() {
        val text = "weak: {D}×2 | resist: {F}-30 and [P]"
        val tokens = Markup.tokens(text)
        assertEquals(listOf("D", "F", "P"), tokens.map { it.name })
        assertEquals(listOf(true, true, false), tokens.map { it.curly })
        assertEquals(listOf("{D}", "{F}", "[P]"), tokens.map { it.source })
        assertEquals(listOf(EnergyType.DARKNESS, EnergyType.FIGHTING, EnergyType.PSYCHIC), tokens.map(EnergyType::of))
        // A bracket of the other kind doesn't close one, and escaped braces are text.
        assertEquals(emptyList(), Markup.tokens("{P] [P}"))
        assertEquals("{P} and [P]", Markup.plainText("\\{P\\} and \\[P\\]"))
        assertEquals("a {b} [c]", Markup.plainText(Markup.escape("a {b} [c]")))
    }

    @Test
    fun `types go by their names and short forms of them`() {
        fun type(token: String) = EnergyType.of(Markup.tokens(token).single())
        assertEquals(EnergyType.FIRE, type("[fire]"))
        assertEquals(EnergyType.LIGHTNING, type("{Lightning}"))
        assertEquals(EnergyType.PSYCHIC, type("[psy]"))
        assertEquals(EnergyType.COLORLESS, type("[col]"))
        assertEquals(EnergyType.DARKNESS, type("[dark]"))
        assertEquals(EnergyType.DARKNESS, type("[drk]"))
        assertEquals(EnergyType.FIGHTING, type("[fgt]"))
        assertEquals(EnergyType.METAL, type("[steel]"))
        assertEquals(EnergyType.LIGHTNING, type("[elec]"))
        // Two types start "fi"; one letter in lower case is a symbol; symbols keep their names.
        assertNull(type("[fi]"))
        assertNull(type("[f]"))
        assertNull(type("[mega]"))
        assertNull(type("[star]"))
        assertEquals("[psychic]", EnergyType.PSYCHIC.token)
        assertEquals("[darkness]", EnergyType.DARKNESS.token)
    }
}
