package com.example.ui.components

import android.graphics.BlurMaskFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PathMeasure
import android.graphics.RectF
import android.graphics.Shader
import android.os.Build
import android.view.RoundedCorner
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ScreenShare
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.Brush
import androidx.compose.material.icons.outlined.CenterFocusWeak
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.MicOff
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material.icons.outlined.TravelExplore
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.graphics.Rect as AndroidRect
import com.example.core.accessibility.AccessibilityActionResult
import com.example.core.assistant.AssistantSurfaceState
import com.example.core.assistant.AssistantVisualState
import com.example.core.assistant.EdgeActivationEdge
import com.example.core.assistant.EdgeActivationSignal
import com.example.core.device.PendingPhoneAction
import com.example.core.device.PendingSocialAction
import com.example.core.device.ResolvedContact
import com.example.core.edge.EdgeLightRenderParams
import com.example.core.overlay.FloatingAttachmentItem
import com.example.core.screen.CircleSelectionProcessor
import com.example.core.screen.CropHandle
import com.example.core.screen.FreehandPathProcessor
import com.example.core.screen.RectangleSelectionProcessor
import com.example.core.screen.ScreenRecordingManager
import com.example.core.screen.ScreenRecordingPhase
import com.example.core.screen.ScreenRecordingUiState
import com.example.core.screen.SelectionGeometryEngine
import com.example.core.screen.SelectionGeometryResult
import com.example.core.screen.SelectionToolMode
import com.example.core.voice.OrbReactiveFrame
import com.example.domain.model.NormBoundingBox
import com.example.domain.model.NormPoint
import com.example.domain.model.SearchResultItem
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonMagenta
import com.example.ui.theme.NeonViolet
import com.example.ui.theme.WarmAmber
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer

/**
 * Unified System-Level Assistant Overlay UI strictly aligned with Reference Image 1 & Reference Image 2:
 *
 * State 1 ([AssistantVisualState.STANDARD_ASSISTANT]):
 * - Pitch-black backdrop
 * - Full-screen rounded neon Border Light (cyan -> royal blue -> violet -> magenta -> soft gold)
 * - Left-aligned dark frosted-glass "Share screen with Live" capsule above bottom bar
 * - Bottom glassmorphic Chat Bar: '+' button, "Ask Mousomi..." input, Mic icon, Rainbow circular button
 *
 * State 2 ([AssistantVisualState.LIVE_ASSISTANT]):
 * - Preserves 100% of State 1 unchanged in fixed positions
 * - Overlays the small floating Draggable Iridescent Smoke Orb + Organic Audio Waveform bottom-right
 *   above the Rainbow button, with drag-to-'X' dismissal cleanly returning to State 1.
 */
