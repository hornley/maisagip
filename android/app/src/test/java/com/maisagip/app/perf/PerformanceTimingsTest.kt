package com.maisagip.app.perf

import com.maisagip.app.inference.ModelTask
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PerformanceTimingsTest {
    private fun timings(total: Double, save: Double? = null) =
        InspectionTimings(total, total * 0.4, total * 0.1, total * 0.3, total * 0.2, save)

    @Test
    fun medianHandlesOddAndEvenCounts() {
        assertEquals(3.0, medianOf(listOf(5.0, 1.0, 3.0)), 0.0)
        assertEquals(2.5, medianOf(listOf(4.0, 1.0, 2.0, 3.0)), 0.0)
    }

    @Test
    fun percentileUsesNearestRank() {
        val values = (1..20).map { it.toDouble() }
        assertEquals(19.0, percentileOf(values, 95.0), 0.0)
        assertEquals(1.0, percentileOf(values, 0.0), 0.0)
        assertEquals(20.0, percentileOf(values, 100.0), 0.0)
        assertEquals(7.0, percentileOf(listOf(7.0), 95.0), 0.0)
    }

    @Test
    fun repeatStatsSummarizeTotals() {
        val stats = repeatStats(listOf(30.0, 10.0, 20.0, 40.0))
        assertEquals(4, stats.runs)
        assertEquals(25.0, stats.medianMs, 0.0)
        assertEquals(40.0, stats.p95Ms, 0.0)
        assertEquals(10.0, stats.minMs, 0.0)
        assertEquals(40.0, stats.maxMs, 0.0)
    }

    @Test
    fun stageTimerAccumulatesPerModel() {
        val timer = StageTimer()
        timer.add(ModelTask.SEGMENTER, 5_000_000L)
        timer.add(ModelTask.CLASSIFIER, 2_000_000L)
        timer.add(ModelTask.CLASSIFIER, 3_000_000L)
        timer.add(ModelTask.DETECTOR, 7_000_000L)
        assertEquals(5_000_000L, timer.segmenterNs)
        assertEquals(5_000_000L, timer.classifierNs)
        assertEquals(7_000_000L, timer.detectorNs)
    }

    @Test
    fun postprocessIsPipelineTimeOutsideModelRuns() {
        val timer = StageTimer()
        timer.add(ModelTask.SEGMENTER, 40_000_000L)
        timer.add(ModelTask.CLASSIFIER, 10_000_000L)
        timer.add(ModelTask.DETECTOR, 30_000_000L)
        val result = InspectionTimings.from(timer, pipelineNs = 100_000_000L, saveNs = 15_000_000L)
        assertEquals(40.0, result.segmenterMs, 1e-9)
        assertEquals(10.0, result.classifierMs, 1e-9)
        assertEquals(30.0, result.detectorMs, 1e-9)
        assertEquals(20.0, result.postprocessMs, 1e-9)
        assertEquals(15.0, result.saveMs!!, 1e-9)
        assertEquals(115.0, result.totalMs, 1e-9)
    }

    @Test
    fun unsavedRunHasNoSaveTimeAndTotalEqualsPipeline() {
        val result = InspectionTimings.from(StageTimer(), pipelineNs = 50_000_000L, saveNs = null)
        assertNull(result.saveMs)
        assertEquals(50.0, result.totalMs, 1e-9)
        assertEquals(50.0, result.postprocessMs, 1e-9)
    }

    @Test
    fun repeatedRunPreparesColdOnceThenSeparatesWarmRuns() {
        val events = mutableListOf<String>()
        var next = 0
        val totals = listOf(900.0, 100.0, 120.0, 110.0, 130.0)
        val result = runRepeated(
            runs = 5,
            prepareCold = { events += "cold" },
            measure = {
                events += "measure"
                timings(totals[next++])
            },
        )
        assertNotNull(result)
        assertEquals(listOf("cold", "measure", "measure", "measure", "measure", "measure"), events)
        assertEquals(900.0, result!!.cold.totalMs, 0.0)
        assertEquals(4, result.warm.size)
        assertEquals(4, result.stats.runs)
        assertEquals(115.0, result.stats.medianMs, 0.0)
        assertEquals(100.0, result.stats.minMs, 0.0)
        assertEquals(130.0, result.stats.maxMs, 0.0)
        assertEquals(115.0, result.warmMedian.totalMs, 0.0)
    }

    @Test
    fun repeatedRunNeverNeedsAPersistenceStep() {
        val result = runRepeated(runs = 3, prepareCold = {}, measure = { timings(10.0) })
        assertTrue(result!!.warm.all { it.saveMs == null })
        assertNull(result.warmMedian.saveMs)
    }

    @Test
    fun repeatedRunStopsWhenAskedAndReturnsPartialResult() {
        var measured = 0
        val result = runRepeated(
            runs = 10,
            prepareCold = {},
            measure = { measured++; timings(10.0 + measured) },
            shouldContinue = { measured < 4 },
        )
        assertEquals(4, measured)
        assertEquals(3, result!!.warm.size)
    }

    @Test
    fun repeatedRunStoppedTooEarlyReturnsNothing() {
        var measured = 0
        val result = runRepeated(
            runs = 10,
            prepareCold = {},
            measure = { measured++; timings(10.0) },
            shouldContinue = { measured < 1 },
        )
        assertNull(result)
    }

    @Test
    fun repeatedRunReportsProgress() {
        val progress = mutableListOf<Pair<Int, Int>>()
        runRepeated(runs = 3, prepareCold = {}, measure = { timings(10.0) }, onProgress = { done, total -> progress += done to total })
        assertEquals(listOf(1 to 3, 2 to 3, 3 to 3), progress)
    }

    @Test
    fun plainTextListsEveryMetric() {
        val snapshot = PerformanceSnapshot(
            cold = timings(1000.0, save = 12.5),
            warm = timings(200.0),
            repeat = RepeatStats(29, 201.0, 260.5, 190.0, 300.25),
        )
        val text = snapshot.toPlainText()
        listOf(
            "total_ms", "segmenter_ms", "classifier_ms", "detector_ms", "postprocess_ms", "save_ms",
            "median_ms", "p95_ms", "min_ms", "max_ms",
        ).forEach { assertTrue("missing $it", text.contains("$it:")) }
        assertTrue(text.contains("Cold inspection"))
        assertTrue(text.contains("Warm inspection"))
        assertTrue(text.contains("save_ms: 12.5"))
        assertTrue(text.contains("save_ms: n/a (not saved)"))
        assertTrue(text.contains("p95_ms: 260.5"))
        assertTrue(text.contains("over 29 runs"))
    }

    @Test
    fun plainTextForEmptySnapshotSaysNoData() {
        val text = PerformanceSnapshot().toPlainText()
        assertEquals(3, Regex("no data yet").findAll(text).count())
        assertFalse(text.contains("median_ms"))
    }

    @Test
    fun recorderKeepsColdAndWarmSeparate() {
        val recorder = PerformanceRecorder(enabled = true)
        recorder.recordInspection(timings(900.0), cold = true)
        recorder.recordInspection(timings(100.0), cold = false)
        val snapshot = recorder.snapshot.value
        assertEquals(900.0, snapshot.cold!!.totalMs, 0.0)
        assertEquals(100.0, snapshot.warm!!.totalMs, 0.0)
        assertNull(snapshot.repeat)
    }

    @Test
    fun recorderStoresRepeatedRunAndClears() {
        val recorder = PerformanceRecorder(enabled = true)
        val result = runRepeated(runs = 3, prepareCold = {}, measure = { timings(10.0) })!!
        recorder.recordRepeated(result)
        assertEquals(2, recorder.snapshot.value.repeat!!.runs)
        recorder.clear()
        assertEquals(PerformanceSnapshot(), recorder.snapshot.value)
    }

    @Test
    fun disabledRecorderIgnoresInspections() {
        val recorder = PerformanceRecorder(enabled = false)
        recorder.recordInspection(timings(100.0), cold = true)
        recorder.recordRepeated(runRepeated(runs = 2, prepareCold = {}, measure = { timings(10.0) })!!)
        assertEquals(PerformanceSnapshot(), recorder.snapshot.value)
    }

    @Test
    fun stageTimerAccumulatesExactlyAcrossThreads() {
        val timer = StageTimer()
        val threads = List(8) {
            Thread {
                repeat(10_000) {
                    timer.add(ModelTask.CLASSIFIER, 1L)
                    timer.add(ModelTask.DETECTOR, 2L)
                    timer.addEarBusy(3L)
                }
            }
        }
        threads.forEach { it.start() }
        threads.forEach { it.join() }
        assertEquals(80_000L, timer.classifierNs)
        assertEquals(160_000L, timer.detectorNs)
        assertEquals(240_000L, timer.earBusyNs)
    }

    @Test
    fun parallelModelTimeIsScaledToWallClockSoStagesAddUp() {
        val timer = StageTimer()
        timer.add(ModelTask.SEGMENTER, 100_000_000L)
        timer.add(ModelTask.CLASSIFIER, 300_000_000L)
        timer.add(ModelTask.DETECTOR, 300_000_000L)
        timer.addEarBusy(700_000_000L)
        timer.recordEarSection(wallNs = 350_000_000L, workers = 2)
        val result = InspectionTimings.from(timer, pipelineNs = 500_000_000L, saveNs = null)
        assertEquals(100.0, result.segmenterMs, 1e-9)
        assertEquals(150.0, result.classifierMs, 1e-9)
        assertEquals(150.0, result.detectorMs, 1e-9)
        assertEquals(100.0, result.postprocessMs, 1e-9)
        assertEquals(500.0, result.totalMs, 1e-9)
        assertEquals(2, result.workers)
    }

    @Test
    fun sequentialSectionKeepsRawModelTimes() {
        val timer = StageTimer()
        timer.add(ModelTask.CLASSIFIER, 300_000_000L)
        timer.add(ModelTask.DETECTOR, 300_000_000L)
        timer.addEarBusy(700_000_000L)
        timer.recordEarSection(wallNs = 720_000_000L, workers = 1)
        val result = InspectionTimings.from(timer, pipelineNs = 800_000_000L, saveNs = null)
        assertEquals(300.0, result.classifierMs, 1e-9)
        assertEquals(300.0, result.detectorMs, 1e-9)
        assertEquals(200.0, result.postprocessMs, 1e-9)
        assertEquals(1, result.workers)
    }

    @Test
    fun plainTextShowsWorkerCount() {
        val snapshot = PerformanceSnapshot(warm = InspectionTimings(100.0, 40.0, 10.0, 30.0, 20.0, null, workers = 3))
        assertTrue(snapshot.toPlainText().contains("workers: 3"))
    }
}
