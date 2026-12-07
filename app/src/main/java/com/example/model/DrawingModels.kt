package com.example.model

import android.graphics.Bitmap
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toArgb
import com.example.ui.theme.InkBlack

enum class DrawingTool {
    PAN,
    PEN,
    HANDWRITE,
    HIGHLIGHTER,
    SHAPE,
    ERASER,
}

enum class ShapeType {
    LINE,
    ARROW,
    RECTANGLE,
    OVAL,
}

enum class CanvasStyle {
    PAPER,
    DOT_GRID,
    DRAFT_GRID,
    BLUEPRINT,
    DARK_BOARD,
}

enum class HandwritingInkStyle {
    SMOOTH_PEN,
    FOUNTAIN_NIB,
    FINE_LINER,
    BRUSH_INK,
}

enum class HandwritingMode {
    STANDARD_TEXT,
    CURSIVE,
    MATH_FORMULA,
    FORMATTED_NOTE,
}

data class HandwritingCandidate(
    val text: String,
    val label: String,
    val confidencePercent: Int,
)

data class HandwritingRecognitionResult(
    val mode: HandwritingMode,
    val candidates: List<HandwritingCandidate>,
    val isSamplePreview: Boolean,
    val notice: String? = null,
)

sealed interface RecognitionUiState {
    data object Idle : RecognitionUiState
    data object Recognizing : RecognitionUiState
    data class Success(
        val result: HandwritingRecognitionResult,
        val targetWorldAnchor: Offset,
    ) : RecognitionUiState
    data class Error(val message: String) : RecognitionUiState
}

sealed interface DrawingElement {
    val id: Long
    val colorArgb: Int
    val strokeWidth: Float

    data class InkStroke(
        override val id: Long,
        val points: List<Offset>,
        override val colorArgb: Int,
        override val strokeWidth: Float,
        val alpha: Float = 1f,
        val isHighlighter: Boolean = false,
        val inkStyle: HandwritingInkStyle = HandwritingInkStyle.SMOOTH_PEN,
    ) : DrawingElement

    data class ShapeElement(
        override val id: Long,
        val shapeType: ShapeType,
        val start: Offset,
        val end: Offset,
        override val colorArgb: Int,
        override val strokeWidth: Float,
        val alpha: Float = 1f,
    ) : DrawingElement

    data class TextElement(
        override val id: Long,
        val text: String,
        val position: Offset,
        val fontSizeWorld: Float = 28f,
        override val colorArgb: Int,
        override val strokeWidth: Float = 2f,
    ) : DrawingElement
}

data class OverlayPhoto(
    val bitmap: Bitmap,
    val imageBitmap: ImageBitmap,
    val worldWidth: Float,
    val worldHeight: Float,
    val opacity: Float = 1f,
)

data class PanDrawUiState(
    val elements: List<DrawingElement> = emptyList(),
    val activeElement: DrawingElement? = null,
    val undoStack: List<List<DrawingElement>> = emptyList(),
    val redoStack: List<List<DrawingElement>> = emptyList(),
    val activeTool: DrawingTool = DrawingTool.PEN,
    val activeShape: ShapeType = ShapeType.ARROW,
    val handwritingInkStyle: HandwritingInkStyle = HandwritingInkStyle.FOUNTAIN_NIB,
    val handwritingMode: HandwritingMode = HandwritingMode.STANDARD_TEXT,
    val recognitionUiState: RecognitionUiState = RecognitionUiState.Idle,
    val selectedColor: Color = InkBlack,
    val penWidth: Float = 6f,
    val handwriteWidth: Float = 5f,
    val highlighterWidth: Float = 26f,
    val shapeWidth: Float = 6f,
    val eraserWidth: Float = 28f,
    val canvasStyle: CanvasStyle = CanvasStyle.DOT_GRID,
    val zoom: Float = 1f,
    val panOffset: Offset = Offset.Zero,
    val hasInitializedViewport: Boolean = false,
    val overlayPhoto: OverlayPhoto? = null,
    val isOverlayActive: Boolean = false,
    val isUiHidden: Boolean = false,
    val hasInteracted: Boolean = false,
    val eraserCursorWorld: Offset? = null,
    val isExporting: Boolean = false,
) {
    val canUndo: Boolean get() = undoStack.isNotEmpty()
    val canRedo: Boolean get() = redoStack.isNotEmpty()

    val activeStrokeWidth: Float
        get() = when (activeTool) {
            DrawingTool.PEN, DrawingTool.PAN -> penWidth
            DrawingTool.HANDWRITE -> handwriteWidth
            DrawingTool.HIGHLIGHTER -> highlighterWidth
            DrawingTool.SHAPE -> shapeWidth
            DrawingTool.ERASER -> eraserWidth
        }

    val defaultColorArgb: Int get() = selectedColor.toArgb()
}
