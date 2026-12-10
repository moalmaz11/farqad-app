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

// Offline prayer times (Egyptian General Authority angles: Fajr 19.5, Isha 17.5, Asr shadow factor 1)
object PrayerCalc {
    private fun rad(d: Double) = Math.toRadians(d)
    private fun deg(r: Double) = Math.toDegrees(r)

    fun times(lat: Double, lng: Double, date: Calendar): Map<String, Int> {
        val y = date.get(Calendar.YEAR)
        val m = date.get(Calendar.MONTH) + 1
        val d = date.get(Calendar.DAY_OF_MONTH)
        val a = (14 - m) / 12
        val yy = y + 4800 - a
        val mm = m + 12 * a - 3
        val jdn = d + (153 * mm + 2) / 5 + 365 * yy + yy / 4 - yy / 100 + yy / 400 - 32045
        val n = jdn - 2451545.0
        val l0 = (280.460 + 0.9856474 * n) % 360.0
        val g = rad((357.528 + 0.9856003 * n) % 360.0)
        val lambda = rad(l0 + 1.915 * sin(g) + 0.020 * sin(2 * g))
        val eps = rad(23.439 - 0.0000004 * n)
        val decl = asin(sin(eps) * sin(lambda))
        val raDeg = deg(atan2(cos(eps) * sin(lambda), cos(lambda)))
        var diff = (l0 - raDeg) % 360.0
        if (diff > 180.0) diff -= 360.0
        if (diff < -180.0) diff += 360.0
        val eqt = 4.0 * diff
        val noon = 720.0 - 4.0 * lng - eqt
        val latR = rad(lat)

        fun hourAngle(alt: Double): Double {
            val c = (sin(rad(alt)) - sin(latR) * sin(decl)) / (cos(latR) * cos(decl))
            return deg(acos(c.coerceIn(-1.0, 1.0)))
        }

        val asrAlt = deg(atan(1.0 / (1.0 + abs(tan(latR - decl)))))
        val hSun = hourAngle(-0.833)
        val hFajr = hourAngle(-19.5)
        val hIsha = hourAngle(-17.5)
        val hAsr = hourAngle(asrAlt)
        val offset = TimeZone.getDefault().getOffset(date.timeInMillis) / 60000.0

        fun local(utc: Double): Int = (((utc + offset).roundToInt() % 1440) + 1440) % 1440

        return linkedMapOf(
            "fajr" to local(noon - 4 * hFajr),
            "sunrise" to local(noon - 4 * hSun),
            "dhuhr" to local(noon),
            "asr" to local(noon + 4 * hAsr),
            "maghrib" to local(noon + 4 * hSun),
            "isha" to local(noon + 4 * hIsha)
        )
    }

    // Bearing from the given place to the Kaaba, in degrees clockwise from north
    fun qibla(lat: Double, lng: Double): Double {
        val kLat = rad(21.4225)
        val kLng = rad(39.8262)
        val phi = rad(lat)
        val dl = kLng - rad(lng)
        val y = sin(dl)
        val x = cos(phi) * tan(kLat) - sin(phi) * cos(dl)
        return (deg(atan2(y, x)) + 360.0) % 360.0
    }
}
