package com.example.core

import android.app.Activity
import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.display.DisplayManager
import android.os.BatteryManager
import android.os.Build
import android.os.PowerManager
import android.view.Display
import com.example.data.local.LocalAppPreferences
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class AudioQualityTier(
  val id: String,
  val preferredBitrates: List<String>,
  val labelAr: String,
  val labelEn: String,
) {
  HIGH("HIGH", listOf("192", "128", "64", "48"), "جودة عالية (192 kbps)", "High Clarity (192 kbps)"),
  ADAPTIVE("ADAPTIVE", listOf("128", "192", "64", "48"), "تكيفية ذكية (128 kbps)", "Smart Adaptive (128 kbps)"),
  SAVER("SAVER", listOf("64", "48", "128"), "توفير البيانات (64 kbps)", "Data Saver (64 kbps)");

  companion object {
    fun fromId(id: String): AudioQualityTier = entries.firstOrNull { it.id == id } ?: HIGH
  }
}

enum class AudioClarityProfile(
  val id: String,
  val maxLoudnessGainMb: Int,
  val labelAr: String,
  val labelEn: String,
) {
  BALANCED_CLARITY("BALANCED_CLARITY", 450, "نقاء متوازن ووضوح", "Balanced Speech Clarity"),
  STUDIO_RAW("STUDIO_RAW", 0, "استوديو خام (أصلي)", "Raw Studio Direct"),
  MOSQUE_WARM("MOSQUE_WARM", 550, "دفء وصدى المسجد", "Warm Mosque Presence");

  companion object {
    fun fromId(id: String): AudioClarityProfile =
      entries.firstOrNull { it.id == id } ?: BALANCED_CLARITY
  }
}

enum class FpsMode(
  val id: String,
  val targetHz: Int,
  val labelAr: String,
  val labelEn: String,
) {
  AUTO("AUTO", 0, "تلقائي ذكي", "Auto Mode"),
  FPS_30("FPS_30", 30, "30 FPS (توفير)", "30 FPS (Battery)"),
  FPS_60("FPS_60", 60, "60 FPS (متوازن)", "60 FPS (Balanced)"),
  FPS_120("FPS_120", 120, "120 FPS (فائق)", "120 FPS (Ultra)");

  companion object {
    fun fromId(id: String): FpsMode = entries.firstOrNull { it.id == id } ?: AUTO
  }
}

enum class AnimationQuality(
  val id: String,
  val durationScale: Float,
  val labelAr: String,
  val labelEn: String,
) {
  HIGH("HIGH", 1.0f, "عالية", "High"),
  BALANCED("BALANCED", 0.65f, "متوازنة", "Balanced"),
  REDUCED("REDUCED", 0.25f, "خفيفة", "Minimal");

  companion object {
    fun fromId(id: String): AnimationQuality = entries.firstOrNull { it.id == id } ?: HIGH
  }
}

enum class ThermalTier(val labelAr: String, val labelEn: String) {
  NORMAL("مستقر", "Cool / Normal"),
  MODERATE("دافئ قليلاً", "Warm"),
  SEVERE("مرتفع الحرارة", "Hot (Throttling)"),
  CRITICAL("حرج (حماية البطارية)", "Critical Thermal"),
}

data class DeviceCapabilitiesSnapshot(
  val cpuCores: Int = 4,
  val cpuArchitecture: String = "arm64-v8a",
  val totalRamMb: Long = 4096L,
  val availableRamMb: Long = 2048L,
  val activeRefreshRateHz: Float = 60f,
  val supportedRefreshRatesHz: List<Float> = listOf(60f),
  val supports120Fps: Boolean = false,
  val supports90Fps: Boolean = false,
  val glEsVersion: String = "3.2",
  val thermalTier: ThermalTier = ThermalTier.NORMAL,
  val batteryPercent: Int = 100,
  val isCharging: Boolean = false,
  val isPowerSaveMode: Boolean = false,
  val recommendedFpsMode: FpsMode = FpsMode.FPS_60,
  val recommendedAnimationQuality: AnimationQuality = AnimationQuality.HIGH,
  val recommendedBatteryOptimization: Boolean = true,
  val performanceScore: Int = 75,
)

data class ResolvedPerformanceProfile(
  val requestedFpsMode: FpsMode = FpsMode.AUTO,
  val effectiveFps: Int = 60,
  val effectiveAnimationQuality: AnimationQuality = AnimationQuality.HIGH,
  val motionDurationScale: Float = 1.0f,
  val tickerIntervalMs: Long = 250L,
  val enableComplexEffects: Boolean = true,
  val hardwareClampedNotice: Boolean = false,
  val reasonAr: String = "الوضع المتوازن (60 إطار/ثانية)",
  val reasonEn: String = "Balanced Mode (60 FPS)",
)

