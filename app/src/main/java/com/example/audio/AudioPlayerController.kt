package com.example.audio

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import android.os.Bundle
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.example.data.model.AyahItem
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

import androidx.media3.common.PlaybackParameters
import com.example.core.AudioClarityProfile
import com.example.core.AudioQualityTier

data class AudioPlaybackState(
  val isPlaying: Boolean = false,
  val isBuffering: Boolean = false,
  val hasActiveMedia: Boolean = false,
  val surahNumber: Int = 1,
  val surahName: String = "",
  val ayahNumber: Int = 1,
  val totalAyahsInQueue: Int = 0,
  val reciterId: String = "ar.alafasy",
  val reciterName: String = "مشاري العفاسي",
  val positionMs: Long = 0L,
  val durationMs: Long = 0L,
  val bufferedPercent: Int = 0,
  val playbackSpeed: Float = 1.0f,
  val quranVolume: Float = 0.90f,
  val effectsVolume: Float = 0.65f,
  val isMuted: Boolean = false,
  val audioQualityTier: AudioQualityTier = AudioQualityTier.HIGH,
  val audioClarityProfile: AudioClarityProfile = AudioClarityProfile.BALANCED_CLARITY,
  val activeBitrateLabel: String = "192 / 128 kbps",
  val repeatCountPerAyah: Int = 1, // 1, 2, 3, 5, or 0 for infinite
  val currentRepeatIteration: Int = 1,
  val hifzStartAyah: Int? = null,
  val hifzEndAyah: Int? = null,
  val isOfflinePlayback: Boolean = false,
  val sleepTimerMinutesLeft: Int = 0,
  val errorMessage: String? = null,
)

sealed interface HifzTransitionAction {
  data class RepeatCurrentAyah(val ayahIndex: Int, val nextIteration: Int) : HifzTransitionAction
  data class LoopToHifzStart(val startIndex: Int) : HifzTransitionAction
  data class AdvanceToAyah(val ayahNumber: Int) : HifzTransitionAction
  data object StopPlayback : HifzTransitionAction
}

object HifzRepeatEngine {
  /**
   * Resolves what happens when ExoPlayer auto-advances from `previousAyah` to `newAyah`.
   */
  fun onAutoItemTransition(
    state: AudioPlaybackState,
    previousAyah: Int,
    newAyah: Int,
    itemCount: Int,
  ): HifzTransitionAction {
    val repeatTarget = state.repeatCountPerAyah
    val shouldRepeatCurrent =
      when {
        repeatTarget == 0 && (state.hifzStartAyah == null || state.hifzEndAyah == null) -> true
        repeatTarget > 1 && state.currentRepeatIteration < repeatTarget -> true
        else -> false
      }
    if (shouldRepeatCurrent && itemCount > 0) {
      val prevIndex = (previousAyah - 1).coerceIn(0, itemCount - 1)
      val nextIter = state.currentRepeatIteration + 1
      return HifzTransitionAction.RepeatCurrentAyah(prevIndex, nextIter)
    }

    val start = state.hifzStartAyah
    val end = state.hifzEndAyah
    if (start != null && end != null && newAyah > end && itemCount > 0) {
      val startIndex = (start - 1).coerceIn(0, itemCount - 1)
      return HifzTransitionAction.LoopToHifzStart(startIndex)
    }

    return HifzTransitionAction.AdvanceToAyah(newAyah)
  }

