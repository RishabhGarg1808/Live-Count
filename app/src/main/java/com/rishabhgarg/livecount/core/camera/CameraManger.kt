package com.rishabhgarg.livecount.core.camera

import android.content.Context
import android.util.Log
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine

class CameraManger(
    private val context: Context,
    private val externalAnalysisExecutor: ExecutorService? = null,
) {
    private var cameraProvider: ProcessCameraProvider? = null
    private var camera: Camera? = null
    private var preview: Preview? = null
    private var imageCapture: ImageCapture? = null
    private var imageAnalysis: ImageAnalysis? = null

    private var ownedAnalysisExecutor: ExecutorService? = null

    private var currentLifecycleOwner: LifecycleOwner? = null
    private var currentPreviewView: PreviewView? = null
    private var currentAnalyzer: ImageAnalysis.Analyzer? = null
    private var currentConfig: CameraConfig = CameraConfig()

    private var isTorchEnabled: Boolean = false

    private fun getOrCreateAnalysisExecutor(): ExecutorService {
        externalAnalysisExecutor?.let { return it }
        val existing = ownedAnalysisExecutor
        if (existing != null && !existing.isShutdown) {
            return existing
        }
        return Executors.newSingleThreadExecutor().also {
            ownedAnalysisExecutor = it
        }
    }

    suspend fun startCamera(
        lifecycleOwner: LifecycleOwner,
        previewView: PreviewView,
        analyzer: ImageAnalysis.Analyzer? = null,
        config: CameraConfig = CameraConfig()
    ) {
        currentLifecycleOwner = lifecycleOwner
        currentPreviewView = previewView
        currentAnalyzer = analyzer
        currentConfig = config

        val provider = cameraProvider ?: context.getCameraProvider().also {
            cameraProvider = it
        }

        bindUseCases(provider, lifecycleOwner, previewView, analyzer, config)
    }

    fun stopCamera() {
        camera?.cameraControl?.enableTorch(false)
        isTorchEnabled = false
        imageAnalysis?.clearAnalyzer()
        cameraProvider?.unbindAll()
        camera = null
        preview = null
        imageCapture = null
        imageAnalysis = null
    }

    fun switchCamera() {
        val provider = cameraProvider ?: return
        val lifecycleOwner = currentLifecycleOwner ?: return
        val previewView = currentPreviewView ?: return

        val targetLensFacing = if (currentConfig.lensFacing == CameraSelector.LENS_FACING_BACK) {
            CameraSelector.LENS_FACING_FRONT
        } else {
            CameraSelector.LENS_FACING_BACK
        }

        val targetSelector = CameraSelector.Builder()
            .requireLensFacing(targetLensFacing)
            .build()

        val hasTargetCamera = try {
            provider.hasCamera(targetSelector)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to check camera availability for lens $targetLensFacing", e)
            false
        }

        if (!hasTargetCamera) {
            Log.w(TAG, "Requested camera lens $targetLensFacing is not available on this device")
            return
        }

        currentConfig = currentConfig.copy(lensFacing = targetLensFacing)
        isTorchEnabled = false
        bindUseCases(provider, lifecycleOwner, previewView, currentAnalyzer, currentConfig)
    }

    fun toggleFlash(): Boolean {
        val activeCamera = camera ?: return false
        if (!activeCamera.cameraInfo.hasFlashUnit()) {
            isTorchEnabled = false
            return false
        }
        isTorchEnabled = !isTorchEnabled
        activeCamera.cameraControl.enableTorch(isTorchEnabled)
        return isTorchEnabled
    }

    fun isFlashAvailable(): Boolean = camera?.cameraInfo?.hasFlashUnit() == true

    fun getCurrentLensFacing(): Int = currentConfig.lensFacing

    fun setLinearZoom(linearZoom: Float) {
        camera?.cameraControl?.setLinearZoom(linearZoom.coerceIn(0f, 1f))
    }

    fun setExposureCompensation(index: Int) {
        val activeCamera = camera ?: return
        val range = activeCamera.cameraInfo.exposureState.exposureCompensationRange
        if (range.upper > range.lower) {
            activeCamera.cameraControl.setExposureCompensationIndex(
                index.coerceIn(range.lower, range.upper)
            )
        }
    }

    fun captureFrame(
        onImageCaptured: (ImageProxy) -> Unit,
        onError: (ImageCaptureException) -> Unit
    ) {
        val capture = imageCapture ?: return
        capture.takePicture(
            ContextCompat.getMainExecutor(context),
            object : ImageCapture.OnImageCapturedCallback() {
                override fun onCaptureSuccess(image: ImageProxy) {
                    onImageCaptured(image)
                }

                override fun onError(exception: ImageCaptureException) {
                    onError(exception)
                }
            }
        )
    }

    fun release() {
        stopCamera()
        ownedAnalysisExecutor?.shutdown()
        ownedAnalysisExecutor = null
        currentLifecycleOwner = null
        currentPreviewView = null
        currentAnalyzer = null
    }

    private fun bindUseCases(
        provider: ProcessCameraProvider,
        lifecycleOwner: LifecycleOwner,
        previewView: PreviewView,
        analyzer: ImageAnalysis.Analyzer?,
        config: CameraConfig
    ) {
        previewView.scaleType = config.previewScaleType

        val cameraSelector = CameraSelector.Builder()
            .requireLensFacing(config.lensFacing)
            .build()

        val newPreview = Preview.Builder()
            .build()
            .apply {
                surfaceProvider = previewView.surfaceProvider
            }

        val newImageCapture = ImageCapture.Builder()
            .setCaptureMode(config.captureMode)
            .setFlashMode(config.flashMode)
            .build()

        val resolutionSelector = ResolutionSelector.Builder()
            .setResolutionStrategy(
                ResolutionStrategy(
                    config.targetAnalysisSize,
                    ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER
                )
            )
            .build()

        val newImageAnalysis = analyzer?.let { frameAnalyzer ->
            ImageAnalysis.Builder()
                .setResolutionSelector(resolutionSelector)
                .setOutputImageFormat(config.outputImageFormat)
                .setBackpressureStrategy(config.backpressureStrategy)
                .build()
                .apply {
                    setAnalyzer(getOrCreateAnalysisExecutor(), frameAnalyzer)
                }
        }

        try {
            provider.unbindAll()
            camera = if (newImageAnalysis != null) {
                provider.bindToLifecycle(
                    lifecycleOwner,
                    cameraSelector,
                    newPreview,
                    newImageCapture,
                    newImageAnalysis
                )
            } else {
                provider.bindToLifecycle(
                    lifecycleOwner,
                    cameraSelector,
                    newPreview,
                    newImageCapture
                )
            }
            if (config.initialLinearZoom > 0f) {
                setLinearZoom(config.initialLinearZoom)
            }
            preview = newPreview
            imageCapture = newImageCapture
            imageAnalysis = newImageAnalysis
        } catch (e: Exception) {
            Log.e(TAG, "Use case binding failed", e)
        }
    }

    private companion object {
        const val TAG = "CameraManger"
    }
}

suspend fun Context.getCameraProvider(): ProcessCameraProvider = suspendCoroutine { continuation ->
    ProcessCameraProvider.getInstance(this).also { future ->
        future.addListener(
            { continuation.resume(future.get()) },
            ContextCompat.getMainExecutor(this)
        )
    }
}
