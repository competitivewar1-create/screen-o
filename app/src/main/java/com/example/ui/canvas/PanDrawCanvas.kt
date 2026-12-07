@file:OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)

package com.example.ui.canvas

import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.example.model.CanvasLayer
import com.example.model.CanvasStyle
import com.example.model.DrawingElement
import com.example.model.DrawingTool
import com.example.model.OverlayPhoto
import com.example.model.ShapeType
import com.example.ui.theme.CanvasBlueprintBg
import com.example.ui.theme.CanvasBlueprintMajor
import com.example.ui.theme.CanvasBlueprintMinor
import com.example.ui.theme.CanvasDarkBg
import com.example.ui.theme.CanvasDarkMajor
import com.example.ui.theme.CanvasDarkMinor
import com.example.ui.theme.CanvasGridDotLight
import com.example.ui.theme.CanvasGridLineLight
import com.example.ui.theme.CanvasGridMajorLight
import com.example.ui.theme.CanvasPaperBg
import com.example.ui.theme.CanvasRuledLine
import com.example.ui.theme.CanvasRuledMargin
import com.example.ui.theme.StudioVermilion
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
) {
    val latestTool by rememberUpdatedState(activeTool)
    val latestZoom by rememberUpdatedState(zoom)
    val latestPan by rememberUpdatedState(panOffset)
    val latestLocked by rememberUpdatedState(isCanvasLocked)
    val latestOnPanZoom by rememberUpdatedState(onPanZoom)
    val latestOnStart by rememberUpdatedState(onStartStroke)
    val latestOnUpdateBatch by rememberUpdatedState(onUpdateStrokeBatch)
    val latestOnFinish by rememberUpdatedState(onFinishStroke)
    val latestOnCancel by rememberUpdatedState(onCancelStroke)
    val latestOnStylusEraseStart by rememberUpdatedState(onStylusEraseStart)
    val latestOnStylusEraseMove by rememberUpdatedState(onStylusEraseMove)
    val latestOnStylusEraseFinish by rememberUpdatedState(onStylusEraseFinish)
    val latestOnTapText by rememberUpdatedState(onTapText)
    val latestOnLockedAttempt by rememberUpdatedState(onLockedAttempt)

    fun screenToWorld(screenPos: Offset): Offset {
        return Offset(
            x = (screenPos.x - latestPan.x) / latestZoom,
            y = (screenPos.y - latestPan.y) / latestZoom
        )
    }

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .semantics { contentDescription = "Interactive pan and draw canvas" }
            .onSizeChanged { onViewportSized(it) }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val firstDown = awaitFirstDown(requireUnconsumed = false)
                    val initialTool = latestTool
                    val locked = latestLocked
                    val isStylusEraser = firstDown.type == PointerType.Eraser

                    if (initialTool == DrawingTool.PAN || locked) {
                        var movedDistance = 0f
                        var lastPos = firstDown.position
                        firstDown.consume()
                        do {
                            val event = awaitPointerEvent()
                            val pressed = event.changes.filter { it.pressed }
                            if (pressed.isNotEmpty()) {
                                if (pressed.size == 1 && pressed.first().id == firstDown.id) {
                                    movedDistance += (pressed.first().position - lastPos).getDistance()
                                    lastPos = pressed.first().position
                                }
                                val zoomChange = event.calculateZoom()
                                val panChange = event.calculatePan()
                                val centroid = event.calculateCentroid(useCurrent = false)
                                if (centroid != Offset.Unspecified && (zoomChange != 1f || panChange != Offset.Zero)) {
                                    latestOnPanZoom(centroid, panChange, zoomChange)
                                }
                                event.changes.forEach { change ->
                                    if (change.positionChanged()) change.consume()
                                }
                            }
                        } while (pressed.isNotEmpty())

                        if (locked && initialTool != DrawingTool.PAN && movedDistance < 16f) {
                            latestOnLockedAttempt()
                        }
                    } else if (isStylusEraser) {
                        latestOnStylusEraseStart(screenToWorld(firstDown.position))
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
                    } else if (initialTool == DrawingTool.TEXT) {
                        var isTransforming = false
                        var movedDistance = 0f
                        var lastPos = firstDown.position
                        firstDown.consume()
                        do {
                            val event = awaitPointerEvent()
                            val pressed = event.changes.filter { it.pressed }
                            if (pressed.size >= 2) {
                                isTransforming = true
                                val zoomChange = event.calculateZoom()
                                val panChange = event.calculatePan()
                                val centroid = event.calculateCentroid(useCurrent = false)
                                if (centroid != Offset.Unspecified && (zoomChange != 1f || panChange != Offset.Zero)) {
                                    latestOnPanZoom(centroid, panChange, zoomChange)
                                }
                                event.changes.forEach { change ->
                                    if (change.positionChanged()) change.consume()
                                }
                            } else if (pressed.size == 1 && !isTransforming) {
                                val change = pressed.first()
                                if (change.id == firstDown.id) {
                                    movedDistance += (change.position - lastPos).getDistance()
                                    lastPos = change.position
                                    if (change.positionChanged()) change.consume()
                                }
                            }
                        } while (pressed.isNotEmpty())

                        if (!isTransforming && movedDistance < 24f) {
                            latestOnTapText(screenToWorld(lastPos))
                        }
                    } else {
                        var isTransforming = false
                        var totalSingleDistance = 0f
                        var lastSinglePos = firstDown.position
                        var strokeStarted = true

                        latestOnStart(screenToWorld(firstDown.position))
                        firstDown.consume()

                        do {
                            val event = awaitPointerEvent()
                            val pressed = event.changes.filter { it.pressed }

                            if (pressed.size >= 2) {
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
                                if (centroid != Offset.Unspecified && (zoomChange != 1f || panChange != Offset.Zero)) {
                                    latestOnPanZoom(centroid, panChange, zoomChange)
                                }
                                event.changes.forEach { change ->
                                    if (change.positionChanged()) change.consume()
                                }
                            } else if (pressed.size == 1 && !isTransforming && strokeStarted) {
                                val change = pressed.first()
                                if (change.id == firstDown.id) {
                                    val pos = change.position
                                    totalSingleDistance += (pos - lastSinglePos).getDistance()
                                    lastSinglePos = pos
                                    val batch = ArrayList<Offset>(change.historical.size + 1)
                                    for (hist in change.historical) {
                                        batch.add(screenToWorld(hist.position))
                                    }
                                    batch.add(screenToWorld(pos))
                                    latestOnUpdateBatch(batch)
                                    if (change.positionChanged()) change.consume()
                                }
                            }
                        } while (pressed.isNotEmpty())

                        if (!isTransforming && strokeStarted) {
                            latestOnFinish()
                        }
                    }
                }
            }
    ) {
        val bgColor = when (canvasStyle) {
            CanvasStyle.PAPER, CanvasStyle.DOT_GRID, CanvasStyle.DRAFT_GRID, CanvasStyle.RULED -> CanvasPaperBg
            CanvasStyle.BLUEPRINT -> CanvasBlueprintBg
            CanvasStyle.DARK_BOARD -> CanvasDarkBg
        }
        drawRect(color = bgColor)

        withTransform({
            translate(left = panOffset.x, top = panOffset.y)
            scale(scaleX = zoom, scaleY = zoom, pivot = Offset.Zero)
        }) {
            val viewLeft = -panOffset.x / zoom
            val viewTop = -panOffset.y / zoom
            val viewRight = (size.width - panOffset.x) / zoom
            val viewBottom = (size.height - panOffset.y) / zoom

            drawWorldGrid(
                canvasStyle = canvasStyle,
                viewLeft = viewLeft,
                viewTop = viewTop,
                viewRight = viewRight,
                viewBottom = viewBottom,
                zoom = zoom
            )

            overlayPhoto?.takeIf { it.isVisible }?.let { photo ->
                val dstX = (-photo.worldWidth / 2f).roundToInt()
                val dstY = (-photo.worldHeight / 2f).roundToInt()
                val dstW = photo.worldWidth.roundToInt().coerceAtLeast(1)
                val dstH = photo.worldHeight.roundToInt().coerceAtLeast(1)
                drawImage(
                    image = photo.imageBitmap,
                    dstOffset = IntOffset(dstX, dstY),
                    dstSize = IntSize(dstW, dstH),
                    alpha = photo.opacity
                )
            }

            if (isDrawingVisible) {
                for (layer in layers) {
                    if (!layer.isVisible) continue
                    for (element in elements) {
                        if (element.layerId == layer.id) {
                            drawElement(element, layer.opacity)
                        }
                    }
                }

                activeElement?.let { el ->
                    val layer = layers.firstOrNull { it.id == el.layerId }
                    if (layer == null || layer.isVisible) {
                        drawElement(el, layer?.opacity ?: 1f)
                    }
                }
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

private fun DrawScope.drawElement(element: DrawingElement, layerOpacity: Float) {
    val baseColor = Color(element.colorArgb)
    when (element) {
        is DrawingElement.InkStroke -> {
            val pts = element.points
            if (pts.isEmpty()) return
            val drawColor = baseColor.copy(alpha = (baseColor.alpha * element.alpha * layerOpacity).coerceIn(0f, 1f))
            val pathEffect = if (element.isDashed) {
                val dash = (element.strokeWidth * 2.2f).coerceAtLeast(10f)
                val gap = (element.strokeWidth * 1.8f).coerceAtLeast(8f)
                PathEffect.dashPathEffect(floatArrayOf(dash, gap), 0f)
            } else null

            if (pts.size == 1) {
                drawCircle(
                    color = drawColor,
                    radius = element.strokeWidth / 2f,
                    center = pts[0]
                )
            } else if (element.isCalligraphy) {
                for (i in 1 until pts.size) {
                    val a = pts[i - 1]
                    val b = pts[i]
                    val dx = abs(b.x - a.x)
                    val dy = abs(b.y - a.y)
                    val ratio = dy / (dx + dy + 0.01f)
                    val nibWidth = element.strokeWidth * (0.55f + 0.95f * ratio)
                    drawLine(
                        color = drawColor,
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
                drawPath(
                    path = path,
                    color = drawColor,
                    style = Stroke(
                        width = element.strokeWidth,
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round,
                        pathEffect = pathEffect
                    )
                )
            }
        }

        is DrawingElement.ShapeElement -> {
            val drawColor = baseColor.copy(alpha = (baseColor.alpha * element.alpha * layerOpacity).coerceIn(0f, 1f))
            val pathEffect = if (element.isDashed) {
                val dash = (element.strokeWidth * 2.2f).coerceAtLeast(10f)
                val gap = (element.strokeWidth * 1.8f).coerceAtLeast(8f)
                PathEffect.dashPathEffect(floatArrayOf(dash, gap), 0f)
            } else null
            val strokeStyle = Stroke(
                width = element.strokeWidth,
                cap = StrokeCap.Round,
                join = StrokeJoin.Round,
                pathEffect = pathEffect
            )

            when (element.shapeType) {
                ShapeType.LINE -> {
                    drawLine(
                        color = drawColor,
                        start = element.start,
                        end = element.end,
                        strokeWidth = element.strokeWidth,
                        cap = StrokeCap.Round,
                        pathEffect = pathEffect
                    )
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
                        color = 0xCC0C0F16.toInt()
                        alpha = (205 * effectiveAlpha).toInt().coerceIn(0, 255)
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
    if (len <= 4f) return
    val angle = atan2(dy, dx)
    val headLen = (strokeWidth * 3.2f).coerceIn(18f, len * 0.42f)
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
