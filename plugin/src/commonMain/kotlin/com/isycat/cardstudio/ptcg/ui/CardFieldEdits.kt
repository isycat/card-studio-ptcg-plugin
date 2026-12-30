package com.isycat.cardstudio.ptcg.ui

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.isycat.cardstudio.kit.card.CardHitMap
import com.isycat.cardstudio.kit.ui.OnCardEdit
import com.isycat.cardstudio.kit.ui.OnCardFields
import com.isycat.cardstudio.kit.ui.PanelField
import com.isycat.cardstudio.kit.ui.PickOption
import com.isycat.cardstudio.kit.ui.SettingRow
import com.isycat.cardstudio.kit.ui.SliderField
import com.isycat.cardstudio.kit.ui.SwitchSetting
import com.isycat.cardstudio.kit.ui.Unlabelled
import com.isycat.cardstudio.kit.ui.backTo
import com.isycat.cardstudio.ptcg.editor.DesignChoices
import com.isycat.cardstudio.ptcg.editor.DesignLook
import com.isycat.cardstudio.ptcg.editor.STATS_STEP
import com.isycat.cardstudio.ptcg.editor.TypedText
import com.isycat.cardstudio.ptcg.model.CardInfo
import com.isycat.cardstudio.ptcg.model.EnergyType
import com.isycat.cardstudio.ptcg.model.Move
import com.isycat.cardstudio.ptcg.model.MoveKind
import com.isycat.cardstudio.ptcg.model.PtcgCard
import com.isycat.cardstudio.ptcg.model.TypedAmount
import com.isycat.cardstudio.ptcg.plugin.EditorSession

// Editing a card where it's printed: what the kit's OnCardEditing opens for each field. A field opens a small panel
// with the control its row in the side panel uses (its label hidden, the editor's header names it), or a menu of
// choices for what's picked rather than typed (the type symbol, the rarity mark). Fields are named as the renderer's hit
// map names them, which is how the panels name them too (`name`, `hp`, `move:1:text`).

/**
 * Whether [field] is edited on the card itself. The click asks this before the editor is built, so it knows whether to
 * open one; [CardFieldEdits.of] offers something for every field it names, and nothing for any other.
 */
internal fun editsOnCard(card: PtcgCard, field: String): Boolean {
    movePart(field)?.let { (index, part) -> return card.moves.getOrNull(index) != null && part in MOVE_FIELDS }
    return field in CARD_FIELDS || field.startsWith(NAME_PART)
}

// The words round the name (`name:prefix`, `name:suffix`, `name:level`) and its symbols, which the name's editor edits.
private const val NAME_PART = "name:"

/** The card's fields that are edited where they're printed, top to bottom; the moves have [MOVE_FIELDS] of their own. */
private val CARD_FIELDS =
    setOf(
        "strip", "name", "hp", "evolves-from", "tag", "dex", "battle-styles", "type", "effect", "rule", "weakness", "resistance",
        "retreat", "illustrator", "regulation", "set", "number", "rarity", "flavor", "copyright",
    )

private val MOVE_FIELDS = setOf("name", "cost", "damage", "text")

/**
 * What each of a card's fields offers when it's clicked where it's printed: the card as it stands, drawn the way the
 * design draws it, so the controls over the card are the very ones its row in the panel beside would show.
 */
