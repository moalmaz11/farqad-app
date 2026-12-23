package com.moalmaz.farqad

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.view.View
import android.widget.LinearLayout
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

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

fun roundRect(ctx: Context, r: Float, fill: Int, stroke: Int, strokeDp: Float = 1f): GradientDrawable = GradientDrawable().apply {
    setColor(fill)
    cornerRadius = ctx.dpf(r)
    setStroke(maxOf(1, ctx.dpi(strokeDp)), stroke)
}

fun pill(ctx: Context, fill: Int, stroke: Int = white(31)): GradientDrawable = roundRect(ctx, 999f, fill, stroke)

fun circleDrawable(ctx: Context, fill: Int, stroke: Int): GradientDrawable = GradientDrawable().apply {
    shape = GradientDrawable.OVAL
    setColor(fill)
    setStroke(maxOf(1, ctx.dpi(1f)), stroke)
}

// Glass card drawable for lightweight recycled rows (e.g. Quran surah list)
fun glass(ctx: Context, r: Float, fillAlpha: Int = 18, strokeAlpha: Int = 28): LayerDrawable {
    val base = GradientDrawable().apply {
        setColor(white(fillAlpha))
        cornerRadius = ctx.dpf(r)
        setStroke(maxOf(1, ctx.dpi(1f)), white(strokeAlpha))
    }
    val shine = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(white(18), white(0))).apply {
        cornerRadius = ctx.dpf(r)
    }
    return LayerDrawable(arrayOf<Drawable>(base, shine))
}

// Hero border: 1dp gradient edge (135 degrees) around the inner dark glass
fun heroBorder(ctx: Context, r: Float): GradientDrawable =
    GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(white(71), white(10), white(36))).apply {
        cornerRadius = ctx.dpf(r)
    }

fun dotDrawable(ctx: Context, on: Boolean): GradientDrawable = GradientDrawable().apply {
    shape = GradientDrawable.OVAL
    if (on) {
        setColor(ACCENT)
    } else {
        setColor(Color.TRANSPARENT)
        setStroke(maxOf(1, ctx.dpi(1.5f)), ACCENT)
    }
}

private fun makeGlow(cx: Float, cy: Float, r: Float, color: Int, alpha: Int): RadialGradient {
    val solid = Color.argb(alpha, Color.red(color), Color.green(color), Color.blue(color))
    val clear = Color.argb(0, Color.red(color), Color.green(color), Color.blue(color))
    return RadialGradient(cx, cy, r, intArrayOf(solid, clear), floatArrayOf(0f, 1f), Shader.TileMode.CLAMP)
}

// Three soft light blobs behind the screen; shaders are cached per size to avoid per-frame allocations
class AuroraView(c: Context) : View(c) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var g1: RadialGradient? = null
    private var g2: RadialGradient? = null
    private var g3: RadialGradient? = null
    private var c1x = 0f; private var c1y = 0f; private var r1 = 0f
    private var c2x = 0f; private var c2y = 0f; private var r2 = 0f
    private var c3x = 0f; private var c3y = 0f; private var r3 = 0f

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        if (w <= 0 || h <= 0) return
        val d = resources.displayMetrics.density
        c1x = 50f * d; c1y = 60f * d; r1 = 175f * d
        c2x = w.toFloat(); c2y = 370f * d; r2 = 165f * d
        c3x = 145f * d; c3y = h - 25f * d; r3 = 155f * d
        g1 = makeGlow(c1x, c1y, r1, ACCENT, 58)
        g2 = makeGlow(c2x, c2y, r2, VIOLET, 54)
        g3 = makeGlow(c3x, c3y, r3, CYAN, 28)
    }

    override fun onDraw(canvas: Canvas) {
        g1?.let { paint.shader = it; canvas.drawCircle(c1x, c1y, r1, paint) }
        g2?.let { paint.shader = it; canvas.drawCircle(c2x, c2y, r2, paint) }
        g3?.let { paint.shader = it; canvas.drawCircle(c3x, c3y, r3, paint) }
    }
}