  /**
   * Resolves what happens when the player reaches the end of the queue (STATE_ENDED).
   */
  fun onQueueEnded(
    state: AudioPlaybackState,
    itemCount: Int,
  ): HifzTransitionAction {
    if (itemCount <= 0) return HifzTransitionAction.StopPlayback
    val repeatTarget = state.repeatCountPerAyah
    val shouldRepeatLast =
      when {
        repeatTarget == 0 && (state.hifzStartAyah == null || state.hifzEndAyah == null) -> true
        repeatTarget > 1 && state.currentRepeatIteration < repeatTarget -> true
        else -> false
      }
    if (shouldRepeatLast) {
      val currentIndex =
        if (itemCount == 1) 0 else (state.ayahNumber - 1).coerceIn(0, itemCount - 1)
      return HifzTransitionAction.RepeatCurrentAyah(currentIndex, state.currentRepeatIteration + 1)
    }

    val start = state.hifzStartAyah
    val end = state.hifzEndAyah
    if (start != null && end != null) {
      val startIndex = (start - 1).coerceIn(0, itemCount - 1)
      return HifzTransitionAction.LoopToHifzStart(startIndex)
    }
    return HifzTransitionAction.StopPlayback
  }
}

class AudioPlayerController(context: Context) {
  private val appContext = context.applicationContext
  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
  private var controller: MediaController? = null
  private var progressJob: Job? = null
  private var sleepJob: Job? = null
  private var internalSeekInProgress = false

  private val fallbackStreamUrls = mutableListOf<String>()
  private var activeFullSurahMeta: FullSurahMeta? = null
  private var streamFallbackExhaustedCallback: (() -> Unit)? = null
  private var fallbackInvokedForCurrentRequest = false

  private val _state = MutableStateFlow(AudioPlaybackState())
  val state: StateFlow<AudioPlaybackState> = _state.asStateFlow()

  private data class FullSurahMeta(
    val surahNumber: Int,
    val surahName: String,
    val reciterId: String,
    val reciterName: String,
  )

  private sealed interface PendingPlayback {
    data class AyahQueue(
      val ayahs: List<AyahItem>,
      val startIndex: Int,
      val surahNumber: Int,
      val surahName: String,
      val reciterId: String,
      val reciterName: String,
    ) : PendingPlayback

    data class FullSurah(
      val surahNumber: Int,
      val surahName: String,
      val reciterId: String,
      val reciterName: String,
      val localFilePath: String?,
      val remoteStreamUrls: List<String>,
      val onAllStreamUrlsFailed: (() -> Unit)?,
    ) : PendingPlayback
  }

  private var pendingPlayback: PendingPlayback? = null

  init {
    connectController()
  }

  private var activeTickerIntervalMs: Long = 280L

  private fun connectController() {
    val token =
      SessionToken(appContext, ComponentName(appContext, NurPlaybackService::class.java))
    val future = MediaController.Builder(appContext, token).buildAsync()
    future.addListener(
      {
        try {
          val mc = future.get()
          mc.repeatMode = Player.REPEAT_MODE_OFF
          val st = _state.value
          mc.volume = AudioSafetyBounds.effectivePlayerVolume(st.quranVolume, st.isMuted)
          val (safeSpd, safePitch) = AudioSafetyBounds.pitchPreservedSpeed(st.playbackSpeed)
          mc.playbackParameters = PlaybackParameters(safeSpd, safePitch)
          controller = mc
          attachPlayerListener(mc)
          startProgressTicker()
          val queued = pendingPlayback
          if (queued != null) {
            pendingPlayback = null
            when (queued) {
              is PendingPlayback.AyahQueue ->
                executeAyahQueue(
                  mc = mc,
                  ayahs = queued.ayahs,
                  startIndex = queued.startIndex,
                  surahNumber = queued.surahNumber,
                  surahName = queued.surahName,
                  reciterId = queued.reciterId,
                  reciterName = queued.reciterName,
                )
              is PendingPlayback.FullSurah ->
                executeFullSurah(
                  mc = mc,
                  surahNumber = queued.surahNumber,
                  surahName = queued.surahName,
                  reciterId = queued.reciterId,
                  reciterName = queued.reciterName,
                  localFilePath = queued.localFilePath,
                  remoteStreamUrls = queued.remoteStreamUrls,
                  onAllStreamUrlsFailed = queued.onAllStreamUrlsFailed,
                )
            }
          }
        } catch (e: Exception) {
          _state.update {
            it.copy(
              isBuffering = false,
              isPlaying = false,
              errorMessage = e.localizedMessage ?: "Audio service connection failed",
            )
          }
        }
      },
      ContextCompat.getMainExecutor(appContext),
    )
  }

