package com.example.data.studio

import android.content.ContentResolver
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import com.example.data.local.ImportedApkEntity
import com.example.data.local.StudioDao
import java.io.ByteArrayInputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.security.MessageDigest
import java.security.cert.CertificateFactory
import java.security.cert.X509Certificate
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

object ApkComparisonLogic {
  fun compare(left: ApkInspectionReport, right: ApkInspectionReport): ApkComparisonReport {
    val leftPerms = left.permissions.toSet()
    val rightPerms = right.permissions.toSet()
    return ApkComparisonReport(
      leftApk = left,
      rightApk = right,
      versionCodeDelta = right.versionCode - left.versionCode,
      sizeDeltaBytes = right.fileSizeBytes - left.fileSizeBytes,
      minSdkChanged = left.minSdk != right.minSdk,
      targetSdkChanged = left.targetSdk != right.targetSdk,
      signatureMatches =
        left.signingCertSha256.isNotBlank() &&
          left.signingCertSha256.equals(right.signingCertSha256, ignoreCase = true),
      addedPermissions = (rightPerms - leftPerms).sorted(),
      removedPermissions = (leftPerms - rightPerms).sorted(),
    )
  }
}

data class AppDebugDownloadResult(
  val fileName: String,
  val locationLabel: String,
  val sizeBytes: Long,
  val sha256: String,
  val savedToPublicDownloads: Boolean,
  val exportedUriString: String = "",
)