// Line icons drawn in a 24x24 grid:
// 0 book, 1 sun, 2 compass, 3 beads, 4 flame, 5 gear, 6 moon, 7 search, 8 pin, 9 refresh
class IconView(c: Context, private val kind: Int, color: Int) : View(c) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.8f
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        this.color = color
    }
    private val iconPath: Path = buildPath()
    private val beads = listOf(12f to 4.5f, 18.5f to 8.3f, 18.5f to 15.7f, 12f to 19.5f, 5.5f to 15.7f, 5.5f to 8.3f)

    fun setTint(color: Int) {
        paint.color = color
        invalidate()
    }

    private fun buildPath(): Path = Path().apply {
        when (kind) {
            0 -> {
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
            1 -> {
                val s = floatArrayOf(
                    12f, 2.5f, 12f, 4.5f, 12f, 19.5f, 12f, 21.5f,
                    4.6f, 4.6f, 6f, 6f, 18f, 18f, 19.4f, 19.4f,
                    2.5f, 12f, 4.5f, 12f, 19.5f, 12f, 21.5f, 12f,
                    4.6f, 19.4f, 6f, 18f, 18f, 6f, 19.4f, 4.6f
                )
                var i = 0
                while (i < s.size) {
                    moveTo(s[i], s[i + 1])
                    lineTo(s[i + 2], s[i + 3])
                    i += 4
                }
            }
            2 -> {
                moveTo(15.5f, 8.5f)
                lineTo(13.5f, 13.5f)
                lineTo(8.5f, 15.5f)
                lineTo(10.5f, 10.5f)
                close()
            }
            4 -> {
                moveTo(12f, 3f)
                cubicTo(13f, 6f, 16f, 8f, 16f, 12f)
                cubicTo(16f, 15.5f, 14.2f, 17.5f, 12f, 17.5f)
                cubicTo(9.8f, 17.5f, 8f, 15.5f, 8f, 13.5f)
                cubicTo(8f, 11.5f, 9f, 10.5f, 10f, 9.5f)
                cubicTo(10f, 11.5f, 11f, 12.5f, 12f, 12.5f)
                cubicTo(12f, 9.5f, 11f, 6f, 12f, 3f)
                close()
            }
            6 -> { // Crescent moon
                moveTo(19f, 14.5f)
                cubicTo(17.5f, 18f, 13.5f, 20f, 9.8f, 18.8f)
                cubicTo(6f, 17.6f, 4f, 13.6f, 5.2f, 9.8f)
                cubicTo(6f, 7.2f, 8f, 5.4f, 10.6f, 4.9f)
                cubicTo(9f, 7.6f, 9.5f, 11.2f, 12f, 13.4f)
                cubicTo(14.1f, 15.2f, 16.8f, 15.5f, 19f, 14.5f)
                close()
            }
            7 -> { // Search
                moveTo(16.2f, 16.2f)
                lineTo(20.5f, 20.5f)
            }
            8 -> { // Location pin
                moveTo(12f, 21f)
                cubicTo(12f, 21f, 18f, 15.2f, 18f, 10.5f)
                cubicTo(18f, 7.2f, 15.3f, 4.5f, 12f, 4.5f)
                cubicTo(8.7f, 4.5f, 6f, 7.2f, 6f, 10.5f)
                cubicTo(6f, 15.2f, 12f, 21f, 12f, 21f)
                close()
            }
            9 -> { // Refresh arrow
                addArc(RectF(5f, 5f, 19f, 19f), -40f, 290f)
                moveTo(15.5f, 4.8f)
                lineTo(18.8f, 8.2f)
                lineTo(14.2f, 9.2f)
            }
            else -> {}
        }
    }

    override fun onDraw(canvas: Canvas) {
        if (width <= 0 || height <= 0) return
        canvas.save()
        canvas.scale(width / 24f, height / 24f)
        when (kind) {
            0, 4, 6, 9 -> canvas.drawPath(iconPath, paint)
            1 -> {
                canvas.drawCircle(12f, 12f, 4f, paint)
                canvas.drawPath(iconPath, paint)
            }
            2 -> {
                canvas.drawCircle(12f, 12f, 9f, paint)
                canvas.drawPath(iconPath, paint)
            }
            3 -> {
                for ((x, y) in beads) canvas.drawCircle(x, y, 1.8f, paint)
            }
            7 -> {
                canvas.drawCircle(11f, 11f, 6.5f, paint)
                canvas.drawPath(iconPath, paint)
            }
            8 -> {
                canvas.drawPath(iconPath, paint)
                canvas.drawCircle(12f, 10.5f, 2.2f, paint)
            }
            else -> {
                canvas.drawCircle(12f, 12f, 3f, paint)
                canvas.drawCircle(12f, 12f, 8f, paint)
            }
        }
        canvas.restore()
    }
}

