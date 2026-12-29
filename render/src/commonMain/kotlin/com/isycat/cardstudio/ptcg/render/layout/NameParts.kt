package com.isycat.cardstudio.ptcg.render.layout

import com.isycat.cardstudio.ptcg.render.konva.Fill
import com.isycat.cardstudio.ptcg.render.konva.Group
import com.isycat.cardstudio.ptcg.render.konva.ImageNode
import com.isycat.cardstudio.ptcg.render.konva.Node
import com.isycat.cardstudio.ptcg.render.konva.Text
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import org.jetbrains.skia.Point
import kotlin.math.max
import kotlin.math.min

/** A text colour from the styles: a CSS colour, or the site's gradient stops (`[0, "#fff", 1, "#aaa"]`). */
internal fun colorFill(styles: Styles, key: String, start: Point, end: Point): Fill? {
    styles.str(key)?.let { return Fill.of(it) }
    val stops = styles.list(key) ?: return null
    return gradient(stops, start, end)
}

internal fun gradient(stops: JsonArray, start: Point, end: Point): Fill? {
    val offsets = mutableListOf<Float>()
    val colors = mutableListOf<Int>()
    for (i in 0 until stops.size - 1 step 2) {
        val o = (stops[i] as? JsonPrimitive)?.content?.toFloatOrNull() ?: continue
        val c = com.isycat.cardstudio.ptcg.render.konva.Css.color((stops[i + 1] as? JsonPrimitive)?.content) ?: continue
        offsets.add(o)
        colors.add(c)
    }
    if (colors.isEmpty()) return null
    return Fill.Linear(start, end, colors.toIntArray(), offsets.toFloatArray())
}

/** The hit points: the number digit by digit, and the "HP" beside it. */
class Hitpoints(styles: Styles, viewer: CardViewer, private val name: NameComponent) : Component("hitpoints", styles, viewer) {
    private val hpValue = Group(VALUE)
    private val hpText = Text().also { it.name = "hpText" }
    private var value: String? = null
    private var hpTextValue: String? = null

    init {
        group.add(hpValue, hpText)
        setStyles(styles)
    }

    fun setHitpoints(v: String?) {
        value = v
        if (!isVisible) return
        hpValue.destroyChildren()
        if (v == null) {
            hpText.text = ""
            hide()
        } else {
            show()
            val label = hpTextValue ?: styles["hpText"].str("text") ?: ""
            hpText.text = if (styles["hpText"].bool("isAfterValue") && label.isNotEmpty()) " $label" else label
            val digits =
                Parts.digitTexts(
                    value = v,
                    config = { t ->
                        t.name = VALUE
                        t.fontFamily = styles["hpValue"].str("fontFamily") ?: "Arial"
                        t.fill = colorFill(styles, "color", Point(0f, 0f), Point(1f, 0f))
                        t.align = "left"
                        t.fontSize = styles["hpValue"].num("fontSize", 12.0)
                        t.letterSpacing = 0.97
                    },
                    oneLetterSpacing = 0.76,
                    outlineColor = styles.str("outlineColor"),
                    outlineStrokeWidth = 6.0,
                    outlineName = OUTLINE,
                )
            digits.chars.forEach { hpValue.add(it) }
            digits.outlines.forEach {
                hpValue.add(it)
                it.moveToBottom()
            }
        }
        reposition()
    }

    override fun reposition() {
        if (!isVisible) return
        var x = 0.0
        val chars = hpValue.findByName(VALUE).map { it as Text }
        val outlines = hpValue.findByName(OUTLINE).reversed()
        var total = 0.0
        chars.forEachIndexed { i, c ->
            c.x = if (c.text == "1") x - 3 else x
            outlines.getOrNull(i)?.x = c.x
            val advance = c.textWidth * c.letterSpacing
            x += advance
            total += advance
        }
        total *= styles["hpValue"].num("scaleX", 1.0)
        val labelWidth = hpText.textWidth * hpText.scaleX
        val after = styles["hpText"].bool("isAfterValue")
        hpValue.x = cardWidth - total - styles["hpValue"].num("right", 0.0) - (if (after) labelWidth else 0.0)
        hpText.x = if (after) hpValue.x + total else hpValue.x - labelWidth - styles["hpValue"].num("textGap", 0.0)
        name.refresh()
    }

    /** Where the HP's left edge is, so the name stops short of it. */
    fun contentLeftX(): Double? = if (isVisible && hpText.visible && group.visible) min(hpValue.x, hpText.x) else null

