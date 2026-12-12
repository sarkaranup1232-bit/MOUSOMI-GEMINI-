package com.example.ui.components

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.FlashlightOn
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Navigation
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.RecordVoiceOver
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.SkipNext
import androidx.compose.material.icons.outlined.SkipPrevious
import androidx.compose.material.icons.outlined.Vibration
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.automation.MiniAppKind
import com.example.core.automation.MiniAppRecord
import com.example.core.automation.PhoneFinderState
import com.example.core.automation.YouTubeQueueState
import com.example.core.navigation.JourneyNavigationGuideEngine
import com.example.core.navigation.LiveJourneyGuideState
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.GoogleAiModeCardDark
import com.example.ui.theme.GoogleAiModeSurfaceDark
import com.example.ui.theme.GoogleBlue
import com.example.ui.theme.LocalMousomiColors
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonGreen
import com.example.ui.theme.WarmAmber
import kotlinx.coroutines.delay

/**
 * Full-screen high-visibility visual & audible Phone Finder beacon overlay.
 */
@Composable
fun PhoneFinderBeaconOverlay(
  state: PhoneFinderState,
  onStopFinding: () -> Unit,
  modifier: Modifier = Modifier,
) {
  BackHandler(onBack = onStopFinding)
  val isBrightPulse = state.pulseTick % 2 == 1
  val bgColor by
    animateColorAsState(
      targetValue = if (isBrightPulse) Color(0xFF0E3A5C) else Color(0xFF060B17),
      animationSpec = tween(320),
      label = "phone_finder_bg",
    )
  val ringColor by
    animateColorAsState(
      targetValue = if (isBrightPulse) NeonCyan else ElectricBlue,
      animationSpec = tween(320),
      label = "phone_finder_ring",
    )

  Box(
    modifier =
      modifier
        .fillMaxSize()
        .background(bgColor)
        .statusBarsPadding()
        .navigationBarsPadding()
        .padding(24.dp)
        .testTag("phone_finder_beacon_overlay"),
    contentAlignment = Alignment.Center,
  ) {
    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(20.dp),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Surface(
        shape = CircleShape,
        color = ringColor.copy(alpha = 0.20f),
        border = BorderStroke(3.dp, ringColor),
        modifier = Modifier.size(144.dp),
      ) {
        Box(contentAlignment = Alignment.Center) {
          Icon(
            imageVector = Icons.Outlined.PhoneAndroid,
            contentDescription = "Phone Finder active beacon",
            tint = Color.White,
            modifier = Modifier.size(64.dp),
          )
        }
      }

      Text(
        text = "Phone Finder Active",
        color = Color.White,
        style = MaterialTheme.typography.headlineSmall,
        fontWeight = FontWeight.Bold,
      )

      Text(
        text = state.spokenGuidance,
        color = Color(0xFFD6EEFF),
        style = MaterialTheme.typography.bodyLarge,
        textAlign = TextAlign.Center,
      )

      Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.horizontalScroll(rememberScrollState()),
      ) {
        Surface(
          shape = CircleShape,
          color = Color.White.copy(alpha = 0.14f),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Icon(
              imageVector = Icons.Outlined.NotificationsActive,
              contentDescription = null,
              tint = NeonCyan,
              modifier = Modifier.size(16.dp),
            )
            Text(
              "Siren Lvl ${state.escalatingLevel} • ${state.elapsedSeconds}s",
              color = Color.White,
              style = MaterialTheme.typography.labelMedium,
            )
          }
        }
        if (state.vibrationActive) {
          Surface(
            shape = CircleShape,
            color = NeonGreen.copy(alpha = 0.22f),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Icon(
                imageVector = Icons.Outlined.Vibration,
                contentDescription = null,
                tint = NeonGreen,
                modifier = Modifier.size(16.dp),
              )
              Text("Vibration", color = Color.White, style = MaterialTheme.typography.labelMedium)
            }
          }
        }
        if (state.torchBlinkActive) {
          Surface(
            shape = CircleShape,
            color = WarmAmber.copy(alpha = 0.25f),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Icon(
                imageVector = Icons.Outlined.FlashlightOn,
                contentDescription = null,
                tint = WarmAmber,
                modifier = Modifier.size(16.dp),
              )
              Text("Flash Strobe", color = Color.White, style = MaterialTheme.typography.labelMedium)
            }
          }
        }
      }

      Spacer(modifier = Modifier.height(10.dp))

      Button(
        onClick = onStopFinding,
        shape = RoundedCornerShape(18.dp),
        colors = ButtonDefaults.buttonColors(containerColor = NeonGreen, contentColor = Color(0xFF042111)),
        modifier = Modifier.fillMaxWidth().height(56.dp).testTag("stop_phone_finder_button"),
      ) {
        Text(
          text = "I Found My Phone — Stop Alert",
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold,
        )
      }
    }
  }
}

