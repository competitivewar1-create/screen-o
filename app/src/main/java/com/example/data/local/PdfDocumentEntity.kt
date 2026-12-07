package com.example.data.local

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "pdf_documents")
data class PdfDocumentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val filePath: String,
    val pageCount: Int,
    val lastOpenedPage: Int = 0,
    val annotationsMapJson: String = "{}",
    val createdAt: Long,
    val updatedAt: Long,
)

@Dao
interface PdfDocumentDao {

    @Query("SELECT * FROM pdf_documents ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<PdfDocumentEntity>>

    @Query("SELECT * FROM pdf_documents WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): PdfDocumentEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: PdfDocumentEntity): Long

    @Query("UPDATE pdf_documents SET lastOpenedPage = :pageIndex, annotationsMapJson = :annotationsJson, updatedAt = :updatedAt WHERE id = :id")
    suspend fun updateAnnotations(
        id: Long,
        pageIndex: Int,
        annotationsJson: String,
        updatedAt: Long,
    )

    @Query("DELETE FROM pdf_documents WHERE id = :id")
    suspend fun deleteById(id: Long)
}
