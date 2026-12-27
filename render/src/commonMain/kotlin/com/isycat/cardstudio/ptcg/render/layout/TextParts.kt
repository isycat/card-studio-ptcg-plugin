package com.isycat.cardstudio.ptcg.render.layout

import com.isycat.cardstudio.ptcg.render.konva.Group
import com.isycat.cardstudio.ptcg.render.konva.ImageNode
import com.isycat.cardstudio.ptcg.render.konva.Text
import org.jetbrains.skia.Path
import org.jetbrains.skia.Rect
import kotlin.math.min

/** The Pokédex line under the artwork, centred and squeezed to its width. */
class DexStats(styles: Styles, viewer: CardViewer) : Component("dexStats", styles, viewer) {
    private var value: String? = ""

    init {
        setStyles(styles)
    }

    fun setDexStats(v: String?) {
        value = v
        if (!isVisible) return
        if (v == null) {
            hide()
        } else {
            show()
            ModifiedText.create(
                text = v,
                parent = group,
                wordConfig =
                WordConfig(
                    name = "dexStatsPart",
                    fill = styles.str("color"),
                    fontFamily = styles.str("fontFamily"),
                    fontSize = styles.num("fontSize"),
                    letterSpacing = 0.07,
                    scaleX = styles.num("scaleX")?.takeIf { it != 0.0 } ?: 1.0,
                ),
                outlineColor = styles.str("outlineColor"),
                strokeWidth = 4.0,
                options = ModifiedTextOptions(smallSize = 10.0, bigSize = 20.0),
            )
        }
        reposition()
    }

    override fun refresh() = setDexStats(value)

    override fun reposition() {
        if (!isVisible) return
        ModifiedText.fitNodeInWidth(group, styles.num("maxWidth", 0.0), styles.num("scaleX")?.takeIf { it != 0.0 } ?: 1.0)
        group.x = (cardWidth - group.width * group.scaleX) / 2
    }

    override fun applyStyles(s: Styles) {
        group.y = s.num("y", 0.0)
    }

    // Centred, as it's laid out.
    override fun slot(): Rect? = if (isVisible) slotOf(styles, x = null) else null
}

/** "Evolves from …", hidden while there's no Pokémon to name. */
class PrevolveName(styles: Styles, viewer: CardViewer) : Component("prevolveName", styles, viewer) {
    private var value = ""

    init {
        setStyles(styles)
    }

    fun setPrevolveText(v: String?) {
        value = v ?: ""
        if (!isVisible) return
        val bare = (styles.str("text") ?: "").replaceFirst("{prevolveName}", "")
        if (value.isNotEmpty() && (bare != value || styles.bool("showWithoutValue"))) {
            show()
            val blur = styles.num("shadowBlur", 0.0)
            ModifiedText.create(
                text = value,
                parent = group,
                wordConfig =
                WordConfig(
                    name = "prevolveNamePart",
                    fill = styles.str("color"),
                    fontFamily = styles.str("fontFamily"),
                    fontSize = styles.num("fontSize"),
                    scaleX = styles.num("scaleX", 1.0),
                    apply = { t ->
                        t.shadowEnabled = blur != 0.0
                        t.shadowBlur = blur
                        t.shadowColor = com.isycat.cardstudio.ptcg.render.konva.Css.color(styles.str("color"))
                    },
                ),
                outlineColor = styles.str("outlineColor"),
                maxWidth = styles.num("maxWidth", 0.0),
                shrinkXToFit = true,
            )
        } else {
            hide()
        }
        reposition()
    }

    override fun refresh() = setPrevolveText(value)

    override fun reposition() {
        val right = styles.num("right")
        if (!isVisible || right == null) return
        group.x = cardWidth - right - group.width * group.scaleX
    }

    override fun applyStyles(s: Styles) {
        group.y = s.num("y", 0.0)
        group.x = s.num("x", 0.0)
    }
}

/**
 * The small picture of the Pokémon this one evolves from, cut to the design's shape. A picture of the card's own covers
 * the box; the Pokémon's official artwork ([whole]) sits whole in the middle of it with room round it, as on real
 * cards.
 */
