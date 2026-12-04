package com.example.ui.screens

import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.DownloadDone
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.UiState
import com.example.data.model.SurahSummary
import com.example.ui.components.NurBadgePill
import com.example.ui.components.NurErrorCard
import com.example.ui.components.NurGlassCard
import com.example.ui.components.NurLoadingView
import com.example.ui.components.NurSubTopBar
import com.example.ui.theme.AmiriFontFamily
import com.example.ui.theme.LocalAppLanguage
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.nurStrings
import com.example.ui.viewmodel.QuranViewModel
import com.example.ui.viewmodel.SessionViewModel
import java.util.Locale

@Composable
fun QuranHomeScreen(
  quranVm: QuranViewModel,
  sessionVm: SessionViewModel,
  onOpenSurah: (Int, Int) -> Unit,
  onOpenReciters: () -> Unit,
  onOpenPlayer: () -> Unit,
) {
  val strings = nurStrings()
  val isArabic = LocalAppLanguage.current == "ar"
  val surahs by quranVm.surahsState.collectAsStateWithLifecycle()
  val searchResults by quranVm.searchResults.collectAsStateWithLifecycle()
  val bookmarksState by sessionVm.bookmarksState.collectAsStateWithLifecycle()
  val profileState by sessionVm.profileState.collectAsStateWithLifecycle()
  val currentSurah by quranVm.currentSurahNumber.collectAsStateWithLifecycle()

  var selectedTab by remember { mutableIntStateOf(0) }
  var searchQuery by remember { mutableStateOf("") }
  var pageInput by remember { mutableStateOf("") }

  val voiceLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
      if (result.resultCode == Activity.RESULT_OK) {
        val spoken =
          result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
        if (!spoken.isNullOrBlank()) {
          searchQuery = spoken
          quranVm.searchQuran(spoken)
        }
      }
    }

  val bookmarks = (bookmarksState as? UiState.Success)?.data.orEmpty()
  val profile = (profileState as? UiState.Success)?.data

  Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(strings.navQuran, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedButton(onClick = onOpenReciters, modifier = Modifier.testTag("quran_reciters_btn")) {
            Icon(Icons.Default.Headphones, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(strings.reciters)
          }
          OutlinedButton(onClick = onOpenPlayer, modifier = Modifier.testTag("quran_open_player_btn")) {
            Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
          }
        }
      }

      // Khatmah quick resume card
      NurGlassCard(
        highlighted = true,
        onClick = { onOpenSurah(currentSurah, 1) },
        modifier = Modifier.testTag("quran_khatmah_banner"),
      ) {
        val page = (profile?.khatmahPage ?: 1L).toInt()
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(strings.khatmahProgress, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            Text(
              text =
                if (isArabic) "متابعة القراءة • الصفحة $page من ٦٠٤"
                else "Continue Reading • Page $page of 604",
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.SemiBold,
            )
          }
          Icon(Icons.Default.MenuBook, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(28.dp))
        }
      }

      // Search & Voice Search Bar
      OutlinedTextField(
        value = searchQuery,
        onValueChange = {
          searchQuery = it
          quranVm.searchQuran(it)
        },
        placeholder = { Text(strings.searchQuranHint) },
        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
        trailingIcon = {
          IconButton(
            onClick = {
              val intent =
                Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                  putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                  putExtra(RecognizerIntent.EXTRA_LANGUAGE, if (isArabic) "ar-SA" else "en-US")
                  putExtra(RecognizerIntent.EXTRA_PROMPT, strings.voiceSearch)
                }
              runCatching { voiceLauncher.launch(intent) }
                .onFailure {
                  sessionVm.showBanner(
                    if (isArabic) "البحث الصوتي غير متاح على هذا الجهاز"
                    else "Voice search is unavailable on this device"
                  )
                }
            },
            modifier = Modifier.testTag("quran_voice_search_btn"),
          ) {
            Icon(Icons.Default.Mic, contentDescription = strings.voiceSearch, tint = MaterialTheme.colorScheme.primary)
          }
        },
        singleLine = true,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth().testTag("quran_search_input"),
      )
    }

    if (searchQuery.isNotBlank()) {
      when (val sr = searchResults) {
        UiState.Loading -> NurLoadingView()
        is UiState.Error -> NurErrorCard(sr.message, onRetry = { quranVm.searchQuran(searchQuery) }, modifier = Modifier.padding(16.dp))
        is UiState.Success -> {
          if (sr.data.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
              Text(
                text = if (isArabic) "لا توجد نتائج مطابقة للبحث" else "No matching verses found",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          } else {
            LazyColumn(
              contentPadding = PaddingValues(16.dp),
              verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              items(sr.data, key = { "${it.surahNumber}_${it.numberInSurah}_${it.globalNumber}" }) { ayah ->
                NurGlassCard(
                  onClick = { onOpenSurah(ayah.surahNumber, ayah.numberInSurah) },
                  modifier = Modifier.testTag("quran_search_result_${ayah.globalNumber}"),
                ) {
                  Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    NurBadgePill(text = "${ayah.tafsirArabic} • ${ayah.numberInSurah}")
                    Text("${ayah.surahNumber}:${ayah.numberInSurah}", style = MaterialTheme.typography.labelMedium, fontFamily = MonoFontFamily)
                  }
                  Spacer(Modifier.height(8.dp))
                  Text(
                    text = ayah.arabicUthmani,
                    style = MaterialTheme.typography.titleLarge.copy(fontFamily = AmiriFontFamily, lineHeight = 34.sp),
                  )
                }
              }
            }
          }
        }
      }
      return
    }

    val tabs =
      listOf(
        strings.surahs,
        strings.juz,
        if (isArabic) "الصفحات" else "Pages",
        strings.bookmarks,
      )
    TabRow(selectedTabIndex = selectedTab, containerColor = MaterialTheme.colorScheme.background) {
      tabs.forEachIndexed { idx, label ->
        Tab(
          selected = selectedTab == idx,
          onClick = { selectedTab = idx },
          text = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
          modifier = Modifier.testTag("quran_tab_$idx"),
        )
      }
    }

    when (selectedTab) {
      0 -> {
        if (surahs.isEmpty()) {
          NurLoadingView()
        } else {
          LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            items(surahs, key = { it.number }) { surah ->
              SurahListRow(
                surah = surah,
                isArabic = isArabic,
                onClick = { onOpenSurah(surah.number, 1) },
              )
            }
          }
        }
      }

      1 -> {
        LazyVerticalGrid(
          columns = GridCells.Adaptive(106.dp),
          contentPadding = PaddingValues(16.dp),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          items(30) { idx ->
            val juzNum = idx + 1
            NurGlassCard(
              onClick = {
                quranVm.openJuz(juzNum) { surah, ayah ->
                  onOpenSurah(surah, ayah)
                }
              },
              modifier = Modifier.testTag("juz_card_$juzNum"),
            ) {
              Text(
                text = if (isArabic) "الجزء $juzNum" else "Juz $juzNum",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
              )
            }
          }
        }
      }

      2 -> {
        Column(
          modifier = Modifier.fillMaxSize().padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
          NurGlassCard {
            Text(
              text = if (isArabic) "الانتقال إلى صفحة المصحف (١ - ٦٠٤)" else "Jump to Mushaf Page (1 - 604)",
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
              OutlinedTextField(
                value = pageInput,
                onValueChange = { if (it.length <= 3) pageInput = it.filter(Char::isDigit) },
                placeholder = { Text("1..604") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.weight(1f).testTag("mushaf_page_input"),
              )
              Button(
                onClick = {
                  val p = pageInput.toIntOrNull()?.coerceIn(1, 604) ?: 1
                  quranVm.openMushafPage(p) { surah, ayah ->
                    onOpenSurah(surah, ayah)
                  }
                },
                modifier = Modifier.height(54.dp).testTag("mushaf_page_go_btn"),
              ) {
                Text(if (isArabic) "فتح" else "Open")
              }
            }
          }
        }
      }

      else -> {
        if (bookmarks.isEmpty()) {
          Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            Text(
              text = if (isArabic) "لا توجد علامات مرجعية محفوظة بعد" else "No saved bookmarks yet",
              style = MaterialTheme.typography.bodyLarge,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        } else {
          LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            items(bookmarks, key = { it.id }) { bm ->
              NurGlassCard(
                onClick = { onOpenSurah(bm.surahNumber.toInt(), bm.ayahNumber.toInt()) },
                modifier = Modifier.testTag("bookmark_card_${bm.id}"),
              ) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  NurBadgePill(text = "${bm.surahName} • ${bm.ayahNumber}")
                  IconButton(
                    onClick = { sessionVm.deleteBookmark(bm.id) },
                    modifier = Modifier.testTag("delete_bookmark_${bm.id}"),
                  ) {
                    Icon(Icons.Default.Delete, contentDescription = "Delete", tint = MaterialTheme.colorScheme.error)
                  }
                }
                Spacer(Modifier.height(6.dp))
                Text(
                  text = bm.ayahText,
                  style = MaterialTheme.typography.titleMedium.copy(fontFamily = AmiriFontFamily, lineHeight = 32.sp),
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
private fun SurahListRow(surah: SurahSummary, isArabic: Boolean, onClick: () -> Unit) {
  NurGlassCard(onClick = onClick, modifier = Modifier.testTag("surah_card_${surah.number}")) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
      Box(
        modifier =
          Modifier.size(44.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primaryContainer),
        contentAlignment = Alignment.Center,
      ) {
        Text(
          text = "${surah.number}",
          style = MaterialTheme.typography.titleSmall.copy(fontFamily = MonoFontFamily),
          color = MaterialTheme.colorScheme.primary,
          fontWeight = FontWeight.Bold,
        )
      }
      Spacer(Modifier.width(12.dp))
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = if (isArabic) surah.nameArabic else "${surah.nameEnglish} (${surah.englishTranslation})",
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold,
        )
        Text(
          text =
            if (isArabic) "${if (surah.revelationType.equals("Meccan", true)) "مكية" else "مدنية"} • ${surah.ayahCount} آية • ص ${surah.startPage}"
            else "${surah.revelationType} • ${surah.ayahCount} Ayat • p.${surah.startPage}",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      if (!isArabic) {
        Text(
          text = surah.nameArabic,
          style = MaterialTheme.typography.titleLarge.copy(fontFamily = AmiriFontFamily),
          color = MaterialTheme.colorScheme.primary,
        )
      }
    }
  }
}

@Composable
fun QuranReaderScreen(
  quranVm: QuranViewModel,
  sessionVm: SessionViewModel,
  surahNumber: Int,
  targetAyah: Int = 1,
  onBack: () -> Unit,
  onOpenPlayer: () -> Unit,
) {
  val strings = nurStrings()
  val isArabic = LocalAppLanguage.current == "ar"
  val prefs by sessionVm.localPrefs.collectAsStateWithLifecycle()
  val surahs by quranVm.surahsState.collectAsStateWithLifecycle()
  val readerState by quranVm.readerState.collectAsStateWithLifecycle()
  val bookmarksState by sessionVm.bookmarksState.collectAsStateWithLifecycle()
  val currentSurahNum by quranVm.currentSurahNumber.collectAsStateWithLifecycle()
  val targetAyahState by quranVm.targetAyahNumber.collectAsStateWithLifecycle()
  val audioState by quranVm.audioState.collectAsStateWithLifecycle()

  val activeSurahNum = if (surahNumber in 1..114) surahNumber else currentSurahNum
  val effectiveTargetAyah = if (targetAyah > 1) targetAyah else targetAyahState
  val surahMeta = surahs.firstOrNull { it.number == activeSurahNum }
  val surahTitle =
    if (isArabic) surahMeta?.nameArabic ?: "سورة $activeSurahNum"
    else surahMeta?.nameEnglish ?: "Surah $activeSurahNum"

  val tafsirLabel =
    when (prefs.preferredTafsirEdition) {
      "ar.jalalayn" -> if (isArabic) "تفسير الجلالين" else "Tafsir Al-Jalalayn"
      else -> strings.tafsir
    }

  var showTafsir by remember { mutableStateOf(true) }
  var showTranslation by remember { mutableStateOf(!isArabic) }
  var showFontPanel by remember { mutableStateOf(false) }
  var autoFollowRecitation by remember { mutableStateOf(true) }
  var hifzStart by remember { mutableStateOf<Int?>(null) }
  var hifzEnd by remember { mutableStateOf<Int?>(null) }
  val listState = rememberLazyListState()

  LaunchedEffect(activeSurahNum) {
    hifzStart = null
    hifzEnd = null
    quranVm.setHifzLoop(null, null)
  }

  LaunchedEffect(readerState, effectiveTargetAyah, activeSurahNum) {
    val ayahs = (readerState as? UiState.Success)?.data ?: return@LaunchedEffect
    if (effectiveTargetAyah > 1 && ayahs.firstOrNull()?.surahNumber == activeSurahNum) {
      val idx = ayahs.indexOfFirst { it.numberInSurah == effectiveTargetAyah }
      if (idx >= 0) {
        val headerCount = (if (activeSurahNum != 9) 1 else 0) + (if (hifzStart != null) 1 else 0)
        listState.animateScrollToItem(headerCount + idx)
      }
    }
  }

  LaunchedEffect(audioState.ayahNumber, audioState.surahNumber, audioState.isPlaying, autoFollowRecitation, readerState) {
    if (!autoFollowRecitation || !audioState.hasActiveMedia || audioState.surahNumber != activeSurahNum) return@LaunchedEffect
    val ayahs = (readerState as? UiState.Success)?.data ?: return@LaunchedEffect
    val idx = ayahs.indexOfFirst { it.numberInSurah == audioState.ayahNumber }
    if (idx >= 0) {
      val headerCount = (if (activeSurahNum != 9) 1 else 0) + (if (hifzStart != null) 1 else 0)
      listState.animateScrollToItem(headerCount + idx)
    }
  }

  val bookmarkedKeys =
    ((bookmarksState as? UiState.Success)?.data.orEmpty())
      .map { "${it.surahNumber}_${it.ayahNumber}" }
      .toSet()

  Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
    NurSubTopBar(
      title = surahTitle,
      onBack = onBack,
      actions = {
        IconButton(onClick = { showFontPanel = !showFontPanel }, modifier = Modifier.testTag("reader_font_btn")) {
          Text("Aa", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
        }
        IconButton(onClick = { quranVm.playFromAyah(0) }, modifier = Modifier.testTag("reader_play_all_btn")) {
          Icon(Icons.Default.PlayArrow, contentDescription = strings.playFromHere, tint = MaterialTheme.colorScheme.primary)
        }
      },
    )

    if (audioState.hasActiveMedia && audioState.surahNumber == activeSurahNum) {
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        NurBadgePill(
          text =
            if (isArabic) "يتلو الآن: الآية ${audioState.ayahNumber}"
            else "Reciting Ayah ${audioState.ayahNumber}",
        )
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
          FilterChip(
            selected = autoFollowRecitation,
            onClick = { autoFollowRecitation = !autoFollowRecitation },
            label = { Text(if (isArabic) "مزامنة الآية" else "Sync Ayah") },
            modifier = Modifier.testTag("reader_autofollow_chip"),
          )
          OutlinedButton(onClick = onOpenPlayer) {
            Text(if (isArabic) "المشغل" else "Player")
          }
        }
      }
    }

    if (showFontPanel) {
      NurGlassCard(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
        Text(
          text = "${strings.fontSizeLabel}: ${prefs.quranFontSizeSp.toInt()} sp",
          style = MaterialTheme.typography.labelLarge,
        )
        Slider(
          value = prefs.quranFontSizeSp,
          onValueChange = { sessionVm.setQuranFontSize(it) },
          valueRange = 18f..40f,
          modifier = Modifier.testTag("reader_font_slider"),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          FilterChip(
            selected = showTafsir,
            onClick = { showTafsir = !showTafsir },
            label = { Text(tafsirLabel) },
          )
          FilterChip(
            selected = showTranslation,
            onClick = { showTranslation = !showTranslation },
            label = { Text(strings.translation) },
          )
        }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          val tafsirs = listOf("ar.muyassar" to "الميسر", "ar.jalalayn" to "الجلالين")
          items(tafsirs) { (ed, lbl) ->
            FilterChip(
              selected = prefs.preferredTafsirEdition == ed,
              onClick = { quranVm.changeTafsirEdition(ed) },
              label = { Text(lbl) },
            )
          }
          val translations = listOf("en.sahih" to "Sahih Int.", "en.asad" to "M. Asad")
          items(translations) { (ed, lbl) ->
            FilterChip(
              selected = prefs.preferredTranslationEdition == ed,
              onClick = { quranVm.changeTranslationEdition(ed) },
              label = { Text(lbl) },
            )
          }
        }
      }
    }

    when (val rs = readerState) {
      UiState.Loading -> NurLoadingView()
      is UiState.Error ->
        NurErrorCard(
          message = rs.message,
          onRetry = { quranVm.loadSurah(activeSurahNum, targetAyah = effectiveTargetAyah, forceRefresh = true) },
          modifier = Modifier.padding(16.dp),
        )
      is UiState.Success -> {
        val ayahs = rs.data
        LazyColumn(
          state = listState,
          contentPadding = PaddingValues(16.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          // Bismillah Banner except Surah 9
          if (activeSurahNum != 9) {
            item {
              NurGlassCard(highlighted = true) {
                Text(
                  text = "بِسْمِ اللَّهِ الرَّحْمَٰنِ الرَّحِيمِ",
                  style = MaterialTheme.typography.headlineMedium.copy(fontFamily = AmiriFontFamily),
                  color = MaterialTheme.colorScheme.primary,
                  textAlign = TextAlign.Center,
                  modifier = Modifier.fillMaxWidth(),
                )
              }
            }
          }

          if (hifzStart != null) {
            item {
              NurGlassCard(highlighted = true) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Column(modifier = Modifier.weight(1f)) {
                    Text(
                      text =
                        if (isArabic) "تكرار الحفظ: الآية ${hifzStart ?: 1} ← ${hifzEnd ?: hifzStart}"
                        else "Hifz Loop: Ayah ${hifzStart ?: 1} -> ${hifzEnd ?: hifzStart}",
                      style = MaterialTheme.typography.labelLarge,
                      color = MaterialTheme.colorScheme.secondary,
                    )
                    Text(
                      text =
                        if (isArabic) "اضغط على أي آية تالية لتحديد نهاية المقطع"
                        else "Tap another Ayah's repeat icon to expand range",
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                  Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Button(
                      onClick = {
                        val s = hifzStart ?: 1
                        val e = hifzEnd ?: s
                        quranVm.setHifzLoop(s, e)
                        quranVm.playFromAyah((s - 1).coerceAtLeast(0))
                        onOpenPlayer()
                      },
                    ) {
                      Icon(Icons.Default.PlayArrow, contentDescription = strings.playFromHere, modifier = Modifier.size(18.dp))
                    }
                    OutlinedButton(onClick = {
                      hifzStart = null
                      hifzEnd = null
                      quranVm.setHifzLoop(null, null)
                    }) {
                      Text(strings.cancel)
                    }
                  }
                }
              }
            }
          }

          itemsIndexed(ayahs, key = { _, a -> a.globalNumber }) { index, ayah ->
            val isPlayingThis = audioState.hasActiveMedia && audioState.surahNumber == activeSurahNum && audioState.ayahNumber == ayah.numberInSurah
            val isBookmarked = "${ayah.surahNumber}_${ayah.numberInSurah}" in bookmarkedKeys
            NurGlassCard(
              highlighted = isPlayingThis || (effectiveTargetAyah > 1 && ayah.numberInSurah == effectiveTargetAyah),
              modifier = Modifier.testTag("ayah_card_${ayah.numberInSurah}"),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                NurBadgePill(text = "${ayah.surahNumber}:${ayah.numberInSurah} • ص ${ayah.page}")
                Row {
                  IconButton(
                    onClick = {
                      if (hifzStart == null) {
                        hifzStart = ayah.numberInSurah
                        hifzEnd = ayah.numberInSurah
                        quranVm.setHifzLoop(ayah.numberInSurah, ayah.numberInSurah)
                      } else {
                        val start = minOf(hifzStart!!, ayah.numberInSurah)
                        val end = maxOf(hifzStart!!, ayah.numberInSurah)
                        hifzStart = start
                        hifzEnd = end
                        quranVm.setHifzLoop(start, end)
                        quranVm.playFromAyah((start - 1).coerceAtLeast(0))
                      }
                    },
                    modifier = Modifier.testTag("ayah_hifz_btn_${ayah.numberInSurah}"),
                  ) {
                    Icon(Icons.Default.Repeat, contentDescription = strings.repeatAyah, tint = MaterialTheme.colorScheme.secondary)
                  }
                  IconButton(
                    onClick = {
                      sessionVm.saveBookmark(
                        surahNumber = ayah.surahNumber,
                        ayahNumber = ayah.numberInSurah,
                        surahName = surahTitle,
                        ayahText = ayah.arabicUthmani,
                      )
                    },
                    modifier = Modifier.testTag("ayah_bookmark_btn_${ayah.numberInSurah}"),
                  ) {
                    Icon(
                      imageVector = if (isBookmarked) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                      contentDescription = strings.bookmarks,
                      tint = MaterialTheme.colorScheme.primary,
                    )
                  }
                  IconButton(
                    onClick = {
                      quranVm.playFromAyah(index)
                      onOpenPlayer()
                    },
                    modifier = Modifier.testTag("ayah_play_btn_${ayah.numberInSurah}"),
                  ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = strings.playFromHere, tint = MaterialTheme.colorScheme.primary)
                  }
                }
              }
              Spacer(Modifier.height(10.dp))
              Text(
                text = "${ayah.arabicUthmani} ﴿${ayah.numberInSurah}﴾",
                style =
                  MaterialTheme.typography.headlineMedium.copy(
                    fontFamily = AmiriFontFamily,
                    fontSize = prefs.quranFontSizeSp.sp,
                    lineHeight = (prefs.quranFontSizeSp * 1.65f).sp,
                  ),
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.fillMaxWidth(),
              )
              if (showTafsir && ayah.tafsirArabic.isNotBlank()) {
                Spacer(Modifier.height(10.dp))
                Text(
                  text = "$tafsirLabel: ${ayah.tafsirArabic}",
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              if (showTranslation && ayah.translationEnglish.isNotBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(
                  text = ayah.translationEnglish,
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.secondary,
                )
              }
            }
          }

          item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
              Button(
                onClick = {
                  val p = ayahs.lastOrNull()?.page ?: 1
                  sessionVm.updateKhatmahProgress(page = p, pagesReadDelta = 1L)
                  if (activeSurahNum < 114) {
                    quranVm.loadSurah(activeSurahNum + 1)
                  }
                },
                modifier = Modifier.fillMaxWidth().height(52.dp).testTag("reader_complete_surah_btn"),
              ) {
                Icon(Icons.Default.CheckCircle, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(if (isArabic) "إتمام السورة وتحديث الختمة" else "Complete Surah & Update Khatmah")
              }
              Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (activeSurahNum > 1) {
                  OutlinedButton(
                    onClick = { quranVm.loadSurah(activeSurahNum - 1) },
                    modifier = Modifier.weight(1f).height(48.dp),
                  ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (isArabic) "السورة السابقة" else "Previous Surah", maxLines = 1, overflow = TextOverflow.Ellipsis)
                  }
                }
                if (activeSurahNum < 114) {
                  OutlinedButton(
                    onClick = { quranVm.loadSurah(activeSurahNum + 1) },
                    modifier = Modifier.weight(1f).height(48.dp),
                  ) {
                    Text(if (isArabic) "السورة التالية" else "Next Surah", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Spacer(Modifier.width(6.dp))
                    Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp))
                  }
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
fun RecitersScreen(
  quranVm: QuranViewModel,
  sessionVm: SessionViewModel,
  onBack: () -> Unit,
  onOpenPlayer: () -> Unit,
) {
  val strings = nurStrings()
  val isArabic = LocalAppLanguage.current == "ar"
  val reciters by quranVm.reciters.collectAsStateWithLifecycle()
  val surahs by quranVm.surahsState.collectAsStateWithLifecycle()
  val downloads by quranVm.downloadsState.collectAsStateWithLifecycle()
  val downloadProgress by quranVm.downloadProgress.collectAsStateWithLifecycle()
  val prefs by sessionVm.localPrefs.collectAsStateWithLifecycle()
  val currentSurahNum by quranVm.currentSurahNumber.collectAsStateWithLifecycle()
  val audioState by quranVm.audioState.collectAsStateWithLifecycle()

  val targetSurah =
    surahs.firstOrNull { it.number == currentSurahNum }
      ?: SurahSummary(1, "سورة الفاتحة", "Al-Fatiha", "The Opening", "Meccan", 7, 1)
  val downloadedKeys = downloads.map { it.key }.toSet()

  Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
    NurSubTopBar(title = strings.reciters, onBack = onBack)

    LazyColumn(
      contentPadding = PaddingValues(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      item {
        NurGlassCard(highlighted = true) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            IconButton(
              onClick = { if (targetSurah.number > 1) quranVm.loadSurah(targetSurah.number - 1) },
              enabled = targetSurah.number > 1,
              modifier = Modifier.testTag("reciter_prev_surah_btn"),
            ) {
              Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
            }
            Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
              Text(
                text =
                  if (isArabic) "السورة المختارة للتلاوة والتحميل"
                  else "Target Surah for Recitation",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              Text(
                text = "${targetSurah.number}. ${if (isArabic) targetSurah.nameArabic else targetSurah.nameEnglish}",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                textAlign = TextAlign.Center,
              )
            }
            IconButton(
              onClick = { if (targetSurah.number < 114) quranVm.loadSurah(targetSurah.number + 1) },
              enabled = targetSurah.number < 114,
              modifier = Modifier.testTag("reciter_next_surah_btn"),
            ) {
              Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null)
            }
          }
        }
      }

      items(reciters, key = { it.id }) { reciter ->
        val isSelected = prefs.preferredReciterId == reciter.id
        val isActiveStream =
          audioState.hasActiveMedia &&
            audioState.reciterId == reciter.id &&
            audioState.surahNumber == targetSurah.number &&
            (audioState.isPlaying || audioState.isBuffering)
        val dlKey = "${reciter.id}_${targetSurah.number}"
        val isDownloaded = dlKey in downloadedKeys
        val activeProgress = downloadProgress[dlKey]

        NurGlassCard(
          highlighted = isSelected || isActiveStream,
          modifier = Modifier.testTag("reciter_card_${reciter.id}"),
        ) {
          Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = if (isArabic) reciter.nameArabic else reciter.nameEnglish,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
              )
              Text(
                text = "${reciter.style} • ${reciter.bitrate} kbps",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            IconButton(
              onClick = {
                sessionVm.setPreferredReciter(reciter.id)
                quranVm.playFullSurah(targetSurah, reciter)
                onOpenPlayer()
              },
              modifier = Modifier.testTag("reciter_play_${reciter.id}"),
            ) {
              Icon(
                imageVector = if (isActiveStream && audioState.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                contentDescription = strings.playFromHere,
                tint = MaterialTheme.colorScheme.primary,
              )
            }
            if (activeProgress != null) {
              CircularProgressIndicator(progress = { activeProgress }, modifier = Modifier.size(28.dp), strokeWidth = 3.dp)
            } else if (isDownloaded) {
              IconButton(onClick = { quranVm.deleteDownload(dlKey) }, modifier = Modifier.testTag("reciter_delete_${reciter.id}")) {
                Icon(Icons.Default.DownloadDone, contentDescription = strings.downloadedOffline, tint = MaterialTheme.colorScheme.secondary)
              }
            } else {
              IconButton(
                onClick = {
                  quranVm.downloadSurah(reciter, targetSurah) { res ->
                    res.fold(
                      onSuccess = {
                        sessionVm.showBanner(
                          if (isArabic) "تم تحميل ${targetSurah.nameArabic} للاستماع دون إنترنت"
                          else "Downloaded ${targetSurah.nameEnglish} for offline playback"
                        )
                      },
                      onFailure = {
                        sessionVm.showBanner(
                          if (isArabic) "التحميل الكامل غير متاح لهذا القارئ أو تحقق من الإنترنت"
                          else "Full-Surah download unavailable for this reciter; check connection"
                        )
                      },
                    )
                  }
                },
                modifier = Modifier.testTag("reciter_download_${reciter.id}"),
              ) {
                Icon(Icons.Default.Download, contentDescription = strings.downloadSurah, tint = MaterialTheme.colorScheme.onSurface)
              }
            }
          }
          if (!isSelected) {
            Spacer(Modifier.height(6.dp))
            OutlinedButton(
              onClick = { sessionVm.setPreferredReciter(reciter.id) },
              modifier = Modifier.testTag("reciter_select_${reciter.id}"),
            ) {
              Text(if (isArabic) "اعتماد القارئ الافتراضي" else "Set Default Reciter")
            }
          }
        }
      }

      if (downloads.isNotEmpty()) {
        item {
          Spacer(Modifier.height(8.dp))
          Text(
            text = strings.downloadedOffline,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
          )
        }
        items(downloads, key = { it.key }) { dl ->
          NurGlassCard {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
              Column(modifier = Modifier.weight(1f)) {
                Text("${dl.surahName} • ${dl.reciterName}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text("${dl.fileSizeBytes / 1024} KB", style = MaterialTheme.typography.bodySmall, fontFamily = MonoFontFamily)
              }
              IconButton(onClick = { quranVm.deleteDownload(dl.key) }) {
                Icon(Icons.Default.Delete, contentDescription = strings.deleteDownload, tint = MaterialTheme.colorScheme.error)
              }
            }
          }
        }
      }
    }
  }
}

@Composable
fun AudioPlayerScreen(
  quranVm: QuranViewModel,
  sessionVm: SessionViewModel,
  onBack: () -> Unit,
  onOpenAudioPerfSettings: () -> Unit = {},
) {
  val strings = nurStrings()
  val isArabic = LocalAppLanguage.current == "ar"
  val audioState by quranVm.audioState.collectAsStateWithLifecycle()
  val prefs by sessionVm.localPrefs.collectAsStateWithLifecycle()
  var showControlCenter by remember { mutableStateOf(true) }

  fun formatMs(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val m = totalSec / 60L
    val s = totalSec % 60L
    return String.format(Locale.US, "%02d:%02d", m, s)
  }

  Column(
    modifier =
      Modifier.fillMaxSize()
        .background(
          Brush.verticalGradient(
            listOf(MaterialTheme.colorScheme.surface, MaterialTheme.colorScheme.background)
          )
        )
  ) {
    NurSubTopBar(
      title = if (isArabic) "مشغل التلاوة الاحترافي" else "Quran Audio Player",
      onBack = onBack,
      actions = {
        FilterChip(
          selected = showControlCenter,
          onClick = { showControlCenter = !showControlCenter },
          label = { Text(if (isArabic) "لوحة الصوت" else "Audio EQ") },
          modifier = Modifier.testTag("player_toggle_acc_btn"),
        )
      },
    )

    LazyColumn(
      modifier = Modifier.fillMaxSize(),
      contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      // Emblem artwork disc
      item {
        Surface(
          modifier = Modifier.size(196.dp),
          shape = CircleShape,
          color = MaterialTheme.colorScheme.primaryContainer,
          border = BorderStroke(2.dp, MaterialTheme.colorScheme.primary),
          shadowElevation = 16.dp,
        ) {
          Column(
            modifier = Modifier.fillMaxSize().padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
          ) {
            Text(
              text = audioState.surahName.ifBlank { if (isArabic) "القرآن الكريم" else "Holy Quran" },
              style = MaterialTheme.typography.headlineMedium.copy(fontFamily = AmiriFontFamily),
              color = MaterialTheme.colorScheme.primary,
              textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(6.dp))
            Text(
              text =
                if (audioState.totalAyahsInQueue > 1) {
                  if (isArabic) "الآية ${audioState.ayahNumber} من ${audioState.totalAyahsInQueue}"
                  else "Ayah ${audioState.ayahNumber} of ${audioState.totalAyahsInQueue}"
                } else {
                  audioState.reciterName
                },
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onPrimaryContainer,
              textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(8.dp))
            NurBadgePill(text = audioState.activeBitrateLabel)
            if (audioState.isOfflinePlayback) {
              Spacer(Modifier.height(6.dp))
              NurBadgePill(text = strings.downloadedOffline)
            } else if (audioState.hifzStartAyah != null && audioState.hifzEndAyah != null) {
              Spacer(Modifier.height(6.dp))
              NurBadgePill(text = "${audioState.hifzStartAyah} → ${audioState.hifzEndAyah}")
            } else if (audioState.repeatCountPerAyah != 1) {
              Spacer(Modifier.height(6.dp))
              val repTarget = if (audioState.repeatCountPerAyah == 0) "∞" else audioState.repeatCountPerAyah.toString()
              NurBadgePill(text = "${audioState.currentRepeatIteration} / $repTarget")
            }
          }
        }
      }

      audioState.errorMessage?.let { err ->
        item {
          val displayErr =
            if (isArabic) "تعذر تشغيل التلاوة حالياً، يرجى التحقق من الاتصال بالإنترنت ثم إعادة المحاولة."
            else err
          NurErrorCard(
            message = displayErr,
            onRetry = { quranVm.retryLastPlayback() },
          )
        }
      }

      // Main Transport & Seek Bar
      item {
        Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
          Text(audioState.reciterName, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
          Spacer(Modifier.height(4.dp))
          Text(
            text =
              if (isArabic) "${audioState.audioClarityProfile.labelAr} • تخزين ${audioState.bufferedPercent}%"
              else "${audioState.audioClarityProfile.labelEn} • Buffer ${audioState.bufferedPercent}%",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Spacer(Modifier.height(10.dp))

          val dur = audioState.durationMs.coerceAtLeast(1L).toFloat()
          Slider(
            value = audioState.positionMs.toFloat().coerceIn(0f, dur),
            onValueChange = { quranVm.seekTo(it.toLong()) },
            valueRange = 0f..dur,
            modifier = Modifier.fillMaxWidth().testTag("player_seek_slider"),
          )
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(formatMs(audioState.positionMs), style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily))
            Text(formatMs(audioState.durationMs), style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily))
          }

          Spacer(Modifier.height(14.dp))

          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(24.dp),
          ) {
            IconButton(onClick = { quranVm.skipPrevious() }, modifier = Modifier.size(52.dp).testTag("player_prev_btn")) {
              Icon(Icons.Default.SkipPrevious, contentDescription = "Prev", modifier = Modifier.size(34.dp))
            }
            Surface(
              modifier = Modifier.size(72.dp).clickable { quranVm.togglePlayPause() }.testTag("player_play_pause_btn"),
              shape = CircleShape,
              color = MaterialTheme.colorScheme.primary,
            ) {
              Box(contentAlignment = Alignment.Center) {
                if (audioState.isBuffering) {
                  CircularProgressIndicator(color = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(30.dp))
                } else {
                  Icon(
                    imageVector = if (audioState.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                    contentDescription = "Play/Pause",
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(38.dp),
                  )
                }
              }
            }
            IconButton(onClick = { quranVm.skipNext() }, modifier = Modifier.size(52.dp).testTag("player_next_btn")) {
              Icon(Icons.Default.SkipNext, contentDescription = "Next", modifier = Modifier.size(34.dp))
            }
          }
        }
      }

      // Repeat & Sleep Timer Controls
      item {
        NurGlassCard {
          Text(if (isArabic) "تكرار الحفظ ومؤقت النوم" else "Hifz Repeat & Sleep Timer", style = MaterialTheme.typography.labelLarge)
          Spacer(Modifier.height(8.dp))
          LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(listOf(1, 2, 3, 5, 0)) { rep ->
              FilterChip(
                selected = audioState.repeatCountPerAyah == rep,
                onClick = { quranVm.setRepeatCount(rep) },
                label = { Text(if (rep == 0) "∞" else "${rep}x") },
                leadingIcon = { Icon(Icons.Default.Repeat, contentDescription = null, modifier = Modifier.size(16.dp)) },
                modifier = Modifier.testTag("repeat_chip_$rep"),
              )
            }
          }
          Spacer(Modifier.height(8.dp))
          LazyRow(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            item {
              Icon(Icons.Default.Timer, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
            }
            items(listOf(0, 15, 30, 60)) { mins ->
              FilterChip(
                selected = audioState.sleepTimerMinutesLeft == mins && mins > 0,
                onClick = { quranVm.startSleepTimer(mins) },
                label = { Text(if (mins == 0) (if (isArabic) "إيقاف المؤقت" else "Timer Off") else "${mins}m") },
              )
            }
          }
        }
      }

      // Integrated Audio Control Center
      if (showControlCenter) {
        item {
          com.example.ui.components.AudioControlCenterPanel(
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
            onOpenFullAudioPerfSettings = onOpenAudioPerfSettings,
            showIndependentTransport = false,
          )
        }
      }
    }
  }
}
