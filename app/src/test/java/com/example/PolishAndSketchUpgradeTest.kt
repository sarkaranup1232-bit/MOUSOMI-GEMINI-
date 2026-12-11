package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.example.core.edge.EdgeLightStateMapper
import com.example.core.image.LocalPhotoEditorEngine
import com.example.core.voice.VoiceState
import com.example.domain.model.AiResponseState
import com.example.domain.model.AppSettings
import com.example.domain.model.EdgeLightConfig
import com.example.domain.model.EdgeLightIntensity
import com.example.domain.model.EdgeLightPreset
import com.example.domain.model.OperatingMode
import com.example.domain.model.ScreenShareStatus
import com.example.domain.model.VerifiedModelCatalog
import com.example.domain.router.DefaultModelRouter
import com.example.ui.components.FloatingLivePopupCard
import com.example.ui.components.normalizeSiteDomain
import com.example.ui.components.resolveSiteBrandSticker
import com.example.ui.model.AiModelOption
import com.example.ui.screens.GeminiLiveOverlay
import com.example.ui.screens.ImageToolsBottomSheet
import com.example.ui.screens.ModelSelectionBottomSheet
import com.example.ui.theme.AppThemeMode
import com.example.ui.theme.MousomiTheme
import java.io.File
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PolishAndSketchUpgradeTest {

  @get:Rule val composeRule = createComposeRule()

  @Test
  fun `edge light brightness is softened while preserving intensity differentiation and power save`() {
    val active =
      EdgeLightStateMapper.resolve(
        config = EdgeLightConfig(enabled = true, intensity = EdgeLightIntensity.BRIGHT, preset = EdgeLightPreset.GEMINI_FLOW),
        responseState = AiResponseState.Idle,
        voiceState = VoiceState.Listening(),
        voiceRmsNormalized = 0.7f,
        screenShareStatus = ScreenShareStatus.STOPPED,
        notificationAlertActive = false,
        isSystemPowerSave = false,
        currentHour = 12,
      )
    val soft =
      EdgeLightStateMapper.resolve(
        config = EdgeLightConfig(enabled = true, intensity = EdgeLightIntensity.SUBTLE, preset = EdgeLightPreset.GEMINI_FLOW),
        responseState = AiResponseState.Idle,
        voiceState = VoiceState.Idle,
        voiceRmsNormalized = 0f,
        screenShareStatus = ScreenShareStatus.STOPPED,
        notificationAlertActive = false,
        isSystemPowerSave = false,
        currentHour = 12,
      )
    val powerSave =
      EdgeLightStateMapper.resolve(
        config = EdgeLightConfig(enabled = true, intensity = EdgeLightIntensity.BRIGHT, preset = EdgeLightPreset.GEMINI_FLOW, batterySaverMode = true),
        responseState = AiResponseState.Idle,
        voiceState = VoiceState.Listening(),
        voiceRmsNormalized = 0.7f,
        screenShareStatus = ScreenShareStatus.STOPPED,
        notificationAlertActive = false,
        isSystemPowerSave = true,
        currentHour = 12,
      )

    assertTrue(active.brightness in 0.58f..0.86f)
    assertTrue(soft.brightness < active.brightness)
    assertTrue(powerSave.brightness <= 0.45f)
  }

  @Test
  fun `source logo sticker normalizes domains and resolves distinctive brand badges`() {
    assertEquals("en.wikipedia.org", normalizeSiteDomain("https://www.en.wikipedia.org/wiki/Kotlin"))
    assertEquals("github.com", normalizeSiteDomain("https://m.github.com/google/guava?tab=readme"))

    val yt = resolveSiteBrandSticker("https://youtu.be/abc123")
    assertTrue(yt.isPlayBadge)

    val wiki = resolveSiteBrandSticker("https://en.wikipedia.org/wiki/Bangladesh")
    assertEquals("W", wiki.monogram)

    val gh = resolveSiteBrandSticker("https://github.com/android")
    assertEquals("GH", gh.monogram)

    val bbc = resolveSiteBrandSticker("https://www.bbc.com/news")
    assertEquals("BBC", bbc.monogram)

    val unknown = resolveSiteBrandSticker("https://quantumdynamics.example.org/paper")
    assertEquals("Q", unknown.monogram)
    assertTrue(unknown.resolvedFaviconUrl!!.contains("quantumdynamics.example.org"))
  }

  @Test
  fun `local photo editor converts bitmap to both pencil sketch and charcoal sketch on device`() =
    runTest {
      val context = ApplicationProvider.getApplicationContext<Context>()
      val engine = LocalPhotoEditorEngine(context)

      val srcBmp = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888)
      for (y in 0 until 64) {
        for (x in 0 until 64) {
          val color =
            if (x in 16..48 && y in 16..48) Color.rgb(32, 68, 190)
            else Color.rgb(235, 232, 224)
          srcBmp.setPixel(x, y, color)
        }
      }
      val srcFile = File(context.cacheDir, "sketch_unit_src.png")
      srcFile.outputStream().use { srcBmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
      srcBmp.recycle()

      val pencilResult = engine.convertToSketch(srcFile.absolutePath, charcoalMode = false)
      assertTrue(pencilResult.isSuccess)
      val pencilFile = pencilResult.getOrThrow()
      assertTrue(pencilFile.exists() && pencilFile.length() > 100L)

      val charcoalResult = engine.convertToSketch("file://${srcFile.absolutePath}", charcoalMode = true)
      assertTrue(charcoalResult.isSuccess)
      val charcoalFile = charcoalResult.getOrThrow()
      assertTrue(charcoalFile.exists() && charcoalFile.length() > 100L)
      assertNotEquals(pencilFile.readBytes().toList(), charcoalFile.readBytes().toList())
    }

  @Test
  fun `gemini live overlay hides welcome banner error and transcript popups when typing in follow-up input`() {
    var dismissCalls = 0
    composeRule.setContent {
      MousomiTheme(themeMode = AppThemeMode.DARK) {
        GeminiLiveOverlay(
          voiceState = VoiceState.Error("Temporary network hiccup"),
          latestAssistantText = "Sample live reply",
          liveWelcomeBanner = "Mousomi Live ready in Gemini voice mode.",
          onDismissWelcomeBanner = { dismissCalls += 1 },
          onStartListening = {},
          onStopListening = {},
          onClose = {},
        )
      }
    }

    composeRule.waitForIdle()
    composeRule.onNodeWithTag("live_welcome_banner_card").assertExists()
    composeRule.onNodeWithTag("live_error_banner").assertExists()
    composeRule.onNodeWithTag("live_transcription_card").assertExists()

    composeRule.onNodeWithTag("live_plus_options_button").performClick()
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("live_follow_up_input").performTextInput("Hello Mousomi")
    composeRule.waitForIdle()

    composeRule.onNodeWithTag("live_welcome_banner_card").assertDoesNotExist()
    composeRule.onNodeWithTag("live_error_banner").assertDoesNotExist()
    composeRule.onNodeWithTag("live_transcription_card").assertDoesNotExist()
    assertTrue(dismissCalls >= 1)
  }

  @Test
  fun `floating live popup renders clean 3-tool layout for screen share, live camera, and mousomi lens`() {
    composeRule.setContent {
      MousomiTheme(themeMode = AppThemeMode.DARK) {
        FloatingLivePopupCard(
          liveStatusLabel = "Voice Active",
          isMicActive = true,
          hasMicPermission = true,
          isPaused = false,
          isMuted = false,
          isThinking = false,
          isScreenShareActive = false,
          voiceRmsNormalized = 0.35f,
          onToggleMute = {},
          onToggleScreenShare = {},
          onOpenLiveCamera = {},
          onOpenMousomiLens = {},
          onClosePopup = {},
        )
      }
    }

    composeRule.waitForIdle()
    composeRule.onNodeWithTag("floating_live_screen_share_button").assertIsDisplayed()
    composeRule.onNodeWithTag("floating_live_camera_button").assertIsDisplayed()
    composeRule.onNodeWithTag("floating_live_lens_button").assertIsDisplayed()
    composeRule.onNodeWithTag("floating_live_follow_up_input").assertDoesNotExist()
  }

  @Test
  fun `all operating modes and current gemini models route cleanly`() {
    val router = DefaultModelRouter()
    val settings =
      AppSettings(
        geminiApiKey = "test-key-placeholder-for-routing-check",
        hydrogenBackingModelId = VerifiedModelCatalog.FLAGSHIP_FLASH_38_ID,
      )

    OperatingMode.entries.forEach { mode ->
      val decision =
        router.routeWithOperatingMode(
          prompt = "Explain quantum computing",
          hasImages = false,
          imageCount = 0,
          requestedModelId = VerifiedModelCatalog.MOUSOMI_AUTO_SLOT_ID,
          settings = settings,
          operatingMode = mode,
        )
      assertTrue("Expected mode $mode to route cleanly", decision.isSuccess)
      assertEquals(mode, decision.getOrThrow().operatingMode)
    }

    val flashLiteDecision =
      router.routeWithOperatingMode(
        prompt = "Quick answer",
        hasImages = false,
        imageCount = 0,
        requestedModelId = VerifiedModelCatalog.FAST_FLASH_LITE_31_ID,
        settings = settings,
        operatingMode = OperatingMode.NORMAL_CHAT,
      )
    assertTrue(flashLiteDecision.isSuccess)
    assertEquals(VerifiedModelCatalog.FAST_FLASH_LITE_31_ID, flashLiteDecision.getOrThrow().selectedModel.id)
  }

  @Test
  fun `image tools sheet shows photo sketch tile`() {
    var pickedAction = ""

    composeRule.setContent {
      MousomiTheme(themeMode = AppThemeMode.LIGHT) {
        ImageToolsBottomSheet(
          onSelectImageAction = { pickedAction = it },
          onDismiss = {},
        )
      }
    }
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("img_tool_sketch").assertIsDisplayed().performClick()
    assertEquals("photo_to_sketch", pickedAction)
  }

  @Test
  fun `model selection sheet includes 3_1 flash lite flagship mode`() {
    var pickedModelId = ""

    composeRule.setContent {
      MousomiTheme(themeMode = AppThemeMode.DARK) {
        ModelSelectionBottomSheet(
          selectedModel = AiModelOption.GEMINI_4_HYDROGEN,
          onSelectModel = {},
          onDismiss = {},
          onSelectFlagshipMode = { id, _ -> pickedModelId = id },
        )
      }
    }
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("flagship_mode_${VerifiedModelCatalog.FAST_FLASH_LITE_31_ID}")
      .performScrollTo()
      .performClick()
    assertEquals(VerifiedModelCatalog.FAST_FLASH_LITE_31_ID, pickedModelId)
  }
}
