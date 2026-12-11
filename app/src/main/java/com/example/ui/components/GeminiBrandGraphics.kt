package com.example.ui.components

import android.graphics.BlurMaskFilter
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.SweepGradient
import android.os.Build
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.Role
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
import kotlin.math.cos
import kotlin.math.sin

val GoogleRgbSpectrumColors =
  listOf(
    Color(0xFF4285F4), // Google Blue
    Color(0xFF00D9FF), // Electric Cyan
    Color(0xFF34A853), // Google Green
    Color(0xFFFBBC05), // Google Yellow
    Color(0xFFEA4335), // Google Red
    Color(0xFFD946EF), // Neon Magenta
    Color(0xFF873BFF), // Violet
    Color(0xFF4285F4), // Closure
  )

/**
 * High-craft Liquid Glass surface with:
 * - Soft multi-color outer glow halo behind the glass container
 * - Dedicated API 31+ backdrop blur layer ([Modifier.blur]) isolated behind crisp foreground UI
 * - Dynamic animated translucent chromatic gradient + diagonal specular sheen
 * - Crisp refractive 1.15dp border rim
 */
@Composable
fun LiquidGlassSurface(
  modifier: Modifier = Modifier,
  shape: Shape = RoundedCornerShape(28.dp),
  cornerRadiusDp: Dp = 28.dp,
  baseTint: Color = Color(0xFF0E1526).copy(alpha = 0.50f),
  glowColors: List<Color> = GoogleRgbSpectrumColors,
  glowAlpha: Float = 0.42f,
  glowStrokeDp: Dp = 2.6.dp,
  glowBlurDp: Dp = 10.dp,
  blurRadius: Dp = 20.dp,
  borderWidth: Dp = 1.15.dp,
  animateSheen: Boolean = true,
  onClick: (() -> Unit)? = null,
  content: @Composable BoxScope.() -> Unit,
) {
  val transition = rememberInfiniteTransition(label = "liquid_glass_shimmer")
  val phase by
    if (animateSheen) {
      transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(durationMillis = 5200, easing = LinearEasing)),
        label = "liquid_glass_phase",
      )
    } else {
      remember { androidx.compose.runtime.mutableFloatStateOf(32f) }
    }

  val rad = (phase * (PI / 180.0)).toFloat()
  val shiftX = 0.5f + 0.38f * cos(rad)
  val shiftY = 0.5f + 0.38f * sin(rad)
  val safeGlowColors =
    remember(glowColors) {
      when {
        glowColors.size >= 2 -> glowColors
        glowColors.size == 1 -> listOf(glowColors[0], glowColors[0])
        else -> GoogleRgbSpectrumColors
      }
    }
  val glowIntColors = remember(safeGlowColors) { safeGlowColors.map { it.toArgb() }.toIntArray() }
  val glowPaint =
    remember {
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        isDither = true
        strokeJoin = Paint.Join.ROUND
        strokeCap = Paint.Cap.ROUND
      }
    }
  val glowMatrix = remember { android.graphics.Matrix() }
  val glowRect = remember { RectF() }

  val dynamicRimBrush =
    Brush.linearGradient(
      colors =
        listOf(
          Color.White.copy(alpha = 0.44f),
          safeGlowColors[0].copy(alpha = 0.46f),
          safeGlowColors[1 % safeGlowColors.size].copy(alpha = 0.36f),
          safeGlowColors[3 % safeGlowColors.size].copy(alpha = 0.24f),
          safeGlowColors[4 % safeGlowColors.size].copy(alpha = 0.28f),
          Color.White.copy(alpha = 0.22f),
        ),
      start = Offset(0f, 0f),
      end = Offset(620f * shiftX + 180f, 380f * shiftY + 120f),
    )

  val outerGlowModifier =
    if (glowAlpha > 0.01f) {
      Modifier.drawBehind {
        val w = size.width
        val h = size.height
        if (w > 12f && h > 12f) {
          val strokePx = glowStrokeDp.toPx().coerceAtLeast(2f)
          val blurPx = glowBlurDp.toPx().coerceAtLeast(3f)
          val cornerPx = cornerRadiusDp.toPx().coerceAtMost(minOf(w, h) * 0.5f)
          val shader = SweepGradient(0f, 0f, glowIntColors, null)
          glowMatrix.reset()
          glowMatrix.setRotate(phase)
          glowMatrix.postScale(w / 2f, h / 2f)
          glowMatrix.postTranslate(w / 2f, h / 2f)
          shader.setLocalMatrix(glowMatrix)
          glowPaint.shader = shader
          glowPaint.strokeWidth = strokePx
          glowPaint.alpha = (glowAlpha.coerceIn(0f, 1f) * 255f).toInt().coerceIn(8, 255)
          glowPaint.maskFilter = BlurMaskFilter(blurPx, BlurMaskFilter.Blur.NORMAL)
          glowRect.set(0.5f, 0.5f, w - 0.5f, h - 0.5f)
          drawIntoCanvas { canvas ->
            canvas.nativeCanvas.drawRoundRect(glowRect, cornerPx, cornerPx, glowPaint)
          }
        }
      }
    } else {
      Modifier
    }

  val clickModifier =
    if (onClick != null) {
      Modifier.clickable(
        interactionSource = remember { MutableInteractionSource() },
        indication = ripple(),
        role = Role.Button,
        onClick = onClick,
      )
    } else {
      Modifier
    }

  Surface(
    shape = shape,
    color = Color.Transparent,
    border = BorderStroke(borderWidth, dynamicRimBrush),
    shadowElevation = 4.dp,
    modifier = modifier.then(outerGlowModifier),
  ) {
    Box(
      modifier =
        Modifier
          .clip(shape)
          .then(clickModifier)
    ) {
      // Layer 1: Dedicated blurred frosted glass + dynamic translucent multi-color refractive gradient
      val backdropModifier =
        Modifier
          .matchParentSize()
          .background(baseTint)
          .background(
            Brush.radialGradient(
              colors =
                listOf(
                  Color(0xFF4285F4).copy(alpha = 0.24f),
                  Color(0xFF00D9FF).copy(alpha = 0.16f),
                  Color(0xFF873BFF).copy(alpha = 0.12f),
                  Color.Transparent,
                ),
              center = Offset(shiftX * 640f, shiftY * 260f),
              radius = 540f,
            )
          )
          .background(
            Brush.linearGradient(
              colors =
                listOf(
                  Color.White.copy(alpha = 0.15f),
                  Color(0xFF34A853).copy(alpha = 0.06f),
                  Color(0xFFFBBC05).copy(alpha = 0.05f),
                  Color(0xFFEA4335).copy(alpha = 0.06f),
                  Color(0xFF287BFF).copy(alpha = 0.12f),
                )
            )
          )
          .let { base ->
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
              base.blur(radius = blurRadius, edgeTreatment = BlurredEdgeTreatment.Rectangle)
            } else {
              base
            }
          }

      Box(modifier = backdropModifier)

      // Layer 2: Subtle unblurred specular glass sheen along top bevel
      Box(
        modifier =
          Modifier
            .matchParentSize()
            .background(
              Brush.verticalGradient(
                0.0f to Color.White.copy(alpha = 0.13f),
                0.28f to Color.White.copy(alpha = 0.03f),
                0.80f to Color.Transparent,
                1.0f to Color(0xFF4285F4).copy(alpha = 0.09f),
              )
            )
      )

      // Layer 3: Sharp foreground content
      content()
    }
  }
}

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
  val drift by
    transition.animateFloat(
      initialValue = -0.06f,
      targetValue = 0.06f,
      animationSpec = infiniteRepeatable(tween(4200, easing = LinearEasing), RepeatMode.Reverse),
      label = "aurora_drift",
    )

  Canvas(modifier = modifier) {
    val w = size.width
    val h = size.height
    if (w < 16f || h < 16f) return@Canvas

    val amp = amplitude.coerceIn(0f, 1f)
    val glowCenterX = w * (0.5f + drift)
    val glowCenterY = h * 0.94f

    drawRect(
      brush =
        Brush.radialGradient(
          colors =
            listOf(
              Color(0xFF287BFF).copy(alpha = 0.30f + amp * 0.18f),
              Color(0xFF00D9FF).copy(alpha = 0.20f + amp * 0.14f),
              Color(0xFF6366F1).copy(alpha = 0.12f + amp * 0.08f),
              Color.Transparent,
            ),
          center = Offset(glowCenterX, glowCenterY),
          radius = w * (0.72f + amp * 0.12f),
        ),
      size = size,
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
