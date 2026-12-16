package com.maisagip.app

import android.app.Application
import android.graphics.Bitmap
import androidx.core.graphics.createBitmap
import com.maisagip.app.inference.Box
import androidx.room.Room
import com.maisagip.app.data.HarvestDatabase
import com.maisagip.app.data.HarvestRepository
import com.maisagip.app.inference.EarFinding
import java.io.File
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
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
class HarvestRepositoryTest {
    @Test
    fun concurrentStartsShareOneHarvest() = runBlocking {
        val context = RuntimeEnvironment.getApplication()
        val database = Room.inMemoryDatabaseBuilder(context, HarvestDatabase::class.java).build()
        try {
            val repository = HarvestRepository(context, database)
            val starts = (1..12).map { async(Dispatchers.IO) { repository.ensureActiveHarvest().id } }.awaitAll()
            assertEquals(1, starts.distinct().size)
        } finally {
            database.close()
        }
    }

    @Test
    fun retryAfterSaveDoesNotDuplicateResults() = runBlocking {
        val context = RuntimeEnvironment.getApplication()
        val database = Room.inMemoryDatabaseBuilder(context, HarvestDatabase::class.java).build()
        val sourceDirectory = File(context.filesDir, "staging/${UUID.randomUUID()}").apply { mkdirs() }
        val source = File(sourceDirectory, "photo.jpg").apply {
            outputStream().use { createBitmap(32, 32).compress(Bitmap.CompressFormat.JPEG, 90, it) }
        }
        try {
            val repository = HarvestRepository(context, database)
            val finding = EarFinding(
                gradeKey = "ExtraClass", gradeLabel = "Extra class", varietyClass = "white_corn",
                varietyConfidence = 0.9f, defectCoverage = 0f, severePresent = false,
                earSize = "medium", kernelCompleteness = 1f, defects = emptyList(), gradeReasons = emptyList(),
                utilization = "human_consumption", utilizationReason = "No visible defects",
                recommendations = emptyList(), needsReinspection = false, reviewReasons = emptyList(),
                viewCount = 1, previewFileName = "preview.jpg", previewJpeg = byteArrayOf(1, 2, 3),
                batchBox = Box(0.1f, 0.2f, 0.8f, 0.9f), batchNumber = 1, detectionConfidence = 0.85f,
            )
            val first = repository.saveInspection(listOf(finding), listOf(source))
            repository.cleanupArchivedImages()
            val second = repository.saveInspection(listOf(finding), listOf(source))
            assertEquals(first.map { it.id }, second.map { it.id })
            assertEquals(1, database.harvestDao().getEarResults(first.single().harvestId).size)
            assertTrue(File(first.single().imageDirectory, "preview.jpg").exists())
            assertTrue(File(first.single().imageDirectory, "batch.jpg").exists())
            val restored = EarFinding.fromJson(first.single().detailJson)
            assertEquals(1, restored.batchNumber)
            assertEquals(finding.batchBox, restored.batchBox)
            assertEquals(0.85f, restored.detectionConfidence!!, 0.0001f)
            assertFalse(File(first.single().imageDirectory, source.name).exists())
        } finally {
            sourceDirectory.deleteRecursively()
            database.close()
        }
    }
}
