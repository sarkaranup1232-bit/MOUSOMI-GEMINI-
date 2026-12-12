package com.example.core.automation

import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.net.Uri
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.example.core.device.TorchController
import com.example.domain.memory.MusicPlaybackIntegration
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.PI
import kotlin.math.sin
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable

data class PhoneFinderState(
  val isActive: Boolean = false,
  val pulseTick: Int = 0,
  val elapsedSeconds: Int = 0,
  val torchBlinkActive: Boolean = false,
  val vibrationActive: Boolean = false,
  val escalatingLevel: Int = 1,
  val spokenGuidance: String = "I am right here! Follow the loud siren, vibration, and flashing beacon to locate your phone.",
  val startedAtMs: Long = 0L,
)

/**
 * Upgraded high-visibility audible, haptic & visual Phone Finder engine:
 * - Escalating multi-harmonic dual-siren / melodic locator chime on USAGE_ALARM
 * - Safely boosts alarm volume floor during alert and restores original level on stop
 * - Synchronized haptic vibration pulses via Android Vibrator / VibratorManager
 * - Camera flashlight strobe via [TorchController] when hardware is available
 * - Periodic spoken guidance callback so Mousomi calls out in Bengali/English every few pulses
 */
@Singleton
class PhoneFinderController @Inject constructor(
  @ApplicationContext private val context: Context,
  private val torchController: TorchController,
) {
  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
  private val _state = MutableStateFlow(PhoneFinderState())
  val state: StateFlow<PhoneFinderState> = _state.asStateFlow()

  private var finderJob: Job? = null
  @Volatile private var activeTrack: AudioTrack? = null
  @Volatile private var previousAlarmVolume: Int? = null

  fun startFinding(
    customMessage: String? = null,
    onPeriodicSpokenPrompt: ((Int) -> Unit)? = null,
  ) {
    if (_state.value.isActive) return
    val guidance =
      customMessage?.takeIf { it.isNotBlank() }
        ?: "I am right here! Follow my voice, escalating chime, vibration, and flashing screen beacon."
    val startedAt = System.currentTimeMillis()
    boostAlarmVolumeSafely()
    _state.value =
      PhoneFinderState(
        isActive = true,
        pulseTick = 0,
        elapsedSeconds = 0,
        torchBlinkActive = false,
        vibrationActive = true,
        escalatingLevel = 1,
        spokenGuidance = guidance,
        startedAtMs = startedAt,
      )
    finderJob?.cancel()
    finderJob =
      scope.launch {
        var tick = 0
        while (isActive && _state.value.isActive && tick < MAX_FINDER_PULSES) {
          tick++
          val flashOn = tick % 2 == 1
          val hardwareFlashActive =
            runCatching {
              torchController.toggleTorch(flashOn) == com.example.core.device.TorchToggleResult.HARDWARE_ON
            }.getOrDefault(false)
          val level = when {
            tick >= 9 -> 3
            tick >= 4 -> 2
            else -> 1
          }
          val elapsed = ((System.currentTimeMillis() - startedAt) / 1000L).toInt().coerceAtLeast(0)
          _state.value =
            _state.value.copy(
              pulseTick = tick,
              elapsedSeconds = elapsed,
              torchBlinkActive = hardwareFlashActive,
              vibrationActive = true,
              escalatingLevel = level,
            )
          triggerVibrationPulse(level)
          playEscalatingBeaconPulse(level)
          if (tick % 5 == 0) {
            onPeriodicSpokenPrompt?.invoke(tick)
          }
          delay(if (level >= 3) 480L else 640L)
        }
        stopFinding()
      }
  }

  fun stopFinding() {
    finderJob?.cancel()
    finderJob = null
    runCatching {
      activeTrack?.let { tr ->
        if (tr.playState == AudioTrack.PLAYSTATE_PLAYING) tr.stop()
        tr.release()
      }
    }
    activeTrack = null
    cancelVibration()
    restoreAlarmVolumeSafely()
    runCatching {
      torchController.toggleTorch(false)
    }
    if (_state.value.isActive || _state.value.torchBlinkActive || _state.value.vibrationActive) {
      _state.value = PhoneFinderState(isActive = false)
    }
  }

  private fun boostAlarmVolumeSafely() {
    runCatching {
      val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
      val current = am.getStreamVolume(AudioManager.STREAM_ALARM)
      val maxVol = am.getStreamMaxVolume(AudioManager.STREAM_ALARM).coerceAtLeast(1)
      val floorVol = (maxVol * 0.80f).toInt().coerceIn(1, maxVol)
      if (current < floorVol) {
        previousAlarmVolume = current
        am.setStreamVolume(AudioManager.STREAM_ALARM, floorVol, 0)
      }
    }
  }

  private fun restoreAlarmVolumeSafely() {
    val prev = previousAlarmVolume ?: return
    previousAlarmVolume = null
    runCatching {
      val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
      am.setStreamVolume(AudioManager.STREAM_ALARM, prev, 0)
    }
  }

  private fun resolveVibrator(): Vibrator? =
    runCatching {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
      } else {
        @Suppress("DEPRECATION")
        context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
      }
    }.getOrNull()

  private fun triggerVibrationPulse(level: Int) {
    runCatching {
      val vib = resolveVibrator() ?: return
      if (!vib.hasVibrator()) return
      val durations =
        when (level) {
          3 -> longArrayOf(0L, 260L, 90L, 260L)
          2 -> longArrayOf(0L, 220L, 110L, 200L)
          else -> longArrayOf(0L, 220L, 120L, 140L)
        }
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        val amps = intArrayOf(0, 255, 0, if (level >= 2) 255 else 200)
        vib.vibrate(VibrationEffect.createWaveform(durations, amps, -1))
      } else {
        @Suppress("DEPRECATION")
        vib.vibrate(durations, -1)
      }
    }
  }

  private fun cancelVibration() {
    runCatching { resolveVibrator()?.cancel() }
  }

  private fun playEscalatingBeaconPulse(level: Int) {
    runCatching {
      val sampleRate = 24_000
      val durationMs = if (level >= 3) 620 else 520
      val count = (sampleRate * durationMs) / 1000
      val samples = ShortArray(count)
      val gain =
        when (level) {
          3 -> 0.94
          2 -> 0.84
          else -> 0.74
        }
      val third = count / 3
      for (i in 0 until count) {
        val t = i.toDouble() / sampleRate
        val freq =
          when {
            i < third -> 880.0
            i < third * 2 -> 1174.66
            else -> if (level >= 2) 1567.98 else 1318.51
          }
        val env =
          when {
            i < 550 -> i / 550.0
            i > count - 1000 -> (count - i).coerceAtLeast(0) / 1000.0
            else -> 1.0
          }
        val wave =
          0.55 * sin(2.0 * PI * freq * t) +
            0.30 * sin(2.0 * PI * freq * 1.5 * t) +
            0.15 * sin(2.0 * PI * freq * 2.0 * t)
        samples[i] =
          (wave * env * Short.MAX_VALUE * gain)
            .toInt()
            .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
            .toShort()
      }
      val track =
        AudioTrack.Builder()
          .setAudioAttributes(
            AudioAttributes.Builder()
              .setUsage(AudioAttributes.USAGE_ALARM)
              .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
              .build()
          )
          .setAudioFormat(
            AudioFormat.Builder()
              .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
              .setSampleRate(sampleRate)
              .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
              .build()
          )
          .setBufferSizeInBytes(samples.size * 2)
          .setTransferMode(AudioTrack.MODE_STATIC)
          .build()
      activeTrack = track
      track.write(samples, 0, samples.size)
      track.play()
      Thread.sleep(durationMs.toLong() + 40L)
      runCatching {
        track.stop()
        track.release()
      }
      if (activeTrack === track) activeTrack = null
    }
  }

  companion object {
    private const val MAX_FINDER_PULSES = 36
  }
}