class ApkManagerRepository(
  private val context: Context,
  private val studioDao: StudioDao,
) {
  val apkVaultRoot: File = File(context.filesDir, "nur_apk_vault").apply { mkdirs() }
  val apkExportsDir: File = File(context.filesDir, "nur_exports/apks").apply { mkdirs() }

  val importedApksFlow: Flow<List<ApkInspectionReport>> =
    studioDao.observeImportedApks().map { entities -> entities.map { it.toReport() } }

  suspend fun importApkFromUri(contentResolver: ContentResolver, uri: Uri): Result<ApkInspectionReport> =
    withContext(Dispatchers.IO) {
      runCatching {
        val rawName = resolveDisplayName(contentResolver, uri) ?: "imported_app.apk"
        val safeName = WorkspacePathSafety.sanitizeFileName(rawName).let {
          if (it.lowercase().endsWith(".apk")) it else "$it.apk"
        }
        val tmpFile = File(apkVaultRoot, "tmp_${System.currentTimeMillis()}.apk")
        contentResolver.openInputStream(uri)?.use { input ->
          FileOutputStream(tmpFile).use { out -> input.copyTo(out) }
        } ?: error("Unable to open selected APK file")

        try {
          ingestAndInspectApkFile(tmpFile, safeName, isSelfApp = false)
        } finally {
          if (tmpFile.exists()) tmpFile.delete()
        }
      }
    }

  /**
   * Imports the currently installed NŪR base APK (read-only copy from PackageManager sourceDir)
   * for genuine inspection, versioning, integrity verification, and archival export.
   */
  suspend fun importCurrentNurApk(): Result<ApkInspectionReport> =
    withContext(Dispatchers.IO) {
      runCatching {
        val sourcePath = context.applicationInfo.sourceDir
        val sourceFile = File(sourcePath)
        require(sourceFile.exists() && sourceFile.canRead()) { "Installed APK is not readable" }
        val tmpCopy = File(apkVaultRoot, "tmp_self_${System.currentTimeMillis()}.apk")
        sourceFile.copyTo(tmpCopy, overwrite = true)
        try {
          ingestAndInspectApkFile(
            sourceTempFile = tmpCopy,
            displayFileName = "NUR_base_v1.apk",
            isSelfApp = true,
          )
        } finally {
          if (tmpCopy.exists()) tmpCopy.delete()
        }
      }
    }

  suspend fun verifyApkIntegrity(apkId: String): Result<ApkInspectionReport> =
    withContext(Dispatchers.IO) {
      runCatching {
        val entity = studioDao.getApkById(apkId) ?: error("APK record not found")
        val vaultedFile = File(entity.vaultedPath)
        require(vaultedFile.exists()) { "Original APK file missing from vault" }

        val currentSha256 = computeDigestHex(vaultedFile, "SHA-256")
        val hashMatches = currentSha256.equals(entity.sha256, ignoreCase = true)
        val zipCheck = inspectZipIntegrity(vaultedFile)
        val passed = hashMatches && zipCheck.first
        val notes =
          buildString {
            append(if (hashMatches) "SHA-256 matched vault checksum." else "SHA-256 MISMATCH! File altered.")
            append(" ")
            append(zipCheck.second)
          }

        val updated =
          entity.copy(
            integrityPassed = passed,
            integrityNotes = notes,
          )
        studioDao.upsertApk(updated)
        updated.toReport()
      }
    }

  suspend fun copyVaultedApkToExports(apkId: String): Result<File> =
    withContext(Dispatchers.IO) {
      runCatching {
        val entity = studioDao.getApkById(apkId) ?: error("APK record not found")
        val src = File(entity.vaultedPath)
        require(src.exists()) { "Vaulted APK missing" }
        val verified = verifyApkIntegrity(apkId).getOrThrow()
        require(verified.integrityPassed) { "Integrity verification failed; export aborted" }
        val safePkg = entity.packageName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
        val dest = File(apkExportsDir, "${safePkg}_v${entity.versionName}_${entity.versionCode}.apk")
        src.copyTo(dest, overwrite = true)
        dest
      }
    }

  suspend fun exportApkToUri(apkId: String, contentResolver: ContentResolver, destUri: Uri): Result<Unit> =
    withContext(Dispatchers.IO) {
      runCatching {
        val entity = studioDao.getApkById(apkId) ?: error("APK record not found")
        val src = File(entity.vaultedPath)
        require(src.exists()) { "Vaulted APK missing" }
        contentResolver.openOutputStream(destUri)?.use { out ->
          FileInputStream(src).use { input -> input.copyTo(out) }
        } ?: error("Unable to write to selected destination")
        Unit
      }
    }

  fun resolveInstalledApkFile(): File {
    val sourcePath = context.applicationInfo.sourceDir
    require(!sourcePath.isNullOrBlank()) { "Installed APK path is unavailable" }
    val sourceFile = File(sourcePath)
    require(sourceFile.exists() && sourceFile.canRead()) { "Installed app-debug.apk is not readable" }
    return sourceFile
  }

  /**
   * Downloads a verified copy of the running app-debug.apk into the device's Downloads
   * collection on Android 10+ (zero permissions via MediaStore.Downloads) or the app's
   * dedicated export directory as a fallback on older API levels.
   */
  suspend fun downloadAppDebugApkToDownloads(fileName: String = "app-debug.apk"): Result<AppDebugDownloadResult> =
    withContext(Dispatchers.IO) {
      runCatching {
        val sourceFile = resolveInstalledApkFile()
        val safeName =
          WorkspacePathSafety.sanitizeFileName(fileName).let {
            if (it.lowercase(Locale.US).endsWith(".apk")) it else "$it.apk"
          }
        val sha256 = computeDigestHex(sourceFile, "SHA-256")
        val sizeBytes = sourceFile.length()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
          val resolver = context.contentResolver
          val values =
            ContentValues().apply {
              put(MediaStore.MediaColumns.DISPLAY_NAME, safeName)
              put(MediaStore.MediaColumns.MIME_TYPE, "application/vnd.android.package-archive")
              put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
              put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
          val uri = runCatching { resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) }.getOrNull()
          if (uri != null) {
            val wroteCleanly =
              runCatching {
                resolver.openOutputStream(uri)?.use { out ->
                  FileInputStream(sourceFile).use { input -> input.copyTo(out) }
                } ?: error("Unable to open Downloads output stream")
                values.clear()
                values.put(MediaStore.MediaColumns.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
                true
              }.getOrElse {
                runCatching { resolver.delete(uri, null, null) }
                false
              }

            if (wroteCleanly) {
              return@runCatching AppDebugDownloadResult(
                fileName = safeName,
                locationLabel = "Downloads/$safeName",
                sizeBytes = sizeBytes,
                sha256 = sha256,
                savedToPublicDownloads = true,
                exportedUriString = uri.toString(),
              )
            }
          }
        }

        val fallbackDest = File(apkExportsDir, safeName)
        sourceFile.copyTo(fallbackDest, overwrite = true)
        AppDebugDownloadResult(
          fileName = safeName,
          locationLabel = "nur_exports/apks/$safeName",
          sizeBytes = sizeBytes,
          sha256 = sha256,
          savedToPublicDownloads = false,
          exportedUriString = Uri.fromFile(fallbackDest).toString(),
        )
      }
    }

  /**
   * Streams the running app-debug.apk directly into a user-selected Storage Access Framework URI.
   */
  suspend fun exportCurrentAppDebugApkToUri(
    contentResolver: ContentResolver,
    destUri: Uri,
    fileName: String = "app-debug.apk",
  ): Result<AppDebugDownloadResult> =
    withContext(Dispatchers.IO) {
      runCatching {
        val sourceFile = resolveInstalledApkFile()
        val resolvedName = resolveDisplayName(contentResolver, destUri) ?: fileName
        val sha256 = computeDigestHex(sourceFile, "SHA-256")
        val sizeBytes = sourceFile.length()
        contentResolver.openOutputStream(destUri)?.use { out ->
          FileInputStream(sourceFile).use { input -> input.copyTo(out) }
        } ?: error("Unable to write app-debug.apk to selected destination")
        AppDebugDownloadResult(
          fileName = resolvedName,
          locationLabel = resolvedName,
          sizeBytes = sizeBytes,
          sha256 = sha256,
          savedToPublicDownloads = true,
          exportedUriString = destUri.toString(),
        )
      }
    }

  suspend fun deleteImportedApk(apkId: String) =
    withContext(Dispatchers.IO) {
      val entity = studioDao.getApkById(apkId)
      if (entity != null) {
        File(entity.vaultedPath).let { f ->
          if (f.exists()) {
            f.setWritable(true)
            f.delete()
          }
        }
        studioDao.deleteApk(apkId)
      }
    }

  private suspend fun ingestAndInspectApkFile(
    sourceTempFile: File,
    displayFileName: String,
    isSelfApp: Boolean,
  ): ApkInspectionReport {
    require(sourceTempFile.length() > 22L) { "File is too small to be a valid APK" }
    val magic = ByteArray(2)
    FileInputStream(sourceTempFile).use { it.read(magic) }
    require(magic[0] == 0x50.toByte() && magic[1] == 0x4B.toByte()) {
      "Selected file is not a valid ZIP/APK archive"
    }

    val sha256 = computeDigestHex(sourceTempFile, "SHA-256")
    val md5 = computeDigestHex(sourceTempFile, "MD5")
    val zipScan = inspectZipContents(sourceTempFile)
    require(zipScan.hasAndroidManifest) { "Archive does not contain AndroidManifest.xml" }

    val vaultFileName = "${sha256.take(12)}_${WorkspacePathSafety.sanitizeFileName(displayFileName)}"
    val vaultedFile = File(apkVaultRoot, vaultFileName)
    if (!vaultedFile.exists()) {
      sourceTempFile.copyTo(vaultedFile, overwrite = true)
    }
    vaultedFile.setReadOnly()

    val pm = context.packageManager
    val flags =
      PackageManager.GET_ACTIVITIES or
        PackageManager.GET_SERVICES or
        PackageManager.GET_PERMISSIONS or
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
          PackageManager.GET_SIGNING_CERTIFICATES
        } else {
          @Suppress("DEPRECATION")
          PackageManager.GET_SIGNATURES
        }

    val pkgInfo: PackageInfo? =
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        pm.getPackageArchiveInfo(vaultedFile.absolutePath, PackageManager.PackageInfoFlags.of(flags.toLong()))
      } else {
        @Suppress("DEPRECATION")
        pm.getPackageArchiveInfo(vaultedFile.absolutePath, flags)
      }

    val appInfo = pkgInfo?.applicationInfo
    if (appInfo != null) {
      appInfo.sourceDir = vaultedFile.absolutePath
      appInfo.publicSourceDir = vaultedFile.absolutePath
    }

    val appName =
      runCatching { appInfo?.loadLabel(pm)?.toString() }.getOrNull()
        ?.takeIf { it.isNotBlank() }
        ?: pkgInfo?.packageName
        ?: displayFileName.removeSuffix(".apk")
    val packageName = pkgInfo?.packageName ?: "unknown.package"
    val versionName = pkgInfo?.versionName ?: "1.0"
    val versionCode =
      if (pkgInfo == null) 1L
      else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) pkgInfo.longVersionCode
      else @Suppress("DEPRECATION") pkgInfo.versionCode.toLong()
    val minSdk = appInfo?.minSdkVersion ?: 21
    val targetSdk = appInfo?.targetSdkVersion ?: 34
    val permissions = pkgInfo?.requestedPermissions?.toList().orEmpty()
    val activitiesCount = pkgInfo?.activities?.size ?: 0
    val servicesCount = pkgInfo?.services?.size ?: 0

    val cert = extractX509Certificate(pkgInfo, vaultedFile)
    val certSubject = cert?.subjectX500Principal?.name ?: "No v1/v2 certificate parsed"
    val certIssuer = cert?.issuerX500Principal?.name ?: "Unknown"
    val certSha256 =
      cert?.let {
        MessageDigest.getInstance("SHA-256").digest(it.encoded).joinToString(":") { b -> "%02X".format(b) }
      } ?: ""
    val sigAlg = cert?.sigAlgName ?: "Unknown"
    val df = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    val validFrom = cert?.notBefore?.let { df.format(it) } ?: "-"
    val validTo = cert?.notAfter?.let { df.format(it) } ?: "-"
    val isDebugSigned = certSubject.contains("Android Debug", ignoreCase = true)

    val (zipOk, zipMsg) = inspectZipIntegrity(vaultedFile)
    val id = "apk_${sha256.take(16)}"

    val entity =
      ImportedApkEntity(
        id = id,
        fileName = displayFileName,
        vaultedPath = vaultedFile.absolutePath,
        sha256 = sha256,
        md5 = md5,
        fileSizeBytes = vaultedFile.length(),
        appName = appName,
        packageName = packageName,
        versionName = versionName,
        versionCode = versionCode,
        minSdk = minSdk,
        targetSdk = targetSdk,
        permissionsJoined = permissions.joinToString("\n"),
        activitiesCount = activitiesCount,
        servicesCount = servicesCount,
        dexCount = zipScan.dexCount,
        abiListJoined = zipScan.abis.joinToString(","),
        signingCertSubject = certSubject,
        signingCertIssuer = certIssuer,
        signingCertSha256 = certSha256,
        signingAlgorithm = sigAlg,
        validFrom = validFrom,
        validTo = validTo,
        isDebugSigned = isDebugSigned,
        integrityPassed = zipOk && pkgInfo != null,
        integrityNotes = if (pkgInfo != null) zipMsg else "Warning: PackageManager could not parse manifest metadata. $zipMsg",
        isOriginalPreserved = true,
        isSelfApp = isSelfApp,
        importedAtMs = System.currentTimeMillis(),
      )
    studioDao.upsertApk(entity)
    return entity.toReport()
  }

  private data class ZipContentScan(
    val hasAndroidManifest: Boolean,
    val dexCount: Int,
    val abis: List<String>,
  )

  private fun inspectZipContents(file: File): ZipContentScan {
    var hasManifest = false
    var dexCount = 0
    val abis = sortedSetOf<String>()
    ZipFile(file).use { zip ->
      val entries = zip.entries()
      while (entries.hasMoreElements()) {
        val name = entries.nextElement().name
        if (name == "AndroidManifest.xml") hasManifest = true
        if (Regex("""^classes\d*\.dex$""").matches(name)) dexCount++
        if (name.startsWith("lib/") && name.count { it == '/' } >= 2) {
          abis.add(name.substringAfter("lib/").substringBefore('/'))
        }
      }
    }
    return ZipContentScan(hasManifest, dexCount, abis.toList())
  }

  private fun inspectZipIntegrity(file: File): Pair<Boolean, String> {
    return runCatching {
      var entryCount = 0
      var hasManifest = false
      var hasMetaInfManifest = false
      ZipFile(file).use { zip ->
        val entries = zip.entries()
        val buf = ByteArray(4096)
        while (entries.hasMoreElements()) {
          val e = entries.nextElement()
          entryCount++
          if (e.name == "AndroidManifest.xml") hasManifest = true
          if (e.name == "META-INF/MANIFEST.MF") hasMetaInfManifest = true
          if (!e.isDirectory) {
            zip.getInputStream(e).use { stream ->
              while (stream.read(buf) >= 0) {
                // Reading stream validates ZIP CRC32 automatically
              }
            }
          }
        }
      }
      val ok = hasManifest && entryCount > 0
      val note =
        "ZIP CRC verified ($entryCount entries)." +
          if (hasMetaInfManifest) " META-INF/MANIFEST.MF present." else " APK v2/v3 block signing."
      ok to note
    }.getOrElse { err ->
      false to "Corrupt archive: ${err.localizedMessage ?: "read failure"}"
    }
  }

  private fun extractX509Certificate(pkgInfo: PackageInfo?, apkFile: File): X509Certificate? {
    val certFactory = CertificateFactory.getInstance("X.509")
    val signatureBytes: ByteArray? =
      if (pkgInfo != null) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
          val info = pkgInfo.signingInfo
          val signers = info?.apkContentsSigners ?: info?.signingCertificateHistory
          signers?.firstOrNull()?.toByteArray()
        } else {
          @Suppress("DEPRECATION")
          pkgInfo.signatures?.firstOrNull()?.toByteArray()
        }
      } else null

    if (signatureBytes != null) {
      runCatching {
        return certFactory.generateCertificate(ByteArrayInputStream(signatureBytes)) as? X509Certificate
      }
    }

    // Fallback: inspect META-INF/*.RSA|DSA|EC inside the archive
    runCatching {
      ZipFile(apkFile).use { zip ->
        val entries = zip.entries()
        while (entries.hasMoreElements()) {
          val e = entries.nextElement()
          val up = e.name.uppercase(Locale.US)
          if (up.startsWith("META-INF/") && (up.endsWith(".RSA") || up.endsWith(".DSA") || up.endsWith(".EC"))) {
            zip.getInputStream(e).use { stream ->
              val certs = certFactory.generateCertificates(stream)
              val first = certs.firstOrNull() as? X509Certificate
              if (first != null) return first
            }
          }
        }
      }
    }
    return null
  }

  private fun computeDigestHex(file: File, algorithm: String): String {
    val md = MessageDigest.getInstance(algorithm)
    val buf = ByteArray(8192)
    FileInputStream(file).use { input ->
      var r = input.read(buf)
      while (r > 0) {
        md.update(buf, 0, r)
        r = input.read(buf)
      }
    }
    return md.digest().joinToString("") { "%02x".format(it) }
  }

  private fun resolveDisplayName(resolver: ContentResolver, uri: Uri): String? {
    resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
      if (cursor.moveToFirst()) {
        val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
        if (idx >= 0) return cursor.getString(idx)
      }
    }
    return uri.lastPathSegment?.substringAfterLast('/')
  }

  private fun ImportedApkEntity.toReport(): ApkInspectionReport =
    ApkInspectionReport(
      id = id,
      fileName = fileName,
      vaultedPath = vaultedPath,
      sha256 = sha256,
      md5 = md5,
      fileSizeBytes = fileSizeBytes,
      appName = appName,
      packageName = packageName,
      versionName = versionName,
      versionCode = versionCode,
      minSdk = minSdk,
      targetSdk = targetSdk,
      permissions = permissionsJoined.split('\n').filter { it.isNotBlank() },
      activitiesCount = activitiesCount,
      servicesCount = servicesCount,
      dexCount = dexCount,
      abiList = abiListJoined.split(',').filter { it.isNotBlank() },
      signingCertSubject = signingCertSubject,
      signingCertIssuer = signingCertIssuer,
      signingCertSha256 = signingCertSha256,
      signingAlgorithm = signingAlgorithm,
      validFrom = validFrom,
      validTo = validTo,
      isDebugSigned = isDebugSigned,
      integrityPassed = integrityPassed,
      integrityNotes = integrityNotes,
      isOriginalPreserved = isOriginalPreserved,
      isSelfApp = isSelfApp,
      importedAtMs = importedAtMs,
    )
}
