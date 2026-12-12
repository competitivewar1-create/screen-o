package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.example.data.local.SavedDrawingDao
import com.example.data.local.SavedDrawingEntity
import com.example.model.CanvasStyle
import com.example.model.CanvasWorkspaceMode
import com.example.model.SavedDrawingSummary
import com.example.model.WhiteboardDraftSummary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

interface DrawingHistoryRepository {
    val drawingHistory: Flow<List<SavedDrawingSummary>>
    val autoSaveDraftSummary: Flow<WhiteboardDraftSummary?>
    suspend fun loadDrawing(id: Long): SavedDrawingEntity?
    suspend fun saveDrawing(
        existingId: Long?,
        title: String,
        canvasStyle: CanvasStyle,
        elementCount: Int,
        payloadJson: String,
        thumbnailBitmap: Bitmap?,
        folderId: Long? = null,
        workspaceMode: CanvasWorkspaceMode = CanvasWorkspaceMode.INFINITE_WHITEBOARD,
        isFavorite: Boolean? = null,
    ): Long
    suspend fun renameDrawing(id: Long, title: String)
    suspend fun moveDrawingToFolder(id: Long, folderId: Long?)
    suspend fun toggleFavoriteDrawing(id: Long)
    suspend fun duplicateDrawing(id: Long): Long?
    suspend fun persistOverlayPhotoBitmap(bitmap: Bitmap): String?
    suspend fun persistImageAssetBitmap(bitmap: Bitmap): String?
    suspend fun loadBitmapFromPath(path: String): Bitmap?
    suspend fun deleteDrawing(id: Long)
    suspend fun saveWhiteboardDraft(draft: SerializedWhiteboardDraft)
    suspend fun loadWhiteboardDraft(): SerializedWhiteboardDraft?
    suspend fun clearWhiteboardDraft()
    fun refreshDraftSummary()
}