    fun setHpText(v: String?) {
        hpTextValue = v
        if (isVisible) setHitpoints(value)
    }

    override fun refresh() {
        setHitpoints(value)
        name.refresh()
    }

    override fun applyStyles(s: Styles) {
        val t = if (s["hpText"].bool("isAfterValue")) s["hpValue"] else s["hpText"]
        hpValue.y = s["hpValue"].num("y", 0.0)
        hpText.fontSize = t.num("fontSize", 12.0)
        hpText.fontFamily = t.str("fontFamily") ?: "Arial"
        hpText.scaleX = t.num("scaleX", 1.0)
        hpValue.scaleX = s["hpValue"].num("scaleX", 1.0)
        hpText.y = t.num("y", 0.0)
        hpText.fill = colorFill(s, "color", Point(0f, 0f), Point(1f, 0f))
        hpText.outline(s.str("outlineColor"), 6.0)
    }

    companion object {
        private const val VALUE = "hpValue"
        private const val OUTLINE = "hpValueOutline"
    }
}

/**
 * The name, with the small words before and after it (the owner's "Lotte's" and a suffix) and the name symbols (ex,
 * V…), squeezed across to fit before the HP.
 */
class NameComponent(styles: Styles, viewer: CardViewer) : Component("nameGroup", styles, viewer) {
    override val hidesOnHiddenStyles = false

    var hitpoints: Hitpoints? = null

    private val scaleGroup = Group()
    private val nameText = Group("name")
    private val subname = Group("subname")
    private val surname = Group("surname")
    private val secondName = Group("secondName")
    private var subnameSymbol: ImageNode? = null
    private var surnameSymbol: ImageNode? = null
    private var nameValue = ""
    private var subnameValue = ""
    private var surnameValue = ""
    private var customSurnameSymbolSrc: String? = null
    private var placing = false
    private var oneLineWidth = 0.0
    private var twoLines = false

    init {
        group.add(scaleGroup)
        scaleGroup.add(nameText, subname, surname)
        group.add(secondName)
        setStyles(styles)
    }

    private fun wordFill(endY: Double, from: Styles = styles) = colorFill(
        from,
        "color",
        Point(0f, (-(2 * styles.num("fontSize", 0.0))).toFloat()),
        Point(styles.num("maxWidth")?.takeIf { it != 0.0 }?.toFloat() ?: 500f, endY.toFloat()),
    )

    fun setName(v: String?) {
        nameValue = v ?: ""
        if (!isVisible) {
            hide()
            return
        }
        updateSecondName()
        writeName(nameText, nameValue, styles)
        oneLineWidth = nameText.width
        twoLines = false
        reposition()
    }

    /**
     * [text] in the name's words into [parent], at [size]'s font size and width (the name's own, or its two lines'), its
     * small words small unless [smallFull].
     */
    private fun writeName(parent: Group, text: String, size: Styles, smallFull: Boolean = false) {
        val fill = wordFill(2 * styles.num("fontSize", 0.0))
        val base = styles.num("fontSize", 0.0)
        val scale = if (base == 0.0) 1.0 else size.num("fontSize", base) / base
        ModifiedText.create(
            text = text,
            parent = parent,
            wordConfig =
            WordConfig(
                name = PART,
                fontFamily = styles.str("fontFamily"),
                fontSize = size.num("fontSize"),
                scaleX = size.num("scaleX"),
                letterSpacing = styles.num("letterSpacing"),
                apply = { it.fill = fill },
            ),
            outlineColor = styles.str("outlineColor"),
            strokeWidth = styles.num("strokeWidth", 5.0),
            options =
            if (smallFull) {
                ModifiedTextOptions(smallSize = size.num("fontSize"), smallScaleX = size.num("scaleX"), bigSize = 60.0 * scale)
            } else {
                ModifiedTextOptions(smallSize = 32.0 * scale, smallScaleX = 0.75, bigSize = 60.0 * scale)
            },
        )
        for (n in parent.findByName(PART)) {
            val t = n as Text
            if (t.text == "[" || t.text == "]") t.y += -4 * scale
        }
    }

