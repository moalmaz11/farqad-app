package com.moalmaz.farqad

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.text.style.ReplacementSpan

// Arabic-Indic digits for numbers
fun arabicDigits(n: Int): String = n.toString().map { '\u0660' + (it - '0') }.joinToString("")

// Ayah-end marker: a gold ring with the ayah number inside, like the printed mushaf
class AyahMarker(private val number: Int, private val ring: Int, private val ink: Int) : ReplacementSpan() {
    override fun getSize(paint: Paint, text: CharSequence, start: Int, end: Int, fm: Paint.FontMetricsInt?): Int =
        (paint.textSize * 1.3f).toInt()

    override fun draw(canvas: Canvas, text: CharSequence, start: Int, end: Int, x: Float, top: Int, y: Int, bottom: Int, paint: Paint) {
        val size = paint.textSize * 1.3f
        val cx = x + size / 2f
        val cy = (top + bottom) / 2f
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.style = Paint.Style.STROKE
        p.strokeWidth = size * 0.07f
        p.color = ring
        canvas.drawCircle(cx, cy, size * 0.42f, p)
        p.style = Paint.Style.FILL
        p.color = ink
        p.textSize = paint.textSize * 0.5f
        p.textAlign = Paint.Align.CENTER
        canvas.drawText(arabicDigits(number), cx, cy + p.textSize * 0.36f, p)
    }
}

object Mushaf {
    val RED: Int = Color.parseColor("#B3261E")

    // Page text: ayah-end markers, and the word "الله" in red like the printed Madinah mushaf
    fun text(ayahs: List<Quran.Ayah>, ink: Int, ring: Int): CharSequence {
        val sb = SpannableStringBuilder()
        for (a in ayahs) {
            val start = sb.length
            sb.append(a.text)
            for (m in Regex("\\S+").findAll(a.text)) {
                if (Quran.plain(m.value) == "الله") {
                    sb.setSpan(ForegroundColorSpan(RED), start + m.range.first, start + m.range.last + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                }
            }
            val mark = sb.length
            sb.append(" ")
            sb.setSpan(AyahMarker(a.inSurah, ring, ink), mark, mark + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            sb.append(" ")
        }
        return sb
    }
}
