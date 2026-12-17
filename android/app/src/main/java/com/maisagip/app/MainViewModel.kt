package com.maisagip.app

import android.app.Application
import android.net.Uri
import androidx.core.content.edit
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.maisagip.app.data.EarResultEntity
import com.maisagip.app.data.HarvestEntity
import com.maisagip.app.inference.InconsistentVarietyException
import com.maisagip.app.inference.ViewPredictionSummary
import java.io.File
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

sealed interface InspectionUiState {
    data object Idle : InspectionUiState
    data object Running : InspectionUiState
    data class Processing(val completed: Int, val total: Int, val findings: List<com.maisagip.app.inference.EarFinding>) : InspectionUiState
    data class Saved(val results: List<EarResultEntity>) : InspectionUiState
    data class NeedsReview(val predictions: List<ViewPredictionSummary>, val message: String) : InspectionUiState
    data class Failed(val message: String) : InspectionUiState
}

private val InspectionUiState.isInProgress: Boolean
    get() = this == InspectionUiState.Running || this is InspectionUiState.Processing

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

    private val _operationError = MutableStateFlow<String?>(null)
    val operationError: StateFlow<String?> = _operationError.asStateFlow()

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
        _inspectionState.value = InspectionUiState.Running
        try {
            val files = withContext(Dispatchers.IO) { app.stagedMediaStore.currentFiles() }
            require(files.isNotEmpty()) { "Choose at least one photo." }
            val findings = withContext(Dispatchers.Default) {
                app.inspectionPipeline.inspect(files, _confidenceThreshold.value) { completed, total, finding ->
                    val previous = (_inspectionState.value as? InspectionUiState.Processing)?.findings.orEmpty()
                    _inspectionState.value = InspectionUiState.Processing(completed, total, previous + finding)
                }
            }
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
            _inspectionState.value = InspectionUiState.Failed(error.message ?: "Inspection could not be completed.")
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
        private const val KEY_CONFIDENCE = "confidence_threshold"
        private const val KEY_CONTINUED_AS_GUEST = "continued_as_guest"
    }
}
