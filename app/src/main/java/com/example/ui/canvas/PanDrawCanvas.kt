@file:OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)

package com.example.ui.canvas

import android.graphics.Paint
import android.graphics.Picture
import android.graphics.RectF
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateRotation
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.isTertiaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.example.model.CanvasLayer
import com.example.model.CanvasStyle
import com.example.model.DrawingElement
import com.example.model.DrawingTool
import com.example.model.InputDrawMode
import com.example.model.LassoSelection
import com.example.model.LinePattern
import com.example.model.OverlayPhoto
import com.example.model.PaperSize
import com.example.model.PenStyle
import com.example.model.RulerState
import com.example.model.ShapeType
import com.example.ui.theme.CanvasBlueprintBg
import com.example.ui.theme.CanvasBlueprintMajor
import com.example.ui.theme.CanvasBlueprintMinor
import com.example.ui.theme.CanvasCornellLine
import com.example.ui.theme.CanvasDarkBg
import com.example.ui.theme.CanvasDarkMajor
import com.example.ui.theme.CanvasDarkMinor
import com.example.ui.theme.CanvasGridDotLight
import com.example.ui.theme.CanvasGridLineLight
import com.example.ui.theme.CanvasGridMajorLight
import com.example.ui.theme.CanvasIsoLine
import com.example.ui.theme.CanvasMusicLine
import com.example.ui.theme.CanvasPaperBg
import com.example.ui.theme.CanvasRuledLine
import com.example.ui.theme.CanvasRuledMargin
import com.example.ui.theme.StudioVermilion
import com.example.ui.theme.VioletPrimary
import com.example.util.ImageUtils
import com.example.util.StrokeSmoothing
import com.example.viewmodel.DrawingGeometry
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.tan

