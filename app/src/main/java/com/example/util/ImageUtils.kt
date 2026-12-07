package com.example.util

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.FileProvider
import com.example.model.CanvasStyle
import com.example.model.DrawingElement
import com.example.model.HandwritingInkStyle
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
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

object ImageUtils {

    private const val MAX_IMPORT_DIMENSION = 2048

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

    fun renderCanvasToBitmap(
        viewportWidth: Int,
        viewportHeight: Int,
        zoom: Float,
        panOffset: Offset,
        canvasStyle: CanvasStyle,
        overlayPhoto: OverlayPhoto?,
        elements: List<DrawingElement>,
        exportFullBounds: Boolean = false,
    ): Bitmap {
        val safeW = viewportWidth.coerceIn(320, 2400)
        val safeH = viewportHeight.coerceIn(320, 2400)

        val (outWidth, outHeight, renderZoom, renderPan) = if (!exportFullBounds || (elements.isEmpty() && overlayPhoto == null)) {
            Quad(safeW, safeH, zoom, panOffset)
        } else {
            var minX = Float.POSITIVE_INFINITY
            var minY = Float.POSITIVE_INFINITY
            var maxX = Float.NEGATIVE_INFINITY
            var maxY = Float.NEGATIVE_INFINITY

            overlayPhoto?.let { photo ->
                minX = min(minX, -photo.worldWidth / 2f)
                minY = min(minY, -photo.worldHeight / 2f)
                maxX = max(maxX, photo.worldWidth / 2f)
                maxY = max(maxY, photo.worldHeight / 2f)
            }

            for (el in elements) {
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
                        minX = min(minX, el.position.x - 16f)
                        minY = min(minY, el.position.y - el.fontSizeWorld - 16f)
                        maxX = max(maxX, el.position.x + w + 16f)
                        maxY = max(maxY, el.position.y + h + 16f)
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

        val bgColor = when (canvasStyle) {
            CanvasStyle.PAPER, CanvasStyle.DOT_GRID, CanvasStyle.DRAFT_GRID -> CanvasPaperBg.toArgb()
            CanvasStyle.BLUEPRINT -> CanvasBlueprintBg.toArgb()
            CanvasStyle.DARK_BOARD -> CanvasDarkBg.toArgb()
        }
        canvas.drawColor(bgColor)

        canvas.save()
        canvas.translate(renderPan.x, renderPan.y)
        canvas.scale(renderZoom, renderZoom)

        drawWorldGrid(
            canvas = canvas,
            canvasStyle = canvasStyle,
            viewLeft = -renderPan.x / renderZoom,
            viewTop = -renderPan.y / renderZoom,
            viewRight = (outWidth - renderPan.x) / renderZoom,
            viewBottom = (outHeight - renderPan.y) / renderZoom,
            zoom = renderZoom
        )

        overlayPhoto?.let { photo ->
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

        for (element in elements) {
            drawElementToAndroidCanvas(canvas, element)
        }

        canvas.restore()
        return bitmap
    }

    private fun drawWorldGrid(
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

            CanvasStyle.PAPER -> Unit
        }
    }

    private fun drawElementToAndroidCanvas(canvas: Canvas, element: DrawingElement) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = element.colorArgb
            alpha = ((element.colorArgb ushr 24) * when (element) {
                is DrawingElement.InkStroke -> element.alpha
                is DrawingElement.ShapeElement -> element.alpha
                is DrawingElement.TextElement -> 1f
            }).toInt().coerceIn(0, 255)
            style = Paint.Style.STROKE
            strokeWidth = element.strokeWidth
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }

        when (element) {
            is DrawingElement.InkStroke -> {
                val pts = element.points
                if (pts.isEmpty()) return
                if (pts.size == 1) {
                    paint.style = Paint.Style.FILL
                    canvas.drawCircle(pts[0].x, pts[0].y, element.strokeWidth / 2f, paint)
                } else if (element.inkStyle == HandwritingInkStyle.FOUNTAIN_NIB) {
                    for (i in 1 until pts.size) {
                        val a = pts[i - 1]
                        val b = pts[i]
                        val dx = abs(b.x - a.x)
                        val dy = abs(b.y - a.y)
                        val ratio = (dy / (dx + dy + 0.01f))
                        paint.strokeWidth = element.strokeWidth * (0.65f + 0.85f * ratio)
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
                    ShapeType.LINE -> {
                        canvas.drawLine(
                            element.start.x, element.start.y,
                            element.end.x, element.end.y,
                            paint
                        )
                    }
                    ShapeType.ARROW -> {
                        canvas.drawLine(
                            element.start.x, element.start.y,
                            element.end.x, element.end.y,
                            paint
                        )
                        val dx = element.end.x - element.start.x
                        val dy = element.end.y - element.start.y
                        val len = kotlin.math.hypot(dx, dy)
                        if (len > 4f) {
                            val angle = atan2(dy, dx)
                            val headLen = (element.strokeWidth * 3.2f).coerceIn(18f, len * 0.45f)
                            val spread = (28.0 * PI / 180.0).toFloat()
                            val x1 = element.end.x - headLen * cos(angle - spread)
                            val y1 = element.end.y - headLen * sin(angle - spread)
                            val x2 = element.end.x - headLen * cos(angle + spread)
                            val y2 = element.end.y - headLen * sin(angle + spread)
                            canvas.drawLine(element.end.x, element.end.y, x1, y1, paint)
                            canvas.drawLine(element.end.x, element.end.y, x2, y2, paint)
                        }
                    }
                    ShapeType.RECTANGLE -> {
                        val rect = RectF(
                            min(element.start.x, element.end.x),
                            min(element.start.y, element.end.y),
                            max(element.start.x, element.end.x),
                            max(element.start.y, element.end.y)
                        )
                        canvas.drawRoundRect(rect, 8f, 8f, paint)
                    }
                    ShapeType.OVAL -> {
                        val rect = RectF(
                            min(element.start.x, element.end.x),
                            min(element.start.y, element.end.y),
                            max(element.start.x, element.end.x),
                            max(element.start.y, element.end.y)
                        )
                        canvas.drawOval(rect, paint)
                    }
                }
            }

            is DrawingElement.TextElement -> {
                val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = element.colorArgb
                    textSize = element.fontSizeWorld
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                }
                var y = element.position.y
                for (line in element.text.lines()) {
                    canvas.drawText(line, element.position.x, y, textPaint)
                    y += element.fontSizeWorld * 1.25f
                }
            }
        }
    }

    suspend fun saveBitmapToGallery(context: Context, bitmap: Bitmap): Boolean =
        withContext(Dispatchers.IO) {
            try {
                val filename = "PanDraw_${System.currentTimeMillis()}.png"
                val resolver = context.contentResolver
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val values = ContentValues().apply {
                        put(MediaStore.Images.Media.DISPLAY_NAME, filename)
                        put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                        put(
                            MediaStore.Images.Media.RELATIVE_PATH,
                            "${Environment.DIRECTORY_PICTURES}/PanDraw"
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
                val file = File(dir, "pandraw_share_${System.currentTimeMillis()}.png")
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

    private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)
}
