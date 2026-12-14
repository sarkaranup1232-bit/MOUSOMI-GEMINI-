package com.example.domain.model

import kotlinx.serialization.Serializable

enum class ProviderType {
  GEMINI,
  GROQ,
  PROXY,
}

enum class OperatingMode(
  val label: String,
  val shortLabel: String,
  val description: String,
) {
  NORMAL_CHAT(
    label = "Normal Chat",
    shortLabel = "Normal",
    description = "Direct conversational AI using the active model or Mousomi Auto",
  ),
  ANALYSIS_THINK(
    label = "Analysis / Think",
    shortLabel = "Analysis",
    description = "Deeper structured reasoning budget without exposing raw internal thoughts",
  ),
  GOOGLE_AI_SEARCH(
    label = "Google AI Search",
    shortLabel = "AI Search",
    description = "Real-time grounded web search with inline clickable citations",
  ),
  DEEP_RESEARCH(
    label = "Deep Research",
    shortLabel = "Deep Research",
    description = "7-stage live multi-source research, verification, and structured report",
  ),
  LATEST_NEWS(
    label = "Latest News",
    shortLabel = "Latest News",
    description = "Date-verified breaking news & real-time updates via Gemini Google Search Grounding",
  ),
  TASK_MODE(
    label = "Task Mode",
    shortLabel = "Task Mode",
    description = "Structured multi-step planning, tool selection, approval gates & step execution",
  ),
}

enum class TaskCategory(val label: String) {
  CASUAL_CONVERSATION("Casual Conversation"),
  GENERAL_KNOWLEDGE("General Knowledge"),
  COMPLEX_REASONING("Complex Reasoning"),
  CODING("Coding"),
  IMAGE_ANALYSIS("Image Analysis"),
  DOCUMENT_ANALYSIS("Document Analysis"),
  RESEARCH_REQUESTS("Research"),
  DATA_ANALYSIS("Data Analysis"),
}

enum class LatencyTier {
  ULTRA_FAST,
  BALANCED,
  DEEP_REASONING,
}

enum class PricingTier(val label: String) {
  FREE("Free Tier"),
  PAID("Paid Tier"),
  UNKNOWN("Tier Unverified"),
}

enum class ModelAvailabilityStatus(val label: String) {
  AVAILABLE_IN_PROJECT("Available in Project"),
  UNLISTED_OR_UNAVAILABLE("Unavailable / Unlisted"),
  DEPRECATED("Deprecated"),
  UNVERIFIED("Unverified"),
}

enum class ResponseLanguage(val label: String, val localeTag: String) {
  AUTO("Auto (Match Prompt)", "en-US"),
  ENGLISH("English (Global)", "en-US"),
  ENGLISH_IN("English (India · en-IN)", "en-IN"),
  ENGLISH_US("English (US · en-US)", "en-US"),
  BENGALI("বাংলা (Bengali)", "bn-BD"),
  BENGALI_IN("বাংলা (India · bn-IN)", "bn-IN"),
  BENGALI_BD("বাংলা (Bangladesh · bn-BD)", "bn-BD"),
  HINDI("हिन्दी (Hindi)", "hi-IN"),
  HINDI_IN("हिन्दी (India · hi-IN)", "hi-IN");

  fun effectiveLocaleTag(): String =
    if (this == AUTO) {
      java.util.Locale.getDefault().toLanguageTag().takeIf { it.isNotBlank() && it != "und" } ?: "en-US"
    } else {
      localeTag
    }
}

data class AiCapabilities(
  val supportsStreaming: Boolean,
  val supportsVision: Boolean,
  val supportsMultiImage: Boolean,
  val supportsSystemInstruction: Boolean,
  val maxContextTokens: Int,
  val supportsGoogleSearchGrounding: Boolean = false,
  val supportsAudioInput: Boolean = false,
  val supportsVideoFrameAnalysis: Boolean = supportsVision,
  val supportsImageGeneration: Boolean = false,
  val supportsLiveAudio: Boolean = false,
  val supportsPromptGuard: Boolean = false,
  val supportsTtsAudio: Boolean = false,
)

data class AiModelSpec(
  val id: String,
  val displayName: String,
  val shortLabel: String,
  val provider: ProviderType,
  val latencyTier: LatencyTier,
  val capabilities: AiCapabilities,
  val description: String,
  val selectorSlotId: String = id,
  val fallbackModelIds: List<String> = emptyList(),
  val pricingTier: PricingTier = PricingTier.FREE,
  val isDeprecated: Boolean = false,
  val compatibleEndpoints: List<String> = listOf("streamGenerateContent", "generateContent"),
)

