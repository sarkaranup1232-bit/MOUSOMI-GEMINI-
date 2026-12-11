package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.domain.model.SearchResultItem
import com.example.ui.theme.GoogleAiModeCardDark
import com.example.ui.theme.GoogleAiModeSurfaceDark
import com.example.ui.theme.GoogleBlue
import com.example.ui.theme.LocalMousomiColors

private sealed interface MarkdownSegment {
  data class Prose(val text: String) : MarkdownSegment

  data class CodeBlock(val language: String, val code: String) : MarkdownSegment

  data class Table(val headers: List<String>, val rows: List<List<String>>) : MarkdownSegment
}

private data class ProseBlockWithCitations(
  val text: String,
  val citedSources: List<SearchResultItem>,
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MarkdownMessageContent(
  markdown: String,
  textColor: Color,
  modifier: Modifier = Modifier,
  textStyle: androidx.compose.ui.text.TextStyle = MaterialTheme.typography.bodyLarge,
  sources: List<SearchResultItem> = emptyList(),
  onCitationClick: (List<SearchResultItem>) -> Unit = {},
) {
  val segments = remember(markdown) { splitMarkdownSegments(markdown) }
  var chipCounter = 0

  Column(
    modifier = modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    val proseIndices = segments.indices.filter { segments[it] is MarkdownSegment.Prose }
    val lastProseSegmentIdx = proseIndices.lastOrNull()
    val hasExplicitCitations = remember(markdown, sources) {
      sources.isNotEmpty() && segments.filterIsInstance<MarkdownSegment.Prose>().any { seg ->
        extractProseCitationBlocks(seg.text, sources).any { it.citedSources.isNotEmpty() }
      }
    }

    segments.forEachIndexed { segIdx, segment ->
      when (segment) {
        is MarkdownSegment.Prose -> {
          val blocks = remember(segment.text, sources) { extractProseCitationBlocks(segment.text, sources) }
          blocks.forEachIndexed { blockIdx, block ->
            val fallbackSources =
              if (!hasExplicitCitations &&
                sources.isNotEmpty() &&
                segIdx == lastProseSegmentIdx &&
                blockIdx == blocks.lastIndex
              ) {
                sources.filter { it.usedInAnswer }.ifEmpty { sources.take(3) }
              } else {
                emptyList()
              }
            val effectiveSources = block.citedSources.ifEmpty { fallbackSources }
            val styled = remember(block.text, textColor) { renderInlineMarkdown(block.text, textColor) }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
              Text(
                text = styled,
                color = textColor,
                style = textStyle,
              )
              if (effectiveSources.isNotEmpty()) {
                val chipIndex = chipCounter++
                FlowRow(
                  horizontalArrangement = Arrangement.spacedBy(6.dp),
                  verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                  InlineCitationBadge(
                    matchedSources = effectiveSources,
                    chipIndex = chipIndex,
                    onClick = { onCitationClick(effectiveSources) },
                  )
                }
              }
            }
          }
        }
        is MarkdownSegment.Table -> {
          MarkdownComparisonTable(
            headers = segment.headers,
            rows = segment.rows,
            textColor = textColor,
          )
        }
        is MarkdownSegment.CodeBlock -> {
          SyntaxHighlightedCodeCard(
            language = segment.language,
            code = segment.code,
          )
        }
      }
    }
  }
}

