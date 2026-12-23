package com.isycat.cardstudio.ptcg.render

import org.jetbrains.skia.Typeface

/** [degrees] in radians, worked out as the desktop's java.lang.Math.toRadians does. */
internal expect fun toRadians(degrees: Double): Double

/**
 * The [maxSize] values asked for last, by key: older ones are let go. Safe to share between threads on the desktop.
 */
internal expect class RecentlyUsed<K, V>(maxSize: Int) {
    /** Whether anything (a null too) is kept under [key]. */
    fun has(key: K): Boolean

    /** What's kept under [key], or else what [make] makes, kept. */
    fun getOrPut(key: K, make: () -> V): V
}

/** The font for text whose families have no bundled font: the system's Arial or its nearest match, or a bundled one. */
internal expect fun fallbackTypeface(): Typeface

/** [text]'s characters as code points, each a string of its own: a surrogate pair is one. */
internal fun codePoints(text: String): List<String> {
    val out = ArrayList<String>(text.length)
    var i = 0
    while (i < text.length) {
        val n = if (text[i].isHighSurrogate() && i + 1 < text.length && text[i + 1].isLowSurrogate()) 2 else 1
        out.add(text.substring(i, i + n))
        i += n
    }
    return out
}
