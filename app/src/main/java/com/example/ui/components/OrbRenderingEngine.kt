package com.example.ui.components

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.dp
import com.example.core.voice.OrbReactiveFrame
import com.example.domain.model.OrbVisualMode
import com.example.domain.model.VoiceAudioMetrics
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonGreen
import com.example.ui.theme.NeonMagenta
import com.example.ui.theme.NeonPink
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.NeonViolet
import com.example.ui.theme.SubtleGold
import com.example.ui.theme.WarmAmber
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

internal data class OrbitParticleSeed(
  val ringIndex: Int,
  val baseAngleRad: Float,
  val speedMultiplier: Float,
  val sizeDp: Float,
  val hopFrequency: Float,
  val colorIndex: Int,
  val isDust: Boolean,
)

internal data class SmokeCloudSeed(
  val radialOffset: Float,
  val phaseOffset: Float,
  val swirlSpeed: Float,
  val puffScale: Float,
  val bandSelector: Int,
  val ellipticity: Float,
)

/**
 * Real-time Volumetric Smoke Glass Orb Rendering Engine optimized for Android 12+ Compose Canvas.
 *
 * In [pureSmokeGlassStyle] (default for both Floating Overlay Orb & Central Voice Orb):
 * - Renders ONLY the clean luminous smoked-glass sphere with zero outer wave rings or overlaid bars.
 * - Clips all vapor strictly inside the circular sphere.
 * - Animates multi-layered white & pale icy-cyan volumetric smoke clouds, flowing smoke filaments,
 *   and fine luminous mist that smoothly rise, fall, swirl, and billow in real time with voice amplitude,
 *   spectral frequency bands, and pitch contour.
 */
object OrbRenderingEngine {

  internal fun createParticleSeeds(lowPowerMode: Boolean): List<OrbitParticleSeed> {
    val count = if (lowPowerMode) 12 else 24
    return List(count) { idx ->
      OrbitParticleSeed(
        ringIndex = idx % 3,
        baseAngleRad = (idx * (2f * PI.toFloat() / count)),
        speedMultiplier = 0.45f + (idx % 4) * 0.22f,
        sizeDp = if (idx % 3 == 0) 0.9f else 1.2f + (idx % 3) * 0.35f,
        hopFrequency = 0.8f + (idx % 4) * 0.4f,
        colorIndex = idx,
        isDust = idx % 2 == 0,
      )
    }
  }

  internal fun createSmokeSeeds(lowPowerMode: Boolean): List<SmokeCloudSeed> {
    val count = if (lowPowerMode) 7 else 12
    return List(count) { idx ->
      SmokeCloudSeed(
        radialOffset = 0.12f + (idx % 4) * 0.13f,
        phaseOffset = idx * 0.62f,
        swirlSpeed = if (idx % 2 == 0) 0.95f else -0.78f,
        puffScale = 0.36f + (idx % 3) * 0.13f,
        bandSelector = idx % 3,
        ellipticity = 0.72f + (idx % 3) * 0.14f,
      )
    }
  }

  fun paletteFor(mode: OrbVisualMode, isMuted: Boolean): List<Color> =
    when {
      isMuted -> listOf(Color(0xFF64748B), Color(0xFF94A3B8), Color(0xFF475569), Color(0xFF64748B))
      mode == OrbVisualMode.LISTENING ->
        listOf(Color(0xFFEAFBFF), Color(0xFFBEEFFF), Color(0xFF7DD3FC), Color(0xFFFFFFFF), Color(0xFFEAFBFF))
      mode == OrbVisualMode.PROCESSING ->
        listOf(Color(0xFFE0F2FE), Color(0xFF93C5FD), Color(0xFFC4B5FD), Color(0xFFFFFFFF), Color(0xFFE0F2FE))
      mode == OrbVisualMode.SPEAKING ->
        listOf(Color(0xFFFFFFFF), Color(0xFFCCFBF1), Color(0xFFBAE6FD), Color(0xFFE0F7FA), Color(0xFFFFFFFF))
      mode == OrbVisualMode.IMAGE_GENERATION ->
        listOf(NeonMagenta, NeonPink, WarmAmber, SubtleGold, NeonCyan, NeonMagenta)
      mode == OrbVisualMode.SUCCESS ->
        listOf(Color(0xFFD1FAE5), NeonGreen, NeonCyan, Color(0xFFFFFFFF))
      mode == OrbVisualMode.ERROR ->
        listOf(Color(0xFFFCA5A5), Color(0xFFEF4444), WarmAmber, Color(0xFFFCA5A5))
      mode == OrbVisualMode.FOCUSED ->
        listOf(Color(0xFFFFFFFF), Color(0xFFCFFAFE), Color(0xFF7DD3FC), Color(0xFFE0F2FE), Color(0xFFFFFFFF))
      else ->
        listOf(Color(0xFFF0FAFF), Color(0xFFCDEEFB), Color(0xFF9EDAF5), Color(0xFFFFFFFF), Color(0xFFF0FAFF))
    }

