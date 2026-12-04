package com.example.data.api

import com.example.core.NurCrashRecorder
import com.example.data.local.ApiEventLogEntity
import com.example.data.local.SystemOperationsDao
import com.example.data.remote.NetworkModule
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import javax.net.ssl.SSLException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.Interceptor
import okhttp3.Request
import okhttp3.Response

data class ApiServiceEndpointSpec(
  val serviceId: String,
  val nameAr: String,
  val nameEn: String,
  val baseUrl: String,
  val healthProbeUrl: String,
  val authType: String,
  val rateLimitPerMinute: Int,
  val primaryProvider: String,
  val backupProvider: String,
)

data class ApiServiceHealthState(
  val spec: ApiServiceEndpointSpec,
  val isHealthy: Boolean?,
  val lastStatusCode: Int?,
  val lastLatencyMs: Long?,
  val requestsInWindow: Int,
  val rateLimitPerMinute: Int,
  val activeProvider: String,
  val lastError: String? = null,
)

data class ApiDocEntry(
  val id: String,
  val method: String,
  val endpoint: String,
  val serviceNameAr: String,
  val serviceNameEn: String,
  val summaryAr: String,
  val summaryEn: String,
  val sampleResponseJson: String,
  val securityNoteAr: String,
  val securityNoteEn: String,
)

object ApiRateLimiter {
  private data class WindowCounter(
    val windowStartMs: AtomicLong = AtomicLong(System.currentTimeMillis()),
    val count: AtomicInteger = AtomicInteger(0),
  )

  private val counters = ConcurrentHashMap<String, WindowCounter>()

  fun recordAndCheckLimit(serviceId: String, maxPerMinute: Int): Pair<Boolean, Int> {
    val now = System.currentTimeMillis()
    val entry = counters.computeIfAbsent(serviceId) { WindowCounter(AtomicLong(now), AtomicInteger(0)) }
    val start = entry.windowStartMs.get()
    if (now - start >= 60_000L && entry.windowStartMs.compareAndSet(start, now)) {
      entry.count.set(0)
    }
    val current = entry.count.incrementAndGet()
    return (current <= maxPerMinute) to current
  }

  fun currentCount(serviceId: String): Int {
    val entry = counters[serviceId] ?: return 0
    return if (System.currentTimeMillis() - entry.windowStartMs.get() >= 60_000L) 0 else entry.count.get()
  }
}

object ApiErrorClassifier {
  fun describeHttpOrNetworkError(statusCode: Int?, error: Throwable?, isArabic: Boolean): String {
    return when {
      statusCode == 401 || statusCode == 403 ->
        if (isArabic) "تم رفض التفويض (HTTP $statusCode) — تحقق من App Check أو صلاحية الخدمة."
        else "Access denied (HTTP $statusCode) — check App Check attestation."
      statusCode == 404 ->
        if (isArabic) "المورد غير موجود على المزود (HTTP 404)."
        else "Requested resource not found on provider (HTTP 404)."
      statusCode == 429 ->
        if (isArabic) "تم تجاوز حد الطلبات المؤقت (HTTP 429) — سيتم استخدام الكاش أو المزود الاحتياطي."
        else "Rate limit exceeded (HTTP 429) — falling back to cache/backup provider."
      statusCode != null && statusCode >= 500 ->
        if (isArabic) "خادم المزود غير متاح مؤقتاً (HTTP $statusCode)."
        else "Upstream server error (HTTP $statusCode)."
      error is SocketTimeoutException ->
        if (isArabic) "انتهت مهلة الاتصال بالخادم (Timeout)."
        else "Network request timed out."
      error is UnknownHostException ->
        if (isArabic) "تعذر الوصول للخادم — وضع عدم الاتصال نشط."
        else "Host unreachable — offline mode active."
      error is SSLException ->
        if (isArabic) "خطأ في شهادة الأمان TLS/SSL."
        else "TLS/SSL handshake failure."
      error is IOException ->
        if (isArabic) "تعذر الاتصال بالشبكة: ${error.localizedMessage ?: "IO"}"
        else "Network IO error: ${error.localizedMessage ?: "IO"}"
      else -> error?.localizedMessage ?: if (isArabic) "خطأ غير متوقع" else "Unexpected error"
    }
  }
}

