package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.BrightnessAuto
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Circle
import androidx.compose.material.icons.filled.CompareArrows
import androidx.compose.material.icons.filled.CropSquare
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.DragIndicator
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FitScreen
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FormatUnderlined
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.NorthEast
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PanTool
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.PictureInPictureAlt
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Spellcheck
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StickyNote2
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material.icons.outlined.HorizontalRule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.AppThemeMode
import com.example.model.CanvasLayer
import com.example.model.CanvasStyle
import com.example.model.DrawingElement
import com.example.model.DrawingTool
import com.example.model.EraserMode
import com.example.model.LaserMode
import com.example.model.LinePattern
import com.example.model.OverlayPhoto
import com.example.model.PaperSize
import com.example.model.PenStyle
import com.example.model.SavedPenPreset
import com.example.model.ShapeType
import com.example.model.StickyNoteDraftState
import com.example.model.TextDraftState
import com.example.platform.RecognizedShapeCandidate
import com.example.ui.theme.CanvasBlueprintBg
import com.example.ui.theme.CanvasDarkBg
import com.example.ui.theme.CanvasPaperBg
import com.example.ui.theme.InkSwatchPalette
import com.example.ui.theme.StickyNoteColors
import androidx.compose.material3.FilterChip
import com.example.model.HandwritingLanguageOption
import com.example.model.SavedColorPalette
import com.example.model.defaultColorPalettes
import androidx.compose.runtime.mutableIntStateOf
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

enum class ActivePopover {
    NONE,
    STROKE_SIZE,
    COLOR_PALETTE,
    SHAPES,
    STICKERS,
    STUDIO_GRID,
    LAYERS,
    ZOOM_PRESETS,
    EXPORT,
}

@Composable
fun TopStudioBar(
    canUndo: Boolean,
    canRedo: Boolean,
    hasPhoto: Boolean,
    layerCount: Int,
    zoom: Float,
    isExporting: Boolean,
    isSavingHistory: Boolean,
    onNavigateHome: () -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onImportPhoto: () -> Unit,
    onToggleLayers: () -> Unit,
    onToggleStudioGrid: () -> Unit,
    onToggleZoomPresets: () -> Unit,
    onSaveHistoryRequest: () -> Unit,
    onToggleExport: () -> Unit,
    onClearRequest: () -> Unit,
    onHideUi: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 8.dp)
    ) {
        val isWide = maxWidth >= 600.dp

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = if (isWide) {
                    Modifier.weight(1f)
                } else {
                    Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState())
                },
                horizontalArrangement = if (isWide) Arrangement.SpaceBetween else Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
            // Left cluster: Back + Studio & Grid + Photo Import + Layers
            StudioPillSurface {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                ) {
                    StudioIconButton(
                        icon = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back to Home",
                        onClick = onNavigateHome,
                        testTag = "back_home_button"
                    )
                    VerticalPillDivider()
                    StudioIconButton(
                        icon = Icons.Default.Tune,
                        contentDescription = stringResource(R.string.action_canvas_style),
                        onClick = onToggleStudioGrid,
                        testTag = "studio_grid_button"
                    )
                    StudioIconButton(
                        icon = Icons.Default.AddPhotoAlternate,
                        contentDescription = stringResource(R.string.action_import_photo),
                        onClick = onImportPhoto,
                        testTag = "import_photo_button"
                    )
                    StudioIconButton(
                        icon = Icons.Default.Layers,
                        contentDescription = stringResource(R.string.action_layers),
                        onClick = onToggleLayers,
                        tint = if (hasPhoto || layerCount > 1) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                        testTag = "layers_button"
                    )
                }
            }

            // Center cluster: Undo / Redo + Architectural Tabular Zoom HUD
            StudioPillSurface {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                ) {
                    StudioIconButton(
                        icon = Icons.AutoMirrored.Filled.Undo,
                        contentDescription = stringResource(R.string.action_undo),
                        enabled = canUndo,
                        onClick = onUndo,
                        testTag = "undo_button"
                    )
                    StudioIconButton(
                        icon = Icons.AutoMirrored.Filled.Redo,
                        contentDescription = stringResource(R.string.action_redo),
                        enabled = canRedo,
                        onClick = onRedo,
                        testTag = "redo_button"
                    )
                    VerticalPillDivider()
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                        modifier = Modifier
                            .padding(horizontal = 4.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(onClick = onToggleZoomPresets)
                            .minimumInteractiveComponentSize()
                            .testTag("zoom_presets_button")
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "${(zoom * 100f).roundToInt()}%",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            // Right cluster: Save + Export + Clear
            StudioPillSurface {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                ) {
                    if (isSavingHistory) {
                        Box(
                            modifier = Modifier.size(48.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        }
                    } else {
                        StudioIconButton(
                            icon = Icons.Default.Save,
                            contentDescription = stringResource(R.string.action_save_history),
                            onClick = onSaveHistoryRequest,
                            testTag = "save_history_button"
                        )
                    }

                    if (isExporting) {
                        Box(
                            modifier = Modifier.size(48.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        }
                    } else {
                        StudioIconButton(
                            icon = Icons.Default.Share,
                            contentDescription = stringResource(R.string.action_export),
                            onClick = onToggleExport,
                            testTag = "export_button"
                        )
                    }
                    StudioIconButton(
                        icon = Icons.Default.DeleteSweep,
                        contentDescription = stringResource(R.string.action_clear_canvas),
                        onClick = onClearRequest,
                        tint = MaterialTheme.colorScheme.secondary,
                        testTag = "clear_canvas_button"
                    )
                }
            }
            }

            // Pinned Fullscreen toggle pill — always visible without horizontal scrolling
            StudioPillSurface {
                StudioIconButton(
                    icon = Icons.Default.Fullscreen,
                    contentDescription = stringResource(R.string.action_hide_ui),
                    onClick = onHideUi,
                    tint = MaterialTheme.colorScheme.primary,
                    testTag = "hide_ui_button"
                )
            }
        }
    }
}

