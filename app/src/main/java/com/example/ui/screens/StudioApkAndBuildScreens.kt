package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CompareArrows
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SaveAlt
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.BuildReleaseRecordEntity
import com.example.data.studio.AppDebugDownloadResult
import com.example.data.studio.BuildMode
import com.example.ui.components.NurBadgePill
import com.example.ui.components.NurGlassCard
import com.example.ui.theme.LocalAppLanguage
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.nurStrings
import com.example.ui.viewmodel.ProjectStudioViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
internal fun AppDebugApkDownloadBar(
  isDownloading: Boolean,
  latestDownload: AppDebugDownloadResult?,
  primaryTestTag: String,
  saveAsTestTag: String,
  onDownloadToDownloads: () -> Unit,
  onSaveToUri: (android.net.Uri) -> Unit,
) {
  val strings = nurStrings()
  val isArabic = LocalAppLanguage.current == "ar"
  val saveAsLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/vnd.android.package-archive")) { uri ->
      if (uri != null) onSaveToUri(uri)
    }

  Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      Button(
        onClick = onDownloadToDownloads,
        enabled = !isDownloading,
        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag(primaryTestTag),
      ) {
        if (isDownloading) {
          CircularProgressIndicator(
            modifier = Modifier.size(18.dp),
            strokeWidth = 2.dp,
            color = MaterialTheme.colorScheme.onPrimary,
          )
        } else {
          Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.width(6.dp))
        Text(strings.downloadAppDebugApk, maxLines = 1, overflow = TextOverflow.Ellipsis)
      }
      OutlinedButton(
        onClick = { saveAsLauncher.launch("app-debug.apk") },
        enabled = !isDownloading,
        modifier = Modifier.heightIn(min = 48.dp).testTag(saveAsTestTag),
      ) {
        Icon(Icons.Default.SaveAlt, contentDescription = strings.saveAsOtherFolder, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(4.dp))
        Text(strings.saveAsOtherFolder, maxLines = 1)
      }
    }
    if (latestDownload != null) {
      val sizeMb = String.format(Locale.US, "%.2f MB", latestDownload.sizeBytes / (1024f * 1024f))
      Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Icon(
            Icons.Default.CheckCircle,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(18.dp),
          )
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text =
                if (isArabic) "تم تنزيل ${latestDownload.fileName} ($sizeMb)"
                else "Saved ${latestDownload.fileName} ($sizeMb)",
              style = MaterialTheme.typography.labelLarge,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.primary,
            )
            Text(
              text = "${latestDownload.locationLabel} • SHA-256: ${latestDownload.sha256.take(18)}...",
              style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
      }
    }
  }
}

