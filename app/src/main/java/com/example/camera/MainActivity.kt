package com.example.camera

import android.graphics.Bitmap
import android.Manifest
import android.graphics.Matrix
import android.os.Bundle
import android.util.Log
import android.view.ViewGroup
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Button
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.exifinterface.media.ExifInterface
import com.example.camera.ui.theme.CameraTheme
import java.io.File

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            CameraTheme {
                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    AppNavigation(modifier = Modifier.padding(innerPadding))
                }
            }
        }
    }
}

@Composable
fun AppNavigation(modifier: Modifier = Modifier) {
    var showCamera by remember { mutableStateOf(false) }

    if (showCamera) {
        CameraScreen(
            modifier = modifier,
            onBack = { showCamera = false }
        )
    } else {
        HomeScreen(
            modifier = modifier,
            onTakePictureClick = { showCamera = true }
        )
    }
}

@Composable
fun HomeScreen(modifier: Modifier = Modifier, onTakePictureClick: () -> Unit) {
    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = androidx.compose.ui.Alignment.Center
    ) {
        Column(
            horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally,
            verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center
        ) {
            Text(
                text = "Take a picture of your hand\nmaking sure it fits within the red rectangle",
                modifier = Modifier.padding(bottom = 24.dp)
            )
            Button(onClick = onTakePictureClick) {
                Text("Take Picture")
            }
        }
    }
}

@Composable
fun CameraScreen(modifier: Modifier = Modifier, onBack: () -> Unit) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var imageCapture: ImageCapture? by remember { mutableStateOf(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var previewBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var lastPhotoFile: File? by remember { mutableStateOf(null) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (!isGranted) {
            errorMessage = "Camera permission denied"
            onBack()
        }
    }

    LaunchedEffect(Unit) {
        permissionLauncher.launch(Manifest.permission.CAMERA)
    }

    Box(modifier = modifier.fillMaxSize()) {
        AndroidView(
            factory = { ctx ->
                val previewView = PreviewView(ctx).apply {
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                    // Ensures preview matches capture framing
                    scaleType = PreviewView.ScaleType.FILL_CENTER
                }

                val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
                cameraProviderFuture.addListener({
                    val cameraProvider = cameraProviderFuture.get()

                    val resolution = android.util.Size(1280, 960) // 4:3 ratio

                    val preview = Preview.Builder()
                        .setTargetResolution(resolution)
                        .build().also {
                            it.setSurfaceProvider(previewView.surfaceProvider)
                        }

                    val capture = ImageCapture.Builder()
                        .setTargetResolution(resolution)
                        .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                        .build()
                    imageCapture = capture

                    val selector = CameraSelector.DEFAULT_BACK_CAMERA
                    try {
                        cameraProvider.unbindAll()
                        cameraProvider.bindToLifecycle(
                            lifecycleOwner,
                            selector,
                            preview,
                            capture
                        )
                    } catch (exc: Exception) {
                        Log.e("CameraScreen", "Use case binding failed", exc)
                    }
                }, ContextCompat.getMainExecutor(ctx))

                previewView
            },
            modifier = Modifier.fillMaxSize()
        )

        Box(
            modifier = Modifier
                .align(androidx.compose.ui.Alignment.Center)
                .size(250.dp, 350.dp)
                .border(3.dp, Color.Red)
        )

        Button(
            onClick = {
                val photoFile = File(
                    context.getExternalFilesDir(null),
                    "photo_${System.currentTimeMillis()}.jpg"
                )
                lastPhotoFile = photoFile
                val outputOptions = ImageCapture.OutputFileOptions.Builder(photoFile).build()
                imageCapture?.takePicture(
                    outputOptions,
                    ContextCompat.getMainExecutor(context),
                    object : ImageCapture.OnImageSavedCallback {
                        override fun onError(exc: ImageCaptureException) {
                            errorMessage = "Capture failed: ${exc.message}"
                        }

                        override fun onImageSaved(output: ImageCapture.OutputFileResults) {
                            val photoPath = photoFile.absolutePath
                            val rawBitmap = android.graphics.BitmapFactory.decodeFile(photoPath)
                            val bitmap = rotateBitmapIfRequired(photoPath, rawBitmap)

                            val detector = YoloDetector(context)
                            val result = detector.runInference(bitmap)
                            Log.d("YOLO", "First detections: ${result.take(10)}")


                            val tooDark = ImageQualityChecker.isTooDark(bitmap)
                            val blurry = ImageQualityChecker.isBlurry(bitmap)

                            if (tooDark || blurry) {
                                errorMessage = when {
                                    tooDark && blurry -> "Photo is too dark and blurry. Please retake."
                                    tooDark -> "Photo is too dark. Please retake."
                                    blurry -> "Photo is too blurry. Please retake."
                                    else -> null
                                }
                                photoFile.delete()
                                lastPhotoFile = null
                            } else {
                                try {
                                    val detector = YoloDetector(context)
                                    val result = detector.runInference(bitmap)
                                    Log.d("YOLO", "Inference done. First detections: ${result.take(10)}")

                                    val detections = YoloUtils.parseDetections(result, bitmap.width, bitmap.height)

                                    val bitmapWithBoxes = YoloUtils.drawDetections(bitmap, detections)

                                    previewBitmap = bitmapWithBoxes

                                    Log.d("YOLO", "${detections.size} detections drawn on image")

                                } catch (e: Exception) {
                                    Log.e("YOLO", " Error running model: ${e.message}")
                                    errorMessage = "Error running model: ${e.message}"
                                }
                            }
                        }
                    }
                )
            },
            modifier = Modifier
                .align(androidx.compose.ui.Alignment.BottomCenter)
                .padding(32.dp)
        ) {
            Text("Capture")
        }

        errorMessage?.let { msg ->
            androidx.compose.material3.AlertDialog(
                onDismissRequest = { errorMessage = null },
                confirmButton = {
                    Button(onClick = { errorMessage = null }) {
                        Text("OK")
                    }
                },
                title = { Text("Photo Quality Issue") },
                text = { Text(msg) }
            )
        }

        previewBitmap?.let { bmp ->
            androidx.compose.material3.AlertDialog(
                onDismissRequest = { previewBitmap = null },
                confirmButton = {
                    Button(onClick = {
                        Toast.makeText(context, "Photo saved successfully!", Toast.LENGTH_SHORT).show()
                        previewBitmap = null
                        lastPhotoFile = null
                    }) {
                        Text("Save")
                    }
                },
                dismissButton = {
                    Button(onClick = {
                        lastPhotoFile?.delete()
                        lastPhotoFile = null
                        previewBitmap = null
                    }) {
                        Text("Retake")
                    }
                },
                title = { Text("Preview") },
                text = {
                    androidx.compose.foundation.Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = "Captured photo",
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(300.dp)
                    )
                }
            )
        }
    }
}

fun rotateBitmapIfRequired(photoPath: String, bitmap: Bitmap): Bitmap {
    val exif = ExifInterface(photoPath)
    val orientation = exif.getAttributeInt(
        ExifInterface.TAG_ORIENTATION,
        ExifInterface.ORIENTATION_NORMAL
    )

    val matrix = Matrix()
    when (orientation) {
        ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
        ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
        ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
        ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.preScale(-1f, 1f)
        ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.preScale(1f, -1f)
    }

    return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
}
