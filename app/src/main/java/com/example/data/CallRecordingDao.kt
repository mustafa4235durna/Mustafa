package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface CallRecordingDao {
    @Query("SELECT * FROM call_recordings ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<CallRecording>>

    @Query("SELECT * FROM call_recordings WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): CallRecording?

    @Query("SELECT * FROM call_recordings WHERE isFavorite = 0 AND createdAt < :cutoffTimestamp")
    suspend fun getExpiredNonFavorites(cutoffTimestamp: Long): List<CallRecording>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(recording: CallRecording): Long

    @Update
    suspend fun update(recording: CallRecording)

    @Query("UPDATE call_recordings SET isFavorite = :isFavorite WHERE id = :id")
    suspend fun updateFavorite(id: Long, isFavorite: Boolean)

    @Query("UPDATE call_recordings SET title = :title, notes = :notes WHERE id = :id")
    suspend fun updateMetadata(id: Long, title: String, notes: String)

    @Query("DELETE FROM call_recordings WHERE id = :id")
    suspend fun deleteById(id: Long)
}
