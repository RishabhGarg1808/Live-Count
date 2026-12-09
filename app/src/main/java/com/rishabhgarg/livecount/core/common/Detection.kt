package com.rishabhgarg.livecount.core.common

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.os.Build
import androidx.core.graphics.createBitmap
import androidx.core.graphics.scale
import com.google.ai.edge.litert.TensorBuffer

class Detection(
    val detectionSettings: DetectionSettings
) {
    // Accepts in format width, height
    fun resize(bitmap: Bitmap): Bitmap {
        val targetWidth = detectionSettings.targetWidth
        val targetHeight = detectionSettings.targetHeight

        require(targetWidth > 0 && targetHeight > 0)

        val sourceBitmap = if (
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            bitmap.config == Bitmap.Config.HARDWARE
        ) {
            bitmap.copy(Bitmap.Config.ARGB_8888, false)
        } else {
            bitmap
        }

        val width = sourceBitmap.width
        val height = sourceBitmap.height

        val scale = minOf(
            targetHeight.toFloat() / height,
            targetWidth.toFloat() / width
        )

        val resizedWidth = (width * scale).toInt().coerceAtLeast(1)
        val resizedHeight = (height * scale).toInt().coerceAtLeast(1)

        val resized = sourceBitmap.scale(
            resizedWidth,
            resizedHeight,
            true
        )

        val output = createBitmap(targetWidth, targetHeight)
        val canvas = Canvas(output)

        canvas.drawColor(
            Color.rgb(
                detectionSettings.letterBoxPadding,
                detectionSettings.letterBoxPadding,
                detectionSettings.letterBoxPadding
            )
        )

        val left = (targetWidth - resizedWidth) / 2f
        val top = (targetHeight - resizedHeight) / 2f

        canvas.drawBitmap(
            resized,
            left,
            top,
            null
        )

        if (resized !== sourceBitmap) {
            resized.recycle()
        }
        if (sourceBitmap !== bitmap) {
            sourceBitmap.recycle()
        }

        return output
    }

    fun normalize(bitmap: Bitmap): FloatArray {
        val width = bitmap.width
        val height = bitmap.height

        val pixels = IntArray(width * height)
        bitmap.getPixels(
            pixels,
            0,
            width,
            0,
            0,
            width,
            height
        )

        val input = FloatArray(width * height * 3)
        var index = 0

        for (pixel in pixels) {
            val r = (pixel shr 16) and 0xFF
            val g = (pixel shr 8) and 0xFF
            val b = pixel and 0xFF

            input[index++] = r / 255.0f
            input[index++] = g / 255.0f
            input[index++] = b / 255.0f
        }

        return input
    }

    fun toNCHW(
        nhwc: FloatArray,
        width: Int = detectionSettings.targetWidth,
        height: Int = detectionSettings.targetHeight
    ): FloatArray {
        val planeSize = width * height
        require(nhwc.size == planeSize * 3) {
            "Expected NHWC input of size ${planeSize * 3}, got ${nhwc.size}"
        }

        val nchw = FloatArray(planeSize * 3)
        val gOffset = planeSize
        val bOffset = planeSize * 2

        for (i in 0 until planeSize) {
            val nhwcIndex = i * 3
            nchw[i] = nhwc[nhwcIndex]
            nchw[gOffset + i] = nhwc[nhwcIndex + 1]
            nchw[bOffset + i] = nhwc[nhwcIndex + 2]
        }

        return nchw
    }

    fun toTensor(input: FloatArray, inputBuffer: TensorBuffer): TensorBuffer {
        inputBuffer.writeFloat(input)
        return inputBuffer
    }

    fun preProcess(bitmap: Bitmap): FloatArray {
        val resized = resize(bitmap)
        val normalized = try {
            normalize(resized)
        } finally {
            if (resized !== bitmap) {
                resized.recycle()
            }
        }
        return if (detectionSettings.useNchw) {
            toNCHW(normalized)
        } else {
            normalized
        }
    }
}