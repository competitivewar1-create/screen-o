package com.example.model

import android.graphics.Bitmap
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toArgb
import com.example.ui.theme.ChalkWhite

enum class AppDestination {
    HOME,
    WHITEBOARD,
    PDF_EDITOR,
    NOTEBOOK_EDITOR,
}

enum class HomeTab {
    STUDIO,
    PDF_STUDIO,
    NOTEBOOKS,
    STUDY_TIMER,
}

enum class AppThemeMode {
    DARK,
    LIGHT,
    SYSTEM,
}

enum class DrawingTool {
    PAN,
    PEN,
    CALLIGRAPHY,
    HIGHLIGHTER,
    SHAPE,
    TEXT,
    ERASER,
}

enum class ShapeType {
    LINE,
    ARROW,
    DOUBLE_ARROW,
    RECTANGLE,
    OVAL,
}

enum class CanvasStyle {
    DARK_BOARD,
    BLUEPRINT,
    DOT_GRID,
    DRAFT_GRID,
    RULED,
    PAPER,
}

data class CanvasLayer(
    val id: Long,
    val name: String,
    val isVisible: Boolean = true,
    val isLocked: Boolean = false,
    val opacity: Float = 1f,
)

sealed interface DrawingElement {
    val id: Long
    val layerId: Long
    val colorArgb: Int
    val strokeWidth: Float

    data class InkStroke(
        override val id: Long,
        override val layerId: Long,
        val points: List<Offset>,
        override val colorArgb: Int,
        override val strokeWidth: Float,
        val alpha: Float = 1f,
        val isHighlighter: Boolean = false,
        val isCalligraphy: Boolean = false,
        val isDashed: Boolean = false,
    ) : DrawingElement

    data class ShapeElement(
        override val id: Long,
        override val layerId: Long,
        val shapeType: ShapeType,
        val start: Offset,
        val end: Offset,
        override val colorArgb: Int,
        override val strokeWidth: Float,
        val alpha: Float = 1f,
        val isFilled: Boolean = false,
        val isDashed: Boolean = false,
    ) : DrawingElement

    data class TextElement(
        override val id: Long,
        override val layerId: Long,
        val text: String,
        val position: Offset,
        val fontSizeWorld: Float = 30f,
        override val colorArgb: Int,
        override val strokeWidth: Float = 2f,
        val alpha: Float = 1f,
        val hasBackdrop: Boolean = true,
    ) : DrawingElement
}

data class OverlayPhoto(
    val bitmap: Bitmap,
    val imageBitmap: ImageBitmap,
    val worldWidth: Float,
    val worldHeight: Float,
    val opacity: Float = 1f,
    val isVisible: Boolean = true,
    val localPath: String? = null,
)

data class TextDraftState(
    val worldPosition: Offset,
    val editingElementId: Long? = null,
    val initialText: String = "",
    val initialFontSize: Float = 30f,
    val initialHasBackdrop: Boolean = true,
)

data class SavedDrawingSummary(
    val id: Long,
    val title: String,
    val updatedAt: Long,
    val elementCount: Int,
    val canvasStyle: CanvasStyle,
    val thumbnailPath: String?,
)

