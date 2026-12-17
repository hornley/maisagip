package com.maisagip.app

import android.app.Application
import android.net.Uri
import androidx.core.content.edit
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.maisagip.app.data.EarResultEntity
import com.maisagip.app.data.HarvestEntity
import android.util.Log
import com.maisagip.app.inference.EarSlot
import com.maisagip.app.inference.InconsistentVarietyException
import com.maisagip.app.inference.InspectionMode
import com.maisagip.app.inference.ViewPredictionSummary
import java.io.File
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class ScanTimings(val firstOutlineMs: Long? = null, val allResultsMs: Long? = null)

sealed interface InspectionUiState {
    data object Idle : InspectionUiState
    data class Running(
        val photo: File?,
        val mode: InspectionMode,
        val slots: List<EarSlot> = emptyList(),
    ) : InspectionUiState
    data class Saved(val results: List<EarResultEntity>) : InspectionUiState
    data class NeedsReview(val predictions: List<ViewPredictionSummary>, val message: String) : InspectionUiState
    data class Failed(
        val message: String,
        val photo: File? = null,
        val mode: InspectionMode = InspectionMode.WithoutHusk,
        val slots: List<EarSlot> = emptyList(),
    ) : InspectionUiState
}

private val InspectionUiState.isInProgress: Boolean
    get() = this is InspectionUiState.Running

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as MaisagipApplication
    private val preferences = application.getSharedPreferences("inspection_settings", 0)

    val activeHarvest: StateFlow<HarvestEntity?> = app.harvestRepository.activeHarvest.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        null,
    )
    private val _hasContinuedAsGuest = MutableStateFlow(preferences.getBoolean(KEY_CONTINUED_AS_GUEST, false))
    val hasContinuedAsGuest: StateFlow<Boolean> = _hasContinuedAsGuest.asStateFlow()
    val archivedHarvests: StateFlow<List<HarvestEntity>> = app.harvestRepository.archivedHarvests.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        emptyList(),
    )

    @OptIn(ExperimentalCoroutinesApi::class)
    val activeResults: StateFlow<List<EarResultEntity>> = activeHarvest.flatMapLatest { harvest ->
        if (harvest == null) flowOf(emptyList()) else app.harvestRepository.results(harvest.id)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _stagedFiles = MutableStateFlow<List<File>>(emptyList())
    val stagedFiles: StateFlow<List<File>> = _stagedFiles.asStateFlow()

    private val _inspectionState = MutableStateFlow<InspectionUiState>(InspectionUiState.Idle)
    val inspectionState: StateFlow<InspectionUiState> = _inspectionState.asStateFlow()

    private val _inspectionMode = MutableStateFlow(InspectionMode.WithoutHusk)
    val inspectionMode: StateFlow<InspectionMode> = _inspectionMode.asStateFlow()

    private val _scanTimings = MutableStateFlow(ScanTimings())
    val scanTimings: StateFlow<ScanTimings> = _scanTimings.asStateFlow()

    private val _operationError = MutableStateFlow<String?>(null)
    val operationError: StateFlow<String?> = _operationError.asStateFlow()

    fun setInspectionMode(mode: InspectionMode) {
        if (_inspectionState.value.isInProgress) return
        _inspectionMode.value = mode
    }

    fun prepareScan() {
        if (_inspectionState.value.isInProgress || !_inspectionMode.value.isAvailable) return
        viewModelScope.launch(Dispatchers.Default) {
            try {
                app.inspectionPipeline.warmUp()
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                Log.w(TAG, "Model warm-up failed", error)
            }
        }
    }

    fun releaseModels() {
        if (_inspectionState.value.isInProgress) return
        viewModelScope.launch(Dispatchers.Default) { app.releaseInspectionModels() }
    }

    override fun onCleared() {
        app.releaseInspectionModels()
        super.onCleared()
    }

    private val _confidenceThreshold = MutableStateFlow(
        preferences.getFloat(KEY_CONFIDENCE, 0.50f).coerceIn(0.50f, 0.80f),
    )
    val confidenceThreshold: StateFlow<Float> = _confidenceThreshold.asStateFlow()

    fun setConfidenceThreshold(value: Float) {
        val safeValue = value.coerceIn(0.50f, 0.80f)
        _confidenceThreshold.value = safeValue
        preferences.edit { putFloat(KEY_CONFIDENCE, safeValue) }
    }

    fun continueAsGuest() {
        preferences.edit { putBoolean(KEY_CONTINUED_AS_GUEST, true) }
        _hasContinuedAsGuest.value = true
    }

    private val _mediaBusy = MutableStateFlow(false)
    val mediaBusy = _mediaBusy.asStateFlow()
    private var harvestBusy = false

    init {
        refreshStagedFiles()
        viewModelScope.launch {
            app.maintenanceError.collect { message ->
                if (message != null) _operationError.value = message
            }
        }
    }

    fun importPhotos(uris: List<Uri>) = mutateMedia {
        app.stagedMediaStore.replaceFromUris(uris)
    }

    fun removePhoto(file: File) = mutateMedia {
        app.stagedMediaStore.remove(file)
    }

    private fun mutateMedia(operation: () -> Unit) = viewModelScope.launch {
        if (_mediaBusy.value || _inspectionState.value.isInProgress) return@launch
        _mediaBusy.value = true
        try {
            _stagedFiles.value = withContext(Dispatchers.IO) {
                operation()
                app.stagedMediaStore.currentFiles()
            }
            _operationError.value = null
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            _operationError.value = error.message ?: "The photo selection could not be updated."
        } finally {
            _mediaBusy.value = false
        }
    }

    fun startHarvest() = viewModelScope.launch {
        if (harvestBusy) return@launch
        harvestBusy = true
        _operationError.value = null
        try {
            withContext(Dispatchers.IO) { app.harvestRepository.ensureActiveHarvest() }
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            _operationError.value = error.message ?: "Could not start a harvest."
        } finally {
            harvestBusy = false
        }
    }

    fun rolloverAndStartNext() = viewModelScope.launch {
        if (harvestBusy || _mediaBusy.value || _inspectionState.value.isInProgress) return@launch
        harvestBusy = true
        _operationError.value = null
        try {
            withContext(Dispatchers.IO) {
                app.harvestRepository.rolloverAndStartNext()
                app.stagedMediaStore.clear()
            }
            refreshStagedFiles()
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            _operationError.value = error.message ?: "Could not save the harvest summary."
        } finally {
            harvestBusy = false
        }
    }

    fun inspect() = viewModelScope.launch {
        if (harvestBusy || _mediaBusy.value || _inspectionState.value.isInProgress) return@launch
        val mode = _inspectionMode.value
        val photo = _stagedFiles.value.singleOrNull()
        val startedAt = System.nanoTime()
        fun elapsedMs() = (System.nanoTime() - startedAt) / 1_000_000L
        _scanTimings.value = ScanTimings()
        _inspectionState.value = InspectionUiState.Running(photo, mode)
        try {
            val files = withContext(Dispatchers.IO) { app.stagedMediaStore.currentFiles() }
            require(files.isNotEmpty()) { "Choose at least one photo." }
            val findings = withContext(Dispatchers.Default) {
                app.inspectionPipeline.inspect(
                    files = files,
                    confidenceThreshold = _confidenceThreshold.value,
                    mode = mode,
                    onEarsFound = { slots ->
                        val elapsed = elapsedMs()
                        Log.d(TAG, "first outlines after $elapsed ms for ${slots.size} ears")
                        _scanTimings.update { it.copy(firstOutlineMs = elapsed) }
                        _inspectionState.update { current ->
                            if (current is InspectionUiState.Running) current.copy(slots = slots) else current
                        }
                    },
                    onEarInspected = { _, _, finding ->
                        _inspectionState.update { current ->
                            if (current is InspectionUiState.Running) {
                                current.copy(slots = current.slots.map { slot ->
                                    if (slot.number == finding.batchNumber) slot.copy(finding = finding) else slot
                                })
                            } else current
                        }
                    },
                )
            }
            val analyzedIn = elapsedMs()
            Log.d(TAG, "all results after $analyzedIn ms")
            _scanTimings.update { it.copy(allResultsMs = analyzedIn) }
            val rows = withContext(Dispatchers.IO) {
                val saved = app.harvestRepository.saveInspection(findings, files)
                app.stagedMediaStore.clear()
                saved
            }
            refreshStagedFiles()
            _inspectionState.value = InspectionUiState.Saved(rows)
        } catch (error: InconsistentVarietyException) {
            _inspectionState.value = InspectionUiState.NeedsReview(error.predictions, error.message.orEmpty())
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            val running = _inspectionState.value as? InspectionUiState.Running
            _inspectionState.value = InspectionUiState.Failed(
                message = error.message ?: "Inspection could not be completed.",
                photo = photo,
                mode = mode,
                slots = running?.slots.orEmpty(),
            )
        }
    }

    fun refreshStagedFiles() {
        viewModelScope.launch {
            _stagedFiles.value = withContext(Dispatchers.IO) { app.stagedMediaStore.currentFiles() }
        }
    }

    fun clearInspectionState() {
        if (_inspectionState.value.isInProgress) return
        _inspectionState.value = InspectionUiState.Idle
    }

    fun dismissOperationError() {
        _operationError.value = null
    }

    companion object {
        private const val TAG = "MaisagipScan"
        private const val KEY_CONFIDENCE = "confidence_threshold"
        private const val KEY_CONTINUED_AS_GUEST = "continued_as_guest"
    }
}
