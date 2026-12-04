package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Difference
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.studio.DiffLineKind
import com.example.ui.components.NurBadgePill
import com.example.ui.components.NurGlassCard
import com.example.ui.theme.LocalAppLanguage
import com.example.ui.theme.MonoFontFamily
import com.example.ui.viewmodel.ProjectStudioViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun VersionControlTab(studioVm: ProjectStudioViewModel) {
  val isArabic = LocalAppLanguage.current == "ar"
  val snapshots by studioVm.snapshots.collectAsStateWithLifecycle()
  val diffs by studioVm.snapshotDiffs.collectAsStateWithLifecycle()
  val inspectedTag by studioVm.inspectedSnapshotTag.collectAsStateWithLifecycle()

  var versionTag by remember { mutableStateOf("v1.0.${snapshots.size + 1}") }
  var commitMsg by remember { mutableStateOf("") }
  val df = remember { SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US) }

  LazyColumn(
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    item {
      NurGlassCard(highlighted = true) {
        Text(
          text = if (isArabic) "التحكم في الإصدارات واللقطات (Version Control)" else "Workspace Version Control & Diffs",
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold,
        )
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(
            value = versionTag,
            onValueChange = { versionTag = it },
            label = { Text(if (isArabic) "الإصدار" else "Tag") },
            singleLine = true,
            modifier = Modifier.weight(0.42f).testTag("vcs_tag_input"),
          )
          OutlinedTextField(
            value = commitMsg,
            onValueChange = { commitMsg = it },
            label = { Text(if (isArabic) "وصف التعديلات" else "Commit message") },
            singleLine = true,
            modifier = Modifier.weight(0.58f).testTag("vcs_message_input"),
          )
        }
        Spacer(Modifier.height(8.dp))
        Button(
          onClick = {
            studioVm.createVcsCommit(versionTag, commitMsg)
            commitMsg = ""
          },
          modifier = Modifier.fillMaxWidth().testTag("vcs_commit_btn"),
        ) {
          Icon(Icons.Default.Add, contentDescription = null)
          Spacer(Modifier.width(6.dp))
          Text(if (isArabic) "حفظ نسخة إصدار حالية (Commit)" else "Commit Workspace Snapshot")
        }
      }
    }

    if (inspectedTag != null) {
      item {
        NurGlassCard(highlighted = true) {
          Text(
            text =
              if (isArabic) "مقارنة الحالة الحالية مع الإصدار $inspectedTag (${diffs.size} ملفات متغيرة)"
              else "Diff vs $inspectedTag (${diffs.size} changed files)",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
          )
          if (diffs.isEmpty()) {
            Spacer(Modifier.height(4.dp))
            Text(if (isArabic) "لا توجد فروقات مع النسخة المحفوظة" else "Working tree matches snapshot")
          } else {
            diffs.forEach { d ->
              Spacer(Modifier.height(8.dp))
              Text("${d.status}: ${d.relativePath}", style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFontFamily), fontWeight = FontWeight.Bold)
              d.lines.filter { it.kind != DiffLineKind.CONTEXT }.take(12).forEach { line ->
                val prefix = if (line.kind == DiffLineKind.ADDED) "+ " else "- "
                val color = if (line.kind == DiffLineKind.ADDED) Color(0xFF4ADE80) else Color(0xFFF87171)
                Text(
                  text = "$prefix${line.lineNumber}: ${line.text}",
                  style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                  color = color,
                )
              }
            }
          }
        }
      }
    }

    items(snapshots, key = { it.id }) { snap ->
      NurGlassCard {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
          Column(modifier = Modifier.weight(1f)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
              NurBadgePill(text = snap.versionTag)
              Text(df.format(Date(snap.createdAtMs)), style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily))
            }
            Spacer(Modifier.height(4.dp))
            Text(snap.message, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text("${snap.fileCount} files • ${snap.totalBytes / 1024} KB • SHA ${snap.treeSha256.take(12)}", style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily))
          }
          IconButton(onClick = { studioVm.deleteSnapshot(snap.id) }) {
            Icon(Icons.Default.Delete, contentDescription = "Delete", tint = MaterialTheme.colorScheme.error)
          }
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedButton(onClick = { studioVm.inspectSnapshotDiff(snap) }) {
            Icon(Icons.Default.Difference, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text(if (isArabic) "عرض الفروقات" else "Diff")
          }
          OutlinedButton(onClick = { studioVm.restoreSnapshot(snap.id) }) {
            Icon(Icons.Default.Restore, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text(if (isArabic) "استرجاع النسخة" else "Restore")
          }
        }
      }
    }
  }
}

@Composable
fun BackupManagerTab(studioVm: ProjectStudioViewModel) {
  val isArabic = LocalAppLanguage.current == "ar"
  val backups by studioVm.backups.collectAsStateWithLifecycle()
  val df = remember { SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US) }

  LazyColumn(
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    item {
      NurGlassCard(highlighted = true) {
        Text(
          text = if (isArabic) "مدير النسخ الاحتياطي التلقائي" else "Automatic Pre-Edit Backup Vault",
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold,
        )
        Spacer(Modifier.height(4.dp))
        Text(
          text =
            if (isArabic) "يتم إنشاء نسخة احتياطية تلقائياً قبل أي تعديل أو حذف أو استبدال لحماية ملفات المشروع."
            else "Every edit, overwrite, rename, or deletion creates an automatic backup snapshot.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }

    items(backups, key = { it.id }) { bak ->
      NurGlassCard {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
          Column(modifier = Modifier.weight(1f)) {
            Text(bak.originalRelativePath, style = MaterialTheme.typography.titleSmall.copy(fontFamily = MonoFontFamily), fontWeight = FontWeight.Bold)
            Text(bak.reason, style = MaterialTheme.typography.bodySmall)
            Text("${df.format(Date(bak.createdAtMs))} • ${bak.sizeBytes} B", style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily))
          }
          IconButton(onClick = { studioVm.restoreBackup(bak.id) }, modifier = Modifier.testTag("restore_backup_${bak.id}")) {
            Icon(Icons.Default.Restore, contentDescription = "Restore", tint = MaterialTheme.colorScheme.primary)
          }
          IconButton(onClick = { studioVm.deleteBackup(bak.id) }) {
            Icon(Icons.Default.Delete, contentDescription = "Delete", tint = MaterialTheme.colorScheme.error)
          }
        }
      }
    }
  }
}
