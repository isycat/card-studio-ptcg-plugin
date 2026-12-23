package com.isycat.cardstudio.ptcg.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.isycat.cardstudio.kit.ui.ChangedDot
import com.isycat.cardstudio.kit.ui.ColorField
import com.isycat.cardstudio.kit.ui.ControlIconSize
import com.isycat.cardstudio.kit.ui.GroupTitle
import com.isycat.cardstudio.kit.ui.Hint
import com.isycat.cardstudio.kit.ui.LocalLabelWidth
import com.isycat.cardstudio.kit.ui.NumberField
import com.isycat.cardstudio.kit.ui.PanelField
import com.isycat.cardstudio.kit.ui.PickOption
import com.isycat.cardstudio.kit.ui.Picker
import com.isycat.cardstudio.kit.ui.Segmented
import com.isycat.cardstudio.kit.ui.SettingHint
import com.isycat.cardstudio.kit.ui.SettingRow
import com.isycat.cardstudio.kit.ui.SliderField
import com.isycat.cardstudio.kit.ui.SwitchSetting
import com.isycat.cardstudio.kit.ui.selectsPart
import com.isycat.cardstudio.ptcg.editor.DesignLook
import com.isycat.cardstudio.ptcg.editor.EditorActions
import com.isycat.cardstudio.ptcg.model.CardKind
import com.isycat.cardstudio.ptcg.model.EnergyType
import com.isycat.cardstudio.ptcg.model.Labels
import com.isycat.cardstudio.ptcg.model.Markup
import com.isycat.cardstudio.ptcg.model.Misc
import com.isycat.cardstudio.ptcg.model.Move
import com.isycat.cardstudio.ptcg.model.MoveKind
import com.isycat.cardstudio.ptcg.model.PtcgCard
import com.isycat.cardstudio.ptcg.plugin.EditorSession

/**
 * What real cards never change, folded away at the end of the panel: the symbols, the wording every card of a design
 * prints, the frame's colour, where the text sits, text colours and which print layer each part goes on. Each is the
 * design's own until it's set.
 */