@Composable
fun BottomStudioDock(
    activeTool: DrawingTool,
    activeShape: ShapeType,
    selectedColor: Color,
    inkOpacity: Float,
    highlighterOpacity: Float,
    activeStrokeWidth: Float,
    isToolbarMinimized: Boolean,
    isCanvasLocked: Boolean,
    isDrawingVisible: Boolean,
    isTabletLayout: Boolean,
    activePopover: ActivePopover,
    onSelectTool: (DrawingTool) -> Unit,
    onSelectShape: (ShapeType) -> Unit,
    onTogglePopover: (ActivePopover) -> Unit,
    onToggleMinimize: () -> Unit,
    onToggleCanvasLock: () -> Unit,
    onToggleDrawingVisible: () -> Unit,
    onZoomIn: () -> Unit,
    onZoomOut: () -> Unit,
    onDockDrag: (Offset) -> Unit,
    barOpacity: Float = 0.94f,
    showPenBoxQuickStrip: Boolean = false,
    onQuickSelectColor: ((Color) -> Unit)? = null,
    onQuickSelectStrokeWidth: ((Float) -> Unit)? = null,
    onToggleFullscreen: (() -> Unit)? = null,
    showStickyTool: Boolean = false,
    onInsertImage: (() -> Unit)? = null,
    showUnderlineShortcut: Boolean = false,
    onSelectUnderline: (() -> Unit)? = null,
    activePenStyle: PenStyle = PenStyle.NORMAL,
    modifier: Modifier = Modifier,
) {
    val effectiveAlpha = if (activeTool == DrawingTool.HIGHLIGHTER) highlighterOpacity else inkOpacity

    StudioPillSurface(
        alpha = barOpacity,
        modifier = modifier
            .padding(horizontal = 10.dp, vertical = 10.dp)
            .widthIn(max = if (isTabletLayout) 1060.dp else 780.dp)
    ) {
        AnimatedContent(
            targetState = isToolbarMinimized,
            label = "dock_minimize_anim"
        ) { minimized ->
            if (minimized) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    DragHandlePill(onDrag = onDockDrag)
                    StudioIconButton(
                        icon = if (isCanvasLocked) Icons.Default.Lock else Icons.Default.LockOpen,
                        contentDescription = stringResource(R.string.action_toggle_canvas_lock),
                        onClick = onToggleCanvasLock,
                        tint = if (isCanvasLocked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                        testTag = "minimized_lock_button"
                    )
                    StudioIconButton(
                        icon = if (isDrawingVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                        contentDescription = stringResource(R.string.action_toggle_ink_visibility),
                        onClick = onToggleDrawingVisible,
                        tint = if (!isDrawingVisible) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                        testTag = "minimized_visibility_button"
                    )
                    if (onToggleFullscreen != null) {
                        StudioIconButton(
                            icon = Icons.Default.Fullscreen,
                            contentDescription = stringResource(R.string.action_hide_ui),
                            onClick = onToggleFullscreen,
                            testTag = "minimized_fullscreen_button"
                        )
                    }
                    StudioIconButton(
                        icon = Icons.Default.OpenInFull,
                        contentDescription = stringResource(R.string.action_expand_toolbar),
                        onClick = onToggleMinimize,
                        tint = MaterialTheme.colorScheme.primary,
                        testTag = "expand_toolbar_button"
                    )
                }
            } else {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    if (showPenBoxQuickStrip && onQuickSelectColor != null && onQuickSelectStrokeWidth != null) {
                        PenBoxDirectQuickBar(
                            selectedColor = selectedColor,
                            activeStrokeWidth = activeStrokeWidth,
                            onQuickSelectColor = onQuickSelectColor,
                            onQuickSelectStrokeWidth = onQuickSelectStrokeWidth,
                            onOpenColorPopover = { onTogglePopover(ActivePopover.COLOR_PALETTE) },
                            onOpenPenPopover = { onTogglePopover(ActivePopover.STROKE_SIZE) }
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.22f))
                    }
                    Row(
                        modifier = Modifier
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        DragHandlePill(onDrag = onDockDrag)

                    ToolChipButton(
                        icon = Icons.Default.PanTool,
                        label = stringResource(R.string.tool_pan),
                        selected = activeTool == DrawingTool.PAN,
                        onClick = { onSelectTool(DrawingTool.PAN) },
                        testTag = "tool_pan_button"
                    )
                    NibInstrumentButton(
                        instrument = activePenStyle,
                        label = if (activePenStyle == PenStyle.NORMAL) stringResource(R.string.tool_pen) else activePenStyle.uiLabel,
                        inkColor = selectedColor,
                        selected = activeTool == DrawingTool.PEN,
                        onClick = {
                            if (activeTool == DrawingTool.PEN) {
                                onTogglePopover(ActivePopover.STROKE_SIZE)
                            } else {
                                onSelectTool(DrawingTool.PEN)
                            }
                        },
                        testTag = "tool_pen_button"
                    )
                    NibInstrumentButton(
                        instrument = PenStyle.CALLIGRAPHY,
                        label = stringResource(R.string.tool_calligraphy),
                        inkColor = selectedColor,
                        selected = activeTool == DrawingTool.CALLIGRAPHY,
                        onClick = {
                            if (activeTool == DrawingTool.CALLIGRAPHY) {
                                onTogglePopover(ActivePopover.STROKE_SIZE)
                            } else {
                                onSelectTool(DrawingTool.CALLIGRAPHY)
                            }
                        },
                        testTag = "tool_calligraphy_button"
                    )
                    HighlighterNibButton(
                        label = stringResource(R.string.tool_highlighter),
                        inkColor = selectedColor.copy(alpha = highlighterOpacity.coerceIn(0.45f, 0.9f)),
                        selected = activeTool == DrawingTool.HIGHLIGHTER,
                        onClick = {
                            if (activeTool == DrawingTool.HIGHLIGHTER) {
                                onTogglePopover(ActivePopover.STROKE_SIZE)
                            } else {
                                onSelectTool(DrawingTool.HIGHLIGHTER)
                            }
                        },
                        testTag = "tool_highlighter_button"
                    )
                    if (isTabletLayout) {
                        ToolChipButton(
                            icon = Icons.Outlined.HorizontalRule,
                            label = stringResource(R.string.shape_line),
                            selected = activeTool == DrawingTool.SHAPE && activeShape == ShapeType.LINE,
                            onClick = {
                                if (activeTool == DrawingTool.SHAPE && activeShape == ShapeType.LINE) {
                                    onTogglePopover(ActivePopover.SHAPES)
                                } else {
                                    onSelectShape(ShapeType.LINE)
                                }
                            },
                            testTag = "tablet_shape_line_button"
                        )
                        ToolChipButton(
                            icon = Icons.Default.CropSquare,
                            label = stringResource(R.string.shape_rect),
                            selected = activeTool == DrawingTool.SHAPE && activeShape == ShapeType.RECTANGLE,
                            onClick = {
                                if (activeTool == DrawingTool.SHAPE && activeShape == ShapeType.RECTANGLE) {
                                    onTogglePopover(ActivePopover.SHAPES)
                                } else {
                                    onSelectShape(ShapeType.RECTANGLE)
                                }
                            },
                            testTag = "tablet_shape_rect_button"
                        )
                        ToolChipButton(
                            icon = Icons.Default.Circle,
                            label = stringResource(R.string.shape_oval),
                            selected = activeTool == DrawingTool.SHAPE && activeShape == ShapeType.OVAL,
                            onClick = {
                                if (activeTool == DrawingTool.SHAPE && activeShape == ShapeType.OVAL) {
                                    onTogglePopover(ActivePopover.SHAPES)
                                } else {
                                    onSelectShape(ShapeType.OVAL)
                                }
                            },
                            testTag = "tablet_shape_oval_button"
                        )
                        ToolChipButton(
                            icon = Icons.Default.NorthEast,
                            label = stringResource(R.string.shape_arrow),
                            selected = activeTool == DrawingTool.SHAPE &&
                                (activeShape == ShapeType.ARROW || activeShape == ShapeType.DOUBLE_ARROW),
                            onClick = {
                                if (activeTool == DrawingTool.SHAPE &&
                                    (activeShape == ShapeType.ARROW || activeShape == ShapeType.DOUBLE_ARROW)
                                ) {
                                    onTogglePopover(ActivePopover.SHAPES)
                                } else {
                                    onSelectShape(ShapeType.ARROW)
                                }
                            },
                            testTag = "tablet_shape_arrow_button"
                        )
                        StudioIconButton(
                            icon = Icons.Default.Tune,
                            contentDescription = "Shape fill & 1:1 options",
                            onClick = { onTogglePopover(ActivePopover.SHAPES) },
                            tint = if (activePopover == ActivePopover.SHAPES) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            testTag = "tool_shape_options_button"
                        )
                    } else {
                        ToolChipButton(
                            icon = shapeIcon(activeShape),
                            label = stringResource(R.string.tool_shape),
                            selected = activeTool == DrawingTool.SHAPE || activePopover == ActivePopover.SHAPES,
                            onClick = {
                                if (activeTool != DrawingTool.SHAPE) {
                                    onSelectTool(DrawingTool.SHAPE)
                                } else {
                                    onTogglePopover(ActivePopover.SHAPES)
                                }
                            },
                            testTag = "tool_shape_button"
                        )
                    }
                    ToolChipButton(
                        icon = Icons.Default.TextFields,
                        label = stringResource(R.string.tool_text),
                        selected = activeTool == DrawingTool.TEXT,
                        onClick = {
                            if (activeTool == DrawingTool.TEXT) {
                                onTogglePopover(ActivePopover.STROKE_SIZE)
                            } else {
                                onSelectTool(DrawingTool.TEXT)
                            }
                        },
                        testTag = "tool_text_button"
                    )
                    EraserBlockButton(
                        label = stringResource(R.string.tool_eraser),
                        selected = activeTool == DrawingTool.ERASER,
                        onClick = {
                            if (activeTool == DrawingTool.ERASER) {
                                onTogglePopover(ActivePopover.STROKE_SIZE)
                            } else {
                                onSelectTool(DrawingTool.ERASER)
                            }
                        },
                        testTag = "tool_eraser_button"
                    )
                    ToolChipButton(
                        icon = Icons.Default.CenterFocusStrong,
                        label = stringResource(R.string.tool_laser),
                        selected = activeTool == DrawingTool.LASER,
                        onClick = {
                            if (activeTool == DrawingTool.LASER) {
                                onTogglePopover(ActivePopover.STROKE_SIZE)
                            } else {
                                onSelectTool(DrawingTool.LASER)
                            }
                        },
                        testTag = "tool_laser_button"
                    )
                    ToolChipButton(
                        icon = Icons.Default.CropSquare,
                        label = stringResource(R.string.tool_lasso),
                        selected = activeTool == DrawingTool.LASSO,
                        onClick = { onSelectTool(DrawingTool.LASSO) },
                        testTag = "tool_lasso_button"
                    )
                    ToolChipButton(
                        icon = Icons.Default.Add,
                        label = stringResource(R.string.tool_sticker),
                        selected = activeTool == DrawingTool.STICKER || activePopover == ActivePopover.STICKERS,
                        onClick = {
                            if (activeTool != DrawingTool.STICKER) {
                                onSelectTool(DrawingTool.STICKER)
                            }
                            onTogglePopover(ActivePopover.STICKERS)
                        },
                        testTag = "tool_sticker_button"
                    )
                    if (showStickyTool) {
                        ToolChipButton(
                            icon = Icons.Default.StickyNote2,
                            label = stringResource(R.string.tool_sticky_note),
                            selected = activeTool == DrawingTool.STICKY_NOTE,
                            onClick = { onSelectTool(DrawingTool.STICKY_NOTE) },
                            testTag = "tool_sticky_note_button"
                        )
                    }
                    if (showUnderlineShortcut && onSelectUnderline != null) {
                        ToolChipButton(
                            icon = Icons.Default.FormatUnderlined,
                            label = stringResource(R.string.tool_underline),
                            selected = activeTool == DrawingTool.SHAPE && activeShape == ShapeType.UNDERLINE,
                            onClick = onSelectUnderline,
                            testTag = "tool_underline_button"
                        )
                    }
                    if (onInsertImage != null) {
                        ToolChipButton(
                            icon = Icons.Default.Image,
                            label = stringResource(R.string.tool_insert_image),
                            selected = false,
                            onClick = onInsertImage,
                            testTag = "tool_insert_image_button"
                        )
                    }

                    VerticalPillDivider()

                    // Color swatch button
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(CircleShape)
                            .clickable { onTogglePopover(ActivePopover.COLOR_PALETTE) }
                            .padding(6.dp)
                            .testTag("color_picker_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(selectedColor.copy(alpha = effectiveAlpha))
                                .border(
                                    width = if (activePopover == ActivePopover.COLOR_PALETTE) 3.dp else 2.dp,
                                    color = if (activePopover == ActivePopover.COLOR_PALETTE) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.outline
                                    },
                                    shape = CircleShape
                                )
                        )
                    }

                    // Stroke size & Opacity button
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(16.dp))
                            .background(
                                if (activePopover == ActivePopover.STROKE_SIZE) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    Color.Transparent
                                }
                            )
                            .clickable { onTogglePopover(ActivePopover.STROKE_SIZE) }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                            .testTag("stroke_width_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            val dotSize = ((activeStrokeWidth / 4f).coerceIn(5f, 18f)).dp
                            Box(
                                modifier = Modifier
                                    .size(dotSize)
                                    .clip(CircleShape)
                                    .background(
                                        if (activeTool == DrawingTool.ERASER) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            selectedColor.copy(alpha = effectiveAlpha)
                                        }
                                    )
                                    .border(0.8.dp, MaterialTheme.colorScheme.outline, CircleShape)
                            )
                            Text(
                                text = "${activeStrokeWidth.roundToInt()}px",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                    VerticalPillDivider()

                    StudioIconButton(
                        icon = if (isCanvasLocked) Icons.Default.Lock else Icons.Default.LockOpen,
                        contentDescription = stringResource(R.string.action_toggle_canvas_lock),
                        onClick = onToggleCanvasLock,
                        tint = if (isCanvasLocked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                        testTag = "lock_drawing_button"
                    )
                    StudioIconButton(
                        icon = if (isDrawingVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                        contentDescription = stringResource(R.string.action_toggle_ink_visibility),
                        onClick = onToggleDrawingVisible,
                        tint = if (!isDrawingVisible) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                        testTag = "toggle_ink_visibility_button"
                    )

                    StudioIconButton(
                        icon = Icons.Default.ZoomOut,
                        contentDescription = stringResource(R.string.action_zoom_out),
                        onClick = onZoomOut,
                        testTag = "zoom_out_button"
                    )
                    StudioIconButton(
                        icon = Icons.Default.ZoomIn,
                        contentDescription = stringResource(R.string.action_zoom_in),
                        onClick = onZoomIn,
                        testTag = "zoom_in_button"
                    )
                    if (onToggleFullscreen != null) {
                        StudioIconButton(
                            icon = Icons.Default.Fullscreen,
                            contentDescription = stringResource(R.string.action_hide_ui),
                            onClick = onToggleFullscreen,
                            testTag = "dock_fullscreen_button"
                        )
                    }
                    StudioIconButton(
                        icon = Icons.Default.KeyboardArrowDown,
                        contentDescription = stringResource(R.string.action_minimize_toolbar),
                        onClick = onToggleMinimize,
                        testTag = "minimize_toolbar_button"
                    )
                    }
                }
            }
        }
    }
}

