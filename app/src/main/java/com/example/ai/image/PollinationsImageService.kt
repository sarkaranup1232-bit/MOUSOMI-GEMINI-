package com.example.ai.image

import com.example.ai.provider.api.GeminiApiService
import com.example.ai.provider.dto.GeminiContent
import com.example.ai.provider.dto.GeminiGenerateRequest
import com.example.ai.provider.dto.GeminiGenerationConfig
import com.example.ai.provider.dto.GeminiPart
import com.example.data.repository.UsageAndCostTracker
import com.example.domain.model.AppSettings
import com.example.domain.model.GeneratedImageResult
import com.example.domain.model.ImageGenerationStatus
import com.example.domain.model.ImageProcessingSource
import com.example.domain.model.ProviderType
import com.example.domain.model.VerifiedModelCatalog
import java.io.IOException
import java.net.URLEncoder
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request

enum class PollinationsAspectRatio(
  val label: String,
  val widthPx: Int,
  val heightPx: Int,
) {
  SQUARE_1_1("1:1 Square", 1024, 1024),
  PORTRAIT_3_4("3:4 Portrait", 768, 1024),
  PORTRAIT_9_16("9:16 Story", 768, 1344),
  LANDSCAPE_4_3("4:3 Classic", 1024, 768),
  LANDSCAPE_16_9("16:9 Wide", 1344, 768);

  companion object {
    fun fromLabel(label: String): PollinationsAspectRatio =
      entries.firstOrNull { it.label.equals(label.trim(), ignoreCase = true) } ?: SQUARE_1_1
  }
}

