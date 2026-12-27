package com.maisagip.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.maisagip.app.data.EarResultEntity
import com.maisagip.app.data.HarvestEntity
import com.maisagip.app.ui.components.AnimatedCount
import com.maisagip.app.ui.components.CornEarIllustration
import com.maisagip.app.ui.components.EarVariant
import com.maisagip.app.ui.components.EmptyState
import com.maisagip.app.ui.components.GradeBadge
import com.maisagip.app.ui.components.BadgeSize
import com.maisagip.app.ui.components.GradeCountLabel
import com.maisagip.app.ui.components.GradeKind
import com.maisagip.app.ui.components.GradeOrder
import com.maisagip.app.ui.components.InfoChip
import com.maisagip.app.ui.components.KernelBar
import com.maisagip.app.ui.components.KernelTexture
import com.maisagip.app.ui.components.MaisCard
import com.maisagip.app.ui.components.PrimaryButton
import com.maisagip.app.ui.components.QuietButton
import com.maisagip.app.ui.components.SectionTitle
import com.maisagip.app.ui.components.gradeKindOf
import com.maisagip.app.ui.components.isLargeText
import com.maisagip.app.ui.icons.MaisIcons
import com.maisagip.app.ui.preview.MaisPreviews
import com.maisagip.app.ui.preview.PreviewData
import com.maisagip.app.ui.preview.PreviewSurface
import com.maisagip.app.ui.theme.HuskShape
import com.maisagip.app.ui.theme.MaisTheme
import com.maisagip.app.ui.theme.SmallKernelShape
import com.maisagip.app.ui.theme.enterOnce
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@Composable
fun HarvestHomeScreen(
    harvest: HarvestEntity?,
    results: List<EarResultEntity>,
    onStartHarvest: () -> Unit,
    onInspect: () -> Unit,
    onStartNextHarvest: () -> Unit,
    onOpenResult: (EarResultEntity) -> Unit,
    bottomClearance: Dp = 0.dp,
) {
    val batches = remember(results) { results.groupBy { it.imageDirectory }.values.toList() }
    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(16.dp),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 32.dp + bottomClearance),
        modifier = Modifier.fillMaxWidth(),
    ) {
        if (harvest == null) {
            item {
                EmptyState(
                    title = "Start your harvest",
                    body = "Keep every inspection from this harvest together, on this phone.",
                    action = { PrimaryButton("Start harvest", onStartHarvest, Modifier.fillMaxWidth()) },
                )
            }
            return@LazyColumn
        }
        item { HarvestHero(harvest, results, batches.size) }
        item { PrimaryButton("Inspect corn", onInspect, Modifier.fillMaxWidth(), icon = MaisIcons.Camera, minHeight = 64.dp) }
        if (results.isEmpty()) {
            item {
                EmptyState(
                    title = "Your first ear starts here",
                    body = "Lay ears in one layer on a tray with space between them, then tap Inspect corn.",
                )
            }
        } else {
            item { SectionTitle("Recent batches", Modifier.padding(top = 8.dp)) }
            itemsIndexed(batches, key = { _, batch -> batch.first().imageDirectory }) { index, batch ->
                BatchCard(batch, onClick = { onOpenResult(batch.first()) }, modifier = Modifier.enterOnce(index))
            }
        }
        item {
            QuietButton("Start a new harvest", onStartNextHarvest, Modifier.fillMaxWidth())
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HarvestHero(harvest: HarvestEntity, results: List<EarResultEntity>, batchCount: Int) {
    val colors = MaisTheme.colors
    val reviewCount = results.count { it.needsReinspection }
    val counts = listOf(harvest.extraCount, harvest.classICount, harvest.classIICount, harvest.rejectCount, reviewCount)
    MaisCard(color = colors.hero, shape = HuskShape, modifier = Modifier.fillMaxWidth()) {
        Box {
            KernelTexture(Modifier.matchParentSize(), alpha = 0.18f, reach = 160.dp)
            Column(Modifier.padding(22.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text("STARTED ${dateLabel(harvest.startedAtMillis).uppercase()}", style = MaterialTheme.typography.labelSmall, color = colors.kernel)
                FlowRow(
                    verticalArrangement = Arrangement.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.semantics(mergeDescendants = true) {},
                ) {
                    AnimatedCount(
                        harvest.earCount,
                        if (isLargeText()) MaterialTheme.typography.displayMedium else MaterialTheme.typography.displayLarge,
                        colors.onHero,
                    )
                    Text(
                        if (harvest.earCount == 1) "ear graded" else "ears graded",
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.onHero.copy(alpha = 0.85f),
                        modifier = Modifier.align(Alignment.Bottom).padding(bottom = 10.dp),
                    )
                }
                KernelBar(counts, onDark = true)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    GradeOrder.take(4).forEachIndexed { index, kind -> GradeCountLabel(kind, counts[index], onDark = true) }
                }
                Text(
                    "$batchCount ${if (batchCount == 1) "batch" else "batches"} · $reviewCount to review",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onHero.copy(alpha = 0.8f),
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BatchCard(batch: List<EarResultEntity>, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = MaisTheme.colors
    val first = batch.first()
    val kinds = batch.map { gradeKindOf(it.grade, it.needsReinspection) }
    val counts = GradeOrder.map { kind -> kinds.count { it == kind } }
    val review = batch.count { it.needsReinspection }
    val extra = kinds.count { it == GradeKind.Extra }
    val large = isLargeText()
    MaisCard(onClick = onClick, modifier = modifier.fillMaxWidth()) {
        val thumb: @Composable () -> Unit = {
            Box(
                Modifier
                    .size(72.dp)
                    .clip(SmallKernelShape)
                    .background(colors.surfaceHigh),
                contentAlignment = Alignment.Center,
            ) {
                CornEarIllustration(null, Modifier.size(width = 36.dp, height = 48.dp), variant = EarVariant.Mark)
                PrivatePhoto(File(first.imageDirectory, "batch.jpg"), "Batch photo", Modifier.matchParentSize(), ContentScale.Crop)
            }
        }
        val details: @Composable (Modifier) -> Unit = { detailModifier ->
            Column(detailModifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("${batch.size} ${if (batch.size == 1) "ear" else "ears"}", style = MaterialTheme.typography.titleMedium, color = colors.ink, modifier = Modifier.weight(1f))
                    Text(relativeDay(first.inspectedAtMillis), style = MaterialTheme.typography.bodyMedium, color = colors.soil)
                }
                KernelBar(counts, kernelHeight = 10.dp)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (review > 0) GradeBadge(GradeKind.Review, label = "$review to review", size = BadgeSize.Compact)
                    if (extra > 0) GradeBadge(GradeKind.Extra, label = "$extra Extra", size = BadgeSize.Compact)
                    if (review == 0 && extra == 0) InfoChip("All graded", icon = MaisIcons.Check)
                }
            }
        }
        if (large) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                thumb()
                details(Modifier.fillMaxWidth())
            }
        } else {
            Row(Modifier.padding(14.dp).heightIn(min = 88.dp), horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                thumb()
                details(Modifier.weight(1f))
                Icon(MaisIcons.ChevronRight, contentDescription = null, tint = colors.inkMuted)
            }
        }
    }
}

@Composable
fun EarResultRow(result: EarResultEntity, onOpen: () -> Unit) {
    val colors = MaisTheme.colors
    val finding = remember(result.detailJson) { runCatching { com.maisagip.app.inference.EarFinding.fromJson(result.detailJson) }.getOrNull() }
    val kind = gradeKindOf(result.grade, result.needsReinspection)
    MaisCard(onClick = onOpen, modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().heightIn(min = 72.dp).padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                GradeBadge(kind, label = if (result.needsReinspection) "Review needed" else finding?.gradeLabel ?: kind.longLabel)
                Text(varietyName(result.variety), style = MaterialTheme.typography.bodyMedium, color = colors.inkMuted)
            }
            Icon(MaisIcons.ChevronRight, contentDescription = null, tint = colors.inkMuted)
        }
    }
}

fun dateLabel(epochMillis: Long): String = SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date(epochMillis))

