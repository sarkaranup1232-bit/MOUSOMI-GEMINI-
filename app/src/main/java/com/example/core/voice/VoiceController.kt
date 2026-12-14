package com.example.core.voice

import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.media.ToneGenerator
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import com.example.domain.model.AppSettings
import com.example.domain.model.ResponseLanguage
import com.example.domain.model.VoiceAudioMetrics
import com.example.domain.model.VoiceGender
import com.example.domain.model.VoicePreferences
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.Locale
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow

enum class LiveVoiceControlCommand {
  PAUSE,
  RESUME,
  STOP,
}

sealed interface VoiceState {
  data object Idle : VoiceState

  data class Listening(val partialTranscript: String = "") : VoiceState

  data class TranscriptReady(val transcript: String) : VoiceState

  data class Speaking(val messageId: String) : VoiceState

  data class Error(
    val message: String,
    val isRecoverableSilence: Boolean = false,
    val isTransientRecoverable: Boolean = false,
  ) : VoiceState
}

interface SpeechToTextGateway {
  fun startListening(
    languageTag: String,
    onPartial: (String) -> Unit,
    onFinal: (String) -> Unit,
    onError: (String) -> Unit,
  )

  fun startListeningWithRms(
    languageTag: String,
    onPartial: (String) -> Unit,
    onFinal: (String) -> Unit,
    onError: (String) -> Unit,
    onRmsNormalized: (Float) -> Unit,
  ) = startListening(languageTag, onPartial, onFinal, onError)

  fun startListeningWithRmsDetailed(
    languageTag: String,
    onPartial: (String) -> Unit,
    onFinal: (String) -> Unit,
    onError: (message: String, isRecoverableSilence: Boolean) -> Unit,
    onRmsNormalized: (Float) -> Unit,
  ) = startListeningWithRms(
    languageTag = languageTag,
    onPartial = onPartial,
    onFinal = onFinal,
    onError = { msg -> onError(msg, false) },
    onRmsNormalized = onRmsNormalized,
  )

  fun startContinuousListeningWithRmsDetailed(
    languageTag: String,
    onPartial: (String) -> Unit,
    onFinal: (String) -> Unit,
    onError: (message: String, isRecoverableSilence: Boolean) -> Unit,
    onRmsNormalized: (Float) -> Unit,
  ) = startListeningWithRmsDetailed(
    languageTag = languageTag,
    onPartial = onPartial,
    onFinal = onFinal,
    onError = onError,
    onRmsNormalized = onRmsNormalized,
  )

  fun stopListening()

  fun release()
}

data class VoiceOptionInfo(
  val name: String,
  val localeTag: String,
  val localeDisplayName: String,
  val isNetworkConnectionRequired: Boolean,
  val quality: Int,
)

interface TextToSpeechGateway {
  fun speak(
    messageId: String,
    text: String,
    preferences: VoicePreferences,
    onStart: (String) -> Unit,
    onDone: () -> Unit,
    onError: (String) -> Unit,
  )

  fun setSpeechProgressListener(listener: (Float) -> Unit) {}

  fun getAvailableVoices(preferredLanguage: ResponseLanguage? = null): List<VoiceOptionInfo> = emptyList()

  fun stop()

  fun release()
}

object SpeechRecognizerDiagnostics {
  fun resolveAllExternalRecognitionComponents(context: Context): List<android.content.ComponentName> {
    val intent = Intent(android.speech.RecognitionService.SERVICE_INTERFACE)
    val pm = context.packageManager
    val candidates =
      runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
          pm.queryIntentServices(intent, android.content.pm.PackageManager.ResolveInfoFlags.of(0L))
        } else {
          @Suppress("DEPRECATION")
          pm.queryIntentServices(intent, 0)
        }
      }.getOrElse { emptyList() }

    val externalServices =
      candidates
        .mapNotNull { it.serviceInfo }
        .filter { it.packageName != context.packageName && it.enabled }

    if (externalServices.isEmpty()) return emptyList()

    val preferredOrder =
      listOf(
        "com.google.android.googlequicksearchbox",
        "com.google.android.tts",
        "com.google.android.as",
        "com.samsung.android.bixby.agent",
        "com.samsung.android.scs",
      )

    return externalServices
      .sortedBy { svc ->
        val idx = preferredOrder.indexOf(svc.packageName)
        if (idx >= 0) idx else Int.MAX_VALUE
      }
      .map { android.content.ComponentName(it.packageName, it.name) }
  }

  fun resolveExternalRecognitionComponent(context: Context): android.content.ComponentName? =
    resolveAllExternalRecognitionComponents(context).firstOrNull()

  fun isTransientRecoverableError(error: Int): Boolean =
    error == SpeechRecognizer.ERROR_RECOGNIZER_BUSY ||
      error == SpeechRecognizer.ERROR_CLIENT ||
      error == 14 ||
      error == 15

  fun isTransientMessage(message: String): Boolean {
    val lower = message.lowercase()
    return lower.contains("busy") ||
      lower.contains("disconnected") ||
      lower.contains("could not bind") ||
      lower.contains("too many speech requests")
  }

  fun mapErrorToMessage(error: Int): Pair<String, Boolean> {
    val recoverableSilence =
      error == SpeechRecognizer.ERROR_NO_MATCH ||
        error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT
    val message =
      when (error) {
        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ->
          "Microphone permission is required for voice input."
        SpeechRecognizer.ERROR_NO_MATCH ->
          "No clear speech detected. Tap Retry or speak closer."
        SpeechRecognizer.ERROR_SPEECH_TIMEOUT ->
          "No speech detected before timeout. Tap Start or Retry."
        SpeechRecognizer.ERROR_AUDIO ->
          "Microphone audio busy or unavailable. Close other audio apps and Retry."
        SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
          "Speech network timed out (error 1). Check connection or tap Retry."
        SpeechRecognizer.ERROR_NETWORK ->
          "Network error during speech recognition. Check connection or tap Retry."
        SpeechRecognizer.ERROR_SERVER ->
          "Speech service temporarily unavailable. Tap Retry."
        SpeechRecognizer.ERROR_CLIENT ->
          "Speech recognizer could not bind or was reset. Tap Retry."
        SpeechRecognizer.ERROR_RECOGNIZER_BUSY ->
          "Speech recognizer is busy. Wait a moment and tap Retry."
        12,
        13 ->
          "Selected speech language is unavailable on this device. Switch language or Retry."
        14 ->
          "Speech service disconnected. Tap Retry."
        15 ->
          "Too many speech requests. Wait a moment and tap Retry."
        else ->
          "Speech recognition error ($error). Tap Retry."
      }
    return message to recoverableSilence
  }
}

