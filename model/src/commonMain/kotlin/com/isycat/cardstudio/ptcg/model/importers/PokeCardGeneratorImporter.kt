package com.isycat.cardstudio.ptcg.model.importers

import com.isycat.cardstudio.ptcg.model.ArtLayer
import com.isycat.cardstudio.ptcg.model.CardInfo
import com.isycat.cardstudio.ptcg.model.CardKind
import com.isycat.cardstudio.ptcg.model.Cost
import com.isycat.cardstudio.ptcg.model.Design
import com.isycat.cardstudio.ptcg.model.Effects
import com.isycat.cardstudio.ptcg.model.EnergyType
import com.isycat.cardstudio.ptcg.model.EraDefaults
import com.isycat.cardstudio.ptcg.model.Labels
import com.isycat.cardstudio.ptcg.model.Misc
import com.isycat.cardstudio.ptcg.model.Move
import com.isycat.cardstudio.ptcg.model.MoveKind
import com.isycat.cardstudio.ptcg.model.PtcgCard
import com.isycat.cardstudio.ptcg.model.RaritySymbols
import com.isycat.cardstudio.ptcg.model.TypedAmount
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject

/**
 * Reads pokecardgenerator.com's shared cards: JSON with `"type": "pokemon-card-share"` and the card under `card`, each
 * choice an object with a `value` (`"generation": {"value": "scarlet-violet"}`), up to three numbered attacks, and the
 * same `[P]` markup in texts that this plugin uses.
 *
 * Its designs are drawn here with pokecardmaker's frames, so each maps to the nearest one: a grey full-art ex is the
 * full-art ex frame, a gold one the golden full-art, a futuristic one the futuristic frame where the era has it.
 */
object PokeCardGeneratorImporter : CardImporter {
    override val siteName = "pokecardgenerator.com"

    private const val SHARE_TYPE = "pokemon-card-share"
    private const val MAX_ATTACKS = 3
    private const val ASSETS = "https://pokecard-static.b-cdn.net/assets/img/"

    private val ERAS = mapOf(
        "scarlet-violet" to "scarlet-and-violet",
        "sun-moon" to "sun-and-moon",
        "tcg-gen" to "pocket",
        "1-gen" to "prototype",
    )

    override fun accepts(json: JsonObject): Boolean = json.string("type") == SHARE_TYPE && json["card"] is JsonObject

    override fun import(json: JsonObject): PtcgCard {
        val c = json.getValue("card").jsonObject
        val generation = c.choice("generation") ?: "scarlet-violet"
        val design = designOf(c, generation)
        val stage = c.choice("stage")
        val beforeName = nameTextBeforeDefault(design)
        return PtcgCard(
            design = design,
            prefix = c.string("prefix").orEmpty().trim(),
            name = c.string("name").orEmpty().trim().let { name -> if (beforeName != null) name.removePrefix(beforeName) else name },
            suffix = c.string("suffix").orEmpty().trim(),
            hp = c.string("hp").orEmpty(),
            evolvesFrom = if (stage == "stage1" || stage == "stage2") c.string("nameEvolution").orEmpty() else "",
            tag = if (c.choice("tag") == "mega") c.string("tagLabel")?.takeIf { it.isNotBlank() } else null,
            dex = dexOf(c),
            moves = (1..MAX_ATTACKS).mapNotNull { moveOf(c, it) },
            effect = if (design.kind == CardKind.POKEMON) "" else c.string("description").orEmpty().unwrapHardBreaks(),
            weakness = amountOf(c, "weakness"),
            resistance = amountOf(c, "resistance"),
            retreat = c.choice("retreat")?.toIntOrNull() ?: 0,
            flavor = if (design.kind == CardKind.POKEMON) c.string("description").orEmpty().unwrapHardBreaks() else "",
            info =
            CardInfo(
                illustrator = c.string("illustrator").orEmpty().removeIllustratorPrefix(),
                regulation = c.string("regulationMarkText").orEmpty(),
                setText = c.string("setIconText").orEmpty(),
                number = c.string("cardNumber").orEmpty(),
                total = c.string("totalCollection").orEmpty(),
            ),
            art = effectsOf(c),
            misc = miscOf(c, generation, design),
        )
    }

    /** The card's FX (the site allows five), each an overlay over the frame, the last on top. */
    private fun effectsOf(c: JsonObject): List<ArtLayer> = (c["fx"] as? JsonArray).orEmpty()
        .mapNotNull { fx -> (fx as? JsonObject)?.string("value") ?: (fx as? JsonPrimitive)?.contentOrNull }
        .mapNotNull { value -> Effects.of("${Effects.PREFIX}fx-$value")?.layer() }

    private fun designOf(c: JsonObject, generation: String): Design {
        val variant = c.choice("variant").orEmpty()
        val frame = c.choice("frame").orEmpty()
        val era = ERAS[generation] ?: Design.DEFAULT_ERA
        if (variant.startsWith("trainer")) return trainerDesignOf(c, era, variant, frame)
        val stage =
            when (c.choice("stage")) {
                "stage1" -> "stage-1"
                "stage2" -> "stage-2"
                else -> "basic"
            }
        val mega = c.boolean("isMega") == true || c.choice("exRule") == "mega-ex" || c.choice("tag") == "mega"
        val subtype = subtypeOf(variant, stage, mega)
        val rarity =
            when {
                variant.endsWith("rainbow") -> "rainbow"
                variant.startsWith("full-art") || variant == "gx-fa" -> fullArtRarity(frame)
                else -> null
            }
        val variation =
            c.choice("templateVariation")
                ?: c.choice("tag")?.takeIf { it == "tera" || it == "ultra-beast" || it == "ancient" || it == "future" }
        return Design(
            era = era,
            kind = CardKind.POKEMON,
            type = EnergyType.parse(c.choice("type"))?.slug ?: "colorless",
            dualType = EnergyType.parse(c.choice("dualType"))?.slug,
            subtype = subtype,
            variation = variation,
            rarity = rarity,
        )
    }

