package com.isycat.cardstudio.ptcg.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.isycat.cardstudio.kit.ui.ChangedDot
import com.isycat.cardstudio.kit.ui.ColorField
import com.isycat.cardstudio.kit.ui.DesignOnOff
import com.isycat.cardstudio.kit.ui.GroupTitle
import com.isycat.cardstudio.kit.ui.Hint
import com.isycat.cardstudio.kit.ui.LocalLabelWidth
import com.isycat.cardstudio.kit.ui.NumberField
import com.isycat.cardstudio.kit.ui.PickOption
import com.isycat.cardstudio.kit.ui.Picker
import com.isycat.cardstudio.kit.ui.PrintLayerRow
import com.isycat.cardstudio.kit.ui.PrintLayersGroup
import com.isycat.cardstudio.kit.ui.Segmented
import com.isycat.cardstudio.kit.ui.SettingHint
import com.isycat.cardstudio.kit.ui.SettingRow
import com.isycat.cardstudio.kit.ui.SmallTextButton
import com.isycat.cardstudio.kit.ui.selectsPart
import com.isycat.cardstudio.kit.ui.toggled
import com.isycat.cardstudio.ptcg.model.CardElement
import com.isycat.cardstudio.ptcg.model.LayerTags
import com.isycat.cardstudio.ptcg.model.PtcgCard
import com.isycat.cardstudio.ptcg.model.TextStyle
import com.isycat.cardstudio.ptcg.model.TextStyles
import com.isycat.cardstudio.ptcg.plugin.EditorSession

/** Which text a colour change is for: a part of the card (or every text), or a part of one move. */
private data class StyleTarget(val part: String, val move: Int? = null) {
    /** The part picked in the preview while it's being changed. */
    val previewPart: String
        get() =
            when {
                move != null -> "move:$move"
                part.startsWith("move-") -> "moves"
                part == "weakness-resistance" || part == "weakness-resistance-symbols" -> "weakness"
                else -> part
            }

    /** The boxed marks, whose colour is their letters and border, with a fill of their own. */
    val boxed: Boolean get() = move == null && part in BOXED

    fun of(card: PtcgCard): TextStyle =
        (if (move == null) card.misc.textStyles[part] else card.moves.getOrNull(move)?.textStyles?.get(part)) ?: TextStyle()

    fun set(card: PtcgCard, style: TextStyle): PtcgCard {
        fun Map<String, TextStyle>.with(): Map<String, TextStyle> = if (style.isEmpty) this - part else this + (part to style)
        return if (move == null) {
            card.copy(misc = card.misc.copy(textStyles = card.misc.textStyles.with()))
        } else {
            card.copy(moves = card.moves.mapIndexed { i, m -> if (i == move) m.copy(textStyles = m.textStyles.with()) else m })
        }
    }

    companion object {
        val BOXED = setOf("regulation", "set")
    }
}

/**
 * Text colours, outlines and shadows over the design's: a part is picked (every text, one part of the card, or one
 * part of a move), then its colour, outline and shadow set. Parts already changed are marked with a dot.
 */