@Composable
fun ApkManagerTab(studioVm: ProjectStudioViewModel) {
  val context = LocalContext.current
  val isArabic = LocalAppLanguage.current == "ar"
  val apks by studioVm.importedApks.collectAsStateWithLifecycle()
  val compareLeft by studioVm.compareLeftApkId.collectAsStateWithLifecycle()
  val compareRight by studioVm.compareRightApkId.collectAsStateWithLifecycle()
  val compReport by studioVm.comparisonReport.collectAsStateWithLifecycle()
  val isDownloadingAppDebug by studioVm.isDownloadingAppDebugApk.collectAsStateWithLifecycle()
  val latestAppDebugDownload by studioVm.latestAppDebugDownload.collectAsStateWithLifecycle()

  var pendingExportApkId by remember { mutableStateOf<String?>(null) }

  val pickApkLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
      if (uri != null) studioVm.importApkFromUri(context.contentResolver, uri)
    }
  val exportApkLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/vnd.android.package-archive")) { uri ->
      val id = pendingExportApkId
      if (uri != null && id != null) {
        studioVm.exportApkToUri(id, context.contentResolver, uri)
      }
      pendingExportApkId = null
    }

  LazyColumn(
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    item {
      NurGlassCard(highlighted = true) {
        Text(
          text = if (isArabic) "مدير حزم APK والتحقق والنسخ الأصلية" else "APK Vault, Inspector & Integrity Manager",
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold,
        )
        Spacer(Modifier.height(6.dp))
        Text(
          text =
            if (isArabic) "تُحفظ النسخ الأصلية للقراءة فقط دون تعديل توقيع أي تطبيق آخر أو هويته."
            else "Original APKs are stored read-only without tampering with third-party signatures or identities.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(10.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          Button(
            onClick = { pickApkLauncher.launch(arrayOf("application/vnd.android.package-archive", "*/*")) },
            modifier = Modifier.weight(1f).testTag("apk_import_file_btn"),
          ) {
            Icon(Icons.Default.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(if (isArabic) "استيراد APK" else "Import APK")
          }
          OutlinedButton(
            onClick = { studioVm.importCurrentNurApk() },
            modifier = Modifier.weight(1f).testTag("apk_import_self_btn"),
          ) {
            Icon(Icons.Default.Android, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(if (isArabic) "نسخة NŪR" else "NŪR Base APK")
          }
        }
        Spacer(Modifier.height(10.dp))
        AppDebugApkDownloadBar(
          isDownloading = isDownloadingAppDebug,
          latestDownload = latestAppDebugDownload,
          primaryTestTag = "apk_download_app_debug_btn",
          saveAsTestTag = "apk_save_as_app_debug_btn",
          onDownloadToDownloads = { studioVm.downloadAppDebugApk() },
          onSaveToUri = { uri -> studioVm.exportAppDebugApkToUri(context.contentResolver, uri) },
        )
      }
    }

    if (apks.size >= 2) {
      item {
        NurGlassCard {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(Icons.Default.CompareArrows, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Text(if (isArabic) "مقارنة إصدارات APK" else "Compare APK Versions", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
          }
          Spacer(Modifier.height(8.dp))
          LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(apks, key = { "l_${it.id}" }) { apk ->
              FilterChip(
                selected = compareLeft == apk.id,
                onClick = { studioVm.setCompareApks(apk.id, compareRight) },
                label = { Text("A: ${apk.appName} v${apk.versionName}") },
              )
            }
          }
          LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(apks, key = { "r_${it.id}" }) { apk ->
              FilterChip(
                selected = compareRight == apk.id,
                onClick = { studioVm.setCompareApks(compareLeft, apk.id) },
                label = { Text("B: ${apk.appName} v${apk.versionName}") },
              )
            }
          }
          compReport?.let { cmp ->
            Spacer(Modifier.height(8.dp))
            Text(
              text =
                "VersionCode Δ: ${cmp.versionCodeDelta} • Size Δ: ${cmp.sizeDeltaBytes / 1024} KB • " +
                  "Cert Match: ${if (cmp.signatureMatches) "YES" else "NO"}",
              style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily),
              color = MaterialTheme.colorScheme.primary,
            )
            if (cmp.addedPermissions.isNotEmpty()) {
              Text("+ Permissions: ${cmp.addedPermissions.joinToString { it.substringAfterLast('.') }}", style = MaterialTheme.typography.bodySmall)
            }
            if (cmp.removedPermissions.isNotEmpty()) {
              Text("- Permissions: ${cmp.removedPermissions.joinToString { it.substringAfterLast('.') }}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }
          }
        }
      }
    }

    items(apks, key = { it.id }) { apk ->
      NurGlassCard(modifier = Modifier.testTag("apk_card_${apk.id}")) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
          Column(modifier = Modifier.weight(1f)) {
            Text("${apk.appName} (v${apk.versionName} • ${apk.versionCode})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(apk.packageName, style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily), color = MaterialTheme.colorScheme.primary)
          }
          IconButton(onClick = { studioVm.deleteImportedApk(apk.id) }) {
            Icon(Icons.Default.Delete, contentDescription = "Delete", tint = MaterialTheme.colorScheme.error)
          }
        }
        Spacer(Modifier.height(6.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          item { NurBadgePill(text = "${apk.fileSizeBytes / 1024} KB") }
          item { NurBadgePill(text = "minSdk ${apk.minSdk} / target ${apk.targetSdk}") }
          item { NurBadgePill(text = "${apk.dexCount} DEX") }
          if (apk.isOriginalPreserved) item { NurBadgePill(text = "Original Vault", icon = Icons.Default.Lock) }
        }
        Spacer(Modifier.height(8.dp))
        Text("SHA-256: ${apk.sha256.take(32)}...", style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily))
        Text("Cert: ${apk.signingCertSubject}", style = MaterialTheme.typography.bodySmall)
        Text("Cert SHA-256: ${apk.signingCertSha256.take(35)}...", style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily))
        Text(
          text = "Valid: ${apk.validFrom} -> ${apk.validTo} • ${apk.signingAlgorithm}",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          Icon(
            imageVector = if (apk.integrityPassed) Icons.Default.CheckCircle else Icons.Default.Warning,
            contentDescription = null,
            tint = if (apk.integrityPassed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
            modifier = Modifier.size(16.dp),
          )
          Text(apk.integrityNotes, style = MaterialTheme.typography.bodySmall)
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedButton(onClick = { studioVm.verifyApkIntegrity(apk.id) }) {
            Icon(Icons.Default.VerifiedUser, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text(if (isArabic) "فحص السلامة" else "Verify")
          }
          OutlinedButton(onClick = { studioVm.archiveApkToExportFolder(apk.id) }) {
            Icon(Icons.Default.Archive, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text(if (isArabic) "حفظ بالمجلد" else "Archive")
          }
          OutlinedButton(onClick = {
            pendingExportApkId = apk.id
            exportApkLauncher.launch("${apk.packageName}_v${apk.versionName}.apk")
          }) {
            Icon(Icons.Default.SaveAlt, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text(if (isArabic) "تصدير" else "Export")
          }
        }
      }
    }
  }
}

@Composable
fun BuildManagerTab(studioVm: ProjectStudioViewModel) {
  val context = LocalContext.current
  val strings = nurStrings()
  val isArabic = LocalAppLanguage.current == "ar"
  val buildMode by studioVm.selectedBuildMode.collectAsStateWithLifecycle()
  val keystore by studioVm.developerKeystore.collectAsStateWithLifecycle()
  val isBuilding by studioVm.isBuilding.collectAsStateWithLifecycle()
  val manifest by studioVm.manifestSummary.collectAsStateWithLifecycle()

  var showGenKeyDialog by remember { mutableStateOf(false) }
  var keyOwnerInput by remember { mutableStateOf("NŪR Developer") }
  var pendingP12Uri by remember { mutableStateOf<android.net.Uri?>(null) }
  var p12Password by remember { mutableStateOf("") }

  val pickP12Launcher =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
      if (uri != null) {
        p12Password = ""
        pendingP12Uri = uri
      }
    }

  LazyColumn(
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    item {
      NurGlassCard(highlighted = true) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          Icon(Icons.Default.Build, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
          Text(if (isArabic) "نظام البناء والتحقق والتوقيع" else "Build & Signing Manager", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(6.dp))
        Text(
          text =
            if (isArabic) "يفحص جميع ملفات Kotlin وJava وXML وJSON وGradle ثم ينتج حزمة بناء موثقة وجاهزة للتجميع. لا يدّعي النظام إعادة بناء APK ثنائي من ملف APK منفرد دون مصدر."
            else "Validates all Kotlin, Java, XML, JSON, and Gradle sources and packages a verified signed Gradle bundle. Single binary APKs cannot be rebuilt without full source.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          FilterChip(
            selected = buildMode == BuildMode.DEBUG,
            onClick = { studioVm.setBuildMode(BuildMode.DEBUG) },
            label = { Text("Debug Build") },
            modifier = Modifier.testTag("build_mode_debug"),
          )
          FilterChip(
            selected = buildMode == BuildMode.RELEASE,
            onClick = { studioVm.setBuildMode(BuildMode.RELEASE) },
            label = { Text("Release Build (Signed)") },
            modifier = Modifier.testTag("build_mode_release"),
          )
        }
        manifest?.let { ms ->
          Spacer(Modifier.height(8.dp))
          Text(
            text = "${ms.packageName} • v${ms.versionName} (${ms.versionCode}) • minSdk ${ms.minSdk} -> targetSdk ${ms.targetSdk}",
            style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFontFamily),
            color = MaterialTheme.colorScheme.primary,
          )
        }
      }
    }

    item {
      NurGlassCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          Icon(Icons.Default.Key, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
          Text(if (isArabic) "مفتاح التوقيع الرقمي للمطور" else "Developer Signing Keystore", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(8.dp))
        val activeKey = keystore
        if (activeKey != null) {
          Text("Alias: ${activeKey.alias} (${activeKey.storageType})", style = MaterialTheme.typography.titleSmall)
          Text(activeKey.subjectCn, style = MaterialTheme.typography.bodySmall)
          Text("SHA-256: ${activeKey.sha256Fingerprint.take(35)}...", style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily))
        } else {
          Text(
            text = if (isArabic) "لا يوجد مفتاح توقيع مُعد بعد (مطلوب لإصدارات Release)." else "No developer signing key configured yet (required for Release).",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedButton(onClick = { showGenKeyDialog = true }, modifier = Modifier.testTag("generate_signing_key_btn")) {
            Text(if (isArabic) "إنشاء مفتاح موثوق" else "Generate RSA Key")
          }
          OutlinedButton(
            onClick = { pickP12Launcher.launch(arrayOf("application/x-pkcs12", "*/*")) },
            modifier = Modifier.testTag("import_p12_key_btn"),
          ) {
            Text(if (isArabic) "استيراد PKCS#12" else "Import .p12 Key")
          }
        }
      }
    }

    item {
      Button(
        onClick = { studioVm.runBuildAndPackageExport() },
        enabled = !isBuilding,
        modifier = Modifier.fillMaxWidth().height(54.dp).testTag("run_build_btn"),
      ) {
        if (isBuilding) {
          CircularProgressIndicator(modifier = Modifier.size(20.dp), color = MaterialTheme.colorScheme.onPrimary, strokeWidth = 2.dp)
        } else {
          Icon(Icons.Default.PlayArrow, contentDescription = null)
        }
        Spacer(Modifier.width(8.dp))
        Text(
          text =
            if (isArabic) "بدء فحص البناء وإنشاء الحزمة (${buildMode.id})"
            else "Run Build Verification & Package (${buildMode.id})",
        )
      }
    }
  }

  if (showGenKeyDialog) {
    AlertDialog(
      onDismissRequest = { showGenKeyDialog = false },
      title = { Text(if (isArabic) "توليد مفتاح توقيع في AndroidKeyStore" else "Generate Developer Key") },
      text = {
        OutlinedTextField(
          value = keyOwnerInput,
          onValueChange = { keyOwnerInput = it },
          label = { Text(if (isArabic) "اسم المطور أو المؤسسة" else "Owner / Organization CN") },
          singleLine = true,
        )
      },
      confirmButton = {
        Button(onClick = {
          studioVm.generateDeveloperKey(keyOwnerInput)
          showGenKeyDialog = false
        }) { Text(strings.save) }
      },
      dismissButton = { TextButton(onClick = { showGenKeyDialog = false }) { Text(strings.cancel) } },
    )
  }

  if (pendingP12Uri != null) {
    AlertDialog(
      onDismissRequest = { pendingP12Uri = null },
      title = { Text(if (isArabic) "كلمة مرور ملف PKCS#12" else "PKCS#12 Keystore Password") },
      text = {
        OutlinedTextField(
          value = p12Password,
          onValueChange = { p12Password = it },
          label = { Text("Password") },
          singleLine = true,
        )
      },
      confirmButton = {
        Button(onClick = {
          val u = pendingP12Uri
          if (u != null) studioVm.importPkcs12Keystore(context.contentResolver, u, p12Password)
          pendingP12Uri = null
        }) { Text(strings.save) }
      },
      dismissButton = { TextButton(onClick = { pendingP12Uri = null }) { Text(strings.cancel) } },
    )
  }
}

