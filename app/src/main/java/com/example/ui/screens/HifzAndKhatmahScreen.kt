package com.example.ui.screens

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.QuranCatalog
import com.example.ui.components.NurBadgePill
import com.example.ui.components.NurGlassCard
import com.example.ui.components.NurSectionHeader
import com.example.ui.components.NurSubTopBar
import com.example.ui.theme.AmiriFontFamily
import com.example.ui.theme.LocalAppLanguage
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.nurStrings
import com.example.ui.viewmodel.SessionViewModel

@Composable
fun HifzAndKhatmahScreen(
  sessionVm: SessionViewModel,
  onBack: () -> Unit,
) {
  val strings = nurStrings()
  val isArabic = LocalAppLanguage.current == "ar"
  val prefs by sessionVm.localPrefs.collectAsStateWithLifecycle()
  val hifzList by sessionVm.hifzProgressState.collectAsStateWithLifecycle()
  val readingGoals by sessionVm.dailyReadingGoals.collectAsStateWithLifecycle()

  val hifzBySurah = remember(hifzList) { hifzList.associateBy { it.surahNumber } }
  var filterIndex by remember { mutableIntStateOf(0) } // 0=All, 1=Started/Memorized, 2=Due Review
  var searchQuery by remember { mutableStateOf("") }

  val nowMs = System.currentTimeMillis()
  val totalQuranAyahs = remember { QuranCatalog.all114Surahs.sumOf { it.ayahCount } }
  val totalMemorizedAyahs = remember(hifzList) { hifzList.sumOf { it.memorizedAyahs } }
  val completedSurahs = remember(hifzList) { hifzList.count { it.masteryPercent >= 100 } }
  val dueSurahsCount = remember(hifzList, nowMs) { hifzList.count { it.memorizedAyahs > 0 && it.nextReviewMs <= nowMs } }

  val todayKey = sessionVm.todayDateKey()
  val todayGoal = readingGoals.firstOrNull { it.dateKey == todayKey }
  val todayPages = todayGoal?.pagesRead ?: 0
  val goalTarget = todayGoal?.goalPages ?: prefs.dailyKhatmahGoalPages

  val filteredSurahs =
    remember(searchQuery, filterIndex, hifzBySurah, nowMs) {
      val q = searchQuery.trim().lowercase()
      QuranCatalog.all114Surahs.filter { surah ->
        val progress = hifzBySurah[surah.number]
        val matchesFilter =
          when (filterIndex) {
            1 -> progress != null && progress.memorizedAyahs > 0
            2 -> progress != null && progress.memorizedAyahs > 0 && progress.nextReviewMs <= nowMs
            else -> true
          }
        val matchesQuery =
          q.isBlank() ||
            surah.nameArabic.contains(q) ||
            surah.nameEnglish.lowercase().contains(q) ||
            surah.number.toString() == q
        matchesFilter && matchesQuery
      }
    }

  Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
    NurSubTopBar(title = strings.hifzTracker, onBack = onBack)

    LazyColumn(
      contentPadding = PaddingValues(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      // Overall Hifz Mastery & Today's Daily Khatmah Goal Card
      item {
        NurGlassCard(highlighted = true) {
          Text(
            text = if (isArabic) "ورد الختمة اليومي • $todayKey" else "Daily Khatmah Reading Goal • $todayKey",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
          )
          Spacer(Modifier.height(6.dp))
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = "$todayPages / $goalTarget ${strings.pagesRead}",
              style = MaterialTheme.typography.titleLarge.copy(fontFamily = MonoFontFamily),
              fontWeight = FontWeight.Bold,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
              IconButton(onClick = { sessionVm.setDailyGoalPages(goalTarget - 1) }) {
                Icon(Icons.Default.Remove, contentDescription = "Decrease Goal")
              }
              IconButton(onClick = { sessionVm.setDailyGoalPages(goalTarget + 1) }) {
                Icon(Icons.Default.Add, contentDescription = "Increase Goal")
              }
            }
          }
          LinearProgressIndicator(
            progress = { (todayPages.toFloat() / goalTarget.coerceAtLeast(1)).coerceIn(0f, 1f) },
            modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)),
            color = MaterialTheme.colorScheme.primary,
          )
          Spacer(Modifier.height(10.dp))
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(1, 2, 4).forEach { delta ->
              OutlinedButton(
                onClick = { sessionVm.logDailyReadingPages(delta) },
                modifier = Modifier.weight(1f).testTag("hifz_log_pages_$delta"),
              ) {
                Text(if (isArabic) "+$delta صفحة" else "+$delta pg")
              }
            }
          }
        }
      }

      // 7-day reading bar chart & Hifz stats summary
      item {
        NurGlassCard {
          val hifzPct = (totalMemorizedAyahs.toFloat() / totalQuranAyahs.coerceAtLeast(1)).coerceIn(0f, 1f)
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(if (isArabic) "إحصائيات الحفظ الإجمالية" else "Overall Hifz Mastery", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            NurBadgePill(text = "${(hifzPct * 100).toInt()}%")
          }
          Spacer(Modifier.height(6.dp))
          LinearProgressIndicator(
            progress = { hifzPct },
            modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)),
            color = MaterialTheme.colorScheme.secondary,
          )
          Spacer(Modifier.height(8.dp))
          Text(
            text =
              if (isArabic) "الآيات المحفوظة: $totalMemorizedAyahs / $totalQuranAyahs • السور المكتملة: $completedSurahs / 114 • المستحقة للمراجعة: $dueSurahsCount"
              else "Memorized Ayahs: $totalMemorizedAyahs / $totalQuranAyahs • Completed: $completedSurahs / 114 • Due Review: $dueSurahsCount",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          val recentGoals = readingGoals.take(7).reversed()
          if (recentGoals.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            Text(if (isArabic) "القراءة اليومية (آخر ٧ أيام)" else "7-Day Reading Pages", style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.height(6.dp))
            val primary = MaterialTheme.colorScheme.primary
            val secondary = MaterialTheme.colorScheme.secondary
            Canvas(modifier = Modifier.fillMaxWidth().height(80.dp)) {
              val slotW = size.width / recentGoals.size.coerceAtLeast(1)
              val barW = slotW * 0.55f
              recentGoals.forEachIndexed { idx, g ->
                val ratio = (g.pagesRead.toFloat() / g.goalPages.coerceAtLeast(1)).coerceIn(0.08f, 1f)
                val barH = size.height * ratio
                drawRect(
                  color = if (g.pagesRead >= g.goalPages) secondary else primary,
                  topLeft = Offset(idx * slotW + (slotW - barW) / 2f, size.height - barH),
                  size = Size(barW, barH),
                )
              }
            }
          }
        }
      }

      // Filters & Search
      item {
        NurSectionHeader(title = if (isArabic) "سور القرآن الكريم (١١٤)" else "114 Surahs Hifz Log")
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
          value = searchQuery,
          onValueChange = { searchQuery = it },
          placeholder = { Text(if (isArabic) "ابحث باسم السورة أو رقمها..." else "Search Surah name or number...") },
          leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("hifz_search_input"),
        )
        Spacer(Modifier.height(8.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          val tabs =
            listOf(
              if (isArabic) "الكل (١١٤)" else "All (114)",
              if (isArabic) "قيد الحفظ والمكتملة" else "In Progress",
              if (isArabic) "تستحق المراجعة ($dueSurahsCount)" else "Due Review ($dueSurahsCount)",
            )
          items(tabs.size) { idx ->
            FilterChip(
              selected = filterIndex == idx,
              onClick = { filterIndex = idx },
              label = { Text(tabs[idx]) },
              modifier = Modifier.testTag("hifz_filter_$idx"),
            )
          }
        }
      }

      items(filteredSurahs, key = { it.number }) { surah ->
        val entry = hifzBySurah[surah.number]
        val memorized = entry?.memorizedAyahs ?: 0
        val mastery = entry?.masteryPercent ?: 0
        val revisions = entry?.revisionCount ?: 0
        val isDue = entry != null && memorized > 0 && entry.nextReviewMs <= nowMs

        NurGlassCard(highlighted = mastery >= 100 || isDue) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "${surah.number}. ${if (isArabic) surah.nameArabic else surah.nameEnglish}",
                style = MaterialTheme.typography.titleMedium.copy(fontFamily = if (isArabic) AmiriFontFamily else MaterialTheme.typography.titleMedium.fontFamily),
                fontWeight = FontWeight.Bold,
              )
              Text(
                text =
                  if (isArabic) "المحفوظ: $memorized / ${surah.ayahCount} آية • المراجعات: $revisions"
                  else "Memorized: $memorized / ${surah.ayahCount} ayahs • Revisions: $revisions",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            NurBadgePill(
              text =
                when {
                  isDue -> if (isArabic) "تستحق المراجعة" else "Due Review"
                  mastery >= 100 -> if (isArabic) "متقنة ١٠٠٪" else "100%"
                  else -> "$mastery%"
                },
              containerColor =
                if (isDue) MaterialTheme.colorScheme.errorContainer
                else MaterialTheme.colorScheme.primaryContainer,
              contentColor =
                if (isDue) MaterialTheme.colorScheme.error
                else MaterialTheme.colorScheme.primary,
            )
          }

          Spacer(Modifier.height(8.dp))
          LinearProgressIndicator(
            progress = { (mastery / 100f).coerceIn(0f, 1f) },
            modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
            color = MaterialTheme.colorScheme.primary,
          )
          Spacer(Modifier.height(8.dp))
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            IconButton(
              onClick = { sessionVm.updateSurahHifz(surah.number, surah.ayahCount, (memorized - 1).coerceAtLeast(0)) },
            ) {
              Icon(Icons.Default.Remove, contentDescription = "Decrease Ayahs")
            }
            IconButton(
              onClick = { sessionVm.updateSurahHifz(surah.number, surah.ayahCount, (memorized + 1).coerceAtMost(surah.ayahCount)) },
            ) {
              Icon(Icons.Default.Add, contentDescription = "Increase Ayahs")
            }
            OutlinedButton(
              onClick = { sessionVm.updateSurahHifz(surah.number, surah.ayahCount, surah.ayahCount) },
              modifier = Modifier.weight(1f),
            ) {
              Icon(Icons.Default.DoneAll, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(4.dp))
              Text(if (isArabic) "تحديد كمحفوظة" else "Complete", maxLines = 1)
            }
            if (memorized > 0) {
              OutlinedButton(
                onClick = { sessionVm.markSurahReviewed(surah.number, surah.ayahCount) },
                modifier = Modifier.weight(1f),
              ) {
                Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(if (isArabic) "تمت المراجعة" else "Reviewed", maxLines = 1)
              }
            }
          }
        }
      }
    }
  }
}
