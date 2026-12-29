package com.isycat.cardstudio.ptcg.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.isycat.cardstudio.kit.ui.PanelField
import com.isycat.cardstudio.kit.ui.SettingHint
import com.isycat.cardstudio.kit.ui.SettingRow
import com.isycat.cardstudio.kit.ui.partField
import com.isycat.cardstudio.kit.ui.selectsPart
import com.isycat.cardstudio.ptcg.editor.DesignLook
import com.isycat.cardstudio.ptcg.model.BattleStyle
import com.isycat.cardstudio.ptcg.model.CardElement
import com.isycat.cardstudio.ptcg.model.PtcgCard
import com.isycat.cardstudio.ptcg.plugin.EditorSession
import com.isycat.compose.ditto.Choice
import com.isycat.compose.ditto.SegmentedToggles

/** Whether [card] has more to its name than the name: a prefix, suffix or level that its design prints or it has. */
internal fun hasNameParts(card: PtcgCard, look: DesignLook): Boolean =
    look.prefix || look.suffix || look.level || listOf(card.prefix, card.suffix, card.level).any { it.isNotEmpty() }

/** The card's name, and the words its design prints before and after it. */
@Composable
internal fun NameRows(session: EditorSession, card: PtcgCard, look: DesignLook, icons: FieldIcons) {
    val editor = session.editor
    LabelledText("Name", "name", card.name, true, icons, placeholder = "e.g. Mewtwo [ex]") { v ->
        editor.edit("name") { it.copy(name = v) }
    }
    if (look.prefix || card.prefix.isNotEmpty()) {
        LabelledText(
            "Prefix",
            "name:prefix",
            card.prefix,
            look.prefix,
            icons,
            symbols = false,
            placeholder = "e.g. Lotte's",
        ) { v ->
            editor.edit("prefix") { it.copy(prefix = v) }
        }
    }
    if (look.suffix || card.suffix.isNotEmpty()) {
        LabelledText("Suffix", "name:suffix", card.suffix, look.suffix, icons, symbols = false) { v ->
            editor.edit("suffix") { it.copy(suffix = v) }
        }
    }
    if (look.level || card.level.isNotEmpty()) {
        SettingRow("Level") {
            PanelField(card.level, { v ->
                editor.edit("level") { it.copy(level = v) }
            }, Modifier.weight(1f).partField("name:level"), placeholder = "e.g. 76")
        }
        if (!look.level) SettingHint(NOT_PRINTED)
    }
}

/** The top of the card: its name, HP, what it evolves from, and the lines around them. */
@Composable
internal fun CardSection(session: EditorSession, card: PtcgCard, look: DesignLook, icons: FieldIcons) {
    val editor = session.editor
    NameRows(session, card, look, icons)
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
        SegmentedToggles(
            BattleStyle.entries.map { Choice(it, it.displayName.removeSuffix(" Strike")) },
            card.battleStyles.toSet(),
            { on ->
                session.editor.edit(name = "Change battle style") { c ->
                    c.copy(battleStyles = c.battleStyles.filter { it in on } + (on - c.battleStyles.toSet()))
                }
            },
            Modifier.weight(1f).selectsPart(CardElement.BATTLE_STYLES.id),
            fill = true,
        )
    }
}

/** What a trainer or energy card does. */
@Composable
internal fun EffectSection(session: EditorSession, card: PtcgCard, look: DesignLook, icons: FieldIcons) =
    LabelledText("Text", "effect", card.effect, look.effect, icons, singleLine = false, placeholder = "What the card does") { v ->
        session.editor.edit("effect") { it.copy(effect = v) }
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
