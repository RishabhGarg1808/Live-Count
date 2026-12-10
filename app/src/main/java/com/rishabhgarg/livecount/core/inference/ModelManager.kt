package com.rishabhgarg.livecount.core.inference

import android.content.Context
import android.util.Log
import com.google.ai.edge.litert.Accelerator
import com.google.ai.edge.litert.CompiledModel
import com.google.ai.edge.litert.Environment

class ModelManager(
    context: Context,
    private val useGpu: Boolean = true,
) {

    private val model: CompiledModel = createModel(context.applicationContext)

    private val labels: List<String> = context.applicationContext.assets.open(
        LABELS_ASSET
    ).bufferedReader().use { it.readLines() }
        .filter { it.isNotBlank() }

    private fun createModel(context: Context): CompiledModel {
        if (useGpu) {
            try {
                return CompiledModel.create(
                    context.assets,
                    MODEL_ASSET,
                    CompiledModel.Options(Accelerator.GPU),
                    environment,
                )
            } catch (gpuError: Exception) {
                Log.w(TAG, "GPU acceleration unavailable, falling back to CPU", gpuError)
            }
        }

        return try {
            CompiledModel.create(
                context.assets,
                MODEL_ASSET,
                CompiledModel.Options(Accelerator.CPU),
                environment,
            )
        } catch (cpuError: Exception) {
            throw IllegalStateException("Failed to load model $MODEL_ASSET", cpuError)
        }
    }

    fun getCompliedModel(): CompiledModel {
        return this.model
    }

    fun getLabels(): List<String> {
        return this.labels
    }

    fun close() {
        model.close()
    }

    private companion object {
        const val TAG = "ModelManager"
        const val MODEL_ASSET = "yolo26n.tflite"
        const val LABELS_ASSET = "labels.txt"
        val environment: Environment by lazy { Environment.create() }
    }
}