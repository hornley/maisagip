package com.maisagip.app.inference

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ScaleMarkerTest {
    private val width = 800
    private val height = 500

    private fun canvas(background: Int = 255): ByteArray = ByteArray(width * height * 3) { background.toByte() }

    private fun fillRotatedRect(
        pixels: ByteArray,
        cx: Float,
        cy: Float,
        w: Float,
        h: Float,
        degrees: Double,
        value: Int,
        mask: BooleanArray? = null,
    ) {
        val angle = Math.toRadians(degrees)
        val c = cos(angle).toFloat()
        val s = sin(angle).toFloat()
        for (y in 0 until height) for (x in 0 until width) {
            val dx = x - cx
            val dy = y - cy
            val u = dx * c + dy * s
            val v = -dx * s + dy * c
            if (abs(u) <= w / 2f && abs(v) <= h / 2f) {
                val base = (y * width + x) * 3
                pixels[base] = value.toByte()
                pixels[base + 1] = value.toByte()
                pixels[base + 2] = value.toByte()
                mask?.set(y * width + x, true)
            }
        }
    }

    @Test
    fun rotatedSquareGivesPixelsPerCentimetre() {
        val pixels = canvas()
        fillRotatedRect(pixels, 120f, 120f, 60f, 60f, 20.0, 0)
        val scale = ScaleMarker.detect(RgbImage(width, height, pixels))
        assertNotNull(scale)
        assertEquals(12f, scale!!.pixelsPerCm, 0.6f)
        assertEquals(1, scale.markerCount)
        assertTrue(scale.consistent)
    }

    @Test
    fun noMarkerReturnsNull() {
        assertNull(ScaleMarker.detect(RgbImage(width, height, canvas())))
    }

    @Test
    fun darkCircleIsNotAMarker() {
        val pixels = canvas()
        for (y in 0 until height) for (x in 0 until width) {
            val dx = x - 200
            val dy = y - 200
            if (dx * dx + dy * dy <= 30 * 30) {
                val base = (y * width + x) * 3
                pixels[base] = 0
                pixels[base + 1] = 0
                pixels[base + 2] = 0
            }
        }
        assertNull(ScaleMarker.detect(RgbImage(width, height, pixels)))
    }

    @Test
    fun darkRectangleThatIsNotSquareIsRejected() {
        val pixels = canvas()
        fillRotatedRect(pixels, 300f, 200f, 120f, 40f, 10.0, 0)
        assertNull(ScaleMarker.detect(RgbImage(width, height, pixels)))
    }

    @Test
    fun squareWithoutBrightSurroundingIsRejected() {
        val pixels = canvas(background = 100)
        fillRotatedRect(pixels, 300f, 200f, 60f, 60f, 0.0, 0)
        assertNull(ScaleMarker.detect(RgbImage(width, height, pixels)))
    }

    @Test
    fun excludedPixelsAreIgnored() {
        val pixels = canvas()
        val mask = BooleanArray(width * height)
        fillRotatedRect(pixels, 300f, 200f, 60f, 60f, 0.0, 0, mask)
        assertNull(ScaleMarker.detect(RgbImage(width, height, pixels), mask))
    }

    @Test
    fun disagreeingMarkersAreNotConsistent() {
        val pixels = canvas()
        fillRotatedRect(pixels, 120f, 120f, 60f, 60f, 0.0, 0)
        fillRotatedRect(pixels, 600f, 300f, 75f, 75f, 15.0, 0)
        val scale = ScaleMarker.detect(RgbImage(width, height, pixels))
        assertNotNull(scale)
        assertEquals(2, scale!!.markerCount)
        assertFalse(scale.consistent)
    }

    @Test
    fun agreeingMarkersAreConsistent() {
        val pixels = canvas()
        fillRotatedRect(pixels, 120f, 120f, 60f, 60f, 0.0, 0)
        fillRotatedRect(pixels, 600f, 300f, 61f, 61f, 15.0, 0)
        val scale = ScaleMarker.detect(RgbImage(width, height, pixels))
        assertNotNull(scale)
        assertEquals(2, scale!!.markerCount)
        assertTrue(scale.consistent)
    }

    @Test
    fun majorAxisLengthIgnoresRotation() {
        val mask = BooleanArray(width * height)
        fillRotatedRect(canvas(), 400f, 250f, 270f, 40f, 30.0, 0, mask)
        val length = EarMeasure.majorAxisLengthPx(mask, width, height)
        assertNotNull(length)
        assertEquals(270f, length!!, 4f)
    }

    @Test
    fun tinyMaskHasNoLength() {
        val mask = BooleanArray(width * height)
        mask[10] = true
        assertNull(EarMeasure.majorAxisLengthPx(mask, width, height))
    }

    @Test
    fun providerClassifiesLengthWithScale() {
        val scale = ScaleReference(pixelsPerCm = 12f, markerCount = 1, spread = 0f)
        val reading = MarkerSizeProvider.measure(InspectionMode.WithoutHusk, EarGeometry(270f, false), scale)
        assertTrue(reading is SizeReading.Calibrated)
        reading as SizeReading.Calibrated
        assertEquals(PnsSize.Large, reading.size)
        assertEquals(22.5f, reading.lengthCm, 0.01f)
        assertFalse(reading.borderline)
    }

    @Test
    fun providerFlagsBorderlineLength() {
        val scale = ScaleReference(10f, 1, 0f)
        val reading = MarkerSizeProvider.measure(InspectionMode.WithoutHusk, EarGeometry(205f, false), scale)
        reading as SizeReading.Calibrated
        assertEquals(PnsSize.Large, reading.size)
        assertTrue(reading.borderline)
    }

    @Test
    fun providerUsesApproximateWhenMarkersDisagree() {
        val scale = ScaleReference(12f, 2, 0.2f)
        val reading = MarkerSizeProvider.measure(InspectionMode.WithoutHusk, EarGeometry(270f, false), scale)
        assertTrue(reading is SizeReading.Approximate)
    }

    @Test
    fun providerHandlesMissingScaleEdgeAndHusk() {
        val scale = ScaleReference(12f, 1, 0f)
        assertEquals(SizeReading.Unavailable, MarkerSizeProvider.measure(InspectionMode.WithoutHusk, EarGeometry(270f, false), null))
        assertEquals(SizeReading.Unavailable, MarkerSizeProvider.measure(InspectionMode.WithoutHusk, null, scale))
        assertEquals(SizeReading.NotDetermined, MarkerSizeProvider.measure(InspectionMode.WithoutHusk, EarGeometry(270f, true), scale))
        assertEquals(SizeReading.NotDetermined, MarkerSizeProvider.measure(InspectionMode.HuskIntact, EarGeometry(270f, false), scale))
        assertEquals(SizeReading.Unavailable, MarkerSizeProvider.measure(InspectionMode.WithoutHusk, EarGeometry(60f, false), scale))
    }
}
