package com.rishabhgarg.livecount

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContract
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.core.content.ContextCompat
import com.rishabhgarg.livecount.ui.theme.LiveCountTheme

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

        if (hasCameraPerms()){
            openCamera()
        }else{
            requestCameraPerms()
        }
        enableEdgeToEdge()
        setContent {
            LiveCountTheme {
                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    Greeting(
                        name = "Android",
                        modifier = Modifier.padding(innerPadding)
                    )
                }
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

    }
}

@Composable
fun Greeting(name: String, modifier: Modifier = Modifier) {
    Text(
        text = "Hello $name!",
        modifier = modifier
    )
}
@Composable
fun CameraPreview() {

}
@Preview(showBackground = true)
@Composable
fun GreetingPreview() {
    LiveCountTheme {
        Greeting("Android")
    }
}