object ApiSystemRegistry {
  val registeredServices: List<ApiServiceEndpointSpec> =
    listOf(
      ApiServiceEndpointSpec(
        serviceId = "quran_api",
        nameAr = "خدمة القرآن والتفسير",
        nameEn = "Quran & Tafsir API",
        baseUrl = "https://api.alquran.cloud/v1/",
        healthProbeUrl = "https://api.alquran.cloud/v1/surah/1",
        authType = "Public TLS (No Key Required)",
        rateLimitPerMinute = 90,
        primaryProvider = "AlQuran Cloud",
        backupProvider = "Local Room Offline Cache",
      ),
      ApiServiceEndpointSpec(
        serviceId = "audio_cdn",
        nameAr = "شبكة تلاوات القراء الصوتية",
        nameEn = "Recitations Audio CDN",
        baseUrl = "https://cdn.islamic.network/quran/",
        healthProbeUrl = "https://cdn.islamic.network/quran/audio/128/ar.alafasy/1.mp3",
        authType = "Public CDN TLS",
        rateLimitPerMinute = 120,
        primaryProvider = "Islamic Network CDN",
        backupProvider = "AlQuran Cloud Audio / Offline MP3",
      ),
      ApiServiceEndpointSpec(
        serviceId = "prayer_api",
        nameAr = "خدمة مواقيت الصلاة والأذان",
        nameEn = "Prayer Times & Calendar API",
        baseUrl = "https://api.aladhan.com/v1/",
        healthProbeUrl = "https://api.aladhan.com/v1/timingsByCity?city=Makkah&country=Saudi%20Arabia&method=4",
        authType = "Public TLS (No Key Required)",
        rateLimitPerMinute = 45,
        primaryProvider = "AlAdhan Live API",
        backupProvider = "Built-in Astronomical Engine",
      ),
      ApiServiceEndpointSpec(
        serviceId = "world_time_api",
        nameAr = "مزامنة الوقت العالمي UTC",
        nameEn = "World Time UTC Sync",
        baseUrl = "https://timeapi.io/api/",
        healthProbeUrl = "https://timeapi.io/api/Time/current/zone?timeZone=UTC",
        authType = "Public TLS",
        rateLimitPerMinute = 30,
        primaryProvider = "TimeAPI.io",
        backupProvider = "WorldTimeAPI / HTTP Date Header",
      ),
      ApiServiceEndpointSpec(
        serviceId = "hadith_cdn",
        nameAr = "مكتبة الأحاديث النبوية",
        nameEn = "Authentic Hadith CDN",
        baseUrl = "https://cdn.jsdelivr.net/gh/fawazahmed0/hadith-api@1/",
        healthProbeUrl = "https://cdn.jsdelivr.net/gh/fawazahmed0/hadith-api@1/editions/ara-nawawi.min.json",
        authType = "jsDelivr Global Edge",
        rateLimitPerMinute = 40,
        primaryProvider = "jsDelivr Hadith Archive",
        backupProvider = "Verified Built-in Hadith Catalog",
      ),
      ApiServiceEndpointSpec(
        serviceId = "firebase_ai_logic",
        nameAr = "المساعد الإسلامي الذكي (Firebase AI)",
        nameEn = "Firebase AI Logic + App Check",
        baseUrl = "Firebase.ai (App Check Attested)",
        healthProbeUrl = "https://firebase.googleapis.com/",
        authType = "App Check (Play Integrity / Debug Token) — Zero APK Keys",
        rateLimitPerMinute = 20,
        primaryProvider = "Gemini 4 Hydrogen -> 3.5 Flash Lite",
        backupProvider = "Grounded Local Quran/Hadith Search",
      ),
    )

