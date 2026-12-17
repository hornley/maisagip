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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.maisagip.app.data.EarResultEntity
import com.maisagip.app.inference.EarFinding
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
fun BatchResultScreen(results: List<EarResultEntity>, onOpenResult: (EarResultEntity) -> Unit) {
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
    LazyColumn(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Text("Batch inspection result", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            results.firstOrNull()?.let {
                Text(dateLabel(it.inspectedAtMillis) + " · Without husk", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        item {
            when (val current = photo) {
                PhotoState.Loading -> Box(Modifier.fillMaxWidth().heightIn(min = 220.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                PhotoState.Unavailable -> Card {
                    Text("Batch photo unavailable. You can still open the individual results below.", modifier = Modifier.padding(20.dp))
                }
                is PhotoState.Ready -> BatchPhoto(current.bitmap, ordered, onOpenResult)
            }
        }
        item { BatchSummary(ordered, results.size) }
        item {
            Text("Individual results", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text("Tap an ear for details. Results describe visible surfaces only.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        items(ordered, key = { it.row.id }) { item -> BatchResultRow(item, onOpenResult) }
        if (ordered.size != results.size) item { Text("Some saved results could not be read.", color = MaterialTheme.colorScheme.error) }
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
        Text("Pinch to zoom · tap an outlined ear for details", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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

@Composable
private fun BatchSummary(items: List<BatchItem>, total: Int) {
    val groups = listOf("ExtraClass" to "Extra", "ClassI" to "Class I", "ClassII" to "Class II", "Reject" to "Reject", "Review" to "Review")
    Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = RoundedCornerShape(18.dp)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Batch summary", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text("$total ${if (total == 1) "ear" else "ears"}", style = MaterialTheme.typography.bodyMedium)
            }
            groups.chunked(3).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { (key, label) ->
                        val count = items.count { if (key == "Review") it.finding.needsReinspection || it.finding.gradeKey == "Review" else !it.finding.needsReinspection && it.finding.gradeKey == key }
                        Surface(modifier = Modifier.weight(1f), color = gradeColor(key, key == "Review").copy(alpha = 0.24f), shape = RoundedCornerShape(12.dp)) {
                            Column(Modifier.padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(count.toString(), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                                Text(label, style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                    repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

@Composable
private fun BatchResultRow(item: BatchItem, onOpenResult: (EarResultEntity) -> Unit) {
    val finding = item.finding
    val status = if (finding.needsReinspection) "Review needed" else finding.gradeLabel
    val reason = if (finding.needsReinspection) finding.reviewReasons.firstOrNull() else finding.gradeReasons.firstOrNull()
    Card(onClick = { onOpenResult(item.row) }, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
        Row(Modifier.fillMaxWidth().heightIn(min = 80.dp).padding(10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            PrivatePhoto(File(item.row.imageDirectory, finding.previewFileName), "Corn ear preview", Modifier.size(60.dp).clip(RoundedCornerShape(10.dp)))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Corn ${finding.batchNumber?.toString()?.padStart(2, '0') ?: "—"}", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                Text(status, color = gradeColor(finding.gradeKey, finding.needsReinspection), fontWeight = FontWeight.SemiBold)
                reason?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
            Text("›", style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.primary)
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
