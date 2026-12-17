package com.maisagip.app.perf

import com.maisagip.app.inference.ModelTask
import java.util.Locale
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.ceil

class StageTimer {
    private val segmenter = AtomicLong()
    private val classifier = AtomicLong()
    private val detector = AtomicLong()
    private val earBusy = AtomicLong()

    @Volatile
    var earWallNs: Long = 0L
        private set

    @Volatile
    var workers: Int = 1
        private set

    val segmenterNs: Long get() = segmenter.get()
    val classifierNs: Long get() = classifier.get()
    val detectorNs: Long get() = detector.get()
    val earBusyNs: Long get() = earBusy.get()

    val wallShare: Double
        get() {
            val busy = earBusyNs
            return if (workers > 1 && busy > 0L && earWallNs > 0L) (earWallNs.toDouble() / busy).coerceAtMost(1.0) else 1.0
        }

    fun add(task: ModelTask, nanos: Long) {
        when (task) {
            ModelTask.SEGMENTER -> segmenter.addAndGet(nanos)
            ModelTask.CLASSIFIER -> classifier.addAndGet(nanos)
            ModelTask.DETECTOR -> detector.addAndGet(nanos)
        }
    }

    fun addEarBusy(nanos: Long) {
        earBusy.addAndGet(nanos)
    }

    fun recordEarSection(wallNs: Long, workers: Int) {
        earWallNs = wallNs
        this.workers = workers
    }
}

data class InspectionTimings(
    val totalMs: Double,
    val segmenterMs: Double,
    val classifierMs: Double,
    val detectorMs: Double,
    val postprocessMs: Double,
    val saveMs: Double?,
    val workers: Int = 1,
) {
    companion object {
        fun from(stages: StageTimer, pipelineNs: Long, saveNs: Long?): InspectionTimings {
            val pipeline = nanosToMs(pipelineNs)
            val segmenter = nanosToMs(stages.segmenterNs)
            val share = stages.wallShare
            val classifier = nanosToMs(stages.classifierNs) * share
            val detector = nanosToMs(stages.detectorNs) * share
            val save = saveNs?.let { nanosToMs(it) }
            return InspectionTimings(
                totalMs = pipeline + (save ?: 0.0),
                segmenterMs = segmenter,
                classifierMs = classifier,
                detectorMs = detector,
                postprocessMs = (pipeline - segmenter - classifier - detector).coerceAtLeast(0.0),
                saveMs = save,
                workers = stages.workers,
            )
        }

        fun median(runs: List<InspectionTimings>): InspectionTimings {
            require(runs.isNotEmpty()) { "At least one run is required." }
            return InspectionTimings(
                totalMs = medianOf(runs.map { it.totalMs }),
                segmenterMs = medianOf(runs.map { it.segmenterMs }),
                classifierMs = medianOf(runs.map { it.classifierMs }),
                detectorMs = medianOf(runs.map { it.detectorMs }),
                postprocessMs = medianOf(runs.map { it.postprocessMs }),
                saveMs = runs.mapNotNull { it.saveMs }.takeIf { it.isNotEmpty() }?.let(::medianOf),
                workers = runs.maxOf { it.workers },
            )
        }

        private fun nanosToMs(nanos: Long): Double = nanos / 1_000_000.0
    }
}

data class RepeatStats(
    val runs: Int,
    val medianMs: Double,
    val p95Ms: Double,
    val minMs: Double,
    val maxMs: Double,
)

fun medianOf(values: List<Double>): Double {
    require(values.isNotEmpty()) { "At least one value is required." }
    val sorted = values.sorted()
    val middle = sorted.size / 2
    return if (sorted.size % 2 == 1) sorted[middle] else (sorted[middle - 1] + sorted[middle]) / 2.0
}

fun percentileOf(values: List<Double>, percentile: Double): Double {
    require(values.isNotEmpty()) { "At least one value is required." }
    require(percentile in 0.0..100.0) { "Percentile must be between 0 and 100." }
    val sorted = values.sorted()
    val rank = ceil(percentile / 100.0 * sorted.size).toInt().coerceIn(1, sorted.size)
    return sorted[rank - 1]
}

fun repeatStats(totalsMs: List<Double>): RepeatStats = RepeatStats(
    runs = totalsMs.size,
    medianMs = medianOf(totalsMs),
    p95Ms = percentileOf(totalsMs, 95.0),
    minMs = totalsMs.min(),
    maxMs = totalsMs.max(),
)

class RepeatedRunResult(val cold: InspectionTimings, val warm: List<InspectionTimings>) {
    val stats: RepeatStats = repeatStats(warm.map { it.totalMs })
    val warmMedian: InspectionTimings = InspectionTimings.median(warm)
}

fun runRepeated(
    runs: Int,
    prepareCold: () -> Unit,
    measure: () -> InspectionTimings,
    onProgress: (completed: Int, total: Int) -> Unit = { _, _ -> },
    shouldContinue: () -> Boolean = { true },
): RepeatedRunResult? {
    require(runs >= 2) { "A repeated run needs at least two runs." }
    prepareCold()
    val results = mutableListOf<InspectionTimings>()
    while (results.size < runs && shouldContinue()) {
        results += measure()
        onProgress(results.size, runs)
    }
    if (results.size < 2) return null
    return RepeatedRunResult(results.first(), results.drop(1))
}

data class PerformanceSnapshot(
    val cold: InspectionTimings? = null,
    val warm: InspectionTimings? = null,
    val repeat: RepeatStats? = null,
    val progress: String? = null,
    val error: String? = null,
)

private fun format(value: Double): String = String.format(Locale.ROOT, "%.1f", value)

private fun StringBuilder.appendTimings(title: String, timings: InspectionTimings?) {
    appendLine(title)
    if (timings == null) {
        appendLine("  no data yet")
        return
    }
    appendLine("  total_ms: ${format(timings.totalMs)}")
    appendLine("  workers: ${timings.workers}")
    appendLine("  segmenter_ms: ${format(timings.segmenterMs)}")
    appendLine("  classifier_ms: ${format(timings.classifierMs)}")
    appendLine("  detector_ms: ${format(timings.detectorMs)}")
    appendLine("  postprocess_ms: ${format(timings.postprocessMs)}")
    appendLine("  save_ms: ${timings.saveMs?.let(::format) ?: "n/a (not saved)"}")
}

fun PerformanceSnapshot.toPlainText(): String = buildString {
    appendTimings("Cold inspection", cold)
    appendLine()
    appendTimings("Warm inspection", warm)
    appendLine()
    appendLine(if (repeat == null) "Repeated run" else "Repeated run (warm total_ms over ${repeat.runs} runs)")
    if (repeat == null) {
        appendLine("  no data yet")
    } else {
        appendLine("  median_ms: ${format(repeat.medianMs)}")
        appendLine("  p95_ms: ${format(repeat.p95Ms)}")
        appendLine("  min_ms: ${format(repeat.minMs)}")
        append("  max_ms: ${format(repeat.maxMs)}")
    }
}.trimEnd()
