package com.maisagip.app.perf

import com.maisagip.app.MainViewModel
import com.maisagip.app.MaisagipApplication
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext

const val BENCHMARK_RUNS = 30

fun startRepeatedRun(viewModel: MainViewModel): Boolean {
    val app = viewModel.getApplication<MaisagipApplication>()
    val recorder = app.performance
    return viewModel.runExclusive {
        recorder.setError(null)
        try {
            val files = withContext(Dispatchers.IO) { app.stagedMediaStore.currentFiles() }
            require(files.isNotEmpty()) { "Choose a photo first." }
            val pipeline = app.inspectionPipeline
            val threshold = viewModel.confidenceThreshold.value
            val mode = viewModel.inspectionMode.value
            val workerLimit = if (recorder.parallelEars.value) null else 1
            recorder.setProgress("Run 0 of $BENCHMARK_RUNS")
            val result = withContext(Dispatchers.Default) {
                runRepeated(
                    runs = BENCHMARK_RUNS,
                    prepareCold = { pipeline.releaseModels() },
                    measure = {
                        val timer = StageTimer()
                        val startedAt = System.nanoTime()
                        pipeline.inspect(
                            files = files,
                            confidenceThreshold = threshold,
                            mode = mode,
                            stageTimer = timer,
                            workerLimit = workerLimit,
                            isCancelled = { !isActive },
                        )
                        InspectionTimings.from(timer, System.nanoTime() - startedAt, null)
                    },
                    onProgress = { completed, total -> recorder.setProgress("Run $completed of $total") },
                    shouldContinue = { isActive },
                )
            }
            if (result != null) recorder.recordRepeated(result)
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            recorder.setError(error.message ?: "The repeated run failed.")
        } finally {
            recorder.setProgress(null)
        }
    }
}