// Circular progress ring used by the daily wird and tasbih
class RingView(c: Context, color: Int, strokeDp: Float = 5f) : View(c) {
    var progress = 0
        set(v) {
            val clamped = v.coerceIn(0, 100)
            if (field == clamped) return
            field = clamped
            invalidate()
        }
    private val track = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = c.dpf(strokeDp)
        this.color = white(26)
    }
    private val arc = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = c.dpf(strokeDp)
        strokeCap = Paint.Cap.ROUND
        this.color = color
    }
    private val rect = RectF()

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        val pad = arc.strokeWidth / 2f
        rect.set(pad, pad, w - pad, h - pad)
    }

    override fun onDraw(canvas: Canvas) {
        canvas.drawArc(rect, 0f, 360f, false, track)
        canvas.drawArc(rect, -90f, 360f * progress / 100f, false, arc)
    }
}

// Compass with cardinal marks, smoothed heading interpolation, and alignment highlight for Qibla
class CompassView(c: Context) : View(c) {
    var heading = 0f
        set(v) {
            // Smooth wrap-around interpolation to eliminate 359 <-> 0 jumps and sensor jitter
            val delta = ((v - field + 540f) % 360f) - 180f
            if (abs(delta) < 0.25f) return
            field = (field + delta * 0.28f + 360f) % 360f
            invalidate()
        }
    var qibla = 0f
        set(v) {
            field = ((v % 360f) + 360f) % 360f
            invalidate()
        }
    var sensorAvailable = true
        set(v) {
            if (field == v) return
            field = v
            invalidate()
        }

    private val d = resources.displayMetrics.density
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        textSize = 13f * d
        isFakeBoldText = true
    }
    private val needlePath = Path()
    private val kaabaPath = Path()
    private val cardinals = arrayOf("N" to 0f, "E" to 90f, "S" to 180f, "W" to 270f)

    fun setLabelTypeface(tf: android.graphics.Typeface) {
        labelPaint.typeface = tf
        invalidate()
    }

    fun isAligned(): Boolean {
        if (!sensorAvailable) return false
        val rel = abs(((qibla - heading + 540f) % 360f) - 180f)
        return rel <= 6f
    }

    override fun onDraw(canvas: Canvas) {
        val cx = width / 2f
        val cy = height / 2f
        val r = minOf(width, height) / 2f * 0.88f
        if (r <= 0f) return
        val aligned = isAligned()
        val ringColor = if (aligned) ACCENT else white(46)

        // Subtle background fill
        p.style = Paint.Style.FILL
        p.color = if (aligned) Color.argb(38, 94, 234, 212) else white(12)
        canvas.drawCircle(cx, cy, r, p)

        // Outer ring
        p.style = Paint.Style.STROKE
        p.strokeWidth = (if (aligned) 2.5f else 1.8f) * d
        p.color = ringColor
        canvas.drawCircle(cx, cy, r, p)

        // Fixed phone-top indicator triangle
        p.style = Paint.Style.FILL
        p.color = if (aligned) ACCENT else SOFT
        kaabaPath.reset()
        kaabaPath.moveTo(cx, cy - r - 10f * d)
        kaabaPath.lineTo(cx - 5f * d, cy - r - 18f * d)
        kaabaPath.lineTo(cx + 5f * d, cy - r - 18f * d)
        kaabaPath.close()
        canvas.drawPath(kaabaPath, p)

        // Rotating compass dial (north + ticks)
        val effectiveHeading = if (sensorAvailable) heading else 0f
        canvas.save()
        canvas.rotate(-effectiveHeading, cx, cy)
        for (deg in 0 until 360 step 15) {
            val major = deg % 90 == 0
            val medium = deg % 45 == 0
            val inner = r - (if (major) 12f else if (medium) 8f else 5f) * d
            val a = Math.toRadians((deg - 90).toDouble())
            p.style = Paint.Style.STROKE
            p.strokeWidth = (if (major) 2f else 1f) * d
            p.color = if (deg == 0) Color.parseColor("#F87171") else if (major) SOFT else white(45)
            canvas.drawLine(
                cx + (inner * cos(a)).toFloat(),
                cy + (inner * sin(a)).toFloat(),
                cx + (r * cos(a)).toFloat(),
                cy + (r * sin(a)).toFloat(),
                p
            )
        }
        val labelR = r - 24f * d
        for ((lbl, deg) in cardinals) {
            val a = Math.toRadians((deg - 90).toDouble())
            val lx = cx + (labelR * cos(a)).toFloat()
            val ly = cy + (labelR * sin(a)).toFloat() - (labelPaint.fontMetrics.ascent + labelPaint.fontMetrics.descent) / 2f
            labelPaint.color = if (deg == 0f) Color.parseColor("#F87171") else MUTED
            canvas.drawText(lbl, lx, ly, labelPaint)
        }
        canvas.restore()

        // Qibla needle
        canvas.save()
        canvas.rotate(qibla - effectiveHeading, cx, cy)
        p.style = Paint.Style.FILL
        p.color = ACCENT
        needlePath.reset()
        needlePath.moveTo(cx, cy - r * 0.78f)
        needlePath.lineTo(cx - r * 0.11f, cy + r * 0.10f)
        needlePath.lineTo(cx, cy - r * 0.02f)
        needlePath.lineTo(cx + r * 0.11f, cy + r * 0.10f)
        needlePath.close()
        canvas.drawPath(needlePath, p)

        // Small Kaaba diamond at needle tip
        p.color = if (aligned) Color.WHITE else ACCENT
        canvas.drawCircle(cx, cy - r * 0.80f, 5f * d, p)
        canvas.restore()

        // Center pivot
        p.style = Paint.Style.FILL
        p.color = BG
        canvas.drawCircle(cx, cy, 6f * d, p)
        p.style = Paint.Style.STROKE
        p.strokeWidth = 2f * d
        p.color = ACCENT
        canvas.drawCircle(cx, cy, 6f * d, p)
    }
}

