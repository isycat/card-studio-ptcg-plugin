package com.isycat.cardstudio.ptcg.render.layout

import com.isycat.cardstudio.ptcg.model.CardKind
import com.isycat.cardstudio.ptcg.model.Design
import com.isycat.cardstudio.ptcg.model.EraDefaults
import com.isycat.cardstudio.ptcg.model.PTCG_FILES
import com.isycat.cardstudio.ptcg.model.PtcgCard
import com.isycat.cardstudio.ptcg.model.Slugs
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.concurrent.Volatile

/**
 * The design catalogue (`ptcg/designs/catalog.json`, converted by `tools/designs/convert.py`) and the
 * list of designs it offers (`ptcg/designs/designs.tsv`): which frames exist, the styles each one lays its card out with,
 * and where its frame picture is. Our own corrections, where the site's layout drifts from the printed cards
 * (`ptcg/fixes.json`, each with what was measured), are merged over the site's styles.
 */
class DesignCatalog(private val root: JsonObject, designRows: List<List<String>>, fixes: JsonObject = Styles.EMPTY_OBJECT) {
    /** A design's choices as the site's ids, with the small marks' picks: what its styles are merged from. */
    data class Ids(
        val baseSetId: String,
        val supertypeId: String,
        val typeId: String,
        val dualTypeId: String? = null,
        val subtypeId: String? = null,
        val variationId: String? = null,
        val rarityId: String? = null,
        val regulationMarkId: String? = null,
        val setIconId: String? = null,
        val rarityIconId: String? = null,
        val typeImageId: String? = null,
        val nameSymbolId: String? = null,
        /** The ids of the design whose frame this one borrows ([borrowedFrame]), when it has none of its own. */
        val frame: Ids? = null,
    )

    /** One of the designs the site offers. */
    data class Entry(val design: Design)

    val designs: List<Design> =
        designRows.map { r ->
            Design(
                era = r[0],
                kind = kindOf(r[1]),
                type = r[2],
                dualType = r[3].ifEmpty { null },
                subtype = r[4].ifEmpty { null },
                variation = r[5].ifEmpty { null },
                rarity = r[6].ifEmpty { null },
            )
        }

    private val designSet = designs.toHashSet()

    /** A correction: the styles it sets, on the designs whose ids match one of [where]'s for every key. */
    private class Fix(val where: Map<String, Set<String>>, val styles: JsonObject)

    private val fixes: List<Fix> by lazy {
        (fixes["fixes"] as? JsonArray).orEmpty().map { f ->
            val o = f.jsonObject
            // Each key names one slug, or a list of them.
            val where = (o["where"] as? JsonObject).orEmpty().mapValues { (k, v) ->
                val slugs = (v as? JsonArray)?.map { it.jsonPrimitive.content } ?: listOf(v.jsonPrimitive.content)
                slugs.map { slug ->
                    val id = if (k == "kind") idOf("supertypes", slug) else idOf(FIX_CATEGORIES.getValue(k), slug)
                    id ?: error("fixes.json: no $k \"$slug\"")
                }.toSet()
            }
            Fix(where, o["styles"]!!.jsonObject)
        }
    }

    private fun Fix.matches(ids: Ids) = where.all { (k, allowed) ->
        when (k) {
            "era" -> ids.baseSetId
            "kind" -> ids.supertypeId
            "type" -> ids.typeId
            "subtype" -> ids.subtypeId
            "variation" -> ids.variationId
            else -> ids.rarityId
        } in allowed
    }

    private fun category(name: String): JsonObject = root[name]?.jsonObject ?: Styles.EMPTY_OBJECT

    private fun node(category: String, id: String?): JsonObject? = id?.let { category(category)[it] as? JsonObject }

    private val slugToId = HashMap<String, Map<String, String>>()

    /** The id of the [category] choice whose slug (in kebab case) is [slug]. */
    fun idOf(category: String, slug: String?): String? {
        if (slug == null) return null
        val map =
            slugToId.getOrPut(category) {
                category(category).entries.associate { (id, n) ->
                    Slugs.kebab((n.jsonObject["slug"] as? JsonPrimitive)?.content.orEmpty()) to
                        id
                }
            }
        return map[slug]
    }

