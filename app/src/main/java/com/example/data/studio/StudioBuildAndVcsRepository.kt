package com.example.data.studio

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import com.example.data.local.BuildReleaseRecordEntity
import com.example.data.local.ProjectSnapshotEntity
import com.example.data.local.StudioDao
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.math.BigInteger
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.MessageDigest
import java.security.PrivateKey
import java.security.Signature
import java.security.cert.X509Certificate
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import javax.security.auth.x500.X500Principal
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import org.json.JSONObject

class StudioBuildAndVcsRepository(
  private val context: Context,
  private val studioDao: StudioDao,
  private val workspaceRepo: ProjectWorkspaceRepository,
) {
  val snapshotsRoot: File = File(context.filesDir, "nur_workspace/snapshots").apply { mkdirs() }
  val buildsExportDir: File = File(context.filesDir, "nur_exports/builds").apply { mkdirs() }
  val keystoresDir: File = File(context.filesDir, "nur_keystores").apply { mkdirs() }

  val snapshotsFlow: Flow<List<ProjectSnapshotEntity>> = studioDao.observeSnapshots()
  val buildReleasesFlow: Flow<List<BuildReleaseRecordEntity>> = studioDao.observeBuildReleases()

  private val defaultDeveloperAlias = "nur_developer_release_key"

  suspend fun commitSnapshot(versionTag: String, message: String): Result<ProjectSnapshotEntity> =
    withContext(Dispatchers.IO) {
      runCatching {
        val cleanTag = versionTag.trim().ifBlank { "v1.0" }.take(32)
        val cleanMsg = message.trim().ifBlank { "Workspace snapshot" }.take(200)
        val ts = System.currentTimeMillis()
        val id = "snap_$ts"
        val snapDir = File(snapshotsRoot, id).apply { mkdirs() }

        val rootCanonical = workspaceRepo.workspaceRoot.canonicalPath
        var count = 0
        var totalBytes = 0L
        val treeDigest = MessageDigest.getInstance("SHA-256")

        workspaceRepo.workspaceRoot
          .walkTopDown()
          .filter { it.isFile }
          .sortedBy { it.canonicalPath }
          .forEach { file ->
            val rel = file.canonicalPath.removePrefix(rootCanonical).trimStart(File.separatorChar)
            val dest = WorkspacePathSafety.resolveSafeChild(snapDir, rel)
            dest.parentFile?.mkdirs()
            file.copyTo(dest, overwrite = true)
            count++
            totalBytes += file.length()
            treeDigest.update(rel.toByteArray(Charsets.UTF_8))
            treeDigest.update(WorkspacePathSafety.sha256File(file).toByteArray(Charsets.UTF_8))
          }

        val treeHash = treeDigest.digest().joinToString("") { "%02x".format(it) }
        val entity =
          ProjectSnapshotEntity(
            id = id,
            versionTag = cleanTag,
            message = cleanMsg,
            snapshotDirPath = snapDir.absolutePath,
            fileCount = count,
            totalBytes = totalBytes,
            treeSha256 = treeHash,
            parentSnapshotId = "",
            createdAtMs = ts,
          )
        studioDao.insertSnapshot(entity)
        entity
      }
    }

  suspend fun computeDiffAgainstSnapshot(snapshotId: String): Result<List<FileDiffSummary>> =
    withContext(Dispatchers.IO) {
      runCatching {
        val snap = studioDao.getSnapshotById(snapshotId) ?: error("Snapshot not found")
        val snapDir = File(snap.snapshotDirPath)
        require(snapDir.exists()) { "Snapshot directory missing" }

        val snapFiles = collectRelativeTextFiles(snapDir)
        val currFiles = collectRelativeTextFiles(workspaceRepo.workspaceRoot)
        val allPaths = (snapFiles.keys + currFiles.keys).toSortedSet()

        allPaths.mapNotNull { rel ->
          val oldFile = snapFiles[rel]
          val newFile = currFiles[rel]
          when {
            oldFile == null && newFile != null ->
              FileDiffSummary(
                relativePath = rel,
                status = "ADDED",
                lines =
                  newFile.readLines(Charsets.UTF_8).take(40).mapIndexed { i, t ->
                    FileDiffLine(DiffLineKind.ADDED, i + 1, t)
                  },
              )
            oldFile != null && newFile == null ->
              FileDiffSummary(
                relativePath = rel,
                status = "DELETED",
                lines =
                  oldFile.readLines(Charsets.UTF_8).take(40).mapIndexed { i, t ->
                    FileDiffLine(DiffLineKind.REMOVED, i + 1, t)
                  },
              )
            oldFile != null && newFile != null -> {
              val oldTxt = oldFile.readText(Charsets.UTF_8)
              val newTxt = newFile.readText(Charsets.UTF_8)
              if (oldTxt == newTxt) null
              else {
                FileDiffSummary(
                  relativePath = rel,
                  status = "MODIFIED",
                  lines = ProjectCodeTools.computeLineDiff(oldTxt, newTxt).take(80),
                )
              }
            }
            else -> null
          }
        }
      }
    }

  suspend fun restoreSnapshot(snapshotId: String): Result<Unit> =
    withContext(Dispatchers.IO) {
      runCatching {
        val snap = studioDao.getSnapshotById(snapshotId) ?: error("Snapshot not found")
        val snapDir = File(snap.snapshotDirPath)
        require(snapDir.exists()) { "Snapshot directory missing" }

        // Back up active files before restoring
        commitSnapshot(
          versionTag = "auto-pre-restore",
          message = "Auto-snapshot before restoring ${snap.versionTag}",
        )

        workspaceRepo.workspaceRoot.deleteRecursively()
        workspaceRepo.workspaceRoot.mkdirs()

        val snapRootPath = snapDir.canonicalPath
        snapDir.walkTopDown().filter { it.isFile }.forEach { src ->
          val rel = src.canonicalPath.removePrefix(snapRootPath).trimStart(File.separatorChar)
          val dest = WorkspacePathSafety.resolveSafeChild(workspaceRepo.workspaceRoot, rel)
          dest.parentFile?.mkdirs()
          src.copyTo(dest, overwrite = true)
        }
      }
    }

  suspend fun deleteSnapshot(snapshotId: String) =
    withContext(Dispatchers.IO) {
      val snap = studioDao.getSnapshotById(snapshotId)
      if (snap != null) {
        File(snap.snapshotDirPath).deleteRecursively()
        studioDao.deleteSnapshot(snapshotId)
      }
    }

  suspend fun getActiveDeveloperKeystoreInfo(): DeveloperKeystoreInfo? =
    withContext(Dispatchers.IO) {
      runCatching {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        if (!ks.containsAlias(defaultDeveloperAlias)) return@runCatching null
        val cert = ks.getCertificate(defaultDeveloperAlias) as? X509Certificate ?: return@runCatching null
        val fp =
          MessageDigest.getInstance("SHA-256")
            .digest(cert.encoded)
            .joinToString(":") { "%02X".format(it) }
        DeveloperKeystoreInfo(
          alias = defaultDeveloperAlias,
          subjectCn = cert.subjectX500Principal.name,
          sha256Fingerprint = fp,
          algorithm = cert.sigAlgName,
          createdAtMs = cert.notBefore.time,
          storageType = "ANDROID_KEYSTORE",
        )
      }.getOrNull()
    }

  suspend fun generateDeveloperSigningKey(ownerName: String): Result<DeveloperKeystoreInfo> =
    withContext(Dispatchers.IO) {
      runCatching {
        val cleanOwner = ownerName.trim().ifBlank { "NUR Developer" }.replace(Regex("[,=]"), " ")
        val now = Calendar.getInstance()
        val end = Calendar.getInstance().apply { add(Calendar.YEAR, 25) }
        val spec =
          KeyGenParameterSpec.Builder(
            defaultDeveloperAlias,
            KeyProperties.PURPOSE_SIGN or KeyProperties.PURPOSE_VERIFY,
          )
            .setKeySize(2048)
            .setDigests(KeyProperties.DIGEST_SHA256)
            .setSignaturePaddings(KeyProperties.SIGNATURE_PADDING_RSA_PKCS1)
            .setCertificateSubject(X500Principal("CN=$cleanOwner, O=NUR Islamic Studio"))
            .setCertificateSerialNumber(BigInteger.valueOf(System.currentTimeMillis()))
            .setCertificateNotBefore(now.time)
            .setCertificateNotAfter(end.time)
            .build()

        val kpg = KeyPairGenerator.getInstance(KeyProperties.KEY_ALGORITHM_RSA, "AndroidKeyStore")
        kpg.initialize(spec)
        kpg.generateKeyPair()

        getActiveDeveloperKeystoreInfo() ?: error("Key generated but certificate could not be loaded")
      }
    }

  suspend fun inspectAndImportPkcs12Keystore(
    contentResolver: ContentResolver,
    uri: Uri,
    password: String,
  ): Result<DeveloperKeystoreInfo> =
    withContext(Dispatchers.IO) {
      runCatching {
        val p12Bytes =
          contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: error("Unable to read keystore file")
        val ks = KeyStore.getInstance("PKCS12")
        ks.load(p12Bytes.inputStream(), password.toCharArray())
        val alias = ks.aliases().toList().firstOrNull { ks.isKeyEntry(it) }
          ?: error("No private key entry found in keystore")
        val cert = ks.getCertificate(alias) as? X509Certificate
          ?: error("No X.509 certificate found for alias '$alias'")
        val savedP12 = File(keystoresDir, "imported_developer.p12")
        savedP12.writeBytes(p12Bytes)
        val fp =
          MessageDigest.getInstance("SHA-256")
            .digest(cert.encoded)
            .joinToString(":") { "%02X".format(it) }
        DeveloperKeystoreInfo(
          alias = alias,
          subjectCn = cert.subjectX500Principal.name,
          sha256Fingerprint = fp,
          algorithm = cert.sigAlgName,
          createdAtMs = cert.notBefore.time,
          storageType = "PKCS12_IMPORTED",
        )
      }
    }

  /**
   * Executes real pre-build verification across the workspace and exports a signed
   * Gradle-ready project release bundle (`.zip`) when validation passes.
   */
  suspend fun runBuildAndPackageExport(buildMode: BuildMode): Result<BuildReleaseRecordEntity> =
    withContext(Dispatchers.IO) {
      runCatching {
        val ts = System.currentTimeMillis()
        val id = "bld_$ts"
        val validation = ProjectCodeTools.runPreBuildValidation(workspaceRepo.workspaceRoot)
        val activeKey = getActiveDeveloperKeystoreInfo()
        val extraLogs = validation.logs.toMutableList()

        if (buildMode == BuildMode.RELEASE && activeKey == null) {
          extraLogs.add(
            BuildLogEntry(
              BuildLogLevel.ERROR,
              "keystore",
              0,
              "Release mode requires a developer signing key. Generate or import a key first.",
            )
          )
        } else if (activeKey != null) {
          extraLogs.add(
            BuildLogEntry(
              BuildLogLevel.INFO,
              "keystore",
              0,
              "Signing manifest ready with key '${activeKey.alias}' (${activeKey.sha256Fingerprint.take(23)}...)",
            )
          )
        }

        val finalErrors = extraLogs.count { it.level == BuildLogLevel.ERROR }
        val finalPassed = finalErrors == 0
        val versionCodeInt = validation.detectedVersionCode.toIntOrNull() ?: 1
        val versionName = validation.detectedVersionName.ifBlank { "1.0" }
        val safeName = "NUR_${buildMode.id.lowercase()}_v${versionName}_b${versionCodeInt}_$ts.zip"

        var outputPath = ""
        var artifactSha = ""
        var summaryText: String

        if (finalPassed) {
          val outZip = File(buildsExportDir, safeName)
          val bundleBytes = createSignedGradleBundle(outZip, buildMode, validation, activeKey)
          outputPath = outZip.absolutePath
          artifactSha = WorkspacePathSafety.sha256Hex(bundleBytes)
          extraLogs.add(
            BuildLogEntry(
              BuildLogLevel.INFO,
              safeName,
              0,
              "Exported verified ${buildMode.id} Gradle build package (${outZip.length() / 1024} KB). " +
                "Compile with `./gradlew assemble${if (buildMode == BuildMode.DEBUG) "Debug" else "Release"}`.",
            )
          )
          summaryText =
            "Verified ${validation.scannedFilesCount} files (${validation.warningsCount} warnings) • Ready for Gradle"
        } else {
          summaryText = "Build failed with $finalErrors error(s) across ${validation.scannedFilesCount} files"
        }

        val df = SimpleDateFormat("HH:mm:ss", Locale.US)
        val formattedLogs =
          extraLogs.joinToString("\n") { entry ->
            val loc = if (entry.line > 0) "${entry.fileRelativePath}:${entry.line}" else entry.fileRelativePath
            "[${df.format(Date(entry.timestampMs))}] [${entry.level}] [$loc] ${entry.message}"
          }

        val record =
          BuildReleaseRecordEntity(
            id = id,
            versionName = versionName,
            versionCode = versionCodeInt,
            buildMode = buildMode.id,
            status = if (finalPassed) "SUCCESS" else "FAILED",
            errorsCount = finalErrors,
            warningsCount = validation.warningsCount,
            summary = summaryText,
            outputArtifactPath = outputPath,
            outputArtifactName = if (finalPassed) safeName else "",
            outputType = "GRADLE_BUNDLE_ZIP",
            signingAlias = activeKey?.alias ?: if (buildMode == BuildMode.DEBUG) "androiddebugkey" else "unsigned",
            artifactSha256 = artifactSha,
            logsText = formattedLogs,
            createdAtMs = ts,
          )
        studioDao.insertBuildRelease(record)
        record
      }
    }

  suspend fun exportBuildArtifactToUri(
    record: BuildReleaseRecordEntity,
    contentResolver: ContentResolver,
    destUri: Uri,
  ): Result<Unit> =
    withContext(Dispatchers.IO) {
      runCatching {
        val file = File(record.outputArtifactPath)
        require(file.exists()) { "Build artifact file not found on disk" }
        contentResolver.openOutputStream(destUri)?.use { out ->
          FileInputStream(file).use { input -> input.copyTo(out) }
        } ?: error("Unable to open export stream")
        Unit
      }
    }

  private fun createSignedGradleBundle(
    destZip: File,
    buildMode: BuildMode,
    validation: ValidationSummary,
    keyInfo: DeveloperKeystoreInfo?,
  ): ByteArray {
    val rootCanonical = workspaceRepo.workspaceRoot.canonicalPath
    val fileHashes = JSONObject()

    ZipOutputStream(BufferedOutputStream(FileOutputStream(destZip))).use { zos ->
      workspaceRepo.workspaceRoot
        .walkTopDown()
        .filter { it.isFile }
        .sortedBy { it.canonicalPath }
        .forEach { file ->
          val rel = file.canonicalPath.removePrefix(rootCanonical).trimStart(File.separatorChar)
            .replace(File.separatorChar, '/')
          fileHashes.put(rel, WorkspacePathSafety.sha256File(file))
          zos.putNextEntry(ZipEntry(rel))
          FileInputStream(file).use { fis -> fis.copyTo(zos) }
          zos.closeEntry()
        }

      val reportJson =
        JSONObject().apply {
          put("appName", validation.detectedAppName)
          put("packageName", validation.detectedPackage)
          put("versionName", validation.detectedVersionName)
          put("versionCode", validation.detectedVersionCode)
          put("minSdk", validation.detectedMinSdk)
          put("targetSdk", validation.detectedTargetSdk)
          put("buildMode", buildMode.id)
          put("signingAlias", keyInfo?.alias ?: "debug")
          put("signingFingerprint", keyInfo?.sha256Fingerprint ?: "")
          put("generatedAtMs", System.currentTimeMillis())
          put("fileSha256Manifest", fileHashes)
        }
      val reportBytes = reportJson.toString(2).toByteArray(Charsets.UTF_8)
      zos.putNextEntry(ZipEntry("BUILD_REPORT.json"))
      zos.write(reportBytes)
      zos.closeEntry()

      val sigBytes = signPayloadIfAvailable(reportBytes, keyInfo?.alias)
      if (sigBytes != null) {
        zos.putNextEntry(ZipEntry("BUILD_REPORT.sig"))
        zos.write(sigBytes)
        zos.closeEntry()
      }
    }
    return destZip.readBytes()
  }

  private fun signPayloadIfAvailable(payload: ByteArray, alias: String?): ByteArray? {
    if (alias.isNullOrBlank()) return null
    return runCatching {
      val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
      val key = ks.getKey(alias, null) as? PrivateKey ?: return null
      val sig = Signature.getInstance("SHA256withRSA")
      sig.initSign(key)
      sig.update(payload)
      sig.sign()
    }.getOrNull()
  }

  private fun collectRelativeTextFiles(root: File): Map<String, File> {
    val rootPath = root.canonicalPath
    val map = linkedMapOf<String, File>()
    root.walkTopDown().filter { it.isFile }.forEach { f ->
      val rel = f.canonicalPath.removePrefix(rootPath).trimStart(File.separatorChar)
      val type = WorkspacePathSafety.detectFileType(f.name, rel)
      if (type != StudioFileType.IMAGE && type != StudioFileType.ZIP && f.length() <= 512_000L) {
        map[rel] = f
      }
    }
    return map
  }
}