class PrevolveImage(styles: Styles, viewer: CardViewer) : Component("prevolveImage", styles, viewer) {
    private var node: ImageNode? = null
    private var src: String? = null
    private var whole = false
    private var size = 1.0
    private var across = 0.0
    private var down = 0.0

    init {
        setStyles(styles)
    }

    fun setPrevolveImage(v: String?, whole: Boolean = false) {
        src = v
        this.whole = whole
        if (!isVisible) return
        node?.destroy()
        node = null
        val img = image(v) ?: return
        val n = ImageNode(img)
        val width = styles.num("width", 0.0)
        val height = styles.num("height", 0.0)
        val side = minOf(width, height) * WHOLE_SHARE
        when {
            // The whole Pokémon, its longer side the same on every card, however tall or wide it is.
            whole && n.width >= n.height -> n.scaleToWidth(side)
            whole -> n.scaleToHeight(side)
            // Cover the box, whatever its shape and the picture's.
            n.width * height >= n.height * width -> n.scaleToHeight(height)
            else -> n.scaleToWidth(width)
        }
        group.add(n)
        node = n
        setPrevolveImageSize(size)
    }

    fun setPrevolveImageSize(s: Double) {
        size = s
        val n = node ?: return
        if (!isVisible) return
        n.scale(s)
        reposition()
    }

    /** Moves the picture from the middle of its box, by shares of the box's width and height. */
    fun setPrevolveImagePlace(across: Double, down: Double) {
        this.across = across
        this.down = down
        reposition()
    }

    override fun refresh() {
        setPrevolveImage(src, whole)
    }

    override fun reposition() {
        val n = node ?: return
        if (!isVisible) return
        val width = styles.num("width", 0.0)
        val height = styles.num("height", 0.0)
        n.x = (width - n.width * n.scaleX) / 2 + across * width
        n.y = (height - n.height * n.scaleY) / 2 + down * height
    }

    override fun applyStyles(s: Styles) {
        group.x = s.num("x", 0.0)
        group.y = s.num("y", 0.0)
        group.width = s.num("width", 0.0)
        group.height = s.num("height", 0.0)
        group.clipPath = s.str("clipPath")?.let { Path.makeFromSVGString(it) }
    }

    private companion object {
        // The whole Pokémon's longer side, as a share of the box's shorter one: about 75 of 103 card units on real
        // Scarlet & Violet and Mega cards (Litwick, Ralts, Kirlia, Charmander, Electrike).
        const val WHOLE_SHARE = 0.73
    }
}

/** The Pokédex text in the lower right, wrapped to its box and shrunk until it fits. */
class FlavorText(styles: Styles, viewer: CardViewer) : Component("flavorText", styles, viewer) {
    override val refreshPriority = 4
    private var value = ""

    init {
        setStyles(styles)
    }

    fun setFlavorText(v: String?) {
        value = v ?: ""
        if (!isVisible) return
        ModifiedText.create(
            text = value,
            parent = group,
            wrap = true,
            maxWidth = styles.num("width", 0.0),
            maxHeight = styles.num("height"),
            align = if (styles.str("alignText") == "right") "right" else null,
            wordConfig =
            WordConfig(
                name = "flavorTextPart",
                fill = styles.str("color"),
                fontFamily = styles.str("fontFamily"),
                fontSize = styles.num("fontSize"),
                lineHeight = styles.num("lineHeight")?.takeIf { it != 0.0 } ?: 1.0,
                letterSpacing = 0.06,
                scaleX = styles.num("scaleX")?.takeIf { it != 0.0 } ?: 1.0,
                apply = { it.skewX = styles.num("skewX", 0.0) },
            ),
            lineStartFillWidths = styles.nums("lineStartFillWidths") ?: emptyList(),
            lineEndFillWidths = styles.nums("lineEndFillWidths") ?: emptyList(),
            outlineColor = styles.str("outlineColor"),
            strokeWidth = 3.5,
            options = ModifiedTextOptions(bigSize = 24.0, smallSize = 12.0),
            // The printed cards even out flavour text's lines rather than filling the first ones.
            balance = true,
        )
        reposition()
    }

    override fun refresh() = setFlavorText(value)

