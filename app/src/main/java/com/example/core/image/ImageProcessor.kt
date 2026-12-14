package com.example.core.image

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.util.Base64
import com.example.core.security.SecurityValidator
import com.example.domain.model.ProcessedImagePayload
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.ByteArrayOutputStream
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Singleton
class ImageProcessor @Inject constructor(
  @ApplicationContext private val context: Context,
) {
  private val securityValidator = SecurityValidator()

  companion object {
    val ALLOWED_IMAGE_MIMES =
      setOf(
        "image/jpeg",
        "image/jpg",
        "image/png",
        "image/webp",
        "image/heic",
        "image/heif",
      )
    const val MAX_RAW_IMAGE_BYTES = 25L * 1024L * 1024L
  }

  suspend fun processUri(
    uriString: String,
    maxDimensionPx: Int = 1536,
    maxBytes: Int = 1_500_000,
  ): Result<ProcessedImagePayload> =
    withContext(Dispatchers.IO) {
      var tempRemoteFile: File? = null
      try {
        val trimmed = uriString.trim()
        require(trimmed.isNotBlank()) { "Image URI or URL cannot be empty." }
        val isRemoteUrl =
          trimmed.startsWith("https://", ignoreCase = true) ||
            trimmed.startsWith("http://", ignoreCase = true)

        val uri: Uri
        val detectedMime: String
        if (isRemoteUrl) {
          val downloaded = downloadRemoteImageToTempFile(trimmed)
          tempRemoteFile = downloaded.first
          uri = Uri.fromFile(tempRemoteFile)
          detectedMime = downloaded.second
        } else {
          uri =
            if (trimmed.startsWith("/")) Uri.fromFile(File(trimmed))
            else Uri.parse(trimmed)
          detectedMime =
            context.contentResolver.getType(uri)
              ?: guessImageMimeFromPath(trimmed)
              ?: "image/jpeg"
        }

        val extHint = trimmed.substringAfterLast('.', "").substringBefore('?').substringBefore('#')
        if (!securityValidator.validateMimeType(detectedMime, ALLOWED_IMAGE_MIMES, extHint)) {
          error("Unsupported image MIME type: $detectedMime. Supported: JPEG, PNG, WEBP, HEIC.")
        }

        val exifResult = readExifSummaryAndOrientation(uri)

        val boundsOptions = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { input ->
          BitmapFactory.decodeStream(input, null, boundsOptions)
        } ?: error("Unable to open selected image stream.")

        if (boundsOptions.outWidth <= 0 || boundsOptions.outHeight <= 0) {
          error("Image file appears invalid or corrupted (dimensions unreadable).")
        }

        val sampleSize =
          calculateInSampleSize(
            rawWidth = boundsOptions.outWidth,
            rawHeight = boundsOptions.outHeight,
            reqMaxDimension = maxDimensionPx,
          )

        val decodeOptions = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val rawBitmap =
          context.contentResolver.openInputStream(uri)?.use { input ->
            BitmapFactory.decodeStream(input, null, decodeOptions)
          } ?: error("Unable to decode selected image bitmap.")

        val orientedBitmap = applyExifOrientation(rawBitmap, exifResult.orientation)
        if (orientedBitmap !== rawBitmap) rawBitmap.recycle()

        // Re-compressing cleanly into JPEG/PNG automatically strips location/sensitive EXIF tags
        Result.success(
          compressBitmapToPayload(
            uriString = trimmed,
            bitmap = orientedBitmap,
            originalMime = detectedMime,
            maxDimensionPx = maxDimensionPx,
            maxBytes = maxBytes,
            exifSummary = exifResult.summary,
          )
        )
      } catch (e: Throwable) {
        Result.failure(e)
      } finally {
        runCatching { tempRemoteFile?.delete() }
      }
    }

  private fun downloadRemoteImageToTempFile(urlString: String): Pair<File, String> {
    var currentUrl = urlString
    var redirects = 0
    while (redirects < 5) {
      val conn =
        (java.net.URL(currentUrl).openConnection() as java.net.HttpURLConnection).apply {
          instanceFollowRedirects = true
          connectTimeout = 15_000
          readTimeout = 20_000
          requestMethod = "GET"
          setRequestProperty("User-Agent", "MousomiAI-Android/1.0")
          setRequestProperty("Accept", "image/*,*/*;q=0.8")
        }
      try {
        val code = conn.responseCode
        if (code in setOf(301, 302, 303, 307, 308)) {
          val location = conn.getHeaderField("Location")?.takeIf { it.isNotBlank() }
            ?: error("Image URL redirect (HTTP $code) is missing a Location header.")
          currentUrl = java.net.URI(currentUrl).resolve(location).toString()
          redirects++
          continue
        }
        if (code !in 200..299) {
          error("Failed to download image URL (HTTP $code).")
        }
        val contentLength = conn.contentLengthLong
        if (contentLength > MAX_RAW_IMAGE_BYTES) {
          error("Remote image exceeds the 25 MB size limit.")
        }
        val headerMime =
          conn.contentType?.substringBefore(';')?.trim()?.lowercase().orEmpty()
        val resolvedMime =
          when {
            headerMime in ALLOWED_IMAGE_MIMES -> headerMime
            headerMime.startsWith("image/") -> headerMime
            headerMime.isBlank() || headerMime == "application/octet-stream" ->
              guessImageMimeFromPath(currentUrl) ?: "image/jpeg"
            else -> error("URL did not return an image (Content-Type: $headerMime).")
          }
        val tempFile = File.createTempFile("mousomi_remote_img_", ".tmp", context.cacheDir)
        var totalBytes = 0L
        conn.inputStream.use { input ->
          tempFile.outputStream().use { out ->
            val buf = ByteArray(8192)
            while (true) {
              val read = input.read(buf)
              if (read <= 0) break
              totalBytes += read
              if (totalBytes > MAX_RAW_IMAGE_BYTES) {
                runCatching { tempFile.delete() }
                error("Remote image exceeded the 25 MB size limit during download.")
              }
              out.write(buf, 0, read)
            }
          }
        }
        if (totalBytes == 0L) {
          runCatching { tempFile.delete() }
          error("Downloaded image from URL is empty (0 bytes).")
        }
        return tempFile to resolvedMime
      } finally {
        conn.disconnect()
      }
    }
    error("Too many redirects while downloading image URL.")
  }

  private fun guessImageMimeFromPath(path: String): String? {
    val ext = path.substringAfterLast('.', "").substringBefore('?').substringBefore('#').lowercase()
    return when (ext) {
      "jpg", "jpeg" -> "image/jpeg"
      "png" -> "image/png"
      "webp" -> "image/webp"
      "heic" -> "image/heic"
      "heif" -> "image/heif"
      else -> null
    }
  }

  suspend fun processDrawableResource(
    resId: Int,
    labelUri: String = "android.resource://sample/inline_preview",
    maxDimensionPx: Int = 1280,
    maxBytes: Int = 1_200_000,
  ): Result<ProcessedImagePayload> =
    withContext(Dispatchers.IO) {
      runCatching {
        val bitmap =
          BitmapFactory.decodeResource(context.resources, resId)
            ?: error("Unable to decode bundled preview image.")
        compressBitmapToPayload(
          uriString = labelUri,
          bitmap = bitmap,
          originalMime = "image/jpeg",
          maxDimensionPx = maxDimensionPx,
          maxBytes = maxBytes,
          exifSummary = "Bundled sample artwork (EXIF stripped)",
        )
      }
    }

  fun compressBitmapPublic(
    uriString: String,
    bitmap: Bitmap,
    maxDimensionPx: Int = 960,
    maxBytes: Int = 450_000,
    note: String? = null,
  ): ProcessedImagePayload {
    return compressBitmapToPayload(
      uriString = uriString,
      bitmap = bitmap,
      originalMime = "image/jpeg",
      maxDimensionPx = maxDimensionPx,
      maxBytes = maxBytes,
      exifSummary = note,
    )
  }

  private fun compressBitmapToPayload(
    uriString: String,
    bitmap: Bitmap,
    originalMime: String,
    maxDimensionPx: Int,
    maxBytes: Int,
    exifSummary: String?,
  ): ProcessedImagePayload {
    val scaled = scaleDownIfNeeded(bitmap, maxDimensionPx)
    if (scaled !== bitmap) bitmap.recycle()

    val compressFormat =
      if (originalMime.equals("image/png", ignoreCase = true) && scaled.hasAlpha()) {
        Bitmap.CompressFormat.PNG
      } else {
        Bitmap.CompressFormat.JPEG
      }

    val finalMime =
      if (compressFormat == Bitmap.CompressFormat.PNG) "image/png" else "image/jpeg"

    var quality = 88
    var bytes: ByteArray
    var currentScaled = scaled
    do {
      val out = ByteArrayOutputStream()
      currentScaled.compress(compressFormat, quality, out)
      bytes = out.toByteArray()
      if (bytes.size > maxBytes && compressFormat == Bitmap.CompressFormat.PNG) {
        // Fall back to JPEG or downscale further if PNG exceeds maxBytes
        val smaller = scaleDownIfNeeded(currentScaled, (currentScaled.width * 0.85).toInt().coerceAtLeast(200))
        if (smaller !== currentScaled) {
          currentScaled.recycle()
          currentScaled = smaller
        }
      }
      quality -= 10
    } while (bytes.size > maxBytes && quality >= 35)

    val outW = currentScaled.width
    val outH = currentScaled.height
    currentScaled.recycle()

    val encoded = Base64.encodeToString(bytes, Base64.NO_WRAP)
    return ProcessedImagePayload(
      uriString = uriString,
      mimeType = finalMime,
      base64Data = encoded,
      width = outW,
      height = outH,
      byteSize = bytes.size,
      exifSummary = exifSummary,
    )
  }

  private data class ExifOrientationData(val orientation: Int, val summary: String?)

  private fun readExifSummaryAndOrientation(uri: Uri): ExifOrientationData {
    return runCatching {
      context.contentResolver.openInputStream(uri)?.use { stream ->
        val exif = ExifInterface(stream)
        val orientation =
          exif.getAttributeInt(
            ExifInterface.TAG_ORIENTATION,
            ExifInterface.ORIENTATION_NORMAL,
          )
        val make = exif.getAttribute(ExifInterface.TAG_MAKE)
        val date = exif.getAttribute(ExifInterface.TAG_DATETIME)
        val summaryParts =
          listOfNotNull(
            make?.let { "Device=$it" },
            date?.let { "Captured=$it" },
            if (orientation != ExifInterface.ORIENTATION_NORMAL) "OrientationFixed=$orientation" else null,
          )
        ExifOrientationData(
          orientation = orientation,
          summary = summaryParts.joinToString(", ").ifBlank { null },
        )
      }
    }.getOrNull() ?: ExifOrientationData(ExifInterface.ORIENTATION_NORMAL, null)
  }

  private fun applyExifOrientation(bitmap: Bitmap, orientation: Int): Bitmap {
    val matrix = Matrix()
    when (orientation) {
      ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
      ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
      ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
      ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.preScale(-1f, 1f)
      ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.preScale(1f, -1f)
      else -> return bitmap
    }
    return runCatching {
      Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }.getOrDefault(bitmap)
  }

  private fun scaleDownIfNeeded(bitmap: Bitmap, maxDimensionPx: Int): Bitmap {
    val maxSide = maxOf(bitmap.width, bitmap.height)
    if (maxSide <= maxDimensionPx) return bitmap
    val ratio = maxDimensionPx.toFloat() / maxSide.toFloat()
    val targetW = (bitmap.width * ratio).toInt().coerceAtLeast(1)
    val targetH = (bitmap.height * ratio).toInt().coerceAtLeast(1)
    return Bitmap.createScaledBitmap(bitmap, targetW, targetH, true)
  }

  private fun calculateInSampleSize(
    rawWidth: Int,
    rawHeight: Int,
    reqMaxDimension: Int,
  ): Int {
    var inSampleSize = 1
    if (rawHeight > reqMaxDimension || rawWidth > reqMaxDimension) {
      val halfHeight = rawHeight / 2
      val halfWidth = rawWidth / 2
      while ((halfHeight / inSampleSize) >= reqMaxDimension &&
        (halfWidth / inSampleSize) >= reqMaxDimension
      ) {
        inSampleSize *= 2
      }
    }
    return inSampleSize
  }
}
