package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [VoterDocumentEntity::class, VoterEntryEntity::class],
    version = 1,
    exportSchema = false
)
abstract class VoterDatabase : RoomDatabase() {
    abstract fun voterDao(): VoterDao

    companion object {
        @Volatile
        private var INSTANCE: VoterDatabase? = null

        fun getInstance(context: Context): VoterDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    VoterDatabase::class.java,
                    "vote_serial_database"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
