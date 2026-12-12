package com.example.domain.memory

import com.example.ai.provider.api.GeminiEmbeddingApiService
import com.example.ai.provider.dto.GeminiContent
import com.example.ai.provider.dto.GeminiEmbedContentRequest
import com.example.ai.provider.dto.GeminiPart
import com.example.domain.model.MemoryCategory
import com.example.domain.model.MemoryRecord
import com.example.domain.repository.SettingsRepository
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.sqrt
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Model-agnostic Memory Retrieval Engine backed persistently by [PersonalMemoryRepository].
 * Uses `gemini-embedding-2` semantic cosine similarity when a Gemini API key is configured,
 * falling back seamlessly to fast local lexical ranking when offline or unconfigured.
 */
@Singleton
class MemoryRetrievalEngine @Inject constructor(
  private val repository: PersonalMemoryRepository,
  private val embeddingApi: GeminiEmbeddingApiService? = null,
  private val settingsRepository: SettingsRepository? = null,
) {
  private val embeddingCache = ConcurrentHashMap<String, List<Float>>()

  suspend fun retrieveForPrompt(query: String, limit: Int = 6): List<MemoryRecord> {
    val active = repository.getActiveSnapshot()
    if (active.isEmpty()) return emptyList()
    val lower = query.lowercase()
    val pinned = mutableListOf<MemoryRecord>()

    // Always include active language and conversation style preferences when available
    pinned += active.filter {
      it.category == MemoryCategory.LANGUAGE_PREFERENCE ||
        it.category == MemoryCategory.CONVERSATION_PREFERENCE
    }.take(2)

    // Boost music memories when the query relates to music/songs/singers/artists
    if (listOf("song", "music", "singer", "artist", "track", "playlist", "listen", "play").any { it in lower }) {
      pinned += active.filter {
        it.category == MemoryCategory.FAVORITE_SONG ||
          it.category == MemoryCategory.FAVORITE_ARTIST ||
          it.category == MemoryCategory.FAVORITE_MUSIC_GENRE ||
          it.category == MemoryCategory.FAVORITE_APP
      }.take(4)
    }

    // Direct preference / identity questions
    if (listOf("favorite", "favourite", "remember", "about me", "my name", "who am i", "hobby", "routine").any { it in lower }) {
      pinned += active.sortedByDescending { it.importance }.take(4)
    }

    val semanticRanked = rankWithEmbeddingsIfAvailable(query = query, memories = active, limit = limit)
    val ranked = semanticRanked ?: LongTermMemoryManager.rankMemoriesForQuery(query = query, memories = active, limit = limit)
    return (pinned + ranked)
      .distinctBy { it.id }
      .take(limit)
  }

  private suspend fun rankWithEmbeddingsIfAvailable(
    query: String,
    memories: List<MemoryRecord>,
    limit: Int,
  ): List<MemoryRecord>? {
    val api = embeddingApi ?: return null
    val apiKey = settingsRepository?.getSettingsSnapshot()?.geminiApiKey?.trim().orEmpty()
    if (apiKey.isBlank() || query.isBlank()) return null

    return withTimeoutOrNull(1800L) {
      val queryVec = fetchEmbedding(api, apiKey, query) ?: return@withTimeoutOrNull null
      val scored =
        memories.take(18).mapNotNull { record ->
          val cacheKey = "${record.id}:${record.content.hashCode()}"
          val memVec =
            embeddingCache[cacheKey]
              ?: fetchEmbedding(api, apiKey, "${record.category.label}: ${record.content}")
                ?.also { embeddingCache[cacheKey] = it }
              ?: return@mapNotNull null
          record to cosineSimilarity(queryVec, memVec)
        }
      if (scored.isEmpty()) null
      else scored.sortedByDescending { it.second }.take(limit).map { it.first }
    }
  }

  private suspend fun fetchEmbedding(
    api: GeminiEmbeddingApiService,
    apiKey: String,
    text: String,
  ): List<Float>? =
    runCatching {
      val resp =
        api.embedContent(
          model = EMBEDDING_MODEL_ID,
          apiKey = apiKey,
          request =
            GeminiEmbedContentRequest(
              model = "models/$EMBEDDING_MODEL_ID",
              content = GeminiContent(parts = listOf(GeminiPart(text = text.take(1024)))),
            ),
        )
      if (resp.isSuccessful) resp.body()?.embedding?.values?.takeIf { it.isNotEmpty() } else null
    }.getOrNull()

  suspend fun getFavoritesByCategory(category: MemoryCategory): List<MemoryRecord> =
    repository.getByCategory(category)

  companion object {
    const val EMBEDDING_MODEL_ID = "gemini-embedding-2"

    fun cosineSimilarity(a: List<Float>, b: List<Float>): Double {
      if (a.isEmpty() || b.isEmpty() || a.size != b.size) return 0.0
      var dot = 0.0
      var normA = 0.0
      var normB = 0.0
      for (i in a.indices) {
        val av = a[i].toDouble()
        val bv = b[i].toDouble()
        dot += av * bv
        normA += av * av
        normB += bv * bv
      }
      val denom = sqrt(normA) * sqrt(normB)
      return if (denom > 0.0) dot / denom else 0.0
    }
  }
}
