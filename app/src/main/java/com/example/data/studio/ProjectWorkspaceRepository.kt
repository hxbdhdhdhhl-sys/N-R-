package com.example.data.studio

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.example.data.local.BackupRecordEntity
import com.example.data.local.StudioDao
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

object WorkspacePathSafety {
  fun sanitizeFileName(raw: String): String {
    val cleaned = raw.trim().replace(Regex("[\\\\/:*?\"<>|\\u0000]"), "_")
    return cleaned.takeIf { it.isNotBlank() && it != "." && it != ".." } ?: "untitled"
  }

  fun resolveSafeChild(rootDir: File, relativePath: String): File {
    val cleanRel = relativePath.trim().trimStart('/')
    require(!cleanRel.contains('\u0000')) { "Invalid path characters" }
    val rootCanonical = rootDir.canonicalFile
    val target = if (cleanRel.isEmpty()) rootCanonical else File(rootCanonical, cleanRel).canonicalFile
    val rootPrefix = rootCanonical.path + File.separator
    require(target.path == rootCanonical.path || target.path.startsWith(rootPrefix)) {
      "Path escapes workspace root: $relativePath"
    }
    return target
  }

  fun detectFileType(name: String, relativePath: String): StudioFileType {
    val lower = name.lowercase()
    return when {
      lower == "androidmanifest.xml" -> StudioFileType.MANIFEST
      lower.endsWith(".kt") || lower.endsWith(".kts") && !lower.endsWith(".gradle.kts") -> StudioFileType.KOTLIN
      lower.endsWith(".java") -> StudioFileType.JAVA
      lower.endsWith(".gradle.kts") || lower.endsWith(".gradle") || lower.endsWith(".toml") || lower == "gradle.properties" ->
        StudioFileType.GRADLE
      lower.endsWith(".xml") -> StudioFileType.XML
      lower.endsWith(".json") -> StudioFileType.JSON
      lower.endsWith(".txt") || lower.endsWith(".md") || lower.endsWith(".pro") -> StudioFileType.TXT
      lower.endsWith(".png") || lower.endsWith(".jpg") || lower.endsWith(".jpeg") || lower.endsWith(".webp") ->
        StudioFileType.IMAGE
      lower.endsWith(".zip") -> StudioFileType.ZIP
      relativePath.endsWith("AndroidManifest.xml") -> StudioFileType.MANIFEST
      else -> StudioFileType.OTHER
    }
  }

  fun sha256Hex(bytes: ByteArray): String {
    val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
    return digest.joinToString("") { "%02x".format(it) }
  }

