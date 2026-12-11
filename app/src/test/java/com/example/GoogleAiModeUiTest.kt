package com.example

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.example.domain.model.NeonComposerState
import com.example.domain.model.ResponseBlock
import com.example.domain.model.SearchResultItem
import com.example.domain.model.SourceVerificationStatus
import com.example.ui.components.CitationSourcesBottomSheet
import com.example.ui.components.MarkdownMessageContent
import com.example.ui.components.NeonChatComposer
import com.example.ui.components.ResponseBlockRenderer
import com.example.ui.components.StreamingResponseIndicator
import com.example.ui.model.InputMode
import com.example.ui.theme.AppThemeMode
import com.example.ui.theme.MousomiTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class GoogleAiModeUiTest {

  @get:Rule val composeRule = createComposeRule()

  @Test
  fun `StreamingResponseIndicator transitions from Analysing query shimmer pill to Searching with favicons`() {
    var searchingState by mutableStateOf(false)
    val favicons =
      listOf(
        "https://www.google.com/s2/favicons?domain=reuters.com&sz=64",
        "https://www.google.com/s2/favicons?domain=bbc.com&sz=64",
        "https://www.google.com/s2/favicons?domain=apnews.com&sz=64",
      )

    composeRule.setContent {
      MousomiTheme(themeMode = AppThemeMode.DARK) {
        StreamingResponseIndicator(
          statusText = "Analysing query...",
          isSearching = searchingState,
          faviconUrls = if (searchingState) favicons else emptyList(),
        )
      }
    }

    composeRule.onNodeWithTag("streaming_status_pill").assertIsDisplayed()
    composeRule.onNodeWithText("Analysing query...").assertIsDisplayed()
    composeRule.onNodeWithTag("searching_favicons_stack").assertDoesNotExist()

    searchingState = true
    composeRule.waitForIdle()
    composeRule.onNodeWithText("Searching").assertIsDisplayed()
    composeRule.onNodeWithTag("searching_favicons_stack").assertIsDisplayed()
  }

  @Test
  fun `MarkdownMessageContent renders comparison table and inline citation badges that open point bottom sheet`() {
    val sources =
      listOf(
        SearchResultItem(
          id = "s1",
          sourceNumber = 1,
          title = "Quantum Benchmarks 2026",
          url = "https://research.google/quantum-2026",
          publisher = "Google Research",
          snippet = "Logical qubit fidelity crossed 99.8% across 105-qubit runs.",
          publishedTimestamp = "2026-04-10",
          retrievedTimestampMs = 1_700_000_000_000L,
          verificationStatus = SourceVerificationStatus.VERIFIED_HTTPS,
          sourceDomain = "research.google",
          usedInAnswer = true,
        ),
        SearchResultItem(
          id = "s2",
          sourceNumber = 2,
          title = "Nature Physics Review",
          url = "https://nature.com/articles/quantum-review",
          publisher = "Nature",
          snippet = "Surface code threshold verified under cryogenic scaling.",
          publishedTimestamp = "2026-04-09",
          retrievedTimestampMs = 1_700_000_000_000L,
          verificationStatus = SourceVerificationStatus.VERIFIED_HTTPS,
          sourceDomain = "nature.com",
          usedInAnswer = true,
        ),
      )

    val markdown =
      """
      ## Key Breakthroughs
      - Error rates dropped below threshold [1, 2].

      | Metric | 2025 | 2026 |
      | --- | --- | --- |
      | Fidelity | 99.1% | 99.8% |
      """.trimIndent()

    composeRule.setContent {
      MousomiTheme(themeMode = AppThemeMode.DARK) {
        var sheetSources by remember { mutableStateOf<List<SearchResultItem>?>(null) }
        MarkdownMessageContent(
          markdown = markdown,
          textColor = androidx.compose.ui.graphics.Color.White,
          sources = sources,
          onCitationClick = { sheetSources = it },
        )
        if (sheetSources != null) {
          CitationSourcesBottomSheet(
            sources = sheetSources.orEmpty(),
            onDismiss = { sheetSources = null },
          )
        }
      }
    }

    composeRule.onNodeWithText("Key Breakthroughs").assertIsDisplayed()
    composeRule.onNodeWithText("• Error rates dropped below threshold.").assertIsDisplayed()
    composeRule.onNodeWithTag("markdown_comparison_table").assertIsDisplayed()
    composeRule.onNodeWithText("Metric").assertIsDisplayed()
    composeRule.onNodeWithText("99.8%").assertIsDisplayed()

    composeRule.onNodeWithTag("inline_citation_chip_0").assertIsDisplayed()
    composeRule.onNodeWithText("Google Research +1").assertIsDisplayed()
    composeRule.onNodeWithTag("inline_citation_chip_0").performClick()

    composeRule.onNodeWithTag("citation_sources_bottom_sheet").assertIsDisplayed()
    composeRule.onNodeWithText("Sources for this point").assertIsDisplayed()
    composeRule.onNodeWithTag("sheet_source_item_0").assertIsDisplayed()
    composeRule.onNodeWithText("Quantum Benchmarks 2026").assertIsDisplayed()
    composeRule.onNodeWithText("Nature Physics Review").assertIsDisplayed()
  }

  @Test
  fun `SourceCitationsBlockCard renders horizontal carousel with thumbnails and publisher metadata`() {
    val sources =
      listOf(
        SearchResultItem(
          id = "s1",
          sourceNumber = 1,
          title = "Global Renewable Energy Outlook",
          url = "https://iea.org/reports/renewables-2026",
          publisher = "IEA",
          snippet = "Solar PV capacity additions reached an all-time global record.",
          publishedTimestamp = "2026-03-22",
          retrievedTimestampMs = 1_700_000_000_000L,
          verificationStatus = SourceVerificationStatus.VERIFIED_HTTPS,
          sourceDomain = "iea.org",
          usedInAnswer = true,
          thumbnailUrl = "https://iea.org/assets/renewables-thumb.jpg",
        ),
        SearchResultItem(
          id = "s2",
          sourceNumber = 2,
          title = "Grid Storage Cost Curves",
          url = "https://bloomberg.com/news/grid-storage",
          publisher = "Bloomberg",
          snippet = "Lithium iron phosphate packs fell 18% year-over-year.",
          publishedTimestamp = "2026-03-21",
          retrievedTimestampMs = 1_700_000_000_000L,
          verificationStatus = SourceVerificationStatus.VERIFIED_HTTPS,
          sourceDomain = "bloomberg.com",
          usedInAnswer = false,
        ),
      )

    composeRule.setContent {
      MousomiTheme(themeMode = AppThemeMode.DARK) {
        ResponseBlockRenderer(block = ResponseBlock.SourceCitations(sources))
      }
    }

    composeRule.onNodeWithTag("source_citations_list").assertIsDisplayed()
    composeRule.onNodeWithTag("source_citations_carousel").assertIsDisplayed()
    composeRule.onNodeWithTag("source_citation_card_0").assertIsDisplayed()
    composeRule.onNodeWithText("IEA").assertIsDisplayed()
    composeRule.onNodeWithText("Global Renewable Energy Outlook").assertIsDisplayed()
    composeRule.onAllNodesWithText("Open Original Source").onFirst().assertIsDisplayed()
    composeRule.onNodeWithTag("source_citation_card_1").assertExists()
  }

  @Test
  fun `NeonChatComposer shows inline voice wave when listening and Ask anything follow-up placeholder`() {
    var sendClicked = false

    composeRule.setContent {
      MousomiTheme(themeMode = AppThemeMode.DARK) {
        NeonChatComposer(
          composerState = NeonComposerState.VOICE_ACTIVE,
          glowIntensity = 1.0f,
          reducedMotion = false,
          inputMode = InputMode.CHAT,
          inputText = "",
          pendingAttachments = emptyList(),
          hasImageContext = false,
          activeEditTarget = null,
          isGenerating = false,
          isEditingMessage = false,
          onSelectMode = {},
          onInputChanged = {},
          onOpenAttachments = {},
          onOpenCameraCapture = {},
          onRemoveAttachment = {},
          onCancelEditImageTarget = {},
          onCancelEditing = {},
          onVoiceClick = {},
          onLiveClick = {},
          onSendClick = { sendClicked = true },
          onStopGeneration = {},
          onContextualAction = {},
          isVoiceListening = true,
          voiceRmsNormalized = 0.7f,
          cleanGeminiHomeStyle = true,
          placeholderOverride = "Ask anything",
        )
      }
    }

    composeRule.onNodeWithText("Ask anything").assertIsDisplayed()
    composeRule.onNodeWithTag("inline_input_voice_wave").assertIsDisplayed()
    composeRule.onNodeWithTag("voice_mic_pulse_ring").assertIsDisplayed()
    assertEquals(false, sendClicked)
  }
}
