package com.example.ui.screens

import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.DriveFileMove
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.NoteAdd
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.studio.ParsedColorEntry
import com.example.data.studio.ParsedStringEntry
import com.example.data.studio.StudioFileType
import com.example.ui.components.NurBadgePill
import com.example.ui.components.NurGlassCard
import com.example.ui.components.NurSubTopBar
import com.example.ui.theme.LocalAppLanguage
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.nurStrings
import com.example.ui.viewmodel.ProjectStudioViewModel
import com.example.ui.viewmodel.SessionViewModel
import com.example.ui.viewmodel.StudioSection

private data class StudioTabDef(
  val section: StudioSection,
  val titleAr: String,
  val titleEn: String,
  val icon: ImageVector,
)

@Composable
fun ProjectStudioHubScreen(
  studioVm: ProjectStudioViewModel,
  sessionVm: SessionViewModel,
  onBack: () -> Unit,
) {
  val isArabic = LocalAppLanguage.current == "ar"
  val activeSection by studioVm.activeSection.collectAsStateWithLifecycle()
  val studioMsg by studioVm.studioMessage.collectAsStateWithLifecycle()

  LaunchedEffect(studioMsg) {
    val m = studioMsg
    if (m != null) {
      sessionVm.showBanner(m)
      studioVm.clearMessage()
    }
  }

  val tabs =
    listOf(
      StudioTabDef(StudioSection.EXPLORER, "مستكشف المشروع", "Project Explorer", Icons.Default.FolderOpen),
      StudioTabDef(StudioSection.EDITOR, "محرر الملفات", "File Editor", Icons.Default.Code),
      StudioTabDef(StudioSection.APK_MANAGER, "مدير APK", "APK Manager", Icons.Default.Android),
      StudioTabDef(StudioSection.BUILD_MANAGER, "البناء والتوقيع", "Build Manager", Icons.Default.Build),
      StudioTabDef(StudioSection.VERSION_CONTROL, "إدارة الإصدارات", "Version Control", Icons.Default.History),
      StudioTabDef(StudioSection.BACKUP_MANAGER, "النسخ الاحتياطي", "Backup Manager", Icons.Default.Backup),
      StudioTabDef(StudioSection.BUILD_LOGS, "سجلات البناء", "Build Logs", Icons.Default.Terminal),
      StudioTabDef(StudioSection.EXPORT_CENTER, "تصدير APK والحزم", "Export APK", Icons.Default.Archive),
    )

  Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
    NurSubTopBar(
      title = if (isArabic) "استوديو المشروع و APK" else "Project & APK Studio",
      onBack = onBack,
    )

    LazyRow(
      contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      items(tabs, key = { it.section.name }) { tab ->
        FilterChip(
          selected = activeSection == tab.section,
          onClick = { studioVm.selectSection(tab.section) },
          leadingIcon = { Icon(tab.icon, contentDescription = null, modifier = Modifier.size(16.dp)) },
          label = { Text(if (isArabic) tab.titleAr else tab.titleEn, maxLines = 1, overflow = TextOverflow.Ellipsis) },
          modifier = Modifier.testTag("studio_tab_${tab.section.name.lowercase()}"),
        )
      }
    }

    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
      when (activeSection) {
        StudioSection.EXPLORER -> ProjectExplorerTab(studioVm)
        StudioSection.EDITOR -> FileEditorTab(studioVm)
        StudioSection.APK_MANAGER -> ApkManagerTab(studioVm)
        StudioSection.BUILD_MANAGER -> BuildManagerTab(studioVm)
        StudioSection.VERSION_CONTROL -> VersionControlTab(studioVm)
        StudioSection.BACKUP_MANAGER -> BackupManagerTab(studioVm)
        StudioSection.BUILD_LOGS -> BuildLogsTab(studioVm)
        StudioSection.EXPORT_CENTER -> ExportCenterTab(studioVm)
      }
    }
  }
}

