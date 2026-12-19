package com.maisagip.app.inference

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ScanChoiceTest {
    @Test
    fun offersFourOptionsWithDefaultFirst() {
        assertEquals(
            listOf("Default", "With husk", "Partial open", "Without husk"),
            ScanChoice.entries.map { it.label },
        )
        assertEquals(ScanChoice.Default, ScanChoice.entries.first())
    }

    @Test
    fun defaultUsesTheCurrentDefaultInspectionMode() {
        assertEquals(InspectionMode.WithoutHusk, ScanChoice.Default.mode)
        assertEquals(InspectionMode.WithoutHusk, ScanChoice.WithoutHusk.mode)
    }

    @Test
    fun huskOptionsMapToTheExistingModes() {
        assertEquals(InspectionMode.HuskIntact, ScanChoice.WithHusk.mode)
        assertEquals(InspectionMode.HuskPartial, ScanChoice.PartialOpen.mode)
    }

    @Test
    fun partialOpenIsNotAvailableYet() {
        assertFalse(ScanChoice.PartialOpen.isAvailable)
        assertTrue(ScanChoice.entries.filter { it != ScanChoice.PartialOpen }.all { it.isAvailable })
    }

    @Test
    fun onlyIntactHuskIsLimitedToOnePhoto() {
        assertEquals(listOf(ScanChoice.WithHusk), ScanChoice.entries.filter { it.singlePhotoOnly })
    }
}
