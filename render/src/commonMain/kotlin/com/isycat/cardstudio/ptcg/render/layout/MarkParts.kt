package com.isycat.cardstudio.ptcg.render.layout

import com.isycat.cardstudio.ptcg.model.BattleStyle
import com.isycat.cardstudio.ptcg.render.konva.CircleNode
import com.isycat.cardstudio.ptcg.render.konva.Fill
import com.isycat.cardstudio.ptcg.render.konva.Group
import com.isycat.cardstudio.ptcg.render.konva.ImageNode
import com.isycat.cardstudio.ptcg.render.konva.LineNode
import com.isycat.cardstudio.ptcg.render.konva.Node
import com.isycat.cardstudio.ptcg.render.konva.RectNode
import com.isycat.cardstudio.ptcg.render.konva.Shape
import com.isycat.cardstudio.ptcg.render.konva.StarNode
import com.isycat.cardstudio.ptcg.render.konva.Text
import org.jetbrains.skia.Point
import org.jetbrains.skia.Rect
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/** The regulation mark: its letter in a rectangle or octagon, or a picture. */
class RegulationMark(styles: Styles, viewer: CardViewer) : Component("regulationMark", styles, viewer) {
    // Where the design puts the mark, even when the card prints none: a click there picks one.
    override fun slot(): Rect? = slotOf(styles, xAt())

    override val refreshPriority = 2
    var setIcon: SetIcon? = null
    var setNumerals: SetNumerals? = null
    private var background: Shape? = null
    private var picture: ImageNode? = null
    private var pictureSrc: String? = null
    private var textValue: String? = null
    private val text =
        Text().apply {
            fontFamily = "GillSansStdBoldCondensed"
            fontSize = 19.0
            align = "center"
            y = 3.5
        }

    init {
        group.add(text)
        setStyles(styles)
    }

    fun setRegulationMarkText(v: String?) {
        textValue = v
        text.text = v ?: ""
        reposition()
    }

    /** A picture for the mark instead of the design's box. */
    fun setCustomRegulationMark(src: String?) {
        if (!isVisible) return
        picture?.destroy()
        picture = null
        pictureSrc = src
        if (src == null) {
            hide()
            reposition()
            return
        }
        val n = Parts.imageNode(image(src)) ?: return
        n.scaleToHeight(26.0)
        group.add(n)
        picture = n
        show()
        text.hide()
        background?.destroy()
        background = null
        group.width = n.width
        reposition()
    }

    override fun refresh() = setRegulationMarkText(textValue)

    override fun reposition() = reposition(null)

    fun reposition(from: String?) {
        if (!isVisible) return
        text.fixedWidth = max(background?.width ?: 0.0, text.measure(text.text))
        if (styles.str("position") == "beforeSet") {
            if (from != "setIcon") setIcon?.reposition("regulationMark")
        } else {
            group.x = xAt()
        }
        setNumerals?.reposition()
    }

    // Where the mark starts: after the set symbol, or at the design's x.
    private fun xAt(): Double {
        val set = setIcon?.group
        return if (styles.str("position") == "afterSet" &&
            set != null
        ) {
            set.x + if (set.visible) set.width + 15 else 0.0
        } else {
            styles.num("x", 0.0)
        }
    }

    override fun applyStyles(s: Styles) {
        group.x = s.num("x", 0.0)
        group.y = s.num("y", 0.0)
    }