  internal fun DrawScope.drawSmokeOrbFrame(
    palette: List<Color>,
    mode: OrbVisualMode,
    isMuted: Boolean,
    reducedMotion: Boolean,
    lowPowerMode: Boolean,
    rotationDeg: Float,
    smokePhase: Float,
    breath: Float,
    smoothEnergy: Float,
    pitchNorm: Float,
    audioMetrics: VoiceAudioMetrics,
    reactiveFrame: OrbReactiveFrame?,
    particleSeeds: List<OrbitParticleSeed>,
    smokeSeeds: List<SmokeCloudSeed>,
    ribbonPath: Path,
    pureSmokeGlassStyle: Boolean = true,
    sphereClipPath: Path = Path(),
  ) {
    if (pureSmokeGlassStyle) {
      drawPureSmokeGlassFrame(
        palette = palette,
        mode = mode,
        isMuted = isMuted,
        reducedMotion = reducedMotion,
        lowPowerMode = lowPowerMode,
        smokePhase = smokePhase,
        breath = breath,
        smoothEnergy = smoothEnergy,
        pitchNorm = pitchNorm,
        audioMetrics = audioMetrics,
        reactiveFrame = reactiveFrame,
        particleSeeds = particleSeeds,
        smokeSeeds = smokeSeeds,
        ribbonPath = ribbonPath,
        sphereClipPath = sphereClipPath,
      )
      return
    }

    drawLegacyOrbitalFrame(
      palette = palette,
      mode = mode,
      isMuted = isMuted,
      reducedMotion = reducedMotion,
      lowPowerMode = lowPowerMode,
      rotationDeg = rotationDeg,
      smokePhase = smokePhase,
      breath = breath,
      smoothEnergy = smoothEnergy,
      pitchNorm = pitchNorm,
      audioMetrics = audioMetrics,
      reactiveFrame = reactiveFrame,
      particleSeeds = particleSeeds,
      smokeSeeds = smokeSeeds,
      ribbonPath = ribbonPath,
    )
  }

