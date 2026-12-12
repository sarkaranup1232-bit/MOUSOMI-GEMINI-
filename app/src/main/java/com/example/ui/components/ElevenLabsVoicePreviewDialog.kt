package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.core.voice.ElevenLabsTtsService
import com.example.ui.theme.DisplayFontFamily
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.LocalMousomiColors
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonGreen
import com.example.ui.theme.WarmAmber
import kotlin.math.sin

data class VoicePreviewSamplePreset(
  val id: String,
  val label: String,
  val text: String,
)

val DEFAULT_VOICE_PREVIEW_PRESETS: List<VoicePreviewSamplePreset> =
  listOf(
    VoicePreviewSamplePreset(
      id = "bn",
      label = "বাংলা (Bengali)",
      text = "নমস্কার, আমি মৌসুমী। আপনার ইলেভেন ল্যাবস ভয়েস সঠিকভাবে কাজ করছে এবং কথাগুলো একদম স্বাভাবিক শোনাচ্ছে।",
    ),
    VoicePreviewSamplePreset(
      id = "en",
      label = "English",
      text = "Hello, I am Mousomi. Your ElevenLabs studio voice is connected and ready for natural, zero-robotic live conversations.",
    ),
    VoicePreviewSamplePreset(
      id = "hi",
      label = "हिन्दी (Hindi)",
      text = "नमस्ते, मैं मौसमी हूँ। आपकी इलेवन लैब्स आवाज़ बिल्कुल प्राकृतिक और साफ़ सुनाई दे रही है।",
    ),
    VoicePreviewSamplePreset(
      id = "live",
      label = "Live Wake Check",
      text = "Mousomi is awake and listening. How can I help you right now?",
    ),
  )

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ElevenLabsVoicePreviewDialog(
  apiKey: String,
  voiceId: String,
  modelId: String,
  voiceName: String,
  sampleText: String,
  isPlaying: Boolean,
  isVerifying: Boolean,
  voiceRmsNormalized: Float,
  statusMessage: String?,
  isError: Boolean,
  onSampleTextChange: (String) -> Unit,
  onPlaySample: () -> Unit,
  onStopPlayback: () -> Unit,
  onVerifyAndActivate: () -> Unit,
  onDismiss: () -> Unit,
  onApiKeyChange: (String) -> Unit = {},
  onVoiceIdChange: (String) -> Unit = {},
  onModelIdChange: (String) -> Unit = {},
) {
  val colors = LocalMousomiColors.current
  val sanitizedVoiceId = ElevenLabsTtsService.sanitizeVoiceId(voiceId)
  val hasCredentials = apiKey.isNotBlank() && sanitizedVoiceId.isNotBlank()
  var showCredentialsEditor by remember { mutableStateOf(apiKey.isBlank() || voiceId.isBlank()) }
  var showApiKey by remember { mutableStateOf(false) }
  val modelOptions =
    listOf(
      ElevenLabsTtsService.MODEL_MULTILINGUAL_V2 to "Multilingual v2",
      ElevenLabsTtsService.MODEL_FLASH_V2_5 to "Flash v2.5",
      ElevenLabsTtsService.MODEL_TURBO_V2_5 to "Turbo v2.5",
    )
  val smoothEnergy by animateFloatAsState(
    targetValue = if (isPlaying) voiceRmsNormalized.coerceIn(0.18f, 1f) else 0.08f,
    animationSpec = spring(dampingRatio = 0.65f, stiffness = 420f),
    label = "voice_preview_rms",
  )

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    Surface(
      shape = RoundedCornerShape(24.dp),
      color = MaterialTheme.colorScheme.surface,
      border =
        BorderStroke(
          width = 1.dp,
          color =
            when {
              isError -> MaterialTheme.colorScheme.error.copy(alpha = 0.55f)
              isPlaying -> NeonGreen.copy(alpha = 0.65f)
              else -> NeonCyan.copy(alpha = 0.4f)
            },
        ),
      tonalElevation = 8.dp,
      modifier =
        Modifier
          .fillMaxWidth()
          .padding(horizontal = 16.dp, vertical = 20.dp)
          .testTag("elevenlabs_voice_preview_dialog"),
    ) {
      Column(
        modifier =
          Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        // Header
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.weight(1f),
          ) {
            Box(
              contentAlignment = Alignment.Center,
              modifier =
                Modifier
                  .size(40.dp)
                  .clip(RoundedCornerShape(12.dp))
                  .background(
                    Brush.linearGradient(
                      colors = listOf(ElectricBlue.copy(alpha = 0.25f), NeonCyan.copy(alpha = 0.22f)),
                    ),
                  ),
            ) {
              Icon(
                imageVector = Icons.Outlined.GraphicEq,
                contentDescription = "ElevenLabs Voice Preview",
                tint = NeonCyan,
                modifier = Modifier.size(22.dp),
              )
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
              Text(
                text = "ElevenLabs Voice Preview",
                fontFamily = DisplayFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 18.sp,
              )
              Text(
                text =
                  if (voiceName.isNotBlank()) "$voiceName · $modelId"
                  else "Voice ID: ${voiceId.ifBlank { "Not entered" }.take(16)} · $modelId",
                style = MaterialTheme.typography.labelSmall,
                color = colors.mutedText,
              )
            }
          }
          IconButton(
            onClick = onDismiss,
            modifier =
              Modifier
                .minimumInteractiveComponentSize()
                .testTag("voice_preview_close_button"),
          ) {
            Icon(Icons.Outlined.Close, contentDescription = "Close Voice Preview")
          }
        }

        // Live PCM Waveform Visualizer Bar
        Surface(
          shape = RoundedCornerShape(16.dp),
          color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = if (isPlaying) "Streaming Studio Audio" else "Ready to Test",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = if (isPlaying) NeonGreen else NeonCyan,
              )
              Text(
                text = if (isPlaying) "24kHz PCM Live" else "ElevenLabs Direct",
                style = MaterialTheme.typography.labelSmall,
                color = colors.mutedText,
              )
            }
            Row(
              modifier = Modifier.fillMaxWidth().height(36.dp),
              horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              val barCount = 14
              for (index in 0 until barCount) {
                val centerWeight = 1f - (kotlin.math.abs(index - (barCount - 1) / 2f) / (barCount / 2f)) * 0.55f
                val waveRipple = if (isPlaying) (0.72f + 0.28f * sin((index * 0.85f) + smoothEnergy * 8f).toFloat()) else 0.25f
                val barHeightDp = (6f + 28f * smoothEnergy * centerWeight * waveRipple).coerceIn(5f, 34f)
                Box(
                  modifier =
                    Modifier
                      .width(6.dp)
                      .height(barHeightDp.dp)
                      .clip(RoundedCornerShape(50))
                      .background(
                        if (isPlaying) {
                          Brush.verticalGradient(listOf(NeonCyan, NeonGreen))
                        } else {
                          Brush.verticalGradient(
                            listOf(
                              NeonCyan.copy(alpha = 0.35f),
                              ElectricBlue.copy(alpha = 0.25f),
                            ),
                          )
                        },
                      ),
                )
              }
            }
          }
        }

        // Editable Credentials & Model Section (allows testing any API Key, Voice ID, and Model right inside the preview dialog)
        Surface(
          shape = RoundedCornerShape(16.dp),
          color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
          border =
            BorderStroke(
              1.dp,
              if (hasCredentials) NeonGreen.copy(alpha = 0.35f) else WarmAmber.copy(alpha = 0.4f),
            ),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                  text = if (hasCredentials) "Credentials Ready to Test" else "Enter ElevenLabs Credentials",
                  style = MaterialTheme.typography.labelLarge,
                  fontWeight = FontWeight.SemiBold,
                  color = if (hasCredentials) NeonGreen else WarmAmber,
                )
                Text(
                  text =
                    if (hasCredentials) {
                      "Voice ID: ${sanitizedVoiceId.take(14)}${if (sanitizedVoiceId.length > 14) "…" else ""} · $modelId"
                    } else {
                      "Add API Key & Voice ID below to stream a live preview"
                    },
                  style = MaterialTheme.typography.labelSmall,
                  color = colors.mutedText,
                )
              }
              TextButton(
                onClick = { showCredentialsEditor = !showCredentialsEditor },
                modifier =
                  Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("voice_preview_toggle_credentials_button"),
              ) {
                Text(if (showCredentialsEditor) "Hide" else "Edit")
                Spacer(modifier = Modifier.width(4.dp))
                Icon(
                  imageVector =
                    if (showCredentialsEditor) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                  contentDescription = if (showCredentialsEditor) "Hide credentials" else "Edit credentials",
                  modifier = Modifier.size(18.dp),
                )
              }
            }

            AnimatedVisibility(visible = showCredentialsEditor) {
              Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                  value = apiKey,
                  onValueChange = onApiKeyChange,
                  label = { Text("ElevenLabs API Key") },
                  placeholder = { Text("sk_...") },
                  singleLine = true,
                  leadingIcon = { Icon(Icons.Outlined.Key, contentDescription = null) },
                  visualTransformation =
                    if (showApiKey) VisualTransformation.None else PasswordVisualTransformation(),
                  trailingIcon = {
                    IconButton(
                      onClick = { showApiKey = !showApiKey },
                      modifier = Modifier.minimumInteractiveComponentSize(),
                    ) {
                      Icon(
                        imageVector =
                          if (showApiKey) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                        contentDescription =
                          if (showApiKey) "Hide ElevenLabs API key" else "Show ElevenLabs API key",
                      )
                    }
                  },
                  shape = RoundedCornerShape(14.dp),
                  modifier = Modifier.fillMaxWidth().testTag("voice_preview_api_key_input"),
                )

                val showVoiceIdFormatHint = voiceId.isNotBlank() && sanitizedVoiceId.isBlank()
                OutlinedTextField(
                  value = voiceId,
                  onValueChange = onVoiceIdChange,
                  label = { Text("ElevenLabs Voice ID") },
                  placeholder = { Text("e.g. EXAVITQu4vr4xnSDxMaL") },
                  singleLine = true,
                  isError = showVoiceIdFormatHint,
                  supportingText =
                    if (showVoiceIdFormatHint) {
                      { Text("Voice ID must be 8–64 letters, numbers, underscores, or hyphens.") }
                    } else {
                      null
                    },
                  leadingIcon = { Icon(Icons.Outlined.AutoAwesome, contentDescription = null) },
                  shape = RoundedCornerShape(14.dp),
                  modifier = Modifier.fillMaxWidth().testTag("voice_preview_voice_id_input"),
                )

                Text(
                  text = "Preview Synthesis Model",
                  style = MaterialTheme.typography.labelMedium,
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
                      modifier = Modifier.testTag("voice_preview_model_$id"),
                    )
                  }
                }
              }
            }
          }
        }

        // Quick Sample Presets
        Text(
          text = "Sample Phrases",
          style = MaterialTheme.typography.labelLarge,
        )
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          DEFAULT_VOICE_PREVIEW_PRESETS.forEach { preset ->
            FilterChip(
              selected = sampleText.trim() == preset.text.trim(),
              onClick = { onSampleTextChange(preset.text) },
              label = { Text(preset.label) },
              colors =
                FilterChipDefaults.filterChipColors(
                  selectedContainerColor = colors.activeChipContainer,
                  selectedLabelColor = MaterialTheme.colorScheme.onBackground,
                ),
              modifier = Modifier.testTag("voice_preview_preset_${preset.id}"),
            )
          }
        }

        // Custom Sample Text Input
        OutlinedTextField(
          value = sampleText,
          onValueChange = onSampleTextChange,
          label = { Text("Sample Text to Speak") },
          placeholder = { Text("Type Bengali, English, or Hindi text to test your ElevenLabs voice…") },
          minLines = 3,
          maxLines = 5,
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.fillMaxWidth().testTag("voice_preview_sample_text_input"),
        )

        if (!statusMessage.isNullOrBlank()) {
          val isPositiveStatus =
            !isError && (
              isPlaying ||
                statusMessage.contains("activated", ignoreCase = true) ||
                statusMessage.contains("verified", ignoreCase = true) ||
                statusMessage.contains("finished", ignoreCase = true)
              )
          Surface(
            shape = RoundedCornerShape(12.dp),
            color =
              when {
                isError -> MaterialTheme.colorScheme.error.copy(alpha = 0.12f)
                isPositiveStatus -> NeonGreen.copy(alpha = 0.12f)
                else -> NeonCyan.copy(alpha = 0.1f)
              },
            border =
              BorderStroke(
                1.dp,
                when {
                  isError -> MaterialTheme.colorScheme.error.copy(alpha = 0.45f)
                  isPositiveStatus -> NeonGreen.copy(alpha = 0.45f)
                  else -> NeonCyan.copy(alpha = 0.35f)
                },
              ),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text(
              text = statusMessage,
              style = MaterialTheme.typography.bodySmall,
              color =
                when {
                  isError -> MaterialTheme.colorScheme.error
                  isPositiveStatus -> NeonGreen
                  else -> WarmAmber
                },
              modifier = Modifier.padding(12.dp).testTag("voice_preview_status_banner"),
            )
          }
        }

        // Primary Play / Stop Action
        if (isPlaying) {
          Button(
            onClick = onStopPlayback,
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
            modifier = Modifier.fillMaxWidth().height(50.dp).testTag("voice_preview_stop_button"),
          ) {
            Icon(Icons.Outlined.Stop, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("Stop Preview", color = Color.White, fontWeight = FontWeight.SemiBold)
          }
        } else {
          Button(
            onClick = onPlaySample,
            enabled = hasCredentials && sampleText.isNotBlank() && !isVerifying,
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue),
            modifier = Modifier.fillMaxWidth().height(50.dp).testTag("voice_preview_play_button"),
          ) {
            Icon(Icons.Outlined.PlayArrow, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("Play ElevenLabs Sample", color = Color.White, fontWeight = FontWeight.SemiBold)
          }
        }

        // Save & Activate Globally Action
        OutlinedButton(
          onClick = onVerifyAndActivate,
          enabled = hasCredentials && !isVerifying,
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.fillMaxWidth().height(48.dp).testTag("voice_preview_save_activate_button"),
        ) {
          if (isVerifying) {
            CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("Verifying Credentials…")
          } else {
            Icon(
              imageVector = if (voiceName.isNotBlank()) Icons.Rounded.Check else Icons.Outlined.AutoAwesome,
              contentDescription = null,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text("Verify & Activate Globally for Chat & Live")
          }
        }
      }
    }
  }
}