object VerifiedModelCatalog {
  const val HYDROGEN_SLOT_ID = "gemini_4_hydrogen"
  const val FLASH_LITE_SLOT_ID = "gemini_flash_lite"
  const val LIVE_AUDIO_SLOT_ID = "gemini_live_audio"
  const val GROQ_REASONING_SLOT_ID = "groq_high_speed_reasoning"
  const val GROQ_HELPER_GUARD_SLOT_ID = "groq_helper_guard"
  const val MOUSOMI_AUTO_SLOT_ID = "mousomi_auto"

  const val DEFAULT_HYDROGEN_BACKING_MODEL_ID = "gemini-4-hydrogen"
  const val NEON_GROUNDING_MODEL_ID = "gemini-4-hydrogen"
  const val ARGON_PRO_MODEL_ID = "gemini-3.8-flash"
  const val FLAGSHIP_FLASH_38_ID = "gemini-3.8-flash"
  const val LEGACY_HYDROGEN_FALLBACK_ID = "gemini-3.5-flash-lite"
  const val BALANCED_CODING_36_ID = "gemini-3.8-flash"
  const val FAST_FLASH_LITE_31_ID = "gemini-3.5-flash-lite"
  const val DEFAULT_FLASH_LITE_MODEL_ID = "gemini-3.5-flash-lite"
  const val DEFAULT_LIVE_AUDIO_MODEL_ID = "gemini-4-live"
  const val REALTIME_VOICE_38_MODEL_ID = "gemini-4-live"
  const val LIVE_TRANSLATE_MODEL_ID = "gemini-4-live-translate"
  const val TRANSCRIBE_MODEL_ID = "gemini-3.5-transcribe"
  const val TTS_38_FLASH_MODEL_ID = "gemini-3.1-flash-tts-preview"
  const val TTS_38_FLASH_LITE_MODEL_ID = "gemini-3.1-flash-tts-preview"
  const val TTS_31_FLASH_MODEL_ID = "gemini-3.1-flash-tts-preview"
  const val DEFAULT_GROQ_REASONING_MODEL_ID = "llama-3.3-70b-versatile"
  const val FALLBACK_GROQ_REASONING_MODEL_ID = "llama-3.3-70b-versatile"
  const val FALLBACK_GROQ_MODEL_ID = "llama-3.3-70b-versatile"
  const val GROQ_INSTANT_8B_MODEL_ID = "llama-3.1-8b-instant"
  const val GROQ_WHISPER_STT_MODEL_ID = "whisper-large-v3-turbo"
  const val DEFAULT_GROQ_HELPER_MODEL_ID = "llama-3.1-8b-instant"
  const val GROQ_SAFEGUARD_MODEL_ID = "llama-3.1-8b-instant"

  val deprecatedGeminiModelIds: Set<String> =
    setOf(
      "gemini-1.5-flash",
      "gemini-1.5-pro",
      "gemini-2.0-flash",
      "gemini-2.0-flash-lite",
      "gemini-2.0-flash-live-001",
      "gemini-2.5-flash",
      "gemini-2.5-pro",
      "gemini-2.5-flash-lite",
      "gemini-2.5-flash-preview-tts",
      "gemini-4-argon",
      "gemini-nano-banana-2.1",
      "gemini-3-pro-image",
      "gemini-3.1-flash-lite-image",
      "gemini-3.8-flash-tts",
      "gemini-3.8-flash-lite-tts",
    )

  val geminiTtsModelIds: List<String> = listOf(TTS_31_FLASH_MODEL_ID)

  fun isDeprecatedModel(modelId: String): Boolean =
    modelId.trim().lowercase() in deprecatedGeminiModelIds