@Singleton
class AndroidSpeechToTextEngine @Inject constructor(
  @ApplicationContext private val context: Context,
) : SpeechToTextGateway {

  private val mainHandler = Handler(Looper.getMainLooper())
  private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
  private var recognizer: SpeechRecognizer? = null
  private var listenFocusRequest: AudioFocusRequest? = null
  private var activeListenToken: Long = 0L
  private var pendingStartRunnable: Runnable? = null

  private val listenAudioFocusListener =
    AudioManager.OnAudioFocusChangeListener { focusChange ->
      if (focusChange == AudioManager.AUDIOFOCUS_LOSS ||
        focusChange == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT
      ) {
        abandonListenAudioFocus()
      }
    }

  private fun isCallActive(): Boolean {
    val am = audioManager ?: return false
    return when (am.mode) {
      AudioManager.MODE_IN_CALL,
      AudioManager.MODE_IN_COMMUNICATION,
      AudioManager.MODE_RINGTONE -> true
      else -> false
    }
  }

  private fun requestListenAudioFocus() {
    if (isCallActive()) return
    val am = audioManager ?: return
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      val req =
        AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
          .setAudioAttributes(
            AudioAttributes.Builder()
              .setUsage(AudioAttributes.USAGE_ASSISTANT)
              .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
              .build()
          )
          .setOnAudioFocusChangeListener(listenAudioFocusListener, mainHandler)
          .build()
      listenFocusRequest = req
      runCatching { am.requestAudioFocus(req) }
    } else {
      @Suppress("DEPRECATION")
      runCatching {
        am.requestAudioFocus(
          listenAudioFocusListener,
          AudioManager.STREAM_MUSIC,
          AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK,
        )
      }
    }
  }

  private fun abandonListenAudioFocus() {
    val am = audioManager ?: return
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      listenFocusRequest?.let { runCatching { am.abandonAudioFocusRequest(it) } }
      listenFocusRequest = null
    } else {
      @Suppress("DEPRECATION")
      runCatching { am.abandonAudioFocus(null) }
    }
  }

  private fun destroyCurrentRecognizer() {
    val existing = recognizer ?: return
    recognizer = null
    runCatching { existing.cancel() }
    runCatching { existing.destroy() }
  }

  override fun startListening(
    languageTag: String,
    onPartial: (String) -> Unit,
    onFinal: (String) -> Unit,
    onError: (String) -> Unit,
  ) {
    startListeningWithRmsDetailed(
      languageTag = languageTag,
      onPartial = onPartial,
      onFinal = onFinal,
      onError = { msg, _ -> onError(msg) },
      onRmsNormalized = {},
    )
  }

  override fun startListeningWithRms(
    languageTag: String,
    onPartial: (String) -> Unit,
    onFinal: (String) -> Unit,
    onError: (String) -> Unit,
    onRmsNormalized: (Float) -> Unit,
  ) {
    startListeningWithRmsDetailed(
      languageTag = languageTag,
      onPartial = onPartial,
      onFinal = onFinal,
      onError = { msg, _ -> onError(msg) },
      onRmsNormalized = onRmsNormalized,
    )
  }

  override fun startListeningWithRmsDetailed(
    languageTag: String,
    onPartial: (String) -> Unit,
    onFinal: (String) -> Unit,
    onError: (message: String, isRecoverableSilence: Boolean) -> Unit,
    onRmsNormalized: (Float) -> Unit,
  ) {
    startListeningInternal(
      languageTag = languageTag,
      continuousMode = false,
      onPartial = onPartial,
      onFinal = onFinal,
      onError = onError,
      onRmsNormalized = onRmsNormalized,
    )
  }

  override fun startContinuousListeningWithRmsDetailed(
    languageTag: String,
    onPartial: (String) -> Unit,
    onFinal: (String) -> Unit,
    onError: (message: String, isRecoverableSilence: Boolean) -> Unit,
    onRmsNormalized: (Float) -> Unit,
  ) {
    startListeningInternal(
      languageTag = languageTag,
      continuousMode = true,
      onPartial = onPartial,
      onFinal = onFinal,
      onError = onError,
      onRmsNormalized = onRmsNormalized,
    )
  }

  private fun startListeningInternal(
    languageTag: String,
    continuousMode: Boolean,
    onPartial: (String) -> Unit,
    onFinal: (String) -> Unit,
    onError: (message: String, isRecoverableSilence: Boolean) -> Unit,
    onRmsNormalized: (Float) -> Unit,
  ) {
    mainHandler.post {
      pendingStartRunnable?.let { mainHandler.removeCallbacks(it) }
      pendingStartRunnable = null

      if (isCallActive()) {
        onRmsNormalized(0f)
        onError("Call active — voice input paused to protect your call.", false)
        return@post
      }

      val hadExisting = recognizer != null
      val token = ++activeListenToken
      destroyCurrentRecognizer()
      abandonListenAudioFocus()

      val startTask = Runnable {
        if (token != activeListenToken) return@Runnable
        launchRecognizerInternal(
          token = token,
          languageTag = languageTag,
          preferOnDeviceFallback = false,
          continuousMode = continuousMode,
          onPartial = onPartial,
          onFinal = onFinal,
          onError = onError,
          onRmsNormalized = onRmsNormalized,
        )
      }

      if (hadExisting) {
        pendingStartRunnable = startTask
        mainHandler.postDelayed(startTask, if (continuousMode) 110L else 75L)
      } else {
        startTask.run()
      }
    }
  }

  private fun launchRecognizerInternal(
    token: Long,
    languageTag: String,
    preferOnDeviceFallback: Boolean,
    componentIndex: Int = 0,
    continuousMode: Boolean = false,
    onPartial: (String) -> Unit,
    onFinal: (String) -> Unit,
    onError: (message: String, isRecoverableSilence: Boolean) -> Unit,
    onRmsNormalized: (Float) -> Unit,
  ) {
    if (token != activeListenToken) return

    val externalComponents = SpeechRecognizerDiagnostics.resolveAllExternalRecognitionComponents(context)
    val externalComponent = externalComponents.getOrNull(componentIndex) ?: externalComponents.firstOrNull()
    val canOnDevice =
      Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
        SpeechRecognizer.isOnDeviceRecognitionAvailable(context)

    if (externalComponents.isEmpty() && !canOnDevice && !SpeechRecognizer.isRecognitionAvailable(context)) {
      onRmsNormalized(0f)
      onError("No speech recognition service is available on this device.", false)
      return
    }

    val sr =
      when {
        preferOnDeviceFallback && canOnDevice ->
          runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
              SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
            } else {
              SpeechRecognizer.createSpeechRecognizer(context)
            }
          }.getOrNull()
        componentIndex > 0 && componentIndex < externalComponents.size ->
          runCatching { SpeechRecognizer.createSpeechRecognizer(context, externalComponents[componentIndex]) }.getOrNull()
        externalComponent != null ->
          runCatching { SpeechRecognizer.createSpeechRecognizer(context, externalComponent) }.getOrNull()
        canOnDevice && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
          runCatching { SpeechRecognizer.createOnDeviceSpeechRecognizer(context) }.getOrNull()
        SpeechRecognizer.isRecognitionAvailable(context) ->
          runCatching { SpeechRecognizer.createSpeechRecognizer(context) }.getOrNull()
        else -> null
      }

    if (sr == null) {
      onRmsNormalized(0f)
      onError("Speech recognition service is unavailable or could not initialize.", false)
      return
    }

    recognizer = sr
    requestListenAudioFocus()

    var retriedOnDevice = preferOnDeviceFallback
    sr.setRecognitionListener(
      object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) = Unit
        override fun onBeginningOfSpeech() = Unit
        override fun onRmsChanged(rmsdB: Float) {
          if (token != activeListenToken) return
          val normalized = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
          onRmsNormalized(normalized)
        }

        override fun onBufferReceived(buffer: ByteArray?) = Unit
        override fun onEndOfSpeech() {
          if (token == activeListenToken) onRmsNormalized(0f)
        }

        override fun onEvent(eventType: Int, params: Bundle?) = Unit

        override fun onPartialResults(partialResults: Bundle?) {
          if (token != activeListenToken) return
          val text =
            partialResults
              ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
              ?.firstOrNull()
              .orEmpty()
          if (text.isNotBlank()) onPartial(text)
        }

        override fun onResults(results: Bundle?) {
          if (token != activeListenToken) return
          onRmsNormalized(0f)
          abandonListenAudioFocus()
          destroyCurrentRecognizer()
          val text =
            results
              ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
              ?.firstOrNull()
              .orEmpty()
          if (text.isNotBlank()) {
            onFinal(text)
          } else {
            onError("No speech detected. Speak clearly or tap Retry.", true)
          }
        }

        override fun onError(error: Int) {
          if (token != activeListenToken) return
          onRmsNormalized(0f)
          abandonListenAudioFocus()
          destroyCurrentRecognizer()

          // Retry cleanly on network/timeout/client errors:
          // 1) Android 12+ on-device recognizer fallback
          // 2) Secondary installed RecognitionService (e.g. Google TTS / Samsung SCS)
          val isTransientOrNetworkFailure =
            error == SpeechRecognizer.ERROR_NETWORK_TIMEOUT ||
              error == SpeechRecognizer.ERROR_NETWORK ||
              error == SpeechRecognizer.ERROR_CLIENT ||
              error == SpeechRecognizer.ERROR_SERVER
          if (isTransientOrNetworkFailure) {
            if (!retriedOnDevice && canOnDevice) {
              retriedOnDevice = true
              mainHandler.postDelayed(
                {
                  if (token == activeListenToken) {
                    launchRecognizerInternal(
                      token = token,
                      languageTag = languageTag,
                      preferOnDeviceFallback = true,
                      componentIndex = componentIndex,
                      continuousMode = continuousMode,
                      onPartial = onPartial,
                      onFinal = onFinal,
                      onError = onError,
                      onRmsNormalized = onRmsNormalized,
                    )
                  }
                },
                90L,
              )
              return
            }
            val nextIndex = componentIndex + 1
            if (nextIndex < externalComponents.size && nextIndex <= 2) {
              mainHandler.postDelayed(
                {
                  if (token == activeListenToken) {
                    launchRecognizerInternal(
                      token = token,
                      languageTag = languageTag,
                      preferOnDeviceFallback = false,
                      componentIndex = nextIndex,
                      continuousMode = continuousMode,
                      onPartial = onPartial,
                      onFinal = onFinal,
                      onError = onError,
                      onRmsNormalized = onRmsNormalized,
                    )
                  }
                },
                90L,
              )
              return
            }
          }

          val (message, recoverableSilence) = SpeechRecognizerDiagnostics.mapErrorToMessage(error)
          onError(message, recoverableSilence)
        }
      }
    )

    val resolvedLanguage =
      languageTag.takeIf { it.isNotBlank() && it != "und" }
        ?: Locale.getDefault().toLanguageTag().ifBlank { "en-US" }
    val intent =
      Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, context.packageName)
        putExtra(RecognizerIntent.EXTRA_LANGUAGE, resolvedLanguage)
        putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, resolvedLanguage)
        putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
        putExtra(
          RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS,
          if (continuousMode) 1750L else 2500L,
        )
        putExtra(
          RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS,
          if (continuousMode) 1350L else 1800L,
        )
        putExtra(
          RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS,
          if (continuousMode) 700L else 1200L,
        )
        if (preferOnDeviceFallback) {
          putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
        }
      }

    runCatching { sr.startListening(intent) }.onFailure { err ->
      abandonListenAudioFocus()
      destroyCurrentRecognizer()
      onRmsNormalized(0f)
      onError(err.localizedMessage ?: "Unable to start speech recognizer.", false)
    }
  }

  override fun stopListening() {
    mainHandler.post {
      activeListenToken++
      pendingStartRunnable?.let { mainHandler.removeCallbacks(it) }
      pendingStartRunnable = null
      abandonListenAudioFocus()
      destroyCurrentRecognizer()
    }
  }

  override fun release() {
    mainHandler.post {
      activeListenToken++
      pendingStartRunnable?.let { mainHandler.removeCallbacks(it) }
      pendingStartRunnable = null
      abandonListenAudioFocus()
      destroyCurrentRecognizer()
    }
  }
}