@Composable
internal fun MiscSection(session: EditorSession, card: PtcgCard, look: DesignLook, icons: FieldIcons) {
    Hint("Real cards never change these. Each one is the design's own until you set it.")
    SymbolsGroup(session, card, look, icons)
    WordingGroup(session, card, look, icons)
    if (look.evolvesFromArt || card.evolvesFromArt != null) EvolvesFromPictureGroup(session, card)
    FrameGroup(session, card)
    LayoutGroup(session, card.misc)
    if (card.moves.isNotEmpty()) MoveOffsetsGroup(session, card)
    if (card.moves.any { it.kind == MoveKind.ABILITY }) BadgesGroup(session, card)
    TextStylesGroup(session, card)
    PrintLayersGroup(session, card)
    if (hasOverrides(card)) {
        TextButton(onClick = {
            session.editor.edit(name = "Reset all overrides") { c ->
                c.copy(
                    misc = Misc(),
                    tag = null,
                    evolvesFromArt = null,
                    layers = emptyMap(),
                    moves = c.moves.map {
                        it.copy(badge = null, textStyles = emptyMap(), offsetY = 0.0)
                    },
                )
            }
        }) {
            Icon(Icons.Outlined.RestartAlt, null, Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Put all of these back to the design's own")
        }
    }
}

/**
 * Whether anything in Misc differs from the design's own: the card's, its tag line, its own evolves-from picture, its
 * layers', or a move's offset, badge or colours.
 */
private fun hasOverrides(card: PtcgCard): Boolean = !card.misc.isDefault || card.tag != null || card.evolvesFromArt != null ||
    card.layers.isNotEmpty() || card.moves.any { it.offsetY != 0.0 || it.badge != null || it.textStyles.isNotEmpty() }

/** Applies [change] to the card's misc as one edit, merging quick changes to [property]. */
internal fun EditorSession.misc(property: String, change: (Misc) -> Misc) =
    editor.edit("misc:$property") { it.copy(misc = change(it.misc)) }

private fun EditorSession.labels(property: String, change: (Labels) -> Labels) = misc("labels:$property") {
    it.copy(labels = change(it.labels))
}

/** The symbols the design picks for itself: the big type symbol, the name's, the retreat's and the small marks. */
@Composable
private fun SymbolsGroup(session: EditorSession, card: PtcgCard, look: DesignLook, icons: FieldIcons) {
    val misc = card.misc
    GroupTitle("Symbols")
    if (look.typeSymbol || misc.typeSymbol != null) {
        SymbolPicker(session, "Type", misc.typeSymbol, listOf(own("The card's type"), NONE) + typeOptions(icons), part = "type") { v ->
            session.misc("type-symbol") { it.copy(typeSymbol = v) }
        }
        if (look.typeSymbolMax > 1 || misc.typeSymbolCount > 1) {
            SettingRow("How many") {
                NumberField(
                    misc.typeSymbolCount.toDouble(),
                    { v -> session.misc("type-symbol-count") { it.copy(typeSymbolCount = v.toInt()) } },
                    Modifier.width(COUNT_WIDTH).selectsPart("type"),
                    range = 1.0..maxOf(look.typeSymbolMax, misc.typeSymbolCount).toDouble(),
                )
            }
        }
    }
    SymbolPicker(session, "Name", misc.nameSymbol, listOf(own("The design's own"), NONE), part = "name") { v ->
        session.misc("name-symbol") { it.copy(nameSymbol = v) }
    }
    if (look.retreat || card.retreat > 0) {
        SymbolPicker(
            session,
            "Retreat",
            misc.retreatType,
            listOf(own("Colorless")) + typeOptions(icons, except = EnergyType.COLORLESS),
            part = "retreat",
        ) { v ->
            session.misc("retreat-type") { it.copy(retreatType = v) }
        }
    }
    if (look.weakness || card.weakness != null) {
        SymbolPicker(session, "Weakness", misc.weaknessSymbol, listOf(own("Its type's symbol")), part = "weakness") { v ->
            session.misc("weakness-symbol") { it.copy(weaknessSymbol = v) }
        }
    }
    if (look.resistance || card.resistance != null) {
        SymbolPicker(session, "Resistance", misc.resistanceSymbol, listOf(own("Its type's symbol")), part = "resistance") { v ->
            session.misc("resistance-symbol") { it.copy(resistanceSymbol = v) }
        }
    }
    val marks = listOf(own("The era's own"), NONE)
    SymbolPicker(
        session,
        "Regulation",
        misc.regulationMark,
        marks + listOf(PickOption("rectangle", "Box"), PickOption("octagon", "Octagon"), PickOption("ditto", "Ditto")),
        part = "regulation",
    ) { v -> session.misc("regulation-mark") { it.copy(regulationMark = v) } }
    SymbolPicker(session, "Set", misc.setSymbol, marks + PickOption("rectangle", "Box with the set's text"), part = "set") { v ->
        session.misc("set-symbol") { it.copy(setSymbol = v) }
    }
    SymbolPicker(session, "Rarity", misc.raritySymbol, rarityMarks(session, card.design.era), part = "rarity") { v ->
        session.misc("rarity-symbol") { it.copy(raritySymbol = v) }
    }
    // Only Sword & Shield cards print battle style marks; the others keep the choice here.
    if (!look.battleStyles && card.kind != CardKind.ENERGY) BattleStylesRow(session, card)
}

private fun own(label: String) = PickOption<String?>(null, label)

private val NONE = PickOption<String?>("none", "None")

/** Every type as a choice, by its slug, with its symbol. */
private fun typeOptions(icons: FieldIcons, except: EnergyType? = null): List<PickOption<String?>> =
    EnergyType.entries.filter { it != except }.map { type -> PickOption(type.slug, type.displayName, icon = { TypeIcon(type, icons) }) }

/**
 * A symbol chosen from [choices], or a picture file: the last choice asks for one, and a picture already chosen is
 * offered by its file name. [part] is picked in the preview while the picker has focus.
 */
@Composable
private fun SymbolPicker(
    session: EditorSession,
    label: String,
    value: String?,
    choices: List<PickOption<String?>>,
    part: String? = null,
    labelWidth: Dp = LocalLabelWidth.current,
    what: String = "${label.lowercase()} symbol",
    onChange: (String?) -> Unit,
) {
    val picture = value?.takeIf { v -> choices.none { it.value == v } }
    val options =
        buildList<PickOption<String?>> {
            addAll(choices)
            if (picture != null) add(PickOption(picture, rarityMarkName(picture), icon = { Thumbnail(session, picture, ControlIconSize) }))
            add(PickOption(CHOOSE_PICTURE, "Picture…", detail = "A picture file of your own"))
        }
    SettingRow(label, labelWidth = labelWidth) {
        Picker(
            options = options,
            selected = value,
            onSelect = { v ->
                if (v == CHOOSE_PICTURE) session.actions.choosePicture("Choose a picture for the $what", onChange) else onChange(v)
            },
            modifier = Modifier.weight(1f).let { m -> if (part != null) m.selectsPart(part) else m },
        )
    }
}

private val BADGE_LABEL = 150.dp
private const val CHOOSE_PICTURE = "\u0000picture"
private val COUNT_WIDTH = 72.dp

/** The words every card of a design prints the same: the rule box, and the labels around the stats. */
@Composable
private fun WordingGroup(session: EditorSession, card: PtcgCard, look: DesignLook, icons: FieldIcons) {
    val misc = card.misc
    val labels = misc.labels
    GroupTitle("Wording")
    SettingRow("Rule box") {
        Segmented(
            options = listOf(RuleChoice.OWN to "Design's", RuleChoice.NONE to "None", RuleChoice.TEXT to "Own text"),
            selected =
            when (misc.rule) {
                null -> RuleChoice.OWN
                "" -> RuleChoice.NONE
                else -> RuleChoice.TEXT
            },
            onSelect = { choice ->
                session.misc("rule-choice") {
                    it.copy(
                        rule =
                        when (choice) {
                            RuleChoice.OWN -> null
                            RuleChoice.NONE -> ""
                            RuleChoice.TEXT -> it.rule?.ifEmpty { null } ?: DEFAULT_RULE
                        },
                    )
                }
            },
            modifier = Modifier.weight(1f),
        )
    }
    if (!misc.rule.isNullOrEmpty()) {
        IconTextField(
            misc.rule.orEmpty(),
            { v -> session.misc("rule") { it.copy(rule = v) } },
            icons,
            Modifier.padding(start = LocalLabelWidth.current),
            singleLine = false,
            placeholder = "The rule box's text",
        )
    }
    WordingField("HP label", labels.hp, "HP", part = "hp") { v -> session.labels("hp") { it.copy(hp = v) } }
    WordingField("Evolves", labels.evolvesFrom, "Evolves from {evolvesFrom}", part = "evolves-from") { v ->
        session.labels("evolves-from") { it.copy(evolvesFrom = v) }
    }
    WordingField("Weakness", labels.weakness, "The design's own", part = "weakness") { v ->
        session.labels("weakness") { it.copy(weakness = v) }
    }
    WordingField("Resistance", labels.resistance, "The design's own", part = "resistance") { v ->
        session.labels("resistance") { it.copy(resistance = v) }
    }
    WordingField("Before name", labels.beforeName, "The design's own", part = "name") { v ->
        session.labels("before-name") { it.copy(beforeName = v) }
    }
    if (look.tag || card.tag != null) {
        WordingField("Tag line", card.tag, "The design's own", part = "tag") { v -> session.editor.edit("tag") { it.copy(tag = v) } }
    }
    WordingTextField("After moves", labels.afterMoves, icons, part = "moves") { v ->
        session.labels("after-moves") { it.copy(afterMoves = v) }
    }
    WordingTextField("After effect", labels.afterEffect, icons, part = "effect") { v ->
        session.labels("after-effect") { it.copy(afterEffect = v) }
    }
    SettingHint("Leave one empty for the design's own. {name} and {evolvesFrom} stand for the card's.")
}

private enum class RuleChoice { OWN, NONE, TEXT }

private const val DEFAULT_RULE = "When your Pokémon ex is Knocked Out, your opponent takes 2 Prize cards."

/** A one-line wording: empty for the design's own (null). */
@Composable
private fun WordingField(label: String, value: String?, placeholder: String, part: String, onChange: (String?) -> Unit) {
    SettingRow(label) {
        PanelField(value.orEmpty(), { onChange(it.ifEmpty { null }) }, Modifier.weight(1f).selectsPart(part), placeholder = placeholder)
    }
}

/** A wording that may hold icons and run to a few lines: empty for the design's own (null). */
@Composable
private fun WordingTextField(label: String, value: String?, icons: FieldIcons, part: String, onChange: (String?) -> Unit) {
    SettingRow(label) {
        IconTextField(
            value.orEmpty(),
            { onChange(it.ifEmpty { null }) },
            icons,
            Modifier.weight(1f).selectsPart(part),
            singleLine = false,
            placeholder = "The design's own",
        )
    }
}

/** The frame's recolour, leaving it out (or only its body), and the colour behind everything. */
@Composable
private fun FrameGroup(session: EditorSession, card: PtcgCard) {
    val misc = card.misc
    GroupTitle("Frame")
    SettingRow("Hue") {
        SliderField(misc.frameHue, { v ->
            session.misc("frame-hue") { it.copy(frameHue = v) }
        }, -180.0..180.0, Modifier.selectsPart("frame"), unit = "°", default = 0.0)
    }
    SettingRow("Saturation") {
        SliderField(
            misc.frameSaturation,
            { v -> session.misc("frame-saturation") { it.copy(frameSaturation = v) } },
            0.0..2.0,
            Modifier.selectsPart("frame"),
            unit = "%",
            shownScale = PERCENT,
            default = 1.0,
        )
    }
    SettingRow("Background") {
        ColorField(misc.background, { v ->
            session.misc("background") { it.copy(background = v) }
        }, Modifier.weight(1f), emptyLabel = "None, see-through")
    }
    SwitchSetting("Leave out the frame", misc.hideFrame, hint = "For artwork that brings its own") { v ->
        session.misc("hide-frame") { it.copy(hideFrame = v) }
    }
}

/** Where the moves and the effect text sit in their boxes. */
@Composable
private fun LayoutGroup(session: EditorSession, misc: Misc) {
    GroupTitle("Layout")
    SettingRow("Moves") { AlignChoice(misc.movesAlign) { v -> session.misc("moves-align") { it.copy(movesAlign = v) } } }
    SettingRow("Effect") { AlignChoice(misc.effectAlign) { v -> session.misc("effect-align") { it.copy(effectAlign = v) } } }
    SwitchSetting("Use the space above the text", misc.noTopPadding, hint = "Lets long moves and effects start higher") { v ->
        session.misc("no-top-padding") { it.copy(noTopPadding = v) }
    }
}

@Composable
private fun RowScope.AlignChoice(value: String?, onChange: (String?) -> Unit) {
    Picker(ALIGNMENTS, value, onChange, Modifier.weight(1f))
}

private val ALIGNMENTS: List<PickOption<String?>> =
    listOf(own("The design's own"), PickOption("top", "Top"), PickOption("center", "Middle"), PickOption("bottom", "Bottom"))

/** Each move's own offset, down the card from where the design puts it (up when negative). */
@Composable
private fun MoveOffsetsGroup(session: EditorSession, card: PtcgCard) {
    GroupTitle("Move offsets")
    card.moves.forEachIndexed { index, move ->
        SettingRow(moveTitle(move, index), labelWidth = BADGE_LABEL) {
            SliderField(
                move.offsetY,
                { v -> session.actions.offsetMove(index, v) },
                -EditorActions.MAX_MOVE_OFFSET..EditorActions.MAX_MOVE_OFFSET,
                Modifier.selectsPart("move:$index"),
                unit = "px",
                default = 0.0,
            )
        }
    }
    SettingHint(
        "Moves just that one, up when negative. On the card, drag a picked move or nudge it with the arrow keys.",
        modifier = Modifier.padding(start = BADGE_LABEL - LocalLabelWidth.current),
    )
}

/** The badge before each ability's name. */
@Composable
private fun BadgesGroup(session: EditorSession, card: PtcgCard) {
    GroupTitle("Ability badges")
    card.moves.forEachIndexed { index, move ->
        if (move.kind != MoveKind.ABILITY) return@forEachIndexed
        SymbolPicker(
            session,
            moveTitle(move, index),
            move.badge,
            listOf(
                own("The design's own"),
                PickOption("ability", "Ability"),
                PickOption("poke-power", "Poké-Power"),
                PickOption("poke-body", "Poké-Body"),
            ),
            part = "move:$index",
            labelWidth = BADGE_LABEL,
            what = "badge of ${moveTitle(move, index)}",
        ) { v ->
            session.editor.edit("move:$index:badge") { c ->
                c.copy(
                    moves = c.moves.mapIndexed { i, m ->
                        if (i ==
                            index
                        ) {
                            m.copy(badge = v)
                        } else {
                            m
                        }
                    },
                )
            }
        }
    }
}

/** A move's name for a label, or its place when it has none. */
internal fun moveTitle(move: Move, index: Int): String = Markup.plainText(move.name).trim().ifEmpty {
    "${if (move.kind == MoveKind.ABILITY) "Ability" else "Attack"} ${index + 1}"
}
