package com.rishabhgarg.livecount

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContract
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.rishabhgarg.livecount.ui.theme.LiveCountTheme
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine
import androidx.camera.core.Preview
import androidx.camera.view.PreviewView
import androidx.compose.runtime.remember
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.LocalLifecycleOwner

class MainActivity : ComponentActivity() {
    private val requestCameraPermission =
        registerForActivityResult(
            ActivityResultContracts.RequestPermission()
        ){isGranted ->
            if (isGranted){
                openCamera()
            }else{
                Toast.makeText(
                    this,
                    "Camera Permissions are required for this app to fucntion",
                    Toast.LENGTH_LONG
                ).show()
            }

        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        when {
            hasCameraPerms() -> {
                openCamera()
            }

            ActivityCompat.shouldShowRequestPermissionRationale(
                this,
                Manifest.permission.CAMERA
            ) ->  {
                Toast.makeText(
                    this,
                    "Camera Permission Denied",
                    Toast.LENGTH_SHORT).show()
            }
            else -> {
            requestCameraPerms()
            }
        }
    }



    fun hasCameraPerms() : Boolean {
        return ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun requestCameraPerms(){
        requestCameraPermission.launch(
            Manifest.permission.CAMERA
        )
    }

    fun openCamera(){
        setContent {
            CameraPreview(

            )
        }
    }

    suspend fun Context.getCameraProvider() : ProcessCameraProvider =
        suspendCoroutine { continuation ->
            ProcessCameraProvider.getInstance(this).also { future ->
                future.addListener(
                    { continuation.resume(future.get()) },
                    ContextCompat.getMainExecutor(this),
                )
            }
        }

    @Composable
    fun CameraPreview(
        modifier: Modifier = Modifier,
        lensFacing: Int = CameraSelector.LENS_FACING_BACK,
    ) {
        val context = LocalContext.current
        val previewView = remember{ PreviewView(context) }
        val lifecycleOwner = LocalLifecycleOwner.current

        LaunchedEffect(lensFacing) {
            val cameraProvider = context.getCameraProvider()
            val preview = Preview.Builder().build().apply{
                surfaceProvider = previewView.surfaceProvider
            }

            val cameraSelector = CameraSelector.Builder()
                .requireLensFacing(lensFacing)
                .build()


            try {
                cameraProvider.unbindAll()
                cameraProvider.bindToLifecycle(
                    lifecycleOwner,
                    cameraSelector,
                    preview
                )
            }catch (e: Exception){
                e.printStackTrace()
            }

        }

        AndroidView(
            factory = {previewView},
            modifier = modifier.fillMaxSize()
        )
    }

}

@Composable
fun Greeting(name: String, modifier: Modifier = Modifier) {
    Text(
        text = "Hello $name!",
        modifier = modifier
    )
}


