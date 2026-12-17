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
import androidx.compose.ui.graphics.Color
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.maisagip.app.data.StagedMediaStore
import com.maisagip.app.inference.InspectionMode
import com.maisagip.app.ui.components.BottomActionBar
import com.maisagip.app.ui.components.CornEarIllustration
import com.maisagip.app.ui.components.EarVariant
import com.maisagip.app.ui.components.KernelLoader
import com.maisagip.app.ui.components.LightSystemBarIcons
import com.maisagip.app.ui.components.MaisCard
import com.maisagip.app.ui.components.PrimaryButton
import com.maisagip.app.ui.components.QuietButton
import com.maisagip.app.ui.components.RoundIconButton
import com.maisagip.app.ui.components.SectionTitle
import com.maisagip.app.ui.components.SegmentedChips
import com.maisagip.app.ui.components.drawKernel
import com.maisagip.app.ui.components.isLargeText
import com.maisagip.app.ui.icons.MaisIcons
import com.maisagip.app.ui.preview.MaisPreviews
import com.maisagip.app.ui.preview.PreviewSurface
import com.maisagip.app.ui.theme.LocalReducedMotion
import com.maisagip.app.ui.theme.MaisTheme
import com.maisagip.app.ui.theme.PillShape
import com.maisagip.app.ui.theme.SmallKernelShape
import com.maisagip.app.ui.theme.maisTween
import java.io.File

