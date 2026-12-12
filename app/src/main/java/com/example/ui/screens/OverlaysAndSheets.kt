package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ScreenShare
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.AudioFile
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.Brush
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.CenterFocusWeak
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.CloseFullscreen
import androidx.compose.material.icons.outlined.ClosedCaption
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FlashlightOff
import androidx.compose.material.icons.outlined.FlashlightOn
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.ImageSearch
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.MicOff
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Navigation
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.OpenInFull
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material.icons.outlined.Wallpaper
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.IntOffset
import kotlin.math.roundToInt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import kotlinx.coroutines.delay
import com.example.core.edge.EdgeLightRenderParams
import com.example.core.edge.EdgeLightStateMapper
import com.example.core.voice.LiveConnectionState
import com.example.core.voice.LiveSessionPhase
import com.example.core.voice.LiveVoiceSessionManager
import com.example.core.voice.OrbReactiveFrame
import com.example.core.voice.VoiceState
import com.example.domain.model.AiResponseState
import com.example.domain.model.DomainConversation
import com.example.domain.model.EdgeLightConfig
import com.example.domain.model.EdgeLightIntensity
import com.example.domain.model.EdgeLightPreset
import com.example.domain.model.ScreenShareStatus
import com.example.domain.model.VoiceAudioMetrics
import com.example.domain.model.NaturalVoicePreset
import com.example.domain.model.VoiceGender
import com.example.ui.components.AnimatedAIOrb
import com.example.ui.components.DraggableLiveOrbStage
import com.example.ui.components.EdgeLightPerimeterOverlay
import com.example.ui.components.GeminiFourPointSparkle
import com.example.ui.components.GeminiLiveAuroraWave
import com.example.ui.components.LiquidGlassSurface
import com.example.ui.components.LiveVideoCameraStage
import com.example.ui.components.RainbowLiveWaveformDiscButton
import com.example.ui.components.VoiceWaveform
import java.io.File
import com.example.ui.model.AiModelOption
import com.example.ui.model.LiveTranslationDirection
import com.example.ui.theme.DisplayFontFamily
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.LocalMousomiColors
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.NeonViolet
import com.example.ui.theme.WarmAmber
import java.util.Calendar