    override fun onStylesUpdated(s: Styles) {
        val shape = s.str("backgroundShape")
        if (shape != null) {
            background?.destroy()
            background = null
            val bg: Shape =
                when (shape) {
                    "octagon" -> {
                        val t = 26.0 / 6
                        LineNode(
                            doubleArrayOf(4.25, 0.0, 12.75, 0.0, 17.0, t, 17.0, 26 - t, 12.75, 26.0, 4.25, 26.0, 0.0, 26 - t, 0.0, t),
                            closed = true,
                        ).also {
                            it.width = 17.0
                            it.height = 26.0
                        }
                    }
                    else ->
                        RectNode().also {
                            it.width = 16.0
                            it.height = 26.0
                            it.cornerRadius(3.0)
                        }
                }
            bg.fill(s.str("backgroundColor"))
            bg.stroke = Fill.of(s.str("color"))
            bg.strokeWidth = 1.5
            group.add(bg)
            group.width = if (shape == "octagon") 17.0 else 16.0
            background = bg
            picture?.destroy()
            picture = null
            text.show()
            text.fill(s.str("color"))
            text.fixedHeight = 26.0
            text.moveToTop()
            reposition()
            return
        }
        val src = s.str("src")
        if (src == null) {
            if (pictureSrc != null && picture != null) {
                text.hide()
                reposition()
                return
            }
            picture?.destroy()
            picture = null
        } else {
            if (src != pictureSrc || picture == null) setCustomRegulationMark(src)
            text.hide()
            reposition()
            return
        }
        hide()
        background?.destroy()
        background = null
        reposition()
    }
}

/** The set symbol: a box holding the set's text (`SVP ==EN==`), or a picture. */
class SetIcon(styles: Styles, viewer: CardViewer) : Component("setIcon", styles, viewer) {
    // Where the design puts the mark, even when the card prints none: a click there picks one.
    override fun slot(): Rect? = slotOf(styles, xAt(styles.num("size", 0.0)))

    override val refreshPriority = 1
    var setNumerals: SetNumerals? = null
    var regulationMark: RegulationMark? = null
    var rarityIcon: RarityIcon? = null
    private val text = Group().also { it.scaleY = 1.3 }
    private var background: Group? = null
    private var picture: ImageNode? = null
    private var pictureSrc: String? = null
    private var textValue: String? = null

    init {
        group.add(text)
        setStyles(styles)
    }

    fun setCustomSetIconText(v: String?) {
        textValue = v
        if (!isVisible) return
        text.destroyChildren()
        var x = 0.0
        val innerHeight = (background?.children?.getOrNull(1) as? RectNode)?.height
        for (part in TextParser.parse(v ?: "")) {
            val t = Text(part.text)
            t.x = x
            t.fill(styles.str("color"))
            t.fontFamily = if (part.isSymbolFont) "PkmnTCGSpecialCharacters" else "GillSansStdBoldCondensed"
            t.fontSize = 17.0
            t.y = 1.5
            t.scaleX = 0.9
            if (part.isSmall) {
                t.fontSize = 12.0
                t.scaleX = 0.85
                t.y = 5.5
            }
            if (part.text == " ") t.scaleX = 0.3
            if (innerHeight != null) t.fixedHeight = innerHeight
            text.add(t)
            x += t.textWidth * t.scaleX
        }
        text.width = x
        reposition()
    }

    /** A picture for the set symbol instead of the box. */
    fun setCustomSetIcon(src: String?) {
        if (!isVisible) return
        picture?.destroy()
        picture = null
        pictureSrc = src
        if (src == null) {
            hide()
            reposition()
            return
        }
        val n = Parts.imageNode(image(src)) ?: return
        n.scaleToHeight(styles.num("size", 0.0))
        group.add(n)
        picture = n
        show()
        text.hide()
        background?.destroy()
        background = null
        group.width = n.width
        reposition()
    }

    override fun refresh() = setCustomSetIconText(textValue)

    override fun reposition() = reposition(null)

    fun reposition(from: String?) {
        if (!isVisible) return
        val inner = background?.children?.getOrNull(1)
        if (inner != null) {
            val w = inner.width
            ModifiedText.fitNodeInWidth(text, w - 4)
            text.x = (4 + w - text.width * text.scaleX) / 2
        }
        group.x = xAt(group.width)
        if (styles.str("position") == "beforeRegulation" && from != "regulationMark") regulationMark?.reposition("setIcon")
        setNumerals?.reposition()
        rarityIcon?.reposition()
    }

    // Where the mark starts, [width] wide: after the regulation mark, at the card's end, or at the design's x.
    private fun xAt(width: Double): Double {
        val reg = regulationMark?.group
        return when {
            styles.str("position") == "afterRegulation" && reg != null -> reg.x + if (reg.visible) reg.width + 8 else 0.0
            styles.str("position") == "end" -> cardWidth - width - styles.num("right", 0.0)
            else -> styles.num("x", 0.0)
        }
    }

