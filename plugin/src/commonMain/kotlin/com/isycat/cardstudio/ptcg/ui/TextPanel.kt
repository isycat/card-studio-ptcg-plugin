package com.isycat.cardstudio.ptcg.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.SaveAlt
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.isycat.cardstudio.kit.editor.CardActions
import com.isycat.cardstudio.kit.ui.ControlHeight
import com.isycat.cardstudio.kit.ui.ControlShape
import com.isycat.cardstudio.kit.ui.DragHandle
import com.isycat.cardstudio.kit.ui.Hint
import com.isycat.cardstudio.kit.ui.PanelField
import com.isycat.cardstudio.kit.ui.PanelSection
import com.isycat.cardstudio.kit.ui.ReorderState
import com.isycat.cardstudio.kit.ui.Segmented
import com.isycat.cardstudio.kit.ui.SendToSheetButton
import com.isycat.cardstudio.kit.ui.SettingHint
import com.isycat.cardstudio.kit.ui.SettingRow
import com.isycat.cardstudio.kit.ui.SmallIconButton
import com.isycat.cardstudio.kit.ui.Tooltip
import com.isycat.cardstudio.kit.ui.partArea
import com.isycat.cardstudio.kit.ui.partField
import com.isycat.cardstudio.kit.ui.rememberReorderState
import com.isycat.cardstudio.kit.ui.reorderDrag
import com.isycat.cardstudio.kit.ui.reorderRow
import com.isycat.cardstudio.kit.ui.selectsPart
import com.isycat.cardstudio.ptcg.editor.CardLayers
import com.isycat.cardstudio.ptcg.editor.DesignLook
import com.isycat.cardstudio.ptcg.editor.STATS_STEP
import com.isycat.cardstudio.ptcg.editor.TypedText
import com.isycat.cardstudio.ptcg.model.BattleStyle
import com.isycat.cardstudio.ptcg.model.CardElement
import com.isycat.cardstudio.ptcg.model.CardInfo
import com.isycat.cardstudio.ptcg.model.EnergyType
import com.isycat.cardstudio.ptcg.model.Move
import com.isycat.cardstudio.ptcg.model.MoveKind
import com.isycat.cardstudio.ptcg.model.PtcgCard
import com.isycat.cardstudio.ptcg.model.TypedAmount
import com.isycat.cardstudio.ptcg.plugin.EditorSession
import com.isycat.compose.components.ClassicButtonDefaults
import com.isycat.compose.components.HoverTooltip
import com.isycat.compose.components.MiddleClickScroll
import com.isycat.compose.components.ScrollHintColumn
import com.isycat.compose.components.clearFocusOnPress

/**
 * The right panel: the card's words, section by section as they sit on the card (top, moves or effect, weakness and
 * retreat, the small print), the rarely needed Misc folded away at the end, and the button that sends the card to the
 * sheet under it all, where cardSTUDIO keeps its export button.
 */
@Composable
fun TextPanel(session: EditorSession, card: PtcgCard, look: DesignLook, icons: FieldIcons, modifier: Modifier = Modifier) {
    val background = MaterialTheme.colorScheme.surface
    Column(modifier.background(background)) {
        ScrollHintColumn(Modifier.weight(1f).fillMaxWidth(), fadeColor = background, middleClick = MiddleClickScroll.Drag) {
            val edit = session.editor
            PanelSection(Sections.CARD, "Card", session.sections) { CardSection(session, card, look, icons) }
            if (look.moves || card.moves.isNotEmpty()) {
                HorizontalDivider()
                PanelSection(
                    Sections.MOVES,
                    if (card.moves.any {
                            it.kind == MoveKind.ABILITY
                        }
                    ) {
                        "Abilities and attacks"
                    } else {
                        "Attacks"
                    },
                    session.sections,
                ) {
                    MovesSection(session, card, icons)
                }
            }
            if (look.effect || card.effect.isNotEmpty()) {
                HorizontalDivider()
                PanelSection(Sections.EFFECT, "Effect", session.sections) {
                    LabelledText(
                        "Text",
                        "effect",
                        card.effect,
                        look.effect,
                        icons,
                        singleLine = false,
                        placeholder = "What the card does",
                    ) { v ->
                        edit.edit("effect") { it.copy(effect = v) }
                    }
                }
            }
            if (hasStats(card, look)) {
                HorizontalDivider()
                PanelSection(Sections.STATS, "Weakness and retreat", session.sections) { StatsSection(session, card, look, icons) }
            }
            HorizontalDivider()
            PanelSection(Sections.INFO, "Small print", session.sections) { InfoSection(session, card, look, icons) }
            HorizontalDivider()
            PanelSection(Sections.MISC, "Misc", session.sections) { MiscSection(session, card, look, icons) }
            Spacer(Modifier.height(24.dp))
        }
        HorizontalDivider()
        SendButton(session, card, Modifier.fillMaxWidth().clearFocusOnPress().padding(12.dp))
    }
}

