package com.maisagip.app.ui

import android.Manifest
import android.content.Intent
import android.net.Uri
import androidx.core.net.toUri
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.heightIn
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.CancellationException
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.compose.foundation.border
import androidx.compose.ui.graphics.Color
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.maisagip.app.data.StagedMediaStore
import java.io.File

@Composable
fun MediaSelectionScreen(
    onChoosePhotos: (List<Uri>) -> Unit,
    files: List<File>,
    busy: Boolean,
    onRemove: (File) -> Unit,
    onCamera: () -> Unit,
    onStartInspection: () -> Unit,
) {
    var withHusk by rememberSaveable { mutableStateOf(false) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(12)) { uris ->
        if (uris.isNotEmpty()) onChoosePhotos(uris)
    }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text("Choose inspection mode", style = MaterialTheme.typography.headlineSmall)
        Row(verticalAlignment = Alignment.CenterVertically) {
            RadioButton(selected = !withHusk, onClick = { withHusk = false }, enabled = !busy)
            Column {
                Text("Without husk", style = MaterialTheme.typography.titleMedium)
                Text("Grade visible kernels and defects.", style = MaterialTheme.typography.bodySmall)
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            RadioButton(selected = withHusk, onClick = { withHusk = true }, enabled = !busy)
            Column {
                Text("With husk", style = MaterialTheme.typography.titleMedium)
                Text("External screening requires a validated husk model.", style = MaterialTheme.typography.bodySmall)
            }
        }
        if (withHusk) {
            Card {
                Text("With-husk AI inspection is not available yet. The current model has not been validated for husks and cannot reliably rule out hidden defects. Please inspect these ears manually.", modifier = Modifier.padding(16.dp))
            }
        } else {
        Text("Arrange ears in one layer with space between them. Use one photo for a tray, or several photos of the same ear for a multi-view inspection.", style = MaterialTheme.typography.bodyMedium)
        HorizontalDivider()
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(
                onClick = onCamera,
                enabled = !busy,
                modifier = Modifier.weight(1f).heightIn(min = 52.dp),
            ) { Text("Take a photo") }
            OutlinedButton(
                onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                enabled = !busy,
                modifier = Modifier.weight(1f).heightIn(min = 52.dp),
            ) { Text("Choose photos") }
        }

        if (files.isNotEmpty()) {
            Card {
                Text(
                    if (files.size == 1) "One photo · visible ears will be separated automatically"
                    else "${files.size} photos · combined as views of one ear",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                )
            }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(files, key = { it.absolutePath }) { file ->
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Card(shape = RoundedCornerShape(12.dp)) {
                            PrivatePhoto(file, "Selected corn photo", Modifier.size(96.dp))
                        }
                        OutlinedButton(onClick = { onRemove(file) }, enabled = !busy) { Text("Remove") }
                    }
                }
            }
        }

        if (files.isNotEmpty()) {
            Button(
                onClick = onStartInspection,
                enabled = !busy,
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
            ) { Text(if (busy) "Preparing photos" else "Start inspection") }
        }
        Text("Results describe visible surfaces only. Hidden or obstructed defects may not be detected.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun CameraCaptureScreen(
    stagedStore: StagedMediaStore,
    onCaptured: () -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    var active by remember { mutableStateOf(true) }
    DisposableEffect(Unit) {
        onDispose { active = false }
    }
    var permissionGranted by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED)
    }
    var error by remember { mutableStateOf<String?>(null) }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
                if (granted && !permissionGranted) error = null
                permissionGranted = granted
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    var capturing by remember { mutableStateOf(false) }
    val permissionRequest = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        permissionGranted = granted
        error = if (granted) null else "Camera permission is needed to take a photo."
    }
    LaunchedEffect(Unit) {
        if (!permissionGranted) permissionRequest.launch(Manifest.permission.CAMERA)
    }

    BackHandler(enabled = capturing) {}

    Column(modifier = Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedButton(onClick = onBack, enabled = !capturing) { Text("Back") }
        if (permissionGranted) {
            Text("Without husk · batch tray", style = MaterialTheme.typography.titleMedium)
            Text("Keep the whole tray in view and leave space between ears.", style = MaterialTheme.typography.bodyMedium)
            CameraPreview(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                onError = { error = it },
                busy = capturing,
                onCaptureReady = { capture ->
                    capturing = true
                    error = null
                    scope.launch {
                        try {
                            val output = withContext(Dispatchers.IO) { stagedStore.createCameraOutput() }
                            val options = ImageCapture.OutputFileOptions.Builder(output).build()
                            capture.takePicture(
                                options,
                                ContextCompat.getMainExecutor(context),
                                object : ImageCapture.OnImageSavedCallback {
                                    override fun onImageSaved(result: ImageCapture.OutputFileResults) {
                                        scope.launch {
                                            try {
                                                withContext(Dispatchers.IO) { stagedStore.addCameraOutput(output) }
                                                if (active) onCaptured()
                                            } catch (error: CancellationException) {
                                                throw error
                                            } catch (failure: Exception) {
                                                error = failure.message ?: "The photo could not be saved."
                                            } finally {
                                                capturing = false
                                            }
                                        }
                                    }

                                    override fun onError(exception: ImageCaptureException) {
                                        scope.launch(Dispatchers.IO) { output.delete() }
                                        capturing = false
                                        error = exception.message ?: "The photo could not be saved."
                                    }
                                },
                            )
                        } catch (failure: CancellationException) {
                            throw failure
                        } catch (failure: Exception) {
                            capturing = false
                            error = failure.message ?: "The camera could not capture a photo."
                        }
                    }
                },
            )
        } else {
            Column(modifier = Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Allow camera access to take a photo.")
                Button(onClick = { permissionRequest.launch(Manifest.permission.CAMERA) }) { Text("Allow camera") }
                OutlinedButton(onClick = {
                    context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, "package:${context.packageName}".toUri()))
                }) { Text("Open settings") }
            }
        }
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    }
}

