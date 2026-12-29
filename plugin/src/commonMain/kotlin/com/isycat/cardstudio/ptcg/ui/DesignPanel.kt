package com.isycat.cardstudio.ptcg.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.isycat.cardstudio.kit.ui.LaidOutInTurn
import com.isycat.cardstudio.kit.ui.PickOption
import com.isycat.cardstudio.kit.ui.Picker
import com.isycat.cardstudio.kit.ui.Segmented
import com.isycat.cardstudio.kit.ui.SettingHint
import com.isycat.cardstudio.kit.ui.SettingRow
import com.isycat.cardstudio.kit.ui.SliderField
import com.isycat.cardstudio.kit.ui.SwitchSetting
import com.isycat.cardstudio.kit.ui.backTo
import com.isycat.cardstudio.kit.ui.partField
import com.isycat.cardstudio.ptcg.editor.DesignChoices
import com.isycat.cardstudio.ptcg.editor.DesignChoices.Field
import com.isycat.cardstudio.ptcg.model.CardKind
import com.isycat.cardstudio.ptcg.model.Design
import com.isycat.cardstudio.ptcg.model.EnergyType
import com.isycat.cardstudio.ptcg.model.Misc
import com.isycat.cardstudio.ptcg.model.PtcgCard
import com.isycat.cardstudio.ptcg.plugin.EditorSession

/**
 * The design's choices, each offering only what the catalogue has under the ones above it, so every pick lands on a
 * design there's a frame for. Choices with nothing to choose between are left out.
 */
@Composable
internal fun DesignSection(session: EditorSession, card: PtcgCard, omitFrame: Boolean, stripOpacity: Double, icons: FieldIcons) {
    DesignRows(session, card, icons)
    // A step of its own in the browser, where laying the whole section out at once holds up the page.
    LaidOutInTurn { BorderRows(session, omitFrame, stripOpacity) }
}

/** Whether the card's outer border is printed, and how opaque. */
@Composable
private fun BorderRows(session: EditorSession, omitFrame: Boolean, stripOpacity: Double) {
    SwitchSetting(
        "Omit frame",
        omitFrame,
        hint = "Leaves the outer border round the card's edge unprinted: nothing under it prints there",
    ) { v ->
        session.misc("omit-frame") { it.copy(omitFrame = v) }
    }
    if (!omitFrame) {
        val set = { v: Double -> session.misc("strip-opacity") { it.copy(stripOpacity = v) } }
        SettingRow("Border opacity", menu = backTo("100%") { set(1.0) }) {
            SliderField(stripOpacity, set, 0.0..1.0, unit = "%", shownScale = PERCENT)
        }
        if (stripOpacity < 1.0) SettingHint("Nothing under the border prints there: only the border, this opaque")
    }
}

@Composable
private fun DesignRows(session: EditorSession, card: PtcgCard, icons: FieldIcons) {
    val choices = session.choices
    val design = card.design
    fun pick(field: Field, value: Any?) {
        session.editor.edit(name = "Change ${field.name.lowercase().replace('_', ' ')}") {
            it.copy(design = choices.with(it.design, field, value))
        }
    }

    @Composable
    fun row(label: String, field: Field, part: String? = null, always: Boolean = false) {
        val options = choices.options(design, field)
        if (!always && options.size <= 1 && field.get(design) == options.firstOrNull()) return
        SettingRow(label) {
            Picker(
                options = options.map { value -> option(choices, field, value, icons, design.takeIf { field in LOOK_FIELDS }) },
                selected = field.get(design),
                onSelect = { pick(field, it) },
                modifier = Modifier.weight(1f).let { m -> if (part != null) m.partField(part) else m },
            )
        }
    }

    // What kind of card heads the rest, across the panel, as each kind has designs of its own.
    val kinds = choices.options(design, Field.KIND).filterIsInstance<CardKind>()
    Segmented(
        options = kinds.map { it to it.displayName },
        selected = design.kind,
        onSelect = { pick(Field.KIND, it) },
    )
    row("Era", Field.ERA, part = "frame", always = true)
    if (design.kind == CardKind.POKEMON) {
        TypeRows(choices, card, icons) { change -> session.editor.edit(name = "Change type", change = change) }
    } else {
        row("Type", Field.TYPE, part = "type", always = true)
    }
    row("Dual type", Field.DUAL_TYPE)
    if (design.kind == CardKind.POKEMON) {
        StageRows(choices, design) { changed -> session.editor.edit(name = "Change stage") { it.copy(design = changed(it.design)) } }
    } else {
        row("Subtype", Field.SUBTYPE)
    }
    // A step of its own in the browser, where laying the whole section out at once holds up the page.
    LaidOutInTurn {
        row("Rarity", Field.RARITY, part = "rarity")
        choices.catalog.borrowedFrame(design)?.let { frame ->
            SettingHint(
                "No printed card has this look at this stage, so it's on the ${choices.label(Field.SUBTYPE, frame.subtype)} " +
                    "frame, with the stage and rule box that frame prints.",
            )
        }
    }
}