    override fun applyStyles(s: Styles) {
        group.y = s.num("y", 0.0)
    }

    override fun onStylesUpdated(s: Styles) {
        text.show()
        val shape = s.str("backgroundShape")
        if (shape != null) {
            background?.destroy()
            background = null
            if (shape == "rectangle") {
                val t = (s.num("size", 0.0) - 26) / 2
                val bg = Group()
                group.add(bg)
                bg.add(
                    RectNode().apply {
                        fill(s.str("color"))
                        stroke = Fill.of(s.str("backgroundColor"))
                        y = t
                        width = 46.0
                        height = 26.0
                        cornerRadius(4.0)
                    },
                )
                bg.add(
                    RectNode().apply {
                        x = 2.0
                        y = 2 + t
                        fill(s.str("backgroundColor"))
                        width = 42.0
                        height = 22.0
                        cornerRadius(3.0)
                    },
                )
                background = bg
                text.y = t
                group.width = 46.0
            }
            picture?.destroy()
            picture = null
            refresh()
            text.find { it is Text }.forEach { (it as Text).fill(s.str("color")) }
            text.moveToTop()
            reposition()
            return
        }
        refresh()
        val src = s.str("src")
        if (src == null) {
            if (pictureSrc != null && picture != null) {
                text.hide()
                reposition()
                return
            }
            picture?.destroy()
            picture = null
        } else {
            if (src != pictureSrc || picture == null) {
                setCustomSetIcon(src)
            } else {
                picture?.height = s.num("size", 0.0)
                picture?.width = s.num("size", 0.0)
                group.width = s.num("size", 0.0)
            }
            text.hide()
            reposition()
            return
        }
        hide()
        background?.destroy()
        background = null
        reposition()
    }
}

/** The rarity symbol: a circle, diamond or star, or a picture. */
class RarityIcon(styles: Styles, viewer: CardViewer) : Component("rarityIcon", styles, viewer) {
    // Where the design puts the mark, even when the card prints none: a click there picks one.
    override fun slot(): Rect? = slotOf(styles, xAt(styles.num("height", 0.0)))

    var setNumerals: SetNumerals? = null
    var setIcon: SetIcon? = null
    private var shape: Node? = null
    private var picture: ImageNode? = null
    private var pictureSrc: String? = null

    init {
        setStyles(styles)
    }

    private fun height() = if (isVisible) styles.num("height", 0.0) else 0.0

    fun setCustomRarityIcon(src: String?) {
        if (!isVisible) return
        picture?.destroy()
        picture = null
        pictureSrc = src
        if (src == null) return
        val n = Parts.imageNode(image(src)) ?: return
        group.add(n)
        picture = n
        shape?.destroy()
        shape = null
        setImageSize()
        reposition()
    }

    private fun setImageSize() {
        val n = picture ?: return
        if (!isVisible) return
        val img = n.image
        n.height = height()
        n.width = n.height / (img?.height ?: 1) * (img?.width ?: 1)
        group.width = n.width
    }

    override fun refresh() = reposition()

    override fun reposition() = reposition(null)

    fun reposition(from: String?) {
        if (!isVisible) return
        val custom = if (picture != null) styles.num("customOffsetY", 0.0) else 0.0
        group.y = cardHeight - styles.num("bottom", 0.0) - height() + custom
        group.x = xAt(group.width)
        if (from != "setNumerals") setNumerals?.reposition("rarityIcon")
    }

    // Where the mark starts, [width] wide: after the card's number, before the set symbol, or at the design's x.
    private fun xAt(width: Double): Double {
        val numerals = setNumerals?.group
        val set = setIcon?.group
        val gapBefore = styles.num("gapBefore", 0.0)
        return when {
            styles.str("position") == "afterNumerals" && numerals != null ->
                numerals.x +
                    if (numerals.visible) numerals.width + gapBefore else 0.0
            styles.str("position") == "beforeSet" && set != null ->
                set.x + (if (set.visible) -gapBefore else styles.num("noSetIconOffsetX", 0.0)) - width
            else -> styles.num("x", 0.0)
        }
    }

