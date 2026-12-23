package com.isycat.cardstudio.ptcg.render.layout

import com.isycat.cardstudio.ptcg.model.TextStyle
import com.isycat.cardstudio.ptcg.render.konva.Fill
import com.isycat.cardstudio.ptcg.render.konva.Group
import com.isycat.cardstudio.ptcg.render.konva.ImageNode
import com.isycat.cardstudio.ptcg.render.konva.LineNode
import com.isycat.cardstudio.ptcg.render.konva.Node
import com.isycat.cardstudio.ptcg.render.konva.Text
import kotlinx.serialization.json.JsonPrimitive
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/** One energy of a cost: a type id (`"-1"` for the empty cost's blank) times [amount], or a picture. */
data class EnergyCost(val typeId: String, val amount: Int = 1, val customSrc: String? = null)

/** An ability or attack as the site's editor hands it to the viewer. */
data class MoveData(
    val id: String,
    val name: String = "",
    val isAbility: Boolean = false,
    /** The badge before an ability's name ([AbilityImage]), or null for the design's own. */
    val abilityImage: String? = null,
    /** The badge's picture, with [AbilityImage.CUSTOM]. */
    val customAbilityImage: String? = null,
    val description: String = "",
    val energyCost: List<EnergyCost> = emptyList(),
    /** `plus` or `minus` after the cost. */
    val energyCostModifier: String? = null,
    val damageAmount: String = "",
    /** `times`, `plus` or `minus` after the damage. */
    val damageModifier: String? = null,
    /** This move's overrides by the site's field names (`moveName`, `moveDamage`, `moveDescription`, `moveTypeIcon`). */
    val textStyles: Map<String, TextStyle> = emptyMap(),
    /** Ours: how far the card moves this move down from where the layout puts it ([com.isycat.cardstudio.ptcg.model.Move.offsetY]). */
    val offsetY: Double = 0.0,
)

/** The site's ability badge ids. */
object AbilityImage {
    const val CUSTOM = "0"
    const val ABILITY = "1"
    const val POKE_POWER = "2"
    const val POKE_BODY = "3"
}

/**
 * The abilities and attacks: each a name, an energy cost or badge, damage and text, laid out in the moves box the way
 * the site does (spread, centred, stacked at the bottom or under the effect text), with the text shrunk until it all
 * fits.
 */
class Moves(styles: Styles, viewer: CardViewer, private var typeIcons: Styles) : Component("moves", styles, viewer) {
    var description: Description? = null
    private var data: List<MoveData> = emptyList()
    private var items: List<Item> = emptyList()
    private var descriptionFontScale = 1.0
    private var vstarFontScale = 1.0
    private var fitOverflow = Overflow(0.0)
    private var isFitting = false
    private var textAfterOverride: String? = null
    private var cardTextStyles = CardTextStyles.NONE

    private class Item(val data: MoveData, val group: Group)

    private class Overflow(val moves: Double, val vstarMove: Double? = null)

    init {
        setStyles(styles)
    }

    /** The site's moves styles take the open text area's padding where the design has one. */
    override fun setStyles(s: Styles) {
        val open =
            if (s.isVisible && s.bool("hasOpenTextArea")) {
                s.with("topPadding", JsonPrimitive(s.num("openTopPadding") ?: s.num("topPadding")))
                    .with("bottomPadding", JsonPrimitive(s.num("openBottomPadding") ?: s.num("bottomPadding")))
            } else {
                s
            }
        super.setStyles(open)
    }

    fun setTypeIcons(t: Styles) {
        typeIcons = t
    }

    fun setTextStyles(t: CardTextStyles) {
        cardTextStyles = t
    }

    fun setTextAfter(v: String?) {
        if (textAfterOverride != v) {
            textAfterOverride = v
            refresh()
        }
    }

    override fun refresh() = setMoves(data)

    fun setMoves(list: List<MoveData>) {
        data = list
        if (data.isEmpty()) {
            group.destroyChildren()
            items = emptyList()
            hide()
            return
        }
        show()
        val built =
            data.mapNotNull { m ->
                if (isVisible && styles.bool("hideAbilities") && m.isAbility) return@mapNotNull null
                Item(m, Group(MOVE)).also { updateMoveNode(it) }
            }
        group.destroyChildren()
        items = built
        reposition()
    }

    private fun isGXMove(m: MoveData) = isVisible && styles.bool("hasGXMove") && m.id == data.lastOrNull { !it.isAbility }?.id

    private fun isVStarMove(m: MoveData) = isVisible && styles.bool("hasVStarMove") && m.id == data.lastOrNull()?.id

    private fun vstarMoveHeight() = styles.num("vstarMoveHeight")?.takeIf { it != 0.0 }

    private fun hasVStarBand() = isVisible && styles.bool("hasVStarMove") && vstarMoveHeight() != null && items.isNotEmpty()

    private fun moveFontScale(m: MoveData) = if (hasVStarBand() && isVStarMove(m)) vstarFontScale else descriptionFontScale

    /** The site's `getNameFontSize`: abilities may set their own. */
    private fun nameFontSize(isAbility: Boolean) =
        (if (isAbility) styles.num("abilityNameFontSize") else null) ?: styles.num("nameFontSize", 0.0)

