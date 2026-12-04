package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.example.core.DevicePerformanceManager
import com.example.core.FpsResolutionEngine
import com.example.core.NurCrashRecorder
import com.example.core.configureAppCheck
import com.example.data.api.ApiSystemRegistry
import com.example.data.local.LocalAppPreferences
import com.example.data.local.NurDatabase
import com.example.data.local.PreferencesDataStore
import com.example.ui.navigation.NurMainApp
import com.example.ui.screens.SplashScreen
import com.example.ui.theme.NurTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
  private lateinit var performanceManager: DevicePerformanceManager

  override fun onCreate(savedInstanceState: Bundle?) {
    val startMs = System.currentTimeMillis()
    super.onCreate(savedInstanceState)
    configureAppCheck(this, intent)
    enableEdgeToEdge()

    val appCtx = applicationContext
    NurCrashRecorder.install(appCtx)
    val prefsStore = PreferencesDataStore(appCtx)
    performanceManager = DevicePerformanceManager(appCtx)

    lifecycleScope.launch(Dispatchers.IO) {
      val db = NurDatabase.getInstance(appCtx)
      val opsDao = db.systemOperationsDao()
      NurCrashRecorder.attachDao(opsDao)
      ApiSystemRegistry.attachDao(opsDao)
      val elapsed = (System.currentTimeMillis() - startMs).coerceAtLeast(1L)
      prefsStore.saveStartupDurationMs(elapsed)
    }

    setContent {
      val prefs by prefsStore.preferencesFlow.collectAsStateWithLifecycle(initialValue = LocalAppPreferences())
      val snapshot by performanceManager.snapshot.collectAsStateWithLifecycle()
      val perfProfile =
        remember(prefs, snapshot) {
          FpsResolutionEngine.resolveProfile(prefs, snapshot)
        }
      var showSplash by remember { mutableStateOf(true) }

      LaunchedEffect(perfProfile.effectiveFps) {
        DevicePerformanceManager.applyWindowRefreshRate(this@MainActivity, perfProfile.effectiveFps)
      }

      NurTheme(
        themeMode = prefs.themeMode,
        language = prefs.language,
        performanceProfile = perfProfile,
      ) {
        if (showSplash) {
          SplashScreen(onFinished = { showSplash = false })
        } else {
          NurMainApp(prefsStore = prefsStore, performanceManager = performanceManager)
        }
      }
    }
  }

  override fun onResume() {
    super.onResume()
    if (::performanceManager.isInitialized) {
      performanceManager.refresh()
    }
  }
}
