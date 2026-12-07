package com.example

import android.net.Uri
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.IntSize
import com.example.data.DrawingSerializer
import com.example.data.SerializedWhiteboardDraft
import com.example.data.StudySuiteRepository
import com.example.data.local.NotebookEntity
import com.example.data.local.PdfDocumentEntity
import com.example.model.CanvasLayer
import com.example.model.CanvasStyle
import com.example.model.DrawingElement
import com.example.model.DrawingTool
import com.example.model.NotebookPageData
import com.example.model.NotebookSummary
import com.example.model.PdfDocumentSummary
import com.example.model.ShapeType
import com.example.model.StudySessionRecord
import com.example.model.TimerPhase
import com.example.util.PdfExportResult
import com.example.viewmodel.NotebookViewModel
import com.example.viewmodel.PdfStudioViewModel
import com.example.viewmodel.StudyTimerViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class StudySuiteTests {

    private val testDispatcher = UnconfinedTestDispatcher()

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun serializer_roundTripsWhiteboardDraftWithUndoRedo() {
        val stroke1 = DrawingElement.InkStroke(
            id = 1L,
            layerId = 1L,
            points = listOf(Offset(0f, 0f), Offset(50f, 80f)),
            colorArgb = Color.White.toArgb(),
            strokeWidth = 6f,
            alpha = 1f
        )
        val shape1 = DrawingElement.ShapeElement(
            id = 2L,
            layerId = 1L,
            shapeType = ShapeType.ARROW,
            start = Offset(10f, 10f),
            end = Offset(90f, 40f),
            colorArgb = Color.Cyan.toArgb(),
            strokeWidth = 4f
        )
        val draft = SerializedWhiteboardDraft(
            drawingId = 42L,
            title = "Geometry Review",
            canvasStyle = CanvasStyle.RULED,
            layers = listOf(CanvasLayer(1L, "Notes"), CanvasLayer(2L, "Overlay")),
            activeLayerId = 2L,
            elements = listOf(stroke1),
            undoStack = listOf(emptyList()),
            redoStack = listOf(listOf(stroke1, shape1)),
            photoPath = "/tmp/sample.png",
            photoOpacity = 0.7f,
            updatedAt = 1_700_000_000_000L
        )

        val encoded = DrawingSerializer.encodeDraft(draft)
        val decoded = DrawingSerializer.decodeDraft(encoded)

        assertNotNull(decoded)
        assertEquals(42L, decoded!!.drawingId)
        assertEquals("Geometry Review", decoded.title)
        assertEquals(CanvasStyle.RULED, decoded.canvasStyle)
        assertEquals(2, decoded.layers.size)
        assertEquals(2L, decoded.activeLayerId)
        assertEquals(1, decoded.elements.size)
        assertEquals(1, decoded.undoStack.size)
        assertEquals(1, decoded.redoStack.size)
        assertEquals(2, decoded.redoStack.first().size)
        assertEquals("/tmp/sample.png", decoded.photoPath)
        assertEquals(0.7f, decoded.photoOpacity, 0.001f)
    }

    @Test
    fun serializer_roundTripsPdfAnnotationsMap() {
        val page0Text = DrawingElement.TextElement(
            id = 10L,
            layerId = 1L,
            text = "Key theorem",
            position = Offset(120f, -80f),
            fontSizeWorld = 28f,
            colorArgb = Color.Red.toArgb(),
            hasBackdrop = true
        )
        val page3Ink = DrawingElement.InkStroke(
            id = 11L,
            layerId = 1L,
            points = listOf(Offset(0f, 0f), Offset(40f, 0f)),
            colorArgb = Color.Yellow.toArgb(),
            strokeWidth = 24f,
            alpha = 0.35f,
            isHighlighter = true
        )
        val map = mapOf(0 to listOf(page0Text), 3 to listOf(page3Ink))

        val json = DrawingSerializer.encodePdfAnnotations(map)
        val restored = DrawingSerializer.decodePdfAnnotations(json)

        assertEquals(2, restored.size)
        assertEquals("Key theorem", (restored[0]!!.single() as DrawingElement.TextElement).text)
        assertTrue((restored[3]!!.single() as DrawingElement.InkStroke).isHighlighter)
    }

    @Test
    fun pdfStudioViewModel_drawingTextUndoRedoAndLockedAspectShape() {
        val vm = PdfStudioViewModel()
        vm.onViewportSized(IntSize(1200, 1600))

        // Locked 1:1 rectangle
        vm.selectShape(ShapeType.RECTANGLE)
        vm.toggleShapeAspectLocked()
        vm.startStrokeOrErase(Offset(0f, 0f))
        vm.updateStrokeBatch(listOf(Offset(100f, 40f)))
        vm.finishStrokeOrErase()

        val shape = vm.uiState.value.currentElements.single() as DrawingElement.ShapeElement
        assertEquals(100f, shape.end.x - shape.start.x, 0.01f)
        assertEquals(100f, shape.end.y - shape.start.y, 0.01f)

        // Add text annotation
        vm.selectTool(DrawingTool.TEXT)
        vm.openTextDraftAt(Offset(200f, 200f))
        vm.commitTextDraft("Exam Question 4", 32f, true)
        assertEquals(2, vm.uiState.value.currentElements.size)

        // Undo & Redo
        vm.undo()
        assertEquals(1, vm.uiState.value.currentElements.size)
        assertTrue(vm.uiState.value.canRedo)
        vm.redo()
        assertEquals(2, vm.uiState.value.currentElements.size)

        // Clear current page + undo clear
        vm.clearCurrentPage()
        assertEquals(0, vm.uiState.value.currentElements.size)
        vm.undo()
        assertEquals(2, vm.uiState.value.currentElements.size)
    }

    @Test
    fun notebookViewModel_drawErasePagesAndBackgroundSwitch() {
        val repo = FakeStudySuiteRepository()
        val vm = NotebookViewModel(repo)
        vm.onViewportSized(IntSize(1200, 1600))

        var createdId = -1L
        vm.createNotebook(
            title = "Physics 101",
            subject = "Mechanics",
            coverColorArgb = Color.Blue.toArgb(),
            defaultStyle = CanvasStyle.RULED
        ) { createdId = it }

        assertTrue(createdId > 0L)
        assertEquals("Physics 101", vm.uiState.value.title)
        assertEquals(1, vm.uiState.value.pages.size)

        // Draw a stroke on page 1
        vm.startStrokeOrErase(Offset(0f, 0f))
        vm.updateStrokeBatch(listOf(Offset(80f, 80f)))
        vm.finishStrokeOrErase()
        assertEquals(1, vm.uiState.value.elements.size)

        // Add a second page & switch back to page 1 preserving stroke
        vm.addPage()
        assertEquals(2, vm.uiState.value.pages.size)
        assertEquals(1, vm.uiState.value.activePageIndex)
        assertEquals(0, vm.uiState.value.elements.size)

        vm.selectPage(0)
        assertEquals(0, vm.uiState.value.activePageIndex)
        assertEquals(1, vm.uiState.value.elements.size)

        // Switch background to Dark Slate and verify ink flips from InkBlack to ChalkWhite if InkBlack
        vm.changePageBackground(CanvasStyle.DARK_BOARD)
        assertEquals(CanvasStyle.DARK_BOARD, vm.uiState.value.canvasStyle)

        // Stylus eraser removes the stroke
        vm.stylusEraseStart(Offset(40f, 40f))
        vm.stylusEraseFinish()
        assertEquals(0, vm.uiState.value.elements.size)
        assertTrue(vm.uiState.value.canUndo)
    }

    @Test
    fun studyTimerViewModel_backgroundClockAdvance_completesFocusAndRecordsSession() {
        var nowMs = 1_700_000_000_000L
        val repo = FakeStudySuiteRepository()
        val vm = StudyTimerViewModel(
            repository = repo,
            prefs = null,
            clockMillis = { nowMs }
        )

        vm.setStudyDurationMinutes(25)
        vm.setBreakDurationMinutes(5)
        vm.setSessionLabel("Algorithms")

        vm.startOrResume()
        assertTrue(vm.uiState.value.isRunning)
        assertEquals(TimerPhase.FOCUS, vm.uiState.value.phase)

        // Simulate app backgrounded for 10 minutes
        nowMs += 10 * 60_000L
        vm.syncWithClock()
        assertTrue(vm.uiState.value.isRunning)
        assertEquals(15 * 60_000L, vm.uiState.value.remainingMillis)

        // Pause and verify remaining stays frozen even if clock advances
        vm.pause()
        assertFalse(vm.uiState.value.isRunning)
        nowMs += 5 * 60_000L
        assertEquals(15 * 60_000L, vm.uiState.value.remainingMillis)

        // Resume and advance clock past end (16 minutes later) -> auto-completes Focus -> switches to Break
        vm.startOrResume()
        nowMs += 16 * 60_000L
        vm.syncWithClock()

        val state = vm.uiState.value
        assertFalse(state.isRunning)
        assertEquals(TimerPhase.BREAK, state.phase)
        assertEquals(5 * 60_000L, state.remainingMillis)
        assertEquals(25, state.todayMinutes)
        assertEquals(1, state.todaySessions)
        assertEquals(1, state.streakDays)
        assertEquals("Algorithms", state.recentSessions.single().label)

        // Reset restores current phase duration
        vm.switchPhase(TimerPhase.FOCUS)
        vm.reset()
        assertEquals(25 * 60_000L, vm.uiState.value.remainingMillis)
    }
}