@Singleton
class PollinationsImageService @Inject constructor(
  private val okHttpClient: OkHttpClient,
  private val geminiApiService: GeminiApiService,
  private val storageManager: ImageStorageManager,
  private val usageTracker: UsageAndCostTracker? = null,
) {

  fun buildImageUrl(
    prompt: String,
    width: Int = PollinationsAspectRatio.SQUARE_1_1.widthPx,
    height: Int = PollinationsAspectRatio.SQUARE_1_1.heightPx,
    seed: Long? = null,
    model: String = "flux",
    nologo: Boolean = true,
  ): String {
    val cleanPrompt = prompt.trim().ifBlank { "Creative studio artwork" }
    val encodedPrompt = URLEncoder.encode(cleanPrompt, "UTF-8").replace("+", "%20")
    val safeW = width.coerceIn(256, 2048)
    val safeH = height.coerceIn(256, 2048)
    val seedQuery = if (seed != null) "&seed=$seed" else ""
    return "https://image.pollinations.ai/prompt/$encodedPrompt?width=$safeW&height=$safeH&model=$model&nologo=$nologo$seedQuery"
  }

  suspend fun generateImage(
    prompt: String,
    width: Int = PollinationsAspectRatio.SQUARE_1_1.widthPx,
    height: Int = PollinationsAspectRatio.SQUARE_1_1.heightPx,
    seed: Long? = null,
    enhancePromptEnabled: Boolean = false,
    settings: AppSettings = AppSettings(),
    parentMediaId: String? = null,
    rootMediaId: String? = null,
    nextVersionNumber: Int = 1,
    editInstruction: String? = null,
    onStage: suspend (ImageGenerationStatus) -> Unit = {},
  ): Result<GeneratedImageResult> =
    runCatching {
      val trimmed = prompt.trim()
      require(trimmed.isNotBlank()) { "Please enter an image prompt first." }

      val effectivePrompt =
        if (enhancePromptEnabled && settings.geminiApiKey.isNotBlank()) {
          enhancePromptSafe(trimmed, settings)
        } else {
          trimmed
        }

      onStage(ImageGenerationStatus.GENERATING)
      val url = buildImageUrl(
        prompt = effectivePrompt,
        width = width,
        height = height,
        seed = seed,
      )

      val (httpCode, contentType, bytes) =
        withContext(Dispatchers.IO) {
          val req = Request.Builder().url(url).get().build()
          okHttpClient.newCall(req).execute().use { resp ->
            val code = resp.code
            val body = resp.body
            val cType = body?.contentType()?.toString().orEmpty()
            val raw = body?.bytes() ?: ByteArray(0)
            if (!resp.isSuccessful) {
              throw IOException("Pollinations.ai returned HTTP $code.")
            }
            Triple(code, cType, raw)
          }
        }

      onStage(ImageGenerationStatus.DOWNLOADING_IMAGE)
      if (bytes.isEmpty()) {
        throw IOException("Pollinations.ai returned an empty response.")
      }
      val normalizedType = contentType.lowercase()
      val prefix = bytes.take(64).toByteArray().decodeToString().trimStart().lowercase()
      if (
        normalizedType.contains("text/html") ||
        normalizedType.contains("application/json") ||
        prefix.startsWith("<!doctype") ||
        prefix.startsWith("<html") ||
        prefix.startsWith("{")
      ) {
        throw IOException("Pollinations.ai returned non-image content ($contentType).")
      }

      onStage(ImageGenerationStatus.VALIDATING_RESULT)
      val mimeHint =
        when {
          normalizedType.contains("jpeg") || normalizedType.contains("jpg") -> "image/jpeg"
          normalizedType.contains("webp") -> "image/webp"
          else -> "image/png"
        }
      val mediaId = "img_${UUID.randomUUID()}"
      val resolvedRootId = rootMediaId ?: mediaId
      val saved = storageManager.saveGeneratedBytes(mediaId, bytes, mimeHint)

      usageTracker?.recordSuccess(
        provider = ProviderType.GEMINI,
        modelId = VerifiedModelCatalog.POLLINATIONS_FLUX_ID,
        operationType = "IMAGE_GEN",
        imageCount = 1,
        httpStatusCode = httpCode,
      )

      GeneratedImageResult(
        mediaId = mediaId,
        rootMediaId = resolvedRootId,
        parentMediaId = parentMediaId,
        versionNumber = nextVersionNumber,
        prompt = effectivePrompt,
        editInstruction = editInstruction,
        filePath = saved.filePath,
        mimeType = saved.mimeType,
        width = saved.width,
        height = saved.height,
        providerModel = "pollinations:flux",
        captionText = "Generated via Pollinations.ai Flux Studio",
        status = ImageGenerationStatus.COMPLETED,
        sourceBadge = "Pollinations Flux (Free)",
        executionSource = ImageProcessingSource.CLOUD_AI_GENERATION,
        hasTransparency = saved.hasTransparency,
      )
    }.onFailure { err ->
      usageTracker?.recordError(
        provider = ProviderType.GEMINI,
        modelId = VerifiedModelCatalog.POLLINATIONS_FLUX_ID,
        operationType = "IMAGE_GEN",
        httpStatusCode = null,
        errorMessage = err.localizedMessage ?: "Pollinations generation failed",
      )
    }

  private suspend fun enhancePromptSafe(raw: String, settings: AppSettings): String {
    val apiKey = settings.geminiApiKey.trim()
    if (apiKey.isBlank()) return raw
    return runCatching {
      val model =
        settings.hydrogenBackingModelId.ifBlank { VerifiedModelCatalog.DEFAULT_HYDROGEN_BACKING_MODEL_ID }
      val resp =
        geminiApiService.generateContent(
          model = model,
          apiKey = apiKey,
          request =
            GeminiGenerateRequest(
              contents =
                listOf(
                  GeminiContent(
                    role = "user",
                    parts =
                      listOf(
                        GeminiPart(
                          text =
                            "Rewrite this into one concise, vivid visual image generation prompt (lighting, composition, textures, under 60 words). Return only the prompt text:\n$raw"
                        )
                      ),
                  )
                ),
              generationConfig = GeminiGenerationConfig(temperature = 0.45),
            ),
        )
      resp.body()
        ?.candidates
        ?.firstOrNull()
        ?.content
        ?.parts
        ?.mapNotNull { it.text }
        ?.joinToString(" ")
        ?.trim()
        ?.takeIf { it.isNotBlank() }
        ?: raw
    }.getOrDefault(raw)
  }
}
