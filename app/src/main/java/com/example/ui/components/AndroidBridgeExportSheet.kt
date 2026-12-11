package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.ui.theme.DisplayFontFamily
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.LocalMousomiColors
import com.example.ui.theme.NeonCyan

private data class BridgeArtifactTab(
    val title: String,
    val filename: String,
    val code: String,
)

private val bridgeTabs: List<BridgeArtifactTab> = listOf(
    BridgeArtifactTab(
        title = "Manifest",
        filename = "AndroidManifest.xml",
        code = """
<manifest xmlns:android="http://schemas.android.com/apk/res/android">
    <uses-permission android:name="android.permission.INTERNET" />
    <uses-permission android:name="android.permission.RECORD_AUDIO" />
    <uses-permission android:name="android.permission.CAMERA" />
    <uses-permission android:name="android.permission.SYSTEM_ALERT_WINDOW" />
    <uses-permission android:name="android.permission.FOREGROUND_SERVICE" />
    <uses-permission android:name="android.permission.FOREGROUND_SERVICE_MICROPHONE" />
    <uses-permission android:name="android.permission.FOREGROUND_SERVICE_MEDIA_PROJECTION" />

    <application android:name=".MousomiApplication">
        <service
            android:name=".service.MousomiOverlayService"
            android:exported="false"
            android:foregroundServiceType="mediaProjection|microphone" />
        <service
            android:name=".service.MousomiVoiceInteractionService"
            android:permission="android.permission.BIND_VOICE_INTERACTION"
            android:exported="true">
            <intent-filter>
                <action android:name="android.service.voice.VoiceInteractionService" />
            </intent-filter>
        </service>
    </application>
</manifest>
        """.trimIndent(),
    ),
    BridgeArtifactTab(
        title = "AndroidBridge",
        filename = "AndroidBridge.kt",
        code = """
package com.example.bridge

import android.content.Context
import android.content.Intent
import android.hardware.camera2.CameraManager
import android.net.Uri
import android.provider.AlarmClock

class AndroidBridge(private val context: Context) {
    fun toggleTorch(cameraId: String, enabled: Boolean) {
        val manager = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
        manager.setTorchMode(cameraId, enabled)
    }

    fun launchMapsNavigation(destination: String) {
        val uri = Uri.parse("google.navigation:q=${'$'}{Uri.encode(destination)}")
        context.startActivity(Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    fun showAlarms() {
        context.startActivity(Intent(AlarmClock.ACTION_SHOW_ALARMS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}
        """.trimIndent(),
    ),
    BridgeArtifactTab(
        title = "BorderLight",
        filename = "BorderLightOverlayService.kt",
        code = """
package com.example.service

import androidx.compose.ui.graphics.Color

object BorderLightOverlaySpec {
    val edgeColors = listOf(
        Color(0xFF287BFF), // Electric Blue
        Color(0xFF00D9FF), // Cyan
        Color(0xFF873BFF), // Violet
        Color(0xFFD946EF), // Neon Magenta
    )
    const val SCREEN_SHARE_PULSE_MS = 3000L
    const val FADE_OUT_MS = 250
}
        """.trimIndent(),
    ),
    BridgeArtifactTab(
        title = "VoiceService",
        filename = "MousomiVoiceInteractionService.kt",
        code = """
package com.example.service

import android.service.voice.VoiceInteractionService

class MousomiVoiceInteractionService : VoiceInteractionService() {
    override fun onReady() {
        super.onReady()
        // Registers MOUSOMI as eligible Android Default Digital Assistant role
    }
}
        """.trimIndent(),
    ),
)

@Composable
fun AndroidBridgeExportSheet(
    onNotifyCopied: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val colors = LocalMousomiColors.current
    var selectedIndex by remember { mutableIntStateOf(0) }
    val activeTab = bridgeTabs[selectedIndex]

    Dialog(
        onDismissRequest = onDismiss,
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
                    .padding(horizontal = 16.dp, vertical = 16.dp)
                    .testTag("android_bridge_export_sheet"),
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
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
                            imageVector = Icons.Outlined.PhoneAndroid,
                            contentDescription = "Android APK Bridge",
                            tint = NeonCyan,
                            modifier = Modifier.size(24.dp),
                        )
                        Column {
                            Text(
                                text = "Export Android APK Bridge",
                                fontFamily = DisplayFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 18.sp,
                            )
                            Text(
                                text = "Native APK build via ./gradlew assembleDebug",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.mutedText,
                            )
                        }
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.minimumInteractiveComponentSize().testTag("android_bridge_close_button"),
                    ) {
                        Icon(Icons.Outlined.Close, contentDescription = "Close Android Bridge Export")
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    bridgeTabs.forEachIndexed { idx, tab ->
                        FilterChip(
                            selected = idx == selectedIndex,
                            onClick = { selectedIndex = idx },
                            label = { Text(tab.title) },
                            modifier = Modifier.testTag("bridge_tab_${tab.title.lowercase()}"),
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color(0xFF0E121B),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 120.dp, max = 210.dp),
                ) {
                    Column(
                        modifier =
                            Modifier
                                .verticalScroll(rememberScrollState())
                                .horizontalScroll(rememberScrollState())
                                .padding(14.dp),
                    ) {
                        Text(
                            text = "// ${activeTab.filename}",
                            color = NeonCyan,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp,
                        )
                        Text(
                            text = activeTab.code,
                            color = Color(0xFFE2E8F0),
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.5.sp,
                            lineHeight = 16.sp,
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedButton(
                        onClick = {
                            runCatching {
                                val manager = context.getSystemService(ClipboardManager::class.java)
                                manager?.setPrimaryClip(ClipData.newPlainText(activeTab.filename, activeTab.code))
                            }
                            onNotifyCopied("Copied ${activeTab.filename} to clipboard")
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f).testTag("bridge_copy_button"),
                    ) {
                        Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Copy")
                    }
                    Button(
                        onClick = {
                            val share =
                                Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_SUBJECT, activeTab.filename)
                                    putExtra(Intent.EXTRA_TEXT, activeTab.code)
                                }
                            runCatching {
                                context.startActivity(
                                    Intent.createChooser(share, "Share ${activeTab.filename}")
                                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                )
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue),
                        modifier = Modifier.weight(1f).testTag("bridge_share_button"),
                    ) {
                        Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Share", color = Color.White)
                    }
                }
            }
        }
    }
}
