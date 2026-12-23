package com.isycat.cardstudio.ptcg.editor

import com.isycat.cardstudio.kit.editor.StepNames as KitStepNames

/** The undo step's name for a pasted or typed stats line, which sets weakness, resistance and retreat at once. */
internal const val STATS_STEP = "Change weakness, resistance and retreat"

/**
 * Names of this maker's undo steps, made from the keys its fields record edits under (`hp`, `move:2:damage`,
 * `misc:frame-hue`); null for a key the kit names ([KitStepNames]).
 */
internal object StepNames {
    private val fields = mapOf(
        "name" to "Change name",
        "prefix" to "Change name prefix",
        "suffix" to "Change name suffix",
        "level" to "Change level",
        "hp" to "Change HP",
        "dex" to "Change Pokédex line",
        "effect" to "Change effect text",
        "flavor" to "Change flavor text",
        "retreat" to "Change retreat cost",
        "weakness" to "Change weakness",
        "resistance" to "Change resistance",
        "tag" to "Change tag line",
        "info" to "Change card info",
        "illustrator" to "Change illustrator",
        "regulation" to "Change regulation mark",
        "set" to "Change set",
        "number" to "Change card number",
        "total" to "Change set total",
        "copyright" to "Change copyright",
        "evolves-from" to "Change evolves from",
        "style" to "Change text style",
    )

    fun of(key: Any?): String? {
        val parts = key?.toString()?.split(':')?.filter { it.isNotBlank() && it.toIntOrNull() == null && it != "null" }.orEmpty()
        val first = parts.firstOrNull() ?: return null
        val rest = parts.drop(1)
        return when (first) {
            "move" -> when (rest.firstOrNull()) {
                "offset" -> "Move attack"
                "badge" -> "Change ability badge"
                null -> null
                else -> "Change attack " + rest.joinToString(" ") { KitStepNames.words(it) }
            }
            "misc" -> "Change " + rest.joinToString(" ") { KitStepNames.words(it) }
            "evolves-from-art" -> if (rest == listOf("scale")) "Resize evolves-from picture" else "Change evolves-from picture"
            else -> fields[first]
        }
    }
}
