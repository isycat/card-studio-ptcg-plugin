package com.isycat.cardstudio.ptcg.model.importers

import com.isycat.cardstudio.ptcg.model.ArtLayer
import com.isycat.cardstudio.ptcg.model.ArtPlacement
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
import com.isycat.cardstudio.ptcg.model.Operator
import com.isycat.cardstudio.ptcg.model.PtcgCard
import com.isycat.cardstudio.ptcg.model.TextStyle
import com.isycat.cardstudio.ptcg.model.TextStyles
import com.isycat.cardstudio.ptcg.model.TypedAmount
import com.isycat.cardstudio.ptcg.model.webHostAndPath
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlin.math.pow

/**
 * Reads pokecardmaker.net's card files: JSON with a numeric `version` (6 today; older and unversioned files read too),
 * the design as numeric ids (`baseSetId`, `supertypeId`, `typeId`, `subtypeId`, `variationId`, `rarityId`) and the
 * pictures embedded as data URLs. [PokeCardMakerIds] maps the ids to this plugin's slugs. Every option the site saves
 * has a place here; the rare ones land under [Misc].
 */
object PokeCardMakerImporter : CardImporter {
    override val siteName = "pokecardmaker.net"

    private const val CURRENT_VERSION = 6

    override fun accepts(json: JsonObject): Boolean = json["supertypeId"] != null && json["baseSetId"] != null

    override fun import(json: JsonObject): PtcgCard = importWithImages(json).card

    override fun importWithImages(json: JsonObject): ImportedImages {
        val version = json.int("version") ?: 0
        val legacy = version == 0
        val pictures = Pictures()
        val design = designOf(json, legacy)
        val (name, beforeName) = nameOf(json.string("name").orEmpty(), json.string("nameTextBefore"), design)
        val art =
            json.objects("images").sortedBy { it.int("order") ?: 0 }.mapNotNull { image -> artOf(image, legacy, pictures) }
        val card =
            PtcgCard(
                design = design,
                prefix = json.string("subname").orEmpty(),
                name = name,
                suffix = json.string("surname").orEmpty(),
                hp = json.string("hitpoints").orEmpty(),
                evolvesFrom = json.string("prevolveName").orEmpty(),
                evolvesFromArt = evolvesFromArtOf(json, pictures),
                tag = json.string("tag")?.let(::placeholders),
                dex = json.string("dexStats").orEmpty(),
                moves = movesOf(json, version, pictures),
                effect = json.string("description").orEmpty(),
                weakness = amountOf(json, "weakness"),
                resistance = amountOf(json, "resistance"),
                retreat = json.int("retreatCost") ?: 0,
                flavor = (json.string("flavorText") ?: json.string("dexEntry")).orEmpty(),
                info =
                CardInfo(
                    illustrator = json.string("illustrator").orEmpty().removeIllustratorPrefix(),
                    regulation = (json.string("regulationMarkText") ?: json.string("customRotationIconText")).orEmpty(),
                    setText = json.string("customSetIconText").orEmpty(),
                    number = json.string("cardNumber").orEmpty(),
                    total = json.string("totalInSet").orEmpty(),
                ),
                art = art,
                misc = miscOf(json, version, design, beforeName, pictures),
            )
        return ImportedImages(card, pictures.files)
    }

    private fun designOf(json: JsonObject, legacy: Boolean): Design {
        val kind = PokeCardMakerIds.kind(json.string("supertypeId"))
        val rarityId = json.string("rarityId")
        return Design(
            era = PokeCardMakerIds.era(json.string("baseSetId")),
            kind = kind,
            type = PokeCardMakerIds.type(json.string("typeId")) ?: defaultType(kind),
            dualType = PokeCardMakerIds.type(json.string("dualTypeId")),
            subtype = PokeCardMakerIds.subtype(json.string("subtypeId")),
            variation = PokeCardMakerIds.variation(json.string("variationId"), rarityId, legacy),
            rarity = PokeCardMakerIds.rarity(rarityId, legacy).takeUnless { legacy && rarityId == "6" },
        )
    }