@Singleton
class AndroidTextToSpeechEngine @Inject constructor(
  @ApplicationContext private val context: Context,
) : TextToSpeechGateway {

  private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
  private var tts: TextToSpeech? = null
  private var isReady: Boolean = false
  private var activeMessageId: String? = null
  private var activeUtteranceId: String? = null
  private var onStartCallback: ((String) -> Unit)? = null
  private var onDoneCallback: (() -> Unit)? = null
  private var onErrorCallback: ((String) -> Unit)? = null
  private var onSpeechProgressListener: ((Float) -> Unit)? = null
  private var pendingOnInitialized: (() -> Unit)? = null
  private var focusRequest: AudioFocusRequest? = null

  private fun isCallActive(): Boolean {
    val am = audioManager ?: return false
    return when (am.mode) {
      AudioManager.MODE_IN_CALL,
      AudioManager.MODE_IN_COMMUNICATION,
      AudioManager.MODE_RINGTONE -> true
      else -> false
    }
  }

  override fun setSpeechProgressListener(listener: (Float) -> Unit) {
    onSpeechProgressListener = listener
  }

  private val ttsMainHandler = Handler(Looper.getMainLooper())
  private val ttsAudioFocusListener =
    AudioManager.OnAudioFocusChangeListener { focusChange ->
      if (focusChange == AudioManager.AUDIOFOCUS_LOSS ||
        focusChange == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT
      ) {
        stop()
      }
    }

  private fun requestAudioFocus() {
    if (isCallActive()) return
    val am = audioManager ?: return
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      val req =
        AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
          .setAudioAttributes(
            AudioAttributes.Builder()
              .setUsage(AudioAttributes.USAGE_ASSISTANT)
              .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
              .build()
          )
          .setOnAudioFocusChangeListener(ttsAudioFocusListener, ttsMainHandler)
          .build()
      focusRequest = req
      runCatching { am.requestAudioFocus(req) }
    } else {
      @Suppress("DEPRECATION")
      runCatching {
        am.requestAudioFocus(
          ttsAudioFocusListener,
          AudioManager.STREAM_MUSIC,
          AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK,
        )
      }
    }
  }

  private fun abandonAudioFocus() {
    val am = audioManager ?: return
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      focusRequest?.let { runCatching { am.abandonAudioFocusRequest(it) } }
      focusRequest = null
    } else {
      @Suppress("DEPRECATION")
      runCatching { am.abandonAudioFocus(ttsAudioFocusListener) }
    }
  }

  private fun ensureInitialized(onInitialized: () -> Unit) {
    if (tts != null && isReady) {
      onInitialized()
      return
    }
    pendingOnInitialized = onInitialized
    if (tts == null) {
      tts =
        TextToSpeech(context) { status ->
          isReady = status == TextToSpeech.SUCCESS
          if (isReady) {
            tts?.setOnUtteranceProgressListener(
              object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {
                  if (utteranceId != activeUtteranceId) return
                  onSpeechProgressListener?.invoke(0.45f)
                  activeMessageId?.let { onStartCallback?.invoke(it) }
                }

                override fun onRangeStart(utteranceId: String?, start: Int, end: Int, frame: Int) {
                  if (utteranceId != activeUtteranceId) return
                  val tokenSpan = (end - start).coerceIn(1, 14)
                  val progressRatio = (tokenSpan / 10f).coerceIn(0.28f, 0.96f)
                  onSpeechProgressListener?.invoke(progressRatio)
                }

                override fun onDone(utteranceId: String?) {
                  if (utteranceId != activeUtteranceId) return
                  onSpeechProgressListener?.invoke(0f)
                  abandonAudioFocus()
                  onDoneCallback?.invoke()
                }

                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) {
                  if (utteranceId != activeUtteranceId) return
                  onSpeechProgressListener?.invoke(0f)
                  abandonAudioFocus()
                  onErrorCallback?.invoke("Text-to-speech playback failed.")
                }
              }
            )
            val callback = pendingOnInitialized
            pendingOnInitialized = null
            callback?.invoke()
          } else {
            pendingOnInitialized = null
            onSpeechProgressListener?.invoke(0f)
            abandonAudioFocus()
            onErrorCallback?.invoke("Unable to initialize Android Text-to-Speech.")
          }
        }
    }
  }

  override fun speak(
    messageId: String,
    text: String,
    preferences: VoicePreferences,
    onStart: (String) -> Unit,
    onDone: () -> Unit,
    onError: (String) -> Unit,
  ) {
    val cleanText = SpeechTextSanitizer.sanitizeForSpeech(text)
    if (cleanText.isBlank()) {
      onSpeechProgressListener?.invoke(0f)
      onDone()
      return
    }

    if (isCallActive()) {
      onSpeechProgressListener?.invoke(0f)
      onDone()
      return
    }

    val utteranceId = UUID.randomUUID().toString()
    activeUtteranceId = utteranceId
    activeMessageId = messageId
    onStartCallback = onStart
    onDoneCallback = onDone
    onErrorCallback = onError

    ensureInitialized {
      val engine = tts ?: return@ensureInitialized
      if (isCallActive()) {
        onSpeechProgressListener?.invoke(0f)
        onDoneCallback?.invoke()
        return@ensureInitialized
      }
      requestAudioFocus()
      val baseTag = preferences.preferredLanguage.effectiveLocaleTag()
      val effectiveTag =
        if (preferences.autoLanguageDetection || preferences.preferredLanguage == ResponseLanguage.AUTO) {
          SpeechTextSanitizer.detectDominantLanguageTag(cleanText, baseTag)
        } else {
          baseTag
        }
      val requestedLocale = Locale.forLanguageTag(effectiveTag)
      val locale = resolveAvailableLocale(engine, requestedLocale)
      engine.language = locale
      val matchedGenderVoice =
        selectPreferredVoice(
          engine = engine,
          locale = locale,
          gender = preferences.voiceGender,
          preferredVoiceName = preferences.preferredVoiceName,
        )
      // Preserve natural Google Neural voice timbre (avoid robotic pitch warping when a gender-matched voice is active)
      engine.setSpeechRate(preferences.speechRate.coerceIn(0.75f, 1.38f))
      val effectivePitch =
        if (matchedGenderVoice) {
          preferences.pitch.coerceIn(0.94f, 1.06f)
        } else {
          (preferences.pitch * if (preferences.voiceGender == VoiceGender.MALE) 0.94f else 1.04f)
            .coerceIn(0.88f, 1.10f)
        }
      engine.setPitch(effectivePitch)
      val speechParams =
        Bundle().apply {
          putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, preferences.volume.coerceIn(0f, 1f))
        }
      engine.speak(cleanText, TextToSpeech.QUEUE_FLUSH, speechParams, utteranceId)
    }
  }

  override fun getAvailableVoices(preferredLanguage: ResponseLanguage?): List<VoiceOptionInfo> {
    if (tts == null) {
      ensureInitialized {}
      return emptyList()
    }
    if (!isReady) return emptyList()
    val engine = tts ?: return emptyList()
    val filterLang =
      preferredLanguage?.takeIf { it != ResponseLanguage.AUTO }?.let {
        Locale.forLanguageTag(it.localeTag).language
      }
    return runCatching {
      engine.voices.orEmpty()
        .filter { v ->
          filterLang.isNullOrBlank() || v.locale.language.equals(filterLang, ignoreCase = true)
        }
        .sortedWith(
          compareByDescending<android.speech.tts.Voice> {
            val n = it.name.lowercase()
            n.contains("neural") || n.contains("wavenet") || n.contains("chirp") || n.contains("studio")
          }
            .thenByDescending { it.quality }
            .thenByDescending { it.isNetworkConnectionRequired }
            .thenBy { it.locale.toLanguageTag() }
        )
        .take(24)
        .map { v ->
          VoiceOptionInfo(
            name = v.name,
            localeTag = v.locale.toLanguageTag(),
            localeDisplayName = v.locale.displayName,
            isNetworkConnectionRequired = v.isNetworkConnectionRequired,
            quality = v.quality,
          )
        }
    }.getOrDefault(emptyList())
  }

  private fun selectPreferredVoice(
    engine: TextToSpeech,
    locale: Locale,
    gender: VoiceGender,
    preferredVoiceName: String = "",
  ): Boolean {
    return runCatching {
      val voices = engine.voices ?: return false
      if (preferredVoiceName.isNotBlank()) {
        val exact =
          voices.firstOrNull { v ->
            v.name.equals(preferredVoiceName, ignoreCase = true) &&
              v.locale.language.equals(locale.language, ignoreCase = true)
          }
        if (exact != null) {
          engine.voice = exact
          return true
        }
      }
      val desiredMale = gender == VoiceGender.MALE
      val bestVoice =
        voices
          .filter { it.locale.language.equals(locale.language, ignoreCase = true) }
          .maxByOrNull { v ->
            SpeechTextSanitizer.scoreVoiceCandidate(
              voiceName = v.name,
              localeLanguage = v.locale.language,
              targetLanguage = locale.language,
              desiredMale = desiredMale,
              isNetworkRequired = v.isNetworkConnectionRequired,
              qualityScore = v.quality,
              latencyScore = v.latency,
              localeCountry = v.locale.country,
              targetCountry = locale.country,
              preferNaturalCloudVoice = false,
            )
          }
      if (bestVoice != null) {
        engine.voice = bestVoice
        true
      } else {
        false
      }
    }.getOrDefault(false)
  }

  private fun resolveAvailableLocale(engine: TextToSpeech, requested: Locale): Locale {
    val candidates = buildList {
      add(requested)
      when (requested.language.lowercase(Locale.ROOT)) {
        "bn" -> {
          add(Locale.forLanguageTag("bn-IN"))
          add(Locale.forLanguageTag("bn-BD"))
          add(Locale.forLanguageTag("bn"))
        }
        "hi" -> {
          add(Locale.forLanguageTag("hi-IN"))
          add(Locale.forLanguageTag("hi"))
        }
      }
      add(Locale.forLanguageTag("en-US"))
      add(Locale.getDefault())
    }
    for (candidate in candidates) {
      val availability = runCatching { engine.isLanguageAvailable(candidate) }.getOrDefault(TextToSpeech.LANG_NOT_SUPPORTED)
      if (availability >= TextToSpeech.LANG_AVAILABLE) {
        return candidate
      }
    }
    return requested
  }

  override fun stop() {
    activeUtteranceId = null
    pendingOnInitialized = null
    onDoneCallback = null
    onStartCallback = null
    onErrorCallback = null
    onSpeechProgressListener?.invoke(0f)
    runCatching { tts?.stop() }
    abandonAudioFocus()
  }

  override fun release() {
    activeUtteranceId = null
    pendingOnInitialized = null
    onDoneCallback = null
    onStartCallback = null
    onErrorCallback = null
    runCatching { tts?.stop() }
    abandonAudioFocus()
    runCatching { tts?.shutdown() }
    tts = null
    isReady = false
  }
}