    private fun padding() = styles.num("topPadding", 0.0) + styles.num("bottomPadding", 0.0)

    private fun firstAbilityOffsetY() = if (data.firstOrNull()?.isAbility == true) styles.num("firstAbilityOffsetY") ?: 0.0 else 0.0

    private fun textAfter(m: MoveData): String {
        val after =
            when {
                isGXMove(m) -> styles.str("gxTextAfter")
                isVStarMove(m) -> styles.str("vstarTextAfter")
                else -> styles.str("textAfter")
            }
        return if (after.isNullOrEmpty()) "" else textAfterOverride ?: after
    }

    private fun descriptionText(m: MoveData, after: String) =
        m.description + if (after.isNotEmpty()) (if (m.description.isNotEmpty()) " " else "") + after else ""

    private fun look(m: MoveData, field: String, color: String?, outlineColor: String?) =
        TextLooks.resolve(color, outlineColor, cardTextStyles.layers(field) + m.textStyles[field])

    private fun damageLook(m: MoveData) = if (isGXMove(m)) {
        look(m, "moveDamage", GX_COLOR, null)
    } else {
        look(m, "moveDamage", styles.str("color"), styles.str("outlineColor"))
    }

    private fun damageHeight() = styles.num("damageFontSize", 0.0) * (styles.num("damageScaleY") ?: 1.0)

    private fun createDescriptionText(parent: Group, text: String, m: MoveData, maxWidth: Double? = null) {
        if (!isVisible) return
        val gx = isGXMove(m)
        val look = look(m, "moveDescription", if (gx) styles.str("gxDescriptionColor") else styles.str("color"), styles.str("outlineColor"))
        val scale = moveFontScale(m)
        val word =
            WordConfig(
                name = "moveDescriptionPart",
                letterSpacing = -0.1,
                fontFamily = styles.str("descriptionFontFamily"),
                scaleX = styles.num("descriptionScaleX") ?: 0.97,
                fill = look.color,
                fontSize = if (gx) {
                    styles.num("gxDescriptionFontSize")?.takeIf { it != 0.0 }?.times(scale)
                } else {
                    styles.num("descriptionFontSize", 0.0) *
                        scale
                },
                lineHeight = if (gx) styles.num("gxDescriptionLineHeight") else styles.num("descriptionLineHeight"),
            )
        // Ours: a design may give the GX attack's text a box of its own (`gxDescriptionHeight`), as the TAG TEAMs print
        // it: the text set smaller till it fits, and the box as tall whatever it holds, so the GX bar keeps its place.
        val box = styles.num("gxDescriptionHeight")?.takeIf { gx && it > 0.0 }
        ModifiedText.create(
            text = text,
            parent = parent,
            wordConfig = word,
            wrap = true,
            align = "justify",
            maxWidth = maxWidth ?: (styles.num("width", 0.0) - styles.num("moveTextPaddingRight", 0.0)),
            outlineColor = look.outlineColor,
            options = ModifiedTextOptions(smallSize = 18 * scale, bigSize = 40 * scale),
            maxHeight = box,
            textIcons = viewer.textIcons(typeIcons),
            marks = TextMark.of(styles.obj("textMarks")),
        )
        if (box != null) parent.height = box
    }

    private fun updateMoveNode(item: Item) {
        if (!isVisible) return
        val m = item.data
        val gx = isGXMove(m)
        val badge = if (m.isAbility) {
            m.abilityImage
                ?: if (styles.bool("hasPokeBodyPower")) AbilityImage.POKE_POWER else AbilityImage.ABILITY
        } else {
            null
        }
        val gxBackground =
            styles.str("gxMoveBackgroundSrc")?.takeIf { gx }?.let { src ->
                image(src)?.let { img ->
                    ImageNode(img).apply {
                        name = "gxMoveBackground"
                        scaleToWidth(styles.num("width", 0.0) + 60)
                        x = -10.0
                        y = styles.num("nameFontSize", 0.0) / 2 - height / 2 - 8 + 3
                    }
                }
            }
        val after = textAfter(m)
        val description =
            if (m.description.isEmpty() && after.isEmpty()) {
                null
            } else {
                Group(DESCRIPTION).also {
                    it.x = styles.num("moveTextPaddingLeft", 0.0)
                    it.y =
                        styles.num("nameFontSize", 0.0) +
                        styles.num(if (m.isAbility) "abilityNameDescriptionGap" else "attackNameDescriptionGap", 0.0)
                    createDescriptionText(it, descriptionText(m, after), m)
                }
            }
        var abilitySymbol: Node? = null
        var energy: Group? = null
        var damage: Group? = null
        var damageModifier: Text? = null
        if (m.isAbility) {
            val custom = badge == AbilityImage.CUSTOM && !m.customAbilityImage.isNullOrEmpty()
            val src =
                when {
                    custom -> m.customAbilityImage
                    badge == AbilityImage.POKE_POWER -> styles.str("pokePowerSymbolSrc")
                    badge == AbilityImage.POKE_BODY -> styles.str("pokeBodySymbolSrc")
                    else -> styles.str("abilitySymbolSrc")
                }
            abilitySymbol =
                image(src)?.let { img ->
                    ImageNode(img).apply {
                        x = styles.num("abilitySymbolX", 0.0)
                        name = ABILITY_SYMBOL
                        if (custom) {
                            scaleToHeight(
                                styles.num("abilitySymbolHeight", 0.0),
                            )
                        } else {
                            scaleToWidth(styles.num("abilitySymbolWidth", 0.0))
                        }
                        y = nameFontSize(true) / 2 - height / 2 + 2
                    }
                }
        } else {
            energy = energyGroup(m, gx)
            damage = damageGroup(m, gx)
            damageModifier = damageModifier(m, gx, damage)
        }
        val name = nameGroup(m, gx, badge)
        val content = Group(CONTENT)
        content.add(*listOfNotNull(gxBackground, name, description, abilitySymbol, energy, damage, damageModifier).toTypedArray())
        item.group.destroyChildren()
        item.group.add(content)
    }