@Composable
fun MousomiDrawerContent(
  conversations: List<DomainConversation>,
  activeConversationId: String,
  onSelectConversation: (String) -> Unit,
  onDeleteConversation: (String) -> Unit,
  onRenameConversation: (String, String) -> Unit = { _, _ -> },
  onNewChat: () -> Unit,
  onPreviewChatBubbles: () -> Unit,
  onOpenSettings: () -> Unit,
  onOpenControlCenter: () -> Unit = {},
  onOpenPermissions: () -> Unit = {},
  isEmergencyActive: Boolean = false,
  onTriggerEmergencyStop: () -> Unit = {},
  onOpenAssistantHub: () -> Unit = {},
  onOpenLens: () -> Unit = {},
  onOpenAndroidBridge: () -> Unit = {},
  onOpenLive: () -> Unit = {},
  isFloatingOverlayEnabled: Boolean = false,
  onToggleFloatingOverlay: () -> Unit = {},
  isWakeStandbyActive: Boolean = false,
  wakePhrase: String = "Mousomi wake up",
  onToggleWakeStandby: () -> Unit = {},
  onStartPhoneFinder: () -> Unit = {},
  onOpenYouTubeQueue: () -> Unit = {},
  onOpenJourneyGuide: () -> Unit = {},
  onOpenMiniAppStudio: () -> Unit = {},
  onOpenEmergencySos: () -> Unit = {},
) {
  val colors = LocalMousomiColors.current
  val onSurface = MaterialTheme.colorScheme.onSurface
  var searchQuery by remember { mutableStateOf("") }
  var renamingConversation by remember { mutableStateOf<DomainConversation?>(null) }
  var renameTitleDraft by remember { mutableStateOf("") }

  val filteredConversations =
    remember(conversations, searchQuery) {
      val q = searchQuery.trim()
      if (q.isEmpty()) conversations
      else conversations.filter { it.title.contains(q, ignoreCase = true) }
    }

  ModalDrawerSheet(
    drawerContainerColor = MaterialTheme.colorScheme.surface,
    drawerContentColor = onSurface,
  ) {
    Column(
      modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(16.dp)
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.padding(horizontal = 8.dp, vertical = 12.dp),
      ) {
        GeminiFourPointSparkle(size = 28.dp)
        Spacer(modifier = Modifier.width(12.dp))
        Column {
          Text(
            text = "Mousomi AI",
            fontFamily = DisplayFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 20.sp,
            color = onSurface,
          )
          Text(
            text = "Two-API Gemini + Groq Platform",
            style = MaterialTheme.typography.labelSmall,
            color = colors.mutedText,
          )
        }
      }

      Spacer(modifier = Modifier.height(10.dp))

      NavigationDrawerItem(
        label = { Text("New chat") },
        selected = false,
        onClick = onNewChat,
        icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
        colors = NavigationDrawerItemDefaults.colors(unselectedContainerColor = colors.activeChipContainer),
        modifier = Modifier.testTag("drawer_new_chat"),
      )

      Spacer(modifier = Modifier.height(6.dp))

      NavigationDrawerItem(
        label = { Text("Mousomi Live • Voice & Video") },
        selected = false,
        onClick = onOpenLive,
        icon = { Icon(Icons.Outlined.GraphicEq, contentDescription = null, tint = NeonCyan) },
        colors = NavigationDrawerItemDefaults.colors(unselectedContainerColor = Color(0xFF0E294D).copy(alpha = 0.22f)),
        modifier = Modifier.testTag("drawer_mousomi_live"),
      )

      Spacer(modifier = Modifier.height(6.dp))

      NavigationDrawerItem(
        label = { Text("Preview chat & image bubble") },
        selected = false,
        onClick = onPreviewChatBubbles,
        icon = { Icon(Icons.Outlined.ChatBubbleOutline, contentDescription = null) },
        modifier = Modifier.testTag("drawer_preview_chat"),
      )

      Spacer(modifier = Modifier.height(10.dp))
      HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
      Spacer(modifier = Modifier.height(10.dp))

      Text(
        text = "RECENT CHATS",
        style = MaterialTheme.typography.labelSmall,
        color = colors.mutedText,
        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
      )

      OutlinedTextField(
        value = searchQuery,
        onValueChange = { searchQuery = it },
        placeholder = { Text("Search conversations…", style = MaterialTheme.typography.bodySmall) },
        leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
        trailingIcon =
          if (searchQuery.isNotBlank()) {
            {
              IconButton(onClick = { searchQuery = "" }, modifier = Modifier.size(28.dp)) {
                Icon(Icons.Rounded.Close, contentDescription = "Clear search", modifier = Modifier.size(16.dp))
              }
            }
          } else null,
        singleLine = true,
        shape = RoundedCornerShape(14.dp),
        modifier =
          Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 6.dp)
            .testTag("drawer_conversation_search"),
      )

      if (filteredConversations.isEmpty()) {
        Text(
          text =
            if (conversations.isEmpty()) "Your conversation history appears here."
            else "No matching conversations.",
          style = MaterialTheme.typography.bodyMedium,
          color = colors.mutedText,
          modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
        )
        Spacer(modifier = Modifier.weight(1f))
      } else {
        LazyColumn(
          modifier = Modifier.weight(1f).fillMaxWidth(),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          items(filteredConversations, key = { it.id }) { conv ->
            val selected = conv.id == activeConversationId
            NavigationDrawerItem(
              label = {
                Text(
                  text = conv.title,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              },
              selected = selected,
              onClick = { onSelectConversation(conv.id) },
              badge = {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                  IconButton(
                    onClick = {
                      renamingConversation = conv
                      renameTitleDraft = conv.title
                    },
                    modifier = Modifier.size(28.dp).testTag("rename_conversation_${conv.id}"),
                  ) {
                    Icon(
                      imageVector = Icons.Outlined.Edit,
                      contentDescription = "Rename conversation",
                      tint = colors.mutedText,
                      modifier = Modifier.size(15.dp),
                    )
                  }
                  IconButton(
                    onClick = { onDeleteConversation(conv.id) },
                    modifier = Modifier.size(28.dp).testTag("delete_conversation_${conv.id}"),
                  ) {
                    Icon(
                      imageVector = Icons.Outlined.DeleteOutline,
                      contentDescription = "Delete conversation",
                      tint = colors.mutedText,
                      modifier = Modifier.size(16.dp),
                    )
                  }
                }
              },
            )
          }
        }
      }

      renamingConversation?.let { conv ->
        AlertDialog(
          onDismissRequest = { renamingConversation = null },
          title = { Text("Rename Conversation") },
          text = {
            OutlinedTextField(
              value = renameTitleDraft,
              onValueChange = { renameTitleDraft = it },
              label = { Text("Title") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth().testTag("rename_conversation_input"),
            )
          },
          confirmButton = {
            Button(
              onClick = {
                val trimmed = renameTitleDraft.trim()
                if (trimmed.isNotBlank()) {
                  onRenameConversation(conv.id, trimmed)
                }
                renamingConversation = null
              },
              modifier = Modifier.testTag("rename_conversation_confirm"),
            ) {
              Text("Save")
            }
          },
          dismissButton = {
            TextButton(onClick = { renamingConversation = null }) {
              Text("Cancel")
            }
          },
        )
      }

      HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
      Spacer(modifier = Modifier.height(6.dp))

      Column(
        modifier = Modifier.fillMaxWidth().heightIn(max = 310.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(2.dp),
      ) {
        if (isEmergencyActive) {
          NavigationDrawerItem(
            label = { Text("Emergency Stop Active Sessions", color = Color(0xFFFCA5A5)) },
            selected = false,
            onClick = onTriggerEmergencyStop,
            icon = { Icon(Icons.Rounded.Stop, contentDescription = null, tint = Color(0xFFEF4444)) },
            modifier = Modifier.testTag("drawer_emergency_stop"),
          )
        }

        Text(
          text = "ASSISTANT SYSTEM TOOLS",
          style = MaterialTheme.typography.labelSmall,
          color = colors.mutedText,
          modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
        )

        NavigationDrawerItem(
          label = { Text("Floating Smoke Orb") },
          selected = isFloatingOverlayEnabled,
          onClick = onToggleFloatingOverlay,
          icon = { Icon(Icons.Outlined.Layers, contentDescription = null, tint = NeonCyan) },
          badge = {
            Text(
              text = if (isFloatingOverlayEnabled) "ON" else "OFF",
              style = MaterialTheme.typography.labelSmall,
              color = if (isFloatingOverlayEnabled) NeonCyan else colors.mutedText,
            )
          },
          modifier = Modifier.testTag("drawer_floating_overlay"),
        )

        NavigationDrawerItem(
          label = {
            Text(
              text = "Wake Standby (\"$wakePhrase\")",
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          },
          selected = isWakeStandbyActive,
          onClick = onToggleWakeStandby,
          icon = { Icon(Icons.Outlined.Mic, contentDescription = null, tint = if (isWakeStandbyActive) NeonCyan else onSurface) },
          badge = {
            Text(
              text = if (isWakeStandbyActive) "ON" else "OFF",
              style = MaterialTheme.typography.labelSmall,
              color = if (isWakeStandbyActive) NeonCyan else colors.mutedText,
            )
          },
          modifier = Modifier.testTag("drawer_wake_standby"),
        )

        NavigationDrawerItem(
          label = { Text("Find My Phone (Siren + Flash)") },
          selected = false,
          onClick = onStartPhoneFinder,
          icon = { Icon(Icons.Outlined.NotificationsActive, contentDescription = null, tint = WarmAmber) },
          modifier = Modifier.testTag("drawer_phone_finder"),
        )

        NavigationDrawerItem(
          label = { Text("YouTube Music Queue") },
          selected = false,
          onClick = onOpenYouTubeQueue,
          icon = { Icon(Icons.Outlined.MusicNote, contentDescription = null, tint = Color(0xFFEF4444)) },
          modifier = Modifier.testTag("drawer_youtube_queue"),
        )

        NavigationDrawerItem(
          label = { Text("Live Maps Journey Guide") },
          selected = false,
          onClick = onOpenJourneyGuide,
          icon = { Icon(Icons.Outlined.Navigation, contentDescription = null, tint = NeonCyan) },
          modifier = Modifier.testTag("drawer_journey_guide"),
        )

        NavigationDrawerItem(
          label = { Text("Mini-App Studio") },
          selected = false,
          onClick = onOpenMiniAppStudio,
          icon = { Icon(Icons.Outlined.Apps, contentDescription = null, tint = ElectricBlue) },
          modifier = Modifier.testTag("drawer_mini_apps"),
        )

        NavigationDrawerItem(
          label = { Text("Emergency SOS") },
          selected = false,
          onClick = onOpenEmergencySos,
          icon = { Icon(Icons.Outlined.WarningAmber, contentDescription = null, tint = Color(0xFFEF4444)) },
          modifier = Modifier.testTag("drawer_emergency_sos"),
        )

        HorizontalDivider(
          color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f),
          modifier = Modifier.padding(vertical = 6.dp),
        )

        NavigationDrawerItem(
          label = { Text("Mousomi Lens Visual AI") },
          selected = false,
          onClick = onOpenLens,
          icon = { Icon(Icons.Outlined.CenterFocusWeak, contentDescription = null, tint = NeonCyan) },
          modifier = Modifier.testTag("drawer_mousomi_lens"),
        )

        NavigationDrawerItem(
          label = { Text("Device, Tasks & Alarms") },
          selected = false,
          onClick = onOpenAssistantHub,
          icon = { Icon(Icons.Outlined.Apps, contentDescription = null) },
          modifier = Modifier.testTag("drawer_assistant_hub"),
        )

        NavigationDrawerItem(
          label = { Text("Permissions & Privacy") },
          selected = false,
          onClick = onOpenPermissions,
          icon = { Icon(Icons.Outlined.Shield, contentDescription = null) },
          modifier = Modifier.testTag("drawer_permissions"),
        )

        NavigationDrawerItem(
          label = { Text("Control Center & Edge Light") },
          selected = false,
          onClick = onOpenControlCenter,
          icon = { Icon(Icons.Outlined.Tune, contentDescription = null) },
          modifier = Modifier.testTag("drawer_control_center"),
        )

        NavigationDrawerItem(
          label = { Text("API Keys, Proxy & Voice") },
          selected = false,
          onClick = onOpenSettings,
          icon = { Icon(Icons.Outlined.Settings, contentDescription = null) },
          modifier = Modifier.testTag("drawer_settings"),
        )

        NavigationDrawerItem(
          label = { Text("Export Android APK Bridge") },
          selected = false,
          onClick = onOpenAndroidBridge,
          icon = { Icon(Icons.Outlined.Code, contentDescription = null, tint = NeonCyan) },
          modifier = Modifier.testTag("drawer_android_bridge"),
        )
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ModelSelectionBottomSheet(
  selectedModel: AiModelOption,
  onSelectModel: (AiModelOption) -> Unit,
  onDismiss: () -> Unit,
  activeHydrogenBackingId: String = com.example.domain.model.VerifiedModelCatalog.DEFAULT_HYDROGEN_BACKING_MODEL_ID,
  activeImageModelId: String = com.example.domain.model.VerifiedModelCatalog.DEFAULT_IMAGE_MODEL_ID,
  onSelectFlagshipMode: (modelId: String, option: AiModelOption) -> Unit = { _, opt -> onSelectModel(opt) },
) {
  val colors = LocalMousomiColors.current
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val flagshipModes =
    remember {
      listOf(
        Triple(
          com.example.domain.model.VerifiedModelCatalog.DEFAULT_HYDROGEN_BACKING_MODEL_ID,
          "Hydrogen Mode" to "Flagship Deep Research, Reasoning & Vision",
          AiModelOption.GEMINI_4_HYDROGEN,
        ),
        Triple(
          com.example.domain.model.VerifiedModelCatalog.FLAGSHIP_FLASH_38_ID,
          "3.8 Flash Mode" to "Ultra-Fast Live News, Multimodal & Voice",
          AiModelOption.GEMINI_4_HYDROGEN,
        ),
        Triple(
          com.example.domain.model.VerifiedModelCatalog.BALANCED_CODING_36_ID,
          "3.6 Flash Mode" to "Balanced Coding & Smart Tasks",
          AiModelOption.GEMINI_4_HYDROGEN,
        ),
        Triple(
          com.example.domain.model.VerifiedModelCatalog.FAST_FLASH_LITE_31_ID,
          "3.1 Flash-Lite Mode" to "Ultra-Fast Low-Latency Gemini 3.1",
          AiModelOption.GEMINI_4_HYDROGEN,
        ),
        Triple(
          com.example.domain.model.VerifiedModelCatalog.POLLINATIONS_FLUX_ID,
          "Pollinations.ai — Flux Studio" to "Creative Image Generation Mode",
          AiModelOption.GEMINI_IMAGE_STUDIO,
        ),
      )
    }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = MaterialTheme.colorScheme.surface,
    contentColor = MaterialTheme.colorScheme.onSurface,
  ) {
    Column(
      modifier =
        Modifier
          .fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 20.dp)
          .padding(bottom = 28.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Text(
        text = "Flagship 4-Mode Switcher",
        fontFamily = DisplayFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 18.sp,
      )
      Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        flagshipModes.forEach { (modelId, titleAndBadge, mappedOption) ->
          val isActive =
            when (modelId) {
              com.example.domain.model.VerifiedModelCatalog.POLLINATIONS_FLUX_ID ->
                selectedModel == AiModelOption.GEMINI_IMAGE_STUDIO &&
                  activeImageModelId == com.example.domain.model.VerifiedModelCatalog.POLLINATIONS_FLUX_ID
              else ->
                selectedModel == AiModelOption.GEMINI_4_HYDROGEN && activeHydrogenBackingId == modelId
            }
          Surface(
            onClick = { onSelectFlagshipMode(modelId, mappedOption) },
            shape = RoundedCornerShape(14.dp),
            color =
              if (isActive) colors.activeChipContainer
              else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
            border =
              BorderStroke(
                width = if (isActive) 1.5.dp else 1.dp,
                color = if (isActive) NeonCyan else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
              ),
            modifier = Modifier.width(196.dp).testTag("flagship_mode_$modelId"),
          ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
              Text(
                text = titleAndBadge.first,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = if (isActive) NeonCyan else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Text(
                text = modelId,
                style = MaterialTheme.typography.labelSmall,
                color = colors.mutedText,
                maxLines = 1,
              )
              Text(
                text = titleAndBadge.second,
                style = MaterialTheme.typography.bodySmall,
                color = colors.mutedText,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }
        }
      }

      Spacer(modifier = Modifier.height(4.dp))
      Text(
        text = "Choose model",
        fontFamily = DisplayFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 20.sp,
      )
      Text(
        text = "Select one of the seven supported Mousomi AI models.",
        style = MaterialTheme.typography.bodyMedium,
        color = colors.mutedText,
      )
      Spacer(modifier = Modifier.height(4.dp))

      AiModelOption.entries.forEach { option ->
        val isSelected = option == selectedModel
        Surface(
          onClick = { onSelectModel(option) },
          shape = RoundedCornerShape(16.dp),
          color = if (isSelected) colors.activeChipContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
          border =
            if (isSelected) BorderStroke(1.5.dp, colors.liveButtonBlue)
            else null,
          modifier = Modifier.fillMaxWidth().testTag("model_option_${option.name}"),
        ) {
          Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = option.displayName,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Medium,
              )
              Spacer(modifier = Modifier.height(2.dp))
              Text(
                text = option.description,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.mutedText,
              )
            }
            if (isSelected) {
              Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = "Selected",
                tint = colors.liveButtonBlue,
              )
            }
          }
        }
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AttachmentBottomSheet(
  onPickFromGallery: () -> Unit,
  onPickMultipleFromGallery: () -> Unit,
  onPickVideo: () -> Unit = {},
  onPickAudio: () -> Unit = {},
  onPickDocuments: () -> Unit = {},
  onTakeCameraPhoto: () -> Unit = {},
  onOpenLens: () -> Unit = {},
  onStartScreenSelection: () -> Unit = {},
  onAttachSamplePreview: () -> Unit,
  onOpenImageStudio: () -> Unit = {},
  onOpenMapsNavigation: () -> Unit = {},
  onOpenSoundFix: () -> Unit = {},
  onToggleTorch: () -> Unit = {},
  onOpenMiniApp: () -> Unit = {},
  onTranscribeAudio: () -> Unit = onPickAudio,
  isTorchOn: Boolean = false,
  onDismiss: () -> Unit,
) {
  val colors = LocalMousomiColors.current
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = MaterialTheme.colorScheme.surface,
    contentColor = MaterialTheme.colorScheme.onSurface,
  ) {
    Column(
      modifier =
        Modifier
          .fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 20.dp)
          .padding(bottom = 28.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Text(
        text = "Add & Quick Tools",
        fontFamily = DisplayFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 20.sp,
      )

      // Compact 2-Row Attachment & Quick Tool Popover (43626.png Master Spec)
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        AttachmentTile(
          icon = Icons.Outlined.PhotoLibrary,
          label = "Gallery",
          onClick = onPickFromGallery,
          modifier = Modifier.weight(1f).testTag("attach_gallery_button"),
        )
        AttachmentTile(
          icon = Icons.Outlined.CenterFocusWeak,
          label = "Circle-to-Ask",
          onClick = onStartScreenSelection,
          modifier = Modifier.weight(1f).testTag("attach_screen_select_button"),
        )
        AttachmentTile(
          icon = Icons.Outlined.Map,
          label = "Maps Nav",
          onClick = onOpenMapsNavigation,
          modifier = Modifier.weight(1f).testTag("attach_maps_nav_button"),
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        AttachmentTile(
          icon = Icons.Outlined.GraphicEq,
          label = "Sound Fix",
          onClick = onOpenSoundFix,
          modifier = Modifier.weight(1f).testTag("attach_sound_fix_button"),
        )
        AttachmentTile(
          icon = if (isTorchOn) Icons.Outlined.FlashlightOn else Icons.Outlined.FlashlightOff,
          label = if (isTorchOn) "Torch On" else "Flashlight",
          onClick = onToggleTorch,
          modifier = Modifier.weight(1f).testTag("attach_torch_button"),
        )
        AttachmentTile(
          icon = Icons.Outlined.PhoneAndroid,
          label = "Mini App",
          onClick = onOpenMiniApp,
          modifier = Modifier.weight(1f).testTag("attach_mini_app_button"),
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        AttachmentTile(
          icon = Icons.Outlined.CameraAlt,
          label = "Camera",
          onClick = onTakeCameraPhoto,
          modifier = Modifier.weight(1f).testTag("attach_camera_button"),
        )
        AttachmentTile(
          icon = Icons.Outlined.Folder,
          label = "Multi (4)",
          onClick = onPickMultipleFromGallery,
          modifier = Modifier.weight(1f).testTag("attach_multi_button"),
        )
        AttachmentTile(
          icon = Icons.Outlined.VideoLibrary,
          label = "Video",
          onClick = onPickVideo,
          modifier = Modifier.weight(1f).testTag("attach_video_button"),
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        AttachmentTile(
          icon = Icons.Outlined.AudioFile,
          label = "Audio",
          onClick = onPickAudio,
          modifier = Modifier.weight(1f).testTag("attach_audio_button"),
        )
        AttachmentTile(
          icon = Icons.Outlined.Description,
          label = "Document",
          onClick = onPickDocuments,
          modifier = Modifier.weight(1f).testTag("attach_document_button"),
        )
        AttachmentTile(
          icon = Icons.Outlined.CenterFocusWeak,
          label = "Live Lens",
          onClick = onOpenLens,
          modifier = Modifier.weight(1f).testTag("attach_lens_button"),
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        AttachmentTile(
          icon = Icons.Outlined.ImageSearch,
          label = "Analyze Image",
          onClick = onPickFromGallery,
          modifier = Modifier.weight(1f).testTag("attach_analyze_image_button"),
        )
        AttachmentTile(
          icon = Icons.Outlined.Analytics,
          label = "Analyze Doc",
          onClick = onPickDocuments,
          modifier = Modifier.weight(1f).testTag("attach_analyze_doc_button"),
        )
        AttachmentTile(
          icon = Icons.Outlined.AutoAwesome,
          label = "Image Studio",
          onClick = onOpenImageStudio,
          modifier = Modifier.weight(1f).testTag("attach_image_studio_button"),
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        AttachmentTile(
          icon = Icons.Outlined.Translate,
          label = "Transcribe",
          onClick = onTranscribeAudio,
          modifier = Modifier.weight(1f).testTag("attach_transcribe_audio_button"),
        )
        AttachmentTile(
          icon = Icons.Outlined.Image,
          label = "Sample Art",
          onClick = onAttachSamplePreview,
          modifier = Modifier.weight(1f).testTag("attach_sample_button"),
        )
        Spacer(modifier = Modifier.weight(1f))
      }

      Text(
        text = "Privacy: Uses Android's zero-permission Photo Picker, SAF, and on-demand Camera capture. Temporary copies are automatically cleaned.",
        style = MaterialTheme.typography.labelSmall,
        color = colors.mutedText,
      )
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ImageToolsBottomSheet(
  onSelectImageAction: (String) -> Unit,
  onDismiss: () -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = MaterialTheme.colorScheme.surface,
    contentColor = MaterialTheme.colorScheme.onSurface,
  ) {
    Column(
      modifier =
        Modifier
          .fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 20.dp)
          .padding(bottom = 28.dp)
          .testTag("image_tools_bottom_sheet"),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Text(
        text = "Image Tools",
        fontFamily = DisplayFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 20.sp,
      )
      Button(
        onClick = { onSelectImageAction("open_image_studio") },
        colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth().testTag("open_full_image_studio_button"),
      ) {
        Icon(Icons.Outlined.AutoAwesome, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(8.dp))
        Text("Open Creative Image Studio (Flux + 8 Tools)", color = Color.White, fontWeight = FontWeight.SemiBold)
      }
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        AttachmentTile(
          icon = Icons.Outlined.AutoAwesome,
          label = "Generate",
          onClick = { onSelectImageAction("generate_image") },
          modifier = Modifier.weight(1f).testTag("img_tool_generate"),
        )
        AttachmentTile(
          icon = Icons.Outlined.Edit,
          label = "Edit Image",
          onClick = { onSelectImageAction("edit_image") },
          modifier = Modifier.weight(1f).testTag("img_tool_edit"),
        )
        AttachmentTile(
          icon = Icons.Outlined.AutoFixHigh,
          label = "Enhance",
          onClick = { onSelectImageAction("enhance") },
          modifier = Modifier.weight(1f).testTag("img_tool_enhance"),
        )
      }
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        AttachmentTile(
          icon = Icons.Outlined.CleaningServices,
          label = "Remove BG",
          onClick = { onSelectImageAction("remove_bg") },
          modifier = Modifier.weight(1f).testTag("img_tool_remove_bg"),
        )
        AttachmentTile(
          icon = Icons.Outlined.Brush,
          label = "Photo Sketch",
          onClick = { onSelectImageAction("photo_to_sketch") },
          modifier = Modifier.weight(1f).testTag("img_tool_sketch"),
        )
        AttachmentTile(
          icon = Icons.Outlined.TextFields,
          label = "Add Text",
          onClick = { onSelectImageAction("add_text") },
          modifier = Modifier.weight(1f).testTag("img_tool_add_text"),
        )
        AttachmentTile(
          icon = Icons.Outlined.Layers,
          label = "Variations",
          onClick = { onSelectImageAction("create_variations") },
          modifier = Modifier.weight(1f).testTag("img_tool_variations"),
        )
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MoreToolsBottomSheet(
  onSelectToolAction: (String) -> Unit,
  onOpenScreenAssistant: () -> Unit,
  onOpenLens: () -> Unit = {},
  onStartScreenSelection: () -> Unit = {},
  onStartPhoneFinder: () -> Unit = {},
  onOpenYouTubeQueue: () -> Unit = {},
  onOpenJourneyGuide: () -> Unit = {},
  onOpenMiniAppStudio: () -> Unit = {},
  onToggleFloatingOverlay: () -> Unit = {},
  onOpenEmergencySos: () -> Unit = {},
  onDismiss: () -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = MaterialTheme.colorScheme.surface,
    contentColor = MaterialTheme.colorScheme.onSurface,
  ) {
    Column(
      modifier =
        Modifier
          .fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 20.dp)
          .padding(bottom = 28.dp)
          .testTag("more_tools_bottom_sheet"),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Text(
        text = "AI Tools & Capabilities",
        fontFamily = DisplayFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 20.sp,
      )
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        AttachmentTile(
          icon = Icons.Outlined.Public,
          label = "Web Search",
          onClick = { onSelectToolAction("web_search") },
          modifier = Modifier.weight(1f).testTag("more_tool_web_search"),
        )
        AttachmentTile(
          icon = Icons.Outlined.Science,
          label = "Research",
          onClick = { onSelectToolAction("deep_research") },
          modifier = Modifier.weight(1f).testTag("more_tool_research"),
        )
        AttachmentTile(
          icon = Icons.Outlined.CenterFocusWeak,
          label = "Mousomi Lens",
          onClick = onOpenLens,
          modifier = Modifier.weight(1f).testTag("more_tool_lens"),
        )
      }
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        AttachmentTile(
          icon = Icons.Outlined.Code,
          label = "Coding",
          onClick = { onSelectToolAction("coding_assistant") },
          modifier = Modifier.weight(1f).testTag("more_tool_coding"),
        )
        AttachmentTile(
          icon = Icons.AutoMirrored.Outlined.ScreenShare,
          label = "Screen Assist",
          onClick = onOpenScreenAssistant,
          modifier = Modifier.weight(1f).testTag("more_tool_screen"),
        )
        AttachmentTile(
          icon = Icons.Outlined.Brush,
          label = "Drawing Tools",
          onClick = { onSelectToolAction("draw_region") },
          modifier = Modifier.weight(1f).testTag("more_tool_drawing"),
        )
      }
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        AttachmentTile(
          icon = Icons.Outlined.Analytics,
          label = "Data Analysis",
          onClick = { onSelectToolAction("data_analysis") },
          modifier = Modifier.weight(1f).testTag("more_tool_data"),
        )
        AttachmentTile(
          icon = Icons.Outlined.CenterFocusWeak,
          label = "Select Screen",
          onClick = onStartScreenSelection,
          modifier = Modifier.weight(1f).testTag("more_tool_screen_selection"),
        )
        AttachmentTile(
          icon = Icons.Outlined.Navigation,
          label = "Maps Guide",
          onClick = onOpenJourneyGuide,
          modifier = Modifier.weight(1f).testTag("more_tool_journey_guide"),
        )
      }
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        AttachmentTile(
          icon = Icons.Outlined.NotificationsActive,
          label = "Find Phone",
          onClick = onStartPhoneFinder,
          modifier = Modifier.weight(1f).testTag("more_tool_find_phone"),
        )
        AttachmentTile(
          icon = Icons.Outlined.MusicNote,
          label = "YouTube Queue",
          onClick = onOpenYouTubeQueue,
          modifier = Modifier.weight(1f).testTag("more_tool_youtube_queue"),
        )
        AttachmentTile(
          icon = Icons.Outlined.Apps,
          label = "Mini-Apps",
          onClick = onOpenMiniAppStudio,
          modifier = Modifier.weight(1f).testTag("more_tool_mini_apps"),
        )
      }
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        AttachmentTile(
          icon = Icons.Outlined.Layers,
          label = "Floating Orb",
          onClick = onToggleFloatingOverlay,
          modifier = Modifier.weight(1f).testTag("more_tool_floating_orb"),
        )
        AttachmentTile(
          icon = Icons.Outlined.WarningAmber,
          label = "Emergency SOS",
          onClick = onOpenEmergencySos,
          modifier = Modifier.weight(1f).testTag("more_tool_emergency_sos"),
        )
        Spacer(modifier = Modifier.weight(1f))
      }
    }
  }
}

@Composable
private fun AttachmentTile(
  icon: ImageVector,
  label: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = LocalMousomiColors.current
  Surface(
    onClick = onClick,
    shape = RoundedCornerShape(18.dp),
    color = colors.activeChipContainer,
    modifier = modifier.height(86.dp),
  ) {
    Column(
      modifier = Modifier.fillMaxSize().padding(8.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.Center,
    ) {
      Icon(
        imageVector = icon,
        contentDescription = label,
        tint = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.size(24.dp),
      )
      Spacer(modifier = Modifier.height(8.dp))
      Text(
        text = label,
        style = MaterialTheme.typography.labelLarge,
        fontSize = 12.5.sp,
        maxLines = 1,
      )
    }
  }
}

@Composable
fun ProfileAccountDialog(
  authSession: com.example.domain.auth.AuthUserSession = com.example.domain.auth.AuthUserSession(),
  onOpenSettings: () -> Unit,
  onOpenPermissions: () -> Unit = {},
  onSignInWithGoogle: (() -> Unit)? = null,
  onSignOut: (() -> Unit)? = null,
  onDismiss: () -> Unit,
) {
  val colors = LocalMousomiColors.current
  val displayTitle =
    when {
      authSession.isSignedIn && authSession.displayName.isNotBlank() -> authSession.displayName
      authSession.isGuest -> "Guest User"
      else -> "Mousomi User"
    }
  val avatarInitial = displayTitle.firstOrNull()?.uppercaseChar()?.toString() ?: "M"
  val subtitleText =
    when {
      authSession.isSignedIn && !authSession.email.isNullOrBlank() -> authSession.email
      authSession.isGuest -> "Local Guest Mode • On-device storage"
      else -> "Mousomi AI • ${authSession.entitlementTier.label}"
    }

  Dialog(onDismissRequest = onDismiss) {
    Surface(
      shape = RoundedCornerShape(24.dp),
      color = MaterialTheme.colorScheme.surface,
      tonalElevation = 6.dp,
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column(
        modifier = Modifier.padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
      ) {
        Box(
          modifier = Modifier.size(56.dp).clip(CircleShape).background(colors.avatarOrange),
          contentAlignment = Alignment.Center,
        ) {
          Text(
            text = avatarInitial,
            color = Color.White,
            fontFamily = DisplayFontFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 24.sp,
          )
        }
        Spacer(modifier = Modifier.height(12.dp))
        Text(
          text = displayTitle,
          fontFamily = DisplayFontFamily,
          fontWeight = FontWeight.SemiBold,
          fontSize = 18.sp,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = subtitleText,
          style = MaterialTheme.typography.bodyMedium,
          color = colors.mutedText,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )

        Spacer(modifier = Modifier.height(18.dp))

        Button(
          onClick = {
            onDismiss()
            onOpenSettings()
          },
          shape = RoundedCornerShape(14.dp),
          colors = ButtonDefaults.buttonColors(containerColor = colors.liveButtonBlue),
          modifier = Modifier.fillMaxWidth().height(48.dp).testTag("open_settings_from_profile"),
        ) {
          Icon(Icons.Outlined.Settings, contentDescription = null, tint = Color.White)
          Spacer(modifier = Modifier.width(8.dp))
          Text("API Keys, Proxy & Settings", color = Color.White)
        }

        Spacer(modifier = Modifier.height(8.dp))

        OutlinedButton(
          onClick = {
            onDismiss()
            onOpenPermissions()
          },
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.fillMaxWidth().height(48.dp),
        ) {
          Icon(Icons.Outlined.Shield, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(8.dp))
          Text("Permissions & Privacy")
        }

        if ((authSession.isSignedIn || authSession.isGuest) && (onSignOut != null || onSignInWithGoogle != null)) {
          Spacer(modifier = Modifier.height(8.dp))
          OutlinedButton(
            onClick = {
              onDismiss()
              if (authSession.isGuest && onSignInWithGoogle != null) {
                onSignInWithGoogle()
              } else {
                onSignOut?.invoke()
              }
            },
            shape = RoundedCornerShape(14.dp),
            border =
              BorderStroke(
                1.dp,
                if (authSession.isGuest) colors.liveButtonBlue.copy(alpha = 0.65f)
                else MaterialTheme.colorScheme.error.copy(alpha = 0.6f),
              ),
            modifier =
              Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag(if (authSession.isGuest) "profile_sign_in_from_guest_button" else "profile_sign_out_button"),
          ) {
            Text(
              text = if (authSession.isGuest) "Sign in with Google" else "Sign Out",
              color = if (authSession.isGuest) colors.liveButtonBlue else MaterialTheme.colorScheme.error,
            )
          }
        }

        Spacer(modifier = Modifier.height(8.dp))

        OutlinedButton(
          onClick = onDismiss,
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.fillMaxWidth().height(48.dp),
        ) {
          Text("Close")
        }
      }
    }
  }
}

@Composable
fun VoiceInputDialog(
  hasAudioPermission: Boolean,
  voiceState: VoiceState,
  onStartListening: () -> Unit,
  onStopListening: () -> Unit,
  onUseTranscript: (String) -> Unit,
  onDismiss: () -> Unit,
) {
  val colors = LocalMousomiColors.current
  Dialog(onDismissRequest = onDismiss) {
    Surface(
      shape = RoundedCornerShape(24.dp),
      color = MaterialTheme.colorScheme.surface,
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column(
        modifier = Modifier.padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
      ) {
        Box(
          modifier = Modifier.size(64.dp).clip(CircleShape).background(colors.liveButtonBlue),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = Icons.Outlined.Mic,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(30.dp),
          )
        }
        Spacer(modifier = Modifier.height(14.dp))

        val headline =
          when {
            !hasAudioPermission -> "Microphone Permission Needed"
            voiceState is VoiceState.Listening -> "Listening…"
            voiceState is VoiceState.Error -> "Voice Input Issue"
            else -> "Ready for Voice Input"
          }

        Text(
          text = headline,
          fontFamily = DisplayFontFamily,
          fontWeight = FontWeight.Medium,
          fontSize = 18.sp,
          textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(6.dp))

        val bodyText =
          when {
            !hasAudioPermission ->
              "Grant microphone permission to dictate prompts in English, Bengali, or Hindi."
            voiceState is VoiceState.Listening && voiceState.partialTranscript.isNotBlank() ->
              "\"${voiceState.partialTranscript}\""
            voiceState is VoiceState.Listening -> "Speak clearly now…"
            voiceState is VoiceState.Error -> voiceState.message
            else -> "Tap Start Listening to dictate with Android SpeechRecognizer."
          }

        Text(
          text = bodyText,
          style = MaterialTheme.typography.bodyMedium,
          color = colors.mutedText,
          textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(16.dp))

        if (hasAudioPermission) {
          Button(
            onClick = {
              if (voiceState is VoiceState.Listening) onStopListening() else onStartListening()
            },
            shape = CircleShape,
            modifier = Modifier.fillMaxWidth().height(48.dp),
          ) {
            Text(if (voiceState is VoiceState.Listening) "Stop Listening" else "Start Listening")
          }
          Spacer(modifier = Modifier.height(8.dp))
        }

        OutlinedButton(
          onClick = {
            onUseTranscript("Make a cutout phone wallpaper")
            onDismiss()
          },
          shape = CircleShape,
          modifier = Modifier.fillMaxWidth().height(44.dp),
        ) {
          Text("Insert Sample Prompt")
        }
        TextButton(onClick = onDismiss) {
          Text("Close")
        }
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GeminiLiveOverlay(
  voiceState: VoiceState,
  voiceRmsNormalized: Float = 0f,
  isThinking: Boolean = false,
  isPaused: Boolean = false,
  isMuted: Boolean = false,
  selectedModelLabel: String = "Mousomi Auto",
  voiceGender: VoiceGender = VoiceGender.FEMALE,
  latestAssistantText: String = "",
  latestUserText: String = "",
  liveWelcomeBanner: String = "",
  onDismissWelcomeBanner: () -> Unit = {},
  showTranscript: Boolean = true,
  onSelectVoiceGender: (VoiceGender) -> Unit = {},
  onStartListening: () -> Unit,
  onStopListening: () -> Unit,
  onTogglePause: () -> Unit = {},
  onToggleMute: () -> Unit = {},
  onSendFollowUp: (String) -> Unit = {},
  onOpenCamera: () -> Unit = {},
  onRunDeepSearch: () -> Unit = {},
  onMinimize: () -> Unit = {},
  onEmergencyStop: () -> Unit = {},
  onClose: () -> Unit,
  audioMetrics: VoiceAudioMetrics = VoiceAudioMetrics.SILENT,
  reactiveFrame: OrbReactiveFrame? = null,
  liveConnectionState: LiveConnectionState = LiveConnectionState.Disconnected,
  liveElapsedSeconds: Long = 0L,
  isScreenShareActive: Boolean = false,
  onShareScreenWithLive: () -> Unit = {},
  onRequestOverlayPermission: (() -> Unit)? = null,
  isVideoCameraEnabled: Boolean = false,
  liveCapturedPhotos: List<String> = emptyList(),
  liveSelectedPhotoIndex: Int = -1,
  onToggleVideoCamera: () -> Unit = {},
  onLiveCameraCapturePhoto: (File) -> Unit = {},
  onSelectLivePhoto: (Int) -> Unit = {},
  onOpenLiveLens: () -> Unit = {},
  onRunSoundFix: () -> Unit = {},
  isTranslationMode: Boolean = false,
  translationDirection: LiveTranslationDirection = LiveTranslationDirection.BENGALI_ENGLISH,
  onToggleTranslationMode: () -> Unit = {},
  onSelectTranslationDirection: (LiveTranslationDirection) -> Unit = {},
  activeVoicePreset: NaturalVoicePreset = NaturalVoicePreset.AOEDE,
  autoSwitchVoiceDaily: Boolean = false,
  onSelectVoicePreset: (NaturalVoicePreset) -> Unit = {},
  onToggleAutoSwitchVoiceDaily: (Boolean) -> Unit = {},
  onSleepStandby: () -> Unit = {},
) {
  BackHandler(onBack = onClose)

  val context = LocalContext.current
  val canDrawOverlays = remember(context) { runCatching { Settings.canDrawOverlays(context) }.getOrDefault(false) }
  var hasCameraPermission by remember {
    mutableStateOf(
      ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
        PackageManager.PERMISSION_GRANTED
    )
  }
  val cameraPermissionLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
      hasCameraPermission = granted
      if (granted && !isVideoCameraEnabled) {
        onToggleVideoCamera()
      }
    }
  var followUpText by remember { mutableStateOf("") }
  var isFollowUpFocused by remember { mutableStateOf(false) }
  var showControlsDrawer by remember { mutableStateOf(false) }
  var transcriptVisible by remember { mutableStateOf(showTranscript) }
  var welcomeAutoDismissed by remember(liveWelcomeBanner) { mutableStateOf(false) }
  val isActivelyTyping = followUpText.isNotEmpty() || isFollowUpFocused

  androidx.compose.runtime.LaunchedEffect(liveWelcomeBanner) {
    if (liveWelcomeBanner.isNotBlank()) {
      delay(5_000L)
      welcomeAutoDismissed = true
      onDismissWelcomeBanner()
    }
  }
  androidx.compose.runtime.LaunchedEffect(isActivelyTyping) {
    if (isActivelyTyping && liveWelcomeBanner.isNotBlank()) {
      welcomeAutoDismissed = true
      onDismissWelcomeBanner()
    }
  }

  if (isVideoCameraEnabled) {
    LiveVideoCameraStage(
      hasCameraPermission = hasCameraPermission,
      voiceState = voiceState,
      voiceRmsNormalized = voiceRmsNormalized,
      isThinking = isThinking,
      isPaused = isPaused,
      isMuted = isMuted,
      isScreenShareActive = isScreenShareActive,
      liveElapsedSeconds = liveElapsedSeconds,
      latestAssistantText = latestAssistantText,
      capturedPhotoPaths = liveCapturedPhotos,
      selectedPhotoIndex = liveSelectedPhotoIndex,
      onRequestCameraPermission = { cameraPermissionLauncher.launch(Manifest.permission.CAMERA) },
      onToggleVideoCamera = onToggleVideoCamera,
      onCaptureNextPhoto = onLiveCameraCapturePhoto,
      onSelectCapturedPhoto = onSelectLivePhoto,
      onShareScreenWithLive = onShareScreenWithLive,
      onTogglePause = onTogglePause,
      onToggleMute = onToggleMute,
      onOpenLiveLens = onOpenLiveLens,
      onMinimize = onMinimize,
      onClose = onClose,
    )
    return
  }

  val liveAmplitude =
    if (isPaused || isMuted) 0f
    else (reactiveFrame?.reactiveAmplitude ?: voiceRmsNormalized)

  val effectiveFrame =
    reactiveFrame
      ?: OrbReactiveFrame(
        reactiveAmplitude = liveAmplitude,
        lowBandEnergy = audioMetrics.lowBandEnergy,
        midBandEnergy = audioMetrics.midBandEnergy,
        highBandEnergy = audioMetrics.highBandEnergy,
        sessionPhase =
          when {
            isPaused -> LiveSessionPhase.PAUSED
            isThinking -> LiveSessionPhase.AI_PROCESSING
            voiceState is VoiceState.Speaking -> LiveSessionPhase.AI_SPEAKING
            voiceState is VoiceState.Listening -> LiveSessionPhase.LISTENING
            else -> LiveSessionPhase.IDLE
          },
      )

  val authenticStatusLabel =
    when {
      isPaused -> "Paused"
      isMuted -> "Muted"
      liveConnectionState is LiveConnectionState.Connecting ||
        effectiveFrame.sessionPhase == LiveSessionPhase.CONNECTING -> "Connecting…"
      liveConnectionState is LiveConnectionState.Reconnecting ||
        effectiveFrame.sessionPhase == LiveSessionPhase.RECONNECTING -> "Reconnecting…"
      liveConnectionState is LiveConnectionState.Failed -> "Connection Issue"
      voiceState is VoiceState.Speaking ||
        effectiveFrame.sessionPhase == LiveSessionPhase.AI_SPEAKING -> "AI Speaking"
      effectiveFrame.sessionPhase == LiveSessionPhase.USER_SPEAKING -> "Speech Active"
      isThinking || effectiveFrame.sessionPhase == LiveSessionPhase.AI_PROCESSING -> "Thinking"
      voiceState is VoiceState.Listening ||
        effectiveFrame.sessionPhase == LiveSessionPhase.LISTENING -> "Listening"
      liveConnectionState is LiveConnectionState.Connected -> "Connected"
      liveConnectionState is LiveConnectionState.FallbackContinuous -> "Voice Active"
      voiceState is VoiceState.Error && voiceState.isRecoverableSilence -> "Reconnecting…"
      voiceState is VoiceState.Error -> "Mic Issue"
      else -> "Live Ready"
    }

  val edgeParams: EdgeLightRenderParams =
    EdgeLightStateMapper.resolve(
      config =
        EdgeLightConfig(
          enabled = true,
          assistantEdgeGlowEnabled = true,
          preset = EdgeLightPreset.GEMINI_FLOW,
          intensity = EdgeLightIntensity.BRIGHT,
          brightness = 0.72f,
          borderThicknessDp = 5.0f,
          cornerRadiusDp = 42f,
        ),
      responseState = if (isThinking) AiResponseState.Thinking() else AiResponseState.Idle,
      voiceState = voiceState,
      voiceRmsNormalized = liveAmplitude,
      screenShareStatus = if (isScreenShareActive) ScreenShareStatus.ACTIVE else ScreenShareStatus.STOPPED,
      notificationAlertActive = false,
      isSystemPowerSave = false,
      currentHour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY),
      forcePreview = true,
    )

  val bottomInsets = WindowInsets.navigationBars.union(WindowInsets.ime)
  val liveGlassColor = Color(0xFF0E1526).copy(alpha = 0.48f)

  Box(
    modifier =
      Modifier
        .fillMaxSize()
        .background(Color(0xFF060912).copy(alpha = 0.90f))
        .testTag("mousomi_live_overlay")
  ) {
    // Subtle atmospheric bottom radial glow (matching 0:10-0:14 of the reference video)
    GeminiLiveAuroraWave(
      amplitude = liveAmplitude,
      modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(230.dp),
    )

    // Clean crisp official Google 4-color / Cyan-Blue-Violet perimeter Edge Light
    EdgeLightPerimeterOverlay(params = edgeParams)

    Column(modifier = Modifier.fillMaxSize()) {
      // Clean Top Bar (Status + Timer on Left | Minimize + Pause on Right — zero collisions)
      Row(
        modifier =
          Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 12.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      LiquidGlassSurface(
        onClick = { showControlsDrawer = !showControlsDrawer },
        shape = CircleShape,
        cornerRadiusDp = 20.dp,
        baseTint = liveGlassColor,
        glowAlpha = 0.44f,
        glowBlurDp = 9.dp,
        blurRadius = 18.dp,
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(7.dp),
        ) {
          GeminiFourPointSparkle(size = 16.dp, animated = !isPaused)
          Text(
            text = authenticStatusLabel,
            color = if (isPaused || liveConnectionState is LiveConnectionState.Failed) WarmAmber else Color.White,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Medium,
          )
          if (liveElapsedSeconds > 0L) {
            Text(
              text = "• ${LiveVoiceSessionManager.formatElapsedMmSs(liveElapsedSeconds)}",
              color = NeonCyan.copy(alpha = 0.90f),
              style = MaterialTheme.typography.labelSmall,
              modifier = Modifier.testTag("live_overlay_timer_pill"),
            )
          }
        }
      }

      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        LiquidGlassSurface(
          onClick = { showControlsDrawer = !showControlsDrawer },
          shape = CircleShape,
          cornerRadiusDp = 20.dp,
          baseTint = if (showControlsDrawer) NeonCyan.copy(alpha = 0.35f) else liveGlassColor,
          glowAlpha = 0.42f,
          glowBlurDp = 8.dp,
          blurRadius = 18.dp,
          modifier = Modifier.size(40.dp).testTag("live_overlay_menu_button"),
        ) {
          Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Icon(
              imageVector = Icons.Rounded.Menu,
              contentDescription = "Live Options Menu",
              tint = Color.White,
              modifier = Modifier.size(20.dp),
            )
          }
        }

        LiquidGlassSurface(
          onClick = {
            if (isPaused) onTogglePause()
            else if (voiceState !is VoiceState.Listening && !isThinking) onStartListening()
            else onTogglePause()
          },
          shape = CircleShape,
          cornerRadiusDp = 20.dp,
          baseTint = if (isPaused) NeonCyan.copy(alpha = 0.78f) else liveGlassColor,
          glowAlpha = 0.42f,
          glowBlurDp = 8.dp,
          blurRadius = 18.dp,
          modifier = Modifier.size(40.dp).testTag("live_pause_toggle_button"),
        ) {
          Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Icon(
              imageVector = if (isPaused) Icons.Outlined.PlayArrow else Icons.Outlined.Pause,
              contentDescription = if (isPaused) "Resume Live Voice" else "Pause Live Voice",
              tint = if (isPaused) Color.Black else Color.White,
              modifier = Modifier.size(20.dp),
            )
          }
        }

        LiquidGlassSurface(
          onClick = onMinimize,
          shape = CircleShape,
          cornerRadiusDp = 20.dp,
          baseTint = liveGlassColor,
          glowAlpha = 0.42f,
          glowBlurDp = 8.dp,
          blurRadius = 18.dp,
          modifier = Modifier.size(40.dp).testTag("minimize_gemini_live_button"),
        ) {
          Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Icon(
              imageVector = Icons.Outlined.CloseFullscreen,
              contentDescription = "Minimize Live Assistant",
              tint = Color.White,
              modifier = Modifier.size(18.dp),
            )
          }
        }
      }
    }

    // Centered Focus Stage: Sparkle, Mousomi Live, Voice Equalizer & Optional Live Captions
    Box(
      modifier = Modifier.weight(1f).fillMaxWidth(),
      contentAlignment = Alignment.Center,
    ) {
      Column(
        modifier =
          Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
      GeminiFourPointSparkle(size = 48.dp, animated = !isPaused)
      Text(
        text = "Mousomi Live",
        style =
          TextStyle(
            brush = Brush.linearGradient(listOf(Color(0xFF4285F4), Color(0xFF00D9FF), Color(0xFFA855F7))),
            fontFamily = DisplayFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 26.sp,
          ),
      )
      Box(modifier = Modifier.testTag("live_audio_waveform")) {
        VoiceWaveform(
          isActive =
            !isPaused &&
              !isMuted &&
              (voiceState is VoiceState.Listening || voiceState is VoiceState.Speaking || isThinking),
          rmsNormalized = liveAmplitude,
          accentColor = if (isPaused || isMuted) WarmAmber else Color(0xFFE2E8F0),
          barCount = 14,
        )
      }

      val partialUser = (voiceState as? VoiceState.Listening)?.partialTranscript.orEmpty()
      val activeUserTranscript = partialUser.ifBlank { latestUserText.trim() }

      if (activeUserTranscript.isNotBlank() || latestAssistantText.isNotBlank()) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.Center,
        ) {
          LiquidGlassSurface(
            onClick = { transcriptVisible = !transcriptVisible },
            shape = CircleShape,
            cornerRadiusDp = 18.dp,
            baseTint = if (transcriptVisible) Color(0xFF102A43).copy(alpha = 0.62f) else liveGlassColor,
            glowAlpha = 0.36f,
            glowBlurDp = 7.dp,
            blurRadius = 16.dp,
            modifier = Modifier.heightIn(min = 48.dp).testTag("live_transcript_toggle"),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Icon(
                imageVector = Icons.Outlined.ClosedCaption,
                contentDescription = if (transcriptVisible) "Hide Live Transcript" else "Show Live Transcript",
                tint = if (transcriptVisible) NeonCyan else Color.White.copy(alpha = 0.85f),
                modifier = Modifier.size(16.dp),
              )
              Text(
                text = if (transcriptVisible) "Hide Transcript" else "Show Transcript",
                color = Color.White,
                style = MaterialTheme.typography.labelMedium,
              )
            }
          }
        }
      }

      val liveErrorMessage =
        when {
          liveConnectionState is LiveConnectionState.Failed &&
            voiceState !is VoiceState.Listening &&
            voiceState !is VoiceState.Speaking -> liveConnectionState.message
          voiceState is VoiceState.Error && !voiceState.isRecoverableSilence -> voiceState.message
          else -> null
        }
      if (liveWelcomeBanner.isNotBlank() && !welcomeAutoDismissed && !isActivelyTyping) {
        Surface(
          shape = RoundedCornerShape(18.dp),
          color = Color(0xFF102240).copy(alpha = 0.88f),
          border = BorderStroke(1.dp, NeonCyan.copy(alpha = 0.36f)),
          modifier = Modifier.fillMaxWidth().testTag("live_welcome_banner_card"),
        ) {
          Text(
            text = liveWelcomeBanner,
            color = Color.White.copy(alpha = 0.94f),
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
          )
        }
      }

      if (!liveErrorMessage.isNullOrBlank() && !isActivelyTyping) {
        Surface(
          shape = RoundedCornerShape(18.dp),
          color = Color(0xFF2B1418).copy(alpha = 0.90f),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.55f)),
          modifier = Modifier.fillMaxWidth().testTag("live_error_banner"),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Text(
              text = liveErrorMessage,
              color = Color.White.copy(alpha = 0.92f),
              style = MaterialTheme.typography.bodySmall,
              modifier = Modifier.weight(1f),
            )
            OutlinedButton(
              onClick = {
                if (isPaused) onTogglePause()
                onStartListening()
              },
              border = BorderStroke(1.dp, NeonCyan.copy(alpha = 0.55f)),
              modifier = Modifier.heightIn(min = 48.dp).testTag("live_error_retry_button"),
            ) {
              Text("Retry", color = NeonCyan, style = MaterialTheme.typography.labelMedium)
            }
          }
        }
      }

      if (transcriptVisible && !isActivelyTyping && (activeUserTranscript.isNotBlank() || latestAssistantText.isNotBlank())) {
        Surface(
          shape = RoundedCornerShape(20.dp),
          color = Color(0xFF121622).copy(alpha = 0.86f),
          border = BorderStroke(0.9.dp, Color.White.copy(alpha = 0.12f)),
          modifier = Modifier.fillMaxWidth().heightIn(max = 180.dp).testTag("live_transcription_card"),
        ) {
          Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            if (activeUserTranscript.isNotBlank()) {
              Text(
                text = "You: \"$activeUserTranscript\"",
                color = Color(0xFF38BDF8),
                style = MaterialTheme.typography.bodySmall,
              )
            }
            if (latestAssistantText.isNotBlank()) {
              Text(
                text = "Mousomi: $latestAssistantText",
                color = Color.White.copy(alpha = 0.94f),
                style = MaterialTheme.typography.bodyMedium,
              )
            }
          }
        }
      }
      }
    }

    // Clean Bottom Live Section: Options Drawer (on '+') + Live Action Pills + Video-Exact 5-Element Live Dock
    Column(
      modifier =
        Modifier
          .fillMaxWidth()
          .windowInsetsPadding(bottomInsets)
          .padding(horizontal = 16.dp, vertical = 14.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      if (showControlsDrawer) {
        LiquidGlassSurface(
          shape = RoundedCornerShape(24.dp),
          cornerRadiusDp = 24.dp,
          baseTint = Color(0xFF0E1424).copy(alpha = 0.58f),
          glowAlpha = 0.50f,
          glowBlurDp = 10.dp,
          blurRadius = 22.dp,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
              text =
                "${activeVoicePreset.displayLabel} (${activeVoicePreset.subtitle})" +
                  (if (autoSwitchVoiceDaily) " • Auto Daily" else "") +
                  " • $selectedModelLabel",
              color = Color.White.copy(alpha = 0.85f),
              style = MaterialTheme.typography.labelSmall,
            )
            Row(
              modifier = Modifier.horizontalScroll(rememberScrollState()),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              FilterChip(
                selected = autoSwitchVoiceDaily,
                onClick = { onToggleAutoSwitchVoiceDaily(!autoSwitchVoiceDaily) },
                label = { Text(if (autoSwitchVoiceDaily) "Auto Daily: On" else "Auto Daily") },
                colors =
                  FilterChipDefaults.filterChipColors(
                    selectedContainerColor = Color(0xFF06B6D4).copy(alpha = 0.30f),
                    selectedLabelColor = Color.White,
                    labelColor = Color.White.copy(alpha = 0.80f),
                  ),
                modifier = Modifier.testTag("live_voice_auto_daily_chip"),
              )
              NaturalVoicePreset.entries.forEach { preset ->
                FilterChip(
                  selected = activeVoicePreset == preset,
                  onClick = { onSelectVoicePreset(preset) },
                  label = { Text(preset.apiVoiceName) },
                  colors =
                    FilterChipDefaults.filterChipColors(
                      selectedContainerColor = Color(0xFF287BFF).copy(alpha = 0.28f),
                      selectedLabelColor = Color.White,
                      labelColor = Color.White.copy(alpha = 0.78f),
                    ),
                  modifier = Modifier.testTag("live_voice_preset_${preset.name}"),
                )
              }
            }
            Row(
              modifier = Modifier.horizontalScroll(rememberScrollState()),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              OutlinedButton(
                onClick = {
                  showControlsDrawer = false
                  onOpenCamera()
                },
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
              ) {
                Icon(Icons.Outlined.CameraAlt, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Camera Vision", color = Color.White, style = MaterialTheme.typography.labelMedium)
              }
              OutlinedButton(
                onClick = {
                  showControlsDrawer = false
                  onRunDeepSearch()
                },
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
              ) {
                Icon(Icons.Outlined.Public, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Deep Research", color = Color.White, style = MaterialTheme.typography.labelMedium)
              }
              OutlinedButton(
                onClick = {
                  showControlsDrawer = false
                  onSleepStandby()
                },
                border = BorderStroke(1.dp, Color(0xFF38BDF8).copy(alpha = 0.45f)),
                modifier = Modifier.testTag("live_sleep_standby_button"),
              ) {
                Text("Standby", color = Color(0xFFBAE6FD), style = MaterialTheme.typography.labelMedium)
              }
            }
            Row(
              modifier =
                Modifier
                  .fillMaxWidth()
                  .clip(RoundedCornerShape(24.dp))
                  .background(Color(0xFF1D2230))
                  .padding(horizontal = 12.dp, vertical = 6.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Box(modifier = Modifier.weight(1f)) {
                if (followUpText.isEmpty()) {
                  Text(
                    text = "Ask MOUSOMI...",
                    color = Color.White.copy(alpha = 0.52f),
                    fontSize = 14.sp,
                  )
                }
                BasicTextField(
                  value = followUpText,
                  onValueChange = { followUpText = it },
                  textStyle = TextStyle(color = Color.White, fontSize = 14.sp),
                  cursorBrush = SolidColor(NeonCyan),
                  maxLines = 2,
                  keyboardOptions =
                    KeyboardOptions(
                      capitalization = KeyboardCapitalization.Sentences,
                      imeAction = ImeAction.Send,
                    ),
                  keyboardActions =
                    KeyboardActions(
                      onSend = {
                        val q = followUpText.trim()
                        if (q.isNotEmpty()) {
                          followUpText = ""
                          showControlsDrawer = false
                          onSendFollowUp(q)
                        }
                      }
                    ),
                  modifier =
                    Modifier
                      .fillMaxWidth()
                      .onFocusChanged { focusState ->
                        isFollowUpFocused = focusState.isFocused
                        if (focusState.isFocused) {
                          welcomeAutoDismissed = true
                          onDismissWelcomeBanner()
                        }
                      }
                      .testTag("live_follow_up_input"),
                )
              }
              IconButton(
                onClick = {
                  val q = followUpText.trim()
                  if (q.isNotEmpty()) {
                    followUpText = ""
                    showControlsDrawer = false
                    onSendFollowUp(q)
                  }
                },
                modifier = Modifier.size(34.dp).testTag("live_follow_up_send"),
              ) {
                Icon(
                  imageVector = Icons.AutoMirrored.Rounded.Send,
                  contentDescription = "Send follow-up",
                  tint = NeonCyan,
                  modifier = Modifier.size(18.dp),
                )
              }
            }
          }
        }
      }

      if (isTranslationMode) {
        Row(
          modifier =
            Modifier
              .fillMaxWidth()
              .horizontalScroll(rememberScrollState())
              .testTag("live_translation_directions_row"),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          LiveTranslationDirection.entries.forEach { dir ->
            val selected = dir == translationDirection
            FilterChip(
              selected = selected,
              onClick = { onSelectTranslationDirection(dir) },
              label = { Text(dir.shortLabel, fontSize = 12.sp) },
              leadingIcon = {
                Icon(
                  imageVector = Icons.Outlined.Translate,
                  contentDescription = null,
                  modifier = Modifier.size(15.dp),
                )
              },
              colors =
                FilterChipDefaults.filterChipColors(
                  selectedContainerColor = Color(0xFF00D9FF).copy(alpha = 0.25f),
                  selectedLabelColor = Color.White,
                  selectedLeadingIconColor = Color(0xFF00D9FF),
                  labelColor = Color.White.copy(alpha = 0.78f),
                ),
              modifier = Modifier.testTag("live_translate_dir_${dir.name}"),
            )
          }
        }
      }

      // Live Mode Liquid Glass Action Pills (Share Screen + Float Over Apps + Live Video + Live Lens + Translate)
      FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        LiquidGlassSurface(
          onClick = onShareScreenWithLive,
          shape = CircleShape,
          cornerRadiusDp = 22.dp,
          baseTint = if (isScreenShareActive) Color(0xFF0E294D).copy(alpha = 0.64f) else liveGlassColor,
          glowAlpha = if (isScreenShareActive) 0.64f else 0.44f,
          glowBlurDp = 9.dp,
          blurRadius = 18.dp,
          modifier = Modifier.testTag("live_share_screen_pill"),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Outlined.ScreenShare,
              contentDescription = null,
              tint = if (isScreenShareActive) Color(0xFF00D9FF) else Color.White.copy(alpha = 0.92f),
              modifier = Modifier.size(17.dp),
            )
            Text(
              text = if (isScreenShareActive) "Stop Screen Share" else "Share screen with Live",
              color = Color.White,
              fontSize = 13.sp,
              fontWeight = FontWeight.Medium,
            )
          }
        }

        if (!canDrawOverlays) {
          LiquidGlassSurface(
            onClick = {
              if (onRequestOverlayPermission != null) {
                onRequestOverlayPermission()
              } else {
                val intent =
                  Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:${context.packageName}"),
                  ).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                  }
                runCatching { context.startActivity(intent) }
              }
            },
            shape = CircleShape,
            cornerRadiusDp = 22.dp,
            baseTint = Color(0xFF102242).copy(alpha = 0.56f),
            glowAlpha = 0.52f,
            glowBlurDp = 9.dp,
            blurRadius = 18.dp,
            modifier = Modifier.testTag("live_float_over_apps_pill"),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 13.dp, vertical = 9.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Icon(
                imageVector = Icons.Outlined.Layers,
                contentDescription = "Float Over Apps",
                tint = Color(0xFF38BDF8),
                modifier = Modifier.size(16.dp),
              )
              Text(
                text = "Float Over Apps",
                color = Color.White,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
              )
            }
          }
        }

        LiquidGlassSurface(
          onClick = {
            if (hasCameraPermission) {
              onToggleVideoCamera()
            } else {
              cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
            }
          },
          shape = CircleShape,
          cornerRadiusDp = 22.dp,
          baseTint = liveGlassColor,
          glowAlpha = 0.40f,
          glowBlurDp = 8.dp,
          blurRadius = 18.dp,
          modifier = Modifier.testTag("live_video_toggle_button"),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Icon(
              imageVector = Icons.Outlined.CameraAlt,
              contentDescription = "Open Live Video Camera",
              tint = Color(0xFF4285F4),
              modifier = Modifier.size(17.dp),
            )
            Text(
              text = "Live Video",
              color = Color.White,
              fontSize = 13.sp,
              fontWeight = FontWeight.Medium,
            )
          }
        }

        LiquidGlassSurface(
          onClick = onOpenLiveLens,
          shape = CircleShape,
          cornerRadiusDp = 22.dp,
          baseTint = liveGlassColor,
          glowAlpha = 0.40f,
          glowBlurDp = 8.dp,
          blurRadius = 18.dp,
          modifier = Modifier.testTag("live_open_lens_button"),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Icon(
              imageVector = Icons.Outlined.CenterFocusWeak,
              contentDescription = "Open Live Lens",
              tint = Color.White.copy(alpha = 0.92f),
              modifier = Modifier.size(17.dp),
            )
            Text(
              text = "Live Lens",
              color = Color.White,
              fontSize = 13.sp,
              fontWeight = FontWeight.Medium,
            )
          }
        }

        LiquidGlassSurface(
          onClick = onToggleTranslationMode,
          shape = CircleShape,
          cornerRadiusDp = 22.dp,
          baseTint = if (isTranslationMode) Color(0xFF0E294D).copy(alpha = 0.68f) else liveGlassColor,
          glowAlpha = if (isTranslationMode) 0.66f else 0.42f,
          glowBlurDp = 9.dp,
          blurRadius = 18.dp,
          modifier = Modifier.testTag("live_translate_toggle_button"),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Icon(
              imageVector = Icons.Outlined.Translate,
              contentDescription = "Live Translation",
              tint = if (isTranslationMode) Color(0xFF00D9FF) else Color.White.copy(alpha = 0.92f),
              modifier = Modifier.size(17.dp),
            )
            Text(
              text = if (isTranslationMode) translationDirection.shortLabel else "Translate",
              color = Color.White,
              fontSize = 13.sp,
              fontWeight = FontWeight.Medium,
            )
          }
        }
      }

      // Video-Exact 5-Element Centered Live Control Dock: [ + ] [Screen] [Glowing Pill] [Mic] [ × ]
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        // 1. Plus Options (+)
        LiquidGlassSurface(
          onClick = { showControlsDrawer = !showControlsDrawer },
          shape = CircleShape,
          cornerRadiusDp = 24.dp,
          baseTint = if (showControlsDrawer) Color(0xFF283552).copy(alpha = 0.72f) else liveGlassColor,
          glowAlpha = 0.42f,
          glowBlurDp = 8.dp,
          blurRadius = 18.dp,
          modifier = Modifier.size(48.dp).testTag("live_plus_options_button"),
        ) {
          Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Icon(
              imageVector = Icons.Rounded.Add,
              contentDescription = "Live options",
              tint = Color.White,
              modifier = Modifier.size(22.dp),
            )
          }
        }

        // 2. Quick Screen Share Toggle Icon (matches video 0:11)
        LiquidGlassSurface(
          onClick = onShareScreenWithLive,
          shape = CircleShape,
          cornerRadiusDp = 24.dp,
          baseTint = if (isScreenShareActive) Color(0xFF102A4C).copy(alpha = 0.68f) else liveGlassColor,
          glowAlpha = if (isScreenShareActive) 0.62f else 0.42f,
          glowBlurDp = 9.dp,
          blurRadius = 18.dp,
          modifier = Modifier.size(48.dp),
        ) {
          Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Icon(
              imageVector = Icons.AutoMirrored.Outlined.ScreenShare,
              contentDescription = if (isScreenShareActive) "Stop Screen Share" else "Share screen",
              tint = if (isScreenShareActive) Color(0xFF00D9FF) else Color.White,
              modifier = Modifier.size(21.dp),
            )
          }
        }

        // 3. Center Glowing Google RGB + Cyan Liquid Glass Live Capsule
        LiquidGlassSurface(
          onClick = {
            if (isPaused) onTogglePause()
            else if (voiceState !is VoiceState.Listening && !isThinking) onStartListening()
            else onToggleMute()
          },
          shape = CircleShape,
          cornerRadiusDp = 26.dp,
          baseTint = Color(0xFF123678).copy(alpha = (0.58f + liveAmplitude * 0.26f).coerceIn(0.55f, 0.86f)),
          glowAlpha = 0.72f,
          glowStrokeDp = 3.2.dp,
          glowBlurDp = 12.dp,
          blurRadius = 20.dp,
          borderWidth = 1.3.dp,
          modifier = Modifier.width(108.dp).height(52.dp).testTag("live_center_glow_capsule"),
        ) {
          Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            GeminiFourPointSparkle(size = 24.dp, animated = !isPaused && !isMuted)
          }
        }

        // 4. Mic Mute / Unmute
        LiquidGlassSurface(
          onClick = onToggleMute,
          shape = CircleShape,
          cornerRadiusDp = 24.dp,
          baseTint = if (isMuted) Color(0xFF3B2314).copy(alpha = 0.68f) else liveGlassColor,
          glowAlpha = if (isMuted) 0.36f else 0.46f,
          glowBlurDp = 8.dp,
          blurRadius = 18.dp,
          modifier = Modifier.size(48.dp).testTag("live_mute_toggle_button"),
        ) {
          Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Icon(
              imageVector = if (isMuted) Icons.Outlined.MicOff else Icons.Outlined.Mic,
              contentDescription = if (isMuted) "Unmute" else "Mute",
              tint = if (isMuted) WarmAmber else Color.White,
              modifier = Modifier.size(21.dp),
            )
          }
        }

        // 5. End Live ( × )
        LiquidGlassSurface(
          onClick = {
            onEmergencyStop()
            onClose()
          },
          shape = CircleShape,
          cornerRadiusDp = 24.dp,
          baseTint = Color(0xFF42141E).copy(alpha = 0.62f),
          glowColors = listOf(Color(0xFFEA4335), Color(0xFFD946EF), Color(0xFFFBBC05), Color(0xFFEA4335)),
          glowAlpha = 0.46f,
          glowBlurDp = 8.dp,
          blurRadius = 18.dp,
          modifier = Modifier.size(48.dp).testTag("close_gemini_live_button"),
        ) {
          Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Icon(
              imageVector = Icons.Rounded.Close,
              contentDescription = "End Live Voice",
              tint = Color.White,
              modifier = Modifier.size(22.dp),
            )
          }
        }
      }
    }
    }
  }
}