@Composable
fun AssistantSessionOverlayUi(
  visualState: AssistantVisualState,
  edgeLightParams: EdgeLightRenderParams,
  reactiveFrame: OrbReactiveFrame,
  inputText: String,
  onInputChanged: (String) -> Unit,
  onSendQuery: (String) -> Unit,
  onMicClick: () -> Unit,
  onLiveButtonClick: () -> Unit,
  onDismissLiveToStandard: () -> Unit,
  onShareScreenWithLive: () -> Unit,
  onStopGeneration: () -> Unit = {},
  onOpenFullApp: () -> Unit = {},
  onOpenScreenSelection: () -> Unit = {},
  onOpenDrawingStudio: () -> Unit = {},
  onOpenPhotoPicker: () -> Unit = {},
  onCloseSession: () -> Unit = {},
  isGenerating: Boolean = false,
  isVoiceListening: Boolean = false,
  voiceRmsNormalized: Float = 0f,
  isDictationSessionActive: Boolean = false,
  isDictationPaused: Boolean = false,
  voiceErrorText: String? = null,
  onStartDictation: () -> Unit = onMicClick,
  onPauseDictation: () -> Unit = {},
  onStopDictation: () -> Unit = {},
  onRetryDictation: () -> Unit = onMicClick,
  isLivePaused: Boolean = false,
  isLiveMuted: Boolean = false,
  isScreenShareActive: Boolean = false,
  userTranscript: String = "",
  assistantResponseText: String = "",
  statusBannerText: String? = null,
  pendingPhoneAction: PendingPhoneAction? = null,
  onConfirmPhoneAction: (PendingPhoneAction) -> Unit = {},
  onDismissPhoneAction: () -> Unit = {},
  onSelectPhoneCandidate: (ResolvedContact) -> Unit = {},
  pendingSocialAction: PendingSocialAction? = null,
  onConfirmSocialAction: (PendingSocialAction) -> Unit = {},
  onDismissSocialAction: () -> Unit = {},
  onSelectSocialCandidate: (ResolvedContact) -> Unit = {},
  pendingAccessibilityAction: AccessibilityActionResult? = null,
  onConfirmAccessibilityAction: (AccessibilityActionResult) -> Unit = {},
  onDismissAccessibilityAction: () -> Unit = {},
  isDrawingMode: Boolean = false,
  drawingToolMode: SelectionToolMode = SelectionToolMode.SMART_LOOP,
  activeDrawingPoints: List<NormPoint> = emptyList(),
  snappedDrawingResult: SelectionGeometryResult? = null,
  confirmedSelectionBox: NormBoundingBox? = null,
  selectionGeometryEngine: SelectionGeometryEngine? = null,
  onToggleDrawingMode: () -> Unit = onOpenScreenSelection,
  onSelectDrawingTool: (SelectionToolMode) -> Unit = {},
  onDrawingStrokeStart: (NormPoint) -> Unit = {},
  onDrawingStrokeMove: (NormPoint) -> Unit = {},
  onDrawingStrokeEnd: () -> Unit = {},
  onDrawingHandleDrag: (CropHandle, Float, Float) -> Unit = { _, _, _ -> },
  onConfirmDrawingSelection: () -> Unit = {},
  onRedrawDrawingSelection: () -> Unit = {},
  onCancelDrawingSelection: () -> Unit = {},
  screenRecordingState: ScreenRecordingUiState = ScreenRecordingUiState(),
  onConfirmScreenRecording: () -> Unit = {},
  onStopScreenRecording: () -> Unit = {},
  onCancelScreenRecording: () -> Unit = {},
  onDismissScreenRecordingCard: () -> Unit = {},
  pendingAttachments: List<FloatingAttachmentItem> = emptyList(),
  onRemoveAttachment: (String) -> Unit = {},
  onPreviewAttachment: (FloatingAttachmentItem) -> Unit = {},
  onReplaceAttachment: () -> Unit = {},
  surfaceState: AssistantSurfaceState =
    if (isDrawingMode) AssistantSurfaceState.DRAWING else AssistantSurfaceState.EXPANDED,
  orbXFraction: Float = 0.86f,
  orbYFraction: Float = 0.70f,
  onOrbPositionChanged: (Float, Float) -> Unit = { _, _ -> },
  onCollapseToOrb: () -> Unit = onCloseSession,
  onExpandFromOrb: () -> Unit = {},
  onOrbTouchableRegionsChanged: (AndroidRect, AndroidRect) -> Unit = { _, _ -> },
  onOrbDragStateChanged: (Boolean) -> Unit = {},
  isDeepSearchEnabled: Boolean = false,
  onToggleDeepSearch: () -> Unit = {},
  onOpenVideoPicker: () -> Unit = {},
  onEditSelectionImage: () -> Unit = {},
  onRunSoundFix: () -> Unit = {},
  responseSources: List<SearchResultItem> = emptyList(),
  modifier: Modifier = Modifier,
) {
  if (surfaceState == AssistantSurfaceState.CLOSED) return

  if (surfaceState == AssistantSurfaceState.COLLAPSED_ORB) {
    Box(
      modifier =
        modifier
          .fillMaxSize()
          .background(Color.Transparent)
          .testTag("system_assistant_collapsed_root")
    ) {
      if (visualState == AssistantVisualState.LIVE_ASSISTANT) {
        EdgeLightPerimeterOverlay(params = edgeLightParams)
      }
      CollapsedFloatingOrbStage(
        reactiveFrame = reactiveFrame,
        isLiveVoiceActive = visualState == AssistantVisualState.LIVE_ASSISTANT || isVoiceListening,
        isPaused = isLivePaused || isDictationPaused,
        isMuted = isLiveMuted,
        reducedMotion = false,
        xFraction = orbXFraction,
        yFraction = orbYFraction,
        onPositionChanged = onOrbPositionChanged,
        onExpandAssistant = onExpandFromOrb,
        onCloseAssistant = onCloseSession,
        onTouchableRegionsChanged = onOrbTouchableRegionsChanged,
        onDragStateChanged = onOrbDragStateChanged,
      )
    }
    return
  }

  var isPlusMenuOpen by remember { mutableStateOf(false) }
  var enlargedPreviewItem by remember { mutableStateOf<FloatingAttachmentItem?>(null) }
  val bottomInsets = WindowInsets.navigationBars.union(WindowInsets.ime)
  val resolvedEngine =
    remember(selectionGeometryEngine) {
      selectionGeometryEngine
        ?: SelectionGeometryEngine(
          freehandProcessor = FreehandPathProcessor(),
          circleProcessor = CircleSelectionProcessor(),
          rectangleProcessor = RectangleSelectionProcessor(),
        )
    }
  val effectiveDrawing = isDrawingMode || surfaceState == AssistantSurfaceState.DRAWING
  val isSelectionOverlayBlockingDismiss =
    effectiveDrawing || snappedDrawingResult != null || confirmedSelectionBox != null

  Box(
    modifier =
      modifier
        .fillMaxSize()
        .background(Color.Transparent)
        .testTag("system_assistant_root")
  ) {
    // Tapping empty space outside the expanded Assistant UI collapses to the compact Floating Orb
    // (NEVER closes the session or interrupts Live Audio). Strictly disabled during Drawing/Selection.
    if (!isSelectionOverlayBlockingDismiss && surfaceState == AssistantSurfaceState.EXPANDED) {
      Box(
        modifier =
          Modifier
            .fillMaxSize()
            .clickable(
              interactionSource = remember { MutableInteractionSource() },
              indication = null,
              onClick = onCollapseToOrb,
            )
            .testTag("assistant_outside_dismiss_scrim")
      )
    }

    // Subtle bottom atmospheric scrim so wallpaper/apps remain visible through Liquid Glass UI
    if (!effectiveDrawing) {
      Box(
        modifier =
          Modifier
            .align(Alignment.BottomCenter)
            .fillMaxWidth()
            .height(220.dp)
            .background(
              Brush.verticalGradient(
                colors =
                  listOf(
                    Color.Transparent,
                    Color(0xFF070B14).copy(alpha = 0.18f),
                    Color(0xFF050811).copy(alpha = 0.42f),
                  )
              )
            )
      )
    }

    // Passive neon highlight for an already confirmed selection box (keeps underlying touch separation)
    if (!isDrawingMode && confirmedSelectionBox != null) {
      val paint =
        remember {
          Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            isDither = true
            strokeJoin = Paint.Join.ROUND
            strokeCap = Paint.Cap.ROUND
          }
        }
      val shaderMatrix = remember { android.graphics.Matrix() }
      val nativeRect = remember { RectF() }
      Canvas(
        modifier =
          Modifier
            .fillMaxSize()
            .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
            .testTag("assistant_confirmed_selection_box")
      ) {
        val w = size.width
        val h = size.height
        if (w > 8f && h > 8f) {
          val rect =
            Rect(
              left = (confirmedSelectionBox.left * w).coerceIn(0f, w - 4f),
              top = (confirmedSelectionBox.top * h).coerceIn(0f, h - 4f),
              right = (confirmedSelectionBox.right * w).coerceIn((confirmedSelectionBox.left * w) + 4f, w),
              bottom = (confirmedSelectionBox.bottom * h).coerceIn((confirmedSelectionBox.top * h) + 4f, h),
            )
          val cornerPx = (minOf(rect.width, rect.height) * 0.1f).coerceIn(14f * density, 26f * density)
          drawRect(color = Color.Black.copy(alpha = 0.34f), size = size)
          drawRoundRect(
            color = Color.Transparent,
            topLeft = rect.topLeft,
            size = rect.size,
            cornerRadius = CornerRadius(cornerPx, cornerPx),
            blendMode = BlendMode.Clear,
          )
          drawNeonSelectionFrame(
            rect = rect,
            cornerRadiusPx = cornerPx,
            sweepAngleDeg = 42f,
            pulseAlpha = 0.96f,
            paint = paint,
            shaderMatrix = shaderMatrix,
            nativeRect = nativeRect,
            showSideResizePills = false,
          )
        }
      }
    }

    // Active isolated inline Drawing / Area Selection layer (captures drawing gestures without dismissing or moving assistant)
    if (effectiveDrawing) {
      SelectionHighlightRenderer(
        toolMode = drawingToolMode,
        activeStrokePoints = activeDrawingPoints,
        snappedResult = snappedDrawingResult,
        geometryEngine = resolvedEngine,
        onStrokeStart = onDrawingStrokeStart,
        onStrokeMove = onDrawingStrokeMove,
        onStrokeEnd = onDrawingStrokeEnd,
        onHandleDrag = onDrawingHandleDrag,
        dimBackgroundAlpha = 0.42f,
      )
    }

    // Full-screen rounded neon perimeter Border Light
    EdgeLightPerimeterOverlay(params = edgeLightParams)

    // App-side neon corner gesture-feedback arcs immediately following successful system swipe invocation
    CornerGestureNeonFeedbackArcs(activationSignal = edgeLightParams.activationSignal)

    val uriHandler = LocalUriHandler.current
    val hasCardContent =
      assistantResponseText.isNotBlank() ||
        userTranscript.isNotBlank() ||
        !statusBannerText.isNullOrBlank() ||
        pendingPhoneAction != null ||
        pendingSocialAction != null ||
        pendingAccessibilityAction != null ||
        screenRecordingState.phase != ScreenRecordingPhase.IDLE ||
        isPlusMenuOpen
    val showCompactThinkingPill =
      isGenerating &&
        assistantResponseText.isBlank() &&
        pendingPhoneAction == null &&
        pendingSocialAction == null &&
        pendingAccessibilityAction == null &&
        screenRecordingState.phase == ScreenRecordingPhase.IDLE &&
        !isPlusMenuOpen &&
        !effectiveDrawing

    val geminiSheetColor = Color(0xFF0C1222).copy(alpha = 0.48f)
    val geminiPillColor = Color(0xFF10182B).copy(alpha = 0.46f)
    val geminiBorderColor = Color.White.copy(alpha = 0.26f)
    val geminiBlueAccent = Color(0xFFA8C7FA)
    val geminiTextPrimary = Color(0xFFF3F6FC)
    val geminiTextMuted = Color(0xFFB8C2D4)

    if (!hasCardContent && !showCompactThinkingPill && !effectiveDrawing && surfaceState == AssistantSurfaceState.EXPANDED) {
      LiquidGlassSurface(
        onClick = onCloseSession,
        shape = CircleShape,
        cornerRadiusDp = 19.dp,
        baseTint = geminiPillColor,
        glowAlpha = 0.40f,
        glowStrokeDp = 2.0.dp,
        glowBlurDp = 8.dp,
        blurRadius = 18.dp,
        modifier =
          Modifier
            .align(Alignment.TopEnd)
            .statusBarsPadding()
            .padding(top = 14.dp, end = 16.dp)
            .size(38.dp)
            .testTag("assistant_explicit_close_pill"),
      ) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
          Icon(
            imageVector = Icons.Rounded.Close,
            contentDescription = "Close assistant",
            tint = geminiTextPrimary,
            modifier = Modifier.size(18.dp),
          )
        }
      }
    }

    // Bottom Dock: Video-Exact Gemini System UI (Minimise Pill + Compact "Just a sec..." / Matte Response Sheet + Ask Gemini Composer)
    Column(
      modifier =
        Modifier
          .align(Alignment.BottomCenter)
          .fillMaxWidth()
          .widthIn(max = 620.dp)
          .windowInsetsPadding(bottomInsets)
          .padding(horizontal = 14.dp, vertical = 12.dp),
      horizontalAlignment = Alignment.Start,
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      // Compact Thinking State matching reference video 00:12: [✨ Minimise] pill above [Just a sec...  (O■)]
      if (showCompactThinkingPill) {
        Column(
          modifier = Modifier.fillMaxWidth(),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          LiquidGlassSurface(
            onClick = onCollapseToOrb,
            shape = CircleShape,
            cornerRadiusDp = 18.dp,
            baseTint = geminiSheetColor,
            glowAlpha = 0.38f,
            glowBlurDp = 8.dp,
            blurRadius = 18.dp,
            modifier = Modifier.testTag("assistant_minimise_pill"),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              GeminiFourPointSparkle(size = 14.dp, animated = true)
              Text(
                text = "Minimise",
                color = geminiTextPrimary,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Medium,
              )
            }
          }

          LiquidGlassSurface(
            shape = RoundedCornerShape(28.dp),
            cornerRadiusDp = 28.dp,
            baseTint = geminiSheetColor,
            glowAlpha = 0.50f,
            glowStrokeDp = 2.8.dp,
            glowBlurDp = 11.dp,
            blurRadius = 22.dp,
            modifier = Modifier.fillMaxWidth().testTag("assistant_just_a_sec_pill"),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 16.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                  text = if (isDeepSearchEnabled) "Deep Searching..." else "Just a sec...",
                  color = geminiTextMuted,
                  fontSize = 15.5.sp,
                  fontWeight = FontWeight.Normal,
                )
                if (userTranscript.isNotBlank()) {
                  Text(
                    text = userTranscript,
                    color = geminiTextPrimary.copy(alpha = 0.72f),
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
              }

              Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(44.dp),
              ) {
                CircularProgressIndicator(
                  color = Color(0xFF4285F4),
                  trackColor = Color.White.copy(alpha = 0.12f),
                  strokeWidth = 2.5.dp,
                  modifier = Modifier.size(42.dp),
                )
                Surface(
                  onClick = onStopGeneration,
                  shape = CircleShape,
                  color = Color(0xFF004A77),
                  modifier = Modifier.size(34.dp).testTag("assistant_stop_button"),
                ) {
                  Box(contentAlignment = Alignment.Center) {
                    Icon(
                      imageVector = Icons.Rounded.Stop,
                      contentDescription = "Stop",
                      tint = Color(0xFFC2E7FF),
                      modifier = Modifier.size(16.dp),
                    )
                  }
                }
              }
            }
          }
        }
      }

      // Expanded Gemini Response / Deep Search Sources / Confirmations / Plus Tools Sheet anchored right above Composer (frames 00:14-00:15)
      AnimatedVisibility(
        visible = hasCardContent && !showCompactThinkingPill && !effectiveDrawing,
        enter = fadeIn() + slideInVertically { it / 6 },
        exit = fadeOut(),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(
          modifier = Modifier.fillMaxWidth(),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          LiquidGlassSurface(
            onClick = onCollapseToOrb,
            shape = CircleShape,
            cornerRadiusDp = 18.dp,
            baseTint = geminiSheetColor,
            glowAlpha = 0.38f,
            glowBlurDp = 8.dp,
            blurRadius = 18.dp,
            modifier = Modifier.testTag("assistant_minimise_pill"),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              GeminiFourPointSparkle(size = 14.dp, animated = isGenerating)
              Text(
                text = "Minimise",
                color = geminiTextPrimary,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Medium,
              )
            }
          }

          LiquidGlassSurface(
            shape = RoundedCornerShape(28.dp),
            cornerRadiusDp = 28.dp,
            baseTint = geminiSheetColor,
            glowAlpha = 0.52f,
            glowStrokeDp = 3.0.dp,
            glowBlurDp = 12.dp,
            blurRadius = 22.dp,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(
              modifier =
                Modifier
                  .fillMaxWidth()
                  .heightIn(max = 360.dp)
                  .verticalScroll(rememberScrollState())
                  .padding(horizontal = 18.dp, vertical = 14.dp),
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
                  GeminiFourPointSparkle(size = 16.dp, animated = isGenerating)
                  Text(
                    text =
                      when {
                        isDeepSearchEnabled -> "Gemini Deep Search"
                        visualState == AssistantVisualState.LIVE_ASSISTANT -> "Gemini Live"
                        else -> "Gemini"
                      },
                    color = geminiBlueAccent,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                  )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                  IconButton(
                    onClick = onOpenFullApp,
                    modifier = Modifier.size(34.dp).testTag("assistant_open_app_button"),
                  ) {
                    Icon(
                      imageVector = Icons.Outlined.OpenInNew,
                      contentDescription = "Open full Mousomi app",
                      tint = geminiTextMuted,
                      modifier = Modifier.size(18.dp),
                    )
                  }
                  IconButton(
                    onClick = onCloseSession,
                    modifier = Modifier.size(34.dp).testTag("assistant_close_session_button"),
                  ) {
                    Icon(
                      imageVector = Icons.Rounded.Close,
                      contentDescription = "Close assistant",
                      tint = geminiTextMuted,
                      modifier = Modifier.size(18.dp),
                    )
                  }
                }
              }

              if (!statusBannerText.isNullOrBlank()) {
                Text(
                  text = statusBannerText,
                  color = WarmAmber,
                  fontSize = 12.5.sp,
                )
              }

              if (userTranscript.isNotBlank()) {
                Text(
                  text = "\"$userTranscript\"",
                  color = geminiTextMuted,
                  fontSize = 13.sp,
                )
              }

              if (assistantResponseText.isNotBlank()) {
                MarkdownMessageContent(
                  markdown = assistantResponseText,
                  textColor = geminiTextPrimary,
                  modifier = Modifier.fillMaxWidth().testTag("assistant_response_markdown"),
                )
              }

              if (responseSources.isNotEmpty()) {
                Column(
                  modifier = Modifier.fillMaxWidth().testTag("assistant_sources_strip"),
                  verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                  Text(
                    text = "Sources (${responseSources.size})",
                    color = geminiBlueAccent,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                  )
                  Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                  ) {
                    responseSources.take(6).forEach { src ->
                      Surface(
                        onClick = { runCatching { uriHandler.openUri(src.url) } },
                        shape = RoundedCornerShape(14.dp),
                        color = geminiPillColor,
                        border = BorderStroke(1.dp, geminiBorderColor),
                      ) {
                        Row(
                          modifier = Modifier.widthIn(min = 148.dp, max = 228.dp).padding(10.dp),
                          verticalAlignment = Alignment.CenterVertically,
                          horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                          SourceLogoSticker(
                            domainOrUrl = src.sourceDomain.ifBlank { src.url },
                            faviconUrl = src.faviconUrl,
                            publisher = src.publisher,
                            size = 24.dp,
                            roundedCorner = true,
                          )
                          Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                          ) {
                            Text(
                              text = src.title.ifBlank { src.sourceDomain },
                              color = geminiTextPrimary,
                              fontSize = 11.5.sp,
                              fontWeight = FontWeight.Medium,
                              maxLines = 1,
                              overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                              text = src.sourceDomain.ifBlank { src.publisher },
                              color = geminiBlueAccent,
                              fontSize = 10.5.sp,
                              maxLines = 1,
                              overflow = TextOverflow.Ellipsis,
                            )
                          }
                        }
                      }
                    }
                  }
                }
              }

              if (isPlusMenuOpen) {
                Row(
                  modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  AssistantQuickToolChip(
                    icon = Icons.Outlined.CenterFocusWeak,
                    label = "Select Screen",
                    onClick = {
                      isPlusMenuOpen = false
                      onOpenScreenSelection()
                    },
                  )
                  AssistantQuickToolChip(
                    icon = Icons.Outlined.VideoLibrary,
                    label = "Video",
                    onClick = {
                      isPlusMenuOpen = false
                      onOpenVideoPicker()
                    },
                    modifier = Modifier.testTag("assistant_tool_video"),
                  )
                  AssistantQuickToolChip(
                    icon = Icons.Outlined.PhotoLibrary,
                    label = "Photos",
                    onClick = {
                      isPlusMenuOpen = false
                      onOpenPhotoPicker()
                    },
                  )
                  AssistantQuickToolChip(
                    icon = Icons.Outlined.TravelExplore,
                    label = if (isDeepSearchEnabled) "Deep Search ON" else "Deep Search",
                    selected = isDeepSearchEnabled,
                    onClick = {
                      isPlusMenuOpen = false
                      onToggleDeepSearch()
                    },
                    modifier = Modifier.testTag("assistant_tool_deep_search"),
                  )
                  AssistantQuickToolChip(
                    icon = Icons.Outlined.Brush,
                    label = "Draw",
                    onClick = {
                      isPlusMenuOpen = false
                      onOpenDrawingStudio()
                    },
                  )
                  AssistantQuickToolChip(
                    icon = Icons.Outlined.GraphicEq,
                    label = "Sound Fix",
                    onClick = {
                      isPlusMenuOpen = false
                      onRunSoundFix()
                    },
                    modifier = Modifier.testTag("assistant_tool_sound_fix"),
                  )
                }
              }

              if (pendingPhoneAction != null) {
                Surface(
                  shape = RoundedCornerShape(16.dp),
                  color = geminiPillColor,
                  border = BorderStroke(1.dp, geminiBlueAccent.copy(alpha = 0.4f)),
                ) {
                  Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                      Icon(Icons.Outlined.Phone, contentDescription = null, tint = geminiBlueAccent, modifier = Modifier.size(16.dp))
                      Text(pendingPhoneAction.type.title, color = geminiTextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    }
                    Text(pendingPhoneAction.summary, color = geminiTextPrimary.copy(alpha = 0.85f), fontSize = 12.5.sp)
                    if (pendingPhoneAction.candidateContacts.isNotEmpty()) {
                      Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        pendingPhoneAction.candidateContacts.take(5).forEach { candidate ->
                          OutlinedButton(
                            onClick = { onSelectPhoneCandidate(candidate) },
                            border = BorderStroke(1.dp, geminiBlueAccent.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth(),
                          ) {
                            Text(
                              text = "${candidate.displayName} • ${candidate.phoneNumber}",
                              color = geminiTextPrimary,
                              maxLines = 1,
                              overflow = TextOverflow.Ellipsis,
                              fontSize = 12.sp,
                            )
                          }
                        }
                      }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                      Button(
                        onClick = { onConfirmPhoneAction(pendingPhoneAction) },
                        enabled = !pendingPhoneAction.isContactAmbiguous,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF004A77)),
                      ) { Text("Confirm", color = Color(0xFFC2E7FF)) }
                      OutlinedButton(onClick = onDismissPhoneAction) { Text("Cancel", color = geminiTextPrimary) }
                    }
                  }
                }
              }

              if (pendingSocialAction != null) {
                Surface(
                  shape = RoundedCornerShape(16.dp),
                  color = geminiPillColor,
                  border = BorderStroke(1.dp, geminiBlueAccent.copy(alpha = 0.4f)),
                ) {
                  Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                      text = "Confirm ${pendingSocialAction.platform.displayName}",
                      color = geminiTextPrimary,
                      fontWeight = FontWeight.SemiBold,
                      fontSize = 13.sp,
                    )
                    Text(pendingSocialAction.summary, color = geminiTextPrimary.copy(alpha = 0.85f), fontSize = 12.5.sp)
                    if (pendingSocialAction.noteOrLimitation.isNotBlank()) {
                      Text(
                        text = pendingSocialAction.noteOrLimitation,
                        color = WarmAmber,
                        fontSize = 11.5.sp,
                      )
                    }
                    if (pendingSocialAction.candidateContacts.isNotEmpty()) {
                      Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        pendingSocialAction.candidateContacts.take(5).forEach { candidate ->
                          OutlinedButton(
                            onClick = { onSelectSocialCandidate(candidate) },
                            border = BorderStroke(1.dp, geminiBlueAccent.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth(),
                          ) {
                            Text(
                              text = "${candidate.displayName} • ${candidate.phoneNumber}",
                              color = geminiTextPrimary,
                              maxLines = 1,
                              overflow = TextOverflow.Ellipsis,
                              fontSize = 12.sp,
                            )
                          }
                        }
                      }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                      Button(
                        onClick = { onConfirmSocialAction(pendingSocialAction) },
                        enabled = !pendingSocialAction.isContactAmbiguous,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF004A77)),
                      ) { Text("Open Composer", color = Color(0xFFC2E7FF)) }
                      OutlinedButton(onClick = onDismissSocialAction) { Text("Cancel", color = geminiTextPrimary) }
                    }
                  }
                }
              }

              if (pendingAccessibilityAction != null) {
                Surface(
                  shape = RoundedCornerShape(16.dp),
                  color = geminiPillColor,
                  border = BorderStroke(1.dp, WarmAmber.copy(alpha = 0.65f)),
                ) {
                  Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                      text = pendingAccessibilityAction.statusLabel,
                      color = WarmAmber,
                      fontWeight = FontWeight.SemiBold,
                      fontSize = 13.sp,
                    )
                    Text(
                      text = pendingAccessibilityAction.pendingActionSummary.ifBlank { pendingAccessibilityAction.detail },
                      color = geminiTextPrimary,
                      fontSize = 12.5.sp,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                      Button(
                        onClick = { onConfirmAccessibilityAction(pendingAccessibilityAction) },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF004A77)),
                      ) { Text("Proceed", color = Color(0xFFC2E7FF)) }
                      OutlinedButton(onClick = onDismissAccessibilityAction) { Text("Cancel", color = geminiTextPrimary) }
                    }
                  }
                }
              }

              if (screenRecordingState.phase != ScreenRecordingPhase.IDLE) {
                Surface(
                  shape = RoundedCornerShape(16.dp),
                  color = geminiPillColor,
                  border =
                    BorderStroke(
                      1.dp,
                      if (screenRecordingState.phase == ScreenRecordingPhase.RECORDING) Color(0xFFEF4444)
                      else geminiBlueAccent.copy(alpha = 0.45f),
                    ),
                ) {
                  Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                      modifier = Modifier.fillMaxWidth(),
                      horizontalArrangement = Arrangement.SpaceBetween,
                      verticalAlignment = Alignment.CenterVertically,
                    ) {
                      Text(
                        text =
                          if (screenRecordingState.phase == ScreenRecordingPhase.RECORDING) {
                            "Recording Screen • ${ScreenRecordingManager.formatElapsed(screenRecordingState.elapsedSeconds)}"
                          } else {
                            screenRecordingState.phase.label
                          },
                        color =
                          if (screenRecordingState.phase == ScreenRecordingPhase.RECORDING) Color(0xFFFCA5A5)
                          else geminiTextPrimary,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp,
                      )
                    }
                    screenRecordingState.statusMessage?.takeIf { it.isNotBlank() }?.let { msg ->
                      Text(msg, color = geminiTextPrimary.copy(alpha = 0.85f), fontSize = 12.5.sp)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                      when (screenRecordingState.phase) {
                        ScreenRecordingPhase.AWAITING_CONFIRMATION -> {
                          Button(
                            onClick = onConfirmScreenRecording,
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF004A77)),
                          ) { Text("Confirm", color = Color(0xFFC2E7FF)) }
                          OutlinedButton(onClick = onDismissScreenRecordingCard) {
                            Text("Cancel", color = geminiTextPrimary)
                          }
                        }
                        ScreenRecordingPhase.RECORDING -> {
                          Button(
                            onClick = onStopScreenRecording,
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626)),
                          ) { Text("Stop & Save") }
                          OutlinedButton(onClick = onCancelScreenRecording) {
                            Text("Cancel", color = geminiTextPrimary)
                          }
                        }
                        ScreenRecordingPhase.SAVED,
                        ScreenRecordingPhase.CANCELLED,
                        ScreenRecordingPhase.FAILED -> {
                          OutlinedButton(onClick = onDismissScreenRecordingCard) {
                            Text("Dismiss", color = geminiTextPrimary)
                          }
                        }
                        else -> Unit
                      }
                    }
                  }
                }
              }
            }
          }
        }
      }

      // Compact inline Drawing / Selection controls when Drawing Mode or Confirmed Selection is active
      if (isDrawingMode) {
        Surface(
          shape = RoundedCornerShape(24.dp),
          color = geminiSheetColor,
          border = BorderStroke(1.dp, geminiBorderColor),
          shadowElevation = 12.dp,
          modifier = Modifier.fillMaxWidth().testTag("assistant_drawing_toolbar"),
        ) {
          Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text =
                  if (snappedDrawingResult == null) "Circle or drag around screen area"
                  else "Selection ready • Adjust or Confirm",
                color = geminiTextPrimary,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Medium,
              )
              Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                val isFreehand = drawingToolMode != SelectionToolMode.RECTANGLE
                Surface(
                  onClick = { onSelectDrawingTool(SelectionToolMode.SMART_LOOP) },
                  shape = CircleShape,
                  color = if (isFreehand) Color(0xFF004A77) else Color.White.copy(alpha = 0.08f),
                  border = BorderStroke(1.dp, if (isFreehand) geminiBlueAccent else geminiBorderColor),
                ) {
                  Text(
                    "Outline",
                    color = if (isFreehand) Color(0xFFC2E7FF) else geminiTextPrimary,
                    fontSize = 11.5.sp,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                  )
                }
                Surface(
                  onClick = { onSelectDrawingTool(SelectionToolMode.RECTANGLE) },
                  shape = CircleShape,
                  color = if (!isFreehand) Color(0xFF004A77) else Color.White.copy(alpha = 0.08f),
                  border = BorderStroke(1.dp, if (!isFreehand) geminiBlueAccent else geminiBorderColor),
                ) {
                  Text(
                    "Box",
                    color = if (!isFreehand) Color(0xFFC2E7FF) else geminiTextPrimary,
                    fontSize = 11.5.sp,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                  )
                }
              }
            }
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              OutlinedButton(
                onClick = onCancelDrawingSelection,
                modifier = Modifier.weight(1f).testTag("assistant_drawing_cancel_button"),
              ) {
                Text("Cancel", color = geminiTextPrimary, maxLines = 1)
              }
              OutlinedButton(
                onClick = onRedrawDrawingSelection,
                modifier = Modifier.weight(1f).testTag("assistant_drawing_redraw_button"),
              ) {
                Text("Redraw", color = geminiTextPrimary, maxLines = 1)
              }
              Button(
                onClick = onConfirmDrawingSelection,
                enabled = snappedDrawingResult != null,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFA8C7FA), contentColor = Color(0xFF062E6F)),
                modifier = Modifier.weight(1.1f).testTag("assistant_drawing_confirm_button"),
              ) {
                Text("Confirm", fontWeight = FontWeight.SemiBold, maxLines = 1)
              }
            }
          }
        }
      } else if (confirmedSelectionBox != null) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          // Floating "Edit images" pill matching reference video 00:06-00:09
          Surface(
            onClick = onEditSelectionImage,
            shape = CircleShape,
            color = geminiSheetColor,
            border = BorderStroke(1.dp, geminiBorderColor),
            shadowElevation = 8.dp,
            modifier = Modifier.testTag("assistant_edit_images_pill"),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Icon(
                imageVector = Icons.Outlined.AutoFixHigh,
                contentDescription = "Edit images",
                tint = Color(0xFFFBBF24),
                modifier = Modifier.size(16.dp),
              )
              Text(
                text = "Edit images",
                color = geminiTextPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
              )
            }
          }

          Surface(
            shape = CircleShape,
            color = geminiSheetColor,
            border = BorderStroke(1.dp, geminiBorderColor),
            modifier = Modifier.testTag("assistant_confirmed_selection_chip"),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              Text("Area selected", color = geminiBlueAccent, fontSize = 12.sp, fontWeight = FontWeight.Medium)
              TextButton(
                onClick = onRedrawDrawingSelection,
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 6.dp, vertical = 0.dp),
              ) {
                Text("Redraw", color = geminiTextPrimary, fontSize = 12.sp)
              }
              TextButton(
                onClick = onCancelDrawingSelection,
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 6.dp, vertical = 0.dp),
              ) {
                Text("Cancel", color = geminiTextMuted, fontSize = 12.sp)
              }
            }
          }
        }
      }

      // Video-style left-aligned Liquid Glass pills row above composer (hidden during "Just a sec..." compact pill like 00:12)
      if (!showCompactThinkingPill && !hasCardContent) {
        Row(
          modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          LiquidGlassSurface(
            onClick = onShareScreenWithLive,
            shape = CircleShape,
            cornerRadiusDp = 22.dp,
            baseTint = if (isScreenShareActive) Color(0xFF0E294D).copy(alpha = 0.62f) else geminiPillColor,
            glowAlpha = if (isScreenShareActive) 0.62f else 0.44f,
            glowStrokeDp = 2.4.dp,
            glowBlurDp = 9.dp,
            blurRadius = 18.dp,
            modifier = Modifier.testTag("assistant_share_screen_live_pill"),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 15.dp, vertical = 9.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Icon(
                imageVector = Icons.AutoMirrored.Outlined.ScreenShare,
                contentDescription = null,
                tint = if (isScreenShareActive) Color(0xFF00D9FF) else geminiTextPrimary,
                modifier = Modifier.size(18.dp),
              )
              Text(
                text = if (isScreenShareActive) "Sharing screen with Live" else "Share screen with Live",
                color = geminiTextPrimary,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }

          LiquidGlassSurface(
            onClick = onToggleDeepSearch,
            shape = CircleShape,
            cornerRadiusDp = 22.dp,
            baseTint = if (isDeepSearchEnabled) Color(0xFF004A77).copy(alpha = 0.68f) else geminiPillColor,
            glowAlpha = if (isDeepSearchEnabled) 0.56f else 0.36f,
            glowBlurDp = 8.dp,
            blurRadius = 18.dp,
            modifier = Modifier.testTag("assistant_deep_search_pill"),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 13.dp, vertical = 9.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Icon(
                imageVector = Icons.Outlined.TravelExplore,
                contentDescription = "Deep Search",
                tint = if (isDeepSearchEnabled) Color(0xFFC2E7FF) else geminiTextPrimary,
                modifier = Modifier.size(16.dp),
              )
              Text(
                text = "Deep Search",
                color = if (isDeepSearchEnabled) Color(0xFFC2E7FF) else geminiTextPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
              )
            }
          }

          LiquidGlassSurface(
            onClick = onToggleDrawingMode,
            shape = CircleShape,
            cornerRadiusDp = 22.dp,
            baseTint = if (isDrawingMode) Color(0xFF004A77).copy(alpha = 0.68f) else geminiPillColor,
            glowAlpha = if (isDrawingMode || confirmedSelectionBox != null) 0.56f else 0.36f,
            glowBlurDp = 8.dp,
            blurRadius = 18.dp,
            modifier = Modifier.testTag("assistant_draw_select_pill"),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 13.dp, vertical = 9.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Icon(
                imageVector = Icons.Outlined.Brush,
                contentDescription = "Draw or select screen area",
                tint = if (isDrawingMode || confirmedSelectionBox != null) Color(0xFFC2E7FF) else geminiTextPrimary,
                modifier = Modifier.size(16.dp),
              )
              Text(
                text = if (isDrawingMode) "Drawing..." else "Draw / Select",
                color = if (isDrawingMode || confirmedSelectionBox != null) Color(0xFFC2E7FF) else geminiTextPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
              )
            }
          }

          LiquidGlassSurface(
            onClick = onRunSoundFix,
            shape = CircleShape,
            cornerRadiusDp = 22.dp,
            baseTint = geminiPillColor,
            glowAlpha = 0.38f,
            glowBlurDp = 8.dp,
            blurRadius = 18.dp,
            modifier = Modifier.testTag("assistant_sound_fix_pill"),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 13.dp, vertical = 9.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Icon(
                imageVector = Icons.Outlined.GraphicEq,
                contentDescription = "Sound Fix",
                tint = Color(0xFF00D9FF),
                modifier = Modifier.size(16.dp),
              )
              Text(
                text = "Sound Fix",
                color = geminiTextPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
              )
            }
          }
        }
      }

      // Inline Chat Bar Voice Waveform + Start/Pause/Stop + Error Retry
      AnimatedVisibility(
        visible =
          visualState == AssistantVisualState.STANDARD_ASSISTANT &&
            (isDictationSessionActive || !voiceErrorText.isNullOrBlank()),
        enter = fadeIn(),
        exit = fadeOut(),
      ) {
        ChatBarVoiceWaveformStrip(
          rmsNormalized = voiceRmsNormalized,
          isListening = isVoiceListening && !isDictationPaused,
          isPaused = isDictationPaused,
          errorMessage = voiceErrorText,
          onStartOrResume = onStartDictation,
          onPause = onPauseDictation,
          onStop = onStopDictation,
          onRetry = onRetryDictation,
          modifier = Modifier.fillMaxWidth(),
        )
      }

      // Liquid Glass Capsule Composer matching reference video 00:03-00:24 - hidden during compact "Just a sec..."
      if (!showCompactThinkingPill) {
        LiquidGlassSurface(
          shape = RoundedCornerShape(32.dp),
          cornerRadiusDp = 32.dp,
          baseTint = geminiSheetColor,
          glowAlpha = 0.56f,
          glowStrokeDp = 3.2.dp,
          glowBlurDp = 12.dp,
          blurRadius = 22.dp,
          borderWidth = 1.2.dp,
          modifier = Modifier.fillMaxWidth().testTag("assistant_bottom_chat_bar"),
        ) {
          Column(
            modifier =
              Modifier
                .fillMaxWidth()
                .padding(start = 8.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            if (isDeepSearchEnabled) {
              Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Surface(
                  onClick = onToggleDeepSearch,
                  shape = CircleShape,
                  color = Color(0xFF004A77).copy(alpha = 0.78f),
                  border = BorderStroke(1.dp, Color(0xFF60A5FA).copy(alpha = 0.5f)),
                  modifier = Modifier.testTag("assistant_active_deep_search_badge"),
                ) {
                  Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                  ) {
                    Icon(
                      imageVector = Icons.Outlined.TravelExplore,
                      contentDescription = null,
                      tint = Color(0xFFC2E7FF),
                      modifier = Modifier.size(14.dp),
                    )
                    Text(
                      text = "Deep Search",
                      color = Color(0xFFC2E7FF),
                      fontSize = 11.5.sp,
                      fontWeight = FontWeight.Medium,
                    )
                  }
                }
              }
            }

            // Optional attached selection / photo / video thumbnails inside composer card (matches frame 00:09!)
            if (pendingAttachments.isNotEmpty()) {
              Row(
                modifier =
                  Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp)
                    .horizontalScroll(rememberScrollState())
                    .testTag("assistant_chat_bar_attachments"),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                pendingAttachments.forEach { att ->
                  Box(
                    modifier =
                      Modifier
                        .size(56.dp)
                        .testTag("assistant_attachment_thumb_${att.id}"),
                  ) {
                    Surface(
                      onClick = {
                        enlargedPreviewItem = att
                        onPreviewAttachment(att)
                      },
                      shape = RoundedCornerShape(12.dp),
                      color = geminiPillColor,
                      border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
                      modifier = Modifier.size(52.dp).align(Alignment.BottomStart),
                    ) {
                      Box(contentAlignment = Alignment.Center) {
                        val model: Any =
                          att.filePath?.takeIf { it.isNotBlank() }?.let { java.io.File(it) } ?: att.uriString
                        coil.compose.AsyncImage(
                          model = model,
                          contentDescription = att.label,
                          contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                          modifier = Modifier.fillMaxSize(),
                        )
                        if (att.isVideo) {
                          Box(
                            modifier =
                              Modifier
                                .fillMaxSize()
                                .background(Color.Black.copy(alpha = 0.35f)),
                            contentAlignment = Alignment.Center,
                          ) {
                            Icon(
                              imageVector = Icons.Outlined.PlayCircle,
                              contentDescription = "Video attachment",
                              tint = Color.White,
                              modifier = Modifier.size(22.dp),
                            )
                          }
                        }
                      }
                    }
                    Surface(
                      onClick = { onRemoveAttachment(att.uriString) },
                      shape = CircleShape,
                      color = Color(0xFF1E1F20),
                      border = BorderStroke(1.dp, Color.White.copy(alpha = 0.35f)),
                      modifier = Modifier.size(20.dp).align(Alignment.TopEnd).testTag("assistant_attachment_remove"),
                    ) {
                      Box(contentAlignment = Alignment.Center) {
                        Icon(
                          imageVector = Icons.Rounded.Close,
                          contentDescription = "Remove attachment",
                          tint = Color.White,
                          modifier = Modifier.size(12.dp),
                        )
                      }
                    }
                  }
                }

                if (pendingAttachments.any { it.isVideo }) {
                  Surface(
                    onClick = {
                      if (!isGenerating) onSendQuery("Analyze this video frame by frame: summarize key events, visible details, and audio/actions.")
                    },
                    shape = CircleShape,
                    color = Color(0xFF004A77).copy(alpha = 0.85f),
                    modifier = Modifier.testTag("assistant_analyze_video_chip"),
                  ) {
                    Text(
                      text = "Analyze Video",
                      color = Color(0xFFC2E7FF),
                      fontSize = 12.sp,
                      fontWeight = FontWeight.Medium,
                      modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                    )
                  }
                }
              }
            }

            // Video-Exact Single-Row Liquid Glass Capsule: [+]  ✦ Ask Gemini   [(Mic)] [(Live)]
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              IconButton(
                onClick = { isPlusMenuOpen = !isPlusMenuOpen },
                modifier = Modifier.minimumInteractiveComponentSize().testTag("assistant_plus_button"),
              ) {
                Icon(
                  imageVector = Icons.Rounded.Add,
                  contentDescription = "Tools & attachments",
                  tint = geminiTextPrimary,
                  modifier = Modifier.size(24.dp),
                )
              }

              GeminiFourPointSparkle(
                size = 16.dp,
                animated = isGenerating,
                modifier = Modifier.padding(end = 7.dp),
              )

              Box(
                modifier = Modifier.weight(1f).padding(vertical = 8.dp),
                contentAlignment = Alignment.CenterStart,
              ) {
                if (inputText.isEmpty()) {
                  Text(
                    text =
                      when {
                        isDeepSearchEnabled -> "Deep Search with Gemini..."
                        pendingAttachments.any { it.isVideo } -> "Ask Gemini about this video..."
                        else -> "Ask Gemini"
                      },
                    color = geminiTextMuted,
                    fontSize = 16.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
                BasicTextField(
                  value = inputText,
                  onValueChange = onInputChanged,
                  textStyle = TextStyle(color = geminiTextPrimary, fontSize = 16.sp),
                  cursorBrush = SolidColor(geminiBlueAccent),
                  maxLines = 4,
                  keyboardOptions =
                    KeyboardOptions(
                      capitalization = KeyboardCapitalization.Sentences,
                      imeAction = ImeAction.Send,
                    ),
                  keyboardActions =
                    KeyboardActions(
                      onSend = {
                        val trimmed = inputText.trim()
                        if ((trimmed.isNotEmpty() || pendingAttachments.isNotEmpty()) && !isGenerating) {
                          onSendQuery(trimmed)
                        }
                      }
                    ),
                  modifier = Modifier.fillMaxWidth().testTag("assistant_text_input"),
                )
              }

              Spacer(modifier = Modifier.width(4.dp))

              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                // Glowing blue frosted circular Mic button matching video 00:04-00:24
                IconButton(
                  onClick = onMicClick,
                  modifier = Modifier.minimumInteractiveComponentSize().testTag("assistant_mic_button"),
                ) {
                  Box(
                    modifier =
                      Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(
                          brush =
                            when {
                              isLiveMuted ->
                                Brush.radialGradient(
                                  listOf(WarmAmber.copy(alpha = 0.28f), WarmAmber.copy(alpha = 0.14f))
                                )
                              isVoiceListening ->
                                Brush.radialGradient(
                                  listOf(Color(0xFF287BFF).copy(alpha = 0.86f), Color(0xFF00D9FF).copy(alpha = 0.34f))
                                )
                              else ->
                                Brush.radialGradient(
                                  listOf(Color(0xFF287BFF).copy(alpha = 0.56f), Color(0xFF172C5C).copy(alpha = 0.45f))
                                )
                            }
                        )
                        .border(
                          width = 1.2.dp,
                          brush =
                            Brush.linearGradient(
                              listOf(Color(0xFF00D9FF).copy(alpha = 0.78f), Color(0xFF4285F4).copy(alpha = 0.65f))
                            ),
                          shape = CircleShape,
                        ),
                    contentAlignment = Alignment.Center,
                  ) {
                    Icon(
                      imageVector = if (isLiveMuted) Icons.Outlined.MicOff else Icons.Outlined.Mic,
                      contentDescription = "Voice dictation",
                      tint = if (isLiveMuted) WarmAmber else Color.White,
                      modifier = Modifier.size(20.dp),
                    )
                  }
                }

                AnimatedContent(
                  targetState =
                    when {
                      isGenerating -> 2
                      inputText.isNotBlank() || pendingAttachments.isNotEmpty() -> 1
                      else -> 0
                    },
                  label = "assistant_right_button",
                ) { mode ->
                  when (mode) {
                    2 ->
                      Surface(
                        onClick = onStopGeneration,
                        shape = CircleShape,
                        color = Color(0xFF004A77).copy(alpha = 0.85f),
                        border = BorderStroke(1.dp, Color(0xFF60A5FA).copy(alpha = 0.55f)),
                        modifier = Modifier.size(40.dp).testTag("assistant_stop_button"),
                      ) {
                        Box(contentAlignment = Alignment.Center) {
                          Icon(
                            imageVector = Icons.Rounded.Stop,
                            contentDescription = "Stop",
                            tint = Color(0xFFC2E7FF),
                            modifier = Modifier.size(18.dp),
                          )
                        }
                      }
                    1 ->
                      Surface(
                        onClick = { onSendQuery(inputText.trim()) },
                        shape = CircleShape,
                        color = Color(0xFF4285F4),
                        modifier = Modifier.size(40.dp).testTag("assistant_send_button"),
                      ) {
                        Box(contentAlignment = Alignment.Center) {
                          Icon(
                            imageVector = Icons.Rounded.ArrowUpward,
                            contentDescription = "Send",
                            tint = Color.White,
                            modifier = Modifier.size(20.dp),
                          )
                        }
                      }
                    else ->
                      Surface(
                        onClick = onLiveButtonClick,
                        shape = CircleShape,
                        color =
                          if (visualState == AssistantVisualState.LIVE_ASSISTANT) {
                            Color(0xFF287BFF).copy(alpha = 0.75f)
                          } else {
                            Color.White.copy(alpha = 0.12f)
                          },
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.28f)),
                        modifier = Modifier.size(40.dp).testTag("assistant_live_button"),
                      ) {
                        Box(contentAlignment = Alignment.Center) {
                          GeminiLiveWaveformIcon(
                            tint = Color.White,
                            size = 20.dp,
                          )
                        }
                      }
                  }
                }
              }
            }
          }
        }
      }
    }

    // State 2 Overlay: Small Draggable Iridescent Smoke Orb + Organic Audio Waveform above it
    if (visualState == AssistantVisualState.LIVE_ASSISTANT &&
      !effectiveDrawing &&
      surfaceState == AssistantSurfaceState.EXPANDED
    ) {
      DraggableLiveOrbStage(
        reactiveFrame = reactiveFrame,
        isPaused = isLivePaused,
        isMuted = isLiveMuted,
        reducedMotion = false,
        onOrbTap = onMicClick,
        onDismissLive = onDismissLiveToStandard,
        persistedXFraction = orbXFraction,
        persistedYFraction = orbYFraction,
        onPositionChanged = onOrbPositionChanged,
        onDragStateChanged = onOrbDragStateChanged,
        modifier = Modifier.windowInsetsPadding(bottomInsets),
      )
    }

    enlargedPreviewItem?.let { previewItem ->
      androidx.compose.material3.AlertDialog(
        onDismissRequest = { enlargedPreviewItem = null },
        title = { Text(previewItem.label) },
        text = {
          val model: Any =
            previewItem.filePath?.takeIf { it.isNotBlank() }?.let { java.io.File(it) }
              ?: previewItem.uriString
          coil.compose.AsyncImage(
            model = model,
            contentDescription = previewItem.label,
            contentScale = androidx.compose.ui.layout.ContentScale.Fit,
            modifier =
              Modifier
                .fillMaxWidth()
                .heightIn(max = 320.dp)
                .clip(RoundedCornerShape(12.dp)),
          )
        },
        confirmButton = {
          TextButton(onClick = { enlargedPreviewItem = null }) { Text("Done") }
        },
        dismissButton = {
          TextButton(
            onClick = {
              enlargedPreviewItem = null
              onRemoveAttachment(previewItem.uriString)
            }
          ) { Text("Remove") }
        },
      )
    }
  }
}

