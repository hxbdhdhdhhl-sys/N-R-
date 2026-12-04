package com.example.notifications

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.data.local.LocalAppPreferences
import com.example.data.model.PrayerDayTimes

object AdhanNotificationChannel {
  const val CHANNEL_ID = "nur_adhan_channel"

  fun ensureCreated(context: Context) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      val channel =
        NotificationChannel(
          CHANNEL_ID,
          "NŪR Prayer & Adhan Alerts",
          NotificationManager.IMPORTANCE_HIGH,
        ).apply {
          description = "Prayer time reminders and daily Islamic alerts"
          enableVibration(true)
        }
      val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
      nm.createNotificationChannel(channel)
    }
  }
}

class AdhanNotificationReceiver : BroadcastReceiver() {
  override fun onReceive(context: Context, intent: Intent) {
    AdhanNotificationChannel.ensureCreated(context)
    val prayerName = intent.getStringExtra("prayer_name") ?: "Prayer"
    val prayerTime = intent.getStringExtra("prayer_time") ?: ""
    val isPreAlert = intent.getBooleanExtra("is_pre_alert", false)
    val launchIntent = Intent(context, MainActivity::class.java)
    val contentPending =
      PendingIntent.getActivity(
        context,
        101,
        launchIntent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )

    val bodyText =
      if (isPreAlert) "اقترب موعد صلاة $prayerName ($prayerTime) • Upcoming prayer at $prayerTime"
      else "حيّ على الصلاة • Prayer time $prayerTime"

    val notification =
      NotificationCompat.Builder(context, AdhanNotificationChannel.CHANNEL_ID)
        .setSmallIcon(R.drawable.ic_stat_nur)
        .setContentTitle("NŪR • $prayerName")
        .setContentText(bodyText)
        .setPriority(NotificationCompat.PRIORITY_HIGH)
        .setAutoCancel(true)
        .setContentIntent(contentPending)
        .build()

    val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    nm.notify((prayerName + isPreAlert).hashCode(), notification)
  }
}

object AdhanScheduler {
  data class PrayerScheduleConfig(
    val requestCode: Int,
    val label: String,
    val epochMs: Long,
    val formattedTime: String,
    val enabled: Boolean,
  )

  fun scheduleDailyPrayers(
    context: Context,
    times: PrayerDayTimes,
    enabled: Boolean,
    isArabic: Boolean,
    prefs: LocalAppPreferences = LocalAppPreferences(),
  ) {
    AdhanNotificationChannel.ensureCreated(context)
    val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    val now = System.currentTimeMillis()
    val preOffsetMs = prefs.preAdhanMinutes.coerceIn(0, 30) * 60_000L

    val items =
      listOf(
        PrayerScheduleConfig(1001, if (isArabic) "الفجر" else "Fajr", times.fajrEpochMs, times.fajr, prefs.adhanFajrEnabled),
        PrayerScheduleConfig(1002, if (isArabic) "الظهر" else "Dhuhr", times.dhuhrEpochMs, times.dhuhr, prefs.adhanDhuhrEnabled),
        PrayerScheduleConfig(1003, if (isArabic) "العصر" else "Asr", times.asrEpochMs, times.asr, prefs.adhanAsrEnabled),
        PrayerScheduleConfig(1004, if (isArabic) "المغرب" else "Maghrib", times.maghribEpochMs, times.maghrib, prefs.adhanMaghribEnabled),
        PrayerScheduleConfig(1005, if (isArabic) "العشاء" else "Isha", times.ishaEpochMs, times.isha, prefs.adhanIshaEnabled),
      )

    items.forEach { cfg ->
      val intent =
        Intent(context, AdhanNotificationReceiver::class.java).apply {
          putExtra("prayer_name", cfg.label)
          putExtra("prayer_time", cfg.formattedTime)
          putExtra("is_pre_alert", false)
        }
      val pi =
        PendingIntent.getBroadcast(
          context,
          cfg.requestCode,
          intent,
          PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

      val preIntent =
        Intent(context, AdhanNotificationReceiver::class.java).apply {
          putExtra("prayer_name", cfg.label)
          putExtra("prayer_time", cfg.formattedTime)
          putExtra("is_pre_alert", true)
        }
      val prePi =
        PendingIntent.getBroadcast(
          context,
          cfg.requestCode + 100,
          preIntent,
          PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

      if (!enabled || !cfg.enabled) {
        alarmManager.cancel(pi)
        alarmManager.cancel(prePi)
      } else {
        val triggerAtMs = if (cfg.epochMs > now) cfg.epochMs else cfg.epochMs + 86_400_000L
        alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMs, pi)
        if (preOffsetMs > 0L) {
          val preTrigger = triggerAtMs - preOffsetMs
          val effectivePre = if (preTrigger > now) preTrigger else preTrigger + 86_400_000L
          alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, effectivePre, prePi)
        } else {
          alarmManager.cancel(prePi)
        }
      }
    }
  }
}
