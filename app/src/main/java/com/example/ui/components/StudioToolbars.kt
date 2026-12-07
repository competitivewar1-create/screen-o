package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Circle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.CropSquare
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.NorthEast
import androidx.compose.material.icons.filled.PanTool
import androidx.compose.material.icons.filled.PictureInPictureAlt
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material.icons.outlined.HorizontalRule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.CanvasStyle
import com.example.model.DrawingTool
import com.example.model.HandwritingCandidate
import com.example.model.HandwritingInkStyle
import com.example.model.HandwritingMode
import com.example.model.RecognitionUiState
import com.example.model.ShapeType
import com.example.ui.theme.CanvasBlueprintBg
import com.example.ui.theme.CanvasDarkBg
import com.example.ui.theme.CanvasPaperBg
import com.example.ui.theme.InkSwatchPalette
import kotlin.math.roundToInt

enum class ActivePopover {
    NONE,
    STROKE_SIZE,
    COLOR_PALETTE,
    SHAPES,
    HANDWRITING_OPTIONS,
    CANVAS_STYLE,
    PHOTO_OVERLAY,
    EXPORT,
}

@Composable
fun TopStudioBar(
    canUndo: Boolean,
    canRedo: Boolean,
    hasPhoto: Boolean,
    zoom: Float,
    isExporting: Boolean,
    isOverlayActive: Boolean,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onImportPhoto: () -> Unit,
    onTogglePhotoPanel: () -> Unit,
    onToggleCanvasStyle: () -> Unit,
    onResetView: () -> Unit,
    onToggleOverlay: (Boolean) -> Unit,
    onToggleExport: () -> Unit,
    onClearRequest: () -> Unit,
    onHideUi: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Left cluster: Canvas Style + Photo Import / Layers
            StudioPillSurface {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 2.dp)
                ) {
                    StudioIconButton(
                        icon = Icons.Default.GridOn,
                        contentDescription = stringResource(R.string.action_canvas_style),
                        onClick = onToggleCanvasStyle,
                        testTag = "canvas_style_button"
                    )
                    StudioIconButton(
                        icon = Icons.Default.AddPhotoAlternate,
                        contentDescription = stringResource(R.string.action_import_photo),
                        onClick = onImportPhoto,
                        testTag = "import_photo_button"
                    )
                    if (hasPhoto) {
                        StudioIconButton(
                            icon = Icons.Default.Layers,
                            contentDescription = stringResource(R.string.action_photo_layers),
                            onClick = onTogglePhotoPanel,
                            tint = MaterialTheme.colorScheme.primary,
                            testTag = "photo_layers_button"
                        )
                    }
                }
            }

            // Center cluster: Undo / Redo + Zoom HUD
            StudioPillSurface {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 2.dp)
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
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .clickable(onClick = onResetView)
                            .minimumInteractiveComponentSize()
                            .padding(horizontal = 6.dp, vertical = 6.dp)
                            .testTag("zoom_reset_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "${(zoom * 100f).roundToInt()}%",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            // Right cluster: Export + Clear + Focus Mode
            StudioPillSurface {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 2.dp)
                ) {
                    if (isExporting) {
                        Box(
                            modifier = Modifier.size(48.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp
                            )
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
                        testTag = "clear_canvas_button"
                    )
                    StudioIconButton(
                        icon = Icons.Default.VisibilityOff,
                        contentDescription = stringResource(R.string.action_hide_ui),
                        onClick = onHideUi,
                        testTag = "hide_ui_button"
                    )
                }
            }
        }

        // Second strip: Mode Quick Toggle (Draw | Write | Pan) + Over App Toggle Switch
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Segmented quick mode toggle pill
            StudioPillSurface {
                Row(
                    modifier = Modifier.padding(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    // Draw-Over-Apps toggle switch right on the quick toggle bar
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(20.dp))
                            .clickable { onToggleOverlay(!isOverlayActive) }
                            .padding(start = 10.dp, end = 6.dp, top = 2.dp, bottom = 2.dp)
                            .testTag("overlay_toggle_row")
                    ) {
                        Icon(
                            imageVector = Icons.Default.PictureInPictureAlt,
                            contentDescription = null,
                            tint = if (isOverlayActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.overlay_toggle_label),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(Modifier.width(6.dp))
                        Switch(
                            checked = isOverlayActive,
                            onCheckedChange = onToggleOverlay,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                                checkedTrackColor = MaterialTheme.colorScheme.primary
                            ),
                            modifier = Modifier.testTag("overlay_toggle_switch")
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ModeToggleAndRecognizeStrip(
    activeTool: DrawingTool,
    onSelectMode: (DrawingTool) -> Unit,
    onRecognizeInk: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .padding(horizontal = 12.dp)
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        StudioPillSurface {
            Row(
                modifier = Modifier.padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ModeSegmentButton(
                    icon = Icons.Default.Edit,
                    label = stringResource(R.string.mode_draw),
                    selected = activeTool == DrawingTool.PEN || activeTool == DrawingTool.HIGHLIGHTER || activeTool == DrawingTool.SHAPE,
                    onClick = { onSelectMode(DrawingTool.PEN) },
                    testTag = "mode_toggle_draw"
                )
                ModeSegmentButton(
                    icon = Icons.Default.Draw,
                    label = stringResource(R.string.mode_handwrite),
                    selected = activeTool == DrawingTool.HANDWRITE,
                    onClick = { onSelectMode(DrawingTool.HANDWRITE) },
                    testTag = "mode_toggle_handwrite"
                )
                ModeSegmentButton(
                    icon = Icons.Default.PanTool,
                    label = stringResource(R.string.mode_pan),
                    selected = activeTool == DrawingTool.PAN,
                    onClick = { onSelectMode(DrawingTool.PAN) },
                    testTag = "mode_toggle_pan"
                )
            }
        }

        // Quick Smart Handwriting Recognize Action Pill
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.primaryContainer,
            tonalElevation = 4.dp,
            shadowElevation = 6.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .clip(RoundedCornerShape(24.dp))
                .clickable(onClick = onRecognizeInk)
                .testTag("recognize_ink_pill")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.AutoAwesome,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = stringResource(R.string.action_recognize_handwriting),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
        }
    }
}

@Composable
private fun ModeSegmentButton(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String,
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
fun BottomStudioDock(
    activeTool: DrawingTool,
    activeShape: ShapeType,
    selectedColor: Color,
    activeStrokeWidth: Float,
    activePopover: ActivePopover,
    onSelectTool: (DrawingTool) -> Unit,
    onTogglePopover: (ActivePopover) -> Unit,
    onZoomIn: () -> Unit,
    onZoomOut: () -> Unit,
    modifier: Modifier = Modifier,
) {
    StudioPillSurface(
        modifier = modifier
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .widthIn(max = 680.dp)
    ) {
        Row(
            modifier = Modifier
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            ToolChipButton(
                icon = Icons.Default.PanTool,
                label = stringResource(R.string.tool_pan),
                selected = activeTool == DrawingTool.PAN,
                onClick = { onSelectTool(DrawingTool.PAN) },
                testTag = "tool_pan_button"
            )
            ToolChipButton(
                icon = Icons.Default.Edit,
                label = stringResource(R.string.tool_pen),
                selected = activeTool == DrawingTool.PEN,
                onClick = { onSelectTool(DrawingTool.PEN) },
                testTag = "tool_pen_button"
            )
            ToolChipButton(
                icon = Icons.Default.Draw,
                label = stringResource(R.string.tool_handwrite),
                selected = activeTool == DrawingTool.HANDWRITE || activePopover == ActivePopover.HANDWRITING_OPTIONS,
                onClick = {
                    if (activeTool != DrawingTool.HANDWRITE) {
                        onSelectTool(DrawingTool.HANDWRITE)
                    } else {
                        onTogglePopover(ActivePopover.HANDWRITING_OPTIONS)
                    }
                },
                testTag = "tool_handwrite_button"
            )
            ToolChipButton(
                icon = Icons.Default.Brush,
                label = stringResource(R.string.tool_highlighter),
                selected = activeTool == DrawingTool.HIGHLIGHTER,
                onClick = { onSelectTool(DrawingTool.HIGHLIGHTER) },
                testTag = "tool_highlighter_button"
            )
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
            ToolChipButton(
                icon = Icons.Default.AutoFixHigh,
                label = stringResource(R.string.tool_eraser),
                selected = activeTool == DrawingTool.ERASER,
                onClick = { onSelectTool(DrawingTool.ERASER) },
                testTag = "tool_eraser_button"
            )

            Box(
                modifier = Modifier
                    .padding(horizontal = 4.dp)
                    .width(1.dp)
                    .height(28.dp)
                    .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
            )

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
                        .background(selectedColor)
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

            // Stroke size button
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
                                    selectedColor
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
        }
    }
}

@Composable
fun StudioPopoverContainer(
    visible: Boolean,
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
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.97f),
            tonalElevation = 6.dp,
            shadowElevation = 10.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
            modifier = Modifier
                .padding(horizontal = 16.dp)
                .widthIn(max = 440.dp)
        ) {
            Box(modifier = Modifier.padding(16.dp)) {
                content()
            }
        }
    }
}

