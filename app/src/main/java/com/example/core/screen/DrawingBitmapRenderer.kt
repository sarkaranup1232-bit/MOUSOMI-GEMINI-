package com.example.core.screen

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.net.Uri
import com.example.core.storage.TempMediaCacheManager
import com.example.domain.model.AnnotationStroke
import com.example.domain.model.DrawingTool
import com.example.domain.model.NormBoundingBox
import java.io.ByteArrayOutputStream
import java.io.File
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Renders [AnnotationStroke]s onto either an existing background image (photo or screen frame)
 * or a crisp high-contrast standalone sketch canvas, exporting a PNG file ready for chat box
 * attachment and multimodal vision analysis.
 */
object DrawingBitmapRenderer {

  private const val MAX_BITMAP_EDGE_PX = 1600
  private const val SKETCH_BASE_WIDTH_PX = 1080
  private const val SKETCH_BG_COLOR = 0xFF0F172A.toInt()
  private const val SKETCH_GRID_COLOR = 0xFF1E293B.toInt()

  fun renderDrawingToFile(
    strokes: List<AnnotationStroke>,
    box: NormBoundingBox,
    tempMediaCacheManager: TempMediaCacheManager,
    backgroundImagePath: String? = null,
    backgroundImageUri: String? = null,
    canvasWidthPx: Int = 0,
    canvasHeightPx: Int = 0,
    context: Context? = null,
  ): File? {
    val activeStrokes = strokes.filter { it.tool != DrawingTool.ERASER && it.points.isNotEmpty() }
    if (activeStrokes.isEmpty()) return null

    val decodedBg = decodeSafeBackgroundBitmap(backgroundImagePath, backgroundImageUri, context)
    if (decodedBg != null) {
      return renderOverBackgroundBitmap(
        source = decodedBg,
        strokes = activeStrokes,
        box = box,
        canvasWidthPx = canvasWidthPx,
        canvasHeightPx = canvasHeightPx,
        tempMediaCacheManager = tempMediaCacheManager,
      )
    }

    return renderStandaloneSketchBitmap(
      strokes = activeStrokes,
      box = box,
      canvasWidthPx = canvasWidthPx,
      canvasHeightPx = canvasHeightPx,
      tempMediaCacheManager = tempMediaCacheManager,
    )
  }

  private fun renderOverBackgroundBitmap(
    source: Bitmap,
    strokes: List<AnnotationStroke>,
    box: NormBoundingBox,
    canvasWidthPx: Int,
    canvasHeightPx: Int,
    tempMediaCacheManager: TempMediaCacheManager,
  ): File? {
    val mutable =
      if (source.isMutable && source.config == Bitmap.Config.ARGB_8888) {
        source
      } else {
        source.copy(Bitmap.Config.ARGB_8888, true).also {
          if (it != source) source.recycle()
        }
      } ?: return null

    val bmpW = mutable.width.toFloat().coerceAtLeast(1f)
    val bmpH = mutable.height.toFloat().coerceAtLeast(1f)
    val canvas = Canvas(mutable)

    // Compute ContentScale.Fit transform if overlay canvas dimensions are known
    val (fitScale, offsetX, offsetY) =
      if (canvasWidthPx > 0 && canvasHeightPx > 0) {
        val cw = canvasWidthPx.toFloat()
        val ch = canvasHeightPx.toFloat()
        val s = min(cw / bmpW, ch / bmpH).coerceAtLeast(0.0001f)
        val ox = (cw - bmpW * s) * 0.5f
        val oy = (ch - bmpH * s) * 0.5f
        Triple(s, ox, oy)
      } else {
        Triple(1f, 0f, 0f)
      }

    val mapPoint: (Float, Float) -> Pair<Float, Float> = { nx, ny ->
      if (canvasWidthPx > 0 && canvasHeightPx > 0) {
        val px = nx * canvasWidthPx
        val py = ny * canvasHeightPx
        val bx = ((px - offsetX) / fitScale).coerceIn(0f, bmpW)
        val by = ((py - offsetY) / fitScale).coerceIn(0f, bmpH)
        bx to by
      } else {
        (nx.coerceIn(0f, 1f) * bmpW) to (ny.coerceIn(0f, 1f) * bmpH)
      }
    }

    val strokeScale =
      if (canvasWidthPx > 0 && canvasHeightPx > 0) {
        (1f / fitScale).coerceIn(0.65f, 3.5f)
      } else {
        (min(bmpW, bmpH) / 900f).coerceIn(0.8f, 2.5f)
      }

    val pureSelectionOnly = strokes.all { it.tool == DrawingTool.SELECTION }
    if (!pureSelectionOnly) {
      strokes.forEach { stroke ->
        drawStrokeOnCanvas(
          canvas = canvas,
          stroke = stroke,
          strokeScale = strokeScale,
          mapPoint = mapPoint,
        )
      }
    }

    val finalBitmap =
      if (pureSelectionOnly && box.isValid()) {
        val (leftPx, topPx) = mapPoint(box.left, box.top)
        val (rightPx, bottomPx) = mapPoint(box.right, box.bottom)
        val mappedBox =
          NormBoundingBox(
            left = (min(leftPx, rightPx) / bmpW).coerceIn(0f, 0.96f),
            top = (min(topPx, bottomPx) / bmpH).coerceIn(0f, 0.96f),
            right = (max(leftPx, rightPx) / bmpW).coerceIn(0.04f, 1f),
            bottom = (max(topPx, bottomPx) / bmpH).coerceIn(0.04f, 1f),
          )
        RegionCropper.cropBitmapToNormBox(mutable, mappedBox)?.also {
          if (it != mutable) mutable.recycle()
        } ?: mutable
      } else {
        mutable
      }

    return compressPngAndRecycle(finalBitmap, prefix = "draw_annotated_", tempMediaCacheManager = tempMediaCacheManager)
  }

