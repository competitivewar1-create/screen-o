package com.example.viewmodel

import android.content.Context
import android.graphics.RectF
import android.net.Uri
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.IntSize
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.DrawingSerializer
import com.example.data.LocalStudySuiteRepository
import com.example.data.StudySuiteRepository
import com.example.data.local.PanDrawDatabase
import com.example.model.CanvasLayer
import com.example.model.CanvasStyle
import com.example.model.DrawingElement
import com.example.model.DrawingTool
import com.example.model.EraserMode
import com.example.model.LaserMode
import com.example.model.LinePattern
import com.example.model.OverlayPhoto
import com.example.model.PdfBookmarkItem
import com.example.model.PdfDocumentSummary
import com.example.model.PdfReadingMode
import com.example.model.PdfReadingTheme
import com.example.model.PenStyle
import com.example.model.ShapeType
import com.example.model.TextDraftState
import com.example.platform.ShapeRecognitionEngine
import com.example.ui.theme.StudioVermilion
import com.example.util.PdfExportResult
import com.example.util.PdfUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.min

data class PdfEditorUiState(
    val documentId: Long? = null,
    val title: String = "PDF Studio",
    val filePath: String = "",
    val pageCount: Int = 0,
    val currentPageIndex: Int = 0,
    val renderedPagePhoto: OverlayPhoto? = null,
    val annotationsByPage: Map<Int, List<DrawingElement>> = emptyMap(),
    val pageUndoStacks: Map<Int, List<List<DrawingElement>>> = emptyMap(),
    val pageRedoStacks: Map<Int, List<List<DrawingElement>>> = emptyMap(),
    val activeElement: DrawingElement? = null,
    val activeTool: DrawingTool = DrawingTool.PEN,
    val activePenStyle: PenStyle = PenStyle.NORMAL,
    val activeLinePattern: LinePattern = LinePattern.SOLID,
    val laserMode: LaserMode = LaserMode.SINGLE_COLOR,
    val eraserMode: EraserMode = EraserMode.STROKE,
    val activeShape: ShapeType = ShapeType.ARROW,
    val activeSticker: String = "⭐",
    val shapeFilled: Boolean = false,
    val shapeAspectLocked: Boolean = false,
    val angleSnap15: Boolean = true,
    val dashedStroke: Boolean = false,
    val selectedColor: Color = StudioVermilion,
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
    val eraserCursorWorld: Offset? = null,
    val pendingTextDraft: TextDraftState? = null,
    val isLoadingPage: Boolean = false,
    val isImporting: Boolean = false,
    val isExporting: Boolean = false,
    val lastSavedAt: Long? = null,
    val readingMode: PdfReadingMode = PdfReadingMode.CONTINUOUS,
    val readingTheme: PdfReadingTheme = PdfReadingTheme.DAY,
    val isAnnotateMode: Boolean = false,
    val isSmartCropEnabled: Boolean = false,
    val bookmarks: List<PdfBookmarkItem> = emptyList(),
    val pageThumbnails: Map<Int, ImageBitmap> = emptyMap(),
    val renderedPagesCache: Map<Int, OverlayPhoto> = emptyMap(),
    val cropBoundsByPage: Map<Int, RectF> = emptyMap(),
) {
    val currentElements: List<DrawingElement>
        get() = annotationsByPage[currentPageIndex].orEmpty()

    val canUndo: Boolean
        get() = pageUndoStacks[currentPageIndex].orEmpty().isNotEmpty()

    val canRedo: Boolean
        get() = pageRedoStacks[currentPageIndex].orEmpty().isNotEmpty()

    val isCurrentPageBookmarked: Boolean
        get() = bookmarks.any { it.pageIndex == currentPageIndex }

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

class PdfStudioViewModel(
    private val repository: StudySuiteRepository? = null,
) : ViewModel() {

    private val _uiState = MutableStateFlow(PdfEditorUiState())
    val uiState: StateFlow<PdfEditorUiState> = _uiState.asStateFlow()

    val pdfDocuments: StateFlow<List<PdfDocumentSummary>> =
        repository?.pdfDocuments?.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        ) ?: MutableStateFlow(emptyList())

    private var nextElementId = 1L
    private var viewportSize = IntSize.Zero
    private var eraseBatchUndoPushed = false
    private var eraseBatchPage: Int? = null
    private var eraseBatchPreSnapshot: List<DrawingElement>? = null
    private var readingModeBeforeAnnotate: PdfReadingMode? = null
    private var maxUndoSteps = 30
    private var activePageLoadJob: Job? = null
    private var activePageLoadToken: Long = 0L
    val defaultLayers = listOf(CanvasLayer(id = 1L, name = "Annotations"))

    companion object {
        private const val MIN_ZOOM = 0.25f
        private const val MAX_ZOOM = 8.0f
        private const val MAX_CACHED_PAGES = 10
        private const val DEFAULT_RENDER_WIDTH_PX = 2200
        private const val MAX_DYNAMIC_RENDER_WIDTH_PX = 3400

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
                    return PdfStudioViewModel(repo) as T
                }
            }
    }

    fun importPdf(uri: Uri, onResult: (Long?) -> Unit) {
        val repo = repository ?: return onResult(null)
        _uiState.update { it.copy(isImporting = true) }
        viewModelScope.launch {
            val entity = repo.importPdf(uri)
            _uiState.update { it.copy(isImporting = false) }
            if (entity != null) {
                openPdf(entity.id)
                onResult(entity.id)
            } else {
                onResult(null)
            }
        }
    }

    fun renamePdf(id: Long, title: String) {
        val repo = repository ?: return
        val clean = title.trim().ifBlank { return }
        viewModelScope.launch {
            repo.renamePdf(id, clean)
            if (_uiState.value.documentId == id) {
                _uiState.update { it.copy(title = clean) }
            }
        }
    }

    fun movePdfToFolder(id: Long, folderId: Long?) {
        val repo = repository ?: return
        viewModelScope.launch { repo.movePdfToFolder(id, folderId) }
    }

    fun toggleFavoritePdf(id: Long) {
        val repo = repository ?: return
        viewModelScope.launch { repo.toggleFavoritePdf(id) }
    }

    fun deletePdf(id: Long) {
        val repo = repository ?: return
        viewModelScope.launch {
            repo.deletePdf(id)
        }
    }

    fun openPdf(id: Long, onLoaded: (Boolean) -> Unit = {}) {
        val repo = repository ?: return onLoaded(false)
        _uiState.update { it.copy(isLoadingPage = true) }
        viewModelScope.launch {
            val entity = repo.getPdfDocument(id)
            if (entity == null) {
                _uiState.update { it.copy(isLoadingPage = false) }
                onLoaded(false)
                return@launch
            }
            val decodedMap = DrawingSerializer.decodePdfAnnotations(entity.annotationsMapJson)
            val decodedBookmarks = DrawingSerializer.decodePdfBookmarks(entity.bookmarksJson)
            val restoredMode = PdfReadingMode.entries.firstOrNull { it.name == entity.readingMode }
                ?: PdfReadingMode.CONTINUOUS
            val restoredTheme = PdfReadingTheme.entries.firstOrNull { it.name == entity.readingTheme }
                ?: PdfReadingTheme.DAY
            val maxId = decodedMap.values.flatten().maxOfOrNull { it.id } ?: 0L
            nextElementId = maxId + 1L
            val startPage = entity.lastOpenedPage.coerceIn(0, (entity.pageCount - 1).coerceAtLeast(0))

            readingModeBeforeAnnotate = null
            eraseBatchUndoPushed = false
            eraseBatchPage = null
            eraseBatchPreSnapshot = null
            activePageLoadJob?.cancel()
            activePageLoadToken++
            loadingPagesInFlight.clear()
            _uiState.update { current ->
                current.copy(
                    documentId = entity.id,
                    title = entity.title,
                    filePath = entity.filePath,
                    pageCount = entity.pageCount,
                    currentPageIndex = startPage,
                    renderedPagePhoto = null,
                    annotationsByPage = decodedMap,
                    bookmarks = decodedBookmarks,
                    readingMode = restoredMode,
                    readingTheme = restoredTheme,
                    isAnnotateMode = false,
                    pageThumbnails = emptyMap(),
                    renderedPagesCache = emptyMap(),
                    cropBoundsByPage = emptyMap(),
                    pageUndoStacks = emptyMap(),
                    pageRedoStacks = emptyMap(),
                    activeElement = null,
                    pendingTextDraft = null,
                    eraserCursorWorld = null
                )
            }
            requestLoadPageBitmap(entity.filePath, startPage)
            onLoaded(true)
        }
    }

    fun goToPage(index: Int) {
        val state = _uiState.value
        if (state.pageCount <= 0) return
        val clamped = index.coerceIn(0, state.pageCount - 1)
        if (clamped == state.currentPageIndex) return
        val cached = state.renderedPagesCache[clamped]
        activePageLoadJob?.cancel()
        activePageLoadToken++
        eraseBatchUndoPushed = false
        eraseBatchPage = null
        eraseBatchPreSnapshot = null
        _uiState.update {
            it.copy(
                currentPageIndex = clamped,
                renderedPagePhoto = cached,
                activeElement = null,
                pendingTextDraft = null,
                eraserCursorWorld = null,
                isLoadingPage = cached == null
            )
        }
        persistCurrentPdf()
        if (cached == null) {
            requestLoadPageBitmap(state.filePath, clamped)
        } else {
            fitPageToViewport()
        }
    }

    fun jumpToPage(index: Int) {
        goToPage(index)
    }

    fun updateVisibleContinuousPage(index: Int) {
        val state = _uiState.value
        if (state.pageCount <= 0) return
        val clamped = index.coerceIn(0, state.pageCount - 1)
        if (clamped == state.currentPageIndex) return
        val cached = state.renderedPagesCache[clamped]
        _uiState.update {
            it.copy(
                currentPageIndex = clamped,
                renderedPagePhoto = cached ?: it.renderedPagePhoto
            )
        }
    }

    fun nextPage() = goToPage(_uiState.value.currentPageIndex + 1)

    fun previousPage() = goToPage(_uiState.value.currentPageIndex - 1)

    fun setReadingMode(mode: PdfReadingMode) {
        readingModeBeforeAnnotate = null
        _uiState.update {
            it.copy(
                readingMode = mode,
                isAnnotateMode = if (mode == PdfReadingMode.CONTINUOUS) false else it.isAnnotateMode
            )
        }
        persistCurrentPdf()
        if (mode == PdfReadingMode.SINGLE_PAGE) {
            val s = _uiState.value
            if (s.filePath.isNotBlank()) {
                val cached = s.renderedPagesCache[s.currentPageIndex]
                if (cached != null) {
                    _uiState.update { it.copy(renderedPagePhoto = cached, isLoadingPage = false) }
                    fitPageToViewport()
                } else {
                    requestLoadPageBitmap(s.filePath, s.currentPageIndex)
                }
            }
        }
    }

    fun setReadingTheme(theme: PdfReadingTheme) {
        _uiState.update { it.copy(readingTheme = theme) }
        persistCurrentPdf()
    }

    fun cycleReadingTheme() {
        val entries = PdfReadingTheme.entries
        val next = entries[(_uiState.value.readingTheme.ordinal + 1) % entries.size]
        setReadingTheme(next)
    }

    fun toggleAnnotateMode(
        enabled: Boolean = !_uiState.value.isAnnotateMode,
        targetPageIndex: Int? = null,
    ) {
        val state = _uiState.value
        val desiredPage = if (targetPageIndex != null && state.pageCount > 0) {
            targetPageIndex.coerceIn(0, state.pageCount - 1)
        } else {
            state.currentPageIndex
        }
        val pageChanged = desiredPage != state.currentPageIndex
        val targetReadingMode = if (enabled) {
            if (!state.isAnnotateMode) {
                readingModeBeforeAnnotate = state.readingMode
            }
            PdfReadingMode.SINGLE_PAGE
        } else {
            val restored = readingModeBeforeAnnotate ?: state.readingMode
            readingModeBeforeAnnotate = null
            restored
        }
        val cachedForDesired = if (enabled) state.renderedPagesCache[desiredPage] else null
        eraseBatchUndoPushed = false
        eraseBatchPage = null
        eraseBatchPreSnapshot = null
        if (enabled && pageChanged) {
            activePageLoadJob?.cancel()
            activePageLoadToken++
        }
        _uiState.update {
            it.copy(
                currentPageIndex = desiredPage,
                isAnnotateMode = enabled,
                readingMode = targetReadingMode,
                renderedPagePhoto = if (enabled) cachedForDesired else it.renderedPagePhoto,
                isLoadingPage = enabled && state.filePath.isNotBlank() && cachedForDesired == null,
                activeTool = if (enabled && it.activeTool == DrawingTool.PAN) DrawingTool.PEN else it.activeTool,
                activeElement = null,
                eraserCursorWorld = null,
                pendingTextDraft = if (!enabled || pageChanged) null else it.pendingTextDraft
            )
        }
        if (enabled && state.filePath.isNotBlank()) {
            if (cachedForDesired != null) {
                fitPageToViewport()
            } else {
                requestLoadPageBitmap(state.filePath, desiredPage)
            }
        } else if (!enabled) {
            persistCurrentPdf()
        }
    }

    fun toggleBookmarkForCurrentPage(customLabel: String? = null) {
        val page = _uiState.value.currentPageIndex
        _uiState.update { state ->
            val exists = state.bookmarks.any { it.pageIndex == page }
            val updated = if (exists && customLabel.isNullOrBlank()) {
                state.bookmarks.filterNot { it.pageIndex == page }
            } else {
                val label = customLabel?.trim()?.takeIf { it.isNotEmpty() } ?: "Page ${page + 1}"
                (state.bookmarks.filterNot { it.pageIndex == page } +
                    PdfBookmarkItem(pageIndex = page, label = label))
                    .sortedBy { it.pageIndex }
            }
            state.copy(bookmarks = updated)
        }
        persistCurrentPdf()
    }

    fun removeBookmark(pageIndex: Int) {
        _uiState.update { state ->
            state.copy(bookmarks = state.bookmarks.filterNot { it.pageIndex == pageIndex })
        }
        persistCurrentPdf()
    }

    fun renameBookmark(pageIndex: Int, newLabel: String) {
        val clean = newLabel.trim().ifBlank { return }
        _uiState.update { state ->
            val updated = state.bookmarks.map { bm ->
                if (bm.pageIndex == pageIndex) bm.copy(label = clean) else bm
            }
            state.copy(bookmarks = updated)
        }
        persistCurrentPdf()
    }

    fun toggleSmartCrop() {
        val next = !_uiState.value.isSmartCropEnabled
        _uiState.update { it.copy(isSmartCropEnabled = next) }
        if (next) {
            val cached = _uiState.value.renderedPagesCache
            viewModelScope.launch {
                val computed = withContext(Dispatchers.Default) {
                    cached.mapValues { (_, photo) -> PdfUtils.detectContentCropMargins(photo.bitmap) }
                }
                _uiState.update { cur ->
                    cur.copy(cropBoundsByPage = cur.cropBoundsByPage + computed)
                }
            }
        }
    }

    private val loadingPagesInFlight = mutableSetOf<Int>()
    private var preferredPageWidthPx: Int = DEFAULT_RENDER_WIDTH_PX

    fun updatePdfRenderWidth(viewportWidthPx: Int, zoomFactor: Float = 1f) {
        if (viewportWidthPx <= 0) return
        val raw = (viewportWidthPx * zoomFactor.coerceIn(1f, 2.5f) * 1.15f).toInt()
        val bucketed = (((raw + 255) / 256) * 256).coerceIn(1800, MAX_DYNAMIC_RENDER_WIDTH_PX)
        if (bucketed > preferredPageWidthPx || bucketed < preferredPageWidthPx - 512) {
            preferredPageWidthPx = bucketed
        }
    }

    fun ensureHighResPage(pageIndex: Int, zoomFactor: Float = 1f) {
        val state = _uiState.value
        if (state.filePath.isBlank() || pageIndex !in 0 until state.pageCount) return
        val desired = (preferredPageWidthPx * zoomFactor.coerceIn(1f, 1.6f)).toInt()
            .coerceIn(DEFAULT_RENDER_WIDTH_PX, MAX_DYNAMIC_RENDER_WIDTH_PX)
        val cached = state.renderedPagesCache[pageIndex]
        if (cached != null && cached.bitmap.width >= (desired * 0.80f).toInt()) return
        loadPageForContinuousView(pageIndex, requestedWidthPx = desired, forceUpgrade = true)
    }

    fun loadPageForContinuousView(
        pageIndex: Int,
        requestedWidthPx: Int = preferredPageWidthPx,
        forceUpgrade: Boolean = false,
    ) {
        val state = _uiState.value
        if (state.filePath.isBlank() || pageIndex !in 0 until state.pageCount) return
        val targetW = requestedWidthPx.coerceIn(1800, MAX_DYNAMIC_RENDER_WIDTH_PX)
        val existing = state.renderedPagesCache[pageIndex]
        if (existing != null && (!forceUpgrade || existing.bitmap.width >= (targetW * 0.82f).toInt())) return
        if (!loadingPagesInFlight.add(pageIndex)) return
        viewModelScope.launch {
            try {
                val rendered = PdfUtils.renderPdfPage(state.filePath, pageIndex, targetWidthPx = targetW)
                val photo = rendered?.let { r ->
                    val worldW = PdfUtils.PDF_PAGE_WORLD_WIDTH
                    val aspect = r.intrinsicHeight.toFloat() / r.intrinsicWidth.coerceAtLeast(1).toFloat()
                    OverlayPhoto(
                        bitmap = r.bitmap,
                        imageBitmap = r.bitmap.asImageBitmap(),
                        worldWidth = worldW,
                        worldHeight = worldW * aspect,
                        opacity = 1f,
                        isVisible = true
                    )
                }
                if (photo != null) {
                    val cropRect = if (_uiState.value.isSmartCropEnabled) {
                        withContext(Dispatchers.Default) { PdfUtils.detectContentCropMargins(photo.bitmap) }
                    } else null
                    _uiState.update { current ->
                        if (current.filePath == state.filePath) {
                            val prev = current.renderedPagesCache[pageIndex]
                            val keepNew = prev == null || photo.bitmap.width >= prev.bitmap.width
                            val updatedCache = if (keepNew) {
                                prunePageCache(
                                    cache = current.renderedPagesCache + (pageIndex to photo),
                                    preservePage = current.currentPageIndex
                                )
                            } else {
                                current.renderedPagesCache
                            }
                            val updatedPhoto = if (keepNew && current.currentPageIndex == pageIndex) {
                                photo
                            } else current.renderedPagePhoto
                            current.copy(
                                renderedPagesCache = updatedCache,
                                cropBoundsByPage = if (keepNew && cropRect != null) current.cropBoundsByPage + (pageIndex to cropRect) else current.cropBoundsByPage,
                                renderedPagePhoto = updatedPhoto,
                                isLoadingPage = if (current.currentPageIndex == pageIndex && updatedPhoto != null) false else current.isLoadingPage
                            )
                        } else current
                    }
                }
            } finally {
                loadingPagesInFlight.remove(pageIndex)
            }
        }
    }

    private fun prunePageCache(
        cache: Map<Int, OverlayPhoto>,
        preservePage: Int,
    ): Map<Int, OverlayPhoto> {
        if (cache.size <= MAX_CACHED_PAGES) return cache
        val sortedByDistance = cache.keys.sortedBy { kotlin.math.abs(it - preservePage) }
        val keepKeys = sortedByDistance.take(MAX_CACHED_PAGES).toSet()
        return cache.filterKeys { it in keepKeys }
    }

    fun loadThumbnails() {
        val state = _uiState.value
        if (state.filePath.isBlank() || state.pageCount <= 0) return
        viewModelScope.launch {
            val filePath = state.filePath
            val total = state.pageCount.coerceAtMost(80)
            for (idx in 0 until total) {
                if (_uiState.value.filePath != filePath) break
                if (_uiState.value.pageThumbnails.containsKey(idx)) continue
                val rendered = PdfUtils.renderPdfPage(filePath, idx, targetWidthPx = 280)
                if (rendered != null) {
                    val bmp = rendered.bitmap.asImageBitmap()
                    _uiState.update { cur ->
                        if (cur.filePath == filePath) {
                            cur.copy(pageThumbnails = cur.pageThumbnails + (idx to bmp))
                        } else cur
                    }
                }
            }
        }
    }

    private fun requestLoadPageBitmap(filePath: String, pageIndex: Int) {
        if (filePath.isBlank()) return
        val token = ++activePageLoadToken
        activePageLoadJob?.cancel()
        activePageLoadJob = viewModelScope.launch {
            loadPageBitmap(filePath, pageIndex, token)
        }
    }

    private suspend fun loadPageBitmap(filePath: String, pageIndex: Int, token: Long) {
        val targetW = preferredPageWidthPx.coerceIn(DEFAULT_RENDER_WIDTH_PX, MAX_DYNAMIC_RENDER_WIDTH_PX)
        val rendered = PdfUtils.renderPdfPage(filePath, pageIndex, targetWidthPx = targetW)
        val photo = rendered?.let { r ->
            val worldW = PdfUtils.PDF_PAGE_WORLD_WIDTH
            val aspect = r.intrinsicHeight.toFloat() / r.intrinsicWidth.coerceAtLeast(1).toFloat()
            OverlayPhoto(
                bitmap = r.bitmap,
                imageBitmap = r.bitmap.asImageBitmap(),
                worldWidth = worldW,
                worldHeight = worldW * aspect,
                opacity = 1f,
                isVisible = true
            )
        }
        var shouldFit = false
        _uiState.update { current ->
            if (current.filePath != filePath) return@update current
            val updatedCache = if (photo != null) {
                prunePageCache(current.renderedPagesCache + (pageIndex to photo), current.currentPageIndex)
            } else {
                current.renderedPagesCache
            }
            if (token == activePageLoadToken && current.currentPageIndex == pageIndex) {
                shouldFit = photo != null
                current.copy(
                    renderedPagePhoto = photo,
                    renderedPagesCache = updatedCache,
                    isLoadingPage = false
                )
            } else {
                current.copy(renderedPagesCache = updatedCache)
            }
        }
        if (shouldFit) fitPageToViewport()
    }

    fun onViewportSized(size: IntSize) {
        if (size.width <= 0 || size.height <= 0) return
        val changed = viewportSize != size
        viewportSize = size
        updatePdfRenderWidth(size.width, 1f)
        if (changed) fitPageToViewport()
    }

    fun fitPageToViewport() {
        val photo = _uiState.value.renderedPagePhoto
        if (photo == null || viewportSize.width <= 0 || viewportSize.height <= 0) return
        val usableW = viewportSize.width * 0.90f
        val usableH = viewportSize.height * 0.76f
        val fitZoom = min(usableW / photo.worldWidth, usableH / photo.worldHeight).coerceIn(MIN_ZOOM, 3f)
        val center = Offset(viewportSize.width / 2f, viewportSize.height / 2f)
        _uiState.update { it.copy(zoom = fitZoom, panOffset = center) }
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

    fun selectTool(tool: DrawingTool) {
        _uiState.update { it.copy(activeTool = tool, eraserCursorWorld = null) }
    }

    fun selectPenStyle(style: PenStyle) {
        _uiState.update { it.copy(activeTool = DrawingTool.PEN, activePenStyle = style) }
    }

    fun selectLinePattern(pattern: LinePattern) {
        _uiState.update { it.copy(activeLinePattern = pattern, dashedStroke = pattern == LinePattern.DASHED) }
    }

    fun selectEraserMode(mode: EraserMode) {
        _uiState.update { it.copy(activeTool = DrawingTool.ERASER, eraserMode = mode) }
    }

    fun selectSticker(glyph: String) {
        _uiState.update { it.copy(activeTool = DrawingTool.STICKER, activeSticker = glyph) }
    }

    fun selectShape(shape: ShapeType) {
        _uiState.update { it.copy(activeTool = DrawingTool.SHAPE, activeShape = shape) }
    }

    fun selectUnderlineTool() {
        _uiState.update {
            it.copy(
                activeTool = DrawingTool.SHAPE,
                activeShape = ShapeType.UNDERLINE,
                shapeFilled = false
            )
        }
    }

    fun toggleShapeFilled() = _uiState.update { it.copy(shapeFilled = !it.shapeFilled) }
    fun toggleShapeAspectLocked() = _uiState.update { it.copy(shapeAspectLocked = !it.shapeAspectLocked) }
    fun toggleAngleSnap15() = _uiState.update { it.copy(angleSnap15 = !it.angleSnap15) }
    fun toggleDashedStroke() = _uiState.update {
        val next = !it.dashedStroke
        it.copy(dashedStroke = next, activeLinePattern = if (next) LinePattern.DASHED else LinePattern.SOLID)
    }

    fun selectColor(color: Color) {
        _uiState.update { state ->
            val nextTool = if (state.activeTool == DrawingTool.PAN || state.activeTool == DrawingTool.ERASER) {
                DrawingTool.PEN
            } else state.activeTool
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
        when (state.activeTool) {
            DrawingTool.PAN, DrawingTool.LASSO, DrawingTool.STICKY_NOTE -> Unit
            DrawingTool.TEXT -> openTextDraftAt(worldPoint)
            DrawingTool.STICKER -> _uiState.update {
                it.copy(
                    activeElement = DrawingElement.StickerElement(
                        id = nextElementId++,
                        layerId = 1L,
                        glyph = state.activeSticker,
                        position = worldPoint,
                        sizeWorld = (state.penWidth * 8f).coerceIn(38f, 96f)
                    )
                )
            }
            DrawingTool.LASER -> _uiState.update {
                it.copy(
                    activeElement = DrawingElement.InkStroke(
                        id = nextElementId++,
                        layerId = 1L,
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
                        layerId = 1L,
                        points = listOf(worldPoint),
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
                        layerId = 1L,
                        points = listOf(worldPoint),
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
                        layerId = 1L,
                        points = listOf(worldPoint),
                        colorArgb = state.selectedColor.toArgb(),
                        strokeWidth = state.highlighterWidth,
                        alpha = state.highlighterOpacity,
                        isHighlighter = true
                    )
                )
            }
            DrawingTool.SHAPE -> {
                val resolvedPattern = if (state.dashedStroke && state.activeLinePattern == LinePattern.SOLID) LinePattern.DASHED else state.activeLinePattern
                _uiState.update {
                    it.copy(
                        activeElement = DrawingElement.ShapeElement(
                            id = nextElementId++,
                            layerId = 1L,
                            shapeType = state.activeShape,
                            start = worldPoint,
                            end = worldPoint,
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
                    clearCurrentPage()
                } else {
                    eraseBatchUndoPushed = false
                    eraseBatchPage = null
                    eraseBatchPreSnapshot = null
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
        val active = state.activeElement ?: return
        val updated = when (active) {
            is DrawingElement.InkStroke -> {
                val minStep = 1.1f / state.zoom
                val mutable = active.points.toMutableList()
                var last = mutable.lastOrNull()
                for (pt in worldPoints) {
                    if (last == null || (pt - last).getDistance() >= minStep) {
                        mutable.add(pt)
                        last = pt
                    }
                }
                if (mutable.size == active.points.size) return
                active.copy(points = mutable)
            }
            is DrawingElement.ShapeElement -> {
                val endPt = DrawingGeometry.constrainShapeEnd(
                    start = active.start,
                    rawEnd = worldPoints.last(),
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
                val end = if (state.angleSnap15) {
                    DrawingGeometry.snap15Degrees(start, stroke.points.last())
                } else {
                    stroke.points.last()
                }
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

    fun finishStrokeOrErase() {
        val state = _uiState.value
        if (state.activeTool == DrawingTool.ERASER) {
            val erased = eraseBatchUndoPushed
            eraseBatchUndoPushed = false
            eraseBatchPage = null
            eraseBatchPreSnapshot = null
            _uiState.update { it.copy(eraserCursorWorld = null) }
            if (erased) persistCurrentPdf()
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
            commitPageUpdate(state.currentPageIndex) { existing -> existing + active }
        } else {
            _uiState.update { it.copy(activeElement = null) }
        }
    }

    fun cancelActiveStroke() {
        val revertPage = eraseBatchPage
        val revertSnapshot = eraseBatchPreSnapshot
        val shouldRevertErase = eraseBatchUndoPushed && revertPage != null && revertSnapshot != null
        eraseBatchUndoPushed = false
        eraseBatchPage = null
        eraseBatchPreSnapshot = null
        _uiState.update { state ->
            if (shouldRevertErase && revertPage != null && revertSnapshot != null) {
                val annMap = state.annotationsByPage.toMutableMap().apply { this[revertPage] = revertSnapshot }
                val undoMap = state.pageUndoStacks.toMutableMap().apply {
                    val stack = this[revertPage].orEmpty()
                    if (stack.isNotEmpty()) this[revertPage] = stack.dropLast(1)
                }
                state.copy(
                    annotationsByPage = annMap,
                    pageUndoStacks = undoMap,
                    activeElement = null,
                    eraserCursorWorld = null
                )
            } else {
                state.copy(activeElement = null, eraserCursorWorld = null)
            }
        }
    }

    fun stylusEraseStart(worldPoint: Offset) {
        eraseBatchUndoPushed = false
        eraseBatchPage = null
        eraseBatchPreSnapshot = null
        eraseAtPoints(listOf(worldPoint))
    }

    fun stylusEraseMove(worldPoints: List<Offset>) {
        if (worldPoints.isEmpty()) return
        eraseAtPoints(worldPoints)
    }

    fun stylusEraseFinish() {
        val erased = eraseBatchUndoPushed
        eraseBatchUndoPushed = false
        eraseBatchPage = null
        eraseBatchPreSnapshot = null
        _uiState.update { it.copy(eraserCursorWorld = null) }
        if (erased) persistCurrentPdf()
    }

    private fun eraseAtPoints(worldPoints: List<Offset>) {
        _uiState.update { state ->
            val page = state.currentPageIndex
            val currentList = state.annotationsByPage[page].orEmpty()
            val baseRadius = state.eraserWidth / 2f + (8f / state.zoom)
            val remaining = if (state.eraserMode == EraserMode.PIXEL) {
                currentList.flatMap { el ->
                    DrawingGeometry.erasePixelFromElement(el, worldPoints, baseRadius) { nextElementId++ }
                }
            } else {
                currentList.filterNot { el ->
                    worldPoints.any { pt -> DrawingGeometry.hitsElement(el, pt, baseRadius + el.strokeWidth / 2f) }
                }
            }
            val lastCursor = worldPoints.last()
            if (remaining == currentList) {
                state.copy(eraserCursorWorld = lastCursor)
            } else {
                val undoMap = state.pageUndoStacks.toMutableMap()
                if (!eraseBatchUndoPushed) {
                    eraseBatchUndoPushed = true
                    eraseBatchPage = page
                    eraseBatchPreSnapshot = currentList
                    undoMap[page] = (undoMap[page].orEmpty() + listOf(currentList)).takeLast(maxUndoSteps)
                }
                val redoMap = state.pageRedoStacks.toMutableMap().apply { this[page] = emptyList() }
                val annMap = state.annotationsByPage.toMutableMap().apply { this[page] = remaining }
                state.copy(
                    annotationsByPage = annMap,
                    pageUndoStacks = undoMap,
                    pageRedoStacks = redoMap,
                    eraserCursorWorld = lastCursor
                )
            }
        }
    }

    fun openTextDraftAt(worldPoint: Offset) {
        val state = _uiState.value
        val hit = state.currentElements.asReversed().filterIsInstance<DrawingElement.TextElement>()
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
        if (draft.editingElementId != null) {
            commitPageUpdate(state.currentPageIndex) { existing ->
                if (trimmed.isEmpty()) existing.filterNot { it.id == draft.editingElementId }
                else existing.map { el ->
                    if (el.id == draft.editingElementId && el is DrawingElement.TextElement) {
                        el.copy(text = trimmed, fontSizeWorld = clamped, colorArgb = state.selectedColor.toArgb(), alpha = state.inkOpacity, hasBackdrop = hasBackdrop)
                    } else el
                }
            }
        } else if (trimmed.isNotEmpty()) {
            val newEl = DrawingElement.TextElement(
                id = nextElementId++,
                layerId = 1L,
                text = trimmed,
                position = draft.worldPosition,
                fontSizeWorld = clamped,
                colorArgb = state.selectedColor.toArgb(),
                alpha = state.inkOpacity,
                hasBackdrop = hasBackdrop
            )
            commitPageUpdate(state.currentPageIndex) { it + newEl }
        }
        _uiState.update { it.copy(pendingTextDraft = null, textFontSize = clamped) }
    }

    fun dismissTextDraft() {
        _uiState.update { it.copy(pendingTextDraft = null) }
    }

    private fun commitPageUpdate(page: Int, transform: (List<DrawingElement>) -> List<DrawingElement>) {
        _uiState.update { state ->
            val currentList = state.annotationsByPage[page].orEmpty()
            val updatedList = transform(currentList)
            val undoMap = state.pageUndoStacks.toMutableMap().apply {
                this[page] = (this[page].orEmpty() + listOf(currentList)).takeLast(maxUndoSteps)
            }
            val redoMap = state.pageRedoStacks.toMutableMap().apply { this[page] = emptyList() }
            val annMap = state.annotationsByPage.toMutableMap().apply { this[page] = updatedList }
            state.copy(
                annotationsByPage = annMap,
                pageUndoStacks = undoMap,
                pageRedoStacks = redoMap,
                activeElement = null
            )
        }
        persistCurrentPdf()
    }

    fun undo() {
        _uiState.update { state ->
            val page = state.currentPageIndex
            val undo = state.pageUndoStacks[page].orEmpty()
            if (undo.isEmpty()) return@update state
            val currentList = state.annotationsByPage[page].orEmpty()
            val undoMap = state.pageUndoStacks.toMutableMap().apply { this[page] = undo.dropLast(1) }
            val redoMap = state.pageRedoStacks.toMutableMap().apply {
                this[page] = (this[page].orEmpty() + listOf(currentList)).takeLast(maxUndoSteps)
            }
            val annMap = state.annotationsByPage.toMutableMap().apply { this[page] = undo.last() }
            state.copy(
                annotationsByPage = annMap,
                pageUndoStacks = undoMap,
                pageRedoStacks = redoMap,
                activeElement = null,
                eraserCursorWorld = null
            )
        }
        persistCurrentPdf()
    }

    fun redo() {
        _uiState.update { state ->
            val page = state.currentPageIndex
            val redo = state.pageRedoStacks[page].orEmpty()
            if (redo.isEmpty()) return@update state
            val currentList = state.annotationsByPage[page].orEmpty()
            val redoMap = state.pageRedoStacks.toMutableMap().apply { this[page] = redo.dropLast(1) }
            val undoMap = state.pageUndoStacks.toMutableMap().apply {
                this[page] = (this[page].orEmpty() + listOf(currentList)).takeLast(maxUndoSteps)
            }
            val annMap = state.annotationsByPage.toMutableMap().apply { this[page] = redo.last() }
            state.copy(
                annotationsByPage = annMap,
                pageUndoStacks = undoMap,
                pageRedoStacks = redoMap,
                activeElement = null,
                eraserCursorWorld = null
            )
        }
        persistCurrentPdf()
    }

    fun clearCurrentPage() {
        val state = _uiState.value
        if (state.currentElements.isEmpty()) return
        commitPageUpdate(state.currentPageIndex) { emptyList() }
    }

    fun persistCurrentPdf() {
        val repo = repository ?: return
        val state = _uiState.value
        val docId = state.documentId ?: return
        viewModelScope.launch {
            repo.savePdfState(
                id = docId,
                lastOpenedPage = state.currentPageIndex,
                annotationsByPage = state.annotationsByPage,
                bookmarks = state.bookmarks,
                readingMode = state.readingMode,
                readingTheme = state.readingTheme
            )
            _uiState.update { it.copy(lastSavedAt = System.currentTimeMillis()) }
        }
    }

    fun exportAnnotatedPdf(saveToDownloads: Boolean, onResult: (PdfExportResult?) -> Unit) {
        val repo = repository ?: return onResult(null)
        val state = _uiState.value
        if (state.filePath.isBlank()) return onResult(null)
        _uiState.update { it.copy(isExporting = true) }
        viewModelScope.launch {
            state.documentId?.let { id ->
                repo.savePdfAnnotations(id, state.currentPageIndex, state.annotationsByPage)
            }
            val result = repo.exportAnnotatedPdf(
                title = state.title,
                sourceFilePath = state.filePath,
                annotationsByPage = state.annotationsByPage,
                saveToDownloads = saveToDownloads
            )
            _uiState.update { it.copy(isExporting = false) }
            onResult(result)
        }
    }

    fun moveCurrentPage(delta: Int, onResult: (Boolean) -> Unit) {
        val repo = repository ?: return onResult(false)
        val state = _uiState.value
        val docId = state.documentId ?: return onResult(false)
        val cur = state.currentPageIndex
        val target = cur + delta
        if (target !in 0 until state.pageCount) return onResult(false)
        val newOrder = (0 until state.pageCount).toMutableList().apply {
            val item = removeAt(cur)
            add(target, item)
        }
        _uiState.update { it.copy(isLoadingPage = true) }
        viewModelScope.launch {
            repo.savePdfAnnotations(docId, cur, state.annotationsByPage)
            val updated = repo.reorderPdfPages(docId, newOrder)
            if (updated != null) {
                openPdf(updated.id) {
                    goToPage(target)
                    onResult(true)
                }
            } else {
                _uiState.update { it.copy(isLoadingPage = false) }
                onResult(false)
            }
        }
    }

    fun mergeWithDocument(otherDocId: Long, newTitle: String, onResult: (Long?) -> Unit) {
        val repo = repository ?: return onResult(null)
        val state = _uiState.value
        val docId = state.documentId ?: return onResult(null)
        _uiState.update { it.copy(isExporting = true) }
        viewModelScope.launch {
            repo.savePdfAnnotations(docId, state.currentPageIndex, state.annotationsByPage)
            val merged = repo.mergePdfDocuments(docId, otherDocId, newTitle)
            _uiState.update { it.copy(isExporting = false) }
            if (merged != null) {
                openPdf(merged.id)
                onResult(merged.id)
            } else {
                onResult(null)
            }
        }
    }

    fun insertNotePageAfterCurrent(
        canvasStyle: CanvasStyle = CanvasStyle.RULED,
        onResult: (Boolean) -> Unit = {},
    ) {
        val repo = repository ?: return onResult(false)
        val state = _uiState.value
        val docId = state.documentId ?: return onResult(false)
        val afterIdx = state.currentPageIndex
        _uiState.update { it.copy(isLoadingPage = true) }
        viewModelScope.launch {
            repo.savePdfState(
                id = docId,
                lastOpenedPage = afterIdx,
                annotationsByPage = state.annotationsByPage,
                bookmarks = state.bookmarks,
                readingMode = state.readingMode,
                readingTheme = state.readingTheme
            )
            val updated = repo.insertPdfNotePage(docId, afterIdx, canvasStyle)
            if (updated != null) {
                openPdf(updated.id) { ok ->
                    if (ok) {
                        toggleAnnotateMode(true)
                    }
                    onResult(ok)
                }
            } else {
                _uiState.update { it.copy(isLoadingPage = false) }
                onResult(false)
            }
        }
    }

    fun splitPageRange(startOneBased: Int, endOneBased: Int, newTitle: String, onResult: (Long?) -> Unit) {
        val repo = repository ?: return onResult(null)
        val state = _uiState.value
        val docId = state.documentId ?: return onResult(null)
        _uiState.update { it.copy(isExporting = true) }
        viewModelScope.launch {
            repo.savePdfAnnotations(docId, state.currentPageIndex, state.annotationsByPage)
            val split = repo.splitPdfDocument(docId, startOneBased, endOneBased, newTitle)
            _uiState.update { it.copy(isExporting = false) }
            if (split != null) {
                openPdf(split.id)
                onResult(split.id)
            } else {
                onResult(null)
            }
        }
    }
}
