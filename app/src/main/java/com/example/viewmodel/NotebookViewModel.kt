package com.example.viewmodel

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.IntSize
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.DrawingSerializer
import com.example.data.HandwritingAutoCorrectEngine
import com.example.data.LocalStudySuiteRepository
import com.example.data.StudySuiteRepository
import com.example.data.TextAutoCorrector
import com.example.data.local.PanDrawDatabase
import com.example.model.AppLanguage
import com.example.model.CanvasLayer
import com.example.model.CanvasStyle
import com.example.model.DrawingElement
import com.example.model.DrawingTool
import com.example.model.EraserMode
import com.example.model.HandwritingLanguageOption
import com.example.model.LaserMode
import com.example.model.LassoSelection
import com.example.model.LinePattern
import com.example.model.NotebookFolderSummary
import com.example.model.NotebookPageData
import com.example.model.NotebookSummary
import com.example.model.PenStyle
import com.example.model.PendingHandwritingResult
import com.example.model.PersonalizationSettings
import com.example.model.RulerState
import com.example.model.SavedPenPreset
import com.example.model.ShapeType
import com.example.model.StickyNoteDraftState
import com.example.model.TextDraftState
import com.example.platform.ShapeRecognitionEngine
import com.example.ui.theme.ChalkWhite
import com.example.ui.theme.InkBlack
import com.example.util.PdfExportResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

data class NotebookEditorUiState(
    val notebookId: Long? = null,
    val title: String = "Notebook",
    val subject: String = "General",
    val pages: List<NotebookPageData> = emptyList(),
    val activePageIndex: Int = 0,
    val canvasStyle: CanvasStyle = CanvasStyle.RULED,
    val layers: List<CanvasLayer> = listOf(CanvasLayer(id = 1L, name = "Page Notes")),
    val activeLayerId: Long = 1L,
    val elements: List<DrawingElement> = emptyList(),
    val activeElement: DrawingElement? = null,
    val undoStack: List<List<DrawingElement>> = emptyList(),
    val redoStack: List<List<DrawingElement>> = emptyList(),
    val activeTool: DrawingTool = DrawingTool.PEN,
    val activePenStyle: PenStyle = PenStyle.NORMAL,
    val activeLinePattern: LinePattern = LinePattern.SOLID,
    val laserMode: LaserMode = LaserMode.SINGLE_COLOR,
    val eraserMode: EraserMode = EraserMode.STROKE,
    val activeShape: ShapeType = ShapeType.ARROW,
    val activeSticker: String = "⭐",
    val activeStickyColorArgb: Int = 0xFFFEF3C7.toInt(),
    val shapeFilled: Boolean = false,
    val shapeAspectLocked: Boolean = false,
    val angleSnap15: Boolean = true,
    val dashedStroke: Boolean = false,
    val snapToGrid: Boolean = false,
    val selectedColor: Color = InkBlack,
    val inkOpacity: Float = 1f,
    val highlighterOpacity: Float = 0.36f,
    val recentColors: List<Color> = emptyList(),
    val penWidth: Float = 5f,
    val calligraphyWidth: Float = 9f,
    val highlighterWidth: Float = 26f,
    val shapeWidth: Float = 5f,
    val eraserWidth: Float = 28f,
    val textFontSize: Float = 28f,
    val zoom: Float = 1f,
    val panOffset: Offset = Offset.Zero,
    val hasInitializedViewport: Boolean = false,
    val eraserCursorWorld: Offset? = null,
    val pendingTextDraft: TextDraftState? = null,
    val pendingStickyDraft: StickyNoteDraftState? = null,
    val selectedObjectId: Long? = null,
    val lassoSelection: LassoSelection? = null,
    val lassoPolygon: List<Offset> = emptyList(),
    val rulerState: RulerState = RulerState(),
    val autoCorrectPenEnabled: Boolean = false,
    val handwritingLanguageTag: String = HandwritingLanguageOption.AUTO.tag,
    val pendingHandwriting: PendingHandwritingResult? = null,
    val isExporting: Boolean = false,
    val lastSavedAt: Long? = null,
) {
    val canUndo: Boolean get() = undoStack.isNotEmpty()
    val canRedo: Boolean get() = redoStack.isNotEmpty()
    val activePage: NotebookPageData? get() = pages.getOrNull(activePageIndex)
    val activeStrokeWidth: Float
        get() = when (activeTool) {
            DrawingTool.PEN, DrawingTool.PAN, DrawingTool.LASER, DrawingTool.LASSO,
            DrawingTool.STICKER, DrawingTool.STICKY_NOTE -> penWidth
            DrawingTool.CALLIGRAPHY -> calligraphyWidth
            DrawingTool.HIGHLIGHTER -> highlighterWidth
            DrawingTool.SHAPE -> shapeWidth
            DrawingTool.ERASER -> eraserWidth
            DrawingTool.TEXT -> textFontSize
        }
}

