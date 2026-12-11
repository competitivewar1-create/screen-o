package com.example.util

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.util.LruCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.FileProvider
import com.example.model.CanvasLayer
import com.example.model.CanvasStyle
import com.example.model.DrawingElement
import com.example.model.LinePattern
import com.example.model.OverlayPhoto
import com.example.model.PaperSize
import com.example.model.PenStyle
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.tan

object ImageUtils {

    private const val MAX_IMPORT_DIMENSION = 2048

    private val imageCache = object : LruCache<String, Bitmap>(24) {}

    fun getCachedBitmap(path: String): Bitmap? {
        if (path.isBlank()) return null
        imageCache.get(path)?.takeIf { !it.isRecycled }?.let { return it }
        val file = File(path)
        if (!file.exists()) return null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        var sample = 1
        while (max(bounds.outWidth, bounds.outHeight) / sample > 1280) {
            sample *= 2
        }
        val decoded = runCatching {
            BitmapFactory.decodeFile(
                file.absolutePath,
                BitmapFactory.Options().apply {
                    inSampleSize = sample
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                }
            )
        }.getOrNull() ?: return null
        imageCache.put(path, decoded)
        return decoded
    }

    suspend fun loadBitmapFromUri(context: Context, uri: Uri): Bitmap? = withContext(Dispatchers.IO) {
        try {
            val resolver = context.contentResolver
            val boundsOptions = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, boundsOptions)
            }

            if (boundsOptions.outWidth <= 0 || boundsOptions.outHeight <= 0) return@withContext null

            var sampleSize = 1
            val maxSide = max(boundsOptions.outWidth, boundsOptions.outHeight)
            while (maxSide / sampleSize > MAX_IMPORT_DIMENSION) {
                sampleSize *= 2
            }

