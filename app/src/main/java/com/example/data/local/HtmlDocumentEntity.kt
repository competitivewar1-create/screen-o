package com.example.data.local

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "html_documents")
data class HtmlDocumentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val filePath: String,
    val sourceUri: String? = null,
    val lastScrollY: Int = 0,
    val scrollPercent: Float = 0f,
    val savedLocalStorageJson: String = "{}",
    val savedDomStateJson: String = "{}",
    val bookmarksJson: String = "[]",
    val notesText: String = "",
    val readerTheme: String = "DAY",
    val zoomPercent: Int = 100,
    val interactionCount: Int = 0,
    val folderId: Long? = null,
    val isFavorite: Boolean = false,
    val createdAt: Long,
    val updatedAt: Long,
)

@Dao
interface HtmlDocumentDao {

    @Query("SELECT * FROM html_documents ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<HtmlDocumentEntity>>

    @Query("SELECT * FROM html_documents WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): HtmlDocumentEntity?

    @Query("SELECT * FROM html_documents WHERE sourceUri = :sourceUri LIMIT 1")
    suspend fun getBySourceUri(sourceUri: String): HtmlDocumentEntity?

    @Query("SELECT * FROM html_documents WHERE sourceUri = :sourceUri LIMIT 1")
    fun observeBySourceUri(sourceUri: String): Flow<HtmlDocumentEntity?>

    @Query("UPDATE html_documents SET updatedAt = :updatedAt WHERE id = :id")
    suspend fun touchHtml(id: Long, updatedAt: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: HtmlDocumentEntity): Long

    @Query(
        """
        UPDATE html_documents SET
            lastScrollY = :scrollY,
            scrollPercent = :scrollPercent,
            savedLocalStorageJson = :localStorageJson,
            savedDomStateJson = :domStateJson,
            bookmarksJson = :bookmarksJson,
            notesText = :notesText,
            readerTheme = :readerTheme,
            zoomPercent = :zoomPercent,
            interactionCount = :interactionCount,
            updatedAt = :updatedAt
        WHERE id = :id
        """
    )
    suspend fun updateProgress(
        id: Long,
        scrollY: Int,
        scrollPercent: Float,
        localStorageJson: String,
        domStateJson: String,
        bookmarksJson: String,
        notesText: String,
        readerTheme: String,
        zoomPercent: Int,
        interactionCount: Int,
        updatedAt: Long,
    )

    @Query("UPDATE html_documents SET title = :title, updatedAt = :updatedAt WHERE id = :id")
    suspend fun renameHtml(id: Long, title: String, updatedAt: Long)

    @Query("UPDATE html_documents SET folderId = :folderId, updatedAt = :updatedAt WHERE id = :id")
    suspend fun moveToFolder(id: Long, folderId: Long?, updatedAt: Long)

    @Query("UPDATE html_documents SET isFavorite = :isFavorite, updatedAt = :updatedAt WHERE id = :id")
    suspend fun setFavorite(id: Long, isFavorite: Boolean, updatedAt: Long)

    @Query("UPDATE html_documents SET folderId = NULL WHERE folderId = :folderId")
    suspend fun clearFolderFromHtml(folderId: Long)

    @Query("DELETE FROM html_documents WHERE id = :id")
    suspend fun deleteById(id: Long)
}
