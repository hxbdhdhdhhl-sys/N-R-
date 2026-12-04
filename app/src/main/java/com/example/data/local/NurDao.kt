package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface QuranDao {
  @Query("SELECT * FROM surahs ORDER BY number ASC")
  fun observeSurahs(): Flow<List<SurahEntity>>

  @Query("SELECT * FROM surahs ORDER BY number ASC")
  suspend fun getSurahsOnce(): List<SurahEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertSurahs(surahs: List<SurahEntity>)

  @Query("SELECT * FROM ayahs WHERE surahNumber = :surahNumber ORDER BY numberInSurah ASC")
  fun observeAyahsBySurah(surahNumber: Int): Flow<List<AyahEntity>>

  @Query("SELECT * FROM ayahs WHERE surahNumber = :surahNumber ORDER BY numberInSurah ASC")
  suspend fun getAyahsBySurahOnce(surahNumber: Int): List<AyahEntity>

  @Query("SELECT * FROM ayahs WHERE juz = :juzNumber ORDER BY globalNumber ASC")
  suspend fun getAyahsByJuz(juzNumber: Int): List<AyahEntity>

  @Query("SELECT * FROM ayahs WHERE page = :pageNumber ORDER BY globalNumber ASC")
  suspend fun getAyahsByPage(pageNumber: Int): List<AyahEntity>

  @Query("SELECT COUNT(*) FROM ayahs")
  suspend fun countCachedAyahs(): Int

  @Query(
    "SELECT * FROM ayahs WHERE arabicClean LIKE '%' || :cleanQuery || '%' OR arabicUthmani LIKE '%' || :rawQuery || '%' OR LOWER(translationEnglish) LIKE '%' || LOWER(:rawQuery) || '%' OR tafsirArabic LIKE '%' || :rawQuery || '%' LIMIT 50"
  )
  suspend fun searchCachedAyahs(cleanQuery: String, rawQuery: String): List<AyahEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertAyahs(ayahs: List<AyahEntity>)
}

@Dao
interface DownloadDao {
  @Query("SELECT * FROM downloaded_recitations ORDER BY downloadedAtMs DESC")
  fun observeDownloads(): Flow<List<DownloadedRecitationEntity>>

  @Query("SELECT * FROM downloaded_recitations WHERE `key` = :key LIMIT 1")
  suspend fun getDownload(key: String): DownloadedRecitationEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertDownload(download: DownloadedRecitationEntity)

  @Query("DELETE FROM downloaded_recitations WHERE `key` = :key")
  suspend fun deleteDownload(key: String)
}

@Dao
interface PrayerCacheDao {
  @Query("SELECT * FROM cached_prayer_times WHERE cacheKey = :cacheKey LIMIT 1")
  suspend fun getCachedPrayer(cacheKey: String): CachedPrayerEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertPrayer(prayer: CachedPrayerEntity)

  @Query("DELETE FROM cached_prayer_times")
  suspend fun clearAll()
}

@Dao
interface UserLocalDao {
  @Query("SELECT * FROM local_bookmarks ORDER BY createdAtMs DESC")
  fun observeBookmarks(): Flow<List<BookmarkEntity>>

  @Query("SELECT * FROM local_bookmarks ORDER BY createdAtMs DESC")
  suspend fun getBookmarksOnce(): List<BookmarkEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertBookmark(bookmark: BookmarkEntity)

  @Query("DELETE FROM local_bookmarks WHERE id = :id")
  suspend fun deleteBookmark(id: String)

  @Query("SELECT * FROM local_worship_logs ORDER BY dateKey DESC LIMIT 30")
  fun observeWorshipLogs(): Flow<List<WorshipLogEntity>>

  @Query("SELECT * FROM local_worship_logs WHERE dateKey = :dateKey LIMIT 1")
  suspend fun getWorshipLog(dateKey: String): WorshipLogEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertWorshipLog(log: WorshipLogEntity)

  @Query("SELECT * FROM local_favorite_cities ORDER BY createdAtMs DESC")
  fun observeFavoriteCities(): Flow<List<FavoriteCityEntity>>

  @Query("SELECT * FROM local_favorite_cities ORDER BY createdAtMs DESC")
  suspend fun getFavoriteCitiesOnce(): List<FavoriteCityEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertFavoriteCity(city: FavoriteCityEntity)

  @Query("DELETE FROM local_favorite_cities WHERE cityId = :cityId")
  suspend fun deleteFavoriteCity(cityId: String)
}

@Dao
interface StudioDao {
  @Query("SELECT * FROM studio_imported_apks ORDER BY importedAtMs DESC")
  fun observeImportedApks(): Flow<List<ImportedApkEntity>>

  @Query("SELECT * FROM studio_imported_apks WHERE id = :id LIMIT 1")
  suspend fun getApkById(id: String): ImportedApkEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertApk(apk: ImportedApkEntity)

  @Query("DELETE FROM studio_imported_apks WHERE id = :id")
  suspend fun deleteApk(id: String)

