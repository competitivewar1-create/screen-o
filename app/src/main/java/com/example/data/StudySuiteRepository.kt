package com.example.data

import android.content.Context
import android.net.Uri
import com.example.data.local.NotebookDao
import com.example.data.local.NotebookEntity
import com.example.data.local.NotebookPageEntity
import com.example.data.local.PdfDocumentDao
import com.example.data.local.PdfDocumentEntity
import com.example.data.local.StudySessionDao
import com.example.data.local.StudySessionEntity
import com.example.model.CanvasLayer
import com.example.model.CanvasStyle
import com.example.model.DrawingElement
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

interface StudySuiteRepository {
    // Notebooks
    val notebooks: Flow<List<NotebookSummary>>
    suspend fun getNotebook(id: Long): NotebookEntity?
    suspend fun createNotebook(title: String, subject: String, coverColorArgb: Int, defaultStyle: CanvasStyle): Long
    suspend fun renameNotebook(id: Long, title: String, subject: String, coverColorArgb: Int)
    suspend fun deleteNotebook(id: Long)
    suspend fun getPagesForNotebook(notebookId: Long): List<NotebookPageData>
    suspend fun addPageToNotebook(notebookId: Long, canvasStyle: CanvasStyle): NotebookPageData
    suspend fun deletePageFromNotebook(notebookId: Long, pageId: Long)
    suspend fun saveNotebookPage(page: NotebookPageData)

    // PDF Studio
    val pdfDocuments: Flow<List<PdfDocumentSummary>>
    suspend fun importPdf(uri: Uri): PdfDocumentEntity?
    suspend fun getPdfDocument(id: Long): PdfDocumentEntity?
    suspend fun savePdfAnnotations(
        id: Long,
        lastOpenedPage: Int,
        annotationsByPage: Map<Int, List<DrawingElement>>,
    )
    suspend fun deletePdf(id: Long)
    suspend fun exportAnnotatedPdf(
        title: String,
        sourceFilePath: String,
        annotationsByPage: Map<Int, List<DrawingElement>>,
        saveToDownloads: Boolean,
    ): PdfExportResult?

    // Study Timer Sessions
    val studySessions: Flow<List<StudySessionRecord>>
    suspend fun recordStudySession(label: String, durationMinutes: Int, completedAt: Long, dayKey: String)
}

class LocalStudySuiteRepository(
    private val context: Context,
    private val notebookDao: NotebookDao,
    private val pdfDao: PdfDocumentDao,
    private val studyDao: StudySessionDao,
) : StudySuiteRepository {

    override val notebooks: Flow<List<NotebookSummary>> =
        notebookDao.observeNotebooksWithCount().map { rows ->
            rows.map { row ->
                NotebookSummary(
                    id = row.id,
                    title = row.title,
                    subject = row.subject,
                    coverColorArgb = row.coverColorArgb,
                    pageCount = row.pageCount,
                    updatedAt = row.updatedAt
                )
            }
        }

    override suspend fun getNotebook(id: Long): NotebookEntity? = withContext(Dispatchers.IO) {
        notebookDao.getNotebookById(id)
    }

    override suspend fun createNotebook(
        title: String,
        subject: String,
        coverColorArgb: Int,
        defaultStyle: CanvasStyle,
    ): Long = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val id = notebookDao.upsertNotebook(
            NotebookEntity(
                title = title.trim().ifBlank { "Untitled Notebook" },
                subject = subject.trim().ifBlank { "General Notes" },
                coverColorArgb = coverColorArgb,
                createdAt = now,
                updatedAt = now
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

    override val pdfDocuments: Flow<List<PdfDocumentSummary>> = pdfDao.observeAll().map { entities ->
        entities.map { entity ->
            PdfDocumentSummary(
                id = entity.id,
                title = entity.title,
                filePath = entity.filePath,
                pageCount = entity.pageCount,
                lastOpenedPage = entity.lastOpenedPage,
                updatedAt = entity.updatedAt
            )
        }
    }

    override suspend fun importPdf(uri: Uri): PdfDocumentEntity? = withContext(Dispatchers.IO) {
        val imported = PdfUtils.copyPdfToInternalStorage(context, uri) ?: return@withContext null
        val now = System.currentTimeMillis()
        val id = pdfDao.upsert(
            PdfDocumentEntity(
                title = imported.title,
                filePath = imported.localPath,
                pageCount = imported.pageCount,
                lastOpenedPage = 0,
                annotationsMapJson = "{}",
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
        val encoded = DrawingSerializer.encodePdfAnnotations(annotationsByPage)
        pdfDao.updateAnnotations(
            id = id,
            pageIndex = lastOpenedPage,
            annotationsJson = encoded,
            updatedAt = System.currentTimeMillis()
        )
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
    ): PdfExportResult? {
        return PdfUtils.exportAnnotatedPdf(
            context = context,
            title = title,
            sourceFilePath = sourceFilePath,
            annotationsByPage = annotationsByPage,
            saveToDownloads = saveToDownloads
        )
    }

    override val studySessions: Flow<List<StudySessionRecord>> = studyDao.observeAll().map { entities ->
        entities.map { entity ->
            StudySessionRecord(
                id = entity.id,
                label = entity.label,
                durationMinutes = entity.durationMinutes,
                completedAt = entity.completedAt,
                dayKey = entity.dayKey
            )
        }
    }

    override suspend fun recordStudySession(
        label: String,
        durationMinutes: Int,
        completedAt: Long,
        dayKey: String,
    ) {
        withContext(Dispatchers.IO) {
            studyDao.insert(
                StudySessionEntity(
                    label = label.trim().ifBlank { "Focus Session" },
                    durationMinutes = durationMinutes.coerceAtLeast(1),
                    completedAt = completedAt,
                    dayKey = dayKey
                )
            )
        }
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
