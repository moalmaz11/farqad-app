package com.moalmaz.farqad

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.text.style.ReplacementSpan

// Arabic-Indic digits for numbers
fun arabicDigits(n: Int): String = n.toString().map { '\u0660' + (it - '0') }.joinToString("")

// Ayah-end marker: a gold ring with the ayah number centered on the text baseline
class AyahMarker(
    private val number: Int,
    private val ring: Int,
    private val ink: Int,
    private val digitTypeface: Typeface? = null
) : ReplacementSpan() {
    private val markerPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val label = arabicDigits(number)

    override fun getSize(paint: Paint, text: CharSequence, start: Int, end: Int, fm: Paint.FontMetricsInt?): Int =
        (paint.textSize * 1.32f).toInt()

    override fun draw(
        canvas: Canvas,
        text: CharSequence,
        start: Int,
        end: Int,
        x: Float,
        top: Int,
        y: Int,
        bottom: Int,
        paint: Paint
    ) {
        val size = paint.textSize * 1.32f
        val cx = x + size / 2f
        // Anchor vertically to baseline metrics so extra lineSpacingMultiplier never shifts the medallion down
        val fm = paint.fontMetrics
        val cy = y + (fm.ascent + fm.descent) / 2f
        val outerR = size * 0.42f

        markerPaint.style = Paint.Style.STROKE
        markerPaint.strokeWidth = maxOf(1.5f, size * 0.065f)
        markerPaint.color = ring
        canvas.drawCircle(cx, cy, outerR, markerPaint)

        markerPaint.style = Paint.Style.FILL
        markerPaint.color = ink
        markerPaint.typeface = digitTypeface ?: paint.typeface
        markerPaint.textAlign = Paint.Align.CENTER
        markerPaint.textSize = paint.textSize * when {
            label.length >= 3 -> 0.36f
            label.length == 2 -> 0.43f
            else -> 0.48f
        }
        val dfm = markerPaint.fontMetrics
        val textY = cy - (dfm.ascent + dfm.descent) / 2f
        canvas.drawText(label, cx, textY, markerPaint)
    }
}

object Mushaf {
    val RED: Int = Color.parseColor("#B3261E")
    val RED_DARK: Int = Color.parseColor("#F87171")
    private val WORD_REGEX = Regex("\\S+")

    // Page text: ayah-end markers, and the word "الله" highlighted like the printed Madinah mushaf
    fun text(
        ayahs: List<Quran.Ayah>,
        ink: Int,
        ring: Int,
        allahColor: Int = RED,
        digitTypeface: Typeface? = null
    ): CharSequence {
        val sb = SpannableStringBuilder()
        for ((idx, a) in ayahs.withIndex()) {
            val start = sb.length
            sb.append(a.text)
            for (m in WORD_REGEX.findAll(a.text)) {
                if (Quran.plain(m.value) == "الله") {
                    sb.setSpan(
                        ForegroundColorSpan(allahColor),
                        start + m.range.first,
                        start + m.range.last + 1,
                        Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
                    )
                }
            }
            // Non-breaking space prevents the ayah marker from wrapping alone onto the next line
            sb.append('\u00A0')
            val mark = sb.length
            sb.append('\uFFFC')
            sb.setSpan(
                AyahMarker(a.inSurah, ring, ink, digitTypeface),
                mark,
                mark + 1,
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
            )
            if (idx < ayahs.lastIndex) sb.append(' ')
        }
        return sb
    }
}
