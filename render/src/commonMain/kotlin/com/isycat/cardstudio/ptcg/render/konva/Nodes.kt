package com.isycat.cardstudio.ptcg.render.konva

import com.isycat.cardstudio.kit.platform.toRadians
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import org.jetbrains.skia.BlendMode
import org.jetbrains.skia.Canvas
import org.jetbrains.skia.ClipMode
import org.jetbrains.skia.Color4f
import org.jetbrains.skia.FilterTileMode
import org.jetbrains.skia.Gradient
import org.jetbrains.skia.ImageFilter
import org.jetbrains.skia.Matrix33
import org.jetbrains.skia.Paint
import org.jetbrains.skia.PaintMode
import org.jetbrains.skia.PaintStrokeJoin
import org.jetbrains.skia.Path
import org.jetbrains.skia.PathBuilder
import org.jetbrains.skia.Point
import org.jetbrains.skia.RRect
import org.jetbrains.skia.Rect as SkRect
import org.jetbrains.skia.Shader

/**
 * A small scene graph that draws the way Konva (the canvas library the designs were made for) does, on Skia,
 * so the site's layout code ports line for line: nodes with Konva's attributes, transform order, text measuring and
 * stroke and shadow rules. Units are the site's card pixels (745 × 1040).
 */
abstract class Node {
    var name: String = ""
    var x = 0.0
    var y = 0.0
    var scaleX = 1.0
    var scaleY = 1.0
    var rotation = 0.0
    var skewX = 0.0
    var offsetX = 0.0
    var offsetY = 0.0
    var visible = true
    var opacity = 1.0

    /** How this node is laid on what's under it (`destination-out` cuts it away); null draws it normally. */
    var composite: BlendMode? = null

    /** Free-form attributes some layouts keep on nodes (Konva's `setAttr`). */
    val attrs = HashMap<String, Any?>()

    var parent: Group? = null
        internal set

    open var width: Double = 0.0
    open var height: Double = 0.0

    fun position(x: Double, y: Double) {
        this.x = x
        this.y = y
    }

    fun scale(s: Double) {
        scaleX = s
        scaleY = s
    }

    fun hide() {
        visible = false
    }

    fun show() {
        visible = true
    }

    /** Takes this node out of its group. */
    fun destroy() {
        parent?.remove(this)
    }

    fun remove() = destroy()

    fun moveToBottom() {
        val p = parent ?: return
        p.children.remove(this)
        p.children.add(0, this)
    }

    fun moveToTop() {
        val p = parent ?: return
        p.children.remove(this)
        p.children.add(this)
    }

    /** Konva's `zIndex(i)`: moves this node to index [index] among its group's children. */
    fun zIndex(index: Int) {
        val p = parent ?: return
        p.children.remove(this)
        p.children.add(index.coerceIn(0, p.children.size), this)
    }

    /** The node's transform in its parent's space, in Konva's order: move, turn, skew, scale, then offset. */
    fun transform(): Matrix33 {
        var m = Matrix33.makeTranslate(x.toFloat(), y.toFloat())
        if (rotation != 0.0) m = m.makeConcat(turnOf(rotation.toFloat()))
        if (skewX != 0.0) m = m.makeConcat(Matrix33.makeSkew(skewX.toFloat(), 0f))
        if (scaleX != 1.0 || scaleY != 1.0) m = m.makeConcat(Matrix33.makeScale(scaleX.toFloat(), scaleY.toFloat()))
        if (offsetX != 0.0 || offsetY != 0.0) m = m.makeConcat(Matrix33.makeTranslate(-offsetX.toFloat(), -offsetY.toFloat()))
        return m
    }

    /** The transform from this node's space to [ancestor]'s (or the scene's, when null). */
    fun transformTo(ancestor: Group?): Matrix33 {
        var m = transform()
        var p = parent
        while (p != null && p !== ancestor) {
            m = p.transform().makeConcat(m)
            p = p.parent
        }
        return m
    }

