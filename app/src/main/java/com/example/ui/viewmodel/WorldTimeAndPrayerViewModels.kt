package com.example.ui.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.PreferencesDataStore
import com.example.data.model.AsrMethod
import com.example.data.model.ClockSyncStatus
import com.example.data.model.PrayerCalcMethod
import com.example.data.model.PrayerDayTimes
import com.example.data.model.WorldCity
import com.example.data.model.WorldCityCatalog
import com.example.data.model.WorldCityClock
import com.example.data.repository.PrayerQiblaRepository
import com.example.data.repository.WorldTimeRepository
import com.example.domain.engine.PrayerTimeCalculator
import com.example.notifications.AdhanScheduler
import com.example.sensors.CompassReading
import com.example.sensors.CompassSensorManager
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class KeyedPrayerSnapshot(
  val cityId: String,
  val dateKey: String,
  val methodId: String,
  val asrId: String,
  val times: PrayerDayTimes,
) {
  fun matches(cityId: String, dateKey: String, methodId: String, asrId: String): Boolean =
    this.cityId == cityId && this.dateKey == dateKey && this.methodId == methodId && this.asrId == asrId

  fun toOverridesMap(): Map<String, String> =
    mapOf(
      "Imsak" to times.imsak,
      "Fajr" to times.fajr,
      "Sunrise" to times.sunrise,
      "Dhuhr" to times.dhuhr,
      "Asr" to times.asr,
      "Maghrib" to times.maghrib,
      "Isha" to times.isha,
    )
}

class WorldTimeViewModel(
  private val worldTimeRepo: WorldTimeRepository,
  private val prefsStore: PreferencesDataStore,
) : ViewModel() {

  private val _clockOffsetMs = MutableStateFlow(0L)
  private val _syncStatus = MutableStateFlow(ClockSyncStatus.SYNCING)
  val syncStatus: StateFlow<ClockSyncStatus> = _syncStatus.asStateFlow()

  private val _lastSyncTimestampMs = MutableStateFlow(0L)
  val lastSyncTimestampMs: StateFlow<Long> = _lastSyncTimestampMs.asStateFlow()

  private val _searchQuery = MutableStateFlow("")
  val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

  val syncedUtcMs: StateFlow<Long> =
    worldTimeRepo
      .observeSyncedClockTicker { _clockOffsetMs.value }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), System.currentTimeMillis())

  init {
    viewModelScope.launch {
      val prefs = prefsStore.preferencesFlow.first()
      _clockOffsetMs.value = prefs.clockOffsetMs
      _lastSyncTimestampMs.value = prefs.lastClockSyncMs
      syncClockNow()
    }
  }

  fun syncClockNow() {
    viewModelScope.launch {
      _syncStatus.value = ClockSyncStatus.SYNCING
      val (status, offset) = worldTimeRepo.syncWithOnlineSources()
      if (status == ClockSyncStatus.SYNCED) {
        _clockOffsetMs.value = offset
        _lastSyncTimestampMs.value = System.currentTimeMillis()
      }
      _syncStatus.value = status
    }
  }

  fun updateSearchQuery(query: String) {
    _searchQuery.value = query
  }

  fun buildCityClocks(
    utcMs: Long,
    favoriteIds: Set<String>,
    query: String,
    isArabic: Boolean,
  ): List<WorldCityClock> {
    val q = query.trim().lowercase()
    val filtered =
      if (q.isBlank()) {
        val favs = WorldCityCatalog.allSearchableCities.filter { it.id in favoriteIds }
        val defaults = WorldCityCatalog.majorCities.take(30)
        (favs + defaults).distinctBy { it.id }
      } else {
        WorldCityCatalog.allSearchableCities
          .filter {
            it.nameAr.lowercase().contains(q) ||
              it.nameEn.lowercase().contains(q) ||
              it.countryAr.lowercase().contains(q) ||
              it.countryEn.lowercase().contains(q) ||
              it.zoneId.lowercase().contains(q)
          }
          .take(50)
      }
    return filtered.map { city ->
      worldTimeRepo.buildCityClock(city, utcMs, favoriteIds, isArabic)
    }
  }

  fun convertTime(
    source: WorldCity,
    target: WorldCity,
    hour: Int,
    minute: Int,
    utcMs: Long,
    isArabic: Boolean,
  ): String {
    return worldTimeRepo.convertTimeBetweenCities(source, target, hour, minute, utcMs, isArabic)
  }
}

