package com.example.data

import android.media.MediaRecorder
import androidx.room.Entity
import androidx.room.PrimaryKey

enum class CallDirection(val code: String) {
    INCOMING("INCOMING"),
    OUTGOING("OUTGOING"),
    MANUAL("MANUAL");

    companion object {
        fun fromCode(code: String?): CallDirection =
            entries.firstOrNull { it.code == code } ?: MANUAL
    }
}

enum class AudioSourceOption(val key: String, val mediaRecorderSource: Int) {
    VOICE_COMMUNICATION("voice_communication", MediaRecorder.AudioSource.VOICE_COMMUNICATION),
    MIC("mic", MediaRecorder.AudioSource.MIC),
    VOICE_RECOGNITION("voice_recognition", MediaRecorder.AudioSource.VOICE_RECOGNITION);

    companion object {
        fun fromKey(key: String?): AudioSourceOption =
            entries.firstOrNull { it.key == key } ?: VOICE_COMMUNICATION
    }
}

enum class AudioQualityOption(
    val key: String,
    val bitRate: Int,
    val sampleRate: Int
) {
    STANDARD("standard", 64_000, 22_050),
    HIGH("high", 128_000, 44_100),
    STUDIO("studio", 192_000, 48_000);

    companion object {
        fun fromKey(key: String?): AudioQualityOption =
            entries.firstOrNull { it.key == key } ?: HIGH
    }
}

@Entity(tableName = "call_recordings")
data class CallRecording(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val phoneNumber: String? = null,
    val direction: String = CallDirection.INCOMING.code,
    val filePath: String,
    val durationMs: Long,
    val fileSizeBytes: Long,
    val createdAt: Long = System.currentTimeMillis(),
    val isFavorite: Boolean = false,
    val notes: String = "",
    val audioSourceKey: String = AudioSourceOption.VOICE_COMMUNICATION.key
) {
    val callDirection: CallDirection
        get() = CallDirection.fromCode(direction)
}
