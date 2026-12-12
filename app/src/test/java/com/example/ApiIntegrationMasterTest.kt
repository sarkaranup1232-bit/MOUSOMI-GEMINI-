package com.example

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.util.Base64
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.ai.image.CompositeImageGenerationProvider
import com.example.ai.image.ImageGenerationEvent
import com.example.ai.image.ImageGenerationRequest
import com.example.ai.image.ImageStorageManager
import com.example.ai.provider.AiChatRequest
import com.example.ai.provider.AiProvider
import com.example.ai.provider.AiStreamEvent
import com.example.ai.provider.AiTurn
import com.example.ai.provider.GeminiAiProvider
import com.example.ai.provider.GroqAiProvider
import com.example.ai.provider.OneTapApiActivationService
import com.example.ai.provider.api.GeminiApiService
import com.example.ai.provider.api.GroqApiService
import com.example.ai.provider.api.ProxyApiService
import com.example.ai.provider.dto.GeminiCandidate
import com.example.ai.provider.dto.GeminiContent
import com.example.ai.provider.dto.GeminiGenerateRequest
import com.example.ai.provider.dto.GeminiGenerateResponse
import com.example.ai.provider.dto.GeminiInlineData
import com.example.ai.provider.dto.GeminiModelInfoDto
import com.example.ai.provider.dto.GeminiModelsListResponse
import com.example.ai.provider.dto.GeminiPart
import com.example.ai.provider.dto.GeminiUsageMetadata
import com.example.ai.provider.dto.GroqChatRequest
import com.example.ai.provider.dto.GroqModelInfoDto
import com.example.ai.provider.dto.GroqModelsListResponse
import com.example.ai.provider.dto.GroqTranscriptionResponse
import com.example.ai.provider.dto.GroqTranscriptionSegment
import com.example.core.network.AiProviderException
import com.example.core.security.ClientRateLimiter
import com.example.core.security.SecurityValidator
import com.example.core.storage.TempMediaCacheManager
import com.example.core.voice.GeminiTtsService
import com.example.core.voice.SpeechToTextGateway
import com.example.core.voice.TextToSpeechGateway
import com.example.core.voice.VoiceController
import com.example.core.voice.VoiceState
import com.example.data.local.db.MousomiDatabase
import com.example.data.repository.UsageAndCostTracker
import com.example.domain.model.AiResponseState
import com.example.domain.model.AppSettings
import com.example.domain.model.ConnectionMode
import com.example.domain.model.ImageQualityPreset
import com.example.domain.model.ModelAvailabilityStatus
import com.example.domain.model.ModelCapabilityTag
import com.example.domain.model.ModelManager
import com.example.domain.model.PricingTier
import com.example.domain.model.ProcessedImagePayload
import com.example.domain.model.ProviderConnectionHealth
import com.example.domain.model.ProviderType
import com.example.domain.model.ResponseLanguage
import com.example.domain.model.VerifiedModelCatalog
import com.example.domain.model.VoicePreferences
import com.example.domain.orchestrator.DefaultAiOrchestrator
import com.example.domain.orchestrator.OrchestrationEvent
import com.example.domain.orchestrator.OrchestrationRequest
import com.example.domain.repository.SettingsRepository
import com.example.domain.router.DefaultModelRouter
import com.example.multimodal.audio.AudioIntelligenceEngine
import com.example.multimodal.audio.AudioProcessor
import com.example.ui.components.PaidImageConfirmationDialog
import com.example.ui.model.PendingPaidImageConfirmation
import com.example.ui.theme.AppThemeMode
import com.example.ui.theme.MousomiTheme
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.Headers
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.ResponseBody
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ApiIntegrationMasterTest {

  @get:Rule val composeRule = createComposeRule()

  private val json = Json {
    ignoreUnknownKeys = true
    isLenient = true
    explicitNulls = false
  }
  private val validator = SecurityValidator()
  private val router = DefaultModelRouter()

  private val stubProxyApi: ProxyApiService by lazy {
    Retrofit.Builder()
      .baseUrl("https://localhost/")
      .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
      .build()
      .create(ProxyApiService::class.java)
  }

  // Scenario 1: Gemini listModels verification & verified catalog resolution (gemini-4-hydrogen default)
  @Test
  fun `scenario 1 - gemini listModels verifies project catalog and prioritizes gemini-4-hydrogen`() = runTest {
    val modelManager = ModelManager()
    val usageTracker = UsageAndCostTracker()
    val fakeGemini =
      stubGeminiApi(
        onListModels = {
          Response.success(
            GeminiModelsListResponse(
              models =
                listOf(
                  GeminiModelInfoDto("models/gemini-4-hydrogen", "Gemini 4 Hydrogen", listOf("generateContent", "streamGenerateContent")),
                  GeminiModelInfoDto("models/gemini-3.8-flash", "Gemini 3.8 Flash", listOf("generateContent")),
                  GeminiModelInfoDto("models/gemini-3.1-flash-lite", "Gemini 3.1 Flash-Lite", listOf("generateContent")),
                  GeminiModelInfoDto("models/gemini-3.8-live", "Gemini 3.8 Live", listOf("bidiGenerateContent")),
                  GeminiModelInfoDto("models/gemini-3.8-flash-tts", "Gemini 3.8 Flash TTS", listOf("generateContent")),
                  GeminiModelInfoDto("models/gemini-nano-banana-2.1", "Nano Banana 2.1", listOf("generateContent")),
                  GeminiModelInfoDto("models/gemini-3.1-flash-image", "Gemini 3.1 Flash Image", listOf("generateContent")),
                )
            )
          )
        }
      )

    val activationService =
      OneTapApiActivationService(
        geminiApiService = fakeGemini,
        groqApiService = stubGroqApi(),
        proxyApiService = stubProxyApi,
        securityValidator = validator,
        modelManager = modelManager,
        usageTracker = usageTracker,
      )

    val (report, updatedSettings) =
      activationService.testGeminiConnection("AIzaTestKey1234567890", AppSettings())

    assertEquals(ProviderConnectionHealth.CONNECTED, report.health)
    assertEquals(200, report.httpStatusCode)
    assertNotNull(updatedSettings)
    assertEquals("gemini-4-hydrogen", modelManager.resolveDefaultMainModelId())

    val hydrogen = modelManager.getEntry("gemini-4-hydrogen")
    assertNotNull(hydrogen)
    assertEquals(ModelAvailabilityStatus.AVAILABLE_IN_PROJECT, hydrogen!!.availability)
    assertTrue(hydrogen.isPrimaryDefault)

    val nanoBanana = modelManager.getEntry("gemini-nano-banana-2.1")
    assertEquals(PricingTier.PAID, nanoBanana?.pricingTier)
    assertEquals(ModelAvailabilityStatus.AVAILABLE_IN_PROJECT, nanoBanana?.availability)

    val deprecatedImg = modelManager.getEntry("gemini-3.1-flash-image")
    assertTrue(deprecatedImg?.isDeprecated == true)
    assertEquals(ModelAvailabilityStatus.DEPRECATED, deprecatedImg?.availability)
  }

  // Scenario 2: Groq dynamic model discovery + x-ratelimit-* header extraction
  @Test
  fun `scenario 2 - groq v1 models discovery parses capabilities and rate-limit headers`() = runTest {
    val modelManager = ModelManager()
    val usageTracker = UsageAndCostTracker()
    val headers =
      Headers.headersOf(
        "x-ratelimit-limit-requests", "30",
        "x-ratelimit-remaining-requests", "28",
        "x-ratelimit-limit-tokens", "6000",
        "x-ratelimit-remaining-tokens", "5400",
        "x-ratelimit-reset-requests", "2s",
      )
    val fakeGroq =
      stubGroqApi(
        onListModels = {
          okResponseWithHeaders(
            GroqModelsListResponse(
              data =
                listOf(
                  GroqModelInfoDto("llama-4-scout-17b-16e-instruct", "Meta", active = true),
                  GroqModelInfoDto("whisper-large-v3-turbo", "OpenAI", active = true),
                  GroqModelInfoDto("qwen/qwen3-32b", "Alibaba Cloud", active = true),
                  GroqModelInfoDto("retired-preview-model", "Old", active = false),
                )
            ),
            headers,
          )
        }
      )

    val activationService =
      OneTapApiActivationService(
        geminiApiService = stubGeminiApi(),
        groqApiService = fakeGroq,
        proxyApiService = stubProxyApi,
        securityValidator = validator,
        modelManager = modelManager,
        usageTracker = usageTracker,
      )

    val (report, updatedSettings) =
      activationService.testGroqConnection("gsk_TestKey1234567890", AppSettings())

    assertEquals(ProviderConnectionHealth.CONNECTED, report.health)
    assertNotNull(updatedSettings)
    assertTrue(report.rateLimitInfo.orEmpty().contains("Req 28/30"))
    assertTrue(report.rateLimitInfo.orEmpty().contains("Tok 5400/6000"))

    val entries = modelManager.state.value.entries.filter { it.provider == ProviderType.GROQ }
    assertEquals(3, entries.size) // inactive model excluded
    val visionEntry = entries.first { it.id == "llama-4-scout-17b-16e-instruct" }
    assertTrue(ModelCapabilityTag.VISION in visionEntry.modalities)
    assertEquals(ModelAvailabilityStatus.AVAILABLE_IN_PROJECT, visionEntry.availability)

    val whisperEntry = entries.first { it.id == "whisper-large-v3-turbo" }
    assertTrue(ModelCapabilityTag.AUDIO_STT in whisperEntry.modalities)
  }

  // Scenario 3: HTTP 401/403 invalid API key rejection for Gemini and Groq
  @Test
  fun `scenario 3 - invalid 401 and 403 API keys fail cleanly without storing fake success`() = runTest {
    val usageTracker = UsageAndCostTracker()
    val fakeGemini401 =
      stubGeminiApi(
        onListModels = {
          Response.error(401, """{"error":{"message":"API key not valid"}}""".toResponseBody("application/json".toMediaType()))
        }
      )
    val fakeGroq403 =
      stubGroqApi(
        onListModels = {
          Response.error(403, """{"error":{"message":"Invalid Groq API key"}}""".toResponseBody("application/json".toMediaType()))
        }
      )

    val service =
      OneTapApiActivationService(
        geminiApiService = fakeGemini401,
        groqApiService = fakeGroq403,
        proxyApiService = stubProxyApi,
        securityValidator = validator,
        usageTracker = usageTracker,
      )

    val (gemReport, gemSettings) = service.testGeminiConnection("AIzaInvalidKey00000000", AppSettings())
    assertEquals(ProviderConnectionHealth.AUTHENTICATION_FAILED, gemReport.health)
    assertNull(gemSettings)
    assertEquals(401, gemReport.httpStatusCode)
    assertFalse(gemReport.errorDetail.isNullOrBlank())

    val (groqReport, groqSettings) = service.testGroqConnection("gsk_InvalidKey00000000", AppSettings())
    assertEquals(ProviderConnectionHealth.AUTHENTICATION_FAILED, groqReport.health)
    assertNull(groqSettings)
    assertEquals(403, groqReport.httpStatusCode)
    assertFalse(groqReport.errorDetail.isNullOrBlank())
  }

  // Scenario 4: Project availability checks (UNLISTED_OR_UNAVAILABLE vs AVAILABLE_IN_PROJECT & Hydrogen fallback default)
  @Test
  fun `scenario 4 - unlisted models are marked unavailable and default resolves to first accessible model`() = runTest {
    val modelManager = ModelManager()
    val fakeGemini =
      stubGeminiApi(
        onListModels = {
          Response.success(
            GeminiModelsListResponse(
              models =
                listOf(
                  GeminiModelInfoDto("models/gemini-3.8-flash", "Gemini 3.8 Flash", listOf("generateContent")),
                  GeminiModelInfoDto("models/gemini-3.1-flash-lite", "Gemini 3.1 Flash-Lite", listOf("generateContent")),
                )
            )
          )
        }
      )
    val service =
      OneTapApiActivationService(
        geminiApiService = fakeGemini,
        groqApiService = stubGroqApi(),
        proxyApiService = stubProxyApi,
        securityValidator = validator,
        modelManager = modelManager,
      )

    service.testGeminiConnection("AIzaTestKey1234567890", AppSettings())

    assertEquals(
      ModelAvailabilityStatus.UNLISTED_OR_UNAVAILABLE,
      modelManager.isModelAvailableInProject(ProviderType.GEMINI, "gemini-4-hydrogen"),
    )
    assertEquals(
      ModelAvailabilityStatus.AVAILABLE_IN_PROJECT,
      modelManager.isModelAvailableInProject(ProviderType.GEMINI, "gemini-3.8-flash"),
    )
    assertEquals("gemini-3.8-flash", modelManager.resolveDefaultMainModelId())
  }

  // Scenario 5: Zero silent switching when selected model fails
  @Test
  fun `scenario 5 - orchestrator surfaces failure without silently switching models or providers`() = runTest {
    val attemptedModels = mutableListOf<String>()
    val failingGemini =
      object : AiProvider {
        override val providerType: ProviderType = ProviderType.GEMINI
        override fun streamChat(request: AiChatRequest): Flow<AiStreamEvent> = flow {
          attemptedModels += request.model.id
          throw AiProviderException("Model overloaded (HTTP 500)", httpStatusCode = 500)
        }
      }
    var groqCalls = 0
    val spyGroq =
      object : AiProvider {
        override val providerType: ProviderType = ProviderType.GROQ
        override fun streamChat(request: AiChatRequest): Flow<AiStreamEvent> = flow {
          groqCalls++
          emit(AiStreamEvent.Completed)
        }
      }
    val repo =
      fakeSettingsRepo(
        AppSettings(
          geminiApiKey = "AIzaTestKey1234567890",
          groqApiKey = "gsk_TestKey1234567890",
          allowAutomaticModelFallback = false,
        )
      )
    val orchestrator =
      DefaultAiOrchestrator(
        modelRouter = router,
        settingsRepository = repo,
        securityValidator = validator,
        rateLimiter = ClientRateLimiter(),
        providers = mapOf(ProviderType.GEMINI to failingGemini, ProviderType.GROQ to spyGroq),
        tools = emptySet(),
      )

    val events =
      orchestrator
        .processMessage(
          OrchestrationRequest(
            conversationId = "s5",
            userPrompt = "Summarize this",
            historyMessages = emptyList(),
            requestedModelId = VerifiedModelCatalog.FLAGSHIP_FLASH_38_ID,
          )
        )
        .toList()

    assertEquals(listOf(VerifiedModelCatalog.FLAGSHIP_FLASH_38_ID), attemptedModels)
    assertEquals(0, groqCalls)
    val err = events.filterIsInstance<OrchestrationEvent.StateChanged>().map { it.state }.filterIsInstance<AiResponseState.Error>().single()
    assertTrue(err.message.contains("500"))
  }

  // Scenario 6: Real SSE streaming (Gemini + Groq) & Groq OpenAI multimodal image_url payload serialization
  @Test
  fun `scenario 6 - sse streaming parses Gemini and Groq deltas and serializes Groq vision image_url`() = runTest {
    val geminiSse =
      """
      data: {"candidates":[{"content":{"parts":[{"text":"Hello "}]}}]}

      data: {"candidates":[{"content":{"parts":[{"text":"World"}]},"finishReason":"STOP"}],"usageMetadata":{"promptTokenCount":5,"candidatesTokenCount":3,"totalTokenCount":8}}

      data: [DONE]

      """.trimIndent()
    val geminiProvider =
      GeminiAiProvider(
        apiService =
          stubGeminiApi(
            onStream = { Response.success(geminiSse.toResponseBody("text/event-stream".toMediaType())) }
          ),
        json = json,
      )
    val gemEvents =
      geminiProvider
        .streamChat(
          AiChatRequest(
            model = VerifiedModelCatalog.createHydrogenSpec(),
            systemPrompt = "Be concise",
            turns = listOf(AiTurn(isUser = true, text = "Hi")),
            settings = AppSettings(geminiApiKey = "AIzaTestKey1234567890"),
          )
        )
        .toList()
    val gemText = gemEvents.filterIsInstance<AiStreamEvent.Delta>().joinToString("") { it.text }
    assertEquals("Hello World", gemText)
    assertEquals(8, gemEvents.filterIsInstance<AiStreamEvent.Usage>().last().usage.totalTokens)

    var capturedGroqRequest: GroqChatRequest? = null
    val groqSse =
      """
      data: {"choices":[{"delta":{"content":"Looks good!"}}]}

      data: {"choices":[{"delta":{},"finish_reason":"stop"}],"usage":{"prompt_tokens":12,"completion_tokens":4,"total_tokens":16}}

      data: [DONE]

      """.trimIndent()
    val usageTracker = UsageAndCostTracker()
    val groqProvider =
      GroqAiProvider(
        apiService =
          stubGroqApi(
            onStream = { req ->
              capturedGroqRequest = req
              Response.success(groqSse.toResponseBody("text/event-stream".toMediaType()))
            }
          ),
        json = json,
        usageTracker = usageTracker,
      )
    val visionModel = VerifiedModelCatalog.createGroqReasoningSpec("llama-4-scout-17b-16e-instruct")
    val groqEvents =
      groqProvider
        .streamChat(
          AiChatRequest(
            model = visionModel,
            systemPrompt = "Inspect image",
            turns =
              listOf(
                AiTurn(
                  isUser = true,
                  text = "Describe this PNG",
                  images =
                    listOf(
                      ProcessedImagePayload(
                        uriString = "content://sample.png",
                        mimeType = "image/png",
                        base64Data = "AQID",
                        width = 64,
                        height = 64,
                        byteSize = 3,
                      )
                    ),
                )
              ),
            settings = AppSettings(groqApiKey = "gsk_TestKey1234567890"),
          )
        )
        .toList()

    assertEquals("Looks good!", groqEvents.filterIsInstance<AiStreamEvent.Delta>().joinToString("") { it.text })
    val userMsg = capturedGroqRequest?.messages?.last()
    val contentArray = userMsg?.content?.jsonArray
    assertNotNull(contentArray)
    assertEquals("image_url", contentArray!![1].jsonObject["type"]?.jsonPrimitive?.content)
    assertEquals(
      "data:image/png;base64,AQID",
      contentArray[1].jsonObject["image_url"]?.jsonObject?.get("url")?.jsonPrimitive?.content,
    )
  }

  // Scenario 7: Paid Image confirmation dialog, supported quality presets, and billing guard
  @Test
  fun `scenario 7 - paid image dialog confirms and cancels cleanly and quality presets match model capabilities`() = runTest {
    assertEquals(
      listOf(ImageQualityPreset.LITE, ImageQualityPreset.STANDARD, ImageQualityPreset.HIGH_QUALITY),
      VerifiedModelCatalog.supportedImageQualities("gemini-nano-banana-2.1"),
    )
    assertEquals(
      listOf(ImageQualityPreset.LITE, ImageQualityPreset.STANDARD),
      VerifiedModelCatalog.supportedImageQualities("gemini-3.1-flash-lite-image"),
    )
    assertEquals(
      listOf(ImageQualityPreset.STANDARD),
      VerifiedModelCatalog.supportedImageQualities("gemini-3.1-flash-image"),
    )
    assertEquals(emptyList<ImageQualityPreset>(), VerifiedModelCatalog.supportedImageQualities("pollinations-flux"))

    var confirmed = 0
    var cancelled = 0
    composeRule.setContent {
      MousomiTheme(themeMode = AppThemeMode.DARK) {
        PaidImageConfirmationDialog(
          pending =
            PendingPaidImageConfirmation(
              prompt = "Sunset over river",
              modelId = "gemini-3.1-flash-image",
              qualityPreset = ImageQualityPreset.STANDARD,
              estimatedCostLabel = ImageQualityPreset.STANDARD.estimatedCostLabel,
              fromImageStudio = true,
            ),
          onConfirm = { confirmed++ },
          onCancel = { cancelled++ },
        )
      }
    }
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("paid_image_confirm_dialog").assertIsDisplayed()
    composeRule.onNodeWithText("DEPRECATED", substring = true).assertIsDisplayed()
    composeRule.onNodeWithTag("paid_image_cancel_button").performClick()
    composeRule.onNodeWithTag("paid_image_confirm_button").performClick()
    composeRule.waitForIdle()
    assertEquals(1, cancelled)
    assertEquals(1, confirmed)

    // Unconfirmed paid image execution must block before hitting Gemini API
    val context = ApplicationProvider.getApplicationContext<Context>()
    var apiCalls = 0
    var capturedReq: GeminiGenerateRequest? = null
    val validPngBase64 = createTinyPngBase64()
    val fakeGemini =
      stubGeminiApi(
        onGenerate = { req ->
          apiCalls++
          capturedReq = req
          Response.success(
            GeminiGenerateResponse(
              candidates =
                listOf(
                  GeminiCandidate(
                    content = GeminiContent(parts = listOf(GeminiPart(inlineData = GeminiInlineData("image/png", validPngBase64))))
                  )
                )
            )
          )
        }
      )
    val usageTracker = UsageAndCostTracker()
    val provider =
      CompositeImageGenerationProvider(
        geminiApiService = fakeGemini,
        proxyApiService = stubProxyApi,
        securityValidator = validator,
        storageManager = ImageStorageManager(context),
        usageTracker = usageTracker,
      )

    val blockedEvents =
      provider
        .generateOrEdit(
          ImageGenerationRequest(
            prompt = "A neon tiger",
            settings =
              AppSettings(
                geminiApiKey = "AIzaTestKey1234567890",
                imageModelId = VerifiedModelCatalog.DEFAULT_IMAGE_MODEL_ID,
                strictFreeImageOnly = false,
                paidEndpointsAuthorized = false,
              ),
            qualityPreset = ImageQualityPreset.HIGH_QUALITY,
            paidImageConfirmedByUser = false,
          )
        )
        .toList()
    assertEquals(0, apiCalls)
    assertTrue(blockedEvents.any { it is ImageGenerationEvent.Failure && it.message.contains("requires explicit confirmation") })

    val okEvents =
      provider
        .generateOrEdit(
          ImageGenerationRequest(
            prompt = "A neon tiger",
            settings =
              AppSettings(
                geminiApiKey = "AIzaTestKey1234567890",
                imageModelId = VerifiedModelCatalog.DEFAULT_IMAGE_MODEL_ID,
                strictFreeImageOnly = false,
                paidEndpointsAuthorized = false,
              ),
            qualityPreset = ImageQualityPreset.HIGH_QUALITY,
            paidImageConfirmedByUser = true,
          )
        )
        .toList()
    assertEquals(1, apiCalls)
    assertEquals("2K", capturedReq?.generationConfig?.imageConfig?.imageSize)
    assertTrue(okEvents.any { it is ImageGenerationEvent.Success })
    val usage = usageTracker.observeDashboardSummary().first()
    assertEquals(1, usage.totalImagesGenerated)
    assertEquals(0.08, usage.estimatedTotalCostUsd, 0.0001)
  }

  // Scenario 8: Gemini Cloud TTS audio synthesis & clear failure surfacing
  @Test
  fun `scenario 8 - gemini TTS requests AUDIO modality decodes payload and logs TTS telemetry`() = runTest {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val usageTracker = UsageAndCostTracker()
    val fakeAudioBytes = byteArrayOf(1, 2, 3, 4, 5, 6, 7, 8)
    val fakeB64 = Base64.encodeToString(fakeAudioBytes, Base64.NO_WRAP)
    var capturedModel = ""
    var capturedModalities: List<String>? = null

    val fakeGemini =
      stubGeminiApi(
        onGenerateWithModel = { model, req ->
          capturedModel = model
          capturedModalities = req.generationConfig?.responseModalities
          Response.success(
            GeminiGenerateResponse(
              candidates =
                listOf(
                  GeminiCandidate(
                    content =
                      GeminiContent(
                        parts =
                          listOf(
                            GeminiPart(inlineData = GeminiInlineData("audio/L16;codec=pcm;rate=24000", fakeB64))
                          )
                      )
                  )
                ),
              usageMetadata = GeminiUsageMetadata(promptTokenCount = 4, candidatesTokenCount = 10, totalTokenCount = 14),
            )
          )
        }
      )

    val ttsService = GeminiTtsService(context, fakeGemini, usageTracker)
    val ok =
      ttsService.synthesizeSpeech(
        text = "Hello from Mousomi AI",
        preferences = VoicePreferences(),
        settings =
          AppSettings(
            geminiApiKey = "AIzaTestKey1234567890",
            selectedTtsModelId = VerifiedModelCatalog.TTS_38_FLASH_MODEL_ID,
          ),
      )

    assertTrue(ok.isSuccess)
    assertEquals("gemini-2.5-flash-preview-tts", capturedModel)
    assertEquals("gemini-2.5-flash-preview-tts", ok.getOrThrow().modelId)
    assertEquals(listOf("AUDIO"), capturedModalities)
    assertEquals(24_000, ok.getOrThrow().sampleRateHz)
    assertEquals(fakeAudioBytes.toList(), ok.getOrThrow().audioBytes.toList())
    assertEquals(1, usageTracker.observeDashboardSummary().first().totalAudioCalls)

    // HTTP failure surfaces clearly
    val failService =
      GeminiTtsService(
        context,
        stubGeminiApi(
          onGenerateWithModel = { _, _ ->
            Response.error(404, """{"error":{"message":"TTS model not enabled"}}""".toResponseBody("application/json".toMediaType()))
          }
        ),
        usageTracker,
      )
    val fail =
      failService.synthesizeSpeech(
        text = "Test",
        preferences = VoicePreferences(),
        settings = AppSettings(geminiApiKey = "AIzaTestKey1234567890"),
      )
    assertTrue(fail.isFailure)
    assertEquals(1, usageTracker.observeDashboardSummary().first().totalErrors)
  }

  // Scenario 9: Live Voice barge-in interruption + Groq Whisper STT transcription & AUDIO_STT usage
  @Test
  fun `scenario 9 - voice controller interrupts TTS cleanly and Groq Whisper transcribes audio`() = runTest {
    val context = ApplicationProvider.getApplicationContext<Context>()
    var ttsStopped = false
    var sttStarted = false
    val fakeStt =
      object : SpeechToTextGateway {
        override fun startListening(languageTag: String, onPartial: (String) -> Unit, onFinal: (String) -> Unit, onError: (String) -> Unit) {
          sttStarted = true
        }
        override fun stopListening() = Unit
        override fun release() = Unit
      }
    val fakeTts =
      object : TextToSpeechGateway {
        override fun speak(messageId: String, text: String, preferences: VoicePreferences, onStart: (String) -> Unit, onDone: () -> Unit, onError: (String) -> Unit) {
          onStart(messageId)
        }
        override fun stop() {
          ttsStopped = true
        }
        override fun release() = Unit
      }
    val voiceController = VoiceController(fakeStt, fakeTts)
    voiceController.speakResponse("msg_1", "Reading response aloud", VoicePreferences())
    assertTrue(voiceController.voiceState.value is VoiceState.Speaking)

    voiceController.interruptSpeakingAndListen(ResponseLanguage.ENGLISH)
    assertTrue(ttsStopped)
    assertTrue(sttStarted)
    assertTrue(voiceController.voiceState.value is VoiceState.Listening)

    // Groq Whisper transcription + UsageAndCostTracker
    val usageTracker = UsageAndCostTracker()
    val tempAudio = File.createTempFile("sample_voice_", ".wav", context.cacheDir).apply {
      writeBytes(byteArrayOf(0x52, 0x49, 0x46, 0x46, 0x24, 0, 0, 0, 0x57, 0x41, 0x56, 0x45))
    }
    try {
      val fakeGroq =
        stubGroqApi(
          onTranscribe = {
            Response.success(
              GroqTranscriptionResponse(
                text = "Set an alarm for 7 AM",
                language = "en",
                duration = 3.5,
                segments = listOf(GroqTranscriptionSegment(0, 0.0, 3.5, "Set an alarm for 7 AM")),
              )
            )
          }
        )
      val groqProvider =
        object : AiProvider {
          override val providerType: ProviderType = ProviderType.GROQ
          override fun streamChat(request: AiChatRequest): Flow<AiStreamEvent> = flow {
            emit(AiStreamEvent.Delta("""{"detectedLanguage":"en","summary":"Alarm request","keyPoints":["7 AM alarm"],"translatedText":null}"""))
            emit(AiStreamEvent.Completed)
          }
        }
      val engine =
        AudioIntelligenceEngine(
          audioProcessor = AudioProcessor(TempMediaCacheManager(context), validator),
          groqApiService = fakeGroq,
          geminiApiService = stubGeminiApi(),
          proxyApiService = stubProxyApi,
          securityValidator = validator,
          providers = mapOf(ProviderType.GROQ to groqProvider),
          json = json,
          usageTracker = usageTracker,
        )

      val res =
        engine.analyzeAudio(
          uriString = Uri.fromFile(tempAudio).toString(),
          userPrompt = "Transcribe this voice note",
          model = VerifiedModelCatalog.createGroqReasoningSpec(),
          settings = AppSettings(groqApiKey = "gsk_TestKey1234567890"),
          onProgress = {},
        )
      assertTrue(res.isSuccess)
      assertEquals("Set an alarm for 7 AM", res.getOrThrow().fullTranscript)
      assertEquals(1, usageTracker.observeDashboardSummary().first().totalAudioCalls)
    } finally {
      tempAudio.delete()
    }
  }

  // Scenario 10: HTTP 429 rate-limit Retry-After parsing and low-quota warning banner state
  @Test
  fun `scenario 10 - rate limit 429 headers trigger Retry-After message and quota warning`() = runTest {
    val usageTracker = UsageAndCostTracker()
    val headers429 =
      Headers.headersOf(
        "Retry-After", "12",
        "x-ratelimit-limit-requests", "100",
        "x-ratelimit-remaining-requests", "10",
      )
    val fakeGroq429 =
      stubGroqApi(
        onListModels = {
          Response.error(
            """{"error":{"message":"Rate limit exceeded"}}""".toResponseBody("application/json".toMediaType()),
            okhttp3.Response.Builder()
              .code(429)
              .message("Too Many Requests")
              .protocol(Protocol.HTTP_1_1)
              .request(Request.Builder().url("https://api.groq.com/openai/v1/models").build())
              .headers(headers429)
              .build(),
          )
        }
      )
    val service =
      OneTapApiActivationService(
        geminiApiService = stubGeminiApi(),
        groqApiService = fakeGroq429,
        proxyApiService = stubProxyApi,
        securityValidator = validator,
        usageTracker = usageTracker,
      )

    val (report, _) = service.testGroqConnection("gsk_TestKey1234567890", AppSettings())
    assertEquals(ProviderConnectionHealth.RATE_LIMITED, report.health)
    assertEquals(429, report.httpStatusCode)
    assertTrue(report.message.contains("12") || report.rateLimitInfo.orEmpty().contains("12"))

    val summary = usageTracker.observeDashboardSummary().first()
    assertNotNull(summary.quotaApproachingWarning)
    assertTrue(summary.quotaApproachingWarning!!.contains("429"))
  }

  // Scenario 11: Offline IOException disconnection handling
  @Test
  fun `scenario 11 - offline IOException surfaces disconnected state and logs error`() = runTest {
    val usageTracker = UsageAndCostTracker()
    val offlineGemini =
      stubGeminiApi(
        onListModels = { throw IOException("Failed to connect to generativelanguage.googleapis.com") }
      )
    val service =
      OneTapApiActivationService(
        geminiApiService = offlineGemini,
        groqApiService = stubGroqApi(),
        proxyApiService = stubProxyApi,
        securityValidator = validator,
        usageTracker = usageTracker,
      )

    val (report, settingsOut) = service.testGeminiConnection("AIzaTestKey1234567890", AppSettings())
    assertEquals(ProviderConnectionHealth.DISCONNECTED, report.health)
    assertNull(settingsOut)
    assertFalse(report.errorDetail.isNullOrBlank())
    assertEquals(1, usageTracker.observeDashboardSummary().first().totalErrors)
  }

  // Scenario 12: Per-provider key deletion, debug local proxy URL validation, Room v8 DAO persistence & reset
  @Test
  fun `scenario 12 - key removal, local dev proxy URL guard, and Room v8 usage persistence work end-to-end`() = runTest {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val modelManager = ModelManager()
    val db =
      Room.inMemoryDatabaseBuilder(context, MousomiDatabase::class.java)
        .allowMainThreadQueries()
        .build()
    try {
      val tracker = UsageAndCostTracker(db.apiUsageDao())
      val service =
        OneTapApiActivationService(
          geminiApiService = stubGeminiApi(),
          groqApiService = stubGroqApi(),
          proxyApiService = stubProxyApi,
          securityValidator = validator,
          modelManager = modelManager,
          usageTracker = tracker,
        )

      val initial = AppSettings(geminiApiKey = "AIzaKeepTest1234567890", groqApiKey = "gsk_KeepTest1234567890")
      val noGemini = service.buildRemovedGeminiSettings(initial)
      assertEquals("", noGemini.geminiApiKey)
      assertEquals("gsk_KeepTest1234567890", noGemini.groqApiKey)

      val noGroq = service.buildRemovedGroqSettings(noGemini)
      assertEquals("", noGroq.groqApiKey)

      // Proxy security validation
      assertTrue(validator.validateBackendProxyUrl("http://10.0.2.2:8080", allowLocalDevHttp = true).isSuccess)
      assertTrue(validator.validateBackendProxyUrl("http://10.0.2.2:8080", allowLocalDevHttp = false).isFailure)
      assertTrue(validator.validateBackendProxyUrl("http://public-insecure.example.com", allowLocalDevHttp = true).isFailure)
      assertTrue(validator.validateBackendProxyUrl("https://api.mousomi-proxy.dev", allowLocalDevHttp = false).isSuccess)

      // Room v8 usage telemetry round-trip & reset
      tracker.recordSuccess(
        provider = ProviderType.GEMINI,
        modelId = "gemini-4-hydrogen",
        operationType = "CHAT",
        promptTokens = 100,
        completionTokens = 50,
        totalTokens = 150,
        httpStatusCode = 200,
      )
      val afterInsert = tracker.observeDashboardSummary().first()
      assertEquals(1, afterInsert.totalRequests)
      assertEquals(150, afterInsert.totalTokens)

      tracker.resetAll()
      val afterReset = tracker.observeDashboardSummary().first()
      assertEquals(0, afterReset.totalRequests)
      assertEquals(0, afterReset.totalTokens)
    } finally {
      db.close()
    }
  }

  private fun createTinyPngBase64(): String {
    val bmp = Bitmap.createBitmap(4, 4, Bitmap.Config.ARGB_8888)
    val baos = ByteArrayOutputStream()
    bmp.compress(Bitmap.CompressFormat.PNG, 100, baos)
    bmp.recycle()
    return Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
  }

  private fun <T> okResponseWithHeaders(body: T, headers: Headers): Response<T> {
    val raw =
      okhttp3.Response.Builder()
        .code(200)
        .message("OK")
        .protocol(Protocol.HTTP_1_1)
        .request(Request.Builder().url("https://localhost/").build())
        .headers(headers)
        .build()
    return Response.success(body, raw)
  }

  private fun fakeSettingsRepo(initial: AppSettings): SettingsRepository =
    object : SettingsRepository {
      private val flow = MutableStateFlow(initial)
      override fun observeSettings(): Flow<AppSettings> = flow
      override suspend fun getSettingsSnapshot(): AppSettings = flow.value
      override suspend fun saveSettings(settings: AppSettings) {
        flow.value = settings
      }
    }

  private fun stubGeminiApi(
    onListModels: suspend () -> Response<GeminiModelsListResponse> = { Response.success(GeminiModelsListResponse()) },
    onStream: suspend (GeminiGenerateRequest) -> Response<ResponseBody> = { error("unused stream") },
    onGenerate: suspend (GeminiGenerateRequest) -> Response<GeminiGenerateResponse> = { error("unused generate") },
    onGenerateWithModel: (suspend (String, GeminiGenerateRequest) -> Response<GeminiGenerateResponse>)? = null,
  ): GeminiApiService =
    object : GeminiApiService {
      override suspend fun listModels(apiKey: String, pageSize: Int) = onListModels()

      override suspend fun streamGenerateContent(
        model: String,
        alt: String,
        apiKey: String,
        request: GeminiGenerateRequest,
      ) = onStream(request)

      override suspend fun generateContent(
        model: String,
        apiKey: String,
        request: GeminiGenerateRequest,
      ): Response<GeminiGenerateResponse> =
        onGenerateWithModel?.invoke(model, request) ?: onGenerate(request)

      override suspend fun predictLongRunning(
        model: String,
        apiKey: String,
        request: com.example.ai.provider.dto.GeminiLongRunningRequest,
      ) = error("unused")

      override suspend fun getOperation(operationName: String, apiKey: String) = error("unused")
    }

  private fun stubGroqApi(
    onListModels: suspend () -> Response<GroqModelsListResponse> = { Response.success(GroqModelsListResponse()) },
    onStream: suspend (GroqChatRequest) -> Response<ResponseBody> = { error("unused stream") },
    onTranscribe: suspend () -> Response<GroqTranscriptionResponse> = { error("unused transcribe") },
  ): GroqApiService =
    object : GroqApiService {
      override suspend fun listModels(authorization: String) = onListModels()
      override suspend fun streamChatCompletion(authorization: String, request: GroqChatRequest) = onStream(request)
      override suspend fun transcribeAudio(
        authorization: String,
        file: MultipartBody.Part,
        model: RequestBody,
        responseFormat: RequestBody,
        language: RequestBody?,
      ) = onTranscribe()
    }
}
