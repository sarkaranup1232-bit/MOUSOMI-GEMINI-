package com.example.core.voice

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.MediaPlayer
import android.util.Base64
import com.example.ai.provider.api.GeminiApiService
import com.example.ai.provider.dto.GeminiContent
import com.example.ai.provider.dto.GeminiGenerateRequest
import com.example.ai.provider.dto.GeminiGenerationConfig
import com.example.ai.provider.dto.GeminiPart
import com.example.ai.provider.dto.GeminiPrebuiltVoiceConfigDto
import com.example.ai.provider.dto.GeminiSpeechConfigDto
import com.example.ai.provider.dto.GeminiVoiceConfigDto
import com.example.core.network.RetryPolicy
import com.example.data.repository.UsageAndCostTracker
import com.example.domain.model.AppSettings
import com.example.domain.model.ProviderType
import com.example.domain.model.VerifiedModelCatalog
import com.example.domain.model.VoiceGender
import com.example.domain.model.VoicePreferences
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.IOException
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class SynthesizedAudioPayload(
  val audioBytes: ByteArray,
  val mimeType: String,
  val sampleRateHz: Int,
  val modelId: String,
)

/**
 * Gemini Cloud Text-to-Speech client supporting:
 * - gemini-3.8-flash-tts
 * - gemini-3.8-flash-lite-tts
 * - gemini-3.1-flash-tts
 *
 * Calls `generateContent` with `responseModalities = ["AUDIO"]`.
 * Surfaces real HTTP / network / model errors rather than masking failures.
 */
