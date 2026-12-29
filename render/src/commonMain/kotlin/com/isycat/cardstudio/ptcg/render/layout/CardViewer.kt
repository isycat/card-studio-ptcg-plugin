package com.isycat.cardstudio.ptcg.render.layout

import com.isycat.cardstudio.kit.platform.inOneGo
import com.isycat.cardstudio.kit.platform.toRadians
import com.isycat.cardstudio.ptcg.model.ArtLayer
import com.isycat.cardstudio.ptcg.model.ArtPlacement
import com.isycat.cardstudio.ptcg.model.CardElement
import com.isycat.cardstudio.ptcg.model.CardInfo
import com.isycat.cardstudio.ptcg.model.EnergyType
import com.isycat.cardstudio.ptcg.model.EraDefaults
import com.isycat.cardstudio.ptcg.model.Misc
import com.isycat.cardstudio.ptcg.model.Modifier
import com.isycat.cardstudio.ptcg.model.Move
import com.isycat.cardstudio.ptcg.model.MoveKind
import com.isycat.cardstudio.ptcg.model.Operator
import com.isycat.cardstudio.ptcg.model.Pokedex
import com.isycat.cardstudio.ptcg.model.PtcgCard
import com.isycat.cardstudio.ptcg.model.TextStyle
import com.isycat.cardstudio.ptcg.model.TypedAmount
import com.isycat.cardstudio.ptcg.render.CopyrightLine
import com.isycat.cardstudio.ptcg.render.FrameCorners
import com.isycat.cardstudio.ptcg.render.FrameLayerIndex
import com.isycat.cardstudio.ptcg.render.FrameWording
import com.isycat.cardstudio.ptcg.render.RecentlyUsed
import com.isycat.cardstudio.ptcg.render.konva.Filters
import com.isycat.cardstudio.ptcg.render.konva.Group
import com.isycat.cardstudio.ptcg.render.konva.ImageNode
import com.isycat.cardstudio.ptcg.render.konva.Node
import com.isycat.cardstudio.ptcg.render.konva.RectNode
import com.isycat.cardstudio.ptcg.render.konva.Text
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import org.jetbrains.skia.ColorFilter
import org.jetbrains.skia.Path
import org.jetbrains.skia.PathBuilder
import org.jetbrains.skia.PathDirection
import org.jetbrains.skia.RRect
import kotlin.math.max

/**
 * The card viewer: a card's frame, pictures and parts, built from its design's styles and the card's
 * values and laid out the way the site lays them out. [images] supplies every picture by address; one still loading
 * is left out, and building again once it's in fills it in.
 */
