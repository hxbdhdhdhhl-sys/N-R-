package com.example.audio

import android.content.Context
import android.media.AudioAttributes as AndroidAudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer
import com.example.core.AudioClarityProfile
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Pure safety math for Quran audio volume, DSP headroom, and pitch-safe speed control.
 * Ensures audio clarity never causes digital clipping or exceeds Android device limits.
 */
object AudioSafetyBounds {
  const val MAX_SAFE_LOUDNESS_GAIN_MB = 600

  fun clampVolume(volume: Float): Float = volume.coerceIn(0f, 1f)

  fun effectivePlayerVolume(quranVolume: Float, isMuted: Boolean): Float =
    if (isMuted) 0f else clampVolume(quranVolume)

  fun effectiveEffectsVolume(effectsVolume: Float, isMuted: Boolean): Float =
    if (isMuted) 0f else clampVolume(effectsVolume)

  fun clampLoudnessGainMb(requestedMb: Int): Int =
    requestedMb.coerceIn(0, MAX_SAFE_LOUDNESS_GAIN_MB)

  fun pitchPreservedSpeed(speed: Float): Pair<Float, Float> =
    speed.coerceIn(0.5f, 2.0f) to 1.0f

  fun computeEqBandLevelMb(
    profile: AudioClarityProfile,
    centerFreqHz: Int,
    minLevelMb: Short,
    maxLevelMb: Short,
  ): Short {
    val targetMb =
      when (profile) {
        AudioClarityProfile.STUDIO_RAW -> 0
        AudioClarityProfile.BALANCED_CLARITY ->
          when {
            centerFreqHz <= 120 -> -120
            centerFreqHz <= 400 -> 40
            centerFreqHz <= 2_500 -> 210
            centerFreqHz <= 6_000 -> 160
            else -> 110
          }
        AudioClarityProfile.MOSQUE_WARM ->
          when {
            centerFreqHz <= 200 -> 170
            centerFreqHz <= 600 -> 110
            centerFreqHz <= 2_500 -> 180
            centerFreqHz <= 6_000 -> 90
            else -> 50
          }
      }
    val safeMin = minLevelMb.toInt()
    val safeMax = maxLevelMb.toInt()
    return targetMb.coerceIn(safeMin, safeMax).toShort()
  }
}

/**
 * Attaches Android LoudnessEnhancer and Equalizer safely to ExoPlayer's AudioSessionId.
 * Fails gracefully if hardware OEM ROM restricts AudioEffect attachment.
 */
class NurAudioSessionDspProcessor {
  private var currentSessionId: Int = 0
  private var loudnessEnhancer: LoudnessEnhancer? = null
  private var equalizer: Equalizer? = null
  private var activeProfile: AudioClarityProfile = AudioClarityProfile.BALANCED_CLARITY

  fun attachAndConfigure(audioSessionId: Int, profile: AudioClarityProfile) {
    activeProfile = profile
    if (audioSessionId <= 0) return

    if (audioSessionId != currentSessionId) {
      release()
      currentSessionId = audioSessionId
      runCatching {
        loudnessEnhancer = LoudnessEnhancer(audioSessionId)
      }
      runCatching {
        equalizer = Equalizer(0, audioSessionId)
      }
    }

    applyProfile(profile)
  }

  fun applyProfile(profile: AudioClarityProfile) {
    activeProfile = profile
    val raw = profile == AudioClarityProfile.STUDIO_RAW

    runCatching {
      loudnessEnhancer?.let { enhancer ->
        if (raw) {
          enhancer.setTargetGain(0)
          enhancer.enabled = false
        } else {
          enhancer.setTargetGain(AudioSafetyBounds.clampLoudnessGainMb(profile.maxLoudnessGainMb))
          enhancer.enabled = true
        }
      }
    }

    runCatching {
      equalizer?.let { eq ->
        if (raw) {
          eq.enabled = false
        } else {
          val range = eq.bandLevelRange
          val minMb = range.getOrElse(0) { (-1500).toShort() }
          val maxMb = range.getOrElse(1) { 1500.toShort() }
          val bands = eq.numberOfBands.toInt()
          for (band in 0 until bands) {
            val centerHz = eq.getCenterFreq(band.toShort()) / 1000
            val level = AudioSafetyBounds.computeEqBandLevelMb(profile, centerHz, minMb, maxMb)
            eq.setBandLevel(band.toShort(), level)
          }
          eq.enabled = true
        }
      }
    }
  }

  fun release() {
    runCatching { loudnessEnhancer?.release() }
    runCatching { equalizer?.release() }
    loudnessEnhancer = null
    equalizer = null
    currentSessionId = 0
  }
}

/**
 * Synthesizes gentle tactile UI chimes using Android AudioTrack without blocking the UI thread.
 * Controlled strictly by independent Effects Volume and global Mute state.
 */
class NurSoundEffectsPlayer(context: Context) {
  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

  fun playSoftClick(effectsVolume: Float, isMuted: Boolean) {
    playSynthesizedTone(freqHz = 660.0, durationMs = 45, volume = AudioSafetyBounds.effectiveEffectsVolume(effectsVolume, isMuted))
  }

  fun playCompletionChime(effectsVolume: Float, isMuted: Boolean) {
    playSynthesizedTone(freqHz = 528.0, durationMs = 130, volume = AudioSafetyBounds.effectiveEffectsVolume(effectsVolume, isMuted))
  }

  private fun playSynthesizedTone(freqHz: Double, durationMs: Int, volume: Float) {
    if (volume <= 0.01f) return
    scope.launch {
      runCatching {
        val sampleRate = 22_050
        val count = (sampleRate * durationMs) / 1000
        if (count <= 0) return@runCatching
        val pcm = ShortArray(count)
        for (i in 0 until count) {
          val t = i.toDouble() / sampleRate.toDouble()
          val env = exp(-t * 18.0) * (1.0 - exp(-t * 240.0))
          val wave = 0.72 * sin(2.0 * PI * freqHz * t) + 0.28 * sin(2.0 * PI * (freqHz * 2.0) * t)
          pcm[i] = (wave * env * Short.MAX_VALUE * 0.45).roundToInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        val attrs =
          AndroidAudioAttributes.Builder()
            .setUsage(AndroidAudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
            .setContentType(AndroidAudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        val format =
          AudioFormat.Builder()
            .setSampleRate(sampleRate)
            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
            .build()
        val track =
          AudioTrack.Builder()
            .setAudioAttributes(attrs)
            .setAudioFormat(format)
            .setBufferSizeInBytes(pcm.size * 2)
            .setTransferMode(AudioTrack.MODE_STATIC)
            .build()
        track.setVolume(volume.coerceIn(0f, 1f))
        track.write(pcm, 0, pcm.size)
        track.play()
        kotlinx.coroutines.delay(durationMs.toLong() + 40L)
        track.stop()
        track.release()
      }
    }
  }
}
