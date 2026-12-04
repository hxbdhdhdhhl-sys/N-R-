package com.example.data.cloud

import android.content.Context
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.NoCredentialException
import com.example.R
import com.example.core.NurCrashRecorder
import com.example.data.local.BookmarkEntity
import com.example.data.local.FavoriteCityEntity
import com.example.data.local.HifzAndGoalDao
import com.example.data.local.HifzProgressEntity
import com.example.data.local.PreferencesDataStore
import com.example.data.local.UserLocalDao
import com.example.data.local.WorshipLogEntity
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

sealed interface CloudAuthResult {
  data class Success(val user: FirebaseUser) : CloudAuthResult
  data object Cancelled : CloudAuthResult
  data object NoCredential : CloudAuthResult
  data class Error(val message: String) : CloudAuthResult
}

data class CloudSyncSummary(
  val syncedBookmarks: Int,
  val syncedCities: Int,
  val syncedWorshipLogs: Int,
  val syncedHifzEntries: Int,
  val timestampMs: Long,
)

fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
  val listener = FirebaseAuth.AuthStateListener { auth -> trySend(auth.currentUser) }
  addAuthStateListener(listener)
  awaitClose { removeAuthStateListener(listener) }
}

class NurCloudAuthManager(private val appContext: Context) {
  private val auth: FirebaseAuth = Firebase.auth

  private fun resolveWebClientId(): String {
    return appContext.getString(R.string.default_web_client_id)
  }

  suspend fun signInWithGoogle(activityContext: Context): CloudAuthResult {
    return try {
      val cm = CredentialManager.create(activityContext)
      val googleOption = GetSignInWithGoogleOption.Builder(resolveWebClientId()).build()
      val request = GetCredentialRequest.Builder().addCredentialOption(googleOption).build()
      val result = cm.getCredential(request = request, context = activityContext)
      val cred = result.credential
      if (cred is CustomCredential && cred.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
        val idToken = GoogleIdTokenCredential.createFrom(cred.data).idToken
        val firebaseCred = GoogleAuthProvider.getCredential(idToken, null)
        val authRes = auth.signInWithCredential(firebaseCred).await()
        val user = authRes.user
        if (user != null) {
          CloudAuthResult.Success(user)
        } else {
          CloudAuthResult.Error("Google Sign-In completed without an active user session.")
        }
      } else {
        CloudAuthResult.Error("Unsupported credential type returned.")
      }
    } catch (e: GetCredentialCancellationException) {
      Log.w(TAG, "Google Sign-In cancelled by user or play services config", e)
      NurCrashRecorder.recordEvent("SYNC", "WARN", "Google Sign-In cancelled: ${e.message}")
      CloudAuthResult.Cancelled
    } catch (e: NoCredentialException) {
      Log.w(TAG, "No Google credential available on device", e)
      CloudAuthResult.NoCredential
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Log.e(TAG, "Google Sign-In failed", e)
      NurCrashRecorder.recordEvent("SYNC", "ERROR", "Google Sign-In error: ${e.message}")
      CloudAuthResult.Error(e.localizedMessage ?: "Google Sign-In failed.")
    }
  }

  suspend fun trySilentSignIn(activityContext: Context): CloudAuthResult {
    if (auth.currentUser != null) {
      return CloudAuthResult.Success(auth.currentUser!!)
    }
    return try {
      val cm = CredentialManager.create(activityContext)
      val silentOption =
        GetGoogleIdOption.Builder()
          .setFilterByAuthorizedAccounts(true)
          .setServerClientId(resolveWebClientId())
          .setAutoSelectEnabled(true)
          .build()
      val request = GetCredentialRequest.Builder().addCredentialOption(silentOption).build()
      val result = cm.getCredential(request = request, context = activityContext)
      val cred = result.credential
      if (cred is CustomCredential && cred.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
        val idToken = GoogleIdTokenCredential.createFrom(cred.data).idToken
        val authRes = auth.signInWithCredential(GoogleAuthProvider.getCredential(idToken, null)).await()
        authRes.user?.let { CloudAuthResult.Success(it) } ?: CloudAuthResult.NoCredential
      } else {
        CloudAuthResult.NoCredential
      }
    } catch (e: CancellationException) {
      throw e
    } catch (_: Exception) {
      CloudAuthResult.NoCredential
    }
  }

  suspend fun signOut() {
    withContext(NonCancellable) {
      runCatching { CredentialManager.create(appContext).clearCredentialState(ClearCredentialStateRequest()) }
      auth.signOut()
    }
  }

