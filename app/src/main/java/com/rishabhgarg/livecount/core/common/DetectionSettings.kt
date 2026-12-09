package com.rishabhgarg.livecount.core.common

data class DetectionSettings(
    var targetWidth: Int,
    var targetHeight: Int,
    var letterBoxPadding: Int = 114,
    var useNchw: Boolean = true,
    var confidenceThreshold: Float = 0.5f,
    var iouThreshold: Float = 0.5f,
    var maxDetections: Int = 25,
)