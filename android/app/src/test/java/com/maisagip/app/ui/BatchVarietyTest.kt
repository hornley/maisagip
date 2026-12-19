package com.maisagip.app.ui

import com.maisagip.app.inference.Box
import com.maisagip.app.inference.EarFinding
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BatchVarietyTest {
    private fun finding(
        variety: String,
        gradeKey: String = "Extra",
        needsReinspection: Boolean = false,
    ) = EarFinding(
        gradeKey = gradeKey,
        gradeLabel = gradeKey,
        varietyClass = variety,
        varietyConfidence = 0.9f,
        defectCoverage = 0f,
        severePresent = false,
        earSize = "medium",
        kernelCompleteness = 1f,
        defects = emptyList(),
        gradeReasons = emptyList(),
        utilization = "fresh_market",
        utilizationReason = "",
        recommendations = emptyList(),
        needsReinspection = needsReinspection,
        reviewReasons = emptyList(),
        viewCount = 1,
        previewFileName = "ear.jpg",
    )

    private fun ears(vararg findings: EarFinding?) = findings.mapIndexed { index, finding ->
        BatchEar(index + 1, Box(0f, 0f, 1f, 1f), finding)
    }

    @Test
    fun singleVarietyShowsItsName() {
        val label = batchVarietyLabel(ears(finding("yellow_sweet_corn"), finding("yellow_sweet_corn")))
        assertEquals("Sweet Fortune", label)
    }

    @Test
    fun differentVarietiesAreReportedAsMixed() {
        val label = batchVarietyLabel(ears(finding("yellow_sweet_corn"), finding("white_corn")))
        assertEquals("Mixed varieties", label)
    }

    @Test
    fun noAnalyzedEarsHasNoVariety() {
        assertNull(batchVarietyLabel(ears(null, null)))
        assertNull(batchVarietyLabel(emptyList()))
    }

    @Test
    fun notGradableEarsDoNotContributeAVariety() {
        val label = batchVarietyLabel(ears(finding("unknown", gradeKey = "NotGradable"), finding("white_corn")))
        assertEquals("Sweet Pearl", label)
        assertNull(batchVarietyLabel(ears(finding("unknown", gradeKey = "NotGradable"))))
    }

    @Test
    fun uncertainEarsAreIgnoredWhenConfidentOnesExist() {
        val label = batchVarietyLabel(
            ears(finding("yellow_sweet_corn"), finding("white_corn", needsReinspection = true)),
        )
        assertEquals("Sweet Fortune", label)
    }

    @Test
    fun uncertainEarsAreUsedWhenNothingElseIsKnown() {
        val label = batchVarietyLabel(ears(finding("white_corn", needsReinspection = true)))
        assertEquals("Sweet Pearl", label)
    }
}
