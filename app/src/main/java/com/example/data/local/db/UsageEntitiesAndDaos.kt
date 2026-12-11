package com.example.data.local.db

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Entity(
  tableName = "api_usage_events",
  indices = [Index("timestampMs"), Index("provider"), Index("modelId")],
)
data class ApiUsageEventEntity(
  @PrimaryKey val id: String,
  val timestampMs: Long,
  val provider: String,
  val modelId: String,
  val operationType: String,
  val promptTokens: Int,
  val completionTokens: Int,
  val totalTokens: Int,
  val imageCount: Int,
  val audioSeconds: Double,
  val httpStatusCode: Int?,
  val isError: Boolean,
  val errorMessage: String?,
  val estimatedCostUsd: Double,
  val rateLimitSummary: String?,
)

@Entity(tableName = "provider_rate_limits")
data class ProviderRateLimitEntity(
  @PrimaryKey val provider: String,
  val requestsLimit: Int?,
  val requestsRemaining: Int?,
  val tokensLimit: Int?,
  val tokensRemaining: Int?,
  val resetRequests: String?,
  val resetTokens: String?,
  val retryAfterSeconds: Int?,
  val lastHttpStatus: Int?,
  val lastUpdatedMs: Long,
)

data class ApiUsageAggregateTuple(
  val totalRequests: Int,
  val totalPromptTokens: Int,
  val totalCompletionTokens: Int,
  val totalTokens: Int,
  val totalImages: Int,
  val totalAudioCalls: Int,
  val totalErrors: Int,
  val totalEstimatedCostUsd: Double,
)

@Dao
interface ApiUsageDao {
  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertUsageEvent(entity: ApiUsageEventEntity)

  @Query("SELECT * FROM api_usage_events ORDER BY timestampMs DESC LIMIT :limit")
  fun observeRecentEvents(limit: Int = 50): Flow<List<ApiUsageEventEntity>>

  @Query("SELECT * FROM api_usage_events ORDER BY timestampMs DESC")
  suspend fun getAllEventsSnapshot(): List<ApiUsageEventEntity>

  @Query(
    """
    SELECT
      COUNT(*) AS totalRequests,
      COALESCE(SUM(promptTokens), 0) AS totalPromptTokens,
      COALESCE(SUM(completionTokens), 0) AS totalCompletionTokens,
      COALESCE(SUM(totalTokens), 0) AS totalTokens,
      COALESCE(SUM(imageCount), 0) AS totalImages,
      COALESCE(SUM(CASE WHEN operationType IN ('TTS', 'AUDIO_STT') AND isError = 0 THEN 1 ELSE 0 END), 0) AS totalAudioCalls,
      COALESCE(SUM(CASE WHEN isError = 1 THEN 1 ELSE 0 END), 0) AS totalErrors,
      COALESCE(SUM(estimatedCostUsd), 0.0) AS totalEstimatedCostUsd
    FROM api_usage_events
    """
  )
  fun observeAggregateSummary(): Flow<ApiUsageAggregateTuple>

  @Query("DELETE FROM api_usage_events")
  suspend fun clearUsageEvents()

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertRateLimit(entity: ProviderRateLimitEntity)

  @Query("SELECT * FROM provider_rate_limits ORDER BY provider ASC")
  fun observeRateLimits(): Flow<List<ProviderRateLimitEntity>>

  @Query("SELECT * FROM provider_rate_limits WHERE provider = :provider LIMIT 1")
  suspend fun getRateLimit(provider: String): ProviderRateLimitEntity?

  @Query("DELETE FROM provider_rate_limits")
  suspend fun clearRateLimits()
}
