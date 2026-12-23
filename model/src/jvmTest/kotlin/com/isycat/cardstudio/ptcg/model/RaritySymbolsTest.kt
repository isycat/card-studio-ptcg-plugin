package com.isycat.cardstudio.ptcg.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class RaritySymbolsTest {
    @Test
    fun `each era offers the symbols its real cards print, by name`() {
        val sv = RaritySymbols.of("scarlet-and-violet").map { it.name }
        assertEquals(listOf("Common", "Uncommon", "Rare"), sv.take(3))
        assertTrue("Special Illustration Rare" in sv && "Hyper Rare" in sv && "Ace Spec" in sv, "$sv")
        assertEquals(listOf("Common", "Uncommon", "Rare", "Amazing Rare", "Promo"), RaritySymbols.of("sword-and-shield").map { it.name })
        assertEquals(listOf("Common", "Uncommon", "Rare"), RaritySymbols.of("diamond-and-pearl").map { it.name })
        assertEquals("One Diamond", RaritySymbols.of("pocket").first().name)
        // Every name is a name: no picture file's.
        val all = listOf("scarlet-and-violet", "sword-and-shield", "pocket", "ex").flatMap(RaritySymbols::of)
        assertTrue(all.none { '.' in it.name || '/' in it.name || it.name.startsWith("rarity-") }, all.joinToString { it.name })
    }

    @Test
    fun `a symbol is named by its value, or by the generator's picture of it`() {
        assertEquals("Common", RaritySymbols.named("common")?.name)
        assertEquals("Hyper Rare", RaritySymbols.named("library:cmkp8ornm0008msbiklqa00oj")?.name)
        val picture = "https://pokecard-static.b-cdn.net/assets/img/scarlet-violet/rarity-special-illustration-rare.webp"
        assertEquals("Special Illustration Rare", RaritySymbols.named(picture)?.name)
        assertNull(RaritySymbols.named("C:/cards/my-mark.png"))
    }
}
