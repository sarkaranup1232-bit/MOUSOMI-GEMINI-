package com.example.ai.provider.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

@Serializable
data class GroqChatRequest(
  val model: String,
  val messages: List<GroqMessage>,
  val stream: Boolean = true,
  val temperature: Double = 0.7,
  @SerialName("stream_options") val streamOptions: GroqStreamOptions? = GroqStreamOptions(),
  val tools: List<JsonObject>? = null,
  @SerialName("tool_choice") val toolChoice: String? = null,
)

@Serializable
data class GroqStreamOptions(
  @SerialName("include_usage") val includeUsage: Boolean = true,
)

@Serializable
data class GroqToolCallFunction(
  val name: String? = null,
  val arguments: String? = null,
)

@Serializable
data class GroqToolCall(
  val index: Int = 0,
  val id: String? = null,
  val type: String? = null,
  val function: GroqToolCallFunction? = null,
)

@Serializable
data class GroqMessage(
  val role: String,
  val content: JsonElement? = null,
  @SerialName("tool_calls") val toolCalls: List<GroqToolCall>? = null,
  @SerialName("tool_call_id") val toolCallId: String? = null,
  val name: String? = null,
) {
  constructor(
    role: String,
    content: String?,
    toolCalls: List<GroqToolCall>? = null,
    toolCallId: String? = null,
    name: String? = null,
  ) : this(
    role = role,
    content = content?.let { JsonPrimitive(it) },
    toolCalls = toolCalls,
    toolCallId = toolCallId,
    name = name,
  )

  companion object {
    fun text(
      role: String,
      content: String?,
      toolCalls: List<GroqToolCall>? = null,
      toolCallId: String? = null,
      name: String? = null,
    ): GroqMessage = GroqMessage(role, content, toolCalls, toolCallId, name)

    fun nullContent(
      role: String,
      toolCalls: List<GroqToolCall>? = null,
    ): GroqMessage = GroqMessage(role = role, content = null as JsonElement?, toolCalls = toolCalls)
  }
}

@Serializable
data class GroqStreamChunk(
  val choices: List<GroqChoice> = emptyList(),
  val usage: GroqUsage? = null,
)

@Serializable
data class GroqChoice(
  val delta: GroqDelta? = null,
  @SerialName("finish_reason") val finishReason: String? = null,
)

@Serializable
data class GroqDelta(
  val content: String? = null,
  @SerialName("tool_calls") val toolCalls: List<GroqToolCall>? = null,
)

@Serializable
data class GroqUsage(
  @SerialName("prompt_tokens") val promptTokens: Int = 0,
  @SerialName("completion_tokens") val completionTokens: Int = 0,
  @SerialName("total_tokens") val totalTokens: Int = 0,
)

@Serializable
data class GroqTranscriptionResponse(
  val text: String = "",
  val language: String? = null,
  val duration: Double? = null,
  val segments: List<GroqTranscriptionSegment> = emptyList(),
)

@Serializable
data class GroqTranscriptionSegment(
  val id: Int = 0,
  val start: Double = 0.0,
  val end: Double = 0.0,
  val text: String = "",
)

@Serializable
data class GroqModelsListResponse(
  val data: List<GroqModelInfoDto> = emptyList(),
)

@Serializable
data class GroqModelInfoDto(
  val id: String = "",
  @SerialName("owned_by") val ownedBy: String = "",
  val active: Boolean = true,
)

