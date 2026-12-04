package com.example.ui.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.AudioPlaybackState
import com.example.audio.AudioPlayerController
import com.example.core.UiState
import com.example.data.cloud.CloudAuthResult
import com.example.data.cloud.CloudSyncSummary
import com.example.data.cloud.NurCloudAuthManager
import com.example.data.cloud.NurCloudSyncRepository
import com.example.data.cloud.authStateFlow
import com.example.data.local.BookmarkEntity
import com.example.data.local.DailyReadingGoalEntity
import com.example.data.local.DownloadedRecitationEntity
import com.example.data.local.FavoriteCityEntity
import com.example.data.local.HifzAndGoalDao
import com.example.data.local.HifzProgressEntity
import com.example.data.local.LocalAppPreferences
import com.example.data.local.PreferencesDataStore
import com.example.data.local.UserLocalDao
import com.example.data.local.WorshipLogEntity
import com.example.data.model.AyahItem
import com.example.data.model.FavoriteCityDoc
import com.example.data.model.QuranBookmark
import com.example.data.model.QuranCatalog
import com.example.data.model.ReciterInfo
import com.example.data.model.SurahSummary
import com.example.data.model.UserProfile
import com.example.data.model.WorldCity
import com.example.data.model.WorshipLog
import com.example.data.repository.QuranRepository
import com.example.data.repository.SurahPlaybackPlan
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

import com.example.audio.NurSoundEffectsPlayer
import com.example.core.AudioClarityProfile
import com.example.core.AudioQualityTier
import com.example.core.DeviceCapabilitiesSnapshot
import com.example.core.DevicePerformanceManager
import com.example.core.FpsResolutionEngine
import com.example.core.ResolvedPerformanceProfile

