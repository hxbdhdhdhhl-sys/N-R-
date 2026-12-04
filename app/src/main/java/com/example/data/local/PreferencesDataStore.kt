package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.nurDataStore: DataStore<Preferences> by preferencesDataStore(name = "nur_prefs")

data class LocalAppPreferences(
  val displayName: String = "",
  val language: String = "ar",
  val themeMode: String = "dark",
  val quranFontSizeSp: Float = 26f,
  val preferredReciterId: String = "ar.alafasy",
  val preferredTafsirEdition: String = "ar.muyassar",
  val preferredTranslationEdition: String = "en.sahih",
  val calculationMethodId: String = "UMM_AL_QURA",
  val asrMethodId: String = "SHAFI",
  val selectedCityId: String = "makkah",
  val adhanNotificationsEnabled: Boolean = true,
  val adhanFajrEnabled: Boolean = true,
  val adhanDhuhrEnabled: Boolean = true,
  val adhanAsrEnabled: Boolean = true,
  val adhanMaghribEnabled: Boolean = true,
  val adhanIshaEnabled: Boolean = true,
  val preAdhanMinutes: Int = 0,
  val clockOffsetMs: Long = 0L,
  val lastClockSyncMs: Long = 0L,
  val lastReadSurah: Int = 1,
  val lastReadAyah: Int = 1,
  val lastReadPage: Int = 1,
  val khatmahPage: Int = 1,
  val quranPagesRead: Long = 0L,
  val dailyKhatmahGoalPages: Int = 4,
  val localTasbihCount: Long = 0L,
  val dailyAdhkarDateKey: String = "",
  val dailyAdhkarCountsRaw: String = "",
  val saveAiHistoryPrivacy: Boolean = true,
  val aiModelTier: String = "gemini-4-hydrogen",
  val quranApiProvider: String = "alquran_cloud",
  val prayerApiProvider: String = "aladhan",
  val cloudSyncEnabled: Boolean = false,
  val lastCloudSyncMs: Long = 0L,
  val startupDurationMs: Long = 0L,
  // NŪR 2.1 Audio & Performance Preferences
  val audioQualityTier: String = "HIGH",
  val audioClarityProfile: String = "BALANCED_CLARITY",
  val quranVolume: Float = 0.90f,
  val effectsVolume: Float = 0.65f,
  val isAudioMuted: Boolean = false,
  val preferredPlaybackSpeed: Float = 1.0f,
  val fpsMode: String = "AUTO",
  val autoPerformanceEnabled: Boolean = true,
  val animationQuality: String = "HIGH",
  val batteryOptimizationEnabled: Boolean = true,
)

class PreferencesDataStore(context: Context) {
  private val dataStore = context.applicationContext.nurDataStore