/** Whether the design prints a weakness, resistance or retreat cost, or the card has one anyway. */
private fun hasStats(card: PtcgCard, look: DesignLook): Boolean =
    listOf(look.weakness, look.resistance, look.retreat, card.weakness != null, card.resistance != null, card.retreat > 0).any { it }

/** The top of the card: its name, HP, what it evolves from, and the lines around them. */
@Composable
private fun CardSection(session: EditorSession, card: PtcgCard, look: DesignLook, icons: FieldIcons) {
    val editor = session.editor
    LabelledText("Name", "name", card.name, true, icons, placeholder = "e.g. Mewtwo [ex]") { v ->
        editor.edit("name") { it.copy(name = v) }
    }
    if (look.prefix || card.prefix.isNotEmpty()) {
        LabelledText(
            "Prefix",
            "name",
            card.prefix,
            look.prefix,
            icons,
            field = "name:prefix",
            symbols = false,
            placeholder = "e.g. Lotte's",
        ) { v ->
            editor.edit("prefix") { it.copy(prefix = v) }
        }
    }
    if (look.suffix || card.suffix.isNotEmpty()) {
        LabelledText("Suffix", "name", card.suffix, look.suffix, icons, field = "name:suffix", symbols = false) { v ->
            editor.edit("suffix") { it.copy(suffix = v) }
        }
    }
    if (look.level || card.level.isNotEmpty()) {
        SettingRow("Level") {
            PanelField(card.level, { v ->
                editor.edit("level") { it.copy(level = v) }
            }, Modifier.weight(1f).partField("name", "name:level"), placeholder = "e.g. 76")
        }
        if (!look.level) SettingHint(NOT_PRINTED)
    }
    if (look.hp || card.hp.isNotEmpty()) {
        SettingRow("HP") {
            PanelField(card.hp, { v ->
                editor.edit("hp") { it.copy(hp = v) }
            }, Modifier.weight(1f).partField("hp"), placeholder = "e.g. 120")
        }
        if (!look.hp) SettingHint(NOT_PRINTED)
    }
    if (look.evolvesFrom || card.evolvesFrom.isNotEmpty()) EvolvesFromField(session, card, look.evolvesFrom, look.evolvesFromArt)
    if (look.battleStyles) BattleStylesRow(session, card)
    if (look.dex || card.dex.isNotEmpty()) {
        LabelledText(
            "Pokédex",
            "dex",
            card.dex,
            look.dex,
            icons,
            placeholder = "e.g. NO. 0150  Genetic Pokémon  HT: 6'7\"",
            symbols = false,
        ) { v ->
            editor.edit("dex") { it.copy(dex = v) }
        }
    }
}

/**
 * The card's battle styles, each on or off; the marks print in the order they were turned on (Deoxys FST 120 prints
 * Fusion, Single, then Rapid Strike).
 */
@Composable
internal fun BattleStylesRow(session: EditorSession, card: PtcgCard) {
    SettingRow("Battle style") {
        ToggleSegments(
            options = BattleStyle.entries.map { it to it.displayName.removeSuffix(" Strike") },
            on = card.battleStyles.toSet(),
            onToggle = { style, on ->
                session.editor.edit(name = "Change battle style") { c ->
                    c.copy(battleStyles = if (on) c.battleStyles - style + style else c.battleStyles - style)
                }
            },
            modifier = Modifier.weight(1f).selectsPart(CardElement.BATTLE_STYLES.id),
        )
    }
}

