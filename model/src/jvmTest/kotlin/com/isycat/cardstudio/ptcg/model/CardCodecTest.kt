package com.isycat.cardstudio.ptcg.model

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CardCodecTest {
    private val espeon =
        PtcgCard(
            design = Design(type = "psychic", subtype = "ex-stage-1", rarity = "full-art"),
            name = "Espeon",
            hp = "260",
            evolvesFrom = "Eevee",
            moves = listOf(Move(name = "Solar Beatdown", cost = "PC", damage = "30x")),
            weakness = TypedAmount(listOf(EnergyType.DARKNESS), "x2"),
            resistance = TypedAmount(listOf(EnergyType.FIGHTING), "-30"),
            retreat = 1,
            info = CardInfo(illustrator = "isycat", number = "5", total = "9"),
            layers = mapOf("name" to listOf("Color")),
        )

    @Test
    fun `a card survives a save and load`() {
        assertEquals(espeon, CardCodec.decode(CardCodec.encode(espeon)))
    }

    @Test
    fun `text YAML would misread is kept as written`() {
        val card =
            PtcgCard(
                name = "[ex] first: # not a comment",
                hp = "070",
                flavor = "Line one.\n\nLine two, 'quoted' and \"double\".",
                moves = listOf(Move(name = "- dash", damage = "-", text = "yes")),
                info = CardInfo(number = "005", total = "true", regulation = "null"),
            )
        assertEquals(card, CardCodec.decode(CardCodec.encode(card)))
    }

    @Test
    fun `files are written in their compact forms with defaults left out`() {
        val text = CardCodec.encode(espeon)
        assertTrue(text.startsWith("version: ${PtcgCard.CURRENT_VERSION}\n"), text)
        assertTrue("cost: \"PC\"" in text || "cost: PC" in text, text)
        assertTrue("weakness: \"dark x2\"" in text || "weakness: dark x2" in text, text)
        assertTrue("type: \"psychic\"" in text || "type: psychic" in text, text)
        // The design is always spelled out; everything else at its default is left out.
        assertTrue("era: scarlet-and-violet" in text && "kind: pokemon" in text && "subtype: ex-stage-1" in text, text)
        assertTrue("misc:" !in text && "flavor:" !in text && "variation:" !in text, text)
    }

    @Test
    fun `hand-written shorthand reads`() {
        val card =
            CardCodec.decode(
                """
                version: 1
                design:
                  type: dark
                moves:
                  - name: Claw
                    cost: "[D][D] C"
                    damage: 200
                weakness: G x2
                """.trimIndent(),
            )
        assertEquals("dark", card.design.type)
        assertEquals(listOf(EnergyType.DARKNESS, EnergyType.DARKNESS, EnergyType.COLORLESS), card.moves.single().costTypes)
        assertEquals(TypedAmount(listOf(EnergyType.GRASS), "x2"), card.weakness)
    }

    @Test
    fun `a format 2 card keeps its frame whole and its pictures under the border`() {
        val card =
            CardCodec.decode(
                """
                version: 2
                design:
                  type: dark
                art:
                  - source: art.png
                    placement: over-border
                  - source: top.png
                    placement: above-frame
                misc:
                  omitFrame: true
                """.trimIndent(),
            )
        // format 2's omitFrame left out the frame's face, which format 3's (its border strip) isn't
        assertFalse(card.misc.omitFrame)
        assertEquals(listOf(ArtPlacement.OVER_FACE, ArtPlacement.ABOVE_FRAME), card.art.map { it.placement })
        assertEquals(PtcgCard.CURRENT_VERSION, card.version)
    }

    @Test
    fun `a newer or foreign file fails with a clear message`() {
        val newer = assertFailsWith<IllegalArgumentException> { CardCodec.decode("version: 99\n") }
        assertTrue("newer" in newer.message.orEmpty())
        val foreign = assertFailsWith<IllegalArgumentException> { CardCodec.decode("name: x\n") }
        assertTrue("no version" in foreign.message.orEmpty())
    }

    @Test
    fun `pictures are kept by their whole path, and relative ones from older cards are made whole`() {
        val dir = File("cards").absoluteFile
        assertEquals(File(dir, "ch.png").path, CardCodec.pathFor(File(dir, "art/../ch.png")))
        val old =
            PtcgCard(
                art = listOf(ArtLayer("ch.png"), ArtLayer("https://example.com/a.png"), ArtLayer("effect:sparkles")),
                evolvesFromArt = ArtLayer("../lampent.png"),
            )
        val whole = CardCodec.withWholePaths(old, dir)
        assertEquals(
            listOf(File(dir, "ch.png").path, "https://example.com/a.png", "effect:sparkles"),
            whole.art.map { it.source },
        )
        assertEquals(File(dir.parentFile, "lampent.png").path, whole.evolvesFromArt?.source)
        assertEquals(whole, CardCodec.withWholePaths(whole, dir))
        // Another system's whole paths stay as they are.
        val windows = PtcgCard(art = listOf(ArtLayer("""C:\cards\ch.png"""), ArtLayer("/home/me/ch.png")))
        assertEquals(windows, CardCodec.withWholePaths(windows, dir))
        assertNull(CardCodec.fileFor("library:sv-h", dir))
    }
}
