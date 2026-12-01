package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.mumuDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "mumu_recorder_settings"
)

data class RecorderSettings(
    val autoOpenOnCall: Boolean = true,
    val autoRecordIncoming: Boolean = true,
    val autoRecordOutgoing: Boolean = false,
    val startDelaySeconds: Int = 1,
    val audioSource: AudioSourceOption = AudioSourceOption.VOICE_COMMUNICATION,
    val audioQuality: AudioQualityOption = AudioQualityOption.HIGH,
    val autoDeleteDays: Int = 0
)

class RecorderPreferences(private val context: Context) {
    private object Keys {
        val AUTO_OPEN_ON_CALL = booleanPreferencesKey("auto_open_on_call")
        val AUTO_RECORD_INCOMING = booleanPreferencesKey("auto_record_incoming")
        val AUTO_RECORD_OUTGOING = booleanPreferencesKey("auto_record_outgoing")
        val START_DELAY_SECONDS = intPreferencesKey("start_delay_seconds")
        val AUDIO_SOURCE = stringPreferencesKey("audio_source")
        val AUDIO_QUALITY = stringPreferencesKey("audio_quality")
        val AUTO_DELETE_DAYS = intPreferencesKey("auto_delete_days")
        val LAST_CALL_STATE = stringPreferencesKey("last_call_state")
        val LAST_OUTGOING_NUMBER = stringPreferencesKey("last_outgoing_number")
    }

    val settingsFlow: Flow<RecorderSettings> = context.mumuDataStore.data.map { prefs ->
        RecorderSettings(
            autoOpenOnCall = prefs[Keys.AUTO_OPEN_ON_CALL] ?: true,
            autoRecordIncoming = prefs[Keys.AUTO_RECORD_INCOMING] ?: true,
            autoRecordOutgoing = prefs[Keys.AUTO_RECORD_OUTGOING] ?: false,
            startDelaySeconds = prefs[Keys.START_DELAY_SECONDS] ?: 1,
            audioSource = AudioSourceOption.fromKey(prefs[Keys.AUDIO_SOURCE]),
            audioQuality = AudioQualityOption.fromKey(prefs[Keys.AUDIO_QUALITY]),
            autoDeleteDays = prefs[Keys.AUTO_DELETE_DAYS] ?: 0
        )
    }

    suspend fun getCurrentSettings(): RecorderSettings = settingsFlow.first()

    suspend fun setAutoOpenOnCall(enabled: Boolean) {
        context.mumuDataStore.edit { it[Keys.AUTO_OPEN_ON_CALL] = enabled }
    }

    suspend fun setAutoRecordIncoming(enabled: Boolean) {
        context.mumuDataStore.edit { it[Keys.AUTO_RECORD_INCOMING] = enabled }
    }

    suspend fun setAutoRecordOutgoing(enabled: Boolean) {
        context.mumuDataStore.edit { it[Keys.AUTO_RECORD_OUTGOING] = enabled }
    }

    suspend fun setStartDelaySeconds(seconds: Int) {
        context.mumuDataStore.edit { it[Keys.START_DELAY_SECONDS] = seconds.coerceIn(0, 3) }
    }

    suspend fun setAudioSource(source: AudioSourceOption) {
        context.mumuDataStore.edit { it[Keys.AUDIO_SOURCE] = source.key }
    }

    suspend fun setAudioQuality(quality: AudioQualityOption) {
        context.mumuDataStore.edit { it[Keys.AUDIO_QUALITY] = quality.key }
    }

    suspend fun setAutoDeleteDays(days: Int) {
        context.mumuDataStore.edit { it[Keys.AUTO_DELETE_DAYS] = days }
    }

    suspend fun getLastCallState(): String {
        return context.mumuDataStore.data.first()[Keys.LAST_CALL_STATE] ?: "IDLE"
    }

    suspend fun setLastCallState(state: String) {
        context.mumuDataStore.edit { it[Keys.LAST_CALL_STATE] = state }
    }

    suspend fun getLastOutgoingNumber(): String? {
        return context.mumuDataStore.data.first()[Keys.LAST_OUTGOING_NUMBER]?.takeIf { it.isNotBlank() }
    }

    suspend fun setLastOutgoingNumber(number: String?) {
        context.mumuDataStore.edit { prefs ->
            if (number.isNullOrBlank()) {
                prefs.remove(Keys.LAST_OUTGOING_NUMBER)
            } else {
                prefs[Keys.LAST_OUTGOING_NUMBER] = number
            }
        }
    }
}