  private fun renderStandaloneSketchBitmap(
    strokes: List<AnnotationStroke>,
    box: NormBoundingBox,
    canvasWidthPx: Int,
    canvasHeightPx: Int,
    tempMediaCacheManager: TempMediaCacheManager,
  ): File? {
    val outW = SKETCH_BASE_WIDTH_PX
    val outH =
      if (canvasWidthPx > 0 && canvasHeightPx > 0) {
        (SKETCH_BASE_WIDTH_PX.toFloat() * canvasHeightPx / canvasWidthPx).toInt().coerceIn(720, 1600)
      } else {
        SKETCH_BASE_WIDTH_PX
      }

    val bitmap = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    canvas.drawColor(SKETCH_BG_COLOR)

    // Subtle dark blueprint grid for visual clarity in vision models
    val gridPaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = SKETCH_GRID_COLOR
        strokeWidth = 1.5f
        style = Paint.Style.STROKE
      }
    val step = 90f
    var gx = step
    while (gx < outW) {
      canvas.drawLine(gx, 0f, gx, outH.toFloat(), gridPaint)
      gx += step
    }
    var gy = step
    while (gy < outH) {
      canvas.drawLine(0f, gy, outW.toFloat(), gy, gridPaint)
      gy += step
    }

    val strokeScale =
      if (canvasWidthPx > 0 && canvasHeightPx > 0) {
        (outW.toFloat() / canvasWidthPx.toFloat()).coerceIn(0.9f, 2.8f)
      } else {
        1.25f
      }

    val mapPoint: (Float, Float) -> Pair<Float, Float> = { nx, ny ->
      (nx.coerceIn(0f, 1f) * outW) to (ny.coerceIn(0f, 1f) * outH)
    }

    strokes.forEach { stroke ->
      drawStrokeOnCanvas(
        canvas = canvas,
        stroke = stroke,
        strokeScale = strokeScale,
        mapPoint = mapPoint,
      )
    }

