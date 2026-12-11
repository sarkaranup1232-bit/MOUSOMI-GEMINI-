package com.example.core.device

import android.content.Context
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

enum class TorchToggleResult {
    HARDWARE_ON,
    HARDWARE_OFF,
    SCREEN_TORCH_FALLBACK
}

@Singleton
class TorchController @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val _isTorchOn = MutableStateFlow(false)
    val isTorchOn: StateFlow<Boolean> = _isTorchOn.asStateFlow()

    fun toggleTorch(enable: Boolean? = null): TorchToggleResult {
        val targetState = enable ?: !_isTorchOn.value
        val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
        if (cameraManager == null) {
            _isTorchOn.value = targetState
            return if (targetState) TorchToggleResult.SCREEN_TORCH_FALLBACK else TorchToggleResult.HARDWARE_OFF
        }

        val flashCameraId = runCatching {
            cameraManager.cameraIdList.firstOrNull { cameraId ->
                val characteristics = cameraManager.getCameraCharacteristics(cameraId)
                val hasFlash = characteristics.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
                val facing = characteristics.get(CameraCharacteristics.LENS_FACING)
                hasFlash && facing == CameraCharacteristics.LENS_FACING_BACK
            } ?: cameraManager.cameraIdList.firstOrNull { cameraId ->
                cameraManager.getCameraCharacteristics(cameraId)
                    .get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }
        }.getOrNull()

        if (flashCameraId == null) {
            _isTorchOn.value = targetState
            return if (targetState) TorchToggleResult.SCREEN_TORCH_FALLBACK else TorchToggleResult.HARDWARE_OFF
        }

        return runCatching {
            cameraManager.setTorchMode(flashCameraId, targetState)
            _isTorchOn.value = targetState
            if (targetState) TorchToggleResult.HARDWARE_ON else TorchToggleResult.HARDWARE_OFF
        }.getOrElse {
            _isTorchOn.value = targetState
            if (targetState) TorchToggleResult.SCREEN_TORCH_FALLBACK else TorchToggleResult.HARDWARE_OFF
        }
    }
}