    private fun energyGroup(m: MoveData, gx: Boolean): Group {
        val s = styles
        val iconLook = look(m, "moveTypeIcon", null, if (gx) null else s.str("typeIconOutlineColor"))
        val damageLook = damageLook(m)
        val size = s.num("energySize", 0.0)
        val gap = s.num("energyGap", 0.0)
        var x = s.num("energyPaddingLeft", 0.0)
        val centres = mutableListOf<Double>()
        val g = Group(ENERGY)
        val cost = m.energyCost.ifEmpty { listOf(EnergyCost("-1")) }
        var first = true
        for (e in cost) {
            val img = image(e.customSrc ?: typeIcons["map"].str(e.typeId)) ?: continue
            val proto =
                ImageNode(img).apply {
                    height = size
                    width = size
                    this.x = x
                    name = "moveEnergy-${e.typeId}"
                    y = s.num("nameFontSize", 0.0) / 2 - size / 2 + if (gx) -6 else 0
                }
            repeat(e.amount) {
                val n = if (first) 0.0 else gap
                first = false
                val icon = proto.clone().also { it.x = x + n }
                iconLook.outlineColor?.let { outline ->
                    g.add(
                        Parts.circleOutline(
                            size = size,
                            color = outline,
                            outlineSize = 2.0,
                            x = icon.x + size / 2 + typeIcons.num("widthModifier", 0.0),
                            y = icon.y + size / 2,
                        ),
                    )
                }
                centres.add(icon.x + size / 2)
                x += size + n
                g.add(icon)
                g.width += size + gap
            }
        }
        g.width -= gap
        m.energyCostModifier?.let { mod ->
            val t =
                Text(COST_MODIFIERS[mod] ?: "").apply {
                    name = "moveEnergyCostModifier"
                    this.x = x + gap
                    y = s.num("nameFontSize", 0.0) / 2 - 24 - 4 + if (gx) -8 else 0
                    width = size
                    fill(damageLook.color)
                    fontSize = if (gx) 52.0 else 48.0
                    fontFamily = "FuturaStdHeavy"
                    if (mod == "minus") {
                        scaleX = 1.7
                        scaleY = 1.15
                    }
                    outline(damageLook.outlineColor)
                }
            t.x += t.width / 2 - t.textWidth * t.scaleX / 2
            g.add(t)
            g.width += t.width + gap
        }
        val anchor = s.num("energyAnchorX")
        if (anchor != null && centres.isNotEmpty()) g.x = anchor - centres[min(1, centres.size - 1)]
        return g
    }

    private fun damageGroup(m: MoveData, gx: Boolean): Group? {
        if (m.damageAmount.isEmpty()) return null
        val s = styles
        val look = damageLook(m)
        val g = Group(DAMAGE).also { it.y = 1.0 + if (gx) -6 else 0 }
        val y = s.num("nameFontSize", 0.0) / 2 - damageHeight() / 2
        val numeric = m.damageAmount.trim().let { it.isEmpty() || it.toDoubleOrNull() != null }
        if (!numeric) {
            ModifiedText.create(
                text = m.damageAmount,
                parent = g,
                wordConfig =
                WordConfig(
                    name = DAMAGE,
                    y = y,
                    fill = look.color,
                    fontSize = s.num("damageFontSize"),
                    fontFamily = s.str("damageFontFamily"),
                    letterSpacing = s.num("damageLetterSpacing"),
                    scaleX = s.num("damageScaleX"),
                    scaleY = s.num("damageScaleY"),
                ),
                outlineColor = look.outlineColor,
                textIcons = viewer.textIcons(typeIcons),
            )
        } else {
            val digits =
                Parts.digitTexts(
                    value = m.damageAmount,
                    config = { t ->
                        t.name = DAMAGE
                        t.y = y
                        t.fill(look.color)
                        s.num("damageFontSize")?.let { t.fontSize = it }
                        s.str("damageFontFamily")?.let { t.fontFamily = it }
                        t.letterSpacing = s.num("damageLetterSpacing", 0.0)
                        s.num("damageScaleX")?.let { t.scaleX = it }
                        s.num("damageScaleY")?.let { t.scaleY = it }
                    },
                    oneLetterSpacing = 0.71,
                    outlineColor = look.outlineColor,
                )
            digits.chars.forEach { g.add(it) }
            g.width = digits.width
            for (o in digits.outlines) {
                g.add(o)
                o.moveToBottom()
            }
        }
        g.x = s.num("width", 0.0) - g.width
        return g
    }

