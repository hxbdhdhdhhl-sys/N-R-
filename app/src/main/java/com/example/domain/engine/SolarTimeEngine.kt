package com.example.domain.engine

import java.util.Calendar
import java.util.TimeZone
import kotlin.math.PI
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.tan

object SolarTimeEngine {
  data class SolarParams(
    val julianDay: Double,
    val declinationRad: Double,
    val eqOfTimeMinutes: Double,
  )

  fun computeSolarParams(utcEpochMs: Long): SolarParams {
    val cal =
      Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply { timeInMillis = utcEpochMs }
    val year = cal.get(Calendar.YEAR)
    val month = cal.get(Calendar.MONTH) + 1
    val day = cal.get(Calendar.DAY_OF_MONTH)
    val hour = cal.get(Calendar.HOUR_OF_DAY)
    val minute = cal.get(Calendar.MINUTE)
    val second = cal.get(Calendar.SECOND)

    val jd = julianDay(year, month, day) + (hour - 12.0) / 24.0 + minute / 1440.0 + second / 86400.0
    val d = jd - 2451545.0

    val g = normalizeDeg(357.529 + 0.98560028 * d)
    val q = normalizeDeg(280.459 + 0.98564736 * d)
    val gRad = Math.toRadians(g)
    val l = normalizeDeg(q + 1.915 * sin(gRad) + 0.020 * sin(2.0 * gRad))
    val lRad = Math.toRadians(l)
    val e = Math.toRadians(23.439 - 0.00000036 * d)

    val declRad = asin(sin(e) * sin(lRad))
    val raRad = atan2(cos(e) * sin(lRad), cos(lRad))
    var raDeg = Math.toDegrees(raRad)
    if (raDeg < 0) raDeg += 360.0
    val raHours = raDeg / 15.0
    val eqtHours = (q / 15.0) - raHours
    val normalizedEqtHours =
      when {
        eqtHours > 12.0 -> eqtHours - 24.0
        eqtHours < -12.0 -> eqtHours + 24.0
        else -> eqtHours
      }

    return SolarParams(
      julianDay = jd,
      declinationRad = declRad,
      eqOfTimeMinutes = normalizedEqtHours * 60.0,
    )
  }

  /**
   * Returns (sunriseUtcMinutes, sunsetUtcMinutes) from 00:00 UTC for a given date & coordinates.
   */
  fun computeSunriseSunsetUtcMinutes(
    utcEpochMs: Long,
    latitude: Double,
    longitude: Double,
  ): Pair<Double, Double> {
    val solar = computeSolarParams(utcEpochMs)
    val latRad = Math.toRadians(latitude.coerceIn(-89.5, 89.5))
    val zenithRad = Math.toRadians(90.833)
    val cosHa =
      (cos(zenithRad) / (cos(latRad) * cos(solar.declinationRad))) -
        (tan(latRad) * tan(solar.declinationRad))

    val solarNoonUtcMin = 720.0 - 4.0 * longitude - solar.eqOfTimeMinutes
    if (cosHa >= 1.0) return solarNoonUtcMin to solarNoonUtcMin // Polar night
    if (cosHa <= -1.0) return 0.0 to 1440.0 // Midnight sun

    val haDeg = Math.toDegrees(acos(cosHa.coerceIn(-1.0, 1.0)))
    val sunrise = solarNoonUtcMin - 4.0 * haDeg
    val sunset = solarNoonUtcMin + 4.0 * haDeg
    return sunrise to sunset
  }

  /**
   * Returns (subsolarLatitudeDeg, subsolarLongitudeDeg) at the given UTC timestamp.
   */
  fun computeSubsolarPoint(utcEpochMs: Long): Pair<Double, Double> {
    val solar = computeSolarParams(utcEpochMs)
    val cal =
      Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply { timeInMillis = utcEpochMs }
    val utcMinutes =
      cal.get(Calendar.HOUR_OF_DAY) * 60.0 +
        cal.get(Calendar.MINUTE) +
        cal.get(Calendar.SECOND) / 60.0
    var subLon = -(utcMinutes - 720.0 + solar.eqOfTimeMinutes) / 4.0
    while (subLon > 180.0) subLon -= 360.0
    while (subLon < -180.0) subLon += 360.0
    val subLat = Math.toDegrees(solar.declinationRad)
    return subLat to subLon
  }

  /**
   * Computes solar terminator (day/night boundary) as pairs of (longitudeDeg, latitudeDeg)
   * across [-180, 180] for rendering the interactive Day & Night World Map.
   */
  fun computeTerminatorCurve(utcEpochMs: Long): List<Pair<Double, Double>> {
    val (subLatDeg, subLonDeg) = computeSubsolarPoint(utcEpochMs)
    val declRad =
      Math.toRadians(
        if (kotlin.math.abs(subLatDeg) < 0.05) {
          if (subLatDeg >= 0) 0.05 else -0.05
        } else {
          subLatDeg
        }
      )
    val points = ArrayList<Pair<Double, Double>>(121)
    var lon = -180
    while (lon <= 180) {
      val hourAngleRad = Math.toRadians(lon - subLonDeg)
      val latRad = atan(-cos(hourAngleRad) / tan(declRad))
      val latDeg = Math.toDegrees(latRad).coerceIn(-85.0, 85.0)
      points.add(lon.toDouble() to latDeg)
      lon += 3
    }
    return points
  }

  fun isDaylightAt(utcEpochMs: Long, latitude: Double, longitude: Double): Boolean {
    val (subLatDeg, subLonDeg) = computeSubsolarPoint(utcEpochMs)
    val lat1 = Math.toRadians(latitude)
    val lat2 = Math.toRadians(subLatDeg)
    val dLon = Math.toRadians(longitude - subLonDeg)
    val cosZenith = sin(lat1) * sin(lat2) + cos(lat1) * cos(lat2) * cos(dLon)
    return cosZenith > -0.0145 // Sun above -0.833 deg horizon
  }

  private fun julianDay(year: Int, month: Int, day: Int): Double {
    var y = year
    var m = month
    if (m <= 2) {
      y -= 1
      m += 12
    }
    val a = y / 100
    val b = 2 - a + (a / 4)
    return kotlin.math.floor(365.25 * (y + 4716)) +
      kotlin.math.floor(30.6001 * (m + 1)) +
      day +
      b -
      1524.5
  }

  private fun normalizeDeg(deg: Double): Double {
    var d = deg % 360.0
    if (d < 0) d += 360.0
    return d
  }
}
