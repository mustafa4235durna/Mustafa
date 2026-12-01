package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CallMade
import androidx.compose.material.icons.automirrored.filled.CallReceived
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PhoneInTalk
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.audio.PlaybackState
import com.example.data.CallDirection
import com.example.data.CallRecording
import com.example.data.RecorderSettings
import com.example.service.LiveRecordingState
import com.example.service.RecordingStatus
import com.example.ui.PermissionStatus
import com.example.ui.components.StudioWaveformVisualizer
import com.example.ui.theme.LocalMumuColors
import com.example.ui.theme.MonoMetricStyle
import com.example.ui.theme.TimerDisplayStyle
import com.example.util.FormatUtils

@Composable
fun RecorderScreen(
    liveState: LiveRecordingState,
    settings: RecorderSettings,
    permissionStatus: PermissionStatus,
    recordings: List<CallRecording>,
    playbackState: PlaybackState,
    onRequestPermissions: () -> Unit,
    onStartManualRecording: () -> Unit,
    onStartIncomingRecording: (String) -> Unit,
    onDismissIncomingAlert: () -> Unit,
    onPauseRecording: () -> Unit,
    onResumeRecording: () -> Unit,
    onStopRecording: () -> Unit,
    onToggleAutoOpen: (Boolean) -> Unit,
    onToggleAutoRecordIncoming: (Boolean) -> Unit,
    onTogglePlay: (CallRecording) -> Unit,
    onToggleFavorite: (CallRecording) -> Unit,
    onAnalyzeRecording: (CallRecording) -> Unit,
    onShareRecording: (CallRecording) -> Unit,
    onDeleteRecording: (CallRecording) -> Unit,
    onViewAllRecordings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isAutoReady = permissionStatus.allCoreGranted && settings.autoOpenOnCall
    var deletingRecording by remember { mutableStateOf<CallRecording?>(null) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("main_recordings_lazy_column"),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Brand Header & Live Status Pill
        item(key = "header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_mumu_icon_1795987034737),
                        contentDescription = stringResource(R.string.app_name),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(12.dp))
                    )
                    Column {
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = stringResource(R.string.app_tagline),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                StatusPill(
                    status = liveState.status,
                    incomingAlert = liveState.incomingAlertActive,
                    permissionStatus = permissionStatus,
                    autoOpenEnabled = settings.autoOpenOnCall
                )
            }
        }

        // Incoming Call Auto-Open Alert Banner
        if (liveState.incomingAlertActive && !liveState.isActive) {
            item(key = "incoming_alert") {
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer
                    ),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("incoming_call_alert_card")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(38.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Filled.PhoneInTalk,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.recorder_incoming_banner_title),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                if (liveState.incomingCallerLabel.isNotBlank()) {
                                    Text(
                                        text = liveState.incomingCallerLabel,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }

                        Text(
                            text = stringResource(R.string.recorder_incoming_banner_body),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = { onStartIncomingRecording(liveState.incomingCallerLabel) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("incoming_start_record_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.FiberManualRecord,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(text = stringResource(R.string.recorder_start_now))
                            }
                            OutlinedButton(
                                onClick = onDismissIncomingAlert,
                                modifier = Modifier.testTag("incoming_dismiss_button")
                            ) {
                                Text(text = stringResource(R.string.recorder_dismiss))
                            }
                        }
                    }
                }
            }
        }

        // Permission Prompt Banner
        if (!permissionStatus.allGranted) {
            item(key = "permission_banner") {
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                    ),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("permission_banner_card")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.size(44.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Filled.Security,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.permission_banner_title),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = stringResource(R.string.permission_banner_body),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Button(
                                onClick = onRequestPermissions,
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                                modifier = Modifier.testTag("grant_permissions_button")
                            ) {
                                Text(text = stringResource(R.string.permission_grant_button))
                            }
                        }
                    }
                }
            }
        }

        // Hero Studio Recorder Deck with Simple Start & Stop Buttons
        item(key = "studio_deck") {
            StudioRecorderDeck(
                liveState = liveState,
                isAutoReady = isAutoReady,
                hasAudioPermission = permissionStatus.hasRecordAudio,
                onRequestPermissions = onRequestPermissions,
                onStartManualRecording = onStartManualRecording,
                onPauseRecording = onPauseRecording,
                onResumeRecording = onResumeRecording,
                onStopRecording = onStopRecording
            )
        }

        // Quick Auto-Call Controls
        item(key = "quick_controls") {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.PhoneInTalk,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = stringResource(R.string.recorder_quick_controls_title),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    QuickToggleRow(
                        title = stringResource(R.string.recorder_auto_open_title),
                        description = stringResource(R.string.recorder_auto_open_desc),
                        checked = settings.autoOpenOnCall,
                        onCheckedChange = onToggleAutoOpen,
                        testTag = "quick_auto_open_switch"
                    )

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                    QuickToggleRow(
                        title = stringResource(R.string.recorder_auto_record_title),
                        description = stringResource(R.string.recorder_auto_record_desc),
                        checked = settings.autoRecordIncoming,
                        onCheckedChange = onToggleAutoRecordIncoming,
                        testTag = "quick_auto_record_switch"
                    )
                }
            }
        }

        // Recordings Section Header
        item(key = "recordings_header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = stringResource(R.string.recorder_list_section_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    if (recordings.isNotEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Text(
                                text = recordings.size.toString(),
                                style = MonoMetricStyle,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 2.dp)
                            )
                        }
                    }
                }

                if (recordings.isNotEmpty()) {
                    TextButton(
                        onClick = onViewAllRecordings,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                        modifier = Modifier.testTag("view_all_recordings_button")
                    ) {
                        Text(text = stringResource(R.string.recorder_view_all))
                    }
                }
            }
        }

        // Recordings List Items directly in LazyColumn
        if (recordings.isEmpty()) {
            item(key = "empty_recordings_card") {
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                    ),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("main_empty_recordings_card")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Mic,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(32.dp)
                        )
                        Text(
                            text = stringResource(R.string.recordings_empty_title),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = stringResource(R.string.recordings_empty_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        } else {
            items(items = recordings, key = { it.id }) { recording ->
                val isPlaying = playbackState.activeRecordingId == recording.id && playbackState.isPlaying
                val isLoaded = playbackState.activeRecordingId == recording.id
                HomeRecordingRowCard(
                    recording = recording,
                    isPlaying = isPlaying,
                    isLoaded = isLoaded,
                    onTogglePlay = { onTogglePlay(recording) },
                    onToggleFavorite = { onToggleFavorite(recording) },
                    onAnalyze = { onAnalyzeRecording(recording) },
                    onShare = { onShareRecording(recording) },
                    onDelete = { deletingRecording = recording }
                )
            }
        }

        item(key = "bottom_spacer") {
            Spacer(modifier = Modifier.height(12.dp))
        }
    }

    deletingRecording?.let { target ->
        AlertDialog(
            onDismissRequest = { deletingRecording = null },
            title = { Text(text = stringResource(R.string.dialog_delete_title)) },
            text = {
                Text(text = stringResource(R.string.dialog_delete_message, target.title))
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteRecording(target)
                        deletingRecording = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    modifier = Modifier.testTag("home_confirm_delete_button")
                ) {
                    Text(text = stringResource(R.string.dialog_delete_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingRecording = null }) {
                    Text(text = stringResource(R.string.dialog_cancel))
                }
            }
        )
    }
}

