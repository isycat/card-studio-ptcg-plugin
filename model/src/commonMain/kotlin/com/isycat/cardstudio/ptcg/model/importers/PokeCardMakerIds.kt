package com.isycat.cardstudio.ptcg.model.importers

import com.isycat.cardstudio.ptcg.model.CardKind
import com.isycat.cardstudio.ptcg.model.EnergyType

/**
 * pokecardmaker.net's numeric ids for its choices, as this plugin's slugs (its own camelCase names in kebab case, so
 * `exStage1` is `ex-stage-1`). They come from the site's option data, the same data the design catalogue is built from.
 */
@Suppress("TooManyFunctions") // One lookup for each kind of id the site saves.
object PokeCardMakerIds {
    private val BASE_SETS =
        mapOf(
            "1" to "sword-and-shield",
            "2" to "sun-and-moon",
            "3" to "scarlet-and-violet",
            "4" to "x-and-y-black-and-white",
            "5" to "pocket",
            "6" to "prototype",
            "7" to "heart-gold-and-soul-silver",
            "8" to "diamond-and-pearl",
            "9" to "ex",
            "10" to "ex-e-card",
        )

    private val KINDS = mapOf("1" to CardKind.POKEMON, "2" to CardKind.TRAINER, "3" to CardKind.ENERGY)

    private val TYPES =
        mapOf(
            "0" to "custom",
            "1" to "grass",
            "2" to "fire",
            "3" to "water",
            "4" to "lightning",
            "5" to "psychic",
            "6" to "fighting",
            "7" to "dark",
            "8" to "metal",
            "9" to "fairy",
            "10" to "dragon",
            "11" to "colorless",
            "12" to "item",
            "13" to "supporter",
            "14" to "stadium",
            "15" to "base",
            "16" to "special",
            "17" to "tool",
            "18" to "technical-machine",
        )

    private val SUBTYPES =
        mapOf(
            "1" to "basic",
            "2" to "stage-1",
            "3" to "stage-2",
            "4" to "v",
            "5" to "vmax",
            "6" to "vstar",
            "7" to "tool",
            "8" to "gx-basic",
            "9" to "gx-stage-1",
            "10" to "gx-stage-2",
            "11" to "gx-tag-team",
            "12" to "lv-x",
            "13" to "ex-basic",
            "14" to "ex-stage-1",
            "15" to "ex-stage-2",
            "16" to "ex-xybw",
            "17" to "mega",
            "18" to "ex-mega-basic",
            "19" to "ex-mega-stage-1",
            "20" to "ex-mega-stage-2",
            "21" to "restored",
            "22" to "break",
        )

    private val VARIATIONS =
        mapOf(
            "1" to "dynamax",
            "2" to "gigantamax",
            "3" to "light",
            "4" to "dark",
            "5" to "ex",
            "6" to "ultra-beast",
            "7" to "prism-star",
            "8" to "tag-team",
            "9" to "gold-star",
            "10" to "tera",
            "11" to "fossil",
            "12" to "radiant",
            "13" to "ancient",
            "14" to "future",
            "15" to "ace-spec",
            "16" to "ace-spec-ancient",
            "17" to "ace-spec-future",
            "18" to "vstar-tool",
            "20" to "stellar-tera",
            "21" to "split-left",
            "22" to "split-right",
            "23" to "held-item",
            "24" to "delta-species",
            "25" to "holon-energy",
            "26" to "holon-rainbow",
            "27" to "delta-gold-star",
        )

    private val RARITIES =
        mapOf(
            "1" to "promo",
            "2" to "full-art",
            "3" to "golden-full-art",
            "4" to "rainbow",
            "7" to "gilded",
            "12" to "golden",
            "13" to "team-flare",
            "14" to "team-plasma",
            "20" to "team-plasma-full-art",
            "22" to "team-magma",
            "23" to "team-aqua",
            "26" to "shining",
            "27" to "shining-full-art",
            "28" to "immersive",
            "29" to "monochrome",
            "30" to "steel",
            "31" to "prime",
            "32" to "alph",
            "33" to "primal",
            "34" to "sp",
            "35" to "sp-full-art",
            "36" to "futuristic",
            "37" to "holo-pillars",
            "38" to "thirtieth-rgb",
            "39" to "team-rocket",
        )

    // Unversioned files' ids the site maps to today's (its legacyVariationMap and legacyRarityMap).
    private val LEGACY_VARIATIONS = mapOf("19" to "ultra-beast")
    private const val LEGACY_GOLD_STAR_RARITY = "6"
    private val LEGACY_RARITIES =
        listOf("5", "8", "11", "19").associateWith { "full-art" } +
            listOf("3", "9", "10", "15", "17", "18", "25").associateWith { "golden-full-art" } +
            mapOf("16" to "rainbow", "21" to "team-plasma-full-art", "24" to "team-plasma-full-art")

    private const val CUSTOM = "0"
    private const val NONE = "-1"

    private val REGULATION_MARKS = mapOf(NONE to "none", "1" to "ditto", "6" to "octagon", "7" to "rectangle")
    private val SET_ICONS = mapOf(NONE to "none", "42" to "rectangle")
    private val RARITY_ICONS = mapOf(NONE to "none", "1" to "common", "2" to "uncommon", "3" to "rare")
    private val ABILITY_BADGES = mapOf("1" to "ability", "2" to "poke-power", "3" to "poke-body")

    fun era(id: String?): String = BASE_SETS[id] ?: "scarlet-and-violet"

    fun kind(id: String?): CardKind = KINDS[id] ?: CardKind.POKEMON

    /** A design type's slug (`psychic`, `supporter`, `base`…). */
    fun type(id: String?): String? = TYPES[id]

    /** A type that is also an energy, for costs, weakness and resistance. */
    fun energy(id: String?): EnergyType? = EnergyType.parse(TYPES[id])

    fun subtype(id: String?): String? = SUBTYPES[id]

    /** The variation; in an unversioned ([legacy]) file, the gold-star rarity is today's gold-star variation. */
    fun variation(id: String?, rarityId: String?, legacy: Boolean = false): String? = when {
        legacy && rarityId == LEGACY_GOLD_STAR_RARITY -> "gold-star"
        legacy && id in LEGACY_VARIATIONS -> LEGACY_VARIATIONS[id]
        else -> VARIATIONS[id]
    }

    fun rarity(id: String?, legacy: Boolean = false): String? = if (legacy) LEGACY_RARITIES[id] ?: RARITIES[id] else RARITIES[id]

    fun isCustom(id: String?): Boolean = id == CUSTOM

    fun regulationMark(id: String?): String? = REGULATION_MARKS[id]

    fun setIcon(id: String?): String? = SET_ICONS[id]

    fun rarityIcon(id: String?): String? = RARITY_ICONS[id]

    fun abilityBadge(id: String?): String? = ABILITY_BADGES[id]

    /** Whether the site's name symbol pick is "none" (otherwise it's the design's own, or a custom picture). */
    fun isNoNameSymbol(id: String?): Boolean = id == NONE

    fun isNoTypeImage(id: String?): Boolean = id == null || id == NONE
}
