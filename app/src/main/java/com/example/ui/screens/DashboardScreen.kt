package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Api
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.MonitorHeart
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.core.UiState
import com.example.data.model.AdhkarAndHadithCatalog
import com.example.data.model.WorldCityCatalog
import com.example.ui.components.NurBadgePill
import com.example.ui.components.NurGlassCard
import com.example.ui.components.NurSectionHeader
import com.example.ui.theme.AmiriFontFamily
import com.example.ui.theme.CinzelFontFamily
import com.example.ui.theme.LocalAppLanguage
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.nurStrings
import com.example.ui.viewmodel.PrayerQiblaViewModel
import com.example.ui.viewmodel.SessionViewModel
import com.example.ui.viewmodel.WorldTimeViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

private data class QuickActionItem(
  val tag: String,
  val title: String,
  val icon: ImageVector,
  val onClick: () -> Unit,
)

@Composable
fun DashboardScreen(
  sessionVm: SessionViewModel,
  prayerVm: PrayerQiblaViewModel,
  worldTimeVm: WorldTimeViewModel,
  onOpenQuran: () -> Unit,
  onOpenReciters: () -> Unit,
  onOpenWorldTime: () -> Unit,
  onOpenWorldMap: () -> Unit,
  onOpenPrayer: () -> Unit,
  onOpenQibla: () -> Unit,
  onOpenAdhkar: () -> Unit,
  onOpenCalendar: () -> Unit,
  onOpenAiAssistant: () -> Unit,
  onOpenStats: () -> Unit,
  onOpenHifz: () -> Unit,
  onOpenApiDocs: () -> Unit,
  onOpenUpdates: () -> Unit,
  onOpenMonitor: () -> Unit,
  onOpenProfile: () -> Unit,
  onOpenSettings: () -> Unit,
  onOpenStudio: () -> Unit,
  onOpenAudioPerf: () -> Unit = {},
) {
  val strings = nurStrings()
  val isArabic = LocalAppLanguage.current == "ar"
  val profileState by sessionVm.profileState.collectAsStateWithLifecycle()
  val prayerTimes by prayerVm.livePrayerTimes.collectAsStateWithLifecycle()
  val syncedUtcMs by worldTimeVm.syncedUtcMs.collectAsStateWithLifecycle()
  val prefs by sessionVm.localPrefs.collectAsStateWithLifecycle()
  val fbUser by sessionVm.currentUser.collectAsStateWithLifecycle()
  val hifzList by sessionVm.hifzProgressState.collectAsStateWithLifecycle()
  val readingGoals by sessionVm.dailyReadingGoals.collectAsStateWithLifecycle()

  val profile = (profileState as? UiState.Success)?.data
  val todayGoal = readingGoals.firstOrNull { it.dateKey == sessionVm.todayDateKey() }
  val todayPages = todayGoal?.pagesRead ?: 0
  val goalTarget = todayGoal?.goalPages ?: prefs.dailyKhatmahGoalPages
  val memorizedSurahs = hifzList.count { it.masteryPercent >= 100 }
  val makkahTime =
    SimpleDateFormat("HH:mm:ss", Locale.US).apply { timeZone = TimeZone.getTimeZone("Asia/Riyadh") }.format(Date(syncedUtcMs))
  val localTime = SimpleDateFormat("HH:mm:ss", Locale.US).format(Date(syncedUtcMs))

  val quickActions =
    listOf(
      QuickActionItem("qa_quran", strings.navQuran, Icons.Default.MenuBook, onOpenQuran),
      QuickActionItem("qa_audio_perf", strings.audioPerformanceSettings, Icons.Default.Headphones, onOpenAudioPerf),
      QuickActionItem("qa_hifz", strings.hifzTracker, Icons.Default.Verified, onOpenHifz),
      QuickActionItem("qa_reciters", strings.reciters, Icons.Default.Headphones, onOpenReciters),
      QuickActionItem("qa_ai", strings.aiAssistant, Icons.Default.AutoAwesome, onOpenAiAssistant),
      QuickActionItem("qa_qibla", strings.qibla, Icons.Default.Explore, onOpenQibla),
      QuickActionItem("qa_map", strings.worldMap, Icons.Default.Public, onOpenWorldMap),
      QuickActionItem("qa_calendar", strings.calendar, Icons.Default.CalendarMonth, onOpenCalendar),
      QuickActionItem("qa_stats", strings.stats, Icons.Default.BarChart, onOpenStats),
      QuickActionItem("qa_time", strings.navWorldTime, Icons.Default.AccessTime, onOpenWorldTime),
      QuickActionItem("qa_api", strings.apiSystem, Icons.Default.Api, onOpenApiDocs),
      QuickActionItem("qa_updates", strings.updateManager, Icons.Default.SystemUpdate, onOpenUpdates),
      QuickActionItem("qa_monitor", strings.adminMonitor, Icons.Default.MonitorHeart, onOpenMonitor),
      QuickActionItem("qa_studio", strings.projectStudio, Icons.Default.Build, onOpenStudio),
    )

  LazyColumn(
    modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(16.dp),
  ) {
    // Top Brand Header
    item {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
              text = "NŪR • نُور 2.1",
              style = MaterialTheme.typography.headlineMedium.copy(fontFamily = CinzelFontFamily),
              color = MaterialTheme.colorScheme.primary,
              fontWeight = FontWeight.Bold,
            )
            if (fbUser != null) {
              Icon(Icons.Default.CloudDone, contentDescription = strings.cloudSync, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
            }
          }
          Text(
            text = profile?.displayName ?: strings.tagline,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
          IconButton(onClick = onOpenSettings, modifier = Modifier.testTag("dash_settings_btn")) {
            Icon(Icons.Default.Settings, contentDescription = strings.settings, tint = MaterialTheme.colorScheme.onSurface)
          }
          IconButton(onClick = onOpenProfile, modifier = Modifier.testTag("dash_profile_btn")) {
            Icon(Icons.Default.Person, contentDescription = strings.profile, tint = MaterialTheme.colorScheme.onSurface)
          }
        }
      }
    }

    // Luxury Hero Banner Card
    item {
      Surface(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onOpenPrayer).testTag("dash_hero_prayer"),
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
        shadowElevation = 8.dp,
      ) {
        Box(modifier = Modifier.fillMaxWidth().heightIn(min = 210.dp)) {
          Image(
            painter = painterResource(id = R.drawable.img_nur_hero_banner_1796319276088),
            contentDescription = null,
            modifier = Modifier.matchParentSize(),
            contentScale = ContentScale.Crop,
          )
          Box(
            modifier =
              Modifier.matchParentSize()
                .background(
                  Brush.verticalGradient(
                    listOf(Color(0x88071A14), Color(0xBB07140F), Color(0xEE070B0A))
                  )
                )
          )
          Column(
            modifier = Modifier.fillMaxWidth().heightIn(min = 210.dp).padding(18.dp),
            verticalArrangement = Arrangement.SpaceBetween,
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Box(modifier = Modifier.weight(1f)) {
                NurBadgePill(text = prayerTimes?.hijriLabel ?: "")
              }
              NurBadgePill(
                text =
                  prayerTimes?.cityName
                    ?: (if (isArabic) WorldCityCatalog.majorCities.first().nameAr else WorldCityCatalog.majorCities.first().nameEn),
                containerColor = Color(0x660B3527),
                contentColor = Color(0xFFF3D574),
              )
            }

            Spacer(Modifier.height(16.dp))

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(12.dp),
              verticalAlignment = Alignment.Bottom,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = strings.nextPrayer,
                  style = MaterialTheme.typography.labelLarge,
                  color = Color(0xFFD4AF37),
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
                Text(
                  text =
                    if (isArabic) "${prayerTimes?.nextPrayerNameAr ?: "الفجر"} • ${prayerTimes?.nextPrayerTime ?: "--:--"}"
                    else "${prayerTimes?.nextPrayerNameEn ?: "Fajr"} • ${prayerTimes?.nextPrayerTime ?: "--:--"}",
                  style = MaterialTheme.typography.headlineMedium,
                  color = Color.White,
                  fontWeight = FontWeight.Bold,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
                Text(
                  text = "${strings.remaining}: ${prayerTimes?.countdownText ?: "00:00:00"}",
                  style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFontFamily),
                  color = Color(0xFFA7F3D0),
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }

              Column(horizontalAlignment = Alignment.End) {
                Text(
                  text = strings.makkah,
                  style = MaterialTheme.typography.labelSmall,
                  color = Color(0xFFD4AF37),
                )
                Text(
                  text = makkahTime,
                  style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFontFamily),
                  color = Color.White,
                  fontWeight = FontWeight.Bold,
                )
                Text(
                  text = localTime,
                  style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                  color = Color(0xFF9EB4AA),
                )
              }
            }
          }
        }
      }
    }

    // Khatmah & Hifz Progress + AI Assistant Strip
    item {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        val currentPage = (profile?.khatmahPage ?: 1L).toInt()
        val pct = (currentPage / 604f).coerceIn(0f, 1f)
        NurGlassCard(
          modifier = Modifier.weight(1f).testTag("dash_khatmah_card"),
          onClick = onOpenHifz,
        ) {
          Text(strings.khatmahProgress, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
          Spacer(Modifier.height(4.dp))
          Text(
            text = "$currentPage / 604",
            style = MaterialTheme.typography.titleLarge.copy(fontFamily = MonoFontFamily),
            fontWeight = FontWeight.Bold,
          )
          Text(
            text =
              if (isArabic) "اليوم: $todayPages/$goalTarget ص • الحفظ: $memorizedSurahs سورة"
              else "Today: $todayPages/$goalTarget pg • Hifz: $memorizedSurahs",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Spacer(Modifier.height(6.dp))
          LinearProgressIndicator(
            progress = { pct },
            modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(4.dp)),
            color = MaterialTheme.colorScheme.primary,
          )
        }

        NurGlassCard(
          modifier = Modifier.weight(1f).testTag("dash_ai_card"),
          highlighted = true,
          onClick = onOpenAiAssistant,
        ) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
            Text("${strings.aiAssistant} 2.0", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
          }
          Spacer(Modifier.height(6.dp))
          Text(
            text = if (isArabic) "اسأل عن القرآن والتفسير والحديث بمصادر وروابط موثوقة" else "Ask Quran, Tafsir & Hadith with verified links",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
    }

    // Quick Access Grid
    item {
      NurSectionHeader(title = strings.quickAccess)
      Spacer(Modifier.height(10.dp))
      LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        items(quickActions, key = { it.tag }) { action ->
          Surface(
            modifier =
              Modifier.size(width = 96.dp, height = 96.dp)
                .clickable(onClick = action.onClick)
                .testTag(action.tag),
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)),
          ) {
            Column(
              modifier = Modifier.fillMaxSize().padding(10.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.Center,
            ) {
              Box(
                modifier =
                  Modifier.size(40.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
              ) {
                Icon(
                  imageVector = action.icon,
                  contentDescription = action.title,
                  tint = MaterialTheme.colorScheme.primary,
                  modifier = Modifier.size(22.dp),
                )
              }
              Spacer(Modifier.height(8.dp))
              Text(
                text = action.title,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }
        }
      }
    }

    // Verse of the Day
    item {
      NurGlassCard(highlighted = true, onClick = onOpenQuran, modifier = Modifier.testTag("dash_verse_card")) {
        NurBadgePill(text = strings.verseOfDay)
        Spacer(Modifier.height(10.dp))
        Text(
          text = "اللَّهُ نُورُ السَّمَاوَاتِ وَالْأَرْضِ ۚ مَثَلُ نُورِهِ كَمِشْكَاةٍ فِيهَا مِصْبَاحٌ",
          style =
            MaterialTheme.typography.headlineMedium.copy(
              fontFamily = AmiriFontFamily,
              fontSize = 24.sp,
              lineHeight = 40.sp,
            ),
          color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(Modifier.height(8.dp))
        Text(
          text =
            if (isArabic) "سورة النور • الآية ٣٥"
            else "Allah is the Light of the heavens and the earth. (Surah An-Nur 24:35)",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.primary,
        )
      }
    }

    // Hadith of the Day
    item {
      val hadith = AdhkarAndHadithCatalog.hadiths[1]
      NurGlassCard(onClick = onOpenAdhkar, modifier = Modifier.testTag("dash_hadith_card")) {
        NurBadgePill(
          text = strings.hadithOfDay,
          containerColor = MaterialTheme.colorScheme.secondaryContainer,
          contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        )
        Spacer(Modifier.height(10.dp))
        Text(
          text = hadith.textArabic,
          style = MaterialTheme.typography.titleLarge.copy(fontFamily = AmiriFontFamily, lineHeight = 32.sp),
        )
        Spacer(Modifier.height(6.dp))
        Text(
          text = if (isArabic) hadith.reference else "${hadith.textEnglish} (${hadith.reference})",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }

    item { Spacer(Modifier.height(12.dp)) }
  }
}
