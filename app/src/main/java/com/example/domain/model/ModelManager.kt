package com.example.domain.model

import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

enum class ModelCapabilityTag(val label: String) {
  CHAT("Chat"),
  REASONING("Reasoning"),
  VISION("Vision"),
  AUDIO_STT("Audio STT"),
  TTS_AUDIO("TTS Audio"),
  LIVE_VOICE("Live Voice"),
  IMAGE_GEN("Image Gen"),
  SEARCH_GROUNDING("Search"),
}

data class ModelRegistryEntry(
  val id: String,
  val displayName: String,
  val provider: ProviderType,
  val category: String,
  val modalities: Set<ModelCapabilityTag>,
  val pricingTier: PricingTier,
  val availability: ModelAvailabilityStatus,
  val maxContextTokens: Int,
  val compatibleEndpoints: List<String>,
  val supportedImageQualities: List<ImageQualityPreset> = emptyList(),
  val isDeprecated: Boolean = false,
  val deprecationNotice: String? = null,
  val isPrimaryDefault: Boolean = false,
)

data class ModelManagerState(
  val entries: List<ModelRegistryEntry> = emptyList(),
  val activeProvider: ProviderType = ProviderType.GEMINI,
  val selectedTextModelId: String = VerifiedModelCatalog.DEFAULT_HYDROGEN_BACKING_MODEL_ID,
  val selectedImageModelId: String = VerifiedModelCatalog.DEFAULT_IMAGE_MODEL_ID,
  val selectedTtsModelId: String = VerifiedModelCatalog.TTS_38_FLASH_MODEL_ID,
  val geminiCatalogVerifiedAtMs: Long? = null,
  val groqCatalogVerifiedAtMs: Long? = null,
)

/**
 * Centralized reactive registry combining the verified Gemini catalog with live project
 * availability checks and dynamically discovered Groq API models.
 *
 * Never fabricates project availability: models remain [ModelAvailabilityStatus.UNVERIFIED]
 * until a live `models` discovery probe runs for that provider, after which unlisted models
 * are explicitly flagged [ModelAvailabilityStatus.UNLISTED_OR_UNAVAILABLE].
 */
@Singleton
class ModelManager @Inject constructor() {

  private val discoveredGeminiMap = linkedMapOf<String, LiveDiscoveredModel>()
  private val discoveredGroqMap = linkedMapOf<String, LiveDiscoveredModel>()
  private var geminiVerifiedAtMs: Long? = null
  private var groqVerifiedAtMs: Long? = null
  private var latestSettings: AppSettings = AppSettings()

  private val _state = MutableStateFlow(ModelManagerState(entries = buildInitialCatalog()))
  val state: StateFlow<ModelManagerState> = _state.asStateFlow()

  fun syncWithSettings(settings: AppSettings) {
    latestSettings = settings
    rebuildState()
  }

  fun updateDiscoveredModels(
    provider: ProviderType,
    discovered: List<LiveDiscoveredModel>,
    verifiedAtMs: Long = System.currentTimeMillis(),
  ) {
    when (provider) {
      ProviderType.GEMINI -> {
        discoveredGeminiMap.clear()
        discovered.forEach { discoveredGeminiMap[it.id] = it }
        geminiVerifiedAtMs = verifiedAtMs
      }
      ProviderType.GROQ -> {
        discoveredGroqMap.clear()
        discovered.forEach { discoveredGroqMap[it.id] = it }
        groqVerifiedAtMs = verifiedAtMs
      }
      else -> Unit
    }
    rebuildState()
  }

  fun clearProviderDiscovery(provider: ProviderType) {
    when (provider) {
      ProviderType.GEMINI -> {
        discoveredGeminiMap.clear()
        geminiVerifiedAtMs = null
      }
      ProviderType.GROQ -> {
        discoveredGroqMap.clear()
        groqVerifiedAtMs = null
      }
      else -> Unit
    }
    rebuildState()
  }

