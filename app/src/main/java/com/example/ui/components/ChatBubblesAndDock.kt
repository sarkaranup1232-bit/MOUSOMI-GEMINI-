package com.example.ui.components

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.outlined.AudioFile
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.CenterFocusWeak
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.ImageSearch
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.StopCircle
import androidx.compose.material.icons.outlined.TaskAlt
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.core.voice.VoiceState
import com.example.domain.auth.AuthUserSession
import com.example.domain.model.AiResponseState
import com.example.domain.model.DomainConversation
import com.example.domain.model.GeneratedImageResult
import com.example.domain.model.GeneratedMusicResult
import com.example.domain.model.GeneratedVideoResult
import com.example.domain.model.ImageVersionRecord
import com.example.domain.model.ManagedTaskItem
import com.example.domain.model.MediaAttachmentKind
import com.example.domain.model.OperatingMode
import com.example.ui.model.AiModelOption
import com.example.ui.model.AttachmentPreview
import com.example.ui.model.ChatMessage
import com.example.ui.model.SuggestionIconType
import com.example.ui.model.SuggestionItem
import com.example.ui.theme.GradientBlue
import com.example.ui.theme.DisplayFontFamily
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.LocalMousomiColors
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonGreen
import com.example.ui.theme.NeonMagenta
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.SparkleCyan
import com.example.ui.theme.SparkleGreen
import com.example.ui.theme.SparkleRed
import com.example.ui.theme.SparkleYellow
import com.example.ui.theme.WarmAmber