@Composable
fun PanDrawCanvas(
    layers: List<CanvasLayer>,
    elements: List<DrawingElement>,
    activeElement: DrawingElement?,
    activeTool: DrawingTool,
    canvasStyle: CanvasStyle,
    zoom: Float,
    panOffset: Offset,
    overlayPhoto: OverlayPhoto?,
    isDrawingVisible: Boolean,
    isCanvasLocked: Boolean,
    eraserWidth: Float,
    eraserCursorWorld: Offset?,
    onViewportSized: (IntSize) -> Unit,
    onPanZoom: (centroid: Offset, panDelta: Offset, zoomFactor: Float) -> Unit,
    onStartStroke: (Offset) -> Unit,
    onUpdateStrokeBatch: (List<Offset>) -> Unit,
    onFinishStroke: () -> Unit,
    onCancelStroke: () -> Unit,
    onStylusEraseStart: (Offset) -> Unit,
    onStylusEraseMove: (List<Offset>) -> Unit,
    onStylusEraseFinish: () -> Unit,
    onTapText: (Offset) -> Unit,
    onLockedAttempt: () -> Unit,
    modifier: Modifier = Modifier,
    inputDrawMode: InputDrawMode = InputDrawMode.FINGER_AND_PEN,
    palmRejectionEnabled: Boolean = true,
    penButtonEraserEnabled: Boolean = true,
    fingerScrollEnabled: Boolean = true,
    penShortcutRingEnabled: Boolean = true,
    lassoSelection: LassoSelection? = null,
    lassoPolygon: List<Offset> = emptyList(),
    rulerState: RulerState = RulerState(),
    onTwoFingerUndo: () -> Unit = {},
    onThreeFingerRedo: () -> Unit = {},
    onStraightenActiveStroke: () -> Unit = {},
    onOpenShortcutRing: (Offset) -> Unit = {},
    onMoveRuler: (deltaWorld: Offset, rotationDeltaDeg: Float) -> Unit = { _, _ -> },
    onExpireLasers: (nowMs: Long) -> Unit = {},
    paperSize: PaperSize = PaperSize.INFINITE,
    strokeSmoothingEnabled: Boolean = true,
    pressureSensitivityEnabled: Boolean = true,
    onStrokePressure: (Float) -> Unit = {},
    isFullscreen: Boolean = false,
    selectedObjectId: Long? = null,
    onTapSticky: (Offset) -> Unit = {},
    onObjectTapOrStartDrag: (Offset) -> Boolean = { false },
    onObjectDragDelta: (Offset) -> Unit = {},
    onObjectDragEnd: () -> Unit = {},
    customDeskColor: Color? = null,
    overlayPhotoColorFilter: android.graphics.ColorFilter? = null,
    allowFingerLongPressMenu: Boolean = false,
    onSingleTapWhenLocked: (() -> Unit)? = null,
) {
    val latestTool by rememberUpdatedState(activeTool)
    val latestZoom by rememberUpdatedState(zoom)
    val latestPan by rememberUpdatedState(panOffset)
    val latestLocked by rememberUpdatedState(isCanvasLocked)
    val latestFullscreen by rememberUpdatedState(isFullscreen)
    val latestInputMode by rememberUpdatedState(inputDrawMode)
    val latestPalmRejection by rememberUpdatedState(palmRejectionEnabled)
    val latestPenBtnEraser by rememberUpdatedState(penButtonEraserEnabled)
    val latestFingerScroll by rememberUpdatedState(fingerScrollEnabled)
    val latestShortcutRing by rememberUpdatedState(penShortcutRingEnabled)
    val latestAllowFingerRing by rememberUpdatedState(allowFingerLongPressMenu)
    val latestOnSingleTapWhenLocked by rememberUpdatedState(onSingleTapWhenLocked)
    val latestRuler by rememberUpdatedState(rulerState)
    val latestOnPanZoom by rememberUpdatedState(onPanZoom)
    val latestOnStart by rememberUpdatedState(onStartStroke)
    val latestOnUpdateBatch by rememberUpdatedState(onUpdateStrokeBatch)
    val latestOnFinish by rememberUpdatedState(onFinishStroke)
    val latestOnCancel by rememberUpdatedState(onCancelStroke)
    val latestOnStylusEraseStart by rememberUpdatedState(onStylusEraseStart)
    val latestOnStylusEraseMove by rememberUpdatedState(onStylusEraseMove)
    val latestOnStylusEraseFinish by rememberUpdatedState(onStylusEraseFinish)
    val latestOnTapText by rememberUpdatedState(onTapText)
    val latestOnTapSticky by rememberUpdatedState(onTapSticky)
    val latestOnObjectStart by rememberUpdatedState(onObjectTapOrStartDrag)
    val latestOnObjectDrag by rememberUpdatedState(onObjectDragDelta)
    val latestOnObjectEnd by rememberUpdatedState(onObjectDragEnd)
    val latestOnLockedAttempt by rememberUpdatedState(onLockedAttempt)
    val latestOnTwoFingerUndo by rememberUpdatedState(onTwoFingerUndo)
    val latestOnThreeFingerRedo by rememberUpdatedState(onThreeFingerRedo)
    val latestOnStraighten by rememberUpdatedState(onStraightenActiveStroke)
    val latestOnOpenRing by rememberUpdatedState(onOpenShortcutRing)
    val latestOnMoveRuler by rememberUpdatedState(onMoveRuler)
    val latestOnExpireLasers by rememberUpdatedState(onExpireLasers)
    val latestOnStrokePressure by rememberUpdatedState(onStrokePressure)

    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    var lastStylusTimeMs by remember { mutableLongStateOf(0L) }
    var laserTickMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var viewportSize by remember { mutableStateOf(IntSize.Zero) }

    val hasLaser = remember(elements, activeElement) {
        elements.any { it is DrawingElement.InkStroke && it.isLaser } ||
            (activeElement is DrawingElement.InkStroke && activeElement.isLaser)
    }

    LaunchedEffect(hasLaser) {
        while (hasLaser && isActive) {
            val now = System.currentTimeMillis()
            laserTickMs = now
            latestOnExpireLasers(now)
            delay(45L)
        }
    }

    fun screenToWorld(screenPos: Offset): Offset {
        return Offset(
            x = (screenPos.x - latestPan.x) / latestZoom,
            y = (screenPos.y - latestPan.y) / latestZoom
        )
    }

    fun hitsRulerBar(worldPoint: Offset, ruler: RulerState): Boolean {
        if (!ruler.isVisible) return false
        val rel = worldPoint - ruler.centerWorld
        val rad = Math.toRadians(-ruler.angleDegrees.toDouble())
        val lx = (rel.x * cos(rad) - rel.y * sin(rad)).toFloat()
        val ly = (rel.x * sin(rad) + rel.y * cos(rad)).toFloat()
        return abs(lx) <= ruler.lengthWorld / 2f && abs(ly) <= 28f / latestZoom.coerceAtLeast(0.25f)
    }

    // Cached Picture for committed static elements + background grid + photo (O(1) redraw during live active stroke)
    val staticPicture: Picture? = remember(
        viewportSize,
        canvasStyle,
        customDeskColor,
        overlayPhotoColorFilter,
        panOffset,
        zoom,
        overlayPhoto,
        isDrawingVisible,
        layers,
        elements
    ) {
        val w = viewportSize.width
        val h = viewportSize.height
        if (w <= 0 || h <= 0) return@remember null
        val pic = Picture()
        val rec = pic.beginRecording(w, h)
        val bgArgb = customDeskColor?.toArgb() ?: when (canvasStyle) {
            CanvasStyle.BLUEPRINT -> CanvasBlueprintBg.toArgb()
            CanvasStyle.DARK_BOARD -> CanvasDarkBg.toArgb()
            else -> CanvasPaperBg.toArgb()
        }
        rec.drawColor(bgArgb)
        rec.save()
        rec.translate(panOffset.x, panOffset.y)
        rec.scale(zoom, zoom)

        val vLeft = -panOffset.x / zoom
        val vTop = -panOffset.y / zoom
        val vRight = (w - panOffset.x) / zoom
        val vBottom = (h - panOffset.y) / zoom

        if (customDeskColor == null) {
            ImageUtils.drawWorldGrid(
                canvas = rec,
                canvasStyle = canvasStyle,
                viewLeft = vLeft,
                viewTop = vTop,
                viewRight = vRight,
                viewBottom = vBottom,
                zoom = zoom
            )
        }

        overlayPhoto?.takeIf { it.isVisible }?.let { photo ->
            val destRect = RectF(
                -photo.worldWidth / 2f,
                -photo.worldHeight / 2f,
                photo.worldWidth / 2f,
                photo.worldHeight / 2f
            )
            val pPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                alpha = (photo.opacity * 255f).toInt().coerceIn(0, 255)
                colorFilter = overlayPhotoColorFilter
            }
            rec.drawBitmap(photo.bitmap, null, destRect, pPaint)
        }

        if (isDrawingVisible) {
            val padCull = 96f
            val cullLeft = vLeft - padCull
            val cullTop = vTop - padCull
            val cullRight = vRight + padCull
            val cullBottom = vBottom + padCull
            for (layer in layers) {
                if (!layer.isVisible) continue
                for (element in elements) {
                    if (element.layerId != layer.id) continue
                    if (element is DrawingElement.InkStroke && element.isLaser) continue
                    val b = DrawingGeometry.elementBounds(element)
                    if (b[2] >= cullLeft && b[0] <= cullRight && b[3] >= cullTop && b[1] <= cullBottom) {
                        ImageUtils.drawElementToAndroidCanvas(rec, element, layer.opacity)
                    }
                }
            }
        }

        rec.restore()
        pic.endRecording()
        pic
    }

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .semantics { contentDescription = "Interactive pan and draw canvas" }
            .onSizeChanged {
                viewportSize = it
                onViewportSized(it)
            }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val initialEvent = awaitPointerEvent()
                    val firstDown = initialEvent.changes.firstOrNull { it.pressed }
                        ?: awaitFirstDown(requireUnconsumed = false)
                    val initialTool = latestTool
                    val locked = latestLocked
                    val nowMs = System.currentTimeMillis()
                    if (firstDown.type == PointerType.Stylus || firstDown.type == PointerType.Eraser) {
                        lastStylusTimeMs = nowMs
                    }

                    val isStylusEraser = firstDown.type == PointerType.Eraser ||
                        (firstDown.type == PointerType.Stylus && latestPenBtnEraser &&
                            (initialEvent.buttons.isSecondaryPressed || initialEvent.buttons.isTertiaryPressed))

                    val isTouchBlockedForInk = firstDown.type == PointerType.Touch && (
                        latestInputMode == InputDrawMode.PEN_ONLY ||
                            (latestPalmRejection && (nowMs - lastStylusTimeMs) < 900L && initialTool != DrawingTool.PAN)
                        )

                    val worldFirst = screenToWorld(firstDown.position)

                    // Direct touch/stylus drag inside the floating Ruler bar moves or rotates the ruler
                    if (latestRuler.isVisible && hitsRulerBar(worldFirst, latestRuler)) {
                        firstDown.consume()
                        do {
                            val event = awaitPointerEvent()
                            val pressed = event.changes.filter { it.pressed }
                            if (pressed.isNotEmpty()) {
                                val panDelta = event.calculatePan() / latestZoom
                                val rotDelta = if (pressed.size >= 2) event.calculateRotation() else 0f
                                if (panDelta != Offset.Zero || abs(rotDelta) > 0.05f) {
                                    latestOnMoveRuler(panDelta, rotDelta)
                                }
                                event.changes.forEach { if (it.positionChanged()) it.consume() }
                            }
                        } while (pressed.isNotEmpty())
                        return@awaitEachGesture
                    }

                    // Direct object move/resize when tapping a StickyNote or Image in PAN or STICKY_NOTE mode
                    if (!locked && !isStylusEraser &&
                        (initialTool == DrawingTool.PAN || initialTool == DrawingTool.STICKY_NOTE) &&
                        initialEvent.changes.count { it.pressed } == 1 &&
                        latestOnObjectStart(worldFirst)
                    ) {
                        var lastWorld = worldFirst
                        var movedWorld = 0f
                        firstDown.consume()
                        do {
                            val event = awaitPointerEvent()
                            val pressed = event.changes.filter { it.pressed }
                            if (pressed.size == 1) {
                                val curWorld = screenToWorld(pressed.first().position)
                                val delta = curWorld - lastWorld
                                if (delta != Offset.Zero) {
                                    movedWorld += delta.getDistance()
                                    latestOnObjectDrag(delta)
                                    lastWorld = curWorld
                                }
                                if (pressed.first().positionChanged()) pressed.first().consume()
                            } else if (pressed.isNotEmpty()) {
                                event.changes.forEach { if (it.positionChanged()) it.consume() }
                            }
                        } while (pressed.isNotEmpty())
                        latestOnObjectEnd()
                        if (movedWorld < 6f / latestZoom.coerceAtLeast(0.25f) && initialTool == DrawingTool.STICKY_NOTE) {
                            latestOnTapSticky(worldFirst)
                        }
                        return@awaitEachGesture
                    }

                    val holdSlopPx = viewConfiguration.touchSlop.coerceAtLeast(18f) * 1.4f
                    val canLongPressMenu = !isStylusEraser &&
                        latestShortcutRing &&
                        (firstDown.type == PointerType.Stylus ||
                            latestFullscreen ||
                            initialTool == DrawingTool.PAN ||
                            latestAllowFingerRing)

                    if (initialTool == DrawingTool.PAN || locked || (isTouchBlockedForInk && latestFingerScroll)) {
                        var movedDistance = 0f
                        var lastPos = firstDown.position
                        var maxPointers = initialEvent.changes.count { it.pressed }.coerceAtLeast(1)
                        val gestureStartMs = nowMs
                        var ringOpened = false
                        val holdJob: Job? = if (canLongPressMenu) {
                            scope.launch {
                                delay(460L)
                                if (!ringOpened && maxPointers == 1 && movedDistance <= holdSlopPx) {
                                    ringOpened = true
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    latestOnOpenRing(lastPos)
                                }
                            }
                        } else null
                        firstDown.consume()
                        do {
                            val event = awaitPointerEvent()
                            val pressed = event.changes.filter { it.pressed }
                            maxPointers = maxOf(maxPointers, pressed.size)
                            if (pressed.isNotEmpty()) {
                                val zoomChange = event.calculateZoom()
                                val panChange = event.calculatePan()
                                val centroid = event.calculateCentroid(useCurrent = false)
                                movedDistance += panChange.getDistance()
                                if (movedDistance > holdSlopPx || pressed.size > 1) {
                                    holdJob?.cancel()
                                }
                                if (pressed.size == 1 && pressed.first().id == firstDown.id) {
                                    lastPos = pressed.first().position
                                }
                                if (!ringOpened && centroid != Offset.Unspecified && (zoomChange != 1f || panChange != Offset.Zero)) {
                                    latestOnPanZoom(centroid, panChange, zoomChange)
                                }
                                event.changes.forEach { change ->
                                    if (change.positionChanged()) change.consume()
                                }
                            }
                        } while (pressed.isNotEmpty())
                        holdJob?.cancel()

                        val elapsed = System.currentTimeMillis() - gestureStartMs
                        if (!ringOpened && movedDistance < 26f && elapsed < 340L) {
                            when {
                                maxPointers == 2 -> latestOnTwoFingerUndo()
                                maxPointers >= 3 -> latestOnThreeFingerRedo()
                                maxPointers == 1 && locked && latestOnSingleTapWhenLocked != null -> latestOnSingleTapWhenLocked?.invoke()
                                locked && initialTool != DrawingTool.PAN -> latestOnLockedAttempt()
                            }
                        }
                    } else if (isTouchBlockedForInk) {
                        // Ignore accidental palm or non-stylus touch while still tracking multi-finger undo/redo
                        var maxPointers = initialEvent.changes.count { it.pressed }.coerceAtLeast(1)
                        var moved = 0f
                        val gestureStartMs = nowMs
                        var lastPos = firstDown.position
                        do {
                            val event = awaitPointerEvent()
                            val pressed = event.changes.filter { it.pressed }
                            maxPointers = maxOf(maxPointers, pressed.size)
                            if (pressed.isNotEmpty()) {
                                val pan = event.calculatePan()
                                moved += pan.getDistance()
                                if (pressed.size >= 2) {
                                    val zoomChange = event.calculateZoom()
                                    val centroid = event.calculateCentroid(useCurrent = false)
                                    if (centroid != Offset.Unspecified) {
                                        latestOnPanZoom(centroid, pan, zoomChange)
                                    }
                                    event.changes.forEach { if (it.positionChanged()) it.consume() }
                                } else {
                                    lastPos = pressed.first().position
                                }
                            }
                        } while (pressed.isNotEmpty())
                        val elapsed = System.currentTimeMillis() - gestureStartMs
                        if (moved < 26f && elapsed < 340L) {
                            when {
                                maxPointers == 2 -> latestOnTwoFingerUndo()
                                maxPointers >= 3 -> latestOnThreeFingerRedo()
                            }
                        }
                    } else if (isStylusEraser) {
                        latestOnStylusEraseStart(worldFirst)
                        firstDown.consume()
                        do {
                            val event = awaitPointerEvent()
                            val pressed = event.changes.filter { it.pressed }
                            if (pressed.isNotEmpty()) {
                                val change = pressed.firstOrNull { it.id == firstDown.id } ?: pressed.first()
                                val batch = ArrayList<Offset>(change.historical.size + 1)
                                for (hist in change.historical) {
                                    batch.add(screenToWorld(hist.position))
                                }
                                batch.add(screenToWorld(change.position))
                                latestOnStylusEraseMove(batch)
                                if (change.positionChanged()) change.consume()
                            }
                        } while (pressed.isNotEmpty())
                        latestOnStylusEraseFinish()
                    } else if (initialTool == DrawingTool.TEXT || initialTool == DrawingTool.STICKER || initialTool == DrawingTool.STICKY_NOTE) {
                        var isTransforming = false
                        var movedDistance = 0f
                        var lastPos = firstDown.position
                        var maxPointers = 1
                        val gestureStartMs = nowMs
                        var ringOpened = false
                        val holdJob: Job? = if (canLongPressMenu) {
                            scope.launch {
                                delay(460L)
                                if (!ringOpened && !isTransforming && maxPointers == 1 && movedDistance <= holdSlopPx) {
                                    ringOpened = true
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    latestOnOpenRing(lastPos)
                                }
                            }
                        } else null
                        firstDown.consume()
                        do {
                            val event = awaitPointerEvent()
                            val pressed = event.changes.filter { it.pressed }
                            maxPointers = maxOf(maxPointers, pressed.size)
                            if (pressed.size >= 2) {
                                isTransforming = true
                                holdJob?.cancel()
                                val zoomChange = event.calculateZoom()
                                val panChange = event.calculatePan()
                                val centroid = event.calculateCentroid(useCurrent = false)
                                movedDistance += panChange.getDistance()
                                if (!ringOpened && centroid != Offset.Unspecified && (zoomChange != 1f || panChange != Offset.Zero)) {
                                    latestOnPanZoom(centroid, panChange, zoomChange)
                                }
                                event.changes.forEach { change ->
                                    if (change.positionChanged()) change.consume()
                                }
                            } else if (pressed.size == 1 && !isTransforming) {
                                val change = pressed.first()
                                if (change.id == firstDown.id) {
                                    movedDistance += (change.position - lastPos).getDistance()
                                    if (movedDistance > holdSlopPx) holdJob?.cancel()
                                    lastPos = change.position
                                    if (change.positionChanged()) change.consume()
                                }
                            }
                        } while (pressed.isNotEmpty())
                        holdJob?.cancel()

                        val elapsed = System.currentTimeMillis() - gestureStartMs
                        if (!ringOpened) {
                            if (movedDistance < 24f && elapsed < 340L && maxPointers == 2) {
                                latestOnTwoFingerUndo()
                            } else if (movedDistance < 24f && elapsed < 340L && maxPointers >= 3) {
                                latestOnThreeFingerRedo()
                            } else if (!isTransforming && movedDistance < 24f) {
                                when (initialTool) {
                                    DrawingTool.TEXT -> latestOnTapText(screenToWorld(lastPos))
                                    DrawingTool.STICKY_NOTE -> latestOnTapSticky(screenToWorld(lastPos))
                                    else -> {
                                        latestOnStart(screenToWorld(lastPos))
                                        latestOnFinish()
                                    }
                                }
                            }
                        }
                    } else {
                        var isTransforming = false
                        var totalSingleDistance = 0f
                        var lastSinglePos = firstDown.position
                        var strokeStarted = true
                        var maxPointers = 1
                        var transformMoved = 0f
                        val gestureStartMs = nowMs
                        var holdJob: Job? = null
                        var straightened = false
                        var ringOpened = false

                        fun scheduleHoldDetector(currentScreenPos: Offset, forLongPressMenu: Boolean) {
                            holdJob?.cancel()
                            val supportsStraighten = initialTool == DrawingTool.PEN || initialTool == DrawingTool.CALLIGRAPHY
                            if (!supportsStraighten && !(forLongPressMenu && canLongPressMenu)) return
                            holdJob = scope.launch {
                                if (forLongPressMenu && canLongPressMenu && totalSingleDistance <= holdSlopPx) {
                                    delay(460L)
                                    if (strokeStarted && !isTransforming && !ringOpened && totalSingleDistance <= holdSlopPx) {
                                        ringOpened = true
                                        strokeStarted = false
                                        latestOnCancel()
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        latestOnOpenRing(lastSinglePos)
                                    }
                                } else if (supportsStraighten) {
                                    delay(500L)
                                    if (strokeStarted && !isTransforming && !straightened && totalSingleDistance > 28f) {
                                        straightened = true
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        latestOnStraighten()
                                    }
                                }
                            }
                        }

                        latestOnStrokePressure(firstDown.pressure)
                        latestOnStart(worldFirst)
                        scheduleHoldDetector(firstDown.position, forLongPressMenu = true)
                        firstDown.consume()

                        do {
                            val event = awaitPointerEvent()
                            val pressed = event.changes.filter { it.pressed }
                            maxPointers = maxOf(maxPointers, pressed.size)

                            if (pressed.size >= 2) {
                                holdJob?.cancel()
                                if (!isTransforming) {
                                    if (strokeStarted) {
                                        if (totalSingleDistance < 28f) {
                                            latestOnCancel()
                                        } else {
                                            latestOnFinish()
                                        }
                                        strokeStarted = false
                                    }
                                    isTransforming = true
                                }
                                val zoomChange = event.calculateZoom()
                                val panChange = event.calculatePan()
                                val centroid = event.calculateCentroid(useCurrent = false)
                                transformMoved += panChange.getDistance() + abs(zoomChange - 1f) * 80f
                                if (!ringOpened && centroid != Offset.Unspecified && (zoomChange != 1f || panChange != Offset.Zero)) {
                                    latestOnPanZoom(centroid, panChange, zoomChange)
                                }
                                event.changes.forEach { change ->
                                    if (change.positionChanged()) change.consume()
                                }
                            } else if (pressed.size == 1 && !isTransforming && strokeStarted) {
                                val change = pressed.first()
                                if (change.id == firstDown.id) {
                                    val pos = change.position
                                    val delta = (pos - lastSinglePos).getDistance()
                                    totalSingleDistance += delta
                                    lastSinglePos = pos
                                    if (!straightened && totalSingleDistance > holdSlopPx && delta > 4f) {
                                        scheduleHoldDetector(pos, forLongPressMenu = false)
                                    }
                                    val batch = ArrayList<Offset>(change.historical.size + 1)
                                    for (hist in change.historical) {
                                        batch.add(screenToWorld(hist.position))
                                    }
                                    batch.add(screenToWorld(pos))
                                    latestOnStrokePressure(change.pressure)
                                    latestOnUpdateBatch(batch)
                                    if (change.positionChanged()) change.consume()
                                }
                            } else if (ringOpened) {
                                pressed.forEach { if (it.positionChanged()) it.consume() }
                            }
                        } while (pressed.isNotEmpty())

                        holdJob?.cancel()
                        val elapsed = System.currentTimeMillis() - gestureStartMs
                        if (isTransforming && transformMoved < 28f && elapsed < 340L) {
                            when {
                                maxPointers == 2 -> latestOnTwoFingerUndo()
                                maxPointers >= 3 -> latestOnThreeFingerRedo()
                            }
                        } else if (!ringOpened && !isTransforming && strokeStarted) {
                            latestOnFinish()
                        }
                    }
                }
            }
    ) {
        if (staticPicture != null) {
            drawIntoCanvas { canvas ->
                canvas.nativeCanvas.drawPicture(staticPicture)
            }
        } else {
            val bgColor = customDeskColor ?: when (canvasStyle) {
                CanvasStyle.BLUEPRINT -> CanvasBlueprintBg
                CanvasStyle.DARK_BOARD -> CanvasDarkBg
                else -> CanvasPaperBg
            }
            drawRect(color = bgColor)
        }

        withTransform({
            translate(left = panOffset.x, top = panOffset.y)
            scale(scaleX = zoom, scaleY = zoom, pivot = Offset.Zero)
        }) {
            drawPaperSizeFrame(paperSize = paperSize, zoom = zoom)

            if (isDrawingVisible) {
                // Only live laser strokes + active pointer stroke render on top of staticPicture cache
                for (layer in layers) {
                    if (!layer.isVisible) continue
                    for (element in elements) {
                        if (element.layerId == layer.id && element is DrawingElement.InkStroke && element.isLaser) {
                            drawElement(
                                element = element,
                                layerOpacity = layer.opacity,
                                laserTickMs = laserTickMs,
                                strokeSmoothingEnabled = strokeSmoothingEnabled,
                                pressureSensitivityEnabled = pressureSensitivityEnabled
                            )
                        }
                    }
                }

                activeElement?.let { el ->
                    val layer = layers.firstOrNull { it.id == el.layerId }
                    if (layer == null || layer.isVisible) {
                        drawElement(
                            element = el,
                            layerOpacity = layer?.opacity ?: 1f,
                            laserTickMs = laserTickMs,
                            strokeSmoothingEnabled = strokeSmoothingEnabled,
                            pressureSensitivityEnabled = pressureSensitivityEnabled
                        )
                    }
                }
            }

            if (selectedObjectId != null) {
                val selObj = elements.firstOrNull { it.id == selectedObjectId }
                if (selObj != null) {
                    val b = DrawingGeometry.elementBounds(selObj)
                    val pad = 4f / zoom
                    drawRoundRect(
                        color = VioletPrimary,
                        topLeft = Offset(b[0] - pad, b[1] - pad),
                        size = Size((b[2] - b[0]) + pad * 2f, (b[3] - b[1]) + pad * 2f),
                        cornerRadius = CornerRadius(12f / zoom, 12f / zoom),
                        style = Stroke(width = 2.4f / zoom)
                    )
                    if (selObj is DrawingElement.StickyNoteElement || selObj is DrawingElement.ImageElement) {
                        val hx = when (selObj) {
                            is DrawingElement.StickyNoteElement -> selObj.position.x + selObj.widthWorld
                            is DrawingElement.ImageElement -> selObj.position.x + selObj.widthWorld
                            else -> b[2]
                        }
                        val hy = when (selObj) {
                            is DrawingElement.StickyNoteElement -> selObj.position.y + selObj.heightWorld
                            is DrawingElement.ImageElement -> selObj.position.y + selObj.heightWorld
                            else -> b[3]
                        }
                        drawCircle(color = Color.White, radius = 11f / zoom, center = Offset(hx, hy))
                        drawCircle(color = VioletPrimary, radius = 8f / zoom, center = Offset(hx, hy))
                    }
                }
            }

            if (lassoPolygon.size >= 2) {
                val lassoPath = Path().apply {
                    moveTo(lassoPolygon[0].x, lassoPolygon[0].y)
                    for (i in 1 until lassoPolygon.size) {
                        lineTo(lassoPolygon[i].x, lassoPolygon[i].y)
                    }
                }
                drawPath(
                    path = lassoPath,
                    color = VioletPrimary,
                    style = Stroke(
                        width = 2.5f / zoom,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f / zoom, 8f / zoom), 0f)
                    )
                )
            }

            lassoSelection?.let { sel ->
                val pad = 8f / zoom
                drawRoundRect(
                    color = VioletPrimary.copy(alpha = 0.08f),
                    topLeft = Offset(sel.minX - pad, sel.minY - pad),
                    size = Size((sel.maxX - sel.minX) + pad * 2f, (sel.maxY - sel.minY) + pad * 2f),
                    cornerRadius = CornerRadius(10f / zoom, 10f / zoom),
                    style = Fill
                )
                drawRoundRect(
                    color = VioletPrimary,
                    topLeft = Offset(sel.minX - pad, sel.minY - pad),
                    size = Size((sel.maxX - sel.minX) + pad * 2f, (sel.maxY - sel.minY) + pad * 2f),
                    cornerRadius = CornerRadius(10f / zoom, 10f / zoom),
                    style = Stroke(
                        width = 2f / zoom,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f / zoom, 6f / zoom), 0f)
                    )
                )
            }

            if (rulerState.isVisible) {
                drawRulerOverlay(rulerState, zoom)
            }

            eraserCursorWorld?.let { cursor ->
                val radius = eraserWidth / 2f + (8f / zoom)
                drawCircle(
                    color = StudioVermilion.copy(alpha = 0.22f),
                    radius = radius,
                    center = cursor
                )
                drawCircle(
                    color = StudioVermilion,
                    radius = radius,
                    center = cursor,
                    style = Stroke(width = (1.8f / zoom).coerceIn(1f, 3f))
                )
            }
        }
    }
}

