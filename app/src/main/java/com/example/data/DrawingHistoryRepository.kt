package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.example.data.local.SavedDrawingDao
import com.example.data.local.SavedDrawingEntity
import com.example.model.CanvasStyle
import com.example.model.SavedDrawingSummary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

interface DrawingHistoryRepository {
    val drawingHistory: Flow<List<SavedDrawingSummary>>
    suspend fun loadDrawing(id: Long): SavedDrawingEntity?
    suspend fun saveDrawing(
        existingId: Long?,
        title: String,
        canvasStyle: CanvasStyle,
        elementCount: Int,
        payloadJson: String,
        thumbnailBitmap: Bitmap?,
    ): Long
    suspend fun persistOverlayPhotoBitmap(bitmap: Bitmap): String?
    suspend fun loadBitmapFromPath(path: String): Bitmap?
    suspend fun deleteDrawing(id: Long)
}

class LocalDrawingHistoryRepository(
    private val context: Context,
    private val dao: SavedDrawingDao,
) : DrawingHistoryRepository {

    override val drawingHistory: Flow<List<SavedDrawingSummary>> = dao.observeAll().map { entities ->
        entities.map { entity ->
            SavedDrawingSummary(
                id = entity.id,
                title = entity.title,
                updatedAt = entity.updatedAt,
                elementCount = entity.elementCount,
                canvasStyle = runCatching { CanvasStyle.valueOf(entity.canvasStyleName) }
                    .getOrDefault(CanvasStyle.DARK_BOARD),
                thumbnailPath = entity.thumbnailPath
            )
        }
    }

    override suspend fun loadDrawing(id: Long): SavedDrawingEntity? = withContext(Dispatchers.IO) {
        dao.getById(id)
    }

    override suspend fun saveDrawing(
        existingId: Long?,
        title: String,
        canvasStyle: CanvasStyle,
        elementCount: Int,
        payloadJson: String,
        thumbnailBitmap: Bitmap?,
    ): Long = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val existing = existingId?.let { dao.getById(it) }
        val thumbDir = File(context.filesDir, "thumbnails").apply { mkdirs() }
        val thumbPath = if (thumbnailBitmap != null) {
            val file = File(thumbDir, "thumb_${existingId ?: now}.png")
            FileOutputStream(file).use { out ->
                thumbnailBitmap.compress(Bitmap.CompressFormat.PNG, 90, out)
            }
            file.absolutePath
        } else {
            existing?.thumbnailPath
        }

        val entity = SavedDrawingEntity(
            id = existingId ?: 0L,
            title = title.ifBlank { "Untitled Sketch" },
            createdAt = existing?.createdAt ?: now,
            updatedAt = now,
            canvasStyleName = canvasStyle.name,
            elementCount = elementCount,
            thumbnailPath = thumbPath,
            payloadJson = payloadJson
        )
        dao.upsert(entity)
    }

    override suspend fun persistOverlayPhotoBitmap(bitmap: Bitmap): String? = withContext(Dispatchers.IO) {
        try {
            val dir = File(context.filesDir, "overlay_photos").apply { mkdirs() }
            val file = File(dir, "photo_${System.currentTimeMillis()}.png")
            FileOutputStream(file).use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 95, out)
            }
            file.absolutePath
        } catch (_: Exception) {
            null
        }
    }

    override suspend fun loadBitmapFromPath(path: String): Bitmap? = withContext(Dispatchers.IO) {
        try {
            val file = File(path)
            if (!file.exists()) return@withContext null
            BitmapFactory.decodeFile(file.absolutePath)
        } catch (_: Exception) {
            null
        }
    }

    override suspend fun deleteDrawing(id: Long) = withContext(Dispatchers.IO) {
        val existing = dao.getById(id)
        existing?.thumbnailPath?.let { path ->
            runCatching { File(path).delete() }
        }
        dao.deleteById(id)
    }
}