@Composable
internal fun TextStylesGroup(session: EditorSession, card: PtcgCard) {
    GroupTitle("Text colours")
    var target by remember { mutableStateOf(StyleTarget(TextStyles.ALL)) }
    if (target.move != null && target.move!! >= card.moves.size) target = StyleTarget(TextStyles.ALL)
    val options =
        buildList {
            add(StyleTarget(TextStyles.ALL) to "Every text")
            TextStyles.PARTS.forEach { (key, label) -> add(StyleTarget(key) to label) }
            card.moves.forEachIndexed { i, move ->
                val title = moveTitle(move, i)
                TextStyles.MOVE_PARTS.keys.forEach { key -> add(StyleTarget(key, i) to "$title: ${MOVE_PART_NAMES[key] ?: key}") }
            }
        }
    SettingRow("Text") {
        Picker(
            options = options.map { (t, label) -> PickOption(t, label, icon = if (t.of(card).isEmpty) null else ({ ChangedDot() })) },
            selected = target,
            onSelect = { target = it },
            modifier = Modifier.weight(1f),
        )
    }
    val style = target.of(card)
    val key = "style:${target.move}:${target.part}"
    fun change(property: String, change: (TextStyle) -> TextStyle) =
        session.editor.edit("$key:$property") { c -> target.set(c, change(target.of(c))) }

    SettingRow(if (target.boxed) "Letters" else "Colour") {
        ColorField(style.color, { v -> change("color") { it.copy(color = v) } }, Modifier.weight(1f).selectsPart(target.previewPart))
    }
    if (target.boxed) {
        SettingRow("Box fill") {
            ColorField(style.background, { v ->
                change("background") { it.copy(background = v) }
            }, Modifier.weight(1f).selectsPart(target.previewPart))
        }
        SettingHint("The letters' colour draws the box's border too.")
    }
    SettingRow("Outline") { DesignOnOff(style.outline, Modifier.weight(1f)) { v -> change("outline") { it.copy(outline = v) } } }
    if (style.outline == true) {
        SettingRow("") {
            ColorField(style.outlineColor, { v ->
                change("outline-color") { it.copy(outlineColor = v) }
            }, Modifier.weight(1f), emptyLabel = "The design's outline colour")
        }
    }
    SettingRow("Shadow") { DesignOnOff(style.shadow, Modifier.weight(1f)) { v -> change("shadow") { it.copy(shadow = v) } } }
    if (style.shadow == true) {
        SettingRow("") {
            ColorField(style.shadowColor, { v ->
                change("shadow-color") { it.copy(shadowColor = v) }
            }, Modifier.weight(1f), emptyLabel = "The design's shadow colour")
        }
        SettingRow("") {
            NumberField(
                style.shadowBlur ?: 0.0,
                { v ->
                    change("shadow-blur") { it.copy(shadowBlur = v) }
                },
                Modifier.width(SMALL_NUMBER),
                unit = "px",
                range =
                0.0..MAX_SHADOW,
            )
            Spacer(Modifier.width(8.dp))
            NumberField(
                style.shadowX ?: 0.0,
                { v -> change("shadow-x") { it.copy(shadowX = v) } },
                Modifier.weight(1f),
                unit = "x",
                range =
                -MAX_SHADOW..MAX_SHADOW,
            )
            Spacer(Modifier.width(8.dp))
            NumberField(
                style.shadowY ?: 0.0,
                { v -> change("shadow-y") { it.copy(shadowY = v) } },
                Modifier.weight(1f),
                unit = "y",
                range =
                -MAX_SHADOW..MAX_SHADOW,
            )
        }
    }
    if (!style.isEmpty) {
        Row(Modifier.padding(start = LocalLabelWidth.current)) {
            SmallTextButton("Back to the design's", Icons.Outlined.RestartAlt) {
                session.editor.edit(name = "Reset text style") { c -> target.set(c, TextStyle()) }
            }
        }
    }
}

private val MOVE_PART_NAMES = mapOf("name" to "name", "damage" to "damage", "text" to "text", "cost" to "cost")
private val SMALL_NUMBER = 84.dp
private const val MAX_SHADOW = 100.0

/**
 * The kit's Print layers group for the parts this card has: which print layer each part goes on: White is printed under the colour, so what's on both stays bright
 * on clear or dark stock. Only the parts this card has are listed.
 */
@Composable
internal fun PrintLayersGroup(session: EditorSession, card: PtcgCard) {
    val drawn = session.scenes.scene?.scene?.parts?.map { it.element }?.toSet()
    val elements = CardElement.entries.filter { drawn == null || it in drawn || it.id in card.layers }
    val defaults = elements.associate { it.id to it.defaultTags }
    val rows = elements.map { PrintLayerRow(it.id, it.displayName, card.tagsOf(it), it.id in card.layers) }
    PrintLayersGroup(rows, LAYER_TAGS, "White ink goes under the colour, so a part on both stays bright on clear or dark stock.") {
            row,
            tag,
        ->
        val next = toggled(row.tags, tag, LAYER_TAGS)
        val default = defaults.getValue(row.part)
        session.editor.edit(name = "Change print layers") { c ->
            c.copy(layers = if (next == default) c.layers - row.part else c.layers + (row.part to next))
        }
    }
}

internal val LAYER_TAGS = listOf(LayerTags.WHITE, LayerTags.COLOR)
