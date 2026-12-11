package com.example.data.repository

import com.example.data.local.db.ApiUsageDao
import com.example.data.local.db.ApiUsageEventEntity
import com.example.data.local.db.ProviderRateLimitEntity
import com.example.domain.model.ImageQualityPreset
import com.example.domain.model.ProviderType
import com.example.domain.model.VerifiedModelCatalog
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import okhttp3.Headers

data class ProviderRateLimitSnapshot(
  val provider: ProviderType,
  val requestsLimit: Int? = null,
  val requestsRemaining: Int? = null,
  val tokensLimit: Int? = null,
  val tokensRemaining: Int? = null,
  val resetRequests: String? = null,
  val resetTokens: String? = null,
  val retryAfterSeconds: Int? = null,
  val lastHttpStatus: Int? = null,
  val lastUpdatedMs: Long = 0L,
) {
  fun toDisplaySummary(): String? {
    val parts = buildList {
      if (requestsRemaining != null && requestsLimit != null) {
        add("Req $requestsRemaining/$requestsLimit")
      } else if (requestsRemaining != null) {
        add("Req rem $requestsRemaining")
      }
      if (tokensRemaining != null && tokensLimit != null) {
        add("Tok $tokensRemaining/$tokensLimit")
      }
      if (retryAfterSeconds != null) {
        add("Retry-After ${retryAfterSeconds}s")
      } else if (!resetRequests.isNullOrBlank()) {
        add("Reset $resetRequests")
      }
    }
    return parts.takeIf { it.isNotEmpty() }?.joinToString(" · ")
  }
}

data class ApiUsageEventSummary(
  val id: String,
  val timestampMs: Long,
  val provider: ProviderType,
  val modelId: String,
  val operationType: String,
  val totalTokens: Int,
  val imageCount: Int,
  val isError: Boolean,
  val httpStatusCode: Int?,
  val errorMessage: String?,
  val estimatedCostUsd: Double,
)

data class UsageDashboardSummary(
  val totalRequests: Int = 0,
  val totalPromptTokens: Int = 0,
  val totalCompletionTokens: Int = 0,
  val totalTokens: Int = 0,
  val totalImagesGenerated: Int = 0,
  val totalAudioCalls: Int = 0,
  val totalErrors: Int = 0,
  val estimatedTotalCostUsd: Double = 0.0,
  val providerRateLimits: Map<ProviderType, ProviderRateLimitSnapshot> = emptyMap(),
  val quotaApproachingWarning: String? = null,
  val recentEvents: List<ApiUsageEventSummary> = emptyList(),
)

/**
 * Tracks real API calls, token usage, image generations, TTS/STT calls, errors, HTTP statuses,
 * and live rate-limit response headers (never fabricating quota data when headers are absent).
 */
