package com.example.data.local

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Entity(
    tableName = "document_versions",
    indices = [Index(value = ["docType", "docId"])]
)
data class DocumentVersionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val docType: String,
    val docId: Long,
    val title: String,
    val summary: String,
    val payloadJson: String,
    val extractedText: String,
    val createdAt: Long,
)

@Dao
interface DocumentVersionDao {
    @Query("SELECT * FROM document_versions WHERE docType = :docType AND docId = :docId ORDER BY createdAt DESC LIMIT 20")
    fun observeVersions(docType: String, docId: Long): Flow<List<DocumentVersionEntity>>

    @Query("SELECT * FROM document_versions WHERE docType = :docType AND docId = :docId ORDER BY createdAt DESC LIMIT 20")
    suspend fun getVersions(docType: String, docId: Long): List<DocumentVersionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(version: DocumentVersionEntity): Long

    @Query("DELETE FROM document_versions WHERE docType = :docType AND docId = :docId AND id NOT IN (SELECT id FROM document_versions WHERE docType = :docType AND docId = :docId ORDER BY createdAt DESC LIMIT :keepCount)")
    suspend fun pruneOldVersions(docType: String, docId: Long, keepCount: Int = 15)

    @Query("SELECT * FROM document_versions WHERE title LIKE '%' || :query || '%' OR extractedText LIKE '%' || :query || '%' ORDER BY createdAt DESC LIMIT 40")
    suspend fun searchVersions(query: String): List<DocumentVersionEntity>

    @Query("SELECT * FROM document_versions ORDER BY createdAt DESC LIMIT 100")
    suspend fun getAllRecent(): List<DocumentVersionEntity>
}