private fun DrawScope.drawRulerOverlay(ruler: RulerState, zoom: Float) {
    val barH = 56f / zoom.coerceAtLeast(0.4f)
    val barW = ruler.lengthWorld
    rotate(degrees = ruler.angleDegrees, pivot = ruler.centerWorld) {
        val topLeft = Offset(ruler.centerWorld.x - barW / 2f, ruler.centerWorld.y - barH / 2f)
        drawRoundRect(
            color = Color(0xCCFFFFFF),
            topLeft = topLeft,
            size = Size(barW, barH),
            cornerRadius = CornerRadius(10f / zoom, 10f / zoom)
        )
        drawRoundRect(
            color = VioletPrimary,
            topLeft = topLeft,
            size = Size(barW, barH),
            cornerRadius = CornerRadius(10f / zoom, 10f / zoom),
            style = Stroke(width = 2.2f / zoom)
        )
        val tickStep = 24f
        var x = topLeft.x + tickStep
        var idx = 1
        while (x < topLeft.x + barW - tickStep) {
            val isMajor = idx % 5 == 0
            val tickLen = if (isMajor) barH * 0.42f else barH * 0.22f
            drawLine(
                color = VioletPrimary,
                start = Offset(x, topLeft.y),
                end = Offset(x, topLeft.y + tickLen),
                strokeWidth = (if (isMajor) 2f else 1.1f) / zoom
            )
            idx++
            x += tickStep
        }
        drawIntoCanvas { c ->
            val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = VioletPrimary.toArgb()
                textSize = (15f / zoom).coerceIn(11f, 26f)
                typeface = Typeface.DEFAULT_BOLD
                textAlign = Paint.Align.CENTER
            }
            c.nativeCanvas.drawText(
                "${ruler.angleDegrees.roundToInt()}°",
                ruler.centerWorld.x,
                ruler.centerWorld.y + barH * 0.25f,
                p
            )
        }
    }
}

