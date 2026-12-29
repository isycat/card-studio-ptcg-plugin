package com.isycat.cardstudio.ptcg.render.layout

import com.isycat.cardstudio.ptcg.render.konva.Group
import kotlin.math.max
import kotlin.math.min

/**
 * The effect text of trainers and energy (and the rule box), justified in its box, shrunk to fit, and stacked under
 * the moves on the designs that have both.
 */
class Description(styles: Styles, viewer: CardViewer, private var ruleBox: Styles, private var typeIcons: Styles) :
    Component("description", styles, viewer) {
    var moves: Moves? = null
    private val content = Group(CONTENT)
    private var value = ""
    private var fontScale = 1.0
    private var stackLift = 0.0
    private var textAfterOverride: String? = null
    private var ruleBoxValue: String? = null

    init {
        group.add(content)
        setStyles(styles)
    }

    fun setStyles(s: Styles, ruleBox: Styles?, typeIcons: Styles?) {
        ruleBox?.let { this.ruleBox = it }
        typeIcons?.let { this.typeIcons = it }
        setStyles(s)
    }

    private fun textAfter(): String = if (isVisible &&
        styles.str("textAfter") != null
    ) {
        textAfterOverride ?: styles.str("textAfter")!!
    } else {
        ""
    }

    private fun ruleText(): String = if (ruleBox.isVisible) ruleBoxValue ?: ruleBox.str("text") ?: "" else ""

    fun setDescription(v: String?) {
        value = v ?: ""
        content.destroyChildren()
        if (!isVisible) {
            hide()
            reposition("self")
            return
        }
        val after = textAfter()
        val rule = ruleText()
        if (value.isEmpty() && after.isEmpty() && rule.isEmpty()) {
            hide()
            reposition("self")
            return
        }
        show()
        val mark = TextParser.RULE_BOX_MARK
        val text =
            (if (rule.isNotEmpty()) "$mark$rule$mark\n\n" else "") + value +
                (if (after.isNotEmpty()) (if (value.isNotEmpty()) " " else "") + after else "")
        ModifiedText.create(
            text = text,
            parent = content,
            wordConfig =
            WordConfig(
                name = "descriptionWord",
                fill = styles.str("color"),
                fontSize = styles.num("fontSize", 0.0) * fontScale,
                lineHeight = styles.num("lineHeight"),
                fontFamily = styles.str("fontFamily"),
                scaleX = styles.num("scaleX"),
            ),
            outlineColor = styles.str("outlineColor"),
            wrap = true,
            align = styles.str("textAlign") ?: "justify",
            maxWidth = styles.num("width", 0.0),
            maxHeight = styles.num("height", 0.0) + styles.num("topPadding", 0.0) + styles.num("bottomPadding", 0.0),
            emptyLineHeight = styles.num("emptyLineHeight")?.takeIf { it != 0.0 }?.times(fontScale),
            // Ours: the space the printed cards leave between paragraphs.
            paragraphGap = styles.num("paragraphGap", 0.0) * fontScale,
            minLineHeight = styles.num("minLineHeight"),
            options =
            ModifiedTextOptions(
                smallSize = styles.num("smallSize")?.takeIf { it != 0.0 }?.times(fontScale),
                smallSizeLineHeight = styles.num("smallSizeLineHeight"),
                ruleBoxLineHeight = if (ruleBox.isVisible) ruleBox.num("lineHeight") else null,
                ruleBoxSize = if (ruleBox.isVisible) ruleBox.num("fontSize")?.takeIf { it != 0.0 }?.times(fontScale) else null,
            ),
            textIcons = viewer.textIcons(typeIcons),
            marks = TextMark.of(styles.obj("textMarks")),
        )
        reposition("self")
    }

    fun setFontScale(s: Double) {
        if (fontScale != s) {
            fontScale = s
            setDescription(value)
        }
    }

    fun contentHeight() = content.height

    fun setTextAfter(v: String?) {
        if (textAfterOverride != v) {
            textAfterOverride = v
            setDescription(value)
        }
    }

    fun setRuleBox(v: String?) {
        ruleBoxValue = v
        setDescription(value)
    }

    override fun refresh() = setDescription(value)

    fun setStackLift(v: Double) {
        stackLift = v
        content.y = stackTop() - v
    }

    /** Where the text starts over moves. Ours: the site's 12 for every design. */
    private fun stackTop() = styles.num("stackTop", 12.0)

    /** The rule box's lines and the effect's, where a rule box is printed. */
    override fun pieces(): List<CardStage.Piece> {
        val (rule, effect) = content.children.partition { line ->
            line is Group && line.children.any { it.attrs[ModifiedText.RULE_BOX] == true }
        }
        if (rule.isEmpty()) return emptyList()
        return listOf(CardStage.Piece("effect", "Effect", effect), CardStage.Piece("rule", "Rule box", rule))
    }

    override fun reposition() = reposition(null)

    fun reposition(from: String?) {
        if (from != "self") setDescription(value)
        if (!isVisible) {
            hide()
            return
        }
        show()
        val movesGroup = moves?.group
        val items = movesGroup?.findByName(Moves.MOVE)
        if (styles.num("rotation", 0.0) == 0.0 && movesGroup?.visible == true && !items.isNullOrEmpty()) {
            content.y = stackTop() - stackLift
            val first = items.first()
            val last = items.last()
            val n = first.y + movesGroup.y - styles.num("y", 0.0)
            val l = last.y + last.height
            val d = content.y + content.height + (if (content.height != 0.0) 12 else 0) - n
            if (d > 0 && l > movesGroup.height && moves?.isFitEnabled() != true) content.y -= d
            if (from != "moves") moves?.reposition("description")
        } else {
            val e = content.height
            val t = styles.num("height", 0.0) + styles.num("bottomPadding", 0.0)
            if (e <= t) {
                val i =
                    when (styles.str("align")) {
                        "center" -> (styles.num("height", 0.0) - e) / 2
                        "bottom" -> styles.num("height", 0.0) - e
                        else -> 0.0
                    }
                // Ours: the printed cards start a short text where they start a two-line one, and centre only longer ones.
                val y = min(i + styles.num("contentOffsetY", 0.0), styles.num("maxTop") ?: Double.MAX_VALUE)
                content.y = min(max(y, 0.0), t - e)
            } else {
                content.y = t - e
            }
        }
    }

    override fun applyStyles(s: Styles) {
        group.x = s.num("x", 0.0)
        group.y = s.num("y", 0.0)
        group.width = s.num("width", 0.0)
        content.width = s.num("width", 0.0)
        group.height = s.num("height", 0.0)
        group.rotation = s.num("rotation", 0.0)
    }

    companion object {
        const val CONTENT = "descriptionContent"
    }
}
