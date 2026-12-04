package com.example.domain.engine

import com.example.data.model.AsrMethod
import com.example.data.model.PrayerCalcMethod
import com.example.data.model.PrayerDayTimes
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.atan
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

object PrayerTimeCalculator {
  private const val KAABA_LAT = 21.422487
  private const val KAABA_LON = 39.826206

  /**
   * Computes exact Great-Circle Qibla bearing in degrees clockwise from True North [0, 360).
   */
  fun calculateQiblaBearing(latitude: Double, longitude: Double): Double {
    val phiK = Math.toRadians(KAABA_LAT)
    val lambdaK = Math.toRadians(KAABA_LON)
    val phi = Math.toRadians(latitude)
    val lambda = Math.toRadians(longitude)
    val deltaLambda = lambdaK - lambda
    val y = sin(deltaLambda)
    val x = cos(phi) * tan(phiK) - sin(phi) * cos(deltaLambda)
    var deg = Math.toDegrees(atan2(y, x))
    if (deg < 0) deg += 360.0
    return deg
  }

  /**
   * Computes Haversine distance to Makkah (Kaaba) in kilometers.
   */
  fun distanceToMakkahKm(latitude: Double, longitude: Double): Double {
    val r = 6371.0
    val dLat = Math.toRadians(KAABA_LAT - latitude)
    val dLon = Math.toRadians(KAABA_LON - longitude)
    val a =
      sin(dLat / 2) * sin(dLat / 2) +
        cos(Math.toRadians(latitude)) * cos(Math.toRadians(KAABA_LAT)) * sin(dLon / 2) * sin(dLon / 2)
    val c = 2 * atan2(sqrt(a), sqrt(1 - a))
    return r * c
  }