  val documentationCatalog: List<ApiDocEntry> =
    listOf(
      ApiDocEntry(
        id = "doc_quran_surah",
        method = "GET",
        endpoint = "/v1/surah/{number}/editions/quran-uthmani,{tafsir},{translation}",
        serviceNameAr = "جلب السورة بالرسم العثماني والتفسير",
        serviceNameEn = "Fetch Surah (Uthmani + Tafsir + Translation)",
        summaryAr = "يجلب آيات السورة كاملة مع رقم الصفحة والجزء والتفسير الميسر والترجمة، ويخزنها فوراً في Room.",
        summaryEn = "Fetches full Uthmani Ayahs with Juz/page metadata, Arabic Tafsir, and English translation, caching offline in Room.",
        sampleResponseJson = """{"code":200,"status":"OK","data":[{"number":1,"ayahs":[{"numberInSurah":1,"text":"بِسْمِ اللَّهِ الرَّحْمَٰنِ الرَّحِيمِ","juz":1,"page":1}]}]}""",
        securityNoteAr = "اتصال HTTPS مشفر دون أي مفاتيح سرية داخل التطبيق.",
        securityNoteEn = "HTTPS TLS encrypted; zero API secrets packaged in APK.",
      ),
      ApiDocEntry(
        id = "doc_prayer_timings",
        method = "GET",
        endpoint = "/v1/timings/{unix}?latitude={lat}&longitude={lon}&method={m}&school={s}",
        serviceNameAr = "مواقيت الصلاة الدقيقة حسب الموقع والمنهج",
        serviceNameEn = "Location-Aware Prayer Timings",
        summaryAr = "يسترجع مواقيت الفجر والشروق والظهر والعصر والمغرب والعشاء مع دعم المحرك الفلكي عند انقطاع الشبكة.",
        summaryEn = "Returns Fajr, Sunrise, Dhuhr, Asr, Maghrib, Isha with automatic failover to the local Astronomical Engine.",
        sampleResponseJson = """{"code":200,"data":{"timings":{"Fajr":"04:31","Sunrise":"05:52","Dhuhr":"12:14","Asr":"15:39","Maghrib":"18:36","Isha":"20:06"}}}""",
        securityNoteAr = "يتم التخزين المؤقت في cached_prayer_times لعمل التطبيق دون إنترنت.",
        securityNoteEn = "Cached locally in Room cached_prayer_times for full offline availability.",
      ),
      ApiDocEntry(
        id = "doc_world_clock",
        method = "GET",
        endpoint = "/api/Time/current/zone?timeZone=UTC",
        serviceNameAr = "معايرة فارق الساعة العالمية",
        serviceNameEn = "Global Clock Offset Calibration",
        summaryAr = "يقيس زمن الذهاب والإياب (RTT/2) ويحسب فارق التوقيت الدقيق مقارنة بساعة الجهاز.",
        summaryEn = "Measures round-trip RTT/2 latency to calibrate millisecond clock drift across IANA zones.",
        sampleResponseJson = """{"year":2026,"month":12,"day":4,"timeZone":"UTC","dateTime":"2026-12-04T18:15:00"}""",
        securityNoteAr = "يبدّل تلقائياً إلى WorldTimeAPI ثم ترويسة HTTP Date عند التعذر.",
        securityNoteEn = "Automatically fails over to WorldTimeAPI and HTTP Date headers.",
      ),
      ApiDocEntry(
        id = "doc_firebase_ai",
        method = "SDK",
        endpoint = "Firebase.ai.generativeModel(\"gemini-4-hydrogen\")",
        serviceNameAr = "المساعد القرآني الذكي المؤمَّن",
        serviceNameEn = "Attested Islamic AI Scholar",
        summaryAr = "يستخدم Firebase AI Logic مع App Check ومخطط JSON صارم وروابط مصادر موثوقة وزر إيقاف البث.",
        summaryEn = "Uses Firebase AI Logic attested with App Check, strict JSON citation schemas, verified grounding, and live stream cancellation.",
        sampleResponseJson = """{"answer":"...","arabicQuote":"اللَّهُ نُورُ السَّمَاوَاتِ وَالْأَرْضِ","sources":[{"title":"سورة النور","reference":"24:35","type":"Quran"}]}""",
        securityNoteAr = "صفر مفاتيح API في الكود أو BuildConfig — الحماية عبر App Check.",
        securityNoteEn = "Zero API keys in code or BuildConfig — secured via Firebase App Check.",
      ),
    )

  private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
  @Volatile private var systemOpsDao: SystemOperationsDao? = null
  private val latestHostStatus = ConcurrentHashMap<String, Pair<Int, Long>>()

  fun attachDao(dao: SystemOperationsDao) {
    systemOpsDao = dao
  }

  private fun classifyServiceId(host: String): Pair<String, String> {
    val h = host.lowercase()
    return when {
      "alquran.cloud" in h && "cdn." !in h -> "quran_api" to "AlQuran Cloud"
      "islamic.network" in h || "cdn.alquran.cloud" in h -> "audio_cdn" to "Recitations CDN"
      "aladhan.com" in h -> "prayer_api" to "AlAdhan API"
      "timeapi.io" in h || "worldtimeapi.org" in h -> "world_time_api" to "World Clock API"
      "jsdelivr.net" in h -> "hadith_cdn" to "jsDelivr Hadith CDN"
      else -> "external_http" to host
    }
  }

