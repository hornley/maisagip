package com.maisagip.app.ui

import android.graphics.Bitmap
import android.graphics.ImageDecoder
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.maisagip.app.data.EarResultEntity
import com.maisagip.app.inference.Box as EarBox
import com.maisagip.app.inference.EarFinding
import com.maisagip.app.inference.InspectionMode
import com.maisagip.app.inference.SizeReading
import com.maisagip.app.ui.components.BottomActionBar
import com.maisagip.app.ui.components.GradeBadge
import com.maisagip.app.ui.components.GradeKind
import com.maisagip.app.ui.components.GradeOrder
import com.maisagip.app.ui.components.KernelLoader
import com.maisagip.app.ui.components.MaisCard
import com.maisagip.app.ui.components.MilestoneBanner
import com.maisagip.app.ui.components.PrimaryButton
import com.maisagip.app.ui.components.QuietButton
import com.maisagip.app.ui.components.SecondaryButton
import com.maisagip.app.ui.components.SectionTitle
import com.maisagip.app.ui.components.StatTile
import com.maisagip.app.ui.components.gradeKindOf
import com.maisagip.app.ui.components.icon
import com.maisagip.app.ui.components.isLargeText
import com.maisagip.app.ui.components.needsPullOut
import com.maisagip.app.ui.components.tone
import com.maisagip.app.ui.icons.MaisIcons
import com.maisagip.app.ui.preview.MaisPreviews
import com.maisagip.app.ui.preview.PreviewData
import com.maisagip.app.ui.preview.PreviewSurface
import com.maisagip.app.ui.theme.ClassIFill
import com.maisagip.app.ui.theme.ClassIIFill
import com.maisagip.app.ui.theme.ExtraFill
import com.maisagip.app.ui.theme.LocalReducedMotion
import com.maisagip.app.ui.theme.MaisTheme
import com.maisagip.app.ui.theme.RejectFill
import com.maisagip.app.ui.theme.ReviewFill
import com.maisagip.app.ui.theme.UnknownFill
import java.io.File
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal data class BatchEar(
    val number: Int,
    val box: EarBox,
    val finding: EarFinding?,
    val row: EarResultEntity? = null,
) {
    val kind: GradeKind? get() = finding?.let { gradeKindOf(it.gradeKey, it.needsReinspection) }
}

internal data class BatchBanner(
    val title: String,
    val body: String,
    val actionLabel: String,
    val onAction: () -> Unit,
    val secondaryLabel: String? = null,
    val onSecondary: (() -> Unit)? = null,
)

private sealed interface PhotoState {
    data object Loading : PhotoState
    data object Unavailable : PhotoState
    data class Ready(val bitmap: Bitmap) : PhotoState
}

@Composable
fun BatchResultScreen(
    results: List<EarResultEntity>,
    onOpenFullResult: (EarResultEntity) -> Unit,
    onScanAgain: () -> Unit,
    onReturnHome: () -> Unit,
    harvestEarCount: Int? = null,
    fresh: Boolean = false,
    onDismissFresh: () -> Unit = {},
) {
    val ears = remember(results) { batchEarsFromRows(results) }
    val mode = ears.firstOrNull()?.finding?.inspectionMode ?: InspectionMode.WithoutHusk
    val file = results.firstOrNull()?.let { File(it.imageDirectory, "batch.jpg") }
    BatchResultContent(
        photoFile = file,
        mode = mode,
        ears = ears,
        inProgress = false,
        dateMillis = results.firstOrNull()?.inspectedAtMillis,
        onScanAgain = onScanAgain,
        onReturnHome = onReturnHome,
        harvestEarCount = harvestEarCount,
        fresh = fresh,
        onDismissFresh = onDismissFresh,
        onOpenFullResult = onOpenFullResult,
        unreadable = ears.size != results.size,
    )
}

internal fun batchEarsFromRows(results: List<EarResultEntity>): List<BatchEar> =
    results.mapIndexedNotNull { index, row ->
        runCatching {
            val finding = EarFinding.fromJson(row.detailJson)
            BatchEar(
                number = finding.batchNumber ?: (index + 1),
                box = finding.batchBox ?: EarBox(0f, 0f, 0f, 0f),
                finding = finding,
                row = row,
            )
        }.getOrNull()
    }

