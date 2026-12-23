package com.isycat.cardstudio.ptcg.model

import com.isycat.cardstudio.kit.text.MarkupToken
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AmountsTest {
    @Test
    fun `weakness and resistance read as typed and print with card symbols`() {
        assertEquals("×2", Modifier.parse("x2", Operator.TIMES)?.printed)
        assertEquals("×2", Modifier.parse("×2", Operator.MINUS)?.printed)
        assertEquals("+10", Modifier.parse("+ 10", Operator.TIMES)?.printed)
        assertEquals("−30", Modifier.parse("-30", Operator.TIMES)?.printed)
        assertEquals("−30", Modifier.parse("–30", Operator.TIMES)?.printed)
    }

    @Test
    fun `a bare number takes the field's own operator`() {
        assertEquals("x2", Modifier.parse("2", Operator.TIMES)?.typed)
        assertEquals("-30", Modifier.parse("30", Operator.MINUS)?.typed)
    }

    @Test
    fun `anything else isn't an amount`() {
        assertNull(Modifier.parse("x", Operator.TIMES))
        assertNull(Modifier.parse("two", Operator.TIMES))
    }

    @Test
    fun `damage prints its operator after the number`() {
        assertEquals("30×", Damage.print("30x"))
        assertEquals("160+", Damage.print("160 +"))
        assertEquals("20−", Damage.print("20-"))
        assertEquals("200", Damage.print("200"))
        assertEquals("?", Damage.print("?"))
        assertEquals("30x", Damage.normalise("30 ×"))
    }

    @Test
    fun `costs read type names, short forms, tokens and the old codes, and a trailing modifier`() {
        val ppc = Cost(listOf(EnergyType.PSYCHIC, EnergyType.PSYCHIC, EnergyType.COLORLESS), null)
        for (typed in listOf(
            "psychic psychic colorless",
            "psy psy col",
            "psypsycol",
            "Psychic, Psychic, Colorless",
            "[P][psychic]{C}",
            "PPC",
        )) {
            assertEquals(ppc, Cost.parse(typed), typed)
        }
        assertEquals(Cost(listOf(EnergyType.FIRE), Operator.PLUS), Cost.parse("R+"))
        assertEquals(Cost(listOf(EnergyType.FIRE), Operator.PLUS), Cost.parse("fire +"))
        assertEquals("psychic psychic colorless -", Cost.normalise("[P][P] col -"))
        assertEquals("psychic psychic colorless", ppc.typed)
        assertEquals(Cost(emptyList(), null), Cost.parse(""))
        // A lone lowercase letter isn't a type, and two types start "fi".
        assertEquals(emptyList(), Cost.parse("p fi").types)
    }

    @Test
    fun `type words are found run together, up to the amount`() {
        assertEquals(listOf(EnergyType.FIRE), TypeWords.types("firex2"))
        assertEquals(listOf(EnergyType.PSYCHIC), TypeWords.types("psyx2"))
        assertEquals(listOf(EnergyType.FIRE, EnergyType.WATER), TypeWords.types("firewater x2"))
        assertEquals(listOf(EnergyType.DARKNESS), TypeWords.types("{D}×2"))
        val parts = TypeWords.parse("psyx2")
        assertEquals(listOf("psy", "x2"), parts.map { "psyx2".substring(it.range.first, it.range.last + 1) })
        assertTrue((parts[0] as MarkupToken).bare)
    }

    @Test
    fun `slugs are kebab case`() {
        assertEquals("ex-mega-stage-1", Slugs.kebab("exMegaStage1"))
        assertEquals("x-and-y-black-and-white", Slugs.kebab("xAndYBlackAndWhite"))
        assertEquals("ex-xybw", Slugs.kebab("exXYBW"))
        assertEquals("ex-e-card", Slugs.kebab("exECard"))
        assertEquals("thirtieth-rgb", Slugs.kebab("thirtiethRgb"))
    }
}
