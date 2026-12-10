package com.rishabhgarg.livecount

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings as AndroidSettings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.rishabhgarg.livecount.app.LiveCountApplication
import com.rishabhgarg.livecount.feature.history.HistoryViewModel
import com.rishabhgarg.livecount.feature.live.LiveScreenViewModel
import com.rishabhgarg.livecount.feature.settings.SettingsViewModel
import com.rishabhgarg.livecount.navigation.CameraPermissionScreen
import com.rishabhgarg.livecount.navigation.LiveCountApp
import com.rishabhgarg.livecount.ui.theme.LiveCountTheme

class MainActivity : ComponentActivity() {
    private val appContainer by lazy {
        (application as LiveCountApplication).container
    }

    private val liveScreenViewModel: LiveScreenViewModel by viewModels()
    private val settingsViewModel: SettingsViewModel by viewModels {
        appContainer.settingsViewModelFactory
    }
    private val historyViewModel: HistoryViewModel by viewModels {
        appContainer.historyViewModelFactory
    }

    private var hasCameraPermission by mutableStateOf(false)
    private var shouldShowRationale by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        refreshPermissionState()

        setContent {
            LiveCountTheme {
                val permissionLauncher = rememberLauncherForActivityResult(
                    ActivityResultContracts.RequestPermission(),
                ) { isGranted ->
                    hasCameraPermission = isGranted
                    shouldShowRationale = !isGranted &&
                        ActivityCompat.shouldShowRequestPermissionRationale(
                            this,
                            Manifest.permission.CAMERA,
                        )
                    if (!isGranted) {
                        Toast.makeText(
                            this,
                            "Camera permission is required for live object counting",
                            Toast.LENGTH_LONG,
                        ).show()
                    }
                }

                var hasRequestedOnLaunch by rememberSaveable { mutableStateOf(false) }
                LaunchedEffect(hasCameraPermission, shouldShowRationale) {
                    if (!hasCameraPermission && !shouldShowRationale && !hasRequestedOnLaunch) {
                        hasRequestedOnLaunch = true
                        permissionLauncher.launch(Manifest.permission.CAMERA)
                    }
                }

                if (hasCameraPermission) {
                    LiveCountApp(
                        liveScreenViewModel = liveScreenViewModel,
                        settingsViewModel = settingsViewModel,
                        historyViewModel = historyViewModel,
                    )
                } else {
                    CameraPermissionScreen(
                        shouldShowRationale = shouldShowRationale,
                        onRequestPermission = {
                            permissionLauncher.launch(Manifest.permission.CAMERA)
                        },
                        onOpenSettings = ::openAppSettings,
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        refreshPermissionState()
    }

    private fun refreshPermissionState() {
        hasCameraPermission = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.CAMERA,
        ) == PackageManager.PERMISSION_GRANTED
        shouldShowRationale = !hasCameraPermission &&
            ActivityCompat.shouldShowRequestPermissionRationale(
                this,
                Manifest.permission.CAMERA,
            )
    }

    private fun openAppSettings() {
        val intent = Intent(
            AndroidSettings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.fromParts("package", packageName, null),
        )
        startActivity(intent)
    }
}
