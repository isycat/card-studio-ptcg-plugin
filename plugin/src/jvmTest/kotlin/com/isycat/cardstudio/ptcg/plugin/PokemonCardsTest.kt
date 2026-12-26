package com.isycat.cardstudio.ptcg.plugin

import com.isycat.cardstudio.ptcg.TestCards
import com.isycat.cardstudio.ptcg.model.ArtLayer
import com.isycat.cardstudio.ptcg.model.CardCodec
import com.isycat.cardstudio.ptcg.model.LayerTags
import com.isycat.cardstudio.ptcg.model.PtcgCard
import com.isycat.cardstudio.ptcg.withArt
import kotlinx.coroutines.runBlocking
import toolkit.files.FilePath
import toolkit.files.systemFiles
import java.nio.file.Files
import kotlin.io.path.writeText
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/** Card files as the program prints them. */
class PokemonCardsTest {
    private fun saved(name: String, text: String): FilePath =
        FilePath.of(Files.createTempDirectory("ptcg-cards").resolve(name).apply { writeText(text) }.toString())

    private fun cards(card: PtcgCard) = runBlocking { TestCards.game.cards(systemFiles, saved("Ink.ptcgcard", CardCodec.encode(card))) }

    @Test
    fun `a new card's design is one the catalogue offers as it is`() =
        assertEquals(TestCards.design(PtcgCard().design), TestCards.game.starter().design)

    @Test
    fun `a card prints on White then Color, then its own tags as they first appear`() {
        val card = TestCards.ex.withArt().let {
            it.copy(
                layers = mapOf("name" to listOf("Foil", "Color")),
                art = it.art.map { a ->
                    a.copy(layers = listOf("Spot", LayerTags.WHITE))
                },
            )
        }
        val printed = cards(card).single()
        assertEquals("Ink", printed.name)
        assertEquals(listOf(LayerTags.WHITE, LayerTags.COLOR, "Foil", "Spot"), printed.layers.map { it.tag })
    }

    /** "pokemon and magic cards might be 88.9x63.5/64/64.2 in our creators instead of 88x63, fix it". */
    @Test
    fun `every layer is 63 by 88 mm at the sheet's resolution, and drawn the same each time`() {
        val color = cards(TestCards.basic).single().layers.single { it.tag == LayerTags.COLOR }
        assertEquals(2803 to 3915, color.widthPx to color.heightPx)
        val pixels = runBlocking { color.pixels() }
        assertEquals(2803 * 3915 * 4, pixels.size)
        assertContentEquals(pixels, runBlocking { color.pixels() })
    }

    @Test
    fun `a card whose picture is gone still prints, and a file that isn't a card says why`() {
        assertTrue(cards(TestCards.ex.copy(art = listOf(ArtLayer("gone.png")))).single().layers.isNotEmpty())
        assertFailsWith<IllegalArgumentException> { runBlocking { TestCards.game.cards(systemFiles, saved("x.ptcgcard", "not a card")) } }
    }
}
