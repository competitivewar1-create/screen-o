package com.example.util

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.ParcelFileDescriptor
import android.provider.MediaStore
import android.provider.OpenableColumns
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.FileProvider
import com.example.data.DrawingSerializer
import com.example.model.CanvasStyle
import com.example.model.DrawingElement
import com.example.model.NotebookPageData
import com.example.ui.theme.CanvasBlueprintBg
import com.example.ui.theme.CanvasDarkBg
import com.example.ui.theme.CanvasPaperBg
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.roundToInt

data class PdfImportResult(
    val title: String,
    val localPath: String,
    val pageCount: Int,
)

data class RenderedPdfPage(
    val bitmap: Bitmap,
    val intrinsicWidth: Int,
    val intrinsicHeight: Int,
)

data class PdfExportResult(
    val shareUri: Uri?,
    val savedToDevice: Boolean,
)

object PdfUtils {

    const val PDF_PAGE_WORLD_WIDTH = 1000f
    private const val MAX_RENDER_WIDTH_PX = 3600
    private const val MAX_RENDER_PIXELS = 12_000_000L
    private const val MAX_EXPORT_RENDER_WIDTH_PX = 2800

    private fun highQualityBitmapPaint(): Paint =
        Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG or Paint.DITHER_FLAG)

    private fun computeSafeRenderSize(
        intrinsicWidth: Int,
        intrinsicHeight: Int,
        requestedWidthPx: Int,
        maxWidthPx: Int = MAX_RENDER_WIDTH_PX,
    ): Pair<Int, Int> {
        val safeIntW = intrinsicWidth.coerceAtLeast(1).toFloat()
        val safeIntH = intrinsicHeight.coerceAtLeast(1).toFloat()
        val aspect = safeIntH / safeIntW
        var w = requestedWidthPx.coerceIn(200, maxWidthPx)
        var h = (w * aspect).roundToInt().coerceAtLeast(100)
        val pixels = w.toLong() * h.toLong()
        if (pixels > MAX_RENDER_PIXELS) {
            val scale = kotlin.math.sqrt(MAX_RENDER_PIXELS.toDouble() / pixels.toDouble())
            w = (w * scale).toInt().coerceAtLeast(200)
            h = (w * aspect).roundToInt().coerceAtLeast(100)
        }
        return w to h
    }

    suspend fun copyPdfToInternalStorage(context: Context, uri: Uri): PdfImportResult? =
        withContext(Dispatchers.IO) {
            var destFile: File? = null
            try {
                val resolver = context.contentResolver
                val rawName = resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                    ?.use { cursor ->
                        if (cursor.moveToFirst()) {
                            val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                            if (idx >= 0) cursor.getString(idx) else null
                        } else null
                    }
                val cleanTitle = rawName
                    ?.removeSuffix(".pdf")
                    ?.removeSuffix(".PDF")
                    ?.trim()
                    ?.ifBlank { null }
                    ?: "Imported PDF"

                val pdfDir = File(context.filesDir, "pdfs").apply { mkdirs() }
                destFile = File(pdfDir, "doc_${System.currentTimeMillis()}.pdf")

                resolver.openInputStream(uri)?.use { input ->
                    FileOutputStream(destFile).use { output ->
                        input.copyTo(output)
                    }
                } ?: return@withContext null

                val pageCount = ParcelFileDescriptor.open(destFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                    PdfRenderer(pfd).use { renderer ->
                        renderer.pageCount
                    }
                }
                if (pageCount <= 0) {
                    destFile.delete()
                    return@withContext null
                }

                PdfImportResult(
                    title = cleanTitle,
                    localPath = destFile.absolutePath,
                    pageCount = pageCount
                )
            } catch (_: Exception) {
                runCatching { destFile?.delete() }
                null
            }
        }

    suspend fun renderPdfPage(
        filePath: String,
        pageIndex: Int,
        targetWidthPx: Int = 2200,
    ): RenderedPdfPage? = withContext(Dispatchers.IO) {
        try {
            val file = File(filePath)
            if (!file.exists()) return@withContext null
            ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    if (pageIndex < 0 || pageIndex >= renderer.pageCount) return@withContext null
                    renderer.openPage(pageIndex).use { page ->
                        val (w, h) = computeSafeRenderSize(
                            intrinsicWidth = page.width,
                            intrinsicHeight = page.height,
                            requestedWidthPx = targetWidthPx,
                        )
                        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                        val canvas = Canvas(bitmap)
                        canvas.drawColor(Color.WHITE)
                        page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        RenderedPdfPage(
                            bitmap = bitmap,
                            intrinsicWidth = page.width,
                            intrinsicHeight = page.height
                        )
                    }
                }
            }
        } catch (_: OutOfMemoryError) {
            null
        } catch (_: Exception) {
            null
        }
    }

    suspend fun exportAnnotatedPdf(
        context: Context,
        title: String,
        sourceFilePath: String,
        annotationsByPage: Map<Int, List<DrawingElement>>,
        saveToDownloads: Boolean = true,
    ): PdfExportResult? = withContext(Dispatchers.IO) {
        val srcFile = File(sourceFilePath)
        if (!srcFile.exists()) return@withContext null
        val pdfDocument = PdfDocument()
        try {
            ParcelFileDescriptor.open(srcFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    for (index in 0 until renderer.pageCount) {
                        renderer.openPage(index).use { srcPage ->
                            val pageW = srcPage.width.coerceAtLeast(120)
                            val pageH = srcPage.height.coerceAtLeast(120)

                            val (renderW, renderH) = computeSafeRenderSize(pageW, pageH, pageW * 3, MAX_EXPORT_RENDER_WIDTH_PX)
                            val pageBmp = Bitmap.createBitmap(renderW, renderH, Bitmap.Config.ARGB_8888)
                            Canvas(pageBmp).drawColor(Color.WHITE)
                            srcPage.render(pageBmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)

                            val pageInfo = PdfDocument.PageInfo.Builder(pageW, pageH, index + 1).create()
                            val outPage = pdfDocument.startPage(pageInfo)
                            val outCanvas = outPage.canvas

                            outCanvas.drawBitmap(
                                pageBmp,
                                Rect(0, 0, renderW, renderH),
                                Rect(0, 0, pageW, pageH),
                                highQualityBitmapPaint()
                            )
                            pageBmp.recycle()

                            val pageElements = annotationsByPage[index].orEmpty()
                            if (pageElements.isNotEmpty()) {
                                val scale = pageW.toFloat() / PDF_PAGE_WORLD_WIDTH
                                outCanvas.save()
                                outCanvas.translate(pageW / 2f, pageH / 2f)
                                outCanvas.scale(scale, scale)
                                for (element in pageElements) {
                                    if (!(element is DrawingElement.InkStroke && element.isLaser)) {
                                        ImageUtils.drawElementToAndroidCanvas(outCanvas, element, 1f)
                                    }
                                }
                                outCanvas.restore()
                            }

                            pdfDocument.finishPage(outPage)
                        }
                    }
                }
            }

            finalizePdfExport(context, pdfDocument, title, "annotated", saveToDownloads)
        } catch (_: Exception) {
            null
        } finally {
            runCatching { pdfDocument.close() }
        }
    }

    suspend fun exportNotebookAsPdf(
        context: Context,
        title: String,
        pages: List<NotebookPageData>,
        saveToDownloads: Boolean = true,
    ): PdfExportResult? = withContext(Dispatchers.IO) {
        if (pages.isEmpty()) return@withContext null
        val pdfDocument = PdfDocument()
        try {
            val pageW = 1080
            val pageH = 1440
            pages.forEachIndexed { idx, page ->
                renderNotebookPageToPdf(pdfDocument, pageW, pageH, idx + 1, page)
            }
            finalizePdfExport(context, pdfDocument, title, "notebook", saveToDownloads)
        } catch (_: Exception) {
            null
        } finally {
            runCatching { pdfDocument.close() }
        }
    }

    suspend fun exportFolderAsPdf(
        context: Context,
        folderName: String,
        notebooksWithPages: List<Pair<String, List<NotebookPageData>>>,
        saveToDownloads: Boolean = true,
    ): PdfExportResult? = withContext(Dispatchers.IO) {
        val allPages = notebooksWithPages.flatMap { it.second }
        if (allPages.isEmpty()) return@withContext null
        val pdfDocument = PdfDocument()
        try {
            val pageW = 1080
            val pageH = 1440
            allPages.forEachIndexed { idx, page ->
                renderNotebookPageToPdf(pdfDocument, pageW, pageH, idx + 1, page)
            }
            finalizePdfExport(context, pdfDocument, folderName, "folder_merged", saveToDownloads)
        } catch (_: Exception) {
            null
        } finally {
            runCatching { pdfDocument.close() }
        }
    }

    /**
     * Converts an ordered list of stored capture image files into a multi-page PDF document.
     */
    suspend fun exportImagesAsPdf(
        context: Context,
        title: String,
        imagePaths: List<String>,
        saveToDownloads: Boolean = true,
    ): PdfExportResult? = withContext(Dispatchers.IO) {
        val validFiles = imagePaths.map { File(it) }.filter { it.exists() }
        if (validFiles.isEmpty()) return@withContext null
        val pdfDocument = PdfDocument()
        try {
            var pageNum = 0
            for (imgFile in validFiles) {
                val bounds = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
                android.graphics.BitmapFactory.decodeFile(imgFile.absolutePath, bounds)
                val rawW = bounds.outWidth
                val rawH = bounds.outHeight
                if (rawW <= 0 || rawH <= 0) continue

                var sample = 1
                while (kotlin.math.max(rawW, rawH) / sample > 2048) {
                    sample *= 2
                }
                val bmp = android.graphics.BitmapFactory.decodeFile(
                    imgFile.absolutePath,
                    android.graphics.BitmapFactory.Options().apply {
                        inSampleSize = sample
                        inPreferredConfig = Bitmap.Config.ARGB_8888
                    }
                ) ?: continue

                val pageW = 1080
                val pageH = ((pageW.toFloat() / bmp.width.coerceAtLeast(1)) * bmp.height)
                    .roundToInt()
                    .coerceIn(720, 2200)
                val pageInfo = PdfDocument.PageInfo.Builder(pageW, pageH, ++pageNum).create()
                val page = pdfDocument.startPage(pageInfo)
                page.canvas.drawColor(Color.WHITE)
                page.canvas.drawBitmap(
                    bmp,
                    Rect(0, 0, bmp.width, bmp.height),
                    Rect(0, 0, pageW, pageH),
                    null
                )
                bmp.recycle()
                pdfDocument.finishPage(page)
            }
            if (pageNum == 0) return@withContext null
            finalizePdfExport(context, pdfDocument, title, "captures", saveToDownloads)
        } catch (_: Exception) {
            null
        } finally {
            runCatching { pdfDocument.close() }
        }
    }

    /**
     * Reorders pages inside an existing stored PDF file using a custom 0-based index sequence.
     */
    suspend fun reorderPdfPages(
        sourceFilePath: String,
        newOrderZeroBased: List<Int>,
    ): Boolean = withContext(Dispatchers.IO) {
        val srcFile = File(sourceFilePath)
        if (!srcFile.exists() || newOrderZeroBased.isEmpty()) return@withContext false
        val tmpFile = File(srcFile.parentFile, "reorder_${System.currentTimeMillis()}.pdf")
        val pdfDocument = PdfDocument()
        try {
            ParcelFileDescriptor.open(srcFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    val validOrder = newOrderZeroBased.filter { it in 0 until renderer.pageCount }
                    if (validOrder.isEmpty()) return@withContext false
                    validOrder.forEachIndexed { outIdx, srcIdx ->
                        renderer.openPage(srcIdx).use { srcPage ->
                            val pageW = srcPage.width.coerceAtLeast(120)
                            val pageH = srcPage.height.coerceAtLeast(120)
                            val (renderW, renderH) = computeSafeRenderSize(pageW, pageH, pageW * 3, MAX_EXPORT_RENDER_WIDTH_PX)
                            val bmp = Bitmap.createBitmap(renderW, renderH, Bitmap.Config.ARGB_8888)
                            Canvas(bmp).drawColor(Color.WHITE)
                            srcPage.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)

                            val outPage = pdfDocument.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, outIdx + 1).create())
                            outPage.canvas.drawBitmap(bmp, Rect(0, 0, renderW, renderH), Rect(0, 0, pageW, pageH), highQualityBitmapPaint())
                            bmp.recycle()
                            pdfDocument.finishPage(outPage)
                        }
                    }
                }
            }
            FileOutputStream(tmpFile).use { out -> pdfDocument.writeTo(out) }
            tmpFile.copyTo(srcFile, overwrite = true)
            tmpFile.delete()
            true
        } catch (_: Exception) {
            runCatching { tmpFile.delete() }
            false
        } finally {
            runCatching { pdfDocument.close() }
        }
    }

    /**
     * Merges two stored PDFs into a new internal PDF file.
     */
    suspend fun mergeTwoPdfs(
        context: Context,
        title: String,
        firstFilePath: String,
        secondFilePath: String,
    ): PdfImportResult? = withContext(Dispatchers.IO) {
        val fileA = File(firstFilePath)
        val fileB = File(secondFilePath)
        if (!fileA.exists() || !fileB.exists()) return@withContext null
        val pdfDir = File(context.filesDir, "pdfs").apply { mkdirs() }
        val destFile = File(pdfDir, "merged_${System.currentTimeMillis()}.pdf")
        val pdfDocument = PdfDocument()
        try {
            var outIdx = 1
            listOf(fileA, fileB).forEach { file ->
                ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                    PdfRenderer(pfd).use { renderer ->
                        for (i in 0 until renderer.pageCount) {
                            renderer.openPage(i).use { srcPage ->
                                val pageW = srcPage.width.coerceAtLeast(120)
                                val pageH = srcPage.height.coerceAtLeast(120)
                                val (renderW, renderH) = computeSafeRenderSize(pageW, pageH, pageW * 3, MAX_EXPORT_RENDER_WIDTH_PX)
                                val bmp = Bitmap.createBitmap(renderW, renderH, Bitmap.Config.ARGB_8888)
                                Canvas(bmp).drawColor(Color.WHITE)
                                srcPage.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)

                                val outPage = pdfDocument.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, outIdx++).create())
                                outPage.canvas.drawBitmap(bmp, Rect(0, 0, renderW, renderH), Rect(0, 0, pageW, pageH), highQualityBitmapPaint())
                                bmp.recycle()
                                pdfDocument.finishPage(outPage)
                            }
                        }
                    }
                }
            }
            val totalPages = outIdx - 1
            if (totalPages <= 0) return@withContext null
            FileOutputStream(destFile).use { out -> pdfDocument.writeTo(out) }
            PdfImportResult(
                title = title.trim().ifBlank { "Merged PDF" },
                localPath = destFile.absolutePath,
                pageCount = totalPages
            )
        } catch (_: Exception) {
            runCatching { destFile.delete() }
            null
        } finally {
            runCatching { pdfDocument.close() }
        }
    }

    /**
     * Inserts a blank or templated note page (Blank, Ruled, Dotted, Grid, Cornell)
     * immediately after [afterZeroBasedPage], returning the updated page count or -1 on error.
     */
    suspend fun insertBlankNotePage(
        sourceFilePath: String,
        afterZeroBasedPage: Int,
        canvasStyle: CanvasStyle = CanvasStyle.RULED,
    ): Int = withContext(Dispatchers.IO) {
        val srcFile = File(sourceFilePath)
        if (!srcFile.exists()) return@withContext -1
        val tmpFile = File(srcFile.parentFile, "insert_${System.currentTimeMillis()}.pdf")
        val pdfDocument = PdfDocument()
        try {
            var totalOut = 0
            ParcelFileDescriptor.open(srcFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    val count = renderer.pageCount
                    if (count <= 0) return@withContext -1
                    val insertAfter = afterZeroBasedPage.coerceIn(-1, count - 1)
                    var refW = 595
                    var refH = 842
                    if (insertAfter >= 0) {
                        renderer.openPage(insertAfter).use { refPage ->
                            refW = refPage.width.coerceAtLeast(120)
                            refH = refPage.height.coerceAtLeast(120)
                        }
                    }

                    fun appendNotePage() {
                        totalOut++
                        val notePageData = NotebookPageData(
                            id = 0L,
                            notebookId = 0L,
                            pageIndex = totalOut - 1,
                            canvasStyle = canvasStyle,
                            payloadJson = DrawingSerializer.encode(
                                canvasStyle = canvasStyle,
                                layers = emptyList(),
                                activeLayerId = 1L,
                                elements = emptyList(),
                                photoPath = null,
                                photoOpacity = 1f
                            ),
                            updatedAt = System.currentTimeMillis()
                        )
                        renderNotebookPageToPdf(pdfDocument, refW, refH, totalOut, notePageData)
                    }

                    if (insertAfter < 0) {
                        appendNotePage()
                    }
                    for (idx in 0 until count) {
                        renderer.openPage(idx).use { srcPage ->
                            val pageW = srcPage.width.coerceAtLeast(120)
                            val pageH = srcPage.height.coerceAtLeast(120)
                            val (renderW, renderH) = computeSafeRenderSize(pageW, pageH, pageW * 3, MAX_EXPORT_RENDER_WIDTH_PX)
                            val bmp = Bitmap.createBitmap(renderW, renderH, Bitmap.Config.ARGB_8888)
                            Canvas(bmp).drawColor(Color.WHITE)
                            srcPage.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)

                            totalOut++
                            val outPage = pdfDocument.startPage(
                                PdfDocument.PageInfo.Builder(pageW, pageH, totalOut).create()
                            )
                            outPage.canvas.drawBitmap(bmp, Rect(0, 0, renderW, renderH), Rect(0, 0, pageW, pageH), highQualityBitmapPaint())
                            bmp.recycle()
                            pdfDocument.finishPage(outPage)
                        }
                        if (idx == insertAfter) {
                            appendNotePage()
                        }
                    }
                }
            }
            if (totalOut <= 0) return@withContext -1
            FileOutputStream(tmpFile).use { out -> pdfDocument.writeTo(out) }
            tmpFile.copyTo(srcFile, overwrite = true)
            tmpFile.delete()
            totalOut
        } catch (_: Exception) {
            runCatching { tmpFile.delete() }
            -1
        } finally {
            runCatching { pdfDocument.close() }
        }
    }

    /**
     * Analyzes a rendered PDF page bitmap and returns normalized [0..1] crop bounds
     * trimming excess white margins while preserving a safe 3% margin around content.
     */
    fun detectContentCropMargins(bitmap: Bitmap): RectF {
        val w = bitmap.width
        val h = bitmap.height
        if (w < 32 || h < 32) return RectF(0f, 0f, 1f, 1f)

        val stepX = (w / 120).coerceAtLeast(2)
        val stepY = (h / 160).coerceAtLeast(2)
        var minX = w
        var minY = h
        var maxX = 0
        var maxY = 0
        var foundContent = false

        val rowPixels = IntArray(w)
        var y = stepY
        while (y < h - stepY) {
            bitmap.getPixels(rowPixels, 0, w, 0, y, w, 1)
            var x = stepX
            while (x < w - stepX) {
                val px = rowPixels[x]
                val r = Color.red(px)
                val g = Color.green(px)
                val b = Color.blue(px)
                if (r < 242 || g < 242 || b < 242) {
                    foundContent = true
                    if (x < minX) minX = x
                    if (x > maxX) maxX = x
                    if (y < minY) minY = y
                    if (y > maxY) maxY = y
                }
                x += stepX
            }
            y += stepY
        }

        if (!foundContent || maxX <= minX || maxY <= minY) {
            return RectF(0f, 0f, 1f, 1f)
        }
        val padX = (w * 0.03f)
        val padY = (h * 0.025f)
        val left = ((minX - padX) / w).coerceIn(0f, 0.35f)
        val top = ((minY - padY) / h).coerceIn(0f, 0.35f)
        val right = ((maxX + padX) / w).coerceIn(0.65f, 1f)
        val bottom = ((maxY + padY) / h).coerceIn(0.65f, 1f)

        return if ((right - left) < 0.35f || (bottom - top) < 0.35f) {
            RectF(0f, 0f, 1f, 1f)
        } else {
            RectF(left, top, right, bottom)
        }
    }

    /**
     * Splits a 1-based inclusive page range into a standalone stored PDF document.
     */
    suspend fun splitPdfPageRange(
        context: Context,
        title: String,
        sourceFilePath: String,
        startOneBased: Int,
        endOneBased: Int,
    ): PdfImportResult? = withContext(Dispatchers.IO) {
        val srcFile = File(sourceFilePath)
        if (!srcFile.exists()) return@withContext null
        val pdfDir = File(context.filesDir, "pdfs").apply { mkdirs() }
        val destFile = File(pdfDir, "split_${System.currentTimeMillis()}.pdf")
        val pdfDocument = PdfDocument()
        try {
            var count = 0
            ParcelFileDescriptor.open(srcFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    val startIdx = (startOneBased - 1).coerceIn(0, (renderer.pageCount - 1).coerceAtLeast(0))
                    val endIdx = (endOneBased - 1).coerceIn(startIdx, (renderer.pageCount - 1).coerceAtLeast(0))
                    for (idx in startIdx..endIdx) {
                        renderer.openPage(idx).use { srcPage ->
                            val pageW = srcPage.width.coerceAtLeast(120)
                            val pageH = srcPage.height.coerceAtLeast(120)
                            val (renderW, renderH) = computeSafeRenderSize(pageW, pageH, pageW * 3, MAX_EXPORT_RENDER_WIDTH_PX)
                            val bmp = Bitmap.createBitmap(renderW, renderH, Bitmap.Config.ARGB_8888)
                            Canvas(bmp).drawColor(Color.WHITE)
                            srcPage.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)

                            val outPage = pdfDocument.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, ++count).create())
                            outPage.canvas.drawBitmap(bmp, Rect(0, 0, renderW, renderH), Rect(0, 0, pageW, pageH), highQualityBitmapPaint())
                            bmp.recycle()
                            pdfDocument.finishPage(outPage)
                        }
                    }
                }
            }
            if (count <= 0) return@withContext null
            FileOutputStream(destFile).use { out -> pdfDocument.writeTo(out) }
            PdfImportResult(
                title = title.trim().ifBlank { "Split PDF (${startOneBased}-${endOneBased})" },
                localPath = destFile.absolutePath,
                pageCount = count
            )
        } catch (_: Exception) {
            runCatching { destFile.delete() }
            null
        } finally {
            runCatching { pdfDocument.close() }
        }
    }

    private fun renderNotebookPageToPdf(
        pdfDocument: PdfDocument,
        pageW: Int,
        pageH: Int,
        pageNumber: Int,
        page: NotebookPageData,
    ) {
        val payload = runCatching { DrawingSerializer.decode(page.payloadJson) }.getOrNull()
        val style = payload?.canvasStyle ?: page.canvasStyle
        val elements = payload?.elements.orEmpty()
            .filterNot { it is DrawingElement.InkStroke && it.isLaser }

        val pageInfo = PdfDocument.PageInfo.Builder(pageW, pageH, pageNumber).create()
        val outPage = pdfDocument.startPage(pageInfo)
        val canvas = outPage.canvas

        val bg = when (style) {
            CanvasStyle.BLUEPRINT -> CanvasBlueprintBg.toArgb()
            CanvasStyle.DARK_BOARD -> CanvasDarkBg.toArgb()
            else -> CanvasPaperBg.toArgb()
        }
        canvas.drawColor(bg)

        canvas.save()
        canvas.translate(pageW / 2f, pageH / 2f)
        ImageUtils.drawWorldGrid(
            canvas = canvas,
            canvasStyle = style,
            viewLeft = -pageW / 2f,
            viewTop = -pageH / 2f,
            viewRight = pageW / 2f,
            viewBottom = pageH / 2f,
            zoom = 1f
        )
        for (el in elements) {
            ImageUtils.drawElementToAndroidCanvas(canvas, el, 1f)
        }
        canvas.restore()

        pdfDocument.finishPage(outPage)
    }

    private fun finalizePdfExport(
        context: Context,
        pdfDocument: PdfDocument,
        title: String,
        suffix: String,
        saveToDownloads: Boolean,
    ): PdfExportResult {
        val safeName = title.replace(Regex("[^A-Za-z0-9._-]"), "_")
            .ifBlank { "MeraSafar_PDF" }
        val filename = "${safeName}_${suffix}_${System.currentTimeMillis()}.pdf"

        val cacheDir = File(context.cacheDir, "pdfs").apply { mkdirs() }
        val cacheFile = File(cacheDir, filename)
        FileOutputStream(cacheFile).use { out ->
            pdfDocument.writeTo(out)
        }
        val shareUri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            cacheFile
        )

        val savedToDevice = if (saveToDownloads) {
            writePdfToDownloads(context, cacheFile, filename)
        } else {
            false
        }
        return PdfExportResult(shareUri = shareUri, savedToDevice = savedToDevice)
    }

    private fun writePdfToDownloads(context: Context, sourceFile: File, filename: String): Boolean {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val resolver = context.contentResolver
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, filename)
                    put(MediaStore.Downloads.MIME_TYPE, "application/pdf")
                    put(
                        MediaStore.Downloads.RELATIVE_PATH,
                        "${Environment.DIRECTORY_DOWNLOADS}/MeraSafar"
                    )
                    put(MediaStore.Downloads.IS_PENDING, 1)
                }
                val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                    ?: return false
                resolver.openOutputStream(uri)?.use { out ->
                    sourceFile.inputStream().use { input -> input.copyTo(out) }
                } ?: return false
                values.clear()
                values.put(MediaStore.Downloads.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
                true
            } else {
                val dir = context.getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS)
                    ?: context.filesDir
                val outDir = File(dir, "MeraSafar").apply { mkdirs() }
                val dest = File(outDir, filename)
                sourceFile.copyTo(dest, overwrite = true)
                true
            }
        } catch (_: Exception) {
            false
        }
    }
}
