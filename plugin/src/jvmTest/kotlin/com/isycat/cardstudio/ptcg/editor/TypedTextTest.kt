package com.isycat.cardstudio.ptcg.editor

import com.isycat.cardstudio.ptcg.model.EnergyType
import com.isycat.cardstudio.ptcg.model.PtcgCard
import com.isycat.cardstudio.ptcg.model.TypedAmount
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class TypedTextTest {
    @Test
    fun `a weakness is typed as its type's name or a short form, and the amount`() {
        val darkTimesTwo = TypedAmount(listOf(EnergyType.DARKNESS), "x2")
        for (typed in listOf("darkness x2", "darkx2", "drk x2", "{D}×2", "[D] x2", "Darkness ×2")) {
            assertEquals(darkTimesTwo, TypedText.parseAmount(typed), typed)
        }
        assertEquals(TypedAmount(listOf(EnergyType.PSYCHIC), "x2"), TypedText.parseAmount("psyx2"))
        assertEquals(TypedAmount(listOf(EnergyType.FIRE), "x2"), TypedText.parseAmount("firex2"))
        assertEquals(TypedAmount(listOf(EnergyType.FIGHTING), "-30"), TypedText.parseAmount("{F}−30"))
        assertEquals(TypedAmount(listOf(EnergyType.FIRE, EnergyType.WATER), "x2"), TypedText.parseAmount("fire water x2"))
        assertEquals(TypedAmount(listOf(EnergyType.METAL), "x2"), TypedText.parseAmount("steel x2"))
    }

    @Test
    fun `an amount alone keeps what's typed, and nothing is no weakness`() {
        assertEquals(TypedAmount(emptyList(), "-30"), TypedText.parseAmount("-30"))
        assertNull(TypedText.parseAmount("  "))
    }

    @Test
    fun `a weakness reads back in its tidy form`() {
        assertEquals("darkness x2", TypedText.normaliseAmount("darkx2"))
        assertEquals("fighting -30", TypedText.normaliseAmount("{F}-30"))
        assertEquals("fire water x2", TypedText.normaliseAmount("firewaterx2"))
    }

    @Test
    fun `operators print as the card prints them`() {
        assertEquals('×', TypedText.printedAmount("darkx2", 4))
        assertEquals('−', TypedText.printedAmount("fighting -30", 9))
        assertEquals('x', TypedText.printedAmount("xyz", 0))
        assertEquals('×', TypedText.printedDamage("30x", 2))
        assertEquals('x', TypedText.printedDamage("xyz", 0))
        assertEquals('−', TypedText.printedCost("fire -", 5))
    }

    @Test
    fun `a pkmncards stats line fills weakness, resistance and retreat`() {
        val card = PtcgCard(retreat = 4)
        val pasted = assertNotNull(TypedText.parseStats("weak: {D}×2 | resist: {F}-30 | retreat: 2")).applyTo(card)
        assertEquals(TypedAmount(listOf(EnergyType.DARKNESS), "x2"), pasted.weakness)
        assertEquals(TypedAmount(listOf(EnergyType.FIGHTING), "-30"), pasted.resistance)
        assertEquals(2, pasted.retreat)
        val none = assertNotNull(TypedText.parseStats("weak: {R}×2 | resist: n/a | retreat: {C}{C}{C}")).applyTo(pasted)
        assertNull(none.resistance)
        assertEquals(3, none.retreat)
        assertNull(TypedText.parseStats("darkness x2"))
    }
}
