package com.maisagip.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.maisagip.app.InspectionUiState
import com.maisagip.app.ScanTimings
import com.maisagip.app.data.EarResultEntity
import com.maisagip.app.inference.EarSlot
import com.maisagip.app.inference.InspectionMode
import com.maisagip.app.inference.ViewPredictionSummary
import com.maisagip.app.ui.components.CornEarIllustration
import com.maisagip.app.ui.components.EarVariant
import com.maisagip.app.ui.components.LinearGauge
import com.maisagip.app.ui.components.MaisCard
import com.maisagip.app.ui.components.PrimaryButton
import com.maisagip.app.ui.components.QuietButton
import com.maisagip.app.ui.icons.MaisIcons
import com.maisagip.app.ui.preview.MaisPreviews
import com.maisagip.app.ui.preview.PreviewData
import com.maisagip.app.ui.preview.PreviewSurface
import com.maisagip.app.ui.theme.MaisTheme
import java.io.File
import java.util.Locale

private data class LiveBatch(
    val photoFile: File?,
    val mode: InspectionMode,
    val ears: List<BatchEar>,
    val inProgress: Boolean,
    val banner: BatchBanner? = null,
    val unreadable: Boolean = false,
    val dateMillis: Long? = null,
)

private fun List<EarSlot>.toBatchEars(): List<BatchEar> = map { BatchEar(it.number, it.box, it.finding) }

@Composable
fun InspectionScreen(
    state: InspectionUiState,
    timings: ScanTimings,
    onChangePhotos: () -> Unit,
    onRetry: () -> Unit,
    onReturnHome: () -> Unit,
    onScanAgain: () -> Unit,
    onOpenFullResult: (EarResultEntity) -> Unit,
    harvestEarCount: Int? = null,
    fresh: Boolean = false,
    onDismissFresh: () -> Unit = {},
) {
    val startedAt = remember { System.currentTimeMillis() }
    val live: LiveBatch? = when (state) {
        is InspectionUiState.Running -> LiveBatch(state.photo, state.mode, state.slots.toBatchEars(), inProgress = true, dateMillis = startedAt)
        is InspectionUiState.Failed -> if (state.photo != null || state.slots.isNotEmpty()) {
            val noEars = state.message.startsWith("No corn ears")
            LiveBatch(
                photoFile = state.photo,
                mode = state.mode,
                ears = state.slots.toBatchEars(),
                inProgress = false,
                dateMillis = startedAt,
                banner = BatchBanner(
                    title = if (noEars) "No corn detected" else "Inspection could not be completed",
                    body = state.message,
                    actionLabel = if (noEars) "Retake" else "Try again",
                    onAction = if (noEars) onChangePhotos else onRetry,
                    secondaryLabel = if (noEars) "Try again" else "Retake or change photo",
                    onSecondary = if (noEars) onRetry else onChangePhotos,
                ),
            )
        } else null
        is InspectionUiState.Saved -> {
            val ears = batchEarsFromRows(state.results)
            LiveBatch(
                photoFile = state.results.firstOrNull()?.let { File(it.imageDirectory, "batch.jpg") },
                mode = ears.firstOrNull()?.finding?.inspectionMode ?: InspectionMode.WithoutHusk,
                ears = ears,
                inProgress = false,
                unreadable = ears.size != state.results.size,
                dateMillis = state.results.firstOrNull()?.inspectedAtMillis,
            )
        }
        else -> null
    }
    if (live != null) {
        BatchResultContent(
            photoFile = live.photoFile,
            mode = live.mode,
            ears = live.ears,
            inProgress = live.inProgress,
            dateMillis = live.dateMillis,
            onScanAgain = onScanAgain,
            onReturnHome = onReturnHome,
            banner = live.banner,
            timings = timings,
            harvestEarCount = harvestEarCount,
            fresh = fresh,
            onDismissFresh = onDismissFresh,
            onOpenFullResult = onOpenFullResult,
            unreadable = live.unreadable,
        )
        return
    }
    when (state) {
        InspectionUiState.Idle -> CenteredState(
            illustration = { CornEarIllustration("Corn ear illustration", Modifier.size(width = 120.dp, height = 160.dp)) },
            title = "Ready to inspect",
            body = null,
        ) { PrimaryButton("Start inspection", onRetry, Modifier.fillMaxWidth()) }
        is InspectionUiState.Failed -> CenteredState(
            illustration = { CornEarIllustration("No corn ear found", Modifier.size(width = 108.dp, height = 144.dp), variant = EarVariant.Unknown) },
            title = if (state.message.startsWith("No corn ears")) "No corn detected" else "Inspection could not be completed",
            body = state.message,
        ) {
            PrimaryButton("Try again", onRetry, Modifier.fillMaxWidth())
            com.maisagip.app.ui.components.SecondaryButton("Retake or change photo", onChangePhotos, Modifier.fillMaxWidth())
            QuietButton("Back to harvest", onReturnHome, Modifier.fillMaxWidth())
        }
        is InspectionUiState.NeedsReview -> VarietyReview(state.predictions, state.message, onChangePhotos, onReturnHome)
        else -> Unit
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
private fun InspectionPartialPreview() = PreviewSurface {
    val slots = PreviewData.findings.mapIndexed { index, finding ->
        EarSlot(index + 1, finding.batchBox!!, finding.takeIf { index < 3 })
    }
    InspectionScreen(
        state = InspectionUiState.Running(null, InspectionMode.WithoutHusk, slots),
        timings = ScanTimings(firstOutlineMs = 820),
        onChangePhotos = {},
        onRetry = {},
        onReturnHome = {},
        onScanAgain = {},
        onOpenFullResult = {},
    )
}

@MaisPreviews
@Composable
private fun InspectionFailedPreview() = PreviewSurface {
    InspectionScreen(
        state = InspectionUiState.Failed("No corn ears were detected. Position the corn within the camera frame and try again."),
        timings = ScanTimings(),
        onChangePhotos = {},
        onRetry = {},
        onReturnHome = {},
        onScanAgain = {},
        onOpenFullResult = {},
    )
}
