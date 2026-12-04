package com.example.ui.navigation

import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Mosque
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.audio.AudioPlayerController
import com.example.data.cloud.NurCloudAuthManager
import com.example.data.cloud.NurCloudSyncRepository
import com.example.data.local.NurDatabase
import com.example.data.local.PreferencesDataStore
import com.example.data.repository.AiAssistantRepository
import com.example.data.repository.HadithRepository
import com.example.data.repository.PrayerQiblaRepository
import com.example.data.repository.QuranRepository
import com.example.data.repository.WorldTimeRepository
import com.example.data.studio.ApkManagerRepository
import com.example.data.studio.ProjectWorkspaceRepository
import com.example.data.studio.StudioBuildAndVcsRepository
import com.example.data.update.UpdateManagerRepository
import com.example.sensors.CompassSensorManager
import com.example.ui.components.NurMiniAudioBar
import com.example.ui.screens.AdhkarTasbihScreen
import com.example.ui.screens.AdminMonitorScreen
import com.example.ui.screens.AiAssistantScreen
import com.example.ui.screens.ApiSystemAndDocsScreen
import com.example.ui.screens.AudioPlayerScreen
import com.example.ui.screens.CalendarScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.HifzAndKhatmahScreen
import com.example.ui.screens.PrayerTimesScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.ProjectStudioHubScreen
import com.example.ui.screens.QiblaScreen
import com.example.ui.screens.QuranHomeScreen
import com.example.ui.screens.QuranReaderScreen
import com.example.ui.screens.RecitersScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.StatsScreen
import com.example.ui.screens.UpdateManagerScreen
import com.example.ui.screens.WorldMapScreen
import com.example.ui.screens.WorldTimeScreen
import com.example.ui.theme.nurStrings
import com.example.ui.viewmodel.AiAssistantViewModel
import com.example.ui.viewmodel.HadithViewModel
import com.example.ui.viewmodel.OperationsViewModel
import com.example.ui.viewmodel.PrayerQiblaViewModel
import com.example.ui.viewmodel.ProjectStudioViewModel
import com.example.ui.viewmodel.QuranViewModel
import com.example.ui.viewmodel.SessionViewModel
import com.example.ui.viewmodel.WorldTimeViewModel
import kotlinx.serialization.Serializable

import com.example.audio.NurSoundEffectsPlayer
import com.example.core.DevicePerformanceManager
import com.example.ui.screens.AudioPerformanceSettingsScreen
import com.example.ui.theme.LocalPerformanceProfile

sealed interface NurRoute {
  @Serializable data object Dashboard : NurRoute

  @Serializable data object QuranHome : NurRoute

  @Serializable data class QuranReader(val surahNumber: Int = 1, val targetAyah: Int = 1) : NurRoute

  @Serializable data object Reciters : NurRoute

  @Serializable data object AudioPlayer : NurRoute

  @Serializable data object AudioPerformance : NurRoute

  @Serializable data object WorldTime : NurRoute

  @Serializable data object WorldMap : NurRoute

  @Serializable data object PrayerTimes : NurRoute

  @Serializable data object Qibla : NurRoute

  @Serializable data object Calendar : NurRoute

  @Serializable data object AdhkarTasbih : NurRoute

  @Serializable data object Stats : NurRoute

  @Serializable data object AiAssistant : NurRoute

  @Serializable data object HifzTracker : NurRoute

  @Serializable data object ApiSystemDocs : NurRoute

  @Serializable data object UpdateManager : NurRoute

  @Serializable data object AdminMonitor : NurRoute

  @Serializable data object Profile : NurRoute

  @Serializable data object Settings : NurRoute

  @Serializable data object ProjectStudio : NurRoute
}

private data class TopNavItem(
  val route: NurRoute,
  val label: String,
  val icon: ImageVector,
  val tag: String,
)