    private fun damageModifier(m: MoveData, gx: Boolean, damage: Group?): Text? {
        val mod = m.damageModifier ?: return null
        val d = styles
        val look = damageLook(m)
        val u = d.num("damageModifierFontSize") ?: 28.0
        val minus = mod == "minus"
        val squash = minus && d.num("damageModifierScaleX") == null
        val h = d.num("damageModifierScaleY") ?: if (squash) 1.15 else 1.0
        val top =
            if (d.str("damageModifierAlign") == "bottom") {
                1 + d.num("nameFontSize", 0.0) / 2 + damageHeight() / 2 - u * h
            } else {
                d.num("damageFontSize", 0.0) / 2 - u / 2
            }
        val offsetY = (if (minus) d.num("damageMinusModifierOffsetY") else null) ?: d.num("damageModifierOffsetY") ?: 0.0
        val t =
            Text(DAMAGE_MODIFIERS[mod] ?: "").apply {
                name = DAMAGE_MODIFIER
                x = d.num("width", 0.0) + 3 - (if (gx) 2 else 0) + d.num("damageModifierOffsetX", 0.0)
                y = top + (if (gx) -6 else 0) + offsetY
                fill(look.color)
                fontSize = u
                fontFamily = d.str("damageModifierFontFamily") ?: d.str("damageFontFamily") ?: fontFamily
                if (squash) scaleX = 1.7
                d.num("damageModifierScaleX")?.let { scaleX = it }
                scaleY = h
                outline(look.outlineColor)
            }
        if (d.bool("shiftDamageModifier") && damage != null) {
            // Konva's client rect of a stroked text reaches half the stroke past its box.
            val stroke = if (t.strokeEnabled && t.stroke != null) t.strokeWidth else 0.0
            val right = t.x + (t.width + stroke / 2) * t.scaleX
            val over = right - d.num("width", 0.0)
            if (over > 0) {
                damage.x -= over
                t.x -= over
            }
        }
        return t
    }

    private fun nameGroup(m: MoveData, gx: Boolean, badge: String?): Group? {
        if (m.name.isEmpty()) return null
        val a = styles
        val color =
            if (m.isAbility) {
                when (badge) {
                    AbilityImage.POKE_POWER -> a.str("pokePowerNameColor")
                    AbilityImage.POKE_BODY -> a.str("pokeBodyNameColor")
                    else -> a.str("abilityNameColor")
                }
            } else {
                a.str("color")
            }
        val look = if (gx) look(m, "moveName", GX_COLOR, null) else look(m, "moveName", color, a.str("outlineColor"))
        val g =
            Group(NAME).also {
                it.y = (a.num("nameY") ?: 0.0) + if (gx) -8 else 0
                it.x = (if (m.isAbility) a.num("abilityNameX") else null) ?: a.num("nameX", 0.0)
            }
        ModifiedText.create(
            text = if (gx) "__${m.name}__ [X]" else m.name,
            parent = g,
            wordConfig =
            WordConfig(
                name = "moveNamePart",
                fill = look.color,
                fontSize = nameFontSize(m.isAbility),
                fontFamily = a.str("nameFontFamily"),
                scaleX = a.num("nameScaleX"),
            ),
            outlineColor = look.outlineColor,
            strokeWidth = 5.5,
            options = ModifiedTextOptions(bigSize = 50.0, smallSize = 30.0),
            textIcons = viewer.textIcons(typeIcons),
        )
        if (gx) {
            val line = g.children.lastOrNull() as? Group
            val symbol = line?.children?.getOrNull(line.children.size - 2)
            if (symbol is Text) {
                symbol.x -= 1
                symbol.y = 1.0
                symbol.fontSize = 43.5
            }
        }
        return g
    }

    /**
     * Where [move] (one of the moves' groups) would print the parts it hasn't got, by their names, in its own space: its
     * text under its name, and for an attack its energy cost at the start of the name's line and its damage at the end.
     */
    fun emptySlots(move: Group): Map<String, org.jetbrains.skia.Rect> {
        val item = items.firstOrNull { it.group === move } ?: return emptyMap()
        val m = item.data
        val width = styles.num("width", 0.0)
        val nameSize = nameFontSize(m.isAbility)
        fun has(name: String) = move.findOne(name)?.clientRect(move)?.isEmpty == false
        fun box(x: Double, y: Double, w: Double, h: Double) =
            org.jetbrains.skia.Rect.makeXYWH(x.toFloat(), y.toFloat(), w.toFloat(), h.toFloat())
        return buildMap {
            if (!has(DESCRIPTION)) {
                val x = styles.num("moveTextPaddingLeft", 0.0)
                val y = nameSize + styles.num(if (m.isAbility) "abilityNameDescriptionGap" else "attackNameDescriptionGap", 0.0)
                val w = width - x - styles.num("moveTextPaddingRight", 0.0)
                put(DESCRIPTION, box(x, y, w, styles.num("descriptionFontSize", 0.0) * LINE))
            }
            if (m.isAbility) return@buildMap
            val energy = styles.num("energySize", 0.0)
            if (!has(ENERGY)) put(ENERGY, box(0.0, nameSize / 2 - energy / 2, energy, energy))
            val damage = styles.num("damageFontSize", 0.0) * DAMAGE_DIGITS
            if (!has(DAMAGE)) put(DAMAGE, box(width - damage, 1.0, damage, damageHeight()))
        }
    }