/**
 * Play-Policy compliant Emergency SOS sheet:
 * - Always opens the native dialer (`ACTION_DIAL`) for user-confirmed calling (never auto-places calls)
 * - Offers quick location/SOS message sharing and optional audible beacon
 */
@Composable
fun EmergencySosSheet(
  savedEmergencyContactHint: String?,
  isBeaconActive: Boolean,
  onToggleSosBeacon: () -> Unit,
  onDismiss: () -> Unit,
  modifier: Modifier = Modifier,
) {
  BackHandler(onBack = onDismiss)
  val context = LocalContext.current

  Box(
    modifier =
      modifier
        .fillMaxSize()
        .background(Color.Black.copy(alpha = 0.78f))
        .statusBarsPadding()
        .navigationBarsPadding()
        .padding(18.dp)
        .testTag("emergency_sos_sheet"),
    contentAlignment = Alignment.Center,
  ) {
    Surface(
      shape = RoundedCornerShape(24.dp),
      color = Color(0xFF1A0D10),
      border = BorderStroke(1.5.dp, Color(0xFFEF4444).copy(alpha = 0.8f)),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column(
        modifier = Modifier.padding(20.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Surface(
              shape = CircleShape,
              color = Color(0xFFEF4444).copy(alpha = 0.22f),
              modifier = Modifier.size(40.dp),
            ) {
              Box(contentAlignment = Alignment.Center) {
                Icon(
                  imageVector = Icons.Outlined.WarningAmber,
                  contentDescription = "Emergency SOS",
                  tint = Color(0xFFFCA5A5),
                  modifier = Modifier.size(24.dp),
                )
              }
            }
            Column {
              Text(
                text = "Emergency SOS",
                color = Color.White,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
              )
              Text(
                text = "Tap any action below to open dialer or share SOS alert",
                color = Color(0xFFFECACA),
                style = MaterialTheme.typography.labelSmall,
              )
            }
          }
          IconButton(onClick = onDismiss, modifier = Modifier.testTag("close_emergency_sos_button")) {
            Icon(Icons.Outlined.Close, contentDescription = "Close Emergency SOS", tint = Color.White)
          }
        }

        HorizontalDivider(color = Color(0xFFEF4444).copy(alpha = 0.30f))

        Button(
          onClick = {
            val dialIntent =
              Intent(Intent.ACTION_DIAL, Uri.parse("tel:112")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { context.startActivity(dialIntent) }
          },
          shape = RoundedCornerShape(16.dp),
          colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626), contentColor = Color.White),
          modifier = Modifier.fillMaxWidth().height(54.dp).testTag("sos_dial_112_button"),
        ) {
          Icon(Icons.Outlined.Call, contentDescription = null)
          Spacer(modifier = Modifier.width(8.dp))
          Text("Dial Emergency Helpline (112)", fontWeight = FontWeight.Bold)
        }

        OutlinedButton(
          onClick = {
            val dialIntent =
              Intent(Intent.ACTION_DIAL, Uri.parse("tel:911")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { context.startActivity(dialIntent) }
          },
          shape = RoundedCornerShape(16.dp),
          border = BorderStroke(1.dp, Color(0xFFF87171)),
          modifier = Modifier.fillMaxWidth().height(50.dp).testTag("sos_dial_911_button"),
        ) {
          Icon(Icons.Outlined.Call, contentDescription = null, tint = Color(0xFFFCA5A5))
          Spacer(modifier = Modifier.width(8.dp))
          Text("Dial Emergency (911)", color = Color.White)
        }

        if (!savedEmergencyContactHint.isNullOrBlank()) {
          Surface(
            shape = RoundedCornerShape(14.dp),
            color = Color.White.copy(alpha = 0.08f),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(
              modifier = Modifier.padding(12.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Icon(Icons.Outlined.Call, contentDescription = null, tint = NeonCyan)
              Column(modifier = Modifier.weight(1f)) {
                Text("Saved Emergency Memory", color = Color(0xFFFECACA), style = MaterialTheme.typography.labelSmall)
                Text(savedEmergencyContactHint, color = Color.White, style = MaterialTheme.typography.bodyMedium)
              }
            }
          }
        }

        Button(
          onClick = {
            val shareText =
              "EMERGENCY SOS: I need immediate help. Please call me or check my location right away. " +
                "Open Google Maps to share/view coordinates: https://maps.google.com/"
            val sendIntent =
              Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, "Emergency SOS Alert")
                putExtra(Intent.EXTRA_TEXT, shareText)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
              }
            runCatching {
              context.startActivity(
                Intent.createChooser(sendIntent, "Share Emergency SOS Alert")
                  .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
              )
            }
          },
          shape = RoundedCornerShape(16.dp),
          colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2563EB), contentColor = Color.White),
          modifier = Modifier.fillMaxWidth().height(52.dp).testTag("sos_share_location_button"),
        ) {
          Icon(Icons.Outlined.Share, contentDescription = null)
          Spacer(modifier = Modifier.width(8.dp))
          Text("Share SOS Message & Location Link", fontWeight = FontWeight.SemiBold)
        }

        OutlinedButton(
          onClick = {
            val mapsIntent =
              Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=nearest+hospital+or+police+station"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { context.startActivity(mapsIntent) }
          },
          shape = RoundedCornerShape(16.dp),
          border = BorderStroke(1.dp, NeonCyan.copy(alpha = 0.55f)),
          modifier = Modifier.fillMaxWidth().height(48.dp).testTag("sos_nearest_help_button"),
        ) {
          Icon(Icons.Outlined.LocationOn, contentDescription = null, tint = NeonCyan)
          Spacer(modifier = Modifier.width(8.dp))
          Text("Open Nearest Hospital / Police on Maps", color = Color.White)
        }

        OutlinedButton(
          onClick = onToggleSosBeacon,
          shape = RoundedCornerShape(16.dp),
          border = BorderStroke(1.dp, WarmAmber.copy(alpha = 0.7f)),
          modifier = Modifier.fillMaxWidth().height(48.dp).testTag("sos_beacon_toggle_button"),
        ) {
          Icon(Icons.Outlined.NotificationsActive, contentDescription = null, tint = WarmAmber)
          Spacer(modifier = Modifier.width(8.dp))
          Text(
            text = if (isBeaconActive) "Stop Audible SOS Beacon" else "Sound Audible SOS Beacon",
            color = WarmAmber,
          )
        }

        OutlinedButton(
          onClick = onDismiss,
          shape = RoundedCornerShape(16.dp),
          border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f)),
          modifier = Modifier.fillMaxWidth().height(48.dp),
        ) {
          Text("I'm Safe — Close SOS", color = Color.White)
        }
      }
    }
  }
}