    /** Draws the node and what's in it, with [alpha] from the groups it's in. */
    fun draw(canvas: Canvas, alpha: Double = 1.0) {
        if (!visible || opacity <= 0.0) return
        val count = canvas.save()
        canvas.concat(transform())
        val blend = composite
        if (blend != null) {
            canvas.saveLayer(null, Paint().apply { blendMode = blend })
        }
        drawSelf(canvas, alpha * opacity)
        canvas.restoreToCount(count)
    }

    protected abstract fun drawSelf(canvas: Canvas, alpha: Double)

    /** The node's own box, before its transform; null when it covers nothing. */
    open fun selfRect(): SkRect? = if (width > 0 || height > 0) SkRect.makeWH(width.toFloat(), height.toFloat()) else null

    /** The box the node covers in [ancestor]'s space (Konva's `getClientRect({relativeTo})`), or null when it covers nothing. */
    open fun clientRect(ancestor: Group? = parent): SkRect? {
        if (!visible) return null
        val r = selfRect() ?: return null
        return mapRect(transformTo(ancestor), r)
    }

    /** A copy of this node with the same attributes (and copies of what's in it), not in any group. */
    abstract fun clone(): Node

    protected fun <T : Node> copyBase(to: T): T {
        to.name = name
        to.x = x
        to.y = y
        to.scaleX = scaleX
        to.scaleY = scaleY
        to.rotation = rotation
        to.skewX = skewX
        to.offsetX = offsetX
        to.offsetY = offsetY
        to.visible = visible
        to.opacity = opacity
        to.composite = composite
        to.attrs.putAll(attrs)
        to.width = width
        to.height = height
        return to
    }

    companion object {
        fun mapRect(m: Matrix33, r: SkRect): SkRect {
            val pts = arrayOf(Point(r.left, r.top), Point(r.right, r.top), Point(r.right, r.bottom), Point(r.left, r.bottom)).map {
                map(m, it)
            }
            return SkRect(pts.minOf { it.x }, pts.minOf { it.y }, pts.maxOf { it.x }, pts.maxOf { it.y })
        }

        fun map(m: Matrix33, p: Point): Point {
            val a = m.mat
            val w = a[6] * p.x + a[7] * p.y + a[8]
            return Point((a[0] * p.x + a[1] * p.y + a[2]) / w, (a[3] * p.x + a[4] * p.y + a[5]) / w)
        }

        fun union(rects: List<SkRect>): SkRect? = rects.reduceOrNull { a, b ->
            SkRect(minOf(a.left, b.left), minOf(a.top, b.top), maxOf(a.right, b.right), maxOf(a.bottom, b.bottom))
        }
    }
}

/** Konva's Group: nodes drawn together, optionally clipped to a box or a path in the group's own space. */
open class Group(name: String = "") : Node() {
    val children = mutableListOf<Node>()

    var clip: SkRect? = null
    var clipPath: Path? = null

    /** When set, the group draws everything but the clip (the site's inverted crop windows). */
    var clipInverted = false

    init {
        this.name = name
    }

    fun add(vararg nodes: Node): Group {
        for (n in nodes) {
            n.parent?.children?.remove(n)
            n.parent = this
            children.add(n)
        }
        return this
    }

    fun remove(node: Node) {
        if (children.remove(node)) node.parent = null
    }

    fun destroyChildren() {
        children.forEach { it.parent = null }
        children.clear()
    }

    /** Every node inside this one, at any depth, that matches [test] (Konva's `find`). */
    fun find(test: (Node) -> Boolean): List<Node> {
        val out = mutableListOf<Node>()
        fun walk(g: Group) {
            for (c in g.children) {
                if (test(c)) out.add(c)
                if (c is Group) walk(c)
            }
        }
        walk(this)
        return out
    }

    fun findByName(name: String): List<Node> = find { it.name == name }

    /** The first node inside this one named [name] (Konva's `findOne(".name")`). */
    fun findOne(name: String): Node? {
        for (c in children) {
            if (c.name == name) return c
            if (c is Group) c.findOne(name)?.let { return it }
        }
        return null
    }

