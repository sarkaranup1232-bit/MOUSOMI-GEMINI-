package com.example.ui.components

import androidx.camera.core.ImageCapture
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.automirrored.outlined.ScreenShare
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.Cameraswitch
import androidx.compose.material.icons.outlined.CenterFocusWeak
import androidx.compose.material.icons.outlined.CloseFullscreen
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.MicOff
import androidx.compose.material.icons.outlined.PresentToAll
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material.icons.outlined.VideocamOff
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.core.voice.LiveVoiceSessionManager
import com.example.core.voice.VoiceState
import com.example.ui.theme.DisplayFontFamily
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.WarmAmber
import java.io.File

@Composable
fun LiveVideoCameraStage(
  hasCameraPermission: Boolean,
  voiceState: VoiceState,
  voiceRmsNormalized: Float,
  isThinking: Boolean,
  isPaused: Boolean,
  isMuted: Boolean,
  isScreenShareActive: Boolean,
  liveElapsedSeconds: Long,
  latestAssistantText: String,
  capturedPhotoPaths: List<String>,
  selectedPhotoIndex: Int,
  onRequestCameraPermission: () -> Unit,
  onToggleVideoCamera: () -> Unit,
  onCaptureNextPhoto: (File) -> Unit,
  onSelectCapturedPhoto: (Int) -> Unit,
  onShareScreenWithLive: () -> Unit,
  onTogglePause: () -> Unit,
  onToggleMute: () -> Unit,
  onOpenLiveLens: () -> Unit,
  onMinimize: () -> Unit,
  onClose: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  var isFrontCamera by remember { mutableStateOf(false) }
  var imageCaptureRef by remember { mutableStateOf<ImageCapture?>(null) }
  var captureError by remember { mutableStateOf<String?>(null) }

  Column(
    modifier =
      modifier
        .fillMaxSize()
        .background(Color(0xFF050814))
        .testTag("live_video_camera_stage"),
  ) {
    // Top Header Bar ("||| Mousomi Live")
    Row(
      modifier =
        Modifier
          .fillMaxWidth()
          .statusBarsPadding()
          .padding(horizontal = 14.dp, vertical = 10.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Surface(
        onClick = onOpenLiveLens,
        shape = CircleShape,
        color = Color(0xFF0F172A),
        border = BorderStroke(1.dp, NeonCyan.copy(alpha = 0.48f)),
        modifier = Modifier.minimumInteractiveComponentSize().testTag("live_open_lens_button"),
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
          Icon(
            imageVector = Icons.Outlined.CenterFocusWeak,
            contentDescription = "Open Live Lens",
            tint = NeonCyan,
            modifier = Modifier.size(16.dp),
          )
          Text(
            text = "Live Lens",
            color = Color.White,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
          )
        }
      }

      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        VoiceWaveform(
          isActive = !isPaused && !isMuted && (voiceState is VoiceState.Listening || voiceState is VoiceState.Speaking || isThinking),
          rmsNormalized = voiceRmsNormalized,
          accentColor = if (isPaused) WarmAmber else Color.White,
          barCount = 5,
        )
        Text(
          text = "Mousomi Live",
          color = Color.White,
          fontFamily = DisplayFontFamily,
          fontWeight = FontWeight.SemiBold,
          fontSize = 16.sp,
        )
        if (liveElapsedSeconds > 0L) {
          Text(
            text = LiveVoiceSessionManager.formatElapsedMmSs(liveElapsedSeconds),
            color = NeonCyan,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
          )
        }
      }

      Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(
          onClick = onToggleMute,
          modifier = Modifier.size(48.dp).testTag("live_video_mute_button"),
        ) {
          Icon(
            imageVector = if (isMuted) Icons.Outlined.MicOff else Icons.Outlined.Mic,
            contentDescription = if (isMuted) "Unmute microphone" else "Mute microphone",
            tint = if (isMuted) WarmAmber else Color.White,
            modifier = Modifier.size(20.dp),
          )
        }
        IconButton(
          onClick = onMinimize,
          modifier = Modifier.size(48.dp).testTag("live_video_minimize_button"),
        ) {
          Icon(
            imageVector = Icons.Outlined.CloseFullscreen,
            contentDescription = "Minimize Live Video",
            tint = Color.White,
            modifier = Modifier.size(19.dp),
          )
        }
      }
    }

    // Center Rounded CameraX Preview Card
    Box(
      modifier =
        Modifier
          .weight(1f)
          .fillMaxWidth()
          .padding(horizontal = 12.dp)
          .clip(RoundedCornerShape(28.dp))
          .background(Color(0xFF0D1322)),
    ) {
      if (hasCameraPermission) {
        LiveCameraXPreview(
          isFrontCamera = isFrontCamera,
          enableFrameAnalysis = false,
          onImageCaptureReady = { cap -> imageCaptureRef = cap },
          modifier = Modifier.fillMaxSize(),
        )
      } else {
        Column(
          modifier = Modifier.align(Alignment.Center).padding(24.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Icon(
            imageVector = Icons.Outlined.Videocam,
            contentDescription = null,
            tint = NeonCyan,
            modifier = Modifier.size(44.dp),
          )
          Text(
            text = "Camera permission needed for Live Video",
            color = Color.White,
            style = MaterialTheme.typography.titleMedium,
          )
          Button(
            onClick = onRequestCameraPermission,
            shape = CircleShape,
            colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue),
            modifier = Modifier.testTag("live_grant_camera_button"),
          ) {
            Text("Enable Camera", color = Color.White)
          }
        }
      }

      // Live Caption & Response Overlay inside top of viewfinder
      val partialSpeech = (voiceState as? VoiceState.Listening)?.partialTranscript.orEmpty()
      if (latestAssistantText.isNotBlank() || partialSpeech.isNotBlank() || isThinking || captureError != null) {
        Surface(
          shape = RoundedCornerShape(18.dp),
          color = Color(0xB8080D1B),
          border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
          modifier =
            Modifier
              .align(Alignment.TopCenter)
              .fillMaxWidth()
              .padding(12.dp)
              .heightIn(max = 124.dp),
        ) {
          Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            if (isThinking) {
              Text("Analyzing visual frame…", color = NeonCyan, fontSize = 12.sp, fontWeight = FontWeight.Medium)
            }
            if (partialSpeech.isNotBlank()) {
              Text("\"$partialSpeech\"", color = NeonCyan, fontSize = 12.sp)
            }
            if (latestAssistantText.isNotBlank()) {
              Text(
                text = latestAssistantText,
                color = Color.White.copy(alpha = 0.94f),
                fontSize = 12.5.sp,
                maxLines = 4,
                overflow = TextOverflow.Ellipsis,
              )
            }
            if (!captureError.isNullOrBlank()) {
              Text(captureError.orEmpty(), color = WarmAmber, fontSize = 12.sp)
            }
          }
        }
      }

      // Filmstrip + "Next Photo" / "See Next Photo" + Flip Camera along bottom of viewfinder
      Column(
        modifier =
          Modifier
            .align(Alignment.BottomCenter)
            .fillMaxWidth()
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        if (capturedPhotoPaths.isNotEmpty()) {
          Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            capturedPhotoPaths.forEachIndexed { idx, path ->
              val selected = idx == selectedPhotoIndex
              Surface(
                onClick = { onSelectCapturedPhoto(idx) },
                shape = RoundedCornerShape(10.dp),
                border =
                  BorderStroke(
                    width = if (selected) 2.dp else 1.dp,
                    color = if (selected) NeonCyan else Color.White.copy(alpha = 0.35f),
                  ),
                modifier = Modifier.size(48.dp).testTag("live_captured_photo_$idx"),
              ) {
                AsyncImage(
                  model = File(path),
                  contentDescription = "Captured live photo ${idx + 1}",
                  contentScale = ContentScale.Crop,
                  modifier = Modifier.fillMaxSize(),
                )
              }
            }
            if (capturedPhotoPaths.size > 1) {
              val nextIdx = (selectedPhotoIndex + 1) % capturedPhotoPaths.size
              Surface(
                onClick = { onSelectCapturedPhoto(nextIdx) },
                shape = CircleShape,
                color = Color(0xCC0A1228),
                border = BorderStroke(1.dp, NeonCyan.copy(alpha = 0.7f)),
                modifier = Modifier.minimumInteractiveComponentSize().testTag("live_see_next_photo_pill"),
              ) {
                Text(
                  text = "See Next (${nextIdx + 1}/${capturedPhotoPaths.size})",
                  color = NeonCyan,
                  fontSize = 12.sp,
                  fontWeight = FontWeight.Medium,
                  modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                )
              }
            }
          }
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          // Capture / "Next Photo" Action
          Surface(
            onClick = {
              captureError = null
              captureLiveCameraPhoto(
                context = context,
                imageCapture = imageCaptureRef,
                onSaved = { file -> onCaptureNextPhoto(file) },
                onError = { err -> captureError = err },
              )
            },
            shape = CircleShape,
            color = Color(0xBF0B1222),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.24f)),
            modifier = Modifier.minimumInteractiveComponentSize().testTag("live_next_photo_button"),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Icon(
                imageVector = Icons.Outlined.CameraAlt,
                contentDescription = "Capture next photo for AI analysis",
                tint = NeonCyan,
                modifier = Modifier.size(18.dp),
              )
              Text(
                text = if (capturedPhotoPaths.isEmpty()) "Analyze Photo" else "Next Photo",
                color = Color.White,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
              )
            }
          }

          // Bottom-Right Circular Camera Flip Button
          Surface(
            onClick = { isFrontCamera = !isFrontCamera },
            shape = CircleShape,
            color = Color(0xBF121826),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.2f)),
            modifier = Modifier.size(48.dp).testTag("live_flip_camera_button"),
          ) {
            Box(contentAlignment = Alignment.Center) {
              Icon(
                imageVector = Icons.Outlined.Cameraswitch,
                contentDescription = "Flip Camera",
                tint = Color.White,
                modifier = Modifier.size(22.dp),
              )
            }
          }
        }
      }
    }

    // Bottom Radiant Blue Glow Bar + 4 Pill Controls ([White Video] [Screen Share] [Pause] [Red Close])
    Box(
      modifier =
        Modifier
          .fillMaxWidth()
          .background(
            Brush.verticalGradient(
              listOf(
                Color(0xFF050814),
                Color(0xE60D38C4),
                Color(0xFF06102A),
              )
            )
          )
          .navigationBarsPadding()
          .padding(horizontal = 20.dp, vertical = 18.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        // 1. Video Camera Toggle (White active surface matching reference)
        Surface(
          onClick = onToggleVideoCamera,
          shape = RoundedCornerShape(28.dp),
          color = Color.White,
          shadowElevation = 8.dp,
          modifier = Modifier.weight(1f).height(52.dp).testTag("live_video_toggle_button"),
        ) {
          Box(contentAlignment = Alignment.Center) {
            Icon(
              imageVector = Icons.Outlined.Videocam,
              contentDescription = "Turn off Live Video camera",
              tint = Color(0xFF0F172A),
              modifier = Modifier.size(24.dp),
            )
          }
        }

        // 2. Screen Share Button
        Surface(
          onClick = onShareScreenWithLive,
          shape = RoundedCornerShape(28.dp),
          color = if (isScreenShareActive) Color(0xFF1D4ED8) else Color(0xFF0C1C4A),
          border =
            if (isScreenShareActive) BorderStroke(1.2.dp, NeonCyan)
            else BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
          modifier = Modifier.weight(1f).height(52.dp).testTag("live_screen_share_button"),
        ) {
          Box(contentAlignment = Alignment.Center) {
            Icon(
              imageVector = if (isScreenShareActive) Icons.AutoMirrored.Outlined.ScreenShare else Icons.Outlined.PresentToAll,
              contentDescription = if (isScreenShareActive) "Stop Screen Share" else "Share Screen with Live",
              tint = Color.White,
              modifier = Modifier.size(22.dp),
            )
          }
        }

        // 3. Pause / Resume Button
        Surface(
          onClick = onTogglePause,
          shape = RoundedCornerShape(28.dp),
          color = if (isPaused) NeonCyan else Color(0xFF0C1C4A),
          border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
          modifier = Modifier.weight(1f).height(52.dp).testTag("live_pause_button"),
        ) {
          Box(contentAlignment = Alignment.Center) {
            Icon(
              imageVector = if (isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
              contentDescription = if (isPaused) "Resume Live Session" else "Pause Live Session",
              tint = if (isPaused) Color.Black else Color.White,
              modifier = Modifier.size(24.dp),
            )
          }
        }

        // 4. Red End / Close Button
        Surface(
          onClick = onClose,
          shape = RoundedCornerShape(28.dp),
          color = Color(0xFFEF4444),
          shadowElevation = 6.dp,
          modifier = Modifier.weight(1f).height(52.dp).testTag("close_gemini_live_button"),
        ) {
          Box(contentAlignment = Alignment.Center) {
            Icon(
              imageVector = Icons.Rounded.Close,
              contentDescription = "End Live Session",
              tint = Color.White,
              modifier = Modifier.size(24.dp),
            )
          }
        }
      }
    }
  }
}
