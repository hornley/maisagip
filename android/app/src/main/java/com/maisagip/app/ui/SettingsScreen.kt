package com.maisagip.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.maisagip.app.ui.components.InfoChip
import com.maisagip.app.ui.components.MaisCard
import com.maisagip.app.ui.components.SectionTitle
import com.maisagip.app.ui.icons.MaisIcons
import com.maisagip.app.ui.preview.MaisPreviews
import com.maisagip.app.ui.preview.PreviewSurface
import com.maisagip.app.ui.theme.MaisTheme
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(confidence: Float, onConfidenceChanged: (Float) -> Unit, extraContent: @Composable () -> Unit = {}) {
    SettingsContent(confidence, onConfidenceChanged, extraContent)
}

@Composable
private fun SettingsContent(confidence: Float, onConfidenceChanged: (Float) -> Unit, extraContent: @Composable () -> Unit = {}) {
    val colors = MaisTheme.colors
    val percent = (confidence * 100).roundToInt()
    Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SectionTitle("Inspection", eyebrow = true)
        MaisCard(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Review threshold", style = MaterialTheme.typography.titleMedium, color = colors.ink, modifier = Modifier.weight(1f))
                    InfoChip("$percent%", container = colors.kernelSoft)
                }
                Slider(
                    value = confidence,
                    onValueChange = onConfidenceChanged,
                    valueRange = 0.50f..0.80f,
                    colors = SliderDefaults.colors(
                        thumbColor = colors.kernelDeep,
                        activeTrackColor = colors.kernel,
                        inactiveTrackColor = colors.outline,
                    ),
                    modifier = Modifier.semantics { stateDescription = "$percent percent. Higher flags more ears for review." },
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Flags fewer", style = MaterialTheme.typography.labelMedium, color = colors.inkMuted)
                    Text("Flags more", style = MaterialTheme.typography.labelMedium, color = colors.inkMuted)
                }
                Text(
                    "When Maisagip is less than $percent% sure it found an ear or identified its variety, it marks the result \"Review needed\" so a person can check it.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = colors.ink,
                )
            }
        }
        SectionTitle("Your data", eyebrow = true, modifier = Modifier.padding(top = 12.dp))
        MaisCard(modifier = Modifier.fillMaxWidth()) {
            Row(Modifier.padding(18.dp), horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(MaisIcons.Lock, contentDescription = null, tint = colors.husk, modifier = Modifier.size(28.dp))
                Text("Everything stays on this device. No internet needed.", style = MaterialTheme.typography.bodyLarge, color = colors.ink)
            }
        }
        extraContent()
    }
}

@MaisPreviews
@Composable
private fun SettingsPreview() = PreviewSurface { SettingsContent(0.65f, {}) }