class LocalDrawingHistoryRepository(
    private val context: Context,
    private val dao: SavedDrawingDao,
) : DrawingHistoryRepository {

    private val draftFile = File(context.filesDir, "autosave_whiteboard_draft.json")
    private val draftPrefs = context.getSharedPreferences("atelier_autosave_prefs", Context.MODE_PRIVATE).also { target ->
        if (!target.getBoolean("migrated", false)) {
            val legacy = context.getSharedPreferences("pandraw_autosave_prefs", Context.MODE_PRIVATE)
            if (legacy.contains("updatedAt")) {
                target.edit()
                    .putString("title", legacy.getString("title", "Untitled Board"))
                    .putInt("count", legacy.getInt("count", 0))
                    .putLong("updatedAt", legacy.getLong("updatedAt", 0L))
                    .putBoolean("hasPhoto", legacy.getBoolean("hasPhoto", false))
                    .putBoolean("migrated", true)
                    .apply()
            } else {
                target.edit().putBoolean("migrated", true).apply()
            }
        }
    }
    private val _autoSaveDraftSummary = MutableStateFlow(readDraftSummaryFromPrefs())
    override val autoSaveDraftSummary: Flow<WhiteboardDraftSummary?> = _autoSaveDraftSummary.asStateFlow()

    override val drawingHistory: Flow<List<SavedDrawingSummary>> = dao.observeAll().map { entities ->
        entities.map { entity ->
            SavedDrawingSummary(
                id = entity.id,
                title = entity.title,
                updatedAt = entity.updatedAt,
                elementCount = entity.elementCount,
                canvasStyle = runCatching { CanvasStyle.valueOf(entity.canvasStyleName) }
                    .getOrDefault(CanvasStyle.DARK_BOARD),
                thumbnailPath = entity.thumbnailPath,
                folderId = entity.folderId,
                isFavorite = entity.isFavorite,
                workspaceMode = runCatching { CanvasWorkspaceMode.valueOf(entity.workspaceType) }
                    .getOrDefault(CanvasWorkspaceMode.INFINITE_WHITEBOARD)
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
        folderId: Long?,
        workspaceMode: CanvasWorkspaceMode,
        isFavorite: Boolean?,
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
            title = title.ifBlank {
                if (workspaceMode == CanvasWorkspaceMode.DRAWING_STUDIO) "Untitled Drawing" else "Untitled Board"
            },
            createdAt = existing?.createdAt ?: now,
            updatedAt = now,
            canvasStyleName = canvasStyle.name,
            elementCount = elementCount,
            thumbnailPath = thumbPath,
            payloadJson = payloadJson,
            folderId = folderId ?: existing?.folderId,
            isFavorite = isFavorite ?: (existing?.isFavorite ?: false),
            workspaceType = workspaceMode.name
        )
        dao.upsert(entity)
    }

    override suspend fun renameDrawing(id: Long, title: String) = withContext(Dispatchers.IO) {
        val clean = title.trim().ifBlank { return@withContext }
        dao.renameDrawing(id, clean, System.currentTimeMillis())
    }

    override suspend fun moveDrawingToFolder(id: Long, folderId: Long?) = withContext(Dispatchers.IO) {
        dao.moveToFolder(id, folderId, System.currentTimeMillis())
    }

    override suspend fun toggleFavoriteDrawing(id: Long) = withContext(Dispatchers.IO) {
        val existing = dao.getById(id) ?: return@withContext
        dao.setFavorite(id, !existing.isFavorite, System.currentTimeMillis())
    }

    override suspend fun duplicateDrawing(id: Long): Long? = withContext(Dispatchers.IO) {
        val existing = dao.getById(id) ?: return@withContext null
        val now = System.currentTimeMillis()
        val copiedThumb = existing.thumbnailPath?.let { srcPath ->
            val src = File(srcPath)
            if (src.exists()) {
                val dest = File(src.parentFile, "thumb_copy_${now}.png")
                runCatching { src.copyTo(dest, overwrite = true); dest.absolutePath }.getOrNull()
            } else null
        }
        dao.upsert(
            existing.copy(
                id = 0L,
                title = "${existing.title} (Copy)",
                createdAt = now,
                updatedAt = now,
                thumbnailPath = copiedThumb
            )
        )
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

    override suspend fun persistImageAssetBitmap(bitmap: Bitmap): String? = withContext(Dispatchers.IO) {
        try {
            val dir = File(context.filesDir, "canvas_images").apply { mkdirs() }
            val file = File(dir, "img_${System.currentTimeMillis()}.png")
            FileOutputStream(file).use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 94, out)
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

    override suspend fun saveWhiteboardDraft(draft: SerializedWhiteboardDraft) = withContext(Dispatchers.IO) {
        try {
            val json = DrawingSerializer.encodeDraft(draft)
            draftFile.writeText(json)
            val summary = WhiteboardDraftSummary(
                title = draft.title,
                elementCount = draft.elements.size,
                updatedAt = draft.updatedAt,
                hasPhoto = !draft.photoPath.isNullOrBlank()
            )
            draftPrefs.edit()
                .putString("title", summary.title)
                .putInt("count", summary.elementCount)
                .putLong("updatedAt", summary.updatedAt)
                .putBoolean("hasPhoto", summary.hasPhoto)
                .apply()
            _autoSaveDraftSummary.value = summary
        } catch (_: Exception) {
        }
    }

    override suspend fun loadWhiteboardDraft(): SerializedWhiteboardDraft? = withContext(Dispatchers.IO) {
        try {
            if (!draftFile.exists()) return@withContext null
            DrawingSerializer.decodeDraft(draftFile.readText())
        } catch (_: Exception) {
            null
        }
    }

    override suspend fun clearWhiteboardDraft() = withContext(Dispatchers.IO) {
        runCatching { draftFile.delete() }
        draftPrefs.edit().clear().apply()
        _autoSaveDraftSummary.value = null
    }

    override fun refreshDraftSummary() {
        _autoSaveDraftSummary.value = readDraftSummaryFromPrefs()
    }

    private fun readDraftSummaryFromPrefs(): WhiteboardDraftSummary? {
        if (!draftFile.exists()) return null
        val updatedAt = draftPrefs.getLong("updatedAt", 0L)
        if (updatedAt <= 0L) return null
        val count = draftPrefs.getInt("count", 0)
        val hasPhoto = draftPrefs.getBoolean("hasPhoto", false)
        if (count == 0 && !hasPhoto) return null
        return WhiteboardDraftSummary(
            title = draftPrefs.getString("title", "Untitled Sketch") ?: "Untitled Sketch",
            elementCount = count,
            updatedAt = updatedAt,
            hasPhoto = hasPhoto
        )
    }
}