  /**
   * Pure translucent smoked-glass sphere with zero outer rings or overlaid waveforms.
   * Volumetric white & faint luminous icy-cyan smoke wisps swirl, rise, and fall smoothly
   * strictly inside the glass boundary in direct sync with real-time voice amplitude & pitch.
   */
  private fun DrawScope.drawPureSmokeGlassFrame(
    palette: List<Color>,
    mode: OrbVisualMode,
    isMuted: Boolean,
    reducedMotion: Boolean,
    lowPowerMode: Boolean,
    smokePhase: Float,
    breath: Float,
    smoothEnergy: Float,
    pitchNorm: Float,
    audioMetrics: VoiceAudioMetrics,
    reactiveFrame: OrbReactiveFrame?,
    particleSeeds: List<OrbitParticleSeed>,
    smokeSeeds: List<SmokeCloudSeed>,
    ribbonPath: Path,
    sphereClipPath: Path,
  ) {
    val minDim = size.minDimension
    val radius = minDim / 2f
    val center = Offset(size.width / 2f, size.height / 2f)
    val energy = if (isMuted) 0f else smoothEnergy.coerceIn(0f, 1f)
    val subtleBreath = if (reducedMotion) 1f else (0.985f + (breath - 0.94f) * 0.28f)
    val sphereRadius = radius * (0.83f * subtleBreath + energy * 0.035f).coerceAtMost(0.90f)

    val iceTint =
      when (mode) {
        OrbVisualMode.ERROR -> Color(0xFFFCA5A5)
        OrbVisualMode.SUCCESS -> Color(0xFFA7F3D0)
        OrbVisualMode.PROCESSING -> Color(0xFFBAE6FD)
        else -> Color(0xFFCDEEFB)
      }
    val pureSmokeWhite = Color(0xFFF8FDFF)

    // 1. Soft misty atmospheric outer glow hugging the sphere edge (NO rings, NO outer waves)
    drawCircle(
      brush =
        Brush.radialGradient(
          colors =
            listOf(
              iceTint.copy(alpha = (0.24f + energy * 0.24f).coerceIn(0.10f, 0.52f)),
              iceTint.copy(alpha = (0.10f + energy * 0.12f).coerceIn(0.04f, 0.26f)),
              Color.Transparent,
            ),
          center = center,
          radius = radius * (0.98f + energy * 0.04f),
        ),
      radius = radius,
      center = center,
    )

    // 2. Dark translucent smoked-glass sphere interior
    drawCircle(
      brush =
        Brush.radialGradient(
          colors =
            listOf(
              Color(0xFF1A2836).copy(alpha = 0.94f),
              Color(0xFF0A111A).copy(alpha = 0.96f),
              Color(0xFF03060B).copy(alpha = 0.98f),
            ),
          center = Offset(center.x - sphereRadius * 0.16f, center.y - sphereRadius * 0.20f),
          radius = sphereRadius * 1.18f,
        ),
      radius = sphereRadius,
      center = center,
    )

    // 3. Strictly clipped interior volumetric smoke & swirling vapor currents
    sphereClipPath.reset()
    sphereClipPath.addOval(
      Rect(
        left = center.x - sphereRadius,
        top = center.y - sphereRadius,
        right = center.x + sphereRadius,
        bottom = center.y + sphereRadius,
      )
    )

    clipPath(sphereClipPath) {
      val lowBand = if (isMuted) 0f else (reactiveFrame?.lowBandEnergy ?: audioMetrics.lowBandEnergy).coerceIn(0f, 1f)
      val midBand = if (isMuted) 0f else (reactiveFrame?.midBandEnergy ?: audioMetrics.midBandEnergy).coerceIn(0f, 1f)
      val highBand = if (isMuted) 0f else (reactiveFrame?.highBandEnergy ?: audioMetrics.highBandEnergy).coerceIn(0f, 1f)

      val smokeAlphaBoost =
        when {
          isMuted -> 0.22f
          mode == OrbVisualMode.LISTENING -> (0.58f + energy * 0.42f).coerceIn(0.45f, 1f)
          mode == OrbVisualMode.SPEAKING -> (0.64f + energy * 0.36f).coerceIn(0.50f, 1f)
          mode == OrbVisualMode.PROCESSING -> 0.78f
          else -> (0.48f + energy * 0.38f).coerceIn(0.42f, 0.92f)
        }

      // Layer A: Volumetric drifting white & pale icy-cyan smoke clouds that rise & fall with speech
      smokeSeeds.forEachIndexed { idx, puff ->
        val bandEnergy =
          when (puff.bandSelector) {
            0 -> lowBand
            1 -> midBand
            else -> highBand
          }
        val voiceLift = maxOf(bandEnergy, energy * 0.9f)
        val motionScale = if (reducedMotion) 0.25f else 1f
        val theta = smokePhase * puff.swirlSpeed * motionScale + puff.phaseOffset + pitchNorm * 0.9f
        // Voice-reactive vertical rise & billowing wave inside the sphere
        val verticalRise =
          sin(smokePhase * (1.25f + puff.bandSelector * 0.35f) * motionScale + puff.phaseOffset) *
            sphereRadius * (0.14f + voiceLift * 0.24f) -
            (voiceLift * sphereRadius * 0.16f)
        val horizontalDrift =
          cos(theta) * sphereRadius * (puff.radialOffset + voiceLift * 0.18f)

        val puffCenter =
          Offset(
            x = center.x + horizontalDrift,
            y = center.y + verticalRise * puff.ellipticity,
          )
        val puffRadius =
          (sphereRadius * (puff.puffScale + voiceLift * 0.22f)).coerceIn(
            sphereRadius * 0.22f,
            sphereRadius * 0.84f,
          )

        val primaryColor = if (idx % 2 == 0) pureSmokeWhite else iceTint
        drawCircle(
          brush =
            Brush.radialGradient(
              colors =
                listOf(
                  primaryColor.copy(alpha = (0.34f * smokeAlphaBoost + voiceLift * 0.16f).coerceIn(0.08f, 0.54f)),
                  iceTint.copy(alpha = (0.16f * smokeAlphaBoost).coerceIn(0.04f, 0.28f)),
                  Color.Transparent,
                ),
              center = puffCenter,
              radius = puffRadius,
            ),
          radius = puffRadius,
          center = puffCenter,
        )
      }

      // Layer B: Multi-layered flowing wispy smoke tendrils undulating vertically & swirling with voice
      val wispCount = if (lowPowerMode) 3 else 5
      val steps = if (lowPowerMode) 18 else 28
      for (layer in 0 until wispCount) {
        val layerFrac = layer / wispCount.toFloat()
        val direction = if (layer % 2 == 0) 1f else -1f
        val bandFactor =
          when (layer % 3) {
            0 -> lowBand
            1 -> midBand
            else -> highBand
          }
        val layerEnergy = maxOf(energy, bandFactor * 0.95f)
        val verticalAmplitude = sphereRadius * (0.14f + layerEnergy * 0.30f)
        val baseYOffset =
          (layerFrac - 0.42f) * sphereRadius * 0.72f - (layerEnergy * sphereRadius * 0.12f)

        ribbonPath.reset()
        for (i in 0..steps) {
          val u = i / steps.toFloat()
          val xNorm = (u * 2f - 1f) * 0.96f
          val phaseArg =
            u * (2.6f + layer * 0.45f) * PI.toFloat() +
              smokePhase * direction * (1.05f + layer * 0.22f) +
              layer * 1.1f +
              pitchNorm * 1.4f
          val swirlOffsetY =
            sin(phaseArg) * verticalAmplitude +
              cos(phaseArg * 0.65f - smokePhase * 0.8f) * (sphereRadius * (0.07f + layerEnergy * 0.14f))
          val swirlOffsetX =
            sin(phaseArg * 0.5f + layer) * sphereRadius * (0.08f + layerEnergy * 0.10f)
          val px = center.x + xNorm * sphereRadius * 0.92f + swirlOffsetX
          val py = center.y + baseYOffset + swirlOffsetY
          if (i == 0) ribbonPath.moveTo(px, py) else ribbonPath.lineTo(px, py)
        }

        // Soft diffused smoke body stroke
        val softStrokeWidth = (sphereRadius * (0.16f - layer * 0.018f + layerEnergy * 0.05f)).coerceAtLeast(3.dp.toPx())
        drawPath(
          path = ribbonPath,
          color = iceTint.copy(alpha = (0.16f * smokeAlphaBoost + layerEnergy * 0.12f).coerceIn(0.06f, 0.34f)),
          style = Stroke(width = softStrokeWidth, cap = StrokeCap.Round),
        )

        // Bright silky white core smoke filament
        val coreStrokeWidth = (sphereRadius * (0.042f - layer * 0.004f + layerEnergy * 0.022f)).coerceAtLeast(1.2.dp.toPx())
        drawPath(
          path = ribbonPath,
          color = pureSmokeWhite.copy(alpha = (0.34f * smokeAlphaBoost + layerEnergy * 0.28f).coerceIn(0.12f, 0.72f)),
          style = Stroke(width = coreStrokeWidth, cap = StrokeCap.Round),
        )
      }

      // Layer C: Swirling curved vapor eddies hugging inner curvature (like the reference smoke orb)
      if (!lowPowerMode) {
        for (eddy in 0..2) {
          ribbonPath.reset()
          val eddyR = sphereRadius * (0.44f + eddy * 0.16f + energy * 0.06f)
          val eddySign = if (eddy % 2 == 0) 1f else -1f
          val eddySteps = 22
          for (i in 0..eddySteps) {
            val t = (i / eddySteps.toFloat()) * (1.45f * PI.toFloat()) + smokePhase * 0.55f * eddySign + eddy * 2.1f
            val undulation =
              sin(t * 2.5f + smokePhase * 1.4f) * sphereRadius * (0.055f + energy * 0.11f)
            val rr = (eddyR + undulation).coerceAtMost(sphereRadius * 0.92f)
            val rx = center.x + cos(t) * rr * 0.92f
            val ry = center.y + sin(t) * rr * 0.86f - energy * sphereRadius * 0.06f
            if (i == 0) ribbonPath.moveTo(rx, ry) else ribbonPath.lineTo(rx, ry)
          }
          drawPath(
            path = ribbonPath,
            color = pureSmokeWhite.copy(alpha = (0.24f + energy * 0.24f).coerceIn(0.10f, 0.56f)),
            style = Stroke(width = (sphereRadius * 0.028f).coerceAtLeast(1.dp.toPx()), cap = StrokeCap.Round),
          )
        }
      }

      // Layer D: Fine shimmering vapor mist speckles strictly inside the glass sphere
      particleSeeds.forEach { seed ->
        val angle = seed.baseAngleRad + smokePhase * 0.35f * seed.speedMultiplier
        val radialFrac = (0.18f + (seed.ringIndex * 0.24f) + sin(smokePhase * seed.hopFrequency + seed.baseAngleRad) * 0.08f)
          .coerceIn(0.10f, 0.86f)
        val px = center.x + cos(angle) * sphereRadius * radialFrac
        val py =
          center.y +
            sin(angle) * sphereRadius * radialFrac -
            energy * sphereRadius * 0.14f * sin(smokePhase + seed.baseAngleRad)
        val dotRadius =
          (seed.sizeDp.dp.toPx() * (minDim / 180.dp.toPx()).coerceIn(0.45f, 1.15f))
            .coerceAtLeast(0.8f)
        drawCircle(
          color = pureSmokeWhite.copy(alpha = (0.28f + energy * 0.44f).coerceIn(0.14f, 0.78f)),
          radius = dotRadius,
          center = Offset(px, py),
        )
      }

      // Layer E: Inner glass rim refraction vignette (brightens the sphere edge like blown crystal)
      drawCircle(
        brush =
          Brush.radialGradient(
            colorStops =
              arrayOf(
                0.0f to Color.Transparent,
                0.72f to Color.Transparent,
                0.92f to iceTint.copy(alpha = 0.24f + energy * 0.16f),
                1.0f to pureSmokeWhite.copy(alpha = 0.56f + energy * 0.22f),
              ),
            center = center,
            radius = sphereRadius,
          ),
        radius = sphereRadius,
        center = center,
      )
    }

    // 4. Crisp glossy glass rim border + subtle upper specular reflection (ZERO outer waves)
    val rimWidth = (minDim * 0.018f).coerceIn(1.2.dp.toPx(), 2.8.dp.toPx())
    drawCircle(
      brush =
        Brush.linearGradient(
          colors =
            listOf(
              pureSmokeWhite.copy(alpha = 0.82f),
              iceTint.copy(alpha = 0.42f + energy * 0.26f),
              pureSmokeWhite.copy(alpha = 0.68f),
            ),
          start = Offset(center.x - sphereRadius, center.y - sphereRadius),
          end = Offset(center.x + sphereRadius, center.y + sphereRadius),
        ),
      radius = sphereRadius,
      center = center,
      style = Stroke(width = rimWidth),
    )
  }

