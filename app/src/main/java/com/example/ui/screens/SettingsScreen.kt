package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PhoneCallback
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AudioQualityOption
import com.example.data.AudioSourceOption
import com.example.data.RecorderSettings
import com.example.ui.CloudSyncStatus
import com.example.ui.PermissionStatus
import com.example.ui.theme.LocalMumuColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    settings: RecorderSettings,
    permissionStatus: PermissionStatus,
    userDisplayName: String?,
    userEmail: String?,
    cloudSyncStatus: CloudSyncStatus,
    onSyncNow: () -> Unit,
    onSignOut: () -> Unit,
    onToggleAutoOpen: (Boolean) -> Unit,
    onToggleAutoRecordIncoming: (Boolean) -> Unit,
    onToggleAutoRecordOutgoing: (Boolean) -> Unit,
    onSelectStartDelay: (Int) -> Unit,
    onSelectAudioSource: (AudioSourceOption) -> Unit,
    onSelectAudioQuality: (AudioQualityOption) -> Unit,
    onSelectAutoDeleteDays: (Int) -> Unit,
    onRequestPermissions: () -> Unit,
    onOpenSystemSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val mumuColors = LocalMumuColors.current

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = stringResource(R.string.nav_settings),
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground
        )

        // Section 0: Google Account & Cloud Sync
        SettingsSectionCard(
            title = stringResource(R.string.settings_section_cloud),
            icon = Icons.Filled.CloudDone
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.AccountCircle,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(38.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = userDisplayName?.takeIf { it.isNotBlank() }
                            ?: stringResource(R.string.settings_account_default_name),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!userEmail.isNullOrBlank()) {
                        Text(
                            text = userEmail,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            val (statusIcon, statusTint, statusText) = when (cloudSyncStatus) {
                is CloudSyncStatus.Syncing -> Triple(
                    Icons.Filled.CloudSync,
                    MaterialTheme.colorScheme.primary,
                    stringResource(R.string.cloud_status_syncing)
                )
                is CloudSyncStatus.Synced -> Triple(
                    Icons.Filled.CheckCircle,
                    mumuColors.readyAccent,
                    stringResource(R.string.cloud_status_synced_count, cloudSyncStatus.cloudCount)
                )
                is CloudSyncStatus.Error -> Triple(
                    Icons.Filled.ErrorOutline,
                    MaterialTheme.colorScheme.error,
                    cloudSyncStatus.message
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = statusIcon,
                    contentDescription = null,
                    tint = statusTint,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.bodySmall,
                    color = statusTint
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onSyncNow,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("settings_sync_now_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Sync,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(text = stringResource(R.string.settings_sync_now))
                }
                OutlinedButton(
                    onClick = onSignOut,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("settings_sign_out_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Logout,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(text = stringResource(R.string.settings_sign_out))
                }
            }
        }

        // Section 1: Automatic Call Behavior
        SettingsSectionCard(
            title = stringResource(R.string.settings_section_auto),
            icon = Icons.Filled.PhoneCallback
        ) {
            SettingsSwitchItem(
                title = stringResource(R.string.recorder_auto_open_title),
                description = stringResource(R.string.recorder_auto_open_desc),
                checked = settings.autoOpenOnCall,
                onCheckedChange = onToggleAutoOpen,
                testTag = "settings_auto_open_switch"
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

            SettingsSwitchItem(
                title = stringResource(R.string.recorder_auto_record_title),
                description = stringResource(R.string.recorder_auto_record_desc),
                checked = settings.autoRecordIncoming,
                onCheckedChange = onToggleAutoRecordIncoming,
                testTag = "settings_auto_incoming_switch"
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

            SettingsSwitchItem(
                title = stringResource(R.string.settings_auto_outgoing_title),
                description = stringResource(R.string.settings_auto_outgoing_desc),
                checked = settings.autoRecordOutgoing,
                onCheckedChange = onToggleAutoRecordOutgoing,
                testTag = "settings_auto_outgoing_switch"
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.settings_delay_title),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = stringResource(R.string.settings_delay_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    listOf(0, 1, 2, 3).forEach { seconds ->
                        FilterChip(
                            selected = settings.startDelaySeconds == seconds,
                            onClick = { onSelectStartDelay(seconds) },
                            label = { Text(text = "$seconds sn") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                            ),
                            modifier = Modifier.testTag("delay_chip_$seconds")
                        )
                    }
                }
            }
        }

        // Section 2: Audio Source & Quality
        SettingsSectionCard(
            title = stringResource(R.string.settings_section_audio),
            icon = Icons.Filled.GraphicEq
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.settings_audio_source_title),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    val sources = listOf(
                        AudioSourceOption.VOICE_COMMUNICATION to R.string.source_voice_comm,
                        AudioSourceOption.MIC to R.string.source_mic,
                        AudioSourceOption.VOICE_RECOGNITION to R.string.source_voice_rec
                    )
                    sources.forEach { (option, labelRes) ->
                        FilterChip(
                            selected = settings.audioSource == option,
                            onClick = { onSelectAudioSource(option) },
                            label = { Text(text = stringResource(labelRes)) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                            ),
                            modifier = Modifier.testTag("audio_source_${option.key}")
                        )
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.settings_audio_quality_title),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    val qualities = listOf(
                        AudioQualityOption.STANDARD to R.string.quality_standard,
                        AudioQualityOption.HIGH to R.string.quality_high,
                        AudioQualityOption.STUDIO to R.string.quality_studio
                    )
                    qualities.forEach { (option, labelRes) ->
                        FilterChip(
                            selected = settings.audioQuality == option,
                            onClick = { onSelectAudioQuality(option) },
                            label = { Text(text = stringResource(labelRes)) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                            ),
                            modifier = Modifier.testTag("audio_quality_${option.key}")
                        )
                    }
                }
            }
        }

        // Section 3: Storage & Retention
        SettingsSectionCard(
            title = stringResource(R.string.settings_section_storage),
            icon = Icons.Filled.Storage
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.settings_auto_delete_title),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = stringResource(R.string.settings_auto_delete_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    val options = listOf(
                        0 to R.string.cleanup_off,
                        7 to R.string.cleanup_7d,
                        30 to R.string.cleanup_30d,
                        90 to R.string.cleanup_90d
                    )
                    options.forEach { (days, labelRes) ->
                        FilterChip(
                            selected = settings.autoDeleteDays == days,
                            onClick = { onSelectAutoDeleteDays(days) },
                            label = { Text(text = stringResource(labelRes)) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                            ),
                            modifier = Modifier.testTag("auto_delete_days_$days")
                        )
                    }
                }
            }
        }

        // Section 4: Permissions Status
        SettingsSectionCard(
            title = stringResource(R.string.settings_section_permissions),
            icon = Icons.Filled.Security
        ) {
            PermissionStatusRow(
                label = stringResource(R.string.permission_mic_label),
                granted = permissionStatus.hasRecordAudio
            )
            PermissionStatusRow(
                label = stringResource(R.string.permission_phone_label),
                granted = permissionStatus.hasReadPhoneState
            )
            PermissionStatusRow(
                label = stringResource(R.string.permission_notif_label),
                granted = permissionStatus.hasPostNotifications
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (!permissionStatus.allGranted) {
                    Button(
                        onClick = onRequestPermissions,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("settings_grant_permissions_button")
                    ) {
                        Text(text = stringResource(R.string.permission_grant_button))
                    }
                }
                OutlinedButton(
                    onClick = onOpenSystemSettings,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("settings_open_app_info_button")
                ) {
                    Text(text = stringResource(R.string.permission_settings_button))
                }
            }
        }

        // Transparent Android Call Recording Guidance Card
        Card(
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow
            ),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.Top
            ) {
                Icon(
                    imageVector = Icons.Filled.Info,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = stringResource(R.string.settings_android_tip_title),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = stringResource(R.string.settings_android_tip_body),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
    }
}

@Composable
private fun SettingsSectionCard(
    title: String,
    icon: ImageVector,
    content: @Composable () -> Unit
) {
    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            content()
        }
    }
}

@Composable
private fun SettingsSwitchItem(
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

@Composable
private fun PermissionStatusRow(
    label: String,
    granted: Boolean
) {
    val mumuColors = LocalMumuColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = if (granted) Icons.Filled.CheckCircle else Icons.Filled.ErrorOutline,
                contentDescription = null,
                tint = if (granted) mumuColors.readyAccent else MaterialTheme.colorScheme.error,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = stringResource(if (granted) R.string.permission_granted else R.string.permission_denied),
                style = MaterialTheme.typography.labelMedium,
                color = if (granted) mumuColors.readyAccent else MaterialTheme.colorScheme.error
            )
        }
    }
}
