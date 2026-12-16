package com.maisagip.app.ui

import android.graphics.ImageDecoder
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.maisagip.app.data.EarResultEntity
import com.maisagip.app.inference.EarFinding
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun BatchResultScreen(results: List<EarResultEntity>, onOpenResult: (EarResultEntity) -> Unit) {
    val ordered = remember(results) {
        results.mapNotNull { row -> runCatching { row to EarFinding.fromJson(row.detailJson) }.getOrNull() }
            .sortedBy { it.second.batchNumber ?: Int.MAX_VALUE }
    }
    val file = results.firstOrNull()?.let { File(it.imageDirectory, "batch.jpg") }
    var bitmap by remember(file) { mutableStateOf<android.graphics.Bitmap?>(null) }
    LaunchedEffect(file) {
        bitmap = withContext(Dispatchers.IO) {
            file?.takeIf { it.isFile }?.let { runCatching { ImageDecoder.decodeBitmap(ImageDecoder.createSource(it)) }.getOrNull() }
        }
    }
    LazyColumn(modifier = Modifier.fillMaxWidth(), contentPadding = androidx.compose.foundation.layout.PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item {
            Text("Batch inspection", style = MaterialTheme.typography.headlineMedium)
            Text("${results.size} ${if (results.size == 1) "ear" else "ears"} detected", style = MaterialTheme.typography.titleMedium)
            Text("Results describe visible surfaces only. Hidden or obstructed defects may not be detected.", style = MaterialTheme.typography.bodySmall)
        }
        bitmap?.let { image ->
            item {
                var zoom by remember(file) { mutableStateOf(1f) }
                var pan by remember(file) { mutableStateOf(Offset.Zero) }
                Card {
                    Canvas(Modifier.fillMaxWidth().heightIn(min = 320.dp).pointerInput(file) {
                        detectTransformGestures { _, movement, scale, _ ->
                            zoom = (zoom * scale).coerceIn(1f, 4f)
                            pan = if (zoom == 1f) Offset.Zero else pan + movement
                        }
                    }.pointerInput(ordered, zoom, pan) {
                        detectTapGestures { point ->
                            val base = minOf(size.width.toFloat() / image.width, size.height.toFloat() / image.height)
                            val scale = base * zoom
                            val left = (size.width - image.width * scale) / 2f + pan.x
                            val top = (size.height - image.height * scale) / 2f + pan.y
                            val x = (point.x - left) / (image.width * scale)
                            val y = (point.y - top) / (image.height * scale)
                            ordered.firstOrNull { (_, finding) -> finding.batchBox?.let { x >= it.x0 && x <= it.x1 && y >= it.y0 && y <= it.y1 } == true }?.let { onOpenResult(it.first) }
                        }
                    }) {
                        val base = minOf(size.width / image.width, size.height / image.height)
                        val width = image.width * base * zoom
                        val height = image.height * base * zoom
                        val left = (size.width - width) / 2f + pan.x
                        val top = (size.height - height) / 2f + pan.y
                        drawImage(image.asImageBitmap(), dstOffset = androidx.compose.ui.unit.IntOffset(left.toInt(), top.toInt()), dstSize = androidx.compose.ui.unit.IntSize(width.toInt().coerceAtLeast(1), height.toInt().coerceAtLeast(1)))
                        ordered.forEach { (_, finding) ->
                            val bounds = finding.batchBox ?: return@forEach
                            val color = gradeColor(finding.gradeKey, finding.needsReinspection)
                            val x = left + bounds.x0 * width
                            val y = top + bounds.y0 * height
                            drawRect(color, Offset(x, y), Size((bounds.x1 - bounds.x0) * width, (bounds.y1 - bounds.y0) * height), style = Stroke(width = 4.dp.toPx()))
                            val label = "${finding.batchNumber} · ${if (finding.needsReinspection) "Review" else finding.gradeLabel}"
                            val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { textSize = 14.sp.toPx(); setColor(android.graphics.Color.WHITE); setShadowLayer(4f, 1f, 1f, android.graphics.Color.BLACK) }
                            drawContext.canvas.nativeCanvas.drawText(label, x + 4f, (y + paint.textSize).coerceAtMost(size.height), paint)
                        }
                    }
                }
                Text("Pinch to zoom · tap an ear for details", style = MaterialTheme.typography.bodySmall)
            }
        }
        item { Text("Green: Extra · yellow: Class I · orange: Class II or review · red: Reject", style = MaterialTheme.typography.bodySmall) }
        items(ordered, key = { it.first.id }) { (row, finding) ->
            Card(onClick = { onOpenResult(row) }) {
                Column(Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(16.dp)) {
                    Text("Corn ${finding.batchNumber?.toString()?.padStart(2, '0') ?: "—"} · ${if (finding.needsReinspection) "Review needed" else finding.gradeLabel}", style = MaterialTheme.typography.titleMedium)
                    Text(finding.gradeReasons.firstOrNull().orEmpty(), style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

private fun gradeColor(grade: String, review: Boolean): Color = when {
    review -> Color(0xFFFFA000)
    grade == "ExtraClass" -> Color(0xFF1B9B50)
    grade == "ClassI" -> Color(0xFFFFD600)
    grade == "ClassII" -> Color(0xFFFF9800)
    else -> Color(0xFFE53935)
}
