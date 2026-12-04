package com.example.data.cloud

import android.util.Log
import androidx.annotation.Keep
import com.example.core.NurCrashRecorder
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import kotlinx.coroutines.CancellationException
import org.json.JSONArray
import org.json.JSONObject

enum class OperationType(val value: String) {
  CREATE("create"),
  UPDATE("update"),
  DELETE("delete"),
  LIST("list"),
  GET("get"),
  WRITE("write"),
}

fun handleFirestoreError(exception: Throwable, operationType: OperationType, path: String?): String {
  val causes = generateSequence(exception) { it.cause }
  val rootError =
    causes.firstOrNull { it is FirebaseFirestoreException }
      ?: causes.firstOrNull { it !is CancellationException }
      ?: exception

  val auth = runCatching { FirebaseAuth.getInstance() }.getOrNull()
  val currentUser = auth?.currentUser

  val providerInfoList =
    currentUser?.providerData?.map { provider ->
      JSONObject().apply {
        put("providerId", provider.providerId)
        put("email", provider.email)
      }
    } ?: emptyList()

  val authInfoJson =
    JSONObject().apply {
      put("userId", currentUser?.uid)
      put("email", currentUser?.email)
      put("emailVerified", currentUser?.isEmailVerified)
      put("tenantId", currentUser?.tenantId)
      put("providerInfo", JSONArray(providerInfoList))
    }

  val errorInfoJson =
    JSONObject().apply {
      put("error", rootError.message ?: rootError.toString())
      put("operationType", operationType.value)
      put("path", path)
      put("authInfo", authInfoJson)
    }

  val jsonString = errorInfoJson.toString()
  Log.e("FirestoreError", "Firestore Error: $jsonString")
  NurCrashRecorder.recordEvent("SYNC", "ERROR", "Firestore ${operationType.value} on $path: ${rootError.message}")
  return jsonString
}

@Keep
@IgnoreExtraProperties
data class CloudUserProfile(
  @DocumentId val id: String = "",
  val userId: String = "",
  val displayName: String = "",
  val email: String = "",
  val role: String = "user",
  val language: String = "ar",
  val themeMode: String = "dark",
  val preferredReciterId: String = "ar.alafasy",
  val calculationMethod: String = "UMM_AL_QURA",
  val khatmahPage: Long = 1L,
  val dailyKhatmahGoalPages: Long = 4L,
  val totalTasbihCount: Long = 0L,
  val quranPagesRead: Long = 0L,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
) {
  fun toCreateMap(): Map<String, Any> =
    mapOf(
      "userId" to userId,
      "displayName" to displayName.ifBlank { "NŪR Companion" }.take(80),
      "email" to email.take(160),
      "role" to "user",
      "language" to if (language in setOf("ar", "en")) language else "ar",
      "themeMode" to if (themeMode in setOf("dark", "light", "system")) themeMode else "dark",
      "preferredReciterId" to preferredReciterId.ifBlank { "ar.alafasy" }.take(80),
      "calculationMethod" to calculationMethod.ifBlank { "UMM_AL_QURA" }.take(40),
      "khatmahPage" to khatmahPage.coerceIn(1L, 604L),
      "dailyKhatmahGoalPages" to dailyKhatmahGoalPages.coerceIn(1L, 40L),
      "totalTasbihCount" to totalTasbihCount.coerceIn(0L, 100_000_000L),
      "quranPagesRead" to quranPagesRead.coerceIn(0L, 1_000_000L),
      "createdAt" to FieldValue.serverTimestamp(),
      "updatedAt" to FieldValue.serverTimestamp(),
    )

  fun toUpdateMap(): Map<String, Any> =
    mapOf(
      "displayName" to displayName.ifBlank { "NŪR Companion" }.take(80),
      "email" to email.take(160),
      "language" to if (language in setOf("ar", "en")) language else "ar",
      "themeMode" to if (themeMode in setOf("dark", "light", "system")) themeMode else "dark",
      "preferredReciterId" to preferredReciterId.ifBlank { "ar.alafasy" }.take(80),
      "calculationMethod" to calculationMethod.ifBlank { "UMM_AL_QURA" }.take(40),
      "khatmahPage" to khatmahPage.coerceIn(1L, 604L),
      "dailyKhatmahGoalPages" to dailyKhatmahGoalPages.coerceIn(1L, 40L),
      "totalTasbihCount" to totalTasbihCount.coerceIn(0L, 100_000_000L),
      "quranPagesRead" to quranPagesRead.coerceIn(0L, 1_000_000L),
      "updatedAt" to FieldValue.serverTimestamp(),
    )
}

