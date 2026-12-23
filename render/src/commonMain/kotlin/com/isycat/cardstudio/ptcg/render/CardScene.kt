package com.isycat.cardstudio.ptcg.render

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.skiaCanvas
import com.isycat.cardstudio.kit.card.CardHitMap
import com.isycat.cardstudio.kit.pictures.alphaOf
import com.isycat.cardstudio.kit.pictures.pictureName
import com.isycat.cardstudio.ptcg.model.ArtPlacement
import com.isycat.cardstudio.ptcg.model.CardElement
import com.isycat.cardstudio.ptcg.model.LayerTags
import com.isycat.cardstudio.ptcg.model.PtcgCard
import com.isycat.cardstudio.ptcg.render.konva.Css
import com.isycat.cardstudio.ptcg.render.konva.Fill
import com.isycat.cardstudio.ptcg.render.konva.Group
import com.isycat.cardstudio.ptcg.render.konva.Node
import com.isycat.cardstudio.ptcg.render.konva.Text
import com.isycat.cardstudio.ptcg.render.layout.CardStage
import com.isycat.cardstudio.ptcg.render.layout.CardViewer
import com.isycat.cardstudio.ptcg.render.layout.Moves
import org.jetbrains.skia.Canvas
import org.jetbrains.skia.ClipMode
import org.jetbrains.skia.ColorFilter
import org.jetbrains.skia.Path
import kotlin.math.ceil
import kotlin.math.floor
import org.jetbrains.skia.Paint as SkiaPaint
import org.jetbrains.skia.Rect as SkiaRect

/**
 * A card laid out and ready to draw, in card units ([size]; the designs' 745 × 1040). Each [Part] is one element's
 * drawing with the box it covers, bottom to top, so the preview can draw it at any zoom and pick what's under the
 * pointer, and the export can draw just the parts on one layer. [hits] says where each of the card's fields is printed,
 * so the preview can edit the card where it's drawn, and [fieldDrawings] how each of them is drawn, for [inkOf].
 */
