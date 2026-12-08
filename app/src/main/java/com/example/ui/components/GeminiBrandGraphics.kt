package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.LocalMousomiColors
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.NeonViolet
import com.example.ui.theme.SparkleCyan
import com.example.ui.theme.SparkleGreen
import com.example.ui.theme.SparkleRed
import com.example.ui.theme.SparkleYellow
import kotlin.math.PI
import kotlin.math.sin

/**
 * Draws the pure-black upper canvas smoothly blooming into a deep navy and royal-blue glow
 * toward the bottom, matching the reference Gemini mobile screen.
 */
@Composable
fun Modifier.geminiBackgroundGlow(): Modifier {
  val colors = LocalMousomiColors.current
  return this.drawBehind {
    drawRect(color = colors.topBackground)
    if (colors.isDark) {
      // Vertical atmospheric transition from upper negative space to bottom glow
      drawRect(
        brush =
          Brush.verticalGradient(
            0.00f to colors.topBackground,
            0.50f to colors.topBackground,
            0.74f to colors.midGlow.copy(alpha = 0.85f),
            0.90f to colors.bottomGlow.copy(alpha = 0.92f),
            1.00f to colors.midGlow,
          )
      )
      // Radial royal-blue focal bloom centered behind the Chat/Task & input dock
      drawRect(
        brush =
          Brush.radialGradient(
            colors =
              listOf(
                colors.bottomGlow.copy(alpha = 0.55f),
                Color.Transparent,
              ),
            center = Offset(size.width * 0.5f, size.height * 0.88f),
            radius = size.width * 0.95f,
          )
      )
    }
  }
}

/**
 * Signature four-point concave sparkle with smooth rounded tips and balanced 4-lobe multicolor gradient
 * (red top lobe, golden-yellow left lobe, emerald bottom lobe, electric-blue/cyan right lobe).
 */
@Composable
fun GeminiFourPointSparkle(
  modifier: Modifier = Modifier,
  size: Dp = 44.dp,
  animated: Boolean = false,
) {
  val transition = rememberInfiniteTransition(label = "sparkle_pulse")
  val rotation by
    transition.animateFloat(
      initialValue = 0f,
      targetValue = if (animated) 360f else 0f,
      animationSpec =
        infiniteRepeatable(
          animation = tween(durationMillis = 8000, easing = LinearEasing),
          repeatMode = RepeatMode.Restart,
        ),
      label = "sparkle_rotation",
    )

  Canvas(modifier = modifier.size(size)) {
    val w = this.size.width
    val h = this.size.height
    val cx = w / 2f
    val cy = h / 2f
    val r = minOf(w, h) * 0.46f
    val waist = r * 0.24f

    val starPath =
      Path().apply {
        moveTo(cx, cy - r)
        cubicTo(
          cx + waist * 0.45f,
          cy - waist,
          cx + waist,
          cy - waist * 0.45f,
          cx + r,
          cy,
        )
        cubicTo(
          cx + waist,
          cy + waist * 0.45f,
          cx + waist * 0.45f,
          cy + waist,
          cx,
          cy + r,
        )
        cubicTo(
          cx - waist * 0.45f,
          cy + waist,
          cx - waist,
          cy + waist * 0.45f,
          cx - r,
          cy,
        )
        cubicTo(
          cx - waist,
          cy - waist * 0.45f,
          cx - waist * 0.45f,
          cy - waist,
          cx,
          cy - r,
        )
        close()
      }

    rotate(degrees = if (animated) rotation else 0f, pivot = Offset(cx, cy)) {
      // Primary vivid royal-blue to cyan right-center base
      drawPath(
        path = starPath,
        brush =
          Brush.linearGradient(
            colors = listOf(ElectricBlue, Color(0xFF3B82F6), SparkleCyan),
            start = Offset(cx - r * 0.1f, cy - r * 0.2f),
            end = Offset(cx + r, cy + r * 0.4f),
          ),
      )
      // Top crimson-red lobe blend
      drawPath(
        path = starPath,
        brush =
          Brush.radialGradient(
            colors = listOf(SparkleRed.copy(alpha = 0.96f), SparkleRed.copy(alpha = 0.0f)),
            center = Offset(cx - r * 0.06f, cy - r * 0.78f),
            radius = r * 0.86f,
          ),
      )
      // Golden yellow left-lobe blend
      drawPath(
        path = starPath,
        brush =
          Brush.radialGradient(
            colors = listOf(SparkleYellow, SparkleYellow.copy(alpha = 0.0f)),
            center = Offset(cx - r * 0.74f, cy - r * 0.04f),
            radius = r * 0.88f,
          ),
      )
      // Emerald green lower lobe transition
      drawPath(
        path = starPath,
        brush =
          Brush.radialGradient(
            colors = listOf(SparkleGreen.copy(alpha = 0.94f), Color.Transparent),
            center = Offset(cx - r * 0.18f, cy + r * 0.70f),
            radius = r * 0.78f,
          ),
      )
    }
  }
}

