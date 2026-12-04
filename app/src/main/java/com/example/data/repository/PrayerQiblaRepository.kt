package com.example.data.repository

import android.annotation.SuppressLint
import android.content.Context
import com.example.data.local.CachedPrayerEntity
import com.example.data.local.PrayerCacheDao
import com.example.data.model.AsrMethod
import com.example.data.model.PrayerCalcMethod
import com.example.data.model.PrayerDayTimes
import com.example.data.model.WorldCity
import com.example.data.remote.AlAdhanApi
import com.example.data.remote.NetworkModule
import com.example.domain.engine.PrayerTimeCalculator
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

class PrayerQiblaRepository(
  private val context: Context,
  private val prayerCacheDao: PrayerCacheDao,
  private val alAdhanApi: AlAdhanApi = NetworkModule.alAdhanApi,
) {
  private val fusedLocationClient by lazy {
    LocationServices.getFusedLocationProviderClient(context.applicationContext)
  }

  @SuppressLint("MissingPermission")
  suspend fun tryFetchDeviceCoordinates(): Pair<Double, Double>? {
    return try {
      val last = fusedLocationClient.lastLocation.await()
      if (last != null) return last.latitude to last.longitude
      val cts = CancellationTokenSource()
      val current =
        fusedLocationClient
          .getCurrentLocation(Priority.PRIORITY_BALANCED_POWER_ACCURACY, cts.token)
          .await()
      if (current != null) current.latitude to current.longitude else null
    } catch (_: Exception) {
      null
    }
  }

  suspend fun getPrayerTimesForCity(
    nowUtcMs: Long,
    city: WorldCity,
    method: PrayerCalcMethod,
    asrMethod: AsrMethod,
    isArabic: Boolean,
    fetchOnline: Boolean = true,
  ): PrayerDayTimes =
    withContext(Dispatchers.IO) {
      val tz = TimeZone.getTimeZone(city.zoneId)
      val dateKey = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = tz }.format(Date(nowUtcMs))
      val cacheKey = "${city.id}_${dateKey}_${method.id}_${asrMethod.id}"
      val displayCity = if (isArabic) city.nameAr else city.nameEn

      val cached = prayerCacheDao.getCachedPrayer(cacheKey)
      var overrides: Map<String, String>? =
        cached?.let {
          mapOf(
            "Fajr" to it.fajr,
            "Sunrise" to it.sunrise,
            "Dhuhr" to it.dhuhr,
            "Asr" to it.asr,
            "Maghrib" to it.maghrib,
            "Isha" to it.isha,
          )
        }
      var source = if (cached != null) "AlAdhan (Offline Cache)" else "Astronomical Engine"

      if (fetchOnline && cached == null) {
        try {
          val school = if (asrMethod == AsrMethod.HANAFI) 1 else 0
          val res =
            alAdhanApi.getTimings(
              unixSeconds = nowUtcMs / 1000L,
              latitude = city.latitude,
              longitude = city.longitude,
              method = method.aladhanMethodId,
              school = school,
            )
          val timings = res.data?.timings
          if (timings != null) {
            val cleanFajr = timings.fajr.substringBefore(" ")
            val cleanSunrise = timings.sunrise.substringBefore(" ")
            val cleanDhuhr = timings.dhuhr.substringBefore(" ")
            val cleanAsr = timings.asr.substringBefore(" ")
            val cleanMaghrib = timings.maghrib.substringBefore(" ")
            val cleanIsha = timings.isha.substringBefore(" ")
            prayerCacheDao.upsertPrayer(
              CachedPrayerEntity(
                cacheKey = cacheKey,
                dateKey = dateKey,
                cityName = displayCity,
                fajr = cleanFajr,
                sunrise = cleanSunrise,
                dhuhr = cleanDhuhr,
                asr = cleanAsr,
                maghrib = cleanMaghrib,
                isha = cleanIsha,
                updatedAtMs = System.currentTimeMillis(),
              )
            )
            overrides =
              mapOf(
                "Fajr" to cleanFajr,
                "Sunrise" to cleanSunrise,
                "Dhuhr" to cleanDhuhr,
                "Asr" to cleanAsr,
                "Maghrib" to cleanMaghrib,
                "Isha" to cleanIsha,
              )
            source = "AlAdhan Live API"
          }
        } catch (_: Exception) {
          // Graceful fallback to Astronomical Engine
        }
      }

      PrayerTimeCalculator.calculatePrayerTimes(
        nowUtcMs = nowUtcMs,
        latitude = city.latitude,
        longitude = city.longitude,
        zoneId = city.zoneId,
        cityName = displayCity,
        method = method,
        asrMethod = asrMethod,
        isArabic = isArabic,
        apiOverrides = overrides,
        sourceLabel = source,
      )
    }
}
