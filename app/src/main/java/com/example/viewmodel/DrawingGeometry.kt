package com.example.viewmodel

import androidx.compose.ui.geometry.Offset
import com.example.model.DrawingElement
import com.example.model.LassoSelection
import com.example.model.RulerState
import com.example.model.ShapeType
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.round
import kotlin.math.sin

internal object DrawingGeometry {

    const val GRID_SNAP_STEP = 24f

    fun maybeSnap(point: Offset, snap: Boolean): Offset {
        if (!snap) return point
        return Offset(
            x = round(point.x / GRID_SNAP_STEP) * GRID_SNAP_STEP,
            y = round(point.y / GRID_SNAP_STEP) * GRID_SNAP_STEP
        )
    }

    fun snap15Degrees(start: Offset, rawEnd: Offset): Offset {
        val dx = rawEnd.x - start.x
        val dy = rawEnd.y - start.y
        val len = hypot(dx, dy)
        if (len < 4f) return rawEnd
        val angle = atan2(dy, dx)
        val step = (PI / 12.0).toFloat() // 15 degrees
        val snappedAngle = round(angle / step) * step
        return Offset(
            x = start.x + cos(snappedAngle) * len,
            y = start.y + sin(snappedAngle) * len
        )
    }

    fun constrainShapeEnd(
        start: Offset,
        rawEnd: Offset,
        shapeType: ShapeType,
        aspectLocked: Boolean,
        angleSnap15: Boolean = false,
    ): Offset {
        if (shapeType == ShapeType.UNDERLINE) {
            return Offset(rawEnd.x, start.y)
        }
        if (shapeType == ShapeType.LINE || shapeType == ShapeType.ARROW || shapeType == ShapeType.DOUBLE_ARROW) {
            return if (angleSnap15) snap15Degrees(start, rawEnd) else rawEnd
        }
        if (shapeType == ShapeType.CONNECTOR || !aspectLocked) return rawEnd
        val dx = rawEnd.x - start.x
        val dy = rawEnd.y - start.y
        val side = max(abs(dx), abs(dy))
        val sx = if (dx >= 0f) 1f else -1f
        val sy = if (dy >= 0f) 1f else -1f
        return Offset(start.x + sx * side, start.y + sy * side)
    }

    fun projectOntoRulerIfClose(
        point: Offset,
        ruler: RulerState,
        zoom: Float,
    ): Offset {
        if (!ruler.isVisible) return point
        val rad = Math.toRadians(ruler.angleDegrees.toDouble())
        val ux = cos(rad).toFloat()
        val uy = sin(rad).toFloat()
        val nx = -uy
        val ny = ux
        val rulerHalfHeight = 34f / zoom.coerceAtLeast(0.25f)
        val topCenter = Offset(
            x = ruler.centerWorld.x - nx * rulerHalfHeight,
            y = ruler.centerWorld.y - ny * rulerHalfHeight
        )
        val rel = point - topCenter
        val along = rel.x * ux + rel.y * uy
        val perp = abs(rel.x * nx + rel.y * ny)
        val halfLen = ruler.lengthWorld / 2f + 24f
        val snapDist = 26f / zoom.coerceAtLeast(0.25f)
        return if (abs(along) <= halfLen && perp <= snapDist) {
            Offset(topCenter.x + ux * along, topCenter.y + uy * along)
        } else {
            point
        }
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

    fun hitsStickerBounds(
        element: DrawingElement.StickerElement,
        p: Offset,
        threshold: Float,
    ): Boolean {
        val half = element.sizeWorld / 2f + threshold
        return abs(p.x - element.position.x) <= half && abs(p.y - element.position.y) <= half
    }

    fun hitsStickyBounds(
        element: DrawingElement.StickyNoteElement,
        p: Offset,
        threshold: Float,
    ): Boolean {
        return p.x in (element.position.x - threshold)..(element.position.x + element.widthWorld + threshold) &&
            p.y in (element.position.y - threshold)..(element.position.y + element.heightWorld + threshold)
    }

    fun hitsImageBounds(
        element: DrawingElement.ImageElement,
        p: Offset,
        threshold: Float,
    ): Boolean {
        return p.x in (element.position.x - threshold)..(element.position.x + element.widthWorld + threshold) &&
            p.y in (element.position.y - threshold)..(element.position.y + element.heightWorld + threshold)
    }

    fun hitsResizeHandle(element: DrawingElement, p: Offset, threshold: Float): Boolean {
        val handlePos = when (element) {
            is DrawingElement.StickyNoteElement -> Offset(
                element.position.x + element.widthWorld,
                element.position.y + element.heightWorld
            )
            is DrawingElement.ImageElement -> Offset(
                element.position.x + element.widthWorld,
                element.position.y + element.heightWorld
            )
            else -> return false
        }
        return (p - handlePos).getDistance() <= threshold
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
                    ShapeType.LINE, ShapeType.ARROW, ShapeType.DOUBLE_ARROW, ShapeType.UNDERLINE ->
                        distanceToSegment(p, s, e) <= threshold
                    ShapeType.CONNECTOR -> {
                        val midX = (s.x + e.x) / 2f
                        val c1 = Offset(midX, s.y)
                        val c2 = Offset(midX, e.y)
                        var prev = s
                        for (step in 1..12) {
                            val t = step / 12f
                            val omt = 1f - t
                            val pt = Offset(
                                omt * omt * omt * s.x + 3f * omt * omt * t * c1.x + 3f * omt * t * t * c2.x + t * t * t * e.x,
                                omt * omt * omt * s.y + 3f * omt * omt * t * c1.y + 3f * omt * t * t * c2.y + t * t * t * e.y
                            )
                            if (distanceToSegment(p, prev, pt) <= threshold) return true
                            prev = pt
                        }
                        false
                    }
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
            is DrawingElement.StickerElement -> hitsStickerBounds(element, p, threshold)
            is DrawingElement.StickyNoteElement -> hitsStickyBounds(element, p, threshold)
            is DrawingElement.ImageElement -> hitsImageBounds(element, p, threshold)
        }
    }