    private fun defaultType(kind: CardKind): String = when (kind) {
        CardKind.POKEMON -> "colorless"
        CardKind.TRAINER -> "item"
        CardKind.ENERGY -> "base"
    }

    // The site saves the words some designs print before the name ("Mega ") as part of the name; this plugin keeps them
    // apart, so the name is just the Pokémon's.
    private fun nameOf(saved: String, savedBefore: String?, design: Design): Pair<String, String?> {
        val default = nameTextBeforeDefault(design)
        return when {
            savedBefore != null -> saved.removePrefix(savedBefore) to savedBefore.takeUnless { it == default }
            default != null && saved.startsWith(default) -> saved.removePrefix(default) to null
            default != null -> saved to ""
            else -> saved to null
        }
    }

    private fun movesOf(json: JsonObject, version: Int, pictures: Pictures): List<Move> =
        json.objects("moves").sortedBy { it.int("order") ?: 0 }.map { move ->
            val ability = move.boolean("isAbility") == true
            val styles = textStylesOf(move["textStyles"] as? JsonObject, PCM_MOVE_FIELDS)
            // Before version 6 an ability's name colour was its own setting.
            val abilityColor = move.string("abilityNameColor")?.takeIf { ability && version < CURRENT_VERSION }
            Move(
                kind = if (ability) MoveKind.ABILITY else MoveKind.ATTACK,
                name = move.string("name").orEmpty(),
                cost = if (ability) "" else costOf(move),
                damage = if (ability) "" else move.string("damageAmount").orEmpty() + operatorOf(move.string("damageModifier")),
                text = move.string("description").orEmpty(),
                badge = if (ability) badgeOf(move, pictures) else null,
                textStyles =
                if (abilityColor == null) {
                    styles
                } else {
                    styles + ("name" to (styles["name"] ?: TextStyle()).copy(color = abilityColor))
                },
            )
        }

    private fun costOf(move: JsonObject): String {
        val types =
            move.objects("energyCost").flatMap { energy ->
                val type = PokeCardMakerIds.energy(energy.string("typeId")) ?: EnergyType.COLORLESS
                List(energy.int("amount") ?: 1) { type }
            }
        val modifier = operatorOf(move.string("energyCostModifier")).firstOrNull()?.let(Operator::of)?.takeIf { it != Operator.TIMES }
        return Cost(types, modifier).typed
    }

    // The design's own badge is the site's "Ability" pick on nearly every design, so only the others are kept.
    private fun badgeOf(move: JsonObject, pictures: Pictures): String? {
        val id = move.string("abilityImageId")
        return when {
            PokeCardMakerIds.isCustom(id) -> pictures.add(move["customAbilityImage"] as? JsonObject)
            else -> PokeCardMakerIds.abilityBadge(id)?.takeUnless { it == "ability" }
        }
    }

    // A weakness or resistance with a custom picture for its type has no types here; the picture is in Misc.
    private fun amountOf(json: JsonObject, which: String): TypedAmount? {
        val ids = listOfNotNull(json.string("${which}TypeId"), json.string("second${which.replaceFirstChar(Char::uppercase)}TypeId"))
        if (ids.isEmpty()) return null
        val types = ids.mapNotNull(PokeCardMakerIds::energy)
        val amount = json.string("${which}Amount").orEmpty()
        return TypedAmount(types, if (amount.isBlank()) "" else operatorOf(json.string("${which}Modifier")) + amount)
    }

    private fun operatorOf(modifier: String?): String = when (modifier) {
        "times", "×" -> "x"
        "plus", "+" -> "+"
        "minus", "-" -> "-"
        else -> ""
    }

