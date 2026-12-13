package com.example.domain.orchestrator

import com.example.ai.provider.AiChatRequest
import com.example.ai.provider.AiProvider
import com.example.ai.provider.AiStreamEvent
import com.example.ai.provider.AiTurn
import com.example.analytics.charts.ChartDataBuilder
import com.example.analytics.parser.TabularDataParser
import com.example.analytics.statistics.StatisticalAnalyzer
import com.example.core.alarms.ReminderManager
import com.example.core.device.AndroidSystemService
import com.example.core.device.DeviceActionExecutor
import com.example.core.image.LocalPhotoEditorEngine
import com.example.data.repository.Part5Repository
import com.example.domain.model.AgentTaskLifecycleState
import com.example.domain.model.AiModelSpec
import com.example.domain.model.AiResponseState
import com.example.domain.model.AppSettings
import com.example.domain.model.DeepResearchProgress
import com.example.domain.model.GeneratedImageResult
import com.example.domain.model.ImageGenerationStatus
import com.example.domain.model.IntelligenceIntent
import com.example.domain.model.MediaAttachmentKind
import com.example.domain.model.ProcessedImagePayload
import com.example.domain.model.ProviderType
import com.example.domain.model.ResponseBlock
import com.example.domain.model.RoutingDecision
import com.example.domain.model.SearchResultItem
import com.example.domain.model.TokenUsage
import com.example.domain.task.TaskExecutionEngine
import com.example.multimodal.audio.AudioIntelligenceEngine
import com.example.multimodal.document.DocumentIntelligenceEngine
import com.example.multimodal.image.PhotoIntelligenceEngine
import com.example.multimodal.video.VideoIntelligenceEngine
import com.example.research.deepresearch.DeepResearchEngine
import com.example.research.search.LiveSearchCoordinator
import com.example.research.search.SearchQueryRequest
import com.example.research.search.SearchService
import com.example.research.search.SearchTopic
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.FlowCollector

