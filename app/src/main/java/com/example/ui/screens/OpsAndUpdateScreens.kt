package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Api
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.components.NurBadgePill
import com.example.ui.components.NurGlassCard
import com.example.ui.components.NurSectionHeader
import com.example.ui.components.NurSubTopBar
import com.example.ui.theme.LocalAppLanguage
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.nurStrings
import com.example.ui.viewmodel.OperationsViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun UpdateManagerScreen(
  opsVm: OperationsViewModel,
  onBack: () -> Unit,
) {
  val context = androidx.compose.ui.platform.LocalContext.current
  val strings = nurStrings()
  val isArabic = LocalAppLanguage.current == "ar"
  val snapshot by opsVm.installedSnapshot.collectAsStateWithLifecycle()
  val latestCheck by opsVm.latestUpdateCheck.collectAsStateWithLifecycle()
  val isChecking by opsVm.isCheckingUpdates.collectAsStateWithLifecycle()
  val history by opsVm.updateHistory.collectAsStateWithLifecycle()
  val isDownloadingApk by opsVm.isDownloadingAppDebugApk.collectAsStateWithLifecycle()
  val latestApkDownload by opsVm.latestAppDebugDownload.collectAsStateWithLifecycle()

  Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
    NurSubTopBar(title = strings.updateManager, onBack = onBack)

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
      item {
        NurGlassCard(highlighted = true) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "NŪR ${snapshot.versionName} (Build ${snapshot.versionCode})",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
              )
              Text(
                text = snapshot.packageName,
                style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            NurBadgePill(text = if (isArabic) "مستقر وموثق" else "Verified Stable", icon = Icons.Default.VerifiedUser)
          }
          if (snapshot.signerSha256.isNotBlank()) {
            Spacer(Modifier.height(8.dp))
            Text(
              text = "X.509 SHA-256: ${snapshot.signerSha256.take(47)}...",
              style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          Spacer(Modifier.height(12.dp))
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
              onClick = { opsVm.checkForUpdates() },
              enabled = !isChecking,
              modifier = Modifier.weight(1f).testTag("update_scan_btn"),
            ) {
              if (isChecking) {
                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
              } else {
                Icon(Icons.Default.SystemUpdate, contentDescription = null, modifier = Modifier.size(18.dp))
              }
              Spacer(Modifier.width(6.dp))
              Text(if (isArabic) "فحص والتحقق" else "Scan & Verify")
            }
            OutlinedButton(
              onClick = {
                opsVm.createRollbackCheckpoint(
                  if (isArabic) "حفظ نقطة استرجاع آمنة v${snapshot.versionName}" else "Manual rollback checkpoint v${snapshot.versionName}"
                )
              },
              modifier = Modifier.testTag("update_rollback_btn"),
            ) {
              Icon(Icons.Default.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(Modifier.width(4.dp))
              Text(if (isArabic) "نقطة استرجاع" else "Checkpoint")
            }
          }
          Spacer(Modifier.height(10.dp))
          AppDebugApkDownloadBar(
            isDownloading = isDownloadingApk,
            latestDownload = latestApkDownload,
            primaryTestTag = "update_download_app_debug_apk_btn",
            saveAsTestTag = "update_save_as_app_debug_apk_btn",
            onDownloadToDownloads = { opsVm.downloadAppDebugApk() },
            onSaveToUri = { uri -> opsVm.exportAppDebugApkToUri(context.contentResolver, uri) },
          )
        }
      }

      latestCheck?.let { check ->
        item {
          NurGlassCard(highlighted = check.verified) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              Icon(
                imageVector = if (check.verified) Icons.Default.CheckCircle else Icons.Default.Warning,
                contentDescription = null,
                tint = if (check.verified) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
              )
              Text(
                text = if (isArabic) check.summaryAr else check.summaryEn,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
              )
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              NurBadgePill(text = if (check.signerMatched) "X.509 OK" else "X.509 MISMATCH")
              NurBadgePill(text = if (check.checksumMatched) "SHA-256 OK" else "SHA-256 MISMATCH")
              NurBadgePill(text = "v${check.versionName} (${check.versionCode})")
            }
            if (check.artifactPath.isNotBlank()) {
              Spacer(Modifier.height(6.dp))
              Text(
                text = check.artifactPath,
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      }

      item {
        NurSectionHeader(title = if (isArabic) "سجل الإصدارات ونقاط الاسترجاع (${history.size})" else "Release & Rollback History (${history.size})")
      }

      if (history.isEmpty()) {
        item {
          NurGlassCard {
            Text(
              text = if (isArabic) "اضغط فحص والتحقق لتسجيل حالة التوقيع الرقمي والإصدار الحالي." else "Tap Scan & Verify to inspect and log cryptographic release integrity.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      } else {
        items(history, key = { it.id }) { rec ->
          val ts = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date(rec.verifiedAtMs))
          NurGlassCard {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
              Text("v${rec.versionName} (${rec.versionCode})", fontWeight = FontWeight.Bold)
              NurBadgePill(text = rec.status)
            }
            Spacer(Modifier.height(4.dp))
            Text(if (isArabic) rec.changelogAr else rec.changelogEn, style = MaterialTheme.typography.bodySmall)
            Spacer(Modifier.height(4.dp))
            Text("$ts • ${rec.sha256.take(24)}...", style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily), color = MaterialTheme.colorScheme.onSurfaceVariant)
          }
        }
      }
    }
  }
}