  fun calculatePrayerTimes(
    nowUtcMs: Long,
    latitude: Double,
    longitude: Double,
    zoneId: String,
    cityName: String,
    method: PrayerCalcMethod,
    asrMethod: AsrMethod,
    isArabic: Boolean,
    apiOverrides: Map<String, String>? = null,
    sourceLabel: String = "Astronomical Engine",
  ): PrayerDayTimes {
    val tz = TimeZone.getTimeZone(zoneId)
    val localCal = Calendar.getInstance(tz).apply { timeInMillis = nowUtcMs }
    val year = localCal.get(Calendar.YEAR)
    val month = localCal.get(Calendar.MONTH)
    val day = localCal.get(Calendar.DAY_OF_MONTH)

    val dayStartCal =
      Calendar.getInstance(tz).apply {
        clear()
        set(year, month, day, 0, 0, 0)
      }
    val dayStartMs = dayStartCal.timeInMillis
    val tzOffsetHours = tz.getOffset(dayStartMs) / 3_600_000.0

    val noonUtcCal =
      Calendar.getInstance(tz).apply {
        clear()
        set(year, month, day, 12, 0, 0)
      }
    val solar = SolarTimeEngine.computeSolarParams(noonUtcCal.timeInMillis)
    val latRad = Math.toRadians(latitude.coerceIn(-65.0, 65.0))
    val declRad = solar.declinationRad

    val dhuhrHours = 12.0 + tzOffsetHours - (longitude / 15.0) - (solar.eqOfTimeMinutes / 60.0)
    val sunriseDelta = sunAngleTimeDelta(latRad, declRad, 0.833) ?: 6.0
    val sunriseHours = dhuhrHours - sunriseDelta
    val sunsetHours = dhuhrHours + sunriseDelta

    val fajrDelta = sunAngleTimeDelta(latRad, declRad, method.fajrAngle) ?: (sunriseDelta + 1.5)
    val fajrHours = dhuhrHours - fajrDelta
    val imsakHours = fajrHours - (10.0 / 60.0)

    val asrAngleDeg = Math.toDegrees(atan(1.0 / (asrMethod.factor + tan(abs(latRad - declRad)))))
    val asrDelta = sunAngleTimeDelta(latRad, declRad, -asrAngleDeg) ?: 3.5
    val asrHours = dhuhrHours + asrDelta

    val maghribHours = sunsetHours + (2.0 / 60.0)
    val ishaHours =
      if (method.ishaFixedMinutes != null) {
        maghribHours + (method.ishaFixedMinutes / 60.0)
      } else {
        val ishaDelta = sunAngleTimeDelta(latRad, declRad, method.ishaAngle) ?: (sunriseDelta + 1.4)
        dhuhrHours + ishaDelta
      }

    fun hoursToEpoch(h: Double, overrideStr: String?): Long {
      if (overrideStr != null) {
        val parsed = parseHmToEpoch(tz, year, month, day, overrideStr)
        if (parsed != null) return parsed
      }
      val millis = (h * 3_600_000.0).toLong()
      return dayStartMs + millis
    }

    val imsakMs = hoursToEpoch(imsakHours, apiOverrides?.get("Imsak"))
    val fajrMs = hoursToEpoch(fajrHours, apiOverrides?.get("Fajr"))
    val sunriseMs = hoursToEpoch(sunriseHours, apiOverrides?.get("Sunrise"))
    val dhuhrMs = hoursToEpoch(dhuhrHours, apiOverrides?.get("Dhuhr"))
    val asrMs = hoursToEpoch(asrHours, apiOverrides?.get("Asr"))
    val maghribMs = hoursToEpoch(maghribHours, apiOverrides?.get("Maghrib"))
    val ishaMs = hoursToEpoch(ishaHours, apiOverrides?.get("Isha"))

    val timeFmt = SimpleDateFormat("HH:mm", Locale.US).apply { timeZone = tz }
    val dateFmt =
      SimpleDateFormat(if (isArabic) "EEEE، d MMMM yyyy" else "EEEE, MMM d, yyyy", if (isArabic) Locale("ar") else Locale.US)
        .apply { timeZone = tz }

    val prayers =
      listOf(
        Triple("الفجر", "Fajr", fajrMs),
        Triple("الشروق", "Sunrise", sunriseMs),
        Triple("الظهر", "Dhuhr", dhuhrMs),
        Triple("العصر", "Asr", asrMs),
        Triple("المغرب", "Maghrib", maghribMs),
        Triple("العشاء", "Isha", ishaMs),
      )

    val next =
      prayers.firstOrNull { it.third > nowUtcMs }
        ?: Triple("الفجر", "Fajr", fajrMs + 86_400_000L)

    val diffSec = ((next.third - nowUtcMs) / 1000L).coerceAtLeast(0L)
    val hrs = diffSec / 3600L
    val mins = (diffSec % 3600L) / 60L
    val secs = diffSec % 60L
    val countdown = String.format(Locale.US, "%02d:%02d:%02d", hrs, mins, secs)

    val hijriLabel = runCatching { HijriCalendarEngine.formatHijriDate(nowUtcMs, isArabic) }.getOrDefault("")
    return PrayerDayTimes(
      dateLabel = dateFmt.format(Date(nowUtcMs)),
      hijriLabel = hijriLabel,
      cityName = cityName,
      imsak = timeFmt.format(Date(imsakMs)),
      fajr = timeFmt.format(Date(fajrMs)),
      sunrise = timeFmt.format(Date(sunriseMs)),
      dhuhr = timeFmt.format(Date(dhuhrMs)),
      asr = timeFmt.format(Date(asrMs)),
      maghrib = timeFmt.format(Date(maghribMs)),
      isha = timeFmt.format(Date(ishaMs)),
      imsakEpochMs = imsakMs,
      fajrEpochMs = fajrMs,
      sunriseEpochMs = sunriseMs,
      dhuhrEpochMs = dhuhrMs,
      asrEpochMs = asrMs,
      maghribEpochMs = maghribMs,
      ishaEpochMs = ishaMs,
      nextPrayerNameAr = next.first,
      nextPrayerNameEn = next.second,
      nextPrayerTime = timeFmt.format(Date(next.third)),
      countdownText = countdown,
      sourceLabel = sourceLabel,
    )
  }

  private fun sunAngleTimeDelta(latRad: Double, declRad: Double, depressionDeg: Double): Double? {
    val angleRad = Math.toRadians(-depressionDeg)
    val numerator = sin(angleRad) - sin(latRad) * sin(declRad)
    val denominator = cos(latRad) * cos(declRad)
    if (abs(denominator) < 1e-9) return null
    val cosT = numerator / denominator
    if (cosT < -1.0 || cosT > 1.0) return null
    return Math.toDegrees(acos(cosT)) / 15.0
  }

  private fun parseHmToEpoch(
    tz: TimeZone,
    year: Int,
    month: Int,
    day: Int,
    rawTime: String,
  ): Long? {
    val clean = rawTime.substringBefore(" ").trim()
    val parts = clean.split(":")
    if (parts.size < 2) return null
    val h = parts[0].toIntOrNull()?.coerceIn(0, 23) ?: return null
    val m = parts[1].toIntOrNull()?.coerceIn(0, 59) ?: return null
    return Calendar.getInstance(tz).apply {
      clear()
      set(year, month, day, h, m, 0)
    }.timeInMillis
  }
}
