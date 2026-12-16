package com.maisagip.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.maisagip.app.data.EarResultEntity
import com.maisagip.app.data.HarvestEntity
import java.text.SimpleDateFormat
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
) {
    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(16.dp),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 20.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        if (harvest == null) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("MAISAGIP", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    Text("A clearer view of your harvest", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                    Text("Start a harvest to keep your corn inspections together.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Button(onClick = onStartHarvest, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
                        Text("Start harvest")
                    }
                }
            }
        } else {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("YOUR HARVEST", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Column {
                            Text("Current harvest", style = MaterialTheme.typography.titleMedium)
                            Text(dateLabel(harvest.startedAtMillis), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text("${harvest.earCount} ${if (harvest.earCount == 1) "ear" else "ears"}", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                    }
                    Button(onClick = onInspect, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
                        Text("Inspect corn")
                    }
                    OutlinedButton(onClick = onStartNextHarvest, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
                        Text("Start a new harvest")
                    }
                }
                }
            }
            item { Text("${results.map { it.imageDirectory }.distinct().size} batches inspected", style = MaterialTheme.typography.titleMedium) }
            item { Text("Grade distribution", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold) }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    GradeCount("Extra", harvest.extraCount, Modifier.weight(1f))
                    GradeCount("Class I", harvest.classICount, Modifier.weight(1f))
                    GradeCount("Class II", harvest.classIICount, Modifier.weight(1f))
                    GradeCount("Reject", harvest.rejectCount, Modifier.weight(1f))
                }
            }
            if (results.isEmpty()) {
                item { Card { Column(Modifier.padding(20.dp)) {
                    Text("Your first inspection starts here", style = MaterialTheme.typography.titleMedium)
                    Text("Place ears apart in a tray, then take a photo.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                } } }
            } else {
                item { Text("Recent batches", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Medium) }
                val batches = results.groupBy { it.imageDirectory }.values.toList()
                items(batches, key = { it.first().imageDirectory }) { batch ->
                    Card(modifier = Modifier.fillMaxWidth().clickable { onOpenResult(batch.first()) }) {
                        Column(Modifier.fillMaxWidth().heightIn(min = 72.dp).padding(16.dp)) {
                            Text("${batch.size} ${if (batch.size == 1) "ear" else "ears"}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            Text("${dateLabel(batch.first().inspectedAtMillis)} · ${batch.count { it.needsReinspection }} need review", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GradeCount(label: String, count: Int, modifier: Modifier = Modifier) {
    Surface(modifier = modifier, color = MaterialTheme.colorScheme.surface, shape = MaterialTheme.shapes.medium) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(vertical = 12.dp, horizontal = 4.dp)) {
            Text(count.toString(), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun EarResultRow(result: EarResultEntity, onOpen: () -> Unit) {
    val finding = remember(result.detailJson) { runCatching { com.maisagip.app.inference.EarFinding.fromJson(result.detailJson) }.getOrNull() }
    Card(modifier = Modifier.fillMaxWidth().clickable(onClick = onOpen)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(finding?.gradeLabel ?: result.grade, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(varietyName(result.variety), style = MaterialTheme.typography.bodyMedium)
                if (result.needsReinspection) Text("Review needed", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.error)
            }
            Text("›", style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

fun dateLabel(epochMillis: Long): String = SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date(epochMillis))

fun varietyName(value: String): String = when (value) {
    "yellow_sweet_corn" -> "Sweet Fortune"
    "white_corn" -> "Sweet Pearl"
    else -> value.replace('_', ' ').replaceFirstChar { it.uppercase() }
}
