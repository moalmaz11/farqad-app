package com.moalmaz.farqad

import android.Manifest
import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.Build
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

object PrayerNotifier {
    const val CHANNEL_ID = "farqad_prayers"
    const val ACTION_PRAYER_ALARM = "com.moalmaz.farqad.ACTION_PRAYER_ALARM"
    const val EXTRA_PRAYER_KEY = "prayer_key"
    private const val ALARM_REQ_CODE = 2001
    private val PRAYER_KEYS = listOf("fajr", "dhuhr", "asr", "maghrib", "isha")

    fun isEnabled(ctx: Context): Boolean =
        ctx.getSharedPreferences("farqad", Context.MODE_PRIVATE).getBoolean("prayer_notif", true)

    fun setEnabled(ctx: Context, enabled: Boolean) {
        ctx.getSharedPreferences("farqad", Context.MODE_PRIVATE).edit().putBoolean("prayer_notif", enabled).apply()
        if (enabled) scheduleNext(ctx) else cancel(ctx)
    }

    fun hasNotificationPermission(ctx: Context): Boolean =
        Build.VERSION.SDK_INT < 33 ||
            ctx.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    private fun localizedContext(ctx: Context): Context {
        val lang = ctx.getSharedPreferences("farqad", Context.MODE_PRIVATE).getString("lang", "ar") ?: "ar"
        val locale = Locale(lang)
        val config = Configuration(ctx.resources.configuration)
        config.setLocale(locale)
        config.setLayoutDirection(locale)
        return ctx.createConfigurationContext(config)
    }

    fun ensureChannel(ctx: Context) {
        if (Build.VERSION.SDK_INT < 26) return
        val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (nm.getNotificationChannel(CHANNEL_ID) != null) return
        val lctx = localizedContext(ctx)
        val channel = NotificationChannel(
            CHANNEL_ID,
            lctx.getString(R.string.notif_channel_name),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = lctx.getString(R.string.notif_channel_desc)
            enableVibration(true)
        }
        nm.createNotificationChannel(channel)
    }

    private fun readLocation(ctx: Context): Triple<Double, Double, TimeZone> {
        val prefs = ctx.getSharedPreferences("farqad", Context.MODE_PRIVATE)
        val mode = prefs.getString("loc_mode", "fallback") ?: "fallback"
        return when (mode) {
            "city" -> {
                val idx = prefs.getInt("loc_city_idx", 0).coerceIn(0, PrayerCalc.CITIES.lastIndex)
                val city = PrayerCalc.CITIES[idx]
                Triple(city.lat, city.lng, TimeZone.getTimeZone(city.tzId))
            }
            "gps" -> Triple(
                prefs.getFloat("loc_lat", 30.0444f).toDouble(),
                prefs.getFloat("loc_lng", 31.2357f).toDouble(),
                TimeZone.getDefault()
            )
            else -> Triple(30.0444, 31.2357, TimeZone.getDefault())
        }
    }

    fun scheduleNext(ctx: Context) {
        cancel(ctx)
        if (!isEnabled(ctx)) return
        ensureChannel(ctx)

        val prefs = ctx.getSharedPreferences("farqad", Context.MODE_PRIVATE)
        val method = PrayerCalc.Method.fromId(prefs.getString("calc_method", PrayerCalc.Method.EGYPT.id))
        val (lat, lng, tz) = readLocation(ctx)

        val now = Calendar.getInstance(tz)
        val nowPlusBuf = now.timeInMillis + 15_000L // avoid re-firing the exact same minute

        var nextKey: String? = null
        var nextTimeMs: Long = 0L

        for (dayOffset in 0..1) {
            val day = (now.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, dayOffset) }
            val times = PrayerCalc.times(lat, lng, day, method, tz)
            for (k in PRAYER_KEYS) {
                val min = times[k] ?: continue
                val c = (day.clone() as Calendar).apply {
                    set(Calendar.HOUR_OF_DAY, (min / 60) % 24)
                    set(Calendar.MINUTE, min % 60)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }
                if (c.timeInMillis > nowPlusBuf) {
                    nextKey = k
                    nextTimeMs = c.timeInMillis
                    break
                }
            }
            if (nextKey != null) break
        }
        val key = nextKey ?: return

        val alarmIntent = Intent(ctx, PrayerAlarmReceiver::class.java).apply {
            action = ACTION_PRAYER_ALARM
            putExtra(EXTRA_PRAYER_KEY, key)
        }
        val pi = PendingIntent.getBroadcast(
            ctx,
            ALARM_REQ_CODE,
            alarmIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val am = ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        try {
            val canExact = Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms()
            if (canExact) {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, nextTimeMs, pi)
            } else {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, nextTimeMs, pi)
            }
        } catch (_: SecurityException) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, nextTimeMs, pi)
        }
    }

    fun cancel(ctx: Context) {
        val alarmIntent = Intent(ctx, PrayerAlarmReceiver::class.java).apply {
            action = ACTION_PRAYER_ALARM
        }
        val pi = PendingIntent.getBroadcast(
            ctx,
            ALARM_REQ_CODE,
            alarmIntent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        ) ?: return
        val am = ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        am.cancel(pi)
        pi.cancel()
    }

    private fun prayerNameRes(key: String): Int = when (key) {
        "fajr" -> R.string.fajr
        "dhuhr" -> R.string.dhuhr
        "asr" -> R.string.asr
        "maghrib" -> R.string.maghrib
        else -> R.string.isha
    }

    fun showPrayerNotification(ctx: Context, prayerKey: String, test: Boolean = false) {
        if (!hasNotificationPermission(ctx)) return
        ensureChannel(ctx)
        val lctx = localizedContext(ctx)
        val prayerName = lctx.getString(prayerNameRes(prayerKey))
        val title = if (test) {
            lctx.getString(R.string.notif_test_title)
        } else {
            lctx.getString(R.string.notif_prayer_title, prayerName)
        }
        val body = if (test) {
            lctx.getString(R.string.notif_test_body)
        } else {
            lctx.getString(R.string.notif_prayer_body)
        }

        val launch = Intent(ctx, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentIntent = PendingIntent.getActivity(
            ctx,
            2002,
            launch,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = if (Build.VERSION.SDK_INT >= 26) {
            Notification.Builder(ctx, CHANNEL_ID)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(ctx)
                .setPriority(Notification.PRIORITY_HIGH)
                .setDefaults(Notification.DEFAULT_SOUND or Notification.DEFAULT_VIBRATE)
        }

        val notif = builder
            .setSmallIcon(R.drawable.ic_notif_prayer)
            .setContentTitle(title)
            .setContentText(body)
            .setContentIntent(contentIntent)
            .setAutoCancel(true)
            .setCategory(Notification.CATEGORY_REMINDER)
            .build()

        val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(if (test) 2099 else (2100 + PRAYER_KEYS.indexOf(prayerKey).coerceAtLeast(0)), notif)
    }
}

class PrayerAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            PrayerNotifier.ACTION_PRAYER_ALARM -> {
                val key = intent.getStringExtra(PrayerNotifier.EXTRA_PRAYER_KEY) ?: "fajr"
                if (PrayerNotifier.isEnabled(context)) {
                    PrayerNotifier.showPrayerNotification(context, key)
                }
                PrayerNotifier.scheduleNext(context)
            }
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_MY_PACKAGE_REPLACED -> {
                PrayerNotifier.scheduleNext(context)
            }
        }
    }
}
