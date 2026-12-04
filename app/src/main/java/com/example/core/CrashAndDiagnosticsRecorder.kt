package com.example.core

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.example.data.local.SystemDiagnosticEntity
import com.example.data.local.SystemOperationsDao
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import org.json.JSONObject

data class SystemPerformanceMetrics(
  val heapUsedMb: Float,
  val heapMaxMb: Float,
  val recitationsCacheMb: Float,
  val workspaceSizeMb: Float,
  val startupDurationMs: Long,
  val isOnline: Boolean,
  val transportLabel: String,
)

object NurCrashRecorder {
  private const val PENDING_CRASH_FILE = "nur_pending_crash.json"
  private val installed = AtomicBoolean(false)
  private var appContext: Context? = null
  private var opsDao: SystemOperationsDao? = null
  private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

  fun install(context: Context, dao: SystemOperationsDao? = null) {
    appContext = context.applicationContext
    if (dao != null) {
      opsDao = dao
      flushPendingCrashAsync()
    }
    if (!installed.compareAndSet(false, true)) return
    val previousHandler = Thread.getDefaultUncaughtExceptionHandler()
    Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
      runCatching { writePendingCrashSynchronously(context.applicationContext, thread.name, throwable) }
      previousHandler?.uncaughtException(thread, throwable)
    }
  }

  fun attachDao(dao: SystemOperationsDao) {
    opsDao = dao
    flushPendingCrashAsync()
  }

  private fun writePendingCrashSynchronously(context: Context, threadName: String, t: Throwable) {
    val sw = StringWriter()
    t.printStackTrace(PrintWriter(sw))
    val payload =
      JSONObject()
        .put("id", "crash_${System.currentTimeMillis()}")
        .put("message", "Uncaught exception on [$threadName]: ${t::class.java.simpleName}: ${t.message.orEmpty()}")
        .put("stackTrace", sw.toString().take(4000))
        .put("createdAtMs", System.currentTimeMillis())
    File(context.filesDir, PENDING_CRASH_FILE).writeText(payload.toString(), Charsets.UTF_8)
  }

  private fun flushPendingCrashAsync() {
    val ctx = appContext ?: return
    val dao = opsDao ?: return
    ioScope.launch {
      val file = File(ctx.filesDir, PENDING_CRASH_FILE)
      if (!file.exists()) return@launch
      runCatching {
        val obj = JSONObject(file.readText(Charsets.UTF_8))
        dao.insertDiagnostic(
          SystemDiagnosticEntity(
            id = obj.optString("id", UUID.randomUUID().toString()),
            category = "CRASH",
            severity = "FATAL",
            message = obj.optString("message", "Unexpected termination"),
            stackTrace = obj.optString("stackTrace", ""),
            createdAtMs = obj.optLong("createdAtMs", System.currentTimeMillis()),
          )
        )
        file.delete()
      }
    }
  }

  fun recordEvent(
    category: String,
    severity: String,
    message: String,
    stackTrace: String = "",
  ) {
    val dao = opsDao ?: return
    ioScope.launch {
      runCatching {
        dao.insertDiagnostic(
          SystemDiagnosticEntity(
            id = "${category.lowercase()}_${UUID.randomUUID().toString().take(8)}",
            category = category,
            severity = severity,
            message = message.take(500),
            stackTrace = stackTrace.take(3000),
            createdAtMs = System.currentTimeMillis(),
          )
        )
      }
    }
  }

  fun collectRuntimeMetrics(context: Context, startupMs: Long): SystemPerformanceMetrics {
    val rt = Runtime.getRuntime()
    val usedBytes = (rt.totalMemory() - rt.freeMemory()).coerceAtLeast(0L)
    val maxBytes = rt.maxMemory().coerceAtLeast(1L)
    val recitationsBytes = folderSizeBytes(File(context.filesDir, "recitations"))
    val workspaceBytes = folderSizeBytes(File(context.filesDir, "nur_workspace"))
    val (online, transport) = checkNetworkStatus(context)
    return SystemPerformanceMetrics(
      heapUsedMb = usedBytes / (1024f * 1024f),
      heapMaxMb = maxBytes / (1024f * 1024f),
      recitationsCacheMb = recitationsBytes / (1024f * 1024f),
      workspaceSizeMb = workspaceBytes / (1024f * 1024f),
      startupDurationMs = startupMs,
      isOnline = online,
      transportLabel = transport,
    )
  }

  fun checkNetworkStatus(context: Context): Pair<Boolean, String> {
    return try {
      val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
      val net = cm.activeNetwork ?: return false to "Offline"
      val caps = cm.getNetworkCapabilities(net) ?: return false to "Offline"
      val validated =
        caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
          (caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) ||
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET))
      val label =
        when {
          caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
          caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Cellular"
          caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
          else -> if (validated) "Connected" else "Offline"
        }
      validated to label
    } catch (_: Exception) {
      true to "Unknown"
    }
  }

  private fun folderSizeBytes(dir: File): Long {
    if (!dir.exists()) return 0L
    return dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
  }
}