    override fun reposition() = reposition(null)

    fun reposition(from: String?) {
        if (!isVisible) {
            hide()
            return
        }
        if (isFitting) return
        show()
        isFitting = true
        descriptionFontScale = 1.0
        vstarFontScale = 1.0
        applyDescriptionFontScale()
        rebuildDescriptions()
        positionMoves()
        val vstarHeight = vstarMoveHeight()
        if (hasVStarBand()) {
            fitFontScale({ fitOverflow.vstarMove ?: 0.0 }, vstarHeight ?: styles.num("height", 0.0)) { vstarFontScale = it }
            fitFontScale({ fitOverflow.moves }, max(styles.num("height", 0.0) + padding() - (vstarHeight ?: 0.0), 1.0)) {
                descriptionFontScale =
                    it
            }
        } else {
            val target =
                styles.num("height", 0.0) + padding() +
                    if (styles.str("align") == "description") description?.contentHeight() ?: 0.0 else 0.0
            fitFontScale({ fitOverflow.moves }, target) { descriptionFontScale = it }
        }
        isFitting = false
        val align = styles.str("align")
        if (descriptionFontScale < 1 && align != "description" && align != "top" && align != "print" &&
            !(styles.bool("hasVStarMove") && vstarHeight != null)
        ) {
            spreadMoves()
        }
        // Ours: the card's own nudges, once the text has its size, so moving a move never shrinks or spreads the others.
        for (item in items) item.group.y += item.data.offsetY
        addDividers()
        if (align == "description" && from != "description") description?.reposition("moves")
    }

    /** When the text had to shrink, the moves share what room is left between them evenly. */
    private fun spreadMoves() {
        val n = items.size
        if (n < 2 || styles.obj("energyGrid") != null) return
        var top = Double.POSITIVE_INFINITY
        var bottom = Double.NEGATIVE_INFINITY
        for (t in items) {
            top = min(top, t.group.y)
            bottom = max(bottom, t.group.y + t.group.height)
        }
        val offset = firstAbilityOffsetY()
        val room = styles.num("height", 0.0) + padding() - offset - (bottom - top)
        if (room < -0.5) return
        val start = -styles.num("topPadding", 0.0) + offset
        val each = if (room > 0.5) room / (n - 1) else 0.0
        items.forEachIndexed { i, t -> t.group.y = t.group.y - top + start + each * i }
    }

    fun isFitEnabled() = isVisible

    private fun fitFontScale(overflow: () -> Double, targetHeight: Double, set: (Double) -> Unit) {
        if (!isVisible || overflow() <= 0.5) return
        fun apply(v: Double) {
            set(v)
            applyDescriptionFontScale()
            rebuildDescriptions()
            positionMoves()
        }
        val floor = min(0.5, max(11 / (styles.num("descriptionFontSize")?.takeIf { it != 0.0 } ?: 11.0), 0.2))
        var low = floor
        var high = 1.0
        var best = floor
        val full = targetHeight + overflow()
        var guess = min(high, max(low, sqrt(targetHeight / full)))
        var last = Double.NaN
        for (i in 0 until 8) {
            apply(guess)
            last = guess
            if (overflow() > 0.5) {
                high = guess
            } else {
                best = guess
                low = guess
                if (overflow() > -4) break
            }
            if (high - low <= 0.01) break
            guess = (low + high) / 2
        }
        if (last != best) apply(best)
    }

    private fun applyDescriptionFontScale() {
        if (isVisible &&
            styles.str("align") == "description"
        ) {
            description?.setFontScale(if (items.isNotEmpty()) descriptionFontScale else 1.0)
        }
    }

    private fun rebuildDescriptions() {
        if (!isVisible || styles.str("layout") == "prototype") return
        for (item in items) {
            val t = item.group.findOne(DESCRIPTION) as? Group ?: continue
            createDescriptionText(t, descriptionText(item.data, textAfter(item.data)), item.data)
        }
    }

    private fun addDividers() {
        if (!isVisible) return
        val divided = styles.bool("hasDivider")
        if (divided) group.findByName(DIVIDER).forEach { it.destroy() }
        for (i in items.indices) {
            if (!divided || items.size < 2 || i >= items.size - 1) continue
            val t = items[i].group
            val next = items[i + 1].group
            t.add(
                LineNode(doubleArrayOf(0.0, 0.0, styles.num("width", 0.0), 0.0)).apply {
                    name = DIVIDER
                    stroke = Fill.of(styles.str("color"))
                    strokeWidth = 1.0
                    y = t.height + max((next.y - t.y - t.height) / 2, styles.num("descriptionFontSize", 0.0) / 3)
                },
            )
        }
    }

