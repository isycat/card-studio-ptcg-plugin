package com.isycat.cardstudio.ptcg.editor

import com.isycat.cardstudio.kit.editor.CardLinks
import com.isycat.cardstudio.ptcg.model.CardCodec
import com.isycat.cardstudio.ptcg.plugin.PtcgGenerator
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class CardLinkTest {
    private val card =
        CardCodec.decode(
            """
        version: 1
        design:
          era: scarlet-and-violet
          kind: pokemon
          type: psychic
          subtype: basic
        name: Mew
        hp: "70"
        moves:
        - name: Psy Ball
          cost: P
          damage: "30"
        - name: Mind Bend
          cost: PC
          damage: "60"
          text: Your opponent's Active Pokémon is now Confused.
        weakness: dark ×2
        resistance: fighting -30
        retreat: 1
        flavor: It drifts on the wind where no one is looking, and is seen only by those it chooses.
        info:
          illustrator: isycat
          regulation: G
          number: "151"
          total: "165"
        art:
        - source: pokemon:mew
            """.trimIndent(),
        )

    /** Copy link, a short link that opens the same card. */
    @Test
    fun `a card goes into a link and comes back the same`() {
        val link = CardLinks.link("https://example.web.app/", PtcgGenerator.ID, CardCodec.encode(card))
        val linked = assertNotNull(CardLinks.read(link.substringAfter('#')))
        assertEquals(PtcgGenerator.ID, linked.generatorId)
        assertEquals(CardCodec.decode(CardCodec.encode(card)), CardCodec.decode(linked.card))
        println("A PTCG card's link: ${link.length} characters, for ${CardCodec.encode(card).length} of card text")
        assertTrue(link.length < 1000, "${link.length} characters")
    }
}