    /** The camelCase slug the site uses in paths for [category]'s [id]. */
    fun siteSlug(category: String, id: String?): String? = node(category, id)?.let { (it["slug"] as? JsonPrimitive)?.content }

    /** What the site calls a choice, for the editor's lists. */
    fun displayName(category: String, slug: String?): String? =
        node(category, idOf(category, slug))?.let { (it["displayName"] as? JsonPrimitive)?.content }

    /** A smaller line the site shows under an era's name (`ex, Mega ex, ex Tera`). */
    fun subLabel(era: String): String? = node("baseSets", idOf("baseSets", era))?.let { (it["subLabel"] as? JsonPrimitive)?.content }

    /** The eras, in the site's order. */
    val eras: List<String> get() = category("baseSets").values.map { Slugs.kebab((it.jsonObject["slug"] as JsonPrimitive).content) }

    /** True when the site offers exactly [design]. */
    fun exists(design: Design) = design in designSet

    /**
     * The design nearest [design] that the site offers: the same where it can be, giving up the rarity, then the
     * variation, the subtype, the second type and the type, in that order, and the kind and era last.
     */
    fun normalise(design: Design): Design {
        if (design in designSet) return design
        val sameEra = designs.filter { it.era == design.era }.ifEmpty { designs.filter { it.era == Design.DEFAULT_ERA } }
        val candidates = sameEra.filter { it.kind == design.kind }.ifEmpty { sameEra }
        return candidates.maxBy { d ->
            (if (d.type == design.type) 32 else 0) +
                (if (d.subtype == design.subtype) 16 else 0) +
                (if (d.dualType == design.dualType) 8 else 0) +
                (if (d.variation == design.variation) 4 else 0) +
                (if (d.rarity == design.rarity) 2 else 0) +
                // Plainer designs first among equals: no variation or rarity, and no second type.
                (if (d.variation == null && d.rarity == null && d.dualType == null) 1 else 0)
        }
    }

    /**
     * The offered design whose frame [design] borrows when no card has exactly it, as a Mega ex on the 30th Futuristic
     * frame: the nearest one of the same era, kind and type with its variation and rarity, at the same stage and of the
     * same kind (ex) where there is one. Null when [design] is offered itself, has no variation or rarity to borrow, or nothing has them.
     */
    fun borrowedFrame(design: Design): Design? {
        if (design in designSet || (design.variation == null && design.rarity == null)) return null
        return designs.filter {
            it.era == design.era && it.kind == design.kind && it.type == design.type &&
                it.variation == design.variation && it.rarity == design.rarity
        }.maxByOrNull { d ->
            (if (d.subtype == design.subtype) 16 else 0) +
                (if (stageOf(d.subtype) == stageOf(design.subtype)) 8 else 0) +
                // A Mega ex is nearer an ex than a plain Pokémon: the same rule box.
                (if (d.subtype?.substringBefore('-') == design.subtype?.substringBefore('-')) 4 else 0) +
                (if (d.dualType == design.dualType) 2 else 0) +
                (if (d.dualType == null) 1 else 0)
        }
    }

    /**
     * [design] as it's drawn: itself when it's offered or can borrow a frame ([borrowedFrame]), so any look goes with
     * any stage and mechanic; otherwise the nearest offered design ([normalise]).
     */
    fun resolve(design: Design): Design {
        if (design in designSet) return design
        val forced = normalise(design.copy(variation = null, rarity = null)).copy(variation = design.variation, rarity = design.rarity)
        return if (forced in designSet || borrowedFrame(forced) != null) forced else normalise(design)
    }

    /** What [design] is drawn as where no card has it ([resolve], [borrowedFrame]), in words; null when it is offered itself. */
    fun shownFor(design: Design): String? {
        if (design in designSet) return null
        val drawn = resolve(design).let { borrowedFrame(it) ?: it }
        return listOfNotNull(
            displayName("baseSets", drawn.era),
            displayName("types", drawn.type),
            displayName("types", drawn.dualType),
            displayName("subtypes", drawn.subtype),
            displayName("variations", drawn.variation),
            displayName("rarities", drawn.rarity),
        ).joinToString(", ")
    }