/**
 * Luminous cyan -> royal blue -> soft violet aurora wave along the lower third of full-screen Live mode,
 * subtly undulating with live microphone/playback amplitude.
 */
@Composable
fun GeminiLiveAuroraWave(
  amplitude: Float,
  modifier: Modifier = Modifier,
) {
  val transition = rememberInfiniteTransition(label = "live_aurora_wave")
  val phase by
    transition.animateFloat(
      initialValue = 0f,
      targetValue = (2f * PI).toFloat(),
      animationSpec = infiniteRepeatable(tween(4600, easing = LinearEasing), RepeatMode.Restart),
      label = "aurora_phase",
    )

  Canvas(modifier = modifier) {
    val w = size.width
    val h = size.height
    if (w < 16f || h < 16f) return@Canvas

    val amp = amplitude.coerceIn(0f, 1f)
    val baseY = h * 0.64f
    val waveDepth = (18f + amp * 26f) * density

    // Soft ambient radial glow centered across the horizon
    drawRect(
      brush =
        Brush.radialGradient(
          colors =
            listOf(
              NeonCyan.copy(alpha = 0.22f + amp * 0.14f),
              ElectricBlue.copy(alpha = 0.18f + amp * 0.10f),
              NeonViolet.copy(alpha = 0.10f),
              Color.Transparent,
            ),
          center = Offset(w * 0.5f, baseY + waveDepth * 0.6f),
          radius = w * 0.85f,
        ),
      size = size,
    )

    val auroraPath =
      Path().apply {
        moveTo(0f, h)
        val steps = 36
        for (i in 0..steps) {
          val t = i / steps.toFloat()
          val x = t * w
          val crest =
            sin(t * PI * 1.4 + phase.toDouble()).toFloat() * waveDepth * 0.52f +
              sin(t * PI * 2.8 - phase.toDouble() * 0.7).toFloat() * waveDepth * 0.28f
          val y = baseY - crest
          lineTo(x, y)
        }
        lineTo(w, h)
        close()
      }

    drawPath(
      path = auroraPath,
      brush =
        Brush.verticalGradient(
          colors =
            listOf(
              NeonCyan.copy(alpha = 0.36f + amp * 0.16f),
              ElectricBlue.copy(alpha = 0.34f + amp * 0.14f),
              NeonPurple.copy(alpha = 0.20f),
              Color.Transparent,
            ),
          startY = baseY - waveDepth,
          endY = h,
        ),
    )

    // Luminous top horizon crest ribbon
    val ridgePath =
      Path().apply {
        val steps = 36
        for (i in 0..steps) {
          val t = i / steps.toFloat()
          val x = t * w
          val crest =
            sin(t * PI * 1.4 + phase.toDouble()).toFloat() * waveDepth * 0.52f +
              sin(t * PI * 2.8 - phase.toDouble() * 0.7).toFloat() * waveDepth * 0.28f
          val y = baseY - crest
          if (i == 0) moveTo(x, y) else lineTo(x, y)
        }
      }

    drawPath(
      path = ridgePath,
      brush =
        Brush.horizontalGradient(
          listOf(Color.Transparent, NeonCyan.copy(alpha = 0.75f), ElectricBlue, NeonPurple.copy(alpha = 0.75f), Color.Transparent)
        ),
      style = Stroke(width = 2.6f * density, cap = StrokeCap.Round, join = StrokeJoin.Round),
    )
  }
}

/**
 * Top-bar diagonal stylus/pencil with sparkle dots matching the Gemini New Chat icon.
 */
