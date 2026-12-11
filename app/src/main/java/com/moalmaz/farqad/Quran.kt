package com.moalmaz.farqad

import android.content.Context
import org.json.JSONObject

// Reads the Quran text bundled in assets/quran.json (downloaded during the GitHub build)
object Quran {
    // One ayah: surah number, its number inside the surah, and its Madinah mushaf page
    class Ayah(val surah: Int, val inSurah: Int, val text: String, val page: Int)

    class Surah(val number: Int, val name: String, val english: String, val ayahs: List<String>, val firstPage: Int)

    private const val BISMILLAH_PLAIN = "بسم الله الرحمن الرحيم"
    private var cache: List<Surah>? = null
    private var pages: Map<Int, List<Ayah>> = emptyMap()

    private fun isDiacritic(c: Char): Boolean =
        c.code in 0x064B..0x065F || c.code == 0x0670 || c.code in 0x06D6..0x06ED

    // Letters only: no harakat, and the alef wasla becomes a plain alef
    fun plain(s: String): String {
        val sb = StringBuilder()
        for (c in s) if (!isDiacritic(c)) sb.append(if (c.code == 0x0671) '\u0627' else c)
        return sb.toString()
    }

    // Name for titles: plain letters with single spaces
    fun cleanName(s: String): String = plain(s).replace(Regex("\\s+"), " ").trim()

    // The API puts the basmala inside ayah 1 of every surah except Al-Fatiha.
    // The reader shows it once as a header, so the copy inside the text is removed.
    private fun dropBismillah(text: String): String {
        val target = plain(BISMILLAH_PLAIN)
        var letters = 0
        var idx = 0
        while (idx < text.length && letters < target.length) {
            if (!isDiacritic(text[idx])) letters++
            idx++
        }
        if (letters < target.length) return text
        return if (plain(text.substring(0, idx)) == target) text.substring(idx).trimStart() else text
    }

    private fun parse(ctx: Context) {
        val text = ctx.assets.open("quran.json").bufferedReader().use { it.readText() }
        val arr = JSONObject(text).getJSONObject("data").getJSONArray("surahs")
        val surahs = ArrayList<Surah>()
        val all = ArrayList<Ayah>()
        for (i in 0 until arr.length()) {
            val s = arr.getJSONObject(i)
            val number = s.getInt("number")
            val ay = s.getJSONArray("ayahs")
            val firstIndex = all.size
            val texts = ArrayList<String>()
            for (j in 0 until ay.length()) {
                val o = ay.getJSONObject(j)
                val raw = o.getString("text")
                val t = if (j == 0 && number != 1) dropBismillah(raw) else raw
                texts.add(t)
                all.add(Ayah(number, o.optInt("numberInSurah", j + 1), t, o.optInt("page", 0)))
            }
            val firstPage = all.getOrNull(firstIndex)?.page ?: 1
            surahs.add(Surah(number, s.getString("name"), s.getString("englishName"), texts, firstPage))
        }
        cache = surahs
        pages = all.groupBy { it.page }
    }

    fun load(ctx: Context): List<Surah> {
        if (cache == null) parse(ctx)
        return cache!!
    }

    // Ayahs of one mushaf page, in reading order
    fun pageAyahs(ctx: Context, page: Int): List<Ayah> {
        if (cache == null) parse(ctx)
        return pages[page] ?: emptyList()
    }
}