    fun erasePixelFromElement(
        element: DrawingElement,
        erasePoints: List<Offset>,
        baseRadius: Float,
        nextId: () -> Long,
    ): List<DrawingElement> {
        val threshold = baseRadius + element.strokeWidth / 2f
        if (element !is DrawingElement.InkStroke || element.points.size <= 2) {
            val hit = erasePoints.any { pt -> hitsElement(element, pt, threshold) }
            return if (hit) emptyList() else listOf(element)
        }
        val pts = element.points
        var anyErased = false
        val survivingSegments = mutableListOf<List<Offset>>()
        var currentRun = mutableListOf<Offset>()
        for (i in pts.indices) {
            val pt = pts[i]
            val vertexHit = erasePoints.any { ePt -> (pt - ePt).getDistance() <= threshold }
            val segmentHitFromPrev = i > 0 && erasePoints.any { ePt ->
                distanceToSegment(ePt, pts[i - 1], pt) <= threshold
            }
            if (vertexHit) {
                anyErased = true
                if (currentRun.size >= 2) {
                    survivingSegments.add(currentRun)
                }
                currentRun = mutableListOf()
            } else if (segmentHitFromPrev) {
                anyErased = true
                if (currentRun.size >= 2) {
                    survivingSegments.add(currentRun)
                }
                currentRun = mutableListOf(pt)
            } else {
                currentRun.add(pt)
            }
        }
        if (currentRun.size >= 2) {
            survivingSegments.add(currentRun)
        }
        if (!anyErased) return listOf(element)
        if (survivingSegments.isEmpty()) return emptyList()
        return survivingSegments.mapIndexed { idx, seg ->
            if (idx == 0) {
                element.copy(points = seg)
            } else {
                element.copy(id = nextId(), points = seg)
            }
        }
    }

    fun elementCenter(element: DrawingElement): Offset {
        return when (element) {
            is DrawingElement.InkStroke -> {
                if (element.points.isEmpty()) Offset.Zero
                else Offset(
                    x = element.points.map { it.x }.average().toFloat(),
                    y = element.points.map { it.y }.average().toFloat()
                )
            }
            is DrawingElement.ShapeElement -> Offset(
                (element.start.x + element.end.x) / 2f,
                (element.start.y + element.end.y) / 2f
            )
            is DrawingElement.TextElement -> element.position
            is DrawingElement.StickerElement -> element.position
            is DrawingElement.StickyNoteElement -> Offset(
                element.position.x + element.widthWorld / 2f,
                element.position.y + element.heightWorld / 2f
            )
            is DrawingElement.ImageElement -> Offset(
                element.position.x + element.widthWorld / 2f,
                element.position.y + element.heightWorld / 2f
            )
        }
    }

    fun elementBounds(element: DrawingElement): FloatArray {
        val pad = element.strokeWidth / 2f + 8f
        return when (element) {
            is DrawingElement.InkStroke -> {
                var minX = Float.POSITIVE_INFINITY
                var minY = Float.POSITIVE_INFINITY
                var maxX = Float.NEGATIVE_INFINITY
                var maxY = Float.NEGATIVE_INFINITY
                for (pt in element.points) {
                    minX = min(minX, pt.x - pad)
                    minY = min(minY, pt.y - pad)
                    maxX = max(maxX, pt.x + pad)
                    maxY = max(maxY, pt.y + pad)
                }
                if (!minX.isFinite()) floatArrayOf(0f, 0f, 0f, 0f)
                else floatArrayOf(minX, minY, maxX, maxY)
            }
            is DrawingElement.ShapeElement -> floatArrayOf(
                min(element.start.x, element.end.x) - pad,
                min(element.start.y, element.end.y) - pad,
                max(element.start.x, element.end.x) + pad,
                max(element.start.y, element.end.y) + pad
            )
            is DrawingElement.TextElement -> {
                val lines = element.text.lines()
                val estW = (lines.maxOfOrNull { it.length } ?: 4) * element.fontSizeWorld * 0.65f
                val estH = lines.size * element.fontSizeWorld * 1.25f
                floatArrayOf(
                    element.position.x - 16f,
                    element.position.y - element.fontSizeWorld - 12f,
                    element.position.x + estW + 16f,
                    element.position.y + estH
                )
            }
            is DrawingElement.StickerElement -> {
                val half = element.sizeWorld / 2f + 12f
                floatArrayOf(
                    element.position.x - half,
                    element.position.y - half,
                    element.position.x + half,
                    element.position.y + half
                )
            }
            is DrawingElement.StickyNoteElement -> floatArrayOf(
                element.position.x - 10f,
                element.position.y - 10f,
                element.position.x + element.widthWorld + 10f,
                element.position.y + element.heightWorld + 10f
            )
            is DrawingElement.ImageElement -> floatArrayOf(
                element.position.x - 8f,
                element.position.y - 8f,
                element.position.x + element.widthWorld + 8f,
                element.position.y + element.heightWorld + 8f
            )
        }
    }

