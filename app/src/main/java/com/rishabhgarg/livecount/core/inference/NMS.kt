package com.rishabhgarg.livecount.core.inference

import com.rishabhgarg.livecount.core.common.BoundingBox
import kotlin.math.max
import kotlin.math.min

class NMS {

    fun nms(
        boxes: List<BoundingBox>,
        confThreshold: Float,
        iouThreshold: Float,
        maxDetections: Int = Int.MAX_VALUE,
    ): List<BoundingBox> {
        if (maxDetections <= 0) return emptyList()

        val sorted = boxes
            .filter { it.score >= confThreshold }
            .sortedByDescending { it.score }
            .toMutableList()

        val keptBoxes = mutableListOf<BoundingBox>()

        while (sorted.isNotEmpty() && keptBoxes.size < maxDetections) {
            val current = sorted.removeAt(0)
            keptBoxes.add(current)

            val iterator = sorted.iterator()
            while (iterator.hasNext()) {
                val nextBox = iterator.next()
                if (current.classId == nextBox.classId &&
                    calculateIoU(current, nextBox) > iouThreshold
                ) {
                    iterator.remove()
                }
            }
        }
        return keptBoxes
    }

    fun calculateIoU(boxA: BoundingBox, boxB: BoundingBox): Float {
        val interX1 = max(boxA.x1, boxB.x1)
        val interY1 = max(boxA.y1, boxB.y1)
        val interX2 = min(boxA.x2, boxB.x2)
        val interY2 = min(boxA.y2, boxB.y2)

        val width = max(0f, interX2 - interX1)
        val height = max(0f, interY2 - interY1)

        val intersectionArea = width * height
        val unionArea = boxA.area + boxB.area - intersectionArea

        return if (unionArea <= 0f) 0f else intersectionArea / unionArea
    }
}