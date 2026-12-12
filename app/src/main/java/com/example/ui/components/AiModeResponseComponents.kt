package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.HelpOutline
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.model.SearchResultItem
import com.example.ui.theme.GoogleAiModeCardDark
import com.example.ui.theme.GoogleAiModeSurfaceDark
import com.example.ui.theme.GoogleBlue
import com.example.ui.theme.LocalMousomiColors
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.WarmAmber

@Immutable
data class AiModeStructuredContent(
  val quickSummary: String?,
  val bodyMarkdown: String,
  val isClarification: Boolean = false,
)

private val SUMMARY_HEADING_REGEX =
  Regex(
    pattern = "^#{1,3}\\s*(?:Quick\\s+Summary|Key\\s+Takeaway(?:s)?|Summary|TL;DR|Overview)\\s*:?\\s*$",
    option = RegexOption.IGNORE_CASE,
  )

private val INLINE_SUMMARY_PREFIX_REGEX =
  Regex(
    pattern = "^(?:>\\s*)?(?:\\*\\*)?(?:Quick\\s+Summary|Key\\s+Takeaway|TL;DR)\\s*:(?:\\*\\*)?\\s*(.+)$",
    option = RegexOption.IGNORE_CASE,
  )

/**
 * Extracts a concise "Quick Summary / Key Takeaway" block from structured responses so the UI
 * presents a scannable Google Search AI Mode card at the top without duplicating body text.
 */
fun extractAiModeStructuredContent(markdown: String): AiModeStructuredContent {
  val trimmed = markdown.trim()
  if (trimmed.isBlank()) {
    return AiModeStructuredContent(quickSummary = null, bodyMarkdown = "")
  }

  val lines = trimmed.lines()
  val isClarification = detectClarificationResponse(trimmed)

  // Case 1: Explicit heading at the top (e.g. "### Quick Summary" or "## Key Takeaway")
  val firstNonBlankIdx = lines.indexOfFirst { it.isNotBlank() }
  if (firstNonBlankIdx >= 0) {
    val firstLine = lines[firstNonBlankIdx].trim()
    if (SUMMARY_HEADING_REGEX.matches(firstLine)) {
      val summaryLines = mutableListOf<String>()
      var splitIdx = firstNonBlankIdx + 1
      while (splitIdx < lines.size) {
        val line = lines[splitIdx]
        val lineTrim = line.trim()
        if (lineTrim.startsWith("#") || lineTrim.startsWith("|") || lineTrim.startsWith("```")) {
          break
        }
        if (lineTrim.isBlank() && summaryLines.isNotEmpty()) {
          splitIdx++
          break
        }
        if (lineTrim.isNotBlank()) {
          summaryLines += lineTrim
        }
        splitIdx++
      }
      val summary = summaryLines.joinToString("\n").trim()
      val rest = lines.drop(splitIdx).joinToString("\n").trim()
      if (summary.isNotBlank() && rest.isNotBlank()) {
        return AiModeStructuredContent(
          quickSummary = summary,
          bodyMarkdown = rest,
          isClarification = isClarification,
        )
      }
    }

    // Case 2: Inline summary prefix ("**Key Takeaway:** ..." or "> **Quick Summary:** ...")
    val inlineMatch = INLINE_SUMMARY_PREFIX_REGEX.matchEntire(firstLine)
    if (inlineMatch != null) {
      val summary = inlineMatch.groupValues[1].trim()
      val rest = lines.drop(firstNonBlankIdx + 1).joinToString("\n").trim()
      if (summary.isNotBlank() && rest.isNotBlank()) {
        return AiModeStructuredContent(
          quickSummary = summary,
          bodyMarkdown = rest,
          isClarification = isClarification,
        )
      }
    }
  }

  // Case 3: Complex multi-section response with headings or comparison tables -> promote opening paragraph
  val hasStructuredSections =
    lines.any { it.trim().startsWith("## ") || it.trim().startsWith("### ") || it.trim().startsWith("|") }
  if (hasStructuredSections && trimmed.length >= 220) {
    val firstSectionIdx =
      lines.indexOfFirst { line ->
        val t = line.trim()
        t.startsWith("## ") || t.startsWith("### ") || t.startsWith("|") || t.startsWith("```")
      }
    if (firstSectionIdx > 0) {
      val leadText = lines.take(firstSectionIdx).joinToString("\n").trim()
      val restText = lines.drop(firstSectionIdx).joinToString("\n").trim()
      if (leadText.length in 35..380 && restText.isNotBlank() && !leadText.startsWith("#")) {
        return AiModeStructuredContent(
          quickSummary = leadText,
          bodyMarkdown = restText,
          isClarification = isClarification,
        )
      }
    }
  }

  return AiModeStructuredContent(
    quickSummary = null,
    bodyMarkdown = trimmed,
    isClarification = isClarification,
  )
}

