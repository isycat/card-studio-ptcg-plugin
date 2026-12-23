package com.isycat.cardstudio.ptcg.render

import com.isycat.cardstudio.kit.io.BundledFiles
import kotlin.concurrent.Volatile

/**
 * The copyright line along the bottom of a frame picture (`©2023 Pokémon / Nintendo / Creatures / GAME FREAK`). The
 * frames print it, but the frame layers the plugin draws come without it (taken out offline, by :render:splitFrames),
 * and the plugin draws the line itself, as text the card can change
 * ([com.isycat.cardstudio.ptcg.model.CardElement.COPYRIGHT]), in the frame's own wording, colour and place ([of]).
 *
 * What each Scarlet & Violet frame prints is in `ptcg/designs/copyright.tsv`, made by tools/copyright/catalog.py from
 * the frames; the older eras' lines are in `ptcg/designs/copyright-older.tsv`, made by tools/frames/marks.py.
 */
object CopyrightLine {
    /**
     * A frame's line: its year, in [colour], centred on [middle] with its baseline at [baseline] (card units), written
     * `© 2024 … GAMEFREAK` ([spaced]) or `©2023 … GAME FREAK`, or as [words] when the frame prints other words (the
     * older eras), at [size], semi-[bold] or not, on the frame's band or on nothing ([clear]), and [stretch] times as
     * wide as the font sets it.
     */
    class Line(
        val year: Int,
        val colour: String,
        val middle: Double,
        val baseline: Double,
        val spaced: Boolean = false,
        val bold: Boolean = false,
        val clear: Boolean = false,
        val stretch: Double = 1.0,
        val words: String? = null,
        val size: Double = SIZE,
    ) {
        val text: String get() = words ?: if (spaced) "© $year $OWNERS_SPACED" else "©$year $OWNERS"
    }

    /** The line printed in the frame picture at [src] (an address or path ending in the asset pack's `cards/…`), if known. */
    fun of(src: String): Line? = lines[src.substringAfter(CARDS, "")]

    // The lines, when [load] has read them.
    @Volatile
    private var loaded: Map<String, Line>? = null

    /** Reads the lines a piece at a time, with a [pause] before each, so the first [of] doesn't. */
    suspend fun load(pause: suspend () -> Unit) {
        val found = HashMap<String, Line>()
        for ((name, line) in FILES) {
            pause()
            for (rows in rows(name).chunked(LINES_AT_ONCE)) {
                pause()
                rows.associateTo(found) { row -> row.split('\t').let { it[0] to line(it) } }
            }
        }
        loaded = found
    }

    private const val CARDS = "/assets/cards/"
    private const val OWNERS = "Pokémon / Nintendo / Creatures / GAME FREAK"
    private const val SIZE = 13.0
    private const val OWNERS_SPACED = "Pokémon / Nintendo / Creatures / GAMEFREAK"

    private fun rows(name: String): List<String> = BundledFiles.read("ptcg/designs/$name")?.decodeToString()?.lines().orEmpty()
        .filterNot { it.startsWith("#") || it.isBlank() }

    private val lines: Map<String, Line> by lazy {
        loaded ?: FILES.flatMap { (name, line) -> rows(name).map { row -> row.split('\t').let { it[0] to line(it) } } }.toMap()
    }

    private fun scarletAndViolet(f: List<String>) = Line(
        year = f[1].toInt(),
        colour = f[4],
        middle = f[6].toDouble(),
        baseline = f[7].toDouble(),
        spaced = f[2] == "1",
        bold = f[3] == "1",
        clear = f[5] == "clear",
        stretch = f[8].toDouble(),
    )

    // path, words, colour, middle, baseline, size, stretch, bold (1 or 0)
    private fun older(f: List<String>) = Line(
        year = YEAR.find(f[1])?.value?.toInt() ?: 0,
        colour = f[2],
        middle = f[3].toDouble(),
        baseline = f[4].toDouble(),
        bold = f[7] == "1",
        stretch = f[6].toDouble(),
        words = f[1],
        size = f[5].toDouble(),
    )

    // Each file, and how a row of it is read.
    private val FILES = listOf("copyright.tsv" to ::scarletAndViolet, "copyright-older.tsv" to ::older)

    private const val LINES_AT_ONCE = 500

    private val YEAR = Regex("\\d{4}")
}
