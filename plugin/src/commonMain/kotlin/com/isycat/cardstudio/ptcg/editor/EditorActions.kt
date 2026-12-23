package com.isycat.cardstudio.ptcg.editor

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.isycat.cardstudio.generator.GeneratorCard
import com.isycat.cardstudio.generator.GeneratorHost
import com.isycat.cardstudio.kit.editor.CardActions
import com.isycat.cardstudio.kit.editor.ExportedCard
import com.isycat.cardstudio.kit.editor.LayeredPicture
import com.isycat.cardstudio.kit.editor.Problem
import com.isycat.cardstudio.kit.editor.SceneBuilder
import com.isycat.cardstudio.kit.io.LocalFile
import com.isycat.cardstudio.kit.io.hasWholePath
import com.isycat.cardstudio.kit.io.name
import com.isycat.cardstudio.kit.io.parentFile
import com.isycat.cardstudio.kit.io.path
import com.isycat.cardstudio.kit.io.writeBytes
import com.isycat.cardstudio.kit.platform.FileDialogs
import com.isycat.cardstudio.kit.platform.LayeredPart
import com.isycat.cardstudio.kit.platform.ioDispatcher
import com.isycat.cardstudio.kit.platform.openExported
import com.isycat.cardstudio.kit.platform.openWithSystem
import com.isycat.cardstudio.kit.platform.writeLayered
import com.isycat.cardstudio.ptcg.model.ArtLayer
import com.isycat.cardstudio.ptcg.model.Effects
import com.isycat.cardstudio.ptcg.model.Markup
import com.isycat.cardstudio.ptcg.model.Move
import com.isycat.cardstudio.ptcg.model.MoveKind
import com.isycat.cardstudio.ptcg.model.PtcgCard
import com.isycat.cardstudio.ptcg.model.importers.CardImporters
import com.isycat.cardstudio.ptcg.plugin.PtcgGenerator
import com.isycat.cardstudio.ptcg.render.CardExport
import com.isycat.cardstudio.ptcg.render.layout.DesignCatalog
import com.isycat.compose.ui.FileTypeFilter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToLong

/**
 * What the editor's menu items, buttons and shortcuts do beyond the kit's new, open, save, import, paste and drop: the
 * card's artwork, moves and effects, the frames folder, the exports and sending the card to cardSTUDIO.
 */