@Composable
fun MinimizedGeminiLivePill(
  voiceState: VoiceState,
  voiceRmsNormalized: Float,
  isThinking: Boolean,
  isPaused: Boolean = false,
  isMuted: Boolean = false,
  audioMetrics: VoiceAudioMetrics,
  onStartListening: () -> Unit,
  onStopListening: () -> Unit,
  onTogglePause: () -> Unit = {},
  onToggleMute: () -> Unit = {},
  onExpand: () -> Unit,
  onClose: () -> Unit,
  modifier: Modifier = Modifier,
  reactiveFrame: OrbReactiveFrame? = null,
) {
  var offsetX by remember { mutableStateOf(0f) }
  var offsetY by remember { mutableStateOf(0f) }

  Surface(
    shape = CircleShape,
    color = Color(0xFF071330).copy(alpha = 0.94f),
    border = BorderStroke(1.2.dp, (if (isPaused) WarmAmber else NeonCyan).copy(alpha = 0.72f)),
    tonalElevation = 8.dp,
    modifier =
      modifier
        .offset { IntOffset(offsetX.roundToInt(), offsetY.roundToInt()) }
        .pointerInput(Unit) {
          detectDragGestures { change, dragAmount ->
            change.consume()
            offsetX += dragAmount.x
            offsetY += dragAmount.y
          }
        }
        .testTag("gemini_live_floating_pill"),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      AnimatedAIOrb(
        voiceState = if (isPaused) VoiceState.Idle else voiceState,
        voiceRmsNormalized =
          if (isPaused || isMuted) 0f else (reactiveFrame?.reactiveAmplitude ?: voiceRmsNormalized),
        isThinking = !isPaused && isThinking,
        isMuted = isMuted || isPaused,
        orbSize = 34.dp,
        audioMetrics = audioMetrics,
        reactiveFrame = reactiveFrame,
      )
      Text(
        text =
          when {
            isPaused -> "Paused"
            isMuted -> "Muted"
            reactiveFrame?.sessionPhase == LiveSessionPhase.CONNECTING -> "Connecting"
            reactiveFrame?.sessionPhase == LiveSessionPhase.RECONNECTING -> "Reconnecting"
            isThinking || reactiveFrame?.sessionPhase == LiveSessionPhase.AI_PROCESSING -> "Thinking"
            voiceState is VoiceState.Speaking ||
              reactiveFrame?.sessionPhase == LiveSessionPhase.AI_SPEAKING -> "Speaking"
            voiceState is VoiceState.Listening ||
              reactiveFrame?.sessionPhase == LiveSessionPhase.LISTENING ||
              reactiveFrame?.sessionPhase == LiveSessionPhase.USER_SPEAKING -> "Listening"
            else -> "Live"
          },
        color = Color.White,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.SemiBold,
      )
      IconButton(
        onClick = onToggleMute,
        modifier = Modifier.size(34.dp),
      ) {
        Icon(
          imageVector = if (isMuted) Icons.Outlined.MicOff else Icons.Outlined.Mic,
          contentDescription = if (isMuted) "Unmute Live Voice" else "Mute Live Voice",
          tint = if (isMuted) Color(0xFFFCA5A5) else NeonCyan,
          modifier = Modifier.size(18.dp),
        )
      }
      IconButton(
        onClick = onTogglePause,
        modifier = Modifier.size(34.dp),
      ) {
        Icon(
          imageVector = if (isPaused) Icons.Outlined.Mic else Icons.Rounded.Stop,
          contentDescription = if (isPaused) "Resume Live Voice" else "Pause Live Voice",
          tint = if (isPaused) NeonCyan else WarmAmber,
          modifier = Modifier.size(18.dp),
        )
      }
      IconButton(
        onClick = onExpand,
        modifier = Modifier.size(34.dp).testTag("expand_gemini_live_button"),
      ) {
        Icon(
          imageVector = Icons.Outlined.OpenInFull,
          contentDescription = "Expand Live Assistant",
          tint = Color.White,
          modifier = Modifier.size(18.dp),
        )
      }
      IconButton(
        onClick = onClose,
        modifier = Modifier.size(34.dp).testTag("end_minimized_live_button"),
      ) {
        Icon(
          imageVector = Icons.Rounded.Close,
          contentDescription = "End Live Assistant",
          tint = Color(0xFFFCA5A5),
          modifier = Modifier.size(18.dp),
        )
      }
    }
  }
}

@Composable
fun QuickNoteCaptureDialog(
  onSaveNote: (String) -> Unit,
  onDismiss: () -> Unit,
) {
  var noteText by remember { mutableStateOf("") }
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Quick Note to Memory") },
    text = {
      OutlinedTextField(
        value = noteText,
        onValueChange = { noteText = it },
        label = { Text("Write a quick note…") },
        minLines = 3,
        modifier = Modifier.fillMaxWidth().testTag("quick_note_dialog_input"),
      )
    },
    confirmButton = {
      Button(
        onClick = {
          if (noteText.isNotBlank()) {
            onSaveNote(noteText.trim())
            onDismiss()
          }
        },
        modifier = Modifier.testTag("quick_note_save_button"),
      ) { Text("Save") }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Cancel") }
    },
  )
}