private class FakeStudySuiteRepository : StudySuiteRepository {
    private val foldersFlow = MutableStateFlow<List<com.example.model.NotebookFolderSummary>>(emptyList())
    private val notebooksFlow = MutableStateFlow<List<NotebookEntity>>(emptyList())
    private val pagesMap = mutableMapOf<Long, MutableList<NotebookPageData>>()
    private val sessionsFlow = MutableStateFlow<List<StudySessionRecord>>(emptyList())
    private var nextFolderId = 1L
    private var nextNotebookId = 1L
    private var nextPageId = 1L
    private var nextSessionId = 1L

    override val folders: Flow<List<com.example.model.NotebookFolderSummary>> = foldersFlow

    override suspend fun createFolder(name: String, colorArgb: Int): Long {
        val id = nextFolderId++
        foldersFlow.update {
            it + com.example.model.NotebookFolderSummary(id, name, colorArgb, 0, 1000L)
        }
        return id
    }

    override suspend fun deleteFolder(folderId: Long) {
        foldersFlow.update { list -> list.filterNot { it.id == folderId } }
        notebooksFlow.update { list -> list.map { if (it.folderId == folderId) it.copy(folderId = null) else it } }
    }

    override val notebooks: Flow<List<NotebookSummary>> = notebooksFlow.map { list ->
        list.map { nb ->
            NotebookSummary(
                id = nb.id,
                folderId = nb.folderId,
                title = nb.title,
                subject = nb.subject,
                coverColorArgb = nb.coverColorArgb,
                pageCount = pagesMap[nb.id]?.size ?: 0,
                updatedAt = nb.updatedAt
            )
        }
    }

