package com.moalmaz.farqad

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.drawable.GradientDrawable
import android.view.View
import android.widget.LinearLayout
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

// Dual cohesive palette:
// - Light (default): Warm Parchment & Espresso + Deep Emerald (matches the ف icon & cream Mushaf)
// - Dark: Serene Deep Emerald & Antique Gold (zero neon cyan/violet)
class Palette(
    val isDark: Boolean,
    val bg: Int,
    val bgEdge: Int,
    val surface: Int,
    val surfaceSoft: Int,
    val navBg: Int,
    val border: Int,
    val borderStrong: Int,
    val text: Int,
    val soft: Int,
    val muted: Int,
    val accent: Int,
    val accentSoft: Int,
    val accentText: Int,
    val gold: Int,
    val goldSoft: Int,
    val track: Int,
    val watermark: Int,
    val paper: Int,
    val paperInk: Int,
    val paperBanner: Int,
    val paperStroke: Int,
    val paperFill: Int,
    val paperRed: Int,
    val paperHighlight: Int
)

val LIGHT_PALETTE = Palette(
    isDark = false,
    bg = Color.parseColor("#FAF5EA"),
    bgEdge = Color.parseColor("#F1E8D5"),
    surface = Color.parseColor("#FFFDF7"),
    surfaceSoft = Color.parseColor("#F2EADD"),
    navBg = Color.parseColor("#FFFDF8"),
    border = Color.parseColor("#E6DAC4"),
    borderStrong = Color.parseColor("#C9B48F"),
    text = Color.parseColor("#231A11"),
    soft = Color.parseColor("#57493A"),
    muted = Color.parseColor("#867661"),
    accent = Color.parseColor("#1F5B48"),
    accentSoft = Color.parseColor("#E3EFEA"),
    accentText = Color.parseColor("#FFFFFF"),
    gold = Color.parseColor("#A68142"),
    goldSoft = Color.parseColor("#F4EAD3"),
    track = Color.parseColor("#E7DDCA"),
    watermark = Color.argb(26, 140, 115, 72),
    paper = Color.parseColor("#FFFDF4"),
    paperInk = Color.parseColor("#15120E"),
    paperBanner = Color.parseColor("#F3ECDA"),
    paperStroke = Color.parseColor("#5D4F35"),
    paperFill = Color.parseColor("#EFE7D3"),
    paperRed = Color.parseColor("#D6332C"),
    paperHighlight = Color.argb(95, 245, 200, 66)
)

val DARK_PALETTE = Palette(
    isDark = true,
    bg = Color.parseColor("#0D1C18"),
    bgEdge = Color.parseColor("#091411"),
    surface = Color.parseColor("#152822"),
    surfaceSoft = Color.parseColor("#1D342C"),
    navBg = Color.parseColor("#13251F"),
    border = Color.parseColor("#28433A"),
    borderStrong = Color.parseColor("#5A6F50"),
    text = Color.parseColor("#F7F2E6"),
    soft = Color.parseColor("#C7D3CA"),
    muted = Color.parseColor("#8BA197"),
    accent = Color.parseColor("#D4AF5A"),
    accentSoft = Color.parseColor("#243A31"),
    accentText = Color.parseColor("#0D1C18"),
    gold = Color.parseColor("#D4AF5A"),
    goldSoft = Color.parseColor("#2B281B"),
    track = Color.parseColor("#253D35"),
    watermark = Color.argb(22, 212, 175, 90),
    paper = Color.parseColor("#0F1E1A"),
    paperInk = Color.parseColor("#F1EBDC"),
    paperBanner = Color.parseColor("#193029"),
    paperStroke = Color.parseColor("#C9A554"),
    paperFill = Color.parseColor("#1A312A"),
    paperRed = Color.parseColor("#F08070"),
    paperHighlight = Color.argb(80, 212, 175, 90)
)

@Volatile var Theme: Palette = LIGHT_PALETTE

fun Context.dpf(v: Float): Float = v * resources.displayMetrics.density
fun Context.dpi(v: Float): Int = (v * resources.displayMetrics.density).toInt()

