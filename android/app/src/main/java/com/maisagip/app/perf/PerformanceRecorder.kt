package com.maisagip.app.perf

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

class PerformanceRecorder(val enabled: Boolean) {
    private val state = MutableStateFlow(PerformanceSnapshot())
    val snapshot: StateFlow<PerformanceSnapshot> = state.asStateFlow()
    private val parallel = MutableStateFlow(true)
    val parallelEars: StateFlow<Boolean> = parallel.asStateFlow()

    fun setParallelEars(value: Boolean) {
        parallel.value = value
    }

    fun recordInspection(timings: InspectionTimings, cold: Boolean) {
        if (!enabled) return
        state.update { if (cold) it.copy(cold = timings) else it.copy(warm = timings) }
    }

    fun recordRepeated(result: RepeatedRunResult) {
        if (!enabled) return
        state.update { it.copy(cold = result.cold, warm = result.warmMedian, repeat = result.stats) }
    }

    fun setProgress(progress: String?) {
        state.update { it.copy(progress = progress) }
    }

    fun setError(error: String?) {
        state.update { it.copy(error = error) }
    }

    fun clear() {
        state.value = PerformanceSnapshot()
    }
}