  val telemetryInterceptor: Interceptor = Interceptor { chain ->
    val req: Request = chain.request()
    val host = req.url.host
    val (serviceId, providerName) = classifyServiceId(host)
    val maxLimit = registeredServices.firstOrNull { it.serviceId == serviceId }?.rateLimitPerMinute ?: 60
    ApiRateLimiter.recordAndCheckLimit(serviceId, maxLimit)

    val startNs = System.nanoTime()
    var response: Response? = null
    var errorMsg = ""
    var statusCode = 0
    var success = false

    try {
      response = chain.proceed(req)
      statusCode = response.code
      success = response.isSuccessful
      if (!success) {
        errorMsg = "HTTP ${response.code} ${response.message}"
      }
      response
    } catch (t: Throwable) {
      errorMsg = "${t::class.java.simpleName}: ${t.message.orEmpty()}"
      throw t
    } finally {
      val latencyMs = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(1L)
      latestHostStatus[serviceId] = statusCode to latencyMs
      val dao = systemOpsDao
      if (dao != null) {
        val pathPreview = req.url.encodedPath.take(120)
        ioScope.launch {
          runCatching {
            dao.insertApiLog(
              ApiEventLogEntity(
                id = "api_${UUID.randomUUID().toString().take(8)}",
                serviceId = serviceId,
                providerName = providerName,
                endpoint = "${req.method} $pathPreview",
                statusCode = statusCode,
                latencyMs = latencyMs,
                success = success,
                errorMessage = errorMsg.take(240),
                timestampMs = System.currentTimeMillis(),
              )
            )
            dao.trimOldApiLogs()
          }
        }
      }
      if (!success && errorMsg.isNotBlank() && statusCode != 404) {
        NurCrashRecorder.recordEvent(
          category = "API",
          severity = if (statusCode >= 500 || statusCode == 0) "WARN" else "INFO",
          message = "$providerName ($serviceId): $errorMsg [${latencyMs}ms]",
        )
      }
    }
  }

  fun logSyntheticServiceEvent(
    serviceId: String,
    providerName: String,
    endpoint: String,
    statusCode: Int,
    latencyMs: Long,
    success: Boolean,
    errorMessage: String = "",
  ) {
    latestHostStatus[serviceId] = statusCode to latencyMs
    val dao = systemOpsDao ?: return
    ioScope.launch {
      runCatching {
        dao.insertApiLog(
          ApiEventLogEntity(
            id = "api_${UUID.randomUUID().toString().take(8)}",
            serviceId = serviceId,
            providerName = providerName,
            endpoint = endpoint.take(120),
            statusCode = statusCode,
            latencyMs = latencyMs,
            success = success,
            errorMessage = errorMessage.take(240),
            timestampMs = System.currentTimeMillis(),
          )
        )
        dao.trimOldApiLogs()
      }
    }
  }

  suspend fun runLiveHealthChecks(): List<ApiServiceHealthState> =
    withContext(Dispatchers.IO) {
      registeredServices.map { spec ->
        val t0 = System.currentTimeMillis()
        try {
          val req = Request.Builder().url(spec.healthProbeUrl).head().build()
          NetworkModule.okHttpClient.newCall(req).execute().use { res ->
            val lat = (System.currentTimeMillis() - t0).coerceAtLeast(1L)
            val ok = res.isSuccessful || res.code == 405
            ApiServiceHealthState(
              spec = spec,
              isHealthy = ok,
              lastStatusCode = res.code,
              lastLatencyMs = lat,
              requestsInWindow = ApiRateLimiter.currentCount(spec.serviceId),
              rateLimitPerMinute = spec.rateLimitPerMinute,
              activeProvider = spec.primaryProvider,
              lastError = if (ok) null else "HTTP ${res.code}",
            )
          }
        } catch (e: Exception) {
          val lat = (System.currentTimeMillis() - t0).coerceAtLeast(1L)
          ApiServiceHealthState(
            spec = spec,
            isHealthy = false,
            lastStatusCode = null,
            lastLatencyMs = lat,
            requestsInWindow = ApiRateLimiter.currentCount(spec.serviceId),
            rateLimitPerMinute = spec.rateLimitPerMinute,
            activeProvider = spec.backupProvider,
            lastError = e.localizedMessage ?: "Unreachable",
          )
        }
      }
    }

  fun snapshotCurrentStates(): List<ApiServiceHealthState> {
    return registeredServices.map { spec ->
      val last = latestHostStatus[spec.serviceId]
      ApiServiceHealthState(
        spec = spec,
        isHealthy = last?.let { it.first in 200..399 },
        lastStatusCode = last?.first,
        lastLatencyMs = last?.second,
        requestsInWindow = ApiRateLimiter.currentCount(spec.serviceId),
        rateLimitPerMinute = spec.rateLimitPerMinute,
        activeProvider = spec.primaryProvider,
      )
    }
  }
}