    override fun reposition() {
        if (!isVisible) {
            hide()
            return
        }
        when (styles.str("verticalAlign")) {
            "top" -> group.y = styles.num("y", 0.0)
            "center" -> group.y = styles.num("y", 0.0) + (styles.num("height", 0.0) / 2 - group.height / 2)
        }
    }

    override fun applyStyles(s: Styles) {
        group.x = s.num("x", 0.0)
    }
}

/** The line between the moves and the flavour text, where there is flavour text. */
class FlavorTextDivider(styles: Styles, viewer: CardViewer) : Component("flavorTextDivider", styles, viewer) {
    private var hasFlavorText = false
    private var node: ImageNode? = null

    init {
        setStyles(styles)
    }

    fun setHasFlavorText(v: Boolean) {
        if (hasFlavorText != v) {
            hasFlavorText = v
            refresh()
        }
    }

    override fun refresh() {
        node?.destroy()
        node = null
        if (!isVisible || !hasFlavorText) return
        val n = Parts.imageNode(image(styles.str("src"))) ?: return
        n.scaleToWidth(styles.num("width", 0.0))
        group.add(n)
        node = n
    }

    override fun applyStyles(s: Styles) {
        group.x = s.num("x", 0.0)
        group.y = s.num("y", 0.0)
    }
}

/** The Mega tag line ("The Mega-Evolved form of …"), over two lines at most. */
class MegaTag(styles: Styles, viewer: CardViewer) : Component("megaTag", styles, viewer) {
    private val text = Group("megaTagText")
    private var value = ""

    init {
        group.add(text)
        setStyles(styles)
    }

    fun setMegaTag(v: String?) {
        value = v ?: ""
        if (!isVisible) return
        val outline = styles.str("outlineColor")
        val outlineStops = styles.list("outlineColor")
        ModifiedText.create(
            text = value,
            parent = text,
            wordConfig =
            WordConfig(
                scaleY = 0.9,
                fontFamily = "FrutigerLT66BoldItalic",
                fontSize = 18.0,
                fill = styles.str("color"),
                lineHeight = styles.num("lineHeight"),
                apply = { t ->
                    t.fillAfterStrokeEnabled = true
                    t.lineJoin = "round"
                    t.strokeWidth = styles.num("strokeWidth", 1.0)
                    t.stroke =
                        if (outlineStops != null) {
                            gradient(outlineStops, org.jetbrains.skia.Point(0f, 0f), org.jetbrains.skia.Point(260f, 0f))
                        } else {
                            com.isycat.cardstudio.ptcg.render.konva.Fill.of(outline)
                        }
                },
            ),
            wrap = true,
            align = "left",
            maxWidth = styles.num("maxWidth", 0.0),
            maxLines = 2,
        )
        reposition()
    }

    override fun refresh() = setMegaTag(value)

    override fun reposition() {
        if (!isVisible) return
        ModifiedText.fitNodeInWidth(text, styles.num("maxWidth", 0.0), 0.97)
        text.y = styles.num("height", 0.0) / 2 - text.height / 2
    }

    override fun applyStyles(s: Styles) {
        group.x = s.num("x", 0.0)
        group.y = s.num("y", 0.0)
    }
}

/** A design's own tag line (in the design's spot and font), wrapped to its box. */
class GenericTag(styles: Styles, viewer: CardViewer) : Component("genericTag", styles, viewer) {
    private val content = Group("genericTagContent")
    private var value = ""

    init {
        group.add(content)
        setStyles(styles)
    }

    fun setGenericTag(v: String?) {
        value = v ?: ""
        if (!isVisible) return
        ModifiedText.create(
            text = value,
            parent = content,
            wordConfig =
            WordConfig(
                name = "genericTagWord",
                fill = "#000",
                fontSize = styles.num("fontSize"),
                fontFamily = styles.str("fontFamily") ?: "GillSansStdRegular",
                fontStyle = styles.str("fontStyle"),
                scaleX = styles.num("scaleX"),
                lineHeight = styles.num("lineHeight"),
            ),
            wrap = true,
            maxHeight = styles.num("maxHeight"),
            maxWidth = styles.num("maxWidth", 0.0),
            outlineColor = styles.str("outlineColor"),
            strokeWidth = styles.num("strokeWidth", 5.0),
            lineStartFillWidths = styles.nums("lineStartFillWidths") ?: emptyList(),
            lineEndFillWidths = styles.nums("lineEndFillWidths") ?: emptyList(),
            options = ModifiedTextOptions(bigSize = styles.num("bigSize")),
        )
    }