  private fun DrawScope.drawLegacyOrbitalFrame(
    palette: List<Color>,
    mode: OrbVisualMode,
    isMuted: Boolean,
    reducedMotion: Boolean,
    lowPowerMode: Boolean,
    rotationDeg: Float,
    smokePhase: Float,
    breath: Float,
    smoothEnergy: Float,
    pitchNorm: Float,
    audioMetrics: VoiceAudioMetrics,
    reactiveFrame: OrbReactiveFrame?,
    particleSeeds: List<OrbitParticleSeed>,
    smokeSeeds: List<SmokeCloudSeed>,
    ribbonPath: Path,
  ) {
    val minDim = size.minDimension
    val radius = minDim / 2f
    val center = Offset(size.width / 2f, size.height / 2f)
    val scaleFactor = if (isMuted) 0.94f else breath + smoothEnergy * 0.09f
    val coreRadius = radius * 0.63f * scaleFactor
    val ringRadius = radius * 0.82f * scaleFactor

    drawCircle(
      brush =
        Brush.radialGradient(
          colors =
            listOf(
              Color(0xFF0E1B3A),
              Color(0xFF060C1E),
              Color(0xFF02040B),
            ),
          center = Offset(center.x - coreRadius * 0.20f, center.y - coreRadius * 0.22f),
          radius = coreRadius * 1.18f,
        ),
      radius = coreRadius,
      center = center,
    )

    val borderStroke = (minDim * 0.030f).coerceIn(2.dp.toPx(), 5.5.dp.toPx())
    rotate(degrees = rotationDeg, pivot = center) {
      drawCircle(
        brush = Brush.sweepGradient(colors = palette, center = center),
        radius = coreRadius + borderStroke * 0.35f,
        center = center,
        style = Stroke(width = borderStroke),
      )
    }
  }
}