@Composable
internal fun BatchResultContent(
    photoFile: File?,
    mode: InspectionMode,
    ears: List<BatchEar>,
    inProgress: Boolean,
    dateMillis: Long?,
    onScanAgain: () -> Unit,
    onReturnHome: () -> Unit,
    modifier: Modifier = Modifier,
    banner: BatchBanner? = null,
    harvestEarCount: Int? = null,
    fresh: Boolean = false,
    onDismissFresh: () -> Unit = {},
    onOpenFullResult: ((EarResultEntity) -> Unit)? = null,
    unreadable: Boolean = false,
) {
    val colors = MaisTheme.colors
    val ordered = remember(ears) { ears.sortedBy { it.number } }
    var photo by remember { mutableStateOf<PhotoState>(PhotoState.Loading) }
    LaunchedEffect(photoFile) {
        if (photo is PhotoState.Ready) return@LaunchedEffect
        photo = if (photoFile == null) PhotoState.Unavailable else withContext(Dispatchers.IO) { decodePreview(photoFile) }
    }
    var highlight by remember { mutableStateOf<GradeKind?>(null) }
    val total = ordered.size
    val analyzed = ordered.count { it.finding != null }
    val variety = remember(ordered) { batchVarietyLabel(ordered) }
    val openEar: (Int) -> Unit = { number ->
        ordered.firstOrNull { it.number == number }?.row?.let { row -> onOpenFullResult?.invoke(row) }
    }

    Column(modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Bottom) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            listOfNotNull(dateMillis?.let { dateLabel(it) }, mode.label).joinToString(" · "),
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.soil,
                        )
                        Text(
                            when {
                                total == 0 && inProgress -> "Finding ears…"
                                total == 0 -> "No ears found"
                                else -> "$total ${if (total == 1) "ear" else "ears"} found"
                            },
                            style = MaterialTheme.typography.headlineMedium,
                            color = colors.ink,
                        )
                    }
                    if (variety != null) {
                        Text(
                            variety,
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.soil,
                            textAlign = TextAlign.End,
                            modifier = Modifier.padding(bottom = 6.dp),
                        )
                    }
                }
            }
            if (fresh && !inProgress) {
                item { MilestoneBanner(earsInBatch = total, harvestTotal = harvestEarCount, onDismiss = onDismissFresh) }
            }
            banner?.let { item { BatchBannerCard(it) } }
            item {
                when (val current = photo) {
                    PhotoState.Loading -> Box(
                        Modifier.fillMaxWidth().aspectRatio(0.75f).clip(RoundedCornerShape(18.dp)).background(colors.surfaceHigh),
                    )
                    PhotoState.Unavailable -> if (inProgress && ordered.isEmpty()) {
                        CombiningCard()
                    } else {
                        PhotoUnavailable(ordered, onSelect = openEar)
                    }
                    is PhotoState.Ready -> BatchPhoto(current.bitmap, ordered, highlight, onSelect = openEar)
                }
            }
            if (unreadable) item { Text("Some saved results could not be read.", color = colors.error, style = MaterialTheme.typography.bodyLarge) }
            if (ordered.isNotEmpty()) {
                item { GradeLegend(showNotGradable = ordered.any { it.kind == GradeKind.NotGradable }) }
                item { BatchSummary(ordered, total, analyzed, highlight, onToggle = { highlight = if (highlight == it) null else it }) }
                if (mode == InspectionMode.WithoutHusk && analyzed == total && ordered.all { it.finding?.size == SizeReading.Unavailable }) {
                    item { ScaleHint() }
                }
            }
        }
        BottomActionBar {
            PrimaryButton(
                text = "Add more corn / Scan again",
                onClick = onScanAgain,
                icon = MaisIcons.Camera,
                enabled = !inProgress,
                modifier = Modifier.fillMaxWidth(),
            )
            QuietButton("Back to harvest", onReturnHome, Modifier.fillMaxWidth(), enabled = !inProgress)
        }
    }
}

private fun decodePreview(file: File): PhotoState {
    if (!file.isFile) return PhotoState.Unavailable
    val bitmap = runCatching {
        ImageDecoder.decodeBitmap(ImageDecoder.createSource(file)) { decoder, info, _ ->
            val scale = minOf(1f, 2048f / maxOf(info.size.width, info.size.height))
            decoder.setTargetSize(
                (info.size.width * scale).roundToInt().coerceAtLeast(1),
                (info.size.height * scale).roundToInt().coerceAtLeast(1),
            )
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        }
    }.getOrNull()
    return if (bitmap == null) PhotoState.Unavailable else PhotoState.Ready(bitmap)
}

