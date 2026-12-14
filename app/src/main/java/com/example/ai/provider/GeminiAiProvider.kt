package com.example.ai.provider

import com.example.ai.firebase.FirebaseAiLogicService
import com.example.ai.provider.api.GeminiApiService
import com.example.ai.provider.dto.GeminiContent
import com.example.ai.provider.dto.GeminiFunctionCallDto
import com.example.ai.provider.dto.GeminiFunctionResponseDto
import com.example.ai.provider.dto.GeminiGenerateRequest
import com.example.ai.provider.dto.GeminiGenerateResponse
import com.example.ai.provider.dto.GeminiGenerationConfig
import com.example.ai.provider.dto.GeminiInlineData
import com.example.ai.provider.dto.GeminiPart
import com.example.ai.provider.dto.GeminiThinkingConfig
import com.example.ai.provider.dto.GeminiTool
import com.example.ai.sse.SseStreamParser
import com.example.core.device.PhoneFunctionCallingBridge
import com.example.core.network.AiProviderException
import com.example.core.network.RetryPolicy
import com.example.domain.model.ProviderType
import com.example.domain.model.SearchResultItem
import com.example.domain.model.SourceVerificationStatus
import com.example.domain.model.TokenUsage
import com.example.domain.model.VerifiedModelCatalog
import java.net.URI
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