private val LOOK_FIELDS = setOf(Field.VARIATION, Field.RARITY)

/** The variations [card]'s design offers. */
internal fun variations(choices: DesignChoices, card: PtcgCard): List<Any?> = choices.options(card.design, Field.VARIATION)

/** The design's variation (Tera, ancient, futuristic and the rest), the least used of its choices, in a panel of its own. */
@Composable
internal fun VariationRow(session: EditorSession, card: PtcgCard, icons: FieldIcons) {
    val choices = session.choices
    SettingRow("Variation") {
        Picker(
            options = variations(choices, card).map { value -> option(choices, Field.VARIATION, value, icons, card.design) },
            selected = card.design.variation,
            onSelect = { picked ->
                session.editor.edit(name = "Change variation") { it.copy(design = choices.with(it.design, Field.VARIATION, picked)) }
            },
            modifier = Modifier.weight(1f),
        )
    }
}

/**
 * A Pokémon's type and its frame's colour, which is the type's on nearly every card. Some frames come in one colour for
 * every type (the 30th Futuristic Mew ex is psychic on the colorless frame), so the frame can be another type's: the
 * design then has that type's frame and the type stays in the type symbol ([Misc.typeSymbol]).
 */
@Composable
private fun TypeRows(choices: DesignChoices, card: PtcgCard, icons: FieldIcons, edit: ((PtcgCard) -> PtcgCard) -> Unit) {
    val design = card.design
    val symbol = card.misc.typeSymbol?.let(EnergyType::parse)?.slug
    val type = symbol ?: design.type
    val ownFrame = symbol == null || symbol == design.type
    val frames = choices.options(design, Field.TYPE)
    fun typeOption(value: Any?) = option(choices, Field.TYPE, value, icons)
    SettingRow("Type") {
        Picker(
            // With a frame of its own the type can be any; otherwise only those the design has a frame for.
            options = (if (ownFrame) frames else EnergyType.entries.map { it.slug }).map(::typeOption),
            selected = type,
            onSelect = { picked ->
                val slug = picked as String
                edit { c ->
                    if (ownFrame) {
                        c.copy(design = choices.with(c.design, Field.TYPE, slug), misc = c.misc.copy(typeSymbol = null))
                    } else {
                        c.copy(misc = c.misc.copy(typeSymbol = slug.takeUnless { it == c.design.type }))
                    }
                }
            },
            modifier = Modifier.weight(1f).partField("type"),
        )
    }
    // Left out when every frame it offers is the same picture: picking one would change nothing.
    if (frames.size > 1 && choices.frameMatters(card, type)) {
        SettingRow("Frame") {
            Picker(
                options = listOf(PickOption<Any?>(null, "Same as the type")) + frames.map(::typeOption),
                selected = if (ownFrame) null else design.type,
                onSelect = { picked ->
                    val frame = (picked as String?) ?: type
                    edit { c ->
                        c.copy(
                            design = choices.with(c.design, Field.TYPE, frame),
                            misc = c.misc.copy(typeSymbol = type.takeUnless { it == frame }),
                        )
                    }
                },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

/**
 * A Pokémon's stage (Basic, Stage 1, Stage 2) and its mechanic (none, ex, Mega ex…) as two pickers, rather than one
 * long list where Mega ex (Stage 2) is easy to miss. Each is left out when there's nothing to choose.
 */
@Composable
private fun StageRows(choices: DesignChoices, design: Design, edit: ((Design) -> Design) -> Unit) {
    val parts = DesignChoices.split(design.subtype)
    val stages = choices.stages(design)
    if (parts.stage != null || stages.size > 1) {
        SettingRow("Stage") {
            Picker(
                options = stages.map { PickOption(it, choices.label(Field.SUBTYPE, it)) },
                selected = parts.stage,
                onSelect = { stage -> edit { choices.withStage(it, stage) } },
                modifier = Modifier.weight(1f),
            )
        }
    }
    val mechanics = choices.mechanics(design)
    if (mechanics.size > 1) {
        SettingRow("Mechanic") {
            Picker(
                options = mechanics.map { PickOption(it, choices.mechanicLabel(it)) },
                selected = parts.mechanic,
                onSelect = { mechanic -> edit { choices.withMechanic(it, mechanic) } },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

/** A picker's option for [value] of [field]: its name, the era's mechanics under an era, and a type's symbol. */
private fun option(choices: DesignChoices, field: Field, value: Any?, icons: FieldIcons, design: Design? = null): PickOption<Any?> {
    val type = (value as? String)?.takeIf { field == Field.TYPE || field == Field.DUAL_TYPE }?.let(EnergyType::parse)
    val borrowed = design?.let { choices.with(it, field, value) }?.let(choices.catalog::borrowedFrame)
    return PickOption(
        value = value,
        label = choices.label(field, value),
        detail = when {
            field == Field.ERA -> choices.catalog.subLabel(value as String)
            borrowed != null -> "On the ${choices.label(Field.SUBTYPE, borrowed.subtype)} frame"
            else -> null
        },
        icon = type?.let { { TypeIcon(it, icons) } },
    )
}
