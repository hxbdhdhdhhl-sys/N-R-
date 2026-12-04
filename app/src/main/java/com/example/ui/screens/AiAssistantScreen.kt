package com.example.ui.screens

import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AddComment
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.UiState
import com.example.data.model.AiScholarFocus
import com.example.ui.components.NurBadgePill
import com.example.ui.components.NurErrorCard
import com.example.ui.components.NurGlassCard
import com.example.ui.components.NurSubTopBar
import com.example.ui.theme.AmiriFontFamily
import com.example.ui.theme.LocalAppLanguage
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.nurStrings
import com.example.ui.viewmodel.AiAssistantViewModel
import com.example.ui.viewmodel.SessionViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun AiAssistantScreen(
  aiVm: AiAssistantViewModel,
  sessionVm: SessionViewModel,
  onBack: () -> Unit,
) {
  val strings = nurStrings()
  val language = LocalAppLanguage.current
  val isArabic = language == "ar"
  val uriHandler = LocalUriHandler.current

  val turns by aiVm.turns.collectAsStateWithLifecycle()
  val sessions by aiVm.sessions.collectAsStateWithLifecycle()
  val activeSessionId by aiVm.activeSessionId.collectAsStateWithLifecycle()
  val focusMode by aiVm.focusMode.collectAsStateWithLifecycle()
  val askState by aiVm.askState.collectAsStateWithLifecycle()
  val streamChars by aiVm.streamCharCount.collectAsStateWithLifecycle()
  val isOnline by aiVm.isOnline.collectAsStateWithLifecycle()
  val networkLabel by aiVm.networkLabel.collectAsStateWithLifecycle()
  val prefs by sessionVm.localPrefs.collectAsStateWithLifecycle()

  val listState = rememberLazyListState()
  var input by remember { mutableStateOf("") }
  var showHistoryDialog by remember { mutableStateOf(false) }

  LaunchedEffect(turns.size, askState) {
    if (turns.isNotEmpty()) {
      listState.animateScrollToItem(turns.lastIndex)
    }
  }

  val voiceLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
      if (result.resultCode == Activity.RESULT_OK) {
        val spoken =
          result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
        if (!spoken.isNullOrBlank()) {
          input = spoken
        }
      }
    }

  val samplePrompts =
    if (isArabic) {
      listOf(
        "ما تفسير آية الله نور السماوات والأرض؟",
        "ابحث في القرآن عن آيات الصبر مع المراجع",
        "اشرح حديث إنما الأعمال بالنيات مع مصدره ورابطه",
        "ما أركان وشروط الصلاة باختصار؟",
      )
    } else {
      listOf(
        "Explain Surah An-Nur 24:35 (Light Verse) with Tafsir",
        "Find Quran verses about patience with exact references",
        "Explain the Hadith of Intentions with authentic sources",
        "Summarize the pillars and conditions of Salah cleanly",
      )
    }

  if (showHistoryDialog) {
    AlertDialog(
      onDismissRequest = { showHistoryDialog = false },
      title = {
        Text(if (isArabic) "سجل المحادثات المحفوظة" else "Saved AI Conversations")
      },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text =
                if (prefs.saveAiHistoryPrivacy) {
                  if (isArabic) "الحفظ التلقائي للمحادثات مفعّل" else "History saving enabled"
                } else {
                  if (isArabic) "وضع الخصوصية المؤقت (بدون حفظ)" else "Ephemeral privacy mode active"
                },
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (sessions.isNotEmpty()) {
              TextButton(onClick = { aiVm.clearAllSavedHistory() }) {
                Text(if (isArabic) "مسح الكل" else "Clear All", color = MaterialTheme.colorScheme.error)
              }
            }
          }
          if (sessions.isEmpty()) {
            Text(
              text = if (isArabic) "لا توجد محادثات سابقة محفوظة." else "No saved conversations yet.",
              style = MaterialTheme.typography.bodyMedium,
            )
          } else {
            LazyColumn(
              modifier = Modifier.height(260.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              items(sessions, key = { it.id }) { session ->
                val selected = session.id == activeSessionId
                val timeStr = SimpleDateFormat("MM/dd HH:mm", Locale.US).format(Date(session.updatedAtMs))
                Surface(
                  shape = RoundedCornerShape(12.dp),
                  color =
                    if (selected) MaterialTheme.colorScheme.primaryContainer
                    else MaterialTheme.colorScheme.surfaceVariant,
                  modifier =
                    Modifier.fillMaxWidth().clickable {
                      aiVm.selectSession(session.id)
                      showHistoryDialog = false
                    },
                ) {
                  Row(
                    modifier = Modifier.padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                  ) {
                    Column(modifier = Modifier.weight(1f)) {
                      Text(
                        text = session.title,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                      )
                      Text(
                        text = "${session.topicTag} • ${session.messageCount} msg • $timeStr",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                      )
                    }
                    IconButton(onClick = { aiVm.deleteSession(session.id) }) {
                      Icon(
                        Icons.Default.Delete,
                        contentDescription = "Delete Session",
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp),
                      )
                    }
                  }
                }
              }
            }
          }
        }
      },
      confirmButton = {
        TextButton(onClick = { showHistoryDialog = false }) { Text(strings.close) }
      },
    )
  }

  Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).imePadding()) {
    NurSubTopBar(
      title = "${strings.aiAssistant} 2.0",
      onBack = onBack,
      actions = {
        IconButton(
          onClick = { showHistoryDialog = true },
          modifier = Modifier.testTag("ai_history_btn"),
        ) {
          Icon(
            imageVector = Icons.Default.History,
            contentDescription = if (isArabic) "المحادثات السابقة" else "Conversation History",
            tint = MaterialTheme.colorScheme.primary,
          )
        }
        IconButton(
          onClick = { aiVm.startNewSession() },
          modifier = Modifier.testTag("ai_new_chat_btn"),
        ) {
          Icon(
            imageVector = Icons.Default.AddComment,
            contentDescription = if (isArabic) "محادثة جديدة" else "New Chat",
            tint = MaterialTheme.colorScheme.primary,
          )
        }
        if (turns.isNotEmpty()) {
          IconButton(
            onClick = { aiVm.clearConversation() },
            modifier = Modifier.testTag("ai_clear_chat_btn"),
          ) {
            Icon(
              imageVector = Icons.Default.DeleteSweep,
              contentDescription = if (isArabic) "مسح المحادثة" else "Clear Conversation",
              tint = MaterialTheme.colorScheme.primary,
            )
          }
        }
      },
    )

    // Live Connectivity, Model Tier & Privacy Status Strip
    LazyRow(
      contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      item {
        NurBadgePill(
          text = if (isOnline) (if (isArabic) "متصل ($networkLabel)" else "Online ($networkLabel)")
          else (if (isArabic) "غير متصل" else "Offline"),
          icon = if (isOnline) Icons.Default.Wifi else Icons.Default.CloudOff,
          containerColor =
            if (isOnline) MaterialTheme.colorScheme.primaryContainer
            else MaterialTheme.colorScheme.errorContainer,
          contentColor =
            if (isOnline) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.error,
        )
      }
      item {
        NurBadgePill(
          text =
            if (prefs.saveAiHistoryPrivacy) (if (isArabic) "حفظ السجل" else "History Saved")
            else (if (isArabic) "وضع خاص" else "Privacy Mode"),
          icon = Icons.Default.Lock,
        )
      }
      item {
        NurBadgePill(text = prefs.aiModelTier)
      }
    }

    // Scholarly Focus Mode Chips
    LazyRow(
      contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      items(AiScholarFocus.entries) { focus ->
        FilterChip(
          selected = focusMode == focus,
          onClick = { aiVm.setFocusMode(focus) },
          label = { Text(if (isArabic) focus.labelAr else focus.labelEn) },
          modifier = Modifier.testTag("ai_focus_${focus.id}"),
        )
      }
    }

    LazyColumn(
      state = listState,
      modifier = Modifier.weight(1f),
      contentPadding = PaddingValues(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      if (turns.isEmpty()) {
        item {
          NurGlassCard(highlighted = true) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
              Text("${strings.aiAssistant} 2.0", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(8.dp))
            Text(
              text =
                if (isArabic) "مساعد إسلامي متقدم للبحث في القرآن الكريم والتفسير المعتمد والأحاديث النبوية وفقه العبادات مع ذكر المصادر والروابط الموثوقة دون أي اختلاق."
                else "Advanced bilingual Islamic scholar grounded in the Quran, Tafsir Al-Muyassar, and verified Hadith collections with direct source links and zero hallucinated citations.",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(10.dp))
            samplePrompts.forEachIndexed { idx, prompt ->
              OutlinedButton(
                onClick = { aiVm.askQuestion(prompt, language) },
                modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp).testTag("ai_prompt_$idx"),
              ) {
                Text(prompt)
              }
            }
          }
        }
      }

      items(turns, key = { it.id }) { turn ->
        if (turn.isUser) {
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            Surface(
              shape = RoundedCornerShape(18.dp),
              color = MaterialTheme.colorScheme.primary,
              modifier = Modifier.fillMaxWidth(0.84f),
            ) {
              Text(
                text = turn.text,
                color = MaterialTheme.colorScheme.onPrimary,
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.padding(14.dp),
              )
            }
          }
        } else {
          NurGlassCard(highlighted = true) {
            Text(turn.text, style = MaterialTheme.typography.bodyLarge)
            if (turn.arabicQuote.isNotBlank()) {
              Spacer(Modifier.height(10.dp))
              Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                modifier = Modifier.fillMaxWidth(),
              ) {
                Text(
                  text = turn.arabicQuote,
                  style = MaterialTheme.typography.titleLarge.copy(fontFamily = AmiriFontFamily, lineHeight = 34.sp),
                  color = MaterialTheme.colorScheme.primary,
                  modifier = Modifier.padding(12.dp),
                )
              }
            }
            if (turn.sources.isNotEmpty()) {
              Spacer(Modifier.height(10.dp))
              Text(strings.sourcesCited, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
              Spacer(Modifier.height(6.dp))
              LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(turn.sources) { src ->
                  Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                    modifier =
                      Modifier.clickable {
                        if (src.url.isNotBlank()) {
                          runCatching { uriHandler.openUri(src.url) }
                            .onFailure {
                              sessionVm.showBanner(
                                if (isArabic) "تعذر فتح الرابط: ${src.url}"
                                else "Unable to open URL: ${src.url}"
                              )
                            }
                        }
                      },
                  ) {
                    Row(
                      modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                      Text(
                        text = "${src.title} • ${src.reference}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                      )
                      if (src.url.isNotBlank()) {
                        Icon(
                          imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                          contentDescription = "Open Reference",
                          modifier = Modifier.size(14.dp),
                          tint = MaterialTheme.colorScheme.primary,
                        )
                      }
                    }
                  }
                }
              }
            }
            if (turn.modelUsed.isNotBlank()) {
              Spacer(Modifier.height(8.dp))
              Text(
                text = "Engine: ${turn.modelUsed}",
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            if (turn.followUps.isNotEmpty()) {
              Spacer(Modifier.height(10.dp))
              turn.followUps.forEach { fu ->
                OutlinedButton(
                  onClick = { aiVm.askQuestion(fu, language) },
                  modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                ) {
                  Text(fu)
                }
              }
            }
          }
        }
      }

      when (val st = askState) {
        UiState.Loading -> {
          item {
            NurGlassCard {
              Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(10.dp),
                  modifier = Modifier.weight(1f),
                ) {
                  CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.5.dp)
                  Text(
                    text =
                      if (isArabic) "جارٍ البحث في المصادر وتوليد الإجابة ($streamChars حرف)..."
                      else "Synthesizing grounded answer ($streamChars chars)...",
                    style = MaterialTheme.typography.bodyMedium,
                  )
                }
                OutlinedButton(
                  onClick = { aiVm.stopGeneration() },
                  colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                  modifier = Modifier.testTag("ai_stop_btn"),
                ) {
                  Icon(Icons.Default.Stop, contentDescription = null, modifier = Modifier.size(16.dp))
                  Spacer(Modifier.width(4.dp))
                  Text(strings.stopGeneration)
                }
              }
            }
          }
        }
        is UiState.Error -> {
          item {
            NurErrorCard(st.message, onRetry = { aiVm.retryLastQuestion(language) })
          }
        }
        is UiState.Success -> Unit
      }
    }

    // Bottom Ask Bar with Voice Input
    Row(
      modifier = Modifier.fillMaxWidth().padding(12.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      OutlinedTextField(
        value = input,
        onValueChange = { input = it },
        placeholder = { Text(strings.askScholarHint) },
        trailingIcon = {
          IconButton(
            onClick = {
              val intent =
                Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                  putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                  putExtra(RecognizerIntent.EXTRA_LANGUAGE, if (isArabic) "ar-SA" else "en-US")
                }
              runCatching { voiceLauncher.launch(intent) }
                .onFailure {
                  sessionVm.showBanner(
                    if (isArabic) "البحث الصوتي غير متاح على هذا الجهاز"
                    else "Voice input is unavailable on this device"
                  )
                }
            },
            modifier = Modifier.testTag("ai_voice_btn"),
          ) {
            Icon(Icons.Default.Mic, contentDescription = strings.voiceSearch, tint = MaterialTheme.colorScheme.primary)
          }
        },
        modifier = Modifier.weight(1f).testTag("ai_question_input"),
        maxLines = 3,
        shape = RoundedCornerShape(18.dp),
      )
      Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.size(52.dp).testTag("ai_send_btn"),
      ) {
        IconButton(
          onClick = {
            if (input.isNotBlank() && askState !is UiState.Loading) {
              aiVm.askQuestion(input, language)
              input = ""
            }
          },
        ) {
          Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send", tint = MaterialTheme.colorScheme.onPrimary)
        }
      }
    }
  }
}
