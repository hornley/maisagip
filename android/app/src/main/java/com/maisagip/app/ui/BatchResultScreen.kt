package com.maisagip.app.ui

import android.graphics.Bitmap
import android.graphics.ImageDecoder
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.maisagip.app.data.EarResultEntity
import com.maisagip.app.inference.EarFinding
import com.maisagip.app.ui.components.CornEarIllustration
import com.maisagip.app.ui.components.EarVariant
import com.maisagip.app.ui.components.GradeBadge
import com.maisagip.app.ui.components.GradeKind
import com.maisagip.app.ui.components.GradeOrder
import com.maisagip.app.ui.components.KernelLoader
import com.maisagip.app.ui.components.MaisCard
import com.maisagip.app.ui.components.MilestoneBanner
import com.maisagip.app.ui.components.SectionTitle
import com.maisagip.app.ui.components.StatTile
import com.maisagip.app.ui.components.gradeKindOf
import com.maisagip.app.ui.components.icon
import com.maisagip.app.ui.components.isLargeText
import com.maisagip.app.ui.components.tone
import com.maisagip.app.ui.icons.MaisIcons
import com.maisagip.app.ui.preview.MaisPreviews
import com.maisagip.app.ui.preview.PreviewData
import com.maisagip.app.ui.preview.PreviewSurface
import com.maisagip.app.ui.theme.MaisTheme
import com.maisagip.app.ui.theme.SmallKernelShape
import com.maisagip.app.ui.theme.enterOnce
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private data class BatchItem(val row: EarResultEntity, val finding: EarFinding)
private sealed interface PhotoState {
    data object Loading : PhotoState
    data object Unavailable : PhotoState
    data class Ready(val bitmap: Bitmap) : PhotoState
}

@Composable
fun BatchResultScreen(
    results: List<EarResultEntity>,
    onOpenResult: (EarResultEntity) -> Unit,
    harvestEarCount: Int? = null,
    fresh: Boolean = false,
    onDismissFresh: () -> Unit = {},
) {
    val ordered = remember(results) {
        results.mapNotNull { row -> runCatching { BatchItem(row, EarFinding.fromJson(row.detailJson)) }.getOrNull() }
            .sortedBy { it.finding.batchNumber ?: Int.MAX_VALUE }
    }
    val file = results.firstOrNull()?.let { File(it.imageDirectory, "batch.jpg") }
    var photo by remember(file) { mutableStateOf<PhotoState>(PhotoState.Loading) }
    LaunchedEffect(file) {
        photo = withContext(Dispatchers.IO) {
            val image = file?.takeIf { it.isFile }?.let {
                runCatching {
                    ImageDecoder.decodeBitmap(ImageDecoder.createSource(it)) { decoder, _, _ ->
                        decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    }
                }.getOrNull()
            }
            if (image == null) PhotoState.Unavailable else PhotoState.Ready(image)
        }
    }
    val colors = MaisTheme.colors
    LazyColumn(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                results.firstOrNull()?.let {
                    Text(dateLabel(it.inspectedAtMillis) + " · Without husk", style = MaterialTheme.typography.bodyMedium, color = colors.soil)
                }
                Text(
                    "${results.size} ${if (results.size == 1) "ear" else "ears"} found",
                    style = MaterialTheme.typography.headlineMedium,
                    color = colors.ink,
                )
            }
        }
        if (fresh) {
            item { MilestoneBanner(earsInBatch = results.size, harvestTotal = harvestEarCount, onDismiss = onDismissFresh) }
        }
        item {
            when (val current = photo) {
                PhotoState.Loading -> Box(Modifier.fillMaxWidth().heightIn(min = 220.dp), contentAlignment = Alignment.Center) { KernelLoader() }
                PhotoState.Unavailable -> MaisCard(color = colors.surfaceHigh, modifier = Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(18.dp), horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        CornEarIllustration(null, Modifier.size(width = 36.dp, height = 48.dp), variant = EarVariant.Mark)
                        Text("Batch photo unavailable. You can still open the individual results below.", style = MaterialTheme.typography.bodyLarge, color = colors.ink)
                    }
                }
                is PhotoState.Ready -> BatchPhoto(current.bitmap, ordered, onOpenResult)
            }
        }
        item { GradeLegend() }
        item { BatchSummary(ordered, results.size) }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.padding(top = 8.dp)) {
                SectionTitle("Individual results")
                Text("Tap an ear for details. Results describe visible surfaces only.", style = MaterialTheme.typography.bodyMedium, color = colors.inkMuted)
            }
        }
        itemsIndexed(ordered, key = { _, item -> item.row.id }) { index, item -> BatchResultRow(item, onOpenResult, Modifier.enterOnce(index)) }
        if (ordered.size != results.size) item { Text("Some saved results could not be read.", color = colors.error, style = MaterialTheme.typography.bodyLarge) }
    }
}