class PrayerQiblaViewModel(
  private val appContext: Context,
  private val prayerRepo: PrayerQiblaRepository,
  private val prefsStore: PreferencesDataStore,
  compassManager: CompassSensorManager,
  worldTimeViewModel: WorldTimeViewModel,
) : ViewModel() {

  private val _selectedCity = MutableStateFlow(WorldCityCatalog.findById("makkah"))
  val selectedCity: StateFlow<WorldCity> = _selectedCity.asStateFlow()

  private val _deviceGpsCoords = MutableStateFlow<Pair<Double, Double>?>(null)
  val deviceGpsCoords: StateFlow<Pair<Double, Double>?> = _deviceGpsCoords.asStateFlow()

  private val _isUsingGps = MutableStateFlow(false)
  val isUsingGps: StateFlow<Boolean> = _isUsingGps.asStateFlow()

  private val _baseSnapshot = MutableStateFlow<KeyedPrayerSnapshot?>(null)
  private var refreshJob: Job? = null

  val compassReading: StateFlow<CompassReading> =
    compassManager
      .observeAzimuth()
      .stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000L),
        CompassReading(0f, hasHardwareSensor = false, accuracyLevel = 0),
      )

  val livePrayerTimes: StateFlow<PrayerDayTimes?> =
    combine(
      worldTimeViewModel.syncedUtcMs,
      _selectedCity,
      _deviceGpsCoords,
      prefsStore.preferencesFlow,
      _baseSnapshot,
    ) { utcMs, city, gps, prefs, snapshot ->
      val effectiveCity =
        if (gps != null && prefs.selectedCityId == "gps") {
          city.copy(
            id = "gps",
            nameAr = "موقعي الحالي",
            nameEn = "Current Location",
            latitude = gps.first,
            longitude = gps.second,
            zoneId = TimeZone.getDefault().id,
          )
        } else {
          city
        }
      val method =
        PrayerCalcMethod.entries.firstOrNull { it.id == prefs.calculationMethodId }
          ?: PrayerCalcMethod.UMM_AL_QURA
      val asr = AsrMethod.entries.firstOrNull { it.id == prefs.asrMethodId } ?: AsrMethod.SHAFI
      val isArabic = prefs.language == "ar"
      val tz = TimeZone.getTimeZone(effectiveCity.zoneId)
      val dateKey =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = tz }.format(Date(utcMs))

      val matchedSnapshot =
        snapshot?.takeIf { it.matches(effectiveCity.id, dateKey, method.id, asr.id) }

      PrayerTimeCalculator.calculatePrayerTimes(
        nowUtcMs = utcMs,
        latitude = effectiveCity.latitude,
        longitude = effectiveCity.longitude,
        zoneId = effectiveCity.zoneId,
        cityName = if (isArabic) effectiveCity.nameAr else effectiveCity.nameEn,
        method = method,
        asrMethod = asr,
        isArabic = isArabic,
        apiOverrides = matchedSnapshot?.toOverridesMap(),
        sourceLabel = matchedSnapshot?.times?.sourceLabel ?: "Astronomical Engine",
      )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

  init {
    viewModelScope.launch {
      prefsStore.preferencesFlow
        .map {
          listOf(
            it.selectedCityId,
            it.calculationMethodId,
            it.asrMethodId,
            it.adhanNotificationsEnabled.toString(),
            it.adhanFajrEnabled.toString(),
            it.adhanDhuhrEnabled.toString(),
            it.adhanAsrEnabled.toString(),
            it.adhanMaghribEnabled.toString(),
            it.adhanIshaEnabled.toString(),
            it.preAdhanMinutes.toString(),
          )
        }
        .distinctUntilChanged()
        .collect { items ->
          val cityId = items.first()
          if (cityId == "gps") {
            _isUsingGps.value = _deviceGpsCoords.value != null
            if (_deviceGpsCoords.value == null) {
              val fallbackCoords = prayerRepo.tryFetchDeviceCoordinates()
              if (fallbackCoords != null) {
                _deviceGpsCoords.value = fallbackCoords
                _isUsingGps.value = true
              } else {
                _selectedCity.value = WorldCityCatalog.findById("makkah")
                _isUsingGps.value = false
              }
            }
          } else {
            _isUsingGps.value = false
            _selectedCity.value = WorldCityCatalog.findById(cityId)
          }
          refreshPrayerTimes()
        }
    }
  }

  fun selectCity(city: WorldCity) {
    _isUsingGps.value = false
    _selectedCity.value = city
    _baseSnapshot.value = null
    viewModelScope.launch {
      prefsStore.setSelectedCityId(city.id)
      refreshPrayerTimes()
    }
  }

  fun refreshWithGpsLocation(onResult: (Boolean) -> Unit = {}) {
    viewModelScope.launch {
      val coords = prayerRepo.tryFetchDeviceCoordinates()
      if (coords != null) {
        _deviceGpsCoords.value = coords
        _isUsingGps.value = true
        _selectedCity.value =
          _selectedCity.value.copy(
            id = "gps",
            nameAr = "موقعي الحالي",
            nameEn = "Current Location",
            latitude = coords.first,
            longitude = coords.second,
            zoneId = TimeZone.getDefault().id,
          )
        _baseSnapshot.value = null
        prefsStore.setSelectedCityId("gps")
        refreshPrayerTimes()
        onResult(true)
      } else {
        onResult(false)
      }
    }
  }

  fun refreshPrayerTimes() {
    refreshJob?.cancel()
    refreshJob =
      viewModelScope.launch {
        val prefs = prefsStore.preferencesFlow.first()
        val method =
          PrayerCalcMethod.entries.firstOrNull { it.id == prefs.calculationMethodId }
            ?: PrayerCalcMethod.UMM_AL_QURA
        val asr = AsrMethod.entries.firstOrNull { it.id == prefs.asrMethodId } ?: AsrMethod.SHAFI
        val gps = _deviceGpsCoords.value
        val targetCity =
          if (gps != null && prefs.selectedCityId == "gps") {
            _selectedCity.value.copy(
              id = "gps",
              nameAr = "موقعي الحالي",
              nameEn = "Current Location",
              latitude = gps.first,
              longitude = gps.second,
              zoneId = TimeZone.getDefault().id,
            )
          } else {
            val resolvedId = if (prefs.selectedCityId == "gps") "makkah" else prefs.selectedCityId
            WorldCityCatalog.findById(resolvedId).also { _selectedCity.value = it }
          }
        val nowCorrectedMs = System.currentTimeMillis() + prefs.clockOffsetMs
        val tz = TimeZone.getTimeZone(targetCity.zoneId)
        val dateKey =
          SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = tz }.format(Date(nowCorrectedMs))

        val times =
          prayerRepo.getPrayerTimesForCity(
            nowUtcMs = nowCorrectedMs,
            city = targetCity,
            method = method,
            asrMethod = asr,
            isArabic = prefs.language == "ar",
            fetchOnline = true,
          )
        _baseSnapshot.value =
          KeyedPrayerSnapshot(
            cityId = targetCity.id,
            dateKey = dateKey,
            methodId = method.id,
            asrId = asr.id,
            times = times,
          )
        AdhanScheduler.scheduleDailyPrayers(
          context = appContext,
          times = times,
          enabled = prefs.adhanNotificationsEnabled,
          isArabic = prefs.language == "ar",
          prefs = prefs,
        )
      }
  }

  fun qiblaBearingAndDistance(): Pair<Double, Double> {
    val gps = if (_isUsingGps.value) _deviceGpsCoords.value else null
    val lat = gps?.first ?: _selectedCity.value.latitude
    val lon = gps?.second ?: _selectedCity.value.longitude
    return PrayerTimeCalculator.calculateQiblaBearing(lat, lon) to
      PrayerTimeCalculator.distanceToMakkahKm(lat, lon)
  }
}
