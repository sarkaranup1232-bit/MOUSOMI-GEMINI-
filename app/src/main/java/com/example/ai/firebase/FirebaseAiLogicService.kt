package com.example.ai.firebase

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import android.util.Log
import com.example.ai.provider.AiChatRequest
import com.example.ai.provider.AiStreamEvent
import com.example.core.device.PhoneFunctionCallingBridge
import com.example.core.network.AiProviderException
import com.example.core.security.SecurityValidator
import com.example.domain.model.SearchResponse
import com.example.domain.model.SearchResultItem
import com.example.domain.model.SourceVerificationStatus
import com.example.domain.model.TokenUsage
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.FunctionCallPart
import com.google.firebase.ai.type.FunctionResponsePart
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.Tool
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import dagger.hilt.android.qualifiers.ApplicationContext
import java.net.URI
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

@Singleton
class FirebaseAiLogicService @Inject constructor(
  @ApplicationContext private val context: Context,
  private val securityValidator: SecurityValidator,
  private val phoneFunctionCallingBridge: PhoneFunctionCallingBridge? = null,
) {

  data class GeneratedBitmapResult(
    val bitmap: Bitmap,
    val captionText: String,
    val modelUsed: String,
  )

  fun isAvailable(): Boolean =
    runCatching { FirebaseApp.getApps(context).isNotEmpty() }.getOrDefault(false)

  fun resolveTextModel(requestedId: String): String {
    val clean = requestedId.trim().lowercase()
    return when {
      clean.contains("argon") -> "gemini-4-argon"
      clean.contains("carbon") -> "gemini-4-carbon"
      clean.contains("neon") -> "gemini-4-neon"
      clean.contains("hydrogen") -> "gemini-4-hydrogen"
      clean.contains("pro") && !clean.contains("1.5") && !clean.contains("2.0") && !clean.contains("2.5") ->
        "gemini-4-argon"
      clean == "gemini-3.1-flash-lite" -> "gemini-3.1-flash-lite"
      clean.contains("lite") && clean.contains("3.") -> "gemini-3.5-flash-lite"
      clean.startsWith("gemini-3.") || clean.startsWith("gemini-4-") -> requestedId.trim()
      // Map legacy/deprecated IDs (1.5, 2.0, 2.5) and virtual slots cleanly to supported default
      else -> DEFAULT_TEXT_MODEL
    }
  }

  fun resolveImageModel(requestedId: String): String {
    val clean = requestedId.trim().lowercase()
    return when {
      clean == "gemini-3-pro-image" -> "gemini-3-pro-image"
      clean == "gemini-3.1-flash-lite-image" -> "gemini-3.1-flash-lite-image"
      clean == "gemini-nano-banana-2.1" -> "gemini-nano-banana-2.1"
      else -> DEFAULT_IMAGE_MODEL
    }
  }

  fun recommendedThinkingLevel(modelName: String, highReasoning: Boolean = false): ThinkingLevel? {
    val clean = modelName.trim().lowercase()
    return when {
      clean.contains("nano-banana") || clean.endsWith("-image") -> null
      clean.contains("3.5-flash-lite") || clean.contains("3.1-flash-lite") -> ThinkingLevel.MINIMAL
      clean.contains("argon") ||
        clean.contains("hydrogen") ||
        clean.contains("3.8-flash") ||
        clean.contains("3.6-flash") ||
        clean.contains("carbon") ||
        clean.contains("neon") ->
        if (highReasoning) ThinkingLevel.MEDIUM else ThinkingLevel.LOW
      else -> ThinkingLevel.LOW
    }
  }

  private fun isTransientAiFailure(error: Exception): Boolean {
    if (error is RequestTimeoutException || error is QuotaExceededException) {
      return true
    }
    if (error is ServerException) {
      val message = error.message.orEmpty().lowercase()
      if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
        return false
      }
      return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
        TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
    }
    return false
  }

  private fun buildGenerativeModel(
    modelName: String,
    temperature: Float,
    systemInstruction: Content? = null,
    tools: List<Tool> = emptyList(),
    highReasoning: Boolean = false,
    maxOutputTokens: Int? = null,
    responseMimeType: String? = null,
    responseSchema: Schema? = null,
  ): GenerativeModel {
    val level = recommendedThinkingLevel(modelName, highReasoning)
    return Firebase.ai.generativeModel(
      modelName = modelName,
      generationConfig =
        generationConfig {
          this.temperature = temperature
          if (maxOutputTokens != null) {
            this.maxOutputTokens = maxOutputTokens
          }
          if (responseMimeType != null) {
            this.responseMimeType = responseMimeType
          }
          if (responseSchema != null) {
            this.responseSchema = responseSchema
          }
          if (level != null) {
            thinkingConfig = thinkingConfig { thinkingLevel = level }
          }
        },
      tools = tools,
      systemInstruction = systemInstruction,
    )
  }

  fun streamMultimodalChat(request: AiChatRequest): Flow<AiStreamEvent> = flow {
    if (!isAvailable()) {
      throw AiProviderException("Firebase is not initialized yet. Check google-services.json and App Check.")
    }

    val modelName = resolveTextModel(request.model.id)
    val sysContent: Content? =
      request.systemPrompt.takeIf { it.isNotBlank() }?.let { sys ->
        content { text(sys) }
      }
    val toolsList =
      when {
        request.enableGoogleMapsGrounding ->
          buildList {
            add(Tool.googleMaps())
            if (request.enableGoogleSearchGrounding) {
              add(Tool.googleSearch())
            }
          }
        request.enableGoogleSearchGrounding -> listOf(Tool.googleSearch())
        request.enablePhoneTools && phoneFunctionCallingBridge != null ->
          listOf(PhoneFunctionCallingBridge.firebaseTool())
        else -> emptyList()
      }

    val primaryModel by lazy {
      buildGenerativeModel(
        modelName = modelName,
        temperature = request.temperature.toFloat(),
        systemInstruction = sysContent,
        tools = toolsList,
        highReasoning = request.highReasoning,
      )
    }
    val fallbackModel by lazy {
      buildGenerativeModel(
        modelName = DEFAULT_LITE_MODEL,
        temperature = request.temperature.toFloat(),
        systemInstruction = sysContent,
        tools = toolsList,
        highReasoning = false,
      )
    }

    val allTurns = request.turns
    val historyContents =
      allTurns.dropLast(1).map { turn ->
        content(role = if (turn.isUser) "user" else "model") {
          turn.images.forEach { img ->
            decodeBase64Bitmap(img.base64Data)?.let { bmp -> image(bmp) }
          }
          if (turn.text.isNotBlank()) {
            text(turn.text)
          }
        }
      }

    val finalTurn = allTurns.lastOrNull()
    val promptContent =
      content(role = "user") {
        finalTurn?.images?.forEach { img ->
          decodeBase64Bitmap(img.base64Data)?.let { bmp -> image(bmp) }
        }
        val promptText = finalTurn?.text.orEmpty().ifBlank { "Analyze the attached content." }
        text(promptText)
      }

    var latestUsage: TokenUsage? = null
    var emittedAnyOutput = false

    suspend fun collectChatWithTools(model: GenerativeModel) {
      val chat = model.startChat(history = historyContents)
      var pendingTurnContent: Content = promptContent
      var remainingToolRounds = MAX_TOOL_ROUNDS
      while (remainingToolRounds-- > 0) {
        val pendingFunctionCalls = mutableListOf<FunctionCallPart>()
        chat.sendMessageStream(pendingTurnContent).collect { chunk ->
          val delta = chunk.text.orEmpty()
          if (delta.isNotEmpty()) {
            emittedAnyOutput = true
            emit(AiStreamEvent.Delta(delta))
          }
          val calls = chunk.functionCalls
          if (calls.isNotEmpty()) {
            pendingFunctionCalls.addAll(calls)
          }
          chunk.usageMetadata?.let { meta ->
            val usage =
              TokenUsage(
                promptTokens = meta.promptTokenCount,
                completionTokens = meta.candidatesTokenCount ?: 0,
                totalTokens = meta.totalTokenCount,
              )
            latestUsage = usage
            emit(AiStreamEvent.Usage(usage))
          }
        }

        if (pendingFunctionCalls.isEmpty() || phoneFunctionCallingBridge == null) {
          break
        }

        val responseParts = mutableListOf<FunctionResponsePart>()
        for (call in pendingFunctionCalls) {
          val toolResult = phoneFunctionCallingBridge.executeFunctionCall(call.name, call.args)
          if (toolResult != null) {
            emittedAnyOutput = true
            emit(AiStreamEvent.PhoneActionRequested(toolResult.pendingAction))
            responseParts += FunctionResponsePart(call.name, toolResult.responseJson, call.id)
          } else {
            responseParts +=
              FunctionResponsePart(
                name = call.name,
                response = buildJsonObject { put("error", "Unsupported function ${call.name}") },
                id = call.id,
              )
          }
        }
        pendingTurnContent =
          content(role = "user") {
            responseParts.forEach { part(it) }
          }
      }
    }

    try {
      val canFallback = modelName != DEFAULT_LITE_MODEL
      if (!canFallback) {
        withTimeout(FALLBACK_TIMEOUT_MS) { collectChatWithTools(primaryModel) }
      } else {
        try {
          withTimeout(PRIMARY_TIMEOUT_MS) { collectChatWithTools(primaryModel) }
        } catch (primaryErr: TimeoutCancellationException) {
          if (emittedAnyOutput) throw primaryErr
          currentCoroutineContext().ensureActive()
          Log.w(TAG, "Primary model $modelName timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back to $DEFAULT_LITE_MODEL", primaryErr)
          withTimeout(FALLBACK_TIMEOUT_MS) { collectChatWithTools(fallbackModel) }
        } catch (primaryErr: CancellationException) {
          throw primaryErr
        } catch (primaryErr: Exception) {
          if (emittedAnyOutput || !isTransientAiFailure(primaryErr)) throw primaryErr
          currentCoroutineContext().ensureActive()
          Log.w(TAG, "Primary model $modelName hit transient failure; falling back to $DEFAULT_LITE_MODEL", primaryErr)
          withTimeout(FALLBACK_TIMEOUT_MS) { collectChatWithTools(fallbackModel) }
        }
      }
      latestUsage?.let { emit(AiStreamEvent.Usage(it)) }
      emit(AiStreamEvent.Completed)
    } catch (e: TimeoutCancellationException) {
      Log.e(TAG, "Firebase AI chat timed out", e)
      throw AiProviderException("Firebase AI Logic request timed out. Please retry.", cause = e)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Log.e(TAG, "Firebase AI chat failed", e)
      throw AiProviderException(formatFirebaseAiError(e), cause = e)
    }
  }

  suspend fun searchGrounded(query: String, isMapsQuery: Boolean = false): Result<SearchResponse> {
    if (!isAvailable()) {
      return Result.failure(IllegalStateException("Firebase is not initialized."))
    }
    return try {
      val searchModel by lazy {
        buildGenerativeModel(
          modelName = DEFAULT_TEXT_MODEL,
          temperature = 0.2f,
          tools = listOf(Tool.googleSearch()),
        )
      }
      val todayIso = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
      val lowerQ = query.lowercase(Locale.US)
      val wantsVideo =
        "youtube" in lowerQ || "video" in lowerQ || "ভিডিও" in query || "ইউটিউব" in query
      val wantsNews =
        "news" in lowerQ || "latest" in lowerQ || "breaking" in lowerQ || "today" in lowerQ ||
          "খবর" in query || "নিউজ" in query || "সর্বশেষ" in query || "আজকের" in query
      val prompt =
        when {
          isMapsQuery ->
            "Today's date is $todayIso. Find real verified places, addresses, hours, and Google Maps links for: \"$query\". Include citations."
          wantsVideo ->
            "Today's date is $todayIso. Use Google Search to find real, verified YouTube videos and official channels/links matching: \"$query\". Cite real web and YouTube URLs only."
          wantsNews ->
            "Today's date is $todayIso. Use Google Search to find the latest verified news articles, recent developments, and publication dates for: \"$query\". Cite real web sources only."
          else ->
            "Today's date is $todayIso. Use Google Search to find up-to-date, verified information about: \"$query\". Cite real web sources."
        }

      val response = withTimeout(50_000L) { searchModel.generateContent(prompt) }
      val candidate = response.candidates.firstOrNull()
      val grounding = candidate?.groundingMetadata
      val chunks = grounding?.groundingChunks.orEmpty()
      val supports = grounding?.groundingSupports.orEmpty()
      val now = System.currentTimeMillis()
      val responseSummary = response.text.orEmpty().take(280)

      val results =
        chunks.mapIndexedNotNull { idx, chunk ->
          val web = chunk.web
          val maps = chunk.maps
          val uri = (web?.uri ?: maps?.uri)?.trim().orEmpty()
          if (uri.isBlank()) return@mapIndexedNotNull null
          val title = (web?.title ?: maps?.title)?.ifBlank { null } ?: if (maps != null) "Google Maps Place" else "Web Source"
          val domain = resolveSourceDomain(rawDomain = web?.domain, uri = uri, title = title, fallback = if (maps != null) "maps.google.com" else "google.com")
          val matchingSnippets =
            supports
              .filter { idx in it.groundingChunkIndices }
              .mapNotNull { it.segment?.text?.trim() }
              .distinct()
          val snippetText = matchingSnippets.firstOrNull() ?: responseSummary
          SearchResultItem(
            id = "fai_grd_$idx",
            sourceNumber = idx + 1,
            title = title,
            url = uri,
            publisher = title,
            snippet = snippetText,
            publishedTimestamp = null as String?,
            retrievedTimestampMs = now,
            verificationStatus =
              if (uri.contains("vertexaisearch.cloud.google.com/grounding-api-redirect")) {
                SourceVerificationStatus.GROUNDED_REDIRECT
              } else if (securityValidator.validateHttpsResourceUrl(uri)) {
                SourceVerificationStatus.VERIFIED_HTTPS
              } else {
                SourceVerificationStatus.UNVERIFIED_FORMAT
              },
            sourceDomain = domain,
            faviconUrl = if (maps != null) "https://www.google.com/s2/favicons?domain=maps.google.com&sz=64" else buildFaviconUrl(domain),
            relevanceScore = (1.0 - idx * 0.04).coerceAtLeast(0.3),
            usedInAnswer = false,
            pageExcerpt = null as String?,
            thumbnailUrl = null as String?,
          )
        }

      if (results.isEmpty()) {
        Result.failure(
          IllegalStateException(
            "Google Search Grounding via Firebase AI Logic returned no web citations for \"$query\"."
          )
        )
      } else {
        Result.success(
          SearchResponse(
            query = query,
            results = results,
            page = 1,
            hasMorePages = false,
            providerUsed = if (isMapsQuery) "Firebase AI Logic Search (Maps)" else "Firebase AI Logic Google Search",
            retrievedAtMs = now,
          )
        )
      }
    } catch (e: TimeoutCancellationException) {
      Log.e(TAG, "Firebase AI grounded search timed out", e)
      Result.failure(IllegalStateException("Search timed out after 50 seconds."))
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Log.e(TAG, "Firebase AI grounded search failed", e)
      Result.failure(IllegalStateException(formatFirebaseAiError(e), e))
    }
  }

  suspend fun generateOrEditImage(
    prompt: String,
    modelId: String,
    sourceBitmap: Bitmap? = null,
    maskBitmap: Bitmap? = null,
  ): Result<GeneratedBitmapResult> {
    if (!isAvailable()) {
      return Result.failure(IllegalStateException("Firebase is not initialized."))
    }
    val resolvedModel = resolveImageModel(modelId)
    return try {
      val imageModel by lazy {
        Firebase.ai.generativeModel(
          modelName = resolvedModel,
          generationConfig =
            generationConfig {
              responseModalities = listOf(ResponseModality.IMAGE)
            },
        )
      }
      val response =
        withTimeout(60_000L) {
          if (sourceBitmap != null || maskBitmap != null) {
            imageModel.generateContent(
              content {
                sourceBitmap?.let { image(it) }
                maskBitmap?.let {
                  text("Reference annotated focus region:")
                  image(it)
                }
                text(prompt)
              }
            )
          } else {
            imageModel.generateContent(prompt)
          }
        }

      val parts = response.candidates.firstOrNull()?.content?.parts.orEmpty()
      val imagePart = parts.filterIsInstance<ImagePart>().firstOrNull()
      val bitmap = imagePart?.image
      val caption = response.text.orEmpty().trim()
      if (bitmap == null) {
        Result.failure(
          IllegalStateException(
            caption.ifBlank {
              "No image was returned by $resolvedModel. Ensure Firebase Blaze billing is active for Nano Banana image generation."
            }
          )
        )
      } else {
        Result.success(
          GeneratedBitmapResult(
            bitmap = bitmap,
            captionText = caption,
            modelUsed = resolvedModel,
          )
        )
      }
    } catch (e: TimeoutCancellationException) {
      Log.e(TAG, "Firebase AI image generation timed out", e)
      Result.failure(IllegalStateException("Image generation timed out after 60 seconds."))
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Log.e(TAG, "Firebase AI image generation failed", e)
      Result.failure(IllegalStateException(formatFirebaseAiError(e), e))
    }
  }

  suspend fun analyzeAudioStructured(
    bytes: ByteArray,
    mimeType: String,
    prompt: String,
    preferredLanguageLabel: String,
    modelId: String = DEFAULT_TEXT_MODEL,
  ): Result<String> {
    if (!isAvailable()) {
      return Result.failure(IllegalStateException("Firebase is not initialized."))
    }
    val primaryModelName = resolveTextModel(modelId).let { if (it == DEFAULT_LITE_MODEL) DEFAULT_TEXT_MODEL else it }
    val audioSchema =
      Schema.obj(
        properties =
          mapOf(
            "detectedLanguage" to Schema.string("Detected spoken language in the audio."),
            "summary" to Schema.string("Concise summary in $preferredLanguageLabel."),
            "transcript" to Schema.string("Accurate verbatim transcript of the spoken audio."),
            "segments" to
              Schema.array(
                items =
                  Schema.obj(
                    properties =
                      mapOf(
                        "startTimeFormatted" to Schema.string("MM:SS start timestamp"),
                        "endTimeFormatted" to Schema.string("MM:SS end timestamp"),
                        "text" to Schema.string("Spoken segment transcript"),
                      )
                  ),
                description = "Timestamped transcript segments",
              ),
            "keyPoints" to Schema.array(Schema.string(), description = "Key takeaways"),
            "translatedText" to
              Schema.string(
                description = "Full translation in the requested target language if translation was requested.",
                nullable = true,
              ),
          ),
        optionalProperties = listOf("translatedText", "segments", "keyPoints"),
      )

    val primaryAudioModel by lazy {
      buildGenerativeModel(
        modelName = primaryModelName,
        temperature = 0.2f,
        maxOutputTokens = 4096,
        responseMimeType = "application/json",
        responseSchema = audioSchema,
      )
    }
    val fallbackAudioModel by lazy {
      buildGenerativeModel(
        modelName = DEFAULT_LITE_MODEL,
        temperature = 0.2f,
        maxOutputTokens = 4096,
        responseMimeType = "application/json",
        responseSchema = audioSchema,
      )
    }

    val payload =
      content {
        inlineData(bytes, mimeType)
        text(prompt)
      }

    return try {
      val jsonText =
        runSplitTimeoutStreamCollect(primaryAudioModel, fallbackAudioModel) { model ->
          val buffer = StringBuilder()
          model.generateContentStream(payload).collect { chunk ->
            buffer.append(chunk.text.orEmpty())
          }
          buffer.toString().trim()
        }
      if (jsonText.isBlank()) {
        Result.failure(IllegalStateException("Model returned an empty audio transcription."))
      } else {
        Result.success(jsonText)
      }
    } catch (e: TimeoutCancellationException) {
      Log.e(TAG, "Firebase AI audio analysis timed out", e)
      Result.failure(IllegalStateException("Audio transcription timed out. Please retry with a shorter clip."))
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Log.e(TAG, "Firebase AI audio analysis failed", e)
      Result.failure(IllegalStateException(formatFirebaseAiError(e), e))
    }
  }

  suspend fun analyzeAudioBytes(
    bytes: ByteArray,
    mimeType: String,
    prompt: String,
  ): Result<String> {
    if (!isAvailable()) {
      return Result.failure(IllegalStateException("Firebase is not initialized."))
    }
    val primaryAudioModel by lazy {
      buildGenerativeModel(
        modelName = DEFAULT_TEXT_MODEL,
        temperature = 0.2f,
      )
    }
    val fallbackAudioModel by lazy {
      buildGenerativeModel(
        modelName = DEFAULT_LITE_MODEL,
        temperature = 0.2f,
      )
    }
    val payload =
      content {
        inlineData(bytes, mimeType)
        text(prompt)
      }
    return try {
      val text =
        runSplitTimeoutStreamCollect(primaryAudioModel, fallbackAudioModel) { model ->
          val buffer = StringBuilder()
          model.generateContentStream(payload).collect { chunk ->
            buffer.append(chunk.text.orEmpty())
          }
          buffer.toString().trim()
        }
      if (text.isBlank()) {
        Result.failure(IllegalStateException("Model returned an empty audio transcription."))
      } else {
        Result.success(text)
      }
    } catch (e: TimeoutCancellationException) {
      Log.e(TAG, "Firebase AI audio analysis timed out", e)
      Result.failure(IllegalStateException("Audio transcription timed out. Please retry."))
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Log.e(TAG, "Firebase AI audio analysis failed", e)
      Result.failure(IllegalStateException(formatFirebaseAiError(e), e))
    }
  }

  suspend fun generateMultimodalContent(
    prompt: String,
    bitmaps: List<Bitmap>,
    temperature: Float = 0.25f,
    systemInstructionText: String? = null,
    modelId: String = DEFAULT_TEXT_MODEL,
  ): Result<String> {
    if (!isAvailable()) {
      return Result.failure(IllegalStateException("Firebase is not initialized."))
    }
    val resolvedPrimary = resolveTextModel(modelId)
    val sysContent =
      systemInstructionText?.takeIf { it.isNotBlank() }?.let { sys -> content { text(sys) } }
    val primaryVisionModel by lazy {
      buildGenerativeModel(
        modelName = resolvedPrimary,
        temperature = temperature,
        systemInstruction = sysContent,
      )
    }
    val fallbackVisionModel by lazy {
      buildGenerativeModel(
        modelName = DEFAULT_LITE_MODEL,
        temperature = temperature,
        systemInstruction = sysContent,
      )
    }
    val payload =
      content(role = "user") {
        bitmaps.forEach { bmp -> image(bmp) }
        text(prompt)
      }
    return try {
      val text =
        if (resolvedPrimary == DEFAULT_LITE_MODEL) {
          withTimeout(FALLBACK_TIMEOUT_MS) {
            val buffer = StringBuilder()
            primaryVisionModel.generateContentStream(payload).collect { chunk ->
              buffer.append(chunk.text.orEmpty())
            }
            buffer.toString().trim()
          }
        } else {
          runSplitTimeoutStreamCollect(primaryVisionModel, fallbackVisionModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(payload).collect { chunk ->
              buffer.append(chunk.text.orEmpty())
            }
            buffer.toString().trim()
          }
        }
      if (text.isBlank()) {
        Result.failure(IllegalStateException("Vision model returned an empty response."))
      } else {
        Result.success(text)
      }
    } catch (e: TimeoutCancellationException) {
      Log.e(TAG, "Firebase AI multimodal vision timed out", e)
      Result.failure(IllegalStateException("Visual analysis timed out. Please retry."))
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Log.e(TAG, "Firebase AI multimodal vision failed", e)
      Result.failure(IllegalStateException(formatFirebaseAiError(e), e))
    }
  }

  private suspend fun <T> runSplitTimeoutStreamCollect(
    primary: GenerativeModel,
    fallback: GenerativeModel,
    block: suspend (GenerativeModel) -> T,
  ): T {
    try {
      return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
    } catch (e: TimeoutCancellationException) {
      currentCoroutineContext().ensureActive()
      Log.w(TAG, "Primary Firebase AI attempt timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      if (!isTransientAiFailure(e)) {
        throw e
      }
      currentCoroutineContext().ensureActive()
      Log.w(TAG, "Primary Firebase AI attempt hit transient failure; falling back", e)
    }
    return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
  }

  private fun decodeBase64Bitmap(base64Data: String): Bitmap? {
    if (base64Data.isBlank()) return null
    return runCatching {
      val decoded = Base64.decode(base64Data, Base64.DEFAULT)
      BitmapFactory.decodeByteArray(decoded, 0, decoded.size)
    }.getOrNull()
  }

  private fun resolveSourceDomain(
    rawDomain: String?,
    uri: String,
    title: String?,
    fallback: String = "google.com",
  ): String {
    val cleanRaw = rawDomain?.trim()?.removePrefix("www.")?.takeIf { it.isNotBlank() }
    if (cleanRaw != null) return cleanRaw

    val titleHost =
      title
        ?.trim()
        ?.lowercase()
        ?.removePrefix("www.")
        ?.takeIf { candidate ->
          '.' in candidate &&
            ' ' !in candidate &&
            !candidate.startsWith('.') &&
            !candidate.endsWith('.')
        }
    if (titleHost != null) return titleHost

    val uriHost =
      runCatching { URI(uri).host?.removePrefix("www.") }.getOrNull().orEmpty()
    return when {
      uriHost.isNotBlank() && uriHost != "vertexaisearch.cloud.google.com" -> uriHost
      else -> fallback
    }
  }

  private fun buildFaviconUrl(domain: String): String {
    val cleanDomain =
      domain.trim().removePrefix("www.").takeIf { '.' in it && ' ' !in it } ?: "google.com"
    return "https://www.google.com/s2/favicons?domain=$cleanDomain&sz=64"
  }

  private fun formatFirebaseAiError(error: Exception): String {
    val msg = error.localizedMessage ?: error.message ?: "Firebase AI Logic request failed."
    return when {
      msg.contains("403") || msg.contains("app check", ignoreCase = true) ->
        "App Check attestation or Firebase AI Logic access denied ($msg)."
      msg.contains("quota", ignoreCase = true) || msg.contains("429") ->
        "Quota or rate limit exceeded ($msg). Check Firebase Blaze plan or try again shortly."
      else -> msg
    }
  }

  companion object {
    private const val TAG = "FirebaseAiLogicService"
    private const val PRIMARY_TIMEOUT_MS = 25_000L
    private const val FALLBACK_TIMEOUT_MS = 35_000L
    private const val MAX_TOOL_ROUNDS = 3
    private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
    private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
    private val TRANSIENT_SERVER_ERROR_PHRASES =
      listOf(
        "unavailable",
        "overloaded",
        "high demand",
        "resource exhausted",
        "resource_exhausted",
        "quota",
        "rate limit",
        "too many requests",
        "deadline exceeded",
      )

    const val DEFAULT_TEXT_MODEL = "gemini-3.8-flash"
    const val DEFAULT_HYDROGEN_MODEL = "gemini-4-hydrogen"
    const val DEFAULT_PRO_MODEL = "gemini-4-argon"
    const val DEFAULT_LITE_MODEL = "gemini-3.5-flash-lite"
    const val DEFAULT_IMAGE_MODEL = "gemini-nano-banana-2.1"
  }
}