  private object Keys {
    val DISPLAY_NAME = stringPreferencesKey("display_name")
    val LANGUAGE = stringPreferencesKey("language")
    val THEME_MODE = stringPreferencesKey("theme_mode")
    val QURAN_FONT_SIZE = floatPreferencesKey("quran_font_size")
    val RECITER_ID = stringPreferencesKey("reciter_id")
    val TAFSIR_EDITION = stringPreferencesKey("tafsir_edition")
    val TRANSLATION_EDITION = stringPreferencesKey("translation_edition")
    val CALC_METHOD = stringPreferencesKey("calc_method")
    val ASR_METHOD = stringPreferencesKey("asr_method")
    val SELECTED_CITY_ID = stringPreferencesKey("selected_city_id")
    val ADHAN_ENABLED = booleanPreferencesKey("adhan_enabled")
    val ADHAN_FAJR = booleanPreferencesKey("adhan_fajr")
    val ADHAN_DHUHR = booleanPreferencesKey("adhan_dhuhr")
    val ADHAN_ASR = booleanPreferencesKey("adhan_asr")
    val ADHAN_MAGHRIB = booleanPreferencesKey("adhan_maghrib")
    val ADHAN_ISHA = booleanPreferencesKey("adhan_isha")
    val PRE_ADHAN_MIN = intPreferencesKey("pre_adhan_min")
    val CLOCK_OFFSET_MS = longPreferencesKey("clock_offset_ms")
    val LAST_CLOCK_SYNC_MS = longPreferencesKey("last_clock_sync_ms")
    val LAST_READ_SURAH = intPreferencesKey("last_read_surah")
    val LAST_READ_AYAH = intPreferencesKey("last_read_ayah")
    val LAST_READ_PAGE = intPreferencesKey("last_read_page")
    val KHATMAH_PAGE = intPreferencesKey("khatmah_page")
    val QURAN_PAGES_READ = longPreferencesKey("quran_pages_read")
    val DAILY_KHATMAH_GOAL = intPreferencesKey("daily_khatmah_goal")
    val LOCAL_TASBIH = longPreferencesKey("local_tasbih")
    val DAILY_ADHKAR_DATE = stringPreferencesKey("daily_adhkar_date")
    val DAILY_ADHKAR_COUNTS = stringPreferencesKey("daily_adhkar_counts")
    val SAVE_AI_HISTORY = booleanPreferencesKey("save_ai_history")
    val AI_MODEL_TIER = stringPreferencesKey("ai_model_tier")
    val QURAN_API_PROVIDER = stringPreferencesKey("quran_api_provider")
    val PRAYER_API_PROVIDER = stringPreferencesKey("prayer_api_provider")
    val CLOUD_SYNC_ENABLED = booleanPreferencesKey("cloud_sync_enabled")
    val LAST_CLOUD_SYNC_MS = longPreferencesKey("last_cloud_sync_ms")
    val STARTUP_DURATION_MS = longPreferencesKey("startup_duration_ms")
    val AUDIO_QUALITY_TIER = stringPreferencesKey("audio_quality_tier")
    val AUDIO_CLARITY_PROFILE = stringPreferencesKey("audio_clarity_profile")
    val QURAN_VOLUME = floatPreferencesKey("quran_volume")
    val EFFECTS_VOLUME = floatPreferencesKey("effects_volume")
    val AUDIO_MUTED = booleanPreferencesKey("audio_muted")
    val PLAYBACK_SPEED = floatPreferencesKey("playback_speed")
    val FPS_MODE = stringPreferencesKey("fps_mode")
    val AUTO_PERFORMANCE = booleanPreferencesKey("auto_performance")
    val ANIMATION_QUALITY = stringPreferencesKey("animation_quality")
    val BATTERY_OPTIMIZATION = booleanPreferencesKey("battery_optimization")
  }

