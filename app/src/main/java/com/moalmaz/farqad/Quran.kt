package com.moalmaz.farqad

import android.content.Context
import org.json.JSONObject

// Reads the Quran text bundled in assets/quran.json (downloaded during the build)
object Quran {
    // One ayah: surah number, its number inside the surah, Uthmani text, Madinah mushaf page, and juz
    class Ayah(val surah: Int, val inSurah: Int, val text: String, val page: Int, val juz: Int)

    class Surah(
        val number: Int,
        val name: String,
        val displayName: String,
        val english: String,
        val revelationType: String,
        val ayahs: List<String>,
        val firstPage: Int,
        val firstJuz: Int
    ) {
        val searchAr: String = Quran.searchNormalize(displayName)
        val searchEn: String = english.lowercase(java.util.Locale.US)
    }

    private const val BISMILLAH_PLAIN = "بسم الله الرحمن الرحيم"
    private val WHITESPACE = Regex("\\s+")
    @Volatile private var cache: List<Surah>? = null
    @Volatile private var pages: Map<Int, List<Ayah>> = emptyMap()
    @Volatile var loadFailed: Boolean = false
        private set

    private fun isDiacritic(c: Char): Boolean {
        val code = c.code
        return code in 0x064B..0x065F || code == 0x0670 || code in 0x06D6..0x06ED
    }

    // Letters only: no harakat, no BOM, no tatweel, and alef wasla becomes a plain alef
    fun plain(s: String): String {
        val sb = StringBuilder(s.length)
        for (c in s) {
            if (c == '\uFEFF' || c == '\u0640' || isDiacritic(c)) continue
            sb.append(if (c.code == 0x0671) '\u0627' else c)
        }
        return sb.toString()
    }

    // Normalized Arabic text for forgiving search (ignores hamza variants, ta marbuta, and harakat)
    fun searchNormalize(s: String): String {
        val p = plain(s)
        val sb = StringBuilder(p.length)
        for (c in p) {
            sb.append(
                when (c) {
                    'أ', 'إ', 'آ', 'ٱ' -> 'ا'
                    'ة' -> 'ه'
                    'ى' -> 'ي'
                    else -> c
                }
            )
        }
        return sb.toString().replace(WHITESPACE, " ").trim()
    }

    // Clean surah name for headers and lists: keeps alef madda (آ), removes tatweel and harakat
    fun cleanName(s: String): String {
        val preserved = s
            .replace("\uFEFF", "")
            .replace("\u0627\u0653", "\u0622") // alef + combining maddah -> آ
            .replace("\u0640", "") // tatweel
        val cleaned = plain(preserved).replace(WHITESPACE, " ").trim()
        return when (cleaned) {
            "سورة سبإ" -> "سورة سبأ"
            "سورة النبإ" -> "سورة النبأ"
            else -> cleaned
        }
    }

    // The API prepends the basmala to ayah 1 of every surah except Al-Fatiha and At-Tawbah.
    // The reader displays it once as a header, so strip the copy inside ayah 1 including any trailing harakat.
    private fun dropBismillah(text: String): String {
        val clean = text.removePrefix("\uFEFF")
        val target = plain(BISMILLAH_PLAIN)
        var letters = 0
        var idx = 0
        while (idx < clean.length && letters < target.length) {
            if (!isDiacritic(clean[idx]) && clean[idx] != '\u0640') letters++
            idx++
        }
        if (letters < target.length) return clean
        if (plain(clean.substring(0, idx)) != target) return clean
        // Consume diacritics attached to the final letter of الرَّحِيمِ (prevents a dangling kasra)
        while (idx < clean.length && isDiacritic(clean[idx])) idx++
        return clean.substring(idx).trimStart()
    }

    @Synchronized
    private fun ensureLoaded(ctx: Context) {
        if (cache != null) return
        try {
            val text = ctx.assets.open("quran.json").bufferedReader().use { it.readText() }
            val arr = JSONObject(text).getJSONObject("data").getJSONArray("surahs")
            val surahs = ArrayList<Surah>(arr.length())
            val all = ArrayList<Ayah>(6236)
            for (i in 0 until arr.length()) {
                val s = arr.getJSONObject(i)
                val number = s.getInt("number")
                val rawName = s.getString("name")
                val ay = s.getJSONArray("ayahs")
                val firstIndex = all.size
                val texts = ArrayList<String>(ay.length())
                for (j in 0 until ay.length()) {
                    val o = ay.getJSONObject(j)
                    val raw = o.getString("text").removePrefix("\uFEFF")
                    val t = if (j == 0 && number != 1 && number != 9) dropBismillah(raw) else raw
                    texts.add(t)
                    all.add(
                        Ayah(
                            number,
                            o.optInt("numberInSurah", j + 1),
                            t,
                            o.optInt("page", 1),
                            o.optInt("juz", 1)
                        )
                    )
                }
                val firstAyah = all.getOrNull(firstIndex)
                surahs.add(
                    Surah(
                        number = number,
                        name = rawName,
                        displayName = cleanName(rawName),
                        english = s.optString("englishName", ""),
                        revelationType = s.optString("revelationType", ""),
                        ayahs = texts,
                        firstPage = firstAyah?.page ?: 1,
                        firstJuz = firstAyah?.juz ?: 1
                    )
                )
            }
            cache = surahs
            pages = all.groupBy { it.page }
            loadFailed = false
        } catch (e: Exception) {
            cache = emptyList()
            pages = emptyMap()
            loadFailed = true
        }
    }

    fun load(ctx: Context): List<Surah> {
        ensureLoaded(ctx)
        return cache.orEmpty()
    }

    // Ayahs of one mushaf page, in reading order
    fun pageAyahs(ctx: Context, page: Int): List<Ayah> {
        ensureLoaded(ctx)
        return pages[page].orEmpty()
    }

    fun pageJuz(ctx: Context, page: Int): Int =
        pageAyahs(ctx, page).firstOrNull()?.juz ?: 1

    fun pageSurahName(ctx: Context, page: Int): String {
        val first = pageAyahs(ctx, page).firstOrNull() ?: return ""
        return load(ctx).getOrNull(first.surah - 1)?.displayName ?: ""
    }

    fun search(ctx: Context, query: String): List<Surah> {
        val all = load(ctx)
        val q = query.trim()
        if (q.isEmpty()) return all
        val num = q.toIntOrNull()
        val qAr = searchNormalize(q)
        val qEn = q.lowercase(java.util.Locale.US)
        return all.filter { s ->
            (num != null && s.number == num) ||
                (qAr.isNotEmpty() && s.searchAr.contains(qAr)) ||
                s.searchEn.contains(qEn)
        }
    }
}