private fun DrawScope.drawWorldGrid(
    canvasStyle: CanvasStyle,
    viewLeft: Float,
    viewTop: Float,
    viewRight: Float,
    viewBottom: Float,
    zoom: Float,
) {
    if (canvasStyle == CanvasStyle.PAPER) {
        drawOriginMarker(canvasStyle, zoom)
        return
    }

    val baseStep = 48f
    val step = if (zoom < 0.45f) baseStep * 4f else baseStep

    val startX = floor(viewLeft / step) * step
    val endX = ceil(viewRight / step) * step
    val startY = floor(viewTop / step) * step
    val endY = ceil(viewBottom / step) * step

    when (canvasStyle) {
        CanvasStyle.DOT_GRID -> {
            val dotRadius = (2.1f / zoom).coerceIn(1.2f, 4.2f)
            var x = startX
            while (x <= endX) {
                var y = startY
                while (y <= endY) {
                    drawCircle(
                        color = CanvasGridDotLight,
                        radius = dotRadius,
                        center = Offset(x, y)
                    )
                    y += step
                }
                x += step
            }
        }

        CanvasStyle.DRAFT_GRID, CanvasStyle.BLUEPRINT, CanvasStyle.DARK_BOARD -> {
            val (minorColor, majorColor) = when (canvasStyle) {
                CanvasStyle.BLUEPRINT -> CanvasBlueprintMinor to CanvasBlueprintMajor
                CanvasStyle.DARK_BOARD -> CanvasDarkMinor to CanvasDarkMajor
                else -> CanvasGridLineLight to CanvasGridMajorLight
            }
            val minorStroke = (1f / zoom).coerceIn(0.6f, 2f)
            val majorStroke = (1.6f / zoom).coerceIn(1f, 3f)
            val majorInterval = step * 4f

            var x = startX
            while (x <= endX) {
                val isMajor = abs(x % majorInterval) < 0.5f
                drawLine(
                    color = if (isMajor) majorColor else minorColor,
                    start = Offset(x, viewTop),
                    end = Offset(x, viewBottom),
                    strokeWidth = if (isMajor) majorStroke else minorStroke
                )
                x += step
            }

            var y = startY
            while (y <= endY) {
                val isMajor = abs(y % majorInterval) < 0.5f
                drawLine(
                    color = if (isMajor) majorColor else minorColor,
                    start = Offset(viewLeft, y),
                    end = Offset(viewRight, y),
                    strokeWidth = if (isMajor) majorStroke else minorStroke
                )
                y += step
            }
        }

        CanvasStyle.RULED -> {
            val lineStroke = (1.3f / zoom).coerceIn(0.8f, 2.2f)
            val marginStroke = (1.8f / zoom).coerceIn(1f, 3f)
            var y = startY
            while (y <= endY) {
                drawLine(
                    color = CanvasRuledLine,
                    start = Offset(viewLeft, y),
                    end = Offset(viewRight, y),
                    strokeWidth = lineStroke
                )
                y += step
            }
            val marginX = -320f
            if (marginX in viewLeft..viewRight) {
                drawLine(
                    color = CanvasRuledMargin,
                    start = Offset(marginX, viewTop),
                    end = Offset(marginX, viewBottom),
                    strokeWidth = marginStroke
                )
            }
        }

        CanvasStyle.CORNELL -> {
            val lineStroke = (1.2f / zoom).coerceIn(0.7f, 2f)
            val cueStroke = (2.2f / zoom).coerceIn(1.2f, 3.2f)
            var y = startY
            while (y <= endY) {
                drawLine(CanvasRuledLine, Offset(viewLeft, y), Offset(viewRight, y), strokeWidth = lineStroke)
                y += step
            }
            val cueX = -220f
            if (cueX in viewLeft..viewRight) {
                drawLine(CanvasCornellLine, Offset(cueX, viewTop), Offset(cueX, viewBottom), strokeWidth = cueStroke)
            }
            val summaryY = 360f
            if (summaryY in viewTop..viewBottom) {
                drawLine(CanvasCornellLine, Offset(viewLeft, summaryY), Offset(viewRight, summaryY), strokeWidth = cueStroke)
            }
        }

        CanvasStyle.MUSIC_STAFF -> {
            val staffStroke = (1.2f / zoom).coerceIn(0.7f, 2f)
            val staffGap = 18f
            val groupSpacing = 170f
            val firstGroup = floor(viewTop / groupSpacing) * groupSpacing
            var gy = firstGroup
            while (gy <= viewBottom + groupSpacing) {
                for (line in 0 until 5) {
                    val ly = gy + line * staffGap
                    drawLine(CanvasMusicLine, Offset(viewLeft, ly), Offset(viewRight, ly), strokeWidth = staffStroke)
                }
                gy += groupSpacing
            }
        }

        CanvasStyle.ISOMETRIC -> {
            val isoStroke = (1.1f / zoom).coerceIn(0.7f, 2f)
            val slope = tan(PI / 6.0).toFloat()
            val heightSpan = viewBottom - viewTop
            val span = step * 1.4f
            var x = startX - heightSpan
            while (x <= endX + heightSpan) {
                drawLine(CanvasIsoLine, Offset(x, viewTop), Offset(x + heightSpan / slope * 0.5f, viewBottom), strokeWidth = isoStroke)
                drawLine(CanvasIsoLine, Offset(x, viewTop), Offset(x - heightSpan / slope * 0.5f, viewBottom), strokeWidth = isoStroke)
                x += span
            }
            var y = startY
            while (y <= endY) {
                drawLine(CanvasIsoLine, Offset(viewLeft, y), Offset(viewRight, y), strokeWidth = isoStroke)
                y += step
            }
        }

        CanvasStyle.PAPER -> Unit
    }

    drawOriginMarker(canvasStyle, zoom)
}