@Singleton
class UsageAndCostTracker @Inject constructor(
  private val apiUsageDao: ApiUsageDao?,
) {
  constructor() : this(apiUsageDao = null)
  private val inMemoryEvents = MutableStateFlow<List<ApiUsageEventEntity>>(emptyList())
  private val inMemoryRateLimits = MutableStateFlow<Map<ProviderType, ProviderRateLimitSnapshot>>(emptyMap())

  suspend fun recordSuccess(
    provider: ProviderType,
    modelId: String,
    operationType: String,
    promptTokens: Int = 0,
    completionTokens: Int = 0,
    totalTokens: Int = promptTokens + completionTokens,
    imageCount: Int = 0,
    audioSeconds: Double = 0.0,
    httpStatusCode: Int = 200,
    qualityPreset: ImageQualityPreset = ImageQualityPreset.STANDARD,
    rateLimitSummary: String? = null,
  ) {
    val cleanTotal = if (totalTokens > 0) totalTokens else (promptTokens + completionTokens)
    val cost = estimateCostUsd(provider, modelId, promptTokens, completionTokens, imageCount, qualityPreset)
    val entity =
      ApiUsageEventEntity(
        id = "usg_${UUID.randomUUID()}",
        timestampMs = System.currentTimeMillis(),
        provider = provider.name,
        modelId = modelId,
        operationType = operationType,
        promptTokens = promptTokens.coerceAtLeast(0),
        completionTokens = completionTokens.coerceAtLeast(0),
        totalTokens = cleanTotal.coerceAtLeast(0),
        imageCount = imageCount.coerceAtLeast(0),
        audioSeconds = audioSeconds.coerceAtLeast(0.0),
        httpStatusCode = httpStatusCode,
        isError = false,
        errorMessage = null,
        estimatedCostUsd = cost,
        rateLimitSummary = rateLimitSummary,
      )
    persistEventSafe(entity)
  }

  suspend fun recordError(
    provider: ProviderType,
    modelId: String,
    operationType: String,
    httpStatusCode: Int?,
    errorMessage: String,
    rateLimitSummary: String? = null,
  ) {
    val entity =
      ApiUsageEventEntity(
        id = "usg_${UUID.randomUUID()}",
        timestampMs = System.currentTimeMillis(),
        provider = provider.name,
        modelId = modelId,
        operationType = operationType,
        promptTokens = 0,
        completionTokens = 0,
        totalTokens = 0,
        imageCount = 0,
        audioSeconds = 0.0,
        httpStatusCode = httpStatusCode,
        isError = true,
        errorMessage = errorMessage.take(280),
        estimatedCostUsd = 0.0,
        rateLimitSummary = rateLimitSummary,
      )
    persistEventSafe(entity)
  }

  suspend fun recordRateLimitHeaders(
    provider: ProviderType,
    headers: Headers,
    statusCode: Int,
  ): String? {
    val snapshot = parseRateLimitSnapshot(provider, headers, statusCode) ?: return null
    inMemoryRateLimits.update { current -> current + (provider to snapshot) }
    val dao = apiUsageDao
    if (dao != null) {
      runCatching {
        dao.upsertRateLimit(
          ProviderRateLimitEntity(
            provider = provider.name,
            requestsLimit = snapshot.requestsLimit,
            requestsRemaining = snapshot.requestsRemaining,
            tokensLimit = snapshot.tokensLimit,
            tokensRemaining = snapshot.tokensRemaining,
            resetRequests = snapshot.resetRequests,
            resetTokens = snapshot.resetTokens,
            retryAfterSeconds = snapshot.retryAfterSeconds,
            lastHttpStatus = snapshot.lastHttpStatus,
            lastUpdatedMs = snapshot.lastUpdatedMs,
          )
        )
      }
    }
    return snapshot.toDisplaySummary()
  }

  fun parseRateLimitSummary(headers: Headers): String? =
    parseRateLimitSnapshot(ProviderType.GEMINI, headers, null)?.toDisplaySummary()

  private fun parseRateLimitSnapshot(
    provider: ProviderType,
    headers: Headers,
    statusCode: Int?,
  ): ProviderRateLimitSnapshot? {
    fun headerInt(name: String): Int? = headers[name]?.trim()?.toIntOrNull()
    val reqLimit = headerInt("x-ratelimit-limit-requests") ?: headerInt("X-RateLimit-Limit")
    val reqRemaining = headerInt("x-ratelimit-remaining-requests") ?: headerInt("X-RateLimit-Remaining")
    val tokLimit = headerInt("x-ratelimit-limit-tokens")
    val tokRemaining = headerInt("x-ratelimit-remaining-tokens")
    val resetReq = headers["x-ratelimit-reset-requests"]?.trim()?.takeIf { it.isNotBlank() }
    val resetTok = headers["x-ratelimit-reset-tokens"]?.trim()?.takeIf { it.isNotBlank() }
    val retryAfter = headers["Retry-After"]?.trim()?.toIntOrNull()

    if (reqLimit == null && reqRemaining == null && tokLimit == null && tokRemaining == null && retryAfter == null) {
      return null
    }
    return ProviderRateLimitSnapshot(
      provider = provider,
      requestsLimit = reqLimit,
      requestsRemaining = reqRemaining,
      tokensLimit = tokLimit,
      tokensRemaining = tokRemaining,
      resetRequests = resetReq,
      resetTokens = resetTok,
      retryAfterSeconds = retryAfter,
      lastHttpStatus = statusCode,
      lastUpdatedMs = System.currentTimeMillis(),
    )
  }

  fun estimateCostUsd(
    provider: ProviderType,
    modelId: String,
    promptTokens: Int,
    completionTokens: Int,
    imageCount: Int,
    qualityPreset: ImageQualityPreset = ImageQualityPreset.STANDARD,
  ): Double {
    val cleanId = modelId.trim().lowercase()
    if (imageCount > 0 && VerifiedModelCatalog.isPaidImageModel(cleanId)) {
      val perImage =
        when (qualityPreset) {
          ImageQualityPreset.LITE -> 0.02
          ImageQualityPreset.STANDARD -> 0.04
          ImageQualityPreset.HIGH_QUALITY -> 0.08
        }
      return perImage * imageCount
    }
    if (provider == ProviderType.GROQ || cleanId.startsWith("@cf/") || cleanId == VerifiedModelCatalog.POLLINATIONS_FLUX_ID) {
      return 0.0
    }
    // Nominal published developer estimate for paid/metered billing awareness (0 if zero tokens)
    if (promptTokens <= 0 && completionTokens <= 0) return 0.0
    return (promptTokens / 1_000_000.0) * 0.10 + (completionTokens / 1_000_000.0) * 0.40
  }

  fun observeDashboardSummary(): Flow<UsageDashboardSummary> {
    val dao = apiUsageDao
    if (dao == null) {
      return combine(inMemoryEvents, inMemoryRateLimits) { events, limits ->
        buildSummaryFromEvents(events, limits)
      }
    }
    return combine(
      dao.observeAggregateSummary(),
      dao.observeRecentEvents(20),
      dao.observeRateLimits(),
    ) { agg, recent, limits ->
      val limitMap =
        limits.mapNotNull { entity ->
          val prov = runCatching { ProviderType.valueOf(entity.provider) }.getOrNull() ?: return@mapNotNull null
          prov to ProviderRateLimitSnapshot(
            provider = prov,
            requestsLimit = entity.requestsLimit,
            requestsRemaining = entity.requestsRemaining,
            tokensLimit = entity.tokensLimit,
            tokensRemaining = entity.tokensRemaining,
            resetRequests = entity.resetRequests,
            resetTokens = entity.resetTokens,
            retryAfterSeconds = entity.retryAfterSeconds,
            lastHttpStatus = entity.lastHttpStatus,
            lastUpdatedMs = entity.lastUpdatedMs,
          )
        }.toMap()
      UsageDashboardSummary(
        totalRequests = agg.totalRequests,
        totalPromptTokens = agg.totalPromptTokens,
        totalCompletionTokens = agg.totalCompletionTokens,
        totalTokens = agg.totalTokens,
        totalImagesGenerated = agg.totalImages,
        totalAudioCalls = agg.totalAudioCalls,
        totalErrors = agg.totalErrors,
        estimatedTotalCostUsd = agg.totalEstimatedCostUsd,
        providerRateLimits = limitMap,
        quotaApproachingWarning = detectLowQuotaWarning(limitMap),
        recentEvents = recent.map(::toSummary),
      )
    }
  }

  suspend fun resetAll() {
    inMemoryEvents.value = emptyList()
    inMemoryRateLimits.value = emptyMap()
    runCatching {
      apiUsageDao?.clearUsageEvents()
      apiUsageDao?.clearRateLimits()
    }
  }

  private suspend fun persistEventSafe(entity: ApiUsageEventEntity) {
    inMemoryEvents.update { (listOf(entity) + it).take(100) }
    runCatching { apiUsageDao?.insertUsageEvent(entity) }
  }

  private fun buildSummaryFromEvents(
    events: List<ApiUsageEventEntity>,
    limits: Map<ProviderType, ProviderRateLimitSnapshot>,
  ): UsageDashboardSummary {
    return UsageDashboardSummary(
      totalRequests = events.size,
      totalPromptTokens = events.sumOf { it.promptTokens },
      totalCompletionTokens = events.sumOf { it.completionTokens },
      totalTokens = events.sumOf { it.totalTokens },
      totalImagesGenerated = events.sumOf { it.imageCount },
      totalAudioCalls = events.count { (it.operationType == "TTS" || it.operationType == "AUDIO_STT") && !it.isError },
      totalErrors = events.count { it.isError },
      estimatedTotalCostUsd = events.sumOf { it.estimatedCostUsd },
      providerRateLimits = limits,
      quotaApproachingWarning = detectLowQuotaWarning(limits),
      recentEvents = events.take(20).map(::toSummary),
    )
  }

  private fun toSummary(entity: ApiUsageEventEntity): ApiUsageEventSummary {
    val provider = runCatching { ProviderType.valueOf(entity.provider) }.getOrDefault(ProviderType.GEMINI)
    return ApiUsageEventSummary(
      id = entity.id,
      timestampMs = entity.timestampMs,
      provider = provider,
      modelId = entity.modelId,
      operationType = entity.operationType,
      totalTokens = entity.totalTokens,
      imageCount = entity.imageCount,
      isError = entity.isError,
      httpStatusCode = entity.httpStatusCode,
      errorMessage = entity.errorMessage,
      estimatedCostUsd = entity.estimatedCostUsd,
    )
  }

  private fun detectLowQuotaWarning(limits: Map<ProviderType, ProviderRateLimitSnapshot>): String? {
    limits.values.forEach { snap ->
      if (snap.lastHttpStatus == 429) {
        return "${snap.provider.name} rate limit reached (HTTP 429)." +
          (snap.retryAfterSeconds?.let { " Retry after ${it}s." } ?: "")
      }
      val reqLim = snap.requestsLimit
      val reqRem = snap.requestsRemaining
      if (reqLim != null && reqRem != null && reqLim > 0 && reqRem.toDouble() / reqLim <= 0.15) {
        return "${snap.provider.name} request quota approaching limit ($reqRem/$reqLim remaining)."
      }
      val tokLim = snap.tokensLimit
      val tokRem = snap.tokensRemaining
      if (tokLim != null && tokRem != null && tokLim > 0 && tokRem.toDouble() / tokLim <= 0.15) {
        return "${snap.provider.name} token quota approaching limit ($tokRem/$tokLim remaining)."
      }
    }
    return null
  }
}
