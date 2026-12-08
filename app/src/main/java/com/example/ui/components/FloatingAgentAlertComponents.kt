package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.accessibility.AccessibilityWorkflowState
import com.example.domain.model.NotificationSummaryRecord
import com.example.ui.theme.DisplayFontFamily
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.WarmAmber

/**
 * Draggable Floating Window Alert & Live Agent card hosted by MousomiOverlayService.
 * Shows live redacted-safe notification alerts, live Accessibility/Agent navigation steps,
 * quick agent action chips, and emergency stop / pause controls.
 */
@Composable
fun FloatingWindowAlertAgentCard(
  activeAlert: NotificationSummaryRecord?,
  recentAlertsCount: Int,
  accessibilityState: AccessibilityWorkflowState,
  agentStatusMessage: String?,
  isPaused: Boolean,
  onReadAlertAloud: (NotificationSummaryRecord) -> Unit,
  onAskAgentAboutAlert: (NotificationSummaryRecord) -> Unit,
  onDismissAlertItem: (String) -> Unit,
  onRunAgentCommand: (String) -> Unit,
  onTogglePause: () -> Unit,
  onEmergencyStop: () -> Unit,
  onDismissWindow: () -> Unit,
  onKeyboardInputFocusChanged: (Boolean) -> Unit = {},
  modifier: Modifier = Modifier,
) {
  var commandInput by remember { mutableStateOf("") }
  val activeAppLabel =
    accessibilityState.activePackageName
      .substringAfterLast('.')
      .replaceFirstChar { it.uppercase() }
      .ifBlank { "System Ready" }

  val borderBrush =
    Brush.linearGradient(
      when {
        activeAlert?.importanceLevel == "High" -> listOf(Color(0xFFF97316), Color(0xFFEF4444), NeonPurple)
        accessibilityState.isWorkflowRunning -> listOf(NeonCyan, ElectricBlue, NeonPurple)
        else -> listOf(NeonCyan.copy(alpha = 0.85f), ElectricBlue.copy(alpha = 0.85f))
      }
    )

  Surface(
    shape = RoundedCornerShape(24.dp),
    color = Color(0xF0080D1B),
    border = BorderStroke(1.5.dp, borderBrush),
    shadowElevation = 20.dp,
    modifier = modifier.widthIn(min = 280.dp, max = 336.dp).testTag("floating_alert_agent_card"),
  ) {
    Column(
      modifier = Modifier.verticalScroll(rememberScrollState()).padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      // Header row
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier.weight(1f),
        ) {
          Box(
            modifier =
              Modifier
                .size(10.dp)
                .background(
                  color =
                    when {
                      isPaused -> WarmAmber
                      accessibilityState.isWorkflowRunning -> NeonCyan
                      activeAlert != null -> Color(0xFF38BDF8)
                      else -> Color(0xFF22C55E)
                    },
                  shape = CircleShape,
                )
          )
          Column {
            Text(
              text = "Live Alert Agent",
              color = Color.White,
              fontFamily = DisplayFontFamily,
              fontWeight = FontWeight.SemiBold,
              fontSize = 14.sp,
            )
            Text(
              text =
                if (accessibilityState.isServiceConnected) "Focus: $activeAppLabel • Accessibility On"
                else "Overlay Agent Active • $recentAlertsCount alerts",
              color = Color.White.copy(alpha = 0.68f),
              fontSize = 11.sp,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }

        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
          IconButton(
            onClick = onTogglePause,
            modifier = Modifier.size(48.dp).testTag("floating_alert_pause_button"),
          ) {
            Icon(
              imageVector = if (isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
              contentDescription = if (isPaused) "Resume Live Agent" else "Pause Live Agent",
              tint = if (isPaused) WarmAmber else Color.White,
              modifier = Modifier.size(18.dp),
            )
          }
          IconButton(
            onClick = onDismissWindow,
            modifier = Modifier.size(48.dp).testTag("floating_alert_dismiss_button"),
          ) {
            Icon(
              imageVector = Icons.Rounded.Close,
              contentDescription = "Close Floating Alert Window",
              tint = Color.White.copy(alpha = 0.85f),
              modifier = Modifier.size(18.dp),
            )
          }
        }
      }

      // Live Notification Alert Card (if present)
      if (activeAlert != null) {
        val importanceColor =
          when (activeAlert.importanceLevel) {
            "High" -> Color(0xFFF87171)
            "Normal" -> NeonCyan
            else -> Color(0xFF94A3B8)
          }
        Surface(
          shape = RoundedCornerShape(16.dp),
          color = Color(0xFF101932),
          border = BorderStroke(1.dp, importanceColor.copy(alpha = 0.48f)),
          modifier = Modifier.fillMaxWidth().testTag("floating_alert_notification_box"),
        ) {
          Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                Icon(
                  imageVector = Icons.Outlined.NotificationsActive,
                  contentDescription = null,
                  tint = importanceColor,
                  modifier = Modifier.size(15.dp),
                )
                Text(
                  text = "${activeAlert.appLabel} • ${activeAlert.importanceLevel}",
                  color = importanceColor,
                  fontSize = 11.5.sp,
                  fontWeight = FontWeight.SemiBold,
                )
              }
              Surface(
                onClick = { onDismissAlertItem(activeAlert.id) },
                shape = CircleShape,
                color = Color.White.copy(alpha = 0.08f),
                modifier = Modifier.testTag("floating_alert_clear_item_button"),
              ) {
                Text(
                  text = "Clear",
                  color = Color.White.copy(alpha = 0.78f),
                  fontSize = 10.5.sp,
                  modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                )
              }
            }

            Text(
              text = activeAlert.title,
              color = Color.White,
              fontSize = 13.sp,
              fontWeight = FontWeight.Medium,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Text(
              text = activeAlert.summary,
              color = Color.White.copy(alpha = 0.80f),
              fontSize = 12.sp,
              maxLines = 3,
              overflow = TextOverflow.Ellipsis,
            )

            if (!activeAlert.suggestedDraftReply.isNullOrBlank()) {
              Text(
                text = "Draft (review): ${activeAlert.suggestedDraftReply}",
                color = NeonCyan,
                fontSize = 11.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
              )
            }

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Surface(
                onClick = { onReadAlertAloud(activeAlert) },
                shape = CircleShape,
                color = Color(0xFF1E293B),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
                modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("floating_alert_read_aloud_button"),
              ) {
                Row(
                  modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                  horizontalArrangement = Arrangement.Center,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Icon(Icons.AutoMirrored.Outlined.VolumeUp, contentDescription = null, tint = NeonCyan, modifier = Modifier.size(15.dp))
                  Spacer(modifier = Modifier.width(4.dp))
                  Text("Read Aloud", color = Color.White, fontSize = 11.5.sp)
                }
              }
              Surface(
                onClick = { onAskAgentAboutAlert(activeAlert) },
                shape = CircleShape,
                color = ElectricBlue.copy(alpha = 0.25f),
                border = BorderStroke(1.dp, ElectricBlue.copy(alpha = 0.7f)),
                modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("floating_alert_ask_agent_button"),
              ) {
                Row(
                  modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                  horizontalArrangement = Arrangement.Center,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Icon(Icons.Outlined.AutoAwesome, contentDescription = null, tint = NeonCyan, modifier = Modifier.size(15.dp))
                  Spacer(modifier = Modifier.width(4.dp))
                  Text("Ask Agent", color = Color.White, fontSize = 11.5.sp)
                }
              }
            }
          }
        }
      }

      // Live Agent / Accessibility Navigation Status Box
      val statusLine =
        accessibilityState.currentStepLabel.ifBlank {
          agentStatusMessage?.takeIf { it.isNotBlank() }
            ?: accessibilityState.lastActionResult.ifBlank {
              "Ready to inspect screen, summarize alerts, or run safe device tasks."
            }
        }
      Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color(0xFF0E1529),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
        modifier = Modifier.fillMaxWidth().heightIn(max = 88.dp),
      ) {
        Text(
          text = statusLine,
          color = if (accessibilityState.isWorkflowRunning) NeonCyan else Color.White.copy(alpha = 0.85f),
          fontSize = 12.sp,
          maxLines = 3,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
        )
      }

      // Quick Live Agent Pills
      Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        listOf(
          "Scroll Down" to "scroll down",
          "Go Back" to "go back",
          "Analyze Screen" to "analyze screen",
        ).forEach { (label, cmd) ->
          Surface(
            onClick = { onRunAgentCommand(cmd) },
            shape = CircleShape,
            color = Color(0xFF151E36),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
            modifier = Modifier.testTag("floating_agent_quick_${cmd.replace(' ', '_')}"),
          ) {
            Text(
              text = label,
              color = Color.White,
              fontSize = 11.5.sp,
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            )
          }
        }
      }

      // Agent Prompt Bar + Emergency Stop
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Surface(
          shape = CircleShape,
          color = Color(0xFF11182D),
          border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
          modifier = Modifier.weight(1f).height(44.dp),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
              if (commandInput.isEmpty()) {
                Text(
                  text = "Command live agent…",
                  color = Color.White.copy(alpha = 0.45f),
                  fontSize = 12.5.sp,
                )
              }
              BasicTextField(
                value = commandInput,
                onValueChange = { commandInput = it },
                singleLine = true,
                textStyle = TextStyle(color = Color.White, fontSize = 12.5.sp),
                cursorBrush = SolidColor(NeonCyan),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions =
                  KeyboardActions(
                    onSend = {
                      val clean = commandInput.trim()
                      if (clean.isNotEmpty()) {
                        commandInput = ""
                        onRunAgentCommand(clean)
                      }
                    }
                  ),
                modifier =
                  Modifier
                    .fillMaxWidth()
                    .onFocusChanged { onKeyboardInputFocusChanged(it.isFocused) }
                    .testTag("floating_alert_agent_input"),
              )
            }
            if (commandInput.isNotBlank()) {
              IconButton(
                onClick = {
                  val clean = commandInput.trim()
                  if (clean.isNotEmpty()) {
                    commandInput = ""
                    onRunAgentCommand(clean)
                  }
                },
                modifier = Modifier.size(32.dp).testTag("floating_alert_agent_send"),
              ) {
                Icon(
                  imageVector = Icons.AutoMirrored.Rounded.Send,
                  contentDescription = "Run Live Agent Command",
                  tint = NeonCyan,
                  modifier = Modifier.size(16.dp),
                )
              }
            }
          }
        }

        Surface(
          onClick = onEmergencyStop,
          shape = CircleShape,
          color = Color(0xFFDC2626),
          modifier = Modifier.size(48.dp).testTag("floating_alert_emergency_stop_button"),
        ) {
          Box(contentAlignment = Alignment.Center) {
            Icon(
              imageVector = Icons.Rounded.Stop,
              contentDescription = "Emergency Stop Live Agent",
              tint = Color.White,
              modifier = Modifier.size(20.dp),
            )
          }
        }
      }
    }
  }
}
