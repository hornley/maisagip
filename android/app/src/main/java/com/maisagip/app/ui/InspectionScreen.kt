package com.maisagip.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.maisagip.app.InspectionUiState
import com.maisagip.app.inference.EarFinding
import com.maisagip.app.inference.ViewPredictionSummary
import com.maisagip.app.ui.components.BadgeSize
import com.maisagip.app.ui.components.CornEarIllustration
import com.maisagip.app.ui.components.EarVariant
import com.maisagip.app.ui.components.GradeBadge
import com.maisagip.app.ui.components.KernelLoader
import com.maisagip.app.ui.components.KernelProgress
import com.maisagip.app.ui.components.LinearGauge
import com.maisagip.app.ui.components.MaisCard
import com.maisagip.app.ui.components.PrimaryButton
import com.maisagip.app.ui.components.QuietButton
import com.maisagip.app.ui.components.SecondaryButton
import com.maisagip.app.ui.components.gradeKindOf
import com.maisagip.app.ui.components.isLargeText
import com.maisagip.app.ui.icons.MaisIcons
import com.maisagip.app.ui.preview.MaisPreviews
import com.maisagip.app.ui.preview.PreviewData
import com.maisagip.app.ui.preview.PreviewSurface
import com.maisagip.app.ui.theme.MaisTheme
import com.maisagip.app.ui.theme.enterOnce
import java.util.Locale

@Composable
fun InspectionScreen(
    state: InspectionUiState,
    onChangePhotos: () -> Unit,
    onRetry: () -> Unit,
    onReturnHome: () -> Unit,
) {
    val colors = MaisTheme.colors
    when (state) {
        InspectionUiState.Idle -> CenteredState(
            illustration = { CornEarIllustration("Corn ear illustration", Modifier.size(width = 120.dp, height = 160.dp)) },
            title = "Ready to inspect",
            body = null,
        ) { PrimaryButton("Start inspection", onRetry, Modifier.fillMaxWidth()) }
        InspectionUiState.Running -> CenteredState(
            illustration = {
                CornEarIllustration("Corn ear being scanned", Modifier.size(width = if (isLargeText()) 108.dp else 150.dp, height = if (isLargeText()) 144.dp else 200.dp), scanning = true)
            },
            title = "Finding corn ears",
            body = "After detection, each ear is inspected and added here as soon as its result is ready.",
        ) { KernelLoader() }
        is InspectionUiState.Processing -> LazyColumn(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    CornEarIllustration("Corn ear being scanned", Modifier.size(width = 72.dp, height = 96.dp), scanning = true)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Inspecting corn ears", style = MaterialTheme.typography.titleLarge, color = colors.ink, modifier = Modifier.semantics { heading() })
                        Text(
                            "${state.completed} of ${state.total} ready",
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.soil,
                            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                        )
                    }
                }
            }
            item { KernelProgress(state.completed, state.total) }
            item { Text("More results appear as they finish.", style = MaterialTheme.typography.bodyMedium, color = colors.inkMuted) }
            itemsIndexed(state.findings) { index, finding -> LiveEarCard(finding, index, Modifier.enterOnce()) }
        }
        is InspectionUiState.Failed -> CenteredState(
            illustration = { CornEarIllustration("No corn ear found", Modifier.size(width = 108.dp, height = 144.dp), variant = EarVariant.Unknown) },
            title = if (state.message.startsWith("No corn ears")) "No corn detected" else "Inspection could not be completed",
            body = state.message,
        ) {
            PrimaryButton("Try again", onRetry, Modifier.fillMaxWidth())
            SecondaryButton("Retake or change photo", onChangePhotos, Modifier.fillMaxWidth())
            QuietButton("Back to harvest", onReturnHome, Modifier.fillMaxWidth())
        }
        is InspectionUiState.NeedsReview -> VarietyReview(state.predictions, state.message, onChangePhotos, onReturnHome)
        is InspectionUiState.Saved -> CenteredState(
            illustration = { CornEarIllustration("Corn ear illustration", Modifier.size(width = 120.dp, height = 160.dp)) },
            title = "Inspection saved",
            body = null,
        ) { PrimaryButton("View harvest", onReturnHome, Modifier.fillMaxWidth()) }
    }
}

@Composable
private fun CenteredState(
    illustration: @Composable () -> Unit,
    title: String,
    body: String?,
    actions: @Composable () -> Unit,
) {
    val colors = MaisTheme.colors
    LazyColumn(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item { illustration() }
        item { Text(title, style = MaterialTheme.typography.headlineMedium, color = colors.ink, textAlign = TextAlign.Center, modifier = Modifier.semantics { heading() }) }
        body?.let { item { Text(it, style = MaterialTheme.typography.bodyLarge, color = colors.inkMuted, textAlign = TextAlign.Center) } }
        item { Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) { actions() } }
    }
}

@Composable
private fun LiveEarCard(finding: EarFinding, index: Int, modifier: Modifier = Modifier) {
    val colors = MaisTheme.colors
    val number = (finding.batchNumber ?: (index + 1)).toString().padStart(2, '0')
    MaisCard(modifier = modifier.fillMaxWidth()) {
        Row(
            Modifier.heightIn(min = 72.dp).padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Surface(shape = CircleShape, color = colors.kernelSoft, contentColor = colors.ink, modifier = Modifier.size(44.dp)) {
                Box(contentAlignment = Alignment.Center) { Text(number, style = MaterialTheme.typography.titleMedium) }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Corn $number", style = MaterialTheme.typography.titleMedium, color = colors.ink)
                GradeBadge(gradeKindOf(finding.gradeKey), label = finding.gradeLabel, size = BadgeSize.Compact, settle = true)
                if (finding.needsReinspection) GradeBadge(gradeKindOf(finding.gradeKey, true), size = BadgeSize.Compact)
            }
            if (!finding.needsReinspection) Icon(MaisIcons.CheckCircle, contentDescription = "Assessment complete", tint = colors.husk)
        }
    }
}

@Composable
private fun VarietyReview(
    predictions: List<ViewPredictionSummary>,
    message: String,
    onChangePhotos: () -> Unit,
    onReturnHome: () -> Unit,
) {
    val colors = MaisTheme.colors
    LazyColumn(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            MaisCard(color = colors.review.container, modifier = Modifier.fillMaxWidth()) {
                Row(Modifier.padding(18.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Icon(MaisIcons.Review, contentDescription = null, tint = colors.review.ink, modifier = Modifier.size(28.dp))
                    Text(message, style = MaterialTheme.typography.titleMedium, color = colors.review.ink)
                }
            }
        }
        items(predictions) { result ->
            MaisCard(modifier = Modifier.fillMaxWidth()) {
                LinearGauge(
                    value = result.confidence,
                    label = "Photo ${result.number}: ${varietyName(result.variety)}",
                    valueText = String.format(Locale.ROOT, "%.0f%%", result.confidence * 100),
                    modifier = Modifier.padding(16.dp),
                )
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(top = 8.dp)) {
                PrimaryButton("Review photos", onChangePhotos, Modifier.fillMaxWidth())
                QuietButton("Back to harvest", onReturnHome, Modifier.fillMaxWidth())
            }
        }
    }
}

@MaisPreviews
@Composable
private fun InspectionProcessingPreview() = PreviewSurface {
    InspectionScreen(InspectionUiState.Processing(3, 5, PreviewData.findings.take(3)), {}, {}, {})
}

@MaisPreviews
@Composable
private fun InspectionFailedPreview() = PreviewSurface {
    InspectionScreen(InspectionUiState.Failed("No corn ears were found in this photo."), {}, {}, {})
}
