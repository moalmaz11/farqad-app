package com.moalmaz.farqad

import java.util.Calendar
import java.util.TimeZone
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.tan

// Offline prayer times with multiple calculation methods (default: Egyptian General Authority)
object PrayerCalc {
    enum class Method(val id: String, val fajrAngle: Double, val ishaAngle: Double, val ishaMinutesAfterMaghrib: Int? = null) {
        EGYPT("egypt", 19.5, 17.5),
        UMM_AL_QURA("makkah", 18.5, 0.0, 90),
        MWL("mwl", 18.0, 17.0),
        ISNA("isna", 15.0, 15.0),
        KARACHI("karachi", 18.0, 18.0);

        companion object {
            fun fromId(id: String?): Method = values().firstOrNull { it.id == id } ?: EGYPT
        }
    }

    data class CityPreset(val nameAr: String, val nameEn: String, val lat: Double, val lng: Double, val tzId: String)

    val CITIES: List<CityPreset> = listOf(
        CityPreset("القاهرة", "Cairo", 30.0444, 31.2357, "Africa/Cairo"),
        CityPreset("الإسكندرية", "Alexandria", 31.2001, 29.9187, "Africa/Cairo"),
        CityPreset("الجيزة", "Giza", 30.0131, 31.2089, "Africa/Cairo"),
        CityPreset("المنصورة", "Mansoura", 31.0409, 31.3785, "Africa/Cairo"),
        CityPreset("طنطا", "Tanta", 30.7865, 31.0004, "Africa/Cairo"),
        CityPreset("أسيوط", "Asyut", 27.1809, 31.1837, "Africa/Cairo"),
        CityPreset("الأقصر", "Luxor", 25.6872, 32.6396, "Africa/Cairo"),
        CityPreset("أسوان", "Aswan", 24.0889, 32.8998, "Africa/Cairo"),
        CityPreset("مكة المكرمة", "Makkah", 21.4225, 39.8262, "Asia/Riyadh"),
        CityPreset("المدينة المنورة", "Madinah", 24.4672, 39.6112, "Asia/Riyadh"),
        CityPreset("الرياض", "Riyadh", 24.7136, 46.6753, "Asia/Riyadh"),
        CityPreset("دبي", "Dubai", 25.2048, 55.2708, "Asia/Dubai"),
        CityPreset("عمّان", "Amman", 31.9454, 35.9284, "Asia/Amman"),
        CityPreset("القدس", "Jerusalem", 31.7683, 35.2137, "Asia/Jerusalem"),
        CityPreset("لندن", "London", 51.5074, -0.1278, "Europe/London"),
        CityPreset("نيويورك", "New York", 40.7128, -74.0060, "America/New_York")
    )

    private val HIJRI_MONTHS_AR = arrayOf(
        "محرم", "صفر", "ربيع الأول", "ربيع الآخر", "جمادى الأولى", "جمادى الآخرة",
        "رجب", "شعبان", "رمضان", "شوال", "ذو القعدة", "ذو الحجة"
    )
    private val HIJRI_MONTHS_EN = arrayOf(
        "Muharram", "Safar", "Rabi' I", "Rabi' II", "Jumada I", "Jumada II",
        "Rajab", "Sha'ban", "Ramadan", "Shawwal", "Dhu al-Qi'dah", "Dhu al-Hijjah"
    )

    private fun rad(d: Double) = Math.toRadians(d)
    private fun deg(r: Double) = Math.toDegrees(r)
    private fun normalizeDeg(a: Double): Double = ((a % 360.0) + 360.0) % 360.0

    private fun julianDay(y: Int, m: Int, d: Int): Int {
        val a = (14 - m) / 12
        val yy = y + 4800 - a
        val mm = m + 12 * a - 3
        return d + (153 * mm + 2) / 5 + 365 * yy + yy / 4 - yy / 100 + yy / 400 - 32045
    }