internal class CardFieldEdits(private val session: EditorSession, private val look: DesignLook, private val icons: FieldIcons) :
    OnCardFields {
    private val card: PtcgCard get() = session.editor.card

    override fun edits(field: String): Boolean = editsOnCard(card, field)

    /** The name and the words round it are edited together. */
    override fun editorOf(field: String): String = if (field.startsWith(NAME_PART)) "name" else field

    /** The part a field belongs to: a move's field is the move's, and everything else is its own. */
    override fun partOf(field: String): String = if (field.startsWith("move:")) field.split(':').take(2).joinToString(":") else field

    /** Tab stops at each field edited on the card, except a move's whole box where its name has a box of its own. */
    override fun stopsAt(field: CardHitMap.Field, hits: CardHitMap): Boolean {
        val wholeMove = field.id.startsWith("move:") && field.id.count { it == ':' } == 1 && hits.of("${field.id}:name") != null
        return !wholeMove && edits(field.id)
    }

    /**
     * What clicking [field] on the card opens, or null when there's nothing to edit there (a picture, the frame, or a mark
     * with nothing to choose between). [onClose] finishes the controls that finish on their own, such as Enter in a
     * one-line field.
     */
    @Suppress("CyclomaticComplexMethod", "LongMethod") // One entry a field: the card's fields in the order they're printed.
    override fun of(field: String, onClose: () -> Unit): OnCardEdit? {
        val editor = session.editor
        if (!editsOnCard(card, field)) return null
        movePart(field)?.let { (index, part) -> return move(index, part, onClose) }
        return when (editorOf(field)) {
            "strip" -> panel("Border strip", 340.dp, finishedBy = null) { StripFields(session, card, look) }
            "name" ->
                if (hasNameParts(card, look)) {
                    panel("Name", 360.dp) { NameRows(session, card, look, icons) }
                } else {
                    panel("Name", 320.dp) {
                        IconTextField(card.name, { v -> editor.edit("name") { it.copy(name = v) } }, icons, fills(), onSubmit = onClose)
                    }
                }
            "rule" ->
                panel("Rule box", 400.dp, finishedBy = OnCardEdit.ESCAPE_FINISHES.takeUnless { card.misc.rule.isNullOrEmpty() }) {
                    Unlabelled { RuleBoxRows(session, card.misc, icons) }
                }
            "hp" ->
                panel("HP", 180.dp) {
                    PanelField(card.hp, { v ->
                        editor.edit("hp") { it.copy(hp = v) }
                    }, fills(), placeholder = "e.g. 120", onSubmit = onClose)
                }
            "evolves-from" ->
                panel("Evolves from", 340.dp) { Unlabelled { EvolvesFromField(session, card, look.evolvesFrom, look.evolvesFromArt) } }
            "tag" ->
                panel("Tag line", 360.dp) {
                    PanelField(
                        card.tag.orEmpty(),
                        { v -> editor.edit("tag") { it.copy(tag = v.ifEmpty { null }) } },
                        fills(),
                        placeholder = "The design's own",
                        onSubmit = onClose,
                    )
                }
            "dex" ->
                panel("Pokédex line", 380.dp) {
                    val set = { v: String -> editor.edit("dex") { it.copy(dex = v) } }
                    IconTextField(card.dex, set, icons, fills(), symbols = false, onSubmit = onClose)
                }
            "battle-styles" -> panel("Battle style", 320.dp, finishedBy = null) { Unlabelled { BattleStylesRow(session, card) } }
            "type" -> typeMenu(session, card, icons)
            "effect" ->
                panel("Effect", 400.dp, finishedBy = OnCardEdit.ESCAPE_FINISHES) {
                    IconTextField(card.effect, { v -> editor.edit("effect") { it.copy(effect = v) } }, icons, fills(), singleLine = false)
                }
            "weakness" ->
                panel("Weakness", 340.dp) {
                    Unlabelled { AmountField(session, "Weakness", TypedText.typed(card.weakness), "darkness x2", icons) }
                }
            "resistance" ->
                panel("Resistance", 340.dp) {
                    Unlabelled { AmountField(session, "Resistance", TypedText.typed(card.resistance), "fighting -30", icons) }
                }
            "retreat" ->
                panel("Retreat", 240.dp, finishedBy = null) {
                    val type = card.misc.retreatType?.let(EnergyType::parse) ?: EnergyType.COLORLESS
                    RetreatField(card.retreat, type, icons, fills()) { n -> editor.edit("retreat") { it.copy(retreat = n) } }
                }
            "illustrator" ->
                panel("Illustrator", 320.dp) {
                    PanelField(
                        card.info.illustrator,
                        { v -> session.info { it.copy(illustrator = v) } },
                        fills(),
                        placeholder = "Who drew it",
                        onSubmit = onClose,
                    )
                }
            "regulation" ->
                panel("Regulation mark", 180.dp) {
                    PanelField(
                        card.info.regulation,
                        { v -> session.info { it.copy(regulation = v.take(2)) } },
                        fills(),
                        placeholder = "G",
                        onSubmit = onClose,
                    )
                }
            "set" ->
                panel("Set", 240.dp) {
                    PanelField(
                        card.info.setText,
                        { v -> session.info { it.copy(setText = v) } },
                        fills(),
                        placeholder = "e.g. SVI",
                        onSubmit = onClose,
                    )
                }
            "number" ->
                panel("Card number", 260.dp) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        NumberFields(card.info, onClose) { _, change -> session.info(change) }
                    }
                }
            "rarity" -> rarityMenu(session, card)
            "flavor" ->
                panel("Flavour text", 400.dp, finishedBy = OnCardEdit.ESCAPE_FINISHES) {
                    IconTextField(
                        card.flavor,
                        { v -> editor.edit("flavor") { it.copy(flavor = v) } },
                        icons,
                        fills(),
                        singleLine = false,
                        symbols = false,
                    )
                }
            "copyright" ->
                panel("Copyright line", 400.dp) {
                    Unlabelled { CopyrightRow(card.info, look.copyright) { _, change -> session.info(change) } }
                }
            else -> null
        }
    }

    /** An ability's or attack's own fields. The move's box as a whole types its name, so a new move can be clicked. */
    private fun move(index: Int, part: String, onClose: () -> Unit): OnCardEdit? {
        val move = card.moves.getOrNull(index) ?: return null
        val ability = move.kind == MoveKind.ABILITY
        val title = moveTitle(move, index)
        fun set(property: String, change: (Move) -> Move) {
            session.editor.edit("move:$index:$property") { c ->
                c.copy(moves = c.moves.mapIndexed { i, m -> if (i == index) change(m) else m })
            }
        }
        return when (part) {
            "name" ->
                panel(if (ability) "Ability name" else "Attack name", 320.dp) {
                    IconTextField(move.name, { v -> set("name") { it.copy(name = v) } }, icons, fills(), onSubmit = onClose)
                }
            "cost" -> panel("$title cost", 300.dp) { CostField(move.cost, { v -> set("cost") { it.copy(cost = v) } }, icons, fills()) }
            "damage" ->
                panel("$title damage", 180.dp) { DamageField(move.damage, { v -> set("damage") { it.copy(damage = v) } }, icons, fills()) }
            "text" ->
                panel("$title text", 400.dp, finishedBy = OnCardEdit.ESCAPE_FINISHES) {
                    IconTextField(
                        move.text,
                        { v -> set("text") { it.copy(text = v) } },
                        icons,
                        fills(),
                        singleLine = false,
                        placeholder = if (ability) "What the ability does" else "What the attack does",
                    )
                }
            else -> null
        }
    }
}