@Composable
private fun PenBoxDirectQuickBar(
    selectedColor: Color,
    activeStrokeWidth: Float,
    onQuickSelectColor: (Color) -> Unit,
    onQuickSelectStrokeWidth: (Float) -> Unit,
    onOpenColorPopover: () -> Unit,
    onOpenPenPopover: () -> Unit,
) {
    Row(
        modifier = Modifier
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(9.dp),
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
            modifier = Modifier
                .clip(RoundedCornerShape(9.dp))
                .clickable(onClick = onOpenPenPopover)
                .testTag("penbox_quick_favorites")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Star,
                    contentDescription = "Open My Pens & Nib Styles",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = "Nibs",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
        InkSwatchPalette.take(8).forEachIndexed { idx, swatch ->
            val selected = swatch == selectedColor
            Box(
                modifier = Modifier
                    .size(if (selected) 24.dp else 20.dp)
                    .clip(RoundedCornerShape(7.dp))
                    .background(swatch)
                    .border(
                        width = if (selected) 2.2.dp else 1.dp,
                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(7.dp)
                    )
                    .clickable { onQuickSelectColor(swatch) }
                    .testTag("penbox_quick_color_$idx")
            )
        }
        Surface(
            shape = RoundedCornerShape(9.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
            modifier = Modifier
                .clip(RoundedCornerShape(9.dp))
                .clickable(onClick = onOpenColorPopover)
                .testTag("penbox_palette_more")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Palette,
                    contentDescription = "Open Unlimited Color Mixer",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = "Mix",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
        VerticalPillDivider()
        listOf("0.5" to 3f, "0.7" to 7f, "1.2" to 12f).forEach { (label, px) ->
            val selected = kotlin.math.abs(activeStrokeWidth - px) < 2.1f
            Surface(
                shape = RoundedCornerShape(9.dp),
                color = if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
                border = BorderStroke(
                    width = if (selected) 1.5.dp else 1.dp,
                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
                ),
                modifier = Modifier
                    .clip(RoundedCornerShape(9.dp))
                    .clickable { onQuickSelectStrokeWidth(px) }
                    .testTag("penbox_quick_width_$label")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size((px * 0.65f).coerceIn(3f, 9f).dp)
                            .clip(CircleShape)
                            .background(if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
                    )
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = FontFamily.Monospace,
                            fontFeatureSettings = "tnum"
                        ),
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}

@Composable
fun AutoShapeSuggestionBanner(
    candidate: RecognizedShapeCandidate,
    onApply: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.96f),
        tonalElevation = 4.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.5f)),
        modifier = modifier.testTag("auto_shape_suggestion_banner")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Default.AutoAwesome,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = "Snap to ${candidate.shapeType.name.lowercase().replaceFirstChar { it.uppercase() }}?",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSecondaryContainer
            )
            Button(
                onClick = onApply,
                modifier = Modifier.height(34.dp).testTag("apply_auto_shape_button")
            ) {
                Text("Beautify", style = MaterialTheme.typography.labelMedium)
            }
            TextButton(onClick = onDismiss, modifier = Modifier.height(34.dp)) {
                Text("Keep Ink", style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

@Composable
private fun DragHandlePill(
    onDrag: (Offset) -> Unit,
) {
    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(14.dp))
            .pointerInput(Unit) {
                detectDragGestures { change, dragAmount ->
                    change.consume()
                    onDrag(dragAmount)
                }
            }
            .padding(horizontal = 4.dp)
            .testTag("drag_toolbar_handle"),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Default.DragIndicator,
            contentDescription = "Drag floating toolbar",
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun VerticalPillDivider() {
    Box(
        modifier = Modifier
            .padding(horizontal = 4.dp)
            .width(1.dp)
            .height(28.dp)
            .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
    )
}

@Composable
fun CanvasMinimap(
    elements: List<DrawingElement>,
    overlayPhoto: OverlayPhoto?,
    zoom: Float,
    panOffset: Offset,
    viewportSize: IntSize,
    onFitContent: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
        tonalElevation = 4.dp,
        shadowElevation = 6.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
        modifier = modifier
            .size(width = 104.dp, height = 74.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onFitContent)
            .testTag("canvas_minimap")
    ) {
        val primaryColor = MaterialTheme.colorScheme.primary
        val inkDotColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f)
        Canvas(modifier = Modifier.fillMaxSize().padding(6.dp)) {
            if (viewportSize.width <= 0 || viewportSize.height <= 0) return@Canvas
            val viewLeft = -panOffset.x / zoom
            val viewTop = -panOffset.y / zoom
            val viewRight = (viewportSize.width - panOffset.x) / zoom
            val viewBottom = (viewportSize.height - panOffset.y) / zoom

            var minX = viewLeft
            var minY = viewTop
            var maxX = viewRight
            var maxY = viewBottom

            overlayPhoto?.let { photo ->
                minX = min(minX, -photo.worldWidth / 2f)
                minY = min(minY, -photo.worldHeight / 2f)
                maxX = max(maxX, photo.worldWidth / 2f)
                maxY = max(maxY, photo.worldHeight / 2f)
            }
            for (el in elements) {
                when (el) {
                    is DrawingElement.InkStroke -> {
                        el.points.firstOrNull()?.let {
                            minX = min(minX, it.x); minY = min(minY, it.y)
                            maxX = max(maxX, it.x); maxY = max(maxY, it.y)
                        }
                        el.points.lastOrNull()?.let {
                            minX = min(minX, it.x); minY = min(minY, it.y)
                            maxX = max(maxX, it.x); maxY = max(maxY, it.y)
                        }
                    }
                    is DrawingElement.ShapeElement -> {
                        minX = min(minX, min(el.start.x, el.end.x))
                        minY = min(minY, min(el.start.y, el.end.y))
                        maxX = max(maxX, max(el.start.x, el.end.x))
                        maxY = max(maxY, max(el.start.y, el.end.y))
                    }
                    is DrawingElement.TextElement -> {
                        minX = min(minX, el.position.x)
                        minY = min(minY, el.position.y - el.fontSizeWorld)
                        maxX = max(maxX, el.position.x + 120f)
                        maxY = max(maxY, el.position.y + 40f)
                    }
                    is DrawingElement.StickerElement -> {
                        minX = min(minX, el.position.x - el.sizeWorld)
                        minY = min(minY, el.position.y - el.sizeWorld)
                        maxX = max(maxX, el.position.x + el.sizeWorld)
                        maxY = max(maxY, el.position.y + el.sizeWorld)
                    }
                    is DrawingElement.StickyNoteElement -> {
                        minX = min(minX, el.position.x)
                        minY = min(minY, el.position.y)
                        maxX = max(maxX, el.position.x + el.widthWorld)
                        maxY = max(maxY, el.position.y + el.heightWorld)
                    }
                    is DrawingElement.ImageElement -> {
                        minX = min(minX, el.position.x)
                        minY = min(minY, el.position.y)
                        maxX = max(maxX, el.position.x + el.widthWorld)
                        maxY = max(maxY, el.position.y + el.heightWorld)
                    }
                }
            }

            val worldW = (maxX - minX).coerceAtLeast(100f)
            val worldH = (maxY - minY).coerceAtLeast(100f)
            val scale = min(size.width / worldW, size.height / worldH)
            val dx = (size.width - worldW * scale) / 2f - minX * scale
            val dy = (size.height - worldH * scale) / 2f - minY * scale

            overlayPhoto?.let { photo ->
                drawRect(
                    color = inkDotColor.copy(alpha = 0.22f),
                    topLeft = Offset(-photo.worldWidth / 2f * scale + dx, -photo.worldHeight / 2f * scale + dy),
                    size = Size(photo.worldWidth * scale, photo.worldHeight * scale)
                )
            }

            for (el in elements) {
                when (el) {
                    is DrawingElement.InkStroke -> {
                        for (i in el.points.indices step 3) {
                            val pt = el.points[i]
                            drawCircle(
                                color = Color(el.colorArgb),
                                radius = 1.6f,
                                center = Offset(pt.x * scale + dx, pt.y * scale + dy)
                            )
                        }
                    }
                    is DrawingElement.ShapeElement -> {
                        drawLine(
                            color = Color(el.colorArgb),
                            start = Offset(el.start.x * scale + dx, el.start.y * scale + dy),
                            end = Offset(el.end.x * scale + dx, el.end.y * scale + dy),
                            strokeWidth = 1.6f
                        )
                    }
                    is DrawingElement.TextElement -> {
                        drawCircle(
                            color = Color(el.colorArgb),
                            radius = 2.6f,
                            center = Offset(el.position.x * scale + dx, el.position.y * scale + dy)
                        )
                    }
                    is DrawingElement.StickerElement -> {
                        drawCircle(
                            color = primaryColor,
                            radius = 3f,
                            center = Offset(el.position.x * scale + dx, el.position.y * scale + dy)
                        )
                    }
                    is DrawingElement.StickyNoteElement -> {
                        drawRect(
                            color = Color(el.colorArgb),
                            topLeft = Offset(el.position.x * scale + dx, el.position.y * scale + dy),
                            size = Size((el.widthWorld * scale).coerceAtLeast(4f), (el.heightWorld * scale).coerceAtLeast(4f))
                        )
                    }
                    is DrawingElement.ImageElement -> {
                        drawRect(
                            color = primaryColor.copy(alpha = 0.45f),
                            topLeft = Offset(el.position.x * scale + dx, el.position.y * scale + dy),
                            size = Size((el.widthWorld * scale).coerceAtLeast(4f), (el.heightWorld * scale).coerceAtLeast(4f))
                        )
                    }
                }
            }

            drawRect(
                color = primaryColor,
                topLeft = Offset(viewLeft * scale + dx, viewTop * scale + dy),
                size = Size((viewRight - viewLeft) * scale, (viewBottom - viewTop) * scale),
                style = Stroke(width = 2.2f)
            )
        }
    }
}

@Composable
fun StudioPopoverContainer(
    visible: Boolean,
    maxPopoverHeight: Dp = 440.dp,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = fadeIn() + scaleIn(
            initialScale = 0.94f,
            animationSpec = spring(stiffness = Spring.StiffnessMediumLow)
        ) + slideInVertically(initialOffsetY = { it / 6 }),
        exit = fadeOut() + scaleOut(targetScale = 0.94f) + slideOutVertically(targetOffsetY = { it / 6 })
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.98f),
            tonalElevation = 4.dp,
            shadowElevation = 12.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.36f)),
            modifier = Modifier
                .padding(horizontal = 16.dp)
                .widthIn(max = 468.dp)
        ) {
            Column {
                // Subtle architectural top rail
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .width(36.dp)
                            .height(3.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
                    )
                }
                Box(
                    modifier = Modifier
                        .heightIn(max = maxPopoverHeight)
                        .verticalScroll(rememberScrollState())
                        .padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 16.dp)
                ) {
                    content()
                }
            }
        }
    }
}

