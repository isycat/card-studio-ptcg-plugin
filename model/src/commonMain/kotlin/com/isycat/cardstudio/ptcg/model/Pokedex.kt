package com.isycat.cardstudio.ptcg.model

import com.isycat.cardstudio.kit.io.BundledFiles

/**
 * Every Pokémon, with its regional and other lasting forms (`ptcg/pokedex.tsv`, built by tools/pokedex/pokedex.py from
 * PokeAPI's data), for the evolves-from picture: real cards show the official artwork of the Pokémon they evolve from,
 * so a card names it by [Entry.source] (`pokemon:lampent`) and the editor fetches the picture.
 */
object Pokedex {
    const val PREFIX = "pokemon:"

    /**
     * One Pokémon or form: its [id] (`raichu-alola`), the number of its [artwork], its national [dex] number and the
     * [name] cards print (`Alolan Raichu`).
     */
    data class Entry(val id: String, val artwork: Int, val dex: Int, val name: String) {
        val source: String get() = PREFIX + id
    }

    val all: List<Entry> by lazy { load() }

    private val byId by lazy { all.associateBy { it.id } }
    private val byKey by lazy { all.reversed().associateBy { key(it.name) } }

    /** The entry [id] names, or null. */
    fun of(id: String): Entry? = byId[id]

    /** The entry a picture's [source] (`pokemon:lampent`) names, or null when it isn't one. */
    fun ofSource(source: String): Entry? = if (source.startsWith(PREFIX)) of(source.removePrefix(PREFIX)) else null

    /** The Pokémon called [name], ignoring case, accents and spacing (`flabebe`, `mr mime`), or null. */
    fun named(name: String): Entry? = key(name).takeIf { it.isNotEmpty() }?.let(byKey::get)

    /**
     * Up to [limit] Pokémon for what's typed so far: names that start with it first (species before their forms, in
     * Pokédex order), then names with a word that starts with it (`raichu` finds Alolan Raichu), then the rest that
     * contain it.
     */
    fun search(typed: String, limit: Int): List<Entry> {
        val query = key(typed)
        if (query.isEmpty()) return emptyList()
        val words = all.filter { e -> words(e.name).any { it.startsWith(query) } }
        val starting = words.filter { key(it.name).startsWith(query) }
        val containing = all.filter { query in key(it.name) }
        return (starting + words + containing).distinct().take(limit)
    }

    /** [text] lower case, without accents, spaces or punctuation: what names are compared by. */
    private fun key(text: String): String = words(text).joinToString("")

    private fun words(text: String): List<String> = decomposed(text).replace(MARKS, "").lowercase()
        .replace("♀", " f").replace("♂", " m")
        .split(NOT_LETTERS).filter { it.isNotEmpty() }

    private fun load(): List<Entry> {
        val text = BundledFiles.read("ptcg/pokedex.tsv")?.decodeToString()
        return text.orEmpty().lines().filter { it.isNotBlank() && !it.startsWith("#") }.mapNotNull { line ->
            val c = line.split('\t')
            val artwork = c.getOrNull(1)?.toIntOrNull()
            val dex = c.getOrNull(2)?.toIntOrNull()
            if (c.size < COLUMNS || artwork == null || dex == null) null else Entry(c[0], artwork, dex, c[COLUMNS - 1])
        }
    }

    private const val COLUMNS = 4
    private val MARKS = Regex("\\p{M}+")
    private val NOT_LETTERS = Regex("[^\\p{L}\\p{N}]+")
}