@Composable
fun GeminiNewChatPencilIcon(
  tint: Color,
  modifier: Modifier = Modifier,
  size: Dp = 22.dp,
) {
  Canvas(modifier = modifier.size(size)) {
    val s = this.size.minDimension
    val stroke = Stroke(width = s * 0.08f, cap = StrokeCap.Round, join = StrokeJoin.Round)

    // Diagonal pencil body
    val pencilPath =
      Path().apply {
        moveTo(s * 0.22f, s * 0.78f)
        lineTo(s * 0.30f, s * 0.54f)
        lineTo(s * 0.72f, s * 0.12f)
        lineTo(s * 0.88f, s * 0.28f)
        lineTo(s * 0.46f, s * 0.70f)
        close()
      }
    drawPath(path = pencilPath, color = tint, style = stroke)

    // Pencil tip line
    drawLine(
      color = tint,
      start = Offset(s * 0.63f, s * 0.21f),
      end = Offset(s * 0.79f, s * 0.37f),
      strokeWidth = s * 0.075f,
      cap = StrokeCap.Round,
    )

    // Subtle sparkle dots around the bottom/top like the screenshot
    val dotOffsets =
      listOf(
        Offset(s * 0.18f, s * 0.38f),
        Offset(s * 0.28f, s * 0.22f),
        Offset(s * 0.64f, s * 0.80f),
        Offset(s * 0.82f, s * 0.66f),
      )
    dotOffsets.forEach { center ->
      drawCircle(color = tint, radius = s * 0.036f, center = center)
    }
  }
}

/**
 * Suggestion Row 2 outline icon (swirling motion lines matching "Create engaging video captions").
 */
@Composable
fun GeminiCaptionsSparkleIcon(
  tint: Color,
  modifier: Modifier = Modifier,
  size: Dp = 20.dp,
) {
  Canvas(modifier = modifier.size(size)) {
    val s = this.size.minDimension
    val stroke = Stroke(width = s * 0.08f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    drawCircle(color = tint, radius = s * 0.36f, center = Offset(s * 0.5f, s * 0.5f), style = stroke)
    drawLine(
      color = tint,
      start = Offset(s * 0.22f, s * 0.78f),
      end = Offset(s * 0.78f, s * 0.22f),
      strokeWidth = s * 0.08f,
      cap = StrokeCap.Round,
    )
    drawLine(
      color = tint,
      start = Offset(s * 0.16f, s * 0.54f),
      end = Offset(s * 0.54f, s * 0.16f),
      strokeWidth = s * 0.07f,
      cap = StrokeCap.Round,
    )
    drawLine(
      color = tint,
      start = Offset(s * 0.46f, s * 0.84f),
      end = Offset(s * 0.84f, s * 0.46f),
      strokeWidth = s * 0.07f,
      cap = StrokeCap.Round,
    )
  }
}

/**
 * Suggestion Row 3 outline icon (cluster of 3 four-point outlined sparkles).
 */
@Composable
fun GeminiMultiSparkleIcon(
  tint: Color,
  modifier: Modifier = Modifier,
  size: Dp = 20.dp,
) {
  Canvas(modifier = modifier.size(size)) {
    val s = this.size.minDimension
    val stroke = Stroke(width = s * 0.075f, cap = StrokeCap.Round, join = StrokeJoin.Round)

    fun drawMiniStar(cx: Float, cy: Float, r: Float) {
      val path =
        Path().apply {
          moveTo(cx, cy - r)
          quadraticTo(cx, cy, cx + r, cy)
          quadraticTo(cx, cy, cx, cy + r)
          quadraticTo(cx, cy, cx - r, cy)
          quadraticTo(cx, cy, cx, cy - r)
          close()
        }
      drawPath(path = path, color = tint, style = stroke)
    }

    drawMiniStar(s * 0.38f, s * 0.56f, s * 0.26f)
    drawMiniStar(s * 0.72f, s * 0.28f, s * 0.16f)
    drawMiniStar(s * 0.74f, s * 0.76f, s * 0.13f)
  }
}

/**
 * Three-bar vertical audio-wave icon inside the blue Gemini Live circle button.
 */
@Composable
fun GeminiLiveWaveformIcon(
  tint: Color,
  modifier: Modifier = Modifier,
  size: Dp = 22.dp,
) {
  Canvas(modifier = modifier.size(size)) {
    val w = this.size.width
    val h = this.size.height
    val barWidth = w * 0.13f
    val corner = CornerRadius(barWidth / 2f, barWidth / 2f)

    // Left short bar
    val sideHeight = h * 0.42f
    val sideTop = (h - sideHeight) / 2f
    drawRoundRect(
      color = tint,
      topLeft = Offset(w * 0.18f, sideTop),
      size = Size(barWidth, sideHeight),
      cornerRadius = corner,
    )

    // Center tall bar
    val centerHeight = h * 0.74f
    val centerTop = (h - centerHeight) / 2f
    drawRoundRect(
      color = tint,
      topLeft = Offset((w - barWidth) / 2f, centerTop),
      size = Size(barWidth, centerHeight),
      cornerRadius = corner,
    )

    // Right short bar
    drawRoundRect(
      color = tint,
      topLeft = Offset(w * 0.82f - barWidth, sideTop),
      size = Size(barWidth, sideHeight),
      cornerRadius = corner,
    )
  }
}