fun roundRect(ctx: Context, r: Float, fill: Int, stroke: Int = Color.TRANSPARENT, strokeDp: Float = 1f): GradientDrawable =
    GradientDrawable().apply {
        setColor(fill)
        cornerRadius = ctx.dpf(r)
        if (stroke != Color.TRANSPARENT) setStroke(maxOf(1, ctx.dpi(strokeDp)), stroke)
    }

fun pill(ctx: Context, fill: Int, stroke: Int = Color.TRANSPARENT, strokeDp: Float = 1f): GradientDrawable =
    roundRect(ctx, 999f, fill, stroke, strokeDp)

fun circleDrawable(ctx: Context, fill: Int, stroke: Int = Color.TRANSPARENT, strokeDp: Float = 1f): GradientDrawable =
    GradientDrawable().apply {
        shape = GradientDrawable.OVAL
        setColor(fill)
        if (stroke != Color.TRANSPARENT) setStroke(maxOf(1, ctx.dpi(strokeDp)), stroke)
    }

fun dotDrawable(ctx: Context, on: Boolean): GradientDrawable = GradientDrawable().apply {
    shape = GradientDrawable.OVAL
    if (on) {
        setColor(Theme.accent)
    } else {
        setColor(Color.TRANSPARENT)
        setStroke(maxOf(1, ctx.dpi(1.5f)), Theme.borderStrong)
    }
}

// Gentle warm parchment (or deep emerald) gradient background with faint top geometric accent
class PatternBackdropView(c: Context) : View(c) {
    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = c.dpf(1f)
    }
    private val starPath = Path()

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        if (w <= 0 || h <= 0) return
        bgPaint.shader = LinearGradient(
            0f, 0f, 0f, h.toFloat(),
            intArrayOf(Theme.bg, Theme.bgEdge),
            null,
            Shader.TileMode.CLAMP
        )
    }

    override fun onDraw(canvas: Canvas) {
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)
        linePaint.color = Theme.watermark
        // Subtle 8-point rosette watermark near top corner
        val d = resources.displayMetrics.density
        drawRosette(canvas, width * 0.12f, 68f * d, 78f * d)
        drawRosette(canvas, width * 0.92f, height * 0.72f, 92f * d)
    }

    private fun drawRosette(canvas: Canvas, cx: Float, cy: Float, r: Float) {
        val sq = r * 0.72f
        canvas.drawRect(cx - sq, cy - sq, cx + sq, cy + sq, linePaint)
        canvas.save()
        canvas.rotate(45f, cx, cy)
        canvas.drawRect(cx - sq, cy - sq, cx + sq, cy + sq, linePaint)
        canvas.restore()
        canvas.drawCircle(cx, cy, r * 0.48f, linePaint)
        starPath.reset()
        for (i in 0 until 16) {
            val ang = Math.toRadians(i * 22.5 - 90.0)
            val rad = if (i % 2 == 0) r else r * 0.80f
            val px = cx + (rad * cos(ang)).toFloat()
            val py = cy + (rad * sin(ang)).toFloat()
            if (i == 0) starPath.moveTo(px, py) else starPath.lineTo(px, py)
        }
        starPath.close()
        canvas.drawPath(starPath, linePaint)
    }
}

