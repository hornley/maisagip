package com.maisagip.app

import android.app.Application
import android.graphics.BitmapFactory
import com.maisagip.app.inference.*
import com.maisagip.app.data.StagedMediaStore
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE, sdk = [28], application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class InspectionRegressionTest {
    @Test
    fun smallImageAnnotationProducesJpeg() {
        val image = RgbImage(32, 48, ByteArray(32 * 48 * 3))
        val jpeg = ImagePreprocessor.annotatedJpeg(image, listOf(Detection("decay", 0.9f, Box(2f, 3f, 20f, 30f))))
        val decoded = BitmapFactory.decodeByteArray(jpeg, 0, jpeg.size)
        assertNotNull(decoded)
        assertEquals(32, decoded.width)
        assertEquals(48, decoded.height)
    }

    @Test
    fun slenderClassifierCropHasBoundedOutput() {
        val input = ImagePreprocessor.classifierInput(RgbImage(1, 1920, ByteArray(1920 * 3)))
        assertEquals(3 * 448 * 448, input.size)
        assertTrue(input.all { it.isFinite() })
    }

    @Test
    fun cameraOutputDoesNotReuseDeletedNames() {
        val store = StagedMediaStore(RuntimeEnvironment.getApplication())
        store.clear()
        val first = store.createCameraOutput().apply { writeText("first") }
        val second = store.createCameraOutput().apply { writeText("second") }
        store.remove(first)
        val third = store.createCameraOutput()
        assertNotEquals(second, third)
        assertEquals("second", second.readText())
        store.clear()
    }

    @Test
    fun failedGalleryImportPreservesPreviousSelection() {
        val store = StagedMediaStore(RuntimeEnvironment.getApplication())
        store.clear()
        val original = store.createCameraOutput().apply { writeText("original") }
        assertThrows(Exception::class.java) {
            store.replaceFromUris(listOf(android.net.Uri.parse("content://missing-provider/photo")))
        }
        assertEquals(listOf(original), store.currentFiles())
        assertEquals("original", original.readText())
        store.clear()
    }

    @Test
    fun defectBoxCannotBecomeEarDenominator() {
        val image = RgbImage(100, 200, ByteArray(100 * 200 * 3))
        val traits = TraitEstimator.estimate(image, listOf(Detection("decay", 0.9f, Box(0f, 0f, 50f, 60f))))
        assertEquals(20000f, traits.earBox.area, 0f)
    }

    @Test
    fun severeDefectsExcludeHumanFoodChannels() {
        for (name in listOf("decay", "insect_damage")) {
            val defect = MergedDefect(name, 1, 0.01f, 0.9f, listOf(1), Box(0f, 0f, 10f, 10f))
            assertEquals(listOf("Poultry Feed"), RecommendationRules().build("ClassI", listOf(defect)).map { it.label })
        }
    }

    @Test
    fun canonicalDecayClassesSuppressOverlappingBoxes() {
        val values = floatArrayOf(50f, 50f, 40f, 40f, 0.9f, 0f, 50f, 50f, 40f, 40f, 0f, 0.8f).copyOf(48)
        val input = LetterboxedImage(FloatArray(0), 100, 100, 1f, 0, 0, 100)
        val results = YoloPostprocessor.detections(TensorOutput(longArrayOf(1, 8, 6), values), input, listOf("mold", "ear_decay"))
        assertEquals(1, results.size)
        assertEquals("decay", results.single().className)
    }
}
