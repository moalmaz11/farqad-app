package com.moalmaz.farqad

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.location.Location
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.text.Layout
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.TextView
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private const val WIRD_TARGET = 50
private val MATCH = ViewGroup.LayoutParams.MATCH_PARENT
private val WRAP = ViewGroup.LayoutParams.WRAP_CONTENT
private val READ_TEXT = android.graphics.Color.parseColor("#E9E4D6")
private val READ_TINT = android.graphics.Color.argb(120, 10, 16, 28)
private val PAPER = android.graphics.Color.parseColor("#FBF5E6")
private val PAPER_INK = android.graphics.Color.parseColor("#2A1F12")
private val PAPER_BANNER = android.graphics.Color.parseColor("#F3E6C4")
private val GOLD = android.graphics.Color.parseColor("#B8860B")
private const val MUSHAF_PAGES = 604
private const val BISMILLAH = "بِسْمِ اللَّهِ الرَّحْمَٰنِ الرَّحِيمِ"

class MainActivity : Activity(), SensorEventListener {
    private val prefs by lazy { getSharedPreferences("farqad", Context.MODE_PRIVATE) }
    private val sensors by lazy { getSystemService(SENSOR_SERVICE) as SensorManager }
    private val handler = Handler(Looper.getMainLooper())
    private val backdrop = Backdrop()
    private val fontRegular by lazy { Typeface.createFromAsset(assets, "fonts/Cairo-Regular.ttf") }
    private val fontBold by lazy { Typeface.createFromAsset(assets, "fonts/Cairo-Bold.ttf") }
    private val fontLight by lazy { Typeface.createFromAsset(assets, "fonts/Cairo-Light.ttf") }
    private val df = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    private val prayerKeys = listOf("fajr", "dhuhr", "asr", "maghrib", "isha")
    private val rowKeys = listOf("fajr", "sunrise", "dhuhr", "asr", "maghrib", "isha")
    private val azkarKeys = listOf("morning", "evening", "sleep")
    private val prayerDots = mutableMapOf<String, View>()
    private val azkarDots = mutableMapOf<String, View>()
    private val timeViews = mutableMapOf<String, TextView>()
    private val screens = mutableListOf<View>()
    private val navTabs = mutableListOf<TextView>()
    private var times: Map<String, Int> = emptyMap()
    private var timesDay = ""
    private var lat = 30.0444
    private var lng = 31.2357
    private var usingFallback = true
    private var azkarEvening = false
    private lateinit var nextName: TextView
    private lateinit var countdown: TextView
    private lateinit var locText: TextView
    private lateinit var streakText: TextView
    private lateinit var wirdPct: TextView
    private lateinit var wirdRing: RingView
    private lateinit var azkarBox: LinearLayout
    private lateinit var compass: CompassView
    private lateinit var qiblaText: TextView
    private lateinit var tasbihText: TextView
    private lateinit var readerBody: LinearLayout
    private lateinit var readerTitle: TextView
    private var readerSurah: Quran.Surah? = null
    private var readerSize = 22f
    private var currentScreen = 0
    private var readerPage = 1
    private lateinit var pageBox: LinearLayout
    private lateinit var pageNum: TextView
    private lateinit var readerScroll: ScrollView
    private lateinit var continueBox: LinearLayout
    private var readerIndex = -1

    private val ticker = object : Runnable {
        override fun run() {
            if (today() != timesDay) {
                computeTimes()
                refreshAll()
            }
            updateCountdown()
            handler.postDelayed(this, 1000)
        }
    }

