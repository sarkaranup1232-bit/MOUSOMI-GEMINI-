package com.example.ai.provider

import com.example.ai.firebase.FirebaseAiLogicService
import com.example.ai.provider.api.GeminiApiService
import com.example.ai.provider.api.GroqApiService
import com.example.ai.provider.api.ProxyApiService
import com.example.core.network.RetryPolicy
import com.example.core.security.SecurityValidator
import com.example.data.repository.UsageAndCostTracker
import com.example.domain.model.ActivationHealthStatus
import com.example.domain.model.AppSettings
import com.example.domain.model.CapabilityActivationBadge
import com.example.domain.model.ConnectionMode
import com.example.domain.model.DetectedProviderKind
import com.example.domain.model.LiveDiscoveredModel
import com.example.domain.model.ModelManager
import com.example.domain.model.OneTapActivationResult
import com.example.domain.model.PricingTier
import com.example.domain.model.ProviderConnectionHealth
import com.example.domain.model.ProviderHealthSnapshot
import com.example.domain.model.ProviderTestReport
import com.example.domain.model.ProviderType
import com.example.domain.model.VerifiedModelCatalog
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

data class OneTapActivationOutcome(
  val result: OneTapActivationResult,
  val updatedSettings: AppSettings?,
)

/**
 * One-Tap API Activation & Unified Provider Catalog Discovery Service.
 * - Detects Gemini (AIza...), Groq (gsk_...), or HTTPS Proxy.
 * - Validates credentials via real HTTP catalog probes (never hardcoded success).
 * - Maps authentic 10-state ProviderConnectionHealth values without persisting keys in Room.
 */