/** The move and the part of it [field] names; `move:1` on its own is its name, where there's nothing else to click. */
private fun movePart(field: String): Pair<Int, String>? {
    if (!field.startsWith("move:")) return null
    val rest = field.removePrefix("move:")
    val index = rest.substringBefore(':').toIntOrNull() ?: return null
    return index to rest.substringAfter(':', "name")
}

/** The card's type, set as the design panel sets it: the frame's own type, or a type symbol over another type's frame. */
private fun typeMenu(session: EditorSession, card: PtcgCard, icons: FieldIcons): OnCardEdit {
    val design = card.design
    val symbol = card.misc.typeSymbol?.let(EnergyType::parse)?.slug
    val ownFrame = symbol == null || symbol == design.type
    val frames = session.choices.options(design, DesignChoices.Field.TYPE).filterIsInstance<String>()
    val offered = if (ownFrame) frames else EnergyType.entries.map { it.slug }
    val options =
        offered.map { slug ->
            val type = EnergyType.parse(slug)
            PickOption<String?>(slug, type?.displayName ?: slug, icon = type?.let { { TypeIcon(it, icons) } })
        }
    val set: (String?) -> Unit = { picked ->
        val slug = picked.orEmpty()
        if (slug.isNotEmpty()) {
            session.editor.edit(name = "Change type") { c ->
                if (ownFrame) {
                    c.copy(design = session.choices.with(c.design, DesignChoices.Field.TYPE, slug), misc = c.misc.copy(typeSymbol = null))
                } else {
                    c.copy(misc = c.misc.copy(typeSymbol = slug.takeUnless { it == c.design.type }))
                }
            }
        }
    }
    return OnCardEdit.Menu(options, symbol ?: design.type, set)
}