    fun hasChildren() = children.isNotEmpty()

    override fun drawSelf(canvas: Canvas, alpha: Double) {
        clip?.let { canvas.clipRect(it, if (clipInverted) ClipMode.DIFFERENCE else ClipMode.INTERSECT, true) }
        clipPath?.let { canvas.clipPath(it, if (clipInverted) ClipMode.DIFFERENCE else ClipMode.INTERSECT, true) }
        for (c in children.toList()) c.draw(canvas, alpha)
    }

    override fun selfRect(): SkRect? = null

    override fun clientRect(ancestor: Group?): SkRect? {
        if (!visible) return null
        val own = transformTo(ancestor)
        val rects =
            children.mapNotNull { c ->
                c.clientRect(this)?.let { mapRect(own, it) }
            }
        val box = union(rects) ?: return null
        val c = clip ?: clipPath?.bounds
        if (c == null || clipInverted) return box
        val clipBox = mapRect(own, c)
        return box.intersect(clipBox)
    }

    override fun clone(): Group {
        val g = copyBase(Group())
        g.clip = clip
        g.clipPath = clipPath
        g.clipInverted = clipInverted
        children.forEach { g.add(it.clone()) }
        return g
    }
}

/** A colour, or a straight gradient across the node from [start] to [end] (in the node's own space). */
sealed interface Fill {
    data class Solid(val color: Int) : Fill

    data class Linear(val start: Point, val end: Point, val colors: IntArray, val stops: FloatArray?) : Fill

    companion object {
        fun of(css: String?): Fill? = Css.color(css)?.let(::Solid)
    }
}

/**
 * A turn of [deg] degrees (clockwise), as `Matrix33.makeRotate` makes it. skiko 0.150.2's makeRotate converts degrees to
 * radians the wrong way round (by 180/π, not π/180), so it turns by the wrong angle.
 */
fun turnOf(deg: Float): Matrix33 {
    val rad = toRadians(deg.toDouble())
    // makeRotate's own snapping: a sine or cosine this close to 0 is 0, so a quarter turn is exact.
    val s = sin(rad).takeIf { abs(it) > ROTATION_SNAP } ?: 0.0
    val c = cos(rad).takeIf { abs(it) > ROTATION_SNAP } ?: 0.0
    return Matrix33(c.toFloat(), (-s).toFloat(), 0f, s.toFloat(), c.toFloat(), 0f, 0f, 0f, 1f)
}

private const val ROTATION_SNAP = 1.0 / 4096

/**
 * Skia's gradient through [colors] (ARGB) at [stops] (evenly spaced when null), clamped at the ends and blended in
 * premultiplied colour, as Skia's gradient shaders did before they took a [Gradient].
 */
fun gradient(colors: IntArray, stops: FloatArray?) = Gradient(
    Gradient.Colors(Array(colors.size) { Color4f(colors[it]) }, stops, FilterTileMode.CLAMP),
    Gradient.Interpolation(inPremul = Gradient.Interpolation.InPremul.YES),
)

/** The paint and shadow attributes Konva shapes share, and the way Konva draws with them. */
abstract class Shape : Node() {
    var fill: Fill? = null
    var stroke: Fill? = null
    var strokeWidth = 1.0
    var strokeEnabled = true
    var fillAfterStrokeEnabled = false
    var lineJoin: String? = null
    var shadowColor: Int? = null
    var shadowBlur = 0.0
    var shadowOffsetX = 0.0
    var shadowOffsetY = 0.0
    var shadowOpacity = 1.0
    var shadowEnabled = true
    var shadowForStrokeEnabled = true

    /** Konva's `getOutlinedTextProps`: an outline of [color] [width] wide drawn under the fill, or none without a colour. */
    fun outline(color: String?, width: Double = 5.0) {
        val c = Css.color(color)
        if (color.isNullOrEmpty() || c == null) {
            strokeEnabled = false
            return
        }
        lineJoin = "round"
        fillAfterStrokeEnabled = true
        shadowForStrokeEnabled = false
        stroke = Fill.Solid(c)
        strokeEnabled = true
        strokeWidth = width
    }