    override fun applyStyles(s: Styles) {
        group.x = s.num("x", 0.0)
    }

    override fun onStylesUpdated(s: Styles) {
        val src = s.str("src")
        if (src == null && pictureSrc == null) {
            picture?.destroy()
            picture = null
        }
        if (src != null) {
            if (src != pictureSrc || picture == null) {
                setCustomRarityIcon(src)
            } else {
                reposition()
                setImageSize()
            }
            return
        }
        val kind = s.str("backgroundShape")
        if (kind != null) {
            shape?.destroy()
            shape = null
            val scale = s.num("scale", 1.0)
            val h = height()
            val node: Shape? =
                when (kind) {
                    "star" -> {
                        val t = h / 2 * scale
                        group.width = t
                        StarNode(5, 0.45 * t, t).apply {
                            x = t
                            y = t
                        }
                    }
                    "circle" -> {
                        val t = h * scale / 2
                        group.width = t
                        CircleNode(t).apply {
                            x = t
                            y = t - 1.5
                        }
                    }
                    "diamond" -> {
                        val t = h * scale / sqrt(2.0)
                        group.width = t
                        RectNode().apply {
                            x = h / 2
                            y = -1.5
                            width = t
                            height = t
                            rotation = 45.0
                        }
                    }
                    else -> null
                }
            if (node != null) {
                node.fill(s.str("color"))
                s.str("outlineColor")?.let {
                    node.stroke = Fill.of(it)
                    node.strokeWidth = 3.0
                    node.fillAfterStrokeEnabled = true
                    node.lineJoin = "round"
                }
                group.add(node)
                shape = node
            }
            picture?.destroy()
            picture = null
            pictureSrc = null
            reposition()
            return
        }
        shape?.destroy()
        shape = null
        reposition()
    }
}

/** The retreat cost: a row of energy symbols. */
class RetreatCost(styles: Styles, viewer: CardViewer, private var typeIcons: Styles) : Component("retreatCost", styles, viewer) {
    private var value = 0
    private var typeId: String? = null
    private var customSrc: String? = null

    init {
        setStyles(styles)
    }

    private fun src(): String? = customSrc ?: typeId?.let { typeIcons["map"].str(it) }

    fun set(count: Int, typeId: String?, customSrc: String?) {
        value = count
        this.typeId = typeId
        this.customSrc = customSrc
        refresh()
    }

    override fun refresh() {
        if (!isVisible) return
        if (value == 0) {
            hide()
            return
        }
        val img = image(src())
        if (img == null) {
            hide()
            return
        }
        val n = max(0, min(styles.num("max", 0.0).toInt(), value))
        show()
        group.destroyChildren()
        val size = styles.num("size", 0.0)
        repeat(n) {
            group.add(
                ImageNode(img).apply {
                    name = IMAGE
                    width = size
                    height = size
                },
            )
            val outline = styles.str("outlineColor")
            if (outline != null) group.add(Parts.circleOutline(size, outline, 1.25, name = OUTLINE))
        }
        reposition()
    }

    override fun reposition() {
        if (!isVisible) return
        var x = 0.0
        val images = group.findByName(IMAGE)
        val outlines = group.findByName(OUTLINE)
        val size = styles.num("size", 0.0)
        val gap = styles.num("gap", 0.0)
        val hasOutline = styles.str("outlineColor") != null
        images.forEachIndexed { i, a ->
            a.x = x
            x += a.width + gap
            if (hasOutline) {
                val o = outlines[i]
                o.moveToBottom()
                o.x = a.x + size / 2 + typeIcons.num("widthModifier", 0.0)
                o.y = a.y + size / 2
            }
        }
        val s = if (hasOutline) 1 else 0
        if (styles.str("align") == "center" && images.isNotEmpty()) {
            val total = images.size * size + (images.size - 1) * gap
            group.x = styles.num("x", 0.0) - total / 2 - s
        } else {
            group.x = styles.num("x", 0.0) - s
        }
    }

