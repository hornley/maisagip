package com.maisagip.app.perf

import androidx.compose.foundation.layout.Arrangement
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.maisagip.app.InspectionUiState
import com.maisagip.app.MainViewModel
import com.maisagip.app.MaisagipApplication
import com.maisagip.app.ui.components.MaisCard
import com.maisagip.app.ui.components.PrimaryButton
import com.maisagip.app.ui.components.QuietButton
import com.maisagip.app.ui.components.SecondaryButton
import com.maisagip.app.ui.components.SectionTitle
import com.maisagip.app.ui.theme.MaisTheme

@Composable
fun PerformancePanel(viewModel: MainViewModel) {
    val recorder = viewModel.getApplication<MaisagipApplication>().performance
    val snapshot by recorder.snapshot.collectAsStateWithLifecycle()
    val parallel by recorder.parallelEars.collectAsStateWithLifecycle()
    val stagedFiles by viewModel.stagedFiles.collectAsStateWithLifecycle()
    val inspectionState by viewModel.inspectionState.collectAsStateWithLifecycle()
    val colors = MaisTheme.colors
    val running = snapshot.progress != null
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) viewModel.importPhotos(listOf(uri))
    }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SectionTitle("Performance (debug)", eyebrow = true, modifier = Modifier.padding(top = 12.dp))
        MaisCard(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SelectionContainer {
                    Text(
                        snapshot.toPlainText(),
                        style = MaterialTheme.typography.bodyMedium,
                        fontFamily = FontFamily.Monospace,
                        color = colors.ink,
                    )
                }
                Text(
                    "Cold runs release the models first, so model loading counts in the model stage. With several workers, classifier_ms and detector_ms are summed worker time scaled to wall time, so the stages add up to total_ms. postprocess_ms is the remaining pipeline time. Repeated runs are not saved.",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.inkMuted,
                )
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "Parallel ear analysis",
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.ink,
                        modifier = Modifier.weight(1f),
                    )
                    Switch(checked = parallel, onCheckedChange = recorder::setParallelEars, enabled = !running)
                }
                snapshot.progress?.let { Text(it, style = MaterialTheme.typography.titleMedium, color = colors.ink) }
                snapshot.error?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = colors.error) }
                if (stagedFiles.isEmpty()) {
                    Text("Choose a photo to enable repeated runs.", style = MaterialTheme.typography.bodyMedium, color = colors.inkMuted)
                }
                if (!running) {
                    SecondaryButton(
                        "Choose photo",
                        onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        enabled = inspectionState !is InspectionUiState.Running,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (running) {
                    SecondaryButton("Stop", onClick = viewModel::cancelExclusive, modifier = Modifier.fillMaxWidth())
                } else {
                    PrimaryButton(
                        "Run selected image $BENCHMARK_RUNS times",
                        onClick = { startRepeatedRun(viewModel) },
                        enabled = stagedFiles.isNotEmpty() && inspectionState !is InspectionUiState.Running,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    QuietButton("Clear results", onClick = recorder::clear)
                }
            }
        }
    }
}