    private fun positionMoves() {
        if (isVisible) fitOverflow = layoutMoves()
    }

    @Suppress("CyclomaticComplexMethod", "LongMethod", "NestedBlockDepth")
    private fun layoutMoves(): Overflow {
        val k = styles
        val v = items
        val b = data
        val height = k.num("height", 0.0)
        val bottomPadding = k.num("bottomPadding", 0.0)
        val topPadding = k.num("topPadding", 0.0)
        val vstarHeight = vstarMoveHeight()
        val hasVStar = k.bool("hasVStarMove")
        val minGap = if (v.size > 1) k.num("minimumMoveGap", 0.0) else 0.0
        val vstarGap = if (hasVStar && vstarHeight != null && v.size > 1) k.num("vstarMoveGap") ?: 0.0 else 0.0
        var vstarContent = 0.0
        for ((e, item) in v.withIndex()) {
            val t = item.group
            val s = t.findOne(DESCRIPTION)
            val a = t.findOne(CONTENT)
            a?.y = 0.0
            t.height = if (s != null) s.y + s.height else nameFontSize(item.data.isAbility)
            if (e == v.size - 1 && hasVStar && vstarHeight != null) {
                val h = t.height
                vstarContent = h
                t.height = vstarHeight
                a?.y = (vstarHeight - (h - minGap)) / 2
            }
        }
        group.destroyChildren()
        group.add(*v.map { it.group }.toTypedArray())
        if (b.firstOrNull()?.isAbility == true) {
            v.firstOrNull()?.group?.findOne(ABILITY_SYMBOL)?.x = k.num("abilitySymbolX", 0.0) + k.num("firstAbilitySymbolOffsetX", 0.0)
        }

        fun nameX(item: Item): Double {
            val a = (if (item.data.isAbility) k.num("abilityNameX") else null) ?: k.num("nameX", 0.0)
            val energy = item.group.findOne(ENERGY)
            val o = energy ?: item.group.findOne(ABILITY_SYMBOL)
            // The ability badge may have its own gap (ours: the printed cards sit the name closer than the energy's).
            val gap = (if (energy == null) k.num("abilityNameGap") else null) ?: k.num("nameEnergyGap", 0.0)
            return if (o != null) max(a, o.x + o.width + gap) else a
        }
        val sharedX = if (k.bool("hasIndividualNameX")) null else v.maxOfOrNull(::nameX)
        for (t in v) {
            val name = t.group.findOne(NAME)
            val damage = t.group.findOne(DAMAGE)
            if (name != null) {
                val x = sharedX ?: nameX(t)
                name.x = x
                ModifiedText.fitNodeInWidth(name, if (damage != null) damage.x - x - 10 else k.num("width", 0.0) - x)
            }
            if (k.str("layout") == "prototype") {
                val s = t.group.findOne(DESCRIPTION) as? Group
                if (s != null) {
                    val before = s.height
                    s.x = name?.x ?: 0.0
                    createDescriptionText(
                        s,
                        t.data.description,
                        t.data,
                        k.num("width", 0.0) - (name?.x ?: 0.0) - k.num("moveTextPaddingRight", 0.0),
                    )
                    t.group.height = t.group.height - before + s.height
                }
                t.group.findOne(ENERGY)?.let { it.y = t.group.height / 2 - k.num("energySize", 0.0) / 2 }
                val mid = t.group.height / 2 - k.num("damageFontSize", 0.0) / 2
                t.group.findOne(DAMAGE)?.y = mid
                t.group.findOne(DAMAGE_MODIFIER)?.let { it.y = mid + k.num("damageModifierOffsetY", 0.0) }
            }
        }

        val total = v.sumOf { it.group.height }
        var x = 0.0
        var w = 0.0
        val single = v.size == 1
        val startsWithAttack = b.firstOrNull()?.isAbility != true
        val startsWithAbility = b.firstOrNull()?.isAbility == true
        val offset = firstAbilityOffsetY()
        val align = k.str("align")
        var stackOverflow: Double? = null
        if (single && align != "description" &&
            ((k.bool("shouldCenterSingleAttack") && startsWithAttack) || (k.bool("shouldCenterSingleAbility") && startsWithAbility))
        ) {
            v[0].group.y = height / 2 - v[0].group.height / 2
        } else if (align == "auto") {
            w = max((group.height - total) / (v.size + 1), minGap)
            x = w
            for ((e, item) in v.withIndex()) {
                val t = item.group
                if (e == 0 && startsWithAbility && (v.size > 1 || !k.bool("shouldCenterSingleAbility"))) {
                    t.y = offset
                    x = offset + t.height + if (w < 23.5) w else 47.0
                } else {
                    t.y = x
                    x += t.height + w
                    if (v.size > 1) continue
                    t.y -= 2 * minGap
                }
            }
        } else if (align == "print") {
            placePrinted(startsWithAbility && !single, offset)
        } else if (align == "bottom") {
            val gxBand = k.bool("hasGXMove") && b.any { !it.isAbility }
            w = minGap
            x = height - total - w * (v.size - 1) - if (gxBand) 24 - w else 0.0
            if (b.lastOrNull()?.isAbility == true && v.size == 1 && !hasVStar) {
                v[0].group.y = x - 2 * minGap
            } else {
                val lastAttack = b.lastOrNull { !it.isAbility }?.id
                val beforeGx = b.indexOfFirst { it.id == lastAttack } - 1
                for ((t, item) in v.withIndex()) {
                    item.group.y = x
                    x += item.group.height + w + if (gxBand && t == beforeGx) 24 - w else 0.0
                }
            }
        } else if (align == "top") {
            w = minGap
            x = 0.0
            for (t in v) {
                t.group.y = x
                x += max(t.group.height, (k.num("minMoveHeight") ?: 0.0) - w) + w
            }
        } else if (align == "description" && v.isNotEmpty()) {
            val t = description?.group
            description?.setStackLift(0.0)
            val i = t?.findOne(Description.CONTENT) as? Group
            val s = k.num("descriptionGap")
            val a = if (s == null) minGap else 0.0
            val o = total + (v.size - 1) * minGap + a
            val r =
                if (t != null && i?.hasChildren() == true) {
                    t.y - k.num("y", 0.0) + i.y + i.height + if (i.height != 0.0) s ?: 16.0 else 0.0
                } else {
                    0.0
                }
            val n = height + bottomPadding
            val lift = min(max(r + o - n, 0.0), topPadding)
            if (r > 0) description?.setStackLift(lift)
            val d = r - lift
            var p = if (d + o <= n) d else min(d, n - o)
            // Ours: some designs print their moves at one height, under the text only when it reaches down that far.
            k.num("minTop")?.let { top -> if (top > p && top + o <= n) p = top }
            stackOverflow = d + o - n
            for ((e, item) in v.withIndex()) {
                val gap = if (e == 0) a else minGap
                item.group.y = p + gap
                p += item.group.height + gap
            }
        }
        if (align == "auto" || align == "top") {
            val e = x - w - (height + bottomPadding)
            if (e > 0) for (t in v) t.group.y -= e
        }
        val gridOverflow = if (align == "description") 0.0 else snapToEnergyGrid()
        val band = hasVStar && vstarHeight != null && v.isNotEmpty()
        var overflow = 0.0
        if (stackOverflow != null) {
            overflow = stackOverflow
        } else if (!band && v.isNotEmpty()) {
            val top = v.minOf { it.group.y }
            val bottom = v.maxOf { it.group.y + it.group.height }
            overflow = bottom - top + offset - (height + padding())
        }
        if (gridOverflow > 0) overflow = max(overflow, gridOverflow)
        if (vstarGap != 0.0) for (e in 0 until v.size - 1) v[e].group.y -= vstarGap
        if (band) {
            val rest = v.dropLast(1)
            return Overflow(
                moves = if (rest.isNotEmpty()) -topPadding - rest.minOf { it.group.y } else 0.0,
                vstarMove = vstarContent - vstarHeight,
            )
        }
        return Overflow(overflow)
    }

