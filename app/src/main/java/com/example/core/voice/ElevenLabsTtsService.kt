package com.example.core.voice

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import com.example.domain.model.AppSettings
import com.example.domain.model.VoicePreferences
import java.io.IOException
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.sqrt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

data class ElevenLabsVerificationResult(
  val success: Boolean,
  val voiceName: String = "",
  val message: String = "",
)

/**
 * Studio-grade ElevenLabs Neural Streaming Voice Engine:
 * - Uses `POST https://api.elevenlabs.io/v1/text-to-speech/{voice_id}/stream?output_format=pcm_24000`
 * - Streams 24kHz 16-bit PCM directly into Android [AudioTrack] for ultra-low latency natural human speech
 * - Supports `eleven_multilingual_v2` (rich Bengali, Hindi, English human voice) and `eleven_flash_v2_5`
 * - Computes live PCM RMS amplitude per chunk so the Pure Smoke Orb rises and falls smoothly with speech
 * - Validates Voice ID format strictly before constructing the endpoint URL (never logs API keys)
 */
@Singleton
class ElevenLabsTtsService @Inject constructor() {
  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
  private val json = Json { ignoreUnknownKeys = true }

  private val httpClient: OkHttpClient =
    OkHttpClient.Builder()
      .connectTimeout(15, TimeUnit.SECONDS)
      .readTimeout(45, TimeUnit.SECONDS)
      .writeTimeout(15, TimeUnit.SECONDS)
      .build()

  private var activeJob: Job? = null
  @Volatile private var activeTrack: AudioTrack? = null