    /**
     * Ours: the name on one line, or on two where the design sets a long name that way (the TAG TEAM cards break a name
     * that would be squeezed narrower than `twoLines.minScale` after its first "&").
     */
    private fun chooseLines(limit: Double) {
        val lines = styles.obj("twoLines")
        val split = nameValue.indexOf('&').takeIf { it > 0 && nameValue.substring(it + 1).isNotBlank() }
        val natural = nameText.x + oneLineWidth
        val two = lines != null && split != null && !surname.visible && natural > 0 && limit / natural < lines.num("minScale", 0.0)
        if (two == twoLines) return
        twoLines = two
        if (two) {
            writeTwoLines(lines!!, nameValue.substring(0, split!! + 1).trimEnd(), nameValue.substring(split + 1).trimStart())
        } else {
            writeName(nameText, nameValue, styles)
        }
    }

    /**
     * The print's two-line name: smaller, the first line flush left and the second set in under it, from [lines]'
     * `indent` when it's the longer line, else from `fromMiddle` past the first line's middle. A region set small on one
     * line is full size on two (Raichu & Alolan Raichu-GX UNM 54, Rowlet & Alolan Exeggutor-GX UNM 1).
     */
    private fun writeTwoLines(lines: Styles, first: String, second: String) {
        nameText.destroyChildren()
        val top = Group(LINE)
        val bottom = Group(LINE)
        nameText.add(top, bottom)
        writeName(top, first, lines, smallFull = true)
        writeName(bottom, second, lines, smallFull = true)
        top.y = lines.num("y", 0.0)
        bottom.y = top.y + lines.num("lineHeight", 0.0)
        bottom.x = if (bottom.width > top.width) lines.num("indent", 0.0) else top.width / 2 + lines.num("fromMiddle", 0.0)
        nameText.width = max(top.width, bottom.x + bottom.width)
    }

    fun setSubname(v: String?) {
        subnameValue = v ?: ""
        if (!isVisible) {
            hide()
            reposition()
            return
        }
        val s = styles["subname"]
        if (!s.bool("isVisible") || subnameValue.isEmpty()) {
            subname.hide()
            reposition()
            return
        }
        subname.show()
        val fill = wordFill(styles.num("fontSize", 0.0), if (s.has("color")) s else styles)
        ModifiedText.create(
            text = subnameValue,
            parent = subname,
            wordConfig =
            WordConfig(
                name = "subnamePart",
                fontFamily = s.str("fontFamily"),
                fontSize = s.num("fontSize"),
                scaleX = s.num("scaleX"),
                scaleY = s.num("scaleY"),
                letterSpacing = s.num("letterSpacing"),
                apply = { it.fill = fill },
            ),
            outlineColor = styles.str("outlineColor"),
            strokeWidth = 4.0,
        )
        reposition()
    }

    fun setSurname(v: String?) {
        surnameValue = v ?: ""
        if (!isVisible) {
            hide()
            reposition()
            return
        }
        val s = styles["surname"]
        if (!s.bool("isVisible") || surnameValue.isEmpty()) {
            surname.hide()
            reposition()
            return
        }
        surname.show()
        val fill = wordFill(styles.num("fontSize", 0.0))
        val size = s.num("fontSize", 0.0)
        ModifiedText.create(
            text = surnameValue,
            parent = surname,
            wordConfig =
            WordConfig(
                name = "surnamePart",
                fontFamily = s.str("fontFamily"),
                fontSize = s.num("fontSize"),
                scaleX = s.num("scaleX"),
                scaleY = s.num("scaleY"),
                letterSpacing = s.num("letterSpacing"),
                apply = { it.fill = fill },
            ),
            outlineColor = styles.str("outlineColor"),
            strokeWidth = 4.0,
            options = ModifiedTextOptions(
                bigSize = 1.5 * size,
                smallSize = s.num("smallFontSize") ?: (0.75 * size),
                smallScaleX = s.num("smallScaleX"),
                smallOnBaseline = s.bool("smallOnBaseline"),
            ),
        )
        reposition()
    }

    private fun updateSecondName() {
        val s = styles["secondName"]
        if (!isVisible || !s.bool("isVisible")) {
            secondName.hide()
            return
        }
        secondName.show()
        val layout =
            ModifiedText.create(
                text = nameValue,
                parent = secondName,
                wordConfig =
                WordConfig(
                    name = "secondNamePart",
                    fontFamily = styles.str("fontFamily"),
                    fontSize = s.num("fontSize"),
                    scaleX = styles.num("scaleX"),
                    letterSpacing = styles.num("letterSpacing"),
                    fill = "#000",
                ),
                outlineColor = "#fff",
                strokeWidth = 5.0,
                options = ModifiedTextOptions(smallSize = 32.0, smallScaleX = 0.75, bigSize = 60.0),
                wrap = true,
                maxLines = 2,
                maxWidth = s.num("width", 0.0),
                maxHeight = s.num("height"),
                shrinkFontToFitWidth = true,
            )
        secondName.offsetY = -(s.num("height", 0.0) - layout.height) / 2
        secondName.x = s.num("x", 0.0)
        secondName.y = s.num("y", 0.0)
        secondName.rotation = s.num("rotation", 0.0)
    }