@Composable
private fun StudioRecorderDeck(
    liveState: LiveRecordingState,
    isAutoReady: Boolean,
    hasAudioPermission: Boolean,
    onRequestPermissions: () -> Unit,
    onStartManualRecording: () -> Unit,
    onPauseRecording: () -> Unit,
    onResumeRecording: () -> Unit,
    onStopRecording: () -> Unit
) {
    val mumuColors = LocalMumuColors.current
    val isRecording = liveState.status == RecordingStatus.RECORDING
    val isPaused = liveState.status == RecordingStatus.PAUSED
    val isActive = liveState.isActive

    val deckBorderColor by animateColorAsState(
        targetValue = when {
            isRecording -> mumuColors.recordActive.copy(alpha = 0.65f)
            isPaused -> MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)
            isAutoReady -> MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)
            else -> MaterialTheme.colorScheme.outlineVariant
        },
        label = "deck_border"
    )

    val deckGradient = Brush.verticalGradient(
        colors = listOf(
            MaterialTheme.colorScheme.surfaceContainerHigh,
            MaterialTheme.colorScheme.surfaceContainer
        )
    )

    Surface(
        shape = RoundedCornerShape(28.dp),
        border = BorderStroke(1.2.dp, deckBorderColor),
        tonalElevation = 4.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("studio_recorder_deck")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(deckGradient)
                .padding(horizontal = 20.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Active Mode / Caller Pill
            val modeLabel = if (isActive) {
                val dirText = when (liveState.direction) {
                    CallDirection.INCOMING -> stringResource(R.string.direction_incoming)
                    CallDirection.OUTGOING -> stringResource(R.string.direction_outgoing)
                    CallDirection.MANUAL -> stringResource(R.string.direction_manual)
                }
                if (liveState.callerLabel.isNotBlank() && liveState.callerLabel != dirText) {
                    "$dirText • ${liveState.callerLabel}"
                } else {
                    dirText
                }
            } else {
                stringResource(R.string.recorder_idle_hint)
            }

            Surface(
                shape = RoundedCornerShape(50),
                color = if (isRecording) {
                    mumuColors.recordContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.7f)
                }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.GraphicEq,
                        contentDescription = null,
                        tint = if (isRecording) mumuColors.recordActive else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = modeLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isRecording) mumuColors.recordActive else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Live Waveform Canvas
            StudioWaveformVisualizer(
                amplitudes = liveState.amplitudes,
                status = liveState.status,
                isAutoReady = isAutoReady
            )

            Spacer(modifier = Modifier.height(8.dp))

            // Monospace Timer
            Text(
                text = FormatUtils.formatDuration(liveState.elapsedMs),
                style = TimerDisplayStyle,
                color = when {
                    isRecording -> MaterialTheme.colorScheme.onSurface
                    isPaused -> MaterialTheme.colorScheme.primary
                    else -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f)
                },
                modifier = Modifier.testTag("recording_timer_text")
            )

            Spacer(modifier = Modifier.height(18.dp))

            // Simple, Clear Start & Stop Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = {
                        if (hasAudioPermission) onStartManualRecording() else onRequestPermissions()
                    },
                    enabled = !isActive,
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    contentPadding = PaddingValues(vertical = 14.dp, horizontal = 14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("start_manual_recording_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.FiberManualRecord,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.recorder_start_button),
                        style = MaterialTheme.typography.labelLarge
                    )
                }

                Button(
                    onClick = onStopRecording,
                    enabled = isActive,
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = mumuColors.recordActive,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    contentPadding = PaddingValues(vertical = 14.dp, horizontal = 14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("stop_recording_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Stop,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.recorder_stop),
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }

            // Secondary Pause / Resume button shown cleanly while actively recording
            AnimatedVisibility(
                visible = isActive,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                FilledTonalButton(
                    onClick = { if (isPaused) onResumeRecording() else onPauseRecording() },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp)
                        .testTag("pause_resume_recording_button")
                ) {
                    Icon(
                        imageVector = if (isPaused) Icons.Filled.PlayArrow else Icons.Filled.Pause,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(
                            if (isPaused) R.string.recorder_resume else R.string.recorder_pause
                        )
                    )
                }
            }
        }
    }
}

