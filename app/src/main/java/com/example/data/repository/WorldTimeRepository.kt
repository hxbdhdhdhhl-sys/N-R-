package com.example.data.repository

import com.example.data.local.PreferencesDataStore
import com.example.data.model.ClockSyncStatus
import com.example.data.model.WorldCity
import com.example.data.model.WorldCityClock
import com.example.data.remote.NetworkModule
import com.example.domain.engine.HijriCalendarEngine
import com.example.domain.engine.SolarTimeEngine
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withContext
import okhttp3.Request
import org.json.JSONObject

class WorldTimeRepository(private val prefs: PreferencesDataStore) {

  /**
   * Emits live corrected UTC epoch milliseconds every second.
   */
  fun observeSyncedClockTicker(clockOffsetMsProvider: () -> Long): Flow<Long> = flow {
    while (true) {
      val corrected = System.currentTimeMillis() + clockOffsetMsProvider()
      emit(corrected)
      val remainderMs = corrected % 1000L
      delay((1000L - remainderMs).coerceIn(150L, 1000L))
    }
  }

  /**
   * Synchronizes UTC time against authoritative network sources:
   * 1) timeapi.io UTC endpoint
   * 2) worldtimeapi.org UTC endpoint
   * 3) HTTP HEAD Date header with RTT/2 compensation
   * Persists the computed clock offset in DataStore for offline resilience.
   */
  suspend fun syncWithOnlineSources(): Pair<ClockSyncStatus, Long> =
    withContext(Dispatchers.IO) {
      val t0 = System.currentTimeMillis()
      val timeApiUtc = fetchTimeApiUtc()
      if (timeApiUtc != null) {
        val rtt = System.currentTimeMillis() - t0
        val offset = (timeApiUtc + rtt / 2L) - System.currentTimeMillis()
        prefs.saveClockSync(offset, System.currentTimeMillis())
        return@withContext ClockSyncStatus.SYNCED to offset
      }

      val t1 = System.currentTimeMillis()
      val worldTimeUtc = fetchWorldTimeApiUtc()
      if (worldTimeUtc != null) {
        val rtt = System.currentTimeMillis() - t1
        val offset = (worldTimeUtc + rtt / 2L) - System.currentTimeMillis()
        prefs.saveClockSync(offset, System.currentTimeMillis())
        return@withContext ClockSyncStatus.SYNCED to offset
      }

      val t2 = System.currentTimeMillis()
      val httpDateUtc = fetchHttpHeaderDateUtc()
      if (httpDateUtc != null) {
        val rtt = System.currentTimeMillis() - t2
        val offset = (httpDateUtc + rtt / 2L) - System.currentTimeMillis()
        prefs.saveClockSync(offset, System.currentTimeMillis())
        return@withContext ClockSyncStatus.SYNCED to offset
      }

      ClockSyncStatus.OFFLINE_CACHED to 0L
    }

