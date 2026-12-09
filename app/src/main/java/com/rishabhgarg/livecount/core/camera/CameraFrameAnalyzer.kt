package com.rishabhgarg.livecount.core.camera

import android.graphics.Bitmap
import android.graphics.Matrix
import android.util.Log
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import com.rishabhgarg.livecount.core.common.DetectionResults
import com.rishabhgarg.livecount.core.inference.ObjectDetector

class CameraFrameAnalyzer(
    private val objectDetector: ObjectDetector,
    private val confidenceThresholdProvider: () -> Float = { 0.5f },
    private val iouThresholdProvider: () -> Float = { 0.5f },
    private val maxDetectionsProvider: () -> Int = { 25 },
    private val onResults: (DetectionResults) -> Unit,
    private val onError: (Throwable) -> Unit = { error ->
        Log.e(TAG, "Frame analysis failed", error)
    },
) : ImageAnalysis.Analyzer, AutoCloseable {

    @Volatile
    private var isClosed = false

    override fun analyze(image: ImageProxy) {
        analyzeImage(image)
    }

    fun analyzeImage(image: ImageProxy) {
        if (isClosed) {
            image.close()
            return
        }

        val bitmap: Bitmap = try {
            image.toRotatedBitmap()
        } catch (e: Exception) {
            onError(e)
            return
        } finally {
            image.close()
        }

        try {
            if (isClosed) return
            val results = objectDetector.detect(
                bitmap = bitmap,
                confidenceThreshold = confidenceThresholdProvider(),
                iouThreshold = iouThresholdProvider(),
                maxDetections = maxDetectionsProvider(),
            )
            if (!isClosed) {
                onResults(results)
            }
        } catch (e: Exception) {
            if (!isClosed) {
                onError(e)
            }
        } finally {
            if (!bitmap.isRecycled) {
                bitmap.recycle()
            }
        }
    }

    override fun close() {
        isClosed = true
    }

    private fun ImageProxy.toRotatedBitmap(): Bitmap {
        val rawBitmap = toBitmap()
        val rotationDegrees = imageInfo.rotationDegrees
        if (rotationDegrees == 0) {
            return rawBitmap
        }

        val matrix = Matrix().apply {
            postRotate(rotationDegrees.toFloat())
        }
        return try {
            val rotated = Bitmap.createBitmap(
                rawBitmap,
                0,
                0,
                rawBitmap.width,
                rawBitmap.height,
                matrix,
                true,
            )
            if (rotated !== rawBitmap && !rawBitmap.isRecycled) {
                rawBitmap.recycle()
            }
            rotated
        } catch (t: Throwable) {
            if (!rawBitmap.isRecycled) {
                rawBitmap.recycle()
            }
            throw t
        }
    }

    private companion object {
        const val TAG = "CameraFrameAnalyzer"
    }
}