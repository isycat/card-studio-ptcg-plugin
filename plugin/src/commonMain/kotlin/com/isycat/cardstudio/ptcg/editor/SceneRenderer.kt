package com.isycat.cardstudio.ptcg.editor

import com.isycat.cardstudio.kit.platform.pause
import com.isycat.cardstudio.ptcg.model.PtcgCard
import com.isycat.cardstudio.ptcg.render.CardScene
import com.isycat.cardstudio.ptcg.render.FrameLayerIndex
import com.isycat.cardstudio.ptcg.render.layout.CardViewer
import com.isycat.cardstudio.ptcg.render.layout.DesignCatalog

/** A card laid out for the preview: the [card] it shows, its [scene], and whether its frame picture was missing. */
class BuiltScene(val card: PtcgCard, val scene: CardScene, val frameMissing: Boolean)

/** Renders cards for the preview and exports. [build] must run on the scene thread (the kit's SceneBuilder). */
class SceneRenderer(private val art: ArtStore, private val catalog: DesignCatalog = DesignCatalog.bundled) {
    /** Measures [card]'s frame pictures, pausing between them, so [build] doesn't have to. */
    suspend fun prepare(card: PtcgCard) = CardViewer(art, catalog).measure(card, ::pause)

    /** [card] laid out and drawn. */
    fun build(card: PtcgCard): BuiltScene {
        val scene = CardScene.of(card, CardViewer(art, catalog))
        // A split frame is drawn from its layers, so it's there when they are: its whole picture isn't read.
        val frame = catalog.templateUrl(catalog.ids(card)).let { FrameLayerIndex.of(it)?.parts ?: it }
        val frameMissing = !card.misc.hideFrame && art.pack.image(frame) == null && !art.pack.isFetching(frame)
        return BuiltScene(card, scene, frameMissing)
    }
}
