package com.isycat.cardstudio.ptcg.render.layout

import com.isycat.cardstudio.ptcg.model.TextStyle

/** A text's colours once the card's and the move's overrides are laid over the design's. */
data class TextLook(
    val color: String?,
    val outlineColor: String?,
    val shadowColor: String? = null,
    val shadowBlur: Double? = null,
    val shadowX: Double? = null,
    val shadowY: Double? = null,
    val background: String? = null,
)

/**
 * The site's `resolveTextStyle`: the design's colour and outline, then each override in turn (the card's `all`, the
 * card's for this part, the move's own). An outline or shadow switched on without a colour gets the default one.
 */
object TextLooks {
    const val DEFAULT_OUTLINE_COLOR = "#ffffff"
    const val DEFAULT_SHADOW_COLOR = "#000000"

    fun resolve(color: String?, outlineColor: String?, layers: List<TextStyle?>, background: String? = null): TextLook {
        var c = color
        var o = outlineColor
        var hasOutline = outlineColor != null
        var sc: String? = null
        var sb: Double? = null
        var sx: Double? = null
        var sy: Double? = null
        var hasShadow = false
        var bg = background
        for (l in layers) {
            if (l == null) continue
            l.color?.let { c = it }
            l.outlineColor?.let { o = it }
            l.outline?.let { hasOutline = it }
            l.shadowColor?.let { sc = it }
            l.shadowBlur?.let { sb = it }
            l.shadowX?.let { sx = it }
            l.shadowY?.let { sy = it }
            l.shadow?.let { hasShadow = it }
            l.background?.let { bg = it }
        }
        return TextLook(
            color = c,
            outlineColor = if (hasOutline) o ?: DEFAULT_OUTLINE_COLOR else null,
            shadowColor = if (hasShadow) sc ?: DEFAULT_SHADOW_COLOR else null,
            shadowBlur = if (hasShadow) sb else null,
            shadowX = if (hasShadow) sx else null,
            shadowY = if (hasShadow) sy else null,
            background = bg,
        )
    }
}

/** A card's text overrides by the site's field names (`moveName`, `hp`…), with `all` for every text. */
class CardTextStyles(private val byField: Map<String, TextStyle> = emptyMap()) {
    /** The site's `getCardTextStyleLayers`: the card-wide override, then the field's. */
    fun layers(field: String): List<TextStyle?> = listOf(byField[ALL], byField[field])

    val isEmpty get() = byField.values.all { it.isEmpty }

    companion object {
        const val ALL = "all"
        val NONE = CardTextStyles()
    }
}
