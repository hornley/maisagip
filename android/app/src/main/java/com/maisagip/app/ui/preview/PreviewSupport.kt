package com.maisagip.app.ui.preview

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.maisagip.app.data.EarResultEntity
import com.maisagip.app.data.HarvestEntity
import com.maisagip.app.inference.Box as EarBox
import com.maisagip.app.inference.EarFinding
import com.maisagip.app.inference.MergedDefect
import com.maisagip.app.inference.RecommendationOption
import com.maisagip.app.ui.theme.MaisTheme
import com.maisagip.app.ui.theme.MaisagipTheme

@Preview(name = "Light 1.0x", widthDp = 360, heightDp = 800, showBackground = true)
@Preview(name = "Dark 1.0x", widthDp = 360, heightDp = 800, showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES or Configuration.UI_MODE_TYPE_NORMAL)
@Preview(name = "Light 2.0x", widthDp = 360, heightDp = 800, showBackground = true, fontScale = 2f)
@Preview(name = "Dark 2.0x", widthDp = 360, heightDp = 800, showBackground = true, fontScale = 2f, uiMode = Configuration.UI_MODE_NIGHT_YES or Configuration.UI_MODE_TYPE_NORMAL)
annotation class MaisPreviews

@Composable
fun PreviewSurface(content: @Composable () -> Unit) {
    MaisagipTheme {
        Box(Modifier.fillMaxSize().background(MaisTheme.colors.background)) { content() }
    }
}

object PreviewData {
    private const val DAY = 86_400_000L
    private const val NOW = 1_797_465_600_000L

    val harvest = HarvestEntity(
        id = "h1",
        startedAtMillis = NOW - 5 * DAY,
        earCount = 48,
        extraCount = 22,
        classICount = 14,
        classIICount = 8,
        rejectCount = 4,
    )

    val archived = listOf(
        HarvestEntity("a1", NOW - 20 * DAY, NOW - 12 * DAY, 64, 30, 20, 9, 5),
        HarvestEntity("a2", NOW - 40 * DAY, NOW - 31 * DAY, 37, 12, 15, 6, 4),
    )

    private val gradeRows = listOf(
        Triple("ExtraClass", "Extra Class", false),
        Triple("ClassI", "Class I", false),
        Triple("ClassII", "Class II", true),
        Triple("Reject", "Reject", false),
        Triple("ExtraClass", "Extra Class", false),
    )

    fun finding(index: Int): EarFinding {
        val (key, label, review) = gradeRows[index % gradeRows.size]
        return EarFinding(
            gradeKey = key,
            gradeLabel = label,
            varietyClass = "yellow_sweet_corn",
            varietyConfidence = 0.93f,
            defectCoverage = 0.018f,
            severePresent = false,
            earSize = "large",
            kernelCompleteness = 0.96f,
            defects = listOf(MergedDefect("tip_unfilled", 1, 0.004f, 0.81f, listOf(1), EarBox(0.1f, 0.1f, 0.2f, 0.2f))),
            gradeReasons = listOf("Meets $label criteria: 1.8% coverage is below 2.0%."),
            utilization = "fresh_market",
            utilizationReason = "Kernels are complete and defects are minor.",
            recommendations = listOf(RecommendationOption("Sell as fresh ear"), RecommendationOption("Keep shaded and cool after harvest")),
            needsReinspection = review,
            reviewReasons = if (review) listOf("Ear detection confidence is below the selected threshold.") else emptyList(),
            viewCount = 1,
            previewFileName = "ear_$index.jpg",
            batchBox = EarBox(0.05f + index * 0.18f, 0.2f, 0.2f + index * 0.18f, 0.8f),
            batchNumber = index + 1,
            detectionConfidence = 0.94f,
        )
    }

    val findings = List(5) { finding(it) }

    val results = findings.mapIndexed { index, finding ->
        EarResultEntity(
            id = "r$index",
            harvestId = "h1",
            inspectedAtMillis = NOW - (index / 3) * DAY,
            grade = finding.gradeKey,
            variety = finding.varietyClass,
            needsReinspection = finding.needsReinspection,
            detailJson = finding.toJson(),
            imageDirectory = if (index < 3) "/preview/batch-a" else "/preview/batch-b",
        )
    }
}
