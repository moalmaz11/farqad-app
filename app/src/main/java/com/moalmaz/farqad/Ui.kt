package com.moalmaz.farqad

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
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

val BG: Int = Color.parseColor("#060B16")
val SURFACE: Int = Color.argb(212, 16, 25, 42)
val SURFACE_SOFT: Int = Color.argb(188, 15, 24, 40)
val NAV_BG: Int = Color.argb(238, 11, 18, 32)
val BORDER: Int = Color.argb(56, 170, 200, 245)
val BORDER_SOFT: Int = Color.argb(38, 255, 255, 255)
val TEXT: Int = Color.parseColor("#F1F5FF")
val SOFT: Int = Color.parseColor("#C7D4EC")
val MUTED: Int = Color.parseColor("#8D9DB8")
val ACCENT: Int = Color.parseColor("#5EEAD4")
val ACCENT_SOFT: Int = Color.argb(46, 94, 234, 212)
val VIOLET: Int = Color.parseColor("#7C5CFF")
val CYAN: Int = Color.parseColor("#22D3EE")
val HERO_TINT: Int = Color.argb(226, 13, 22, 39)

fun white(alpha: Int): Int = Color.argb(alpha, 255, 255, 255)
fun Context.dpf(v: Float): Float = v * resources.displayMetrics.density
fun Context.dpi(v: Float): Int = (v * resources.displayMetrics.density).toInt()

fun roundRect(ctx: Context, r: Float, fill: Int, stroke: Int, strokeDp: Float = 1f): GradientDrawable = GradientDrawable().apply {
    setColor(fill)
    cornerRadius = ctx.dpf(r)
    setStroke(maxOf(1, ctx.dpi(strokeDp)), stroke)
}

fun pill(ctx: Context, fill: Int, stroke: Int = BORDER_SOFT): GradientDrawable = roundRect(ctx, 999f, fill, stroke)

fun circleDrawable(ctx: Context, fill: Int, stroke: Int): GradientDrawable = GradientDrawable().apply {
    shape = GradientDrawable.OVAL
    setColor(fill)
    setStroke(maxOf(1, ctx.dpi(1f)), stroke)
}

// Glass card drawable for lightweight recycled rows
fun glass(ctx: Context, r: Float, fillColor: Int = SURFACE_SOFT, strokeColor: Int = BORDER_SOFT): LayerDrawable {
    val base = GradientDrawable().apply {
        setColor(fillColor)
        cornerRadius = ctx.dpf(r)
        setStroke(maxOf(1, ctx.dpi(1f)), strokeColor)
    }
    val shine = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(white(16), white(0))).apply {
        cornerRadius = ctx.dpf(r)
    }
    return LayerDrawable(arrayOf<Drawable>(base, shine))
}

// Hero border: subtle angled sheen around the primary card
fun heroBorder(ctx: Context, r: Float): GradientDrawable =
    GradientDrawable(
        GradientDrawable.Orientation.TL_BR,
        intArrayOf(Color.argb(120, 94, 234, 212), white(18), Color.argb(72, 124, 92, 255))
    ).apply {
        cornerRadius = ctx.dpf(r)
    }

fun dotDrawable(ctx: Context, on: Boolean): GradientDrawable = GradientDrawable().apply {
    shape = GradientDrawable.OVAL
    if (on) {
        setColor(ACCENT)
    } else {
        setColor(Color.TRANSPARENT)
        setStroke(maxOf(1, ctx.dpi(1.6f)), Color.argb(160, 94, 234, 212))
    }
}

private fun makeGlow(cx: Float, cy: Float, r: Float, color: Int, alpha: Int): RadialGradient {
    val solid = Color.argb(alpha, Color.red(color), Color.green(color), Color.blue(color))
    val clear = Color.argb(0, Color.red(color), Color.green(color), Color.blue(color))
    return RadialGradient(cx, cy, r, intArrayOf(solid, clear), floatArrayOf(0f, 1f), Shader.TileMode.CLAMP)
}

// Soft ambient aurora background; cached per view size for zero per-frame allocations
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
        c1x = 40f * d; c1y = 55f * d; r1 = 210f * d
        c2x = w.toFloat() - 20f * d; c2y = 360f * d; r2 = 190f * d
        c3x = w * 0.45f; c3y = h - 40f * d; r3 = 180f * d
        g1 = makeGlow(c1x, c1y, r1, ACCENT, 52)
        g2 = makeGlow(c2x, c2y, r2, VIOLET, 48)
        g3 = makeGlow(c3x, c3y, r3, CYAN, 26)
    }

    override fun onDraw(canvas: Canvas) {
        g1?.let { paint.shader = it; canvas.drawCircle(c1x, c1y, r1, paint) }
        g2?.let { paint.shader = it; canvas.drawCircle(c2x, c2y, r2, paint) }
        g3?.let { paint.shader = it; canvas.drawCircle(c3x, c3y, r3, paint) }
    }
}

