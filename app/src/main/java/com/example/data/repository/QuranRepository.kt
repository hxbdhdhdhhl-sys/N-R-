package com.example.data.repository

import android.content.Context
import com.example.data.local.AyahEntity
import com.example.data.local.DownloadDao
import com.example.data.local.DownloadedRecitationEntity
import com.example.data.local.QuranDao
import com.example.data.local.SurahEntity
import com.example.data.model.AyahItem
import com.example.data.model.QuranCatalog
import com.example.data.model.ReciterInfo
import com.example.data.model.SurahSummary
import com.example.data.remote.AlQuranApi
import com.example.data.remote.AyahDto
import com.example.data.remote.NetworkModule
import java.io.File
import java.util.Collections
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import okhttp3.Request

sealed interface SurahPlaybackPlan {
  data class FullSurah(
    val localFilePath: String?,
    val streamUrls: List<String>,
  ) : SurahPlaybackPlan

  data class AyahQueue(
    val ayahs: List<AyahItem>,
  ) : SurahPlaybackPlan
}

object ReciterAudioResolver {
  private val fallbackBitrates = listOf("128", "64", "192", "48")

  fun orderedBitratesForQuality(
    preferredBitrate: String,
    qualityTier: com.example.core.AudioQualityTier = com.example.core.AudioQualityTier.ADAPTIVE,
  ): List<String> {
    val ordered =
      when (qualityTier) {
        com.example.core.AudioQualityTier.HIGH -> listOf("192", preferredBitrate, "128", "64", "48")
        com.example.core.AudioQualityTier.ADAPTIVE -> listOf(preferredBitrate) + fallbackBitrates
        com.example.core.AudioQualityTier.SAVER -> listOf("64", "48", "128", preferredBitrate)
      }
    return ordered.filter { it.isNotBlank() }.distinct()
  }

  fun buildSurahCandidateUrls(
    reciterId: String,
    preferredBitrate: String,
    surahNumber: Int,
    qualityTier: com.example.core.AudioQualityTier = com.example.core.AudioQualityTier.ADAPTIVE,
  ): List<String> {
    val bitrates = orderedBitratesForQuality(preferredBitrate, qualityTier)
    return bitrates.map { br ->
      "https://cdn.islamic.network/quran/audio-surah/$br/$reciterId/$surahNumber.mp3"
    }
  }

  fun buildAyahCandidateUrls(
    reciterId: String,
    preferredBitrate: String,
    globalAyahNumber: Int,
    qualityTier: com.example.core.AudioQualityTier = com.example.core.AudioQualityTier.ADAPTIVE,
  ): List<String> {
    val bitrates = orderedBitratesForQuality(preferredBitrate, qualityTier)
    return bitrates.map { br ->
      "https://cdn.islamic.network/quran/audio/$br/$reciterId/$globalAyahNumber.mp3"
    } + "https://cdn.alquran.cloud/media/audio/ayah/$reciterId/$globalAyahNumber"
  }

  fun extractBestAyahUrl(
    dto: AyahDto,
    reciterId: String,
    preferredBitrate: String = "128",
  ): String {
    val secondaryMp3 =
      dto.audioSecondary?.firstOrNull {
        it.startsWith("https://", ignoreCase = true) && it.endsWith(".mp3", ignoreCase = true)
      }
        ?: dto.audioSecondary?.firstOrNull { it.startsWith("http", ignoreCase = true) }
    if (!secondaryMp3.isNullOrBlank()) {
      return secondaryMp3.replaceFirst("http://", "https://", ignoreCase = true)
    }
    val primary = dto.audio?.takeIf { it.isNotBlank() }
    if (!primary.isNullOrBlank()) {
      return primary.replaceFirst("http://", "https://", ignoreCase = true)
    }
    val bitrate = preferredBitrate.ifBlank { "128" }
    return "https://cdn.islamic.network/quran/audio/$bitrate/$reciterId/${dto.number}.mp3"
  }

  fun isAudioContentType(contentType: String?): Boolean {
    if (contentType.isNullOrBlank()) return true
    val lower = contentType.lowercase()
    if (lower.contains("text/html") || lower.contains("application/json") || lower.contains("text/plain")) {
      return false
    }
    return lower.contains("audio") || lower.contains("mpeg") || lower.contains("octet-stream")
  }
}

