package com.rishabhgarg.livecount.core.camera

import android.util.Size
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageCapture
import androidx.camera.view.PreviewView

data class CameraConfig(
    val lensFacing: Int = CameraSelector.LENS_FACING_BACK,
    val previewScaleType: PreviewView.ScaleType = PreviewView.ScaleType.FILL_CENTER,
    val targetAnalysisSize: Size = Size(640, 480),
    val outputImageFormat: Int = ImageAnalysis.OUTPUT_IMAGE_FORMAT_RGBA_8888,
    val backpressureStrategy: Int = ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST,
    val captureMode: Int = ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY,
    val flashMode: Int = ImageCapture.FLASH_MODE_OFF,
    val initialLinearZoom: Float = 0f
)