    override fun refresh() = setGenericTag(value)

    override fun applyStyles(s: Styles) {
        group.x = s.num("x", 0.0)
        group.y = s.num("y", 0.0)
        group.rotation = s.num("rotation", 0.0)
    }
}

/** The species tag of the old ex designs, centred in its band. */
class SpeciesTag(styles: Styles, viewer: CardViewer) : Component("speciesTag", styles, viewer) {
    private val content = Group("speciesTag")
    private var value = ""

    init {
        group.x = 408.0
        group.y = 800.0
        group.add(content)
        setStyles(styles)
    }

    fun setSpeciesTag(v: String?) {
        value = v ?: ""
        if (!isVisible) return
        ModifiedText.create(
            text = value,
            parent = content,
            wordConfig = WordConfig(fill = "#000", fontSize = 24.0, fontFamily = "EurostileExtd"),
            maxWidth = 245.0,
            shrinkXToFit = true,
        )
        content.x = (245 - content.width * content.scaleX) / 2
    }

    override fun refresh() = setSpeciesTag(value)
}

/** "Illus. …", placed against the set number, the rarity or the card's edge as the design says. */
class Illustrator(styles: Styles, viewer: CardViewer) : Component("illustrator", styles, viewer) {
    override val refreshPriority = 3
    var setNumerals: SetNumerals? = null
    var rarityIcon: RarityIcon? = null
    var setIcon: SetIcon? = null
    var regulationMark: RegulationMark? = null
    private var value: String? = null

    init {
        setStyles(styles)
    }

    private fun rightEdge(g: Group?): Double? {
        if (g == null || !g.visible) return null
        val r = g.clientRect(g.parent) ?: return null
        if (r.width <= 0) return null
        return (r.left + r.width).toDouble()
    }

    fun setIllustrator(v: String?) {
        value = v
        if (!isVisible) return
        if (v.isNullOrEmpty()) {
            hide()
            return
        }
        show()
        ModifiedText.create(
            text = "Illus. $v",
            parent = group,
            wordConfig =
            WordConfig(
                name = "illustratorPart",
                fill = styles.str("color"),
                fontFamily = styles.str("fontFamily"),
                fontSize = styles.num("fontSize"),
                letterSpacing = 0.5,
                scaleX = styles.num("scaleX")?.takeIf { it != 0.0 } ?: 1.0,
            ),
            outlineColor = styles.str("outlineColor"),
            strokeWidth = 3.0,
            options = ModifiedTextOptions(smallSize = 10.0, bigSize = 20.0),
        )
        reposition()
    }

    override fun refresh() = setIllustrator(value)

    override fun reposition() {
        if (!isVisible) return
        styles.num("maxWidth")?.takeIf { it != 0.0 }?.let { ModifiedText.fitNodeInWidth(group, it) }
        val w = group.width * group.scaleX
        when (styles.str("align")) {
            "beforeSetNumerals", "flushBeforeSetNumerals" -> {
                val numerals = setNumerals?.group ?: return
                val a = numerals.x - w - styles.num("gapBefore", 4.0)
                group.x = if (styles.str("align") == "flushBeforeSetNumerals") a else min(styles.num("x", 0.0), a)
            }
            "afterRarityIcon" -> {
                val edge = listOf(
                    rarityIcon?.group,
                    setNumerals?.group,
                    setIcon?.group,
                    regulationMark?.group,
                ).firstNotNullOfOrNull(::rightEdge)
                group.x = if (edge == null) styles.num("x", 0.0) else edge + styles.num("gapBefore", 4.0)
            }
            else -> styles.num("right")?.let { group.x = cardWidth - w - it }
        }
    }

