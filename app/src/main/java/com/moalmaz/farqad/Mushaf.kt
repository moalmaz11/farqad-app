package com.moalmaz.farqad

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.BackgroundColorSpan
import android.text.style.ForegroundColorSpan
import android.text.style.ReplacementSpan

// Arabic-Indic digits for numbers
fun arabicDigits(n: Int): String = n.toString().map { '\u0660' + (it - '0') }.joinToString("")

// Ornate Madinah-style ayah-end marker: scalloped 8-point rosette with double ring and centered Arabic-Indic digits
class AyahMarker(
    private val number: Int,
    private val outerStroke: Int,
    private val fillColor: Int,
    private val ink: Int,
    private val digitTypeface: Typeface? = null
) : ReplacementSpan() {
    private val paintObj = Paint(Paint.ANTI_ALIAS_FLAG)
    private val starPath = Path()
    private val label = arabicDigits(number)

    override fun getSize(paint: Paint, text: CharSequence, start: Int, end: Int, fm: Paint.FontMetricsInt?): Int =
        (paint.textSize * 1.42f).toInt()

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
        val size = paint.textSize * 1.42f
        val cx = x + size / 2f
        val fm = paint.fontMetrics
        val cy = y + (fm.ascent + fm.descent) / 2f
        val r = size * 0.44f
        val stroke = maxOf(1.2f, size * 0.042f)

        // Ornate 8-point rosette (double-contoured Rub el Hizb medallion like the printed mushaf)
        paintObj.strokeJoin = Paint.Join.ROUND
        starPath.reset()
        val steps = 8
        for (i in 0 until steps * 2) {
            val ang = Math.toRadians(i * (180.0 / steps) - 90.0)
            val rad = if (i % 2 == 0) r else r * 0.78f
            val px = cx + (rad * Math.cos(ang)).toFloat()
            val py = cy + (rad * Math.sin(ang)).toFloat()
            if (i == 0) starPath.moveTo(px, py) else starPath.lineTo(px, py)
        }
        starPath.close()
        paintObj.style = Paint.Style.FILL
        paintObj.color = fillColor
        canvas.drawPath(starPath, paintObj)
        paintObj.style = Paint.Style.STROKE
        paintObj.strokeWidth = stroke
        paintObj.color = outerStroke
        canvas.drawPath(starPath, paintObj)

        // Inner circular frame
        val innerR = r * 0.62f
        paintObj.strokeWidth = maxOf(1f, stroke * 0.75f)
        paintObj.color = outerStroke
        canvas.drawCircle(cx, cy, innerR, paintObj)

        // Centered Arabic-Indic ayah digits
        paintObj.style = Paint.Style.FILL
        paintObj.color = ink
        paintObj.typeface = digitTypeface ?: paint.typeface
        paintObj.textAlign = Paint.Align.CENTER
        paintObj.textSize = paint.textSize * when {
            label.length >= 3 -> 0.34f
            label.length == 2 -> 0.42f
            else -> 0.47f
        }
        val dfm = paintObj.fontMetrics
        val textY = cy - (dfm.ascent + dfm.descent) / 2f
        canvas.drawText(label, cx, textY, paintObj)
    }
}

object Mushaf {
    val RED: Int = Color.parseColor("#D6332C")
    val RED_DARK: Int = Color.parseColor("#F87171")
    private val WORD_REGEX = Regex("\\S+")

    // Complete forms of Lafz al-Jalalah (الله) and Rabb (رب) matching the classic red-word Madinah mushaf
    private val RED_WORDS: Set<String> = setOf(
        "الله", "والله", "بالله", "فالله", "تالله", "وتالله", "أبالله", "لله", "ولله", "فلله", "ءالله", "اللهم",
        "رب", "ورب", "برب", "لرب",
        "ربك", "وربك", "بربك", "لربك",
        "ربكم", "وربكم", "بربكم", "لربكم", "فربكم",
        "ربكما",
        "ربنا", "وربنا", "بربنا", "لربنا",
        "ربه", "وربه", "بربه", "لربه",
        "ربها", "لربها",
        "ربهم", "وربهم", "بربهم", "لربهم",
        "ربهما",
        "ربي", "وربي", "بربي", "لربي",
        "ربى", "وربى", "بربى", "لربى"
    )

    // Page text: ornate ayah-end rosettes, red Lafz al-Jalalah / Rabb words, and optional search-hit highlight
    fun text(
        ayahs: List<Quran.Ayah>,
        ink: Int,
        markerStroke: Int,
        markerFill: Int,
        allahColor: Int = RED,
        digitTypeface: Typeface? = null,
        highlightSurah: Int = -1,
        highlightAyah: Int = -1,
        highlightBg: Int = Color.argb(90, 245, 200, 66)
    ): CharSequence {
        val sb = SpannableStringBuilder()
        for ((idx, a) in ayahs.withIndex()) {
            val start = sb.length
            sb.append(a.text)
            val end = sb.length
            if (a.surah == highlightSurah && a.inSurah == highlightAyah) {
                sb.setSpan(BackgroundColorSpan(highlightBg), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
            for (m in WORD_REGEX.findAll(a.text)) {
                if (Quran.plain(m.value) in RED_WORDS) {
                    sb.setSpan(
                        ForegroundColorSpan(allahColor),
                        start + m.range.first,
                        start + m.range.last + 1,
                        Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
                    )
                }
            }
            sb.append('\u00A0')
            val mark = sb.length
            sb.append('\uFFFC')
            sb.setSpan(
                AyahMarker(a.inSurah, markerStroke, markerFill, ink, digitTypeface),
                mark,
                mark + 1,
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
            )
            if (idx < ayahs.lastIndex) sb.append(' ')
        }
        return sb
    }
}