class NotebookViewModel(
    private val repository: StudySuiteRepository? = null,
) : ViewModel() {

    private val _uiState = MutableStateFlow(NotebookEditorUiState())
    val uiState: StateFlow<NotebookEditorUiState> = _uiState.asStateFlow()

    val folders: StateFlow<List<NotebookFolderSummary>> =
        repository?.folders?.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        ) ?: MutableStateFlow(emptyList())

    val notebooks: StateFlow<List<NotebookSummary>> =
        repository?.notebooks?.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        ) ?: MutableStateFlow(emptyList())

    private var nextElementId = 1L
    private var viewportSize = IntSize.Zero
    private var eraseBatchUndoPushed = false
    private var lassoMoveAnchorWorld: Offset? = null
    private var lassoMoveUndoPushed = false
    private var autoSaveJob: Job? = null
    private var maxUndoSteps = 30
    private var autosaveEnabledFlag = true

    companion object {
        private const val MIN_ZOOM = 0.25f
        private const val MAX_ZOOM = 8.0f

        fun factory(context: Context): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    val appContext = context.applicationContext
                    val db = PanDrawDatabase.getInstance(appContext)
                    val repo = LocalStudySuiteRepository(
                        appContext,
                        db.notebookDao(),
                        db.pdfDocumentDao(),
                        db.studySessionDao(),
                        db.savedDrawingDao()
                    )
                    return NotebookViewModel(repo) as T
                }
            }
    }

    fun applyPersonalizationSettings(settings: PersonalizationSettings) {
        autosaveEnabledFlag = settings.autosaveEnabled
        _uiState.update { state ->
            state.copy(
                activePenStyle = settings.defaultPenStyle,
                penWidth = settings.defaultPenThickness,
                selectedColor = Color(settings.defaultPenColorArgb)
            )
        }
    }

    fun createFolder(name: String, colorArgb: Int, onDone: (Long) -> Unit = {}) {
        val repo = repository ?: return
        viewModelScope.launch {
            val id = repo.createFolder(name, colorArgb)
            onDone(id)
        }
    }

    fun renameFolder(folderId: Long, name: String) {
        val repo = repository ?: return
        viewModelScope.launch { repo.renameFolder(folderId, name) }
    }

    fun deleteFolder(folderId: Long) {
        val repo = repository ?: return
        viewModelScope.launch { repo.deleteFolder(folderId) }
    }

    fun moveNotebookToFolder(notebookId: Long, folderId: Long?) {
        val repo = repository ?: return
        viewModelScope.launch { repo.moveNotebookToFolder(notebookId, folderId) }
    }

    fun toggleFavoriteNotebook(notebookId: Long) {
        val repo = repository ?: return
        viewModelScope.launch { repo.toggleFavoriteNotebook(notebookId) }
    }

    fun duplicateNotebook(notebookId: Long, onDone: (Long?) -> Unit = {}) {
        val repo = repository ?: return onDone(null)
        viewModelScope.launch {
            val copyId = repo.duplicateNotebook(notebookId)
            onDone(copyId)
        }
    }

    fun createNotebook(
        title: String,
        subject: String,
        coverColorArgb: Int,
        defaultStyle: CanvasStyle,
        folderId: Long? = null,
        onCreated: (Long) -> Unit,
    ) {
        val repo = repository ?: return
        viewModelScope.launch {
            val id = repo.createNotebook(title, subject, coverColorArgb, defaultStyle, folderId)
            openNotebook(id)
            onCreated(id)
        }
    }

    fun renameNotebook(id: Long, title: String, subject: String, coverColorArgb: Int) {
        val repo = repository ?: return
        viewModelScope.launch {
            repo.renameNotebook(id, title, subject, coverColorArgb)
            if (_uiState.value.notebookId == id) {
                _uiState.update {
                    it.copy(
                        title = title.trim().ifBlank { "Untitled Notebook" },
                        subject = subject.trim().ifBlank { "General Notes" }
                    )
                }
            }
        }
    }

    fun deleteNotebook(id: Long) {
        val repo = repository ?: return
        viewModelScope.launch {
            repo.deleteNotebook(id)
        }
    }

    fun openNotebook(id: Long, onOpened: (Boolean) -> Unit = {}) {
        val repo = repository ?: return onOpened(false)
        viewModelScope.launch {
            val nb = repo.getNotebook(id) ?: return@launch onOpened(false)
            val pages = repo.getPagesForNotebook(id)
            if (pages.isEmpty()) {
                val created = repo.addPageToNotebook(id, CanvasStyle.RULED)
                loadPageIntoState(nb.id, nb.title, nb.subject, listOf(created), 0)
            } else {
                loadPageIntoState(nb.id, nb.title, nb.subject, pages, 0)
            }
            onOpened(true)
        }
    }

    private fun loadPageIntoState(
        notebookId: Long,
        title: String,
        subject: String,
        pages: List<NotebookPageData>,
        pageIndex: Int,
    ) {
        val page = pages.getOrNull(pageIndex) ?: return
        val decoded = runCatching { DrawingSerializer.decode(page.payloadJson) }.getOrNull()
        val elements = decoded?.elements.orEmpty()
        nextElementId = (elements.maxOfOrNull { it.id } ?: 0L) + 1L
        val style = page.canvasStyle
        val isDark = style == CanvasStyle.DARK_BOARD || style == CanvasStyle.BLUEPRINT
        val center = if (viewportSize.width > 0) Offset(viewportSize.width / 2f, viewportSize.height / 2f) else Offset.Zero

        _uiState.update { current ->
            current.copy(
                notebookId = notebookId,
                title = title,
                subject = subject,
                pages = pages,
                activePageIndex = pageIndex,
                canvasStyle = style,
                layers = decoded?.layers ?: listOf(CanvasLayer(1L, "Page Notes")),
                activeLayerId = decoded?.activeLayerId ?: 1L,
                elements = elements,
                activeElement = null,
                undoStack = emptyList(),
                redoStack = emptyList(),
                selectedColor = if (isDark) ChalkWhite else InkBlack,
                zoom = 1f,
                panOffset = center,
                hasInitializedViewport = viewportSize.width > 0,
                eraserCursorWorld = null,
                pendingTextDraft = null,
                lassoSelection = null,
                lassoPolygon = emptyList()
            )
        }
    }

    fun selectPage(index: Int) {
        val state = _uiState.value
        if (index !in state.pages.indices || index == state.activePageIndex) return
        val updatedPages = snapshotCurrentPageIntoList(state)
        flushSavePageSync(updatedPages.getOrNull(state.activePageIndex))
        loadPageIntoState(
            notebookId = state.notebookId ?: return,
            title = state.title,
            subject = state.subject,
            pages = updatedPages,
            pageIndex = index
        )
    }

    fun addPage() {
        val repo = repository ?: return
        val state = _uiState.value
        val nbId = state.notebookId ?: return
        val updatedPages = snapshotCurrentPageIntoList(state)
        flushSavePageSync(updatedPages.getOrNull(state.activePageIndex))
        viewModelScope.launch {
            val newPage = repo.addPageToNotebook(nbId, state.canvasStyle)
            val allPages = updatedPages + newPage
            loadPageIntoState(nbId, state.title, state.subject, allPages, allPages.lastIndex)
        }
    }

    fun duplicateCurrentPage() {
        duplicatePageAt(_uiState.value.activePageIndex)
    }

    fun duplicatePageAt(pageIndex: Int) {
        val repo = repository ?: return
        val state = _uiState.value
        val nbId = state.notebookId ?: return
        val updatedPages = snapshotCurrentPageIntoList(state)
        val target = updatedPages.getOrNull(pageIndex) ?: return
        viewModelScope.launch {
            updatedPages.getOrNull(state.activePageIndex)?.let { repo.saveNotebookPage(it) }
            repo.duplicatePageInNotebook(nbId, target.id)
            val refreshed = repo.getPagesForNotebook(nbId)
            val targetNextIdx = (pageIndex + 1).coerceIn(0, refreshed.lastIndex.coerceAtLeast(0))
            loadPageIntoState(nbId, state.title, state.subject, refreshed, targetNextIdx)
        }
    }

    fun reorderPages(fromIndex: Int, toIndex: Int) {
        val repo = repository ?: return
        val state = _uiState.value
        val nbId = state.notebookId ?: return
        val updatedPages = snapshotCurrentPageIntoList(state).toMutableList()
        if (fromIndex !in updatedPages.indices || toIndex !in updatedPages.indices || fromIndex == toIndex) return
        val activePageId = state.activePage?.id
        val moved = updatedPages.removeAt(fromIndex)
        updatedPages.add(toIndex, moved)
        val reindexed = updatedPages.mapIndexed { idx, p -> p.copy(pageIndex = idx) }
        val nextActiveIdx = reindexed.indexOfFirst { it.id == activePageId }.takeIf { it >= 0 } ?: toIndex
        _uiState.update { it.copy(pages = reindexed, activePageIndex = nextActiveIdx) }
        viewModelScope.launch {
            updatedPages.getOrNull(fromIndex)?.let { repo.saveNotebookPage(it) }
            repo.reorderPagesInNotebook(nbId, reindexed.map { it.id })
        }
    }

    fun deleteCurrentPage() {
        deletePageAt(_uiState.value.activePageIndex)
    }

    fun deletePageAt(pageIndex: Int) {
        val repo = repository ?: return
        val state = _uiState.value
        val nbId = state.notebookId ?: return
        val targetPage = state.pages.getOrNull(pageIndex) ?: return
        if (state.pages.size <= 1) return
        viewModelScope.launch {
            snapshotCurrentPageIntoList(state).getOrNull(state.activePageIndex)?.let { repo.saveNotebookPage(it) }
            repo.deletePageFromNotebook(nbId, targetPage.id)
            val remaining = repo.getPagesForNotebook(nbId)
            val nextIdx = state.activePageIndex.coerceIn(0, remaining.lastIndex)
            loadPageIntoState(nbId, state.title, state.subject, remaining, nextIdx)
        }
    }

    fun changePageBackground(style: CanvasStyle) {
        _uiState.update { state ->
            val wasDark = state.canvasStyle == CanvasStyle.BLUEPRINT || state.canvasStyle == CanvasStyle.DARK_BOARD
            val isNowDark = style == CanvasStyle.BLUEPRINT || style == CanvasStyle.DARK_BOARD
            val adjustedColor = when {
                !wasDark && isNowDark && state.selectedColor == InkBlack -> ChalkWhite
                wasDark && !isNowDark && state.selectedColor == ChalkWhite -> InkBlack
                else -> state.selectedColor
            }
            val updatedPages = state.pages.mapIndexed { idx, p ->
                if (idx == state.activePageIndex) p.copy(canvasStyle = style) else p
            }
            state.copy(canvasStyle = style, selectedColor = adjustedColor, pages = updatedPages)
        }
        flushSaveNow()
    }

    fun exportCurrentNotebookAsPdf(saveToDownloads: Boolean = true, onResult: (PdfExportResult?) -> Unit) {
        val repo = repository ?: return onResult(null)
        val state = _uiState.value
        val updatedPages = snapshotCurrentPageIntoList(state)
        if (updatedPages.isEmpty()) return onResult(null)
        _uiState.update { it.copy(isExporting = true, pages = updatedPages) }
        viewModelScope.launch {
            updatedPages.getOrNull(state.activePageIndex)?.let { repo.saveNotebookPage(it) }
            val result = repo.exportNotebookAsPdf(
                title = state.title,
                pages = updatedPages,
                saveToDownloads = saveToDownloads
            )
            _uiState.update { it.copy(isExporting = false) }
            onResult(result)
        }
    }

    fun exportFolderAsPdf(
        folderId: Long,
        folderName: String,
        saveToDownloads: Boolean = true,
        onResult: (PdfExportResult?) -> Unit,
    ) {
        val repo = repository ?: return onResult(null)
        _uiState.update { it.copy(isExporting = true) }
        viewModelScope.launch {
            val result = repo.exportFolderAsPdf(folderId, folderName, saveToDownloads)
            _uiState.update { it.copy(isExporting = false) }
            onResult(result)
        }
    }

    private fun snapshotCurrentPageIntoList(state: NotebookEditorUiState): List<NotebookPageData> {
        val activePage = state.activePage ?: return state.pages
        val nonLaser = state.elements.filterNot { it is DrawingElement.InkStroke && it.isLaser }
        val json = DrawingSerializer.encode(
            canvasStyle = state.canvasStyle,
            layers = state.layers,
            activeLayerId = state.activeLayerId,
            elements = nonLaser,
            photoPath = null,
            photoOpacity = 1f
        )
        val updated = activePage.copy(
            canvasStyle = state.canvasStyle,
            payloadJson = json,
            updatedAt = System.currentTimeMillis()
        )
        return state.pages.mapIndexed { idx, p -> if (idx == state.activePageIndex) updated else p }
    }

    private fun scheduleAutoSave() {
        if (!autosaveEnabledFlag) return
        autoSaveJob?.cancel()
        autoSaveJob = viewModelScope.launch {
            delay(500L)
            persistActivePage()
        }
    }

    fun flushSaveNow() {
        autoSaveJob?.cancel()
        viewModelScope.launch { persistActivePage() }
    }

    private fun flushSavePageSync(page: NotebookPageData?) {
        val repo = repository ?: return
        if (page == null) return
        viewModelScope.launch {
            repo.saveNotebookPage(page)
        }
    }

    private suspend fun persistActivePage() {
        val repo = repository ?: return
        val state = _uiState.value
        val updatedPages = snapshotCurrentPageIntoList(state)
        val page = updatedPages.getOrNull(state.activePageIndex) ?: return
        repo.saveNotebookPage(page)
        _uiState.update { it.copy(pages = updatedPages, lastSavedAt = page.updatedAt) }
    }

    fun onViewportSized(size: IntSize) {
        if (size.width <= 0 || size.height <= 0) return
        val prev = viewportSize
        viewportSize = size
        _uiState.update { state ->
            if (!state.hasInitializedViewport) {
                state.copy(panOffset = Offset(size.width / 2f, size.height / 2f), hasInitializedViewport = true)
            } else if (prev.width > 0 && prev != size) {
                state.copy(panOffset = state.panOffset + Offset((size.width - prev.width) / 2f, (size.height - prev.height) / 2f))
            } else state
        }
    }

    fun panAndZoom(centroid: Offset, panDelta: Offset, zoomFactor: Float) {
        _uiState.update { state ->
            val oldZoom = state.zoom
            val newZoom = (oldZoom * zoomFactor).coerceIn(MIN_ZOOM, MAX_ZOOM)
            val ratio = newZoom / oldZoom
            val newPan = centroid + panDelta - (centroid - state.panOffset) * ratio
            state.copy(zoom = newZoom, panOffset = newPan)
        }
    }

    fun zoomByStep(factor: Float) {
        val center = if (viewportSize.width > 0) Offset(viewportSize.width / 2f, viewportSize.height / 2f) else Offset.Zero
        panAndZoom(center, Offset.Zero, factor)
    }

    fun resetView() {
        val center = if (viewportSize.width > 0) Offset(viewportSize.width / 2f, viewportSize.height / 2f) else Offset.Zero
        _uiState.update { it.copy(zoom = 1f, panOffset = center) }
    }

    fun selectTool(tool: DrawingTool) {
        _uiState.update {
            it.copy(
                activeTool = tool,
                eraserCursorWorld = null,
                lassoSelection = if (tool == DrawingTool.LASSO) it.lassoSelection else null,
                lassoPolygon = emptyList()
            )
        }
    }

    fun selectPenStyle(style: PenStyle) {
        _uiState.update { it.copy(activeTool = DrawingTool.PEN, activePenStyle = style) }
    }

    fun selectLinePattern(pattern: LinePattern) {
        _uiState.update { it.copy(activeLinePattern = pattern, dashedStroke = pattern == LinePattern.DASHED) }
    }

    fun selectLaserMode(mode: LaserMode) {
        _uiState.update { it.copy(activeTool = DrawingTool.LASER, laserMode = mode) }
    }

    fun selectEraserMode(mode: EraserMode) {
        _uiState.update { it.copy(activeTool = DrawingTool.ERASER, eraserMode = mode) }
    }

    fun selectSticker(glyph: String) {
        _uiState.update { it.copy(activeTool = DrawingTool.STICKER, activeSticker = glyph) }
    }

    fun applyPenPreset(preset: SavedPenPreset) {
        _uiState.update {
            it.copy(
                activeTool = DrawingTool.PEN,
                selectedColor = Color(preset.colorArgb),
                activePenStyle = preset.penStyle,
                activeLinePattern = preset.linePattern,
                dashedStroke = preset.linePattern == LinePattern.DASHED,
                penWidth = preset.strokeWidth
            )
        }
    }

    fun toggleRuler() {
        _uiState.update { state ->
            val current = state.rulerState
            val center = if (!current.isVisible) {
                Offset(
                    x = (viewportSize.width / 2f - state.panOffset.x) / state.zoom,
                    y = (viewportSize.height / 2f - state.panOffset.y) / state.zoom
                )
            } else {
                current.centerWorld
            }
            state.copy(rulerState = current.copy(isVisible = !current.isVisible, centerWorld = center))
        }
    }

    fun moveRuler(deltaWorld: Offset, rotationDeltaDeg: Float) {
        _uiState.update { state ->
            val r = state.rulerState
            state.copy(rulerState = r.copy(centerWorld = r.centerWorld + deltaWorld, angleDegrees = r.angleDegrees + rotationDeltaDeg))
        }
    }

    fun selectShape(shape: ShapeType) {
        _uiState.update { it.copy(activeTool = DrawingTool.SHAPE, activeShape = shape) }
    }

    fun toggleShapeFilled() = _uiState.update { it.copy(shapeFilled = !it.shapeFilled) }
    fun toggleShapeAspectLocked() = _uiState.update { it.copy(shapeAspectLocked = !it.shapeAspectLocked) }
    fun toggleAngleSnap15() = _uiState.update { it.copy(angleSnap15 = !it.angleSnap15) }
    fun toggleDashedStroke() = _uiState.update { state ->
        val next = !state.dashedStroke
        state.copy(dashedStroke = next, activeLinePattern = if (next) LinePattern.DASHED else LinePattern.SOLID)
    }
    fun toggleSnapToGrid() = _uiState.update { it.copy(snapToGrid = !it.snapToGrid) }

    fun selectColor(color: Color) {
        _uiState.update { state ->
            val nextTool = if (state.activeTool == DrawingTool.PAN || state.activeTool == DrawingTool.ERASER) DrawingTool.PEN else state.activeTool
            val recents = (listOf(color) + state.recentColors.filter { it != color }).take(6)
            state.copy(selectedColor = color, activeTool = nextTool, recentColors = recents)
        }
    }

    fun updateInkOpacity(opacity: Float) = _uiState.update { it.copy(inkOpacity = opacity.coerceIn(0.15f, 1f)) }
    fun updateHighlighterOpacity(opacity: Float) = _uiState.update { it.copy(highlighterOpacity = opacity.coerceIn(0.15f, 0.85f)) }

    fun updateStrokeWidth(width: Float) {
        _uiState.update { state ->
            when (state.activeTool) {
                DrawingTool.PEN, DrawingTool.PAN, DrawingTool.LASER, DrawingTool.LASSO,
                DrawingTool.STICKER, DrawingTool.STICKY_NOTE ->
                    state.copy(penWidth = width.coerceIn(2f, 44f))
                DrawingTool.CALLIGRAPHY -> state.copy(calligraphyWidth = width.coerceIn(3f, 44f))
                DrawingTool.HIGHLIGHTER -> state.copy(highlighterWidth = width.coerceIn(10f, 76f))
                DrawingTool.SHAPE -> state.copy(shapeWidth = width.coerceIn(2f, 36f))
                DrawingTool.TEXT -> state.copy(textFontSize = width.coerceIn(14f, 72f))
                DrawingTool.ERASER -> state.copy(eraserWidth = width.coerceIn(12f, 88f))
            }
        }
    }

    fun startStrokeOrErase(worldPoint: Offset) {
        val state = _uiState.value
        val layerId = state.activeLayerId
        val projectedPt = DrawingGeometry.projectOntoRulerIfClose(worldPoint, state.rulerState, state.zoom)
        when (state.activeTool) {
            DrawingTool.PAN -> Unit
            DrawingTool.TEXT -> openTextDraftAt(worldPoint)
            DrawingTool.STICKY_NOTE -> openStickyDraftAt(worldPoint)
            DrawingTool.STICKER -> _uiState.update {
                it.copy(
                    activeElement = DrawingElement.StickerElement(
                        id = nextElementId++,
                        layerId = layerId,
                        glyph = state.activeSticker,
                        position = worldPoint,
                        sizeWorld = (state.penWidth * 8f).coerceIn(38f, 96f)
                    )
                )
            }
            DrawingTool.LASSO -> {
                val existingSel = state.lassoSelection
                if (existingSel != null &&
                    worldPoint.x in existingSel.minX..existingSel.maxX &&
                    worldPoint.y in existingSel.minY..existingSel.maxY
                ) {
                    lassoMoveAnchorWorld = worldPoint
                    lassoMoveUndoPushed = false
                } else {
                    lassoMoveAnchorWorld = null
                    _uiState.update { it.copy(lassoSelection = null, lassoPolygon = listOf(worldPoint)) }
                }
            }
            DrawingTool.LASER -> _uiState.update {
                it.copy(
                    activeElement = DrawingElement.InkStroke(
                        id = nextElementId++,
                        layerId = layerId,
                        points = listOf(worldPoint),
                        colorArgb = state.selectedColor.toArgb(),
                        strokeWidth = state.penWidth.coerceAtLeast(6f),
                        alpha = 1f,
                        isLaser = true,
                        isRainbow = state.laserMode == LaserMode.RAINBOW,
                        createdAtMs = System.currentTimeMillis()
                    )
                )
            }
            DrawingTool.PEN -> _uiState.update {
                it.copy(
                    activeElement = DrawingElement.InkStroke(
                        id = nextElementId++,
                        layerId = layerId,
                        points = listOf(projectedPt),
                        colorArgb = state.selectedColor.toArgb(),
                        strokeWidth = state.penWidth,
                        alpha = state.inkOpacity,
                        isCalligraphy = state.activePenStyle == PenStyle.CALLIGRAPHY,
                        isDashed = state.activeLinePattern == LinePattern.DASHED || state.dashedStroke,
                        penStyle = state.activePenStyle,
                        linePattern = if (state.dashedStroke && state.activeLinePattern == LinePattern.SOLID) LinePattern.DASHED else state.activeLinePattern
                    )
                )
            }
            DrawingTool.CALLIGRAPHY -> _uiState.update {
                it.copy(
                    activeElement = DrawingElement.InkStroke(
                        id = nextElementId++,
                        layerId = layerId,
                        points = listOf(projectedPt),
                        colorArgb = state.selectedColor.toArgb(),
                        strokeWidth = state.calligraphyWidth,
                        alpha = state.inkOpacity,
                        isCalligraphy = true,
                        penStyle = PenStyle.CALLIGRAPHY
                    )
                )
            }
            DrawingTool.HIGHLIGHTER -> _uiState.update {
                it.copy(
                    activeElement = DrawingElement.InkStroke(
                        id = nextElementId++,
                        layerId = layerId,
                        points = listOf(projectedPt),
                        colorArgb = state.selectedColor.toArgb(),
                        strokeWidth = state.highlighterWidth,
                        alpha = state.highlighterOpacity,
                        isHighlighter = true
                    )
                )
            }
            DrawingTool.SHAPE -> {
                val startPt = DrawingGeometry.maybeSnap(worldPoint, state.snapToGrid)
                val resolvedPattern = if (state.dashedStroke && state.activeLinePattern == LinePattern.SOLID) LinePattern.DASHED else state.activeLinePattern
                _uiState.update {
                    it.copy(
                        activeElement = DrawingElement.ShapeElement(
                            id = nextElementId++,
                            layerId = layerId,
                            shapeType = state.activeShape,
                            start = startPt,
                            end = startPt,
                            colorArgb = state.selectedColor.toArgb(),
                            strokeWidth = state.shapeWidth,
                            alpha = state.inkOpacity,
                            isFilled = state.shapeFilled,
                            isDashed = resolvedPattern == LinePattern.DASHED,
                            linePattern = resolvedPattern
                        )
                    )
                }
            }
            DrawingTool.ERASER -> {
                if (state.eraserMode == EraserMode.CLEAR_ALL) {
                    clearPageInk()
                } else {
                    eraseBatchUndoPushed = false
                    eraseAtPoints(listOf(worldPoint))
                }
            }
        }
    }

    fun updateStrokeBatch(worldPoints: List<Offset>) {
        if (worldPoints.isEmpty()) return
        val state = _uiState.value
        if (state.activeTool == DrawingTool.ERASER) {
            if (state.eraserMode != EraserMode.CLEAR_ALL) eraseAtPoints(worldPoints)
            return
        }
        if (state.activeTool == DrawingTool.LASSO) {
            val anchor = lassoMoveAnchorWorld
            val sel = state.lassoSelection
            if (anchor != null && sel != null) {
                val delta = worldPoints.last() - anchor
                lassoMoveAnchorWorld = worldPoints.last()
                _uiState.update { cur ->
                    val undo = if (!lassoMoveUndoPushed) {
                        lassoMoveUndoPushed = true
                        (cur.undoStack + listOf(cur.elements)).takeLast(maxUndoSteps)
                    } else cur.undoStack
                    val moved = cur.elements.map { el ->
                        if (el.id in sel.selectedIds) DrawingGeometry.translateElement(el, delta) else el
                    }
                    cur.copy(
                        elements = moved,
                        undoStack = undo,
                        redoStack = emptyList(),
                        lassoSelection = sel.copy(
                            minX = sel.minX + delta.x,
                            minY = sel.minY + delta.y,
                            maxX = sel.maxX + delta.x,
                            maxY = sel.maxY + delta.y
                        )
                    )
                }
            } else {
                val minStep = 4f / state.zoom
                val poly = state.lassoPolygon.toMutableList()
                var last = poly.lastOrNull()
                for (pt in worldPoints) {
                    if (last == null || (pt - last).getDistance() >= minStep) {
                        poly.add(pt)
                        last = pt
                    }
                }
                _uiState.update { it.copy(lassoPolygon = poly) }
            }
            return
        }

        val active = state.activeElement ?: return
        val updated = when (active) {
            is DrawingElement.InkStroke -> {
                val minStep = 1.1f / state.zoom
                val mutable = active.points.toMutableList()
                var last = mutable.lastOrNull()
                for (rawPt in worldPoints) {
                    val pt = DrawingGeometry.projectOntoRulerIfClose(rawPt, state.rulerState, state.zoom)
                    if (last == null || (pt - last).getDistance() >= minStep) {
                        mutable.add(pt)
                        last = pt
                    }
                }
                if (mutable.size == active.points.size) return
                active.copy(
                    points = mutable,
                    createdAtMs = if (active.isLaser) System.currentTimeMillis() else active.createdAtMs
                )
            }
            is DrawingElement.ShapeElement -> {
                val snapped = DrawingGeometry.maybeSnap(worldPoints.last(), state.snapToGrid)
                val endPt = DrawingGeometry.constrainShapeEnd(
                    start = active.start,
                    rawEnd = snapped,
                    shapeType = active.shapeType,
                    aspectLocked = state.shapeAspectLocked,
                    angleSnap15 = state.angleSnap15
                )
                active.copy(end = endPt)
            }
            is DrawingElement.TextElement,
            is DrawingElement.StickerElement,
            is DrawingElement.StickyNoteElement,
            is DrawingElement.ImageElement -> active
        }
        _uiState.update { it.copy(activeElement = updated) }
    }

    fun straightenActiveStroke() {
        _uiState.update { state ->
            val stroke = state.activeElement as? DrawingElement.InkStroke ?: return@update state
            if (stroke.isLaser || stroke.points.size < 2) return@update state
            val recognized = ShapeRecognitionEngine.recognizeDrawnShape(stroke.points)
            val shape = if (recognized != null) {
                DrawingElement.ShapeElement(
                    id = stroke.id,
                    layerId = stroke.layerId,
                    shapeType = recognized.shapeType,
                    start = recognized.start,
                    end = recognized.end,
                    colorArgb = stroke.colorArgb,
                    strokeWidth = stroke.strokeWidth,
                    alpha = stroke.alpha,
                    isFilled = false,
                    isDashed = stroke.isDashed,
                    linePattern = stroke.linePattern
                )
            } else {
                val start = stroke.points.first()
                val end = if (state.angleSnap15) DrawingGeometry.snap15Degrees(start, stroke.points.last()) else stroke.points.last()
                DrawingElement.ShapeElement(
                    id = stroke.id,
                    layerId = stroke.layerId,
                    shapeType = ShapeType.LINE,
                    start = start,
                    end = end,
                    colorArgb = stroke.colorArgb,
                    strokeWidth = stroke.strokeWidth,
                    alpha = stroke.alpha,
                    isFilled = false,
                    isDashed = stroke.isDashed,
                    linePattern = stroke.linePattern
                )
            }
            state.copy(activeElement = shape)
        }
    }

    fun expireOldLaserStrokes(nowMs: Long) {
        _uiState.update { state ->
            val expired = state.elements.any {
                it is DrawingElement.InkStroke && it.isLaser && it.createdAtMs > 0L && (nowMs - it.createdAtMs) > 2200L
            }
            if (!expired) return@update state
            state.copy(
                elements = state.elements.filterNot {
                    it is DrawingElement.InkStroke && it.isLaser && it.createdAtMs > 0L && (nowMs - it.createdAtMs) > 2200L
                }
            )
        }
    }

    fun finishStrokeOrErase() {
        val state = _uiState.value
        if (state.activeTool == DrawingTool.ERASER) {
            val erased = eraseBatchUndoPushed
            eraseBatchUndoPushed = false
            _uiState.update { it.copy(eraserCursorWorld = null) }
            if (erased) scheduleAutoSave()
            return
        }
        if (state.activeTool == DrawingTool.LASSO) {
            if (lassoMoveAnchorWorld != null) {
                lassoMoveAnchorWorld = null
                lassoMoveUndoPushed = false
                scheduleAutoSave()
            } else {
                val layerIds = state.layers.filter { it.isVisible && !it.isLocked }.map { it.id }.toSet()
                val sel = DrawingGeometry.selectByLasso(state.elements, layerIds, state.lassoPolygon)
                _uiState.update { it.copy(lassoSelection = sel, lassoPolygon = emptyList()) }
            }
            return
        }

        val active = state.activeElement ?: return
        val shouldCommit = when (active) {
            is DrawingElement.InkStroke -> active.points.isNotEmpty()
            is DrawingElement.ShapeElement -> (active.end - active.start).getDistance() > 3f / state.zoom
            is DrawingElement.TextElement,
            is DrawingElement.StickerElement,
            is DrawingElement.StickyNoteElement,
            is DrawingElement.ImageElement -> true
        }
        if (shouldCommit) {
            val isLaser = active is DrawingElement.InkStroke && active.isLaser
            _uiState.update { current ->
                val committed = if (isLaser) (active as DrawingElement.InkStroke).copy(createdAtMs = System.currentTimeMillis()) else active
                current.copy(
                    elements = current.elements + committed,
                    activeElement = null,
                    undoStack = if (isLaser) current.undoStack else (current.undoStack + listOf(current.elements)).takeLast(maxUndoSteps),
                    redoStack = if (isLaser) current.redoStack else emptyList()
                )
            }
            if (!isLaser) scheduleAutoSave()
        } else {
            _uiState.update { it.copy(activeElement = null) }
        }
    }

    fun duplicateLassoSelection() {
        _uiState.update { state ->
            val sel = state.lassoSelection ?: return@update state
            val cloned = state.elements.filter { it.id in sel.selectedIds }
                .map { DrawingGeometry.cloneElementWithNewId(it, nextElementId++, Offset(32f, 32f)) }
            if (cloned.isEmpty()) return@update state
            state.copy(
                elements = state.elements + cloned,
                undoStack = (state.undoStack + listOf(state.elements)).takeLast(maxUndoSteps),
                redoStack = emptyList(),
                lassoSelection = DrawingGeometry.computeSelectionBounds(cloned)
            )
        }
        scheduleAutoSave()
    }

    fun deleteLassoSelection() {
        _uiState.update { state ->
            val sel = state.lassoSelection ?: return@update state
            state.copy(
                elements = state.elements.filterNot { it.id in sel.selectedIds },
                undoStack = (state.undoStack + listOf(state.elements)).takeLast(maxUndoSteps),
                redoStack = emptyList(),
                lassoSelection = null
            )
        }
        scheduleAutoSave()
    }

    fun clearLassoSelection() {
        _uiState.update { it.copy(lassoSelection = null, lassoPolygon = emptyList()) }
    }

    fun cancelActiveStroke() {
        eraseBatchUndoPushed = false
        lassoMoveAnchorWorld = null
        lassoMoveUndoPushed = false
        _uiState.update { it.copy(activeElement = null, eraserCursorWorld = null, lassoPolygon = emptyList()) }
    }

    fun stylusEraseStart(worldPoint: Offset) {
        eraseBatchUndoPushed = false
        eraseAtPoints(listOf(worldPoint))
    }

    fun stylusEraseMove(worldPoints: List<Offset>) {
        if (worldPoints.isEmpty()) return
        eraseAtPoints(worldPoints)
    }

    fun stylusEraseFinish() {
        val erased = eraseBatchUndoPushed
        eraseBatchUndoPushed = false
        _uiState.update { it.copy(eraserCursorWorld = null) }
        if (erased) scheduleAutoSave()
    }

    private fun eraseAtPoints(worldPoints: List<Offset>) {
        _uiState.update { state ->
            val baseRadius = state.eraserWidth / 2f + (8f / state.zoom)
            val remaining = if (state.eraserMode == EraserMode.PIXEL) {
                state.elements.flatMap { el ->
                    DrawingGeometry.erasePixelFromElement(el, worldPoints, baseRadius) { nextElementId++ }
                }
            } else {
                state.elements.filterNot { el ->
                    worldPoints.any { pt -> DrawingGeometry.hitsElement(el, pt, baseRadius + el.strokeWidth / 2f) }
                }
            }
            val lastCursor = worldPoints.last()
            if (remaining == state.elements) {
                state.copy(eraserCursorWorld = lastCursor)
            } else {
                val nextUndo = if (!eraseBatchUndoPushed) {
                    eraseBatchUndoPushed = true
                    (state.undoStack + listOf(state.elements)).takeLast(maxUndoSteps)
                } else state.undoStack
                state.copy(
                    elements = remaining,
                    undoStack = nextUndo,
                    redoStack = emptyList(),
                    eraserCursorWorld = lastCursor
                )
            }
        }
    }

    fun openTextDraftAt(worldPoint: Offset) {
        val state = _uiState.value
        val hit = state.elements.asReversed().filterIsInstance<DrawingElement.TextElement>()
            .firstOrNull { DrawingGeometry.hitsTextBounds(it, worldPoint, 20f / state.zoom) }
        val draft = if (hit != null) {
            TextDraftState(hit.position, hit.id, hit.text, hit.fontSizeWorld, hit.hasBackdrop)
        } else {
            TextDraftState(worldPoint, null, "", state.textFontSize, true)
        }
        _uiState.update { it.copy(pendingTextDraft = draft) }
    }

    fun commitTextDraft(text: String, fontSize: Float, hasBackdrop: Boolean) {
        val trimmed = text.trim()
        val state = _uiState.value
        val draft = state.pendingTextDraft ?: return
        val clamped = fontSize.coerceIn(14f, 72f)
        _uiState.update { cur ->
            val nextUndo = (cur.undoStack + listOf(cur.elements)).takeLast(maxUndoSteps)
            if (draft.editingElementId != null) {
                val updated = if (trimmed.isEmpty()) cur.elements.filterNot { it.id == draft.editingElementId }
                else cur.elements.map { el ->
                    if (el.id == draft.editingElementId && el is DrawingElement.TextElement) {
                        el.copy(text = trimmed, fontSizeWorld = clamped, colorArgb = cur.selectedColor.toArgb(), alpha = cur.inkOpacity, hasBackdrop = hasBackdrop)
                    } else el
                }
                cur.copy(elements = updated, undoStack = nextUndo, redoStack = emptyList(), pendingTextDraft = null, textFontSize = clamped)
            } else if (trimmed.isNotEmpty()) {
                val el = DrawingElement.TextElement(
                    id = nextElementId++,
                    layerId = cur.activeLayerId,
                    text = trimmed,
                    position = draft.worldPosition,
                    fontSizeWorld = clamped,
                    colorArgb = cur.selectedColor.toArgb(),
                    alpha = cur.inkOpacity,
                    hasBackdrop = hasBackdrop
                )
                cur.copy(elements = cur.elements + el, undoStack = nextUndo, redoStack = emptyList(), pendingTextDraft = null, textFontSize = clamped)
            } else {
                cur.copy(pendingTextDraft = null)
            }
        }
        scheduleAutoSave()
    }

    fun dismissTextDraft() = _uiState.update { it.copy(pendingTextDraft = null) }

    fun openStickyDraftAt(worldPoint: Offset) {
        val state = _uiState.value
        val hit = state.elements.asReversed().filterIsInstance<DrawingElement.StickyNoteElement>()
            .firstOrNull { DrawingGeometry.hitsStickyBounds(it, worldPoint, 16f / state.zoom) }
        val draft = if (hit != null) {
            StickyNoteDraftState(hit.position, hit.id, hit.text, hit.colorArgb)
        } else {
            StickyNoteDraftState(worldPoint - Offset(110f, 80f), null, "", state.activeStickyColorArgb)
        }
        _uiState.update { it.copy(pendingStickyDraft = draft) }
    }

    fun commitStickyDraft(text: String, colorArgb: Int) {
        val trimmed = text.trim()
        val state = _uiState.value
        val draft = state.pendingStickyDraft ?: return
        _uiState.update { cur ->
            val nextUndo = (cur.undoStack + listOf(cur.elements)).takeLast(maxUndoSteps)
            if (draft.editingElementId != null) {
                val updated = if (trimmed.isEmpty()) cur.elements.filterNot { it.id == draft.editingElementId }
                else cur.elements.map { el ->
                    if (el.id == draft.editingElementId && el is DrawingElement.StickyNoteElement) {
                        el.copy(text = trimmed, colorArgb = colorArgb)
                    } else el
                }
                cur.copy(elements = updated, undoStack = nextUndo, redoStack = emptyList(), pendingStickyDraft = null, activeStickyColorArgb = colorArgb)
            } else if (trimmed.isNotEmpty()) {
                val el = DrawingElement.StickyNoteElement(
                    id = nextElementId++,
                    layerId = cur.activeLayerId,
                    text = trimmed,
                    position = draft.worldPosition,
                    colorArgb = colorArgb
                )
                cur.copy(elements = cur.elements + el, undoStack = nextUndo, redoStack = emptyList(), pendingStickyDraft = null, activeStickyColorArgb = colorArgb)
            } else {
                cur.copy(pendingStickyDraft = null)
            }
        }
        scheduleAutoSave()
    }

    fun dismissStickyDraft() = _uiState.update { it.copy(pendingStickyDraft = null) }

    fun insertImageOnPage(context: Context, bitmap: Bitmap) {
        val appContext = context.applicationContext
        viewModelScope.launch {
            val savedPath = withContext(Dispatchers.IO) {
                runCatching {
                    val dir = File(appContext.filesDir, "canvas_images").apply { mkdirs() }
                    val file = File(dir, "img_${System.currentTimeMillis()}.png")
                    FileOutputStream(file).use { out ->
                        bitmap.compress(Bitmap.CompressFormat.PNG, 94, out)
                    }
                    file.absolutePath
                }.getOrNull()
            } ?: return@launch

            val state = _uiState.value
            val aspect = (bitmap.height.toFloat() / bitmap.width.toFloat().coerceAtLeast(1f)).coerceIn(0.25f, 3.0f)
            val widthWorld = 380f
            val heightWorld = widthWorld * aspect
            val centerWorld = if (viewportSize.width > 0 && viewportSize.height > 0) {
                Offset(
                    x = (viewportSize.width / 2f - state.panOffset.x) / state.zoom - widthWorld / 2f,
                    y = (viewportSize.height / 2f - state.panOffset.y) / state.zoom - heightWorld / 2f
                )
            } else {
                Offset(-widthWorld / 2f, -heightWorld / 2f)
            }
            val imgEl = DrawingElement.ImageElement(
                id = nextElementId++,
                layerId = state.activeLayerId,
                localPath = savedPath,
                position = centerWorld,
                widthWorld = widthWorld,
                heightWorld = heightWorld
            )
            _uiState.update { cur ->
                cur.copy(
                    elements = cur.elements + imgEl,
                    undoStack = (cur.undoStack + listOf(cur.elements)).takeLast(maxUndoSteps),
                    redoStack = emptyList(),
                    selectedObjectId = imgEl.id
                )
            }
            scheduleAutoSave()
        }
    }

    fun undo() {
        _uiState.update { state ->
            if (state.undoStack.isEmpty()) return@update state
            state.copy(
                elements = state.undoStack.last(),
                undoStack = state.undoStack.dropLast(1),
                redoStack = (state.redoStack + listOf(state.elements)).takeLast(maxUndoSteps),
                lassoSelection = null
            )
        }
        scheduleAutoSave()
    }

    fun redo() {
        _uiState.update { state ->
            if (state.redoStack.isEmpty()) return@update state
            state.copy(
                elements = state.redoStack.last(),
                undoStack = (state.undoStack + listOf(state.elements)).takeLast(maxUndoSteps),
                redoStack = state.redoStack.dropLast(1),
                lassoSelection = null
            )
        }
        scheduleAutoSave()
    }

    fun toggleAutoCorrectPen() {
        _uiState.update { it.copy(autoCorrectPenEnabled = !it.autoCorrectPenEnabled, pendingHandwriting = null) }
    }

    fun setHandwritingLanguageTag(tag: String) {
        _uiState.update { it.copy(handwritingLanguageTag = tag) }
    }

    fun recognizeAndAutoCorrectStrokes(
        context: Context,
        strokeIds: Set<Long>? = null,
        fallbackLanguage: AppLanguage = AppLanguage.EN,
        onNoneFound: () -> Unit = {},
    ) {
        val state = _uiState.value
        val targetStrokes = if (!strokeIds.isNullOrEmpty()) {
            state.elements.filterIsInstance<DrawingElement.InkStroke>()
                .filter { it.id in strokeIds && !it.isLaser && it.points.isNotEmpty() }
        } else {
            val sel = state.lassoSelection
            if (sel != null) {
                state.elements.filterIsInstance<DrawingElement.InkStroke>()
                    .filter { it.id in sel.selectedIds && !it.isLaser && it.points.isNotEmpty() }
            } else {
                state.elements.filterIsInstance<DrawingElement.InkStroke>()
                    .filter { !it.isLaser && it.points.isNotEmpty() }
                    .takeLast(8)
            }
        }
        if (targetStrokes.isEmpty()) {
            onNoneFound()
            return
        }
        viewModelScope.launch {
            val engine = HandwritingAutoCorrectEngine(context.applicationContext)
            val result = engine.recognizeAndAutoCorrect(
                elements = targetStrokes,
                languageTag = state.handwritingLanguageTag,
                fallbackAppLanguage = fallbackLanguage
            )
            if (result == null || result.correctedText.isBlank()) {
                onNoneFound()
                return@launch
            }
            val minX = targetStrokes.flatMap { it.points }.minOf { it.x }
            val minY = targetStrokes.flatMap { it.points }.minOf { it.y }
            val maxY = targetStrokes.flatMap { it.points }.maxOf { it.y }
            val estFont = (maxY - minY).coerceIn(22f, 54f)
            _uiState.update { cur ->
                cur.copy(
                    pendingHandwriting = PendingHandwritingResult(
                        sourceStrokeIds = targetStrokes.map { it.id }.toSet(),
                        rawText = result.rawText,
                        correctedText = result.correctedText,
                        languageTag = result.languageTag,
                        worldX = minX,
                        worldY = maxY,
                        fontSizeWorld = estFont,
                        colorArgb = targetStrokes.last().colorArgb,
                        usedMlKit = result.usedMlKit
                    )
                )
            }
        }
    }

    fun acceptPendingHandwriting(customEditedText: String? = null) {
        val pending = _uiState.value.pendingHandwriting ?: return
        val finalRaw = customEditedText ?: pending.correctedText
        val cleanText = TextAutoCorrector.autoCorrect(finalRaw, pending.languageTag).ifBlank { finalRaw.trim() }
        if (cleanText.isBlank()) {
            dismissPendingHandwriting()
            return
        }
        _uiState.update { state ->
            val nextUndo = (state.undoStack + listOf(state.elements)).takeLast(maxUndoSteps)
            val remaining = state.elements.filterNot { it.id in pending.sourceStrokeIds }
            val textEl = DrawingElement.TextElement(
                id = nextElementId++,
                layerId = state.activeLayerId,
                text = cleanText,
                position = Offset(pending.worldX, pending.worldY),
                fontSizeWorld = pending.fontSizeWorld,
                colorArgb = pending.colorArgb,
                alpha = state.inkOpacity,
                hasBackdrop = true
            )
            state.copy(
                elements = remaining + textEl,
                undoStack = nextUndo,
                redoStack = emptyList(),
                pendingHandwriting = null,
                lassoSelection = null
            )
        }
        scheduleAutoSave()
    }

    fun dismissPendingHandwriting() {
        _uiState.update { it.copy(pendingHandwriting = null) }
    }

    fun clearPageInk() {
        _uiState.update { state ->
            if (state.elements.isEmpty()) return@update state
            state.copy(
                elements = emptyList(),
                activeElement = null,
                undoStack = (state.undoStack + listOf(state.elements)).takeLast(maxUndoSteps),
                redoStack = emptyList(),
                lassoSelection = null,
                pendingHandwriting = null
            )
        }
        scheduleAutoSave()
    }
}
