package com.example

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.example.analytics.parser.TabularDataParser
import com.example.core.device.AgentCommandIntent
import com.example.core.device.AssistantAgentCommandRouter
import com.example.core.edge.EdgeLightStateMapper
import com.example.core.voice.VoiceState
import com.example.domain.auth.AuthUserSession
import com.example.domain.model.AiResponseState
import com.example.domain.model.EdgeLightConfig
import com.example.domain.model.EdgeLightVisualState
import com.example.domain.model.IntelligenceIntent
import com.example.domain.model.ScreenShareStatus
import com.example.domain.model.VerifiedModelCatalog
import com.example.domain.router.RealtimeIntelligenceRouter
import com.example.ui.components.AndroidBridgeExportSheet
import com.example.ui.components.GeminiWelcomeCanvas
import com.example.ui.theme.AppThemeMode
import com.example.ui.theme.MousomiTheme
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MasterPromptFeatureVerificationTest {

  @get:Rule val composeRule = createComposeRule()

  @Test
  fun `welcome canvas renders first name greeting for signed in user and omits fake HACKER name`() {
    val signedIn = AuthUserSession(isSignedIn = true, isGuest = false, displayName = "Aarav Chatterjee")
    composeRule.setContent {
      MousomiTheme(themeMode = AppThemeMode.DARK) {
        GeminiWelcomeCanvas(
          suggestions = emptyList(),
          onSuggestionClick = {},
          authSession = signedIn,
        )
      }
    }
    composeRule.onNodeWithText("Hello, ", substring = true).assertIsDisplayed()
    composeRule.onNodeWithText("Aarav").assertIsDisplayed()
    composeRule.onAllNodesWithText("HACKER").assertCountEquals(0)
  }

  @Test
  fun `edge light obeys 3s screen share pulse rule and hides after pulse ends`() {
    val config = EdgeLightConfig(enabled = true, notificationAlertPulseEnabled = true)

    val duringPulse =
      EdgeLightStateMapper.resolve(
        config = config,
        responseState = AiResponseState.Idle,
        voiceState = VoiceState.Idle,
        voiceRmsNormalized = 0f,
        screenShareStatus = ScreenShareStatus.ACTIVE,
        notificationAlertActive = false,
        isSystemPowerSave = false,
        currentHour = 12,
        allowIdleAmbient = false,
        screenSharePulseActive = true,
      )
    assertTrue(duringPulse.isVisible)
    assertEquals(EdgeLightVisualState.GENERATING, duringPulse.visualState)

    val afterPulseWhileStillSharing =
      EdgeLightStateMapper.resolve(
        config = config,
        responseState = AiResponseState.Idle,
        voiceState = VoiceState.Idle,
        voiceRmsNormalized = 0f,
        screenShareStatus = ScreenShareStatus.ACTIVE,
        notificationAlertActive = false,
        isSystemPowerSave = false,
        currentHour = 12,
        allowIdleAmbient = false,
        screenSharePulseActive = false,
      )
    assertFalse(afterPulseWhileStillSharing.isVisible)
    assertEquals(EdgeLightVisualState.IDLE, afterPulseWhileStillSharing.visualState)
  }

  @Test
  fun `verified model catalog contains only Dec 2026 models and zero retired models`() {
    val allIds = VerifiedModelCatalog.sevenSelectableModels.map { it.id } +
      listOf(
        VerifiedModelCatalog.DEFAULT_HYDROGEN_BACKING_MODEL_ID,
        VerifiedModelCatalog.DEFAULT_LIVE_AUDIO_MODEL_ID,
        VerifiedModelCatalog.FLAGSHIP_FLASH_38_ID,
        VerifiedModelCatalog.DEFAULT_FLASH_LITE_MODEL_ID,
        VerifiedModelCatalog.NEON_GROUNDING_MODEL_ID,
        VerifiedModelCatalog.TRANSCRIBE_MODEL_ID,
      )
    allIds.forEach { id ->
      assertFalse("Retired 2.5 found in $id", id.contains("gemini-2.5", ignoreCase = true))
      assertFalse("Retired 2.0 found in $id", id.contains("gemini-2.0", ignoreCase = true))
      assertFalse("Retired 1.5 found in $id", id.contains("1.5"))
    }
    assertEquals("gemini-4-hydrogen", VerifiedModelCatalog.DEFAULT_HYDROGEN_BACKING_MODEL_ID)
    assertEquals("gemini-4-live", VerifiedModelCatalog.DEFAULT_LIVE_AUDIO_MODEL_ID)
  }

  @Test
  fun `agent router and realtime router classify torch and Bengali maps navigation cleanly`() {
    val cmdRouter = AssistantAgentCommandRouter()
    val intelRouter = RealtimeIntelligenceRouter(TabularDataParser(Json { ignoreUnknownKeys = true }))

    val torchOn = cmdRouter.classify("turn on flashlight")
    assertTrue(torchOn is AgentCommandIntent.ToggleTorch && torchOn.enable == true)

    val torchBengaliOff = cmdRouter.classify("টর্চ বন্ধ করো")
    assertTrue(torchBengaliOff is AgentCommandIntent.ToggleTorch && torchBengaliOff.enable == false)

    val wifiToggle = cmdRouter.classify("turn off wifi")
    assertTrue(wifiToggle is AgentCommandIntent.UnsupportedSilentToggle)

    val bengaliMaps = cmdRouter.classify("কলকাতা এয়ারপোর্ট যাওয়ার রাস্তা দেখাও")
    assertTrue(bengaliMaps is AgentCommandIntent.NavigateMaps)
    assertEquals("কলকাতা এয়ারপোর্ট", (bengaliMaps as AgentCommandIntent.NavigateMaps).destination)

    val intent =
      intelRouter.classifyIntent(
        prompt = "কলকাতা এয়ারপোর্ট যাওয়ার রাস্তা দেখাও",
        hasImages = false,
        attachments = emptyList(),
      )
    assertEquals(IntelligenceIntent.MAPS_SEARCH, intent)
  }

  @Test
  fun `android bridge export sheet switches tabs and triggers copy callback`() {
    var copiedMsg = ""
    composeRule.setContent {
      MousomiTheme(themeMode = AppThemeMode.DARK) {
        AndroidBridgeExportSheet(
          onNotifyCopied = { copiedMsg = it },
          onDismiss = {},
        )
      }
    }

    composeRule.onNodeWithTag("android_bridge_export_sheet").assertIsDisplayed()
    composeRule.onNodeWithTag("bridge_tab_borderlight").performClick()
    composeRule.onNodeWithText("BorderLightOverlayService.kt", substring = true).assertIsDisplayed()
    composeRule.onNodeWithTag("bridge_copy_button").performClick()
    composeRule.waitForIdle()
    assertTrue(copiedMsg.contains("BorderLightOverlayService.kt"))
  }
}
