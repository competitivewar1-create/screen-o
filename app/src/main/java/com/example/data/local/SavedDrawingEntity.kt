package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "saved_drawings")
data class SavedDrawingEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val createdAt: Long,
    val updatedAt: Long,
    val canvasStyleName: String,
    val elementCount: Int,
    val thumbnailPath: String?,
    val payloadJson: String,
    val folderId: Long? = null,
    val isFavorite: Boolean = false,
    val workspaceType: String = "INFINITE_WHITEBOARD",
)
