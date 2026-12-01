package com.example.service

import com.example.data.CallDirection
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

enum class RecordingStatus {
    IDLE,
    RECORDING,
    PAUSED
}

data class LiveRecordingState(
    val status: RecordingStatus = RecordingStatus.IDLE,
    val elapsedMs: Long = 0L,
    val amplitudes: List<Float> = List(36) { 0.08f },
    val direction: CallDirection = CallDirection.MANUAL,
    val callerLabel: String = "",
    val incomingAlertActive: Boolean = false,
    val incomingCallerLabel: String = "",
    val lastSavedTimestamp: Long = 0L,
    val errorMessage: String? = null
) {
    val isActive: Boolean
        get() = status == RecordingStatus.RECORDING || status == RecordingStatus.PAUSED
}

object RecordingStateHolder {
    private const val MAX_WAVEFORM_BARS = 36

    private val _state = MutableStateFlow(LiveRecordingState())
    val state: StateFlow<LiveRecordingState> = _state.asStateFlow()

    fun onIncomingCallDetected(callerLabel: String) {
        _state.update {
            it.copy(
                incomingAlertActive = true,
                incomingCallerLabel = callerLabel,
                errorMessage = null
            )
        }
    }

    fun dismissIncomingAlert() {
        _state.update {
            it.copy(
                incomingAlertActive = false,
                incomingCallerLabel = ""
            )
        }
    }

    fun onRecordingStarted(direction: CallDirection, callerLabel: String) {
        _state.update {
            it.copy(
                status = RecordingStatus.RECORDING,
                elapsedMs = 0L,
                amplitudes = List(MAX_WAVEFORM_BARS) { 0.1f },
                direction = direction,
                callerLabel = callerLabel,
                incomingAlertActive = false,
                errorMessage = null
            )
        }
    }

    fun onAmplitudeSample(elapsedMs: Long, normalizedAmplitude: Float) {
        _state.update { current ->
            val updatedBars = (current.amplitudes.drop(1) + normalizedAmplitude.coerceIn(0.08f, 1f))
            current.copy(
                elapsedMs = elapsedMs,
                amplitudes = updatedBars
            )
        }
    }

    fun onRecordingPaused() {
        _state.update { it.copy(status = RecordingStatus.PAUSED) }
    }

    fun onRecordingResumed() {
        _state.update { it.copy(status = RecordingStatus.RECORDING) }
    }

    fun onRecordingSaved() {
        _state.update {
            it.copy(
                status = RecordingStatus.IDLE,
                elapsedMs = 0L,
                amplitudes = List(MAX_WAVEFORM_BARS) { 0.08f },
                callerLabel = "",
                incomingAlertActive = false,
                lastSavedTimestamp = System.currentTimeMillis(),
                errorMessage = null
            )
        }
    }

    fun onRecordingError(message: String) {
        _state.update {
            it.copy(
                status = RecordingStatus.IDLE,
                elapsedMs = 0L,
                amplitudes = List(MAX_WAVEFORM_BARS) { 0.08f },
                errorMessage = message
            )
        }
    }

    fun clearError() {
        _state.update { it.copy(errorMessage = null) }
    }
}