    private fun miscOf(json: JsonObject, version: Int, design: Design, beforeName: String?, pictures: Pictures): Misc {
        val era = EraDefaults.of(design.era)
        val saturation = (json["templateSaturation"] as? JsonPrimitive)?.doubleOrNull
        return Misc(
            typeSymbol = typeSymbolOf(json, EnergyType.parse(design.type), pictures),
            typeSymbolCount = (json.int("typeImageAmount") ?: json.int("typeImgAmount") ?: 1).coerceAtLeast(1),
            nameSymbol = nameSymbolOf(json, pictures),
            retreatType = retreatTypeOf(json, pictures),
            weaknessSymbol = customSymbol(json, "weakness", pictures),
            resistanceSymbol = customSymbol(json, "resistance", pictures),
            regulationMark =
            mark(
                json.string("regulationMarkId") ?: json.string("rotationIconId"),
                (json["customRegulationMarkImage"] ?: json["customRotationIconImg"]) as? JsonObject,
                PokeCardMakerIds::regulationMark,
                era.regulationMark,
                pictures,
            ),
            setSymbol =
            mark(
                json.string("setIconId"),
                (json["customSetIconImage"] ?: json["customSetIconImg"]) as? JsonObject,
                PokeCardMakerIds::setIcon,
                era.setSymbol,
                pictures,
            ),
            raritySymbol =
            mark(
                json.string("rarityIconId"),
                (json["customRarityIconImage"] ?: json["customRarityIconImg"]) as? JsonObject,
                PokeCardMakerIds::rarityIcon,
                era.raritySymbol,
                pictures,
            ),
            rule = json.string("ruleBox")?.let(::placeholders),
            labels = labelsOf(json, beforeName),
            frameHue = (json["templateHue"] as? JsonPrimitive)?.doubleOrNull ?: 0.0,
            // Before version 6 the site saved its renderer's own saturation number, a power of two.
            frameSaturation = saturation?.let { if (version < CURRENT_VERSION) 2.0.pow(it) else it } ?: 1.0,
            hideFrame = json.boolean("disableTemplate") == true,
            background = json.string("backgroundColor")?.takeUnless { it.isTransparentColour() || it.isWhite() },
            movesAlign = json.string("movesAlign"),
            effectAlign = json.string("descriptionAlign"),
            noTopPadding = json.boolean("disableTextTopPadding") == true,
            textStyles = cardTextStylesOf(json["textStyles"] as? JsonObject),
        )
    }

    private fun nameSymbolOf(json: JsonObject, pictures: Pictures): String? = when {
        PokeCardMakerIds.isNoNameSymbol(json.string("nameSymbolId")) -> "none"
        PokeCardMakerIds.isCustom(json.string("nameSymbolId")) -> pictures.add(json["customSurnameSymbolImage"] as? JsonObject)
        else -> null
    }

    private fun retreatTypeOf(json: JsonObject, pictures: Pictures): String? {
        val id = json.string("retreatTypeId")
        return if (PokeCardMakerIds.isCustom(id)) {
            pictures.add(json["customRetreatImage"] as? JsonObject)
        } else {
            PokeCardMakerIds.energy(id)?.takeUnless { it == EnergyType.COLORLESS }?.slug
        }
    }

    private fun labelsOf(json: JsonObject, beforeName: String?) = Labels(
        hp = json.string("hpText"),
        evolvesFrom = json.string("prevolveText")?.let(::placeholders),
        resistance = json.string("resistanceText"),
        afterEffect = json.string("descriptionTextAfter"),
        afterMoves = json.string("moveTextAfter"),
        beforeName = beforeName,
    )

    private fun typeSymbolOf(json: JsonObject, ownType: EnergyType?, pictures: Pictures): String? {
        val id = json.string("typeImageId") ?: json.string("typeImgId")
        return when {
            PokeCardMakerIds.isNoTypeImage(id) -> null
            PokeCardMakerIds.isCustom(id) -> pictures.add((json["customTypeImage"] ?: json["customTypeImg"]) as? JsonObject)
            else -> PokeCardMakerIds.energy(id)?.takeUnless { it == ownType }?.slug
        }
    }

