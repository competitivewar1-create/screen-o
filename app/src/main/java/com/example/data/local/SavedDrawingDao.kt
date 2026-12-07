package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface SavedDrawingDao {

    @Query("SELECT * FROM saved_drawings ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<SavedDrawingEntity>>

    @Query("SELECT * FROM saved_drawings WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): SavedDrawingEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: SavedDrawingEntity): Long

    @Query("DELETE FROM saved_drawings WHERE id = :id")
    suspend fun deleteById(id: Long)
}