  fun resolveDefaultMainModelId(): String {
    if (geminiVerifiedAtMs == null) {
      return VerifiedModelCatalog.DEFAULT_HYDROGEN_BACKING_MODEL_ID
    }
    if (discoveredGeminiMap.containsKey(VerifiedModelCatalog.DEFAULT_HYDROGEN_BACKING_MODEL_ID)) {
      return VerifiedModelCatalog.DEFAULT_HYDROGEN_BACKING_MODEL_ID
    }
    return discoveredGeminiMap.keys.firstOrNull { id ->
      val lower = id.lowercase()
      !lower.contains("tts") && !lower.contains("image") && !lower.contains("live") && !lower.contains("embedding")
    } ?: VerifiedModelCatalog.DEFAULT_HYDROGEN_BACKING_MODEL_ID
  }

  fun isModelAvailableInProject(provider: ProviderType, modelId: String): ModelAvailabilityStatus {
    if (VerifiedModelCatalog.isDeprecatedModel(modelId)) {
      return ModelAvailabilityStatus.DEPRECATED
    }
    return when (provider) {
      ProviderType.GEMINI ->
        when {
          geminiVerifiedAtMs == null -> ModelAvailabilityStatus.UNVERIFIED
          discoveredGeminiMap.containsKey(modelId) -> ModelAvailabilityStatus.AVAILABLE_IN_PROJECT
          else -> ModelAvailabilityStatus.UNLISTED_OR_UNAVAILABLE
        }
      ProviderType.GROQ ->
        when {
          groqVerifiedAtMs == null -> ModelAvailabilityStatus.UNVERIFIED
          discoveredGroqMap.containsKey(modelId) -> ModelAvailabilityStatus.AVAILABLE_IN_PROJECT
          else -> ModelAvailabilityStatus.UNLISTED_OR_UNAVAILABLE
        }
      else -> ModelAvailabilityStatus.UNVERIFIED
    }
  }

  fun getEntry(modelId: String): ModelRegistryEntry? =
    _state.value.entries.firstOrNull { it.id.equals(modelId.trim(), ignoreCase = true) }

  private fun rebuildState() {
    val entries = buildCatalogWithLiveStatus()
    val activeProvider =
      when (latestSettings.selectedModelOptionName) {
        "GROQ_HIGH_SPEED_REASONING", "GROQ_ULTRA_FAST_HELPER_GUARD" -> ProviderType.GROQ
        else -> ProviderType.GEMINI
      }
    val selectedText =
      if (activeProvider == ProviderType.GROQ) latestSettings.groqReasoningModelId
      else latestSettings.hydrogenBackingModelId

    _state.update {
      ModelManagerState(
        entries = entries,
        activeProvider = activeProvider,
        selectedTextModelId = selectedText,
        selectedImageModelId = latestSettings.imageModelId,
        selectedTtsModelId = latestSettings.selectedTtsModelId,
        geminiCatalogVerifiedAtMs = geminiVerifiedAtMs,
        groqCatalogVerifiedAtMs = groqVerifiedAtMs,
      )
    }
  }

  private fun buildInitialCatalog(): List<ModelRegistryEntry> = buildCatalogWithLiveStatus()

