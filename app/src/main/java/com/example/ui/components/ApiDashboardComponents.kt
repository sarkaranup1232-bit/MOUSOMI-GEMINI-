package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.repository.UsageDashboardSummary
import com.example.domain.model.ModelAvailabilityStatus
import com.example.domain.model.ModelManagerState
import com.example.domain.model.ModelRegistryEntry
import com.example.domain.model.PricingTier
import com.example.domain.model.ProviderType
import com.example.domain.model.VerifiedModelCatalog
import com.example.ui.model.PendingPaidImageConfirmation
import com.example.ui.theme.DisplayFontFamily
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.LocalMousomiColors
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonGreen
import com.example.ui.theme.WarmAmber
import java.util.Locale

private enum class ModelFilterTab(val label: String) {
  ALL("All"),
  GEMINI("Gemini"),
  GROQ("Groq"),
  PAID_IMAGE("Paid Image"),
  TTS_VOICE("Voice & TTS"),
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CentralizedModelManagerCard(
  modelManagerState: ModelManagerState,
  onSelectRegistryModel: (ModelRegistryEntry) -> Unit,
  onRefreshGeminiModels: () -> Unit,
  onRefreshGroqModels: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = LocalMousomiColors.current
  var activeTab by remember { mutableStateOf(ModelFilterTab.ALL) }

  val filteredEntries =
    remember(modelManagerState.entries, activeTab) {
      when (activeTab) {
        ModelFilterTab.ALL -> modelManagerState.entries
        ModelFilterTab.GEMINI -> modelManagerState.entries.filter { it.provider == ProviderType.GEMINI }
        ModelFilterTab.GROQ -> modelManagerState.entries.filter { it.provider == ProviderType.GROQ }
        ModelFilterTab.PAID_IMAGE -> modelManagerState.entries.filter { it.pricingTier == PricingTier.PAID }
        ModelFilterTab.TTS_VOICE ->
          modelManagerState.entries.filter { entry ->
            entry.category.contains("TTS", ignoreCase = true) ||
              entry.category.contains("Voice", ignoreCase = true) ||
              entry.category.contains("Transcription", ignoreCase = true)
          }
      }
    }

  Surface(
    shape = RoundedCornerShape(20.dp),
    color = MaterialTheme.colorScheme.surface,
    tonalElevation = 2.dp,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.28f)),
    modifier = modifier.fillMaxWidth().testTag("centralized_model_manager_card"),
  ) {
    Column(
      modifier = Modifier.padding(18.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "Centralized Model Manager",
            fontFamily = DisplayFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 18.sp,
          )
          Text(
            text =
              "Active: ${modelManagerState.activeProvider.name} • ${modelManagerState.selectedTextModelId} (${modelManagerState.entries.size} models)",
            style = MaterialTheme.typography.labelSmall,
            color = NeonCyan,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
          )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
          TextButton(
            onClick = onRefreshGeminiModels,
            modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("refresh_gemini_models_button"),
          ) {
            Icon(Icons.Outlined.Refresh, contentDescription = "Refresh Gemini models", modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text("Gemini", style = MaterialTheme.typography.labelMedium)
          }
          TextButton(
            onClick = onRefreshGroqModels,
            modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("refresh_groq_models_button"),
          ) {
            Icon(Icons.Outlined.Refresh, contentDescription = "Refresh Groq models", modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text("Groq", style = MaterialTheme.typography.labelMedium)
          }
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        ModelFilterTab.entries.forEach { tab ->
          FilterChip(
            selected = activeTab == tab,
            onClick = { activeTab = tab },
            label = { Text(tab.label) },
            colors = FilterChipDefaults.filterChipColors(
              selectedContainerColor = colors.activeChipContainer,
              selectedLabelColor = MaterialTheme.colorScheme.onBackground,
            ),
            modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("model_filter_${tab.name}"),
          )
        }
      }

      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        filteredEntries.take(24).forEach { entry ->
          val isSelected =
            entry.id == modelManagerState.selectedTextModelId ||
              entry.id == modelManagerState.selectedImageModelId ||
              entry.id == modelManagerState.selectedTtsModelId

          val availabilityColor =
            when (entry.availability) {
              ModelAvailabilityStatus.AVAILABLE_IN_PROJECT -> NeonGreen
              ModelAvailabilityStatus.DEPRECATED -> WarmAmber
              ModelAvailabilityStatus.UNLISTED_OR_UNAVAILABLE -> Color(0xFFEF4444)
              ModelAvailabilityStatus.UNVERIFIED -> colors.mutedText
            }
          val tierColor = if (entry.pricingTier == PricingTier.PAID) WarmAmber else NeonCyan

          Surface(
            shape = RoundedCornerShape(14.dp),
            color =
              if (isSelected) ElectricBlue.copy(alpha = 0.14f)
              else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
            border =
              BorderStroke(
                width = if (isSelected) 1.3.dp else 1.dp,
                color =
                  if (isSelected) NeonCyan.copy(alpha = 0.7f)
                  else MaterialTheme.colorScheme.outline.copy(alpha = 0.25f),
              ),
            modifier = Modifier.fillMaxWidth().testTag("model_entry_${entry.id}"),
          ) {
            Column(
              modifier = Modifier.padding(12.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = entry.displayName,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  Text(
                    text = "${entry.provider.name} · ${entry.id} · ${entry.category}",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.mutedText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
                OutlinedButton(
                  onClick = { onSelectRegistryModel(entry) },
                  modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("select_model_${entry.id}"),
                ) {
                  if (isSelected) {
                    Icon(
                      imageVector = Icons.Outlined.CheckCircle,
                      contentDescription = "Selected",
                      tint = NeonGreen,
                      modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text("Selected", color = NeonGreen)
                  } else {
                    Text("Select")
                  }
                }
              }

              FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                RegistryTagPill(text = entry.pricingTier.label, tint = tierColor)
                RegistryTagPill(text = entry.availability.label, tint = availabilityColor)
                if (entry.isDeprecated) {
                  RegistryTagPill(text = "Deprecated", tint = Color(0xFFEF4444))
                }
                if (entry.isPrimaryDefault) {
                  RegistryTagPill(text = "Main Default", tint = NeonGreen)
                }
                entry.modalities.forEach { mod ->
                  RegistryTagPill(text = mod.label, tint = colors.mutedText)
                }
              }

              Text(
                text =
                  "Context: ${formatTokens(entry.maxContextTokens)} · Endpoints: ${entry.compatibleEndpoints.joinToString(", ")}",
                style = MaterialTheme.typography.labelSmall,
                color = colors.mutedText,
              )
              if (!entry.deprecationNotice.isNullOrBlank()) {
                Text(
                  text = entry.deprecationNotice,
                  style = MaterialTheme.typography.labelSmall,
                  color = WarmAmber,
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
fun UsageAndCostMonitorCard(
  usageSummary: UsageDashboardSummary,
  allowAutomaticModelFallback: Boolean,
  paidEndpointsAuthorized: Boolean,
  onAllowAutomaticModelFallbackChange: (Boolean) -> Unit,
  onPaidEndpointsAuthorizedChange: (Boolean) -> Unit,
  onResetUsageStats: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = LocalMousomiColors.current
  Surface(
    shape = RoundedCornerShape(20.dp),
    color = MaterialTheme.colorScheme.surface,
    tonalElevation = 2.dp,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.28f)),
    modifier = modifier.fillMaxWidth().testTag("usage_cost_monitor_card"),
  ) {
    Column(
      modifier = Modifier.padding(18.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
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
          Icon(Icons.Outlined.Analytics, contentDescription = null, tint = NeonCyan)
          Column {
            Text(
              text = "Usage, Quota & Cost Controls",
              fontFamily = DisplayFontFamily,
              fontWeight = FontWeight.SemiBold,
              fontSize = 18.sp,
            )
            Text(
              text = "Local Room telemetry & live HTTP rate-limit headers",
              style = MaterialTheme.typography.labelSmall,
              color = colors.mutedText,
            )
          }
        }
        TextButton(
          onClick = onResetUsageStats,
          modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("reset_usage_button"),
        ) {
          Icon(Icons.Outlined.DeleteSweep, contentDescription = "Reset usage stats", modifier = Modifier.size(16.dp))
          Spacer(Modifier.width(4.dp))
          Text("Reset")
        }
      }

      if (!usageSummary.quotaApproachingWarning.isNullOrBlank()) {
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = WarmAmber.copy(alpha = 0.16f),
          border = BorderStroke(1.dp, WarmAmber.copy(alpha = 0.55f)),
          modifier = Modifier.fillMaxWidth().testTag("quota_warning_banner"),
        ) {
          Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(Icons.Outlined.WarningAmber, contentDescription = null, tint = WarmAmber, modifier = Modifier.size(18.dp))
            Text(
              text = usageSummary.quotaApproachingWarning,
              style = MaterialTheme.typography.bodySmall,
              color = WarmAmber,
            )
          }
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        MetricBox(
          label = "Requests",
          value = usageSummary.totalRequests.toString(),
          modifier = Modifier.weight(1f),
        )
        MetricBox(
          label = "Tokens",
          value = formatCompactNumber(usageSummary.totalTokens),
          modifier = Modifier.weight(1f),
        )
        MetricBox(
          label = "Images",
          value = usageSummary.totalImagesGenerated.toString(),
          modifier = Modifier.weight(1f),
        )
        MetricBox(
          label = "Est. Cost",
          value = String.format(Locale.US, "$%.3f", usageSummary.estimatedTotalCostUsd),
          modifier = Modifier.weight(1f),
        )
      }

      Text(
        text =
          "Prompt tokens: ${usageSummary.totalPromptTokens} · Completion: ${usageSummary.totalCompletionTokens} · Audio/TTS calls: ${usageSummary.totalAudioCalls} · Errors: ${usageSummary.totalErrors}",
        style = MaterialTheme.typography.labelSmall,
        color = colors.mutedText,
      )

      if (usageSummary.providerRateLimits.isEmpty()) {
        Text(
          text = "Rate limits: No x-ratelimit headers received yet. Run a live request or connection test to inspect provider headers.",
          style = MaterialTheme.typography.labelSmall,
          color = colors.mutedText,
        )
      } else {
        usageSummary.providerRateLimits.values.forEach { snap ->
          val line = snap.toDisplaySummary() ?: "HTTP ${snap.lastHttpStatus ?: 200}"
          Text(
            text = "${snap.provider.name} rate limit: $line",
            style = MaterialTheme.typography.labelSmall,
            color = NeonCyan,
          )
        }
      }

      HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
          Text("Pre-authorize paid image models", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
          Text(
            text = "When OFF, MOUSOMI AI always asks confirmation before calling paid Gemini image endpoints.",
            style = MaterialTheme.typography.labelSmall,
            color = colors.mutedText,
          )
        }
        Switch(
          checked = paidEndpointsAuthorized,
          onCheckedChange = onPaidEndpointsAuthorizedChange,
          modifier = Modifier.testTag("paid_endpoints_authorized_switch"),
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
          Text("Opt-in same-provider fallback", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
          Text(
            text = "Default OFF: shows exact error and lets you pick another model without silent switching.",
            style = MaterialTheme.typography.labelSmall,
            color = colors.mutedText,
          )
        }
        Switch(
          checked = allowAutomaticModelFallback,
          onCheckedChange = onAllowAutomaticModelFallbackChange,
          modifier = Modifier.testTag("auto_fallback_switch"),
        )
      }
    }
  }
}

@Composable
fun PaidImageConfirmationDialog(
  pending: PendingPaidImageConfirmation,
  onConfirm: () -> Unit,
  onCancel: () -> Unit,
) {
  val isDeprecated = VerifiedModelCatalog.isDeprecatedModel(pending.modelId)
  AlertDialog(
    onDismissRequest = onCancel,
    icon = {
      Icon(
        imageVector = Icons.Outlined.Payments,
        contentDescription = "Paid model confirmation",
        tint = WarmAmber,
      )
    },
    title = {
      Text(
        text = "Confirm Paid Image Model",
        fontFamily = DisplayFontFamily,
        fontWeight = FontWeight.SemiBold,
      )
    },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
          text = "Selected model: ${pending.modelId}",
          style = MaterialTheme.typography.bodyMedium,
          fontWeight = FontWeight.SemiBold,
        )
        Text(
          text = "Quality preset: ${pending.qualityPreset.label} (${pending.estimatedCostLabel})",
          style = MaterialTheme.typography.bodySmall,
          color = WarmAmber,
        )
        Text(
          text = "Gemini image generation models use paid-tier billing according to Google Gemini API pricing. Proceeding will send a billed request to your configured API key.",
          style = MaterialTheme.typography.bodySmall,
        )
        if (isDeprecated) {
          Text(
            text = "Notice: ${pending.modelId} is marked DEPRECATED. Consider switching to gemini-nano-banana-2.1 or gemini-3.1-flash-lite-image in Model Manager.",
            style = MaterialTheme.typography.labelSmall,
            color = Color(0xFFEF4444),
          )
        }
      }
    },
    confirmButton = {
      Button(
        onClick = onConfirm,
        colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue),
        modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("paid_image_confirm_button"),
      ) {
        Text("Confirm & Generate", color = Color.White)
      }
    },
    dismissButton = {
      TextButton(
        onClick = onCancel,
        modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("paid_image_cancel_button"),
      ) {
        Text("Cancel")
      }
    },
    modifier = Modifier.testTag("paid_image_confirm_dialog"),
  )
}

@Composable
private fun RegistryTagPill(text: String, tint: Color) {
  Surface(
    shape = CircleShape,
    color = tint.copy(alpha = 0.14f),
    border = BorderStroke(0.8.dp, tint.copy(alpha = 0.42f)),
  ) {
    Text(
      text = text,
      color = tint,
      style = MaterialTheme.typography.labelSmall,
      modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
  }
}

@Composable
private fun MetricBox(
  label: String,
  value: String,
  modifier: Modifier = Modifier,
) {
  Surface(
    shape = RoundedCornerShape(12.dp),
    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
    modifier = modifier,
  ) {
    Column(
      modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Text(
        text = value,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Bold,
        maxLines = 1,
      )
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = LocalMousomiColors.current.mutedText,
        maxLines = 1,
      )
    }
  }
}

private fun formatTokens(tokens: Int): String =
  when {
    tokens >= 1_000_000 -> "${tokens / 1_000_000}M"
    tokens >= 1_000 -> "${tokens / 1_000}K"
    else -> tokens.toString()
  }

private fun formatCompactNumber(value: Int): String =
  when {
    value >= 1_000_000 -> String.format(Locale.US, "%.1fM", value / 1_000_000.0)
    value >= 10_000 -> String.format(Locale.US, "%.1fK", value / 1_000.0)
    else -> value.toString()
  }
