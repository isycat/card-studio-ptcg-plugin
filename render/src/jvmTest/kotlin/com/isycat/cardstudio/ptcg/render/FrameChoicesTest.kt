package com.isycat.cardstudio.ptcg.render

import com.isycat.cardstudio.ptcg.model.Design
import com.isycat.cardstudio.ptcg.model.PtcgCard
import com.isycat.cardstudio.ptcg.render.layout.DesignCatalog
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Every design the pickers can ask for has a frame in the pack, its own or the nearest: one that was split into layers, or
 * one of the few kept whole. Nothing is drawn.
 */
class FrameChoicesTest {
    private val catalog = DesignCatalog.bundled

    private fun split(design: Design): Boolean {
        val frame = catalog.templateUrl(catalog.ids(PtcgCard(design = design)))
        return FrameLayerIndex.of(frame) != null || WHOLE.any(frame::endsWith)
    }

    @Test
    fun `every offered design has its frame, and names no other`() {
        assertEquals(emptyList(), catalog.designs.filterNot(::split))
        assertEquals(emptyList(), catalog.designs.filter { catalog.shownFor(it) != null })
    }

    @Test
    fun `a design no card has borrows a frame and names it`() {
        // Every look of an era on every stage, mechanic and type of the same kind.
        val asked = catalog.designs.groupBy { it.era to it.kind }.values.flatMap { offered ->
            val looks = offered.map { it.variation to it.rarity }.distinct()
            val cards = offered.map { it.copy(variation = null, rarity = null) }.distinct()
            cards.flatMap { card -> looks.map { (variation, rarity) -> card.copy(variation = variation, rarity = rarity) } }
        }.filterNot(catalog::exists)
        // The nearest is looked for among an era's designs: one in a few is enough of them.
        val sample = asked.filterIndexed { i, _ -> i % (asked.size / SAMPLE + 1) == 0 }
        assertEquals(emptyList(), sample.filterNot(::split))
        assertEquals(emptyList(), sample.filter { catalog.shownFor(it).isNullOrBlank() })
    }

    private companion object {
        const val SAMPLE = 5000

        /** The frames the pack has whole only. */
        val WHOLE = listOf(
            "exECard/supertypes/energy/types/base.png",
            "grass/subtypes/exBasic/variations/future/rarities/goldenFullArt.png",
            "lightning/subtypes/exStage1/variations/tera/rarities/goldenFullArt.png",
        )
    }
}
