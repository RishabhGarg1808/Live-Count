package com.rishabhgarg.livecount.core.common

import com.rishabhgarg.livecount.core.inference.NMS

data class DetectedObject(
    val boundingBox: BoundingBox,
    val label: String,
    val confidence: Float,
    val classId: Int,
)

data class DetectionResults(
    val detections: List<DetectedObject> = emptyList(),
    val classCounts: Map<String, Int> = emptyMap(),
    val totalCount: Int = detections.size,
    val averageConfidence: Float = if (detections.isEmpty()) {
        0f
    } else {
        detections.sumOf { it.confidence.toDouble() }.toFloat() / detections.size
    },
    val sourceWidth: Int = 0,
    val sourceHeight: Int = 0,
    val inferenceTimeMs: Long = 0L,
) {
    companion object {
        private const val END_TO_END_STRIDE = 6
        private const val MAX_END_TO_END_ROWS = 1000

        fun postProcess(
            rawOutput: FloatArray,
            labels: List<String>,
            settings: DetectionSettings,
            sourceWidth: Int,
            sourceHeight: Int,
            confidenceThreshold: Float = settings.confidenceThreshold,
            iouThreshold: Float = settings.iouThreshold,
            maxDetections: Int = settings.maxDetections,
            inferenceTimeMs: Long = 0L,
            nms: NMS = NMS(),
        ): DetectionResults {
            if (rawOutput.isEmpty() || sourceWidth <= 0 || sourceHeight <= 0) {
                return DetectionResults(
                    sourceWidth = sourceWidth,
                    sourceHeight = sourceHeight,
                    inferenceTimeMs = inferenceTimeMs,
                )
            }

            val rawCandidates = when {
                isEndToEndOutput(rawOutput, labels.size) -> {
                    parseEndToEndOutput(rawOutput, labels.size, confidenceThreshold)
                }

                labels.isNotEmpty() && rawOutput.size % (4 + labels.size) == 0 -> {
                    parseRawYoloOutput(rawOutput, labels.size, confidenceThreshold)
                }

                else -> emptyList()
            }

            if (rawCandidates.isEmpty()) {
                return DetectionResults(
                    sourceWidth = sourceWidth,
                    sourceHeight = sourceHeight,
                    inferenceTimeMs = inferenceTimeMs,
                )
            }

            val normalizedInputBoxes = normalizeToModelPixels(
                boxes = rawCandidates,
                targetWidth = settings.targetWidth,
                targetHeight = settings.targetHeight,
            )

            val keptBoxes = nms.nms(
                boxes = normalizedInputBoxes,
                confThreshold = confidenceThreshold,
                iouThreshold = iouThreshold,
                maxDetections = maxDetections,
            )

            val mappedBoxes = mapToNormalizedImageCoords(
                boxes = keptBoxes,
                targetWidth = settings.targetWidth,
                targetHeight = settings.targetHeight,
                sourceWidth = sourceWidth,
                sourceHeight = sourceHeight,
            )

            val detections = mappedBoxes.map { box ->
                val label = labels.getOrElse(box.classId) { "Class ${box.classId}" }
                DetectedObject(
                    boundingBox = box,
                    label = label,
                    confidence = box.score,
                    classId = box.classId,
                )
            }

            val counts = detections.groupingBy { it.label }.eachCount()

            return DetectionResults(
                detections = detections,
                classCounts = counts,
                totalCount = detections.size,
                sourceWidth = sourceWidth,
                sourceHeight = sourceHeight,
                inferenceTimeMs = inferenceTimeMs,
            )
        }

        private fun isEndToEndOutput(rawOutput: FloatArray, numClasses: Int): Boolean {
            if (rawOutput.size % END_TO_END_STRIDE != 0) return false
            val rows = rawOutput.size / END_TO_END_STRIDE
            if (rows > MAX_END_TO_END_ROWS) return false
            val rawYoloStride = 4 + numClasses
            return numClasses <= 0 || rawOutput.size % rawYoloStride != 0 || rows <= 300
        }

        private fun parseEndToEndOutput(
            rawOutput: FloatArray,
            numClasses: Int,
            confidenceThreshold: Float,
        ): List<BoundingBox> {
            val candidates = mutableListOf<BoundingBox>()
            var offset = 0
            while (offset + END_TO_END_STRIDE <= rawOutput.size) {
                val x1 = rawOutput[offset]
                val y1 = rawOutput[offset + 1]
                val x2 = rawOutput[offset + 2]
                val y2 = rawOutput[offset + 3]
                val score = rawOutput[offset + 4]
                val classId = rawOutput[offset + 5].toInt()
                offset += END_TO_END_STRIDE

                if (score >= confidenceThreshold &&
                    x2 > x1 &&
                    y2 > y1 &&
                    (numClasses <= 0 || classId in 0 until numClasses)
                ) {
                    candidates.add(
                        BoundingBox(
                            x1 = x1,
                            y1 = y1,
                            x2 = x2,
                            y2 = y2,
                            score = score,
                            classId = classId,
                        )
                    )
                }
            }
            return candidates
        }

        private fun parseRawYoloOutput(
            rawOutput: FloatArray,
            numClasses: Int,
            confidenceThreshold: Float,
        ): List<BoundingBox> {
            val stride = 4 + numClasses
            val numAnchors = rawOutput.size / stride
            if (numAnchors <= 0) return emptyList()

            val candidates = mutableListOf<BoundingBox>()
            for (anchor in 0 until numAnchors) {
                var bestClass = -1
                var bestScore = confidenceThreshold
                for (c in 0 until numClasses) {
                    val score = rawOutput[(4 + c) * numAnchors + anchor]
                    if (score >= bestScore) {
                        bestScore = score
                        bestClass = c
                    }
                }

                if (bestClass >= 0) {
                    val cx = rawOutput[anchor]
                    val cy = rawOutput[numAnchors + anchor]
                    val w = rawOutput[2 * numAnchors + anchor]
                    val h = rawOutput[3 * numAnchors + anchor]
                    val halfW = w / 2f
                    val halfH = h / 2f

                    if (w > 0f && h > 0f) {
                        candidates.add(
                            BoundingBox(
                                x1 = cx - halfW,
                                y1 = cy - halfH,
                                x2 = cx + halfW,
                                y2 = cy + halfH,
                                score = bestScore,
                                classId = bestClass,
                            )
                        )
                    }
                }
            }
            return candidates
        }

        private fun normalizeToModelPixels(
            boxes: List<BoundingBox>,
            targetWidth: Int,
            targetHeight: Int,
        ): List<BoundingBox> {
            val maxCoord = boxes.maxOfOrNull { maxOf(it.x1, it.y1, it.x2, it.y2) } ?: 0f
            val isNormalized = maxCoord <= 1.5f
            if (!isNormalized) return boxes

            val w = targetWidth.toFloat()
            val h = targetHeight.toFloat()
            return boxes.map { box ->
                box.copy(
                    x1 = box.x1 * w,
                    y1 = box.y1 * h,
                    x2 = box.x2 * w,
                    y2 = box.y2 * h,
                )
            }
        }

        private fun mapToNormalizedImageCoords(
            boxes: List<BoundingBox>,
            targetWidth: Int,
            targetHeight: Int,
            sourceWidth: Int,
            sourceHeight: Int,
        ): List<BoundingBox> {
            val scale = minOf(
                targetHeight.toFloat() / sourceHeight,
                targetWidth.toFloat() / sourceWidth,
            )
            val resizedWidth = (sourceWidth * scale).toInt().coerceAtLeast(1).toFloat()
            val resizedHeight = (sourceHeight * scale).toInt().coerceAtLeast(1).toFloat()
            val padX = (targetWidth - resizedWidth) / 2f
            val padY = (targetHeight - resizedHeight) / 2f

            return boxes.mapNotNull { box ->
                val x1 = ((box.x1 - padX) / resizedWidth).coerceIn(0f, 1f)
                val y1 = ((box.y1 - padY) / resizedHeight).coerceIn(0f, 1f)
                val x2 = ((box.x2 - padX) / resizedWidth).coerceIn(0f, 1f)
                val y2 = ((box.y2 - padY) / resizedHeight).coerceIn(0f, 1f)

                if (x2 > x1 && y2 > y1) {
                    box.copy(x1 = x1, y1 = y1, x2 = x2, y2 = y2)
                } else {
                    null
                }
            }
        }
    }
}