@Composable
fun HandwritingOptionsPopoverContent(
    inkStyle: HandwritingInkStyle,
    recognitionMode: HandwritingMode,
    onSelectInkStyle: (HandwritingInkStyle) -> Unit,
    onSelectRecognitionMode: (HandwritingMode) -> Unit,
    onRecognizeClick: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            text = stringResource(R.string.handwriting_options_title),
            style = MaterialTheme.typography.titleMedium
        )

        Text(
            text = stringResource(R.string.handwriting_style_label),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val styles = listOf(
                HandwritingInkStyle.SMOOTH_PEN to stringResource(R.string.ink_style_smooth),
                HandwritingInkStyle.FOUNTAIN_NIB to stringResource(R.string.ink_style_fountain),
                HandwritingInkStyle.FINE_LINER to stringResource(R.string.ink_style_fineliner),
                HandwritingInkStyle.BRUSH_INK to stringResource(R.string.ink_style_brush),
            )
            styles.forEach { (style, label) ->
                FilterChip(
                    selected = inkStyle == style,
                    onClick = { onSelectInkStyle(style) },
                    label = { Text(label) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier.testTag("ink_style_${style.name.lowercase()}")
                )
            }
        }

        Text(
            text = stringResource(R.string.recognition_mode_label),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val modes = listOf(
                HandwritingMode.STANDARD_TEXT to stringResource(R.string.rec_mode_text),
                HandwritingMode.CURSIVE to stringResource(R.string.rec_mode_cursive),
                HandwritingMode.MATH_FORMULA to stringResource(R.string.rec_mode_math),
                HandwritingMode.FORMATTED_NOTE to stringResource(R.string.rec_mode_note),
            )
            modes.forEach { (mode, label) ->
                FilterChip(
                    selected = recognitionMode == mode,
                    onClick = { onSelectRecognitionMode(mode) },
                    label = { Text(label) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                    ),
                    modifier = Modifier.testTag("rec_mode_${mode.name.lowercase()}")
                )
            }
        }

        Button(
            onClick = onRecognizeClick,
            modifier = Modifier.fillMaxWidth().testTag("popover_recognize_button")
        ) {
            Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.action_recognize_handwriting))
        }
    }
}

