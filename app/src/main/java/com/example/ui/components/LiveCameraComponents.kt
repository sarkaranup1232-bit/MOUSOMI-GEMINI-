package com.example.ui.components

import android.content.Context
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.ai.vision.LensFrameAnalyzer
import com.example.core.lens.LensFrameTelemetry
import java.io.File
import java.util.concurrent.Executors

/**
 * Shared CameraX live viewfinder composable supporting front/rear switch, torch control,
 * single-shot ImageCapture, and optional continuous LensFrameAnalyzer telemetry.
 */
@Composable
fun LiveCameraXPreview(
  isFrontCamera: Boolean,
  isFlashEnabled: Boolean = false,
  enableFrameAnalysis: Boolean = false,
  onImageCaptureReady: (ImageCapture?) -> Unit,
  onFrameTelemetry: ((LensFrameTelemetry) -> Unit)? = null,
  modifier: Modifier = Modifier,
) {
  val context = androidx.compose.ui.platform.LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current
  val analyzerExecutor = remember { Executors.newSingleThreadExecutor() }
  val latestIsFront by rememberUpdatedState(isFrontCamera)
  val latestOnTelemetry by rememberUpdatedState(onFrameTelemetry)

  val frameAnalyzer =
    remember(enableFrameAnalysis) {
      if (!enableFrameAnalysis) null
      else
        LensFrameAnalyzer(
          isFrontCameraProvider = { latestIsFront },
          onTelemetry = { telemetry -> latestOnTelemetry?.invoke(telemetry) },
        )
    }

  val previewView =
    remember {
      PreviewView(context).apply {
        scaleType = PreviewView.ScaleType.FILL_CENTER
        implementationMode = PreviewView.ImplementationMode.COMPATIBLE
      }
    }

  var boundCamera by remember { mutableStateOf<Camera?>(null) }

  LaunchedEffect(isFlashEnabled, isFrontCamera, boundCamera) {
    runCatching {
      boundCamera?.cameraControl?.enableTorch(isFlashEnabled && !isFrontCamera)
    }
  }

  DisposableEffect(lifecycleOwner, isFrontCamera, enableFrameAnalysis) {
    val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
    var cameraProvider: ProcessCameraProvider? = null
    val listener =
      Runnable {
        runCatching {
          val provider = cameraProviderFuture.get()
          cameraProvider = provider
          val preview =
            Preview.Builder().build().also {
              it.surfaceProvider = previewView.surfaceProvider
            }
          val imageCapture =
            ImageCapture.Builder()
              .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
              .build()

          val selector =
            if (isFrontCamera) CameraSelector.DEFAULT_FRONT_CAMERA
            else CameraSelector.DEFAULT_BACK_CAMERA

          provider.unbindAll()
          val camera =
            if (frameAnalyzer != null) {
              val imageAnalysis =
                ImageAnalysis.Builder()
                  .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                  .build()
                  .also { it.setAnalyzer(analyzerExecutor, frameAnalyzer) }
              provider.bindToLifecycle(
                lifecycleOwner,
                selector,
                preview,
                imageCapture,
                imageAnalysis,
              )
            } else {
              provider.bindToLifecycle(
                lifecycleOwner,
                selector,
                preview,
                imageCapture,
              )
            }
          boundCamera = camera
          onImageCaptureReady(imageCapture)
        }
      }
    cameraProviderFuture.addListener(listener, ContextCompat.getMainExecutor(context))

    onDispose {
      runCatching { cameraProvider?.unbindAll() }
      boundCamera = null
      onImageCaptureReady(null)
    }
  }

  DisposableEffect(Unit) {
    onDispose {
      frameAnalyzer?.close()
      analyzerExecutor.shutdown()
    }
  }

  AndroidView(
    factory = { previewView },
    modifier = modifier,
  )
}

fun captureLiveCameraPhoto(
  context: Context,
  imageCapture: ImageCapture?,
  filePrefix: String = "live_cam_",
  onSaved: (File) -> Unit,
  onError: (String) -> Unit = {},
) {
  if (imageCapture == null) {
    onError("Camera is still initializing. Try again in a moment.")
    return
  }
  val dir = File(context.cacheDir, "mousomi_live_photos").apply { mkdirs() }
  val outputFile = File(dir, "$filePrefix${System.currentTimeMillis()}.jpg")
  val options = ImageCapture.OutputFileOptions.Builder(outputFile).build()
  imageCapture.takePicture(
    options,
    ContextCompat.getMainExecutor(context),
    object : ImageCapture.OnImageSavedCallback {
      override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
        onSaved(outputFile)
      }

      override fun onError(exception: ImageCaptureException) {
        onError(exception.localizedMessage ?: "Failed to capture camera frame.")
      }
    },
  )
}
