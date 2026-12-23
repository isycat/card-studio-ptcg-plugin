package com.isycat.cardstudio.ptcg.editor

import com.isycat.cardstudio.ptcg.editor.DesignChoices.Field
import com.isycat.cardstudio.ptcg.model.CardKind
import com.isycat.cardstudio.ptcg.model.Design
import com.isycat.cardstudio.ptcg.model.PtcgCard
import com.isycat.cardstudio.ptcg.render.layout.DesignCatalog
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DesignChoicesTest {
    private val catalog = DesignCatalog.bundled
    private val choices = DesignChoices(catalog)
    private val exBasic = Design(type = "psychic", subtype = "ex-basic")

    @Test
    fun `every choice offered for a design lands on a design there's a frame for`() {
        val samples =
            listOf(
                exBasic,
                Design(kind = CardKind.TRAINER, type = "supporter", subtype = null),
                Design(era = "sword-and-shield", type = "fire"),
            )
        for (sample in samples.map(catalog::normalise)) {
            for (field in Field.entries) {
                for (value in choices.options(sample, field)) {
                    val picked = choices.with(sample, field, value)
                    assertTrue(catalog.exists(picked) || catalog.borrowedFrame(picked) != null, "$field = $value on $sample gave $picked")
                    assertEquals(value, field.get(picked), "$field = $value on $sample")
                }
            }
        }
    }

    @Test
    fun `changing the type keeps the stage`() {
        val fire = choices.with(exBasic, Field.TYPE, "fire")
        assertEquals("fire", fire.type)
        assertEquals("ex-basic", fire.subtype)
    }

    @Test
    fun `the options follow the choices above them`() {
        val kinds = choices.options(exBasic, Field.KIND)
        assertEquals(CardKind.entries.toList(), kinds)
        val trainerTypes = choices.options(Design(kind = CardKind.TRAINER, type = "item", subtype = null), Field.TYPE)
        assertTrue("supporter" in trainerTypes && "psychic" !in trainerTypes, "$trainerTypes")
    }

    @Test
    fun `any of the type's looks goes with any stage, on a borrowed frame`() {
        val mega = choices.withMechanic(catalog.normalise(Design(type = "psychic", subtype = "basic")), "ex-mega")
        assertEquals("ex-mega-basic", mega.subtype)
        assertTrue("futuristic" in choices.options(mega, Field.RARITY))
        assertTrue("thirtieth-rgb" in choices.options(mega, Field.RARITY))
        val futuristic = choices.with(mega, Field.RARITY, "futuristic")
        assertEquals(mega.copy(rarity = "futuristic"), futuristic)
        assertEquals(Design(type = "psychic", subtype = "ex-basic", rarity = "futuristic"), choices.catalog.borrowedFrame(futuristic))
        // The look stays through stage and mechanic changes, and goes where the type has none.
        assertEquals("futuristic", choices.withStage(futuristic, "stage-2").rarity)
        assertEquals("basic", choices.catalog.borrowedFrame(choices.withStage(futuristic, "stage-2"))?.subtype?.takeLast(5))
        assertEquals(null, choices.with(futuristic, Field.TYPE, "dark").rarity)
    }

    @Test
    fun `a borrowed frame keeps the card's own mechanic's symbol and draws the borrowed frame`() {
        val card = com.isycat.cardstudio.ptcg.model.PtcgCard(
            design = Design(type = "psychic", subtype = "ex-mega-basic", rarity = "futuristic"),
        )
        val ids = catalog.ids(card)
        assertTrue(catalog.templateUrl(ids).endsWith("/subtypes/exBasic/rarities/futuristic.png"), catalog.templateUrl(ids))
        val name = catalog.styles(ids)["name"]
        assertTrue(name["surnameSymbol"].str("src").orEmpty().endsWith("exSVMega.png"), name["surnameSymbol"].str("src"))
        assertEquals("#912a92", name.str("color"))
    }

    @Test
    fun `unset choices read as None`() {
        assertEquals(DesignChoices.NONE, choices.label(Field.RARITY, null))
        assertEquals("Pokémon", choices.label(Field.KIND, CardKind.POKEMON))
    }

    @Test
    fun `the Frame picker is offered only where a type has to borrow another type's frame`() {
        // Every type has its own basic frame: the type picker picks the frame, so there's no Frame picker.
        val basic = PtcgCard(design = catalog.normalise(Design(type = "psychic", subtype = "basic")))
        assertFalse(choices.frameMatters(basic, "psychic"), "each type has a frame of its own")
        // The futuristic look comes for six types only: the others borrow a frame.
        val futuristic = PtcgCard(design = catalog.normalise(Design(type = "psychic", subtype = "ex-basic", rarity = "futuristic")))
        assertTrue(choices.frameMatters(futuristic, "psychic"), "a dark Pokémon has no futuristic frame of its own")
        // A card already on another type's frame keeps the picker, to go back.
        assertTrue(choices.frameMatters(basic, "fire"), "a fire Pokémon on the psychic frame")
        // Not a Pokémon: no type picker, no Frame picker.
        val supporter = PtcgCard(design = catalog.normalise(Design(kind = CardKind.TRAINER, type = "supporter", subtype = null)))
        assertFalse(choices.frameMatters(supporter, "supporter"))
    }
}