data class PanDrawUiState(
    val currentDestination: AppDestination = AppDestination.HOME,
    val activeHomeTab: HomeTab = HomeTab.STUDIO,
    val themeMode: AppThemeMode = AppThemeMode.DARK,
    val currentDrawingId: Long? = null,
    val currentDrawingTitle: String = "Untitled Sketch",
    val lastAutoSavedAt: Long? = null,
    val layers: List<CanvasLayer> = listOf(CanvasLayer(id = 1L, name = "Layer 1")),
    val activeLayerId: Long = 1L,
    val elements: List<DrawingElement> = emptyList(),
    val activeElement: DrawingElement? = null,
    val undoStack: List<List<DrawingElement>> = emptyList(),
    val redoStack: List<List<DrawingElement>> = emptyList(),
    val activeTool: DrawingTool = DrawingTool.PEN,
    val activeShape: ShapeType = ShapeType.ARROW,
    val shapeFilled: Boolean = false,
    val shapeAspectLocked: Boolean = false,
    val dashedStroke: Boolean = false,
    val snapToGrid: Boolean = false,
    val showMinimap: Boolean = true,
    val selectedColor: Color = ChalkWhite,
    val inkOpacity: Float = 1f,
    val highlighterOpacity: Float = 0.36f,
    val recentColors: List<Color> = emptyList(),
    val penWidth: Float = 6f,
    val calligraphyWidth: Float = 10f,
    val highlighterWidth: Float = 26f,
    val shapeWidth: Float = 6f,
    val eraserWidth: Float = 28f,
    val textFontSize: Float = 30f,
    val canvasStyle: CanvasStyle = CanvasStyle.DARK_BOARD,
    val zoom: Float = 1f,
    val panOffset: Offset = Offset.Zero,
    val hasInitializedViewport: Boolean = false,
    val overlayPhoto: OverlayPhoto? = null,
    val isOverlayActive: Boolean = false,
    val isCanvasLocked: Boolean = false,
    val isDrawingVisible: Boolean = true,
    val isToolbarMinimized: Boolean = false,
    val isUiHidden: Boolean = false,
    val hasInteracted: Boolean = false,
    val eraserCursorWorld: Offset? = null,
    val pendingTextDraft: TextDraftState? = null,
    val isExporting: Boolean = false,
    val isSavingHistory: Boolean = false,
) {
    val canUndo: Boolean get() = undoStack.isNotEmpty()
    val canRedo: Boolean get() = redoStack.isNotEmpty()

    val activeLayer: CanvasLayer?
        get() = layers.firstOrNull { it.id == activeLayerId } ?: layers.firstOrNull()

    val activeStrokeWidth: Float
        get() = when (activeTool) {
            DrawingTool.PEN, DrawingTool.PAN -> penWidth
            DrawingTool.CALLIGRAPHY -> calligraphyWidth
            DrawingTool.HIGHLIGHTER -> highlighterWidth
            DrawingTool.SHAPE -> shapeWidth
            DrawingTool.ERASER -> eraserWidth
            DrawingTool.TEXT -> textFontSize
        }

    val defaultColorArgb: Int get() = selectedColor.toArgb()
}

data class WhiteboardDraftSummary(
    val title: String,
    val elementCount: Int,
    val updatedAt: Long,
    val hasPhoto: Boolean,
)

data class NotebookSummary(
    val id: Long,
    val title: String,
    val subject: String,
    val coverColorArgb: Int,
    val pageCount: Int,
    val updatedAt: Long,
)

data class NotebookPageData(
    val id: Long,
    val notebookId: Long,
    val pageIndex: Int,
    val canvasStyle: CanvasStyle,
    val payloadJson: String,
    val updatedAt: Long,
)

data class PdfDocumentSummary(
    val id: Long,
    val title: String,
    val filePath: String,
    val pageCount: Int,
    val lastOpenedPage: Int,
    val updatedAt: Long,
)

enum class TimerPhase {
    FOCUS,
    BREAK,
}

data class StudySessionRecord(
    val id: Long,
    val label: String,
    val durationMinutes: Int,
    val completedAt: Long,
    val dayKey: String,
)

data class DailyStudyBucket(
    val dayKey: String,
    val dayLabel: String,
    val totalMinutes: Int,
    val sessionCount: Int,
)

data class StudyTimerUiState(
    val phase: TimerPhase = TimerPhase.FOCUS,
    val isRunning: Boolean = false,
    val studyDurationMinutes: Int = 25,
    val breakDurationMinutes: Int = 5,
    val remainingMillis: Long = 25 * 60 * 1000L,
    val totalPhaseMillis: Long = 25 * 60 * 1000L,
    val sessionLabel: String = "Deep Study",
    val todayMinutes: Int = 0,
    val todaySessions: Int = 0,
    val streakDays: Int = 0,
    val weeklyBuckets: List<DailyStudyBucket> = emptyList(),
    val recentSessions: List<StudySessionRecord> = emptyList(),
)
