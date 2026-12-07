package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(entities = [SavedDrawingEntity::class], version = 1, exportSchema = false)
abstract class PanDrawDatabase : RoomDatabase() {
    abstract fun savedDrawingDao(): SavedDrawingDao

    companion object {
        @Volatile
        private var INSTANCE: PanDrawDatabase? = null

        fun getInstance(context: Context): PanDrawDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    PanDrawDatabase::class.java,
                    "pandraw_history.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