@Singleton
class Part3IntelligencePipeline @Inject constructor(
  private val searchService: SearchService,
  private val deepResearchEngine: DeepResearchEngine,
  private val photoIntelligenceEngine: PhotoIntelligenceEngine,
  private val videoIntelligenceEngine: VideoIntelligenceEngine,
  private val audioIntelligenceEngine: AudioIntelligenceEngine,
  private val documentIntelligenceEngine: DocumentIntelligenceEngine,
  private val tabularDataParser: TabularDataParser,
  private val statisticalAnalyzer: StatisticalAnalyzer,
  private val chartDataBuilder: ChartDataBuilder,
  private val providers: Map<ProviderType, @JvmSuppressWildcards AiProvider>,
  private val part5Repository: Part5Repository? = null,
  private val deviceActionExecutor: DeviceActionExecutor? = null,
  private val reminderManager: ReminderManager? = null,
  private val taskExecutionEngine: TaskExecutionEngine? = null,
  private val liveSearchCoordinator: LiveSearchCoordinator? = null,
  private val androidSystemService: AndroidSystemService? = null,
  private val localPhotoEditorEngine: LocalPhotoEditorEngine? = null,
) {

  suspend fun handleSpecialIntent(
    intent: IntelligenceIntent,
    cleanPrompt: String,
    request: OrchestrationRequest,
    decision: RoutingDecision,
    settings: AppSettings,
    collector: FlowCollector<OrchestrationEvent>,
  ): PipelinePreparation {
    return when (intent) {
      IntelligenceIntent.VIDEO_INTELLIGENCE -> {
        val videoItem =
          request.pendingMediaItems.firstOrNull { it.kind == MediaAttachmentKind.VIDEO }
            ?: return PipelinePreparation.Aborted("No video attachment found.")
        val result =
          videoIntelligenceEngine.analyzeVideo(
            uriString = videoItem.uriString,
            userPrompt = cleanPrompt.ifBlank { "Summarize the video and generate a scene-by-scene timeline." },
            model = decision.selectedModel,
            settings = settings,
            onProgress = { msg ->
              collector.emit(OrchestrationEvent.StateChanged(AiResponseState.Searching(msg)))
            },
          )
        if (result.isFailure) {
          return PipelinePreparation.Aborted(
            result.exceptionOrNull()?.message ?: "Video processing failed."
          )
        }
        val videoAnalysis = result.getOrThrow()
        val blocks = listOf(ResponseBlock.VideoAnalysisBlock(videoAnalysis))
        collector.emit(OrchestrationEvent.BlocksUpdated(blocks))
        val narrative =
          buildString {
            appendLine("## Video Analysis: ${videoAnalysis.topic}")
            appendLine()
            appendLine(videoAnalysis.summary)
            appendLine()
            appendLine("> ${videoAnalysis.analysisMethodNote}")
          }.trim()
        PipelinePreparation.AlreadyCompleted(
          fullText = narrative,
          blocks = blocks,
          modelName = decision.selectedModel.displayName,
        )
      }

      IntelligenceIntent.AUDIO_INTELLIGENCE -> {
        val audioItem =
          request.pendingMediaItems.firstOrNull { it.kind == MediaAttachmentKind.AUDIO }
            ?: return PipelinePreparation.Aborted("No audio attachment found.")
        val result =
          audioIntelligenceEngine.analyzeAudio(
            uriString = audioItem.uriString,
            userPrompt = cleanPrompt.ifBlank { "Transcribe and summarize this audio." },
            model = decision.selectedModel,
            settings = settings,
            onProgress = { msg ->
              collector.emit(OrchestrationEvent.StateChanged(AiResponseState.Searching(msg)))
            },
          )
        if (result.isFailure) {
          return PipelinePreparation.Aborted(
            result.exceptionOrNull()?.message ?: "Audio intelligence failed."
          )
        }
        val audioRes = result.getOrThrow()
        val blocks = listOf(ResponseBlock.AudioTranscriptBlock(audioRes))
        collector.emit(OrchestrationEvent.BlocksUpdated(blocks))
        val narrative =
          buildString {
            appendLine("## Audio Summary (${audioRes.detectedLanguage})")
            appendLine()
            appendLine(audioRes.summary)
          }.trim()
        PipelinePreparation.AlreadyCompleted(
          fullText = narrative,
          blocks = blocks,
          modelName = audioRes.transcriptionEngine,
        )
      }

      IntelligenceIntent.DEEP_RESEARCH -> {
        var finalBlocks: List<ResponseBlock> = emptyList()
        var finalText = ""
        var failureMsg: String? = null

        deepResearchEngine
          .executeResearch(
            question = cleanPrompt,
            model = decision.selectedModel,
            settings = settings,
          )
          .collect { progress ->
            when (progress) {
              DeepResearchProgress.UnderstandingQuestion ->
                collector.emit(OrchestrationEvent.StateChanged(AiResponseState.Thinking("Understanding research question…")))
              is DeepResearchProgress.DetectingComplexity ->
                collector.emit(OrchestrationEvent.StateChanged(AiResponseState.Thinking("Research depth: ${progress.complexityLabel}")))
              is DeepResearchProgress.PlanningQueries ->
                collector.emit(OrchestrationEvent.StateChanged(AiResponseState.Searching("Planning ${progress.queries.size} live search queries…")))
              is DeepResearchProgress.SearchingWeb ->
                collector.emit(
                  OrchestrationEvent.StateChanged(
                    AiResponseState.Searching(
                      "Searching the web (${progress.queryIndex}/${progress.totalQueries}): ${progress.sourcesCollected} sources discovered"
                    )
                  )
                )
              is DeepResearchProgress.AnalyzingPages ->
                collector.emit(
                  OrchestrationEvent.StateChanged(
                    AiResponseState.Searching(
                      "Pages being analyzed: ${progress.analyzedCount}/${progress.totalCount} extracted • comparing claims…"
                    )
                  )
                )
              is DeepResearchProgress.DeduplicatingAndVerifying ->
                collector.emit(
                  OrchestrationEvent.StateChanged(
                    AiResponseState.Searching(
                      "Verification status: ${progress.verifiedCount} HTTPS sources verified (${progress.rawCount - progress.verifiedCount} duplicates/invalid removed)"
                    )
                  )
                )
              is DeepResearchProgress.SynthesizingReport ->
                collector.emit(
                  OrchestrationEvent.StateChanged(
                    AiResponseState.Thinking("Generating final research report from ${progress.verifiedSourcesCount} verified sources…")
                  )
                )
              is DeepResearchProgress.StageUpdate -> {
                collector.emit(OrchestrationEvent.ResearchTelemetry(progress.snapshot))
              }
              is DeepResearchProgress.Completed -> {
                finalBlocks =
                  listOf(
                    ResponseBlock.ResearchReportBlock(progress.report),
                    ResponseBlock.SourceCitations(progress.report.references),
                  )
                finalText = progress.report.executiveSummary
              }
              is DeepResearchProgress.PartialCancelled -> {
                collector.emit(OrchestrationEvent.ResearchTelemetry(progress.snapshot))
                if (progress.snapshot.retrievedSources.isNotEmpty()) {
                  val partialBlocks = listOf(ResponseBlock.SourceCitations(progress.snapshot.retrievedSources))
                  collector.emit(OrchestrationEvent.BlocksUpdated(partialBlocks))
                }
                collector.emit(OrchestrationEvent.StateChanged(AiResponseState.Cancelled))
              }
              DeepResearchProgress.Cancelled ->
                collector.emit(OrchestrationEvent.StateChanged(AiResponseState.Cancelled))
              is DeepResearchProgress.Failed ->
                failureMsg = progress.reason
            }
          }

        val err = failureMsg
        if (err != null) {
          return PipelinePreparation.Aborted(err)
        }
        collector.emit(OrchestrationEvent.BlocksUpdated(finalBlocks))
        PipelinePreparation.AlreadyCompleted(
          fullText = finalText,
          blocks = finalBlocks,
          modelName = decision.selectedModel.displayName,
        )
      }

      IntelligenceIntent.LIVE_SEARCH -> {
        val statusMsg =
          if (decision.selectedModel.provider == ProviderType.GROQ) {
            "Searching web via Gemini Grounding → preparing sources for ${decision.selectedModel.displayName}…"
          } else {
            "Running real-time Google Search Grounding…"
          }
        collector.emit(OrchestrationEvent.StateChanged(AiResponseState.Searching(statusMsg)))

        if (liveSearchCoordinator != null) {
          val coordinatedRes =
            liveSearchCoordinator.coordinateSearch(
              query = cleanPrompt,
              decision = decision,
              operatingMode = decision.operatingMode,
              settings = settings,
            )
          if (coordinatedRes.isFailure) {
            val reason = coordinatedRes.exceptionOrNull()?.message ?: "Live search failed."
            return PipelinePreparation.Aborted(
              "Live Search Unavailable: $reason"
            )
          }
          val outcome = coordinatedRes.getOrThrow()
          collector.emit(OrchestrationEvent.ResearchTelemetry(outcome.telemetrySnapshot))
          val blocks = listOf(ResponseBlock.SourceCitations(outcome.verifiedSources))
          collector.emit(OrchestrationEvent.BlocksUpdated(blocks))
          PipelinePreparation.ContinueWithLlm(
            extraSystemContext = outcome.promptInstructionContext,
            preEmittedBlocks = blocks,
          )
        } else {
          val topic =
            if ("news" in cleanPrompt.lowercase() || "today" in cleanPrompt.lowercase()) SearchTopic.NEWS
            else SearchTopic.GENERAL
          val searchRes =
            searchService.search(
              SearchQueryRequest(
                query = cleanPrompt,
                topic = topic,
                page = 1,
                pageSize = 8,
                includePageContent = true,
                bypassCache = true,
              ),
              settings,
            )
          if (searchRes.isFailure) {
            val reason = searchRes.exceptionOrNull()?.message ?: "Live search failed."
            return PipelinePreparation.Aborted(
              "Live Search Unavailable: $reason. Never claiming live search results without a configured search provider."
            )
          }
          val sources = searchRes.getOrThrow().results.mapIndexed { i, item -> item.copy(sourceNumber = i + 1) }
          val blocks = listOf(ResponseBlock.SourceCitations(sources))
          collector.emit(OrchestrationEvent.BlocksUpdated(blocks))
          val sourceContext = formatSourcesForPrompt(sources)
          PipelinePreparation.ContinueWithLlm(
            extraSystemContext = sourceContext,
            preEmittedBlocks = blocks,
          )
        }
      }

      IntelligenceIntent.DOCUMENT_INTELLIGENCE,
      IntelligenceIntent.DATA_ANALYSIS,
      IntelligenceIntent.CHART_VISUALIZATION -> {
        handleDocumentsAndAnalytics(intent, cleanPrompt, request, settings, collector)
      }

      IntelligenceIntent.PHOTO_INTELLIGENCE -> {
        val visionGuide =
          photoIntelligenceEngine.buildVisionInstruction(cleanPrompt, request.currentTurnImages)
        PipelinePreparation.ContinueWithLlm(extraSystemContext = visionGuide)
      }

      IntelligenceIntent.IMAGE_EDITING -> {
        handleLocalImageEdit(cleanPrompt, request, collector)
      }

      IntelligenceIntent.DEVICE_ACTION -> {
        val executor =
          deviceActionExecutor
            ?: return PipelinePreparation.Aborted("Device Assistant module is not available.")
        collector.emit(OrchestrationEvent.StateChanged(AiResponseState.Thinking("Executing verified Android device action…")))
        val result = executor.executeNaturalCommand(cleanPrompt)
        val blocks = listOf(ResponseBlock.DeviceActionsBlock(listOf(result)))
        collector.emit(OrchestrationEvent.BlocksUpdated(blocks))
        val narrative =
          buildString {
            appendLine("## Device Assistant • ${result.statusLabel}")
            appendLine()
            appendLine("**Action:** ${result.targetLabel}")
            appendLine("**Result:** ${result.verifiedDetail}")
          }.trim()
        PipelinePreparation.AlreadyCompleted(
          fullText = narrative,
          blocks = blocks,
          modelName = "Mousomi Device Assistant",
        )
      }

      IntelligenceIntent.ALARM_REMINDER -> {
        val mgr =
          reminderManager
            ?: return PipelinePreparation.Aborted("Smart Alarm & Reminder manager is not available.")
        collector.emit(OrchestrationEvent.StateChanged(AiResponseState.Thinking("Scheduling & verifying alarm/reminder…")))
        val (summary, entries) = mgr.processNaturalCommand(cleanPrompt)
        val blocks = listOf(ResponseBlock.ReminderResultBlock(summary = summary, reminders = entries))
        collector.emit(OrchestrationEvent.BlocksUpdated(blocks))
        val narrative =
          buildString {
            appendLine("## Alarms, Timers & Reminders")
            appendLine()
            appendLine(summary)
          }.trim()
        PipelinePreparation.AlreadyCompleted(
          fullText = narrative,
          blocks = blocks,
          modelName = "Mousomi Alarm & Reminder Agent",
        )
      }

      IntelligenceIntent.MULTI_TASK -> {
        val engine =
          taskExecutionEngine
            ?: return PipelinePreparation.Aborted("Multi-Task Agent engine is not available.")
        collector.emit(OrchestrationEvent.StateChanged(AiResponseState.Thinking("Planning & executing multi-step tasks…")))
        val report = engine.planAndExecuteMultiTask(cleanPrompt, approveSensitiveTasks = false)
        val blocks = listOf(ResponseBlock.MultiTaskBatchBlock(report))
        collector.emit(OrchestrationEvent.BlocksUpdated(blocks))
        val narrative =
          buildString {
            appendLine("## Multi-Task Execution Report")
            appendLine()
            appendLine("Planned **${report.tasks.size}** step(s): **${report.completedCount}** completed, **${report.failedCount}** unavailable/failed, **${report.awaitingCount}** awaiting approval.")
            appendLine()
            report.tasks.forEach { t ->
              val detail = t.errorDetails.ifBlank { t.resultMessage }
              appendLine("- **${t.description}** — *${t.state.label}*: $detail")
            }
          }.trim()
        PipelinePreparation.AlreadyCompleted(
          fullText = narrative,
          blocks = blocks,
          modelName = "Mousomi Multi-Task Agent",
        )
      }

      IntelligenceIntent.MAPS_SEARCH -> {
        val gpsLatLng = androidSystemService?.getForegroundLatLngOrNull()
        val searchLabel =
          if (gpsLatLng != null) "Searching Google Maps near your live GPS location…"
          else "Searching verified Google Maps data…"
        collector.emit(OrchestrationEvent.StateChanged(AiResponseState.Searching(searchLabel)))
        val mapsRes = searchService.searchMaps(cleanPrompt, settings)
        if (mapsRes.isFailure) {
          val reason = mapsRes.exceptionOrNull()?.message ?: "Maps search failed."
          return PipelinePreparation.Aborted("Maps Grounding Unavailable: $reason")
        }
        val sources =
          mapsRes.getOrThrow().results.mapIndexed { idx, item ->
            item.copy(
              sourceNumber = if (item.sourceNumber > 0) item.sourceNumber else idx + 1,
              faviconUrl =
                item.faviconUrl
                  ?: "https://www.google.com/s2/favicons?domain=maps.google.com&sz=64",
            )
          }
        val blocks =
          if (sources.isNotEmpty()) listOf(ResponseBlock.SourceCitations(sources)) else emptyList()
        collector.emit(OrchestrationEvent.BlocksUpdated(blocks))
        val gpsNote =
          if (gpsLatLng != null) {
            "LIVE DEVICE GPS ATTACHED: latitude=${gpsLatLng.first}, longitude=${gpsLatLng.second}. Prioritize nearby open places, distances, and direct Google Maps links.\n"
          } else {
            "LIVE DEVICE GPS UNAVAILABLE: Location permission or cached fix was not active; rely strictly on verified Maps sources and ask for area/city if needed.\n"
          }
        val sourceContext = (gpsNote + formatSourcesForPrompt(sources)).trim()
        PipelinePreparation.ContinueWithLlm(
          extraSystemContext = sourceContext,
          preEmittedBlocks = blocks,
        )
      }

      IntelligenceIntent.IMAGE_GENERATION,
      IntelligenceIntent.DIRECT_CHAT,
      IntelligenceIntent.NORMAL_AI -> PipelinePreparation.ContinueWithLlm()
    }
  }

  private suspend fun handleLocalImageEdit(
    cleanPrompt: String,
    request: OrchestrationRequest,
    collector: FlowCollector<OrchestrationEvent>,
  ): PipelinePreparation {
    val target = request.activeEditTarget
    val sourceImage = request.currentTurnImages.firstOrNull()
    val srcInput =
      target?.filePath?.takeIf { it.isNotBlank() }
        ?: sourceImage?.uriString?.takeIf { it.isNotBlank() }
        ?: return PipelinePreparation.Aborted(
          "Attach or select an image first to edit or convert into a sketch."
        )

    val sketchKeywords =
      listOf("sketch", "pencil", "charcoal", "স্কেচ", "পেন্সিল", "स्केच", "पेंसिल")
    val requestedSketch = sketchKeywords.any { cleanPrompt.contains(it, ignoreCase = true) }
    val requestedCharcoal =
      cleanPrompt.contains("charcoal", ignoreCase = true) ||
        cleanPrompt.contains("চারকোল", ignoreCase = true)

    if (!requestedSketch && target == null) {
      return PipelinePreparation.ContinueWithLlm(
        extraSystemContext =
          "The user attached a photo and asked about modifying or analyzing it. Provide clear, practical editing guidance or visual analysis; use the on-device Photo Sketch / Crop tools for direct pixel edits."
      )
    }

    val editor =
      localPhotoEditorEngine
        ?: return PipelinePreparation.Aborted("On-device photo editor is not initialized.")

    val sketchFile =
      editor.convertToSketch(srcInput, charcoalMode = requestedCharcoal).getOrElse { err ->
        return PipelinePreparation.Aborted(err.message ?: "On-device sketch conversion failed.")
      }
    val sketchId = "sketch_${UUID.randomUUID()}"
    val modeTitle = if (requestedCharcoal) "On-Device Charcoal Sketch" else "On-Device Pencil Sketch"
    val caption = "Converted your attached photo into an $modeTitle (100% local processing)."
    val sketchResult =
      GeneratedImageResult(
        mediaId = sketchId,
        rootMediaId = target?.rootMediaId ?: sketchId,
        parentMediaId = target?.mediaId,
        versionNumber = if (target != null) target.versionNumber + 1 else 1,
        prompt = cleanPrompt.ifBlank { modeTitle },
        editInstruction = cleanPrompt.ifBlank { modeTitle },
        filePath = sketchFile.absolutePath,
        beforeFilePath = srcInput,
        mimeType = "image/png",
        providerModel = "on-device:Pencil-Sketch",
        captionText = caption,
        status = ImageGenerationStatus.COMPLETED,
        sourceBadge = com.example.domain.model.ImageProcessingSource.LOCAL_EDITING.badgeLabel,
        executionSource = com.example.domain.model.ImageProcessingSource.LOCAL_EDITING,
      )
    val blocks = listOf(ResponseBlock.GeneratedImageBlock(sketchResult))
    collector.emit(OrchestrationEvent.BlocksUpdated(blocks))
    return PipelinePreparation.AlreadyCompleted(
      fullText = caption,
      blocks = blocks,
      modelName = modeTitle,
    )
  }

  private suspend fun handleDocumentsAndAnalytics(
    intent: IntelligenceIntent,
    cleanPrompt: String,
    request: OrchestrationRequest,
    settings: AppSettings,
    collector: FlowCollector<OrchestrationEvent>,
  ): PipelinePreparation {
    val docAttachments = request.pendingMediaItems.filter { it.kind == MediaAttachmentKind.DOCUMENT }
    val extractedDocs =
      if (docAttachments.isNotEmpty()) {
        collector.emit(
          OrchestrationEvent.StateChanged(
            AiResponseState.Searching("Extracting text & tables from ${docAttachments.size} document(s)…")
          )
        )
        documentIntelligenceEngine
          .extractDocuments(docAttachments.map { it.uriString })
          .getOrElse { err ->
            return PipelinePreparation.Aborted(err.message ?: "Unable to read uploaded document.")
          }
      } else {
        emptyList()
      }

    val blocks = mutableListOf<ResponseBlock>()
    val scannedImages = mutableListOf<ProcessedImagePayload>()

    extractedDocs.forEach { doc ->
      blocks +=
        ResponseBlock.DocumentSummaryBlock(
          documentName = doc.displayName,
          formatLabel = doc.formatLabel,
          pageCount = doc.pageCount,
          extractedPreview = doc.extractedText.take(550),
          tables = doc.tables.take(2),
          warnings = doc.warnings,
        )
      scannedImages += doc.scannedPageImages
    }

    val tables = mutableListOf<com.example.domain.model.ParsedTable>()
    tables += tabularDataParser.extractTablesFromDocuments(extractedDocs)
    tabularDataParser.parseInlineTabularText("Prompt Dataset", cleanPrompt)?.let { tables += it }

    val analyticsNotes = StringBuilder()
    if (tables.isNotEmpty() && (intent == IntelligenceIntent.DATA_ANALYSIS || intent == IntelligenceIntent.CHART_VISUALIZATION || extractedDocs.any { it.formatLabel in setOf("CSV", "XLSX") })) {
      collector.emit(
        OrchestrationEvent.StateChanged(
          AiResponseState.Thinking("Cleaning dataset & computing verified statistics…")
        )
      )
      val targetTable = tables.first()
      val analytics = statisticalAnalyzer.analyze(targetTable, settings)
      blocks += ResponseBlock.DataAnalyticsBlock(analytics)

      analyticsNotes.appendLine("COMPUTED DATA ANALYTICS (use these exact computed numbers; never fabricate values):")
      analytics.numericStatistics.forEach { st ->
        analyticsNotes.appendLine(
          "- ${st.columnName}: count=${st.count}, sum=${"%.2f".format(st.sum)}, mean=${"%.2f".format(st.mean)}, median=${"%.2f".format(st.median)}, min=${"%.2f".format(st.min)}, max=${"%.2f".format(st.max)}, stdDev=${"%.2f".format(st.stdDev)}"
        )
      }
      if (analytics.detectedTrends.isNotEmpty()) {
        analyticsNotes.appendLine("Trends: ${analytics.detectedTrends.joinToString("; ")}")
      }
      if (analytics.correlationNotes.isNotEmpty()) {
        analyticsNotes.appendLine("Correlations: ${analytics.correlationNotes.joinToString("; ")}")
      }

      val chartTable = analytics.previewTable ?: targetTable
      chartDataBuilder
        .buildChartFromVerifiedTable(
          table = chartTable,
          prompt = cleanPrompt,
          sourceAttribution = "Verified rows from ${targetTable.name}",
        )
        .onSuccess { spec ->
          blocks += ResponseBlock.ChartBlock(spec)
        }
    } else if (intent == IntelligenceIntent.CHART_VISUALIZATION && tables.isEmpty()) {
      return PipelinePreparation.Aborted(
        "To build a verified chart without fabricating numbers, please upload a CSV/XLSX file or include a dataset/table in your prompt."
      )
    }

    if (blocks.isNotEmpty()) {
      collector.emit(OrchestrationEvent.BlocksUpdated(blocks))
    }

    val docContext =
      if (extractedDocs.isNotEmpty()) {
        documentIntelligenceEngine.buildDocumentPromptContext(extractedDocs, cleanPrompt)
      } else ""

    return PipelinePreparation.ContinueWithLlm(
      extraSystemContext = listOf(docContext, analyticsNotes.toString()).filter { it.isNotBlank() }.joinToString("\n\n"),
      extraImages = scannedImages,
      preEmittedBlocks = blocks,
    )
  }

  private fun formatSourcesForPrompt(sources: List<SearchResultItem>): String {
    if (sources.isEmpty()) return ""
    return buildString {
      appendLine("VERIFIED LIVE WEB SEARCH SOURCES (Cite real URLs only from this list):")
      sources.take(6).forEachIndexed { idx, s ->
        appendLine("[${idx + 1}] ${s.title} (${s.publisher}, ${s.publishedTimestamp ?: "recent"}) - ${s.url}")
        appendLine("Snippet: ${s.snippet}")
        s.pageExcerpt?.let { appendLine("Excerpt: ${it.take(500)}") }
      }
    }
  }
}

sealed interface PipelinePreparation {
  data class ContinueWithLlm(
    val extraSystemContext: String = "",
    val extraImages: List<ProcessedImagePayload> = emptyList(),
    val preEmittedBlocks: List<ResponseBlock> = emptyList(),
  ) : PipelinePreparation

  data class AlreadyCompleted(
    val fullText: String,
    val blocks: List<ResponseBlock>,
    val modelName: String,
    val tokenUsage: TokenUsage? = null,
  ) : PipelinePreparation

  data class Aborted(val errorMessage: String) : PipelinePreparation
}
