package com.example.audio

import android.media.MediaPlayer
import android.media.PlaybackParams
import com.example.data.CallRecording
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File

data class PlaybackState(
    val activeRecordingId: Long? = null,
    val title: String = "",
    val isPlaying: Boolean = false,
    val currentPositionMs: Long = 0L,
    val durationMs: Long = 0L,
    val playbackSpeed: Float = 1.0f,
    val errorMessage: String? = null
)

class AudioPlaybackManager(private val scope: CoroutineScope) {

    private var mediaPlayer: MediaPlayer? = null
    private var progressJob: Job? = null

    private val _state = MutableStateFlow(PlaybackState())
    val state: StateFlow<PlaybackState> = _state.asStateFlow()

    fun togglePlay(recording: CallRecording, fallbackErrorMessage: String) {
        val current = _state.value
        if (current.activeRecordingId == recording.id && mediaPlayer != null) {
            if (current.isPlaying) {
                pause()
            } else {
                resume()
            }
            return
        }

        val file = File(recording.filePath)
        if (!file.exists()) {
            _state.update { it.copy(errorMessage = fallbackErrorMessage) }
            return
        }

        stop()

        try {
            val speed = _state.value.playbackSpeed
            val player = MediaPlayer().apply {
                setDataSource(file.absolutePath)
                prepare()
                playbackParams = PlaybackParams().setSpeed(speed)
                setOnCompletionListener {
                    progressJob?.cancel()
                    _state.update { state ->
                        state.copy(
                            isPlaying = false,
                            currentPositionMs = state.durationMs
                        )
                    }
                }
                start()
            }

            mediaPlayer = player
            val realDuration = player.duration.toLong().coerceAtLeast(recording.durationMs)
            _state.value = PlaybackState(
                activeRecordingId = recording.id,
                title = recording.title,
                isPlaying = true,
                currentPositionMs = 0L,
                durationMs = realDuration,
                playbackSpeed = speed,
                errorMessage = null
            )
            startProgressTicker()
        } catch (_: Exception) {
            stop()
            _state.update { it.copy(errorMessage = fallbackErrorMessage) }
        }
    }

    fun pause() {
        val player = mediaPlayer ?: return
        if (player.isPlaying) {
            runCatching { player.pause() }
        }
        progressJob?.cancel()
        _state.update { it.copy(isPlaying = false) }
    }

    fun resume() {
        val player = mediaPlayer ?: return
        runCatching {
            if (_state.value.currentPositionMs >= _state.value.durationMs) {
                player.seekTo(0)
            }
            player.start()
            _state.update { it.copy(isPlaying = true) }
            startProgressTicker()
        }
    }

    fun seekTo(positionMs: Long) {
        val player = mediaPlayer ?: return
        val clamped = positionMs.coerceIn(0L, _state.value.durationMs.coerceAtLeast(1L))
        runCatching {
            player.seekTo(clamped.toInt())
            _state.update { it.copy(currentPositionMs = clamped) }
        }
    }

    fun skipBy(deltaMs: Long) {
        seekTo(_state.value.currentPositionMs + deltaMs)
    }

    fun cycleSpeed() {
        val speeds = listOf(1.0f, 1.25f, 1.5f, 2.0f)
        val currentIdx = speeds.indexOfFirst { it == _state.value.playbackSpeed }
        val nextSpeed = speeds[(currentIdx + 1) % speeds.size]
        val player = mediaPlayer
        if (player != null) {
            runCatching {
                val wasPlaying = player.isPlaying
                player.playbackParams = PlaybackParams().setSpeed(nextSpeed)
                if (!wasPlaying && player.isPlaying) {
                    player.pause()
                }
            }
        }
        _state.update { it.copy(playbackSpeed = nextSpeed) }
    }

    fun stop() {
        progressJob?.cancel()
        mediaPlayer?.let { player ->
            runCatching {
                if (player.isPlaying) player.stop()
                player.reset()
                player.release()
            }
        }
        mediaPlayer = null
        _state.value = PlaybackState(playbackSpeed = _state.value.playbackSpeed)
    }

    fun clearError() {
        _state.update { it.copy(errorMessage = null) }
    }

    private fun startProgressTicker() {
        progressJob?.cancel()
        progressJob = scope.launch {
            while (isActive) {
                val player = mediaPlayer ?: break
                val playing = runCatching { player.isPlaying }.getOrDefault(false)
                if (!playing) break
                val pos = runCatching { player.currentPosition.toLong() }.getOrDefault(0L)
                _state.update { it.copy(currentPositionMs = pos) }
                delay(150L)
            }
        }
    }
}
