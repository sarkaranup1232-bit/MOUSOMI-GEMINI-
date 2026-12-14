package com.example.service

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.core.permissions.EmergencyStopController
import com.example.core.voice.CallStateGuard
import com.example.core.voice.LiveVoiceControlCommand
import com.example.core.voice.LiveVoiceSessionManager
import com.example.core.voice.VoiceController
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

/**
 * Explicit user-initiated foreground service for Mousomi Live Voice sessions.
 * Holds a partial WakeLock and voice-communication AudioFocus while active so
 * continuous hands-free voice survives screen dim, app switches, and focus ducks.
 */
@AndroidEntryPoint
class LiveVoiceSessionService : Service() {

  @Inject lateinit var emergencyStopController: EmergencyStopController
  @Inject lateinit var voiceController: VoiceController
  @Inject lateinit var liveVoiceSessionManager: LiveVoiceSessionManager
  @Inject lateinit var callStateGuard: CallStateGuard

  private var isPaused: Boolean = false
  private var partialWakeLock: PowerManager.WakeLock? = null
  private var activeAudioFocusRequest: AudioFocusRequest? = null

  private val audioFocusListener =
    AudioManager.OnAudioFocusChangeListener { focusChange ->
      when (focusChange) {
        AudioManager.AUDIOFOCUS_LOSS -> {
          if (!isPaused) {
            isPaused = true
            voiceController.dispatchLiveControlCommand(LiveVoiceControlCommand.PAUSE)
            releaseWakeLock()
            abandonVoiceAudioFocus()
            startAsForeground()
          }
        }
        AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
          voiceController.stopListening()
        }
        AudioManager.AUDIOFOCUS_GAIN -> {
          if (!isPaused && !callStateGuard.isCallActive()) {
            acquireWakeLock()
            voiceController.dispatchLiveControlCommand(LiveVoiceControlCommand.RESUME)
          }
        }
      }
    }

  override fun onBind(intent: Intent?): IBinder? = null

  override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
    when (intent?.action) {
      ACTION_STOP -> {
        voiceController.dispatchLiveControlCommand(LiveVoiceControlCommand.STOP)
        emergencyStopController.triggerEmergencyStop("Live Voice stopped from notification.")
        releaseWakeLock()
        abandonVoiceAudioFocus()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
        return START_NOT_STICKY
      }
      ACTION_PAUSE -> {
        isPaused = true
        voiceController.dispatchLiveControlCommand(LiveVoiceControlCommand.PAUSE)
        releaseWakeLock()
        abandonVoiceAudioFocus()
        startAsForeground()
        return START_STICKY
      }
      ACTION_RESUME -> {
        val hasMic =
          ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
        if (!hasMic) {
          stopSelf()
          return START_NOT_STICKY
        }
        if (callStateGuard.isCallActive()) {
          isPaused = true
          releaseWakeLock()
          abandonVoiceAudioFocus()
          startAsForeground()
          return START_STICKY
        }
        isPaused = false
        acquireWakeLock()
        requestVoiceAudioFocus()
        voiceController.dispatchLiveControlCommand(LiveVoiceControlCommand.RESUME)
        startAsForeground()
        return START_STICKY
      }
    }

    val hasMic =
      ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) ==
        PackageManager.PERMISSION_GRANTED
    if (!hasMic) {
      stopSelf()
      return START_NOT_STICKY
    }

    if (callStateGuard.isCallActive()) {
      isPaused = true
      startAsForeground()
      return START_STICKY
    }
    isPaused = false
    acquireWakeLock()
    requestVoiceAudioFocus()
    startAsForeground()
    return START_STICKY
  }

  override fun onDestroy() {
    releaseWakeLock()
    abandonVoiceAudioFocus()
    super.onDestroy()
  }

  private fun acquireWakeLock() {
    if (callStateGuard.isCallActive()) return
    runCatching {
      val existing = partialWakeLock
      if (existing != null && existing.isHeld) return
      val pm = getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return
      val wl =
        pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "mousomi:live_voice_wakelock").apply {
          setReferenceCounted(false)
          // Safety cap of 60 minutes per active voice session segment; renewed on resume/interaction
          acquire(60 * 60 * 1000L)
        }
      partialWakeLock = wl
    }
  }

  private fun releaseWakeLock() {
    runCatching {
      partialWakeLock?.let { wl ->
        if (wl.isHeld) wl.release()
      }
      partialWakeLock = null
    }
  }

  private fun requestVoiceAudioFocus() {
    if (callStateGuard.isCallActive()) return
    val am = getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
    runCatching {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        if (activeAudioFocusRequest != null) return
        val req =
          AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
            .setAudioAttributes(
              AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                .build()
            )
            .setAcceptsDelayedFocusGain(true)
            .setOnAudioFocusChangeListener(audioFocusListener)
            .build()
        activeAudioFocusRequest = req
        am.requestAudioFocus(req)
      } else {
        @Suppress("DEPRECATION")
        am.requestAudioFocus(
          audioFocusListener,
          AudioManager.STREAM_VOICE_CALL,
          AudioManager.AUDIOFOCUS_GAIN,
        )
      }
    }
  }

  private fun abandonVoiceAudioFocus() {
    val am = getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
    runCatching {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        activeAudioFocusRequest?.let { am.abandonAudioFocusRequest(it) }
        activeAudioFocusRequest = null
      } else {
        @Suppress("DEPRECATION")
        am.abandonAudioFocus(audioFocusListener)
      }
    }
  }

  private fun startAsForeground() {
    ensureChannel()
    val stopIntent = Intent(this, LiveVoiceSessionService::class.java).apply { action = ACTION_STOP }
    val stopPending =
      PendingIntent.getService(
        this,
        301,
        stopIntent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )

    val toggleAction = if (isPaused) ACTION_RESUME else ACTION_PAUSE
    val toggleIntent = Intent(this, LiveVoiceSessionService::class.java).apply { action = toggleAction }
    val togglePending =
      PendingIntent.getService(
        this,
        303,
        toggleIntent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )

    val openIntent =
      Intent(this, MainActivity::class.java).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
      }
    val openPending =
      PendingIntent.getActivity(
        this,
        302,
        openIntent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )

    val notification: Notification =
      NotificationCompat.Builder(this, CHANNEL_ID)
        .setContentTitle(
          if (isPaused) "Mousomi Live Voice Paused" else "Mousomi Live Voice Active"
        )
        .setContentText(
          if (isPaused) "Tap Resume to continue hands-free conversation or Stop to end."
          else "Continuous hands-free conversation active. Tap Pause or Stop anytime."
        )
        .setSmallIcon(R.drawable.ic_launcher_foreground)
        .setOngoing(true)
        .setContentIntent(openPending)
        .addAction(0, if (isPaused) "Resume" else "Pause", togglePending)
        .addAction(0, "Stop Live", stopPending)
        .build()

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
      startForeground(
        NOTIFICATION_ID,
        notification,
        ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE,
      )
    } else {
      startForeground(NOTIFICATION_ID, notification)
    }
  }

  private fun ensureChannel() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      val nm = getSystemService(NotificationManager::class.java)
      if (nm?.getNotificationChannel(CHANNEL_ID) == null) {
        nm?.createNotificationChannel(
          NotificationChannel(
            CHANNEL_ID,
            "Mousomi Live Voice",
            NotificationManager.IMPORTANCE_LOW,
          )
        )
      }
    }
  }

  companion object {
    const val CHANNEL_ID = "mousomi_live_voice"
    const val NOTIFICATION_ID = 4403
    const val ACTION_START = "com.example.action.START_LIVE_VOICE"
    const val ACTION_PAUSE = "com.example.action.PAUSE_LIVE_VOICE"
    const val ACTION_RESUME = "com.example.action.RESUME_LIVE_VOICE"
    const val ACTION_STOP = "com.example.action.STOP_LIVE_VOICE"

    fun buildStartIntent(context: Context): Intent =
      Intent(context, LiveVoiceSessionService::class.java).apply { action = ACTION_START }

    fun buildStopIntent(context: Context): Intent =
      Intent(context, LiveVoiceSessionService::class.java).apply { action = ACTION_STOP }
  }
}