// Delicate Islamic pointed arch watermark inside the Hero prayer card
class HeroArchView(c: Context) : View(c) {
    private val d = resources.displayMetrics.density
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.1f * d
    }
    private val arch = Path()

    override fun onDraw(canvas: Canvas) {
        if (width <= 0 || height <= 0) return
        paint.color = Theme.watermark
        val w = width.toFloat()
        val h = height.toFloat()
        val aw = minOf(w * 0.34f, 118f * d)
        val ah = h * 0.78f
        val left = if (layoutDirection == LAYOUT_DIRECTION_RTL) 14f * d else w - aw - 14f * d
        val right = left + aw
        val mid = (left + right) / 2f
        val bottom = h - 4f * d
        val springY = bottom - ah * 0.56f
        val topY = bottom - ah

        arch.reset()
        arch.moveTo(left, bottom)
        arch.lineTo(left, springY)
        arch.cubicTo(left, topY + ah * 0.18f, mid - aw * 0.22f, topY + ah * 0.08f, mid, topY)
        arch.cubicTo(mid + aw * 0.22f, topY + ah * 0.08f, right, topY + ah * 0.18f, right, springY)
        arch.lineTo(right, bottom)
        canvas.drawPath(arch, paint)

        // Subtle inner arch
        val inset = 8f * d
        arch.reset()
        arch.moveTo(left + inset, bottom)
        arch.lineTo(left + inset, springY + inset * 0.5f)
        arch.cubicTo(
            left + inset, topY + ah * 0.22f,
            mid - (aw - inset * 2) * 0.22f, topY + ah * 0.14f,
            mid, topY + inset * 1.2f
        )
        arch.cubicTo(
            mid + (aw - inset * 2) * 0.22f, topY + ah * 0.14f,
            right - inset, topY + ah * 0.22f,
            right - inset, springY + inset * 0.5f
        )
        arch.lineTo(right - inset, bottom)
        canvas.drawPath(arch, paint)

        // Small hanging 8-point star inside the arch
        val scy = topY + ah * 0.36f
        val sr = aw * 0.14f
        canvas.drawLine(mid, topY + inset * 1.2f, mid, scy - sr, paint)
        canvas.drawRect(mid - sr * 0.7f, scy - sr * 0.7f, mid + sr * 0.7f, scy + sr * 0.7f, paint)
        canvas.save()
        canvas.rotate(45f, mid, scy)
        canvas.drawRect(mid - sr * 0.7f, scy - sr * 0.7f, mid + sr * 0.7f, scy + sr * 0.7f, paint)
        canvas.restore()
    }
}

// Ornate 8-point bronze/gold rosette emblem framing the ف / F monogram
class RosetteEmblemView(c: Context) : View(c) {
    private val d = resources.displayMetrics.density
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.2f * d
        strokeJoin = Paint.Join.ROUND
    }
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val star = Path()

    override fun onDraw(canvas: Canvas) {
        val cx = width / 2f
        val cy = height / 2f
        val r = minOf(width, height) / 2f - 2f * d
        if (r <= 0f) return
        star.reset()
        for (i in 0 until 16) {
            val ang = Math.toRadians(i * 22.5 - 90.0)
            val rad = if (i % 2 == 0) r else r * 0.80f
            val px = cx + (rad * cos(ang)).toFloat()
            val py = cy + (rad * sin(ang)).toFloat()
            if (i == 0) star.moveTo(px, py) else star.lineTo(px, py)
        }
        star.close()
        fill.color = Theme.surface
        canvas.drawPath(star, fill)
        stroke.color = Theme.gold
        canvas.drawPath(star, stroke)
        canvas.drawCircle(cx, cy, r * 0.68f, stroke)
    }
}