@Composable
private fun CameraPreview(
    modifier: Modifier,
    onError: (String) -> Unit,
    onCaptureReady: (ImageCapture) -> Unit,
    busy: Boolean,
) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val previewView = remember { PreviewView(context).apply { scaleType = PreviewView.ScaleType.FILL_CENTER } }
    var capture by remember { mutableStateOf<ImageCapture?>(null) }
    var camera by remember { mutableStateOf<Camera?>(null) }
    var torchOn by remember { mutableStateOf(false) }
    var provider by remember { mutableStateOf<ProcessCameraProvider?>(null) }
    val future = remember { ProcessCameraProvider.getInstance(context) }

    DisposableEffect(owner, future) {
        var disposed = false
        future.addListener({
            if (disposed) return@addListener
            runCatching {
                val cameraProvider = future.get()
                provider = cameraProvider
                val preview = Preview.Builder().build().also { it.setSurfaceProvider(previewView.surfaceProvider) }
                val imageCapture = ImageCapture.Builder()
                    .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                    .build()
                cameraProvider.unbindAll()
                val selector = when {
                    cameraProvider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA) -> CameraSelector.DEFAULT_BACK_CAMERA
                    cameraProvider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA) -> CameraSelector.DEFAULT_FRONT_CAMERA
                    else -> error("No camera is available on this device.")
                }
                camera = cameraProvider.bindToLifecycle(owner, selector, preview, imageCapture)
                capture = imageCapture
            }.onFailure { onError(it.message ?: "Camera could not be opened.") }
        }, ContextCompat.getMainExecutor(context))
        onDispose {
            disposed = true
            provider?.unbindAll()
            camera = null
            provider = null
        }
    }

    Box(modifier) {
        AndroidView(factory = { previewView }, modifier = Modifier.fillMaxSize())
        Box(Modifier.fillMaxSize().padding(horizontal = 32.dp, vertical = 80.dp).border(2.dp, Color.White.copy(alpha = 0.75f), RoundedCornerShape(20.dp)))
        if (camera?.cameraInfo?.hasFlashUnit() == true) {
            OutlinedButton(onClick = { torchOn = !torchOn; camera?.cameraControl?.enableTorch(torchOn) }, modifier = Modifier.align(Alignment.TopEnd).padding(12.dp)) {
                Text(if (torchOn) "Flash on" else "Flash off")
            }
        }
        Button(
            onClick = { capture?.let(onCaptureReady) },
            enabled = capture != null && !busy,
            modifier = Modifier.align(Alignment.BottomCenter).padding(20.dp),
        ) { Text("Capture") }
    }
}
