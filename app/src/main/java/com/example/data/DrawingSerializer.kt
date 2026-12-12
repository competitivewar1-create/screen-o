package com.example.data

import androidx.compose.ui.geometry.Offset
import com.example.model.CanvasLayer
import com.example.model.CanvasStyle
import com.example.model.DrawingElement
import com.example.model.LinePattern
import com.example.model.PenStyle
import com.example.model.ShapeType
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi

data class SerializedCanvasPayload(
    val canvasStyle: CanvasStyle,
    val layers: List<CanvasLayer>,
    val activeLayerId: Long,
    val elements: List<DrawingElement>,
    val photoPath: String?,
    val photoOpacity: Float,
)

data class SerializedWhiteboardDraft(
    val drawingId: Long?,
    val title: String,
    val canvasStyle: CanvasStyle,
    val layers: List<CanvasLayer>,
    val activeLayerId: Long,
    val elements: List<DrawingElement>,
    val undoStack: List<List<DrawingElement>>,
    val redoStack: List<List<DrawingElement>>,
    val photoPath: String?,
    val photoOpacity: Float,
    val updatedAt: Long,
)

@JsonClass(generateAdapter = true)
internal data class CanvasDocumentDto(
    val version: Int = 2,
    val canvasStyle: String = CanvasStyle.PAPER.name,
    val activeLayerId: Long = 1L,
    val photoPath: String? = null,
    val photoOpacity: Float = 1f,
    val layers: List<LayerDto> = emptyList(),
    val elements: List<ElementDto> = emptyList(),
)

@JsonClass(generateAdapter = true)
internal data class LayerDto(
    val id: Long,
    val name: String,
    val isVisible: Boolean = true,
    val isLocked: Boolean = false,
    val opacity: Float = 1f,
)

@JsonClass(generateAdapter = true)
internal data class ElementDto(
    val type: String,
    val id: Long,
    val layerId: Long,
    val colorArgb: Int,
    val strokeWidth: Float,
    val alpha: Float = 1f,
    // Ink fields
    val points: List<List<Float>>? = null,
    val isHighlighter: Boolean = false,
    val isCalligraphy: Boolean = false,
    val isDashed: Boolean = false,
    val penStyle: String? = null,
    val linePattern: String? = null,
    val isLaser: Boolean = false,
    val isRainbow: Boolean = false,
    val gradientEndColorArgb: Int? = null,
    val pointPressures: List<Float>? = null,
    // Shape fields
    val shapeType: String? = null,
    val startX: Float? = null,
    val startY: Float? = null,
    val endX: Float? = null,
    val endY: Float? = null,
    val isFilled: Boolean = false,
    // Text & Sticker fields
    val text: String? = null,
    val posX: Float? = null,
    val posY: Float? = null,
    val fontSizeWorld: Float? = null,
    val hasBackdrop: Boolean = true,
    val stickerGlyph: String? = null,
    val stickerSize: Float? = null,
    // Sticky note & Image fields
    val widthWorld: Float? = null,
    val heightWorld: Float? = null,
    val textColorArgb: Int? = null,
    val imagePath: String? = null,
)

@JsonClass(generateAdapter = true)
internal data class WhiteboardDraftDto(
    val version: Int = 2,
    val drawingId: Long? = null,
    val title: String = "Untitled Sketch",
    val canvasStyle: String = CanvasStyle.PAPER.name,
    val activeLayerId: Long = 1L,
    val photoPath: String? = null,
    val photoOpacity: Float = 1f,
    val layers: List<LayerDto> = emptyList(),
    val elements: List<ElementDto> = emptyList(),
    val undoStack: List<List<ElementDto>> = emptyList(),
    val redoStack: List<List<ElementDto>> = emptyList(),
    val updatedAt: Long = 0L,
)

@JsonClass(generateAdapter = true)
internal data class PdfPageAnnotationsDto(
    val pages: Map<String, List<ElementDto>> = emptyMap(),
)

object DrawingSerializer {

    private val moshi = Moshi.Builder().build()
    private val adapter = moshi.adapter(CanvasDocumentDto::class.java)
    private val draftAdapter = moshi.adapter(WhiteboardDraftDto::class.java)
    private val pdfPagesAdapter = moshi.adapter(PdfPageAnnotationsDto::class.java)

