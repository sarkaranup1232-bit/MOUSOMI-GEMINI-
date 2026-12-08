package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.example.core.accessibility.AccessibilityWorkflowState
import com.example.core.image.ImageProcessor
import com.example.core.security.SecurityValidator
import com.example.core.voice.SpeechToTextGateway
import com.example.core.voice.TextToSpeechGateway
import com.example.core.voice.VoiceController
import com.example.domain.model.AppSettings
import com.example.domain.model.DomainConversation
import com.example.domain.model.DomainMessage
import com.example.domain.model.NotificationSummaryRecord
import com.example.domain.model.VoicePreferences
import com.example.domain.orchestrator.AiOrchestrator
import com.example.domain.orchestrator.OrchestrationEvent
import com.example.domain.orchestrator.OrchestrationRequest
import com.example.domain.repository.ChatRepository
import com.example.domain.repository.SettingsRepository
import com.example.ui.components.FloatingWindowAlertAgentCard
import com.example.ui.theme.AppThemeMode
import com.example.ui.theme.MousomiTheme
import com.example.ui.viewmodel.MousomiViewModel
import java.io.File
import java.io.FileOutputStream
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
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
class ScopedEdgeAndFloatingAlertRobolectricTest {

  @get:Rule val composeRule = createComposeRule()

  @Test
  fun `floating window alert live agent card renders safe alert, quick commands, and stop actions`() {
    var ranCmd: String? = null
    var readAloudClicked = false
    var emergencyStopped = false

    val sampleAlert =
      NotificationSummaryRecord(
        id = "alert_1",
        packageName = "com.whatsapp",
        appLabel = "WhatsApp",
        title = "Anup",
        summary = "Please check the latest room photo.",
        importanceLevel = "High",
        suggestedDraftReply = "Checking it right now.",
        receivedAtMs = 1_700_000_000_000L,
      )

    composeRule.setContent {
      MousomiTheme(themeMode = AppThemeMode.DARK) {
        FloatingWindowAlertAgentCard(
          activeAlert = sampleAlert,
          recentAlertsCount = 1,
          accessibilityState = AccessibilityWorkflowState(isServiceConnected = true, activePackageName = "com.whatsapp"),
          agentStatusMessage = "Live Agent Ready",
          isPaused = false,
          onReadAlertAloud = { readAloudClicked = true },
          onAskAgentAboutAlert = {},
          onDismissAlertItem = {},
          onRunAgentCommand = { ranCmd = it },
          onTogglePause = {},
          onEmergencyStop = { emergencyStopped = true },
          onDismissWindow = {},
        )
      }
    }

    composeRule.onNodeWithTag("floating_alert_agent_card").assertIsDisplayed()
    composeRule.onNodeWithTag("floating_alert_notification_box").assertIsDisplayed()
    composeRule.onNodeWithText("WhatsApp • High").assertIsDisplayed()
    composeRule.onNodeWithTag("floating_alert_read_aloud_button").performClick()
    assertTrue(readAloudClicked)

    composeRule.onNodeWithTag("floating_agent_quick_scroll_down").performScrollTo().performClick()
    assertEquals("scroll down", ranCmd)

    composeRule.onNodeWithTag("floating_alert_emergency_stop_button").performScrollTo().performClick()
    assertTrue(emergencyStopped)
  }

  @Test
  fun `viewmodel live video camera toggles, captures photos, and cycles next photo cleanly`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val vm = createTestViewModel(context)

    assertFalse(vm.uiState.value.isLiveVideoCameraEnabled)
    vm.onToggleLiveVideoCamera(true)
    assertTrue(vm.uiState.value.isLiveVideoCameraEnabled)

    val f1 = File(context.cacheDir, "live_cam_test_1.jpg").also { FileOutputStream(it).use { s -> s.write(byteArrayOf(1, 2, 3)) } }
    val f2 = File(context.cacheDir, "live_cam_test_2.jpg").also { FileOutputStream(it).use { s -> s.write(byteArrayOf(4, 5, 6)) } }

    vm.onAnalyzeLiveCameraPhoto(f1, "Inspect photo 1")
    vm.onAnalyzeLiveCameraPhoto(f2, "Inspect photo 2")

    assertEquals(2, vm.uiState.value.liveCapturedPhotoPaths.size)
    assertEquals(1, vm.uiState.value.liveSelectedPhotoIndex)

    vm.onSelectLiveCapturedPhoto(0)
    assertEquals(0, vm.uiState.value.liveSelectedPhotoIndex)

    vm.onCycleNextLiveCapturedPhoto()
    assertEquals(1, vm.uiState.value.liveSelectedPhotoIndex)
  }

  private fun createTestViewModel(context: Context): MousomiViewModel {
    val fakeOrchestrator =
      object : AiOrchestrator {
        override fun processMessage(request: OrchestrationRequest): Flow<OrchestrationEvent> = flow {}
        override fun deriveConversationTitle(firstPrompt: String): String = firstPrompt.take(24)
      }
    val fakeRepo =
      object : ChatRepository {
        private val convs = MutableStateFlow<List<DomainConversation>>(emptyList())
        private val msgs = MutableStateFlow<List<DomainMessage>>(emptyList())
        override fun observeConversations() = convs
        override fun observeMessages(conversationId: String) = msgs.map { it.filter { m -> m.conversationId == conversationId } }
        override suspend fun getMessagesSnapshot(conversationId: String) = emptyList<DomainMessage>()
        override suspend fun ensureConversation(conversationId: String, initialTitle: String) =
          DomainConversation(conversationId, initialTitle, 0L, 0L)
        override suspend fun updateConversationTitle(conversationId: String, title: String) = Unit
        override suspend fun upsertMessage(message: DomainMessage) = Unit
        override suspend fun deleteConversation(conversationId: String) = Unit
        override suspend fun deleteMessage(messageId: String) = Unit
        override suspend fun deleteMessagesFrom(conversationId: String, fromTimestampMs: Long) = Unit
      }
    val fakeSettings =
      object : SettingsRepository {
        private val flow = MutableStateFlow(AppSettings())
        override fun observeSettings() = flow
        override suspend fun getSettingsSnapshot() = flow.value
        override suspend fun saveSettings(settings: AppSettings) {
          flow.value = settings
        }
      }
    val fakeVoice =
      VoiceController(
        sttGateway =
          object : SpeechToTextGateway {
            override fun startListening(languageTag: String, onPartial: (String) -> Unit, onFinal: (String) -> Unit, onError: (String) -> Unit) = Unit
            override fun stopListening() = Unit
            override fun release() = Unit
          },
        ttsGateway =
          object : TextToSpeechGateway {
            override fun speak(messageId: String, text: String, preferences: VoicePreferences, onStart: (String) -> Unit, onDone: () -> Unit, onError: (String) -> Unit) = Unit
            override fun stop() = Unit
            override fun release() = Unit
          },
      )
    return MousomiViewModel(
      aiOrchestrator = fakeOrchestrator,
      chatRepository = fakeRepo,
      settingsRepository = fakeSettings,
      imageProcessor = ImageProcessor(context),
      voiceController = fakeVoice,
      securityValidator = SecurityValidator(),
    )
  }
}
