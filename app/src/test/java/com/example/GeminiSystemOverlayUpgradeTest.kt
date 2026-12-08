package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.example.analytics.parser.TabularDataParser
import com.example.core.assistant.AssistantVisualState
import com.example.core.edge.EdgeLightStateMapper
import com.example.core.overlay.FloatingAssistantSessionStore
import com.example.core.overlay.FloatingAttachmentItem
import com.example.core.overlay.FloatingChatTurn
import com.example.core.voice.LiveVoiceSessionStatus
import com.example.core.voice.OrbReactiveFrame
import com.example.core.voice.VoiceState
import com.example.domain.model.AiResponseState
import com.example.domain.model.EdgeLightConfig
import com.example.domain.model.EdgeLightPreset
import com.example.domain.model.IntelligenceIntent
import com.example.domain.model.MediaAttachmentKind
import com.example.domain.model.NormBoundingBox
import com.example.domain.model.PendingMediaItem
import com.example.domain.model.ScreenShareStatus
import com.example.domain.model.SearchResultItem
import com.example.domain.model.SourceVerificationStatus
import com.example.domain.router.RealtimeIntelligenceRouter
import com.example.ui.components.AssistantSessionOverlayUi
import com.example.ui.components.FloatingChatPanelCard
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
class GeminiSystemOverlayUpgradeTest {

  @get:Rule val composeRule = createComposeRule()

  private val sampleEdgeParams =
    EdgeLightStateMapper.resolve(
      config =
        EdgeLightConfig(
          enabled = true,
          assistantEdgeGlowEnabled = true,
          preset = EdgeLightPreset.GEMINI_FLOW,
        ),
      responseState = AiResponseState.Idle,
      voiceState = VoiceState.Idle,
      voiceRmsNormalized = 0f,
      screenShareStatus = ScreenShareStatus.STOPPED,
      notificationAlertActive = false,
      isSystemPowerSave = false,
      currentHour = 14,
    )

  private val sampleSources =
    listOf(
      SearchResultItem(
        id = "src_1",
        title = "Gemini Multimodal Overview",
        url = "https://ai.google.dev/gemini-api/docs",
        publisher = "Google AI",
        snippet = "Official Gemini API documentation.",
        retrievedTimestampMs = 1_700_000_000_000L,
        verificationStatus = SourceVerificationStatus.VERIFIED_HTTPS,
        sourceDomain = "ai.google.dev",
      )
    )

  @Test
  fun `assistant overlay displays compact Just a sec and Minimise pills while generating`() {
    var stopClicks = 0
    var minimiseClicks = 0

    composeRule.setContent {
      MousomiTheme(themeMode = AppThemeMode.DARK) {
        AssistantSessionOverlayUi(
          visualState = AssistantVisualState.STANDARD_ASSISTANT,
          edgeLightParams = sampleEdgeParams,
          reactiveFrame = OrbReactiveFrame(),
          inputText = "",
          onInputChanged = {},
          onSendQuery = {},
          onMicClick = {},
          onLiveButtonClick = {},
          onDismissLiveToStandard = {},
          onShareScreenWithLive = {},
          onStopGeneration = { stopClicks += 1 },
          onCollapseToOrb = { minimiseClicks += 1 },
          isGenerating = true,
          assistantResponseText = "",
        )
      }
    }

    composeRule.waitForIdle()
    composeRule.onNodeWithTag("assistant_minimise_pill").assertIsDisplayed().performClick()
    composeRule.onNodeWithTag("assistant_just_a_sec_pill").assertIsDisplayed()
    composeRule.onNodeWithText("Just a sec...").assertIsDisplayed()
    composeRule.onNodeWithTag("assistant_stop_button").assertIsDisplayed().performClick()

    assertEquals(1, minimiseClicks)
    assertEquals(1, stopClicks)
  }

  @Test
  fun `assistant overlay displays bottom response sheet, sources strip, and Ask Gemini composer`() {
    composeRule.setContent {
      MousomiTheme(themeMode = AppThemeMode.DARK) {
        AssistantSessionOverlayUi(
          visualState = AssistantVisualState.STANDARD_ASSISTANT,
          edgeLightParams = sampleEdgeParams,
          reactiveFrame = OrbReactiveFrame(),
          inputText = "",
          onInputChanged = {},
          onSendQuery = {},
          onMicClick = {},
          onLiveButtonClick = {},
          onDismissLiveToStandard = {},
          onShareScreenWithLive = {},
          isGenerating = false,
          assistantResponseText = "Here are your verified Gemini findings.",
          responseSources = sampleSources,
        )
      }
    }

    composeRule.waitForIdle()
    composeRule.onNodeWithTag("assistant_minimise_pill").assertIsDisplayed()
    composeRule.onNodeWithTag("assistant_response_markdown").assertIsDisplayed()
    composeRule.onNodeWithTag("assistant_sources_strip").assertIsDisplayed()
    composeRule.onNodeWithText("Sources (1)").assertIsDisplayed()
    composeRule.onNodeWithText("Gemini Multimodal Overview").assertIsDisplayed()
    composeRule.onNodeWithTag("assistant_bottom_chat_bar").assertIsDisplayed()
    composeRule.onNodeWithText("Ask Gemini").assertIsDisplayed()
  }

