package com.example.ui.screens

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ScreenShare
import androidx.compose.material.icons.outlined.Navigation
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.core.edge.EdgeLightStateMapper
import com.example.core.screen.ScreenRecordingManager
import com.example.core.screen.ScreenRecordingPhase
import com.example.core.voice.VoiceState
import com.example.domain.model.MemoryCategory
import com.example.domain.model.OperatingMode
import com.example.domain.model.ScreenShareStatus
import com.example.service.LiveVoiceSessionService
import com.example.service.MousomiOverlayService
import com.example.ui.components.AndroidBridgeExportSheet
import com.example.ui.components.ChatMessagesList
import com.example.ui.components.CompactImageEditorSheet
import com.example.ui.components.DrawingAnnotationOverlay
import com.example.ui.components.EmergencySosSheet
import com.example.ui.components.GeminiTopBar
import com.example.ui.components.GeminiWelcomeCanvas
import com.example.ui.components.InAppFloatingOrbOverlay
import com.example.ui.components.LiveJourneyGuideSheet
import com.example.ui.components.MiniAppStudioSheet
import com.example.ui.components.NeonChatComposer
import com.example.ui.components.PhoneFinderBeaconOverlay
import com.example.ui.components.ScreenSelectionOverlay
import com.example.ui.components.ScreenTorchFallbackOverlay
import com.example.ui.components.SoundFixWizardDialog
import com.example.ui.components.YouTubeMusicQueueSheet
import com.example.ui.components.geminiBackgroundGlow
import com.example.ui.model.InputMode
import com.example.ui.model.MousomiUiState
import com.example.ui.model.SuggestionItem
import com.example.ui.theme.WarmAmber
import com.example.ui.viewmodel.MousomiViewModel
import java.util.Calendar
import kotlinx.coroutines.launch