  private fun fetchTimeApiUtc(): Long? {
    return try {
      val req = Request.Builder().url("https://timeapi.io/api/Time/current/zone?timeZone=UTC").build()
      NetworkModule.okHttpClient.newCall(req).execute().use { res ->
        if (!res.isSuccessful) return null
        val body = res.body?.string() ?: return null
        val json = JSONObject(body)
        val dtStr = json.optString("dateTime")
        if (dtStr.isBlank()) return null
        val clean = dtStr.substringBefore(".")
        val sdf = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US).apply {
          timeZone = TimeZone.getTimeZone("UTC")
        }
        sdf.parse(clean)?.time
      }
    } catch (_: Exception) {
      null
    }
  }

  private fun fetchWorldTimeApiUtc(): Long? {
    return try {
      val req = Request.Builder().url("https://worldtimeapi.org/api/timezone/Etc/UTC").build()
      NetworkModule.okHttpClient.newCall(req).execute().use { res ->
        if (!res.isSuccessful) return null
        val body = res.body?.string() ?: return null
        val json = JSONObject(body)
        val unixSec = json.optLong("unixtime", -1L)
        if (unixSec > 0) unixSec * 1000L else null
      }
    } catch (_: Exception) {
      null
    }
  }

  private fun fetchHttpHeaderDateUtc(): Long? {
    return try {
      val req = Request.Builder().url("https://api.alquran.cloud/v1/surah/1").head().build()
      NetworkModule.okHttpClient.newCall(req).execute().use { res ->
        res.headers.getDate("Date")?.time
      }
    } catch (_: Exception) {
      null
    }
  }

  fun buildCityClock(
    city: WorldCity,
    utcEpochMs: Long,
    favoriteIds: Set<String>,
    isArabic: Boolean,
  ): WorldCityClock {
    val tz = TimeZone.getTimeZone(city.zoneId)
    val localTz = TimeZone.getDefault()

    val timeFmt = SimpleDateFormat("HH:mm", Locale.US).apply { timeZone = tz }
    val secFmt = SimpleDateFormat("ss", Locale.US).apply { timeZone = tz }
    val dateFmt =
      SimpleDateFormat(
        if (isArabic) "EEE، d MMM" else "EEE, MMM d",
        if (isArabic) Locale("ar") else Locale.US,
      ).apply { timeZone = tz }

    val offsetMs = tz.getOffset(utcEpochMs)
    val offsetHours = offsetMs / 3_600_000.0
    val offsetSign = if (offsetMs >= 0) "+" else "-"
    val absHrs = abs(offsetMs) / 3_600_000
    val absMins = (abs(offsetMs) % 3_600_000) / 60_000
    val utcOffsetLabel =
      when {
        offsetMs == 0 -> "UTC"
        absMins == 0 -> "UTC$offsetSign$absHrs"
        else -> String.format(Locale.US, "UTC%s%d:%02d", offsetSign, absHrs, absMins)
      }

    val localOffsetMs = localTz.getOffset(utcEpochMs)
    val diffHours = (offsetMs - localOffsetMs) / 3_600_000.0
    val absDiff = abs(diffHours)
    val diffValStr =
      if (absDiff % 1.0 < 0.05) "${absDiff.toInt()}" else String.format(Locale.US, "%.1f", absDiff)
    val diffLabel =
      when {
        absDiff < 0.05 -> if (isArabic) "نفس التوقيت" else "Same time"
        diffHours > 0 -> if (isArabic) "+$diffValStr س" else "+${diffValStr}h"
        else -> if (isArabic) "-$diffValStr س" else "-${diffValStr}h"
      }

    val dstActive = tz.inDaylightTime(Date(utcEpochMs))

    // Sunrise / Sunset calculation (using city coordinates or longitude derived from timezone offset)
    val effectiveLon = if (city.latitude == 0.0 && city.longitude == 0.0) offsetHours * 15.0 else city.longitude
    val effectiveLat = if (city.latitude == 0.0 && city.longitude == 0.0) 25.0 else city.latitude
    val (srUtcMin, ssUtcMin) = SolarTimeEngine.computeSunriseSunsetUtcMinutes(utcEpochMs, effectiveLat, effectiveLon)

    val srLocalMin = (((srUtcMin + offsetMs / 60_000.0) % 1440.0) + 1440.0) % 1440.0
    val ssLocalMin = (((ssUtcMin + offsetMs / 60_000.0) % 1440.0) + 1440.0) % 1440.0
    val sunriseText = String.format(Locale.US, "%02d:%02d", (srLocalMin / 60).toInt(), (srLocalMin % 60).toInt())
    val sunsetText = String.format(Locale.US, "%02d:%02d", (ssLocalMin / 60).toInt(), (ssLocalMin % 60).toInt())

    val daylight = SolarTimeEngine.isDaylightAt(utcEpochMs, effectiveLat, effectiveLon)

    return WorldCityClock(
      city = city,
      formattedTime = timeFmt.format(Date(utcEpochMs)),
      formattedSeconds = secFmt.format(Date(utcEpochMs)),
      localDateText = dateFmt.format(Date(utcEpochMs)),
      hijriDateText = HijriCalendarEngine.formatHijriDate(utcEpochMs, isArabic),
      utcOffsetLabel = utcOffsetLabel,
      diffFromLocalHours = diffLabel,
      dstActive = dstActive,
      sunriseText = sunriseText,
      sunsetText = sunsetText,
      isDaylight = daylight,
      isFavorite = city.id in favoriteIds,
    )
  }

  fun convertTimeBetweenCities(
    sourceCity: WorldCity,
    targetCity: WorldCity,
    hour: Int,
    minute: Int,
    referenceUtcMs: Long,
    isArabic: Boolean,
  ): String {
    val srcTz = TimeZone.getTimeZone(sourceCity.zoneId)
    val dstTz = TimeZone.getTimeZone(targetCity.zoneId)
    val cal = java.util.Calendar.getInstance(srcTz).apply {
      timeInMillis = referenceUtcMs
      set(java.util.Calendar.HOUR_OF_DAY, hour.coerceIn(0, 23))
      set(java.util.Calendar.MINUTE, minute.coerceIn(0, 59))
      set(java.util.Calendar.SECOND, 0)
    }
    val outFmt =
      SimpleDateFormat(
        if (isArabic) "HH:mm • EEE d MMM" else "HH:mm • EEE, MMM d",
        if (isArabic) Locale("ar") else Locale.US,
      ).apply { timeZone = dstTz }
    return outFmt.format(cal.time)
  }
}
