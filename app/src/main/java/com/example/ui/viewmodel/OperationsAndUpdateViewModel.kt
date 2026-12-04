package com.example.ui.viewmodel

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.NurCrashRecorder
import com.example.core.SystemPerformanceMetrics
import com.example.data.api.ApiServiceHealthState
import com.example.data.api.ApiSystemRegistry
import com.example.data.local.AiChatDao
import com.example.data.local.ApiEventLogEntity
import com.example.data.local.AppUpdateRecordEntity
import com.example.data.local.DownloadDao
import com.example.data.local.HifzAndGoalDao
import com.example.data.local.PrayerCacheDao
import com.example.data.local.PreferencesDataStore
import com.example.data.local.QuranDao
import com.example.data.local.SystemDiagnosticEntity
import com.example.data.local.SystemOperationsDao
import com.example.data.studio.ApkManagerRepository
import com.example.data.studio.AppDebugDownloadResult
import com.example.data.update.InstalledVersionSnapshot
import com.example.data.update.UpdateManagerRepository
import com.example.data.update.UpdateVerificationResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class DatabaseHealthStats(
  val cachedAyahsCount: Int = 0,
  val downloadedRecitationsCount: Int = 0,
  val aiSessionsCount: Int = 0,
  val hifzTrackedSurahs: Int = 0,
)