  @Test
  fun `assistant overlay toggles Deep Search placeholder and dispatches Deep Search pill click`() {
    var deepSearchToggles = 0

    composeRule.setContent {
      MousomiTheme(themeMode = AppThemeMode.DARK) {
        AssistantSessionOverlayUi(
          visualState = AssistantVisualState.STANDARD_ASSISTANT,
          edgeLightParams = sampleEdgeParams,
          reactiveFrame = OrbReactiveFrame(),
          inputText = "",
          onInputChanged = {},
          onSendQuery = {},
          onMicClick = {},
          onLiveButtonClick = {},
          onDismissLiveToStandard = {},
          onShareScreenWithLive = {},
          isDeepSearchEnabled = true,
          onToggleDeepSearch = { deepSearchToggles += 1 },
        )
      }
    }

    composeRule.waitForIdle()
    composeRule.onNodeWithTag("assistant_deep_search_pill").assertIsDisplayed().performClick()
    composeRule.onNodeWithTag("assistant_active_deep_search_badge").assertIsDisplayed()
    composeRule.onNodeWithText("Deep Search with Gemini...").assertIsDisplayed()
    assertEquals(1, deepSearchToggles)
  }

  @Test
  fun `assistant overlay shows Analyze Video chip for attached video and dispatches query`() {
    var sentPrompt: String? = null
    val videoAtt =
      FloatingAttachmentItem(
        id = "vid_1",
        uriString = "file:///tmp/sample_clip.mp4",
        label = "sample_clip.mp4",
        isVideo = true,
        mimeType = "video/mp4",
      )

    composeRule.setContent {
      MousomiTheme(themeMode = AppThemeMode.DARK) {
        AssistantSessionOverlayUi(
          visualState = AssistantVisualState.STANDARD_ASSISTANT,
          edgeLightParams = sampleEdgeParams,
          reactiveFrame = OrbReactiveFrame(),
          inputText = "",
          onInputChanged = {},
          onSendQuery = { sentPrompt = it },
          onMicClick = {},
          onLiveButtonClick = {},
          onDismissLiveToStandard = {},
          onShareScreenWithLive = {},
          pendingAttachments = listOf(videoAtt),
        )
      }
    }

    composeRule.waitForIdle()
    composeRule.onNodeWithText("Ask Gemini about this video...").assertIsDisplayed()
    composeRule.onNodeWithTag("assistant_analyze_video_chip").assertIsDisplayed().performClick()
    assertTrue(sentPrompt?.contains("Analyze this video", ignoreCase = true) == true)
  }

  @Test
  fun `assistant overlay shows floating Edit images pill when selection is confirmed`() {
    var editClicks = 0

    composeRule.setContent {
      MousomiTheme(themeMode = AppThemeMode.DARK) {
        AssistantSessionOverlayUi(
          visualState = AssistantVisualState.STANDARD_ASSISTANT,
          edgeLightParams = sampleEdgeParams,
          reactiveFrame = OrbReactiveFrame(),
          inputText = "",
          onInputChanged = {},
          onSendQuery = {},
          onMicClick = {},
          onLiveButtonClick = {},
          onDismissLiveToStandard = {},
          onShareScreenWithLive = {},
          isDrawingMode = false,
          confirmedSelectionBox = NormBoundingBox(0.1f, 0.2f, 0.9f, 0.5f),
          onEditSelectionImage = { editClicks += 1 },
        )
      }
    }

    composeRule.waitForIdle()
    composeRule.onNodeWithTag("assistant_edit_images_pill").assertIsDisplayed().performClick()
    assertEquals(1, editClicks)
  }

  @Test
  fun `FloatingChatPanelCard displays Minimise and Just a sec pill while thinking`() {
    var stopClicks = 0
    var minimiseClicks = 0

    composeRule.setContent {
      MousomiTheme(themeMode = AppThemeMode.DARK) {
        FloatingChatPanelCard(
          promptText = "",
          turns = listOf(FloatingChatTurn(isUser = false, text = "")),
          pendingAttachments = emptyList(),
          previewingAttachment = null,
          liveUserTranscript = "",
          activeModelLabel = "Gemini 2.5 Flash",
          statusBanner = null,
          responseState = AiResponseState.Thinking(),
          voiceState = VoiceState.Idle,
          liveStatus = LiveVoiceSessionStatus.Disconnected,
          isPaused = false,
          maxCardHeightDp = 520,
          onPromptChanged = {},
          onSendPrompt = {},
          onAttachImage = {},
          onStartScreenSelection = {},
          onRemoveAttachment = {},
          onOpenAttachmentPreview = {},
          onToggleVoice = {},
          onTogglePause = {},
          onEndLive = {},
          onClearHistory = {},
          onExpandApp = {},
          onMinimizePanel = { minimiseClicks += 1 },
          onStopGeneration = { stopClicks += 1 },
        )
      }
    }

    composeRule.waitForIdle()
    composeRule.onNodeWithTag("floating_minimise_pill").assertIsDisplayed().performClick()
    composeRule.onNodeWithTag("floating_just_a_sec_pill").assertIsDisplayed()
    composeRule.onNodeWithTag("floating_stop_generation_button").assertIsDisplayed().performClick()

    assertEquals(1, minimiseClicks)
    assertEquals(1, stopClicks)
  }