    /**
     * The moves set the way the printed cards are (align `print`, measured on Scarlet & Violet cards): one after
     * another `gap` apart (`emptyGap` after a move without text), with a line's more room (`extraGap`) after a move
     * with text while the moves still end by `roomBottom`. A card that opens with an ability starts at the top; one that opens with an attack starts lower the
     * less it says, rising by `rise` of its height as it grows, in steps of `step` from `stepOrigin`, and no higher than `minStart`.
     */
    private fun placePrinted(abilityFirst: Boolean, offset: Double) {
        val k = styles
        val p = k["print"]
        val v = items.map { it.group }
        val heights = v.map { it.height }
        // A move without text is spaced as if it had a line of it.
        val gaps = MutableList(max(v.size - 1, 0)) { i -> p.num(if (items[i].data.description.isBlank()) "emptyGap" else "gap", 0.0) }
        fun extent() = heights.sum() + gaps.sum()
        fun start(): Double {
            if (abilityFirst) return offset
            val origin = p.num("stepOrigin", 0.0)
            val step = p.num("step", 1.0)
            val ideal = p.num("start", 0.0) - p.num("rise", 0.0) * extent()
            return max(p.num("minStart") ?: -k.num("topPadding", 0.0), origin + step * jsRound((ideal - origin) / step))
        }
        val roomBottom = p.num("roomBottom", 0.0)
        for (i in gaps.indices) {
            if (items[i].data.description.isBlank()) continue
            gaps[i] += p.num("extraGap", 0.0)
            if (start() + extent() > roomBottom) gaps[i] -= p.num("extraGap", 0.0)
        }
        // Too tall to end inside the box: it rises (and the text shrinks when even that isn't enough).
        val over = start() + extent() - (k.num("height", 0.0) + k.num("bottomPadding", 0.0))
        var y = if (over > 0) max(-k.num("topPadding", 0.0), start() - over) else start()
        for ((i, g) in v.withIndex()) {
            g.y = y
            y += heights[i] + gaps.getOrElse(i) { 0.0 }
        }
    }

