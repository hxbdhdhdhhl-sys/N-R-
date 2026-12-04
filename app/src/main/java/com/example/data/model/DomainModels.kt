package com.example.data.model

data class SurahSummary(
  val number: Int,
  val nameArabic: String,
  val nameEnglish: String,
  val englishTranslation: String,
  val revelationType: String,
  val ayahCount: Int,
  val startPage: Int = 1,
)

data class AyahItem(
  val globalNumber: Int,
  val surahNumber: Int,
  val numberInSurah: Int,
  val arabicUthmani: String,
  val tafsirArabic: String,
  val translationEnglish: String,
  val juz: Int,
  val page: Int,
  val audioUrl: String,
)

data class ReciterInfo(
  val id: String,
  val nameArabic: String,
  val nameEnglish: String,
  val style: String,
  val bitrate: String = "128",
  val isDownloaded: Boolean = false,
)

data class WorldCity(
  val id: String,
  val nameAr: String,
  val nameEn: String,
  val countryAr: String,
  val countryEn: String,
  val zoneId: String,
  val latitude: Double,
  val longitude: Double,
)

data class WorldCityClock(
  val city: WorldCity,
  val formattedTime: String,
  val formattedSeconds: String,
  val localDateText: String,
  val hijriDateText: String,
  val utcOffsetLabel: String,
  val diffFromLocalHours: String,
  val dstActive: Boolean,
  val sunriseText: String,
  val sunsetText: String,
  val isDaylight: Boolean,
  val isFavorite: Boolean,
)

enum class ClockSyncStatus {
  SYNCED,
  SYNCING,
  OFFLINE_CACHED,
}

enum class PrayerCalcMethod(
  val id: String,
  val nameAr: String,
  val nameEn: String,
  val fajrAngle: Double,
  val ishaAngle: Double,
  val ishaFixedMinutes: Int? = null,
  val aladhanMethodId: Int,
) {
  UMM_AL_QURA("UMM_AL_QURA", "أم القرى (مكة)", "Umm al-Qura (Makkah)", 18.5, 0.0, 90, 4),
  MWL("MWL", "رابطة العالم الإسلامي", "Muslim World League", 18.0, 17.0, null, 3),
  ISNA("ISNA", "أمريكا الشمالية (ISNA)", "ISNA (North America)", 15.0, 15.0, null, 2),
  EGYPT("EGYPT", "الهيئة المصرية العامة", "Egyptian General Authority", 19.5, 17.5, null, 5),
  KARACHI("KARACHI", "جامعة كراتشي", "Univ. of Islamic Sciences, Karachi", 18.0, 18.0, null, 1),
  DIYANET("DIYANET", "رئاسة الشؤون الدينية (تركيا)", "Diyanet (Turkey)", 18.0, 17.0, null, 13),
  SINGAPORE("SINGAPORE", "سنغافورة / ماليزيا", "Singapore / JAKIM", 20.0, 18.0, null, 11),
}

enum class AsrMethod(val id: String, val nameAr: String, val nameEn: String, val factor: Int) {
  SHAFI("SHAFI", "الجمهور (الشافعي والمالكي والحنبلي)", "Standard (Shafi, Maliki, Hanbali)", 1),
  HANAFI("HANAFI", "المذهب الحنفي", "Hanafi", 2),
}

data class PrayerDayTimes(
  val dateLabel: String,
  val hijriLabel: String,
  val cityName: String,
  val imsak: String,
  val fajr: String,
  val sunrise: String,
  val dhuhr: String,
  val asr: String,
  val maghrib: String,
  val isha: String,
  val imsakEpochMs: Long,
  val fajrEpochMs: Long,
  val sunriseEpochMs: Long,
  val dhuhrEpochMs: Long,
  val asrEpochMs: Long,
  val maghribEpochMs: Long,
  val ishaEpochMs: Long,
  val nextPrayerNameAr: String,
  val nextPrayerNameEn: String,
  val nextPrayerTime: String,
  val countdownText: String,
  val sourceLabel: String,
)