@Composable
fun GeminiTopBar(
  selectedModel: AiModelOption,
  onOpenDrawer: () -> Unit,
  onOpenModelSelector: () -> Unit,
  onNewChat: () -> Unit,
  onOpenProfile: () -> Unit,
  isEmergencyActive: Boolean = false,
  onEmergencyStop: () -> Unit = {},
  onOpenPermissions: () -> Unit = {},
  onOpenLens: () -> Unit = {},
  resolvedAutoModelName: String? = null,
  authSession: AuthUserSession? = null,
  operatingMode: OperatingMode = OperatingMode.NORMAL_CHAT,
  onSelectOperatingMode: (OperatingMode) -> Unit = {},
  onOpenImageStudio: () -> Unit = {},
  onOpenSettings: () -> Unit = {},
  modifier: Modifier = Modifier,
) {
  val colors = LocalMousomiColors.current
  val onBg = MaterialTheme.colorScheme.onBackground
  var showQuickTitleMenu by remember { mutableStateOf(false) }

  val pillModelLabel =
    when {
      selectedModel == AiModelOption.MOUSOMI_AUTO && !resolvedAutoModelName.isNullOrBlank() ->
        resolvedAutoModelName
      selectedModel == AiModelOption.MOUSOMI_AUTO -> "Gemini 1.5 Pro"
      else -> selectedModel.displayName
    }

  val avatarInitial =
    authSession?.displayName?.trim()?.takeIf { it.isNotEmpty() && it != "Mousomi User" }
      ?.firstOrNull()?.uppercaseChar()?.toString() ?: "A"

  Box(
    modifier =
      modifier
        .fillMaxWidth()
        .statusBarsPadding()
        .padding(horizontal = 10.dp, vertical = 6.dp),
  ) {
    // Top-left hamburger menu icon
    IconButton(
      onClick = onOpenDrawer,
      modifier =
        Modifier
          .align(Alignment.TopStart)
          .minimumInteractiveComponentSize()
          .testTag("hamburger_menu_button"),
    ) {
      Icon(
        imageVector = Icons.Rounded.Menu,
        contentDescription = stringResource(R.string.cd_open_drawer),
        tint = onBg,
        modifier = Modifier.size(27.dp),
      )
    }

    // Centered Brand Header ("Gemini ▾") + Outlined Model Selector Pill below it
    Column(
      modifier = Modifier.align(Alignment.TopCenter).padding(top = 2.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Box(contentAlignment = Alignment.Center) {
        Row(
          modifier =
            Modifier
              .clip(RoundedCornerShape(16.dp))
              .clickable { showQuickTitleMenu = true }
              .padding(horizontal = 10.dp, vertical = 4.dp)
              .testTag("gemini_title_menu_button"),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = stringResource(R.string.top_bar_gemini),
            color = onBg,
            fontFamily = DisplayFontFamily,
            fontWeight = FontWeight.Normal,
            fontSize = 21.sp,
            maxLines = 1,
          )
          Spacer(modifier = Modifier.width(2.dp))
          Icon(
            imageVector = Icons.Rounded.ArrowDropDown,
            contentDescription = "Quick actions menu",
            tint = onBg,
            modifier = Modifier.size(20.dp),
          )
        }

        DropdownMenu(
          expanded = showQuickTitleMenu,
          onDismissRequest = { showQuickTitleMenu = false },
        ) {
          DropdownMenuItem(
            text = { Text("New chat") },
            leadingIcon = { GeminiNewChatPencilIcon(tint = onBg, size = 18.dp) },
            onClick = {
              showQuickTitleMenu = false
              onNewChat()
            },
          )
          DropdownMenuItem(
            text = { Text("Creative Image Studio") },
            leadingIcon = { Icon(Icons.Outlined.AutoAwesome, contentDescription = null) },
            onClick = {
              showQuickTitleMenu = false
              onOpenImageStudio()
            },
          )
          DropdownMenuItem(
            text = { Text("Mousomi Lens Visual AI") },
            leadingIcon = { Icon(Icons.Outlined.CenterFocusWeak, contentDescription = null) },
            onClick = {
              showQuickTitleMenu = false
              onOpenLens()
            },
          )
          DropdownMenuItem(
            text = {
              Text(
                if (operatingMode == OperatingMode.DEEP_RESEARCH) "Deep Research (Active)"
                else "Switch to Deep Research"
              )
            },
            leadingIcon = { Icon(Icons.Outlined.Science, contentDescription = null) },
            onClick = {
              showQuickTitleMenu = false
              onSelectOperatingMode(
                if (operatingMode == OperatingMode.DEEP_RESEARCH) OperatingMode.NORMAL_CHAT
                else OperatingMode.DEEP_RESEARCH
              )
            },
          )
          DropdownMenuItem(
            text = { Text("Permissions & Privacy") },
            leadingIcon = { Icon(Icons.Outlined.Shield, contentDescription = null) },
            onClick = {
              showQuickTitleMenu = false
              onOpenPermissions()
            },
          )
          DropdownMenuItem(
            text = { Text("Settings") },
            leadingIcon = { Icon(Icons.Outlined.Settings, contentDescription = null) },
            onClick = {
              showQuickTitleMenu = false
              onOpenSettings()
            },
          )
        }
      }

      Spacer(modifier = Modifier.height(4.dp))

      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Surface(
          onClick = onOpenModelSelector,
          shape = CircleShape,
          color = if (colors.isDark) Color(0xFF171C26) else Color.White,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.85f)),
          modifier = Modifier.testTag("model_selector_button"),
        ) {
          Row(
            modifier = Modifier.padding(start = 14.dp, end = 8.dp, top = 5.dp, bottom = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = pillModelLabel,
              color = onBg,
              fontFamily = DisplayFontFamily,
              fontWeight = FontWeight.Medium,
              fontSize = 13.5.sp,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.widthIn(max = 176.dp),
            )
            Spacer(modifier = Modifier.width(2.dp))
            Icon(
              imageVector = Icons.Rounded.ArrowDropDown,
              contentDescription = stringResource(R.string.cd_model_selector),
              tint = onBg,
              modifier = Modifier.size(18.dp),
            )
          }
        }

        if (isEmergencyActive) {
          Surface(
            onClick = onEmergencyStop,
            shape = CircleShape,
            color = Color(0xFFDC2626),
            modifier = Modifier.height(28.dp).testTag("emergency_stop_topbar_button"),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 9.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              Icon(Icons.Rounded.Stop, contentDescription = null, tint = Color.White, modifier = Modifier.size(13.dp))
              Text("Stop", color = Color.White, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold)
            }
          }
        }
      }
    }

    // Top-right rainbow-ringed profile avatar (photo when signed in, monogram otherwise)
    Box(
      modifier =
        Modifier
          .align(Alignment.TopEnd)
          .size(48.dp)
          .clip(CircleShape)
          .clickable(onClick = onOpenProfile)
          .testTag("profile_avatar_button"),
      contentAlignment = Alignment.Center,
    ) {
      Box(
        modifier =
          Modifier
            .size(40.dp)
            .border(
              width = 2.4.dp,
              brush =
                Brush.sweepGradient(
                  listOf(
                    SparkleRed,
                    SparkleYellow,
                    SparkleGreen,
                    SparkleCyan,
                    ElectricBlue,
                    SparkleRed,
                  )
                ),
              shape = CircleShape,
            )
            .padding(3.5.dp)
            .clip(CircleShape)
            .background(if (colors.isDark) Color(0xFF1F2A44) else Color(0xFF1A73E8)),
        contentAlignment = Alignment.Center,
      ) {
        val photoUrl = authSession?.photoUrl?.takeIf { authSession.isSignedIn && it.isNotBlank() }
        if (photoUrl != null) {
          AsyncImage(
            model = photoUrl,
            contentDescription = stringResource(R.string.cd_profile_avatar),
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize().clip(CircleShape),
          )
        } else {
          Text(
            text = avatarInitial,
            color = Color.White,
            fontFamily = DisplayFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 15.sp,
          )
        }
      }
    }
  }
}