  val preferencesFlow: Flow<LocalAppPreferences> =
    dataStore.data.map { prefs ->
      LocalAppPreferences(
        displayName = prefs[Keys.DISPLAY_NAME] ?: "",
        language = prefs[Keys.LANGUAGE] ?: "ar",
        themeMode = prefs[Keys.THEME_MODE] ?: "dark",
        quranFontSizeSp = prefs[Keys.QURAN_FONT_SIZE] ?: 26f,
        preferredReciterId = prefs[Keys.RECITER_ID] ?: "ar.alafasy",
        preferredTafsirEdition = prefs[Keys.TAFSIR_EDITION] ?: "ar.muyassar",
        preferredTranslationEdition = prefs[Keys.TRANSLATION_EDITION] ?: "en.sahih",
        calculationMethodId = prefs[Keys.CALC_METHOD] ?: "UMM_AL_QURA",
        asrMethodId = prefs[Keys.ASR_METHOD] ?: "SHAFI",
        selectedCityId = prefs[Keys.SELECTED_CITY_ID] ?: "makkah",
        adhanNotificationsEnabled = prefs[Keys.ADHAN_ENABLED] ?: true,
        adhanFajrEnabled = prefs[Keys.ADHAN_FAJR] ?: true,
        adhanDhuhrEnabled = prefs[Keys.ADHAN_DHUHR] ?: true,
        adhanAsrEnabled = prefs[Keys.ADHAN_ASR] ?: true,
        adhanMaghribEnabled = prefs[Keys.ADHAN_MAGHRIB] ?: true,
        adhanIshaEnabled = prefs[Keys.ADHAN_ISHA] ?: true,
        preAdhanMinutes = prefs[Keys.PRE_ADHAN_MIN] ?: 0,
        clockOffsetMs = prefs[Keys.CLOCK_OFFSET_MS] ?: 0L,
        lastClockSyncMs = prefs[Keys.LAST_CLOCK_SYNC_MS] ?: 0L,
        lastReadSurah = prefs[Keys.LAST_READ_SURAH] ?: 1,
        lastReadAyah = prefs[Keys.LAST_READ_AYAH] ?: 1,
        lastReadPage = prefs[Keys.LAST_READ_PAGE] ?: 1,
        khatmahPage = prefs[Keys.KHATMAH_PAGE] ?: 1,
        quranPagesRead = prefs[Keys.QURAN_PAGES_READ] ?: 0L,
        dailyKhatmahGoalPages = prefs[Keys.DAILY_KHATMAH_GOAL] ?: 4,
        localTasbihCount = prefs[Keys.LOCAL_TASBIH] ?: 0L,
        dailyAdhkarDateKey = prefs[Keys.DAILY_ADHKAR_DATE] ?: "",
        dailyAdhkarCountsRaw = prefs[Keys.DAILY_ADHKAR_COUNTS] ?: "",
        saveAiHistoryPrivacy = prefs[Keys.SAVE_AI_HISTORY] ?: true,
        aiModelTier = prefs[Keys.AI_MODEL_TIER] ?: "gemini-4-hydrogen",
        quranApiProvider = prefs[Keys.QURAN_API_PROVIDER] ?: "alquran_cloud",
        prayerApiProvider = prefs[Keys.PRAYER_API_PROVIDER] ?: "aladhan",
        cloudSyncEnabled = prefs[Keys.CLOUD_SYNC_ENABLED] ?: false,
        lastCloudSyncMs = prefs[Keys.LAST_CLOUD_SYNC_MS] ?: 0L,
        startupDurationMs = prefs[Keys.STARTUP_DURATION_MS] ?: 0L,
        audioQualityTier = prefs[Keys.AUDIO_QUALITY_TIER] ?: "HIGH",
        audioClarityProfile = prefs[Keys.AUDIO_CLARITY_PROFILE] ?: "BALANCED_CLARITY",
        quranVolume = (prefs[Keys.QURAN_VOLUME] ?: 0.90f).coerceIn(0f, 1f),
        effectsVolume = (prefs[Keys.EFFECTS_VOLUME] ?: 0.65f).coerceIn(0f, 1f),
        isAudioMuted = prefs[Keys.AUDIO_MUTED] ?: false,
        preferredPlaybackSpeed = (prefs[Keys.PLAYBACK_SPEED] ?: 1.0f).coerceIn(0.5f, 2.0f),
        fpsMode = prefs[Keys.FPS_MODE] ?: "AUTO",
        autoPerformanceEnabled = prefs[Keys.AUTO_PERFORMANCE] ?: true,
        animationQuality = prefs[Keys.ANIMATION_QUALITY] ?: "HIGH",
        batteryOptimizationEnabled = prefs[Keys.BATTERY_OPTIMIZATION] ?: true,
      )
    }

  suspend fun setDisplayName(name: String) {
    dataStore.edit { it[Keys.DISPLAY_NAME] = name.trim().take(80) }
  }

  suspend fun setLanguage(language: String) {
    dataStore.edit { it[Keys.LANGUAGE] = language }
  }

  suspend fun setThemeMode(themeMode: String) {
    dataStore.edit { it[Keys.THEME_MODE] = themeMode }
  }

  suspend fun setQuranFontSize(sizeSp: Float) {
    dataStore.edit { it[Keys.QURAN_FONT_SIZE] = sizeSp.coerceIn(18f, 40f) }
  }