@Composable
fun AdminMonitorScreen(
  opsVm: OperationsViewModel,
  onBack: () -> Unit,
  onOpenApiDocs: () -> Unit,
  onOpenUpdates: () -> Unit,
) {
  val strings = nurStrings()
  val isArabic = LocalAppLanguage.current == "ar"
  val metrics by opsVm.metrics.collectAsStateWithLifecycle()
  val dbStats by opsVm.dbStats.collectAsStateWithLifecycle()
  val diagnostics by opsVm.diagnostics.collectAsStateWithLifecycle()
  var selectedCat by remember { mutableStateOf("ALL") }
  var expandedDiagId by remember { mutableStateOf<String?>(null) }

  val categories = listOf("ALL", "CRASH", "AUDIO", "API", "DB", "SYNC", "UPDATE")
  val filteredDiagnostics =
    remember(diagnostics, selectedCat) {
      if (selectedCat == "ALL") diagnostics else diagnostics.filter { it.category == selectedCat }
    }

  Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
    NurSubTopBar(
      title = strings.adminMonitor,
      onBack = onBack,
      actions = {
        IconButton(onClick = { opsVm.refreshMetricsAndDbStats() }, modifier = Modifier.testTag("monitor_refresh_btn")) {
          Icon(Icons.Default.Refresh, contentDescription = "Refresh", tint = MaterialTheme.colorScheme.primary)
        }
      },
    )

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
      item {
        NurGlassCard(highlighted = true) {
          Text(if (isArabic) "مؤشرات الأداء والذاكرة الحية" else "Live Runtime & Storage Metrics", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
          Spacer(Modifier.height(10.dp))
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MetricTile(
              label = if (isArabic) "الذاكرة (RAM)" else "JVM Heap",
              value = "${metrics.heapUsedMb.toInt()} / ${metrics.heapMaxMb.toInt()} MB",
              modifier = Modifier.weight(1f),
            )
            MetricTile(
              label = if (isArabic) "زمن التشغيل" else "Startup",
              value = "${metrics.startupDurationMs} ms",
              modifier = Modifier.weight(1f),
            )
          }
          Spacer(Modifier.height(8.dp))
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MetricTile(
              label = if (isArabic) "التلاوات المحفوظة" else "Audio Cache",
              value = String.format(Locale.US, "%.1f MB", metrics.recitationsCacheMb),
              modifier = Modifier.weight(1f),
            )
            MetricTile(
              label = if (isArabic) "مساحة المشروع" else "Workspace",
              value = String.format(Locale.US, "%.1f MB", metrics.workspaceSizeMb),
              modifier = Modifier.weight(1f),
            )
          }
          Spacer(Modifier.height(8.dp))
          Text(
            text =
              if (isArabic) "الآيات المخزنة: ${dbStats.cachedAyahsCount} • التلاوات: ${dbStats.downloadedRecitationsCount} • جلسات AI: ${dbStats.aiSessionsCount} • الحفظ: ${dbStats.hifzTrackedSurahs} سورة"
              else "Cached Ayahs: ${dbStats.cachedAyahsCount} • Downloads: ${dbStats.downloadedRecitationsCount} • AI Sessions: ${dbStats.aiSessionsCount} • Hifz: ${dbStats.hifzTrackedSurahs}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.primary,
          )
        }
      }

      item {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedButton(onClick = onOpenApiDocs, modifier = Modifier.weight(1f)) {
            Icon(Icons.Default.Api, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text(strings.apiSystem, maxLines = 1)
          }
          OutlinedButton(onClick = onOpenUpdates, modifier = Modifier.weight(1f)) {
            Icon(Icons.Default.Security, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text(strings.updateManager, maxLines = 1)
          }
        }
      }

      item {
        NurGlassCard {
          Text(if (isArabic) "صيانة الكاش والسجلات" else "Cache & Telemetry Maintenance", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
          Spacer(Modifier.height(8.dp))
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { opsVm.clearPrayerCache() }, modifier = Modifier.weight(1f)) {
              Icon(Icons.Default.CleaningServices, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(4.dp))
              Text(if (isArabic) "كاش الصلاة" else "Prayer Cache", maxLines = 1)
            }
            OutlinedButton(onClick = { opsVm.clearDiagnostics() }, modifier = Modifier.weight(1f)) {
              Icon(Icons.Default.DeleteSweep, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(4.dp))
              Text(if (isArabic) "مسح الأعطال" else "Clear Logs", maxLines = 1)
            }
          }
        }
      }

      item {
        NurSectionHeader(title = if (isArabic) "سجل التشخيص والأعطال (${filteredDiagnostics.size})" else "Crash & Diagnostics Feed (${filteredDiagnostics.size})")
        Spacer(Modifier.height(8.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          items(categories) { cat ->
            FilterChip(
              selected = selectedCat == cat,
              onClick = { selectedCat = cat },
              label = { Text(cat) },
              modifier = Modifier.testTag("diag_cat_$cat"),
            )
          }
        }
      }

      if (filteredDiagnostics.isEmpty()) {
        item {
          NurGlassCard {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              Icon(Icons.Default.History, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
              Text(
                text = if (isArabic) "لا توجد أخطاء مسجلة في هذه الفئة — النظام يعمل باستقرار." else "No diagnostics recorded for this category — system running cleanly.",
                style = MaterialTheme.typography.bodySmall,
              )
            }
          }
        }
      } else {
        items(filteredDiagnostics, key = { it.id }) { diag ->
          val ts = SimpleDateFormat("MM-dd HH:mm:ss", Locale.US).format(Date(diag.createdAtMs))
          val expanded = expandedDiagId == diag.id
          NurGlassCard(
            modifier = Modifier.clickable { expandedDiagId = if (expanded) null else diag.id },
          ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
              NurBadgePill(text = "${diag.category} • ${diag.severity}")
              Text(ts, style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily))
            }
            Spacer(Modifier.height(6.dp))
            Text(diag.message, style = MaterialTheme.typography.bodyMedium)
            if (expanded && diag.stackTrace.isNotBlank()) {
              Spacer(Modifier.height(8.dp))
              Surface(shape = RoundedCornerShape(8.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
                Text(
                  text = diag.stackTrace.take(800),
                  style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                  modifier = Modifier.padding(8.dp),
                )
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun MetricTile(
  label: String,
  value: String,
  modifier: Modifier = Modifier,
) {
  Surface(
    modifier = modifier,
    shape = RoundedCornerShape(14.dp),
    color = MaterialTheme.colorScheme.surfaceVariant,
  ) {
    Column(modifier = Modifier.padding(12.dp)) {
      Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
      Spacer(Modifier.height(4.dp))
      Text(value, style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFontFamily), fontWeight = FontWeight.Bold)
    }
  }
}