    override suspend fun getNotebook(id: Long): NotebookEntity? =
        notebooksFlow.value.firstOrNull { it.id == id }

    override suspend fun createNotebook(
        title: String,
        subject: String,
        coverColorArgb: Int,
        defaultStyle: CanvasStyle,
        folderId: Long?,
    ): Long {
        val id = nextNotebookId++
        val now = 1000L
        val entity = NotebookEntity(
            id = id,
            title = title,
            subject = subject,
            coverColorArgb = coverColorArgb,
            createdAt = now,
            updatedAt = now,
            folderId = folderId
        )
        notebooksFlow.update { it + entity }
        pagesMap[id] = mutableListOf(
            NotebookPageData(nextPageId++, id, 0, defaultStyle, "", now)
        )
        return id
    }

    override suspend fun renameNotebook(id: Long, title: String, subject: String, coverColorArgb: Int) {
        notebooksFlow.update { list ->
            list.map { if (it.id == id) it.copy(title = title, subject = subject, coverColorArgb = coverColorArgb) else it }
        }
    }

    override suspend fun moveNotebookToFolder(notebookId: Long, folderId: Long?) {
        notebooksFlow.update { list ->
            list.map { if (it.id == notebookId) it.copy(folderId = folderId) else it }
        }
    }

    override suspend fun deleteNotebook(id: Long) {
        notebooksFlow.update { list -> list.filterNot { it.id == id } }
        pagesMap.remove(id)
    }

    override suspend fun getPagesForNotebook(notebookId: Long): List<NotebookPageData> =
        pagesMap[notebookId].orEmpty().toList()

    override suspend fun addPageToNotebook(notebookId: Long, canvasStyle: CanvasStyle): NotebookPageData {
        val list = pagesMap.getOrPut(notebookId) { mutableListOf() }
        val page = NotebookPageData(nextPageId++, notebookId, list.size, canvasStyle, "", 1000L)
        list.add(page)
        return page
    }

    override suspend fun deletePageFromNotebook(notebookId: Long, pageId: Long) {
        pagesMap[notebookId]?.removeAll { it.id == pageId }
    }

    override suspend fun saveNotebookPage(page: NotebookPageData) {
        val list = pagesMap[page.notebookId] ?: return
        val idx = list.indexOfFirst { it.id == page.id }
        if (idx >= 0) list[idx] = page
    }

    override suspend fun exportNotebookAsPdf(
        title: String,
        pages: List<NotebookPageData>,
        saveToDownloads: Boolean,
    ): PdfExportResult? = null

    override val pdfDocuments: Flow<List<PdfDocumentSummary>> = MutableStateFlow(emptyList())
    override suspend fun importPdf(uri: Uri): PdfDocumentEntity? = null
    override suspend fun getPdfDocument(id: Long): PdfDocumentEntity? = null
    override suspend fun savePdfAnnotations(id: Long, lastOpenedPage: Int, annotationsByPage: Map<Int, List<DrawingElement>>) {}
    override suspend fun deletePdf(id: Long) {}
    override suspend fun exportAnnotatedPdf(
        title: String,
        sourceFilePath: String,
        annotationsByPage: Map<Int, List<DrawingElement>>,
        saveToDownloads: Boolean,
    ): PdfExportResult? = null

    override val studySessions: Flow<List<StudySessionRecord>> = sessionsFlow

    override suspend fun recordStudySession(label: String, durationMinutes: Int, completedAt: Long, dayKey: String) {
        val rec = StudySessionRecord(nextSessionId++, label, durationMinutes, completedAt, dayKey)
        sessionsFlow.update { listOf(rec) + it }
    }
}