    /** The ids for [card]'s design ([resolve]d) and its marks. */
    fun ids(card: PtcgCard): Ids {
        val d = resolve(card.design)
        val era = EraDefaults.of(d.era)
        val misc = card.misc
        val typeId = idOf("types", d.type) ?: "11"
        val typeImage =
            when (val s = misc.typeSymbol) {
                null -> if (d.kind == CardKind.POKEMON && typeId.toInt() in 1..11) typeId else "-1"
                "none" -> "-1"
                else -> idOf("typeImages", s) ?: "0"
            }
        return Ids(
            baseSetId = idOf("baseSets", d.era) ?: "3",
            supertypeId = idOf("supertypes", kindSlug(d.kind)) ?: "1",
            typeId = typeId,
            dualTypeId = idOf("types", d.dualType),
            subtypeId = idOf("subtypes", d.subtype),
            variationId = idOf("variations", d.variation),
            rarityId = idOf("rarities", d.rarity),
            regulationMarkId = markId(misc.regulationMark ?: era.regulationMark, REGULATION_MARKS),
            setIconId = markId(misc.setSymbol ?: era.setSymbol, SET_ICONS),
            rarityIconId = markId(misc.raritySymbol ?: era.raritySymbol, RARITY_ICONS),
            typeImageId = typeImage,
            nameSymbolId =
            when (misc.nameSymbol) {
                null -> "1"
                "none" -> "-1"
                else -> "0"
            },
            frame = borrowedFrame(d)?.let { ids(card.copy(design = it)) },
        )
    }

    private fun markId(pick: String, ids: Map<String, String>): String = ids[pick] ?: "0"

    /** The site's `mergeStyles`: the base styles, then each choice's own and the design tree's, then the marks'. */
    fun styles(ids: Ids): Styles {
        val baseSet = node("baseSets", ids.baseSetId)
        val supertype = node("supertypes", ids.supertypeId)
        val type = node("types", ids.typeId)
        val subtype = node("subtypes", ids.subtypeId)
        val variation = node("variations", ids.variationId)
        val rarity = node("rarities", ids.rarityId)
        val stNode = baseSet?.obj("supertypes")?.obj(ids.supertypeId)
        val typeNode = stNode?.obj("types")?.obj(ids.typeId)
        val dualNode = ids.dualTypeId?.let { typeNode?.obj("dualTypes")?.obj(it) }
        val subNode = ids.subtypeId?.let { (if (dualNode != null) dualNode.obj("subtypes") else typeNode?.obj("subtypes"))?.obj(it) }
        // A borrowed frame brings its own look's styles (the 30th frames' text colours), as the design has none.
        val borrowed = ids.frame?.let { lookNodes(it) }
        val varNode = ids.variationId?.let { (if (subNode != null) subNode.obj("variations") else typeNode?.obj("variations"))?.obj(it) }
            ?: borrowed?.first
        val rarNode = ids.rarityId?.let { (varNode ?: subNode ?: typeNode)?.obj("rarities")?.obj(it) } ?: borrowed?.second
        val layers =
            listOf(
                baseSet, supertype, stNode, type, typeNode, dualNode, subtype, subNode, variation, varNode, rarity, rarNode,
                node("regulationMarks", ids.regulationMarkId),
                node("setIcons", ids.setIconId),
                node("rarityIcons", ids.rarityIconId),
                node("nameSymbols", ids.nameSymbolId),
                node("typeImages", ids.typeImageId),
            )
        var merged = root["baseStyles"]?.jsonObject ?: Styles.EMPTY_OBJECT
        for (layer in layers) {
            val s = layer?.obj("styles") ?: continue
            merged = Styles.merge(merged, s)
        }
        for (fix in fixes) if (fix.matches(ids)) merged = Styles.merge(merged, fix.styles)
        // The symbol after the name is the card's mechanic's (Mega ex), not the one the borrowed frame's card has.
        if (borrowed != null) merged = withNameSymbol(merged, ownNameSymbol(ids, subtype, subNode))
        // Picking no name symbol, or a custom one, drops the design's symbol after the name.
        if (ids.nameSymbolId == "-1" || ids.nameSymbolId == "0") {
            val name = merged["name"] as? JsonObject
            if (name != null) merged = JsonObject(merged + ("name" to JsonObject(name - "surnameSymbol")))
        }
        val styles = Styles(merged)
        val typeImageId = ids.typeImageId
        if (typeImageId != null && typeImageId.toIntOrNull()?.let { it in 1..11 } == true) {
            val src = styles["typeIcons"]["map"].str(typeImageId)
            if (src != null) {
                return styles.merged(JsonObject(mapOf("typeImage" to JsonObject(mapOf("src" to JsonPrimitive(src))))))
            }
        }
        return styles
    }

