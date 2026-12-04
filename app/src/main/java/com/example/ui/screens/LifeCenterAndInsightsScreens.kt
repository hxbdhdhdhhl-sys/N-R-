package com.example.ui.screens

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.UiState
import com.example.data.model.AdhkarAndHadithCatalog
import com.example.data.model.NamesOfAllahCatalog
import com.example.data.model.WorshipLog
import com.example.ui.components.NurBadgePill
import com.example.ui.components.NurGlassCard
import com.example.ui.components.NurSectionHeader
import com.example.ui.components.NurSubTopBar
import com.example.ui.theme.AmiriFontFamily
import com.example.ui.theme.LocalAppLanguage
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.nurStrings
import com.example.ui.viewmodel.HadithViewModel
import com.example.ui.viewmodel.SessionViewModel

@Composable
fun AdhkarTasbihScreen(
  sessionVm: SessionViewModel,
  hadithVm: HadithViewModel,
) {
  val strings = nurStrings()
  val isArabic = LocalAppLanguage.current == "ar"
  val haptic = LocalHapticFeedback.current
  val profileState by sessionVm.profileState.collectAsStateWithLifecycle()
  val worshipLogsState by sessionVm.worshipLogsState.collectAsStateWithLifecycle()
  val prefs by sessionVm.localPrefs.collectAsStateWithLifecycle()
  val hadiths by hadithVm.hadiths.collectAsStateWithLifecycle()
  val adhkarCounts by sessionVm.dailyAdhkarCounts.collectAsStateWithLifecycle()

  var activeSection by remember { mutableIntStateOf(0) }
  var namesQuery by remember { mutableStateOf("") }

  var tasbihTarget by remember { mutableIntStateOf(33) }
  var tasbihCurrent by remember { mutableIntStateOf(0) }
  var selectedPhraseIdx by remember { mutableIntStateOf(0) }
  val tasbihPhrases =
    listOf(
      "سُبْحَانَ اللَّهِ" to "SubhanAllah",
      "الْحَمْدُ لِلَّهِ" to "Alhamdulillah",
      "اللَّهُ أَكْبَرُ" to "Allahu Akbar",
      "لَا إِلَٰهَ إِلَّا اللَّهُ" to "La ilaha illallah",
      "أَسْتَغْفِرُ اللَّهَ" to "Astaghfirullah",
    )

  val sections =
    listOf(
      strings.adhkarMorning,
      strings.adhkarEvening,
      strings.adhkarPrayer,
      strings.adhkarSleep,
      strings.tasbih,
      strings.namesOfAllah,
      strings.propheticDuas,
      strings.hadithLibrary,
      strings.worshipTracker,
    )

  Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
      Text(strings.navLife, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
      LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        itemsIndexed(sections) { idx, title ->
          FilterChip(
            selected = activeSection == idx,
            onClick = { activeSection = idx },
            label = { Text(title) },
            modifier = Modifier.testTag("life_tab_$idx"),
          )
        }
      }
    }

    when (activeSection) {
      in 0..3 -> {
        val cat = listOf("morning", "evening", "prayer", "sleep")[activeSection]
        val list = remember(cat) { AdhkarAndHadithCatalog.adhkar.filter { it.category == cat } }
        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          items(list, key = { it.id }) { item ->
            val count = adhkarCounts[item.id] ?: item.targetCount
            NurGlassCard(
              highlighted = count == 0,
              onClick = {
                if (count > 0) {
                  haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                  val next = count - 1
                  sessionVm.setDhikrRemainingCount(item.id, next)
                  if (next == 0) {
                    if (cat == "morning") sessionVm.updateTodayWorship { it.copy(morningAdhkar = true) }
                    if (cat == "evening") sessionVm.updateTodayWorship { it.copy(eveningAdhkar = true) }
                  }
                }
              },
              modifier = Modifier.testTag("dhikr_card_${item.id}"),
            ) {
              Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                NurBadgePill(text = item.reference)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                  NurBadgePill(text = "$count / ${item.targetCount}")
                  IconButton(
                    onClick = { sessionVm.setDhikrRemainingCount(item.id, item.targetCount) },
                    modifier = Modifier.size(48.dp),
                  ) {
                    Icon(Icons.Default.Refresh, contentDescription = "Reset", modifier = Modifier.size(18.dp))
                  }
                }
              }
              Spacer(Modifier.height(10.dp))
              Text(
                text = item.textArabic,
                style = MaterialTheme.typography.titleLarge.copy(fontFamily = AmiriFontFamily, lineHeight = 36.sp),
              )
              if (!isArabic) {
                Spacer(Modifier.height(6.dp))
                Text(item.translationEn, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
              }
            }
          }
        }
      }

      4 -> {
        // Electronic Haptic Tasbih
        val totalLifetime =
          maxOf((profileState as? UiState.Success)?.data?.totalTasbihCount ?: 0L, prefs.localTasbihCount)
        Column(
          modifier = Modifier.fillMaxSize().padding(16.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.SpaceBetween,
        ) {
          LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            itemsIndexed(tasbihPhrases) { idx, pair ->
              FilterChip(
                selected = selectedPhraseIdx == idx,
                onClick = { selectedPhraseIdx = idx },
                label = { Text(if (isArabic) pair.first else pair.second) },
              )
            }
          }

          Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
              text = tasbihPhrases[selectedPhraseIdx].first,
              style = MaterialTheme.typography.headlineMedium.copy(fontFamily = AmiriFontFamily),
              color = MaterialTheme.colorScheme.primary,
              textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(14.dp))
            Surface(
              modifier =
                Modifier.size(220.dp)
                  .clip(CircleShape)
                  .clickable {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    tasbihCurrent = (tasbihCurrent + 1) % tasbihTarget
                    sessionVm.incrementTasbih(1L)
                  }
                  .testTag("tasbih_tap_circle"),
              shape = CircleShape,
              color = MaterialTheme.colorScheme.primaryContainer,
              border = androidx.compose.foundation.BorderStroke(3.dp, MaterialTheme.colorScheme.primary),
              shadowElevation = 14.dp,
            ) {
              Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
              ) {
                Text(
                  text = "$tasbihCurrent",
                  style = MaterialTheme.typography.displayLarge.copy(fontFamily = MonoFontFamily, fontSize = 54.sp),
                  color = MaterialTheme.colorScheme.primary,
                  fontWeight = FontWeight.Bold,
                )
                Text(
                  text = "/ $tasbihTarget",
                  style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFontFamily),
                  color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
                Spacer(Modifier.height(6.dp))
                Icon(Icons.Default.TouchApp, contentDescription = "Tap", tint = MaterialTheme.colorScheme.primary)
              }
            }
          }

          NurGlassCard {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
              Text(
                text = if (isArabic) "إجمالي التسبيحات المحفوظة: $totalLifetime" else "Total Saved Tasbih: $totalLifetime",
                style = MaterialTheme.typography.titleSmall.copy(fontFamily = MonoFontFamily),
                color = MaterialTheme.colorScheme.primary,
              )
              OutlinedButton(onClick = { tasbihCurrent = 0 }, modifier = Modifier.testTag("tasbih_reset_btn")) {
                Text(if (isArabic) "تصفير" else "Reset")
              }
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              listOf(33, 99, 100, 1000).forEach { tgt ->
                FilterChip(
                  selected = tasbihTarget == tgt,
                  onClick = {
                    tasbihTarget = tgt
                    tasbihCurrent = 0
                  },
                  label = { Text("$tgt") },
                )
              }
            }
          }
        }
      }

      5 -> {
        // 99 Names of Allah
        val filteredNames =
          remember(namesQuery) {
            val q = namesQuery.trim().lowercase()
            if (q.isBlank()) NamesOfAllahCatalog.all99Names
            else NamesOfAllahCatalog.all99Names.filter {
              it.arabic.contains(q) ||
                it.transliteration.lowercase().contains(q) ||
                it.meaningEn.lowercase().contains(q)
            }
          }
        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          item {
            OutlinedTextField(
              value = namesQuery,
              onValueChange = { namesQuery = it },
              placeholder = { Text(if (isArabic) "ابحث في أسماء الله الحسنى..." else "Search 99 Names...") },
              leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
              singleLine = true,
              modifier = Modifier.fillMaxWidth().testTag("names_search_input"),
            )
          }
          items(filteredNames, key = { it.number }) { name ->
            NurGlassCard {
              Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                NurBadgePill(text = "#${name.number}")
                Text(
                  text = name.arabic,
                  style = MaterialTheme.typography.headlineMedium.copy(fontFamily = AmiriFontFamily),
                  color = MaterialTheme.colorScheme.primary,
                )
              }
              Spacer(Modifier.height(4.dp))
              Text("${name.transliteration} — ${name.meaningEn}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
              Spacer(Modifier.height(4.dp))
              Text(if (isArabic) name.explanationAr else name.explanationEn, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
          }
        }
      }

      6 -> {
        // Prophetic Duas
        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          items(AdhkarAndHadithCatalog.propheticDuas, key = { it.id }) { dua ->
            NurGlassCard {
              NurBadgePill(text = dua.reference)
              Spacer(Modifier.height(6.dp))
              Text(if (isArabic) dua.titleAr else dua.titleEn, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
              Spacer(Modifier.height(8.dp))
              Text(dua.arabic, style = MaterialTheme.typography.headlineMedium.copy(fontFamily = AmiriFontFamily, lineHeight = 36.sp), color = MaterialTheme.colorScheme.primary)
              if (!isArabic) {
                Spacer(Modifier.height(6.dp))
                Text(dua.translationEn, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
              }
            }
          }
        }
      }

      7 -> {
        // Hadith Library
        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          items(hadiths, key = { it.id }) { h ->
            NurGlassCard {
              Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                NurBadgePill(text = if (isArabic) h.collectionAr else h.collectionEn)
                NurBadgePill(text = h.grade)
              }
              Spacer(Modifier.height(8.dp))
              Text(h.textArabic, style = MaterialTheme.typography.titleLarge.copy(fontFamily = AmiriFontFamily, lineHeight = 34.sp))
              if (h.textEnglish.isNotBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(h.textEnglish, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
              }
              Spacer(Modifier.height(6.dp))
              Text(h.reference, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
            }
          }
        }
      }

      else -> {
        // Daily Worship Checklist synced to Firestore
        val todayKey = sessionVm.todayDateKey()
        val todayLog =
          ((worshipLogsState as? UiState.Success)?.data.orEmpty()).firstOrNull { it.dateKey == todayKey }
            ?: WorshipLog(dateKey = todayKey)

        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          item {
            NurGlassCard(highlighted = true) {
              Text("${strings.worshipTracker} • $todayKey", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
              Spacer(Modifier.height(10.dp))
              val checks =
                listOf(
                  Triple(strings.fajr, todayLog.fajr) { v: Boolean -> sessionVm.updateTodayWorship { it.copy(fajr = v) } },
                  Triple(strings.dhuhr, todayLog.dhuhr) { v: Boolean -> sessionVm.updateTodayWorship { it.copy(dhuhr = v) } },
                  Triple(strings.asr, todayLog.asr) { v: Boolean -> sessionVm.updateTodayWorship { it.copy(asr = v) } },
                  Triple(strings.maghrib, todayLog.maghrib) { v: Boolean -> sessionVm.updateTodayWorship { it.copy(maghrib = v) } },
                  Triple(strings.isha, todayLog.isha) { v: Boolean -> sessionVm.updateTodayWorship { it.copy(isha = v) } },
                  Triple(strings.adhkarMorning, todayLog.morningAdhkar) { v: Boolean -> sessionVm.updateTodayWorship { it.copy(morningAdhkar = v) } },
                  Triple(strings.adhkarEvening, todayLog.eveningAdhkar) { v: Boolean -> sessionVm.updateTodayWorship { it.copy(eveningAdhkar = v) } },
                  Triple(if (isArabic) "صيام التطوع / الفرض" else "Fasting Today", todayLog.fasting) { v: Boolean -> sessionVm.updateTodayWorship { it.copy(fasting = v) } },
                )
              checks.forEach { (lbl, checked, onChange) ->
                Row(
                  modifier =
                    Modifier.fillMaxWidth()
                      .clickable { onChange(!checked) }
                      .padding(vertical = 4.dp),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Text(lbl, style = MaterialTheme.typography.titleMedium)
                  Checkbox(checked = checked, onCheckedChange = onChange)
                }
              }
            }
          }
        }
      }
    }
  }
}