class CardViewer(
    val images: ImageSource,
    private val catalog: DesignCatalog = DesignCatalog.bundled,
    private val layerIndex: (String) -> FrameLayerIndex.Layers? = FrameLayerIndex::of,
) {
    var width = DesignCatalog.CARD_WIDTH
        private set
    var height = DesignCatalog.CARD_HEIGHT
        private set

    private val textIconCache = HashMap<JsonObject, TextIcons?>()

    /** The site's `getTextIconOptions`: type symbols in text as the design's type pictures, where it draws them so. */
    fun textIcons(typeIcons: Styles): TextIcons? = textIconCache.getOrPut(typeIcons.json) {
        if (!typeIcons.bool("hasTextIcons")) return@getOrPut null
        val map = typeIcons["map"]
        val sources = EnergyType.entries.mapNotNull { t -> map.str("${t.ordinal + 1}")?.let { t.code.toString() to it } }.toMap()
        if (sources.isEmpty()) return@getOrPut null
        TextIcons(
            sources = { key -> sources[key]?.let(images::image) },
            scale = typeIcons.num("textIconScale", 1.0),
            offsetY = typeIcons.num("textIconOffsetY", 0.0),
            gap = typeIcons.num("textIconGap", 0.0),
        )
    }

    // [c]'s part of the stage, with where it's laid out; the moves with where each would print what it hasn't got.
    private fun part(c: Component, e: CardElement, moves: Moves): CardStage.Part = if (c ===
        moves
    ) {
        CardStage.Part(e, c.group, Moves.MOVE, itemSlots = moves::emptySlots)
    } else {
        CardStage.Part(e, c.group, slot = c.slot(), pieces = c.pieces())
    }

    /** [card] built and laid out. */
    fun build(card: PtcgCard): CardStage = inOneGo { pause -> build(card, pause) }

    /** [card] built and laid out, with a [pause] after each part of it. */
    suspend fun build(card: PtcgCard, pause: suspend () -> Unit): CardStage {
        val ids = catalog.ids(card)
        val design = catalog.resolve(card.design)
        val template = catalog.styles(ids)
        if (template.str("orientation") == "horizontal") {
            width = DesignCatalog.CARD_HEIGHT
            height = DesignCatalog.CARD_WIDTH
        } else {
            width = DesignCatalog.CARD_WIDTH
            height = DesignCatalog.CARD_HEIGHT
        }
        val misc = card.misc
        val labels = misc.labels
        val textStyles = cardTextStyles(card)
        val hasFlavor = card.flavor.isNotEmpty()
        val effective = effectiveStyles(template, textStyles, hasFlavor, misc.movesAlign, misc.effectAlign, misc.noTopPadding)
        val typeIcons = effective["typeIcons"]
        pause()

        val name = NameComponent(effective["name"], this)
        pause()
        val hitpoints = Hitpoints(effective["hp"], this, name)
        pause()
        val prevolveName = PrevolveName(effective["prevolveName"], this)
        val prevolveImage = PrevolveImage(effective["prevolveImage"], this)
        pause()
        val megaTag = MegaTag(effective["megaTag"], this)
        val genericTag = GenericTag(effective["genericTag"], this)
        val speciesTag = SpeciesTag(effective["speciesTag"], this)
        pause()
        val dexStats = DexStats(effective["dexStats"], this)
        pause()
        val description = Description(effective["description"], this, effective["ruleBox"], typeIcons)
        pause()
        val moves = Moves(effective["moves"], this, typeIcons)
        pause()
        val weakness = WeaknessResistance("weakness", effective["weakness"], this, typeIcons)
        pause()
        val resistance = WeaknessResistance("resistance", effective["resistance"], this, typeIcons)
        pause()
        val retreat = RetreatCost(effective["retreatCost"], this, typeIcons)
        pause()
        val illustrator = Illustrator(effective["illustrator"], this)
        pause()
        val rarityIcon = RarityIcon(effective["rarityIcon"], this)
        pause()
        val typeImage = TypeImage(effective["typeImage"], this)
        pause()
        val setNumerals = SetNumerals(effective["setNumerals"], this)
        pause()
        val regulationMark = RegulationMark(effective["regulationMark"], this)
        pause()
        val setIcon = SetIcon(effective["setIcon"], this)
        pause()
        val flavorText = FlavorText(effective["flavorText"], this)
        val flavorTextDivider = FlavorTextDivider(flavorDividerStyles(effective), this)
        pause()
        val battleStyles = BattleStyleMarks(effective["battleStyles"], this)
        pause()

        // The site's `setRelations`.
        setIcon.setNumerals = setNumerals
        setIcon.regulationMark = regulationMark
        setIcon.rarityIcon = rarityIcon
        regulationMark.setIcon = setIcon
        regulationMark.setNumerals = setNumerals
        setNumerals.rarityIcon = rarityIcon
        setNumerals.illustrator = illustrator
        setNumerals.setIcon = setIcon
        setNumerals.regulationMark = regulationMark
        illustrator.setNumerals = setNumerals
        illustrator.rarityIcon = rarityIcon
        illustrator.setIcon = setIcon
        illustrator.regulationMark = regulationMark
        description.moves = moves
        moves.description = description
        rarityIcon.setNumerals = setNumerals
        rarityIcon.setIcon = setIcon
        name.hitpoints = hitpoints

        // The site's `setState`, in its order.
        moves.setTextStyles(textStyles)
        val nameStyles = template["name"]
        val beforeName = labels.beforeName ?: (if (nameStyles.isVisible) nameStyles.str("textBefore") else null) ?: ""
        name.setName(ViewerText.of(beforeName + card.name))
        name.setSubname(ViewerText.of(card.prefix))
        name.setSurname(surname(card, nameStyles))
        name.setCustomSurnameSymbol(misc.nameSymbol?.takeIf { ids.nameSymbolId == "0" })
        pause()
        val tag = tagText(card, template)
        megaTag.setMegaTag(tag)
        genericTag.setGenericTag(tag)
        speciesTag.setSpeciesTag(tag)
        pause()
        hitpoints.setHitpoints(card.hp.takeIf { it.isNotBlank() })
        hitpoints.setHpText(labels.hp)
        pause()
        prevolveName.setPrevolveText(prevolveText(card, template))
        val prevolve = card.evolvesFromPicture
        prevolveImage.setPrevolveImage(prevolve?.source, whole = prevolve?.source?.startsWith(Pokedex.PREFIX) == true)
        prevolveImage.setPrevolveImageSize(prevolve?.scale ?: 1.0)
        prevolveImage.setPrevolveImagePlace(prevolve?.x ?: 0.0, prevolve?.y ?: 0.0)
        pause()
        dexStats.setDexStats(ViewerText.of(card.dex))
        moves.setTextAfter(labels.afterMoves?.let(ViewerText::of))
        moves.setMoves(card.moves.mapIndexed { i, m -> moveData(i, m) })
        pause()
        description.setTextAfter(labels.afterEffect?.let(ViewerText::of))
        description.setDescription(reminders(ViewerText.of(card.effect)))
        val rule = misc.rule?.let(ViewerText::of) ?: effective["ruleBox"].takeIf { it.isVisible }?.str("text")
        description.setRuleBox(rule?.let { placeholders(it, card) })
        pause()
        setWeaknessResistance(weakness, card.weakness, misc.weaknessSymbol, Operator.TIMES, labels.weakness)
        setWeaknessResistance(resistance, card.resistance, misc.resistanceSymbol, Operator.MINUS, labels.resistance)
        pause()
        retreat.set(card.retreat, retreatTypeId(misc.retreatType), misc.retreatType?.takeIf { EnergyType.parse(it) == null })
        pause()
        illustrator.setIllustrator(ViewerText.of(card.info.illustrator))
        pause()
        regulationMark.setRegulationMarkText(card.info.regulation)
        if (ids.regulationMarkId == "0") regulationMark.setCustomRegulationMark(markPicture(misc.regulationMark))
        setIcon.setCustomSetIconText(ViewerText.of(card.info.setText))
        if (ids.setIconId ==
            "0"
        ) {
            setIcon.setCustomSetIcon(markPicture(misc.setSymbol ?: EraDefaults.of(design.era).setSymbol, design, "setIcon"))
        }
        setNumerals.setCardNumber(card.info.number)
        setNumerals.setTotalInSet(card.info.total)
        pause()
        if (ids.rarityIconId ==
            "0"
        ) {
            rarityIcon.setCustomRarityIcon(
                markPicture(misc.raritySymbol ?: EraDefaults.of(design.era).raritySymbol, design, "rarityIcon"),
            )
        }
        typeImage.set(misc.typeSymbol?.takeIf { ids.typeImageId == "0" }, misc.typeSymbolCount)
        pause()
        flavorText.setFlavorText(ViewerText.of(card.flavor))
        flavorTextDivider.setHasFlavorText(hasFlavor)
        battleStyles.set(card.battleStyles)
        pause()

        val components =
            listOf(
                name to CardElement.NAME,
                hitpoints to CardElement.HP,
                prevolveName to CardElement.EVOLVES_FROM,
                prevolveImage to CardElement.EVOLVES_FROM_ART,
                megaTag to CardElement.TAG,
                genericTag to CardElement.TAG,
                speciesTag to CardElement.TAG,
                dexStats to CardElement.DEX,
                description to CardElement.EFFECT,
                moves to CardElement.MOVES,
                weakness to CardElement.WEAKNESS,
                resistance to CardElement.RESISTANCE,
                retreat to CardElement.RETREAT,
                illustrator to CardElement.ILLUSTRATOR,
                rarityIcon to CardElement.RARITY,
                typeImage to CardElement.TYPE,
                setNumerals to CardElement.NUMBER,
                regulationMark to CardElement.REGULATION,
                setIcon to CardElement.SET,
                flavorText to CardElement.FLAVOR,
                flavorTextDivider to CardElement.FLAVOR,
                battleStyles to CardElement.BATTLE_STYLES,
            )
        // The site refreshes every part once its styles and values are in (twice here, so parts that place themselves
        // by others see them settled).
        repeat(2) {
            val steps =
                listOf<() -> Unit>(
                    { hitpoints.refresh() }, { prevolveName.refresh() }, { megaTag.refresh() }, { genericTag.refresh() },
                    { speciesTag.refresh() }, { dexStats.refresh() }, { description.reposition() }, { moves.reposition() },
                    { weakness.refresh() }, { resistance.refresh() }, { flavorTextDivider.refresh() },
                    { setIcon.reposition() }, { regulationMark.reposition() }, { illustrator.refresh() }, { flavorText.refresh() },
                )
            for (step in steps) {
                step()
                pause()
            }
        }

        val clip = template["clip"]
        val templateUrl = catalog.templateUrl(ids)
        // A frame not split yet still prints its own copyright line, so none is drawn over it.
        val line = CopyrightLine.of(templateUrl)?.takeIf { misc.hideFrame || layerIndex(templateUrl) != null }
        val frame = if (misc.hideFrame) null else frameLayers(templateUrl, misc)
        pause()
        val words = frame?.parts?.image?.let { wording(it, card, pause) }
        pause()
        return CardStage(
            width = width,
            height = height,
            backgroundClip = roundedRect(
                clip["cornerRadius"],
                clip.num("backgroundMarginLeft", 0.0),
                clip.num("backgroundMarginRight", 0.0),
                BACKGROUND_MARGIN_Y,
            ),
            foregroundClip = cardEdge(clip["cornerRadius"], listOfNotNull(frame?.fill, frame?.strip, frame?.parts).mapNotNull { it.image }),
            background = misc.background?.let(::background),
            frameLayers = frame,
            omitFrameStrip = misc.omitFrame,
            wording = words,
            framePictures = if (misc.hideFrame) emptyList() else framePictures(template),
            art = card.art.mapIndexedNotNull { i, a -> a.takeUnless { it.hidden }?.let(::art)?.let { CardStage.Art(i, a.placement, it) } },
            parts = components.map { (c, e) -> part(c, e, moves) } + listOfNotNull(copyrightPart(line, card.info)),
            textFilter = template["textFilter"].takeIf {
                it.isVisible
            }?.let { CardStage.TextFilter(it.str("colorToReplace"), it.str("color"), width, height) },
        )
    }

    // The card's text overrides by the site's field names.
    private fun cardTextStyles(card: PtcgCard): CardTextStyles = CardTextStyles(
        card.misc.textStyles.mapNotNull { (k, v) -> (if (k == CardTextStyles.ALL) k else FIELDS[k])?.let { it to v } }.toMap(),
    )

    /** The site's `effectiveStyles`: the card's text overrides, the moves' box for its flavour text and alignment. */
    private fun effectiveStyles(
        template: Styles,
        t: CardTextStyles,
        hasFlavor: Boolean,
        movesAlign: String?,
        effectAlign: String?,
        noTopPadding: Boolean,
    ): Styles {
        var e = template
        if (!t.isEmpty) {
            e = e.with("name", textOverride(e["name"], t, "name"))
            for (f in TEXT_OVERRIDES) e = e.with(f, textOverride(e[f], t, f))
            e = e.with("typeImage", typeImageOverride(e["typeImage"], t))
            e = e.with("weakness", weaknessOverride(e["weakness"], t))
            e = e.with("resistance", weaknessOverride(e["resistance"], t))
            e = e.with("regulationMark", markOverride(e["regulationMark"], t, "regulationMark"))
            e = e.with("setIcon", markOverride(e["setIcon"], t, "setIcon"))
        }
        var m = e["moves"]
        val flavor = e["flavorText"]
        if (m.isVisible && flavor.isVisible && !hasFlavor && m.num("heightWithoutFlavorText")?.takeIf { it != 0.0 } != null) {
            m = m.with("height", JsonPrimitive(m.num("heightWithoutFlavorText")))
        }
        val alignable = m.isVisible && m.str("align") != "description" && !m.bool("hasGXMove") && !m.bool("hasVStarMove")
        if (movesAlign != null && alignable) {
            m = m.with("align", JsonPrimitive(if (movesAlign == "center") "auto" else movesAlign))
                .with("shouldCenterSingleAbility", JsonPrimitive(false))
                .with("shouldCenterSingleAttack", JsonPrimitive(false))
        }
        if (noTopPadding && m.isVisible) m = m.with("topPadding", JsonPrimitive(0)).with("openTopPadding", JsonPrimitive(0))
        var d = e["description"]
        if (effectAlign != null && d.isVisible) d = d.with("align", JsonPrimitive(effectAlign))
        if (noTopPadding && d.isVisible) d = d.with("topPadding", JsonPrimitive(0))
        return e.with("moves", m.json).with("description", d.json)
    }

    private fun Styles.with(key: String, s: Styles): Styles = with(key, s.json)

    // The site's `applyCardTextStyles` for a text: its colour and outline.
    private fun textOverride(s: Styles, t: CardTextStyles, field: String): Styles {
        if (!s.isVisible) return s
        val layers = t.layers(field).filterNotNull()
        if (layers.isEmpty()) return s
        var color: JsonElement? = s.json["color"]
        var outline: JsonElement? = s.json["outlineColor"]?.takeUnless { it is JsonNull }
        var hasOutline = outline != null
        for (l in layers) {
            l.color?.let { color = JsonPrimitive(it) }
            l.outlineColor?.let { outline = JsonPrimitive(it) }
            l.outline?.let { hasOutline = it }
        }
        var out = s.json + ("color" to (color ?: JsonNull))
        out =
            if (hasOutline) out + ("outlineColor" to (outline ?: JsonPrimitive(TextLooks.DEFAULT_OUTLINE_COLOR))) else out - "outlineColor"
        return Styles(JsonObject(out))
    }

    private fun typeImageOverride(s: Styles, t: CardTextStyles): Styles {
        if (!s.isVisible) return s
        val layers = t.layers("typeIcon")
        if (layers.all { it == null }) return s
        val outline = TextLooks.resolve(null, if (s.bool("hasOutline")) s.str("strokeColor") else null, layers).outlineColor
        return s.with("hasOutline", JsonPrimitive(outline != null))
            .with("strokeColor", JsonPrimitive(outline ?: s.str("strokeColor")))
            .with(
                "strokeWidth",
                JsonPrimitive(if (s.bool("hasOutline")) s.num("strokeWidth", 0.0) else max(s.num("strokeWidth", 0.0), 4.0)),
            )
    }

    private fun weaknessOverride(s: Styles, t: CardTextStyles): Styles {
        if (!s.isVisible) return s
        val text = textOverride(s, t, "weaknessResistance")
        val outline = TextLooks.resolve(
            null,
            if (s.bool("hasOutline")) s.str("outlineColor") else null,
            t.layers("weaknessResistanceIcon"),
        ).outlineColor
        return text.with("hasOutline", JsonPrimitive(outline != null)).with("iconOutlineColor", JsonPrimitive(outline))
    }

    // The boxed marks: the override's background is their fill, its colour their letter and border.
    private fun markOverride(s: Styles, t: CardTextStyles, field: String): Styles {
        if (!s.isVisible) return s
        val layers = t.layers(field)
        if (layers.all { it == null }) return s
        val r = TextLooks.resolve(s.str("color"), null, layers, s.str("backgroundColor"))
        return s.with("backgroundColor", JsonPrimitive(r.background))
            .with("color", JsonPrimitive(r.color))
    }

    private fun flavorDividerStyles(e: Styles): Styles =
        if (e["flavorText"].isVisible) e["flavorTextDivider"] else Styles(JsonObject(mapOf("isVisible" to JsonPrimitive(false))))

    /**
     * The site's `{name}` and `{prevolveName}` (ours is `{evolvesFrom}`) filled in [text], which is already in the
     * site's markup: the user's own text converted, or a design's default as it comes. The name loses a trailing
     * symbol (`Gardevoir [ex]` is `Gardevoir` in "When Gardevoir ex is Knocked Out").
     */
    private fun placeholders(text: String, card: PtcgCard): String {
        val bare = ViewerText.of(card.name).replace(TRAILING_SYMBOL, "").replace(TRAILING_MARK, "")
        val from = ViewerText.of(card.evolvesFrom)
        return text.replace("{name}", bare).replace("{evolvesFrom}", from).replace("{prevolveName}", from)
    }

    /** What follows the name: the suffix, then the level (`LV.76`, its label small) where the design prints one. */
    private fun surname(card: PtcgCard, name: Styles): String {
        val level = card.level.trim().takeIf { it.isNotEmpty() && name["surname"].bool("isLevel") }
        return listOfNotNull(
            ViewerText.of(card.suffix).takeIf { it.isNotBlank() },
            level?.let { "==${NameComponent.LEVEL}==" + ViewerText.of(it) },
        ).joinToString(" ")
    }

    private fun tagText(card: PtcgCard, s: Styles): String? {
        val mega = s["megaTag"]
        val generic = s["genericTag"]
        val default =
            if (!mega.isVisible && !generic.isVisible) {
                null
            } else {
                (if (mega.isVisible) mega.str("text")?.takeIf { it.isNotEmpty() } else null)
                    ?: (if (generic.isVisible) generic.str("text")?.takeIf { it.isNotEmpty() } else null) ?: ""
            }
        val text = card.tag?.let(ViewerText::of) ?: default ?: return null
        return placeholders(text, card)
    }

    private fun prevolveText(card: PtcgCard, s: Styles): String? {
        val template = card.misc.labels.evolvesFrom?.let(ViewerText::of)
            ?: (if (s["prevolveName"].isVisible) s["prevolveName"].str("text") else null) ?: return null
        if (template.isEmpty()) return null
        val from = ViewerText.of(card.evolvesFrom)
        return template.replace("{evolvesFrom}", from).replace("{prevolveName}", from)
    }

    private fun moveData(index: Int, m: Move): MoveData {
        val cost = m.costTypes
        val damage = com.isycat.cardstudio.ptcg.model.Damage.parse(m.damage)
        val badge = m.badge
        val image =
            when (badge) {
                null -> null
                "ability" -> AbilityImage.ABILITY
                "poke-power" -> AbilityImage.POKE_POWER
                "poke-body" -> AbilityImage.POKE_BODY
                else -> AbilityImage.CUSTOM
            }
        return MoveData(
            id = "move$index",
            name = ViewerText.of(m.name),
            isAbility = m.kind == MoveKind.ABILITY,
            abilityImage = image,
            customAbilityImage = badge.takeIf { image == AbilityImage.CUSTOM },
            description = reminders(ViewerText.of(m.text)),
            energyCost = cost.map { EnergyCost(typeId(it)) },
            energyCostModifier =
            when (m.costModifier) {
                Operator.PLUS -> "plus"
                Operator.MINUS -> "minus"
                else -> null
            },
            damageAmount = if (damage != null) damage.number else ViewerText.of(m.damage.trim()),
            damageModifier = damage?.operator?.let(::operatorName),
            textStyles = m.textStyles.mapNotNull { (k, v) -> MOVE_FIELDS[k]?.let { it to v } }.toMap(),
            offsetY = m.offsetY,
        )
    }

    private fun setWeaknessResistance(c: WeaknessResistance, value: TypedAmount?, picture: String?, default: Operator, label: String?) {
        val types = value?.types.orEmpty()
        val amount = value?.amount?.let { Modifier.parse(it, default) }
        c.set(
            typeId = types.firstOrNull()?.let(::typeId),
            secondTypeId = types.getOrNull(1)?.let(::typeId),
            customSrc = picture,
            modifier = amount?.operator?.let(::operatorName),
            amount = amount?.number ?: value?.amount?.trim()?.takeIf { it.isNotEmpty() },
            label = label?.let(ViewerText::of),
        )
    }

    private fun retreatTypeId(type: String?): String = type?.let(EnergyType::parse)?.let(::typeId) ?: "11"

    private fun typeId(t: EnergyType) = "${t.ordinal + 1}"

    private fun operatorName(o: Operator) = when (o) {
        Operator.TIMES -> "times"
        Operator.PLUS -> "plus"
        Operator.MINUS -> "minus"
    }

    /** A mark's own picture: a file the card names, or the era's own (`era`), from the site's library. */
    private fun markPicture(pick: String?, design: com.isycat.cardstudio.ptcg.model.Design? = null, which: String? = null): String? = when {
        pick == null -> null
        pick == EraDefaults.ERA_PICTURE -> if (design != null &&
            which != null
        ) {
            catalog.eraAsset(design, which)?.let { "$LIBRARY$it" }
        } else {
            null
        }
        else -> pick
    }

    private fun background(color: String) = RectNode().apply {
        name = "background"
        width = this@CardViewer.width
        height = this@CardViewer.height
        fill(color)
    }

    /**
     * Measures what [build] needs of [card]'s frame pictures (the corners' outline and the printed words), one picture at
     * a time with a [pause] before each. Kept with the pictures, so [build] has none of it to do.
     */
    suspend fun measure(card: PtcgCard, pause: suspend () -> Unit) {
        if (card.misc.hideFrame) return
        val url = catalog.templateUrl(catalog.ids(card))
        val layers = layerIndex(url)
        // Each as soon as it's here: the frame isn't drawn until the last of them is.
        for (src in if (layers == null) listOf(url) else listOfNotNull(layers.fill, layers.strip, layers.parts)) {
            val image = images.image(src) ?: continue
            pause()
            FrameCorners.outline(image)
            if (src == (layers?.parts ?: url)) {
                pause()
                wording(image, card, pause)
            }
        }
    }

    // The words printed in the frame's parts [image], found once per picture (kept across viewers: a viewer is made for
    // each scene).
    private suspend fun wording(image: org.jetbrains.skia.Image, card: PtcgCard, pause: suspend () -> Unit): FrameWording.Mask? {
        val boxes = FrameWording.boxes(card.design)
        val key = Triple(image, boxes, width)
        if (wordings.has(key)) return wordings.getOrPut(key) { FrameWording.mask(image, boxes, width) }
        val words = FrameWording.mask(image, boxes, width) { pause() }
        return wordings.getOrPut(key) { words }
    }

    /**
     * The copyright line ([copyright]) as a part of the card. Left off ([CardInfo.hideCopyright]), it prints nothing but
     * keeps its place ([CardStage.Part.slot]), so it can still be clicked there and printed again.
     */
    private fun copyrightPart(line: CopyrightLine.Line?, info: CardInfo): CardStage.Part? {
        val group = copyright(line, info) ?: return null
        if (!info.hideCopyright) return CardStage.Part(CardElement.COPYRIGHT, group)
        val slot = group.clientRect(null)
        group.visible = false
        return CardStage.Part(CardElement.COPYRIGHT, group, slot = slot)
    }

    /**
     * The copyright line drawn in place of the one [line] says the frame printed: the card's own wording or the frame's,
     * in the frame's font, colour, weight and width, centred where it was and narrowed to fit the band; null when there's
     * none.
     */
    private fun copyright(line: CopyrightLine.Line?, info: CardInfo): Group? {
        if (line == null || width != DesignCatalog.CARD_WIDTH) return null
        val text = Text(info.copyright.ifBlank { line.text }).apply {
            name = "copyrightText"
            fontFamily = COPYRIGHT_FONT
            fontSize = line.size
            fill(line.colour)
            outline(line.colour, if (line.bold) COPYRIGHT_BOLD else COPYRIGHT_REGULAR)
        }
        val stretch = minOf(line.stretch, COPYRIGHT_WIDTH / text.width)
        return Group("copyright").add(text).apply {
            scaleX = stretch
            x = line.middle - text.width * stretch / 2
            y = line.baseline - text.firstBaseline
        }
    }

    /**
     * The frame picture at [src] as the layers it was split into offline ([FrameLayerIndex]), each drawn as the card's
     * size with the card's frame hue and saturation, and its border strip with the strip's own opacity and colour
     * ([Misc.stripOpacity] and the rest) over those; the picture whole, as its parts, where it hasn't been split. Null
     * while any of them isn't to hand.
     */
    private fun frameLayers(src: String, misc: Misc): CardStage.FrameLayers? {
        val hue = misc.frameHue
        val saturation = misc.frameSaturation
        fun node(picture: String, name: String) = images.image(picture)?.let { image ->
            ImageNode(image).apply {
                this.name = name
                width = this@CardViewer.width
                height = this@CardViewer.height
                if (hue != 0.0 || saturation != 1.0) colorFilters = listOf(Filters.hsl(hue, Filters.saturationToKonva(saturation)))
            }
        }
        val layers = layerIndex(src) ?: return node(src, "template")?.let(CardStage.FrameLayers::whole)
        val fill = layers.fill?.let { node(it, "templateFill") }
        val strip = layers.strip?.let { node(it, "templateStrip") }?.apply {
            opacity = misc.stripOpacity.coerceIn(0.0, 1.0)
            if (Filters.hasAdjustments(misc.stripHue, misc.stripSaturation, misc.stripBrightness, 1.0, false)) {
                colorFilters = colorFilters + Filters.adjustments(misc.stripHue, misc.stripSaturation, misc.stripBrightness, 1.0, false)
            }
        }
        // The elements' pieces the strip carries, drawn in its place when it's left out, and with it when it's
        // see-through: coloured as the strip is, at full opacity (the strip's opacity is the band's).
        val prints = layers.prints?.let { node(it, "templatePrints") }?.apply {
            if (Filters.hasAdjustments(misc.stripHue, misc.stripSaturation, misc.stripBrightness, 1.0, false)) {
                colorFilters = colorFilters + Filters.adjustments(misc.stripHue, misc.stripSaturation, misc.stripBrightness, 1.0, false)
            }
        }
        val parts = node(layers.parts, "templateParts")
        // The outline is coverage only: no hue or saturation.
        val outline = layers.outline?.let { o ->
            images.image(o)?.let {
                ImageNode(it).apply {
                    name = "templateOutline"
                    width = this@CardViewer.width
                    height = this@CardViewer.height
                }
            }
        }
        if (parts == null || (layers.fill != null && fill == null) || (layers.strip != null && strip == null)) return null
        // The outline and the prints only refine the frame (the card's edge, Omit frame's whole elements): where the pack
        // lacks one for good (a plugin newer than its pack), the frame is drawn without it, not left out. While the
        // site's pack is still fetching one, the frame waits for it, so it isn't drawn bare first.
        if (layers.outline != null && outline == null && images.pending(layers.outline)) return null
        if (layers.prints != null && prints == null && images.pending(layers.prints)) return null
        return CardStage.FrameLayers(fill, strip, parts, outline = outline, prints = prints)
    }

    /**
     * The pictures a design draws behind its frame, which the site adds to a card when the design is picked: the 30th
     * RGB frames' coloured backgrounds. They come and go with the design (and with the frame, when it's hidden).
     */
    private fun framePictures(template: Styles): List<Group> = (template.json["defaultImages"] as? JsonArray).orEmpty().mapNotNull { e ->
        val o = e as? JsonObject
        val id = (o?.get("assetId") as? JsonPrimitive)?.content
        val behind = (o?.get("isBehindTemplate") as? JsonPrimitive)?.booleanOrNull ?: true
        if (id == null || !behind) null else art(ArtLayer("$LIBRARY$id"))
    }

    /**
     * A picture placed as the site places it: covering the card at scale 1, its centre moved by [ArtLayer.x] and
     * [ArtLayer.y] (fractions of the card), turned about its centre and optionally mirrored.
     */
    private fun art(a: ArtLayer): Group? {
        val img = images.image(a.source) ?: return null
        val cover = max(width / img.width, height / img.height) * a.scale
        val w = img.width * cover
        val h = img.height * cover
        val node =
            ImageNode(img).apply {
                name = "cardImage"
                this.width = img.width.toDouble()
                this.height = img.height.toDouble()
                offsetX = img.width / 2.0
                offsetY = img.height / 2.0
                x = this@CardViewer.width / 2 + a.x * this@CardViewer.width
                y = this@CardViewer.height / 2 + a.y * this@CardViewer.height
                scaleX = cover * if (a.mirrored) -1 else 1
                scaleY = cover
                rotation = a.rotation
                opacity = a.opacity
                colorFilters = artFilters(a)
                blur = a.blur / cover
            }
        check(w > 0 && h > 0)
        return Group("cardImage").add(node)
    }

    private fun artFilters(a: ArtLayer): List<ColorFilter> = buildList {
        if (a.golden) add(Filters.golden)
        if (a.colorize) add(Filters.colorize(a.hue, a.saturation))
        if (Filters.hasAdjustments(a.hue, a.saturation, a.brightness, a.contrast, a.colorize)) {
            add(Filters.adjustments(a.hue, a.saturation, a.brightness, a.contrast, a.colorize))
        }
    }

    /**
     * The card's own edge, which the frame and everything over it are cut to: each corner where the frame's [layers] round
     * it off,
     * along the frame's own outline there ([FrameCorners.outline]: the outermost pixels it draws at all, so a picture over
     * the border covers its soft edge too), or as round as the design's background ([radii]) where the frame doesn't (its
     * window shows there, or there's no frame).
     */
    private fun cardEdge(radii: Styles?, layers: List<org.jetbrains.skia.Image>): Path {
        val scale = layers.firstOrNull()?.let { width.toDouble() / it.width } ?: 1.0
        // The frame's outline, all its layers together: on each line, where the first of them draws.
        val outlines = layers.map(FrameCorners::outline).takeIf { it.isNotEmpty() }?.let { all ->
            (0 until CORNERS.size).map { n ->
                val lines = all.mapNotNull { it[n] }
                lines.firstOrNull()?.let { first -> DoubleArray(first.size) { j -> lines.minOf { it.getOrElse(j) { first[j] } } } }
            }
        }
        val w = width.toDouble()
        val h = height.toDouble()

        // Each corner's outline, line by line in from its top or bottom edge, each line [step] apart: how far in from its
        // side the edge is, in card units.
        class Corner(val inset: DoubleArray, val step: Double) {
            val depth get() = inset.size * step
        }
        fun corner(n: Int): Corner {
            outlines?.getOrNull(n)?.let { line -> return Corner(DoubleArray(line.size) { line[it] * scale }, scale) }
            val r = radii?.num(CORNERS[n]) ?: FOREGROUND_CORNER_RADIUS
            return Corner(
                DoubleArray(kotlin.math.ceil(r).toInt()) { j ->
                    val dy = r - (j + HALF_PIXEL)
                    r - kotlin.math.sqrt((r * r - dy * dy).coerceAtLeast(0.0))
                },
                1.0,
            )
        }
        val (tl, tr, br, bl) = (0 until CORNERS.size).map(::corner)
        val b = PathBuilder()
        // Clockwise from the top-left corner's foot on the left side.
        b.moveTo(0f, tl.depth.toFloat())
        for (j in tl.inset.indices.reversed()) b.lineTo(tl.inset[j].toFloat(), (j * tl.step).toFloat())
        for (j in tr.inset.indices) b.lineTo((w - tr.inset[j]).toFloat(), (j * tr.step).toFloat())
        b.lineTo(w.toFloat(), tr.depth.toFloat())
        b.lineTo(w.toFloat(), (h - br.depth).toFloat())
        for (j in br.inset.indices.reversed()) b.lineTo((w - br.inset[j]).toFloat(), (h - j * br.step).toFloat())
        for (j in bl.inset.indices) b.lineTo(bl.inset[j].toFloat(), (h - j * bl.step).toFloat())
        b.lineTo(0f, (h - bl.depth).toFloat())
        b.closePath()
        return b.detach()
    }

    // The site's `setClip` path: a rounded box inset [left] and [right] across and [marginY] down, with each corner's
    // radius from [radii] (or [radius]).
    private fun roundedRect(radii: Styles?, left: Double, right: Double, marginY: Double, radius: Double = 0.0): Path {
        fun r(k: String) = (radii?.num(k) ?: radius).toFloat()
        val w = (width - left - right).toFloat()
        val h = (height - 2 * marginY).toFloat()
        val tl = r("topLeft")
        val tr = r("topRight")
        val br = r("bottomRight")
        val bl = r("bottomLeft")
        val rr = RRect.makeComplexXYWH(left.toFloat(), marginY.toFloat(), w, h, floatArrayOf(tl, tl, tr, tr, br, br, bl, bl))
        return PathBuilder().addRRect(rr, PathDirection.CLOCKWISE, 0).detach()
    }

    companion object {
        /** Pictures from the asset library are asked for as `library:<id>`. */
        const val LIBRARY = "library:"

        /** Ours: pictures of our own in the pack, by their path in it (`pack:marks/rapid-strike.webp`). */
        const val PACK = "pack:"

        private const val BACKGROUND_MARGIN_Y = 1.0

        // The corners' radius over the frame where neither it nor the design says, and the corners in the order the
        // designs and FrameCorners list them.
        private const val FOREGROUND_CORNER_RADIUS = 30.0
        private const val HALF_PIXEL = 0.5
        private val CORNERS = listOf("topLeft", "topRight", "bottomRight", "bottomLeft")

        // The words found in frame pictures, by picture, the boxes they're looked for in and the card's width.
        private val wordings =
            RecentlyUsed<Triple<org.jetbrains.skia.Image, List<org.jetbrains.skia.Rect>, Double>, FrameWording.Mask?>(KEPT_WORDINGS)
        private const val KEPT_WORDINGS = 16

        // The copyright line's font, as the frames print it: the one face, thickened by an outline to their regular or
        // semi-bold weight. It never runs wider than the band's middle.
        private const val COPYRIGHT_FONT = "GillSansStdRegular"
        private const val COPYRIGHT_REGULAR = 0.2
        private const val COPYRIGHT_BOLD = 0.5
        private const val COPYRIGHT_WIDTH = 390.0

        /** The plain text components a card's text styles override (the name and the marks have their own rules). */
        private val TEXT_OVERRIDES =
            listOf("hp", "prevolveName", "dexStats", "description", "retreatCost", "illustrator", "rarityIcon", "setNumerals", "flavorText")

        private val TRAILING_MARK = Regex("""\s.\s*$""")
        private val TRAILING_SYMBOL = Regex("""\s+\[.]\s*$""")
        private val REMINDER = Regex("""\([^()_\n]*\)""")

        /** Real cards print the asides in brackets in italics: "(Don't apply Weakness and Resistance…)". */
        fun reminders(text: String): String = if ("__" in text) text else REMINDER.replace(text) { "__${it.value}__" }

        /** Our text style keys to the site's field names. */
        val FIELDS: Map<String, String> =
            mapOf(
                "name" to "name",
                "hp" to "hp",
                "evolves-from" to "prevolveName",
                "dex" to "dexStats",
                "effect" to "description",
                "type" to "typeIcon",
                "weakness-resistance" to "weaknessResistance",
                "weakness-resistance-symbols" to "weaknessResistanceIcon",
                "retreat" to "retreatCost",
                "illustrator" to "illustrator",
                "rarity" to "rarityIcon",
                "regulation" to "regulationMark",
                "set" to "setIcon",
                "number" to "setNumerals",
                "flavor" to "flavorText",
                "move-name" to "moveName",
                "move-damage" to "moveDamage",
                "move-text" to "moveDescription",
                "move-cost" to "moveTypeIcon",
            )

        private val MOVE_FIELDS = mapOf(
            "name" to "moveName",
            "damage" to "moveDamage",
            "text" to "moveDescription",
            "cost" to "moveTypeIcon",
        )
    }
}

