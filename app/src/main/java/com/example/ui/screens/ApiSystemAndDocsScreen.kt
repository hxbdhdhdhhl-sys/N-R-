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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.api.ApiSystemRegistry
import com.example.ui.components.NurBadgePill
import com.example.ui.components.NurGlassCard
import com.example.ui.components.NurSectionHeader
import com.example.ui.components.NurSubTopBar
import com.example.ui.theme.LocalAppLanguage
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.nurStrings
import com.example.ui.viewmodel.OperationsViewModel
import com.example.ui.viewmodel.SessionViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ApiSystemAndDocsScreen(
  opsVm: OperationsViewModel,
  sessionVm: SessionViewModel,
  onBack: () -> Unit,
) {
  val strings = nurStrings()
  val isArabic = LocalAppLanguage.current == "ar"
  val healthStates by opsVm.apiHealthStates.collectAsStateWithLifecycle()
  val isChecking by opsVm.isCheckingHealth.collectAsStateWithLifecycle()
  val apiLogs by opsVm.apiLogs.collectAsStateWithLifecycle()
  val prefs by sessionVm.localPrefs.collectAsStateWithLifecycle()

  var selectedTab by remember { mutableIntStateOf(0) }
  val tabTitles =
    listOf(
      if (isArabic) "الحالة والحدود" else "Health & Quota",
      if (isArabic) "إعدادات API" else "Configuration",
      if (isArabic) "توثيق المطورين" else "Developer Docs",
    )

  Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
    NurSubTopBar(title = strings.apiSystem, onBack = onBack)

    TabRow(selectedTabIndex = selectedTab) {
      tabTitles.forEachIndexed { idx, title ->
        Tab(
          selected = selectedTab == idx,
          onClick = { selectedTab = idx },
          text = { Text(title, maxLines = 1) },
          modifier = Modifier.testTag("api_tab_$idx"),
        )
      }
    }

    when (selectedTab) {
      0 -> {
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
                    text = if (isArabic) "مراقبة الخدمات الفورية" else "Live API Service Telemetry",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                  )
                  Text(
                    text = if (isArabic) "اختبار الاتصال وقياس زمن الاستجابة وحدود الطلبات (60s)" else "Probe HTTPS endpoints, round-trip latency & 60s rate limits",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
                Button(
                  onClick = { opsVm.checkApiHealth() },
                  enabled = !isChecking,
                  modifier = Modifier.testTag("api_run_health_btn"),
                ) {
                  if (isChecking) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                  } else {
                    Icon(Icons.Default.HealthAndSafety, contentDescription = null, modifier = Modifier.size(18.dp))
                  }
                  Spacer(Modifier.width(6.dp))
                  Text(if (isArabic) "فحص حي" else "Check")
                }
              }
            }
          }

          items(healthStates, key = { it.spec.serviceId }) { st ->
            NurGlassCard {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = if (isArabic) st.spec.nameAr else st.spec.nameEn,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                  )
                  Text(
                    text = "${st.activeProvider} • ${st.spec.authType}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
                val badgeText =
                  when (st.isHealthy) {
                    true -> "OK ${st.lastLatencyMs ?: 0}ms"
                    false -> st.lastError ?: "Offline"
                    null -> if (isArabic) "جاهز" else "Standby"
                  }
                NurBadgePill(
                  text = badgeText,
                  icon = if (st.isHealthy == false) Icons.Default.ErrorOutline else Icons.Default.CheckCircle,
                  containerColor =
                    if (st.isHealthy == false) MaterialTheme.colorScheme.errorContainer
                    else MaterialTheme.colorScheme.primaryContainer,
                  contentColor =
                    if (st.isHealthy == false) MaterialTheme.colorScheme.error
                    else MaterialTheme.colorScheme.primary,
                )
              }
              Spacer(Modifier.height(8.dp))
              val quotaRatio = (st.requestsInWindow.toFloat() / st.rateLimitPerMinute.coerceAtLeast(1)).coerceIn(0f, 1f)
              LinearProgressIndicator(
                progress = { quotaRatio },
                modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp)),
                color = MaterialTheme.colorScheme.secondary,
              )
              Spacer(Modifier.height(4.dp))
              Text(
                text = "60s Rate Quota: ${st.requestsInWindow} / ${st.rateLimitPerMinute} req • Backup: ${st.spec.backupProvider}",
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }

          item {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              NurSectionHeader(title = if (isArabic) "أحدث طلبات الشبكة (${apiLogs.size})" else "Recent API Telemetry (${apiLogs.size})")
              if (apiLogs.isNotEmpty()) {
                OutlinedButton(onClick = { opsVm.clearApiLogs() }) {
                  Icon(Icons.Default.DeleteSweep, contentDescription = null, modifier = Modifier.size(16.dp))
                  Spacer(Modifier.width(4.dp))
                  Text(if (isArabic) "مسح" else "Clear")
                }
              }
            }
          }

          items(apiLogs.take(25), key = { it.id }) { log ->
            val ts = SimpleDateFormat("HH:mm:ss", Locale.US).format(Date(log.timestampMs))
            NurGlassCard {
              Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("${log.providerName} • HTTP ${log.statusCode}", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                Text("${log.latencyMs} ms • $ts", style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily))
              }
              Text(
                text = log.endpoint,
                style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily),
                color = if (log.success) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
              )
              if (log.errorMessage.isNotBlank()) {
                Text(log.errorMessage, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
              }
            }
          }
        }
      }

      1 -> {
        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
          item {
            NurGlassCard(highlighted = true) {
              Text(if (isArabic) "مزود القرآن والتفسير" else "Quran & Tafsir Provider", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
              Spacer(Modifier.height(8.dp))
              Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                  selected = prefs.quranApiProvider == "alquran_cloud",
                  onClick = { sessionVm.setQuranApiProvider("alquran_cloud") },
                  label = { Text("AlQuran Cloud Primary") },
                )
                FilterChip(
                  selected = prefs.quranApiProvider == "islamic_cdn",
                  onClick = { sessionVm.setQuranApiProvider("islamic_cdn") },
                  label = { Text("Islamic Network Mirror") },
                )
              }
            }
          }

          item {
            NurGlassCard {
              Text(if (isArabic) "مزود مواقيت الصلاة" else "Prayer Calculation Source", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
              Spacer(Modifier.height(8.dp))
              Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                  selected = prefs.prayerApiProvider == "aladhan",
                  onClick = { sessionVm.setPrayerApiProvider("aladhan") },
                  label = { Text("AlAdhan Live + Cache") },
                )
                FilterChip(
                  selected = prefs.prayerApiProvider == "astronomical_local",
                  onClick = { sessionVm.setPrayerApiProvider("astronomical_local") },
                  label = { Text("Local Astronomical Engine") },
                )
              }
            }
          }

          item {
            NurGlassCard {
              Text(if (isArabic) "نموذج المساعد الذكي (Firebase AI Logic)" else "AI Scholar Model Routing", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
              Spacer(Modifier.height(8.dp))
              Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                  selected = prefs.aiModelTier == "gemini-4-hydrogen",
                  onClick = { sessionVm.setAiModelTier("gemini-4-hydrogen") },
                  label = { Text("Gemini 4 Hydrogen") },
                )
                FilterChip(
                  selected = prefs.aiModelTier == "gemini-3.5-flash-lite",
                  onClick = { sessionVm.setAiModelTier("gemini-3.5-flash-lite") },
                  label = { Text("Flash Lite (Fast)") },
                )
              }
              Spacer(Modifier.height(10.dp))
              Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.Security, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text(
                  text =
                    if (isArabic) "الأمان: جميع طلبات الذكاء الاصطناعي مؤمنة عبر Firebase App Check بدون أي مفاتيح سرية داخل APK."
                    else "Zero-Secret Security: AI calls are attested via Firebase App Check with zero embedded API keys.",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
        }
      }

      else -> {
        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
          items(ApiSystemRegistry.documentationCatalog, key = { it.id }) { doc ->
            NurGlassCard {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text(
                  text = if (isArabic) doc.serviceNameAr else doc.serviceNameEn,
                  style = MaterialTheme.typography.titleMedium,
                  fontWeight = FontWeight.Bold,
                  modifier = Modifier.weight(1f),
                )
                NurBadgePill(text = doc.method)
              }
              Spacer(Modifier.height(6.dp))
              Text(
                text = doc.endpoint,
                style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily),
                color = MaterialTheme.colorScheme.primary,
              )
              Spacer(Modifier.height(6.dp))
              Text(if (isArabic) doc.summaryAr else doc.summaryEn, style = MaterialTheme.typography.bodySmall)
              Spacer(Modifier.height(8.dp))
              Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.fillMaxWidth(),
              ) {
                Text(
                  text = doc.sampleResponseJson,
                  style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                  modifier = Modifier.padding(10.dp),
                )
              }
              Spacer(Modifier.height(6.dp))
              Text(
                text = if (isArabic) doc.securityNoteAr else doc.securityNoteEn,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.secondary,
              )
            }
          }
        }
      }
    }
  }
}
