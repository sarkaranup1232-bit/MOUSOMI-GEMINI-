package com.example.ui.screens

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import coil.compose.AsyncImage
import com.example.core.assistant.AssistantRoleHelper
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.core.voice.HotwordCapabilityReport
import com.example.core.voice.HotwordCapabilityState
import com.example.core.voice.VoiceOptionInfo
import com.example.data.repository.UsageDashboardSummary
import com.example.domain.auth.AuthUserSession
import com.example.domain.model.ActivationHealthStatus
import com.example.domain.model.ConnectionMode
import com.example.domain.model.DetectedProviderKind
import com.example.domain.model.LiveDiscoveredModel
import com.example.domain.model.ModelManagerState
import com.example.domain.model.ModelRegistryEntry
import com.example.domain.model.OneTapActivationResult
import com.example.domain.model.ProviderConnectionHealth
import com.example.domain.model.ProviderTestReport
import com.example.domain.model.ProviderType
import com.example.domain.model.ResponseLanguage
import com.example.domain.model.VerifiedModelCatalog
import com.example.domain.model.NaturalVoicePreset
import com.example.domain.model.VoiceGender
import com.example.domain.model.VoicePreferences
import com.example.ui.components.CentralizedModelManagerCard
import com.example.ui.components.ElevenLabsVoicePreviewDialog
import com.example.ui.components.GitHubExportBundleCard
import com.example.ui.components.UsageAndCostMonitorCard
import com.example.ui.theme.AppThemeMode
import com.example.ui.theme.DisplayFontFamily
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.LocalMousomiColors
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonGreen
import com.example.ui.theme.WarmAmber
import java.text.DateFormat
import java.util.Date
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
  geminiApiKey: String,
  groqApiKey: String,
  elevenLabsApiKey: String = "",
  elevenLabsVoiceId: String = "",
  elevenLabsModelId: String = "eleven_multilingual_v2",
  elevenLabsVoiceName: String = "",
  isTestingElevenLabs: Boolean = false,
  elevenLabsStatusMessage: String? = null,
  isElevenLabsPreviewDialogOpen: Boolean = false,
  elevenLabsPreviewText: String = "",
  isElevenLabsPreviewPlaying: Boolean = false,
  elevenLabsPreviewStatus: String? = null,
  elevenLabsPreviewIsError: Boolean = false,
  voiceRmsNormalized: Float = 0f,
  themeMode: AppThemeMode,
  connectionMode: ConnectionMode = ConnectionMode.DIRECT_DEV_KEYS,
  proxyBaseUrl: String = "",
  hydrogenBackingModelId: String = VerifiedModelCatalog.DEFAULT_HYDROGEN_BACKING_MODEL_ID,
  groqReasoningModelId: String = VerifiedModelCatalog.DEFAULT_GROQ_REASONING_MODEL_ID,
  imageModelId: String = VerifiedModelCatalog.DEFAULT_IMAGE_MODEL_ID,
  externalSearchUrl: String = "",
  externalSearchApiKey: String = "",
  analyticsSandboxEnabled: Boolean = false,
  composerGlowIntensity: Float = 0.85f,
  voicePreferences: VoicePreferences = VoicePreferences(),
  settingsErrorMessage: String? = null,
  onGeminiApiKeyChange: (String) -> Unit,
  onGroqApiKeyChange: (String) -> Unit,
  onElevenLabsApiKeyChange: (String) -> Unit = {},
  onElevenLabsVoiceIdChange: (String) -> Unit = {},
  onElevenLabsModelIdChange: (String) -> Unit = {},
  onVerifyAndActivateElevenLabs: () -> Unit = {},
  onClearElevenLabsConfig: () -> Unit = {},
  onOpenElevenLabsPreviewDialog: () -> Unit = {},
  onCloseElevenLabsPreviewDialog: () -> Unit = {},
  onUpdateElevenLabsPreviewText: (String) -> Unit = {},
  onPlayElevenLabsPreviewSample: () -> Unit = {},
  onStopElevenLabsPreview: () -> Unit = {},
  onThemeModeChange: (AppThemeMode) -> Unit,
  onConnectionModeChange: (ConnectionMode) -> Unit = {},
  onProxyBaseUrlChange: (String) -> Unit = {},
  onHydrogenBackingModelIdChange: (String) -> Unit = {},
  onGroqReasoningModelIdChange: (String) -> Unit = {},
  onImageModelIdChange: (String) -> Unit = {},
  onExternalSearchUrlChange: (String) -> Unit = {},
  onExternalSearchApiKeyChange: (String) -> Unit = {},
  onAnalyticsSandboxEnabledChange: (Boolean) -> Unit = {},
  onComposerGlowIntensityChange: (Float) -> Unit = {},
  onClearTempMediaCache: () -> Unit = {},
  onPreferredLanguageChange: (ResponseLanguage) -> Unit = {},
  onVoiceGenderChange: (VoiceGender) -> Unit = {},
  onVoicePresetChange: (NaturalVoicePreset) -> Unit = {},
  onAutoSwitchVoiceDailyChange: (Boolean) -> Unit = {},
  onWakePhraseChange: (String) -> Unit = {},
  onWakeStandbyChange: (Boolean) -> Unit = {},
  onActivationSoundChange: (Boolean) -> Unit = {},
  onAutoSpeakChange: (Boolean) -> Unit = {},
  onSpeechRateChange: (Float) -> Unit = {},
  onOpenPermissionCenter: () -> Unit = {},
  onSaveSettings: () -> Boolean = { true },
  oneTapApiKeyInput: String = "",
  isActivatingApi: Boolean = false,
  activationResult: OneTapActivationResult = OneTapActivationResult(),
  onOneTapApiKeyChange: (String) -> Unit = {},
  onActivateOneTap: (String) -> Unit = {},
  onVerifyConnection: () -> Unit = {},
  onDeactivateCredentials: () -> Unit = {},
  activeMemoryCount: Int = 0,
  hotwordCapabilityReport: HotwordCapabilityReport? = null,
  onOpenMemoryManager: () -> Unit = {},
  onRequestAssistantRole: () -> Unit = {},
  isTestingGemini: Boolean = false,
  isTestingGroq: Boolean = false,
  geminiTestReport: ProviderTestReport? = null,
  groqTestReport: ProviderTestReport? = null,
  discoveredGeminiModels: List<LiveDiscoveredModel> = emptyList(),
  discoveredGroqModels: List<LiveDiscoveredModel> = emptyList(),
  availableTtsVoices: List<VoiceOptionInfo> = emptyList(),
  onTestGeminiConnection: () -> Unit = {},
  onTestGroqConnection: () -> Unit = {},
  onSelectDiscoveredGeminiModel: (String) -> Unit = {},
  onSelectDiscoveredGroqModel: (String) -> Unit = {},
  onVoicePitchChange: (Float) -> Unit = {},
  onVoiceVolumeChange: (Float) -> Unit = {},
  onAutoLanguageDetectionChange: (Boolean) -> Unit = {},
  onPreferredVoiceNameChange: (String) -> Unit = {},
  onRefreshVoices: () -> Unit = {},
  onPreviewVoice: () -> Unit = {},
  modelManagerState: ModelManagerState = ModelManagerState(),
  usageDashboardSummary: UsageDashboardSummary = UsageDashboardSummary(),
  selectedTtsModelId: String = VerifiedModelCatalog.TTS_38_FLASH_MODEL_ID,
  allowAutomaticModelFallback: Boolean = false,
  paidEndpointsAuthorized: Boolean = false,
  useLocalDevProxy: Boolean = false,
  onRemoveGeminiKey: () -> Unit = {},
  onRemoveGroqKey: () -> Unit = {},
  onSelectRegistryModel: (ModelRegistryEntry) -> Unit = {},
  onSelectTtsModel: (String) -> Unit = {},
  onAllowAutomaticModelFallbackChange: (Boolean) -> Unit = {},
  onPaidEndpointsAuthorizedChange: (Boolean) -> Unit = {},
  onUseLocalDevProxyChange: (Boolean) -> Unit = {},
  onResetUsageStats: () -> Unit = {},
  authSession: AuthUserSession = AuthUserSession(),
  isSigningInWithGoogle: Boolean = false,
  googleSignInError: String? = null,
  onSignInWithGoogle: (Activity) -> Unit = {},
  onSyncCloudNow: () -> Unit = {},
  onSignOut: () -> Unit = {},
  onBack: () -> Unit,
) {
  BackHandler(onBack = onBack)

  val context = LocalContext.current
  val hostActivity = remember(context) { context.findSettingsActivity() }
  val colors = LocalMousomiColors.current
  val snackbarHostState = remember { SnackbarHostState() }
  val scope = rememberCoroutineScope()

  var showOneTapKey by remember { mutableStateOf(false) }
  var showGeminiKey by remember { mutableStateOf(false) }
  var showGroqKey by remember { mutableStateOf(false) }
  var showElevenLabsKey by remember { mutableStateOf(false) }
  var advancedExpanded by remember { mutableStateOf(false) }
  val mergedBottomInsets = WindowInsets.navigationBars.union(WindowInsets.ime)

  Scaffold(
    containerColor = MaterialTheme.colorScheme.background,
    contentWindowInsets = WindowInsets(0, 0, 0, 0),
    snackbarHost = {
      SnackbarHost(
        hostState = snackbarHostState,
        modifier = Modifier.windowInsetsPadding(mergedBottomInsets),
      )
    },
    topBar = {
      TopAppBar(
        title = {
          Text(
            text = stringResource(R.string.settings_title),
            fontFamily = DisplayFontFamily,
            fontWeight = FontWeight.Medium,
          )
        },
        navigationIcon = {
          IconButton(
            onClick = onBack,
            modifier = Modifier.minimumInteractiveComponentSize().testTag("settings_back_button"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
              contentDescription = stringResource(R.string.cd_back),
            )
          }
        },
        colors =
          TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.background,
            titleContentColor = MaterialTheme.colorScheme.onBackground,
            navigationIconContentColor = MaterialTheme.colorScheme.onBackground,
          ),
      )
    },
  ) { innerPadding ->
    Box(
      modifier = Modifier.fillMaxSize().padding(innerPadding),
      contentAlignment = Alignment.TopCenter,
    ) {
      Column(
        modifier =
          Modifier
            .fillMaxSize()
            .widthIn(max = 600.dp)
            .verticalScroll(rememberScrollState())
            .windowInsetsPadding(mergedBottomInsets)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
      ) {
        Text(
          text = stringResource(R.string.settings_subtitle),
          style = MaterialTheme.typography.bodyMedium,
          color = colors.mutedText,
        )

        GoogleAccountCloudSyncCard(
          authSession = authSession,
          isSigningIn = isSigningInWithGoogle,
          signInError = googleSignInError,
          onSignInClick = {
            hostActivity?.let(onSignInWithGoogle)
              ?: scope.launch { snackbarHostState.showSnackbar("Activity unavailable for Google Sign-In.") }
          },
          onSyncNowClick = {
            onSyncCloudNow()
            scope.launch { snackbarHostState.showSnackbar("Syncing profile & chats with Firestore…") }
          },
          onSignOutClick = onSignOut,
        )

        // Active API Connection & Provider Overview Banner
        Surface(
          shape = RoundedCornerShape(16.dp),
          color = MaterialTheme.colorScheme.surface,
          border = BorderStroke(1.dp, ElectricBlue.copy(alpha = 0.35f)),
          tonalElevation = 2.dp,
          modifier = Modifier.fillMaxWidth().testTag("api_connection_overview_banner"),
        ) {
          Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
              text = "Active Provider: ${modelManagerState.activeProvider.name} · Model: ${modelManagerState.selectedTextModelId}",
              style = MaterialTheme.typography.labelLarge,
              fontWeight = FontWeight.SemiBold,
              color = NeonCyan,
            )
            Text(
              text =
                "Gemini: ${if (geminiApiKey.isNotBlank()) "Configured" else "Not Set"} · " +
                  "ElevenLabs: ${if (elevenLabsApiKey.isNotBlank() && elevenLabsVoiceId.isNotBlank()) "ACTIVE (${elevenLabsVoiceName.ifBlank { "Studio Voice" }})" else "Not Set"} · " +
                  "Groq: ${if (groqApiKey.isNotBlank()) "Configured" else "Not Set"}",
              style = MaterialTheme.typography.labelSmall,
              color = colors.mutedText,
            )
          }
        }

        // One-Tap API Activation Card
        OneTapApiActivationCard(
          apiKeyInput = oneTapApiKeyInput,
          showKey = showOneTapKey,
          onToggleShowKey = { showOneTapKey = !showOneTapKey },
          isActivating = isActivatingApi,
          activationResult = activationResult,
          hasStoredCredentials =
            geminiApiKey.isNotBlank() ||
              groqApiKey.isNotBlank() ||
              (connectionMode == ConnectionMode.BACKEND_PROXY && proxyBaseUrl.isNotBlank()),
          onApiKeyInputChange = onOneTapApiKeyChange,
          onActivate = { onActivateOneTap(oneTapApiKeyInput) },
          onVerifyConnection = onVerifyConnection,
          onDeactivate = onDeactivateCredentials,
        )

        // Separate Top-Level Google Gemini API Card (Strict Two-API Architecture)
        ProviderConfigAndDiscoveryCard(
          title = "Google Gemini API",
          subtitle = "Responses, Vision, Live Voice, TTS & Paid Image Generation. Google Search Grounding powers live web results.",
          keyLabel = stringResource(R.string.settings_gemini_key_label),
          keyPlaceholder = stringResource(R.string.settings_gemini_key_placeholder),
          apiKey = geminiApiKey,
          showKey = showGeminiKey,
          onToggleShowKey = { showGeminiKey = !showGeminiKey },
          onApiKeyChange = onGeminiApiKeyChange,
          activeModelId = hydrogenBackingModelId,
          isTesting = isTestingGemini,
          report = geminiTestReport,
          discoveredModels = discoveredGeminiModels,
          providerType = ProviderType.GEMINI,
          recommendedQuickSelectIds =
            listOf(
              VerifiedModelCatalog.DEFAULT_HYDROGEN_BACKING_MODEL_ID,
              VerifiedModelCatalog.FLAGSHIP_FLASH_38_ID,
              VerifiedModelCatalog.FAST_FLASH_LITE_31_ID,
              VerifiedModelCatalog.REALTIME_VOICE_38_MODEL_ID,
              VerifiedModelCatalog.TTS_38_FLASH_MODEL_ID,
              VerifiedModelCatalog.DEFAULT_IMAGE_MODEL_ID,
              VerifiedModelCatalog.FLASH_LITE_31_IMAGE_MODEL_ID,
            ),
          keyPortalLabel = "Get Gemini API Key (Google AI Studio)",
          keyPortalUrl = "https://aistudio.google.com/app/apikey",
          keyPortalTestTag = "open_gemini_key_link",
          onSaveKey = {
            if (onSaveSettings()) {
              scope.launch { snackbarHostState.showSnackbar("Google Gemini API key saved") }
            }
          },
          onTestConnection = onTestGeminiConnection,
          onRemoveKey = onRemoveGeminiKey,
          onSelectDiscoveredModel = onSelectDiscoveredGeminiModel,
          keyFieldTestTag = "gemini_api_key_input",
          testButtonTestTag = "test_gemini_connection_button",
          removeKeyButtonTestTag = "remove_gemini_key_button",
        )

        // ElevenLabs Studio Neural Voice Card (API Key + Voice ID -> Activates across entire app)
        ElevenLabsVoiceConfigCard(
          apiKey = elevenLabsApiKey,
          voiceId = elevenLabsVoiceId,
          modelId = elevenLabsModelId,
          voiceName = elevenLabsVoiceName,
          showKey = showElevenLabsKey,
          isTesting = isTestingElevenLabs,
          statusMessage = elevenLabsStatusMessage,
          onToggleShowKey = { showElevenLabsKey = !showElevenLabsKey },
          onApiKeyChange = onElevenLabsApiKeyChange,
          onVoiceIdChange = onElevenLabsVoiceIdChange,
          onModelIdChange = onElevenLabsModelIdChange,
          onVerifyAndActivate = onVerifyAndActivateElevenLabs,
          onOpenVoicePreviewDialog = onOpenElevenLabsPreviewDialog,
          onClearConfig = onClearElevenLabsConfig,
        )

        // Separate Top-Level Groq API Card (Strict Two-API Architecture)
        ProviderConfigAndDiscoveryCard(
          title = "Groq API",
          subtitle = "Dynamic model catalog for fast chat, reasoning, vision, and Whisper audio transcription.",
          keyLabel = stringResource(R.string.settings_groq_key_label),
          keyPlaceholder = stringResource(R.string.settings_groq_key_placeholder),
          apiKey = groqApiKey,
          showKey = showGroqKey,
          onToggleShowKey = { showGroqKey = !showGroqKey },
          onApiKeyChange = onGroqApiKeyChange,
          activeModelId = groqReasoningModelId,
          isTesting = isTestingGroq,
          report = groqTestReport,
          discoveredModels = discoveredGroqModels,
          providerType = ProviderType.GROQ,
          recommendedQuickSelectIds =
            listOf(
              VerifiedModelCatalog.FALLBACK_GROQ_MODEL_ID,
              VerifiedModelCatalog.GROQ_INSTANT_8B_MODEL_ID,
              VerifiedModelCatalog.GROQ_WHISPER_STT_MODEL_ID,
              VerifiedModelCatalog.DEFAULT_GROQ_REASONING_MODEL_ID,
            ),
          keyPortalLabel = "Get Groq API Key (Groq Console)",
          keyPortalUrl = "https://console.groq.com/keys",
          keyPortalTestTag = "open_groq_key_link",
          onSaveKey = {
            if (onSaveSettings()) {
              scope.launch { snackbarHostState.showSnackbar("Groq API key saved") }
            }
          },
          onTestConnection = onTestGroqConnection,
          onRemoveKey = onRemoveGroqKey,
          onSelectDiscoveredModel = onSelectDiscoveredGroqModel,
          keyFieldTestTag = "groq_api_key_input",
          testButtonTestTag = "test_groq_connection_button",
          removeKeyButtonTestTag = "remove_groq_key_button",
        )

        // Centralized Model Manager (Provider, Tier, Availability, Modalities, Endpoints)
        CentralizedModelManagerCard(
          modelManagerState = modelManagerState,
          onSelectRegistryModel = onSelectRegistryModel,
          onRefreshGeminiModels = onTestGeminiConnection,
          onRefreshGroqModels = onTestGroqConnection,
        )

        // Usage, Quota Headers, Cost Estimate & Safety Policy Controls
        UsageAndCostMonitorCard(
          usageSummary = usageDashboardSummary,
          allowAutomaticModelFallback = allowAutomaticModelFallback,
          paidEndpointsAuthorized = paidEndpointsAuthorized,
          onAllowAutomaticModelFallbackChange = onAllowAutomaticModelFallbackChange,
          onPaidEndpointsAuthorizedChange = onPaidEndpointsAuthorizedChange,
          onResetUsageStats = onResetUsageStats,
        )

        // Adaptive Theme Mode Section
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text(
            text = stringResource(R.string.settings_theme_label),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Medium,
          )
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            AppThemeMode.entries.forEach { mode ->
              val selected = mode == themeMode
              FilterChip(
                selected = selected,
                onClick = { onThemeModeChange(mode) },
                label = { Text(mode.label) },
                leadingIcon =
                  if (selected) {
                    {
                      Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                      )
                    }
                  } else null,
                colors =
                  FilterChipDefaults.filterChipColors(
                    selectedContainerColor = colors.activeChipContainer,
                    selectedLabelColor = MaterialTheme.colorScheme.onBackground,
                  ),
                modifier = Modifier.weight(1f).testTag("theme_chip_${mode.name}"),
              )
            }
          }

          Column {
            Text(
              text = "Neon Composer Glow Intensity (${(composerGlowIntensity * 100).toInt()}%)",
              style = MaterialTheme.typography.bodyMedium,
            )
            Slider(
              value = composerGlowIntensity,
              onValueChange = onComposerGlowIntensityChange,
              valueRange = 0.25f..1.0f,
            )
          }
        }

        // Collapsible Advanced Multi-Provider, Model IDs & Proxy Section
        Surface(
          shape = RoundedCornerShape(20.dp),
          color = MaterialTheme.colorScheme.surface,
          tonalElevation = 2.dp,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
              modifier =
                Modifier
                  .fillMaxWidth()
                  .clickable { advancedExpanded = !advancedExpanded }
                  .padding(vertical = 4.dp)
                  .testTag("advanced_settings_toggle"),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = "Advanced Multi-Provider, Models & Proxy",
                  fontFamily = DisplayFontFamily,
                  fontWeight = FontWeight.Medium,
                  fontSize = 17.sp,
                )
                Text(
                  text =
                    if (advancedExpanded) "Tap to collapse detailed configuration"
                    else "Configure secondary keys, custom model IDs, or HTTPS proxy",
                  style = MaterialTheme.typography.labelSmall,
                  color = colors.mutedText,
                )
              }
              Icon(
                imageVector =
                  if (advancedExpanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                contentDescription = if (advancedExpanded) "Collapse advanced settings" else "Expand advanced settings",
                tint = colors.mutedText,
              )
            }

            AnimatedVisibility(visible = advancedExpanded) {
              Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))

                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                  ConnectionMode.entries.forEach { mode ->
                    val selected = mode == connectionMode
                    FilterChip(
                      selected = selected,
                      onClick = { onConnectionModeChange(mode) },
                      label = { Text(mode.label) },
                      colors =
                        FilterChipDefaults.filterChipColors(
                          selectedContainerColor = colors.activeChipContainer,
                          selectedLabelColor = MaterialTheme.colorScheme.onBackground,
                        ),
                      modifier = Modifier.weight(1f),
                    )
                  }
                }

                if (connectionMode == ConnectionMode.BACKEND_PROXY) {
                  OutlinedTextField(
                    value = proxyBaseUrl,
                    onValueChange = onProxyBaseUrlChange,
                    label = { Text("Backend Proxy URL (HTTPS or Debug Emulator)") },
                    placeholder = { Text("https://api.your-proxy.com/ or http://10.0.2.2:8080/") },
                    leadingIcon = { Icon(Icons.Outlined.Cloud, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                    modifier = Modifier.fillMaxWidth().testTag("proxy_url_input"),
                  )
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Column(modifier = Modifier.weight(1f)) {
                      Text("Use Local Emulator Dev Proxy", style = MaterialTheme.typography.bodyMedium)
                      Text(
                        text = "Sets http://10.0.2.2:8080/ (allowed only in debug builds)",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.mutedText,
                      )
                    }
                    Switch(
                      checked = useLocalDevProxy,
                      onCheckedChange = onUseLocalDevProxyChange,
                      modifier = Modifier.testTag("local_dev_proxy_switch"),
                    )
                  }
                }

                OutlinedTextField(
                  value = hydrogenBackingModelId,
                  onValueChange = onHydrogenBackingModelIdChange,
                  label = { Text("Gemini 4 Hydrogen Backing Model ID") },
                  placeholder = { Text(VerifiedModelCatalog.DEFAULT_HYDROGEN_BACKING_MODEL_ID) },
                  leadingIcon = { Icon(Icons.Outlined.Tune, contentDescription = null) },
                  singleLine = true,
                  shape = RoundedCornerShape(14.dp),
                  modifier = Modifier.fillMaxWidth().testTag("hydrogen_model_id_input"),
                )

                OutlinedTextField(
                  value = groqReasoningModelId,
                  onValueChange = onGroqReasoningModelIdChange,
                  label = { Text("Groq Reasoning Model ID") },
                  placeholder = { Text(VerifiedModelCatalog.DEFAULT_GROQ_REASONING_MODEL_ID) },
                  leadingIcon = { Icon(Icons.Outlined.Tune, contentDescription = null) },
                  singleLine = true,
                  shape = RoundedCornerShape(14.dp),
                  modifier = Modifier.fillMaxWidth().testTag("groq_model_id_input"),
                )

                OutlinedTextField(
                  value = imageModelId,
                  onValueChange = onImageModelIdChange,
                  label = { Text("Image Generation & Editing Model ID") },
                  placeholder = { Text(VerifiedModelCatalog.DEFAULT_IMAGE_MODEL_ID) },
                  leadingIcon = { Icon(Icons.Outlined.AutoAwesome, contentDescription = null) },
                  singleLine = true,
                  shape = RoundedCornerShape(14.dp),
                  modifier = Modifier.fillMaxWidth().testTag("image_model_id_input"),
                )

                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Column(modifier = Modifier.weight(1f)) {
                    Text("Backend Python Analytics Sandbox", style = MaterialTheme.typography.bodyLarge)
                    Text(
                      text = "Route heavy dataset tasks to HTTPS /v1/analytics/execute when proxy is active",
                      style = MaterialTheme.typography.labelSmall,
                      color = colors.mutedText,
                    )
                  }
                  Switch(
                    checked = analyticsSandboxEnabled,
                    onCheckedChange = onAnalyticsSandboxEnabledChange,
                  )
                }
              }
            }

            OutlinedButton(
              onClick = {
                onClearTempMediaCache()
                scope.launch {
                  snackbarHostState.showSnackbar("Temporary processed media cache cleared")
                }
              },
              shape = RoundedCornerShape(14.dp),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Icon(Icons.Outlined.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(8.dp))
              Text("Clear Temporary Media Cache")
            }

            OutlinedButton(
              onClick = onOpenPermissionCenter,
              shape = RoundedCornerShape(14.dp),
              modifier = Modifier.fillMaxWidth().testTag("settings_open_permissions_button"),
            ) {
              Icon(Icons.Outlined.Shield, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(8.dp))
              Text("Open Permission & Privacy Center")
            }
          }
        }

        // Multilingual & Voice Preferences
        Surface(
          shape = RoundedCornerShape(20.dp),
          color = MaterialTheme.colorScheme.surface,
          tonalElevation = 2.dp,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Text(
              text = "Language & Voice",
              fontFamily = DisplayFontFamily,
              fontWeight = FontWeight.Medium,
              fontSize = 18.sp,
            )

            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              ResponseLanguage.entries.forEach { lang ->
                val selected = lang == voicePreferences.preferredLanguage
                FilterChip(
                  selected = selected,
                  onClick = { onPreferredLanguageChange(lang) },
                  label = { Text(lang.label) },
                  colors =
                    FilterChipDefaults.filterChipColors(
                      selectedContainerColor = colors.activeChipContainer,
                      selectedLabelColor = MaterialTheme.colorScheme.onBackground,
                    ),
                )
              }
            }

            Text("Voice Gender", style = MaterialTheme.typography.labelLarge)
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              VoiceGender.entries.forEach { gender ->
                FilterChip(
                  selected = gender == voicePreferences.voiceGender,
                  onClick = { onVoiceGenderChange(gender) },
                  label = { Text(gender.label) },
                  modifier = Modifier.weight(1f).testTag("settings_voice_gender_${gender.name}"),
                )
              }
            }

            Spacer(modifier = Modifier.height(6.dp))
            Text("Natural Gemini Voice Preset", style = MaterialTheme.typography.labelLarge)
            val resolvedPreset = voicePreferences.resolveActiveVoicePreset()
            Text(
              text = "Active: ${resolvedPreset.displayLabel} — ${resolvedPreset.subtitle}",
              style = MaterialTheme.typography.labelSmall,
              color = colors.mutedText,
            )
            FlowRow(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              NaturalVoicePreset.entries.forEach { preset ->
                FilterChip(
                  selected = preset == voicePreferences.voicePreset,
                  onClick = { onVoicePresetChange(preset) },
                  label = { Text("${preset.apiVoiceName} • ${preset.gender.label.first()}") },
                  colors =
                    FilterChipDefaults.filterChipColors(
                      selectedContainerColor = colors.activeChipContainer,
                      selectedLabelColor = MaterialTheme.colorScheme.onBackground,
                    ),
                  modifier = Modifier.testTag("settings_voice_preset_${preset.name}"),
                )
              }
            }

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = "Daily Fresh Voice auto-switch",
                  style = MaterialTheme.typography.bodyLarge,
                )
                Text(
                  text = "Automatically rotate natural voices across days & Live sessions",
                  style = MaterialTheme.typography.labelSmall,
                  color = colors.mutedText,
                )
              }
              Switch(
                checked = voicePreferences.autoSwitchVoiceDaily,
                onCheckedChange = onAutoSwitchVoiceDailyChange,
                modifier = Modifier.testTag("settings_auto_switch_voice_switch"),
              )
            }

            OutlinedTextField(
              value = voicePreferences.wakePhrase,
              onValueChange = onWakePhraseChange,
              label = { Text("Custom wake phrase") },
              supportingText = { Text("Used to wake from low-power Standby mode (e.g., Hey Mousomi)") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth().testTag("settings_wake_phrase_input"),
            )

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = "Wake-word Standby mode",
                  style = MaterialTheme.typography.bodyLarge,
                )
                Text(
                  text = "Conserve quota & battery while waiting for your wake phrase",
                  style = MaterialTheme.typography.labelSmall,
                  color = colors.mutedText,
                )
              }
              Switch(
                checked = voicePreferences.wakeStandbyEnabled,
                onCheckedChange = onWakeStandbyChange,
                modifier = Modifier.testTag("settings_wake_standby_switch"),
              )
            }

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = "Activation chime sound",
                  style = MaterialTheme.typography.bodyLarge,
                )
                Text(
                  text = "Play soft confirmation chime when starting Live Voice",
                  style = MaterialTheme.typography.labelSmall,
                  color = colors.mutedText,
                )
              }
              Switch(
                checked = voicePreferences.activationSoundEnabled,
                onCheckedChange = onActivationSoundChange,
              )
            }

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = "Auto-speak responses",
                  style = MaterialTheme.typography.bodyLarge,
                )
                Text(
                  text = "Read completed AI replies aloud via Android TTS",
                  style = MaterialTheme.typography.labelSmall,
                  color = colors.mutedText,
                )
              }
              Switch(
                checked = voicePreferences.autoSpeakResponses,
                onCheckedChange = onAutoSpeakChange,
              )
            }

            Column {
              Text(
                text = "Speech rate: ${"%.2fx".format(voicePreferences.speechRate)}",
                style = MaterialTheme.typography.bodyMedium,
              )
              Slider(
                value = voicePreferences.speechRate.coerceIn(0.7f, 1.5f),
                onValueChange = onSpeechRateChange,
                valueRange = 0.7f..1.5f,
              )
            }

            Column {
              Text(
                text = "Voice pitch: ${"%.2fx".format(voicePreferences.pitch)}",
                style = MaterialTheme.typography.bodyMedium,
              )
              Slider(
                value = voicePreferences.pitch.coerceIn(0.8f, 1.2f),
                onValueChange = onVoicePitchChange,
                valueRange = 0.8f..1.2f,
              )
            }

            Column {
              Text(
                text = "Voice volume: ${(voicePreferences.volume * 100).toInt()}%",
                style = MaterialTheme.typography.bodyMedium,
              )
              Slider(
                value = voicePreferences.volume.coerceIn(0.2f, 1.0f),
                onValueChange = onVoiceVolumeChange,
                valueRange = 0.2f..1.0f,
              )
            }

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = "Auto language detection",
                  style = MaterialTheme.typography.bodyLarge,
                )
                Text(
                  text = "Match Bengali, Hindi, or English TTS voice to reply script automatically",
                  style = MaterialTheme.typography.labelSmall,
                  color = colors.mutedText,
                )
              }
              Switch(
                checked = voicePreferences.autoLanguageDetection,
                onCheckedChange = onAutoLanguageDetectionChange,
              )
            }

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = "Device TTS Voice (${availableTtsVoices.size})",
                style = MaterialTheme.typography.labelLarge,
              )
              TextButton(onClick = onRefreshVoices) {
                Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Refresh")
              }
            }

            if (availableTtsVoices.isNotEmpty()) {
              FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
              ) {
                FilterChip(
                  selected = voicePreferences.preferredVoiceName.isBlank(),
                  onClick = { onPreferredVoiceNameChange("") },
                  label = { Text("Auto Natural") },
                )
                availableTtsVoices.take(8).forEach { opt ->
                  val shortName =
                    "${opt.localeTag} · ${opt.name.substringAfterLast('-').take(12)}"
                  FilterChip(
                    selected = voicePreferences.preferredVoiceName == opt.name,
                    onClick = { onPreferredVoiceNameChange(opt.name) },
                    label = { Text(shortName, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                  )
                }
              }
            } else {
              Text(
                text = "Tap Refresh once Android TTS finishes initializing on your device to list installed voices.",
                style = MaterialTheme.typography.labelSmall,
                color = colors.mutedText,
              )
            }

            OutlinedButton(
              onClick = onPreviewVoice,
              shape = RoundedCornerShape(14.dp),
              modifier = Modifier.fillMaxWidth().testTag("settings_preview_voice_button"),
            ) {
              Icon(Icons.Outlined.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text("Play Voice Preview")
            }

            OutlinedButton(
              onClick = onOpenElevenLabsPreviewDialog,
              shape = RoundedCornerShape(14.dp),
              modifier =
                Modifier
                  .fillMaxWidth()
                  .testTag("settings_voice_section_elevenlabs_preview_button"),
            ) {
              Icon(Icons.Outlined.GraphicEq, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text("Test ElevenLabs Key & Voice ID")
            }

            Text("Speech Synthesis Engine (Gemini Cloud TTS vs Device TTS)", style = MaterialTheme.typography.labelLarge)
            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp),
              modifier = Modifier.fillMaxWidth(),
            ) {
              val ttsChoices =
                listOf("android_tts" to "Local Android TTS") +
                  VerifiedModelCatalog.geminiTtsModelIds.map { it to it }
              ttsChoices.forEach { (id, label) ->
                FilterChip(
                  selected = selectedTtsModelId.equals(id, ignoreCase = true),
                  onClick = { onSelectTtsModel(id) },
                  label = { Text(label) },
                  modifier = Modifier.testTag("tts_engine_chip_$id"),
                )
              }
            }

            Text(
              text = "Select a Gemini TTS model (requires Gemini API key) for studio-grade neural speech, or Local Android TTS for offline playback.",
              style = MaterialTheme.typography.labelSmall,
              color = colors.mutedText,
            )
          }
        }

        // My Memory & Personal Preferences
        Surface(
          shape = RoundedCornerShape(20.dp),
          color = MaterialTheme.colorScheme.surface,
          tonalElevation = 2.dp,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Icon(
                imageVector = Icons.Outlined.Psychology,
                contentDescription = null,
                tint = NeonCyan,
              )
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = stringResource(R.string.my_memory_title),
                  fontFamily = DisplayFontFamily,
                  fontWeight = FontWeight.Medium,
                  fontSize = 18.sp,
                )
                Text(
                  text = "$activeMemoryCount active personal memories (favorite songs, style & preferences)",
                  style = MaterialTheme.typography.bodySmall,
                  color = colors.mutedText,
                )
              }
            }
            OutlinedButton(
              onClick = onOpenMemoryManager,
              shape = RoundedCornerShape(14.dp),
              modifier = Modifier.fillMaxWidth().testTag("settings_open_my_memory_button"),
            ) {
              Icon(Icons.Outlined.Psychology, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(8.dp))
              Text("Manage My Memory & Favorites")
            }
          }
        }

        // Assistant & Wake-Word Readiness
        Surface(
          shape = RoundedCornerShape(20.dp),
          color = MaterialTheme.colorScheme.surface,
          tonalElevation = 2.dp,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Text(
              text = stringResource(R.string.assistant_readiness_title),
              fontFamily = DisplayFontFamily,
              fontWeight = FontWeight.Medium,
              fontSize = 18.sp,
            )
            if (hotwordCapabilityReport != null) {
              val statusColor =
                when (hotwordCapabilityReport.state) {
                  HotwordCapabilityState.HOTWORD_READY,
                  HotwordCapabilityState.DSP_HARDWARE_AVAILABLE -> NeonGreen
                  HotwordCapabilityState.DEFAULT_ASSISTANT_NOT_SELECTED,
                  HotwordCapabilityState.PERMISSION_REQUIRED -> WarmAmber
                  else -> ElectricBlue
                }
              Surface(
                shape = RoundedCornerShape(12.dp),
                color = statusColor.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, statusColor.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth(),
              ) {
                Column(
                  modifier = Modifier.padding(12.dp),
                  verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                  Text(
                    text = hotwordCapabilityReport.state.label,
                    style = MaterialTheme.typography.labelLarge,
                    color = statusColor,
                  )
                  Text(
                    text = hotwordCapabilityReport.runtimeProfile.summaryLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.mutedText,
                  )
                  Text(
                    text = hotwordCapabilityReport.reasonSummary,
                    style = MaterialTheme.typography.bodySmall,
                  )
                  Text(
                    text =
                      "Role: ${if (hotwordCapabilityReport.isRoleHeld) "Held" else "Not Held"} • " +
                        "VoiceInteraction: ${if (hotwordCapabilityReport.isVoiceInteractionActiveService) "Active" else "Inactive"} • " +
                        "ACTION_ASSIST: ${if (hotwordCapabilityReport.isAssistActivityResolved) "Resolved" else "Unavailable"}",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.mutedText,
                  )
                  hotwordCapabilityReport.navigationDiagnostic?.let { navDiag ->
                    Text(
                      text = "Navigation: ${navDiag.navigationMode.displayName}",
                      style = MaterialTheme.typography.labelSmall,
                      color = ElectricBlue,
                    )
                    Text(
                      text = navDiag.primaryTriggerSummary,
                      style = MaterialTheme.typography.bodySmall,
                    )
                    navDiag.userActionHint?.let { hint ->
                      Text(
                        text = hint,
                        style = MaterialTheme.typography.labelSmall,
                        color = WarmAmber,
                      )
                    }
                  }
                }
              }
            } else {
              Text(
                text = "Set Mousomi AI as your Default Digital Assistant for instant corner-swipe or power-key launch without requiring screen overlay permission.",
                style = MaterialTheme.typography.bodySmall,
                color = colors.mutedText,
              )
            }
            Text(
              text = "Galaxy M51 (Android 12 / One UI 4.1): Set 'Swipe from sides and bottom' and enable 'Assistant app' in Display > Navigation bar for diagonal bottom-corner swipe.",
              style = MaterialTheme.typography.labelSmall,
              color = colors.mutedText,
            )
            OutlinedButton(
              onClick = onRequestAssistantRole,
              shape = RoundedCornerShape(14.dp),
              modifier = Modifier.fillMaxWidth().testTag("settings_default_assistant_button"),
            ) {
              Text(
                if (hotwordCapabilityReport?.isDefaultAssistant == true) {
                  "Default Assistant Active (Review Role)"
                } else {
                  "Set as Default Digital Assistant"
                }
              )
            }
            val navContext = LocalContext.current
            OutlinedButton(
              onClick = {
                runCatching { navContext.startActivity(AssistantRoleHelper.createNavigationBarSettingsIntent()) }
              },
              shape = RoundedCornerShape(14.dp),
              modifier = Modifier.fillMaxWidth().testTag("settings_navigation_bar_button"),
            ) {
              Text("Open Display & Navigation Bar Settings")
            }
          }
        }

        // Custom GitHub Export & APK Push Bundle Helper
        GitHubExportBundleCard(
          onNotifyCopied = { msg ->
            scope.launch { snackbarHostState.showSnackbar(msg) }
          },
        )

        if (!settingsErrorMessage.isNullOrBlank()) {
          Surface(
            shape = RoundedCornerShape(14.dp),
            color = Color(0xFF7F1D1D).copy(alpha = 0.35f),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text(
              text = settingsErrorMessage,
              color = Color(0xFFFCA5A5),
              style = MaterialTheme.typography.bodyMedium,
              modifier = Modifier.padding(14.dp),
            )
          }
        }

        Surface(
          shape = RoundedCornerShape(16.dp),
          color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.Top,
          ) {
            Icon(
              imageVector = Icons.Outlined.Info,
              contentDescription = null,
              tint = colors.mutedText,
              modifier = Modifier.size(20.dp),
            )
            Spacer(modifier = Modifier.width(12.dp))
            Text(
              text =
                "Security: API keys are never embedded in the APK or logged. Use HTTPS Backend Proxy mode in production so keys remain exclusively on your server.",
              style = MaterialTheme.typography.bodyMedium,
              color = colors.mutedText,
            )
          }
        }

        Spacer(modifier = Modifier.height(4.dp))

        Button(
          onClick = {
            if (onSaveSettings()) {
              scope.launch {
                snackbarHostState.showSnackbar("Settings saved securely to device DataStore")
              }
            }
          },
          shape = RoundedCornerShape(28.dp),
          colors = ButtonDefaults.buttonColors(containerColor = colors.liveButtonBlue),
          modifier = Modifier.fillMaxWidth().height(54.dp).testTag("save_settings_button"),
        ) {
          Text(
            text = stringResource(R.string.settings_save_button),
            color = Color.White,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Medium,
          )
        }
      }
    }
  }

  if (isElevenLabsPreviewDialogOpen) {
    ElevenLabsVoicePreviewDialog(
      apiKey = elevenLabsApiKey,
      voiceId = elevenLabsVoiceId,
      modelId = elevenLabsModelId,
      voiceName = elevenLabsVoiceName,
      sampleText = elevenLabsPreviewText,
      isPlaying = isElevenLabsPreviewPlaying,
      isVerifying = isTestingElevenLabs,
      voiceRmsNormalized = voiceRmsNormalized,
      statusMessage = elevenLabsPreviewStatus,
      isError = elevenLabsPreviewIsError,
      onSampleTextChange = onUpdateElevenLabsPreviewText,
      onPlaySample = onPlayElevenLabsPreviewSample,
      onStopPlayback = onStopElevenLabsPreview,
      onVerifyAndActivate = onVerifyAndActivateElevenLabs,
      onDismiss = onCloseElevenLabsPreviewDialog,
      onApiKeyChange = onElevenLabsApiKeyChange,
      onVoiceIdChange = onElevenLabsVoiceIdChange,
      onModelIdChange = onElevenLabsModelIdChange,
    )
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OneTapApiActivationCard(
  apiKeyInput: String,
  showKey: Boolean,
  onToggleShowKey: () -> Unit,
  isActivating: Boolean,
  activationResult: OneTapActivationResult,
  hasStoredCredentials: Boolean,
  onApiKeyInputChange: (String) -> Unit,
  onActivate: () -> Unit,
  onVerifyConnection: () -> Unit,
  onDeactivate: () -> Unit,
) {
  val colors = LocalMousomiColors.current
  val statusColor =
    when (activationResult.status) {
      ActivationHealthStatus.ACTIVE -> NeonGreen
      ActivationHealthStatus.PARTIALLY_ACTIVE, ActivationHealthStatus.RATE_LIMITED -> WarmAmber
      ActivationHealthStatus.INVALID_KEY -> Color(0xFFEF4444)
      ActivationHealthStatus.PROVIDER_UNAVAILABLE -> Color(0xFFF97316)
      ActivationHealthStatus.VALIDATING -> NeonCyan
      ActivationHealthStatus.UNCONFIGURED -> colors.mutedText
    }

  Surface(
    shape = RoundedCornerShape(22.dp),
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.2.dp, statusColor.copy(alpha = 0.48f)),
    tonalElevation = 4.dp,
    modifier = Modifier.fillMaxWidth().testTag("one_tap_activation_card"),
  ) {
    Column(
      modifier = Modifier.padding(18.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "One-Tap API Activation",
            fontFamily = DisplayFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 18.sp,
          )
          if (activationResult.detectedProvider != DetectedProviderKind.UNKNOWN ||
            activationResult.maskedKeyHint.isNotBlank()
          ) {
            val subtitle =
              buildString {
                append(activationResult.detectedProvider.label)
                if (activationResult.maskedKeyHint.isNotBlank()) {
                  append(" • ${activationResult.maskedKeyHint}")
                }
              }
            Text(
              text = subtitle,
              style = MaterialTheme.typography.labelMedium,
              color = NeonCyan,
            )
          }
        }
        Surface(
          shape = CircleShape,
          color = statusColor.copy(alpha = 0.16f),
          border = BorderStroke(1.dp, statusColor.copy(alpha = 0.6f)),
          modifier = Modifier.testTag("one_tap_status_badge"),
        ) {
          Text(
            text = activationResult.status.label,
            color = statusColor,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
          )
        }
      }

      Text(
        text = activationResult.statusMessage,
        style = MaterialTheme.typography.bodySmall,
        color = colors.mutedText,
        modifier = Modifier.testTag("one_tap_status_message"),
      )

      OutlinedTextField(
        value = apiKeyInput,
        onValueChange = onApiKeyInputChange,
        label = { Text("API Key (Gemini or Groq)") },
        placeholder = { Text("Paste Gemini (AIza...) or Groq (gsk_...) key") },
        leadingIcon = { Icon(Icons.Outlined.Key, contentDescription = null) },
        trailingIcon = {
          IconButton(
            onClick = onToggleShowKey,
            modifier = Modifier.minimumInteractiveComponentSize(),
          ) {
            Icon(
              imageVector =
                if (showKey) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
              contentDescription = stringResource(R.string.cd_toggle_visibility),
            )
          }
        },
        visualTransformation =
          if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        singleLine = true,
        shape = RoundedCornerShape(14.dp),
        colors =
          OutlinedTextFieldDefaults.colors(
            focusedBorderColor = NeonCyan,
            unfocusedBorderColor = MaterialTheme.colorScheme.outline,
          ),
        modifier = Modifier.fillMaxWidth().testTag("one_tap_api_key_input"),
      )

      Button(
        onClick = onActivate,
        enabled = !isActivating,
        shape = RoundedCornerShape(24.dp),
        colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue),
        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("one_tap_activate_button"),
      ) {
        if (isActivating) {
          CircularProgressIndicator(
            color = Color.White,
            strokeWidth = 2.dp,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(8.dp))
          Text("Verifying…", color = Color.White, fontWeight = FontWeight.Medium)
        } else {
          Icon(Icons.Outlined.AutoAwesome, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(8.dp))
          Text("Activate", color = Color.White, fontWeight = FontWeight.SemiBold)
        }
      }

      if (activationResult.capabilities.isNotEmpty()) {
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier.fillMaxWidth().testTag("one_tap_capabilities_row"),
        ) {
          activationResult.capabilities.forEach { cap ->
            val capTint = if (cap.available) NeonGreen else colors.mutedText
            Surface(
              shape = CircleShape,
              color = capTint.copy(alpha = if (cap.available) 0.14f else 0.08f),
              border = BorderStroke(1.dp, capTint.copy(alpha = 0.4f)),
              modifier = Modifier.testTag("capability_badge_${cap.id}"),
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
              ) {
                if (cap.available) {
                  Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    tint = capTint,
                    modifier = Modifier.size(13.dp),
                  )
                }
                Text(
                  text = cap.label,
                  color = capTint,
                  style = MaterialTheme.typography.labelSmall,
                  fontWeight = FontWeight.Medium,
                )
              }
            }
          }
        }
      }

      if (hasStoredCredentials || activationResult.status != ActivationHealthStatus.UNCONFIGURED) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          OutlinedButton(
            onClick = onVerifyConnection,
            enabled = !isActivating,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.weight(1f).testTag("verify_connection_button"),
          ) {
            Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Verify Connection", maxLines = 1)
          }
          TextButton(
            onClick = onDeactivate,
            enabled = !isActivating,
            modifier = Modifier.testTag("deactivate_api_button"),
          ) {
            Text("Deactivate", color = Color(0xFFFCA5A5))
          }
        }
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProviderConfigAndDiscoveryCard(
  title: String,
  subtitle: String,
  keyLabel: String,
  keyPlaceholder: String,
  apiKey: String,
  showKey: Boolean,
  onToggleShowKey: () -> Unit,
  onApiKeyChange: (String) -> Unit,
  activeModelId: String,
  isTesting: Boolean,
  report: ProviderTestReport?,
  discoveredModels: List<LiveDiscoveredModel>,
  providerType: ProviderType = ProviderType.GEMINI,
  recommendedQuickSelectIds: List<String> = emptyList(),
  keyPortalLabel: String = "",
  keyPortalUrl: String = "",
  keyPortalTestTag: String = "",
  onSaveKey: () -> Unit,
  onTestConnection: () -> Unit,
  onRemoveKey: (() -> Unit)? = null,
  onSelectDiscoveredModel: (String) -> Unit,
  keyFieldTestTag: String,
  testButtonTestTag: String,
  removeKeyButtonTestTag: String = "",
) {
  val colors = LocalMousomiColors.current
  val uriHandler = LocalUriHandler.current
  val healthColor =
    when (report?.health) {
      ProviderConnectionHealth.CONNECTED -> NeonGreen
      ProviderConnectionHealth.RATE_LIMITED,
      ProviderConnectionHealth.QUOTA_EXHAUSTED -> WarmAmber
      ProviderConnectionHealth.AUTHENTICATION_FAILED,
      ProviderConnectionHealth.DISCONNECTED,
      ProviderConnectionHealth.TEMPORARILY_UNAVAILABLE -> Color(0xFFEF4444)
      else -> if (apiKey.isNotBlank()) NeonCyan else colors.mutedText
    }
  val statusLabel =
    when (report?.health) {
      ProviderConnectionHealth.CONNECTED -> "Verified & Active"
      null -> if (apiKey.isNotBlank()) "KEY SAVED" else "NOT CONFIGURED"
      else -> report.health.name.replace('_', ' ')
    }

  Surface(
    shape = RoundedCornerShape(20.dp),
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, healthColor.copy(alpha = 0.42f)),
    tonalElevation = 3.dp,
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(
      modifier = Modifier.padding(18.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = title,
          fontFamily = DisplayFontFamily,
          fontWeight = FontWeight.SemiBold,
          fontSize = 17.sp,
          modifier = Modifier.weight(1f),
        )
        Surface(
          shape = CircleShape,
          color = healthColor.copy(alpha = 0.16f),
          border = BorderStroke(1.dp, healthColor.copy(alpha = 0.5f)),
        ) {
          Text(
            text = statusLabel,
            color = healthColor,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
          )
        }
      }

      Text(
        text = subtitle,
        style = MaterialTheme.typography.bodySmall,
        color = colors.mutedText,
      )

      if (keyPortalUrl.isNotBlank() && keyPortalLabel.isNotBlank()) {
        TextButton(
          onClick = { runCatching { uriHandler.openUri(keyPortalUrl) } },
          modifier = Modifier.testTag(keyPortalTestTag),
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
            contentDescription = null,
            tint = NeonCyan,
            modifier = Modifier.size(16.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = keyPortalLabel,
            color = NeonCyan,
            style = MaterialTheme.typography.labelLarge,
          )
        }
      }

      Text(
        text = "Selected backing model: $activeModelId",
        style = MaterialTheme.typography.labelMedium,
        color = NeonCyan,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )

      OutlinedTextField(
        value = apiKey,
        onValueChange = onApiKeyChange,
        label = { Text(keyLabel) },
        placeholder = { Text(keyPlaceholder) },
        leadingIcon = { Icon(Icons.Outlined.Key, contentDescription = null) },
        trailingIcon = {
          IconButton(
            onClick = onToggleShowKey,
            modifier = Modifier.minimumInteractiveComponentSize(),
          ) {
            Icon(
              imageVector =
                if (showKey) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
              contentDescription = stringResource(R.string.cd_toggle_visibility),
            )
          }
        },
        visualTransformation =
          if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        singleLine = true,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth().testTag(keyFieldTestTag),
      )

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        OutlinedButton(
          onClick = onSaveKey,
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.weight(1f),
        ) {
          Icon(Icons.Outlined.Save, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text("Save Key", maxLines = 1)
        }
        Button(
          onClick = onTestConnection,
          enabled = !isTesting,
          shape = RoundedCornerShape(14.dp),
          colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue),
          modifier = Modifier.weight(1f).testTag(testButtonTestTag),
        ) {
          if (isTesting) {
            CircularProgressIndicator(
              color = Color.White,
              strokeWidth = 2.dp,
              modifier = Modifier.size(16.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text("Testing…", color = Color.White, maxLines = 1)
          } else {
            Icon(Icons.Outlined.Refresh, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Test & Load", color = Color.White, maxLines = 1)
          }
        }
        if (onRemoveKey != null && apiKey.isNotBlank()) {
          IconButton(
            onClick = onRemoveKey,
            modifier =
              Modifier
                .minimumInteractiveComponentSize()
                .let { mod -> if (removeKeyButtonTestTag.isNotBlank()) mod.testTag(removeKeyButtonTestTag) else mod },
          ) {
            Icon(
              imageVector = Icons.Outlined.DeleteOutline,
              contentDescription = "Remove $title key",
              tint = Color(0xFFFCA5A5),
            )
          }
        }
      }

      if (report != null) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
          Text(
            text = report.message,
            style = MaterialTheme.typography.bodySmall,
            color = healthColor,
          )
          val diagParts = buildList {
            report.httpStatusCode?.let { add("HTTP $it") }
            report.rateLimitInfo?.takeIf { it.isNotBlank() }?.let { add(it) }
            report.lastSuccessfulTestAtMs?.let { ts ->
              add("Last OK: ${DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(ts))}")
            }
          }
          if (diagParts.isNotEmpty()) {
            Text(
              text = diagParts.joinToString(" · "),
              style = MaterialTheme.typography.labelSmall,
              color = colors.mutedText,
            )
          }
          if (!report.errorDetail.isNullOrBlank()) {
            Text(
              text = "Error detail: ${report.errorDetail}",
              style = MaterialTheme.typography.labelSmall,
              color = Color(0xFFFCA5A5),
            )
          }
        }
      }

      val quickModels = remember(discoveredModels, recommendedQuickSelectIds) {
        val discoveredById = discoveredModels.associateBy { it.id }
        val mergedIds = (recommendedQuickSelectIds + discoveredModels.map { it.id }).distinct()
        mergedIds.take(18).map { id ->
          discoveredById[id] ?: LiveDiscoveredModel(
            id = id,
            displayName = id,
            provider = providerType,
          )
        }
      }

      if (quickModels.isNotEmpty()) {
        Text(
          text =
            if (discoveredModels.isNotEmpty()) "Live & Verified Models (${quickModels.size}) — tap to select:"
            else "Quick Select Verified Models — tap to select:",
          style = MaterialTheme.typography.labelMedium,
          color = colors.mutedText,
        )
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          quickModels.forEach { model ->
            val selected = model.id == activeModelId
            val caps = buildList {
              if (model.supportsGoogleSearchGrounding) add("Search")
              if (model.supportsNativeBrowserSearch) add("Web")
              if (model.supportsReasoning) add("Reason")
              if (model.supportsVision) add("Vision")
              if (model.supportsAudioInput) add("Audio")
            }.joinToString("·")
            val chipText = if (caps.isNotBlank()) "${model.id} ($caps)" else model.id
            FilterChip(
              selected = selected,
              onClick = { onSelectDiscoveredModel(model.id) },
              label = { Text(chipText, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            )
          }
        }
      }
    }
  }
}

