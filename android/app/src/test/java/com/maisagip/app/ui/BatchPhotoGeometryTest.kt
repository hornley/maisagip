package com.maisagip.app.ui

import androidx.compose.ui.geometry.Offset
import org.junit.Assert.assertEquals
import org.junit.Test

class BatchPhotoGeometryTest {
    @Test
    fun landscapeImageFitsAndCentersInSquare() {
        val rect = photoRect(400f, 400f, 1600, 800, 1f, Offset.Zero)
        assertEquals(0f, rect.left, 0.001f)
        assertEquals(100f, rect.top, 0.001f)
        assertEquals(400f, rect.width, 0.001f)
        assertEquals(200f, rect.height, 0.001f)
    }

    @Test
    fun zoomAndPanMoveOverlayWithPhoto() {
        val rect = photoRect(400f, 400f, 1600, 800, 2f, Offset(20f, -10f))
        assertEquals(-180f, rect.left, 0.001f)
        assertEquals(-10f, rect.top, 0.001f)
        assertEquals(800f, rect.width, 0.001f)
        assertEquals(400f, rect.height, 0.001f)
    }
}
