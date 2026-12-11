package com.example.data.local

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "notebook_folders")
data class NotebookFolderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val colorArgb: Int,
    val createdAt: Long,
    val updatedAt: Long,
)

@Entity(tableName = "notebooks")
data class NotebookEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val subject: String,
    val coverColorArgb: Int,
    val createdAt: Long,
    val updatedAt: Long,
    val folderId: Long? = null,
    val isFavorite: Boolean = false,
)

@Entity(
    tableName = "notebook_pages",
    foreignKeys = [
        ForeignKey(
            entity = NotebookEntity::class,
            parentColumns = ["id"],
            childColumns = ["notebookId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("notebookId")]
)
data class NotebookPageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val notebookId: Long,
    val pageIndex: Int,
    val canvasStyleName: String,
    val payloadJson: String,
    val updatedAt: Long,
)

data class NotebookWithCount(
    val id: Long,
    val title: String,
    val subject: String,
    val coverColorArgb: Int,
    val createdAt: Long,
    val updatedAt: Long,
    val folderId: Long?,
    val isFavorite: Boolean,
    val pageCount: Int,
)

data class FolderWithCount(
    val id: Long,
    val name: String,
    val colorArgb: Int,
    val updatedAt: Long,
    val notebookCount: Int,
)

@Dao
interface NotebookDao {

    @Query(
        """
        SELECT f.id, f.name, f.colorArgb, f.updatedAt, COUNT(n.id) AS notebookCount
        FROM notebook_folders f
        LEFT JOIN notebooks n ON f.id = n.folderId
        GROUP BY f.id
        ORDER BY f.updatedAt DESC
        """
    )
    fun observeFoldersWithCount(): Flow<List<FolderWithCount>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFolder(folder: NotebookFolderEntity): Long

    @Query("UPDATE notebook_folders SET name = :name, updatedAt = :updatedAt WHERE id = :folderId")
    suspend fun renameFolder(folderId: Long, name: String, updatedAt: Long)

    @Query("UPDATE notebooks SET folderId = NULL WHERE folderId = :folderId")
    suspend fun clearFolderFromNotebooks(folderId: Long)

    @Query("DELETE FROM notebook_folders WHERE id = :folderId")
    suspend fun deleteFolderById(folderId: Long)

    @Query("UPDATE notebooks SET folderId = :folderId, updatedAt = :updatedAt WHERE id = :notebookId")
    suspend fun moveNotebookToFolder(notebookId: Long, folderId: Long?, updatedAt: Long)

    @Query("UPDATE notebooks SET isFavorite = :isFavorite, updatedAt = :updatedAt WHERE id = :notebookId")
    suspend fun setNotebookFavorite(notebookId: Long, isFavorite: Boolean, updatedAt: Long)

    @Query(
        """
        SELECT n.*, COUNT(p.id) AS pageCount
        FROM notebooks n
        LEFT JOIN notebook_pages p ON n.id = p.notebookId
        GROUP BY n.id
        ORDER BY n.updatedAt DESC
        """
    )
    fun observeNotebooksWithCount(): Flow<List<NotebookWithCount>>

    @Query("SELECT * FROM notebooks WHERE id = :id LIMIT 1")
    suspend fun getNotebookById(id: Long): NotebookEntity?

    @Query("SELECT * FROM notebooks WHERE folderId = :folderId ORDER BY updatedAt DESC")
    suspend fun getNotebooksInFolder(folderId: Long): List<NotebookEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertNotebook(entity: NotebookEntity): Long

    @Query("UPDATE notebooks SET title = :title, subject = :subject, coverColorArgb = :coverColorArgb, updatedAt = :updatedAt WHERE id = :id")
    suspend fun updateNotebookMeta(
        id: Long,
        title: String,
        subject: String,
        coverColorArgb: Int,
        updatedAt: Long,
    )

    @Query("UPDATE notebooks SET updatedAt = :updatedAt WHERE id = :id")
    suspend fun touchNotebook(id: Long, updatedAt: Long)

    @Query("DELETE FROM notebooks WHERE id = :id")
    suspend fun deleteNotebookById(id: Long)

    @Query("SELECT * FROM notebook_pages WHERE notebookId = :notebookId ORDER BY pageIndex ASC")
    suspend fun getPagesForNotebook(notebookId: Long): List<NotebookPageEntity>

    @Query("SELECT * FROM notebook_pages WHERE notebookId = :notebookId ORDER BY pageIndex ASC")
    fun observePagesForNotebook(notebookId: Long): Flow<List<NotebookPageEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPage(page: NotebookPageEntity): Long

    @Query("DELETE FROM notebook_pages WHERE id = :pageId")
    suspend fun deletePageById(pageId: Long)

    @Query("UPDATE notebook_pages SET pageIndex = :newIndex WHERE id = :pageId")
    suspend fun updatePageIndex(pageId: Long, newIndex: Int)
}
