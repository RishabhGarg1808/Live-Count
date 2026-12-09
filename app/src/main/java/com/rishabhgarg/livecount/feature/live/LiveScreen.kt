package com.rishabhgarg.livecount.feature.live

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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import com.rishabhgarg.livecount.core.common.Detection
import com.rishabhgarg.livecount.core.common.DetectionSettings
import com.rishabhgarg.livecount.core.inference.ModelManager
import com.rishabhgarg.livecount.core.inference.ObjectDetector
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.Executors
import kotlin.math.roundToInt

@Composable
fun LiveScreen(
    liveScreenViewModel: LiveScreenViewModel,
    onSettingsClick: () -> Unit = {},
    onHistoryClick: () -> Unit = {}
) {
    val context = LocalContext.current
    val uiState by liveScreenViewModel.uiState.collectAsStateWithLifecycle()
    val cameraManager = remember { CameraManger(context) }
    val inferenceDispatcher = remember {
        Executors.newSingleThreadExecutor().asCoroutineDispatcher()
    }

    var modelManager by remember { mutableStateOf<ModelManager?>(null) }
    var objectDetector by remember { mutableStateOf<ObjectDetector?>(null) }
    var frameAnalyzer by remember { mutableStateOf<CameraFrameAnalyzer?>(null) }

    LaunchedEffect(Unit) {
        withContext(inferenceDispatcher) {
            try {
                val manager = ModelManager(context.applicationContext)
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
                        imageProxy.close()
                        liveScreenViewModel.onCaptureSuccess()
                    },
                    onError = { exception ->
                        liveScreenViewModel.onCaptureError(
                            exception.message ?: "Failed to capture frame"
                        )
                    }
                )
            }
        },
        onIouThresholdChange = liveScreenViewModel::updateIouThreshold,
        onConfidenceThresholdChange = liveScreenViewModel::updateConfidenceThreshold,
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
                valueRange = 0.05f..0.95f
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
                valueRange = 0.05f..0.95f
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
