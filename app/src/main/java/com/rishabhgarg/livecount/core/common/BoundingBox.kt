package com.rishabhgarg.livecount.core.common

import kotlin.math.max

data class BoundingBox(
    val x1: Float,
    val y1: Float,
    val x2: Float,
    val y2: Float,
    val score: Float,
    val classId: Int = 0
) {
    val area: Float
        get() = max(0f, x2 - x1) * max(0f, y2 - y1)
}
