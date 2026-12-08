package com.example

import com.example.core.assistant.AssistantSessionPhase
import com.example.core.edge.EdgeLightStateMapper
import com.example.core.notifications.NotificationIntelligenceEngine
import com.example.core.security.KeystoreCryptoManager
import com.example.core.voice.VoiceState
import com.example.domain.model.AiResponseState
import com.example.domain.model.EdgeLightConfig
import com.example.domain.model.EdgeLightPreset
import com.example.domain.model.EdgeLightVisualState
import com.example.domain.model.LensAnalysisResult
import com.example.domain.model.LensMode
import com.example.domain.model.NotificationIntelligenceConfig
import com.example.domain.model.ScreenShareStatus
import com.example.ui.model.MousomiUiState
import com.example.ui.viewmodel.LensUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ScopedEdgeAndLiveAgentUnitTest {

  @Test
  fun `scoped edge light stays hidden in idle chat and illuminates only on overlay, alert, or navigation`() {
    val config = EdgeLightConfig(enabled = true, scheduleEnabled = false, brightness = 0.85f)

    // Idle chat without overlay or navigation must stay off when allowIdleAmbient = false
    val idleScoped =
      EdgeLightStateMapper.resolve(
        config = config,
        responseState = AiResponseState.Idle,
        voiceState = VoiceState.Idle,
        voiceRmsNormalized = 0f,
        screenShareStatus = ScreenShareStatus.STOPPED,
        notificationAlertActive = false,
        isSystemPowerSave = false,
        currentHour = 12,
        allowIdleAmbient = false,
        isNavigationActive = false,
        floatingAlertActive = false,
      )
    assertFalse(idleScoped.isVisible)

    // Navigation active illuminates scoped border light
    val navigating =
      EdgeLightStateMapper.resolve(
        config = config,
        responseState = AiResponseState.Idle,
        voiceState = VoiceState.Idle,
        voiceRmsNormalized = 0f,
        screenShareStatus = ScreenShareStatus.STOPPED,
        notificationAlertActive = false,
        isSystemPowerSave = false,
        currentHour = 12,
        allowIdleAmbient = false,
        isNavigationActive = true,
        floatingAlertActive = false,
      )
    assertTrue(navigating.isVisible)
    assertEquals(EdgeLightVisualState.IDLE, navigating.visualState)

    // Floating alert window illuminates scoped border light with NOTIFICATION_ALERT preset
    val floatingAlert =
      EdgeLightStateMapper.resolve(
        config = config,
        responseState = AiResponseState.Idle,
        voiceState = VoiceState.Idle,
        voiceRmsNormalized = 0f,
        screenShareStatus = ScreenShareStatus.STOPPED,
        notificationAlertActive = false,
        isSystemPowerSave = false,
        currentHour = 12,
        allowIdleAmbient = false,
        isNavigationActive = false,
        floatingAlertActive = true,
      )
    assertTrue(floatingAlert.isVisible)
    assertEquals(EdgeLightPreset.NOTIFICATION_ALERT, floatingAlert.effectivePreset)

    // Overlay host with active assistant phase illuminates scoped border light
    val overlayActive =
      EdgeLightStateMapper.resolve(
        config = config.copy(systemOverlayEnabled = true),
        responseState = AiResponseState.Idle,
        voiceState = VoiceState.Idle,
        voiceRmsNormalized = 0f,
        screenShareStatus = ScreenShareStatus.STOPPED,
        notificationAlertActive = false,
        isSystemPowerSave = false,
        currentHour = 12,
        assistantSessionPhase = AssistantSessionPhase.LISTENING,
        isOverlayHost = true,
        allowIdleAmbient = false,
        isNavigationActive = false,
        floatingAlertActive = false,
      )
    assertTrue(overlayActive.isVisible)
  }

  @Test
  fun `live video mode and multi-photo state defaults and updates work cleanly`() {
    val ui =
      MousomiUiState(
        isLiveVideoCameraEnabled = true,
        liveCapturedPhotoPaths = listOf("/tmp/photo_1.jpg", "/tmp/photo_2.jpg"),
        liveSelectedPhotoIndex = 1,
      )
    assertTrue(ui.isLiveVideoCameraEnabled)
    assertEquals(2, ui.liveCapturedPhotoPaths.size)
    assertEquals("/tmp/photo_2.jpg", ui.liveCapturedPhotoPaths[ui.liveSelectedPhotoIndex])

    val sampleResult =
      LensAnalysisResult(
        captureId = "cap_1",
        capturedFilePath = "/tmp/lens_1.jpg",
        mode = LensMode.SEARCH,
        identifiedName = "Denim Jacket",
        confidenceLabel = "High",
        visualCharacteristics = "Mid-wash denim jacket",
        purposeAndFunctionality = "Pair with white knitwear.",
      )
    val lens =
      LensUiState(
        capturedImagePath = "/tmp/lens_1.jpg",
        analysisResult = sampleResult,
        recentScannedPaths = listOf("/tmp/lens_1.jpg", "/tmp/lens_2.jpg"),
        cachedResultsByPath = mapOf("/tmp/lens_1.jpg" to sampleResult),
      )
    assertEquals(2, lens.recentScannedPaths.size)
    assertEquals(sampleResult, lens.cachedResultsByPath["/tmp/lens_1.jpg"])
  }

  @Test
  fun `floating alert notification engine filters OTPs and produces safe high-importance records`() {
    val engine = NotificationIntelligenceEngine(KeystoreCryptoManager())
    engine.updateConfig(
      NotificationIntelligenceConfig(
        enabled = true,
        allowedPackages = setOf("com.whatsapp"),
        generateDraftRepliesForReview = true,
        redactSensitiveCodes = true,
      )
    )

    val otpBlocked =
      engine.onNotificationPosted(
        packageName = "com.whatsapp",
        appLabel = "WhatsApp",
        title = "Security",
        bodyText = "Your OTP code is 194822.",
      )
    assertNull(otpBlocked)

    val urgent =
      engine.onNotificationPosted(
        packageName = "com.whatsapp",
        appLabel = "WhatsApp",
        title = "Priya",
        bodyText = "Urgent: please call me back before the flight boards?",
      )
    assertNotNull(urgent)
    assertEquals("High", urgent!!.importanceLevel)
    assertTrue(engine.summaries.value.any { it.id == urgent.id })
  }
}
