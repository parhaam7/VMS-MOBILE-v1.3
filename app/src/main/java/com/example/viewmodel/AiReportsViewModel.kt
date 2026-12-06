package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AiEngineId
import com.example.data.AiReportEvent
import com.example.data.AiTelemetryRepository
import com.example.data.AiTimeWindow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class AiPivotMode { BY_ENGINE, BY_CAMERA }

sealed interface AiDetailSelection {
    data class ByEngine(val engineId: AiEngineId) : AiDetailSelection
    data class ByCamera(val cameraId: String) : AiDetailSelection
}

data class AiReportsUiState(
    val events: List<AiReportEvent> = emptyList(),
    val isLiveStreaming: Boolean = true,
    val timeWindow: AiTimeWindow = AiTimeWindow.TWENTY_FOUR_HOURS,
    val pivotMode: AiPivotMode = AiPivotMode.BY_ENGINE,
    val detailSelection: AiDetailSelection? = null,
    val alertsOnly: Boolean = false,
    val nowMs: Long = System.currentTimeMillis()
)

class AiReportsViewModel : ViewModel() {

    private val _state = MutableStateFlow(
        AiReportsUiState(
            events = AiTelemetryRepository.seedInitialEvents(System.currentTimeMillis())
        )
    )
    val state: StateFlow<AiReportsUiState> = _state.asStateFlow()

    private var liveSeq = 0

    init {
        // Real-time live event injection every 4.3s matching vms-mobile.html
        viewModelScope.launch {
            while (true) {
                delay(4_300L)
                val now = System.currentTimeMillis()
                if (_state.value.isLiveStreaming) {
                    val fresh = AiTelemetryRepository.createLiveEvent(++liveSeq, now)
                    _state.update { s ->
                        // Keep recent 600 events max and demote older live arrival flags
                        val updated = listOf(fresh) + s.events.take(599).mapIndexed { idx, ev ->
                            if (idx > 2 && ev.isLiveArrival) ev.copy(isLiveArrival = false) else ev
                        }
                        s.copy(events = updated, nowMs = now)
                    }
                } else {
                    _state.update { it.copy(nowMs = now) }
                }
            }
        }
    }

    fun toggleLiveStreaming() {
        _state.update { it.copy(isLiveStreaming = !it.isLiveStreaming) }
    }

    fun selectTimeWindow(window: AiTimeWindow) {
        _state.update { it.copy(timeWindow = window, nowMs = System.currentTimeMillis()) }
    }

    fun selectPivotMode(mode: AiPivotMode) {
        _state.update { it.copy(pivotMode = mode) }
    }

    fun openEngineDetail(engineId: AiEngineId) {
        _state.update { it.copy(detailSelection = AiDetailSelection.ByEngine(engineId), alertsOnly = false) }
    }

    fun openCameraDetail(cameraId: String) {
        _state.update { it.copy(detailSelection = AiDetailSelection.ByCamera(cameraId), alertsOnly = false) }
    }

    fun closeDetail() {
        _state.update { it.copy(detailSelection = null) }
    }

    fun setAlertsOnly(alertsOnly: Boolean) {
        _state.update { it.copy(alertsOnly = alertsOnly) }
    }

    fun filteredWindowEvents(state: AiReportsUiState): List<AiReportEvent> {
        val cutoff = state.nowMs - state.timeWindow.minutes * 60_000L
        return state.events.filter { it.timestampMs >= cutoff }
    }
}