object FpsResolutionEngine {
  fun resolveRecommendedSettings(snapshot: DeviceCapabilitiesSnapshot): Triple<FpsMode, AnimationQuality, Boolean> {
    val thermalOrPowerConstrained =
      snapshot.isPowerSaveMode ||
        snapshot.thermalTier == ThermalTier.SEVERE ||
        snapshot.thermalTier == ThermalTier.CRITICAL ||
        (snapshot.batteryPercent <= 20 && !snapshot.isCharging)

    if (thermalOrPowerConstrained) {
      return Triple(FpsMode.FPS_30, AnimationQuality.REDUCED, true)
    }

    val lowSpecDevice = snapshot.totalRamMb in 1L..2800L || snapshot.cpuCores <= 4
    if (lowSpecDevice) {
      return Triple(FpsMode.FPS_30, AnimationQuality.BALANCED, true)
    }

    if (snapshot.supports120Fps && snapshot.totalRamMb >= 5000L && snapshot.cpuCores >= 6 &&
      snapshot.thermalTier == ThermalTier.NORMAL
    ) {
      return Triple(FpsMode.FPS_120, AnimationQuality.HIGH, true)
    }

    return Triple(FpsMode.FPS_60, AnimationQuality.HIGH, true)
  }

  fun resolveProfile(
    prefs: LocalAppPreferences,
    snapshot: DeviceCapabilitiesSnapshot,
  ): ResolvedPerformanceProfile {
    val requestedMode = FpsMode.fromId(prefs.fpsMode)
    val requestedAnim = AnimationQuality.fromId(prefs.animationQuality)
    val autoPerf = prefs.autoPerformanceEnabled
    val batteryOpt = prefs.batteryOptimizationEnabled

    val severeThermal = snapshot.thermalTier == ThermalTier.SEVERE || snapshot.thermalTier == ThermalTier.CRITICAL
    val moderateThermal = snapshot.thermalTier == ThermalTier.MODERATE
    val lowBattery = snapshot.batteryPercent <= 20 && !snapshot.isCharging
    val midLowBattery = snapshot.batteryPercent in 21..35 && !snapshot.isCharging

    var hardwareClamped = false
    var reasonAr: String
    var reasonEn: String

    val effectiveFps =
      when (requestedMode) {
        FpsMode.FPS_30 -> {
          reasonAr = "وضع توفير الطاقة والأداء الخفيف (30 FPS)"
          reasonEn = "Battery & Low-CPU Saver (30 FPS)"
          30
        }
        FpsMode.FPS_60 -> {
          if (autoPerf && (severeThermal || (batteryOpt && (snapshot.isPowerSaveMode || lowBattery)))) {
            reasonAr = "خفض تلقائي إلى 30 FPS لحماية البطارية والحرارة"
            reasonEn = "Auto-throttled to 30 FPS due to battery or heat"
            30
          } else {
            reasonAr = "الوضع المتوازن السلس (60 FPS)"
            reasonEn = "Balanced Smooth Mode (60 FPS)"
            60
          }
        }
        FpsMode.FPS_120 -> {
          if (!snapshot.supports120Fps) {
            hardwareClamped = true
            val maxCap = if (snapshot.supports90Fps) 90 else 60
            reasonAr = "الشاشة لا تدعم 120Hz — تم ضبط $maxCap FPS حسب الجهاز"
            reasonEn = "Display lacks 120Hz hardware — safely running $maxCap FPS"
            maxCap
          } else if (autoPerf && (severeThermal || snapshot.isPowerSaveMode || (batteryOpt && lowBattery))) {
            reasonAr = "تم خفض 120 FPS مؤقتاً بسبب الحرارة أو توفير الطاقة"
            reasonEn = "Stepped down from 120 FPS due to heat or battery saver"
            if (severeThermal || snapshot.isPowerSaveMode) 30 else 60
          } else if (autoPerf && moderateThermal) {
            reasonAr = "توازن حراري ذكي عند 60 FPS للحفاظ على استقرار الجهاز"
            reasonEn = "Thermal smart-step to 60 FPS to keep device cool"
            60
          } else {
            reasonAr = "أعلى سلاسة مدعومة من الشاشة (120 FPS)"
            reasonEn = "High Refresh Rate Active (120 FPS)"
            120
          }
        }
        FpsMode.AUTO -> {
          when {
            snapshot.isPowerSaveMode || severeThermal || (batteryOpt && lowBattery) -> {
              reasonAr = "تلقائي: توفير الطاقة إلى 30 FPS (بطارية/حرارة)"
              reasonEn = "Auto Mode: 30 FPS power/thermal saver active"
              30
            }
            moderateThermal || (batteryOpt && midLowBattery) -> {
              reasonAr = "تلقائي: 60 FPS متوازن للحفاظ على استقرار البطارية"
              reasonEn = "Auto Mode: 60 FPS balanced thermal/battery pacing"
              60
            }
            snapshot.supports120Fps && snapshot.totalRamMb >= 5000L && snapshot.cpuCores >= 6 -> {
              reasonAr = "تلقائي: الشاشة والأداء يدعمان 120 FPS بسلاسة فائقة"
              reasonEn = "Auto Mode: Hardware supports ultra-smooth 120 FPS"
              120
            }
            snapshot.supports90Fps && !batteryOpt -> {
              reasonAr = "تلقائي: 90 FPS متوازن مع شاشة الجهاز"
              reasonEn = "Auto Mode: 90 FPS matched to display"
              90
            }
            snapshot.totalRamMb in 1L..2500L && snapshot.cpuCores <= 4 -> {
              reasonAr = "تلقائي: 30 FPS لتحسين استجابة الذاكرة والمعالج"
              reasonEn = "Auto Mode: 30 FPS optimized for memory & CPU"
              30
            }
            else -> {
              reasonAr = "تلقائي: 60 FPS متوازن لمعظم الشاشات"
              reasonEn = "Auto Mode: 60 FPS balanced smoothness"
              60
            }
          }
        }
      }

    val effectiveAnim =
      when {
        effectiveFps <= 30 && autoPerf -> AnimationQuality.REDUCED
        requestedAnim == AnimationQuality.HIGH && autoPerf && (moderateThermal || snapshot.isPowerSaveMode) ->
          AnimationQuality.BALANCED
        else -> requestedAnim
      }

    val tickerMs =
      when {
        effectiveFps >= 120 -> 125L
        effectiveFps >= 60 -> 250L
        else -> 500L
      }

    val complexFx = effectiveAnim != AnimationQuality.REDUCED && (!batteryOpt || !snapshot.isPowerSaveMode)

    return ResolvedPerformanceProfile(
      requestedFpsMode = requestedMode,
      effectiveFps = effectiveFps,
      effectiveAnimationQuality = effectiveAnim,
      motionDurationScale = effectiveAnim.durationScale,
      tickerIntervalMs = tickerMs,
      enableComplexEffects = complexFx,
      hardwareClampedNotice = hardwareClamped,
      reasonAr = reasonAr,
      reasonEn = reasonEn,
    )
  }