@Keep
@IgnoreExtraProperties
data class CloudBookmark(
  @DocumentId val id: String = "",
  val userId: String = "",
  val surahNumber: Long = 1L,
  val ayahNumber: Long = 1L,
  val surahName: String = "",
  val ayahText: String = "",
  val note: String = "",
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
) {
  fun toCreateMap(): Map<String, Any> =
    mapOf(
      "userId" to userId,
      "surahNumber" to surahNumber.coerceIn(1L, 114L),
      "ayahNumber" to ayahNumber.coerceIn(1L, 286L),
      "surahName" to surahName.ifBlank { "Surah $surahNumber" }.take(80),
      "ayahText" to ayahText.ifBlank { "Ayah $ayahNumber" }.take(1500),
      "note" to note.take(500),
      "createdAt" to FieldValue.serverTimestamp(),
      "updatedAt" to FieldValue.serverTimestamp(),
    )
}

@Keep
@IgnoreExtraProperties
data class CloudWorshipLog(
  @DocumentId val id: String = "",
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
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
) {
  fun toCreateMap(): Map<String, Any> =
    mapOf(
      "userId" to userId,
      "dateKey" to dateKey,
      "fajr" to fajr,
      "dhuhr" to dhuhr,
      "asr" to asr,
      "maghrib" to maghrib,
      "isha" to isha,
      "morningAdhkar" to morningAdhkar,
      "eveningAdhkar" to eveningAdhkar,
      "fasting" to fasting,
      "quranPagesRead" to quranPagesRead.coerceIn(0L, 1000L),
      "tasbihCount" to tasbihCount.coerceIn(0L, 1_000_000L),
      "createdAt" to FieldValue.serverTimestamp(),
      "updatedAt" to FieldValue.serverTimestamp(),
    )
}

@Keep
@IgnoreExtraProperties
data class CloudFavoriteCity(
  @DocumentId val id: String = "",
  val userId: String = "",
  val cityId: String = "",
  val cityName: String = "",
  val country: String = "",
  val zoneId: String = "",
  val latitude: Double = 0.0,
  val longitude: Double = 0.0,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
) {
  fun toCreateMap(): Map<String, Any> =
    mapOf(
      "userId" to userId,
      "cityId" to cityId.take(100),
      "cityName" to cityName.ifBlank { cityId }.take(120),
      "country" to country.ifBlank { "Global" }.take(120),
      "zoneId" to zoneId.ifBlank { "UTC" }.take(100),
      "latitude" to latitude.coerceIn(-90.0, 90.0),
      "longitude" to longitude.coerceIn(-180.0, 180.0),
      "createdAt" to FieldValue.serverTimestamp(),
      "updatedAt" to FieldValue.serverTimestamp(),
    )
}

@Keep
@IgnoreExtraProperties
data class CloudHifzProgress(
  @DocumentId val id: String = "",
  val userId: String = "",
  val surahNumber: Long = 1L,
  val memorizedAyahs: Long = 0L,
  val totalAyahs: Long = 1L,
  val revisionCount: Long = 0L,
  val masteryPercent: Long = 0L,
  val notes: String = "",
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
) {
  fun toCreateMap(): Map<String, Any> =
    mapOf(
      "userId" to userId,
      "surahNumber" to surahNumber.coerceIn(1L, 114L),
      "memorizedAyahs" to memorizedAyahs.coerceIn(0L, 286L),
      "totalAyahs" to totalAyahs.coerceIn(1L, 286L),
      "revisionCount" to revisionCount.coerceIn(0L, 100_000L),
      "masteryPercent" to masteryPercent.coerceIn(0L, 100L),
      "notes" to notes.take(500),
      "createdAt" to FieldValue.serverTimestamp(),
      "updatedAt" to FieldValue.serverTimestamp(),
    )
}