@Composable
fun StudioGridPopoverContent(
    themeMode: AppThemeMode,
    currentStyle: CanvasStyle,
    snapToGrid: Boolean,
    dashedStroke: Boolean,
    showMinimap: Boolean,
    isOverlayActive: Boolean,
    onSelectThemeMode: (AppThemeMode) -> Unit,
    onSelectStyle: (CanvasStyle) -> Unit,
    onToggleSnap: () -> Unit,
    onToggleDashed: () -> Unit,
    onToggleMinimap: () -> Unit,
    onToggleOverlay: (Boolean) -> Unit,
    rulerVisible: Boolean = false,
    angleSnap15: Boolean = true,
    onToggleRuler: () -> Unit = {},
    onToggleAngleSnap15: () -> Unit = {},
    paperSize: PaperSize = PaperSize.INFINITE,
    onSelectPaperSize: (PaperSize) -> Unit = {},
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            text = stringResource(R.string.theme_label),
            style = MaterialTheme.typography.titleMedium
        )
        ThemeModeSegmentedRow(
            themeMode = themeMode,
            onSelectThemeMode = onSelectThemeMode
        )

        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))

        Text(
            text = stringResource(R.string.action_canvas_style),
            style = MaterialTheme.typography.titleMedium
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val styles = listOf(
                CanvasStyle.PAPER to stringResource(R.string.canvas_paper),
                CanvasStyle.RULED to stringResource(R.string.canvas_ruled),
                CanvasStyle.DRAFT_GRID to stringResource(R.string.canvas_grid),
                CanvasStyle.DOT_GRID to stringResource(R.string.canvas_dots),
                CanvasStyle.ISOMETRIC to "Isometric",
                CanvasStyle.CORNELL to "Cornell",
                CanvasStyle.MUSIC_STAFF to "Music",
                CanvasStyle.BLUEPRINT to stringResource(R.string.canvas_blueprint),
                CanvasStyle.DARK_BOARD to stringResource(R.string.canvas_dark),
            )
            styles.forEach { (style, label) ->
                val isSelected = currentStyle == style
                val previewBg = when (style) {
                    CanvasStyle.BLUEPRINT -> CanvasBlueprintBg
                    CanvasStyle.DARK_BOARD -> CanvasDarkBg
                    else -> CanvasPaperBg
                }
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(
                        width = if (isSelected) 2.dp else 1.dp,
                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                    ),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clickable { onSelectStyle(style) }
                        .testTag("canvas_style_${style.name.lowercase()}")
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(previewBg)
                                .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
                        )
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))

        Text("Page Format / Frame", style = MaterialTheme.typography.labelLarge)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            PaperSize.entries.forEach { size ->
                FilterChip(
                    selected = paperSize == size,
                    onClick = { onSelectPaperSize(size) },
                    label = { Text(size.label) },
                    modifier = Modifier.testTag("paper_size_${size.name.lowercase()}")
                )
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))

        ProToggleRow(
            icon = Icons.Default.Tune,
            label = "Interactive Ruler",
            checked = rulerVisible,
            onToggle = onToggleRuler,
            testTag = "ruler_switch"
        )
        ProToggleRow(
            icon = Icons.Default.NorthEast,
            label = "15° Shape Angle Snap",
            checked = angleSnap15,
            onToggle = onToggleAngleSnap15,
            testTag = "angle_snap_switch"
        )
        ProToggleRow(
            icon = Icons.Default.GridOn,
            label = stringResource(R.string.pro_snap_grid),
            checked = snapToGrid,
            onToggle = onToggleSnap,
            testTag = "snap_grid_switch"
        )
        ProToggleRow(
            icon = Icons.Outlined.HorizontalRule,
            label = stringResource(R.string.pro_dashed_stroke),
            checked = dashedStroke,
            onToggle = onToggleDashed,
            testTag = "dashed_stroke_switch"
        )
        ProToggleRow(
            icon = Icons.Default.FitScreen,
            label = stringResource(R.string.pro_minimap),
            checked = showMinimap,
            onToggle = onToggleMinimap,
            testTag = "minimap_switch"
        )
        ProToggleRow(
            icon = Icons.Default.PictureInPictureAlt,
            label = stringResource(R.string.pro_over_app),
            checked = isOverlayActive,
            onToggle = { onToggleOverlay(!isOverlayActive) },
            testTag = "overlay_switch"
        )
    }
}

@Composable
private fun ProToggleRow(
    icon: ImageVector,
    label: String,
    checked: Boolean,
    onToggle: () -> Unit,
    testTag: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onToggle)
            .padding(horizontal = 6.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
            Text(text = label, style = MaterialTheme.typography.bodyLarge)
        }
        Switch(
            checked = checked,
            onCheckedChange = { onToggle() },
            modifier = Modifier.testTag(testTag)
        )
    }
}

