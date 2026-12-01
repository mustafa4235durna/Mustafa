package com.example.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.ai.AiAnalysisUiState
import com.example.ai.CallAiAnalyzer
import com.example.audio.AudioPlaybackManager
import com.example.audio.PlaybackState
import com.example.data.AudioQualityOption
import com.example.data.AudioSourceOption
import com.example.data.CallDirection
import com.example.data.CallRecording
import com.example.data.RecorderPreferences
import com.example.data.RecorderSettings
import com.example.data.RecordingRepository
import com.example.firebase.CloudRecording
import com.example.firebase.FirestoreRecordingRepository
import com.example.firebase.cloudDocIdFor
import com.example.service.CallRecordingService
import com.example.service.LiveRecordingState
import com.example.service.RecordingStateHolder
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File

enum class RecordingFilter {
    ALL,
    INCOMING,
    OUTGOING,
    MANUAL,
    FAVORITES
}

data class PermissionStatus(
    val hasRecordAudio: Boolean = false,
    val hasReadPhoneState: Boolean = false,
    val hasPostNotifications: Boolean = true
) {
    val allCoreGranted: Boolean
        get() = hasRecordAudio && hasReadPhoneState

    val allGranted: Boolean
        get() = hasRecordAudio && hasReadPhoneState && hasPostNotifications
}

sealed interface CloudSyncStatus {
    data object Syncing : CloudSyncStatus
    data class Synced(val cloudCount: Int) : CloudSyncStatus
    data class Error(val message: String) : CloudSyncStatus
}

private sealed interface CloudStreamState {
    data object Loading : CloudStreamState
    data class Success(val items: List<CloudRecording>) : CloudStreamState
    data class Error(val message: String) : CloudStreamState
}

