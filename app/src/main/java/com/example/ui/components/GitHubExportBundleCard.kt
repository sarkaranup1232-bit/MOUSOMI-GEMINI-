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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.FolderZip
import androidx.compose.material.icons.outlined.RocketLaunch
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.export.GitHubExportHelper
import com.example.ui.theme.DisplayFontFamily
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.LocalMousomiColors
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonGreen
import com.example.ui.theme.WarmAmber

@Composable
fun GitHubExportBundleCard(
  onNotifyCopied: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val uriHandler = LocalUriHandler.current
  val colors = LocalMousomiColors.current
  val (firebaseEmbedded, webClientPresent) =
    remember(context) { GitHubExportHelper.detectFirebaseEmbeddedInApp(context) }

  var repoUrl by remember { mutableStateOf("") }
  var branchName by remember { mutableStateOf("main") }

  val validation = remember(repoUrl) { GitHubExportHelper.validateGitHubRepoUrl(repoUrl) }
  val report =
    remember(repoUrl, branchName, firebaseEmbedded, webClientPresent) {
      GitHubExportHelper.buildExportReport(
        repoUrl = repoUrl,
        branchName = branchName,
        firebaseConfigEmbedded = firebaseEmbedded,
        defaultWebClientIdPresent = webClientPresent,
      )
    }

  Surface(
    shape = RoundedCornerShape(20.dp),
    color = MaterialTheme.colorScheme.surface,
    tonalElevation = 2.dp,
    border = BorderStroke(1.dp, NeonCyan.copy(alpha = 0.3f)),
    modifier = modifier.fillMaxWidth().testTag("github_export_bundle_card"),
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
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
          modifier = Modifier.weight(1f),
        ) {
          Icon(
            imageVector = Icons.Outlined.FolderZip,
            contentDescription = "GitHub Export Bundle",
            tint = NeonCyan,
            modifier = Modifier.size(22.dp),
          )
          Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
              text = "GitHub Export & APK Push Helper",
              fontFamily = DisplayFontFamily,
              fontWeight = FontWeight.SemiBold,
              fontSize = 18.sp,
            )
            Text(
              text = "Bundle all project files + google-services.json cleanly for your custom GitHub repo while keeping local .env secrets private.",
              style = MaterialTheme.typography.bodySmall,
              color = colors.mutedText,
            )
          }
        }
        Spacer(modifier = Modifier.width(8.dp))
        Surface(
          shape = RoundedCornerShape(50),
          color = if (firebaseEmbedded) NeonGreen.copy(alpha = 0.16f) else WarmAmber.copy(alpha = 0.16f),
          border =
            BorderStroke(
              1.dp,
              if (firebaseEmbedded) NeonGreen.copy(alpha = 0.55f) else WarmAmber.copy(alpha = 0.55f),
            ),
        ) {
          Text(
            text = if (firebaseEmbedded) "FIREBASE OK" else "CHECK JSON",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = if (firebaseEmbedded) NeonGreen else WarmAmber,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
          )
        }
      }

      // Bundled vs Excluded checklist summary
      Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(
          modifier = Modifier.padding(12.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(Icons.Rounded.Check, contentDescription = null, tint = NeonGreen, modifier = Modifier.size(16.dp))
            Text(
              text = "Included automatically: app/google-services.json, debug.keystore.base64, GitHub Actions APK workflow & scripts/export_github_bundle.sh",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurface,
            )
          }
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(Icons.Outlined.Shield, contentDescription = null, tint = NeonCyan, modifier = Modifier.size(16.dp))
            Text(
              text = "Excluded for safety: .env, local.properties, raw *.keystore files & build/ caches.",
              style = MaterialTheme.typography.labelSmall,
              color = colors.mutedText,
            )
          }
        }
      }

      OutlinedTextField(
        value = repoUrl,
        onValueChange = { repoUrl = it },
        label = { Text("Custom GitHub Repository URL") },
        placeholder = { Text("https://github.com/username/mousomi-ai.git") },
        singleLine = true,
        isError = repoUrl.isNotBlank() && !validation.isValid,
        supportingText = {
          if (repoUrl.isNotBlank() && !validation.isValid) {
            Text(validation.errorMessage ?: "Invalid GitHub URL")
          } else {
            Text("Supports HTTPS (https://github.com/owner/repo.git) or SSH (git@github.com:owner/repo.git)")
          }
        },
        leadingIcon = { Icon(Icons.Outlined.CloudUpload, contentDescription = null) },
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth().testTag("settings_github_repo_url_input"),
      )

      OutlinedTextField(
        value = branchName,
        onValueChange = { branchName = it },
        label = { Text("Target Branch") },
        placeholder = { Text("main") },
        singleLine = true,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth().testTag("settings_github_branch_input"),
      )

      Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color(0xFF0E121B),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(
          modifier =
            Modifier
              .horizontalScroll(rememberScrollState())
              .padding(12.dp),
        ) {
          Text(
            text = report.manualGitCommands,
            fontFamily = FontFamily.Monospace,
            fontSize = 11.sp,
            lineHeight = 16.sp,
            color = Color(0xFFD6E4FF),
            modifier = Modifier.testTag("settings_github_export_command_preview"),
          )
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Button(
          onClick = {
            val clipboard = context.getSystemService(ClipboardManager::class.java)
            clipboard?.setPrimaryClip(
              ClipData.newPlainText("Mousomi One-Click Push", report.oneClickPushCommand),
            )
            onNotifyCopied("One-click push command copied to clipboard")
          },
          shape = RoundedCornerShape(14.dp),
          colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue),
          modifier = Modifier.weight(1f).height(48.dp).testTag("settings_copy_one_click_push_button"),
        ) {
          Icon(Icons.Outlined.RocketLaunch, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text("1-Click Push", color = Color.White, fontWeight = FontWeight.SemiBold, maxLines = 1)
        }

        OutlinedButton(
          onClick = {
            val clipboard = context.getSystemService(ClipboardManager::class.java)
            clipboard?.setPrimaryClip(
              ClipData.newPlainText("Mousomi GitHub Export Script", report.manualGitCommands),
            )
            onNotifyCopied("GitHub export & push script copied to clipboard")
          },
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.weight(1f).height(48.dp).testTag("settings_copy_github_export_button"),
        ) {
          Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text("Copy Script", maxLines = 1)
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        OutlinedButton(
          onClick = {
            val shareIntent =
              Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, "Mousomi AI — One-Click GitHub Push & APK Guide")
                putExtra(Intent.EXTRA_TEXT, report.shareableGuideText)
              }
            runCatching {
              context.startActivity(Intent.createChooser(shareIntent, "Share GitHub Export Guide"))
            }
          },
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.weight(1f).height(48.dp).testTag("settings_share_github_export_button"),
        ) {
          Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text("Share Guide", maxLines = 1)
        }

        if (report.actionsUrl.isNotBlank()) {
          OutlinedButton(
            onClick = {
              runCatching { uriHandler.openUri(report.actionsUrl) }
            },
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.weight(1f).height(48.dp).testTag("settings_open_github_actions_button"),
          ) {
            Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, tint = NeonCyan, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Actions APK", color = NeonCyan, maxLines = 1)
          }
        }
      }
    }
  }
}
