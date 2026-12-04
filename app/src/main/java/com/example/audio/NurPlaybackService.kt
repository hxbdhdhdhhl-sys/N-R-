package com.example.audio

import android.app.PendingIntent
import android.content.Intent
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.example.MainActivity
import com.example.core.AudioClarityProfile
import com.example.data.local.PreferencesDataStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

class NurPlaybackService : MediaSessionService() {
  private var mediaSession: MediaSession? = null
  private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
  private val dspProcessor = NurAudioSessionDspProcessor()
  private var prefsObserverJob: Job? = null
  private var currentAudioSessionId: Int = 0
  private var currentClarityProfile: AudioClarityProfile = AudioClarityProfile.BALANCED_CLARITY

  @OptIn(UnstableApi::class)
  override fun onCreate() {
    super.onCreate()
    val audioAttributes =
      AudioAttributes.Builder()
        .setContentType(C.AUDIO_CONTENT_TYPE_SPEECH)
        .setUsage(C.USAGE_MEDIA)
        .build()

    val loadControl =
      DefaultLoadControl.Builder()
        .setBufferDurationsMs(
          /* minBufferMs = */ 15_000,
          /* maxBufferMs = */ 50_000,
          /* bufferForPlaybackMs = */ 1_200,
          /* bufferForPlaybackAfterRebufferMs = */ 2_500,
        )
        .setPrioritizeTimeOverSizeThresholds(true)
        .build()

    val httpDataSourceFactory =
      DefaultHttpDataSource.Factory()
        .setUserAgent("NurIslamicApp/2.1.0 (Android)")
        .setConnectTimeoutMs(15_000)
        .setReadTimeoutMs(25_000)
        .setAllowCrossProtocolRedirects(true)
    val dataSourceFactory = DefaultDataSource.Factory(this, httpDataSourceFactory)

    val player =
      ExoPlayer.Builder(this)
        .setLoadControl(loadControl)
        .setMediaSourceFactory(DefaultMediaSourceFactory(dataSourceFactory))
        .setAudioAttributes(audioAttributes, true)
        .setHandleAudioBecomingNoisy(true)
        .build()
        .apply {
          repeatMode = Player.REPEAT_MODE_OFF
          addListener(
            object : Player.Listener {
              override fun onAudioSessionIdChanged(audioSessionId: Int) {
                currentAudioSessionId = audioSessionId
                dspProcessor.attachAndConfigure(audioSessionId, currentClarityProfile)
              }
            }
          )
          currentAudioSessionId = audioSessionId
          if (currentAudioSessionId > 0) {
            dspProcessor.attachAndConfigure(currentAudioSessionId, currentClarityProfile)
          }
        }

    val prefsStore = PreferencesDataStore(applicationContext)
    prefsObserverJob =
      serviceScope.launch {
        prefsStore.preferencesFlow
          .map { prefs ->
            Triple(
              AudioSafetyBounds.effectivePlayerVolume(prefs.quranVolume, prefs.isAudioMuted),
              AudioClarityProfile.fromId(prefs.audioClarityProfile),
              prefs.preferredPlaybackSpeed,
            )
          }
          .distinctUntilChanged()
          .collect { (vol, clarity, speed) ->
            player.volume = vol
            val (safeSpeed, safePitch) = AudioSafetyBounds.pitchPreservedSpeed(speed)
            player.playbackParameters = PlaybackParameters(safeSpeed, safePitch)
            if (clarity != currentClarityProfile) {
              currentClarityProfile = clarity
              if (currentAudioSessionId > 0) {
                dspProcessor.attachAndConfigure(currentAudioSessionId, clarity)
              } else {
                dspProcessor.applyProfile(clarity)
              }
            }
          }
      }

    val sessionActivity =
      PendingIntent.getActivity(
        this,
        0,
        Intent(this, MainActivity::class.java),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )

    mediaSession =
      MediaSession.Builder(this, player).setSessionActivity(sessionActivity).build()
  }

  override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? {
    return mediaSession
  }

  override fun onTaskRemoved(rootIntent: Intent?) {
    val player = mediaSession?.player
    if (player == null || !player.playWhenReady || player.mediaItemCount == 0) {
      stopSelf()
    }
  }

  override fun onDestroy() {
    prefsObserverJob?.cancel()
    dspProcessor.release()
    mediaSession?.run {
      player.release()
      release()
      mediaSession = null
    }
    serviceScope.cancel()
    super.onDestroy()
  }
}