  private fun attachPlayerListener(mc: MediaController) {
    mc.addListener(
      object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
          _state.update { it.copy(isPlaying = isPlaying) }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
          val isBuffering = playbackState == Player.STATE_BUFFERING
          _state.update {
            it.copy(
              isBuffering = isBuffering,
              durationMs = mc.duration.coerceAtLeast(0L),
            )
          }
          if (playbackState == Player.STATE_ENDED) {
            when (val decision = HifzRepeatEngine.onQueueEnded(_state.value, mc.mediaItemCount)) {
              is HifzTransitionAction.RepeatCurrentAyah -> {
                _state.update { it.copy(currentRepeatIteration = decision.nextIteration) }
                internalSeekInProgress = decision.ayahIndex != mc.currentMediaItemIndex
                mc.seekTo(decision.ayahIndex, 0L)
                mc.play()
              }
              is HifzTransitionAction.LoopToHifzStart -> {
                _state.update {
                  it.copy(
                    ayahNumber = decision.startIndex + 1,
                    currentRepeatIteration = 1,
                  )
                }
                internalSeekInProgress = decision.startIndex != mc.currentMediaItemIndex
                mc.seekTo(decision.startIndex, 0L)
                mc.play()
              }
              else -> {
                _state.update { it.copy(currentRepeatIteration = 1, isPlaying = false) }
              }
            }
          }
        }

        override fun onPlayerError(error: PlaybackException) {
          internalSeekInProgress = false
          val meta = activeFullSurahMeta
          if (meta != null && fallbackStreamUrls.isNotEmpty()) {
            val nextUrl = fallbackStreamUrls.removeAt(0)
            playSingleFullSurahItem(mc, meta, Uri.parse(nextUrl), isOffline = false)
            return
          }
          val exhaustedCallback = streamFallbackExhaustedCallback
          if (exhaustedCallback != null && !fallbackInvokedForCurrentRequest) {
            fallbackInvokedForCurrentRequest = true
            streamFallbackExhaustedCallback = null
            exhaustedCallback.invoke()
            return
          }
          val errorMsg = error.localizedMessage ?: "Unable to stream recitation audio"
          com.example.core.NurCrashRecorder.recordEvent(
            category = "AUDIO",
            severity = "ERROR",
            message = "Playback failed (${activeFullSurahMeta?.reciterId ?: _state.value.reciterId}): $errorMsg",
            stackTrace = error.stackTraceToString(),
          )
          _state.update {
            it.copy(
              isPlaying = false,
              isBuffering = false,
              errorMessage = errorMsg,
            )
          }
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
          val newAyah = mediaItem?.mediaMetadata?.extras?.getInt("ayahNumber") ?: 1
          if (internalSeekInProgress) {
            internalSeekInProgress = false
            _state.update {
              it.copy(
                ayahNumber = newAyah,
                durationMs = mc.duration.coerceAtLeast(0L),
                positionMs = 0L,
              )
            }
            return
          }

          if (reason != Player.MEDIA_ITEM_TRANSITION_REASON_AUTO) {
            _state.update {
              it.copy(
                ayahNumber = newAyah,
                currentRepeatIteration = 1,
                durationMs = mc.duration.coerceAtLeast(0L),
                positionMs = 0L,
              )
            }
            return
          }

          val prevAyah = _state.value.ayahNumber
          when (
            val decision =
              HifzRepeatEngine.onAutoItemTransition(
                state = _state.value,
                previousAyah = prevAyah,
                newAyah = newAyah,
                itemCount = mc.mediaItemCount,
              )
          ) {
            is HifzTransitionAction.RepeatCurrentAyah -> {
              _state.update { it.copy(currentRepeatIteration = decision.nextIteration) }
              internalSeekInProgress = decision.ayahIndex != mc.currentMediaItemIndex
              mc.seekTo(decision.ayahIndex, 0L)
            }
            is HifzTransitionAction.LoopToHifzStart -> {
              _state.update {
                it.copy(
                  ayahNumber = decision.startIndex + 1,
                  currentRepeatIteration = 1,
                )
              }
              internalSeekInProgress = decision.startIndex != mc.currentMediaItemIndex
              mc.seekTo(decision.startIndex, 0L)
            }
            is HifzTransitionAction.AdvanceToAyah -> {
              _state.update {
                it.copy(
                  ayahNumber = decision.ayahNumber,
                  currentRepeatIteration = 1,
                  durationMs = mc.duration.coerceAtLeast(0L),
                  positionMs = 0L,
                )
              }
            }
            HifzTransitionAction.StopPlayback -> Unit
          }
        }
      }
    )
  }

  private fun startProgressTicker() {
    progressJob?.cancel()
    progressJob =
      scope.launch {
        while (true) {
          val mc = controller
          if (mc != null && mc.mediaItemCount > 0) {
            _state.update {
              it.copy(
                positionMs = mc.currentPosition.coerceAtLeast(0L),
                durationMs = mc.duration.coerceAtLeast(0L),
                bufferedPercent = mc.bufferedPercentage.coerceIn(0, 100),
                isPlaying = mc.isPlaying,
              )
            }
          }
          delay(activeTickerIntervalMs.coerceIn(120L, 650L))
        }
      }
  }

  fun updateTickerInterval(intervalMs: Long) {
    activeTickerIntervalMs = intervalMs.coerceIn(120L, 650L)
  }

  fun syncAudioSettings(
    quranVolume: Float,
    effectsVolume: Float,
    isMuted: Boolean,
    qualityTier: AudioQualityTier,
    clarityProfile: AudioClarityProfile,
    speed: Float,
  ) {
    val clampedQuran = AudioSafetyBounds.clampVolume(quranVolume)
    val clampedFx = AudioSafetyBounds.clampVolume(effectsVolume)
    val (safeSpeed, safePitch) = AudioSafetyBounds.pitchPreservedSpeed(speed)
    controller?.let { mc ->
      mc.volume = AudioSafetyBounds.effectivePlayerVolume(clampedQuran, isMuted)
      mc.playbackParameters = PlaybackParameters(safeSpeed, safePitch)
    }
    _state.update {
      it.copy(
        quranVolume = clampedQuran,
        effectsVolume = clampedFx,
        isMuted = isMuted,
        audioQualityTier = qualityTier,
        audioClarityProfile = clarityProfile,
        playbackSpeed = safeSpeed,
        activeBitrateLabel =
          if (it.isOfflinePlayback) "Offline MP3"
          else "${qualityTier.preferredBitrates.first()} kbps",
      )
    }
  }

  fun clearError() {
    _state.update { it.copy(errorMessage = null) }
  }

  fun markBuffering(
    surahNumber: Int,
    surahName: String,
    reciterId: String,
    reciterName: String,
  ) {
    pendingPlayback = null
    fallbackStreamUrls.clear()
    activeFullSurahMeta = null
    streamFallbackExhaustedCallback = null
    fallbackInvokedForCurrentRequest = false
    internalSeekInProgress = false
    _state.update {
      it.copy(
        hasActiveMedia = true,
        isBuffering = true,
        isPlaying = false,
        surahNumber = surahNumber,
        surahName = surahName,
        ayahNumber = 1,
        totalAyahsInQueue = 0,
        reciterId = reciterId,
        reciterName = reciterName,
        positionMs = 0L,
        durationMs = 0L,
        isOfflinePlayback = false,
        currentRepeatIteration = 1,
        errorMessage = null,
      )
    }
  }

  fun playAyahQueue(
    ayahs: List<AyahItem>,
    startIndex: Int,
    surahNumber: Int,
    surahName: String,
    reciterId: String,
    reciterName: String,
  ) {
    if (ayahs.isEmpty()) return
    fallbackStreamUrls.clear()
    activeFullSurahMeta = null
    streamFallbackExhaustedCallback = null
    fallbackInvokedForCurrentRequest = false

    val clampedIndex = startIndex.coerceIn(0, ayahs.lastIndex)
    val mc = controller
    if (mc == null) {
      pendingPlayback =
        PendingPlayback.AyahQueue(ayahs, clampedIndex, surahNumber, surahName, reciterId, reciterName)
      _state.update {
        it.copy(
          hasActiveMedia = true,
          isBuffering = true,
          isPlaying = false,
          surahNumber = surahNumber,
          surahName = surahName,
          ayahNumber = ayahs[clampedIndex].numberInSurah,
          totalAyahsInQueue = ayahs.size,
          reciterId = reciterId,
          reciterName = reciterName,
          positionMs = 0L,
          durationMs = 0L,
          isOfflinePlayback = false,
          currentRepeatIteration = 1,
          errorMessage = null,
        )
      }
      return
    }
    executeAyahQueue(mc, ayahs, clampedIndex, surahNumber, surahName, reciterId, reciterName)
  }

  private fun executeAyahQueue(
    mc: MediaController,
    ayahs: List<AyahItem>,
    startIndex: Int,
    surahNumber: Int,
    surahName: String,
    reciterId: String,
    reciterName: String,
  ) {
    val mediaItems =
      ayahs.map { ayah ->
        val extras = Bundle().apply { putInt("ayahNumber", ayah.numberInSurah) }
        val meta =
          MediaMetadata.Builder()
            .setTitle("$surahName • ${ayah.numberInSurah}")
            .setArtist(reciterName)
            .setDisplayTitle("$surahName (${ayah.numberInSurah})")
            .setExtras(extras)
            .build()
        MediaItem.Builder().setUri(Uri.parse(ayah.audioUrl)).setMediaMetadata(meta).build()
      }
    val clampedIndex = startIndex.coerceIn(0, mediaItems.lastIndex)
    internalSeekInProgress = false
    mc.repeatMode = Player.REPEAT_MODE_OFF
    val st = _state.value
    mc.volume = AudioSafetyBounds.effectivePlayerVolume(st.quranVolume, st.isMuted)
    val (safeSpeed, safePitch) = AudioSafetyBounds.pitchPreservedSpeed(st.playbackSpeed)
    mc.setMediaItems(mediaItems, clampedIndex, 0L)
    mc.prepare()
    mc.playbackParameters = PlaybackParameters(safeSpeed, safePitch)
    mc.play()

    val detectedBitrate = extractBitrateLabel(ayahs[clampedIndex].audioUrl, st.audioQualityTier)
    _state.update {
      it.copy(
        hasActiveMedia = true,
        isPlaying = true,
        isBuffering = true,
        surahNumber = surahNumber,
        surahName = surahName,
        ayahNumber = ayahs[clampedIndex].numberInSurah,
        totalAyahsInQueue = ayahs.size,
        reciterId = reciterId,
        reciterName = reciterName,
        positionMs = 0L,
        durationMs = 0L,
        isOfflinePlayback = false,
        activeBitrateLabel = detectedBitrate,
        currentRepeatIteration = 1,
        errorMessage = null,
      )
    }
  }

  fun playFullSurah(
    surahNumber: Int,
    surahName: String,
    reciterId: String,
    reciterName: String,
    localFilePath: String?,
    remoteStreamUrls: List<String>,
    onAllStreamUrlsFailed: (() -> Unit)? = null,
  ) {
    val isOffline = localFilePath != null && File(localFilePath).exists()
    val mc = controller
    if (mc == null) {
      pendingPlayback =
        PendingPlayback.FullSurah(
          surahNumber = surahNumber,
          surahName = surahName,
          reciterId = reciterId,
          reciterName = reciterName,
          localFilePath = localFilePath,
          remoteStreamUrls = remoteStreamUrls,
          onAllStreamUrlsFailed = onAllStreamUrlsFailed,
        )
      _state.update {
        it.copy(
          hasActiveMedia = true,
          isBuffering = true,
          isPlaying = false,
          surahNumber = surahNumber,
          surahName = surahName,
          ayahNumber = 1,
          totalAyahsInQueue = 1,
          reciterId = reciterId,
          reciterName = reciterName,
          positionMs = 0L,
          durationMs = 0L,
          isOfflinePlayback = isOffline,
          currentRepeatIteration = 1,
          hifzStartAyah = null,
          hifzEndAyah = null,
          errorMessage = null,
        )
      }
      return
    }
    executeFullSurah(
      mc = mc,
      surahNumber = surahNumber,
      surahName = surahName,
      reciterId = reciterId,
      reciterName = reciterName,
      localFilePath = localFilePath,
      remoteStreamUrls = remoteStreamUrls,
      onAllStreamUrlsFailed = onAllStreamUrlsFailed,
    )
  }

  private fun executeFullSurah(
    mc: MediaController,
    surahNumber: Int,
    surahName: String,
    reciterId: String,
    reciterName: String,
    localFilePath: String?,
    remoteStreamUrls: List<String>,
    onAllStreamUrlsFailed: (() -> Unit)?,
  ) {
    val offlineFile = localFilePath?.let { File(it) }?.takeIf { it.exists() }
    val meta = FullSurahMeta(surahNumber, surahName, reciterId, reciterName)
    fallbackStreamUrls.clear()
    fallbackInvokedForCurrentRequest = false

    if (offlineFile != null) {
      activeFullSurahMeta = null
      streamFallbackExhaustedCallback = null
      playSingleFullSurahItem(mc, meta, Uri.fromFile(offlineFile), isOffline = true)
      return
    }

    val cleanUrls = remoteStreamUrls.filter { it.isNotBlank() }
    if (cleanUrls.isEmpty()) {
      streamFallbackExhaustedCallback = null
      onAllStreamUrlsFailed?.invoke()
      return
    }

    activeFullSurahMeta = meta
    streamFallbackExhaustedCallback = onAllStreamUrlsFailed
    fallbackStreamUrls.addAll(cleanUrls.drop(1))
    playSingleFullSurahItem(mc, meta, Uri.parse(cleanUrls.first()), isOffline = false)
  }

  private fun playSingleFullSurahItem(
    mc: MediaController,
    meta: FullSurahMeta,
    uri: Uri,
    isOffline: Boolean,
  ) {
    val extras = Bundle().apply { putInt("ayahNumber", 1) }
    val mediaMeta =
      MediaMetadata.Builder()
        .setTitle(meta.surahName)
        .setArtist(meta.reciterName)
        .setExtras(extras)
        .build()
    val item = MediaItem.Builder().setUri(uri).setMediaMetadata(mediaMeta).build()
    internalSeekInProgress = false
    mc.repeatMode = Player.REPEAT_MODE_OFF
    val st = _state.value
    mc.volume = AudioSafetyBounds.effectivePlayerVolume(st.quranVolume, st.isMuted)
    val (safeSpeed, safePitch) = AudioSafetyBounds.pitchPreservedSpeed(st.playbackSpeed)
    mc.setMediaItem(item)
    mc.prepare()
    mc.playbackParameters = PlaybackParameters(safeSpeed, safePitch)
    mc.play()

    val detectedBitrate = if (isOffline) "Offline MP3" else extractBitrateLabel(uri.toString(), st.audioQualityTier)
    _state.update {
      it.copy(
        hasActiveMedia = true,
        isPlaying = true,
        isBuffering = !isOffline,
        surahNumber = meta.surahNumber,
        surahName = meta.surahName,
        ayahNumber = 1,
        totalAyahsInQueue = 1,
        reciterId = meta.reciterId,
        reciterName = meta.reciterName,
        positionMs = 0L,
        durationMs = 0L,
        isOfflinePlayback = isOffline,
        activeBitrateLabel = detectedBitrate,
        currentRepeatIteration = 1,
        hifzStartAyah = null,
        hifzEndAyah = null,
        errorMessage = null,
      )
    }
  }

  private fun extractBitrateLabel(url: String, tier: AudioQualityTier): String {
    val br = Regex("/(192|128|64|48)/").find(url)?.groupValues?.getOrNull(1)
    return if (br != null) "$br kbps" else "${tier.preferredBitrates.first()} kbps"
  }

  fun togglePlayPause() {
    val mc = controller ?: return
    _state.update { it.copy(errorMessage = null) }
    if (mc.playerError != null || (mc.playbackState == Player.STATE_IDLE && mc.mediaItemCount > 0)) {
      _state.update { it.copy(isBuffering = true) }
      mc.prepare()
      mc.play()
      return
    }
    if (mc.playbackState == Player.STATE_ENDED) {
      internalSeekInProgress = mc.currentMediaItemIndex != 0
      _state.update { it.copy(currentRepeatIteration = 1) }
      mc.seekTo(0, 0L)
      mc.play()
      return
    }
    if (mc.isPlaying) mc.pause() else mc.play()
  }

  fun seekTo(positionMs: Long) {
    controller?.seekTo(positionMs.coerceAtLeast(0L))
  }

  fun skipNext() {
    val mc = controller ?: return
    if (mc.hasNextMediaItem()) mc.seekToNextMediaItem()
  }

  fun skipPrevious() {
    val mc = controller ?: return
    if (mc.hasPreviousMediaItem()) mc.seekToPreviousMediaItem()
  }

  fun setPlaybackSpeed(speed: Float) {
    val (safeSpeed, safePitch) = AudioSafetyBounds.pitchPreservedSpeed(speed)
    controller?.playbackParameters = PlaybackParameters(safeSpeed, safePitch)
    _state.update { it.copy(playbackSpeed = safeSpeed) }
  }

  fun setRepeatCount(count: Int) {
    controller?.repeatMode = Player.REPEAT_MODE_OFF
    _state.update { it.copy(repeatCountPerAyah = count, currentRepeatIteration = 1) }
  }

  fun setHifzLoopRange(startAyah: Int?, endAyah: Int?) {
    _state.update {
      it.copy(
        hifzStartAyah = startAyah,
        hifzEndAyah = endAyah,
        currentRepeatIteration = 1,
      )
    }
    val mc = controller ?: return
    if (startAyah != null && mc.mediaItemCount >= startAyah) {
      val targetIndex = (startAyah - 1).coerceAtLeast(0)
      internalSeekInProgress = targetIndex != mc.currentMediaItemIndex
      mc.seekTo(targetIndex, 0L)
      mc.play()
    }
  }

  fun startSleepTimer(minutes: Int) {
    sleepJob?.cancel()
    if (minutes <= 0) {
      _state.update { it.copy(sleepTimerMinutesLeft = 0) }
      return
    }
    _state.update { it.copy(sleepTimerMinutesLeft = minutes) }
    sleepJob =
      scope.launch {
        var remaining = minutes
        while (remaining > 0) {
          delay(60_000L)
          remaining -= 1
          _state.update { it.copy(sleepTimerMinutesLeft = remaining) }
        }
        controller?.pause()
      }
  }

  fun stopPlayback() {
    pendingPlayback = null
    fallbackStreamUrls.clear()
    activeFullSurahMeta = null
    streamFallbackExhaustedCallback = null
    fallbackInvokedForCurrentRequest = false
    internalSeekInProgress = false
    controller?.stop()
    controller?.clearMediaItems()
    sleepJob?.cancel()
    val preserved = _state.value
    _state.update {
      AudioPlaybackState(
        quranVolume = preserved.quranVolume,
        effectsVolume = preserved.effectsVolume,
        isMuted = preserved.isMuted,
        audioQualityTier = preserved.audioQualityTier,
        audioClarityProfile = preserved.audioClarityProfile,
        playbackSpeed = preserved.playbackSpeed,
      )
    }
  }
}
