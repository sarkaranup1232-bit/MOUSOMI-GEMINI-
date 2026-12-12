package com.example

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.example.domain.memory.MemoryRetrievalEngine
import com.example.domain.model.SearchResultItem
import com.example.domain.model.SourceVerificationStatus
import com.example.ui.components.AiModeResponseCard
import com.example.ui.components.ComparisonTableBlock
import com.example.ui.components.FollowUpChipsRow
import com.example.ui.components.SourceFaviconStrip
import com.example.ui.components.extractAiModeStructuredContent
import com.example.ui.components.extractClarificationQuickOptions
import com.example.ui.theme.AppThemeMode
import com.example.ui.theme.MousomiTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class AiModeComponentsTest {

  @get:Rule val composeRule = createComposeRule()

  @Test
  fun `AiModeResponseCard extracts Quick Summary and renders ComparisonTableBlock and SourceFaviconStrip`() {
    val sources =
      listOf(
        SearchResultItem(
          id = "s1",
          sourceNumber = 1,
          title = "Android Developers Guide",
          url = "https://developer.android.com/compose",
          publisher = "Android Developers",
          snippet = "Jetpack Compose is Android's modern declarative UI toolkit.",
          retrievedTimestampMs = 1_700_000_000_000L,
          verificationStatus = SourceVerificationStatus.VERIFIED_HTTPS,
          sourceDomain = "developer.android.com",
          faviconUrl = "https://www.google.com/s2/favicons?domain=developer.android.com&sz=64",
          usedInAnswer = true,
        ),
        SearchResultItem(
          id = "s2",
          sourceNumber = 2,
          title = "Kotlin Multiplatform",
          url = "https://kotlinlang.org/docs/multiplatform.html",
          publisher = "Kotlin",
          snippet = "Share business logic across Android and iOS.",
          retrievedTimestampMs = 1_700_000_000_000L,
          verificationStatus = SourceVerificationStatus.VERIFIED_HTTPS,
          sourceDomain = "kotlinlang.org",
          faviconUrl = "https://www.google.com/s2/favicons?domain=kotlinlang.org&sz=64",
          usedInAnswer = true,
        ),
      )

    val markdown =
      """
      ### Quick Summary
      Jetpack Compose accelerates native Android UI development with declarative state-driven layouts.

      ## Side-by-Side Comparison
      | Feature | Compose | XML Views |
      | --- | --- | --- |
      | Paradigm | Declarative | Imperative |
      | Language | Kotlin | XML + Kotlin |
      """.trimIndent()

    var drawerOpenedCount = 0
    composeRule.setContent {
      MousomiTheme(themeMode = AppThemeMode.DARK) {
        AiModeResponseCard(
          markdown = markdown,
          textColor = Color.White,
          sources = sources,
          searchAttempted = true,
          onOpenSourcesSheet = { drawerOpenedCount += it.size },
        )
      }
    }

    composeRule.onNodeWithTag("ai_mode_response_card").assertIsDisplayed()
    composeRule.onNodeWithTag("source_favicon_strip").assertIsDisplayed()
    composeRule.onNodeWithTag("source_favicon_pill_0").assertIsDisplayed()
    composeRule.onNodeWithText("developer.android.com").assertIsDisplayed()
    composeRule.onNodeWithTag("ai_mode_quick_summary_card").assertIsDisplayed()
    composeRule.onNodeWithText("Key Takeaway").assertIsDisplayed()
    composeRule.onNodeWithTag("markdown_comparison_table").assertIsDisplayed()
    composeRule.onNodeWithText("Declarative").assertIsDisplayed()

    composeRule.onNodeWithTag("open_sources_drawer_button").performClick()
    assertEquals(2, drawerOpenedCount)
  }

  @Test
  fun `SourceFaviconStrip shows honest unavailable notice when search returns no valid links`() {
    val fakeInvalidSources =
      listOf(
        SearchResultItem(
          id = "bad",
          sourceNumber = 1,
          title = "Invalid Link",
          url = "not-a-valid-url",
          publisher = "Unknown",
          snippet = "",
          retrievedTimestampMs = 0L,
          verificationStatus = SourceVerificationStatus.UNVERIFIED_FORMAT,
          sourceDomain = "invalid",
        )
      )

    composeRule.setContent {
      MousomiTheme(themeMode = AppThemeMode.DARK) {
        SourceFaviconStrip(
          sources = fakeInvalidSources,
          searchAttempted = true,
        )
      }
    }

    composeRule.onNodeWithTag("source_favicon_strip_empty").assertIsDisplayed()
    composeRule.onNodeWithText("Live web sources unavailable for this response.").assertIsDisplayed()
  }

  @Test
  fun `FollowUpChipsRow renders up to 4 chips and triggers callback on click`() {
    val chips =
      listOf(
        "Compare options in a table",
        "Explain step by step",
        "Simplify this",
        "Show practical example",
      )
    var clicked = ""

    composeRule.setContent {
      MousomiTheme(themeMode = AppThemeMode.DARK) {
        FollowUpChipsRow(
          suggestions = chips,
          onSuggestionClick = { clicked = it },
        )
      }
    }

    composeRule.onNodeWithTag("follow_up_chips_row").assertIsDisplayed()
    composeRule.onNodeWithTag("follow_up_chip_0").assertIsDisplayed()
    composeRule.onNodeWithTag("follow_up_chip_3").assertIsDisplayed()
    composeRule.onNodeWithTag("follow_up_chip_2").performClick()
    assertEquals("Simplify this", clicked)
  }

  @Test
  fun `ComparisonTableBlock renders title headers and rows`() {
    composeRule.setContent {
      MousomiTheme(themeMode = AppThemeMode.LIGHT) {
        ComparisonTableBlock(
          title = "Model Specs",
          headers = listOf("Model", "Best For"),
          rows = listOf(listOf("gemini-4-hydrogen", "Search & Grounding")),
          textColor = Color.Black,
        )
      }
    }

    composeRule.onNodeWithText("Model Specs").assertIsDisplayed()
    composeRule.onNodeWithText("gemini-4-hydrogen").assertIsDisplayed()
    composeRule.onNodeWithText("Search & Grounding").assertIsDisplayed()
  }

  @Test
  fun `extractAiModeStructuredContent and clarification option extraction behave accurately`() {
    val shortReply = "Sure, I can help with that."
    val shortParsed = extractAiModeStructuredContent(shortReply)
    assertNull(shortParsed.quickSummary)
    assertEquals(shortReply, shortParsed.bodyMarkdown)

    val clarifying =
      """
      Before I build your itinerary, which style do you prefer?
      - Budget backpacking
      - Mid-range family trip
      - Luxury wellness retreat
      """.trimIndent()
    val parsedClarify = extractAiModeStructuredContent(clarifying)
    assertTrue(parsedClarify.isClarification)
    val quickOptions = extractClarificationQuickOptions(clarifying)
    assertEquals(
      listOf("Budget backpacking", "Mid-range family trip", "Luxury wellness retreat"),
      quickOptions,
    )

    val cosSame = MemoryRetrievalEngine.cosineSimilarity(listOf(1f, 0f, 1f), listOf(1f, 0f, 1f))
    val cosOrtho = MemoryRetrievalEngine.cosineSimilarity(listOf(1f, 0f), listOf(0f, 1f))
    assertEquals(1.0, cosSame, 0.0001)
    assertEquals(0.0, cosOrtho, 0.0001)
  }
}
