package com.example.viewmodel

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.IntSize
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.DrawingHistoryRepository
import com.example.data.DrawingSerializer
import com.example.data.LocalDrawingHistoryRepository
import com.example.data.SerializedWhiteboardDraft
import com.example.data.local.PanDrawDatabase
import com.example.model.AppDestination
import com.example.model.AppThemeMode
import com.example.model.CanvasLayer
import com.example.model.CanvasStyle
import com.example.model.DrawingElement
import com.example.model.DrawingTool
import com.example.model.HomeTab
import com.example.model.OverlayPhoto
import com.example.model.PanDrawUiState
import com.example.model.SavedDrawingSummary
import com.example.model.ShapeType
import com.example.model.TextDraftState
import com.example.model.WhiteboardDraftSummary
import com.example.ui.theme.ChalkWhite
import com.example.ui.theme.InkBlack
import com.example.util.ImageUtils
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
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.round

class PanDrawViewModel(
    private val historyRepository: DrawingHistoryRepository? = null,
) : ViewModel() {

    private val _uiState = MutableStateFlow(PanDrawUiState())
    val uiState: StateFlow<PanDrawUiState> = _uiState.asStateFlow()

    val drawingHistory: StateFlow<List<SavedDrawingSummary>> =
        historyRepository?.drawingHistory?.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        ) ?: MutableStateFlow(emptyList())

    val autoSaveDraftSummary: StateFlow<WhiteboardDraftSummary?> =
        historyRepository?.autoSaveDraftSummary?.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = null
        ) ?: MutableStateFlow(null)

    private var nextElementId = 1L
    private var nextLayerId = 2L
    private var viewportSize = IntSize.Zero
    private var eraseBatchUndoPushed = false
    private var autoSaveJob: Job? = null

    companion object {
        const val MIN_ZOOM = 0.20f
        const val MAX_ZOOM = 8.0f
        private const val MAX_UNDO_STEPS = 60
        private const val GRID_SNAP_STEP = 24f

        fun factory(context: Context): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    val appContext = context.applicationContext
                    val db = PanDrawDatabase.getInstance(appContext)
                    val repo = LocalDrawingHistoryRepository(appContext, db.savedDrawingDao())
                    return PanDrawViewModel(repo) as T
                }
            }
    }

    fun selectHomeTab(tab: HomeTab) {
        _uiState.update { it.copy(activeHomeTab = tab) }
    }

    fun setDestination(destination: AppDestination) {
        _uiState.update { it.copy(currentDestination = destination) }
    }

    fun openNewWhiteboard(importedPhoto: Bitmap? = null) {
        nextElementId = 1L
        nextLayerId = 2L
        val currentOverlayActive = _uiState.value.isOverlayActive
        val currentThemeMode = _uiState.value.themeMode
        val currentTab = _uiState.value.activeHomeTab
        _uiState.value = PanDrawUiState(
            currentDestination = AppDestination.WHITEBOARD,
            activeHomeTab = currentTab,
            themeMode = currentThemeMode,
            hasInitializedViewport = viewportSize.width > 0 && viewportSize.height > 0,
            panOffset = viewportCenter(),
            isOverlayActive = currentOverlayActive
        )
        if (importedPhoto != null) {
            setOverlayPhoto(importedPhoto)
        }
    }

    fun openExistingWhiteboard() {
        _uiState.update { it.copy(currentDestination = AppDestination.WHITEBOARD) }
    }

    fun navigateToHome() {
        flushAutoSaveNow()
        _uiState.update {
            it.copy(
                currentDestination = AppDestination.HOME,
                pendingTextDraft = null,
                activeElement = null,
                eraserCursorWorld = null
            )
        }
    }

    fun restoreAutoSavedDraft(onResult: (Boolean) -> Unit = {}) {
        val repo = historyRepository
        if (repo == null) {
            onResult(false)
            return
        }
        viewModelScope.launch {
            val draft = repo.loadWhiteboardDraft()
            if (draft == null) {
                onResult(false)
                return@launch
            }
            val loadedBitmap = draft.photoPath?.let { repo.loadBitmapFromPath(it) }
            val loadedPhoto = loadedBitmap?.let { bmp ->
                val targetWidth = if (viewportSize.width > 0) {
                    (viewportSize.width * 0.85f).coerceIn(320f, 1200f)
                } else {
                    800f
                }
                val aspect = bmp.height.toFloat() / bmp.width.toFloat().coerceAtLeast(1f)
                OverlayPhoto(
                    bitmap = bmp,
                    imageBitmap = bmp.asImageBitmap(),
                    worldWidth = targetWidth,
                    worldHeight = targetWidth * aspect,
                    opacity = draft.photoOpacity,
                    isVisible = true,
                    localPath = draft.photoPath
                )
            }
            val maxId = (draft.elements.maxOfOrNull { it.id } ?: 0L)
                .coerceAtLeast(draft.undoStack.flatten().maxOfOrNull { it.id } ?: 0L)
            nextElementId = maxId + 1L
            nextLayerId = (draft.layers.maxOfOrNull { it.id } ?: 1L) + 1L
            val isDarkBoard = draft.canvasStyle == CanvasStyle.BLUEPRINT ||
                draft.canvasStyle == CanvasStyle.DARK_BOARD

            _uiState.update { current ->
                current.copy(
                    currentDestination = AppDestination.WHITEBOARD,
                    currentDrawingId = draft.drawingId,
                    currentDrawingTitle = draft.title,
                    lastAutoSavedAt = draft.updatedAt,
                    layers = draft.layers,
                    activeLayerId = draft.activeLayerId,
                    elements = draft.elements,
                    activeElement = null,
                    undoStack = draft.undoStack,
                    redoStack = draft.redoStack,
                    canvasStyle = draft.canvasStyle,
                    selectedColor = if (isDarkBoard) ChalkWhite else InkBlack,
                    overlayPhoto = loadedPhoto,
                    isCanvasLocked = false,
                    isDrawingVisible = true,
                    isToolbarMinimized = false,
                    isUiHidden = false,
                    hasInteracted = true,
                    pendingTextDraft = null,
                    eraserCursorWorld = null
                )
            }
            fitContentToViewport()
            onResult(true)
        }
    }

    fun discardAutoSavedDraft() {
        viewModelScope.launch {
            historyRepository?.clearWhiteboardDraft()
        }
    }

    fun scheduleAutoSave() {
        val repo = historyRepository ?: return
        autoSaveJob?.cancel()
        autoSaveJob = viewModelScope.launch {
            delay(650L)
            persistDraftSnapshot(repo)
        }
    }

    fun flushAutoSaveNow() {
        val repo = historyRepository ?: return
        autoSaveJob?.cancel()
        viewModelScope.launch {
            persistDraftSnapshot(repo)
        }
    }

    private suspend fun persistDraftSnapshot(repo: DrawingHistoryRepository) {
        val snapshot = _uiState.value
        if (snapshot.elements.isEmpty() && snapshot.overlayPhoto == null) {
            return
        }
        var persistedPhotoPath = snapshot.overlayPhoto?.localPath
        if (snapshot.overlayPhoto != null && persistedPhotoPath == null) {
            persistedPhotoPath = repo.persistOverlayPhotoBitmap(snapshot.overlayPhoto.bitmap)
            if (persistedPhotoPath != null) {
                _uiState.update { cur ->
                    cur.copy(overlayPhoto = cur.overlayPhoto?.copy(localPath = persistedPhotoPath))
                }
            }
        }
        val now = System.currentTimeMillis()
        repo.saveWhiteboardDraft(
            SerializedWhiteboardDraft(
                drawingId = snapshot.currentDrawingId,
                title = snapshot.currentDrawingTitle,
                canvasStyle = snapshot.canvasStyle,
                layers = snapshot.layers,
                activeLayerId = snapshot.activeLayerId,
                elements = snapshot.elements,
                undoStack = snapshot.undoStack,
                redoStack = snapshot.redoStack,
                photoPath = persistedPhotoPath,
                photoOpacity = snapshot.overlayPhoto?.opacity ?: 1f,
                updatedAt = now
            )
        )
        _uiState.update { it.copy(lastAutoSavedAt = now) }
    }

    fun openSavedDrawing(id: Long, onResult: (Boolean) -> Unit = {}) {
        val repo = historyRepository
        if (repo == null) {
            onResult(false)
            return
        }
        viewModelScope.launch {
            val entity = repo.loadDrawing(id)
            if (entity == null) {
                onResult(false)
                return@launch
            }
            val payload = runCatching { DrawingSerializer.decode(entity.payloadJson) }.getOrNull()
            if (payload == null) {
                onResult(false)
                return@launch
            }
            val loadedBitmap = payload.photoPath?.let { repo.loadBitmapFromPath(it) }
            val loadedPhoto = loadedBitmap?.let { bmp ->
                val targetWidth = if (viewportSize.width > 0) {
                    (viewportSize.width * 0.85f).coerceIn(320f, 1200f)
                } else {
                    800f
                }
                val aspect = bmp.height.toFloat() / bmp.width.toFloat().coerceAtLeast(1f)
                OverlayPhoto(
                    bitmap = bmp,
                    imageBitmap = bmp.asImageBitmap(),
                    worldWidth = targetWidth,
                    worldHeight = targetWidth * aspect,
                    opacity = payload.photoOpacity,
                    isVisible = true,
                    localPath = payload.photoPath
                )
            }

            nextElementId = (payload.elements.maxOfOrNull { it.id } ?: 0L) + 1L
            nextLayerId = (payload.layers.maxOfOrNull { it.id } ?: 1L) + 1L

            val isDarkBoard = payload.canvasStyle == CanvasStyle.BLUEPRINT ||
                payload.canvasStyle == CanvasStyle.DARK_BOARD

            _uiState.update { current ->
                current.copy(
                    currentDestination = AppDestination.WHITEBOARD,
                    currentDrawingId = entity.id,
                    currentDrawingTitle = entity.title,
                    layers = payload.layers,
                    activeLayerId = payload.activeLayerId,
                    elements = payload.elements,
                    activeElement = null,
                    undoStack = emptyList(),
                    redoStack = emptyList(),
                    canvasStyle = payload.canvasStyle,
                    selectedColor = if (isDarkBoard) ChalkWhite else InkBlack,
                    overlayPhoto = loadedPhoto,
                    isCanvasLocked = false,
                    isDrawingVisible = true,
                    isToolbarMinimized = false,
                    isUiHidden = false,
                    hasInteracted = true,
                    pendingTextDraft = null,
                    eraserCursorWorld = null
                )
            }
            fitContentToViewport()
            onResult(true)
        }
    }

    fun saveCurrentDrawing(
        title: String,
        viewportWidth: Int,
        viewportHeight: Int,
        onResult: (Boolean) -> Unit = {},
    ) {
        val repo = historyRepository
        if (repo == null) {
            onResult(false)
            return
        }
        val snapshot = _uiState.value
        val cleanTitle = title.trim().ifBlank { "Untitled Sketch" }
        _uiState.update { it.copy(isSavingHistory = true) }

        viewModelScope.launch {
            try {
                var persistedPhotoPath = snapshot.overlayPhoto?.localPath
                if (snapshot.overlayPhoto != null && persistedPhotoPath == null) {
                    persistedPhotoPath = repo.persistOverlayPhotoBitmap(snapshot.overlayPhoto.bitmap)
                }

                val thumbnail = withContext(Dispatchers.Default) {
                    ImageUtils.renderThumbnailBitmap(
                        viewportWidth = viewportWidth,
                        viewportHeight = viewportHeight,
                        zoom = snapshot.zoom,
                        panOffset = snapshot.panOffset,
                        canvasStyle = snapshot.canvasStyle,
                        overlayPhoto = snapshot.overlayPhoto,
                        layers = snapshot.layers,
                        elements = snapshot.elements
                    )
                }

                val jsonPayload = withContext(Dispatchers.Default) {
                    DrawingSerializer.encode(
                        canvasStyle = snapshot.canvasStyle,
                        layers = snapshot.layers,
                        activeLayerId = snapshot.activeLayerId,
                        elements = snapshot.elements,
                        photoPath = persistedPhotoPath,
                        photoOpacity = snapshot.overlayPhoto?.opacity ?: 1f
                    )
                }

                val savedId = repo.saveDrawing(
                    existingId = snapshot.currentDrawingId,
                    title = cleanTitle,
                    canvasStyle = snapshot.canvasStyle,
                    elementCount = snapshot.elements.size,
                    payloadJson = jsonPayload,
                    thumbnailBitmap = thumbnail
                )
                thumbnail.recycle()

                _uiState.update { current ->
                    current.copy(
                        currentDrawingId = savedId,
                        currentDrawingTitle = cleanTitle,
                        overlayPhoto = current.overlayPhoto?.copy(localPath = persistedPhotoPath),
                        isSavingHistory = false
                    )
                }
                onResult(true)
            } catch (_: Exception) {
                _uiState.update { it.copy(isSavingHistory = false) }
                onResult(false)
            }
        }
    }

    fun deleteSavedDrawing(id: Long) {
        val repo = historyRepository ?: return
        viewModelScope.launch {
            repo.deleteDrawing(id)
            _uiState.update { state ->
                if (state.currentDrawingId == id) {
                    state.copy(currentDrawingId = null)
                } else {
                    state
                }
            }
        }
    }

    fun onViewportSized(size: IntSize) {
        if (size.width <= 0 || size.height <= 0) return
        val prev = viewportSize
        viewportSize = size
        _uiState.update { state ->
            if (!state.hasInitializedViewport) {
                state.copy(
                    panOffset = Offset(size.width / 2f, size.height / 2f),
                    hasInitializedViewport = true
                )
            } else if (prev.width > 0 && prev.height > 0 && prev != size) {
                val dx = (size.width - prev.width) / 2f
                val dy = (size.height - prev.height) / 2f
                state.copy(panOffset = state.panOffset + Offset(dx, dy))
            } else {
                state
            }
        }
    }

    fun selectTool(tool: DrawingTool) {
        _uiState.update { it.copy(activeTool = tool, eraserCursorWorld = null) }
    }

    fun selectShape(shape: ShapeType) {
        _uiState.update {
            it.copy(
                activeTool = DrawingTool.SHAPE,
                activeShape = shape
            )
        }
    }

    fun setThemeMode(mode: AppThemeMode) {
        _uiState.update { it.copy(themeMode = mode) }
    }

    fun toggleShapeFilled() {
        _uiState.update { it.copy(shapeFilled = !it.shapeFilled) }
    }

    fun toggleShapeAspectLocked() {
        _uiState.update { it.copy(shapeAspectLocked = !it.shapeAspectLocked) }
    }

    fun toggleDashedStroke() {
        _uiState.update { it.copy(dashedStroke = !it.dashedStroke) }
    }

    fun toggleSnapToGrid() {
        _uiState.update { it.copy(snapToGrid = !it.snapToGrid) }
    }

    fun toggleMinimap() {
        _uiState.update { it.copy(showMinimap = !it.showMinimap) }
    }

    fun toggleCanvasLocked() {
        _uiState.update { state ->
            val nextLocked = !state.isCanvasLocked
            state.copy(
                isCanvasLocked = nextLocked,
                activeElement = if (nextLocked) null else state.activeElement,
                eraserCursorWorld = if (nextLocked) null else state.eraserCursorWorld
            )
        }
    }

    fun toggleDrawingVisible() {
        _uiState.update { it.copy(isDrawingVisible = !it.isDrawingVisible) }
    }

    fun toggleToolbarMinimized() {
        _uiState.update { it.copy(isToolbarMinimized = !it.isToolbarMinimized) }
    }

    fun selectColor(color: Color) {
        _uiState.update { state ->
            val nextTool = if (state.activeTool == DrawingTool.PAN || state.activeTool == DrawingTool.ERASER) {
                DrawingTool.PEN
            } else {
                state.activeTool
            }
            val updatedRecents = (listOf(color) + state.recentColors.filter { it != color }).take(6)
            state.copy(
                selectedColor = color,
                activeTool = nextTool,
                recentColors = updatedRecents
            )
        }
    }

    fun updateInkOpacity(opacity: Float) {
        _uiState.update { it.copy(inkOpacity = opacity.coerceIn(0.15f, 1f)) }
    }

    fun updateHighlighterOpacity(opacity: Float) {
        _uiState.update { it.copy(highlighterOpacity = opacity.coerceIn(0.15f, 0.85f)) }
    }

    fun updateStrokeWidth(width: Float) {
        _uiState.update { state ->
            when (state.activeTool) {
                DrawingTool.PEN, DrawingTool.PAN -> state.copy(penWidth = width.coerceIn(2f, 44f))
                DrawingTool.CALLIGRAPHY -> state.copy(calligraphyWidth = width.coerceIn(3f, 44f))
                DrawingTool.HIGHLIGHTER -> state.copy(highlighterWidth = width.coerceIn(10f, 76f))
                DrawingTool.SHAPE -> state.copy(shapeWidth = width.coerceIn(2f, 36f))
                DrawingTool.TEXT -> state.copy(textFontSize = width.coerceIn(14f, 72f))
                DrawingTool.ERASER -> state.copy(eraserWidth = width.coerceIn(12f, 88f))
            }
        }
    }

    fun selectCanvasStyle(style: CanvasStyle) {
        _uiState.update { state ->
            val wasDark = state.canvasStyle == CanvasStyle.BLUEPRINT || state.canvasStyle == CanvasStyle.DARK_BOARD
            val isNowDark = style == CanvasStyle.BLUEPRINT || style == CanvasStyle.DARK_BOARD
            val adjustedColor = when {
                !wasDark && isNowDark && state.selectedColor == InkBlack -> ChalkWhite
                wasDark && !isNowDark && state.selectedColor == ChalkWhite -> InkBlack
                else -> state.selectedColor
            }
            state.copy(canvasStyle = style, selectedColor = adjustedColor)
        }
    }

    // Text annotation operations
    fun openTextDraftAt(worldPoint: Offset, onLockedAttempt: () -> Unit = {}) {
        val state = _uiState.value
        val activeLayer = state.activeLayer
        if (state.isCanvasLocked || activeLayer == null || activeLayer.isLocked || !activeLayer.isVisible) {
            onLockedAttempt()
            return
        }

        val unlockedVisibleLayerIds = state.layers
            .filter { it.isVisible && !it.isLocked }
            .map { it.id }
            .toSet()

        val hitText = state.elements
            .asReversed()
            .filterIsInstance<DrawingElement.TextElement>()
            .firstOrNull { el ->
                el.layerId in unlockedVisibleLayerIds && hitsTextBounds(el, worldPoint, 20f / state.zoom)
            }

        val draft = if (hitText != null) {
            TextDraftState(
                worldPosition = hitText.position,
                editingElementId = hitText.id,
                initialText = hitText.text,
                initialFontSize = hitText.fontSizeWorld,
                initialHasBackdrop = hitText.hasBackdrop
            )
        } else {
            TextDraftState(
                worldPosition = worldPoint,
                editingElementId = null,
                initialText = "",
                initialFontSize = state.textFontSize,
                initialHasBackdrop = true
            )
        }
        _uiState.update { it.copy(pendingTextDraft = draft, hasInteracted = true) }
    }

    fun commitTextDraft(text: String, fontSize: Float, hasBackdrop: Boolean) {
        val trimmed = text.trim()
        _uiState.update { state ->
            val draft = state.pendingTextDraft ?: return@update state
            val clampedSize = fontSize.coerceIn(14f, 72f)
            if (draft.editingElementId != null) {
                val nextUndo = (state.undoStack + listOf(state.elements)).takeLast(MAX_UNDO_STEPS)
                val updatedElements = if (trimmed.isEmpty()) {
                    state.elements.filterNot { it.id == draft.editingElementId }
                } else {
                    state.elements.map { el ->
                        if (el.id == draft.editingElementId && el is DrawingElement.TextElement) {
                            el.copy(
                                text = trimmed,
                                fontSizeWorld = clampedSize,
                                colorArgb = state.selectedColor.toArgb(),
                                alpha = state.inkOpacity,
                                hasBackdrop = hasBackdrop
                            )
                        } else {
                            el
                        }
                    }
                }
                state.copy(
                    elements = updatedElements,
                    undoStack = nextUndo,
                    redoStack = emptyList(),
                    pendingTextDraft = null,
                    textFontSize = clampedSize
                )
            } else if (trimmed.isNotEmpty()) {
                val layerId = state.activeLayer?.id ?: state.activeLayerId
                val element = DrawingElement.TextElement(
                    id = nextElementId++,
                    layerId = layerId,
                    text = trimmed,
                    position = draft.worldPosition,
                    fontSizeWorld = clampedSize,
                    colorArgb = state.selectedColor.toArgb(),
                    alpha = state.inkOpacity,
                    hasBackdrop = hasBackdrop
                )
                val nextUndo = (state.undoStack + listOf(state.elements)).takeLast(MAX_UNDO_STEPS)
                state.copy(
                    elements = state.elements + element,
                    undoStack = nextUndo,
                    redoStack = emptyList(),
                    pendingTextDraft = null,
                    textFontSize = clampedSize,
                    isDrawingVisible = true
                )
            } else {
                state.copy(pendingTextDraft = null)
            }
        }
        scheduleAutoSave()
    }

    fun dismissTextDraft() {
        _uiState.update { it.copy(pendingTextDraft = null) }
    }

    // Layer operations
    fun addLayer() {
        _uiState.update { state ->
            val newId = nextLayerId++
            val newLayer = CanvasLayer(id = newId, name = "Layer ${state.layers.size + 1}")
            state.copy(
                layers = state.layers + newLayer,
                activeLayerId = newId
            )
        }
    }

    fun selectLayer(layerId: Long) {
        _uiState.update { state ->
            if (state.layers.any { it.id == layerId }) {
                state.copy(activeLayerId = layerId)
            } else {
                state
            }
        }
    }

    fun toggleLayerVisibility(layerId: Long) {
        _uiState.update { state ->
            state.copy(
                layers = state.layers.map {
                    if (it.id == layerId) it.copy(isVisible = !it.isVisible) else it
                }
            )
        }
    }

    fun toggleLayerLock(layerId: Long) {
        _uiState.update { state ->
            state.copy(
                layers = state.layers.map {
                    if (it.id == layerId) it.copy(isLocked = !it.isLocked) else it
                }
            )
        }
    }

    fun updateLayerOpacity(layerId: Long, opacity: Float) {
        _uiState.update { state ->
            state.copy(
                layers = state.layers.map {
                    if (it.id == layerId) it.copy(opacity = opacity.coerceIn(0.1f, 1f)) else it
                }
            )
        }
    }

    fun deleteLayer(layerId: Long) {
        _uiState.update { state ->
            if (state.layers.size <= 1) return@update state
            val remainingLayers = state.layers.filterNot { it.id == layerId }
            val nextActiveId = if (state.activeLayerId == layerId) {
                remainingLayers.last().id
            } else {
                state.activeLayerId
            }
            val nextUndo = (state.undoStack + listOf(state.elements)).takeLast(MAX_UNDO_STEPS)
            state.copy(
                layers = remainingLayers,
                activeLayerId = nextActiveId,
                elements = state.elements.filterNot { it.layerId == layerId },
                undoStack = nextUndo,
                redoStack = emptyList()
            )
        }
    }

    fun setOverlayActive(active: Boolean) {
        _uiState.update { it.copy(isOverlayActive = active) }
    }

    fun toggleUiHidden() {
        _uiState.update { it.copy(isUiHidden = !it.isUiHidden) }
    }

    fun panAndZoom(centroid: Offset, panDelta: Offset, zoomFactor: Float) {
        _uiState.update { state ->
            val oldZoom = state.zoom
            val newZoom = (oldZoom * zoomFactor).coerceIn(MIN_ZOOM, MAX_ZOOM)
            val ratio = newZoom / oldZoom
            val newPan = centroid + panDelta - (centroid - state.panOffset) * ratio
            state.copy(
                zoom = newZoom,
                panOffset = newPan,
                hasInteracted = true
            )
        }
    }

    fun zoomByStep(factor: Float) {
        val center = viewportCenter()
        panAndZoom(center, Offset.Zero, factor)
    }

    fun zoomTo(targetZoom: Float) {
        val clamped = targetZoom.coerceIn(MIN_ZOOM, MAX_ZOOM)
        val current = _uiState.value.zoom
        if (current <= 0f) return
        panAndZoom(viewportCenter(), Offset.Zero, clamped / current)
    }

    fun resetView() {
        _uiState.update { state ->
            state.copy(zoom = 1f, panOffset = viewportCenter())
        }
    }

    fun fitContentToViewport() {
        val state = _uiState.value
        val visibleLayerIds = state.layers.filter { it.isVisible }.map { it.id }.toSet()
        var minX = Float.POSITIVE_INFINITY
        var minY = Float.POSITIVE_INFINITY
        var maxX = Float.NEGATIVE_INFINITY
        var maxY = Float.NEGATIVE_INFINITY

        state.overlayPhoto?.takeIf { it.isVisible }?.let { photo ->
            minX = min(minX, -photo.worldWidth / 2f)
            minY = min(minY, -photo.worldHeight / 2f)
            maxX = max(maxX, photo.worldWidth / 2f)
            maxY = max(maxY, photo.worldHeight / 2f)
        }

        for (el in state.elements) {
            if (el.layerId !in visibleLayerIds) continue
            val pad = el.strokeWidth
            when (el) {
                is DrawingElement.InkStroke -> {
                    for (pt in el.points) {
                        minX = min(minX, pt.x - pad)
                        minY = min(minY, pt.y - pad)
                        maxX = max(maxX, pt.x + pad)
                        maxY = max(maxY, pt.y + pad)
                    }
                }
                is DrawingElement.ShapeElement -> {
                    minX = min(minX, min(el.start.x, el.end.x) - pad)
                    minY = min(minY, min(el.start.y, el.end.y) - pad)
                    maxX = max(maxX, max(el.start.x, el.end.x) + pad)
                    maxY = max(maxY, max(el.start.y, el.end.y) + pad)
                }
                is DrawingElement.TextElement -> {
                    val lines = el.text.lines()
                    val estW = (lines.maxOfOrNull { it.length } ?: 6) * el.fontSizeWorld * 0.65f
                    val estH = lines.size * el.fontSizeWorld * 1.25f
                    minX = min(minX, el.position.x - 24f)
                    minY = min(minY, el.position.y - el.fontSizeWorld - 24f)
                    maxX = max(maxX, el.position.x + estW + 24f)
                    maxY = max(maxY, el.position.y + estH + 24f)
                }
            }
        }

        if (!minX.isFinite() || viewportSize.width <= 0 || viewportSize.height <= 0) {
            resetView()
            return
        }

        val worldW = (maxX - minX).coerceAtLeast(80f)
        val worldH = (maxY - minY).coerceAtLeast(80f)
        val usableW = viewportSize.width * 0.82f
        val usableH = viewportSize.height * 0.70f
        val newZoom = min(usableW / worldW, usableH / worldH).coerceIn(MIN_ZOOM, MAX_ZOOM)
        val worldCenter = Offset((minX + maxX) / 2f, (minY + maxY) / 2f)
        val screenCenter = viewportCenter()
        val newPan = screenCenter - worldCenter * newZoom

        _uiState.update { it.copy(zoom = newZoom, panOffset = newPan) }
    }

    private fun viewportCenter(): Offset {
        return if (viewportSize.width > 0 && viewportSize.height > 0) {
            Offset(viewportSize.width / 2f, viewportSize.height / 2f)
        } else {
            Offset.Zero
        }
    }

    fun setOverlayPhoto(bitmap: Bitmap) {
        val targetWidth = if (viewportSize.width > 0) {
            (viewportSize.width * 0.85f).coerceIn(320f, 1200f)
        } else {
            800f
        }
        val aspect = bitmap.height.toFloat() / bitmap.width.toFloat().coerceAtLeast(1f)
        val photo = OverlayPhoto(
            bitmap = bitmap,
            imageBitmap = bitmap.asImageBitmap(),
            worldWidth = targetWidth,
            worldHeight = targetWidth * aspect,
            opacity = 1f,
            isVisible = true,
            localPath = null
        )
        _uiState.update { state ->
            state.copy(
                overlayPhoto = photo,
                zoom = 1f,
                panOffset = viewportCenter(),
                hasInteracted = true
            )
        }
    }

    fun updatePhotoOpacity(opacity: Float) {
        _uiState.update { state ->
            val photo = state.overlayPhoto ?: return@update state
            state.copy(overlayPhoto = photo.copy(opacity = opacity.coerceIn(0.1f, 1f)))
        }
    }

    fun togglePhotoVisibility() {
        _uiState.update { state ->
            val photo = state.overlayPhoto ?: return@update state
            state.copy(overlayPhoto = photo.copy(isVisible = !photo.isVisible))
        }
    }

    fun clearOverlayPhoto() {
        _uiState.update { it.copy(overlayPhoto = null) }
    }

    private fun maybeSnap(point: Offset, snap: Boolean): Offset {
        if (!snap) return point
        return Offset(
            x = round(point.x / GRID_SNAP_STEP) * GRID_SNAP_STEP,
            y = round(point.y / GRID_SNAP_STEP) * GRID_SNAP_STEP
        )
    }

    fun startStrokeOrErase(worldPoint: Offset, onLockedLayerAttempt: () -> Unit = {}) {
        val state = _uiState.value
        if (state.isCanvasLocked && state.activeTool != DrawingTool.PAN) {
            onLockedLayerAttempt()
            return
        }
        val activeLayer = state.activeLayer
        if (state.activeTool != DrawingTool.PAN && (activeLayer == null || activeLayer.isLocked || !activeLayer.isVisible)) {
            onLockedLayerAttempt()
            return
        }

        val layerId = activeLayer?.id ?: state.activeLayerId
        when (state.activeTool) {
            DrawingTool.PAN -> Unit
            DrawingTool.TEXT -> openTextDraftAt(worldPoint, onLockedLayerAttempt)
            DrawingTool.PEN -> {
                val stroke = DrawingElement.InkStroke(
                    id = nextElementId++,
                    layerId = layerId,
                    points = listOf(worldPoint),
                    colorArgb = state.selectedColor.toArgb(),
                    strokeWidth = state.penWidth,
                    alpha = state.inkOpacity,
                    isHighlighter = false,
                    isCalligraphy = false,
                    isDashed = state.dashedStroke
                )
                _uiState.update { it.copy(activeElement = stroke, hasInteracted = true, isDrawingVisible = true) }
            }
            DrawingTool.CALLIGRAPHY -> {
                val stroke = DrawingElement.InkStroke(
                    id = nextElementId++,
                    layerId = layerId,
                    points = listOf(worldPoint),
                    colorArgb = state.selectedColor.toArgb(),
                    strokeWidth = state.calligraphyWidth,
                    alpha = state.inkOpacity,
                    isHighlighter = false,
                    isCalligraphy = true,
                    isDashed = false
                )
                _uiState.update { it.copy(activeElement = stroke, hasInteracted = true, isDrawingVisible = true) }
            }
            DrawingTool.HIGHLIGHTER -> {
                val stroke = DrawingElement.InkStroke(
                    id = nextElementId++,
                    layerId = layerId,
                    points = listOf(worldPoint),
                    colorArgb = state.selectedColor.toArgb(),
                    strokeWidth = state.highlighterWidth,
                    alpha = state.highlighterOpacity,
                    isHighlighter = true,
                    isCalligraphy = false,
                    isDashed = false
                )
                _uiState.update { it.copy(activeElement = stroke, hasInteracted = true, isDrawingVisible = true) }
            }
            DrawingTool.SHAPE -> {
                val startPt = maybeSnap(worldPoint, state.snapToGrid)
                val shape = DrawingElement.ShapeElement(
                    id = nextElementId++,
                    layerId = layerId,
                    shapeType = state.activeShape,
                    start = startPt,
                    end = startPt,
                    colorArgb = state.selectedColor.toArgb(),
                    strokeWidth = state.shapeWidth,
                    alpha = state.inkOpacity,
                    isFilled = state.shapeFilled,
                    isDashed = state.dashedStroke
                )
                _uiState.update { it.copy(activeElement = shape, hasInteracted = true, isDrawingVisible = true) }
            }
            DrawingTool.ERASER -> {
                eraseBatchUndoPushed = false
                eraseAt(worldPoint)
            }
        }
    }

    private fun constrainShapeEnd(
        start: Offset,
        rawEnd: Offset,
        shapeType: ShapeType,
        aspectLocked: Boolean,
    ): Offset {
        if (!aspectLocked || (shapeType != ShapeType.RECTANGLE && shapeType != ShapeType.OVAL)) {
            return rawEnd
        }
        val dx = rawEnd.x - start.x
        val dy = rawEnd.y - start.y
        val side = max(abs(dx), abs(dy))
        val sx = if (dx >= 0f) 1f else -1f
        val sy = if (dy >= 0f) 1f else -1f
        return Offset(start.x + sx * side, start.y + sy * side)
    }

    fun updateStrokeOrErase(worldPoint: Offset) {
        updateStrokeBatch(listOf(worldPoint))
    }

    fun updateStrokeBatch(worldPoints: List<Offset>) {
        if (worldPoints.isEmpty()) return
        val state = _uiState.value
        if (state.isCanvasLocked) return
        if (state.activeTool == DrawingTool.ERASER) {
            eraseAtPoints(worldPoints)
            return
        }
        val active = state.activeElement ?: return
        val updated: DrawingElement = when (active) {
            is DrawingElement.InkStroke -> {
                val minStep = 1.1f / state.zoom
                val mutablePoints = active.points.toMutableList()
                var last = mutablePoints.lastOrNull()
                for (pt in worldPoints) {
                    if (last == null || (pt - last).getDistance() >= minStep) {
                        mutablePoints.add(pt)
                        last = pt
                    }
                }
                if (mutablePoints.size == active.points.size) return
                active.copy(points = mutablePoints)
            }
            is DrawingElement.ShapeElement -> {
                val snapped = maybeSnap(worldPoints.last(), state.snapToGrid)
                val endPt = constrainShapeEnd(
                    start = active.start,
                    rawEnd = snapped,
                    shapeType = active.shapeType,
                    aspectLocked = state.shapeAspectLocked
                )
                active.copy(end = endPt)
            }
            is DrawingElement.TextElement -> active
        }
        _uiState.update { it.copy(activeElement = updated) }
    }

    fun finishStrokeOrErase() {
        val state = _uiState.value
        if (state.activeTool == DrawingTool.ERASER) {
            eraseBatchUndoPushed = false
            _uiState.update { it.copy(eraserCursorWorld = null) }
            return
        }
        val active = state.activeElement ?: return
        val shouldCommit = when (active) {
            is DrawingElement.InkStroke -> active.points.isNotEmpty()
            is DrawingElement.ShapeElement -> (active.end - active.start).getDistance() > 3f / state.zoom
            is DrawingElement.TextElement -> true
        }
        if (shouldCommit) {
            _uiState.update { current ->
                val nextUndo = (current.undoStack + listOf(current.elements)).takeLast(MAX_UNDO_STEPS)
                current.copy(
                    elements = current.elements + active,
                    activeElement = null,
                    undoStack = nextUndo,
                    redoStack = emptyList()
                )
            }
            scheduleAutoSave()
        } else {
            _uiState.update { it.copy(activeElement = null) }
        }
    }

    fun cancelActiveStroke() {
        eraseBatchUndoPushed = false
        _uiState.update { it.copy(activeElement = null, eraserCursorWorld = null) }
    }

    fun stylusEraseStart(worldPoint: Offset, onLockedLayerAttempt: () -> Unit = {}) {
        val state = _uiState.value
        val activeLayer = state.activeLayer
        if (state.isCanvasLocked || activeLayer == null || activeLayer.isLocked || !activeLayer.isVisible) {
            onLockedLayerAttempt()
            return
        }
        eraseBatchUndoPushed = false
        eraseAtPoints(listOf(worldPoint))
    }

    fun stylusEraseMove(worldPoints: List<Offset>) {
        if (_uiState.value.isCanvasLocked || worldPoints.isEmpty()) return
        eraseAtPoints(worldPoints)
    }

    fun stylusEraseFinish() {
        eraseBatchUndoPushed = false
        _uiState.update { it.copy(eraserCursorWorld = null) }
        scheduleAutoSave()
    }

    private fun eraseAt(worldPoint: Offset) {
        eraseAtPoints(listOf(worldPoint))
    }

    private fun eraseAtPoints(worldPoints: List<Offset>) {
        if (worldPoints.isEmpty()) return
        _uiState.update { state ->
            val unlockedVisibleLayerIds = state.layers
                .filter { it.isVisible && !it.isLocked }
                .map { it.id }
                .toSet()

            val baseRadius = state.eraserWidth / 2f + (8f / state.zoom)
            val remaining = state.elements.filterNot { element ->
                element.layerId in unlockedVisibleLayerIds &&
                    worldPoints.any { pt ->
                        hitsElement(element, pt, baseRadius + element.strokeWidth / 2f)
                    }
            }
            val lastCursor = worldPoints.last()
            if (remaining.size == state.elements.size) {
                state.copy(eraserCursorWorld = lastCursor, hasInteracted = true)
            } else {
                val nextUndo = if (!eraseBatchUndoPushed) {
                    eraseBatchUndoPushed = true
                    (state.undoStack + listOf(state.elements)).takeLast(MAX_UNDO_STEPS)
                } else {
                    state.undoStack
                }
                state.copy(
                    elements = remaining,
                    undoStack = nextUndo,
                    redoStack = emptyList(),
                    eraserCursorWorld = lastCursor,
                    hasInteracted = true
                )
            }
        }
    }

    private fun hitsTextBounds(
        element: DrawingElement.TextElement,
        p: Offset,
        threshold: Float,
    ): Boolean {
        val lines = element.text.lines()
        val maxLen = lines.maxOfOrNull { it.length } ?: 1
        val estWidth = max(48f, maxLen * element.fontSizeWorld * 0.65f)
        val lineH = element.fontSizeWorld * 1.25f
        val left = element.position.x - threshold
        val right = element.position.x + estWidth + threshold
        val top = element.position.y - element.fontSizeWorld - threshold
        val bottom = element.position.y + (lines.size - 1) * lineH + element.fontSizeWorld * 0.4f + threshold
        return p.x in left..right && p.y in top..bottom
    }

    private fun hitsElement(element: DrawingElement, p: Offset, threshold: Float): Boolean {
        return when (element) {
            is DrawingElement.InkStroke -> {
                val pts = element.points
                if (pts.isEmpty()) return false
                if (pts.size == 1) return (pts[0] - p).getDistance() <= threshold
                for (i in 0 until pts.size - 1) {
                    if (distanceToSegment(p, pts[i], pts[i + 1]) <= threshold) return true
                }
                false
            }
            is DrawingElement.ShapeElement -> {
                val s = element.start
                val e = element.end
                when (element.shapeType) {
                    ShapeType.LINE, ShapeType.ARROW, ShapeType.DOUBLE_ARROW ->
                        distanceToSegment(p, s, e) <= threshold
                    ShapeType.RECTANGLE -> {
                        val left = min(s.x, e.x)
                        val right = max(s.x, e.x)
                        val top = min(s.y, e.y)
                        val bottom = max(s.y, e.y)
                        if (element.isFilled && p.x in left..right && p.y in top..bottom) {
                            return true
                        }
                        val tl = Offset(left, top)
                        val tr = Offset(right, top)
                        val br = Offset(right, bottom)
                        val bl = Offset(left, bottom)
                        distanceToSegment(p, tl, tr) <= threshold ||
                            distanceToSegment(p, tr, br) <= threshold ||
                            distanceToSegment(p, br, bl) <= threshold ||
                            distanceToSegment(p, bl, tl) <= threshold
                    }
                    ShapeType.OVAL -> {
                        val cx = (s.x + e.x) / 2f
                        val cy = (s.y + e.y) / 2f
                        val rx = max(1f, abs(e.x - s.x) / 2f)
                        val ry = max(1f, abs(e.y - s.y) / 2f)
                        val normX = (p.x - cx) / rx
                        val normY = (p.y - cy) / ry
                        val d = hypot(normX, normY)
                        if (element.isFilled && d <= 1f) return true
                        val approxDist = abs(d - 1f) * min(rx, ry)
                        approxDist <= threshold
                    }
                }
            }
            is DrawingElement.TextElement -> hitsTextBounds(element, p, threshold)
        }
    }

    private fun distanceToSegment(p: Offset, a: Offset, b: Offset): Float {
        val ab = b - a
        val lenSq = ab.x * ab.x + ab.y * ab.y
        if (lenSq <= 0.0001f) return (p - a).getDistance()
        val t = (((p.x - a.x) * ab.x + (p.y - a.y) * ab.y) / lenSq).coerceIn(0f, 1f)
        val proj = Offset(a.x + t * ab.x, a.y + t * ab.y)
        return (p - proj).getDistance()
    }

    fun undo() {
        _uiState.update { state ->
            if (state.undoStack.isEmpty()) return@update state
            val previous = state.undoStack.last()
            state.copy(
                elements = previous,
                undoStack = state.undoStack.dropLast(1),
                redoStack = (state.redoStack + listOf(state.elements)).takeLast(MAX_UNDO_STEPS)
            )
        }
        scheduleAutoSave()
    }

    fun redo() {
        _uiState.update { state ->
            if (state.redoStack.isEmpty()) return@update state
            val next = state.redoStack.last()
            state.copy(
                elements = next,
                undoStack = (state.undoStack + listOf(state.elements)).takeLast(MAX_UNDO_STEPS),
                redoStack = state.redoStack.dropLast(1)
            )
        }
        scheduleAutoSave()
    }

    fun clearActiveLayer() {
        _uiState.update { state ->
            val layerId = state.activeLayerId
            val hasLayerElements = state.elements.any { it.layerId == layerId }
            if (!hasLayerElements) return@update state
            val nextUndo = (state.undoStack + listOf(state.elements)).takeLast(MAX_UNDO_STEPS)
            state.copy(
                elements = state.elements.filterNot { it.layerId == layerId },
                activeElement = null,
                undoStack = nextUndo,
                redoStack = emptyList()
            )
        }
        scheduleAutoSave()
    }

    fun clearAllInk() {
        _uiState.update { state ->
            if (state.elements.isEmpty()) return@update state
            val nextUndo = (state.undoStack + listOf(state.elements)).takeLast(MAX_UNDO_STEPS)
            state.copy(
                elements = emptyList(),
                activeElement = null,
                undoStack = nextUndo,
                redoStack = emptyList()
            )
        }
        scheduleAutoSave()
    }

    fun setExporting(exporting: Boolean) {
        _uiState.update { it.copy(isExporting = exporting) }
    }
}