  fun normalizeGeminiModelId(raw: String?): String {
    val clean = raw.orEmpty().trim().removePrefix("models/")
    if (clean.isBlank()) return DEFAULT_HYDROGEN_BACKING_MODEL_ID
    val lower = clean.lowercase()
    return when {
      lower == "gemini-4-argon" || lower.contains("argon") || lower == "gemini-1.5-pro" || lower == "gemini-2.5-pro" || lower == "gemini-pro" ->
        FLAGSHIP_FLASH_38_ID
      lower == "gemini-3.5-flash-lite" || lower == "gemini-3.1-flash-lite" || lower == "gemini-2.0-flash-lite" || lower == "gemini-2.5-flash-lite" ->
        DEFAULT_FLASH_LITE_MODEL_ID
      lower == "gemini-3.8-flash" || lower == "gemini-3.6-flash" ->
        FLAGSHIP_FLASH_38_ID
      lower == "gemini-4-hydrogen" ||
        lower == "gemini-4-neon" ||
        lower == "gemini-1.5-flash" ||
        lower == "gemini-2.0-flash" ||
        lower == "gemini-2.5-flash" ||
        lower == "auto" ->
        DEFAULT_HYDROGEN_BACKING_MODEL_ID
      else -> clean
    }
  }

  fun normalizeGroqModelId(raw: String?, helper: Boolean = false): String {
    val clean = raw.orEmpty().trim()
    if (clean.isBlank()) {
      return if (helper) DEFAULT_GROQ_HELPER_MODEL_ID else DEFAULT_GROQ_REASONING_MODEL_ID
    }
    val lower = clean.lowercase()
    return when {
      "qwen3.8" in lower ||
        "gpt-oss-120b" in lower ||
        "mixtral-8x7b" in lower ||
        "llama3-70b" in lower ->
        DEFAULT_GROQ_REASONING_MODEL_ID
      "gpt-oss-20b" in lower ||
        "gpt-oss-safeguard" in lower ||
        "llama3-8b" in lower ->
        DEFAULT_GROQ_HELPER_MODEL_ID
      else -> clean
    }
  }

  fun normalizeLiveModelId(raw: String?): String {
    val clean = raw.orEmpty().trim().removePrefix("models/")
    if (clean.isBlank()) return DEFAULT_LIVE_AUDIO_MODEL_ID
    val lower = clean.lowercase()
    return when {
      lower == "gemini-2.0-flash-live-001" ||
        lower == "gemini-3.8-live" ||
        !lower.contains("live") ->
        DEFAULT_LIVE_AUDIO_MODEL_ID
      else -> clean
    }
  }

  fun normalizeTtsModelId(raw: String?): String {
    val clean = raw.orEmpty().trim().removePrefix("models/")
    if (clean.isBlank()) return "android_tts"
    val lower = clean.lowercase()
    return when {
      lower == "android_tts" -> "android_tts"
      lower == "gemini-2.5-flash-preview-tts" ||
        lower == "gemini-3.8-flash-tts" ||
        lower == "gemini-3.8-flash-lite-tts" ||
        lower == "gemini-3.1-flash-tts" ->
        TTS_31_FLASH_MODEL_ID
      !lower.contains("tts") -> "android_tts"
      else -> clean
    }
  }

  fun createHydrogenSpec(backingModelId: String = DEFAULT_HYDROGEN_BACKING_MODEL_ID): AiModelSpec {
    val cleanId = normalizeGeminiModelId(backingModelId)
    val display =
      when (cleanId) {
        FLAGSHIP_FLASH_38_ID -> "Gemini 3.8 Flash"
        DEFAULT_FLASH_LITE_MODEL_ID -> "Gemini 3.5 Flash-Lite"
        else -> "Gemini 4 Hydrogen"
      }
    val short =
      when (cleanId) {
        FLAGSHIP_FLASH_38_ID -> "3.8 Flash"
        DEFAULT_FLASH_LITE_MODEL_ID -> "3.5 Lite"
        else -> "4 Hydrogen"
      }
    return AiModelSpec(
      id = cleanId,
      selectorSlotId = HYDROGEN_SLOT_ID,
      displayName = display,
      shortLabel = short,
      provider = ProviderType.GEMINI,
      latencyTier = LatencyTier.BALANCED,
      capabilities =
        AiCapabilities(
          supportsStreaming = true,
          supportsVision = true,
          supportsMultiImage = true,
          supportsSystemInstruction = true,
          maxContextTokens = 1_048_576,
          supportsGoogleSearchGrounding = true,
          supportsAudioInput = true,
          supportsVideoFrameAnalysis = true,
        ),
      description = "Free Multimodal Reasoning, Docs, Code, Search & Maps Grounding ($cleanId)",
      fallbackModelIds = listOf(FLAGSHIP_FLASH_38_ID, DEFAULT_FLASH_LITE_MODEL_ID),
    )
  }

  fun createArgonProSpec(): AiModelSpec = createFlash38Spec()