// Live backdrop. Before a frame is drawn, the screen is captured into a small bitmap (1/12 size),
// blurred, and every frosted card fills itself with the matching part of that bitmap.
// Throttled to ~20fps and skipped entirely when nothing changed, keeping scrolling smooth and battery low.
class Backdrop {
    companion object {
        var capturing = false
        private const val SCALE = 12
        private const val MIN_GAP_MS = 48L
    }

    var root: View? = null
    private var snap: Bitmap? = null
    private var pixels = IntArray(0)
    private var chans = Array(4) { IntArray(0) }
    private var tmp = IntArray(0)
    private var lastCapture = 0L
    private var dirty = true
    private val loc = IntArray(2)
    private val rootLoc = IntArray(2)

    fun bitmap(): Bitmap? = snap

    fun markDirty() {
        dirty = true
    }

    fun capture() {
        if (capturing) return
        val r = root ?: return
        val w = r.width
        val h = r.height
        if (w <= 0 || h <= 0) return
        val sw = maxOf(1, w / SCALE)
        val sh = maxOf(1, h / SCALE)
        val existing = snap
        val sizeChanged = existing == null || existing.width != sw || existing.height != sh
        val now = System.currentTimeMillis()
        if (!sizeChanged && (!dirty || now - lastCapture < MIN_GAP_MS)) return
        lastCapture = now
        dirty = false
        val n = sw * sh
        val bmp: Bitmap = if (!sizeChanged && existing != null) existing else {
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

// Frosted glass card: blurred live backdrop, translucent tint, subtle top shine, crisp 1dp border
class FrostedLayout(
    c: Context,
    private val radius: Float,
    private val backdrop: Backdrop,
    private val tint: Int = white(15)
) : LinearLayout(c) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { isFilterBitmap = true }
    private val rect = RectF()
    private val localMatrix = Matrix()
    private var shader: BitmapShader? = null
    private var shaderSource: Bitmap? = null
    private var highlight: LinearGradient? = null
    private val border = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = maxOf(1f, c.dpf(1f))
        color = white(26)
    }

    init {
        setWillNotDraw(false)
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        highlight = LinearGradient(0f, 0f, 0f, h.toFloat(), intArrayOf(white(20), white(0)), null, Shader.TileMode.CLAMP)
    }

    override fun dispatchDraw(canvas: Canvas) {
        if (Backdrop.capturing) return
        super.dispatchDraw(canvas)
    }

    override fun onDraw(canvas: Canvas) {
        if (Backdrop.capturing) return
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return
        val half = border.strokeWidth / 2f
        val r = minOf(context.dpf(radius), minOf(w, h) / 2f)
        rect.set(half, half, w - half, h - half)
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