    fun encode(
        canvasStyle: CanvasStyle,
        layers: List<CanvasLayer>,
        activeLayerId: Long,
        elements: List<DrawingElement>,
        photoPath: String?,
        photoOpacity: Float,
    ): String {
        val dto = CanvasDocumentDto(
            version = 2,
            canvasStyle = canvasStyle.name,
            activeLayerId = activeLayerId,
            photoPath = photoPath,
            photoOpacity = photoOpacity,
            layers = layers.map { l ->
                LayerDto(l.id, l.name, l.isVisible, l.isLocked, l.opacity)
            },
            elements = elements.map { it.toDto() }
        )
        return adapter.toJson(dto)
    }

    fun decode(jsonString: String): SerializedCanvasPayload {
        val dto = adapter.fromJson(jsonString) ?: CanvasDocumentDto()
        val canvasStyle = runCatching { CanvasStyle.valueOf(dto.canvasStyle) }
            .getOrDefault(CanvasStyle.PAPER)

        val layers = dto.layers.map { l ->
            CanvasLayer(l.id, l.name, l.isVisible, l.isLocked, l.opacity)
        }.ifEmpty { listOf(CanvasLayer(id = 1L, name = "Layer 1")) }

        val elements = dto.elements.mapNotNull { it.toDomain() }

        return SerializedCanvasPayload(
            canvasStyle = canvasStyle,
            layers = layers,
            activeLayerId = dto.activeLayerId,
            elements = elements,
            photoPath = dto.photoPath?.takeIf { it.isNotBlank() },
            photoOpacity = dto.photoOpacity
        )
    }

    fun encodeDraft(draft: SerializedWhiteboardDraft): String {
        val dto = WhiteboardDraftDto(
            version = 2,
            drawingId = draft.drawingId,
            title = draft.title,
            canvasStyle = draft.canvasStyle.name,
            activeLayerId = draft.activeLayerId,
            photoPath = draft.photoPath,
            photoOpacity = draft.photoOpacity,
            layers = draft.layers.map { l ->
                LayerDto(l.id, l.name, l.isVisible, l.isLocked, l.opacity)
            },
            elements = draft.elements.map { it.toDto() },
            undoStack = draft.undoStack.takeLast(30).map { snapshot -> snapshot.map { it.toDto() } },
            redoStack = draft.redoStack.takeLast(30).map { snapshot -> snapshot.map { it.toDto() } },
            updatedAt = draft.updatedAt
        )
        return draftAdapter.toJson(dto)
    }

    fun decodeDraft(jsonString: String): SerializedWhiteboardDraft? {
        val dto = runCatching { draftAdapter.fromJson(jsonString) }.getOrNull() ?: return null
        val canvasStyle = runCatching { CanvasStyle.valueOf(dto.canvasStyle) }
            .getOrDefault(CanvasStyle.PAPER)
        val layers = dto.layers.map { l ->
            CanvasLayer(l.id, l.name, l.isVisible, l.isLocked, l.opacity)
        }.ifEmpty { listOf(CanvasLayer(id = 1L, name = "Layer 1")) }
        return SerializedWhiteboardDraft(
            drawingId = dto.drawingId,
            title = dto.title,
            canvasStyle = canvasStyle,
            layers = layers,
            activeLayerId = dto.activeLayerId,
            elements = dto.elements.mapNotNull { it.toDomain() },
            undoStack = dto.undoStack.map { list -> list.mapNotNull { it.toDomain() } },
            redoStack = dto.redoStack.map { list -> list.mapNotNull { it.toDomain() } },
            photoPath = dto.photoPath?.takeIf { it.isNotBlank() },
            photoOpacity = dto.photoOpacity,
            updatedAt = dto.updatedAt
        )
    }

    fun encodePdfAnnotations(pages: Map<Int, List<DrawingElement>>): String {
        val mapped = pages.entries
            .filter { it.value.isNotEmpty() }
            .associate { (pageIdx, elems) -> pageIdx.toString() to elems.map { it.toDto() } }
        return pdfPagesAdapter.toJson(PdfPageAnnotationsDto(pages = mapped))
    }