/** Each move in a box of its own, and buttons to add more. */
@Composable
private fun MovesSection(session: EditorSession, card: PtcgCard, icons: FieldIcons) {
    val reorder = rememberReorderState { from, to -> session.actions.moveMove(from, to - from) }
    card.moves.forEachIndexed { i, move -> key(i) { MoveEditor(session, i, move, card.moves.size, icons, reorder) } }
    if (card.moves.isEmpty()) Hint("No abilities or attacks.")
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        AddButton("Add attack") { session.actions.addMove(MoveKind.ATTACK) }
        AddButton("Add ability") { session.actions.addMove(MoveKind.ABILITY) }
    }
}

@Composable
private fun AddButton(label: String, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        shape = ControlShape,
        colors = ClassicButtonDefaults.outlinedButtonColors(),
        border = ClassicButtonDefaults.outlinedButtonBorder(),
        contentPadding = PaddingValues(start = 8.dp, end = 12.dp),
        modifier = Modifier.height(ControlHeight),
    ) {
        Icon(Icons.Default.Add, null, Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text(label, style = MaterialTheme.typography.bodyMedium)
    }
}

/**
 * One move: attack or ability, its name, an attack's cost and damage (typed as `PPC` and `30x`, shown as the card shows
 * them), and its text. Outlined while it's picked, here or on the card.
 */