@Composable
fun BuildLogsTab(studioVm: ProjectStudioViewModel) {
  val isArabic = LocalAppLanguage.current == "ar"
  val logsText by studioVm.activeLogsText.collectAsStateWithLifecycle()
  val releases by studioVm.buildReleases.collectAsStateWithLifecycle()
  var levelFilter by remember { mutableStateOf("ALL") }

  val effectiveLogs = logsText.ifBlank { releases.firstOrNull()?.logsText.orEmpty() }
  val filteredLines =
    effectiveLogs.lines().filter { line ->
      line.isNotBlank() && (levelFilter == "ALL" || line.contains("[$levelFilter]"))
    }

  Column(modifier = Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      listOf("ALL", "ERROR", "WARN", "INFO").forEach { lvl ->
        FilterChip(selected = levelFilter == lvl, onClick = { levelFilter = lvl }, label = { Text(lvl) })
      }
    }
    if (filteredLines.isEmpty()) {
      NurGlassCard {
        Text(
          text = if (isArabic) "لا توجد سجلات بناء بعد. ابدأ عملية بناء من تبويب البناء." else "No build logs yet. Trigger a build from Build Manager.",
          style = MaterialTheme.typography.bodyMedium,
        )
      }
    } else {
      LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        items(filteredLines) { line ->
          val isErr = line.contains("[ERROR]")
          val isWarn = line.contains("[WARN]")
          NurGlassCard(highlighted = isErr) {
            Text(
              text = line,
              style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily),
              color =
                when {
                  isErr -> MaterialTheme.colorScheme.error
                  isWarn -> MaterialTheme.colorScheme.secondary
                  else -> MaterialTheme.colorScheme.onSurface
                },
            )
          }
        }
      }
    }
  }
}