@Singleton
class GeminiAiProvider @Inject constructor(
  private val apiService: GeminiApiService,
  private val json: Json,
  private val firebaseAiLogicService: FirebaseAiLogicService? = null,
  private val phoneFunctionCallingBridge: PhoneFunctionCallingBridge? = null,
) : AiProvider {

  override val providerType: ProviderType = ProviderType.GEMINI

  override fun streamChat(request: AiChatRequest): Flow<AiStreamEvent> = flow {
    val apiKey = request.settings.geminiApiKey.trim()
    if (apiKey.isEmpty()) {
      if (firebaseAiLogicService != null && firebaseAiLogicService.isAvailable()) {
        emitAll(firebaseAiLogicService.streamMultimodalChat(request))
        return@flow
      }
      throw AiProviderException("Google Gemini API key is not configured and Firebase AI Logic is unavailable.")
    }

    val conversationContents =
      request.turns.map { turn ->
        val parts = buildList {
          turn.images.forEach { img ->
            add(
              GeminiPart(
                inlineData = GeminiInlineData(mimeType = img.mimeType, data = img.base64Data)
              )
            )
          }
          if (turn.text.isNotBlank()) {
            add(GeminiPart(text = turn.text))
          }
        }
        GeminiContent(
          role = if (turn.isUser) "user" else "model",
          parts = parts,
        )
      }.toMutableList()

    val resolvedModelId = VerifiedModelCatalog.normalizeGeminiModelId(request.model.id)
    val thinkingConfig = thinkingConfigForModel(resolvedModelId, request.highReasoning)
    val tools =
      when {
        request.enableGoogleMapsGrounding ->
          buildList {
            add(GeminiTool(google_maps = JsonObject(emptyMap())))
            if (request.enableGoogleSearchGrounding && request.model.capabilities.supportsGoogleSearchGrounding) {
              add(GeminiTool(google_search = JsonObject(emptyMap())))
            }
          }
        request.enableGoogleSearchGrounding && request.model.capabilities.supportsGoogleSearchGrounding ->
          listOf(GeminiTool(google_search = JsonObject(emptyMap())))
        request.enablePhoneTools && phoneFunctionCallingBridge != null ->
          listOf(GeminiTool(functionDeclarations = PhoneFunctionCallingBridge.restFunctionDeclarationsJson()))
        else -> null
      }

    var lastUsage: TokenUsage? = null
    val emittedSourceUrls = LinkedHashSet<String>()
    val groundedItems = mutableListOf<SearchResultItem>()

    try {
      var remainingRounds = MAX_TOOL_ROUNDS
      while (remainingRounds-- > 0) {
        val payload =
          GeminiGenerateRequest(
            contents = conversationContents.toList(),
            systemInstruction =
              request.systemPrompt.takeIf { it.isNotBlank() }?.let {
                GeminiContent(parts = listOf(GeminiPart(text = it)))
              },
            generationConfig =
              GeminiGenerationConfig(
                temperature = request.temperature,
                thinkingConfig = thinkingConfig,
              ),
            tools = tools,
          )

        val collectedCalls = mutableListOf<GeminiFunctionCallDto>()
        SseStreamParser.parseDataEvents {
          apiService.streamGenerateContent(
            model = resolvedModelId,
            apiKey = apiKey,
            request = payload,
          )
        }.collect { jsonChunk ->
          val parsed =
            try {
              json.decodeFromString<GeminiGenerateResponse>(jsonChunk)
            } catch (se: SerializationException) {
              throw RetryPolicy.mapThrowable(se)
            }
          val candidate = parsed.candidates.firstOrNull()
          val parts = candidate?.content?.parts.orEmpty()
          val deltaText = parts.mapNotNull { it.text }.joinToString(separator = "")
          if (deltaText.isNotEmpty()) {
            emit(AiStreamEvent.Delta(deltaText))
          }
          parts.mapNotNull { it.functionCall }.forEach { call ->
            collectedCalls += call
          }

          candidate?.groundingMetadata?.groundingChunks.orEmpty().forEach { chunk ->
            val web = chunk.web
            val maps = chunk.maps
            val uri = (web?.uri ?: maps?.uri)?.trim().orEmpty()
            if (uri.isNotBlank() && emittedSourceUrls.add(uri.lowercase())) {
              val title = (web?.title ?: maps?.title)?.trim()?.takeIf { it.isNotBlank() }
              val titleHost =
                title?.lowercase()?.removePrefix("www.")?.takeIf { '.' in it && ' ' !in it }
              val rawHost =
                web?.domain?.trim()?.removePrefix("www.")?.takeIf { it.isNotBlank() }
                  ?: (if (maps != null) "maps.google.com" else null)
                  ?: titleHost
                  ?: runCatching { URI(uri).host?.removePrefix("www.") }.getOrNull().orEmpty()
              val domain =
                if (rawHost.isNotBlank() && rawHost != "vertexaisearch.cloud.google.com") rawHost
                else if (maps != null) "maps.google.com"
                else "google.com"
              val idx = groundedItems.size
              groundedItems +=
                SearchResultItem(
                  id = "stream_grd_$idx",
                  sourceNumber = idx + 1,
                  title = title ?: domain,
                  url = uri,
                  publisher = title ?: domain,
                  snippet = "",
                  retrievedTimestampMs = System.currentTimeMillis(),
                  verificationStatus =
                    if (uri.contains("vertexaisearch.cloud.google.com/grounding-api-redirect")) {
                      SourceVerificationStatus.GROUNDED_REDIRECT
                    } else if (uri.startsWith("https://")) {
                      SourceVerificationStatus.VERIFIED_HTTPS
                    } else {
                      SourceVerificationStatus.UNVERIFIED_FORMAT
                    },
                  sourceDomain = domain,
                  faviconUrl = "https://www.google.com/s2/favicons?domain=$domain&sz=64",
                  relevanceScore = (1.0 - idx * 0.04).coerceAtLeast(0.3),
                )
            }
          }

          parsed.usageMetadata?.let { meta ->
            val usage =
              TokenUsage(
                promptTokens = meta.promptTokenCount,
                completionTokens = meta.candidatesTokenCount,
                totalTokens = meta.totalTokenCount,
              )
            lastUsage = usage
            emit(AiStreamEvent.Usage(usage))
          }
        }

        if (groundedItems.isNotEmpty()) {
          emit(AiStreamEvent.GroundedSources(groundedItems.toList()))
        }

        if (collectedCalls.isEmpty() || phoneFunctionCallingBridge == null) {
          break
        }

        conversationContents +=
          GeminiContent(
            role = "model",
            parts = collectedCalls.map { GeminiPart(functionCall = it) },
          )

        val responseParts =
          collectedCalls.map { call ->
            val toolResult = phoneFunctionCallingBridge.executeFunctionCall(call.name, call.args)
            if (toolResult != null) {
              emit(AiStreamEvent.PhoneActionRequested(toolResult.pendingAction))
              GeminiPart(
                functionResponse =
                  GeminiFunctionResponseDto(
                    name = call.name,
                    response = toolResult.responseJson,
                  )
              )
            } else {
              GeminiPart(
                functionResponse =
                  GeminiFunctionResponseDto(
                    name = call.name,
                    response = buildJsonObject { put("error", "Unsupported function ${call.name}") },
                  )
              )
            }
          }

        conversationContents += GeminiContent(role = "user", parts = responseParts)
      }

      lastUsage?.let { emit(AiStreamEvent.Usage(it)) }
      emit(AiStreamEvent.Completed)
    } catch (e: CancellationException) {
      throw e
    } catch (e: AiProviderException) {
      throw e
    } catch (e: Throwable) {
      throw RetryPolicy.mapThrowable(e)
    }
  }

  private fun thinkingConfigForModel(modelId: String, highReasoning: Boolean): GeminiThinkingConfig? {
    val clean = modelId.trim().lowercase()
    return when {
      clean.contains("-tts") || clean.contains("live") || clean.contains("2.0-flash") -> null
      clean.contains("3.5-flash-lite") || clean.contains("3.1-flash-lite") || clean.contains("flash-lite") ->
        GeminiThinkingConfig(thinkingBudget = if (highReasoning) 1024 else 0)
      clean.contains("hydrogen") || clean.contains("3.8-flash") || clean.contains("3.6-flash") ->
        GeminiThinkingConfig(thinkingBudget = if (highReasoning) 4096 else 1024)
      else -> null
    }
  }

  companion object {
    private const val MAX_TOOL_ROUNDS = 3
  }
}
