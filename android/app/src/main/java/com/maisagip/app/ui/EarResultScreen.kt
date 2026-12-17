package com.maisagip.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.maisagip.app.data.EarResultEntity
import com.maisagip.app.inference.EarFinding
import com.maisagip.app.ui.components.BadgeSize
import com.maisagip.app.ui.components.BottomActionBar
import com.maisagip.app.ui.components.BulletRow
import com.maisagip.app.ui.components.ChecklistRow
import com.maisagip.app.ui.components.CornEarIllustration
import com.maisagip.app.ui.components.EarVariant
import com.maisagip.app.ui.components.GradeBadge
import com.maisagip.app.ui.components.GradeKind
import com.maisagip.app.ui.components.InfoChip
import com.maisagip.app.ui.components.LinearGauge
import com.maisagip.app.ui.components.MaisCard
import com.maisagip.app.ui.components.PrimaryButton
import com.maisagip.app.ui.components.RadialGauge
import com.maisagip.app.ui.components.SectionTitle
import com.maisagip.app.ui.components.gradeKindOf
import com.maisagip.app.ui.components.isLargeText
import com.maisagip.app.ui.icons.MaisIcons
import com.maisagip.app.ui.preview.MaisPreviews
import com.maisagip.app.ui.preview.PreviewData
import com.maisagip.app.ui.preview.PreviewSurface
import com.maisagip.app.ui.theme.KernelShape
import com.maisagip.app.ui.theme.MaisTheme
import java.io.File
import java.util.Locale

@Composable
fun EarResultScreen(result: EarResultEntity, onInspectMore: () -> Unit) {
    val colors = MaisTheme.colors
    val finding = remember(result.detailJson) { runCatching { EarFinding.fromJson(result.detailJson) }.getOrNull() }
    if (finding == null) {
        Column(Modifier.fillMaxWidth().padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            CornEarIllustration("No readable result", Modifier.size(width = 90.dp, height = 120.dp), variant = EarVariant.Unknown)
            Text("This result could not be read. Inspect the ear again.", style = MaterialTheme.typography.bodyLarge, color = colors.ink)
        }
        return
    }
    EarResultContent(finding, File(result.imageDirectory, finding.previewFileName), onInspectMore)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EarResultContent(finding: EarFinding, preview: File, onInspectMore: () -> Unit) {
    val colors = MaisTheme.colors
    val kind = gradeKindOf(finding.gradeKey)
    val large = isLargeText()
    Column(Modifier.fillMaxSize()) {
        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(16.dp),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 24.dp),
            modifier = Modifier.weight(1f).fillMaxWidth(),
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    val eyebrow = listOfNotNull(finding.batchNumber?.let { "Corn ${it.toString().padStart(2, '0')}" }, varietyName(finding.varietyClass)).joinToString(" · ")
                    SectionTitle(eyebrow, eyebrow = true)
                    GradeBadge(kind, label = finding.gradeLabel, size = BadgeSize.Hero, shimmer = kind == GradeKind.Extra, settle = true)
                    if (finding.needsReinspection) GradeBadge(GradeKind.Review, label = "Review this result")
                }
            }
            if (finding.reviewReasons.isNotEmpty()) {
                item {
                    MaisCard(color = colors.review.container, modifier = Modifier.fillMaxWidth()) {
                        Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Icon(MaisIcons.Alert, contentDescription = null, tint = colors.review.ink, modifier = Modifier.size(24.dp))
                            Text(finding.reviewReasons.joinToString(" "), style = MaterialTheme.typography.bodyLarge, color = colors.review.ink)
                        }
                    }
                }
            }
            item {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(260.dp)
                        .clip(KernelShape)
                        .background(colors.surfaceHigh),
                    contentAlignment = Alignment.Center,
                ) {
                    CornEarIllustration(null, Modifier.size(width = 60.dp, height = 80.dp), variant = EarVariant.Mark)
                    PrivatePhoto(preview, "Annotated corn ear inspection", Modifier.fillMaxSize())
                }
            }
            item {
                val gauges: @Composable (Modifier) -> Unit = { cellModifier ->
                    MaisCard(modifier = cellModifier) {
                        RadialGauge(
                            value = finding.kernelCompleteness,
                            label = "Kernel completeness",
                            valueText = percent(finding.kernelCompleteness),
                            modifier = Modifier.padding(16.dp).fillMaxWidth(),
                        )
                    }
                }
                val linear: @Composable (Modifier) -> Unit = { cellModifier ->
                    MaisCard(modifier = cellModifier) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            LinearGauge(finding.defectCoverage, "Defect coverage", percent(finding.defectCoverage))
                            Text("Ear size", style = MaterialTheme.typography.labelMedium, color = colors.inkMuted)
                            InfoChip(finding.earSize.replaceFirstChar { it.uppercase() }, icon = MaisIcons.Harvest, container = colors.kernelSoft)
                        }
                    }
                }
                if (large) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        gauges(Modifier.fillMaxWidth())
                        linear(Modifier.fillMaxWidth())
                    }
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        gauges(Modifier.weight(1f))
                        linear(Modifier.weight(1f))
                    }
                }
            }
            finding.detectionConfidence?.let { confidence ->
                item { Text("Ear detection confidence: ${percent(confidence)}", style = MaterialTheme.typography.bodyMedium, color = colors.inkMuted) }
            }
            item { SectionTitle("Defects") }
            item {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (finding.defects.isEmpty()) {
                        InfoChip("No supported defects detected", icon = MaisIcons.Check, container = colors.extra.container, content = colors.extra.ink)
                    } else {
                        finding.defects.forEach { defect ->
                            InfoChip(
                                "${defect.className.replace('_', ' ').replaceFirstChar { it.uppercase() }} · ${defect.count} · ${percent(defect.coverage)}",
                                icon = MaisIcons.Alert,
                                container = colors.classII.container,
                                content = colors.classII.ink,
                            )
                        }
                    }
                }
            }
            item { SectionTitle("Why this grade") }
            items(finding.gradeReasons) { reason -> BulletRow(reason) }
            item { SectionTitle("Use") }
            item {
                MaisCard(color = colors.surfaceHigh, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(finding.utilization.replace('_', ' ').replaceFirstChar { it.uppercase() }, style = MaterialTheme.typography.titleMedium, color = colors.ink)
                        Text(finding.utilizationReason, style = MaterialTheme.typography.bodyLarge, color = colors.inkMuted)
                    }
                }
            }
            if (finding.recommendations.isNotEmpty()) {
                item { SectionTitle("Recommendations") }
                items(finding.recommendations) { option -> ChecklistRow(option.label) }
            }
            item {
                Text("Visual findings do not determine food safety.", style = MaterialTheme.typography.bodySmall, color = colors.inkMuted)
            }
        }
        BottomActionBar {
            PrimaryButton("Inspect more", onInspectMore, Modifier.fillMaxWidth(), icon = MaisIcons.Camera)
        }
    }
}

private fun percent(value: Float) = String.format(Locale.ROOT, "%.1f%%", value * 100)

@MaisPreviews
@Composable
private fun EarResultPreview() = PreviewSurface {
    EarResultContent(PreviewData.finding(0), File("/preview/ear.jpg"), onInspectMore = {})
}

@MaisPreviews
@Composable
private fun EarResultReviewPreview() = PreviewSurface {
    EarResultContent(PreviewData.finding(2), File("/preview/ear.jpg"), onInspectMore = {})
}