    /** The variation and rarity nodes of [ids]'s design tree: the styles its look adds for its stage. */
    private fun lookNodes(ids: Ids): Pair<JsonObject?, JsonObject?> {
        val typeNode = node("baseSets", ids.baseSetId)?.obj("supertypes")?.obj(ids.supertypeId)?.obj("types")?.obj(ids.typeId)
        val dualNode = ids.dualTypeId?.let { typeNode?.obj("dualTypes")?.obj(it) }
        val subNode = ids.subtypeId?.let { (dualNode ?: typeNode)?.obj("subtypes")?.obj(it) }
        val varNode = ids.variationId?.let { (subNode ?: typeNode)?.obj("variations")?.obj(it) }
        val rarNode = ids.rarityId?.let { (varNode ?: subNode ?: typeNode)?.obj("rarities")?.obj(it) }
        return varNode to rarNode
    }

    /** The symbol after the name that [ids]'s own subtype gives it (`exSVMega.png`), or null for none. */
    private fun ownNameSymbol(ids: Ids, subtype: JsonObject?, subNode: JsonObject?): JsonObject? =
        listOfNotNull(subNode, subtype).firstNotNullOfOrNull { n -> n.obj("styles")?.obj("name")?.obj("surnameSymbol") }
            .takeUnless { ids.nameSymbolId == "-1" || ids.nameSymbolId == "0" }

    private fun withNameSymbol(styles: JsonObject, symbol: JsonObject?): JsonObject {
        val name = styles["name"] as? JsonObject ?: return styles
        val named = if (symbol == null) name - "surnameSymbol" else name + ("surnameSymbol" to symbol)
        return JsonObject(styles + ("name" to JsonObject(named)))
    }

    /** The frame picture's address for [ids] on the picture server. */
    fun templateUrl(ids: Ids): String {
        ids.frame?.let { return templateUrl(it) }
        val sb = StringBuilder(CDN).append("/web/pokecardmaker/assets/cards/baseSets/").append(siteSlug("baseSets", ids.baseSetId))
        sb.append("/supertypes/").append(siteSlug("supertypes", ids.supertypeId))
        sb.append("/types/").append(siteSlug("types", ids.typeId))
        ids.dualTypeId?.let { sb.append("/dualTypes/").append(siteSlug("types", it)) }
        ids.subtypeId?.let { sb.append("/subtypes/").append(siteSlug("subtypes", it)) }
        ids.variationId?.let { sb.append("/variations/").append(siteSlug("variations", it)) }
        ids.rarityId?.let { sb.append("/rarities/").append(siteSlug("rarities", it)) }
        return sb.append(".png").toString()
    }

    /** The era's own picture for a mark ([which]: `setIcon` or `rarityIcon`), as a library asset id, if it has one. */
    fun eraAsset(design: Design, which: String): String? {
        if (which == "rarityIcon" && design.rarity == "thirtieth-rgb") return "cmucf14qd000ilwgzqwpxo2mp"
        return ERA_ASSETS[design.era]?.get(which)
    }

    private fun JsonObject.obj(key: String): JsonObject? = this[key] as? JsonObject

