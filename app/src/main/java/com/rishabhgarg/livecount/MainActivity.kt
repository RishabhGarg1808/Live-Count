package com.rishabhgarg.livecount

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.rishabhgarg.livecount.feature.history.HistoryScreen
import com.rishabhgarg.livecount.feature.history.HistoryViewModel
import com.rishabhgarg.livecount.feature.live.LiveScreen
import com.rishabhgarg.livecount.feature.live.LiveScreenViewModel
import com.rishabhgarg.livecount.feature.settings.SettingsScreen
import com.rishabhgarg.livecount.feature.settings.SettingsViewModel
import com.rishabhgarg.livecount.ui.theme.LiveCountTheme

private enum class AppDestination {
    LIVE,
    SETTINGS,
    HISTORY
}

class MainActivity : ComponentActivity() {
    private val liveScreenViewModel: LiveScreenViewModel by viewModels()
    private val settingsViewModel: SettingsViewModel by viewModels()
    private val historyViewModel: HistoryViewModel by viewModels()

    private val requestCameraPermission =
        registerForActivityResult(
            ActivityResultContracts.RequestPermission()
        ) { isGranted ->
            if (isGranted) {
                openCamera()
            } else {
                Toast.makeText(
                    this,
                    "Camera Permissions are required for this app to function",
                    Toast.LENGTH_LONG
                ).show()
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        when {
            hasCameraPerms() -> {
                openCamera()
            }

            ActivityCompat.shouldShowRequestPermissionRationale(
                this,
                Manifest.permission.CAMERA
            ) -> {
                Toast.makeText(
                    this,
                    "Camera Permission Denied",
                    Toast.LENGTH_SHORT
                ).show()
            }

            else -> {
                requestCameraPerms()
            }
        }
    }

    fun hasCameraPerms(): Boolean {
        return ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun requestCameraPerms() {
        requestCameraPermission.launch(
            Manifest.permission.CAMERA
        )
    }

    fun openCamera() {
        setContent {
            LiveCountTheme {
                var currentDestination by remember { mutableStateOf(AppDestination.LIVE) }

                BackHandler(enabled = currentDestination != AppDestination.LIVE) {
                    currentDestination = AppDestination.LIVE
                }

                when (currentDestination) {
                    AppDestination.LIVE -> LiveScreen(
                        liveScreenViewModel = liveScreenViewModel,
                        onSettingsClick = { currentDestination = AppDestination.SETTINGS },
                        onHistoryClick = { currentDestination = AppDestination.HISTORY }
                    )

                    AppDestination.SETTINGS -> SettingsScreen(
                        settingsViewModel = settingsViewModel,
                        onBackClick = { currentDestination = AppDestination.LIVE }
                    )

                    AppDestination.HISTORY -> HistoryScreen(
                        historyViewModel = historyViewModel,
                        onBackClick = { currentDestination = AppDestination.LIVE }
                    )
                }
            }
        }
    }
}