@Composable
private fun BatchBannerCard(banner: BatchBanner) {
    val colors = MaisTheme.colors
    MaisCard(color = colors.errorContainer, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Top) {
                Icon(MaisIcons.Alert, contentDescription = null, tint = colors.onErrorContainer, modifier = Modifier.size(24.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(banner.title, style = MaterialTheme.typography.titleMedium, color = colors.onErrorContainer)
                    Text(banner.body, style = MaterialTheme.typography.bodyMedium, color = colors.onErrorContainer)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PrimaryButton(banner.actionLabel, banner.onAction, Modifier.weight(1f), minHeight = 48.dp)
                if (banner.secondaryLabel != null && banner.onSecondary != null) {
                    SecondaryButton(banner.secondaryLabel, banner.onSecondary, Modifier.weight(1f), minHeight = 48.dp)
                }
            }
        }
    }
}

@Composable
private fun CombiningCard() {
    val colors = MaisTheme.colors
    MaisCard(color = colors.surfaceHigh, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(18.dp), horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
            KernelLoader(Modifier.size(width = 72.dp, height = 24.dp))
            Text("Combining the views of this ear…", style = MaterialTheme.typography.bodyLarge, color = colors.ink)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PhotoUnavailable(ears: List<BatchEar>, onSelect: (Int) -> Unit) {
    val colors = MaisTheme.colors
    MaisCard(color = colors.surfaceHigh, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Batch photo unavailable. Tap an ear to see its result.", style = MaterialTheme.typography.bodyLarge, color = colors.ink)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ears.forEach { ear ->
                    val kind = ear.kind
                    Box(Modifier.clickable(role = Role.Button, onClickLabel = "Open Corn ${ear.number}") { onSelect(ear.number) }) {
                        GradeBadge(
                            kind ?: GradeKind.Unknown,
                            label = "Corn ${ear.number.toString().padStart(2, '0')} · ${ear.finding?.let { earStatusLabel(it) } ?: "Analyzing"}",
                            size = com.maisagip.app.ui.components.BadgeSize.Compact,
                        )
                    }
                }
            }
        }
    }
}

private fun overlayColor(kind: GradeKind?): Color = when (kind) {
    GradeKind.Extra -> ExtraFill
    GradeKind.ClassI -> ClassIFill
    GradeKind.ClassII -> ClassIIFill
    GradeKind.Reject -> RejectFill
    GradeKind.Review -> ReviewFill
    GradeKind.NotGradable, GradeKind.Unknown, null -> UnknownFill
}