  fun createNeonGroundingSpec(): AiModelSpec =
    AiModelSpec(
      id = NEON_GROUNDING_MODEL_ID,
      selectorSlotId = HYDROGEN_SLOT_ID,
      displayName = "Gemini 4 Hydrogen (Search & Maps)",
      shortLabel = "4 Hydrogen",
      provider = ProviderType.GEMINI,
      latencyTier = LatencyTier.BALANCED,
      capabilities =
        AiCapabilities(
          supportsStreaming = true,
          supportsVision = true,
          supportsMultiImage = true,
          supportsSystemInstruction = true,
          maxContextTokens = 1_048_576,
          supportsGoogleSearchGrounding = true,
          supportsAudioInput = true,
          supportsVideoFrameAnalysis = true,
        ),
      description = "Real-time Freshness, Google Search & Google Maps Grounding",
      fallbackModelIds = listOf(DEFAULT_FLASH_LITE_MODEL_ID),
    )

  fun createFlash38Spec(): AiModelSpec =
    AiModelSpec(
      id = FLAGSHIP_FLASH_38_ID,
      selectorSlotId = HYDROGEN_SLOT_ID,
      displayName = "Gemini 3.8 Flash",
      shortLabel = "3.8 Flash",
      provider = ProviderType.GEMINI,
      latencyTier = LatencyTier.BALANCED,
      capabilities =
        AiCapabilities(
          supportsStreaming = true,
          supportsVision = true,
          supportsMultiImage = true,
          supportsSystemInstruction = true,
          maxContextTokens = 1_048_576,
          supportsGoogleSearchGrounding = true,
          supportsAudioInput = true,
          supportsVideoFrameAnalysis = true,
        ),
      description = "Free General-Purpose Reasoning, Coding & Multimodal ($FLAGSHIP_FLASH_38_ID)",
      fallbackModelIds = listOf(DEFAULT_HYDROGEN_BACKING_MODEL_ID, DEFAULT_FLASH_LITE_MODEL_ID),
    )

  fun createFlash36Spec(): AiModelSpec = createFlash38Spec()

  fun createFlashLite31Spec(): AiModelSpec =
    AiModelSpec(
      id = FAST_FLASH_LITE_31_ID,
      selectorSlotId = FLASH_LITE_SLOT_ID,
      displayName = "Gemini 3.5 Flash-Lite",
      shortLabel = "3.5 Lite",
      provider = ProviderType.GEMINI,
      latencyTier = LatencyTier.ULTRA_FAST,
      capabilities =
        AiCapabilities(
          supportsStreaming = true,
          supportsVision = true,
          supportsMultiImage = true,
          supportsSystemInstruction = true,
          maxContextTokens = 1_048_576,
          supportsGoogleSearchGrounding = true,
          supportsAudioInput = true,
          supportsVideoFrameAnalysis = true,
        ),
      description = "Ultra-Fast Free Intelligence · Gemini 3.5 Flash-Lite",
    )

  fun createLiveVoice38Spec(): AiModelSpec =
    AiModelSpec(
      id = REALTIME_VOICE_38_MODEL_ID,
      selectorSlotId = LIVE_AUDIO_SLOT_ID,
      displayName = "Gemini 4 Live",
      shortLabel = "Live Audio",
      provider = ProviderType.GEMINI,
      latencyTier = LatencyTier.ULTRA_FAST,
      capabilities =
        AiCapabilities(
          supportsStreaming = true,
          supportsVision = true,
          supportsMultiImage = false,
          supportsSystemInstruction = true,
          maxContextTokens = 128_000,
          supportsAudioInput = true,
          supportsLiveAudio = true,
        ),
      description = "Real-Time Voice Conversations · $REALTIME_VOICE_38_MODEL_ID",
      compatibleEndpoints = listOf("BidiGenerateContent"),
    )

  fun createTtsSpec(modelId: String = TTS_38_FLASH_MODEL_ID): AiModelSpec {
    val cleanId = normalizeTtsModelId(modelId)
    return AiModelSpec(
      id = cleanId,
      selectorSlotId = cleanId,
      displayName = "Gemini TTS ($cleanId)",
      shortLabel = "TTS",
      provider = ProviderType.GEMINI,
      latencyTier = LatencyTier.ULTRA_FAST,
      capabilities =
        AiCapabilities(
          supportsStreaming = false,
          supportsVision = false,
          supportsMultiImage = false,
          supportsSystemInstruction = false,
          maxContextTokens = 32_768,
          supportsTtsAudio = true,
        ),
      description = "Gemini Text-to-Speech ($cleanId)",
      compatibleEndpoints = listOf("generateContent"),
    )
  }