    fun fill(css: String?) {
        fill = Fill.of(css)
    }

    protected fun hasShadow() = shadowEnabled && shadowColor != null && (shadowBlur > 0 || shadowOffsetX != 0.0 || shadowOffsetY != 0.0)

    protected fun paintFor(f: Fill, alpha: Double, stroke: Boolean, shadow: Boolean): Paint = Paint().apply {
        isAntiAlias = true
        when (f) {
            is Fill.Solid -> color = withAlpha(f.color, alpha)
            is Fill.Linear -> {
                shader = Shader.makeLinearGradient(f.start, f.end, gradient(f.colors, f.stops))
                this.alpha = (alpha * 255).toInt().coerceIn(0, 255)
            }
        }
        if (stroke) {
            mode = PaintMode.STROKE
            strokeWidth = this@Shape.strokeWidth.toFloat()
            strokeJoin =
                when (lineJoin) {
                    "round" -> PaintStrokeJoin.ROUND
                    "bevel" -> PaintStrokeJoin.BEVEL
                    else -> PaintStrokeJoin.MITER
                }
            strokeMiter = if (this@Shape is Text) 2f else 10f
        }
        if (shadow && hasShadow()) {
            val c = withAlpha(shadowColor!!, shadowOpacity * alpha)
            imageFilter =
                ImageFilter.makeDropShadow(
                    shadowOffsetX.toFloat(),
                    shadowOffsetY.toFloat(),
                    (shadowBlur / 2).toFloat(),
                    (shadowBlur / 2).toFloat(),
                    c,
                )
        }
    }

    /**
     * Konva's fill-then-stroke (or stroke-then-fill), with its shadow rules: the shadow goes on the fill, and on the
     * stroke only when [shadowForStrokeEnabled]; a stroke drawn first without its shadow leaves the fill without one too.
     */
    protected fun fillStroke(alpha: Double, drawFill: (Paint) -> Unit, drawStroke: (Paint) -> Unit) {
        val f = fill
        val s = stroke.takeIf { strokeEnabled && strokeWidth > 0 }
        if (fillAfterStrokeEnabled) {
            var shadowLeft = true
            if (s != null) {
                drawStroke(paintFor(s, alpha, stroke = true, shadow = shadowForStrokeEnabled))
                if (!shadowForStrokeEnabled) shadowLeft = false
            }
            if (f != null) drawFill(paintFor(f, alpha, stroke = false, shadow = shadowLeft))
        } else {
            if (f != null) drawFill(paintFor(f, alpha, stroke = false, shadow = true))
            if (s != null) drawStroke(paintFor(s, alpha, stroke = true, shadow = shadowForStrokeEnabled))
        }
    }

    protected fun <T : Shape> copyShape(to: T): T {
        copyBase(to)
        to.fill = fill
        to.stroke = stroke
        to.strokeWidth = strokeWidth
        to.strokeEnabled = strokeEnabled
        to.fillAfterStrokeEnabled = fillAfterStrokeEnabled
        to.lineJoin = lineJoin
        to.shadowColor = shadowColor
        to.shadowBlur = shadowBlur
        to.shadowOffsetX = shadowOffsetX
        to.shadowOffsetY = shadowOffsetY
        to.shadowOpacity = shadowOpacity
        to.shadowEnabled = shadowEnabled
        to.shadowForStrokeEnabled = shadowForStrokeEnabled
        return to
    }

    companion object {
        fun withAlpha(color: Int, alpha: Double): Int {
            if (alpha >= 1.0) return color
            val a = ((color ushr 24) * alpha.coerceIn(0.0, 1.0)).toInt()
            return (a shl 24) or (color and 0xFFFFFF)
        }
    }
}

/** Konva's Rect, with per-corner radii (top left, top right, bottom right, bottom left). */
class RectNode : Shape() {
    var cornerRadius: DoubleArray = doubleArrayOf(0.0, 0.0, 0.0, 0.0)