@Composable
private fun BatchPhoto(
    image: Bitmap,
    items: List<BatchEar>,
    highlight: GradeKind?,
    onSelect: (Int) -> Unit,
) {
    var zoom by remember(image) { mutableStateOf(1f) }
    var pan by remember(image) { mutableStateOf(Offset.Zero) }
    val aspect = (image.width.toFloat() / image.height).coerceIn(0.8f, 1.6f)
    val reduced = LocalReducedMotion.current
    val pulse by rememberInfiniteTransition(label = "pending").animateFloat(
        initialValue = 0.4f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(700), RepeatMode.Reverse),
        label = "pendingAlpha",
    )
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(
            Modifier.fillMaxWidth().aspectRatio(aspect).clip(RoundedCornerShape(18.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .pointerInput(image) {
                    detectTransformGestures { _, movement, scale, _ ->
                        zoom = (zoom * scale).coerceIn(1f, 4f)
                        pan = if (zoom == 1f) Offset.Zero else pan + movement
                    }
                }.pointerInput(items, zoom, pan) {
                    detectTapGestures { point ->
                        val imageRect = photoRect(size.width.toFloat(), size.height.toFloat(), image.width, image.height, zoom, pan)
                        val x = (point.x - imageRect.left) / imageRect.width
                        val y = (point.y - imageRect.top) / imageRect.height
                        val labelReach = 30.dp.toPx() / imageRect.height
                        items.filter { ear ->
                            x >= ear.box.x0 && x <= ear.box.x1 && y >= ear.box.y0 - labelReach && y <= ear.box.y1
                        }.minByOrNull { it.box.area }?.let { onSelect(it.number) }
                    }
                },
        ) {
            Image(
                bitmap = image.asImageBitmap(),
                contentDescription = "Batch photo with identified ears",
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize().graphicsLayer {
                    scaleX = zoom
                    scaleY = zoom
                    translationX = pan.x
                    translationY = pan.y
                },
            )
            Canvas(Modifier.fillMaxSize()) {
                val imageRect = photoRect(size.width, size.height, image.width, image.height, zoom, pan)
                val placedLabels = mutableListOf<Rect>()
                val textPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                    textSize = 12.sp.toPx()
                    typeface = android.graphics.Typeface.DEFAULT_BOLD
                }
                val fillPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
                val arrowPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                    style = android.graphics.Paint.Style.STROKE
                    strokeWidth = 2.dp.toPx()
                    strokeCap = android.graphics.Paint.Cap.ROUND
                }
                items.forEach { ear ->
                    val bounds = ear.box
                    val left = imageRect.left + bounds.x0 * imageRect.width
                    val top = imageRect.top + bounds.y0 * imageRect.height
                    val width = (bounds.x1 - bounds.x0) * imageRect.width
                    val height = (bounds.y1 - bounds.y0) * imageRect.height
                    if (width <= 0f || height <= 0f) return@forEach
                    val kind = ear.kind
                    val pending = kind == null
                    val pullOut = kind?.needsPullOut() == true
                    val alpha = when {
                        highlight != null && kind != highlight -> 0.25f
                        pending -> if (reduced) 0.7f else pulse
                        else -> 1f
                    }
                    val color = overlayColor(kind).copy(alpha = alpha)
                    drawRect(
                        color,
                        Offset(left, top),
                        Size(width, height),
                        style = Stroke(
                            width = (if (pullOut) 5.dp else 3.dp).toPx(),
                            pathEffect = if (kind == GradeKind.Review) PathEffect.dashPathEffect(floatArrayOf(18f, 10f)) else null,
                        ),
                    )
                    val label = buildString {
                        append("Corn ${ear.number.toString().padStart(2, '0')}")
                        ear.finding?.size?.let { sizeChipSuffix(it) }?.let { append(" · ").append(it) }
                    }
                    val pad = 6.dp.toPx()
                    val arrowSpace = if (pullOut) 16.dp.toPx() else 0f
                    val labelWidth = textPaint.measureText(label) + 2 * pad + arrowSpace
                    val labelHeight = textPaint.textSize + 2 * pad
                    val x = left.coerceIn(0f, (size.width - labelWidth).coerceAtLeast(0f))
                    val y = (top - labelHeight).coerceIn(0f, (size.height - labelHeight).coerceAtLeast(0f))
                    val labelRect = Rect(x, y, x + labelWidth, y + labelHeight)
                    if (placedLabels.none { it.overlaps(labelRect) }) {
                        placedLabels.add(labelRect)
                        fillPaint.color = color.toArgb()
                        textPaint.color = android.graphics.Color.argb((alpha * 255).roundToInt(), 0, 0, 0)
                        val canvas = drawContext.canvas.nativeCanvas
                        canvas.drawRoundRect(labelRect.left, labelRect.top, labelRect.right, labelRect.bottom, labelHeight / 2, labelHeight / 2, fillPaint)
                        canvas.drawText(label, x + pad, y + pad - textPaint.ascent(), textPaint)
                        if (pullOut) {
                            arrowPaint.color = textPaint.color
                            val cx = labelRect.right - pad - 4.dp.toPx()
                            val cy = labelRect.center.y
                            val half = 5.dp.toPx()
                            canvas.drawLine(cx, cy + half, cx, cy - half, arrowPaint)
                            canvas.drawLine(cx - half * 0.8f, cy - half * 0.2f, cx, cy - half, arrowPaint)
                            canvas.drawLine(cx + half * 0.8f, cy - half * 0.2f, cx, cy - half, arrowPaint)
                        }
                    }
                }
            }
        }
        Text("Pinch to zoom · tap an ear for details", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

internal fun photoRect(width: Float, height: Float, imageWidth: Int, imageHeight: Int, zoom: Float, pan: Offset): Rect {
    val scale = minOf(width / imageWidth, height / imageHeight) * zoom
    val drawnWidth = imageWidth * scale
    val drawnHeight = imageHeight * scale
    val left = (width - drawnWidth) / 2f + pan.x
    val top = (height - drawnHeight) / 2f + pan.y
    return Rect(left, top, left + drawnWidth, top + drawnHeight)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GradeLegend(showNotGradable: Boolean) {
    val colors = MaisTheme.colors
    val kinds = if (showNotGradable) GradeOrder + GradeKind.NotGradable else GradeOrder
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            kinds.forEach { kind ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(Modifier.size(width = 14.dp, height = 10.dp).clip(RoundedCornerShape(3.dp)).background(colors.tone(kind).fill))
                    Icon(kind.icon(), contentDescription = null, tint = colors.tone(kind).ink, modifier = Modifier.size(16.dp))
                    Text(kind.shortLabel, style = MaterialTheme.typography.labelMedium, color = colors.ink)
                }
            }
        }
        Text(
            "Thick outlines with an arrow mark ears to pull out: Reject and Review.",
            style = MaterialTheme.typography.bodySmall,
            color = colors.inkMuted,
        )
    }
}

