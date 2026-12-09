package com.rishabhgarg.livecount.feature.live

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rishabhgarg.livecount.core.common.DetectedObject
import kotlin.math.max
import kotlin.math.roundToInt

@Composable
fun DetectionOverlay(
    detections: List<DetectedObject>,
    sourceWidth: Int,
    sourceHeight: Int,
    modifier: Modifier = Modifier,
    isFrontCamera: Boolean = false,
    showBoundingBoxes: Boolean = true,
    showConfidenceScore: Boolean = true,
) {
    if (!showBoundingBoxes || detections.isEmpty() || sourceWidth <= 0 || sourceHeight <= 0) {
        return
    }

    val textMeasurer = rememberTextMeasurer()
    val labelStyle = TextStyle(
        color = Color.White,
        fontSize = 12.sp,
        fontWeight = FontWeight.SemiBold,
    )

    Canvas(modifier = modifier) {
        val scale = max(
            size.width / sourceWidth.toFloat(),
            size.height / sourceHeight.toFloat(),
        )
        val scaledWidth = sourceWidth * scale
        val scaledHeight = sourceHeight * scale
        val offsetX = (size.width - scaledWidth) / 2f
        val offsetY = (size.height - scaledHeight) / 2f
        val strokeWidth = 2.dp.toPx()
        val labelPaddingH = 6.dp.toPx()
        val labelPaddingV = 2.dp.toPx()

        detections.forEach { detection ->
            val box = detection.boundingBox
            val normX1 = if (isFrontCamera) 1f - box.x2 else box.x1
            val normX2 = if (isFrontCamera) 1f - box.x1 else box.x2

            val left = offsetX + normX1 * scaledWidth
            val top = offsetY + box.y1 * scaledHeight
            val right = offsetX + normX2 * scaledWidth
            val bottom = offsetY + box.y2 * scaledHeight

            val boxWidth = (right - left).coerceAtLeast(0f)
            val boxHeight = (bottom - top).coerceAtLeast(0f)
            if (boxWidth <= 0f || boxHeight <= 0f) return@forEach

            val boxColor = boxColorForClass(detection.classId)
            drawRect(
                color = boxColor,
                topLeft = Offset(left, top),
                size = Size(boxWidth, boxHeight),
                style = Stroke(width = strokeWidth),
            )

            val labelText = if (showConfidenceScore) {
                "${detection.label} ${(detection.confidence * 100).roundToInt()}%"
            } else {
                detection.label
            }
            val textLayout = textMeasurer.measure(
                text = labelText,
                style = labelStyle,
            )
            val badgeWidth = textLayout.size.width + labelPaddingH * 2
            val badgeHeight = textLayout.size.height + labelPaddingV * 2
            val badgeTop = (top - badgeHeight).coerceAtLeast(0f)
            val badgeLeft = left.coerceIn(0f, (size.width - badgeWidth).coerceAtLeast(0f))

            drawRect(
                color = boxColor,
                topLeft = Offset(badgeLeft, badgeTop),
                size = Size(badgeWidth, badgeHeight),
            )
            drawText(
                textLayoutResult = textLayout,
                topLeft = Offset(
                    x = badgeLeft + labelPaddingH,
                    y = badgeTop + labelPaddingV,
                ),
            )
        }
    }
}

private val OverlayColors = listOf(
    Color(0xFF00E676),
    Color(0xFF29B6F6),
    Color(0xFFFFB300),
    Color(0xFFFF5252),
    Color(0xFFAB47BC),
    Color(0xFF26A69A),
)

private fun boxColorForClass(classId: Int): Color {
    val index = (classId and Int.MAX_VALUE) % OverlayColors.size
    return OverlayColors[index]
}