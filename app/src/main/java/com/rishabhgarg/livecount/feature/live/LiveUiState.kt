package com.rishabhgarg.livecount.feature.live

import androidx.camera.core.CameraSelector

data class LiveUiState(
    val confidenceThreshold: Float = 0.5f,
    val iouThreshold: Float = 0.5f,
    val lensFacing: Int = CameraSelector.LENS_FACING_BACK,
    val isFlashEnabled: Boolean = false,
    val isFlashAvailable: Boolean = false,
    val isCapturing: Boolean = false,
    val detectedCount: Int = 0,
    val statusMessage: String? = null
)
