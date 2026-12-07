package com.example.viewmodel

import androidx.compose.ui.geometry.Offset
import com.example.model.DrawingElement
import com.example.model.ShapeType
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.round

internal object DrawingGeometry {

    const val GRID_SNAP_STEP = 24f

    fun maybeSnap(point: Offset, snap: Boolean): Offset {
        if (!snap) return point
        return Offset(
            x = round(point.x / GRID_SNAP_STEP) * GRID_SNAP_STEP,
            y = round(point.y / GRID_SNAP_STEP) * GRID_SNAP_STEP
        )
    }

    fun constrainShapeEnd(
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

    fun hitsTextBounds(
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

    fun hitsElement(element: DrawingElement, p: Offset, threshold: Float): Boolean {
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
                        abs(d - 1f) * min(rx, ry) <= threshold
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
}
