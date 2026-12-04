package com.example.ui.viewmodel

import android.content.ContentResolver
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.BackupRecordEntity
import com.example.data.local.BuildReleaseRecordEntity
import com.example.data.local.ProjectSnapshotEntity
import com.example.data.studio.ApkComparisonLogic
import com.example.data.studio.ApkComparisonReport
import com.example.data.studio.ApkInspectionReport
import com.example.data.studio.ApkManagerRepository
import com.example.data.studio.AppDebugDownloadResult
import com.example.data.studio.BuildLogEntry
import com.example.data.studio.BuildLogLevel
import com.example.data.studio.BuildMode
import com.example.data.studio.DeveloperKeystoreInfo
import com.example.data.studio.FileDiffSummary
import com.example.data.studio.ParsedColorEntry
import com.example.data.studio.ParsedDependencyEntry
import com.example.data.studio.ParsedManifestSummary
import com.example.data.studio.ParsedStringEntry
import com.example.data.studio.ProjectCodeTools
import com.example.data.studio.ProjectWorkspaceRepository
import com.example.data.studio.StudioBuildAndVcsRepository
import com.example.data.studio.StudioFileNode
import com.example.data.studio.StudioFileType
import com.example.data.studio.WorkspacePathSafety
import com.example.data.studio.WorkspaceSearchHit
import java.io.File
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class StudioSection {
  EXPLORER,
  EDITOR,
  APK_MANAGER,
  BUILD_MANAGER,
  VERSION_CONTROL,
  BACKUP_MANAGER,
  BUILD_LOGS,
  EXPORT_CENTER,
}