    val finalBitmap =
      if (box.isValid()) {
        val centerX = (box.left + box.right) * 0.5f
        val centerY = (box.top + box.bottom) * 0.5f
        val boxW = (box.right - box.left).coerceAtLeast(0.05f)
        val boxH = (box.bottom - box.top).coerceAtLeast(0.05f)
        val paddedW = max(boxW + 0.20f, 0.52f).coerceAtMost(1f)
        val paddedH = max(boxH + 0.20f, 0.45f).coerceAtMost(1f)
        val left = (centerX - paddedW * 0.5f).coerceIn(0f, 1f - paddedW)
        val top = (centerY - paddedH * 0.5f).coerceIn(0f, 1f - paddedH)
        val right = (left + paddedW).coerceIn(left + 0.1f, 1f)
        val bottom = (top + paddedH).coerceIn(top + 0.1f, 1f)

        val x = floor(left * outW).toInt().coerceIn(0, outW - 2)
        val y = floor(top * outH).toInt().coerceIn(0, outH - 2)
        val w = (ceil(right * outW).toInt() - x).coerceIn(1, outW - x)
        val h = (ceil(bottom * outH).toInt() - y).coerceIn(1, outH - y)
        Bitmap.createBitmap(bitmap, x, y, w, h).also {
          if (it != bitmap) bitmap.recycle()
        }
      } else {
        bitmap
      }