enum class YouTubeRepeatMode(val label: String) {
  CONTINUOUS_QUEUE("Continuous Queue"),
  REPEAT_ONE("Repeat Track"),
  REPEAT_ALL("Repeat Playlist"),
}

@Serializable
data class YouTubeTrackItem(
  val id: String = "yt_${UUID.randomUUID()}",
  val title: String,
  val artistOrMood: String = "YouTube Music",
  val query: String,
  val isFavorite: Boolean = false,
)

data class YouTubeQueueState(
  val tracks: List<YouTubeTrackItem> = defaultMoodTracks(),
  val currentIndex: Int = 0,
  val repeatMode: YouTubeRepeatMode = YouTubeRepeatMode.CONTINUOUS_QUEUE,
  val isSessionActive: Boolean = false,
  val lastLaunchedLabel: String = "",
) {
  val currentTrack: YouTubeTrackItem?
    get() = tracks.getOrNull(currentIndex)

  companion object {
    fun defaultMoodTracks(): List<YouTubeTrackItem> =
      listOf(
        YouTubeTrackItem(
          id = "yt_bengali_classics",
          title = "Arijit Singh & Bengali Acoustic Hits",
          artistOrMood = "Bengali • Favorite Mix",
          query = "Arijit Singh Bengali romantic acoustic jukebox",
        ),
        YouTubeTrackItem(
          id = "yt_lofi_focus",
          title = "Lo-Fi Beats & Deep Focus Mix",
          artistOrMood = "Focus • Extended Mix",
          query = "lofi hip hop radio beats to relax study to",
        ),
        YouTubeTrackItem(
          id = "yt_ambient_chill",
          title = "Evening Chill Instrumental Playlist",
          artistOrMood = "Chill • Continuous",
          query = "chill evening instrumental music playlist 1 hour",
        ),
      )
  }
}