@Suppress("TooManyFunctions") // One entry point per menu item, button and shortcut.
class EditorActions(
    val editor: CardEditor,
    private val scenes: SceneBuilder<PtcgCard, BuiltScene>,
    host: GeneratorHost,
    scope: CoroutineScope,
    private val catalog: DesignCatalog = DesignCatalog.bundled,
) : CardActions<PtcgCard>(editor, host, scope) {
    /** Whether the effects are being offered, to put one on the card. */
    var showingEffects by mutableStateOf(false)

    override val cardFiles = CARDS
    override val importedFiles = WEB_CARDS

    /** A new card: a basic Pokémon in the default design, with one attack to fill in. */
    override fun starter(): PtcgCard = PtcgCard(design = catalog.normalise(PtcgCard().design), moves = listOf(Move()))

    override val generatorId = PtcgGenerator.ID

    override fun canImport(text: String): Boolean = CardImporters.canImport(text)

    override fun importText(text: String, fileName: String?) {
        runCatching { CardImporters.import(text) }
            .onSuccess { imported ->
                editor.openImported(imported.card, imported.images)
                host.showStatus(fileName?.let { "Imported $it" } ?: "Imported the card")
            }.onFailure { report(fileName?.let { "Couldn't import $it" } ?: "Couldn't import the card", it) }
    }

    override fun suggestedName(): String = fileNameFor(Markup.plainText(editor.card?.name.orEmpty()))

    // Pictures, paste and drop.

    override val pictureLayers = ArtLayers

    /** Puts [effect] on the card, over its other pictures, placed as its site places it, and picks it. */
    fun addEffect(effect: Effects.Effect) {
        showingEffects = false
        if (editor.card == null) editor.newCard(starter())
        editor.edit(name = "Add effect") { card -> card.copy(art = card.art + effect.layer()) }
        editor.pick("art:${checkNotNull(editor.card).art.lastIndex}")
    }

    /** Takes a card database's stats line, pasted or dropped: its weakness, resistance and retreat. */
    override fun receiveText(text: String): Boolean {
        val stats = text.takeIf { editor.card != null }?.let(TypedText::parseStats) ?: return false
        editor.edit(name = STATS_STEP) { stats.applyTo(it) }
        return true
    }

    // Editing that several places offer.

    /** Adds an attack or ability after the others, and asks for its name. */
    fun addMove(kind: MoveKind) {
        editor.edit(name = "Add ${if (kind == MoveKind.ABILITY) "ability" else "attack"}") { card ->
            card.copy(moves = card.moves + Move(kind = kind))
        }
        editor.pick("move:${checkNotNull(editor.card).moves.lastIndex}")
    }

    fun removeMove(index: Int) {
        editor.edit(name = "Remove move") { card -> card.copy(moves = card.moves.filterIndexed { i, _ -> i != index }) }
        if (editor.picked == "move:$index") editor.picked = null
    }

    /** Moves the [index]th move [by] places, up the card for a negative [by]. */
    fun moveMove(index: Int, by: Int) {
        val card = editor.card ?: return
        val to = (index + by).coerceIn(0, card.moves.lastIndex)
        if (to == index) return
        editor.edit(name = "Reorder moves") { it.copy(moves = it.moves.moved(index, to)) }
        if (editor.picked == "move:$index") editor.picked = "move:$to"
    }

    /** Sets how far the [index]th move sits below where the design puts it, in whole card pixels; quick changes merge. */
    fun offsetMove(index: Int, offsetY: Double) {
        val y = offsetY.coerceIn(-MAX_MOVE_OFFSET, MAX_MOVE_OFFSET).roundToLong().toDouble()
        editor.edit("move:$index:offset") { card ->
            card.copy(moves = card.moves.mapIndexed { i, m -> if (i == index) m.copy(offsetY = y) else m })
        }
    }

    /** Whether the card frames can come from a folder of the user's: where the shell gives the plugin a folder (the desktop). */
    val canChooseFramesFolder: Boolean get() = host.configDir != null

    /**
     * Asks for the folder the card frames are kept in (one holding `assets`, `assets-hq` or both, as the plugin's own
     * folder does) and draws cards with its frames from then on.
     */
    fun chooseFramesFolder() {
        if (!canChooseFramesFolder) return
        scope.launch {
            val start = prefs.framesDir ?: host.configDir
            val dir = FileDialogs.pickFolder("Choose the frames folder", start, "Use this folder") ?: return@launch
            if (!FramesFolder.holdsFrames(dir)) {
                problem =
                    Problem(
                        "No card frames in ${dir.name}",
                        "${dir.path}\n\nThe frames folder holds the frames in a folder named ${FramesFolder.FRAMES}, " +
                            "and the upscaled ones in ${FramesFolder.HQ_FRAMES}. Choose the folder that has them.",
                    )
                return@launch
            }
            prefs.framesDir = dir
            editor.art.usePack(FramesFolder.folders(dir, host.configDir))
            host.showStatus("Card frames now come from ${dir.path}")
            bubbles.show("Frames folder set", Icons.Rounded.Check)
        }
    }

    /** Removes the picked picture or move, as Delete does over the preview. True when there was one. */
    override fun deletePicked(): Boolean {
        if (super.deletePicked()) return true
        val picked = editor.picked ?: return false
        val index = picked.removePrefix("move:").takeIf { it != picked }?.toIntOrNull() ?: return false
        removeMove(index)
        return true
    }

    // Exports.

    override fun exported(): ExportedCard? = editor.card?.let(::Exported)

    override fun sheetCardsOf(card: PtcgCard): List<ExportedCard> = listOf(Exported(card))

    /** [card] as the exports draw it. */
    private inner class Exported(private val card: PtcgCard) : ExportedCard {
        override suspend fun png(): ByteArray = scenes.withScene(card) { CardExport.png(CardExport.draw(it.scene)) }

        // A layer for each part, named as the preview names it; parts printed in white ink only are left out.
        override suspend fun layers(): LayeredPicture = scenes.withScene(card) { built ->
            val scene = built.scene
            val parts = CardExport.drawParts(scene, shown = { !it.whiteOnly })
            LayeredPicture(
                CardExport.width(scene),
                CardExport.height(scene),
                parts.map { LayeredPart(it.part.displayName, it.width, it.height, it.rgba, it.x, it.y) },
            )
        }

        override suspend fun sheetCard(source: String?): GeneratorCard =
            scenes.withScene(card) { CardLayers.generatorCard(card, it.scene, suggestedName(), source) }
    }

    companion object {
        val CARDS = FileTypeFilter("Pokémon cards", PtcgCard.EXTENSION)
        val WEB_CARDS = FileTypeFilter("pokecardmaker / pokecardgenerator cards", "json")

        /** The farthest a move is offset either way, in card pixels: well past any card's moves box. */
        const val MAX_MOVE_OFFSET = 400.0
    }
}
