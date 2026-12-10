package com.rishabhgarg.livecount.feature.live

import androidx.camera.core.CameraSelector
import androidx.lifecycle.ViewModel
import com.rishabhgarg.livecount.core.common.DetectionResults
import com.rishabhgarg.livecount.feature.settings.SettingsUiState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

class LiveScreenViewModel : ViewModel() {
    private val _uiState = MutableStateFlow(LiveUiState())
    val uiState: StateFlow<LiveUiState> = _uiState.asStateFlow()

    fun applySettings(settings: SettingsUiState) {
        _uiState.update {
            it.copy(
                confidenceThreshold = settings.confidenceThreshold.coerceIn(MIN_THRESHOLD, MAX_THRESHOLD),
                iouThreshold = settings.iouThreshold.coerceIn(MIN_THRESHOLD, MAX_THRESHOLD),
                maxDetections = settings.maxDetections,
                useGpuAcceleration = settings.useGpuAcceleration,
                showBoundingBoxes = settings.showBoundingBoxes,
                showConfidenceScore = settings.showConfidenceScore,
                autoSaveCaptures = settings.autoSaveCaptures,
            )
        }
    }

    fun updateConfidenceThreshold(threshold: Float) {
        _uiState.update {
            it.copy(confidenceThreshold = threshold.coerceIn(MIN_THRESHOLD, MAX_THRESHOLD))
        }
    }

    fun updateIouThreshold(threshold: Float) {
        _uiState.update {
            it.copy(iouThreshold = threshold.coerceIn(MIN_THRESHOLD, MAX_THRESHOLD))
        }
    }

    fun updateFlashAvailability(isAvailable: Boolean) {
        _uiState.update {
            it.copy(
                isFlashAvailable = isAvailable,
                isFlashEnabled = if (isAvailable) it.isFlashEnabled else false
            )
        }
    }

    fun setFlashEnabled(enabled: Boolean) {
        _uiState.update {
            it.copy(isFlashEnabled = enabled)
        }
    }

    fun onCameraSwitched(newLensFacing: Int) {
        _uiState.update {
            it.copy(
                lensFacing = newLensFacing,
                isFlashEnabled = false
            )
        }
    }

    fun toggleLensFacing() {
        val nextLens = if (_uiState.value.lensFacing == CameraSelector.LENS_FACING_BACK) {
            CameraSelector.LENS_FACING_FRONT
        } else {
            CameraSelector.LENS_FACING_BACK
        }
        onCameraSwitched(nextLens)
    }

    fun onCaptureStarted() {
        _uiState.update {
            it.copy(isCapturing = true, statusMessage = null)
        }
    }

    fun onCaptureSuccess(message: String = "Frame captured") {
        _uiState.update {
            it.copy(isCapturing = false, statusMessage = message)
        }
    }

    fun onCaptureError(errorMessage: String) {
        _uiState.update {
            it.copy(isCapturing = false, statusMessage = errorMessage)
        }
    }

    fun updateDetectedCount(count: Int) {
        _uiState.update {
            it.copy(detectedCount = count.coerceAtLeast(0))
        }
    }

    fun updateDetectionResults(results: DetectionResults) {
        _uiState.update {
            it.copy(
                detectedCount = results.totalCount,
                detections = results.detections,
                classCounts = results.classCounts,
                sourceWidth = results.sourceWidth,
                sourceHeight = results.sourceHeight,
                inferenceTimeMs = results.inferenceTimeMs
            )
        }
    }

    fun clearStatusMessage() {
        _uiState.update {
            it.copy(statusMessage = null)
        }
    }

    private companion object {
        const val MIN_THRESHOLD = 0.1f
        const val MAX_THRESHOLD = 0.95f
    }
}