@Composable
private fun AssistantQuickToolChip(
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  label: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  selected: Boolean = false,
) {
  Surface(
    onClick = onClick,
    shape = RoundedCornerShape(16.dp),
    color = if (selected) Color(0xFF004A77) else Color(0xFF282A2C),
    border = BorderStroke(1.dp, if (selected) Color(0xFFA8C7FA) else Color.White.copy(alpha = 0.12f)),
    modifier = modifier.widthIn(min = 84.dp),
  ) {
    Column(
      modifier = Modifier.padding(vertical = 10.dp, horizontal = 12.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      Icon(
        imageVector = icon,
        contentDescription = label,
        tint = if (selected) Color(0xFFC2E7FF) else Color(0xFFA8C7FA),
        modifier = Modifier.size(18.dp),
      )
      Text(
        text = label,
        color = Color(0xFFE3E3E3),
        fontSize = 11.5.sp,
        maxLines = 1,
      )
    }
  }
}

/**
 * App-side curved neon gesture-feedback indicator rendered inside Mousomi's Assistant Session
 * immediately after successful bottom-corner swipe invocation.
 *
 * Note: Android/Samsung SystemUI owns the pre-invocation white corner handle drawn over other apps;
 * this indicator provides matching native-style rounded neon feedback inside Mousomi's session
 * window without altering the phone-edge Border Light or system navigation bar.
 */
@Composable
private fun CornerGestureNeonFeedbackArcs(
  activationSignal: EdgeActivationSignal,
  modifier: Modifier = Modifier,
) {
  if (activationSignal.token <= 0L || activationSignal.edge == EdgeActivationEdge.NONE) return

  val progress = remember { Animatable(0f) }
  LaunchedEffect(activationSignal.token) {
    progress.snapTo(0f)
    progress.animateTo(
      targetValue = 1f,
      animationSpec = tween(durationMillis = 540, easing = FastOutSlowInEasing),
    )
  }

  val p = progress.value
  if (p >= 0.995f) return

  val localView = LocalView.current
  val density = LocalDensity.current.density
  val orientation = androidx.compose.ui.platform.LocalConfiguration.current.orientation
  val cornerRadii =
    remember(density, activationSignal.token, orientation) {
      val fallback = 34f * density
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val insets = localView.rootWindowInsets
        val bl = insets?.getRoundedCorner(RoundedCorner.POSITION_BOTTOM_LEFT)?.radius?.toFloat()?.takeIf { it > 4f } ?: fallback
        val br = insets?.getRoundedCorner(RoundedCorner.POSITION_BOTTOM_RIGHT)?.radius?.toFloat()?.takeIf { it > 4f } ?: fallback
        bl to br
      } else {
        fallback to fallback
      }
    }

  val paint =
    remember {
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
      }
    }
  val blurFilter = remember(density) { BlurMaskFilter((7f * density).coerceAtLeast(4f), BlurMaskFilter.Blur.NORMAL) }
  val fullPath = remember { Path() }
  val segmentPath = remember { Path() }
  val pathMeasure = remember { PathMeasure() }
  val arcRect = remember { RectF() }
  val shaderMatrix = remember { android.graphics.Matrix() }
  var cachedLeftShader by remember { mutableStateOf<LinearGradient?>(null) }
  var cachedRightShader by remember { mutableStateOf<LinearGradient?>(null) }
  var cachedShaderW by remember { mutableStateOf(-1f) }
  var cachedShaderH by remember { mutableStateOf(-1f) }

  // Smooth fade-in then graceful fade-out as the session settles
  val fadeAlpha =
    when {
      p < 0.14f -> (p / 0.14f).coerceIn(0f, 1f)
      p > 0.58f -> (1f - (p - 0.58f) / 0.42f).coerceIn(0f, 1f)
      else -> 1f
    }
  val sweepReveal = (0.28f + (p / 0.55f).coerceIn(0f, 1f) * 0.72f).coerceIn(0.28f, 1f)
  val liftOffsetDp = p * 10f

  Canvas(
    modifier =
      modifier
        .fillMaxSize()
        .testTag("corner_gesture_neon_indicator")
  ) {
    val w = size.width
    val h = size.height
    if (w < 40f || h < 40f) return@Canvas

    val baseInset = 10f * this.density
    val liftPx = liftOffsetDp * this.density
    val inset = baseInset + liftPx * 0.25f
    val coreWidth = 3.5f * this.density
    val glowWidth = 9.5f * this.density
    val sideRun = 38f * this.density
    val bottomRun = 28f * this.density
    val maxCornerBand = 56f * this.density + sideRun + bottomRun

    if (cachedLeftShader == null || cachedRightShader == null || cachedShaderW != w || cachedShaderH != h) {
      cachedShaderW = w
      cachedShaderH = h
      val colorsLeft =
        intArrayOf(
          0xFFFFFFFF.toInt(), // Crisp Luminous White corner highlight
          0xFF22D3EE.toInt(), // Cyan
          0xFF3B82F6.toInt(), // Electric Blue
          0xFF8B5CF6.toInt(), // Violet
          0xFFEC4899.toInt(), // Magenta
          0xFFFDE68A.toInt(), // Subtle Soft-Gold highlight
        )
      val colorsRight =
        intArrayOf(
          0xFFFDE68A.toInt(), // Subtle Soft-Gold highlight
          0xFFEC4899.toInt(), // Magenta
          0xFF8B5CF6.toInt(), // Violet
          0xFF3B82F6.toInt(), // Electric Blue
          0xFF22D3EE.toInt(), // Cyan
          0xFFFFFFFF.toInt(), // Crisp Luminous White corner highlight
        )
      cachedLeftShader =
        LinearGradient(
          baseInset,
          h - baseInset - maxCornerBand,
          baseInset + maxCornerBand,
          h - baseInset,
          colorsLeft,
          null,
          Shader.TileMode.CLAMP,
        )
      cachedRightShader =
        LinearGradient(
          w - baseInset - maxCornerBand,
          h - baseInset,
          w - baseInset,
          h - baseInset - maxCornerBand,
          colorsRight,
          null,
          Shader.TileMode.CLAMP,
        )
    }

    fun drawCornerArc(isLeft: Boolean) {
      val radius = ((if (isLeft) cornerRadii.first else cornerRadii.second) - inset * 0.65f)
        .coerceIn(18f * this.density, 56f * this.density)
      val yBottom = h - inset - (liftPx * 0.35f)

      fullPath.reset()
      if (isLeft) {
        val xLeft = inset
        fullPath.moveTo(xLeft + radius + bottomRun, yBottom)
        fullPath.lineTo(xLeft + radius, yBottom)
        arcRect.set(xLeft, yBottom - 2f * radius, xLeft + 2f * radius, yBottom)
        fullPath.arcTo(arcRect, 90f, 90f, false)
        fullPath.lineTo(xLeft, yBottom - radius - sideRun)
      } else {
        val xRight = w - inset
        fullPath.moveTo(xRight - radius - bottomRun, yBottom)
        fullPath.lineTo(xRight - radius, yBottom)
        arcRect.set(xRight - 2f * radius, yBottom - 2f * radius, xRight, yBottom)
        fullPath.arcTo(arcRect, 90f, -90f, false)
        fullPath.lineTo(xRight, yBottom - radius - sideRun)
      }

      pathMeasure.setPath(fullPath, false)
      val len = pathMeasure.length
      if (len <= 1f) return
      val startD = (len * 0.12f * p).coerceAtMost(len * 0.3f)
      val endD = (startD + len * sweepReveal).coerceAtMost(len)
      segmentPath.reset()
      pathMeasure.getSegment(startD, endD, segmentPath, true)

      val shader = if (isLeft) cachedLeftShader!! else cachedRightShader!!
      shaderMatrix.reset()
      shaderMatrix.setTranslate(0f, -liftPx * 0.35f)
      shader.setLocalMatrix(shaderMatrix)

      drawIntoCanvas { canvas ->
        val nc = canvas.nativeCanvas
        paint.shader = shader

        // Soft outer glow (restrained, not overly bright)
        paint.strokeWidth = glowWidth
        paint.alpha = (fadeAlpha * 0.34f * 255f).toInt().coerceIn(0, 255)
        paint.maskFilter = blurFilter
        nc.drawPath(segmentPath, paint)

        // Crisp rounded neon stroke
        paint.strokeWidth = coreWidth
        paint.alpha = (fadeAlpha * 0.90f * 255f).toInt().coerceIn(0, 255)
        paint.maskFilter = null
        nc.drawPath(segmentPath, paint)
      }
    }

    drawCornerArc(isLeft = true)
    drawCornerArc(isLeft = false)
  }
}
