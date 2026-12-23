package com.isycat.cardstudio.ptcg.model

/**
 * The rarity symbols real cards of each era print, as [Misc.raritySymbol] values, each with its name: the three shapes
 * the designs draw themselves (`common`, `uncommon`, `rare`), and the asset pack's pictures of the rest
 * (`library:<id>`, from its `library.tsv`, named as it names them).
 */
object RaritySymbols {
    /** A rarity symbol: its [value] in [Misc.raritySymbol], and its [name]. */
    class Symbol(val value: String, val name: String)

    val COMMON = Symbol("common", "Common")
    val UNCOMMON = Symbol("uncommon", "Uncommon")
    val RARE = Symbol("rare", "Rare")

    private fun picture(id: String, name: String) = Symbol("$LIBRARY$id", name)

    private val PROMO = picture("cmkp8ornm000cmsbi9ehuav9v", "Promo")
    private val DOUBLE_RARE = picture("cmkp8ornl0003msbixri9kn0h", "Double Rare")
    private val ULTRA_RARE = picture("cmkp8ornm000kmsbi7ehwk1s9", "Ultra Rare")
    private val ILLUSTRATION_RARE = picture("cmkp8ornm0009msbiwjl9o7ec", "Illustration Rare")
    private val SPECIAL_ILLUSTRATION_RARE = picture("cmkp8ornm000fmsbi00dp01g4", "Special Illustration Rare")
    private val HYPER_RARE = picture("cmkp8ornm0008msbiklqa00oj", "Hyper Rare")
    private val GOLDEN_MEGA = picture("cmkp8ornl0007msbir1p4e6m2", "Golden Mega")
    private val SHINY = picture("cmkp8ornm000emsbi5zolpozr", "Shiny")
    private val DOUBLE_SHINY = picture("cmkp8ornl0004msbiay7eraji", "Double Shiny")
    private val ACE_SPEC = picture("cmkp8ornl0000msbiyhifqlt2", "Ace Spec")
    private val AMAZING_RARE = picture("cmkp8ornl0001msbi5yrjvu68", "Amazing Rare")
    private val THIRTIETH = picture("cmucf14qd000ilwgzqwpxo2mp", "30th RGB")
    private val ONE_DIAMOND = picture("cmkp8ornm000amsbipiux8ikz", "One Diamond")
    private val TWO_DIAMONDS = picture("cmkp8ornm000imsbistk10wmz", "Two Diamonds")
    private val THREE_DIAMONDS = picture("cmkp8ornm000gmsbi9rjyzv2q", "Three Diamonds")
    private val FOUR_DIAMONDS = picture("cmkp8ornl0005msbi3odfjuyw", "Four Diamonds")
    private val ONE_STAR = picture("cmkp8ornm000bmsbi8kj6h8xl", "One Star")
    private val TWO_STARS = picture("cmkp8ornm000jmsbiqxecfrpz", "Two Stars")
    private val THREE_STARS = picture("cmkp8ornm000hmsbi5id6syyw", "Three Stars")
    private val CROWN = picture("cmkp8ornl0002msbidrxtiigh", "Crown")

    private val SHAPES = listOf(COMMON, UNCOMMON, RARE)

    private val BY_ERA: Map<String, List<Symbol>> =
        mapOf(
            "scarlet-and-violet" to SHAPES + listOf(
                DOUBLE_RARE,
                ULTRA_RARE,
                ILLUSTRATION_RARE,
                SPECIAL_ILLUSTRATION_RARE,
                HYPER_RARE,
                SHINY,
                DOUBLE_SHINY,
                ACE_SPEC,
                GOLDEN_MEGA,
                THIRTIETH,
                PROMO,
            ),
            "sword-and-shield" to SHAPES + listOf(AMAZING_RARE, PROMO),
            "pocket" to listOf(
                ONE_DIAMOND,
                TWO_DIAMONDS,
                THREE_DIAMONDS,
                FOUR_DIAMONDS,
                ONE_STAR,
                TWO_STARS,
                THREE_STARS,
                CROWN,
                SHINY,
                DOUBLE_SHINY,
            ),
        )

    // Every symbol any era prints, by its value.
    private val ALL: Map<String, Symbol> = (SHAPES + BY_ERA.values.flatten()).associateBy { it.value }

    // pokecardgenerator's rarity names for the symbols it has pictures of.
    private val GENERATOR: Map<String, Symbol> =
        mapOf(
            "double-rare" to DOUBLE_RARE,
            "ultra-rare" to ULTRA_RARE,
            "illustration-rare" to ILLUSTRATION_RARE,
            "special-illustration-rare" to SPECIAL_ILLUSTRATION_RARE,
            "hyper-rare" to HYPER_RARE,
            "shiny-rare" to SHINY,
            "shiny-ultra-rare" to DOUBLE_SHINY,
            "ace-spec-rare" to ACE_SPEC,
            "amazing-rare" to AMAZING_RARE,
            "promo" to PROMO,
        )

    /** The symbols real cards of [era] print, commonest first: the three shapes, where the era has no others. */
    fun of(era: String): List<Symbol> = BY_ERA[era] ?: SHAPES

    /**
     * The symbol [value] names, of any era (or pokecardgenerator's picture of one, `…/rarity-<name>.webp`, as cards
     * imported before kept them), or null when it isn't one (a picture file of the card's own).
     */
    fun named(value: String): Symbol? = ALL[value] ?: GENERATOR_PICTURE.find(value)?.groupValues?.get(1)?.let(GENERATOR::get)

    /** The symbol pokecardgenerator calls [rarity], or null when it has no picture of it here. */
    fun ofGenerator(rarity: String): Symbol? = GENERATOR[rarity]

    private const val LIBRARY = "library:"
    private val GENERATOR_PICTURE = Regex("""/rarity-([a-z-]+)\.webp$""")
}
