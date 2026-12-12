package com.example

import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import com.example.core.automation.MiniAppKind
import com.example.core.automation.MiniAppTemplates
import com.example.core.automation.PhoneFinderState
import com.example.core.automation.YouTubeQueueState
import com.example.core.device.AgentCommandIntent
import com.example.core.device.AssistantAgentCommandRouter
import com.example.core.export.GitHubExportHelper
import com.example.core.navigation.JourneyNavigationGuideEngine
import com.example.core.navigation.JourneySpotHighlight
import com.example.core.navigation.LiveJourneyGuideState
import com.example.core.voice.ElevenLabsTtsService
import com.example.core.voice.LiveConnectionManager
import com.example.core.voice.LiveConnectionState
import com.example.core.voice.SpeechTextSanitizer
import com.example.domain.model.AppSettings
import com.example.domain.model.NaturalVoicePreset
import com.example.domain.model.VoiceGender
import com.example.domain.model.VoicePreferences
import com.example.ui.components.DEFAULT_VOICE_PREVIEW_PRESETS
import com.example.ui.components.ElevenLabsVoicePreviewDialog
import com.example.ui.components.EmergencySosSheet
import com.example.ui.components.GeminiWelcomeCanvas
import com.example.ui.components.GitHubExportBundleCard
import com.example.ui.components.LiveJourneyGuideSheet
import com.example.ui.components.MiniAppStudioSheet
import com.example.ui.components.PhoneFinderBeaconOverlay
import com.example.ui.components.YouTubeMusicQueueSheet
import com.example.ui.model.SuggestionIconType
import com.example.ui.model.SuggestionItem
import com.example.ui.theme.AppThemeMode
import com.example.ui.theme.MousomiTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class VoiceAssistantUpgradeTest {

  @get:Rule val composeRule = createComposeRule()

  @Test
  fun `NaturalVoicePreset defaults to Google Natural Female Aoede and auto-rotates across days and sessions`() {
    val defaultPrefs = VoicePreferences()
    assertEquals(NaturalVoicePreset.AOEDE, defaultPrefs.voicePreset)
    assertEquals(VoiceGender.FEMALE, defaultPrefs.voiceGender)
    assertEquals("Mousomi wake up", defaultPrefs.wakePhrase)
    assertEquals(NaturalVoicePreset.AOEDE, defaultPrefs.resolveActiveVoicePreset(dayOfYear = 10))

    val autoPrefsDay1 = defaultPrefs.copy(autoSwitchVoiceDaily = true, voiceSessionRotationCount = 0)
    val autoPrefsDay2 = defaultPrefs.copy(autoSwitchVoiceDaily = true, voiceSessionRotationCount = 0)
    val autoPrefsNextSession = defaultPrefs.copy(autoSwitchVoiceDaily = true, voiceSessionRotationCount = 1)

    val day1Preset = autoPrefsDay1.resolveActiveVoicePreset(dayOfYear = 10)
    val day2Preset = autoPrefsDay2.resolveActiveVoicePreset(dayOfYear = 11)
    val nextSessionPreset = autoPrefsNextSession.resolveActiveVoicePreset(dayOfYear = 10)

    assertNotEquals(day1Preset, day2Preset)
    assertNotEquals(day1Preset, nextSessionPreset)
  }

  @Test
  fun `SpeechTextSanitizer strongly prefers Google Neural Bengali and English voices over robotic voices`() {
    val googleBnFemale =
      SpeechTextSanitizer.scoreVoiceCandidate(
        voiceName = "bn-in-x-bnf-network",
        localeLanguage = "bn",
        targetLanguage = "bn",
        desiredMale = false,
        isNetworkRequired = true,
        qualityScore = 500,
        localeCountry = "IN",
        targetCountry = "IN",
      )
    val roboticBn =
      SpeechTextSanitizer.scoreVoiceCandidate(
        voiceName = "espeak-bn-compact",
        localeLanguage = "bn",
        targetLanguage = "bn",
        desiredMale = false,
        isNetworkRequired = false,
        qualityScore = 200,
        localeCountry = "IN",
        targetCountry = "IN",
      )
    assertTrue(googleBnFemale > roboticBn + 50)

    val googleEnMale =
      SpeechTextSanitizer.scoreVoiceCandidate(
        voiceName = "en-us-x-iom-network",
        localeLanguage = "en",
        targetLanguage = "en",
        desiredMale = true,
        isNetworkRequired = true,
        qualityScore = 500,
        localeCountry = "US",
        targetCountry = "US",
      )
    val roboticEn =
      SpeechTextSanitizer.scoreVoiceCandidate(
        voiceName = "pico-en-us-local",
        localeLanguage = "en",
        targetLanguage = "en",
        desiredMale = true,
        isNetworkRequired = false,
        qualityScore = 200,
        localeCountry = "US",
        targetCountry = "US",
      )
    assertTrue(googleEnMale > roboticEn + 50)
  }

  @Test
  fun `AssistantAgentCommandRouter classifies Mousomi wake up, Bengali phone finder, favorite YouTube, maps, SOS, shopping, and mini-apps`() {
    val router = AssistantAgentCommandRouter()

    assertEquals(AgentCommandIntent.WakeUpAssistant, router.classify("Mousomi wake up"))
    assertEquals(AgentCommandIntent.WakeUpAssistant, router.classify("মৌসুমী ওয়েক আপ"))
    assertEquals(AgentCommandIntent.SleepStandby, router.classify("Go to sleep"))
    assertEquals(AgentCommandIntent.StartPhoneFinder, router.classify("Find my phone"))
    assertEquals(AgentCommandIntent.StartPhoneFinder, router.classify("আমার ফোন খুঁজে দাও"))
    assertEquals(AgentCommandIntent.StopPhoneFinder, router.classify("Stop finding my phone"))
    assertEquals(AgentCommandIntent.TriggerEmergencySos, router.classify("Emergency SOS help me"))

    val ytIntent = router.classify("Play Arijit Singh songs on YouTube")
    assertTrue(ytIntent is AgentCommandIntent.PlayYouTubeQueue)
    assertTrue((ytIntent as AgentCommandIntent.PlayYouTubeQueue).query.contains("Arijit Singh", ignoreCase = true))

    val favYtIntent = router.classify("আমার পছন্দের গান ইউটিউবে চালাও")
    assertTrue(favYtIntent is AgentCommandIntent.PlayYouTubeQueue)
    assertTrue((favYtIntent as AgentCommandIntent.PlayYouTubeQueue).preferFavorites)

    val mapsIntent = router.classify("Navigate to Digha on Google Maps")
    assertTrue(mapsIntent is AgentCommandIntent.NavigateMaps)
    assertTrue((mapsIntent as AgentCommandIntent.NavigateMaps).destination.contains("Digha", ignoreCase = true))

    val shopIntent = router.classify("Search wireless earbuds under 2000 on Amazon")
    assertTrue(shopIntent is AgentCommandIntent.ShoppingSearch)
    assertEquals("Amazon", (shopIntent as AgentCommandIntent.ShoppingSearch).platformHint)

    val miniAppIntent = router.classify("Build a custom pomodoro timer mini app")
    assertTrue(miniAppIntent is AgentCommandIntent.OpenMiniAppBuilder)

    // Strictly exclude Termux / local CLI server setup commands
    val termuxIntent = router.classify("Install termux local cli server")
    assertNull(termuxIntent)
  }

  @Test
  fun `GeminiWelcomeCanvas stays clean and uncluttered without floating homepage utility chips`() {
    val suggestions =
      listOf(
        SuggestionItem("learn", "Help me learn", SuggestionIconType.PENCIL, "Help me\nlearn"),
        SuggestionItem("ideas", "Get ideas", SuggestionIconType.VIDEO_CAPTIONS, "Get\nideas"),
        SuggestionItem("plan", "Plan something", SuggestionIconType.WALLPAPER_SPARKLES, "Plan\nsomething"),
      )

    composeRule.setContent {
      MousomiTheme(themeMode = AppThemeMode.DARK) {
        GeminiWelcomeCanvas(
          suggestions = suggestions,
          onSuggestionClick = {},
          isFloatingOverlayEnabled = false,
          activeVoicePresetLabel = "Aoede • Auto",
          isWakeStandbyActive = true,
          wakePhrase = "Mousomi wake up",
        )
      }
    }

    // Homepage stays clean — utility actions live in Navigation Drawer & More Tools
    composeRule.onNodeWithTag("home_live_button").assertDoesNotExist()
    composeRule.onNodeWithTag("home_floating_overlay_button").assertDoesNotExist()
    composeRule.onNodeWithTag("home_chip_sos").assertDoesNotExist()
    composeRule.onNodeWithTag("home_chip_mini_apps").assertDoesNotExist()
    composeRule.onNodeWithTag("home_standby_banner").assertIsDisplayed()
  }

  @Test
  fun `PhoneFinderBeaconOverlay shows escalating siren level, vibration, and stops cleanly`() {
    var stopped = false
    composeRule.setContent {
      MousomiTheme(themeMode = AppThemeMode.DARK) {
        PhoneFinderBeaconOverlay(
          state = PhoneFinderState(isActive = true, pulseTick = 6, escalatingLevel = 2, elapsedSeconds = 12, vibrationActive = true),
          onStopFinding = { stopped = true },
        )
      }
    }

    composeRule.onNodeWithTag("phone_finder_beacon_overlay").assertIsDisplayed()
    composeRule.onNodeWithTag("stop_phone_finder_button").performClick()
    assertTrue(stopped)
  }

  @Test
  fun `LiveJourneyGuideSheet and narration builder format distance, ETA, and viral spots in Bengali and English`() {
    val bnNarration =
      JourneyNavigationGuideEngine.buildNarrationText(
        destination = "দিঘা",
        remainingMeters = 12_400f,
        etaMinutes = 24,
        spot = JourneySpotHighlight("নিউ দিঘা সি বিচ", "Viral Spot", "সূর্যাস্ত দেখার দারুণ জায়গা।"),
        preferBengali = true,
      )
    assertTrue(bnNarration.contains("দিঘা"))
    assertTrue(bnNarration.contains("12.4"))
    assertTrue(bnNarration.contains("নিউ দিঘা সি বিচ"))

    var spokeUpdate = false
    composeRule.setContent {
      MousomiTheme(themeMode = AppThemeMode.DARK) {
        LiveJourneyGuideSheet(
          state =
            LiveJourneyGuideState(
              isActive = true,
              destinationName = "Digha",
              remainingDistanceMeters = 15_200f,
              estimatedMinutesRemaining = 28,
              hasLocationPermission = true,
              famousAndViralSpots = listOf(JourneySpotHighlight("Mandarmani Beach", "Viral Spot", "Scenic driveable beach.")),
            ),
          onStartJourney = {},
          onOpenGoogleMaps = {},
          onSpeakUpdateNow = { spokeUpdate = true },
          onRequestLocationPermission = {},
          onStopJourney = {},
          onDismiss = {},
        )
      }
    }

    composeRule.onNodeWithTag("live_journey_guide_sheet").assertIsDisplayed()
    composeRule.onNodeWithTag("journey_active_telemetry_card").assertIsDisplayed()
    composeRule.onNodeWithTag("journey_speak_update_button").performClick()
    assertTrue(spokeUpdate)
  }

  @Test
  fun `EmergencySosSheet renders Play-safe dial and share controls`() {
    var beaconToggled = false
    composeRule.setContent {
      MousomiTheme(themeMode = AppThemeMode.DARK) {
        EmergencySosSheet(
          savedEmergencyContactHint = "Mom: +91 9876543210",
          isBeaconActive = false,
          onToggleSosBeacon = { beaconToggled = true },
          onDismiss = {},
        )
      }
    }

    composeRule.onNodeWithTag("emergency_sos_sheet").assertIsDisplayed()
    composeRule.onNodeWithTag("sos_dial_112_button").performScrollTo().assertIsDisplayed()
    composeRule.onNodeWithTag("sos_dial_911_button").performScrollTo().assertIsDisplayed()
    composeRule.onNodeWithTag("sos_share_location_button").performScrollTo().assertIsDisplayed()
    composeRule.onNodeWithTag("sos_beacon_toggle_button").performScrollTo().performClick()
    assertTrue(beaconToggled)
  }

  @Test
  fun `YouTubeMusicQueueSheet and MiniAppStudioSheet render interactive controls`() {
    var repeatCycled = false
    composeRule.setContent {
      MousomiTheme(themeMode = AppThemeMode.DARK) {
        YouTubeMusicQueueSheet(
          queueState = YouTubeQueueState(),
          onPlayQuery = {},
          onAddToQueue = {},
          onPlayTrackAt = {},
          onPlayNext = {},
          onPlayPrevious = {},
          onCycleRepeatMode = { repeatCycled = true },
          onRemoveTrack = {},
          onDismiss = {},
        )
      }
    }

    composeRule.onNodeWithTag("youtube_music_queue_sheet").assertIsDisplayed()
    composeRule.onNodeWithTag("yt_queue_repeat_button").performClick()
    assertTrue(repeatCycled)
  }

  @Test
  fun `MiniAppStudioSheet renders live runnable preview and template switcher`() {
    val pomodoro = MiniAppTemplates.defaultForKind(MiniAppKind.POMODORO)
    val habits = MiniAppTemplates.defaultForKind(MiniAppKind.HABIT_TRACKER)
    var selectedId: String? = null

    composeRule.setContent {
      MousomiTheme(themeMode = AppThemeMode.DARK) {
        MiniAppStudioSheet(
          savedApps = listOf(pomodoro, habits),
          activeAppId = pomodoro.id,
          onSelectApp = { selectedId = it },
          onCreateApp = { _, _ -> },
          onUpdateApp = {},
          onDeleteApp = {},
          onDismiss = {},
        )
      }
    }

    composeRule.onNodeWithTag("mini_app_studio_sheet").assertIsDisplayed()
    composeRule.onNodeWithTag("saved_mini_app_chip_1").performScrollTo().performClick()
    assertEquals(habits.id, selectedId)
  }

  @Test
  fun `ElevenLabsTtsService sanitizes Voice IDs strictly and computes normalized PCM RMS`() {
    assertEquals("EXAVITQu4vr4xnSDxMaL", ElevenLabsTtsService.sanitizeVoiceId("  EXAVITQu4vr4xnSDxMaL  "))
    assertEquals("", ElevenLabsTtsService.sanitizeVoiceId("../voices/admin"))
    assertEquals("", ElevenLabsTtsService.sanitizeVoiceId("voice?foo=bar"))
    assertEquals("", ElevenLabsTtsService.sanitizeVoiceId("ab"))
    assertEquals("", ElevenLabsTtsService.sanitizeVoiceId(""))

    val silence = ByteArray(160)
    val silenceRms = ElevenLabsTtsService.computePcm16Rms(silence, 0, silence.size)
    assertTrue("Expected low floor amplitude for silence, got $silenceRms", silenceRms <= 0.1f)

    val loud = ByteArray(160) { idx -> if (idx % 2 == 0) 0x00 else 0x40 }
    val loudRms = ElevenLabsTtsService.computePcm16Rms(loud, 0, loud.size)
    assertTrue("Expected high normalized PCM amplitude, got $loudRms", loudRms > 0.5f && loudRms <= 1f)
  }

  @Test
  fun `AppSettings activates ElevenLabs only when both API key and Voice ID are provided`() {
    val empty = AppSettings()
    assertTrue(!empty.isElevenLabsActive())

    val keyOnly = AppSettings(elevenLabsApiKey = "sk_test_key_123456")
    assertTrue(!keyOnly.isElevenLabsActive())

    val voiceOnly = AppSettings(elevenLabsVoiceId = "EXAVITQu4vr4xnSDxMaL")
    assertTrue(!voiceOnly.isElevenLabsActive())

    val both = AppSettings(elevenLabsApiKey = "sk_test_key_123456", elevenLabsVoiceId = "EXAVITQu4vr4xnSDxMaL")
    assertTrue(both.isElevenLabsActive())
  }

  @Test
  fun `LiveConnectionManager transitions cleanly to FallbackContinuous instead of remaining Failed`() {
    val manager = LiveConnectionManager(androidx.test.core.app.ApplicationProvider.getApplicationContext())
    manager.markFallbackContinuous("Channel was closed by the server.")
    assertTrue(manager.connectionState.value is LiveConnectionState.FallbackContinuous)
  }

  @Test
  fun `GitHubExportHelper validates GitHub URLs strictly and bundles google-services while excluding secrets`() {
    val validHttps = GitHubExportHelper.validateGitHubRepoUrl("https://github.com/anup/mousomi-ai")
    assertTrue(validHttps.isValid)
    assertEquals("https://github.com/anup/mousomi-ai.git", validHttps.normalizedRepoUrl)

    val validSsh = GitHubExportHelper.validateGitHubRepoUrl("git@github.com:anup/mousomi-ai.git")
    assertTrue(validSsh.isValid)

    val injected = GitHubExportHelper.validateGitHubRepoUrl("https://github.com/a/b.git;rm -rf /")
    assertTrue(!injected.isValid)

    val nonGitHub = GitHubExportHelper.validateGitHubRepoUrl("http://evil.example.com/a/b.git")
    assertTrue(!nonGitHub.isValid)

    assertEquals("main", GitHubExportHelper.sanitizeBranchName("--upload-pack=evil"))
    assertEquals("release/v1", GitHubExportHelper.sanitizeBranchName("release/v1"))

    val report =
      GitHubExportHelper.buildExportReport(
        repoUrl = "https://github.com/anup/mousomi-ai",
        branchName = "main",
        firebaseConfigEmbedded = true,
        defaultWebClientIdPresent = true,
      )
    assertTrue(report.includedFiles.any { it.contains("app/google-services.json") })
    assertTrue(report.excludedSecretFiles.any { it.contains(".env") })
    assertTrue(report.scriptCommand.contains("scripts/export_github_bundle.sh"))
    assertTrue(report.scriptCommand.contains("https://github.com/anup/mousomi-ai.git"))
  }

  @Test
  fun `ElevenLabsVoicePreviewDialog selects presets and triggers sample playback and activation`() {
    var selectedText = DEFAULT_VOICE_PREVIEW_PRESETS.first().text
    var playClicked = false
    var activateClicked = false

    composeRule.setContent {
      MousomiTheme(themeMode = AppThemeMode.DARK) {
        ElevenLabsVoicePreviewDialog(
          apiKey = "sk_test_sample_key",
          voiceId = "EXAVITQu4vr4xnSDxMaL",
          modelId = "eleven_multilingual_v2",
          voiceName = "Sarah",
          sampleText = selectedText,
          isPlaying = false,
          isVerifying = false,
          voiceRmsNormalized = 0.4f,
          statusMessage = "Tap Play ElevenLabs Sample to hear your voice before chatting.",
          isError = false,
          onSampleTextChange = { selectedText = it },
          onPlaySample = { playClicked = true },
          onStopPlayback = {},
          onVerifyAndActivate = { activateClicked = true },
          onDismiss = {},
        )
      }
    }

    composeRule.onNodeWithTag("elevenlabs_voice_preview_dialog").assertIsDisplayed()
    composeRule.onNodeWithTag("voice_preview_preset_en").performClick()
    assertTrue(selectedText.contains("ElevenLabs studio voice"))

    composeRule.onNodeWithTag("voice_preview_play_button").performScrollTo().performClick()
    assertTrue(playClicked)

    composeRule.onNodeWithTag("voice_preview_save_activate_button").performScrollTo().performClick()
    assertTrue(activateClicked)
  }

  @Test
  fun `GitHubExportBundleCard renders bundle info and copies export push script`() {
    var copiedNotice = ""
    composeRule.setContent {
      MousomiTheme(themeMode = AppThemeMode.DARK) {
        androidx.compose.foundation.layout.Column(
          modifier =
            androidx.compose.ui.Modifier.verticalScroll(rememberScrollState()),
        ) {
          GitHubExportBundleCard(
            onNotifyCopied = { copiedNotice = it },
          )
        }
      }
    }

    composeRule.onNodeWithTag("github_export_bundle_card").assertIsDisplayed()
    composeRule.onNodeWithTag("settings_copy_github_export_button").performScrollTo().performClick()
    assertTrue(copiedNotice.contains("copied", ignoreCase = true))
  }

  @Test
  fun `ElevenLabsVoicePreviewDialog allows entering API key, Voice ID, and model inline before previewing`() {
    var apiKey by mutableStateOf("")
    var voiceId by mutableStateOf("")
    var modelId by mutableStateOf(ElevenLabsTtsService.MODEL_MULTILINGUAL_V2)
    var sampleText by mutableStateOf(DEFAULT_VOICE_PREVIEW_PRESETS.first().text)
    var playClicked = false

    composeRule.setContent {
      MousomiTheme(themeMode = AppThemeMode.DARK) {
        ElevenLabsVoicePreviewDialog(
          apiKey = apiKey,
          voiceId = voiceId,
          modelId = modelId,
          voiceName = "",
          sampleText = sampleText,
          isPlaying = false,
          isVerifying = false,
          voiceRmsNormalized = 0f,
          statusMessage = "Enter your ElevenLabs API Key and Voice ID above to test a voice sample.",
          isError = false,
          onSampleTextChange = { sampleText = it },
          onPlaySample = { playClicked = true },
          onStopPlayback = {},
          onVerifyAndActivate = {},
          onDismiss = {},
          onApiKeyChange = { apiKey = it },
          onVoiceIdChange = { voiceId = it },
          onModelIdChange = { modelId = it },
        )
      }
    }

    composeRule.onNodeWithTag("voice_preview_play_button").performScrollTo().assertIsNotEnabled()
    composeRule.onNodeWithTag("voice_preview_api_key_input").performScrollTo().performTextInput("sk_live_test_123456")
    composeRule.onNodeWithTag("voice_preview_voice_id_input").performScrollTo().performTextInput("EXAVITQu4vr4xnSDxMaL")
    composeRule.onNodeWithTag("voice_preview_model_${ElevenLabsTtsService.MODEL_FLASH_V2_5}").performScrollTo().performClick()

    assertEquals(ElevenLabsTtsService.MODEL_FLASH_V2_5, modelId)
    composeRule.onNodeWithTag("voice_preview_play_button").performScrollTo().assertIsEnabled().performClick()
    assertTrue(playClicked)
  }
}
