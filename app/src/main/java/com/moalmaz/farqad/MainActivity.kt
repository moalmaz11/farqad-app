package com.moalmaz.farqad

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.graphics.text.LineBreaker
import android.hardware.GeomagneticField
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import android.os.CancellationSignal
import android.os.Handler
import android.os.Looper
import android.text.Editable
import android.text.InputType
import android.text.Layout
import android.text.TextUtils
import android.text.TextWatcher
import android.view.GestureDetector
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.view.inputmethod.InputMethodManager
import android.widget.BaseAdapter
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import android.window.OnBackInvokedCallback
import android.window.OnBackInvokedDispatcher
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs

private const val WIRD_TARGET = 50
private const val MUSHAF_PAGES = 604
private const val MATCH = ViewGroup.LayoutParams.MATCH_PARENT
private const val WRAP = ViewGroup.LayoutParams.WRAP_CONTENT
private const val BISMILLAH = "بِسْمِ اللَّهِ الرَّحْمَٰنِ الرَّحِيمِ"
private const val REQ_LOCATION = 1
private const val REQ_NOTIF = 2

private const val SCREEN_HOME = 0
private const val SCREEN_QURAN = 1
private const val SCREEN_AZKAR = 2
private const val SCREEN_QIBLA = 3
private const val SCREEN_TASBIH = 4
private const val SCREEN_SETTINGS = 5
private const val SCREEN_READER = 6

private val READ_TEXT = Color.parseColor("#EFEAD8")
private val PAPER_LIGHT = Color.parseColor("#FFFDF4")
private val PAPER_LIGHT_INK = Color.parseColor("#15120E")
private val PAPER_LIGHT_BANNER = Color.parseColor("#F3ECDA")
private val GOLD_LIGHT = Color.parseColor("#8C7348")
private val MARKER_STROKE_LIGHT = Color.parseColor("#5D4F35")
private val MARKER_FILL_LIGHT = Color.parseColor("#EFE7D3")
private val HIGHLIGHT_LIGHT = Color.argb(95, 245, 200, 66)

private val PAPER_DARK = Color.parseColor("#0F172A")
private val PAPER_DARK_INK = Color.parseColor("#EBE5D5")
private val PAPER_DARK_BANNER = Color.parseColor("#1E293B")
private val GOLD_DARK = Color.parseColor("#C9A24B")
private val MARKER_STROKE_DARK = Color.parseColor("#C9A24B")
private val MARKER_FILL_DARK = Color.parseColor("#1E293B")
private val HIGHLIGHT_DARK = Color.argb(80, 94, 234, 212)

private val TASBIH_PHRASES = listOf(
    "سُبْحَانَ اللَّهِ",
    "الْحَمْدُ لِلَّهِ",
    "اللَّهُ أَكْبَرُ",
    "لَا إِلَهَ إِلَّا اللَّهُ",
    "أَسْتَغْفِرُ اللَّهَ",
    "اللَّهُمَّ صَلِّ عَلَى مُحَمَّدٍ"
)
private val TASBIH_TARGETS = listOf(33, 99, 100, 0)

class MainActivity : Activity(), SensorEventListener {
    private val prefs by lazy { getSharedPreferences("farqad", Context.MODE_PRIVATE) }
    private val sensors by lazy { getSystemService(SENSOR_SERVICE) as SensorManager }
    private val locationManager by lazy { getSystemService(Context.LOCATION_SERVICE) as LocationManager }
    private val handler = Handler(Looper.getMainLooper())

    private val fontRegular by lazy { safeFont("fonts/Cairo-Regular.ttf", Typeface.DEFAULT) }
    private val fontBold by lazy { safeFont("fonts/Cairo-Bold.ttf", Typeface.DEFAULT_BOLD) }
    private val fontLight by lazy { safeFont("fonts/Cairo-Light.ttf", Typeface.DEFAULT) }
    private val fontQuran by lazy { safeFont("fonts/AmiriQuran-Regular.ttf", fontRegular) }

    private val df = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    private val prayerKeys = listOf("fajr", "dhuhr", "asr", "maghrib", "isha")
    private val rowKeys = listOf("fajr", "sunrise", "dhuhr", "asr", "maghrib", "isha")
    private val azkarKeys = listOf("morning", "evening", "sleep")
    private val navScreen = listOf(SCREEN_HOME, SCREEN_QURAN, SCREEN_AZKAR, SCREEN_SETTINGS)

    private val prayerDots = mutableMapOf<String, View>()
    private val prayerCells = mutableMapOf<String, LinearLayout>()
    private val azkarDots = mutableMapOf<String, View>()
    private val timeViews = mutableMapOf<String, TextView>()
    private val timeSuffixViews = mutableMapOf<String, TextView>()
    private val prayerNameViews = mutableMapOf<String, TextView>()
    private val screens = mutableListOf<View>()
    private val scrollPages = mutableListOf<ScrollView>()
    private val navItems = mutableListOf<LinearLayout>()
    private val navIcons = mutableListOf<IconView>()
    private val navLabels = mutableListOf<TextView>()
    private val azkarTabs = mutableListOf<TextView>()
    private val tasbihPhraseViews = mutableListOf<TextView>()
    private val tasbihTargetViews = mutableListOf<TextView>()

    private var times: Map<String, Int> = emptyMap()
    private var timesDay = ""
    private var lat = 30.0444
    private var lng = 31.2357
    private var locationMode = "fallback"
    private var cityIndex = 0
    private var locationTz: TimeZone = TimeZone.getDefault()

    private var currentScreen = SCREEN_HOME
    private var azkarTab = 0
    private var readerPage = 1
    private var readerSize = 22f
    private var readerNight = false
    private var highlightSurah = -1
    private var highlightAyah = -1
    private var tasbihPhraseIdx = 0
    private var tasbihTargetIdx = 0
    private var activityResumed = false
    private var wasAligned = false
    private var pendingTestNotif = false

    private var hasRotationVector = false
    private var hasCompassSensor = false
    private val accelValues = FloatArray(3)
    private val magValues = FloatArray(3)
    private var hasAccel = false
    private var hasMag = false
    private val rotMatrix = FloatArray(9)
    private val orientAngles = FloatArray(3)

    private var insetTop = 0
    private var insetBottom = 0
    private var insetIme = 0

    private var locationCancel: CancellationSignal? = null
    private var legacyLocationListener: LocationListener? = null
    private var backCallback: OnBackInvokedCallback? = null
    private var backRegistered = false
    private var pendingSearch: Runnable? = null

    // Home UI
    private lateinit var navBar: View
    private lateinit var nextName: TextView
    private lateinit var countdown: TextView
    private lateinit var heroPct: TextView
    private lateinit var heroBar: ProgressBar
    private lateinit var hijriText: TextView
    private lateinit var locText: TextView
    private lateinit var streakText: TextView
    private lateinit var wirdPct: TextView
    private lateinit var wirdSub: TextView
    private lateinit var wirdRing: RingView
    private lateinit var wirdBtn: TextView

    // Azkar UI (redesigned: calm reading card in middle, controls in lower thumb zone)
    private lateinit var azkarText: TextView
    private lateinit var azkarScroll: ScrollView
    private lateinit var azkarDoneView: LinearLayout
    private lateinit var azkarActiveDock: LinearLayout
    private lateinit var azkarProgressBar: ProgressBar
    private lateinit var azkarRemainText: TextView
    private lateinit var azkarLifeText: TextView
    private lateinit var azkarCountBtn: LinearLayout
    private lateinit var azkarCountNum: TextView
    private lateinit var azkarPrevBtn: TextView
    private lateinit var azkarSkipBtn: TextView

    // Qibla / Tasbih / Settings UI
    private lateinit var compass: CompassView
    private lateinit var qiblaText: TextView
    private lateinit var qiblaStatus: TextView
    private lateinit var qiblaHint: TextView
    private lateinit var tasbihText: TextView
    private lateinit var tasbihPhraseText: TextView
    private lateinit var tasbihTotalText: TextView
    private lateinit var tasbihRing: RingView
    private lateinit var settingsLocationValue: TextView
    private lateinit var settingsMethodSummary: TextView
    private lateinit var settingsNotifPill: TextView

    // Quran UI
    private lateinit var continueBox: LinearLayout
    private lateinit var quranListView: ListView
    private lateinit var quranEmptyText: TextView
    private lateinit var quranAdapter: QuranSearchAdapter

    // Reader UI
    private var readerControlsVisible = false
    private lateinit var readerPaper: LinearLayout
    private lateinit var readerTopBar: View
    private lateinit var readerBottomBar: View
    private lateinit var readerTopTitle: TextView
    private lateinit var readerTopSub: TextView
    private lateinit var readerNightBtn: TextView
    private lateinit var readerBookmarkBtn: TextView
    private lateinit var readerBookmarkFloat: TextView
    private lateinit var readerScroll: ScrollView
    private lateinit var pageBox: LinearLayout
    private lateinit var pageNum: TextView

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

    private fun safeFont(assetPath: String, fallback: Typeface): Typeface = try {
        Typeface.createFromAsset(assets, assetPath)
    } catch (_: Exception) {
        fallback
    }

