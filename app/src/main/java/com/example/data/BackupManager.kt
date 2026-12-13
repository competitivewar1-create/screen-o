package com.example.data

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.example.data.local.DocumentVersionEntity
import com.example.data.local.HtmlDocumentEntity
import com.example.data.local.NotebookEntity
import com.example.data.local.NotebookFolderEntity
import com.example.data.local.NotebookPageEntity
import com.example.data.local.PanDrawDatabase
import com.example.data.local.PdfDocumentEntity
import com.example.data.local.SavedDrawingEntity
import com.example.data.local.StudySessionEntity
import com.example.model.AutoBackupFrequency
import com.example.model.DrawingElement
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class OfflineSearchHit(
    val sourceType: String, // "Drawing", "Notebook", "PDF", "Version"
    val primaryId: Long,
    val secondaryId: Long = 0L,
    val title: String,
    val snippet: String,
    val updatedAt: Long,
)

data class BackupExportOutcome(
    val fileName: String,
    val totalRecords: Int,
    val cacheFile: File,
    val savedToDownloads: Boolean,
)

data class BackupImportOutcome(
    val foldersRestored: Int,
    val notebooksRestored: Int,
    val drawingsRestored: Int,
    val studySessionsRestored: Int,
)

object OfflineDocumentSearchEngine {

    suspend fun searchAll(db: PanDrawDatabase, rawQuery: String): List<OfflineSearchHit> =
        withContext(Dispatchers.IO) {
            val query = rawQuery.trim()
            val hits = mutableListOf<OfflineSearchHit>()

            val drawings = db.savedDrawingDao().observeAll().first()
            drawings.forEach { d ->
                val text = runCatching {
                    DrawingSerializer.extractReadableText(DrawingSerializer.decode(d.payloadJson).elements)
                }.getOrDefault("")
                if (query.isBlank() ||
                    d.title.contains(query, ignoreCase = true) ||
                    d.canvasStyleName.contains(query, ignoreCase = true) ||
                    text.contains(query, ignoreCase = true)
                ) {
                    hits += OfflineSearchHit(
                        sourceType = "Drawing",
                        primaryId = d.id,
                        title = d.title,
                        snippet = text.ifBlank { "${d.elementCount} items • ${d.canvasStyleName}" },
                        updatedAt = d.updatedAt
                    )
                }
            }

            val notebooks = db.notebookDao().observeNotebooksWithCount().first()
            notebooks.forEach { nb ->
                val pages = db.notebookDao().getPagesForNotebook(nb.id)
                val combinedNotes = pages.joinToString("\n") { p ->
                    runCatching {
                        DrawingSerializer.extractReadableText(DrawingSerializer.decode(p.payloadJson).elements)
                    }.getOrDefault("")
                }
                if (query.isBlank() ||
                    nb.title.contains(query, ignoreCase = true) ||
                    nb.subject.contains(query, ignoreCase = true) ||
                    combinedNotes.contains(query, ignoreCase = true)
                ) {
                    hits += OfflineSearchHit(
                        sourceType = "Notebook",
                        primaryId = nb.id,
                        title = nb.title,
                        snippet = combinedNotes.ifBlank { "${nb.subject.ifBlank { "General" }} • ${nb.pageCount} pages" },
                        updatedAt = nb.updatedAt
                    )
                }
            }

            val pdfs = db.pdfDocumentDao().observeAll().first()
            pdfs.forEach { pdf ->
                val annotsMap = DrawingSerializer.decodePdfAnnotations(pdf.annotationsMapJson)
                val annotText = annotsMap.values.flatten()
                    .mapNotNull { el ->
                        when (el) {
                            is DrawingElement.TextElement -> el.text.trim()
                            is DrawingElement.StickyNoteElement -> el.text.trim()
                            else -> null
                        }
                    }
                    .filter { it.isNotBlank() }
                    .joinToString(" ")
                val bookmarksText = DrawingSerializer.decodePdfBookmarks(pdf.bookmarksJson)
                    .joinToString(" • ") { "P.${it.pageIndex + 1} ${it.label}" }
                val combinedPdfText = listOf(annotText, bookmarksText).filter { it.isNotBlank() }.joinToString(" • ")
                if (query.isBlank() ||
                    pdf.title.contains(query, ignoreCase = true) ||
                    combinedPdfText.contains(query, ignoreCase = true)
                ) {
                    hits += OfflineSearchHit(
                        sourceType = "PDF",
                        primaryId = pdf.id,
                        title = pdf.title,
                        snippet = combinedPdfText.ifBlank { "${pdf.pageCount} pages • page ${pdf.lastOpenedPage + 1}" },
                        updatedAt = pdf.updatedAt
                    )
                }
            }

            val htmls = db.htmlDocumentDao().observeAll().first()
            htmls.forEach { html ->
                val combinedHtmlText = listOf(html.notesText, html.bookmarksJson)
                    .filter { it.isNotBlank() && it != "[]" }
                    .joinToString(" ")
                if (query.isBlank() ||
                    html.title.contains(query, ignoreCase = true) ||
                    combinedHtmlText.contains(query, ignoreCase = true)
                ) {
                    hits += OfflineSearchHit(
                        sourceType = "HTML",
                        primaryId = html.id,
                        title = html.title,
                        snippet = html.notesText.ifBlank { "${html.scrollPercent.toInt()}% progress • ${html.interactionCount} interactions" },
                        updatedAt = html.updatedAt
                    )
                }
            }

            val versions = if (query.isBlank()) {
                db.documentVersionDao().getAllRecent().take(15)
            } else {
                db.documentVersionDao().searchVersions(query)
            }
            versions.forEach { v ->
                hits += OfflineSearchHit(
                    sourceType = "Version",
                    primaryId = v.docId,
                    secondaryId = v.id,
                    title = "${v.title} (${v.docType})",
                    snippet = v.extractedText.ifBlank { v.summary },
                    updatedAt = v.createdAt
                )
            }

            hits.sortedByDescending { it.updatedAt }
        }
}

