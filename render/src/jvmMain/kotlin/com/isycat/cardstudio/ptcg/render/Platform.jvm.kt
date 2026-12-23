package com.isycat.cardstudio.ptcg.render

import org.jetbrains.skia.FontMgr
import org.jetbrains.skia.FontStyle
import org.jetbrains.skia.Typeface

internal actual fun toRadians(degrees: Double): Double = Math.toRadians(degrees)

internal actual class RecentlyUsed<K, V> actual constructor(private val maxSize: Int) {
    private val values =
        object : LinkedHashMap<K, V>(INITIAL_CAPACITY, LOAD_FACTOR, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<K, V>): Boolean = size > maxSize
        }

    actual fun has(key: K): Boolean = synchronized(values) { values.containsKey(key) }

    actual fun getOrPut(key: K, make: () -> V): V = synchronized(values) { values.getOrPut(key, make) }

    private companion object {
        const val INITIAL_CAPACITY = 256
        const val LOAD_FACTOR = 0.75f
    }
}

internal actual fun fallbackTypeface(): Typeface = listOf("Arial", "Liberation Sans", "Helvetica", "DejaVu Sans").firstNotNullOfOrNull {
    FontMgr.default.matchFamilyStyle(it, FontStyle.NORMAL)
}
    ?: FontMgr.default.legacyMakeTypeface("", FontStyle.NORMAL)
    ?: Typeface.makeEmpty()