@Composable
private fun HomeRecordingRowCard(
    recording: CallRecording,
    isPlaying: Boolean,
    isLoaded: Boolean,
    onTogglePlay: () -> Unit,
    onToggleFavorite: () -> Unit,
    onAnalyze: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit
) {
    val mumuColors = LocalMumuColors.current
    val (directionColor, directionIcon, directionLabel) = when (recording.callDirection) {
        CallDirection.INCOMING -> Triple(
            mumuColors.incomingBadge,
            Icons.AutoMirrored.Filled.CallReceived,
            stringResource(R.string.direction_incoming)
        )

        CallDirection.OUTGOING -> Triple(
            mumuColors.outgoingBadge,
            Icons.AutoMirrored.Filled.CallMade,
            stringResource(R.string.direction_outgoing)
        )

        CallDirection.MANUAL -> Triple(
            mumuColors.manualBadge,
            Icons.Filled.Mic,
            stringResource(R.string.direction_manual)
        )
    }

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isLoaded) {
                MaterialTheme.colorScheme.surfaceContainerHigh
            } else {
                MaterialTheme.colorScheme.surfaceContainer
            }
        ),
        border = if (isLoaded) {
            BorderStroke(1.2.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f))
        } else {
            null
        },
        modifier = Modifier
            .fillMaxWidth()
            .testTag("home_recording_card_${recording.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            FilledTonalIconButton(
                onClick = onTogglePlay,
                colors = IconButtonDefaults.filledTonalIconButtonColors(
                    containerColor = if (isPlaying) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        directionColor.copy(alpha = 0.16f)
                    },
                    contentColor = if (isPlaying) {
                        MaterialTheme.colorScheme.onPrimary
                    } else {
                        directionColor
                    }
                ),
                modifier = Modifier
                    .size(48.dp)
                    .testTag("home_recording_play_${recording.id}")
            ) {
                Icon(
                    imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                    contentDescription = stringResource(
                        if (isPlaying) R.string.action_pause else R.string.action_play
                    )
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = directionIcon,
                        contentDescription = directionLabel,
                        tint = directionColor,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = recording.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = "${FormatUtils.formatRelativeDate(recording.createdAt)} • ${FormatUtils.formatDuration(recording.durationMs)}",
                    style = MonoMetricStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            IconButton(
                onClick = onToggleFavorite,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("home_recording_fav_${recording.id}")
            ) {
                Icon(
                    imageVector = if (recording.isFavorite) Icons.Filled.Star else Icons.Outlined.StarOutline,
                    contentDescription = stringResource(
                        if (recording.isFavorite) R.string.action_unfavorite else R.string.action_favorite
                    ),
                    tint = if (recording.isFavorite) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
            }

            IconButton(
                onClick = onAnalyze,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("home_recording_ai_${recording.id}")
            ) {
                Icon(
                    imageVector = Icons.Filled.AutoAwesome,
                    contentDescription = stringResource(R.string.action_ai_analyze),
                    tint = MaterialTheme.colorScheme.primary
                )
            }

            IconButton(
                onClick = onShare,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("home_recording_share_${recording.id}")
            ) {
                Icon(
                    imageVector = Icons.Filled.Share,
                    contentDescription = stringResource(R.string.action_share),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            IconButton(
                onClick = onDelete,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("home_recording_delete_${recording.id}")
            ) {
                Icon(
                    imageVector = Icons.Filled.Delete,
                    contentDescription = stringResource(R.string.action_delete),
                    tint = MaterialTheme.colorScheme.error.copy(alpha = 0.85f)
                )
            }
        }
    }
}

@Composable
private fun StatusPill(
    status: RecordingStatus,
    incomingAlert: Boolean,
    permissionStatus: PermissionStatus,
    autoOpenEnabled: Boolean
) {
    val mumuColors = LocalMumuColors.current
    val pulseTransition = rememberInfiniteTransition(label = "status_pulse")
    val pulseAlpha by pulseTransition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_alpha"
    )

    val (bgColor, fgColor, label, shouldPulse) = when {
        status == RecordingStatus.RECORDING -> Quadruple(
            mumuColors.recordContainer,
            mumuColors.recordActive,
            stringResource(R.string.status_recording_live),
            true
        )

        status == RecordingStatus.PAUSED -> Quadruple(
            MaterialTheme.colorScheme.primaryContainer,
            MaterialTheme.colorScheme.primary,
            stringResource(R.string.status_recording_paused),
            false
        )

        incomingAlert -> Quadruple(
            MaterialTheme.colorScheme.primaryContainer,
            MaterialTheme.colorScheme.primary,
            stringResource(R.string.status_incoming_ringing),
            true
        )

        !permissionStatus.allCoreGranted -> Quadruple(
            MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f),
            MaterialTheme.colorScheme.error,
            stringResource(R.string.status_permissions_needed),
            false
        )

        autoOpenEnabled -> Quadruple(
            mumuColors.readyContainer,
            mumuColors.readyAccent,
            stringResource(R.string.status_auto_ready),
            true
        )

        else -> Quadruple(
            MaterialTheme.colorScheme.surfaceContainerHigh,
            MaterialTheme.colorScheme.onSurfaceVariant,
            stringResource(R.string.status_auto_paused),
            false
        )
    }

    Surface(
        shape = RoundedCornerShape(50),
        color = bgColor,
        modifier = Modifier.testTag("recorder_status_pill")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(fgColor.copy(alpha = if (shouldPulse) pulseAlpha else 1f))
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = fgColor
            )
        }
    }
}

@Composable
private fun QuickToggleRow(
    title: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                checkedTrackColor = MaterialTheme.colorScheme.primary
            ),
            modifier = Modifier.testTag(testTag)
        )
    }
}

private data class Quadruple<A, B, C, D>(
    val first: A,
    val second: B,
    val third: C,
    val fourth: D
)