@Composable
fun GeminiWelcomeCanvas(
  suggestions: List<SuggestionItem>,
  onSuggestionClick: (SuggestionItem) -> Unit,
  modifier: Modifier = Modifier,
  recentConversations: List<DomainConversation> = emptyList(),
  onSelectConversation: (String) -> Unit = {},
  onQuickActionClick: (String) -> Unit = {},
  authSession: AuthUserSession? = null,
) {
  val colors = LocalMousomiColors.current
  val onBg = MaterialTheme.colorScheme.onBackground
  val defaultGreetingName = stringResource(R.string.greeting_line_two)
  val resolvedGreetingName =
    authSession?.takeIf { it.isSignedIn && it.displayName.isNotBlank() && it.displayName != "Mousomi User" }
      ?.displayName?.trim()?.substringBefore(" ")
      ?: defaultGreetingName

  BoxWithConstraints(
    modifier = modifier.fillMaxSize().padding(horizontal = 16.dp),
  ) {
    val isCompactHeight = maxHeight < 420.dp
    Column(
      modifier =
        Modifier
          .fillMaxWidth()
          .heightIn(min = maxHeight)
          .verticalScroll(rememberScrollState()),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Spacer(modifier = Modifier.weight(0.75f))

      GeminiFourPointSparkle(size = if (isCompactHeight) 48.dp else 74.dp)

      Spacer(modifier = Modifier.height(if (isCompactHeight) 14.dp else 22.dp))

      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
        modifier = Modifier.padding(horizontal = 8.dp),
      ) {
        Text(
          text = stringResource(R.string.greeting_line_one) + " ",
          color = onBg,
          fontFamily = DisplayFontFamily,
          fontWeight = FontWeight.Medium,
          fontSize = if (isCompactHeight) 26.sp else 33.sp,
          lineHeight = if (isCompactHeight) 32.sp else 40.sp,
        )
        Text(
          text = resolvedGreetingName,
          color = if (colors.isDark) GradientBlue else Color(0xFF0B63F6),
          fontFamily = DisplayFontFamily,
          fontWeight = FontWeight.Medium,
          fontSize = if (isCompactHeight) 26.sp else 33.sp,
          lineHeight = if (isCompactHeight) 32.sp else 40.sp,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }

      Spacer(modifier = Modifier.height(if (isCompactHeight) 16.dp else 26.dp))

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        suggestions.forEach { item ->
          SuggestionRow(
            item = item,
            onClick = { onSuggestionClick(item) },
            modifier = Modifier.weight(1f),
          )
        }
      }

      Spacer(modifier = Modifier.weight(1.25f))
    }
  }
}