internal fun detectClarificationResponse(text: String): Boolean {
  val trimmed = text.trim()
  if (trimmed.isBlank() || trimmed.length > 750) return false
  val lower = trimmed.lowercase()
  val hasQuestion = trimmed.contains('?')
  if (!hasQuestion) return false
  return lower.contains("clarif") ||
    lower.contains("which option") ||
    lower.contains("could you share") ||
    lower.contains("before i ") ||
    lower.contains("quick question") ||
    lower.contains("let me know which") ||
    lower.contains("what would you prefer") ||
    (trimmed.lines().count { it.trim().startsWith("- ") || it.trim().matches(Regex("^\\d+\\.\\s+.*")) } in 2..4 &&
      trimmed.length < 520)
}

/**
 * Extracts valid clickable follow-up options when the assistant asks a clarifying question,
 * or returns empty if none were detected.
 */
internal fun extractClarificationQuickOptions(text: String): List<String> {
  if (!detectClarificationResponse(text)) return emptyList()
  return text
    .lines()
    .mapNotNull { raw ->
      val line = raw.trim()
      val cleaned =
        when {
          line.startsWith("- ") -> line.removePrefix("- ").trim()
          line.startsWith("* ") -> line.removePrefix("* ").trim()
          line.matches(Regex("^\\d+\\.\\s+.*")) -> line.replaceFirst(Regex("^\\d+\\.\\s+"), "").trim()
          else -> null
        }
      cleaned
        ?.replace("**", "")
        ?.substringBefore(" — ")
        ?.substringBefore(" - ")
        ?.trim()
        ?.takeIf { it.length in 3..46 }
    }
    .distinct()
    .take(4)
}

/**
 * Google Search "AI Mode"-inspired structured response layout combining:
 * - Live website favicon / source strip at the top when web search or research results exist
 * - Concise "Key Takeaway" summary block for complex/research answers
 * - Scannable sections, bullets, step-by-step guides, code cards, and comparison tables
 */
@Composable
fun AiModeResponseCard(
  markdown: String,
  textColor: Color,
  sources: List<SearchResultItem> = emptyList(),
  searchAttempted: Boolean = false,
  onCitationClick: (List<SearchResultItem>) -> Unit = {},
  onOpenSourcesSheet: (List<SearchResultItem>) -> Unit = {},
  modifier: Modifier = Modifier,
) {
  val structured = remember(markdown) { extractAiModeStructuredContent(markdown) }
  val colors = LocalMousomiColors.current

  Column(
    modifier = modifier.fillMaxWidth().testTag("ai_mode_response_card"),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    if (sources.isNotEmpty() || searchAttempted) {
      SourceFaviconStrip(
        sources = sources,
        searchAttempted = searchAttempted,
        onOpenSourcesSheet = onOpenSourcesSheet,
      )
    }

    if (structured.isClarification) {
      Surface(
        shape = CircleShape,
        color = GoogleBlue.copy(alpha = if (colors.isDark) 0.22f else 0.12f),
        border = BorderStroke(1.dp, GoogleBlue.copy(alpha = 0.45f)),
        modifier = Modifier.testTag("ai_mode_clarification_badge"),
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
          Icon(
            imageVector = Icons.Outlined.HelpOutline,
            contentDescription = null,
            tint = if (colors.isDark) NeonCyan else GoogleBlue,
            modifier = Modifier.size(14.dp),
          )
          Text(
            text = "Quick Clarification",
            color = if (colors.isDark) NeonCyan else GoogleBlue,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
          )
        }
      }
    }

    structured.quickSummary?.let { summary ->
      Surface(
        shape = RoundedCornerShape(14.dp),
        color =
          if (colors.isDark) GoogleBlue.copy(alpha = 0.14f)
          else Color(0xFFEEF4FF),
        border =
          BorderStroke(
            width = 1.dp,
            color =
              if (colors.isDark) NeonCyan.copy(alpha = 0.36f)
              else GoogleBlue.copy(alpha = 0.28f),
          ),
        modifier = Modifier.fillMaxWidth().testTag("ai_mode_quick_summary_card"),
      ) {
        Column(
          modifier = Modifier.padding(12.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Icon(
              imageVector = Icons.Outlined.AutoAwesome,
              contentDescription = null,
              tint = if (colors.isDark) NeonCyan else GoogleBlue,
              modifier = Modifier.size(15.dp),
            )
            Text(
              text = "Key Takeaway",
              color = if (colors.isDark) NeonCyan else GoogleBlue,
              style = MaterialTheme.typography.labelMedium,
              fontWeight = FontWeight.SemiBold,
            )
          }
          val styledSummary = remember(summary, textColor) { renderInlineMarkdown(summary, textColor) }
          Text(
            text = styledSummary,
            color = textColor,
            style = MaterialTheme.typography.bodyMedium,
          )
        }
      }
    }

    if (structured.bodyMarkdown.isNotBlank()) {
      MarkdownMessageContent(
        markdown = structured.bodyMarkdown,
        textColor = textColor,
        sources = sources,
        onCitationClick = onCitationClick,
      )
    }
  }
}

