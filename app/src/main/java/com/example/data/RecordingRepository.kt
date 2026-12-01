package com.example.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File

class RecordingRepository(private val dao: CallRecordingDao) {

    val allRecordings: Flow<List<CallRecording>> = dao.observeAll()

    suspend fun insertRecording(recording: CallRecording): Long {
        return dao.insert(recording)
    }

    suspend fun toggleFavorite(id: Long, currentFavorite: Boolean) {
        dao.updateFavorite(id, !currentFavorite)
    }

    suspend fun updateMetadata(id: Long, title: String, notes: String) {
        dao.updateMetadata(id, title.trim(), notes.trim())
    }

    suspend fun deleteRecording(recording: CallRecording) {
        withContext(Dispatchers.IO) {
            runCatching {
                val file = File(recording.filePath)
                if (file.exists()) {
                    file.delete()
                }
            }
            dao.deleteById(recording.id)
        }
    }

    suspend fun cleanupOldRecordings(retentionDays: Int) {
        if (retentionDays <= 0) return
        withContext(Dispatchers.IO) {
            val cutoffMs = System.currentTimeMillis() - retentionDays * 24L * 60L * 60L * 1000L
            val expired = dao.getExpiredNonFavorites(cutoffMs)
            expired.forEach { rec ->
                runCatching {
                    val file = File(rec.filePath)
                    if (file.exists()) file.delete()
                }
                dao.deleteById(rec.id)
            }
        }
    }
}
