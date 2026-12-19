package com.maisagip.app

import android.app.Application
import android.content.pm.ApplicationInfo
import com.maisagip.app.data.HarvestDatabase
import com.maisagip.app.data.HarvestRepository
import com.maisagip.app.data.StagedMediaStore
import com.maisagip.app.inference.InspectionPipeline
import com.maisagip.app.inference.OnnxModels
import com.maisagip.app.perf.PerformanceRecorder
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class MaisagipApplication : Application() {
    lateinit var database: HarvestDatabase
        private set
    lateinit var harvestRepository: HarvestRepository
        private set
    lateinit var stagedMediaStore: StagedMediaStore
        private set
    lateinit var performance: PerformanceRecorder
        private set

    val onnxModels: OnnxModels by lazy(LazyThreadSafetyMode.SYNCHRONIZED) { OnnxModels.load(this) }
    private val pipelineHolder = lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        InspectionPipeline(this, onnxModels)
    }
    val inspectionPipeline: InspectionPipeline by pipelineHolder

    fun releaseInspectionModels() {
        if (pipelineHolder.isInitialized()) pipelineHolder.value.releaseModels()
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= TRIM_MEMORY_RUNNING_LOW) releaseInspectionModels()
    }

    private val _maintenanceError = MutableStateFlow<String?>(null)
    val maintenanceError = _maintenanceError.asStateFlow()

    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        performance = PerformanceRecorder(enabled = applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0)
        database = HarvestDatabase.get(this)
        harvestRepository = HarvestRepository(this, database)
        stagedMediaStore = StagedMediaStore(this)
        applicationScope.launch {
            try {
                harvestRepository.cleanupArchivedImages()
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                _maintenanceError.value = "Old inspection photos could not be cleaned up. Restart the app to try again."
            }
        }
    }
}
