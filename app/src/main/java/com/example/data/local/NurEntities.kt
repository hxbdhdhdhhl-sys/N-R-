package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "surahs")
data class SurahEntity(
  @PrimaryKey val number: Int,
  val nameArabic: String,
  val nameEnglish: String,
  val englishTranslation: String,
  val revelationType: String,
  val ayahCount: Int,
  val startPage: Int,
)

@Entity(tableName = "ayahs")
data class AyahEntity(
  @PrimaryKey val globalNumber: Int,
  val surahNumber: Int,
  val numberInSurah: Int,
  val arabicUthmani: String,
  val arabicClean: String = "",
  val tafsirArabic: String,
  val translationEnglish: String,
  val tafsirEdition: String = "ar.muyassar",
  val translationEdition: String = "en.sahih",
  val juz: Int,
  val page: Int,
)

@Entity(tableName = "downloaded_recitations")
data class DownloadedRecitationEntity(
  @PrimaryKey val key: String, // "{reciterId}_{surahNumber}"
  val reciterId: String,
  val reciterName: String,
  val surahNumber: Int,
  val surahName: String,
  val localFilePath: String,
  val fileSizeBytes: Long,
  val downloadedAtMs: Long,
)

@Entity(tableName = "cached_prayer_times")
data class CachedPrayerEntity(
  @PrimaryKey val cacheKey: String, // "{cityId}_{dateKey}_{methodId}_{asrId}"
  val dateKey: String,
  val cityName: String,
  val fajr: String,
  val sunrise: String,
  val dhuhr: String,
  val asr: String,
  val maghrib: String,
  val isha: String,
  val updatedAtMs: Long,
)

@Entity(tableName = "local_bookmarks")
data class BookmarkEntity(
  @PrimaryKey val id: String, // "bm_{surah}_{ayah}"
  val surahNumber: Int,
  val ayahNumber: Int,
  val surahName: String,
  val ayahText: String,
  val note: String,
  val createdAtMs: Long,
)

@Entity(tableName = "local_worship_logs")
data class WorshipLogEntity(
  @PrimaryKey val dateKey: String, // "yyyy-MM-dd"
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
  val updatedAtMs: Long = 0L,
)

@Entity(tableName = "local_favorite_cities")
data class FavoriteCityEntity(
  @PrimaryKey val cityId: String,
  val cityName: String,
  val country: String,
  val zoneId: String,
  val latitude: Double,
  val longitude: Double,
  val createdAtMs: Long,
)

@Entity(tableName = "studio_imported_apks")
data class ImportedApkEntity(
  @PrimaryKey val id: String,
  val fileName: String,
  val vaultedPath: String,
  val sha256: String,
  val md5: String,
  val fileSizeBytes: Long,
  val appName: String,
  val packageName: String,
  val versionName: String,
  val versionCode: Long,
  val minSdk: Int,
  val targetSdk: Int,
  val permissionsJoined: String,
  val activitiesCount: Int,
  val servicesCount: Int,
  val dexCount: Int,
  val abiListJoined: String,
  val signingCertSubject: String,
  val signingCertIssuer: String,
  val signingCertSha256: String,
  val signingAlgorithm: String,
  val validFrom: String,
  val validTo: String,
  val isDebugSigned: Boolean,
  val integrityPassed: Boolean,
  val integrityNotes: String,
  val isOriginalPreserved: Boolean,
  val isSelfApp: Boolean,
  val importedAtMs: Long,
)

@Entity(tableName = "studio_project_snapshots")
data class ProjectSnapshotEntity(
  @PrimaryKey val id: String,
  val versionTag: String,
  val message: String,
  val snapshotDirPath: String,
  val fileCount: Int,
  val totalBytes: Long,
  val treeSha256: String,
  val parentSnapshotId: String,
  val createdAtMs: Long,
)

@Entity(tableName = "studio_file_backups")
data class BackupRecordEntity(
  @PrimaryKey val id: String,
  val originalRelativePath: String,
  val backupFilePath: String,
  val reason: String,
  val sizeBytes: Long,
  val sha256: String,
  val createdAtMs: Long,
)

@Entity(tableName = "studio_build_releases")
data class BuildReleaseRecordEntity(
  @PrimaryKey val id: String,
  val versionName: String,
  val versionCode: Int,
  val buildMode: String, // DEBUG / RELEASE
  val status: String, // SUCCESS / FAILED
  val errorsCount: Int,
  val warningsCount: Int,
  val summary: String,
  val outputArtifactPath: String,
  val outputArtifactName: String,
  val outputType: String, // GRADLE_BUNDLE_ZIP / SIGNED_APK_EXPORT
  val signingAlias: String,
  val artifactSha256: String,
  val logsText: String,
  val createdAtMs: Long,
)

@Entity(tableName = "ai_chat_sessions")
data class AiChatSessionEntity(
  @PrimaryKey val id: String,
  val title: String,
  val topicTag: String,
  val messageCount: Int,
  val createdAtMs: Long,
  val updatedAtMs: Long,
)

@Entity(tableName = "ai_chat_messages")
data class AiChatMessageEntity(
  @PrimaryKey val id: String,
  val sessionId: String,
  val isUser: Boolean,
  val text: String,
  val arabicQuote: String,
  val sourcesJson: String,
  val followUpsJson: String,
  val modelUsed: String,
  val createdAtMs: Long,
)

@Entity(tableName = "hifz_progress")
data class HifzProgressEntity(
  @PrimaryKey val surahNumber: Int,
  val memorizedAyahs: Int,
  val totalAyahs: Int,
  val revisionCount: Int,
  val masteryPercent: Int,
  val lastReviewedMs: Long,
  val nextReviewMs: Long,
  val notes: String,
)

@Entity(tableName = "daily_reading_goals")
data class DailyReadingGoalEntity(
  @PrimaryKey val dateKey: String,
  val pagesRead: Int,
  val goalPages: Int,
  val minutesSpent: Int,
  val updatedAtMs: Long,
)

@Entity(tableName = "api_event_logs")
data class ApiEventLogEntity(
  @PrimaryKey val id: String,
  val serviceId: String,
  val providerName: String,
  val endpoint: String,
  val statusCode: Int,
  val latencyMs: Long,
  val success: Boolean,
  val errorMessage: String,
  val timestampMs: Long,
)

@Entity(tableName = "system_diagnostics")
data class SystemDiagnosticEntity(
  @PrimaryKey val id: String,
  val category: String, // CRASH / AUDIO / API / DB / UPDATE / SYNC
  val severity: String, // INFO / WARN / ERROR / FATAL
  val message: String,
  val stackTrace: String,
  val createdAtMs: Long,
)

@Entity(tableName = "app_update_records")
data class AppUpdateRecordEntity(
  @PrimaryKey val id: String,
  val versionName: String,
  val versionCode: Int,
  val status: String, // AVAILABLE / VERIFIED / INSTALLED / ROLLED_BACK / REJECTED
  val sha256: String,
  val signerSha256: String,
  val fileSizeBytes: Long,
  val changelogAr: String,
  val changelogEn: String,
  val artifactPath: String,
  val verifiedAtMs: Long,
)