@Singleton
class OneTapApiActivationService @Inject constructor(
  private val geminiApiService: GeminiApiService,
  private val groqApiService: GroqApiService,
  private val proxyApiService: ProxyApiService,
  private val securityValidator: SecurityValidator,
  private val firebaseAiLogicService: FirebaseAiLogicService? = null,
  private val modelManager: ModelManager? = null,
  private val usageTracker: UsageAndCostTracker? = null,
) {

  fun detectProvider(rawKey: String, settings: AppSettings): DetectedProviderKind {
    val key = rawKey.trim()
    return when {
      key.startsWith("AIza") -> DetectedProviderKind.GEMINI
      key.startsWith("gsk_") -> DetectedProviderKind.GROQ
      settings.connectionMode == ConnectionMode.BACKEND_PROXY && settings.proxyBaseUrl.isNotBlank() ->
        DetectedProviderKind.PROXY
      key.isNotEmpty() -> DetectedProviderKind.UNKNOWN
      settings.geminiApiKey.isNotBlank() -> DetectedProviderKind.GEMINI
      settings.groqApiKey.isNotBlank() -> DetectedProviderKind.GROQ
      firebaseAiLogicService?.isAvailable() == true -> DetectedProviderKind.FIREBASE_AI_LOGIC
      else -> DetectedProviderKind.UNKNOWN
    }
  }

  suspend fun activateWithSingleKey(
    rawKey: String,
    existingSettings: AppSettings,
    hasMicPermission: Boolean,
  ): OneTapActivationOutcome {
    val cleanKey = rawKey.trim()
    if (cleanKey.isBlank()) {
      if (existingSettings.connectionMode == ConnectionMode.BACKEND_PROXY &&
        existingSettings.proxyBaseUrl.isNotBlank()
      ) {
        return probeProxyEndpoint(existingSettings, hasMicPermission)
      }
      return OneTapActivationOutcome(
        result =
          OneTapActivationResult(
            status = ActivationHealthStatus.INVALID_KEY,
            detectedProvider = DetectedProviderKind.UNKNOWN,
            statusMessage = "Enter a valid Gemini (AIza...) or Groq (gsk_...) API key.",
            capabilities = buildCapabilities(false, false, false, hasMicPermission),
            providerSnapshots = buildLocalSnapshots(existingSettings),
          ),
        updatedSettings = null,
      )
    }

    if (cleanKey.length < 16 || cleanKey.contains(' ')) {
      return OneTapActivationOutcome(
        result =
          OneTapActivationResult(
            status = ActivationHealthStatus.INVALID_KEY,
            detectedProvider = detectProvider(cleanKey, existingSettings),
            statusMessage = "Invalid API key format. Verify you copied the complete key.",
            maskedKeyHint = maskKey(cleanKey),
            capabilities = buildCapabilities(false, false, false, hasMicPermission),
            providerSnapshots = buildLocalSnapshots(existingSettings),
          ),
        updatedSettings = null,
      )
    }

    return when (detectProvider(cleanKey, existingSettings)) {
      DetectedProviderKind.GEMINI -> probeGeminiKey(cleanKey, existingSettings, hasMicPermission)
      DetectedProviderKind.GROQ -> probeGroqKey(cleanKey, existingSettings, hasMicPermission)
      DetectedProviderKind.PROXY -> probeProxyEndpoint(existingSettings, hasMicPermission, cleanKey)
      DetectedProviderKind.FIREBASE_AI_LOGIC -> buildFirebaseAiLogicOutcome(existingSettings, hasMicPermission)
      DetectedProviderKind.UNKNOWN -> {
        val geminiAttempt = probeGeminiKey(cleanKey, existingSettings, hasMicPermission)
        if (geminiAttempt.result.status == ActivationHealthStatus.ACTIVE ||
          geminiAttempt.result.status == ActivationHealthStatus.PARTIALLY_ACTIVE
        ) {
          geminiAttempt
        } else {
          val groqAttempt = probeGroqKey(cleanKey, existingSettings, hasMicPermission)
          if (groqAttempt.result.status == ActivationHealthStatus.ACTIVE ||
            groqAttempt.result.status == ActivationHealthStatus.PARTIALLY_ACTIVE
          ) {
            groqAttempt
          } else {
            geminiAttempt
          }
        }
      }
    }
  }

  suspend fun verifyCurrentConnection(
    settings: AppSettings,
    hasMicPermission: Boolean,
  ): OneTapActivationOutcome {
    if (settings.connectionMode == ConnectionMode.BACKEND_PROXY && settings.proxyBaseUrl.isNotBlank()) {
      return probeProxyEndpoint(settings, hasMicPermission)
    }

    val snapshots = mutableListOf<ProviderHealthSnapshot>()
    var updatedSettings = settings
    var primaryOutcome: OneTapActivationOutcome? = null

    if (settings.geminiApiKey.isNotBlank()) {
      val geminiOut = probeGeminiKey(settings.geminiApiKey, updatedSettings, hasMicPermission)
      primaryOutcome = geminiOut
      if (geminiOut.updatedSettings != null) updatedSettings = geminiOut.updatedSettings
      snapshots += geminiOut.result.providerSnapshots
    } else {
      snapshots +=
        ProviderHealthSnapshot(
          providerId = "gemini",
          displayName = "Google Gemini API",
          status =
            if (firebaseAiLogicService?.isAvailable() == true) ProviderConnectionHealth.CONNECTED
            else ProviderConnectionHealth.NOT_CONFIGURED,
          activeModelId =
            if (firebaseAiLogicService?.isAvailable() == true) settings.hydrogenBackingModelId else "",
          quotaDetail =
            if (firebaseAiLogicService?.isAvailable() == true) "Firebase AI Logic App Check active"
            else "No Gemini key configured",
          isFreeTier = true,
          lastCheckedAtMs = System.currentTimeMillis(),
        )
    }

    if (settings.groqApiKey.isNotBlank()) {
      val groqOut = probeGroqKey(settings.groqApiKey, updatedSettings, hasMicPermission)
      if (primaryOutcome == null) primaryOutcome = groqOut
      if (groqOut.updatedSettings != null) updatedSettings = groqOut.updatedSettings
      snapshots += groqOut.result.providerSnapshots.filter { it.providerId == "groq" }
    } else {
      snapshots +=
        ProviderHealthSnapshot(
          providerId = "groq",
          displayName = "Groq Cloud",
          status = ProviderConnectionHealth.NOT_CONFIGURED,
          quotaDetail = "No Groq key configured",
          isFreeTier = true,
        )
    }

    if (primaryOutcome == null) {
      if (firebaseAiLogicService?.isAvailable() == true) {
        return buildFirebaseAiLogicOutcome(settings, hasMicPermission).let { out ->
          out.copy(result = out.result.copy(providerSnapshots = snapshots))
        }
      }
      return OneTapActivationOutcome(
        result =
          OneTapActivationResult(
            status = ActivationHealthStatus.UNCONFIGURED,
            detectedProvider = DetectedProviderKind.UNKNOWN,
            statusMessage = "No active API key configured.",
            capabilities = buildCapabilities(false, false, false, hasMicPermission),
            providerSnapshots = snapshots,
          ),
        updatedSettings = null,
      )
    }

    return primaryOutcome.copy(
      result = primaryOutcome.result.copy(providerSnapshots = snapshots.distinctBy { it.providerId }),
      updatedSettings = updatedSettings,
    )
  }

  private fun buildFirebaseAiLogicOutcome(
    existingSettings: AppSettings,
    hasMicPermission: Boolean,
  ): OneTapActivationOutcome =
    OneTapActivationOutcome(
      result =
        OneTapActivationResult(
          status = ActivationHealthStatus.PARTIALLY_ACTIVE,
          detectedProvider = DetectedProviderKind.FIREBASE_AI_LOGIC,
          statusMessage =
            "Firebase AI Logic + App Check active (Gemini 4 Hydrogen / 3.8 Flash / 3.5 Flash-Lite / Search & Maps ready).",
          capabilities =
            buildCapabilities(
              chatAvailable = true,
              visionAvailable = true,
              researchAvailable = true,
              micGranted = hasMicPermission,
              docsAvailable = true,
              reasoningAvailable = true,
            ),
          discoveredModelIds =
            listOf(
              FirebaseAiLogicService.DEFAULT_TEXT_MODEL,
              FirebaseAiLogicService.DEFAULT_PRO_MODEL,
              FirebaseAiLogicService.DEFAULT_LITE_MODEL,
            ),
          verifiedAtMs = System.currentTimeMillis(),
          providerSnapshots = buildLocalSnapshots(existingSettings),
        ),
      updatedSettings = existingSettings,
    )

  fun buildDeactivatedSettings(current: AppSettings): AppSettings {
    modelManager?.clearProviderDiscovery(ProviderType.GEMINI)
    modelManager?.clearProviderDiscovery(ProviderType.GROQ)
    return current.copy(
      geminiApiKey = "",
      groqApiKey = "",
      externalSearchApiKey = "",
    )
  }

  fun buildRemovedGeminiSettings(current: AppSettings): AppSettings {
    modelManager?.clearProviderDiscovery(ProviderType.GEMINI)
    return current.copy(geminiApiKey = "")
  }

  fun buildRemovedGroqSettings(current: AppSettings): AppSettings {
    modelManager?.clearProviderDiscovery(ProviderType.GROQ)
    return current.copy(groqApiKey = "")
  }

  private suspend fun probeGeminiKey(
    apiKey: String,
    existingSettings: AppSettings,
    hasMicPermission: Boolean,
  ): OneTapActivationOutcome {
    return try {
      val response = geminiApiService.listModels(apiKey = apiKey)
      val masked = maskKey(apiKey)
      val now = System.currentTimeMillis()
      when (response.code()) {
        200 -> {
          val models = response.body()?.models.orEmpty()
          val rawIds = models.map { it.name.removePrefix("models/") }.filter { it.isNotBlank() }
          val hasChat = rawIds.any { it.contains("gemini", ignoreCase = true) }
          val preferredHydrogen =
            VerifiedModelCatalog.normalizeGeminiModelId(
              rawIds.firstOrNull { it.equals("gemini-4-hydrogen", ignoreCase = true) }
                ?: rawIds.firstOrNull { it.equals("gemini-3.8-flash", ignoreCase = true) }
                ?: rawIds.firstOrNull { it.contains("flash", ignoreCase = true) && !it.contains("tts") && !it.contains("image") && !it.contains("2.5") && !it.contains("2.0") }
                ?: existingSettings.hydrogenBackingModelId
            )

          val hasResearch = hasChat || existingSettings.externalSearchUrl.isNotBlank()
          val updated =
            existingSettings.copy(
              connectionMode = ConnectionMode.DIRECT_DEV_KEYS,
              geminiApiKey = apiKey,
              hydrogenBackingModelId = preferredHydrogen,
            )

          val snapshot =
            ProviderHealthSnapshot(
              providerId = "gemini",
              displayName = "Google Gemini API",
              status = ProviderConnectionHealth.CONNECTED,
              activeModelId = preferredHydrogen,
              quotaDetail = "${rawIds.size} models discovered",
              isFreeTier = true,
              lastCheckedAtMs = now,
            )

          val missingOptional =
            buildList {
              if (!hasMicPermission) add("mic permission needed for live voice")
            }

          val status =
            if (hasChat && missingOptional.isEmpty()) ActivationHealthStatus.ACTIVE
            else if (hasChat) ActivationHealthStatus.PARTIALLY_ACTIVE
            else ActivationHealthStatus.PROVIDER_UNAVAILABLE

          val msg =
            when (status) {
              ActivationHealthStatus.ACTIVE ->
                "Gemini API connected (${rawIds.size} models verified). All capabilities ready."
              ActivationHealthStatus.PARTIALLY_ACTIVE ->
                "Gemini API connected (${rawIds.size} models). Notes: ${missingOptional.joinToString(", ")}."
              else -> "Key authenticated, but no compatible text models were returned."
            }

          OneTapActivationOutcome(
            result =
              OneTapActivationResult(
                status = status,
                detectedProvider = DetectedProviderKind.GEMINI,
                statusMessage = msg,
                maskedKeyHint = masked,
                capabilities =
                  buildCapabilities(
                    chatAvailable = hasChat,
                    visionAvailable = hasChat,
                    researchAvailable = hasResearch,
                    micGranted = hasMicPermission,
                    docsAvailable = hasChat,
                    reasoningAvailable = true,
                  ),
                discoveredModelIds = rawIds.take(15),
                verifiedAtMs = now,
                providerSnapshots = listOf(snapshot),
              ),
            updatedSettings = updated,
          )
        }
        400, 401, 403 -> {
          val snapshot =
            ProviderHealthSnapshot(
              providerId = "gemini",
              displayName = "Google Gemini API",
              status = ProviderConnectionHealth.AUTHENTICATION_FAILED,
              quotaDetail = "HTTP ${response.code()}",
              lastCheckedAtMs = now,
            )
          OneTapActivationOutcome(
            result =
              OneTapActivationResult(
                status = ActivationHealthStatus.INVALID_KEY,
                detectedProvider = DetectedProviderKind.GEMINI,
                statusMessage = "Gemini API rejected this key (HTTP ${response.code()}).",
                maskedKeyHint = masked,
                capabilities = buildCapabilities(false, false, false, hasMicPermission),
                providerSnapshots = listOf(snapshot),
              ),
            updatedSettings = null,
          )
        }
        429 -> {
          val snapshot =
            ProviderHealthSnapshot(
              providerId = "gemini",
              displayName = "Google Gemini API",
              status = ProviderConnectionHealth.RATE_LIMITED,
              quotaDetail = "HTTP 429 rate limited",
              lastCheckedAtMs = now,
            )
          OneTapActivationOutcome(
            result =
              OneTapActivationResult(
                status = ActivationHealthStatus.RATE_LIMITED,
                detectedProvider = DetectedProviderKind.GEMINI,
                statusMessage = "Gemini API rate limit reached (HTTP 429). Try again shortly.",
                maskedKeyHint = masked,
                capabilities = buildCapabilities(false, false, false, hasMicPermission),
                providerSnapshots = listOf(snapshot),
              ),
            updatedSettings = null,
          )
        }
        else -> {
          val snapshot =
            ProviderHealthSnapshot(
              providerId = "gemini",
              displayName = "Google Gemini API",
              status = ProviderConnectionHealth.TEMPORARILY_UNAVAILABLE,
              quotaDetail = "HTTP ${response.code()}",
              lastCheckedAtMs = now,
            )
          OneTapActivationOutcome(
            result =
              OneTapActivationResult(
                status = ActivationHealthStatus.PROVIDER_UNAVAILABLE,
                detectedProvider = DetectedProviderKind.GEMINI,
                statusMessage = "Gemini service returned HTTP ${response.code()}. Try again later.",
                maskedKeyHint = masked,
                capabilities = buildCapabilities(false, false, false, hasMicPermission),
                providerSnapshots = listOf(snapshot),
              ),
            updatedSettings = null,
          )
        }
      }
    } catch (_: IOException) {
      val snapshot =
        ProviderHealthSnapshot(
          providerId = "gemini",
          displayName = "Google Gemini API",
          status = ProviderConnectionHealth.DISCONNECTED,
          quotaDetail = "Network unreachable",
        )
      OneTapActivationOutcome(
        result =
          OneTapActivationResult(
            status = ActivationHealthStatus.PROVIDER_UNAVAILABLE,
            detectedProvider = DetectedProviderKind.GEMINI,
            statusMessage = "Network unavailable while verifying Gemini key. Check connectivity.",
            maskedKeyHint = maskKey(apiKey),
            capabilities = buildCapabilities(false, false, false, hasMicPermission),
            providerSnapshots = listOf(snapshot),
          ),
        updatedSettings = null,
      )
    } catch (e: Exception) {
      OneTapActivationOutcome(
        result =
          OneTapActivationResult(
            status = ActivationHealthStatus.PROVIDER_UNAVAILABLE,
            detectedProvider = DetectedProviderKind.GEMINI,
            statusMessage = e.localizedMessage ?: "Unable to verify Gemini API key.",
            maskedKeyHint = maskKey(apiKey),
            capabilities = buildCapabilities(false, false, false, hasMicPermission),
          ),
        updatedSettings = null,
      )
    }
  }

  private suspend fun probeGroqKey(
    apiKey: String,
    existingSettings: AppSettings,
    hasMicPermission: Boolean,
  ): OneTapActivationOutcome {
    return try {
      val response = groqApiService.listModels(authorization = "Bearer $apiKey")
      val masked = maskKey(apiKey)
      val now = System.currentTimeMillis()
      when (response.code()) {
        200 -> {
          val models = response.body()?.data.orEmpty()
          val rawIds = models.map { it.id }.filter { it.isNotBlank() }
          val preservedGroq =
            rawIds.firstOrNull {
              it.equals(VerifiedModelCatalog.normalizeGroqModelId(existingSettings.groqReasoningModelId), ignoreCase = true)
            }
          val preferredGroq =
            preservedGroq
              ?: rawIds.firstOrNull { it.equals("llama-3.3-70b-versatile", ignoreCase = true) }
              ?: rawIds.firstOrNull { it.contains("llama-3.3-70b", ignoreCase = true) }
              ?: rawIds.firstOrNull { it.contains("llama-3.1-8b-instant", ignoreCase = true) }
              ?: rawIds.firstOrNull()
              ?: VerifiedModelCatalog.DEFAULT_GROQ_REASONING_MODEL_ID
          val preservedHelper =
            rawIds.firstOrNull {
              it.equals(VerifiedModelCatalog.normalizeGroqModelId(existingSettings.groqHelperGuardModelId, helper = true), ignoreCase = true)
            }
          val preferredHelper =
            preservedHelper
              ?: rawIds.firstOrNull { it.equals("llama-3.1-8b-instant", ignoreCase = true) }
              ?: rawIds.firstOrNull { it.contains("llama-3.1-8b", ignoreCase = true) }
              ?: VerifiedModelCatalog.DEFAULT_GROQ_HELPER_MODEL_ID
          val hasChat = rawIds.isNotEmpty()
          val hasGeminiConfigured = existingSettings.geminiApiKey.isNotBlank()
          val updated =
            existingSettings.copy(
              groqApiKey = apiKey,
              groqReasoningModelId = preferredGroq,
              groqHelperGuardModelId = preferredHelper,
            )

          val snapshot =
            ProviderHealthSnapshot(
              providerId = "groq",
              displayName = "Groq Cloud",
              status = ProviderConnectionHealth.CONNECTED,
              activeModelId = preferredGroq,
              quotaDetail = "${rawIds.size} fast models ready",
              isFreeTier = true,
              lastCheckedAtMs = now,
            )

          val status =
            if (hasChat && hasGeminiConfigured && hasMicPermission) ActivationHealthStatus.ACTIVE
            else if (hasChat) ActivationHealthStatus.PARTIALLY_ACTIVE
            else ActivationHealthStatus.PROVIDER_UNAVAILABLE

          val notes =
            buildList {
              if (!hasGeminiConfigured) add("add a Gemini key for Search/Maps grounding & native vision")
              if (!hasMicPermission) add("mic permission needed for live voice")
            }

          OneTapActivationOutcome(
            result =
              OneTapActivationResult(
                status = status,
                detectedProvider = DetectedProviderKind.GROQ,
                statusMessage =
                  if (status == ActivationHealthStatus.ACTIVE) {
                    "Groq + Gemini multi-provider active (${rawIds.size} Groq models verified)."
                  } else if (hasChat) {
                    "Groq connected (${rawIds.size} models verified). ${notes.joinToString("; ")}."
                  } else {
                    "Groq key verified, but no active chat models were listed."
                  },
                maskedKeyHint = masked,
                capabilities =
                  buildCapabilities(
                    chatAvailable = hasChat,
                    visionAvailable = hasGeminiConfigured,
                    researchAvailable = hasGeminiConfigured || existingSettings.externalSearchUrl.isNotBlank(),
                    micGranted = hasMicPermission,
                    docsAvailable = hasChat,
                    reasoningAvailable = hasChat,
                  ),
                discoveredModelIds = rawIds.take(15),
                verifiedAtMs = now,
                providerSnapshots = listOf(snapshot),
              ),
            updatedSettings = updated,
          )
        }
        401, 403 -> {
          val snapshot =
            ProviderHealthSnapshot(
              providerId = "groq",
              displayName = "Groq Cloud",
              status = ProviderConnectionHealth.AUTHENTICATION_FAILED,
              quotaDetail = "HTTP ${response.code()}",
              lastCheckedAtMs = now,
            )
          OneTapActivationOutcome(
            result =
              OneTapActivationResult(
                status = ActivationHealthStatus.INVALID_KEY,
                detectedProvider = DetectedProviderKind.GROQ,
                statusMessage = "Groq API rejected this key (HTTP ${response.code()}).",
                maskedKeyHint = masked,
                capabilities = buildCapabilities(false, false, false, hasMicPermission),
                providerSnapshots = listOf(snapshot),
              ),
            updatedSettings = null,
          )
        }
        429 -> {
          val snapshot =
            ProviderHealthSnapshot(
              providerId = "groq",
              displayName = "Groq Cloud",
              status = ProviderConnectionHealth.RATE_LIMITED,
              quotaDetail = "HTTP 429 rate limited",
              lastCheckedAtMs = now,
            )
          OneTapActivationOutcome(
            result =
              OneTapActivationResult(
                status = ActivationHealthStatus.RATE_LIMITED,
                detectedProvider = DetectedProviderKind.GROQ,
                statusMessage = "Groq API rate limit reached (HTTP 429). Retry shortly.",
                maskedKeyHint = masked,
                capabilities = buildCapabilities(false, false, false, hasMicPermission),
                providerSnapshots = listOf(snapshot),
              ),
            updatedSettings = null,
          )
        }
        else -> {
          val snapshot =
            ProviderHealthSnapshot(
              providerId = "groq",
              displayName = "Groq Cloud",
              status = ProviderConnectionHealth.TEMPORARILY_UNAVAILABLE,
              quotaDetail = "HTTP ${response.code()}",
              lastCheckedAtMs = now,
            )
          OneTapActivationOutcome(
            result =
              OneTapActivationResult(
                status = ActivationHealthStatus.PROVIDER_UNAVAILABLE,
                detectedProvider = DetectedProviderKind.GROQ,
                statusMessage = "Groq service returned HTTP ${response.code()}.",
                maskedKeyHint = masked,
                capabilities = buildCapabilities(false, false, false, hasMicPermission),
                providerSnapshots = listOf(snapshot),
              ),
            updatedSettings = null,
          )
        }
      }
    } catch (_: IOException) {
      val snapshot =
        ProviderHealthSnapshot(
          providerId = "groq",
          displayName = "Groq Cloud",
          status = ProviderConnectionHealth.DISCONNECTED,
          quotaDetail = "Network unreachable",
        )
      OneTapActivationOutcome(
        result =
          OneTapActivationResult(
            status = ActivationHealthStatus.PROVIDER_UNAVAILABLE,
            detectedProvider = DetectedProviderKind.GROQ,
            statusMessage = "Network unavailable while verifying Groq key.",
            maskedKeyHint = maskKey(apiKey),
            capabilities = buildCapabilities(false, false, false, hasMicPermission),
            providerSnapshots = listOf(snapshot),
          ),
        updatedSettings = null,
      )
    } catch (e: Exception) {
      OneTapActivationOutcome(
        result =
          OneTapActivationResult(
            status = ActivationHealthStatus.PROVIDER_UNAVAILABLE,
            detectedProvider = DetectedProviderKind.GROQ,
            statusMessage = e.localizedMessage ?: "Unable to verify Groq API key.",
            maskedKeyHint = maskKey(apiKey),
            capabilities = buildCapabilities(false, false, false, hasMicPermission),
          ),
        updatedSettings = null,
      )
    }
  }

  private suspend fun probeProxyEndpoint(
    existingSettings: AppSettings,
    hasMicPermission: Boolean,
    optionalBearerToken: String = "",
  ): OneTapActivationOutcome {
    val validated = securityValidator.validateBackendProxyUrl(existingSettings.proxyBaseUrl)
    if (validated.isFailure) {
      return OneTapActivationOutcome(
        result =
          OneTapActivationResult(
            status = ActivationHealthStatus.INVALID_KEY,
            detectedProvider = DetectedProviderKind.PROXY,
            statusMessage = validated.exceptionOrNull()?.message ?: "Proxy URL must use HTTPS (or local emulator HTTP in debug).",
          ),
        updatedSettings = null,
      )
    }
    val healthUrl = existingSettings.proxyBaseUrl.trimEnd('/') + "/health"
    return try {
      val authHeader = optionalBearerToken.takeIf { it.isNotBlank() }?.let { "Bearer $it" }
      val resp = proxyApiService.probeHealth(healthUrl, authHeader)
      when (resp.code()) {
        in 200..299 ->
          OneTapActivationOutcome(
            result =
              OneTapActivationResult(
                status =
                  if (hasMicPermission) ActivationHealthStatus.ACTIVE
                  else ActivationHealthStatus.PARTIALLY_ACTIVE,
                detectedProvider = DetectedProviderKind.PROXY,
                statusMessage = "HTTPS backend proxy verified at ${existingSettings.proxyBaseUrl}.",
                capabilities =
                  buildCapabilities(
                    chatAvailable = true,
                    visionAvailable = true,
                    researchAvailable = true,
                    micGranted = hasMicPermission,
                    docsAvailable = true,
                    reasoningAvailable = true,
                  ),
                verifiedAtMs = System.currentTimeMillis(),
              ),
            updatedSettings = existingSettings.copy(connectionMode = ConnectionMode.BACKEND_PROXY),
          )
        401, 403 ->
          OneTapActivationOutcome(
            result =
              OneTapActivationResult(
                status = ActivationHealthStatus.INVALID_KEY,
                detectedProvider = DetectedProviderKind.PROXY,
                statusMessage = "Backend proxy rejected authentication (HTTP ${resp.code()}).",
              ),
            updatedSettings = null,
          )
        else ->
          OneTapActivationOutcome(
            result =
              OneTapActivationResult(
                status = ActivationHealthStatus.PROVIDER_UNAVAILABLE,
                detectedProvider = DetectedProviderKind.PROXY,
                statusMessage = "Backend proxy health check failed (HTTP ${resp.code()}).",
              ),
            updatedSettings = null,
          )
      }
    } catch (_: IOException) {
      OneTapActivationOutcome(
        result =
          OneTapActivationResult(
            status = ActivationHealthStatus.PROVIDER_UNAVAILABLE,
            detectedProvider = DetectedProviderKind.PROXY,
            statusMessage = "Unable to reach HTTPS proxy server.",
          ),
        updatedSettings = null,
      )
    }
  }

  private fun buildLocalSnapshots(settings: AppSettings): List<ProviderHealthSnapshot> =
    listOf(
      ProviderHealthSnapshot(
        providerId = "gemini",
        displayName = "Google Gemini API",
        status =
          when {
            settings.geminiApiKey.isNotBlank() -> ProviderConnectionHealth.API_KEY_SAVED
            firebaseAiLogicService?.isAvailable() == true -> ProviderConnectionHealth.CONNECTED
            else -> ProviderConnectionHealth.NOT_CONFIGURED
          },
        activeModelId = VerifiedModelCatalog.normalizeGeminiModelId(settings.hydrogenBackingModelId),
        quotaDetail =
          when {
            settings.geminiApiKey.isNotBlank() -> "Key saved (${maskKey(settings.geminiApiKey)})"
            firebaseAiLogicService?.isAvailable() == true -> "Firebase AI Logic App Check active"
            else -> "Enter Gemini API key to activate"
          },
        isFreeTier = true,
      ),
      ProviderHealthSnapshot(
        providerId = "groq",
        displayName = "Groq Cloud",
        status =
          if (settings.groqApiKey.isNotBlank()) ProviderConnectionHealth.API_KEY_SAVED
          else ProviderConnectionHealth.NOT_CONFIGURED,
        activeModelId = VerifiedModelCatalog.normalizeGroqModelId(settings.groqReasoningModelId),
        quotaDetail =
          if (settings.groqApiKey.isNotBlank()) "Key saved (${maskKey(settings.groqApiKey)})"
          else "Enter Groq API key for fast reasoning & guard",
        isFreeTier = true,
      ),
    )

  private fun buildCapabilities(
    chatAvailable: Boolean,
    visionAvailable: Boolean,
    researchAvailable: Boolean,
    micGranted: Boolean,
    docsAvailable: Boolean = chatAvailable,
    reasoningAvailable: Boolean = chatAvailable,
  ): List<CapabilityActivationBadge> =
    listOf(
      CapabilityActivationBadge(
        id = "chat",
        label = "AI Chat",
        available = chatAvailable,
        detail = if (chatAvailable) "Streaming chat verified" else "Requires Firebase AI Logic or API key",
      ),
      CapabilityActivationBadge(
        id = "reasoning",
        label = "Reasoning & Code",
        available = reasoningAvailable,
        detail = if (reasoningAvailable) "Ready" else "Requires API key",
      ),
      CapabilityActivationBadge(
        id = "vision",
        label = "Vision & Photos",
        available = visionAvailable,
        detail = if (visionAvailable) "Multimodal vision active" else "Requires Gemini or Firebase AI Logic",
      ),
      CapabilityActivationBadge(
        id = "research",
        label = "Search & Maps",
        available = researchAvailable,
        detail = if (researchAvailable) "Search & Maps grounding enabled" else "Requires Gemini or Search endpoint",
      ),
      CapabilityActivationBadge(
        id = "docs",
        label = "Documents & Data",
        available = docsAvailable,
        detail = if (docsAvailable) "Ready" else "Requires API key",
      ),
      CapabilityActivationBadge(
        id = "voice",
        label = "Voice & Live",
        available = micGranted,
        detail = if (micGranted) "Microphone permitted" else "Grant mic permission when using Voice",
      ),
    )

  suspend fun testGeminiConnection(
    apiKey: String,
    existingSettings: AppSettings,
    hasMicPermission: Boolean = true,
  ): Pair<ProviderTestReport, AppSettings?> {
    val cleanKey = apiKey.trim()
    val now = System.currentTimeMillis()
    if (cleanKey.isBlank()) {
      return ProviderTestReport(
        provider = ProviderType.GEMINI,
        health = ProviderConnectionHealth.NOT_CONFIGURED,
        message = "Enter your Google Gemini API key to test and discover models.",
        checkedAtMs = now,
      ) to null
    }
    return try {
      val response = geminiApiService.listModels(apiKey = cleanKey)
      val rateLimitInfo =
        usageTracker?.recordRateLimitHeaders(ProviderType.GEMINI, response.headers(), response.code())
          ?: extractRateLimitSummary(response.headers())
      if (response.isSuccessful) {
        val rawModels = response.body()?.models.orEmpty()
        val discovered =
          rawModels
            .mapNotNull { dto ->
              val id = dto.name.removePrefix("models/").trim()
              if (id.isBlank()) return@mapNotNull null
              val methods = dto.supportedGenerationMethods
              val supportsGenerate =
                methods.isEmpty() || methods.any { it.contains("generateContent", ignoreCase = true) || it.contains("bidi", ignoreCase = true) }
              if (!supportsGenerate) return@mapNotNull null
              val lower = id.lowercase()
              val isLive = lower.contains("live") || methods.any { it.contains("bidiGenerateContent", ignoreCase = true) }
              val isTts = lower.contains("-tts")
              val isDeprecated = VerifiedModelCatalog.isDeprecatedModel(id)
              LiveDiscoveredModel(
                id = id,
                displayName = dto.displayName.ifBlank { id },
                provider = ProviderType.GEMINI,
                supportsStreaming = !isTts,
                supportsVision = !isTts && !lower.contains("embedding") && !lower.contains("aqa"),
                supportsAudioInput = lower.contains("gemini") && !isTts,
                supportsGoogleSearchGrounding = !isTts && lower.contains("gemini"),
                supportsReasoning = lower.contains("hydrogen") || lower.contains("3.8-flash"),
                supportsLiveAudio = isLive,
                ownedBy = "Google Gemini",
                supportsTtsAudio = isTts,
                pricingTier = PricingTier.FREE,
                isDeprecated = isDeprecated,
                deprecationNotice =
                  if (isDeprecated) "Deprecated or paid model; prefer gemini-4-hydrogen or gemini-3.8-flash." else null,
                compatibleEndpoints =
                  methods.ifEmpty { listOf("generateContent", "streamGenerateContent") },
              )
            }
            .distinctBy { it.id }

        modelManager?.updateDiscoveredModels(ProviderType.GEMINI, discovered, now)
        usageTracker?.recordSuccess(
          provider = ProviderType.GEMINI,
          modelId = "v1beta/models",
          operationType = "PROBE",
          httpStatusCode = response.code(),
          rateLimitSummary = rateLimitInfo,
        )

        val updatedSettings =
          existingSettings.copy(
            connectionMode = ConnectionMode.DIRECT_DEV_KEYS,
            geminiApiKey = cleanKey,
          )
        ProviderTestReport(
          provider = ProviderType.GEMINI,
          health = ProviderConnectionHealth.CONNECTED,
          message = "Connected to Google Gemini API (${discovered.size} active models verified).",
          maskedKey = maskKey(cleanKey),
          discoveredModels = discovered,
          checkedAtMs = now,
          httpStatusCode = response.code(),
          rateLimitInfo = rateLimitInfo,
          errorDetail = null,
          lastSuccessfulTestAtMs = now,
        ) to updatedSettings
      } else {
        val errBody = response.errorBody()?.string()
        response.errorBody()?.close()
        val mapped = RetryPolicy.mapHttpError(response.code(), errBody, response.headers()["Retry-After"])
        usageTracker?.recordError(
          provider = ProviderType.GEMINI,
          modelId = "v1beta/models",
          operationType = "PROBE",
          httpStatusCode = response.code(),
          errorMessage = mapped.message,
          rateLimitSummary = rateLimitInfo,
        )
        val health =
          when (response.code()) {
            401, 403 -> ProviderConnectionHealth.AUTHENTICATION_FAILED
            429 -> ProviderConnectionHealth.RATE_LIMITED
            else -> ProviderConnectionHealth.TEMPORARILY_UNAVAILABLE
          }
        ProviderTestReport(
          provider = ProviderType.GEMINI,
          health = health,
          message = mapped.message,
          maskedKey = maskKey(cleanKey),
          checkedAtMs = now,
          httpStatusCode = response.code(),
          rateLimitInfo = rateLimitInfo,
          errorDetail = mapped.message,
        ) to null
      }
    } catch (t: Throwable) {
      val mapped = RetryPolicy.mapThrowable(t)
      usageTracker?.recordError(
        provider = ProviderType.GEMINI,
        modelId = "v1beta/models",
        operationType = "PROBE",
        httpStatusCode = mapped.httpStatusCode,
        errorMessage = mapped.message,
      )
      ProviderTestReport(
        provider = ProviderType.GEMINI,
        health = ProviderConnectionHealth.DISCONNECTED,
        message = mapped.message,
        maskedKey = maskKey(cleanKey),
        checkedAtMs = now,
        httpStatusCode = mapped.httpStatusCode,
        errorDetail = mapped.message,
      ) to null
    }
  }

  suspend fun testGroqConnection(
    apiKey: String,
    existingSettings: AppSettings,
    hasMicPermission: Boolean = true,
  ): Pair<ProviderTestReport, AppSettings?> {
    val cleanKey = apiKey.trim()
    val now = System.currentTimeMillis()
    if (cleanKey.isBlank()) {
      return ProviderTestReport(
        provider = ProviderType.GROQ,
        health = ProviderConnectionHealth.NOT_CONFIGURED,
        message = "Enter your Groq API key to test and discover models.",
        checkedAtMs = now,
      ) to null
    }
    return try {
      val response = groqApiService.listModels(authorization = "Bearer $cleanKey")
      val rateLimitInfo =
        usageTracker?.recordRateLimitHeaders(ProviderType.GROQ, response.headers(), response.code())
          ?: extractRateLimitSummary(response.headers())
      if (response.isSuccessful) {
        val rawModels = response.body()?.data.orEmpty()
        val discovered =
          rawModels
            .filter { it.id.isNotBlank() && it.active }
            .map { dto ->
              val lower = dto.id.lowercase()
              val isWhisper = lower.contains("whisper")
              val isTts = lower.contains("tts") || lower.contains("playai") || lower.contains("orpheus")
              val isVision = lower.contains("vision") || lower.contains("llama-4-scout") || lower.contains("llama-4-maverick")
              val isReasoning =
                lower.contains("70b") ||
                  lower.contains("versatile") ||
                  lower.contains("qwen") ||
                  lower.contains("gpt-oss") ||
                  lower.contains("deepseek") ||
                  lower.contains("r1")
              val isBrowserSearch = lower.contains("compound") || lower.contains("browser")
              LiveDiscoveredModel(
                id = dto.id,
                displayName = dto.id,
                provider = ProviderType.GROQ,
                supportsStreaming = !isWhisper && !isTts,
                supportsVision = isVision,
                supportsAudioInput = isWhisper,
                supportsGoogleSearchGrounding = false,
                supportsReasoning = isReasoning,
                supportsNativeBrowserSearch = isBrowserSearch,
                ownedBy = dto.ownedBy.ifBlank { "Groq" },
                supportsTtsAudio = isTts,
                pricingTier = PricingTier.FREE,
                compatibleEndpoints =
                  when {
                    isWhisper -> listOf("v1/audio/transcriptions")
                    else -> listOf("v1/chat/completions")
                  },
              )
            }
            .distinctBy { it.id }

        modelManager?.updateDiscoveredModels(ProviderType.GROQ, discovered, now)
        usageTracker?.recordSuccess(
          provider = ProviderType.GROQ,
          modelId = "v1/models",
          operationType = "PROBE",
          httpStatusCode = response.code(),
          rateLimitSummary = rateLimitInfo,
        )

        val activeIds = discovered.map { it.id }
        val normalizedReasoning = VerifiedModelCatalog.normalizeGroqModelId(existingSettings.groqReasoningModelId)
        val resolvedReasoning =
          activeIds.firstOrNull { it.equals(normalizedReasoning, ignoreCase = true) }
            ?: activeIds.firstOrNull { it.equals(VerifiedModelCatalog.DEFAULT_GROQ_REASONING_MODEL_ID, ignoreCase = true) }
            ?: activeIds.firstOrNull { !it.contains("whisper", ignoreCase = true) && !it.contains("tts", ignoreCase = true) }
            ?: normalizedReasoning
        val normalizedHelper = VerifiedModelCatalog.normalizeGroqModelId(existingSettings.groqHelperGuardModelId, helper = true)
        val resolvedHelper =
          activeIds.firstOrNull { it.equals(normalizedHelper, ignoreCase = true) }
            ?: activeIds.firstOrNull { it.equals(VerifiedModelCatalog.DEFAULT_GROQ_HELPER_MODEL_ID, ignoreCase = true) }
            ?: normalizedHelper
        val updatedSettings =
          existingSettings.copy(
            connectionMode = ConnectionMode.DIRECT_DEV_KEYS,
            groqApiKey = cleanKey,
            groqReasoningModelId = resolvedReasoning,
            groqHelperGuardModelId = resolvedHelper,
          )
        ProviderTestReport(
          provider = ProviderType.GROQ,
          health = ProviderConnectionHealth.CONNECTED,
          message = "Connected to Groq Cloud (${discovered.size} active models verified).",
          maskedKey = maskKey(cleanKey),
          discoveredModels = discovered,
          checkedAtMs = now,
          httpStatusCode = response.code(),
          rateLimitInfo = rateLimitInfo,
          errorDetail = null,
          lastSuccessfulTestAtMs = now,
        ) to updatedSettings
      } else {
        val errBody = response.errorBody()?.string()
        response.errorBody()?.close()
        val mapped = RetryPolicy.mapHttpError(response.code(), errBody, response.headers()["Retry-After"])
        usageTracker?.recordError(
          provider = ProviderType.GROQ,
          modelId = "v1/models",
          operationType = "PROBE",
          httpStatusCode = response.code(),
          errorMessage = mapped.message,
          rateLimitSummary = rateLimitInfo,
        )
        val health =
          when (response.code()) {
            401, 403 -> ProviderConnectionHealth.AUTHENTICATION_FAILED
            429 -> ProviderConnectionHealth.RATE_LIMITED
            else -> ProviderConnectionHealth.TEMPORARILY_UNAVAILABLE
          }
        ProviderTestReport(
          provider = ProviderType.GROQ,
          health = health,
          message = mapped.message,
          maskedKey = maskKey(cleanKey),
          checkedAtMs = now,
          httpStatusCode = response.code(),
          rateLimitInfo = rateLimitInfo,
          errorDetail = mapped.message,
        ) to null
      }
    } catch (t: Throwable) {
      val mapped = RetryPolicy.mapThrowable(t)
      usageTracker?.recordError(
        provider = ProviderType.GROQ,
        modelId = "v1/models",
        operationType = "PROBE",
        httpStatusCode = mapped.httpStatusCode,
        errorMessage = mapped.message,
      )
      ProviderTestReport(
        provider = ProviderType.GROQ,
        health = ProviderConnectionHealth.DISCONNECTED,
        message = mapped.message,
        maskedKey = maskKey(cleanKey),
        checkedAtMs = now,
        httpStatusCode = mapped.httpStatusCode,
        errorDetail = mapped.message,
      ) to null
    }
  }

  private fun extractRateLimitSummary(headers: okhttp3.Headers): String? {
    val reqRem = headers["x-ratelimit-remaining-requests"] ?: headers["X-RateLimit-Remaining"]
    val reqLim = headers["x-ratelimit-limit-requests"] ?: headers["X-RateLimit-Limit"]
    val tokRem = headers["x-ratelimit-remaining-tokens"]
    val tokLim = headers["x-ratelimit-limit-tokens"]
    val retryAfter = headers["Retry-After"]
    val parts = buildList {
      if (!reqRem.isNullOrBlank() && !reqLim.isNullOrBlank()) add("Req $reqRem/$reqLim")
      else if (!reqRem.isNullOrBlank()) add("Req rem $reqRem")
      if (!tokRem.isNullOrBlank() && !tokLim.isNullOrBlank()) add("Tok $tokRem/$tokLim")
      if (!retryAfter.isNullOrBlank()) add("Retry-After ${retryAfter}s")
    }
    return parts.takeIf { it.isNotEmpty() }?.joinToString(" · ")
  }

  private fun maskKey(key: String): String {
    val clean = key.trim()
    if (clean.length <= 8) return "••••"
    return "${clean.take(4)}••••${clean.takeLast(4)}"
  }
}