    override fun refresh() {
        setName(nameValue)
        setSubname(subnameValue)
        setSurname(surnameValue)
    }

    /**
     * The name, prefix, suffix and level, each its own words. The name's symbols are the name's, or apart from it where
     * a prefix or suffix is printed between them; so is the second name of the cards that print it twice.
     */
    override fun pieces(): List<CardStage.Piece> {
        fun box(nodes: List<Node>) = Node.union(nodes.mapNotNull { it.clientRect(null) })
        val before = listOf(subname).filter { box(listOf(it)) != null }
        val (suffix, level) = afterName()
        val symbols = listOfNotNull(subnameSymbol, surnameSymbol)
        val name = box(listOf(nameText) + symbols)
        val between = name != null && (before + suffix + level).any { n -> box(listOf(n))?.let { it.intersect(name) } != null }
        val apart = symbols.takeIf { between }.orEmpty()
        return listOf(
            CardStage.Piece("name", "Name", listOf(nameText) + (symbols - apart.toSet())),
            CardStage.Piece("name:prefix", "Prefix", before),
            CardStage.Piece("name:suffix", "Suffix", suffix),
            CardStage.Piece("name:level", "Level", level),
        ) + apart.mapIndexed { i, symbol -> CardStage.Piece("name:symbol$i", "Name", listOf(symbol)) } +
            CardStage.Piece("name:second", "Name", listOf(secondName))
    }

    /** What is printed after the name: the suffix's words, and the level's, from its `LV.` on. */
    private fun afterName(): Pair<List<Node>, List<Node>> {
        if (!surname.visible) return emptyList<Node>() to emptyList()
        if (!styles["surname"].bool("isLevel")) return listOf(surname) to emptyList()
        val lines = surname.children.filterIsInstance<Group>().map { line ->
            val from = line.children.indexOfLast { it is Text && it.text == LEVEL }.takeIf { it >= 0 } ?: line.children.size
            line.children.take(from) to line.children.drop(from)
        }
        return lines.flatMap { it.first } to lines.flatMap { it.second }
    }

    /** The symbol after the name: the custom picture's, or the design's. */
    private fun surnameSymbolStyles(): Styles? = customSymbolStyles() ?: styles.obj("surnameSymbol")

    private fun customSymbolStyles(): Styles? {
        val src = customSurnameSymbolSrc ?: return null
        if (!isVisible) return null
        return Styles(
            kotlinx.serialization.json.JsonObject(
                mapOf(
                    "src" to JsonPrimitive(src),
                    "height" to JsonPrimitive(styles.num("fontSize", 0.0)),
                    "yOffset" to JsonPrimitive(0),
                    "gap" to JsonPrimitive(4),
                ),
            ),
        )
    }

    override fun reposition() {
        if (!isVisible || placing) return
        val p = subnameSymbol
        val m = surnameSymbol
        val sub = styles["subname"]
        val subAligned = sub.bool("isVisible") && sub.bool("isAlignedWithName") && subname.hasChildren()
        val c = if (subAligned && subname.visible) sub.num("offsetX", 0.0) else 0.0
        val right = styles.num("right")
        if (right == null) group.x = styles.num("x", 0.0) - c
        val h = surnameSymbolStyles()
        val gap = h?.num("gap", 0.0) ?: 0.0
        val w = cardWidth
        val symbolsWidth = (if (p != null) p.width + gap else 0.0) + (if (m != null) m.width + gap else 0.0)
        val maxW = styles.num("maxWidth")?.takeIf { it != 0.0 } ?: w
        val limit =
            if (right != null) {
                maxW - symbolsWidth
            } else {
                val hpLeft = hitpoints?.contentLeftX()
                val hpGap = styles.num("hpGap", HP_GAP)
                min(w - group.x - (if (hpLeft != null) w - hpLeft + hpGap else 0.0) - (m?.width ?: 0.0), maxW - symbolsWidth)
            }.let { l -> styles.num("textMaxWidth")?.let { min(l, it) } ?: l }
        nameText.x = if (subAligned && subname.visible) subname.x + subname.width + styles.num("nameGap", 0.0) else 0.0
        chooseLines(limit)
        surname.x = nameText.x + nameText.width + (if (surname.hasChildren()) styles.num("nameGap", 0.0) else 0.0)
        val fontSize = styles.num("fontSize", 0.0)
        if (h != null) {
            p?.y = (fontSize - p.height) / 2 + h.num("yOffset", 0.0)
            m?.y = (fontSize - m.height) / 2 + h.num("yOffset", 0.0)
        }
        scaleGroup.x = if (p != null) p.width + gap else 0.0
        scaleGroup.width = if (surname.visible) surname.x + surname.width else nameText.x + nameText.width
        if (sub.bool("isVisible") && !sub.bool("isAlignedWithName")) {
            subname.x = w - subname.width - sub.num("right", 0.0) - styles.num("x", 0.0)
        }
        ModifiedText.fitNodeInWidth(scaleGroup, limit)
        m?.x = scaleGroup.x + scaleGroup.width * scaleGroup.scaleX + gap
        if (right != null) {
            val end = if (m != null) m.x + m.width else scaleGroup.x + scaleGroup.width * scaleGroup.scaleX
            group.x = w - end - right - c
            if (sub.bool("isVisible") && !sub.bool("isAlignedWithName")) {
                subname.x = w - subname.width - sub.num("right", 0.0) - group.x
            }
        }
        applyHiddenState()
    }

