package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color as AndroidColor
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.test.core.app.ApplicationProvider
import com.example.ai.firebase.FirebaseAiLogicService
import com.example.ai.provider.AiChatRequest
import com.example.ai.provider.AiProvider
import com.example.ai.provider.AiStreamEvent
import com.example.core.device.AppLauncherManager
import com.example.core.device.ContactResolver
import com.example.core.device.DeviceActionVerifier
import com.example.core.device.InstalledAppRepository
import com.example.core.device.PackageVisibilityManager
import com.example.core.device.PendingPhoneAction
import com.example.core.device.PendingPhoneActionType
import com.example.core.device.PhoneActionController
import com.example.core.device.PhoneFunctionCallingBridge
import com.example.core.network.AiProviderException
import com.example.core.screen.DrawingBitmapRenderer
import com.example.core.security.ClientRateLimiter
import com.example.core.security.SecurityValidator
import com.example.core.storage.TempMediaCacheManager
import com.example.core.voice.LiveConnectionManager
import com.example.core.voice.VoiceState
import com.example.domain.model.AiResponseState
import com.example.domain.model.AnnotationStroke
import com.example.domain.model.AppSettings
import com.example.domain.model.ConnectionMode
import com.example.domain.model.DrawingTool
import com.example.domain.model.NormBoundingBox
import com.example.domain.model.NormPoint
import com.example.domain.model.ProviderType
import com.example.domain.model.ResponseLanguage
import com.example.domain.model.VerifiedModelCatalog
import com.example.domain.orchestrator.DefaultAiOrchestrator
import com.example.domain.orchestrator.OrchestrationEvent
import com.example.domain.orchestrator.OrchestrationRequest
import com.example.domain.repository.SettingsRepository
import com.example.domain.router.DefaultModelRouter
import com.example.ui.components.DrawingAnnotationOverlay
import com.example.ui.components.GeminiTopBar
import com.example.ui.model.AiModelOption
import com.example.ui.model.LiveTranslationDirection
import com.example.ui.model.TopBarModelVariant
import com.example.ui.screens.AttachmentBottomSheet
import com.example.ui.screens.GeminiLiveOverlay
import com.example.ai.provider.api.GeminiApiService
import com.example.ai.provider.dto.GeminiCandidate
import com.example.ai.provider.dto.GeminiGenerateRequest
import com.example.ai.provider.dto.GeminiGenerateResponse
import com.example.ai.provider.dto.GeminiGroundingChunk
import com.example.ai.provider.dto.GeminiGroundingMaps
import com.example.ai.provider.dto.GeminiGroundingMetadata
import com.example.ai.provider.dto.GeminiGroundingWeb
import com.example.ai.provider.dto.GeminiLatLng
import com.example.ai.provider.dto.GeminiModelsListResponse
import com.example.ai.provider.dto.GeminiRetrievalConfig
import com.example.ai.provider.dto.GeminiToolConfig
import com.example.analytics.parser.TabularDataParser
import com.example.domain.model.IntelligenceIntent
import com.example.research.search.GeminiGroundingSearchProvider
import com.example.research.search.SearchQueryRequest
import com.example.domain.router.RealtimeIntelligenceRouter
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.ResponseBody
import retrofit2.Response
import com.example.ui.theme.AppThemeMode
import com.example.ui.theme.MousomiTheme
import com.google.firebase.ai.type.ThinkingLevel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class IntelligenceAndFunctionCallingTest {

  @get:Rule val composeRule = createComposeRule()

  private val router = DefaultModelRouter()
  private val validator = SecurityValidator()

  @Test
  fun `top bar model variant resolution covers all variants and preserves six AiModelOption entries`() {
    assertEquals(6, AiModelOption.entries.size)

    assertEquals(
      TopBarModelVariant.AUTO,
      TopBarModelVariant.resolveActive(
        AiModelOption.MOUSOMI_AUTO,
        VerifiedModelCatalog.DEFAULT_HYDROGEN_BACKING_MODEL_ID,
      ),
    )
    assertEquals(
      TopBarModelVariant.HYDROGEN,
      TopBarModelVariant.resolveActive(
        AiModelOption.GEMINI_4_HYDROGEN,
        VerifiedModelCatalog.DEFAULT_HYDROGEN_BACKING_MODEL_ID,
      ),
    )
    assertEquals(
      TopBarModelVariant.ARGON_PRO,
      TopBarModelVariant.resolveActive(
        AiModelOption.GEMINI_4_HYDROGEN,
        VerifiedModelCatalog.ARGON_PRO_MODEL_ID,
      ),
    )
    assertEquals(
      TopBarModelVariant.ARGON_PRO,
      TopBarModelVariant.resolveActive(
        AiModelOption.GEMINI_4_HYDROGEN,
        VerifiedModelCatalog.FLAGSHIP_FLASH_38_ID,
      ),
    )
    assertEquals(
      TopBarModelVariant.FLASH_LITE,
      TopBarModelVariant.resolveActive(
        AiModelOption.GEMINI_FLASH_LITE,
        VerifiedModelCatalog.DEFAULT_HYDROGEN_BACKING_MODEL_ID,
      ),
    )
    assertEquals(
      TopBarModelVariant.GROQ_REASONING,
      TopBarModelVariant.resolveActive(
        AiModelOption.GROQ_HIGH_SPEED_REASONING,
        VerifiedModelCatalog.DEFAULT_HYDROGEN_BACKING_MODEL_ID,
      ),
    )
    assertEquals(
      TopBarModelVariant.GROQ_HELPER,
      TopBarModelVariant.resolveActive(
        AiModelOption.GROQ_ULTRA_FAST_HELPER_GUARD,
        VerifiedModelCatalog.DEFAULT_HYDROGEN_BACKING_MODEL_ID,
      ),
    )
  }

  @Test
  fun `top bar model dropdown switches variants inline and opens custom model settings`() {
    var selectedVariant: TopBarModelVariant? = null
    var openedCustomSettings = false

    composeRule.setContent {
      MousomiTheme(themeMode = AppThemeMode.DARK) {
        GeminiTopBar(
          selectedModel = AiModelOption.GEMINI_4_HYDROGEN,
          hydrogenBackingModelId = VerifiedModelCatalog.DEFAULT_HYDROGEN_BACKING_MODEL_ID,
          onOpenDrawer = {},
          onOpenModelSelector = { openedCustomSettings = true },
          onSelectTopBarVariant = { selectedVariant = it },
          onNewChat = {},
          onOpenProfile = {},
        )
      }
    }

    composeRule.waitForIdle()
    composeRule.onNodeWithTag("model_selector_button").assertIsDisplayed().performClick()
    composeRule.waitForIdle()

    composeRule.onNodeWithTag("top_bar_model_dropdown").assertIsDisplayed()
    TopBarModelVariant.entries.forEach { variant ->
      composeRule.onNodeWithTag("topbar_variant_${variant.name}").performScrollTo().assertIsDisplayed()
    }
    composeRule.onNodeWithTag("topbar_variant_custom_settings").performScrollTo().assertIsDisplayed()

    composeRule.onNodeWithTag("topbar_variant_ARGON_PRO").performScrollTo().performClick()
    composeRule.waitForIdle()
    assertEquals(TopBarModelVariant.ARGON_PRO, selectedVariant)

    composeRule.onNodeWithTag("model_selector_button").performClick()
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("topbar_variant_custom_settings").performScrollTo().performClick()
    composeRule.waitForIdle()
    assertTrue(openedCustomSettings)
  }

  @Test
  fun `phone function calling bridge resolves call and sms proposals requiring explicit user tap`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val verifier = DeviceActionVerifier(context)
    val visibilityManager = PackageVisibilityManager(context)
    val installedApps = InstalledAppRepository(visibilityManager)
    val appLauncher = AppLauncherManager(context, installedApps, verifier)
    val contactResolver = ContactResolver(context)
    val controller =
      PhoneActionController(
        context = context,
        appLauncherManager = appLauncher,
        verifier = verifier,
        addOnRepository = null,
        contactResolver = contactResolver,
      )
    val bridge = PhoneFunctionCallingBridge(controller)

    val directCall =
      bridge.executeFunctionCall(
        PhoneFunctionCallingBridge.FN_PREPARE_PHONE_CALL,
        mapOf(
          "recipient_name" to JsonPrimitive("Maa"),
          "phone_number" to JsonPrimitive("+8801712345678"),
        ),
      )
    assertNotNull(directCall)
    assertEquals(PendingPhoneActionType.DIAL_PHONE, directCall!!.pendingAction.type)
    assertEquals("+8801712345678", directCall.pendingAction.targetNumber)
    assertEquals(true, directCall.responseJson["requires_user_tap_in_ui"]?.jsonPrimitive?.booleanOrNull)
    assertEquals("awaiting_user_confirmation", directCall.responseJson["status"]?.jsonPrimitive?.content)

    val namedCall =
      bridge.executeFunctionCall(
        PhoneFunctionCallingBridge.FN_PREPARE_PHONE_CALL,
        mapOf("recipient_name" to JsonPrimitive("Dr. Sen")),
      )
    assertNotNull(namedCall)
    assertEquals(PendingPhoneActionType.DIAL_PHONE, namedCall!!.pendingAction.type)
    assertEquals("", namedCall.pendingAction.targetNumber)
    assertTrue(namedCall.pendingAction.needsContactsPermission)
    assertEquals(true, namedCall.responseJson["requires_user_tap_in_ui"]?.jsonPrimitive?.booleanOrNull)

    val smsCall =
      bridge.executeFunctionCall(
        PhoneFunctionCallingBridge.FN_PREPARE_SMS_MESSAGE,
        mapOf(
          "recipient_name" to JsonPrimitive("Rahim"),
          "phone_number" to JsonPrimitive("01811223344"),
          "message_body" to JsonPrimitive("I am reaching in 10 minutes."),
        ),
      )
    assertNotNull(smsCall)
    assertEquals(PendingPhoneActionType.SEND_SMS, smsCall!!.pendingAction.type)
    assertEquals("01811223344", smsCall.pendingAction.targetNumber)
    assertEquals("I am reaching in 10 minutes.", smsCall.pendingAction.messageBody)
    assertEquals(true, smsCall.responseJson["requires_user_tap_in_ui"]?.jsonPrimitive?.booleanOrNull)
  }

  @Test
  fun `orchestrator never silently switches Gemini to Groq or retries another model by default on HTTP 503`() =
    runTest {
      val settings =
        AppSettings(
          connectionMode = ConnectionMode.DIRECT_DEV_KEYS,
          geminiApiKey = "AIzaTestKey1234567890",
          groqApiKey = "gsk_TestKey1234567890",
          allowAutomaticModelFallback = false,
        )
      val settingsRepo = fakeSettingsRepository(settings)

      val geminiModelsAttempted = mutableListOf<String>()
      var groqInvokedCount = 0

      val failingGemini =
        object : AiProvider {
          override val providerType: ProviderType = ProviderType.GEMINI

          override fun streamChat(request: AiChatRequest): Flow<AiStreamEvent> = flow {
            geminiModelsAttempted += request.model.id
            throw AiProviderException("Service unavailable (HTTP 503).", httpStatusCode = 503)
          }
        }
      val spyGroq =
        object : AiProvider {
          override val providerType: ProviderType = ProviderType.GROQ

          override fun streamChat(request: AiChatRequest): Flow<AiStreamEvent> = flow {
            groqInvokedCount++
            emit(AiStreamEvent.Delta("Should never be called"))
            emit(AiStreamEvent.Completed)
          }
        }

      val orchestrator =
        DefaultAiOrchestrator(
          modelRouter = router,
          settingsRepository = settingsRepo,
          securityValidator = validator,
          rateLimiter = ClientRateLimiter(),
          providers = mapOf(ProviderType.GEMINI to failingGemini, ProviderType.GROQ to spyGroq),
          tools = emptySet(),
        )

      val events =
        orchestrator
          .processMessage(
            OrchestrationRequest(
              conversationId = "c_gemini_no_cross",
              userPrompt = "Explain quantum tunneling briefly.",
              historyMessages = emptyList(),
              requestedModelId = VerifiedModelCatalog.DEFAULT_HYDROGEN_BACKING_MODEL_ID,
            )
          )
          .toList()

      assertEquals(0, groqInvokedCount)
      assertEquals(listOf(VerifiedModelCatalog.DEFAULT_HYDROGEN_BACKING_MODEL_ID), geminiModelsAttempted)
      val errors =
        events
          .filterIsInstance<OrchestrationEvent.StateChanged>()
          .map { it.state }
          .filterIsInstance<AiResponseState.Error>()
      assertEquals(1, errors.size)
      assertTrue(errors.first().message.contains("503"))
    }

  @Test
  fun `orchestrator retries same-provider Flash-Lite only when allowAutomaticModelFallback is enabled`() =
    runTest {
      val settings =
        AppSettings(
          connectionMode = ConnectionMode.DIRECT_DEV_KEYS,
          geminiApiKey = "AIzaTestKey1234567890",
          groqApiKey = "gsk_TestKey1234567890",
          allowAutomaticModelFallback = true,
        )
      val settingsRepo = fakeSettingsRepository(settings)

      val geminiModelsAttempted = mutableListOf<String>()
      var groqInvokedCount = 0

      val failingGemini =
        object : AiProvider {
          override val providerType: ProviderType = ProviderType.GEMINI

          override fun streamChat(request: AiChatRequest): Flow<AiStreamEvent> = flow {
            geminiModelsAttempted += request.model.id
            throw AiProviderException("Service unavailable (HTTP 503).", httpStatusCode = 503)
          }
        }
      val spyGroq =
        object : AiProvider {
          override val providerType: ProviderType = ProviderType.GROQ

          override fun streamChat(request: AiChatRequest): Flow<AiStreamEvent> = flow {
            groqInvokedCount++
            emit(AiStreamEvent.Delta("Should never be called"))
            emit(AiStreamEvent.Completed)
          }
        }

      val orchestrator =
        DefaultAiOrchestrator(
          modelRouter = router,
          settingsRepository = settingsRepo,
          securityValidator = validator,
          rateLimiter = ClientRateLimiter(),
          providers = mapOf(ProviderType.GEMINI to failingGemini, ProviderType.GROQ to spyGroq),
          tools = emptySet(),
        )

      val events =
        orchestrator
          .processMessage(
            OrchestrationRequest(
              conversationId = "c_gemini_optin_fallback",
              userPrompt = "Explain quantum tunneling briefly.",
              historyMessages = emptyList(),
              requestedModelId = VerifiedModelCatalog.DEFAULT_HYDROGEN_BACKING_MODEL_ID,
            )
          )
          .toList()

      assertEquals(0, groqInvokedCount)
      assertTrue(geminiModelsAttempted.contains(VerifiedModelCatalog.DEFAULT_HYDROGEN_BACKING_MODEL_ID))
      assertTrue(geminiModelsAttempted.contains(VerifiedModelCatalog.DEFAULT_FLASH_LITE_MODEL_ID))
      val errors =
        events
          .filterIsInstance<OrchestrationEvent.StateChanged>()
          .map { it.state }
          .filterIsInstance<AiResponseState.Error>()
      assertEquals(1, errors.size)
      assertTrue(errors.first().message.contains("503"))
    }

  @Test
  fun `orchestrator never silently switches Groq to Gemini on transient failure`() = runTest {
    val settings =
      AppSettings(
        connectionMode = ConnectionMode.DIRECT_DEV_KEYS,
        geminiApiKey = "AIzaTestKey1234567890",
        groqApiKey = "gsk_TestKey1234567890",
      )
    val settingsRepo = fakeSettingsRepository(settings)

    val groqModelsAttempted = mutableListOf<String>()
    var geminiInvokedCount = 0

    val failingGroq =
      object : AiProvider {
        override val providerType: ProviderType = ProviderType.GROQ

        override fun streamChat(request: AiChatRequest): Flow<AiStreamEvent> = flow {
          groqModelsAttempted += request.model.id
          throw AiProviderException("Groq overloaded (HTTP 503).", httpStatusCode = 503)
        }
      }
    val spyGemini =
      object : AiProvider {
        override val providerType: ProviderType = ProviderType.GEMINI

        override fun streamChat(request: AiChatRequest): Flow<AiStreamEvent> = flow {
          geminiInvokedCount++
          emit(AiStreamEvent.Delta("Should never be called"))
          emit(AiStreamEvent.Completed)
        }
      }

    val orchestrator =
      DefaultAiOrchestrator(
        modelRouter = router,
        settingsRepository = settingsRepo,
        securityValidator = validator,
        rateLimiter = ClientRateLimiter(),
        providers = mapOf(ProviderType.GROQ to failingGroq, ProviderType.GEMINI to spyGemini),
        tools = emptySet(),
      )

    val events =
      orchestrator
        .processMessage(
          OrchestrationRequest(
            conversationId = "c_groq_no_cross",
            userPrompt = "Sort this list efficiently.",
            historyMessages = emptyList(),
            requestedModelId = VerifiedModelCatalog.groqLlama70b.id,
          )
        )
        .toList()

    assertEquals(0, geminiInvokedCount)
    assertTrue(groqModelsAttempted.isNotEmpty())
    assertTrue(groqModelsAttempted.contains(VerifiedModelCatalog.FALLBACK_GROQ_MODEL_ID))
    val errors =
      events
        .filterIsInstance<OrchestrationEvent.StateChanged>()
        .map { it.state }
        .filterIsInstance<AiResponseState.Error>()
    assertEquals(1, errors.size)
  }

  @Test
  fun `orchestrator forwards PhoneActionRequested events as PendingPhoneActionTriggered`() = runTest {
    val settings =
      AppSettings(
        connectionMode = ConnectionMode.DIRECT_DEV_KEYS,
        geminiApiKey = "AIzaTestKey1234567890",
      )
    val settingsRepo = fakeSettingsRepository(settings)
    val sampleAction =
      PendingPhoneAction(
        type = PendingPhoneActionType.DIAL_PHONE,
        targetNumber = "01700000000",
        displayLabel = "Mom",
        summary = "Open dialer for Mom (01700000000).",
      )

    val fakeGemini =
      object : AiProvider {
        override val providerType: ProviderType = ProviderType.GEMINI

        override fun streamChat(request: AiChatRequest): Flow<AiStreamEvent> = flow {
          assertTrue(request.enablePhoneTools)
          emit(AiStreamEvent.PhoneActionRequested(sampleAction))
          emit(AiStreamEvent.Delta("I've prepared the dialer confirmation card for Mom."))
          emit(AiStreamEvent.Completed)
        }
      }

    val orchestrator =
      DefaultAiOrchestrator(
        modelRouter = router,
        settingsRepository = settingsRepo,
        securityValidator = validator,
        rateLimiter = ClientRateLimiter(),
        providers = mapOf(ProviderType.GEMINI to fakeGemini),
        tools = emptySet(),
      )

    val events =
      orchestrator
        .processMessage(
          OrchestrationRequest(
            conversationId = "c_phone_tool",
            userPrompt = "Call Mom on 01700000000",
            historyMessages = emptyList(),
            requestedModelId = VerifiedModelCatalog.DEFAULT_HYDROGEN_BACKING_MODEL_ID,
          )
        )
        .toList()

    val phoneEvents = events.filterIsInstance<OrchestrationEvent.PendingPhoneActionTriggered>()
    assertEquals(1, phoneEvents.size)
    assertEquals("01700000000", phoneEvents.first().action.targetNumber)
    val completed =
      events
        .filterIsInstance<OrchestrationEvent.StateChanged>()
        .map { it.state }
        .filterIsInstance<AiResponseState.Completed>()
    assertEquals(1, completed.size)
  }

  @Test
  fun `firebase AI recommendedThinkingLevel avoids MINIMAL on thinking models and uses MINIMAL on Flash-Lite`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val service = FirebaseAiLogicService(context = context, securityValidator = validator)

    val thinkingModels =
      listOf(
        "gemini-4-hydrogen",
        "gemini-3.8-flash",
      )
    thinkingModels.forEach { modelId ->
      val normalLevel = service.recommendedThinkingLevel(modelId, highReasoning = false)
      val highLevel = service.recommendedThinkingLevel(modelId, highReasoning = true)
      assertNotEquals("Model $modelId must not use MINIMAL", ThinkingLevel.MINIMAL, normalLevel)
      assertEquals(ThinkingLevel.LOW, normalLevel)
      assertEquals(ThinkingLevel.MEDIUM, highLevel)
    }
    assertEquals(
      ThinkingLevel.LOW,
      service.recommendedThinkingLevel("gemini-4-argon", highReasoning = false),
    )

    assertEquals(
      ThinkingLevel.MINIMAL,
      service.recommendedThinkingLevel("gemini-3.5-flash-lite", highReasoning = false),
    )
    assertNull(service.recommendedThinkingLevel("gemini-nano-banana-2.1"))
  }

  @Test
  fun `live connection manager builds translation system instruction and live overlay exposes translation controls`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val manager = LiveConnectionManager(context)
    val prompt =
      manager.buildSystemInstruction(
        custom = null,
        language = ResponseLanguage.AUTO,
        translationDirection = LiveTranslationDirection.BENGALI_ENGLISH,
      )
    assertTrue(prompt.contains(LiveTranslationDirection.BENGALI_ENGLISH.interpreterInstruction))

    var translationToggled = false
    var selectedDir: LiveTranslationDirection = LiveTranslationDirection.BENGALI_ENGLISH

    composeRule.setContent {
      MousomiTheme(themeMode = AppThemeMode.DARK) {
        GeminiLiveOverlay(
          voiceState = VoiceState.Idle,
          onStartListening = {},
          onStopListening = {},
          onClose = {},
          isTranslationMode = true,
          translationDirection = selectedDir,
          onToggleTranslationMode = { translationToggled = true },
          onSelectTranslationDirection = { selectedDir = it },
        )
      }
    }

    composeRule.waitForIdle()
    composeRule.onNodeWithTag("live_translate_toggle_button").assertIsDisplayed().performClick()
    assertTrue(translationToggled)

    LiveTranslationDirection.entries.forEach { dir ->
      composeRule.onNodeWithTag("live_translate_dir_${dir.name}").performScrollTo().assertIsDisplayed()
    }
    composeRule.onNodeWithTag("live_translate_dir_HINDI_ENGLISH").performClick()
    assertEquals(LiveTranslationDirection.HINDI_ENGLISH, selectedDir)
  }

  @Test
  fun `attachment bottom sheet exposes Transcribe tile and fires callback`() {
    var transcribeClicked = false

    composeRule.setContent {
      MousomiTheme(themeMode = AppThemeMode.DARK) {
        AttachmentBottomSheet(
          onPickFromGallery = {},
          onPickMultipleFromGallery = {},
          onTranscribeAudio = { transcribeClicked = true },
          onAttachSamplePreview = {},
          onDismiss = {},
        )
      }
    }

    composeRule.waitForIdle()
    composeRule
      .onNodeWithTag("attach_transcribe_audio_button")
      .performScrollTo()
      .assertIsDisplayed()
      .performClick()
    assertTrue(transcribeClicked)
  }

  @Test
  fun `drawing renderer exports valid PNG both standalone and over background photo`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val cache = TempMediaCacheManager(context)
    val strokes =
      listOf(
        AnnotationStroke(
          id = "s1",
          tool = DrawingTool.FREEHAND,
          colorArgb = 0xFF38BDF8L,
          strokeWidthPx = 10f,
          alpha = 1f,
          points = listOf(NormPoint(0.2f, 0.2f), NormPoint(0.5f, 0.45f), NormPoint(0.7f, 0.3f)),
        ),
        AnnotationStroke(
          id = "s2",
          tool = DrawingTool.CIRCLE,
          colorArgb = 0xFFEC4899L,
          strokeWidthPx = 8f,
          alpha = 1f,
          points = listOf(NormPoint(0.5f, 0.5f), NormPoint(0.65f, 0.5f)),
        ),
        AnnotationStroke(
          id = "s3",
          tool = DrawingTool.TEXT,
          colorArgb = 0xFFFFFFFFL,
          strokeWidthPx = 8f,
          alpha = 1f,
          points = listOf(NormPoint(0.3f, 0.7f)),
          textLabel = "x + 2 = 5",
        ),
      )
    val box = NormBoundingBox(0.18f, 0.18f, 0.75f, 0.75f)

    // 1. Standalone sketch (no Screen Share / no background image)
    val standaloneFile =
      DrawingBitmapRenderer.renderDrawingToFile(
        strokes = strokes,
        box = box,
        tempMediaCacheManager = cache,
        canvasWidthPx = 1080,
        canvasHeightPx = 1920,
      )
    assertNotNull(standaloneFile)
    assertTrue(standaloneFile!!.exists() && standaloneFile.length() > 100L)
    val decodedStandalone = BitmapFactory.decodeFile(standaloneFile.absolutePath)
    assertNotNull(decodedStandalone)
    assertTrue(decodedStandalone.width > 100 && decodedStandalone.height > 100)
    decodedStandalone.recycle()
    cache.cleanupFile(standaloneFile)

    // 2. Over background image
    val bgBitmap = Bitmap.createBitmap(400, 300, Bitmap.Config.ARGB_8888).apply { eraseColor(AndroidColor.DKGRAY) }
    val bgFile = cache.saveTempPng(java.io.ByteArrayOutputStream().also { bgBitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }.toByteArray(), "bg_test_")
    bgBitmap.recycle()

    val compositedFile =
      DrawingBitmapRenderer.renderDrawingToFile(
        strokes = strokes,
        box = box,
        tempMediaCacheManager = cache,
        backgroundImagePath = bgFile.absolutePath,
        canvasWidthPx = 800,
        canvasHeightPx = 1200,
      )
    assertNotNull(compositedFile)
    assertTrue(compositedFile!!.exists() && compositedFile.length() > 100L)
    val decodedComposited = BitmapFactory.decodeFile(compositedFile.absolutePath)
    assertNotNull(decodedComposited)
    assertEquals(400, decodedComposited.width)
    assertEquals(300, decodedComposited.height)
    decodedComposited.recycle()
    cache.cleanupFile(compositedFile)
    cache.cleanupFile(bgFile)
  }

  @Test
  fun `drawing overlay exposes Add to Chat action and exports drawing straight to chat callback`() {
    var attachedStrokesCount = 0
    var attachedFileExists = false

    composeRule.setContent {
      MousomiTheme(themeMode = AppThemeMode.DARK) {
        DrawingAnnotationOverlay(
          onAnalyzeMarkedRegion = { _, _ -> },
          onAttachMarkedRegion = { _, strokes, file ->
            attachedStrokesCount = strokes.size
            attachedFileExists = file != null && file.exists() && file.length() > 0L
          },
          onClose = {},
        )
      }
    }

    composeRule.waitForIdle()
    composeRule.onNodeWithTag("drawing_attach_button").assertIsDisplayed()
    composeRule.onNodeWithText("Add to Chat").assertIsDisplayed()

    composeRule.onNodeWithTag("drawing_annotation_overlay").performTouchInput {
      swipe(
        start = Offset(width * 0.25f, height * 0.25f),
        end = Offset(width * 0.65f, height * 0.35f),
        durationMillis = 150L,
      )
    }
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("drawing_attach_button").performClick()
    composeRule.waitUntil(timeoutMillis = 5_000L) { attachedStrokesCount > 0 }
    assertTrue(attachedStrokesCount >= 1)
    assertTrue(attachedFileExists)
  }

  @Test
  fun `in-app live overlay keeps UI clean without Sound Fix button`() {
    composeRule.setContent {
      MousomiTheme(themeMode = AppThemeMode.DARK) {
        GeminiLiveOverlay(
          voiceState = VoiceState.Idle,
          onStartListening = {},
          onStopListening = {},
          onClose = {},
        )
      }
    }

    composeRule.waitForIdle()
    composeRule.onNodeWithTag("live_sound_fix_button").assertDoesNotExist()
    composeRule.onNodeWithTag("live_drawer_sound_fix_button").assertDoesNotExist()
    composeRule.onNodeWithTag("live_share_screen_pill").assertIsDisplayed()
  }

  @Test
  fun `realtime router classifies Bengali and English search and maps queries accurately`() {
    val realtimeRouter = RealtimeIntelligenceRouter(TabularDataParser(Json { ignoreUnknownKeys = true }))

    assertEquals(
      IntelligenceIntent.LIVE_SEARCH,
      realtimeRouter.classifyIntent("আজকে আবহাওয়া কেমন", hasImages = false, attachments = emptyList()),
    )
    assertEquals(
      IntelligenceIntent.LIVE_SEARCH,
      realtimeRouter.classifyIntent("এখন খেলার স্কোর কি", hasImages = false, attachments = emptyList()),
    )
    assertEquals(
      IntelligenceIntent.LIVE_SEARCH,
      realtimeRouter.classifyIntent("বাজারদর কত", hasImages = false, attachments = emptyList()),
    )
    assertEquals(
      IntelligenceIntent.LIVE_SEARCH,
      realtimeRouter.classifyIntent("what's the latest today", hasImages = false, attachments = emptyList()),
    )
    assertEquals(
      IntelligenceIntent.MAPS_SEARCH,
      realtimeRouter.classifyIntent("কাছাকাছি খোলা দোকান দেখাও", hasImages = false, attachments = emptyList()),
    )
    assertEquals(
      IntelligenceIntent.MAPS_SEARCH,
      realtimeRouter.classifyIntent("open now restaurant nearby", hasImages = false, attachments = emptyList()),
    )
  }

  @Test
  fun `model router resolves gemini-4-neon and GeminiDtos serializes Maps toolConfig`() {
    val neonResult =
      router.route(
        prompt = "Latest news updates today",
        hasImages = false,
        imageCount = 0,
        requestedModelId = VerifiedModelCatalog.NEON_GROUNDING_MODEL_ID,
        settings = AppSettings(geminiApiKey = "AIzaTestKey1234567890"),
      )
    assertTrue(neonResult.isSuccess)
    val decision = neonResult.getOrThrow()
    assertEquals(VerifiedModelCatalog.NEON_GROUNDING_MODEL_ID, decision.selectedModel.id)
    assertTrue(decision.selectedModel.capabilities.supportsGoogleSearchGrounding)

    val req =
      GeminiGenerateRequest(
        contents = emptyList(),
        toolConfig =
          GeminiToolConfig(
            retrievalConfig = GeminiRetrievalConfig(latLng = GeminiLatLng(latitude = 22.5726, longitude = 88.3639))
          ),
      )
    val encoded = Json.encodeToString(req)
    assertTrue(encoded.contains("retrievalConfig"))
    assertTrue(encoded.contains("22.5726"))
    assertTrue(encoded.contains("88.3639"))
  }

  @Test
  fun `gemini grounding provider populates clean domains and favicons for Search and Maps`() = runTest {
    var lastSearchRequest: GeminiGenerateRequest? = null
    var lastMapsRequest: GeminiGenerateRequest? = null

    val fakeApi =
      object : GeminiApiService {
        override suspend fun listModels(apiKey: String, pageSize: Int): Response<GeminiModelsListResponse> =
          error("unused")

        override suspend fun streamGenerateContent(
          model: String,
          alt: String,
          apiKey: String,
          request: GeminiGenerateRequest,
        ): Response<ResponseBody> = error("unused")

        override suspend fun generateContent(
          model: String,
          apiKey: String,
          request: GeminiGenerateRequest,
        ): Response<GeminiGenerateResponse> {
          val isMaps = request.tools.orEmpty().any { it.google_maps != null }
          if (isMaps) {
            lastMapsRequest = request
            return Response.success(
              GeminiGenerateResponse(
                candidates =
                  listOf(
                    GeminiCandidate(
                      groundingMetadata =
                        GeminiGroundingMetadata(
                          groundingChunks =
                            listOf(
                              GeminiGroundingChunk(
                                maps =
                                  GeminiGroundingMaps(
                                    uri = "https://maps.google.com/?cid=12345",
                                    title = "Bengal Spice Cafe",
                                    placeId = "places/123",
                                  )
                              )
                            )
                        )
                    )
                  )
              )
            )
          } else {
            lastSearchRequest = request
            return Response.success(
              GeminiGenerateResponse(
                candidates =
                  listOf(
                    GeminiCandidate(
                      groundingMetadata =
                        GeminiGroundingMetadata(
                          groundingChunks =
                            listOf(
                              GeminiGroundingChunk(
                                web =
                                  GeminiGroundingWeb(
                                    uri = "https://vertexaisearch.cloud.google.com/grounding-api-redirect/abc",
                                    title = "reuters.com",
                                    domain = null,
                                  )
                              )
                            )
                        )
                    )
                  )
              )
            )
          }
        }

        override suspend fun predictLongRunning(
          model: String,
          apiKey: String,
          request: com.example.ai.provider.dto.GeminiLongRunningRequest,
        ) = error("unused")

        override suspend fun getOperation(operationName: String, apiKey: String) = error("unused")
      }

    val provider = GeminiGroundingSearchProvider(fakeApi, validator, androidSystemService = null)
    val settings = AppSettings(geminiApiKey = "AIzaTestKey1234567890")

    val searchResp = provider.search(SearchQueryRequest(query = "today weather kolkata"), settings).getOrThrow()
    assertNotNull(lastSearchRequest?.tools?.firstOrNull()?.google_search)
    assertEquals(1, searchResp.results.size)
    assertEquals("reuters.com", searchResp.results.first().sourceDomain)
    assertEquals(
      "https://www.google.com/s2/favicons?domain=reuters.com&sz=64",
      searchResp.results.first().faviconUrl,
    )

    val mapsResp = provider.searchMaps("open now cafe near me", settings).getOrThrow()
    assertNotNull(lastMapsRequest?.tools?.firstOrNull()?.google_maps)
    assertNull(lastMapsRequest?.toolConfig)
    assertEquals(1, mapsResp.results.size)
    assertEquals(
      "https://www.google.com/s2/favicons?domain=maps.google.com&sz=64",
      mapsResp.results.first().faviconUrl,
    )
  }

  @Test
  fun `live overlay renders waveform, dual live transcription card, transcript toggle, and error retry`() {
    var retried = false

    composeRule.setContent {
      MousomiTheme(themeMode = AppThemeMode.DARK) {
        GeminiLiveOverlay(
          voiceState = VoiceState.Error("Temporary mic interruption", isRecoverableSilence = false),
          latestUserText = "আজকে কলকাতার আবহাওয়া কেমন?",
          latestAssistantText = "আজ কলকাতার আকাশ আংশিক মেঘলা থাকবে।",
          onStartListening = { retried = true },
          onStopListening = {},
          onClose = {},
        )
      }
    }

    composeRule.waitForIdle()
    composeRule.onNodeWithTag("live_audio_waveform").performScrollTo().assertIsDisplayed()
    composeRule.onNodeWithTag("live_transcription_card").performScrollTo().assertIsDisplayed()
    composeRule.onNodeWithText("You: \"আজকে কলকাতার আবহাওয়া কেমন?\"").assertIsDisplayed()
    composeRule.onNodeWithText("Mousomi: আজ কলকাতার আকাশ আংশিক মেঘলা থাকবে।").assertIsDisplayed()
    composeRule.onNodeWithTag("live_error_banner").performScrollTo().assertIsDisplayed()
    composeRule.onNodeWithTag("live_error_retry_button").performScrollTo().performClick()
    assertTrue(retried)

    composeRule.onNodeWithTag("live_transcript_toggle").performScrollTo().performClick()
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("live_transcription_card").assertDoesNotExist()
  }

  private fun fakeSettingsRepository(initial: AppSettings): SettingsRepository =
    object : SettingsRepository {
      private val state = MutableStateFlow(initial)

      override fun observeSettings(): Flow<AppSettings> = state

      override suspend fun getSettingsSnapshot(): AppSettings = state.value

      override suspend fun saveSettings(settings: AppSettings) {
        state.value = settings
      }
    }
}