// Clean vector line icons on a 24x24 grid:
// 0 book, 1 sun, 2 compass, 3 beads, 4 flame, 5 gear, 6 moon, 7 search, 8 bell, 9 home, 10 close, 11 sparkles, 12 pin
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
        if (paint.color == color) return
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
                while (i < s.size) { moveTo(s[i], s[i + 1]); lineTo(s[i + 2], s[i + 3]); i += 4 }
            }
            2 -> {
                moveTo(15.5f, 8.5f); lineTo(13.5f, 13.5f); lineTo(8.5f, 15.5f); lineTo(10.5f, 10.5f); close()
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
            6 -> {
                moveTo(18.8f, 14.2f)
                cubicTo(17.3f, 17.8f, 13.2f, 19.7f, 9.6f, 18.4f)
                cubicTo(5.9f, 17.1f, 4f, 13f, 5.3f, 9.4f)
                cubicTo(6.1f, 7f, 8.1f, 5.2f, 10.6f, 4.7f)
                cubicTo(8.9f, 7.5f, 9.5f, 11f, 12f, 13.2f)
                cubicTo(14f, 15f, 16.7f, 15.2f, 18.8f, 14.2f)
                close()
            }
            7 -> { moveTo(16.2f, 16.2f); lineTo(20.5f, 20.5f) }
            8 -> {
                moveTo(6f, 16f); lineTo(6f, 11f)
                cubicTo(6f, 7.2f, 8.7f, 4.5f, 12f, 4.5f)
                cubicTo(15.3f, 4.5f, 18f, 7.2f, 18f, 11f)
                lineTo(18f, 16f); lineTo(20f, 18f); lineTo(4f, 18f); close()
                moveTo(10f, 20f); cubicTo(10.5f, 21.2f, 13.5f, 21.2f, 14f, 20f)
            }
            9 -> {
                moveTo(3.5f, 10.5f); lineTo(12f, 3.5f); lineTo(20.5f, 10.5f)
                moveTo(5.5f, 9.5f); lineTo(5.5f, 19.5f); lineTo(18.5f, 19.5f); lineTo(18.5f, 9.5f)
                moveTo(9.8f, 19.5f); lineTo(9.8f, 14f); lineTo(14.2f, 14f); lineTo(14.2f, 19.5f)
            }
            10 -> { moveTo(6f, 6f); lineTo(18f, 18f); moveTo(18f, 6f); lineTo(6f, 18f) }
            11 -> {
                // 4-point star (sparkle) for Azkar
                moveTo(12f, 3.5f); lineTo(13.8f, 10.2f); lineTo(20.5f, 12f); lineTo(13.8f, 13.8f)
                lineTo(12f, 20.5f); lineTo(10.2f, 13.8f); lineTo(3.5f, 12f); lineTo(10.2f, 10.2f); close()
            }
            12 -> {
                moveTo(12f, 21f)
                cubicTo(12f, 21f, 18f, 15.2f, 18f, 10.5f)
                cubicTo(18f, 7.2f, 15.3f, 4.5f, 12f, 4.5f)
                cubicTo(8.7f, 4.5f, 6f, 7.2f, 6f, 10.5f)
                cubicTo(6f, 15.2f, 12f, 21f, 12f, 21f)
                close()
            }
            else -> {}
        }
    }

    override fun onDraw(canvas: Canvas) {
        if (width <= 0 || height <= 0) return
        canvas.save()
        canvas.scale(width / 24f, height / 24f)
        when (kind) {
            0, 4, 6, 8, 9, 10, 11 -> canvas.drawPath(iconPath, paint)
            1 -> { canvas.drawCircle(12f, 12f, 4f, paint); canvas.drawPath(iconPath, paint) }
            2 -> { canvas.drawCircle(12f, 12f, 9f, paint); canvas.drawPath(iconPath, paint) }
            3 -> { for ((x, y) in beads) canvas.drawCircle(x, y, 1.8f, paint) }
            7 -> { canvas.drawCircle(11f, 11f, 6.5f, paint); canvas.drawPath(iconPath, paint) }
            12 -> { canvas.drawPath(iconPath, paint); canvas.drawCircle(12f, 10.5f, 2.2f, paint) }
            else -> {
                canvas.drawCircle(12f, 12f, 3.2f, paint)
                canvas.drawCircle(12f, 12f, 7.8f, paint)
            }
        }
        canvas.restore()
    }
}

// Circular progress ring used by daily wird and tasbih
class RingView(c: Context, color: Int, strokeDp: Float = 4.5f) : View(c) {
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
        this.color = Theme.track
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

// Editorial compass matching the Warm Parchment / Deep Emerald palette
class CompassView(c: Context) : View(c) {
    var heading = 0f
        set(v) {
            val delta = ((v - field + 540f) % 360f) - 180f
            if (abs(delta) < 0.25f) return
            field = (field + delta * 0.28f + 360f) % 360f
            invalidate()
        }
    var qibla = 0f
        set(v) { field = ((v % 360f) + 360f) % 360f; invalidate() }
    var sensorAvailable = true
        set(v) { if (field == v) return; field = v; invalidate() }

    private val d = resources.displayMetrics.density
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        textSize = 13f * d
        isFakeBoldText = true
    }
    private val needlePath = Path()
    private val markerPath = Path()
    private val cardinals = arrayOf("N" to 0f, "E" to 90f, "S" to 180f, "W" to 270f)

    fun setLabelTypeface(tf: android.graphics.Typeface) {
        labelPaint.typeface = tf; invalidate()
    }

    fun isAligned(): Boolean {
        if (!sensorAvailable) return false
        return abs(((qibla - heading + 540f) % 360f) - 180f) <= 6f
    }

