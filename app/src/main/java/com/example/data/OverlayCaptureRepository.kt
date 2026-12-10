package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.model.CaptureKind
import com.example.model.OverlayCaptureItem
import com.example.model.RecordedLessonItem
import com.example.util.ImageUtils
import com.example.util.PdfExportResult
import com.example.util.PdfUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class OverlayCaptureRepository private constructor(context: Context) {

    private val appContext = context.applicationContext
    private val capturesDir = File(appContext.filesDir, "overlay_captures").apply { mkdirs() }
    private val indexFile = File(capturesDir, "captures_index.json")
    private val recordingsDir = File(appContext.filesDir, "overlay_recordings").apply { mkdirs() }
    private val recordingsIndexFile = File(recordingsDir, "recordings_index.json")

    private val _captures = MutableStateFlow<List<OverlayCaptureItem>>(emptyList())
    val captures: StateFlow<List<OverlayCaptureItem>> = _captures.asStateFlow()

    private val _recordings = MutableStateFlow<List<RecordedLessonItem>>(emptyList())
    val recordings: StateFlow<List<RecordedLessonItem>> = _recordings.asStateFlow()

    init {
        _captures.value = readIndexFromDisk()
        _recordings.value = readRecordingsFromDisk()
    }

    fun reload() {
        _captures.value = readIndexFromDisk()
        _recordings.value = readRecordingsFromDisk()
    }

    suspend fun saveCapture(
        bitmap: Bitmap,
        kind: CaptureKind,
        paperColorArgb: Int? = null,
        customTitle: String? = null,
    ): OverlayCaptureItem? = withContext(Dispatchers.IO) {
        try {
            val now = System.currentTimeMillis()
            val id = "cap_${kind.name.lowercase()}_$now"
            val file = File(capturesDir, "$id.png")
            FileOutputStream(file).use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 96, out)
            }
            val timeLabel = SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()).format(Date(now))
            val title = customTitle?.trim()?.takeIf { it.isNotEmpty() }
                ?: "${kind.label} Capture • $timeLabel"
            val item = OverlayCaptureItem(
                id = id,
                title = title,
                kind = kind,
                filePath = file.absolutePath,
                paperColorArgb = paperColorArgb,
                createdAt = now,
                width = bitmap.width,
                height = bitmap.height
            )
            synchronized(lock) {
                val updated = listOf(item) + readIndexFromDisk().filterNot { it.id == item.id }
                writeIndexToDisk(updated)
                _captures.value = updated
            }
            item
        } catch (_: Exception) {
            null
        }
    }

    suspend fun renameCapture(id: String, newTitle: String) = withContext(Dispatchers.IO) {
        val clean = newTitle.trim()
        if (clean.isEmpty()) return@withContext
        synchronized(lock) {
            val updated = readIndexFromDisk().map {
                if (it.id == id) it.copy(title = clean) else it
            }
            writeIndexToDisk(updated)
            _captures.value = updated
        }
    }

    suspend fun deleteCapture(id: String) = withContext(Dispatchers.IO) {
        synchronized(lock) {
            val existing = readIndexFromDisk()
            existing.firstOrNull { it.id == id }?.let { item ->
                runCatching { File(item.filePath).delete() }
            }
            val updated = existing.filterNot { it.id == id }
            writeIndexToDisk(updated)
            _captures.value = updated
        }
    }

    suspend fun loadCaptureBitmap(item: OverlayCaptureItem): Bitmap? = withContext(Dispatchers.IO) {
        runCatching {
            val file = File(item.filePath)
            if (!file.exists()) null else BitmapFactory.decodeFile(file.absolutePath)
        }.getOrNull()
    }

    suspend fun saveToPhotosGallery(item: OverlayCaptureItem): Boolean = withContext(Dispatchers.IO) {
        val bmp = loadCaptureBitmap(item) ?: return@withContext false
        try {
            ImageUtils.saveBitmapToGallery(appContext, bmp)
        } finally {
            bmp.recycle()
        }
    }

    suspend fun getShareImageUri(item: OverlayCaptureItem): Uri? = withContext(Dispatchers.IO) {
        val src = File(item.filePath)
        if (!src.exists()) return@withContext null
        runCatching {
            FileProvider.getUriForFile(
                appContext,
                "${appContext.packageName}.fileprovider",
                src
            )
        }.getOrNull()
    }

    suspend fun exportCapturesAsPdf(
        title: String,
        items: List<OverlayCaptureItem>,
        saveToDownloads: Boolean = true,
    ): PdfExportResult? = withContext(Dispatchers.IO) {
        if (items.isEmpty()) return@withContext null
        PdfUtils.exportImagesAsPdf(
            context = appContext,
            title = title,
            imagePaths = items.map { it.filePath },
            saveToDownloads = saveToDownloads
        )
    }

    private fun readIndexFromDisk(): List<OverlayCaptureItem> {
        if (!indexFile.exists()) return emptyList()
        return runCatching {
            val arr = JSONArray(indexFile.readText())
            (0 until arr.length()).mapNotNull { i ->
                val obj = arr.getJSONObject(i)
                val path = obj.optString("filePath")
                if (path.isBlank() || !File(path).exists()) return@mapNotNull null
                val kind = runCatching {
                    CaptureKind.valueOf(obj.optString("kind", CaptureKind.PAPER.name))
                }.getOrDefault(CaptureKind.PAPER)
                OverlayCaptureItem(
                    id = obj.optString("id"),
                    title = obj.optString("title", "${kind.label} Capture"),
                    kind = kind,
                    filePath = path,
                    paperColorArgb = if (obj.has("paperColorArgb") && !obj.isNull("paperColorArgb")) {
                        obj.optInt("paperColorArgb")
                    } else null,
                    createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
                    width = obj.optInt("width", 1080),
                    height = obj.optInt("height", 1920)
                )
            }
        }.getOrDefault(emptyList())
    }

    private fun writeIndexToDisk(items: List<OverlayCaptureItem>) {
        val arr = JSONArray()
        items.forEach { item ->
            arr.put(
                JSONObject().apply {
                    put("id", item.id)
                    put("title", item.title)
                    put("kind", item.kind.name)
                    put("filePath", item.filePath)
                    if (item.paperColorArgb != null) put("paperColorArgb", item.paperColorArgb)
                    put("createdAt", item.createdAt)
                    put("width", item.width)
                    put("height", item.height)
                }
            )
        }
        indexFile.writeText(arr.toString())
    }

    fun createRecordingOutputFile(): File {
        recordingsDir.mkdirs()
        return File(recordingsDir, "lesson_${System.currentTimeMillis()}.mp4")
    }

    suspend fun registerRecording(
        file: File,
        durationMs: Long,
        hasAudio: Boolean,
        customTitle: String? = null,
    ): RecordedLessonItem? = withContext(Dispatchers.IO) {
        if (!file.exists() || file.length() <= 0L) return@withContext null
        val now = System.currentTimeMillis()
        val timeLabel = SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()).format(Date(now))
        val item = RecordedLessonItem(
            id = "rec_$now",
            title = customTitle?.trim()?.takeIf { it.isNotEmpty() } ?: "Lesson Recording • $timeLabel",
            filePath = file.absolutePath,
            durationMs = durationMs.coerceAtLeast(1000L),
            hasAudio = hasAudio,
            createdAt = now
        )
        synchronized(lock) {
            val updated = listOf(item) + readRecordingsFromDisk().filterNot { it.id == item.id }
            writeRecordingsToDisk(updated)
            _recordings.value = updated
        }
        item
    }

    suspend fun deleteRecording(id: String) = withContext(Dispatchers.IO) {
        synchronized(lock) {
            val existing = readRecordingsFromDisk()
            existing.firstOrNull { it.id == id }?.let { item ->
                runCatching { File(item.filePath).delete() }
            }
            val updated = existing.filterNot { it.id == id }
            writeRecordingsToDisk(updated)
            _recordings.value = updated
        }
    }

    suspend fun getRecordingUri(item: RecordedLessonItem): Uri? = withContext(Dispatchers.IO) {
        val src = File(item.filePath)
        if (!src.exists()) return@withContext null
        runCatching {
            FileProvider.getUriForFile(
                appContext,
                "${appContext.packageName}.fileprovider",
                src
            )
        }.getOrNull()
    }

    private fun readRecordingsFromDisk(): List<RecordedLessonItem> {
        if (!recordingsIndexFile.exists()) return emptyList()
        return runCatching {
            val arr = JSONArray(recordingsIndexFile.readText())
            (0 until arr.length()).mapNotNull { i ->
                val obj = arr.getJSONObject(i)
                val path = obj.optString("filePath")
                if (path.isBlank() || !File(path).exists()) return@mapNotNull null
                RecordedLessonItem(
                    id = obj.optString("id"),
                    title = obj.optString("title", "Lesson Recording"),
                    filePath = path,
                    durationMs = obj.optLong("durationMs", 1000L),
                    hasAudio = obj.optBoolean("hasAudio", false),
                    createdAt = obj.optLong("createdAt", System.currentTimeMillis())
                )
            }
        }.getOrDefault(emptyList())
    }

    private fun writeRecordingsToDisk(items: List<RecordedLessonItem>) {
        val arr = JSONArray()
        items.forEach { item ->
            arr.put(
                JSONObject().apply {
                    put("id", item.id)
                    put("title", item.title)
                    put("filePath", item.filePath)
                    put("durationMs", item.durationMs)
                    put("hasAudio", item.hasAudio)
                    put("createdAt", item.createdAt)
                }
            )
        }
        recordingsIndexFile.writeText(arr.toString())
    }

    companion object {
        private val lock = Any()

        @Volatile
        private var INSTANCE: OverlayCaptureRepository? = null

        fun getInstance(context: Context): OverlayCaptureRepository {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: OverlayCaptureRepository(context.applicationContext).also { INSTANCE = it }
            }
        }
    }
}
