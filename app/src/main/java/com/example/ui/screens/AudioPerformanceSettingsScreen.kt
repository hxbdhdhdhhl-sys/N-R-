package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.AnimationQuality
import com.example.core.FpsMode
import com.example.ui.components.AudioControlCenterPanel
import com.example.ui.components.NurBadgePill
import com.example.ui.components.NurGlassCard
import com.example.ui.components.NurSubTopBar
import com.example.ui.theme.LocalAppLanguage
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.nurStrings
import com.example.ui.viewmodel.QuranViewModel
import com.example.ui.viewmodel.SessionViewModel
import kotlin.math.roundToInt

@Composable
fun AudioPerformanceSettingsScreen(
  sessionVm: SessionViewModel,
  quranVm: QuranViewModel,
  onBack: () -> Unit,
) {
  val strings = nurStrings()
  val isArabic = LocalAppLanguage.current == "ar"
  val prefs by sessionVm.localPrefs.collectAsStateWithLifecycle()
  val snapshot by sessionVm.deviceCapabilities.collectAsStateWithLifecycle()
  val resolvedProfile by sessionVm.resolvedPerformanceProfile.collectAsStateWithLifecycle()
  val audioState by quranVm.audioState.collectAsStateWithLifecycle()

  LaunchedEffect(Unit) {
    sessionVm.refreshDeviceDiagnostics()
  }

  Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
    NurSubTopBar(
      title = strings.audioPerformanceSettings,
      onBack = onBack,
      actions = {
        IconButton(
          onClick = { sessionVm.refreshDeviceDiagnostics() },
          modifier = Modifier.testTag("perf_refresh_btn"),
        ) {
          Icon(
            Icons.Default.Refresh,
            contentDescription = if (isArabic) "تحديث قراءة الجهاز" else "Refresh Device Telemetry",
            tint = MaterialTheme.colorScheme.primary,
          )
        }
      },
    )

    LazyColumn(
      contentPadding = PaddingValues(16.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      // 1. Device Performance Manager Telemetry Card
      item {
        NurGlassCard(highlighted = true, modifier = Modifier.testTag("device_perf_manager_card")) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              Icon(Icons.Default.Memory, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
              Text(
                text = strings.devicePerformanceLabel,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
              )
            }
            NurBadgePill(text = "${snapshot.performanceScore}/100")
          }

          Spacer(Modifier.height(8.dp))
          LinearProgressIndicator(
            progress = { (snapshot.performanceScore / 100f).coerceIn(0f, 1f) },
            modifier = Modifier.fillMaxWidth().height(6.dp),
            color = MaterialTheme.colorScheme.primary,
          )
          Spacer(Modifier.height(10.dp))

          val supportedHzLabel =
            snapshot.supportedRefreshRatesHz.joinToString(" / ") { "${it.roundToInt()}Hz" }
          TelemetryRow(
            label = if (isArabic) "المعالج والأنوية" else "CPU & Architecture",
            value = "${snapshot.cpuCores} Cores • ${snapshot.cpuArchitecture}",
          )
          TelemetryRow(
            label = if (isArabic) "الذاكرة المتاحة" else "RAM Memory",
            value = "${snapshot.availableRamMb} MB / ${snapshot.totalRamMb} MB",
          )
          TelemetryRow(
            label = if (isArabic) "تردد الشاشة المدعوم" else "Display Refresh Rates",
            value = "${snapshot.activeRefreshRateHz.roundToInt()}Hz ($supportedHzLabel)",
          )
          TelemetryRow(
            label = if (isArabic) "البطارية والحرارة" else "Battery & Thermal",
            value =
              "${snapshot.batteryPercent}% • ${if (isArabic) snapshot.thermalTier.labelAr else snapshot.thermalTier.labelEn}",
          )
          TelemetryRow(
            label = if (isArabic) "القدرة الرسومية" else "Graphics Engine",
            value = "OpenGL ES ${snapshot.glEsVersion}",
          )

          Spacer(Modifier.height(10.dp))
          NurBadgePill(
            text =
              if (isArabic) "الإطار الفعلي الآن: ${resolvedProfile.effectiveFps} FPS • ${resolvedProfile.reasonAr}"
              else "Active: ${resolvedProfile.effectiveFps} FPS • ${resolvedProfile.reasonEn}",
            icon = Icons.Default.Speed,
          )
          Spacer(Modifier.height(10.dp))
          Button(
            onClick = { sessionVm.applyRecommendedPerformanceSettings() },
            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("perf_apply_recommended_btn"),
          ) {
            Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(
              if (isArabic) "تطبيق الإعدادات المثلى للجهاز (${snapshot.recommendedFpsMode.labelAr})"
              else "Apply Optimal Settings (${snapshot.recommendedFpsMode.labelEn})",
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
      }

      // 2. FPS Frame Rate Control Card (30 / 60 / 120 / Auto)
      item {
        val currentFps = FpsMode.fromId(prefs.fpsMode)
        NurGlassCard(modifier = Modifier.testTag("fps_mode_card")) {
          Text(strings.frameRateModeLabel, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
          Spacer(Modifier.height(6.dp))
          Text(
            text =
              if (isArabic) "تحكم فعلي بمعدل إطارات الشاشة وحركة الواجهة مع احترام قدرات العتاد."
              else "Hardware-aware display pacing & motion tuning respecting screen and thermal limits.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Spacer(Modifier.height(10.dp))

          LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(FpsMode.entries) { mode ->
              val isAllowed = mode != FpsMode.FPS_120 || snapshot.supports120Fps
              FilterChip(
                selected = currentFps == mode,
                enabled = isAllowed,
                onClick = { sessionVm.setFpsMode(mode.id) },
                label = { Text(if (isArabic) mode.labelAr else mode.labelEn) },
                modifier = Modifier.testTag("fps_chip_${mode.id}"),
              )
            }
          }

          if (!snapshot.supports120Fps) {
            Spacer(Modifier.height(6.dp))
            Text(
              text =
                if (isArabic) "خيار 120 FPS معطل تلقائياً لأن شاشة الجهاز الحالية تدعم حتى ${(snapshot.supportedRefreshRatesHz.maxOrNull() ?: 60f).roundToInt()}Hz فقط."
                else "120 FPS is disabled because this display supports up to ${(snapshot.supportedRefreshRatesHz.maxOrNull() ?: 60f).roundToInt()}Hz.",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.secondary,
            )
          }
        }
      }

      // 3. Auto Performance, Animation Quality & Battery Optimization
      item {
        val currentAnim = AnimationQuality.fromId(prefs.animationQuality)
        NurGlassCard(modifier = Modifier.testTag("perf_toggles_card")) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(strings.autoPerformanceLabel, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
              Text(
                text =
                  if (isArabic) "مراقبة الحرارة والبطارية وتقليل الضغط تلقائياً عند الحاجة"
                  else "Monitors heat and battery to scale down pacing safely",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            Switch(
              checked = prefs.autoPerformanceEnabled,
              onCheckedChange = { sessionVm.setAutoPerformanceEnabled(it) },
              modifier = Modifier.testTag("perf_auto_switch"),
            )
          }

          Spacer(Modifier.height(10.dp))
          Text(strings.animationQualityLabel, style = MaterialTheme.typography.labelLarge)
          Spacer(Modifier.height(6.dp))
          LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(AnimationQuality.entries) { anim ->
              FilterChip(
                selected = currentAnim == anim,
                onClick = { sessionVm.setAnimationQuality(anim.id) },
                label = { Text(if (isArabic) anim.labelAr else anim.labelEn) },
                modifier = Modifier.testTag("anim_chip_${anim.id}"),
              )
            }
          }

          Spacer(Modifier.height(10.dp))
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              Icon(Icons.Default.BatteryChargingFull, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
              Column {
                Text(strings.batteryOptimizationLabel, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(
                  text =
                    if (isArabic) "تقليل استهلاك الطاقة عند انخفاض الشحن أو الخمول"
                    else "Conserves battery when charge drops or screen is idle",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
            Switch(
              checked = prefs.batteryOptimizationEnabled,
              onCheckedChange = { sessionVm.setBatteryOptimizationEnabled(it) },
              modifier = Modifier.testTag("perf_battery_switch"),
            )
          }
        }
      }

      // 4. Integrated Audio Control Center
      item {
        AudioControlCenterPanel(
          prefs = prefs,
          audioState = audioState,
          onQuranVolumeChange = { sessionVm.setQuranVolume(it) },
          onEffectsVolumeChange = { sessionVm.setEffectsVolume(it) },
          onToggleMute = { sessionVm.toggleAudioMute() },
          onRestoreAudioDefaults = { sessionVm.restoreAudioDefaults() },
          onSelectQualityTier = { sessionVm.setAudioQualityTier(it.id) },
          onSelectClarityProfile = { sessionVm.setAudioClarityProfile(it.id) },
          onSelectSpeed = { quranVm.setSpeed(it) },
          onTestSoundEffect = { sessionVm.playTestSoundEffect() },
          onTogglePlayPause = { quranVm.togglePlayPause() },
          showIndependentTransport = true,
        )
      }

      // 5. Restore All Audio & Performance Defaults
      item {
        OutlinedButton(
          onClick = { sessionVm.restoreAllAudioAndPerformanceDefaults() },
          modifier = Modifier.fillMaxWidth().height(50.dp).testTag("perf_restore_all_btn"),
        ) {
          Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(8.dp))
          Text(
            if (isArabic) "استعادة جميع إعدادات الصوت والأداء الافتراضية"
            else "Restore All Audio & Performance Defaults"
          )
        }
      }
    }
  }
}

@Composable
private fun TelemetryRow(label: String, value: String) {
  Row(
    modifier = Modifier.fillMaxWidth().height(26.dp),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
    Spacer(Modifier.width(8.dp))
    Text(
      text = value,
      style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFontFamily),
      fontWeight = FontWeight.SemiBold,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
  }
}