/** A card built by [CardViewer]: its layers bottom to top, each part with the group that draws it. */
class CardStage(
    val width: Double,
    val height: Double,
    /** The background and the pictures behind the frame are cut to this; the frame and everything over it to [foregroundClip]. */
    val backgroundClip: Path,
    val foregroundClip: Path,
    /** The colour behind everything, when the card sets one; without it the card is see-through behind its frame. */
    val background: RectNode?,
    /** The frame, as its layers; null when it's hidden or not to hand. */
    val frameLayers: FrameLayers? = null,
    /** Whether the frame's outer border strip is left out. */
    val omitFrameStrip: Boolean = false,
    /** The words printed in the frame, found in its parts, for the white ink under them; null when it has none. */
    val wording: FrameWording.Mask? = null,
    /** The design's own pictures behind the frame (the 30th RGB backgrounds), bottom first, under the card's pictures. */
    val framePictures: List<Group>,
    val art: List<Art>,
    val parts: List<Part>,
    val textFilter: TextFilter?,
) {
    /** The card's [index]th picture, placed. */
    class Art(val index: Int, val placement: ArtPlacement, val group: Group)

    /**
     * A frame's layers, each the card's size, as split offline ([com.isycat.cardstudio.ptcg.render.FrameLayerIndex]),
     * stacked in this order: its plain type-coloured [fill], its outer border [strip] (each null where it has none),
     * and its [parts] (everything it prints over the fill). A frame not [split] yet is its whole picture as [parts]:
     * drawn over every picture, the same with its strip left out. [outline] is how much of each pixel the card covers:
     * the whole card is cut to it. [prints] are the pieces of the frame's elements its strip carries over the border,
     * drawn in the strip's place when the strip is left out (null where there are none).
     */
    class FrameLayers(
        val fill: ImageNode?,
        val strip: ImageNode?,
        val parts: ImageNode,
        val split: Boolean = true,
        val outline: ImageNode? = null,
        val prints: ImageNode? = null,
    ) {
        companion object {
            /** A frame not split yet, drawn as one picture. */
            fun whole(frame: ImageNode) = FrameLayers(null, null, frame, split = false)
        }
    }

    companion object {
        /** Where pictures go between the frame's layers: over its fill, and over its border strip too. */
        val BETWEEN = setOf(ArtPlacement.OVER_FACE, ArtPlacement.OVER_BORDER)
    }

    /**
     * A part of the card: its [group], and for the moves the name of the groups that are each one ([itemName]). [slot] is
     * where it's laid out when it has nothing to print, and [itemSlots] where one of the moves would print each of its
     * parts it hasn't got ([Moves.emptySlots]). [pieces] are what is edited apart in it, or empty.
     */
    class Part(
        val element: CardElement,
        val group: Group,
        val itemName: String? = null,
        val slot: org.jetbrains.skia.Rect? = null,
        val itemSlots: (Group) -> Map<String, org.jetbrains.skia.Rect> = { emptyMap() },
        val pieces: List<Piece> = emptyList(),
    )

    /** What of a part field [id] prints: its [nodes]. */
    class Piece(val id: String, val label: String, val nodes: List<Node>)

    /**
     * The site's text filter for the split two-type frames: past a diagonal, texts in [colorToReplace] are drawn in
     * [color] instead.
     */
    class TextFilter(val colorToReplace: String?, val color: String?, width: Double, height: Double) {
        /** Where the recoloured copy is cut away (the original shows here), and where the original is. */
        val originalSide: Path
        val recolouredSide: Path

        init {
            val theta = toRadians(ANGLE)
            val ux = kotlin.math.cos(theta)
            val uy = kotlin.math.sin(theta)
            val vx = -uy
            val vy = ux
            val o = 3 * max(width, height)
            val p2x = 1.151 * width
            val p2y = -height / 3
            // The recoloured layer is cut on the +v side of its edge; the original layer 1px past it on the −v side.
            originalSide = quad(p2x, p2y, ux * o, uy * o, vx * o, vy * o)
            val p1x = p2x + kotlin.math.sin(theta)
            val p1y = p2y - kotlin.math.cos(theta)
            recolouredSide = quad(p1x, p1y, ux * o, uy * o, -vx * o, -vy * o)
        }

        private fun quad(px: Double, py: Double, ax: Double, ay: Double, bx: Double, by: Double) = PathBuilder().apply {
            moveTo(px.toFloat(), py.toFloat())
            lineTo((px + ax).toFloat(), (py + ay).toFloat())
            lineTo((px + ax + bx).toFloat(), (py + ay + by).toFloat())
            lineTo((px + bx).toFloat(), (py + by).toFloat())
            closePath()
        }.detach()

        private companion object {
            const val ANGLE = 115.1
        }
    }
}
