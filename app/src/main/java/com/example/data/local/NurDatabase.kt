package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
  entities =
    [
      SurahEntity::class,
      AyahEntity::class,
      DownloadedRecitationEntity::class,
      CachedPrayerEntity::class,
      BookmarkEntity::class,
      WorshipLogEntity::class,
      FavoriteCityEntity::class,
      ImportedApkEntity::class,
      ProjectSnapshotEntity::class,
      BackupRecordEntity::class,
      BuildReleaseRecordEntity::class,
      AiChatSessionEntity::class,
      AiChatMessageEntity::class,
      HifzProgressEntity::class,
      DailyReadingGoalEntity::class,
      ApiEventLogEntity::class,
      SystemDiagnosticEntity::class,
      AppUpdateRecordEntity::class,
    ],
  version = 5,
  exportSchema = false,
)
abstract class NurDatabase : RoomDatabase() {
  abstract fun quranDao(): QuranDao

  abstract fun downloadDao(): DownloadDao

  abstract fun prayerCacheDao(): PrayerCacheDao

  abstract fun userLocalDao(): UserLocalDao

  abstract fun studioDao(): StudioDao

  abstract fun aiChatDao(): AiChatDao

  abstract fun hifzAndGoalDao(): HifzAndGoalDao

  abstract fun systemOperationsDao(): SystemOperationsDao

  companion object {
    @Volatile private var INSTANCE: NurDatabase? = null

    /**
     * Non-destructive v4 -> v5 migration preserving all existing bookmarks, worship logs,
     * downloaded recitations, favorite cities, cached ayahs, and Studio workspace history.
     */
    val MIGRATION_4_5: Migration =
      object : Migration(4, 5) {
        override fun migrate(db: SupportSQLiteDatabase) {
          db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS ai_chat_sessions (
              id TEXT NOT NULL PRIMARY KEY,
              title TEXT NOT NULL,
              topicTag TEXT NOT NULL,
              messageCount INTEGER NOT NULL,
              createdAtMs INTEGER NOT NULL,
              updatedAtMs INTEGER NOT NULL
            )
            """.trimIndent()
          )
          db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS ai_chat_messages (
              id TEXT NOT NULL PRIMARY KEY,
              sessionId TEXT NOT NULL,
              isUser INTEGER NOT NULL,
              text TEXT NOT NULL,
              arabicQuote TEXT NOT NULL,
              sourcesJson TEXT NOT NULL,
              followUpsJson TEXT NOT NULL,
              modelUsed TEXT NOT NULL,
              createdAtMs INTEGER NOT NULL
            )
            """.trimIndent()
          )
          db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS hifz_progress (
              surahNumber INTEGER NOT NULL PRIMARY KEY,
              memorizedAyahs INTEGER NOT NULL,
              totalAyahs INTEGER NOT NULL,
              revisionCount INTEGER NOT NULL,
              masteryPercent INTEGER NOT NULL,
              lastReviewedMs INTEGER NOT NULL,
              nextReviewMs INTEGER NOT NULL,
              notes TEXT NOT NULL
            )
            """.trimIndent()
          )
          db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS daily_reading_goals (
              dateKey TEXT NOT NULL PRIMARY KEY,
              pagesRead INTEGER NOT NULL,
              goalPages INTEGER NOT NULL,
              minutesSpent INTEGER NOT NULL,
              updatedAtMs INTEGER NOT NULL
            )
            """.trimIndent()
          )
          db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS api_event_logs (
              id TEXT NOT NULL PRIMARY KEY,
              serviceId TEXT NOT NULL,
              providerName TEXT NOT NULL,
              endpoint TEXT NOT NULL,
              statusCode INTEGER NOT NULL,
              latencyMs INTEGER NOT NULL,
              success INTEGER NOT NULL,
              errorMessage TEXT NOT NULL,
              timestampMs INTEGER NOT NULL
            )
            """.trimIndent()
          )
          db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS system_diagnostics (
              id TEXT NOT NULL PRIMARY KEY,
              category TEXT NOT NULL,
              severity TEXT NOT NULL,
              message TEXT NOT NULL,
              stackTrace TEXT NOT NULL,
              createdAtMs INTEGER NOT NULL
            )
            """.trimIndent()
          )
          db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS app_update_records (
              id TEXT NOT NULL PRIMARY KEY,
              versionName TEXT NOT NULL,
              versionCode INTEGER NOT NULL,
              status TEXT NOT NULL,
              sha256 TEXT NOT NULL,
              signerSha256 TEXT NOT NULL,
              fileSizeBytes INTEGER NOT NULL,
              changelogAr TEXT NOT NULL,
              changelogEn TEXT NOT NULL,
              artifactPath TEXT NOT NULL,
              verifiedAtMs INTEGER NOT NULL
            )
            """.trimIndent()
          )
        }
      }

    fun getInstance(context: Context): NurDatabase {
      return INSTANCE
        ?: synchronized(this) {
          INSTANCE
            ?: Room.databaseBuilder(
                context.applicationContext,
                NurDatabase::class.java,
                "nur_offline_db",
              )
              .addMigrations(MIGRATION_4_5)
              .build()
              .also { INSTANCE = it }
        }
    }
  }
}
