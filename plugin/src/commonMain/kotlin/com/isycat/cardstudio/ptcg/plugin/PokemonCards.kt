package com.isycat.cardstudio.ptcg.plugin

import com.isycat.cardstudio.cards.Card
import com.isycat.cardstudio.kit.editor.CardEditorType
import com.isycat.cardstudio.kit.editor.CardPrefs
import com.isycat.cardstudio.kit.editor.CardSession
import com.isycat.cardstudio.kit.editor.CardStart
import com.isycat.cardstudio.kit.editor.FramesFolder
import com.isycat.cardstudio.kit.io.settingsFolder
import com.isycat.cardstudio.kit.pictures.sitePacksKnown
import com.isycat.cardstudio.kit.platform.pause
import com.isycat.cardstudio.kit.platform.singleThread
import com.isycat.cardstudio.ptcg.editor.ArtStore
import com.isycat.cardstudio.ptcg.editor.CardLayers
import com.isycat.cardstudio.ptcg.editor.DesignChoices
import com.isycat.cardstudio.ptcg.editor.PokemonArt
import com.isycat.cardstudio.ptcg.editor.SceneRenderer
import com.isycat.cardstudio.ptcg.editor.SitePack
import com.isycat.cardstudio.ptcg.model.CardCodec
import com.isycat.cardstudio.ptcg.model.Design
import com.isycat.cardstudio.ptcg.model.Move
import com.isycat.cardstudio.ptcg.model.PTCG_FILES
import com.isycat.cardstudio.ptcg.model.PtcgCard
import com.isycat.cardstudio.ptcg.model.importers.CardImporters
import com.isycat.cardstudio.ptcg.render.AssetPack
import com.isycat.cardstudio.ptcg.render.CopyrightLine
import com.isycat.cardstudio.ptcg.render.FrameLayerIndex
import com.isycat.cardstudio.ptcg.render.layout.DesignCatalog
import com.isycat.cardstudio.ptcg.render.roots
import com.isycat.cardstudio.ptcg.ui.PokeBall
import com.isycat.editormodule.extension.DocumentContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import toolkit.files.FilePath
import toolkit.files.FileStore

/**
 * Pokémon card files: `.ptcgcard`, and cards saved from the web's card makers as JSON. [folder] is where the plugin keeps
 * its settings, the card frames and the Pokémon artwork it fetched; null in the browser, which keeps none.
 */
class PokemonCards(folder: FilePath? = settingsFolder?.resolve("plugins/$ID")) : CardEditorType<PtcgCard>() {
    override val id = ID
    override val name = "Pokémon card"
    override val icon = PokeBall
    override val extensions = listOf(PtcgCard.EXTENSION)
    override val imports = listOf("json")
    override val importedName = "pokecardmaker / pokecardgenerator cards"
    override val codec = CardCodec

    /** The thread every Pokémon card is laid out and drawn on. */
    internal val thread: CoroutineDispatcher by lazy { singleThread("pokemon-cards") }

    internal val frames = FramesFolder(folder, holds = AssetPack.CDN_HOST, variable = "PTCG_ASSETS")

    /** The design pictures, for every open card and for printing. */
    internal val pack by lazy { AssetPack(AssetPack.roots(frames.folders()), SitePack.takeIf { sitePacksKnown }) }

    /** Reads the card frames from their folder, as it is now. */
    internal fun readFrames() = pack.use(AssetPack.roots(frames.folders()))

    /** The official artwork, kept from before or fetched. */
    internal val pokemon = PokemonArt(folder?.resolve("pokemon"))

    /** The designs, once they're [loaded]. */
    internal val catalog: DesignCatalog get() = DesignCatalog.bundled
    internal val choices by lazy { DesignChoices(catalog) }

    private var designs = false
    override val loaded: Boolean get() = designs && PTCG_FILES.here

    override suspend fun load() {
        PTCG_FILES.load()
        withContext(thread) {
            pack.loadIndex()
            DesignCatalog.load(::pause)
            pause()
            catalog.warmUp()
            pause()
            CopyrightLine.load(::pause)
            pause()
            FrameLayerIndex.load(::pause)
            // The editor is laid out next.
            pause()
        }
        designs = true
    }

    /** A new card: a basic Pokémon in the default design, with one attack to fill in. */
    override fun starter(): PtcgCard = PtcgCard(design = STARTER, moves = listOf(Move()))

    override fun canImport(text: String): Boolean = CardImporters.canImport(text)

    override fun imported(text: String): CardStart<PtcgCard> = CardImporters.import(text).let { importedStart(it.card, it.images) }

    override fun session(context: DocumentContext, start: CardStart<PtcgCard>): CardSession<PtcgCard> =
        EditorSession(context, CardPrefs(context.preferences, "ptcg"), start, this)

    override suspend fun drawn(card: PtcgCard, name: String, files: FileStore): List<Card> = coroutineScope {
        val art = ArtStore(pack, pokemon, files, this)
        val renderer = SceneRenderer(art, catalog)
        val scene = art.withAll(card) { withContext(thread) { renderer.build(card).scene } }
        listOf(CardLayers.printed(card, scene, name, thread))
    }

    companion object {
        const val ID = "com.isycat.cardstudio.ptcg"

        /** A new card's design. The catalogue offers it as it is. */
        internal val STARTER = Design()

        /**
         * Fills the catalogue's lookups once, on one thread: they're filled lazily and aren't safe to fill from the
         * scene thread and the UI at once, but reading them afterwards is.
         */
        private fun DesignCatalog.warmUp() {
            CATEGORIES.forEach { idOf(it, "") }
            eras.forEach { subLabel(it) }
        }

        private val CATEGORIES = listOf(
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
