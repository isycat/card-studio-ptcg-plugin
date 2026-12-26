package com.isycat.cardstudio.ptcg.editor

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.isycat.cardstudio.cards.Card
import com.isycat.cardstudio.kit.editor.CardActions
import com.isycat.cardstudio.kit.editor.ExportedCard
import com.isycat.cardstudio.kit.editor.LayeredPicture
import com.isycat.cardstudio.kit.editor.moved
import com.isycat.cardstudio.layered.PixelLayer
import com.isycat.cardstudio.ptcg.model.Effects
import com.isycat.cardstudio.ptcg.model.Markup
import com.isycat.cardstudio.ptcg.model.Move
import com.isycat.cardstudio.ptcg.model.MoveKind
import com.isycat.cardstudio.ptcg.model.PtcgCard
import com.isycat.cardstudio.ptcg.plugin.EditorSession
import com.isycat.cardstudio.ptcg.plugin.PokemonCards
import com.isycat.cardstudio.ptcg.render.CardExport
import com.isycat.cardstudio.ptcg.render.CardScene
import kotlinx.coroutines.withContext
import kotlin.math.roundToLong

/**
 * What the editor's menu items, buttons and shortcuts do beyond the kit's: the card's moves and effects, and the exports.
 */
@Suppress("TooManyFunctions") // One entry point per menu item, button and shortcut.
class EditorActions(session: EditorSession, private val cards: PokemonCards) :
    CardActions<PtcgCard>(session.editor, session.context, cards, session.prefs) {
    private val editor = session.editor
    private val art = session.art
    private val scenes = session.scenes

    /** Whether the effects are being offered, to put one on the card. */
    var showingEffects by mutableStateOf(false)

    override fun suggestedName(): String = fileNameFor(Markup.plainText(editor.card.name))

    override val pictureLayers = ArtLayers

    /** Puts [effect] on the card, over its other pictures, placed as its site places it, and picks it. */
    fun addEffect(effect: Effects.Effect) {
        showingEffects = false
        editor.edit(name = "Add effect") { card -> card.copy(art = card.art + effect.layer()) }
        editor.pick("art:${editor.card.art.lastIndex}")
    }

    /** Takes a card database's stats line, pasted or dropped: its weakness, resistance and retreat. */
    override fun receiveText(text: String): Boolean {
        val stats = TypedText.parseStats(text) ?: return false
        editor.edit(name = STATS_STEP) { stats.applyTo(it) }
        return true
    }

    // Editing that several places offer.

    /** Adds an attack or ability after the others, and asks for its name. */
    fun addMove(kind: MoveKind) {
        editor.edit(name = "Add ${if (kind == MoveKind.ABILITY) "ability" else "attack"}") { card ->
            card.copy(moves = card.moves + Move(kind = kind))
        }
        editor.pick("move:${editor.card.moves.lastIndex}")
    }

    fun removeMove(index: Int) {
        editor.edit(name = "Remove move") { card -> card.copy(moves = card.moves.filterIndexed { i, _ -> i != index }) }
        if (editor.picked == "move:$index") editor.picked = null
    }

    /** Moves the [index]th move to [to] in the card's order. */
    fun moveMove(index: Int, to: Int) {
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

    override val frames get() = cards.frames

    override fun readFrames() = cards.readFrames()

    /** Removes the picked picture or move, as Delete does over the preview. True when there was one. */
    override fun deletePicked(): Boolean {
        if (super.deletePicked()) return true
        val picked = editor.picked ?: return false
        val index = picked.removePrefix("move:").takeIf { it != picked }?.toIntOrNull() ?: return false
        removeMove(index)
        return true
    }

    // Exports.

    override fun exported(): ExportedCard = Exported(editor.card, suggestedName())

    /** [card] as the exports draw it. */
    private inner class Exported(private val card: PtcgCard, private val name: String) : ExportedCard {
        private suspend fun scene(): CardScene = art.withAll(card) { scenes.withScene(card) { it.scene } }

        override suspend fun png(): ByteArray = scene().let { withContext(scenes.dispatcher) { CardExport.png(CardExport.draw(it)) } }

        // A layer for each part, named as the preview names it; parts printed in white ink only are left out.
        override suspend fun layers(): LayeredPicture {
            val scene = scene()
            val parts = withContext(scenes.dispatcher) { CardExport.drawParts(scene, shown = { !it.whiteOnly }) }
            return LayeredPicture(
                CardExport.width(scene),
                CardExport.height(scene),
                parts.map { PixelLayer(it.part.displayName, it.width, it.height, it.rgba, it.x, it.y) },
            )
        }

        override suspend fun printed(): Card = CardLayers.printed(card, scene(), name, scenes.dispatcher)
    }

    companion object {
        /** The farthest a move is offset either way, in card pixels: well past any card's moves box. */
        const val MAX_MOVE_OFFSET = 400.0
    }
}
