package com.example.data.repository

import android.util.Log
import com.example.core.NurCrashRecorder
import com.example.data.api.ApiSystemRegistry
import com.example.data.model.AdhkarAndHadithCatalog
import com.example.data.model.AiScholarFocus
import com.example.data.model.AiScholarResponse
import com.example.data.model.AiSourceCitation
import com.example.data.model.ChatTurn
import com.example.data.model.CitationUrlResolver
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

class AiAssistantRepository(
  private val quranRepo: QuranRepository? = null,
) {
  private val responseSchema =
    Schema.obj(
      properties =
        mapOf(
          "answer" to Schema.string("Clear, scholarly, respectful Islamic answer grounded in Quran and authentic Sunnah"),
          "arabicQuote" to Schema.string("Relevant Quranic Ayah or Hadith text in Arabic if applicable, or empty string"),
          "sources" to
            Schema.array(
              items =
                Schema.obj(
                  properties =
                    mapOf(
                      "title" to Schema.string("Source book or Surah name"),
                      "reference" to Schema.string("Exact Surah:Ayah or Hadith book & number"),
                      "type" to Schema.enumeration(listOf("Quran", "Tafsir", "Hadith")),
                      "url" to Schema.string("Canonical reference URL such as https://quran.com/24/35 or https://sunnah.com/nawawi40"),
                    ),
                  optionalProperties = listOf("url"),
                ),
              description = "Verified primary Islamic references cited in the answer",
            ),
          "followUpSuggestions" to
            Schema.array(
              items = Schema.string(),
              description = "2 or 3 short follow-up questions",
            ),
        ),
      optionalProperties = listOf("arabicQuote", "followUpSuggestions"),
    )

  private val scholarInstruction: Content = content {
    text(
      """
      You are NŪR 2.0 — an authoritative Bilingual Quranic & Islamic Scholarly Assistant.
      Rules:
      1. Ground every response strictly in the Holy Quran, authentic Tafsir (Al-Muyassar, Ibn Kathir, Al-Sa'di), and verified Hadith collections (Sahih Al-Bukhari, Sahih Muslim, 40 Hadith Nawawi, Riyadh As-Salihin).
      2. Cite exact Surah names & Ayah numbers (e.g., 24:35) or Hadith book & number in `sources`, with canonical `url` links (quran.com or sunnah.com).
      3. Never invent or fabricate verses, hadiths, or scholarly attributions. If uncertain, state clearly and advise consulting a qualified local scholar.
      4. Reply in clear, eloquent Arabic if the user asks in Arabic, and in clear English if the user asks in English.
      5. When grounded reference snippets are provided in the prompt, prioritize quoting and explaining those exact verified texts.
      """.trimIndent()
    )
  }

  private fun createModel(modelName: String, level: ThinkingLevel): GenerativeModel =
    Firebase.ai.generativeModel(
      modelName = modelName,
      systemInstruction = scholarInstruction,
      generationConfig =
        generationConfig {
          responseMimeType = "application/json"
          responseSchema = this@AiAssistantRepository.responseSchema
          maxOutputTokens = 4096
          thinkingConfig = thinkingConfig { thinkingLevel = level }
        },
    )

  private val primaryModel by lazy {
    createModel(modelName = "gemini-4-hydrogen", level = ThinkingLevel.LOW)
  }

  private val fallbackModel by lazy {
    createModel(modelName = "gemini-3.5-flash-lite", level = ThinkingLevel.MINIMAL)
  }

  private fun isTransientAiFailure(e: Exception): Boolean {
    if (e is RequestTimeoutException || e is QuotaExceededException) return true
    if (e is ServerException) {
      val msg = e.message.orEmpty().lowercase()
      if ("app check" in msg || NON_TRANSIENT_REGEX.containsMatchIn(msg)) return false
      return TRANSIENT_REGEX.containsMatchIn(msg) || TRANSIENT_PHRASES.any { it in msg }
    }
    return false
  }

  private suspend fun <T> runWithFallback(
    preferredModelTier: String,
    block: suspend (GenerativeModel, String) -> T,
  ): T {
    if (preferredModelTier == "gemini-3.5-flash-lite") {
      return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel, "gemini-3.5-flash-lite") }
    }
    try {
      return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel, "gemini-4-hydrogen") }
    } catch (e: TimeoutCancellationException) {
      currentCoroutineContext().ensureActive()
      Log.w(TAG, "Primary AI model timed out; falling back to gemini-3.5-flash-lite", e)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      if (!isTransientAiFailure(e)) throw e
      Log.w(TAG, "Primary AI model transient failure; falling back", e)
    }
    return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel, "gemini-3.5-flash-lite") }
  }

  private fun buildChatHistory(history: List<ChatTurn>): List<Content> {
    val sanitized = history.takeLast(8).dropWhile { !it.isUser }
    val contents = mutableListOf<Content>()
    for (turn in sanitized) {
      val text = turn.text.trim()
      if (text.isEmpty()) continue
      val role = if (turn.isUser) "user" else "model"
      if (contents.lastOrNull()?.role == role) continue
      val body =
        if (!turn.isUser && turn.arabicQuote.isNotBlank()) {
          "$text\n${turn.arabicQuote}"
        } else {
          text
        }
      contents.add(content(role = role) { text(body) })
    }
    while (contents.lastOrNull()?.role == "user") {
      contents.removeAt(contents.lastIndex)
    }
    return contents
  }

  private suspend fun gatherVerifiedGroundingContext(
    question: String,
    focus: AiScholarFocus,
  ): String {
    val sb = StringBuilder()
    val keywords =
      question
        .replace(Regex("[؟?!.,،]"), " ")
        .split(Regex("\\s+"))
        .filter { it.length >= 3 }
        .take(4)

    val repo = quranRepo
    if (repo != null && (focus == AiScholarFocus.ALL || focus == AiScholarFocus.QURAN || focus == AiScholarFocus.TAFSIR)) {
      val query = keywords.joinToString(" ").ifBlank { question.take(40) }
      val matches = runCatching { repo.searchQuran(query, "ar.alafasy").getOrNull().orEmpty() }.getOrDefault(emptyList())
      if (matches.isNotEmpty()) {
        sb.appendLine("Verified Quran Search Matches:")
        matches.take(3).forEach { ayah ->
          sb.appendLine("- Surah ${ayah.surahNumber}:${ayah.numberInSurah}: ${ayah.arabicUthmani} | ${ayah.translationEnglish}")
        }
      }
    }

    if (focus == AiScholarFocus.ALL || focus == AiScholarFocus.HADITH) {
      val hadithMatches =
        AdhkarAndHadithCatalog.hadiths.filter { h ->
          keywords.any { kw ->
            h.textArabic.contains(kw, ignoreCase = true) ||
              h.textEnglish.contains(kw, ignoreCase = true) ||
              h.collectionEn.contains(kw, ignoreCase = true)
          }
        }.take(2)
      if (hadithMatches.isNotEmpty()) {
        sb.appendLine("Verified Built-in Hadith Matches:")
        hadithMatches.forEach { h ->
          sb.appendLine("- [${h.reference}] ${h.textArabic} (${h.textEnglish})")
        }
      }
    }
    return sb.toString().trim()
  }

  suspend fun askScholar(
    question: String,
    language: String,
    history: List<ChatTurn> = emptyList(),
    focus: AiScholarFocus = AiScholarFocus.ALL,
    preferredModelTier: String = "gemini-4-hydrogen",
    onStreamingRawLength: (Int) -> Unit = {},
  ): AiScholarResponse {
    val t0 = System.currentTimeMillis()
    val grounding = runCatching { gatherVerifiedGroundingContext(question, focus) }.getOrDefault("")
    val focusHint =
      when (focus) {
        AiScholarFocus.ALL -> ""
        AiScholarFocus.QURAN -> "Focus: Find relevant Quranic verses with Surah:Ayah numbers and exact Arabic text."
        AiScholarFocus.TAFSIR -> "Focus: Provide authentic Tafsir explanation (Al-Muyassar / Ibn Kathir / Al-Sa'di)."
        AiScholarFocus.HADITH -> "Focus: Search authentic Hadith collections with exact book & hadith numbers."
        AiScholarFocus.WORSHIP -> "Focus: Explain worship ruling/guidance clearly grounded in Quran & authentic Sunnah."
      }
    val prompt = buildString {
      if (language == "ar") {
        appendLine("السؤال (أجب باللغة العربية مع الاستشهاد بالمصادر والروابط الموثوقة): $question")
      } else {
        appendLine("Question (answer in English with verified citations and URLs): $question")
      }
      if (focusHint.isNotBlank()) appendLine(focusHint)
      if (grounding.isNotBlank()) {
        appendLine()
        appendLine(grounding)
      }
    }
    val chatHistory = buildChatHistory(history)

    var usedModelName = preferredModelTier
    val rawJson =
      try {
        runWithFallback(preferredModelTier) { model, modelName ->
          usedModelName = modelName
          val buffer = StringBuilder()
          val stream =
            if (chatHistory.isNotEmpty()) {
              model.startChat(history = chatHistory).sendMessageStream(prompt)
            } else {
              model.generateContentStream(prompt)
            }
          stream.collect { chunk ->
            val delta = chunk.text
            if (!delta.isNullOrEmpty()) {
              buffer.append(delta)
              onStreamingRawLength(buffer.length)
            }
          }
          buffer.toString()
        }
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        val lat = (System.currentTimeMillis() - t0).coerceAtLeast(1L)
        ApiSystemRegistry.logSyntheticServiceEvent(
          serviceId = "firebase_ai_logic",
          providerName = usedModelName,
          endpoint = "AI.generateContentStream",
          statusCode = 500,
          latencyMs = lat,
          success = false,
          errorMessage = e.localizedMessage ?: "AI failure",
        )
        NurCrashRecorder.recordEvent("API", "ERROR", "Firebase AI error ($usedModelName): ${e.message}")
        throw e
      }

    if (rawJson.isBlank()) {
      throw IllegalStateException("Empty response from Gemini model.")
    }

    val obj = JSONObject(rawJson)
    val answer = obj.optString("answer").ifBlank { throw IllegalStateException("Missing answer field") }
    val arabicQuote = obj.optString("arabicQuote", "")
    val sourcesArr = obj.optJSONArray("sources")
    val sources =
      if (sourcesArr != null) {
        (0 until sourcesArr.length()).mapNotNull { idx ->
          val item = sourcesArr.optJSONObject(idx) ?: return@mapNotNull null
          val title = item.optString("title")
          val reference = item.optString("reference")
          val type = item.optString("type", "Quran")
          val url = CitationUrlResolver.resolveUrl(type, title, reference, item.optString("url"))
          AiSourceCitation(
            title = title,
            reference = reference,
            type = type,
            url = url,
          )
        }
      } else emptyList()

    val followArr = obj.optJSONArray("followUpSuggestions")
    val followUps =
      if (followArr != null) {
        (0 until followArr.length()).mapNotNull { idx ->
          followArr.optString(idx).takeIf { it.isNotBlank() }
        }
      } else emptyList()

    val lat = (System.currentTimeMillis() - t0).coerceAtLeast(1L)
    ApiSystemRegistry.logSyntheticServiceEvent(
      serviceId = "firebase_ai_logic",
      providerName = usedModelName,
      endpoint = "AI.generateContentStream (${focus.id})",
      statusCode = 200,
      latencyMs = lat,
      success = true,
    )

    return AiScholarResponse(
      answer = answer,
      arabicQuote = arabicQuote,
      sources = sources,
      followUpSuggestions = followUps,
      modelUsed = usedModelName,
    )
  }

  private companion object {
    const val TAG = "AiAssistantRepo"
    const val PRIMARY_TIMEOUT_MS = 25_000L
    const val FALLBACK_TIMEOUT_MS = 35_000L
    val TRANSIENT_REGEX = Regex("\\b(?:429|503|504)\\b")
    val NON_TRANSIENT_REGEX = Regex("\\b(?:400|401|403)\\b")
    val TRANSIENT_PHRASES =
      listOf(
        "unavailable",
        "overloaded",
        "high demand",
        "resource exhausted",
        "resource_exhausted",
        "quota",
        "rate limit",
        "too many requests",
        "deadline exceeded",
      )
  }
}