    fun times(
        lat: Double,
        lng: Double,
        date: Calendar,
        method: Method = Method.EGYPT,
        tz: TimeZone = TimeZone.getDefault()
    ): Map<String, Int> {
        val y = date.get(Calendar.YEAR)
        val m = date.get(Calendar.MONTH) + 1
        val d = date.get(Calendar.DAY_OF_MONTH)
        val jdn = julianDay(y, m, d)
        val n = jdn - 2451545.0 - lng / 360.0
        val l0 = normalizeDeg(280.460 + 0.9856474 * n)
        val g = rad(normalizeDeg(357.528 + 0.9856003 * n))
        val lambda = rad(l0 + 1.915 * sin(g) + 0.020 * sin(2 * g))
        val eps = rad(23.439 - 0.0000004 * n)
        val decl = asin((sin(eps) * sin(lambda)).coerceIn(-1.0, 1.0))
        val raDeg = deg(atan2(cos(eps) * sin(lambda), cos(lambda)))
        var diff = normalizeDeg(l0 - raDeg)
        if (diff > 180.0) diff -= 360.0
        val eqt = 4.0 * diff
        val noon = 720.0 - 4.0 * lng - eqt
        val latR = rad(lat.coerceIn(-66.0, 66.0))

        fun hourAngle(alt: Double): Double {
            val denom = cos(latR) * cos(decl)
            if (abs(denom) < 1e-6) return 90.0
            val c = (sin(rad(alt)) - sin(latR) * sin(decl)) / denom
            return deg(acos(c.coerceIn(-1.0, 1.0)))
        }

        val asrAlt = deg(atan(1.0 / (1.0 + abs(tan(latR - decl)))))
        val hSun = hourAngle(-0.833)
        val hFajr = hourAngle(-method.fajrAngle)
        val hAsr = hourAngle(asrAlt)
        val offset = tz.getOffset(date.timeInMillis) / 60000.0

        fun local(utc: Double): Int {
            val v = utc + offset
            if (!v.isFinite()) return 0
            return ((v.roundToInt() % 1440) + 1440) % 1440
        }

        val maghribUtc = noon + 4 * hSun
        val ishaMin = method.ishaMinutesAfterMaghrib?.let {
            local(maghribUtc + it)
        } ?: local(noon + 4 * hourAngle(-method.ishaAngle))

        return linkedMapOf(
            "fajr" to local(noon - 4 * hFajr),
            "sunrise" to local(noon - 4 * hSun),
            "dhuhr" to local(noon),
            "asr" to local(noon + 4 * hAsr),
            "maghrib" to local(maghribUtc),
            "isha" to ishaMin
        )
    }

    // Bearing from the given place to the Kaaba, in degrees clockwise from true north
    fun qibla(lat: Double, lng: Double): Double {
        val kLat = rad(21.4225)
        val kLng = rad(39.8262)
        val phi = rad(lat)
        val dl = kLng - rad(lng)
        val y = sin(dl)
        val x = cos(phi) * tan(kLat) - sin(phi) * cos(dl)
        return normalizeDeg(deg(atan2(y, x)))
    }

    // Offline Hijri date (Kuwaiti/civil tabular algorithm) formatted for Arabic or English
    fun hijriDate(date: Calendar, arabic: Boolean): String {
        val jd = julianDay(date.get(Calendar.YEAR), date.get(Calendar.MONTH) + 1, date.get(Calendar.DAY_OF_MONTH))
        val l0 = jd - 1948440 + 10632
        val n = (l0 - 1) / 10631
        val l1 = l0 - 10631 * n + 354
        val j = ((10985 - l1) / 5316) * ((50 * l1) / 17719) + (l1 / 5670) * ((43 * l1) / 15238)
        val l2 = l1 - ((30 - j) / 15) * ((17719 * j) / 50) - (j / 16) * ((15238 * j) / 43) + 29
        val month = (24 * l2) / 709
        val day = l2 - (709 * month) / 24
        val year = 30 * n + j - 30
        val idx = (month - 1).coerceIn(0, 11)
        return if (arabic) {
            "${arabicDigits(day)} ${HIJRI_MONTHS_AR[idx]} ${arabicDigits(year)}"
        } else {
            "$day ${HIJRI_MONTHS_EN[idx]} $year"
        }
    }
}