    override fun applyStyles(s: Styles) {
        group.y = s.num("y", 0.0)
    }

    // A single symbol's room, centred on x where the design centres the symbols.
    override fun slot(): Rect? {
        if (!isVisible) return null
        val size = styles.num("size", 0.0)
        val x = styles.num("x", 0.0) - if (styles.str("align") == "center") size / 2 else 0.0
        return slotOf(styles, x)
    }

    companion object {
        private const val IMAGE = "retreatCostImage"
        private const val OUTLINE = "retreatCostOutline"
    }
}

/** A weakness or resistance: its type symbols, then `×2`, `-30` or `+10`, and a label where the design prints one. */
class WeaknessResistance(name: String, styles: Styles, viewer: CardViewer, private val typeIcons: Styles) :
    Component(name, styles, viewer) {
    private val modifier = Text()
    private val text = Text()
    private val content = Group("${name}Content")
    private val label = Text().also { it.name = "${name}Label" }
    private var icons = listOf<ImageNode>()
    private var outlines = listOf<Node>()
    private var typeId: String? = null
    private var secondTypeId: String? = null
    private var customSrc: String? = null
    private var modifierValue: String? = null
    private var value: String? = null
    private var labelValue: String? = null

    init {
        content.add(modifier, text)
        group.add(content, label)
        setStyles(styles)
    }

    override fun hide() {
        content.hide()
        if (!isVisible) group.hide()
    }

    override fun show() {
        content.show()
        group.show()
    }

    private val showsNumber get() = isVisible && styles.bool("showNumber")

    /** Sets everything at once: [modifier] is `times`, `plus` or `minus`. */
    fun set(typeId: String?, secondTypeId: String?, customSrc: String?, modifier: String?, amount: String?, label: String?) {
        this.typeId = typeId
        this.secondTypeId = secondTypeId
        this.customSrc = customSrc
        modifierValue = modifier
        value = amount
        labelValue = label
        refresh()
    }

    private fun repositionLabel() {
        val l = if (isVisible) styles["label"] else Styles.EMPTY
        if (!isVisible || !l.bool("isVisible")) {
            label.hide()
            return
        }
        val s = labelValue ?: l.str("text")
        val number =
            if ((customSrc != null || typeId != null) && l.bool("showNumber")) {
                if (!value.isNullOrEmpty() && modifierValue != null) "${SYMBOLS[modifierValue]}$value" else value
            } else {
                null
            }
        label.text = if (!s.isNullOrEmpty() && !number.isNullOrEmpty()) "$s $number" else s ?: number ?: ""
        label.visible = label.text.isNotEmpty()
        val w = label.textWidth * label.scaleX
        label.x = l.num("x", 0.0) - styles.num("x", 0.0) - w / 2
        label.y = l.num("y", 0.0) - styles.num("y", 0.0)
    }

    private fun setIcons() {
        icons.forEach { it.destroy() }
        icons = emptyList()
        if (!isVisible) return
        val src = customSrc ?: typeId?.let { typeIcons["map"].str(it) }
        val first = Parts.imageNode(image(src))
        if (first == null) {
            hide()
            return
        }
        show()
        val size = styles.num("size", 0.0)
        first.width = size
        first.height = size
        content.add(first)
        val secondSrc = if (styles.bool("hasSecondType") && typeId != null &&
            secondTypeId != null
        ) {
            typeIcons["map"].str(secondTypeId!!)
        } else {
            null
        }
        val second = Parts.imageNode(image(secondSrc))?.also {
            it.width = size
            it.height = size
            content.add(it)
        }
        icons = listOfNotNull(first, second)
        repositionIcons()
    }

    private fun repositionIcons() {
        if (!isVisible || icons.isEmpty()) return
        val size = styles.num("size", 0.0)
        val imageGap = styles.num("imageGap", 0.0)
        val gap = styles.num("secondTypeGap") ?: imageGap
        val total = icons.size * size + (icons.size - 1) * gap
        val n = size / 2 - total / 2
        icons.forEachIndexed { i, icon -> icon.x = n + i * (size + gap) }
        createTypeOutline()
        modifier.x = n + total + imageGap
        reposition()
    }

    private fun createTypeOutline() {
        outlines.forEach { it.destroy() }
        outlines = emptyList()
        if (!isVisible || !styles.bool("hasOutline")) return
        val size = styles.num("size", 0.0)
        outlines =
            icons.map { icon ->
                Parts.circleOutline(
                    size,
                    styles.str("iconOutlineColor") ?: styles.str("outlineColor"),
                    x = icon.x + size / 2 + typeIcons.num("widthModifier", 0.0),
                    y = icon.y + size / 2,
                ).also {
                    content.add(it)
                    it.moveToBottom()
                }
            }
    }

    override fun refresh() {
        if (!isVisible) return
        repositionLabel()
        setIcons()
        if (value.isNullOrEmpty()) {
            hide()
            repositionLabel()
        } else {
            text.text = value!!
            if (typeId != null || customSrc != null) {
                if (icons.isNotEmpty()) show()
                reposition()
            }
        }
        if (showsNumber && modifierValue != null) {
            modifier.text = SYMBOLS[modifierValue] ?: ""
            modifier.scaleX = if (modifierValue == "minus") 1.6 else 1.0
            reposition()
        }
        repositionLabel()
    }

    override fun reposition() {
        if (!isVisible || !showsNumber) return
        val size = styles.num("size", 0.0)
        modifier.fixedWidth = 0.7 * styles.num("modifierFontSize", 0.0)
        modifier.y = size / 2 - modifier.fontSize / 2 + styles.num("modifierOffsetY", 0.0)
        text.y = size / 2 - text.fontSize / 2 + styles.num("textOffsetY", 0.0)
        val gap = if (modifierValue == "minus" &&
            styles.has("minusModifierGap")
        ) {
            styles.num("minusModifierGap", 0.0)
        } else {
            styles.num("modifierGap", 0.0)
        }
        text.x = modifier.x + modifier.textWidth + gap
        modifier.y += if (modifier.text == "-") -1.0 else -2.0
        ModifiedText.fitTextInWidth(text, styles.num("maxWidth", 0.0) - text.x, styles.num("scaleX", 1.0))
    }

    override fun applyStyles(s: Styles) {
        val size = s.num("size", 0.0)
        icons.firstOrNull()?.let {
            it.width = size
            it.height = size
        }
        group.x = s.num("x", 0.0)
        group.y = s.num("y", 0.0)
        text.fontSize = s.num("fontSize", 12.0)
        text.fill(s.str("color"))
        text.outline(s.str("outlineColor"), 3.5)
        modifier.fill(s.str("color"))
        modifier.fontSize = s.num("modifierFontSize", 12.0)
        modifier.outline(s.str("outlineColor"), 3.5)
        modifier.x = size + s.num("imageGap", 0.0)
        text.fontFamily = s.str("fontFamily") ?: "Arial"
        modifier.fontFamily = s.str("fontFamily") ?: "Arial"
        modifier.visible = showsNumber
        text.visible = showsNumber
        val l = s["label"]
        if (l.bool("isVisible")) {
            label.fontSize = l.num("fontSize", 12.0)
            label.fontFamily = l.str("fontFamily") ?: "Arial"
            label.fill(l.str("color") ?: s.str("color"))
            label.scaleX = l.num("scaleX", 1.0)
            label.scaleY = l.num("scaleY", 1.0)
            label.letterSpacing = l.num("letterSpacing", 0.0)
            label.outline(l.str("outlineColor") ?: s.str("outlineColor"), 3.5)
        }
        createTypeOutline()
    }

    override fun onStylesUpdated(s: Styles) {
        if (!value.isNullOrEmpty() && typeId != null) show() else hide()
        reposition()
        repositionLabel()
    }

    companion object {
        val SYMBOLS = mapOf("times" to "×", "plus" to "+", "minus" to "-")
    }
}

