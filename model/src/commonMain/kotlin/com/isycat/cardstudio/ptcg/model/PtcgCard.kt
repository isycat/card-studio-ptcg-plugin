package com.isycat.cardstudio.ptcg.model

import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * A Pokémon TCG card as the editor makes it, and as a `.ptcgcard` file stores it (YAML, see [CardCodec]). Only what
 * differs from these defaults is written, so a file reads like the card: its design, its name and numbers, its moves,
 * and anything unusual.
 *
 * Every text may hold icon markup ([Markup]): `[P]` for a type symbol, `[ex]` for a name symbol, and so on. The
 * frame is picked by [design]; the rare things real cards never vary (the "HP" label, the frame's colours) are null or
 * default here and live under Misc in the editor.
 */
@OptIn(ExperimentalSerializationApi::class)
@Serializable
data class PtcgCard(
    /** The file's shape; see [CardCodec]. */
    val version: Int = CURRENT_VERSION,
    /** Always written, so the heart of every card is spelled out whatever the defaults. */
    @EncodeDefault val design: Design = Design(),
    /** Words printed small before the name, like an owner's `Lotte's`, where the design has room for them. */
    val prefix: String = "",
    val name: String = "",
    /** Words printed small after the name, where the design has room for them. */
    val suffix: String = "",
    /** The Pokémon's level, printed after its name as `LV.76` where the design prints one (Diamond & Pearl, Platinum). */
    val level: String = "",
    /** Hit points, as typed; usually a number. */
    val hp: String = "",
    /** The Pokémon this one evolves from, for stage 1 and 2. */
    val evolvesFrom: String = "",
    /**
     * Your own small picture of [evolvesFrom] in the corner, where the design has one, in place of the official artwork
     * ([evolvesFromPicture]).
     */
    val evolvesFromArt: ArtLayer? = null,
    /**
     * The Pokémon (a [Pokedex] id, `raichu-alola`) chosen for [evolvesFrom] from the suggestions, whose official artwork
     * is the evolves-from picture. Null goes by the name.
     */
    val evolvesFromPokemon: String? = null,
    /**
     * The line some designs print near the name, like a Mega's "The Mega-Evolved Form of Lucario": null for the
     * design's own wording, which may name the card with `{name}` and `{evolvesFrom}`.
     */
    val tag: String? = null,
    /**
     * The battle styles the card belongs to, each printed as its mark (Sword & Shield's Single, Rapid and Fusion Strike),
     * top to bottom.
     */
    val battleStyles: List<BattleStyle> = emptyList(),
    /** The Pokédex line between the artwork and the moves: `NO. 0196  Sun Pokémon  HT: 2'11"  WT: 58.4 lbs.` */
    val dex: String = "",
    /** Abilities and attacks, top to bottom. */
    val moves: List<Move> = emptyList(),
    /** A trainer's or energy's effect text. */
    val effect: String = "",
    val weakness: TypedAmount? = null,
    val resistance: TypedAmount? = null,
    /** How many energies retreating costs. */
    val retreat: Int = 0,
    /** The Pokédex text in the lower right. */
    val flavor: String = "",
    val info: CardInfo = CardInfo(),
    /** Pictures, bottom to top. The first is usually the artwork. */
    val art: List<ArtLayer> = emptyList(),
    /** The rare overrides real cards never need: the type symbol, the fixed wording, colours and spacing. */
    val misc: Misc = Misc(),
    /**
     * Which printed layers each element goes on, where it differs from the default ([CardElement.defaultTags]): an
     * element's id to its tags, e.g. `name: [Color]` to keep the name off the white layer.
     */
    val layers: Map<String, List<String>> = emptyMap(),
) {
    /** The tags [element] is printed on: this card's choice, or the element's default. */
    fun tagsOf(element: CardElement): List<String> = layers[element.id] ?: element.defaultTags

    /** The tags [picture] is printed on: its own, or the artwork's. */
    fun tagsOf(picture: ArtLayer): List<String> = picture.layers ?: tagsOf(CardElement.ART)

    val kind: CardKind get() = design.kind

    /** The Pokémon [evolvesFrom] is: the one chosen for it, or the one of that name. Null for a name no Pokémon has. */
    val evolvesFromEntry: Pokedex.Entry? get() = evolvesFromPokemon?.let(Pokedex::of) ?: Pokedex.named(Markup.plainText(evolvesFrom))

    /**
     * The evolves-from picture the card shows: [evolvesFromArt], else the official artwork of [evolvesFromEntry]. Null
     * when there's neither.
     */
    val evolvesFromPicture: ArtLayer? get() = evolvesFromArt ?: evolvesFromEntry?.let { ArtLayer(it.source) }

    companion object {
        const val CURRENT_VERSION = 4
        const val EXTENSION = "ptcgcard"
    }
}

/**
 * Which frame the card is drawn on: an [era]'s design for a [kind] of card, coloured by [type], with the [subtype]
 * (stage or mechanic), [variation] and [rarity] it offers. Each is a slug from the asset pack's design catalogue
 * (`scarlet-and-violet`, `ex-basic`, `full-art`), so new designs need no new code.
 */
@OptIn(ExperimentalSerializationApi::class)
@Serializable
data class Design(
    @EncodeDefault val era: String = DEFAULT_ERA,
    @EncodeDefault val kind: CardKind = CardKind.POKEMON,
    /** For Pokémon, its type (`psychic`); for trainers, `item`, `supporter`, `stadium`, `tool`…; for energy, `base` or `special`. */
    @EncodeDefault val type: String = "colorless",
    /** A second type, for the designs that split the frame between two. */
    val dualType: String? = null,
    /** The stage or mechanic: `basic`, `stage-1`, `ex-basic`, `vmax`… */
    @EncodeDefault val subtype: String? = "basic",
    val variation: String? = null,
    val rarity: String? = null,
) {
    companion object {
        const val DEFAULT_ERA = "scarlet-and-violet"
    }
}

@Serializable
enum class CardKind(val displayName: String) {
    @SerialName("pokemon")
    POKEMON("Pokémon"),

    @SerialName("trainer")
    TRAINER("Trainer"),

    @SerialName("energy")
    ENERGY("Energy"),
}

/** A battle style, printed as its mark under the HP or in the corner of a trainer's picture. */
@Serializable
enum class BattleStyle(val slug: String, val displayName: String) {
    @SerialName("single-strike")
    SINGLE_STRIKE("single-strike", "Single Strike"),

    @SerialName("rapid-strike")
    RAPID_STRIKE("rapid-strike", "Rapid Strike"),

    @SerialName("fusion-strike")
    FUSION_STRIKE("fusion-strike", "Fusion Strike"),
}

/** An ability or an attack. */
@Serializable
data class Move(
    val kind: MoveKind = MoveKind.ATTACK,
    val name: String = "",
    /** The attack's energy cost as type codes, `PPC`, with an optional `+` or `-` after it for the cost modifier. */
    val cost: String = "",
    /** As typed: `30`, `30x`, `160+`. Printed with the card's symbols. */
    val damage: String = "",
    val text: String = "",
    /**
     * For abilities, the badge before the name: null for the design's own, or `ability`, `poke-power`, `poke-body`, or
     * a picture.
     */
    val badge: String? = null,
    /** This move's text colours and outlines, by part ([TextStyles.MOVE_PARTS]), over the card's own. */
    val textStyles: Map<String, TextStyle> = emptyMap(),
    /**
     * How far this move sits below where the design puts it (above, when negative), in card pixels. The other moves
     * stay where they are, and the text keeps its size.
     */
    val offsetY: Double = 0.0,
) {
    /** The cost's types, in order; letters that aren't types are skipped. */
    val costTypes: List<EnergyType> get() = Cost.parse(cost).types

    /** The `+` or `-` printed after the cost, if any. */
    val costModifier: Operator? get() = Cost.parse(cost).modifier
}

@Serializable
enum class MoveKind {
    @SerialName("attack")
    ATTACK,

    @SerialName("ability")
    ABILITY,
}

/** A weakness or resistance: the [types] (usually one) and the amount as typed (`x2`, `-30`). */
@Serializable(with = TypedAmountSerializer::class)
data class TypedAmount(val types: List<EnergyType> = emptyList(), val amount: String = "") {
    val isEmpty: Boolean get() = types.isEmpty() && amount.isBlank()
}

/** The small print along the bottom: illustrator, regulation mark, set symbol, number, rarity and copyright line. */
@Serializable
data class CardInfo(
    val illustrator: String = "",
    /** The regulation mark's letter. */
    val regulation: String = "",
    /** The set symbol's text, for designs that print it in a box (`LOTTE ==SE==`). */
    val setText: String = "",
    val number: String = "",
    val total: String = "",
    /** The copyright line's own wording; blank for the frame's (`©2023 Pokémon / Nintendo / Creatures / GAME FREAK`). */
    val copyright: String = "",
    /** No copyright line at all. */
    val hideCopyright: Boolean = false,
)

/**
 * A picture on the card: an image file, placed over the card. [source] is the file's whole path (cards saved before
 * kept it relative to the card's folder) or a web address. Where it sits: [x] and [y] move its centre from the card's
 * centre, as fractions of the card's width and height; [scale] 1 covers the card. [layers] are the printed layers it
 * goes on, when they're not the card's artwork's ([PtcgCard.tagsOf]): a picture on White only is white ink, such as a
 * mask drawn for it, and [whiteFromBrightness] reads a black-and-white mask's white as ink rather than its shape.
 */
@Serializable
data class ArtLayer(
    val source: String,
    val placement: ArtPlacement = ArtPlacement.BEHIND_FRAME,
    val x: Double = 0.0,
    val y: Double = 0.0,
    val scale: Double = 1.0,
    val rotation: Double = 0.0,
    val mirrored: Boolean = false,
    val opacity: Double = 1.0,
    /** A hue turn, in degrees. */
    val hue: Double = 0.0,
    /** Multipliers: 1 leaves the picture as it is. */
    val saturation: Double = 1.0,
    val brightness: Double = 1.0,
    val contrast: Double = 1.0,
    /** A blur radius, in card pixels. */
    val blur: Double = 0.0,
    /** Paints the picture in one hue ([hue], [saturation]) keeping its light and dark. */
    val colorize: Boolean = false,
    /** The gold recolour. */
    val golden: Boolean = false,
    val layers: List<String>? = null,
    val whiteFromBrightness: Boolean = false,
    /** Left out of the preview and every export. */
    val hidden: Boolean = false,
)

/** Where a picture sits among the card's layers, bottom to top, with a line saying what that means. */
@Serializable
enum class ArtPlacement(val slug: String, val displayName: String, val detail: String) {
    @SerialName("behind-frame")
    BEHIND_FRAME("behind-frame", "Behind the frame", "Shows through the frame's window"),

    /** Over the frame's plain coloured face, under its outer border and everything it prints (format 3). */
    @SerialName("over-face")
    OVER_FACE("over-face", "Over the face", "Under the border, name bar, text box and footer"),

    /** Over the frame's face and its outer border too, under everything it prints (format 3). */
    @SerialName("over-border")
    OVER_BORDER("over-border", "Over the border", "Over the outer border too, under the name bar, text box and footer"),

    @SerialName("above-frame")
    ABOVE_FRAME("above-frame", "Over the frame", "Under the card's text only"),

    @SerialName("above-text")
    ABOVE_TEXT("above-text", "Over everything", "Over the text too"),
}

/**
 * What real cards never change, kept out of the way. Every value is null (or its default) for the design's own, which
 * is right for nearly every card.
 */
@Serializable
data class Misc(
    /** The big type symbol in the corner: null for the card's own type, `none`, another type's slug, or a picture. */
    val typeSymbol: String? = null,
    /** How many type symbols, for designs that print more than one. */
    val typeSymbolCount: Int = 1,
    /** The symbol after the name (ex, V, VMAX…): null for the design's own, `none`, or a picture. */
    val nameSymbol: String? = null,
    /** The retreat cost's symbol: null for colorless, a type's slug, or a picture. */
    val retreatType: String? = null,
    /** A picture drawn instead of the weakness's type symbol. */
    val weaknessSymbol: String? = null,
    /** A picture drawn instead of the resistance's type symbol. */
    val resistanceSymbol: String? = null,
    /** The regulation mark's look: null for the era's own, `none`, `rectangle`, `octagon`, `ditto` or a picture. */
    val regulationMark: String? = null,
    /**
     * The set symbol: null for the era's own, `none`, `rectangle` (a box holding [CardInfo.setText]) or a picture.
     */
    val setSymbol: String? = null,
    /** The rarity symbol: null for the era's own (a star on most), `none`, `common`, `uncommon`, `rare` or a picture. */
    val raritySymbol: String? = null,
    /** The rule box text: null for the design's own (the ex rule on an ex), blank for none. */
    val rule: String? = null,
    /** The wording every card of a design prints the same way. */
    val labels: Labels = Labels(),
    /** The frame's recolour: a hue turn in degrees and a saturation multiplier. */
    val frameHue: Double = 0.0,
    val frameSaturation: Double = 1.0,
    /** Leaves the frame out, for artwork that brings its own. */
    val hideFrame: Boolean = false,
    /**
     * Leaves the frame's outer border strip (the band round the card's edge) unprinted: it and everything under it are
     * left out there; pictures placed over the border, the face, name bar and panels stay (format 3).
     */
    val omitFrame: Boolean = false,
    /**
     * The frame's outer border strip alone, over the frame's recolour: how opaque it is (0 to 1; below 1, nothing under
     * the strip prints where it is), a hue turn in degrees, and saturation and brightness multipliers (format 4).
     */
    val stripOpacity: Double = 1.0,
    val stripHue: Double = 0.0,
    val stripSaturation: Double = 1.0,
    val stripBrightness: Double = 1.0,
    /** A colour behind everything, `#RRGGBB` or `#RRGGBBAA`; none (see-through) when null. */
    val background: String? = null,
    /** Where the moves sit in their box: null for the design's own, or `top`, `center` or `bottom`. */
    val movesAlign: String? = null,
    /** Where the effect text sits in its box: null for the design's own, or `top`, `center` or `bottom`. */
    val effectAlign: String? = null,
    /** Lets the moves and effect text use the space the design keeps above them. */
    val noTopPadding: Boolean = false,
    /** Text colours, outlines and shadows by part ([TextStyles.PARTS]), and `all` for every text. */
    val textStyles: Map<String, TextStyle> = emptyMap(),
) {
    val isDefault: Boolean get() = this == Misc()
}

/**
 * The words a design prints the same on every card. Each is null for the design's own wording, which is right for
 * nearly every card.
 */
@Serializable
data class Labels(
    /** The "HP" beside the hit points. */
    val hp: String? = null,
    /** "Evolves from {evolvesFrom}": `{evolvesFrom}` stands for [PtcgCard.evolvesFrom]. */
    val evolvesFrom: String? = null,
    /** The weakness label, for designs that print one. */
    val weakness: String? = null,
    /** The resistance label, for designs that print one. */
    val resistance: String? = null,
    /** Text the design adds after the effect (the supporter rule). */
    val afterEffect: String? = null,
    /** Text the design adds after the special attack (the GX and VSTAR rules). */
    val afterMoves: String? = null,
    /** Text the design prints before the name ("Primal"). */
    val beforeName: String? = null,
) {
    val isDefault: Boolean get() = this == Labels()
}

/** A text's colour, outline and shadow, overriding the design's. Each null keeps the design's own. */
@Serializable
data class TextStyle(
    /** `#RRGGBB` or `#RRGGBBAA`. */
    val color: String? = null,
    /** True draws an outline, false removes the design's. */
    val outline: Boolean? = null,
    val outlineColor: String? = null,
    /** True draws a shadow, false removes the design's. */
    val shadow: Boolean? = null,
    val shadowColor: String? = null,
    val shadowBlur: Double? = null,
    val shadowX: Double? = null,
    val shadowY: Double? = null,
    /** The box's fill, for the boxed marks (regulation mark, set symbol), whose [color] is their letter and border. */
    val background: String? = null,
) {
    val isEmpty: Boolean get() = this == TextStyle()
}

/** The parts of a card whose text styles can be changed, by the keys [Misc.textStyles] and [Move.textStyles] use. */
object TextStyles {
    const val ALL = "all"

    /** Every part of the card, with the name the editor shows. */
    val PARTS: Map<String, String> =
        linkedMapOf(
            "name" to "Name",
            "hp" to "HP",
            "type" to "Type symbol",
            "evolves-from" to "Evolves from",
            "dex" to "Pokédex line",
            "move-name" to "Move names",
            "move-damage" to "Damage",
            "move-text" to "Move text",
            "move-cost" to "Energy costs",
            "effect" to "Effect text",
            "weakness-resistance" to "Weakness and resistance",
            "weakness-resistance-symbols" to "Weakness and resistance symbols",
            "retreat" to "Retreat symbols",
            "illustrator" to "Illustrator",
            "rarity" to "Rarity symbol",
            "regulation" to "Regulation mark",
            "set" to "Set symbol",
            "number" to "Card number",
            "flavor" to "Flavour text",
        )

    /** The parts one move can override, by the key [Move.textStyles] uses, to the card-wide part. */
    val MOVE_PARTS: Map<String, String> = linkedMapOf(
        "name" to "move-name",
        "damage" to "move-damage",
        "text" to "move-text",
        "cost" to "move-cost",
    )
}