@Composable
fun StatsScreen(
  sessionVm: SessionViewModel,
  onBack: () -> Unit,
) {
  val strings = nurStrings()
  val isArabic = LocalAppLanguage.current == "ar"
  val profileState by sessionVm.profileState.collectAsStateWithLifecycle()
  val worshipLogsState by sessionVm.worshipLogsState.collectAsStateWithLifecycle()
  val bookmarksState by sessionVm.bookmarksState.collectAsStateWithLifecycle()

  val profile = (profileState as? UiState.Success)?.data
  val logs = (worshipLogsState as? UiState.Success)?.data.orEmpty()
  val bookmarksCount = (bookmarksState as? UiState.Success)?.data?.size ?: 0
  val currentPage = (profile?.khatmahPage ?: 1L).toInt()
  val totalPages = profile?.quranPagesRead ?: 0L
  val totalTasbih = profile?.totalTasbihCount ?: 0L

  Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
    NurSubTopBar(title = strings.stats, onBack = onBack)

    LazyColumn(
      contentPadding = PaddingValues(16.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      item {
        NurGlassCard(highlighted = true) {
          Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            val pct = (currentPage / 604f).coerceIn(0f, 1f)
            val primaryColor = MaterialTheme.colorScheme.primary
            val trackColor = MaterialTheme.colorScheme.outlineVariant
            Box(modifier = Modifier.size(92.dp), contentAlignment = Alignment.Center) {
              Canvas(modifier = Modifier.fillMaxSize()) {
                drawArc(trackColor, startAngle = 0f, sweepAngle = 360f, useCenter = false, style = Stroke(width = 12f))
                drawArc(primaryColor, startAngle = -90f, sweepAngle = 360f * pct, useCenter = false, style = Stroke(width = 12f, cap = StrokeCap.Round))
              }
              Text("${(pct * 100).toInt()}%", style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFontFamily), fontWeight = FontWeight.Bold)
            }
            Column {
              Text(strings.khatmahProgress, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
              Text("$currentPage / 604 ${strings.pagesRead}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
              Text(
                text = if (isArabic) "إجمالي الصفحات: $totalPages • التسبيح: $totalTasbih" else "Total pages: $totalPages • Tasbih: $totalTasbih",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      }

      // 7-day Worship Bar Chart
      item {
        NurGlassCard {
          Text(if (isArabic) "أداء الصلوات والأذكار (آخر ٧ أيام)" else "7-Day Worship Completion", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
          Spacer(Modifier.height(12.dp))
          val recent = logs.take(7).reversed()
          val primary = MaterialTheme.colorScheme.primary
          val secondary = MaterialTheme.colorScheme.secondary
          if (recent.isEmpty()) {
            Text(
              text = if (isArabic) "ابدأ بتسجيل عباداتك اليومية لعرض الرسم البياني." else "Start logging daily worship in the Worship tab to see your chart.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          } else {
            Canvas(modifier = Modifier.fillMaxWidth().height(140.dp)) {
              val barWidth = (size.width / recent.size.coerceAtLeast(1)) * 0.55f
              val gap = (size.width / recent.size.coerceAtLeast(1))
              recent.forEachIndexed { idx, log ->
                val done = listOf(log.fajr, log.dhuhr, log.asr, log.maghrib, log.isha, log.morningAdhkar, log.eveningAdhkar).count { it }
                val ratio = done / 7f
                val barH = size.height * ratio.coerceAtLeast(0.08f)
                val x = idx * gap + (gap - barWidth) / 2f
                drawRect(
                  color = if (done >= 5) secondary else primary,
                  topLeft = Offset(x, size.height - barH),
                  size = Size(barWidth, barH),
                )
              }
            }
          }
        }
      }

      item {
        NurSectionHeader(title = if (isArabic) "الإنجازات والأوسمة" else "Achievements")
      }

      val badges =
        listOf(
          Triple(if (isArabic) "قارئ النور" else "Quran Reader", totalPages >= 1, if (isArabic) "قرأت صفحة أو أكثر" else "Read at least 1 Quran page"),
          Triple(if (isArabic) "ذاكر الله" else "Dhikr Companion", totalTasbih >= 33, if (isArabic) "أتممت ٣٣ تسبيحة" else "Completed 33 Tasbih repetitions"),
          Triple(if (isArabic) "حافظ العلامات" else "Verse Collector", bookmarksCount >= 1, if (isArabic) "حفظت علامة مرجعية" else "Saved a Quran bookmark"),
          Triple(if (isArabic) "مواظب الصلوات" else "Salah Guardian", logs.isNotEmpty(), if (isArabic) "سجلت متابعة يومية" else "Logged daily Salah"),
        )
      items(badges) { (title, unlocked, desc) ->
        NurGlassCard(highlighted = unlocked) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(
              Icons.Default.EmojiEvents,
              contentDescription = null,
              tint = if (unlocked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
              modifier = Modifier.size(32.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
              Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
              Text(desc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            NurBadgePill(text = if (unlocked) (if (isArabic) "مكتمل" else "Unlocked") else (if (isArabic) "قيد التقدم" else "Locked"))
          }
        }
      }
    }
  }
}
