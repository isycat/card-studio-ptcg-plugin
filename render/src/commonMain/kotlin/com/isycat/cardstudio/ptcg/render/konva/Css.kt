package com.isycat.cardstudio.ptcg.render.konva

import kotlin.math.roundToInt

/** Reads the CSS colours the designs and cards are written with: `#fff`, `#ffffffaa`, `rgb()`, `rgba()` and names. */
object Css {
    /** [value] as an ARGB colour, or null when it isn't one (or is empty). */
    fun color(value: String?): Int? {
        val text = value?.trim()?.lowercase()?.takeIf { it.isNotEmpty() } ?: return null
        if (text.startsWith("#")) return hex(text.substring(1))
        if (text.startsWith("rgb")) return rgb(text)
        return NAMES[text]
    }

    private fun hex(digits: String): Int? {
        val full =
            when (digits.length) {
                3, 4 -> digits.map { "$it$it" }.joinToString("")
                6, 8 -> digits
                else -> return null
            }
        val n = full.toLongOrNull(16) ?: return null
        return if (full.length == 6) (0xFF000000 or n).toInt() else (((n and 0xFF) shl 24) or (n ushr 8)).toInt()
    }

    private fun rgb(text: String): Int? {
        val inside = text.substringAfter("(", "").substringBefore(")", "").takeIf { it.isNotBlank() } ?: return null
        val parts = inside.split(',', ' ', '/').map { it.trim() }.filter { it.isNotEmpty() }
        if (parts.size < 3) return null
        fun channel(p: String): Int? = if (p.endsWith("%")) {
            p.dropLast(1).toDoubleOrNull()?.let {
                (it * 2.55).roundToInt()
            }
        } else {
            p.toDoubleOrNull()?.roundToInt()
        }
        val (r, g, b) = parts.take(3).map { channel(it)?.coerceIn(0, 255) ?: return null }
        val a =
            parts.getOrNull(3)?.let { p ->
                val v = if (p.endsWith("%")) p.dropLast(1).toDoubleOrNull()?.div(100) else p.toDoubleOrNull()
                ((v ?: 1.0).coerceIn(0.0, 1.0) * 255).roundToInt()
            } ?: 255
        return (a shl 24) or (r shl 16) or (g shl 8) or b
    }

    /** True when [value] is a colour that draws nothing. */
    fun isTransparent(value: String?): Boolean = color(value)?.let { (it ushr 24) == 0 } ?: true

    private val NAMES =
        mapOf(
            "black" to 0xFF000000.toInt(),
            "white" to 0xFFFFFFFF.toInt(),
            "red" to 0xFFFF0000.toInt(),
            "green" to 0xFF008000.toInt(),
            "blue" to 0xFF0000FF.toInt(),
            "yellow" to 0xFFFFFF00.toInt(),
            "gray" to 0xFF808080.toInt(),
            "grey" to 0xFF808080.toInt(),
            "silver" to 0xFFC0C0C0.toInt(),
            "gold" to 0xFFFFD700.toInt(),
            "orange" to 0xFFFFA500.toInt(),
            "purple" to 0xFF800080.toInt(),
            "pink" to 0xFFFFC0CB.toInt(),
            "brown" to 0xFFA52A2A.toInt(),
            "transparent" to 0,
        )
}