class SessionViewModel(
  private val userLocalDao: UserLocalDao,
  private val hifzDao: HifzAndGoalDao,
  private val prefsStore: PreferencesDataStore,
  private val authManager: NurCloudAuthManager,
  private val cloudSyncRepo: NurCloudSyncRepository,
  private val performanceManager: DevicePerformanceManager? = null,
  private val soundEffectsPlayer: NurSoundEffectsPlayer? = null,
) : ViewModel() {

  val localPrefs: StateFlow<LocalAppPreferences> =
    prefsStore.preferencesFlow.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5000L),
      initialValue = LocalAppPreferences(),
    )

  private val _fallbackSnapshot = MutableStateFlow(DeviceCapabilitiesSnapshot())
  val deviceCapabilities: StateFlow<DeviceCapabilitiesSnapshot> =
    performanceManager?.snapshot ?: _fallbackSnapshot.asStateFlow()

  val resolvedPerformanceProfile: StateFlow<ResolvedPerformanceProfile> =
    combine(localPrefs, deviceCapabilities) { prefs, snap ->
      FpsResolutionEngine.resolveProfile(prefs, snap)
    }.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5000L),
      initialValue = ResolvedPerformanceProfile(),
    )

  val currentUser: StateFlow<FirebaseUser?> =
    Firebase.auth
      .authStateFlow()
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = runCatching { Firebase.auth.currentUser }.getOrNull(),
      )

  private val _cloudAuthLoading = MutableStateFlow(false)
  val cloudAuthLoading: StateFlow<Boolean> = _cloudAuthLoading.asStateFlow()

  private val _cloudSyncSummary = MutableStateFlow<CloudSyncSummary?>(null)
  val cloudSyncSummary: StateFlow<CloudSyncSummary?> = _cloudSyncSummary.asStateFlow()

  val profileState: StateFlow<UiState<UserProfile?>> =
    combine(prefsStore.preferencesFlow, currentUser) { prefs, fbUser ->
      val defaultName = if (prefs.language == "ar") "قارئ نور" else "NŪR Companion"
      val resolvedName = prefs.displayName.ifBlank { fbUser?.displayName ?: defaultName }
      UiState.Success<UserProfile?>(
        UserProfile(
          id = fbUser?.uid ?: "local_user",
          userId = fbUser?.uid ?: "local_user",
          displayName = resolvedName,
          email = fbUser?.email.orEmpty(),
          role = "user",
          language = prefs.language,
          themeMode = prefs.themeMode,
          preferredReciterId = prefs.preferredReciterId,
          calculationMethod = prefs.calculationMethodId,
          khatmahPage = prefs.khatmahPage.toLong(),
          totalTasbihCount = prefs.localTasbihCount,
          quranPagesRead = prefs.quranPagesRead,
        )
      )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

  val bookmarksState: StateFlow<UiState<List<QuranBookmark>>> =
    userLocalDao
      .observeBookmarks()
      .map<List<BookmarkEntity>, UiState<List<QuranBookmark>>> { entities ->
        UiState.Success(
          entities.map { entity ->
            QuranBookmark(
              id = entity.id,
              userId = currentUser.value?.uid ?: "local_user",
              surahNumber = entity.surahNumber.toLong(),
              ayahNumber = entity.ayahNumber.toLong(),
              surahName = entity.surahName,
              ayahText = entity.ayahText,
              note = entity.note,
            )
          }
        )
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

  val worshipLogsState: StateFlow<UiState<List<WorshipLog>>> =
    userLocalDao
      .observeWorshipLogs()
      .map<List<WorshipLogEntity>, UiState<List<WorshipLog>>> { entities ->
        UiState.Success(
          entities.map { entity ->
            WorshipLog(
              id = entity.dateKey,
              userId = currentUser.value?.uid ?: "local_user",
              dateKey = entity.dateKey,
              fajr = entity.fajr,
              dhuhr = entity.dhuhr,
              asr = entity.asr,
              maghrib = entity.maghrib,
              isha = entity.isha,
              morningAdhkar = entity.morningAdhkar,
              eveningAdhkar = entity.eveningAdhkar,
              fasting = entity.fasting,
              quranPagesRead = entity.quranPagesRead,
              tasbihCount = entity.tasbihCount,
            )
          }
        )
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

  val favoriteCitiesState: StateFlow<List<FavoriteCityDoc>> =
    userLocalDao
      .observeFavoriteCities()
      .map { entities ->
        entities.map { entity ->
          FavoriteCityDoc(
            id = entity.cityId,
            userId = currentUser.value?.uid ?: "local_user",
            cityId = entity.cityId,
            cityName = entity.cityName,
            country = entity.country,
            zoneId = entity.zoneId,
            latitude = entity.latitude,
            longitude = entity.longitude,
          )
        }
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

  val hifzProgressState: StateFlow<List<HifzProgressEntity>> =
    hifzDao.observeHifzProgress().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

  val dailyReadingGoals: StateFlow<List<DailyReadingGoalEntity>> =
    hifzDao.observeReadingGoals().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

  val dailyAdhkarCounts: StateFlow<Map<String, Int>> =
    prefsStore.preferencesFlow
      .map { prefs ->
        if (prefs.dailyAdhkarDateKey != todayDateKey() || prefs.dailyAdhkarCountsRaw.isBlank()) {
          emptyMap()
        } else {
          prefs.dailyAdhkarCountsRaw
            .split(";")
            .mapNotNull { entry ->
              val parts = entry.split(":")
              if (parts.size == 2) parts[0] to (parts[1].toIntOrNull() ?: return@mapNotNull null)
              else null
            }
            .toMap()
        }
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyMap())

  private val _statusBanner = MutableStateFlow<String?>(null)
  val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

  fun showBanner(message: String) {
    _statusBanner.value = message
  }

  fun clearBanner() {
    _statusBanner.value = null
  }

  fun signInWithGoogle(activityContext: Context) {
    if (_cloudAuthLoading.value) return
    val isArabic = localPrefs.value.language == "ar"
    viewModelScope.launch {
      _cloudAuthLoading.value = true
      when (val res = authManager.signInWithGoogle(activityContext)) {
        is CloudAuthResult.Success -> {
          _cloudAuthLoading.value = false
          val label = res.user.email ?: res.user.displayName ?: "Google"
          _statusBanner.value =
            if (isArabic) "تم تسجيل الدخول: $label" else "Signed in with Google: $label"
          syncCloudNow()
        }
        CloudAuthResult.Cancelled -> {
          _cloudAuthLoading.value = false
          _statusBanner.value =
            if (isArabic) "تم إلغاء تسجيل الدخول إلى Google" else "Google Sign-In cancelled"
        }
        CloudAuthResult.NoCredential -> {
          _cloudAuthLoading.value = false
          _statusBanner.value =
            if (isArabic) "لا يوجد حساب Google مسجل على الجهاز — يستمر العمل محلياً دون إنترنت"
            else "No Google account available on device — local offline mode stays active"
        }
        is CloudAuthResult.Error -> {
          _cloudAuthLoading.value = false
          _statusBanner.value =
            if (isArabic) "تعذر تسجيل الدخول: ${res.message}" else "Sign-In failed: ${res.message}"
        }
      }
    }
  }

  fun trySilentGoogleSignIn(activityContext: Context) {
    viewModelScope.launch {
      val res = authManager.trySilentSignIn(activityContext)
      if (res is CloudAuthResult.Success && localPrefs.value.cloudSyncEnabled) {
        syncCloudNow()
      }
    }
  }

  fun signOut() {
    val isArabic = localPrefs.value.language == "ar"
    viewModelScope.launch {
      _cloudAuthLoading.value = true
      authManager.signOut()
      prefsStore.setCloudSyncEnabled(false)
      _cloudSyncSummary.value = null
      _cloudAuthLoading.value = false
      _statusBanner.value =
        if (isArabic) "تم تسجيل الخروج مع الاحتفاظ ببياناتك محلياً"
        else "Signed out; local device data preserved"
    }
  }

  fun syncCloudNow() {
    if (_cloudAuthLoading.value) return
    val isArabic = localPrefs.value.language == "ar"
    viewModelScope.launch {
      _cloudAuthLoading.value = true
      val res = cloudSyncRepo.syncAllForSignedInUser()
      _cloudAuthLoading.value = false
      res.fold(
        onSuccess = { summary ->
          _cloudSyncSummary.value = summary
          val totalItems =
            summary.syncedBookmarks + summary.syncedCities + summary.syncedWorshipLogs + summary.syncedHifzEntries
          _statusBanner.value =
            if (isArabic) "تمت المزامنة السحابية بنجاح ($totalItems عنصر)"
            else "Cloud sync complete ($totalItems items synced)"
        },
        onFailure = { err ->
          _statusBanner.value =
            if (isArabic) "تعذرت المزامنة السحابية: ${err.localizedMessage ?: ""}"
            else "Cloud sync failed: ${err.localizedMessage ?: "error"}"
        },
      )
    }
  }

  fun setDisplayName(name: String) {
    viewModelScope.launch { prefsStore.setDisplayName(name) }
  }

  fun setLanguage(lang: String) {
    viewModelScope.launch { prefsStore.setLanguage(lang) }
  }

  fun setThemeMode(mode: String) {
    viewModelScope.launch { prefsStore.setThemeMode(mode) }
  }

  fun setQuranFontSize(sizeSp: Float) {
    viewModelScope.launch { prefsStore.setQuranFontSize(sizeSp) }
  }

  fun setPreferredReciter(reciterId: String) {
    viewModelScope.launch { prefsStore.setPreferredReciter(reciterId) }
  }

  fun setCalculationMethod(methodId: String) {
    viewModelScope.launch { prefsStore.setCalculationMethod(methodId) }
  }

  fun setAsrMethod(asrId: String) {
    viewModelScope.launch { prefsStore.setAsrMethod(asrId) }
  }

  fun setAdhanEnabled(enabled: Boolean) {
    viewModelScope.launch { prefsStore.setAdhanEnabled(enabled) }
  }

  fun setAdhanPrayerToggle(prayerKey: String, enabled: Boolean) {
    viewModelScope.launch { prefsStore.setAdhanPrayerToggle(prayerKey, enabled) }
  }

  fun setPreAdhanMinutes(minutes: Int) {
    viewModelScope.launch { prefsStore.setPreAdhanMinutes(minutes) }
  }

  fun setSaveAiHistoryPrivacy(enabled: Boolean) {
    viewModelScope.launch { prefsStore.setSaveAiHistoryPrivacy(enabled) }
  }

  fun setAiModelTier(modelTier: String) {
    viewModelScope.launch { prefsStore.setAiModelTier(modelTier) }
  }

  fun setQuranApiProvider(provider: String) {
    viewModelScope.launch { prefsStore.setQuranApiProvider(provider) }
  }

  fun setPrayerApiProvider(provider: String) {
    viewModelScope.launch { prefsStore.setPrayerApiProvider(provider) }
  }

  // NŪR 2.1 Audio & Performance Controls
  fun refreshDeviceDiagnostics() {
    performanceManager?.refresh()
  }

  fun setAudioQualityTier(tier: String) {
    viewModelScope.launch { prefsStore.setAudioQualityTier(tier) }
  }

  fun setAudioClarityProfile(profile: String) {
    viewModelScope.launch { prefsStore.setAudioClarityProfile(profile) }
  }

  fun setQuranVolume(volume: Float) {
    viewModelScope.launch { prefsStore.setQuranVolume(volume) }
  }

  fun setEffectsVolume(volume: Float) {
    viewModelScope.launch { prefsStore.setEffectsVolume(volume) }
  }

  fun toggleAudioMute() {
    val next = !localPrefs.value.isAudioMuted
    viewModelScope.launch { prefsStore.setAudioMuted(next) }
  }

  fun setAudioMuted(muted: Boolean) {
    viewModelScope.launch { prefsStore.setAudioMuted(muted) }
  }

  fun setFpsMode(mode: String) {
    viewModelScope.launch {
      prefsStore.setFpsMode(mode)
      performanceManager?.refresh()
    }
  }

  fun setAutoPerformanceEnabled(enabled: Boolean) {
    viewModelScope.launch {
      prefsStore.setAutoPerformanceEnabled(enabled)
      performanceManager?.refresh()
    }
  }

  fun setAnimationQuality(quality: String) {
    viewModelScope.launch { prefsStore.setAnimationQuality(quality) }
  }

  fun setBatteryOptimizationEnabled(enabled: Boolean) {
    viewModelScope.launch {
      prefsStore.setBatteryOptimizationEnabled(enabled)
      performanceManager?.refresh()
    }
  }

  fun applyRecommendedPerformanceSettings() {
    val snap = performanceManager?.refresh() ?: deviceCapabilities.value
    val (recFps, recAnim, recBatt) = FpsResolutionEngine.resolveRecommendedSettings(snap)
    val isArabic = localPrefs.value.language == "ar"
    viewModelScope.launch {
      prefsStore.setFpsMode(recFps.id)
      prefsStore.setAnimationQuality(recAnim.id)
      prefsStore.setBatteryOptimizationEnabled(recBatt)
      prefsStore.setAutoPerformanceEnabled(true)
      soundEffectsPlayer?.playCompletionChime(localPrefs.value.effectsVolume, localPrefs.value.isAudioMuted)
      _statusBanner.value =
        if (isArabic) "تم تطبيق الإعدادات المثلى لجهازك (${recFps.labelAr})"
        else "Applied recommended device settings (${recFps.labelEn})"
    }
  }

  fun restoreAudioDefaults() {
    val isArabic = localPrefs.value.language == "ar"
    viewModelScope.launch {
      prefsStore.restoreAudioDefaults()
      soundEffectsPlayer?.playCompletionChime(0.65f, false)
      _statusBanner.value =
        if (isArabic) "تمت استعادة إعدادات الصوت الافتراضية"
        else "Audio defaults restored"
    }
  }

  fun restoreAllAudioAndPerformanceDefaults() {
    val isArabic = localPrefs.value.language == "ar"
    viewModelScope.launch {
      prefsStore.restoreAllAudioAndPerformanceDefaults()
      performanceManager?.refresh()
      soundEffectsPlayer?.playCompletionChime(0.65f, false)
      _statusBanner.value =
        if (isArabic) "تمت استعادة جميع إعدادات الصوت والأداء"
        else "Audio and performance defaults restored"
    }
  }

  fun playTestSoundEffect() {
    val prefs = localPrefs.value
    soundEffectsPlayer?.playCompletionChime(prefs.effectsVolume, prefs.isAudioMuted)
  }

  fun setDailyGoalPages(pages: Int) {
    val clamped = pages.coerceIn(1, 40)
    viewModelScope.launch {
      prefsStore.setDailyKhatmahGoalPages(clamped)
      val key = todayDateKey()
      val existing = hifzDao.getGoalForDay(key)
      hifzDao.upsertReadingGoal(
        DailyReadingGoalEntity(
          dateKey = key,
          pagesRead = existing?.pagesRead ?: 0,
          goalPages = clamped,
          minutesSpent = existing?.minutesSpent ?: 0,
          updatedAtMs = System.currentTimeMillis(),
        )
      )
    }
  }

  private suspend fun recordTodayPagesRead(deltaPages: Int) {
    if (deltaPages <= 0) return
    val key = todayDateKey()
    val prefs = prefsStore.preferencesFlow.first()
    val existing = hifzDao.getGoalForDay(key)
    hifzDao.upsertReadingGoal(
      DailyReadingGoalEntity(
        dateKey = key,
        pagesRead = (existing?.pagesRead ?: 0) + deltaPages,
        goalPages = existing?.goalPages ?: prefs.dailyKhatmahGoalPages,
        minutesSpent = (existing?.minutesSpent ?: 0) + (deltaPages * 2),
        updatedAtMs = System.currentTimeMillis(),
      )
    )
    updateTodayWorship { log -> log.copy(quranPagesRead = log.quranPagesRead + deltaPages.toLong()) }
  }

  fun logDailyReadingPages(deltaPages: Int) {
    if (deltaPages <= 0) return
    viewModelScope.launch {
      val nextPage = (localPrefs.value.khatmahPage + deltaPages).coerceIn(1, 604)
      prefsStore.saveKhatmahProgress(page = nextPage, pagesReadDelta = deltaPages.toLong())
      recordTodayPagesRead(deltaPages)
      _statusBanner.value =
        if (localPrefs.value.language == "ar") "تم تسجيل قراءة $deltaPages صفحة"
        else "Logged $deltaPages Quran page(s)"
    }
  }

  fun updateKhatmahProgress(page: Int, pagesReadDelta: Long = 1L) {
    viewModelScope.launch {
      val clamped = page.coerceIn(1, 604)
      prefsStore.saveKhatmahProgress(page = clamped, pagesReadDelta = pagesReadDelta)
      recordTodayPagesRead(pagesReadDelta.toInt().coerceAtLeast(0))
      _statusBanner.value =
        if (localPrefs.value.language == "ar") "تم تحديث تقدم الختمة إلى صفحة $clamped"
        else "Khatmah updated to page $clamped"
    }
  }

  fun updateSurahHifz(surahNumber: Int, totalAyahs: Int, memorizedAyahs: Int, notes: String = "") {
    val sNum = surahNumber.coerceIn(1, 114)
    val safeTotal = totalAyahs.coerceAtLeast(1)
    val safeMem = memorizedAyahs.coerceIn(0, safeTotal)
    val mastery = ((safeMem * 100) / safeTotal).coerceIn(0, 100)
    val now = System.currentTimeMillis()
    viewModelScope.launch {
      val existing = hifzDao.getHifzForSurah(sNum)
      hifzDao.upsertHifz(
        HifzProgressEntity(
          surahNumber = sNum,
          memorizedAyahs = safeMem,
          totalAyahs = safeTotal,
          revisionCount = existing?.revisionCount ?: 0,
          masteryPercent = mastery,
          lastReviewedMs = now,
          nextReviewMs = now + 2L * 86_400_000L,
          notes = notes.take(300),
        )
      )
    }
  }

  fun markSurahReviewed(surahNumber: Int, totalAyahs: Int) {
    val sNum = surahNumber.coerceIn(1, 114)
    val now = System.currentTimeMillis()
    viewModelScope.launch {
      val existing = hifzDao.getHifzForSurah(sNum)
      val nextRevisions = (existing?.revisionCount ?: 0) + 1
      val intervalDays = minOf(30, 1 shl (nextRevisions.coerceAtMost(4)))
      val nextDue = now + intervalDays.toLong() * 86_400_000L
      val mem = existing?.memorizedAyahs ?: totalAyahs
      val tot = (existing?.totalAyahs ?: totalAyahs).coerceAtLeast(1)
      val mastery = ((mem * 100) / tot).coerceIn(0, 100)
      hifzDao.upsertHifz(
        HifzProgressEntity(
          surahNumber = sNum,
          memorizedAyahs = mem,
          totalAyahs = tot,
          revisionCount = nextRevisions,
          masteryPercent = mastery,
          lastReviewedMs = now,
          nextReviewMs = nextDue,
          notes = existing?.notes.orEmpty(),
        )
      )
      _statusBanner.value =
        if (localPrefs.value.language == "ar") "تمت مراجعة السورة ($nextRevisions) • المراجعة القادمة بعد $intervalDays يوم"
        else "Surah reviewed (#$nextRevisions) • Next review in $intervalDays day(s)"
    }
  }

  fun saveBookmark(surahNumber: Int, ayahNumber: Int, surahName: String, ayahText: String, note: String = "") {
    viewModelScope.launch {
      val id = "bm_${surahNumber}_${ayahNumber}"
      userLocalDao.upsertBookmark(
        BookmarkEntity(
          id = id,
          surahNumber = surahNumber.coerceIn(1, 114),
          ayahNumber = ayahNumber.coerceIn(1, 286),
          surahName = surahName.ifBlank { "Surah $surahNumber" }.take(80),
          ayahText = ayahText.ifBlank { "Ayah $ayahNumber" }.take(1500),
          note = note.take(500),
          createdAtMs = System.currentTimeMillis(),
        )
      )
      _statusBanner.value =
        if (localPrefs.value.language == "ar") "تم حفظ العلامة المرجعية" else "Bookmark saved"
    }
  }

  fun deleteBookmark(bookmarkId: String) {
    viewModelScope.launch { userLocalDao.deleteBookmark(bookmarkId) }
  }

  fun toggleFavoriteCity(city: WorldCity) {
    viewModelScope.launch {
      val favIds = favoriteCitiesState.value.map { it.cityId }.toSet()
      if (city.id in favIds) {
        userLocalDao.deleteFavoriteCity(city.id)
      } else {
        userLocalDao.upsertFavoriteCity(
          FavoriteCityEntity(
            cityId = city.id,
            cityName = city.nameEn.ifBlank { city.nameAr },
            country = city.countryEn.ifBlank { city.countryAr },
            zoneId = city.zoneId,
            latitude = city.latitude,
            longitude = city.longitude,
            createdAtMs = System.currentTimeMillis(),
          )
        )
      }
    }
  }

  fun setDhikrRemainingCount(dhikrId: String, remaining: Int) {
    viewModelScope.launch {
      val current = dailyAdhkarCounts.value.toMutableMap()
      current[dhikrId] = remaining.coerceAtLeast(0)
      prefsStore.saveDailyAdhkarCounts(todayDateKey(), current)
    }
  }

  fun todayDateKey(): String {
    return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
  }

  fun updateTodayWorship(transform: (WorshipLog) -> WorshipLog) {
    viewModelScope.launch {
      val key = todayDateKey()
      val existingEntity = userLocalDao.getWorshipLog(key)
      val uid = currentUser.value?.uid ?: "local_user"
      val existing =
        if (existingEntity != null) {
          WorshipLog(
            id = existingEntity.dateKey,
            userId = uid,
            dateKey = existingEntity.dateKey,
            fajr = existingEntity.fajr,
            dhuhr = existingEntity.dhuhr,
            asr = existingEntity.asr,
            maghrib = existingEntity.maghrib,
            isha = existingEntity.isha,
            morningAdhkar = existingEntity.morningAdhkar,
            eveningAdhkar = existingEntity.eveningAdhkar,
            fasting = existingEntity.fasting,
            quranPagesRead = existingEntity.quranPagesRead,
            tasbihCount = existingEntity.tasbihCount,
          )
        } else {
          WorshipLog(id = key, userId = uid, dateKey = key)
        }
      val updated = transform(existing)
      userLocalDao.upsertWorshipLog(
        WorshipLogEntity(
          dateKey = key,
          fajr = updated.fajr,
          dhuhr = updated.dhuhr,
          asr = updated.asr,
          maghrib = updated.maghrib,
          isha = updated.isha,
          morningAdhkar = updated.morningAdhkar,
          eveningAdhkar = updated.eveningAdhkar,
          fasting = updated.fasting,
          quranPagesRead = updated.quranPagesRead,
          tasbihCount = updated.tasbihCount,
          updatedAtMs = System.currentTimeMillis(),
        )
      )
    }
  }

  fun incrementTasbih(delta: Long = 1L) {
    viewModelScope.launch {
      val prefs = localPrefs.value
      soundEffectsPlayer?.playSoftClick(prefs.effectsVolume, prefs.isAudioMuted)
      prefsStore.addLocalTasbih(delta)
      updateTodayWorship { log -> log.copy(tasbihCount = log.tasbihCount + delta) }
    }
  }
}

class QuranViewModel(
  private val quranRepo: QuranRepository,
  private val prefsStore: PreferencesDataStore,
  private val audioController: AudioPlayerController,
) : ViewModel() {

  val surahsState: StateFlow<List<SurahSummary>> =
    quranRepo.surahsFlow.stateIn(
      viewModelScope,
      SharingStarted.WhileSubscribed(5000L),
      QuranCatalog.all114Surahs,
    )

  val downloadsState: StateFlow<List<DownloadedRecitationEntity>> =
    quranRepo.downloadsFlow.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

  val audioState: StateFlow<AudioPlaybackState> = audioController.state

  private val _reciters = MutableStateFlow(quranRepo.curatedReciters)
  val reciters: StateFlow<List<ReciterInfo>> = _reciters.asStateFlow()

  private val _currentSurahNumber = MutableStateFlow(1)
  val currentSurahNumber: StateFlow<Int> = _currentSurahNumber.asStateFlow()

  private val _targetAyahNumber = MutableStateFlow(1)
  val targetAyahNumber: StateFlow<Int> = _targetAyahNumber.asStateFlow()

  private val _readerState = MutableStateFlow<UiState<List<AyahItem>>>(UiState.Loading)
  val readerState: StateFlow<UiState<List<AyahItem>>> = _readerState.asStateFlow()

  private val _searchResults = MutableStateFlow<UiState<List<AyahItem>>>(UiState.Success(emptyList()))
  val searchResults: StateFlow<UiState<List<AyahItem>>> = _searchResults.asStateFlow()

  private val _downloadProgress = MutableStateFlow<Map<String, Float>>(emptyMap())
  val downloadProgress: StateFlow<Map<String, Float>> = _downloadProgress.asStateFlow()

  private var loadSurahJob: Job? = null
  private var searchJob: Job? = null
  private var playbackJob: Job? = null
  private var lastPlayAction: (() -> Unit)? = null

  init {
    viewModelScope.launch {
      quranRepo.refreshSurahsIfNeeded()
      val liveReciters = quranRepo.fetchRecitersCatalog()
      _reciters.value = liveReciters
      val prefs = prefsStore.preferencesFlow.first()
      loadSurah(prefs.lastReadSurah.coerceIn(1, 114), targetAyah = prefs.lastReadAyah.coerceAtLeast(1))
    }
    viewModelScope.launch {
      prefsStore.preferencesFlow
        .map { it.preferredReciterId }
        .distinctUntilChanged()
        .collect { newReciterId ->
          val current = _readerState.value
          if (current is UiState.Success && current.data.isNotEmpty()) {
            _readerState.value = UiState.Success(quranRepo.remapAyahsForReciter(current.data, newReciterId))
          }
        }
    }
    viewModelScope.launch {
      prefsStore.preferencesFlow
        .map { prefs ->
          listOf(
            prefs.quranVolume,
            prefs.effectsVolume,
            prefs.isAudioMuted,
            prefs.audioQualityTier,
            prefs.audioClarityProfile,
            prefs.preferredPlaybackSpeed,
          )
        }
        .distinctUntilChanged()
        .collect {
          val prefs = prefsStore.preferencesFlow.first()
          audioController.syncAudioSettings(
            quranVolume = prefs.quranVolume,
            effectsVolume = prefs.effectsVolume,
            isMuted = prefs.isAudioMuted,
            qualityTier = AudioQualityTier.fromId(prefs.audioQualityTier),
            clarityProfile = AudioClarityProfile.fromId(prefs.audioClarityProfile),
            speed = prefs.preferredPlaybackSpeed,
          )
        }
    }
  }

  fun loadSurah(surahNumber: Int, targetAyah: Int = 1, forceRefresh: Boolean = false) {
    val clamped = surahNumber.coerceIn(1, 114)
    _currentSurahNumber.value = clamped
    _targetAyahNumber.value = targetAyah.coerceAtLeast(1)
    loadSurahJob?.cancel()
    loadSurahJob =
      viewModelScope.launch {
        _readerState.value = UiState.Loading
        val prefs = prefsStore.preferencesFlow.first()
        val res =
          quranRepo.getSurahAyahs(
            surahNumber = clamped,
            reciterId = prefs.preferredReciterId,
            tafsirEdition = prefs.preferredTafsirEdition,
            translationEdition = prefs.preferredTranslationEdition,
            forceRefresh = forceRefresh,
          )
        res.fold(
          onSuccess = { ayahs ->
            _readerState.value = UiState.Success(ayahs)
            val ayahItem = ayahs.firstOrNull { it.numberInSurah == targetAyah } ?: ayahs.firstOrNull()
            val firstPage = ayahItem?.page ?: 1
            prefsStore.saveLastRead(clamped, ayahItem?.numberInSurah ?: 1, firstPage)
          },
          onFailure = { err ->
            val msg =
              if (prefs.language == "ar") "تعذر تحميل السورة، تحقق من الاتصال بالإنترنت ثم أعد المحاولة."
              else err.localizedMessage ?: "Failed to load Surah $clamped. Check internet and retry."
            _readerState.value = UiState.Error(msg)
          },
        )
      }
  }

  fun openJuz(juzNumber: Int, onResolved: (Int, Int) -> Unit) {
    viewModelScope.launch {
      val res = quranRepo.getJuzSurahStart(juzNumber)
      val (surah, ayah) = res.getOrDefault(QuranCatalog.juzStartSurah(juzNumber) to 1)
      loadSurah(surah, targetAyah = ayah)
      onResolved(surah, ayah)
    }
  }

  fun openMushafPage(pageNumber: Int, onResolved: (Int, Int) -> Unit) {
    viewModelScope.launch {
      val clampedPage = pageNumber.coerceIn(1, 604)
      val res = quranRepo.getPageSurahStart(clampedPage)
      val (surah, ayah) = res.getOrDefault(QuranCatalog.findSurahForPage(clampedPage) to 1)
      loadSurah(surah, targetAyah = ayah)
      onResolved(surah, ayah)
    }
  }

  fun searchQuran(query: String) {
    searchJob?.cancel()
    if (query.isBlank()) {
      _searchResults.value = UiState.Success(emptyList())
      return
    }
    searchJob =
      viewModelScope.launch {
        delay(220L)
        _searchResults.value = UiState.Loading
        val prefs = prefsStore.preferencesFlow.first()
        val res = quranRepo.searchQuran(query, prefs.preferredReciterId)
        _searchResults.value =
          res.fold(
            onSuccess = { UiState.Success(it) },
            onFailure = {
              UiState.Error(
                if (prefs.language == "ar") "لم يتم العثور على نتائج مطابقة دون إنترنت"
                else it.localizedMessage ?: "No matching verses found offline"
              )
            },
          )
      }
  }

  private fun findReciterInfo(reciterId: String): ReciterInfo {
    return _reciters.value.firstOrNull { it.id == reciterId }
      ?: quranRepo.curatedReciters.firstOrNull { it.id == reciterId }
      ?: ReciterInfo(reciterId, reciterId, reciterId, "Murattal", "128")
  }

  fun playFromAyah(ayahIndex: Int) {
    val ayahs = (_readerState.value as? UiState.Success)?.data ?: return
    if (ayahs.isEmpty()) return
    val surahNum = _currentSurahNumber.value
    val surah = surahsState.value.firstOrNull { it.number == surahNum }
    lastPlayAction = { playFromAyah(ayahIndex) }
    playbackJob?.cancel()
    playbackJob =
      viewModelScope.launch {
        val prefs = prefsStore.preferencesFlow.first()
        val reciter = findReciterInfo(prefs.preferredReciterId)
        val reciterName = if (prefs.language == "ar") reciter.nameArabic else reciter.nameEnglish
        val surahTitle =
          if (prefs.language == "ar") surah?.nameArabic ?: "سورة $surahNum"
          else surah?.nameEnglish ?: "Surah $surahNum"
        audioController.markBuffering(surahNum, surahTitle, reciter.id, reciterName)

        val qualityTier = AudioQualityTier.fromId(prefs.audioQualityTier)
        val resolvedAyahs =
          quranRepo.resolveAyahQueueForSurah(
            surahNumber = surahNum,
            reciter = reciter,
            existingAyahs = ayahs,
            qualityTier = qualityTier,
          ).getOrElse { ayahs }
        if (resolvedAyahs.isNotEmpty()) {
          _readerState.value = UiState.Success(resolvedAyahs)
          audioController.playAyahQueue(
            ayahs = resolvedAyahs,
            startIndex = ayahIndex,
            surahNumber = surahNum,
            surahName = surahTitle,
            reciterId = reciter.id,
            reciterName = reciterName,
          )
        }
      }
  }

  fun playFullSurah(surah: SurahSummary, reciter: ReciterInfo) {
    lastPlayAction = { playFullSurah(surah, reciter) }
    playbackJob?.cancel()
    playbackJob =
      viewModelScope.launch {
        val prefs = prefsStore.preferencesFlow.first()
        val qualityTier = AudioQualityTier.fromId(prefs.audioQualityTier)
        val surahTitle = if (prefs.language == "ar") surah.nameArabic else surah.nameEnglish
        val reciterTitle = if (prefs.language == "ar") reciter.nameArabic else reciter.nameEnglish
        audioController.markBuffering(surah.number, surahTitle, reciter.id, reciterTitle)

        when (val plan = quranRepo.resolveSurahPlayback(surah, reciter, qualityTier)) {
          is SurahPlaybackPlan.FullSurah -> {
            audioController.playFullSurah(
              surahNumber = surah.number,
              surahName = surahTitle,
              reciterId = reciter.id,
              reciterName = reciterTitle,
              localFilePath = plan.localFilePath,
              remoteStreamUrls = plan.streamUrls,
              onAllStreamUrlsFailed = {
                fallbackFullSurahToAyahQueue(surah, surahTitle, reciter, reciterTitle, qualityTier)
              },
            )
          }
          is SurahPlaybackPlan.AyahQueue -> {
            audioController.playAyahQueue(
              ayahs = plan.ayahs,
              startIndex = 0,
              surahNumber = surah.number,
              surahName = surahTitle,
              reciterId = reciter.id,
              reciterName = reciterTitle,
            )
          }
        }
      }
  }

  private fun fallbackFullSurahToAyahQueue(
    surah: SurahSummary,
    surahTitle: String,
    reciter: ReciterInfo,
    reciterTitle: String,
    qualityTier: AudioQualityTier = AudioQualityTier.HIGH,
  ) {
    playbackJob?.cancel()
    playbackJob =
      viewModelScope.launch {
        val ayahsResult = quranRepo.resolveAyahQueueForSurah(surah.number, reciter, qualityTier = qualityTier)
        val ayahs = ayahsResult.getOrNull().orEmpty()
        if (ayahs.isNotEmpty()) {
          audioController.playAyahQueue(
            ayahs = ayahs,
            startIndex = 0,
            surahNumber = surah.number,
            surahName = surahTitle,
            reciterId = reciter.id,
            reciterName = reciterTitle,
          )
        } else {
          val fallbackBitrate = qualityTier.preferredBitrates.firstOrNull() ?: reciter.bitrate
          audioController.markBuffering(surah.number, surahTitle, reciter.id, reciterTitle)
          audioController.playFullSurah(
            surahNumber = surah.number,
            surahName = surahTitle,
            reciterId = reciter.id,
            reciterName = reciterTitle,
            localFilePath = null,
            remoteStreamUrls = listOf(quranRepo.buildSurahAudioUrl(reciter.id, surah.number, fallbackBitrate)),
            onAllStreamUrlsFailed = null,
          )
        }
      }
  }

  fun downloadSurah(reciter: ReciterInfo, surah: SurahSummary, onResult: (Result<Unit>) -> Unit = {}) {
    val key = "${reciter.id}_${surah.number}"
    viewModelScope.launch {
      _downloadProgress.update { it + (key to 0.01f) }
      val result =
        quranRepo.downloadSurahAudio(reciter, surah) { progress ->
          _downloadProgress.update { it + (key to progress) }
        }
      _downloadProgress.update { it - key }
      onResult(result.map { Unit })
    }
  }

  fun deleteDownload(key: String) {
    viewModelScope.launch { quranRepo.deleteDownloadedAudio(key) }
  }

  fun clearAudioError() = audioController.clearError()

  fun togglePlayPause() {
    val currentState = audioController.state.value
    if (!currentState.hasActiveMedia) {
      playCurrentSurahWithPreferredReciter()
      return
    }
    if (currentState.errorMessage != null) {
      retryLastPlayback()
      return
    }
    audioController.togglePlayPause()
  }

  fun retryLastPlayback() {
    audioController.clearError()
    val action = lastPlayAction
    if (action != null) {
      action.invoke()
    } else if (audioController.state.value.hasActiveMedia) {
      audioController.togglePlayPause()
    } else {
      playCurrentSurahWithPreferredReciter()
    }
  }

  private fun playCurrentSurahWithPreferredReciter() {
    val surahNum = _currentSurahNumber.value
    val surah =
      surahsState.value.firstOrNull { it.number == surahNum }
        ?: QuranCatalog.all114Surahs.firstOrNull { it.number == surahNum }
        ?: QuranCatalog.all114Surahs.first()
    viewModelScope.launch {
      val prefs = prefsStore.preferencesFlow.first()
      val reciter = findReciterInfo(prefs.preferredReciterId)
      playFullSurah(surah, reciter)
    }
  }

  fun seekTo(ms: Long) = audioController.seekTo(ms)

  fun skipNext() = audioController.skipNext()

  fun skipPrevious() = audioController.skipPrevious()

  fun setSpeed(speed: Float) {
    audioController.setPlaybackSpeed(speed)
    viewModelScope.launch { prefsStore.setPreferredPlaybackSpeed(speed) }
  }

  fun updateAudioTickerInterval(intervalMs: Long) = audioController.updateTickerInterval(intervalMs)

  fun setRepeatCount(count: Int) = audioController.setRepeatCount(count)

  fun setHifzLoop(start: Int?, end: Int?) = audioController.setHifzLoopRange(start, end)

  fun startSleepTimer(minutes: Int) = audioController.startSleepTimer(minutes)

  fun changeTafsirEdition(edition: String) {
    viewModelScope.launch {
      prefsStore.setTafsirEdition(edition)
      loadSurah(_currentSurahNumber.value, targetAyah = _targetAyahNumber.value, forceRefresh = true)
    }
  }

  fun changeTranslationEdition(edition: String) {
    viewModelScope.launch {
      prefsStore.setTranslationEdition(edition)
      loadSurah(_currentSurahNumber.value, targetAyah = _targetAyahNumber.value, forceRefresh = true)
    }
  }
}