@Composable
fun ExportCenterTab(studioVm: ProjectStudioViewModel) {
  val context = LocalContext.current
  val isArabic = LocalAppLanguage.current == "ar"
  val releases by studioVm.buildReleases.collectAsStateWithLifecycle()
  val apks by studioVm.importedApks.collectAsStateWithLifecycle()
  val isDownloadingAppDebug by studioVm.isDownloadingAppDebugApk.collectAsStateWithLifecycle()
  val latestAppDebugDownload by studioVm.latestAppDebugDownload.collectAsStateWithLifecycle()

  var pendingBuildExport by remember { mutableStateOf<BuildReleaseRecordEntity?>(null) }
  var pendingApkExportId by remember { mutableStateOf<String?>(null) }

  val exportBundleLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
      val rec = pendingBuildExport
      if (uri != null && rec != null) {
        studioVm.exportBuildArtifactToUri(rec, context.contentResolver, uri)
      }
      pendingBuildExport = null
    }
  val exportApkLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/vnd.android.package-archive")) { uri ->
      val id = pendingApkExportId
      if (uri != null && id != null) {
        studioVm.exportApkToUri(id, context.contentResolver, uri)
      }
      pendingApkExportId = null
    }

  val df = remember { SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US) }

  LazyColumn(
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    item {
      NurGlassCard(highlighted = true) {
        Text(
          text = if (isArabic) "سجل الإصدارات وتصدير APK وحزم البناء" else "Release History, Verified APKs & Build Exports",
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold,
        )
        Text(
          text =
            if (isArabic) "مجلد التصدير المخصص داخل مساحة التطبيق: nur_exports/apks و nur_exports/builds"
            else "Dedicated export folders: nur_exports/apks & nur_exports/builds",
          style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily),
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(10.dp))
        AppDebugApkDownloadBar(
          isDownloading = isDownloadingAppDebug,
          latestDownload = latestAppDebugDownload,
          primaryTestTag = "export_download_app_debug_btn",
          saveAsTestTag = "export_save_as_app_debug_btn",
          onDownloadToDownloads = { studioVm.downloadAppDebugApk() },
          onSaveToUri = { uri -> studioVm.exportAppDebugApkToUri(context.contentResolver, uri) },
        )
      }
    }

    if (apks.isNotEmpty()) {
      item {
        Text(if (isArabic) "ملفات APK المحفوظة والجاهزة للتصدير" else "Verified APKs Ready to Export", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
      }
      items(apks, key = { "exp_apk_${it.id}" }) { apk ->
        NurGlassCard {
          Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
              Text("${apk.appName} • v${apk.versionName} (${apk.versionCode})", fontWeight = FontWeight.Bold)
              Text("${apk.packageName} • ${apk.fileSizeBytes / 1024} KB", style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily))
            }
            OutlinedButton(onClick = {
              pendingApkExportId = apk.id
              exportApkLauncher.launch("${apk.packageName}_v${apk.versionName}.apk")
            }) {
              Text(if (isArabic) "تصدير APK" else "Export APK")
            }
          }
        }
      }
    }

    item {
      Text(if (isArabic) "سجل عمليات البناء (${releases.size})" else "Build Release Log (${releases.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
    }

    items(releases, key = { it.id }) { rec ->
      NurGlassCard(highlighted = rec.status == "SUCCESS") {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
          Text("v${rec.versionName} (${rec.versionCode}) • ${rec.buildMode}", fontWeight = FontWeight.Bold)
          NurBadgePill(text = rec.status)
        }
        Spacer(Modifier.height(4.dp))
        Text(rec.summary, style = MaterialTheme.typography.bodySmall)
        Text("${df.format(Date(rec.createdAtMs))} • Signer: ${rec.signingAlias}", style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily))
        if (rec.artifactSha256.isNotBlank()) {
          Text("SHA-256: ${rec.artifactSha256.take(28)}...", style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily))
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedButton(onClick = { studioVm.viewBuildLogs(rec) }) {
            Text(if (isArabic) "السجلات" else "View Logs")
          }
          if (rec.status == "SUCCESS" && rec.outputArtifactName.isNotBlank()) {
            Button(onClick = {
              pendingBuildExport = rec
              exportBundleLauncher.launch(rec.outputArtifactName)
            }) {
              Icon(Icons.Default.SaveAlt, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(4.dp))
              Text(if (isArabic) "تصدير الحزمة" else "Save Bundle")
            }
          }
        }
      }
    }
  }
}