  fun computePerformanceScore(
    cpuCores: Int,
    totalRamMb: Long,
    supports120Fps: Boolean,
    thermalTier: ThermalTier,
    isPowerSaveMode: Boolean,
  ): Int {
    var score = 40
    score += (cpuCores.coerceIn(1, 12) * 3)
    score += ((totalRamMb / 1024L).toInt().coerceIn(1, 12) * 3)
    if (supports120Fps) score += 10
    score -=
      when (thermalTier) {
        ThermalTier.NORMAL -> 0
        ThermalTier.MODERATE -> 10
        ThermalTier.SEVERE -> 24
        ThermalTier.CRITICAL -> 36
      }
    if (isPowerSaveMode) score -= 12
    return score.coerceIn(15, 100)
  }
}

class DevicePerformanceManager(context: Context) {
  private val appContext = context.applicationContext
  private val _snapshot = MutableStateFlow(readDeviceSnapshot())
  val snapshot: StateFlow<DeviceCapabilitiesSnapshot> = _snapshot.asStateFlow()

  fun refresh(): DeviceCapabilitiesSnapshot {
    val fresh = readDeviceSnapshot()
    _snapshot.value = fresh
    return fresh
  }

  fun readDeviceSnapshot(): DeviceCapabilitiesSnapshot {
    val cpuCores = Runtime.getRuntime().availableProcessors().coerceAtLeast(1)
    val arch = Build.SUPPORTED_ABIS.firstOrNull().orEmpty().ifBlank { "arm64-v8a" }

    val am = appContext.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
    val memInfo = ActivityManager.MemoryInfo()
    runCatching { am?.getMemoryInfo(memInfo) }
    val totalRamMb = (memInfo.totalMem / (1024L * 1024L)).coerceAtLeast(1024L)
    val availableRamMb = (memInfo.availMem / (1024L * 1024L)).coerceAtLeast(256L)
    val glEsVersion = runCatching { am?.deviceConfigurationInfo?.glEsVersion }.getOrNull().orEmpty().ifBlank { "3.2" }

    val displayManager = appContext.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager
    val display: Display? = runCatching { displayManager?.getDisplay(Display.DEFAULT_DISPLAY) }.getOrNull()
    val activeHz = runCatching { display?.refreshRate }.getOrNull()?.takeIf { it > 1f } ?: 60f
    val supportedRates =
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && display != null) {
        runCatching {
          display.supportedModes.map { it.refreshRate.roundToInt().toFloat() }.distinct().sorted()
        }.getOrDefault(listOf(activeHz))
      } else {
        listOf(activeHz)
      }.ifEmpty { listOf(60f) }

