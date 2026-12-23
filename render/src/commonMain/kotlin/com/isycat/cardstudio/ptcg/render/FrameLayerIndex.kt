package com.isycat.cardstudio.ptcg.render

import com.isycat.cardstudio.kit.io.BundledFiles
import kotlin.concurrent.Volatile

/**
 * Each frame picture's layers, split from it once, offline, by :render:splitFrames: its outer border strip, its plain
 * fill, and everything it prints over the fill, each a picture of the card's size in the asset pack
 * (`layers/<id>.png`, or `.webp` at four times the size), with the frame's printed copyright line and signature taken
 * out. The plugin only stacks them: fill, pictures over the face, strip, pictures over the border, parts. The index is
 * `ptcg/designs/frame-layers.tsv`.
 */
object FrameLayerIndex {
    /**
     * A frame's layers' pictures, as addresses in the asset pack: its [strip] and [fill] (null where it has none), its
     * [parts], and its card [outline]: how much of each pixel the card covers, which the whole card is cut to (null in an
     * index split before there were outlines), and its strip's [prints]: the pieces of the frame's own elements (its bars,
     * boxes, tabs and their ends) that the strip carries where they reach over the border, drawn in the strip's place
     * when the strip is left out, so they stay whole (null where the strip carries none).
     */
    data class Layers(val strip: String?, val fill: String?, val parts: String, val outline: String? = null, val prints: String? = null)

    /** The layers of the frame picture at [src] (an address or path ending in the asset pack's `cards/…`), if it's been split. */
    fun of(src: String): Layers? = rows[src.substringAfter(CARDS, "")]

    // The index, when [load] has read it.
    @Volatile
    private var loaded: Map<String, Layers>? = null

    /** Reads the index a piece at a time, with a [pause] before each, so the first [of] doesn't. */
    suspend fun load(pause: suspend () -> Unit) {
        loaded = parse(BundledFiles.read(INDEX) ?: return, pause)
    }

    internal suspend fun parse(bytes: ByteArray, pause: suspend () -> Unit): Map<String, Layers> {
        val found = HashMap<String, Layers>()
        var from = 0
        while (from < bytes.size) {
            pause()
            // Up to the end of the line the piece ends in.
            var to = minOf(from + PIECE, bytes.size)
            while (to < bytes.size && bytes[to - 1] != NEW_LINE) to++
            found += parse(bytes.decodeToString(from, to))
            from = to
        }
        return found
    }

    private val rows: Map<String, Layers> by lazy { loaded ?: parse(BundledFiles.read(INDEX)?.decodeToString().orEmpty()) }

    internal fun parse(text: String): Map<String, Layers> = text.lines()
        .filterNot { it.startsWith("#") || it.isBlank() }
        .map { it.split('\t') }
        .filter { it.size >= COLUMNS && it[PARTS] != NONE }
        .associate { f ->
            f[0] to Layers(
                address(f[STRIP]),
                address(f[FILL]),
                checkNotNull(address(f[PARTS])),
                f.getOrNull(OUTLINE)?.let(::address),
                f.getOrNull(PRINTS)?.let(::address),
            )
        }

    private fun address(id: String): String? = id.takeUnless { it == NONE }?.let { "pack:layers/$it.png" }

    internal const val INDEX = "ptcg/designs/frame-layers.tsv"
    private const val PIECE = 100_000
    private const val NEW_LINE = '\n'.code.toByte()
    private const val CARDS = "/assets/cards/"
    private const val NONE = "-"
    private const val COLUMNS = 4
    private const val STRIP = 1
    private const val FILL = 2
    private const val PARTS = 3
    private const val OUTLINE = 5
    private const val PRINTS = 6
}
