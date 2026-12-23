package com.isycat.cardstudio.ptcg.editor

import com.isycat.cardstudio.generator.GeneratorCard
import com.isycat.cardstudio.generator.GeneratorLayer
import com.isycat.cardstudio.ptcg.model.CardElement
import com.isycat.cardstudio.ptcg.model.LayerTags
import com.isycat.cardstudio.ptcg.model.PtcgCard
import com.isycat.cardstudio.ptcg.render.CardExport
import com.isycat.cardstudio.ptcg.render.CardScene

/** A card as cardSTUDIO takes it: one full-size image per layer tag its parts are printed on. */
object CardLayers {
    /** The tags [card]'s parts are on: White first, then Color, then any of the card's own, as they first appear. */
    fun tags(card: PtcgCard): List<String> {
        val used = (CardElement.entries.flatMap { card.tagsOf(it) } + card.art.flatMap { card.tagsOf(it) }).distinct()
        return used.sortedBy { BUILT_IN.indexOf(it).takeIf { i -> i >= 0 } ?: (BUILT_IN.size + used.indexOf(it)) }
    }

    /**
     * [scene] (laid out from [card]) as a [GeneratorCard] called [name]: an image per tag at full print size, the
     * White layer as the solid white the ink prints. Run it on the scene thread; [source] is shown as the layers' source.
     */
    fun generatorCard(card: PtcgCard, scene: CardScene, name: String, source: String?): GeneratorCard = GeneratorCard(
        name,
        tags(card).map { tag ->
            val image = CardExport.draw(scene, CardExport.HEIGHT, tag, asMask = tag == LayerTags.WHITE)
            GeneratorLayer(tag, image, source)
        },
    )

    private val BUILT_IN = listOf(LayerTags.WHITE, LayerTags.COLOR)
}
