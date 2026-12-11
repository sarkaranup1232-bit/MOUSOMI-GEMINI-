package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.SubcomposeAsyncImage
import coil.compose.SubcomposeAsyncImageContent
import kotlin.math.abs

@Immutable
data class SiteBrandStickerSpec(
  val monogram: String,
  val containerColor: Color,
  val contentColor: Color,
  val normalizedDomain: String,
  val resolvedFaviconUrl: String?,
  val isPlayBadge: Boolean = false,
  val isMapBadge: Boolean = false,
)

private val StickerPalette =
  listOf(
    Color(0xFF1A73E8) to Color.White,
    Color(0xFF0F766E) to Color.White,
    Color(0xFF7C3AED) to Color.White,
    Color(0xFFDB2777) to Color.White,
    Color(0xFFD97706) to Color.White,
    Color(0xFF059669) to Color.White,
    Color(0xFF2563EB) to Color.White,
    Color(0xFF9333EA) to Color.White,
  )

fun normalizeSiteDomain(domainOrUrl: String?): String {
  if (domainOrUrl.isNullOrBlank()) return ""
  val stripped =
    domainOrUrl
      .trim()
      .substringAfter("://", domainOrUrl.trim())
      .substringBefore('/')
      .substringBefore('?')
      .substringBefore('#')
      .removePrefix("www.")
      .removePrefix("m.")
      .lowercase()
  return stripped
}

fun resolveSiteBrandSticker(
  domainOrUrl: String?,
  faviconUrl: String? = null,
  publisher: String = "",
  isMapOverride: Boolean = false,
): SiteBrandStickerSpec {
  val domain = normalizeSiteDomain(domainOrUrl)
  val effectiveFavicon =
    faviconUrl?.trim()?.takeIf { it.startsWith("https://", ignoreCase = true) }
      ?: domain.takeIf { it.isNotBlank() && it.contains('.') }?.let {
        "https://www.google.com/s2/favicons?domain=$it&sz=128"
      }

  val isMap =
    isMapOverride ||
      domain.contains("maps.google") ||
      (domainOrUrl?.contains("google.com/maps", ignoreCase = true) == true)
  if (isMap) {
    return SiteBrandStickerSpec(
      monogram = "M",
      containerColor = Color(0xFF16A34A),
      contentColor = Color.White,
      normalizedDomain = domain.ifBlank { "maps.google.com" },
      resolvedFaviconUrl = effectiveFavicon,
      isMapBadge = true,
    )
  }

  val brand: Triple<String, Color, Boolean>? =
    when {
      domain.contains("youtube.com") || domain.contains("youtu.be") ->
        Triple("▶", Color(0xFFDC2626), true)
      domain.contains("wikipedia.org") ->
        Triple("W", Color(0xFF1E293B), false)
      domain.contains("github.com") ->
        Triple("GH", Color(0xFF111827), false)
      domain.contains("stackoverflow.com") ->
        Triple("SO", Color(0xFFEA580C), false)
      domain.contains("reddit.com") ->
        Triple("R", Color(0xFFFF4500), false)
      domain.contains("bbc.") ->
        Triple("BBC", Color(0xFF991B1B), false)
      domain.contains("reuters.com") ->
        Triple("R", Color(0xFFEA580C), false)
      domain.contains("nytimes.com") ->
        Triple("NYT", Color(0xFF111827), false)
      domain.contains("theguardian.com") ->
        Triple("G", Color(0xFF072959), false)
      domain.contains("medium.com") ->
        Triple("M", Color(0xFF18181B), false)
      domain.contains("x.com") || domain.contains("twitter.com") ->
        Triple("X", Color(0xFF0F172A), false)
      domain.contains("instagram.com") ->
        Triple("IG", Color(0xFFC026D3), false)
      domain.contains("whatsapp.com") ->
        Triple("WA", Color(0xFF16A34A), false)
      domain.contains("play.google.com") ->
        Triple("GP", Color(0xFF0284C7), false)
      domain.contains("google.") || domain.contains("android.com") ->
        Triple("G", Color(0xFF2563EB), false)
      domain.contains("arxiv.org") ->
        Triple("arX", Color(0xFFB91C1C), false)
      domain.contains("linkedin.com") ->
        Triple("in", Color(0xFF0A66C2), false)
      domain.contains("amazon.") ->
        Triple("a", Color(0xFFD97706), false)
      else -> null
    }

  if (brand != null) {
    return SiteBrandStickerSpec(
      monogram = brand.first,
      containerColor = brand.second,
      contentColor = Color.White,
      normalizedDomain = domain,
      resolvedFaviconUrl = effectiveFavicon,
      isPlayBadge = brand.third,
    )
  }

  val fallbackSource = publisher.trim().ifBlank { domain }
  val monogram =
    fallbackSource.firstOrNull { it.isLetterOrDigit() }?.uppercaseChar()?.toString() ?: "W"
  val (bg, fg) =
    if (fallbackSource.isBlank()) StickerPalette.first()
    else StickerPalette[abs(fallbackSource.hashCode()) % StickerPalette.size]

  return SiteBrandStickerSpec(
    monogram = monogram,
    containerColor = bg,
    contentColor = fg,
    normalizedDomain = domain,
    resolvedFaviconUrl = effectiveFavicon,
  )
}

