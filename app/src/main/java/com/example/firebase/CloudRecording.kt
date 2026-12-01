package com.example.firebase

import androidx.annotation.Keep
import com.example.data.AudioSourceOption
import com.example.data.CallDirection
import com.example.data.CallRecording
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class CloudRecording(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val phoneNumber: String? = null,
    val direction: String = CallDirection.MANUAL.code,
    val durationMs: Long = 0L,
    val fileSizeBytes: Long = 0L,
    val recordedAtMs: Long = 0L,
    val favorite: Boolean = false,
    val notes: String = "",
    val audioSourceKey: String = AudioSourceOption.VOICE_COMMUNICATION.key,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toDisplayCallRecording(localMatch: CallRecording?): CallRecording {
        val stableLocalId = localMatch?.id ?: -recordedAtMs.coerceAtLeast(1L)
        return CallRecording(
            id = stableLocalId,
            title = title.ifBlank { localMatch?.title.orEmpty() },
            phoneNumber = phoneNumber ?: localMatch?.phoneNumber,
            direction = direction,
            filePath = localMatch?.filePath.orEmpty(),
            durationMs = if (durationMs > 0L) durationMs else (localMatch?.durationMs ?: 0L),
            fileSizeBytes = if (fileSizeBytes > 0L) fileSizeBytes else (localMatch?.fileSizeBytes ?: 0L),
            createdAt = if (recordedAtMs > 0L) recordedAtMs else (localMatch?.createdAt ?: System.currentTimeMillis()),
            isFavorite = favorite,
            notes = notes,
            audioSourceKey = audioSourceKey.ifBlank {
                localMatch?.audioSourceKey ?: AudioSourceOption.VOICE_COMMUNICATION.key
            }
        )
    }
}

fun cloudDocIdFor(recordedAtMs: Long): String = "rec_${recordedAtMs.coerceAtLeast(1L)}"

fun CallRecording.toCloudCreateMap(userId: String): Map<String, Any> {
    val sanitizedTitle = title.trim().ifBlank { "Arama Kaydı" }.take(120)
    val sanitizedPhone = phoneNumber?.trim()?.take(40)?.takeIf { it.isNotEmpty() }
    val sanitizedDirection = CallDirection.fromCode(direction).code
    val sanitizedNotes = notes.trim().take(5000)
    val sanitizedSource = audioSourceKey.trim().ifBlank { AudioSourceOption.VOICE_COMMUNICATION.key }.take(40)

    val raw = linkedMapOf<String, Any?>(
        "userId" to userId,
        "title" to sanitizedTitle,
        "phoneNumber" to sanitizedPhone,
        "direction" to sanitizedDirection,
        "durationMs" to durationMs.coerceAtLeast(0L),
        "fileSizeBytes" to fileSizeBytes.coerceAtLeast(0L),
        "recordedAtMs" to createdAt.coerceAtLeast(0L),
        "favorite" to isFavorite,
        "notes" to sanitizedNotes,
        "audioSourceKey" to sanitizedSource,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
    @Suppress("UNCHECKED_CAST")
    return raw.filterValues { it != null } as Map<String, Any>
}

fun CallRecording.toCloudSyncUpdateMap(): Map<String, Any> {
    val sanitizedTitle = title.trim().ifBlank { "Arama Kaydı" }.take(120)
    val sanitizedPhone = phoneNumber?.trim()?.take(40)?.takeIf { it.isNotEmpty() }
    val sanitizedDirection = CallDirection.fromCode(direction).code
    val sanitizedNotes = notes.trim().take(5000)
    val sanitizedSource = audioSourceKey.trim().ifBlank { AudioSourceOption.VOICE_COMMUNICATION.key }.take(40)

    val raw = linkedMapOf<String, Any?>(
        "title" to sanitizedTitle,
        "phoneNumber" to sanitizedPhone,
        "direction" to sanitizedDirection,
        "durationMs" to durationMs.coerceAtLeast(0L),
        "fileSizeBytes" to fileSizeBytes.coerceAtLeast(0L),
        "recordedAtMs" to createdAt.coerceAtLeast(0L),
        "favorite" to isFavorite,
        "notes" to sanitizedNotes,
        "audioSourceKey" to sanitizedSource,
        "updatedAt" to FieldValue.serverTimestamp()
    )
    @Suppress("UNCHECKED_CAST")
    return raw.filterValues { it != null } as Map<String, Any>
}