/**
 * Extended YouTube Music / Long-Session Playback Queue Sheet.
 */
@Composable
fun YouTubeMusicQueueSheet(
  queueState: YouTubeQueueState,
  onPlayQuery: (String) -> Unit,
  onAddToQueue: (String) -> Unit,
  onPlayTrackAt: (Int) -> Unit,
  onPlayNext: () -> Unit,
  onPlayPrevious: () -> Unit,
  onCycleRepeatMode: () -> Unit,
  onRemoveTrack: (String) -> Unit,
  onDismiss: () -> Unit,
  modifier: Modifier = Modifier,
) {
  BackHandler(onBack = onDismiss)
  val colors = LocalMousomiColors.current
  var queryInput by remember { mutableStateOf("") }

  Box(
    modifier =
      modifier
        .fillMaxSize()
        .background(Color.Black.copy(alpha = 0.70f))
        .statusBarsPadding()
        .navigationBarsPadding()
        .padding(16.dp)
        .testTag("youtube_music_queue_sheet"),
    contentAlignment = Alignment.BottomCenter,
  ) {
    Surface(
      shape = RoundedCornerShape(24.dp),
      color = if (colors.isDark) GoogleAiModeSurfaceDark else MaterialTheme.colorScheme.surface,
      border = BorderStroke(1.dp, Color(0xFFEF4444).copy(alpha = 0.35f)),
      modifier = Modifier.fillMaxWidth().heightIn(max = 620.dp),
    ) {
      Column(
        modifier = Modifier.padding(18.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Surface(
              shape = CircleShape,
              color = Color(0xFFDC2626),
              modifier = Modifier.size(36.dp),
            ) {
              Box(contentAlignment = Alignment.Center) {
                Icon(Icons.Outlined.PlayArrow, contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp))
              }
            }
            Column {
              Text(
                text = "YouTube Extended Queue",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
              )
              Text(
                text = "${queueState.repeatMode.label} • ${queueState.tracks.size} tracks",
                color = colors.mutedText,
                style = MaterialTheme.typography.labelSmall,
              )
            }
          }
          IconButton(onClick = onDismiss) {
            Icon(Icons.Outlined.Close, contentDescription = "Close YouTube Queue")
          }
        }

        queueState.currentTrack?.let { current ->
          Surface(
            shape = RoundedCornerShape(16.dp),
            color = if (colors.isDark) GoogleAiModeCardDark else Color(0xFFFEF2F2),
            border = BorderStroke(1.dp, Color(0xFFDC2626).copy(alpha = 0.32f)),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(
              modifier = Modifier.padding(14.dp),
              verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Text(
                text = "NOW QUEUED",
                color = Color(0xFFDC2626),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
              )
              Text(
                text = current.title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
              )
              Text(
                text = current.artistOrMood,
                color = colors.mutedText,
                style = MaterialTheme.typography.bodySmall,
              )
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                IconButton(onClick = onPlayPrevious, modifier = Modifier.testTag("yt_queue_prev_button")) {
                  Icon(Icons.Outlined.SkipPrevious, contentDescription = "Previous track")
                }
                Button(
                  onClick = { onPlayTrackAt(queueState.currentIndex) },
                  shape = CircleShape,
                  colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626), contentColor = Color.White),
                  modifier = Modifier.testTag("yt_queue_play_current_button"),
                ) {
                  Icon(Icons.Outlined.PlayArrow, contentDescription = null)
                  Spacer(modifier = Modifier.width(4.dp))
                  Text("Play on YouTube")
                }
                IconButton(onClick = onPlayNext, modifier = Modifier.testTag("yt_queue_next_button")) {
                  Icon(Icons.Outlined.SkipNext, contentDescription = "Next track")
                }
                IconButton(onClick = onCycleRepeatMode, modifier = Modifier.testTag("yt_queue_repeat_button")) {
                  Icon(Icons.Outlined.Repeat, contentDescription = "Cycle repeat mode", tint = NeonCyan)
                }
              }
            }
          }
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          OutlinedTextField(
            value = queryInput,
            onValueChange = { queryInput = it },
            placeholder = { Text("Add song, artist, or mood playlist...") },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.weight(1f).testTag("yt_queue_add_input"),
          )
          IconButton(
            onClick = {
              if (queryInput.isNotBlank()) {
                onAddToQueue(queryInput)
                queryInput = ""
              }
            },
            modifier = Modifier.size(48.dp).testTag("yt_queue_add_button"),
          ) {
            Icon(Icons.Outlined.Add, contentDescription = "Add to queue")
          }
          IconButton(
            onClick = {
              if (queryInput.isNotBlank()) {
                onPlayQuery(queryInput)
                queryInput = ""
              }
            },
            modifier = Modifier.size(48.dp).testTag("yt_queue_play_now_button"),
          ) {
            Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Play immediately", tint = Color(0xFFDC2626))
          }
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          queueState.tracks.forEachIndexed { idx, track ->
            val isCurrent = idx == queueState.currentIndex
            Surface(
              onClick = { onPlayTrackAt(idx) },
              shape = RoundedCornerShape(14.dp),
              color =
                if (isCurrent) Color(0xFFDC2626).copy(alpha = 0.14f)
                else colors.activeChipContainer.copy(alpha = 0.55f),
              border =
                BorderStroke(
                  1.dp,
                  if (isCurrent) Color(0xFFDC2626).copy(alpha = 0.55f)
                  else MaterialTheme.colorScheme.outline.copy(alpha = 0.28f),
                ),
              modifier = Modifier.fillMaxWidth().testTag("yt_queue_track_$idx"),
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                Icon(
                  imageVector = Icons.Outlined.MusicNote,
                  contentDescription = null,
                  tint = if (isCurrent) Color(0xFFDC2626) else NeonCyan,
                  modifier = Modifier.size(20.dp),
                )
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = track.title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  Text(
                    text = track.artistOrMood,
                    color = colors.mutedText,
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                  )
                }
                IconButton(onClick = { onRemoveTrack(track.id) }) {
                  Icon(Icons.Outlined.Delete, contentDescription = "Remove track", tint = colors.mutedText, modifier = Modifier.size(18.dp))
                }
              }
            }
          }
        }
      }
    }
  }
}

