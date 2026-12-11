package com.example.core.edge

import com.example.core.assistant.AssistantSessionPhase
import com.example.core.assistant.EdgeActivationSignal
import com.example.core.voice.VoiceState
import com.example.domain.model.AiResponseState
import com.example.domain.model.EdgeLightConfig
import com.example.domain.model.EdgeLightIntensity
import com.example.domain.model.EdgeLightPreset
import com.example.domain.model.EdgeLightVisualState
import com.example.domain.model.ScreenShareStatus

data class EdgeLightRenderParams(
  val isVisible: Boolean,
  val visualState: EdgeLightVisualState,
  val effectivePreset: EdgeLightPreset,
  val brightness: Float,
  val speedMultiplier: Float,
  val thicknessDp: Float,
  val cornerRadiusDp: Float,
  val colorArgs: List<Long>,
  val glowLayerCount: Int,
  val voiceReactiveBoost: Float,
  val breathingOnly: Boolean,
  val glowScale: Float = 1.0f,
  val activationSignal: EdgeActivationSignal = EdgeActivationSignal(),
)

object EdgeLightStateMapper {

  fun isWithinSchedule(
    config: EdgeLightConfig,
    currentHour: Int,
  ): Boolean {
    if (!config.scheduleEnabled) return true
    val start = config.scheduleStartHour.coerceIn(0, 23)
    val end = config.scheduleEndHour.coerceIn(0, 23)
    val hour = currentHour.coerceIn(0, 23)
    return if (start <= end) {
      hour in start..end
    } else {
      hour >= start || hour <= end
    }
  }