@Composable
fun MediaSelectionScreen(
    onChoosePhotos: (List<Uri>) -> Unit,
    files: List<File>,
    mode: InspectionMode,
    onModeChange: (InspectionMode) -> Unit,
    busy: Boolean,
    onRemove: (File) -> Unit,
    onCamera: () -> Unit,
    onStartInspection: () -> Unit,
) {
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(12)) { uris ->
        if (uris.isNotEmpty()) onChoosePhotos(uris)
    }
    MediaSelectionContent(
        files = files,
        mode = mode,
        onModeChange = onModeChange,
        busy = busy,
        onRemove = onRemove,
        onCamera = onCamera,
        onChoose = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
        onStartInspection = onStartInspection,
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MediaSelectionContent(
    files: List<File>,
    mode: InspectionMode,
    onModeChange: (InspectionMode) -> Unit,
    busy: Boolean,
    onRemove: (File) -> Unit,
    onCamera: () -> Unit,
    onChoose: () -> Unit,
    onStartInspection: () -> Unit,
) {
    val colors = MaisTheme.colors
    val large = isLargeText()
    val available = mode.isAvailable
    val intactNeedsOnePhoto = mode == InspectionMode.HuskIntact && files.size > 1
    Column(Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            SegmentedChips(
                options = InspectionMode.entries,
                selected = mode,
                onSelect = onModeChange,
                label = { it.shortLabel },
                enabled = !busy,
            )
            Text(
                when (mode) {
                    InspectionMode.WithoutHusk -> "Grade visible kernels and defects."
                    InspectionMode.HuskPartial -> "Needs a validated husk model."
                    InspectionMode.HuskIntact -> "Ears are counted and marked Not gradable."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = colors.inkMuted,
            )
            if (mode == InspectionMode.HuskPartial) {
                MaisCard(color = colors.surfaceHigh, modifier = Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(18.dp), horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(MaisIcons.Info, contentDescription = null, tint = colors.soil, modifier = Modifier.size(28.dp))
                        Text(
                            "Grading ears with a partially removed husk is not available yet. It needs a validated model for husk freshness and the visible kernels. Please inspect these ears manually.",
                            style = MaterialTheme.typography.bodyLarge,
                            color = colors.ink,
                        )
                    }
                }
            } else {
                if (mode == InspectionMode.HuskIntact) {
                    MaisCard(color = colors.surfaceHigh, modifier = Modifier.fillMaxWidth()) {
                        Row(Modifier.padding(18.dp), horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(MaisIcons.Info, contentDescription = null, tint = colors.soil, modifier = Modifier.size(28.dp))
                            Text(
                                "PNS 98:2022 cannot grade kernels hidden by the husk. Each ear is found and numbered, then marked Not gradable. Partially remove the husk to get a grade.",
                                style = MaterialTheme.typography.bodyLarge,
                                color = colors.ink,
                            )
                        }
                    }
                }
                TrayGuide()
                if (large) {
                    SourceTile("Take a photo", MaisIcons.Camera, onCamera, !busy, Modifier.fillMaxWidth())
                    SourceTile("Choose photos", MaisIcons.Gallery, onChoose, !busy, Modifier.fillMaxWidth())
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                        SourceTile("Take a photo", MaisIcons.Camera, onCamera, !busy, Modifier.weight(1f))
                        SourceTile("Choose photos", MaisIcons.Gallery, onChoose, !busy, Modifier.weight(1f))
                    }
                }
                if (files.isNotEmpty()) {
                    SectionTitle("Selected", eyebrow = true)
                    Text(
                        if (files.size == 1) "One photo · visible ears will be separated automatically"
                        else "${files.size} photos · combined as views of one ear",
                        style = MaterialTheme.typography.bodyLarge,
                        color = colors.ink,
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        files.forEachIndexed { index, file ->
                            PhotoThumb(file, index + 1, enabled = !busy, onRemove = { onRemove(file) }, size = if (large) 132 else 100)
                        }
                    }
                }
            }
        }
        if (available) {
            BottomActionBar {
                if (intactNeedsOnePhoto) {
                    Text(
                        "Intact-husk mode takes one tray photo. Remove the extra photos to continue.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.error,
                    )
                }
                Text(
                    "Results describe visible surfaces only. Hidden or obstructed defects may not be detected.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.inkMuted,
                )
                if (files.isNotEmpty()) {
                    PrimaryButton(
                        text = if (busy) "Preparing photos" else if (files.size == 1) "Inspect tray photo" else "Inspect ${files.size} photos",
                        onClick = onStartInspection,
                        enabled = !busy && !intactNeedsOnePhoto,
                        loading = busy,
                        icon = MaisIcons.Harvest,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}

@Composable
private fun SourceTile(label: String, icon: ImageVector, onClick: () -> Unit, enabled: Boolean, modifier: Modifier) {
    val colors = MaisTheme.colors
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = SmallKernelShape,
        color = colors.surface,
        contentColor = colors.ink,
        border = androidx.compose.foundation.BorderStroke(1.5.dp, colors.outline),
        modifier = modifier.heightIn(min = 96.dp),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
        ) {
            Surface(shape = CircleShape, color = colors.kernelSoft, contentColor = colors.ink, modifier = Modifier.size(44.dp)) {
                Box(contentAlignment = Alignment.Center) { Icon(icon, contentDescription = null, modifier = Modifier.size(24.dp)) }
            }
            Text(label, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun TrayGuide() {
    val colors = MaisTheme.colors
    MaisCard(color = colors.surfaceHigh, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Canvas(
                Modifier
                    .size(width = 112.dp, height = 76.dp)
                    .semantics { contentDescription = "Tray with three corn ears laid apart in one layer" },
            ) {
                val pad = 4.dp.toPx()
                drawRoundRect(colors.soil.copy(alpha = 0.18f), Offset(pad, pad), Size(size.width - pad * 2, size.height - pad * 2), CornerRadius(14.dp.toPx()))
                drawRoundRect(colors.soil, Offset(pad, pad), Size(size.width - pad * 2, size.height - pad * 2), CornerRadius(14.dp.toPx()), style = Stroke(2.dp.toPx()))
                val earW = 16.dp.toPx()
                val earH = size.height - 22.dp.toPx()
                val spacing = (size.width - 3 * earW) / 4f
                for (i in 0 until 3) {
                    val x = spacing + i * (earW + spacing)
                    val y = 11.dp.toPx()
                    drawRoundRect(colors.kernelDeep, Offset(x, y), Size(earW, earH), CornerRadius(earW / 2f))
                    val k = 4.dp.toPx()
                    var ky = y + 4.dp.toPx()
                    while (ky < y + earH - k * 1.6f) {
                        drawKernel(Offset(x + 2.dp.toPx(), ky), Size(k, k * 1.1f), colors.kernel)
                        drawKernel(Offset(x + earW - k - 2.dp.toPx(), ky), Size(k, k * 1.1f), colors.kernel)
                        ky += k * 1.35f
                    }
                    val leaf = Path().apply {
                        moveTo(x + earW / 2f, y + earH + 4.dp.toPx())
                        lineTo(x - 2.dp.toPx(), y + earH - 10.dp.toPx())
                        lineTo(x + earW + 2.dp.toPx(), y + earH - 10.dp.toPx())
                        close()
                    }
                    drawPath(leaf, colors.huskLeaf)
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Lay out the tray", style = MaterialTheme.typography.titleMedium, color = colors.ink)
                Text(
                    "One layer, with space between ears. Lay the 5 cm scale marker flat beside them so sizes can be measured. Several photos of the same ear are combined as views of one ear.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.inkMuted,
                )
            }
        }
    }
}

@Composable
private fun PhotoThumb(file: File, number: Int, enabled: Boolean, onRemove: () -> Unit, size: Int) {
    val colors = MaisTheme.colors
    Box(Modifier.size((size + 12).dp)) {
        Box(
            Modifier
                .padding(top = 12.dp, end = 12.dp)
                .size(size.dp)
                .clip(SmallKernelShape)
                .background(colors.surfaceHigh),
        ) {
            PrivatePhoto(file, "Selected corn photo $number", Modifier.fillMaxSize(), ContentScale.Crop)
        }
        Surface(
            onClick = onRemove,
            enabled = enabled,
            shape = CircleShape,
            color = Color.Transparent,
            modifier = Modifier.align(Alignment.TopEnd).size(48.dp).semantics { role = Role.Button },
        ) {
            Box(contentAlignment = Alignment.Center) {
                Surface(shape = CircleShape, color = colors.ink, contentColor = colors.background, modifier = Modifier.size(28.dp)) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(MaisIcons.Close, contentDescription = "Remove photo $number", modifier = Modifier.size(16.dp))
                    }
                }
            }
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

    if (permissionGranted) {
        LightSystemBarIcons()
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            CameraPreview(
                modifier = Modifier.fillMaxSize(),
                onError = { error = it },
                busy = capturing,
                onBack = onBack,
                error = error,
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
        }
    } else {
        CameraPermissionContent(
            error = error,
            capturing = capturing,
            onBack = onBack,
            onAllow = { permissionRequest.launch(Manifest.permission.CAMERA) },
            onOpenSettings = {
                context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, "package:${context.packageName}".toUri()))
            },
        )
    }
}

@Composable
private fun CameraPermissionContent(error: String?, capturing: Boolean, onBack: () -> Unit, onAllow: () -> Unit, onOpenSettings: () -> Unit) {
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
        QuietButton("Open settings", onOpenSettings, Modifier.fillMaxWidth())
        error?.let { Text(it, color = colors.error, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center) }
    }
}

@Composable
private fun CameraPreview(
    modifier: Modifier,
    onError: (String) -> Unit,
    onCaptureReady: (ImageCapture) -> Unit,
    busy: Boolean,
    onBack: () -> Unit,
    error: String?,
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

    val colors = MaisTheme.colors
    val haptics = LocalHapticFeedback.current
    val flash = remember { Animatable(0f) }
    LaunchedEffect(busy) {
        if (busy) {
            flash.snapTo(0.3f)
            flash.animateTo(0f, tween(120))
        }
    }
    Box(modifier) {
        AndroidView(factory = { previewView }, modifier = Modifier.fillMaxSize())
        ViewfinderBrackets(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).padding(start = 32.dp, end = 32.dp, top = 96.dp, bottom = 220.dp))
        Box(Modifier.fillMaxSize().graphicsLayer { alpha = flash.value }.background(Color.White))
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).padding(16.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                RoundIconButton(MaisIcons.Back, "Back", onBack, enabled = !busy, container = colors.hero.copy(alpha = 0.8f), content = colors.onHero)
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    Surface(shape = PillShape, color = colors.hero.copy(alpha = 0.8f), contentColor = colors.onHero) {
                        Text("Without husk · tray", style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp))
                    }
                }
                if (camera?.cameraInfo?.hasFlashUnit() == true) {
                    RoundIconButton(
                        if (torchOn) MaisIcons.FlashOn else MaisIcons.FlashOff,
                        if (torchOn) "Flash on" else "Flash off",
                        { torchOn = !torchOn; camera?.cameraControl?.enableTorch(torchOn) },
                        container = if (torchOn) colors.kernel else colors.hero.copy(alpha = 0.8f),
                        content = if (torchOn) colors.onKernel else colors.onHero,
                    )
                } else {
                    Box(Modifier.size(48.dp))
                }
            }
            Box(Modifier.weight(1f))
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
                if (error != null) {
                    Surface(shape = PillShape, color = colors.errorContainer, contentColor = colors.onErrorContainer) {
                        Text(error, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp))
                    }
                } else {
                    Surface(shape = PillShape, color = colors.hero.copy(alpha = 0.8f), contentColor = colors.onHero) {
                        Text("Keep the whole tray in view", style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp))
                    }
                }
                ShutterButton(
                    enabled = capture != null && !busy,
                    busy = busy,
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        capture?.let(onCaptureReady)
                    },
                )
            }
        }
    }
}