@Composable
private fun BatchSummary(
    items: List<BatchEar>,
    total: Int,
    analyzed: Int,
    highlight: GradeKind?,
    onToggle: (GradeKind) -> Unit,
) {
    val colors = MaisTheme.colors
    val columns = if (isLargeText()) 2 else 3
    val groups = GradeOrder + listOfNotNull(GradeKind.NotGradable.takeIf { kind -> items.any { it.kind == kind } })
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SectionTitle("Batch summary · $total ${if (total == 1) "ear" else "ears"}", eyebrow = true)
        if (analyzed < total) {
            Text("$analyzed of $total analyzed", style = MaterialTheme.typography.bodySmall, color = colors.inkMuted)
        }
        groups.chunked(columns).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { kind ->
                    val count = items.count { it.kind == kind }
                    val selected = highlight == kind
                    StatTile(
                        count,
                        kind,
                        Modifier.weight(1f)
                            .then(if (selected) Modifier.border(2.dp, colors.tone(kind).fill, RoundedCornerShape(18.dp)) else Modifier)
                            .clickable(enabled = count > 0, role = Role.Button, onClickLabel = "Highlight ${kind.shortLabel} ears") { onToggle(kind) },
                    )
                }
                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun ScaleHint() {
    val colors = MaisTheme.colors
    MaisCard(color = colors.surfaceHigh, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(MaisIcons.Info, contentDescription = null, tint = colors.soil, modifier = Modifier.size(22.dp))
            Text(
                "No scale marker found, so sizes are unavailable. Lay the 5 cm scale marker flat in the tray, fully visible and away from the ears, then scan again.",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.ink,
            )
        }
    }
}

internal fun batchVarietyLabel(ears: List<BatchEar>): String? {
    val analyzed = ears.mapNotNull { it.finding }.filter { it.gradeKey != "NotGradable" && it.varietyClass != "unknown" }
    val names = analyzed.filter { !it.needsReinspection }.ifEmpty { analyzed }.map { varietyName(it.varietyClass) }.distinct()
    return when {
        names.isEmpty() -> null
        names.size == 1 -> names.single()
        else -> "Mixed varieties"
    }
}

internal fun earStatusLabel(finding: EarFinding): String = when {
    finding.gradeKey == "NotGradable" -> "Not gradable"
    finding.needsReinspection || finding.gradeKey == "Review" -> "Review needed"
    else -> finding.gradeLabel
}

internal fun sizeChipSuffix(reading: SizeReading): String? = when (reading) {
    is SizeReading.Calibrated -> reading.size.label + if (reading.borderline) " ≈" else ""
    is SizeReading.Approximate -> "~" + reading.size.label
    SizeReading.NotDetermined, SizeReading.Unavailable -> null
}

@MaisPreviews
@Composable
private fun BatchResultPreview() = PreviewSurface {
    BatchResultScreen(PreviewData.results.take(3), onOpenFullResult = {}, onScanAgain = {}, onReturnHome = {}, harvestEarCount = 50, fresh = true)
}