  fun resolve(
    config: EdgeLightConfig,
    responseState: AiResponseState,
    voiceState: VoiceState,
    voiceRmsNormalized: Float,
    screenShareStatus: ScreenShareStatus,
    notificationAlertActive: Boolean,
    isSystemPowerSave: Boolean,
    currentHour: Int,
    forcePreview: Boolean = false,
    assistantSessionPhase: AssistantSessionPhase = AssistantSessionPhase.INACTIVE,
    edgeActivationSignal: EdgeActivationSignal = EdgeActivationSignal(),
    isOverlayHost: Boolean = false,
    isAssistantSession: Boolean = false,
    allowIdleAmbient: Boolean = true,
    isNavigationActive: Boolean = false,
    floatingAlertActive: Boolean = false,
    screenSharePulseActive: Boolean = false,
  ): EdgeLightRenderParams {
    val visualState =
      when {
        assistantSessionPhase == AssistantSessionPhase.ERROR || responseState is AiResponseState.Error ->
          EdgeLightVisualState.ERROR
        assistantSessionPhase == AssistantSessionPhase.USER_SPEAKING ||
          assistantSessionPhase == AssistantSessionPhase.LISTENING ||
          voiceState is VoiceState.Listening -> EdgeLightVisualState.LISTENING
        assistantSessionPhase == AssistantSessionPhase.AI_RESPONDING ||
          voiceState is VoiceState.Speaking -> EdgeLightVisualState.SPEAKING
        responseState is AiResponseState.Searching -> {
          if (responseState.detail.contains("Research", ignoreCase = true)) {
            EdgeLightVisualState.RESEARCHING
          } else {
            EdgeLightVisualState.SEARCHING
          }
        }
        responseState is AiResponseState.Thinking || responseState is AiResponseState.Loading ->
          EdgeLightVisualState.THINKING
        responseState is AiResponseState.Generating ||
          responseState is AiResponseState.Streaming ||
          assistantSessionPhase == AssistantSessionPhase.DRAWING ||
          screenSharePulseActive ||
          screenShareStatus == ScreenShareStatus.ANALYZING -> EdgeLightVisualState.GENERATING
        responseState is AiResponseState.Completed -> EdgeLightVisualState.COMPLETED
        else -> EdgeLightVisualState.IDLE
      }

    val scheduled = isWithinSchedule(config, currentHour)
    val sessionActiveForGlow =
      assistantSessionPhase != AssistantSessionPhase.INACTIVE &&
        assistantSessionPhase != AssistantSessionPhase.PAUSED &&
        assistantSessionPhase != AssistantSessionPhase.STOPPING &&
        assistantSessionPhase != AssistantSessionPhase.SCREEN_SHARING
    val hasActiveStreamOrScreen =
      screenSharePulseActive ||
        screenShareStatus == ScreenShareStatus.ANALYZING ||
        voiceState is VoiceState.Listening ||
        voiceState is VoiceState.Speaking ||
        responseState !is AiResponseState.Idle

    val shouldShow =
      when {
        forcePreview -> config.enabled || config.assistantEdgeGlowEnabled
        notificationAlertActive || floatingAlertActive -> true
        screenSharePulseActive -> scheduled && (config.enabled || config.assistantEdgeGlowEnabled)
        isAssistantSession -> {
          val standalone =
            config.enabled &&
              scheduled &&
              assistantSessionPhase != AssistantSessionPhase.PAUSED &&
              assistantSessionPhase != AssistantSessionPhase.STOPPING
          val assistantGlow =
            config.assistantEdgeGlowEnabled &&
              scheduled &&
              sessionActiveForGlow
          standalone || assistantGlow
        }
        isOverlayHost -> {
          val paused =
            assistantSessionPhase == AssistantSessionPhase.PAUSED ||
              assistantSessionPhase == AssistantSessionPhase.STOPPING
          val standaloneSystemBorderLight =
            config.enabled &&
              config.systemOverlayEnabled &&
              scheduled &&
              !paused &&
              (allowIdleAmbient || sessionActiveForGlow || isNavigationActive || hasActiveStreamOrScreen)
          val assistantSessionGlow =
            config.assistantEdgeGlowEnabled && (config.enabled || sessionActiveForGlow) && sessionActiveForGlow
          standaloneSystemBorderLight || assistantSessionGlow || isNavigationActive
        }
        !allowIdleAmbient ->
          config.enabled &&
            scheduled &&
            (isNavigationActive || sessionActiveForGlow || hasActiveStreamOrScreen)
        else -> config.enabled && scheduled
      }

    val effectivePreset =
      when {
        forcePreview -> config.preset
        notificationAlertActive || floatingAlertActive -> EdgeLightPreset.NOTIFICATION_ALERT
        visualState == EdgeLightVisualState.LISTENING -> EdgeLightPreset.VOICE_LISTENING
        visualState == EdgeLightVisualState.SEARCHING -> EdgeLightPreset.LIVE_SEARCH
        visualState == EdgeLightVisualState.RESEARCHING -> EdgeLightPreset.DEEP_RESEARCH
        visualState == EdgeLightVisualState.THINKING -> EdgeLightPreset.AI_THINKING
        visualState == EdgeLightVisualState.GENERATING ||
          visualState == EdgeLightVisualState.SPEAKING -> EdgeLightPreset.AI_GENERATING
        else -> config.preset
      }

    val colors = colorsForPreset(effectivePreset, visualState, config)
    val lowPower = config.batterySaverMode || isSystemPowerSave
    val intensity = config.intensity
    val rawBrightness = (config.brightness.coerceIn(0.20f, 1.0f) * intensity.brightnessMultiplier).coerceIn(0.20f, 1.0f)
    val isIdleAmbient =
      visualState == EdgeLightVisualState.IDLE &&
        !forcePreview &&
        !notificationAlertActive &&
        !floatingAlertActive &&
        !sessionActiveForGlow

    val effectiveBrightness =
      when {
        !shouldShow -> 0f
        lowPower -> (rawBrightness * 0.40f).coerceIn(0.22f, 0.40f)
        screenSharePulseActive -> 0.86f
        isIdleAmbient -> (rawBrightness * 0.76f).coerceIn(0.38f, 0.70f)
        else -> (rawBrightness * 0.92f).coerceIn(0.58f, 0.82f)
      }

    val effectiveSpeed =
      when {
        config.reducedMotion -> 0f
        lowPower -> (config.animationSpeed * 0.30f).coerceIn(0.15f, 0.48f)
        visualState == EdgeLightVisualState.LISTENING || visualState == EdgeLightVisualState.SPEAKING ->
          (config.animationSpeed * (1f + voiceRmsNormalized * 0.42f)).coerceIn(0.4f, 2.2f)
        isIdleAmbient -> (config.animationSpeed * 0.88f).coerceIn(0.3f, 1.6f)
        else -> config.animationSpeed.coerceIn(0.3f, 2.2f)
      }

    val baseThickness = config.borderThicknessDp * intensity.thicknessMultiplier
    val effectiveThickness =
      when {
        lowPower -> (baseThickness * 0.72f).coerceIn(2.6f, 4.8f)
        visualState == EdgeLightVisualState.LISTENING || visualState == EdgeLightVisualState.SPEAKING ->
          (baseThickness * 1.06f + voiceRmsNormalized * 2.0f).coerceIn(4.8f, 10.5f)
        isIdleAmbient -> (baseThickness * 0.80f).coerceIn(3.8f, 6.6f)
        else -> (baseThickness * 0.92f).coerceIn(4.6f, 8.2f)
      }

    val glowLayers =
      when {
        lowPower || config.reducedMotion -> 1
        intensity == EdgeLightIntensity.SUBTLE && isIdleAmbient -> 2
        else -> 3
      }

    return EdgeLightRenderParams(
      isVisible = shouldShow,
      visualState = visualState,
      effectivePreset = effectivePreset,
      brightness = effectiveBrightness,
      speedMultiplier = effectiveSpeed,
      thicknessDp = effectiveThickness,
      cornerRadiusDp = config.cornerRadiusDp.coerceIn(0f, 56f),
      colorArgs = colors,
      glowLayerCount = glowLayers,
      voiceReactiveBoost = if (config.reducedMotion) 0f else voiceRmsNormalized.coerceIn(0f, 1f),
      breathingOnly =
        effectivePreset == EdgeLightPreset.BLUE_PURPLE_BREATHING ||
          effectivePreset == EdgeLightPreset.NOTIFICATION_ALERT ||
          config.reducedMotion,
      glowScale =
        when {
          lowPower -> 0.82f
          else -> (intensity.glowMultiplier * 1.18f).coerceIn(0.95f, 1.52f)
        },
      activationSignal = edgeActivationSignal,
    )
  }