@Composable
fun MainChatScreen(
  uiState: MousomiUiState,
  suggestions: List<SuggestionItem>,
  viewModel: MousomiViewModel,
  onNavigateToSettings: () -> Unit,
  onNavigateToControlCenter: () -> Unit = {},
  onNavigateToPermissions: () -> Unit = {},
  onRequestStartScreenShare: () -> Unit = {},
  onStopScreenShare: () -> Unit = {},
  onRequestStartScreenSelection: () -> Unit = {},
  onRequestStartScreenRecording: () -> Unit = {},
  onStopScreenRecording: () -> Unit = {},
  onCancelScreenRecording: () -> Unit = {},
  onNavigateToAssistantHub: (Int) -> Unit = {},
  onNavigateToLens: () -> Unit = {},
  onNavigateToImageStudio: () -> Unit = {},
) {
  val context = LocalContext.current
  val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
  val coroutineScope = rememberCoroutineScope()
  val snackbarHostState = remember { SnackbarHostState() }
  val composerFocusRequester = remember { FocusRequester() }
  val keyboardController = LocalSoftwareKeyboardController.current
  var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }

  LaunchedEffect(uiState.pendingNavigateToLens) {
    if (uiState.pendingNavigateToLens) {
      viewModel.onConsumeNavigateToLens()
      onNavigateToLens()
    }
  }

  LaunchedEffect(uiState.pendingNavigateToImageStudio) {
    if (uiState.pendingNavigateToImageStudio) {
      viewModel.onConsumeNavigateToImageStudio()
      onNavigateToImageStudio()
    }
  }

  LaunchedEffect(uiState.pendingStartScreenSelection) {
    if (uiState.pendingStartScreenSelection) {
      viewModel.onConsumePendingStartScreenSelection()
      onRequestStartScreenSelection()
    }
  }

  LaunchedEffect(uiState.shouldRequestComposerFocus) {
    if (uiState.shouldRequestComposerFocus) {
      runCatching { composerFocusRequester.requestFocus() }
      keyboardController?.show()
      viewModel.onConsumeComposerFocusRequest()
    }
  }

  LaunchedEffect(uiState.statusToastMessage, uiState.isGeminiLiveOpen) {
    val msg = uiState.statusToastMessage
    if (!msg.isNullOrBlank()) {
      if (!uiState.isGeminiLiveOpen) {
        snackbarHostState.showSnackbar(msg)
      }
      viewModel.onClearStatusToast()
    }
  }

  val locationPermissionLauncher =
    rememberLauncherForActivityResult(
      contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
      val granted =
        grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
          grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
      viewModel.onJourneyLocationPermissionResult(granted)
    }

  val photoPickerLauncher =
    rememberLauncherForActivityResult(
      contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
      if (uri != null) {
        viewModel.onAttachPickedPhoto(uri.toString())
      }
    }

  val multiPhotoPickerLauncher =
    rememberLauncherForActivityResult(
      contract = ActivityResultContracts.PickMultipleVisualMedia(4)
    ) { uris ->
      if (uris.isNotEmpty()) {
        viewModel.onAttachPickedPhotos(uris.map { it.toString() })
      }
    }

  val videoPickerLauncher =
    rememberLauncherForActivityResult(
      contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
      if (uri != null) {
        viewModel.onAttachPickedVideo(uri.toString())
      }
    }

  val audioPickerLauncher =
    rememberLauncherForActivityResult(
      contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
      if (uri != null) {
        viewModel.onAttachPickedAudio(uri.toString())
      }
    }

  val pickContactLauncher =
    rememberLauncherForActivityResult(
      contract = ActivityResultContracts.PickContact()
    ) { uri ->
      if (uri != null) {
        viewModel.onPickedContactUri(uri)
      }
    }

  val contactsPermissionLauncher =
    rememberLauncherForActivityResult(
      contract = ActivityResultContracts.RequestPermission()
    ) { _ ->
      viewModel.onReResolvePendingContactAction()
    }

  val documentPickerLauncher =
    rememberLauncherForActivityResult(
      contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
      if (uris.isNotEmpty()) {
        viewModel.onAttachPickedDocuments(uris.map { it.toString() })
      }
    }

  val takePictureLauncher =
    rememberLauncherForActivityResult(
      contract = ActivityResultContracts.TakePicture()
    ) { success ->
      val uri = pendingCameraUri
      pendingCameraUri = null
      if (success && uri != null) {
        viewModel.onAttachPickedPhoto(uri.toString())
      }
    }

  val launchCameraFlow: () -> Unit = {
    val uri = viewModel.createCameraCaptureTempUri(context)
    if (uri != null) {
      pendingCameraUri = uri
      takePictureLauncher.launch(uri)
    }
  }

  val cameraPermissionLauncher =
    rememberLauncherForActivityResult(
      contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
      viewModel.onRefreshPermissions()
      if (granted) {
        launchCameraFlow()
      } else {
        coroutineScope.launch {
          snackbarHostState.showSnackbar("Camera permission denied. Enable it in Permissions & Privacy.")
        }
      }
    }

  val onRequestCameraCapture: () -> Unit = {
    val granted =
      ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
        PackageManager.PERMISSION_GRANTED
    if (granted) {
      launchCameraFlow()
    } else {
      cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
    }
  }

  val audioPermissionLauncher =
    rememberLauncherForActivityResult(
      contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
      viewModel.onAudioPermissionResult(granted)
    }

  val currentHour = remember { Calendar.getInstance().get(Calendar.HOUR_OF_DAY) }
  val edgeParams =
    EdgeLightStateMapper.resolve(
      config = uiState.edgeLightConfig,
      responseState = uiState.responseState,
      voiceState = uiState.voiceState,
      voiceRmsNormalized = uiState.voiceRmsNormalized,
      screenShareStatus = uiState.screenShareStatus,
      screenSharePulseActive = uiState.screenSharePulseActive,
      notificationAlertActive = uiState.notificationPulseActive,
      isSystemPowerSave = uiState.isSystemPowerSave,
      currentHour = currentHour,
      assistantSessionPhase = uiState.assistantSessionPhase,
      edgeActivationSignal = uiState.edgeActivationSignal,
      allowIdleAmbient = false,
      isNavigationActive = uiState.accessibilityState.isWorkflowRunning || uiState.isGeminiLiveOpen || uiState.isDrawingOverlayOpen,
    )

  ModalNavigationDrawer(
    drawerState = drawerState,
    gesturesEnabled =
      !uiState.isGeminiLiveOpen &&
        !uiState.isDrawingOverlayOpen &&
        !uiState.screenSelectionState.isActive &&
        uiState.activeImageEditState == null,
    drawerContent = {
      MousomiDrawerContent(
        conversations = uiState.conversations,
        activeConversationId = uiState.activeConversationId,
        onSelectConversation = { id ->
          viewModel.onSelectConversation(id)
          coroutineScope.launch { drawerState.close() }
        },
        onDeleteConversation = viewModel::onDeleteConversation,
        onRenameConversation = viewModel::onRenameConversation,
        onNewChat = {
          viewModel.onNewChat()
          coroutineScope.launch { drawerState.close() }
        },
        onPreviewChatBubbles = {
          viewModel.onLoadSampleConversation()
          coroutineScope.launch { drawerState.close() }
        },
        onOpenSettings = {
          coroutineScope.launch { drawerState.close() }
          onNavigateToSettings()
        },
        onOpenControlCenter = {
          coroutineScope.launch { drawerState.close() }
          onNavigateToControlCenter()
        },
        onOpenPermissions = {
          coroutineScope.launch { drawerState.close() }
          onNavigateToPermissions()
        },
        isEmergencyActive = uiState.isAnyLiveSessionActive,
        onTriggerEmergencyStop = {
          coroutineScope.launch { drawerState.close() }
          viewModel.onTriggerEmergencyStop()
        },
        onOpenAssistantHub = {
          coroutineScope.launch { drawerState.close() }
          viewModel.onSetRequestedHubTab(0)
          onNavigateToAssistantHub(0)
        },
        onOpenLens = {
          coroutineScope.launch { drawerState.close() }
          onNavigateToLens()
        },
        onOpenAndroidBridge = {
          coroutineScope.launch { drawerState.close() }
          viewModel.onToggleAndroidBridgeExport(true)
        },
        onOpenLive = {
          coroutineScope.launch { drawerState.close() }
          val hasMic =
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
              PackageManager.PERMISSION_GRANTED
          if (hasMic) {
            viewModel.onToggleGeminiLive(true)
          } else {
            viewModel.onRequestPendingLiveAfterPermission()
            audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
          }
        },
        isFloatingOverlayEnabled =
          uiState.floatingOrbConfig.enabled && uiState.floatingOrbConfig.inAppPreviewVisible,
        onToggleFloatingOverlay = {
          coroutineScope.launch { drawerState.close() }
          val currentlyActive =
            uiState.floatingOrbConfig.enabled && uiState.floatingOrbConfig.inAppPreviewVisible
          val nextEnable = !currentlyActive
          viewModel.onToggleHomepageFloatingOverlay(nextEnable)
          if (nextEnable && Settings.canDrawOverlays(context)) {
            runCatching {
              ContextCompat.startForegroundService(
                context,
                MousomiOverlayService.buildStartFloatingLiveIntent(context),
              )
            }
          } else if (!nextEnable) {
            runCatching {
              context.stopService(Intent(context, MousomiOverlayService::class.java))
            }
          }
        },
        isWakeStandbyActive = uiState.isWakeStandbyActive,
        wakePhrase = uiState.voicePreferences.wakePhrase,
        onToggleWakeStandby = {
          coroutineScope.launch { drawerState.close() }
          val hasMic =
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
              PackageManager.PERMISSION_GRANTED
          if (!uiState.isWakeStandbyActive && !hasMic) {
            audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
          }
          viewModel.onToggleWakeStandby()
        },
        onStartPhoneFinder = {
          coroutineScope.launch { drawerState.close() }
          viewModel.onStartPhoneFinder()
        },
        onOpenYouTubeQueue = {
          coroutineScope.launch { drawerState.close() }
          viewModel.onToggleYouTubeQueue(true)
        },
        onOpenJourneyGuide = {
          coroutineScope.launch { drawerState.close() }
          viewModel.onToggleJourneyGuideSheet(true)
        },
        onOpenMiniAppStudio = {
          coroutineScope.launch { drawerState.close() }
          viewModel.onToggleMiniAppStudio(true)
        },
        onOpenEmergencySos = {
          coroutineScope.launch { drawerState.close() }
          viewModel.onToggleEmergencySos(true)
        },
      )
    },
  ) {
    Box(modifier = Modifier.fillMaxSize().geminiBackgroundGlow()) {
      Scaffold(
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = {
          SnackbarHost(
            hostState = snackbarHostState,
            modifier =
              Modifier.windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime)),
          )
        },
        modifier = Modifier.fillMaxSize(),
      ) { _ ->
        Column(
          modifier = Modifier.fillMaxSize(),
          horizontalAlignment = Alignment.CenterHorizontally,
        ) {
          GeminiTopBar(
            selectedModel = uiState.selectedModel,
            onOpenDrawer = { coroutineScope.launch { drawerState.open() } },
            onOpenModelSelector = { viewModel.onToggleModelMenu(true) },
            onNewChat = viewModel::onNewChat,
            onOpenProfile = { viewModel.onToggleProfileDialog(true) },
            isEmergencyActive = uiState.isAnyLiveSessionActive,
            onEmergencyStop = viewModel::onTriggerEmergencyStop,
            onOpenPermissions = onNavigateToPermissions,
            onOpenLens = onNavigateToLens,
            resolvedAutoModelName = uiState.resolvedAutoModelName,
            authSession = uiState.authSession,
            operatingMode = uiState.operatingMode,
            onSelectOperatingMode = viewModel::onSelectOperatingMode,
            onOpenImageStudio = onNavigateToImageStudio,
            onOpenSettings = onNavigateToSettings,
            hydrogenBackingModelId = uiState.hydrogenBackingModelId,
            onSelectTopBarVariant = viewModel::onSelectTopBarVariant,
            modifier = Modifier.widthIn(max = 760.dp),
          )

          Box(
            modifier = Modifier.weight(1f).fillMaxWidth().widthIn(max = 760.dp),
            contentAlignment = Alignment.Center,
          ) {
            Crossfade(
              targetState = uiState.messages.isEmpty(),
              label = "welcome_or_chat_list",
            ) { isWelcome ->
              if (isWelcome) {
                val activeVoicePreset = uiState.voicePreferences.resolveActiveVoicePreset()
                val voiceBadgeLabel =
                  if (uiState.voicePreferences.autoSwitchVoiceDaily) {
                    "${activeVoicePreset.apiVoiceName} • Auto"
                  } else {
                    activeVoicePreset.apiVoiceName
                  }
                val isHomeOverlayActive =
                  uiState.floatingOrbConfig.enabled && uiState.floatingOrbConfig.inAppPreviewVisible
                GeminiWelcomeCanvas(
                  suggestions = suggestions,
                  recentConversations = uiState.conversations,
                  onSelectConversation = viewModel::onSelectConversation,
                  authSession = uiState.authSession,
                  isFloatingOverlayEnabled = isHomeOverlayActive,
                  activeVoicePresetLabel = voiceBadgeLabel,
                  isWakeStandbyActive = uiState.isWakeStandbyActive,
                  wakePhrase = uiState.voicePreferences.wakePhrase,
                  onStartLiveClick = {
                    val hasMic =
                      ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                        PackageManager.PERMISSION_GRANTED
                    if (hasMic) {
                      viewModel.onToggleGeminiLive(true)
                    } else {
                      viewModel.onRequestPendingLiveAfterPermission()
                      audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    }
                  },
                  onToggleFloatingOverlayClick = {
                    val nextEnable = !isHomeOverlayActive
                    viewModel.onToggleHomepageFloatingOverlay(nextEnable)
                    if (nextEnable && Settings.canDrawOverlays(context)) {
                      runCatching {
                        ContextCompat.startForegroundService(
                          context,
                          MousomiOverlayService.buildStartFloatingLiveIntent(context),
                        )
                      }
                    } else if (!nextEnable) {
                      runCatching {
                        context.stopService(Intent(context, MousomiOverlayService::class.java))
                      }
                    }
                  },
                  onToggleWakeStandbyClick = { viewModel.onToggleWakeStandby() },
                  onOpenYouTubeQueueClick = { viewModel.onToggleYouTubeQueue(true) },
                  onStartPhoneFinderClick = { viewModel.onStartPhoneFinder() },
                  onOpenEmergencySosClick = { viewModel.onToggleEmergencySos(true) },
                  onOpenMiniAppStudioClick = { viewModel.onToggleMiniAppStudio(true) },
                  onQuickActionClick = { action ->
                    when (action) {
                      "analyze_image" ->
                        photoPickerLauncher.launch(
                          PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                      "upload_document" ->
                        documentPickerLauncher.launch(
                          arrayOf(
                            "application/pdf",
                            "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                            "text/csv",
                            "text/plain",
                            "application/json",
                          )
                        )
                      else -> viewModel.onSelectContextualAction(action)
                    }
                  },
                  onSuggestionClick = { item -> viewModel.onSelectSuggestion(item.promptText) },
                )
              } else {
                ChatMessagesList(
                  messages = uiState.messages,
                  responseState = uiState.responseState,
                  voiceState = uiState.voiceState,
                  imageVersionsMap = uiState.imageVersionsByRoot,
                  onOpenSettings = onNavigateToSettings,
                  onEditUserMessage = viewModel::onBeginEditMessage,
                  onRegenerateMessage = viewModel::onRegenerateFromMessage,
                  onSpeakMessage = viewModel::onSpeakMessage,
                  onStopSpeaking = viewModel::onStopSpeaking,
                  onSaveImage = viewModel::onSaveGeneratedImage,
                  onShareImage = { img -> viewModel.onShareGeneratedImage(context, img) },
                  onEditImage = viewModel::onStartEditGeneratedImage,
                  onSelectRegion = viewModel::onSelectRegionForGeneratedImage,
                  onAskAboutImage = viewModel::onAskAboutGeneratedImage,
                  onRegenerateImage = viewModel::onRegenerateGeneratedImage,
                  onApproveOrResumeTask = viewModel::onApproveOrResumeTask,
                  onPauseTask = viewModel::onPauseTask,
                  onRetryTask = viewModel::onRetryTask,
                  onCancelTask = viewModel::onCancelTask,
                  onOpenAssistantHub = { onNavigateToAssistantHub(0) },
                  onSaveVideo = viewModel::onSaveGeneratedVideo,
                  onShareVideo = { vid -> viewModel.onShareGeneratedVideo(context, vid) },
                  onSaveMusic = viewModel::onSaveGeneratedMusic,
                  onShareMusic = { mus -> viewModel.onShareGeneratedMusic(context, mus) },
                  onFollowUpSuggestionClick = viewModel::onFollowUpSuggestionClick,
                  researchActivity = uiState.researchActivity,
                )
              }
            }
          }

          NeonChatComposer(
            composerState = uiState.neonComposerState,
            glowIntensity = uiState.composerGlowIntensity,
            reducedMotion = uiState.edgeLightConfig.reducedMotion,
            inputMode = uiState.inputMode,
            inputText = uiState.inputText,
            pendingAttachments = uiState.pendingAttachments,
            hasImageContext = uiState.hasImageContext,
            activeEditTarget = uiState.activeEditTarget,
            isGenerating = uiState.isGenerating,
            isEditingMessage = uiState.editingMessageId != null,
            showDragHandle = uiState.messages.isNotEmpty(),
            operatingMode = uiState.operatingMode,
            onSelectOperatingMode = viewModel::onSelectOperatingMode,
            onOpenImageStudio = { viewModel.onSelectContextualAction("open_image_tools") },
            onSelectMode = viewModel::onSelectMode,
            onInputChanged = viewModel::onInputChanged,
            onOpenAttachments = { viewModel.onToggleAttachmentSheet(true) },
            onOpenCameraCapture = onRequestCameraCapture,
            onRemoveAttachment = viewModel::onRemovePendingAttachment,
            onCancelEditImageTarget = viewModel::onCancelEditImageTarget,
            onCancelEditing = viewModel::onCancelEditing,
            onVoiceClick = {
              val granted =
                ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                  PackageManager.PERMISSION_GRANTED
              if (granted) {
                viewModel.onAudioPermissionResult(true)
              } else {
                audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
              }
            },
            onLiveClick = {
              val granted =
                ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                  PackageManager.PERMISSION_GRANTED
              if (granted) {
                if (Settings.canDrawOverlays(context)) {
                  ContextCompat.startForegroundService(
                    context,
                    MousomiOverlayService.buildStartFloatingLiveIntent(context),
                  )
                  ContextCompat.startForegroundService(
                    context,
                    LiveVoiceSessionService.buildStartIntent(context),
                  )
                  viewModel.onSetFloatingLiveModeActive(true)
                  context.findActivity()?.moveTaskToBack(true)
                } else {
                  viewModel.onToggleGeminiLive(true)
                }
              } else {
                viewModel.onRequestPendingLiveAfterPermission()
                audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
              }
            },
            onSendClick = viewModel::onSendMessage,
            onStopGeneration = viewModel::onStopGeneration,
            onContextualAction = viewModel::onSelectContextualAction,
            attachedVisualsByUri = uiState.attachedVisualsByUri,
            onEditImagesClick = { viewModel.onOpenCompactImageEditor() },
            composerFocusRequester = composerFocusRequester,
            voiceRmsNormalized = uiState.voiceRmsNormalized,
            isVoiceListening = uiState.voiceState is VoiceState.Listening,
            isInlineDictationActive = uiState.isInlineDictationSessionActive,
            isInlineDictationPaused = uiState.isInlineDictationPaused,
            inlineDictationError = uiState.inlineDictationError,
            onPauseVoiceDictation = viewModel::onPauseInlineDictation,
            onStopVoiceDictation = viewModel::onStopInlineDictation,
            onRetryVoiceDictation = viewModel::onRetryInlineDictation,
            isContinuousDictationMode = uiState.isContinuousDictationMode,
            continuousDictationTurns = uiState.continuousDictationTurns,
            cleanGeminiHomeStyle = true,
            showModePillsStrip =
              uiState.messages.isNotEmpty() || uiState.operatingMode != OperatingMode.NORMAL_CHAT,
            showTalkLivePill = uiState.messages.isEmpty(),
            placeholderOverride =
              if (uiState.messages.isNotEmpty()) stringResource(R.string.input_placeholder_ask_anything)
              else null,
            modifier = Modifier.widthIn(max = 760.dp),
          )
        }
      }

      if (uiState.screenShareStatus != ScreenShareStatus.STOPPED) {
        Surface(
          shape = CircleShape,
          color = Color(0xFF0E172A).copy(alpha = 0.94f),
          border = BorderStroke(1.dp, Color(0xFF38BDF8).copy(alpha = 0.45f)),
          modifier =
            Modifier
              .align(Alignment.TopCenter)
              .statusBarsPadding()
              .padding(top = 58.dp)
              .testTag("screen_share_active_pill"),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(Icons.AutoMirrored.Outlined.ScreenShare, contentDescription = null, tint = Color(0xFF38BDF8))
            Text(
              text = "${uiState.screenShareStatus.label} (${uiState.capturedScreenFrames.size})",
              color = Color.White,
              fontSize = 12.sp,
            )
            TextButton(onClick = onStopScreenShare) {
              Text("Stop", color = Color(0xFFF87171))
            }
          }
        }
      }

      if (uiState.screenRecordingState.phase != ScreenRecordingPhase.IDLE) {
        val recState = uiState.screenRecordingState
        Surface(
          shape = RoundedCornerShape(18.dp),
          color = Color(0xFF10172A).copy(alpha = 0.95f),
          border =
            BorderStroke(
              1.dp,
              if (recState.phase == ScreenRecordingPhase.RECORDING) Color(0xFFEF4444)
              else Color(0xFF38BDF8).copy(alpha = 0.6f),
            ),
          modifier =
            Modifier
              .align(Alignment.TopCenter)
              .statusBarsPadding()
              .padding(
                top = if (uiState.screenShareStatus != ScreenShareStatus.STOPPED) 110.dp else 58.dp,
                start = 16.dp,
                end = 16.dp,
              )
              .testTag("main_screen_recording_banner"),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(
              imageVector = Icons.Outlined.Videocam,
              contentDescription = null,
              tint =
                if (recState.phase == ScreenRecordingPhase.RECORDING) Color(0xFFEF4444)
                else Color(0xFF38BDF8),
            )
            Text(
              text =
                when (recState.phase) {
                  ScreenRecordingPhase.AWAITING_CONFIRMATION ->
                    recState.statusMessage ?: "Confirm MP4 screen recording?"
                  ScreenRecordingPhase.AWAITING_CONSENT ->
                    "Grant screen capture consent to record…"
                  ScreenRecordingPhase.RECORDING ->
                    "REC ${ScreenRecordingManager.formatElapsed(recState.elapsedSeconds)} • ${recState.displayPath}"
                  ScreenRecordingPhase.FINALIZING -> "Finalizing MP4…"
                  ScreenRecordingPhase.SAVED -> "Saved: ${recState.displayPath}"
                  ScreenRecordingPhase.CANCELLED -> recState.statusMessage ?: "Recording cancelled"
                  ScreenRecordingPhase.FAILED -> recState.statusMessage ?: "Recording failed"
                  ScreenRecordingPhase.IDLE -> ""
                },
              color = Color.White,
              fontSize = 12.sp,
              modifier = Modifier.weight(1f, fill = false),
            )
            when (recState.phase) {
              ScreenRecordingPhase.AWAITING_CONFIRMATION -> {
                TextButton(
                  onClick = onRequestStartScreenRecording,
                  modifier = Modifier.testTag("main_rec_confirm"),
                ) { Text("Start", color = Color(0xFF38BDF8)) }
                TextButton(
                  onClick = viewModel::onDismissScreenRecording,
                  modifier = Modifier.testTag("main_rec_cancel"),
                ) { Text("Cancel", color = Color(0xFFF87171)) }
              }
              ScreenRecordingPhase.RECORDING -> {
                TextButton(
                  onClick = onStopScreenRecording,
                  modifier = Modifier.testTag("main_rec_stop"),
                ) { Text("Stop & Save", color = Color(0xFFFCA5A5)) }
                TextButton(
                  onClick = onCancelScreenRecording,
                  modifier = Modifier.testTag("main_rec_cancel"),
                ) { Text("Cancel", color = Color.White.copy(alpha = 0.78f)) }
              }
              ScreenRecordingPhase.SAVED,
              ScreenRecordingPhase.CANCELLED,
              ScreenRecordingPhase.FAILED -> {
                TextButton(onClick = viewModel::onDismissScreenRecording) {
                  Text("Dismiss", color = Color(0xFF38BDF8))
                }
              }
              else -> Unit
            }
          }
        }
      }

      if (uiState.isModelMenuOpen) {
        ModelSelectionBottomSheet(
          selectedModel = uiState.selectedModel,
          onSelectModel = viewModel::onSelectModel,
          onDismiss = { viewModel.onToggleModelMenu(false) },
          activeHydrogenBackingId = uiState.hydrogenBackingModelId,
          activeImageModelId = uiState.imageModelId,
          onSelectFlagshipMode = viewModel::onSelectFlagshipModelMode,
        )
      }

      if (uiState.isAttachmentSheetOpen) {
        AttachmentBottomSheet(
          onTakeCameraPhoto = {
            viewModel.onToggleAttachmentSheet(false)
            onRequestCameraCapture()
          },
          onOpenLens = {
            viewModel.onToggleAttachmentSheet(false)
            onNavigateToLens()
          },
          onStartScreenSelection = {
            viewModel.onToggleAttachmentSheet(false)
            onRequestStartScreenSelection()
          },
          onOpenImageStudio = {
            viewModel.onToggleAttachmentSheet(false)
            onNavigateToImageStudio()
          },
          onPickFromGallery = {
            viewModel.onToggleAttachmentSheet(false)
            photoPickerLauncher.launch(
              PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
            )
          },
          onPickMultipleFromGallery = {
            viewModel.onToggleAttachmentSheet(false)
            multiPhotoPickerLauncher.launch(
              PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
            )
          },
          onPickVideo = {
            viewModel.onToggleAttachmentSheet(false)
            videoPickerLauncher.launch(
              PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
            )
          },
          onPickAudio = {
            viewModel.onToggleAttachmentSheet(false)
            audioPickerLauncher.launch(arrayOf("audio/*"))
          },
          onPickDocuments = {
            viewModel.onToggleAttachmentSheet(false)
            documentPickerLauncher.launch(
              arrayOf(
                "application/pdf",
                "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                "text/csv",
                "text/comma-separated-values",
                "text/plain",
                "application/json",
              )
            )
          },
          onAttachSamplePreview = viewModel::onAttachSampleImage,
          onOpenMapsNavigation = {
            viewModel.onToggleAttachmentSheet(false)
            viewModel.onOpenMapsNavigationQuickAction()
          },
          onOpenSoundFix = {
            viewModel.onToggleAttachmentSheet(false)
            viewModel.onToggleSoundFixWizard(true)
          },
          onToggleTorch = {
            viewModel.onToggleAttachmentSheet(false)
            viewModel.onToggleTorch()
          },
          onOpenMiniApp = {
            viewModel.onToggleAttachmentSheet(false)
            viewModel.onToggleAndroidBridgeExport(true)
          },
          onTranscribeAudio = {
            viewModel.onToggleAttachmentSheet(false)
            viewModel.onPrepareAudioTranscriptionPrompt()
            audioPickerLauncher.launch(arrayOf("audio/*"))
          },
          isTorchOn = uiState.isTorchOn,
          onDismiss = { viewModel.onToggleAttachmentSheet(false) },
        )
      }

      if (uiState.isImageToolsSheetOpen) {
        ImageToolsBottomSheet(
          onSelectImageAction = { actionId ->
            viewModel.onSelectContextualAction(actionId)
          },
          onDismiss = { viewModel.onToggleImageToolsSheet(false) },
        )
      }

      if (uiState.isMoreToolsSheetOpen) {
        MoreToolsBottomSheet(
          onSelectToolAction = { actionId ->
            viewModel.onSelectContextualAction(actionId)
          },
          onOpenScreenAssistant = {
            viewModel.onToggleMoreToolsSheet(false)
            viewModel.analyzeLatestScreenFrameOrPrompt(onRequestStartScreenShare)
          },
          onOpenLens = {
            viewModel.onToggleMoreToolsSheet(false)
            onNavigateToLens()
          },
          onStartScreenSelection = {
            viewModel.onToggleMoreToolsSheet(false)
            onRequestStartScreenSelection()
          },
          onStartPhoneFinder = {
            viewModel.onToggleMoreToolsSheet(false)
            viewModel.onStartPhoneFinder()
          },
          onOpenYouTubeQueue = {
            viewModel.onToggleMoreToolsSheet(false)
            viewModel.onToggleYouTubeQueue(true)
          },
          onOpenJourneyGuide = {
            viewModel.onToggleMoreToolsSheet(false)
            viewModel.onToggleJourneyGuideSheet(true)
          },
          onOpenMiniAppStudio = {
            viewModel.onToggleMoreToolsSheet(false)
            viewModel.onToggleMiniAppStudio(true)
          },
          onToggleFloatingOverlay = {
            viewModel.onToggleMoreToolsSheet(false)
            val currentlyActive =
              uiState.floatingOrbConfig.enabled && uiState.floatingOrbConfig.inAppPreviewVisible
            val nextEnable = !currentlyActive
            viewModel.onToggleHomepageFloatingOverlay(nextEnable)
            if (nextEnable && Settings.canDrawOverlays(context)) {
              runCatching {
                ContextCompat.startForegroundService(
                  context,
                  MousomiOverlayService.buildStartFloatingLiveIntent(context),
                )
              }
            } else if (!nextEnable) {
              runCatching {
                context.stopService(Intent(context, MousomiOverlayService::class.java))
              }
            }
          },
          onOpenEmergencySos = {
            viewModel.onToggleMoreToolsSheet(false)
            viewModel.onToggleEmergencySos(true)
          },
          onDismiss = { viewModel.onToggleMoreToolsSheet(false) },
        )
      }

      if (uiState.isProfileDialogOpen) {
        ProfileAccountDialog(
          authSession = uiState.authSession,
          onOpenSettings = onNavigateToSettings,
          onOpenPermissions = onNavigateToPermissions,
          onSignInWithGoogle = {
            val hostActivity = context.findActivity()
            if (hostActivity != null) {
              viewModel.onSignInWithGoogle(hostActivity)
            } else {
              viewModel.onSignOut()
            }
          },
          onSignOut = viewModel::onSignOut,
          onDismiss = { viewModel.onToggleProfileDialog(false) },
        )
      }

      AnimatedVisibility(
        visible = uiState.isGeminiLiveOpen && !uiState.isGeminiLiveMinimized,
        enter = fadeIn(),
        exit = fadeOut(),
      ) {
        val latestAssistantText =
          uiState.liveAssistantTranscript.ifBlank {
            uiState.messages.lastOrNull { !it.isUser && it.text.isNotBlank() }?.text.orEmpty()
          }
        GeminiLiveOverlay(
          voiceState = uiState.voiceState,
          voiceRmsNormalized = uiState.voiceRmsNormalized,
          isThinking = uiState.isGenerating,
          isPaused = uiState.isLiveVoicePaused,
          isMuted = uiState.isLiveVoiceMuted,
          selectedModelLabel = uiState.resolvedAutoModelName ?: uiState.selectedModel.displayName,
          voiceGender = uiState.voicePreferences.voiceGender,
          latestAssistantText = latestAssistantText,
          latestUserText = uiState.messages.lastOrNull { it.isUser }?.text.orEmpty(),
          liveWelcomeBanner = if (uiState.isLiveWelcomeVisible) uiState.liveWelcomeBanner else "",
          onDismissWelcomeBanner = viewModel::onDismissLiveWelcomeBanner,
          onSelectVoiceGender = viewModel::onUpdateVoiceGender,
          onStartListening = viewModel::onStartVoiceListening,
          onStopListening = viewModel::onStopVoiceListening,
          onTogglePause = viewModel::onTogglePauseLiveVoice,
          onToggleMute = viewModel::onToggleMuteLiveVoice,
          onSendFollowUp = viewModel::onSendLiveFollowUp,
          onOpenCamera = {
            viewModel.onToggleGeminiLiveMinimized(true)
            onRequestCameraCapture()
          },
          onRunDeepSearch = {
            viewModel.onToggleGeminiLiveMinimized(true)
            viewModel.onSelectContextualAction("deep_research")
          },
          onMinimize = { viewModel.onToggleGeminiLiveMinimized(true) },
          onEmergencyStop = viewModel::onTriggerEmergencyStop,
          onClose = { viewModel.onToggleGeminiLive(false) },
          audioMetrics = uiState.voiceAudioMetrics,
          reactiveFrame = uiState.orbReactiveFrame,
          liveConnectionState = uiState.liveConnectionState,
          liveElapsedSeconds = uiState.liveElapsedSeconds,
          isScreenShareActive = uiState.screenShareStatus != ScreenShareStatus.STOPPED,
          onShareScreenWithLive = {
            viewModel.onShareScreenWithLive(
              onRequestStartScreenShare = onRequestStartScreenShare,
              onRequestStopScreenShare = onStopScreenShare,
            )
          },
          isVideoCameraEnabled = uiState.isLiveVideoCameraEnabled,
          liveCapturedPhotos = uiState.liveCapturedPhotoPaths,
          liveSelectedPhotoIndex = uiState.liveSelectedPhotoIndex,
          onToggleVideoCamera = { viewModel.onToggleLiveVideoCamera() },
          onLiveCameraCapturePhoto = { file -> viewModel.onAnalyzeLiveCameraPhoto(file) },
          onSelectLivePhoto = viewModel::onSelectLiveCapturedPhoto,
          onOpenLiveLens = {
            viewModel.onToggleGeminiLiveMinimized(true)
            onNavigateToLens()
          },
          onRunSoundFix = {
            viewModel.onResetSoundFixAudioRouting()
            viewModel.onToggleGeminiLiveMinimized(true)
            viewModel.onToggleSoundFixWizard(true)
          },
          isTranslationMode = uiState.isLiveTranslationMode,
          translationDirection = uiState.liveTranslationDirection,
          onToggleTranslationMode = { viewModel.onToggleLiveTranslation() },
          onSelectTranslationDirection = viewModel::onSelectLiveTranslationDirection,
          activeVoicePreset = uiState.voicePreferences.resolveActiveVoicePreset(),
          autoSwitchVoiceDaily = uiState.voicePreferences.autoSwitchVoiceDaily,
          onSelectVoicePreset = viewModel::onUpdateVoicePreset,
          onToggleAutoSwitchVoiceDaily = viewModel::onToggleAutoSwitchVoiceDaily,
          onSleepStandby = { viewModel.onToggleWakeStandby(true) },
        )
      }

      AnimatedVisibility(
        visible = uiState.isGeminiLiveOpen && uiState.isGeminiLiveMinimized,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier =
          Modifier
            .align(Alignment.TopEnd)
            .statusBarsPadding()
            .padding(top = 60.dp, end = 14.dp),
      ) {
        MinimizedGeminiLivePill(
          voiceState = uiState.voiceState,
          voiceRmsNormalized = uiState.voiceRmsNormalized,
          isThinking = uiState.isGenerating,
          isPaused = uiState.isLiveVoicePaused,
          isMuted = uiState.isLiveVoiceMuted,
          audioMetrics = uiState.voiceAudioMetrics,
          onStartListening = viewModel::onStartVoiceListening,
          onStopListening = viewModel::onStopVoiceListening,
          onTogglePause = viewModel::onTogglePauseLiveVoice,
          onToggleMute = viewModel::onToggleMuteLiveVoice,
          onExpand = { viewModel.onToggleGeminiLiveMinimized(false) },
          onClose = { viewModel.onToggleGeminiLive(false) },
          reactiveFrame = uiState.orbReactiveFrame,
        )
      }

      if (uiState.isQuickNoteDialogOpen) {
        QuickNoteCaptureDialog(
          onSaveNote = { text -> viewModel.onSaveMemoryItem(MemoryCategory.QUICK_NOTE, text) },
          onDismiss = { viewModel.onToggleQuickNoteDialog(false) },
        )
      }

      if (uiState.isDrawingOverlayOpen) {
        DrawingAnnotationOverlay(
          backgroundImagePath = uiState.drawingTargetImage?.filePath,
          onAnalyzeMarkedRegion = viewModel::onAnalyzeAnnotatedRegion,
          onAttachMarkedRegion = viewModel::onAttachAnnotatedRegion,
          onSaveDrawing = viewModel::onSaveDrawingAnnotation,
          onClose = { viewModel.onToggleDrawingOverlay(false) },
        )
      }

      InAppFloatingOrbOverlay(
        config = uiState.floatingOrbConfig,
        visualState = edgeParams.visualState,
        onPositionCommitted = viewModel::onOrbPositionCommitted,
        onQuickAction = { action ->
          viewModel.onHandleOrbQuickAction(
            action = action,
            onRequestScreenShare = onRequestStartScreenShare,
            onNavigateToControlCenter = onNavigateToControlCenter,
          )
        },
        audioMetrics = uiState.voiceAudioMetrics,
        onPopupAction = { popup ->
          viewModel.onHandleOrbPopupAction(
            action = popup,
            onRequestScreenShare = onRequestStartScreenShare,
            onRequestCameraCapture = onRequestCameraCapture,
            onNavigateToLens = onNavigateToLens,
            onNavigateToAssistantHub = onNavigateToAssistantHub,
          )
        },
        onSelectScreenRegion = onRequestStartScreenSelection,
        onDismissOrb = {
          viewModel.onUpdateFloatingOrbConfig(
            uiState.floatingOrbConfig.copy(inAppPreviewVisible = false)
          )
        },
      )

      if (uiState.isSoundFixWizardOpen) {
        SoundFixWizardDialog(
          state = uiState.soundFixState,
          onRefreshDiagnostics = viewModel::onRefreshSoundFixDiagnostics,
          onStartSpeakerSweep = viewModel::onStartSoundFixSweep,
          onTestLeftChannel = { viewModel.onTestSoundFixChannel(left = true, right = false) },
          onTestRightChannel = { viewModel.onTestSoundFixChannel(left = false, right = true) },
          onRunMicCheck = viewModel::onRunSoundFixMicCheck,
          onResetAudioRouting = viewModel::onResetSoundFixAudioRouting,
          onStopTests = viewModel::onStopSoundFixTests,
          onDismiss = { viewModel.onToggleSoundFixWizard(false) },
        )
      }

      if (uiState.isAndroidBridgeExportOpen) {
        AndroidBridgeExportSheet(
          onNotifyCopied = viewModel::onShowStatusToast,
          onDismiss = { viewModel.onToggleAndroidBridgeExport(false) },
        )
      }

      if (uiState.isScreenTorchFallbackOpen) {
        ScreenTorchFallbackOverlay(
          onTurnOff = viewModel::onDismissScreenTorchFallback,
        )
      }

      if (uiState.phoneFinderState.isActive) {
        PhoneFinderBeaconOverlay(
          state = uiState.phoneFinderState,
          onStopFinding = viewModel::onStopPhoneFinder,
        )
      }

      if (uiState.isEmergencySosOpen) {
        EmergencySosSheet(
          savedEmergencyContactHint = uiState.savedEmergencyContactHint,
          isBeaconActive = uiState.phoneFinderState.isActive,
          onToggleSosBeacon = {
            if (uiState.phoneFinderState.isActive) {
              viewModel.onStopPhoneFinder()
            } else {
              viewModel.onStartPhoneFinder()
            }
          },
          onDismiss = { viewModel.onToggleEmergencySos(false) },
        )
      }

      if (uiState.isYouTubeQueueOpen) {
        YouTubeMusicQueueSheet(
          queueState = uiState.youTubeQueueState,
          onPlayQuery = viewModel::onYouTubePlayQuery,
          onAddToQueue = viewModel::onYouTubeAddToQueue,
          onPlayTrackAt = viewModel::onYouTubePlayAt,
          onPlayNext = viewModel::onYouTubeNext,
          onPlayPrevious = viewModel::onYouTubePrevious,
          onCycleRepeatMode = viewModel::onYouTubeCycleRepeat,
          onRemoveTrack = viewModel::onYouTubeRemoveTrack,
          onDismiss = { viewModel.onToggleYouTubeQueue(false) },
        )
      }

      if (uiState.isMiniAppStudioOpen) {
        MiniAppStudioSheet(
          savedApps = uiState.savedMiniApps,
          activeAppId = uiState.activeMiniAppId,
          onSelectApp = viewModel::onSelectMiniApp,
          onCreateApp = viewModel::onCreateMiniApp,
          onUpdateApp = viewModel::onUpdateMiniApp,
          onDeleteApp = viewModel::onDeleteMiniApp,
          onDismiss = { viewModel.onToggleMiniAppStudio(false) },
        )
      }

      if (uiState.journeyGuideState.isActive && !uiState.isJourneyGuideSheetOpen && !uiState.isGeminiLiveOpen) {
        val jState = uiState.journeyGuideState
        val distLabel =
          com.example.core.navigation.JourneyNavigationGuideEngine.formatDistanceLabel(
            jState.remainingDistanceMeters,
            jState.preferBengaliNarration,
          )
        Surface(
          onClick = { viewModel.onToggleJourneyGuideSheet(true) },
          shape = CircleShape,
          color = Color(0xFF0A192F).copy(alpha = 0.94f),
          border = BorderStroke(1.dp, Color(0xFF38BDF8).copy(alpha = 0.55f)),
          modifier =
            Modifier
              .align(Alignment.TopCenter)
              .statusBarsPadding()
              .padding(top = 62.dp)
              .testTag("active_journey_pill"),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(
              imageVector = Icons.Outlined.Navigation,
              contentDescription = "Live Journey Guide active",
              tint = Color(0xFF38BDF8),
            )
            Text(
              text = "${jState.destinationName} • $distLabel",
              color = Color.White,
              style = MaterialTheme.typography.labelMedium,
            )
          }
        }
      }

      if (uiState.isJourneyGuideSheetOpen) {
        LiveJourneyGuideSheet(
          state = uiState.journeyGuideState,
          onStartJourney = { dest ->
            val hasLoc =
              ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
                PackageManager.PERMISSION_GRANTED ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
                PackageManager.PERMISSION_GRANTED
            if (!hasLoc) {
              locationPermissionLauncher.launch(
                arrayOf(
                  Manifest.permission.ACCESS_FINE_LOCATION,
                  Manifest.permission.ACCESS_COARSE_LOCATION,
                )
              )
            }
            viewModel.onStartJourneyGuide(dest)
          },
          onOpenGoogleMaps = viewModel::onOpenJourneyInGoogleMaps,
          onSpeakUpdateNow = viewModel::onSpeakJourneyUpdateNow,
          onRequestLocationPermission = {
            locationPermissionLauncher.launch(
              arrayOf(
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION,
              )
            )
          },
          onStopJourney = viewModel::onStopJourneyGuide,
          onDismiss = { viewModel.onToggleJourneyGuideSheet(false) },
        )
      }

      if (uiState.screenSelectionState.isActive && !uiState.screenSelectionState.isSystemOverlayMode) {
        ScreenSelectionOverlay(
          state = uiState.screenSelectionState,
          geometryEngine = viewModel.geometryEngineForUi,
          onSelectTool = viewModel::onSelectSelectionTool,
          onStrokeStart = viewModel::onSelectionStrokeStart,
          onStrokeMove = viewModel::onSelectionStrokeMove,
          onStrokeEnd = viewModel::onSelectionStrokeEnd,
          onHandleDrag = viewModel::onSelectionAdjustHandle,
          onUndo = viewModel::onSelectionUndo,
          onClear = viewModel::onSelectionClear,
          onCancel = viewModel::onCancelScreenSelection,
          onConfirmSelection = viewModel::onConfirmScreenSelection,
          reducedMotion = uiState.edgeLightConfig.reducedMotion,
        )
      }

      val editState = uiState.activeImageEditState
      if (editState != null) {
        CompactImageEditorSheet(
          editState = editState,
          onAdjustHandle = viewModel::onAdjustImageEditorHandle,
          onSelectAspectPreset = viewModel::onSelectEditorAspectPreset,
          onRotate90 = viewModel::onRotateEditor90,
          onRetakeSelection = { viewModel.onRetakeScreenSelection(onRequestStartScreenSelection) },
          onResetCrop = viewModel::onResetEditorCrop,
          onCancel = viewModel::onCancelImageEditor,
          onConfirm = viewModel::onConfirmImageEditor,
        )
      }

      uiState.pendingPhoneAction?.let { phoneAction ->
        AlertDialog(
          onDismissRequest = viewModel::onDismissPendingActions,
          title = { Text(phoneAction.type.title) },
          text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
              Text(phoneAction.summary)
              if (phoneAction.candidateContacts.isNotEmpty()) {
                phoneAction.candidateContacts.take(6).forEach { candidate ->
                  OutlinedButton(
                    onClick = { viewModel.onSelectAmbiguousContact(candidate) },
                    modifier = Modifier.fillMaxWidth(),
                  ) {
                    Text("${candidate.displayName} • ${candidate.phoneNumber}")
                  }
                }
              }
              if (phoneAction.needsContactsPermission || phoneAction.targetNumber.isBlank()) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                  if (phoneAction.needsContactsPermission) {
                    TextButton(onClick = { contactsPermissionLauncher.launch(Manifest.permission.READ_CONTACTS) }) {
                      Text("Allow Contacts")
                    }
                  }
                  TextButton(onClick = { pickContactLauncher.launch(null) }) {
                    Text("Pick Contact")
                  }
                }
              }
            }
          },
          confirmButton = {
            Button(
              onClick = viewModel::onConfirmPendingPhoneAction,
              enabled = !phoneAction.isContactAmbiguous,
              modifier = Modifier.testTag("confirm_phone_action_button"),
            ) {
              Text("Open Composer")
            }
          },
          dismissButton = {
            OutlinedButton(onClick = viewModel::onDismissPendingActions) {
              Text("Cancel")
            }
          },
        )
      }

      uiState.pendingSocialAction?.let { socialAction ->
        AlertDialog(
          onDismissRequest = viewModel::onDismissPendingActions,
          title = { Text("Confirm ${socialAction.platform.displayName}") },
          text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
              Text(socialAction.summary)
              if (socialAction.noteOrLimitation.isNotBlank()) {
                Text(
                  text = socialAction.noteOrLimitation,
                  style = MaterialTheme.typography.bodySmall,
                  color = WarmAmber,
                )
              }
              if (socialAction.candidateContacts.isNotEmpty()) {
                socialAction.candidateContacts.take(6).forEach { candidate ->
                  OutlinedButton(
                    onClick = { viewModel.onSelectAmbiguousContact(candidate) },
                    modifier = Modifier.fillMaxWidth(),
                  ) {
                    Text("${candidate.displayName} • ${candidate.phoneNumber}")
                  }
                }
              }
              if (socialAction.needsContactsPermission ||
                (socialAction.platform.name == "WHATSAPP" && socialAction.isContactAmbiguous)
              ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                  if (socialAction.needsContactsPermission) {
                    TextButton(onClick = { contactsPermissionLauncher.launch(Manifest.permission.READ_CONTACTS) }) {
                      Text("Allow Contacts")
                    }
                  }
                  TextButton(onClick = { pickContactLauncher.launch(null) }) {
                    Text("Pick Contact")
                  }
                }
              }
            }
          },
          confirmButton = {
            Button(
              onClick = viewModel::onConfirmPendingSocialAction,
              enabled = !socialAction.isContactAmbiguous,
              modifier = Modifier.testTag("confirm_social_action_button"),
            ) {
              Text("Open ${socialAction.platform.displayName}")
            }
          },
          dismissButton = {
            OutlinedButton(onClick = viewModel::onDismissPendingActions) {
              Text("Cancel")
            }
          },
        )
      }

      uiState.pendingAccessibilityAction?.let { accAction ->
        AlertDialog(
          onDismissRequest = viewModel::onDismissPendingAccessibilityAction,
          title = { Text(accAction.statusLabel) },
          text = { Text(accAction.pendingActionSummary.ifBlank { accAction.detail }) },
          confirmButton = {
            Button(
              onClick = viewModel::onConfirmPendingAccessibilityAction,
              modifier = Modifier.testTag("confirm_accessibility_action_button"),
            ) {
              Text("Proceed")
            }
          },
          dismissButton = {
            OutlinedButton(onClick = viewModel::onDismissPendingAccessibilityAction) {
              Text("Cancel")
            }
          },
        )
      }

      uiState.pendingMemoryConfirmation?.let { pendingMem ->
        AlertDialog(
          onDismissRequest = viewModel::onDismissPendingMemory,
          icon = {
            Icon(
              imageVector = Icons.Outlined.Psychology,
              contentDescription = null,
            )
          },
          title = { Text("Save to My Memory?") },
          text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
              Text(pendingMem.promptMessage)
              Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                modifier = Modifier.fillMaxWidth(),
              ) {
                Column(
                  modifier = Modifier.padding(12.dp),
                  verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                  Text(
                    text = pendingMem.category.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                  )
                  Text(
                    text = pendingMem.extractedContent,
                    style = MaterialTheme.typography.bodyMedium,
                  )
                }
              }
            }
          },
          confirmButton = {
            Button(
              onClick = viewModel::onConfirmPendingMemory,
              modifier = Modifier.testTag("confirm_memory_save_button"),
            ) {
              Text("Save to My Memory")
            }
          },
          dismissButton = {
            OutlinedButton(
              onClick = viewModel::onDismissPendingMemory,
              modifier = Modifier.testTag("dismiss_memory_save_button"),
            ) {
              Text("Skip")
            }
          },
        )
      }

      if (!uiState.isGeminiLiveOpen) uiState.pendingDiscoveryPrompt?.let { discovery ->
        Surface(
          shape = RoundedCornerShape(18.dp),
          color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
          tonalElevation = 4.dp,
          modifier =
            Modifier
              .align(Alignment.TopCenter)
              .statusBarsPadding()
              .padding(top = 62.dp, start = 16.dp, end = 16.dp)
              .widthIn(max = 560.dp)
              .testTag("memory_discovery_banner"),
        ) {
          Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Icon(
                imageVector = Icons.Outlined.Psychology,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
              )
              Text(
                text = "Personalize Mousomi (${discovery.targetCategory.label})",
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.weight(1f),
              )
              TextButton(
                onClick = viewModel::onDismissDiscoveryPrompt,
                modifier = Modifier.testTag("dismiss_discovery_prompt_button"),
              ) {
                Text("Skip")
              }
            }
            Text(
              text = discovery.questionText,
              style = MaterialTheme.typography.bodyMedium,
            )
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              OutlinedButton(
                onClick = {
                  when (discovery.targetCategory) {
                    MemoryCategory.FAVORITE_SONG -> viewModel.onInputChanged("My favorite song is ")
                    MemoryCategory.LANGUAGE_PREFERENCE -> viewModel.onReplyDiscoveryPrompt("I prefer bilingual English and Bengali")
                    MemoryCategory.FAVORITE_ARTIST -> viewModel.onInputChanged("My favorite singer is ")
                    MemoryCategory.HOBBY_INTEREST -> viewModel.onInputChanged("I enjoy ")
                    else -> viewModel.onInputChanged("Remember my ${discovery.targetCategory.label.lowercase()}: ")
                  }
                  viewModel.onDismissDiscoveryPrompt()
                },
                modifier = Modifier.testTag("reply_discovery_prompt_button"),
              ) {
                Text(
                  if (discovery.targetCategory == MemoryCategory.LANGUAGE_PREFERENCE) "English + Bengali"
                  else "Answer in Chat"
                )
              }
            }
          }
        }
      }
    }
  }
}

private tailrec fun Context.findActivity(): Activity? =
  when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
  }