            val decodeOptions = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val decoded = resolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOptions)
            } ?: return@withContext null

            val rotationDegrees = resolver.openInputStream(uri)?.use { stream ->
                val exif = android.media.ExifInterface(stream)
                when (exif.getAttributeInt(
                    android.media.ExifInterface.TAG_ORIENTATION,
                    android.media.ExifInterface.ORIENTATION_NORMAL
                )) {
                    android.media.ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                    android.media.ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                    android.media.ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                    else -> 0f
                }
            } ?: 0f

            if (rotationDegrees != 0f) {
                val matrix = Matrix().apply { postRotate(rotationDegrees) }
                val rotated = Bitmap.createBitmap(
                    decoded, 0, 0, decoded.width, decoded.height, matrix, true
                )
                if (rotated != decoded) decoded.recycle()
                rotated
            } else {
                decoded
            }
        } catch (_: Exception) {
            null
        }
    }

    fun renderThumbnailBitmap(
        viewportWidth: Int,
        viewportHeight: Int,
        zoom: Float,
        panOffset: Offset,
        canvasStyle: CanvasStyle,
        overlayPhoto: OverlayPhoto?,
        layers: List<CanvasLayer>,
        elements: List<DrawingElement>,
    ): Bitmap {
        val full = renderCanvasToBitmap(
            viewportWidth = viewportWidth,
            viewportHeight = viewportHeight,
            zoom = zoom,
            panOffset = panOffset,
            canvasStyle = canvasStyle,
            overlayPhoto = overlayPhoto,
            layers = layers,
            elements = elements,
            exportFullBounds = elements.isNotEmpty() || overlayPhoto != null,
            transparentBackground = false
        )
        val targetW = 420
        val targetH = ((full.height.toFloat() / full.width.coerceAtLeast(1)) * targetW)
            .toInt()
            .coerceIn(180, 420)
        val scaled = Bitmap.createScaledBitmap(full, targetW, targetH, true)
        if (scaled != full) full.recycle()
        return scaled
    }

    fun renderCanvasToBitmap(
        viewportWidth: Int,
        viewportHeight: Int,
        zoom: Float,
        panOffset: Offset,
        canvasStyle: CanvasStyle,
        overlayPhoto: OverlayPhoto?,
        layers: List<CanvasLayer>,
        elements: List<DrawingElement>,
        exportFullBounds: Boolean = false,
        transparentBackground: Boolean = false,
    ): Bitmap {
        val safeW = viewportWidth.coerceIn(320, 2400)
        val safeH = viewportHeight.coerceIn(320, 2400)
        val layerMap = layers.associateBy { it.id }

        val visibleElements = elements.filter {
            layerMap[it.layerId]?.isVisible != false &&
                !(it is DrawingElement.InkStroke && it.isLaser)
        }
        val visiblePhoto = overlayPhoto?.takeIf { it.isVisible && !transparentBackground }

        val (outWidth, outHeight, renderZoom, renderPan) = if (!exportFullBounds || (visibleElements.isEmpty() && visiblePhoto == null)) {
            Quad(safeW, safeH, zoom, panOffset)
        } else {
            var minX = Float.POSITIVE_INFINITY
            var minY = Float.POSITIVE_INFINITY
            var maxX = Float.NEGATIVE_INFINITY
            var maxY = Float.NEGATIVE_INFINITY

            visiblePhoto?.let { photo ->
                minX = min(minX, -photo.worldWidth / 2f)
                minY = min(minY, -photo.worldHeight / 2f)
                maxX = max(maxX, photo.worldWidth / 2f)
                maxY = max(maxY, photo.worldHeight / 2f)
            }

            for (el in visibleElements) {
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
                        val w = (lines.maxOfOrNull { it.length } ?: 6) * el.fontSizeWorld * 0.65f
                        val h = lines.size * el.fontSizeWorld * 1.3f
                        minX = min(minX, el.position.x - 24f)
                        minY = min(minY, el.position.y - el.fontSizeWorld - 24f)
                        maxX = max(maxX, el.position.x + w + 24f)
                        maxY = max(maxY, el.position.y + h + 24f)
                    }
                    is DrawingElement.StickerElement -> {
                        val half = el.sizeWorld / 2f + 16f
                        minX = min(minX, el.position.x - half)
                        minY = min(minY, el.position.y - half)
                        maxX = max(maxX, el.position.x + half)
                        maxY = max(maxY, el.position.y + half)
                    }
                    is DrawingElement.StickyNoteElement -> {
                        minX = min(minX, el.position.x - 16f)
                        minY = min(minY, el.position.y - 16f)
                        maxX = max(maxX, el.position.x + el.widthWorld + 16f)
                        maxY = max(maxY, el.position.y + el.heightWorld + 16f)
                    }
                    is DrawingElement.ImageElement -> {
                        minX = min(minX, el.position.x - 16f)
                        minY = min(minY, el.position.y - 16f)
                        maxX = max(maxX, el.position.x + el.widthWorld + 16f)
                        maxY = max(maxY, el.position.y + el.heightWorld + 16f)
                    }
                }
            }

            if (!minX.isFinite()) {
                Quad(safeW, safeH, zoom, panOffset)
            } else {
                val margin = 48f
                minX -= margin
                minY -= margin
                maxX += margin
                maxY += margin
                val worldW = (maxX - minX).coerceAtLeast(100f)
                val worldH = (maxY - minY).coerceAtLeast(100f)
                val maxOutput = 2048f
                val scale = min(maxOutput / worldW, maxOutput / worldH).coerceIn(0.5f, 3f)
                val targetW = (worldW * scale).toInt().coerceIn(320, 2048)
                val targetH = (worldH * scale).toInt().coerceIn(320, 2048)
                val offset = Offset(-minX * scale, -minY * scale)
                Quad(targetW, targetH, scale, offset)
            }
        }

        val bitmap = Bitmap.createBitmap(outWidth, outHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        if (!transparentBackground) {
            val bgColor = when (canvasStyle) {
                CanvasStyle.BLUEPRINT -> CanvasBlueprintBg.toArgb()
                CanvasStyle.DARK_BOARD -> CanvasDarkBg.toArgb()
                else -> CanvasPaperBg.toArgb()
            }
            canvas.drawColor(bgColor)
        }

        canvas.save()
        canvas.translate(renderPan.x, renderPan.y)
        canvas.scale(renderZoom, renderZoom)

        if (!transparentBackground) {
            drawWorldGrid(
                canvas = canvas,
                canvasStyle = canvasStyle,
                viewLeft = -renderPan.x / renderZoom,
                viewTop = -renderPan.y / renderZoom,
                viewRight = (outWidth - renderPan.x) / renderZoom,
                viewBottom = (outHeight - renderPan.y) / renderZoom,
                zoom = renderZoom
            )
        }

        visiblePhoto?.let { photo ->
            val destRect = RectF(
                -photo.worldWidth / 2f,
                -photo.worldHeight / 2f,
                photo.worldWidth / 2f,
                photo.worldHeight / 2f
            )
            val photoPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                alpha = (photo.opacity * 255f).toInt().coerceIn(0, 255)
            }
            canvas.drawBitmap(photo.bitmap, null, destRect, photoPaint)
        }

        for (layer in layers) {
            if (!layer.isVisible) continue
            for (element in visibleElements) {
                if (element.layerId == layer.id) {
                    drawElementToAndroidCanvas(canvas, element, layer.opacity)
                }
            }
        }

        canvas.restore()
        return bitmap
    }

    internal fun drawWorldGrid(
        canvas: Canvas,
        canvasStyle: CanvasStyle,
        viewLeft: Float,
        viewTop: Float,
        viewRight: Float,
        viewBottom: Float,
        zoom: Float,
    ) {
        if (canvasStyle == CanvasStyle.PAPER) return

        val baseStep = 48f
        val step = if (zoom < 0.45f) baseStep * 4f else baseStep

        val startX = floor(viewLeft / step) * step
        val endX = ceil(viewRight / step) * step
        val startY = floor(viewTop / step) * step
        val endY = ceil(viewBottom / step) * step

        when (canvasStyle) {
            CanvasStyle.DOT_GRID -> {
                val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = CanvasGridDotLight.toArgb()
                    style = Paint.Style.FILL
                }
                val radius = (2.2f / zoom).coerceIn(1.2f, 4.5f)
                var x = startX
                while (x <= endX) {
                    var y = startY
                    while (y <= endY) {
                        canvas.drawCircle(x, y, radius, paint)
                        y += step
                    }
                    x += step
                }
            }

            CanvasStyle.DRAFT_GRID, CanvasStyle.BLUEPRINT, CanvasStyle.DARK_BOARD -> {
                val (minorColor, majorColor) = when (canvasStyle) {
                    CanvasStyle.BLUEPRINT -> CanvasBlueprintMinor.toArgb() to CanvasBlueprintMajor.toArgb()
                    CanvasStyle.DARK_BOARD -> CanvasDarkMinor.toArgb() to CanvasDarkMajor.toArgb()
                    else -> CanvasGridLineLight.toArgb() to CanvasGridMajorLight.toArgb()
                }
                val minorPaint = Paint().apply {
                    color = minorColor
                    strokeWidth = (1f / zoom).coerceIn(0.6f, 2f)
                }
                val majorPaint = Paint().apply {
                    color = majorColor
                    strokeWidth = (1.6f / zoom).coerceIn(0.9f, 3f)
                }
                val majorInterval = step * 4f

                var x = startX
                while (x <= endX) {
                    val isMajor = abs(x % majorInterval) < 0.5f
                    canvas.drawLine(x, viewTop, x, viewBottom, if (isMajor) majorPaint else minorPaint)
                    x += step
                }
                var y = startY
                while (y <= endY) {
                    val isMajor = abs(y % majorInterval) < 0.5f
                    canvas.drawLine(viewLeft, y, viewRight, y, if (isMajor) majorPaint else minorPaint)
                    y += step
                }
            }

            CanvasStyle.RULED -> {
                val linePaint = Paint().apply {
                    color = CanvasRuledLine.toArgb()
                    strokeWidth = (1.3f / zoom).coerceIn(0.8f, 2.2f)
                }
                val marginPaint = Paint().apply {
                    color = CanvasRuledMargin.toArgb()
                    strokeWidth = (1.8f / zoom).coerceIn(1f, 3f)
                }
                var y = startY
                while (y <= endY) {
                    canvas.drawLine(viewLeft, y, viewRight, y, linePaint)
                    y += step
                }
                val marginX = -320f
                if (marginX in viewLeft..viewRight) {
                    canvas.drawLine(marginX, viewTop, marginX, viewBottom, marginPaint)
                }
            }

            CanvasStyle.CORNELL -> {
                val linePaint = Paint().apply {
                    color = CanvasRuledLine.toArgb()
                    strokeWidth = (1.2f / zoom).coerceIn(0.7f, 2f)
                }
                val cuePaint = Paint().apply {
                    color = CanvasCornellLine.toArgb()
                    strokeWidth = (2.2f / zoom).coerceIn(1.2f, 3.2f)
                }
                var y = startY
                while (y <= endY) {
                    canvas.drawLine(viewLeft, y, viewRight, y, linePaint)
                    y += step
                }
                val cueX = -220f
                if (cueX in viewLeft..viewRight) {
                    canvas.drawLine(cueX, viewTop, cueX, viewBottom, cuePaint)
                }
                val summaryY = 360f
                if (summaryY in viewTop..viewBottom) {
                    canvas.drawLine(viewLeft, summaryY, viewRight, summaryY, cuePaint)
                }
            }

            CanvasStyle.MUSIC_STAFF -> {
                val paint = Paint().apply {
                    color = CanvasMusicLine.toArgb()
                    strokeWidth = (1.2f / zoom).coerceIn(0.7f, 2f)
                }
                val staffGap = 18f
                val groupSpacing = 170f
                val firstGroup = floor(viewTop / groupSpacing) * groupSpacing
                var gy = firstGroup
                while (gy <= viewBottom + groupSpacing) {
                    for (line in 0 until 5) {
                        val ly = gy + line * staffGap
                        canvas.drawLine(viewLeft, ly, viewRight, ly, paint)
                    }
                    gy += groupSpacing
                }
            }

            CanvasStyle.ISOMETRIC -> {
                val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = CanvasIsoLine.toArgb()
                    strokeWidth = (1.1f / zoom).coerceIn(0.7f, 2f)
                }
                val slope = tan(PI / 6.0).toFloat()
                val heightSpan = viewBottom - viewTop
                val span = step * 1.4f
                var x = startX - heightSpan
                while (x <= endX + heightSpan) {
                    canvas.drawLine(x, viewTop, x + heightSpan / slope * 0.5f, viewBottom, paint)
                    canvas.drawLine(x, viewTop, x - heightSpan / slope * 0.5f, viewBottom, paint)
                    x += span
                }
                var y = startY
                while (y <= endY) {
                    canvas.drawLine(viewLeft, y, viewRight, y, paint)
                    y += step
                }
            }

            CanvasStyle.PAPER -> Unit
        }
    }

    internal fun drawElementToAndroidCanvas(canvas: Canvas, element: DrawingElement, layerOpacity: Float) {
        val elementAlpha = when (element) {
            is DrawingElement.InkStroke -> element.alpha
            is DrawingElement.ShapeElement -> element.alpha
            is DrawingElement.TextElement -> element.alpha
            is DrawingElement.StickerElement -> 1f
            is DrawingElement.StickyNoteElement -> 1f
            is DrawingElement.ImageElement -> element.alpha
        } * layerOpacity
        val baseAlpha = ((element.colorArgb ushr 24) * elementAlpha).toInt().coerceIn(0, 255)

        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = element.colorArgb
            alpha = baseAlpha
            style = Paint.Style.STROKE
            strokeWidth = element.strokeWidth
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }

        val linePattern = when (element) {
            is DrawingElement.InkStroke -> element.linePattern
            is DrawingElement.ShapeElement -> element.linePattern
            else -> LinePattern.SOLID
        }
        when (linePattern) {
            LinePattern.SOLID -> Unit
            LinePattern.DASHED -> {
                val dash = (element.strokeWidth * 2.2f).coerceAtLeast(10f)
                val gap = (element.strokeWidth * 1.8f).coerceAtLeast(8f)
                paint.pathEffect = DashPathEffect(floatArrayOf(dash, gap), 0f)
            }
            LinePattern.DOTTED -> {
                val dot = 1f
                val gap = (element.strokeWidth * 2.0f).coerceAtLeast(9f)
                paint.pathEffect = DashPathEffect(floatArrayOf(dot, gap), 0f)
            }
        }

        when (element) {
            is DrawingElement.InkStroke -> {
                val pts = if (element.points.size >= 4) StrokeSmoothing.smoothChaikin(element.points, 1) else element.points
                if (pts.isEmpty()) return
                val resolvedPen = if (element.isCalligraphy) PenStyle.CALLIGRAPHY else element.penStyle
                if (resolvedPen == PenStyle.PENCIL) {
                    paint.alpha = (baseAlpha * 0.72f).toInt().coerceIn(25, 255)
                } else if (resolvedPen == PenStyle.BRUSH) {
                    paint.alpha = (baseAlpha * 0.90f).toInt().coerceIn(30, 255)
                }
                val gradEnd = element.gradientEndColorArgb
                if (gradEnd != null && pts.size >= 2) {
                    val startColor = (baseAlpha shl 24) or (element.colorArgb and 0xFFFFFF)
                    val endColor = (baseAlpha shl 24) or (gradEnd and 0xFFFFFF)
                    paint.shader = LinearGradient(
                        pts.first().x, pts.first().y,
                        pts.last().x, pts.last().y,
                        startColor, endColor,
                        Shader.TileMode.CLAMP
                    )
                }
                if (pts.size == 1) {
                    paint.style = Paint.Style.FILL
                    val r = if (resolvedPen == PenStyle.BRUSH) element.strokeWidth * 0.75f else element.strokeWidth / 2f
                    canvas.drawCircle(pts[0].x, pts[0].y, r, paint)
                } else if (resolvedPen == PenStyle.CALLIGRAPHY || resolvedPen == PenStyle.FOUNTAIN || resolvedPen == PenStyle.BRUSH) {
                    for (i in 1 until pts.size) {
                        val a = pts[i - 1]
                        val b = pts[i]
                        val dx = abs(b.x - a.x)
                        val dy = abs(b.y - a.y)
                        val ratio = dy / (dx + dy + 0.01f)
                        val dist = hypot(dx, dy).coerceIn(1f, 60f)
                        val pressureMul = if (element.pointPressures.isNotEmpty()) {
                            val idx = ((i.toFloat() / pts.size) * element.pointPressures.size)
                                .toInt().coerceIn(0, element.pointPressures.lastIndex)
                            (0.45f + element.pointPressures[idx] * 0.95f).coerceIn(0.4f, 1.85f)
                        } else 1f
                        paint.strokeWidth = when (resolvedPen) {
                            PenStyle.FOUNTAIN -> element.strokeWidth * (1.25f - (dist / 90f) * 0.65f) * pressureMul
                            PenStyle.BRUSH -> {
                                val edgeTaper = if (i < 4 || i > pts.size - 5) 0.72f else 1.42f
                                element.strokeWidth * edgeTaper * (1.15f - (dist / 120f) * 0.35f) * pressureMul
                            }
                            else -> element.strokeWidth * (0.55f + 0.95f * ratio) * pressureMul
                        }
                        canvas.drawLine(a.x, a.y, b.x, b.y, paint)
                    }
                } else {
                    val path = Path().apply {
                        moveTo(pts[0].x, pts[0].y)
                        for (i in 1 until pts.size) {
                            val prev = pts[i - 1]
                            val curr = pts[i]
                            val midX = (prev.x + curr.x) / 2f
                            val midY = (prev.y + curr.y) / 2f
                            quadTo(prev.x, prev.y, midX, midY)
                        }
                        lineTo(pts.last().x, pts.last().y)
                    }
                    canvas.drawPath(path, paint)
                }
            }

            is DrawingElement.ShapeElement -> {
                when (element.shapeType) {
                    ShapeType.LINE, ShapeType.UNDERLINE -> {
                        canvas.drawLine(
                            element.start.x, element.start.y,
                            element.end.x, element.end.y,
                            paint
                        )
                    }
                    ShapeType.CONNECTOR -> {
                        val midX = (element.start.x + element.end.x) / 2f
                        val cPath = Path().apply {
                            moveTo(element.start.x, element.start.y)
                            cubicTo(midX, element.start.y, midX, element.end.y, element.end.x, element.end.y)
                        }
                        canvas.drawPath(cPath, paint)
                        drawArrowHead(canvas, Offset(midX, element.end.y), element.end, element.strokeWidth, paint)
                    }
                    ShapeType.ARROW -> {
                        canvas.drawLine(
                            element.start.x, element.start.y,
                            element.end.x, element.end.y,
                            paint
                        )
                        drawArrowHead(canvas, element.start, element.end, element.strokeWidth, paint)
                    }
                    ShapeType.DOUBLE_ARROW -> {
                        canvas.drawLine(
                            element.start.x, element.start.y,
                            element.end.x, element.end.y,
                            paint
                        )
                        drawArrowHead(canvas, element.start, element.end, element.strokeWidth, paint)
                        drawArrowHead(canvas, element.end, element.start, element.strokeWidth, paint)
                    }
                    ShapeType.RECTANGLE -> {
                        val rect = RectF(
                            min(element.start.x, element.end.x),
                            min(element.start.y, element.end.y),
                            max(element.start.x, element.end.x),
                            max(element.start.y, element.end.y)
                        )
                        if (element.isFilled) {
                            val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                                color = element.colorArgb
                                alpha = (baseAlpha * 0.24f).toInt().coerceIn(0, 255)
                                style = Paint.Style.FILL
                            }
                            canvas.drawRoundRect(rect, 10f, 10f, fillPaint)
                        }
                        canvas.drawRoundRect(rect, 10f, 10f, paint)
                    }
                    ShapeType.OVAL -> {
                        val rect = RectF(
                            min(element.start.x, element.end.x),
                            min(element.start.y, element.end.y),
                            max(element.start.x, element.end.x),
                            max(element.start.y, element.end.y)
                        )
                        if (element.isFilled) {
                            val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                                color = element.colorArgb
                                alpha = (baseAlpha * 0.24f).toInt().coerceIn(0, 255)
                                style = Paint.Style.FILL
                            }
                            canvas.drawOval(rect, fillPaint)
                        }
                        canvas.drawOval(rect, paint)
                    }
                }
            }

            is DrawingElement.TextElement -> {
                val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = element.colorArgb
                    alpha = baseAlpha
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
                        alpha = (210 * elementAlpha).toInt().coerceIn(0, 255)
                        style = Paint.Style.FILL
                    }
                    canvas.drawRoundRect(bgRect, 14f, 14f, bgPaint)
                }
                var y = element.position.y
                for (line in lines) {
                    canvas.drawText(line, element.position.x, y, textPaint)
                    y += element.fontSizeWorld * 1.25f
                }
            }

            is DrawingElement.StickerElement -> {
                val stickerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    textSize = element.sizeWorld
                    textAlign = Paint.Align.CENTER
                    alpha = (255 * layerOpacity).toInt().coerceIn(0, 255)
                }
                canvas.drawText(
                    element.glyph,
                    element.position.x,
                    element.position.y + element.sizeWorld * 0.35f,
                    stickerPaint
                )
            }

            is DrawingElement.StickyNoteElement -> {
                val rect = RectF(
                    element.position.x,
                    element.position.y,
                    element.position.x + element.widthWorld,
                    element.position.y + element.heightWorld
                )
                val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = 0x22000000
                    style = Paint.Style.FILL
                }
                val shadowRect = RectF(rect).apply { offset(4f, 7f) }
                canvas.drawRoundRect(shadowRect, 18f, 18f, shadowPaint)

                val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = element.colorArgb
                    alpha = (255 * layerOpacity).toInt().coerceIn(0, 255)
                    style = Paint.Style.FILL
                }
                canvas.drawRoundRect(rect, 18f, 18f, fillPaint)

                val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = 0x16000000
                    style = Paint.Style.FILL
                }
                canvas.drawRoundRect(
                    RectF(rect.left, rect.top, rect.right, rect.top + 22f),
                    18f,
                    18f,
                    headerPaint
                )

                val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = 0x2A1D1C22
                    style = Paint.Style.STROKE
                    strokeWidth = 2f
                }
                canvas.drawRoundRect(rect, 18f, 18f, borderPaint)

                val tp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = element.textColorArgb
                    alpha = (255 * layerOpacity).toInt().coerceIn(0, 255)
                    textSize = 22f
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
                }
                val innerW = (element.widthWorld - 32f).toInt().coerceAtLeast(48)
                val layout = StaticLayout.Builder
                    .obtain(element.text.ifBlank { "Note" }, 0, element.text.ifBlank { "Note" }.length, tp, innerW)
                    .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                    .setLineSpacing(4f, 1.05f)
                    .build()
                canvas.save()
                canvas.clipRect(rect.left + 12f, rect.top + 28f, rect.right - 12f, rect.bottom - 12f)
                canvas.translate(rect.left + 16f, rect.top + 32f)
                layout.draw(canvas)
                canvas.restore()
            }

            is DrawingElement.ImageElement -> {
                val rect = RectF(
                    element.position.x,
                    element.position.y,
                    element.position.x + element.widthWorld,
                    element.position.y + element.heightWorld
                )
                val bmp = getCachedBitmap(element.localPath)
                if (bmp != null) {
                    val clipPath = Path().apply { addRoundRect(rect, 14f, 14f, Path.Direction.CW) }
                    canvas.save()
                    canvas.clipPath(clipPath)
                    val imgPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                        alpha = (element.alpha * layerOpacity * 255f).toInt().coerceIn(0, 255)
                    }
                    canvas.drawBitmap(bmp, null, rect, imgPaint)
                    canvas.restore()
                } else {
                    val phPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = 0xFFEAE8EE.toInt()
                        style = Paint.Style.FILL
                    }
                    canvas.drawRoundRect(rect, 14f, 14f, phPaint)
                }
                val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = 0x336D5BD0
                    style = Paint.Style.STROKE
                    strokeWidth = 2f
                }
                canvas.drawRoundRect(rect, 14f, 14f, borderPaint)
            }
        }
    }

    private fun drawArrowHead(
        canvas: Canvas,
        from: Offset,
        tip: Offset,
        strokeWidth: Float,
        strokePaint: Paint,
    ) {
        val dx = tip.x - from.x
        val dy = tip.y - from.y
        val len = hypot(dx, dy)
        if (!len.isFinite() || len <= 4f) return
        val angle = atan2(dy, dx)
        val headLen = (strokeWidth * 3.2f).coerceAtLeast(18f).coerceAtMost(len * 0.42f)
        val spread = (28.0 * PI / 180.0).toFloat()
        val x1 = tip.x - headLen * cos(angle - spread)
        val y1 = tip.y - headLen * sin(angle - spread)
        val x2 = tip.x - headLen * cos(angle + spread)
        val y2 = tip.y - headLen * sin(angle + spread)
        val headPaint = Paint(strokePaint).apply { pathEffect = null }
        canvas.drawLine(tip.x, tip.y, x1, y1, headPaint)
        canvas.drawLine(tip.x, tip.y, x2, y2, headPaint)
    }

    suspend fun saveBitmapToGallery(context: Context, bitmap: Bitmap): Boolean =
        withContext(Dispatchers.IO) {
            try {
                val filename = "ScreenInk_${System.currentTimeMillis()}.png"
                val resolver = context.contentResolver
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val values = ContentValues().apply {
                        put(MediaStore.Images.Media.DISPLAY_NAME, filename)
                        put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                        put(
                            MediaStore.Images.Media.RELATIVE_PATH,
                            "${Environment.DIRECTORY_PICTURES}/ScreenInk"
                        )
                        put(MediaStore.Images.Media.IS_PENDING, 1)
                    }
                    val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                        ?: return@withContext false
                    resolver.openOutputStream(uri)?.use { out ->
                        bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                    } ?: return@withContext false
                    values.clear()
                    values.put(MediaStore.Images.Media.IS_PENDING, 0)
                    resolver.update(uri, values, null, null)
                    true
                } else {
                    @Suppress("DEPRECATION")
                    val values = ContentValues().apply {
                        put(MediaStore.Images.Media.DISPLAY_NAME, filename)
                        put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                    }
                    val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                        ?: return@withContext false
                    resolver.openOutputStream(uri)?.use { out ->
                        bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                    } ?: return@withContext false
                    true
                }
            } catch (_: Exception) {
                false
            }
        }

    suspend fun createShareUri(context: Context, bitmap: Bitmap): Uri? =
        withContext(Dispatchers.IO) {
            try {
                val dir = File(context.cacheDir, "drawings").apply { mkdirs() }
                val file = File(dir, "screenink_share_${System.currentTimeMillis()}.png")
                FileOutputStream(file).use { out ->
                    bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                }
                FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    file
                )
            } catch (_: Exception) {
                null
            }
        }

    suspend fun exportCanvasAsPdf(
        context: Context,
        title: String,
        viewportWidth: Int,
        viewportHeight: Int,
        zoom: Float,
        panOffset: Offset,
        canvasStyle: CanvasStyle,
        overlayPhoto: OverlayPhoto?,
        layers: List<CanvasLayer>,
        elements: List<DrawingElement>,
        saveToDownloads: Boolean = true,
    ): PdfExportResult? = withContext(Dispatchers.IO) {
        val rendered = renderCanvasToBitmap(
            viewportWidth = viewportWidth,
            viewportHeight = viewportHeight,
            zoom = zoom,
            panOffset = panOffset,
            canvasStyle = canvasStyle,
            overlayPhoto = overlayPhoto,
            layers = layers,
            elements = elements,
            exportFullBounds = elements.isNotEmpty() || overlayPhoto != null,
            transparentBackground = false
        )
        val pdfDocument = android.graphics.pdf.PdfDocument()
        try {
            val pageW = rendered.width.coerceIn(720, 2048)
            val pageH = rendered.height.coerceIn(720, 2048)
            val pageInfo = android.graphics.pdf.PdfDocument.PageInfo.Builder(pageW, pageH, 1).create()
            val page = pdfDocument.startPage(pageInfo)
            page.canvas.drawBitmap(rendered, 0f, 0f, null)
            pdfDocument.finishPage(page)
            rendered.recycle()

            val safeName = title.replace(Regex("[^A-Za-z0-9._-]"), "_").ifBlank { "ScreenInk_Drawing" }
            val filename = "${safeName}_${System.currentTimeMillis()}.pdf"
            val cacheDir = File(context.cacheDir, "pdfs").apply { mkdirs() }
            val cacheFile = File(cacheDir, filename)
            FileOutputStream(cacheFile).use { out -> pdfDocument.writeTo(out) }

            val shareUri = runCatching {
                FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", cacheFile)
            }.getOrNull()

            var savedToDevice = false
            if (saveToDownloads) {
                savedToDevice = runCatching {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        val values = ContentValues().apply {
                            put(MediaStore.Downloads.DISPLAY_NAME, filename)
                            put(MediaStore.Downloads.MIME_TYPE, "application/pdf")
                            put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/ScreenInk")
                            put(MediaStore.Downloads.IS_PENDING, 1)
                        }
                        val resolver = context.contentResolver
                        val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                        if (uri != null) {
                            resolver.openOutputStream(uri)?.use { out ->
                                cacheFile.inputStream().use { input -> input.copyTo(out) }
                            }
                            values.clear()
                            values.put(MediaStore.Downloads.IS_PENDING, 0)
                            resolver.update(uri, values, null, null)
                            true
                        } else false
                    } else {
                        val outDir = File(context.getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS) ?: context.filesDir, "ScreenInk").apply { mkdirs() }
                        cacheFile.copyTo(File(outDir, filename), overwrite = true)
                        true
                    }
                }.getOrDefault(false)
            }
            PdfExportResult(shareUri = shareUri, savedToDevice = savedToDevice)
        } catch (_: Exception) {
            null
        } finally {
            runCatching { pdfDocument.close() }
        }
    }

    private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)
}
