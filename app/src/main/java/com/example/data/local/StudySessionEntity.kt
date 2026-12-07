package com.example.data.local

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "study_sessions")
data class StudySessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val label: String,
    val durationMinutes: Int,
    val completedAt: Long,
    val dayKey: String,
)

@Dao
interface StudySessionDao {

    @Query("SELECT * FROM study_sessions ORDER BY completedAt DESC")
    fun observeAll(): Flow<List<StudySessionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: StudySessionEntity): Long

    @Query("DELETE FROM study_sessions")
    suspend fun clearAll()
}