@Composable
private fun SuggestionRow(
  item: SuggestionItem,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = LocalMousomiColors.current
  val onBg = MaterialTheme.colorScheme.onBackground
  val iconTint = if (colors.isDark) NeonCyan else Color(0xFF1A73E8)

  Surface(
    onClick = onClick,
    shape = RoundedCornerShape(16.dp),
    color =
      if (colors.isDark) colors.inputPillContainer.copy(alpha = 0.72f)
      else Color(0xFFF3F6FA),
    border =
      BorderStroke(
        width = 1.dp,
        color =
          if (colors.isDark) Color.White.copy(alpha = 0.10f)
          else Color(0xFFE3E8EF),
      ),
    tonalElevation = 0.dp,
    modifier =
      modifier
        .heightIn(min = 66.dp)
        .testTag("suggestion_row_${item.id}"),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 12.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Icon(
        imageVector =
          when (item.iconType) {
            SuggestionIconType.PENCIL -> Icons.Outlined.School
            SuggestionIconType.VIDEO_CAPTIONS -> Icons.Outlined.Lightbulb
            SuggestionIconType.WALLPAPER_SPARKLES -> Icons.Outlined.CalendarToday
          },
        contentDescription = null,
        tint = iconTint,
        modifier = Modifier.size(20.dp),
      )

      Text(
        text = item.displayLabel,
        color = onBg,
        style = MaterialTheme.typography.bodyMedium,
        fontSize = 13.5.sp,
        lineHeight = 17.sp,
        fontWeight = FontWeight.Normal,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

@Composable
fun ChatMessagesList(
  messages: List<ChatMessage>,
  responseState: AiResponseState,
  voiceState: VoiceState,
  onOpenSettings: () -> Unit,
  onEditUserMessage: (ChatMessage) -> Unit,
  onRegenerateMessage: (ChatMessage) -> Unit,
  onSpeakMessage: (ChatMessage) -> Unit,
  onStopSpeaking: () -> Unit,
  modifier: Modifier = Modifier,
  imageVersionsMap: Map<String, List<ImageVersionRecord>> = emptyMap(),
  onSaveImage: (GeneratedImageResult) -> Unit = {},
  onShareImage: (GeneratedImageResult) -> Unit = {},
  onEditImage: (GeneratedImageResult) -> Unit = {},
  onSelectRegion: (GeneratedImageResult) -> Unit = {},
  onAskAboutImage: (GeneratedImageResult) -> Unit = {},
  onRegenerateImage: (GeneratedImageResult) -> Unit = {},
  onApproveOrResumeTask: (ManagedTaskItem) -> Unit = {},
  onPauseTask: (ManagedTaskItem) -> Unit = {},
  onRetryTask: (ManagedTaskItem) -> Unit = {},
  onCancelTask: (ManagedTaskItem) -> Unit = {},
  onOpenAssistantHub: () -> Unit = {},
  onSaveVideo: (GeneratedVideoResult) -> Unit = {},
  onShareVideo: (GeneratedVideoResult) -> Unit = {},
  onSaveMusic: (GeneratedMusicResult) -> Unit = {},
  onShareMusic: (GeneratedMusicResult) -> Unit = {},
  onFollowUpSuggestionClick: (String) -> Unit = {},
) {
  val listState = rememberLazyListState()
  val lastTextLen = messages.lastOrNull()?.text?.length ?: 0
  val isUserTurnAdded = messages.lastOrNull()?.isUser == true
  var previousMessageCount by remember { mutableIntStateOf(messages.size) }
  val isNearBottom by remember(listState) {
    derivedStateOf {
      val info = listState.layoutInfo
      val total = info.totalItemsCount
      if (total <= 1) true
      else {
        val lastVisibleIndex = info.visibleItemsInfo.lastOrNull()?.index ?: 0
        lastVisibleIndex >= total - 2
      }
    }
  }

  LaunchedEffect(messages.size, lastTextLen) {
    if (messages.isNotEmpty()) {
      val countIncreased = messages.size > previousMessageCount
      previousMessageCount = messages.size
      if ((countIncreased && isUserTurnAdded) || isNearBottom) {
        listState.animateScrollToItem(messages.lastIndex)
      }
    } else {
      previousMessageCount = 0
    }
  }

  LazyColumn(
    state = listState,
    modifier = modifier.fillMaxSize().testTag("chat_messages_list"),
    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
    verticalArrangement = Arrangement.spacedBy(16.dp),
  ) {
    items(items = messages, key = { it.id }) { message ->
      if (message.isUser) {
        UserChatBubble(
          message = message,
          onEdit = { onEditUserMessage(message) },
        )
      } else {
        val isLast = message.id == messages.lastOrNull()?.id
        AssistantChatBubble(
          message = message,
          responseState = if (isLast) responseState else AiResponseState.Idle,
          isSpeakingThis = voiceState is VoiceState.Speaking && voiceState.messageId == message.id,
          onOpenSettings = onOpenSettings,
          onRegenerate = { onRegenerateMessage(message) },
          onSpeakToggle = {
            if (voiceState is VoiceState.Speaking && voiceState.messageId == message.id) {
              onStopSpeaking()
            } else {
              onSpeakMessage(message)
            }
          },
          imageVersionsMap = imageVersionsMap,
          onSaveImage = onSaveImage,
          onShareImage = onShareImage,
          onEditImage = onEditImage,
          onSelectRegion = onSelectRegion,
          onAskAboutImage = onAskAboutImage,
          onRegenerateImage = onRegenerateImage,
          onApproveOrResumeTask = onApproveOrResumeTask,
          onPauseTask = onPauseTask,
          onRetryTask = onRetryTask,
          onCancelTask = onCancelTask,
          onOpenAssistantHub = onOpenAssistantHub,
          onSaveVideo = onSaveVideo,
          onShareVideo = onShareVideo,
          onSaveMusic = onSaveMusic,
          onShareMusic = onShareMusic,
          onFollowUpSuggestionClick = onFollowUpSuggestionClick,
        )
      }
    }
  }
}

@Composable
private fun UserChatBubble(
  message: ChatMessage,
  onEdit: () -> Unit,
) {
  val colors = LocalMousomiColors.current
  val onBg = MaterialTheme.colorScheme.onBackground

  Column(
    modifier = Modifier.fillMaxWidth(),
    horizontalAlignment = Alignment.End,
  ) {
    Surface(
      shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp, bottomStart = 22.dp, bottomEnd = 6.dp),
      color = colors.userBubbleContainer,
      modifier = Modifier.widthIn(max = 316.dp).testTag("user_chat_bubble_${message.id}"),
    ) {
      Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
        if (message.attachments.isNotEmpty()) {
          Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(bottom = 10.dp),
          ) {
            message.attachments.forEach { attachment ->
              when (attachment) {
                is AttachmentPreview.MediaFile -> MediaAttachmentBubbleChip(attachment = attachment)
                else ->
                  InlineImagePreviewCard(
                    attachment = attachment,
                    badgeLabel = "Attached Image",
                  )
              }
            }
          }
        }
        Text(
          text = message.text,
          color = onBg,
          style = MaterialTheme.typography.bodyLarge,
        )
        Row(
          modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
          horizontalArrangement = Arrangement.End,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = message.timestampLabel,
            color = colors.mutedText,
            style = MaterialTheme.typography.labelSmall,
          )
          Spacer(modifier = Modifier.width(8.dp))
          Icon(
            imageVector = Icons.Outlined.Edit,
            contentDescription = "Edit message",
            tint = colors.mutedText,
            modifier =
              Modifier
                .size(16.dp)
                .clip(CircleShape)
                .clickable(onClick = onEdit),
          )
        }
      }
    }
  }
}