    val maxHz = (supportedRates.maxOrNull() ?: activeHz)
    val supports120 = maxHz >= 115f
    val supports90 = maxHz >= 88f

    val powerManager = appContext.getSystemService(Context.POWER_SERVICE) as? PowerManager
    val isPowerSave = runCatching { powerManager?.isPowerSaveMode ?: false }.getOrDefault(false)
    val thermalTier =
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && powerManager != null) {
        when (runCatching { powerManager.currentThermalStatus }.getOrDefault(PowerManager.THERMAL_STATUS_NONE)) {
          PowerManager.THERMAL_STATUS_NONE,
          PowerManager.THERMAL_STATUS_LIGHT -> ThermalTier.NORMAL
          PowerManager.THERMAL_STATUS_MODERATE -> ThermalTier.MODERATE
          PowerManager.THERMAL_STATUS_SEVERE -> ThermalTier.SEVERE
          PowerManager.THERMAL_STATUS_CRITICAL,
          PowerManager.THERMAL_STATUS_EMERGENCY,
          PowerManager.THERMAL_STATUS_SHUTDOWN -> ThermalTier.CRITICAL
          else -> ThermalTier.NORMAL
        }
      } else {
        ThermalTier.NORMAL
      }

    val batteryIntent =
      runCatching {
        appContext.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
      }.getOrNull()
    val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, 100) ?: 100
    val scale = (batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100).coerceAtLeast(1)
    val batteryPct = ((level * 100f) / scale).roundToInt().coerceIn(0, 100)
    val status = batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
    val isCharging =
      status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL

    val base =
      DeviceCapabilitiesSnapshot(
        cpuCores = cpuCores,
        cpuArchitecture = arch,
        totalRamMb = totalRamMb,
        availableRamMb = availableRamMb,
        activeRefreshRateHz = activeHz,
        supportedRefreshRatesHz = supportedRates,
        supports120Fps = supports120,
        supports90Fps = supports90,
        glEsVersion = glEsVersion,
        thermalTier = thermalTier,
        batteryPercent = batteryPct,
        isCharging = isCharging,
        isPowerSaveMode = isPowerSave,
      )
    val (recFps, recAnim, recBatt) = FpsResolutionEngine.resolveRecommendedSettings(base)
    val score =
      FpsResolutionEngine.computePerformanceScore(
        cpuCores = cpuCores,
        totalRamMb = totalRamMb,
        supports120Fps = supports120,
        thermalTier = thermalTier,
        isPowerSaveMode = isPowerSave,
      )
    return base.copy(
      recommendedFpsMode = recFps,
      recommendedAnimationQuality = recAnim,
      recommendedBatteryOptimization = recBatt,
      performanceScore = score,
    )
  }

  companion object {
    /**
     * Negotiates the Activity window's display refresh mode safely based on hardware capabilities.
     * Never forces 120 FPS on unsupported hardware.
     */
    fun applyWindowRefreshRate(activity: Activity, targetFps: Int) {
      val window = activity.window ?: return
      val lp = window.attributes ?: return
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
        val display =
          if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            runCatching { activity.display }.getOrNull()
          } else {
            @Suppress("DEPRECATION")
            runCatching { activity.windowManager?.defaultDisplay }.getOrNull()
          }
        if (display != null) {
          val modes = runCatching { display.supportedModes.toList() }.getOrDefault(emptyList())
          val currentMode = runCatching { display.mode }.getOrNull()
          val sameResModes =
            if (currentMode != null) {
              modes.filter {
                it.physicalWidth == currentMode.physicalWidth && it.physicalHeight == currentMode.physicalHeight
              }.ifEmpty { modes }
            } else {
              modes
            }
          val bestMode =
            sameResModes.minByOrNull { abs(it.refreshRate - targetFps.toFloat()) }
          if (bestMode != null && abs(bestMode.refreshRate - targetFps.toFloat()) <= 15f) {
            lp.preferredDisplayModeId = bestMode.modeId
          } else {
            lp.preferredDisplayModeId = 0
          }
          lp.preferredRefreshRate = targetFps.toFloat()
          window.attributes = lp
        }
      }
    }
  }
}