  @Test
  fun `FloatingChatPanelCard displays Gemini pills, video chip, and verified sources when ready`() {
    var deepSearchClicks = 0
    var videoPickerClicks = 0
    var analyzeVideoPrompt: String? = null

    val videoAttachment =
      FloatingAttachmentItem(
        id = "f_vid_1",
        uriString = "file:///tmp/demo_video.mp4",
        label = "demo_video.mp4",
        isVideo = true,
        mimeType = "video/mp4",
      )

    composeRule.setContent {
      MousomiTheme(themeMode = AppThemeMode.DARK) {
        FloatingChatPanelCard(
          promptText = "",
          turns = emptyList(),
          pendingAttachments = listOf(videoAttachment),
          previewingAttachment = null,
          liveUserTranscript = "",
          activeModelLabel = "Gemini 2.5 Flash",
          statusBanner = null,
          responseState = AiResponseState.Idle,
          voiceState = VoiceState.Idle,
          liveStatus = LiveVoiceSessionStatus.Disconnected,
          isPaused = false,
          maxCardHeightDp = 520,
          onPromptChanged = {},
          onSendPrompt = { analyzeVideoPrompt = it },
          onAttachImage = {},
          onStartScreenSelection = {},
          onRemoveAttachment = {},
          onOpenAttachmentPreview = {},
          onToggleVoice = {},
          onTogglePause = {},
          onEndLive = {},
          onClearHistory = {},
          onExpandApp = {},
          onMinimizePanel = {},
          isDeepSearchEnabled = false,
          onToggleDeepSearch = { deepSearchClicks += 1 },
          onAttachVideo = { videoPickerClicks += 1 },
          sources = sampleSources,
        )
      }
    }

    composeRule.waitForIdle()
    composeRule.onNodeWithTag("floating_minimise_pill").assertIsDisplayed()
    composeRule.onNodeWithTag("share_screen_with_live_pill").assertIsDisplayed()
    composeRule.onNodeWithTag("floating_deep_search_pill").assertIsDisplayed().performClick()
    composeRule.onNodeWithTag("floating_video_picker_button").assertIsDisplayed().performClick()
    composeRule.onNodeWithTag("floating_sources_strip").assertIsDisplayed()
    composeRule.onNodeWithTag("floating_chip_analyze_video").assertIsDisplayed().performClick()

    assertEquals(1, deepSearchClicks)
    assertEquals(1, videoPickerClicks)
    assertTrue(analyzeVideoPrompt?.contains("Analyze this video", ignoreCase = true) == true)
  }

  @Test
  fun `RealtimeIntelligenceRouter classifies deputy search, deep search, and video attachments properly`() {
    val router = RealtimeIntelligenceRouter(TabularDataParser(Json { ignoreUnknownKeys = true }))

    assertEquals(
      IntelligenceIntent.DEEP_RESEARCH,
      router.classifyIntent(
        prompt = "run deputy search on latest quantum chips",
        hasImages = false,
        attachments = emptyList(),
      ),
    )
    assertEquals(
      IntelligenceIntent.DEEP_RESEARCH,
      router.classifyIntent(
        prompt = "deep search on Android 16 battery optimizations",
        hasImages = false,
        attachments = emptyList(),
      ),
    )
    assertEquals(
      IntelligenceIntent.VIDEO_INTELLIGENCE,
      router.classifyIntent(
        prompt = "what happens here",
        hasImages = false,
        attachments =
          listOf(
            PendingMediaItem(
              id = "v1",
              uriString = "file:///tmp/vid.mp4",
              displayName = "vid.mp4",
              mimeType = "video/mp4",
              byteSize = 1024L,
              kind = MediaAttachmentKind.VIDEO,
            )
          ),
      ),
    )
  }

  @Test
  fun `FloatingAssistantSessionStore tracks Deep Search toggle, sources, and video attachment flags`() {
    val store = FloatingAssistantSessionStore()
    assertFalse(store.state.value.isDeepSearchEnabled)

    store.toggleDeepSearch()
    assertTrue(store.state.value.isDeepSearchEnabled)

    store.setLatestSources(sampleSources)
    assertEquals(1, store.state.value.latestSources.size)

    val vid =
      FloatingAttachmentItem(
        id = "vid_store_1",
        uriString = "content://media/video/12",
        label = "clip.mp4",
        isVideo = true,
      )
    store.attachImage(vid)
    assertEquals(1, store.state.value.pendingAttachments.size)
    assertTrue(store.state.value.pendingAttachments.first().isVideo)
    assertEquals("video/mp4", store.state.value.pendingAttachments.first().mimeType)
  }
}