@Composable
fun NurMainApp(
  prefsStore: PreferencesDataStore,
  performanceManager: DevicePerformanceManager? = null,
) {
  val context = LocalContext.current.applicationContext
  val deps = remember(context, performanceManager) { NurAppDependencies(context, prefsStore, performanceManager) }

  val sessionVm: SessionViewModel =
    viewModel(
      factory = viewModelFactory {
        initializer {
          SessionViewModel(
            userLocalDao = deps.userLocalDao,
            hifzDao = deps.hifzDao,
            prefsStore = prefsStore,
            authManager = deps.authManager,
            cloudSyncRepo = deps.cloudSyncRepo,
            performanceManager = deps.performanceManager,
            soundEffectsPlayer = deps.soundEffectsPlayer,
          )
        }
      },
    )
  val quranVm: QuranViewModel =
    viewModel(
      factory = viewModelFactory {
        initializer { QuranViewModel(deps.quranRepo, prefsStore, deps.audioController) }
      },
    )
  val worldTimeVm: WorldTimeViewModel =
    viewModel(
      factory = viewModelFactory {
        initializer { WorldTimeViewModel(deps.worldTimeRepo, prefsStore) }
      },
    )
  val prayerVm: PrayerQiblaViewModel =
    viewModel(
      factory = viewModelFactory {
        initializer {
          PrayerQiblaViewModel(context, deps.prayerRepo, prefsStore, deps.compassManager, worldTimeVm)
        }
      },
    )
  val aiVm: AiAssistantViewModel =
    viewModel(
      factory = viewModelFactory {
        initializer { AiAssistantViewModel(deps.aiRepo, deps.aiChatDao, prefsStore, context) }
      },
    )
  val hadithVm: HadithViewModel =
    viewModel(
      factory = viewModelFactory { initializer { HadithViewModel(deps.hadithRepo) } },
    )
  val studioVm: ProjectStudioViewModel =
    viewModel(
      factory = viewModelFactory {
        initializer { ProjectStudioViewModel(deps.workspaceRepo, deps.apkRepo, deps.buildVcsRepo) }
      },
    )
  val opsVm: OperationsViewModel =
    viewModel(
      factory = viewModelFactory {
        initializer {
          OperationsViewModel(
            appContext = context,
            opsDao = deps.opsDao,
            quranDao = deps.quranDao,
            downloadDao = deps.downloadDao,
            prayerCacheDao = deps.prayerCacheDao,
            aiChatDao = deps.aiChatDao,
            hifzDao = deps.hifzDao,
            prefsStore = prefsStore,
            updateRepo = deps.updateRepo,
            apkRepo = deps.apkRepo,
          )
        }
      },
    )

  val strings = nurStrings()
  val navController = rememberNavController()
  val backStackEntry by navController.currentBackStackEntryAsState()
  val currentDest = backStackEntry?.destination

  val audioState by quranVm.audioState.collectAsStateWithLifecycle()
  val statusBanner by sessionVm.statusBanner.collectAsStateWithLifecycle()
  val apkActionMsg by opsVm.apkActionMessage.collectAsStateWithLifecycle()
  val perfProfile = LocalPerformanceProfile.current
  val snackbarHostState = remember { SnackbarHostState() }

  LaunchedEffect(perfProfile.tickerIntervalMs) {
    quranVm.updateAudioTickerInterval(perfProfile.tickerIntervalMs)
  }

  LaunchedEffect(statusBanner) {
    val msg = statusBanner
    if (msg != null) {
      snackbarHostState.showSnackbar(msg)
      sessionVm.clearBanner()
    }
  }

  LaunchedEffect(apkActionMsg) {
    val msg = apkActionMsg
    if (msg != null) {
      snackbarHostState.showSnackbar(msg)
      opsVm.clearApkActionMessage()
    }
  }

  LaunchedEffect(audioState.errorMessage) {
    val err = audioState.errorMessage
    if (err != null && currentDest?.hasRoute<NurRoute.AudioPlayer>() != true) {
      snackbarHostState.showSnackbar(err)
      quranVm.clearAudioError()
    }
  }

  val topTabs =
    listOf(
      TopNavItem(NurRoute.Dashboard, strings.navHome, Icons.Default.Home, "nav_home"),
      TopNavItem(NurRoute.QuranHome, strings.navQuran, Icons.AutoMirrored.Filled.MenuBook, "nav_quran"),
      TopNavItem(NurRoute.WorldTime, strings.navWorldTime, Icons.Default.AccessTime, "nav_world_time"),
      TopNavItem(NurRoute.PrayerTimes, strings.navPrayer, Icons.Default.Mosque, "nav_prayer"),
      TopNavItem(NurRoute.AdhkarTasbih, strings.navLife, Icons.Default.AutoFixHigh, "nav_life"),
    )

  val showBottomOrRail =
    currentDest?.let { dest ->
      topTabs.any { dest.hasRoute(it.route::class) }
    } ?: true

  fun navigateTop(route: NurRoute) {
    navController.navigate(route) {
      popUpTo(navController.graph.findStartDestination().id) { saveState = true }
      launchSingleTop = true
      restoreState = true
    }
  }

  BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
    val isWideScreen = maxWidth >= 600.dp

    Scaffold(
      contentWindowInsets = WindowInsets.safeDrawing,
      snackbarHost = { SnackbarHost(snackbarHostState) },
      bottomBar = {
        if (!isWideScreen && showBottomOrRail) {
          Column {
            NurMiniAudioBar(
              state = audioState,
              onTogglePlay = { quranVm.togglePlayPause() },
              onNext = { quranVm.skipNext() },
              onPrev = { quranVm.skipPrevious() },
              onOpenPlayer = { navController.navigate(NurRoute.AudioPlayer) },
            )
            NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
              topTabs.forEach { tab ->
                val selected = currentDest?.hasRoute(tab.route::class) == true
                NavigationBarItem(
                  selected = selected,
                  onClick = { navigateTop(tab.route) },
                  icon = { Icon(tab.icon, contentDescription = tab.label) },
                  label = { Text(tab.label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                  modifier = Modifier.testTag(tab.tag),
                )
              }
            }
          }
        } else if (!isWideScreen && currentDest?.hasRoute<NurRoute.AudioPlayer>() != true) {
          NurMiniAudioBar(
            state = audioState,
            onTogglePlay = { quranVm.togglePlayPause() },
            onNext = { quranVm.skipNext() },
            onPrev = { quranVm.skipPrevious() },
            onOpenPlayer = { navController.navigate(NurRoute.AudioPlayer) },
          )
        }
      },
    ) { innerPadding ->
      Row(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
        if (isWideScreen && showBottomOrRail) {
          NavigationRail(
            modifier = Modifier.fillMaxHeight(),
            containerColor = MaterialTheme.colorScheme.surface,
          ) {
            topTabs.forEach { tab ->
              val selected = currentDest?.hasRoute(tab.route::class) == true
              NavigationRailItem(
                selected = selected,
                onClick = { navigateTop(tab.route) },
                icon = { Icon(tab.icon, contentDescription = tab.label) },
                label = { Text(tab.label, maxLines = 1) },
                modifier = Modifier.testTag(tab.tag),
              )
            }
          }
        }

        Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
          NavHost(navController = navController, startDestination = NurRoute.Dashboard) {
            composable<NurRoute.Dashboard> {
              DashboardScreen(
                sessionVm = sessionVm,
                prayerVm = prayerVm,
                worldTimeVm = worldTimeVm,
                onOpenQuran = { navigateTop(NurRoute.QuranHome) },
                onOpenReciters = { navController.navigate(NurRoute.Reciters) },
                onOpenWorldTime = { navigateTop(NurRoute.WorldTime) },
                onOpenWorldMap = { navController.navigate(NurRoute.WorldMap) },
                onOpenPrayer = { navigateTop(NurRoute.PrayerTimes) },
                onOpenQibla = { navController.navigate(NurRoute.Qibla) },
                onOpenAdhkar = { navigateTop(NurRoute.AdhkarTasbih) },
                onOpenCalendar = { navController.navigate(NurRoute.Calendar) },
                onOpenAiAssistant = { navController.navigate(NurRoute.AiAssistant) },
                onOpenStats = { navController.navigate(NurRoute.Stats) },
                onOpenHifz = { navController.navigate(NurRoute.HifzTracker) },
                onOpenApiDocs = { navController.navigate(NurRoute.ApiSystemDocs) },
                onOpenUpdates = { navController.navigate(NurRoute.UpdateManager) },
                onOpenMonitor = { navController.navigate(NurRoute.AdminMonitor) },
                onOpenProfile = { navController.navigate(NurRoute.Profile) },
                onOpenSettings = { navController.navigate(NurRoute.Settings) },
                onOpenStudio = { navController.navigate(NurRoute.ProjectStudio) },
                onOpenAudioPerf = { navController.navigate(NurRoute.AudioPerformance) },
              )
            }

            composable<NurRoute.QuranHome> {
              QuranHomeScreen(
                quranVm = quranVm,
                sessionVm = sessionVm,
                onOpenSurah = { surah, ayah ->
                  val targetSurah = surah.coerceIn(1, 114)
                  val targetAyah = ayah.coerceAtLeast(1)
                  quranVm.loadSurah(targetSurah, targetAyah = targetAyah)
                  navController.navigate(NurRoute.QuranReader(targetSurah, targetAyah))
                },
                onOpenReciters = { navController.navigate(NurRoute.Reciters) },
                onOpenPlayer = { navController.navigate(NurRoute.AudioPlayer) },
              )
            }

            composable<NurRoute.QuranReader> { entry ->
              val args = entry.toRoute<NurRoute.QuranReader>()
              QuranReaderScreen(
                quranVm = quranVm,
                sessionVm = sessionVm,
                surahNumber = args.surahNumber,
                targetAyah = args.targetAyah,
                onBack = { navController.popBackStack() },
                onOpenPlayer = { navController.navigate(NurRoute.AudioPlayer) },
              )
            }

            composable<NurRoute.Reciters> {
              RecitersScreen(
                quranVm = quranVm,
                sessionVm = sessionVm,
                onBack = { navController.popBackStack() },
                onOpenPlayer = { navController.navigate(NurRoute.AudioPlayer) },
              )
            }

            composable<NurRoute.AudioPlayer> {
              AudioPlayerScreen(
                quranVm = quranVm,
                sessionVm = sessionVm,
                onBack = { navController.popBackStack() },
                onOpenAudioPerfSettings = { navController.navigate(NurRoute.AudioPerformance) },
              )
            }

            composable<NurRoute.AudioPerformance> {
              AudioPerformanceSettingsScreen(
                sessionVm = sessionVm,
                quranVm = quranVm,
                onBack = { navController.popBackStack() },
              )
            }

            composable<NurRoute.WorldTime> {
              WorldTimeScreen(
                worldTimeVm = worldTimeVm,
                sessionVm = sessionVm,
                onOpenWorldMap = { navController.navigate(NurRoute.WorldMap) },
              )
            }

            composable<NurRoute.WorldMap> {
              WorldMapScreen(
                worldTimeVm = worldTimeVm,
                sessionVm = sessionVm,
                onBack = { navController.popBackStack() },
              )
            }

            composable<NurRoute.PrayerTimes> {
              PrayerTimesScreen(
                prayerVm = prayerVm,
                sessionVm = sessionVm,
                onOpenQibla = { navController.navigate(NurRoute.Qibla) },
                onOpenCalendar = { navController.navigate(NurRoute.Calendar) },
              )
            }

            composable<NurRoute.Qibla> {
              QiblaScreen(
                prayerVm = prayerVm,
                onBack = { navController.popBackStack() },
              )
            }

            composable<NurRoute.Calendar> {
              CalendarScreen(onBack = { navController.popBackStack() })
            }

            composable<NurRoute.AdhkarTasbih> {
              AdhkarTasbihScreen(sessionVm = sessionVm, hadithVm = hadithVm)
            }

            composable<NurRoute.Stats> {
              StatsScreen(sessionVm = sessionVm, onBack = { navController.popBackStack() })
            }

            composable<NurRoute.AiAssistant> {
              AiAssistantScreen(
                aiVm = aiVm,
                sessionVm = sessionVm,
                onBack = { navController.popBackStack() },
              )
            }

            composable<NurRoute.HifzTracker> {
              HifzAndKhatmahScreen(
                sessionVm = sessionVm,
                onBack = { navController.popBackStack() },
              )
            }

            composable<NurRoute.ApiSystemDocs> {
              ApiSystemAndDocsScreen(
                opsVm = opsVm,
                sessionVm = sessionVm,
                onBack = { navController.popBackStack() },
              )
            }

            composable<NurRoute.UpdateManager> {
              UpdateManagerScreen(
                opsVm = opsVm,
                onBack = { navController.popBackStack() },
              )
            }

            composable<NurRoute.AdminMonitor> {
              AdminMonitorScreen(
                opsVm = opsVm,
                onBack = { navController.popBackStack() },
                onOpenApiDocs = { navController.navigate(NurRoute.ApiSystemDocs) },
                onOpenUpdates = { navController.navigate(NurRoute.UpdateManager) },
              )
            }

            composable<NurRoute.Profile> {
              ProfileScreen(
                sessionVm = sessionVm,
                onBack = { navController.popBackStack() },
                onOpenStats = { navController.navigate(NurRoute.Stats) },
                onOpenHifz = { navController.navigate(NurRoute.HifzTracker) },
                onOpenSettings = { navController.navigate(NurRoute.Settings) },
                onOpenMonitor = { navController.navigate(NurRoute.AdminMonitor) },
              )
            }

            composable<NurRoute.Settings> {
              SettingsScreen(
                sessionVm = sessionVm,
                quranVm = quranVm,
                opsVm = opsVm,
                onBack = { navController.popBackStack() },
                onOpenStudio = { navController.navigate(NurRoute.ProjectStudio) },
                onOpenApiDocs = { navController.navigate(NurRoute.ApiSystemDocs) },
                onOpenUpdates = { navController.navigate(NurRoute.UpdateManager) },
                onOpenMonitor = { navController.navigate(NurRoute.AdminMonitor) },
                onOpenAudioPerf = { navController.navigate(NurRoute.AudioPerformance) },
              )
            }

            composable<NurRoute.ProjectStudio> {
              ProjectStudioHubScreen(
                studioVm = studioVm,
                sessionVm = sessionVm,
                onBack = { navController.popBackStack() },
              )
            }
          }
        }
      }
    }
  }
}

