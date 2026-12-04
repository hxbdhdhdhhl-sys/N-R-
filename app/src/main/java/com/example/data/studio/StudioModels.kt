package com.example.data.studio

enum class StudioFileType {
  KOTLIN,
  JAVA,
  XML,
  MANIFEST,
  JSON,
  GRADLE,
  TXT,
  IMAGE,
  ZIP,
  OTHER,
}

data class StudioFileNode(
  val relativePath: String,
  val name: String,
  val isDirectory: Boolean,
  val sizeBytes: Long,
  val lastModifiedMs: Long,
  val fileType: StudioFileType,
  val childCount: Int = 0,
)

data class WorkspaceSearchHit(
  val relativePath: String,
  val lineNumber: Int, // 0 if filename match
  val preview: String,
)

data class ParsedStringEntry(
  val name: String,
  val value: String,
)

data class ParsedColorEntry(
  val name: String,
  val hex: String,
)

data class ParsedDependencyEntry(
  val configuration: String,
  val notation: String,
  val lineIndex: Int,
)

data class ParsedManifestSummary(
  val packageName: String,
  val appLabel: String,
  val minSdk: String,
  val targetSdk: String,
  val versionName: String,
  val versionCode: String,
  val permissions: List<String>,
  val activities: List<String>,
  val services: List<String>,
)

enum class BuildLogLevel {
  INFO,
  WARN,
  ERROR,
}

data class BuildLogEntry(
  val level: BuildLogLevel,
  val fileRelativePath: String,
  val line: Int,
  val message: String,
  val timestampMs: Long = System.currentTimeMillis(),
)

enum class BuildMode(val id: String) {
  DEBUG("DEBUG"),
  RELEASE("RELEASE"),
}

data class ValidationSummary(
  val passed: Boolean,
  val scannedFilesCount: Int,
  val errorsCount: Int,
  val warningsCount: Int,
  val logs: List<BuildLogEntry>,
  val detectedAppName: String,
  val detectedPackage: String,
  val detectedVersionName: String,
  val detectedVersionCode: String,
  val detectedMinSdk: String,
  val detectedTargetSdk: String,
)

data class ApkInspectionReport(
  val id: String,
  val fileName: String,
  val vaultedPath: String,
  val sha256: String,
  val md5: String,
  val fileSizeBytes: Long,
  val appName: String,
  val packageName: String,
  val versionName: String,
  val versionCode: Long,
  val minSdk: Int,
  val targetSdk: Int,
  val permissions: List<String>,
  val activitiesCount: Int,
  val servicesCount: Int,
  val dexCount: Int,
  val abiList: List<String>,
  val signingCertSubject: String,
  val signingCertIssuer: String,
  val signingCertSha256: String,
  val signingAlgorithm: String,
  val validFrom: String,
  val validTo: String,
  val isDebugSigned: Boolean,
  val integrityPassed: Boolean,
  val integrityNotes: String,
  val isOriginalPreserved: Boolean,
  val isSelfApp: Boolean,
  val importedAtMs: Long,
)

data class ApkComparisonReport(
  val leftApk: ApkInspectionReport,
  val rightApk: ApkInspectionReport,
  val versionCodeDelta: Long,
  val sizeDeltaBytes: Long,
  val minSdkChanged: Boolean,
  val targetSdkChanged: Boolean,
  val signatureMatches: Boolean,
  val addedPermissions: List<String>,
  val removedPermissions: List<String>,
)

enum class DiffLineKind {
  CONTEXT,
  ADDED,
  REMOVED,
}

data class FileDiffLine(
  val kind: DiffLineKind,
  val lineNumber: Int,
  val text: String,
)

data class FileDiffSummary(
  val relativePath: String,
  val status: String, // MODIFIED, ADDED, DELETED
  val lines: List<FileDiffLine>,
)

data class DeveloperKeystoreInfo(
  val alias: String,
  val subjectCn: String,
  val sha256Fingerprint: String,
  val algorithm: String,
  val createdAtMs: Long,
  val storageType: String, // ANDROID_KEYSTORE or PKCS12_IMPORTED
)