@Composable
fun LayersPopoverContent(
    layers: List<CanvasLayer>,
    activeLayerId: Long,
    overlayPhoto: OverlayPhoto?,
    onAddLayer: () -> Unit,
    onSelectLayer: (Long) -> Unit,
    onToggleLayerVisibility: (Long) -> Unit,
    onToggleLayerLock: (Long) -> Unit,
    onUpdateLayerOpacity: (Long, Float) -> Unit,
    onDeleteLayer: (Long) -> Unit,
    onPhotoOpacityChange: (Float) -> Unit,
    onTogglePhotoVisibility: () -> Unit,
    onCenterPhoto: () -> Unit,
    onReplacePhoto: () -> Unit,
    onClearPhoto: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.action_layers),
                style = MaterialTheme.typography.titleMedium
            )
            OutlinedButton(
                onClick = onAddLayer,
                modifier = Modifier.testTag("add_layer_button")
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("New Layer")
            }
        }

        layers.asReversed().forEach { layer ->
            val isActive = layer.id == activeLayerId
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = if (isActive) {
                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                } else {
                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                },
                border = BorderStroke(
                    width = if (isActive) 1.5.dp else 1.dp,
                    color = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { onSelectLayer(layer.id) }
                    .testTag("layer_row_${layer.id}")
            ) {
                Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = layer.name,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                            modifier = Modifier.weight(1f)
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = { onToggleLayerVisibility(layer.id) },
                                modifier = Modifier.size(40.dp)
                            ) {
                                Icon(
                                    imageVector = if (layer.isVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                    contentDescription = "Toggle layer visibility",
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            IconButton(
                                onClick = { onToggleLayerLock(layer.id) },
                                modifier = Modifier.size(40.dp)
                            ) {
                                Icon(
                                    imageVector = if (layer.isLocked) Icons.Default.Lock else Icons.Default.LockOpen,
                                    contentDescription = "Lock or unlock layer",
                                    tint = if (layer.isLocked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            if (layers.size > 1) {
                                IconButton(
                                    onClick = { onDeleteLayer(layer.id) },
                                    modifier = Modifier.size(40.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.DeleteOutline,
                                        contentDescription = "Delete layer",
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                    if (isActive) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Opacity ${(layer.opacity * 100f).roundToInt()}%",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Slider(
                                value = layer.opacity,
                                onValueChange = { onUpdateLayerOpacity(layer.id, it) },
                                valueRange = 0.1f..1f,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }

        if (overlayPhoto != null) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Background Screenshot / Photo",
                    style = MaterialTheme.typography.labelLarge
                )
                IconButton(onClick = onTogglePhotoVisibility, modifier = Modifier.size(40.dp)) {
                    Icon(
                        imageVector = if (overlayPhoto.isVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                        contentDescription = "Toggle photo visibility",
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "${(overlayPhoto.opacity * 100f).roundToInt()}%",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                Slider(
                    value = overlayPhoto.opacity,
                    onValueChange = onPhotoOpacityChange,
                    valueRange = 0.1f..1f,
                    modifier = Modifier.weight(1f).testTag("photo_opacity_slider")
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onCenterPhoto,
                    modifier = Modifier.weight(1f).testTag("center_photo_button")
                ) {
                    Icon(Icons.Default.CenterFocusStrong, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(stringResource(R.string.photo_fit_view))
                }
                OutlinedButton(
                    onClick = onReplacePhoto,
                    modifier = Modifier.weight(1f).testTag("replace_photo_button")
                ) {
                    Icon(Icons.Default.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Swap")
                }
            }
            TextButton(
                onClick = onClearPhoto,
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                modifier = Modifier.align(Alignment.End).testTag("clear_photo_button")
            ) {
                Text(stringResource(R.string.action_clear_photo))
            }
        }
    }
}

@Composable
fun ColorPalettePopoverContent(
    selectedColor: Color,
    inkOpacity: Float,
    recentColors: List<Color>,
    onSelectColor: (Color) -> Unit,
    onOpacityChange: (Float) -> Unit,
    savedPalettes: List<SavedColorPalette> = defaultColorPalettes(),
    onSavePalette: (String, List<Int>) -> Unit = { _, _ -> },
    onDeletePalette: (String) -> Unit = {},
) {
    val hsv = remember(selectedColor) {
        val arr = FloatArray(3)
        android.graphics.Color.colorToHSV(
            android.graphics.Color.argb(
                255,
                (selectedColor.red * 255).toInt(),
                (selectedColor.green * 255).toInt(),
                (selectedColor.blue * 255).toInt()
            ),
            arr
        )
        arr
    }
    var hue by remember(selectedColor) { mutableFloatStateOf(hsv[0]) }
    var saturation by remember(selectedColor) { mutableFloatStateOf(hsv[1].coerceAtLeast(0.15f)) }
    var valueBrightness by remember(selectedColor) { mutableFloatStateOf(hsv[2].coerceAtLeast(0.25f)) }
    var refreshCount by remember { mutableIntStateOf(0) }
    var readyPalette by remember {
        mutableStateOf(
            defaultColorPalettes().first().colorsArgb
        )
    }

    var hexInput by remember(selectedColor) {
        mutableStateOf(String.format("#%06X", selectedColor.toArgb() and 0xFFFFFF))
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        val hexLabel = String.format("#%06X", selectedColor.toArgb() and 0xFFFFFF)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.action_color_palette),
                style = MaterialTheme.typography.titleMedium
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = hexLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Box(
                    modifier = Modifier
                        .size(width = 48.dp, height = 24.dp)
                        .clip(CircleShape)
                        .background(selectedColor.copy(alpha = inkOpacity))
                        .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
                )
            }
        }

        // Exact Hex Color Entry
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = hexInput,
                onValueChange = { raw ->
                    val sanitized = raw.trim().take(9)
                    hexInput = sanitized
                    val clean = sanitized.removePrefix("#")
                    if (clean.length == 6 || clean.length == 8) {
                        runCatching {
                            val parsed = android.graphics.Color.parseColor("#$clean")
                            onSelectColor(Color(parsed))
                        }
                    }
                },
                label = { Text("Hex Color (#RRGGBB)") },
                singleLine = true,
                modifier = Modifier
                    .weight(1f)
                    .testTag("custom_hex_input")
            )
        }

        // Curated Swatches
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            InkSwatchPalette.forEachIndexed { index, swatch ->
                val isSelected = swatch == selectedColor
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(swatch)
                        .border(
                            width = if (isSelected) 3.dp else 1.5.dp,
                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                            shape = CircleShape
                        )
                        .clickable { onSelectColor(swatch) }
                        .testTag("color_swatch_$index"),
                    contentAlignment = Alignment.Center
                ) {
                    if (isSelected) {
                        val checkTint = if (
                            swatch.red * 0.299f + swatch.green * 0.587f + swatch.blue * 0.114f > 0.6f
                        ) Color.Black else Color.White
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = null,
                            tint = checkTint,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }

        // Custom Hue Spectrum Slider
        Text("Custom Hue", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(14.dp)
                .clip(CircleShape)
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            Color.Red,
                            Color.Yellow,
                            Color.Green,
                            Color.Cyan,
                            Color.Blue,
                            Color.Magenta,
                            Color.Red
                        )
                    )
                )
        )
        Slider(
            value = hue,
            onValueChange = { newHue ->
                hue = newHue
                val c = Color(android.graphics.Color.HSVToColor(floatArrayOf(newHue, saturation, valueBrightness)))
                onSelectColor(c)
            },
            valueRange = 0f..360f,
            modifier = Modifier.testTag("custom_hue_slider")
        )

        // Custom Saturation & Brightness Sliders
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("Saturation", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("${(saturation * 100f).roundToInt()}%", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
        }
        Slider(
            value = saturation,
            onValueChange = { newSat ->
                saturation = newSat
                val c = Color(android.graphics.Color.HSVToColor(floatArrayOf(hue, newSat, valueBrightness)))
                onSelectColor(c)
            },
            valueRange = 0f..1f,
            modifier = Modifier.testTag("custom_saturation_slider")
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("Brightness", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("${(valueBrightness * 100f).roundToInt()}%", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
        }
        Slider(
            value = valueBrightness,
            onValueChange = { newVal ->
                valueBrightness = newVal
                val c = Color(android.graphics.Color.HSVToColor(floatArrayOf(hue, saturation, newVal)))
                onSelectColor(c)
            },
            valueRange = 0.05f..1f,
            modifier = Modifier.testTag("custom_brightness_slider")
        )

        // Ink Opacity Slider
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("Ink Opacity", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("${(inkOpacity * 100f).roundToInt()}%", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
        }
        Slider(
            value = inkOpacity,
            onValueChange = onOpacityChange,
            valueRange = 0.15f..1f,
            modifier = Modifier.testTag("ink_opacity_slider")
        )

        if (recentColors.isNotEmpty()) {
            Text("Recent", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                recentColors.forEach { recent ->
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(recent)
                            .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
                            .clickable { onSelectColor(recent) }
                    )
                }
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Unlimited Palettes (${savedPalettes.size})",
                style = MaterialTheme.typography.labelLarge
            )
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(
                    onClick = {
                        refreshCount += 1
                        val seedHue = ((refreshCount * 53f) + hue) % 360f
                        readyPalette = (0..4).map { step ->
                            val h = (seedHue + step * 42f) % 360f
                            android.graphics.Color.HSVToColor(floatArrayOf(h, 0.72f, 0.88f))
                        }
                    },
                    modifier = Modifier.testTag("refresh_ready_palette_button")
                ) {
                    Text("↻ Refresh")
                }
                TextButton(
                    onClick = {
                        onSavePalette("Mix ${savedPalettes.size + 1}", readyPalette)
                    },
                    modifier = Modifier.testTag("save_palette_button")
                ) {
                    Text("+ Save")
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            readyPalette.forEach { argb ->
                val col = Color(argb)
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(col)
                        .border(1.5.dp, MaterialTheme.colorScheme.outline, CircleShape)
                        .clickable { onSelectColor(col) }
                )
            }
        }

        if (savedPalettes.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                savedPalettes.forEach { pal ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = pal.name,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            pal.colorsArgb.forEach { argb ->
                                val col = Color(argb)
                                Box(
                                    modifier = Modifier
                                        .size(22.dp)
                                        .clip(CircleShape)
                                        .background(col)
                                        .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
                                        .clickable { onSelectColor(col) }
                                )
                            }
                        }
                        IconButton(
                            onClick = { onDeletePalette(pal.id) },
                            modifier = Modifier.size(24.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.DeleteOutline,
                                contentDescription = "Delete palette",
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun StrokeWidthPopoverContent(
    activeTool: DrawingTool,
    strokeWidth: Float,
    selectedColor: Color,
    inkOpacity: Float,
    highlighterOpacity: Float,
    dashedStroke: Boolean,
    onWidthChange: (Float) -> Unit,
    onHighlighterOpacityChange: (Float) -> Unit,
    onToggleDashed: () -> Unit,
    activePenStyle: PenStyle = PenStyle.NORMAL,
    activeLinePattern: LinePattern = LinePattern.SOLID,
    activeLaserMode: LaserMode = LaserMode.SINGLE_COLOR,
    activeEraserMode: EraserMode = EraserMode.STROKE,
    myPens: List<SavedPenPreset> = emptyList(),
    onSelectPenStyle: (PenStyle) -> Unit = {},
    onSelectLinePattern: (LinePattern) -> Unit = {},
    onSelectLaserMode: (LaserMode) -> Unit = {},
    onSelectEraserMode: (EraserMode) -> Unit = {},
    onApplyPenPreset: (SavedPenPreset) -> Unit = {},
    onSaveCurrentPen: () -> Unit = {},
    autoCorrectPenEnabled: Boolean = false,
    handwritingLanguageTag: String = HandwritingLanguageOption.AUTO.tag,
    onToggleAutoCorrectPen: () -> Unit = {},
    onSelectHandwritingLanguage: (String) -> Unit = {},
    onConvertRecentInk: () -> Unit = {},
    gradientInkEnabled: Boolean = false,
    gradientSecondaryColor: Color = Color(0xFF8B5CF6),
    onToggleGradientInk: () -> Unit = {},
    onSelectGradientSecondaryColor: (Color) -> Unit = {},
    onSelectColor: ((Color) -> Unit)? = null,
    onInkOpacityChange: ((Float) -> Unit)? = null,
    onOpenColorPicker: (() -> Unit)? = null,
) {
    val range = when (activeTool) {
        DrawingTool.HIGHLIGHTER -> 10f..76f
        DrawingTool.ERASER -> 12f..88f
        DrawingTool.SHAPE -> 2f..36f
        DrawingTool.TEXT -> 14f..72f
        else -> 2f..44f
    }
    val titleLabel = when (activeTool) {
        DrawingTool.TEXT -> "Typography & Callout"
        DrawingTool.HIGHLIGHTER -> "Chisel Highlighter"
        DrawingTool.ERASER -> "Precision Eraser"
        DrawingTool.LASER -> "Laser Pointer"
        DrawingTool.CALLIGRAPHY -> "Calligraphy & Nib Studio"
        else -> "Pen, Pencil & Nib Studio"
    }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = titleLabel,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                if (activeTool == DrawingTool.PEN || activeTool == DrawingTool.CALLIGRAPHY) {
                    Text(
                        text = "${activePenStyle.uiLabel} • ${activeLinePattern.name.lowercase().replaceFirstChar { it.uppercase() }}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.primaryContainer
            ) {
                Text(
                    text = "${strokeWidth.roundToInt()} px",
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }
        }

        // Live Sinuous Wave Stroke Preview Card
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.28f)),
            modifier = Modifier
                .fillMaxWidth()
                .height(58.dp)
        ) {
            val previewPrimary = when (activeTool) {
                DrawingTool.ERASER -> MaterialTheme.colorScheme.secondary.copy(alpha = 0.6f)
                DrawingTool.HIGHLIGHTER -> selectedColor.copy(alpha = highlighterOpacity)
                else -> selectedColor.copy(alpha = inkOpacity)
            }
            val previewSecondary = gradientSecondaryColor.copy(alpha = inkOpacity)
            val outlineHint = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 18.dp, vertical = 10.dp)
            ) {
                // Subtle baseline guide
                drawLine(
                    color = outlineHint,
                    start = Offset(0f, size.height * 0.5f),
                    end = Offset(size.width, size.height * 0.5f),
                    strokeWidth = 1.dp.toPx()
                )
                val path = Path().apply {
                    moveTo(0f, size.height * 0.62f)
                    cubicTo(
                        size.width * 0.24f, size.height * 0.05f,
                        size.width * 0.42f, size.height * 0.95f,
                        size.width * 0.68f, size.height * 0.34f
                    )
                    cubicTo(
                        size.width * 0.82f, size.height * 0.08f,
                        size.width * 0.92f, size.height * 0.68f,
                        size.width, size.height * 0.42f
                    )
                }
                val renderedWidth = (strokeWidth * 1.15f).coerceIn(2.5f, 34f)
                val effect = when (activeLinePattern) {
                    LinePattern.DASHED -> PathEffect.dashPathEffect(floatArrayOf(22f, 14f), 0f)
                    LinePattern.DOTTED -> PathEffect.dashPathEffect(floatArrayOf(2f, renderedWidth * 1.45f), 0f)
                    LinePattern.SOLID -> if (dashedStroke) PathEffect.dashPathEffect(floatArrayOf(22f, 14f), 0f) else null
                }
                val strokeBrush = if (gradientInkEnabled && activeTool != DrawingTool.ERASER) {
                    Brush.horizontalGradient(listOf(previewPrimary, previewSecondary))
                } else {
                    Brush.horizontalGradient(listOf(previewPrimary, previewPrimary))
                }
                drawPath(
                    path = path,
                    brush = strokeBrush,
                    style = Stroke(
                        width = renderedWidth,
                        cap = if (activeTool == DrawingTool.HIGHLIGHTER || activePenStyle == PenStyle.CALLIGRAPHY) StrokeCap.Square else StrokeCap.Round,
                        join = StrokeJoin.Round,
                        pathEffect = effect
                    )
                )
                // Graphite tooth grain overlay when Pencil is active
                if (activeTool == DrawingTool.PEN && activePenStyle == PenStyle.PENCIL) {
                    val grainColor = Color.White.copy(alpha = 0.22f)
                    for (i in 0..16) {
                        val t = i / 16f
                        val gx = size.width * t
                        val gy = size.height * (0.42f + 0.16f * kotlin.math.sin(t * 7f))
                        drawCircle(color = grainColor, radius = 1.2.dp.toPx(), center = Offset(gx, gy))
                    }
                }
            }
        }

        Slider(
            value = strokeWidth.coerceIn(range.start, range.endInclusive),
            onValueChange = onWidthChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = MaterialTheme.colorScheme.primary,
                activeTrackColor = MaterialTheme.colorScheme.primary
            ),
            modifier = Modifier.testTag("stroke_width_slider")
        )

        if (activeTool != DrawingTool.ERASER && onSelectColor != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Ink Swatches", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                if (onOpenColorPicker != null) {
                    TextButton(
                        onClick = onOpenColorPicker,
                        modifier = Modifier.testTag("inline_open_color_picker_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Palette,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(5.dp))
                        Text("Custom Mixer")
                    }
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                InkSwatchPalette.forEachIndexed { idx, swatch ->
                    val picked = swatch == selectedColor
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .background(swatch)
                            .border(
                                width = if (picked) 2.5.dp else 1.dp,
                                color = if (picked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                shape = RoundedCornerShape(9.dp)
                            )
                            .clickable { onSelectColor(swatch) }
                            .testTag("inline_swatch_$idx")
                    )
                }
            }
        }

        if (activeTool == DrawingTool.HIGHLIGHTER) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Highlighter Opacity",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "${(highlighterOpacity * 100f).roundToInt()}%",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Slider(
                value = highlighterOpacity,
                onValueChange = onHighlighterOpacityChange,
                valueRange = 0.15f..0.85f,
                colors = SliderDefaults.colors(
                    thumbColor = MaterialTheme.colorScheme.secondary,
                    activeTrackColor = MaterialTheme.colorScheme.secondary
                ),
                modifier = Modifier.testTag("highlighter_opacity_slider")
            )
        } else if (activeTool != DrawingTool.ERASER && onInkOpacityChange != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Ink Opacity",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "${(inkOpacity * 100f).roundToInt()}%",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Slider(
                value = inkOpacity,
                onValueChange = onInkOpacityChange,
                valueRange = 0.15f..1f,
                modifier = Modifier.testTag("inline_ink_opacity_slider")
            )
        }

        if (activeTool == DrawingTool.PEN || activeTool == DrawingTool.CALLIGRAPHY) {
            Text(
                text = "Pen & Pencil Case",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PenStyle.entries.forEach { st ->
                    PenNibCaseCard(
                        style = st,
                        inkColor = selectedColor,
                        selected = activePenStyle == st,
                        onClick = { onSelectPenStyle(st) },
                        testTag = "pen_style_${st.name.lowercase()}"
                    )
                }
            }
            Text("Line Pattern", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                LinePattern.entries.forEach { pat ->
                    FilterChip(
                        selected = activeLinePattern == pat,
                        onClick = { onSelectLinePattern(pat) },
                        label = { Text(pat.name.lowercase().replaceFirstChar { it.uppercase() }) },
                        modifier = Modifier.testTag("line_pattern_${pat.name.lowercase()}")
                    )
                }
            }
            ProToggleRow(
                icon = Icons.Default.AutoAwesome,
                label = "Gradient Ink Blend",
                checked = gradientInkEnabled,
                onToggle = onToggleGradientInk,
                testTag = "gradient_ink_switch"
            )
            if (gradientInkEnabled) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("End Color:", style = MaterialTheme.typography.labelSmall)
                    InkSwatchPalette.forEachIndexed { idx, sw ->
                        val picked = sw == gradientSecondaryColor
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(RoundedCornerShape(7.dp))
                                .background(sw)
                                .border(
                                    width = if (picked) 2.5.dp else 1.dp,
                                    color = if (picked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                    shape = RoundedCornerShape(7.dp)
                                )
                                .clickable { onSelectGradientSecondaryColor(sw) }
                                .testTag("gradient_end_swatch_$idx")
                        )
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${stringResource(R.string.my_pens_title)} (${myPens.size})",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
                TextButton(
                    onClick = onSaveCurrentPen,
                    modifier = Modifier.testTag("save_to_my_pens_button")
                ) {
                    Text("+ Save Pen")
                }
            }
            if (myPens.isNotEmpty()) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    myPens.forEach { preset ->
                        FilterChip(
                            selected = false,
                            onClick = { onApplyPenPreset(preset) },
                            leadingIcon = {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(Color(preset.colorArgb))
                                )
                            },
                            label = { Text(preset.name) },
                            modifier = Modifier.testTag("my_pen_${preset.id}")
                        )
                    }
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Handwriting Auto-Correct", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                TextButton(
                    onClick = onConvertRecentInk,
                    modifier = Modifier.testTag("convert_recent_ink_button")
                ) {
                    Text("Convert Ink")
                }
            }
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilterChip(
                    selected = autoCorrectPenEnabled,
                    onClick = onToggleAutoCorrectPen,
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Spellcheck,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp)
                        )
                    },
                    label = { Text(if (autoCorrectPenEnabled) "Auto-Text: ON" else "Auto-Text: OFF") },
                    modifier = Modifier.testTag("toggle_autocorrect_pen_chip")
                )
                HandwritingLanguageOption.entries.forEach { lang ->
                    FilterChip(
                        selected = handwritingLanguageTag == lang.tag,
                        onClick = { onSelectHandwritingLanguage(lang.tag) },
                        label = { Text(lang.displayLabel) }
                    )
                }
            }
        }

        if (activeTool == DrawingTool.LASER) {
            Text("Laser Trail Mode", style = MaterialTheme.typography.labelLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(
                    selected = activeLaserMode == LaserMode.SINGLE_COLOR,
                    onClick = { onSelectLaserMode(LaserMode.SINGLE_COLOR) },
                    label = { Text("Single Color") }
                )
                FilterChip(
                    selected = activeLaserMode == LaserMode.RAINBOW,
                    onClick = { onSelectLaserMode(LaserMode.RAINBOW) },
                    label = { Text("Rainbow") }
                )
            }
        }

        if (activeTool == DrawingTool.ERASER) {
            Text("Eraser Mode", style = MaterialTheme.typography.labelLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                EraserMode.entries.forEach { mode ->
                    val label = when (mode) {
                        EraserMode.PIXEL -> "Pixel"
                        EraserMode.STROKE -> "Stroke"
                        EraserMode.CLEAR_ALL -> "Clear All"
                    }
                    FilterChip(
                        selected = activeEraserMode == mode,
                        onClick = { onSelectEraserMode(mode) },
                        label = { Text(label) },
                        modifier = Modifier.testTag("eraser_mode_${mode.name.lowercase()}")
                    )
                }
            }
        }

        if (activeTool == DrawingTool.SHAPE) {
            ProToggleRow(
                icon = Icons.Outlined.HorizontalRule,
                label = stringResource(R.string.pro_dashed_stroke),
                checked = dashedStroke,
                onToggle = onToggleDashed,
                testTag = "stroke_popover_dashed_switch"
            )
        }
    }
}