object BackupManager {

    suspend fun exportFullBackup(
        context: Context,
        db: PanDrawDatabase,
    ): BackupExportOutcome = withContext(Dispatchers.IO) {
        val folders = db.notebookDao().observeFoldersWithCount().first()
        val notebooks = db.notebookDao().observeNotebooksWithCount().first()
        val drawings = db.savedDrawingDao().observeAll().first()
        val pdfs = db.pdfDocumentDao().observeAll().first()
        val htmls = db.htmlDocumentDao().observeAll().first()
        val sessions = db.studySessionDao().observeAll().first()
        val versions = db.documentVersionDao().getAllRecent()

        val foldersArr = JSONArray().apply {
            folders.forEach { f ->
                put(JSONObject().apply {
                    put("id", f.id)
                    put("name", f.name)
                    put("colorArgb", f.colorArgb)
                    put("updatedAt", f.updatedAt)
                })
            }
        }

        val notebooksArr = JSONArray().apply {
            notebooks.forEach { nb ->
                val pages = db.notebookDao().getPagesForNotebook(nb.id)
                val pagesArr = JSONArray().apply {
                    pages.forEach { p ->
                        put(JSONObject().apply {
                            put("pageIndex", p.pageIndex)
                            put("canvasStyleName", p.canvasStyleName)
                            put("payloadJson", p.payloadJson)
                            put("updatedAt", p.updatedAt)
                        })
                    }
                }
                put(JSONObject().apply {
                    put("id", nb.id)
                    put("folderId", nb.folderId ?: JSONObject.NULL)
                    put("title", nb.title)
                    put("subject", nb.subject)
                    put("coverColorArgb", nb.coverColorArgb)
                    put("createdAt", nb.createdAt)
                    put("updatedAt", nb.updatedAt)
                    put("pages", pagesArr)
                })
            }
        }

        val drawingsArr = JSONArray().apply {
            drawings.forEach { d ->
                put(JSONObject().apply {
                    put("title", d.title)
                    put("createdAt", d.createdAt)
                    put("updatedAt", d.updatedAt)
                    put("canvasStyleName", d.canvasStyleName)
                    put("elementCount", d.elementCount)
                    put("payloadJson", d.payloadJson)
                })
            }
        }

        val pdfsArr = JSONArray().apply {
            pdfs.forEach { p ->
                put(JSONObject().apply {
                    put("title", p.title)
                    put("filePath", p.filePath)
                    put("pageCount", p.pageCount)
                    put("lastOpenedPage", p.lastOpenedPage)
                    put("annotationsMapJson", p.annotationsMapJson)
                    put("createdAt", p.createdAt)
                    put("updatedAt", p.updatedAt)
                })
            }
        }

        val sessionsArr = JSONArray().apply {
            sessions.forEach { s ->
                put(JSONObject().apply {
                    put("label", s.label)
                    put("durationMinutes", s.durationMinutes)
                    put("completedAt", s.completedAt)
                    put("dayKey", s.dayKey)
                })
            }
        }

        val versionsArr = JSONArray().apply {
            versions.forEach { v ->
                put(JSONObject().apply {
                    put("docType", v.docType)
                    put("docId", v.docId)
                    put("title", v.title)
                    put("summary", v.summary)
                    put("payloadJson", v.payloadJson)
                    put("extractedText", v.extractedText)
                    put("createdAt", v.createdAt)
                })
            }
        }

        val htmlsArr = JSONArray().apply {
            htmls.forEach { h ->
                put(JSONObject().apply {
                    put("title", h.title)
                    put("filePath", h.filePath)
                    put("lastScrollY", h.lastScrollY)
                    put("scrollPercent", h.scrollPercent.toDouble())
                    put("savedLocalStorageJson", h.savedLocalStorageJson)
                    put("savedDomStateJson", h.savedDomStateJson)
                    put("bookmarksJson", h.bookmarksJson)
                    put("notesText", h.notesText)
                    put("readerTheme", h.readerTheme)
                    put("zoomPercent", h.zoomPercent)
                    put("interactionCount", h.interactionCount)
                    put("createdAt", h.createdAt)
                    put("updatedAt", h.updatedAt)
                })
            }
        }

        val root = JSONObject().apply {
            put("app", "Atelier")
            put("schemaVersion", 6)
            put("exportedAt", System.currentTimeMillis())
            put("folders", foldersArr)
            put("notebooks", notebooksArr)
            put("drawings", drawingsArr)
            put("pdfs", pdfsArr)
            put("htmlDocuments", htmlsArr)
            put("studySessions", sessionsArr)
            put("documentVersions", versionsArr)
        }

        val jsonText = root.toString(2)
        val fileName = "atelier_backup_${System.currentTimeMillis()}.atelier.json"
        val outDir = File(context.cacheDir, "backups").apply { mkdirs() }
        val cacheFile = File(outDir, fileName)
        cacheFile.writeText(jsonText)

        var savedDownloads = false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            runCatching {
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                    put(MediaStore.Downloads.MIME_TYPE, "application/json")
                    put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/Atelier")
                }
                val uri = context.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                if (uri != null) {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(jsonText.toByteArray(Charsets.UTF_8))
                    }
                    savedDownloads = true
                }
            }
        }

        BackupExportOutcome(
            fileName = fileName,
            totalRecords = folders.size + notebooks.size + drawings.size + pdfs.size + htmls.size + sessions.size,
            cacheFile = cacheFile,
            savedToDownloads = savedDownloads
        )
    }

    suspend fun runScheduledAutoBackupIfDue(
        context: Context,
        db: PanDrawDatabase,
        settingsStore: ScreenInkSettingsStore,
        forceNow: Boolean = false,
    ): BackupExportOutcome? {
        val s = settingsStore.settings.value
        val freq = s.autoBackupFrequency
        if (!forceNow) {
            if (freq == AutoBackupFrequency.OFF) return null
            val elapsed = System.currentTimeMillis() - s.lastAutoBackupAt
            if (s.lastAutoBackupAt > 0L && elapsed < freq.intervalMs) return null
        }
        val outcome = exportFullBackup(context, db)
        withContext(Dispatchers.IO) {
            runCatching {
                val rollingDir = File(context.filesDir, "autobackups").apply { mkdirs() }
                val latestFile = File(rollingDir, "atelier_autobackup_latest.atelier.json")
                outcome.cacheFile.copyTo(latestFile, overwrite = true)
            }
        }
        settingsStore.setLastAutoBackupAt(System.currentTimeMillis())
        return outcome
    }

    suspend fun importBackupFromUri(
        context: Context,
        db: PanDrawDatabase,
        uri: Uri,
    ): BackupImportOutcome = withContext(Dispatchers.IO) {
        val raw = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            ?: throw IllegalStateException("Cannot read selected backup file")
        importBackupJson(db, raw)
    }

    suspend fun importBackupJson(
        db: PanDrawDatabase,
        rawJson: String,
    ): BackupImportOutcome = withContext(Dispatchers.IO) {
        val root = JSONObject(rawJson)
        val now = System.currentTimeMillis()
        val folderIdRemap = mutableMapOf<Long, Long>()

        val foldersArr = root.optJSONArray("folders") ?: JSONArray()
        var foldersCount = 0
        for (i in 0 until foldersArr.length()) {
            val f = foldersArr.getJSONObject(i)
            val oldId = f.optLong("id", -1L)
            val newId = db.notebookDao().upsertFolder(
                NotebookFolderEntity(
                    name = f.optString("name", "Restored Folder"),
                    colorArgb = f.optInt("colorArgb", 0xFF0B6E7A.toInt()),
                    createdAt = now,
                    updatedAt = f.optLong("updatedAt", now),
                )
            )
            if (oldId > 0L) folderIdRemap[oldId] = newId
            foldersCount++
        }

        val notebooksArr = root.optJSONArray("notebooks") ?: JSONArray()
        var notebooksCount = 0
        for (i in 0 until notebooksArr.length()) {
            val nb = notebooksArr.getJSONObject(i)
            val oldFolder = if (nb.isNull("folderId")) null else nb.optLong("folderId", -1L)
            val mappedFolder = oldFolder?.let { folderIdRemap[it] }
            val newNbId = db.notebookDao().upsertNotebook(
                NotebookEntity(
                    title = nb.optString("title", "Restored Notebook"),
                    subject = nb.optString("subject", ""),
                    coverColorArgb = nb.optInt("coverColorArgb", 0xFF0B6E7A.toInt()),
                    createdAt = nb.optLong("createdAt", now),
                    updatedAt = nb.optLong("updatedAt", now),
                    folderId = mappedFolder,
                )
            )
            val pagesArr = nb.optJSONArray("pages") ?: JSONArray()
            for (pIdx in 0 until pagesArr.length()) {
                val p = pagesArr.getJSONObject(pIdx)
                db.notebookDao().upsertPage(
                    NotebookPageEntity(
                        notebookId = newNbId,
                        pageIndex = p.optInt("pageIndex", pIdx),
                        canvasStyleName = p.optString("canvasStyleName", "PAPER"),
                        payloadJson = p.optString("payloadJson", "{}"),
                        updatedAt = p.optLong("updatedAt", now),
                    )
                )
            }
            notebooksCount++
        }

        val drawingsArr = root.optJSONArray("drawings") ?: JSONArray()
        var drawingsCount = 0
        for (i in 0 until drawingsArr.length()) {
            val d = drawingsArr.getJSONObject(i)
            db.savedDrawingDao().upsert(
                SavedDrawingEntity(
                    title = d.optString("title", "Restored Sketch"),
                    createdAt = d.optLong("createdAt", now),
                    updatedAt = d.optLong("updatedAt", now),
                    canvasStyleName = d.optString("canvasStyleName", "PAPER"),
                    elementCount = d.optInt("elementCount", 0),
                    thumbnailPath = null,
                    payloadJson = d.optString("payloadJson", "{}"),
                )
            )
            drawingsCount++
        }

        val sessionsArr = root.optJSONArray("studySessions") ?: JSONArray()
        var sessionsCount = 0
        for (i in 0 until sessionsArr.length()) {
            val s = sessionsArr.getJSONObject(i)
            db.studySessionDao().insert(
                StudySessionEntity(
                    label = s.optString("label", "Study"),
                    durationMinutes = s.optInt("durationMinutes", 25),
                    completedAt = s.optLong("completedAt", now),
                    dayKey = s.optString("dayKey", "2026-01-01"),
                )
            )
            sessionsCount++
        }

        val pdfsArr = root.optJSONArray("pdfs") ?: JSONArray()
        for (i in 0 until pdfsArr.length()) {
            val p = pdfsArr.getJSONObject(i)
            val path = p.optString("filePath", "")
            if (path.isNotBlank() && File(path).exists()) {
                db.pdfDocumentDao().upsert(
                    PdfDocumentEntity(
                        title = p.optString("title", "PDF"),
                        filePath = path,
                        pageCount = p.optInt("pageCount", 1),
                        lastOpenedPage = p.optInt("lastOpenedPage", 0),
                        annotationsMapJson = p.optString("annotationsMapJson", "{}"),
                        createdAt = p.optLong("createdAt", now),
                        updatedAt = p.optLong("updatedAt", now),
                    )
                )
            }
        }

        val htmlArr = root.optJSONArray("htmlDocuments") ?: JSONArray()
        for (i in 0 until htmlArr.length()) {
            val h = htmlArr.getJSONObject(i)
            val path = h.optString("filePath", "")
            if (path.isNotBlank() && File(path).exists()) {
                db.htmlDocumentDao().upsert(
                    HtmlDocumentEntity(
                        title = h.optString("title", "HTML App"),
                        filePath = path,
                        lastScrollY = h.optInt("lastScrollY", 0),
                        scrollPercent = h.optDouble("scrollPercent", 0.0).toFloat(),
                        savedLocalStorageJson = h.optString("savedLocalStorageJson", "{}"),
                        savedDomStateJson = h.optString("savedDomStateJson", "{}"),
                        bookmarksJson = h.optString("bookmarksJson", "[]"),
                        notesText = h.optString("notesText", ""),
                        readerTheme = h.optString("readerTheme", "DAY"),
                        zoomPercent = h.optInt("zoomPercent", 100),
                        interactionCount = h.optInt("interactionCount", 0),
                        createdAt = h.optLong("createdAt", now),
                        updatedAt = h.optLong("updatedAt", now),
                    )
                )
            }
        }

        val versionsArr = root.optJSONArray("documentVersions") ?: JSONArray()
        for (i in 0 until versionsArr.length()) {
            val v = versionsArr.getJSONObject(i)
            db.documentVersionDao().insert(
                DocumentVersionEntity(
                    docType = v.optString("docType", "whiteboard"),
                    docId = v.optLong("docId", 0L),
                    title = v.optString("title", "Snapshot"),
                    summary = v.optString("summary", ""),
                    payloadJson = v.optString("payloadJson", "{}"),
                    extractedText = v.optString("extractedText", ""),
                    createdAt = v.optLong("createdAt", now),
                )
            )
        }

        BackupImportOutcome(
            foldersRestored = foldersCount,
            notebooksRestored = notebooksCount,
            drawingsRestored = drawingsCount,
            studySessionsRestored = sessionsCount,
        )
    }
}