class MumuViewModel(
    private val appContext: Context,
    private val localRepository: RecordingRepository,
    private val preferences: RecorderPreferences,
    private val cloudRepository: FirestoreRecordingRepository,
    private val currentUserId: String
) : ViewModel() {

    private val playbackManager = AudioPlaybackManager(viewModelScope)
    private val aiAnalyzer = CallAiAnalyzer()

    val liveRecordingState: StateFlow<LiveRecordingState> = RecordingStateHolder.state
    val playbackState: StateFlow<PlaybackState> = playbackManager.state

    private val _aiAnalysisState = MutableStateFlow<AiAnalysisUiState>(AiAnalysisUiState.Idle)
    val aiAnalysisState: StateFlow<AiAnalysisUiState> = _aiAnalysisState.asStateFlow()

    private val _cloudMessage = MutableStateFlow<String?>(null)
    val cloudMessage: StateFlow<String?> = _cloudMessage.asStateFlow()

    val settings: StateFlow<RecorderSettings> = preferences.settingsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = RecorderSettings()
    )

    private val localRecordings: StateFlow<List<CallRecording>> = localRepository.allRecordings.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = emptyList()
    )

    private val cloudStreamState: StateFlow<CloudStreamState> = cloudRepository
        .observeRecordings(currentUserId)
        .map<List<CloudRecording>, CloudStreamState> { CloudStreamState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing cloud recordings", rootError)
            emit(
                CloudStreamState.Error(
                    rootError.localizedMessage ?: appContext.getString(R.string.cloud_sync_error_generic)
                )
            )
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = CloudStreamState.Loading
        )

    val cloudSyncStatus: StateFlow<CloudSyncStatus> = cloudStreamState
        .map { state ->
            when (state) {
                is CloudStreamState.Loading -> CloudSyncStatus.Syncing
                is CloudStreamState.Success -> CloudSyncStatus.Synced(state.items.size)
                is CloudStreamState.Error -> CloudSyncStatus.Error(state.message)
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = CloudSyncStatus.Syncing
        )

    val allRecordings: StateFlow<List<CallRecording>> = combine(
        localRecordings,
        cloudStreamState
    ) { localList, cloudState ->
        val cloudList = (cloudState as? CloudStreamState.Success)?.items.orEmpty()
        if (cloudList.isEmpty()) {
            localList
        } else {
            val localByDocId = localList.associateBy { cloudDocIdFor(it.createdAt) }
            val merged = LinkedHashMap<String, CallRecording>()

            cloudList.forEach { cloud ->
                val key = cloud.id.ifBlank { cloudDocIdFor(cloud.recordedAtMs) }
                val localMatch = localByDocId[key]
                merged[key] = cloud.toDisplayCallRecording(localMatch)
            }
            localList.forEach { local ->
                val key = cloudDocIdFor(local.createdAt)
                if (!merged.containsKey(key)) {
                    merged[key] = local
                }
            }
            merged.values.sortedByDescending { it.createdAt }
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = emptyList()
    )

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedFilter = MutableStateFlow(RecordingFilter.ALL)
    val selectedFilter: StateFlow<RecordingFilter> = _selectedFilter.asStateFlow()

    private val _permissionStatus = MutableStateFlow(readPermissions())
    val permissionStatus: StateFlow<PermissionStatus> = _permissionStatus.asStateFlow()

    val filteredRecordings: StateFlow<List<CallRecording>> = combine(
        allRecordings,
        searchQuery,
        selectedFilter
    ) { list, query, filter ->
        val normalizedQuery = query.trim().lowercase()
        list.filter { rec ->
            val matchesFilter = when (filter) {
                RecordingFilter.ALL -> true
                RecordingFilter.INCOMING -> rec.callDirection == CallDirection.INCOMING
                RecordingFilter.OUTGOING -> rec.callDirection == CallDirection.OUTGOING
                RecordingFilter.MANUAL -> rec.callDirection == CallDirection.MANUAL
                RecordingFilter.FAVORITES -> rec.isFavorite
            }
            val matchesQuery = normalizedQuery.isEmpty() ||
                rec.title.lowercase().contains(normalizedQuery) ||
                (rec.phoneNumber?.lowercase()?.contains(normalizedQuery) == true) ||
                rec.notes.lowercase().contains(normalizedQuery)
            matchesFilter && matchesQuery
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = emptyList()
    )

    private val uploadedDocIds = mutableSetOf<String>()

    init {
        CallRecordingService.ensureNotificationChannels(appContext)
        observeLocalUploads()
    }

    private fun observeLocalUploads() {
        viewModelScope.launch {
            combine(localRecordings, cloudStreamState) { localList, cloudState ->
                Pair(localList, cloudState)
            }.collect { (localList, cloudState) ->
                if (cloudState !is CloudStreamState.Success) return@collect
                val existingCloudIds = cloudState.items.mapTo(hashSetOf()) {
                    it.id.ifBlank { cloudDocIdFor(it.recordedAtMs) }
                }
                val pending = localList.filter { rec ->
                    val docId = cloudDocIdFor(rec.createdAt)
                    docId !in existingCloudIds && docId !in uploadedDocIds
                }
                pending.forEach { rec ->
                    val docId = cloudDocIdFor(rec.createdAt)
                    uploadedDocIds.add(docId)
                    val result = cloudRepository.upsertLocalRecording(currentUserId, rec)
                    if (result.isFailure) {
                        uploadedDocIds.remove(docId)
                    }
                }
            }
        }
    }

    fun syncNow() {
        viewModelScope.launch {
            val locals = localRecordings.value
            var failures = 0
            locals.forEach { rec ->
                val result = cloudRepository.upsertLocalRecording(currentUserId, rec)
                if (result.isFailure) {
                    failures++
                }
            }
            _cloudMessage.value = if (failures == 0) {
                appContext.getString(R.string.cloud_sync_manual_success)
            } else {
                appContext.getString(R.string.cloud_sync_error_generic)
            }
        }
    }

    fun clearCloudMessage() {
        _cloudMessage.value = null
    }

    fun refreshPermissions() {
        _permissionStatus.value = readPermissions()
    }

    fun requiredRuntimePermissions(): Array<String> {
        return buildList {
            add(Manifest.permission.RECORD_AUDIO)
            add(Manifest.permission.READ_PHONE_STATE)
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
                @Suppress("DEPRECATION")
                add(Manifest.permission.PROCESS_OUTGOING_CALLS)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }.toTypedArray()
    }

    private fun readPermissions(): PermissionStatus {
        val mic = ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        val phone = ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.READ_PHONE_STATE
        ) == PackageManager.PERMISSION_GRANTED
        val notif = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                appContext,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
        return PermissionStatus(
            hasRecordAudio = mic,
            hasReadPhoneState = phone,
            hasPostNotifications = notif
        )
    }

    fun startRecording(
        direction: CallDirection = CallDirection.MANUAL,
        callerLabel: String = ""
    ) {
        playbackManager.stop()
        CallRecordingService.startRecording(
            context = appContext,
            direction = direction,
            callerLabel = callerLabel,
            delaySeconds = 0
        )
    }

    fun pauseRecording() {
        CallRecordingService.pauseRecording(appContext)
    }

    fun resumeRecording() {
        CallRecordingService.resumeRecording(appContext)
    }

    fun stopRecording() {
        CallRecordingService.stopRecording(appContext)
    }

    fun dismissIncomingAlert() {
        RecordingStateHolder.dismissIncomingAlert()
        CallRecordingService.cancelIncomingCallNotification(appContext)
    }

    fun clearRecordingError() {
        RecordingStateHolder.clearError()
    }

    // Playback controls
    fun togglePlay(recording: CallRecording) {
        if (liveRecordingState.value.isActive) return
        val audioFile = recording.filePath.takeIf { it.isNotBlank() }?.let(::File)
        if (audioFile == null || !audioFile.exists()) {
            _cloudMessage.value = appContext.getString(R.string.cloud_audio_not_on_device)
            return
        }
        playbackManager.togglePlay(
            recording = recording,
            fallbackErrorMessage = appContext.getString(R.string.error_playback_failed)
        )
    }

    fun seekPlayback(positionMs: Long) = playbackManager.seekTo(positionMs)

    fun skipPlayback(deltaMs: Long) = playbackManager.skipBy(deltaMs)

    fun cyclePlaybackSpeed() = playbackManager.cycleSpeed()

    fun stopPlayback() = playbackManager.stop()

    fun clearPlaybackError() = playbackManager.clearError()

    // Search & filter
    fun onSearchQueryChange(query: String) {
        _searchQuery.value = query
    }

    fun onFilterChange(filter: RecordingFilter) {
        _selectedFilter.value = filter
    }

    // Recording library mutations (Local Room + Cloud Firestore)
    fun toggleFavorite(recording: CallRecording) {
        val newFavorite = !recording.isFavorite
        viewModelScope.launch {
            if (recording.id > 0L) {
                localRepository.toggleFavorite(recording.id, recording.isFavorite)
            }
            cloudRepository.updateFavorite(currentUserId, recording, newFavorite)
                .onFailure {
                    _cloudMessage.value = appContext.getString(R.string.cloud_sync_error_generic)
                }
        }
    }

    fun updateRecordingMetadata(recordingId: Long, title: String, notes: String) {
        val safeTitle = title.trim().ifBlank { return }
        val target = allRecordings.value.firstOrNull { it.id == recordingId }
        viewModelScope.launch {
            if (recordingId > 0L) {
                localRepository.updateMetadata(recordingId, safeTitle, notes)
            }
            if (target != null) {
                cloudRepository.updateMetadata(currentUserId, target, safeTitle, notes)
                    .onFailure {
                        _cloudMessage.value = appContext.getString(R.string.cloud_sync_error_generic)
                    }
            }
        }
    }

    fun deleteRecording(recording: CallRecording) {
        if (playbackState.value.activeRecordingId == recording.id) {
            playbackManager.stop()
        }
        viewModelScope.launch {
            if (recording.id > 0L) {
                localRepository.deleteRecording(recording)
            }
            uploadedDocIds.remove(cloudDocIdFor(recording.createdAt))
            cloudRepository.deleteRecording(currentUserId, recording.createdAt)
                .onFailure {
                    _cloudMessage.value = appContext.getString(R.string.cloud_sync_error_generic)
                }
        }
    }

    fun createShareIntent(recording: CallRecording): Intent? {
        val file = recording.filePath.takeIf { it.isNotBlank() }?.let(::File)
        if (file == null || !file.exists()) {
            _cloudMessage.value = appContext.getString(R.string.cloud_audio_not_on_device)
            return null
        }
        val uri = FileProvider.getUriForFile(
            appContext,
            "${appContext.packageName}.fileprovider",
            file
        )
        return Intent(Intent.ACTION_SEND).apply {
            type = "audio/mp4"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, recording.title)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    // Settings mutations
    fun setAutoOpenOnCall(enabled: Boolean) {
        viewModelScope.launch { preferences.setAutoOpenOnCall(enabled) }
    }

    fun setAutoRecordIncoming(enabled: Boolean) {
        viewModelScope.launch { preferences.setAutoRecordIncoming(enabled) }
    }

    fun setAutoRecordOutgoing(enabled: Boolean) {
        viewModelScope.launch { preferences.setAutoRecordOutgoing(enabled) }
    }

    fun setStartDelaySeconds(seconds: Int) {
        viewModelScope.launch { preferences.setStartDelaySeconds(seconds) }
    }

    fun setAudioSource(source: AudioSourceOption) {
        viewModelScope.launch { preferences.setAudioSource(source) }
    }

    fun setAudioQuality(quality: AudioQualityOption) {
        viewModelScope.launch { preferences.setAudioQuality(quality) }
    }

    fun setAutoDeleteDays(days: Int) {
        viewModelScope.launch {
            preferences.setAutoDeleteDays(days)
            if (days > 0) {
                localRepository.cleanupOldRecordings(days)
            }
        }
    }

    // AI Call Summary & Analysis
    fun analyzeRecordingWithAi(recording: CallRecording) {
        val file = recording.filePath.takeIf { it.isNotBlank() }?.let(::File)
        if (file == null || !file.exists()) {
            _cloudMessage.value = appContext.getString(R.string.cloud_audio_not_on_device)
            return
        }
        viewModelScope.launch {
            _aiAnalysisState.value = AiAnalysisUiState.Loading(recording)
            try {
                val result = aiAnalyzer.analyzeRecording(recording)
                _aiAnalysisState.value = AiAnalysisUiState.Success(
                    recording = recording,
                    result = result
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _aiAnalysisState.value = AiAnalysisUiState.Error(
                    recording = recording,
                    message = e.localizedMessage ?: "Ses analizi tamamlanamadı."
                )
            }
        }
    }

    fun saveAiAnalysisToNotes() {
        val current = _aiAnalysisState.value as? AiAnalysisUiState.Success ?: return
        val combinedNotes = buildString {
            if (current.result.summary.isNotBlank()) {
                append(current.result.summary.trim())
            }
            if (current.result.actionItems.isNotEmpty()) {
                if (isNotEmpty()) append("\n\n")
                append("Yapılacaklar:\n")
                current.result.actionItems.forEach { item ->
                    append("• ").append(item).append('\n')
                }
            }
        }.trim()

        viewModelScope.launch {
            if (current.recording.id > 0L) {
                localRepository.updateMetadata(
                    id = current.recording.id,
                    title = current.result.suggestedTitle,
                    notes = combinedNotes
                )
            }
            cloudRepository.updateMetadata(
                userId = currentUserId,
                recording = current.recording,
                title = current.result.suggestedTitle,
                notes = combinedNotes
            ).onFailure {
                _cloudMessage.value = appContext.getString(R.string.cloud_sync_error_generic)
            }
            _aiAnalysisState.value = AiAnalysisUiState.Idle
        }
    }

    fun dismissAiAnalysis() {
        _aiAnalysisState.value = AiAnalysisUiState.Idle
    }

    override fun onCleared() {
        playbackManager.stop()
        super.onCleared()
    }

    private companion object {
        const val TAG = "MumuViewModel"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