@Singleton
class GeminiTtsService @Inject constructor(
  @ApplicationContext private val context: Context,
  private val geminiApiService: GeminiApiService,
  private val usageTracker: UsageAndCostTracker? = null,
) {
  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
  private var activeJob: Job? = null
  private var activeTrack: AudioTrack? = null
  private var activeMediaPlayer: MediaPlayer? = null

  suspend fun synthesizeSpeech(
    text: String,
    preferences: VoicePreferences,
    settings: AppSettings,
    modelIdOverride: String? = null,
  ): Result<SynthesizedAudioPayload> =
    withContext(Dispatchers.IO) {
      val apiKey = settings.geminiApiKey.trim()
      if (apiKey.isEmpty()) {
        return@withContext Result.failure(
          IllegalStateException("Gemini API key is required for Gemini Cloud TTS.")
        )
      }
      val cleanText = SpeechTextSanitizer.sanitizeForSpeech(text)
      if (cleanText.isBlank()) {
        return@withContext Result.failure(IllegalArgumentException("No speakable text provided."))
      }

      val rawModelId =
        (modelIdOverride ?: settings.selectedTtsModelId)
          .trim()
          .ifBlank { VerifiedModelCatalog.TTS_38_FLASH_MODEL_ID }
      val modelId = resolveLiveGeminiTtsModelId(rawModelId)
      val prebuiltVoice = preferences.resolveActiveVoicePreset().apiVoiceName
      val spokenPrompt =
        if (SpeechTextSanitizer.isBengaliScript(cleanText)) {
          "Speak naturally, warmly, and clearly in Bengali without robotic tone: $cleanText"
        } else {
          cleanText
        }

      val request =
        GeminiGenerateRequest(
          contents = listOf(GeminiContent(role = "user", parts = listOf(GeminiPart(text = spokenPrompt)))),
          generationConfig =
            GeminiGenerationConfig(
              temperature = 0.7,
              responseModalities = listOf("AUDIO"),
              speechConfig =
                GeminiSpeechConfigDto(
                  voiceConfig =
                    GeminiVoiceConfigDto(
                      prebuiltVoiceConfig = GeminiPrebuiltVoiceConfigDto(voiceName = prebuiltVoice)
                    )
                ),
            ),
        )

      try {
        val response =
          RetryPolicy.withExponentialBackoff {
            geminiApiService.generateContent(
              model = modelId,
              apiKey = apiKey,
              request = request,
            )
          }
        usageTracker?.recordRateLimitHeaders(ProviderType.GEMINI, response.headers(), response.code())

        if (!response.isSuccessful) {
          val errBody = response.errorBody()?.string()
          response.errorBody()?.close()
          val mapped = RetryPolicy.mapHttpError(response.code(), errBody, response.headers()["Retry-After"])
          usageTracker?.recordError(
            provider = ProviderType.GEMINI,
            modelId = modelId,
            operationType = "TTS",
            httpStatusCode = response.code(),
            errorMessage = mapped.message,
          )
          return@withContext Result.failure(mapped)
        }

        val body = response.body()
        val parts = body?.candidates?.firstOrNull()?.content?.parts.orEmpty()
        val audioPart =
          parts.firstOrNull { it.inlineData != null && it.inlineData.data.isNotBlank() }?.inlineData
        if (audioPart == null) {
          val textMsg = parts.mapNotNull { it.text }.joinToString(" ").trim()
          val errMsg =
            textMsg.ifBlank {
              "Gemini TTS model ($modelId) returned no audio payload."
            }
          usageTracker?.recordError(
            provider = ProviderType.GEMINI,
            modelId = modelId,
            operationType = "TTS",
            httpStatusCode = response.code(),
            errorMessage = errMsg,
          )
          return@withContext Result.failure(IllegalStateException(errMsg))
        }

        val rawBytes = Base64.decode(audioPart.data, Base64.DEFAULT)
        if (rawBytes.isEmpty()) {
          return@withContext Result.failure(IllegalStateException("Gemini TTS returned empty audio bytes."))
        }
        val sampleRate = parseSampleRate(audioPart.mimeType)
        val approxSec = (rawBytes.size / (sampleRate * 2.0)).coerceAtLeast(0.5)
        val meta = body?.usageMetadata
        usageTracker?.recordSuccess(
          provider = ProviderType.GEMINI,
          modelId = modelId,
          operationType = "TTS",
          promptTokens = meta?.promptTokenCount ?: 0,
          completionTokens = meta?.candidatesTokenCount ?: 0,
          totalTokens = meta?.totalTokenCount ?: 0,
          audioSeconds = approxSec,
          httpStatusCode = response.code(),
        )
        Result.success(
          SynthesizedAudioPayload(
            audioBytes = rawBytes,
            mimeType = audioPart.mimeType,
            sampleRateHz = sampleRate,
            modelId = modelId,
          )
        )
      } catch (e: CancellationException) {
        throw e
      } catch (e: IOException) {
        val msg = "Network error calling Gemini TTS ($modelId): ${e.message ?: "offline"}"
        usageTracker?.recordError(ProviderType.GEMINI, modelId, "TTS", null, msg)
        Result.failure(IOException(msg, e))
      } catch (t: Throwable) {
        val mapped = RetryPolicy.mapThrowable(t)
        usageTracker?.recordError(ProviderType.GEMINI, modelId, "TTS", mapped.httpStatusCode, mapped.message)
        Result.failure(mapped)
      }
    }

  fun speak(
    messageId: String,
    text: String,
    preferences: VoicePreferences,
    settings: AppSettings,
    onStart: (String) -> Unit,
    onProgress: (Float) -> Unit,
    onDone: () -> Unit,
    onError: (String) -> Unit,
  ) {
    stop()
    activeJob =
      scope.launch {
        val synthesized = synthesizeSpeech(text, preferences, settings)
        synthesized.fold(
          onSuccess = { payload ->
            withContext(Dispatchers.Main) { onStart(messageId) }
            onProgress(0.6f)
            runCatching {
              playPayload(payload, onProgress)
            }.onSuccess {
              onProgress(0f)
              withContext(Dispatchers.Main) { onDone() }
            }.onFailure { err ->
              onProgress(0f)
              withContext(Dispatchers.Main) {
                onError(err.localizedMessage ?: "Audio playback failed.")
              }
            }
          },
          onFailure = { err ->
            onProgress(0f)
            withContext(Dispatchers.Main) {
              onError(err.message ?: "Gemini TTS request failed.")
            }
          },
        )
      }
  }

  fun stop() {
    activeJob?.cancel()
    activeJob = null
    runCatching {
      activeTrack?.pause()
      activeTrack?.flush()
      activeTrack?.stop()
      activeTrack?.release()
    }
    activeTrack = null
    runCatching {
      activeMediaPlayer?.stop()
      activeMediaPlayer?.release()
    }
    activeMediaPlayer = null
  }

  private suspend fun playPayload(
    payload: SynthesizedAudioPayload,
    onProgress: (Float) -> Unit,
  ) = withContext(Dispatchers.IO) {
    val lowerMime = payload.mimeType.lowercase()
    if (lowerMime.contains("pcm") || lowerMime.contains("l16") || lowerMime.startsWith("audio/raw")) {
      val minBuf =
        AudioTrack.getMinBufferSize(
          payload.sampleRateHz,
          AudioFormat.CHANNEL_OUT_MONO,
          AudioFormat.ENCODING_PCM_16BIT,
        ).coerceAtLeast(4096)
      val track =
        AudioTrack.Builder()
          .setAudioAttributes(
            AudioAttributes.Builder()
              .setUsage(AudioAttributes.USAGE_ASSISTANT)
              .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
              .build()
          )
          .setAudioFormat(
            AudioFormat.Builder()
              .setSampleRate(payload.sampleRateHz)
              .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
              .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
              .build()
          )
          .setBufferSizeInBytes(minBuf)
          .setTransferMode(AudioTrack.MODE_STREAM)
          .build()
      activeTrack = track
      track.play()
      var offset = 0
      val chunkSize = minBuf
      while (offset < payload.audioBytes.size) {
        val len = minOf(chunkSize, payload.audioBytes.size - offset)
        val written = track.write(payload.audioBytes, offset, len)
        if (written <= 0) break
        val rms = computePcm16Rms(payload.audioBytes, offset, written)
        offset += written
        onProgress(rms)
      }
      runCatching {
        track.stop()
        track.release()
      }
      if (activeTrack == track) activeTrack = null
    } else {
      val ext = if (lowerMime.contains("wav")) "wav" else "mp3"
      val tmpFile = File(context.cacheDir, "gemini_tts_${UUID.randomUUID()}.$ext")
      tmpFile.writeBytes(payload.audioBytes)
      try {
        val latch = kotlinx.coroutines.CompletableDeferred<Unit>()
        val player = MediaPlayer().apply {
          setAudioAttributes(
            AudioAttributes.Builder()
              .setUsage(AudioAttributes.USAGE_ASSISTANT)
              .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
              .build()
          )
          setDataSource(tmpFile.absolutePath)
          setOnCompletionListener { latch.complete(Unit) }
          setOnErrorListener { _, what, extra ->
            latch.completeExceptionally(IOException("MediaPlayer error ($what/$extra)"))
            true
          }
          prepare()
          start()
        }
        activeMediaPlayer = player
        latch.await()
        runCatching { player.release() }
        if (activeMediaPlayer == player) activeMediaPlayer = null
      } finally {
        tmpFile.delete()
      }
    }
  }

  private fun computePcm16Rms(bytes: ByteArray, offset: Int, length: Int): Float {
    val sampleCount = length / 2
    if (sampleCount <= 0) return 0.35f
    var sumSq = 0.0
    var idx = offset
    val end = (offset + sampleCount * 2).coerceAtMost(bytes.size - 1)
    while (idx + 1 < end) {
      val lo = bytes[idx].toInt() and 0xFF
      val hi = bytes[idx + 1].toInt()
      val sample = ((hi shl 8) or lo).toShort().toDouble() / 32768.0
      sumSq += sample * sample
      idx += 2
    }
    val rms = kotlin.math.sqrt(sumSq / sampleCount).toFloat()
    return (rms * 3.4f).coerceIn(0.12f, 1f)
  }

  private fun resolveLiveGeminiTtsModelId(configuredModelId: String): String {
    val lower = configuredModelId.trim().lowercase()
    return when {
      lower.isBlank() ||
        lower == VerifiedModelCatalog.TTS_38_FLASH_MODEL_ID ||
        lower == VerifiedModelCatalog.TTS_38_FLASH_LITE_MODEL_ID ||
        lower == VerifiedModelCatalog.TTS_31_FLASH_MODEL_ID -> "gemini-2.5-flash-preview-tts"
      else -> configuredModelId.trim()
    }
  }

  private fun parseSampleRate(mimeType: String): Int {
    val match = Regex("rate=(\\d+)").find(mimeType)
    return match?.groupValues?.getOrNull(1)?.toIntOrNull()?.coerceIn(8_000, 48_000) ?: 24_000
  }
}
