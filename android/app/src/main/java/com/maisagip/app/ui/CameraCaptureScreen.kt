package com.maisagip.app.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.maisagip.app.data.StagedMediaStore
import com.maisagip.app.inference.ScanChoice
import com.maisagip.app.ui.components.CornEarIllustration
import com.maisagip.app.ui.components.EarVariant
import com.maisagip.app.ui.components.KernelLoader
import com.maisagip.app.ui.components.LightSystemBarIcons
import com.maisagip.app.ui.components.PrimaryButton
import com.maisagip.app.ui.components.QuietButton
import com.maisagip.app.ui.components.RoundIconButton
import com.maisagip.app.ui.icons.MaisIcons
import com.maisagip.app.ui.preview.MaisPreviews
import com.maisagip.app.ui.preview.PreviewSurface
import com.maisagip.app.ui.theme.LocalReducedMotion
import com.maisagip.app.ui.theme.MaisTheme
import com.maisagip.app.ui.theme.PillShape
import com.maisagip.app.ui.theme.maisTween
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun CameraCaptureScreen(
    stagedStore: StagedMediaStore,
    choice: ScanChoice,
    onChoiceChange: (ScanChoice) -> Unit,
    onCaptured: () -> Unit,
    onPhotosPicked: (List<Uri>) -> Unit,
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
    val multiPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(12)) { uris ->
        if (uris.isNotEmpty()) onPhotosPicked(uris)
    }
    val singlePicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) onPhotosPicked(listOf(uri))
    }
    val pickPhotos: () -> Unit = {
        val request = PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
        if (choice.singlePhotoOnly) singlePicker.launch(request) else multiPicker.launch(request)
    }
    LaunchedEffect(Unit) {
        if (!permissionGranted) permissionRequest.launch(Manifest.permission.CAMERA)
    }

    BackHandler(enabled = capturing) {}

    if (permissionGranted) {
        LightSystemBarIcons()
        Box(
            Modifier
                .fillMaxSize()
                .background(Color.Black)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(bottom = 8.dp),
        ) {
            CameraPreview(
                modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(28.dp)),
                choice = choice,
                onChoiceChange = onChoiceChange,
                onPickPhotos = pickPhotos,
                onError = { error = it },
                busy = capturing,
                onBack = onBack,
                error = error,
                onCaptureReady = { capture ->
                    capturing = true
                    error = null
                    scope.launch {
                        try {
                            val output = withContext(Dispatchers.IO) {
                                stagedStore.clear()
                                stagedStore.createCameraOutput()
                            }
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
        }
    } else {
        CameraPermissionContent(
            error = error,
            capturing = capturing,
            canPick = choice.isAvailable,
            onBack = onBack,
            onAllow = { permissionRequest.launch(Manifest.permission.CAMERA) },
            onPickPhotos = pickPhotos,
            onOpenSettings = {
                context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, "package:${context.packageName}".toUri()))
            },
        )
    }
}

@Composable
private fun CameraPermissionContent(
    error: String?,
    capturing: Boolean,
    canPick: Boolean,
    onBack: () -> Unit,
    onAllow: () -> Unit,
    onPickPhotos: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val colors = MaisTheme.colors
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(Modifier.fillMaxWidth()) { RoundIconButton(MaisIcons.Back, "Back", onBack, enabled = !capturing) }
        Box(contentAlignment = Alignment.BottomEnd) {
            CornEarIllustration("Corn ear illustration", Modifier.size(width = 108.dp, height = 144.dp), variant = EarVariant.Mark)
            Surface(shape = CircleShape, color = colors.kernel, contentColor = colors.onKernel, modifier = Modifier.size(44.dp)) {
                Box(contentAlignment = Alignment.Center) { Icon(MaisIcons.Camera, contentDescription = null) }
            }
        }
        Text("Allow camera access to photograph your tray.", style = MaterialTheme.typography.titleLarge, color = colors.ink, textAlign = TextAlign.Center)
        PrimaryButton("Allow camera", onAllow, Modifier.fillMaxWidth(), icon = MaisIcons.Camera)
        QuietButton("Choose from photos", onPickPhotos, Modifier.fillMaxWidth(), enabled = canPick && !capturing)
        QuietButton("Open settings", onOpenSettings, Modifier.fillMaxWidth())
        error?.let { Text(it, color = colors.error, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center) }
    }
}

