package com.example.data

import android.content.Context
import android.net.Uri
import com.example.data.local.NotebookDao
import com.example.data.local.NotebookEntity
import com.example.data.local.NotebookFolderEntity
import com.example.data.local.NotebookPageEntity
import com.example.data.local.PanDrawDatabase
import com.example.data.local.PdfDocumentDao
import com.example.data.local.PdfDocumentEntity
import com.example.data.local.SavedDrawingDao
import com.example.data.local.StudySessionDao
import com.example.data.local.StudySessionEntity
import com.example.model.CanvasLayer
import com.example.model.CanvasStyle
import com.example.model.DrawingElement
import com.example.model.NotebookFolderSummary
import com.example.model.NotebookPageData
import com.example.model.NotebookSummary
import com.example.model.PdfDocumentSummary
import com.example.model.StudySessionRecord
import com.example.util.PdfExportResult
import com.example.util.PdfUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File

data class WorkspaceStorageStats(
    val totalBytes: Long = 0L,
    val pdfsBytes: Long = 0L,
    val capturesBytes: Long = 0L,
    val canvasAssetsBytes: Long = 0L,
    val databaseBytes: Long = 0L,
)

interface StudySuiteRepository {
    // Folders & Notebooks
    val folders: Flow<List<NotebookFolderSummary>>
    val notebooks: Flow<List<NotebookSummary>>
    suspend fun createFolder(name: String, colorArgb: Int): Long
    suspend fun renameFolder(folderId: Long, name: String) {}
    suspend fun deleteFolder(folderId: Long)
    suspend fun moveNotebookToFolder(notebookId: Long, folderId: Long?)
    suspend fun toggleFavoriteNotebook(notebookId: Long) {}
    suspend fun getNotebook(id: Long): NotebookEntity?
    suspend fun createNotebook(
        title: String,
        subject: String,
        coverColorArgb: Int,
        defaultStyle: CanvasStyle,
        folderId: Long? = null,
    ): Long
    suspend fun duplicateNotebook(notebookId: Long): Long? = null
    suspend fun renameNotebook(id: Long, title: String, subject: String, coverColorArgb: Int)
    suspend fun deleteNotebook(id: Long)
    suspend fun getPagesForNotebook(notebookId: Long): List<NotebookPageData>
    suspend fun addPageToNotebook(notebookId: Long, canvasStyle: CanvasStyle): NotebookPageData
    suspend fun duplicatePageInNotebook(notebookId: Long, pageId: Long): NotebookPageData? = null
    suspend fun reorderPagesInNotebook(notebookId: Long, orderedPageIds: List<Long>) {}
    suspend fun deletePageFromNotebook(notebookId: Long, pageId: Long)
    suspend fun saveNotebookPage(page: NotebookPageData)
    suspend fun exportNotebookAsPdf(
        title: String,
        pages: List<NotebookPageData>,
        saveToDownloads: Boolean,
    ): PdfExportResult?
    suspend fun exportFolderAsPdf(
        folderId: Long,
        folderName: String,
        saveToDownloads: Boolean = true,
    ): PdfExportResult? = null

    // PDF Studio
    val pdfDocuments: Flow<List<PdfDocumentSummary>>
    suspend fun importPdf(uri: Uri): PdfDocumentEntity?
    suspend fun getPdfDocument(id: Long): PdfDocumentEntity?
    suspend fun savePdfAnnotations(
        id: Long,
        lastOpenedPage: Int,
        annotationsByPage: Map<Int, List<DrawingElement>>,
    )
    suspend fun renamePdf(id: Long, title: String) {}
    suspend fun movePdfToFolder(id: Long, folderId: Long?) {}
    suspend fun toggleFavoritePdf(id: Long) {}
    suspend fun deletePdf(id: Long)
    suspend fun exportAnnotatedPdf(
        title: String,
        sourceFilePath: String,
        annotationsByPage: Map<Int, List<DrawingElement>>,
        saveToDownloads: Boolean,
    ): PdfExportResult?
    suspend fun reorderPdfPages(id: Long, newOrderZeroBased: List<Int>): PdfDocumentEntity? = null
    suspend fun mergePdfDocuments(firstId: Long, secondId: Long, newTitle: String): PdfDocumentEntity? = null
    suspend fun splitPdfDocument(id: Long, startOneBased: Int, endOneBased: Int, newTitle: String): PdfDocumentEntity? = null

