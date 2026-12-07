package com.example.viewmodel

import android.graphics.Bitmap
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.IntSize
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.HandwritingRepository
import com.example.data.PlaceholderHandwritingRepository
import com.example.model.CanvasStyle
import com.example.model.DrawingElement
import com.example.model.DrawingTool
import com.example.model.HandwritingCandidate
import com.example.model.HandwritingInkStyle
import com.example.model.HandwritingMode
import com.example.model.OverlayPhoto
import com.example.model.PanDrawUiState
import com.example.model.RecognitionUiState
import com.example.model.ShapeType
import com.example.ui.theme.ChalkWhite
import com.example.ui.theme.InkBlack
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

class PanDrawViewModel(
    private val handwritingRepository: HandwritingRepository = PlaceholderHandwritingRepository(),
) : ViewModel() {

    private val _uiState = MutableStateFlow(PanDrawUiState())
    val uiState: StateFlow<PanDrawUiState> = _uiState.asStateFlow()

    private var nextId = 1L
    private var viewportSize = IntSize.Zero
    private var eraseBatchUndoPushed = false
    private var lastRecognizedStrokeIds: Set<Long> = emptySet()

    companion object {
        const val MIN_ZOOM = 0.20f
        const val MAX_ZOOM = 8.0f
        private const val MAX_UNDO_STEPS = 60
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

    fun selectHandwritingInkStyle(style: HandwritingInkStyle) {
        _uiState.update {
            it.copy(
                handwritingInkStyle = style,
                activeTool = DrawingTool.HANDWRITE
            )
        }
    }

    fun selectHandwritingMode(mode: HandwritingMode) {
        _uiState.update {
            it.copy(
                handwritingMode = mode,
                activeTool = DrawingTool.HANDWRITE
            )
        }
    }

    fun selectColor(color: Color) {
        _uiState.update { state ->
            val nextTool = if (state.activeTool == DrawingTool.PAN || state.activeTool == DrawingTool.ERASER) {
                DrawingTool.PEN
            } else {
                state.activeTool
            }
            state.copy(selectedColor = color, activeTool = nextTool)
        }
    }

    fun updateStrokeWidth(width: Float) {
        _uiState.update { state ->
            when (state.activeTool) {
                DrawingTool.PEN, DrawingTool.PAN -> state.copy(penWidth = width.coerceIn(2f, 40f))
                DrawingTool.HANDWRITE -> state.copy(handwriteWidth = width.coerceIn(2f, 24f))
                DrawingTool.HIGHLIGHTER -> state.copy(highlighterWidth = width.coerceIn(10f, 72f))
                DrawingTool.SHAPE -> state.copy(shapeWidth = width.coerceIn(2f, 32f))
                DrawingTool.ERASER -> state.copy(eraserWidth = width.coerceIn(12f, 84f))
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
        val center = if (viewportSize.width > 0 && viewportSize.height > 0) {
            Offset(viewportSize.width / 2f, viewportSize.height / 2f)
        } else {
            Offset.Zero
        }
        panAndZoom(center, Offset.Zero, factor)
    }

    fun resetView() {
        _uiState.update { state ->
            val center = if (viewportSize.width > 0 && viewportSize.height > 0) {
                Offset(viewportSize.width / 2f, viewportSize.height / 2f)
            } else {
                Offset.Zero
            }
            state.copy(zoom = 1f, panOffset = center)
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
            opacity = 1f
        )
        _uiState.update { state ->
            val center = if (viewportSize.width > 0 && viewportSize.height > 0) {
                Offset(viewportSize.width / 2f, viewportSize.height / 2f)
            } else {
                state.panOffset
            }
            state.copy(
                overlayPhoto = photo,
                zoom = 1f,
                panOffset = center,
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

    fun clearOverlayPhoto() {
        _uiState.update { it.copy(overlayPhoto = null) }
    }

    fun startStrokeOrErase(worldPoint: Offset) {
        val state = _uiState.value
        when (state.activeTool) {
            DrawingTool.PAN -> Unit
            DrawingTool.PEN -> {
                val stroke = DrawingElement.InkStroke(
                    id = nextId++,
                    points = listOf(worldPoint),
                    colorArgb = state.selectedColor.toArgb(),
                    strokeWidth = state.penWidth,
                    alpha = 1f,
                    isHighlighter = false,
                    inkStyle = HandwritingInkStyle.SMOOTH_PEN
                )
                _uiState.update { it.copy(activeElement = stroke, hasInteracted = true) }
            }
            DrawingTool.HANDWRITE -> {
                val effectiveWidth = when (state.handwritingInkStyle) {
                    HandwritingInkStyle.FINE_LINER -> (state.handwriteWidth * 0.7f).coerceAtLeast(2f)
                    HandwritingInkStyle.BRUSH_INK -> (state.handwriteWidth * 1.8f).coerceAtLeast(6f)
                    else -> state.handwriteWidth
                }
                val stroke = DrawingElement.InkStroke(
                    id = nextId++,
                    points = listOf(worldPoint),
                    colorArgb = state.selectedColor.toArgb(),
                    strokeWidth = effectiveWidth,
                    alpha = 1f,
                    isHighlighter = false,
                    inkStyle = state.handwritingInkStyle
                )
                _uiState.update { it.copy(activeElement = stroke, hasInteracted = true) }
            }
            DrawingTool.HIGHLIGHTER -> {
                val stroke = DrawingElement.InkStroke(
                    id = nextId++,
                    points = listOf(worldPoint),
                    colorArgb = state.selectedColor.toArgb(),
                    strokeWidth = state.highlighterWidth,
                    alpha = 0.38f,
                    isHighlighter = true,
                    inkStyle = HandwritingInkStyle.SMOOTH_PEN
                )
                _uiState.update { it.copy(activeElement = stroke, hasInteracted = true) }
            }
            DrawingTool.SHAPE -> {
                val shape = DrawingElement.ShapeElement(
                    id = nextId++,
                    shapeType = state.activeShape,
                    start = worldPoint,
                    end = worldPoint,
                    colorArgb = state.selectedColor.toArgb(),
                    strokeWidth = state.shapeWidth,
                    alpha = 1f
                )
                _uiState.update { it.copy(activeElement = shape, hasInteracted = true) }
            }
            DrawingTool.ERASER -> {
                eraseBatchUndoPushed = false
                eraseAt(worldPoint)
            }
        }
    }

    fun updateStrokeOrErase(worldPoint: Offset) {
        val state = _uiState.value
        if (state.activeTool == DrawingTool.ERASER) {
            eraseAt(worldPoint)
            return
        }
        val active = state.activeElement ?: return
        val updated: DrawingElement = when (active) {
            is DrawingElement.InkStroke -> {
                val last = active.points.lastOrNull()
                if (last != null && (worldPoint - last).getDistance() < 1.5f / state.zoom) {
                    return
                }
                active.copy(points = active.points + worldPoint)
            }
            is DrawingElement.ShapeElement -> {
                active.copy(end = worldPoint)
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
            is DrawingElement.TextElement -> false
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
        } else {
            _uiState.update { it.copy(activeElement = null) }
        }
    }

    fun cancelActiveStroke() {
        eraseBatchUndoPushed = false
        _uiState.update { it.copy(activeElement = null, eraserCursorWorld = null) }
    }

    fun recognizeCurrentInk(emptyPromptMessage: String) {
        val state = _uiState.value
        val inkStrokes = state.elements.filterIsInstance<DrawingElement.InkStroke>()
            .filter { !it.isHighlighter }
        if (inkStrokes.isEmpty()) {
            _uiState.update { it.copy(recognitionUiState = RecognitionUiState.Error(emptyPromptMessage)) }
            return
        }

        // Compute anchor at top-left of recent ink strokes
        var minX = Float.POSITIVE_INFINITY
        var minY = Float.POSITIVE_INFINITY
        for (stroke in inkStrokes) {
            for (pt in stroke.points) {
                minX = min(minX, pt.x)
                minY = min(minY, pt.y)
            }
        }
        val anchor = if (minX.isFinite() && minY.isFinite()) Offset(minX, minY + 32f) else Offset.Zero
        lastRecognizedStrokeIds = inkStrokes.map { it.id }.toSet()

        _uiState.update { it.copy(recognitionUiState = RecognitionUiState.Recognizing) }
        viewModelScope.launch {
            try {
                val result = handwritingRepository.recognizeHandwriting(
                    inkBitmap = null,
                    strokes = inkStrokes,
                    mode = state.handwritingMode
                )
                _uiState.update {
                    it.copy(
                        recognitionUiState = RecognitionUiState.Success(
                            result = result,
                            targetWorldAnchor = anchor
                        )
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        recognitionUiState = RecognitionUiState.Error(
                            e.localizedMessage ?: "Handwriting recognition failed"
                        )
                    )
                }
            }
        }
    }

    fun applyRecognitionCandidate(candidate: HandwritingCandidate, replaceInk: Boolean = true) {
        _uiState.update { state ->
            val successState = state.recognitionUiState as? RecognitionUiState.Success ?: return@update state
            val nextUndo = (state.undoStack + listOf(state.elements)).takeLast(MAX_UNDO_STEPS)
            val baseElements = if (replaceInk && lastRecognizedStrokeIds.isNotEmpty()) {
                state.elements.filterNot { it.id in lastRecognizedStrokeIds }
            } else {
                state.elements
            }
            val textElement = DrawingElement.TextElement(
                id = nextId++,
                text = candidate.text,
                position = successState.targetWorldAnchor,
                fontSizeWorld = (26f / state.zoom).coerceIn(18f, 44f),
                colorArgb = state.selectedColor.toArgb()
            )
            state.copy(
                elements = baseElements + textElement,
                undoStack = nextUndo,
                redoStack = emptyList(),
                recognitionUiState = RecognitionUiState.Idle
            )
        }
        lastRecognizedStrokeIds = emptySet()
    }

    fun dismissRecognition() {
        _uiState.update { it.copy(recognitionUiState = RecognitionUiState.Idle) }
    }

    private fun eraseAt(worldPoint: Offset) {
        _uiState.update { state ->
            val baseRadius = state.eraserWidth / 2f + (8f / state.zoom)
            val remaining = state.elements.filterNot { element ->
                hitsElement(element, worldPoint, baseRadius + element.strokeWidth / 2f)
            }
            if (remaining.size == state.elements.size) {
                state.copy(eraserCursorWorld = worldPoint, hasInteracted = true)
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
                    eraserCursorWorld = worldPoint,
                    hasInteracted = true
                )
            }
        }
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
                    ShapeType.LINE, ShapeType.ARROW -> distanceToSegment(p, s, e) <= threshold
                    ShapeType.RECTANGLE -> {
                        val left = min(s.x, e.x)
                        val right = max(s.x, e.x)
                        val top = min(s.y, e.y)
                        val bottom = max(s.y, e.y)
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
                        val rx = max(1f, kotlin.math.abs(e.x - s.x) / 2f)
                        val ry = max(1f, kotlin.math.abs(e.y - s.y) / 2f)
                        val normX = (p.x - cx) / rx
                        val normY = (p.y - cy) / ry
                        val d = hypot(normX, normY)
                        val approxDist = kotlin.math.abs(d - 1f) * min(rx, ry)
                        approxDist <= threshold
                    }
                }
            }
            is DrawingElement.TextElement -> {
                val lines = element.text.lines()
                val longest = lines.maxOfOrNull { it.length } ?: 6
                val width = longest * element.fontSizeWorld * 0.58f
                val height = lines.size * element.fontSizeWorld * 1.25f
                val left = element.position.x - threshold
                val top = element.position.y - element.fontSizeWorld - threshold
                val right = element.position.x + width + threshold
                val bottom = element.position.y + height + threshold
                p.x in left..right && p.y in top..bottom
            }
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
    }

    fun clearAllInk() {
        _uiState.update { state ->
            if (state.elements.isEmpty()) return@update state
            val nextUndo = (state.undoStack + listOf(state.elements)).takeLast(MAX_UNDO_STEPS)
            state.copy(
                elements = emptyList(),
                activeElement = null,
                undoStack = nextUndo,
                redoStack = emptyList(),
                recognitionUiState = RecognitionUiState.Idle
            )
        }
    }

    fun setExporting(exporting: Boolean) {
        _uiState.update { it.copy(isExporting = exporting) }
    }
}