/**
 * Clean, responsive side-by-side comparison table for specs, pros/cons, prices, or workflows.
 */
@Composable
fun ComparisonTableBlock(
  headers: List<String>,
  rows: List<List<String>>,
  textColor: Color,
  modifier: Modifier = Modifier,
  title: String? = null,
) {
  val colors = LocalMousomiColors.current
  val surfaceBg = if (colors.isDark) GoogleAiModeSurfaceDark else MaterialTheme.colorScheme.surface
  val headerBg = if (colors.isDark) GoogleAiModeCardDark else Color(0xFFE8F0FE)
  val borderCol =
    if (colors.isDark) Color.White.copy(alpha = 0.12f)
    else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
  val colCount = maxOf(headers.size, rows.maxOfOrNull { it.size } ?: 0).coerceAtLeast(1)

  Surface(
    shape = RoundedCornerShape(14.dp),
    color = surfaceBg,
    border = BorderStroke(1.dp, borderCol),
    modifier = modifier.fillMaxWidth().testTag("markdown_comparison_table"),
  ) {
    Column(modifier = Modifier.fillMaxWidth()) {
      if (!title.isNullOrBlank()) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Icon(
            imageVector = Icons.Outlined.TableChart,
            contentDescription = null,
            tint = if (colors.isDark) NeonCyan else GoogleBlue,
            modifier = Modifier.size(15.dp),
          )
          Text(
            text = title,
            color = textColor,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
          )
        }
        HorizontalDivider(color = borderCol)
      }

      Column(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
        Row(
          modifier =
            Modifier
              .width(IntrinsicSize.Max)
              .background(headerBg)
              .padding(vertical = 9.dp, horizontal = 6.dp),
        ) {
          for (c in 0 until colCount) {
            val cellText = headers.getOrElse(c) { "" }
            Text(
              text = remember(cellText, textColor) { renderInlineMarkdown(cellText, textColor) },
              color = textColor,
              style = MaterialTheme.typography.labelMedium,
              fontWeight = FontWeight.SemiBold,
              modifier = Modifier.widthIn(min = 100.dp, max = 220.dp).padding(horizontal = 8.dp),
            )
          }
        }
        HorizontalDivider(color = borderCol)
        rows.forEachIndexed { rIdx, row ->
          val rowBg =
            if (rIdx % 2 == 1) {
              if (colors.isDark) Color.White.copy(alpha = 0.03f) else Color.Black.copy(alpha = 0.025f)
            } else {
              Color.Transparent
            }
          Row(
            modifier =
              Modifier
                .width(IntrinsicSize.Max)
                .background(rowBg)
                .padding(vertical = 8.dp, horizontal = 6.dp),
          ) {
            for (c in 0 until colCount) {
              val cellText = row.getOrElse(c) { "" }
              Text(
                text = remember(cellText, textColor) { renderInlineMarkdown(cellText, textColor) },
                color = textColor.copy(alpha = 0.92f),
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.widthIn(min = 100.dp, max = 220.dp).padding(horizontal = 8.dp),
              )
            }
          }
          if (rIdx < rows.lastIndex) {
            HorizontalDivider(color = borderCol.copy(alpha = 0.6f))
          }
        }
      }
    }
  }
}

/**
 * Displays verified website favicons (`https://www.google.com/s2/favicons?domain=<domain>&sz=64`),
 * domain labels, and clickable source links in a horizontal strip, strictly grounded in real tool outputs.
 */
