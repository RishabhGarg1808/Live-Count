package com.rishabhgarg.livecount.feature.live

import android.graphics.Bitmap
import android.widget.Toast
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Camera
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rishabhgarg.livecount.core.camera.CameraConfig
import com.rishabhgarg.livecount.core.camera.CameraFrameAnalyzer
import com.rishabhgarg.livecount.core.camera.CameraManger
import com.rishabhgarg.livecount.core.camera.toRotatedBitmap
import com.rishabhgarg.livecount.core.common.Detection
import com.rishabhgarg.livecount.core.common.DetectionResults
import com.rishabhgarg.livecount.core.common.DetectionSettings
import com.rishabhgarg.livecount.core.inference.ModelManager
import com.rishabhgarg.livecount.core.inference.ObjectDetector
import com.rishabhgarg.livecount.feature.settings.SettingsUiState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.Executors
import kotlin.math.roundToInt

@Composable
fun LiveScreen(
    liveScreenViewModel: LiveScreenViewModel,
    settingsUiState: SettingsUiState = SettingsUiState(),
    onIouThresholdChange: (Float) -> Unit = liveScreenViewModel::updateIouThreshold,
    onConfidenceThresholdChange: (Float) -> Unit = liveScreenViewModel::updateConfidenceThreshold,
    onCaptureSaved: (DetectionResults, String) -> Unit = { _, _ -> },
    onSettingsClick: () -> Unit = {},
    onHistoryClick: () -> Unit = {},
) {
    val context = LocalContext.current
    val uiState by liveScreenViewModel.uiState.collectAsStateWithLifecycle()
    val coroutineScope = rememberCoroutineScope()
    val inferenceExecutor = remember { Executors.newSingleThreadExecutor() }
    val inferenceDispatcher = remember(inferenceExecutor) {
        inferenceExecutor.asCoroutineDispatcher()
    }
    val cameraManager = remember(context, inferenceExecutor) {
        CameraManger(
            context = context,
            externalAnalysisExecutor = inferenceExecutor,
        )
    }

    var modelManager by remember { mutableStateOf<ModelManager?>(null) }
    var objectDetector by remember { mutableStateOf<ObjectDetector?>(null) }
    var frameAnalyzer by remember { mutableStateOf<CameraFrameAnalyzer?>(null) }

    LaunchedEffect(settingsUiState) {
        liveScreenViewModel.applySettings(settingsUiState)
    }

    LaunchedEffect(settingsUiState.useGpuAcceleration) {
        val previousAnalyzer = frameAnalyzer
        val previousDetector = objectDetector
        val previousManager = modelManager
        frameAnalyzer = null
        objectDetector = null
        modelManager = null
        previousAnalyzer?.close()

        withContext(inferenceDispatcher) {
            previousDetector?.close()
            previousManager?.close()
            try {
                val manager = ModelManager(
                    context = context.applicationContext,
                    useGpu = settingsUiState.useGpuAcceleration,
                )
                val settings = DetectionSettings(
                    targetWidth = 640,
                    targetHeight = 640,
                    useNchw = true,
                )
                val detector = ObjectDetector(
                    modelManager = manager,
                    detection = Detection(settings),
                )
                val analyzer = CameraFrameAnalyzer(
                    objectDetector = detector,
                    confidenceThresholdProvider = {
                        liveScreenViewModel.uiState.value.confidenceThreshold
                    },
                    iouThresholdProvider = {
                        liveScreenViewModel.uiState.value.iouThreshold
                    },
                    maxDetectionsProvider = {
                        liveScreenViewModel.uiState.value.maxDetections
                    },
                    onResults = { results ->
                        liveScreenViewModel.updateDetectionResults(results)
                    },
                )
                modelManager = manager
                objectDetector = detector
                frameAnalyzer = analyzer
            } catch (e: Exception) {
                liveScreenViewModel.onCaptureError(
                    e.message ?: "Failed to initialize detector"
                )
            }
        }
    }

    LaunchedEffect(uiState.statusMessage) {
        val message = uiState.statusMessage ?: return@LaunchedEffect
        Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
        liveScreenViewModel.clearStatusMessage()
    }

    DisposableEffect(cameraManager) {
        onDispose {
            cameraManager.release()
            frameAnalyzer?.close()
            CoroutineScope(inferenceDispatcher).launch {
                try {
                    objectDetector?.close()
                    modelManager?.close()
                } finally {
                    inferenceDispatcher.close()
                }
            }
        }
    }

    CameraScreen(
        uiState = uiState,
        onSettingsClick = onSettingsClick,
        onHistoryClick = onHistoryClick,
        onFlashToggle = {
            val enabled = cameraManager.toggleFlash()
            liveScreenViewModel.setFlashEnabled(enabled)
        },
        onCameraSwitched = {
            cameraManager.switchCamera()
            liveScreenViewModel.onCameraSwitched(cameraManager.getCurrentLensFacing())
            liveScreenViewModel.updateFlashAvailability(cameraManager.isFlashAvailable())
        },
        onCaptureClicked = {
            if (!uiState.isCapturing) {
                liveScreenViewModel.onCaptureStarted()
                cameraManager.captureFrame(
                    onImageCaptured = { imageProxy ->
                        val bitmap = try {
                            imageProxy.toRotatedBitmap()
                        } catch (e: Exception) {
                            imageProxy.close()
                            liveScreenViewModel.onCaptureError(
                                e.message ?: "Failed to process captured frame"
                            )
                            return@captureFrame
                        }
                        imageProxy.close()

                        coroutineScope.launch {
                            try {
                                val detector = objectDetector
                                if (detector == null) {
                                    liveScreenViewModel.onCaptureError("Detector is not ready yet")
                                    return@launch
                                }
                                val (result, savedPath) = withContext(inferenceDispatcher) {
                                    val detectionResult = detector.detect(
                                        bitmap = bitmap,
                                        confidenceThreshold = liveScreenViewModel.uiState.value.confidenceThreshold,
                                        iouThreshold = liveScreenViewModel.uiState.value.iouThreshold,
                                        maxDetections = liveScreenViewModel.uiState.value.maxDetections,
                                    )
                                    val capturePath = saveCaptureBitmap(
                                        capturesDir = File(context.filesDir, "captures"),
                                        bitmap = bitmap,
                                    )
                                    detectionResult to capturePath
                                }
                                liveScreenViewModel.updateDetectionResults(result)
                                onCaptureSaved(result, savedPath)
                                liveScreenViewModel.onCaptureSuccess(
                                    "Saved ${result.totalCount} detected objects"
                                )
                            } catch (e: Exception) {
                                liveScreenViewModel.onCaptureError(
                                    e.message ?: "Failed to detect captured frame"
                                )
                            } finally {
                                if (!bitmap.isRecycled) {
                                    bitmap.recycle()
                                }
                            }
                        }
                    },
                    onError = { exception ->
                        liveScreenViewModel.onCaptureError(
                            exception.message ?: "Failed to capture frame"
                        )
                    }
                )
            }
        },
        onIouThresholdChange = onIouThresholdChange,
        onConfidenceThresholdChange = onConfidenceThresholdChange,
        previewContent = {
            CameraPreview(
                cameraManager = cameraManager,
                analyzer = frameAnalyzer,
                initialLensFacing = uiState.lensFacing,
                onCameraReady = {
                    liveScreenViewModel.updateFlashAvailability(cameraManager.isFlashAvailable())
                }
            )
            DetectionOverlay(
                detections = uiState.detections,
                sourceWidth = uiState.sourceWidth,
                sourceHeight = uiState.sourceHeight,
                isFrontCamera = uiState.lensFacing == CameraSelector.LENS_FACING_FRONT,
                showBoundingBoxes = uiState.showBoundingBoxes,
                showConfidenceScore = uiState.showConfidenceScore,
                modifier = Modifier.fillMaxSize(),
            )
        }
    )
}