  val geminiFlashLite =
    AiModelSpec(
      id = DEFAULT_FLASH_LITE_MODEL_ID,
      selectorSlotId = FLASH_LITE_SLOT_ID,
      displayName = "Gemini 3.5 Flash-Lite",
      shortLabel = "3.5 Lite",
      provider = ProviderType.GEMINI,
      latencyTier = LatencyTier.ULTRA_FAST,
      capabilities =
        AiCapabilities(
          supportsStreaming = true,
          supportsVision = true,
          supportsMultiImage = true,
          supportsSystemInstruction = true,
          maxContextTokens = 1_048_576,
          supportsGoogleSearchGrounding = true,
          supportsAudioInput = true,
          supportsVideoFrameAnalysis = true,
        ),
      description = "Ultra-Fast Free Intelligence · Low Latency Everyday Tasks",
      fallbackModelIds = listOf(DEFAULT_HYDROGEN_BACKING_MODEL_ID),
    )

  val geminiLiveAudio =
    AiModelSpec(
      id = DEFAULT_LIVE_AUDIO_MODEL_ID,
      selectorSlotId = LIVE_AUDIO_SLOT_ID,
      displayName = "Gemini Live Audio",
      shortLabel = "Live Audio",
      provider = ProviderType.GEMINI,
      latencyTier = LatencyTier.ULTRA_FAST,
      capabilities =
        AiCapabilities(
          supportsStreaming = true,
          supportsVision = true,
          supportsMultiImage = false,
          supportsSystemInstruction = true,
          maxContextTokens = 128_000,
          supportsAudioInput = true,
          supportsLiveAudio = true,
        ),
      description = "Real-Time Voice Intelligence · Duplex Mic & Natural Speech",
      fallbackModelIds = listOf(DEFAULT_HYDROGEN_BACKING_MODEL_ID),
    )

  fun createGroqReasoningSpec(modelId: String = DEFAULT_GROQ_REASONING_MODEL_ID): AiModelSpec {
    val cleanId = normalizeGroqModelId(modelId, helper = false)
    val lower = cleanId.lowercase()
    val hasVision =
      lower.contains("vision") ||
        lower.contains("llama-4-scout") ||
        lower.contains("llama-4-maverick")
    val hasNativeSearch = lower.contains("compound") || lower.contains("browser")
    return AiModelSpec(
      id = cleanId,
      selectorSlotId = GROQ_REASONING_SLOT_ID,
      displayName = "Groq High-Speed Reasoning",
      shortLabel = "Groq Reason",
      provider = ProviderType.GROQ,
      latencyTier = LatencyTier.DEEP_REASONING,
      capabilities =
        AiCapabilities(
          supportsStreaming = true,
          supportsVision = hasVision,
          supportsMultiImage = hasVision,
          supportsSystemInstruction = true,
          maxContextTokens = 131_072,
          supportsGoogleSearchGrounding = false,
          supportsAudioInput = false,
          supportsVideoFrameAnalysis = false,
        ),
      description =
        buildString {
          append("Fast Reasoning & Coding ($cleanId)")
          if (hasNativeSearch) append(" · Native Search")
        },
      fallbackModelIds = listOf(FALLBACK_GROQ_MODEL_ID, GROQ_INSTANT_8B_MODEL_ID),
    )
  }

  fun createGroqHelperGuardSpec(modelId: String = DEFAULT_GROQ_HELPER_MODEL_ID): AiModelSpec {
    val cleanId = normalizeGroqModelId(modelId, helper = true)
    return AiModelSpec(
      id = cleanId,
      selectorSlotId = GROQ_HELPER_GUARD_SLOT_ID,
      displayName = "Groq Ultra-Fast Helper & Guard",
      shortLabel = "Helper & Guard",
      provider = ProviderType.GROQ,
      latencyTier = LatencyTier.ULTRA_FAST,
      capabilities =
        AiCapabilities(
          supportsStreaming = true,
          supportsVision = false,
          supportsMultiImage = false,
          supportsSystemInstruction = true,
          maxContextTokens = 128_000,
          supportsPromptGuard = true,
        ),
      description = "Ultra-Fast Helper & Prompt Safety ($cleanId)",
      fallbackModelIds = listOf(GROQ_INSTANT_8B_MODEL_ID, FALLBACK_GROQ_MODEL_ID),
    )
  }

