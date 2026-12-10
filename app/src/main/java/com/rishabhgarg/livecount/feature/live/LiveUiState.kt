package com.rishabhgarg.livecount.feature.live

import androidx.camera.core.CameraSelector
import com.rishabhgarg.livecount.core.common.DetectedObject

data class LiveUiState(
    val confidenceThreshold: Float = 0.5f,
    val iouThreshold: Float = 0.5f,
    val maxDetections: Int = 25,
    val useGpuAcceleration: Boolean = true,
    val showBoundingBoxes: Boolean = true,
    val showConfidenceScore: Boolean = true,
    val autoSaveCaptures: Boolean = false,
    val lensFacing: Int = CameraSelector.LENS_FACING_BACK,
    val isFlashEnabled: Boolean = false,
    val isFlashAvailable: Boolean = false,
    val isCapturing: Boolean = false,
    val detectedCount: Int = 0,
    val detections: List<DetectedObject> = emptyList(),
    val classCounts: Map<String, Int> = emptyMap(),
    val sourceWidth: Int = 0,
    val sourceHeight: Int = 0,
    val inferenceTimeMs: Long = 0L,
    val statusMessage: String? = null
)
