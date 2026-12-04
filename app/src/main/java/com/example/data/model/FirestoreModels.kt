package com.example.data.model

data class UserProfile(
  val id: String = "",
  val userId: String = "",
  val displayName: String = "",
  val email: String = "",
  val photoUrl: String? = null,
  val role: String = "user",
  val language: String = "ar",
  val themeMode: String = "dark",
  val preferredReciterId: String = "ar.alafasy",
  val calculationMethod: String = "UMM_AL_QURA",
  val khatmahPage: Long = 1L,
  val totalTasbihCount: Long = 0L,
  val quranPagesRead: Long = 0L,
)

data class QuranBookmark(
  val id: String = "",
  val userId: String = "",
  val surahNumber: Long = 1L,
  val ayahNumber: Long = 1L,
  val surahName: String = "",
  val ayahText: String = "",
  val note: String = "",
)

data class WorshipLog(
  val id: String = "",
  val userId: String = "",
  val dateKey: String = "",
  val fajr: Boolean = false,
  val dhuhr: Boolean = false,
  val asr: Boolean = false,
  val maghrib: Boolean = false,
  val isha: Boolean = false,
  val morningAdhkar: Boolean = false,
  val eveningAdhkar: Boolean = false,
  val fasting: Boolean = false,
  val quranPagesRead: Long = 0L,
  val tasbihCount: Long = 0L,
)

data class FavoriteCityDoc(
  val id: String = "",
  val userId: String = "",
  val cityId: String = "",
  val cityName: String = "",
  val country: String = "",
  val zoneId: String = "",
  val latitude: Double = 0.0,
  val longitude: Double = 0.0,
)

data class ManagedContent(
  val id: String = "",
  val contentType: String = "article",
  val title: String = "",
  val subtitle: String = "",
  val body: String = "",
  val source: String = "",
  val active: Boolean = true,
)

data class ManagedNotification(
  val id: String = "",
  val title: String = "",
  val body: String = "",
  val category: String = "general",
  val active: Boolean = true,
)