@Composable
private fun BatchPhoto(image: Bitmap, items: List<BatchItem>, onOpenResult: (EarResultEntity) -> Unit) {
    var zoom by remember(image) { mutableStateOf(1f) }
    var pan by remember(image) { mutableStateOf(Offset.Zero) }
    val aspect = (image.width.toFloat() / image.height).coerceIn(0.8f, 1.6f)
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
                        items.firstOrNull { item -> item.finding.batchBox?.let { x >= it.x0 && x <= it.x1 && y >= it.y0 && y <= it.y1 } == true }
                            ?.let { onOpenResult(it.row) }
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
                items.forEach { item ->
                    val bounds = item.finding.batchBox ?: return@forEach
                    val color = gradeColor(item.finding.gradeKey, item.finding.needsReinspection)
                    val left = imageRect.left + bounds.x0 * imageRect.width
                    val top = imageRect.top + bounds.y0 * imageRect.height
                    val width = (bounds.x1 - bounds.x0) * imageRect.width
                    val height = (bounds.y1 - bounds.y0) * imageRect.height
                    if (width <= 0f || height <= 0f) return@forEach
                    drawRect(color, Offset(left, top), Size(width, height), style = Stroke(width = 3.dp.toPx()))
                    val number = item.finding.batchNumber ?: return@forEach
                    val label = "Corn ${number.toString().padStart(2, '0')}"
                    val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                        textSize = 12.sp.toPx()
                        typeface = android.graphics.Typeface.DEFAULT_BOLD
                    }
                    val pad = 6.dp.toPx()
                    val labelWidth = paint.measureText(label) + 2 * pad
                    val labelHeight = paint.textSize + 2 * pad
                    val x = left.coerceIn(0f, (size.width - labelWidth).coerceAtLeast(0f))
                    val y = (top - labelHeight).coerceIn(0f, (size.height - labelHeight).coerceAtLeast(0f))
                    val labelRect = Rect(x, y, x + labelWidth, y + labelHeight)
                    if (placedLabels.none { it.overlaps(labelRect) }) {
                        placedLabels.add(labelRect)
                        paint.color = color.toArgb()
                        drawContext.canvas.nativeCanvas.drawRoundRect(labelRect.left, labelRect.top, labelRect.right, labelRect.bottom, labelHeight / 2, labelHeight / 2, paint)
                        paint.color = android.graphics.Color.BLACK
                        drawContext.canvas.nativeCanvas.drawText(label, x + pad, y + pad - paint.ascent(), paint)
                    }
                }
            }
        }
        Text("Pinch to zoom · tap an outlined ear for details", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
private fun GradeLegend() {
    val colors = MaisTheme.colors
    FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        GradeOrder.forEach { kind ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(Modifier.size(width = 14.dp, height = 10.dp).clip(RoundedCornerShape(3.dp)).background(colors.tone(kind).fill))
                Icon(kind.icon(), contentDescription = null, tint = colors.tone(kind).ink, modifier = Modifier.size(16.dp))
                Text(kind.shortLabel, style = MaterialTheme.typography.labelMedium, color = colors.ink)
            }
        }
    }
}

@Composable
private fun BatchSummary(items: List<BatchItem>, total: Int) {
    val columns = if (isLargeText()) 2 else 3
    val groups = listOf("ExtraClass" to GradeKind.Extra, "ClassI" to GradeKind.ClassI, "ClassII" to GradeKind.ClassII, "Reject" to GradeKind.Reject, "Review" to GradeKind.Review)
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SectionTitle("Batch summary · $total ${if (total == 1) "ear" else "ears"}", eyebrow = true)
        groups.chunked(columns).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { (key, kind) ->
                    val count = items.count { if (key == "Review") it.finding.needsReinspection || it.finding.gradeKey == "Review" else !it.finding.needsReinspection && it.finding.gradeKey == key }
                    StatTile(count, kind, Modifier.weight(1f))
                }
                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun BatchResultRow(item: BatchItem, onOpenResult: (EarResultEntity) -> Unit, modifier: Modifier = Modifier) {
    val colors = MaisTheme.colors
    val finding = item.finding
    val status = if (finding.needsReinspection) "Review needed" else finding.gradeLabel
    val reason = if (finding.needsReinspection) finding.reviewReasons.firstOrNull() else finding.gradeReasons.firstOrNull()
    val large = isLargeText()
    MaisCard(onClick = { onOpenResult(item.row) }, modifier = modifier.fillMaxWidth()) {
        val thumb: @Composable () -> Unit = {
            Box(Modifier.size(64.dp).clip(SmallKernelShape).background(colors.surfaceHigh), contentAlignment = Alignment.Center) {
                CornEarIllustration(null, Modifier.size(width = 30.dp, height = 40.dp), variant = EarVariant.Mark)
                PrivatePhoto(File(item.row.imageDirectory, finding.previewFileName), "Corn ear preview", Modifier.fillMaxSize(), ContentScale.Crop)
            }
        }
        val details: @Composable (Modifier) -> Unit = { detailModifier ->
            Column(detailModifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Corn ${finding.batchNumber?.toString()?.padStart(2, '0') ?: "—"}", style = MaterialTheme.typography.titleMedium, color = colors.ink)
                GradeBadge(gradeKindOf(finding.gradeKey, finding.needsReinspection), label = status, settle = true)
                reason?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = colors.inkMuted) }
            }
        }
        if (large) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                thumb()
                details(Modifier.fillMaxWidth())
            }
        } else {
            Row(Modifier.fillMaxWidth().heightIn(min = 88.dp).padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                thumb()
                details(Modifier.weight(1f))
                Icon(MaisIcons.ChevronRight, contentDescription = null, tint = colors.inkMuted)
            }
        }
    }
}

private fun gradeColor(grade: String, review: Boolean): Color = when {
    review -> Color(0xFFFFB300)
    grade == "ExtraClass" -> Color(0xFF3EAE48)
    grade == "ClassI" -> Color(0xFFAFCC32)
    grade == "ClassII" -> Color(0xFFFFB300)
    grade == "Reject" -> Color(0xFFE53935)
    else -> Color(0xFF8B8B8B)
}

@MaisPreviews
@Composable
private fun BatchResultPreview() = PreviewSurface {
    BatchResultScreen(PreviewData.results.take(3), onOpenResult = {}, harvestEarCount = 50, fresh = true)
}
