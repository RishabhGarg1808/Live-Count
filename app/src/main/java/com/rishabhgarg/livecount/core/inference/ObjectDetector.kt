package com.rishabhgarg.livecount.core.inference

import android.graphics.Bitmap
import com.google.ai.edge.litert.TensorBuffer
import com.rishabhgarg.livecount.core.common.Detection
import com.rishabhgarg.livecount.core.common.DetectionResults

class ObjectDetector(
    private val modelManager: ModelManager,
    private val detection: Detection,
    private val nms: NMS = NMS(),
) : AutoCloseable {

    private val model = modelManager.getCompliedModel()
    private val inputBuffers = mutableListOf<TensorBuffer>()
    private val outputBuffers = mutableListOf<TensorBuffer>()
    private val inferenceLock = Any()

    @Volatile
    private var isClosed = false

    init {
        try {
            inputBuffers += model.createInputBuffers()
            outputBuffers += model.createOutputBuffers()
            warmUp()
        } catch (e: Exception) {
            close()
            throw e
        }
    }

    fun detect(
        bitmap: Bitmap,
        confidenceThreshold: Float = detection.detectionSettings.confidenceThreshold,
        iouThreshold: Float = detection.detectionSettings.iouThreshold,
        maxDetections: Int = detection.detectionSettings.maxDetections,
    ): DetectionResults {
        val settings = detection.detectionSettings
        val inputFloat = detection.preProcess(bitmap)

        val startNs = System.nanoTime()
        val rawOutput = synchronized(inferenceLock) {
            check(!isClosed) { "ObjectDetector has been closed" }
            val inputBuffer = inputBuffers.firstOrNull()
                ?: error("Model has no allocated input buffers")
            detection.toTensor(inputFloat, inputBuffer)
            model.run(inputBuffers, outputBuffers)
            outputBuffers.firstOrNull()?.readFloat()
                ?: error("Model has no allocated output buffers")
        }
        val elapsedMs = (System.nanoTime() - startNs) / 1_000_000L

        return DetectionResults.postProcess(
            rawOutput = rawOutput,
            labels = modelManager.getLabels(),
            settings = settings,
            sourceWidth = bitmap.width,
            sourceHeight = bitmap.height,
            confidenceThreshold = confidenceThreshold,
            iouThreshold = iouThreshold,
            maxDetections = maxDetections,
            inferenceTimeMs = elapsedMs,
            nms = nms,
        )
    }

    private fun warmUp() {
        val settings = detection.detectionSettings
        val inputSize = settings.targetWidth * settings.targetHeight * 3
        val inputBuffer = inputBuffers.firstOrNull() ?: return
        inputBuffer.writeFloat(FloatArray(inputSize))
        model.run(inputBuffers, outputBuffers)
        outputBuffers.firstOrNull()?.readFloat()
    }

    override fun close() {
        synchronized(inferenceLock) {
            if (isClosed) return
            isClosed = true
            (inputBuffers + outputBuffers).forEach { it.close() }
            inputBuffers.clear()
            outputBuffers.clear()
        }
    }
}