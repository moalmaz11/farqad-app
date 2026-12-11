package com.moalmaz.farqad

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.view.View
import android.widget.LinearLayout

val BG: Int = Color.parseColor("#050A14")
val TEXT: Int = Color.parseColor("#EEF4FF")
val SOFT: Int = Color.parseColor("#C9D6EE")
val MUTED: Int = Color.parseColor("#8E9BB5")
val ACCENT: Int = Color.parseColor("#5EEAD4")
val VIOLET: Int = Color.parseColor("#7C5CFF")
val CYAN: Int = Color.parseColor("#22D3EE")
val HERO_TINT: Int = Color.argb(199, 14, 21, 36)

fun white(alpha: Int): Int = Color.argb(alpha, 255, 255, 255)
fun Context.dpf(v: Float): Float = v * resources.displayMetrics.density
fun Context.dpi(v: Float): Int = (v * resources.displayMetrics.density).toInt()

// Glass card: translucent fill, 1dp border, soft top light (D's inset highlight)
fun glass(ctx: Context, r: Float): LayerDrawable {
    val base = GradientDrawable().apply {
        setColor(white(15))
        cornerRadius = ctx.dpf(r)
        setStroke(ctx.dpi(1f), white(26))
    }
    val shine = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(white(20), white(0))).apply {
        cornerRadius = ctx.dpf(r)
    }
    return LayerDrawable(arrayOf<Drawable>(base, shine))
}

fun roundRect(ctx: Context, r: Float, fill: Int, stroke: Int): GradientDrawable = GradientDrawable().apply {
    setColor(fill)
    cornerRadius = ctx.dpf(r)
    setStroke(ctx.dpi(1f), stroke)
}

fun pill(ctx: Context, fill: Int, stroke: Int = white(31)): GradientDrawable = roundRect(ctx, 999f, fill, stroke)

fun circleDrawable(ctx: Context, fill: Int, stroke: Int): GradientDrawable = GradientDrawable().apply {
    shape = GradientDrawable.OVAL
    setColor(fill)
    setStroke(ctx.dpi(1f), stroke)
}

// Hero border: 1dp gradient edge (135 degrees) around the inner dark glass
fun heroBorder(ctx: Context, r: Float): GradientDrawable =
    GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(white(71), white(10), white(36))).apply {
        cornerRadius = ctx.dpf(r)
    }

fun heroInner(ctx: Context, r: Float): GradientDrawable = GradientDrawable().apply {
    setColor(Color.argb(199, 14, 21, 36))
    cornerRadius = ctx.dpf(r - 1f)
}

fun dotDrawable(ctx: Context, on: Boolean): GradientDrawable = GradientDrawable().apply {
    shape = GradientDrawable.OVAL
    if (on) {
        setColor(ACCENT)
    } else {
        setColor(Color.TRANSPARENT)
        setStroke(ctx.dpi(1.5f), ACCENT)
    }
}

fun glow(canvas: Canvas, paint: Paint, cx: Float, cy: Float, r: Float, color: Int, alpha: Int) {
    val solid = Color.argb(alpha, Color.red(color), Color.green(color), Color.blue(color))
    val clear = Color.argb(0, Color.red(color), Color.green(color), Color.blue(color))
    paint.shader = RadialGradient(cx, cy, r, intArrayOf(solid, clear), floatArrayOf(0f, 1f), Shader.TileMode.CLAMP)
    canvas.drawCircle(cx, cy, r, paint)
}

// The three soft light blobs behind the screen, placed like D's aurora
class AuroraView(c: Context) : View(c) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    override fun onDraw(canvas: Canvas) {
        val d = resources.displayMetrics.density
        val w = width.toFloat()
        val h = height.toFloat()
        glow(canvas, paint, 50 * d, 60 * d, 170 * d, ACCENT, 56)
        glow(canvas, paint, w, 370 * d, 160 * d, VIOLET, 51)
        glow(canvas, paint, 145 * d, h - 25 * d, 150 * d, CYAN, 26)
    }
}

