package com.example.data

import androidx.compose.ui.geometry.Offset
import com.example.model.CanvasLayer
import com.example.model.CanvasStyle
import com.example.model.DrawingElement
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
    val version: Int = 1,
    val canvasStyle: String = CanvasStyle.DARK_BOARD.name,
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
    // Shape fields
    val shapeType: String? = null,
    val startX: Float? = null,
    val startY: Float? = null,
    val endX: Float? = null,
    val endY: Float? = null,
    val isFilled: Boolean = false,
    // Text fields
    val text: String? = null,
    val posX: Float? = null,
    val posY: Float? = null,
    val fontSizeWorld: Float? = null,
    val hasBackdrop: Boolean = true,
)

@JsonClass(generateAdapter = true)
internal data class WhiteboardDraftDto(
    val version: Int = 1,
    val drawingId: Long? = null,
    val title: String = "Untitled Sketch",
    val canvasStyle: String = CanvasStyle.DARK_BOARD.name,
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
            version = 1,
            canvasStyle = canvasStyle.name,
            activeLayerId = activeLayerId,
            photoPath = photoPath,
            photoOpacity = photoOpacity,
            layers = layers.map { l ->
                LayerDto(
                    id = l.id,
                    name = l.name,
                    isVisible = l.isVisible,
                    isLocked = l.isLocked,
                    opacity = l.opacity
                )
            },
            elements = elements.map { el ->
                when (el) {
                    is DrawingElement.InkStroke -> ElementDto(
                        type = "ink",
                        id = el.id,
                        layerId = el.layerId,
                        colorArgb = el.colorArgb,
                        strokeWidth = el.strokeWidth,
                        alpha = el.alpha,
                        points = el.points.map { listOf(it.x, it.y) },
                        isHighlighter = el.isHighlighter,
                        isCalligraphy = el.isCalligraphy,
                        isDashed = el.isDashed
                    )
                    is DrawingElement.ShapeElement -> ElementDto(
                        type = "shape",
                        id = el.id,
                        layerId = el.layerId,
                        colorArgb = el.colorArgb,
                        strokeWidth = el.strokeWidth,
                        alpha = el.alpha,
                        shapeType = el.shapeType.name,
                        startX = el.start.x,
                        startY = el.start.y,
                        endX = el.end.x,
                        endY = el.end.y,
                        isFilled = el.isFilled,
                        isDashed = el.isDashed
                    )
                    is DrawingElement.TextElement -> ElementDto(
                        type = "text",
                        id = el.id,
                        layerId = el.layerId,
                        colorArgb = el.colorArgb,
                        strokeWidth = el.strokeWidth,
                        alpha = el.alpha,
                        text = el.text,
                        posX = el.position.x,
                        posY = el.position.y,
                        fontSizeWorld = el.fontSizeWorld,
                        hasBackdrop = el.hasBackdrop
                    )
                }
            }
        )
        return adapter.toJson(dto)
    }

    fun decode(jsonString: String): SerializedCanvasPayload {
        val dto = adapter.fromJson(jsonString) ?: CanvasDocumentDto()
        val canvasStyle = runCatching { CanvasStyle.valueOf(dto.canvasStyle) }
            .getOrDefault(CanvasStyle.DARK_BOARD)

        val layers = dto.layers.map { l ->
            CanvasLayer(
                id = l.id,
                name = l.name,
                isVisible = l.isVisible,
                isLocked = l.isLocked,
                opacity = l.opacity
            )
        }.ifEmpty { listOf(CanvasLayer(id = 1L, name = "Layer 1")) }

        val elements = dto.elements.mapNotNull { el ->
            when (el.type) {
                "ink" -> DrawingElement.InkStroke(
                    id = el.id,
                    layerId = el.layerId,
                    points = (el.points ?: emptyList()).mapNotNull { pair ->
                        if (pair.size >= 2) Offset(pair[0], pair[1]) else null
                    },
                    colorArgb = el.colorArgb,
                    strokeWidth = el.strokeWidth,
                    alpha = el.alpha,
                    isHighlighter = el.isHighlighter,
                    isCalligraphy = el.isCalligraphy,
                    isDashed = el.isDashed
                )
                "shape" -> DrawingElement.ShapeElement(
                    id = el.id,
                    layerId = el.layerId,
                    shapeType = runCatching { ShapeType.valueOf(el.shapeType ?: "") }
                        .getOrDefault(ShapeType.LINE),
                    start = Offset(el.startX ?: 0f, el.startY ?: 0f),
                    end = Offset(el.endX ?: 0f, el.endY ?: 0f),
                    colorArgb = el.colorArgb,
                    strokeWidth = el.strokeWidth,
                    alpha = el.alpha,
                    isFilled = el.isFilled,
                    isDashed = el.isDashed
                )
                "text" -> DrawingElement.TextElement(
                    id = el.id,
                    layerId = el.layerId,
                    text = el.text ?: "",
                    position = Offset(el.posX ?: 0f, el.posY ?: 0f),
                    fontSizeWorld = el.fontSizeWorld ?: 30f,
                    colorArgb = el.colorArgb,
                    strokeWidth = el.strokeWidth,
                    alpha = el.alpha,
                    hasBackdrop = el.hasBackdrop
                )
                else -> null
            }
        }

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
            version = 1,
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
            undoStack = draft.undoStack.takeLast(25).map { snapshot -> snapshot.map { it.toDto() } },
            redoStack = draft.redoStack.takeLast(25).map { snapshot -> snapshot.map { it.toDto() } },
            updatedAt = draft.updatedAt
        )
        return draftAdapter.toJson(dto)
    }

    fun decodeDraft(jsonString: String): SerializedWhiteboardDraft? {
        val dto = runCatching { draftAdapter.fromJson(jsonString) }.getOrNull() ?: return null
        val canvasStyle = runCatching { CanvasStyle.valueOf(dto.canvasStyle) }
            .getOrDefault(CanvasStyle.DARK_BOARD)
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
            isDashed = isDashed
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
            isDashed = isDashed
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
    }

    private fun ElementDto.toDomain(): DrawingElement? = when (type) {
        "ink" -> DrawingElement.InkStroke(
            id = id,
            layerId = layerId,
            points = (points ?: emptyList()).mapNotNull { pair ->
                if (pair.size >= 2) Offset(pair[0], pair[1]) else null
            },
            colorArgb = colorArgb,
            strokeWidth = strokeWidth,
            alpha = alpha,
            isHighlighter = isHighlighter,
            isCalligraphy = isCalligraphy,
            isDashed = isDashed
        )
        "shape" -> DrawingElement.ShapeElement(
            id = id,
            layerId = layerId,
            shapeType = runCatching { ShapeType.valueOf(shapeType ?: "") }.getOrDefault(ShapeType.LINE),
            start = Offset(startX ?: 0f, startY ?: 0f),
            end = Offset(endX ?: 0f, endY ?: 0f),
            colorArgb = colorArgb,
            strokeWidth = strokeWidth,
            alpha = alpha,
            isFilled = isFilled,
            isDashed = isDashed
        )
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
        else -> null
    }
}
