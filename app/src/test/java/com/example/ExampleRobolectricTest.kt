package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.NurDatabase
import com.example.data.studio.ParsedColorEntry
import com.example.data.studio.ParsedStringEntry
import com.example.data.studio.ProjectCodeTools
import com.example.data.studio.ProjectWorkspaceRepository
import com.example.data.studio.StudioBuildAndVcsRepository
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("NŪR", appName)
  }

  @Test
  fun `studio xml and json serializers and validation pass and catch real errors`() {
    val stringsXml =
      ProjectCodeTools.serializeStringsXml(
        listOf(
          ParsedStringEntry("app_name", "NŪR"),
          ParsedStringEntry("greeting", "السلام عليكم"),
        ),
      )
    val parsedStrings = ProjectCodeTools.parseStringsXml(stringsXml)
    assertEquals(2, parsedStrings.size)
    assertEquals("السلام عليكم", parsedStrings[1].value)

    val colorsXml =
      ProjectCodeTools.serializeColorsXml(
        listOf(ParsedColorEntry("nur_gold", "#FFD4AF37")),
      )
    val parsedColors = ProjectCodeTools.parseColorsXml(colorsXml)
    assertEquals(1, parsedColors.size)
    assertEquals("#FFD4AF37", parsedColors[0].hex)

    assertTrue(ProjectCodeTools.validateXmlWellFormed(stringsXml).first)
    assertFalse(ProjectCodeTools.validateXmlWellFormed("<resources><broken></resources>").first)

    assertTrue(ProjectCodeTools.validateJson("""{"app":"NUR","ok":true}""").first)
    assertFalse(ProjectCodeTools.validateJson("""{"broken": }""").first)
  }

  @Test
  fun `workspace repository crud backup search and vcs snapshot restore work end to end`() = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val db = NurDatabase.getInstance(context)
    val workspaceRepo = ProjectWorkspaceRepository(context, db.studioDao())
    val vcsRepo = StudioBuildAndVcsRepository(context, db.studioDao(), workspaceRepo)

    workspaceRepo.ensureWorkspaceInitialized(forceReset = true)
    val rootItems = workspaceRepo.listDirectory("").getOrThrow()
    assertTrue(rootItems.any { it.name == "app" && it.isDirectory })

    // Static verification on clean workspace must pass
    val cleanValidation = ProjectCodeTools.runPreBuildValidation(workspaceRepo.workspaceRoot)
    assertTrue("Clean workspace should pass validation: ${cleanValidation.logs}", cleanValidation.passed)

    // Snapshot v1 before editing
    val snap = vcsRepo.commitSnapshot("v1.0-test", "Initial state").getOrThrow()
    assertTrue(snap.fileCount > 0)

    // Create, search, and edit with backup
    val customPath = "app/src/main/java/com/example/CustomHelper.kt"
    workspaceRepo.createFile("app/src/main/java/com/example", "CustomHelper.kt", "package com.example\nfun greet() = \"Assalamu Alaikum\"\n").getOrThrow()
    val hits = workspaceRepo.searchWorkspace("Assalamu Alaikum")
    assertTrue(hits.any { it.relativePath == customPath })

    workspaceRepo.writeTextFile(customPath, "package com.example\nfun greet() = \"Peace\"\n", backupReason = "Unit test edit").getOrThrow()
    val diffs = vcsRepo.computeDiffAgainstSnapshot(snap.id).getOrThrow()
    assertTrue(diffs.any { it.relativePath == customPath && it.status == "ADDED" })

    // Corrupt XML -> static validation must fail cleanly with exact file
    workspaceRepo.createFile("app/src/main/res/values", "broken.xml", "<resources><unclosed></resources>").getOrThrow()
    val failedValidation = ProjectCodeTools.runPreBuildValidation(workspaceRepo.workspaceRoot)
    assertFalse(failedValidation.passed)
    assertTrue(failedValidation.errorsCount >= 1)

    // Restore snapshot -> removes broken.xml and CustomHelper.kt
    vcsRepo.restoreSnapshot(snap.id).getOrThrow()
    assertFalse(File(workspaceRepo.workspaceRoot, "app/src/main/res/values/broken.xml").exists())
  }

  @Test
  fun `room migration 4 to 5 preserves existing user bookmarks and creates v2 tables`(): Unit = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val dbName = "nur_mig_test_${System.nanoTime()}.db"
    val sqliteHelper =
      object : android.database.sqlite.SQLiteOpenHelper(context, dbName, null, 4) {
        override fun onCreate(db: android.database.sqlite.SQLiteDatabase) {
          db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS local_bookmarks (
              id TEXT NOT NULL PRIMARY KEY,
              surahNumber INTEGER NOT NULL,
              ayahNumber INTEGER NOT NULL,
              surahName TEXT NOT NULL,
              ayahText TEXT NOT NULL,
              note TEXT NOT NULL,
              createdAtMs INTEGER NOT NULL
            )
            """.trimIndent()
          )
          db.execSQL(
            "INSERT INTO local_bookmarks VALUES ('bm_24_35', 24, 35, 'النور', 'الله نور السماوات والأرض', '', 1700000000)"
          )
        }

        override fun onUpgrade(db: android.database.sqlite.SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
      }
    val rawDb = sqliteHelper.writableDatabase
    val supportDb =
      androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory()
        .create(
          androidx.sqlite.db.SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(dbName)
            .callback(
              object : androidx.sqlite.db.SupportSQLiteOpenHelper.Callback(5) {
                override fun onCreate(db: androidx.sqlite.db.SupportSQLiteDatabase) = Unit
                override fun onUpgrade(db: androidx.sqlite.db.SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
              }
            )
            .build()
        )
        .writableDatabase
    rawDb.close()

    NurDatabase.MIGRATION_4_5.migrate(supportDb)

    supportDb.query("SELECT id, surahNumber, ayahNumber FROM local_bookmarks WHERE id = 'bm_24_35'").use { cursor ->
      assertTrue(cursor.moveToFirst())
      assertEquals(24, cursor.getInt(1))
      assertEquals(35, cursor.getInt(2))
    }

    // Verify newly created v2 tables are queryable & writable
    supportDb.execSQL("INSERT INTO hifz_progress VALUES (114, 6, 6, 1, 100, 1000, 2000, 'Done')")
    supportDb.query("SELECT masteryPercent FROM hifz_progress WHERE surahNumber = 114").use { cursor ->
      assertTrue(cursor.moveToFirst())
      assertEquals(100, cursor.getInt(0))
    }
    supportDb.close()
    context.deleteDatabase(dbName)
  }

  @Test
  fun `preferences datastore persists v2 toggles and adhan scheduler respects per prayer alarms`(): Unit = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val store = com.example.data.local.PreferencesDataStore(context)
    store.setSaveAiHistoryPrivacy(false)
    store.setAdhanPrayerToggle("fajr", false)
    store.setPreAdhanMinutes(10)
    store.setDailyKhatmahGoalPages(8)

    val prefs = store.preferencesFlow.first()
    assertFalse(prefs.saveAiHistoryPrivacy)
    assertFalse(prefs.adhanFajrEnabled)
    assertEquals(10, prefs.preAdhanMinutes)
    assertEquals(8, prefs.dailyKhatmahGoalPages)

    val now = System.currentTimeMillis()
    val sampleTimes =
      com.example.data.model.PrayerDayTimes(
        dateLabel = "2026-12-04",
        hijriLabel = "1448",
        cityName = "Makkah",
        imsak = "04:50",
        fajr = "05:00",
        sunrise = "06:20",
        dhuhr = "12:15",
        asr = "15:30",
        maghrib = "17:45",
        isha = "19:15",
        imsakEpochMs = now + 100_000L,
        fajrEpochMs = now + 200_000L,
        sunriseEpochMs = now + 300_000L,
        dhuhrEpochMs = now + 400_000L,
        asrEpochMs = now + 500_000L,
        maghribEpochMs = now + 600_000L,
        ishaEpochMs = now + 700_000L,
        nextPrayerNameAr = "الفجر",
        nextPrayerNameEn = "Fajr",
        nextPrayerTime = "05:00",
        countdownText = "00:03:20",
        sourceLabel = "Test",
      )
    com.example.notifications.AdhanScheduler.scheduleDailyPrayers(
      context = context,
      times = sampleTimes,
      enabled = true,
      isArabic = false,
      prefs = prefs,
    )
    val am = context.getSystemService(Context.ALARM_SERVICE) as android.app.AlarmManager
    val shadowAm = org.robolectric.Shadows.shadowOf(am)
    // 4 enabled prayers (dhuhr, asr, maghrib, isha) * 2 (exact + pre-adhan 10m) = 8 alarms (fajr disabled!)
    assertEquals(8, shadowAm.scheduledAlarms.size)
  }

  @Test
  fun `v2_1 audio and fps preferences persist restore defaults and probe device capabilities`(): Unit = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val store = com.example.data.local.PreferencesDataStore(context)

    store.setAudioQualityTier("SAVER")
    store.setAudioClarityProfile("MOSQUE_WARM")
    store.setQuranVolume(0.45f)
    store.setEffectsVolume(0.30f)
    store.setAudioMuted(true)
    store.setPreferredPlaybackSpeed(1.25f)
    store.setFpsMode("FPS_30")
    store.setAutoPerformanceEnabled(false)
    store.setAnimationQuality("REDUCED")
    store.setBatteryOptimizationEnabled(false)

    val edited = store.preferencesFlow.first()
    assertEquals("SAVER", edited.audioQualityTier)
    assertEquals("MOSQUE_WARM", edited.audioClarityProfile)
    assertEquals(0.45f, edited.quranVolume, 0.01f)
    assertEquals(0.30f, edited.effectsVolume, 0.01f)
    assertTrue(edited.isAudioMuted)
    assertEquals(1.25f, edited.preferredPlaybackSpeed, 0.01f)
    assertEquals("FPS_30", edited.fpsMode)
    assertFalse(edited.autoPerformanceEnabled)
    assertEquals("REDUCED", edited.animationQuality)
    assertFalse(edited.batteryOptimizationEnabled)

    store.restoreAudioDefaults()
    val afterAudioReset = store.preferencesFlow.first()
    assertEquals("HIGH", afterAudioReset.audioQualityTier)
    assertEquals("BALANCED_CLARITY", afterAudioReset.audioClarityProfile)
    assertEquals(0.90f, afterAudioReset.quranVolume, 0.01f)
    assertEquals(0.65f, afterAudioReset.effectsVolume, 0.01f)
    assertFalse(afterAudioReset.isAudioMuted)
    assertEquals(1.0f, afterAudioReset.preferredPlaybackSpeed, 0.01f)
    // FPS preferences remain intact when only audio defaults are restored
    assertEquals("FPS_30", afterAudioReset.fpsMode)

    store.restoreAllAudioAndPerformanceDefaults()
    val afterFullReset = store.preferencesFlow.first()
    assertEquals("AUTO", afterFullReset.fpsMode)
    assertTrue(afterFullReset.autoPerformanceEnabled)
    assertEquals("HIGH", afterFullReset.animationQuality)
    assertTrue(afterFullReset.batteryOptimizationEnabled)

    val perfMgr = com.example.core.DevicePerformanceManager(context)
    val snapshot = perfMgr.refresh()
    assertTrue(snapshot.cpuCores >= 1)
    assertTrue(snapshot.supportedRefreshRatesHz.isNotEmpty())
    assertTrue(snapshot.performanceScore in 15..100)
  }

  @Test
  fun `apk repository downloads and exports app-debug apk cleanly with valid sha256`(): Unit = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val db = NurDatabase.getInstance(context)
    val apkRepo = com.example.data.studio.ApkManagerRepository(context, db.studioDao())
    val fakeSourceApk = File(context.cacheDir, "fake_installed_app_debug.apk").apply {
      writeBytes(byteArrayOf(0x50, 0x4B, 0x03, 0x04) + "NUR_DEBUG_APK_PAYLOAD".toByteArray())
    }
    val safTargetFile = File(context.cacheDir, "saf_exported_app_debug.apk")
    val originalSourceDir = context.applicationInfo.sourceDir
    try {
      context.applicationInfo.sourceDir = fakeSourceApk.absolutePath

      val dlResult = apkRepo.downloadAppDebugApkToDownloads("app-debug.apk").getOrThrow()
      assertEquals("app-debug.apk", dlResult.fileName)
      assertEquals(fakeSourceApk.length(), dlResult.sizeBytes)
      assertEquals(64, dlResult.sha256.length)

      val safResult =
        apkRepo.exportCurrentAppDebugApkToUri(
          contentResolver = context.contentResolver,
          destUri = android.net.Uri.fromFile(safTargetFile),
          fileName = "app-debug.apk",
        ).getOrThrow()
      assertTrue(safTargetFile.exists())
      assertEquals(fakeSourceApk.length(), safTargetFile.length())
      assertEquals(dlResult.sha256, safResult.sha256)
    } finally {
      context.applicationInfo.sourceDir = originalSourceDir
      fakeSourceApk.delete()
      safTargetFile.delete()
    }
  }
}
