package com.maisagip.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.maisagip.app.data.HarvestEntity
import com.maisagip.app.ui.components.EmptyState
import com.maisagip.app.ui.components.GradeCountLabel
import com.maisagip.app.ui.components.GradeOrder
import com.maisagip.app.ui.components.KernelBar
import com.maisagip.app.ui.components.MaisCard
import com.maisagip.app.ui.components.drawKernel
import com.maisagip.app.ui.preview.MaisPreviews
import com.maisagip.app.ui.preview.PreviewData
import com.maisagip.app.ui.preview.PreviewSurface
import com.maisagip.app.ui.theme.MaisTheme
import com.maisagip.app.ui.theme.enterOnce

@Composable
fun HarvestHistoryScreen(harvests: List<HarvestEntity>, bottomClearance: Dp = 0.dp) {
    if (harvests.isEmpty()) {
        Box(Modifier.fillMaxWidth().padding(24.dp)) {
            EmptyState(
                title = "Finished harvests appear here",
                body = "When you start a new harvest, the current one is saved here as a summary.",
            )
        }
        return
    }
    LazyColumn(
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 32.dp + bottomClearance),
        modifier = Modifier.fillMaxWidth(),
    ) {
        itemsIndexed(harvests, key = { _, harvest -> harvest.id }) { index, harvest ->
            TimelineEntry(harvest, isLast = index == harvests.lastIndex, modifier = Modifier.enterOnce(index))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TimelineEntry(harvest: HarvestEntity, isLast: Boolean, modifier: Modifier = Modifier) {
    val colors = MaisTheme.colors
    val counts = listOf(harvest.extraCount, harvest.classICount, harvest.classIICount, harvest.rejectCount)
    val range = harvest.archivedAtMillis?.let { "${dateLabel(harvest.startedAtMillis)} – ${dateLabel(it)}" } ?: "Started ${dateLabel(harvest.startedAtMillis)}"
    Row(modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Canvas(Modifier.width(18.dp).fillMaxHeight()) {
            val center = size.width / 2f
            val stroke = 2.dp.toPx()
            val node = Size(14.dp.toPx(), 16.dp.toPx())
            val top = 22.dp.toPx()
            drawLine(colors.soil.copy(alpha = 0.5f), Offset(center, 0f), Offset(center, if (isLast) top else size.height), strokeWidth = stroke)
            drawKernel(Offset(center - node.width / 2f, top - node.height / 2f), node, colors.kernel)
        }
        MaisCard(modifier = Modifier.weight(1f).padding(bottom = 14.dp)) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(range, style = MaterialTheme.typography.bodyMedium, color = colors.soil)
                Text("${harvest.earCount} ${if (harvest.earCount == 1) "ear" else "ears"}", style = MaterialTheme.typography.titleLarge, color = colors.ink)
                KernelBar(counts, kernelHeight = 10.dp, animate = false)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    GradeOrder.take(4).forEachIndexed { index, kind -> GradeCountLabel(kind, counts[index], onDark = false) }
                }
            }
        }
    }
}

@MaisPreviews
@Composable
private fun HistoryPreview() = PreviewSurface { HarvestHistoryScreen(PreviewData.archived) }

@MaisPreviews
@Composable
private fun HistoryEmptyPreview() = PreviewSurface { HarvestHistoryScreen(emptyList()) }
