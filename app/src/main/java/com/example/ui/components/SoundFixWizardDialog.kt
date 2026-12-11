package com.example.ui.components

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.FlashlightOff
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Headphones
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.Speaker
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import com.example.core.device.SoundFixState
import com.example.core.device.SoundFixStep
import com.example.ui.theme.DisplayFontFamily
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.LocalMousomiColors
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonGreen
import com.example.ui.theme.NeonViolet

@Composable
fun SoundFixWizardDialog(
    state: SoundFixState,
    onRefreshDiagnostics: () -> Unit,
    onStartSpeakerSweep: () -> Unit,
    onTestLeftChannel: () -> Unit,
    onTestRightChannel: () -> Unit,
    onRunMicCheck: () -> Unit,
    onResetAudioRouting: () -> Unit,
    onStopTests: () -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val colors = LocalMousomiColors.current
    val micPermissionLauncher =
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.RequestPermission()
        ) { granted ->
            onRefreshDiagnostics()
            if (granted) {
                onRunMicCheck()
            }
        }

    LaunchedEffect(Unit) {
        onRefreshDiagnostics()
    }

    DisposableEffect(Unit) {
        onDispose { onStopTests() }
    }

    Dialog(
        onDismissRequest = {
            onStopTests()
            onDismiss()
        },
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, NeonCyan.copy(alpha = 0.4f)),
            tonalElevation = 8.dp,
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 24.dp)
                    .testTag("sound_fix_wizard_dialog"),
        ) {
            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.GraphicEq,
                            contentDescription = "Sound Fix",
                            tint = NeonCyan,
                            modifier = Modifier.size(26.dp),
                        )
                        Column {
                            Text(
                                text = "Sound Fix & Audio Wizard",
                                fontFamily = DisplayFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 19.sp,
                            )
                            Text(
                                text = "Speaker cleaner, stereo check, mic & audio routing",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.mutedText,
                            )
                        }
                    }
                    IconButton(
                        onClick = {
                            onStopTests()
                            onDismiss()
                        },
                        modifier = Modifier.minimumInteractiveComponentSize().testTag("sound_fix_close_button"),
                    ) {
                        Icon(Icons.Outlined.Close, contentDescription = "Close Sound Fix")
                    }
                }

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = state.statusMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        if (state.activeOutputs.isNotEmpty()) {
                            Text(
                                text = "Active outputs: ${state.activeOutputs.joinToString(", ")}",
                                style = MaterialTheme.typography.labelSmall,
                                color = NeonCyan,
                            )
                        }
                    }
                }

                // 1. Speaker Clean Sweep (165Hz -> 440Hz)
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = Color(0xFF161922),
                    border = BorderStroke(1.dp, ElectricBlue.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(Icons.Outlined.Speaker, contentDescription = null, tint = ElectricBlue)
                            Text(
                                text = "Speaker Water & Dust Eject Sweep",
                                style = MaterialTheme.typography.titleSmall,
                                color = Color.White,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                        Text(
                            text =
                                if (state.activeStep == SoundFixStep.SPEAKER_CLEAN_SWEEP) {
                                    "Sweeping tone: ${state.currentHz.toInt()} Hz (165 - 440 Hz)"
                                } else {
                                    "Generates a 4-second 165-440 Hz acoustic sine sweep via AudioTrack."
                                },
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.78f),
                        )
                        if (state.activeStep == SoundFixStep.SPEAKER_CLEAN_SWEEP || state.progress > 0f) {
                            LinearProgressIndicator(
                                progress = { state.progress.coerceIn(0f, 1f) },
                                modifier = Modifier.fillMaxWidth(),
                                color = NeonCyan,
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = onStartSpeakerSweep,
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue),
                                modifier = Modifier.weight(1f).testTag("sound_fix_sweep_button"),
                            ) {
                                Icon(Icons.AutoMirrored.Outlined.VolumeUp, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Run 165-440 Hz Sweep", color = Color.White)
                            }
                            if (state.activeStep != SoundFixStep.IDLE) {
                                TextButton(onClick = onStopTests) {
                                    Text("Stop", color = Color(0xFFFCA5A5))
                                }
                            }
                        }
                    }
                }

                // 2. Left / Right Stereo Channel Balance Test
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    border = BorderStroke(1.dp, NeonViolet.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(Icons.Outlined.Headphones, contentDescription = null, tint = NeonViolet)
                            Text(
                                text = "Left & Right Stereo Channel Test",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            OutlinedButton(
                                onClick = onTestLeftChannel,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f).testTag("sound_fix_left_button"),
                            ) {
                                Text("Test Left (L)")
                            }
                            OutlinedButton(
                                onClick = onTestRightChannel,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f).testTag("sound_fix_right_button"),
                            ) {
                                Text("Test Right (R)")
                            }
                        }
                    }
                }

                // 3. Live Mic Check & Audio Routing Reset
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    border = BorderStroke(1.dp, NeonGreen.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(Icons.Outlined.Mic, contentDescription = null, tint = NeonGreen)
                                Text(
                                    text = "Microphone & Focus Reset",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                            Text(
                                text = state.micDbText,
                                style = MaterialTheme.typography.labelMedium,
                                color = NeonGreen,
                            )
                        }
                        LinearProgressIndicator(
                            progress = { state.micLevelNormalized.coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth(),
                            color = NeonGreen,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedButton(
                                onClick = {
                                    val granted =
                                        ContextCompat.checkSelfPermission(
                                            context,
                                            Manifest.permission.RECORD_AUDIO
                                        ) == PackageManager.PERMISSION_GRANTED
                                    if (granted) {
                                        onRunMicCheck()
                                    } else {
                                        micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                    }
                                },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f).testTag("sound_fix_mic_button"),
                            ) {
                                Text("Check Mic")
                            }
                            Button(
                                onClick = onResetAudioRouting,
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = NeonViolet),
                                modifier = Modifier.weight(1f).testTag("sound_fix_reset_routing_button"),
                            ) {
                                Icon(Icons.Outlined.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Reset Routing", color = Color.White)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ScreenTorchFallbackOverlay(
    onTurnOff: () -> Unit,
) {
    Box(
        modifier =
            Modifier
                .fillMaxSize()
                .background(Color.White)
                .testTag("screen_torch_fallback_overlay"),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Surface(
            shape = CircleShape,
            color = Color(0xFF161922),
            border = BorderStroke(1.5.dp, Color(0xFF38BDF8)),
            modifier = Modifier.padding(bottom = 56.dp),
        ) {
            Button(
                onClick = onTurnOff,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF161922)),
                modifier = Modifier.testTag("screen_torch_turn_off_button"),
            ) {
                Icon(
                    imageVector = Icons.Outlined.FlashlightOff,
                    contentDescription = "Turn off screen torch",
                    tint = Color.White,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Turn Off Screen Torch",
                    color = Color.White,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}