fun relativeDay(epochMillis: Long): String {
    val then = Calendar.getInstance().apply { timeInMillis = epochMillis }
    val now = Calendar.getInstance()
    val sameYear = then.get(Calendar.YEAR) == now.get(Calendar.YEAR)
    val dayDiff = now.get(Calendar.DAY_OF_YEAR) - then.get(Calendar.DAY_OF_YEAR)
    return when {
        sameYear && dayDiff == 0 -> "Today"
        sameYear && dayDiff == 1 -> "Yesterday"
        else -> SimpleDateFormat("dd MMM", Locale.getDefault()).format(Date(epochMillis))
    }
}

fun varietyName(value: String): String = when (value) {
    "yellow_sweet_corn" -> "Sweet Fortune"
    "white_corn" -> "Sweet Pearl"
    else -> value.replace('_', ' ').replaceFirstChar { it.uppercase() }
}

@MaisPreviews
@Composable
private fun HarvestHomePreview() = PreviewSurface {
    HarvestHomeScreen(PreviewData.harvest, PreviewData.results, {}, {}, {}, {})
}

@MaisPreviews
@Composable
private fun HarvestHomeEmptyPreview() = PreviewSurface {
    HarvestHomeScreen(PreviewData.harvest.copy(earCount = 0, extraCount = 0, classICount = 0, classIICount = 0, rejectCount = 0), emptyList(), {}, {}, {}, {})
}
