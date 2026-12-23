package com.isycat.cardstudio.ptcg.model

import com.isycat.cardstudio.kit.io.BundledFiles

/**
 * The generic overlays a card can wear: library effects, borders, foils and FX (`ptcg/effects.tsv`, built by
 * tools/effects/catalog.py). A card puts one on as a picture whose source is
 * `effect:<id>` ([source]); the picture itself is in the asset pack, at the effect's [Effect.path].
 *
 * Only the ones real cards print are [offered]; the rest are someone's own art, kept in [all] only so a card saved or
 * imported with one still shows it.
 */
object Effects {
    const val PREFIX = "effect:"

    enum class Group(val title: String) {
        EFFECT("Effects"),
        BORDER("Borders"),
        FOIL("Foils"),
    }

    data class Effect(
        val id: String,
        val name: String,
        val group: Group,
        /** Where its picture is in the asset pack. */
        val path: String,
        val width: Int,
        val height: Int,
        /** Where it goes: over or under the frame. */
        val placement: ArtPlacement,
        /** Who made it, when that's known. */
        val author: String,
        /** What real cards print that it reproduces, and where; empty when no real card does. */
        val printed: String = "",
    ) {
        val source: String get() = PREFIX + id

        /**
         * The effect as a picture on a card, placed as it's meant to be: in the middle, a full-card overlay covering
         * the card and a smaller picture as big against the card as against a 280px-wide editing window. A
         * foil covers the card.
         */
        fun layer(): ArtLayer {
            val shrink = minOf(1.0, CROP_WIDTH / width, CROP_HEIGHT / height)
            val contain = minOf(width * shrink / CROP_WIDTH, height * shrink / CROP_HEIGHT)
            return ArtLayer(source, placement = placement, scale = if (group == Group.FOIL) 1.0 else contain)
        }
    }

    val all: List<Effect> by lazy { load() }

    /** The ones to pick from: those that reproduce something real cards print. */
    val offered: List<Effect> by lazy { all.filter { it.printed.isNotEmpty() } }

    private val byId by lazy { all.associateBy { it.id } }
    private val byPath by lazy { all.associateBy { it.path } }

    /** The effect a picture's [source] names, or null when it isn't one. */
    fun of(source: String): Effect? = if (source.startsWith(PREFIX)) byId[source.removePrefix(PREFIX)] else null

    /** The effect whose picture is at [packPath] (`<host>/assets/…`), or null. */
    fun atPath(packPath: String): Effect? = byPath[packPath]

    private fun load(): List<Effect> {
        val text = BundledFiles.read("ptcg/effects.tsv")?.decodeToString()
        return text.orEmpty().lines().filter { it.isNotBlank() && !it.startsWith("#") }.mapNotNull(::parse)
    }

    /** A line of the catalogue: its columns are [Column]'s, in that order. */
    private fun parse(line: String): Effect? {
        val c = line.split('\t')
        fun cell(column: Column) = c.getOrElse(column.ordinal) { "" }
        val group = Group.entries.firstOrNull { it.name.equals(cell(Column.GROUP), ignoreCase = true) }
        val width = cell(Column.WIDTH).toIntOrNull()
        val height = cell(Column.HEIGHT).toIntOrNull()
        if (group == null || width == null || height == null) return null
        return Effect(
            id = cell(Column.ID),
            name = cell(Column.NAME),
            group = group,
            path = cell(Column.PATH),
            width = width,
            height = height,
            placement = ArtPlacement.entries.firstOrNull { it.slug == cell(Column.PLACEMENT) } ?: ArtPlacement.ABOVE_FRAME,
            author = cell(Column.AUTHOR),
            printed = cell(Column.PRINTED),
        )
    }

    private enum class Column { ID, NAME, GROUP, PATH, WIDTH, HEIGHT, PLACEMENT, AUTHOR, PRINTED }

    // A library picture is placed in a 280px-wide crop window of the card's shape, at its own size there
    // when it fits and shrunk to fit when it doesn't.
    private const val CARD_WIDTH = 745
    private const val CARD_HEIGHT = 1040
    private const val CROP_WIDTH = 280.0
    private const val CROP_HEIGHT = CROP_WIDTH * CARD_HEIGHT / CARD_WIDTH
}