@Composable
private fun ProjectExplorerTab(studioVm: ProjectStudioViewModel) {
  val context = LocalContext.current
  val strings = nurStrings()
  val isArabic = LocalAppLanguage.current == "ar"
  val currentDir by studioVm.currentDirPath.collectAsStateWithLifecycle()
  val nodes by studioVm.directoryNodes.collectAsStateWithLifecycle()
  val searchQuery by studioVm.searchQuery.collectAsStateWithLifecycle()
  val searchHits by studioVm.searchHits.collectAsStateWithLifecycle()

  var showNewFileDialog by remember { mutableStateOf(false) }
  var showNewFolderDialog by remember { mutableStateOf(false) }
  var renameTargetPath by remember { mutableStateOf<String?>(null) }
  var dialogInput by remember { mutableStateOf("") }

  val importDocLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
      if (uri != null) studioVm.importFileFromDevice(context.contentResolver, uri)
    }
  val exportZipLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
      if (uri != null) studioVm.exportWorkspaceToUri(context.contentResolver, uri)
    }

  LazyColumn(
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    item {
      NurGlassCard(highlighted = true) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = if (isArabic) "مسار المشروع الفعلي" else "Active Workspace Path",
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.primary,
            )
            Text(
              text = "/${currentDir.ifBlank { "root" }}",
              style = MaterialTheme.typography.titleSmall.copy(fontFamily = MonoFontFamily),
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
          if (currentDir.isNotBlank()) {
            IconButton(onClick = { studioVm.navigateUp() }, modifier = Modifier.testTag("explorer_up_btn")) {
              Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Up")
            }
          }
        }
        Spacer(Modifier.height(10.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          item {
            OutlinedButton(
              onClick = {
                dialogInput = ""
                showNewFileDialog = true
              },
              modifier = Modifier.testTag("explorer_new_file_btn"),
            ) {
              Icon(Icons.Default.NoteAdd, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(4.dp))
              Text(if (isArabic) "ملف جديد" else "New File")
            }
          }
          item {
            OutlinedButton(
              onClick = {
                dialogInput = ""
                showNewFolderDialog = true
              },
              modifier = Modifier.testTag("explorer_new_folder_btn"),
            ) {
              Icon(Icons.Default.CreateNewFolder, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(4.dp))
              Text(if (isArabic) "مجلد" else "Folder")
            }
          }
          item {
            OutlinedButton(
              onClick = {
                importDocLauncher.launch(arrayOf("application/zip", "text/*", "application/json", "application/xml", "image/*", "*/*"))
              },
              modifier = Modifier.testTag("explorer_import_btn"),
            ) {
              Icon(Icons.Default.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(4.dp))
              Text(if (isArabic) "استيراد ملف/ZIP" else "Import File/ZIP")
            }
          }
          item {
            OutlinedButton(
              onClick = { exportZipLauncher.launch("NUR_Project_Source.zip") },
              modifier = Modifier.testTag("explorer_export_zip_btn"),
            ) {
              Icon(Icons.Default.Archive, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(4.dp))
              Text(if (isArabic) "تصدير ZIP" else "Export ZIP")
            }
          }
          item {
            OutlinedButton(
              onClick = { studioVm.resetNurWorkspaceTemplate() },
              modifier = Modifier.testTag("explorer_reset_btn"),
            ) {
              Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(4.dp))
              Text(if (isArabic) "تهيئة NŪR" else "Reset NŪR")
            }
          }
        }
      }
    }

    item {
      OutlinedTextField(
        value = searchQuery,
        onValueChange = { studioVm.searchFiles(it) },
        placeholder = { Text(if (isArabic) "ابحث عن ملف أو نص برمجي داخل المشروع..." else "Search files or code content...") },
        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
        singleLine = true,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth().testTag("explorer_search_input"),
      )
    }

    if (searchQuery.isNotBlank()) {
      items(searchHits) { hit ->
        NurGlassCard(
          onClick = { studioVm.openFile(hit.relativePath, switchToEditor = true) },
          modifier = Modifier.testTag("search_hit_${hit.relativePath}_${hit.lineNumber}"),
        ) {
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(hit.relativePath, style = MaterialTheme.typography.titleSmall.copy(fontFamily = MonoFontFamily), modifier = Modifier.weight(1f))
            if (hit.lineNumber > 0) NurBadgePill(text = "L${hit.lineNumber}")
          }
          if (hit.preview.isNotBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(hit.preview, style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily), color = MaterialTheme.colorScheme.onSurfaceVariant)
          }
        }
      }
    } else {
      items(nodes, key = { it.relativePath }) { node ->
        NurGlassCard(
          onClick = {
            if (node.isDirectory) studioVm.navigateInto(node.relativePath)
            else studioVm.openFile(node.relativePath, switchToEditor = true)
          },
          modifier = Modifier.testTag("explorer_node_${node.name}"),
        ) {
          Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Icon(
              imageVector =
                when {
                  node.isDirectory -> Icons.Default.Folder
                  node.fileType == StudioFileType.IMAGE -> Icons.Default.Image
                  node.fileType == StudioFileType.KOTLIN || node.fileType == StudioFileType.JAVA || node.fileType == StudioFileType.GRADLE -> Icons.Default.Code
                  else -> Icons.Default.Description
                },
              contentDescription = null,
              tint = if (node.isDirectory) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary,
              modifier = Modifier.size(24.dp),
            )
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
              Text(node.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
              Text(
                text =
                  if (node.isDirectory) (if (isArabic) "${node.childCount} عنصر" else "${node.childCount} items")
                  else "${node.sizeBytes} B • ${node.fileType.name}",
                style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            IconButton(
              onClick = {
                dialogInput = node.name
                renameTargetPath = node.relativePath
              },
              modifier = Modifier.testTag("rename_node_${node.name}"),
            ) {
              Icon(Icons.AutoMirrored.Filled.DriveFileMove, contentDescription = "Rename")
            }
            IconButton(
              onClick = { studioVm.deleteNode(node.relativePath) },
              modifier = Modifier.testTag("delete_node_${node.name}"),
            ) {
              Icon(Icons.Default.Delete, contentDescription = "Delete", tint = MaterialTheme.colorScheme.error)
            }
          }
        }
      }
    }
  }

  if (showNewFileDialog) {
    AlertDialog(
      onDismissRequest = { showNewFileDialog = false },
      title = { Text(if (isArabic) "إنشاء ملف جديد" else "Create New File") },
      text = {
        OutlinedTextField(
          value = dialogInput,
          onValueChange = { dialogInput = it },
          placeholder = { Text("Example.kt / data.json / notes.txt") },
          singleLine = true,
        )
      },
      confirmButton = {
        Button(onClick = {
          if (dialogInput.isNotBlank()) studioVm.createNewFile(dialogInput)
          showNewFileDialog = false
        }) { Text(strings.save) }
      },
      dismissButton = { TextButton(onClick = { showNewFileDialog = false }) { Text(strings.cancel) } },
    )
  }

  if (showNewFolderDialog) {
    AlertDialog(
      onDismissRequest = { showNewFolderDialog = false },
      title = { Text(if (isArabic) "إنشاء مجلد جديد" else "Create Folder") },
      text = {
        OutlinedTextField(
          value = dialogInput,
          onValueChange = { dialogInput = it },
          placeholder = { Text("utils") },
          singleLine = true,
        )
      },
      confirmButton = {
        Button(onClick = {
          if (dialogInput.isNotBlank()) studioVm.createNewFolder(dialogInput)
          showNewFolderDialog = false
        }) { Text(strings.save) }
      },
      dismissButton = { TextButton(onClick = { showNewFolderDialog = false }) { Text(strings.cancel) } },
    )
  }

  if (renameTargetPath != null) {
    AlertDialog(
      onDismissRequest = { renameTargetPath = null },
      title = { Text(if (isArabic) "إعادة التسمية" else "Rename") },
      text = { OutlinedTextField(value = dialogInput, onValueChange = { dialogInput = it }, singleLine = true) },
      confirmButton = {
        Button(onClick = {
          val target = renameTargetPath
          if (target != null && dialogInput.isNotBlank()) studioVm.renameNode(target, dialogInput)
          renameTargetPath = null
        }) { Text(strings.save) }
      },
      dismissButton = { TextButton(onClick = { renameTargetPath = null }) { Text(strings.cancel) } },
    )
  }
}