@Composable
fun ShapesPopoverContent(
    activeShape: ShapeType,
    shapeFilled: Boolean,
    shapeAspectLocked: Boolean,
    onSelectShape: (ShapeType) -> Unit,
    onToggleFilled: () -> Unit,
    onToggleAspectLocked: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = stringResource(R.string.tool_shape),
            style = MaterialTheme.typography.titleMedium
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            ShapeType.entries.forEach { shape ->
                val label = when (shape) {
                    ShapeType.LINE -> stringResource(R.string.shape_line)
                    ShapeType.ARROW -> stringResource(R.string.shape_arrow)
                    ShapeType.DOUBLE_ARROW -> stringResource(R.string.shape_double_arrow)
                    ShapeType.CONNECTOR -> stringResource(R.string.shape_connector)
                    ShapeType.UNDERLINE -> stringResource(R.string.shape_underline)
                    ShapeType.RECTANGLE -> stringResource(R.string.shape_rect)
                    ShapeType.OVAL -> stringResource(R.string.shape_oval)
                }
                ToolChipButton(
                    icon = shapeIcon(shape),
                    label = label,
                    selected = activeShape == shape,
                    onClick = { onSelectShape(shape) },
                    testTag = "shape_${shape.name.lowercase()}"
                )
            }
        }
        ProToggleRow(
            icon = Icons.Default.CropSquare,
            label = stringResource(R.string.shape_fill_toggle),
            checked = shapeFilled,
            onToggle = onToggleFilled,
            testTag = "shape_fill_switch"
        )
        ProToggleRow(
            icon = Icons.Default.AspectRatio,
            label = stringResource(R.string.shape_aspect_lock),
            checked = shapeAspectLocked,
            onToggle = onToggleAspectLocked,
            testTag = "shape_aspect_lock_switch"
        )
    }
}

@Composable
fun ZoomPresetsPopoverContent(
    currentZoom: Float,
    onSelectZoom: (Float) -> Unit,
    onResetView: () -> Unit,
    onFitContent: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Viewport Zoom", style = MaterialTheme.typography.titleMedium)
            Text(
                text = "${(currentZoom * 100f).roundToInt()}%",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(0.5f to "50%", 1f to "100%", 2f to "200%", 4f to "400%").forEach { (z, label) ->
                OutlinedButton(
                    onClick = { onSelectZoom(z) },
                    modifier = Modifier.weight(1f)
                ) {
                    Text(label, maxLines = 1)
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = onResetView,
                modifier = Modifier.weight(1f).testTag("reset_view_button")
            ) {
                Icon(Icons.Default.CenterFocusStrong, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.action_reset_view))
            }
            Button(
                onClick = onFitContent,
                modifier = Modifier.weight(1f).testTag("fit_content_button")
            ) {
                Icon(Icons.Default.FitScreen, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Fit Art")
            }
        }
    }
}