    fun cornerRadius(r: Double) {
        cornerRadius = doubleArrayOf(r, r, r, r)
    }

    fun path(): Path {
        val (tl, tr, br, bl) = cornerRadius.map { it.toFloat() }
        val w = width.toFloat()
        val h = height.toFloat()
        return PathBuilder().apply {
            if (tl == 0f && tr == 0f && br == 0f && bl == 0f) {
                addRect(SkRect.makeWH(w, h))
            } else {
                addRRect(RRect.makeComplexLTRB(0f, 0f, w, h, floatArrayOf(tl, tl, tr, tr, br, br, bl, bl)))
            }
        }.detach()
    }

    override fun drawSelf(canvas: Canvas, alpha: Double) {
        val p = path()
        fillStroke(alpha, { canvas.drawPath(p, it) }, { canvas.drawPath(p, it) })
    }

    override fun clone() = copyShape(RectNode()).also { it.cornerRadius = cornerRadius.copyOf() }
}

/** Konva's Circle: centred on its position. */
class CircleNode(var radius: Double = 0.0) : Shape() {
    override fun drawSelf(canvas: Canvas, alpha: Double) {
        val r = radius.toFloat()
        fillStroke(alpha, { canvas.drawCircle(0f, 0f, r, it) }, { canvas.drawCircle(0f, 0f, r, it) })
    }

    override fun selfRect() = SkRect(-radius.toFloat(), -radius.toFloat(), radius.toFloat(), radius.toFloat())

    override fun clone() = copyShape(CircleNode(radius))
}

/** Konva's Star: [numPoints] points between [innerRadius] and [outerRadius], the first pointing up. */
class StarNode(var numPoints: Int = 5, var innerRadius: Double = 0.0, var outerRadius: Double = 0.0) : Shape() {
    private fun path() = PathBuilder().apply {
        for (n in 0 until numPoints * 2) {
            val r = if (n % 2 == 0) outerRadius else innerRadius
            val a = n * PI / numPoints
            val px = (r * sin(a)).toFloat()
            val py = (-r * cos(a)).toFloat()
            if (n == 0) moveTo(px, py) else lineTo(px, py)
        }
        closePath()
    }.detach()

    override fun drawSelf(canvas: Canvas, alpha: Double) {
        val p = path()
        fillStroke(alpha, { canvas.drawPath(p, it) }, { canvas.drawPath(p, it) })
    }

    override fun selfRect() = SkRect(-outerRadius.toFloat(), -outerRadius.toFloat(), outerRadius.toFloat(), outerRadius.toFloat())

    override fun clone() = copyShape(StarNode(numPoints, innerRadius, outerRadius))
}

/** Konva's Line: a polyline through [points] (x, y pairs), closed into a polygon when [closed]. */
class LineNode(var points: DoubleArray = DoubleArray(0), var closed: Boolean = false) : Shape() {
    private fun path(): Path {
        val pts = points
        return PathBuilder().apply {
            for (i in pts.indices step 2) {
                if (i == 0) moveTo(pts[0].toFloat(), pts[1].toFloat()) else lineTo(pts[i].toFloat(), pts[i + 1].toFloat())
            }
            if (closed) closePath()
        }.detach()
    }

    override fun drawSelf(canvas: Canvas, alpha: Double) {
        val p = path()
        fillStroke(alpha, { if (closed) canvas.drawPath(p, it) }, { canvas.drawPath(p, it) })
    }

    override fun selfRect(): SkRect? = if (points.isEmpty()) null else path().bounds

    override fun clone() = copyShape(LineNode(points.copyOf(), closed))
}

/** A filled outline (an SVG path), for clip shapes and symbols. */
class PathNode(var path: Path = Path()) : Shape() {
    override fun drawSelf(canvas: Canvas, alpha: Double) {
        fillStroke(alpha, { canvas.drawPath(path, it) }, { canvas.drawPath(path, it) })
    }

    override fun selfRect(): SkRect = path.bounds

    override fun clone() = copyShape(PathNode(path))
}
