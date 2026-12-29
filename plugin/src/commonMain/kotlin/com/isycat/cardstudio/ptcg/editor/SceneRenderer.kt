package com.isycat.cardstudio.ptcg.editor

import com.isycat.cardstudio.kit.platform.oneThread
import com.isycat.cardstudio.kit.platform.pause
import com.isycat.cardstudio.kit.platform.pauseWhenDue
import com.isycat.cardstudio.kit.ui.CardFrame
import com.isycat.cardstudio.ptcg.model.PtcgCard
import com.isycat.cardstudio.ptcg.render.CardScene
import com.isycat.cardstudio.ptcg.render.FrameLayerIndex
import com.isycat.cardstudio.ptcg.render.layout.CardViewer
import com.isycat.cardstudio.ptcg.render.layout.DesignCatalog

/** A card laid out for the preview: the [card] it shows, its [scene], and what [frame] it is drawn with. */
class BuiltScene(val card: PtcgCard, val scene: CardScene, val frame: CardFrame)

/** Renders cards for the preview and exports. [build] must run on the scene thread (the kit's SceneBuilder). */
class SceneRenderer(private val art: ArtStore, private val catalog: DesignCatalog = DesignCatalog.bundled) {
    // The card [prepare] laid out last and its scene, until [build] takes it.
    private var prepared: Pair<PtcgCard, CardScene>? = null

    /**
     * Measures [card]'s frame pictures, pausing between them, so [build], which comes next, doesn't have to; and lays the
     * card out for it where the app has one thread.
     */
    suspend fun prepare(card: PtcgCard) {
        CardViewer(art, catalog).measure(card, ::pause)
        if (!oneThread) return
        pause()
        prepared = card to CardScene.of(card, CardViewer(art, catalog), pauseWhenDue())
    }

    /** [card] laid out and drawn. */
    fun build(card: PtcgCard): BuiltScene {
        val scene = prepared?.takeIf { it.first === card }?.second ?: CardScene.of(card, CardViewer(art, catalog))
        prepared = null
        // A split frame is drawn from its layers, so it's there when they are: its whole picture isn't read.
        val picture = catalog.templateUrl(catalog.ids(card)).let { FrameLayerIndex.of(it)?.parts ?: it }
        val frame = when {
            card.misc.hideFrame -> CardFrame.Own
            art.pack.image(picture) == null && !art.pack.isFetching(picture) -> CardFrame.Missing(listOf(picture.substringAfter(CARDS)))
            // The design's panel says it of a look borrowed for another stage.
            catalog.borrowedFrame(card.design) != null -> CardFrame.Own
            else -> catalog.shownFor(card.design)?.let(CardFrame::Borrowed) ?: CardFrame.Own
        }
        return BuiltScene(card, scene, frame)
    }

    private companion object {
        const val CARDS = "/assets/cards/"
    }
}
