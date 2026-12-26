package com.example.util

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.example.model.CanvasLayer
import com.example.model.CanvasStyle
import com.example.model.DrawingElement
import com.example.model.LinePattern
import com.example.model.PaperSize
import com.example.model.ShapeType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

data class SvgExportResult(
    val svgContent: String,
    val shareUri: Uri?,
    val savedToDownloads: Boolean,
    val fileName: String,
)

object SvgExporter {

    fun generateSvgDocument(
        title: String,
        canvasStyle: CanvasStyle,
        paperSize: PaperSize,
        layers: List<CanvasLayer>,
        elements: List<DrawingElement>,
    ): String {
        val visibleLayers = layers.filter { it.isVisible }.associateBy { it.id }
        val exportElements = elements.filter {
            (visibleLayers.isEmpty() || visibleLayers.containsKey(it.layerId)) &&
                !(it is DrawingElement.InkStroke && it.isLaser)
        }

        var minX = Float.POSITIVE_INFINITY
        var minY = Float.POSITIVE_INFINITY
        var maxX = Float.NEGATIVE_INFINITY
        var maxY = Float.NEGATIVE_INFINITY

        for (el in exportElements) {
            val pad = el.strokeWidth + 16f
            when (el) {
                is DrawingElement.InkStroke -> el.points.forEach { pt ->
                    minX = min(minX, pt.x - pad)
                    minY = min(minY, pt.y - pad)
                    maxX = max(maxX, pt.x + pad)
                    maxY = max(maxY, pt.y + pad)
                }
                is DrawingElement.ShapeElement -> {
                    minX = min(minX, min(el.start.x, el.end.x) - pad)
                    minY = min(minY, min(el.start.y, el.end.y) - pad)
                    maxX = max(maxX, max(el.start.x, el.end.x) + pad)
                    maxY = max(maxY, max(el.start.y, el.end.y) + pad)
                }
                is DrawingElement.TextElement -> {
                    val w = (el.text.lines().maxOfOrNull { it.length } ?: 4) * el.fontSizeWorld * 0.65f
                    val h = el.text.lines().size * el.fontSizeWorld * 1.3f
                    minX = min(minX, el.position.x - 16f)
                    minY = min(minY, el.position.y - el.fontSizeWorld - 16f)
                    maxX = max(maxX, el.position.x + w + 16f)
                    maxY = max(maxY, el.position.y + h + 16f)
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
            minX = -540f
            minY = -720f
            maxX = 540f
            maxY = 720f
        } else {
            minX -= 40f
            minY -= 40f
            maxX += 40f
            maxY += 40f
        }

        val viewW = (maxX - minX).coerceAtLeast(320f)
        val viewH = if (paperSize != PaperSize.INFINITE && paperSize.ratioWidth > 0f) {
            max(maxY - minY, viewW * (paperSize.ratioHeight / paperSize.ratioWidth))
        } else {
            (maxY - minY).coerceAtLeast(320f)
        }

        val bgHex = when (canvasStyle) {
            CanvasStyle.BLUEPRINT -> "#10325E"
            CanvasStyle.DARK_BOARD -> "#111A24"
            else -> "#FFFDF8"
        }

        val defs = StringBuilder()
        val body = StringBuilder()
        var gradientIdx = 0

        for (el in exportElements) {
            val layerAlpha = visibleLayers[el.layerId]?.opacity ?: 1f
            when (el) {
                is DrawingElement.InkStroke -> {
                    if (el.points.isEmpty()) continue
                    val hex = argbToHexRgb(el.colorArgb)
                    val opacity = ((el.alpha * layerAlpha).coerceIn(0f, 1f))
                    val dashAttr = dashSvgAttr(el.linePattern, el.strokeWidth)
                    if (el.points.size == 1) {
                        val p = el.points.first()
                        body.appendLine(
                            """  <circle cx="${fmt(p.x)}" cy="${fmt(p.y)}" r="${fmt(el.strokeWidth / 2f)}" fill="$hex" fill-opacity="${fmt(opacity)}" />"""
                        )
                    } else {
                        val strokePaintRef = if (el.gradientEndColorArgb != null) {
                            val gid = "grad_${gradientIdx++}"
                            val endHex = argbToHexRgb(el.gradientEndColorArgb)
                            defs.appendLine(
                                """    <linearGradient id="$gid" x1="0%" y1="0%" x2="100%" y2="100%">
      <stop offset="0%" stop-color="$hex"/>
      <stop offset="100%" stop-color="$endHex"/>
    </linearGradient>"""
                            )
                            "url(#$gid)"
                        } else {
                            hex
                        }
                        val d = buildString {
                            append("M ${fmt(el.points[0].x)} ${fmt(el.points[0].y)}")
                            for (i in 1 until el.points.size) {
                                val prev = el.points[i - 1]
                                val curr = el.points[i]
                                val midX = (prev.x + curr.x) / 2f
                                val midY = (prev.y + curr.y) / 2f
                                append(" Q ${fmt(prev.x)} ${fmt(prev.y)} ${fmt(midX)} ${fmt(midY)}")
                            }
                            append(" L ${fmt(el.points.last().x)} ${fmt(el.points.last().y)}")
                        }
                        body.appendLine(
                            """  <path d="$d" fill="none" stroke="$strokePaintRef" stroke-width="${fmt(el.strokeWidth)}" stroke-linecap="round" stroke-linejoin="round" stroke-opacity="${fmt(opacity)}" $dashAttr/>"""
                        )
                    }
                }

                is DrawingElement.ShapeElement -> {
                    val hex = argbToHexRgb(el.colorArgb)
                    val opacity = (el.alpha * layerAlpha).coerceIn(0f, 1f)
                    val dashAttr = dashSvgAttr(el.linePattern, el.strokeWidth)
                    val fillStr = if (el.isFilled) hex else "none"
                    val fillOp = if (el.isFilled) fmt(opacity * 0.24f) else "0"
                    when (el.shapeType) {
                        ShapeType.LINE, ShapeType.UNDERLINE -> {
                            body.appendLine(
                                """  <line x1="${fmt(el.start.x)}" y1="${fmt(el.start.y)}" x2="${fmt(el.end.x)}" y2="${fmt(el.end.y)}" stroke="$hex" stroke-width="${fmt(el.strokeWidth)}" stroke-linecap="round" stroke-opacity="${fmt(opacity)}" $dashAttr/>"""
                            )
                        }
                        ShapeType.CONNECTOR -> {
                            val midX = (el.start.x + el.end.x) / 2f
                            body.appendLine(
                                """  <path d="M ${fmt(el.start.x)} ${fmt(el.start.y)} C ${fmt(midX)} ${fmt(el.start.y)}, ${fmt(midX)} ${fmt(el.end.y)}, ${fmt(el.end.x)} ${fmt(el.end.y)}" fill="none" stroke="$hex" stroke-width="${fmt(el.strokeWidth)}" stroke-linecap="round" stroke-opacity="${fmt(opacity)}" $dashAttr/>"""
                            )
                            appendArrowHeadSvg(body, midX, el.end.y, el.end.x, el.end.y, hex, el.strokeWidth, opacity)
                        }
                        ShapeType.ARROW, ShapeType.DOUBLE_ARROW -> {
                            body.appendLine(
                                """  <line x1="${fmt(el.start.x)}" y1="${fmt(el.start.y)}" x2="${fmt(el.end.x)}" y2="${fmt(el.end.y)}" stroke="$hex" stroke-width="${fmt(el.strokeWidth)}" stroke-linecap="round" stroke-opacity="${fmt(opacity)}" $dashAttr/>"""
                            )
                            appendArrowHeadSvg(body, el.start.x, el.start.y, el.end.x, el.end.y, hex, el.strokeWidth, opacity)
                            if (el.shapeType == ShapeType.DOUBLE_ARROW) {
                                appendArrowHeadSvg(body, el.end.x, el.end.y, el.start.x, el.start.y, hex, el.strokeWidth, opacity)
                            }
                        }
                        ShapeType.RECTANGLE -> {
                            val x = min(el.start.x, el.end.x)
                            val y = min(el.start.y, el.end.y)
                            val w = abs(el.end.x - el.start.x)
                            val h = abs(el.end.y - el.start.y)
                            body.appendLine(
                                """  <rect x="${fmt(x)}" y="${fmt(y)}" width="${fmt(w)}" height="${fmt(h)}" rx="10" fill="$fillStr" fill-opacity="$fillOp" stroke="$hex" stroke-width="${fmt(el.strokeWidth)}" stroke-opacity="${fmt(opacity)}" $dashAttr/>"""
                            )
                        }
                        ShapeType.OVAL -> {
                            val cx = (el.start.x + el.end.x) / 2f
                            val cy = (el.start.y + el.end.y) / 2f
                            val rx = abs(el.end.x - el.start.x) / 2f
                            val ry = abs(el.end.y - el.start.y) / 2f
                            body.appendLine(
                                """  <ellipse cx="${fmt(cx)}" cy="${fmt(cy)}" rx="${fmt(rx)}" ry="${fmt(ry)}" fill="$fillStr" fill-opacity="$fillOp" stroke="$hex" stroke-width="${fmt(el.strokeWidth)}" stroke-opacity="${fmt(opacity)}" $dashAttr/>"""
                            )
                        }
                    }
                }

                is DrawingElement.TextElement -> {
                    val hex = argbToHexRgb(el.colorArgb)
                    val opacity = (el.alpha * layerAlpha).coerceIn(0f, 1f)
                    val lines = el.text.lines()
                    var curY = el.position.y
                    for (line in lines) {
                        val escaped = escapeXml(line)
                        body.appendLine(
                            """  <text x="${fmt(el.position.x)}" y="${fmt(curY)}" fill="$hex" fill-opacity="${fmt(opacity)}" font-family="sans-serif" font-weight="bold" font-size="${fmt(el.fontSizeWorld)}">$escaped</text>"""
                        )
                        curY += el.fontSizeWorld * 1.25f
                    }
                }

                is DrawingElement.StickerElement -> {
                    body.appendLine(
                        """  <text x="${fmt(el.position.x)}" y="${fmt(el.position.y + el.sizeWorld * 0.35f)}" text-anchor="middle" font-size="${fmt(el.sizeWorld)}">${escapeXml(el.glyph)}</text>"""
                    )
                }

                is DrawingElement.StickyNoteElement -> {
                    val bg = argbToHexRgb(el.colorArgb)
                    val fg = argbToHexRgb(el.textColorArgb)
                    body.appendLine(
                        """  <rect x="${fmt(el.position.x)}" y="${fmt(el.position.y)}" width="${fmt(el.widthWorld)}" height="${fmt(el.heightWorld)}" rx="14" fill="$bg" fill-opacity="${fmt(layerAlpha)}" stroke="#D6D3CE" stroke-width="2" />"""
                    )
                    var curY = el.position.y + 36f
                    for (line in el.text.lines().take(6)) {
                        body.appendLine(
                            """  <text x="${fmt(el.position.x + 18f)}" y="${fmt(curY)}" fill="$fg" font-family="sans-serif" font-size="20">${escapeXml(line)}</text>"""
                        )
                        curY += 26f
                    }
                }

                is DrawingElement.ImageElement -> {
                    body.appendLine(
                        """  <rect x="${fmt(el.position.x)}" y="${fmt(el.position.y)}" width="${fmt(el.widthWorld)}" height="${fmt(el.heightWorld)}" rx="12" fill="#ECEAEF" stroke="#6D5BD0" stroke-width="2" />"""
                    )
                    body.appendLine(
                        """  <text x="${fmt(el.position.x + 16f)}" y="${fmt(el.position.y + 34f)}" fill="#5E5C66" font-family="sans-serif" font-size="18">[Image]</text>"""
                    )
                }
            }
        }

        return buildString {
            appendLine("""<?xml version="1.0" encoding="UTF-8"?>""")
            appendLine(
                """<svg xmlns="http://www.w3.org/2000/svg" viewBox="${fmt(minX)} ${fmt(minY)} ${fmt(viewW)} ${fmt(viewH)}" width="100%" height="100%">"""
            )
            appendLine("""  <title>${escapeXml(title)}</title>""")
            if (defs.isNotEmpty()) {
                appendLine("  <defs>")
                append(defs.toString())
                appendLine("  </defs>")
            }
            appendLine("""  <rect x="${fmt(minX)}" y="${fmt(minY)}" width="${fmt(viewW)}" height="${fmt(viewH)}" fill="$bgHex" />""")
            append(body.toString())
            appendLine("</svg>")
        }
    }

    suspend fun exportSvg(
        context: Context,
        title: String,
        canvasStyle: CanvasStyle,
        paperSize: PaperSize,
        layers: List<CanvasLayer>,
        elements: List<DrawingElement>,
        saveToDownloads: Boolean = true,
    ): SvgExportResult = withContext(Dispatchers.IO) {
        val svg = generateSvgDocument(title, canvasStyle, paperSize, layers, elements)
        val safeName = title.replace(Regex("[^A-Za-z0-9._-]"), "_").ifBlank { "MeraSafar" }
        val fileName = "${safeName}_${System.currentTimeMillis()}.svg"

        val dir = File(context.cacheDir, "svg").apply { mkdirs() }
        val file = File(dir, fileName)
        file.writeText(svg)

        val shareUri = runCatching {
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        }.getOrNull()

        var savedDownloads = false
        if (saveToDownloads && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            runCatching {
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                    put(MediaStore.Downloads.MIME_TYPE, "image/svg+xml")
                    put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/MeraSafar")
                    put(MediaStore.Downloads.IS_PENDING, 1)
                }
                val uri = context.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                if (uri != null) {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(svg.toByteArray(Charsets.UTF_8))
                    }
                    values.clear()
                    values.put(MediaStore.Downloads.IS_PENDING, 0)
                    context.contentResolver.update(uri, values, null, null)
                    savedDownloads = true
                }
            }
        }

        SvgExportResult(
            svgContent = svg,
            shareUri = shareUri,
            savedToDownloads = savedDownloads,
            fileName = fileName,
        )
    }