/** The big type symbol in the corner, as many as asked for, with its round outline. */
class TypeImage(styles: Styles, viewer: CardViewer) : Component("typeImage", styles, viewer) {
    private var amount = 1
    private var customSrc: String? = null

    init {
        setStyles(styles)
    }

    fun set(customSrc: String?, amount: Int) {
        this.customSrc = customSrc
        this.amount = amount
        refresh()
    }

    override fun refresh() {
        if (!isVisible || styles.isHidden) return
        group.destroyChildren()
        val src = customSrc ?: styles.str("src")
        val img = image(src)
        if (img == null) {
            hide()
            return
        }
        show()
        val n = min(max(1, amount), styles.num("maxAmount", 1.0).toInt())
        val iconSize = styles.num("iconSize", 0.0)
        val second = styles["secondTypeImage"]
        var r = cardWidth - (if (second.bool("isVisible")) second.num("right", 0.0) else 0.0) - 36
        for (i in 0 until n) {
            val icon =
                ImageNode(img).apply {
                    name = "typeImage"
                    width = iconSize
                    height = iconSize
                    cornerRadius = 999.0
                    x = cardWidth - styles.num("right", 0.0) - iconSize - i * (iconSize + styles.num("gap", 0.0))
                    y = styles.num("y", 0.0)
                }
            group.add(icon)
            if (second.bool("isVisible")) {
                group.add(
                    ImageNode(img).apply {
                        name = "typeImage2"
                        width = 36.0
                        height = 36.0
                        cornerRadius = 999.0
                        x = r
                        y = second.num("y", 0.0)
                    },
                )
                r -= 40
            }
            if (!styles.bool("hasOutline")) continue
            val strokeWidth = styles.num("strokeWidth", 0.0)
            val outline =
                CircleNode((iconSize + (strokeWidth - 2) * 2) / 2).apply {
                    name = "typeImageOutline"
                    y = styles.num("y", 0.0) + iconSize / 2
                    fill(styles.str("strokeColor"))
                    if (styles.bool("outlineHasStroke")) {
                        this.strokeWidth = 2.0
                        val half = ((iconSize + 2 * strokeWidth) / 2).toFloat()
                        stroke =
                            Fill.Linear(
                                Point(-half, 0f),
                                Point(half, 0f),
                                intArrayOf(0xFF7E7979.toInt(), 0xFFD1D7D5.toInt()),
                                floatArrayOf(0f, 1f),
                            )
                    }
                    x = icon.x + iconSize / 2 + styles.num("outlineModifier", 0.0)
                }
            group.add(outline)
            outline.moveToBottom()
        }
    }
}