    fun decodePdfAnnotations(jsonString: String): Map<Int, List<DrawingElement>> {
        if (jsonString.isBlank()) return emptyMap()
        val dto = runCatching { pdfPagesAdapter.fromJson(jsonString) }.getOrNull() ?: return emptyMap()
        val result = mutableMapOf<Int, List<DrawingElement>>()
        for ((k, list) in dto.pages) {
            val pageIdx = k.toIntOrNull() ?: continue
            result[pageIdx] = list.mapNotNull { it.toDomain() }
        }
        return result
    }

    fun encodePdfBookmarks(bookmarks: List<com.example.model.PdfBookmarkItem>): String {
        val arr = org.json.JSONArray()
        bookmarks.forEach { b ->
            arr.put(
                org.json.JSONObject().apply {
                    put("pageIndex", b.pageIndex)
                    put("label", b.label)
                    put("createdAt", b.createdAt)
                }
            )
        }
        return arr.toString()
    }

    fun decodePdfBookmarks(jsonString: String): List<com.example.model.PdfBookmarkItem> {
        if (jsonString.isBlank()) return emptyList()
        return runCatching {
            val arr = org.json.JSONArray(jsonString)
            (0 until arr.length()).mapNotNull { idx ->
                val obj = arr.optJSONObject(idx) ?: return@mapNotNull null
                com.example.model.PdfBookmarkItem(
                    pageIndex = obj.optInt("pageIndex", 0),
                    label = obj.optString("label", "Page ${obj.optInt("pageIndex", 0) + 1}"),
                    createdAt = obj.optLong("createdAt", 0L)
                )
            }.sortedBy { it.pageIndex }
        }.getOrDefault(emptyList())
    }

    private fun DrawingElement.toDto(): ElementDto = when (this) {
        is DrawingElement.InkStroke -> ElementDto(
            type = "ink",
            id = id,
            layerId = layerId,
            colorArgb = colorArgb,
            strokeWidth = strokeWidth,
            alpha = alpha,
            points = points.map { listOf(it.x, it.y) },
            isHighlighter = isHighlighter,
            isCalligraphy = isCalligraphy,
            isDashed = isDashed,
            penStyle = penStyle.name,
            linePattern = linePattern.name,
            isLaser = isLaser,
            isRainbow = isRainbow,
            gradientEndColorArgb = gradientEndColorArgb,
            pointPressures = pointPressures.takeIf { it.isNotEmpty() },
        )
        is DrawingElement.ShapeElement -> ElementDto(
            type = "shape",
            id = id,
            layerId = layerId,
            colorArgb = colorArgb,
            strokeWidth = strokeWidth,
            alpha = alpha,
            shapeType = shapeType.name,
            startX = start.x,
            startY = start.y,
            endX = end.x,
            endY = end.y,
            isFilled = isFilled,
            isDashed = isDashed,
            linePattern = linePattern.name
        )
        is DrawingElement.TextElement -> ElementDto(
            type = "text",
            id = id,
            layerId = layerId,
            colorArgb = colorArgb,
            strokeWidth = strokeWidth,
            alpha = alpha,
            text = text,
            posX = position.x,
            posY = position.y,
            fontSizeWorld = fontSizeWorld,
            hasBackdrop = hasBackdrop
        )
        is DrawingElement.StickerElement -> ElementDto(
            type = "sticker",
            id = id,
            layerId = layerId,
            colorArgb = colorArgb,
            strokeWidth = strokeWidth,
            posX = position.x,
            posY = position.y,
            stickerGlyph = glyph,
            stickerSize = sizeWorld
        )
        is DrawingElement.StickyNoteElement -> ElementDto(
            type = "sticky",
            id = id,
            layerId = layerId,
            colorArgb = colorArgb,
            strokeWidth = strokeWidth,
            text = text,
            posX = position.x,
            posY = position.y,
            widthWorld = widthWorld,
            heightWorld = heightWorld,
            textColorArgb = textColorArgb
        )
        is DrawingElement.ImageElement -> ElementDto(
            type = "image",
            id = id,
            layerId = layerId,
            colorArgb = colorArgb,
            strokeWidth = strokeWidth,
            alpha = alpha,
            imagePath = localPath,
            posX = position.x,
            posY = position.y,
            widthWorld = widthWorld,
            heightWorld = heightWorld
        )
    }

