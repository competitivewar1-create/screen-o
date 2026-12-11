package com.example.model

import android.graphics.Bitmap
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toArgb
import com.example.ui.theme.ChalkWhite
import com.example.ui.theme.InkBlack
import com.example.ui.theme.StickyNoteColors
import com.example.ui.theme.VioletPrimary

enum class AppDestination {
    ONBOARDING,
    HOME,
    WHITEBOARD,
    PDF_EDITOR,
    NOTEBOOK_EDITOR,
    SCREEN_ANNOTATION,
    FRIEND_ROOM,
    PERSONALIZE,
    ALL_FEATURES,
    PREMIUM,
    FUTURE_FEATURES,
    CAPTURE_VAULT,
}

enum class CanvasWorkspaceMode(val label: String) {
    DRAWING_STUDIO("Drawing Studio"),
    INFINITE_WHITEBOARD("Infinite Whiteboard"),
    SCREENSHOT_MARKUP("Screen Markup"),
}

enum class DocumentSortOrder(val label: String) {
    DATE_DESC("Recent"),
    NAME_ASC("Name A-Z"),
    TYPE("Type"),
}

enum class HomeFilterType(val label: String) {
    ALL("All"),
    NOTEBOOKS("Notebooks"),
    DRAWINGS("Drawings"),
    WHITEBOARDS("Whiteboards"),
    PDFS("PDFs"),
    FAVORITES("Favorites"),
}

enum class PaperSize(val label: String, val ratioWidth: Float, val ratioHeight: Float) {
    INFINITE("Infinite", 0f, 0f),
    A4("A4 Portrait", 1f, 1.414f),
    LETTER("US Letter", 8.5f, 11f),
    SLIDE_16_9("16:9 Slide", 16f, 9f),
}

enum class HomeTab {
    STUDIO,
    PDF_STUDIO,
    NOTEBOOKS,
    STUDY_TIMER,
}

enum class AppThemeMode {
    LIGHT,
    DARK,
    SYSTEM,
}

enum class InputDrawMode {
    FINGER_AND_PEN,
    PEN_ONLY,
}

enum class AppLanguage(val code: String, val nativeLabel: String) {
    EN("en", "English"),
    ES("es", "Español"),
    FR("fr", "Français"),
    DE("de", "Deutsch"),
    HI("hi", "हिन्दी"),
}

enum class DrawingTool {
    PAN,
    PEN,
    CALLIGRAPHY,
    HIGHLIGHTER,
    SHAPE,
    TEXT,
    STICKY_NOTE,
    ERASER,
    LASER,
    LASSO,
    STICKER,
}

enum class PenStyle(val isPremium: Boolean, val displayLabel: String = "") {
    NORMAL(false, "Ballpoint"),
    FOUNTAIN(false, "Fountain"),
    CALLIGRAPHY(false, "Calligraphy"),
    PENCIL(false, "Pencil"),
    BRUSH(false, "Brush");

    val uiLabel: String
        get() = displayLabel.ifBlank { name.lowercase().replaceFirstChar { it.uppercase() } }
}

enum class LinePattern {
    SOLID,
    DASHED,
    DOTTED,
}

enum class LaserMode {
    SINGLE_COLOR,
    RAINBOW,
}

enum class EraserMode {
    PIXEL,
    STROKE,
    CLEAR_ALL,
}

enum class ShapeType {
    LINE,
    ARROW,
    DOUBLE_ARROW,
    CONNECTOR,
    UNDERLINE,
    RECTANGLE,
    OVAL,
}

enum class CanvasStyle(val isPremium: Boolean) {
    PAPER(false),
    RULED(false),
    DRAFT_GRID(false),
    DOT_GRID(false),
    ISOMETRIC(false),
    CORNELL(false),
    MUSIC_STAFF(false),
    BLUEPRINT(false),
    DARK_BOARD(false),
}

