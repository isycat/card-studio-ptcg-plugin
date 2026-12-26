package com.isycat.cardstudio.ptcg.plugin

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.isycat.cardstudio.kit.editor.CardDocument
import com.isycat.cardstudio.kit.editor.CardPrefs
import com.isycat.cardstudio.kit.editor.CardSession
import com.isycat.cardstudio.kit.editor.CardStart
import com.isycat.cardstudio.kit.editor.SceneBuilder
import com.isycat.cardstudio.kit.ui.PanelOrder
import com.isycat.cardstudio.kit.ui.PartFields
import com.isycat.cardstudio.kit.ui.PicturePanelKeys
import com.isycat.cardstudio.ptcg.editor.ArtStore
import com.isycat.cardstudio.ptcg.editor.BuiltScene
import com.isycat.cardstudio.ptcg.editor.DesignChoices
import com.isycat.cardstudio.ptcg.editor.EditorActions
import com.isycat.cardstudio.ptcg.editor.SceneRenderer
import com.isycat.cardstudio.ptcg.editor.StepNames
import com.isycat.cardstudio.ptcg.model.CardCodec
import com.isycat.cardstudio.ptcg.model.PtcgCard
import com.isycat.cardstudio.ptcg.render.AssetPack
import com.isycat.cardstudio.ptcg.render.layout.DesignCatalog
import com.isycat.cardstudio.ptcg.ui.CardEditorScreen
import com.isycat.cardstudio.ptcg.ui.Parts
import com.isycat.cardstudio.ptcg.ui.Sections
import com.isycat.editormodule.extension.DocumentContext

/** Everything the editor of one open Pokémon card keeps: the card and its history, its pictures and how it's drawn. */
class EditorSession(context: DocumentContext, prefs: CardPrefs, start: CardStart<PtcgCard>, private val cards: PokemonCards) :
    CardSession<PtcgCard>(context, prefs, PANELS) {
    /** The design pictures. */
    val pack: AssetPack = cards.pack
    val art = ArtStore(pack, cards.pokemon, context.files, context.scope)

    override val editor = object : CardDocument<PtcgCard>(start, art, CardCodec) {
        override fun stepName(key: Any?): String = StepNames.of(key) ?: super.stepName(key)
    }

    // The designs are loaded by the time the editor shows, which is when these are first used.
    val catalog: DesignCatalog get() = cards.catalog
    val choices: DesignChoices get() = cards.choices
    private val renderer by lazy { SceneRenderer(art, catalog) }

    val scenes = SceneBuilder<PtcgCard, BuiltScene>(cards.thread, { renderer.prepare(it) }) { renderer.build(it) }
    override val actions = EditorActions(this, cards)
    override val fields = PartFields(editor, Parts)

    @Composable
    override fun Screen(modifier: Modifier) = CardEditorScreen(this, modifier)

    private companion object {
        val PANELS = PanelOrder(
            left = listOf(Sections.DESIGN) + PicturePanelKeys.ALL + Sections.VARIATION,
            right = listOf(Sections.CARD, Sections.MOVES, Sections.EFFECT, Sections.STATS, Sections.INFO, Sections.MISC),
            folded = setOf(Sections.MISC),
        )
    }
}