class ProjectStudioViewModel(
  private val workspaceRepo: ProjectWorkspaceRepository,
  private val apkRepo: ApkManagerRepository,
  private val buildVcsRepo: StudioBuildAndVcsRepository,
) : ViewModel() {

  private val _activeSection = MutableStateFlow(StudioSection.EXPLORER)
  val activeSection: StateFlow<StudioSection> = _activeSection.asStateFlow()

  private val _currentDirPath = MutableStateFlow("")
  val currentDirPath: StateFlow<String> = _currentDirPath.asStateFlow()

  private val _directoryNodes = MutableStateFlow<List<StudioFileNode>>(emptyList())
  val directoryNodes: StateFlow<List<StudioFileNode>> = _directoryNodes.asStateFlow()

  private val _allFiles = MutableStateFlow<List<StudioFileNode>>(emptyList())
  val allFiles: StateFlow<List<StudioFileNode>> = _allFiles.asStateFlow()

  private val _searchQuery = MutableStateFlow("")
  val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

  private val _searchHits = MutableStateFlow<List<WorkspaceSearchHit>>(emptyList())
  val searchHits: StateFlow<List<WorkspaceSearchHit>> = _searchHits.asStateFlow()

  private val _openedFilePath = MutableStateFlow<String?>(null)
  val openedFilePath: StateFlow<String?> = _openedFilePath.asStateFlow()

  private val _openedFileType = MutableStateFlow(StudioFileType.OTHER)
  val openedFileType: StateFlow<StudioFileType> = _openedFileType.asStateFlow()

  private val _editorContent = MutableStateFlow("")
  val editorContent: StateFlow<String> = _editorContent.asStateFlow()

  private val _openedImageFile = MutableStateFlow<File?>(null)
  val openedImageFile: StateFlow<File?> = _openedImageFile.asStateFlow()

  private val _editorDirty = MutableStateFlow(false)
  val editorDirty: StateFlow<Boolean> = _editorDirty.asStateFlow()

  private val _autoSaveLabel = MutableStateFlow("")
  val autoSaveLabel: StateFlow<String> = _autoSaveLabel.asStateFlow()

  private val _liveSyntaxError = MutableStateFlow<String?>(null)
  val liveSyntaxError: StateFlow<String?> = _liveSyntaxError.asStateFlow()

  private val _manifestSummary = MutableStateFlow<ParsedManifestSummary?>(null)
  val manifestSummary: StateFlow<ParsedManifestSummary?> = _manifestSummary.asStateFlow()

  private val _stringsEntries = MutableStateFlow<List<ParsedStringEntry>>(emptyList())
  val stringsEntries: StateFlow<List<ParsedStringEntry>> = _stringsEntries.asStateFlow()

  private val _colorsEntries = MutableStateFlow<List<ParsedColorEntry>>(emptyList())
  val colorsEntries: StateFlow<List<ParsedColorEntry>> = _colorsEntries.asStateFlow()

  private val _gradleDependencies = MutableStateFlow<List<ParsedDependencyEntry>>(emptyList())
  val gradleDependencies: StateFlow<List<ParsedDependencyEntry>> = _gradleDependencies.asStateFlow()

  val importedApks: StateFlow<List<ApkInspectionReport>> =
    apkRepo.importedApksFlow.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

  val backups: StateFlow<List<BackupRecordEntity>> =
    workspaceRepo.backupsFlow.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

  val snapshots: StateFlow<List<ProjectSnapshotEntity>> =
    buildVcsRepo.snapshotsFlow.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

  val buildReleases: StateFlow<List<BuildReleaseRecordEntity>> =
    buildVcsRepo.buildReleasesFlow.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

  private val _selectedApkId = MutableStateFlow<String?>(null)
  val selectedApkId: StateFlow<String?> = _selectedApkId.asStateFlow()

  private val _compareLeftApkId = MutableStateFlow<String?>(null)
  val compareLeftApkId: StateFlow<String?> = _compareLeftApkId.asStateFlow()

  private val _compareRightApkId = MutableStateFlow<String?>(null)
  val compareRightApkId: StateFlow<String?> = _compareRightApkId.asStateFlow()

  private val _comparisonReport = MutableStateFlow<ApkComparisonReport?>(null)
  val comparisonReport: StateFlow<ApkComparisonReport?> = _comparisonReport.asStateFlow()

  private val _selectedBuildMode = MutableStateFlow(BuildMode.DEBUG)
  val selectedBuildMode: StateFlow<BuildMode> = _selectedBuildMode.asStateFlow()

  private val _developerKeystore = MutableStateFlow<DeveloperKeystoreInfo?>(null)
  val developerKeystore: StateFlow<DeveloperKeystoreInfo?> = _developerKeystore.asStateFlow()

  private val _isBuilding = MutableStateFlow(false)
  val isBuilding: StateFlow<Boolean> = _isBuilding.asStateFlow()

  private val _isDownloadingAppDebugApk = MutableStateFlow(false)
  val isDownloadingAppDebugApk: StateFlow<Boolean> = _isDownloadingAppDebugApk.asStateFlow()

  private val _latestAppDebugDownload = MutableStateFlow<AppDebugDownloadResult?>(null)
  val latestAppDebugDownload: StateFlow<AppDebugDownloadResult?> = _latestAppDebugDownload.asStateFlow()

  private val _activeLogsText = MutableStateFlow("")
  val activeLogsText: StateFlow<String> = _activeLogsText.asStateFlow()

  private val _snapshotDiffs = MutableStateFlow<List<FileDiffSummary>>(emptyList())
  val snapshotDiffs: StateFlow<List<FileDiffSummary>> = _snapshotDiffs.asStateFlow()

  private val _inspectedSnapshotTag = MutableStateFlow<String?>(null)
  val inspectedSnapshotTag: StateFlow<String?> = _inspectedSnapshotTag.asStateFlow()

  private val _studioMessage = MutableStateFlow<String?>(null)
  val studioMessage: StateFlow<String?> = _studioMessage.asStateFlow()

  private var autoSaveJob: Job? = null
  private var searchJob: Job? = null
  private var backedUpInCurrentSession = false

  init {
    viewModelScope.launch {
      workspaceRepo.ensureWorkspaceInitialized(forceReset = false)
      refreshDirectory()
      refreshProjectInsights()
      _developerKeystore.value = buildVcsRepo.getActiveDeveloperKeystoreInfo()
      openFile("app/src/main/AndroidManifest.xml")
    }
  }

  fun selectSection(section: StudioSection) {
    _activeSection.value = section
    if (section == StudioSection.EXPLORER || section == StudioSection.BUILD_MANAGER) {
      refreshDirectory()
      refreshProjectInsights()
    }
  }

  fun clearMessage() {
    _studioMessage.value = null
  }

  fun refreshDirectory() {
    viewModelScope.launch {
      workspaceRepo.listDirectory(_currentDirPath.value).onSuccess { _directoryNodes.value = it }
      _allFiles.value = workspaceRepo.listAllProjectFiles()
    }
  }

  fun refreshProjectInsights() {
    viewModelScope.launch {
      val manifestText = workspaceRepo.readTextFile("app/src/main/AndroidManifest.xml").getOrDefault("")
      val gradleText = workspaceRepo.readTextFile("app/build.gradle.kts").getOrDefault("")
      val stringsText = workspaceRepo.readTextFile("app/src/main/res/values/strings.xml").getOrDefault("")
      val colorsText = workspaceRepo.readTextFile("app/src/main/res/values/colors.xml").getOrDefault("")

      if (manifestText.isNotBlank()) {
        _manifestSummary.value = ProjectCodeTools.parseManifestSummary(manifestText, gradleText)
      }
      if (stringsText.isNotBlank()) {
        _stringsEntries.value = ProjectCodeTools.parseStringsXml(stringsText)
      }
      if (colorsText.isNotBlank()) {
        _colorsEntries.value = ProjectCodeTools.parseColorsXml(colorsText)
      }
      if (gradleText.isNotBlank()) {
        _gradleDependencies.value = ProjectCodeTools.parseDependencies(gradleText)
      }
    }
  }

  fun navigateInto(relativeDir: String) {
    _currentDirPath.value = relativeDir
    refreshDirectory()
  }

  fun navigateUp() {
    val current = _currentDirPath.value
    if (current.isBlank()) return
    val parent = current.substringBeforeLast('/', "")
    _currentDirPath.value = parent
    refreshDirectory()
  }

  fun searchFiles(query: String) {
    _searchQuery.value = query
    searchJob?.cancel()
    if (query.isBlank()) {
      _searchHits.value = emptyList()
      return
    }
    searchJob =
      viewModelScope.launch {
        delay(220L)
        _searchHits.value = workspaceRepo.searchWorkspace(query)
      }
  }

  fun openFile(relativePath: String, switchToEditor: Boolean = false) {
    autoSaveJob?.cancel()
    viewModelScope.launch {
      val type = WorkspacePathSafety.detectFileType(relativePath.substringAfterLast('/'), relativePath)
      _openedFilePath.value = relativePath
      _openedFileType.value = type
      backedUpInCurrentSession = false
      _editorDirty.value = false
      _autoSaveLabel.value = ""

      if (type == StudioFileType.IMAGE) {
        workspaceRepo.resolveAbsoluteFile(relativePath).onSuccess { _openedImageFile.value = it }
        _editorContent.value = ""
        _liveSyntaxError.value = null
      } else {
        _openedImageFile.value = null
        workspaceRepo.readTextFile(relativePath).onSuccess { text ->
          _editorContent.value = text
          validateOpenContent(type, text)
        }
      }
      if (switchToEditor) _activeSection.value = StudioSection.EDITOR
    }
  }

  fun onEditorTextChanged(newText: String) {
    _editorContent.value = newText
    _editorDirty.value = true
    _autoSaveLabel.value = "Unsaved..."
    val type = _openedFileType.value
    validateOpenContent(type, newText)

    autoSaveJob?.cancel()
    autoSaveJob =
      viewModelScope.launch {
        delay(1100L)
        persistOpenFile(manual = false)
      }
  }

  fun saveOpenFileNow() {
    autoSaveJob?.cancel()
    viewModelScope.launch { persistOpenFile(manual = true) }
  }

  private suspend fun persistOpenFile(manual: Boolean) {
    val path = _openedFilePath.value ?: return
    if (_openedFileType.value == StudioFileType.IMAGE) return
    val shouldCreateBackup = !backedUpInCurrentSession
    workspaceRepo.writeTextFile(
      relativePath = path,
      content = _editorContent.value,
      createBackup = shouldCreateBackup,
      backupReason = if (manual) "Backup before save ($path)" else "Auto-backup before edit ($path)",
    ).onSuccess {
      if (shouldCreateBackup) backedUpInCurrentSession = true
      _editorDirty.value = false
      _autoSaveLabel.value = if (manual) "Saved" else "Auto-saved"
      refreshDirectory()
      refreshProjectInsights()
    }.onFailure { err ->
      _studioMessage.value = err.localizedMessage ?: "Failed to save file"
    }
  }

  private fun validateOpenContent(type: StudioFileType, text: String) {
    _liveSyntaxError.value =
      when (type) {
        StudioFileType.XML, StudioFileType.MANIFEST -> {
          val (ok, err) = ProjectCodeTools.validateXmlWellFormed(text)
          if (ok) null else err
        }
        StudioFileType.JSON -> {
          val (ok, err) = ProjectCodeTools.validateJson(text)
          if (ok) null else err
        }
        StudioFileType.KOTLIN, StudioFileType.JAVA, StudioFileType.GRADLE ->
          ProjectCodeTools.checkBalancedBracesAndParens(text)
        else -> null
      }
  }

  fun createNewFile(fileName: String) {
    viewModelScope.launch {
      val starter =
        when {
          fileName.endsWith(".kt") -> "package com.example\n\nclass NewComponent {\n}\n"
          fileName.endsWith(".java") -> "package com.example;\n\npublic class NewHelper {\n}\n"
          fileName.endsWith(".xml") -> "<?xml version=\"1.0\" encoding=\"utf-8\"?>\n<resources>\n</resources>\n"
          fileName.endsWith(".json") -> "{\n  \"key\": \"value\"\n}\n"
          else -> ""
        }
      workspaceRepo.createFile(_currentDirPath.value, fileName, starter).fold(
        onSuccess = { createdRel ->
          refreshDirectory()
          openFile(createdRel, switchToEditor = true)
        },
        onFailure = { _studioMessage.value = it.localizedMessage ?: "Create file failed" },
      )
    }
  }

  fun createNewFolder(folderName: String) {
    viewModelScope.launch {
      workspaceRepo.createDirectory(_currentDirPath.value, folderName).fold(
        onSuccess = { refreshDirectory() },
        onFailure = { _studioMessage.value = it.localizedMessage ?: "Create folder failed" },
      )
    }
  }

  fun renameNode(relativePath: String, newName: String) {
    viewModelScope.launch {
      workspaceRepo.renameNode(relativePath, newName).fold(
        onSuccess = { newRel ->
          if (_openedFilePath.value == relativePath) {
            _openedFilePath.value = newRel
          }
          refreshDirectory()
        },
        onFailure = { _studioMessage.value = it.localizedMessage ?: "Rename failed" },
      )
    }
  }

  fun deleteNode(relativePath: String) {
    viewModelScope.launch {
      workspaceRepo.deleteNode(relativePath).fold(
        onSuccess = {
          if (_openedFilePath.value == relativePath) {
            _openedFilePath.value = null
            _editorContent.value = ""
          }
          refreshDirectory()
          refreshProjectInsights()
          _studioMessage.value = "Moved to backups & deleted: $relativePath"
        },
        onFailure = { _studioMessage.value = it.localizedMessage ?: "Delete failed" },
      )
    }
  }

  fun importFileFromDevice(resolver: ContentResolver, uri: Uri) {
    viewModelScope.launch {
      workspaceRepo.importDocumentFromUri(resolver, uri, _currentDirPath.value).fold(
        onSuccess = { name ->
          refreshDirectory()
          refreshProjectInsights()
          _studioMessage.value = "Imported: $name"
        },
        onFailure = { _studioMessage.value = it.localizedMessage ?: "Import failed" },
      )
    }
  }

  fun importDrawableImage(resolver: ContentResolver, uri: Uri, resourceName: String) {
    viewModelScope.launch {
      workspaceRepo.importImageResource(resolver, uri, resourceName).fold(
        onSuccess = { rel ->
          refreshDirectory()
          openFile(rel, switchToEditor = true)
          _studioMessage.value = "Imported resource: $rel"
        },
        onFailure = { _studioMessage.value = it.localizedMessage ?: "Image import failed" },
      )
    }
  }

  fun exportWorkspaceToUri(resolver: ContentResolver, destUri: Uri) {
    viewModelScope.launch {
      val tmp = File(workspaceRepo.backupsRoot, "export_tmp_${System.currentTimeMillis()}.zip")
      workspaceRepo.exportWorkspaceToZip(tmp).fold(
        onSuccess = { zipFile ->
          runCatching {
            resolver.openOutputStream(destUri)?.use { out ->
              zipFile.inputStream().use { input -> input.copyTo(out) }
            } ?: error("Failed to write ZIP")
          }.onSuccess {
            _studioMessage.value = "Exported Gradle project ZIP"
          }.onFailure {
            _studioMessage.value = it.localizedMessage ?: "Export failed"
          }
          zipFile.delete()
        },
        onFailure = { _studioMessage.value = it.localizedMessage ?: "ZIP export failed" },
      )
    }
  }

  fun resetNurWorkspaceTemplate() {
    viewModelScope.launch {
      workspaceRepo.ensureWorkspaceInitialized(forceReset = true)
      _currentDirPath.value = ""
      refreshDirectory()
      refreshProjectInsights()
      openFile("app/src/main/AndroidManifest.xml")
      _studioMessage.value = "NŪR project workspace initialized (previous files backed up)"
    }
  }

  fun saveStructuredStrings(entries: List<ParsedStringEntry>) {
    viewModelScope.launch {
      val xml = ProjectCodeTools.serializeStringsXml(entries)
      workspaceRepo.writeTextFile("app/src/main/res/values/strings.xml", xml, true, "Strings visual edit").onSuccess {
        _stringsEntries.value = entries
        if (_openedFilePath.value == "app/src/main/res/values/strings.xml") {
          _editorContent.value = xml
          _editorDirty.value = false
        }
        refreshProjectInsights()
        _studioMessage.value = "Updated strings.xml"
      }
    }
  }

  fun saveStructuredColors(entries: List<ParsedColorEntry>) {
    viewModelScope.launch {
      val xml = ProjectCodeTools.serializeColorsXml(entries)
      workspaceRepo.writeTextFile("app/src/main/res/values/colors.xml", xml, true, "Colors visual edit").onSuccess {
        _colorsEntries.value = entries
        if (_openedFilePath.value == "app/src/main/res/values/colors.xml") {
          _editorContent.value = xml
          _editorDirty.value = false
        }
        refreshProjectInsights()
        _studioMessage.value = "Updated colors.xml"
      }
    }
  }

  fun addGradleDependency(configuration: String, notation: String) {
    if (notation.isBlank()) return
    viewModelScope.launch {
      val path = "app/build.gradle.kts"
      val current = workspaceRepo.readTextFile(path).getOrNull() ?: return@launch
      val updated = ProjectCodeTools.appendDependency(current, configuration, notation)
      workspaceRepo.writeTextFile(path, updated, true, "Added Gradle dependency").onSuccess {
        if (_openedFilePath.value == path) _editorContent.value = updated
        refreshProjectInsights()
        _studioMessage.value = "Added dependency to build.gradle.kts"
      }
    }
  }

  fun removeGradleDependency(lineIndex: Int) {
    viewModelScope.launch {
      val path = "app/build.gradle.kts"
      val current = workspaceRepo.readTextFile(path).getOrNull() ?: return@launch
      val updated = ProjectCodeTools.removeDependencyLine(current, lineIndex)
      workspaceRepo.writeTextFile(path, updated, true, "Removed Gradle dependency").onSuccess {
        if (_openedFilePath.value == path) _editorContent.value = updated
        refreshProjectInsights()
      }
    }
  }

  fun createManualBackup() {
    val path = _openedFilePath.value ?: return
    viewModelScope.launch {
      workspaceRepo.createManualBackup(path).onSuccess {
        _studioMessage.value = "Backup created for $path"
      }
    }
  }

  fun restoreBackup(backupId: String) {
    viewModelScope.launch {
      workspaceRepo.restoreBackup(backupId).fold(
        onSuccess = { path ->
          refreshDirectory()
          refreshProjectInsights()
          if (path != "ALL_PROJECT_FILES.zip") {
            openFile(path)
          }
          _studioMessage.value = "Restored backup: $path"
        },
        onFailure = { _studioMessage.value = it.localizedMessage ?: "Restore failed" },
      )
    }
  }

  fun deleteBackup(backupId: String) {
    viewModelScope.launch { workspaceRepo.deleteBackup(backupId) }
  }

  fun createVcsCommit(versionTag: String, message: String) {
    viewModelScope.launch {
      buildVcsRepo.commitSnapshot(versionTag, message).fold(
        onSuccess = { snap -> _studioMessage.value = "Committed ${snap.versionTag} (${snap.fileCount} files)" },
        onFailure = { _studioMessage.value = it.localizedMessage ?: "Commit failed" },
      )
    }
  }

  fun inspectSnapshotDiff(snapshot: ProjectSnapshotEntity) {
    viewModelScope.launch {
      buildVcsRepo.computeDiffAgainstSnapshot(snapshot.id).fold(
        onSuccess = { diffs ->
          _inspectedSnapshotTag.value = snapshot.versionTag
          _snapshotDiffs.value = diffs
        },
        onFailure = { _studioMessage.value = it.localizedMessage ?: "Diff failed" },
      )
    }
  }

  fun restoreSnapshot(snapshotId: String) {
    viewModelScope.launch {
      buildVcsRepo.restoreSnapshot(snapshotId).fold(
        onSuccess = {
          refreshDirectory()
          refreshProjectInsights()
          _openedFilePath.value?.let { openFile(it) }
          _studioMessage.value = "Workspace restored to selected version"
        },
        onFailure = { _studioMessage.value = it.localizedMessage ?: "Rollback failed" },
      )
    }
  }

  fun deleteSnapshot(snapshotId: String) {
    viewModelScope.launch { buildVcsRepo.deleteSnapshot(snapshotId) }
  }

  fun importApkFromUri(resolver: ContentResolver, uri: Uri) {
    viewModelScope.launch {
      apkRepo.importApkFromUri(resolver, uri).fold(
        onSuccess = { report ->
          _selectedApkId.value = report.id
          _studioMessage.value = "Imported APK: ${report.appName} v${report.versionName}"
        },
        onFailure = { _studioMessage.value = it.localizedMessage ?: "APK import failed" },
      )
    }
  }

  fun importCurrentNurApk() {
    viewModelScope.launch {
      apkRepo.importCurrentNurApk().fold(
        onSuccess = { report ->
          _selectedApkId.value = report.id
          _studioMessage.value = "Imported current NŪR APK (${report.fileSizeBytes / 1024} KB)"
        },
        onFailure = { _studioMessage.value = it.localizedMessage ?: "Unable to read installed APK" },
      )
    }
  }

  fun selectApk(apkId: String) {
    _selectedApkId.value = apkId
  }

  fun verifyApkIntegrity(apkId: String) {
    viewModelScope.launch {
      apkRepo.verifyApkIntegrity(apkId).fold(
        onSuccess = { rep ->
          _studioMessage.value =
            if (rep.integrityPassed) "Integrity verified OK (${rep.fileName})"
            else "Integrity check warning: ${rep.integrityNotes}"
        },
        onFailure = { _studioMessage.value = it.localizedMessage ?: "Verification error" },
      )
    }
  }

  fun setCompareApks(leftId: String?, rightId: String?) {
    _compareLeftApkId.value = leftId
    _compareRightApkId.value = rightId
    val list = importedApks.value
    val left = list.firstOrNull { it.id == leftId }
    val right = list.firstOrNull { it.id == rightId }
    _comparisonReport.value = if (left != null && right != null) ApkComparisonLogic.compare(left, right) else null
  }

  fun archiveApkToExportFolder(apkId: String) {
    viewModelScope.launch {
      apkRepo.copyVaultedApkToExports(apkId).fold(
        onSuccess = { f -> _studioMessage.value = "Archived to ${f.parentFile?.name}/${f.name}" },
        onFailure = { _studioMessage.value = it.localizedMessage ?: "Archive failed" },
      )
    }
  }

  fun exportApkToUri(apkId: String, resolver: ContentResolver, destUri: Uri) {
    viewModelScope.launch {
      apkRepo.exportApkToUri(apkId, resolver, destUri).fold(
        onSuccess = { _studioMessage.value = "Exported verified APK copy" },
        onFailure = { _studioMessage.value = it.localizedMessage ?: "Export APK failed" },
      )
    }
  }

  fun downloadAppDebugApk() {
    if (_isDownloadingAppDebugApk.value) return
    viewModelScope.launch {
      _isDownloadingAppDebugApk.value = true
      apkRepo.downloadAppDebugApkToDownloads("app-debug.apk").fold(
        onSuccess = { res ->
          _latestAppDebugDownload.value = res
          _studioMessage.value = "Downloaded ${res.fileName} -> ${res.locationLabel} (${res.sizeBytes / 1024} KB)"
        },
        onFailure = { err ->
          _studioMessage.value = err.localizedMessage ?: "app-debug.apk download failed"
        },
      )
      _isDownloadingAppDebugApk.value = false
    }
  }

  fun exportAppDebugApkToUri(resolver: ContentResolver, destUri: Uri) {
    if (_isDownloadingAppDebugApk.value) return
    viewModelScope.launch {
      _isDownloadingAppDebugApk.value = true
      apkRepo.exportCurrentAppDebugApkToUri(resolver, destUri, "app-debug.apk").fold(
        onSuccess = { res ->
          _latestAppDebugDownload.value = res
          _studioMessage.value = "Saved ${res.fileName} (${res.sizeBytes / 1024} KB)"
        },
        onFailure = { err ->
          _studioMessage.value = err.localizedMessage ?: "Export app-debug.apk failed"
        },
      )
      _isDownloadingAppDebugApk.value = false
    }
  }

  fun deleteImportedApk(apkId: String) {
    viewModelScope.launch {
      apkRepo.deleteImportedApk(apkId)
      if (_selectedApkId.value == apkId) _selectedApkId.value = null
    }
  }

  fun setBuildMode(mode: BuildMode) {
    _selectedBuildMode.value = mode
  }

  fun generateDeveloperKey(ownerName: String) {
    viewModelScope.launch {
      buildVcsRepo.generateDeveloperSigningKey(ownerName).fold(
        onSuccess = { info ->
          _developerKeystore.value = info
          _studioMessage.value = "Generated signing key: ${info.alias}"
        },
        onFailure = { _studioMessage.value = it.localizedMessage ?: "Key generation failed" },
      )
    }
  }

  fun importPkcs12Keystore(resolver: ContentResolver, uri: Uri, password: String) {
    viewModelScope.launch {
      buildVcsRepo.inspectAndImportPkcs12Keystore(resolver, uri, password).fold(
        onSuccess = { info ->
          _developerKeystore.value = info
          _studioMessage.value = "Loaded PKCS12 keystore alias: ${info.alias}"
        },
        onFailure = { _studioMessage.value = it.localizedMessage ?: "Invalid keystore or password" },
      )
    }
  }

  fun runBuildAndPackageExport() {
    if (_isBuilding.value) return
    viewModelScope.launch {
      _isBuilding.value = true
      if (_editorDirty.value) {
        persistOpenFile(manual = true)
      }
      buildVcsRepo.runBuildAndPackageExport(_selectedBuildMode.value).fold(
        onSuccess = { rec ->
          _activeLogsText.value = rec.logsText
          _studioMessage.value =
            if (rec.status == "SUCCESS") "Build & bundle verified (${rec.buildMode})"
            else "Build failed (${rec.errorsCount} errors) — check Build Logs"
        },
        onFailure = { err ->
          _studioMessage.value = err.localizedMessage ?: "Build failed"
        },
      )
      _isBuilding.value = false
    }
  }

  fun viewBuildLogs(record: BuildReleaseRecordEntity) {
    _activeLogsText.value = record.logsText
    _activeSection.value = StudioSection.BUILD_LOGS
  }

  fun exportBuildArtifactToUri(record: BuildReleaseRecordEntity, resolver: ContentResolver, destUri: Uri) {
    viewModelScope.launch {
      buildVcsRepo.exportBuildArtifactToUri(record, resolver, destUri).fold(
        onSuccess = { _studioMessage.value = "Saved build bundle: ${record.outputArtifactName}" },
        onFailure = { _studioMessage.value = it.localizedMessage ?: "Export failed" },
      )
    }
  }
}
