package com.isycat.cardstudio.ptcg.model.importers

import com.isycat.cardstudio.ptcg.model.Design
import com.isycat.cardstudio.ptcg.model.PtcgCard
import com.isycat.cardstudio.ptcg.model.decodeBase64
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull

/** Reads one web card maker's saved cards into a [PtcgCard]. */
interface CardImporter {
    /** The site, as the editor names it ("Imported from pokecardmaker.net"). */
    val siteName: String

    /** Whether [json] is one of this site's cards. */
    fun accepts(json: JsonObject): Boolean

    fun import(json: JsonObject): PtcgCard

    /** The card and the pictures it carries inside it, by the names its art sources use until they're saved as files. */
    fun importWithImages(json: JsonObject): ImportedImages = ImportedImages(import(json), emptyMap())
}

/** A card and the pictures that came inside its file. */
data class ImportedImages(val card: PtcgCard, val images: Map<String, ByteArray>)

/** A card read from another card maker, with the site it came from and the pictures its file carried. */
data class ImportedCard(val card: PtcgCard, val siteName: String, val images: Map<String, ByteArray> = emptyMap())

/** Every importer, and picking the one a file needs. */
object CardImporters {
    val all: List<CardImporter> = listOf(PokeCardGeneratorImporter, PokeCardMakerImporter)

    private val json = Json { ignoreUnknownKeys = true }

    /** Whether [text] looks like a card from one of the supported sites (a JSON object one of them accepts). */
    fun canImport(text: String): Boolean = parse(text)?.let { obj -> all.any { it.accepts(obj) } } == true

    /** The card in [text], a file saved by one of the supported sites. Fails with a message naming what it is not. */
    fun import(text: String): ImportedCard {
        val obj = requireNotNull(parse(text)) { "Not a card: the file isn't JSON" }
        val importer = requireNotNull(all.firstOrNull { it.accepts(obj) }) {
            "Not a card from ${all.joinToString(" or ") { it.siteName }}"
        }
        val (card, images) = importer.importWithImages(obj)
        return ImportedCard(card, importer.siteName, images)
    }

    private fun parse(text: String): JsonObject? = runCatching { json.parseToJsonElement(text.trim()) }.getOrNull() as? JsonObject
}

// Lenient readers: both sites write numbers as strings or numbers, and leave unset choices null.

internal fun JsonObject.string(key: String): String? = (this[key] as? JsonPrimitive)?.takeUnless { it is JsonNull }?.contentOrNull

internal fun JsonObject.boolean(key: String): Boolean? = (this[key] as? JsonPrimitive)?.booleanOrNull

/** A choice stored as `{"value": "…", "label": "…"}`, or a plain string; its value. */
internal fun JsonObject.choice(key: String): String? = when (val element: JsonElement? = this[key]) {
    is JsonObject -> element.string("value")
    is JsonPrimitive -> element.takeUnless { it is JsonNull }?.contentOrNull
    else -> null
}?.takeIf { it.isNotBlank() }

internal fun JsonObject.strings(key: String): List<String> =
    (this[key] as? JsonArray)?.mapNotNull { (it as? JsonPrimitive)?.takeUnless { p -> p is JsonNull }?.contentOrNull }.orEmpty()

/** "illus. isycat" as "isycat": the card prints its own "Illus." label. */
internal fun String.removeIllustratorPrefix(): String =
    trim().replace(Regex("^(illus(trat(ed by|or))?\\.?:?)\\s*", RegexOption.IGNORE_CASE), "")

/**
 * Text with the line breaks people typed to make a web maker wrap where they wanted, joined back up: this plugin wraps
 * text itself. A blank line still separates paragraphs.
 */
internal fun String.unwrapHardBreaks(): String = replace("\r\n", "\n")
    .split(Regex("\n\\s*\n"))
    .joinToString("\n\n") { paragraph -> paragraph.split('\n').joinToString(" ") { it.trim() }.replace(Regex(" {2,}"), " ").trim() }

/** `#RRGGBB00`-style colours with no opacity, which both sites use for "no background". */
internal fun String.isTransparentColour(): Boolean =
    trim().let { it.length == RGBA_LENGTH && it.startsWith("#") && it.endsWith("00") } || isBlank()

/** `#RRGGBBAA`. */
private const val RGBA_LENGTH = 9

/**
 * The pictures a card file carries: each embedded one (a data URL) is kept under a file name of its own until the card
 * is saved beside them, and web addresses are kept as they are.
 */
internal class Pictures {
    val files = linkedMapOf<String, ByteArray>()

    /** The source a picture saved as `{src, file: {name}}` goes by, or null when it has none. */
    fun add(image: JsonObject?): String? {
        val src = image?.string("src")?.takeIf { it.isNotBlank() } ?: return null
        if (!src.startsWith("data:")) return src
        val bytes = decodeBase64(src.substringAfter("base64,", "")) ?: return null
        val name = uniqueName((image["file"] as? JsonObject)?.string("name")?.substringAfterLast('/') ?: "picture.png")
        files[name] = bytes
        return name
    }

    private fun uniqueName(name: String): String {
        if (name !in files) return name
        val stem = name.substringBeforeLast('.')
        val ext = name.substringAfterLast('.', "png")
        return generateSequence(2) { it + 1 }.map { "$stem-$it.$ext" }.first { it !in files }
    }
}

/** The words a design prints before every card's name ("Mega " on a Mega ex), which the web makers save in the name. */
internal fun nameTextBeforeDefault(design: Design): String? = when {
    design.subtype?.startsWith("ex-mega") == true -> "Mega "
    design.subtype == "mega" && design.rarity == "primal" -> "Primal "
    else -> null
}