@Composable
private fun AssistantChatBubble(
  message: ChatMessage,
  responseState: AiResponseState,
  isSpeakingThis: Boolean,
  onOpenSettings: () -> Unit,
  onRegenerate: () -> Unit,
  onSpeakToggle: () -> Unit,
  imageVersionsMap: Map<String, List<ImageVersionRecord>> = emptyMap(),
  onSaveImage: (GeneratedImageResult) -> Unit = {},
  onShareImage: (GeneratedImageResult) -> Unit = {},
  onEditImage: (GeneratedImageResult) -> Unit = {},
  onSelectRegion: (GeneratedImageResult) -> Unit = {},
  onAskAboutImage: (GeneratedImageResult) -> Unit = {},
  onRegenerateImage: (GeneratedImageResult) -> Unit = {},
  onApproveOrResumeTask: (ManagedTaskItem) -> Unit = {},
  onPauseTask: (ManagedTaskItem) -> Unit = {},
  onRetryTask: (ManagedTaskItem) -> Unit = {},
  onCancelTask: (ManagedTaskItem) -> Unit = {},
  onOpenAssistantHub: () -> Unit = {},
  onSaveVideo: (GeneratedVideoResult) -> Unit = {},
  onShareVideo: (GeneratedVideoResult) -> Unit = {},
  onSaveMusic: (GeneratedMusicResult) -> Unit = {},
  onShareMusic: (GeneratedMusicResult) -> Unit = {},
  onFollowUpSuggestionClick: (String) -> Unit = {},
) {
  val colors = LocalMousomiColors.current
  val onBg = MaterialTheme.colorScheme.onBackground
  val context = LocalContext.current
  @Suppress("DEPRECATION")
  val clipboard = LocalClipboardManager.current

  Row(
    modifier = Modifier.fillMaxWidth().testTag("assistant_chat_bubble_${message.id}"),
    verticalAlignment = Alignment.Top,
  ) {
    Box(
      modifier = Modifier.padding(top = 4.dp),
      contentAlignment = Alignment.Center,
    ) {
      GeminiFourPointSparkle(size = 24.dp, animated = message.isStreaming)
    }

    Spacer(modifier = Modifier.width(12.dp))

    Surface(
      shape = RoundedCornerShape(topStart = 6.dp, topEnd = 22.dp, bottomStart = 22.dp, bottomEnd = 22.dp),
      color = colors.assistantBubbleContainer.copy(alpha = if (colors.isDark) 0.82f else 0.95f),
      border =
        BorderStroke(
          1.dp,
          if (message.isError) Color(0xFFEF4444).copy(alpha = 0.55f)
          else MaterialTheme.colorScheme.outline.copy(alpha = 0.45f),
        ),
      modifier = Modifier.weight(1f),
    ) {
      Column(modifier = Modifier.padding(16.dp)) {
        if (message.isStreaming && message.text.isBlank()) {
          val statusLabel =
            when (responseState) {
              is AiResponseState.Thinking -> responseState.detail
              is AiResponseState.Searching -> responseState.detail
              is AiResponseState.Generating -> "Generating with ${responseState.modelName}…"
              AiResponseState.Loading -> "Preparing request…"
              else -> "Thinking…"
            }
          StreamingResponseIndicator(statusText = statusLabel)
        } else if (message.text.isNotBlank()) {
          MarkdownMessageContent(
            markdown = message.text,
            textColor = if (message.isError) Color(0xFFFCA5A5) else onBg,
          )
        }

        if (message.blocks.isNotEmpty()) {
          Spacer(modifier = Modifier.height(10.dp))
          Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            message.blocks.forEach { block ->
              ResponseBlockRenderer(
                block = block,
                imageVersionsMap = imageVersionsMap,
                onSaveImage = onSaveImage,
                onShareImage = onShareImage,
                onEditImage = onEditImage,
                onSelectRegion = onSelectRegion,
                onAskAboutImage = onAskAboutImage,
                onRegenerateImage = onRegenerateImage,
                onOpenSettings = onOpenSettings,
                onApproveOrResumeTask = onApproveOrResumeTask,
                onPauseTask = onPauseTask,
                onRetryTask = onRetryTask,
                onCancelTask = onCancelTask,
                onOpenAssistantHub = onOpenAssistantHub,
                onSaveVideo = onSaveVideo,
                onShareVideo = onShareVideo,
                onSaveMusic = onSaveMusic,
                onShareMusic = onShareMusic,
              )
            }
          }
        }

        if (message.attachments.isNotEmpty()) {
          Spacer(modifier = Modifier.height(12.dp))
          message.attachments.forEach { attachment ->
            InlineImagePreviewCard(
              attachment = attachment,
              badgeLabel = "Inline Image Preview",
            )
          }
        }

        if (!message.isStreaming) {
          Spacer(modifier = Modifier.height(10.dp))
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              if (message.text.isNotBlank()) {
                IconButton(
                  onClick = { clipboard.setText(AnnotatedString(message.text)) },
                  modifier = Modifier.size(34.dp),
                ) {
                  Icon(
                    imageVector = Icons.Outlined.ContentCopy,
                    contentDescription = "Copy response",
                    tint = colors.mutedText,
                    modifier = Modifier.size(16.dp),
                  )
                }
                IconButton(
                  onClick = {
                    val shareIntent =
                      Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, message.text)
                      }
                    runCatching {
                      context.startActivity(Intent.createChooser(shareIntent, "Share response"))
                    }
                  },
                  modifier = Modifier.size(34.dp).testTag("share_response_${message.id}"),
                ) {
                  Icon(
                    imageVector = Icons.Outlined.Share,
                    contentDescription = "Share response",
                    tint = colors.mutedText,
                    modifier = Modifier.size(16.dp),
                  )
                }
                IconButton(
                  onClick = onSpeakToggle,
                  modifier = Modifier.size(34.dp),
                ) {
                  Icon(
                    imageVector =
                      if (isSpeakingThis) Icons.Outlined.StopCircle
                      else Icons.AutoMirrored.Rounded.VolumeUp,
                    contentDescription = if (isSpeakingThis) "Stop speaking" else "Read aloud",
                    tint = if (isSpeakingThis) MaterialTheme.colorScheme.primary else colors.mutedText,
                    modifier = Modifier.size(17.dp),
                  )
                }
              }
              IconButton(
                onClick = onRegenerate,
                modifier = Modifier.size(34.dp),
              ) {
                Icon(
                  imageVector = Icons.Outlined.Refresh,
                  contentDescription = if (message.isError) "Retry" else "Regenerate response",
                  tint = colors.mutedText,
                  modifier = Modifier.size(17.dp),
                )
              }
              if (message.isError) {
                Surface(
                  onClick = onOpenSettings,
                  shape = RoundedCornerShape(10.dp),
                  color = colors.activeChipContainer,
                ) {
                  Text(
                    text = "Settings",
                    color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                  )
                }
              }
            }

            val metaLabel =
              buildString {
                message.modelUsed?.let { append(it) }
                message.tokenUsage?.takeIf { it.totalTokens > 0 }?.let {
                  if (isNotEmpty()) append(" • ")
                  append("${it.totalTokens} tok")
                }
              }
            if (metaLabel.isNotBlank()) {
              Text(
                text = metaLabel,
                color = colors.mutedText,
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }

          if (!message.isError && message.followUpSuggestions.isNotEmpty()) {
            Spacer(modifier = Modifier.height(10.dp))
            Row(
              modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              message.followUpSuggestions.take(3).forEachIndexed { idx, suggestion ->
                Surface(
                  onClick = { onFollowUpSuggestionClick(suggestion) },
                  shape = CircleShape,
                  color = colors.activeChipContainer.copy(alpha = 0.72f),
                  border = BorderStroke(1.dp, NeonCyan.copy(alpha = 0.35f)),
                  modifier = Modifier.testTag("follow_up_chip_$idx"),
                ) {
                  Text(
                    text = suggestion,
                    color = onBg,
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                  )
                }
              }
            }
          }
        }
      }
    }
  }
}