// Line icons drawn in a 24x24 grid: 0 book, 1 sun, 2 compass, 3 beads, 4 flame, 5 gear
class IconView(c: Context, private val kind: Int, color: Int) : View(c) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.8f
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        this.color = color
    }

    private fun book(): Path = Path().apply {
        moveTo(3f, 5.5f)
        cubicTo(5.5f, 4.5f, 8.5f, 4.5f, 12f, 6.5f)
        cubicTo(15.5f, 4.5f, 18.5f, 4.5f, 21f, 5.5f)
        lineTo(21f, 18.5f)
        cubicTo(18.5f, 17.5f, 15.5f, 17.5f, 12f, 19.5f)
        cubicTo(8.5f, 17.5f, 5.5f, 17.5f, 3f, 18.5f)
        close()
        moveTo(12f, 6.5f)
        lineTo(12f, 19.5f)
    }

    private fun rays(): Path {
        val p = Path()
        val s = floatArrayOf(12f, 2.5f, 12f, 4.5f, 12f, 19.5f, 12f, 21.5f, 4.6f, 4.6f, 6f, 6f, 18f, 18f, 19.4f, 19.4f,
            2.5f, 12f, 4.5f, 12f, 19.5f, 12f, 21.5f, 12f, 4.6f, 19.4f, 6f, 18f, 18f, 6f, 19.4f, 4.6f)
        var i = 0
        while (i < s.size) {
            p.moveTo(s[i], s[i + 1])
            p.lineTo(s[i + 2], s[i + 3])
            i += 4
        }
        return p
    }

    private fun needle(): Path = Path().apply {
        moveTo(15.5f, 8.5f)
        lineTo(13.5f, 13.5f)
        lineTo(8.5f, 15.5f)
        lineTo(10.5f, 10.5f)
        close()
    }

    private fun flame(): Path = Path().apply {
        moveTo(12f, 3f)
        cubicTo(13f, 6f, 16f, 8f, 16f, 12f)
        cubicTo(16f, 15.5f, 14.2f, 17.5f, 12f, 17.5f)
        cubicTo(9.8f, 17.5f, 8f, 15.5f, 8f, 13.5f)
        cubicTo(8f, 11.5f, 9f, 10.5f, 10f, 9.5f)
        cubicTo(10f, 11.5f, 11f, 12.5f, 12f, 12.5f)
        cubicTo(12f, 9.5f, 11f, 6f, 12f, 3f)
        close()
    }

    override fun onDraw(canvas: Canvas) {
        canvas.save()
        canvas.scale(width / 24f, height / 24f)
        when (kind) {
            0 -> canvas.drawPath(book(), paint)
            1 -> {
                canvas.drawCircle(12f, 12f, 4f, paint)
                canvas.drawPath(rays(), paint)
            }
            2 -> {
                canvas.drawCircle(12f, 12f, 9f, paint)
                canvas.drawPath(needle(), paint)
            }
            3 -> {
                val beads = listOf(12f to 4.5f, 18.5f to 8.3f, 18.5f to 15.7f, 12f to 19.5f, 5.5f to 15.7f, 5.5f to 8.3f)
                for ((x, y) in beads) canvas.drawCircle(x, y, 1.8f, paint)
            }
            4 -> canvas.drawPath(flame(), paint)
            else -> {
                canvas.drawCircle(12f, 12f, 3f, paint)
                canvas.drawCircle(12f, 12f, 8f, paint)
            }
        }
        canvas.restore()
    }
}

// Circular progress ring used by the daily wird
class RingView(c: Context, color: Int) : View(c) {
    var progress = 0
        set(v) {
            field = v.coerceIn(0, 100)
            invalidate()
        }
    private val track = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = c.dpf(5f)
        this.color = white(26)
    }
    private val arc = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = c.dpf(5f)
        strokeCap = Paint.Cap.ROUND
        this.color = color
    }

    override fun onDraw(canvas: Canvas) {
        val pad = arc.strokeWidth / 2
        val rect = RectF(pad, pad, width - pad, height - pad)
        canvas.drawArc(rect, 0f, 360f, false, track)
        canvas.drawArc(rect, -90f, 360f * progress / 100f, false, arc)
    }
}

// Compass: ring plus an accent needle that points at the Qibla relative to the phone's top
class CompassView(c: Context) : View(c) {
    var heading = 0f
        set(v) {
            field = v
            invalidate()
        }
    var qibla = 0f
        set(v) {
            field = v
            invalidate()
        }
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)

    override fun onDraw(canvas: Canvas) {
        val cx = width / 2f
        val cy = height / 2f
        val r = minOf(width, height) / 2f * 0.9f
        p.style = Paint.Style.STROKE
        p.strokeWidth = resources.displayMetrics.density * 2
        p.color = MUTED
        canvas.drawCircle(cx, cy, r, p)
        canvas.save()
        canvas.rotate(qibla - heading, cx, cy)
        p.style = Paint.Style.FILL
        p.color = ACCENT
        val path = Path()
        path.moveTo(cx, cy - r * 0.85f)
        path.lineTo(cx - r * 0.12f, cy + r * 0.1f)
        path.lineTo(cx + r * 0.12f, cy + r * 0.1f)
        path.close()
        canvas.drawPath(path, p)
        canvas.restore()
    }
}

// Live backdrop. Before a frame is drawn, the screen is drawn into a small bitmap (1/12 size),
// blurred, and every frosted card fills itself with the matching part of that bitmap.
// Cost is kept low: buffers are reused, capture runs at most about 30 times a second,
// and a card draws with a rounded rect instead of clipping a path.
class Backdrop {
    companion object {
        // true while the screen is being captured: frosted cards skip their own fill then
        var capturing = false
        private const val SCALE = 12
        private const val MIN_GAP_MS = 0L
    }

    var root: View? = null
    private var snap: Bitmap? = null
    private var pixels = IntArray(0)
    private var chans = Array(4) { IntArray(0) }
    private var tmp = IntArray(0)
    private var lastCapture = 0L
    private val loc = IntArray(2)
    private val rootLoc = IntArray(2)

