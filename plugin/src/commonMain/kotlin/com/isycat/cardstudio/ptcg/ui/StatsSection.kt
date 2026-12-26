package com.isycat.cardstudio.ptcg.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.isycat.cardstudio.kit.ui.ControlHeight
import com.isycat.cardstudio.kit.ui.FieldNote
import com.isycat.cardstudio.kit.ui.SettingHint
import com.isycat.cardstudio.kit.ui.SettingRow
import com.isycat.cardstudio.kit.ui.SmallIconButton
import com.isycat.cardstudio.kit.ui.partField
import com.isycat.cardstudio.ptcg.editor.DesignLook
import com.isycat.cardstudio.ptcg.editor.STATS_STEP
import com.isycat.cardstudio.ptcg.editor.TypedText
import com.isycat.cardstudio.ptcg.model.EnergyType
import com.isycat.cardstudio.ptcg.model.PtcgCard
import com.isycat.cardstudio.ptcg.model.TypedAmount
import com.isycat.cardstudio.ptcg.plugin.EditorSession
import com.isycat.compose.ditto.Ditto
import com.isycat.compose.ditto.DittoIcons

/** Whether the design prints a weakness, resistance or retreat cost, or the card has one anyway. */
internal fun hasStats(card: PtcgCard, look: DesignLook): Boolean =
    listOf(look.weakness, look.resistance, look.retreat, card.weakness != null, card.resistance != null, card.retreat > 0).any { it }

/**
 * Weakness and resistance, typed as `darkness x2` and `fighting -30` (or `darkx2`, `{F}-30`), and the retreat cost.
 * Pasting a card database's stats line into either fills all three.
 */
@Composable
internal fun StatsSection(session: EditorSession, card: PtcgCard, look: DesignLook, icons: FieldIcons) {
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
    Row(
        modifier.height(
            ControlHeight,
        ).background(Ditto.colors.well, RoundedCornerShape(Ditto.sizes.fieldRadius)).padding(horizontal = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SmallIconButton("One less", DittoIcons.Remove, enabled = count > 0) { onChange(count - 1) }
        Spacer(Modifier.width(4.dp))
        Row(Modifier.weight(1f), Arrangement.spacedBy(4.dp), Alignment.CenterVertically) {
            if (count == 0) FieldNote("Free") else repeat(count) { TypeIcon(type, icons) }
        }
        SmallIconButton("One more", DittoIcons.Add, enabled = count < MAX_RETREAT) { onChange(count + 1) }
    }
}

private const val MAX_RETREAT = 5
