package com.isycat.cardstudio.ptcg.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PokedexTest {
    @Test
    fun `every Pokémon is there, with its forms apart`() {
        assertTrue(Pokedex.all.size > 1000)
        assertEquals("Lampent", Pokedex.of("lampent")?.name)
        assertEquals(26, Pokedex.of("raichu-alola")?.dex)
        assertEquals("Alolan Raichu", Pokedex.of("raichu-alola")?.name)
        assertEquals(Pokedex.all.size, Pokedex.all.map { it.id }.distinct().size)
    }

    @Test
    fun `names are found whatever their case, accents and punctuation`() {
        assertEquals("flabebe", Pokedex.named("flabebe")?.id)
        assertEquals("mr-mime", Pokedex.named("mr mime")?.id)
        assertEquals("farfetchd", Pokedex.named("Farfetch'd")?.id)
        assertEquals("nidoran-f", Pokedex.named("Nidoran♀")?.id)
        assertEquals("raichu", Pokedex.named("RAICHU")?.id)
        assertNull(Pokedex.named("Not A Pokémon"))
        assertNull(Pokedex.named(""))
    }

    @Test
    fun `search offers names that start with it first, then forms, then the rest`() {
        val raichu = Pokedex.search("raichu", 8).map { it.id }
        assertEquals("raichu", raichu.first())
        assertTrue("raichu-alola" in raichu)
        assertEquals("lampent", Pokedex.search("lampe", 8).first().id)
        assertTrue(Pokedex.search("", 8).isEmpty())
        assertEquals(3, Pokedex.search("a", 3).size)
    }

    @Test
    fun `a card ties to the Pokémon it evolves from, by the one chosen or by its name`() {
        assertEquals("pokemon:lampent", PtcgCard(evolvesFrom = "Lampent").evolvesFromPicture?.source)
        val chosen = PtcgCard(evolvesFrom = "Raichu", evolvesFromPokemon = "raichu-alola")
        assertEquals("pokemon:raichu-alola", chosen.evolvesFromPicture?.source)
        val own = PtcgCard(evolvesFrom = "Lampent", evolvesFromArt = ArtLayer("C:/art/lampent.png"))
        assertEquals("C:/art/lampent.png", own.evolvesFromPicture?.source)
        assertNull(PtcgCard(evolvesFrom = "Someone").evolvesFromPicture)
    }
}
