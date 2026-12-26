package com.isycat.cardstudio.ptcg.render

import com.isycat.cardstudio.kit.platform.locked
import com.isycat.cardstudio.kit.platform.RecentlyUsed as Recent

/** The [maxSize] values asked for last, by key: older ones are let go. Safe to share between threads. */
internal class RecentlyUsed<K, V>(maxSize: Int) {
    private class Kept<V>(val value: V)

    private val values = Recent<K, Kept<V>>(maxSize)

    /** Whether anything (a null too) is kept under [key]. */
    fun has(key: K): Boolean = locked(values) { values.containsKey(key) }

    /** What's kept under [key], or else what [make] makes, kept. */
    fun getOrPut(key: K, make: () -> V): V = locked(values) { (values[key] ?: Kept(make()).also { values[key] = it }).value }
}