enum class OverlayPaperStyle(val isPremium: Boolean) {
    TRANSPARENT(false),
    BLANK(false),
    LINED(false),
    GRID(false),
    DOT_MATRIX(true),
    ISOMETRIC(true),
    CORNELL(true),
    MUSIC_STAFF(true),
    BLUEPRINT(true),
}

enum class CaptureKind(val label: String) {
    SCREEN("Screen"),
    PAPER("Paper"),
}

data class OverlayCaptureItem(
    val id: String,
    val title: String,
    val kind: CaptureKind,
    val filePath: String,
    val paperColorArgb: Int?,
    val createdAt: Long,
    val width: Int,
    val height: Int,
)

val overlayPaperColorOptions: List<Pair<String, Int>> = listOf(
    "Ivory" to 0xFFFAF8F2.toInt(),
    "White" to 0xFFFFFFFF.toInt(),
    "Mint" to 0xFFE6F4EA.toInt(),
    "Cream" to 0xFFFEF3C7.toInt(),
    "Sky" to 0xFFE0F2FE.toInt(),
    "Lavender" to 0xFFF3E8FF.toInt(),
    "Slate" to 0xFF1E293B.toInt(),
    "Obsidian" to 0xFF0F172A.toInt(),
    "Blueprint" to 0xFF0E2942.toInt(),
)

enum class ToolbarItemId(val shortLabel: String, val iconGlyph: String) {
    HAND("Hand", "✋"),
    PEN("Pen", "✎"),
    HIGHLIGHTER("Hi", "🖍"),
    PAPER("Paper", "📄"),
    ERASER("Erase", "⌫"),
    UNDO("Undo", "↩"),
    MORE("More", "•••"),
    FOUNTAIN("Fountain", "✒"),
    CALLIGRAPHY("Callig", "🖋"),
    PENCIL("Pencil", "✏"),
    LASER("Laser", "🔴"),
    RAINBOW_LASER("Rainbow", "🌈"),
    LASSO("Lasso", "➰"),
    LINE("Line", "╱"),
    ARROW("Arrow", "↗"),
    DOUBLE_ARROW("2-Way", "↔"),
    RECT("Rect", "▭"),
    CIRCLE("Circle", "◯"),
    TEXT("Text", "T"),
    STICKERS("Sticker", "⭐"),
    PIXEL_ERASER("PxErase", "🩹"),
    CLEAR_ALL("Clear", "🗑"),
    REDO("Redo", "↪"),
    RULER("Ruler", "📏"),
    AUTO_CORRECT("AutoTxt", "✍"),
    PALETTE("Color", "🎨"),
    TIMER("Timer", "⏱"),
    HIDE_INK("Ink", "👁"),
    SCREENSHOT("Snap", "📸"),
}

val defaultToolbarOrder: List<ToolbarItemId> = listOf(
    ToolbarItemId.HAND,
    ToolbarItemId.PEN,
    ToolbarItemId.HIGHLIGHTER,
    ToolbarItemId.PAPER,
    ToolbarItemId.ERASER,
    ToolbarItemId.UNDO,
    ToolbarItemId.MORE,
)

enum class StylusQuickMenuAction(
    val shortLabel: String,
    val glyph: String,
    val category: String,
) {
    PEN("Pen", "✎", "Tool"),
    HIGHLIGHTER("Hi-Lite", "🖍", "Tool"),
    ERASER("Eraser", "⌫", "Tool"),
    LASSO("Lasso", "➰", "Tool"),
    LASER("Laser", "🔴", "Tool"),
    LINE("Line", "╱", "Shape"),
    ARROW("Arrow", "↗", "Shape"),
    RECTANGLE("Rect", "▭", "Shape"),
    CIRCLE("Circle", "◯", "Shape"),
    TEXT("Text", "T", "Smart"),
    STICKER("Sticker", "⭐", "Smart"),
    PAN("Hand", "✋", "Navigate"),
    UNDO("Undo", "↩", "Action"),
    REDO("Redo", "↪", "Action"),
    TOGGLE_FULLSCREEN("UI Bar", "⛶", "Workspace"),
    RULER("Ruler", "📏", "Guide"),
    AUTO_CORRECT("AutoTxt", "✍", "Smart"),
    CLEAR("Clear", "🗑", "Action"),
}

