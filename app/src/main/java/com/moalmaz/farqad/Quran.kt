package com.moalmaz.farqad

import android.content.Context
import org.json.JSONObject

// Reads the Quran text bundled in assets/quran.json (downloaded during the GitHub build)
object Quran {
    class Surah(val number: Int, val name: String, val english: String, val ayahs: List<String>)

    private const val BISMILLAH_PLAIN = "بسم الله الرحمن الرحيم"
    private var cache: List<Surah>? = null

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

    fun load(ctx: Context): List<Surah> {
        cache?.let { return it }
        val text = ctx.assets.open("quran.json").bufferedReader().use { it.readText() }
        val arr = JSONObject(text).getJSONObject("data").getJSONArray("surahs")
        val list = (0 until arr.length()).map { i ->
            val s = arr.getJSONObject(i)
            val number = s.getInt("number")
            val ay = s.getJSONArray("ayahs")
            val ayahs = (0 until ay.length()).map { j ->
                val t = ay.getJSONObject(j).getString("text")
                if (j == 0 && number != 1) dropBismillah(t) else t
            }
            Surah(number, s.getString("name"), s.getString("englishName"), ayahs)
        }
        cache = list
        return list
    }
}
