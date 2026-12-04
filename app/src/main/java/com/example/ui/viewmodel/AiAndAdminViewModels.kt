package com.example.ui.viewmodel

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.NurCrashRecorder
import com.example.core.UiState
import com.example.data.local.AiChatDao
import com.example.data.local.AiChatMessageEntity
import com.example.data.local.AiChatSessionEntity
import com.example.data.local.PreferencesDataStore
import com.example.data.model.AdhkarAndHadithCatalog
import com.example.data.model.AiScholarFocus
import com.example.data.model.AiSourceCitation
import com.example.data.model.ChatTurn
import com.example.data.model.HadithItem
import com.example.data.repository.AiAssistantRepository
import com.example.data.repository.HadithRepository
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

class AiAssistantViewModel(
  private val aiRepo: AiAssistantRepository,
  private val aiChatDao: AiChatDao,
  private val prefsStore: PreferencesDataStore,
  private val appContext: Context,
) : ViewModel() {

  val sessions: StateFlow<List<AiChatSessionEntity>> =
    aiChatDao.observeSessions().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

  private val _activeSessionId = MutableStateFlow<String?>(null)
  val activeSessionId: StateFlow<String?> = _activeSessionId.asStateFlow()

  private val _focusMode = MutableStateFlow(AiScholarFocus.ALL)
  val focusMode: StateFlow<AiScholarFocus> = _focusMode.asStateFlow()

  private val _turns = MutableStateFlow<List<ChatTurn>>(emptyList())
  val turns: StateFlow<List<ChatTurn>> = _turns.asStateFlow()

  private val _askState = MutableStateFlow<UiState<Unit>>(UiState.Success(Unit))
  val askState: StateFlow<UiState<Unit>> = _askState.asStateFlow()

  private val _streamCharCount = MutableStateFlow(0)
  val streamCharCount: StateFlow<Int> = _streamCharCount.asStateFlow()

  private val _isOnline = MutableStateFlow(true)
  val isOnline: StateFlow<Boolean> = _isOnline.asStateFlow()

  private val _networkLabel = MutableStateFlow("Connected")
  val networkLabel: StateFlow<String> = _networkLabel.asStateFlow()

  private var askJob: Job? = null

  init {
    refreshNetworkStatus()
    viewModelScope.launch {
      val prefs = prefsStore.preferencesFlow.first()
      if (prefs.saveAiHistoryPrivacy) {
        val latest = aiChatDao.observeSessions().first().firstOrNull()
        if (latest != null) {
          selectSession(latest.id)
        }
      }
    }
  }

  fun refreshNetworkStatus() {
    val (online, label) = NurCrashRecorder.checkNetworkStatus(appContext)
    _isOnline.value = online
    _networkLabel.value = label
  }

  fun setFocusMode(focus: AiScholarFocus) {
    _focusMode.value = focus
  }

  fun selectSession(sessionId: String) {
    askJob?.cancel()
    _askState.value = UiState.Success(Unit)
    _streamCharCount.value = 0
    viewModelScope.launch {
      _activeSessionId.value = sessionId
      val rows = aiChatDao.getMessagesForSessionOnce(sessionId)
      _turns.value = rows.map { entity -> entity.toChatTurn() }
    }
  }

  fun startNewSession() {
    askJob?.cancel()
    _activeSessionId.value = null
    _turns.value = emptyList()
    _askState.value = UiState.Success(Unit)
    _streamCharCount.value = 0
  }

  fun clearConversation() = startNewSession()

  fun stopGeneration() {
    askJob?.cancel()
    askJob = null
    _askState.value = UiState.Success(Unit)
  }

  fun deleteSession(sessionId: String) {
    viewModelScope.launch {
      aiChatDao.deleteMessagesForSession(sessionId)
      aiChatDao.deleteSession(sessionId)
      if (_activeSessionId.value == sessionId) {
        startNewSession()
      }
    }
  }

  fun clearAllSavedHistory() {
    viewModelScope.launch {
      aiChatDao.deleteAllMessages()
      aiChatDao.deleteAllSessions()
      startNewSession()
    }
  }

  fun askQuestion(question: String, language: String) {
    val trimmed = question.trim()
    if (trimmed.isBlank()) return
    refreshNetworkStatus()

    val priorTurns = _turns.value
    val userTurn = ChatTurn(id = UUID.randomUUID().toString(), isUser = true, text = trimmed)
    _turns.update { it + userTurn }
    executeAsk(trimmed, language, priorTurns, userTurn)
  }

  fun retryLastQuestion(language: String) {
    val current = _turns.value
    val lastUserIdx = current.indexOfLast { it.isUser }
    if (lastUserIdx == -1) return
    val lastUserTurn = current[lastUserIdx]
    val priorTurns = current.take(lastUserIdx)
    refreshNetworkStatus()
    executeAsk(lastUserTurn.text, language, priorTurns, userTurnToPersist = null)
  }

  private fun executeAsk(
    trimmed: String,
    language: String,
    history: List<ChatTurn>,
    userTurnToPersist: ChatTurn?,
  ) {
    askJob?.cancel()
    _askState.value = UiState.Loading
    _streamCharCount.value = 0

    askJob =
      viewModelScope.launch {
        try {
          val prefs = prefsStore.preferencesFlow.first()
          val shouldPersist = prefs.saveAiHistoryPrivacy
          val sessionId =
            _activeSessionId.value
              ?: ("chat_${UUID.randomUUID().toString().take(8)}").also { _activeSessionId.value = it }

          if (shouldPersist) {
            val now = System.currentTimeMillis()
            val title = trimmed.take(48)
            val currentMsgCount = _turns.value.size
            aiChatDao.upsertSession(
              AiChatSessionEntity(
                id = sessionId,
                title = title,
                topicTag = _focusMode.value.id,
                messageCount = currentMsgCount,
                createdAtMs = now,
                updatedAtMs = now,
              )
            )
            if (userTurnToPersist != null) {
              aiChatDao.upsertMessage(userTurnToPersist.toEntity(sessionId))
            }
          }

          val result =
            aiRepo.askScholar(
              question = trimmed,
              language = language,
              history = history,
              focus = _focusMode.value,
              preferredModelTier = prefs.aiModelTier,
            ) { charCount ->
              _streamCharCount.value = charCount
            }

          val assistantTurn =
            ChatTurn(
              id = UUID.randomUUID().toString(),
              isUser = false,
              text = result.answer,
              arabicQuote = result.arabicQuote,
              sources = result.sources,
              followUps = result.followUpSuggestions,
              modelUsed = result.modelUsed,
            )
          _turns.update { it + assistantTurn }
          if (shouldPersist) {
            aiChatDao.upsertMessage(assistantTurn.toEntity(sessionId))
            aiChatDao.upsertSession(
              AiChatSessionEntity(
                id = sessionId,
                title = (_turns.value.firstOrNull { it.isUser }?.text ?: trimmed).take(48),
                topicTag = _focusMode.value.id,
                messageCount = _turns.value.size,
                createdAtMs = _turns.value.firstOrNull()?.createdAtMs ?: System.currentTimeMillis(),
                updatedAtMs = System.currentTimeMillis(),
              )
            )
          }
          _askState.value = UiState.Success(Unit)
        } catch (e: TimeoutCancellationException) {
          Log.e(TAG, "AI assistant request timed out", e)
          NurCrashRecorder.recordEvent("API", "WARN", "AI Scholar timeout: ${e.message}")
          _askState.value =
            UiState.Error(
              if (language == "ar") "انتهت مهلة الاتصال بالمساعد القرآني. يرجى المحاولة مرة أخرى."
              else "AI request timed out. Please try again."
            )
        } catch (e: CancellationException) {
          _askState.value = UiState.Success(Unit)
          throw e
        } catch (e: Exception) {
          Log.e(TAG, "AI assistant failed", e)
          refreshNetworkStatus()
          val offlineNote =
            if (!_isOnline.value) {
              if (language == "ar") " (لا يوجد اتصال بالإنترنت حالياً)" else " (Currently offline)"
            } else ""
          _askState.value =
            UiState.Error((e.localizedMessage ?: "AI Scholar request failed.") + offlineNote)
        }
      }
  }

  private fun ChatTurn.toEntity(sessionId: String): AiChatMessageEntity {
    val srcArr = JSONArray()
    sources.forEach { src ->
      srcArr.put(
        JSONObject()
          .put("title", src.title)
          .put("reference", src.reference)
          .put("type", src.type)
          .put("url", src.url)
      )
    }
    val fuArr = JSONArray()
    followUps.forEach { fuArr.put(it) }
    return AiChatMessageEntity(
      id = id,
      sessionId = sessionId,
      isUser = isUser,
      text = text,
      arabicQuote = arabicQuote,
      sourcesJson = srcArr.toString(),
      followUpsJson = fuArr.toString(),
      modelUsed = modelUsed,
      createdAtMs = createdAtMs,
    )
  }

  private fun AiChatMessageEntity.toChatTurn(): ChatTurn {
    val parsedSources =
      runCatching {
        val arr = JSONArray(sourcesJson)
        (0 until arr.length()).mapNotNull { i ->
          val o = arr.optJSONObject(i) ?: return@mapNotNull null
          AiSourceCitation(
            title = o.optString("title"),
            reference = o.optString("reference"),
            type = o.optString("type", "Quran"),
            url = o.optString("url"),
          )
        }
      }.getOrDefault(emptyList())
    val parsedFollowUps =
      runCatching {
        val arr = JSONArray(followUpsJson)
        (0 until arr.length()).mapNotNull { i -> arr.optString(i).takeIf { it.isNotBlank() } }
      }.getOrDefault(emptyList())

    return ChatTurn(
      id = id,
      isUser = isUser,
      text = text,
      arabicQuote = arabicQuote,
      sources = parsedSources,
      followUps = parsedFollowUps,
      modelUsed = modelUsed,
      createdAtMs = createdAtMs,
    )
  }

  private companion object {
    const val TAG = "AiAssistantVM"
  }
}

class HadithViewModel(private val hadithRepo: HadithRepository) : ViewModel() {
  private val _hadiths = MutableStateFlow(AdhkarAndHadithCatalog.hadiths)
  val hadiths: StateFlow<List<HadithItem>> = _hadiths.asStateFlow()

  private val _isLoading = MutableStateFlow(false)
  val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

  init {
    refreshHadiths()
  }

  fun refreshHadiths() {
    viewModelScope.launch {
      _isLoading.value = true
      val loaded = hadithRepo.fetchNawawiHadiths()
      _hadiths.value = loaded
      _isLoading.value = false
    }
  }
}