    override fun onDraw(canvas: Canvas) {
        val cx = width / 2f
        val cy = height / 2f
        val r = minOf(width, height) / 2f * 0.85f
        if (r <= 0f) return
        val aligned = isAligned()

        p.style = Paint.Style.FILL
        p.color = if (aligned) Theme.accentSoft else Theme.surface
        canvas.drawCircle(cx, cy, r, p)

        p.style = Paint.Style.STROKE
        p.strokeWidth = (if (aligned) 2.5f else 1.5f) * d
        p.color = if (aligned) Theme.accent else Theme.borderStrong
        canvas.drawCircle(cx, cy, r, p)

        // Fixed top phone indicator
        p.style = Paint.Style.FILL
        p.color = if (aligned) Theme.accent else Theme.gold
        markerPath.reset()
        markerPath.moveTo(cx, cy - r - 7f * d)
        markerPath.lineTo(cx - 5f * d, cy - r - 15f * d)
        markerPath.lineTo(cx + 5f * d, cy - r - 15f * d)
        markerPath.close()
        canvas.drawPath(markerPath, p)

        val effectiveHeading = if (sensorAvailable) heading else 0f
        canvas.save()
        canvas.rotate(-effectiveHeading, cx, cy)
        for (deg in 0 until 360 step 15) {
            val major = deg % 90 == 0
            val medium = deg % 45 == 0
            val inner = r - (if (major) 12f else if (medium) 8f else 5f) * d
            val a = Math.toRadians((deg - 90).toDouble())
            p.style = Paint.Style.STROKE
            p.strokeWidth = (if (major) 1.8f else 1f) * d
            p.color = if (deg == 0) Color.parseColor("#C63A32") else if (major) Theme.soft else Theme.border
            canvas.drawLine(
                cx + (inner * cos(a)).toFloat(), cy + (inner * sin(a)).toFloat(),
                cx + (r * cos(a)).toFloat(), cy + (r * sin(a)).toFloat(), p
            )
        }
        val labelR = r - 24f * d
        for ((lbl, deg) in cardinals) {
            val a = Math.toRadians((deg - 90).toDouble())
            val lx = cx + (labelR * cos(a)).toFloat()
            val ly = cy + (labelR * sin(a)).toFloat() - (labelPaint.fontMetrics.ascent + labelPaint.fontMetrics.descent) / 2f
            labelPaint.color = if (deg == 0f) Color.parseColor("#C63A32") else Theme.muted
            canvas.drawText(lbl, lx, ly, labelPaint)
        }
        canvas.restore()

        // Qibla needle
        canvas.save()
        canvas.rotate(qibla - effectiveHeading, cx, cy)
        p.style = Paint.Style.FILL
        p.color = Theme.accent
        needlePath.reset()
        needlePath.moveTo(cx, cy - r * 0.76f)
        needlePath.lineTo(cx - r * 0.11f, cy + r * 0.10f)
        needlePath.lineTo(cx, cy - r * 0.02f)
        needlePath.lineTo(cx + r * 0.11f, cy + r * 0.10f)
        needlePath.close()
        canvas.drawPath(needlePath, p)
        p.color = Theme.gold
        canvas.drawCircle(cx, cy - r * 0.79f, 4.8f * d, p)
        canvas.restore()

        p.style = Paint.Style.FILL
        p.color = Theme.surface
        canvas.drawCircle(cx, cy, 5.5f * d, p)
        p.style = Paint.Style.STROKE
        p.strokeWidth = 2f * d
        p.color = Theme.gold
        canvas.drawCircle(cx, cy, 5.5f * d, p)
    }
}

// Clean elevated editorial card with rounded corners and delicate hairline border
class CardLayout(
    c: Context,
    private val radius: Float = 20f,
    private val fillColor: Int = Theme.surface,
    private val strokeColor: Int = Theme.border,
    elevated: Boolean = !Theme.isDark
) : LinearLayout(c) {
    private val bg = roundRect(c, radius, fillColor, strokeColor, 1f)

    init {
        background = bg
        if (elevated) {
            elevation = c.dpf(1.5f)
        }
    }
}