private fun DrawScope.drawOriginMarker(canvasStyle: CanvasStyle, zoom: Float) {
    val originColor = when (canvasStyle) {
        CanvasStyle.BLUEPRINT -> CanvasBlueprintMajor
        CanvasStyle.DARK_BOARD -> CanvasDarkMajor
        else -> CanvasGridMajorLight
    }
    val arm = (10f / zoom).coerceIn(6f, 24f)
    val stroke = (1.4f / zoom).coerceIn(0.8f, 2.6f)
    drawLine(originColor, Offset(-arm, 0f), Offset(arm, 0f), strokeWidth = stroke)
    drawLine(originColor, Offset(0f, -arm), Offset(0f, arm), strokeWidth = stroke)
}

private fun DrawScope.drawPaperSizeFrame(paperSize: PaperSize, zoom: Float) {
    if (paperSize == PaperSize.INFINITE || paperSize.ratioWidth <= 0f) return
    val baseW = 900f
    val baseH = baseW * (paperSize.ratioHeight / paperSize.ratioWidth)
    drawRoundRect(
        color = VioletPrimary.copy(alpha = 0.42f),
        topLeft = Offset(-baseW / 2f, -baseH / 2f),
        size = Size(baseW, baseH),
        cornerRadius = CornerRadius(8f / zoom, 8f / zoom),
        style = Stroke(
            width = (2.2f / zoom).coerceIn(1f, 4f),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(18f / zoom, 10f / zoom), 0f)
        )
    )
}