@Composable
fun ExportPopoverContent(
    onSaveViewport: () -> Unit,
    onSaveFullArtwork: () -> Unit,
    onSaveTransparent: () -> Unit,
    onSaveToHistory: () -> Unit,
    onShareDrawing: () -> Unit,
    onExportSvg: (() -> Unit)? = null,
    onExportPdf: (() -> Unit)? = null,
    onSaveVersionSnapshot: (() -> Unit)? = null,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = stringResource(R.string.action_export),
            style = MaterialTheme.typography.titleMedium
        )
        Button(
            onClick = onSaveToHistory,
            modifier = Modifier.fillMaxWidth().testTag("export_save_history_button")
        ) {
            Icon(Icons.Default.BookmarkAdd, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.action_save_history))
        }
        if (onSaveVersionSnapshot != null) {
            OutlinedButton(
                onClick = onSaveVersionSnapshot,
                modifier = Modifier.fillMaxWidth().testTag("save_version_snapshot_button")
            ) {
                Icon(Icons.Default.History, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Save Recovery Snapshot")
            }
        }
        OutlinedButton(
            onClick = onSaveViewport,
            modifier = Modifier.fillMaxWidth().testTag("save_viewport_button")
        ) {
            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Save Current View (PNG)")
        }
        OutlinedButton(
            onClick = onSaveFullArtwork,
            modifier = Modifier.fillMaxWidth().testTag("save_full_button")
        ) {
            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Save Full Artwork Bounds (PNG)")
        }
        OutlinedButton(
            onClick = onSaveTransparent,
            modifier = Modifier.fillMaxWidth().testTag("save_transparent_button")
        ) {
            Icon(Icons.Default.Layers, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Save Transparent Ink PNG")
        }
        if (onExportPdf != null) {
            OutlinedButton(
                onClick = onExportPdf,
                modifier = Modifier.fillMaxWidth().testTag("export_pdf_button")
            ) {
                Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Export as PDF Document")
            }
        }
        if (onExportSvg != null) {
            OutlinedButton(
                onClick = onExportSvg,
                modifier = Modifier.fillMaxWidth().testTag("export_svg_button")
            ) {
                Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Export Scalable Vector (SVG)")
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
        OutlinedButton(
            onClick = onShareDrawing,
            modifier = Modifier.fillMaxWidth().testTag("share_drawing_button")
        ) {
            Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.action_share_drawing))
        }
    }
}

@Composable
fun StickyNoteDialog(
    draft: StickyNoteDraftState,
    onConfirm: (text: String, colorArgb: Int) -> Unit,
    onDismiss: () -> Unit,
) {
    var noteText by remember(draft) { mutableStateOf(draft.initialText) }
    var selectedColorArgb by remember(draft) { mutableIntStateOf(draft.initialColorArgb) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (draft.editingElementId != null) "Edit Sticky Note" else "New Sticky Note",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = noteText,
                    onValueChange = { noteText = it },
                    placeholder = { Text("Write a note, idea, or reminder...") },
                    minLines = 3,
                    maxLines = 6,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("sticky_note_input")
                )
                Text("Paper Tone", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StickyNoteColors.forEachIndexed { idx, col ->
                        val argb = col.toArgb()
                        val picked = selectedColorArgb == argb
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(col)
                                .border(
                                    width = if (picked) 2.5.dp else 1.dp,
                                    color = if (picked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                    shape = CircleShape
                                )
                                .clickable { selectedColorArgb = argb }
                                .testTag("sticky_color_$idx")
                        ) {
                            if (picked) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = "Selected note color",
                                    tint = Color(0xFF1D1C22),
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(noteText, selectedColorArgb) },
                modifier = Modifier.testTag("confirm_sticky_note_button")
            ) {
                Text(if (draft.editingElementId != null) "Update Note" else "Place Note")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.clear_dialog_cancel))
            }
        }
    )
}

@Composable
fun TextAnnotationDialog(
    draft: TextDraftState,
    onConfirm: (text: String, fontSize: Float, hasBackdrop: Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    var text by remember(draft) { mutableStateOf(draft.initialText) }
    var fontSize by remember(draft) { mutableFloatStateOf(draft.initialFontSize) }
    var hasBackdrop by remember(draft) { mutableStateOf(draft.initialHasBackdrop) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = stringResource(R.string.text_dialog_title),
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    placeholder = { Text(stringResource(R.string.text_dialog_hint)) },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("text_annotation_input")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Font Size", style = MaterialTheme.typography.labelLarge)
                    Text("${fontSize.roundToInt()} px", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                }
                Slider(
                    value = fontSize,
                    onValueChange = { fontSize = it },
                    valueRange = 14f..72f,
                    modifier = Modifier.testTag("text_font_size_slider")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.text_dialog_bg_pill),
                        style = MaterialTheme.typography.bodyLarge
                    )
                    Switch(
                        checked = hasBackdrop,
                        onCheckedChange = { hasBackdrop = it },
                        modifier = Modifier.testTag("text_backdrop_switch")
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(text, fontSize, hasBackdrop) },
                modifier = Modifier.testTag("confirm_text_annotation_button")
            ) {
                Text(if (draft.editingElementId != null) "Update" else stringResource(R.string.text_dialog_add))
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("cancel_text_annotation_button")
            ) {
                Text(stringResource(R.string.clear_dialog_cancel))
            }
        }
    )
}

@Composable
fun SaveDrawingDialog(
    initialTitle: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var title by remember(initialTitle) { mutableStateOf(initialTitle) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = stringResource(R.string.save_dialog_title),
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text(stringResource(R.string.save_dialog_hint)) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("save_drawing_title_input")
            )
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(title) },
                modifier = Modifier.testTag("confirm_save_drawing_button")
            ) {
                Text(stringResource(R.string.save_dialog_confirm))
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("cancel_save_drawing_button")
            ) {
                Text(stringResource(R.string.clear_dialog_cancel))
            }
        }
    )
}

@Composable
fun ClearCanvasConfirmDialog(
    activeLayerName: String,
    onClearLayer: () -> Unit,
    onClearAll: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = stringResource(R.string.clear_dialog_title),
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Text(
                text = stringResource(R.string.clear_dialog_message),
                style = MaterialTheme.typography.bodyLarge
            )
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(
                    onClick = onClearLayer,
                    modifier = Modifier.testTag("clear_layer_button")
                ) {
                    Text("Clear $activeLayerName")
                }
                Button(
                    onClick = onClearAll,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("confirm_clear_button")
                ) {
                    Text(stringResource(R.string.clear_dialog_confirm))
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("cancel_clear_button")
            ) {
                Text(stringResource(R.string.clear_dialog_cancel))
            }
        }
    )
}

@Composable
fun OverlayPermissionDialog(
    onGrantSettings: () -> Unit,
    onOpenAppInfo: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = stringResource(R.string.overlay_permission_title),
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = stringResource(R.string.overlay_permission_message),
                    style = MaterialTheme.typography.bodyLarge
                )
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
                ) {
                    Text(
                        text = stringResource(R.string.overlay_permission_restricted_hint),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = onOpenAppInfo,
                    modifier = Modifier.testTag("overlay_app_info_button")
                ) {
                    Text(stringResource(R.string.overlay_permission_app_info))
                }
                Button(
                    onClick = onGrantSettings,
                    modifier = Modifier.testTag("grant_overlay_permission_button")
                ) {
                    Text(stringResource(R.string.overlay_permission_grant))
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("cancel_overlay_permission_button")
            ) {
                Text(stringResource(R.string.clear_dialog_cancel))
            }
        }
    )
}

@Composable
fun StudioPillSurface(
    modifier: Modifier = Modifier,
    alpha: Float = 0.96f,
    content: @Composable () -> Unit,
) {
    val safeAlpha = alpha.coerceIn(0.32f, 0.99f)
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = safeAlpha),
        tonalElevation = 2.dp,
        shadowElevation = 8.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.36f)),
        content = content
    )
}

@Composable
fun StudioIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    testTag: String,
) {
    IconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .testTag(testTag)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (enabled) tint else tint.copy(alpha = 0.3f),
            modifier = Modifier.size(21.dp)
        )
    }
}

@Composable
fun ThemeModeSegmentedRow(
    themeMode: AppThemeMode,
    onSelectThemeMode: (AppThemeMode) -> Unit,
    modifier: Modifier = Modifier,
) {
    val options = listOf(
        Triple(AppThemeMode.DARK, Icons.Default.DarkMode, stringResource(R.string.theme_dark)),
        Triple(AppThemeMode.LIGHT, Icons.Default.LightMode, stringResource(R.string.theme_light)),
        Triple(AppThemeMode.SYSTEM, Icons.Default.BrightnessAuto, stringResource(R.string.theme_system)),
    )
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        options.forEach { (mode, icon, label) ->
            val selected = themeMode == mode
            val bgColor by animateColorAsState(
                targetValue = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                label = "theme_btn_bg"
            )
            val fgColor by animateColorAsState(
                targetValue = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                label = "theme_btn_fg"
            )
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = bgColor,
                border = BorderStroke(
                    width = 1.dp,
                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
                ),
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { onSelectThemeMode(mode) }
                    .testTag("theme_${mode.name.lowercase()}_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = label,
                        tint = fgColor,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge,
                        color = fgColor,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
fun ToolChipButton(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
) {
    val bgColor by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
        label = "tool_bg"
    )
    val fgColor by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
        label = "tool_fg"
    )
    val elevation by animateDpAsState(
        targetValue = if (selected) 3.dp else 0.dp,
        label = "tool_elev"
    )

    Surface(
        shape = RoundedCornerShape(13.dp),
        color = bgColor,
        tonalElevation = elevation,
        shadowElevation = elevation,
        border = if (selected) {
            BorderStroke(1.dp, MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.3f))
        } else {
            null
        },
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(13.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = fgColor,
                modifier = Modifier.size(19.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                ),
                color = fgColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Box(
                modifier = Modifier
                    .width(14.dp)
                    .height(2.5.dp)
                    .clip(CircleShape)
                    .background(if (selected) fgColor else Color.Transparent)
            )
        }
    }
}

@Composable
private fun PenNibCaseCard(
    style: PenStyle,
    inkColor: Color,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String,
) {
    val bg by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        label = "nib_card_bg"
    )
    val borderColor by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.3f),
        label = "nib_card_border"
    )
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = bg,
        border = BorderStroke(if (selected) 1.8.dp else 1.dp, borderColor),
        modifier = Modifier
            .width(74.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            NibCanvasGraphic(
                style = style,
                inkColor = inkColor,
                modifier = Modifier.size(30.dp)
            )
            Text(
                text = style.uiLabel,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun NibInstrumentButton(
    instrument: PenStyle,
    label: String,
    inkColor: Color,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String,
) {
    val liftOffset by animateDpAsState(targetValue = if (selected) (-2).dp else 0.dp, label = "nib_lift")
    val bgColor by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
        label = "nib_btn_bg"
    )
    val fgColor by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
        label = "nib_btn_fg"
    )
    Surface(
        shape = RoundedCornerShape(13.dp),
        color = bgColor,
        border = if (selected) BorderStroke(1.4.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.75f)) else null,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(13.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            NibCanvasGraphic(
                style = instrument,
                inkColor = inkColor,
                modifier = Modifier
                    .size(21.dp)
                    .padding(top = if (liftOffset < 0.dp) 0.dp else 1.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                ),
                color = fgColor,
                maxLines = 1
            )
            Box(
                modifier = Modifier
                    .width(16.dp)
                    .height(2.5.dp)
                    .clip(CircleShape)
                    .background(if (selected) inkColor else Color.Transparent)
            )
        }
    }
}