    private fun customSymbol(json: JsonObject, which: String, pictures: Pictures): String? =
        if (PokeCardMakerIds.isCustom(json.string("${which}TypeId"))) {
            pictures.add(json["custom${which.replaceFirstChar(Char::uppercase)}Image"] as? JsonObject)
        } else {
            null
        }

    // A mark (regulation, set, rarity): one of the site's built-in looks, its picture, or the era's own (null).
    private fun mark(id: String?, custom: JsonObject?, slugOf: (String?) -> String?, eraDefault: String, pictures: Pictures): String? {
        val value =
            when {
                id == null -> return null
                PokeCardMakerIds.isCustom(id) -> pictures.add(custom) ?: EraDefaults.ERA_PICTURE
                else -> slugOf(id) ?: return null
            }
        return value.takeUnless { it == eraDefault }
    }

    // The site's text styles: {all: {...}, fields: {name: {...}, ...}}.
    private fun cardTextStylesOf(json: JsonObject?): Map<String, TextStyle> {
        if (json == null) return emptyMap()
        val all = (json["all"] as? JsonObject)?.let(::textStyleOf)?.let { mapOf(TextStyles.ALL to it) }.orEmpty()
        return all + textStylesOf(json["fields"] as? JsonObject, PCM_FIELDS)
    }

    private fun textStylesOf(json: JsonObject?, keys: Map<String, String>): Map<String, TextStyle> =
        json?.entries?.mapNotNull { (field, value) ->
            val key = keys[field] ?: return@mapNotNull null
            val obj = value as? JsonObject ?: return@mapNotNull null
            val style = (if (key in MARK_KEYS) markStyleOf(obj) else textStyleOf(obj)).takeUnless { it.isEmpty } ?: return@mapNotNull null
            key to style
        }?.toMap().orEmpty()

    private fun textStyleOf(json: JsonObject): TextStyle = TextStyle(
        color = json.string("color"),
        outline = json.boolean("hasOutline"),
        outlineColor = json.string("outlineColor"),
        shadow = json.boolean("hasShadow"),
        shadowColor = json.string("shadowColor"),
        shadowBlur = json.number("shadowBlur"),
        shadowX = json.number("shadowOffsetX"),
        shadowY = json.number("shadowOffsetY"),
        background = json.string("backgroundColor"),
    )

    /**
     * A boxed mark's style. The site's colour is the box's fill and its outline colour the letter and border; ours are
     * [TextStyle.background] and [TextStyle.color].
     */
    private fun markStyleOf(json: JsonObject): TextStyle = TextStyle(
        color = json.string("outlineColor")?.takeUnless { json.boolean("hasOutline") == false },
        background = json.string("color"),
    )

    /** The fields whose styles are boxed marks'. */
    private val MARK_KEYS = setOf("regulation", "set")

    /** The site's text-style field names, as this plugin's ([TextStyles.PARTS]). */
    private val PCM_FIELDS =
        mapOf(
            "name" to "name",
            "hp" to "hp",
            "typeIcon" to "type",
            "prevolveName" to "evolves-from",
            "dexStats" to "dex",
            "moveName" to "move-name",
            "moveDamage" to "move-damage",
            "moveDescription" to "move-text",
            "moveTypeIcon" to "move-cost",
            "description" to "effect",
            "weaknessResistance" to "weakness-resistance",
            "weaknessResistanceIcon" to "weakness-resistance-symbols",
            "retreatCost" to "retreat",
            "illustrator" to "illustrator",
            "rarityIcon" to "rarity",
            "regulationMark" to "regulation",
            "setIcon" to "set",
            "setNumerals" to "number",
            "flavorText" to "flavor",
        )

    /** The same for one move's own styles, by the keys [Move.textStyles] uses. */
    private val PCM_MOVE_FIELDS = mapOf(
        "moveName" to "name",
        "moveDamage" to "damage",
        "moveDescription" to "text",
        "moveTypeIcon" to "cost",
    )