  val mousomiAuto =
    AiModelSpec(
      id = "auto",
      selectorSlotId = MOUSOMI_AUTO_SLOT_ID,
      displayName = "Mousomi Auto",
      shortLabel = "Auto",
      provider = ProviderType.GEMINI,
      latencyTier = LatencyTier.BALANCED,
      capabilities =
        AiCapabilities(
          supportsStreaming = true,
          supportsVision = true,
          supportsMultiImage = true,
          supportsSystemInstruction = true,
          maxContextTokens = 1_048_576,
          supportsGoogleSearchGrounding = true,
          supportsAudioInput = true,
          supportsVideoFrameAnalysis = true,
          supportsImageGeneration = false,
          supportsLiveAudio = true,
        ),
      description = "Smart Automatic Router · Displays the actual active backing model",
    )

  // Preserved legacy aliases for compatibility with existing router & tests
  val geminiPro: AiModelSpec = createArgonProSpec()
  val geminiFlash: AiModelSpec = createHydrogenSpec()
  val groqReasoning: AiModelSpec = createGroqReasoningSpec()
  val groqHelperGuard: AiModelSpec = createGroqHelperGuardSpec()

  val groqLlama70b =
    AiModelSpec(
      id = "llama-3.3-70b-versatile",
      displayName = "Groq Llama 3.3 70B",
      shortLabel = "Groq 70B",
      provider = ProviderType.GROQ,
      latencyTier = LatencyTier.BALANCED,
      capabilities =
        AiCapabilities(
          supportsStreaming = true,
          supportsVision = false,
          supportsMultiImage = false,
          supportsSystemInstruction = true,
          maxContextTokens = 128_000,
        ),
      description = "High-speed versatile text reasoning via Groq",
    )

  val groqLlama8bInstant =
    AiModelSpec(
      id = "llama-3.1-8b-instant",
      displayName = "Groq Llama 3.1 8B",
      shortLabel = "Groq 8B",
      provider = ProviderType.GROQ,
      latencyTier = LatencyTier.ULTRA_FAST,
      capabilities =
        AiCapabilities(
          supportsStreaming = true,
          supportsVision = false,
          supportsMultiImage = false,
          supportsSystemInstruction = true,
          maxContextTokens = 128_000,
        ),
      description = "Ultra-low-latency text chat via Groq",
    )

  fun buildSelectableModels(settings: AppSettings = AppSettings()): List<AiModelSpec> =
    listOf(
      createHydrogenSpec(settings.hydrogenBackingModelId),
      createArgonProSpec(),
      geminiFlashLite,
      geminiLiveAudio,
      createGroqReasoningSpec(settings.groqReasoningModelId),
      createGroqHelperGuardSpec(settings.groqHelperGuardModelId),
      mousomiAuto,
    )

  fun buildSevenSelectableModels(settings: AppSettings = AppSettings()): List<AiModelSpec> =
    buildSelectableModels(settings)

  val sevenSelectableModels: List<AiModelSpec> = buildSelectableModels()

  val allModels: List<AiModelSpec> =
    sevenSelectableModels + listOf(groqLlama70b, groqLlama8bInstant)

  fun resolveModelBySlot(slotId: String, settings: AppSettings = AppSettings()): AiModelSpec =
    when (slotId) {
      HYDROGEN_SLOT_ID -> createHydrogenSpec(settings.hydrogenBackingModelId)
      FLASH_LITE_SLOT_ID, "gemini_flash" -> geminiFlashLite
      LIVE_AUDIO_SLOT_ID -> geminiLiveAudio
      GROQ_REASONING_SLOT_ID, "groq_reasoning" -> createGroqReasoningSpec(settings.groqReasoningModelId)
      GROQ_HELPER_GUARD_SLOT_ID -> createGroqHelperGuardSpec(settings.groqHelperGuardModelId)
      MOUSOMI_AUTO_SLOT_ID, "auto" -> mousomiAuto
      else -> createHydrogenSpec(settings.hydrogenBackingModelId)
    }
}

data class RoutingDecision(
  val selectedModel: AiModelSpec,
  val category: TaskCategory,
  val reason: String,
  val useProxy: Boolean,
  val intelligenceIntent: IntelligenceIntent = IntelligenceIntent.NORMAL_AI,
  val resolvedFromAuto: Boolean = false,
  val operatingMode: OperatingMode = OperatingMode.NORMAL_CHAT,
)

