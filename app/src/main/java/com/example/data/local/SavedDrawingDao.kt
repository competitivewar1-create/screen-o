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

    @Query("UPDATE saved_drawings SET title = :title, updatedAt = :updatedAt WHERE id = :id")
    suspend fun renameDrawing(id: Long, title: String, updatedAt: Long)

    @Query("UPDATE saved_drawings SET folderId = :folderId, updatedAt = :updatedAt WHERE id = :id")
    suspend fun moveToFolder(id: Long, folderId: Long?, updatedAt: Long)

    @Query("UPDATE saved_drawings SET isFavorite = :isFavorite, updatedAt = :updatedAt WHERE id = :id")
    suspend fun setFavorite(id: Long, isFavorite: Boolean, updatedAt: Long)

    @Query("UPDATE saved_drawings SET folderId = NULL WHERE folderId = :folderId")
    suspend fun clearFolderFromDrawings(folderId: Long)

    @Query("DELETE FROM saved_drawings WHERE id = :id")
    suspend fun deleteById(id: Long)
}