    private fun appendArrowHeadSvg(
        sb: StringBuilder,
        fx: Float,
        fy: Float,
        tx: Float,
        ty: Float,
        hex: String,
        strokeWidth: Float,
        opacity: Float,
    ) {
        val dx = tx - fx
        val dy = ty - fy
        val len = hypot(dx, dy)
        if (!len.isFinite() || len <= 4f) return
        val angle = atan2(dy, dx)
        val headLen = (strokeWidth * 3.2f).coerceAtLeast(18f).coerceAtMost(len * 0.42f)
        val spread = (28.0 * PI / 180.0).toFloat()
        val x1 = tx - headLen * cos(angle - spread)
        val y1 = ty - headLen * sin(angle - spread)
        val x2 = tx - headLen * cos(angle + spread)
        val y2 = ty - headLen * sin(angle + spread)
        sb.appendLine(
            """  <polyline points="${fmt(x1)},${fmt(y1)} ${fmt(tx)},${fmt(ty)} ${fmt(x2)},${fmt(y2)}" fill="none" stroke="$hex" stroke-width="${fmt(strokeWidth)}" stroke-linecap="round" stroke-linejoin="round" stroke-opacity="${fmt(opacity)}"/>"""
        )
    }

    private fun dashSvgAttr(pattern: LinePattern, strokeWidth: Float): String = when (pattern) {
        LinePattern.SOLID -> ""
        LinePattern.DASHED -> """stroke-dasharray="${fmt((strokeWidth * 2.2f).coerceAtLeast(10f))},${fmt((strokeWidth * 1.8f).coerceAtLeast(8f))}" """
        LinePattern.DOTTED -> """stroke-dasharray="1,${fmt((strokeWidth * 2.0f).coerceAtLeast(9f))}" """
    }

    private fun argbToHexRgb(argb: Int): String = String.format("#%06X", argb and 0xFFFFFF)

    private fun fmt(v: Float): String = String.format("%.2f", v)

    private fun escapeXml(s: String): String = s
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
}
