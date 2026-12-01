package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [CallRecording::class],
    version = 1,
    exportSchema = false
)
abstract class MumuDatabase : RoomDatabase() {
    abstract fun callRecordingDao(): CallRecordingDao

    companion object {
        @Volatile
        private var instance: MumuDatabase? = null

        fun getInstance(context: Context): MumuDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    MumuDatabase::class.java,
                    "mumu_kaydedici.db"
                ).build().also { instance = it }
            }
        }
    }
}