val defaultStylusQuickMenuActions: List<StylusQuickMenuAction> = listOf(
    StylusQuickMenuAction.PEN,
    StylusQuickMenuAction.HIGHLIGHTER,
    StylusQuickMenuAction.ERASER,
    StylusQuickMenuAction.ARROW,
    StylusQuickMenuAction.LASSO,
    StylusQuickMenuAction.TEXT,
    StylusQuickMenuAction.UNDO,
    StylusQuickMenuAction.TOGGLE_FULLSCREEN,
)

val defaultStylusQuickMenuColors: List<Int> = listOf(
    0xFF6D5BD0.toInt(),
    0xFF1D1C22.toInt(),
    0xFFE05D44.toInt(),
    0xFFD99126.toInt(),
    0xFF2563EB.toInt(),
    0xFF2E8B6E.toInt(),
)

enum class ToolbarDockEdge {
    FLOAT,
    LEFT,
    RIGHT,
    TOP,
    BOTTOM,
}

enum class ToolbarSize {
    SMALL,
    MEDIUM,
    LARGE,
}

enum class FloatingButtonStyle(
    val displayName: String,
    val subtitle: String,
    val glyph: String,
) {
    SPLIT_CAPSULE("Split Hub", "Quick Hub pill + Expand bar toggle", "🎛"),
    GLASS_PILL("Glass Pill", "Sleek frosted pill with tool & status", "💊"),
    ORB_BUBBLE("Assistive Orb", "Concentric round orb with color halo", "🔘"),
    NEON_RING("Neon Halo", "Glowing minimal ring for fullscreen", "💠"),
    EDGE_HANDLE("Edge Tab", "Slim edge handle docked neatly aside", "▎◀"),
    MINI_DOCK("Quick Strip", "Live Pen, Erase, Capture, Hub & Bar", "⚡"),
}

enum class MascotId(val displayName: String, val isPremium: Boolean) {
    TEAL_FOX("Teal Fox", false),
    CLOUD_OWL("Cloud Owl", false),
    INK_FROG("Ink Frog", false),
    MINT_PANDA("Mint Panda", false),
    STAR_CAT("Star Cat", false),
    ROBO_NIB("Robo Nib", true),
    ASTRO_DUCK("Astro Duck", true),
    DRAGON_BRUSH("Dragon Brush", true),
    CYBER_KOI("Cyber Koi", true),
    CORGI_ARTIST("Corgi Artist", true),
    CRYSTAL_AXOLOTL("Crystal Axolotl", true),
    GOLD_PHOENIX("Golden Phoenix", true),
}

data class SavedPenPreset(
    val id: String,
    val name: String,
    val colorArgb: Int,
    val penStyle: PenStyle,
    val linePattern: LinePattern,
    val strokeWidth: Float,
    val gradientEndColorArgb: Int? = null,
)

data class SavedColorPalette(
    val id: String,
    val name: String,
    val colorsArgb: List<Int>,
)

data class CustomThemeConfig(
    val enabled: Boolean = false,
    val name: String = "Custom Violet",
    val primaryArgb: Int = 0xFF6D5BD0.toInt(),
    val backgroundArgb: Int = 0xFFFAF9F6.toInt(),
    val surfaceArgb: Int = 0xFFFFFFFF.toInt(),
    val isDark: Boolean = false,
)

enum class HandwritingLanguageOption(val tag: String, val displayLabel: String) {
    AUTO("auto", "Auto (Any)"),
    EN("en-US", "English"),
    HI("hi", "हिन्दी (Hindi)"),
    ES("es", "Español"),
    FR("fr", "Français"),
    DE("de", "Deutsch"),
    AR("ar", "العربية"),
    JA("ja", "日本語"),
    KO("ko", "한국어"),
    ZH("zh", "中文"),
    PT("pt", "Português"),
    RU("ru", "Русский"),
}