private fun resolvePathEffect(linePattern: LinePattern, strokeWidth: Float): PathEffect? {
    return when (linePattern) {
        LinePattern.SOLID -> null
        LinePattern.DASHED -> {
            val dash = (strokeWidth * 2.2f).coerceAtLeast(10f)
            val gap = (strokeWidth * 1.8f).coerceAtLeast(8f)
            PathEffect.dashPathEffect(floatArrayOf(dash, gap), 0f)
        }
        LinePattern.DOTTED -> {
            val dot = 1f
            val gap = (strokeWidth * 2.0f).coerceAtLeast(9f)
            PathEffect.dashPathEffect(floatArrayOf(dot, gap), 0f)
        }
    }
}

private fun DrawScope.drawElement(
    element: DrawingElement,
    layerOpacity: Float,
    laserTickMs: Long,
    strokeSmoothingEnabled: Boolean = true,
    pressureSensitivityEnabled: Boolean = true,
) {
    val baseColor = Color(element.colorArgb)
    when (element) {
        is DrawingElement.InkStroke -> {
            val rawPts = element.points
            if (rawPts.isEmpty()) return
            val pts = if (strokeSmoothingEnabled && !element.isLaser && rawPts.size >= 4) {
                StrokeSmoothing.smoothChaikin(rawPts, iterations = 1)
            } else {
                rawPts
            }
            val laserFade = if (element.isLaser && element.createdAtMs > 0L) {
                val age = (laserTickMs - element.createdAtMs).coerceAtLeast(0L)
                (1f - age / 2200f).coerceIn(0f, 1f)
            } else 1f
            if (laserFade <= 0.01f) return

            val resolvedPen = if (element.isCalligraphy) PenStyle.CALLIGRAPHY else element.penStyle
            val styleAlphaMul = if (resolvedPen == PenStyle.PENCIL) 0.72f else 1f
            val effectiveAlpha = (baseColor.alpha * element.alpha * layerOpacity * laserFade * styleAlphaMul).coerceIn(0f, 1f)
            val drawColor = baseColor.copy(alpha = effectiveAlpha)
            val gradientEnd = element.gradientEndColorArgb?.let {
                Color(it).copy(alpha = effectiveAlpha)
            }
            val resolvedPattern = if (element.isDashed && element.linePattern == LinePattern.SOLID) {
                LinePattern.DASHED
            } else {
                element.linePattern
            }
            val pathEffect = resolvePathEffect(resolvedPattern, element.strokeWidth)

            if (element.isLaser && element.isRainbow && pts.size >= 2) {
                val segCount = (pts.size - 1).coerceAtLeast(1)
                for (i in 1 until pts.size) {
                    val hue = ((i.toFloat() / segCount) * 360f + (laserTickMs % 1000L) * 0.36f) % 360f
                    val segColor = Color.hsv(hue, 0.9f, 1f).copy(alpha = laserFade)
                    drawLine(
                        color = segColor,
                        start = pts[i - 1],
                        end = pts[i],
                        strokeWidth = element.strokeWidth * 1.4f,
                        cap = StrokeCap.Round
                    )
                }
                return
            }

            if (element.isLaser) {
                val halo = drawColor.copy(alpha = (drawColor.alpha * 0.35f).coerceIn(0f, 1f))
                val core = Color.White.copy(alpha = drawColor.alpha)
                val path = Path().apply {
                    moveTo(pts[0].x, pts[0].y)
                    for (i in 1 until pts.size) {
                        val prev = pts[i - 1]
                        val curr = pts[i]
                        quadraticTo(prev.x, prev.y, (prev.x + curr.x) / 2f, (prev.y + curr.y) / 2f)
                    }
                    lineTo(pts.last().x, pts.last().y)
                }
                drawPath(path, halo, style = Stroke(width = element.strokeWidth * 2.4f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                drawPath(path, core, style = Stroke(width = element.strokeWidth * 0.75f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                return
            }

            val hasPressure = pressureSensitivityEnabled &&
                StrokeSmoothing.hasMeaningfulPressureVariation(element.pointPressures)

            if (pts.size == 1) {
                drawCircle(
                    color = drawColor,
                    radius = if (resolvedPen == PenStyle.BRUSH) element.strokeWidth * 0.75f else element.strokeWidth / 2f,
                    center = pts[0]
                )
            } else if (resolvedPen == PenStyle.CALLIGRAPHY || resolvedPen == PenStyle.FOUNTAIN || resolvedPen == PenStyle.BRUSH || hasPressure) {
                for (i in 1 until pts.size) {
                    val a = pts[i - 1]
                    val b = pts[i]
                    val dx = abs(b.x - a.x)
                    val dy = abs(b.y - a.y)
                    val ratio = dy / (dx + dy + 0.01f)
                    val dist = hypot(dx, dy).coerceIn(1f, 60f)
                    val nibMul = when (resolvedPen) {
                        PenStyle.FOUNTAIN -> 1.28f - (dist / 90f) * 0.65f
                        PenStyle.CALLIGRAPHY -> 0.55f + 0.95f * ratio
                        PenStyle.BRUSH -> {
                            val edgeTaper = if (i < 4 || i > pts.size - 5) 0.72f else 1.42f
                            edgeTaper * (1.15f - (dist / 120f) * 0.35f)
                        }
                        else -> 1f
                    }
                    val nibWidth = if (hasPressure) {
                        val pIdx = ((i.toFloat() / pts.size) * element.pointPressures.size).toInt()
                            .coerceIn(0, element.pointPressures.lastIndex)
                        StrokeSmoothing.segmentStrokeWidth(
                            baseWidth = element.strokeWidth,
                            pressures = element.pointPressures,
                            index = pIdx,
                            fallbackMultiplier = nibMul
                        )
                    } else {
                        element.strokeWidth * nibMul
                    }
                    val segColor = if (gradientEnd != null) {
                        val frac = i.toFloat() / (pts.size - 1).coerceAtLeast(1)
                        androidx.compose.ui.graphics.lerp(drawColor, gradientEnd, frac)
                    } else drawColor
                    drawLine(
                        color = segColor,
                        start = a,
                        end = b,
                        strokeWidth = nibWidth,
                        cap = StrokeCap.Round
                    )
                }
            } else {
                val path = Path().apply {
                    moveTo(pts[0].x, pts[0].y)
                    for (i in 1 until pts.size) {
                        val prev = pts[i - 1]
                        val curr = pts[i]
                        val midX = (prev.x + curr.x) / 2f
                        val midY = (prev.y + curr.y) / 2f
                        quadraticTo(prev.x, prev.y, midX, midY)
                    }
                    lineTo(pts.last().x, pts.last().y)
                }
                val style = Stroke(
                    width = element.strokeWidth,
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round,
                    pathEffect = pathEffect
                )
                if (gradientEnd != null) {
                    drawPath(
                        path = path,
                        brush = Brush.linearGradient(
                            colors = listOf(drawColor, gradientEnd),
                            start = pts.first(),
                            end = pts.last()
                        ),
                        style = style
                    )
                } else {
                    drawPath(
                        path = path,
                        color = drawColor,
                        style = style
                    )
                }
            }
        }

        is DrawingElement.ShapeElement -> {
            val drawColor = baseColor.copy(alpha = (baseColor.alpha * element.alpha * layerOpacity).coerceIn(0f, 1f))
            val resolvedPattern = if (element.isDashed && element.linePattern == LinePattern.SOLID) {
                LinePattern.DASHED
            } else {
                element.linePattern
            }
            val pathEffect = resolvePathEffect(resolvedPattern, element.strokeWidth)
            val strokeStyle = Stroke(
                width = element.strokeWidth,
                cap = StrokeCap.Round,
                join = StrokeJoin.Round,
                pathEffect = pathEffect
            )

            when (element.shapeType) {
                ShapeType.LINE, ShapeType.UNDERLINE -> {
                    drawLine(
                        color = drawColor,
                        start = element.start,
                        end = element.end,
                        strokeWidth = element.strokeWidth,
                        cap = StrokeCap.Round,
                        pathEffect = pathEffect
                    )
                }
                ShapeType.CONNECTOR -> {
                    val midX = (element.start.x + element.end.x) / 2f
                    val path = Path().apply {
                        moveTo(element.start.x, element.start.y)
                        cubicTo(midX, element.start.y, midX, element.end.y, element.end.x, element.end.y)
                    }
                    drawPath(path = path, color = drawColor, style = strokeStyle)
                    drawArrowHead(drawColor, Offset(midX, element.end.y), element.end, element.strokeWidth)
                }
                ShapeType.ARROW -> {
                    drawLine(
                        color = drawColor,
                        start = element.start,
                        end = element.end,
                        strokeWidth = element.strokeWidth,
                        cap = StrokeCap.Round,
                        pathEffect = pathEffect
                    )
                    drawArrowHead(drawColor, element.start, element.end, element.strokeWidth)
                }
                ShapeType.DOUBLE_ARROW -> {
                    drawLine(
                        color = drawColor,
                        start = element.start,
                        end = element.end,
                        strokeWidth = element.strokeWidth,
                        cap = StrokeCap.Round,
                        pathEffect = pathEffect
                    )
                    drawArrowHead(drawColor, element.start, element.end, element.strokeWidth)
                    drawArrowHead(drawColor, element.end, element.start, element.strokeWidth)
                }
                ShapeType.RECTANGLE -> {
                    val left = min(element.start.x, element.end.x)
                    val top = min(element.start.y, element.end.y)
                    val w = abs(element.end.x - element.start.x)
                    val h = abs(element.end.y - element.start.y)
                    if (element.isFilled) {
                        drawRoundRect(
                            color = drawColor.copy(alpha = drawColor.alpha * 0.24f),
                            topLeft = Offset(left, top),
                            size = Size(w, h),
                            cornerRadius = CornerRadius(10f, 10f),
                            style = Fill
                        )
                    }
                    drawRoundRect(
                        color = drawColor,
                        topLeft = Offset(left, top),
                        size = Size(w, h),
                        cornerRadius = CornerRadius(10f, 10f),
                        style = strokeStyle
                    )
                }
                ShapeType.OVAL -> {
                    val left = min(element.start.x, element.end.x)
                    val top = min(element.start.y, element.end.y)
                    val w = abs(element.end.x - element.start.x)
                    val h = abs(element.end.y - element.start.y)
                    if (element.isFilled) {
                        drawOval(
                            color = drawColor.copy(alpha = drawColor.alpha * 0.24f),
                            topLeft = Offset(left, top),
                            size = Size(w, h),
                            style = Fill
                        )
                    }
                    drawOval(
                        color = drawColor,
                        topLeft = Offset(left, top),
                        size = Size(w, h),
                        style = strokeStyle
                    )
                }
            }
        }

        is DrawingElement.TextElement -> {
            drawIntoCanvas { canvas ->
                val effectiveAlpha = (baseColor.alpha * element.alpha * layerOpacity).coerceIn(0f, 1f)
                val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = baseColor.copy(alpha = effectiveAlpha).toArgb()
                    textSize = element.fontSizeWorld
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                }
                val lines = element.text.lines()
                if (element.hasBackdrop && lines.isNotEmpty()) {
                    val maxLineW = lines.maxOf { textPaint.measureText(it) }
                    val padX = element.fontSizeWorld * 0.45f
                    val padY = element.fontSizeWorld * 0.35f
                    val lineH = element.fontSizeWorld * 1.25f
                    val bgRect = RectF(
                        element.position.x - padX,
                        element.position.y - element.fontSizeWorld - padY * 0.5f,
                        element.position.x + maxLineW + padX,
                        element.position.y + (lines.size - 1) * lineH + padY
                    )
                    val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = 0xCC6D5BD0.toInt()
                        alpha = (210 * effectiveAlpha).toInt().coerceIn(0, 255)
                        style = Paint.Style.FILL
                    }
                    canvas.nativeCanvas.drawRoundRect(bgRect, 14f, 14f, bgPaint)
                }
                var y = element.position.y
                for (line in lines) {
                    canvas.nativeCanvas.drawText(line, element.position.x, y, textPaint)
                    y += element.fontSizeWorld * 1.25f
                }
            }
        }

        is DrawingElement.StickerElement -> {
            drawIntoCanvas { canvas ->
                val stickerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    textSize = element.sizeWorld
                    textAlign = Paint.Align.CENTER
                    alpha = (255 * layerOpacity).toInt().coerceIn(0, 255)
                }
                canvas.nativeCanvas.drawText(
                    element.glyph,
                    element.position.x,
                    element.position.y + element.sizeWorld * 0.35f,
                    stickerPaint
                )
            }
        }

        is DrawingElement.StickyNoteElement, is DrawingElement.ImageElement -> {
            drawIntoCanvas { canvas ->
                ImageUtils.drawElementToAndroidCanvas(canvas.nativeCanvas, element, layerOpacity)
            }
        }
    }
}

private fun DrawScope.drawArrowHead(
    color: Color,
    from: Offset,
    tip: Offset,
    strokeWidth: Float,
) {
    val dx = tip.x - from.x
    val dy = tip.y - from.y
    val len = hypot(dx, dy)
    if (!len.isFinite() || len <= 4f) return
    val angle = atan2(dy, dx)
    val headLen = (strokeWidth * 3.2f).coerceAtLeast(18f).coerceAtMost(len * 0.42f)
    val spread = (28.0 * PI / 180.0).toFloat()
    val p1 = Offset(
        tip.x - headLen * cos(angle - spread),
        tip.y - headLen * sin(angle - spread)
    )
    val p2 = Offset(
        tip.x - headLen * cos(angle + spread),
        tip.y - headLen * sin(angle + spread)
    )
    drawLine(color, tip, p1, strokeWidth = strokeWidth, cap = StrokeCap.Round)
    drawLine(color, tip, p2, strokeWidth = strokeWidth, cap = StrokeCap.Round)
}