@Composable
private fun GoogleAccountCloudSyncCard(
  authSession: AuthUserSession,
  isSigningIn: Boolean,
  signInError: String?,
  onSignInClick: () -> Unit,
  onSyncNowClick: () -> Unit,
  onSignOutClick: () -> Unit,
) {
  val colors = LocalMousomiColors.current
  val isGoogleSignedIn = authSession.isSignedIn && !authSession.isGuest && authSession.uid.isNotBlank()
  val displayTitle =
    when {
      isGoogleSignedIn && authSession.displayName.isNotBlank() -> authSession.displayName
      authSession.isGuest -> "Guest Mode (Local Only)"
      else -> "Not Signed In"
    }
  val subtitleText =
    when {
      isGoogleSignedIn && !authSession.email.isNullOrBlank() ->
        "${authSession.email} · Firestore Cloud Sync Active"
      isGoogleSignedIn -> "Signed in with Google · Firestore Cloud Sync Active"
      else -> "Sign in with Google to sync conversations, settings, and Firebase AI Logic across devices."
    }
  val initial = displayTitle.firstOrNull()?.uppercaseChar()?.toString() ?: "M"

  Surface(
    shape = RoundedCornerShape(18.dp),
    color = MaterialTheme.colorScheme.surface,
    border =
      BorderStroke(
        width = 1.dp,
        color =
          if (isGoogleSignedIn) NeonGreen.copy(alpha = 0.45f)
          else ElectricBlue.copy(alpha = 0.45f),
      ),
    tonalElevation = 2.dp,
    modifier = Modifier.fillMaxWidth().testTag("settings_google_account_card"),
  ) {
    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Box(
          modifier = Modifier.size(44.dp).clip(CircleShape).background(colors.avatarOrange),
          contentAlignment = Alignment.Center,
        ) {
          val photo = authSession.photoUrl?.takeIf { isGoogleSignedIn && it.isNotBlank() }
          if (photo != null) {
            AsyncImage(
              model = photo,
              contentDescription = "Google account profile picture",
              contentScale = ContentScale.Crop,
              modifier = Modifier.fillMaxSize().clip(CircleShape),
            )
          } else {
            Text(
              text = initial,
              color = Color.White,
              fontFamily = DisplayFontFamily,
              fontWeight = FontWeight.SemiBold,
              fontSize = 18.sp,
            )
          }
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
          Text(
            text = displayTitle,
            fontFamily = DisplayFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 16.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text = subtitleText,
            style = MaterialTheme.typography.labelSmall,
            color = if (isGoogleSignedIn) NeonGreen else colors.mutedText,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }

      if (!signInError.isNullOrBlank()) {
        Text(
          text = signInError,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.error,
          modifier = Modifier.testTag("settings_google_signin_error"),
        )
      }

      if (isGoogleSignedIn) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          OutlinedButton(
            onClick = onSyncNowClick,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.weight(1f).height(48.dp).testTag("settings_sync_cloud_now_button"),
          ) {
            Icon(Icons.Outlined.Cloud, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Sync Now", maxLines = 1)
          }
          OutlinedButton(
            onClick = onSignOutClick,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.6f)),
            modifier = Modifier.weight(1f).height(48.dp).testTag("settings_google_sign_out_button"),
          ) {
            Text(
              text = "Sign Out",
              color = MaterialTheme.colorScheme.error,
              maxLines = 1,
            )
          }
        }
      } else {
        Button(
          onClick = onSignInClick,
          enabled = !isSigningIn,
          shape = RoundedCornerShape(14.dp),
          colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue),
          modifier = Modifier.fillMaxWidth().height(48.dp).testTag("settings_google_sign_in_button"),
        ) {
          if (isSigningIn) {
            CircularProgressIndicator(
              color = Color.White,
              strokeWidth = 2.dp,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text("Signing in with Google…", color = Color.White)
          } else {
            Icon(Icons.Outlined.Cloud, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("Sign in with Google", color = Color.White, fontWeight = FontWeight.SemiBold)
          }
        }
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ElevenLabsVoiceConfigCard(
  apiKey: String,
  voiceId: String,
  modelId: String,
  voiceName: String,
  showKey: Boolean,
  isTesting: Boolean,
  statusMessage: String?,
  onToggleShowKey: () -> Unit,
  onApiKeyChange: (String) -> Unit,
  onVoiceIdChange: (String) -> Unit,
  onModelIdChange: (String) -> Unit,
  onVerifyAndActivate: () -> Unit,
  onOpenVoicePreviewDialog: () -> Unit,
  onClearConfig: () -> Unit,
) {
  val colors = LocalMousomiColors.current
  val uriHandler = LocalUriHandler.current
  val isActive = apiKey.isNotBlank() && voiceId.isNotBlank()
  val modelOptions =
    listOf(
      "eleven_multilingual_v2" to "Multilingual v2 (Best BN + EN)",
      "eleven_flash_v2_5" to "Flash v2.5 (Ultra Low Latency)",
      "eleven_turbo_v2_5" to "Turbo v2.5 (Fast & Expressive)",
    )

  Surface(
    shape = RoundedCornerShape(20.dp),
    color = MaterialTheme.colorScheme.surface,
    tonalElevation = 2.dp,
    border =
      BorderStroke(
        width = 1.dp,
        color = if (isActive) NeonGreen.copy(alpha = 0.55f) else NeonCyan.copy(alpha = 0.28f),
      ),
    modifier = Modifier.fillMaxWidth().testTag("elevenlabs_voice_config_card"),
  ) {
    Column(
      modifier = Modifier.padding(18.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
          Text(
            text = "ElevenLabs Studio Voice",
            fontFamily = DisplayFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 18.sp,
          )
          Text(
            text = "Enter your ElevenLabs API Key + Voice ID to activate lifelike, zero-robotic voice across Live mode, Chat, Floating Orb, Phone Finder, and SOS.",
            style = MaterialTheme.typography.bodySmall,
            color = colors.mutedText,
          )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Surface(
          shape = RoundedCornerShape(50),
          color = if (isActive) NeonGreen.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceVariant,
          border =
            BorderStroke(
              1.dp,
              if (isActive) NeonGreen.copy(alpha = 0.6f) else MaterialTheme.colorScheme.outlineVariant,
            ),
        ) {
          Text(
            text = if (isActive) "ACTIVE" else "NOT SET",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = if (isActive) NeonGreen else colors.mutedText,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
          )
        }
      }

      if (isActive && voiceName.isNotBlank()) {
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = NeonGreen.copy(alpha = 0.1f),
          border = BorderStroke(1.dp, NeonGreen.copy(alpha = 0.35f)),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(
              imageVector = Icons.Rounded.Check,
              contentDescription = null,
              tint = NeonGreen,
              modifier = Modifier.size(16.dp),
            )
            Text(
              text = "Active Voice: $voiceName (ID: ${voiceId.take(12)}${if (voiceId.length > 12) "…" else ""})",
              style = MaterialTheme.typography.labelMedium,
              color = NeonGreen,
              fontWeight = FontWeight.Medium,
            )
          }
        }
      }

      OutlinedTextField(
        value = apiKey,
        onValueChange = onApiKeyChange,
        label = { Text("ElevenLabs API Key") },
        placeholder = { Text("sk_...") },
        singleLine = true,
        leadingIcon = { Icon(Icons.Outlined.Key, contentDescription = null) },
        visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
        trailingIcon = {
          IconButton(onClick = onToggleShowKey) {
            Icon(
              imageVector = if (showKey) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
              contentDescription = if (showKey) "Hide ElevenLabs API key" else "Show ElevenLabs API key",
            )
          }
        },
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth().testTag("settings_elevenlabs_api_key_input"),
      )

      OutlinedTextField(
        value = voiceId,
        onValueChange = onVoiceIdChange,
        label = { Text("ElevenLabs Voice ID") },
        placeholder = { Text("e.g. EXAVITQu4vr4xnSDxMaL") },
        singleLine = true,
        leadingIcon = { Icon(Icons.Outlined.AutoAwesome, contentDescription = null) },
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth().testTag("settings_elevenlabs_voice_id_input"),
      )

      Text(
        text = "Voice Synthesis Model",
        style = MaterialTheme.typography.labelLarge,
      )
      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        modelOptions.forEach { (id, label) ->
          FilterChip(
            selected = modelId.equals(id, ignoreCase = true),
            onClick = { onModelIdChange(id) },
            label = { Text(label) },
            colors =
              FilterChipDefaults.filterChipColors(
                selectedContainerColor = colors.activeChipContainer,
                selectedLabelColor = MaterialTheme.colorScheme.onBackground,
              ),
            modifier = Modifier.testTag("settings_elevenlabs_model_$id"),
          )
        }
      }

      if (!statusMessage.isNullOrBlank()) {
        val isSuccess =
          statusMessage.startsWith("Activated", ignoreCase = true)
        Text(
          text = statusMessage,
          style = MaterialTheme.typography.bodySmall,
          color = if (isSuccess) NeonGreen else WarmAmber,
          modifier = Modifier.testTag("settings_elevenlabs_status_text"),
        )
      }

      Button(
        onClick = onVerifyAndActivate,
        enabled = !isTesting && apiKey.isNotBlank() && voiceId.isNotBlank(),
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue),
        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("settings_activate_elevenlabs_button"),
      ) {
        if (isTesting) {
          CircularProgressIndicator(
            color = Color.White,
            strokeWidth = 2.dp,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(8.dp))
          Text("Verifying & Activating…", color = Color.White, fontWeight = FontWeight.SemiBold)
        } else {
          Icon(Icons.Rounded.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(8.dp))
          Text("Verify & Activate ElevenLabs Voice", color = Color.White, fontWeight = FontWeight.SemiBold)
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        OutlinedButton(
          onClick = onOpenVoicePreviewDialog,
          enabled = !isTesting,
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.weight(1f).height(48.dp).testTag("settings_preview_elevenlabs_button"),
        ) {
          Icon(Icons.Outlined.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text("Voice Preview", maxLines = 1)
        }
        if (isActive) {
          OutlinedButton(
            onClick = onClearConfig,
            enabled = !isTesting,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.6f)),
            modifier = Modifier.weight(1f).height(48.dp).testTag("settings_clear_elevenlabs_button"),
          ) {
            Icon(
              Icons.Outlined.DeleteOutline,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.error,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text("Clear", color = MaterialTheme.colorScheme.error, maxLines = 1)
          }
        }
      }

      TextButton(
        onClick = {
          runCatching { uriHandler.openUri("https://elevenlabs.io/app/voice-library") }
        },
        modifier = Modifier.testTag("settings_open_elevenlabs_portal"),
      ) {
        Text("Get API Key & Voice ID on ElevenLabs", color = NeonCyan)
        Spacer(modifier = Modifier.width(4.dp))
        Icon(
          Icons.AutoMirrored.Rounded.OpenInNew,
          contentDescription = null,
          tint = NeonCyan,
          modifier = Modifier.size(15.dp),
        )
      }
    }
  }
}

private tailrec fun Context.findSettingsActivity(): Activity? =
  when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findSettingsActivity()
    else -> null
  }
