package com.isycat.cardstudio.ptcg.render

import com.isycat.cardstudio.kit.io.BundledFiles
import org.jetbrains.skia.Data
import org.jetbrains.skia.FontMgr
import org.jetbrains.skia.Typeface
import kotlin.math.PI

private const val HALF_TURN = 180.0

internal actual fun toRadians(degrees: Double): Double = degrees / HALF_TURN * PI

internal actual class RecentlyUsed<K, V> actual constructor(private val maxSize: Int) {
    private val values = LinkedHashMap<K, V>()

    actual fun has(key: K): Boolean = key in values

    actual fun getOrPut(key: K, make: () -> V): V {
        // Taken out and put back, so the most recently used is last and the least recently used first.
        @Suppress("UNCHECKED_CAST")
        val kept = if (key in values) values.remove(key) as V else make()
        values[key] = kept
        if (values.size > maxSize) values.remove(values.keys.first())
        return kept
    }
}

internal actual fun fallbackTypeface(): Typeface =
    BundledFiles.read(BundledFiles.FALLBACK_FONT)?.let { runCatching { FontMgr.default.makeFromData(Data.makeFromBytes(it)) }.getOrNull() }
        ?: Typeface.makeEmpty()
