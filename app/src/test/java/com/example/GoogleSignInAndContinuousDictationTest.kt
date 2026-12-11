package com.example

import android.app.Activity
import android.content.Context
import android.os.Looper
import android.speech.SpeechRecognizer
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.example.core.image.ImageProcessor
import com.example.core.security.SecurityValidator
import com.example.core.voice.SpeechRecognizerDiagnostics
import com.example.core.voice.SpeechToTextGateway
import com.example.core.voice.TextToSpeechGateway
import com.example.core.voice.VoiceController
import com.example.core.voice.VoiceState
import com.example.domain.auth.AuthUserSession
import com.example.domain.auth.EntitlementTier
import com.example.domain.auth.GoogleSignInOutcome
import com.example.domain.auth.OptionalAuthGateway
import com.example.domain.model.AppSettings
import com.example.domain.model.DomainConversation
import com.example.domain.model.DomainMessage
import com.example.domain.model.ResponseLanguage
import com.example.domain.model.VoicePreferences
import com.example.domain.orchestrator.AiOrchestrator
import com.example.domain.orchestrator.OrchestrationEvent
import com.example.domain.orchestrator.OrchestrationRequest
import com.example.domain.repository.ChatRepository
import com.example.domain.repository.SettingsRepository
import com.example.ui.components.ChatBarVoiceWaveformStrip
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.AppThemeMode
import com.example.ui.theme.MousomiTheme
import com.example.ui.viewmodel.MousomiViewModel
import kotlinx.coroutines.delay
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.robolectric.Shadows
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class GoogleSignInAndContinuousDictationTest {

  @get:Rule val composeRule = createComposeRule()

  @Test
  fun `continuous speech-to-text restarts automatically across turns, silence, and transient busy errors`() =
    runBlocking {
      val context = ApplicationProvider.getApplicationContext<Context>()
      val stt = ScriptedContinuousSttGateway()
      val tts = NoOpTtsGateway()
      val controller = VoiceController(sttGateway = stt, ttsGateway = tts)
      val vm = createViewModel(context, controller, FakeAuthGateway())
      val mainLooper = Shadows.shadowOf(Looper.getMainLooper())

      vm.onAudioPermissionResult(true)
      mainLooper.idle()
      // onAudioPermissionResult(true) starts inline dictation immediately
      assertEquals(1, stt.continuousStartCount)
      assertTrue(vm.uiState.value.isInlineDictationSessionActive)
      assertFalse(vm.uiState.value.isInlineDictationPaused)

      // Partial speech streams live into inputText
      stt.emitPartial("draft an email")
      mainLooper.idle()
      assertEquals("draft an email", vm.uiState.value.inputText)

      // Finalized first phrase commits, increments phrase counter, and auto-reopens continuous mic
      stt.emitFinal("Draft an email to the design team")
      mainLooper.idleFor(250L, TimeUnit.MILLISECONDS)
      assertEquals("Draft an email to the design team", vm.uiState.value.inputText)
      assertEquals(1, vm.uiState.value.continuousDictationTurns)
      assertFalse(vm.uiState.value.isInlineDictationPaused)
      assertEquals(2, stt.continuousStartCount)

      // Natural thinking pause (ERROR_NO_MATCH / recoverable silence) restarts without pausing or surfacing error
      stt.emitError("No clear speech detected.", isRecoverableSilence = true)
      mainLooper.idleFor(350L, TimeUnit.MILLISECONDS)
      assertFalse(vm.uiState.value.isInlineDictationPaused)
      assertNull(vm.uiState.value.inlineDictationError)
      assertEquals(3, stt.continuousStartCount)

      // Transient busy error recovers seamlessly too
      stt.emitError("Speech recognizer is busy. Wait a moment and tap Retry.", isRecoverableSilence = false)
      mainLooper.idleFor(450L, TimeUnit.MILLISECONDS)
      assertFalse(vm.uiState.value.isInlineDictationPaused)
      assertNull(vm.uiState.value.inlineDictationError)
      assertEquals(4, stt.continuousStartCount)

      // Second phrase appends cleanly to first phrase
      stt.emitPartial("asking for feedback")
      mainLooper.idle()
      assertEquals("Draft an email to the design team asking for feedback", vm.uiState.value.inputText)
      stt.emitFinal("asking for tomorrow's review.")
      mainLooper.idleFor(250L, TimeUnit.MILLISECONDS)
      assertEquals("Draft an email to the design team asking for tomorrow's review.", vm.uiState.value.inputText)
      assertEquals(2, vm.uiState.value.continuousDictationTurns)
      assertEquals(5, stt.continuousStartCount)

      // Pausing stops mic cleanly without losing composed text
      vm.onPauseInlineDictation()
      mainLooper.idleFor(300L, TimeUnit.MILLISECONDS)
      assertTrue(vm.uiState.value.isInlineDictationSessionActive)
      assertTrue(vm.uiState.value.isInlineDictationPaused)
      assertEquals("Draft an email to the design team asking for tomorrow's review.", vm.uiState.value.inputText)
      assertEquals(5, stt.continuousStartCount)

      // Stopping ends strip cleanly and preserves composed text for editing/sending
      vm.onStopInlineDictation()
      mainLooper.idle()
      assertFalse(vm.uiState.value.isInlineDictationSessionActive)
      assertEquals(0, vm.uiState.value.continuousDictationTurns)
      assertEquals("Draft an email to the design team asking for tomorrow's review.", vm.uiState.value.inputText)
    }

  @Test
  fun `voice controller invokes continuous STT gateway and identifies transient recognizer errors`() {
    val stt = ScriptedContinuousSttGateway()
    val controller = VoiceController(sttGateway = stt, ttsGateway = NoOpTtsGateway())

    controller.startListening(ResponseLanguage.ENGLISH, continuousMode = true)
    assertEquals(1, stt.continuousStartCount)
    assertEquals(0, stt.singleShotStartCount)

    stt.emitError("Speech service disconnected. Tap Retry.", isRecoverableSilence = false)
    val state = controller.voiceState.value as VoiceState.Error
    assertTrue(state.isTransientRecoverable)
    assertTrue(SpeechRecognizerDiagnostics.isTransientRecoverableError(SpeechRecognizer.ERROR_RECOGNIZER_BUSY))
    assertTrue(SpeechRecognizerDiagnostics.isTransientRecoverableError(14))
  }

  @Test
  fun `chat bar voice strip renders continuous status, phrase count, and Resume label when paused`() {
    var paused by mutableStateOf(false)
    var phrases by mutableIntStateOf(0)
    composeRule.setContent {
      MousomiTheme(themeMode = AppThemeMode.DARK) {
        ChatBarVoiceWaveformStrip(
          rmsNormalized = 0.4f,
          isListening = !paused,
          isPaused = paused,
          errorMessage = null,
          onStartOrResume = { paused = false },
          onPause = { paused = true },
          onStop = {},
          onRetry = {},
          isContinuousMode = true,
          phrasesCount = phrases,
        )
      }
    }

    composeRule.onNodeWithTag("chat_bar_voice_strip").assertIsDisplayed()
    composeRule.onNodeWithText("Continuous mic • Speak freely").assertIsDisplayed()

    phrases = 2
    paused = true
    composeRule.waitForIdle()
    composeRule.onNodeWithText("Paused — Resume or edit").assertIsDisplayed()
    composeRule.onNodeWithText("Resume").assertIsDisplayed()
  }

  @Test
  fun `viewmodel onSignInWithGoogle updates session and clears error state across success, cancel, and error`() =
    runBlocking {
      val context = ApplicationProvider.getApplicationContext<Context>()
      val activity = Robolectric.buildActivity(Activity::class.java).create().get()
      val fakeAuth = FakeAuthGateway()
      val vm = createViewModel(context, VoiceController(ScriptedContinuousSttGateway(), NoOpTtsGateway()), fakeAuth)
      val mainLooper = Shadows.shadowOf(Looper.getMainLooper())

      // Cancelled
      fakeAuth.nextOutcome = GoogleSignInOutcome.Cancelled
      vm.onSignInWithGoogle(activity)
      mainLooper.idle()
      assertFalse(vm.uiState.value.isGoogleSignInInProgress)
      assertNull(vm.uiState.value.googleSignInError)

      // Error
      fakeAuth.nextOutcome = GoogleSignInOutcome.Error("Play Services unavailable")
      vm.onSignInWithGoogle(activity)
      mainLooper.idle()
      assertEquals("Play Services unavailable", vm.uiState.value.googleSignInError)

      // Success
      val signedSession =
        AuthUserSession(
          uid = "google_uid_123",
          isSignedIn = true,
          isGuest = false,
          displayName = "Rafi Hasan",
          email = "rafi@example.com",
          entitlementTier = EntitlementTier.MANAGED_CLOUD,
        )
      fakeAuth.nextOutcome = GoogleSignInOutcome.Success(signedSession)
      vm.onSignInWithGoogle(activity)
      mainLooper.idle()
      assertTrue(vm.uiState.value.authSession.isSignedIn)
      assertEquals("rafi@example.com", vm.uiState.value.authSession.email)
      assertNull(vm.uiState.value.googleSignInError)
    }

  @Test
  fun `settings screen shows Google Sign-In button for guests and Sync + Sign Out controls when signed in`() {
    var signInClicked = false
    var syncClicked = false
    var signOutClicked = false

    composeRule.setContent {
      MousomiTheme(themeMode = AppThemeMode.DARK) {
        SettingsScreen(
          geminiApiKey = "",
          groqApiKey = "",
          themeMode = AppThemeMode.DARK,
          onGeminiApiKeyChange = {},
          onGroqApiKeyChange = {},
          onThemeModeChange = {},
          authSession = AuthUserSession(uid = "guest_local", isSignedIn = false, isGuest = true, displayName = "Guest User"),
          onSignInWithGoogle = { signInClicked = true },
          onSyncCloudNow = { syncClicked = true },
          onSignOut = { signOutClicked = true },
          onBack = {},
        )
      }
    }

    composeRule.onNodeWithTag("settings_google_account_card").assertIsDisplayed()
    composeRule.onNodeWithTag("settings_google_sign_in_button").performScrollTo().assertIsDisplayed().performClick()
    assertTrue(signInClicked)
    assertFalse(syncClicked)
    assertFalse(signOutClicked)
  }

  @Test
  fun `settings screen shows authenticated user controls when signed in with Google`() {
    var syncClicked = false
    var signOutClicked = false

    composeRule.setContent {
      MousomiTheme(themeMode = AppThemeMode.DARK) {
        SettingsScreen(
          geminiApiKey = "",
          groqApiKey = "",
          themeMode = AppThemeMode.DARK,
          onGeminiApiKeyChange = {},
          onGroqApiKeyChange = {},
          onThemeModeChange = {},
          authSession =
            AuthUserSession(
              uid = "uid_123",
              isSignedIn = true,
              isGuest = false,
              displayName = "Mousomi Creator",
              email = "creator@example.com",
              entitlementTier = EntitlementTier.MANAGED_CLOUD,
            ),
          onSyncCloudNow = { syncClicked = true },
          onSignOut = { signOutClicked = true },
          onBack = {},
        )
      }
    }

    composeRule.onNodeWithTag("settings_google_account_card").assertIsDisplayed()
    composeRule.onNodeWithText("creator@example.com", substring = true).assertIsDisplayed()
    composeRule.onNodeWithTag("settings_sync_cloud_now_button").performScrollTo().assertIsDisplayed().performClick()
    composeRule.onNodeWithTag("settings_google_sign_out_button").performScrollTo().assertIsDisplayed().performClick()
    assertTrue(syncClicked)
    assertTrue(signOutClicked)
  }

  private class ScriptedContinuousSttGateway : SpeechToTextGateway {
    var singleShotStartCount = 0
    var continuousStartCount = 0
    private var onPartialCb: ((String) -> Unit)? = null
    private var onFinalCb: ((String) -> Unit)? = null
    private var onErrorCb: ((String, Boolean) -> Unit)? = null

    override fun startListening(
      languageTag: String,
      onPartial: (String) -> Unit,
      onFinal: (String) -> Unit,
      onError: (String) -> Unit,
    ) {
      singleShotStartCount++
      onPartialCb = onPartial
      onFinalCb = onFinal
      onErrorCb = { msg, _ -> onError(msg) }
    }

    override fun startListeningWithRmsDetailed(
      languageTag: String,
      onPartial: (String) -> Unit,
      onFinal: (String) -> Unit,
      onError: (message: String, isRecoverableSilence: Boolean) -> Unit,
      onRmsNormalized: (Float) -> Unit,
    ) {
      singleShotStartCount++
      onPartialCb = onPartial
      onFinalCb = onFinal
      onErrorCb = onError
    }

    override fun startContinuousListeningWithRmsDetailed(
      languageTag: String,
      onPartial: (String) -> Unit,
      onFinal: (String) -> Unit,
      onError: (message: String, isRecoverableSilence: Boolean) -> Unit,
      onRmsNormalized: (Float) -> Unit,
    ) {
      continuousStartCount++
      onPartialCb = onPartial
      onFinalCb = onFinal
      onErrorCb = onError
    }

    fun emitPartial(text: String) {
      onPartialCb?.invoke(text)
    }

    fun emitFinal(text: String) {
      onFinalCb?.invoke(text)
    }

    fun emitError(message: String, isRecoverableSilence: Boolean) {
      onErrorCb?.invoke(message, isRecoverableSilence)
    }

    override fun stopListening() = Unit
    override fun release() = Unit
  }

  private class NoOpTtsGateway : TextToSpeechGateway {
    override fun speak(
      messageId: String,
      text: String,
      preferences: VoicePreferences,
      onStart: (String) -> Unit,
      onDone: () -> Unit,
      onError: (String) -> Unit,
    ) = Unit

    override fun stop() = Unit
    override fun release() = Unit
  }

  private class FakeAuthGateway : OptionalAuthGateway {
    private val flow = MutableStateFlow(AuthUserSession())
    var nextOutcome: GoogleSignInOutcome = GoogleSignInOutcome.Cancelled

    override fun observeSession() = flow
    override fun getCurrentSession() = flow.value

    override suspend fun signInWithGoogle(activity: Activity): GoogleSignInOutcome {
      if (nextOutcome is GoogleSignInOutcome.Success) {
        flow.value = (nextOutcome as GoogleSignInOutcome.Success).session
      }
      return nextOutcome
    }

    override suspend fun signOut() {
      flow.value = AuthUserSession()
    }
  }

  private fun createViewModel(
    context: Context,
    voiceController: VoiceController,
    authGateway: OptionalAuthGateway,
  ): MousomiViewModel {
    val fakeOrchestrator =
      object : AiOrchestrator {
        override fun processMessage(request: OrchestrationRequest): Flow<OrchestrationEvent> = flow {}
        override fun deriveConversationTitle(firstPrompt: String): String = firstPrompt.take(24)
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
    val fakeChatRepo =
      object : ChatRepository {
        private val convs = MutableStateFlow<List<DomainConversation>>(emptyList())
        private val msgs = MutableStateFlow<List<DomainMessage>>(emptyList())
        override fun observeConversations() = convs
        override fun observeMessages(conversationId: String) =
          msgs.map { list -> list.filter { it.conversationId == conversationId } }
        override suspend fun getMessagesSnapshot(conversationId: String) = emptyList<DomainMessage>()
        override suspend fun ensureConversation(conversationId: String, initialTitle: String) =
          DomainConversation(conversationId, initialTitle, 0L, 0L)
        override suspend fun updateConversationTitle(conversationId: String, title: String) = Unit
        override suspend fun upsertMessage(message: DomainMessage) = Unit
        override suspend fun deleteConversation(conversationId: String) = Unit
        override suspend fun deleteMessage(messageId: String) = Unit
        override suspend fun deleteMessagesFrom(conversationId: String, fromTimestampMs: Long) = Unit
      }
    return MousomiViewModel(
      aiOrchestrator = fakeOrchestrator,
      chatRepository = fakeChatRepo,
      settingsRepository = fakeSettings,
      imageProcessor = ImageProcessor(context),
      voiceController = voiceController,
      securityValidator = SecurityValidator(),
      authGateway = authGateway,
    )
  }
}
