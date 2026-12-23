package com.isycat.cardstudio.ptcg.plugin

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FolderSpecial
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.key.KeyEvent
import com.isycat.cardstudio.generator.GeneratorHost
import com.isycat.cardstudio.generator.GeneratorMenuItem
import com.isycat.cardstudio.kit.editor.CardEditorSession
import com.isycat.cardstudio.kit.editor.PluginPrefs
import com.isycat.cardstudio.kit.editor.SceneBuilder
import com.isycat.cardstudio.kit.io.localFile
import com.isycat.cardstudio.kit.ui.PartFields
import com.isycat.cardstudio.kit.ui.PreviewView
import com.isycat.cardstudio.kit.ui.SectionStates
import com.isycat.cardstudio.ptcg.editor.ArtStore
import com.isycat.cardstudio.ptcg.editor.BuiltScene
import com.isycat.cardstudio.ptcg.editor.CardEditor
import com.isycat.cardstudio.ptcg.editor.DesignChoices
import com.isycat.cardstudio.ptcg.editor.EditorActions
import com.isycat.cardstudio.ptcg.editor.PokemonArt
import com.isycat.cardstudio.ptcg.editor.SceneRenderer
import com.isycat.cardstudio.ptcg.editor.designPictures
import com.isycat.cardstudio.ptcg.model.PtcgCard
import com.isycat.cardstudio.ptcg.render.AssetPack
import com.isycat.cardstudio.ptcg.render.layout.DesignCatalog
import com.isycat.cardstudio.ptcg.ui.Parts
import com.isycat.cardstudio.ptcg.ui.Sections
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/**
 * Everything the card editor tab keeps while cardSTUDIO runs, for one [host]: the card and its history, its pictures,
 * the preview's view and the panels' state. It lives as long as the tab, so switching tabs loses nothing.
 */
class EditorSession(override val host: GeneratorHost, val catalog: DesignCatalog = DesignCatalog.bundled, scope: CoroutineScope? = null) :
    CardEditorSession<PtcgCard> {
    val scope: CoroutineScope = scope ?: CoroutineScope(SupervisorJob() + Dispatchers.Main)

    val prefs = PluginPrefs.of(host, PtcgGenerator.ID, "cardSTUDIO PTCG plugin preferences")

    /** The design pictures ([designPictures]). */
    val pack: AssetPack = designPictures(prefs, host)
    val art = ArtStore(pack, PokemonArt(host.configDir?.let { localFile(it, "pokemon") }))
    val editor = CardEditor(prefs, art)
    val renderer = SceneRenderer(art, catalog)
    val scenes = SceneBuilder<PtcgCard, BuiltScene>("ptcg-cards", renderer::prepare, renderer::build)
    override val actions = EditorActions(editor, scenes, host, this.scope, catalog)
    val choices = DesignChoices(catalog)
    val view = PreviewView()
    val sections = SectionStates(startCollapsed = setOf(Sections.MISC))
    val fields = PartFields(editor, Parts)

    /** True while the preview has keyboard focus, so Delete removes the picked picture or move rather than text. */
    var previewFocused by mutableStateOf(false)

    init {
        warmUp(catalog)
        editor.newCard(actions.starter(), blank = true)
    }

    /** The card's file commands, for the shell's menu and the preview's file menu: the kit's, and Frames folder…. */
    override val menuItems: List<GeneratorMenuItem> get() = actions.menuItems(
        listOfNotNull(
            GeneratorMenuItem("Frames folder…", actions::chooseFramesFolder, null, Icons.Outlined.FolderSpecial)
                .takeIf { actions.canChooseFramesFolder },
        ),
    )

    /** The tab's shortcuts, for keys no field took (the kit's). */
    override fun onKeyEvent(event: KeyEvent): Boolean = actions.onKey(event, view, previewFocused)

    companion object {
        /**
         * Fills the catalogue's lookups once, here, on one thread: they're filled lazily and aren't safe to fill from the
         * scene thread and the UI at once, but reading them afterwards is.
         */
        fun warmUp(catalog: DesignCatalog) {
            CATEGORIES.forEach { catalog.idOf(it, "") }
            catalog.eras.forEach { catalog.subLabel(it) }
        }

        private val CATEGORIES =
            listOf(
                "baseSets",
                "supertypes",
                "types",
                "subtypes",
                "variations",
                "rarities",
                "regulationMarks",
                "setIcons",
                "rarityIcons",
                "nameSymbols",
                "typeImages",
            )
    }
}
