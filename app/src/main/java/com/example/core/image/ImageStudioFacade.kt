package com.example.core.image

import android.net.Uri
import com.example.ai.image.BatchImageProcessor
import com.example.ai.image.ImageGenerationEvent
import com.example.ai.image.ImageGenerationProvider
import com.example.ai.image.ImageGenerationRequest
import com.example.ai.image.ImageStorageManager
import com.example.ai.image.PollinationsAspectRatio
import com.example.ai.provider.api.GeminiApiService
import com.example.ai.provider.dto.GeminiContent
import com.example.ai.provider.dto.GeminiGenerateRequest
import com.example.ai.provider.dto.GeminiGenerationConfig
import com.example.ai.provider.dto.GeminiPart
import com.example.domain.model.AppSettings
import com.example.domain.model.EditExecutionTarget
import com.example.domain.model.EditPlan
import com.example.domain.model.GeneratedImageResult
import com.example.domain.model.ImageEditFeatureType
import com.example.domain.model.ImageGenerationStatus
import com.example.domain.model.ImageProcessingSource
import com.example.domain.model.PosterDesignSpec
import com.example.domain.model.PosterFontChoice
import com.example.domain.model.PosterTextLayer
import com.example.domain.model.ProcessedImagePayload
import com.example.domain.model.VerifiedModelCatalog
import com.example.ui.model.ImageStudioUiState
import java.io.File
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ImageStudioFacade @Inject constructor(
  val localEditor: LocalPhotoEditorEngine,
  val posterCompositor: BengaliPosterCompositor,
  val visionPlanner: VisionEditPlanner,
  val imageGenerationProvider: ImageGenerationProvider,
  val imageProcessor: ImageProcessor,
  val storageManager: ImageStorageManager,
  val batchProcessor: BatchImageProcessor,
  private val geminiApiService: GeminiApiService,
) {

  suspend fun enhancePrompt(rawPrompt: String, settings: AppSettings): String {
    val clean = rawPrompt.trim()
    if (clean.isBlank()) return rawPrompt
    val apiKey = settings.geminiApiKey.trim()
    if (apiKey.isNotBlank()) {
      val expanded =
        runCatching {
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
                                "Expand this idea into a rich, detailed image generation prompt with lighting, lens, mood, and texture (max 65 words). Output ONLY the prompt:\n$clean"
                            )
                          ),
                      )
                    ),
                  generationConfig = GeminiGenerationConfig(temperature = 0.5),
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
        }.getOrNull()
      if (!expanded.isNullOrBlank()) return expanded
    }
    return "$clean, ultra-detailed studio lighting, crisp textures, balanced cinematic composition"
  }

  suspend fun generateTextToImage(
    state: ImageStudioUiState,
    settings: AppSettings,
    overrideSeed: Long? = null,
    paidImageConfirmedByUser: Boolean = false,
    onStage: suspend (ImageGenerationStatus) -> Unit = {},
  ): Result<GeneratedImageResult> {
    val ratio = PollinationsAspectRatio.fromLabel(state.aspectRatioLabel)
    val seed = overrideSeed ?: state.seedText.trim().toLongOrNull()
    val prompt = state.promptInput.trim().ifBlank { "Creative studio artwork" }
    val request =
      ImageGenerationRequest(
        prompt = prompt,
        settings = settings,
        featureType = ImageEditFeatureType.TEXT_TO_IMAGE,
        aspectWidth = ratio.widthPx,
        aspectHeight = ratio.heightPx,
        seed = seed,
        enhancePrompt = state.enhancePromptEnabled,
        qualityPreset = state.qualityPreset,
        paidImageConfirmedByUser = paidImageConfirmedByUser,
      )
    return collectGeneration(request, onStage)
  }

  suspend fun runPhotoEnhance(state: ImageStudioUiState): Result<File> {
    val src = state.sourceUriOrPath?.takeIf { it.isNotBlank() }
      ?: return Result.failure(IllegalArgumentException("Select a source photo first."))
    return localEditor.applyAdjustments(
      sourceUriOrPath = src,
      params = state.adjustments,
      rotateDegrees = state.rotateDegrees,
      flipHorizontal = state.flipHorizontal,
    )
  }

  suspend fun runPhotoToSketch(
    state: ImageStudioUiState,
    charcoalMode: Boolean = false,
  ): Result<File> {
    val src = state.sourceUriOrPath?.takeIf { it.isNotBlank() }
      ?: return Result.failure(IllegalArgumentException("Select a source photo first."))
    return localEditor.convertToSketch(
      sourceUriOrPath = src,
      charcoalMode = charcoalMode,
    )
  }

  suspend fun runSubjectIsolation(state: ImageStudioUiState): Result<LocalCutoutResult> {
    val src = state.sourceUriOrPath?.takeIf { it.isNotBlank() }
      ?: return Result.failure(IllegalArgumentException("Select a portrait or subject photo first."))
    val bokeh =
      if (state.activeFeature == ImageEditFeatureType.PORTRAIT_EDIT) state.portraitBokehAmount
      else 0f
    return localEditor.processSubjectIsolation(
      sourceUriOrPath = src,
      style = state.backgroundStyle,
      edgeFeatherPx = state.edgeFeatherPx,
      portraitBokehAmount = bokeh,
      customBackgroundUriOrPath = state.customBackdropUri,
    )
  }

  suspend fun runObjectMaskInpaint(
    state: ImageStudioUiState,
    settings: AppSettings,
    paidImageConfirmedByUser: Boolean = false,
    onStage: suspend (ImageGenerationStatus) -> Unit = {},
  ): Result<GeneratedImageResult> {
    val srcPath = state.sourceUriOrPath?.takeIf { it.isNotBlank() }
      ?: return Result.failure(IllegalArgumentException("Select a photo first."))
    val sourcePayload =
      loadPayload(srcPath)
        ?: return Result.failure(IllegalStateException("Unable to decode selected photo."))
    val maskPayload =
      localEditor.renderMaskPngPayload(
        brushPaths = state.maskPaths,
        brushRadiusNorm = state.maskBrushRadiusNorm,
        targetWidth = sourcePayload.width,
        targetHeight = sourcePayload.height,
      ).getOrElse { return Result.failure(it) }

    val prompt = state.promptInput.trim().ifBlank { "Cleanly remove the masked object and reconstruct background naturally" }
    val request =
      ImageGenerationRequest(
        prompt = prompt,
        settings = settings,
        sourceImage = sourcePayload,
        regionOverlayImage = maskPayload,
        requiresMaskInpainting = true,
        featureType = ImageEditFeatureType.OBJECT_REMOVE_REPLACE,
        aspectWidth = sourcePayload.width,
        aspectHeight = sourcePayload.height,
        qualityPreset = state.qualityPreset,
        paidImageConfirmedByUser = paidImageConfirmedByUser,
      )
    return collectGeneration(request, onStage).map { res ->
      res.copy(beforeFilePath = srcPath)
    }
  }

  suspend fun runCreativeEditOrPlan(
    state: ImageStudioUiState,
    settings: AppSettings,
    paidImageConfirmedByUser: Boolean = false,
    onStage: suspend (ImageGenerationStatus) -> Unit = {},
  ): Pair<EditPlan, Result<GeneratedImageResult>> {
    val srcPath = state.sourceUriOrPath?.takeIf { it.isNotBlank() }
    val sourcePayload = srcPath?.let { loadPayload(it) }
    val instruction = state.promptInput.trim().ifBlank { "Enhance colors and artistic clarity" }
    val plan = visionPlanner.planEdit(instruction, sourcePayload, settings)

    val result: Result<GeneratedImageResult> =
      when (plan.executionTarget) {
        EditExecutionTarget.LOCAL_BITMAP -> {
          if (srcPath == null) {
            Result.failure(IllegalArgumentException("Select a photo first."))
          } else {
            localEditor.applyAdjustments(
              sourceUriOrPath = srcPath,
              params = plan.suggestedAdjustments,
              rotateDegrees = state.rotateDegrees,
              flipHorizontal = state.flipHorizontal,
            ).map { file ->
              wrapLocalFileAsResult(
                file = file,
                prompt = instruction,
                beforePath = srcPath,
                sourceBadge = ImageProcessingSource.LOCAL_EDITING.badgeLabel,
                execSource = ImageProcessingSource.LOCAL_EDITING,
                hasTransparency = false,
              )
            }
          }
        }
        EditExecutionTarget.LOCAL_PORTRAIT_OR_CUTOUT -> {
          if (srcPath == null) {
            Result.failure(IllegalArgumentException("Select a photo first."))
          } else {
            localEditor.processSubjectIsolation(
              sourceUriOrPath = srcPath,
              style = state.backgroundStyle,
              edgeFeatherPx = state.edgeFeatherPx,
              portraitBokehAmount = state.portraitBokehAmount,
              customBackgroundUriOrPath = state.customBackdropUri,
            ).map { cutout ->
              wrapLocalFileAsResult(
                file = File(cutout.outputFilePath),
                prompt = instruction,
                beforePath = srcPath,
                sourceBadge =
                  if (cutout.usedMlKitSegmentation) "ML Kit Subject AI (On-Device)"
                  else ImageProcessingSource.LOCAL_EDITING.badgeLabel,
                execSource = ImageProcessingSource.LOCAL_EDITING,
                hasTransparency = cutout.hasTransparency,
                width = cutout.width,
                height = cutout.height,
              )
            }
          }
        }
        EditExecutionTarget.LOCAL_POSTER_COMPOSITOR -> {
          val text = plan.extractedPosterText.ifBlank { instruction }
          val spec =
            PosterDesignSpec(
              aspectRatio = state.posterSpec.aspectRatio,
              template = state.posterSpec.template,
              backgroundPhotoPath = srcPath ?: state.posterSpec.backgroundPhotoPath,
              layers =
                listOf(
                  PosterTextLayer(
                    id = "planned_headline",
                    text = text,
                    fontChoice =
                      if (text.any { it in '\u0980'..'\u09FF' }) PosterFontChoice.NOTO_SANS_BENGALI
                      else PosterFontChoice.OUTFIT_CLEAN,
                  )
                ),
            )
          posterCompositor.renderPoster(spec).map { file ->
            wrapLocalFileAsResult(
              file = file,
              prompt = instruction,
              beforePath = srcPath,
              sourceBadge = ImageProcessingSource.LOCAL_TEXT_COMPOSITING.badgeLabel,
              execSource = ImageProcessingSource.LOCAL_TEXT_COMPOSITING,
              hasTransparency = false,
            )
          }
        }
        EditExecutionTarget.CLOUD_AI_INPAINT_MASK -> {
          runObjectMaskInpaint(state, settings, paidImageConfirmedByUser, onStage)
        }
        EditExecutionTarget.CLOUD_AI_EDIT,
        EditExecutionTarget.CLOUD_AI_GENERATE -> {
          val ratio = PollinationsAspectRatio.fromLabel(state.aspectRatioLabel)
          val req =
            ImageGenerationRequest(
              prompt = plan.suggestedPrompt.ifBlank { instruction },
              settings = settings,
              sourceImage = sourcePayload,
              featureType =
                if (sourcePayload != null) ImageEditFeatureType.CREATIVE_AI_EDIT
                else ImageEditFeatureType.TEXT_TO_IMAGE,
              aspectWidth = sourcePayload?.width ?: ratio.widthPx,
              aspectHeight = sourcePayload?.height ?: ratio.heightPx,
              enhancePrompt = state.enhancePromptEnabled,
              qualityPreset = state.qualityPreset,
              paidImageConfirmedByUser = paidImageConfirmedByUser,
            )
          collectGeneration(req, onStage).map { res ->
            res.copy(beforeFilePath = srcPath ?: res.beforeFilePath)
          }
        }
      }

    return plan to result
  }

  suspend fun renderPoster(state: ImageStudioUiState): Result<File> =
    posterCompositor.renderPoster(state.posterSpec)

  suspend fun createGridCollage(uris: List<String>): Result<File> =
    localEditor.createGridCollage(uris)

  suspend fun saveToGallery(
    filePath: String,
    title: String,
    hasTransparency: Boolean = false,
  ): Result<String> =
    storageManager.saveToGallery(
      filePath = filePath,
      displayTitle = title,
      preserveTransparency = hasTransparency,
    ).map { "Saved to Pictures/Mousomi AI" }

  fun getShareableUri(filePath: String): Uri =
    storageManager.getShareableContentUri(filePath)

  private suspend fun collectGeneration(
    request: ImageGenerationRequest,
    onStage: suspend (ImageGenerationStatus) -> Unit,
  ): Result<GeneratedImageResult> {
    var outcome: Result<GeneratedImageResult> =
      Result.failure(IllegalStateException("Image generation did not produce a result."))
    imageGenerationProvider.generateOrEdit(request).collect { event ->
      when (event) {
        is ImageGenerationEvent.Stage -> onStage(event.status)
        is ImageGenerationEvent.Success -> outcome = Result.success(event.result)
        is ImageGenerationEvent.Failure ->
          outcome = Result.failure(IllegalStateException(event.message))
      }
    }
    return outcome
  }

  private suspend fun loadPayload(uriOrPath: String): ProcessedImagePayload? {
    val bmp = localEditor.decodeSafeBitmap(uriOrPath, maxDimensionPx = 1280) ?: return null
    return runCatching {
      imageProcessor.compressBitmapPublic(
        uriString = uriOrPath,
        bitmap = bmp,
        maxDimensionPx = 1280,
        maxBytes = 1_500_000,
      )
    }.getOrNull()
  }

  private fun wrapLocalFileAsResult(
    file: File,
    prompt: String,
    beforePath: String?,
    sourceBadge: String,
    execSource: ImageProcessingSource,
    hasTransparency: Boolean,
    width: Int = 1080,
    height: Int = 1080,
  ): GeneratedImageResult {
    val mediaId = "studio_${UUID.randomUUID()}"
    return GeneratedImageResult(
      mediaId = mediaId,
      rootMediaId = mediaId,
      versionNumber = 1,
      prompt = prompt,
      filePath = file.absolutePath,
      mimeType = "image/png",
      width = width,
      height = height,
      providerModel = "on-device:studio",
      captionText = prompt,
      status = ImageGenerationStatus.COMPLETED,
      sourceBadge = sourceBadge,
      executionSource = execSource,
      beforeFilePath = beforePath,
      hasTransparency = hasTransparency,
    )
  }
}