    companion object {
        const val CDN = "https://cdn.customcardmaker.net"

        private val STAGE = Regex("(basic|stage-1|stage-2)$")

        /** The stage a subtype is at (`ex-mega-stage-1` is at `stage-1`), or null when it has none. */
        private fun stageOf(subtype: String?): String? = subtype?.let { STAGE.find(it)?.value }

        /** The site's card size, in its pixels: every layout number is in these. */
        const val CARD_WIDTH = 745.0
        const val CARD_HEIGHT = 1040.0

        private val FIX_CATEGORIES =
            mapOf("era" to "baseSets", "type" to "types", "subtype" to "subtypes", "variation" to "variations", "rarity" to "rarities")

        private val REGULATION_MARKS = mapOf("none" to "-1", "ditto" to "1", "octagon" to "6", "rectangle" to "7")
        private val SET_ICONS = mapOf("none" to "-1", "rectangle" to "42")
        private val RARITY_ICONS = mapOf("none" to "-1", "common" to "1", "uncommon" to "2", "rare" to "3")

        private val ERA_ASSETS =
            mapOf(
                "pocket" to mapOf("rarityIcon" to "cmkp8ornm000amsbipiux8ikz"),
                "sword-and-shield" to mapOf("setIcon" to "cmkr0obdp0037msnq5azx9qtd"),
                "sun-and-moon" to mapOf("setIcon" to "cmkr0obdo002nmsnq6a5n1rhf"),
                "x-and-y-black-and-white" to mapOf("setIcon" to "cmkr0obdo0026msnqackj73kb"),
                "heart-gold-and-soul-silver" to mapOf("setIcon" to "cmkr0obdn001mmsnq7vcj6yri"),
                "diamond-and-pearl" to mapOf("setIcon" to "cmkr0obdn0016msnq8gh1hidb"),
                "ex" to mapOf("setIcon" to "cmkr0obdm000omsnql619rfdf"),
                "ex-e-card" to mapOf("setIcon" to "cmkr0obdm000hmsnqpk1r7kw6"),
            )

        fun kindSlug(kind: CardKind) = when (kind) {
            CardKind.POKEMON -> "pokemon"
            CardKind.TRAINER -> "trainer"
            CardKind.ENERGY -> "energy"
        }

        fun kindOf(slug: String) = when (slug) {
            "trainer" -> CardKind.TRAINER
            "energy" -> CardKind.ENERGY
            else -> CardKind.POKEMON
        }

        private const val CATALOG = "ptcg/designs/catalog.json"
        private const val DESIGNS = "ptcg/designs/designs.tsv"
        private const val LINES_AT_ONCE = 1000

        // The catalogue's tree, when [load] has parsed it.
        @Volatile
        private var tree: JsonObject? = null

        // The rows of [DESIGNS], when [load] has read them.
        @Volatile
        private var designs: List<List<String>>? = null

        private fun rows(lines: List<String>): List<List<String>> = lines.filter { it.isNotBlank() && !it.startsWith("#") }.map { line ->
            line.split('\t').let { it + List(7 - it.size) { "" } }
        }

        /** Parses the [bundled] catalogue in pieces, with a [pause] before each, so its first use has none of it to do. */
        suspend fun load(pause: suspend () -> Unit) {
            tree = JsonPieces.parse(PTCG_FILES.read(CATALOG)!!, pause)
            pause()
            designs = PTCG_FILES.read(DESIGNS)!!.decodeToString().lines().chunked(LINES_AT_ONCE).flatMap {
                pause()
                rows(it)
            }
            pause()
            bundled
        }

        /** The catalogue bundled under `ptcg/designs/`. */
        val bundled: DesignCatalog by lazy {
            val rows = designs ?: rows(PTCG_FILES.read(DESIGNS)!!.decodeToString().lines())
            val fixes =
                PTCG_FILES.read("ptcg/fixes.json")?.let { Json.parseToJsonElement(it.decodeToString()).jsonObject }
            DesignCatalog(
                tree ?: Json.parseToJsonElement(PTCG_FILES.read(CATALOG)!!.decodeToString()).jsonObject,
                rows,
                fixes ?: Styles.EMPTY_OBJECT,
            )
        }
    }
}