    override fun applyStyles(s: Styles) {
        group.x = s.num("x", 0.0)
        group.y = s.num("y", 0.0)
    }
}

/** The card number and set total ("5/9"), placed after the set symbol, the regulation mark or at the edge. */
class SetNumerals(styles: Styles, viewer: CardViewer) : Component("setNumerals", styles, viewer) {
    var rarityIcon: RarityIcon? = null
    var illustrator: Illustrator? = null
    var setIcon: SetIcon? = null
    var regulationMark: RegulationMark? = null
    private val cardNumber = Group()
    private val divider = Text().also { it.name = "setNumerals" }
    private val totalInSet = Group()
    private var cardNumberValue: String? = null
    private var totalValue: String? = null

    init {
        group.add(cardNumber, divider, totalInSet)
        setStyles(styles)
    }

    private fun numberText(parent: Group, v: String?) {
        ModifiedText.create(
            text = v ?: "",
            parent = parent,
            wordConfig =
            WordConfig(
                name = "setNumerals",
                fill = styles.str("color"),
                fontSize = styles.num("fontSize"),
                fontFamily = styles.str("fontFamily"),
                scaleX = styles.num("scaleX")?.takeIf { it != 0.0 } ?: 1.0,
            ),
            outlineColor = styles.str("outlineColor"),
            strokeWidth = styles.num("strokeWidth", 5.0),
        )
    }

    fun setCardNumber(v: String?) {
        cardNumberValue = v
        if (!isVisible) return
        numberText(cardNumber, v)
        reposition()
    }

    fun setTotalInSet(v: String?) {
        totalValue = v
        if (!isVisible) return
        numberText(totalInSet, v)
        reposition()
    }

    override fun refresh() {
        setCardNumber(cardNumberValue)
        setTotalInSet(totalValue)
    }

    override fun reposition() = reposition(null)

    fun reposition(from: String?) {
        if (!isVisible) return
        val gap = styles.num("gap", 0.0)
        if (!cardNumberValue.isNullOrEmpty() && !totalValue.isNullOrEmpty()) {
            divider.text = "/"
            divider.x = cardNumber.width + gap
            totalInSet.x = divider.x + divider.textWidth * divider.scaleX + gap
        } else {
            divider.text = ""
            totalInSet.x = 0.0
        }
        group.width = if (!totalValue.isNullOrEmpty()) totalInSet.x + totalInSet.width else cardNumber.x + cardNumber.width
        if (group.width > 0) show() else hide()
        group.x = xAt(group.width)
        if (from != "rarityIcon") rarityIcon?.reposition("setNumerals")
        illustrator?.reposition()
    }

    // Where the number starts, [width] wide: after the set symbol or the regulation mark, before the rarity mark, or at the
    // design's start or end.
    private fun xAt(width: Double): Double {
        val set = setIcon?.group
        val reg = regulationMark?.group
        val rarity = rarityIcon?.group
        val gapBefore = styles.num("gapBefore", 0.0)
        return when {
            styles.str("position") == "afterSet" && set != null -> set.x + if (set.visible) set.width + gapBefore else 0.0
            styles.str("position") == "afterRegulation" && reg != null -> reg.x + if (reg.visible) reg.width + gapBefore else 0.0
            styles.str("position") == "beforeRarity" && rarity != null -> rarity.x - (if (rarity.visible) gapBefore else 0.0) - width
            styles.str("position") == "end" -> cardWidth - width - styles.num("right", 0.0)
            else -> styles.num("minX", 0.0)
        }
    }

    // A number's room, where the design starts it.
    override fun slot(): Rect? = if (isVisible) slotOf(styles, xAt(EMPTY_WIDTH)) else null

    override fun applyStyles(s: Styles) {
        group.x = s.num("minX", 0.0)
        group.y = s.num("y", 0.0)
        divider.fill(s.str("color"))
        divider.fontFamily = s.str("fontFamily") ?: "Arial"
        divider.outline(s.str("outlineColor"), s.num("strokeWidth", 5.0))
        divider.fontSize = s.num("fontSize", 12.0)
        divider.scaleX = s.num("scaleX")?.takeIf { it != 0.0 } ?: 1.0
    }
}
