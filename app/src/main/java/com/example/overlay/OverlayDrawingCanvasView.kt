package com.example.overlay

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import android.graphics.Typeface
import android.os.Handler
import android.os.Looper
import android.util.TypedValue
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import com.example.model.EraserMode
import com.example.model.InputDrawMode
import com.example.model.LaserMode
import com.example.model.LinePattern
import com.example.model.OverlayPaperStyle
import com.example.model.PenStyle
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

enum class OverlayTool {
    HAND,
    PEN,
    HIGHLIGHTER,
    LINE,
    RECT,
    CIRCLE,
    ARROW,
    TEXT,
    ERASER,
    LASER,
    LASSO,
    STICKER,
    SPOTLIGHT,
}

class OverlayDrawingCanvasView(
    context: Context,
    private val onRequestTextAt: (Float, Float) -> Unit,
    private val onSelectionChanged: (Boolean) -> Unit = {},
    private val onPenStrokeCommitted: (Long) -> Unit = {},
    private val onRequestShortcutRing: (Float, Float) -> Unit = { _, _ -> },
) : View(context) {

    private sealed interface OverlayItem {
        val id: Long

        data class StrokeItem(
            override val id: Long,
            val points: List<Pair<Float, Float>>,
            val color: Int,
            val widthPx: Float,
            val alpha: Int,
            val penStyle: PenStyle = PenStyle.NORMAL,
            val linePattern: LinePattern = LinePattern.SOLID,
            val isHighlighter: Boolean = false,
            val isLaser: Boolean = false,
            val isRainbow: Boolean = false,
            val createdAtMs: Long = 0L,
            val pointPressures: List<Float> = emptyList(),
        ) : OverlayItem

        data class ShapeItem(
            override val id: Long,
            val tool: OverlayTool,
            val startX: Float,
            val startY: Float,
            val endX: Float,
            val endY: Float,
            val color: Int,
            val widthPx: Float,
            val linePattern: LinePattern = LinePattern.SOLID,
        ) : OverlayItem

        data class TextItem(
            override val id: Long,
            val text: String,
            val x: Float,
            val y: Float,
            val color: Int,
            val textSizePx: Float,
        ) : OverlayItem

        data class StickerItem(
            override val id: Long,
            val glyph: String,
            val x: Float,
            val y: Float,
            val sizePx: Float,
        ) : OverlayItem
    }

    private data class OverlaySlide(
        val items: MutableList<OverlayItem> = mutableListOf(),
        val undoStack: MutableList<List<OverlayItem>> = mutableListOf(),
        val redoStack: MutableList<List<OverlayItem>> = mutableListOf(),
        var paperStyle: OverlayPaperStyle = OverlayPaperStyle.TRANSPARENT,
        var paperColorArgb: Int = 0xFFFAF8F2.toInt(),
        var paperOpacity: Float = 0.92f,
    )

    private var nextId = 1L
    private val slides = mutableListOf(OverlaySlide())
    var currentSlideIndex = 0
        private set
    val slideCount: Int get() = slides.size

    private var items = slides[0].items
    private var undoStack = slides[0].undoStack
    private var redoStack = slides[0].redoStack
    private var undoLimit = 30

    private var activeTool = OverlayTool.PEN
    private var activePenStyle = PenStyle.NORMAL
    private var activeLinePattern = LinePattern.SOLID
    private var activeLaserMode = LaserMode.SINGLE_COLOR
    private var activeEraserMode = EraserMode.STROKE
    private var activePaperStyle = OverlayPaperStyle.TRANSPARENT
    private var paperColorArgb = 0xFFFAF8F2.toInt()
    private var paperOpacity = 0.92f
    private var activeSticker = "⭐"
    private var activeColor = 0xFF6D5BD0.toInt()
    private var strokeWidthPx = dpF(5f)
    private var penOpacity = 1f
    private var highlighterAlpha = 95
    private var angleSnap15 = true

    private var strokeSmoothingEnabled = true
    private var pressureSensitivityEnabled = true
    private var strokeStabilizerAmount = 0.45f
    private var pressureCurveIntensity = 1.0f

    private var inputDrawMode = InputDrawMode.FINGER_AND_PEN
    private var palmRejectionEnabled = true
    private var penButtonEraserEnabled = true
    private var shortcutRingEnabled = true
    private var isFullscreenMode = false

    // Ruler overlay state
    var rulerVisible = false
        private set
    private var rulerCenterX = 0f
    private var rulerCenterY = 0f
    private var rulerAngleDeg = 0f
    private var draggingRuler = false
    private var rotatingRulerEnd = false
    private var rulerLastX = 0f
    private var rulerLastY = 0f

    // Active stroke / shape / lasso state
    private var currentPoints = mutableListOf<Pair<Float, Float>>()
    private var currentPressures = mutableListOf<Float>()
    private var activeStrokeStartMs = 0L
    private var shapeStartX = 0f
    private var shapeStartY = 0f
    private var shapeEndX = 0f
    private var shapeEndY = 0f
    private var isDrawingShape = false

    private val lassoPolygon = mutableListOf<Pair<Float, Float>>()
    private val selectedIds = mutableSetOf<Long>()
    private var isDraggingSelection = false
    private var dragLastX = 0f
    private var dragLastY = 0f

    // Multi-finger gesture tracking (2-finger undo, 3-finger redo)
    private var maxPointersInGesture = 0
    private var multiFingerMoved = false
    private var gestureDownX = 0f
    private var gestureDownY = 0f

    // Hold-still straighten & stylus long-press shortcut ring runnables
    private val mainHandler = Handler(Looper.getMainLooper())
    private val straightenRunnable = Runnable { straightenCurrentStroke() }
    private var holdDownX = 0f
    private var holdDownY = 0f
    private var holdMovedBeyondSlop = false
    private var shortcutHoldTriggered = false
    private val shortcutRingRunnable = Runnable {
        if (!shortcutHoldTriggered && !holdMovedBeyondSlop && maxPointersInGesture <= 1 && shortcutRingEnabled) {
            shortcutHoldTriggered = true
            mainHandler.removeCallbacks(straightenRunnable)
            currentPoints.clear()
            isDrawingShape = false
            lassoPolygon.clear()
            invalidate()
            performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
            onRequestShortcutRing(holdDownX, holdDownY)
        }
    }

    // Spotlight focus veil state
    private var spotlightX = -1f
    private var spotlightY = -1f
    private var spotlightRadiusPx = dpF(110f)
    private var spotlightPinchStartDist = 0f
    private var spotlightPinchStartRadius = 0f
    private var isPassThrough = false

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
    }
    private val spotlightClearPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
    }

    fun setInputSettings(
        mode: InputDrawMode,
        palmRejection: Boolean,
        penBtnEraser: Boolean,
        shortcutRing: Boolean = true,
    ) {
        inputDrawMode = mode
        palmRejectionEnabled = palmRejection
        penButtonEraserEnabled = penBtnEraser
        shortcutRingEnabled = shortcutRing
    }

    fun setStrokeDynamics(
        stabilizerAmount: Float,
        pressureIntensity: Float,
        smoothingEnabled: Boolean,
        pressureEnabled: Boolean,
    ) {
        strokeStabilizerAmount = stabilizerAmount.coerceIn(0f, 1f)
        pressureCurveIntensity = pressureIntensity.coerceIn(0.4f, 1.8f)
        strokeSmoothingEnabled = smoothingEnabled
        pressureSensitivityEnabled = pressureEnabled
    }

    fun setFullscreenMode(fullscreen: Boolean) {
        isFullscreenMode = fullscreen
    }

    fun setPassThrough(passThrough: Boolean) {
        isPassThrough = passThrough
        invalidate()
    }

    fun setSpotlightRadiusDp(radiusDp: Float) {
        spotlightRadiusPx = dpF(radiusDp.coerceIn(52f, 240f))
        invalidate()
    }

    fun getSpotlightRadiusDp(): Float =
        spotlightRadiusPx / resources.displayMetrics.density.coerceAtLeast(1f)

    private fun saveCurrentSlideState() {
        val cur = slides[currentSlideIndex]
        cur.items.clear()
        cur.items.addAll(items)
        cur.paperStyle = activePaperStyle
        cur.paperColorArgb = paperColorArgb
        cur.paperOpacity = paperOpacity
    }

    private fun loadSlideState(index: Int) {
        val target = slides[index]
        currentSlideIndex = index
        items = target.items
        undoStack = target.undoStack
        redoStack = target.redoStack
        activePaperStyle = target.paperStyle
        paperColorArgb = target.paperColorArgb
        paperOpacity = target.paperOpacity
        currentPoints.clear()
        currentPressures.clear()
        lassoPolygon.clear()
        selectedIds.clear()
        isDrawingShape = false
        onSelectionChanged(false)
        invalidate()
    }

    fun addNewSlide(): Int {
        if (slides.size >= 30) return currentSlideIndex
        saveCurrentSlideState()
        val next = OverlaySlide(
            paperStyle = activePaperStyle,
            paperColorArgb = paperColorArgb,
            paperOpacity = paperOpacity
        )
        slides.add(currentSlideIndex + 1, next)
        loadSlideState(currentSlideIndex + 1)
        return currentSlideIndex
    }

    fun switchToSlide(index: Int): Int {
        val bounded = index.coerceIn(0, slides.lastIndex)
        if (bounded == currentSlideIndex) return currentSlideIndex
        saveCurrentSlideState()
        loadSlideState(bounded)
        return currentSlideIndex
    }

    fun deleteCurrentSlide(): Int {
        if (slides.size <= 1) {
            clearStrokes()
            return 0
        }
        slides.removeAt(currentSlideIndex)
        val nextIdx = currentSlideIndex.coerceAtMost(slides.lastIndex)
        loadSlideState(nextIdx)
        return currentSlideIndex
    }

    fun renderAllSlidesBitmaps(): List<android.graphics.Bitmap> {
        saveCurrentSlideState()
        val prevIdx = currentSlideIndex
        val result = mutableListOf<android.graphics.Bitmap>()
        for (i in slides.indices) {
            loadSlideState(i)
            result.add(renderPaperBitmap())
        }
        loadSlideState(prevIdx)
        return result
    }

    fun extractAllTextHints(): List<String> {
        saveCurrentSlideState()
        return slides.flatMap { slide ->
            slide.items.filterIsInstance<OverlayItem.TextItem>().map { it.text }
        }
    }

    fun getSelectedItemIds(): Set<Long> = selectedIds.toSet()

    fun getStrokesForRecognition(strokeIds: Set<Long>? = null): Pair<Set<Long>, List<List<Pair<Float, Float>>>> {
        val target = if (!strokeIds.isNullOrEmpty()) {
            items.filterIsInstance<OverlayItem.StrokeItem>()
                .filter { it.id in strokeIds && !it.isLaser && it.points.isNotEmpty() }
        } else {
            items.filterIsInstance<OverlayItem.StrokeItem>()
                .filter { !it.isLaser && it.points.isNotEmpty() }
                .takeLast(8)
        }
        return target.map { it.id }.toSet() to target.map { it.points }
    }

    fun getStrokesBounds(strokeIds: Set<Long>): Triple<Float, Float, Float>? {
        val pts = items.filterIsInstance<OverlayItem.StrokeItem>()
            .filter { it.id in strokeIds }
            .flatMap { it.points }
        if (pts.isEmpty()) return null
        val minX = pts.minOf { it.first }
        val minY = pts.minOf { it.second }
        val maxY = pts.maxOf { it.second }
        val sizePx = (maxY - minY).coerceIn(dpF(16f), dpF(42f))
        return Triple(minX, maxY, sizePx)
    }

    fun replaceStrokesWithText(
        strokeIds: Set<Long>,
        text: String,
        x: Float,
        y: Float,
        textSizePx: Float,
    ) {
        if (strokeIds.isEmpty() || text.isBlank()) return
        pushUndoSnapshot()
        val lastColor = items.filterIsInstance<OverlayItem.StrokeItem>()
            .lastOrNull { it.id in strokeIds }?.color ?: activeColor
        items.removeAll { it.id in strokeIds }
        items.add(
            OverlayItem.TextItem(
                id = nextId++,
                text = text,
                x = x,
                y = y,
                color = lastColor,
                textSizePx = textSizePx.coerceIn(dpF(16f), dpF(42f))
            )
        )
        selectedIds.clear()
        onSelectionChanged(false)
        invalidate()
    }

    fun setTool(tool: OverlayTool) {
        val prev = activeTool
        activeTool = tool
        if (tool == OverlayTool.SPOTLIGHT && spotlightX < 0f) {
            val w = (width.takeIf { it > 0 } ?: resources.displayMetrics.widthPixels).toFloat()
            val h = (height.takeIf { it > 0 } ?: resources.displayMetrics.heightPixels).toFloat()
            spotlightX = w / 2f
            spotlightY = h / 2f
        }
        if (tool != OverlayTool.LASSO && selectedIds.isNotEmpty()) {
            selectedIds.clear()
            onSelectionChanged(false)
            invalidate()
        } else if (prev == OverlayTool.SPOTLIGHT || tool == OverlayTool.SPOTLIGHT) {
            invalidate()
        }
    }

    fun setPenStyle(style: PenStyle) {
        activePenStyle = style
    }

    fun setLinePattern(pattern: LinePattern) {
        activeLinePattern = pattern
    }

    fun setLaserMode(mode: LaserMode) {
        activeLaserMode = mode
    }

    fun setEraserMode(mode: EraserMode) {
        activeEraserMode = mode
        if (mode == EraserMode.CLEAR_ALL) {
            clearStrokes()
            activeEraserMode = EraserMode.STROKE
        }
    }

    fun setPaperStyle(style: OverlayPaperStyle) {
        activePaperStyle = style
        invalidate()
    }

    fun setPaperColor(colorArgb: Int) {
        paperColorArgb = colorArgb
        invalidate()
    }

    fun setPaperOpacity(opacity: Float) {
        paperOpacity = opacity.coerceIn(0.45f, 1.0f)
        invalidate()
    }

    fun renderPaperBitmap(): android.graphics.Bitmap {
        val w = width.coerceAtLeast(resources.displayMetrics.widthPixels).coerceAtLeast(320)
        val h = height.coerceAtLeast(resources.displayMetrics.heightPixels).coerceAtLeast(320)
        val bitmap = android.graphics.Bitmap.createBitmap(w, h, android.graphics.Bitmap.Config.ARGB_8888)
        val c = Canvas(bitmap)
        val prevStyle = activePaperStyle
        val prevOpacity = paperOpacity
        if (activePaperStyle == OverlayPaperStyle.TRANSPARENT) {
            activePaperStyle = OverlayPaperStyle.BLANK
        }
        paperOpacity = 1f
        draw(c)
        activePaperStyle = prevStyle
        paperOpacity = prevOpacity
        return bitmap
    }

    fun setAngleSnap15(enabled: Boolean) {
        angleSnap15 = enabled
    }

    fun setInkOpacity(opacity: Float) {
        penOpacity = opacity.coerceIn(0.15f, 1.0f)
    }

    fun setHighlighterOpacity(opacity: Float) {
        highlighterAlpha = (opacity.coerceIn(0.15f, 0.85f) * 255).toInt()
    }

    fun setStickerGlyph(glyph: String) {
        activeSticker = glyph
    }

    fun setStrokeColor(color: Int) {
        activeColor = color
    }

    fun setStrokeWidthDp(widthDp: Float) {
        strokeWidthPx = dpF(widthDp)
    }

    fun toggleRuler(): Boolean {
        rulerVisible = !rulerVisible
        if (rulerVisible && rulerCenterX == 0f && rulerCenterY == 0f) {
            rulerCenterX = (width.takeIf { it > 0 } ?: resources.displayMetrics.widthPixels) / 2f
            rulerCenterY = (height.takeIf { it > 0 } ?: resources.displayMetrics.heightPixels) / 2f
        }
        invalidate()
        return rulerVisible
    }

    fun addTextAnnotation(text: String, x: Float, y: Float) {
        pushUndoSnapshot()
        items.add(OverlayItem.TextItem(nextId++, text, x, y, activeColor, dpF(20f)))
        invalidate()
    }

    fun duplicateSelection(): Boolean {
        if (selectedIds.isEmpty()) return false
        pushUndoSnapshot()
        val shift = dpF(22f)
        val clones = mutableListOf<OverlayItem>()
        val newIds = mutableSetOf<Long>()
        items.filter { it.id in selectedIds }.forEach { item ->
            val id = nextId++
            newIds.add(id)
            clones.add(translateItem(item, shift, shift, id))
        }
        items.addAll(clones)
        selectedIds.clear()
        selectedIds.addAll(newIds)
        onSelectionChanged(selectedIds.isNotEmpty())
        invalidate()
        return true
    }

    fun deleteSelection(): Boolean {
        if (selectedIds.isEmpty()) return false
        pushUndoSnapshot()
        items.removeAll { it.id in selectedIds }
        selectedIds.clear()
        onSelectionChanged(false)
        invalidate()
        return true
    }

    fun clearSelection() {
        if (selectedIds.isNotEmpty()) {
            selectedIds.clear()
            onSelectionChanged(false)
            invalidate()
        }
    }

    fun undoLastStroke(): Boolean {
        if (undoStack.isEmpty()) return false
        redoStack.add(items.toList())
        if (redoStack.size > undoLimit) redoStack.removeAt(0)
        items = undoStack.removeAt(undoStack.lastIndex).toMutableList()
        selectedIds.clear()
        onSelectionChanged(false)
        invalidate()
        return true
    }

    fun redoLastStroke(): Boolean {
        if (redoStack.isEmpty()) return false
        undoStack.add(items.toList())
        if (undoStack.size > undoLimit) undoStack.removeAt(0)
        items = redoStack.removeAt(redoStack.lastIndex).toMutableList()
        selectedIds.clear()
        onSelectionChanged(false)
        invalidate()
        return true
    }

    fun clearStrokes() {
        if (items.isNotEmpty()) {
            pushUndoSnapshot()
        }
        items.clear()
        currentPoints.clear()
        lassoPolygon.clear()
        selectedIds.clear()
        isDrawingShape = false
        onSelectionChanged(false)
        invalidate()
    }

    private fun pushUndoSnapshot() {
        val persistent = items.filterNot { it is OverlayItem.StrokeItem && it.isLaser }
        undoStack.add(persistent)
        while (undoStack.size > undoLimit) {
            undoStack.removeAt(0)
        }
        redoStack.clear()
    }

    private fun straightenCurrentStroke() {
        if (currentPoints.size < 4) return
        val first = currentPoints.first()
        val last = currentPoints.last()
        val snapped = if (angleSnap15) snap15Degrees(first.first, first.second, last.first, last.second) else last
        if (hypot(snapped.first - first.first, snapped.second - first.second) < dpF(16f)) return
        currentPoints = mutableListOf(first, snapped)
        invalidate()
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val action = event.actionMasked
        val pointerCount = event.pointerCount

        if (action == MotionEvent.ACTION_DOWN) {
            maxPointersInGesture = 1
            multiFingerMoved = false
            spotlightPinchStartDist = 0f
            gestureDownX = event.x
            gestureDownY = event.y
        } else if (action == MotionEvent.ACTION_POINTER_DOWN) {
            maxPointersInGesture = max(maxPointersInGesture, pointerCount)
            mainHandler.removeCallbacks(straightenRunnable)
            currentPoints.clear()
            isDrawingShape = false
            if (activeTool == OverlayTool.SPOTLIGHT && pointerCount >= 2) {
                spotlightPinchStartDist = hypot(
                    event.getX(1) - event.getX(0),
                    event.getY(1) - event.getY(0)
                ).coerceAtLeast(10f)
                spotlightPinchStartRadius = spotlightRadiusPx
                multiFingerMoved = true
            }
            invalidate()
            return true
        } else if (action == MotionEvent.ACTION_MOVE && maxPointersInGesture > 1) {
            if (activeTool == OverlayTool.SPOTLIGHT && pointerCount >= 2 && spotlightPinchStartDist > 0f) {
                val dist = hypot(event.getX(1) - event.getX(0), event.getY(1) - event.getY(0))
                spotlightRadiusPx = (spotlightPinchStartRadius * (dist / spotlightPinchStartDist))
                    .coerceIn(dpF(52f), dpF(240f))
                spotlightX = ((event.getX(0) + event.getX(1)) * 0.5f)
                    .coerceIn(0f, max(1f, width.toFloat()))
                spotlightY = ((event.getY(0) + event.getY(1)) * 0.5f)
                    .coerceIn(0f, max(1f, height.toFloat()))
                multiFingerMoved = true
                invalidate()
            } else if (hypot(event.x - gestureDownX, event.y - gestureDownY) > dpF(28f)) {
                multiFingerMoved = true
            }
            return true
        } else if (action == MotionEvent.ACTION_UP && maxPointersInGesture >= 2) {
            spotlightPinchStartDist = 0f
            if (!multiFingerMoved) {
                if (maxPointersInGesture == 2) {
                    undoLastStroke()
                } else if (maxPointersInGesture >= 3) {
                    redoLastStroke()
                }
            }
            maxPointersInGesture = 0
            return true
        }

        if (maxPointersInGesture > 1) return true

        val x = event.x
        val y = event.y
        val toolType = event.getToolType(0)
        val isStylus = toolType == MotionEvent.TOOL_TYPE_STYLUS || toolType == MotionEvent.TOOL_TYPE_ERASER
        val isEraserTip = (toolType == MotionEvent.TOOL_TYPE_ERASER) ||
            (penButtonEraserEnabled && isStylus && (event.buttonState and MotionEvent.BUTTON_STYLUS_PRIMARY) != 0)

        // Palm rejection & Pen-Only mode check
        if (!isStylus) {
            if (inputDrawMode == InputDrawMode.PEN_ONLY) return true
            if (palmRejectionEnabled && event.size > 0.35f) return true
        }

        // Ruler drag/rotation takes precedence when finger or stylus grabs the ruler bar
        if (rulerVisible && activeTool != OverlayTool.HAND) {
            if (action == MotionEvent.ACTION_DOWN && isPointOnRuler(x, y)) {
                draggingRuler = true
                rotatingRulerEnd = isPointNearRulerEnd(x, y)
                rulerLastX = x
                rulerLastY = y
                return true
            }
            if (draggingRuler) {
                when (action) {
                    MotionEvent.ACTION_MOVE -> {
                        if (rotatingRulerEnd) {
                            rulerAngleDeg = (atan2(y - rulerCenterY, x - rulerCenterX) * 180.0 / PI).toFloat()
                        } else {
                            rulerCenterX += (x - rulerLastX)
                            rulerCenterY += (y - rulerLastY)
                        }
                        rulerLastX = x
                        rulerLastY = y
                        invalidate()
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        draggingRuler = false
                        rotatingRulerEnd = false
                    }
                }
                return true
            }
        }

        if (isEraserTip) {
            mainHandler.removeCallbacks(shortcutRingRunnable)
            if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_MOVE) {
                performErase(x, y)
            }
            return true
        }

        if (activeTool == OverlayTool.HAND) return false

        if (action == MotionEvent.ACTION_DOWN) {
            shortcutHoldTriggered = false
            holdMovedBeyondSlop = false
            holdDownX = x
            holdDownY = y
            mainHandler.removeCallbacks(shortcutRingRunnable)
            if (shortcutRingEnabled && activeTool != OverlayTool.SPOTLIGHT &&
                (isStylus || isFullscreenMode || activeTool == OverlayTool.LASER)
            ) {
                mainHandler.postDelayed(shortcutRingRunnable, 460L)
            }
        } else if (action == MotionEvent.ACTION_MOVE) {
            if (shortcutHoldTriggered) return true
            if (hypot(x - holdDownX, y - holdDownY) > dpF(16f)) {
                holdMovedBeyondSlop = true
                mainHandler.removeCallbacks(shortcutRingRunnable)
            }
        } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
            mainHandler.removeCallbacks(shortcutRingRunnable)
            if (shortcutHoldTriggered) {
                shortcutHoldTriggered = false
                return true
            }
        }

        when (activeTool) {
            OverlayTool.HAND -> return false
            OverlayTool.SPOTLIGHT -> {
                if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_MOVE) {
                    spotlightX = x.coerceIn(0f, max(1f, width.toFloat()))
                    spotlightY = y.coerceIn(0f, max(1f, height.toFloat()))
                    invalidate()
                }
                return true
            }
            OverlayTool.TEXT -> {
                if (action == MotionEvent.ACTION_UP) onRequestTextAt(x, y)
                return true
            }
            OverlayTool.STICKER -> {
                if (action == MotionEvent.ACTION_UP) {
                    pushUndoSnapshot()
                    items.add(OverlayItem.StickerItem(nextId++, activeSticker, x, y, dpF(42f)))
                    invalidate()
                }
                return true
            }
            OverlayTool.ERASER -> {
                if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_MOVE) {
                    performErase(x, y)
                }
                return true
            }
            OverlayTool.LASSO -> {
                when (action) {
                    MotionEvent.ACTION_DOWN -> {
                        if (selectedIds.isNotEmpty() && isPointNearSelection(x, y)) {
                            pushUndoSnapshot()
                            isDraggingSelection = true
                            dragLastX = x
                            dragLastY = y
                        } else {
                            isDraggingSelection = false
                            selectedIds.clear()
                            onSelectionChanged(false)
                            lassoPolygon.clear()
                            lassoPolygon.add(x to y)
                        }
                        invalidate()
                    }
                    MotionEvent.ACTION_MOVE -> {
                        if (isDraggingSelection) {
                            val dx = x - dragLastX
                            val dy = y - dragLastY
                            items = items.map { item ->
                                if (item.id in selectedIds) translateItem(item, dx, dy, item.id) else item
                            }.toMutableList()
                            dragLastX = x
                            dragLastY = y
                        } else {
                            lassoPolygon.add(x to y)
                        }
                        invalidate()
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        if (!isDraggingSelection && lassoPolygon.size >= 3) {
                            selectedIds.clear()
                            items.forEach { item ->
                                val (cx, cy) = itemCenter(item)
                                if (pointInPolygon(cx, cy, lassoPolygon)) {
                                    selectedIds.add(item.id)
                                }
                            }
                            onSelectionChanged(selectedIds.isNotEmpty())
                        }
                        isDraggingSelection = false
                        lassoPolygon.clear()
                        invalidate()
                    }
                }
                return true
            }
            OverlayTool.LINE, OverlayTool.RECT, OverlayTool.CIRCLE, OverlayTool.ARROW -> {
                when (action) {
                    MotionEvent.ACTION_DOWN -> {
                        val startPt = maybeSnapPointToRuler(x, y)
                        shapeStartX = startPt.first
                        shapeStartY = startPt.second
                        shapeEndX = startPt.first
                        shapeEndY = startPt.second
                        isDrawingShape = true
                        invalidate()
                    }
                    MotionEvent.ACTION_MOVE -> {
                        val rawPt = maybeSnapPointToRuler(x, y)
                        val snapped = if (angleSnap15 && (activeTool == OverlayTool.LINE || activeTool == OverlayTool.ARROW)) {
                            snap15Degrees(shapeStartX, shapeStartY, rawPt.first, rawPt.second)
                        } else {
                            rawPt
                        }
                        shapeEndX = snapped.first
                        shapeEndY = snapped.second
                        invalidate()
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        if (isDrawingShape && hypot(shapeEndX - shapeStartX, shapeEndY - shapeStartY) > dpF(8f)) {
                            pushUndoSnapshot()
                            items.add(
                                OverlayItem.ShapeItem(
                                    id = nextId++,
                                    tool = activeTool,
                                    startX = shapeStartX,
                                    startY = shapeStartY,
                                    endX = shapeEndX,
                                    endY = shapeEndY,
                                    color = activeColor,
                                    widthPx = strokeWidthPx,
                                    linePattern = activeLinePattern
                                )
                            )
                        }
                        isDrawingShape = false
                        invalidate()
                    }
                }
                return true
            }
            OverlayTool.PEN, OverlayTool.HIGHLIGHTER, OverlayTool.LASER -> {
                val rawPressure = event.pressure.takeIf { it > 0f && it.isFinite() }?.coerceIn(0.15f, 1.35f) ?: 1f
                when (action) {
                    MotionEvent.ACTION_DOWN -> {
                        val pt = maybeSnapPointToRuler(x, y)
                        currentPoints = mutableListOf(pt)
                        currentPressures = mutableListOf(rawPressure)
                        activeStrokeStartMs = System.currentTimeMillis()
                        mainHandler.removeCallbacks(straightenRunnable)
                        if (activeTool == OverlayTool.PEN) {
                            mainHandler.postDelayed(straightenRunnable, 520L)
                        }
                        invalidate()
                    }
                    MotionEvent.ACTION_MOVE -> {
                        for (h in 0 until event.historySize) {
                            val hp = event.getHistoricalPressure(0, h).takeIf { it > 0f && it.isFinite() }?.coerceIn(0.15f, 1.35f) ?: rawPressure
                            appendStabilizedPoint(maybeSnapPointToRuler(event.getHistoricalX(h), event.getHistoricalY(h)), hp)
                        }
                        appendStabilizedPoint(maybeSnapPointToRuler(x, y), rawPressure)
                        mainHandler.removeCallbacks(straightenRunnable)
                        if (activeTool == OverlayTool.PEN) {
                            mainHandler.postDelayed(straightenRunnable, 520L)
                        }
                        invalidate()
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        mainHandler.removeCallbacks(straightenRunnable)
                        appendStabilizedPoint(maybeSnapPointToRuler(x, y), rawPressure)
                        if (currentPoints.isNotEmpty()) {
                            val isHighlighter = activeTool == OverlayTool.HIGHLIGHTER
                            val isLaser = activeTool == OverlayTool.LASER
                            if (!isLaser) pushUndoSnapshot()
                            val committedId = nextId++
                            val finalPts = if (!isLaser && strokeSmoothingEnabled && strokeStabilizerAmount >= 0.25f && currentPoints.size >= 4) {
                                smoothOverlayPoints(currentPoints, if (strokeStabilizerAmount >= 0.72f) 2 else 1)
                            } else {
                                currentPoints.toList()
                            }
                            val finalPressures = if (finalPts.size == currentPressures.size) {
                                currentPressures.toList()
                            } else {
                                interpolatePressures(currentPressures, finalPts.size)
                            }
                            items.add(
                                OverlayItem.StrokeItem(
                                    id = committedId,
                                    points = finalPts,
                                    color = activeColor,
                                    widthPx = when {
                                        isHighlighter -> strokeWidthPx * 2.4f
                                        isLaser -> strokeWidthPx * 1.4f
                                        else -> strokeWidthPx
                                    },
                                    alpha = if (isHighlighter) highlighterAlpha else (penOpacity * 255f).roundToInt(),
                                    penStyle = if (isHighlighter || isLaser) PenStyle.NORMAL else activePenStyle,
                                    linePattern = if (isHighlighter || isLaser) LinePattern.SOLID else activeLinePattern,
                                    isHighlighter = isHighlighter,
                                    isLaser = isLaser,
                                    isRainbow = isLaser && activeLaserMode == LaserMode.RAINBOW,
                                    createdAtMs = System.currentTimeMillis(),
                                    pointPressures = finalPressures
                                )
                            )
                            if (activeTool == OverlayTool.PEN && !isLaser) {
                                onPenStrokeCommitted(committedId)
                            }
                        }
                        currentPoints.clear()
                        currentPressures.clear()
                        invalidate()
                    }
                }
                return true
            }
        }
    }

    private fun performErase(x: Float, y: Float) {
        val threshold = max(dpF(20f), strokeWidthPx * 2.4f)
        var changed = false
        if (activeEraserMode == EraserMode.PIXEL) {
            val next = mutableListOf<OverlayItem>()
            for (item in items) {
                when (item) {
                    is OverlayItem.StrokeItem -> {
                        if (item.points.none { hypot(it.first - x, it.second - y) <= threshold }) {
                            next.add(item)
                        } else {
                            if (!changed) pushUndoSnapshot()
                            changed = true
                            val chunk = mutableListOf<Pair<Float, Float>>()
                            for (pt in item.points) {
                                if (hypot(pt.first - x, pt.second - y) <= threshold) {
                                    if (chunk.size >= 2) {
                                        next.add(item.copy(id = nextId++, points = chunk.toList()))
                                    }
                                    chunk.clear()
                                } else {
                                    chunk.add(pt)
                                }
                            }
                            if (chunk.size >= 2) {
                                next.add(item.copy(id = nextId++, points = chunk.toList()))
                            }
                        }
                    }
                    else -> {
                        if (hitsItem(item, x, y, threshold)) {
                            if (!changed) pushUndoSnapshot()
                            changed = true
                        } else {
                            next.add(item)
                        }
                    }
                }
            }
            if (changed) items = next
        } else {
            val hit = items.any { hitsItem(it, x, y, threshold) }
            if (hit) {
                pushUndoSnapshot()
                items.removeAll { hitsItem(it, x, y, threshold) }
                changed = true
            }
        }
        if (changed) invalidate()
    }

    private fun hitsItem(item: OverlayItem, x: Float, y: Float, threshold: Float): Boolean = when (item) {
        is OverlayItem.StrokeItem -> item.points.any { hypot(it.first - x, it.second - y) <= threshold }
        is OverlayItem.ShapeItem -> {
            val minX = min(item.startX, item.endX) - threshold
            val maxX = max(item.startX, item.endX) + threshold
            val minY = min(item.startY, item.endY) - threshold
            val maxY = max(item.startY, item.endY) + threshold
            x in minX..maxX && y in minY..maxY
        }
        is OverlayItem.TextItem -> hypot(item.x - x, item.y - y) <= threshold * 2.2f
        is OverlayItem.StickerItem -> hypot(item.x - x, item.y - y) <= max(threshold, item.sizePx * 0.7f)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        drawPaperBackground(canvas)

        val now = System.currentTimeMillis()
        var hasLiveLaser = false
        val expiredLaserIds = mutableListOf<Long>()

        for (item in items) {
            val isSelected = item.id in selectedIds
            when (item) {
                is OverlayItem.StrokeItem -> {
                    if (item.isLaser) {
                        val age = now - item.createdAtMs
                        if (age > 1600L) {
                            expiredLaserIds.add(item.id)
                            continue
                        }
                        hasLiveLaser = true
                        val fade = (1f - (age / 1600f)).coerceIn(0f, 1f)
                        drawLaserStroke(canvas, item.points, item.color, item.widthPx, fade, item.isRainbow)
                    } else {
                        drawInkStroke(
                            canvas = canvas,
                            points = item.points,
                            color = item.color,
                            widthPx = item.widthPx,
                            alpha = item.alpha,
                            penStyle = item.penStyle,
                            linePattern = item.linePattern,
                            pressures = item.pointPressures
                        )
                    }
                }
                is OverlayItem.ShapeItem -> {
                    drawShape(
                        canvas, item.tool,
                        item.startX, item.startY, item.endX, item.endY,
                        item.color, item.widthPx, item.linePattern
                    )
                }
                is OverlayItem.TextItem -> {
                    textPaint.color = item.color
                    textPaint.textSize = item.textSizePx
                    val textW = textPaint.measureText(item.text)
                    fillPaint.color = 0xE6FFFFFF.toInt()
                    val rect = RectF(
                        item.x - dpF(8f),
                        item.y - item.textSizePx - dpF(4f),
                        item.x + textW + dpF(8f),
                        item.y + dpF(6f)
                    )
                    canvas.drawRoundRect(rect, dpF(10f), dpF(10f), fillPaint)
                    canvas.drawText(item.text, item.x, item.y, textPaint)
                }
                is OverlayItem.StickerItem -> {
                    textPaint.textSize = item.sizePx
                    textPaint.color = Color.BLACK
                    val half = item.sizePx * 0.45f
                    canvas.drawText(item.glyph, item.x - half, item.y + half * 0.6f, textPaint)
                }
            }
            if (isSelected) {
                val (cx, cy) = itemCenter(item)
                paint.pathEffect = null
                paint.color = 0xFF6D5BD0.toInt()
                paint.alpha = 200
                paint.strokeWidth = dpF(2.5f)
                canvas.drawCircle(cx, cy, dpF(18f), paint)
            }
        }

        if (expiredLaserIds.isNotEmpty()) {
            items.removeAll { it.id in expiredLaserIds }
        }

        if (currentPoints.isNotEmpty()) {
            if (activeTool == OverlayTool.LASER) {
                drawLaserStroke(
                    canvas = canvas,
                    points = currentPoints,
                    color = activeColor,
                    widthPx = strokeWidthPx * 1.4f,
                    fade = 1f,
                    isRainbow = activeLaserMode == LaserMode.RAINBOW
                )
            } else {
                val isHi = activeTool == OverlayTool.HIGHLIGHTER
                drawInkStroke(
                    canvas = canvas,
                    points = currentPoints,
                    color = activeColor,
                    widthPx = if (isHi) strokeWidthPx * 2.4f else strokeWidthPx,
                    alpha = if (isHi) highlighterAlpha else (penOpacity * 255f).roundToInt(),
                    penStyle = if (isHi) PenStyle.NORMAL else activePenStyle,
                    linePattern = if (isHi) LinePattern.SOLID else activeLinePattern,
                    pressures = currentPressures
                )
            }
        }

        if (isDrawingShape) {
            drawShape(
                canvas, activeTool,
                shapeStartX, shapeStartY, shapeEndX, shapeEndY,
                activeColor, strokeWidthPx, activeLinePattern
            )
        }

        if (lassoPolygon.size >= 2) {
            paint.color = 0xFF6D5BD0.toInt()
            paint.alpha = 220
            paint.strokeWidth = dpF(2.5f)
            paint.pathEffect = DashPathEffect(floatArrayOf(dpF(8f), dpF(6f)), 0f)
            val p = buildSmoothPath(lassoPolygon)
            canvas.drawPath(p, paint)
            paint.pathEffect = null
        }

        if (rulerVisible) {
            drawRuler(canvas)
        }

        if (!isPassThrough && activeTool == OverlayTool.SPOTLIGHT) {
            drawSpotlightVeil(canvas)
        }

        if (hasLiveLaser) {
            postInvalidateDelayed(32L)
        }
    }

    private fun drawSpotlightVeil(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return
        if (spotlightX < 0f || spotlightY < 0f) {
            spotlightX = w / 2f
            spotlightY = h / 2f
        }
        val saveCount = canvas.saveLayer(0f, 0f, w, h, null)
        fillPaint.color = 0xB8090D16.toInt()
        canvas.drawRect(0f, 0f, w, h, fillPaint)
        canvas.drawCircle(spotlightX, spotlightY, spotlightRadiusPx, spotlightClearPaint)
        canvas.restoreToCount(saveCount)

        // Outer soft halo + inner focus ring
        paint.pathEffect = null
        paint.color = 0x666D5BD0
        paint.strokeWidth = dpF(6f)
        canvas.drawCircle(spotlightX, spotlightY, spotlightRadiusPx + dpF(3f), paint)

        paint.color = 0xF2FFFFFF.toInt()
        paint.strokeWidth = dpF(2.2f)
        canvas.drawCircle(spotlightX, spotlightY, spotlightRadiusPx, paint)

        val hint = "SPOTLIGHT • Drag or Pinch"
        textPaint.textSize = dpF(11f)
        val tw = textPaint.measureText(hint)
        val pillW = tw + dpF(16f)
        val pillH = dpF(22f)
        val labelY = if (spotlightY - spotlightRadiusPx - pillH - dpF(10f) > dpF(20f)) {
            spotlightY - spotlightRadiusPx - pillH - dpF(8f)
        } else {
            (spotlightY + spotlightRadiusPx + dpF(8f)).coerceAtMost(h - pillH - dpF(8f))
        }
        val pillLeft = (spotlightX - pillW / 2f).coerceIn(dpF(8f), max(dpF(8f), w - pillW - dpF(8f)))
        fillPaint.color = 0xD8161A22.toInt()
        canvas.drawRoundRect(
            RectF(pillLeft, labelY, pillLeft + pillW, labelY + pillH),
            dpF(11f),
            dpF(11f),
            fillPaint
        )
        textPaint.color = Color.WHITE
        canvas.drawText(hint, pillLeft + dpF(8f), labelY + dpF(15f), textPaint)
    }

    private fun drawPaperBackground(canvas: Canvas) {
        if (activePaperStyle == OverlayPaperStyle.TRANSPARENT) return
        val baseRgb = if (activePaperStyle == OverlayPaperStyle.BLUEPRINT && paperColorArgb == 0xFFFAF8F2.toInt()) {
            0xFF0E2942.toInt()
        } else {
            paperColorArgb
        }
        val alphaByte = (paperOpacity.coerceIn(0.45f, 1.0f) * 255f).roundToInt()
        val bgColor = Color.argb(alphaByte, Color.red(baseRgb), Color.green(baseRgb), Color.blue(baseRgb))
        canvas.drawColor(bgColor)

        val luma = (0.299f * Color.red(baseRgb) + 0.587f * Color.green(baseRgb) + 0.114f * Color.blue(baseRgb)) / 255f
        val isDarkPaper = luma < 0.45f
        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            strokeWidth = dpF(1f)
            color = when {
                activePaperStyle == OverlayPaperStyle.BLUEPRINT -> 0x447DD3FC
                isDarkPaper -> 0x3CE2E8F0
                else -> 0x330B6E7A
            }
        }
        val w = (width.takeIf { it > 0 } ?: canvas.width).toFloat()
        val h = (height.takeIf { it > 0 } ?: canvas.height).toFloat()
        val step = dpF(28f)
        when (activePaperStyle) {
            OverlayPaperStyle.LINED -> {
                var y = dpF(72f)
                while (y < h) {
                    canvas.drawLine(0f, y, w, y, linePaint)
                    y += step
                }
            }
            OverlayPaperStyle.GRID, OverlayPaperStyle.BLUEPRINT -> {
                var x = 0f
                while (x < w) { canvas.drawLine(x, 0f, x, h, linePaint); x += step }
                var y = 0f
                while (y < h) { canvas.drawLine(0f, y, w, y, linePaint); y += step }
            }
            OverlayPaperStyle.DOT_MATRIX -> {
                fillPaint.color = if (isDarkPaper) 0x55E2E8F0 else 0x550B6E7A
                var x = step
                while (x < w) {
                    var y = step
                    while (y < h) {
                        canvas.drawCircle(x, y, dpF(1.8f), fillPaint)
                        y += step
                    }
                    x += step
                }
            }
            OverlayPaperStyle.ISOMETRIC -> {
                val dx = step
                val dy = step * 0.58f
                var offset = -h
                while (offset < w + h) {
                    canvas.drawLine(offset, 0f, offset + h * 1.7f, h, linePaint)
                    canvas.drawLine(offset, 0f, offset - h * 1.7f, h, linePaint)
                    offset += dx * 1.5f
                }
                var y = dy
                while (y < h) { canvas.drawLine(0f, y, w, y, linePaint); y += dy }
            }
            OverlayPaperStyle.CORNELL -> {
                val marginX = w * 0.28f
                val summaryY = h * 0.82f
                val accent = Paint(linePaint).apply { color = 0x55E11D48; strokeWidth = dpF(1.6f) }
                canvas.drawLine(marginX, 0f, marginX, summaryY, accent)
                canvas.drawLine(0f, summaryY, w, summaryY, accent)
                var y = dpF(72f)
                while (y < summaryY) { canvas.drawLine(marginX, y, w, y, linePaint); y += step }
            }
            OverlayPaperStyle.MUSIC_STAFF -> {
                val staffGap = dpF(9f)
                var topY = dpF(90f)
                while (topY + staffGap * 4 < h) {
                    for (line in 0 until 5) {
                        val y = topY + line * staffGap
                        canvas.drawLine(dpF(24f), y, w - dpF(24f), y, linePaint)
                    }
                    topY += staffGap * 11f
                }
            }
            else -> Unit
        }
    }

    private fun drawInkStroke(
        canvas: Canvas,
        points: List<Pair<Float, Float>>,
        color: Int,
        widthPx: Float,
        alpha: Int,
        penStyle: PenStyle,
        linePattern: LinePattern,
        pressures: List<Float> = emptyList(),
    ) {
        if (points.isEmpty()) return
        paint.color = color
        paint.pathEffect = when (linePattern) {
            LinePattern.SOLID -> null
            LinePattern.DASHED -> DashPathEffect(floatArrayOf(max(dpF(8f), widthPx * 2.8f), max(dpF(5f), widthPx * 1.8f)), 0f)
            LinePattern.DOTTED -> DashPathEffect(floatArrayOf(dpF(1f), max(dpF(6f), widthPx * 2.1f)), 0f)
        }
        val hasVariablePressure = pressureSensitivityEnabled &&
            pressures.size == points.size &&
            pressures.size >= 2 &&
            ((pressures.maxOrNull() ?: 1f) - (pressures.minOrNull() ?: 1f)) > 0.05f

        when (penStyle) {
            PenStyle.CALLIGRAPHY -> {
                paint.alpha = alpha
                paint.strokeWidth = max(dpF(1.5f), widthPx * 0.36f)
                val off = widthPx * 0.38f
                for (i in 0 until points.lastIndex) {
                    val a = points[i]
                    val b = points[i + 1]
                    for (layer in -1..1) {
                        canvas.drawLine(
                            a.first + layer * off * 0.65f,
                            a.second - layer * off * 0.65f,
                            b.first + layer * off * 0.65f,
                            b.second - layer * off * 0.65f,
                            paint
                        )
                    }
                }
            }
            PenStyle.FOUNTAIN -> {
                paint.alpha = alpha
                for (i in 0 until points.lastIndex) {
                    val a = points[i]
                    val b = points[i + 1]
                    val dist = hypot(b.first - a.first, b.second - a.second)
                    val velocityFactor = (1.35f - (dist / dpF(45f))).coerceIn(0.45f, 1.35f)
                    val pMul = if (hasVariablePressure) {
                        pressureWidthFactor(pressures[i])
                    } else 1f
                    paint.strokeWidth = widthPx * velocityFactor * pMul
                    canvas.drawLine(a.first, a.second, b.first, b.second, paint)
                }
            }
            PenStyle.PENCIL -> {
                paint.alpha = (alpha * 0.72f).toInt()
                paint.strokeWidth = max(dpF(1.2f), widthPx * 0.85f)
                canvas.drawPath(buildSmoothPath(points), paint)
                paint.alpha = (alpha * 0.35f).toInt()
                paint.strokeWidth = max(dpF(1f), widthPx * 0.55f)
                canvas.drawPath(buildSmoothPath(points.map { (it.first + dpF(1f)) to (it.second + dpF(1f)) }), paint)
            }
            PenStyle.BRUSH -> {
                paint.alpha = (alpha * 0.90f).toInt()
                for (i in 0 until points.lastIndex) {
                    val a = points[i]
                    val b = points[i + 1]
                    val dist = hypot(b.first - a.first, b.second - a.second)
                    val taper = if (i < 3 || i > points.lastIndex - 4) 0.72f else 1.38f
                    val pMul = if (hasVariablePressure) pressureWidthFactor(pressures[i]) else 1f
                    paint.strokeWidth = max(dpF(1.5f), widthPx * taper * (1.12f - (dist / dpF(60f)) * 0.25f) * pMul)
                    canvas.drawLine(a.first, a.second, b.first, b.second, paint)
                }
            }
            PenStyle.NORMAL -> {
                paint.alpha = alpha
                if (hasVariablePressure && linePattern == LinePattern.SOLID) {
                    for (i in 0 until points.lastIndex) {
                        val a = points[i]
                        val b = points[i + 1]
                        val p = (pressures[i] + pressures[i + 1]) * 0.5f
                        paint.strokeWidth = (widthPx * pressureWidthFactor(p)).coerceAtLeast(dpF(1f))
                        canvas.drawLine(a.first, a.second, b.first, b.second, paint)
                    }
                } else {
                    paint.strokeWidth = widthPx
                    canvas.drawPath(buildSmoothPath(points), paint)
                }
            }
        }
        paint.pathEffect = null
    }

    private fun pressureWidthFactor(rawPressure: Float): Float {
        val delta = (rawPressure - 0.5f) * pressureCurveIntensity
        return (1f + delta).coerceIn(0.45f, 1.75f)
    }

    private fun appendStabilizedPoint(pt: Pair<Float, Float>, pressure: Float) {
        val prev = currentPoints.lastOrNull()
        val resolved = if (prev != null && strokeSmoothingEnabled && strokeStabilizerAmount > 0.02f && activeTool != OverlayTool.LASER) {
            val weight = (1f - strokeStabilizerAmount * 0.68f).coerceIn(0.24f, 1f)
            (prev.first + (pt.first - prev.first) * weight) to (prev.second + (pt.second - prev.second) * weight)
        } else {
            pt
        }
        currentPoints.add(resolved)
        currentPressures.add(pressure)
    }

    private fun smoothOverlayPoints(points: List<Pair<Float, Float>>, iterations: Int): List<Pair<Float, Float>> {
        var cur = points
        repeat(iterations.coerceIn(1, 2)) {
            if (cur.size < 3) return cur
            val next = ArrayList<Pair<Float, Float>>(cur.size * 2)
            next.add(cur.first())
            for (i in 0 until cur.lastIndex) {
                val p0 = cur[i]
                val p1 = cur[i + 1]
                next.add((0.75f * p0.first + 0.25f * p1.first) to (0.75f * p0.second + 0.25f * p1.second))
                next.add((0.25f * p0.first + 0.75f * p1.first) to (0.25f * p0.second + 0.75f * p1.second))
            }
            next.add(cur.last())
            cur = next
        }
        return cur
    }

    private fun interpolatePressures(src: List<Float>, targetCount: Int): List<Float> {
        if (src.isEmpty() || targetCount <= 0) return emptyList()
        if (src.size == 1) return List(targetCount) { src[0] }
        return List(targetCount) { idx ->
            val ratio = (idx.toFloat() / (targetCount - 1).coerceAtLeast(1)) * (src.lastIndex)
            val lo = ratio.toInt().coerceIn(0, src.lastIndex)
            val hi = (lo + 1).coerceIn(0, src.lastIndex)
            val t = ratio - lo
            src[lo] + (src[hi] - src[lo]) * t
        }
    }

    private fun drawLaserStroke(
        canvas: Canvas,
        points: List<Pair<Float, Float>>,
        color: Int,
        widthPx: Float,
        fade: Float,
        isRainbow: Boolean,
    ) {
        if (points.size < 2) return
        paint.pathEffect = null
        for (i in 0 until points.lastIndex) {
            val a = points[i]
            val b = points[i + 1]
            val segColor = if (isRainbow) {
                val hue = ((i * 18) % 360).toFloat()
                Color.HSVToColor(floatArrayOf(hue, 0.9f, 1f))
            } else {
                color
            }
            paint.color = segColor
            paint.alpha = (fade * 80f).toInt()
            paint.strokeWidth = widthPx * 2.3f
            canvas.drawLine(a.first, a.second, b.first, b.second, paint)

            paint.color = Color.WHITE
            paint.alpha = (fade * 255f).toInt()
            paint.strokeWidth = max(dpF(2f), widthPx * 0.65f)
            canvas.drawLine(a.first, a.second, b.first, b.second, paint)
        }
    }

    private fun drawShape(
        canvas: Canvas,
        tool: OverlayTool,
        sx: Float,
        sy: Float,
        ex: Float,
        ey: Float,
        color: Int,
        widthPx: Float,
        pattern: LinePattern,
    ) {
        paint.color = color
        paint.alpha = 255
        paint.strokeWidth = widthPx
        paint.pathEffect = when (pattern) {
            LinePattern.SOLID -> null
            LinePattern.DASHED -> DashPathEffect(floatArrayOf(max(dpF(8f), widthPx * 2.8f), max(dpF(5f), widthPx * 1.8f)), 0f)
            LinePattern.DOTTED -> DashPathEffect(floatArrayOf(dpF(1f), max(dpF(6f), widthPx * 2.1f)), 0f)
        }
        when (tool) {
            OverlayTool.LINE -> canvas.drawLine(sx, sy, ex, ey, paint)
            OverlayTool.RECT -> canvas.drawRoundRect(
                RectF(min(sx, ex), min(sy, ey), max(sx, ex), max(sy, ey)),
                dpF(8f), dpF(8f), paint
            )
            OverlayTool.CIRCLE -> canvas.drawOval(
                RectF(min(sx, ex), min(sy, ey), max(sx, ex), max(sy, ey)),
                paint
            )
            OverlayTool.ARROW -> {
                canvas.drawLine(sx, sy, ex, ey, paint)
                val dx = ex - sx
                val dy = ey - sy
                val len = hypot(dx, dy)
                if (len.isFinite() && len > 8f) {
                    val angle = atan2(dy, dx)
                    val headLen = (widthPx * 3.2f).coerceAtLeast(dpF(14f)).coerceAtMost(len * 0.4f)
                    val spread = (28.0 * PI / 180.0).toFloat()
                    paint.pathEffect = null
                    canvas.drawLine(ex, ey, ex - headLen * cos(angle - spread), ey - headLen * sin(angle - spread), paint)
                    canvas.drawLine(ex, ey, ex - headLen * cos(angle + spread), ey - headLen * sin(angle + spread), paint)
                }
            }
            else -> Unit
        }
        paint.pathEffect = null
    }

    private fun drawRuler(canvas: Canvas) {
        val len = dpF(300f)
        val thick = dpF(42f)
        canvas.save()
        canvas.translate(rulerCenterX, rulerCenterY)
        canvas.rotate(rulerAngleDeg)
        fillPaint.color = 0xEEFFFFFF.toInt()
        val rect = RectF(-len / 2f, -thick / 2f, len / 2f, thick / 2f)
        canvas.drawRoundRect(rect, dpF(8f), dpF(8f), fillPaint)
        paint.pathEffect = null
        paint.color = 0xFF1C4ED8.toInt()
        paint.alpha = 230
        paint.strokeWidth = dpF(1.8f)
        canvas.drawRoundRect(rect, dpF(8f), dpF(8f), paint)
        // Tick marks
        var x = -len / 2f + dpF(12f)
        var step = 0
        while (x < len / 2f - dpF(8f)) {
            val tickH = if (step % 4 == 0) dpF(14f) else dpF(8f)
            canvas.drawLine(x, -thick / 2f, x, -thick / 2f + tickH, paint)
            x += dpF(8f)
            step++
        }
        textPaint.color = 0xFF1C4ED8.toInt()
        textPaint.textSize = dpF(11f)
        canvas.drawText("${rulerAngleDeg.roundToInt()}° ↻", len / 2f - dpF(42f), dpF(5f), textPaint)
        canvas.restore()
    }

    private fun buildSmoothPath(points: List<Pair<Float, Float>>): Path {
        val path = Path()
        if (points.isEmpty()) return path
        path.moveTo(points[0].first, points[0].second)
        if (points.size == 1) {
            path.lineTo(points[0].first + 0.5f, points[0].second + 0.5f)
            return path
        }
        for (i in 1 until points.size) {
            val prev = points[i - 1]
            val cur = points[i]
            val midX = (prev.first + cur.first) / 2f
            val midY = (prev.second + cur.second) / 2f
            path.quadTo(prev.first, prev.second, midX, midY)
        }
        path.lineTo(points.last().first, points.last().second)
        return path
    }

    private fun snap15Degrees(sx: Float, sy: Float, ex: Float, ey: Float): Pair<Float, Float> {
        val dx = ex - sx
        val dy = ey - sy
        val dist = hypot(dx, dy)
        if (dist < 4f) return ex to ey
        val rawDeg = atan2(dy, dx) * 180.0 / PI
        val snappedRad = ((rawDeg / 15.0).roundToInt() * 15.0) * PI / 180.0
        return (sx + (dist * cos(snappedRad)).toFloat()) to (sy + (dist * sin(snappedRad)).toFloat())
    }

    private fun maybeSnapPointToRuler(x: Float, y: Float): Pair<Float, Float> {
        if (!rulerVisible) return x to y
        val rad = (rulerAngleDeg * PI / 180.0).toFloat()
        val ux = cos(rad)
        val uy = sin(rad)
        val nx = -uy
        val ny = ux
        val dx = x - rulerCenterX
        val dy = y - rulerCenterY
        val along = dx * ux + dy * uy
        val perp = dx * nx + dy * ny
        val halfThick = dpF(21f)
        val halfLen = dpF(150f)
        if (abs(along) <= halfLen + dpF(16f) && abs(abs(perp) - halfThick) <= dpF(16f)) {
            val sign = if (perp >= 0f) 1f else -1f
            val targetPerp = sign * (halfThick + dpF(2f))
            return (rulerCenterX + ux * along + nx * targetPerp) to (rulerCenterY + uy * along + ny * targetPerp)
        }
        return x to y
    }

    private fun isPointOnRuler(x: Float, y: Float): Boolean {
        val rad = (-rulerAngleDeg * PI / 180.0).toFloat()
        val dx = x - rulerCenterX
        val dy = y - rulerCenterY
        val lx = dx * cos(rad) - dy * sin(rad)
        val ly = dx * sin(rad) + dy * cos(rad)
        return abs(lx) <= dpF(155f) && abs(ly) <= dpF(24f)
    }

    private fun isPointNearRulerEnd(x: Float, y: Float): Boolean {
        val rad = (-rulerAngleDeg * PI / 180.0).toFloat()
        val dx = x - rulerCenterX
        val dy = y - rulerCenterY
        val lx = dx * cos(rad) - dy * sin(rad)
        return abs(lx) >= dpF(100f)
    }

    private fun isPointNearSelection(x: Float, y: Float): Boolean {
        val threshold = dpF(44f)
        return items.any { it.id in selectedIds && hitsItem(it, x, y, threshold) }
    }

    private fun itemCenter(item: OverlayItem): Pair<Float, Float> = when (item) {
        is OverlayItem.StrokeItem -> {
            if (item.points.isEmpty()) 0f to 0f
            else (item.points.sumOf { it.first.toDouble() } / item.points.size).toFloat() to
                (item.points.sumOf { it.second.toDouble() } / item.points.size).toFloat()
        }
        is OverlayItem.ShapeItem -> ((item.startX + item.endX) / 2f) to ((item.startY + item.endY) / 2f)
        is OverlayItem.TextItem -> item.x to item.y
        is OverlayItem.StickerItem -> item.x to item.y
    }

    private fun translateItem(item: OverlayItem, dx: Float, dy: Float, newId: Long): OverlayItem = when (item) {
        is OverlayItem.StrokeItem -> item.copy(id = newId, points = item.points.map { (it.first + dx) to (it.second + dy) })
        is OverlayItem.ShapeItem -> item.copy(id = newId, startX = item.startX + dx, startY = item.startY + dy, endX = item.endX + dx, endY = item.endY + dy)
        is OverlayItem.TextItem -> item.copy(id = newId, x = item.x + dx, y = item.y + dy)
        is OverlayItem.StickerItem -> item.copy(id = newId, x = item.x + dx, y = item.y + dy)
    }

    private fun pointInPolygon(x: Float, y: Float, poly: List<Pair<Float, Float>>): Boolean {
        var inside = false
        var j = poly.lastIndex
        for (i in poly.indices) {
            val xi = poly[i].first
            val yi = poly[i].second
            val xj = poly[j].first
            val yj = poly[j].second
            val intersect = ((yi > y) != (yj > y)) && (x < (xj - xi) * (y - yi) / ((yj - yi).takeIf { abs(it) > 0.0001f } ?: 0.0001f) + xi)
            if (intersect) inside = !inside
            j = i
        }
        return inside
    }

    private fun dpF(value: Float): Float {
        return TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value,
            resources.displayMetrics
        )
    }
}