class OperationsViewModel(
  private val appContext: Context,
  private val opsDao: SystemOperationsDao,
  private val quranDao: QuranDao,
  private val downloadDao: DownloadDao,
  private val prayerCacheDao: PrayerCacheDao,
  private val aiChatDao: AiChatDao,
  private val hifzDao: HifzAndGoalDao,
  private val prefsStore: PreferencesDataStore,
  private val updateRepo: UpdateManagerRepository,
  private val apkRepo: ApkManagerRepository,
) : ViewModel() {

  private val _metrics =
    MutableStateFlow(NurCrashRecorder.collectRuntimeMetrics(appContext, startupMs = 0L))
  val metrics: StateFlow<SystemPerformanceMetrics> = _metrics.asStateFlow()

  private val _dbStats = MutableStateFlow(DatabaseHealthStats())
  val dbStats: StateFlow<DatabaseHealthStats> = _dbStats.asStateFlow()

  private val _apiHealthStates = MutableStateFlow(ApiSystemRegistry.snapshotCurrentStates())
  val apiHealthStates: StateFlow<List<ApiServiceHealthState>> = _apiHealthStates.asStateFlow()

  private val _isCheckingHealth = MutableStateFlow(false)
  val isCheckingHealth: StateFlow<Boolean> = _isCheckingHealth.asStateFlow()

  private val _installedSnapshot = MutableStateFlow(updateRepo.readInstalledSnapshot())
  val installedSnapshot: StateFlow<InstalledVersionSnapshot> = _installedSnapshot.asStateFlow()

  private val _latestUpdateCheck = MutableStateFlow<UpdateVerificationResult?>(null)
  val latestUpdateCheck: StateFlow<UpdateVerificationResult?> = _latestUpdateCheck.asStateFlow()

  private val _isCheckingUpdates = MutableStateFlow(false)
  val isCheckingUpdates: StateFlow<Boolean> = _isCheckingUpdates.asStateFlow()

  private val _isDownloadingAppDebugApk = MutableStateFlow(false)
  val isDownloadingAppDebugApk: StateFlow<Boolean> = _isDownloadingAppDebugApk.asStateFlow()

  private val _latestAppDebugDownload = MutableStateFlow<AppDebugDownloadResult?>(null)
  val latestAppDebugDownload: StateFlow<AppDebugDownloadResult?> = _latestAppDebugDownload.asStateFlow()

  private val _apkActionMessage = MutableStateFlow<String?>(null)
  val apkActionMessage: StateFlow<String?> = _apkActionMessage.asStateFlow()

  val apiLogs: StateFlow<List<ApiEventLogEntity>> =
    opsDao.observeApiLogs().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

  val diagnostics: StateFlow<List<SystemDiagnosticEntity>> =
    opsDao.observeDiagnostics().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

  val updateHistory: StateFlow<List<AppUpdateRecordEntity>> =
    updateRepo.updateHistoryFlow.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

  init {
    refreshMetricsAndDbStats()
  }

  fun refreshMetricsAndDbStats() {
    viewModelScope.launch {
      val prefs = prefsStore.preferencesFlow.first()
      _metrics.value = NurCrashRecorder.collectRuntimeMetrics(appContext, startupMs = prefs.startupDurationMs)
      _apiHealthStates.value = ApiSystemRegistry.snapshotCurrentStates()
      _dbStats.value =
        DatabaseHealthStats(
          cachedAyahsCount = quranDao.countCachedAyahs(),
          downloadedRecitationsCount = downloadDao.observeDownloads().first().size,
          aiSessionsCount = aiChatDao.observeSessions().first().size,
          hifzTrackedSurahs = hifzDao.observeHifzProgress().first().size,
        )
    }
  }

  fun checkApiHealth() {
    if (_isCheckingHealth.value) return
    viewModelScope.launch {
      _isCheckingHealth.value = true
      val results = ApiSystemRegistry.runLiveHealthChecks()
      _apiHealthStates.value = results
      _isCheckingHealth.value = false
    }
  }

  fun checkForUpdates() {
    if (_isCheckingUpdates.value) return
    viewModelScope.launch {
      _isCheckingUpdates.value = true
      _installedSnapshot.value = updateRepo.readInstalledSnapshot()
      _latestUpdateCheck.value = updateRepo.scanAndVerifyUpdates()
      _isCheckingUpdates.value = false
    }
  }

  fun createRollbackCheckpoint(reason: String) {
    viewModelScope.launch {
      updateRepo.recordRollbackSnapshot(reason)
    }
  }

  fun clearApiLogs() {
    viewModelScope.launch { opsDao.clearApiLogs() }
  }

  fun clearDiagnostics() {
    viewModelScope.launch { opsDao.clearDiagnostics() }
  }

  fun clearPrayerCache() {
    viewModelScope.launch {
      prayerCacheDao.clearAll()
      NurCrashRecorder.recordEvent("DB", "INFO", "Prayer times cache cleared manually from Monitor")
      refreshMetricsAndDbStats()
    }
  }

  fun downloadAppDebugApk() {
    if (_isDownloadingAppDebugApk.value) return
    viewModelScope.launch {
      _isDownloadingAppDebugApk.value = true
      apkRepo.downloadAppDebugApkToDownloads("app-debug.apk").fold(
        onSuccess = { res ->
          _latestAppDebugDownload.value = res
          _apkActionMessage.value = "${res.fileName} -> ${res.locationLabel} (${res.sizeBytes / 1024} KB)"
        },
        onFailure = { err ->
          _apkActionMessage.value = err.localizedMessage ?: "Download failed"
        },
      )
      _isDownloadingAppDebugApk.value = false
    }
  }

  fun exportAppDebugApkToUri(resolver: ContentResolver, destUri: Uri) {
    if (_isDownloadingAppDebugApk.value) return
    viewModelScope.launch {
      _isDownloadingAppDebugApk.value = true
      apkRepo.exportCurrentAppDebugApkToUri(resolver, destUri, "app-debug.apk").fold(
        onSuccess = { res ->
          _latestAppDebugDownload.value = res
          _apkActionMessage.value = "${res.fileName} (${res.sizeBytes / 1024} KB)"
        },
        onFailure = { err ->
          _apkActionMessage.value = err.localizedMessage ?: "Export failed"
        },
      )
      _isDownloadingAppDebugApk.value = false
    }
  }

  fun clearApkActionMessage() {
    _apkActionMessage.value = null
  }
}