@Composable
private fun InlineCitationBadge(
  matchedSources: List<SearchResultItem>,
  chipIndex: Int,
  onClick: () -> Unit,
) {
  val colors = LocalMousomiColors.current
  val primary = matchedSources.firstOrNull() ?: return
  val domainRoot =
    primary.sourceDomain
      .removePrefix("www.")
      .substringBefore('.')
      .replaceFirstChar { it.uppercaseChar() }
  val rawLabel =
    primary.publisher
      .takeIf { it.isNotBlank() && !it.equals("Google Search", ignoreCase = true) }
      ?: domainRoot.ifBlank { "Source" }
  val siteLabel = if (rawLabel.length > 18) "${rawLabel.take(16)}…" else rawLabel
  val suffix = if (matchedSources.size > 1) " +${matchedSources.size - 1}" else ""
  val faviconUrl =
    primary.faviconUrl?.takeIf { it.startsWith("https://", ignoreCase = true) }
      ?: primary.sourceDomain.takeIf { it.isNotBlank() }?.let {
        "https://www.google.com/s2/favicons?domain=$it&sz=64"
      }
  val initialChar = siteLabel.firstOrNull()?.uppercaseChar()?.toString() ?: "S"

  Surface(
    onClick = onClick,
    shape = CircleShape,
    color = if (colors.isDark) GoogleAiModeCardDark else Color(0xFFE8F0FE),
    border =
      BorderStroke(
        width = 1.dp,
        color = if (colors.isDark) Color.White.copy(alpha = 0.14f) else GoogleBlue.copy(alpha = 0.25f),
      ),
    modifier = Modifier.testTag("inline_citation_chip_$chipIndex"),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
      Box(
        contentAlignment = Alignment.Center,
        modifier =
          Modifier
            .size(15.dp)
            .clip(CircleShape)
            .background(GoogleBlue.copy(alpha = 0.2f)),
      ) {
        Text(
          text = initialChar,
          color = if (colors.isDark) Color.White else GoogleBlue,
          fontSize = 8.5.sp,
          fontWeight = FontWeight.Bold,
        )
        if (!faviconUrl.isNullOrBlank()) {
          AsyncImage(
            model = faviconUrl,
            contentDescription = "$siteLabel icon",
            contentScale = ContentScale.Crop,
            modifier = Modifier.size(15.dp).clip(CircleShape),
          )
        }
      }
      Text(
        text = "$siteLabel$suffix",
        color = if (colors.isDark) Color(0xFFE3E5E8) else Color(0xFF174EA6),
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.Medium,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

@Composable
private fun MarkdownComparisonTable(
  headers: List<String>,
  rows: List<List<String>>,
  textColor: Color,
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
    modifier = Modifier.fillMaxWidth().testTag("markdown_comparison_table"),
  ) {
    Column(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
      Row(
        modifier =
          Modifier
            .width(IntrinsicSize.Max)
            .background(headerBg)
            .padding(vertical = 8.dp, horizontal = 6.dp),
      ) {
        for (c in 0 until colCount) {
          val cellText = headers.getOrElse(c) { "" }
          Text(
            text = remember(cellText, textColor) { renderInlineMarkdown(cellText, textColor) },
            color = textColor,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.widthIn(min = 96.dp, max = 210.dp).padding(horizontal = 8.dp),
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
              modifier = Modifier.widthIn(min = 96.dp, max = 210.dp).padding(horizontal = 8.dp),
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

@Composable
private fun SyntaxHighlightedCodeCard(
  language: String,
  code: String,
) {
  val colors = LocalMousomiColors.current
  @Suppress("DEPRECATION")
  val clipboard = LocalClipboardManager.current
  val cardBg = if (colors.isDark) Color(0xFF0B0E14) else Color(0xFF141821)
  val headerBg = if (colors.isDark) Color(0xFF161B26) else Color(0xFF1E2432)
  val highlightedCode = remember(code) { highlightCodeSyntax(code) }

  Surface(
    shape = RoundedCornerShape(14.dp),
    color = cardBg,
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(modifier = Modifier.fillMaxWidth()) {
      Row(
        modifier =
          Modifier
            .fillMaxWidth()
            .background(headerBg)
            .padding(horizontal = 12.dp, vertical = 7.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = language.ifBlank { "code" },
          color = Color(0xFF9CA3AF),
          fontFamily = FontFamily.Monospace,
          fontSize = 11.5.sp,
        )
        Row(
          modifier =
            Modifier
              .clip(RoundedCornerShape(8.dp))
              .clickable { clipboard.setText(AnnotatedString(code)) }
              .padding(horizontal = 6.dp, vertical = 2.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Icon(
            imageVector = Icons.Outlined.ContentCopy,
            contentDescription = "Copy code",
            tint = Color(0xFFCBD5E1),
            modifier = Modifier.size(13.dp),
          )
          Spacer(modifier = Modifier.width(4.dp))
          Text(
            text = "Copy",
            color = Color(0xFFCBD5E1),
            fontSize = 11.5.sp,
          )
        }
      }

      Box(
        modifier =
          Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(12.dp)
      ) {
        Text(
          text = highlightedCode,
          fontFamily = FontFamily.Monospace,
          fontSize = 13.sp,
          lineHeight = 19.sp,
        )
      }
    }
  }
}

private val CITATION_GROUP_REGEX =
  Regex("""\[(?:#|Source\s+)?(\d+(?:\s*,\s*(?:#|Source\s+)?\d+)*)\]""", RegexOption.IGNORE_CASE)

private fun extractProseCitationBlocks(
  rawProse: String,
  sources: List<SearchResultItem>,
): List<ProseBlockWithCitations> {
  if (sources.isEmpty()) {
    return listOf(ProseBlockWithCitations(rawProse, emptyList()))
  }

  val sourceByNumber = buildMap<Int, SearchResultItem> {
    sources.forEachIndexed { idx, item ->
      val num = if (item.sourceNumber > 0) item.sourceNumber else idx + 1
      put(num, item)
    }
  }

  // Split by blank lines OR individual bullet/heading lines that carry their own citation tags
  val rawChunks = mutableListOf<String>()
  val current = StringBuilder()
  for (line in rawProse.lines()) {
    val trimmed = line.trimStart()
    val isBulletOrHeading =
      trimmed.startsWith("- ") ||
        trimmed.startsWith("* ") ||
        trimmed.startsWith("# ") ||
        trimmed.startsWith("## ") ||
        trimmed.startsWith("### ")
    if (line.isBlank()) {
      if (current.isNotEmpty()) {
        rawChunks.add(current.toString().trimEnd())
        current.clear()
      }
    } else if (isBulletOrHeading && current.isNotEmpty()) {
      rawChunks.add(current.toString().trimEnd())
      current.clear()
      current.append(line)
    } else {
      if (current.isNotEmpty()) current.append('\n')
      current.append(line)
    }
  }
  if (current.isNotEmpty()) {
    rawChunks.add(current.toString().trimEnd())
  }

  return rawChunks.map { chunk ->
    val matchedList = mutableListOf<SearchResultItem>()
    val seenIds = mutableSetOf<String>()
    val cleaned =
      CITATION_GROUP_REGEX.replace(chunk) { match ->
        val nums =
          match.groupValues[1]
            .split(',')
            .mapNotNull { token ->
              token.replace("#", "").replace("Source", "", ignoreCase = true).trim().toIntOrNull()
            }
        val resolved = nums.mapNotNull { sourceByNumber[it] }
        if (resolved.isEmpty()) {
          match.value
        } else {
          resolved.forEach { src ->
            if (seenIds.add(src.id.ifBlank { src.url })) {
              matchedList.add(src)
            }
          }
          ""
        }
      }
        .replace(Regex("""[ \t]+([.,;:!?])"""), "$1")
        .replace(Regex("""[ \t]{2,}"""), " ")
        .trimEnd()

    ProseBlockWithCitations(text = cleaned, citedSources = matchedList)
  }
}

private fun isTableRowCandidate(line: String): Boolean {
  val trimmed = line.trim()
  return trimmed.contains('|') && trimmed.length >= 3
}

private fun isTableSeparatorLine(line: String): Boolean {
  val cells = parseTableRowCells(line)
  if (cells.isEmpty()) return false
  return cells.all { cell ->
    val t = cell.trim()
    t.isNotEmpty() && Regex("""^:?-{2,}:?$""").matches(t)
  }
}

private fun parseTableRowCells(line: String): List<String> {
  var trimmed = line.trim()
  if (trimmed.startsWith("|")) trimmed = trimmed.drop(1)
  if (trimmed.endsWith("|")) trimmed = trimmed.dropLast(1)
  return trimmed.split('|').map { it.trim() }
}

private fun splitMarkdownSegments(raw: String): List<MarkdownSegment> {
  val result = mutableListOf<MarkdownSegment>()
  val lines = raw.lines()
  val proseBuffer = StringBuilder()
  val codeBuffer = StringBuilder()
  var inCode = false
  var codeLang = ""

  var i = 0
  while (i < lines.size) {
    val line = lines[i]
    val trimmed = line.trimStart()
    if (trimmed.startsWith("```")) {
      if (!inCode) {
        if (proseBuffer.isNotEmpty()) {
          result.add(MarkdownSegment.Prose(proseBuffer.toString().trimEnd()))
          proseBuffer.clear()
        }
        inCode = true
        codeLang = trimmed.removePrefix("```").trim()
      } else {
        result.add(MarkdownSegment.CodeBlock(codeLang, codeBuffer.toString().trimEnd()))
        codeBuffer.clear()
        inCode = false
        codeLang = ""
      }
      i++
      continue
    }

    if (inCode) {
      if (codeBuffer.isNotEmpty()) codeBuffer.append('\n')
      codeBuffer.append(line)
      i++
      continue
    }

    // Detect GFM Markdown table header + separator row
    if (
      i + 1 < lines.size &&
      isTableRowCandidate(line) &&
      isTableSeparatorLine(lines[i + 1])
    ) {
      if (proseBuffer.isNotEmpty()) {
        result.add(MarkdownSegment.Prose(proseBuffer.toString().trimEnd()))
        proseBuffer.clear()
      }
      val headers = parseTableRowCells(line)
      i += 2
      val rows = mutableListOf<List<String>>()
      while (i < lines.size && isTableRowCandidate(lines[i]) && !lines[i].trimStart().startsWith("```")) {
        rows.add(parseTableRowCells(lines[i]))
        i++
      }
      result.add(MarkdownSegment.Table(headers = headers, rows = rows))
      continue
    }

    if (proseBuffer.isNotEmpty()) proseBuffer.append('\n')
    proseBuffer.append(line)
    i++
  }

  if (inCode && codeBuffer.isNotEmpty()) {
    result.add(MarkdownSegment.CodeBlock(codeLang, codeBuffer.toString().trimEnd()))
  } else if (proseBuffer.isNotEmpty()) {
    result.add(MarkdownSegment.Prose(proseBuffer.toString().trimEnd()))
  }

  return result
}

private fun renderInlineMarkdown(text: String, baseColor: Color): AnnotatedString {
  return buildAnnotatedString {
    val lines = text.lines()
    lines.forEachIndexed { lineIdx, rawLine ->
      val line =
        when {
          rawLine.startsWith("### ") -> {
            withStyle(SpanStyle(fontWeight = FontWeight.SemiBold, fontSize = 16.5.sp)) {
              appendFormattedLine(rawLine.removePrefix("### "), baseColor)
            }
            ""
          }
          rawLine.startsWith("## ") -> {
            withStyle(SpanStyle(fontWeight = FontWeight.SemiBold, fontSize = 18.sp)) {
              appendFormattedLine(rawLine.removePrefix("## "), baseColor)
            }
            ""
          }
          rawLine.startsWith("# ") -> {
            withStyle(SpanStyle(fontWeight = FontWeight.Bold, fontSize = 20.sp)) {
              appendFormattedLine(rawLine.removePrefix("# "), baseColor)
            }
            ""
          }
          rawLine.trimStart().startsWith("- ") || rawLine.trimStart().startsWith("* ") -> {
            val indent = rawLine.takeWhile { it == ' ' }
            append("$indent• ")
            rawLine.trimStart().drop(2)
          }
          else -> rawLine
        }

      if (line.isNotEmpty()) {
        appendFormattedLine(line, baseColor)
      }
      if (lineIdx < lines.lastIndex) append('\n')
    }
  }
}

private fun AnnotatedString.Builder.appendFormattedLine(line: String, baseColor: Color) {
  var i = 0
  while (i < line.length) {
    when {
      line.startsWith("**", i) -> {
        val end = line.indexOf("**", i + 2)
        if (end != -1) {
          withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) {
            append(line.substring(i + 2, end))
          }
          i = end + 2
        } else {
          append(line[i])
          i++
        }
      }
      line[i] == '`' -> {
        val end = line.indexOf('`', i + 1)
        if (end != -1) {
          withStyle(
            SpanStyle(
              fontFamily = FontFamily.Monospace,
              background = baseColor.copy(alpha = 0.12f),
              fontSize = 14.sp,
            )
          ) {
            append(" ${line.substring(i + 1, end)} ")
          }
          i = end + 1
        } else {
          append(line[i])
          i++
        }
      }
      line[i] == '*' -> {
        val end = line.indexOf('*', i + 1)
        if (end != -1) {
          withStyle(SpanStyle(fontStyle = FontStyle.Italic)) {
            append(line.substring(i + 1, end))
          }
          i = end + 1
        } else {
          append(line[i])
          i++
        }
      }
      else -> {
        append(line[i])
        i++
      }
    }
  }
}

private fun highlightCodeSyntax(code: String): AnnotatedString {
  val keywords =
    setOf(
      "fun", "val", "var", "class", "object", "interface", "enum", "sealed", "data",
      "return", "if", "else", "when", "for", "while", "import", "package", "suspend",
      "override", "private", "public", "internal", "def", "async", "await", "const",
      "let", "function", "true", "false", "null", "try", "catch", "throw",
    )
  val keywordColor = Color(0xFFC084FC)
  val stringColor = Color(0xFF4ADE80)
  val commentColor = Color(0xFF6B7280)
  val numberColor = Color(0xFFFBBF24)
  val defaultColor = Color(0xFFE5E7EB)

  return buildAnnotatedString {
    val lines = code.lines()
    lines.forEachIndexed { idx, line ->
      val trimmed = line.trimStart()
      if (trimmed.startsWith("//") || trimmed.startsWith("#")) {
        withStyle(SpanStyle(color = commentColor, fontStyle = FontStyle.Italic)) { append(line) }
      } else {
        var i = 0
        while (i < line.length) {
          val ch = line[i]
          when {
            ch == '"' || ch == '\'' -> {
              val quote = ch
              var end = i + 1
              while (end < line.length && line[end] != quote) {
                if (line[end] == '\\' && end + 1 < line.length) end += 2 else end++
              }
              val sliceEnd = (end + 1).coerceAtMost(line.length)
              withStyle(SpanStyle(color = stringColor)) { append(line.substring(i, sliceEnd)) }
              i = sliceEnd
            }
            ch.isLetter() || ch == '_' -> {
              var end = i + 1
              while (end < line.length && (line[end].isLetterOrDigit() || line[end] == '_')) end++
              val word = line.substring(i, end)
              if (word in keywords) {
                withStyle(SpanStyle(color = keywordColor, fontWeight = FontWeight.Medium)) {
                  append(word)
                }
              } else {
                withStyle(SpanStyle(color = defaultColor)) { append(word) }
              }
              i = end
            }
            ch.isDigit() -> {
              var end = i + 1
              while (end < line.length && (line[end].isDigit() || line[end] == '.')) end++
              withStyle(SpanStyle(color = numberColor)) { append(line.substring(i, end)) }
              i = end
            }
            else -> {
              withStyle(SpanStyle(color = defaultColor)) { append(ch) }
              i++
            }
          }
        }
      }
      if (idx < lines.lastIndex) append('\n')
    }
  }
}