  private companion object {
    const val TAG = "NurCloudAuth"
  }
}

class NurCloudSyncRepository(
  private val db: FirebaseFirestore,
  private val userLocalDao: UserLocalDao,
  private val hifzDao: HifzAndGoalDao,
  private val prefsStore: PreferencesDataStore,
  private val auth: FirebaseAuth = Firebase.auth,
) {
  constructor(
    context: Context,
    userLocalDao: UserLocalDao,
    hifzDao: HifzAndGoalDao,
    prefsStore: PreferencesDataStore,
  ) : this(
    db = FirebaseFirestore.getInstance(context.applicationContext.getString(R.string.firestore_database_id)),
    userLocalDao = userLocalDao,
    hifzDao = hifzDao,
    prefsStore = prefsStore,
  )

  suspend fun syncAllForSignedInUser(): Result<CloudSyncSummary> =
    withContext(Dispatchers.IO) {
      val user =
        auth.currentUser
          ?: return@withContext Result.failure(IllegalStateException("Google Sign-In required before cloud sync."))
      val uid = user.uid
      if (!uid.matches(Regex("^[a-zA-Z0-9_\\-]{1,128}$"))) {
        return@withContext Result.failure(IllegalArgumentException("Invalid authenticated user identifier."))
      }

      try {
        val prefs = prefsStore.preferencesFlow.first()

        // 1. Sync User Profile (merge local + cloud keeping highest progress)
        val userDocRef = db.collection("users").document(uid)
        val remoteProfileSnap = userDocRef.get().await()
        if (remoteProfileSnap.exists()) {
          val remote =
            remoteProfileSnap.toObject(CloudUserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
          if (remote != null) {
            val mergedKhatmah = maxOf(prefs.khatmahPage, remote.khatmahPage.toInt().coerceIn(1, 604))
            val mergedPagesRead = maxOf(prefs.quranPagesRead, remote.quranPagesRead)
            val mergedTasbih = maxOf(prefs.localTasbihCount, remote.totalTasbihCount)
            if (mergedKhatmah > prefs.khatmahPage) {
              prefsStore.saveKhatmahProgress(mergedKhatmah, (mergedPagesRead - prefs.quranPagesRead).coerceAtLeast(0L))
            }
            if (mergedTasbih > prefs.localTasbihCount) {
              prefsStore.saveLocalTasbih(mergedTasbih)
            }
            if (prefs.displayName.isBlank() && remote.displayName.isNotBlank()) {
              prefsStore.setDisplayName(remote.displayName)
            }
            val updatedProfile =
              CloudUserProfile(
                userId = uid,
                displayName = prefs.displayName.ifBlank { user.displayName ?: remote.displayName }.ifBlank { "NŪR Companion" },
                email = user.email.orEmpty(),
                role = "user",
                language = prefs.language,
                themeMode = prefs.themeMode,
                preferredReciterId = prefs.preferredReciterId,
                calculationMethod = prefs.calculationMethodId,
                khatmahPage = mergedKhatmah.toLong(),
                dailyKhatmahGoalPages = prefs.dailyKhatmahGoalPages.toLong(),
                totalTasbihCount = mergedTasbih,
                quranPagesRead = mergedPagesRead,
              )
            userDocRef.update(updatedProfile.toUpdateMap()).await()
          }
        } else {
          val initialProfile =
            CloudUserProfile(
              userId = uid,
              displayName = prefs.displayName.ifBlank { user.displayName ?: "NŪR Companion" },
              email = user.email.orEmpty(),
              role = "user",
              language = prefs.language,
              themeMode = prefs.themeMode,
              preferredReciterId = prefs.preferredReciterId,
              calculationMethod = prefs.calculationMethodId,
              khatmahPage = prefs.khatmahPage.toLong(),
              dailyKhatmahGoalPages = prefs.dailyKhatmahGoalPages.toLong(),
              totalTasbihCount = prefs.localTasbihCount,
              quranPagesRead = prefs.quranPagesRead,
            )
          userDocRef.set(initialProfile.toCreateMap()).await()
        }

        // 2. Sync Bookmarks (bidirectional union by id)
        val bookmarksCol = userDocRef.collection("bookmarks")
        val remoteBookmarks =
          bookmarksCol.get().await().toObjects(CloudBookmark::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        val localBookmarks = userLocalDao.getBookmarksOnce()
        val remoteBookmarkIds = remoteBookmarks.map { it.id }.toSet()
        val localBookmarkIds = localBookmarks.map { it.id }.toSet()

        var bookmarksSynced = 0
        for (rb in remoteBookmarks) {
          if (rb.id !in localBookmarkIds && rb.id.isNotBlank()) {
            userLocalDao.upsertBookmark(
              BookmarkEntity(
                id = rb.id,
                surahNumber = rb.surahNumber.toInt().coerceIn(1, 114),
                ayahNumber = rb.ayahNumber.toInt().coerceIn(1, 286),
                surahName = rb.surahName,
                ayahText = rb.ayahText,
                note = rb.note,
                createdAtMs = rb.createdAt?.toDate()?.time ?: System.currentTimeMillis(),
              )
            )
            bookmarksSynced++
          }
        }
        for (lb in localBookmarks) {
          val docId = lb.id.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(120)
          if (docId !in remoteBookmarkIds) {
            val payload =
              CloudBookmark(
                userId = uid,
                surahNumber = lb.surahNumber.toLong(),
                ayahNumber = lb.ayahNumber.toLong(),
                surahName = lb.surahName,
                ayahText = lb.ayahText,
                note = lb.note,
              ).toCreateMap()
            bookmarksCol.document(docId).set(payload).await()
            bookmarksSynced++
          }
        }

        // 3. Sync Favorite Cities
        val citiesCol = userDocRef.collection("favorite_cities")
        val remoteCities =
          citiesCol.get().await().toObjects(CloudFavoriteCity::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        val localCities = userLocalDao.getFavoriteCitiesOnce()
        val remoteCityIds = remoteCities.map { it.cityId }.toSet()
        val localCityIds = localCities.map { it.cityId }.toSet()

        var citiesSynced = 0
        for (rc in remoteCities) {
          if (rc.cityId !in localCityIds && rc.cityId.isNotBlank()) {
            userLocalDao.upsertFavoriteCity(
              FavoriteCityEntity(
                cityId = rc.cityId,
                cityName = rc.cityName,
                country = rc.country,
                zoneId = rc.zoneId,
                latitude = rc.latitude,
                longitude = rc.longitude,
                createdAtMs = rc.createdAt?.toDate()?.time ?: System.currentTimeMillis(),
              )
            )
            citiesSynced++
          }
        }
        for (lc in localCities) {
          val docId = lc.cityId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(120)
          if (lc.cityId !in remoteCityIds) {
            citiesCol.document(docId).set(
              CloudFavoriteCity(
                userId = uid,
                cityId = docId,
                cityName = lc.cityName,
                country = lc.country,
                zoneId = lc.zoneId,
                latitude = lc.latitude,
                longitude = lc.longitude,
              ).toCreateMap()
            ).await()
            citiesSynced++
          }
        }

        // 4. Sync Recent Worship Logs
        val worshipCol = userDocRef.collection("worship_logs")
        val remoteLogs =
          worshipCol.get().await().toObjects(CloudWorshipLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        val localLogs = userLocalDao.observeWorshipLogs().first()
        val remoteLogByDate = remoteLogs.associateBy { it.dateKey }
        val localLogByDate = localLogs.associateBy { it.dateKey }

        var logsSynced = 0
        for (rl in remoteLogs) {
          if (rl.dateKey.matches(Regex("^\\d{4}-\\d{2}-\\d{2}$")) && rl.dateKey !in localLogByDate) {
            userLocalDao.upsertWorshipLog(
              WorshipLogEntity(
                dateKey = rl.dateKey,
                fajr = rl.fajr,
                dhuhr = rl.dhuhr,
                asr = rl.asr,
                maghrib = rl.maghrib,
                isha = rl.isha,
                morningAdhkar = rl.morningAdhkar,
                eveningAdhkar = rl.eveningAdhkar,
                fasting = rl.fasting,
                quranPagesRead = rl.quranPagesRead,
                tasbihCount = rl.tasbihCount,
                updatedAtMs = rl.updatedAt?.toDate()?.time ?: System.currentTimeMillis(),
              )
            )
            logsSynced++
          }
        }
        for (ll in localLogs) {
          if (!ll.dateKey.matches(Regex("^\\d{4}-\\d{2}-\\d{2}$"))) continue
          val existingRemote = remoteLogByDate[ll.dateKey]
          val payload =
            CloudWorshipLog(
              userId = uid,
              dateKey = ll.dateKey,
              fajr = ll.fajr || (existingRemote?.fajr == true),
              dhuhr = ll.dhuhr || (existingRemote?.dhuhr == true),
              asr = ll.asr || (existingRemote?.asr == true),
              maghrib = ll.maghrib || (existingRemote?.maghrib == true),
              isha = ll.isha || (existingRemote?.isha == true),
              morningAdhkar = ll.morningAdhkar || (existingRemote?.morningAdhkar == true),
              eveningAdhkar = ll.eveningAdhkar || (existingRemote?.eveningAdhkar == true),
              fasting = ll.fasting || (existingRemote?.fasting == true),
              quranPagesRead = maxOf(ll.quranPagesRead, existingRemote?.quranPagesRead ?: 0L),
              tasbihCount = maxOf(ll.tasbihCount, existingRemote?.tasbihCount ?: 0L),
            )
          if (existingRemote == null) {
            worshipCol.document(ll.dateKey).set(payload.toCreateMap()).await()
          } else {
            worshipCol.document(ll.dateKey).update(
              mapOf(
                "fajr" to payload.fajr,
                "dhuhr" to payload.dhuhr,
                "asr" to payload.asr,
                "maghrib" to payload.maghrib,
                "isha" to payload.isha,
                "morningAdhkar" to payload.morningAdhkar,
                "eveningAdhkar" to payload.eveningAdhkar,
                "fasting" to payload.fasting,
                "quranPagesRead" to payload.quranPagesRead,
                "tasbihCount" to payload.tasbihCount,
                "updatedAt" to FieldValue.serverTimestamp(),
              )
            ).await()
          }
          logsSynced++
        }

        // 5. Sync Hifz Progress
        val hifzCol = userDocRef.collection("hifz")
        val remoteHifz =
          hifzCol.get().await().toObjects(CloudHifzProgress::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        val localHifz = hifzDao.observeHifzProgress().first()
        val remoteHifzMap = remoteHifz.associateBy { it.surahNumber.toInt() }
        val localHifzMap = localHifz.associateBy { it.surahNumber }

        var hifzSynced = 0
        for (rh in remoteHifz) {
          val surahNum = rh.surahNumber.toInt().coerceIn(1, 114)
          val local = localHifzMap[surahNum]
          if (local == null || rh.masteryPercent > local.masteryPercent) {
            hifzDao.upsertHifz(
              HifzProgressEntity(
                surahNumber = surahNum,
                memorizedAyahs = rh.memorizedAyahs.toInt(),
                totalAyahs = rh.totalAyahs.toInt().coerceAtLeast(1),
                revisionCount = maxOf(rh.revisionCount.toInt(), local?.revisionCount ?: 0),
                masteryPercent = rh.masteryPercent.toInt().coerceIn(0, 100),
                lastReviewedMs = System.currentTimeMillis(),
                nextReviewMs = System.currentTimeMillis() + 3L * 86_400_000L,
                notes = rh.notes,
              )
            )
            hifzSynced++
          }
        }
        for (lh in localHifz) {
          val docKey = "surah_${lh.surahNumber}"
          val existingRemote = remoteHifzMap[lh.surahNumber]
          val payload =
            CloudHifzProgress(
              userId = uid,
              surahNumber = lh.surahNumber.toLong(),
              memorizedAyahs = lh.memorizedAyahs.toLong(),
              totalAyahs = lh.totalAyahs.toLong(),
              revisionCount = lh.revisionCount.toLong(),
              masteryPercent = lh.masteryPercent.toLong(),
              notes = lh.notes,
            )
          if (existingRemote == null) {
            hifzCol.document(docKey).set(payload.toCreateMap()).await()
          } else if (lh.masteryPercent >= existingRemote.masteryPercent) {
            hifzCol.document(docKey).update(
              mapOf(
                "memorizedAyahs" to payload.memorizedAyahs,
                "totalAyahs" to payload.totalAyahs,
                "revisionCount" to payload.revisionCount,
                "masteryPercent" to payload.masteryPercent,
                "notes" to payload.notes,
                "updatedAt" to FieldValue.serverTimestamp(),
              )
            ).await()
          }
          hifzSynced++
        }

        val now = System.currentTimeMillis()
        prefsStore.setCloudSyncEnabled(true)
        prefsStore.saveLastCloudSyncMs(now)

        Result.success(
          CloudSyncSummary(
            syncedBookmarks = bookmarksSynced,
            syncedCities = citiesSynced,
            syncedWorshipLogs = logsSynced,
            syncedHifzEntries = hifzSynced,
            timestampMs = now,
          )
        )
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "users/$uid")
        Result.failure(e)
      }
    }
}