  suspend fun verifyVoiceCredentials(
    apiKey: String,
    voiceId: String,
  ): ElevenLabsVerificationResult =
    withContext(Dispatchers.IO) {
      val cleanKey = apiKey.trim()
      val cleanVoiceId = sanitizeVoiceId(voiceId)
      if (cleanKey.isBlank()) {
        return@withContext ElevenLabsVerificationResult(false, "", "Please enter your ElevenLabs API Key.")
      }
      if (cleanVoiceId.isBlank()) {
        return@withContext ElevenLabsVerificationResult(
          false,
          "",
          "Please enter a valid ElevenLabs Voice ID (letters & numbers only).",
        )
      }

      val request =
        Request.Builder()
          .url("$BASE_URL/v1/voices/$cleanVoiceId")
          .get()
          .addHeader("xi-api-key", cleanKey)
          .addHeader("Accept", "application/json")
          .build()

      try {
        httpClient.newCall(request).execute().use { response ->
          val bodyStr = response.body?.string().orEmpty()
          if (!response.isSuccessful) {
            val detail = parseElevenLabsError(bodyStr, response.code)
            return@withContext ElevenLabsVerificationResult(false, "", detail)
          }
          val obj = runCatching { json.parseToJsonElement(bodyStr) as? JsonObject }.getOrNull()
          val voiceName = obj?.get("name")?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
            .ifBlank { "Custom ElevenLabs Voice" }
          ElevenLabsVerificationResult(
            success = true,
            voiceName = voiceName,
            message = "ElevenLabs voice \"$voiceName\" activated across the entire app!",
          )
        }
      } catch (ce: CancellationException) {
        throw ce
      } catch (e: IOException) {
        ElevenLabsVerificationResult(false, "", "Network error connecting to ElevenLabs: ${e.message ?: "offline"}")
      } catch (t: Throwable) {
        ElevenLabsVerificationResult(false, "", "ElevenLabs verification failed: ${t.localizedMessage ?: "unknown error"}")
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
    val apiKey = settings.elevenLabsApiKey.trim()
    val voiceId = sanitizeVoiceId(settings.elevenLabsVoiceId)
    val cleanText = SpeechTextSanitizer.sanitizeForSpeech(text)

    if (apiKey.isBlank() || voiceId.isBlank()) {
      onError("ElevenLabs API Key and Voice ID are required.")
      return
    }
    if (cleanText.isBlank()) {
      onDone()
      return
    }

    val modelId =
      settings.elevenLabsModelId
        .trim()
        .takeIf { it in SUPPORTED_MODELS }
        ?: DEFAULT_MODEL_ID

    activeJob =
      scope.launch {
        try {
          val payloadJson =
            buildJsonObject {
              put("text", cleanText.take(MAX_CHARS_PER_UTTERANCE))
              put("model_id", modelId)
              putJsonObject("voice_settings") {
                put("stability", 0.48)
                put("similarity_boost", 0.78)
                put("style", 0.22)
                put("use_speaker_boost", true)
              }
            }.toString()

          val request =
            Request.Builder()
              .url("$BASE_URL/v1/text-to-speech/$voiceId/stream?output_format=pcm_24000&optimize_streaming_latency=2")
              .post(payloadJson.toRequestBody(JSON_MEDIA_TYPE))
              .addHeader("xi-api-key", apiKey)
              .addHeader("Accept", "application/octet-stream")
              .build()

          httpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
              val errBody = response.body?.string().orEmpty()
              val detail = parseElevenLabsError(errBody, response.code)
              onProgress(0f)
              withContext(Dispatchers.Main) { onError(detail) }
              return@launch
            }

            val stream = response.body?.byteStream()
            if (stream == null) {
              onProgress(0f)
              withContext(Dispatchers.Main) { onError("ElevenLabs returned an empty audio stream.") }
              return@launch
            }

            val sampleRateHz = 24_000
            val minBuf =
              AudioTrack.getMinBufferSize(
                sampleRateHz,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
              ).coerceAtLeast(4_096)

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
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(sampleRateHz)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
                )
                .setBufferSizeInBytes(minBuf * 2)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()

            activeTrack = track
            val volume = preferences.volume.coerceIn(0.15f, 1.0f)
            runCatching { track.setVolume(volume) }
            track.play()
            withContext(Dispatchers.Main) { onStart(messageId) }

            val chunkBuffer = ByteArray(2_400) // ~50ms of 24kHz 16-bit mono PCM
            var leftoverByte: Byte? = null

            while (isActive) {
              val bytesRead = stream.read(chunkBuffer)
              if (bytesRead <= 0) break

              // Keep 16-bit PCM frame alignment even if TCP delivers odd byte counts
              val alignedBytes: ByteArray
              val alignedLen: Int
              if (leftoverByte != null) {
                val total = bytesRead + 1
                val usable = total - (total % 2)
                alignedBytes = ByteArray(usable)
                alignedBytes[0] = leftoverByte
                val copyFromBuf = (usable - 1).coerceAtMost(bytesRead)
                System.arraycopy(chunkBuffer, 0, alignedBytes, 1, copyFromBuf)
                leftoverByte = if (total % 2 == 1) chunkBuffer[bytesRead - 1] else null
                alignedLen = usable
              } else {
                val usable = bytesRead - (bytesRead % 2)
                alignedBytes = chunkBuffer
                alignedLen = usable
                leftoverByte = if (bytesRead % 2 == 1) chunkBuffer[bytesRead - 1] else null
              }

              if (alignedLen >= 2) {
                val rms = computePcm16Rms(alignedBytes, 0, alignedLen)
                onProgress(rms)
                val written = track.write(alignedBytes, 0, alignedLen)
                if (written < 0) break
              }
            }

            runCatching {
              track.stop()
              track.release()
            }
            if (activeTrack === track) {
              activeTrack = null
            }
            onProgress(0f)
            withContext(Dispatchers.Main) { onDone() }
          }
        } catch (ce: CancellationException) {
          onProgress(0f)
          throw ce
        } catch (t: Throwable) {
          onProgress(0f)
          withContext(Dispatchers.Main) {
            onError(t.localizedMessage ?: "ElevenLabs speech playback failed.")
          }
        }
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
  }

  private fun parseElevenLabsError(body: String, code: Int): String {
    val parsedMsg =
      runCatching {
        val root = json.parseToJsonElement(body) as? JsonObject
        val detail = root?.get("detail")
        when (detail) {
          is JsonObject -> detail["message"]?.jsonPrimitive?.contentOrNull
          else -> detail?.jsonPrimitive?.contentOrNull
        }
      }.getOrNull()?.trim().orEmpty()

    if (parsedMsg.isNotBlank()) return "ElevenLabs ($code): $parsedMsg"
    return when (code) {
      401 -> "ElevenLabs API Key is invalid or unauthorized (401)."
      404 -> "ElevenLabs Voice ID was not found (404). Please double-check your Voice ID."
      429 -> "ElevenLabs quota or rate limit reached (429)."
      else -> "ElevenLabs request failed with HTTP $code."
    }
  }

  companion object {
    private const val BASE_URL = "https://api.elevenlabs.io"
    private const val MAX_CHARS_PER_UTTERANCE = 2_400
    private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
    const val MODEL_MULTILINGUAL_V2 = "eleven_multilingual_v2"
    const val MODEL_FLASH_V2_5 = "eleven_flash_v2_5"
    const val MODEL_TURBO_V2_5 = "eleven_turbo_v2_5"
    const val DEFAULT_MODEL_ID = MODEL_MULTILINGUAL_V2

    val SUPPORTED_MODELS: List<String> =
      listOf(
        MODEL_MULTILINGUAL_V2,
        MODEL_FLASH_V2_5,
        MODEL_TURBO_V2_5,
      )

    /** Strict allowlist sanitization for ElevenLabs Voice IDs (blocks path traversal/injection). */
    fun sanitizeVoiceId(raw: String): String {
      val trimmed = raw.trim()
      if (trimmed.length !in 8..64) return ""
      return if (trimmed.all { it.isLetterOrDigit() || it == '_' || it == '-' }) trimmed else ""
    }

    fun computePcm16Rms(pcm: ByteArray, offset: Int, length: Int): Float {
      if (length < 2) return 0f
      var sumSq = 0.0
      var count = 0
      var i = offset
      val end = (offset + length - 1).coerceAtMost(pcm.size - 1)
      while (i < end) {
        val lo = pcm[i].toInt() and 0xFF
        val hi = pcm[i + 1].toInt()
        val sample = ((hi shl 8) or lo).toShort().toDouble() / 32768.0
        sumSq += sample * sample
        count++
        i += 2
      }
      if (count == 0) return 0f
      val rms = sqrt(sumSq / count).toFloat()
      return (rms * 3.8f).coerceIn(0.08f, 1.0f)
    }
  }
}
