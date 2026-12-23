package com.isycat.cardstudio.ptcg.model

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.fail

/**
 * Files leave defaults out, so a format version's defaults are part of the format and must never change. This pins
 * every default of the current format. If it fails, a default (or a field) changed: put it back, or bump
 * [PtcgCard.CURRENT_VERSION], add a migration in [CardCodec], and add a snapshot for the new version.
 */
class CardFormatTest {
    private fun snapshot(version: Int) = javaClass.getResource("/format/v$version-defaults.yaml")?.readText()

    @Test
    fun `the current format's defaults are the ones pinned for it`() {
        val actual = CardCodec.encodeWithDefaults(PtcgCard()) +
            "\n# A move, a weakness, a picture and a text style at their defaults:\n" +
            CardCodec.encodeWithDefaults(
                PtcgCard(
                    moves = listOf(Move()),
                    weakness = TypedAmount(),
                    evolvesFromArt = ArtLayer(source = "a.png"),
                    misc = Misc(textStyles = mapOf("name" to TextStyle())),
                ),
            )
        val expected = snapshot(PtcgCard.CURRENT_VERSION)
        if (expected == null) {
            val out = File("build/format/v${PtcgCard.CURRENT_VERSION}-defaults.yaml")
            out.parentFile.mkdirs()
            out.writeText(actual)
            fail("No snapshot for format ${PtcgCard.CURRENT_VERSION}; wrote one to ${out.absolutePath} to review and add")
        }
        assertEquals(expected, actual, "A default changed: see CardFormatTest's documentation")
    }

    @Test
    fun `a format 3 file reads with its border strip as format 3 drew it`() {
        val card =
            CardCodec.decode(
                """
                version: 3
                design:
                  era: scarlet-and-violet
                  kind: pokemon
                  type: fire
                  subtype: basic
                misc:
                  omitFrame: true
                """.trimIndent(),
            )
        assertEquals(Misc(omitFrame = true), card.misc)
        assertEquals(PtcgCard.CURRENT_VERSION, card.version)
    }

    @Test
    fun `the border strip's own settings are written only when they're changed`() {
        val plain = CardCodec.encode(PtcgCard())
        assertFalse("strip" in plain, plain)
        val changed = PtcgCard(misc = Misc(stripOpacity = 0.5, stripHue = 30.0, stripSaturation = 0.0, stripBrightness = 1.2))
        assertEquals(changed.misc, CardCodec.decode(CardCodec.encode(changed)).misc)
    }

    @Test
    fun `a sparse format 1 file means the same card it always has`() {
        val card =
            CardCodec.decode(
                """
                version: 1
                design:
                  era: scarlet-and-violet
                  kind: pokemon
                  type: fire
                  subtype: basic
                name: Charmander
                """.trimIndent(),
            )
        assertEquals(
            PtcgCard(design = Design(era = "scarlet-and-violet", type = "fire", subtype = "basic"), name = "Charmander"),
            card,
        )
        assertEquals(Misc(), card.misc)
        assertEquals(0, card.retreat)
    }
}
