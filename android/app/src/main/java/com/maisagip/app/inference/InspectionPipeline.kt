package com.maisagip.app.inference

import android.app.ActivityManager
import android.content.Context
import android.util.Log
import com.maisagip.app.perf.StageTimer
import java.io.File
import kotlin.math.exp
import kotlin.math.round

data class ViewPredictionSummary(val number: Int, val variety: String, val confidence: Float)

class NoEarsFoundException : Exception("No corn ears were detected. Position the corn within the camera frame and try again.")

class InconsistentVarietyException(val predictions: List<ViewPredictionSummary>) :
    Exception("The selected views show different corn varieties. Review the photos and replace any incorrect view.")

private class LocatedEar(val confidence: Float, val crop: RgbImage, val bounds: Box, val lengthPx: Float?)

class InspectionPipeline(
    context: Context,
    private val models: OnnxModels,
    private val sizeProvider: EarSizeProvider = MarkerSizeProvider,
) {
    private val appContext = context.applicationContext
    private val grader = GradeRules(appContext)
    private val recommendations = RecommendationRules()

    @Volatile
    private var stageTimer: StageTimer? = null

    private val workerLock = Any()
    private val workerModels = mutableListOf<OnnxModels>()
    private val cores = Runtime.getRuntime().availableProcessors()

    val isWarm: Boolean
        get() = models.isWarm()

    private fun runModel(handle: OnnxModels, task: ModelTask, input: FloatArray, shape: LongArray): Map<String, TensorOutput> {
        val timer = stageTimer ?: return handle.run(task, input, shape)
        val startedAt = System.nanoTime()
        try {
            return handle.run(task, input, shape)
        } finally {
            timer.add(task, System.nanoTime() - startedAt)
        }
    }

    private fun availableMemoryBytes(): Long {
        val manager = appContext.getSystemService(ActivityManager::class.java) ?: return 0L
        val info = ActivityManager.MemoryInfo()
        manager.getMemoryInfo(info)
        return if (info.lowMemory) 0L else info.availMem
    }

    private fun earHandles(earCount: Int, workerLimit: Int?): List<OnnxModels> {
        val wanted = earWorkerCount(earCount, cores, availableMemoryBytes(), workerLimit)
        if (wanted == 1) return listOf(models)
        models.warm(ModelTask.CLASSIFIER)
        models.warm(ModelTask.DETECTOR)
        synchronized(workerLock) {
            while (workerModels.size < wanted - 1) {
                val worker = models.newWorker((cores / MAX_EAR_WORKERS).coerceIn(1, 2))
                try {
                    worker.warm(ModelTask.CLASSIFIER)
                    worker.warm(ModelTask.DETECTOR)
                } catch (error: Exception) {
                    Log.w("MaisagipScan", "Extra ear worker could not start", error)
                    worker.close()
                    break
                } catch (error: OutOfMemoryError) {
                    Log.w("MaisagipScan", "Extra ear worker ran out of memory", error)
                    worker.close()
                    break
                }
                workerModels += worker
            }
            return listOf(models) + workerModels.take(wanted - 1)
        }
    }

    fun warmUp() {
        ModelTask.entries.forEach { models.warm(it) }
    }

    fun releaseModels() {
        synchronized(workerLock) {
            workerModels.forEach { it.close() }
            workerModels.clear()
        }
        models.close()
    }

    fun inspect(
        files: List<File>,
        confidenceThreshold: Float,
        mode: InspectionMode = InspectionMode.WithoutHusk,
        onEarsFound: (List<EarSlot>) -> Unit = {},
        onEarInspected: (completed: Int, total: Int, finding: EarFinding) -> Unit = { _, _, _ -> },
        stageTimer: StageTimer? = null,
        workerLimit: Int? = null,
        isCancelled: () -> Boolean = { false },
    ): List<EarFinding> {
        require(files.isNotEmpty()) { "Select at least one photo." }
        require(confidenceThreshold in 0.50f..0.80f) { "Confidence must be between 0.50 and 0.80." }
        require(mode.isAvailable) { "This inspection mode is not available yet." }
        if (mode == InspectionMode.HuskIntact) {
            require(files.size == 1) { "Intact-husk screening uses one tray photo." }
        }
        this.stageTimer = stageTimer
        try {
            return if (files.size == 1) {
                inspectSegmentedPhoto(files.single(), confidenceThreshold, mode, onEarsFound, onEarInspected, workerLimit, isCancelled)
            } else {
                inspectViews(files, confidenceThreshold)
            }
        } finally {
            this.stageTimer = null
        }
    }

    private fun inspectSegmentedPhoto(
        file: File,
        confidenceThreshold: Float,
        mode: InspectionMode,
        onEarsFound: (List<EarSlot>) -> Unit,
        onEarInspected: (completed: Int, total: Int, finding: EarFinding) -> Unit,
        workerLimit: Int?,
        isCancelled: () -> Boolean,
    ): List<EarFinding> {
        val image = ImagePreprocessor.decode(file)
        val prepared = ImagePreprocessor.letterbox(image)
        val outputs = runModel(models, ModelTask.SEGMENTER, prepared.tensor, longArrayOf(1, 3, 640, 640)).values.toList()
        require(outputs.size >= 2) { "The ear segmentation model returned incomplete outputs." }
        val ears = YoloPostprocessor.segments(
            output = outputs[0],
            prototypeOutput = outputs[1],
            input = prepared,
            classNames = models.classNames(ModelTask.SEGMENTER),
        ).toList()

        val located = ears.mapNotNull { ear ->
            ImagePreprocessor.maskedCrop(image, ear.mask)?.let { (crop, bounds) ->
                val lengthPx = if (mode == InspectionMode.WithoutHusk) EarMeasure.majorAxisLengthPx(ear.mask, image.width, image.height) else null
                LocatedEar(ear.confidence, crop, bounds, lengthPx)
            }
        }
        if (located.isEmpty()) throw NoEarsFoundException()
        val ordered = ReadingOrder.sort(located) { it.bounds }
        onEarsFound(
            ordered.mapIndexed { index, ear ->
                EarSlot(
                    number = index + 1,
                    box = Box(ear.bounds.x0 / image.width, ear.bounds.y0 / image.height, ear.bounds.x1 / image.width, ear.bounds.y1 / image.height),
                )
            },
        )

        val scale = if (mode == InspectionMode.WithoutHusk) {
            val covered = BooleanArray(image.width * image.height)
            ears.forEach { segmented -> segmented.mask.forEachIndexed { index, included -> if (included) covered[index] = true } }
            ScaleMarker.detect(image, covered)
        } else null

        val handles = earHandles(ordered.size, workerLimit)
        val sectionStartedAt = System.nanoTime()
        try {
            return mapInParallel(
                items = ordered,
                handles = handles,
                isCancelled = isCancelled,
                onResult = onEarInspected,
            ) { handle, index, ear ->
                val startedAt = System.nanoTime()
                try {
                    val bounds = ear.bounds
                    val touchesEdge = bounds.x0 <= 0f || bounds.y0 <= 0f || bounds.x1 >= image.width || bounds.y1 >= image.height
                    val geometry = ear.lengthPx?.let { EarGeometry(it, touchesEdge) }
                    val size = sizeProvider.measure(mode, geometry, scale)
                    if (mode == InspectionMode.HuskIntact) {
                        notGradableFinding(ear, index + 1, image, mode, size)
                    } else {
                        gradedFinding(handle, ear, index + 1, image, confidenceThreshold, mode, size)
                    }
                } finally {
                    stageTimer?.addEarBusy(System.nanoTime() - startedAt)
                }
            }
        } finally {
            stageTimer?.recordEarSection(System.nanoTime() - sectionStartedAt, handles.size)
        }
    }

    private fun gradedFinding(
        handle: OnnxModels,
        ear: LocatedEar,
        number: Int,
        image: RgbImage,
        confidenceThreshold: Float,
        mode: InspectionMode,
        size: SizeReading,
    ): EarFinding {
        val bounds = ear.bounds
        val analyzed = analyzeView(handle, ear.crop, confidenceThreshold)
        val originalTraits = TraitEstimator.estimate(image, listOf(Detection("corn_ear", ear.confidence, bounds)))
        val view = analyzed.copy(traits = analyzed.traits.copy(earSize = originalTraits.earSize, earSizeFraction = originalTraits.earSizeFraction))
        val merged = ViewMerger.merge(listOf(view), confidenceThreshold)
        val finding = buildFinding(merged, confidenceThreshold, viewCount = 1)
        val edge = bounds.x0 <= 0f || bounds.y0 <= 0f || bounds.x1 >= image.width || bounds.y1 >= image.height
        val uncertain = ear.confidence < confidenceThreshold || edge || finding.needsReinspection
        val reasons = finding.reviewReasons + listOfNotNull(
            if (ear.confidence < confidenceThreshold) "Ear detection confidence is below the selected threshold." else null,
            if (edge) "The ear touches the image edge and may be partially visible." else null,
        )
        val result = if (uncertain) finding.copy(
            gradeKey = "Review", gradeLabel = "Unable to assess", needsReinspection = true,
            reviewReasons = reasons, gradeReasons = reasons.ifEmpty { listOf("The available image needs review.") }, recommendations = emptyList(),
            utilization = "undetermined", utilizationReason = "Retake the photo or inspect this ear manually.",
        ) else finding
        return result.copy(
            previewFileName = "ear-%03d.jpg".format(java.util.Locale.ROOT, number),
            previewJpeg = view.previewJpeg,
            batchNumber = number,
            batchBox = Box(bounds.x0 / image.width, bounds.y0 / image.height, bounds.x1 / image.width, bounds.y1 / image.height),
            detectionConfidence = ear.confidence,
            inspectionMode = mode,
            size = size,
        )
    }

    private fun notGradableFinding(
        ear: LocatedEar,
        number: Int,
        image: RgbImage,
        mode: InspectionMode,
        size: SizeReading,
    ): EarFinding {
        val bounds = ear.bounds
        val reason = "PNS 98:2022 cannot grade an ear whose kernels are hidden by the husk. Partially remove the husk and scan again."
        return EarFinding(
            gradeKey = "NotGradable",
            gradeLabel = "Not gradable",
            varietyClass = "unknown",
            varietyConfidence = 0f,
            defectCoverage = 0f,
            severePresent = false,
            earSize = "unknown",
            kernelCompleteness = 0f,
            defects = emptyList(),
            gradeReasons = listOf(reason),
            utilization = "undetermined",
            utilizationReason = "Partially remove the husk to grade this ear.",
            recommendations = emptyList(),
            needsReinspection = false,
            reviewReasons = emptyList(),
            viewCount = 1,
            previewFileName = "ear-%03d.jpg".format(java.util.Locale.ROOT, number),
            previewJpeg = ImagePreprocessor.annotatedJpeg(ear.crop, emptyList()),
            batchBox = Box(bounds.x0 / image.width, bounds.y0 / image.height, bounds.x1 / image.width, bounds.y1 / image.height),
            batchNumber = number,
            detectionConfidence = ear.confidence,
            inspectionMode = mode,
            size = size,
        )
    }

    private fun inspectViews(files: List<File>, confidenceThreshold: Float): List<EarFinding> {
        val views = files.map { file ->
            val image = ImagePreprocessor.decode(file)
            val prepared = ImagePreprocessor.letterbox(image)
            val outputs = runModel(models, ModelTask.SEGMENTER, prepared.tensor, longArrayOf(1, 3, 640, 640)).values.toList()
            require(outputs.size >= 2) { "The ear segmentation model returned incomplete outputs." }
            val ears = YoloPostprocessor.segments(outputs[0], outputs[1], prepared, models.classNames(ModelTask.SEGMENTER)).take(2).toList()
            if (ears.isEmpty()) throw NoEarsFoundException()
            require(ears.size == 1) { "Multiple ears were detected in a multi-view photo. Use one tray photo for a batch, or select views of one ear." }
            analyzeView(models, image, confidenceThreshold)
        }
        val confidentPredictions = views.mapIndexed { index, view ->
            ViewPredictionSummary(index + 1, view.variety.className, view.variety.confidence)
        }.filter { it.confidence >= confidenceThreshold }
        if (confidentPredictions.map { it.variety }.distinct().size > 1) {
            throw InconsistentVarietyException(confidentPredictions)
        }
        val merged = ViewMerger.merge(views, confidenceThreshold)
        val largestView = views.indices.maxBy { views[it].traits.earBox.area }
        val result = buildFinding(merged, confidenceThreshold, views.size)
        return listOf(result.copy(
            previewFileName = "ear-view.jpg",
            previewJpeg = views[largestView].previewJpeg,
        ))
    }

    private fun analyzeView(handle: OnnxModels, image: RgbImage, confidenceThreshold: Float): AnalyzedView {
        val classPrediction = classify(handle, image)
        val prepared = ImagePreprocessor.letterbox(image)
        val outputs = runModel(handle, ModelTask.DETECTOR, prepared.tensor, longArrayOf(1, 3, 640, 640))
        val detectorOutput = outputs.values.firstOrNull()
            ?: error("The defect detector returned no output.")
        var detections = YoloPostprocessor.detections(
            output = detectorOutput,
            input = prepared,
            classNames = handle.classNames(ModelTask.DETECTOR),
            confidenceThreshold = confidenceThreshold,
        )
        if (detections.none { it.className == "corn_ear" }) {
            detections = detections + listOf(Detection("corn_ear", 0.8f, Box(0f, 0f, image.width.toFloat(), image.height.toFloat())))
        }
        return AnalyzedView(
            classPrediction,
            detections,
            TraitEstimator.estimate(image, detections),
            ImagePreprocessor.annotatedJpeg(image, detections),
        )
    }

    private fun classify(handle: OnnxModels, image: RgbImage): VarietyPrediction {
        val input = ImagePreprocessor.classifierInput(image)
        val output = runModel(handle, ModelTask.CLASSIFIER, input, longArrayOf(1, 3, 448, 448)).values.firstOrNull()
            ?: error("The variety classifier returned no output.")
        require(output.values.size == 2) { "The variety classifier must return two logits." }
        require(output.values.all { it.isFinite() }) { "The classifier returned invalid scores." }
        val maxLogit = output.values.maxOrNull() ?: error("The variety classifier returned no logits.")
        val probabilities = output.values.map { exp(it - maxLogit) }
        val total = probabilities.sum()
        val classNames = handle.classNames(ModelTask.CLASSIFIER)
        require(classNames.size == 2) { "The classifier class metadata is invalid." }
        val index = probabilities.indices.maxBy { probabilities[it] }
        val confidence = round((probabilities[index] / total) * 10_000f) / 10_000f
        return VarietyPrediction(classNames[index], confidence)
    }

    private fun buildFinding(merged: MergedInspection, threshold: Float, viewCount: Int): EarFinding {
        val grade = grader.evaluate(merged.defectCoverage, merged.severePresent)
        val confidenceReasons = buildList {
            if (merged.variety.confidence < threshold) add("Variety result needs review.")
            if (merged.defects.any { it.confidence < 0.35f }) add("One or more defect results need review.")
            if (merged.disagreement.present) add("The views disagree on variety.")
        }
        return EarFinding(
            gradeKey = grade.key,
            gradeLabel = grade.label,
            varietyClass = merged.variety.className,
            varietyConfidence = merged.variety.confidence,
            defectCoverage = merged.defectCoverage,
            severePresent = merged.severePresent,
            earSize = merged.earSize,
            kernelCompleteness = merged.kernelCompleteness,
            defects = merged.defects,
            gradeReasons = grade.reasons,
            utilization = grade.utilization,
            utilizationReason = grade.utilizationReason,
            recommendations = recommendations.build(grade.key, merged.defects),
            needsReinspection = confidenceReasons.isNotEmpty(),
            reviewReasons = confidenceReasons,
            viewCount = viewCount,
            previewFileName = "preview.jpg",
        )
    }
}
