package com.example

import com.example.audio.AudioPlaybackState
import com.example.audio.HifzRepeatEngine
import com.example.audio.HifzTransitionAction
import com.example.data.model.AsrMethod
import com.example.data.model.NamesOfAllahCatalog
import com.example.data.model.PrayerCalcMethod
import com.example.data.model.QuranCatalog
import com.example.data.model.WorldCityCatalog
import com.example.domain.engine.PrayerTimeCalculator
import com.example.domain.engine.SolarTimeEngine
import com.example.ui.viewmodel.KeyedPrayerSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {
  @Test
  fun qiblaBearingAndDistanceFromLondonAreAccurate() {
    val london = WorldCityCatalog.findById("london")
    val bearing = PrayerTimeCalculator.calculateQiblaBearing(london.latitude, london.longitude)
    val distanceKm = PrayerTimeCalculator.distanceToMakkahKm(london.latitude, london.longitude)
    assertTrue("Expected Qibla bearing ~119 deg, got $bearing", bearing in 115.0..125.0)
    assertTrue("Expected distance ~4790 km, got $distanceKm", distanceKm in 4600.0..4950.0)
  }

  @Test
  fun solarTerminatorAndSunriseAreConsistent() {
    val makkah = WorldCityCatalog.findById("makkah")
    val (sr, ss) =
      SolarTimeEngine.computeSunriseSunsetUtcMinutes(
        utcEpochMs = 1_772_700_000_000L,
        latitude = makkah.latitude,
        longitude = makkah.longitude,
      )
    assertTrue("Sunrise must precede sunset ($sr vs $ss)", sr < ss)
    val curve = SolarTimeEngine.computeTerminatorCurve(1_772_700_000_000L)
    assertTrue(curve.size > 100)
    assertEquals(-180.0, curve.first().first, 0.01)
    assertEquals(180.0, curve.last().first, 0.01)
  }

  @Test
  fun catalogsHaveCompleteNamesOfAllahAndValidIanaCities() {
    assertEquals(99, NamesOfAllahCatalog.all99Names.size)
    assertTrue(WorldCityCatalog.allSearchableCities.size >= 300)
    assertTrue(
      "Extended IANA entries should have estimated regional coordinates",
      WorldCityCatalog.allSearchableCities.all { it.latitude != 0.0 || it.longitude != 0.0 },
    )
  }

  @Test
  fun quranCatalogHasAll114SurahsAndNormalizesArabicDiacritics() {
    assertEquals(114, QuranCatalog.all114Surahs.size)
    assertEquals(1, QuranCatalog.findSurahForPage(1))
    assertEquals(114, QuranCatalog.findSurahForPage(604))
    assertEquals(1, QuranCatalog.juzStartSurah(1))
    assertEquals(78, QuranCatalog.juzStartSurah(30))
    val normalized = QuranCatalog.normalizeArabic("بِسْمِ اللَّهِ الرَّحْمَٰنِ الرَّحِيمِ")
    assertEquals("بسم الله الرحمن الرحيم", normalized)
  }

  @Test
  fun hifzRepeatEngineRepeatsAndLoopsRangeAccurately() {
    val repeatState = AudioPlaybackState(ayahNumber = 2, repeatCountPerAyah = 2, currentRepeatIteration = 1)
    val repAction = HifzRepeatEngine.onAutoItemTransition(repeatState, previousAyah = 2, newAyah = 3, itemCount = 7)
    assertEquals(HifzTransitionAction.RepeatCurrentAyah(ayahIndex = 1, nextIteration = 2), repAction)

    val doneRepeatState = repeatState.copy(currentRepeatIteration = 2, hifzStartAyah = 2, hifzEndAyah = 4)
    val loopAction = HifzRepeatEngine.onAutoItemTransition(doneRepeatState, previousAyah = 4, newAyah = 5, itemCount = 7)
    assertEquals(HifzTransitionAction.LoopToHifzStart(startIndex = 1), loopAction)

    val endAction = HifzRepeatEngine.onQueueEnded(doneRepeatState, itemCount = 7)
    assertEquals(HifzTransitionAction.LoopToHifzStart(startIndex = 1), endAction)
  }

  @Test
  fun keyedPrayerSnapshotInvalidatesWhenCityMethodOrAsrChanges() {
    val london = WorldCityCatalog.findById("london")
    val dayTimes =
      PrayerTimeCalculator.calculatePrayerTimes(
        nowUtcMs = 1_772_700_000_000L,
        latitude = london.latitude,
        longitude = london.longitude,
        zoneId = london.zoneId,
        cityName = london.nameEn,
        method = PrayerCalcMethod.MWL,
        asrMethod = AsrMethod.SHAFI,
        isArabic = false,
      )
    assertTrue(dayTimes.fajrEpochMs < dayTimes.dhuhrEpochMs)
    assertTrue(dayTimes.dhuhrEpochMs < dayTimes.asrEpochMs)
    assertTrue(dayTimes.asrEpochMs < dayTimes.maghribEpochMs)
    assertTrue(dayTimes.maghribEpochMs < dayTimes.ishaEpochMs)

    val snapshot =
      KeyedPrayerSnapshot(
        cityId = "london",
        dateKey = "2026-03-05",
        methodId = "MWL",
        asrId = "SHAFI",
        times = dayTimes,
      )
    assertTrue(snapshot.matches("london", "2026-03-05", "MWL", "SHAFI"))
    assertFalse(snapshot.matches("makkah", "2026-03-05", "MWL", "SHAFI"))
    assertFalse(snapshot.matches("london", "2026-03-05", "UMM_AL_QURA", "SHAFI"))
    assertFalse(snapshot.matches("london", "2026-03-05", "MWL", "HANAFI"))
  }

  @Test
  fun reciterAudioResolverBuildsCandidateFallbacksAndExtractsBestAyahUrl() {
    val surahCandidates =
      com.example.data.repository.ReciterAudioResolver.buildSurahCandidateUrls(
        reciterId = "ar.hudhaify",
        preferredBitrate = "64",
        surahNumber = 2,
      )
    assertEquals(
      "https://cdn.islamic.network/quran/audio-surah/64/ar.hudhaify/2.mp3",
      surahCandidates.first(),
    )
    assertTrue(surahCandidates.any { it.contains("/128/ar.hudhaify/2.mp3") })
    assertTrue(surahCandidates.any { it.contains("/192/ar.hudhaify/2.mp3") })

    val dtoWithSecondary =
      com.example.data.remote.AyahDto(
        number = 262,
        text = "اللَّهُ لَا إِلَٰهَ إِلَّا هُوَ",
        numberInSurah = 255,
        audio = "http://cdn.alquran.cloud/media/audio/ayah/ar.alafasy/262",
        audioSecondary =
          listOf(
            "https://cdn.islamic.network/quran/audio/128/ar.alafasy/262.mp3",
            "https://cdn.islamic.network/quran/audio/64/ar.alafasy/262.mp3",
          ),
      )
    assertEquals(
      "https://cdn.islamic.network/quran/audio/128/ar.alafasy/262.mp3",
      com.example.data.repository.ReciterAudioResolver.extractBestAyahUrl(dtoWithSecondary, "ar.alafasy"),
    )

    val dtoHttpOnly =
      com.example.data.remote.AyahDto(
        number = 1,
        text = "بِسْمِ اللَّهِ",
        numberInSurah = 1,
        audio = "http://cdn.alquran.cloud/media/audio/ayah/ar.muhammadjibreel/1",
        audioSecondary = emptyList(),
      )
    assertEquals(
      "https://cdn.alquran.cloud/media/audio/ayah/ar.muhammadjibreel/1",
      com.example.data.repository.ReciterAudioResolver.extractBestAyahUrl(dtoHttpOnly, "ar.muhammadjibreel"),
    )

    assertTrue(com.example.data.repository.ReciterAudioResolver.isAudioContentType("audio/mpeg"))
    assertFalse(com.example.data.repository.ReciterAudioResolver.isAudioContentType("text/html; charset=utf-8"))
  }

  @Test
  fun workspacePathSafetySanitizesAndBlocksTraversal() {
    assertEquals("safe_name_.kt", com.example.data.studio.WorkspacePathSafety.sanitizeFileName("safe:name*.kt"))
    assertEquals("untitled", com.example.data.studio.WorkspacePathSafety.sanitizeFileName(".."))

    val tempRoot = java.io.File(System.getProperty("java.io.tmpdir"), "nur_unit_root_${System.nanoTime()}").apply { mkdirs() }
    try {
      val valid = com.example.data.studio.WorkspacePathSafety.resolveSafeChild(tempRoot, "app/src/Main.kt")
      assertTrue(valid.canonicalPath.startsWith(tempRoot.canonicalPath))

      var threw = false
      try {
        com.example.data.studio.WorkspacePathSafety.resolveSafeChild(tempRoot, "../../etc/passwd")
      } catch (_: IllegalArgumentException) {
        threw = true
      }
      assertTrue("Directory traversal must throw IllegalArgumentException", threw)

      assertEquals(
        com.example.data.studio.StudioFileType.MANIFEST,
        com.example.data.studio.WorkspacePathSafety.detectFileType("AndroidManifest.xml", "app/src/main/AndroidManifest.xml"),
      )
      assertEquals(
        com.example.data.studio.StudioFileType.GRADLE,
        com.example.data.studio.WorkspacePathSafety.detectFileType("build.gradle.kts", "app/build.gradle.kts"),
      )
      assertEquals(
        com.example.data.studio.StudioFileType.KOTLIN,
        com.example.data.studio.WorkspacePathSafety.detectFileType("MainActivity.kt", "app/src/main/MainActivity.kt"),
      )
    } finally {
      tempRoot.deleteRecursively()
    }
  }

  @Test
  fun projectCodeToolsValidatesBracesDependenciesAndDiff() {
    assertEquals(null, com.example.data.studio.ProjectCodeTools.checkBalancedBracesAndParens("fun x() { val s = \"{\" }"))
    assertTrue(
      com.example.data.studio.ProjectCodeTools.checkBalancedBracesAndParens("fun broken() { val a = (1 + 2") != null,
    )

    val gradleSample =
      """
      dependencies {
        implementation("androidx.core:core-ktx:1.15.0")
        implementation(libs.androidx.room.runtime)
      }
      """.trimIndent()
    val parsedDeps = com.example.data.studio.ProjectCodeTools.parseDependencies(gradleSample)
    assertEquals(2, parsedDeps.size)
    assertEquals("\"androidx.core:core-ktx:1.15.0\"", parsedDeps[0].notation)

    val appended = com.example.data.studio.ProjectCodeTools.appendDependency(gradleSample, "implementation", "com.squareup.okhttp3:okhttp:4.12.0")
    assertTrue(appended.contains("\"com.squareup.okhttp3:okhttp:4.12.0\""))
    val afterRemove = com.example.data.studio.ProjectCodeTools.removeDependencyLine(appended, parsedDeps[0].lineIndex)
    assertFalse(afterRemove.contains("core-ktx"))

    val diff = com.example.data.studio.ProjectCodeTools.computeLineDiff("a\nb\nc", "a\nx\nc\nd")
    assertTrue(diff.any { it.kind == com.example.data.studio.DiffLineKind.REMOVED && it.text == "b" })
    assertTrue(diff.any { it.kind == com.example.data.studio.DiffLineKind.ADDED && it.text == "x" })
    assertTrue(diff.any { it.kind == com.example.data.studio.DiffLineKind.ADDED && it.text == "d" })
  }

  @Test
  fun apkComparisonLogicComputesDeltasAndPermissionDiffs() {
    val base =
      com.example.data.studio.ApkInspectionReport(
        id = "apk_1",
        fileName = "nur_v1.apk",
        vaultedPath = "/vault/v1.apk",
        sha256 = "abc",
        md5 = "123",
        fileSizeBytes = 10_000_000L,
        appName = "NŪR",
        packageName = "com.aistudio.nurislamic.kxzpqt",
        versionName = "1.0.0",
        versionCode = 1L,
        minSdk = 24,
        targetSdk = 36,
        permissions = listOf("android.permission.INTERNET", "android.permission.VIBRATE"),
        activitiesCount = 1,
        servicesCount = 1,
        dexCount = 2,
        abiList = listOf("arm64-v8a"),
        signingCertSubject = "CN=NUR",
        signingCertIssuer = "CN=NUR",
        signingCertSha256 = "AA:BB",
        signingAlgorithm = "SHA256withRSA",
        validFrom = "2026-01-01",
        validTo = "2050-01-01",
        isDebugSigned = false,
        integrityPassed = true,
        integrityNotes = "OK",
        isOriginalPreserved = true,
        isSelfApp = true,
        importedAtMs = 1000L,
      )
    val updated =
      base.copy(
        id = "apk_2",
        fileName = "nur_v2.apk",
        fileSizeBytes = 10_500_000L,
        versionName = "1.1.0",
        versionCode = 2L,
        permissions = listOf("android.permission.INTERNET", "android.permission.POST_NOTIFICATIONS"),
      )

    val cmp = com.example.data.studio.ApkComparisonLogic.compare(base, updated)
    assertEquals(1L, cmp.versionCodeDelta)
    assertEquals(500_000L, cmp.sizeDeltaBytes)
    assertTrue(cmp.signatureMatches)
    assertEquals(listOf("android.permission.POST_NOTIFICATIONS"), cmp.addedPermissions)
    assertEquals(listOf("android.permission.VIBRATE"), cmp.removedPermissions)
  }

  @Test
  fun apiRateLimiterAndErrorClassifierWorkAccurately() {
    val testService = "unit_test_svc_${System.nanoTime()}"
    val first = com.example.data.api.ApiRateLimiter.recordAndCheckLimit(testService, maxPerMinute = 2)
    val second = com.example.data.api.ApiRateLimiter.recordAndCheckLimit(testService, maxPerMinute = 2)
    val third = com.example.data.api.ApiRateLimiter.recordAndCheckLimit(testService, maxPerMinute = 2)
    assertTrue(first.first)
    assertEquals(1, first.second)
    assertTrue(second.first)
    assertEquals(2, second.second)
    assertFalse("3rd call within 60s must trip maxPerMinute=2", third.first)
    assertEquals(3, third.second)

    val err429Ar = com.example.data.api.ApiErrorClassifier.describeHttpOrNetworkError(429, null, isArabic = true)
    assertTrue(err429Ar.contains("429"))
    val errTimeoutEn =
      com.example.data.api.ApiErrorClassifier.describeHttpOrNetworkError(
        statusCode = null,
        error = java.net.SocketTimeoutException("timeout"),
        isArabic = false,
      )
    assertTrue(errTimeoutEn.contains("timed out", ignoreCase = true))
  }

  @Test
  fun citationUrlResolverAndUpdateSignatureVerifierValidateStrictly() {
    assertEquals(
      "https://quran.com/24/35",
      com.example.data.model.CitationUrlResolver.resolveUrl("Quran", "سورة النور", "24:35", null),
    )
    assertEquals(
      "https://quran.com/2:255/tafsirs",
      com.example.data.model.CitationUrlResolver.resolveUrl("Tafsir", "تفسير الميسر", "2:255", ""),
    )
    assertEquals(
      "https://sunnah.com/nawawi40",
      com.example.data.model.CitationUrlResolver.resolveUrl("Hadith", "40 Hadith Nawawi", "Hadith 1", null),
    )

    val ok =
      com.example.data.update.UpdateSignatureVerifier.verifySignerAndVersion(
        installedPackageName = "com.aistudio.nurislamic.kxzpqt",
        installedSignerSha256 = "AA:BB:CC",
        installedVersionCode = 2L,
        candidatePackageName = "com.aistudio.nurislamic.kxzpqt",
        candidateSignerSha256 = "aa:bb:cc",
        candidateVersionCode = 3L,
      )
    assertTrue(ok.first)

    val wrongCert =
      com.example.data.update.UpdateSignatureVerifier.verifySignerAndVersion(
        installedPackageName = "com.aistudio.nurislamic.kxzpqt",
        installedSignerSha256 = "AA:BB:CC",
        installedVersionCode = 2L,
        candidatePackageName = "com.aistudio.nurislamic.kxzpqt",
        candidateSignerSha256 = "FF:EE:DD",
        candidateVersionCode = 3L,
      )
    assertFalse(wrongCert.first)

    val wrongPkg =
      com.example.data.update.UpdateSignatureVerifier.verifySignerAndVersion(
        installedPackageName = "com.aistudio.nurislamic.kxzpqt",
        installedSignerSha256 = "AA:BB:CC",
        installedVersionCode = 2L,
        candidatePackageName = "com.evil.otherapp",
        candidateSignerSha256 = "AA:BB:CC",
        candidateVersionCode = 3L,
      )
    assertFalse(wrongPkg.first)

    val downgrade =
      com.example.data.update.UpdateSignatureVerifier.verifySignerAndVersion(
        installedPackageName = "com.aistudio.nurislamic.kxzpqt",
        installedSignerSha256 = "AA:BB:CC",
        installedVersionCode = 2L,
        candidatePackageName = "com.aistudio.nurislamic.kxzpqt",
        candidateSignerSha256 = "AA:BB:CC",
        candidateVersionCode = 1L,
      )
    assertFalse(downgrade.first)
  }

  @Test
  fun audioSafetyBoundsAndBitrateTiersPreserveClarityWithoutDistortion() {
    assertEquals(0f, com.example.audio.AudioSafetyBounds.clampVolume(-0.4f), 0.001f)
    assertEquals(1f, com.example.audio.AudioSafetyBounds.clampVolume(1.8f), 0.001f)
    assertEquals(0f, com.example.audio.AudioSafetyBounds.effectivePlayerVolume(0.9f, isMuted = true), 0.001f)
    assertEquals(0.75f, com.example.audio.AudioSafetyBounds.effectiveEffectsVolume(0.75f, isMuted = false), 0.001f)
    assertEquals(0f, com.example.audio.AudioSafetyBounds.effectiveEffectsVolume(0.75f, isMuted = true), 0.001f)

    // Gain never exceeds MAX_SAFE_LOUDNESS_GAIN_MB (600 mB = +6 dB)
    assertEquals(
      com.example.audio.AudioSafetyBounds.MAX_SAFE_LOUDNESS_GAIN_MB,
      com.example.audio.AudioSafetyBounds.clampLoudnessGainMb(1800),
    )
    assertEquals(0, com.example.audio.AudioSafetyBounds.clampLoudnessGainMb(-250))

    // EQ levels are bounded inside hardware range and 0 for STUDIO_RAW
    assertEquals(
      0.toShort(),
      com.example.audio.AudioSafetyBounds.computeEqBandLevelMb(
        com.example.core.AudioClarityProfile.STUDIO_RAW,
        centerFreqHz = 1200,
        minLevelMb = -1500,
        maxLevelMb = 1500,
      ),
    )
    val speechBoost =
      com.example.audio.AudioSafetyBounds.computeEqBandLevelMb(
        com.example.core.AudioClarityProfile.BALANCED_CLARITY,
        centerFreqHz = 1500,
        minLevelMb = -1500,
        maxLevelMb = 1500,
      )
    assertTrue("Speech clarity mid-band should be gently boosted", speechBoost in 1..300)

    // Pitch always stays 1.0f while speed is clamped cleanly
    val (clampedSpeed, pitch) = com.example.audio.AudioSafetyBounds.pitchPreservedSpeed(1.5f)
    assertEquals(1.5f, clampedSpeed, 0.001f)
    assertEquals(1.0f, pitch, 0.001f)

    // Bitrate tier ordering
    val highTier =
      com.example.data.repository.ReciterAudioResolver.orderedBitratesForQuality(
        preferredBitrate = "128",
        qualityTier = com.example.core.AudioQualityTier.HIGH,
      )
    assertEquals("192", highTier.first())
    val saverTier =
      com.example.data.repository.ReciterAudioResolver.orderedBitratesForQuality(
        preferredBitrate = "128",
        qualityTier = com.example.core.AudioQualityTier.SAVER,
      )
    assertEquals("64", saverTier.first())
  }

  @Test
  fun fpsResolutionEngineGatesUnsupported120HzAndAdaptsAutoMode() {
    val sixtyHzSnap =
      com.example.core.DeviceCapabilitiesSnapshot(
        cpuCores = 8,
        totalRamMb = 6144L,
        supports120Fps = false,
        supports90Fps = false,
        thermalTier = com.example.core.ThermalTier.NORMAL,
        batteryPercent = 85,
      )
    val clamped120 =
      com.example.core.FpsResolutionEngine.resolveProfile(
        prefs = com.example.data.local.LocalAppPreferences(fpsMode = "FPS_120"),
        snapshot = sixtyHzSnap,
      )
    assertEquals(60, clamped120.effectiveFps)
    assertTrue(clamped120.hardwareClampedNotice)

    val flagship120Snap = sixtyHzSnap.copy(supports120Fps = true, supports90Fps = true)
    val autoFlagship =
      com.example.core.FpsResolutionEngine.resolveProfile(
        prefs = com.example.data.local.LocalAppPreferences(fpsMode = "AUTO"),
        snapshot = flagship120Snap,
      )
    assertEquals(120, autoFlagship.effectiveFps)
    assertFalse(autoFlagship.hardwareClampedNotice)
    assertEquals(125L, autoFlagship.tickerIntervalMs)

    val hotOrLowBatterySnap =
      flagship120Snap.copy(
        thermalTier = com.example.core.ThermalTier.SEVERE,
        batteryPercent = 15,
        isCharging = false,
      )
    val autoThrottled =
      com.example.core.FpsResolutionEngine.resolveProfile(
        prefs = com.example.data.local.LocalAppPreferences(fpsMode = "AUTO"),
        snapshot = hotOrLowBatterySnap,
      )
    assertEquals(30, autoThrottled.effectiveFps)
    assertEquals(com.example.core.AnimationQuality.REDUCED, autoThrottled.effectiveAnimationQuality)
    assertEquals(500L, autoThrottled.tickerIntervalMs)
  }
}