data class PendingHandwritingResult(
    val sourceStrokeIds: Set<Long>,
    val rawText: String,
    val correctedText: String,
    val languageTag: String,
    val worldX: Float,
    val worldY: Float,
    val fontSizeWorld: Float,
    val colorArgb: Int,
    val usedMlKit: Boolean,
)

data class RulerState(
    val isVisible: Boolean = false,
    val centerWorld: Offset = Offset.Zero,
    val angleDegrees: Float = 0f,
    val lengthWorld: Float = 540f,
)

data class LassoSelection(
    val selectedIds: Set<Long>,
    val minX: Float,
    val minY: Float,
    val maxX: Float,
    val maxY: Float,
)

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
        val penStyle: PenStyle = if (isCalligraphy) PenStyle.CALLIGRAPHY else PenStyle.NORMAL,
        val linePattern: LinePattern = if (isDashed) LinePattern.DASHED else LinePattern.SOLID,
        val isLaser: Boolean = false,
        val isRainbow: Boolean = false,
        val createdAtMs: Long = 0L,
        val gradientEndColorArgb: Int? = null,
        val pointPressures: List<Float> = emptyList(),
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
        val linePattern: LinePattern = if (isDashed) LinePattern.DASHED else LinePattern.SOLID,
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

    data class StickerElement(
        override val id: Long,
        override val layerId: Long,
        val glyph: String,
        val position: Offset,
        val sizeWorld: Float = 56f,
        override val colorArgb: Int = 0,
        override val strokeWidth: Float = 2f,
    ) : DrawingElement

    data class StickyNoteElement(
        override val id: Long,
        override val layerId: Long,
        val text: String,
        val position: Offset,
        val widthWorld: Float = 240f,
        val heightWorld: Float = 188f,
        override val colorArgb: Int = 0xFFFEF3C7.toInt(),
        val textColorArgb: Int = 0xFF1D1C22.toInt(),
        override val strokeWidth: Float = 2f,
    ) : DrawingElement

    data class ImageElement(
        override val id: Long,
        override val layerId: Long,
        val localPath: String,
        val position: Offset,
        val widthWorld: Float = 360f,
        val heightWorld: Float = 260f,
        val alpha: Float = 1f,
        override val colorArgb: Int = 0,
        override val strokeWidth: Float = 2f,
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

data class StickyNoteDraftState(
    val worldPosition: Offset,
    val editingElementId: Long? = null,
    val initialText: String = "",
    val initialColorArgb: Int = StickyNoteColors.first().toArgb(),
)

data class SavedDrawingSummary(
    val id: Long,
    val title: String,
    val updatedAt: Long,
    val elementCount: Int,
    val canvasStyle: CanvasStyle,
    val thumbnailPath: String?,
    val folderId: Long? = null,
    val isFavorite: Boolean = false,
    val workspaceMode: CanvasWorkspaceMode = CanvasWorkspaceMode.INFINITE_WHITEBOARD,
)

data class WhiteboardDraftSummary(
    val title: String,
    val elementCount: Int,
    val updatedAt: Long,
    val hasPhoto: Boolean,
)

data class NotebookFolderSummary(
    val id: Long,
    val name: String,
    val colorArgb: Int,
    val notebookCount: Int,
    val updatedAt: Long,
)

data class NotebookSummary(
    val id: Long,
    val folderId: Long?,
    val title: String,
    val subject: String,
    val coverColorArgb: Int,
    val pageCount: Int,
    val updatedAt: Long,
    val isFavorite: Boolean = false,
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
    val folderId: Long? = null,
    val isFavorite: Boolean = false,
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

enum class HomeWorkspaceModule(val title: String, val subtitle: String) {
    OVERLAY("Floating Overlay", "Draw over any app or screen"),
    WHITEBOARD("Whiteboard Canvas", "Infinite paper, layers & vector tools"),
    PDF_STUDIO("PDF Studio", "Annotate, highlight & export PDFs"),
    NOTEBOOKS("Smart Notebooks", "Folders, ruled pages & PDF merge"),
    STUDY_TIMER("Focus Timer", "Pomodoro timer & daily study log"),
    FRIEND_ROOM("Draw Together", "Local live room & shared strokes"),
}

enum class WorkspaceProfile(
    val title: String,
    val subtitle: String,
    val glyph: String,
    val modules: List<HomeWorkspaceModule>,
) {
    FULL_STUDIO(
        title = "Full Studio",
        subtitle = "All 6 workspaces enabled",
        glyph = "✨",
        modules = HomeWorkspaceModule.entries.toList()
    ),
    TEACHER_MODE(
        title = "Teacher Mode",
        subtitle = "Overlay, Whiteboard & Captures",
        glyph = "🎓",
        modules = listOf(
            HomeWorkspaceModule.OVERLAY,
            HomeWorkspaceModule.WHITEBOARD,
            HomeWorkspaceModule.PDF_STUDIO,
            HomeWorkspaceModule.NOTEBOOKS,
        )
    ),
    STUDENT_MODE(
        title = "Student Mode",
        subtitle = "PDFs, Notebooks & Focus Timer",
        glyph = "📚",
        modules = listOf(
            HomeWorkspaceModule.PDF_STUDIO,
            HomeWorkspaceModule.NOTEBOOKS,
            HomeWorkspaceModule.STUDY_TIMER,
            HomeWorkspaceModule.OVERLAY,
        )
    ),
    MINIMAL_PEN(
        title = "Minimal Pen",
        subtitle = "Fast Floating Hub + Screen Capture",
        glyph = "⚡",
        modules = listOf(
            HomeWorkspaceModule.OVERLAY,
            HomeWorkspaceModule.WHITEBOARD,
        )
    ),
}

data class RecordedLessonItem(
    val id: String,
    val title: String,
    val filePath: String,
    val durationMs: Long,
    val hasAudio: Boolean,
    val createdAt: Long,
)

val defaultEnabledHomeModules: List<HomeWorkspaceModule> = HomeWorkspaceModule.entries.toList()

data class PersonalizationSettings(
    val themeMode: AppThemeMode = AppThemeMode.LIGHT,
    val language: AppLanguage = AppLanguage.EN,
    val inputDrawMode: InputDrawMode = InputDrawMode.FINGER_AND_PEN,
    val palmRejectionEnabled: Boolean = true,
    val penButtonEraserEnabled: Boolean = true,
    val fingerScrollEnabled: Boolean = true,
    val penShortcutRingEnabled: Boolean = true,
    val toolbarOrder: List<ToolbarItemId> = defaultToolbarOrder,
    val toolbarSize: ToolbarSize = ToolbarSize.MEDIUM,
    val toolbarDockEdge: ToolbarDockEdge = ToolbarDockEdge.FLOAT,
    val toolbarOpacity: Float = 0.78f,
    val smartAutoFadeToolbar: Boolean = true,
    val shrinkToolbarToTwoTools: Boolean = false,
    val clearOnSwitchToHand: Boolean = false,
    val selectedMascot: MascotId = MascotId.TEAL_FOX,
    val showMascotBubble: Boolean = true,
    val autoCorrectHandwriting: Boolean = false,
    val handwritingLanguageTag: String = HandwritingLanguageOption.AUTO.tag,
    val customTheme: CustomThemeConfig = CustomThemeConfig(),
    val myPens: List<SavedPenPreset> = defaultPenPresets(),
    val savedPalettes: List<SavedColorPalette> = defaultColorPalettes(),
    val customStickers: List<String> = defaultCustomStickers(),
    val schemaVersion: Int = 4,
    val penBoxLayoutEnabled: Boolean = true,
    val featureFlags: com.example.platform.FeatureFlags = com.example.platform.FeatureFlags(),
    val stylusQuickMenuActions: List<StylusQuickMenuAction> = defaultStylusQuickMenuActions,
    val stylusQuickMenuColors: List<Int> = defaultStylusQuickMenuColors,
    val enabledHomeModules: List<HomeWorkspaceModule> = defaultEnabledHomeModules,
    val overlayPaperColorArgb: Int = 0xFFFAF8F2.toInt(),
    val overlayPaperAlpha: Float = 0.92f,
    val floatingButtonStyle: FloatingButtonStyle = FloatingButtonStyle.SPLIT_CAPSULE,
    val floatingButtonSizeDp: Int = 54,
    val floatingButtonOpacity: Float = 0.90f,
    val floatingButtonAccentArgb: Int = 0xFF6D5BD0.toInt(),
    val floatingButtonShowLabel: Boolean = true,
    val floatingButtonEdgeSnap: Boolean = true,
    val floatingButtonDoubleTapToggle: Boolean = true,
    val workspaceProfile: WorkspaceProfile = WorkspaceProfile.FULL_STUDIO,
    val strokeStabilizerAmount: Float = 0.45f,
    val pressureCurveIntensity: Float = 1.0f,
    val defaultPenStyle: PenStyle = PenStyle.NORMAL,
    val defaultPenColorArgb: Int = 0xFF1D1C22.toInt(),
    val defaultPenThickness: Float = 6f,
    val defaultPaperTemplate: CanvasStyle = CanvasStyle.RULED,
    val autosaveEnabled: Boolean = true,
    val exportScaleMultiplier: Float = 2.0f,
    val exportDefaultFormat: String = "PNG",
    val dashboardGridView: Boolean = true,
)

fun defaultPenPresets(): List<SavedPenPreset> = listOf(
    SavedPenPreset("violet_fineliner", "Violet Fineliner", VioletPrimary.toArgb(), PenStyle.NORMAL, LinePattern.SOLID, 6f),
    SavedPenPreset("ink_black", "Charcoal Ink", InkBlack.toArgb(), PenStyle.FOUNTAIN, LinePattern.SOLID, 5f),
    SavedPenPreset("coral_dash", "Coral Sketch", 0xFFE05D44.toInt(), PenStyle.BRUSH, LinePattern.SOLID, 9f),
)

fun defaultColorPalettes(): List<SavedColorPalette> = listOf(
    SavedColorPalette(
        id = "minimal_studio",
        name = "Minimal Violet",
        colorsArgb = listOf(0xFF1D1C22.toInt(), 0xFF6D5BD0.toInt(), 0xFFA190FF.toInt(), 0xFFE05D44.toInt(), 0xFF2E8B6E.toInt())
    ),
    SavedColorPalette(
        id = "warm_study",
        name = "Warm Editorial",
        colorsArgb = listOf(0xFF2E2C36.toInt(), 0xFFD99126.toInt(), 0xFF2563EB.toInt(), 0xFF2E8B6E.toInt(), 0xFFDB2777.toInt())
    ),
)

fun defaultCustomStickers(): List<String> = listOf("⭐", "💡", "✅", "📌", "🎯", "🔖", "✨", "👏")

data class PanDrawUiState(
    val currentDestination: AppDestination = AppDestination.HOME,
    val activeHomeTab: HomeTab = HomeTab.STUDIO,
    val workspaceMode: CanvasWorkspaceMode = CanvasWorkspaceMode.INFINITE_WHITEBOARD,
    val themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    val currentDrawingId: Long? = null,
    val currentDrawingTitle: String = "Untitled Board",
    val currentFolderId: Long? = null,
    val isFavorite: Boolean = false,
    val lastAutoSavedAt: Long? = null,
    val layers: List<CanvasLayer> = listOf(CanvasLayer(id = 1L, name = "Layer 1")),
    val activeLayerId: Long = 1L,
    val elements: List<DrawingElement> = emptyList(),
    val activeElement: DrawingElement? = null,
    val undoStack: List<List<DrawingElement>> = emptyList(),
    val redoStack: List<List<DrawingElement>> = emptyList(),
    val activeTool: DrawingTool = DrawingTool.PEN,
    val activePenStyle: PenStyle = PenStyle.NORMAL,
    val activeLinePattern: LinePattern = LinePattern.SOLID,
    val laserMode: LaserMode = LaserMode.SINGLE_COLOR,
    val eraserMode: EraserMode = EraserMode.STROKE,
    val activeShape: ShapeType = ShapeType.ARROW,
    val activeSticker: String = "⭐",
    val activeStickyColorArgb: Int = 0xFFFEF3C7.toInt(),
    val shapeFilled: Boolean = false,
    val shapeAspectLocked: Boolean = false,
    val dashedStroke: Boolean = false,
    val snapToGrid: Boolean = false,
    val angleSnap15: Boolean = true,
    val showMinimap: Boolean = true,
    val selectedColor: Color = VioletPrimary,
    val inkOpacity: Float = 1f,
    val highlighterOpacity: Float = 0.36f,
    val recentColors: List<Color> = emptyList(),
    val penWidth: Float = 6f,
    val calligraphyWidth: Float = 10f,
    val highlighterWidth: Float = 26f,
    val shapeWidth: Float = 6f,
    val eraserWidth: Float = 28f,
    val textFontSize: Float = 30f,
    val canvasStyle: CanvasStyle = CanvasStyle.PAPER,
    val paperSize: PaperSize = PaperSize.INFINITE,
    val gradientInkEnabled: Boolean = false,
    val gradientSecondaryColor: Color = Color(0xFF7B8EE0),
    val recognizedShapeSuggestion: com.example.platform.RecognizedShapeCandidate? = null,
    val documentVersions: List<com.example.data.local.DocumentVersionEntity> = emptyList(),
    val zoom: Float = 1f,
    val panOffset: Offset = Offset.Zero,
    val hasInitializedViewport: Boolean = false,
    val overlayPhoto: OverlayPhoto? = null,
    val isOverlayActive: Boolean = false,
    val isCanvasLocked: Boolean = false,
    val isDrawingVisible: Boolean = true,
    val isToolbarMinimized: Boolean = false,
    val isUiHidden: Boolean = false,
    val isScreenshotCountdownActive: Boolean = false,
    val hasInteracted: Boolean = false,
    val eraserCursorWorld: Offset? = null,
    val pendingTextDraft: TextDraftState? = null,
    val pendingStickyDraft: StickyNoteDraftState? = null,
    val selectedObjectId: Long? = null,
    val lassoSelection: LassoSelection? = null,
    val lassoPolygon: List<Offset> = emptyList(),
    val rulerState: RulerState = RulerState(),
    val autoCorrectPenEnabled: Boolean = false,
    val handwritingLanguageTag: String = HandwritingLanguageOption.AUTO.tag,
    val pendingHandwriting: PendingHandwritingResult? = null,
    val isExporting: Boolean = false,
    val isSavingHistory: Boolean = false,
) {
    val canUndo: Boolean get() = undoStack.isNotEmpty()
    val canRedo: Boolean get() = redoStack.isNotEmpty()

    val activeLayer: CanvasLayer?
        get() = layers.firstOrNull { it.id == activeLayerId } ?: layers.firstOrNull()

    val activeStrokeWidth: Float
        get() = when (activeTool) {
            DrawingTool.PEN, DrawingTool.PAN, DrawingTool.LASER -> penWidth
            DrawingTool.CALLIGRAPHY -> calligraphyWidth
            DrawingTool.HIGHLIGHTER -> highlighterWidth
            DrawingTool.SHAPE -> shapeWidth
            DrawingTool.ERASER -> eraserWidth
            DrawingTool.TEXT -> textFontSize
            DrawingTool.LASSO, DrawingTool.STICKER, DrawingTool.STICKY_NOTE -> penWidth
        }

    val defaultColorArgb: Int get() = selectedColor.toArgb()
}
