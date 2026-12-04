package com.example.ui.screens

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Api
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.MonitorHeart
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.UiState
import com.example.data.model.AsrMethod
import com.example.data.model.PrayerCalcMethod
import com.example.ui.components.NurBadgePill
import com.example.ui.components.NurGlassCard
import com.example.ui.components.NurSectionHeader
import com.example.ui.components.NurSubTopBar
import com.example.ui.theme.AmiriFontFamily
import com.example.ui.theme.LocalAppLanguage
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.nurStrings
import com.example.ui.viewmodel.OperationsViewModel
import com.example.ui.viewmodel.QuranViewModel
import com.example.ui.viewmodel.SessionViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private tailrec fun Context.findActivity(): Activity? =
  when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
  }

@Composable
fun ProfileScreen(
  sessionVm: SessionViewModel,
  onBack: () -> Unit,
  onOpenStats: () -> Unit,
  onOpenHifz: () -> Unit,
  onOpenSettings: () -> Unit,
  onOpenMonitor: () -> Unit,
) {
  val strings = nurStrings()
  val isArabic = LocalAppLanguage.current == "ar"
  val context = LocalContext.current
  val profileState by sessionVm.profileState.collectAsStateWithLifecycle()
  val bookmarksState by sessionVm.bookmarksState.collectAsStateWithLifecycle()
  val prefs by sessionVm.localPrefs.collectAsStateWithLifecycle()
  val fbUser by sessionVm.currentUser.collectAsStateWithLifecycle()
  val cloudLoading by sessionVm.cloudAuthLoading.collectAsStateWithLifecycle()
  val cloudSummary by sessionVm.cloudSyncSummary.collectAsStateWithLifecycle()
  val hifzList by sessionVm.hifzProgressState.collectAsStateWithLifecycle()

  val profile = (profileState as? UiState.Success)?.data
  val bookmarksCount = (bookmarksState as? UiState.Success)?.data?.size ?: 0
  var editingName by remember { mutableStateOf(false) }
  var nameDraft by remember(prefs.displayName) { mutableStateOf(prefs.displayName) }

  Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
    NurSubTopBar(title = strings.profile, onBack = onBack)

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
      item {
        NurGlassCard(highlighted = true) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Box(
              modifier = Modifier.size(68.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer),
              contentAlignment = Alignment.Center,
            ) {
              Icon(Icons.Default.Person, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(34.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = profile?.displayName ?: (if (isArabic) "قارئ نور" else "NŪR Companion"),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
              )
              if (!profile?.email.isNullOrBlank()) {
                Text(
                  text = profile?.email.orEmpty(),
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              Spacer(Modifier.height(6.dp))
              NurBadgePill(
                text =
                  if (fbUser != null) (if (isArabic) "متصل بسحابة NŪR" else "Cloud Account Connected")
                  else (if (isArabic) "حفظ محلي على الجهاز" else "Saved Locally on Device"),
                icon = if (fbUser != null) Icons.Default.CloudDone else Icons.Default.Storage,
              )
            }
            IconButton(
              onClick = { editingName = !editingName },
              modifier = Modifier.testTag("profile_edit_name_btn"),
            ) {
              Icon(Icons.Default.Edit, contentDescription = "Edit Name", tint = MaterialTheme.colorScheme.primary)
            }
          }

          if (editingName) {
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              OutlinedTextField(
                value = nameDraft,
                onValueChange = { nameDraft = it },
                placeholder = { Text(if (isArabic) "اكتب اسمك..." else "Enter your name...") },
                singleLine = true,
                modifier = Modifier.weight(1f).testTag("profile_name_input"),
              )
              Button(
                onClick = {
                  sessionVm.setDisplayName(nameDraft)
                  editingName = false
                },
                modifier = Modifier.testTag("profile_save_name_btn"),
              ) {
                Icon(Icons.Default.Save, contentDescription = strings.save)
              }
            }
          }

          Spacer(Modifier.height(12.dp))
          Text(
            text =
              if (isArabic) "صفحة الختمة: ${profile?.khatmahPage ?: 1} • العلامات: $bookmarksCount • سور الحفظ: ${hifzList.size}"
              else "Khatmah Page: ${profile?.khatmahPage ?: 1} • Bookmarks: $bookmarksCount • Hifz Surahs: ${hifzList.size}",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.primary,
          )
        }
      }

      // Google Account & Firestore Cloud Sync Card
      item {
        NurGlassCard {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(strings.cloudSync, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            if (cloudLoading) {
              CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
            }
          }
          Spacer(Modifier.height(8.dp))
          if (fbUser == null) {
            Text(
              text =
                if (isArabic) "سجّل الدخول بحساب Google لمزامنة العلامات المرجعية، سجل العبادات، الحفظ، والمدن المفضلة عبر أجهزتك. يستمر التطبيق بالعمل كاملاً دون تسجيل دخول."
                else "Sign in with Google to securely sync bookmarks, worship logs, Hifz progress, and favorite cities across devices. Offline local mode remains active anytime.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(10.dp))
            Button(
              onClick = {
                val act = context.findActivity() ?: context
                sessionVm.signInWithGoogle(act)
              },
              enabled = !cloudLoading,
              modifier = Modifier.fillMaxWidth().height(48.dp).testTag("profile_google_signin_btn"),
            ) {
              Icon(Icons.Default.AccountCircle, contentDescription = null)
              Spacer(Modifier.width(8.dp))
              Text(strings.signInGoogle)
            }
          } else {
            val lastSyncFormatted =
              if (prefs.lastCloudSyncMs > 0L) {
                SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date(prefs.lastCloudSyncMs))
              } else {
                if (isArabic) "لم تتم المزامنة بعد" else "Not synced yet"
              }
            Text(
              text =
                if (isArabic) "آخر مزامنة: $lastSyncFormatted"
                else "Last Cloud Sync: $lastSyncFormatted",
              style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily),
              color = MaterialTheme.colorScheme.primary,
            )
            cloudSummary?.let { summary ->
              Spacer(Modifier.height(4.dp))
              Text(
                text =
                  if (isArabic) "العلامات: ${summary.syncedBookmarks} • المدن: ${summary.syncedCities} • العبادات: ${summary.syncedWorshipLogs} • الحفظ: ${summary.syncedHifzEntries}"
                  else "Bookmarks: ${summary.syncedBookmarks} • Cities: ${summary.syncedCities} • Worship: ${summary.syncedWorshipLogs} • Hifz: ${summary.syncedHifzEntries}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              Button(
                onClick = { sessionVm.syncCloudNow() },
                enabled = !cloudLoading,
                modifier = Modifier.weight(1f).testTag("profile_sync_now_btn"),
              ) {
                Icon(Icons.Default.CloudSync, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(strings.cloudSync)
              }
              OutlinedButton(
                onClick = { sessionVm.signOut() },
                enabled = !cloudLoading,
                modifier = Modifier.testTag("profile_signout_btn"),
              ) {
                Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text(strings.signOut)
              }
            }
          }
        }
      }

      item {
        OutlinedButton(onClick = onOpenHifz, modifier = Modifier.fillMaxWidth().height(50.dp).testTag("profile_hifz_btn")) {
          Icon(Icons.Default.MenuBook, contentDescription = null)
          Spacer(Modifier.width(8.dp))
          Text(strings.hifzTracker)
        }
      }
      item {
        OutlinedButton(onClick = onOpenStats, modifier = Modifier.fillMaxWidth().height(50.dp).testTag("profile_stats_btn")) {
          Icon(Icons.Default.BarChart, contentDescription = null)
          Spacer(Modifier.width(8.dp))
          Text(strings.stats)
        }
      }
      item {
        OutlinedButton(onClick = onOpenSettings, modifier = Modifier.fillMaxWidth().height(50.dp).testTag("profile_settings_btn")) {
          Icon(Icons.Default.Settings, contentDescription = null)
          Spacer(Modifier.width(8.dp))
          Text(strings.settings)
        }
      }
      item {
        OutlinedButton(onClick = onOpenMonitor, modifier = Modifier.fillMaxWidth().height(50.dp).testTag("profile_monitor_btn")) {
          Icon(Icons.Default.MonitorHeart, contentDescription = null)
          Spacer(Modifier.width(8.dp))
          Text(strings.adminMonitor)
        }
      }
    }
  }
}