    // The small picture is cropped to its frame by the design; the site's size setting is its scale.
    private fun evolvesFromArtOf(json: JsonObject, pictures: Pictures): ArtLayer? {
        val image = (json["prevolveImage"] ?: json["prevolveImg"]) as? JsonObject ?: return null
        val source = pictures.add(image) ?: return null
        return ArtLayer(source, scale = json.number("prevolveImageSize") ?: json.number("prevolveImgSize") ?: 1.0)
    }

    // pokecardmaker crops a picture to a percentage window and stretches that window over the card. The same placement
    // here is a scale and an offset of the whole picture: when the window has the card's shape, scale 1 (covering the
    // card) is the smaller of 100 / its width and height, and its centre moves to the card's centre.
    private fun artOf(image: JsonObject, legacy: Boolean, pictures: Pictures): ArtLayer? {
        val source = pictures.add(image)?.let(::effectSource) ?: return null
        val crop = image["croppedArea"] as? JsonObject
        val width = crop?.number("width")?.takeIf { it > 0 } ?: FULL
        val height = crop?.number("height")?.takeIf { it > 0 } ?: FULL
        val x = crop?.number("x") ?: 0.0
        val y = crop?.number("y") ?: 0.0
        return ArtLayer(
            source = source,
            placement = placementOf(image, legacy),
            x = (HALF - x) / width - 0.5,
            y = (HALF - y) / height - 0.5,
            scale = minOf(FULL / width, FULL / height),
            rotation = image.number("rotation") ?: 0.0,
            mirrored = image.boolean("isMirrored") == true,
            opacity = image.number("opacity") ?: 1.0,
            hue = image.number("hue") ?: 0.0,
            saturation = image.number("saturation") ?: 1.0,
            brightness = image.number("brightness") ?: 1.0,
            contrast = image.number("contrast") ?: 1.0,
            blur = image.number("blur") ?: 0.0,
            colorize = image.boolean("colorize") == true,
            golden = image.boolean("isGolden") == true,
        )
    }

    /** A library effect's address as the effect (`effect:fire-slash`); any other source as it is. */
    private fun effectSource(src: String): String {
        val (host, path) = webHostAndPath(src) ?: return src
        if (host != CDN_HOST) return src
        return Effects.atPath("$CDN_HOST$path")?.source ?: src
    }

    private fun placementOf(image: JsonObject, legacy: Boolean): ArtPlacement {
        val behind = if (legacy) image.boolean("behindTemplate") else image.boolean("isBehindTemplate")
        return when {
            image.boolean("isInFrontOfText") == true -> ArtPlacement.ABOVE_TEXT
            behind == false -> ArtPlacement.ABOVE_FRAME
            else -> ArtPlacement.BEHIND_FRAME
        }
    }

    private const val CDN_HOST = "cdn.customcardmaker.net"
    private const val FULL = 100.0
    private const val HALF = 50.0
}

/** The site's `{prevolveName}` placeholder as this plugin's `{evolvesFrom}`. */
private fun placeholders(text: String): String = text.replace("{prevolveName}", "{evolvesFrom}")

private fun String.isWhite(): Boolean = trim().lowercase().let { it == "#fff" || it == "#ffffff" || it == "#ffffffff" }

internal fun JsonObject.int(key: String): Int? = (this[key] as? JsonPrimitive)?.let {
    it.intOrNull ?: it.doubleOrNull?.toInt()
        ?: it.content.toIntOrNull()
}

internal fun JsonObject.number(key: String): Double? = (this[key] as? JsonPrimitive)?.let { it.doubleOrNull ?: it.content.toDoubleOrNull() }

internal fun JsonObject.objects(key: String): List<JsonObject> = (this[key] as? JsonArray).orEmpty().filterIsInstance<JsonObject>()