@Composable
private fun FileEditorTab(studioVm: ProjectStudioViewModel) {
  val context = LocalContext.current
  val strings = nurStrings()
  val isArabic = LocalAppLanguage.current == "ar"
  val openedPath by studioVm.openedFilePath.collectAsStateWithLifecycle()
  val openedType by studioVm.openedFileType.collectAsStateWithLifecycle()
  val editorContent by studioVm.editorContent.collectAsStateWithLifecycle()
  val imageFile by studioVm.openedImageFile.collectAsStateWithLifecycle()
  val autoSaveLabel by studioVm.autoSaveLabel.collectAsStateWithLifecycle()
  val syntaxErr by studioVm.liveSyntaxError.collectAsStateWithLifecycle()

  val manifestSummary by studioVm.manifestSummary.collectAsStateWithLifecycle()
  val stringsList by studioVm.stringsEntries.collectAsStateWithLifecycle()
  val colorsList by studioVm.colorsEntries.collectAsStateWithLifecycle()
  val dependencies by studioVm.gradleDependencies.collectAsStateWithLifecycle()

  var editorModeTab by remember { mutableIntStateOf(0) } // 0=Code, 1=Strings/Colors, 2=Gradle/Manifest, 3=Resources
  var newStrKey by remember { mutableStateOf("") }
  var newStrVal by remember { mutableStateOf("") }
  var newColorName by remember { mutableStateOf("") }
  var newColorHex by remember { mutableStateOf("#0E6B4F") }
  var newDepNotation by remember { mutableStateOf("") }
  var newImgResName by remember { mutableStateOf("custom_banner") }

  val imagePicker =
    rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
      if (uri != null) studioVm.importDrawableImage(context.contentResolver, uri, newImgResName)
    }

  Column(modifier = Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      val modeLabels =
        if (isArabic) listOf("المحرر البرمجي", "النصوص والألوان", "Gradle و Manifest", "الصور والموارد")
        else listOf("Code Editor", "Strings & Colors", "Gradle & Manifest", "Images & Icons")
      modeLabels.forEachIndexed { idx, lbl ->
        item {
          FilterChip(
            selected = editorModeTab == idx,
            onClick = { editorModeTab = idx },
            label = { Text(lbl) },
            modifier = Modifier.testTag("editor_mode_$idx"),
          )
        }
      }
    }

    when (editorModeTab) {
      0 -> {
        NurGlassCard(highlighted = true) {
          Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = openedPath ?: (if (isArabic) "لم يتم فتح ملف" else "No file open"),
                style = MaterialTheme.typography.titleSmall.copy(fontFamily = MonoFontFamily),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NurBadgePill(text = openedType.name)
                if (autoSaveLabel.isNotBlank()) NurBadgePill(text = autoSaveLabel)
              }
            }
            IconButton(onClick = { studioVm.createManualBackup() }, modifier = Modifier.testTag("editor_backup_btn")) {
              Icon(Icons.Default.Backup, contentDescription = "Backup", tint = MaterialTheme.colorScheme.secondary)
            }
            IconButton(onClick = { studioVm.saveOpenFileNow() }, modifier = Modifier.testTag("editor_save_btn")) {
              Icon(Icons.Default.Save, contentDescription = strings.save, tint = MaterialTheme.colorScheme.primary)
            }
          }
          if (syntaxErr != null) {
            Spacer(Modifier.height(6.dp))
            Text(
              text = "⚠ $syntaxErr",
              style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily),
              color = MaterialTheme.colorScheme.error,
            )
          }
        }

        if (openedType == StudioFileType.IMAGE && imageFile != null) {
          val bmp = remember(imageFile) { BitmapFactory.decodeFile(imageFile!!.absolutePath) }
          NurGlassCard(modifier = Modifier.fillMaxWidth().weight(1f)) {
            if (bmp != null) {
              Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = openedPath,
                modifier = Modifier.fillMaxWidth().weight(1f),
              )
              Spacer(Modifier.height(8.dp))
              Text("${bmp.width}×${bmp.height}px • ${imageFile!!.length() / 1024} KB", style = MaterialTheme.typography.labelMedium)
            } else {
              Text(if (isArabic) "تعذر عرض الصورة" else "Unable to decode image")
            }
          }
        } else {
          OutlinedTextField(
            value = editorContent,
            onValueChange = { studioVm.onEditorTextChanged(it) },
            textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = MonoFontFamily),
            modifier = Modifier.fillMaxWidth().weight(1f).testTag("studio_code_editor_input"),
            label = { Text(if (isArabic) "تحرير مباشر مع حفظ تلقائي" else "Live Edit (Auto-Saves & Backed Up)") },
          )
        }
      }

      1 -> {
        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          item {
            NurGlassCard(highlighted = true) {
              Text(if (isArabic) "إدارة النصوص (strings.xml)" else "Strings Resource Editor", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
              Spacer(Modifier.height(8.dp))
              Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = newStrKey, onValueChange = { newStrKey = it }, label = { Text("key") }, modifier = Modifier.weight(1f))
                OutlinedTextField(value = newStrVal, onValueChange = { newStrVal = it }, label = { Text("value") }, modifier = Modifier.weight(1f))
                Button(onClick = {
                  if (newStrKey.isNotBlank()) {
                    val updated = stringsList.filterNot { it.name == newStrKey.trim() } + ParsedStringEntry(newStrKey.trim(), newStrVal)
                    studioVm.saveStructuredStrings(updated)
                    newStrKey = ""
                    newStrVal = ""
                  }
                }) { Icon(Icons.Default.Add, contentDescription = "Add String") }
              }
            }
          }
          items(stringsList) { entry ->
            NurGlassCard {
              Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(entry.name, style = MaterialTheme.typography.labelLarge.copy(fontFamily = MonoFontFamily), color = MaterialTheme.colorScheme.primary)
                  Text(entry.value, style = MaterialTheme.typography.bodyMedium)
                }
                IconButton(onClick = { studioVm.saveStructuredStrings(stringsList.filterNot { it.name == entry.name }) }) {
                  Icon(Icons.Default.Delete, contentDescription = "Delete", tint = MaterialTheme.colorScheme.error)
                }
              }
            }
          }
          item {
            NurGlassCard(highlighted = true) {
              Text(if (isArabic) "إدارة الألوان (colors.xml)" else "Colors Resource Editor", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
              Spacer(Modifier.height(8.dp))
              Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = newColorName, onValueChange = { newColorName = it }, label = { Text("name") }, modifier = Modifier.weight(1f))
                OutlinedTextField(value = newColorHex, onValueChange = { newColorHex = it }, label = { Text("#RRGGBB") }, modifier = Modifier.weight(1f))
                Button(onClick = {
                  if (newColorName.isNotBlank() && newColorHex.startsWith("#")) {
                    val updated = colorsList.filterNot { it.name == newColorName.trim() } + ParsedColorEntry(newColorName.trim(), newColorHex.trim())
                    studioVm.saveStructuredColors(updated)
                    newColorName = ""
                  }
                }) { Icon(Icons.Default.Add, contentDescription = "Add Color") }
              }
            }
          }
          items(colorsList) { c ->
            val parsedColor = runCatching { Color(android.graphics.Color.parseColor(c.hex)) }.getOrDefault(MaterialTheme.colorScheme.primary)
            NurGlassCard {
              Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Box(modifier = Modifier.size(30.dp).clip(CircleShape).background(parsedColor).border(1.dp, Color.White, CircleShape))
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                  Text(c.name, style = MaterialTheme.typography.titleSmall.copy(fontFamily = MonoFontFamily))
                  Text(c.hex, style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily))
                }
                IconButton(onClick = { studioVm.saveStructuredColors(colorsList.filterNot { it.name == c.name }) }) {
                  Icon(Icons.Default.Delete, contentDescription = "Delete", tint = MaterialTheme.colorScheme.error)
                }
              }
            }
          }
        }
      }

      2 -> {
        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          manifestSummary?.let { ms ->
            item {
              NurGlassCard(highlighted = true) {
                Text("AndroidManifest & SDK", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(6.dp))
                Text("Package: ${ms.packageName} • Label: ${ms.appLabel}", style = MaterialTheme.typography.bodyMedium)
                Text("Version: ${ms.versionName} (${ms.versionCode}) • minSdk ${ms.minSdk} • targetSdk ${ms.targetSdk}", style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily))
                Spacer(Modifier.height(6.dp))
                Text("Permissions (${ms.permissions.size}): ${ms.permissions.joinToString { it.substringAfterLast('.') }}", style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                  OutlinedButton(onClick = {
                    studioVm.openFile("app/src/main/AndroidManifest.xml")
                    editorModeTab = 0
                  }) {
                    Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(if (isArabic) "تحرير Manifest" else "Edit Manifest")
                  }
                  OutlinedButton(onClick = {
                    studioVm.openFile("app/build.gradle.kts")
                    editorModeTab = 0
                  }) {
                    Text(if (isArabic) "تحرير Gradle" else "Edit Gradle")
                  }
                }
              }
            }
          }
          item {
            NurGlassCard {
              Text(if (isArabic) "إدارة المكتبات والاعتماديات (Gradle)" else "Dependencies Manager", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
              Spacer(Modifier.height(8.dp))
              Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                  value = newDepNotation,
                  onValueChange = { newDepNotation = it },
                  placeholder = { Text("com.squareup.okhttp3:okhttp:4.12.0") },
                  singleLine = true,
                  modifier = Modifier.weight(1f).testTag("gradle_dep_input"),
                )
                Button(onClick = {
                  studioVm.addGradleDependency("implementation", newDepNotation)
                  newDepNotation = ""
                }) { Icon(Icons.Default.Add, contentDescription = "Add Dependency") }
              }
            }
          }
          items(dependencies) { dep ->
            NurGlassCard {
              Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                  NurBadgePill(text = dep.configuration)
                  Spacer(Modifier.height(4.dp))
                  Text(dep.notation, style = MaterialTheme.typography.bodyMedium.copy(fontFamily = MonoFontFamily))
                }
                IconButton(onClick = { studioVm.removeGradleDependency(dep.lineIndex) }) {
                  Icon(Icons.Default.Delete, contentDescription = "Remove", tint = MaterialTheme.colorScheme.error)
                }
              }
            }
          }
        }
      }

      else -> {
        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          item {
            NurGlassCard(highlighted = true) {
              Text(if (isArabic) "استيراد صورة أو أيقونة إلى موارد المشروع" else "Import Image / Icon to res/drawable", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
              Spacer(Modifier.height(8.dp))
              OutlinedTextField(
                value = newImgResName,
                onValueChange = { newImgResName = it },
                label = { Text(if (isArabic) "اسم المورد (حروف إنجليزية صغيرة و_)" else "Resource Name (a-z0-9_)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
              )
              Spacer(Modifier.height(8.dp))
              Button(
                onClick = {
                  imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                },
                modifier = Modifier.fillMaxWidth().testTag("import_drawable_image_btn"),
              ) {
                Icon(Icons.Default.Image, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(if (isArabic) "اختيار صورة من الهاتف" else "Pick Image from Device")
              }
            }
          }
          item {
            OutlinedButton(
              onClick = {
                studioVm.openFile("app/src/main/res/drawable/ic_nur_emblem.xml")
                editorModeTab = 0
              },
              modifier = Modifier.fillMaxWidth(),
            ) {
              Text(if (isArabic) "تعديل أيقونة الشعار المتجهية ic_nur_emblem.xml" else "Edit Vector Emblem XML (ic_nur_emblem.xml)")
            }
          }
        }
      }
    }
  }
}
