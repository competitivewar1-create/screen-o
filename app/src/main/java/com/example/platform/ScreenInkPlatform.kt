package com.example.platform

import androidx.compose.ui.geometry.Offset
import com.example.model.ShapeType
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

data class FeatureFlags(
    val strokeSmoothingEnabled: Boolean = true,
    val pressureSensitivityEnabled: Boolean = true,
    val autoShapeRecognitionEnabled: Boolean = true,
    val gradientInkEnabled: Boolean = true,
    val penBoxToolbarEnabled: Boolean = true,
    val autoVersionHistoryEnabled: Boolean = true,
)

data class RecognizedShapeCandidate(
    val shapeType: ShapeType,
    val start: Offset,
    val end: Offset,
    val confidence: Float,
    val label: String,
)

object ShapeRecognitionEngine {

    /**
     * Classifies freehand ink points into straight Line, Arrow, Oval/Circle, or Rectangle.
     */
    fun recognizeDrawnShape(points: List<Offset>): RecognizedShapeCandidate? {
        if (points.size < 6) return null
        val first = points.first()
        val last = points.last()

        val minX = points.minOf { it.x }
        val maxX = points.maxOf { it.x }
        val minY = points.minOf { it.y }
        val maxY = points.maxOf { it.y }
        val w = maxX - minX
        val h = maxY - minY
        val diag = hypot(w, h)
        if (diag < 28f) return null

        var pathLen = 0f
        for (i in 1 until points.size) {
            pathLen += (points[i] - points[i - 1]).getDistance()
        }
        val endDist = (last - first).getDistance()

        // 1. Check Straight Line: path length close to endpoint distance
        if (endDist > diag * 0.72f && pathLen <= endDist * 1.16f) {
            return RecognizedShapeCandidate(
                shapeType = ShapeType.LINE,
                start = first,
                end = last,
                confidence = (endDist / max(1f, pathLen)).coerceIn(0.7f, 0.99f),
                label = "Straight Line"
            )
        }

        // 2. Check Closed Shape (Circle / Oval vs Rectangle)
        val isClosed = endDist <= diag * 0.36f && pathLen > diag * 1.6f
        if (isClosed) {
            val cx = (minX + maxX) / 2f
            val cy = (minY + maxY) / 2f
            val rx = (w / 2f).coerceAtLeast(10f)
            val ry = (h / 2f).coerceAtLeast(10f)

            val radialErrors = points.map { pt ->
                val norm = hypot((pt.x - cx) / rx, (pt.y - cy) / ry)
                abs(norm - 1f)
            }
            val meanRadialErr = radialErrors.average().toFloat()

            val rectEdgeErrors = points.map { pt ->
                val dxEdge = min(abs(pt.x - minX), abs(pt.x - maxX)) / max(1f, w)
                val dyEdge = min(abs(pt.y - minY), abs(pt.y - maxY)) / max(1f, h)
                min(dxEdge, dyEdge)
            }
            val meanRectErr = rectEdgeErrors.average().toFloat()

            return if (meanRadialErr <= meanRectErr && meanRadialErr < 0.24f) {
                val isCircle = abs(w - h) <= max(w, h) * 0.22f
                val side = max(w, h)
                val start = if (isCircle) Offset(cx - side / 2f, cy - side / 2f) else Offset(minX, minY)
                val end = if (isCircle) Offset(cx + side / 2f, cy + side / 2f) else Offset(maxX, maxY)
                RecognizedShapeCandidate(
                    shapeType = ShapeType.OVAL,
                    start = start,
                    end = end,
                    confidence = (1f - meanRadialErr).coerceIn(0.65f, 0.96f),
                    label = if (isCircle) "Circle" else "Oval"
                )
            } else if (meanRectErr < 0.16f) {
                RecognizedShapeCandidate(
                    shapeType = ShapeType.RECTANGLE,
                    start = Offset(minX, minY),
                    end = Offset(maxX, maxY),
                    confidence = (1f - meanRectErr).coerceIn(0.65f, 0.95f),
                    label = "Rectangle"
                )
            } else {
                null
            }
        }

        // 3. Check Arrow heuristic (significant first->final shaft followed by short return stroke head)
        val splitIdx = (points.size * 0.68f).toInt().coerceIn(2, points.lastIndex - 1)
        val tip = points[splitIdx]
        val shaftLen = (tip - first).getDistance()
        if (shaftLen > diag * 0.60f && (last - tip).getDistance() < shaftLen * 0.45f) {
            return RecognizedShapeCandidate(
                shapeType = ShapeType.ARROW,
                start = first,
                end = tip,
                confidence = 0.78f,
                label = "Arrow"
            )
        }

        return null
    }
}