    fun bitmap(): Bitmap? = snap

    fun capture() {
        val r = root ?: return
        val w = r.width
        val h = r.height
        if (w <= 0 || h <= 0) return
        val now = System.currentTimeMillis()
        if (snap != null && now - lastCapture < MIN_GAP_MS) return
        lastCapture = now
        val sw = maxOf(1, w / SCALE)
        val sh = maxOf(1, h / SCALE)
        val n = sw * sh
        val existing = snap
        val bmp: Bitmap = if (existing != null && existing.width == sw && existing.height == sh) existing else {
            val created = Bitmap.createBitmap(sw, sh, Bitmap.Config.ARGB_8888)
            snap = created
            pixels = IntArray(n)
            chans = Array(4) { IntArray(n) }
            tmp = IntArray(n)
            created
        }
        val c = Canvas(bmp)
        c.scale(1f / SCALE, 1f / SCALE)
        capturing = true
        try {
            r.draw(c)
        } finally {
            capturing = false
        }
        bmp.getPixels(pixels, 0, sw, 0, 0, sw, sh)
        blur(pixels, sw, sh)
        bmp.setPixels(pixels, 0, sw, 0, 0, sw, sh)
    }

    // Matrix that maps the small bitmap onto the card's own coordinates
    fun mapFor(v: View, m: Matrix) {
        val r = root ?: return
        v.getLocationInWindow(loc)
        r.getLocationInWindow(rootLoc)
        m.reset()
        m.setScale(SCALE.toFloat(), SCALE.toFloat())
        m.postTranslate(-(loc[0] - rootLoc[0]).toFloat(), -(loc[1] - rootLoc[1]).toFloat())
    }

    private fun blur(px: IntArray, w: Int, h: Int) {
        val n = px.size
        for (i in 0 until n) {
            val c = px[i]
            chans[0][i] = c ushr 24
            chans[1][i] = (c shr 16) and 255
            chans[2][i] = (c shr 8) and 255
            chans[3][i] = c and 255
        }
        for (channel in chans) {
            repeat(2) {
                blur1D(channel, tmp, w, h, 3, true)
                blur1D(tmp, channel, w, h, 3, false)
            }
        }
        for (i in 0 until n) px[i] = (chans[0][i] shl 24) or (chans[1][i] shl 16) or (chans[2][i] shl 8) or chans[3][i]
    }
}

// One-dimensional sliding-window box blur over a line of values (horizontal or vertical)
private fun blur1D(src: IntArray, dst: IntArray, w: Int, h: Int, r: Int, horizontal: Boolean) {
    val lines = if (horizontal) h else w
    val len = if (horizontal) w else h
    val stride = if (horizontal) 1 else w
    val div = 2 * r + 1
    for (line in 0 until lines) {
        val base = if (horizontal) line * w else line
        var sum = 0
        for (i in -r..r) sum += src[base + i.coerceIn(0, len - 1) * stride]
        for (p in 0 until len) {
            dst[base + p * stride] = sum / div
            val add = (p + r + 1).coerceAtMost(len - 1)
            val rem = (p - r).coerceAtLeast(0)
            sum += src[base + add * stride] - src[base + rem * stride]
        }
    }
}


// Frosted glass card: the blurred live backdrop, a translucent tint, a top light and a 1dp edge
class FrostedLayout(c: Context, private val radius: Float, private val backdrop: Backdrop, private val tint: Int = white(15)) : LinearLayout(c) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { isFilterBitmap = true }
    private val rect = RectF()
    private val localMatrix = Matrix()
    private var shader: BitmapShader? = null
    private var shaderSource: Bitmap? = null
    private var highlight: LinearGradient? = null
    private val border = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = c.dpf(1f)
        color = white(26)
    }

    init {
        setWillNotDraw(false)
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        highlight = LinearGradient(0f, 0f, 0f, h.toFloat(), intArrayOf(white(20), white(0)), null, Shader.TileMode.CLAMP)
    }

    // While the backdrop is captured, a card's own content is skipped so it never blurs into its own background
    override fun dispatchDraw(canvas: Canvas) {
        if (Backdrop.capturing) return
        super.dispatchDraw(canvas)
    }

    override fun onDraw(canvas: Canvas) {
        if (Backdrop.capturing) return
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return
        val r = minOf(context.dpf(radius), minOf(w, h) / 2f)
        rect.set(0f, 0f, w, h)
        val src = backdrop.bitmap()
        if (src != null) {
            val s = shader.takeIf { shaderSource === src } ?: BitmapShader(src, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).also {
                shader = it
                shaderSource = src
            }
            backdrop.mapFor(this, localMatrix)
            s.setLocalMatrix(localMatrix)
            paint.shader = s
            canvas.drawRoundRect(rect, r, r, paint)
        }
        paint.shader = null
        paint.color = tint
        canvas.drawRoundRect(rect, r, r, paint)
        paint.shader = highlight
        canvas.drawRoundRect(rect, r, r, paint)
        paint.shader = null
        canvas.drawRoundRect(rect, r, r, border)
    }
}