/**
 * Manages extended YouTube / YouTube Music playlist sessions so users can discover & queue favorite songs,
 * cycle through long listening sessions with repeat/auto-next controls, and launch verified YouTube intents.
 */
@Singleton
class YouTubeQueueManager @Inject constructor(
  @ApplicationContext private val context: Context,
  private val musicPlaybackIntegration: MusicPlaybackIntegration,
) {
  private val _queueState = MutableStateFlow(YouTubeQueueState())
  val queueState: StateFlow<YouTubeQueueState> = _queueState.asStateFlow()

  fun seedFavorites(favoriteQueries: List<String>) {
    if (favoriteQueries.isEmpty()) return
    val existingQueries = _queueState.value.tracks.map { it.query.lowercase() }.toSet()
    val toAdd =
      favoriteQueries
        .map { it.trim() }
        .filter { it.isNotBlank() && it.lowercase() !in existingQueries }
        .map { fav ->
          YouTubeTrackItem(
            title = fav,
            artistOrMood = "Saved Favorite • YouTube",
            query = "$fav full song",
            isFavorite = true,
          )
        }
    if (toAdd.isNotEmpty()) {
      _queueState.value = _queueState.value.copy(tracks = toAdd + _queueState.value.tracks)
    }
  }

  fun playFavoriteMix(favoriteQueries: List<String>): String {
    seedFavorites(favoriteQueries)
    val favIndex = _queueState.value.tracks.indexOfFirst { it.isFavorite }
    return if (favIndex >= 0) {
      playAtIndex(favIndex)
    } else {
      playAtIndex(0)
    }
  }

  fun enqueueAndPlay(query: String, title: String = query, moodLabel: String = "YouTube Session"): String {
    val cleanQuery = query.trim().ifBlank { "lofi chill playlist" }
    val item =
      YouTubeTrackItem(
        title = title.trim().ifBlank { cleanQuery },
        artistOrMood = moodLabel,
        query = cleanQuery,
      )
    val current = _queueState.value
    val existingIdx = current.tracks.indexOfFirst { it.query.equals(cleanQuery, ignoreCase = true) }
    val (updatedTracks, targetIdx) =
      if (existingIdx >= 0) {
        current.tracks to existingIdx
      } else {
        (listOf(item) + current.tracks) to 0
      }
    _queueState.value =
      current.copy(
        tracks = updatedTracks,
        currentIndex = targetIdx,
        isSessionActive = true,
        lastLaunchedLabel = updatedTracks[targetIdx].title,
      )
    return launchTrackOnYouTube(updatedTracks[targetIdx])
  }

  fun addToQueue(query: String, title: String = query, moodLabel: String = "Queued • YouTube") {
    val cleanQuery = query.trim()
    if (cleanQuery.isBlank()) return
    val item =
      YouTubeTrackItem(
        title = title.trim().ifBlank { cleanQuery },
        artistOrMood = moodLabel,
        query = cleanQuery,
      )
    _queueState.value = _queueState.value.copy(tracks = _queueState.value.tracks + item)
  }

  fun playAtIndex(index: Int): String {
    val current = _queueState.value
    val target = current.tracks.getOrNull(index) ?: return "Queue is empty."
    _queueState.value =
      current.copy(
        currentIndex = index,
        isSessionActive = true,
        lastLaunchedLabel = target.title,
      )
    return launchTrackOnYouTube(target)
  }

  fun playNext(): String {
    val current = _queueState.value
    if (current.tracks.isEmpty()) return "Queue is empty."
    val nextIdx =
      when (current.repeatMode) {
        YouTubeRepeatMode.REPEAT_ONE -> current.currentIndex
        YouTubeRepeatMode.REPEAT_ALL,
        YouTubeRepeatMode.CONTINUOUS_QUEUE -> (current.currentIndex + 1) % current.tracks.size
      }
    return playAtIndex(nextIdx)
  }

  fun playPrevious(): String {
    val current = _queueState.value
    if (current.tracks.isEmpty()) return "Queue is empty."
    val prevIdx = if (current.currentIndex - 1 < 0) current.tracks.lastIndex else current.currentIndex - 1
    return playAtIndex(prevIdx)
  }

  fun cycleRepeatMode(): YouTubeRepeatMode {
    val modes = YouTubeRepeatMode.entries
    val next = modes[(modes.indexOf(_queueState.value.repeatMode) + 1) % modes.size]
    _queueState.value = _queueState.value.copy(repeatMode = next)
    return next
  }

  fun removeTrack(trackId: String) {
    val current = _queueState.value
    val remaining = current.tracks.filterNot { it.id == trackId }
    val clampedIndex = current.currentIndex.coerceIn(0, (remaining.size - 1).coerceAtLeast(0))
    _queueState.value = current.copy(tracks = remaining, currentIndex = clampedIndex)
  }

  private fun launchTrackOnYouTube(track: YouTubeTrackItem): String {
    val (_, playIntent) =
      musicPlaybackIntegration.buildPlayFromSearchIntent(
        query = track.query,
        preferredAppHint = "youtube",
      )
    val launched =
      runCatching {
        context.startActivity(playIntent)
        true
      }.getOrDefault(false)
    if (launched) {
      return "Playing \"${track.title}\" on YouTube (${_queueState.value.repeatMode.label})."
    }
    val webFallback =
      Intent(
        Intent.ACTION_VIEW,
        Uri.parse("https://www.youtube.com/results?search_query=${Uri.encode(track.query)}"),
      ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { context.startActivity(webFallback) }
    return "Opened YouTube search for \"${track.title}\"."
  }
}

@Serializable
enum class MiniAppKind(val displayLabel: String, val description: String) {
  POMODORO("Pomodoro Focus Timer", "25/5 focus sprint timer with live start, pause, and reset"),
  HABIT_TRACKER("Daily Habit Tracker", "Interactive check-off tracker with streak progress"),
  CALENDAR_AGENDA("Quick Calendar & Agenda", "Add and manage today's agenda events locally"),
  TIP_UNIT_CALC("Quick Tip & Unit Utility", "Instant bill split, tip calculator & km/mi, °C/°F converter"),
  CUSTOM_CHECKLIST("Custom Smart Checklist", "Editable task & packing checklist saved locally"),
}

@Serializable
data class MiniAppRecord(
  val id: String = "mini_${UUID.randomUUID()}",
  val title: String,
  val kind: MiniAppKind,
  val items: List<String> = emptyList(),
  val checkedIndices: List<Int> = emptyList(),
  val createdAtMs: Long = System.currentTimeMillis(),
)

object MiniAppTemplates {
  fun defaultForKind(kind: MiniAppKind, customTitle: String = ""): MiniAppRecord {
    val title = customTitle.trim().ifBlank { kind.displayLabel }
    return when (kind) {
      MiniAppKind.POMODORO ->
        MiniAppRecord(
          title = title,
          kind = kind,
          items = listOf("25 min Deep Focus", "5 min Short Break", "15 min Long Reset"),
        )
      MiniAppKind.HABIT_TRACKER ->
        MiniAppRecord(
          title = title,
          kind = kind,
          items = listOf("Drink 2L Water", "30m Reading / Study", "20m Walk or Stretch", "Evening Plan"),
        )
      MiniAppKind.CALENDAR_AGENDA ->
        MiniAppRecord(
          title = title,
          kind = kind,
          items = listOf("09:00 · Morning Review", "13:00 · Project Milestone", "18:30 · Personal Time"),
        )
      MiniAppKind.TIP_UNIT_CALC ->
        MiniAppRecord(
          title = title,
          kind = kind,
          items = listOf("Bill Split & Tip", "Temperature °C ↔ °F", "Distance km ↔ miles"),
        )
      MiniAppKind.CUSTOM_CHECKLIST ->
        MiniAppRecord(
          title = title,
          kind = kind,
          items = listOf("Define goal", "Complete first action", "Review & wrap up"),
        )
    }
  }
}