data class HijriDayCell(
  val hijriDay: Int,
  val hijriMonth: Int,
  val hijriYear: Int,
  val gregorianDay: Int,
  val gregorianMonth: Int,
  val gregorianYear: Int,
  val isCurrentMonth: Boolean,
  val isToday: Boolean,
  val occasionAr: String? = null,
  val occasionEn: String? = null,
)

data class IslamicOccasion(
  val hijriMonth: Int,
  val hijriDay: Int,
  val titleAr: String,
  val titleEn: String,
  val descriptionAr: String,
  val descriptionEn: String,
)

data class DhikrItem(
  val id: String,
  val category: String, // morning, evening, prayer, sleep
  val textArabic: String,
  val transliteration: String,
  val translationEn: String,
  val targetCount: Int,
  val reference: String,
)

data class NameOfAllah(
  val number: Int,
  val arabic: String,
  val transliteration: String,
  val meaningEn: String,
  val explanationAr: String,
  val explanationEn: String,
)

data class DuaItem(
  val id: String,
  val titleAr: String,
  val titleEn: String,
  val arabic: String,
  val translationEn: String,
  val reference: String,
)

data class HadithItem(
  val id: String,
  val collectionAr: String,
  val collectionEn: String,
  val narratorAr: String,
  val narratorEn: String,
  val textArabic: String,
  val textEnglish: String,
  val reference: String,
  val grade: String,
)

enum class AiScholarFocus(val id: String, val labelAr: String, val labelEn: String) {
  ALL("ALL", "شامل", "All Topics"),
  QURAN("QURAN", "البحث بالقرآن", "Quran Search"),
  TAFSIR("TAFSIR", "التفسير المعتمد", "Tafsir"),
  HADITH("HADITH", "الأحاديث الموثوقة", "Hadith"),
  WORSHIP("WORSHIP", "فقه العبادات", "Worship"),
}

data class AiSourceCitation(
  val title: String,
  val reference: String,
  val type: String,
  val url: String = "",
)

data class AiScholarResponse(
  val answer: String,
  val arabicQuote: String,
  val sources: List<AiSourceCitation>,
  val followUpSuggestions: List<String>,
  val modelUsed: String = "gemini-4-hydrogen",
)

data class ChatTurn(
  val id: String,
  val isUser: Boolean,
  val text: String,
  val arabicQuote: String = "",
  val sources: List<AiSourceCitation> = emptyList(),
  val followUps: List<String> = emptyList(),
  val modelUsed: String = "",
  val createdAtMs: Long = System.currentTimeMillis(),
)

object CitationUrlResolver {
  private val surahAyahRegex = Regex("(\\d{1,3})\\s*[:/]\\s*(\\d{1,3})")

  fun resolveUrl(type: String, title: String, reference: String, providedUrl: String?): String {
    val cleanProvided = providedUrl?.trim().orEmpty()
    if (cleanProvided.startsWith("https://", ignoreCase = true)) {
      return cleanProvided
    }
    val match = surahAyahRegex.find(reference)
    if ((type.equals("Quran", ignoreCase = true) || type.equals("Tafsir", ignoreCase = true)) && match != null) {
      val s = match.groupValues[1].toIntOrNull()?.coerceIn(1, 114) ?: 1
      val a = match.groupValues[2].toIntOrNull()?.coerceAtLeast(1) ?: 1
      return if (type.equals("Tafsir", ignoreCase = true)) {
        "https://quran.com/$s:$a/tafsirs"
      } else {
        "https://quran.com/$s/$a"
      }
    }
    if (type.equals("Hadith", ignoreCase = true)) {
      val lower = "$title $reference".lowercase()
      return when {
        "nawawi" in lower || "النووية" in lower -> "https://sunnah.com/nawawi40"
        "muslim" in lower || "مسلم" in lower -> "https://sunnah.com/muslim"
        "bukhari" in lower || "البخاري" in lower -> "https://sunnah.com/bukhari"
        "riyad" in lower || "الصالحين" in lower -> "https://sunnah.com/riyadussalihin"
        else -> "https://sunnah.com/search?q=${java.net.URLEncoder.encode(reference.ifBlank { title }, "UTF-8")}"
      }
    }
    return "https://quran.com/search?q=${java.net.URLEncoder.encode(reference.ifBlank { title }, "UTF-8")}"
  }
}