class QuranRepository(
  private val context: Context,
  private val quranDao: QuranDao,
  private val downloadDao: DownloadDao,
  private val api: AlQuranApi = NetworkModule.alQuranApi,
) {
  private val ayahAudioUrlCache = ConcurrentHashMap<String, Map<Int, String>>()
  private val verifiedSurahBitrateCache = ConcurrentHashMap<String, String>()
  private val verifiedAyahBitrateCache = ConcurrentHashMap<String, String>()
  private val unsupportedSurahStreamReciters: MutableSet<String> =
    Collections.newSetFromMap(ConcurrentHashMap())

  val surahsFlow: Flow<List<SurahSummary>> =
    quranDao.observeSurahs().map { list ->
      if (list.size == 114) {
        list.map {
          SurahSummary(
            number = it.number,
            nameArabic = it.nameArabic,
            nameEnglish = it.nameEnglish,
            englishTranslation = it.englishTranslation,
            revelationType = it.revelationType,
            ayahCount = it.ayahCount,
            startPage = it.startPage,
          )
        }
      } else {
        QuranCatalog.all114Surahs
      }
    }

  val downloadsFlow: Flow<List<DownloadedRecitationEntity>> = downloadDao.observeDownloads()

  val curatedReciters: List<ReciterInfo> =
    listOf(
      ReciterInfo("ar.alafasy", "مشاري راشد العفاسي", "Mishary Rashid Alafasy", "Murattal", "128"),
      ReciterInfo("ar.abdulbasitmurattal", "عبد الباسط عبد الصمد", "Abdul Basit Abdus Samad", "Murattal", "128"),
      ReciterInfo("ar.husary", "محمود خليل الحصري", "Mahmoud Khalil Al-Husary", "Murattal", "128"),
      ReciterInfo("ar.minshawi", "محمد صديق المنشاوي", "Muhammad Siddiq Al-Minshawi", "Murattal", "128"),
      ReciterInfo("ar.mahermuaiqly", "ماهر المعيقلي", "Maher Al-Muaiqly", "Murattal", "128"),
      ReciterInfo("ar.shaatree", "أبو بكر الشاطري", "Abu Bakr Al-Shatri", "Murattal", "128"),
      ReciterInfo("ar.ahmedajamy", "أحمد بن علي العجمي", "Ahmed Al-Ajamy", "Murattal", "128"),
      ReciterInfo("ar.hudhaify", "علي بن عبد الرحمن الحذيفي", "Ali Al-Hudhaify", "Murattal", "128"),
      ReciterInfo("ar.muhammadayyoub", "محمد أيوب", "Muhammad Ayyub", "Murattal", "128"),
      ReciterInfo("ar.muhammadjibreel", "محمد جبريل", "Muhammad Jibreel", "Murattal", "128"),
    )

  suspend fun refreshSurahsIfNeeded(): Result<List<SurahSummary>> =
    withContext(Dispatchers.IO) {
      try {
        val local = quranDao.getSurahsOnce()
        if (local.size == 114) {
          return@withContext Result.success(
            local.map {
              SurahSummary(it.number, it.nameArabic, it.nameEnglish, it.englishTranslation, it.revelationType, it.ayahCount, it.startPage)
            }
          )
        }
        val seedEntities =
          QuranCatalog.all114Surahs.map { s ->
            SurahEntity(
              number = s.number,
              nameArabic = s.nameArabic,
              nameEnglish = s.nameEnglish,
              englishTranslation = s.englishTranslation,
              revelationType = s.revelationType,
              ayahCount = s.ayahCount,
              startPage = s.startPage,
            )
          }
        quranDao.insertSurahs(seedEntities)

        val response = runCatching { api.getAllSurahs() }.getOrNull()
        val data = response?.data.orEmpty()
        if (data.size == 114) {
          val entities =
            data.map { dto ->
              SurahEntity(
                number = dto.number,
                nameArabic = dto.name,
                nameEnglish = dto.englishName,
                englishTranslation = dto.englishNameTranslation,
                revelationType = dto.revelationType,
                ayahCount = dto.numberOfAyahs,
                startPage = QuranCatalog.all114Surahs.getOrNull(dto.number - 1)?.startPage ?: 1,
              )
            }
          quranDao.insertSurahs(entities)
        }
        Result.success(QuranCatalog.all114Surahs)
      } catch (_: Exception) {
        Result.success(QuranCatalog.all114Surahs)
      }
    }

  suspend fun getSurahAyahs(
    surahNumber: Int,
    reciterId: String,
    tafsirEdition: String = "ar.muyassar",
    translationEdition: String = "en.sahih",
    forceRefresh: Boolean = false,
  ): Result<List<AyahItem>> =
    withContext(Dispatchers.IO) {
      try {
        val cached = quranDao.getAyahsBySurahOnce(surahNumber)
        val editionMatches =
          cached.isNotEmpty() &&
            cached.first().tafsirEdition == tafsirEdition &&
            cached.first().translationEdition == translationEdition &&
            cached.first().arabicClean.isNotBlank()
        if (editionMatches && !forceRefresh) {
          return@withContext Result.success(mapEntitiesToDomain(surahNumber, cached, reciterId))
        }

        val editions = "quran-uthmani,$tafsirEdition,$translationEdition"
        val response = api.getSurahMultiEdition(surahNumber, editions)
        val editionList = response.data ?: emptyList()
        val uthmani = editionList.getOrNull(0)?.ayahs.orEmpty()
        val tafsir = editionList.getOrNull(1)?.ayahs.orEmpty().associateBy { it.numberInSurah }
        val trans = editionList.getOrNull(2)?.ayahs.orEmpty().associateBy { it.numberInSurah }

        if (uthmani.isEmpty()) {
          return@withContext if (cached.isNotEmpty()) {
            Result.success(mapEntitiesToDomain(surahNumber, cached, reciterId))
          } else {
            Result.failure(IllegalStateException("Unable to load Surah $surahNumber"))
          }
        }

        val entities =
          uthmani.map { ayah ->
            AyahEntity(
              globalNumber = ayah.number,
              surahNumber = surahNumber,
              numberInSurah = ayah.numberInSurah,
              arabicUthmani = ayah.text,
              arabicClean = QuranCatalog.normalizeArabic(ayah.text),
              tafsirArabic = tafsir[ayah.numberInSurah]?.text ?: "",
              translationEnglish = trans[ayah.numberInSurah]?.text ?: "",
              tafsirEdition = tafsirEdition,
              translationEdition = translationEdition,
              juz = ayah.juz,
              page = ayah.page,
            )
          }
        quranDao.insertAyahs(entities)
        Result.success(mapEntitiesToDomain(surahNumber, entities, reciterId))
      } catch (e: Exception) {
        val cached = quranDao.getAyahsBySurahOnce(surahNumber)
        if (cached.isNotEmpty()) {
          Result.success(mapEntitiesToDomain(surahNumber, cached, reciterId))
        } else {
          Result.failure(e)
        }
      }
    }

  /**
   * Resolves the best playable audio plan for a reciter and Surah:
   * 1. Offline downloaded Surah MP3 (instant)
   * 2. Verified `audio-surah` MP3 stream (probing supported bitrates ordered by qualityTier)
   * 3. Fallback to Ayah-by-Ayah queue resolved directly from AlQuran Cloud audio edition API
   */
  suspend fun resolveSurahPlayback(
    surah: SurahSummary,
    reciter: ReciterInfo,
    qualityTier: com.example.core.AudioQualityTier = com.example.core.AudioQualityTier.HIGH,
  ): SurahPlaybackPlan =
    withContext(Dispatchers.IO) {
      val localPath = getLocalSurahAudioPath(reciter.id, surah.number)
      if (localPath != null) {
        return@withContext SurahPlaybackPlan.FullSurah(localFilePath = localPath, streamUrls = emptyList())
      }

      if (reciter.id !in unsupportedSurahStreamReciters) {
        val preferredBitrate = verifiedSurahBitrateCache["${reciter.id}_${qualityTier.id}"] ?: reciter.bitrate
        val candidates =
          ReciterAudioResolver.buildSurahCandidateUrls(
            reciterId = reciter.id,
            preferredBitrate = preferredBitrate,
            surahNumber = surah.number,
            qualityTier = qualityTier,
          )
        var reachableUrlsCount = 0
        for (url in candidates) {
          val probe = probeAudioUrl(url)
          if (probe == ProbeResult.AVAILABLE) {
            extractBitrateFromSurahUrl(url)?.let { verifiedSurahBitrateCache["${reciter.id}_${qualityTier.id}"] = it }
            val ordered = listOf(url) + candidates.filterNot { it == url }
            return@withContext SurahPlaybackPlan.FullSurah(localFilePath = null, streamUrls = ordered)
          } else if (probe == ProbeResult.NOT_FOUND) {
            reachableUrlsCount++
          }
        }
        // Only mark edition as missing audio-surah if CDN explicitly returned HTTP 404/410 for all bitrates
        if (reachableUrlsCount == candidates.size) {
          unsupportedSurahStreamReciters.add(reciter.id)
        }
      }

      val ayahQueueResult = resolveAyahQueueForSurah(surah.number, reciter, qualityTier = qualityTier)
      val ayahs = ayahQueueResult.getOrNull().orEmpty()
      if (ayahs.isNotEmpty()) {
        return@withContext SurahPlaybackPlan.AyahQueue(ayahs = ayahs)
      }

      val fallbackUrls =
        ReciterAudioResolver.buildSurahCandidateUrls(reciter.id, reciter.bitrate, surah.number, qualityTier)
      SurahPlaybackPlan.FullSurah(localFilePath = null, streamUrls = fallbackUrls)
    }

  /**
   * Resolves verified Ayah-by-Ayah audio URLs for the specified reciter using AlQuran Cloud audio
   * edition API or CDN bitrate probing, honoring AudioQualityTier.
   */
  suspend fun resolveAyahQueueForSurah(
    surahNumber: Int,
    reciter: ReciterInfo,
    existingAyahs: List<AyahItem> = emptyList(),
    qualityTier: com.example.core.AudioQualityTier = com.example.core.AudioQualityTier.HIGH,
  ): Result<List<AyahItem>> =
    withContext(Dispatchers.IO) {
      val baseAyahs =
        if (existingAyahs.isNotEmpty() && existingAyahs.first().surahNumber == surahNumber) {
          existingAyahs
        } else {
          getSurahAyahs(surahNumber, reciter.id).getOrNull().orEmpty()
        }

      val cacheKey = "${surahNumber}_${reciter.id}_${qualityTier.id}"
      val cachedMap = ayahAudioUrlCache[cacheKey]
      if (!cachedMap.isNullOrEmpty() && baseAyahs.isNotEmpty()) {
        val fallbackBr = verifiedAyahBitrateCache["${reciter.id}_${qualityTier.id}"] ?: qualityTier.preferredBitrates.first()
        return@withContext Result.success(
          baseAyahs.map { item ->
            item.copy(
              audioUrl =
                cachedMap[item.numberInSurah]
                  ?: buildAyahAudioUrl(reciter.id, item.globalNumber, fallbackBr)
            )
          }
        )
      }

      val apiAudioDtos =
        runCatching { api.getSurahByEdition(surahNumber, reciter.id).data?.ayahs.orEmpty() }
          .getOrNull()
          .orEmpty()

      if (apiAudioDtos.isNotEmpty()) {
        val preferredBr = qualityTier.preferredBitrates.firstOrNull() ?: reciter.bitrate
        val urlMap =
          apiAudioDtos.associate { dto ->
            dto.numberInSurah to
              if (qualityTier == com.example.core.AudioQualityTier.SAVER) {
                buildAyahAudioUrl(reciter.id, dto.number, "64")
              } else {
                ReciterAudioResolver.extractBestAyahUrl(dto, reciter.id, preferredBr)
              }
          }
        ayahAudioUrlCache[cacheKey] = urlMap

        if (baseAyahs.isNotEmpty()) {
          return@withContext Result.success(
            baseAyahs.map { item ->
              item.copy(audioUrl = urlMap[item.numberInSurah] ?: item.audioUrl)
            }
          )
        }

        val syntheticAyahs =
          apiAudioDtos.map { dto ->
            AyahItem(
              globalNumber = dto.number,
              surahNumber = surahNumber,
              numberInSurah = dto.numberInSurah,
              arabicUthmani = dto.text,
              tafsirArabic = "",
              translationEnglish = "",
              juz = dto.juz,
              page = dto.page,
              audioUrl = urlMap[dto.numberInSurah] ?: buildAyahAudioUrl(reciter.id, dto.number, preferredBr),
            )
          }
        return@withContext Result.success(syntheticAyahs)
      }

      if (baseAyahs.isEmpty()) {
        return@withContext Result.failure(IllegalStateException("Unable to load Surah $surahNumber audio"))
      }

      val bitrateKey = "${reciter.id}_${qualityTier.id}"
      val resolvedUrlForFirst =
        verifiedAyahBitrateCache[bitrateKey]?.let { br ->
          buildAyahAudioUrl(reciter.id, baseAyahs.first().globalNumber, br)
        }
          ?: run {
            val candidates =
              ReciterAudioResolver.buildAyahCandidateUrls(
                reciterId = reciter.id,
                preferredBitrate = reciter.bitrate,
                globalAyahNumber = baseAyahs.first().globalNumber,
                qualityTier = qualityTier,
              )
            candidates.firstOrNull { url -> probeAudioUrl(url) == ProbeResult.AVAILABLE }
          }

      val resolvedBitrate = resolvedUrlForFirst?.let { extractBitrateFromAyahUrl(it) }
      if (resolvedBitrate != null) {
        verifiedAyahBitrateCache[bitrateKey] = resolvedBitrate
      }
      val effectiveBitrate = resolvedBitrate ?: verifiedAyahBitrateCache[bitrateKey] ?: reciter.bitrate
      val remapped =
        baseAyahs.map { item ->
          item.copy(audioUrl = buildAyahAudioUrl(reciter.id, item.globalNumber, effectiveBitrate))
        }
      Result.success(remapped)
    }

  fun remapAyahsForReciter(ayahs: List<AyahItem>, reciterId: String): List<AyahItem> {
    if (ayahs.isEmpty()) return ayahs
    val surahNum = ayahs.first().surahNumber
    val cachedMap = ayahAudioUrlCache["${surahNum}_${reciterId}_HIGH"] ?: ayahAudioUrlCache["${surahNum}_${reciterId}"]
    val bitrate = verifiedAyahBitrateCache["${reciterId}_HIGH"] ?: verifiedAyahBitrateCache[reciterId] ?: "128"
    return ayahs.map { item ->
      item.copy(
        audioUrl = cachedMap?.get(item.numberInSurah) ?: buildAyahAudioUrl(reciterId, item.globalNumber, bitrate)
      )
    }
  }

  suspend fun fetchRecitersCatalog(): List<ReciterInfo> =
    withContext(Dispatchers.IO) {
      val downloadedIds =
        runCatching { downloadDao.observeDownloads().first().map { it.reciterId }.toSet() }
          .getOrDefault(emptySet())
      val curatedUpdated = curatedReciters.map { it.copy(isDownloaded = it.id in downloadedIds) }
      try {
        val response = api.getAudioEditions()
        val live =
          response.data
            .orEmpty()
            .filter { it.language == "ar" }
            .map { dto ->
              val existing = curatedUpdated.firstOrNull { it.id == dto.identifier }
              ReciterInfo(
                id = dto.identifier,
                nameArabic = dto.name,
                nameEnglish = dto.englishName,
                style = existing?.style ?: "Murattal",
                bitrate = existing?.bitrate ?: verifiedSurahBitrateCache[dto.identifier] ?: "128",
                isDownloaded = dto.identifier in downloadedIds,
              )
            }
        if (live.isNotEmpty()) {
          val curatedIds = curatedUpdated.map { it.id }.toSet()
          curatedUpdated + live.filterNot { it.id in curatedIds }
        } else {
          curatedUpdated
        }
      } catch (_: Exception) {
        curatedUpdated
      }
    }

  suspend fun searchQuran(query: String, reciterId: String): Result<List<AyahItem>> =
    withContext(Dispatchers.IO) {
      val trimmed = query.trim()
      if (trimmed.isBlank()) return@withContext Result.success(emptyList())
      val cleanArabic = QuranCatalog.normalizeArabic(trimmed)
      val hasArabicChars = trimmed.any { it in '\u0600'..'\u06FF' }

      try {
        val remoteMatches =
          if (hasArabicChars) {
            val simple =
              runCatching { api.searchQuran(cleanArabic.ifBlank { trimmed }, "quran-simple-clean") }
                .getOrNull()
                ?.data
                ?.matches
                .orEmpty()
            if (simple.isNotEmpty()) simple
            else {
              runCatching { api.searchQuran(trimmed, "quran-uthmani") }
                .getOrNull()
                ?.data
                ?.matches
                .orEmpty()
            }
          } else {
            runCatching { api.searchQuran(trimmed, "en.sahih") }
              .getOrNull()
              ?.data
              ?.matches
              .orEmpty()
          }

        if (remoteMatches.isNotEmpty()) {
          val bitrate = verifiedAyahBitrateCache[reciterId] ?: "128"
          val items =
            remoteMatches.take(40).map { match ->
              AyahItem(
                globalNumber = match.number,
                surahNumber = match.surah?.number ?: 1,
                numberInSurah = match.numberInSurah,
                arabicUthmani = match.text,
                tafsirArabic = match.surah?.name ?: "",
                translationEnglish = match.surah?.englishName ?: "",
                juz = 1,
                page = 1,
                audioUrl = buildAyahAudioUrl(reciterId, match.number, bitrate),
              )
            }
          return@withContext Result.success(items)
        }

        val localMatches =
          quranDao.searchCachedAyahs(
            cleanQuery = cleanArabic.ifBlank { trimmed },
            rawQuery = trimmed,
          )
        if (localMatches.isNotEmpty()) {
          return@withContext Result.success(localMatches.map { it.toDomain(reciterId) })
        }

        val surahMatches =
          QuranCatalog.all114Surahs
            .filter { s ->
              QuranCatalog.normalizeArabic(s.nameArabic).contains(cleanArabic, ignoreCase = true) ||
                s.nameEnglish.contains(trimmed, ignoreCase = true) ||
                s.englishTranslation.contains(trimmed, ignoreCase = true)
            }
            .take(10)
            .map { s ->
              AyahItem(
                globalNumber = s.number * 1000,
                surahNumber = s.number,
                numberInSurah = 1,
                arabicUthmani = s.nameArabic,
                tafsirArabic = "${s.nameArabic} • ${s.ayahCount} آية",
                translationEnglish = "${s.nameEnglish} (${s.englishTranslation})",
                juz = 1,
                page = s.startPage,
                audioUrl = buildAyahAudioUrl(reciterId, s.number),
              )
            }
        Result.success(surahMatches)
      } catch (e: Exception) {
        val localMatches =
          quranDao.searchCachedAyahs(
            cleanQuery = cleanArabic.ifBlank { trimmed },
            rawQuery = trimmed,
          )
        if (localMatches.isNotEmpty()) {
          Result.success(localMatches.map { it.toDomain(reciterId) })
        } else {
          Result.failure(e)
        }
      }
    }

  suspend fun getJuzSurahStart(juzNumber: Int): Result<Pair<Int, Int>> =
    withContext(Dispatchers.IO) {
      val clamped = juzNumber.coerceIn(1, 30)
      val cached = quranDao.getAyahsByJuz(clamped).firstOrNull()
      if (cached != null) {
        return@withContext Result.success(cached.surahNumber to cached.numberInSurah)
      }
      try {
        val res = api.getJuz(clamped)
        val first = res.data?.ayahs?.firstOrNull()
        val surah = first?.surah?.number ?: QuranCatalog.juzStartSurah(clamped)
        val ayah = first?.numberInSurah ?: 1
        Result.success(surah to ayah)
      } catch (_: Exception) {
        Result.success(QuranCatalog.juzStartSurah(clamped) to 1)
      }
    }

  suspend fun getPageSurahStart(pageNumber: Int): Result<Pair<Int, Int>> =
    withContext(Dispatchers.IO) {
      val clamped = pageNumber.coerceIn(1, 604)
      val cached = quranDao.getAyahsByPage(clamped).firstOrNull()
      if (cached != null) return@withContext Result.success(cached.surahNumber to cached.numberInSurah)
      try {
        val res = api.getPage(clamped)
        val first = res.data?.ayahs?.firstOrNull()
        val surah = first?.surah?.number ?: QuranCatalog.findSurahForPage(clamped)
        val ayah = first?.numberInSurah ?: 1
        Result.success(surah to ayah)
      } catch (_: Exception) {
        Result.success(QuranCatalog.findSurahForPage(clamped) to 1)
      }
    }

  /**
   * Downloads a complete Surah recitation MP3 atomically via `.tmp` with bitrate fallback and MIME validation.
   */
  suspend fun downloadSurahAudio(
    reciter: ReciterInfo,
    surah: SurahSummary,
    onProgress: (Float) -> Unit = {},
  ): Result<DownloadedRecitationEntity> =
    withContext(Dispatchers.IO) {
      val dir = File(context.filesDir, "recitations/${reciter.id}")
      if (!dir.exists()) dir.mkdirs()
      val outFile = File(dir, "surah_${surah.number}.mp3")
      val tmpFile = File(dir, "surah_${surah.number}.mp3.tmp")

      try {
        val preferred = verifiedSurahBitrateCache[reciter.id] ?: reciter.bitrate
        val candidateUrls = ReciterAudioResolver.buildSurahCandidateUrls(reciter.id, preferred, surah.number)
        var lastError: Exception? = null
        var downloaded = false

        for (remoteUrl in candidateUrls) {
          val request = Request.Builder().url(remoteUrl).build()
          try {
            NetworkModule.okHttpClient.newCall(request).execute().use { response ->
              if (!response.isSuccessful) {
                lastError = IllegalStateException("HTTP ${response.code}")
                return@use
              }
              if (!ReciterAudioResolver.isAudioContentType(response.header("Content-Type"))) {
                lastError = IllegalStateException("Invalid audio content type")
                return@use
              }
              val body = response.body ?: return@use
              val totalBytes = body.contentLength()
              var bytesCopied = 0L
              body.byteStream().use { input ->
                tmpFile.outputStream().use { output ->
                  val buffer = ByteArray(8192)
                  var read = input.read(buffer)
                  while (read >= 0) {
                    output.write(buffer, 0, read)
                    bytesCopied += read
                    if (totalBytes > 0) {
                      onProgress((bytesCopied.toFloat() / totalBytes.toFloat()).coerceIn(0f, 0.99f))
                    }
                    read = input.read(buffer)
                  }
                  output.flush()
                }
              }
              if (tmpFile.exists() && tmpFile.length() > 1024L) {
                if (outFile.exists()) outFile.delete()
                tmpFile.renameTo(outFile)
                extractBitrateFromSurahUrl(remoteUrl)?.let { verifiedSurahBitrateCache[reciter.id] = it }
                downloaded = true
              } else {
                tmpFile.delete()
              }
            }
          } catch (e: Exception) {
            lastError = e
            tmpFile.delete()
          }
          if (downloaded) break
        }

        if (!downloaded || !outFile.exists() || outFile.length() == 0L) {
          tmpFile.delete()
          return@withContext Result.failure(lastError ?: IllegalStateException("Audio download unavailable for this reciter"))
        }

        val entity =
          DownloadedRecitationEntity(
            key = "${reciter.id}_${surah.number}",
            reciterId = reciter.id,
            reciterName = reciter.nameArabic,
            surahNumber = surah.number,
            surahName = surah.nameArabic,
            localFilePath = outFile.absolutePath,
            fileSizeBytes = outFile.length(),
            downloadedAtMs = System.currentTimeMillis(),
          )
        downloadDao.upsertDownload(entity)
        onProgress(1f)
        Result.success(entity)
      } catch (e: Exception) {
        tmpFile.delete()
        Result.failure(e)
      }
    }

  suspend fun getLocalSurahAudioPath(reciterId: String, surahNumber: Int): String? =
    withContext(Dispatchers.IO) {
      val record = downloadDao.getDownload("${reciterId}_$surahNumber")
      if (record != null && File(record.localFilePath).exists()) record.localFilePath else null
    }

  suspend fun deleteDownloadedAudio(key: String) =
    withContext(Dispatchers.IO) {
      val record = downloadDao.getDownload(key)
      if (record != null) {
        File(record.localFilePath).delete()
        downloadDao.deleteDownload(key)
      }
    }

  fun buildAyahAudioUrl(reciterId: String, globalAyahNumber: Int, bitrate: String = "128"): String {
    val cleanBitrate = bitrate.ifBlank { "128" }
    return "https://cdn.islamic.network/quran/audio/$cleanBitrate/$reciterId/$globalAyahNumber.mp3"
  }

  fun buildSurahAudioUrl(reciterId: String, surahNumber: Int, bitrate: String = "128"): String {
    val cleanBitrate = bitrate.ifBlank { "128" }
    return "https://cdn.islamic.network/quran/audio-surah/$cleanBitrate/$reciterId/$surahNumber.mp3"
  }

  private enum class ProbeResult {
    AVAILABLE,
    NOT_FOUND,
    NETWORK_ERROR,
  }

  private fun probeAudioUrl(url: String): ProbeResult {
    val headRequest = Request.Builder().url(url).head().build()
    try {
      NetworkModule.okHttpClient.newCall(headRequest).execute().use { res ->
        if (res.isSuccessful && ReciterAudioResolver.isAudioContentType(res.header("Content-Type"))) {
          return ProbeResult.AVAILABLE
        }
        if (res.code == 404 || res.code == 410 || res.code == 403) {
          return ProbeResult.NOT_FOUND
        }
        if (res.code == 405) {
          val rangeRequest = Request.Builder().url(url).header("Range", "bytes=0-1").get().build()
          NetworkModule.okHttpClient.newCall(rangeRequest).execute().use { rangeRes ->
            return when {
              rangeRes.isSuccessful && ReciterAudioResolver.isAudioContentType(rangeRes.header("Content-Type")) ->
                ProbeResult.AVAILABLE
              rangeRes.code == 404 || rangeRes.code == 410 || rangeRes.code == 403 -> ProbeResult.NOT_FOUND
              else -> ProbeResult.NETWORK_ERROR
            }
          }
        }
        return ProbeResult.NETWORK_ERROR
      }
    } catch (_: Exception) {
      return ProbeResult.NETWORK_ERROR
    }
  }

  private fun extractBitrateFromSurahUrl(url: String): String? {
    val match = Regex("/audio-surah/(\\d+)/").find(url)
    return match?.groupValues?.getOrNull(1)
  }

  private fun extractBitrateFromAyahUrl(url: String): String? {
    val match = Regex("/audio/(\\d+)/").find(url)
    return match?.groupValues?.getOrNull(1)
  }

  private fun mapEntitiesToDomain(
    surahNumber: Int,
    entities: List<AyahEntity>,
    reciterId: String,
  ): List<AyahItem> {
    val cachedMap = ayahAudioUrlCache["${surahNumber}_${reciterId}"]
    val bitrate = verifiedAyahBitrateCache[reciterId] ?: "128"
    return entities.map { entity ->
      val domain = entity.toDomain(reciterId, bitrate)
      val cachedUrl = cachedMap?.get(entity.numberInSurah)
      if (cachedUrl != null) domain.copy(audioUrl = cachedUrl) else domain
    }
  }

  private fun AyahEntity.toDomain(reciterId: String, bitrate: String = "128"): AyahItem =
    AyahItem(
      globalNumber = globalNumber,
      surahNumber = surahNumber,
      numberInSurah = numberInSurah,
      arabicUthmani = arabicUthmani,
      tafsirArabic = tafsirArabic,
      translationEnglish = translationEnglish,
      juz = juz,
      page = page,
      audioUrl = buildAyahAudioUrl(reciterId, globalNumber, bitrate),
    )
}