  fun colorsForPreset(
    preset: EdgeLightPreset,
    visualState: EdgeLightVisualState,
    config: EdgeLightConfig,
  ): List<Long> {
    if (visualState == EdgeLightVisualState.ERROR) {
      return listOf(0xFFEF4444L, 0xFFF97316L, 0xFFDC2626L, 0xFFEF4444L)
    }
    if (visualState == EdgeLightVisualState.COMPLETED) {
      return listOf(0xFF10B981L, 0xFF22D3EEL, 0xFF3B82F6L, 0xFF10B981L)
    }
    return when (preset) {
      EdgeLightPreset.GEMINI_FLOW ->
        listOf(
          0xFF4285F4L, // Official Google Blue
          0xFF00D9FFL, // Luminous Cyan
          0xFF34A853L, // Official Google Green
          0xFFFBBC05L, // Official Google Yellow
          0xFFEA4335L, // Official Google Red
          0xFFEC4899L, // Luminous Pink
          0xFFD946EFL, // Neon Magenta
          0xFF873BFFL, // Violet
          0xFF8B5CF6L, // Indigo Violet
          0xFFA855F7L, // Purple Glow
          0xFF3B82F6L, // Royal Blue
          0xFF06B6D4L, // Deep Cyan
          0xFFFDE68AL, // Soft Warm Gold
          0xFF4285F4L, // Seamless Closure
        )
      EdgeLightPreset.RAINBOW_SWEEP ->
        listOf(0xFFEA4335L, 0xFFFBBC05L, 0xFF34A853L, 0xFF00D9FFL, 0xFF4285F4L, 0xFF873BFFL, 0xFFD946EFL, 0xFFEA4335L)
      EdgeLightPreset.BLUE_PURPLE_BREATHING ->
        listOf(0xFF4285F4L, 0xFF00D9FFL, 0xFF06B6D4L, 0xFF3B82F6L, 0xFF873BFFL, 0xFFA855F7L, 0xFFD946EFL, 0xFF4285F4L)
      EdgeLightPreset.ROTATING_GRADIENT ->
        listOf(0xFF4285F4L, 0xFF34A853L, 0xFFFBBC05L, 0xFFEA4335L, 0xFF873BFFL, 0xFF00D9FFL, 0xFF4285F4L)
      EdgeLightPreset.AI_THINKING ->
        listOf(0xFF4285F4L, 0xFF00D9FFL, 0xFF873BFFL, 0xFFD946EFL, 0xFFEA4335L, 0xFFFBBC05L, 0xFF4285F4L)
      EdgeLightPreset.VOICE_LISTENING ->
        listOf(
          0xFF4285F4L, // Google Blue
          0xFF00D9FFL, // Cyan
          0xFF22D3EEL,
          0xFF34A853L, // Google Green
          0xFFFBBC05L, // Google Yellow
          0xFFEA4335L, // Google Red
          0xFFEC4899L,
          0xFF873BFFL,
          0xFF8B5CF6L,
          0xFF3B82F6L,
          0xFFFDE68AL,
          0xFF4285F4L,
        )
      EdgeLightPreset.LIVE_SEARCH ->
        listOf(0xFF0EA5E9L, 0xFF00D9FFL, 0xFF4285F4L, 0xFF873BFFL, 0xFF0EA5E9L)
      EdgeLightPreset.DEEP_RESEARCH ->
        listOf(0xFF14B8A6L, 0xFF00D9FFL, 0xFF287BFFL, 0xFF873BFFL, 0xFF14B8A6L)
      EdgeLightPreset.AI_GENERATING ->
        listOf(
          0xFF287BFFL,
          0xFF00D9FFL,
          0xFF22D3EEL,
          0xFF3B82F6L,
          0xFF873BFFL,
          0xFF8B5CF6L,
          0xFFD946EFL,
          0xFFEC4899L,
          0xFFFDE68AL,
          0xFF4285F4L,
          0xFFEA4335L,
          0xFFFBBC05L,
          0xFF34A853L,
          0xFF287BFFL,
        )
      EdgeLightPreset.NOTIFICATION_ALERT ->
        listOf(0xFF00D9FFL, 0xFF287BFFL, 0xFFD946EFL, 0xFF00D9FFL)
      EdgeLightPreset.CUSTOM_GRADIENT ->
        listOf(
          config.primaryColorArgb,
          config.secondaryColorArgb,
          config.tertiaryColorArgb,
          config.quaternaryColorArgb,
          config.primaryColorArgb,
        )
    }
  }
}