    private fun applyHiddenState() {
        if (isVisible && styles.isHidden) {
            scaleGroup.hide()
            nameText.hide()
            subname.hide()
            surname.hide()
            subnameSymbol?.hide()
            surnameSymbol?.hide()
        }
    }

    /** A picture to print after the name instead of the design's symbol (or null for the design's). */
    fun setCustomSurnameSymbol(src: String?) {
        customSurnameSymbolSrc = src
        if (!isVisible) return
        surnameSymbol?.destroy()
        surnameSymbol = surnameSymbolStyles()?.let(::nameSymbol)
        reposition()
    }

    private fun nameSymbol(s: Styles): ImageNode? {
        val node = Parts.imageNode(image(s.str("src"))) ?: return null
        when {
            s.has("height") -> node.scaleToHeight(s.num("height", 0.0))
            s.has("width") -> node.scaleToWidth(s.num("width", 0.0))
        }
        group.add(node)
        return node
    }

    override fun onStylesUpdated(s: Styles) {
        placing = true
        if (!s["subname"].bool("isVisible")) subname.hide()
        if (!s["surname"].bool("isVisible")) surname.hide()
        refresh()
        if (s["surname"].bool("isVisible")) {
            surname.y =
                s.num("fontSize", 0.0) - s["surname"].num("fontSize", 0.0) * s["surname"].num("scaleY", 1.0) -
                s["surname"].num("offsetY", 0.0)
        }
        group.y = s.num("y", 0.0)
        group.x = s.num("x", 0.0)
        val sub = s["subname"]
        if (sub.bool("isVisible")) {
            if (sub.bool("isAlignedWithName")) {
                scaleGroup.add(subname)
                subname.height = s.num("fontSize", 0.0)
                subname.y = s.num("fontSize", 0.0) - sub.num("fontSize", 0.0) * sub.num("scaleY", 1.0) - sub.num("offsetY", 0.0)
                subname.x = 0.0
            } else {
                subname.height = sub.num("fontSize", 0.0)
                group.add(subname)
                subname.y = sub.num("y", 0.0) - s.num("y", 0.0)
            }
        }
        subnameSymbol?.destroy()
        subnameSymbol = s.obj("subnameSymbol")?.let(::nameSymbol)
        surnameSymbol?.destroy()
        surnameSymbol = surnameSymbolStyles()?.let(::nameSymbol)
        placing = false
        refresh()
    }

    override fun hide() {
        group.hide()
        scaleGroup.hide()
        nameText.hide()
        subname.hide()
        surname.hide()
        secondName.hide()
        subnameSymbol?.hide()
        surnameSymbol?.hide()
    }

    override fun show() {
        group.show()
        scaleGroup.show()
        nameText.show()
        subname.show()
        surname.show()
        secondName.show()
        subnameSymbol?.show()
        surnameSymbol?.show()
    }

    companion object {
        private const val PART = "namePart"

        /** What the level's words start with. */
        const val LEVEL = "LV."
        private const val LINE = "nameLine"

        /** How far short of the HP the name and its symbol stop, unless the design says (`hpGap`). */
        private const val HP_GAP = 20.0
    }
}