  suspend fun setPreferredReciter(reciterId: String) {
    dataStore.edit { it[Keys.RECITER_ID] = reciterId }
  }

  suspend fun setTafsirEdition(edition: String) {
    dataStore.edit { it[Keys.TAFSIR_EDITION] = edition }
  }

  suspend fun setTranslationEdition(edition: String) {
    dataStore.edit { it[Keys.TRANSLATION_EDITION] = edition }
  }

  suspend fun setCalculationMethod(methodId: String) {
    dataStore.edit { it[Keys.CALC_METHOD] = methodId }
  }

  suspend fun setAsrMethod(asrId: String) {
    dataStore.edit { it[Keys.ASR_METHOD] = asrId }
  }

  suspend fun setSelectedCityId(cityId: String) {
    dataStore.edit { it[Keys.SELECTED_CITY_ID] = cityId }
  }

  suspend fun setAdhanEnabled(enabled: Boolean) {
    dataStore.edit { it[Keys.ADHAN_ENABLED] = enabled }
  }

  suspend fun setAdhanPrayerToggle(prayerKey: String, enabled: Boolean) {
    dataStore.edit {
      when (prayerKey.lowercase()) {
        "fajr" -> it[Keys.ADHAN_FAJR] = enabled
        "dhuhr" -> it[Keys.ADHAN_DHUHR] = enabled
        "asr" -> it[Keys.ADHAN_ASR] = enabled
        "maghrib" -> it[Keys.ADHAN_MAGHRIB] = enabled
        "isha" -> it[Keys.ADHAN_ISHA] = enabled
      }
    }
  }

  suspend fun setPreAdhanMinutes(minutes: Int) {
    dataStore.edit { it[Keys.PRE_ADHAN_MIN] = minutes.coerceIn(0, 30) }
  }

  suspend fun saveClockSync(offsetMs: Long, syncTimestampMs: Long) {
    dataStore.edit {
      it[Keys.CLOCK_OFFSET_MS] = offsetMs
      it[Keys.LAST_CLOCK_SYNC_MS] = syncTimestampMs
    }
  }

  suspend fun saveLastRead(surah: Int, ayah: Int, page: Int) {
    dataStore.edit {
      it[Keys.LAST_READ_SURAH] = surah
      it[Keys.LAST_READ_AYAH] = ayah
      it[Keys.LAST_READ_PAGE] = page
    }
  }

  suspend fun saveKhatmahProgress(page: Int, pagesReadDelta: Long) {
    dataStore.edit {
      it[Keys.KHATMAH_PAGE] = page.coerceIn(1, 604)
      it[Keys.QURAN_PAGES_READ] = (it[Keys.QURAN_PAGES_READ] ?: 0L) + pagesReadDelta
    }
  }

  suspend fun setDailyKhatmahGoalPages(pages: Int) {
    dataStore.edit { it[Keys.DAILY_KHATMAH_GOAL] = pages.coerceIn(1, 40) }
  }

  suspend fun addLocalTasbih(delta: Long) {
    dataStore.edit {
      it[Keys.LOCAL_TASBIH] = ((it[Keys.LOCAL_TASBIH] ?: 0L) + delta).coerceAtLeast(0L)
    }
  }

  suspend fun saveLocalTasbih(count: Long) {
    dataStore.edit { it[Keys.LOCAL_TASBIH] = count }
  }

  suspend fun saveDailyAdhkarCounts(dateKey: String, counts: Map<String, Int>) {
    val serialized = counts.entries.joinToString(";") { "${it.key}:${it.value}" }
    dataStore.edit {
      it[Keys.DAILY_ADHKAR_DATE] = dateKey
      it[Keys.DAILY_ADHKAR_COUNTS] = serialized
    }
  }

  suspend fun setSaveAiHistoryPrivacy(enabled: Boolean) {
    dataStore.edit { it[Keys.SAVE_AI_HISTORY] = enabled }
  }

