package com.example.ai.provider

import com.example.ai.provider.api.GroqApiService
import com.example.ai.provider.dto.GroqChatRequest
import com.example.ai.provider.dto.GroqMessage
import com.example.ai.provider.dto.GroqStreamChunk
import com.example.ai.provider.dto.GroqToolCall
import com.example.ai.provider.dto.GroqToolCallFunction
import com.example.ai.sse.SseStreamParser
import com.example.core.device.PhoneFunctionCallingBridge
import com.example.core.network.AiProviderException
import com.example.core.network.RetryPolicy
import com.example.data.repository.UsageAndCostTracker
import com.example.domain.model.ProviderType
import com.example.domain.model.TokenUsage
import com.example.domain.model.VerifiedModelCatalog
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

@Singleton
class GroqAiProvider @Inject constructor(
  private val apiService: GroqApiService,
  private val json: Json,
  private val phoneFunctionCallingBridge: PhoneFunctionCallingBridge? = null,
  private val usageTracker: UsageAndCostTracker? = null,
) : AiProvider {

  override val providerType: ProviderType = ProviderType.GROQ

  override fun streamChat(request: AiChatRequest): Flow<AiStreamEvent> = flow {
    val apiKey = request.settings.groqApiKey.trim()
    if (apiKey.isEmpty()) {
      throw AiProviderException("Groq API key is not configured.")
    }
    if (request.turns.any { it.images.isNotEmpty() } && !request.model.capabilities.supportsVision) {
      throw AiProviderException(
        "${request.model.displayName} (${request.model.id}) does not support image attachments."
      )
    }

    val messages = buildList {
      if (request.systemPrompt.isNotBlank()) {
        add(GroqMessage.text(role = "system", content = request.systemPrompt))
      }
      request.turns.forEach { turn ->
        if (turn.isUser && turn.images.isNotEmpty()) {
          val contentArray =
            buildJsonArray {
              if (turn.text.isNotBlank()) {
                add(
                  buildJsonObject {
                    put("type", "text")
                    put("text", turn.text)
                  }
                )
              }
              turn.images.forEach { img ->
                add(
                  buildJsonObject {
                    put("type", "image_url")
                    put(
                      "image_url",
                      buildJsonObject {
                        put("url", "data:${img.mimeType};base64,${img.base64Data}")
                      },
                    )
                  }
                )
              }
            }
          add(GroqMessage(role = "user", content = contentArray))
        } else {
          add(
            GroqMessage.text(
              role = if (turn.isUser) "user" else "assistant",
              content = turn.text,
            )
          )
        }
      }
    }.toMutableList()

    val tools =
      if (request.enablePhoneTools && phoneFunctionCallingBridge != null) {
        PhoneFunctionCallingBridge.groqToolsJson()
      } else {
        null
      }

    val resolvedModelId =
      VerifiedModelCatalog.normalizeGroqModelId(
        raw = request.model.id,
        helper = request.model.selectorSlotId == VerifiedModelCatalog.GROQ_HELPER_GUARD_SLOT_ID,
      )

    try {
      var remainingRounds = MAX_TOOL_ROUNDS
      while (remainingRounds-- > 0) {
        val toolCalls =
          streamWithModelId(
            apiKey = apiKey,
            modelId = resolvedModelId,
            messages = messages.toList(),
            temperature = request.temperature,
            tools = tools,
          ) { event ->
            emit(event)
          }

        if (toolCalls.isEmpty() || phoneFunctionCallingBridge == null) {
          break
        }

        messages += GroqMessage.nullContent(role = "assistant", toolCalls = toolCalls)
        for (call in toolCalls) {
          val fnName = call.function?.name.orEmpty()
          val rawArgs = call.function?.arguments.orEmpty()
          val argsObj =
            runCatching {
              if (rawArgs.isBlank()) JsonObject(emptyMap())
              else json.decodeFromString<JsonObject>(rawArgs)
            }.getOrElse { JsonObject(emptyMap()) }
          val toolResult = phoneFunctionCallingBridge.executeFunctionCall(fnName, argsObj)
          val resultPayload =
            if (toolResult != null) {
              emit(AiStreamEvent.PhoneActionRequested(toolResult.pendingAction))
              toolResult.responseJson.toString()
            } else {
              """{"error":"Unsupported function $fnName"}"""
            }
          messages +=
            GroqMessage.text(
              role = "tool",
              content = resultPayload,
              toolCallId = call.id ?: "call_${call.index}",
              name = fnName.ifBlank { null },
            )
        }
      }
      emit(AiStreamEvent.Completed)
    } catch (e: CancellationException) {
      throw e
    } catch (e: AiProviderException) {
      throw e
    } catch (e: Throwable) {
      throw RetryPolicy.mapThrowable(e)
    }
  }

  private suspend fun streamWithModelId(
    apiKey: String,
    modelId: String,
    messages: List<GroqMessage>,
    temperature: Double,
    tools: List<kotlinx.serialization.json.JsonObject>?,
    onEvent: suspend (AiStreamEvent) -> Unit,
  ): List<GroqToolCall> {
    val payload =
      GroqChatRequest(
        model = modelId,
        messages = messages,
        stream = true,
        temperature = temperature,
        tools = tools,
        toolChoice = if (tools != null) "auto" else null,
      )

    val partialCalls = sortedMapOf<Int, MutableToolCallBuilder>()

    SseStreamParser.parseDataEventsWithMetadata(
      executeCall = {
        apiService.streamChatCompletion(
          authorization = "Bearer $apiKey",
          request = payload,
        )
      },
      onHeaders = { statusCode, headers ->
        usageTracker?.recordRateLimitHeaders(ProviderType.GROQ, headers, statusCode)
      },
    ).collect { jsonChunk ->
      val chunk =
        try {
          json.decodeFromString<GroqStreamChunk>(jsonChunk)
        } catch (se: SerializationException) {
          throw RetryPolicy.mapThrowable(se)
        }
      val choice = chunk.choices.firstOrNull()
      val delta = choice?.delta?.content.orEmpty()
      if (delta.isNotEmpty()) {
        onEvent(AiStreamEvent.Delta(delta))
      }
      choice?.delta?.toolCalls.orEmpty().forEach { tc ->
        val builder = partialCalls.getOrPut(tc.index) { MutableToolCallBuilder(tc.index) }
        if (!tc.id.isNullOrBlank()) builder.id = tc.id
        if (!tc.type.isNullOrBlank()) builder.type = tc.type
        tc.function?.name?.let { if (it.isNotBlank()) builder.name.append(it) }
        tc.function?.arguments?.let { builder.arguments.append(it) }
      }
      chunk.usage?.let { usage ->
        onEvent(
          AiStreamEvent.Usage(
            TokenUsage(
              promptTokens = usage.promptTokens,
              completionTokens = usage.completionTokens,
              totalTokens = usage.totalTokens,
            )
          )
        )
      }
    }

    return partialCalls.values.mapNotNull { builder ->
      val fnName = builder.name.toString().trim()
      if (fnName.isEmpty()) null
      else {
        GroqToolCall(
          index = builder.index,
          id = builder.id ?: "call_${builder.index}",
          type = builder.type ?: "function",
          function =
            GroqToolCallFunction(
              name = fnName,
              arguments = builder.arguments.toString(),
            ),
        )
      }
    }
  }

  private class MutableToolCallBuilder(val index: Int) {
    var id: String? = null
    var type: String? = "function"
    val name = StringBuilder()
    val arguments = StringBuilder()
  }

  companion object {
    private const val MAX_TOOL_ROUNDS = 3
  }
}