  fun sha256File(file: File): String {
    val md = MessageDigest.getInstance("SHA-256")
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
}

class ProjectWorkspaceRepository(
  private val context: Context,
  private val studioDao: StudioDao,
) {
  val workspaceRoot: File = File(context.filesDir, "nur_workspace/active_project").apply { mkdirs() }
  val backupsRoot: File = File(context.filesDir, "nur_workspace/backups").apply { mkdirs() }

  val backupsFlow: Flow<List<BackupRecordEntity>> = studioDao.observeBackups()

  suspend fun ensureWorkspaceInitialized(forceReset: Boolean = false) =
    withContext(Dispatchers.IO) {
      val existing = workspaceRoot.listFiles().orEmpty()
      if (!forceReset && existing.isNotEmpty()) return@withContext
      if (forceReset) {
        createFullWorkspaceBackup("Pre-reset workspace backup")
        workspaceRoot.deleteRecursively()
        workspaceRoot.mkdirs()
      }
      seedNurTemplateFiles()
    }

  suspend fun listDirectory(relativePath: String): Result<List<StudioFileNode>> =
    withContext(Dispatchers.IO) {
      runCatching {
        val dir = WorkspacePathSafety.resolveSafeChild(workspaceRoot, relativePath)
        if (!dir.exists() || !dir.isDirectory) return@runCatching emptyList()
        val rootPath = workspaceRoot.canonicalPath
        dir.listFiles()
          .orEmpty()
          .sortedWith(compareBy<File>({ !it.isDirectory }, { it.name.lowercase() }))
          .map { f ->
            val rel = f.canonicalPath.removePrefix(rootPath).trimStart(File.separatorChar)
            StudioFileNode(
              relativePath = rel,
              name = f.name,
              isDirectory = f.isDirectory,
              sizeBytes = if (f.isFile) f.length() else 0L,
              lastModifiedMs = f.lastModified(),
              fileType = if (f.isDirectory) StudioFileType.OTHER else WorkspacePathSafety.detectFileType(f.name, rel),
              childCount = if (f.isDirectory) f.listFiles()?.size ?: 0 else 0,
            )
          }
      }
    }

  suspend fun listAllProjectFiles(): List<StudioFileNode> =
    withContext(Dispatchers.IO) {
      val rootCanonical = workspaceRoot.canonicalPath
      workspaceRoot
        .walkTopDown()
        .filter { it.isFile }
        .map { f ->
          val rel = f.canonicalPath.removePrefix(rootCanonical).trimStart(File.separatorChar)
          StudioFileNode(
            relativePath = rel,
            name = f.name,
            isDirectory = false,
            sizeBytes = f.length(),
            lastModifiedMs = f.lastModified(),
            fileType = WorkspacePathSafety.detectFileType(f.name, rel),
          )
        }
        .sortedBy { it.relativePath.lowercase() }
        .toList()
    }

  suspend fun readTextFile(relativePath: String): Result<String> =
    withContext(Dispatchers.IO) {
      runCatching {
        val file = WorkspacePathSafety.resolveSafeChild(workspaceRoot, relativePath)
        require(file.exists() && file.isFile) { "File not found: $relativePath" }
        file.readText(Charsets.UTF_8)
      }
    }

  suspend fun resolveAbsoluteFile(relativePath: String): Result<File> =
    withContext(Dispatchers.IO) {
      runCatching { WorkspacePathSafety.resolveSafeChild(workspaceRoot, relativePath) }
    }

  suspend fun writeTextFile(
    relativePath: String,
    content: String,
    createBackup: Boolean = true,
    backupReason: String = "Auto-backup before edit",
  ): Result<Unit> =
    withContext(Dispatchers.IO) {
      runCatching {
        val file = WorkspacePathSafety.resolveSafeChild(workspaceRoot, relativePath)
        file.parentFile?.mkdirs()
        if (createBackup && file.exists() && file.isFile) {
          val newSha = WorkspacePathSafety.sha256Hex(content.toByteArray(Charsets.UTF_8))
          val oldSha = WorkspacePathSafety.sha256File(file)
          if (newSha != oldSha) {
            createBackupForFile(relativePath, file, backupReason)
          }
        }
        file.writeText(content, Charsets.UTF_8)
      }
    }

  suspend fun createFile(parentRelativePath: String, rawName: String, initialContent: String = ""): Result<String> =
    withContext(Dispatchers.IO) {
      runCatching {
        val safeName = WorkspacePathSafety.sanitizeFileName(rawName)
        val rel = if (parentRelativePath.isBlank()) safeName else "$parentRelativePath/$safeName"
        val target = WorkspacePathSafety.resolveSafeChild(workspaceRoot, rel)
        require(!target.exists()) { "File already exists: $safeName" }
        target.parentFile?.mkdirs()
        target.writeText(initialContent, Charsets.UTF_8)
        target.canonicalPath.removePrefix(workspaceRoot.canonicalPath).trimStart(File.separatorChar)
      }
    }

  suspend fun createDirectory(parentRelativePath: String, rawName: String): Result<String> =
    withContext(Dispatchers.IO) {
      runCatching {
        val safeName = WorkspacePathSafety.sanitizeFileName(rawName)
        val rel = if (parentRelativePath.isBlank()) safeName else "$parentRelativePath/$safeName"
        val target = WorkspacePathSafety.resolveSafeChild(workspaceRoot, rel)
        require(!target.exists()) { "Folder already exists: $safeName" }
        target.mkdirs()
        target.canonicalPath.removePrefix(workspaceRoot.canonicalPath).trimStart(File.separatorChar)
      }
    }

  suspend fun renameNode(relativePath: String, newRawName: String): Result<String> =
    withContext(Dispatchers.IO) {
      runCatching {
        val src = WorkspacePathSafety.resolveSafeChild(workspaceRoot, relativePath)
        require(src.exists()) { "Source does not exist" }
        val safeName = WorkspacePathSafety.sanitizeFileName(newRawName)
        val parent = src.parentFile ?: workspaceRoot
        val dest = WorkspacePathSafety.resolveSafeChild(
          workspaceRoot,
          parent.canonicalPath.removePrefix(workspaceRoot.canonicalPath).trimStart(File.separatorChar).let {
            if (it.isBlank()) safeName else "$it/$safeName"
          },
        )
        require(!dest.exists()) { "Target already exists: $safeName" }
        if (src.isFile) {
          createBackupForFile(relativePath, src, "Backup before rename")
        }
        require(src.renameTo(dest)) { "Rename failed" }
        dest.canonicalPath.removePrefix(workspaceRoot.canonicalPath).trimStart(File.separatorChar)
      }
    }

  suspend fun deleteNode(relativePath: String): Result<Unit> =
    withContext(Dispatchers.IO) {
      runCatching {
        val target = WorkspacePathSafety.resolveSafeChild(workspaceRoot, relativePath)
        require(target.canonicalPath != workspaceRoot.canonicalPath) { "Cannot delete workspace root" }
        if (target.isFile) {
          createBackupForFile(relativePath, target, "Backup before delete")
        }
        require(target.deleteRecursively()) { "Failed to delete $relativePath" }
      }
    }

  suspend fun searchWorkspace(query: String): List<WorkspaceSearchHit> =
    withContext(Dispatchers.IO) {
      val q = query.trim()
      if (q.isBlank()) return@withContext emptyList()
      val hits = mutableListOf<WorkspaceSearchHit>()
      val rootCanonical = workspaceRoot.canonicalPath
      workspaceRoot
        .walkTopDown()
        .filter { it.isFile }
        .forEach { file ->
          val rel = file.canonicalPath.removePrefix(rootCanonical).trimStart(File.separatorChar)
          if (file.name.contains(q, ignoreCase = true) || rel.contains(q, ignoreCase = true)) {
            hits.add(WorkspaceSearchHit(rel, 0, file.name))
          }
          val type = WorkspacePathSafety.detectFileType(file.name, rel)
          if (type != StudioFileType.IMAGE && type != StudioFileType.ZIP && file.length() <= 512_000L) {
            runCatching {
              file.readLines(Charsets.UTF_8).forEachIndexed { idx, line ->
                if (hits.size < 120 && line.contains(q, ignoreCase = true)) {
                  hits.add(WorkspaceSearchHit(rel, idx + 1, line.trim().take(120)))
                }
              }
            }
          }
        }
      hits.take(120)
    }

  suspend fun importDocumentFromUri(
    contentResolver: ContentResolver,
    uri: Uri,
    targetDirRelative: String,
  ): Result<String> =
    withContext(Dispatchers.IO) {
      runCatching {
        val displayName = resolveDisplayName(contentResolver, uri) ?: "imported_file"
        val safeName = WorkspacePathSafety.sanitizeFileName(displayName)
        val destDir = WorkspacePathSafety.resolveSafeChild(workspaceRoot, targetDirRelative)
        if (!destDir.exists()) destDir.mkdirs()

        if (safeName.lowercase().endsWith(".zip")) {
          val extractFolderName = safeName.removeSuffix(".zip").removeSuffix(".ZIP").ifBlank { "imported_zip" }
          val extractRoot = WorkspacePathSafety.resolveSafeChild(
            workspaceRoot,
            if (targetDirRelative.isBlank()) extractFolderName else "$targetDirRelative/$extractFolderName",
          )
          extractRoot.mkdirs()
          var count = 0
          contentResolver.openInputStream(uri)?.use { raw ->
            ZipInputStream(BufferedInputStream(raw)).use { zis ->
              var entry: ZipEntry? = zis.nextEntry
              while (entry != null) {
                val outTarget = File(extractRoot, entry.name)
                val outCanonical = outTarget.canonicalFile
                val rootPrefix = extractRoot.canonicalPath + File.separator
                require(outCanonical.path == extractRoot.canonicalPath || outCanonical.path.startsWith(rootPrefix)) {
                  "Blocked unsafe ZIP entry: ${entry.name}"
                }
                if (entry.isDirectory) {
                  outCanonical.mkdirs()
                } else {
                  outCanonical.parentFile?.mkdirs()
                  FileOutputStream(outCanonical).use { fos -> zis.copyTo(fos) }
                  count++
                }
                zis.closeEntry()
                entry = zis.nextEntry
              }
            }
          } ?: error("Unable to open ZIP stream")
          return@runCatching "${extractRoot.name} ($count files)"
        }

        val targetRel = if (targetDirRelative.isBlank()) safeName else "$targetDirRelative/$safeName"
        val outFile = WorkspacePathSafety.resolveSafeChild(workspaceRoot, targetRel)
        if (outFile.exists() && outFile.isFile) {
          createBackupForFile(targetRel, outFile, "Backup before SAF import overwrite")
        }
        contentResolver.openInputStream(uri)?.use { input ->
          FileOutputStream(outFile).use { output -> input.copyTo(output) }
        } ?: error("Unable to open selected document")
        safeName
      }
    }

  suspend fun importImageResource(
    contentResolver: ContentResolver,
    uri: Uri,
    resourceBaseName: String,
  ): Result<String> =
    withContext(Dispatchers.IO) {
      runCatching {
        val rawName = resolveDisplayName(contentResolver, uri) ?: "res_image.png"
        val ext = rawName.substringAfterLast('.', "png").lowercase().let {
          if (it in setOf("png", "jpg", "jpeg", "webp")) it else "png"
        }
        val safeResName =
          resourceBaseName.lowercase().replace(Regex("[^a-z0-9_]"), "_").trim('_').ifBlank { "custom_icon" }
        val rel = "app/src/main/res/drawable/${safeResName}.$ext"
        val outFile = WorkspacePathSafety.resolveSafeChild(workspaceRoot, rel)
        outFile.parentFile?.mkdirs()
        if (outFile.exists()) createBackupForFile(rel, outFile, "Backup before image replace")
        contentResolver.openInputStream(uri)?.use { input ->
          FileOutputStream(outFile).use { output -> input.copyTo(output) }
        } ?: error("Unable to read image")
        rel
      }
    }

  suspend fun exportWorkspaceToZip(destZipFile: File): Result<File> =
    withContext(Dispatchers.IO) {
      runCatching {
        destZipFile.parentFile?.mkdirs()
        val rootCanonical = workspaceRoot.canonicalPath
        ZipOutputStream(BufferedOutputStream(FileOutputStream(destZipFile))).use { zos ->
          workspaceRoot.walkTopDown().filter { it.isFile }.forEach { file ->
            val rel = file.canonicalPath.removePrefix(rootCanonical).trimStart(File.separatorChar)
              .replace(File.separatorChar, '/')
            zos.putNextEntry(ZipEntry(rel))
            FileInputStream(file).use { fis -> fis.copyTo(zos) }
            zos.closeEntry()
          }
        }
        destZipFile
      }
    }

  suspend fun restoreBackup(backupId: String): Result<String> =
    withContext(Dispatchers.IO) {
      runCatching {
        val record = studioDao.getBackupById(backupId) ?: error("Backup not found")
        val backupFile = File(record.backupFilePath)
        require(backupFile.exists()) { "Backup file missing on disk" }
        val target = WorkspacePathSafety.resolveSafeChild(workspaceRoot, record.originalRelativePath)
        target.parentFile?.mkdirs()
        if (target.exists() && target.isFile) {
          createBackupForFile(record.originalRelativePath, target, "Pre-restore safety backup")
        }
        backupFile.copyTo(target, overwrite = true)
        record.originalRelativePath
      }
    }

  suspend fun deleteBackup(backupId: String) =
    withContext(Dispatchers.IO) {
      val record = studioDao.getBackupById(backupId)
      if (record != null) {
        File(record.backupFilePath).delete()
        studioDao.deleteBackup(backupId)
      }
    }

  suspend fun createManualBackup(relativePath: String, reason: String = "Manual backup"): Result<Unit> =
    withContext(Dispatchers.IO) {
      runCatching {
        val file = WorkspacePathSafety.resolveSafeChild(workspaceRoot, relativePath)
        require(file.exists() && file.isFile) { "File not found: $relativePath" }
        createBackupForFile(relativePath, file, reason)
      }
    }

  private suspend fun createFullWorkspaceBackup(reason: String) {
    val ts = System.currentTimeMillis()
    val zipOut = File(backupsRoot, "full_workspace_${ts}.zip")
    exportWorkspaceToZip(zipOut).onSuccess {
      studioDao.insertBackup(
        BackupRecordEntity(
          id = "bak_ws_$ts",
          originalRelativePath = "ALL_PROJECT_FILES.zip",
          backupFilePath = zipOut.absolutePath,
          reason = reason,
          sizeBytes = zipOut.length(),
          sha256 = WorkspacePathSafety.sha256File(zipOut),
          createdAtMs = ts,
        )
      )
    }
  }

  private suspend fun createBackupForFile(relativePath: String, file: File, reason: String) {
    val ts = System.currentTimeMillis()
    val safeName = WorkspacePathSafety.sanitizeFileName(relativePath.replace('/', '_'))
    val dest = File(backupsRoot, "${ts}_${safeName}")
    file.copyTo(dest, overwrite = true)
    studioDao.insertBackup(
      BackupRecordEntity(
        id = "bak_${ts}_${safeName.hashCode().toUInt()}",
        originalRelativePath = relativePath,
        backupFilePath = dest.absolutePath,
        reason = reason,
        sizeBytes = dest.length(),
        sha256 = WorkspacePathSafety.sha256File(dest),
        createdAtMs = ts,
      )
    )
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

  private fun seedNurTemplateFiles() {
    val files =
      mapOf(
        "settings.gradle.kts" to
          """
          pluginManagement {
            repositories {
              google()
              mavenCentral()
              gradlePluginPortal()
            }
          }
          dependencyResolutionManagement {
            repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
            repositories {
              google()
              mavenCentral()
            }
          }
          rootProject.name = "NUR"
          include(":app")
          """.trimIndent(),
        "build.gradle.kts" to
          """
          plugins {
            alias(libs.plugins.android.application) apply false
            alias(libs.plugins.kotlin.compose) apply false
          }
          """.trimIndent(),
        "gradle/libs.versions.toml" to
          """
          [versions]
          agp = "9.1.1"
          kotlin = "2.4.21"
          composeBom = "2024.09.00"
          coreKtx = "1.18.0"
          room = "2.7.0"
          media3 = "1.5.1"

          [libraries]
          androidx-core-ktx = { group = "androidx.core", name = "core-ktx", version.ref = "coreKtx" }
          androidx-compose-bom = { group = "androidx.compose", name = "compose-bom", version.ref = "composeBom" }
          androidx-compose-material3 = { group = "androidx.compose.material3", name = "material3" }
          androidx-room-runtime = { group = "androidx.room", name = "room-runtime", version.ref = "room" }
          androidx-media3-exoplayer = { group = "androidx.media3", name = "media3-exoplayer", version.ref = "media3" }
          """.trimIndent(),
        "app/build.gradle.kts" to
          """
          plugins {
            alias(libs.plugins.android.application)
            alias(libs.plugins.kotlin.compose)
          }

          android {
            namespace = "com.example"
            compileSdk = 36

            defaultConfig {
              applicationId = "com.aistudio.nurislamic.kxzpqt"
              minSdk = 24
              targetSdk = 36
              versionCode = 1
              versionName = "1.0"
            }

            buildFeatures {
              compose = true
              buildConfig = true
            }
          }

          dependencies {
            implementation(platform(libs.androidx.compose.bom))
            implementation(libs.androidx.core.ktx)
            implementation(libs.androidx.compose.material3)
            implementation(libs.androidx.room.runtime)
            implementation(libs.androidx.media3.exoplayer)
          }
          """.trimIndent(),
        "app/src/main/AndroidManifest.xml" to
          """
          <?xml version="1.0" encoding="utf-8"?>
          <manifest xmlns:android="http://schemas.android.com/apk/res/android">
              <uses-permission android:name="android.permission.INTERNET" />
              <uses-permission android:name="android.permission.ACCESS_NETWORK_STATE" />
              <uses-permission android:name="android.permission.ACCESS_COARSE_LOCATION" />
              <uses-permission android:name="android.permission.POST_NOTIFICATIONS" />

              <application
                  android:allowBackup="true"
                  android:icon="@drawable/ic_nur_emblem"
                  android:label="@string/app_name"
                  android:supportsRtl="true"
                  android:theme="@style/Theme.Nur">
                  <activity
                      android:name=".MainActivity"
                      android:exported="true">
                      <intent-filter>
                          <action android:name="android.intent.action.MAIN" />
                          <category android:name="android.intent.category.LAUNCHER" />
                      </intent-filter>
                  </activity>
              </application>
          </manifest>
          """.trimIndent(),
        "app/src/main/res/values/strings.xml" to
          """
          <?xml version="1.0" encoding="utf-8"?>
          <resources>
              <string name="app_name">NŪR</string>
              <string name="app_tagline">المنصة الإسلامية العالمية الشاملة</string>
              <string name="qibla_title">اتجاه القبلة</string>
          </resources>
          """.trimIndent(),
        "app/src/main/res/values/colors.xml" to
          """
          <?xml version="1.0" encoding="utf-8"?>
          <resources>
              <color name="nur_emerald">#0E6B4F</color>
              <color name="nur_gold">#D4AF37</color>
              <color name="nur_obsidian">#070F0C</color>
              <color name="nur_ivory">#F6F4EE</color>
          </resources>
          """.trimIndent(),
        "app/src/main/res/values/themes.xml" to
          """
          <?xml version="1.0" encoding="utf-8"?>
          <resources>
              <style name="Theme.Nur" parent="android:Theme.Material.Light.NoActionBar" />
          </resources>
          """.trimIndent(),
        "app/src/main/res/drawable/ic_nur_emblem.xml" to
          """
          <?xml version="1.0" encoding="utf-8"?>
          <vector xmlns:android="http://schemas.android.com/apk/res/android"
              android:width="108dp"
              android:height="108dp"
              android:viewportWidth="108"
              android:viewportHeight="108">
              <path
                  android:fillColor="#0E6B4F"
                  android:pathData="M0,0h108v108h-108z" />
              <path
                  android:fillColor="#D4AF37"
                  android:pathData="M54,22 A32,32 0 1,0 82,70 A24,24 0 1,1 54,22z" />
          </vector>
          """.trimIndent(),
        "app/src/main/java/com/example/MainActivity.kt" to
          """
          package com.example

          import android.os.Bundle
          import androidx.activity.ComponentActivity
          import androidx.activity.compose.setContent
          import androidx.activity.enableEdgeToEdge

          class MainActivity : ComponentActivity() {
            override fun onCreate(savedInstanceState: Bundle?) {
              super.onCreate(savedInstanceState)
              enableEdgeToEdge()
              setContent {
                // Entry point for NŪR Global Islamic Platform
              }
            }
          }
          """.trimIndent(),
        "app/src/main/java/com/example/NurConfig.java" to
          """
          package com.example;

          public final class NurConfig {
            public static final String APP_BRAND = "NŪR";
            public static final int DEFAULT_CACHE_HOURS = 12;

            private NurConfig() {}
          }
          """.trimIndent(),
        "app/src/main/java/com/example/ui/theme/Theme.kt" to
          """
          package com.example.ui.theme

          import androidx.compose.ui.graphics.Color

          object NurPalette {
            val Emerald = Color(0xFF0E6B4F)
            val Gold = Color(0xFFD4AF37)
            val DeepNight = Color(0xFF070F0C)
          }
          """.trimIndent(),
        "app/src/main/assets/nur_project_meta.json" to
          """
          {
            "name": "NŪR",
            "applicationId": "com.aistudio.nurislamic.kxzpqt",
            "versionName": "1.0",
            "versionCode": 1
          }
          """.trimIndent(),
        "README.txt" to
          """
          NŪR Android Project Workspace
          - Edit Kotlin, Java, XML, Manifest, Resources, and Gradle files directly.
          - All modifications automatically create backups before saving.
          - Use Build Manager to validate project files and export a complete Gradle bundle.
          """.trimIndent(),
      )

    files.forEach { (rel, content) ->
      val f = WorkspacePathSafety.resolveSafeChild(workspaceRoot, rel)
      f.parentFile?.mkdirs()
      f.writeText(content, Charsets.UTF_8)
    }
  }
}