    return compressPngAndRecycle(finalBitmap, prefix = "draw_sketch_", tempMediaCacheManager = tempMediaCacheManager)
  }

  private fun drawStrokeOnCanvas(
    canvas: Canvas,
    stroke: AnnotationStroke,
    strokeScale: Float,
    mapPoint: (Float, Float) -> Pair<Float, Float>,
  ) {
    if (stroke.points.isEmpty()) return
    val baseColor = stroke.colorArgb.toInt()
    val alphaInt = (stroke.alpha.coerceIn(0.1f, 1f) * 255f).toInt().coerceIn(25, 255)
    val scaledWidth = (stroke.strokeWidthPx * strokeScale).coerceIn(3f, 72f)
    val pts = stroke.points.map { mapPoint(it.x, it.y) }
    val first = pts.first()
    val last = pts.last()

    val paint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = baseColor
        alpha = alphaInt
        strokeWidth = scaledWidth
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
      }

    when (stroke.tool) {
      DrawingTool.FREEHAND,
      DrawingTool.HIGHLIGHTER -> {
        if (pts.size == 1) {
          paint.style = Paint.Style.FILL
          canvas.drawCircle(first.first, first.second, scaledWidth * 0.5f, paint)
        } else {
          val path = Path().apply {
            moveTo(first.first, first.second)
            pts.drop(1).forEach { lineTo(it.first, it.second) }
          }
          canvas.drawPath(path, paint)
        }
      }
      DrawingTool.SELECTION -> {
        val left = min(first.first, last.first)
        val top = min(first.second, last.second)
        val right = max(first.first, last.first).coerceAtLeast(left + 16f * strokeScale)
        val bottom = max(first.second, last.second).coerceAtLeast(top + 16f * strokeScale)

        val fillPaint =
          Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = baseColor
            alpha = (0.14f * 255f).toInt()
            style = Paint.Style.FILL
          }
        canvas.drawRect(left, top, right, bottom, fillPaint)

        paint.strokeWidth = (scaledWidth * 0.6f).coerceIn(3f, 12f)
        paint.pathEffect = DashPathEffect(floatArrayOf(18f * strokeScale, 12f * strokeScale), 0f)
        canvas.drawRect(left, top, right, bottom, paint)
      }
      DrawingTool.ARROW -> {
        canvas.drawLine(first.first, first.second, last.first, last.second, paint)
        val angle = atan2((last.second - first.second).toDouble(), (last.first - first.first).toDouble())
        val headLen = (scaledWidth * 2.8f).coerceAtLeast(22f * strokeScale)
        val wing1X = last.first - (headLen * cos(angle - 0.5)).toFloat()
        val wing1Y = last.second - (headLen * sin(angle - 0.5)).toFloat()
        val wing2X = last.first - (headLen * cos(angle + 0.5)).toFloat()
        val wing2Y = last.second - (headLen * sin(angle + 0.5)).toFloat()
        canvas.drawLine(last.first, last.second, wing1X, wing1Y, paint)
        canvas.drawLine(last.first, last.second, wing2X, wing2Y, paint)
      }
      DrawingTool.RECTANGLE -> {
        val left = min(first.first, last.first)
        val top = min(first.second, last.second)
        val right = max(first.first, last.first).coerceAtLeast(left + 8f * strokeScale)
        val bottom = max(first.second, last.second).coerceAtLeast(top + 8f * strokeScale)
        canvas.drawRect(left, top, right, bottom, paint)
      }
      DrawingTool.CIRCLE -> {
        val radius = hypot(last.first - first.first, last.second - first.second).coerceAtLeast(12f * strokeScale)
        canvas.drawCircle(first.first, first.second, radius, paint)
      }
      DrawingTool.POINTER -> {
        val haloPaint =
          Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = baseColor
            alpha = (0.28f * 255f).toInt()
            style = Paint.Style.FILL
          }
        val dotPaint =
          Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = baseColor
            alpha = alphaInt
            style = Paint.Style.FILL
          }
        canvas.drawCircle(first.first, first.second, 34f * strokeScale, haloPaint)
        canvas.drawCircle(first.first, first.second, 14f * strokeScale, dotPaint)
      }
      DrawingTool.TEXT -> {
        if (stroke.textLabel.isNotBlank()) {
          val textPaint =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
              color = baseColor
              alpha = alphaInt
              textSize = (24f * strokeScale).coerceIn(22f, 68f)
              typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
          val textW = textPaint.measureText(stroke.textLabel)
          val fm = textPaint.fontMetrics
          val pad = 10f * strokeScale
          val bgRect =
            RectF(
              first.first - pad,
              first.second - pad,
              first.first + textW + pad,
              first.second + (fm.descent - fm.ascent) + pad,
            )
          val bgPaint =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
              color = 0xCC0A0F1A.toInt()
              style = Paint.Style.FILL
            }
          canvas.drawRoundRect(bgRect, 12f, 12f, bgPaint)
          canvas.drawText(stroke.textLabel, first.first, first.second - fm.ascent, textPaint)
        }
      }
      DrawingTool.ERASER -> Unit
    }
  }

  private fun decodeSafeBackgroundBitmap(
    backgroundImagePath: String?,
    backgroundImageUri: String?,
    context: Context?,
  ): Bitmap? {
    val filePath =
      backgroundImagePath?.takeIf { it.isNotBlank() && File(it).exists() }
        ?: backgroundImageUri
          ?.takeIf { it.startsWith("file://") }
          ?.let { Uri.parse(it).path }
          ?.takeIf { !it.isNullOrBlank() && File(it).exists() }

    if (filePath != null) {
      return decodeSampledFile(filePath)
    }

    if (!backgroundImageUri.isNullOrBlank() && context != null) {
      return runCatching {
        val uri = Uri.parse(backgroundImageUri)
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        val opts =
          BitmapFactory.Options().apply {
            inSampleSize = calculateInSampleSize(bounds.outWidth, bounds.outHeight, MAX_BITMAP_EDGE_PX)
            inPreferredConfig = Bitmap.Config.ARGB_8888
          }
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
      }.getOrNull()
    }

    return null
  }

  private fun decodeSampledFile(path: String): Bitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(path, bounds)
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
    val opts =
      BitmapFactory.Options().apply {
        inSampleSize = calculateInSampleSize(bounds.outWidth, bounds.outHeight, MAX_BITMAP_EDGE_PX)
        inPreferredConfig = Bitmap.Config.ARGB_8888
      }
    return BitmapFactory.decodeFile(path, opts)
  }

  private fun calculateInSampleSize(width: Int, height: Int, maxEdge: Int): Int {
    if (width <= 0 || height <= 0) return 1
    var sampleSize = 1
    var longest = max(width, height)
    while (longest / sampleSize > maxEdge) {
      sampleSize *= 2
    }
    return sampleSize.coerceAtLeast(1)
  }

  private fun compressPngAndRecycle(
    bitmap: Bitmap,
    prefix: String,
    tempMediaCacheManager: TempMediaCacheManager,
  ): File? {
    return try {
      val baos = ByteArrayOutputStream()
      bitmap.compress(Bitmap.CompressFormat.PNG, 100, baos)
      tempMediaCacheManager.saveTempPng(baos.toByteArray(), prefix = prefix)
    } finally {
      if (!bitmap.isRecycled) {
        bitmap.recycle()
      }
    }
  }
}