@Composable
fun SettingsScreen(
  sessionVm: SessionViewModel,
  quranVm: QuranViewModel,
  opsVm: OperationsViewModel? = null,
  onBack: () -> Unit,
  onOpenStudio: () -> Unit,
  onOpenApiDocs: () -> Unit,
  onOpenUpdates: () -> Unit,
  onOpenMonitor: () -> Unit,
  onOpenAudioPerf: () -> Unit = {},
) {
  val context = LocalContext.current
  val strings = nurStrings()
  val isArabic = LocalAppLanguage.current == "ar"
  val prefs by sessionVm.localPrefs.collectAsStateWithLifecycle()
  val downloads by quranVm.downloadsState.collectAsStateWithLifecycle()
  val isDownloadingApk = opsVm?.isDownloadingAppDebugApk?.collectAsStateWithLifecycle()?.value ?: false
  val latestApkDownload = opsVm?.latestAppDebugDownload?.collectAsStateWithLifecycle()?.value

  Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
    NurSubTopBar(title = "${strings.settings} • NŪR 2.1", onBack = onBack)

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
      // Quick Operations & Tools
      item {
        NurGlassCard(highlighted = true) {
          Text(if (isArabic) "أدوات النظام والتطوير" else "System Tools & Architecture", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
          Spacer(Modifier.height(10.dp))
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = onOpenApiDocs, modifier = Modifier.weight(1f).testTag("settings_api_btn")) {
              Icon(Icons.Default.Api, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(4.dp))
              Text(if (isArabic) "نظام API" else "API System", maxLines = 1)
            }
            OutlinedButton(onClick = onOpenUpdates, modifier = Modifier.weight(1f).testTag("settings_updates_btn")) {
              Icon(Icons.Default.SystemUpdate, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(4.dp))
              Text(if (isArabic) "التحديثات" else "Updates", maxLines = 1)
            }
          }
          Spacer(Modifier.height(8.dp))
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = onOpenMonitor, modifier = Modifier.weight(1f).testTag("settings_monitor_btn")) {
              Icon(Icons.Default.MonitorHeart, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(4.dp))
              Text(if (isArabic) "المراقبة" else "Monitor", maxLines = 1)
            }
            Button(onClick = onOpenStudio, modifier = Modifier.weight(1f).testTag("settings_open_studio_btn")) {
              Icon(Icons.Default.Build, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(4.dp))
              Text(if (isArabic) "الاستوديو" else "Studio", maxLines = 1)
            }
          }
          Spacer(Modifier.height(8.dp))
          Button(
            onClick = onOpenAudioPerf,
            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("settings_audio_perf_btn"),
          ) {
            Text(strings.audioPerformanceSettings, maxLines = 1)
          }
          if (opsVm != null) {
            Spacer(Modifier.height(10.dp))
            AppDebugApkDownloadBar(
              isDownloading = isDownloadingApk,
              latestDownload = latestApkDownload,
              primaryTestTag = "settings_download_app_debug_apk_btn",
              saveAsTestTag = "settings_save_as_app_debug_apk_btn",
              onDownloadToDownloads = { opsVm.downloadAppDebugApk() },
              onSaveToUri = { uri -> opsVm.exportAppDebugApkToUri(context.contentResolver, uri) },
            )
          }
        }
      }

      item {
        NurGlassCard {
          Text(strings.languageLabel, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
          Spacer(Modifier.height(8.dp))
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
              selected = prefs.language == "ar",
              onClick = { sessionVm.setLanguage("ar") },
              label = { Text("العربية (RTL)") },
              modifier = Modifier.testTag("settings_lang_ar"),
            )
            FilterChip(
              selected = prefs.language == "en",
              onClick = { sessionVm.setLanguage("en") },
              label = { Text("English (LTR)") },
              modifier = Modifier.testTag("settings_lang_en"),
            )
          }
        }
      }

      item {
        NurGlassCard {
          Text(strings.themeLabel, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
          Spacer(Modifier.height(8.dp))
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("dark" to (if (isArabic) "ليلي فاخر" else "Dark"), "light" to (if (isArabic) "نهاري" else "Light"), "system" to (if (isArabic) "النظام" else "System"))
              .forEach { (mode, lbl) ->
                FilterChip(
                  selected = prefs.themeMode == mode,
                  onClick = { sessionVm.setThemeMode(mode) },
                  label = { Text(lbl) },
                  modifier = Modifier.testTag("settings_theme_$mode"),
                )
              }
          }
        }
      }

      item {
        NurGlassCard {
          Text("${strings.fontSizeLabel}: ${prefs.quranFontSizeSp.toInt()} sp", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
          Slider(
            value = prefs.quranFontSizeSp,
            onValueChange = { sessionVm.setQuranFontSize(it) },
            valueRange = 18f..40f,
            modifier = Modifier.testTag("settings_font_slider"),
          )
          Text(
            text = "بِسْمِ اللَّهِ الرَّحْمَٰنِ الرَّحِيمِ",
            style = MaterialTheme.typography.titleLarge.copy(fontFamily = AmiriFontFamily, fontSize = prefs.quranFontSizeSp.sp),
            color = MaterialTheme.colorScheme.primary,
          )
        }
      }

      // Daily Khatmah Goal & AI Privacy Settings
      item {
        NurGlassCard {
          Text(if (isArabic) "هدف الختمة اليومي والخصوصية" else "Daily Goal & AI Privacy", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
          Spacer(Modifier.height(8.dp))
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = if (isArabic) "هدف القراءة اليومي: ${prefs.dailyKhatmahGoalPages} صفحة" else "Daily Quran Goal: ${prefs.dailyKhatmahGoalPages} pages",
              style = MaterialTheme.typography.bodyMedium,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
              IconButton(onClick = { sessionVm.setDailyGoalPages(prefs.dailyKhatmahGoalPages - 1) }) {
                Icon(Icons.Default.Remove, contentDescription = "Decrease Goal")
              }
              Text("${prefs.dailyKhatmahGoalPages}", fontFamily = MonoFontFamily, fontWeight = FontWeight.Bold)
              IconButton(onClick = { sessionVm.setDailyGoalPages(prefs.dailyKhatmahGoalPages + 1) }) {
                Icon(Icons.Default.Add, contentDescription = "Increase Goal")
              }
            }
          }
          Spacer(Modifier.height(6.dp))
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(if (isArabic) "حفظ سجل محادثات المساعد الذكي" else "Save AI Conversation History", style = MaterialTheme.typography.titleSmall)
              Text(
                text = if (isArabic) "عند الإيقاف لن يتم تخزين الأسئلة محلياً" else "Turn off for ephemeral no-history mode",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            Switch(
              checked = prefs.saveAiHistoryPrivacy,
              onCheckedChange = { sessionVm.setSaveAiHistoryPrivacy(it) },
              modifier = Modifier.testTag("settings_ai_privacy_switch"),
            )
          }
          Spacer(Modifier.height(8.dp))
          Text(if (isArabic) "محرك الذكاء الاصطناعي:" else "AI Model Tier:", style = MaterialTheme.typography.labelLarge)
          Spacer(Modifier.height(6.dp))
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
              selected = prefs.aiModelTier == "gemini-4-hydrogen",
              onClick = { sessionVm.setAiModelTier("gemini-4-hydrogen") },
              label = { Text("Gemini 4 Hydrogen") },
            )
            FilterChip(
              selected = prefs.aiModelTier == "gemini-3.5-flash-lite",
              onClick = { sessionVm.setAiModelTier("gemini-3.5-flash-lite") },
              label = { Text("Flash Lite") },
            )
          }
        }
      }

      // Adhan & Prayer Calculations (Per-prayer + pre-Adhan)
      item {
        NurGlassCard {
          Text(strings.calcMethodLabel, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
          Spacer(Modifier.height(8.dp))
          LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(PrayerCalcMethod.entries) { m ->
              FilterChip(
                selected = prefs.calculationMethodId == m.id,
                onClick = { sessionVm.setCalculationMethod(m.id) },
                label = { Text(if (isArabic) m.nameAr else m.nameEn) },
              )
            }
          }
          Spacer(Modifier.height(8.dp))
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AsrMethod.entries.forEach { asr ->
              FilterChip(
                selected = prefs.asrMethodId == asr.id,
                onClick = { sessionVm.setAsrMethod(asr.id) },
                label = { Text(if (isArabic) asr.nameAr else asr.nameEn) },
              )
            }
          }
          Spacer(Modifier.height(8.dp))
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(strings.adhanAlertsLabel, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Switch(checked = prefs.adhanNotificationsEnabled, onCheckedChange = { sessionVm.setAdhanEnabled(it) })
          }
          if (prefs.adhanNotificationsEnabled) {
            Spacer(Modifier.height(6.dp))
            val prayerToggles =
              listOf(
                Triple("fajr", strings.fajr, prefs.adhanFajrEnabled),
                Triple("dhuhr", strings.dhuhr, prefs.adhanDhuhrEnabled),
                Triple("asr", strings.asr, prefs.adhanAsrEnabled),
                Triple("maghrib", strings.maghrib, prefs.adhanMaghribEnabled),
                Triple("isha", strings.isha, prefs.adhanIshaEnabled),
              )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              items(prayerToggles) { (key, label, active) ->
                FilterChip(
                  selected = active,
                  onClick = { sessionVm.setAdhanPrayerToggle(key, !active) },
                  label = { Text(label) },
                )
              }
            }
            Spacer(Modifier.height(8.dp))
            Text(
              text = if (isArabic) "تنبيه مسبق قبل الأذان (دقائق):" else "Pre-Adhan Reminder (minutes):",
              style = MaterialTheme.typography.labelLarge,
            )
            Spacer(Modifier.height(4.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              items(listOf(0, 5, 10, 15, 30)) { min ->
                FilterChip(
                  selected = prefs.preAdhanMinutes == min,
                  onClick = { sessionVm.setPreAdhanMinutes(min) },
                  label = {
                    Text(if (min == 0) (if (isArabic) "وقت الأذان" else "Exact") else "-${min}m")
                  },
                )
              }
            }
          }
        }
      }

      if (downloads.isNotEmpty()) {
        item {
          NurSectionHeader(title = strings.downloadedOffline)
        }
        items(downloads, key = { it.key }) { dl ->
          NurGlassCard {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
              Column(modifier = Modifier.weight(1f)) {
                Text("${dl.surahName} • ${dl.reciterName}", fontWeight = FontWeight.Bold)
                Text("${dl.fileSizeBytes / 1024} KB", style = MaterialTheme.typography.bodySmall, fontFamily = MonoFontFamily)
              }
              IconButton(onClick = { quranVm.deleteDownload(dl.key) }) {
                Icon(Icons.Default.Delete, contentDescription = strings.deleteDownload, tint = MaterialTheme.colorScheme.error)
              }
            }
          }
        }
      }

      item {
        Text(
          text = "NŪR Global Islamic Platform • v2.1.0 (Build 3)",
          style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.padding(top = 6.dp),
        )
      }
    }
  }
}