/**
 * Ours: the battle style marks (Single, Rapid and Fusion Strike), one under the other, as the Sword & Shield cards print
 * them: the first centred at `y`, each next `pitch` lower, all ending at `right` from the card's left. Each is its picture
 * in the pack (`marks/<style>.webp`), drawn at a quarter of its size, as the pictures are kept four times the print's.
 */
class BattleStyleMarks(styles: Styles, viewer: CardViewer) : Component("battleStyles", styles, viewer) {
    private var marks: List<BattleStyle> = emptyList()

    init {
        setStyles(styles)
    }

    fun set(marks: List<BattleStyle>) {
        this.marks = marks
        refresh()
    }

    override fun refresh() {
        group.destroyChildren()
        if (!isVisible || !styles.has("right") || marks.isEmpty()) {
            hide()
            return
        }
        show()
        val scale = styles.num("scale", 1.0) / PICTURE_DENSITY
        marks.forEachIndexed { i, mark ->
            val n = Parts.imageNode(image(src(mark)), MARK) ?: return@forEachIndexed
            n.width = n.width * scale
            n.height = n.height * scale
            n.x = styles.num("right", 0.0) - n.width
            n.y = styles.num("y", 0.0) + i * styles.num("pitch", 0.0) - n.height / 2
            group.add(n)
        }
    }

    companion object {
        private const val MARK = "battleStyle"

        /** How many times the print's size the mark pictures are kept. */
        private const val PICTURE_DENSITY = 4.0

        /** Where [mark]'s picture is. */
        fun src(mark: BattleStyle) = "${CardViewer.PACK}marks/${mark.slug}.webp"
    }
}