@Composable
private fun ViewfinderBrackets(modifier: Modifier) {
    val gold = MaisTheme.colors.kernel
    Canvas(modifier) {
        val arm = 28.dp.toPx()
        val stroke = 4.dp.toPx()
        val w = size.width
        val h = size.height
        val corners = listOf(
            listOf(Offset(0f, arm), Offset(0f, 0f), Offset(arm, 0f)),
            listOf(Offset(w - arm, 0f), Offset(w, 0f), Offset(w, arm)),
            listOf(Offset(0f, h - arm), Offset(0f, h), Offset(arm, h)),
            listOf(Offset(w - arm, h), Offset(w, h), Offset(w, h - arm)),
        )
        corners.forEach { points ->
            val path = Path().apply {
                moveTo(points[0].x, points[0].y)
                lineTo(points[1].x, points[1].y)
                lineTo(points[2].x, points[2].y)
            }
            drawPath(path, gold, style = Stroke(stroke, cap = StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round))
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
private fun MediaSelectionPreview() = PreviewSurface {
    MediaSelectionContent(
        files = listOf(File("/preview/a.jpg"), File("/preview/b.jpg")),
        mode = InspectionMode.WithoutHusk,
        onModeChange = {},
        busy = false,
        onRemove = {},
        onCamera = {},
        onChoose = {},
        onStartInspection = {},
    )
}

@MaisPreviews
@Composable
private fun MediaSelectionIntactHuskPreview() = PreviewSurface {
    MediaSelectionContent(
        files = listOf(File("/preview/a.jpg")),
        mode = InspectionMode.HuskIntact,
        onModeChange = {},
        busy = false,
        onRemove = {},
        onCamera = {},
        onChoose = {},
        onStartInspection = {},
    )
}

@MaisPreviews
@Composable
private fun MediaSelectionPartialHuskPreview() = PreviewSurface {
    MediaSelectionContent(
        files = emptyList(),
        mode = InspectionMode.HuskPartial,
        onModeChange = {},
        busy = false,
        onRemove = {},
        onCamera = {},
        onChoose = {},
        onStartInspection = {},
    )
}

@MaisPreviews
@Composable
private fun CameraPermissionPreview() = PreviewSurface {
    CameraPermissionContent(error = null, capturing = false, onBack = {}, onAllow = {}, onOpenSettings = {})
}