  suspend fun setAiModelTier(modelTier: String) {
    dataStore.edit { it[Keys.AI_MODEL_TIER] = modelTier }
  }

  suspend fun setQuranApiProvider(provider: String) {
    dataStore.edit { it[Keys.QURAN_API_PROVIDER] = provider }
  }

  suspend fun setPrayerApiProvider(provider: String) {
    dataStore.edit { it[Keys.PRAYER_API_PROVIDER] = provider }
  }

  suspend fun setCloudSyncEnabled(enabled: Boolean) {
    dataStore.edit { it[Keys.CLOUD_SYNC_ENABLED] = enabled }
  }

  suspend fun saveLastCloudSyncMs(timestampMs: Long) {
    dataStore.edit { it[Keys.LAST_CLOUD_SYNC_MS] = timestampMs }
  }

  suspend fun saveStartupDurationMs(durationMs: Long) {
    dataStore.edit { it[Keys.STARTUP_DURATION_MS] = durationMs }
  }

  suspend fun setAudioQualityTier(tier: String) {
    dataStore.edit { it[Keys.AUDIO_QUALITY_TIER] = tier }
  }

  suspend fun setAudioClarityProfile(profile: String) {
    dataStore.edit { it[Keys.AUDIO_CLARITY_PROFILE] = profile }
  }

  suspend fun setQuranVolume(volume: Float) {
    dataStore.edit { it[Keys.QURAN_VOLUME] = volume.coerceIn(0f, 1f) }
  }

  suspend fun setEffectsVolume(volume: Float) {
    dataStore.edit { it[Keys.EFFECTS_VOLUME] = volume.coerceIn(0f, 1f) }
  }

  suspend fun setAudioMuted(muted: Boolean) {
    dataStore.edit { it[Keys.AUDIO_MUTED] = muted }
  }

  suspend fun setPreferredPlaybackSpeed(speed: Float) {
    dataStore.edit { it[Keys.PLAYBACK_SPEED] = speed.coerceIn(0.5f, 2.0f) }
  }

  suspend fun setFpsMode(mode: String) {
    dataStore.edit { it[Keys.FPS_MODE] = mode }
  }

  suspend fun setAutoPerformanceEnabled(enabled: Boolean) {
    dataStore.edit { it[Keys.AUTO_PERFORMANCE] = enabled }
  }

  suspend fun setAnimationQuality(quality: String) {
    dataStore.edit { it[Keys.ANIMATION_QUALITY] = quality }
  }

  suspend fun setBatteryOptimizationEnabled(enabled: Boolean) {
    dataStore.edit { it[Keys.BATTERY_OPTIMIZATION] = enabled }
  }

  suspend fun restoreAudioDefaults() {
    dataStore.edit {
      it[Keys.AUDIO_QUALITY_TIER] = "HIGH"
      it[Keys.AUDIO_CLARITY_PROFILE] = "BALANCED_CLARITY"
      it[Keys.QURAN_VOLUME] = 0.90f
      it[Keys.EFFECTS_VOLUME] = 0.65f
      it[Keys.AUDIO_MUTED] = false
      it[Keys.PLAYBACK_SPEED] = 1.0f
    }
  }

  suspend fun restoreAllAudioAndPerformanceDefaults() {
    dataStore.edit {
      it[Keys.AUDIO_QUALITY_TIER] = "HIGH"
      it[Keys.AUDIO_CLARITY_PROFILE] = "BALANCED_CLARITY"
      it[Keys.QURAN_VOLUME] = 0.90f
      it[Keys.EFFECTS_VOLUME] = 0.65f
      it[Keys.AUDIO_MUTED] = false
      it[Keys.PLAYBACK_SPEED] = 1.0f
      it[Keys.FPS_MODE] = "AUTO"
      it[Keys.AUTO_PERFORMANCE] = true
      it[Keys.ANIMATION_QUALITY] = "HIGH"
      it[Keys.BATTERY_OPTIMIZATION] = true
    }
  }
}