@Composable
private fun MoveEditor(session: EditorSession, index: Int, move: Move, count: Int, icons: FieldIcons, reorder: ReorderState) {
    val editor = session.editor
    val colors = MaterialTheme.colorScheme
    val part = "move:$index"
    val picked = editor.picked == part
    fun set(property: String, change: (Move) -> Move) {
        editor.edit("$part:$property") { c -> c.copy(moves = c.moves.mapIndexed { i, m -> if (i == index) change(m) else m }) }
    }
    val shape = RoundedCornerShape(8.dp)
    Column(
        Modifier
            .fillMaxWidth()
            .reorderRow(reorder, index, count, shape)
            .partArea(part)
            .background(if (reorder.dragging == index) colors.surfaceContainerHigh else Color.Transparent, shape)
            .border(if (picked) 2.dp else 1.dp, if (picked) colors.primary else colors.outlineVariant, shape)
            .padding(start = 12.dp, end = 8.dp, top = 8.dp, bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // The header row drags the move, as its handle does.
        Row(Modifier.reorderDrag(reorder, index), verticalAlignment = Alignment.CenterVertically) {
            DragHandle(reorder, index)
            Spacer(Modifier.width(8.dp))
            Segmented(
                options = listOf(MoveKind.ATTACK to "Attack", MoveKind.ABILITY to "Ability"),
                selected = move.kind,
                onSelect = { k -> set("kind") { it.copy(kind = k) } },
                modifier = Modifier.width(KIND_WIDTH),
            )
            Spacer(Modifier.weight(1f))
            SmallIconButton("Move up", Icons.Outlined.ArrowUpward, enabled = index > 0) { session.actions.moveMove(index, -1) }
            SmallIconButton("Move down", Icons.Outlined.ArrowDownward, enabled = index < count - 1) { session.actions.moveMove(index, 1) }
            SmallIconButton("Remove", Icons.Outlined.Delete) { session.actions.removeMove(index) }
        }
        SettingRow("Name", labelWidth = MOVE_LABEL) {
            IconTextField(
                move.name,
                { v -> set("name") { it.copy(name = v) } },
                icons,
                Modifier.weight(1f).partField(part, field = "$part:name"),
            )
        }
        if (move.kind == MoveKind.ATTACK) {
            SettingRow("Cost", labelWidth = MOVE_LABEL) {
                CostField(move.cost, { v -> set("cost") { it.copy(cost = v) } }, icons, Modifier.weight(1f).selectsPart(part))
                Spacer(Modifier.width(12.dp))
                Box(Modifier.height(ControlHeight), contentAlignment = Alignment.CenterStart) {
                    Text("Damage", style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
                }
                Spacer(Modifier.width(8.dp))
                DamageField(move.damage, { v ->
                    set("damage") { it.copy(damage = v) }
                }, icons, Modifier.width(DAMAGE_WIDTH).selectsPart(part))
            }
        }
        SettingRow("Text", labelWidth = MOVE_LABEL) {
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

private val KIND_WIDTH = 172.dp
private val MOVE_LABEL = 72.dp
private val DAMAGE_WIDTH = 84.dp

/**
 * Weakness and resistance, typed as `darkness x2` and `fighting -30` (or `darkx2`, `{F}-30`), and the retreat cost.
 * Pasting a card database's stats line into either fills all three.
 */
@Composable
private fun StatsSection(session: EditorSession, card: PtcgCard, look: DesignLook, icons: FieldIcons) {
    val editor = session.editor
    fun typed(part: String, v: String, set: (PtcgCard, TypedAmount?) -> PtcgCard) {
        val stats = TypedText.parseStats(v)
        if (stats != null) editor.edit(name = STATS_STEP) { stats.applyTo(it) } else editor.edit(part) { set(it, TypedText.parseAmount(v)) }
    }
    if (look.weakness || card.weakness != null) {
        AmountRow("Weakness", "weakness", TypedText.typed(card.weakness), "darkness x2", icons) { v ->
            typed("weakness", v) { c, a -> c.copy(weakness = a) }
        }
    }
    if (look.resistance || card.resistance != null) {
        AmountRow("Resistance", "resistance", TypedText.typed(card.resistance), "fighting -30", icons) { v ->
            typed("resistance", v) { c, a -> c.copy(resistance = a) }
        }
    }
    if (look.retreat || card.retreat > 0) {
        SettingRow("Retreat") {
            val type = card.misc.retreatType?.let(EnergyType::parse) ?: EnergyType.COLORLESS
            RetreatField(card.retreat, type, icons, Modifier.weight(1f).partField("retreat")) { n ->
                editor.edit("retreat") { it.copy(retreat = n) }
            }
        }
    }
    SettingHint(
        "Type the type's name, or the start of it, then the amount: darkx2 or psy x2. Pasting \"weak: {D}×2 | resist: n/a\" works too.",
    )
}

@Composable
internal fun AmountRow(label: String, part: String, typed: String, placeholder: String, icons: FieldIcons, onChange: (String) -> Unit) {
    SettingRow(label) {
        TypesField(
            typed,
            onChange,
            icons,
            normalise = TypedText::normaliseAmount,
            modifier = Modifier.weight(1f).partField(part),
            placeholder = placeholder,
            printed = TypedText::printedAmount,
        )
    }
}

/** The retreat cost as its symbols, with buttons either side to take one away or add one. */
@Composable
internal fun RetreatField(count: Int, type: EnergyType, icons: FieldIcons, modifier: Modifier = Modifier, onChange: (Int) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier.height(ControlHeight).border(1.dp, colors.outline, ControlShape).padding(horizontal = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = { onChange((count - 1).coerceAtLeast(0)) }, enabled = count > 0, modifier = Modifier.size(28.dp)) {
            Icon(Icons.Default.Remove, "One less", Modifier.size(18.dp))
        }
        Row(
            Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (count == 0) {
                Text("Free", style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
            } else {
                repeat(count) { TypeIcon(type, icons, size = 20.dp) }
            }
        }
        IconButton(onClick = {
            onChange((count + 1).coerceAtMost(MAX_RETREAT))
        }, enabled = count < MAX_RETREAT, modifier = Modifier.size(28.dp)) {
            Icon(Icons.Default.Add, "One more", Modifier.size(18.dp))
        }
    }
}

private const val MAX_RETREAT = 5

/** The small print along the bottom: who drew it, the regulation mark, the set and number, and the Pokédex text. */
@Composable
private fun InfoSection(session: EditorSession, card: PtcgCard, look: DesignLook, icons: FieldIcons) {
    val editor = session.editor
    fun info(property: String, change: (CardInfo) -> CardInfo) = editor.edit(property) { it.copy(info = change(it.info)) }
    val info = card.info
    if (look.illustrator || info.illustrator.isNotEmpty()) {
        SettingRow("Illustrator") {
            PanelField(info.illustrator, { v ->
                info("illustrator") { it.copy(illustrator = v) }
            }, Modifier.weight(1f).partField("illustrator"))
        }
    }
    if (look.regulation || info.regulation.isNotEmpty()) {
        SettingRow("Regulation") {
            PanelField(info.regulation, { v ->
                info("regulation") { it.copy(regulation = v.take(2)) }
            }, Modifier.width(64.dp).partField("regulation"), placeholder = "G")
        }
    }
    if (look.setSymbol || info.setText.isNotEmpty()) {
        SettingRow("Set") {
            PanelField(info.setText, { v ->
                info("set") { it.copy(setText = v) }
            }, Modifier.weight(1f).partField("set"), placeholder = "e.g. SVI")
        }
    }
    if (look.number || info.number.isNotEmpty() || info.total.isNotEmpty()) {
        SettingRow("Number") {
            PanelField(info.number, { v ->
                info("number") { it.copy(number = v) }
            }, Modifier.weight(1f).partField("number"), placeholder = "2")
            Box(Modifier.height(ControlHeight).width(24.dp), contentAlignment = Alignment.Center) {
                Text(
                    "/",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
            PanelField(info.total, { v ->
                info("total") { it.copy(total = v) }
            }, Modifier.weight(1f).selectsPart("number"), placeholder = "198")
        }
    }
    if (look.flavor || card.flavor.isNotEmpty()) {
        LabelledText("Flavour", "flavor", card.flavor, look.flavor, icons, singleLine = false, symbols = false) { v ->
            editor.edit("flavor") { it.copy(flavor = v) }
        }
    }
    if (look.copyright != null || info.copyright.isNotEmpty() || info.hideCopyright) CopyrightRow(info, look.copyright, ::info)
}

/**
 * The copyright line along the bottom: blank for the frame's own wording (shown greyed in the field), or the card's.
 * The eye at the end leaves the line off; typing brings it back.
 */
@Composable
internal fun CopyrightRow(info: CardInfo, framesLine: String?, edit: (String, (CardInfo) -> CardInfo) -> Unit) {
    val hidden = info.hideCopyright
    SettingRow("Copyright") {
        PanelField(
            info.copyright,
            { v -> edit("copyright") { it.copy(copyright = v, hideCopyright = false) } },
            Modifier.weight(1f).partField("copyright"),
            placeholder = if (hidden) "Not printed" else framesLine,
            trailing = {
                SmallIconButton(
                    if (hidden) "Print the copyright line" else "Leave the copyright line off",
                    if (hidden) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                ) { edit("copyright") { it.copy(hideCopyright = !hidden) } }
            },
        )
    }
    if (framesLine == null) SettingHint(NOT_PRINTED)
}

/**
 * A labelled text with icon markup, registered as [part]'s field ([field] when the part has several), with a note under
 * it when the design doesn't print it ([printed] false).
 */
@Composable
internal fun LabelledText(
    label: String,
    part: String,
    value: String,
    printed: Boolean,
    icons: FieldIcons,
    field: String = part,
    singleLine: Boolean = true,
    symbols: Boolean = true,
    placeholder: String? = null,
    onChange: (String) -> Unit,
) {
    SettingRow(label) {
        IconTextField(
            value,
            onChange,
            icons,
            Modifier.weight(1f).partField(part, field),
            singleLine = singleLine,
            placeholder = placeholder,
            symbols = symbols,
        )
    }
    if (!printed) SettingHint(NOT_PRINTED)
}

internal const val NOT_PRINTED = "This design doesn't print it."

/** The kit's Send to sheet button and export menu, saying which layers the card is sent as. */
@Composable
private fun SendButton(session: EditorSession, card: PtcgCard, modifier: Modifier = Modifier) {
    SendToSheetButton(session.actions, "${CardLayers.tags(card).joinToString(" and ")} layers, full size", modifier)
}