    private class Fit(val positions: List<Double>, val isSnapped: Boolean, val bottom: Double)

    /** Designs with an energy grid line every attack's cost up with the printed rows; returns how far it overflows. */
    @Suppress("CyclomaticComplexMethod", "LongMethod")
    private fun snapToEnergyGrid(): Double {
        val k = styles
        val v = items.map { it.group }
        val grid = k.obj("energyGrid") ?: return 0.0
        val pitch = grid.num("pitch", 0.0)
        if (pitch <= 0 || v.isEmpty()) return 0.0
        val gap = if (v.size > 1) k.num("minimumMoveGap", 0.0) else 0.0
        val origin = grid.num("originY", 0.0) - k.num("y", 0.0)
        val top = -k.num("topPadding", 0.0)
        val bottom = k.num("height", 0.0) + k.num("bottomPadding", 0.0)
        val heights = v.map { it.height }
        val ys = v.map { it.y }
        val centres: List<Double?> =
            v.map { e ->
                if (e.findOne(ENERGY) == null) null else (e.findOne(CONTENT)?.y ?: 0.0) + k.num("nameFontSize", 0.0) / 2
            }
        val firstIsAbility = centres[0] == null && v.size > 1

        fun row(y: Double, centre: Double) = (y + centre - origin) / pitch

        fun rowY(row: Double, centre: Double) = origin + row * pitch - centre

        fun fit(isTight: Boolean = false, isBounded: Boolean = false, isPadded: Boolean = false, rowShift: Double = 0.0): Fit {
            val out = mutableListOf<Double>()
            var snapped = true
            var firstSnap = true
            fun gapBefore(e: Int) = if (isPadded && e == 1) max(gap, pitch - 0.5) else gap
            for (s in v.indices) {
                val earliest = if (s == 0) min(top, ys[0]) else out[s - 1] + heights[s - 1] + gapBefore(s)
                var below = 0.0
                for (t in s + 1 until v.size) below += heights[t] + gapBefore(t)
                val latest = if (isBounded) bottom - below - heights[s] else Double.POSITIVE_INFINITY
                val centre = centres[s]
                val clamped = min(max(ys[s], earliest), latest)
                if (centre == null) {
                    out.add(clamped)
                    continue
                }
                val lo = ceil(row(earliest - 1e-9, centre))
                val hi = floor(row(latest + 0.5, centre))
                val shift = if (firstSnap) rowShift else 0.0
                firstSnap = false
                if (lo > hi) {
                    out.add(clamped)
                    snapped = false
                    continue
                }
                val nearest = jsRound(row(ys[s], centre))
                val r = if (isTight) lo + shift else min(max(nearest, lo), hi)
                out.add(rowY(r, centre))
            }
            return Fit(out, snapped, out.last() + heights.last())
        }

        fun place(p: List<Double>) = v.forEachIndexed { i, g -> g.y = p[i] }

        fun placeTight(e: Fit, padded: Boolean) {
            val i = centres.indexOfFirst { it != null }
            val shift = min(max(jsRound((ys[i] - e.positions[i]) / pitch), 0.0), floor((bottom - e.bottom) / pitch))
            place(if (shift != 0.0) fit(isTight = true, isPadded = padded, rowShift = shift).positions else e.positions)
        }
        for (padded in if (firstIsAbility) listOf(true, false) else listOf(false)) {
            val bounded = fit(isBounded = true, isPadded = padded)
            if (bounded.isSnapped) {
                place(bounded.positions)
                break
            }
            val tight = fit(isTight = true, isPadded = padded)
            if (tight.bottom <= bottom + 0.5) {
                placeTight(tight, padded)
                break
            }
            if (!padded) {
                place(bounded.positions)
                return tight.bottom - bottom
            }
        }
        return 0.0
    }

    override fun applyStyles(s: Styles) {
        group.x = s.num("x", 0.0)
        group.y = s.num("y", 0.0)
        group.width = s.num("width", 0.0)
        group.height = s.num("height", 0.0)
    }

    companion object {
        const val MOVE = "move"

        // The width of an empty damage's box, in characters of the damage's font: room for 120.
        private const val DAMAGE_DIGITS = 2.0
        const val CONTENT = "moveContent"
        const val NAME = "moveName"
        const val ABILITY_SYMBOL = "moveAbilitySymbol"
        const val DESCRIPTION = "moveDescription"
        const val DAMAGE = "moveDamage"
        const val DAMAGE_MODIFIER = "moveDamageModifier"
        const val ENERGY = "moveEnergyCost"
        const val DIVIDER = "moveDivider"
        private const val GX_COLOR = "#fff"
        private val DAMAGE_MODIFIERS = mapOf("times" to "×", "plus" to "+", "minus" to "-")
        private val COST_MODIFIERS = mapOf("plus" to "+", "minus" to "-")

        /** JavaScript's `Math.round`: halves go up. */
        fun jsRound(v: Double) = floor(v + 0.5)
    }
}
