package com.isycat.cardstudio.ptcg.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import com.isycat.cardstudio.kit.card.CardHitMap
import com.isycat.cardstudio.kit.ui.CardView
import com.isycat.cardstudio.kit.ui.OnCardEditing
import com.isycat.cardstudio.kit.ui.PartDrag
import com.isycat.cardstudio.kit.ui.PreviewPart
import com.isycat.cardstudio.kit.ui.PreviewScene
import com.isycat.cardstudio.kit.ui.movePicture
import com.isycat.cardstudio.kit.ui.rect
import com.isycat.cardstudio.ptcg.editor.ArtLayers
import com.isycat.cardstudio.ptcg.editor.CardLayers
import com.isycat.cardstudio.ptcg.editor.DesignLook
import com.isycat.cardstudio.ptcg.model.LayerTags
import com.isycat.cardstudio.ptcg.plugin.EditorSession
import com.isycat.cardstudio.ptcg.render.CardExport
import com.isycat.cardstudio.ptcg.render.CardScene

/**
 * The card as the editor shows it: laid out as it's printed, its fields edited where they're printed ([CardFieldEdits]). A
 * picked move is dragged up or down to offset it, and the arrow keys nudge a picked picture or move.
 */
internal fun cardView(session: EditorSession, look: DesignLook, icons: FieldIcons) = OnCardEditing(
    session.editor,
    session.fields,
    CardFieldEdits(session, look, icons),
).let { onCard ->
    CardView(
        scenes = session.scenes,
        pictures = ArtLayers,
        layers = CardLayers::tags,
        exportScale = CardExport::scale,
        onKey = { previewKey(it, session, onCard) },
        onCard = onCard,
        partDrag = moveDrag(session),
    ) { ScenePreview(it.scene) }
}

/**
 * A Pokémon [CardScene] as a [PreviewScene]. A field is printed where its ink is, or in its hit box while it prints nothing
 * yet; the White layer is drawn as a mask.
 */
private class ScenePreview(private val scene: CardScene) : PreviewScene {
    override val size: Size get() = scene.size
    override val cornerShare: Float = CORNER_SHARE
    override val hits: CardHitMap get() = scene.hits

    override fun partAt(at: Offset): PreviewPart? = scene.partAt(at)?.let { PreviewPart(it.key, it.bounds) }

    override fun boundsOf(key: String): Rect? = scene.boundsOf(key)

    override fun nameOf(key: String): String? = scene.parts.firstOrNull { it.key == key }?.displayName ?: scene.hits.of(key)?.label

    override fun printedBox(key: String): Rect? = scene.inkOf(key) ?: scene.hits.of(key)?.rect() ?: scene.boundsOf(key)

    override fun draw(scope: DrawScope, layer: String?) = scene.draw(scope, layer, asMask = layer == LayerTags.WHITE)

    override val drawings: List<String> = scene.parts.map { it.key }

    override fun drawPart(scope: DrawScope, index: Int) = scene.drawAlone(scope, scene.parts[index])
}

/** Dragging a picked move up or down offsets it, measured from where the drag began. */
private fun moveDrag(session: EditorSession) = PartDrag { picked, at ->
    val index = picked.removePrefix("move:").takeIf { it != picked }?.toIntOrNull() ?: return@PartDrag null
    val scene = session.scenes.scene?.scene ?: return@PartDrag null
    if (scene.boundsOf("move:$index")?.contains(at) != true) return@PartDrag null
    val start = session.editor.card.moves.getOrNull(index)?.offsetY ?: 0.0
    return@PartDrag { travel: Offset -> session.actions.offsetMove(index, start + travel.y) }
}

/** Enter edits the picked part where it's printed, and the arrows nudge a picked picture or move. */
private fun previewKey(event: KeyEvent, session: EditorSession, onCard: OnCardEditing): Boolean {
    val step = if (event.isShiftPressed) NUDGE_BIG else 1.0
    return when (event.key) {
        Key.Enter, Key.NumPadEnter -> editPicked(session, onCard)
        Key.DirectionUp -> nudge(session, 0.0, -step)
        Key.DirectionDown -> nudge(session, 0.0, step)
        Key.DirectionLeft -> nudge(session, -step, 0.0)
        Key.DirectionRight -> nudge(session, step, 0.0)
        else -> false
    }
}

/** Enter over the preview edits what's picked where it's printed, or brings its field up in the panel. */
private fun editPicked(session: EditorSession, onCard: OnCardEditing): Boolean {
    val picked = session.editor.picked ?: return false
    val field = session.scenes.scene?.scene?.hits?.let { it.of(picked) ?: it.of("$picked:name") }
    if (field != null) {
        onCard.open(field.id)
    } else {
        session.editor.pick(picked, if (picked.startsWith("move:")) "$picked:name" else picked)
    }
    return true
}

/** Moves the picked picture, or the picked move up and down, by [dx] and [dy] card pixels. */
private fun nudge(session: EditorSession, dx: Double, dy: Double): Boolean {
    val editor = session.editor
    val picked = editor.picked.orEmpty()
    val index = picked.substringAfter(':', "").toIntOrNull()
    val move = index?.let { editor.card.moves.getOrNull(it) }
    val size = session.scenes.scene?.scene?.size
    return when {
        index != null && picked.startsWith("art:") && size != null -> {
            editor.movePicture(ArtLayers, index, Offset(dx.toFloat(), dy.toFloat()), size)
            true
        }
        index != null && move != null && picked.startsWith("move:") && dy != 0.0 -> {
            session.actions.offsetMove(index, move.offsetY + dy)
            true
        }
        else -> false
    }
}

private const val CORNER_SHARE = 0.045f
private const val NUDGE_BIG = 10.0
