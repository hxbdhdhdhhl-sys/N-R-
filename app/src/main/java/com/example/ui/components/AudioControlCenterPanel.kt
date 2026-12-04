package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.audio.AudioPlaybackState
import com.example.core.AudioClarityProfile
import com.example.core.AudioQualityTier
import com.example.data.local.LocalAppPreferences
import com.example.ui.theme.LocalAppLanguage
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.nurStrings
import kotlin.math.roundToInt

@Composable
fun AudioControlCenterPanel(
  prefs: LocalAppPreferences,
  audioState: AudioPlaybackState,
  onQuranVolumeChange: (Float) -> Unit,
  onEffectsVolumeChange: (Float) -> Unit,
  onToggleMute: () -> Unit,
  onRestoreAudioDefaults: () -> Unit,
  onSelectQualityTier: (AudioQualityTier) -> Unit,
  onSelectClarityProfile: (AudioClarityProfile) -> Unit,
  onSelectSpeed: (Float) -> Unit,
  onTestSoundEffect: () -> Unit,
  onTogglePlayPause: (() -> Unit)? = null,
  onOpenFullAudioPerfSettings: (() -> Unit)? = null,
  showIndependentTransport: Boolean = false,
  modifier: Modifier = Modifier,
) {
  val strings = nurStrings()
  val isArabic = LocalAppLanguage.current == "ar"
  val quranPct = (prefs.quranVolume * 100f).roundToInt().coerceIn(0, 100)
  val effectsPct = (prefs.effectsVolume * 100f).roundToInt().coerceIn(0, 100)
  val currentClarity = AudioClarityProfile.fromId(prefs.audioClarityProfile)
  val currentQuality = AudioQualityTier.fromId(prefs.audioQualityTier)

  NurGlassCard(highlighted = true, modifier = modifier.testTag("audio_control_center_panel")) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Icon(Icons.Default.GraphicEq, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Text(
          text = strings.audioControlCenter,
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold,
        )
      }
      val statusText =
        when {
          prefs.isAudioMuted -> if (isArabic) "مكتوم" else "Muted"
          audioState.isPlaying -> if (isArabic) "يعمل • ${audioState.activeBitrateLabel}" else "Playing • ${audioState.activeBitrateLabel}"
          audioState.isBuffering -> if (isArabic) "جارٍ التحميل..." else "Buffering..."
          else -> "${quranPct}%"
        }
      NurBadgePill(text = statusText)
    }

    Spacer(Modifier.height(10.dp))

    // Independent Quran Volume Slider (0% - 100%)
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(strings.quranVolumeLabel, style = MaterialTheme.typography.labelLarge)
      Text(
        text = if (prefs.isAudioMuted) "0% (${if (isArabic) "مكتوم" else "Muted"})" else "$quranPct%",
        style = MaterialTheme.typography.labelLarge.copy(fontFamily = MonoFontFamily),
        color = MaterialTheme.colorScheme.primary,
        fontWeight = FontWeight.Bold,
      )
    }
    Slider(
      value = prefs.quranVolume,
      onValueChange = { onQuranVolumeChange(it) },
      valueRange = 0f..1f,
      modifier = Modifier.fillMaxWidth().testTag("acc_quran_volume_slider"),
    )

    // Sound Effects Volume Slider (0% - 100%)
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(strings.effectsVolumeLabel, style = MaterialTheme.typography.labelLarge)
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
          text = if (prefs.isAudioMuted) "0%" else "$effectsPct%",
          style = MaterialTheme.typography.labelLarge.copy(fontFamily = MonoFontFamily),
          color = MaterialTheme.colorScheme.secondary,
          fontWeight = FontWeight.Bold,
        )
        IconButton(
          onClick = onTestSoundEffect,
          modifier = Modifier.size(48.dp).testTag("acc_test_fx_btn"),
        ) {
          Icon(
            Icons.AutoMirrored.Filled.VolumeUp,
            contentDescription = if (isArabic) "اختبار صوت المؤثرات" else "Test Sound Effect",
            tint = MaterialTheme.colorScheme.secondary,
          )
        }
      }
    }
    Slider(
      value = prefs.effectsVolume,
      onValueChange = { onEffectsVolumeChange(it) },
      valueRange = 0f..1f,
      modifier = Modifier.fillMaxWidth().testTag("acc_effects_volume_slider"),
    )

    // Mute & Restore Defaults Row
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      Button(
        onClick = onToggleMute,
        colors =
          if (prefs.isAudioMuted) {
            ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
          } else {
            ButtonDefaults.buttonColors()
          },
        modifier = Modifier.weight(1f).height(48.dp).testTag("acc_mute_btn"),
      ) {
        Icon(
          imageVector = if (prefs.isAudioMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
          contentDescription = null,
          modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(6.dp))
        Text(
          text =
            if (prefs.isAudioMuted) (if (isArabic) "إلغاء الكتم" else "Unmute")
            else strings.muteAudioLabel,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }

      OutlinedButton(
        onClick = onRestoreAudioDefaults,
        modifier = Modifier.weight(1f).height(48.dp).testTag("acc_restore_defaults_btn"),
      ) {
        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text(strings.restoreDefaultsLabel, maxLines = 1, overflow = TextOverflow.Ellipsis)
      }
    }

    Spacer(Modifier.height(10.dp))

    // Audio Clarity DSP Profile Chips
    Text(
      text = if (isArabic) "معالجة نقاء الصوت القرآني:" else "Quran Audio Clarity Profile:",
      style = MaterialTheme.typography.labelLarge,
    )
    Spacer(Modifier.height(6.dp))
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      items(AudioClarityProfile.entries) { profile ->
        FilterChip(
          selected = currentClarity == profile,
          onClick = { onSelectClarityProfile(profile) },
          label = { Text(if (isArabic) profile.labelAr else profile.labelEn) },
          modifier = Modifier.testTag("acc_clarity_${profile.id}"),
        )
      }
    }

    Spacer(Modifier.height(8.dp))

    // Audio Quality Tier Chips
    Text(
      text = strings.audioQualityLabel,
      style = MaterialTheme.typography.labelLarge,
    )
    Spacer(Modifier.height(6.dp))
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      items(AudioQualityTier.entries) { tier ->
        FilterChip(
          selected = currentQuality == tier,
          onClick = { onSelectQualityTier(tier) },
          label = { Text(if (isArabic) tier.labelAr else tier.labelEn) },
          modifier = Modifier.testTag("acc_quality_${tier.id}"),
        )
      }
    }

    Spacer(Modifier.height(8.dp))

    // Pitch-Preserved Playback Speed Control
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Icon(Icons.Default.Speed, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
        Text(
          text = if (isArabic) "سرعة التلاوة (ثابتة النبرة):" else "Pitch-Safe Speed:",
          style = MaterialTheme.typography.labelLarge,
        )
      }
      Text(
        text = String.format(java.util.Locale.US, "%.2fx", prefs.preferredPlaybackSpeed),
        style = MaterialTheme.typography.labelLarge.copy(fontFamily = MonoFontFamily),
        color = MaterialTheme.colorScheme.primary,
      )
    }
    Spacer(Modifier.height(6.dp))
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      items(listOf(0.75f, 1.0f, 1.25f, 1.5f)) { spd ->
        FilterChip(
          selected = kotlin.math.abs(prefs.preferredPlaybackSpeed - spd) < 0.02f,
          onClick = { onSelectSpeed(spd) },
          label = { Text("${spd}x") },
          modifier = Modifier.testTag("acc_speed_$spd"),
        )
      }
    }

    AnimatedVisibility(visible = showIndependentTransport && onTogglePlayPause != null) {
      Column {
        Spacer(Modifier.height(10.dp))
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text =
                if (audioState.hasActiveMedia) "${audioState.surahName} • ${audioState.reciterName}"
                else if (isArabic) "مشغل القرآن المستقل جاهز"
                else "Independent Quran Player Ready",
              style = MaterialTheme.typography.bodySmall,
              fontWeight = FontWeight.SemiBold,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Text(
              text =
                if (isArabic) "التخزين المؤقت: ${audioState.bufferedPercent}% • النقاء: ${currentClarity.labelAr}"
                else "Buffer: ${audioState.bufferedPercent}% • DSP: ${currentClarity.labelEn}",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          OutlinedButton(
            onClick = { onTogglePlayPause?.invoke() },
            modifier = Modifier.height(48.dp).testTag("acc_independent_play_btn"),
          ) {
            Icon(
              imageVector = if (audioState.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
              contentDescription = null,
            )
            Spacer(Modifier.width(4.dp))
            Text(
              if (audioState.isPlaying) (if (isArabic) "إيقاف" else "Pause")
              else (if (isArabic) "تشغيل" else "Play")
            )
          }
        }
      }
    }

    if (onOpenFullAudioPerfSettings != null) {
      Spacer(Modifier.height(10.dp))
      OutlinedButton(
        onClick = onOpenFullAudioPerfSettings,
        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("acc_open_perf_settings_btn"),
      ) {
        Icon(Icons.Default.Tune, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text(
          if (isArabic) "إعدادات الصوت المتقدمة ونظام FPS" else "Advanced Audio & FPS Settings",
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
  }
}
