package com.isycat.cardstudio.ptcg.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.isycat.cardstudio.kit.ui.AddButton
import com.isycat.cardstudio.kit.ui.FieldNote
import com.isycat.cardstudio.kit.ui.Hint
import com.isycat.cardstudio.kit.ui.SettingCard
import com.isycat.cardstudio.kit.ui.SettingRow
import com.isycat.cardstudio.kit.ui.SmallIconButton
import com.isycat.cardstudio.kit.ui.partArea
import com.isycat.cardstudio.kit.ui.partField
import com.isycat.cardstudio.kit.ui.selectsPart
import com.isycat.cardstudio.ptcg.model.Move
import com.isycat.cardstudio.ptcg.model.MoveKind
import com.isycat.cardstudio.ptcg.model.PtcgCard
import com.isycat.cardstudio.ptcg.plugin.EditorSession
import com.isycat.compose.ditto.Choice
import com.isycat.compose.ditto.Ditto
import com.isycat.compose.ditto.DittoIcons
import com.isycat.compose.ditto.Drop
import com.isycat.compose.ditto.LabelColumn
import com.isycat.compose.ditto.PropertyRows
import com.isycat.compose.ditto.ReorderList
import com.isycat.compose.ditto.SegmentedChoice

/** Each attack and ability in a box of its own, dragged into another order, and buttons to add more. */
@Composable
internal fun MovesSection(session: EditorSession, card: PtcgCard, icons: FieldIcons) {
    val picked = session.editor.picked?.removePrefix("move:")?.toIntOrNull()?.takeIf { "move:$it" == session.editor.picked }
    if (card.moves.isEmpty()) Hint("No abilities or attacks.")
    ReorderList(
        card.moves.indices.toList(),
        { moved, to -> session.actions.moveMove(moved.single(), placeOf(moved.single(), to)) },
        chosen = setOfNotNull(picked),
        gap = 8.dp,
    ) { index -> card.moves.getOrNull(index)?.let { MoveEditor(session, index, it, index == picked, icons) } }
    Row(horizontalArrangement = Arrangement.spacedBy(Ditto.sizes.gap)) {
        AddButton("Add attack", DittoIcons.Add) { session.actions.addMove(MoveKind.ATTACK) }
        AddButton("Add ability", DittoIcons.Add) { session.actions.addMove(MoveKind.ABILITY) }
    }
}

/** Where the [index]th move is once it's dropped at [to]. */
private fun placeOf(index: Int, to: Drop<Int>): Int {
    val before = if (to.where == Drop.Where.Before) to.at else to.at + 1
    return if (index < before) before - 1 else before
}

/**
 * One move: attack or ability, its name, an attack's cost and damage (typed as `PPC` and `30x`, shown as the card shows
 * them), and its text. Filled while it's [picked], here or on the card.
 */
@Composable
private fun MoveEditor(session: EditorSession, index: Int, move: Move, picked: Boolean, icons: FieldIcons) {
    val part = "move:$index"
    fun set(property: String, change: (Move) -> Move) {
        session.editor.edit("$part:$property") { c -> c.copy(moves = c.moves.mapIndexed { i, m -> if (i == index) change(m) else m }) }
    }
    SettingCard(picked, Modifier.partArea(part)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SegmentedChoice(
                listOf(Choice(MoveKind.ATTACK, "Attack"), Choice(MoveKind.ABILITY, "Ability")),
                move.kind,
                { k -> set("kind") { it.copy(kind = k) } },
            )
            Spacer(Modifier.weight(1f))
            SmallIconButton("Remove", DittoIcons.Delete) { session.actions.removeMove(index) }
        }
        PropertyRows(column = remember { LabelColumn(LABELS) }) {
            SettingRow("Name") {
                IconTextField(move.name, { v ->
                    set("name") { it.copy(name = v) }
                }, icons, Modifier.weight(1f).partField(part, field = "$part:name"))
            }
            if (move.kind == MoveKind.ATTACK) {
                SettingRow("Cost") {
                    Row(Modifier.weight(1f), Arrangement.spacedBy(4.dp), Alignment.CenterVertically) {
                        CostField(move.cost, { v -> set("cost") { it.copy(cost = v) } }, icons, Modifier.weight(1f).selectsPart(part))
                        FieldNote("Damage")
                        DamageField(move.damage, { v ->
                            set("damage") { it.copy(damage = v) }
                        }, icons, Modifier.width(DAMAGE_WIDTH).selectsPart(part))
                    }
                }
            }
            SettingRow("Text") {
                IconTextField(
                    move.text,
                    { v -> set("text") { it.copy(text = v) } },
                    icons,
                    Modifier.weight(1f).selectsPart(part),
                    singleLine = false,
                    placeholder = if (move.kind == MoveKind.ABILITY) "What the ability does" else "What the attack does",
                )
            }
        }
    }
}

private val LABELS = 56.dp
private val DAMAGE_WIDTH = 76.dp