@Composable
fun MediaAttachmentBubbleChip(
  attachment: AttachmentPreview.MediaFile,
  modifier: Modifier = Modifier,
) {
  val colors = LocalMousomiColors.current
  val icon =
    when (attachment.item.kind) {
      MediaAttachmentKind.VIDEO -> Icons.Outlined.VideoLibrary
      MediaAttachmentKind.AUDIO -> Icons.Outlined.AudioFile
      MediaAttachmentKind.DOCUMENT -> Icons.Outlined.Description
      MediaAttachmentKind.PHOTO -> Icons.Outlined.Image
    }
  Surface(
    shape = RoundedCornerShape(14.dp),
    color = colors.activeChipContainer,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
    modifier = modifier.fillMaxWidth().testTag("media_attachment_bubble"),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
        modifier = Modifier.size(20.dp),
      )
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = attachment.item.displayName,
          style = MaterialTheme.typography.labelLarge,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        val sizeKb = (attachment.item.byteSize / 1024L).coerceAtLeast(1L)
        Text(
          text = "${attachment.item.kind.name} • ${sizeKb} KB",
          color = colors.mutedText,
          style = MaterialTheme.typography.labelSmall,
        )
      }
    }
  }
}

@Composable
fun InlineImagePreviewCard(
  attachment: AttachmentPreview,
  badgeLabel: String,
  modifier: Modifier = Modifier,
) {
  val colors = LocalMousomiColors.current
  Surface(
    shape = RoundedCornerShape(18.dp),
    color = MaterialTheme.colorScheme.surfaceVariant,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
    modifier = modifier.fillMaxWidth().testTag("inline_image_preview_bubble"),
  ) {
    Box(modifier = Modifier.fillMaxWidth().height(176.dp)) {
      when (attachment) {
        AttachmentPreview.SampleInlineArtwork ->
          Image(
            painter = painterResource(id = R.drawable.img_inline_preview_art_1795023054486),
            contentDescription = stringResource(R.string.cd_inline_image_preview),
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
          )
        is AttachmentPreview.PickedPhotoUri ->
          AsyncImage(
            model = attachment.uri,
            contentDescription = stringResource(R.string.cd_inline_image_preview),
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
          )
        is AttachmentPreview.MediaFile -> Unit
      }

      Surface(
        shape = CircleShape,
        color = Color.Black.copy(alpha = 0.62f),
        modifier = Modifier.align(Alignment.BottomStart).padding(10.dp),
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
          Icon(
            imageVector = Icons.Outlined.Image,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(14.dp),
          )
          Text(
            text = badgeLabel,
            color = Color.White,
            style = MaterialTheme.typography.labelSmall,
          )
        }
      }

      if (colors.isDark) {
        Box(
          modifier =
            Modifier
              .fillMaxWidth()
              .height(28.dp)
              .align(Alignment.TopCenter)
              .background(
                Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.35f), Color.Transparent))
              )
        )
      }
    }
  }
}