@Composable
private fun CameraPreview(
    modifier: Modifier,
    choice: ScanChoice,
    onChoiceChange: (ScanChoice) -> Unit,
    onPickPhotos: () -> Unit,
    onError: (String) -> Unit,
    onCaptureReady: (ImageCapture) -> Unit,
    busy: Boolean,
    onBack: () -> Unit,
    error: String?,
) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val previewView = remember {
        PreviewView(context).apply {
            scaleType = PreviewView.ScaleType.FILL_CENTER
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        }
    }
    var capture by remember { mutableStateOf<ImageCapture?>(null) }
    var camera by remember { mutableStateOf<Camera?>(null) }
    var torchOn by remember { mutableStateOf(false) }
    var useFront by remember { mutableStateOf(false) }
    var provider by remember { mutableStateOf<ProcessCameraProvider?>(null) }
    val future = remember { ProcessCameraProvider.getInstance(context) }

    DisposableEffect(owner, future, useFront) {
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
                val hasBack = cameraProvider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA)
                val hasFront = cameraProvider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA)
                val selector = when {
                    useFront && hasFront -> CameraSelector.DEFAULT_FRONT_CAMERA
                    hasBack -> CameraSelector.DEFAULT_BACK_CAMERA
                    hasFront -> CameraSelector.DEFAULT_FRONT_CAMERA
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

    val colors = MaisTheme.colors
    val haptics = LocalHapticFeedback.current
    val flash = remember { Animatable(0f) }
    LaunchedEffect(busy) {
        if (busy) {
            flash.snapTo(0.3f)
            flash.animateTo(0f, tween(120))
        }
    }
    val overlay = Color.Black.copy(alpha = 0.35f)
    val canFlip = provider?.let {
        it.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA) && it.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA)
    } == true
    val canCapture = capture != null && !busy && choice.isAvailable
    Box(modifier.background(Color.Black)) {
        AndroidView(factory = { previewView }, modifier = Modifier.fillMaxSize())
        Box(Modifier.fillMaxSize().graphicsLayer { alpha = flash.value }.background(Color.White))
        Column(Modifier.fillMaxSize().padding(16.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                RoundIconButton(MaisIcons.Close, "Close camera", onBack, enabled = !busy, container = overlay, content = Color.White)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (canFlip) {
                        RoundIconButton(
                            MaisIcons.FlipCamera,
                            "Switch camera",
                            { torchOn = false; useFront = !useFront },
                            enabled = !busy,
                            container = overlay,
                            content = Color.White,
                        )
                    }
                    if (camera?.cameraInfo?.hasFlashUnit() == true) {
                        RoundIconButton(
                            if (torchOn) MaisIcons.FlashOn else MaisIcons.FlashOff,
                            if (torchOn) "Flash on" else "Flash off",
                            { torchOn = !torchOn; camera?.cameraControl?.enableTorch(torchOn) },
                            container = if (torchOn) colors.kernel else overlay,
                            content = if (torchOn) colors.onKernel else Color.White,
                        )
                    }
                }
                Box(Modifier.size(48.dp))
            }
            Box(Modifier.weight(1f))
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
                if (error != null) {
                    Surface(shape = PillShape, color = colors.errorContainer, contentColor = colors.onErrorContainer) {
                        Text(error, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp))
                    }
                } else {
                    Surface(shape = PillShape, color = colors.hero.copy(alpha = 0.8f), contentColor = colors.onHero) {
                        Text(
                            if (choice.isAvailable) "Keep the whole tray in view" else "Partial-husk grading is not available yet",
                            style = MaterialTheme.typography.labelMedium,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        )
                    }
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                        PhotoPickerButton(enabled = !busy && choice.isAvailable, onClick = onPickPhotos)
                    }
                    ShutterButton(
                        enabled = canCapture,
                        busy = busy,
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            capture?.let(onCaptureReady)
                        },
                    )
                    Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
                        CaptureModeButton(choice = choice, enabled = !busy, onChoiceChange = onChoiceChange)
                    }
                }
            }
        }
    }
}

@Composable
private fun PhotoPickerButton(enabled: Boolean, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(12.dp),
        color = Color.White.copy(alpha = 0.18f),
        contentColor = Color.White,
        border = BorderStroke(1.5.dp, Color.White.copy(alpha = if (enabled) 1f else 0.4f)),
        modifier = Modifier.size(52.dp).semantics { contentDescription = "Choose photos from gallery" },
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(MaisIcons.Gallery, contentDescription = null, modifier = Modifier.size(26.dp))
        }
    }
}

@Composable
private fun CaptureModeButton(choice: ScanChoice, enabled: Boolean, onChoiceChange: (ScanChoice) -> Unit) {
    val colors = MaisTheme.colors
    var expanded by remember { mutableStateOf(false) }
    Box {
        Surface(
            onClick = { expanded = true },
            enabled = enabled,
            shape = PillShape,
            color = colors.hero.copy(alpha = 0.8f),
            contentColor = colors.onHero,
            modifier = Modifier.semantics { contentDescription = "Capture mode: ${choice.label}" },
        ) {
            Text(
                choice.label,
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            )
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            ScanChoice.entries.forEach { option ->
                DropdownMenuItem(
                    text = { Text(option.label) },
                    leadingIcon = if (option == choice) ({ Icon(MaisIcons.Check, contentDescription = "Selected") }) else null,
                    onClick = {
                        onChoiceChange(option)
                        expanded = false
                    },
                )
            }
        }
    }
}

@Composable
private fun ShutterButton(enabled: Boolean, busy: Boolean, onClick: () -> Unit) {
    val colors = MaisTheme.colors
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by androidx.compose.animation.core.animateFloatAsState(if (pressed && !LocalReducedMotion.current) 0.92f else 1f, maisTween(150), label = "shutter")
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = CircleShape,
        color = Color.Transparent,
        interactionSource = interaction,
        modifier = Modifier
            .size(76.dp)
            .scale(scale)
            .border(4.dp, Color.White, CircleShape)
            .semantics { contentDescription = "Take photo" },
    ) {
        Box(contentAlignment = Alignment.Center) {
            Surface(shape = CircleShape, color = if (enabled || busy) colors.kernel else colors.kernel.copy(alpha = 0.5f), modifier = Modifier.size(60.dp)) {
                Box(contentAlignment = Alignment.Center) {
                    if (busy) KernelLoader(count = 3, color = colors.onKernel, track = colors.onKernel.copy(alpha = 0.3f))
                }
            }
        }
    }
}

@MaisPreviews
@Composable
private fun CameraPermissionPreview() = PreviewSurface {
    CameraPermissionContent(error = null, capturing = false, canPick = true, onBack = {}, onAllow = {}, onPickPhotos = {}, onOpenSettings = {})
}