@Composable
fun SourceFaviconStrip(
  sources: List<SearchResultItem>,
  searchAttempted: Boolean = false,
  onOpenSourcesSheet: (List<SearchResultItem>) -> Unit = {},
  modifier: Modifier = Modifier,
) {
  val colors = LocalMousomiColors.current
  val uriHandler = LocalUriHandler.current

  val verifiedSources =
    remember(sources) {
      sources.filter { item ->
        val url = item.url.trim()
        val domain = normalizeSiteDomain(item.sourceDomain.ifBlank { url })
        (url.startsWith("https://", ignoreCase = true) || url.startsWith("http://", ignoreCase = true)) &&
          domain.contains('.')
      }
    }

  if (verifiedSources.isEmpty()) {
    if (searchAttempted) {
      Surface(
        shape = RoundedCornerShape(12.dp),
        color = colors.activeChipContainer.copy(alpha = 0.55f),
        border = BorderStroke(1.dp, WarmAmber.copy(alpha = 0.38f)),
        modifier = modifier.fillMaxWidth().testTag("source_favicon_strip_empty"),
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(7.dp),
        ) {
          Icon(
            imageVector = Icons.Outlined.Public,
            contentDescription = null,
            tint = WarmAmber,
            modifier = Modifier.size(14.dp),
          )
          Text(
            text = "Live web sources unavailable for this response.",
            color = colors.mutedText,
            style = MaterialTheme.typography.labelSmall,
          )
        }
      }
    }
    return
  }

  Column(
    modifier = modifier.fillMaxWidth().testTag("source_favicon_strip"),
    verticalArrangement = Arrangement.spacedBy(6.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(7.dp),
    ) {
      Surface(
        onClick = { onOpenSourcesSheet(verifiedSources) },
        shape = CircleShape,
        color = if (colors.isDark) GoogleAiModeCardDark else Color(0xFFE8F0FE),
        border = BorderStroke(1.dp, NeonCyan.copy(alpha = 0.35f)),
        modifier = Modifier.testTag("open_sources_drawer_button"),
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
          Icon(
            imageVector = Icons.Outlined.Public,
            contentDescription = "Open sources drawer",
            tint = if (colors.isDark) NeonCyan else GoogleBlue,
            modifier = Modifier.size(14.dp),
          )
          Text(
            text = "Sources (${verifiedSources.size})",
            color = MaterialTheme.colorScheme.onBackground,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
          )
        }
      }

      verifiedSources.take(8).forEachIndexed { idx, src ->
        val domain = normalizeSiteDomain(src.sourceDomain.ifBlank { src.url })
        val faviconUrl =
          src.faviconUrl?.takeIf { it.startsWith("https://", ignoreCase = true) }
            ?: "https://www.google.com/s2/favicons?domain=$domain&sz=64"
        val isMapLink =
          src.url.contains("maps.google", ignoreCase = true) ||
            src.url.contains("google.com/maps", ignoreCase = true)
        Surface(
          onClick = { runCatching { uriHandler.openUri(src.url) } },
          shape = CircleShape,
          color =
            if (colors.isDark) GoogleAiModeCardDark.copy(alpha = 0.88f)
            else colors.activeChipContainer.copy(alpha = 0.65f),
          border =
            BorderStroke(
              1.dp,
              if (src.usedInAnswer) NeonCyan.copy(alpha = 0.42f)
              else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
            ),
          modifier = Modifier.testTag("source_favicon_pill_$idx"),
        ) {
          Row(
            modifier = Modifier.padding(start = 6.dp, end = 9.dp, top = 5.dp, bottom = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            SourceLogoSticker(
              domainOrUrl = domain.ifBlank { src.url },
              faviconUrl = faviconUrl,
              publisher = src.publisher.ifBlank { domain },
              size = 18.dp,
              isMapLink = isMapLink,
            )
            Text(
              text = domain.ifBlank { src.publisher },
              color = MaterialTheme.colorScheme.onBackground,
              style = MaterialTheme.typography.labelSmall,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.widthIn(max = 132.dp),
            )
            Icon(
              imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
              contentDescription = "Open ${domain.ifBlank { "source" }}",
              tint = colors.mutedText,
              modifier = Modifier.size(11.dp),
            )
          }
        }
      }
    }
  }
}

/**
 * Interactive 3-to-4 chip follow-up bar rendered at the bottom of assistant responses.
 * Tapping any chip immediately sends a contextual follow-up prompt.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FollowUpChipsRow(
  suggestions: List<String>,
  onSuggestionClick: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val visibleSuggestions = remember(suggestions) { suggestions.filter { it.isNotBlank() }.take(4) }
  if (visibleSuggestions.isEmpty()) return

  val colors = LocalMousomiColors.current
  val onBg = MaterialTheme.colorScheme.onBackground

  FlowRow(
    modifier = modifier.fillMaxWidth().testTag("follow_up_chips_row"),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    visibleSuggestions.forEachIndexed { idx, suggestion ->
      Surface(
        onClick = { onSuggestionClick(suggestion) },
        shape = CircleShape,
        color =
          if (colors.isDark) GoogleAiModeCardDark.copy(alpha = 0.92f)
          else colors.activeChipContainer.copy(alpha = 0.78f),
        border =
          BorderStroke(
            width = 1.dp,
            color =
              if (colors.isDark) NeonCyan.copy(alpha = 0.34f)
              else GoogleBlue.copy(alpha = 0.30f),
          ),
        modifier = Modifier.minimumInteractiveComponentSize().testTag("follow_up_chip_$idx"),
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Text(
            text = suggestion,
            color = onBg,
            style = MaterialTheme.typography.labelMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.widthIn(max = 240.dp),
          )
          Icon(
            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
            contentDescription = null,
            tint = if (colors.isDark) NeonCyan else GoogleBlue,
            modifier = Modifier.size(14.dp),
          )
        }
      }
    }
  }
}
