package com.moalmaz.farqad

import android.content.Context
import org.json.JSONObject

// Reads the Quran text bundled in assets/quran.json (downloaded during the GitHub build)
object Quran {
    class Surah(val number: Int, val name: String, val english: String, val ayahs: List<String>)

    private var cache: List<Surah>? = null

    fun load(ctx: Context): List<Surah> {
        cache?.let { return it }
        val text = ctx.assets.open("quran.json").bufferedReader().use { it.readText() }
        val arr = JSONObject(text).getJSONObject("data").getJSONArray("surahs")
        val list = (0 until arr.length()).map { i ->
            val s = arr.getJSONObject(i)
            val ay = s.getJSONArray("ayahs")
            Surah(s.getInt("number"), s.getString("name"), s.getString("englishName"), (0 until ay.length()).map { ay.getJSONObject(it).getString("text") })
        }
        cache = list
        return list
    }
}