  private fun buildCatalogWithLiveStatus(): List<ModelRegistryEntry> {
    val baseGemini =
      listOf(
        ModelRegistryEntry(
          id = VerifiedModelCatalog.DEFAULT_HYDROGEN_BACKING_MODEL_ID,
          displayName = "Gemini 4 Hydrogen",
          provider = ProviderType.GEMINI,
          category = "Main Intelligence",
          modalities =
            setOf(
              ModelCapabilityTag.CHAT,
              ModelCapabilityTag.REASONING,
              ModelCapabilityTag.VISION,
              ModelCapabilityTag.AUDIO_STT,
              ModelCapabilityTag.SEARCH_GROUNDING,
            ),
          pricingTier = PricingTier.FREE,
          availability = isModelAvailableInProject(ProviderType.GEMINI, VerifiedModelCatalog.DEFAULT_HYDROGEN_BACKING_MODEL_ID),
          maxContextTokens = 1_048_576,
          compatibleEndpoints = listOf("streamGenerateContent", "generateContent"),
          isPrimaryDefault = true,
        ),
        ModelRegistryEntry(
          id = VerifiedModelCatalog.FLAGSHIP_FLASH_38_ID,
          displayName = "Gemini 3.8 Flash",
          provider = ProviderType.GEMINI,
          category = "Fast Intelligence",
          modalities =
            setOf(
              ModelCapabilityTag.CHAT,
              ModelCapabilityTag.REASONING,
              ModelCapabilityTag.VISION,
              ModelCapabilityTag.AUDIO_STT,
              ModelCapabilityTag.SEARCH_GROUNDING,
            ),
          pricingTier = PricingTier.FREE,
          availability = isModelAvailableInProject(ProviderType.GEMINI, VerifiedModelCatalog.FLAGSHIP_FLASH_38_ID),
          maxContextTokens = 1_048_576,
          compatibleEndpoints = listOf("streamGenerateContent", "generateContent"),
        ),
        ModelRegistryEntry(
          id = VerifiedModelCatalog.FAST_FLASH_LITE_31_ID,
          displayName = "Gemini 3.1 Flash-Lite",
          provider = ProviderType.GEMINI,
          category = "Fast Intelligence",
          modalities = setOf(ModelCapabilityTag.CHAT, ModelCapabilityTag.VISION, ModelCapabilityTag.SEARCH_GROUNDING),
          pricingTier = PricingTier.FREE,
          availability = isModelAvailableInProject(ProviderType.GEMINI, VerifiedModelCatalog.FAST_FLASH_LITE_31_ID),
          maxContextTokens = 1_048_576,
          compatibleEndpoints = listOf("streamGenerateContent", "generateContent"),
        ),
        ModelRegistryEntry(
          id = VerifiedModelCatalog.DEFAULT_FLASH_LITE_MODEL_ID,
          displayName = "Gemini 3.5 Flash-Lite",
          provider = ProviderType.GEMINI,
          category = "Fast Intelligence",
          modalities = setOf(ModelCapabilityTag.CHAT, ModelCapabilityTag.VISION, ModelCapabilityTag.SEARCH_GROUNDING),
          pricingTier = PricingTier.FREE,
          availability = isModelAvailableInProject(ProviderType.GEMINI, VerifiedModelCatalog.DEFAULT_FLASH_LITE_MODEL_ID),
          maxContextTokens = 1_048_576,
          compatibleEndpoints = listOf("streamGenerateContent", "generateContent"),
        ),
        ModelRegistryEntry(
          id = VerifiedModelCatalog.REALTIME_VOICE_38_MODEL_ID,
          displayName = "Gemini 3.8 Live",
          provider = ProviderType.GEMINI,
          category = "Real-Time Voice",
          modalities = setOf(ModelCapabilityTag.LIVE_VOICE, ModelCapabilityTag.AUDIO_STT, ModelCapabilityTag.VISION),
          pricingTier = PricingTier.FREE,
          availability = isModelAvailableInProject(ProviderType.GEMINI, VerifiedModelCatalog.REALTIME_VOICE_38_MODEL_ID),
          maxContextTokens = 128_000,
          compatibleEndpoints = listOf("BidiGenerateContent (Live API)"),
        ),
        ModelRegistryEntry(
          id = VerifiedModelCatalog.TTS_38_FLASH_MODEL_ID,
          displayName = "Gemini 3.8 Flash TTS",
          provider = ProviderType.GEMINI,
          category = "Text-to-Speech",
          modalities = setOf(ModelCapabilityTag.TTS_AUDIO),
          pricingTier = PricingTier.FREE,
          availability = isModelAvailableInProject(ProviderType.GEMINI, VerifiedModelCatalog.TTS_38_FLASH_MODEL_ID),
          maxContextTokens = 32_768,
          compatibleEndpoints = listOf("generateContent (AUDIO)"),
        ),
        ModelRegistryEntry(
          id = VerifiedModelCatalog.TTS_38_FLASH_LITE_MODEL_ID,
          displayName = "Gemini 3.8 Flash-Lite TTS",
          provider = ProviderType.GEMINI,
          category = "Text-to-Speech",
          modalities = setOf(ModelCapabilityTag.TTS_AUDIO),
          pricingTier = PricingTier.FREE,
          availability = isModelAvailableInProject(ProviderType.GEMINI, VerifiedModelCatalog.TTS_38_FLASH_LITE_MODEL_ID),
          maxContextTokens = 32_768,
          compatibleEndpoints = listOf("generateContent (AUDIO)"),
        ),
        ModelRegistryEntry(
          id = VerifiedModelCatalog.TTS_31_FLASH_MODEL_ID,
          displayName = "Gemini 3.1 Flash TTS",
          provider = ProviderType.GEMINI,
          category = "Text-to-Speech",
          modalities = setOf(ModelCapabilityTag.TTS_AUDIO),
          pricingTier = PricingTier.FREE,
          availability = isModelAvailableInProject(ProviderType.GEMINI, VerifiedModelCatalog.TTS_31_FLASH_MODEL_ID),
          maxContextTokens = 32_768,
          compatibleEndpoints = listOf("generateContent (AUDIO)"),
        ),
        ModelRegistryEntry(
          id = VerifiedModelCatalog.DEFAULT_IMAGE_MODEL_ID,
          displayName = "Nano Banana 2.1 (Paid)",
          provider = ProviderType.GEMINI,
          category = "Image Generation",
          modalities = setOf(ModelCapabilityTag.IMAGE_GEN, ModelCapabilityTag.VISION),
          pricingTier = PricingTier.PAID,
          availability = isModelAvailableInProject(ProviderType.GEMINI, VerifiedModelCatalog.DEFAULT_IMAGE_MODEL_ID),
          maxContextTokens = 128_000,
          compatibleEndpoints = listOf("generateContent (TEXT+IMAGE)"),
          supportedImageQualities = VerifiedModelCatalog.supportedImageQualities(VerifiedModelCatalog.DEFAULT_IMAGE_MODEL_ID),
        ),
        ModelRegistryEntry(
          id = VerifiedModelCatalog.FLASH_LITE_31_IMAGE_MODEL_ID,
          displayName = "Gemini 3.1 Flash-Lite Image (Paid)",
          provider = ProviderType.GEMINI,
          category = "Image Generation",
          modalities = setOf(ModelCapabilityTag.IMAGE_GEN, ModelCapabilityTag.VISION),
          pricingTier = PricingTier.PAID,
          availability = isModelAvailableInProject(ProviderType.GEMINI, VerifiedModelCatalog.FLASH_LITE_31_IMAGE_MODEL_ID),
          maxContextTokens = 65_536,
          compatibleEndpoints = listOf("generateContent (TEXT+IMAGE)"),
          supportedImageQualities = VerifiedModelCatalog.supportedImageQualities(VerifiedModelCatalog.FLASH_LITE_31_IMAGE_MODEL_ID),
        ),
        ModelRegistryEntry(
          id = VerifiedModelCatalog.DEPRECATED_IMAGE_MODEL_ID,
          displayName = "Gemini 3.1 Flash Image (Deprecated · Paid)",
          provider = ProviderType.GEMINI,
          category = "Image Generation",
          modalities = setOf(ModelCapabilityTag.IMAGE_GEN, ModelCapabilityTag.VISION),
          pricingTier = PricingTier.PAID,
          availability = ModelAvailabilityStatus.DEPRECATED,
          maxContextTokens = 65_536,
          compatibleEndpoints = listOf("generateContent (TEXT+IMAGE)"),
          supportedImageQualities = VerifiedModelCatalog.supportedImageQualities(VerifiedModelCatalog.DEPRECATED_IMAGE_MODEL_ID),
          isDeprecated = true,
          deprecationNotice = "Deprecated image model; prefer gemini-nano-banana-2.1 or gemini-3.1-flash-lite-image.",
        ),
      )

    val extraGemini =
      discoveredGeminiMap.values
        .filter { disc -> baseGemini.none { it.id == disc.id } }
        .map { disc ->
          ModelRegistryEntry(
            id = disc.id,
            displayName = disc.displayName,
            provider = ProviderType.GEMINI,
            category =
              when {
                disc.supportsImageGeneration -> "Image Generation"
                disc.supportsTtsAudio -> "Text-to-Speech"
                disc.supportsLiveAudio -> "Real-Time Voice"
                else -> "Discovered Gemini"
              },
            modalities =
              buildSet {
                if (!disc.supportsImageGeneration && !disc.supportsTtsAudio) add(ModelCapabilityTag.CHAT)
                if (disc.supportsReasoning) add(ModelCapabilityTag.REASONING)
                if (disc.supportsVision) add(ModelCapabilityTag.VISION)
                if (disc.supportsAudioInput) add(ModelCapabilityTag.AUDIO_STT)
                if (disc.supportsTtsAudio) add(ModelCapabilityTag.TTS_AUDIO)
                if (disc.supportsLiveAudio) add(ModelCapabilityTag.LIVE_VOICE)
                if (disc.supportsImageGeneration) add(ModelCapabilityTag.IMAGE_GEN)
                if (disc.supportsGoogleSearchGrounding) add(ModelCapabilityTag.SEARCH_GROUNDING)
              },
            pricingTier = disc.pricingTier,
            availability =
              if (disc.isDeprecated) ModelAvailabilityStatus.DEPRECATED
              else ModelAvailabilityStatus.AVAILABLE_IN_PROJECT,
            maxContextTokens = disc.maxContextTokens,
            compatibleEndpoints = disc.compatibleEndpoints,
            supportedImageQualities =
              if (disc.supportsImageGeneration) VerifiedModelCatalog.supportedImageQualities(disc.id)
              else emptyList(),
            isDeprecated = disc.isDeprecated,
            deprecationNotice = disc.deprecationNotice,
          )
        }

    val groqEntries =
      if (discoveredGroqMap.isNotEmpty()) {
        discoveredGroqMap.values.map { disc ->
          ModelRegistryEntry(
            id = disc.id,
            displayName = disc.displayName,
            provider = ProviderType.GROQ,
            category =
              when {
                disc.supportsAudioInput -> "Audio Transcription (STT)"
                disc.supportsVision -> "Groq Vision"
                disc.supportsReasoning -> "Groq Reasoning"
                else -> "Fast Chat"
              },
            modalities =
              buildSet {
                if (disc.supportsStreaming) add(ModelCapabilityTag.CHAT)
                if (disc.supportsReasoning) add(ModelCapabilityTag.REASONING)
                if (disc.supportsVision) add(ModelCapabilityTag.VISION)
                if (disc.supportsAudioInput) add(ModelCapabilityTag.AUDIO_STT)
              },
            pricingTier = PricingTier.FREE,
            availability =
              if (disc.isDeprecated) ModelAvailabilityStatus.DEPRECATED
              else ModelAvailabilityStatus.AVAILABLE_IN_PROJECT,
            maxContextTokens = disc.maxContextTokens,
            compatibleEndpoints = disc.compatibleEndpoints,
            isDeprecated = disc.isDeprecated,
            deprecationNotice = disc.deprecationNotice,
          )
        }
      } else {
        listOf(
          ModelRegistryEntry(
            id = VerifiedModelCatalog.FALLBACK_GROQ_MODEL_ID,
            displayName = "Llama 3.3 70B Versatile",
            provider = ProviderType.GROQ,
            category = "Groq Chat & Reasoning",
            modalities = setOf(ModelCapabilityTag.CHAT, ModelCapabilityTag.REASONING),
            pricingTier = PricingTier.FREE,
            availability = ModelAvailabilityStatus.UNVERIFIED,
            maxContextTokens = 128_000,
            compatibleEndpoints = listOf("v1/chat/completions"),
          ),
          ModelRegistryEntry(
            id = VerifiedModelCatalog.GROQ_WHISPER_STT_MODEL_ID,
            displayName = "Whisper Large v3 Turbo",
            provider = ProviderType.GROQ,
            category = "Audio Transcription (STT)",
            modalities = setOf(ModelCapabilityTag.AUDIO_STT),
            pricingTier = PricingTier.FREE,
            availability = ModelAvailabilityStatus.UNVERIFIED,
            maxContextTokens = 32_768,
            compatibleEndpoints = listOf("v1/audio/transcriptions"),
          ),
        )
      }

    return baseGemini + extraGemini + groqEntries
  }
}