@Composable
fun CameraScreen(
    uiState: LiveUiState,
    onSettingsClick: () -> Unit,
    onHistoryClick: () -> Unit,
    onFlashToggle: () -> Unit,
    onCameraSwitched: () -> Unit,
    onCaptureClicked: () -> Unit,
    onIouThresholdChange: (Float) -> Unit,
    onConfidenceThresholdChange: (Float) -> Unit,
    previewContent: @Composable () -> Unit = {}
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.DarkGray)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onSettingsClick) {
                Icon(
                    imageVector = Icons.Default.Settings,
                    contentDescription = "Settings",
                    tint = Color.White,
                    modifier = Modifier.size(24.dp)
                )
            }

            Surface(
                color = Color.Black.copy(alpha = 0.45f),
                shape = MaterialTheme.shapes.large
            ) {
                Text(
                    text = "Count: ${uiState.detectedCount}",
                    color = Color.White,
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                )
            }

            IconButton(onClick = onHistoryClick) {
                Icon(
                    imageVector = Icons.Default.History,
                    contentDescription = "History",
                    tint = Color.White,
                    modifier = Modifier.size(24.dp)
                )
            }
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(Color.Black)
                .clipToBounds()
        ) {
            previewContent()
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp, start = 16.dp, end = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onFlashToggle,
                enabled = uiState.isFlashAvailable
            ) {
                Icon(
                    imageVector = if (uiState.isFlashEnabled) {
                        Icons.Default.FlashOn
                    } else {
                        Icons.Default.FlashOff
                    },
                    contentDescription = "Flash",
                    tint = if (uiState.isFlashAvailable) {
                        Color.White
                    } else {
                        Color.White.copy(alpha = 0.38f)
                    },
                    modifier = Modifier.size(30.dp)
                )
            }

            IconButton(
                onClick = onCaptureClicked,
                enabled = !uiState.isCapturing
            ) {
                Icon(
                    imageVector = Icons.Default.Camera,
                    contentDescription = "Capture",
                    tint = Color.White,
                    modifier = Modifier.size(48.dp)
                )
            }

            IconButton(onClick = onCameraSwitched) {
                Icon(
                    imageVector = Icons.Default.Cameraswitch,
                    contentDescription = "Camera Switch",
                    tint = Color.White,
                    modifier = Modifier.size(30.dp)
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("IoU Threshold", color = Color.White)
                Text("${(uiState.iouThreshold * 100).roundToInt()}%", color = Color.White)
            }
            Slider(
                value = uiState.iouThreshold,
                onValueChange = onIouThresholdChange,
                valueRange = 0.1f..0.95f
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Confidence Threshold", color = Color.White)
                Text("${(uiState.confidenceThreshold * 100).roundToInt()}%", color = Color.White)
            }
            Slider(
                value = uiState.confidenceThreshold,
                onValueChange = onConfidenceThresholdChange,
                valueRange = 0.1f..0.95f
            )
        }
    }
}