/**
 * Interactive Mini-App / Mini-Tool Builder & Live Preview Studio (locally persisted, zero DCL).
 */
@Composable
fun MiniAppStudioSheet(
  savedApps: List<MiniAppRecord>,
  activeAppId: String?,
  onSelectApp: (String) -> Unit,
  onCreateApp: (MiniAppKind, String) -> Unit,
  onUpdateApp: (MiniAppRecord) -> Unit,
  onDeleteApp: (String) -> Unit,
  onDismiss: () -> Unit,
  modifier: Modifier = Modifier,
) {
  BackHandler(onBack = onDismiss)
  val colors = LocalMousomiColors.current
  var selectedKind by remember { mutableStateOf(MiniAppKind.POMODORO) }
  var titleInput by remember { mutableStateOf("") }
  val activeApp = savedApps.firstOrNull { it.id == activeAppId } ?: savedApps.firstOrNull()

  Box(
    modifier =
      modifier
        .fillMaxSize()
        .background(Color.Black.copy(alpha = 0.72f))
        .statusBarsPadding()
        .navigationBarsPadding()
        .padding(14.dp)
        .testTag("mini_app_studio_sheet"),
    contentAlignment = Alignment.Center,
  ) {
    Surface(
      shape = RoundedCornerShape(24.dp),
      color = if (colors.isDark) GoogleAiModeSurfaceDark else MaterialTheme.colorScheme.surface,
      border = BorderStroke(1.dp, NeonCyan.copy(alpha = 0.35f)),
      modifier = Modifier.fillMaxWidth().heightIn(max = 680.dp),
    ) {
      Column(
        modifier = Modifier.padding(18.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(Icons.Outlined.Apps, contentDescription = null, tint = NeonCyan)
            Column {
              Text(
                text = "Mini-App Builder & Live Preview",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
              )
              Text(
                text = "Create interactive tools & save locally (${savedApps.size} saved)",
                color = colors.mutedText,
                style = MaterialTheme.typography.labelSmall,
              )
            }
          }
          IconButton(onClick = onDismiss) {
            Icon(Icons.Outlined.Close, contentDescription = "Close Mini-App Studio")
          }
        }

        // Create new mini-app bar
        Row(
          modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          MiniAppKind.entries.forEach { kind ->
            FilterChip(
              selected = selectedKind == kind,
              onClick = { selectedKind = kind },
              label = { Text(kind.displayLabel.substringBefore(" ")) },
              modifier = Modifier.testTag("mini_app_kind_${kind.name}"),
            )
          }
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          OutlinedTextField(
            value = titleInput,
            onValueChange = { titleInput = it },
            placeholder = { Text("Name your ${selectedKind.displayLabel}...") },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.weight(1f).testTag("mini_app_title_input"),
          )
          Button(
            onClick = {
              onCreateApp(selectedKind, titleInput)
              titleInput = ""
            },
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.height(52.dp).testTag("mini_app_create_button"),
          ) {
            Icon(Icons.Outlined.Add, contentDescription = null)
            Spacer(modifier = Modifier.width(4.dp))
            Text("Create")
          }
        }

        if (savedApps.isNotEmpty()) {
          Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            savedApps.forEachIndexed { idx, app ->
              FilterChip(
                selected = activeApp?.id == app.id,
                onClick = { onSelectApp(app.id) },
                label = { Text(app.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                modifier = Modifier.testTag("saved_mini_app_chip_$idx"),
              )
            }
          }
        }

        if (activeApp != null) {
          Surface(
            shape = RoundedCornerShape(18.dp),
            color = if (colors.isDark) GoogleAiModeCardDark else Color(0xFFF3F7FD),
            border = BorderStroke(1.dp, GoogleBlue.copy(alpha = 0.35f)),
            modifier = Modifier.fillMaxWidth().testTag("mini_app_live_preview"),
          ) {
            Column(
              modifier = Modifier.padding(14.dp),
              verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(activeApp.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                  Text(activeApp.kind.description, color = colors.mutedText, style = MaterialTheme.typography.labelSmall)
                }
                IconButton(onClick = { onDeleteApp(activeApp.id) }) {
                  Icon(Icons.Outlined.Delete, contentDescription = "Delete mini-app", tint = Color(0xFFEF4444))
                }
              }

              HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))

              when (activeApp.kind) {
                MiniAppKind.POMODORO -> PomodoroMiniAppPreview()
                MiniAppKind.TIP_UNIT_CALC -> TipAndUnitMiniAppPreview()
                MiniAppKind.HABIT_TRACKER,
                MiniAppKind.CALENDAR_AGENDA,
                MiniAppKind.CUSTOM_CHECKLIST ->
                  ChecklistMiniAppPreview(
                    app = activeApp,
                    onUpdateApp = onUpdateApp,
                  )
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun PomodoroMiniAppPreview() {
  var secondsLeft by remember { mutableIntStateOf(25 * 60) }
  var running by remember { mutableStateOf(false) }

  LaunchedEffect(running) {
    while (running && secondsLeft > 0) {
      delay(1000L)
      secondsLeft = (secondsLeft - 1).coerceAtLeast(0)
    }
    if (secondsLeft == 0) running = false
  }

  val mins = secondsLeft / 60
  val secs = secondsLeft % 60
  val formatted = "%02d:%02d".format(mins, secs)

  Column(
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(10.dp),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Text(
      text = formatted,
      fontSize = 40.sp,
      fontWeight = FontWeight.Bold,
      color = NeonCyan,
      modifier = Modifier.testTag("pomodoro_timer_display"),
    )
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
      Button(
        onClick = { running = !running },
        modifier = Modifier.testTag("pomodoro_toggle_button"),
      ) {
        Icon(if (running) Icons.Outlined.Pause else Icons.Outlined.PlayArrow, contentDescription = null)
        Spacer(modifier = Modifier.width(6.dp))
        Text(if (running) "Pause" else "Start Focus")
      }
      OutlinedButton(
        onClick = {
          running = false
          secondsLeft = 25 * 60
        },
      ) {
        Icon(Icons.Outlined.Refresh, contentDescription = null)
        Spacer(modifier = Modifier.width(4.dp))
        Text("Reset")
      }
    }
  }
}

@Composable
private fun TipAndUnitMiniAppPreview() {
  var amountText by remember { mutableStateOf("1000") }
  var celsiusText by remember { mutableStateOf("28") }
  val amount = amountText.toDoubleOrNull() ?: 0.0
  val tip10 = amount * 0.10
  val total = amount + tip10
  val celsius = celsiusText.toDoubleOrNull() ?: 0.0
  val fahrenheit = (celsius * 9.0 / 5.0) + 32.0

  Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
    OutlinedTextField(
      value = amountText,
      onValueChange = { amountText = it },
      label = { Text("Bill Amount") },
      singleLine = true,
      modifier = Modifier.fillMaxWidth(),
    )
    Text(
      text = "10% Tip: ${"%.2f".format(tip10)}  •  Total: ${"%.2f".format(total)}",
      style = MaterialTheme.typography.bodyMedium,
      fontWeight = FontWeight.SemiBold,
      color = NeonGreen,
    )
    OutlinedTextField(
      value = celsiusText,
      onValueChange = { celsiusText = it },
      label = { Text("Temperature (°C)") },
      singleLine = true,
      modifier = Modifier.fillMaxWidth(),
    )
    Text(
      text = "${"%.1f".format(celsius)} °C  =  ${"%.1f".format(fahrenheit)} °F",
      style = MaterialTheme.typography.bodyMedium,
      fontWeight = FontWeight.SemiBold,
      color = NeonCyan,
    )
  }
}

@Composable
private fun ChecklistMiniAppPreview(
  app: MiniAppRecord,
  onUpdateApp: (MiniAppRecord) -> Unit,
) {
  var newItemText by remember { mutableStateOf("") }
  val doneCount = app.checkedIndices.count { it in app.items.indices }
  val progress = if (app.items.isEmpty()) 0f else doneCount.toFloat() / app.items.size.toFloat()

  Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
    if (app.items.isNotEmpty()) {
      LinearProgressIndicator(
        progress = { progress },
        modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape),
      )
      Text(
        text = "$doneCount of ${app.items.size} completed",
        style = MaterialTheme.typography.labelSmall,
      )
    }

    app.items.forEachIndexed { idx, label ->
      val checked = idx in app.checkedIndices
      Row(
        modifier =
          Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable {
              val nextChecked =
                if (checked) app.checkedIndices.filterNot { it == idx }
                else (app.checkedIndices + idx).distinct()
              onUpdateApp(app.copy(checkedIndices = nextChecked))
            }
            .padding(vertical = 6.dp, horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Icon(
          imageVector = if (checked) Icons.Outlined.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
          contentDescription = null,
          tint = if (checked) NeonGreen else MaterialTheme.colorScheme.outline,
          modifier = Modifier.size(20.dp),
        )
        Text(
          text = label,
          style = MaterialTheme.typography.bodyMedium,
          modifier = Modifier.weight(1f),
        )
      }
    }

    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      OutlinedTextField(
        value = newItemText,
        onValueChange = { newItemText = it },
        placeholder = { Text("Add new entry...") },
        singleLine = true,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.weight(1f),
      )
      IconButton(
        onClick = {
          if (newItemText.isNotBlank()) {
            onUpdateApp(app.copy(items = app.items + newItemText.trim()))
            newItemText = ""
          }
        },
        modifier = Modifier.size(48.dp),
      ) {
        Icon(Icons.Outlined.Add, contentDescription = "Add entry")
      }
    }
  }
}

/**
 * Advanced Live Google Maps Journey Analyzer & Real-Time GPS Voice Narrator Sheet.
 */
@Composable
fun LiveJourneyGuideSheet(
  state: LiveJourneyGuideState,
  onStartJourney: (String) -> Unit,
  onOpenGoogleMaps: () -> Unit,
  onSpeakUpdateNow: () -> Unit,
  onRequestLocationPermission: () -> Unit,
  onStopJourney: () -> Unit,
  onDismiss: () -> Unit,
  modifier: Modifier = Modifier,
) {
  BackHandler(onBack = onDismiss)
  val colors = LocalMousomiColors.current
  var destinationInput by remember(state.destinationName) { mutableStateOf(state.destinationName) }

  Box(
    modifier =
      modifier
        .fillMaxSize()
        .background(Color.Black.copy(alpha = 0.72f))
        .statusBarsPadding()
        .navigationBarsPadding()
        .padding(14.dp)
        .testTag("live_journey_guide_sheet"),
    contentAlignment = Alignment.BottomCenter,
  ) {
    Surface(
      shape = RoundedCornerShape(24.dp),
      color = if (colors.isDark) GoogleAiModeSurfaceDark else MaterialTheme.colorScheme.surface,
      border = BorderStroke(1.dp, NeonCyan.copy(alpha = 0.38f)),
      modifier = Modifier.fillMaxWidth().heightIn(max = 680.dp),
    ) {
      Column(
        modifier = Modifier.padding(18.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Surface(
              shape = CircleShape,
              color = GoogleBlue.copy(alpha = 0.18f),
              modifier = Modifier.size(40.dp),
            ) {
              Box(contentAlignment = Alignment.Center) {
                Icon(
                  imageVector = Icons.Outlined.Navigation,
                  contentDescription = "Live Google Maps Journey Guide",
                  tint = NeonCyan,
                  modifier = Modifier.size(22.dp),
                )
              }
            }
            Column {
              Text(
                text = "Live Maps Journey Guide",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
              )
              Text(
                text =
                  if (state.isActive) state.statusNote.ifBlank { "Live GPS & Viral Spot Narrator" }
                  else "Real-time distance, ETA & viral spots spoken aloud",
                color = colors.mutedText,
                style = MaterialTheme.typography.labelSmall,
              )
            }
          }
          IconButton(onClick = onDismiss, modifier = Modifier.testTag("close_journey_guide_button")) {
            Icon(Icons.Outlined.Close, contentDescription = "Close Journey Guide")
          }
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          OutlinedTextField(
            value = destinationInput,
            onValueChange = { destinationInput = it },
            placeholder = { Text("Enter destination (e.g., Digha, Darjeeling, Howrah)…") },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.weight(1f).testTag("journey_destination_input"),
          )
          Button(
            onClick = {
              val dest = destinationInput.trim()
              if (dest.isNotBlank()) {
                onStartJourney(dest)
              }
            },
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.height(52.dp).testTag("journey_start_button"),
          ) {
            Icon(Icons.Outlined.Navigation, contentDescription = null)
            Spacer(modifier = Modifier.width(4.dp))
            Text("Go")
          }
        }

        if (state.isActive) {
          Surface(
            shape = RoundedCornerShape(18.dp),
            color = if (colors.isDark) GoogleAiModeCardDark else Color(0xFFEFF6FF),
            border = BorderStroke(1.dp, NeonCyan.copy(alpha = 0.42f)),
            modifier = Modifier.fillMaxWidth().testTag("journey_active_telemetry_card"),
          ) {
            Column(
              modifier = Modifier.padding(14.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = state.destinationName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                  )
                  if (state.resolvedAddress.isNotBlank()) {
                    Text(
                      text = state.resolvedAddress,
                      color = colors.mutedText,
                      style = MaterialTheme.typography.labelSmall,
                      maxLines = 2,
                      overflow = TextOverflow.Ellipsis,
                    )
                  }
                }
                Surface(
                  shape = CircleShape,
                  color = NeonGreen.copy(alpha = 0.18f),
                ) {
                  Text(
                    text = if (state.hasLocationPermission) "GPS LIVE" else "MAPS ONLY",
                    color = NeonGreen,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                  )
                }
              }

              val distText =
                JourneyNavigationGuideEngine.formatDistanceLabel(
                  state.remainingDistanceMeters,
                  state.preferBengaliNarration,
                )
              val etaText =
                state.estimatedMinutesRemaining?.let { mins ->
                  if (state.preferBengaliNarration) "প্রায় $mins মিনিট" else "~$mins min ETA"
                } ?: if (state.hasLocationPermission) "Acquiring GPS…" else "Enable GPS for live ETA"

              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                Surface(
                  shape = RoundedCornerShape(12.dp),
                  color = Color.White.copy(alpha = if (colors.isDark) 0.06f else 0.72f),
                  modifier = Modifier.weight(1f),
                ) {
                  Column(modifier = Modifier.padding(10.dp)) {
                    Text("Remaining Distance", color = colors.mutedText, style = MaterialTheme.typography.labelSmall)
                    Text(distText, fontWeight = FontWeight.Bold, color = NeonCyan, style = MaterialTheme.typography.bodyMedium)
                  }
                }
                Surface(
                  shape = RoundedCornerShape(12.dp),
                  color = Color.White.copy(alpha = if (colors.isDark) 0.06f else 0.72f),
                  modifier = Modifier.weight(1f),
                ) {
                  Column(modifier = Modifier.padding(10.dp)) {
                    Text("Estimated Time", color = colors.mutedText, style = MaterialTheme.typography.labelSmall)
                    Text(etaText, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                  }
                }
              }

              if (state.isAnalyzingRoute) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth().clip(CircleShape))
                Text(
                  text = "Analyzing famous landmarks & viral spots along your route…",
                  color = colors.mutedText,
                  style = MaterialTheme.typography.labelSmall,
                )
              } else if (state.routeOverview.isNotBlank()) {
                Text(
                  text = state.routeOverview,
                  style = MaterialTheme.typography.bodySmall,
                  color = colors.mutedText,
                )
              }

              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Button(
                  onClick = onOpenGoogleMaps,
                  shape = RoundedCornerShape(12.dp),
                  modifier = Modifier.weight(1f).testTag("journey_open_maps_button"),
                ) {
                  Icon(Icons.Outlined.LocationOn, contentDescription = null, modifier = Modifier.size(18.dp))
                  Spacer(modifier = Modifier.width(4.dp))
                  Text("Google Maps", maxLines = 1)
                }
                OutlinedButton(
                  onClick = onSpeakUpdateNow,
                  shape = RoundedCornerShape(12.dp),
                  modifier = Modifier.weight(1f).testTag("journey_speak_update_button"),
                ) {
                  Icon(Icons.Outlined.RecordVoiceOver, contentDescription = null, modifier = Modifier.size(18.dp))
                  Spacer(modifier = Modifier.width(4.dp))
                  Text("Speak Now", maxLines = 1)
                }
              }

              if (!state.hasLocationPermission) {
                OutlinedButton(
                  onClick = onRequestLocationPermission,
                  shape = RoundedCornerShape(12.dp),
                  border = BorderStroke(1.dp, WarmAmber.copy(alpha = 0.7f)),
                  modifier = Modifier.fillMaxWidth().testTag("journey_grant_gps_button"),
                ) {
                  Icon(Icons.Outlined.LocationOn, contentDescription = null, tint = WarmAmber)
                  Spacer(modifier = Modifier.width(6.dp))
                  Text("Allow GPS for Live KM & Auto Voice Updates", color = WarmAmber)
                }
              }
            }
          }

          if (state.famousAndViralSpots.isNotEmpty()) {
            Text(
              text = "FAMOUS & VIRAL SPOTS ALONG YOUR ROUTE",
              style = MaterialTheme.typography.labelSmall,
              color = colors.mutedText,
              fontWeight = FontWeight.Bold,
            )
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
              state.famousAndViralSpots.forEachIndexed { idx, spot ->
                Surface(
                  shape = RoundedCornerShape(14.dp),
                  color = colors.activeChipContainer.copy(alpha = 0.6f),
                  border =
                    BorderStroke(
                      1.dp,
                      if (spot.announced) NeonGreen.copy(alpha = 0.45f)
                      else MaterialTheme.colorScheme.outline.copy(alpha = 0.25f),
                    ),
                  modifier = Modifier.fillMaxWidth().testTag("journey_spot_$idx"),
                ) {
                  Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                  ) {
                    Row(
                      modifier = Modifier.fillMaxWidth(),
                      horizontalArrangement = Arrangement.SpaceBetween,
                      verticalAlignment = Alignment.CenterVertically,
                    ) {
                      Text(
                        text = spot.title,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f),
                      )
                      Surface(
                        shape = CircleShape,
                        color =
                          if (spot.tag.contains("Viral", ignoreCase = true)) WarmAmber.copy(alpha = 0.22f)
                          else NeonCyan.copy(alpha = 0.18f),
                      ) {
                        Text(
                          text = if (spot.announced) "${spot.tag} • Spoken" else spot.tag,
                          style = MaterialTheme.typography.labelSmall,
                          color = if (spot.tag.contains("Viral", ignoreCase = true)) WarmAmber else NeonCyan,
                          modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                        )
                      }
                    }
                    Text(
                      text = spot.summary,
                      style = MaterialTheme.typography.bodySmall,
                      color = colors.mutedText,
                    )
                  }
                }
              }
            }
          }

          OutlinedButton(
            onClick = onStopJourney,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, Color(0xFFEF4444).copy(alpha = 0.6f)),
            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("journey_stop_button"),
          ) {
            Text("End Journey Narrator", color = Color(0xFFEF4444), fontWeight = FontWeight.SemiBold)
          }
        }
      }
    }
  }
}