  @Query("SELECT * FROM studio_project_snapshots ORDER BY createdAtMs DESC")
  fun observeSnapshots(): Flow<List<ProjectSnapshotEntity>>

  @Query("SELECT * FROM studio_project_snapshots WHERE id = :id LIMIT 1")
  suspend fun getSnapshotById(id: String): ProjectSnapshotEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertSnapshot(snapshot: ProjectSnapshotEntity)

  @Query("DELETE FROM studio_project_snapshots WHERE id = :id")
  suspend fun deleteSnapshot(id: String)

  @Query("SELECT * FROM studio_file_backups ORDER BY createdAtMs DESC")
  fun observeBackups(): Flow<List<BackupRecordEntity>>

  @Query("SELECT * FROM studio_file_backups WHERE id = :id LIMIT 1")
  suspend fun getBackupById(id: String): BackupRecordEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertBackup(backup: BackupRecordEntity)

  @Query("DELETE FROM studio_file_backups WHERE id = :id")
  suspend fun deleteBackup(id: String)

  @Query("SELECT * FROM studio_build_releases ORDER BY createdAtMs DESC")
  fun observeBuildReleases(): Flow<List<BuildReleaseRecordEntity>>

  @Query("SELECT * FROM studio_build_releases WHERE id = :id LIMIT 1")
  suspend fun getBuildReleaseById(id: String): BuildReleaseRecordEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertBuildRelease(record: BuildReleaseRecordEntity)

  @Query("DELETE FROM studio_build_releases WHERE id = :id")
  suspend fun deleteBuildRelease(id: String)
}

@Dao
interface AiChatDao {
  @Query("SELECT * FROM ai_chat_sessions ORDER BY updatedAtMs DESC")
  fun observeSessions(): Flow<List<AiChatSessionEntity>>

  @Query("SELECT * FROM ai_chat_messages WHERE sessionId = :sessionId ORDER BY createdAtMs ASC")
  fun observeMessagesForSession(sessionId: String): Flow<List<AiChatMessageEntity>>

  @Query("SELECT * FROM ai_chat_messages WHERE sessionId = :sessionId ORDER BY createdAtMs ASC")
  suspend fun getMessagesForSessionOnce(sessionId: String): List<AiChatMessageEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertSession(session: AiChatSessionEntity)

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertMessage(message: AiChatMessageEntity)

  @Query("DELETE FROM ai_chat_messages WHERE sessionId = :sessionId")
  suspend fun deleteMessagesForSession(sessionId: String)

  @Query("DELETE FROM ai_chat_sessions WHERE id = :sessionId")
  suspend fun deleteSession(sessionId: String)

  @Query("DELETE FROM ai_chat_messages")
  suspend fun deleteAllMessages()

  @Query("DELETE FROM ai_chat_sessions")
  suspend fun deleteAllSessions()
}

@Dao
interface HifzAndGoalDao {
  @Query("SELECT * FROM hifz_progress ORDER BY surahNumber ASC")
  fun observeHifzProgress(): Flow<List<HifzProgressEntity>>

  @Query("SELECT * FROM hifz_progress WHERE surahNumber = :surahNumber LIMIT 1")
  suspend fun getHifzForSurah(surahNumber: Int): HifzProgressEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertHifz(entry: HifzProgressEntity)

  @Query("SELECT * FROM daily_reading_goals ORDER BY dateKey DESC LIMIT 30")
  fun observeReadingGoals(): Flow<List<DailyReadingGoalEntity>>

  @Query("SELECT * FROM daily_reading_goals WHERE dateKey = :dateKey LIMIT 1")
  suspend fun getGoalForDay(dateKey: String): DailyReadingGoalEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertReadingGoal(goal: DailyReadingGoalEntity)
}

@Dao
interface SystemOperationsDao {
  @Query("SELECT * FROM api_event_logs ORDER BY timestampMs DESC LIMIT 120")
  fun observeApiLogs(): Flow<List<ApiEventLogEntity>>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertApiLog(log: ApiEventLogEntity)

  @Query(
    "DELETE FROM api_event_logs WHERE id NOT IN (SELECT id FROM api_event_logs ORDER BY timestampMs DESC LIMIT 200)"
  )
  suspend fun trimOldApiLogs()

  @Query("DELETE FROM api_event_logs")
  suspend fun clearApiLogs()

  @Query("SELECT * FROM system_diagnostics ORDER BY createdAtMs DESC LIMIT 100")
  fun observeDiagnostics(): Flow<List<SystemDiagnosticEntity>>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertDiagnostic(diag: SystemDiagnosticEntity)

  @Query("DELETE FROM system_diagnostics")
  suspend fun clearDiagnostics()

  @Query("SELECT * FROM app_update_records ORDER BY verifiedAtMs DESC")
  fun observeUpdateRecords(): Flow<List<AppUpdateRecordEntity>>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertUpdateRecord(record: AppUpdateRecordEntity)
}
