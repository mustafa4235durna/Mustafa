package com.example.firebase

import android.content.Context
import com.example.R
import com.example.data.CallRecording
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class FirestoreRecordingRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(expectedUserId: String): String {
        val uid = auth.currentUser?.uid
            ?: error("Bulut senkronizasyonu için Google hesabınızla giriş yapmalısınız.")
        check(uid == expectedUserId) { "Oturum değişti; farklı kullanıcı adına yazma engellendi." }
        return uid
    }

    private fun recordingsCollection(userId: String) =
        db.collection("users").document(userId).collection("recordings")

    fun observeRecordings(userId: String): Flow<List<CloudRecording>> =
        recordingsCollection(userId)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    CloudRecording::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).sortedByDescending { item ->
                    if (item.recordedAtMs > 0L) {
                        item.recordedAtMs
                    } else {
                        (item.createdAt ?: Timestamp(0, 0)).toDate().time
                    }
                }
            }

    suspend fun upsertLocalRecording(userId: String, recording: CallRecording): Result<Unit> {
        val docId = cloudDocIdFor(recording.createdAt)
        val path = "users/$userId/recordings/$docId"
        return try {
            val uid = requireUserId(userId)
            val docRef = recordingsCollection(uid).document(docId)
            val snapshot = docRef.get().await()
            if (snapshot.exists()) {
                docRef.update(recording.toCloudSyncUpdateMap()).await()
            } else {
                docRef.set(recording.toCloudCreateMap(uid)).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updateMetadata(
        userId: String,
        recording: CallRecording,
        title: String,
        notes: String
    ): Result<Unit> {
        val docId = cloudDocIdFor(recording.createdAt)
        val path = "users/$userId/recordings/$docId"
        return try {
            val uid = requireUserId(userId)
            val safeTitle = title.trim().ifBlank { "Arama Kaydı" }.take(120)
            val safeNotes = notes.trim().take(5000)
            val docRef = recordingsCollection(uid).document(docId)
            val snapshot = docRef.get().await()
            if (snapshot.exists()) {
                docRef.update(
                    mapOf(
                        "title" to safeTitle,
                        "notes" to safeNotes,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    recording.copy(title = safeTitle, notes = safeNotes).toCloudCreateMap(uid)
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateFavorite(
        userId: String,
        recording: CallRecording,
        newFavorite: Boolean
    ): Result<Unit> {
        val docId = cloudDocIdFor(recording.createdAt)
        val path = "users/$userId/recordings/$docId"
        return try {
            val uid = requireUserId(userId)
            val docRef = recordingsCollection(uid).document(docId)
            val snapshot = docRef.get().await()
            if (snapshot.exists()) {
                docRef.update(
                    mapOf(
                        "favorite" to newFavorite,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    recording.copy(isFavorite = newFavorite).toCloudCreateMap(uid)
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteRecording(userId: String, recordedAtMs: Long): Result<Unit> {
        val docId = cloudDocIdFor(recordedAtMs)
        val path = "users/$userId/recordings/$docId"
        return try {
            val uid = requireUserId(userId)
            recordingsCollection(uid).document(docId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