@Serializable
data class TokenUsage(
  val promptTokens: Int = 0,
  val completionTokens: Int = 0,
  val totalTokens: Int = 0,
)

@Serializable
data class ProcessedImagePayload(
  val uriString: String,
  val mimeType: String,
  val base64Data: String,
  val width: Int,
  val height: Int,
  val byteSize: Int,
  val exifSummary: String? = null,
)

sealed interface AiResponseState {
  data object Idle : AiResponseState

  data object Loading : AiResponseState

  data class Thinking(val detail: String = "Classifying intent & routing model…") : AiResponseState

  data class Searching(val detail: String = "Gathering context & running tools…") : AiResponseState

  data class Generating(val modelName: String) : AiResponseState

  data class Streaming(
    val partialText: String,
    val modelName: String,
    val tokenUsage: TokenUsage? = null,
  ) : AiResponseState

  data class Completed(
    val fullText: String,
    val modelName: String,
    val tokenUsage: TokenUsage? = null,
  ) : AiResponseState

  data class Error(
    val message: String,
    val recoverable: Boolean = true,
  ) : AiResponseState

  data object Cancelled : AiResponseState
}

data class DomainConversation(
  val id: String,
  val title: String,
  val createdAtMs: Long,
  val updatedAtMs: Long,
)

data class DomainMessage(
  val id: String,
  val conversationId: String,
  val isUser: Boolean,
  val text: String,
  val timestampMs: Long,
  val imageUris: List<String> = emptyList(),
  val isSampleArtwork: Boolean = false,
  val modelUsed: String? = null,
  val categoryLabel: String? = null,
  val tokenUsage: TokenUsage? = null,
  val isError: Boolean = false,
  val blocks: List<ResponseBlock> = emptyList(),
  val attachedMediaSummaries: List<PendingMediaItem> = emptyList(),
)

enum class ConnectionMode(val label: String) {
  DIRECT_DEV_KEYS("Direct Dev Keys"),
  BACKEND_PROXY("HTTPS Backend Proxy"),
}

enum class NaturalVoicePreset(
  val apiVoiceName: String,
  val displayLabel: String,
  val subtitle: String,
  val gender: VoiceGender,
) {
  AOEDE("Aoede", "Aoede · Google Natural Female", "Warm, expressive default female voice", VoiceGender.FEMALE),
  KORE("Kore", "Kore · Natural Female", "Clear, friendly conversational female voice", VoiceGender.FEMALE),
  LEDA("Leda", "Leda · Soft Natural Female", "Gentle, calm storytelling female voice", VoiceGender.FEMALE),
  ZEPHYR("Zephyr", "Zephyr · Bright Female", "Energetic, crisp assistant female voice", VoiceGender.FEMALE),
  PUCK("Puck", "Puck · Expressive Male", "Upbeat, conversational male voice", VoiceGender.MALE),
  CHARON("Charon", "Charon · Deep Calm Male", "Composed, warm deep male voice", VoiceGender.MALE),
  FENRIR("Fenrir", "Fenrir · Crisp Male", "Direct, articulate assistant male voice", VoiceGender.MALE);

  companion object {
    val femalePresets: List<NaturalVoicePreset> = entries.filter { it.gender == VoiceGender.FEMALE }
    val malePresets: List<NaturalVoicePreset> = entries.filter { it.gender == VoiceGender.MALE }

    fun fromNameOrDefault(raw: String?): NaturalVoicePreset =
      entries.firstOrNull { it.name.equals(raw, ignoreCase = true) || it.apiVoiceName.equals(raw, ignoreCase = true) }
        ?: AOEDE
  }
}

data class VoicePreferences(
  val preferredLanguage: ResponseLanguage = ResponseLanguage.AUTO,
  val autoSpeakResponses: Boolean = false,
  val speechRate: Float = 1.0f,
  val pitch: Float = 1.0f,
  val voiceGender: VoiceGender = VoiceGender.FEMALE,
  val activationSoundEnabled: Boolean = true,
  val preferredVoiceName: String = "",
  val volume: Float = 1.0f,
  val autoLanguageDetection: Boolean = true,
  val voicePreset: NaturalVoicePreset = NaturalVoicePreset.AOEDE,
  val autoSwitchVoiceDaily: Boolean = false,
  val voiceSessionRotationCount: Int = 0,
  val wakePhrase: String = "Mousomi wake up",
  val wakeStandbyEnabled: Boolean = false,
) {
  fun resolveActiveVoicePreset(dayOfYear: Int = java.util.Calendar.getInstance().get(java.util.Calendar.DAY_OF_YEAR)): NaturalVoicePreset {
    if (!autoSwitchVoiceDaily) {
      return if (voicePreset.gender == voiceGender) {
        voicePreset
      } else {
        if (voiceGender == VoiceGender.FEMALE) NaturalVoicePreset.AOEDE else NaturalVoicePreset.CHARON
      }
    }
    val pool =
      if (voiceGender == VoiceGender.FEMALE) NaturalVoicePreset.femalePresets
      else NaturalVoicePreset.entries
    val index = ((dayOfYear + voiceSessionRotationCount).coerceAtLeast(0)) % pool.size
    return pool[index]
  }
}