class CardScene(
    val size: Size,
    val parts: List<Part>,
    val hits: CardHitMap = CardHitMap.EMPTY,
    private val fieldDrawings: Map<String, (Canvas) -> Unit> = emptyMap(),
    // Draws the frame's card outline ([CardStage.FrameLayers.outline]) at the card's size; null where it has none.
    private val outline: ((Canvas) -> Unit)? = null,
    // Draws the border strip's coverage at the card's size, when the strip is left out or less than opaque: every part
    // under the strip is erased there, so the border prints the strip alone ([Part.underBorder]). Null otherwise.
    private val border: ((Canvas) -> Unit)? = null,
    // The fields whose ink is known without drawing them.
    knownInks: Map<String, Rect> = emptyMap(),
) {
    // Each field's ink, once it's known or been asked for (null when it draws nothing).
    private val inks = HashMap<String, Rect?>(knownInks)

    /**
     * Exactly where field [id] is printed: the box round the ink it draws (its letters and symbols, with their outlines
     * and shadows), in card units, on the card. It's what the preview outlines, so the outline sits on the field's own
     * print rather than on the box its text was laid out in (taller than its letters, and wider where it's aligned).
     * Null when the field draws nothing yet (a blank name), or isn't on the card. Worked out the first time it's asked
     * for, by drawing the field on its own: ask from one thread, the preview's.
     */
    fun inkOf(id: String): Rect? {
        if (id in inks) return inks[id]
        val ink = hits.of(id)?.let { field ->
            val draw = fieldDrawings[field.id] ?: return@let null
            Ink.bounds(inkArea(Rect(field.left, field.top, field.right, field.bottom), Rect(Offset.Zero, size)), draw)
        }
        inks[id] = ink
        return ink
    }

    /**
     * One drawn piece: [element] says which part of the card it is, [key] which one when there are several (`move:1`,
     * `art:0`), and [tags] which layers it's printed on. On the white layer it's ink where it's drawn, or, with
     * [whiteFromBrightness], where it's light (a black-and-white mask). [pictures] is how many pictures the card has,
     * for a picture's name.
     */
    class Part(
        val element: CardElement,
        val key: String,
        val bounds: Rect,
        val tags: List<String>,
        val whiteFromBrightness: Boolean = false,
        val pictures: Int = 0,
        /** Whether it's under the frame's border strip: erased where the strip is when the strip is left out or see-through. */
        val underBorder: Boolean = false,
        val draw: DrawScope.() -> Unit,
    ) {
        /** Whether it's white ink only: printed under the colour, and not a picture of its own. */
        val whiteOnly: Boolean get() = LayerTags.WHITE in tags && LayerTags.COLOR !in tags

        /**
         * What the part is called: its element's name, numbered where there are several of it (`Move 2`, `Picture 1`,
         * numbered as the Artwork list shows them), and the design's own pictures behind the frame are its background.
         */
        val displayName: String
            get() {
                val index = key.substringAfter(':', "").toIntOrNull()
                return when {
                    key.startsWith("move:") && index != null -> "Move ${index + 1}"
                    key.startsWith("art:") && index != null -> pictureName(index, maxOf(pictures, index + 1))
                    key.startsWith("frame-picture:") -> "Frame background"
                    key == PANELS -> "Frame panels"
                    key == BODY -> "Frame body"
                    key == STRIP -> "Frame border"
                    key == PRINTS -> "Frame over border"
                    else -> element.displayName
                }
            }
    }

    /**
     * Draws the card at the scope's own scale (one card unit per pixel: scale the scope first). [tag] draws only the
     * parts on that layer; [asMask] draws them as solid white where they're opaque, as a white-ink layer prints. The
     * whole card shows the white-ink-only parts as the white they print, under everything else.
     */
    fun draw(scope: DrawScope, tag: String? = null, asMask: Boolean = false) = with(scope) {
        // The card's own size: inside the scope, `size` is the scope's.
        val card = this@CardScene.size
        clipRect(0f, 0f, card.width, card.height) {
            cut(this) {
                when {
                    asMask -> drawMask(parts.filter { tag == null || tag in it.tags })
                    tag == null -> {
                        drawMask(parts.filter { it.whiteOnly })
                        drawParts(parts.filterNot { it.whiteOnly })
                    }
                    else -> drawParts(parts.filter { tag in it.tags })
                }
            }
        }
    }

    /**
     * [shown], bottom to top. With the border strip left out or see-through ([border]), the parts under the strip are
     * drawn into a layer of their own and erased by the strip's coverage, and the strip is added over that: each border
     * pixel is the strip at its opacity and nothing else, and at full opacity it's the same as the strip drawn over them.
     */
    private fun DrawScope.drawParts(shown: List<Part>) {
        val border = border ?: return shown.forEach { it.draw(this) }
        val card = this@CardScene.size
        val bounds = SkiaRect.makeLTRB(0f, 0f, card.width, card.height)
        drawIntoCanvas { canvas ->
            val c = canvas.skiaCanvas
            // On its own layer, so the strip is added to these parts only, not to what the card is drawn on.
            val all = c.saveLayer(bounds, null)
            val under = shown.filter { it.underBorder }
            if (under.isNotEmpty()) {
                val n = c.saveLayer(bounds, null)
                under.forEach { it.draw(this) }
                c.saveLayer(bounds, SkiaPaint().apply { blendMode = org.jetbrains.skia.BlendMode.DST_OUT })
                border(c)
                c.restoreToCount(n)
            }
            for (part in shown.filterNot { it.underBorder }) {
                if (part.key != STRIP) {
                    part.draw(this)
                    continue
                }
                val n = c.saveLayer(bounds, SkiaPaint().apply { blendMode = org.jetbrains.skia.BlendMode.PLUS })
                part.draw(this)
                c.restoreToCount(n)
            }
            c.restoreToCount(all)
        }
    }

    /**
     * [part] drawn on its own, as a layer of a layered file: a part under the border strip erased where the strip is,
     * when the strip is left out or see-through ([border]).
     */
    fun drawAlone(scope: DrawScope, part: Part) = with(scope) {
        val border = border
        if (border == null || !part.underBorder) return@with part.draw(this)
        val card = this@CardScene.size
        val bounds = SkiaRect.makeLTRB(0f, 0f, card.width, card.height)
        drawIntoCanvas { canvas ->
            val c = canvas.skiaCanvas
            val n = c.saveLayer(bounds, null)
            part.draw(this)
            c.saveLayer(bounds, SkiaPaint().apply { blendMode = org.jetbrains.skia.BlendMode.DST_OUT })
            border(c)
            c.restoreToCount(n)
        }
    }

    /**
     * [draw] drawn into a layer of its own, cut to the frame's card outline: each pixel kept as much as the card covers
     * it, so the frame's edge and the pictures under and over it end where the card does, as softly as the frame draws
     * it. Drawn as it is where the frame has no outline.
     */
    fun cut(scope: DrawScope, draw: DrawScope.() -> Unit) = with(scope) {
        val outline = outline ?: return@with draw()
        val card = this@CardScene.size
        drawIntoCanvas { canvas ->
            val bounds = SkiaRect.makeLTRB(0f, 0f, card.width, card.height)
            val n = canvas.skiaCanvas.saveLayer(bounds, null)
            draw()
            canvas.skiaCanvas.saveLayer(bounds, SkiaPaint().apply { blendMode = org.jetbrains.skia.BlendMode.DST_IN })
            outline(canvas.skiaCanvas)
            canvas.skiaCanvas.restoreToCount(n)
        }
    }

    // [shown] drawn into a layer of their own, then everything drawn painted white with its own coverage.
    private fun DrawScope.drawMask(shown: List<Part>) {
        if (shown.isEmpty()) return
        val card = this@CardScene.size
        drawIntoCanvas { canvas ->
            canvas.saveLayer(Rect(Offset.Zero, card), Paint())
            drawParts(
                shown.map { part ->
                    if (!part.whiteFromBrightness) return@map part
                    // A mask's light as its coverage: white ink where it's white, none where it's black.
                    Part(part.element, part.key, part.bounds, part.tags, true, part.pictures, part.underBorder) {
                        drawIntoCanvas { c ->
                            val luma = SkiaPaint().apply { colorFilter = ColorFilter.luma }
                            val n = c.skiaCanvas.saveLayer(SkiaRect.makeLTRB(0f, 0f, card.width, card.height), luma)
                            part.draw(this)
                            c.skiaCanvas.restoreToCount(n)
                        }
                    }
                },
            )
            drawRect(Color.White, size = card, blendMode = BlendMode.SrcIn)
            canvas.restore()
        }
    }

    /**
     * The part under [point] (in card units) to pick: the smallest box there, so the frame and full-card artwork, which
     * cover everything, are only picked where nothing else is.
     */
    fun partAt(point: Offset): Part? = parts.filter { it.bounds.contains(point) }.minByOrNull { it.bounds.width * it.bounds.height }

    /** Every part drawn for [key] (a part's key, or an element's id for all of its parts), merged into one box. */
    fun boundsOf(key: String): Rect? = parts.filter { it.key == key || it.element.id == key }.map { it.bounds }
        .reduceOrNull { a, b -> Rect(minOf(a.left, b.left), minOf(a.top, b.top), maxOf(a.right, b.right), maxOf(a.bottom, b.bottom)) }

    /** Lays out [card]'s [stage] as parts, bottom to top, and notes where each field is printed. */
    private class Builder(private val card: PtcgCard, private val stage: CardStage) {
        private val parts = mutableListOf<Part>()
        private val hits = CardHitMap.Builder()
        private val drawings = mutableMapOf<String, (Canvas) -> Unit>()
        private val knownInks = mutableMapOf<String, Rect>()
        private val full = Rect(0f, 0f, stage.width.toFloat(), stage.height.toFloat())

        fun build(): CardScene {
            background()
            art(ArtPlacement.BEHIND_FRAME, stage.backgroundClip)
            frame()
            art(ArtPlacement.OVER_FACE, stage.foregroundClip)
            strip()
            art(ArtPlacement.OVER_BORDER, stage.foregroundClip)
            panels()
            art(ArtPlacement.ABOVE_FRAME, stage.foregroundClip)
            texts()
            art(ArtPlacement.ABOVE_TEXT, stage.foregroundClip)
            stripHits()
            val outline = stage.frameLayers?.outline?.let { node -> { c: Canvas -> node.draw(c) } }
            val size = Size(stage.width.toFloat(), stage.height.toFloat())
            return CardScene(size, parts, hits.build(), drawings.toMap(), outline, borderCoverage(), knownInks.toMap())
        }

        // Whether the border strip is left out or see-through, so that what's under it is erased there ([drawParts]).
        private val cutsBorder: Boolean = stage.frameLayers?.let { it.split && it.strip != null } == true &&
            (stage.omitFrameStrip || stage.frameLayers.strip!!.opacity < 1.0)

        // The strip's coverage, without its opacity or colour, where [cutsBorder].
        private fun borderCoverage(): ((Canvas) -> Unit)? {
            if (!cutsBorder) return null
            val coverage = stage.frameLayers!!.strip!!.clone().apply {
                opacity = 1.0
                colorFilters = emptyList()
            }
            return { c -> coverage.draw(c) }
        }

        // Parts are under the border strip until it's added.
        private var underBorder = true

        /**
         * Notes that [id] is edited where [bounds] is, for a click on the card ([CardHitMap]), as much of it as is on the
         * card, and that [draw] draws it, for its ink ([inkOf]). The first box for a field wins, as in the hit map.
         */
        private fun hit(id: String, label: String, bounds: Rect?, draw: (Canvas) -> Unit) {
            val box = bounds?.intersect(full) ?: return
            if (box.isEmpty || id in drawings) return
            hits.add(CardHitMap.Field(id, label, box.left, box.top, box.right, box.bottom))
            drawings[id] = draw
        }

        private fun add(element: CardElement, key: String, bounds: Rect?, under: Boolean = underBorder, draw: (Canvas) -> Unit) {
            if (bounds == null || bounds.isEmpty) return
            parts += Part(element, key, bounds, card.tagsOf(element), underBorder = under) {
                drawIntoCanvas { draw(it.skiaCanvas) }
            }
        }

        // The card's colour, then the design's own pictures behind the frame.
        private fun background() {
            stage.background?.let { background ->
                add(CardElement.BACKGROUND, CardElement.BACKGROUND.id, full) { c ->
                    clipped(c, stage.backgroundClip) { background.draw(it) }
                }
            }
            stage.framePictures.forEachIndexed { i, picture ->
                add(CardElement.FRAME, "frame-picture:$i", bounds(picture)?.intersect(full)) { c ->
                    clipped(c, stage.backgroundClip) { picture.draw(it) }
                }
            }
        }

        // Each picture on its own layers, or the artwork's.
        private fun art(placement: ArtPlacement, clip: Path) = stage.art.filter { it.placement == placement }.forEach { a ->
            val bounds = bounds(a.group)?.intersect(full)?.takeUnless { it.isEmpty } ?: return@forEach
            val layer = card.art.getOrNull(a.index)
            val tags = layer?.let(card::tagsOf) ?: card.tagsOf(CardElement.ART)
            val whiteFromBrightness = layer?.whiteFromBrightness == true
            parts += Part(CardElement.ART, "art:${a.index}", bounds, tags, whiteFromBrightness, card.art.size, underBorder) {
                drawIntoCanvas { c -> clipped(c.skiaCanvas, clip) { a.group.draw(it) } }
            }
        }

        // The frame's layers: all three as one; or, with pictures between its layers or its border cut, its plain fill
        // under them (its strip and printing over them: strip(), panels()); and the words it prints, for the white ink
        // under them. A frame not split yet is drawn whole by panels().
        // The frame's layers aren't cut to the card's edge: the frame is the edge, and cut, its own edge pixels would
        // change.
        private fun frame() {
            val layers = stage.frameLayers ?: return
            if (!layers.split) {
                // Drawn whole in panels(), over every picture.
            } else if (between) {
                layers.fill?.let { fill -> add(CardElement.FRAME, BODY, full) { c -> fill.draw(c) } }
            } else {
                add(CardElement.FRAME, CardElement.FRAME.id, full) { c ->
                    layers.fill?.draw(c)
                    layers.strip?.draw(c)
                    layers.parts.draw(c)
                }
            }
            val wording = stage.wording ?: return
            val box = wording.bounds.let { Rect(it.left, it.top, it.right, it.bottom) }
            // The words are printed by the frame's parts, over the border.
            add(CardElement.FRAME_WORDING, CardElement.FRAME_WORDING.id, box, under = false) { c ->
                clipped(c, stage.foregroundClip) { FrameWording.draw(it, layers.parts, wording) }
            }
        }

        // The frame's outer border strip, with pictures between its layers: over those placed over the face, under
        // those placed over the border. Left out, the pieces of the frame's elements it carries over the border are
        // drawn in its place, so a bar or a box that runs onto the border stays whole; see-through, those pieces stay
        // opaque. Everything from here up is over the border.
        private fun strip() {
            val strip = stage.frameLayers?.strip?.takeIf { between }
            underBorder = false
            if (strip == null) return
            val prints = stage.frameLayers.prints
            if (stage.omitFrameStrip) {
                if (prints != null) add(CardElement.FRAME, PRINTS, full) { c -> prints.draw(c) }
                return
            }
            if (prints == null || strip.opacity >= 1.0) return add(CardElement.FRAME, STRIP, full) { c -> strip.draw(c) }
            // See-through, the strip's opacity is the band's: the elements' pieces it carries print whole. The strip at
            // its opacity, plus its prints at the rest of it, adds up to each piece's own pixel (the prints are the
            // strip's own pixels there, and clear elsewhere).
            val rest = prints.clone().apply { opacity = 1.0 - strip.opacity }
            add(CardElement.FRAME, STRIP, full) { c ->
                strip.draw(c)
                val n = c.saveLayer(null, SkiaPaint().apply { blendMode = org.jetbrains.skia.BlendMode.PLUS })
                rest.draw(c)
                c.restoreToCount(n)
            }
        }

        // The frame's outer border strip, edited where it's printed: a box along each side ([STRIP_FIELD]:left, top,
        // right, bottom), as deep as the strip reaches in from that side ([stripDepths]). Its ink is the strip itself,
        // so the outline follows the strip. Noted last: every field printed on the strip is smaller and wins there. Kept
        // with the strip left out, so it can be clicked to put it back.
        private fun stripHits() {
            val strip = stage.frameLayers?.strip ?: return
            val image = strip.image ?: return
            val depths = stripDepths(image) ?: return
            val scale = full.width / image.width
            val (left, top, right, bottom) = depths.map { it * scale }
            val boxes = listOf(
                "left" to Rect(0f, 0f, left, full.height),
                "top" to Rect(0f, 0f, full.width, top),
                "right" to Rect(full.width - right, 0f, full.width, full.height),
                "bottom" to Rect(0f, full.height - bottom, full.width, full.height),
            )
            val allRound = strip.opacity >= 1.0 && minOf(left, top, minOf(right, bottom)) >= 1f
            for ((side, box) in boxes) {
                hit("$STRIP_FIELD:$side", STRIP_LABEL, box) { c -> strip.draw(c) }
                if (allRound) filledArea(image, box)?.let { knownInks["$STRIP_FIELD:$side"] = it }
            }
        }

        // The ink of a strip [image] that goes all round the card, looked for from [box] ([inkArea]): all of the area, once
        // that reaches past the card's rounded corners, or null when it doesn't. Drawing the strip to find that takes the
        // UI thread some 100 ms in the browser, scaled down from four times the size.
        private fun filledArea(image: org.jetbrains.skia.Image, box: Rect): Rect? {
            val area = inkArea(box, full)
            val pixels = image.width / full.width
            val line = (area.height * pixels).toInt() - 1
            val pastCorners = FrameCorners.outline(image).all { it != null && it[line.coerceIn(it.indices)] < pixels }
            return Rect(floor(area.left), floor(area.top), ceil(area.right), ceil(area.bottom)).takeIf { pastCorners }
        }

        // Everything the frame prints over its fill (its bars, lines, labels, boxes, text and symbols), over the
        // pictures between its layers. A frame not split yet: the whole picture, over every picture between its layers,
        // whether or not its strip is left out.
        private fun panels() {
            val layers = stage.frameLayers ?: return
            if (layers.split && !between) return
            val key = if (layers.split) PANELS else CardElement.FRAME.id
            add(CardElement.FRAME, key, full) { c -> layers.parts.draw(c) }
        }

        // Whether the frame is drawn as its layers apart: with pictures between them, or with its border cut.
        private val between = stage.art.any { it.placement in CardStage.BETWEEN } || cutsBorder

        // Where fields that print nothing are laid out, noted after every printed field, so a printed one keeps its box.
        private val slots = mutableListOf<Pair<CardStage.Part, SkiaRect>>()

        // The card's text and marks, the moves one part each; then where the fields that print nothing would print.
        private fun texts() {
            for (p in stage.parts) {
                val items = p.itemName?.let { name -> p.group.children.filter { it.name == name } }
                when {
                    !p.group.visible -> p.slot?.let { slots += p to it }
                    items == null -> text(p)
                    else -> items.forEachIndexed { i, item -> move(p, i, item) }
                }
            }
            for ((p, slot) in slots) {
                if (p.element !in
                    NOT_EDITED
                ) {
                    hit(p.element.id, p.element.displayName, Rect(slot.left, slot.top, slot.right, slot.bottom)) {}
                }
            }
        }

        // One part, edited where it's printed, or where it's laid out when it prints nothing.
        private fun text(p: CardStage.Part) {
            val box = bounds(p.group)
            val draw = filtered(p.group, stage.textFilter)
            add(p.element, p.element.id, box, draw = draw)
            if (box == null) p.slot?.let { slots += p to it }
            if (p.element !in NOT_EDITED) hit(p.element.id, p.element.displayName, box, draw)
        }

        // The moves' [index]th, [item]: a part of its own, and its fields ([moveHits]).
        private fun move(p: CardStage.Part, index: Int, item: Node) {
            val key = "${p.element.id.removeSuffix("s")}:$index"
            val box = bounds(item)
            val draw = filtered(item, stage.textFilter)
            add(p.element, key, box, draw = draw)
            val group = item as? Group ?: return
            moveHits(key, "Move ${index + 1}", group, p.itemSlots(group))
            hit(key, "Move ${index + 1}", box, draw)
        }

        // A move's own fields, so a click lands on the one it's over: its name, cost, damage and text, each where it's
        // printed or, when the move hasn't got it, where it would be ([empty], in the move's space). The rest of the
        // move's box is its name too ([move]), so a move whose name is still blank can be clicked where it will be printed.
        private fun moveHits(key: String, name: String, group: Group, empty: Map<String, SkiaRect>) {
            fun field(id: String, label: String, node: String) {
                val found = group.findOne(node)
                val printed = found?.let(::bounds)
                if (found != null && printed != null) return hit(id, label, printed, filtered(found, stage.textFilter))
                val slot = empty[node]?.let { Node.mapRect(group.transformTo(null), it) } ?: return
                hit(id, label, Rect(slot.left, slot.top, slot.right, slot.bottom)) {}
            }
            field("$key:cost", "$name cost", Moves.ENERGY)
            field("$key:damage", "$name damage", Moves.DAMAGE)
            field("$key:text", "$name text", Moves.DESCRIPTION)
            field("$key:name", "$name name", Moves.NAME)
        }
    }

    companion object {
        /** [card] laid out by [viewer] (which brings the pictures) as a scene of its parts. */
        fun of(card: PtcgCard, viewer: CardViewer): CardScene = of(card, viewer.build(card))

        /** [of], with a [pause] after each part laid out. */
        suspend fun of(card: PtcgCard, viewer: CardViewer, pause: suspend () -> Unit): CardScene = of(card, viewer.build(card, pause))

        fun of(card: PtcgCard, stage: CardStage): CardScene = Builder(card, stage).build()

        /** The key of what the frame prints over its fill (its parts), drawn over the pictures placed over the border. */
        const val PANELS = "frame-panels"

        /** The key of the frame's plain fill (its body), under the pictures placed over the border. */
        const val BODY = "frame-body"

        /** The key of the frame's outer border strip, drawn apart for pictures to go under or over it. */
        const val STRIP = "frame-strip"
        const val PRINTS = "frame-prints"

        /** The hit map's field for the frame's outer border strip: one box a side, `strip:left` and the rest. */
        const val STRIP_FIELD = "strip"
        private const val STRIP_LABEL = "Border strip"

        /**
         * How far in from each side (left, top, right, bottom) the border strip [image] reaches, in its own pixels: the
         * most, across lines at a quarter, half and three quarters along the side, of the run of drawn pixels from the
         * edge. Null when it reaches in from no side.
         */
        internal fun stripDepths(image: org.jetbrains.skia.Image): List<Float>? = depths.getOrPut(image) { measuredDepths(image) }

        private val depths = RecentlyUsed<org.jetbrains.skia.Image, List<Float>?>(KEPT)

        private fun measuredDepths(image: org.jetbrains.skia.Image): List<Float>? {
            val w = image.width
            val h = image.height

            // Only the lines looked along are read: a row across for the left and right sides, a column down for the top
            // and bottom.
            fun row(y: Int): ByteArray? = alphaOf(image, 0, y, w, 1)
            fun column(x: Int): ByteArray? = alphaOf(image, x, 0, 1, h)
            fun run(line: ByteArray, length: Int, at: (Int) -> Int): Int =
                (0 until length).firstOrNull { line[at(it)].toInt() == 0 } ?: length
            val along = listOf(QUARTER, HALF, QUARTER * 3)
            val rows = along.map { f -> row((h * f).toInt()) ?: return null }
            val columns = along.map { f -> column((w * f).toInt()) ?: return null }
            val depths = listOf(
                rows.maxOf { run(it, w / 2) { i -> i } },
                columns.maxOf { run(it, h / 2) { i -> i } },
                rows.maxOf { run(it, w / 2) { i -> w - 1 - i } },
                columns.maxOf { run(it, h / 2) { i -> h - 1 - i } },
            )
            return depths.map { it.toFloat() }.takeIf { d -> d.any { it > 0f } }
        }

        private const val QUARTER = 0.25
        private const val KEPT = 16
        private const val HALF = 0.5

        /** The parts that aren't edited by clicking them on the card: the design draws them, or a picture does. */
        private val NOT_EDITED = setOf(CardElement.FRAME, CardElement.FRAME_WORDING, CardElement.BACKGROUND, CardElement.ART)

        // The least room looked in round a field's box for its ink, in card units.
        private const val INK_ROOM = 24f

        // Where the ink of a field laid out in [box] is looked for on the [card]: room round the box, for the letters that
        // reach past it (descenders, outlines).
        private fun inkArea(box: Rect, card: Rect): Rect {
            val room = maxOf(box.height, INK_ROOM)
            return Rect(box.left - room, box.top - room, box.right + room, box.bottom + room).intersect(card)
        }

        private fun bounds(node: Node): Rect? = node.clientRect(null)?.let { Rect(it.left, it.top, it.right, it.bottom) }

        private fun clipped(c: Canvas, clip: Path, draw: (Canvas) -> Unit) {
            val n = c.save()
            c.clipPath(clip, ClipMode.INTERSECT, true)
            draw(c)
            c.restoreToCount(n)
        }

        // Draws [node] where it sits in the card (under its groups' transforms).
        private fun drawPlaced(c: Canvas, node: Node, drawn: Node = node) {
            val n = c.save()
            node.parent?.let { c.concat(it.transformTo(null)) }
            drawn.draw(c)
            c.restoreToCount(n)
        }

        // The text filter of the split two-type frames: the part as it is on one side, recoloured on the other.
        private fun filtered(node: Node, filter: CardStage.TextFilter?): (Canvas) -> Unit {
            if (filter == null) return { c -> drawPlaced(c, node) }
            val from = Css.color(filter.colorToReplace)
            val recoloured = node.clone()
            val texts = if (recoloured is Group) recoloured.find { it is Text } else listOf(recoloured).filterIsInstance<Text>()
            for (t in texts.filterIsInstance<Text>()) {
                if (from != null && (t.fill as? Fill.Solid)?.color == from) t.fill(filter.color)
            }
            return { c ->
                var n = c.save()
                c.clipPath(filter.recolouredSide, ClipMode.DIFFERENCE, true)
                drawPlaced(c, node)
                c.restoreToCount(n)
                n = c.save()
                c.clipPath(filter.originalSide, ClipMode.DIFFERENCE, true)
                drawPlaced(c, node, recoloured)
                c.restoreToCount(n)
            }
        }
    }
}