object DictationTranscriptMerger {
  fun mergePartial(committedPrefix: String, partialTranscript: String): String {
    val cleanPartial = partialTranscript.trim()
    if (cleanPartial.isEmpty()) return committedPrefix
    val cleanPrefix = committedPrefix.trimEnd()
    return if (cleanPrefix.isEmpty()) cleanPartial else "$cleanPrefix $cleanPartial"
  }

  fun appendFinalTurn(committedPrefix: String, finalTranscript: String): String {
    val cleanTurn = finalTranscript.trim()
    if (cleanTurn.isEmpty()) return committedPrefix
    val cleanPrefix = committedPrefix.trimEnd()
    return if (cleanPrefix.isEmpty()) cleanTurn else "$cleanPrefix $cleanTurn"
  }
}

@Singleton
class VoiceController @Inject constructor(
  private val sttGateway: SpeechToTextGateway,
  private val ttsGateway: TextToSpeechGateway,
  private val audioSmokeAnalyzer: AudioSmokeAnalyzer? = null,
  private val audioOutputAnalyzer: AudioOutputAnalyzer? = null,
  private val liveVoiceSessionManager: LiveVoiceSessionManager? = null,
  private val geminiTtsService: GeminiTtsService? = null,
  private val elevenLabsTtsService: ElevenLabsTtsService? = null,
  private val callStateGuard: CallStateGuard? = null,
) {
  constructor(
    sttGateway: SpeechToTextGateway,
    ttsGateway: TextToSpeechGateway,
  ) : this(sttGateway, ttsGateway, null, null, null, null, null, null)

  constructor(
    sttGateway: SpeechToTextGateway,
    ttsGateway: TextToSpeechGateway,
    audioSmokeAnalyzer: AudioSmokeAnalyzer?,
  ) : this(sttGateway, ttsGateway, audioSmokeAnalyzer, null, null, null, null, null)

  @Volatile private var cachedAppSettings: AppSettings? = null

  fun updateActiveSettings(settings: AppSettings) {
    cachedAppSettings = settings
  }

  private val _voiceState = MutableStateFlow<VoiceState>(VoiceState.Idle)
  val voiceState: StateFlow<VoiceState> = _voiceState.asStateFlow()

  private val _audioRmsNormalized = MutableStateFlow(0f)
  val audioRmsNormalized: StateFlow<Float> = _audioRmsNormalized.asStateFlow()

  private val _ttsSpeechEnergy = MutableStateFlow(0f)
  val ttsSpeechEnergy: StateFlow<Float> = _ttsSpeechEnergy.asStateFlow()

  private val _ttsCompletedTick = MutableStateFlow(0L)
  val ttsCompletedTick: StateFlow<Long> = _ttsCompletedTick.asStateFlow()

  private val _liveControlCommands = MutableSharedFlow<LiveVoiceControlCommand>(extraBufferCapacity = 8)
  val liveControlCommands: SharedFlow<LiveVoiceControlCommand> = _liveControlCommands.asSharedFlow()

  fun dispatchLiveControlCommand(command: LiveVoiceControlCommand) {
    _liveControlCommands.tryEmit(command)
  }

  private val _fallbackAudioMetrics = MutableStateFlow(VoiceAudioMetrics.SILENT)
  val audioMetrics: StateFlow<VoiceAudioMetrics>
    get() = audioSmokeAnalyzer?.metrics ?: _fallbackAudioMetrics.asStateFlow()

  init {
    ttsGateway.setSpeechProgressListener { energy ->
      val clamped = energy.coerceIn(0f, 1f)
      _ttsSpeechEnergy.value = clamped
      audioOutputAnalyzer?.onPlaybackAmplitudeSample(clamped)
      if (clamped > 0f) {
        _audioRmsNormalized.value = clamped
        liveVoiceSessionManager?.onAiSpeakingAmplitude(clamped)
      }
    }
  }

  fun startListening(language: ResponseLanguage, continuousMode: Boolean = false) {
    if (callStateGuard?.isCallActive() == true) {
      _audioRmsNormalized.value = 0f
      _voiceState.value =
        VoiceState.Error(
          message = "Call active — voice input paused to protect your call.",
          isRecoverableSilence = false,
          isTransientRecoverable = false,
        )
      return
    }
    ttsGateway.stop()
    audioOutputAnalyzer?.stopMonitoring()
    // Ensure hardware AudioRecord analyzer is released so SpeechRecognizer owns the mic exclusively
    audioSmokeAnalyzer?.stopCapture()
    _audioRmsNormalized.value = 0f
    _voiceState.value = VoiceState.Listening()
    val onPartialCb: (String) -> Unit = { partial ->
      if (_voiceState.value is VoiceState.Listening) {
        _voiceState.value = VoiceState.Listening(partial)
      }
      if (partial.isNotBlank()) {
        liveVoiceSessionManager?.onUserSpeakingDetected()
      }
    }
    val onFinalCb: (String) -> Unit = { finalTranscript ->
      audioSmokeAnalyzer?.publishExternalRms(0f)
      _audioRmsNormalized.value = 0f
      _voiceState.value = VoiceState.TranscriptReady(finalTranscript)
      if (finalTranscript.isNotBlank()) {
        liveVoiceSessionManager?.onAiProcessing()
      }
    }
    val onErrorCb: (String, Boolean) -> Unit = { err, isRecoverableSilence ->
      audioSmokeAnalyzer?.publishExternalRms(0f)
      _audioRmsNormalized.value = 0f
      _voiceState.value =
        VoiceState.Error(
          message = err,
          isRecoverableSilence = isRecoverableSilence,
          isTransientRecoverable = SpeechRecognizerDiagnostics.isTransientMessage(err),
        )
      if (isRecoverableSilence) {
        liveVoiceSessionManager?.onSilenceTick()
      }
    }
    val onRmsCb: (Float) -> Unit = { rms ->
      val clamped = rms.coerceIn(0f, 1f)
      _audioRmsNormalized.value = clamped
      audioSmokeAnalyzer?.publishExternalRms(clamped)
    }
    if (continuousMode) {
      sttGateway.startContinuousListeningWithRmsDetailed(
        languageTag = language.effectiveLocaleTag(),
        onPartial = onPartialCb,
        onFinal = onFinalCb,
        onError = onErrorCb,
        onRmsNormalized = onRmsCb,
      )
    } else {
      sttGateway.startListeningWithRmsDetailed(
        languageTag = language.effectiveLocaleTag(),
        onPartial = onPartialCb,
        onFinal = onFinalCb,
        onError = onErrorCb,
        onRmsNormalized = onRmsCb,
      )
    }
  }

  fun interruptSpeakingAndListen(language: ResponseLanguage, continuousMode: Boolean = false) {
    if (_voiceState.value is VoiceState.Speaking) {
      stopSpeaking()
    }
    startListening(language, continuousMode = continuousMode)
  }

  fun stopListening() {
    sttGateway.stopListening()
    audioSmokeAnalyzer?.publishExternalRms(0f)
    audioSmokeAnalyzer?.stopCapture()
    _audioRmsNormalized.value = 0f
    if (_voiceState.value is VoiceState.Listening ||
      _voiceState.value is VoiceState.Error ||
      _voiceState.value is VoiceState.TranscriptReady
    ) {
      _voiceState.value = VoiceState.Idle
    }
  }

  fun speakResponse(messageId: String, text: String, preferences: VoicePreferences) {
    if (callStateGuard?.isCallActive() == true) {
      _ttsSpeechEnergy.value = 0f
      _audioRmsNormalized.value = 0f
      _voiceState.value = VoiceState.Idle
      return
    }
    val activeSettings = cachedAppSettings
    if (activeSettings != null && activeSettings.isElevenLabsActive()) {
      speakWithSettings(
        messageId = messageId,
        text = text,
        preferences = preferences,
        settings = activeSettings,
        useCloudGeminiTts = false,
      )
      return
    }
    speakWithAndroidTtsInternal(messageId, text, preferences)
  }

  private fun speakWithAndroidTtsInternal(messageId: String, text: String, preferences: VoicePreferences) {
    sttGateway.stopListening()
    elevenLabsTtsService?.stop()
    geminiTtsService?.stop()
    audioSmokeAnalyzer?.stopCapture()
    _ttsSpeechEnergy.value = 0.35f
    _voiceState.value = VoiceState.Speaking(messageId)
    audioOutputAnalyzer?.startMonitoring(0)
    liveVoiceSessionManager?.onAiSpeakingStarted(0)
    ttsGateway.speak(
      messageId = messageId,
      text = text,
      preferences = preferences,
      onStart = { id -> _voiceState.value = VoiceState.Speaking(id) },
      onDone = {
        _ttsSpeechEnergy.value = 0f
        _audioRmsNormalized.value = 0f
        audioOutputAnalyzer?.stopMonitoring()
        liveVoiceSessionManager?.onAiSpeakingFinished()
        _voiceState.value = VoiceState.Idle
        _ttsCompletedTick.value = _ttsCompletedTick.value + 1L
      },
      onError = { err ->
        _ttsSpeechEnergy.value = 0f
        _audioRmsNormalized.value = 0f
        audioOutputAnalyzer?.stopMonitoring()
        liveVoiceSessionManager?.onAiSpeakingFinished()
        _voiceState.value = VoiceState.Error(err, isRecoverableSilence = false)
      },
    )
  }

  fun speakWithSettings(
    messageId: String,
    text: String,
    preferences: VoicePreferences,
    settings: AppSettings,
    useCloudGeminiTts: Boolean = false,
  ) {
    if (callStateGuard?.isCallActive() == true) {
      _ttsSpeechEnergy.value = 0f
      _audioRmsNormalized.value = 0f
      _voiceState.value = VoiceState.Idle
      return
    }
    cachedAppSettings = settings

    // Priority 1: ElevenLabs Studio Neural Voice (when user configured API Key + Voice ID)
    if (elevenLabsTtsService != null && settings.isElevenLabsActive()) {
      sttGateway.stopListening()
      ttsGateway.stop()
      geminiTtsService?.stop()
      audioSmokeAnalyzer?.stopCapture()
      _ttsSpeechEnergy.value = 0.35f
      _voiceState.value = VoiceState.Speaking(messageId)
      audioOutputAnalyzer?.startMonitoring(0)
      liveVoiceSessionManager?.onAiSpeakingStarted(0)
      elevenLabsTtsService.speak(
        messageId = messageId,
        text = text,
        preferences = preferences,
        settings = settings,
        onStart = { id -> _voiceState.value = VoiceState.Speaking(id) },
        onProgress = { clamped ->
          _ttsSpeechEnergy.value = clamped
          audioOutputAnalyzer?.onPlaybackAmplitudeSample(clamped)
          if (clamped > 0f) {
            _audioRmsNormalized.value = clamped
            liveVoiceSessionManager?.onAiSpeakingAmplitude(clamped)
          }
        },
        onDone = {
          _ttsSpeechEnergy.value = 0f
          _audioRmsNormalized.value = 0f
          audioOutputAnalyzer?.stopMonitoring()
          liveVoiceSessionManager?.onAiSpeakingFinished()
          _voiceState.value = VoiceState.Idle
          _ttsCompletedTick.value = _ttsCompletedTick.value + 1L
        },
        onError = { _ ->
          // Graceful fallback to Gemini Cloud Neural TTS, then Google Neural Android TTS
          speakWithGeminiOrAndroidInternal(messageId, text, preferences, settings, useCloudGeminiTts)
        },
      )
      return
    }

    speakWithGeminiOrAndroidInternal(messageId, text, preferences, settings, useCloudGeminiTts)
  }

  private fun speakWithGeminiOrAndroidInternal(
    messageId: String,
    text: String,
    preferences: VoicePreferences,
    settings: AppSettings,
    useCloudGeminiTts: Boolean,
  ) {
    if (!useCloudGeminiTts || geminiTtsService == null) {
      speakWithAndroidTtsInternal(messageId, text, preferences)
      return
    }
    sttGateway.stopListening()
    ttsGateway.stop()
    elevenLabsTtsService?.stop()
    audioSmokeAnalyzer?.stopCapture()
    _ttsSpeechEnergy.value = 0.35f
    _voiceState.value = VoiceState.Speaking(messageId)
    audioOutputAnalyzer?.startMonitoring(0)
    liveVoiceSessionManager?.onAiSpeakingStarted(0)
    geminiTtsService.speak(
      messageId = messageId,
      text = text,
      preferences = preferences,
      settings = settings,
      onStart = { id -> _voiceState.value = VoiceState.Speaking(id) },
      onProgress = { clamped ->
        _ttsSpeechEnergy.value = clamped
        audioOutputAnalyzer?.onPlaybackAmplitudeSample(clamped)
        if (clamped > 0f) {
          _audioRmsNormalized.value = clamped
          liveVoiceSessionManager?.onAiSpeakingAmplitude(clamped)
        }
      },
      onDone = {
        _ttsSpeechEnergy.value = 0f
        _audioRmsNormalized.value = 0f
        audioOutputAnalyzer?.stopMonitoring()
        liveVoiceSessionManager?.onAiSpeakingFinished()
        _voiceState.value = VoiceState.Idle
        _ttsCompletedTick.value = _ttsCompletedTick.value + 1L
      },
      onError = { _ ->
        // Seamless automatic fallback to high-quality Google Neural/Network Android TTS
        speakWithAndroidTtsInternal(messageId, text, preferences)
      },
    )
  }

  fun previewVoiceWithSettings(preferences: VoicePreferences, settings: AppSettings) {
    val sampleText =
      when (preferences.preferredLanguage) {
        ResponseLanguage.BENGALI,
        ResponseLanguage.BENGALI_IN,
        ResponseLanguage.BENGALI_BD ->
          "নমস্কার, আমি মৌসুমী। আপনার পছন্দের প্রাকৃতিক কণ্ঠস্বরে কথা বলছি।"
        ResponseLanguage.HINDI,
        ResponseLanguage.HINDI_IN ->
          "नमस्ते, मैं मौसमी हूँ। आपकी चुनी हुई आवाज़ का पूर्वावलोकन चल रहा है।"
        else ->
          "Hello, I am Mousomi. This is a natural voice preview using your active voice engine."
      }
    speakWithSettings(
      messageId = "voice_preview",
      text = sampleText,
      preferences = preferences,
      settings = settings,
      useCloudGeminiTts =
        settings.geminiApiKey.isNotBlank() &&
          !settings.selectedTtsModelId.equals("android_tts", ignoreCase = true),
    )
  }

  /**
   * Plays custom sample text strictly through ElevenLabs (without silently falling back to Android TTS),
   * reporting exact connection, playback, amplitude, and error states for the Settings Voice Preview dialog.
   */
  fun previewElevenLabsDirect(
    sampleText: String,
    preferences: VoicePreferences,
    settings: AppSettings,
    onStarted: () -> Unit,
    onDone: () -> Unit,
    onError: (String) -> Unit,
  ) {
    val service = elevenLabsTtsService
    if (service == null) {
      onError("ElevenLabs voice service is unavailable.")
      return
    }
    if (!settings.isElevenLabsActive()) {
      onError("Enter both an ElevenLabs API Key and a valid Voice ID to test.")
      return
    }
    val cleanSample = sampleText.trim()
    if (cleanSample.isBlank()) {
      onError("Enter some sample text to preview.")
      return
    }
    sttGateway.stopListening()
    ttsGateway.stop()
    geminiTtsService?.stop()
    audioSmokeAnalyzer?.stopCapture()
    _ttsSpeechEnergy.value = 0.25f
    _voiceState.value = VoiceState.Speaking("elevenlabs_preview")
    audioOutputAnalyzer?.startMonitoring(0)

    service.speak(
      messageId = "elevenlabs_preview",
      text = cleanSample,
      preferences = preferences,
      settings = settings,
      onStart = {
        _voiceState.value = VoiceState.Speaking("elevenlabs_preview")
        onStarted()
      },
      onProgress = { clamped ->
        _ttsSpeechEnergy.value = clamped
        audioOutputAnalyzer?.onPlaybackAmplitudeSample(clamped)
        if (clamped > 0f) {
          _audioRmsNormalized.value = clamped
        }
      },
      onDone = {
        _ttsSpeechEnergy.value = 0f
        _audioRmsNormalized.value = 0f
        audioOutputAnalyzer?.stopMonitoring()
        _voiceState.value = VoiceState.Idle
        onDone()
      },
      onError = { err ->
        _ttsSpeechEnergy.value = 0f
        _audioRmsNormalized.value = 0f
        audioOutputAnalyzer?.stopMonitoring()
        _voiceState.value = VoiceState.Idle
        onError(err)
      },
    )
  }

  fun stopSpeaking() {
    elevenLabsTtsService?.stop()
    geminiTtsService?.stop()
    ttsGateway.stop()
    audioOutputAnalyzer?.stopMonitoring()
    liveVoiceSessionManager?.onAiSpeakingFinished()
    _ttsSpeechEnergy.value = 0f
    _audioRmsNormalized.value = 0f
    _voiceState.value = VoiceState.Idle
  }

  fun getAvailableVoices(preferredLanguage: ResponseLanguage? = null): List<VoiceOptionInfo> =
    ttsGateway.getAvailableVoices(preferredLanguage)

  fun previewVoice(preferences: VoicePreferences) {
    val sampleText =
      when (preferences.preferredLanguage) {
        ResponseLanguage.BENGALI,
        ResponseLanguage.BENGALI_IN,
        ResponseLanguage.BENGALI_BD ->
          "নমস্কার, আমি মৌসুমী। আপনার পছন্দ অনুযায়ী আমার কণ্ঠস্বর পরীক্ষা করা হচ্ছে।"
        ResponseLanguage.HINDI,
        ResponseLanguage.HINDI_IN ->
          "नमस्ते, मैं मौसमी हूँ। आपकी चुनी हुई आवाज़ का पूर्वावलोकन चल रहा है।"
        else ->
          "Hello, I am Mousomi. This is a preview of your selected voice and speech rate."
      }
    speakResponse("voice_preview", sampleText, preferences)
  }

  fun playActivationChime(preferences: VoicePreferences) {
    if (!preferences.activationSoundEnabled) return
    val ok =
      runCatching {
        val sampleRate = 24_000
        val durationSec = 0.44
        val count = (sampleRate * durationSec).toInt()
        val samples = ShortArray(count)
        // Sparkling futuristic 4-step ascending harmonic chord ("Jhakanaaka" startup signature)
        val notesHz = doubleArrayOf(523.25, 659.25, 783.99, 1046.50) // C5 -> E5 -> G5 -> C6
        val harmonicHz = doubleArrayOf(1046.50, 1318.51, 1567.98, 2093.00)
        for (i in 0 until count) {
          val t = i.toDouble() / sampleRate
          var mix = 0.0
          // Warm bass bloom underneath the opening note
          val bassEnv = (t / 0.014).coerceAtMost(1.0) * exp(-t * 9.5)
          mix += 0.24 * bassEnv * sin(2.0 * PI * 261.63 * t)

          for (n in notesHz.indices) {
            val onset = n * 0.055
            if (t >= onset) {
              val nt = t - onset
              val env = (nt / 0.008).coerceAtMost(1.0) * exp(-nt * if (n == notesHz.lastIndex) 7.2 else 11.5)
              val fundamental = sin(2.0 * PI * notesHz[n] * nt)
              val overtone = 0.42 * sin(2.0 * PI * harmonicHz[n] * nt)
              val shimmer = if (n >= 2) 0.16 * sin(2.0 * PI * (harmonicHz[n] * 1.5) * nt) else 0.0
              mix += env * (0.42 * fundamental + overtone + shimmer)
            }
          }
          val masterFadeOut = if (t > 0.36) ((0.44 - t) / 0.08).coerceIn(0.0, 1.0) else 1.0
          samples[i] = (mix * masterFadeOut * 11_500.0).toInt().coerceIn(-32_767, 32_767).toShort()
        }
        val track =
          AudioTrack.Builder()
            .setAudioAttributes(
              AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ASSISTANT)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            )
            .setAudioFormat(
              AudioFormat.Builder()
                .setSampleRate(sampleRate)
                .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                .build()
            )
            .setBufferSizeInBytes(samples.size * 2)
            .setTransferMode(AudioTrack.MODE_STATIC)
            .build()
        track.write(samples, 0, samples.size)
        track.play()
        Handler(Looper.getMainLooper()).postDelayed({ runCatching { track.stop(); track.release() } }, 540L)
        true
      }.getOrDefault(false)
    if (!ok) {
      runCatching {
        val tg = ToneGenerator(AudioManager.STREAM_MUSIC, 55)
        tg.startTone(ToneGenerator.TONE_PROP_BEEP2, 160)
        Handler(Looper.getMainLooper()).postDelayed({ runCatching { tg.release() } }, 240L)
      }
    }
  }

  fun resetState() {
    audioSmokeAnalyzer?.stopCapture()
    audioOutputAnalyzer?.stopMonitoring()
    _ttsSpeechEnergy.value = 0f
    _audioRmsNormalized.value = 0f
    _voiceState.value = VoiceState.Idle
  }

  fun release() {
    audioSmokeAnalyzer?.release()
    audioOutputAnalyzer?.stopMonitoring()
    elevenLabsTtsService?.stop()
    geminiTtsService?.stop()
    sttGateway.release()
    ttsGateway.release()
  }
}