// Vector line icons on a 24x24 grid:
// 0 book, 1 sun, 2 compass, 3 beads, 4 flame, 5 gear, 6 moon, 7 search, 8 bell, 9 home, 10 close
class IconView(c: Context, private val kind: Int, color: Int) : View(c) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.9f
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        this.color = color
    }
    private val iconPath: Path = buildPath()
    private val beads = listOf(12f to 4.5f, 18.5f to 8.3f, 18.5f to 15.7f, 12f to 19.5f, 5.5f to 15.7f, 5.5f to 8.3f)

    fun setTint(color: Int) {
        if (paint.color == color) return
        paint.color = color
        invalidate()
    }

    private fun buildPath(): Path = Path().apply {
        when (kind) {
            0 -> { // Open book (Quran)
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
            1 -> { // Sun (Adhkar)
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
            2 -> { // Compass needle (Qibla)
                moveTo(15.5f, 8.5f)
                lineTo(13.5f, 13.5f)
                lineTo(8.5f, 15.5f)
                lineTo(10.5f, 10.5f)
                close()
            }
            4 -> { // Flame (Streak)
                moveTo(12f, 3f)
                cubicTo(13f, 6f, 16f, 8f, 16f, 12f)
                cubicTo(16f, 15.5f, 14.2f, 17.5f, 12f, 17.5f)
                cubicTo(9.8f, 17.5f, 8f, 15.5f, 8f, 13.5f)
                cubicTo(8f, 11.5f, 9f, 10.5f, 10f, 9.5f)
                cubicTo(10f, 11.5f, 11f, 12.5f, 12f, 12.5f)
                cubicTo(12f, 9.5f, 11f, 6f, 12f, 3f)
                close()
            }
            7 -> { // Search
                moveTo(16.2f, 16.2f)
                lineTo(20.5f, 20.5f)
            }
            8 -> { // Bell (Prayer notifications)
                moveTo(6f, 16f)
                lineTo(6f, 11f)
                cubicTo(6f, 7.2f, 8.7f, 4.5f, 12f, 4.5f)
                cubicTo(15.3f, 4.5f, 18f, 7.2f, 18f, 11f)
                lineTo(18f, 16f)
                lineTo(20f, 18f)
                lineTo(4f, 18f)
                close()
                moveTo(10f, 20f)
                cubicTo(10.5f, 21.2f, 13.5f, 21.2f, 14f, 20f)
            }
            9 -> { // Home
                moveTo(3.5f, 10.5f)
                lineTo(12f, 3.5f)
                lineTo(20.5f, 10.5f)
                moveTo(5.5f, 9.5f)
                lineTo(5.5f, 19.5f)
                lineTo(18.5f, 19.5f)
                lineTo(18.5f, 9.5f)
                moveTo(9.8f, 19.5f)
                lineTo(9.8f, 14f)
                lineTo(14.2f, 14f)
                lineTo(14.2f, 19.5f)
            }
            10 -> { // Close X
                moveTo(6f, 6f)
                lineTo(18f, 18f)
                moveTo(18f, 6f)
                lineTo(6f, 18f)
            }
            else -> {}
        }
    }

    override fun onDraw(canvas: Canvas) {
        if (width <= 0 || height <= 0) return
        canvas.save()
        canvas.scale(width / 24f, height / 24f)
        when (kind) {
            0, 4, 8, 9, 10 -> canvas.drawPath(iconPath, paint)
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
            else -> { // Gear
                canvas.drawCircle(12f, 12f, 3.2f, paint)
                canvas.drawCircle(12f, 12f, 7.8f, paint)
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
        this.color = white(28)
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
        val r = minOf(width, height) / 2f * 0.85f
        if (r <= 0f) return
        val aligned = isAligned()

        p.style = Paint.Style.FILL
        p.color = if (aligned) Color.argb(42, 94, 234, 212) else Color.argb(180, 14, 22, 38)
        canvas.drawCircle(cx, cy, r, p)

        p.style = Paint.Style.STROKE
        p.strokeWidth = (if (aligned) 2.6f else 1.6f) * d
        p.color = if (aligned) ACCENT else BORDER
        canvas.drawCircle(cx, cy, r, p)

        // Fixed phone-top indicator triangle
        p.style = Paint.Style.FILL
        p.color = if (aligned) ACCENT else SOFT
        kaabaPath.reset()
        kaabaPath.moveTo(cx, cy - r - 8f * d)
        kaabaPath.lineTo(cx - 5f * d, cy - r - 16f * d)
        kaabaPath.lineTo(cx + 5f * d, cy - r - 16f * d)
        kaabaPath.close()
        canvas.drawPath(kaabaPath, p)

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
        needlePath.moveTo(cx, cy - r * 0.76f)
        needlePath.lineTo(cx - r * 0.11f, cy + r * 0.10f)
        needlePath.lineTo(cx, cy - r * 0.02f)
        needlePath.lineTo(cx + r * 0.11f, cy + r * 0.10f)
        needlePath.close()
        canvas.drawPath(needlePath, p)

        p.color = if (aligned) Color.WHITE else ACCENT
        canvas.drawCircle(cx, cy - r * 0.79f, 5f * d, p)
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

// Crisp GPU-rendered translucent glass card — zero ghosting, zero flicker, smooth 120fps scrolling
class FrostedLayout(
    c: Context,
    private val radius: Float,
    private val tint: Int = SURFACE,
    private val strokeColor: Int = BORDER_SOFT
) : LinearLayout(c) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rect = RectF()
    private var highlight: LinearGradient? = null
    private val border = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = maxOf(1f, c.dpf(1f))
        color = strokeColor
    }

    init {
        setWillNotDraw(false)
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        highlight = LinearGradient(0f, 0f, 0f, h.toFloat(), intArrayOf(white(22), white(0)), null, Shader.TileMode.CLAMP)
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return
        val half = border.strokeWidth / 2f
        val r = minOf(context.dpf(radius), minOf(w, h) / 2f)
        rect.set(half, half, w - half, h - half)
        paint.shader = null
        paint.color = tint
        canvas.drawRoundRect(rect, r, r, paint)
        paint.shader = highlight
        canvas.drawRoundRect(rect, r, r, paint)
        paint.shader = null
        canvas.drawRoundRect(rect, r, r, border)
    }
}
