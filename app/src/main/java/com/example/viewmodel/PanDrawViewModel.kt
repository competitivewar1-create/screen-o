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
import com.example.data.HandwritingAutoCorrectEngine
import com.example.data.LocalDrawingHistoryRepository
import com.example.data.SerializedWhiteboardDraft
import com.example.data.TextAutoCorrector
import com.example.data.local.DocumentVersionDao
import com.example.data.local.DocumentVersionEntity
import com.example.data.local.PanDrawDatabase
import com.example.model.AppDestination
import com.example.model.AppLanguage
import com.example.model.AppThemeMode
import com.example.model.CanvasLayer
import com.example.model.CanvasStyle
import com.example.model.CanvasWorkspaceMode
import com.example.model.DrawingElement
import com.example.model.DrawingTool
import com.example.model.EraserMode
import com.example.model.HomeTab
import com.example.model.LaserMode
import com.example.model.LinePattern
import com.example.model.OverlayPhoto
import com.example.model.PanDrawUiState
import com.example.model.PaperSize
import com.example.model.PenStyle
import com.example.model.PersonalizationSettings
import com.example.model.StickyNoteDraftState
import com.example.platform.AiExecutionResult
import com.example.platform.FeatureFlags
import com.example.platform.LocalOfflineAiService
import com.example.util.PdfExportResult
import com.example.util.SvgExportResult
import com.example.util.SvgExporter
import com.example.model.PendingHandwritingResult
import com.example.model.RulerState
import com.example.model.SavedDrawingSummary
import com.example.model.SavedPenPreset
import com.example.model.ShapeType
import com.example.model.TextDraftState
import com.example.model.WhiteboardDraftSummary
import com.example.ui.theme.ChalkWhite
import com.example.ui.theme.InkBlack
import com.example.ui.theme.StickyNoteColors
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
import kotlin.math.max
import kotlin.math.min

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
    private var screenshotJob: Job? = null
    private var lassoMoveAnchorWorld: Offset? = null
    private var lassoMoveUndoPushed = false
    private var objectDragId: Long? = null
    private var objectDragIsResize = false
    private var objectDragUndoPushed = false
    private var autosaveEnabledFlag = true
    private var maxUndoSteps = FREE_UNDO_STEPS
    private var latestPointerPressure = 0f
    private var featureFlags = FeatureFlags()

    companion object {
        const val MIN_ZOOM = 0.20f
        const val MAX_ZOOM = 8.0f
        const val FREE_UNDO_STEPS = 15
        const val PREMIUM_UNDO_STEPS = 30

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

    fun setPremiumEntitlement(isPremium: Boolean) {
        maxUndoSteps = if (isPremium) PREMIUM_UNDO_STEPS else FREE_UNDO_STEPS
        _uiState.update { state ->
            val trimmedUndo = state.undoStack.takeLast(maxUndoSteps)
            val trimmedRedo = state.redoStack.takeLast(maxUndoSteps)
            if (trimmedUndo.size == state.undoStack.size && trimmedRedo.size == state.redoStack.size) {
                state
            } else {
                state.copy(undoStack = trimmedUndo, redoStack = trimmedRedo)
            }
        }
    }

    fun currentUndoStepLimit(): Int = maxUndoSteps

    fun selectHomeTab(tab: HomeTab) {
        _uiState.update { it.copy(activeHomeTab = tab) }
    }

    fun setDestination(destination: AppDestination) {
        _uiState.update { it.copy(currentDestination = destination) }
    }

    fun openNewDrawingStudio(
        settings: PersonalizationSettings? = null,
        importedPhoto: Bitmap? = null,
    ) {
        openNewWhiteboard(
            importedPhoto = importedPhoto,
            settings = settings,
            workspaceMode = CanvasWorkspaceMode.DRAWING_STUDIO
        )
    }

    fun openNewWhiteboard(
        importedPhoto: Bitmap? = null,
        settings: PersonalizationSettings? = null,
        workspaceMode: CanvasWorkspaceMode = CanvasWorkspaceMode.INFINITE_WHITEBOARD,
    ) {
        nextElementId = 1L
        nextLayerId = 2L
        val currentOverlayActive = _uiState.value.isOverlayActive
        val currentThemeMode = settings?.themeMode ?: _uiState.value.themeMode
        val currentTab = _uiState.value.activeHomeTab
        val defaultStyle = when (workspaceMode) {
            CanvasWorkspaceMode.DRAWING_STUDIO, CanvasWorkspaceMode.SCREENSHOT_MARKUP -> CanvasStyle.PAPER
            CanvasWorkspaceMode.INFINITE_WHITEBOARD -> settings?.defaultPaperTemplate ?: CanvasStyle.DOT_GRID
        }
        val isDarkCanvas = defaultStyle == CanvasStyle.DARK_BOARD || defaultStyle == CanvasStyle.BLUEPRINT
        val defaultPen = settings?.defaultPenStyle ?: PenStyle.NORMAL
        val defaultThickness = settings?.defaultPenThickness ?: 6f
        val defaultColor = settings?.defaultPenColorArgb?.let { Color(it) }
            ?: if (isDarkCanvas) ChalkWhite else InkBlack
        val adjustedColor = if (isDarkCanvas && defaultColor == InkBlack) ChalkWhite else defaultColor
        val defaultTitle = when (workspaceMode) {
            CanvasWorkspaceMode.DRAWING_STUDIO -> "Untitled Drawing"
            CanvasWorkspaceMode.INFINITE_WHITEBOARD -> "Untitled Board"
            CanvasWorkspaceMode.SCREENSHOT_MARKUP -> "Screen Annotation"
        }
        if (settings != null) {
            autosaveEnabledFlag = settings.autosaveEnabled
            featureFlags = settings.featureFlags
        }
        _uiState.value = PanDrawUiState(
            currentDestination = AppDestination.WHITEBOARD,
            activeHomeTab = currentTab,
            workspaceMode = workspaceMode,
            themeMode = currentThemeMode,
            currentDrawingTitle = defaultTitle,
            canvasStyle = defaultStyle,
            activePenStyle = defaultPen,
            selectedColor = adjustedColor,
            penWidth = defaultThickness,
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
                eraserCursorWorld = null,
                lassoSelection = null,
                lassoPolygon = emptyList()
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
                    undoStack = draft.undoStack.takeLast(maxUndoSteps),
                    redoStack = draft.redoStack.takeLast(maxUndoSteps),
                    canvasStyle = draft.canvasStyle,
                    selectedColor = if (isDarkBoard) ChalkWhite else InkBlack,
                    overlayPhoto = loadedPhoto,
                    isCanvasLocked = false,
                    isDrawingVisible = true,
                    isToolbarMinimized = false,
                    isUiHidden = false,
                    hasInteracted = true,
                    pendingTextDraft = null,
                    eraserCursorWorld = null,
                    lassoSelection = null,
                    lassoPolygon = emptyList()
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
        if (!autosaveEnabledFlag) return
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
        val nonLaserElements = snapshot.elements.filterNot { it is DrawingElement.InkStroke && it.isLaser }
        if (nonLaserElements.isEmpty() && snapshot.overlayPhoto == null) {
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
                elements = nonLaserElements,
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
            val restoredMode = runCatching { CanvasWorkspaceMode.valueOf(entity.workspaceType) }
                .getOrDefault(CanvasWorkspaceMode.INFINITE_WHITEBOARD)

            _uiState.update { current ->
                current.copy(
                    currentDestination = AppDestination.WHITEBOARD,
                    workspaceMode = restoredMode,
                    currentDrawingId = entity.id,
                    currentDrawingTitle = entity.title,
                    currentFolderId = entity.folderId,
                    isFavorite = entity.isFavorite,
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
                    pendingStickyDraft = null,
                    selectedObjectId = null,
                    eraserCursorWorld = null,
                    lassoSelection = null,
                    lassoPolygon = emptyList()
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

                val cleanElements = snapshot.elements.filterNot { it is DrawingElement.InkStroke && it.isLaser }

                val thumbnail = withContext(Dispatchers.Default) {
                    ImageUtils.renderThumbnailBitmap(
                        viewportWidth = viewportWidth,
                        viewportHeight = viewportHeight,
                        zoom = snapshot.zoom,
                        panOffset = snapshot.panOffset,
                        canvasStyle = snapshot.canvasStyle,
                        overlayPhoto = snapshot.overlayPhoto,
                        layers = snapshot.layers,
                        elements = cleanElements
                    )
                }

                val jsonPayload = withContext(Dispatchers.Default) {
                    DrawingSerializer.encode(
                        canvasStyle = snapshot.canvasStyle,
                        layers = snapshot.layers,
                        activeLayerId = snapshot.activeLayerId,
                        elements = cleanElements,
                        photoPath = persistedPhotoPath,
                        photoOpacity = snapshot.overlayPhoto?.opacity ?: 1f
                    )
                }

                val savedId = repo.saveDrawing(
                    existingId = snapshot.currentDrawingId,
                    title = cleanTitle,
                    canvasStyle = snapshot.canvasStyle,
                    elementCount = cleanElements.size,
                    payloadJson = jsonPayload,
                    thumbnailBitmap = thumbnail,
                    folderId = snapshot.currentFolderId,
                    workspaceMode = snapshot.workspaceMode,
                    isFavorite = snapshot.isFavorite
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

    fun renameDrawing(id: Long, title: String) {
        val repo = historyRepository ?: return
        val clean = title.trim().ifBlank { return }
        viewModelScope.launch {
            repo.renameDrawing(id, clean)
            _uiState.update { state ->
                if (state.currentDrawingId == id) state.copy(currentDrawingTitle = clean) else state
            }
        }
    }

    fun moveDrawingToFolder(id: Long, folderId: Long?) {
        val repo = historyRepository ?: return
        viewModelScope.launch {
            repo.moveDrawingToFolder(id, folderId)
            _uiState.update { state ->
                if (state.currentDrawingId == id) state.copy(currentFolderId = folderId) else state
            }
        }
    }

    fun toggleFavoriteDrawing(id: Long) {
        val repo = historyRepository ?: return
        viewModelScope.launch {
            repo.toggleFavoriteDrawing(id)
            _uiState.update { state ->
                if (state.currentDrawingId == id) state.copy(isFavorite = !state.isFavorite) else state
            }
        }
    }

    fun duplicateDrawing(id: Long, onDone: (Long?) -> Unit = {}) {
        val repo = historyRepository ?: return onDone(null)
        viewModelScope.launch {
            val copyId = repo.duplicateDrawing(id)
            onDone(copyId)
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
        _uiState.update {
            it.copy(
                activeTool = DrawingTool.PEN,
                activePenStyle = style
            )
        }
    }

    fun selectLinePattern(pattern: LinePattern) {
        _uiState.update {
            it.copy(
                activeLinePattern = pattern,
                dashedStroke = pattern == LinePattern.DASHED
            )
        }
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
                penWidth = preset.strokeWidth,
                gradientInkEnabled = preset.gradientEndColorArgb != null,
                gradientSecondaryColor = preset.gradientEndColorArgb?.let { c -> Color(c) } ?: it.gradientSecondaryColor
            )
        }
    }

    fun applyPersonalizationSettings(settings: PersonalizationSettings) {
        featureFlags = settings.featureFlags
        autosaveEnabledFlag = settings.autosaveEnabled
        _uiState.update { it.copy(themeMode = settings.themeMode) }
    }

    fun applyFeatureFlags(flags: FeatureFlags) {
        featureFlags = flags
    }

    fun selectPaperSize(size: PaperSize) {
        _uiState.update { it.copy(paperSize = size) }
    }

    fun toggleGradientInk() {
        _uiState.update { it.copy(gradientInkEnabled = !it.gradientInkEnabled) }
    }

    fun setGradientSecondaryColor(color: Color) {
        _uiState.update { it.copy(gradientSecondaryColor = color, gradientInkEnabled = true) }
    }

    fun recordStrokePressure(pressure: Float) {
        if (featureFlags.pressureSensitivityEnabled && pressure > 0f && pressure.isFinite()) {
            latestPointerPressure = pressure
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
            state.copy(
                rulerState = r.copy(
                    centerWorld = r.centerWorld + deltaWorld,
                    angleDegrees = r.angleDegrees + rotationDeltaDeg
                )
            )
        }
    }

    fun resetRulerAngle() {
        _uiState.update { it.copy(rulerState = it.rulerState.copy(angleDegrees = 0f)) }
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

    fun toggleAngleSnap15() {
        _uiState.update { it.copy(angleSnap15 = !it.angleSnap15) }
    }

    fun toggleDashedStroke() {
        _uiState.update { state ->
            val next = !state.dashedStroke
            state.copy(
                dashedStroke = next,
                activeLinePattern = if (next) LinePattern.DASHED else LinePattern.SOLID
            )
        }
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

    fun startScreenshotHideMode(durationMs: Long = 3_500L) {
        screenshotJob?.cancel()
        _uiState.update { it.copy(isUiHidden = true, isScreenshotCountdownActive = true) }
        screenshotJob = viewModelScope.launch {
            delay(durationMs)
            _uiState.update { it.copy(isUiHidden = false, isScreenshotCountdownActive = false) }
        }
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
                el.layerId in unlockedVisibleLayerIds && DrawingGeometry.hitsTextBounds(el, worldPoint, 20f / state.zoom)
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
                val nextUndo = (state.undoStack + listOf(state.elements)).takeLast(maxUndoSteps)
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
                val nextUndo = (state.undoStack + listOf(state.elements)).takeLast(maxUndoSteps)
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

    // Sticky note, image insertion & object manipulation
    fun selectStickyColor(colorArgb: Int) {
        _uiState.update { it.copy(activeTool = DrawingTool.STICKY_NOTE, activeStickyColorArgb = colorArgb) }
    }

    fun openStickyDraftAt(worldPoint: Offset, onLockedAttempt: () -> Unit = {}) {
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

        val hitSticky = state.elements
            .asReversed()
            .filterIsInstance<DrawingElement.StickyNoteElement>()
            .firstOrNull { el ->
                el.layerId in unlockedVisibleLayerIds && DrawingGeometry.hitsStickyBounds(el, worldPoint, 16f / state.zoom)
            }

        val draft = if (hitSticky != null) {
            StickyNoteDraftState(
                worldPosition = hitSticky.position,
                editingElementId = hitSticky.id,
                initialText = hitSticky.text,
                initialColorArgb = hitSticky.colorArgb
            )
        } else {
            StickyNoteDraftState(
                worldPosition = worldPoint - Offset(110f, 80f),
                editingElementId = null,
                initialText = "",
                initialColorArgb = state.activeStickyColorArgb
            )
        }
        _uiState.update { it.copy(pendingStickyDraft = draft, hasInteracted = true) }
    }

    fun commitStickyDraft(text: String, colorArgb: Int) {
        val trimmed = text.trim()
        _uiState.update { state ->
            val draft = state.pendingStickyDraft ?: return@update state
            val nextUndo = (state.undoStack + listOf(state.elements)).takeLast(maxUndoSteps)
            if (draft.editingElementId != null) {
                val updated = if (trimmed.isEmpty()) {
                    state.elements.filterNot { it.id == draft.editingElementId }
                } else {
                    state.elements.map { el ->
                        if (el.id == draft.editingElementId && el is DrawingElement.StickyNoteElement) {
                            el.copy(text = trimmed, colorArgb = colorArgb)
                        } else el
                    }
                }
                state.copy(
                    elements = updated,
                    undoStack = nextUndo,
                    redoStack = emptyList(),
                    pendingStickyDraft = null,
                    activeStickyColorArgb = colorArgb,
                    selectedObjectId = if (trimmed.isEmpty()) null else draft.editingElementId
                )
            } else if (trimmed.isNotEmpty()) {
                val layerId = state.activeLayer?.id ?: state.activeLayerId
                val sticky = DrawingElement.StickyNoteElement(
                    id = nextElementId++,
                    layerId = layerId,
                    text = trimmed,
                    position = draft.worldPosition,
                    colorArgb = colorArgb
                )
                state.copy(
                    elements = state.elements + sticky,
                    undoStack = nextUndo,
                    redoStack = emptyList(),
                    pendingStickyDraft = null,
                    activeStickyColorArgb = colorArgb,
                    selectedObjectId = sticky.id,
                    isDrawingVisible = true
                )
            } else {
                state.copy(pendingStickyDraft = null)
            }
        }
        scheduleAutoSave()
    }

    fun dismissStickyDraft() {
        _uiState.update { it.copy(pendingStickyDraft = null) }
    }

    fun insertImageElement(bitmap: Bitmap, onLockedAttempt: () -> Unit = {}) {
        val repo = historyRepository ?: return
        val state = _uiState.value
        val activeLayer = state.activeLayer
        if (state.isCanvasLocked || activeLayer == null || activeLayer.isLocked || !activeLayer.isVisible) {
            onLockedAttempt()
            return
        }
        viewModelScope.launch {
            val savedPath = repo.persistImageAssetBitmap(bitmap) ?: return@launch
            val cur = _uiState.value
            val aspect = (bitmap.height.toFloat() / bitmap.width.toFloat().coerceAtLeast(1f)).coerceIn(0.25f, 3.0f)
            val widthWorld = 420f
            val heightWorld = widthWorld * aspect
            val centerWorld = if (viewportSize.width > 0 && viewportSize.height > 0) {
                Offset(
                    x = (viewportSize.width / 2f - cur.panOffset.x) / cur.zoom - widthWorld / 2f,
                    y = (viewportSize.height / 2f - cur.panOffset.y) / cur.zoom - heightWorld / 2f
                )
            } else {
                Offset(-widthWorld / 2f, -heightWorld / 2f)
            }
            val imgEl = DrawingElement.ImageElement(
                id = nextElementId++,
                layerId = cur.activeLayer?.id ?: cur.activeLayerId,
                localPath = savedPath,
                position = centerWorld,
                widthWorld = widthWorld,
                heightWorld = heightWorld
            )
            _uiState.update { latest ->
                val nextUndo = (latest.undoStack + listOf(latest.elements)).takeLast(maxUndoSteps)
                latest.copy(
                    elements = latest.elements + imgEl,
                    undoStack = nextUndo,
                    redoStack = emptyList(),
                    selectedObjectId = imgEl.id,
                    activeTool = DrawingTool.PAN,
                    isDrawingVisible = true,
                    hasInteracted = true
                )
            }
            scheduleAutoSave()
        }
    }

    fun deleteSelectedObject() {
        _uiState.update { state ->
            val targetId = state.selectedObjectId ?: return@update state
            if (state.elements.none { it.id == targetId }) return@update state.copy(selectedObjectId = null)
            val nextUndo = (state.undoStack + listOf(state.elements)).takeLast(maxUndoSteps)
            state.copy(
                elements = state.elements.filterNot { it.id == targetId },
                undoStack = nextUndo,
                redoStack = emptyList(),
                selectedObjectId = null
            )
        }
        scheduleAutoSave()
    }

    fun clearSelectedObject() {
        if (_uiState.value.selectedObjectId != null) {
            _uiState.update { it.copy(selectedObjectId = null) }
        }
    }

    fun onObjectTapOrStartDrag(worldPoint: Offset): Boolean {
        val state = _uiState.value
        if (state.isCanvasLocked) return false
        val unlockedVisibleLayerIds = state.layers
            .filter { it.isVisible && !it.isLocked }
            .map { it.id }
            .toSet()

        val currentlySelected = state.selectedObjectId?.let { id ->
            state.elements.firstOrNull { it.id == id && it.layerId in unlockedVisibleLayerIds }
        }
        if (currentlySelected != null &&
            DrawingGeometry.hitsResizeHandle(currentlySelected, worldPoint, 28f / state.zoom)
        ) {
            objectDragId = currentlySelected.id
            objectDragIsResize = true
            objectDragUndoPushed = false
            return true
        }

        val hitObj = state.elements
            .asReversed()
            .firstOrNull { el ->
                el.layerId in unlockedVisibleLayerIds && when (el) {
                    is DrawingElement.StickyNoteElement -> DrawingGeometry.hitsStickyBounds(el, worldPoint, 10f / state.zoom)
                    is DrawingElement.ImageElement -> DrawingGeometry.hitsImageBounds(el, worldPoint, 10f / state.zoom)
                    else -> false
                }
            }

        return if (hitObj != null) {
            objectDragId = hitObj.id
            objectDragIsResize = false
            objectDragUndoPushed = false
            _uiState.update { it.copy(selectedObjectId = hitObj.id, hasInteracted = true) }
            true
        } else {
            objectDragId = null
            objectDragIsResize = false
            if (state.selectedObjectId != null) {
                _uiState.update { it.copy(selectedObjectId = null) }
            }
            false
        }
    }

    fun onObjectDragDelta(deltaWorld: Offset) {
        val targetId = objectDragId ?: return
        _uiState.update { state ->
            val undo = if (!objectDragUndoPushed) {
                objectDragUndoPushed = true
                (state.undoStack + listOf(state.elements)).takeLast(maxUndoSteps)
            } else state.undoStack
            val updated = state.elements.map { el ->
                if (el.id == targetId) {
                    if (objectDragIsResize) DrawingGeometry.resizeElement(el, deltaWorld)
                    else DrawingGeometry.translateElement(el, deltaWorld)
                } else el
            }
            state.copy(
                elements = updated,
                undoStack = undo,
                redoStack = emptyList()
            )
        }
    }

    fun onObjectDragEnd() {
        val moved = objectDragUndoPushed
        objectDragId = null
        objectDragIsResize = false
        objectDragUndoPushed = false
        if (moved) scheduleAutoSave()
    }

    // Lasso Actions
    fun duplicateLassoSelection() {
        _uiState.update { state ->
            val sel = state.lassoSelection ?: return@update state
            if (sel.selectedIds.isEmpty()) return@update state
            val cloned = state.elements
                .filter { it.id in sel.selectedIds }
                .map { DrawingGeometry.cloneElementWithNewId(it, nextElementId++, Offset(32f, 32f)) }
            if (cloned.isEmpty()) return@update state
            val nextUndo = (state.undoStack + listOf(state.elements)).takeLast(maxUndoSteps)
            val newBounds = DrawingGeometry.computeSelectionBounds(cloned)
            state.copy(
                elements = state.elements + cloned,
                undoStack = nextUndo,
                redoStack = emptyList(),
                lassoSelection = newBounds
            )
        }
        scheduleAutoSave()
    }

    fun deleteLassoSelection() {
        _uiState.update { state ->
            val sel = state.lassoSelection ?: return@update state
            if (sel.selectedIds.isEmpty()) return@update state
            val remaining = state.elements.filterNot { it.id in sel.selectedIds }
            val nextUndo = (state.undoStack + listOf(state.elements)).takeLast(maxUndoSteps)
            state.copy(
                elements = remaining,
                undoStack = nextUndo,
                redoStack = emptyList(),
                lassoSelection = null,
                lassoPolygon = emptyList()
            )
        }
        scheduleAutoSave()
    }

    fun clearLassoSelection() {
        _uiState.update { it.copy(lassoSelection = null, lassoPolygon = emptyList()) }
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
            val nextUndo = (state.undoStack + listOf(state.elements)).takeLast(maxUndoSteps)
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
        screenshotJob?.cancel()
        _uiState.update { it.copy(isUiHidden = !it.isUiHidden, isScreenshotCountdownActive = false) }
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
            val b = DrawingGeometry.elementBounds(el)
            minX = min(minX, b[0])
            minY = min(minY, b[1])
            maxX = max(maxX, b[2])
            maxY = max(maxY, b[3])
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
        val projectedPt = DrawingGeometry.projectOntoRulerIfClose(worldPoint, state.rulerState, state.zoom)

        when (state.activeTool) {
            DrawingTool.PAN -> Unit
            DrawingTool.TEXT -> openTextDraftAt(worldPoint, onLockedLayerAttempt)
            DrawingTool.STICKY_NOTE -> openStickyDraftAt(worldPoint, onLockedLayerAttempt)
            DrawingTool.STICKER -> {
                val sticker = DrawingElement.StickerElement(
                    id = nextElementId++,
                    layerId = layerId,
                    glyph = state.activeSticker,
                    position = worldPoint,
                    sizeWorld = (state.penWidth * 8f).coerceIn(38f, 96f)
                )
                _uiState.update { it.copy(activeElement = sticker, hasInteracted = true, isDrawingVisible = true) }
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
                    _uiState.update { it.copy(lassoSelection = null, lassoPolygon = listOf(worldPoint), hasInteracted = true) }
                }
            }
            DrawingTool.LASER -> {
                val laserStroke = DrawingElement.InkStroke(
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
                _uiState.update { it.copy(activeElement = laserStroke, hasInteracted = true, isDrawingVisible = true) }
            }
            DrawingTool.PEN -> {
                val initPressures = if (featureFlags.pressureSensitivityEnabled && latestPointerPressure > 0f) {
                    listOf(latestPointerPressure)
                } else emptyList()
                val stroke = DrawingElement.InkStroke(
                    id = nextElementId++,
                    layerId = layerId,
                    points = listOf(projectedPt),
                    colorArgb = state.selectedColor.toArgb(),
                    strokeWidth = state.penWidth,
                    alpha = state.inkOpacity,
                    isHighlighter = false,
                    isCalligraphy = state.activePenStyle == PenStyle.CALLIGRAPHY,
                    isDashed = state.activeLinePattern == LinePattern.DASHED || state.dashedStroke,
                    penStyle = state.activePenStyle,
                    linePattern = if (state.dashedStroke && state.activeLinePattern == LinePattern.SOLID) LinePattern.DASHED else state.activeLinePattern,
                    gradientEndColorArgb = if (state.gradientInkEnabled && featureFlags.gradientInkEnabled) {
                        state.gradientSecondaryColor.toArgb()
                    } else null,
                    pointPressures = initPressures,
                )
                _uiState.update {
                    it.copy(
                        activeElement = stroke,
                        hasInteracted = true,
                        isDrawingVisible = true,
                        recognizedShapeSuggestion = null
                    )
                }
            }
            DrawingTool.CALLIGRAPHY -> {
                val stroke = DrawingElement.InkStroke(
                    id = nextElementId++,
                    layerId = layerId,
                    points = listOf(projectedPt),
                    colorArgb = state.selectedColor.toArgb(),
                    strokeWidth = state.calligraphyWidth,
                    alpha = state.inkOpacity,
                    isHighlighter = false,
                    isCalligraphy = true,
                    isDashed = false,
                    penStyle = PenStyle.CALLIGRAPHY,
                    linePattern = LinePattern.SOLID
                )
                _uiState.update { it.copy(activeElement = stroke, hasInteracted = true, isDrawingVisible = true) }
            }
            DrawingTool.HIGHLIGHTER -> {
                val stroke = DrawingElement.InkStroke(
                    id = nextElementId++,
                    layerId = layerId,
                    points = listOf(projectedPt),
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
                val startPt = DrawingGeometry.maybeSnap(worldPoint, state.snapToGrid)
                val resolvedPattern = if (state.dashedStroke && state.activeLinePattern == LinePattern.SOLID) {
                    LinePattern.DASHED
                } else state.activeLinePattern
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
                    isDashed = resolvedPattern == LinePattern.DASHED,
                    linePattern = resolvedPattern
                )
                _uiState.update { it.copy(activeElement = shape, hasInteracted = true, isDrawingVisible = true) }
            }
            DrawingTool.ERASER -> {
                if (state.eraserMode == EraserMode.CLEAR_ALL) {
                    clearAllInk()
                } else {
                    eraseBatchUndoPushed = false
                    eraseAtPoints(listOf(worldPoint))
                }
            }
        }
    }

    fun updateStrokeOrErase(worldPoint: Offset) {
        updateStrokeBatch(listOf(worldPoint))
    }

    fun updateStrokeBatch(worldPoints: List<Offset>) {
        if (worldPoints.isEmpty()) return
        val state = _uiState.value
        if (state.isCanvasLocked) return
        if (state.activeTool == DrawingTool.ERASER) {
            if (state.eraserMode != EraserMode.CLEAR_ALL) {
                eraseAtPoints(worldPoints)
            }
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
        val updated: DrawingElement = when (active) {
            is DrawingElement.InkStroke -> {
                val minStep = 1.1f / state.zoom
                val mutablePoints = active.points.toMutableList()
                val mutablePressures = active.pointPressures.toMutableList()
                var last = mutablePoints.lastOrNull()
                for (rawPt in worldPoints) {
                    val pt = DrawingGeometry.projectOntoRulerIfClose(rawPt, state.rulerState, state.zoom)
                    if (last == null || (pt - last).getDistance() >= minStep) {
                        mutablePoints.add(pt)
                        if (mutablePressures.isNotEmpty() || (featureFlags.pressureSensitivityEnabled && latestPointerPressure > 0f)) {
                            mutablePressures.add(latestPointerPressure.takeIf { it > 0f } ?: 0.5f)
                        }
                        last = pt
                    }
                }
                if (mutablePoints.size == active.points.size) return
                active.copy(
                    points = mutablePoints,
                    pointPressures = mutablePressures,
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
            val start = stroke.points.first()
            val rawEnd = stroke.points.last()
            val end = if (state.angleSnap15) DrawingGeometry.snap15Degrees(start, rawEnd) else rawEnd
            val shape = DrawingElement.ShapeElement(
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
            eraseBatchUndoPushed = false
            _uiState.update { it.copy(eraserCursorWorld = null) }
            scheduleAutoSave()
            return
        }
        if (state.activeTool == DrawingTool.LASSO) {
            if (lassoMoveAnchorWorld != null) {
                lassoMoveAnchorWorld = null
                lassoMoveUndoPushed = false
                scheduleAutoSave()
            } else {
                val unlockedVisibleLayerIds = state.layers.filter { it.isVisible && !it.isLocked }.map { it.id }.toSet()
                val selection = DrawingGeometry.selectByLasso(state.elements, unlockedVisibleLayerIds, state.lassoPolygon)
                _uiState.update { it.copy(lassoSelection = selection, lassoPolygon = emptyList()) }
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
            val shapeCandidate = if (
                featureFlags.autoShapeRecognitionEnabled &&
                active is DrawingElement.InkStroke &&
                !active.isLaser &&
                !active.isHighlighter &&
                active.points.size >= 8
            ) {
                LocalOfflineAiService.recognizeDrawnShape(active.points)
            } else null

            _uiState.update { current ->
                val committed = if (isLaser) {
                    (active as DrawingElement.InkStroke).copy(createdAtMs = System.currentTimeMillis())
                } else active
                val nextUndo = if (isLaser) {
                    current.undoStack
                } else {
                    (current.undoStack + listOf(current.elements)).takeLast(maxUndoSteps)
                }
                current.copy(
                    elements = current.elements + committed,
                    activeElement = null,
                    undoStack = nextUndo,
                    redoStack = if (isLaser) current.redoStack else emptyList(),
                    recognizedShapeSuggestion = shapeCandidate
                )
            }
            if (!isLaser) scheduleAutoSave()
        } else {
            _uiState.update { it.copy(activeElement = null) }
        }
    }

    fun applyRecognizedShapeSuggestion() {
        val state = _uiState.value
        val candidate = state.recognizedShapeSuggestion ?: return
        val lastStroke = state.elements.lastOrNull() as? DrawingElement.InkStroke ?: return
        val shape = DrawingElement.ShapeElement(
            id = nextElementId++,
            layerId = lastStroke.layerId,
            shapeType = candidate.shapeType,
            start = candidate.start,
            end = candidate.end,
            colorArgb = lastStroke.colorArgb,
            strokeWidth = lastStroke.strokeWidth,
            alpha = lastStroke.alpha,
            isFilled = false,
            isDashed = lastStroke.isDashed,
            linePattern = lastStroke.linePattern
        )
        _uiState.update { cur ->
            val nextUndo = (cur.undoStack + listOf(cur.elements)).takeLast(maxUndoSteps)
            cur.copy(
                elements = cur.elements.dropLast(1) + shape,
                undoStack = nextUndo,
                redoStack = emptyList(),
                recognizedShapeSuggestion = null
            )
        }
        scheduleAutoSave()
    }

    fun dismissRecognizedShapeSuggestion() {
        _uiState.update { it.copy(recognizedShapeSuggestion = null) }
    }

    fun exportCurrentCanvasSvg(
        context: Context,
        saveToDownloads: Boolean = true,
        onResult: (SvgExportResult) -> Unit,
    ) {
        val state = _uiState.value
        _uiState.update { it.copy(isExporting = true) }
        viewModelScope.launch {
            val result = SvgExporter.exportSvg(
                context = context.applicationContext,
                title = state.currentDrawingTitle,
                canvasStyle = state.canvasStyle,
                paperSize = state.paperSize,
                layers = state.layers,
                elements = state.elements,
                saveToDownloads = saveToDownloads
            )
            _uiState.update { it.copy(isExporting = false) }
            onResult(result)
        }
    }

    fun exportCurrentCanvasPdf(
        context: Context,
        saveToDownloads: Boolean = true,
        onResult: (PdfExportResult?) -> Unit,
    ) {
        val state = _uiState.value
        val vw = if (viewportSize.width > 0) viewportSize.width else 1600
        val vh = if (viewportSize.height > 0) viewportSize.height else 1200
        val cleanElements = state.elements.filterNot { it is DrawingElement.InkStroke && it.isLaser }
        _uiState.update { it.copy(isExporting = true) }
        viewModelScope.launch {
            val result = ImageUtils.exportCanvasAsPdf(
                context = context.applicationContext,
                title = state.currentDrawingTitle,
                viewportWidth = vw,
                viewportHeight = vh,
                zoom = state.zoom,
                panOffset = state.panOffset,
                canvasStyle = state.canvasStyle,
                overlayPhoto = state.overlayPhoto,
                layers = state.layers,
                elements = cleanElements,
                saveToDownloads = saveToDownloads
            )
            _uiState.update { it.copy(isExporting = false) }
            onResult(result)
        }
    }

    fun saveVersionSnapshot(context: Context, summaryLabel: String = "Manual Snapshot", onSaved: () -> Unit = {}) {
        val state = _uiState.value
        val cleanElements = state.elements.filterNot { it is DrawingElement.InkStroke && it.isLaser }
        if (cleanElements.isEmpty()) return
        val docId = state.currentDrawingId ?: 0L
        viewModelScope.launch(Dispatchers.IO) {
            val dao: DocumentVersionDao = PanDrawDatabase.getInstance(context.applicationContext).documentVersionDao()
            val json = DrawingSerializer.encode(
                canvasStyle = state.canvasStyle,
                layers = state.layers,
                activeLayerId = state.activeLayerId,
                elements = cleanElements,
                photoPath = state.overlayPhoto?.localPath,
                photoOpacity = state.overlayPhoto?.opacity ?: 1f
            )
            val extracted = DrawingSerializer.extractReadableText(cleanElements)
            dao.insert(
                DocumentVersionEntity(
                    docType = "whiteboard",
                    docId = docId,
                    title = state.currentDrawingTitle,
                    summary = "$summaryLabel • ${cleanElements.size} items",
                    payloadJson = json,
                    extractedText = extracted,
                    createdAt = System.currentTimeMillis()
                )
            )
            dao.pruneOldVersions("whiteboard", docId, 15)
            val refreshed = dao.getVersions("whiteboard", docId)
            _uiState.update { it.copy(documentVersions = refreshed) }
            withContext(Dispatchers.Main) { onSaved() }
        }
    }

    fun loadDocumentVersions(context: Context) {
        val docId = _uiState.value.currentDrawingId ?: 0L
        viewModelScope.launch(Dispatchers.IO) {
            val dao = PanDrawDatabase.getInstance(context.applicationContext).documentVersionDao()
            val list = dao.getVersions("whiteboard", docId)
            _uiState.update { it.copy(documentVersions = list) }
        }
    }

    fun restoreVersionSnapshot(version: DocumentVersionEntity) {
        val payload = runCatching { DrawingSerializer.decode(version.payloadJson) }.getOrNull() ?: return
        nextElementId = (payload.elements.maxOfOrNull { it.id } ?: 0L) + 1L
        nextLayerId = (payload.layers.maxOfOrNull { it.id } ?: 1L) + 1L
        _uiState.update { cur ->
            val nextUndo = (cur.undoStack + listOf(cur.elements)).takeLast(maxUndoSteps)
            cur.copy(
                currentDestination = AppDestination.WHITEBOARD,
                currentDrawingTitle = version.title,
                canvasStyle = payload.canvasStyle,
                layers = payload.layers,
                activeLayerId = payload.activeLayerId,
                elements = payload.elements,
                undoStack = nextUndo,
                redoStack = emptyList(),
                hasInteracted = true
            )
        }
        scheduleAutoSave()
    }

    fun summarizeBoardOffline(): AiExecutionResult {
        val state = _uiState.value
        val lines = state.elements.mapNotNull { el ->
            when (el) {
                is DrawingElement.TextElement -> el.text
                is DrawingElement.StickyNoteElement -> el.text
                else -> null
            }
        }
        return LocalOfflineAiService.summarize(state.currentDrawingTitle, lines)
    }

    fun buildMindMapOffline(): AiExecutionResult {
        val state = _uiState.value
        val lines = state.elements.mapNotNull { el ->
            when (el) {
                is DrawingElement.TextElement -> el.text
                is DrawingElement.StickyNoteElement -> el.text
                else -> null
            }
        }
        return LocalOfflineAiService.buildMindMapOutline(state.currentDrawingTitle, lines)
    }

    fun evaluateMathOffline(expression: String): AiExecutionResult {
        return LocalOfflineAiService.evaluateMath(expression)
    }

    fun insertAiTextNoteOnCanvas(content: String) {
        val trimmed = content.trim()
        if (trimmed.isBlank()) return
        val state = _uiState.value
        val centerWorld = Offset(
            x = (viewportSize.width / 2f - state.panOffset.x) / state.zoom - 120f,
            y = (viewportSize.height / 2f - state.panOffset.y) / state.zoom
        )
        val el = DrawingElement.TextElement(
            id = nextElementId++,
            layerId = state.activeLayerId,
            text = trimmed,
            position = centerWorld,
            fontSizeWorld = state.textFontSize.coerceIn(20f, 34f),
            colorArgb = ChalkWhite.toArgb(),
            alpha = 1f,
            hasBackdrop = true
        )
        _uiState.update { cur ->
            val nextUndo = (cur.undoStack + listOf(cur.elements)).takeLast(maxUndoSteps)
            cur.copy(
                elements = cur.elements + el,
                undoStack = nextUndo,
                redoStack = emptyList(),
                isDrawingVisible = true,
                hasInteracted = true
            )
        }
        scheduleAutoSave()
    }

    fun cancelActiveStroke() {
        eraseBatchUndoPushed = false
        lassoMoveAnchorWorld = null
        lassoMoveUndoPushed = false
        _uiState.update { it.copy(activeElement = null, eraserCursorWorld = null, lassoPolygon = emptyList()) }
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

    private fun eraseAtPoints(worldPoints: List<Offset>) {
        if (worldPoints.isEmpty()) return
        _uiState.update { state ->
            val unlockedVisibleLayerIds = state.layers
                .filter { it.isVisible && !it.isLocked }
                .map { it.id }
                .toSet()

            val baseRadius = state.eraserWidth / 2f + (8f / state.zoom)
            val remaining = if (state.eraserMode == EraserMode.PIXEL) {
                state.elements.flatMap { element ->
                    if (element.layerId !in unlockedVisibleLayerIds) {
                        listOf(element)
                    } else {
                        DrawingGeometry.erasePixelFromElement(
                            element = element,
                            erasePoints = worldPoints,
                            baseRadius = baseRadius,
                            nextId = { nextElementId++ }
                        )
                    }
                }
            } else {
                state.elements.filterNot { element ->
                    element.layerId in unlockedVisibleLayerIds &&
                        worldPoints.any { pt ->
                            DrawingGeometry.hitsElement(element, pt, baseRadius + element.strokeWidth / 2f)
                        }
                }
            }

            val lastCursor = worldPoints.last()
            if (remaining == state.elements) {
                state.copy(eraserCursorWorld = lastCursor, hasInteracted = true)
            } else {
                val nextUndo = if (!eraseBatchUndoPushed) {
                    eraseBatchUndoPushed = true
                    (state.undoStack + listOf(state.elements)).takeLast(maxUndoSteps)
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

    fun undo() {
        _uiState.update { state ->
            if (state.undoStack.isEmpty()) return@update state
            val previous = state.undoStack.last()
            state.copy(
                elements = previous,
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
            val next = state.redoStack.last()
            state.copy(
                elements = next,
                undoStack = (state.undoStack + listOf(state.elements)).takeLast(maxUndoSteps),
                redoStack = state.redoStack.dropLast(1),
                lassoSelection = null
            )
        }
        scheduleAutoSave()
    }

    fun clearActiveLayer() {
        _uiState.update { state ->
            val layerId = state.activeLayerId
            val hasLayerElements = state.elements.any { it.layerId == layerId }
            if (!hasLayerElements) return@update state
            val nextUndo = (state.undoStack + listOf(state.elements)).takeLast(maxUndoSteps)
            state.copy(
                elements = state.elements.filterNot { it.layerId == layerId },
                activeElement = null,
                undoStack = nextUndo,
                redoStack = emptyList(),
                lassoSelection = null
            )
        }
        scheduleAutoSave()
    }

    fun clearAllInk() {
        _uiState.update { state ->
            if (state.elements.isEmpty()) return@update state
            val nextUndo = (state.undoStack + listOf(state.elements)).takeLast(maxUndoSteps)
            state.copy(
                elements = emptyList(),
                activeElement = null,
                undoStack = nextUndo,
                redoStack = emptyList(),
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

    fun setExporting(exporting: Boolean) {
        _uiState.update { it.copy(isExporting = exporting) }
    }
}