    private fun subtypeOf(variant: String, stage: String, mega: Boolean) = when {
        variant.startsWith("tag-team") -> "gx-tag-team"
        variant.startsWith("gx") -> "gx-$stage"
        variant.endsWith("-ex") && mega -> "ex-mega-$stage"
        variant.endsWith("-ex") -> "ex-$stage"
        else -> stage
    }

    private fun trainerDesignOf(c: JsonObject, era: String, variant: String, frame: String) = Design(
        era = era,
        kind = CardKind.TRAINER,
        type = trainerTypeOf(c.choice("trainerType")),
        subtype = null,
        variation = c.choice("templateVariation")?.takeIf { it == "ancient" || it == "future" },
        rarity = if (variant.endsWith("full-art")) fullArtRarity(frame) else null,
    )

    private fun fullArtRarity(frame: String): String = when {
        frame == "gold" -> "golden-full-art"
        frame.startsWith("futuristic") -> "futuristic"
        else -> "full-art"
    }

    private fun trainerTypeOf(value: String?): String = when (value?.removePrefix("trainer-")) {
        "supporter" -> "supporter"
        "stadium" -> "stadium"
        "tool", "pokemon-tool" -> "tool"
        else -> "item"
    }

    // The Pokédex line: the site keeps the printed line in `custom`, and fills it from its separate fields the way
    // below until it's edited.
    private fun dexOf(c: JsonObject): String {
        c.string("custom")?.takeIf { it.isNotBlank() }?.let { return it }
        val (number, category, height, weight) = listOf("number", "category", "length", "weight").map { c.string(it).orEmpty().trim() }
        if (listOf(number, category, height, weight).all { it.isEmpty() }) return ""
        return "NO. $number $category  HT: $height  WT: $weight lbs."
    }

    private fun moveOf(c: JsonObject, n: Int): Move? {
        val name = c.string("attack${n}Name").orEmpty()
        val text = c.string("attack${n}Description").orEmpty()
        val damage = c.string("attack${n}Damage").orEmpty()
        if (name.isBlank() && text.isBlank() && damage.isBlank()) return null
        val ability = c.boolean("attack${n}Ability") == true
        return Move(
            kind = if (ability) MoveKind.ABILITY else MoveKind.ATTACK,
            name = name,
            cost = if (ability) {
                ""
            } else {
                Cost(c.strings("attack${n}Elements").mapNotNull(EnergyType::parse), null).typed
            },
            damage = if (ability) "" else damage + c.string("attack${n}DamageSymbol").orEmpty().trim(),
            text = text.unwrapHardBreaks(),
        )
    }

    private fun amountOf(c: JsonObject, which: String): TypedAmount? {
        val types = listOfNotNull(c.choice("${which}Type"), c.choice("${which}Type2")).mapNotNull(EnergyType::parse)
        val amount = c.string("${which}Amount").orEmpty()
        if (types.isEmpty()) return null
        val symbol = c.string("${which}AmountSymbol").orEmpty().trim()
        return TypedAmount(types, if (amount.isBlank()) "" else symbol + amount)
    }

    private fun miscOf(c: JsonObject, generation: String, design: Design): Misc {
        val era = EraDefaults.of(design.era)
        fun changed(key: String, default: String): String? = c.string(key)?.takeIf {
            it.isNotBlank() &&
                !it.equals(default, ignoreCase = true)
        }
        val evolvesFromLabel = changed("stagePrefix", "Evolves from")
        return Misc(
            nameSymbol = if (c.choice("icon") == null && design.subtype?.startsWith("ex-") == true) "none" else null,
            regulationMark =
            when (c.choice("regulationMark")) {
                null -> "none"
                "ditto" -> "ditto"
                else -> "rectangle"
            }.takeUnless { it == era.regulationMark },
            setSymbol = (if (c.choice("setIcon") == null) "none" else "rectangle").takeUnless { it == era.setSymbol },
            raritySymbol = raritySymbolOf(c.choice("rarity"), generation)?.takeUnless { it == era.raritySymbol },
            rule = c.string("rule")?.takeIf { it.isNotBlank() && c.boolean("disableAttributes") != true },
            labels =
            Labels(
                hp = changed("hpLabel", "HP"),
                resistance = changed("resistanceLabel", "resistance"),
                evolvesFrom = evolvesFromLabel?.let { "$it {evolvesFrom}" },
            ),
            background = c.string("bgColor")?.takeUnless { it.isTransparentColour() },
        )
    }

    // The three plain shapes are pokecardmaker's own; the rest are the pack's pictures where it has them
    // ([RaritySymbols]), else the site's, by their web address.
    private fun raritySymbolOf(rarity: String?, generation: String): String? = when (rarity) {
        null -> "none"
        "common", "uncommon", "rare" -> rarity
        else -> RaritySymbols.ofGenerator(rarity)?.value ?: "$ASSETS$generation/rarity-$rarity.webp"
    }
}
