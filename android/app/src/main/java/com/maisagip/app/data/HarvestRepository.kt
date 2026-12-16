package com.maisagip.app.data

import android.content.Context
import androidx.room.withTransaction
import com.maisagip.app.inference.EarFinding
import com.maisagip.app.inference.ImagePreprocessor
import android.graphics.Bitmap
import java.io.File
import java.util.UUID
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class HarvestRepository(context: Context, private val database: HarvestDatabase) {
    private val appContext = context.applicationContext
    private val mutationMutex = Mutex()
    private val dao = database.harvestDao()
    private val harvestRoot = File(appContext.filesDir, "harvests")
    val activeHarvest: Flow<HarvestEntity?> = dao.observeActiveHarvest()
    val archivedHarvests: Flow<List<HarvestEntity>> = dao.observeArchivedHarvests()

    fun results(harvestId: String): Flow<List<EarResultEntity>> = dao.observeEarResults(harvestId)

    suspend fun ensureActiveHarvest(): HarvestEntity = mutationMutex.withLock { ensureActiveHarvestLocked() }

    private suspend fun ensureActiveHarvestLocked(): HarvestEntity {
        dao.getActiveHarvest()?.let { return it }
        val harvest = HarvestEntity(UUID.randomUUID().toString(), System.currentTimeMillis())
        dao.insertHarvest(harvest)
        return harvest
    }

    suspend fun saveInspection(findings: List<EarFinding>, stagedFiles: List<File>): List<EarResultEntity> = mutationMutex.withLock {
        require(findings.isNotEmpty()) { "Inspection did not find a usable ear." }
        require(stagedFiles.isNotEmpty()) { "Select at least one photo." }
        val harvest = dao.getActiveHarvest() ?: ensureActiveHarvestLocked()
        val sourceDirectory = stagedFiles.first().parentFile ?: error("Photo storage is missing.")
        require(stagedFiles.all { it.parentFile == sourceDirectory }) { "Photos belong to different selections." }
        val inspectionId = UUID.fromString(sourceDirectory.name).toString()
        val directory = File(harvestRoot, "${harvest.id}/$inspectionId")
        val existing = dao.getEarResults(harvest.id).filter { File(it.imageDirectory).canonicalFile == directory.canonicalFile }
        if (existing.isNotEmpty()) return@withLock existing
        check(directory.mkdirs() || directory.isDirectory) { "Could not prepare harvest photo storage." }

        try {
            if (stagedFiles.size == 1 && findings.any { it.batchBox != null }) {
                val bitmap = ImagePreprocessor.decode(stagedFiles.single()).bitmap()
                try {
                    File(directory, "batch.jpg").outputStream().use { output ->
                        check(bitmap.compress(Bitmap.CompressFormat.JPEG, 85, output)) { "Could not save the batch preview." }
                    }
                } finally {
                    bitmap.recycle()
                }
            }
            findings.forEach { finding ->
                val preview = finding.previewJpeg ?: error("Inspection preview is missing.")
                File(directory, finding.previewFileName).writeBytes(preview)
            }
            val now = System.currentTimeMillis()
            val rows = findings.map { finding ->
                EarResultEntity(
                    id = UUID.randomUUID().toString(),
                    harvestId = harvest.id,
                    inspectedAtMillis = now,
                    grade = finding.gradeKey,
                    variety = finding.varietyClass,
                    needsReinspection = finding.needsReinspection,
                    detailJson = finding.toJson(),
                    imageDirectory = directory.absolutePath,
                )
            }
            database.withTransaction {
                val current = dao.getActiveHarvest()
                check(current?.id == harvest.id) { "The active harvest changed during inspection." }
                dao.insertEarResults(rows)
                val allResults = dao.getEarResults(harvest.id)
                dao.updateHarvest(current.copy(
                    earCount = allResults.size,
                    extraCount = allResults.count { it.grade == "ExtraClass" },
                    classICount = allResults.count { it.grade == "ClassI" },
                    classIICount = allResults.count { it.grade == "ClassII" },
                    rejectCount = allResults.count { it.grade == "Reject" },
                ))
            }
            rows
        } catch (error: Exception) {
            directory.deleteRecursively()
            throw error
        }
    }

    suspend fun rolloverAndStartNext(): HarvestEntity = mutationMutex.withLock {
        val old = dao.getActiveHarvest()
        if (old == null) return@withLock ensureActiveHarvestLocked()

        val next = HarvestEntity(UUID.randomUUID().toString(), System.currentTimeMillis())
        database.withTransaction {
            val current = dao.getActiveHarvest()
            check(current?.id == old.id) { "The active harvest changed before rollover." }
            val results = dao.getEarResults(old.id)
            val archived = current.copy(
                archivedAtMillis = System.currentTimeMillis(),
                earCount = results.size,
                extraCount = results.count { it.grade == "ExtraClass" },
                classICount = results.count { it.grade == "ClassI" },
                classIICount = results.count { it.grade == "ClassII" },
                rejectCount = results.count { it.grade == "Reject" },
            )
            dao.archiveHarvest(archived, next)
        }

        File(harvestRoot, old.id).deleteRecursively()
        cleanupArchivedImagesLocked()
        next
    }

    suspend fun cleanupArchivedImages() = mutationMutex.withLock { cleanupArchivedImagesLocked() }

    private suspend fun cleanupArchivedImagesLocked() {
        val referenced = dao.getReferencedImageDirectories().map { File(it).canonicalFile }.toSet()
        val archivedIds = dao.getArchivedHarvests().map { it.id }.toSet()
        harvestRoot.listFiles()?.forEach { harvestDirectory ->
            if (harvestDirectory.name in archivedIds) harvestDirectory.deleteRecursively()
            else harvestDirectory.listFiles()?.forEach { inspectionDirectory ->
                if (inspectionDirectory.canonicalFile !in referenced) inspectionDirectory.deleteRecursively()
            }
        }
    }

}
