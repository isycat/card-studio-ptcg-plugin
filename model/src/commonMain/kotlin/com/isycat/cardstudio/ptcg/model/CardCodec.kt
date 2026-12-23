package com.isycat.cardstudio.ptcg.model

import com.charleskorn.kaml.SingleLineStringStyle
import com.charleskorn.kaml.Yaml
import com.charleskorn.kaml.YamlConfiguration
import com.charleskorn.kaml.YamlList
import com.charleskorn.kaml.YamlMap
import com.charleskorn.kaml.YamlNode
import com.charleskorn.kaml.YamlScalar
import com.isycat.cardstudio.kit.card.CardFiles
import com.isycat.cardstudio.kit.io.LocalFile
import com.isycat.cardstudio.kit.io.localFile
import com.isycat.cardstudio.kit.io.readText
import com.isycat.cardstudio.kit.io.writeThroughTemp
import com.isycat.cardstudio.kit.pictures.PictureSources

/**
 * Reads and writes `.ptcgcard` files: YAML of a [PtcgCard], with only what differs from the defaults written (the
 * design is always written in full).
 *
 * Because a file leaves defaults out, the defaults are part of the format: a format version's defaults never change.
 * `CardFormatTest` pins every default of the current version against a snapshot. To change a default (or rename or
 * reshape a field), bump [PtcgCard.CURRENT_VERSION] and add a step to [MIGRATIONS] that rewrites a file of the old
 * version into the new one, writing the old default out where the file relied on it. Only what a design draws for
 * itself ("the design's own" rule text, marks and layout) is meant to change under old files.
 *
 * Pictures are named as [PictureSources] says: by their files' whole paths, or by web addresses.
 */
object CardCodec :
    PictureSources(),
    CardFiles<PtcgCard> {
    private val yaml =
        Yaml(
            configuration =
            YamlConfiguration(
                encodeDefaults = false,
                strictMode = false,
                breakScalarsAt = Int.MAX_VALUE,
                // Quotes only where YAML needs them, so the file reads like the card.
                singleLineStringStyle = SingleLineStringStyle.PlainExceptAmbiguous,
            ),
        )

    override fun encode(card: PtcgCard): String = yaml.encodeToString(PtcgCard.serializer(), card.copy(version = PtcgCard.CURRENT_VERSION))
        // The version is the file's first line even though it's the default, so every file says what it is.
        .let { text -> if (text.startsWith("version:")) text else "version: ${PtcgCard.CURRENT_VERSION}\n$text" }
        .let { text -> if (text.endsWith("\n")) text else text + "\n" }

    override fun decode(text: String): PtcgCard {
        // Check the version before the shape, so a file from a newer plugin fails with a clear message, not a parse error.
        val root = runCatching { yaml.parseToYamlNode(text) }.getOrNull() as? YamlMap
        val version = root?.get<YamlScalar>("version")?.toInt()
        requireNotNull(version) { "Not a Pokémon card file: it has no version" }
        require(version <= PtcgCard.CURRENT_VERSION) {
            "This card was saved by a newer PTCG plugin (format $version); update the plugin to open it"
        }
        require(version >= 1) { "Not a Pokémon card file: format $version" }
        if (version == PtcgCard.CURRENT_VERSION) return yaml.decodeFromString(PtcgCard.serializer(), text)
        var node: YamlNode = root
        for (v in version until PtcgCard.CURRENT_VERSION) node = MIGRATIONS.getValue(v)(node)
        // migrated, it's a card of the current format
        return yaml.decodeFromYamlNode(PtcgCard.serializer(), node).copy(version = PtcgCard.CURRENT_VERSION)
    }

    /**
     * How a file of each older format becomes the next one: format n's step takes its tree and returns format n + 1's.
     * Format 2 adds [Misc.omitFrame], whose default (the frame whole) is what format 1 drew, so a format 1 file reads
     * as it is. Format 3 has it leave out the frame's outer border strip, where format 2's left out its face: what a
     * format 2 card asked for isn't that, so its flag is dropped and it's drawn whole. Format 3 also puts a picture
     * `over-border` over the frame's border strip; format 2's stayed under the border, as `over-face` does now. Format 4
     * adds the border strip's own opacity and colour ([Misc.stripOpacity] and the rest), whose defaults leave it as format
     * 3 drew it, so a format 3 file reads as it is.
     */
    private val MIGRATIONS: Map<Int, (YamlNode) -> YamlNode> = mapOf(
        1 to { node -> node },
        2 to { node -> renamedPlacement(withoutMisc(node, "omitFrame"), "over-border", "over-face") },
        3 to { node -> node },
    )

    // [node] (a card's tree) with each picture placed [from] placed [to].
    private fun renamedPlacement(node: YamlNode, from: String, to: String): YamlNode {
        val root = node as? YamlMap ?: return node
        val art = root.get<YamlList>("art") ?: return node
        val placed = art.items.map { item ->
            val layer = item as? YamlMap ?: return@map item
            YamlMap(
                layer.entries.mapValues { (k, v) ->
                    if (k.content == "placement" && (v as? YamlScalar)?.content == from) YamlScalar(to, v.path) else v
                },
                layer.path,
            )
        }
        return YamlMap(root.entries.mapValues { (k, v) -> if (k.content == "art") YamlList(placed, art.path) else v }, root.path)
    }

    // [node] (a card's tree) without [key] in its `misc`.
    private fun withoutMisc(node: YamlNode, key: String): YamlNode {
        val root = node as? YamlMap ?: return node
        val misc = root.get<YamlMap>("misc") ?: return node
        val kept = YamlMap(misc.entries.filterKeys { it.content != key }, misc.path)
        return YamlMap(root.entries.mapValues { (k, v) -> if (k.content == "misc") kept else v }, root.path)
    }

    /** [card] with every field written, defaults too: what the current format means by a file that leaves them out. */
    fun encodeWithDefaults(card: PtcgCard): String = Yaml(
        configuration =
        YamlConfiguration(
            encodeDefaults = true,
            breakScalarsAt = Int.MAX_VALUE,
            singleLineStringStyle = SingleLineStringStyle.PlainExceptAmbiguous,
        ),
    ).encodeToString(PtcgCard.serializer(), card)

    override fun read(file: LocalFile): PtcgCard = decode(file.readText())

    /** Writes [card] to [file] through a temporary file beside it, so a failed write never leaves half a card. */
    override fun write(card: PtcgCard, file: LocalFile) = writeThroughTemp(file, encode(card).encodeToByteArray())

    /** [card] with every picture path that's relative to [cardDir] (as cards saved before kept them) made whole. */
    override fun withWholePaths(card: PtcgCard, cardDir: LocalFile): PtcgCard {
        fun ArtLayer.whole() =
            if (isFile(source) && !isWhole(source)) localFile(cardDir, source)?.let { copy(source = pathFor(it)) } ?: this else this
        return card.copy(art = card.art.map { it.whole() }, evolvesFromArt = card.evolvesFromArt?.whole())
    }

    /** True when [path] names a file: not a web address, nor a pack picture (`effect:…`, `library:…`). */
    override fun isFile(path: String): Boolean = super.isFile(path) && !NAMED.containsMatchIn(path)

    private val NAMED = Regex("^[a-z]{2,}:")
}