    override fun attachBaseContext(base: Context) {
        val lang = base.getSharedPreferences("farqad", Context.MODE_PRIVATE).getString("lang", "ar") ?: "ar"
        val locale = Locale(lang)
        Locale.setDefault(locale)
        val config = Configuration(base.resources.configuration)
        config.setLocale(locale)
        config.setLayoutDirection(locale)
        super.attachBaseContext(base.createConfigurationContext(config))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        loadPersistedState(savedInstanceState)
        configureSystemBars()
        setContentView(buildRoot())
        PrayerNotifier.ensureChannel(this)
        computeTimes()
        if (hasLocationPermission() && locationMode != "city") {
            refreshLocation(userInitiated = false)
        } else if (!hasLocationPermission() && !prefs.getBoolean("asked_loc", false)) {
            prefs.edit().putBoolean("asked_loc", true).apply()
            requestPermissions(
                arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION),
                REQ_LOCATION
            )
        } else if (Build.VERSION.SDK_INT >= 33 && !PrayerNotifier.hasNotificationPermission(this) && !prefs.getBoolean("asked_notif", false)) {
            prefs.edit().putBoolean("asked_notif", true).apply()
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), REQ_NOTIF)
        }
        updateBackCallback()
    }

    private fun loadPersistedState(savedInstanceState: Bundle?) {
        locationMode = prefs.getString("loc_mode", "fallback") ?: "fallback"
        cityIndex = prefs.getInt("loc_city_idx", 0).coerceIn(0, PrayerCalc.CITIES.lastIndex)
        when (locationMode) {
            "city" -> {
                val c = PrayerCalc.CITIES[cityIndex]
                lat = c.lat; lng = c.lng
                locationTz = TimeZone.getTimeZone(c.tzId)
            }
            "gps" -> {
                lat = prefs.getFloat("loc_lat", 30.0444f).toDouble()
                lng = prefs.getFloat("loc_lng", 31.2357f).toDouble()
                locationTz = TimeZone.getDefault()
            }
            else -> {
                lat = 30.0444; lng = 31.2357
                locationTz = TimeZone.getDefault()
            }
        }
        readerPage = prefs.getInt("q_page", 1).coerceIn(1, MUSHAF_PAGES)
        readerSize = prefs.getFloat("q_size", 22f).coerceIn(16f, 30f)
        readerNight = prefs.getBoolean("q_night", false)
        tasbihPhraseIdx = prefs.getInt("tasbih_phrase", 0).coerceIn(0, TASBIH_PHRASES.lastIndex)
        tasbihTargetIdx = prefs.getInt("tasbih_target_idx", 0).coerceIn(0, TASBIH_TARGETS.lastIndex)
        if (savedInstanceState != null) {
            currentScreen = savedInstanceState.getInt("screen", SCREEN_HOME)
            azkarTab = savedInstanceState.getInt("azkar_tab", defaultAzkarTab())
            readerPage = savedInstanceState.getInt("reader_page", readerPage).coerceIn(1, MUSHAF_PAGES)
        } else {
            azkarTab = defaultAzkarTab()
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt("screen", currentScreen)
        outState.putInt("azkar_tab", azkarTab)
        outState.putInt("reader_page", readerPage)
    }

    private fun defaultAzkarTab(): Int {
        val h = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        return when {
            h in 4..14 -> 0
            h in 15..20 -> 1
            else -> 2
        }
    }

    @Suppress("DEPRECATION")
    private fun configureSystemBars() {
        window.statusBarColor = Color.TRANSPARENT
        window.navigationBarColor = BG
        if (Build.VERSION.SDK_INT >= 30) {
            window.setDecorFitsSystemWindows(false)
            window.decorView.post {
                window.insetsController?.setSystemBarsAppearance(
                    0,
                    WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS or WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS
                )
            }
        } else {
            var flags = window.decorView.systemUiVisibility
            flags = flags or View.SYSTEM_UI_FLAG_LAYOUT_STABLE or
                View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or
                View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
            flags = flags and View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR.inv()
            window.decorView.systemUiVisibility = flags
        }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        when (requestCode) {
            REQ_LOCATION -> {
                if (grantResults.any { it == PackageManager.PERMISSION_GRANTED }) {
                    locationMode = "gps"
                    prefs.edit().putString("loc_mode", "gps").apply()
                    refreshLocation(userInitiated = false)
                } else {
                    computeTimes()
                }
                if (Build.VERSION.SDK_INT >= 33 && !PrayerNotifier.hasNotificationPermission(this) && !prefs.getBoolean("asked_notif", false)) {
                    prefs.edit().putBoolean("asked_notif", true).apply()
                    requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), REQ_NOTIF)
                }
            }
            REQ_NOTIF -> {
                val granted = grantResults.any { it == PackageManager.PERMISSION_GRANTED }
                if (granted) {
                    PrayerNotifier.setEnabled(this, true)
                    if (pendingTestNotif) {
                        pendingTestNotif = false
                        PrayerNotifier.showPrayerNotification(this, "fajr", test = true)
                    }
                } else if (pendingTestNotif) {
                    pendingTestNotif = false
                    Toast.makeText(this, R.string.notif_perm_needed, Toast.LENGTH_SHORT).show()
                }
                refreshSettingsSummary()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        activityResumed = true
        updateSensorRegistration()
        handler.post(ticker)
        refreshAll()
        PrayerNotifier.scheduleNext(this)
    }

    override fun onPause() {
        super.onPause()
        activityResumed = false
        sensors.unregisterListener(this)
        handler.removeCallbacks(ticker)
    }

    override fun onDestroy() {
        pendingSearch?.let { handler.removeCallbacks(it) }
        cancelPendingLocation()
        unregisterBackCallback()
        super.onDestroy()
    }

    private fun updateBackCallback() {
        if (Build.VERSION.SDK_INT >= 33) {
            val shouldRegister = currentScreen != SCREEN_HOME
            if (shouldRegister && !backRegistered) {
                if (backCallback == null) backCallback = OnBackInvokedCallback { handleBack() }
                onBackInvokedDispatcher.registerOnBackInvokedCallback(OnBackInvokedDispatcher.PRIORITY_DEFAULT, backCallback!!)
                backRegistered = true
            } else if (!shouldRegister && backRegistered) {
                unregisterBackCallback()
            }
        }
    }

    private fun unregisterBackCallback() {
        if (Build.VERSION.SDK_INT >= 33 && backRegistered && backCallback != null) {
            try { onBackInvokedDispatcher.unregisterOnBackInvokedCallback(backCallback!!) } catch (_: Exception) {}
            backRegistered = false
        }
    }

    private fun handleBack(): Boolean = when (currentScreen) {
        SCREEN_READER -> { showScreen(SCREEN_QURAN); true }
        SCREEN_HOME -> false
        else -> { showScreen(SCREEN_HOME); true }
    }

    @Suppress("DEPRECATION")
    @Deprecated("Handled via OnBackInvokedCallback on API 33+")
    override fun onBackPressed() {
        if (!handleBack()) super.onBackPressed()
    }

    // ---------- Sensors (active ONLY on Qibla screen) ----------

    private fun updateSensorRegistration() {
        sensors.unregisterListener(this)
        if (!activityResumed || currentScreen != SCREEN_QIBLA) return
        val rot = sensors.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        if (rot != null) {
            hasRotationVector = true; hasCompassSensor = true
            sensors.registerListener(this, rot, SensorManager.SENSOR_DELAY_UI)
        } else {
            hasRotationVector = false
            val accel = sensors.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
            val mag = sensors.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)
            if (accel != null && mag != null) {
                hasCompassSensor = true
                sensors.registerListener(this, accel, SensorManager.SENSOR_DELAY_UI)
                sensors.registerListener(this, mag, SensorManager.SENSOR_DELAY_UI)
            } else {
                hasCompassSensor = false
            }
        }
        if (::compass.isInitialized) {
            compass.sensorAvailable = hasCompassSensor
            updateQiblaStatus()
        }
    }

    override fun onSensorChanged(event: SensorEvent?) {
        val e = event ?: return
        if (currentScreen != SCREEN_QIBLA) return
        val azimuthDeg: Float
        if (hasRotationVector && e.sensor.type == Sensor.TYPE_ROTATION_VECTOR) {
            SensorManager.getRotationMatrixFromVector(rotMatrix, e.values)
            SensorManager.getOrientation(rotMatrix, orientAngles)
            azimuthDeg = Math.toDegrees(orientAngles[0].toDouble()).toFloat()
        } else if (!hasRotationVector) {
            when (e.sensor.type) {
                Sensor.TYPE_ACCELEROMETER -> { System.arraycopy(e.values, 0, accelValues, 0, 3); hasAccel = true }
                Sensor.TYPE_MAGNETIC_FIELD -> { System.arraycopy(e.values, 0, magValues, 0, 3); hasMag = true }
            }
            if (!hasAccel || !hasMag || !SensorManager.getRotationMatrix(rotMatrix, null, accelValues, magValues)) return
            SensorManager.getOrientation(rotMatrix, orientAngles)
            azimuthDeg = Math.toDegrees(orientAngles[0].toDouble()).toFloat()
        } else return
        val decl = try { GeomagneticField(lat.toFloat(), lng.toFloat(), 0f, System.currentTimeMillis()).declination } catch (_: Exception) { 0f }
        compass.heading = ((azimuthDeg + decl) + 360f) % 360f
        updateQiblaStatus()
    }

    private fun updateQiblaStatus() {
        if (!::qiblaStatus.isInitialized || !::qiblaHint.isInitialized) return
        if (!hasCompassSensor) {
            qiblaStatus.text = getString(R.string.qibla_no_sensor)
            qiblaStatus.setTextColor(MUTED)
            qiblaStatus.visibility = View.VISIBLE
            qiblaHint.visibility = View.GONE
            wasAligned = false
            return
        }
        val aligned = compass.isAligned()
        qiblaHint.visibility = View.VISIBLE
        if (aligned) {
            qiblaStatus.text = getString(R.string.qibla_aligned)
            qiblaStatus.setTextColor(ACCENT)
            qiblaStatus.visibility = View.VISIBLE
            if (!wasAligned) compass.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
        } else {
            qiblaStatus.visibility = View.INVISIBLE
        }
        wasAligned = aligned
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}

    // ---------- Root & Navigation ----------

    private fun buildRoot(): View {
        val root = FrameLayout(this).apply { setBackgroundColor(BG) }
        root.addView(AuroraView(this), FrameLayout.LayoutParams(MATCH, MATCH))
        val content = FrameLayout(this)
        root.addView(content, FrameLayout.LayoutParams(MATCH, MATCH))

        screens.add(buildHome())      // 0
        screens.add(buildQuran())     // 1
        screens.add(buildAzkar())     // 2
        screens.add(buildQibla())     // 3
        screens.add(buildTasbih())    // 4
        screens.add(buildSettings())  // 5
        screens.add(buildReader())    // 6

        for (s in screens) {
            content.addView(s, FrameLayout.LayoutParams(MATCH, MATCH))
            s.visibility = View.GONE
        }
        navBar = buildNav()
        root.addView(navBar, FrameLayout.LayoutParams(MATCH, WRAP, Gravity.BOTTOM).apply {
            leftMargin = dpi(14f); rightMargin = dpi(14f); bottomMargin = dpi(14f)
        })

        root.setOnApplyWindowInsetsListener { _, insets ->
            val top: Int; val bottom: Int; val ime: Int
            if (Build.VERSION.SDK_INT >= 30) {
                val bars = insets.getInsets(WindowInsets.Type.systemBars())
                top = bars.top; bottom = bars.bottom
                ime = insets.getInsets(WindowInsets.Type.ime()).bottom
            } else {
                @Suppress("DEPRECATION")
                run {
                    top = insets.systemWindowInsetTop
                    bottom = insets.systemWindowInsetBottom
                }
                ime = 0
            }
            if (top != insetTop || bottom != insetBottom || ime != insetIme) {
                insetTop = top; insetBottom = bottom; insetIme = ime
                applyInsets()
            }
            insets
        }
        applyInsets()
        if (currentScreen == SCREEN_READER) renderPage()
        showScreen(currentScreen)
        return root
    }

    private fun applyInsets() {
        val navLp = navBar.layoutParams as FrameLayout.LayoutParams
        navLp.bottomMargin = insetBottom + dpi(12f)
        navBar.layoutParams = navLp
        navBar.visibility = if (currentScreen == SCREEN_READER || insetIme > insetBottom) View.GONE else View.VISIBLE

        for (sv in scrollPages) {
            sv.getChildAt(0)?.setPadding(dpi(18f), insetTop + dpi(16f), dpi(18f), insetBottom + dpi(102f))
        }
        val quranBottom = if (insetIme > insetBottom) insetIme + dpi(10f) else insetBottom + dpi(96f)
        screens.getOrNull(SCREEN_QURAN)?.setPadding(dpi(18f), insetTop + dpi(16f), dpi(18f), quranBottom)
        screens.getOrNull(SCREEN_AZKAR)?.setPadding(dpi(18f), insetTop + dpi(16f), dpi(18f), insetBottom + dpi(94f))

        if (::readerPaper.isInitialized) {
            readerPaper.setPadding(dpi(14f), insetTop + dpi(10f), dpi(14f), insetBottom + dpi(8f))
        }
        if (::readerBookmarkFloat.isInitialized) {
            val bmLp = readerBookmarkFloat.layoutParams as FrameLayout.LayoutParams
            bmLp.topMargin = insetTop + dpi(8f)
            bmLp.marginEnd = dpi(10f)
            readerBookmarkFloat.layoutParams = bmLp
        }
        if (::readerTopBar.isInitialized) {
            readerTopBar.setPadding(dpi(12f), insetTop + dpi(10f), dpi(12f), dpi(10f))
        }
        if (::readerBottomBar.isInitialized) {
            val bLp = readerBottomBar.layoutParams as FrameLayout.LayoutParams
            bLp.bottomMargin = insetBottom + dpi(12f)
            readerBottomBar.layoutParams = bLp
        }
    }

    @Suppress("DEPRECATION")
    private fun updateSystemBarIcons() {
        val lightBg = currentScreen == SCREEN_READER && !readerNight
        if (Build.VERSION.SDK_INT >= 30) {
            val mask = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS or WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS
            window.insetsController?.setSystemBarsAppearance(if (lightBg) mask else 0, mask)
        } else {
            var flags = window.decorView.systemUiVisibility
            flags = if (lightBg) flags or View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR else flags and View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR.inv()
            window.decorView.systemUiVisibility = flags
        }
        window.navigationBarColor = if (lightBg) PAPER_LIGHT else BG
    }

    private fun buildNav(): View {
        val bar = FrostedLayout(this, 28f, NAV_BG, BORDER).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            elevation = dpf(14f)
            setPadding(dpi(6f), dpi(6f), dpi(6f), dpi(6f))
        }
        val defs = listOf(
            Triple(9, R.string.nav_home, SCREEN_HOME),
            Triple(0, R.string.nav_quran, SCREEN_QURAN),
            Triple(1, R.string.nav_azkar, SCREEN_AZKAR),
            Triple(5, R.string.nav_settings, SCREEN_SETTINGS)
        )
        for ((iconKind, labelRes, target) in defs) {
            val item = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setPadding(dpi(4f), dpi(7f), dpi(4f), dpi(7f))
                setOnClickListener { showScreen(target) }
            }
            val icon = IconView(this, iconKind, MUTED)
            item.addView(icon, LinearLayout.LayoutParams(dpi(20f), dpi(20f)))
            val label = tv(getString(labelRes), 10.5f, MUTED, true).apply {
                gravity = Gravity.CENTER
                maxLines = 1
            }
            item.addView(label, LinearLayout.LayoutParams(WRAP, WRAP).apply { topMargin = dpi(2f) })
            navItems.add(item); navIcons.add(icon); navLabels.add(label)
            bar.addView(item, LinearLayout.LayoutParams(0, WRAP, 1f))
        }
        return bar
    }

    private fun showScreen(i: Int) {
        currentScreen = i
        for ((j, s) in screens.withIndex()) s.visibility = if (j == i) View.VISIBLE else View.GONE
        if (i != SCREEN_QURAN) {
            currentFocus?.let { focused ->
                (getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager)
                    ?.hideSoftInputFromWindow(focused.windowToken, 0)
                focused.clearFocus()
            }
        }
        navBar.visibility = if (i == SCREEN_READER || insetIme > insetBottom) View.GONE else View.VISIBLE
        val active = when (i) {
            SCREEN_HOME -> 0
            SCREEN_QURAN, SCREEN_READER -> 1
            SCREEN_AZKAR -> 2
            SCREEN_SETTINGS -> 3
            else -> -1
        }
        for (j in navItems.indices) {
            val on = j == active
            navItems[j].background = if (on) pill(this, ACCENT_SOFT, Color.argb(90, 94, 234, 212)) else null
            navIcons[j].setTint(if (on) ACCENT else MUTED)
            navLabels[j].setTextColor(if (on) ACCENT else MUTED)
        }
        when (i) {
            SCREEN_HOME -> refreshAll()
            SCREEN_QURAN -> renderContinue()
            SCREEN_AZKAR -> renderAzkar()
            SCREEN_QIBLA -> updateQiblaStatus()
            SCREEN_TASBIH -> refreshTasbih()
            SCREEN_SETTINGS -> refreshSettingsSummary()
        }
        updateSystemBarIcons()
        updateSensorRegistration()
        updateBackCallback()
    }

    private fun page(): Pair<ScrollView, LinearLayout> {
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dpi(18f), dpi(44f), dpi(18f), dpi(106f))
        }
        val sv = ScrollView(this).apply {
            isVerticalScrollBarEnabled = false
            clipToPadding = false
            addView(col)
        }
        scrollPages.add(sv)
        return sv to col
    }

    // ---------- Screen 0: Home ----------

    private fun buildHome(): View {
        val (sv, col) = page()

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val mark = FrameLayout(this).apply {
            background = circleDrawable(this@MainActivity, ACCENT_SOFT, Color.argb(120, 94, 234, 212))
            addView(tv(getString(R.string.mark), 18f, ACCENT, true).apply { gravity = Gravity.CENTER }, FrameLayout.LayoutParams(MATCH, MATCH))
        }
        header.addView(mark, LinearLayout.LayoutParams(dpi(44f), dpi(44f)))
        val titles = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPaddingRelative(dpi(12f), 0, dpi(8f), 0)
            addView(tv(getString(R.string.greet), 11.5f, MUTED))
            addView(tv(getString(R.string.app_name), 19f, TEXT, true))
            hijriText = tv("", 11f, ACCENT)
            addView(hijriText)
        }
        header.addView(titles, LinearLayout.LayoutParams(0, WRAP, 1f))
        header.addView(langPill())
        col.addView(header)

        // Hero card
        val heroWrap = FrameLayout(this).apply {
            background = heroBorder(this@MainActivity, 26f)
            setPadding(dpi(1.2f), dpi(1.2f), dpi(1.2f), dpi(1.2f))
        }
        val hero = FrostedLayout(this, 25f, HERO_TINT, Color.TRANSPARENT).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dpi(20f), dpi(18f), dpi(20f), dpi(18f))
        }
        val heroTop = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        heroTop.addView(tv(getString(R.string.next_prayer), 13f, ACCENT, true), LinearLayout.LayoutParams(0, WRAP, 1f).apply { marginEnd = dpi(8f) })
        locText = tv("", 11.5f, SOFT).apply {
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            setPaddingRelative(dpi(10f), dpi(4f), dpi(10f), dpi(4f))
            background = pill(this@MainActivity, white(16), BORDER_SOFT)
            setOnClickListener { showCityPicker() }
        }
        heroTop.addView(locText)
        hero.addView(heroTop)

        countdown = tv("--:--:--", 46f, TEXT).apply {
            typeface = fontLight
            maxLines = 1
            layoutDirection = View.LAYOUT_DIRECTION_LTR
            gravity = Gravity.START
            setPaddingRelative(0, dpi(10f), 0, dpi(4f))
        }
        hero.addView(countdown)

        val nameRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        nextName = tv("", 15f, TEXT, true)
        nameRow.addView(nextName, LinearLayout.LayoutParams(0, WRAP, 1f))
        heroPct = tv("0%", 12f, MUTED, true).apply { layoutDirection = View.LAYOUT_DIRECTION_LTR }
        nameRow.addView(heroPct)
        hero.addView(nameRow, lp(6f))

        heroBar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100
            progress = 0
            progressTintList = ColorStateList.valueOf(ACCENT)
            progressBackgroundTintList = ColorStateList.valueOf(white(26))
        }
        hero.addView(heroBar, LinearLayout.LayoutParams(MATCH, dpi(5f)).apply { topMargin = dpi(8f) })
        heroWrap.addView(hero)
        col.addView(heroWrap, lp(14f))

        // Today's prayers & adhkar tracker
        val tracker = FrostedLayout(this, 22f, SURFACE, BORDER_SOFT).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dpi(12f), dpi(14f), dpi(12f), dpi(12f))
        }
        val head = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        head.addView(tv(getString(R.string.today_prayers), 13f, SOFT, true), LinearLayout.LayoutParams(0, WRAP, 1f))
        val chip = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = pill(this@MainActivity, white(16), BORDER_SOFT)
            setPadding(dpi(10f), dpi(4f), dpi(10f), dpi(4f))
        }
        chip.addView(IconView(this, 4, ACCENT), LinearLayout.LayoutParams(dpi(13f), dpi(13f)).apply { marginEnd = dpi(5f) })
        streakText = tv("", 11.5f, SOFT, true)
        chip.addView(streakText)
        head.addView(chip)
        tracker.addView(head)

        val prayerRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPaddingRelative(0, dpi(10f), 0, dpi(4f))
        }
        for (k in rowKeys) {
            val cell = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_HORIZONTAL
                setPadding(dpi(2f), dpi(8f), dpi(2f), dpi(8f))
            }
            prayerCells[k] = cell
            if (k == "sunrise") {
                cell.addView(View(this), LinearLayout.LayoutParams(dpi(14f), dpi(14f)).apply { bottomMargin = dpi(6f) })
            } else {
                val dot = View(this).apply { background = dotDrawable(this@MainActivity, false) }
                prayerDots[k] = dot
                cell.addView(dot, LinearLayout.LayoutParams(dpi(14f), dpi(14f)).apply { bottomMargin = dpi(6f) })
                cell.setOnClickListener {
                    it.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                    toggle("p_${today()}_$k")
                }
            }
            val label = tv(getString(if (k == "sunrise") R.string.sunrise else prayerRes(k)), 10.5f, MUTED).apply {
                gravity = Gravity.CENTER; maxLines = 1
            }
            prayerNameViews[k] = label
            cell.addView(label)
            val time = tv("--:--", 11.5f, TEXT, true).apply {
                layoutDirection = View.LAYOUT_DIRECTION_LTR
                gravity = Gravity.CENTER; maxLines = 1
            }
            timeViews[k] = time
            cell.addView(time)
            val suffix = tv("", 9.5f, MUTED).apply {
                gravity = Gravity.CENTER; maxLines = 1; visibility = View.GONE
            }
            timeSuffixViews[k] = suffix
            cell.addView(suffix)
            prayerRow.addView(cell, LinearLayout.LayoutParams(0, WRAP, 1f))
        }
        tracker.addView(prayerRow)

        tracker.addView(View(this).apply { setBackgroundColor(white(18)) }, LinearLayout.LayoutParams(MATCH, dpi(1f)).apply { topMargin = dpi(6f); bottomMargin = dpi(8f) })

        val azRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        for ((idx, k) in azkarKeys.withIndex()) {
            val item = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER
                background = pill(this@MainActivity, white(10), white(20))
                setPadding(dpi(8f), dpi(7f), dpi(8f), dpi(7f))
                val dot = View(this@MainActivity).apply { background = dotDrawable(this@MainActivity, false) }
                azkarDots[k] = dot
                addView(dot, LinearLayout.LayoutParams(dpi(9f), dpi(9f)).apply { marginEnd = dpi(5f) })
                addView(tv(getString(azkarRes(k)), 11.5f, SOFT, true).apply { maxLines = 1 })
                setOnClickListener {
                    it.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                    toggle("z_${today()}_$k")
                }
                setOnLongClickListener {
                    azkarTab = idx
                    showScreen(SCREEN_AZKAR)
                    true
                }
            }
            azRow.addView(item, LinearLayout.LayoutParams(0, WRAP, 1f).apply {
                if (idx < azkarKeys.lastIndex) marginEnd = dpi(6f)
            })
        }
        tracker.addView(azRow)
        col.addView(tracker, lp(12f))

        // Quick action tiles
        val row1 = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        row1.addView(tile(0, R.string.nav_quran, R.string.tile_quran_sub, SCREEN_QURAN), tileParams(true))
        row1.addView(tile(1, R.string.azkar, R.string.tile_azkar_sub, SCREEN_AZKAR), tileParams(false))
        col.addView(row1, lp(12f))
        val row2 = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        row2.addView(tile(2, R.string.nav_qibla, R.string.tile_qibla_sub, SCREEN_QIBLA), tileParams(true))
        row2.addView(tile(3, R.string.tasbih_title, R.string.tile_tasbih_sub, SCREEN_TASBIH), tileParams(false))
        col.addView(row2, lp(12f))

        // Daily Wird card
        val wird = FrostedLayout(this, 22f, SURFACE, BORDER_SOFT).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            minimumHeight = dpi(76f)
            setPadding(dpi(16f), dpi(12f), dpi(16f), dpi(12f))
            setOnClickListener { openPage(readerPage) }
        }
        val ringBox = FrameLayout(this)
        wirdRing = RingView(this, ACCENT)
        ringBox.addView(wirdRing, FrameLayout.LayoutParams(dpi(48f), dpi(48f)))
        wirdPct = tv("0%", 11f, SOFT, true).apply {
            gravity = Gravity.CENTER
            layoutDirection = View.LAYOUT_DIRECTION_LTR
        }
        ringBox.addView(wirdPct, FrameLayout.LayoutParams(dpi(48f), dpi(48f), Gravity.CENTER))
        wird.addView(ringBox, LinearLayout.LayoutParams(dpi(48f), dpi(48f)).apply { marginEnd = dpi(14f) })
        val wirdTitles = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        wirdTitles.addView(tv(getString(R.string.wird_title), 15f, TEXT, true))
        wirdSub = tv(getString(R.string.wird_sub), 12f, MUTED).apply { setPaddingRelative(0, dpi(2f), 0, 0) }
        wirdTitles.addView(wirdSub)
        wird.addView(wirdTitles, LinearLayout.LayoutParams(0, WRAP, 1f).apply { marginEnd = dpi(8f) })
        wirdBtn = tv(getString(R.string.start), 13f, BG, true).apply {
            gravity = Gravity.CENTER; maxLines = 1
            background = pill(this@MainActivity, ACCENT, ACCENT)
            setPadding(dpi(16f), dpi(9f), dpi(16f), dpi(9f))
            setOnClickListener { openPage(readerPage) }
        }
        wird.addView(wirdBtn)
        col.addView(wird, lp(12f))

        return sv
    }

    private fun tileParams(first: Boolean) = LinearLayout.LayoutParams(0, WRAP, 1f).apply {
        if (first) marginEnd = dpi(12f)
    }

    private fun tile(kind: Int, title: Int, sub: Int, screen: Int): View = FrostedLayout(this, 20f, SURFACE, BORDER_SOFT).apply {
        orientation = LinearLayout.VERTICAL
        minimumHeight = dpi(106f)
        setPadding(dpi(14f), dpi(14f), dpi(14f), dpi(14f))
        val box = FrameLayout(this@MainActivity).apply {
            background = roundRect(this@MainActivity, 12f, ACCENT_SOFT, Color.argb(72, 94, 234, 212))
            addView(IconView(this@MainActivity, kind, ACCENT), FrameLayout.LayoutParams(dpi(19f), dpi(19f), Gravity.CENTER))
        }
        addView(box, LinearLayout.LayoutParams(dpi(36f), dpi(36f)))
        addView(tv(getString(title), 15f, TEXT, true).apply { maxLines = 1 }, LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dpi(10f) })
        addView(tv(getString(sub), 11f, MUTED).apply {
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            setPaddingRelative(0, dpi(2f), 0, 0)
        })
        setOnClickListener { showScreen(screen) }
    }

    private fun langPill(): TextView = tv(getString(R.string.lang_switch), 12.5f, SOFT, true).apply {
        setPaddingRelative(dpi(14f), dpi(7f), dpi(14f), dpi(7f))
        background = pill(this@MainActivity, white(16), BORDER_SOFT)
        setOnClickListener { switchLang(if (currentLang() == "ar") "en" else "ar") }
    }

    private fun switchLang(code: String) {
        if (code == currentLang()) return
        prefs.edit().putString("lang", code).apply()
        PrayerNotifier.scheduleNext(this)
        recreate()
    }

    private fun currentLang(): String = prefs.getString("lang", "ar") ?: "ar"

    // ---------- Screen 1: Quran (Surahs + Full-Text Ayah Search) ----------

    private sealed class SearchEntry {
        data class Header(val title: String) : SearchEntry()
        data class SurahItem(val surah: Quran.Surah) : SearchEntry()
        data class AyahItem(val hit: Quran.AyahHit) : SearchEntry()
    }

    private inner class QuranSearchAdapter(private var items: List<SearchEntry>) : BaseAdapter() {
        fun submit(newItems: List<SearchEntry>) {
            items = newItems
            notifyDataSetChanged()
        }

        override fun getCount(): Int = items.size
        override fun getItem(position: Int): SearchEntry = items[position]
        override fun getItemId(position: Int): Long = position.toLong()
        override fun getViewTypeCount(): Int = 3
        override fun getItemViewType(position: Int): Int = when (items[position]) {
            is SearchEntry.Header -> 0
            is SearchEntry.SurahItem -> 1
            is SearchEntry.AyahItem -> 2
        }
        override fun isEnabled(position: Int): Boolean = items[position] !is SearchEntry.Header

        override fun getView(position: Int, convertView: View?, parent: ViewGroup?): View {
            val ar = currentLang() == "ar"
            return when (val entry = items[position]) {
                is SearchEntry.Header -> {
                    val label = (convertView as? TextView) ?: tv("", 12.5f, ACCENT, true).apply {
                        setPadding(dpi(4f), dpi(12f), dpi(4f), dpi(6f))
                    }
                    label.text = entry.title
                    label
                }
                is SearchEntry.SurahItem -> {
                    val s = entry.surah
                    val row: View
                    val h: SurahHolder
                    if (convertView == null) {
                        val outer = FrameLayout(this@MainActivity).apply { setPadding(0, dpi(4f), 0, dpi(4f)) }
                        val card = LinearLayout(this@MainActivity).apply {
                            orientation = LinearLayout.HORIZONTAL
                            gravity = Gravity.CENTER_VERTICAL
                            background = glass(this@MainActivity, 18f)
                            setPadding(dpi(14f), dpi(12f), dpi(14f), dpi(12f))
                        }
                        val numBox = FrameLayout(this@MainActivity).apply {
                            background = roundRect(this@MainActivity, 11f, ACCENT_SOFT, Color.argb(72, 94, 234, 212))
                        }
                        val numTv = tv("", 13f, ACCENT, true).apply { gravity = Gravity.CENTER }
                        numBox.addView(numTv, FrameLayout.LayoutParams(MATCH, MATCH))
                        card.addView(numBox, LinearLayout.LayoutParams(dpi(38f), dpi(38f)).apply { marginEnd = dpi(12f) })
                        val names = LinearLayout(this@MainActivity).apply { orientation = LinearLayout.VERTICAL }
                        val arTv = tv("", 16f, TEXT, true).apply { maxLines = 1; ellipsize = TextUtils.TruncateAt.END }
                        val enTv = tv("", 11.5f, MUTED).apply { maxLines = 1; ellipsize = TextUtils.TruncateAt.END }
                        names.addView(arTv); names.addView(enTv)
                        card.addView(names, LinearLayout.LayoutParams(0, WRAP, 1f).apply { marginEnd = dpi(8f) })
                        val meta = LinearLayout(this@MainActivity).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.END }
                        val ayahTv = tv("", 11.5f, SOFT).apply { maxLines = 1 }
                        val typeTv = tv("", 10f, MUTED).apply { maxLines = 1 }
                        meta.addView(ayahTv); meta.addView(typeTv)
                        card.addView(meta)
                        outer.addView(card, FrameLayout.LayoutParams(MATCH, WRAP))
                        h = SurahHolder(numTv, arTv, enTv, ayahTv, typeTv)
                        outer.tag = h
                        row = outer
                    } else {
                        row = convertView; h = row.tag as SurahHolder
                    }
                    h.numTv.text = if (ar) arabicDigits(s.number) else s.number.toString()
                    h.arTv.text = s.displayName
                    val rev = if (s.revelationType.equals("Medinan", true)) R.string.surah_medinan else R.string.surah_meccan
                    h.enTv.text = "${s.english} · ${getString(R.string.juz_label, s.firstJuz)}"
                    h.ayahTv.text = getString(R.string.quran_ayah_count, s.ayahs.size)
                    h.typeTv.text = getString(rev)
                    row
                }
                is SearchEntry.AyahItem -> {
                    val hit = entry.hit
                    val row: View
                    val h: AyahHolder
                    if (convertView == null) {
                        val outer = FrameLayout(this@MainActivity).apply { setPadding(0, dpi(4f), 0, dpi(4f)) }
                        val card = LinearLayout(this@MainActivity).apply {
                            orientation = LinearLayout.VERTICAL
                            background = glass(this@MainActivity, 16f, Color.argb(200, 15, 28, 46), Color.argb(72, 94, 234, 212))
                            setPadding(dpi(14f), dpi(12f), dpi(14f), dpi(12f))
                        }
                        val metaTv = tv("", 11.5f, ACCENT, true).apply { maxLines = 1; ellipsize = TextUtils.TruncateAt.END }
                        val textTv = tv("", 17f, READ_TEXT).apply {
                            typeface = fontQuran
                            setLineSpacing(0f, 1.55f)
                            textDirection = View.TEXT_DIRECTION_RTL
                            maxLines = 3
                            ellipsize = TextUtils.TruncateAt.END
                        }
                        card.addView(metaTv)
                        card.addView(textTv, lp(4f))
                        outer.addView(card, FrameLayout.LayoutParams(MATCH, WRAP))
                        h = AyahHolder(metaTv, textTv)
                        outer.tag = h
                        row = outer
                    } else {
                        row = convertView; h = row.tag as AyahHolder
                    }
                    h.metaTv.text = getString(R.string.ayah_meta, hit.surahName, hit.ayah.inSurah, hit.ayah.page)
                    h.textTv.text = hit.ayah.text
                    row
                }
            }
        }
    }

    private class SurahHolder(val numTv: TextView, val arTv: TextView, val enTv: TextView, val ayahTv: TextView, val typeTv: TextView)
    private class AyahHolder(val metaTv: TextView, val textTv: TextView)

    private fun buildQuran(): View {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dpi(18f), dpi(44f), dpi(18f), dpi(96f))
        }
        val surahs = Quran.load(this)
        root.addView(tv(getString(R.string.nav_quran), 25f, TEXT, true))
        root.addView(tv(getString(R.string.quran_total, surahs.size), 12.5f, MUTED), lp(2f))

        continueBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        root.addView(continueBox, lp(12f))

        // Search bar (surah name, number, OR ayah text!)
        val searchWrap = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = roundRect(this@MainActivity, 16f, SURFACE, BORDER)
            setPadding(dpi(14f), dpi(2f), dpi(10f), dpi(2f))
        }
        searchWrap.addView(IconView(this, 7, MUTED), LinearLayout.LayoutParams(dpi(18f), dpi(18f)).apply { marginEnd = dpi(10f) })
        val searchInput = EditText(this).apply {
            hint = getString(R.string.quran_search_hint_full)
            setHintTextColor(MUTED)
            setTextColor(TEXT)
            textSize = 14f
            typeface = fontRegular
            background = null
            isSingleLine = true
            setPadding(0, dpi(11f), 0, dpi(11f))
        }
        searchWrap.addView(searchInput, LinearLayout.LayoutParams(0, WRAP, 1f))
        val clearBtn = FrameLayout(this).apply {
            visibility = View.GONE
            setPadding(dpi(8f), dpi(8f), dpi(8f), dpi(8f))
            addView(IconView(this@MainActivity, 10, MUTED), FrameLayout.LayoutParams(dpi(16f), dpi(16f), Gravity.CENTER))
            setOnClickListener { searchInput.setText("") }
        }
        searchWrap.addView(clearBtn, LinearLayout.LayoutParams(dpi(32f), dpi(32f)))
        root.addView(searchWrap, lp(12f))

        quranEmptyText = tv(
            if (Quran.loadFailed) getString(R.string.quran_load_error) else getString(R.string.no_results),
            14f, MUTED
        ).apply {
            gravity = Gravity.CENTER
            setPadding(dpi(16f), dpi(28f), dpi(16f), dpi(16f))
            visibility = if (surahs.isEmpty()) View.VISIBLE else View.GONE
        }
        root.addView(quranEmptyText)

        quranAdapter = QuranSearchAdapter(surahs.map { SearchEntry.SurahItem(it) })
        quranListView = ListView(this).apply {
            adapter = quranAdapter
            divider = ColorDrawable(Color.TRANSPARENT)
            dividerHeight = 0
            isVerticalScrollBarEnabled = false
            setSelector(android.R.color.transparent)
            setOnItemClickListener { _, _, pos, _ ->
                when (val entry = quranAdapter.getItem(pos)) {
                    is SearchEntry.SurahItem -> {
                        highlightSurah = -1; highlightAyah = -1
                        openPage(entry.surah.firstPage)
                    }
                    is SearchEntry.AyahItem -> {
                        highlightSurah = entry.hit.ayah.surah
                        highlightAyah = entry.hit.ayah.inSurah
                        openPage(entry.hit.ayah.page)
                    }
                    else -> {}
                }
            }
        }
        root.addView(quranListView, LinearLayout.LayoutParams(MATCH, 0, 1f).apply { topMargin = dpi(8f) })

        searchInput.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                val query = s?.toString().orEmpty()
                clearBtn.visibility = if (query.isEmpty()) View.GONE else View.VISIBLE
                pendingSearch?.let { handler.removeCallbacks(it) }
                val task = Runnable { runQuranSearch(query) }
                pendingSearch = task
                handler.postDelayed(task, 110L)
            }
            override fun afterTextChanged(s: Editable?) {}
        })

        renderContinue()
        return root
    }

    private fun runQuranSearch(raw: String) {
        val q = raw.trim()
        if (q.isEmpty()) {
            val all = Quran.load(this)
            quranAdapter.submit(all.map { SearchEntry.SurahItem(it) })
            quranEmptyText.text = if (Quran.loadFailed) getString(R.string.quran_load_error) else getString(R.string.no_results)
            quranEmptyText.visibility = if (all.isEmpty()) View.VISIBLE else View.GONE
            return
        }
        val surahHits = Quran.search(this, q)
        val ayahHits = Quran.searchAyahs(this, q, limit = 60)
        val entries = ArrayList<SearchEntry>()
        if (surahHits.isNotEmpty()) {
            entries.add(SearchEntry.Header(getString(R.string.search_section_surahs)))
            surahHits.forEach { entries.add(SearchEntry.SurahItem(it)) }
        }
        if (ayahHits.isNotEmpty()) {
            entries.add(SearchEntry.Header(getString(R.string.search_section_ayahs, ayahHits.size)))
            ayahHits.forEach { entries.add(SearchEntry.AyahItem(it)) }
        }
        quranAdapter.submit(entries)
        quranEmptyText.text = if (Quran.loadFailed) getString(R.string.quran_load_error) else getString(R.string.no_results)
        quranEmptyText.visibility = if (entries.isEmpty()) View.VISIBLE else View.GONE
    }

    private fun renderContinue() {
        if (!::continueBox.isInitialized) return
        continueBox.removeAllViews()
        val lastPage = prefs.getInt("q_page", -1)
        val bookmarkPage = prefs.getInt("q_bookmark", -1)
        if (lastPage < 1 && bookmarkPage < 1) return

        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        if (lastPage in 1..MUSHAF_PAGES) {
            val sName = Quran.pageSurahName(this, lastPage)
            val juz = Quran.pageJuz(this, lastPage)
            val pStr = if (currentLang() == "ar") arabicDigits(lastPage) else lastPage.toString()
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                background = roundRect(this@MainActivity, 18f, Color.argb(58, 94, 234, 212), Color.argb(110, 94, 234, 212))
                setPadding(dpi(14f), dpi(12f), dpi(14f), dpi(12f))
                setOnClickListener { highlightSurah = -1; highlightAyah = -1; openPage(lastPage) }
            }
            card.addView(tv(getString(R.string.continue_reading), 11f, ACCENT, true))
            card.addView(tv(if (sName.isNotEmpty()) "$sName · $pStr" else pStr, 15f, TEXT, true).apply {
                maxLines = 1; ellipsize = TextUtils.TruncateAt.END
            })
            card.addView(tv(getString(R.string.juz_label, juz), 11f, SOFT))
            row.addView(card, LinearLayout.LayoutParams(0, WRAP, 1f).apply {
                if (bookmarkPage in 1..MUSHAF_PAGES && bookmarkPage != lastPage) marginEnd = dpi(8f)
            })
        }
        if (bookmarkPage in 1..MUSHAF_PAGES && bookmarkPage != lastPage) {
            val pStr = if (currentLang() == "ar") arabicDigits(bookmarkPage) else bookmarkPage.toString()
            val bmCard = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_VERTICAL
                background = roundRect(this@MainActivity, 18f, SURFACE, Color.argb(130, 201, 162, 75))
                setPadding(dpi(14f), dpi(12f), dpi(14f), dpi(12f))
                setOnClickListener { highlightSurah = -1; highlightAyah = -1; openPage(bookmarkPage) }
            }
            bmCard.addView(tv(getString(R.string.bookmarked_page, pStr), 12f, Color.parseColor("#F5D78E"), true).apply {
                maxLines = 1; ellipsize = TextUtils.TruncateAt.END
            })
            bmCard.addView(tv(Quran.pageSurahName(this, bookmarkPage), 13f, TEXT, true).apply {
                maxLines = 1; ellipsize = TextUtils.TruncateAt.END
            })
            row.addView(bmCard, LinearLayout.LayoutParams(0, MATCH, 0.85f))
        }
        continueBox.addView(row, LinearLayout.LayoutParams(MATCH, WRAP))
    }

    // ---------- Screen 2: Azkar (calm middle card + thumb-zone lower counter & controls) ----------

    private fun buildAzkar(): View {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dpi(18f), dpi(44f), dpi(18f), dpi(94f))
        }
        root.addView(tv(getString(R.string.azkar), 25f, TEXT, true))

        // Segmented tabs bar
        val tabsWrap = FrostedLayout(this, 999f, SURFACE, BORDER_SOFT).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(dpi(4f), dpi(4f), dpi(4f), dpi(4f))
        }
        val labels = listOf(R.string.azkar_morning_title, R.string.azkar_evening_title, R.string.azkar_sleep_title)
        for ((idx, labelRes) in labels.withIndex()) {
            val tab = tv(getString(labelRes), 13f, TEXT, true).apply {
                gravity = Gravity.CENTER
                setPadding(dpi(8f), dpi(9f), dpi(8f), dpi(9f))
                setOnClickListener { azkarTab = idx; renderAzkar() }
            }
            azkarTabs.add(tab)
            tabsWrap.addView(tab, LinearLayout.LayoutParams(0, WRAP, 1f))
        }
        root.addView(tabsWrap, lp(12f))

        // Middle: calm spacious zikr reading card filling available space
        val card = FrostedLayout(this, 24f, SURFACE, BORDER_SOFT).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dpi(20f), dpi(20f), dpi(20f), dpi(20f))
            setOnClickListener { azkarTap(it) }
        }
        azkarScroll = ScrollView(this).apply {
            isVerticalScrollBarEnabled = false
            isFillViewport = true
        }
        val textCenter = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
        }
        azkarText = tv("", 20f, READ_TEXT).apply {
            setLineSpacing(0f, 1.9f)
            gravity = Gravity.CENTER
            textDirection = View.TEXT_DIRECTION_RTL
        }
        textCenter.addView(azkarText, LinearLayout.LayoutParams(MATCH, WRAP))
        azkarScroll.addView(textCenter)
        card.addView(azkarScroll, LinearLayout.LayoutParams(MATCH, 0, 1f))

        azkarDoneView = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            visibility = View.GONE
            addView(tv(getString(R.string.azkar_done), 22f, ACCENT, true).apply { gravity = Gravity.CENTER })
            addView(actionPill(getString(R.string.azkar_restart)) { azkarRestart() },
                LinearLayout.LayoutParams(WRAP, WRAP).apply { topMargin = dpi(20f) })
        }
        card.addView(azkarDoneView, LinearLayout.LayoutParams(MATCH, 0, 1f))
        root.addView(card, LinearLayout.LayoutParams(MATCH, 0, 1f).apply { topMargin = dpi(14f) })

        // Bottom thumb-zone dock: progress, big tap counter, and Prev / Next buttons down low!
        azkarActiveDock = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dpi(14f), 0, 0)
        }
        val progMeta = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        azkarRemainText = tv("", 12f, SOFT, true)
        progMeta.addView(azkarRemainText, LinearLayout.LayoutParams(0, WRAP, 1f))
        azkarLifeText = tv("", 11.5f, MUTED)
        progMeta.addView(azkarLifeText)
        azkarActiveDock.addView(progMeta)

        azkarProgressBar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            progressTintList = ColorStateList.valueOf(ACCENT)
            progressBackgroundTintList = ColorStateList.valueOf(white(26))
        }
        azkarActiveDock.addView(azkarProgressBar, LinearLayout.LayoutParams(MATCH, dpi(5f)).apply { topMargin = dpi(6f) })

        // Big comfortable counter & tap button positioned right where the thumb naturally rests
        val controlsRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        azkarPrevBtn = actionPill(getString(R.string.azkar_prev), filled = false) { azkarPrev() }
        controlsRow.addView(azkarPrevBtn, LinearLayout.LayoutParams(WRAP, WRAP).apply { marginEnd = dpi(10f) })

        azkarCountBtn = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            background = pill(this@MainActivity, ACCENT, ACCENT)
            setPadding(dpi(18f), dpi(11f), dpi(18f), dpi(11f))
            setOnClickListener { azkarTap(it) }
        }
        azkarCountNum = tv("0 / 1", 22f, BG, true).apply {
            gravity = Gravity.CENTER
            layoutDirection = View.LAYOUT_DIRECTION_LTR
        }
        azkarCountBtn.addView(azkarCountNum)
        azkarCountBtn.addView(tv(getString(R.string.azkar_tap_short), 10.5f, Color.argb(205, 6, 11, 22), true).apply { gravity = Gravity.CENTER })
        controlsRow.addView(azkarCountBtn, LinearLayout.LayoutParams(0, WRAP, 1f))

        azkarSkipBtn = actionPill(getString(R.string.azkar_skip), filled = false) { azkarSkip() }
        controlsRow.addView(azkarSkipBtn, LinearLayout.LayoutParams(WRAP, WRAP).apply { marginStart = dpi(10f) })

        azkarActiveDock.addView(controlsRow, lp(12f))
        root.addView(azkarActiveDock)

        renderAzkar()
        return root
    }

    private fun azkarKind(): String = when (azkarTab) { 1 -> "e"; 2 -> "s"; else -> "m" }
    private fun azkarTrackerKey(): String = when (azkarTab) { 1 -> "evening"; 2 -> "sleep"; else -> "morning" }
    private fun currentAzkarList(): List<Zikr> = when (azkarTab) { 1 -> EVENING_AZKAR; 2 -> SLEEP_AZKAR; else -> MORNING_AZKAR }

    private fun azkarPos(kind: String): Pair<Int, Int> {
        if (prefs.getString("az_day_$kind", "") != today()) {
            prefs.edit().putString("az_day_$kind", today()).putInt("az_idx_$kind", 0).putInt("az_cnt_$kind", 0).apply()
        }
        return prefs.getInt("az_idx_$kind", 0) to prefs.getInt("az_cnt_$kind", 0)
    }

    private fun azkarSave(kind: String, idx: Int, cnt: Int) {
        prefs.edit().putInt("az_idx_$kind", idx).putInt("az_cnt_$kind", cnt).apply()
    }

    private fun azkarTap(view: View) {
        val kind = azkarKind()
        val list = currentAzkarList()
        val (idx, cnt) = azkarPos(kind)
        if (idx >= list.size) return
        val life = prefs.getInt("azl_${kind}_$idx", 0)
        val next = cnt + 1
        val completedZikr = next >= list[idx].count
        val editor = prefs.edit().putInt("azl_${kind}_$idx", life + 1)
        if (completedZikr) {
            editor.putInt("az_idx_$kind", idx + 1).putInt("az_cnt_$kind", 0)
            if (idx + 1 >= list.size) editor.putBoolean("z_${today()}_${azkarTrackerKey()}", true)
            view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
        } else {
            editor.putInt("az_idx_$kind", idx).putInt("az_cnt_$kind", next)
            view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
        }
        editor.apply()
        renderAzkar()
        refreshDots()
    }

    private fun azkarPrev() {
        val kind = azkarKind()
        val (idx, _) = azkarPos(kind)
        if (idx > 0) azkarSave(kind, idx - 1, 0)
        renderAzkar()
    }

    private fun azkarSkip() {
        val kind = azkarKind()
        val list = currentAzkarList()
        val (idx, _) = azkarPos(kind)
        if (idx < list.size) {
            val nextIdx = idx + 1
            val editor = prefs.edit().putInt("az_idx_$kind", nextIdx).putInt("az_cnt_$kind", 0)
            if (nextIdx >= list.size) editor.putBoolean("z_${today()}_${azkarTrackerKey()}", true)
            editor.apply()
        }
        renderAzkar()
        refreshDots()
    }

    private fun azkarRestart() {
        azkarSave(azkarKind(), 0, 0)
        renderAzkar()
    }

    private fun actionPill(label: String, filled: Boolean = true, onClick: () -> Unit): TextView =
        tv(label, 13f, if (filled) BG else TEXT, true).apply {
            gravity = Gravity.CENTER
            maxLines = 1
            background = if (filled) pill(this@MainActivity, ACCENT, ACCENT) else pill(this@MainActivity, SURFACE, BORDER)
            setPaddingRelative(dpi(16f), dpi(11f), dpi(16f), dpi(11f))
            setOnClickListener { onClick() }
        }

    private fun renderAzkar() {
        if (!::azkarText.isInitialized) return
        for ((idx, tab) in azkarTabs.withIndex()) {
            val sel = idx == azkarTab
            tab.background = if (sel) pill(this, ACCENT, ACCENT) else null
            tab.setTextColor(if (sel) BG else SOFT)
        }
        val kind = azkarKind()
        val list = currentAzkarList()
        val (idx, cnt) = azkarPos(kind)
        val done = idx >= list.size
        azkarScroll.visibility = if (done) View.GONE else View.VISIBLE
        azkarDoneView.visibility = if (done) View.VISIBLE else View.GONE
        azkarActiveDock.visibility = if (done) View.GONE else View.VISIBLE
        if (!done) {
            val z = list[idx]
            azkarText.text = z.text
            azkarScroll.scrollTo(0, 0)
            azkarProgressBar.max = list.size
            azkarProgressBar.progress = idx
            azkarRemainText.text = getString(R.string.azkar_remaining, (list.size - idx).coerceAtLeast(0), list.size)
            azkarLifeText.text = getString(R.string.life_count, prefs.getInt("azl_${kind}_$idx", 0))
            azkarCountNum.text = getString(R.string.tap_count, cnt, z.count)
            azkarPrevBtn.isEnabled = idx > 0
            azkarPrevBtn.alpha = if (idx > 0) 1f else 0.4f
        }
    }

    // ---------- Screen 3: Qibla ----------

    private fun buildQibla(): View {
        val (sv, col) = page()
        col.gravity = Gravity.CENTER_HORIZONTAL
        col.addView(tv(getString(R.string.nav_qibla), 25f, TEXT, true).apply { gravity = Gravity.CENTER })
        qiblaStatus = tv("", 14f, ACCENT, true).apply { gravity = Gravity.CENTER; visibility = View.INVISIBLE }
        col.addView(qiblaStatus, lp(10f))
        val compassCard = FrostedLayout(this, 999f, SURFACE, BORDER_SOFT).apply {
            gravity = Gravity.CENTER
            setPadding(dpi(12f), dpi(12f), dpi(12f), dpi(12f))
        }
        compass = CompassView(this).apply { setLabelTypeface(fontBold) }
        compassCard.addView(compass, LinearLayout.LayoutParams(dpi(268f), dpi(268f)))
        col.addView(compassCard, LinearLayout.LayoutParams(dpi(292f), dpi(292f)).apply { topMargin = dpi(10f) })
        qiblaText = tv("", 20f, TEXT, true).apply { gravity = Gravity.CENTER }
        col.addView(qiblaText, lp(18f))
        qiblaHint = tv(getString(R.string.qibla_hint), 13f, MUTED).apply { gravity = Gravity.CENTER }
        col.addView(qiblaHint, lp(8f))
        col.addView(actionPill(getString(R.string.settings_city_btn), filled = false) { showCityPicker() },
            LinearLayout.LayoutParams(WRAP, WRAP).apply { topMargin = dpi(20f) })
        return sv
    }

    // ---------- Screen 4: Tasbih ----------

    private fun buildTasbih(): View {
        val (sv, col) = page()
        col.gravity = Gravity.CENTER_HORIZONTAL
        col.addView(tv(getString(R.string.tasbih_title), 25f, TEXT, true).apply { gravity = Gravity.CENTER })

        val phraseScroll = HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false }
        val phraseRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        for ((idx, phrase) in TASBIH_PHRASES.withIndex()) {
            val chip = tv(phrase, 13f, SOFT, true).apply {
                setPadding(dpi(14f), dpi(8f), dpi(14f), dpi(8f))
                setOnClickListener {
                    tasbihPhraseIdx = idx
                    prefs.edit().putInt("tasbih_phrase", idx).apply()
                    refreshTasbih()
                }
            }
            tasbihPhraseViews.add(chip)
            phraseRow.addView(chip, LinearLayout.LayoutParams(WRAP, WRAP).apply { marginEnd = dpi(8f) })
        }
        phraseScroll.addView(phraseRow)
        col.addView(phraseScroll, LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dpi(14f) })

        tasbihPhraseText = tv(TASBIH_PHRASES[tasbihPhraseIdx], 20f, ACCENT, true).apply {
            gravity = Gravity.CENTER; textDirection = View.TEXT_DIRECTION_RTL
        }
        col.addView(tasbihPhraseText, lp(16f))

        val targetRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER }
        for ((idx, t) in TASBIH_TARGETS.withIndex()) {
            val lbl = if (t == 0) getString(R.string.tasbih_target_unlimited) else t.toString()
            val chip = tv(lbl, 12f, SOFT, true).apply {
                gravity = Gravity.CENTER; minWidth = dpi(50f)
                setPadding(dpi(12f), dpi(7f), dpi(12f), dpi(7f))
                setOnClickListener {
                    tasbihTargetIdx = idx
                    prefs.edit().putInt("tasbih_target_idx", idx).apply()
                    refreshTasbih()
                }
            }
            tasbihTargetViews.add(chip)
            targetRow.addView(chip, LinearLayout.LayoutParams(WRAP, WRAP).apply { if (idx < TASBIH_TARGETS.lastIndex) marginEnd = dpi(8f) })
        }
        col.addView(targetRow, lp(12f))

        val ringContainer = FrameLayout(this)
        tasbihRing = RingView(this, ACCENT, 6f)
        ringContainer.addView(tasbihRing, FrameLayout.LayoutParams(dpi(248f), dpi(248f), Gravity.CENTER))
        val circle = FrostedLayout(this, 999f, SURFACE, BORDER).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
            setOnClickListener { addTasbih(it) }
        }
        tasbihText = tv("0", 58f, TEXT).apply { typeface = fontLight; gravity = Gravity.CENTER }
        circle.addView(tasbihText, LinearLayout.LayoutParams(WRAP, WRAP))
        tasbihTotalText = tv("", 12f, MUTED).apply { gravity = Gravity.CENTER }
        circle.addView(tasbihTotalText, LinearLayout.LayoutParams(WRAP, WRAP).apply { topMargin = dpi(2f) })
        ringContainer.addView(circle, FrameLayout.LayoutParams(dpi(220f), dpi(220f), Gravity.CENTER))
        col.addView(ringContainer, LinearLayout.LayoutParams(dpi(252f), dpi(252f)).apply { topMargin = dpi(18f) })

        col.addView(tv(getString(R.string.tasbih_hint), 12f, MUTED).apply { gravity = Gravity.CENTER }, lp(14f))
        col.addView(actionPill(getString(R.string.tasbih_reset), filled = false) { confirmResetTasbih() },
            LinearLayout.LayoutParams(WRAP, WRAP).apply { topMargin = dpi(16f) })
        return sv
    }

    private fun refreshTasbih() {
        if (!::tasbihText.isInitialized) return
        val count = prefs.getInt("tasbih", 0)
        val total = prefs.getInt("tasbih_total", count)
        val target = TASBIH_TARGETS[tasbihTargetIdx]
        tasbihPhraseText.text = TASBIH_PHRASES[tasbihPhraseIdx]
        tasbihText.text = count.toString()
        tasbihTotalText.text = getString(R.string.life_count, total)
        tasbihRing.progress = if (target > 0) ((count % target).let { if (it == 0 && count > 0) target else it } * 100 / target) else 100
        for ((idx, chip) in tasbihPhraseViews.withIndex()) {
            val sel = idx == tasbihPhraseIdx
            chip.background = if (sel) pill(this, ACCENT, ACCENT) else pill(this, SURFACE, BORDER_SOFT)
            chip.setTextColor(if (sel) BG else SOFT)
        }
        for ((idx, chip) in tasbihTargetViews.withIndex()) {
            val sel = idx == tasbihTargetIdx
            chip.background = if (sel) pill(this, ACCENT_SOFT, ACCENT) else pill(this, SURFACE, BORDER_SOFT)
            chip.setTextColor(if (sel) ACCENT else SOFT)
        }
    }

    private fun addTasbih(view: View) {
        val next = prefs.getInt("tasbih", 0) + 1
        val total = prefs.getInt("tasbih_total", next - 1) + 1
        prefs.edit().putInt("tasbih", next).putInt("tasbih_total", total).apply()
        val target = TASBIH_TARGETS[tasbihTargetIdx]
        view.performHapticFeedback(if (target > 0 && next % target == 0) HapticFeedbackConstants.LONG_PRESS else HapticFeedbackConstants.KEYBOARD_TAP)
        refreshTasbih()
    }

    private fun confirmResetTasbih() {
        if (prefs.getInt("tasbih", 0) == 0) return
        AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setMessage(R.string.tasbih_reset_confirm)
            .setPositiveButton(R.string.tasbih_reset) { _, _ -> prefs.edit().putInt("tasbih", 0).apply(); refreshTasbih() }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    // ---------- Screen 5: Settings (includes Prayer Notifications toggle + test!) ----------

    private fun buildSettings(): View {
        val (sv, col) = page()
        col.addView(tv(getString(R.string.nav_settings), 25f, TEXT, true))

        // Prayer notifications card
        val notifCard = FrostedLayout(this, 20f, SURFACE, BORDER_SOFT).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dpi(16f), dpi(16f), dpi(16f), dpi(16f))
        }
        val notifHead = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        notifHead.addView(IconView(this, 8, ACCENT), LinearLayout.LayoutParams(dpi(19f), dpi(19f)).apply { marginEnd = dpi(10f) })
        notifHead.addView(tv(getString(R.string.settings_notif), 14.5f, TEXT, true), LinearLayout.LayoutParams(0, WRAP, 1f))
        settingsNotifPill = tv("", 12f, BG, true).apply {
            gravity = Gravity.CENTER
            setPadding(dpi(14f), dpi(6f), dpi(14f), dpi(6f))
            setOnClickListener { togglePrayerNotifications() }
        }
        notifHead.addView(settingsNotifPill)
        notifCard.addView(notifHead)
        notifCard.addView(tv(getString(R.string.settings_notif_desc), 12f, MUTED).apply { setPaddingRelative(0, dpi(6f), 0, 0) })
        notifCard.addView(actionPill(getString(R.string.notif_test_btn), filled = false) { testPrayerNotification() },
            LinearLayout.LayoutParams(WRAP, WRAP).apply { topMargin = dpi(10f) })
        col.addView(notifCard, lp(14f))

        // Language
        val langCard = FrostedLayout(this, 20f, SURFACE, BORDER_SOFT).apply {
            orientation = LinearLayout.VERTICAL; setPadding(dpi(16f), dpi(16f), dpi(16f), dpi(16f))
        }
        langCard.addView(tv(getString(R.string.settings_lang), 14f, SOFT, true))
        val langRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        langRow.addView(langChoice("ar", "عربي"), LinearLayout.LayoutParams(0, WRAP, 1f).apply { marginEnd = dpi(8f) })
        langRow.addView(langChoice("en", "English"), LinearLayout.LayoutParams(0, WRAP, 1f))
        langCard.addView(langRow, lp(10f))
        col.addView(langCard, lp(12f))

        // Calculation Method
        val methodCard = FrostedLayout(this, 20f, SURFACE, BORDER_SOFT).apply {
            orientation = LinearLayout.VERTICAL; setPadding(dpi(16f), dpi(16f), dpi(16f), dpi(16f))
            setOnClickListener { showMethodPicker() }
        }
        methodCard.addView(tv(getString(R.string.settings_method), 14f, SOFT, true))
        settingsMethodSummary = tv("", 14f, ACCENT, true).apply { setPaddingRelative(0, dpi(6f), 0, 0) }
        methodCard.addView(settingsMethodSummary)
        col.addView(methodCard, lp(12f))

        // Time Format
        val tfCard = FrostedLayout(this, 20f, SURFACE, BORDER_SOFT).apply {
            orientation = LinearLayout.VERTICAL; setPadding(dpi(16f), dpi(16f), dpi(16f), dpi(16f))
        }
        tfCard.addView(tv(getString(R.string.settings_time_format), 14f, SOFT, true))
        val tfRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val is12h = prefs.getBoolean("use_12h", true)
        tfRow.addView(timeFormatChoice(true, getString(R.string.time_12h), is12h), LinearLayout.LayoutParams(0, WRAP, 1f).apply { marginEnd = dpi(8f) })
        tfRow.addView(timeFormatChoice(false, getString(R.string.time_24h), !is12h), LinearLayout.LayoutParams(0, WRAP, 1f))
        tfCard.addView(tfRow, lp(10f))
        col.addView(tfCard, lp(12f))

        // Location
        val locCard = FrostedLayout(this, 20f, SURFACE, BORDER_SOFT).apply {
            orientation = LinearLayout.VERTICAL; setPadding(dpi(16f), dpi(16f), dpi(16f), dpi(16f))
        }
        locCard.addView(tv(getString(R.string.settings_location_title), 14f, SOFT, true))
        settingsLocationValue = tv("", 14f, ACCENT, true).apply { setPaddingRelative(0, dpi(6f), 0, 0) }
        locCard.addView(settingsLocationValue)
        locCard.addView(tv(getString(R.string.settings_location), 12f, MUTED).apply { setPaddingRelative(0, dpi(4f), 0, 0) })
        val locBtns = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        locBtns.addView(actionPill(getString(R.string.settings_gps_btn), filled = true) { requestGpsFromSettings() },
            LinearLayout.LayoutParams(0, WRAP, 1f).apply { marginEnd = dpi(8f) })
        locBtns.addView(actionPill(getString(R.string.settings_city_btn), filled = false) { showCityPicker() },
            LinearLayout.LayoutParams(0, WRAP, 1f))
        locCard.addView(locBtns, lp(12f))
        col.addView(locCard, lp(12f))

        // About
        val aboutCard = FrostedLayout(this, 20f, SURFACE, BORDER_SOFT).apply {
            orientation = LinearLayout.VERTICAL; setPadding(dpi(16f), dpi(16f), dpi(16f), dpi(16f))
        }
        aboutCard.addView(tv(getString(R.string.settings_about), 14f, SOFT, true))
        aboutCard.addView(tv(getString(R.string.settings_about_text), 12.5f, MUTED).apply { setPaddingRelative(0, dpi(6f), 0, 0) })
        col.addView(aboutCard, lp(12f))

        refreshSettingsSummary()
        return sv
    }

    private fun togglePrayerNotifications() {
        val next = !PrayerNotifier.isEnabled(this)
        if (next && Build.VERSION.SDK_INT >= 33 && !PrayerNotifier.hasNotificationPermission(this)) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), REQ_NOTIF)
            return
        }
        PrayerNotifier.setEnabled(this, next)
        refreshSettingsSummary()
    }

    private fun testPrayerNotification() {
        if (Build.VERSION.SDK_INT >= 33 && !PrayerNotifier.hasNotificationPermission(this)) {
            pendingTestNotif = true
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), REQ_NOTIF)
            return
        }
        PrayerNotifier.showPrayerNotification(this, "fajr", test = true)
    }

    private fun refreshSettingsSummary() {
        if (::settingsLocationValue.isInitialized) settingsLocationValue.text = locationLabel()
        if (::settingsMethodSummary.isInitialized) settingsMethodSummary.text = methodLabel(currentMethod())
        if (::settingsNotifPill.isInitialized) {
            val on = PrayerNotifier.isEnabled(this) && PrayerNotifier.hasNotificationPermission(this)
            settingsNotifPill.text = getString(if (on) R.string.notif_on else R.string.notif_off)
            settingsNotifPill.background = if (on) pill(this, ACCENT, ACCENT) else pill(this, white(18), BORDER_SOFT)
            settingsNotifPill.setTextColor(if (on) BG else MUTED)
        }
    }

    private fun langChoice(code: String, label: String): TextView {
        val selected = currentLang() == code
        return tv(label, 14f, if (selected) BG else TEXT, true).apply {
            gravity = Gravity.CENTER; setPadding(0, dpi(11f), 0, dpi(11f))
            background = if (selected) pill(this@MainActivity, ACCENT, ACCENT) else pill(this@MainActivity, white(16), BORDER_SOFT)
            setOnClickListener { switchLang(code) }
        }
    }

    private fun timeFormatChoice(use12h: Boolean, label: String, selected: Boolean): TextView =
        tv(label, 14f, if (selected) BG else TEXT, true).apply {
            gravity = Gravity.CENTER; setPadding(0, dpi(11f), 0, dpi(11f))
            background = if (selected) pill(this@MainActivity, ACCENT, ACCENT) else pill(this@MainActivity, white(16), BORDER_SOFT)
            setOnClickListener {
                if (prefs.getBoolean("use_12h", true) == use12h) return@setOnClickListener
                prefs.edit().putBoolean("use_12h", use12h).apply()
                recreate()
            }
        }

    private fun currentMethod(): PrayerCalc.Method =
        PrayerCalc.Method.fromId(prefs.getString("calc_method", PrayerCalc.Method.EGYPT.id))

    private fun methodLabel(m: PrayerCalc.Method): String = getString(
        when (m) {
            PrayerCalc.Method.EGYPT -> R.string.method_egypt
            PrayerCalc.Method.UMM_AL_QURA -> R.string.method_makkah
            PrayerCalc.Method.MWL -> R.string.method_mwl
            PrayerCalc.Method.ISNA -> R.string.method_isna
            PrayerCalc.Method.KARACHI -> R.string.method_karachi
        }
    )

    private fun showMethodPicker() {
        val methods = PrayerCalc.Method.values()
        val names = methods.map { methodLabel(it) }.toTypedArray()
        AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle(R.string.settings_method)
            .setSingleChoiceItems(names, methods.indexOf(currentMethod()).coerceAtLeast(0)) { d, w ->
                prefs.edit().putString("calc_method", methods[w].id).apply()
                computeTimes()
                PrayerNotifier.scheduleNext(this)
                refreshSettingsSummary()
                d.dismiss()
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun showCityPicker() {
        val ar = currentLang() == "ar"
        val names = PrayerCalc.CITIES.map { if (ar) it.nameAr else it.nameEn }.toTypedArray()
        AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle(R.string.choose_city_title)
            .setSingleChoiceItems(names, if (locationMode == "city") cityIndex else -1) { d, w ->
                cancelPendingLocation()
                cityIndex = w; locationMode = "city"
                val city = PrayerCalc.CITIES[w]
                lat = city.lat; lng = city.lng; locationTz = TimeZone.getTimeZone(city.tzId)
                prefs.edit().putString("loc_mode", "city").putInt("loc_city_idx", w)
                    .putFloat("loc_lat", lat.toFloat()).putFloat("loc_lng", lng.toFloat()).apply()
                computeTimes()
                PrayerNotifier.scheduleNext(this)
                refreshSettingsSummary()
                d.dismiss()
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun requestGpsFromSettings() {
        if (!hasLocationPermission()) {
            requestPermissions(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION), REQ_LOCATION)
            return
        }
        refreshLocation(userInitiated = true)
    }

    // ---------- Screen 6: Pure Full-Screen Madinah Mushaf Reader ----------

    private fun paperColor(): Int = if (readerNight) PAPER_DARK else PAPER_LIGHT

    private fun buildReader(): View {
        val root = FrameLayout(this)

        // Full-bleed paper filling the entire screen edge-to-edge (exact match to printed Mushaf photo)
        readerPaper = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(paperColor())
            setPadding(dpi(14f), dpi(34f), dpi(14f), dpi(10f))
        }
        pageBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }

        val gestureDetector = GestureDetector(this, object : GestureDetector.SimpleOnGestureListener() {
            override fun onFling(e1: MotionEvent?, e2: MotionEvent, velocityX: Float, velocityY: Float): Boolean {
                val s = e1 ?: return false
                val dx = e2.x - s.x; val dy = e2.y - s.y
                if (abs(dx) > dpi(56f) && abs(dx) > abs(dy) * 1.4f && abs(velocityX) > 250f) {
                    if (dx > 0) changePage(1) else changePage(-1)
                    return true
                }
                return false
            }

            override fun onSingleTapConfirmed(e: MotionEvent): Boolean {
                readerControlsVisible = !readerControlsVisible
                updateReaderOverlayVisibility()
                return true
            }
        })

        readerScroll = object : ScrollView(this) {
            override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
                gestureDetector.onTouchEvent(ev)
                return super.dispatchTouchEvent(ev)
            }
        }.apply {
            isVerticalScrollBarEnabled = false
            isFillViewport = true
            addView(pageBox)
        }
        readerPaper.addView(readerScroll, LinearLayout.LayoutParams(MATCH, 0, 1f))

        // Subtle quiet page number at bottom center (tappable to jump to any page)
        pageNum = tv("", 12f, MARKER_STROKE_LIGHT, true).apply {
            gravity = Gravity.CENTER
            setPadding(dpi(14f), dpi(4f), dpi(14f), dpi(2f))
            setOnClickListener { showJumpPageDialog() }
        }
        readerPaper.addView(pageNum, LinearLayout.LayoutParams(MATCH, WRAP))
        root.addView(readerPaper, FrameLayout.LayoutParams(MATCH, MATCH))

        // Simple minimal floating bookmark button — always accessible in the corner while reading
        readerBookmarkFloat = tv("☆", 20f, MARKER_STROKE_LIGHT, true).apply {
            gravity = Gravity.CENTER
            setOnClickListener { toggleBookmark() }
        }
        root.addView(readerBookmarkFloat, FrameLayout.LayoutParams(dpi(42f), dpi(42f), Gravity.TOP or Gravity.END).apply {
            topMargin = dpi(34f); marginEnd = dpi(10f)
        })

        // Floating top controls (hidden by default; single tap anywhere on page toggles them)
        val top = FrostedLayout(this, 0f, NAV_BG, BORDER_SOFT).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dpi(12f), dpi(36f), dpi(12f), dpi(10f))
            visibility = View.GONE
        }
        val titleRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        titleRow.addView(tv(getString(R.string.back), 13f, TEXT, true).apply {
            setPaddingRelative(dpi(12f), dpi(7f), dpi(12f), dpi(7f))
            background = pill(this@MainActivity, white(18), BORDER_SOFT)
            setOnClickListener { showScreen(SCREEN_QURAN) }
        })
        val mid = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER; setPadding(dpi(8f), 0, dpi(8f), 0) }
        readerTopTitle = tv(getString(R.string.mushaf_title), 16f, ACCENT, true).apply {
            gravity = Gravity.CENTER; maxLines = 1; ellipsize = TextUtils.TruncateAt.END
        }
        readerTopSub = tv("", 11f, MUTED).apply { gravity = Gravity.CENTER; maxLines = 1 }
        mid.addView(readerTopTitle); mid.addView(readerTopSub)
        titleRow.addView(mid, LinearLayout.LayoutParams(0, WRAP, 1f))
        readerBookmarkBtn = tv("☆", 16f, TEXT, true).apply {
            gravity = Gravity.CENTER; setPadding(dpi(11f), dpi(5f), dpi(11f), dpi(5f))
            background = pill(this@MainActivity, white(18), BORDER_SOFT)
            setOnClickListener { toggleBookmark() }
        }
        titleRow.addView(readerBookmarkBtn)
        top.addView(titleRow)

        val toolsRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER }
        readerNightBtn = tv(if (readerNight) "☀" else "☾", 14f, TEXT, true).apply {
            gravity = Gravity.CENTER; setPadding(dpi(14f), dpi(5f), dpi(14f), dpi(5f))
            background = pill(this@MainActivity, white(18), BORDER_SOFT)
            setOnClickListener { toggleReaderNight() }
        }
        toolsRow.addView(readerNightBtn, LinearLayout.LayoutParams(WRAP, WRAP).apply { marginEnd = dpi(8f) })
        toolsRow.addView(sizeButton("A−", -2f), LinearLayout.LayoutParams(WRAP, WRAP).apply { marginEnd = dpi(8f) })
        toolsRow.addView(sizeButton("A+", 2f))
        top.addView(toolsRow, lp(8f))
        readerTopBar = top
        root.addView(top, FrameLayout.LayoutParams(MATCH, WRAP, Gravity.TOP))

        // Floating bottom controls (hidden by default; single tap toggles them)
        val bottom = FrostedLayout(this, 24f, NAV_BG, BORDER).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            setPadding(dpi(10f), dpi(8f), dpi(10f), dpi(8f))
            visibility = View.GONE
        }
        bottom.addView(pageButton(getString(R.string.prev_page), -1), LinearLayout.LayoutParams(0, WRAP, 1f))
        bottom.addView(pageButton(getString(R.string.wird_add), 0), LinearLayout.LayoutParams(0, WRAP, 1f).apply { marginStart = dpi(6f) })
        bottom.addView(pageButton(getString(R.string.next_page), 1), LinearLayout.LayoutParams(0, WRAP, 1f).apply { marginStart = dpi(6f) })
        readerBottomBar = bottom
        root.addView(bottom, FrameLayout.LayoutParams(MATCH, WRAP, Gravity.BOTTOM).apply {
            bottomMargin = dpi(12f); leftMargin = dpi(12f); rightMargin = dpi(12f)
        })
        return root
    }

    private fun updateReaderOverlayVisibility() {
        val v = if (readerControlsVisible) View.VISIBLE else View.GONE
        if (::readerTopBar.isInitialized) readerTopBar.visibility = v
        if (::readerBottomBar.isInitialized) readerBottomBar.visibility = v
        if (::readerBookmarkFloat.isInitialized) {
            readerBookmarkFloat.visibility = if (readerControlsVisible) View.GONE else View.VISIBLE
        }
    }

    private fun pageButton(label: String, delta: Int): TextView = tv(label, 14f, TEXT, true).apply {
        gravity = Gravity.CENTER; setPaddingRelative(dpi(8f), dpi(10f), dpi(8f), dpi(10f))
        background = pill(this@MainActivity, white(18), BORDER_SOFT)
        setOnClickListener { if (delta == 0) addWird(10) else changePage(delta) }
    }

    private fun sizeButton(label: String, delta: Float): TextView = tv(label, 12f, TEXT, true).apply {
        setPaddingRelative(dpi(11f), dpi(6f), dpi(11f), dpi(6f))
        background = pill(this@MainActivity, white(18), BORDER_SOFT)
        setOnClickListener { changeReaderSize(delta) }
    }

    private fun toggleReaderNight() {
        readerNight = !readerNight
        prefs.edit().putBoolean("q_night", readerNight).apply()
        readerNightBtn.text = if (readerNight) "☀" else "☾"
        readerPaper.setBackgroundColor(paperColor())
        updateSystemBarIcons()
        renderPage()
    }

    private fun toggleBookmark() {
        val current = prefs.getInt("q_bookmark", -1)
        if (current == readerPage) {
            prefs.edit().remove("q_bookmark").apply()
            Toast.makeText(this, R.string.bookmark_removed, Toast.LENGTH_SHORT).show()
        } else {
            prefs.edit().putInt("q_bookmark", readerPage).apply()
            Toast.makeText(this, R.string.bookmark_saved, Toast.LENGTH_SHORT).show()
        }
        updateBookmarkIcon()
    }

    private fun updateBookmarkIcon() {
        val saved = prefs.getInt("q_bookmark", -1) == readerPage
        if (::readerBookmarkBtn.isInitialized) {
            readerBookmarkBtn.text = if (saved) "★" else "☆"
            readerBookmarkBtn.setTextColor(if (saved) Color.parseColor("#F5D78E") else TEXT)
        }
        if (::readerBookmarkFloat.isInitialized) {
            readerBookmarkFloat.text = if (saved) "★" else "☆"
            if (readerNight) {
                readerBookmarkFloat.background = circleDrawable(this, Color.argb(180, 15, 23, 42), Color.argb(120, 201, 162, 75))
                readerBookmarkFloat.setTextColor(if (saved) Color.parseColor("#F5D78E") else Color.parseColor("#C9D6EE"))
            } else {
                readerBookmarkFloat.background = circleDrawable(
                    this,
                    if (saved) Color.argb(235, 255, 240, 238) else Color.argb(190, 243, 236, 218),
                    if (saved) Mushaf.RED else Color.argb(120, 93, 79, 53)
                )
                readerBookmarkFloat.setTextColor(if (saved) Mushaf.RED else MARKER_STROKE_LIGHT)
            }
        }
    }

    private fun showJumpPageDialog() {
        val input = EditText(this).apply {
            inputType = InputType.TYPE_CLASS_NUMBER
            hint = "1–604"
            setText(readerPage.toString())
            setSelection(text.length)
            gravity = Gravity.CENTER
            setPadding(dpi(16f), dpi(12f), dpi(16f), dpi(12f))
        }
        AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle(R.string.jump_page_title)
            .setView(input)
            .setPositiveButton(R.string.jump_page_go) { _, _ ->
                input.text.toString().trim().toIntOrNull()?.let {
                    highlightSurah = -1; highlightAyah = -1
                    openPage(it.coerceIn(1, MUSHAF_PAGES))
                }
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun openPage(page: Int) {
        readerPage = page.coerceIn(1, MUSHAF_PAGES)
        readerControlsVisible = false
        updateReaderOverlayVisibility()
        prefs.edit().putInt("q_page", readerPage).apply()
        renderPage()
        showScreen(SCREEN_READER)
    }

    private fun changePage(delta: Int) {
        val target = (readerPage + delta).coerceIn(1, MUSHAF_PAGES)
        if (target == readerPage) return
        highlightSurah = -1; highlightAyah = -1
        readerPage = target
        prefs.edit().putInt("q_page", readerPage).apply()
        renderPage()
    }

    private fun changeReaderSize(delta: Float) {
        readerSize = (readerSize + delta).coerceIn(16f, 30f)
        prefs.edit().putFloat("q_size", readerSize).apply()
        renderPage()
    }

    private fun renderPage() {
        if (!::pageBox.isInitialized) return
        pageBox.removeAllViews()
        val ayahs = Quran.pageAyahs(this, readerPage)
        val surahs = Quran.load(this)
        val ink = if (readerNight) PAPER_DARK_INK else PAPER_LIGHT_INK
        val bannerBg = if (readerNight) PAPER_DARK_BANNER else PAPER_LIGHT_BANNER
        val borderColor = if (readerNight) GOLD_DARK else GOLD_LIGHT
        val markerStroke = if (readerNight) MARKER_STROKE_DARK else MARKER_STROKE_LIGHT
        val markerFill = if (readerNight) MARKER_FILL_DARK else MARKER_FILL_LIGHT
        val allahColor = if (readerNight) Mushaf.RED_DARK else Mushaf.RED
        val hlBg = if (readerNight) HIGHLIGHT_DARK else HIGHLIGHT_LIGHT

        if (ayahs.isEmpty()) {
            pageBox.addView(tv(getString(R.string.quran_load_error), 15f, ink).apply { gravity = Gravity.CENTER }, lp(24f))
            readerTopTitle.text = getString(R.string.mushaf_title)
            readerTopSub.text = ""
        } else {
            val first = ayahs.first()
            readerTopTitle.text = surahs.getOrNull(first.surah - 1)?.displayName ?: getString(R.string.mushaf_title)
            readerTopSub.text = getString(R.string.juz_label, first.juz)
            val centerPage = readerPage == 1 || readerPage == 2
            var i = 0
            while (i < ayahs.size) {
                val surahNum = ayahs[i].surah
                var j = i
                while (j < ayahs.size && ayahs[j].surah == surahNum) j++
                val part = ayahs.subList(i, j)
                if (part.first().inSurah == 1) {
                    val name = surahs.getOrNull(surahNum - 1)?.displayName ?: ""
                    pageBox.addView(tv(name, 18f, ink, true).apply {
                        gravity = Gravity.CENTER
                        setPaddingRelative(dpi(12f), dpi(8f), dpi(12f), dpi(8f))
                        background = roundRect(this@MainActivity, 10f, bannerBg, borderColor)
                    }, lp(8f))
                    if (surahNum != 1 && surahNum != 9) {
                        pageBox.addView(tv(BISMILLAH, readerSize, ink).apply {
                            gravity = Gravity.CENTER; typeface = fontQuran
                        }, lp(6f))
                    }
                }
                pageBox.addView(tv("", readerSize, ink).apply {
                    text = Mushaf.text(part, ink, markerStroke, markerFill, allahColor, fontRegular, highlightSurah, highlightAyah, hlBg)
                    typeface = fontQuran
                    setLineSpacing(0f, 1.72f)
                    textDirection = View.TEXT_DIRECTION_RTL
                    if (centerPage) {
                        gravity = Gravity.CENTER_HORIZONTAL
                    } else if (Build.VERSION.SDK_INT >= 29) {
                        justificationMode = LineBreaker.JUSTIFICATION_MODE_INTER_WORD
                    } else if (Build.VERSION.SDK_INT >= 26) {
                        @Suppress("WrongConstant")
                        justificationMode = Layout.JUSTIFICATION_MODE_INTER_WORD
                    }
                }, lp(if (i == 0) 2f else 6f))
                i = j
            }
        }
        pageNum.text = "${arabicDigits(readerPage)} / ${arabicDigits(MUSHAF_PAGES)}"
        pageNum.setTextColor(markerStroke)
        updateBookmarkIcon()
        updateReaderOverlayVisibility()
        readerScroll.post { readerScroll.scrollTo(0, 0) }
    }

    // ---------- Refresh & Trackers ----------

    private fun refreshAll() {
        refreshDots()
        refreshStreak()
        refreshWird()
        if (::hijriText.isInitialized) hijriText.text = PrayerCalc.hijriDate(Calendar.getInstance(), currentLang() == "ar")
        renderAzkar()
        refreshTasbih()
        refreshSettingsSummary()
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
        while (n < 3650 && isDayComplete(df.format(cal.time))) { n++; cal.add(Calendar.DAY_OF_YEAR, -1) }
        return n
    }

    private fun refreshStreak() {
        if (::streakText.isInitialized) streakText.text = getString(R.string.streak, streak())
    }

    private fun refreshWird() {
        if (!::wirdRing.isInitialized) return
        val n = prefs.getInt("wird_${today()}", 0)
        val pct = minOf(100, n * 100 / WIRD_TARGET)
        wirdRing.progress = pct
        wirdPct.text = String.format(Locale.US, "%d%%", pct)
        wirdSub.text = when {
            n == 0 -> getString(R.string.wird_sub)
            n >= WIRD_TARGET -> getString(R.string.wird_done)
            else -> getString(R.string.wird_progress, n, WIRD_TARGET)
        }
        wirdBtn.text = if (n > 0) getString(R.string.continue_reading) else getString(R.string.start)
    }

    private fun addWird(k: Int) {
        val key = "wird_${today()}"
        val updated = prefs.getInt(key, 0) + k
        prefs.edit().putInt(key, updated).apply()
        refreshWird()
        Toast.makeText(this, getString(R.string.wird_added, k, updated, WIRD_TARGET), Toast.LENGTH_SHORT).show()
    }

    // ---------- Prayer times & Location ----------

    private fun today() = df.format(Date())

    private fun hasLocationPermission() =
        checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
            checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED

    private fun lastLocation(): Location? {
        if (!hasLocationPermission()) return null
        var best: Location? = null
        for (p in listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER, LocationManager.PASSIVE_PROVIDER)) {
            try {
                val l = locationManager.getLastKnownLocation(p) ?: continue
                val b = best
                if (b == null || l.time > b.time) best = l
            } catch (_: SecurityException) {
            } catch (_: Exception) {}
        }
        return best
    }

    private fun cancelPendingLocation() {
        locationCancel?.cancel(); locationCancel = null
        legacyLocationListener?.let { try { locationManager.removeUpdates(it) } catch (_: Exception) {} }
        legacyLocationListener = null
    }

    private fun applyLocation(loc: Location) {
        lat = loc.latitude; lng = loc.longitude; locationMode = "gps"; locationTz = TimeZone.getDefault()
        prefs.edit().putString("loc_mode", "gps").putFloat("loc_lat", lat.toFloat()).putFloat("loc_lng", lng.toFloat()).apply()
        computeTimes()
        PrayerNotifier.scheduleNext(this)
        refreshSettingsSummary()
    }

    private fun refreshLocation(userInitiated: Boolean) {
        cancelPendingLocation()
        val cached = lastLocation()
        if (cached != null) applyLocation(cached)
        if (!hasLocationPermission()) return
        if (userInitiated) Toast.makeText(this, R.string.location_updating, Toast.LENGTH_SHORT).show()
        val provider = when {
            locationManager.isProviderEnabled(LocationManager.NETWORK_PROVIDER) -> LocationManager.NETWORK_PROVIDER
            locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER) -> LocationManager.GPS_PROVIDER
            else -> {
                if (userInitiated && cached == null) Toast.makeText(this, R.string.location_unavailable, Toast.LENGTH_SHORT).show()
                return
            }
        }
        try {
            if (Build.VERSION.SDK_INT >= 30) {
                val signal = CancellationSignal(); locationCancel = signal
                locationManager.getCurrentLocation(provider, signal, mainExecutor) { loc ->
                    locationCancel = null
                    if (loc != null) applyLocation(loc)
                    else if (userInitiated && cached == null) Toast.makeText(this, R.string.location_unavailable, Toast.LENGTH_SHORT).show()
                }
            } else {
                val listener = object : LocationListener {
                    override fun onLocationChanged(location: Location) { cancelPendingLocation(); applyLocation(location) }
                    @Deprecated("Deprecated in Java") override fun onStatusChanged(p: String?, status: Int, extras: Bundle?) {}
                    override fun onProviderEnabled(p: String) {}
                    override fun onProviderDisabled(p: String) {}
                }
                legacyLocationListener = listener
                @Suppress("DEPRECATION") locationManager.requestSingleUpdate(provider, listener, Looper.getMainLooper())
            }
        } catch (_: SecurityException) {
            if (userInitiated) Toast.makeText(this, R.string.location_unavailable, Toast.LENGTH_SHORT).show()
        } catch (_: Exception) {
            if (userInitiated) Toast.makeText(this, R.string.location_unavailable, Toast.LENGTH_SHORT).show()
        }
    }

    private fun locationLabel(): String = when (locationMode) {
        "city" -> {
            val city = PrayerCalc.CITIES.getOrNull(cityIndex) ?: PrayerCalc.CITIES.first()
            if (currentLang() == "ar") city.nameAr else city.nameEn
        }
        "gps" -> getString(R.string.location_gps)
        else -> getString(R.string.location_fallback)
    }

    private fun computeTimes() {
        val now = Calendar.getInstance(locationTz)
        times = PrayerCalc.times(lat, lng, now, currentMethod(), locationTz)
        timesDay = today()
        for (k in rowKeys) {
            val (main, suffix) = fmtParts(times[k])
            timeViews[k]?.text = main
            timeSuffixViews[k]?.apply { text = suffix; visibility = if (suffix.isEmpty()) View.GONE else View.VISIBLE }
        }
        if (::locText.isInitialized) locText.text = locationLabel()
        val q = PrayerCalc.qibla(lat, lng)
        if (::compass.isInitialized) compass.qibla = q.toFloat()
        if (::qiblaText.isInitialized) qiblaText.text = getString(R.string.qibla_degrees, q.toInt())
        updateCountdown()
    }

    private fun fmtParts(min: Int?): Pair<String, String> {
        if (min == null) return "--:--" to ""
        val h24 = (min / 60) % 24
        val m = min % 60
        return if (prefs.getBoolean("use_12h", true)) {
            val suffix = getString(if (h24 >= 12) R.string.pm else R.string.am)
            val h12 = when { h24 == 0 -> 12; h24 > 12 -> h24 - 12; else -> h24 }
            String.format(Locale.US, "%d:%02d", h12, m) to suffix
        } else String.format(Locale.US, "%02d:%02d", h24, m) to ""
    }

    private fun updateCountdown() {
        if (times.isEmpty() || !::countdown.isInitialized) return
        val now = Calendar.getInstance(locationTz)
        val (nextKey, prevCal, nextCal) = prayerWindow(now) ?: return
        val sec = ((nextCal.timeInMillis - now.timeInMillis) / 1000L).coerceAtLeast(0L)
        countdown.text = String.format(Locale.US, "%02d:%02d:%02d", sec / 3600L, (sec % 3600L) / 60L, sec % 60L)
        nextName.text = getString(prayerRes(nextKey))
        val totalMs = (nextCal.timeInMillis - prevCal.timeInMillis).coerceAtLeast(1L)
        val pct = ((now.timeInMillis - prevCal.timeInMillis).coerceIn(0L, totalMs) * 100L / totalMs).toInt().coerceIn(0, 100)
        heroPct.text = String.format(Locale.US, "%d%%", pct)
        heroBar.progress = pct
        for (k in rowKeys) {
            val isNext = k == nextKey
            prayerCells[k]?.background = if (isNext) roundRect(this, 12f, ACCENT_SOFT, Color.argb(80, 94, 234, 212)) else null
            prayerNameViews[k]?.setTextColor(if (isNext) ACCENT else MUTED)
            timeViews[k]?.setTextColor(if (isNext) ACCENT else TEXT)
            timeSuffixViews[k]?.setTextColor(if (isNext) ACCENT else MUTED)
        }
    }

    private fun prayerWindow(now: Calendar): Triple<String, Calendar, Calendar>? {
        val slots = prayerKeys.mapNotNull { k -> times[k]?.let { k to toCal(it) } }
        if (slots.isEmpty()) return null
        for ((i, pair) in slots.withIndex()) {
            if (pair.second.after(now)) {
                val prev = if (i > 0) slots[i - 1].second else (slots.last().second.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -1) }
                return Triple(pair.first, prev, pair.second)
            }
        }
        return Triple(slots.first().first, slots.last().second, (slots.first().second.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, 1) })
    }

    private fun toCal(min: Int): Calendar = Calendar.getInstance(locationTz).apply {
        set(Calendar.HOUR_OF_DAY, (min / 60) % 24); set(Calendar.MINUTE, min % 60); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    }

    private fun prayerRes(k: String) = when (k) {
        "fajr" -> R.string.fajr; "dhuhr" -> R.string.dhuhr; "asr" -> R.string.asr; "maghrib" -> R.string.maghrib; else -> R.string.isha
    }

    private fun azkarRes(k: String) = when (k) {
        "morning" -> R.string.azkar_morning; "evening" -> R.string.azkar_evening; else -> R.string.azkar_sleep
    }

    private fun tv(s: String, size: Float, color: Int, bold: Boolean = false): TextView = TextView(this).apply {
        text = s; textSize = size; setTextColor(color); typeface = if (bold) fontBold else fontRegular
    }

    private fun lp(top: Float): LinearLayout.LayoutParams = LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dpi(top) }
}