    // Study Timer Sessions
    val studySessions: Flow<List<StudySessionRecord>>
    suspend fun recordStudySession(label: String, durationMinutes: Int, completedAt: Long, dayKey: String)

    // Storage Diagnostics
    suspend fun calculateStorageStats(): WorkspaceStorageStats = WorkspaceStorageStats()
}

class LocalStudySuiteRepository(
    private val context: Context,
    private val notebookDao: NotebookDao,
    private val pdfDao: PdfDocumentDao,
    private val studyDao: StudySessionDao,
    private val drawingDao: SavedDrawingDao? = null,
) : StudySuiteRepository {

    override val folders: Flow<List<NotebookFolderSummary>> =
        notebookDao.observeFoldersWithCount().map { rows ->
            rows.map { row ->
                NotebookFolderSummary(
                    id = row.id,
                    name = row.name,
                    colorArgb = row.colorArgb,
                    notebookCount = row.notebookCount,
                    updatedAt = row.updatedAt
                )
            }
        }

    override val notebooks: Flow<List<NotebookSummary>> =
        notebookDao.observeNotebooksWithCount().map { rows ->
            rows.map { row ->
                NotebookSummary(
                    id = row.id,
                    folderId = row.folderId,
                    title = row.title,
                    subject = row.subject,
                    coverColorArgb = row.coverColorArgb,
                    pageCount = row.pageCount,
                    updatedAt = row.updatedAt,
                    isFavorite = row.isFavorite
                )
            }
        }

    override suspend fun createFolder(name: String, colorArgb: Int): Long = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        notebookDao.upsertFolder(
            NotebookFolderEntity(
                name = name.trim().ifBlank { "Folder" },
                colorArgb = colorArgb,
                createdAt = now,
                updatedAt = now
            )
        )
    }

    override suspend fun renameFolder(folderId: Long, name: String) = withContext(Dispatchers.IO) {
        val clean = name.trim().ifBlank { return@withContext }
        notebookDao.renameFolder(folderId, clean, System.currentTimeMillis())
    }

    override suspend fun deleteFolder(folderId: Long) = withContext(Dispatchers.IO) {
        notebookDao.clearFolderFromNotebooks(folderId)
        pdfDao.clearFolderFromPdfs(folderId)
        runCatching {
            val sDao = drawingDao ?: PanDrawDatabase.getInstance(context).savedDrawingDao()
            sDao.clearFolderFromDrawings(folderId)
        }
        notebookDao.deleteFolderById(folderId)
    }

    override suspend fun moveNotebookToFolder(notebookId: Long, folderId: Long?) =
        withContext(Dispatchers.IO) {
            notebookDao.moveNotebookToFolder(notebookId, folderId, System.currentTimeMillis())
        }

    override suspend fun toggleFavoriteNotebook(notebookId: Long) = withContext(Dispatchers.IO) {
        val existing = notebookDao.getNotebookById(notebookId) ?: return@withContext
        notebookDao.setNotebookFavorite(notebookId, !existing.isFavorite, System.currentTimeMillis())
    }

    override suspend fun getNotebook(id: Long): NotebookEntity? = withContext(Dispatchers.IO) {
        notebookDao.getNotebookById(id)
    }

    override suspend fun createNotebook(
        title: String,
        subject: String,
        coverColorArgb: Int,
        defaultStyle: CanvasStyle,
        folderId: Long?,
    ): Long = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val id = notebookDao.upsertNotebook(
            NotebookEntity(
                title = title.trim().ifBlank { "Untitled Notebook" },
                subject = subject.trim().ifBlank { "General Notes" },
                coverColorArgb = coverColorArgb,
                createdAt = now,
                updatedAt = now,
                folderId = folderId
            )
        )
        val initialPayload = DrawingSerializer.encode(
            canvasStyle = defaultStyle,
            layers = listOf(CanvasLayer(id = 1L, name = "Page Notes")),
            activeLayerId = 1L,
            elements = emptyList(),
            photoPath = null,
            photoOpacity = 1f
        )
        notebookDao.upsertPage(
            NotebookPageEntity(
                notebookId = id,
                pageIndex = 0,
                canvasStyleName = defaultStyle.name,
                payloadJson = initialPayload,
                updatedAt = now
            )
        )
        id
    }

    override suspend fun renameNotebook(
        id: Long,
        title: String,
        subject: String,
        coverColorArgb: Int,
    ) = withContext(Dispatchers.IO) {
        notebookDao.updateNotebookMeta(
            id = id,
            title = title.trim().ifBlank { "Untitled Notebook" },
            subject = subject.trim().ifBlank { "General Notes" },
            coverColorArgb = coverColorArgb,
            updatedAt = System.currentTimeMillis()
        )
    }

    override suspend fun deleteNotebook(id: Long) = withContext(Dispatchers.IO) {
        notebookDao.deleteNotebookById(id)
    }

    override suspend fun getPagesForNotebook(notebookId: Long): List<NotebookPageData> =
        withContext(Dispatchers.IO) {
            notebookDao.getPagesForNotebook(notebookId).map { it.toDomain() }
        }

    override suspend fun addPageToNotebook(
        notebookId: Long,
        canvasStyle: CanvasStyle,
    ): NotebookPageData = withContext(Dispatchers.IO) {
        val existing = notebookDao.getPagesForNotebook(notebookId)
        val nextIndex = existing.size
        val now = System.currentTimeMillis()
        val emptyPayload = DrawingSerializer.encode(
            canvasStyle = canvasStyle,
            layers = listOf(CanvasLayer(id = 1L, name = "Page Notes")),
            activeLayerId = 1L,
            elements = emptyList(),
            photoPath = null,
            photoOpacity = 1f
        )
        val pageId = notebookDao.upsertPage(
            NotebookPageEntity(
                notebookId = notebookId,
                pageIndex = nextIndex,
                canvasStyleName = canvasStyle.name,
                payloadJson = emptyPayload,
                updatedAt = now
            )
        )
        notebookDao.touchNotebook(notebookId, now)
        NotebookPageData(
            id = pageId,
            notebookId = notebookId,
            pageIndex = nextIndex,
            canvasStyle = canvasStyle,
            payloadJson = emptyPayload,
            updatedAt = now
        )
    }

    override suspend fun duplicateNotebook(notebookId: Long): Long? = withContext(Dispatchers.IO) {
        val original = notebookDao.getNotebookById(notebookId) ?: return@withContext null
        val origPages = notebookDao.getPagesForNotebook(notebookId)
        val now = System.currentTimeMillis()
        val newId = notebookDao.upsertNotebook(
            original.copy(
                id = 0L,
                title = "${original.title} (Copy)",
                createdAt = now,
                updatedAt = now
            )
        )
        origPages.forEachIndexed { idx, p ->
            notebookDao.upsertPage(
                p.copy(
                    id = 0L,
                    notebookId = newId,
                    pageIndex = idx,
                    updatedAt = now
                )
            )
        }
        newId
    }

    override suspend fun deletePageFromNotebook(notebookId: Long, pageId: Long) =
        withContext(Dispatchers.IO) {
            val pages = notebookDao.getPagesForNotebook(notebookId)
            if (pages.size <= 1) return@withContext
            notebookDao.deletePageById(pageId)
            val remaining = notebookDao.getPagesForNotebook(notebookId)
            remaining.forEachIndexed { idx, p ->
                if (p.pageIndex != idx) {
                    notebookDao.updatePageIndex(p.id, idx)
                }
            }
            notebookDao.touchNotebook(notebookId, System.currentTimeMillis())
        }

    override suspend fun duplicatePageInNotebook(notebookId: Long, pageId: Long): NotebookPageData? =
        withContext(Dispatchers.IO) {
            val pages = notebookDao.getPagesForNotebook(notebookId)
            val targetIdx = pages.indexOfFirst { it.id == pageId }
            if (targetIdx < 0) return@withContext null
            val target = pages[targetIdx]
            val now = System.currentTimeMillis()
            val insertIdx = targetIdx + 1
            for (i in insertIdx until pages.size) {
                notebookDao.updatePageIndex(pages[i].id, i + 1)
            }
            val newId = notebookDao.upsertPage(
                NotebookPageEntity(
                    notebookId = notebookId,
                    pageIndex = insertIdx,
                    canvasStyleName = target.canvasStyleName,
                    payloadJson = target.payloadJson,
                    updatedAt = now
                )
            )
            notebookDao.touchNotebook(notebookId, now)
            NotebookPageData(
                id = newId,
                notebookId = notebookId,
                pageIndex = insertIdx,
                canvasStyle = runCatching { CanvasStyle.valueOf(target.canvasStyleName) }.getOrDefault(CanvasStyle.RULED),
                payloadJson = target.payloadJson,
                updatedAt = now
            )
        }

    override suspend fun reorderPagesInNotebook(notebookId: Long, orderedPageIds: List<Long>) =
        withContext(Dispatchers.IO) {
            orderedPageIds.forEachIndexed { idx, pageId ->
                notebookDao.updatePageIndex(pageId, idx)
            }
            notebookDao.touchNotebook(notebookId, System.currentTimeMillis())
        }

    override suspend fun saveNotebookPage(page: NotebookPageData) = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        notebookDao.upsertPage(
            NotebookPageEntity(
                id = page.id,
                notebookId = page.notebookId,
                pageIndex = page.pageIndex,
                canvasStyleName = page.canvasStyle.name,
                payloadJson = page.payloadJson,
                updatedAt = now
            )
        )
        notebookDao.touchNotebook(page.notebookId, now)
    }

    override suspend fun exportNotebookAsPdf(
        title: String,
        pages: List<NotebookPageData>,
        saveToDownloads: Boolean,
    ): PdfExportResult? = PdfUtils.exportNotebookAsPdf(
        context = context,
        title = title,
        pages = pages,
        saveToDownloads = saveToDownloads
    )

    override suspend fun exportFolderAsPdf(
        folderId: Long,
        folderName: String,
        saveToDownloads: Boolean,
    ): PdfExportResult? = withContext(Dispatchers.IO) {
        val folderNotebooks = notebookDao.getNotebooksInFolder(folderId)
        val notebooksWithPages = folderNotebooks.map { nb ->
            nb.title to notebookDao.getPagesForNotebook(nb.id).map { it.toDomain() }
        }.filter { it.second.isNotEmpty() }
        if (notebooksWithPages.isEmpty()) return@withContext null
        PdfUtils.exportFolderAsPdf(
            context = context,
            folderName = folderName,
            notebooksWithPages = notebooksWithPages,
            saveToDownloads = saveToDownloads
        )
    }

    override val pdfDocuments: Flow<List<PdfDocumentSummary>> =
        pdfDao.observeAll().map { list ->
            list.map { e ->
                PdfDocumentSummary(
                    id = e.id,
                    title = e.title,
                    filePath = e.filePath,
                    pageCount = e.pageCount,
                    lastOpenedPage = e.lastOpenedPage,
                    updatedAt = e.updatedAt,
                    folderId = e.folderId,
                    isFavorite = e.isFavorite
                )
            }
        }

    override suspend fun importPdf(uri: Uri): PdfDocumentEntity? = withContext(Dispatchers.IO) {
        val result = PdfUtils.copyPdfToInternalStorage(context, uri) ?: return@withContext null
        val now = System.currentTimeMillis()
        val id = pdfDao.upsert(
            PdfDocumentEntity(
                title = result.title,
                filePath = result.localPath,
                pageCount = result.pageCount,
                lastOpenedPage = 0,
                annotationsMapJson = "",
                createdAt = now,
                updatedAt = now
            )
        )
        pdfDao.getById(id)
    }

    override suspend fun getPdfDocument(id: Long): PdfDocumentEntity? = withContext(Dispatchers.IO) {
        pdfDao.getById(id)
    }

    override suspend fun savePdfAnnotations(
        id: Long,
        lastOpenedPage: Int,
        annotationsByPage: Map<Int, List<DrawingElement>>,
    ) = withContext(Dispatchers.IO) {
        val json = DrawingSerializer.encodePdfAnnotations(annotationsByPage)
        pdfDao.updateAnnotations(
            id = id,
            pageIndex = lastOpenedPage,
            annotationsJson = json,
            updatedAt = System.currentTimeMillis()
        )
    }

    override suspend fun renamePdf(id: Long, title: String) = withContext(Dispatchers.IO) {
        val clean = title.trim().ifBlank { return@withContext }
        pdfDao.renamePdf(id, clean, System.currentTimeMillis())
    }

    override suspend fun movePdfToFolder(id: Long, folderId: Long?) = withContext(Dispatchers.IO) {
        pdfDao.moveToFolder(id, folderId, System.currentTimeMillis())
    }

    override suspend fun toggleFavoritePdf(id: Long) = withContext(Dispatchers.IO) {
        val existing = pdfDao.getById(id) ?: return@withContext
        pdfDao.setFavorite(id, !existing.isFavorite, System.currentTimeMillis())
    }

    override suspend fun deletePdf(id: Long) = withContext(Dispatchers.IO) {
        val existing = pdfDao.getById(id)
        existing?.filePath?.let { path ->
            runCatching { File(path).delete() }
        }
        pdfDao.deleteById(id)
    }

    override suspend fun exportAnnotatedPdf(
        title: String,
        sourceFilePath: String,
        annotationsByPage: Map<Int, List<DrawingElement>>,
        saveToDownloads: Boolean,
    ): PdfExportResult? = PdfUtils.exportAnnotatedPdf(
        context = context,
        title = title,
        sourceFilePath = sourceFilePath,
        annotationsByPage = annotationsByPage,
        saveToDownloads = saveToDownloads
    )

    override suspend fun reorderPdfPages(
        id: Long,
        newOrderZeroBased: List<Int>,
    ): PdfDocumentEntity? = withContext(Dispatchers.IO) {
        val doc = pdfDao.getById(id) ?: return@withContext null
        val ok = PdfUtils.reorderPdfPages(doc.filePath, newOrderZeroBased)
        if (!ok) return@withContext null
        val oldAnnots = DrawingSerializer.decodePdfAnnotations(doc.annotationsMapJson)
        val remapped = newOrderZeroBased.mapIndexedNotNull { newIdx, oldIdx ->
            val list = oldAnnots[oldIdx] ?: return@mapIndexedNotNull null
            newIdx to list
        }.toMap()
        val updated = doc.copy(
            pageCount = newOrderZeroBased.size,
            lastOpenedPage = 0,
            annotationsMapJson = DrawingSerializer.encodePdfAnnotations(remapped),
            updatedAt = System.currentTimeMillis()
        )
        pdfDao.upsert(updated)
        updated
    }

    override suspend fun mergePdfDocuments(
        firstId: Long,
        secondId: Long,
        newTitle: String,
    ): PdfDocumentEntity? = withContext(Dispatchers.IO) {
        val first = pdfDao.getById(firstId) ?: return@withContext null
        val second = pdfDao.getById(secondId) ?: return@withContext null
        val merged = PdfUtils.mergeTwoPdfs(context, newTitle, first.filePath, second.filePath)
            ?: return@withContext null
        val annA = DrawingSerializer.decodePdfAnnotations(first.annotationsMapJson)
        val annB = DrawingSerializer.decodePdfAnnotations(second.annotationsMapJson)
        val combinedAnn = mutableMapOf<Int, List<DrawingElement>>()
        annA.forEach { (k, v) -> combinedAnn[k] = v }
        annB.forEach { (k, v) -> combinedAnn[first.pageCount + k] = v }
        val now = System.currentTimeMillis()
        val newId = pdfDao.upsert(
            PdfDocumentEntity(
                title = merged.title,
                filePath = merged.localPath,
                pageCount = merged.pageCount,
                lastOpenedPage = 0,
                annotationsMapJson = DrawingSerializer.encodePdfAnnotations(combinedAnn),
                createdAt = now,
                updatedAt = now
            )
        )
        pdfDao.getById(newId)
    }

    override suspend fun splitPdfDocument(
        id: Long,
        startOneBased: Int,
        endOneBased: Int,
        newTitle: String,
    ): PdfDocumentEntity? = withContext(Dispatchers.IO) {
        val doc = pdfDao.getById(id) ?: return@withContext null
        val split = PdfUtils.splitPdfPageRange(context, newTitle, doc.filePath, startOneBased, endOneBased)
            ?: return@withContext null
        val oldAnnots = DrawingSerializer.decodePdfAnnotations(doc.annotationsMapJson)
        val startIdx = (startOneBased - 1).coerceIn(0, (doc.pageCount - 1).coerceAtLeast(0))
        val endIdx = (endOneBased - 1).coerceIn(startIdx, (doc.pageCount - 1).coerceAtLeast(0))
        val remapped = (startIdx..endIdx).mapIndexedNotNull { newIdx, oldIdx ->
            val list = oldAnnots[oldIdx] ?: return@mapIndexedNotNull null
            newIdx to list
        }.toMap()
        val now = System.currentTimeMillis()
        val newId = pdfDao.upsert(
            PdfDocumentEntity(
                title = split.title,
                filePath = split.localPath,
                pageCount = split.pageCount,
                lastOpenedPage = 0,
                annotationsMapJson = DrawingSerializer.encodePdfAnnotations(remapped),
                createdAt = now,
                updatedAt = now
            )
        )
        pdfDao.getById(newId)
    }

    override val studySessions: Flow<List<StudySessionRecord>> =
        studyDao.observeAll().map { list ->
            list.map { e ->
                StudySessionRecord(
                    id = e.id,
                    label = e.label,
                    durationMinutes = e.durationMinutes,
                    completedAt = e.completedAt,
                    dayKey = e.dayKey
                )
            }
        }

    override suspend fun recordStudySession(
        label: String,
        durationMinutes: Int,
        completedAt: Long,
        dayKey: String,
    ) = withContext(Dispatchers.IO) {
        studyDao.insert(
            StudySessionEntity(
                label = label.trim().ifBlank { "Focus Session" },
                durationMinutes = durationMinutes.coerceAtLeast(1),
                completedAt = completedAt,
                dayKey = dayKey
            )
        )
        Unit
    }

    override suspend fun calculateStorageStats(): WorkspaceStorageStats = withContext(Dispatchers.IO) {
        fun dirSize(dir: File): Long {
            if (!dir.exists()) return 0L
            return dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
        }
        val pdfs = dirSize(File(context.filesDir, "pdfs"))
        val captures = dirSize(File(context.filesDir, "captures")) + dirSize(File(context.filesDir, "recordings"))
        val assets = dirSize(File(context.filesDir, "thumbnails")) +
            dirSize(File(context.filesDir, "overlay_photos")) +
            dirSize(File(context.filesDir, "canvas_images"))
        val dbDir = context.getDatabasePath(PanDrawDatabase.DB_NAME).parentFile
        val dbBytes = dbDir?.listFiles()
            ?.filter { it.name.startsWith(PanDrawDatabase.DB_NAME) || it.name.startsWith("pandraw_history.db") }
            ?.sumOf { it.length() } ?: 0L
        val total = pdfs + captures + assets + dbBytes
        WorkspaceStorageStats(
            totalBytes = total,
            pdfsBytes = pdfs,
            capturesBytes = captures,
            canvasAssetsBytes = assets,
            databaseBytes = dbBytes
        )
    }

    private fun NotebookPageEntity.toDomain(): NotebookPageData = NotebookPageData(
        id = id,
        notebookId = notebookId,
        pageIndex = pageIndex,
        canvasStyle = runCatching { CanvasStyle.valueOf(canvasStyleName) }.getOrDefault(CanvasStyle.RULED),
        payloadJson = payloadJson,
        updatedAt = updatedAt
    )
}