    fun pointInPolygon(point: Offset, polygon: List<Offset>): Boolean {
        if (polygon.size < 3) return false
        var inside = false
        var j = polygon.lastIndex
        for (i in polygon.indices) {
            val pi = polygon[i]
            val pj = polygon[j]
            val intersect = ((pi.y > point.y) != (pj.y > point.y)) &&
                (point.x < (pj.x - pi.x) * (point.y - pi.y) / ((pj.y - pi.y).takeIf { abs(it) > 1e-4f } ?: 1e-4f) + pi.x)
            if (intersect) inside = !inside
            j = i
        }
        return inside
    }

    fun selectByLasso(
        elements: List<DrawingElement>,
        unlockedVisibleLayerIds: Set<Long>,
        polygon: List<Offset>,
    ): LassoSelection? {
        if (polygon.size < 3) return null
        val selected = elements.filter { el ->
            el.layerId in unlockedVisibleLayerIds && when (el) {
                is DrawingElement.InkStroke -> el.points.any { pointInPolygon(it, polygon) }
                else -> pointInPolygon(elementCenter(el), polygon)
            }
        }
        if (selected.isEmpty()) return null
        return computeSelectionBounds(selected)
    }

    fun computeSelectionBounds(selected: List<DrawingElement>): LassoSelection? {
        if (selected.isEmpty()) return null
        var minX = Float.POSITIVE_INFINITY
        var minY = Float.POSITIVE_INFINITY
        var maxX = Float.NEGATIVE_INFINITY
        var maxY = Float.NEGATIVE_INFINITY
        for (el in selected) {
            val b = elementBounds(el)
            minX = min(minX, b[0])
            minY = min(minY, b[1])
            maxX = max(maxX, b[2])
            maxY = max(maxY, b[3])
        }
        return LassoSelection(
            selectedIds = selected.map { it.id }.toSet(),
            minX = minX,
            minY = minY,
            maxX = maxX,
            maxY = maxY
        )
    }

    fun translateElement(element: DrawingElement, delta: Offset): DrawingElement {
        return when (element) {
            is DrawingElement.InkStroke -> element.copy(points = element.points.map { it + delta })
            is DrawingElement.ShapeElement -> element.copy(start = element.start + delta, end = element.end + delta)
            is DrawingElement.TextElement -> element.copy(position = element.position + delta)
            is DrawingElement.StickerElement -> element.copy(position = element.position + delta)
            is DrawingElement.StickyNoteElement -> element.copy(position = element.position + delta)
            is DrawingElement.ImageElement -> element.copy(position = element.position + delta)
        }
    }

    fun resizeElement(element: DrawingElement, delta: Offset): DrawingElement {
        return when (element) {
            is DrawingElement.StickyNoteElement -> element.copy(
                widthWorld = (element.widthWorld + delta.x).coerceIn(140f, 720f),
                heightWorld = (element.heightWorld + delta.y).coerceIn(110f, 640f)
            )
            is DrawingElement.ImageElement -> {
                val aspect = (element.heightWorld / element.widthWorld.coerceAtLeast(1f)).coerceIn(0.25f, 4f)
                val newW = (element.widthWorld + delta.x).coerceIn(120f, 1600f)
                element.copy(
                    widthWorld = newW,
                    heightWorld = (newW * aspect).coerceIn(80f, 1600f)
                )
            }
            else -> element
        }
    }

    fun cloneElementWithNewId(
        element: DrawingElement,
        newId: Long,
        delta: Offset = Offset(28f, 28f),
    ): DrawingElement {
        val moved = translateElement(element, delta)
        return when (moved) {
            is DrawingElement.InkStroke -> moved.copy(id = newId)
            is DrawingElement.ShapeElement -> moved.copy(id = newId)
            is DrawingElement.TextElement -> moved.copy(id = newId)
            is DrawingElement.StickerElement -> moved.copy(id = newId)
            is DrawingElement.StickyNoteElement -> moved.copy(id = newId)
            is DrawingElement.ImageElement -> moved.copy(id = newId)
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