    override fun attachBaseContext(base: Context) {
        val lang = base.getSharedPreferences("farqad", Context.MODE_PRIVATE).getString("lang", "ar") ?: "ar"
        val locale = Locale(lang)
        Locale.setDefault(locale)
        val config = Configuration(base.resources.configuration)
        config.setLocale(locale)
        super.attachBaseContext(base.createConfigurationContext(config))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = BG
        window.navigationBarColor = BG
        setContentView(buildRoot())
        if (hasLocationPermission()) computeTimes()
        else requestPermissions(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION), 1)
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        computeTimes()
    }

    override fun onResume() {
        super.onResume()
        sensors.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)?.let {
            sensors.registerListener(this, it, SensorManager.SENSOR_DELAY_UI)
        }
        handler.post(ticker)
        refreshAll()
    }

    override fun onPause() {
        super.onPause()
        sensors.unregisterListener(this)
        handler.removeCallbacks(ticker)
    }

    override fun onSensorChanged(event: SensorEvent?) {
        val e = event ?: return
        val r = FloatArray(9)
        val o = FloatArray(3)
        SensorManager.getRotationMatrixFromVector(r, e.values)
        SensorManager.getOrientation(r, o)
        compass.heading = ((Math.toDegrees(o[0].toDouble()).toFloat()) + 360f) % 360f
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}

    // ---------- Layout ----------

    private fun buildRoot(): View {
        val root = FrameLayout(this).apply { setBackgroundColor(BG) }
        backdrop.root = root
        root.viewTreeObserver.addOnPreDrawListener {
            backdrop.capture()
            true
        }
        root.addView(AuroraView(this), FrameLayout.LayoutParams(MATCH, MATCH))
        val content = FrameLayout(this)
        root.addView(content, FrameLayout.LayoutParams(MATCH, MATCH))
        screens.add(buildHome())
        screens.add(buildQuran())
        screens.add(buildAzkar())
        screens.add(buildQibla())
        screens.add(buildTasbih())
        screens.add(buildSettings())
        screens.add(buildReader())
        for (s in screens) {
            content.addView(s, FrameLayout.LayoutParams(MATCH, MATCH))
            s.visibility = View.GONE
        }
        root.addView(buildNav(), FrameLayout.LayoutParams(MATCH, dpi(68f), Gravity.BOTTOM).apply {
            leftMargin = dpi(16f)
            rightMargin = dpi(16f)
            bottomMargin = dpi(18f)
        })
        showScreen(0)
        return root
    }

    private fun buildNav(): View {
        val bar = FrostedLayout(this, 34f, backdrop, navFill()).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dpi(10f), 0, dpi(10f), 0)
        }
        val labels = listOf(R.string.nav_home, R.string.nav_quran, R.string.nav_azkar, R.string.nav_settings)
        for ((i, l) in labels.withIndex()) {
            val tab = tv(getString(l), 13f, MUTED, true).apply {
                gravity = Gravity.CENTER
                setPadding(dpi(10f), dpi(11f), dpi(10f), dpi(11f))
                setOnClickListener { showScreen(navScreen[i]) }
            }
            navTabs.add(tab)
            bar.addView(tab, LinearLayout.LayoutParams(0, WRAP, 1f))
        }
        return bar
    }

    private val navScreen = listOf(0, 1, 2, 5)

    private fun showScreen(i: Int) {
        currentScreen = i
        for ((j, s) in screens.withIndex()) s.visibility = if (j == i) View.VISIBLE else View.GONE
        val active = when (i) {
            0 -> 0
            1, 6 -> 1
            2 -> 2
            5 -> 3
            else -> -1
        }
        for ((j, t) in navTabs.withIndex()) {
            if (j == active) {
                t.background = pill(this, white(26), white(36))
                t.setTextColor(ACCENT)
            } else {
                t.background = null
                t.setTextColor(MUTED)
            }
        }
        if (i == 0) refreshAll()
        if (i == 1) renderContinue()
    }

    override fun onBackPressed() {
        if (currentScreen == 6) showScreen(1) else super.onBackPressed()
    }

    private fun page(): Pair<ScrollView, LinearLayout> {
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dpi(22f), dpi(54f), dpi(22f), dpi(110f))
        }
        return ScrollView(this).apply { addView(col) } to col
    }

    private fun buildHome(): View {
        val (sv, col) = page()

        val header = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val mark = FrameLayout(this).apply {
            background = circleDrawable(this@MainActivity, white(18), white(41))
            addView(tv(getString(R.string.mark), 18f, ACCENT, true).apply { gravity = Gravity.CENTER }, FrameLayout.LayoutParams(MATCH, MATCH))
        }
        header.addView(mark, LinearLayout.LayoutParams(dpi(44f), dpi(44f)))
        val titles = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPaddingRelative(dpi(12f), 0, 0, 0)
            addView(tv(getString(R.string.greet), 12f, MUTED))
            addView(tv(getString(R.string.app_name), 18f, TEXT, true))
        }
        header.addView(titles, LinearLayout.LayoutParams(0, WRAP, 1f))
        header.addView(langPill())
        col.addView(header)

        val heroWrap = FrameLayout(this).apply {
            background = heroBorder(this@MainActivity, 30f)
            setPadding(dpi(1f), dpi(1f), dpi(1f), dpi(1f))
            elevation = dpf(12f)
        }
        val hero = FrostedLayout(this, 29f, backdrop, HERO_TINT).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dpi(22f), dpi(20f), dpi(22f), dpi(20f))
            minimumHeight = dpi(184f)
        }
        val heroTop = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        heroTop.addView(tv(getString(R.string.next_prayer), 13f, ACCENT, true), LinearLayout.LayoutParams(0, WRAP, 1f))
        locText = tv("", 12f, MUTED)
        heroTop.addView(locText)
        hero.addView(heroTop)
        countdown = tv("--:--:--", 56f, TEXT).apply {
            typeface = fontLight
            setPaddingRelative(0, dpi(10f), 0, 0)
        }
        hero.addView(countdown)
        val heroBottom = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPaddingRelative(0, dpi(12f), 0, 0) }
        val nameRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        nextName = tv("", 15f, TEXT, true)
        nameRow.addView(nextName, LinearLayout.LayoutParams(0, WRAP, 1f))
        nameRow.addView(tv("0%", 12f, MUTED).apply { layoutDirection = View.LAYOUT_DIRECTION_LTR })
        heroBottom.addView(nameRow)
        heroBottom.addView(ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100
            progress = 0
            progressTintList = ColorStateList.valueOf(ACCENT)
            progressBackgroundTintList = ColorStateList.valueOf(white(26))
        }, LinearLayout.LayoutParams(MATCH, dpi(4f)).apply { topMargin = dpi(8f) })
        hero.addView(heroBottom)
        heroWrap.addView(hero)
        col.addView(heroWrap, lp(14f))

        val tracker = FrostedLayout(this, 22f, backdrop).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dpi(14f), dpi(14f), dpi(14f), dpi(12f))
        }
        val head = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        head.addView(tv(getString(R.string.today_prayers), 13f, SOFT, true), LinearLayout.LayoutParams(0, WRAP, 1f))
        val chip = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = pill(this@MainActivity, white(18), white(26))
            setPadding(dpi(10f), dpi(4f), dpi(10f), dpi(4f))
        }
        chip.addView(IconView(this, 4, ACCENT), LinearLayout.LayoutParams(dpi(13f), dpi(13f)).apply { marginEnd = dpi(6f) })
        streakText = tv("", 12f, SOFT, true)
        chip.addView(streakText)
        head.addView(chip)
        tracker.addView(head)

        val prayerRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; setPaddingRelative(0, dpi(12f), 0, 0) }
        for (k in rowKeys) {
            val cell = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL }
            if (k == "sunrise") {
                cell.addView(View(this@MainActivity), LinearLayout.LayoutParams(dpi(12f), dpi(12f)).apply { bottomMargin = dpi(6f) })
            } else {
                val dot = View(this).apply { background = dotDrawable(this@MainActivity, false) }
                prayerDots[k] = dot
                cell.addView(dot, LinearLayout.LayoutParams(dpi(12f), dpi(12f)).apply { bottomMargin = dpi(6f) })
                cell.setOnClickListener { toggle("p_${today()}_$k") }
            }
            cell.addView(tv(getString(if (k == "sunrise") R.string.sunrise else prayerRes(k)), 11f, MUTED))
            val time = tv("--:--", 13f, TEXT, true).apply { layoutDirection = View.LAYOUT_DIRECTION_LTR }
            timeViews[k] = time
            cell.addView(time)
            prayerRow.addView(cell, LinearLayout.LayoutParams(0, WRAP, 1f))
        }
        tracker.addView(prayerRow)

        tracker.addView(View(this).apply { setBackgroundColor(white(20)) }, LinearLayout.LayoutParams(MATCH, dpi(1f)).apply { topMargin = dpi(10f) })
        val azRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPaddingRelative(0, dpi(10f), 0, 0) }
        azRow.addView(tv(getString(R.string.azkar), 12f, MUTED, true), LinearLayout.LayoutParams(0, WRAP, 1f))
        for (k in azkarKeys) {
            val item = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPaddingRelative(dpi(10f), 0, 0, 0)
                val dot = View(this@MainActivity).apply { background = dotDrawable(this@MainActivity, false) }
                azkarDots[k] = dot
                addView(dot, LinearLayout.LayoutParams(dpi(8f), dpi(8f)).apply { marginEnd = dpi(6f) })
                addView(tv(getString(azkarRes(k)), 12f, SOFT))
                setOnClickListener { toggle("z_${today()}_$k") }
            }
            azRow.addView(item)
        }
        tracker.addView(azRow)
        col.addView(tracker, lp(14f))

        val row1 = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        row1.addView(tile(0, R.string.nav_quran, R.string.tile_quran_sub, 1), tileParams(true))
        row1.addView(tile(1, R.string.azkar, R.string.tile_azkar_sub, 2), tileParams(false))
        col.addView(row1, lp(14f))
        val row2 = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        row2.addView(tile(2, R.string.nav_qibla, R.string.tile_qibla_sub, 3), tileParams(true))
        row2.addView(tile(3, R.string.tasbih_title, R.string.tile_tasbih_sub, 4), tileParams(false))
        col.addView(row2, lp(12f))

        val wird = FrostedLayout(this, 24f, backdrop).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dpi(18f), 0, dpi(18f), 0)
        }
        val ringBox = FrameLayout(this)
        wirdRing = RingView(this, ACCENT)
        ringBox.addView(wirdRing, FrameLayout.LayoutParams(dpi(48f), dpi(48f)))
        wirdPct = tv("0%", 11f, SOFT, true).apply { gravity = Gravity.CENTER }
        ringBox.addView(wirdPct, FrameLayout.LayoutParams(dpi(48f), dpi(48f), Gravity.CENTER))
        wird.addView(ringBox, LinearLayout.LayoutParams(dpi(48f), dpi(48f)).apply { marginEnd = dpi(14f) })
        val wirdTitles = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        wirdTitles.addView(tv(getString(R.string.wird_title), 15f, TEXT, true))
        wirdTitles.addView(tv(getString(R.string.wird_sub), 12f, MUTED).apply { setPaddingRelative(0, dpi(3f), 0, 0) })
        wird.addView(wirdTitles, LinearLayout.LayoutParams(0, WRAP, 1f))
        wird.addView(tv(getString(R.string.start), 13f, BG, true).apply {
            gravity = Gravity.CENTER
            background = pill(this@MainActivity, ACCENT, ACCENT)
            setPadding(dpi(18f), dpi(9f), dpi(18f), dpi(9f))
            setOnClickListener { showScreen(1) }
        })
        col.addView(wird, LinearLayout.LayoutParams(MATCH, dpi(76f)).apply { topMargin = dpi(14f) })

        return sv
    }

    private fun tileParams(first: Boolean) = LinearLayout.LayoutParams(0, dpi(92f), 1f).apply {
        if (first) marginEnd = dpi(12f)
    }

    private fun tile(kind: Int, title: Int, sub: Int, screen: Int): View = FrostedLayout(this, 24f, backdrop).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dpi(14f), dpi(14f), dpi(14f), dpi(14f))
        val box = FrameLayout(this@MainActivity).apply {
            background = roundRect(this@MainActivity, 11f, white(18), white(26))
            addView(IconView(this@MainActivity, kind, ACCENT), FrameLayout.LayoutParams(dpi(18f), dpi(18f), Gravity.CENTER))
        }
        addView(box, LinearLayout.LayoutParams(dpi(34f), dpi(34f)))
        addView(tv(getString(title), 15f, TEXT, true), LinearLayout.LayoutParams(WRAP, WRAP).apply { topMargin = dpi(12f) })
        addView(tv(getString(sub), 12f, MUTED))
        setOnClickListener { showScreen(screen) }
    }

    private fun langPill(): TextView = tv(getString(R.string.lang_switch), 13f, SOFT, true).apply {
        setPaddingRelative(dpi(14f), dpi(7f), dpi(14f), dpi(7f))
        background = pill(this@MainActivity, white(15), white(31))
        setOnClickListener { switchLang(if (current() == "ar") "en" else "ar") }
    }

    private fun switchLang(code: String) {
        if (code == current()) return
        prefs.edit().putString("lang", code).apply()
        recreate()
    }

    private fun current(): String = prefs.getString("lang", "ar") ?: "ar"

    private fun buildQuran(): View {
        val (sv, col) = page()
        val surahs = Quran.load(this)
        col.addView(tv(getString(R.string.nav_quran), 26f, TEXT, true))
        col.addView(tv(getString(R.string.quran_total, surahs.size), 13f, MUTED), lp(2f))
        continueBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        col.addView(continueBox, lp(14f))
        for ((i, s) in surahs.withIndex()) {
            val row = FrostedLayout(this, 18f, backdrop).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dpi(14f), dpi(12f), dpi(16f), dpi(12f))
                setOnClickListener { openSurah(i) }
            }
            val num = FrameLayout(this).apply {
                background = roundRect(this@MainActivity, 11f, white(18), white(26))
                addView(tv(s.number.toString(), 13f, ACCENT, true).apply { gravity = Gravity.CENTER }, FrameLayout.LayoutParams(MATCH, MATCH))
            }
            row.addView(num, LinearLayout.LayoutParams(dpi(36f), dpi(36f)).apply { marginEnd = dpi(12f) })
            val names = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            names.addView(tv(Quran.cleanName(s.name), 16f, TEXT, true))
            names.addView(tv(s.english, 12f, MUTED))
            row.addView(names, LinearLayout.LayoutParams(0, WRAP, 1f))
            row.addView(tv(getString(R.string.quran_ayah_count, s.ayahs.size), 12f, MUTED))
            col.addView(row, lp(10f))
        }
        renderContinue()
        return sv
    }

    private fun renderContinue() {
        if (!::continueBox.isInitialized) return
        continueBox.removeAllViews()
        val page = prefs.getInt("q_page", -1)
        if (page < 0) return
        val first = Quran.pageAyahs(this, page).firstOrNull() ?: return
        val name = Quran.cleanName(Quran.load(this)[first.surah - 1].name)
        val card = FrostedLayout(this, 18f, backdrop).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dpi(16f), dpi(14f), dpi(16f), dpi(14f))
            setOnClickListener { openPage(page) }
        }
        card.addView(tv(getString(R.string.continue_reading), 12f, ACCENT, true))
        card.addView(tv("$name  ·  ${arabicDigits(page)}", 17f, TEXT, true).apply { setPaddingRelative(0, dpi(4f), 0, 0) })
        continueBox.addView(card, LinearLayout.LayoutParams(MATCH, WRAP))
    }

    private fun buildAzkar(): View {
        val (sv, col) = page()
        col.addView(tv(getString(R.string.azkar), 26f, TEXT, true))
        val tabs = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val mTab = tv(getString(R.string.azkar_morning_title), 13f, TEXT, true).apply {
            gravity = Gravity.CENTER
            background = pill(this@MainActivity, white(18), white(26))
            setPadding(dpi(10f), dpi(11f), dpi(10f), dpi(11f))
            setOnClickListener { azkarEvening = false; renderAzkar() }
        }
        val eTab = tv(getString(R.string.azkar_evening_title), 13f, TEXT, true).apply {
            gravity = Gravity.CENTER
            background = pill(this@MainActivity, white(18), white(26))
            setPadding(dpi(10f), dpi(11f), dpi(10f), dpi(11f))
            setOnClickListener { azkarEvening = true; renderAzkar() }
        }
        tabs.addView(mTab, LinearLayout.LayoutParams(0, WRAP, 1f).apply { marginEnd = dpi(8f) })
        tabs.addView(eTab, LinearLayout.LayoutParams(0, WRAP, 1f))
        col.addView(tabs, lp(14f))
        azkarBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        col.addView(azkarBox, lp(14f))
        return sv
    }

    private fun azkarKind(): String = if (azkarEvening) "e" else "m"

    // Today's position in the list (zikr index, count so far). Resets itself when the day changes.
    private fun azkarPos(kind: String): Pair<Int, Int> {
        if (prefs.getString("az_day_$kind", "") != today()) {
            prefs.edit().putString("az_day_$kind", today()).putInt("az_idx_$kind", 0).putInt("az_cnt_$kind", 0).apply()
        }
        return prefs.getInt("az_idx_$kind", 0) to prefs.getInt("az_cnt_$kind", 0)
    }

    private fun azkarSave(kind: String, idx: Int, cnt: Int) {
        prefs.edit().putInt("az_idx_$kind", idx).putInt("az_cnt_$kind", cnt).apply()
    }

    private fun azkarTap() {
        val kind = azkarKind()
        val list = if (azkarEvening) EVENING_AZKAR else MORNING_AZKAR
        val (idx, cnt) = azkarPos(kind)
        if (idx >= list.size) return
        val life = prefs.getInt("azl_${kind}_$idx", 0)
        prefs.edit().putInt("azl_${kind}_$idx", life + 1).apply()
        val next = cnt + 1
        if (next >= list[idx].count) azkarSave(kind, idx + 1, 0) else azkarSave(kind, idx, next)
        renderAzkar()
    }

    private fun azkarPrev() {
        val kind = azkarKind()
        val (idx, _) = azkarPos(kind)
        if (idx > 0) azkarSave(kind, idx - 1, 0)
        renderAzkar()
    }

    private fun azkarRestart() {
        azkarSave(azkarKind(), 0, 0)
        renderAzkar()
    }

    private fun actionPill(label: String, onClick: () -> Unit): TextView = tv(label, 13f, BG, true).apply {
        gravity = Gravity.CENTER
        background = pill(this@MainActivity, ACCENT, ACCENT)
        setPaddingRelative(dpi(18f), dpi(10f), dpi(18f), dpi(10f))
        setOnClickListener { onClick() }
    }

    private fun renderAzkar() {
        azkarBox.removeAllViews()
        val kind = azkarKind()
        val list = if (azkarEvening) EVENING_AZKAR else MORNING_AZKAR
        val (idx, cnt) = azkarPos(kind)
        val card = FrostedLayout(this, 26f, backdrop, READ_TINT).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dpi(22f), dpi(22f), dpi(22f), dpi(22f))
        }
        card.addView(tv(getString(R.string.azkar_remaining, (list.size - idx).coerceAtLeast(0), list.size), 12f, MUTED, true).apply {
            gravity = Gravity.CENTER
        })
        card.addView(ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = list.size
            progress = idx
            progressTintList = ColorStateList.valueOf(ACCENT)
            progressBackgroundTintList = ColorStateList.valueOf(white(26))
        }, LinearLayout.LayoutParams(MATCH, dpi(5f)).apply { topMargin = dpi(12f) })
        if (idx >= list.size) {
            card.addView(tv(getString(R.string.azkar_done), 20f, ACCENT, true).apply { gravity = Gravity.CENTER }, lp(28f))
            card.addView(actionPill(getString(R.string.azkar_restart)) { azkarRestart() },
                LinearLayout.LayoutParams(WRAP, WRAP).apply { gravity = Gravity.CENTER_HORIZONTAL; topMargin = dpi(20f) })
        } else {
            val z = list[idx]
            card.setOnClickListener { azkarTap() }
            card.addView(tv(z.text, 19f, READ_TEXT).apply {
                setLineSpacing(0f, 1.8f)
                gravity = Gravity.CENTER
                textDirection = View.TEXT_DIRECTION_RTL
            }, lp(24f))
            card.addView(tv(getString(R.string.tap_count, cnt, z.count), 30f, TEXT, true).apply { gravity = Gravity.CENTER }, lp(26f))
            card.addView(tv(getString(R.string.azkar_tap_hint), 12f, MUTED).apply { gravity = Gravity.CENTER }, lp(8f))
            card.addView(tv(getString(R.string.life_count, prefs.getInt("azl_${kind}_$idx", 0)), 11f, MUTED).apply { gravity = Gravity.CENTER }, lp(4f))
            if (idx > 0) {
                card.addView(actionPill(getString(R.string.azkar_prev)) { azkarPrev() },
                    LinearLayout.LayoutParams(WRAP, WRAP).apply { gravity = Gravity.CENTER_HORIZONTAL; topMargin = dpi(18f) })
            }
        }
        azkarBox.addView(card, LinearLayout.LayoutParams(MATCH, WRAP))
    }

    private fun buildQibla(): View {
        val (sv, col) = page()
        col.gravity = Gravity.CENTER_HORIZONTAL
        col.addView(tv(getString(R.string.nav_qibla), 26f, TEXT, true))
        compass = CompassView(this)
        col.addView(compass, LinearLayout.LayoutParams(dpi(280f), dpi(280f)).apply { topMargin = dpi(24f) })
        qiblaText = tv("", 17f, TEXT, true)
        col.addView(qiblaText, lp(20f))
        col.addView(tv(getString(R.string.qibla_hint), 12f, MUTED).apply { gravity = Gravity.CENTER }, lp(10f))
        return sv
    }

    private fun buildTasbih(): View {
        val (sv, col) = page()
        col.gravity = Gravity.CENTER_HORIZONTAL
        col.addView(tv(getString(R.string.tasbih_title), 26f, TEXT, true))
        val circle = FrostedLayout(this, 999f, backdrop).apply {
            gravity = Gravity.CENTER
            setOnClickListener { addTasbih() }
            setOnLongClickListener { resetTasbih(); true }
        }
        tasbihText = tv("", 64f, TEXT).apply { typeface = fontLight }
        circle.addView(tasbihText, LinearLayout.LayoutParams(WRAP, WRAP))
        col.addView(circle, LinearLayout.LayoutParams(dpi(260f), dpi(260f)).apply { topMargin = dpi(24f) })
        col.addView(tv(getString(R.string.tasbih_hint), 12f, MUTED).apply { gravity = Gravity.CENTER }, lp(16f))
        return sv
    }

    private fun addTasbih() {
        prefs.edit().putInt("tasbih", prefs.getInt("tasbih", 0) + 1).apply()
        tasbihText.text = prefs.getInt("tasbih", 0).toString()
    }

    private fun resetTasbih() {
        prefs.edit().putInt("tasbih", 0).apply()
        tasbihText.text = "0"
    }

    private fun buildSettings(): View {
        val (sv, col) = page()
        col.addView(tv(getString(R.string.nav_settings), 26f, TEXT, true))
        val card = FrostedLayout(this, 22f, backdrop).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dpi(16f), dpi(16f), dpi(16f), dpi(16f))
        }
        card.addView(tv(getString(R.string.settings_lang), 14f, SOFT, true))
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        row.addView(langChoice("ar", "عربي"), LinearLayout.LayoutParams(0, WRAP, 1f).apply { marginEnd = dpi(8f) })
        row.addView(langChoice("en", "English"), LinearLayout.LayoutParams(0, WRAP, 1f))
        card.addView(row, lp(12f))
        card.addView(tv(getString(R.string.settings_location), 13f, MUTED).apply { setPaddingRelative(0, dpi(14f), 0, 0) })
        col.addView(card, lp(16f))
        return sv
    }

    private fun langChoice(code: String, label: String): TextView {
        val selected = current() == code
        return tv(label, 14f, if (selected) BG else TEXT, true).apply {
            gravity = Gravity.CENTER
            setPadding(0, dpi(12f), 0, dpi(12f))
            background = if (selected) pill(this@MainActivity, ACCENT, ACCENT) else pill(this@MainActivity, white(18), white(26))
            setOnClickListener { switchLang(code) }
        }
    }

    // ---------- Quran reader: Madinah-style page ----------

    private val fontQuran by lazy {
        try {
            Typeface.createFromAsset(assets, "fonts/AmiriQuran-Regular.ttf")
        } catch (e: Exception) {
            fontRegular
        }
    }

    private fun paperDrawable(): GradientDrawable = GradientDrawable().apply {
        setColor(PAPER)
        cornerRadius = dpf(16f)
        setStroke(dpi(1f), GOLD)
    }

    private fun buildReader(): View {
        readerSize = prefs.getFloat("q_size", 22f)
        val root = FrameLayout(this)

        val paper = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = paperDrawable()
            setPadding(dpi(18f), dpi(14f), dpi(18f), dpi(12f))
        }
        pageBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        paper.addView(ScrollView(this).apply { addView(pageBox) }, LinearLayout.LayoutParams(MATCH, 0, 1f))
        pageNum = tv("", 13f, PAPER_INK, true).apply { gravity = Gravity.CENTER }
        paper.addView(pageNum, LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dpi(8f) })
        root.addView(paper, FrameLayout.LayoutParams(MATCH, MATCH).apply {
            topMargin = dpi(96f)
            bottomMargin = dpi(150f)
            leftMargin = dpi(12f)
            rightMargin = dpi(12f)
        })

        val top = FrostedLayout(this, 22f, backdrop, navFill()).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dpi(12f), dpi(44f), dpi(12f), dpi(12f))
        }
        top.addView(tv(getString(R.string.back), 13f, TEXT, true).apply {
            setPaddingRelative(dpi(12f), dpi(7f), dpi(12f), dpi(7f))
            background = pill(this@MainActivity, white(18), white(26))
            setOnClickListener { showScreen(1) }
        })
        top.addView(tv(getString(R.string.mushaf_title), 16f, ACCENT, true).apply { gravity = Gravity.CENTER }, LinearLayout.LayoutParams(0, WRAP, 1f))
        top.addView(sizeButton("A\u2212", -2f), LinearLayout.LayoutParams(WRAP, WRAP).apply { marginStart = dpi(6f) })
        top.addView(sizeButton("A+", 2f), LinearLayout.LayoutParams(WRAP, WRAP).apply { marginStart = dpi(6f) })
        root.addView(top, FrameLayout.LayoutParams(MATCH, WRAP, Gravity.TOP))

        val bottom = FrostedLayout(this, 22f, backdrop, navFill()).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dpi(10f), dpi(10f), dpi(10f), dpi(10f))
        }
        bottom.addView(pageButton(getString(R.string.prev_page), -1), LinearLayout.LayoutParams(0, WRAP, 1f))
        bottom.addView(pageButton(getString(R.string.wird_add), 0), LinearLayout.LayoutParams(0, WRAP, 1f).apply { marginStart = dpi(6f) })
        bottom.addView(pageButton(getString(R.string.next_page), 1), LinearLayout.LayoutParams(0, WRAP, 1f).apply { marginStart = dpi(6f) })
        root.addView(bottom, FrameLayout.LayoutParams(MATCH, WRAP, Gravity.BOTTOM).apply {
            bottomMargin = dpi(90f)
            leftMargin = dpi(16f)
            rightMargin = dpi(16f)
        })
        return root
    }

    private fun pageButton(label: String, delta: Int): TextView = tv(label, 14f, TEXT, true).apply {
        gravity = Gravity.CENTER
        setPaddingRelative(dpi(8f), dpi(10f), dpi(8f), dpi(10f))
        background = pill(this@MainActivity, white(20), white(31))
        setOnClickListener {
            if (delta == 0) addWird(10) else changePage(delta)
        }
    }

    private fun sizeButton(label: String, delta: Float): TextView = tv(label, 13f, TEXT, true).apply {
        setPaddingRelative(dpi(12f), dpi(7f), dpi(12f), dpi(7f))
        background = pill(this@MainActivity, white(18), white(26))
        setOnClickListener { changeReaderSize(delta) }
    }

    private fun openSurah(index: Int) = openPage(Quran.load(this)[index].firstPage)

    private fun openPage(page: Int) {
        readerPage = page.coerceIn(1, MUSHAF_PAGES)
        prefs.edit().putInt("q_page", readerPage).apply()
        renderPage()
        showScreen(6)
    }

    private fun changePage(delta: Int) {
        openPage(readerPage + delta)
    }

    private fun changeReaderSize(delta: Float) {
        readerSize = (readerSize + delta).coerceIn(16f, 30f)
        prefs.edit().putFloat("q_size", readerSize).apply()
        renderPage()
    }

    // Lays out one mushaf page: surah banners where a surah starts, then the ayahs as flowing justified text
    private fun renderPage() {
        pageBox.removeAllViews()
        val ayahs = Quran.pageAyahs(this, readerPage)
        val surahs = Quran.load(this)
        var i = 0
        while (i < ayahs.size) {
            val surah = ayahs[i].surah
            var j = i
            while (j < ayahs.size && ayahs[j].surah == surah) j++
            val part = ayahs.subList(i, j)
            if (part.first().inSurah == 1) {
                val name = Quran.cleanName(surahs[surah - 1].name)
                pageBox.addView(tv(name, readerSize - 2f, PAPER_INK, true).apply {
                    gravity = Gravity.CENTER
                    typeface = fontQuran
                    setPaddingRelative(dpi(12f), dpi(8f), dpi(12f), dpi(8f))
                    background = roundRect(this@MainActivity, 10f, PAPER_BANNER, GOLD)
                }, lp(10f))
                if (surah != 1 && surah != 9) {
                    pageBox.addView(tv(BISMILLAH, readerSize, PAPER_INK).apply {
                        gravity = Gravity.CENTER
                        typeface = fontQuran
                    }, lp(8f))
                }
            }
            pageBox.addView(tv("", readerSize, PAPER_INK).apply {
                text = Mushaf.text(part, PAPER_INK, GOLD)
                typeface = fontQuran
                setLineSpacing(0f, 1.7f)
                textDirection = View.TEXT_DIRECTION_RTL
                if (Build.VERSION.SDK_INT >= 26) justificationMode = Layout.JUSTIFICATION_MODE_INTER_WORD
            }, lp(8f))
            i = j
        }
        pageNum.text = "${arabicDigits(readerPage)} / ${arabicDigits(MUSHAF_PAGES)}"
    }

    // ---------- Refresh ----------

    private fun refreshAll() {
        refreshDots()
        refreshStreak()
        refreshWird()
        renderAzkar()
        tasbihText.text = prefs.getInt("tasbih", 0).toString()
    }

    private fun toggle(k: String) {
        prefs.edit().putBoolean(k, !prefs.getBoolean(k, false)).apply()
        refreshDots()
        refreshStreak()
    }

    private fun refreshDots() {
        for (k in prayerKeys) prayerDots[k]?.background = dotDrawable(this, prefs.getBoolean("p_${today()}_$k", false))
        for (k in azkarKeys) azkarDots[k]?.background = dotDrawable(this, prefs.getBoolean("z_${today()}_$k", false))
    }

    private fun isDayComplete(day: String) = prayerKeys.all { prefs.getBoolean("p_${day}_$it", false) }

    private fun streak(): Int {
        val cal = Calendar.getInstance()
        if (!isDayComplete(df.format(cal.time))) cal.add(Calendar.DAY_OF_YEAR, -1)
        var n = 0
        while (n < 3650 && isDayComplete(df.format(cal.time))) {
            n++
            cal.add(Calendar.DAY_OF_YEAR, -1)
        }
        return n
    }

    private fun refreshStreak() {
        streakText.text = getString(R.string.streak, streak())
    }

    private fun refreshWird() {
        val n = prefs.getInt("wird_${today()}", 0)
        val pct = minOf(100, n * 100 / WIRD_TARGET)
        wirdRing.progress = pct
        wirdPct.text = "$pct%"
    }

    private fun addWird(k: Int) {
        val key = "wird_${today()}"
        prefs.edit().putInt(key, prefs.getInt(key, 0) + k).apply()
        refreshWird()
    }

    // ---------- Prayer times, offline ----------

    private fun today() = df.format(Date())

    private fun hasLocationPermission() =
        checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

    private fun lastLocation(): Location? {
        if (!hasLocationPermission()) return null
        val lm = getSystemService(Context.LOCATION_SERVICE) as LocationManager
        var best: Location? = null
        for (p in listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER, LocationManager.PASSIVE_PROVIDER)) {
            try {
                val l = lm.getLastKnownLocation(p) ?: continue
                val b = best
                if (b == null || l.time > b.time) best = l
            } catch (e: SecurityException) {
            }
        }
        return best
    }

    private fun computeTimes() {
        val loc = lastLocation()
        if (loc != null) {
            lat = loc.latitude
            lng = loc.longitude
            usingFallback = false
        }
        times = PrayerCalc.times(lat, lng, Calendar.getInstance())
        timesDay = today()
        for (k in rowKeys) timeViews[k]?.text = fmt(times[k])
        locText.text = if (usingFallback) getString(R.string.location_fallback) else ""
        val q = PrayerCalc.qibla(lat, lng)
        compass.qibla = q.toFloat()
        qiblaText.text = getString(R.string.qibla_degrees, q.toInt())
    }

    private fun fmt(min: Int?): String =
        if (min == null) "--:--" else String.format(Locale.US, "%02d:%02d", min / 60, min % 60)

    private fun updateCountdown() {
        val now = Calendar.getInstance()
        val next = nextPrayer(now) ?: return
        val diff = (next.second.timeInMillis - now.timeInMillis) / 1000
        countdown.text = String.format(Locale.US, "%02d:%02d:%02d", diff / 3600, (diff % 3600) / 60, diff % 60)
        nextName.text = getString(prayerRes(next.first))
    }

    private fun nextPrayer(now: Calendar): Pair<String, Calendar>? {
        if (times.isEmpty()) return null
        for (k in prayerKeys) {
            val c = toCal(times[k] ?: continue)
            if (c.after(now)) return k to c
        }
        val c = toCal(times["fajr"] ?: return null)
        c.add(Calendar.DAY_OF_YEAR, 1)
        return "fajr" to c
    }

    private fun toCal(min: Int): Calendar = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, min / 60)
        set(Calendar.MINUTE, min % 60)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }

    private fun prayerRes(k: String) = when (k) {
        "fajr" -> R.string.fajr
        "dhuhr" -> R.string.dhuhr
        "asr" -> R.string.asr
        "maghrib" -> R.string.maghrib
        else -> R.string.isha
    }

    private fun azkarRes(k: String) = when (k) {
        "morning" -> R.string.azkar_morning
        "evening" -> R.string.azkar_evening
        else -> R.string.azkar_sleep
    }

    // ---------- Helpers ----------

    private fun tv(s: String, size: Float, color: Int, bold: Boolean = false): TextView = TextView(this).apply {
        text = s
        textSize = size
        setTextColor(color)
        typeface = if (bold) fontBold else fontRegular
    }

    private fun dpi(v: Float): Int = (v * resources.displayMetrics.density).toInt()

    private fun dpf(v: Float): Float = v * resources.displayMetrics.density

    private fun lp(top: Float): LinearLayout.LayoutParams =
        LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dpi(top) }

    private fun navFill(): Int = android.graphics.Color.argb(184, 12, 18, 32)
}