/**
 * Renders a crisp website/app favicon or colorful brand sticker pill with zero overlapping artifacts.
 */
@Composable
fun SourceLogoSticker(
  domainOrUrl: String?,
  faviconUrl: String? = null,
  publisher: String = "",
  modifier: Modifier = Modifier,
  size: Dp = 24.dp,
  isMapLink: Boolean = false,
  roundedCorner: Boolean = false,
  testTagPrefix: String? = null,
) {
  val spec =
    remember(domainOrUrl, faviconUrl, publisher, isMapLink) {
      resolveSiteBrandSticker(
        domainOrUrl = domainOrUrl,
        faviconUrl = faviconUrl,
        publisher = publisher,
        isMapOverride = isMapLink,
      )
    }

  val shape = if (roundedCorner) RoundedCornerShape((size * 0.28f).coerceAtLeast(6.dp)) else CircleShape
  val taggedModifier =
    if (!testTagPrefix.isNullOrBlank()) modifier.testTag("${testTagPrefix}_logo_sticker")
    else modifier

  Surface(
    shape = shape,
    color = spec.containerColor,
    border = BorderStroke(0.8.dp, Color.White.copy(alpha = 0.24f)),
    modifier = taggedModifier.size(size),
  ) {
    Box(
      contentAlignment = Alignment.Center,
      modifier = Modifier.fillMaxSize(),
    ) {
      when {
        spec.isMapBadge -> {
          Icon(
            imageVector = Icons.Outlined.Place,
            contentDescription = "${spec.normalizedDomain} map badge",
            tint = spec.contentColor,
            modifier = Modifier.size(size * 0.64f),
          )
        }
        !spec.resolvedFaviconUrl.isNullOrBlank() -> {
          SubcomposeAsyncImage(
            model = spec.resolvedFaviconUrl,
            contentDescription = "${publisher.ifBlank { spec.normalizedDomain.ifBlank { "Site" } }} logo",
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize().clip(shape),
            loading = { BrandStickerFallbackContent(spec = spec, size = size) },
            error = { BrandStickerFallbackContent(spec = spec, size = size) },
            success = {
              val subcomposeScope = this
              Box(
                modifier = Modifier.fillMaxSize().background(Color.White.copy(alpha = 0.94f)).padding(size * 0.08f),
                contentAlignment = Alignment.Center,
              ) {
                subcomposeScope.SubcomposeAsyncImageContent(modifier = Modifier.fillMaxSize().clip(shape))
              }
            },
          )
        }
        else -> BrandStickerFallbackContent(spec = spec, size = size)
      }
    }
  }
}

@Composable
private fun BrandStickerFallbackContent(
  spec: SiteBrandStickerSpec,
  size: Dp,
) {
  when {
    spec.isPlayBadge -> {
      Icon(
        imageVector = Icons.Outlined.PlayArrow,
        contentDescription = "${spec.normalizedDomain} video badge",
        tint = spec.contentColor,
        modifier = Modifier.size(size * 0.64f),
      )
    }
    spec.monogram == "W" && spec.normalizedDomain.isBlank() -> {
      Icon(
        imageVector = Icons.Outlined.Public,
        contentDescription = "Web source",
        tint = spec.contentColor,
        modifier = Modifier.size(size * 0.58f),
      )
    }
    else -> {
      val fontSize =
        when {
          spec.monogram.length >= 3 -> (size.value * 0.28f).coerceIn(7f, 11f).sp
          spec.monogram.length == 2 -> (size.value * 0.34f).coerceIn(7.5f, 13f).sp
          else -> (size.value * 0.44f).coerceIn(8.5f, 15f).sp
        }
      Text(
        text = spec.monogram,
        color = spec.contentColor,
        fontSize = fontSize,
        fontWeight = FontWeight.ExtraBold,
        maxLines = 1,
      )
    }
  }
}