/**
 * The rarity mark, as the Misc panel's Rarity picker sets it: the mark alone. The design's rarity, which picks the frame,
 * is the Design panel's.
 */
private fun rarityMenu(session: EditorSession, card: PtcgCard): OnCardEdit {
    val marks = rarityMarks(session, card.design.era)
    val own = card.misc.raritySymbol?.takeIf { v -> marks.none { it.value == v } }
    val options = marks + listOfNotNull(own?.let { PickOption<String?>(it, rarityMarkName(it), icon = markIcon(session, it)) })
    return OnCardEdit.Menu(options, card.misc.raritySymbol) { v -> session.misc("rarity-symbol") { it.copy(raritySymbol = v) } }
}

/** A weakness or resistance, typed as the panel's row types it (`darkness x2`); a pasted stats line fills all three. */
@Composable
private fun AmountField(session: EditorSession, label: String, typed: String, placeholder: String, icons: FieldIcons) {
    val part = label.lowercase()
    AmountRow(label, part, typed, placeholder, icons) { v ->
        val stats = TypedText.parseStats(v)
        if (stats != null) {
            session.editor.edit(name = STATS_STEP) { stats.applyTo(it) }
        } else {
            val amount = TypedText.parseAmount(v)
            session.editor.edit(part) { c -> if (part == "weakness") c.copy(weakness = amount) else c.copy(resistance = amount) }
        }
    }
}

/**
 * The frame's outer border strip: its own opacity, hue, saturation and brightness (over the frame's recolour), leaving it
 * out ([com.isycat.cardstudio.ptcg.model.Misc.omitFrame], as the Design panel does), and the copyright line printed on it.
 */
@Composable
private fun StripFields(session: EditorSession, card: PtcgCard, look: DesignLook) {
    val misc = card.misc
    val opacity = { v: Double -> session.misc("strip-opacity") { it.copy(stripOpacity = v) } }
    val hue = { v: Double -> session.misc("strip-hue") { it.copy(stripHue = v) } }
    val saturation = { v: Double -> session.misc("strip-saturation") { it.copy(stripSaturation = v) } }
    val brightness = { v: Double -> session.misc("strip-brightness") { it.copy(stripBrightness = v) } }
    SettingRow("Opacity", menu = backTo("100%") { opacity(1.0) }) {
        SliderField(misc.stripOpacity, opacity, 0.0..1.0, unit = "%", shownScale = PERCENT)
    }
    SettingRow("Hue", menu = backTo("0°") { hue(0.0) }) { SliderField(misc.stripHue, hue, -180.0..180.0, unit = "°") }
    SettingRow("Saturation", menu = backTo("100%") { saturation(1.0) }) {
        SliderField(misc.stripSaturation, saturation, 0.0..2.0, unit = "%", shownScale = PERCENT)
    }
    SettingRow("Brightness", menu = backTo("100%") { brightness(1.0) }) {
        SliderField(misc.stripBrightness, brightness, 0.0..2.0, unit = "%", shownScale = PERCENT)
    }
    SwitchSetting("Omit frame", misc.omitFrame, hint = "Leaves the border unprinted: nothing under it prints there") { v ->
        session.misc("omit-frame") { it.copy(omitFrame = v) }
    }
    if (look.copyright != null) {
        SwitchSetting("Print the copyright line", !card.info.hideCopyright) { v ->
            session.info { it.copy(hideCopyright = !v) }
        }
    }
}

private fun EditorSession.info(change: (CardInfo) -> CardInfo) = editor.edit("info") { it.copy(info = change(it.info)) }

// A panel of controls over the card, as wide as the field needs.
private fun panel(label: String, width: Dp, finishedBy: String? = OnCardEdit.ENTER_FINISHES, content: @Composable ColumnScope.() -> Unit) =
    OnCardEdit.Panel(label, finishedBy, width, content)

/** A control in the editor on the card fills its width. */
private fun fills(): Modifier = Modifier.fillMaxWidth()