private class NurAppDependencies(
  appContext: Context,
  prefsStore: PreferencesDataStore,
  existingPerformanceManager: DevicePerformanceManager? = null,
) {
  private val db = NurDatabase.getInstance(appContext)
  val userLocalDao = db.userLocalDao()
  val quranDao = db.quranDao()
  val downloadDao = db.downloadDao()
  val prayerCacheDao = db.prayerCacheDao()
  val aiChatDao = db.aiChatDao()
  val hifzDao = db.hifzAndGoalDao()
  val opsDao = db.systemOperationsDao()

  val quranRepo = QuranRepository(appContext, quranDao, downloadDao)
  val worldTimeRepo = WorldTimeRepository(prefsStore)
  val prayerRepo = PrayerQiblaRepository(appContext, prayerCacheDao)
  val aiRepo = AiAssistantRepository(quranRepo)
  val hadithRepo = HadithRepository()
  val audioController = AudioPlayerController(appContext)
  val soundEffectsPlayer = NurSoundEffectsPlayer(appContext)
  val performanceManager = existingPerformanceManager ?: DevicePerformanceManager(appContext)
  val compassManager = CompassSensorManager(appContext)
  val authManager = NurCloudAuthManager(appContext)
  val cloudSyncRepo = NurCloudSyncRepository(appContext, userLocalDao, hifzDao, prefsStore)
  val updateRepo = UpdateManagerRepository(appContext, opsDao, db.studioDao())
  val workspaceRepo = ProjectWorkspaceRepository(appContext, db.studioDao())
  val apkRepo = ApkManagerRepository(appContext, db.studioDao())
  val buildVcsRepo = StudioBuildAndVcsRepository(appContext, db.studioDao(), workspaceRepo)
}