data class LiveDiscoveredModel(
  val id: String,
  val displayName: String,
  val provider: ProviderType,
  val supportsStreaming: Boolean = true,
  val supportsVision: Boolean = false,
  val supportsAudioInput: Boolean = false,
  val supportsGoogleSearchGrounding: Boolean = false,
  val supportsReasoning: Boolean = false,
  val supportsNativeBrowserSearch: Boolean = false,
  val supportsLiveAudio: Boolean = false,
  val ownedBy: String = "",
  val supportsImageGeneration: Boolean = false,
  val supportsTtsAudio: Boolean = false,
  val pricingTier: PricingTier = PricingTier.FREE,
  val isDeprecated: Boolean = false,
  val deprecationNotice: String? = null,
  val compatibleEndpoints: List<String> = listOf("generateContent"),
  val maxContextTokens: Int = 128_000,
)

data class ProviderTestReport(
  val provider: ProviderType,
  val health: ProviderConnectionHealth,
  val message: String,
  val maskedKey: String = "",
  val discoveredModels: List<LiveDiscoveredModel> = emptyList(),
  val checkedAtMs: Long = System.currentTimeMillis(),
  val httpStatusCode: Int? = null,
  val rateLimitInfo: String? = null,
  val errorDetail: String? = null,
  val lastSuccessfulTestAtMs: Long? = null,
)

data class AppSettings(
  val connectionMode: ConnectionMode = ConnectionMode.DIRECT_DEV_KEYS,
  val proxyBaseUrl: String = "",
  val geminiApiKey: String = "",
  val groqApiKey: String = "",
  val themeModeName: String = "LIGHT",
  val voicePreferences: VoicePreferences = VoicePreferences(),
  val selectedModelOptionName: String = "GEMINI_4_HYDROGEN",
  val operatingModeName: String = OperatingMode.NORMAL_CHAT.name,
  val hydrogenBackingModelId: String = VerifiedModelCatalog.DEFAULT_HYDROGEN_BACKING_MODEL_ID,
  val groqReasoningModelId: String = VerifiedModelCatalog.DEFAULT_GROQ_REASONING_MODEL_ID,
  val groqHelperGuardModelId: String = VerifiedModelCatalog.DEFAULT_GROQ_HELPER_MODEL_ID,
  val externalSearchUrl: String = "",
  val externalSearchApiKey: String = "",
  val analyticsSandboxEnabled: Boolean = false,
  val composerGlowIntensity: Float = 0.85f,
  val edgeLightConfig: EdgeLightConfig = EdgeLightConfig(),
  val floatingOrbConfig: FloatingOrbConfig = FloatingOrbConfig(),
  val screenIntelligenceConfig: ScreenIntelligenceConfig = ScreenIntelligenceConfig(),
  val agentBudgetConfig: AgentBudgetConfig = AgentBudgetConfig(),
  val notificationConfig: NotificationIntelligenceConfig = NotificationIntelligenceConfig(),
  val privacyPerformanceConfig: PrivacyAndPerformanceConfig = PrivacyAndPerformanceConfig(),
  val selectedTtsModelId: String = "android_tts",
  val allowAutomaticModelFallback: Boolean = false,
  val useLocalDevProxy: Boolean = false,
  val savedMiniAppsJson: String = "[]",
  val elevenLabsApiKey: String = "",
  val elevenLabsVoiceId: String = "",
  val elevenLabsModelId: String = "eleven_multilingual_v2",
  val elevenLabsVoiceName: String = "",
) {
  fun isElevenLabsActive(): Boolean =
    elevenLabsApiKey.trim().isNotEmpty() && elevenLabsVoiceId.trim().isNotEmpty()
}