@Composable
fun RecognitionCandidatesCard(
    uiState: RecognitionUiState,
    onApplyCandidate: (HandwritingCandidate) -> Unit,
    onCopyCandidate: (HandwritingCandidate) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AnimatedVisibility(
        visible = uiState !is RecognitionUiState.Idle,
        modifier = modifier,
        enter = fadeIn() + slideInVertically(initialOffsetY = { it / 4 }),
        exit = fadeOut() + slideOutVertically(targetOffsetY = { it / 4 })
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.98f),
            tonalElevation = 8.dp,
            shadowElevation = 12.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
            modifier = Modifier
                .padding(horizontal = 14.dp)
                .widthIn(max = 520.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.TextFields,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = stringResource(R.string.recognition_results_title),
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("dismiss_recognition_button")
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "Close")
                    }
                }

                when (uiState) {
                    RecognitionUiState.Idle -> Unit
                    RecognitionUiState.Recognizing -> {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.5.dp)
                            Spacer(Modifier.width(12.dp))
                            Text("Analyzing handwriting strokes...", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    is RecognitionUiState.Error -> {
                        Text(
                            text = uiState.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                    is RecognitionUiState.Success -> {
                        uiState.result.notice?.let { notice ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Info,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = notice,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            uiState.result.candidates.forEachIndexed { index, candidate ->
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(16.dp))
                                        .clickable { onApplyCandidate(candidate) }
                                        .testTag("candidate_option_$index")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(
                                            modifier = Modifier.weight(1f),
                                            verticalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            Row(
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = candidate.label,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                                Text(
                                                    text = "${candidate.confidencePercent}%",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            Text(
                                                text = candidate.text,
                                                style = MaterialTheme.typography.bodyLarge,
                                                fontWeight = FontWeight.Medium,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            IconButton(
                                                onClick = { onCopyCandidate(candidate) },
                                                modifier = Modifier.testTag("copy_candidate_$index")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.ContentCopy,
                                                    contentDescription = stringResource(R.string.recognition_copy_action),
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                            TextButton(
                                                onClick = { onApplyCandidate(candidate) },
                                                modifier = Modifier.testTag("apply_candidate_$index")
                                            ) {
                                                Text(stringResource(R.string.recognition_insert_action))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun OverlayPermissionDialog(
    onGrantSettings: () -> Unit,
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
            Text(
                text = stringResource(R.string.overlay_permission_message),
                style = MaterialTheme.typography.bodyLarge
            )
        },
        confirmButton = {
            Button(
                onClick = onGrantSettings,
                modifier = Modifier.testTag("grant_overlay_permission_button")
            ) {
                Text(stringResource(R.string.overlay_permission_grant))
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
fun StrokeWidthPopoverContent(
    activeTool: DrawingTool,
    strokeWidth: Float,
    selectedColor: Color,
    onWidthChange: (Float) -> Unit,
) {
    val range = when (activeTool) {
        DrawingTool.HIGHLIGHTER -> 10f..72f
        DrawingTool.ERASER -> 12f..84f
        DrawingTool.SHAPE -> 2f..32f
        DrawingTool.HANDWRITE -> 2f..24f
        else -> 2f..40f
    }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.action_stroke_size),
                style = MaterialTheme.typography.titleMedium
            )
            Text(
                text = "${strokeWidth.roundToInt()} px",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(36.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.75f)
                    .height((strokeWidth / 2f).coerceIn(2f, 28f).dp)
                    .clip(CircleShape)
                    .background(
                        if (activeTool == DrawingTool.ERASER) {
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
                        } else if (activeTool == DrawingTool.HIGHLIGHTER) {
                            selectedColor.copy(alpha = 0.45f)
                        } else {
                            selectedColor
                        }
                    )
            )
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
    }
}

@Composable
fun ColorPalettePopoverContent(
    selectedColor: Color,
    onSelectColor: (Color) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            text = stringResource(R.string.action_color_palette),
            style = MaterialTheme.typography.titleMedium
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            InkSwatchPalette.forEachIndexed { index, swatch ->
                val isSelected = swatch == selectedColor
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(swatch)
                        .border(
                            width = if (isSelected) 3.dp else 1.5.dp,
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.outline
                            },
                            shape = CircleShape
                        )
                        .clickable { onSelectColor(swatch) }
                        .testTag("color_swatch_$index"),
                    contentAlignment = Alignment.Center
                ) {
                    if (isSelected) {
                        val checkTint = if (
                            swatch.red * 0.299f + swatch.green * 0.587f + swatch.blue * 0.114f > 0.6f
                        ) {
                            Color.Black
                        } else {
                            Color.White
                        }
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = null,
                            tint = checkTint,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ShapesPopoverContent(
    activeShape: ShapeType,
    onSelectShape: (ShapeType) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = stringResource(R.string.tool_shape),
            style = MaterialTheme.typography.titleMedium
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ShapeType.entries.forEach { shape ->
                val label = when (shape) {
                    ShapeType.LINE -> stringResource(R.string.shape_line)
                    ShapeType.ARROW -> stringResource(R.string.shape_arrow)
                    ShapeType.RECTANGLE -> stringResource(R.string.shape_rect)
                    ShapeType.OVAL -> stringResource(R.string.shape_oval)
                }
                ToolChipButton(
                    icon = shapeIcon(shape),
                    label = label,
                    selected = activeShape == shape,
                    onClick = { onSelectShape(shape) },
                    modifier = Modifier.weight(1f),
                    testTag = "shape_${shape.name.lowercase()}"
                )
            }
        }
    }
}

@Composable
fun CanvasStylePopoverContent(
    currentStyle: CanvasStyle,
    onSelectStyle: (CanvasStyle) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
                CanvasStyle.DOT_GRID to stringResource(R.string.canvas_dots),
                CanvasStyle.DRAFT_GRID to stringResource(R.string.canvas_grid),
                CanvasStyle.BLUEPRINT to stringResource(R.string.canvas_blueprint),
                CanvasStyle.DARK_BOARD to "Dark"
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
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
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
    }
}

@Composable
fun PhotoOverlayPopoverContent(
    opacity: Float,
    onOpacityChange: (Float) -> Unit,
    onCenterPhoto: () -> Unit,
    onReplacePhoto: () -> Unit,
    onClearPhoto: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.photo_opacity_label),
                style = MaterialTheme.typography.titleMedium
            )
            Text(
                text = "${(opacity * 100f).roundToInt()}%",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )
        }

        Slider(
            value = opacity,
            onValueChange = onOpacityChange,
            valueRange = 0.1f..1f,
            modifier = Modifier.testTag("photo_opacity_slider")
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = onCenterPhoto,
                modifier = Modifier.weight(1f).testTag("center_photo_button")
            ) {
                Icon(Icons.Default.CenterFocusStrong, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.photo_fit_view))
            }
            OutlinedButton(
                onClick = onReplacePhoto,
                modifier = Modifier.weight(1f).testTag("replace_photo_button")
            ) {
                Icon(Icons.Default.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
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

@Composable
fun ExportPopoverContent(
    onSaveViewport: () -> Unit,
    onSaveFullArtwork: () -> Unit,
    onShareDrawing: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = stringResource(R.string.action_export),
            style = MaterialTheme.typography.titleMedium
        )
        Button(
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
            Text("Save Full Canvas Bounds (PNG)")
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
fun ClearCanvasConfirmDialog(
    onConfirm: () -> Unit,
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
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                modifier = Modifier.testTag("confirm_clear_button")
            ) {
                Text(stringResource(R.string.clear_dialog_confirm))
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
fun StudioPillSurface(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
        tonalElevation = 4.dp,
        shadowElevation = 8.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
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
fun ToolChipButton(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
) {
    val bgColor = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent
    val fgColor = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = bgColor,
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = fgColor,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                ),
                color = fgColor,
                maxLines = 1
            )
        }
    }
}

private fun shapeIcon(shape: ShapeType): ImageVector {
    return when (shape) {
        ShapeType.LINE -> Icons.Outlined.HorizontalRule
        ShapeType.ARROW -> Icons.Default.NorthEast
        ShapeType.RECTANGLE -> Icons.Default.CropSquare
        ShapeType.OVAL -> Icons.Default.Circle
    }
}