@Composable
fun HighlighterNibButton(
    label: String,
    inkColor: Color,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String,
) {
    val bgColor by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
        label = "hi_btn_bg"
    )
    val fgColor by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
        label = "hi_btn_fg"
    )
    val bodyShade = MaterialTheme.colorScheme.surfaceVariant
    val outlineShade = MaterialTheme.colorScheme.onSurfaceVariant
    Surface(
        shape = RoundedCornerShape(13.dp),
        color = bgColor,
        border = if (selected) BorderStroke(1.4.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.75f)) else null,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(13.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Canvas(modifier = Modifier.size(21.dp)) {
                val w = size.width
                val h = size.height
                val chisel = Path().apply {
                    moveTo(w * 0.36f, h * 0.16f)
                    lineTo(w * 0.64f, h * 0.08f)
                    lineTo(w * 0.66f, h * 0.42f)
                    lineTo(w * 0.34f, h * 0.42f)
                    close()
                }
                drawPath(chisel, color = inkColor)
                drawRect(
                    color = inkColor.copy(alpha = 0.85f),
                    topLeft = Offset(w * 0.28f, h * 0.42f),
                    size = Size(w * 0.44f, h * 0.11f)
                )
                drawRect(
                    color = bodyShade,
                    topLeft = Offset(w * 0.25f, h * 0.53f),
                    size = Size(w * 0.50f, h * 0.41f)
                )
                drawRect(
                    color = outlineShade.copy(alpha = 0.45f),
                    topLeft = Offset(w * 0.25f, h * 0.53f),
                    size = Size(w * 0.50f, h * 0.41f),
                    style = Stroke(width = 1.dp.toPx())
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                ),
                color = fgColor,
                maxLines = 1
            )
            Box(
                modifier = Modifier
                    .width(16.dp)
                    .height(2.5.dp)
                    .clip(CircleShape)
                    .background(if (selected) inkColor else Color.Transparent)
            )
        }
    }
}

@Composable
fun EraserBlockButton(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String,
) {
    val bgColor by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent,
        label = "er_btn_bg"
    )
    val fgColor by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurface,
        label = "er_btn_fg"
    )
    val sleeveColor = MaterialTheme.colorScheme.surfaceVariant
    val eraserCap = MaterialTheme.colorScheme.secondary
    val outlineColor = MaterialTheme.colorScheme.onSurfaceVariant
    Surface(
        shape = RoundedCornerShape(13.dp),
        color = bgColor,
        border = if (selected) BorderStroke(1.4.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.8f)) else null,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(13.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Canvas(modifier = Modifier.size(21.dp)) {
                val w = size.width
                val h = size.height
                drawRoundRect(
                    color = eraserCap,
                    topLeft = Offset(w * 0.28f, h * 0.10f),
                    size = Size(w * 0.44f, h * 0.44f),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(w * 0.14f, w * 0.14f)
                )
                drawRoundRect(
                    color = sleeveColor,
                    topLeft = Offset(w * 0.25f, h * 0.44f),
                    size = Size(w * 0.50f, h * 0.48f),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(w * 0.08f, w * 0.08f)
                )
                drawRoundRect(
                    color = outlineColor.copy(alpha = 0.45f),
                    topLeft = Offset(w * 0.25f, h * 0.44f),
                    size = Size(w * 0.50f, h * 0.48f),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(w * 0.08f, w * 0.08f),
                    style = Stroke(width = 1.dp.toPx())
                )
                drawRect(
                    color = eraserCap.copy(alpha = 0.75f),
                    topLeft = Offset(w * 0.25f, h * 0.44f),
                    size = Size(w * 0.50f, h * 0.09f)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                ),
                color = fgColor,
                maxLines = 1
            )
            Box(
                modifier = Modifier
                    .width(16.dp)
                    .height(2.5.dp)
                    .clip(CircleShape)
                    .background(if (selected) eraserCap else Color.Transparent)
            )
        }
    }
}

@Composable
private fun NibCanvasGraphic(
    style: PenStyle,
    inkColor: Color,
    modifier: Modifier = Modifier,
) {
    val barrelBase = MaterialTheme.colorScheme.surfaceVariant
    val barrelBorder = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        when (style) {
            PenStyle.PENCIL -> {
                // Graphite lead tip
                val lead = Path().apply {
                    moveTo(w * 0.50f, h * 0.06f)
                    lineTo(w * 0.41f, h * 0.24f)
                    lineTo(w * 0.59f, h * 0.24f)
                    close()
                }
                drawPath(lead, color = inkColor)
                // Raw cedar wood cone
                val woodCone = Path().apply {
                    moveTo(w * 0.41f, h * 0.24f)
                    lineTo(w * 0.28f, h * 0.44f)
                    lineTo(w * 0.72f, h * 0.44f)
                    lineTo(w * 0.59f, h * 0.24f)
                    close()
                }
                drawPath(woodCone, color = Color(0xFFE7C28D))
                // Hexagonal lacquered barrel
                drawRect(
                    color = Color(0xFFD98A1A),
                    topLeft = Offset(w * 0.28f, h * 0.44f),
                    size = Size(w * 0.44f, h * 0.50f)
                )
                drawLine(
                    color = Color(0xFFFDE68A),
                    start = Offset(w * 0.43f, h * 0.44f),
                    end = Offset(w * 0.43f, h * 0.94f),
                    strokeWidth = w * 0.06f
                )
                drawLine(
                    color = Color(0xFFB45309),
                    start = Offset(w * 0.58f, h * 0.44f),
                    end = Offset(w * 0.58f, h * 0.94f),
                    strokeWidth = w * 0.06f
                )
            }
            PenStyle.FOUNTAIN -> {
                val nib = Path().apply {
                    moveTo(w * 0.50f, h * 0.07f)
                    lineTo(w * 0.30f, h * 0.36f)
                    lineTo(w * 0.37f, h * 0.48f)
                    lineTo(w * 0.63f, h * 0.48f)
                    lineTo(w * 0.70f, h * 0.36f)
                    close()
                }
                drawPath(nib, color = Color(0xFFD6DAE3))
                drawPath(nib, color = Color(0xFF475569), style = Stroke(width = 0.9.dp.toPx()))
                // Breather hole & slit
                drawLine(
                    color = Color(0xFF1E293B),
                    start = Offset(w * 0.50f, h * 0.10f),
                    end = Offset(w * 0.50f, h * 0.31f),
                    strokeWidth = w * 0.05f,
                    cap = StrokeCap.Round
                )
                drawCircle(color = inkColor, radius = w * 0.055f, center = Offset(w * 0.50f, h * 0.32f))
                // Ink collar & barrel
                drawRect(color = inkColor, topLeft = Offset(w * 0.29f, h * 0.48f), size = Size(w * 0.42f, h * 0.09f))
                drawRect(color = barrelBase, topLeft = Offset(w * 0.27f, h * 0.57f), size = Size(w * 0.46f, h * 0.37f))
                drawRect(color = barrelBorder, topLeft = Offset(w * 0.27f, h * 0.57f), size = Size(w * 0.46f, h * 0.37f), style = Stroke(width = 0.9.dp.toPx()))
            }
            PenStyle.CALLIGRAPHY -> {
                val chisel = Path().apply {
                    moveTo(w * 0.38f, h * 0.14f)
                    lineTo(w * 0.66f, h * 0.08f)
                    lineTo(w * 0.66f, h * 0.44f)
                    lineTo(w * 0.34f, h * 0.44f)
                    close()
                }
                drawPath(chisel, color = Color(0xFFCBD5E1))
                drawLine(
                    color = inkColor,
                    start = Offset(w * 0.38f, h * 0.14f),
                    end = Offset(w * 0.66f, h * 0.08f),
                    strokeWidth = w * 0.08f,
                    cap = StrokeCap.Square
                )
                drawRect(color = inkColor, topLeft = Offset(w * 0.28f, h * 0.44f), size = Size(w * 0.44f, h * 0.10f))
                drawRect(color = barrelBase, topLeft = Offset(w * 0.26f, h * 0.54f), size = Size(w * 0.48f, h * 0.40f))
                drawRect(color = barrelBorder, topLeft = Offset(w * 0.26f, h * 0.54f), size = Size(w * 0.48f, h * 0.40f), style = Stroke(width = 0.9.dp.toPx()))
            }
            PenStyle.BRUSH -> {
                val bristles = Path().apply {
                    moveTo(w * 0.52f, h * 0.06f)
                    quadraticTo(w * 0.30f, h * 0.26f, w * 0.34f, h * 0.44f)
                    lineTo(w * 0.66f, h * 0.44f)
                    quadraticTo(w * 0.69f, h * 0.24f, w * 0.52f, h * 0.06f)
                    close()
                }
                drawPath(bristles, color = inkColor)
                // Ferrule & handle
                drawRect(color = Color(0xFF94A3B8), topLeft = Offset(w * 0.31f, h * 0.44f), size = Size(w * 0.38f, h * 0.13f))
                drawRect(color = barrelBase, topLeft = Offset(w * 0.28f, h * 0.57f), size = Size(w * 0.44f, h * 0.37f))
                drawRect(color = barrelBorder, topLeft = Offset(w * 0.28f, h * 0.57f), size = Size(w * 0.44f, h * 0.37f), style = Stroke(width = 0.9.dp.toPx()))
            }
            PenStyle.NORMAL -> {
                // Ballpoint precision cone + ink band
                drawCircle(color = inkColor, radius = w * 0.065f, center = Offset(w * 0.50f, h * 0.11f))
                val cone = Path().apply {
                    moveTo(w * 0.50f, h * 0.12f)
                    lineTo(w * 0.31f, h * 0.44f)
                    lineTo(w * 0.69f, h * 0.44f)
                    close()
                }
                drawPath(cone, color = Color(0xFFCBD5E1))
                drawRect(color = inkColor, topLeft = Offset(w * 0.29f, h * 0.44f), size = Size(w * 0.42f, h * 0.10f))
                drawRect(color = barrelBase, topLeft = Offset(w * 0.28f, h * 0.54f), size = Size(w * 0.44f, h * 0.40f))
                drawRect(color = barrelBorder, topLeft = Offset(w * 0.28f, h * 0.54f), size = Size(w * 0.44f, h * 0.40f), style = Stroke(width = 0.9.dp.toPx()))
            }
        }
    }
}

private fun shapeIcon(shape: ShapeType): ImageVector {
    return when (shape) {
        ShapeType.LINE -> Icons.Outlined.HorizontalRule
        ShapeType.ARROW -> Icons.Default.NorthEast
        ShapeType.DOUBLE_ARROW -> Icons.Default.CompareArrows
        ShapeType.CONNECTOR -> Icons.Default.Timeline
        ShapeType.UNDERLINE -> Icons.Default.FormatUnderlined
        ShapeType.RECTANGLE -> Icons.Default.CropSquare
        ShapeType.OVAL -> Icons.Default.Circle
    }
}
