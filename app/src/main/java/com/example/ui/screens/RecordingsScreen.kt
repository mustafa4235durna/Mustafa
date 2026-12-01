package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CallMade
import androidx.compose.material.icons.automirrored.filled.CallReceived
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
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
import com.example.ui.RecordingFilter
import com.example.ui.theme.LocalMumuColors
import com.example.ui.theme.MonoMetricStyle
import com.example.util.FormatUtils

@Composable
fun RecordingsScreen(
    recordings: List<CallRecording>,
    totalRecordingCount: Int,
    totalStorageBytes: Long,
    searchQuery: String,
    selectedFilter: RecordingFilter,
    playbackState: PlaybackState,
    onSearchQueryChange: (String) -> Unit,
    onFilterChange: (RecordingFilter) -> Unit,
    onTogglePlay: (CallRecording) -> Unit,
    onToggleFavorite: (CallRecording) -> Unit,
    onAnalyzeRecording: (CallRecording) -> Unit,
    onUpdateMetadata: (Long, String, String) -> Unit,
    onShareRecording: (CallRecording) -> Unit,
    onDeleteRecording: (CallRecording) -> Unit,
    onGoToRecorder: () -> Unit,
    modifier: Modifier = Modifier
) {
    var editingRecording by remember { mutableStateOf<CallRecording?>(null) }
    var deletingRecording by remember { mutableStateOf<CallRecording?>(null) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp)
    ) {
        Spacer(modifier = Modifier.height(16.dp))

        // Header + Storage summary
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom
        ) {
            Text(
                text = stringResource(R.string.nav_recordings),
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
            if (totalRecordingCount > 0) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh
                ) {
                    Text(
                        text = stringResource(
                            R.string.recordings_count_format,
                            totalRecordingCount,
                            FormatUtils.formatFileSize(totalStorageBytes)
                        ),
                        style = MonoMetricStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Search Bar
        OutlinedTextField(
            value = searchQuery,
            onValueChange = onSearchQueryChange,
            singleLine = true,
            shape = RoundedCornerShape(18.dp),
            placeholder = {
                Text(
                    text = stringResource(R.string.recordings_search_placeholder),
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Filled.Search,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(
                        onClick = { onSearchQueryChange("") },
                        modifier = Modifier.testTag("clear_search_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = stringResource(R.string.recorder_dismiss)
                        )
                    }
                }
            },
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("recordings_search_input")
        )

        Spacer(modifier = Modifier.height(10.dp))

        // Filter Chips Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val filters = listOf(
                RecordingFilter.ALL to R.string.filter_all,
                RecordingFilter.INCOMING to R.string.filter_incoming,
                RecordingFilter.OUTGOING to R.string.filter_outgoing,
                RecordingFilter.MANUAL to R.string.filter_manual,
                RecordingFilter.FAVORITES to R.string.filter_favorites
            )
            filters.forEach { (filter, labelRes) ->
                val isSelected = selectedFilter == filter
                FilterChip(
                    selected = isSelected,
                    onClick = { onFilterChange(filter) },
                    label = {
                        Text(
                            text = stringResource(labelRes),
                            style = MaterialTheme.typography.labelMedium
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                    ),
                    modifier = Modifier.testTag("filter_chip_${filter.name.lowercase()}")
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Recording List or Empty State
        if (recordings.isEmpty()) {
            EmptyRecordingsState(
                hasAnyRecordings = totalRecordingCount > 0,
                onGoToRecorder = onGoToRecorder,
                modifier = Modifier.weight(1f)
            )
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(bottom = 24.dp)
            ) {
                items(items = recordings, key = { it.id }) { recording ->
                    val isPlayingThis = playbackState.activeRecordingId == recording.id && playbackState.isPlaying
                    val isLoadedThis = playbackState.activeRecordingId == recording.id
                    RecordingItemCard(
                        recording = recording,
                        isPlaying = isPlayingThis,
                        isLoaded = isLoadedThis,
                        onTogglePlay = { onTogglePlay(recording) },
                        onToggleFavorite = { onToggleFavorite(recording) },
                        onAnalyze = { onAnalyzeRecording(recording) },
                        onEdit = { editingRecording = recording },
                        onShare = { onShareRecording(recording) },
                        onDelete = { deletingRecording = recording }
                    )
                }
            }
        }
    }

    // Edit Dialog
    editingRecording?.let { target ->
        EditRecordingDialog(
            recording = target,
            onDismiss = { editingRecording = null },
            onSave = { newTitle, newNotes ->
                onUpdateMetadata(target.id, newTitle, newNotes)
                editingRecording = null
            }
        )
    }

    // Delete Confirmation Dialog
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
                    modifier = Modifier.testTag("confirm_delete_recording_button")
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
private fun RecordingItemCard(
    recording: CallRecording,
    isPlaying: Boolean,
    isLoaded: Boolean,
    onTogglePlay: () -> Unit,
    onToggleFavorite: () -> Unit,
    onAnalyze: () -> Unit,
    onEdit: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit
) {
    val mumuColors = LocalMumuColors.current
    var menuExpanded by remember { mutableStateOf(false) }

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
            .testTag("recording_item_card_${recording.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Play / Pause Button with direction accent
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
                    .testTag("recording_play_button_${recording.id}")
            ) {
                Icon(
                    imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                    contentDescription = stringResource(
                        if (isPlaying) R.string.action_pause else R.string.action_play
                    )
                )
            }

            // Metadata Column
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = directionIcon,
                        contentDescription = directionLabel,
                        tint = directionColor,
                        modifier = Modifier.size(15.dp)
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
                    text = "${FormatUtils.formatRelativeDate(recording.createdAt)} • ${FormatUtils.formatDuration(recording.durationMs)} • ${FormatUtils.formatFileSize(recording.fileSizeBytes)}",
                    style = MonoMetricStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                if (recording.notes.isNotBlank()) {
                    Text(
                        text = recording.notes,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.9f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Favorite Star
            IconButton(
                onClick = onToggleFavorite,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("recording_favorite_button_${recording.id}")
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

            // AI Analysis Button
            IconButton(
                onClick = onAnalyze,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("recording_ai_button_${recording.id}")
            ) {
                Icon(
                    imageVector = Icons.Filled.AutoAwesome,
                    contentDescription = stringResource(R.string.action_ai_analyze),
                    tint = MaterialTheme.colorScheme.primary
                )
            }

            // Overflow Menu
            Box {
                IconButton(
                    onClick = { menuExpanded = true },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("recording_more_button_${recording.id}")
                ) {
                    Icon(
                        imageVector = Icons.Filled.MoreVert,
                        contentDescription = stringResource(R.string.action_more),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false }
                ) {
                    DropdownMenuItem(
                        text = { Text(text = stringResource(R.string.action_ai_analyze)) },
                        leadingIcon = {
                            Icon(
                                Icons.Filled.AutoAwesome,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        },
                        onClick = {
                            menuExpanded = false
                            onAnalyze()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(text = stringResource(R.string.action_edit)) },
                        leadingIcon = { Icon(Icons.Filled.Edit, contentDescription = null) },
                        onClick = {
                            menuExpanded = false
                            onEdit()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(text = stringResource(R.string.action_share)) },
                        leadingIcon = { Icon(Icons.Filled.Share, contentDescription = null) },
                        onClick = {
                            menuExpanded = false
                            onShare()
                        }
                    )
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = stringResource(R.string.action_delete),
                                color = MaterialTheme.colorScheme.error
                            )
                        },
                        leadingIcon = {
                            Icon(
                                Icons.Filled.Delete,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error
                            )
                        },
                        onClick = {
                            menuExpanded = false
                            onDelete()
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyRecordingsState(
    hasAnyRecordings: Boolean,
    onGoToRecorder: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        if (!hasAnyRecordings) {
            Image(
                painter = painterResource(id = R.drawable.img_mumu_studio_empty_1795987035652),
                contentDescription = stringResource(R.string.recordings_empty_title),
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth(0.72f)
                    .aspectRatio(4f / 3f)
                    .clip(RoundedCornerShape(24.dp))
            )
            Spacer(modifier = Modifier.height(20.dp))
        }

        Text(
            text = stringResource(
                if (hasAnyRecordings) R.string.recordings_filtered_empty_title else R.string.recordings_empty_title
            ),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = stringResource(
                if (hasAnyRecordings) R.string.recordings_filtered_empty_desc else R.string.recordings_empty_desc
            ),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )

        if (!hasAnyRecordings) {
            Spacer(modifier = Modifier.height(20.dp))
            Button(
                onClick = onGoToRecorder,
                shape = RoundedCornerShape(50),
                modifier = Modifier.testTag("empty_state_go_recorder_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.Mic,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(text = stringResource(R.string.recorder_start_manual))
            }
        }
    }
}

@Composable
private fun EditRecordingDialog(
    recording: CallRecording,
    onDismiss: () -> Unit,
    onSave: (String, String) -> Unit
) {
    var title by remember(recording.id) { mutableStateOf(recording.title) }
    var notes by remember(recording.id) { mutableStateOf(recording.notes) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = stringResource(R.string.dialog_edit_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    singleLine = true,
                    label = { Text(text = stringResource(R.string.dialog_edit_name_label)) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_recording_title_input")
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    minLines = 3,
                    maxLines = 4,
                    label = { Text(text = stringResource(R.string.dialog_edit_notes_label)) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_recording_notes_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(title, notes) },
                enabled = title.isNotBlank(),
                modifier = Modifier.testTag("save_recording_metadata_button")
            ) {
                Text(text = stringResource(R.string.dialog_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = stringResource(R.string.dialog_cancel))
            }
        }
    )
}
