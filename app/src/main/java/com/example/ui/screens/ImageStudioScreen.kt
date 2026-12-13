package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.RotateRight
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.Brush
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.Collections
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Flip
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material.icons.outlined.Undo
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.ai.image.PollinationsAspectRatio
import com.example.domain.model.BackgroundReplaceStyle
import com.example.domain.model.ImageAdjustmentParams
import com.example.domain.model.ImageEditFeatureType
import com.example.domain.model.ImageGenerationStatus
import com.example.domain.model.NormPoint
import com.example.domain.model.PosterAspectRatio
import com.example.domain.model.PosterFontChoice
import com.example.domain.model.PosterTemplatePreset
import com.example.domain.model.PosterTextLayer
import com.example.ui.components.BeforeAfterImageSlider
import com.example.ui.model.MousomiUiState
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.LocalMousomiColors
import com.example.ui.theme.NeonCyan
import com.example.ui.viewmodel.MousomiViewModel
import java.io.File

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ImageStudioScreen(
  uiState: MousomiUiState,
  viewModel: MousomiViewModel,
  onBack: () -> Unit,
) {
  BackHandler(onBack = onBack)
  val context = LocalContext.current
  val colors = LocalMousomiColors.current
  val studio = uiState.imageStudioState

  val pickSinglePhotoLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
      uri?.let { viewModel.onStudioPickSourcePhoto(it.toString()) }
    }

  val pickBackdropLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
      uri?.let { viewModel.onStudioPickCustomBackdrop(it.toString()) }
    }

  val pickBatchPhotosLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(maxItems = 8)) { uris ->
      if (uris.isNotEmpty()) {
        viewModel.onStudioSetBatchPhotos(uris.map { it.toString() })
      }
    }

  Scaffold(
    topBar = {
      TopAppBar(
        title = {
          Column {
            Text("Creative Image Studio", fontWeight = FontWeight.SemiBold)
            Text(
              text = studio.activeFeature.subtitle,
              style = MaterialTheme.typography.labelSmall,
              color = colors.mutedText,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        },
        navigationIcon = {
          IconButton(
            onClick = onBack,
            modifier = Modifier.testTag("image_studio_back_button"),
          ) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
          }
        },
      )
    },
  ) { innerPadding ->
    Column(
      modifier =
        Modifier
          .fillMaxSize()
          .padding(innerPadding),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Column(
        modifier =
          Modifier
            .widthIn(max = 680.dp)
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        // 8-tool horizontal selector
        Row(
          modifier =
            Modifier
              .fillMaxWidth()
              .horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          ImageEditFeatureType.entries.forEach { feature ->
            FilterChip(
              selected = studio.activeFeature == feature,
              onClick = { viewModel.onSelectStudioFeature(feature) },
              label = { Text(feature.title) },
              modifier = Modifier.testTag("studio_tab_${feature.name}"),
            )
          }
        }

        // Source photo picker strip for photo-based tools
        if (studio.activeFeature != ImageEditFeatureType.TEXT_TO_IMAGE &&
          studio.activeFeature != ImageEditFeatureType.BATCH_MULTI_PHOTO
        ) {
          Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
            shape = RoundedCornerShape(16.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(12.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = if (studio.sourceUriOrPath.isNullOrBlank()) "No source photo selected" else "Source photo ready",
                  style = MaterialTheme.typography.titleSmall,
                  fontWeight = FontWeight.Medium,
                )
                Text(
                  text = studio.sourceUriOrPath?.takeLast(36) ?: "Pick a photo from gallery to edit",
                  style = MaterialTheme.typography.bodySmall,
                  color = colors.mutedText,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
              OutlinedButton(
                onClick = {
                  pickSinglePhotoLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                  )
                },
                modifier = Modifier.testTag("studio_pick_photo_button"),
              ) {
                Icon(Icons.Outlined.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Pick Photo")
              }
            }
          }
        }

        // Active tool controls
        when (studio.activeFeature) {
          ImageEditFeatureType.TEXT_TO_IMAGE -> {
            OutlinedTextField(
              value = studio.promptInput,
              onValueChange = viewModel::onUpdateStudioPrompt,
              label = { Text("Describe the image (English or বাংলা)") },
              placeholder = { Text("A glowing neon rickshaw in rainy Dhaka dusk...") },
              minLines = 3,
              maxLines = 5,
              modifier = Modifier.fillMaxWidth().testTag("studio_prompt_input"),
            )

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              OutlinedButton(
                onClick = viewModel::onEnhanceStudioPrompt,
                enabled = !studio.isEnhancingPrompt && studio.promptInput.isNotBlank(),
                modifier = Modifier.testTag("studio_enhance_prompt_button"),
              ) {
                Icon(Icons.Outlined.AutoFixHigh, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(if (studio.isEnhancingPrompt) "Enhancing..." else "Enhance Prompt")
              }
              Spacer(modifier = Modifier.weight(1f))
              Text("Auto-Enhance", style = MaterialTheme.typography.labelMedium)
              Switch(
                checked = studio.enhancePromptEnabled,
                onCheckedChange = viewModel::onToggleStudioEnhancePrompt,
              )
            }

            Text("Aspect Ratio", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Medium)
            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              PollinationsAspectRatio.entries.forEach { ratio ->
                FilterChip(
                  selected = studio.aspectRatioLabel == ratio.label,
                  onClick = { viewModel.onUpdateStudioAspectRatio(ratio.label) },
                  label = { Text(ratio.label) },
                )
              }
            }

            OutlinedTextField(
              value = studio.seedText,
              onValueChange = viewModel::onUpdateStudioSeed,
              label = { Text("Seed (optional)") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth(),
            )

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Button(
                onClick = { viewModel.onStudioGenerateFluxImage(remix = false) },
                enabled = !studio.isBusy,
                colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue),
                modifier = Modifier.weight(1f).testTag("studio_generate_button"),
              ) {
                Icon(Icons.Outlined.AutoAwesome, contentDescription = null, tint = Color.White)
                Spacer(modifier = Modifier.width(6.dp))
                Text(if (studio.isBusy) "Generating..." else "Generate Image", color = Color.White)
              }
              OutlinedButton(
                onClick = { viewModel.onStudioGenerateFluxImage(remix = true) },
                enabled = !studio.isBusy,
              ) {
                Icon(Icons.Outlined.Refresh, contentDescription = null)
                Spacer(modifier = Modifier.width(4.dp))
                Text("Remix")
              }
            }
          }

          ImageEditFeatureType.PHOTO_ENHANCE -> {
            val adj = studio.adjustments
            StudioSliderRow("Brightness", adj.brightness, -0.8f..0.8f) {
              viewModel.onUpdateStudioAdjustments(adj.copy(brightness = it))
            }
            StudioSliderRow("Contrast", adj.contrast, 0.5f..1.8f) {
              viewModel.onUpdateStudioAdjustments(adj.copy(contrast = it))
            }
            StudioSliderRow("Saturation", adj.saturation, 0f..2f) {
              viewModel.onUpdateStudioAdjustments(adj.copy(saturation = it))
            }
            StudioSliderRow("Warmth", adj.warmth, -0.8f..0.8f) {
              viewModel.onUpdateStudioAdjustments(adj.copy(warmth = it))
            }
            StudioSliderRow("Sharpen", adj.sharpen, 0f..1f) {
              viewModel.onUpdateStudioAdjustments(adj.copy(sharpen = it))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              OutlinedButton(onClick = viewModel::onRotateStudioImage) {
                Icon(Icons.AutoMirrored.Rounded.RotateRight, contentDescription = null)
                Spacer(modifier = Modifier.width(4.dp))
                Text("Rotate 90°")
              }
              OutlinedButton(onClick = viewModel::onFlipStudioImage) {
                Icon(Icons.Outlined.Flip, contentDescription = null)
                Spacer(modifier = Modifier.width(4.dp))
                Text("Flip")
              }
              OutlinedButton(onClick = { viewModel.onUpdateStudioAdjustments(ImageAdjustmentParams()) }) {
                Text("Reset")
              }
            }
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Button(
                onClick = viewModel::onApplyStudioPhotoEnhance,
                enabled = !studio.isBusy,
                modifier = Modifier.weight(1f),
              ) {
                Text("Apply Enhance")
              }
              OutlinedButton(
                onClick = { viewModel.onApplyStudioSketch(charcoalMode = false) },
                enabled = !studio.isBusy,
              ) {
                Text("Pencil Sketch")
              }
              OutlinedButton(
                onClick = { viewModel.onApplyStudioSketch(charcoalMode = true) },
                enabled = !studio.isBusy,
              ) {
                Text("Charcoal")
              }
            }
          }

          ImageEditFeatureType.PORTRAIT_EDIT,
          ImageEditFeatureType.BACKGROUND_REMOVE_REPLACE -> {
            if (studio.activeFeature == ImageEditFeatureType.PORTRAIT_EDIT) {
              StudioSliderRow("Portrait Bokeh", studio.portraitBokehAmount, 0f..24f) {
                viewModel.onUpdateStudioPortraitSettings(it, studio.edgeFeatherPx, studio.backgroundStyle)
              }
            }
            StudioSliderRow("Edge Feather", studio.edgeFeatherPx, 0f..10f) {
              viewModel.onUpdateStudioPortraitSettings(studio.portraitBokehAmount, it, studio.backgroundStyle)
            }
            Text("Backdrop Style", style = MaterialTheme.typography.labelLarge)
            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              BackgroundReplaceStyle.entries.forEach { style ->
                FilterChip(
                  selected = studio.backgroundStyle == style,
                  onClick = {
                    viewModel.onUpdateStudioPortraitSettings(studio.portraitBokehAmount, studio.edgeFeatherPx, style)
                  },
                  label = { Text(style.label) },
                )
              }
            }
            if (studio.backgroundStyle == BackgroundReplaceStyle.CUSTOM_PHOTO) {
              OutlinedButton(
                onClick = {
                  pickBackdropLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                  )
                },
              ) {
                Text("Pick Custom Backdrop")
              }
            }
            Button(
              onClick = viewModel::onApplyStudioPortraitOrBg,
              enabled = !studio.isBusy,
              modifier = Modifier.fillMaxWidth(),
            ) {
              Icon(Icons.Outlined.CleaningServices, contentDescription = null)
              Spacer(modifier = Modifier.width(6.dp))
              Text(
                if (studio.activeFeature == ImageEditFeatureType.PORTRAIT_EDIT) "Apply AI Portrait"
                else "Remove / Replace Background"
              )
            }
          }

          ImageEditFeatureType.OBJECT_REMOVE_REPLACE -> {
            StudioMaskCanvas(
              sourcePath = studio.sourceUriOrPath,
              maskPaths = studio.maskPaths,
              brushRadiusNorm = studio.maskBrushRadiusNorm,
              onAddStroke = viewModel::onAddStudioMaskStroke,
            )
            StudioSliderRow("Brush Size", studio.maskBrushRadiusNorm, 0.02f..0.14f) {
              viewModel.onUpdateStudioBrushRadius(it)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              OutlinedButton(onClick = viewModel::onUndoStudioMaskStroke) {
                Icon(Icons.Outlined.Undo, contentDescription = null)
                Spacer(modifier = Modifier.width(4.dp))
                Text("Undo")
              }
              OutlinedButton(onClick = viewModel::onClearStudioMask) {
                Text("Clear Mask")
              }
            }
            OutlinedTextField(
              value = studio.promptInput,
              onValueChange = viewModel::onUpdateStudioPrompt,
              label = { Text("What should replace the painted area?") },
              placeholder = { Text("Remove object cleanly / replace with flowers") },
              modifier = Modifier.fillMaxWidth(),
            )
            Button(
              onClick = { viewModel.onApplyStudioObjectRemove() },
              enabled = !studio.isBusy && studio.maskPaths.isNotEmpty(),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Icon(Icons.Outlined.Brush, contentDescription = null)
              Spacer(modifier = Modifier.width(6.dp))
              Text("Remove & Reconstruct")
            }
          }

          ImageEditFeatureType.CREATIVE_AI_EDIT -> {
            OutlinedTextField(
              value = studio.promptInput,
              onValueChange = viewModel::onUpdateStudioPrompt,
              label = { Text("Creative AI Edit Instruction") },
              placeholder = { Text("Turn this into golden hour cyberpunk art...") },
              minLines = 2,
              modifier = Modifier.fillMaxWidth(),
            )
            Button(
              onClick = { viewModel.onApplyStudioCreativeEdit() },
              enabled = !studio.isBusy,
              modifier = Modifier.fillMaxWidth(),
            ) {
              Icon(Icons.Outlined.AutoAwesome, contentDescription = null)
              Spacer(modifier = Modifier.width(6.dp))
              Text("Plan & Execute Edit")
            }
            studio.lastEditPlan?.let { plan ->
              Text(
                text = "Plan: ${plan.summary}",
                style = MaterialTheme.typography.bodySmall,
                color = colors.mutedText,
              )
            }
          }

          ImageEditFeatureType.BENGALI_ENGLISH_POSTER -> {
            val spec = studio.posterSpec
            val primaryLayer = spec.layers.firstOrNull() ?: PosterTextLayer(id = "headline", text = "")
            OutlinedTextField(
              value = primaryLayer.text,
              onValueChange = { newText ->
                val updatedLayers =
                  if (spec.layers.isEmpty()) listOf(primaryLayer.copy(text = newText))
                  else listOf(primaryLayer.copy(text = newText)) + spec.layers.drop(1)
                viewModel.onUpdatePosterSpec(spec.copy(layers = updatedLayers))
              },
              label = { Text("Poster Headline (বাংলা / English)") },
              modifier = Modifier.fillMaxWidth(),
            )
            Text("Template", style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              PosterTemplatePreset.entries.forEach { preset ->
                FilterChip(
                  selected = spec.template == preset,
                  onClick = { viewModel.onUpdatePosterSpec(spec.copy(template = preset)) },
                  label = { Text(preset.label) },
                )
              }
            }
            Text("Font", style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              PosterFontChoice.entries.forEach { font ->
                FilterChip(
                  selected = primaryLayer.fontChoice == font,
                  onClick = {
                    val updated = listOf(primaryLayer.copy(fontChoice = font)) + spec.layers.drop(1)
                    viewModel.onUpdatePosterSpec(spec.copy(layers = updated))
                  },
                  label = { Text(font.label) },
                )
              }
            }
            Text("Aspect Ratio", style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              PosterAspectRatio.entries.forEach { ratio ->
                FilterChip(
                  selected = spec.aspectRatio == ratio,
                  onClick = { viewModel.onUpdatePosterSpec(spec.copy(aspectRatio = ratio)) },
                  label = { Text(ratio.label) },
                )
              }
            }
            Button(
              onClick = viewModel::onRenderStudioPoster,
              enabled = !studio.isBusy,
              modifier = Modifier.fillMaxWidth().testTag("studio_render_poster_button"),
            ) {
              Icon(Icons.Outlined.TextFields, contentDescription = null)
              Spacer(modifier = Modifier.width(6.dp))
              Text("Render Crisp Poster")
            }
          }

          ImageEditFeatureType.BATCH_MULTI_PHOTO -> {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              OutlinedButton(
                onClick = {
                  pickBatchPhotosLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                  )
                },
                modifier = Modifier.weight(1f),
              ) {
                Icon(Icons.Outlined.Collections, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text("Pick Photos (${uiState.batchImageItems.size})")
              }
              Button(
                onClick = { viewModel.onStudioStartBatch(ImageEditFeatureType.PHOTO_ENHANCE) },
                enabled = uiState.batchImageItems.isNotEmpty() && !uiState.isBatchRunning,
              ) {
                Text(if (uiState.isBatchRunning) "Running..." else "Run Batch")
              }
            }
            if (uiState.batchImageItems.size >= 2) {
              OutlinedButton(
                onClick = viewModel::onStudioCreateCollage,
                enabled = !studio.isBusy,
                modifier = Modifier.fillMaxWidth(),
              ) {
                Text("Create Grid Collage")
              }
            }
            if (uiState.isBatchRunning) {
              OutlinedButton(onClick = viewModel::onStudioCancelBatch) {
                Text("Cancel Batch")
              }
            }
            uiState.batchImageItems.forEach { item ->
              Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
              ) {
                Row(
                  modifier = Modifier.fillMaxWidth().padding(10.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                  Column(modifier = Modifier.weight(1f)) {
                    Text(item.displayName, fontWeight = FontWeight.Medium)
                    Text(
                      text = item.errorMessage ?: item.status.name,
                      style = MaterialTheme.typography.labelSmall,
                      color = colors.mutedText,
                    )
                  }
                  if (item.status == ImageGenerationStatus.COMPLETED) {
                    OutlinedButton(onClick = { viewModel.onStudioSaveBatchItem(item.itemId) }) {
                      Text("Save")
                    }
                  } else if (item.status == ImageGenerationStatus.FAILED) {
                    OutlinedButton(
                      onClick = {
                        viewModel.onStudioRetryBatchItem(item.itemId, ImageEditFeatureType.PHOTO_ENHANCE)
                      }
                    ) {
                      Text("Retry")
                    }
                  }
                }
              }
            }
          }
        }

        // Status / Error Banner
        if (studio.isBusy) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
            Text(
              text = "Status: ${studio.status?.name ?: "Processing"}",
              style = MaterialTheme.typography.bodySmall,
              color = NeonCyan,
            )
          }
        }
        studio.errorMessage?.takeIf { it.isNotBlank() }?.let { err ->
          Surface(
            color = MaterialTheme.colorScheme.errorContainer,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text(
              text = err,
              color = MaterialTheme.colorScheme.onErrorContainer,
              style = MaterialTheme.typography.bodySmall,
              modifier = Modifier.padding(12.dp),
            )
          }
        }

        // Output Preview & Actions
        studio.outputFilePath?.takeIf { it.isNotBlank() }?.let { outPath ->
          Card(
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(
              modifier = Modifier.padding(12.dp),
              verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              studio.outputSourceBadge?.let { badge ->
                Text(
                  text = badge,
                  style = MaterialTheme.typography.labelSmall,
                  color = NeonCyan,
                )
              }
              val beforePath = studio.beforeFilePath
              if (!beforePath.isNullOrBlank()) {
                BeforeAfterImageSlider(
                  beforePath = beforePath,
                  afterPath = outPath,
                  modifier = Modifier.fillMaxWidth(),
                )
              } else {
                AsyncImage(
                  model = File(outPath),
                  contentDescription = "Studio generated output",
                  contentScale = ContentScale.Fit,
                  modifier =
                    Modifier
                      .fillMaxWidth()
                      .height(260.dp)
                      .clip(RoundedCornerShape(12.dp))
                      .background(Color(0xFF0A0F1E)),
                )
              }
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Button(
                  onClick = viewModel::onSaveStudioOutputToGallery,
                  modifier = Modifier.weight(1f),
                ) {
                  Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                  Spacer(modifier = Modifier.width(4.dp))
                  Text("Save")
                }
                OutlinedButton(
                  onClick = { viewModel.onShareStudioOutput(context) },
                  modifier = Modifier.weight(1f),
                ) {
                  Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                  Spacer(modifier = Modifier.width(4.dp))
                  Text("Share")
                }
                OutlinedButton(
                  onClick = {
                    viewModel.onOpenStudioOutputInChat()
                    onBack()
                  },
                  modifier = Modifier.weight(1f),
                ) {
                  Text("Use in Chat")
                }
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun StudioSliderRow(
  label: String,
  value: Float,
  range: ClosedFloatingPointRange<Float>,
  onValueChange: (Float) -> Unit,
) {
  Column(modifier = Modifier.fillMaxWidth()) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Text(label, style = MaterialTheme.typography.labelMedium)
      Text(String.format("%.2f", value), style = MaterialTheme.typography.labelSmall)
    }
    Slider(
      value = value.coerceIn(range.start, range.endInclusive),
      onValueChange = onValueChange,
      valueRange = range,
    )
  }
}

@Composable
private fun StudioMaskCanvas(
  sourcePath: String?,
  maskPaths: List<List<NormPoint>>,
  brushRadiusNorm: Float,
  onAddStroke: (List<NormPoint>) -> Unit,
) {
  val activeStroke = remember { mutableStateListOf<NormPoint>() }
  Box(
    modifier =
      Modifier
        .fillMaxWidth()
        .height(220.dp)
        .clip(RoundedCornerShape(14.dp))
        .background(Color(0xFF0E1320)),
  ) {
    if (!sourcePath.isNullOrBlank()) {
      AsyncImage(
        model =
          if (sourcePath.startsWith("content://") || sourcePath.startsWith("file://")) sourcePath
          else File(sourcePath),
        contentDescription = "Object removal source photo",
        contentScale = ContentScale.Fit,
        modifier = Modifier.fillMaxSize(),
      )
    }
    Canvas(
      modifier =
        Modifier
          .fillMaxSize()
          .pointerInput(brushRadiusNorm) {
            detectDragGestures(
              onDragStart = { offset ->
                activeStroke.clear()
                activeStroke.add(
                  NormPoint(
                    (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f),
                    (offset.y / size.height.coerceAtLeast(1)).coerceIn(0f, 1f),
                  )
                )
              },
              onDrag = { change, _ ->
                change.consume()
                activeStroke.add(
                  NormPoint(
                    (change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f),
                    (change.position.y / size.height.coerceAtLeast(1)).coerceIn(0f, 1f),
                  )
                )
              },
              onDragEnd = {
                if (activeStroke.isNotEmpty()) {
                  onAddStroke(activeStroke.toList())
                  activeStroke.clear()
                }
              },
              onDragCancel = { activeStroke.clear() },
            )
          }
    ) {
      val strokePx = (brushRadiusNorm * minOf(size.width, size.height)).coerceAtLeast(10f)
      val drawStroke: (List<NormPoint>) -> Unit = { pts ->
        if (pts.size == 1) {
          drawCircle(
            color = NeonCyan.copy(alpha = 0.55f),
            radius = strokePx / 2f,
            center = Offset(pts.first().x * size.width, pts.first().y * size.height),
          )
        } else if (pts.size > 1) {
          val path = Path().apply {
            moveTo(pts.first().x * size.width, pts.first().y * size.height)
            for (i in 1 until pts.size) {
              lineTo(pts[i].x * size.width, pts[i].y * size.height)
            }
          }
          drawPath(
            path = path,
            color = NeonCyan.copy(alpha = 0.55f),
            style = Stroke(width = strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round),
          )
        }
      }
      maskPaths.forEach(drawStroke)
      if (activeStroke.isNotEmpty()) drawStroke(activeStroke)
    }
  }
}