@Composable
fun CameraPreview(
    cameraManager: CameraManger,
    analyzer: ImageAnalysis.Analyzer?,
    initialLensFacing: Int,
    onCameraReady: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val previewView = remember { PreviewView(context) }
    val lifecycleOwner = LocalLifecycleOwner.current

    LaunchedEffect(cameraManager, analyzer) {
        cameraManager.startCamera(
            lifecycleOwner = lifecycleOwner,
            analyzer = analyzer,
            previewView = previewView,
            config = CameraConfig(lensFacing = initialLensFacing)
        )
        onCameraReady()
    }

    AndroidView(
        factory = { previewView },
        modifier = modifier.fillMaxSize()
    )
}

@Preview(showBackground = true)
@Composable
fun LiveScreenPreview() {
    CameraScreen(
        uiState = LiveUiState(),
        onSettingsClick = {},
        onHistoryClick = {},
        onFlashToggle = {},
        onCameraSwitched = {},
        onCaptureClicked = {},
        onIouThresholdChange = {},
        onConfidenceThresholdChange = {}
    )
}

private fun saveCaptureBitmap(
    capturesDir: File,
    bitmap: Bitmap,
): String {
    return try {
        if (!capturesDir.exists()) {
            capturesDir.mkdirs()
        }
        val outputFile = File(capturesDir, "capture_${System.currentTimeMillis()}.jpg")
        FileOutputStream(outputFile).use { stream ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, 90, stream)
        }
        outputFile.absolutePath
    } catch (_: Exception) {
        ""
    }
}