    private fun ElementDto.toDomain(): DrawingElement? = when (type) {
        "ink" -> {
            val resolvedPen = penStyle?.let { runCatching { PenStyle.valueOf(it) }.getOrNull() }
                ?: if (isCalligraphy) PenStyle.CALLIGRAPHY else PenStyle.NORMAL
            val resolvedPattern = linePattern?.let { runCatching { LinePattern.valueOf(it) }.getOrNull() }
                ?: if (isDashed) LinePattern.DASHED else LinePattern.SOLID
            DrawingElement.InkStroke(
                id = id,
                layerId = layerId,
                points = (points ?: emptyList()).mapNotNull { pair ->
                    if (pair.size >= 2) Offset(pair[0], pair[1]) else null
                },
                colorArgb = colorArgb,
                strokeWidth = strokeWidth,
                alpha = alpha,
                isHighlighter = isHighlighter,
                isCalligraphy = isCalligraphy || resolvedPen == PenStyle.CALLIGRAPHY,
                isDashed = isDashed || resolvedPattern == LinePattern.DASHED,
                penStyle = resolvedPen,
                linePattern = resolvedPattern,
                isLaser = isLaser,
                isRainbow = isRainbow,
                gradientEndColorArgb = gradientEndColorArgb,
                pointPressures = pointPressures ?: emptyList(),
            )
        }
        "shape" -> {
            val resolvedPattern = linePattern?.let { runCatching { LinePattern.valueOf(it) }.getOrNull() }
                ?: if (isDashed) LinePattern.DASHED else LinePattern.SOLID
            DrawingElement.ShapeElement(
                id = id,
                layerId = layerId,
                shapeType = runCatching { ShapeType.valueOf(shapeType ?: "") }.getOrDefault(ShapeType.LINE),
                start = Offset(startX ?: 0f, startY ?: 0f),
                end = Offset(endX ?: 0f, endY ?: 0f),
                colorArgb = colorArgb,
                strokeWidth = strokeWidth,
                alpha = alpha,
                isFilled = isFilled,
                isDashed = isDashed || resolvedPattern == LinePattern.DASHED,
                linePattern = resolvedPattern
            )
        }
        "text" -> DrawingElement.TextElement(
            id = id,
            layerId = layerId,
            text = text ?: "",
            position = Offset(posX ?: 0f, posY ?: 0f),
            fontSizeWorld = fontSizeWorld ?: 30f,
            colorArgb = colorArgb,
            strokeWidth = strokeWidth,
            alpha = alpha,
            hasBackdrop = hasBackdrop
        )
        "sticker" -> DrawingElement.StickerElement(
            id = id,
            layerId = layerId,
            glyph = stickerGlyph ?: "⭐",
            position = Offset(posX ?: 0f, posY ?: 0f),
            sizeWorld = stickerSize ?: 56f,
            colorArgb = colorArgb,
            strokeWidth = strokeWidth
        )
        "sticky" -> DrawingElement.StickyNoteElement(
            id = id,
            layerId = layerId,
            text = text ?: "",
            position = Offset(posX ?: 0f, posY ?: 0f),
            widthWorld = widthWorld ?: 240f,
            heightWorld = heightWorld ?: 188f,
            colorArgb = colorArgb,
            textColorArgb = textColorArgb ?: 0xFF1D1C22.toInt(),
            strokeWidth = strokeWidth
        )
        "image" -> {
            val path = imagePath?.takeIf { it.isNotBlank() } ?: return null
            DrawingElement.ImageElement(
                id = id,
                layerId = layerId,
                localPath = path,
                position = Offset(posX ?: 0f, posY ?: 0f),
                widthWorld = widthWorld ?: 360f,
                heightWorld = heightWorld ?: 260f,
                alpha = alpha,
                colorArgb = colorArgb,
                strokeWidth = strokeWidth
            )
        }
        else -> null
    }

    fun extractReadableText(elements: List<DrawingElement>): String =
        elements.mapNotNull { el ->
            when (el) {
                is DrawingElement.TextElement -> el.text.trim().takeIf { it.isNotBlank() }
                is DrawingElement.StickyNoteElement -> el.text.trim().takeIf { it.isNotBlank() }
                is DrawingElement.StickerElement -> el.glyph
                else -> null
            }
        }.joinToString("\n")
}
