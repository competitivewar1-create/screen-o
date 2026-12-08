package com.example.ui.components

import android.content.Context
import android.content.Intent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.DrawingTool
import com.example.model.HandwritingLanguageOption
import com.example.model.InputDrawMode
import com.example.model.PendingHandwritingResult
import com.example.model.ShapeType
import com.example.model.StylusQuickMenuAction
import com.example.model.defaultCustomStickers
import com.example.model.defaultStylusQuickMenuActions
import com.example.model.defaultStylusQuickMenuColors
import com.example.ui.theme.GoldPremium
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun StickersPopoverContent(
    activeSticker: String,
    stickers: List<String> = defaultCustomStickers(),
    isPremium: Boolean = false,
    onSelectSticker: (String) -> Unit,
    onAddCustomSticker: (String) -> Unit = {},
    onOpenPremium: () -> Unit = {},
) {
    var showAddDialog by remember { mutableStateOf(false) }
    var customInput by remember { mutableStateOf("") }
    val limit = if (isPremium) 100 else 8

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "${stringResource(R.string.tool_sticker)} (${stickers.size}/$limit)",
                style = MaterialTheme.typography.titleMedium
            )
            TextButton(
                onClick = {
                    if (stickers.size >= limit && !isPremium) onOpenPremium() else showAddDialog = true
                },
                modifier = Modifier.testTag("add_custom_sticker_button")
            ) {
                Text(if (stickers.size >= limit && !isPremium) "🔒 + Custom" else "+ Custom")
            }
        }
        stickers.chunked(4).forEach { row ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { glyph ->
                    val selected = glyph == activeSticker
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(
                            width = if (selected) 2.dp else 1.dp,
                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onSelectSticker(glyph) }
                    ) {
                        Column(
                            modifier = Modifier.padding(vertical = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(text = glyph, fontSize = 22.sp)
                        }
                    }
                }
                repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }

    if (showAddDialog) {
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text("Add Custom Sticker") },
            text = {
                OutlinedTextField(
                    value = customInput,
                    onValueChange = { customInput = it },
                    label = { Text("Emoji or short label (e.g. 🚀)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("custom_sticker_input")
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val trimmed = customInput.trim()
                        if (trimmed.isNotEmpty()) {
                            onAddCustomSticker(trimmed)
                            onSelectSticker(trimmed)
                            customInput = ""
                        }
                        showAddDialog = false
                    },
                    modifier = Modifier.testTag("confirm_custom_sticker_button")
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) {
                    Text(stringResource(R.string.clear_dialog_cancel))
                }
            }
        )
    }
}

@Composable
fun LassoSelectionActionBar(
    count: Int,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
    onDone: () -> Unit,
    onAutoCorrectText: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    StudioPillSurface(modifier = modifier.testTag("lasso_action_bar")) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "$count selected",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold
            )
            if (onAutoCorrectText != null) {
                Button(
                    onClick = onAutoCorrectText,
                    modifier = Modifier.testTag("lasso_autocorrect_button")
                ) {
                    Text("✍ Auto-Text")
                }
            }
            OutlinedButton(onClick = onDuplicate, modifier = Modifier.testTag("lasso_duplicate_button")) {
                Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Duplicate")
            }
            OutlinedButton(
                onClick = onDelete,
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                modifier = Modifier.testTag("lasso_delete_button")
            ) {
                Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Delete")
            }
            TextButton(onClick = onDone) { Text("Done") }
        }
    }
}

@Composable
fun HandwritingAutoCorrectBanner(
    pending: PendingHandwritingResult,
    onAccept: (String) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var editedText by remember(pending) { mutableStateOf(pending.correctedText) }
    val langLabel = HandwritingLanguageOption.entries
        .firstOrNull { it.tag.equals(pending.languageTag, ignoreCase = true) }
        ?.displayLabel ?: pending.languageTag

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
        tonalElevation = 6.dp,
        shadowElevation = 10.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .testTag("handwriting_autocorrect_banner")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "✍ Pen Auto-Correct • $langLabel",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = if (pending.usedMlKit) "ML Kit" else "On-device",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (pending.rawText != pending.correctedText) {
                Text(
                    text = "Recognized: \"${pending.rawText}\"",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            OutlinedTextField(
                value = editedText,
                onValueChange = { editedText = it },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().testTag("autocorrect_result_input")
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("autocorrect_dismiss_button")
                ) {
                    Text("Keep Ink")
                }
                Spacer(Modifier.width(8.dp))
                Button(
                    onClick = { onAccept(editedText) },
                    modifier = Modifier.testTag("autocorrect_apply_button")
                ) {
                    Text("Apply Text")
                }
            }
        }
    }
}

@Composable
fun PenShortcutRingOverlay(
    anchorScreen: Offset? = null,
    actions: List<StylusQuickMenuAction> = defaultStylusQuickMenuActions,
    quickColors: List<Int> = defaultStylusQuickMenuColors,
    activeTool: DrawingTool = DrawingTool.PEN,
    activeShape: ShapeType = ShapeType.ARROW,
    selectedColor: Color = Color(0xFF0B6E7A),
    isUiHidden: Boolean = false,
    onExecuteAction: (StylusQuickMenuAction) -> Unit = {},
    onSelectTool: (DrawingTool) -> Unit = {},
    onUndo: () -> Unit = {},
    onSelectColor: (Color) -> Unit = {},
    onToggleActionSlot: (StylusQuickMenuAction) -> Unit = {},
    onMoveActionSlot: (Int, Int) -> Unit = { _, _ -> },
    onSaveQuickColors: (List<Int>) -> Unit = {},
    onResetMenu: () -> Unit = {},
    onDismiss: () -> Unit,
) {
    var showCustomizer by remember { mutableStateOf(false) }
    val scaleAnim = remember { Animatable(0.68f) }

    LaunchedEffect(anchorScreen) {
        scaleAnim.snapTo(0.68f)
        scaleAnim.animateTo(
            targetValue = 1f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMediumLow
            )
        )
    }

    val safeActions = actions.ifEmpty { defaultStylusQuickMenuActions }.take(8)
    val safeColors = quickColors.ifEmpty { defaultStylusQuickMenuColors }.take(6)

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.14f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            )
            .testTag("stylus_point_menu_overlay")
    ) {
        val density = LocalDensity.current
        val viewportW = with(density) { maxWidth.toPx() }
        val viewportH = with(density) { maxHeight.toPx() }

        val ringRadiusPx = with(density) { 94.dp.toPx() }
        val nodeSizePx = with(density) { 56.dp.toPx() }
        val halfRingW = ringRadiusPx + nodeSizePx * 0.65f
        val topClearancePx = ringRadiusPx + nodeSizePx * 0.65f
        val bottomClearancePx = ringRadiusPx + with(density) { 104.dp.toPx() }

        val rawAnchor = anchorScreen ?: Offset(viewportW / 2f, viewportH / 2f)
        val centerX = rawAnchor.x.coerceIn(
            minimumValue = halfRingW.coerceAtMost(viewportW / 2f),
            maximumValue = (viewportW - halfRingW).coerceAtLeast(viewportW / 2f)
        )
        val centerY = rawAnchor.y.coerceIn(
            minimumValue = topClearancePx.coerceAtMost(viewportH / 2f),
            maximumValue = (viewportH - bottomClearancePx).coerceAtLeast(viewportH / 2f)
        )

        // Subtle glowing point-of-contact anchor marker where the stylus pressed
        val primaryRingColor = MaterialTheme.colorScheme.primary
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                color = primaryRingColor.copy(alpha = 0.16f),
                radius = ringRadiusPx + nodeSizePx * 0.45f,
                center = Offset(centerX, centerY)
            )
            drawCircle(
                color = primaryRingColor.copy(alpha = 0.42f),
                radius = 12.dp.toPx(),
                center = rawAnchor
            )
            drawCircle(
                color = Color.White,
                radius = 4.5.dp.toPx(),
                center = rawAnchor
            )
        }

        // Radial nodes centered directly around the stylus tip
        safeActions.forEachIndexed { index, action ->
            val angleRad = (-90.0 + index * (360.0 / safeActions.size)) * PI / 180.0
            val nx = centerX + (ringRadiusPx * cos(angleRad)).toFloat() * scaleAnim.value
            val ny = centerY + (ringRadiusPx * sin(angleRad)).toFloat() * scaleAnim.value
            val isSelected = when (action) {
                StylusQuickMenuAction.PEN -> activeTool == DrawingTool.PEN
                StylusQuickMenuAction.HIGHLIGHTER -> activeTool == DrawingTool.HIGHLIGHTER
                StylusQuickMenuAction.ERASER -> activeTool == DrawingTool.ERASER
                StylusQuickMenuAction.LASSO -> activeTool == DrawingTool.LASSO
                StylusQuickMenuAction.LASER -> activeTool == DrawingTool.LASER
                StylusQuickMenuAction.LINE -> activeTool == DrawingTool.SHAPE && activeShape == ShapeType.LINE
                StylusQuickMenuAction.ARROW -> activeTool == DrawingTool.SHAPE && activeShape == ShapeType.ARROW
                StylusQuickMenuAction.RECTANGLE -> activeTool == DrawingTool.SHAPE && activeShape == ShapeType.RECTANGLE
                StylusQuickMenuAction.CIRCLE -> activeTool == DrawingTool.SHAPE && activeShape == ShapeType.OVAL
                StylusQuickMenuAction.TEXT -> activeTool == DrawingTool.TEXT
                StylusQuickMenuAction.STICKER -> activeTool == DrawingTool.STICKER
                StylusQuickMenuAction.PAN -> activeTool == DrawingTool.PAN
                StylusQuickMenuAction.TOGGLE_FULLSCREEN -> isUiHidden
                else -> false
            }

            Surface(
                shape = CircleShape,
                color = if (isSelected) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.surface.copy(alpha = 0.94f)
                },
                border = BorderStroke(
                    width = if (isSelected) 2.dp else 1.dp,
                    color = if (isSelected) Color.White else MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
                ),
                shadowElevation = 6.dp,
                modifier = Modifier
                    .offset {
                        IntOffset(
                            (nx - nodeSizePx / 2f).roundToInt(),
                            (ny - nodeSizePx / 2f).roundToInt()
                        )
                    }
                    .size(56.dp)
                    .graphicsLayer {
                        scaleX = scaleAnim.value
                        scaleY = scaleAnim.value
                    }
                    .clip(CircleShape)
                    .clickable {
                        onExecuteAction(action)
                        // Keep fallback compatibility if callers only wired onSelectTool/onUndo
                        when (action) {
                            StylusQuickMenuAction.PEN -> onSelectTool(DrawingTool.PEN)
                            StylusQuickMenuAction.HIGHLIGHTER -> onSelectTool(DrawingTool.HIGHLIGHTER)
                            StylusQuickMenuAction.ERASER -> onSelectTool(DrawingTool.ERASER)
                            StylusQuickMenuAction.LASSO -> onSelectTool(DrawingTool.LASSO)
                            StylusQuickMenuAction.LASER -> onSelectTool(DrawingTool.LASER)
                            StylusQuickMenuAction.TEXT -> onSelectTool(DrawingTool.TEXT)
                            StylusQuickMenuAction.STICKER -> onSelectTool(DrawingTool.STICKER)
                            StylusQuickMenuAction.PAN -> onSelectTool(DrawingTool.PAN)
                            StylusQuickMenuAction.UNDO -> onUndo()
                            else -> Unit
                        }
                        onDismiss()
                    }
                    .testTag("stylus_menu_action_${action.name.lowercase()}")
            ) {
                Column(
                    modifier = Modifier.fillMaxSize().padding(3.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = action.glyph,
                        fontSize = 16.sp,
                        color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (action == StylusQuickMenuAction.TOGGLE_FULLSCREEN && isUiHidden) "Show UI" else action.shortLabel,
                        fontSize = 9.sp,
                        lineHeight = 10.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Clip,
                        color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Central dismiss hub directly under the point
        val hubSizePx = with(density) { 48.dp.toPx() }
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
            border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)),
            shadowElevation = 8.dp,
            modifier = Modifier
                .offset {
                    IntOffset(
                        (centerX - hubSizePx / 2f).roundToInt(),
                        (centerY - hubSizePx / 2f).roundToInt()
                    )
                }
                .size(48.dp)
                .clip(CircleShape)
                .clickable(onClick = onDismiss)
                .testTag("stylus_menu_center_close")
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Close Stylus Menu",
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        // Quick-color swatches & Customize trigger pill directly below the radial wheel
        val footerHalfW = with(density) { 148.dp.toPx() }
        val footerX = centerX.coerceIn(
            minimumValue = footerHalfW.coerceAtMost(viewportW / 2f),
            maximumValue = (viewportW - footerHalfW).coerceAtLeast(viewportW / 2f)
        )
        val footerY = (centerY + ringRadiusPx + with(density) { 38.dp.toPx() })
            .coerceAtMost(viewportH - with(density) { 64.dp.toPx() })

        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
            shadowElevation = 8.dp,
            modifier = Modifier
                .offset {
                    IntOffset(
                        (footerX - footerHalfW).roundToInt(),
                        footerY.roundToInt()
                    )
                }
                .width(296.dp)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                )
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    safeColors.forEachIndexed { idx, argb ->
                        val c = Color(argb)
                        val active = c.toArgb() == selectedColor.toArgb()
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(c)
                                .border(
                                    width = if (active) 2.5.dp else 1.dp,
                                    color = if (active) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.7f),
                                    shape = CircleShape
                                )
                                .clickable {
                                    onSelectColor(c)
                                    onDismiss()
                                }
                                .testTag("stylus_menu_color_$idx")
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { showCustomizer = true }
                        .testTag("stylus_menu_customize_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Tune,
                            contentDescription = "Customize Stylus Menu",
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "Edit",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }
        }
    }

    if (showCustomizer) {
        StylusMenuCustomizerDialog(
            activeActions = safeActions,
            activeColors = safeColors,
            currentInkColorArgb = selectedColor.toArgb(),
            onToggleAction = onToggleActionSlot,
            onMoveAction = onMoveActionSlot,
            onSaveColors = onSaveQuickColors,
            onResetDefaults = onResetMenu,
            onDismiss = { showCustomizer = false }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StylusMenuCustomizerDialog(
    activeActions: List<StylusQuickMenuAction>,
    activeColors: List<Int>,
    currentInkColorArgb: Int,
    onToggleAction: (StylusQuickMenuAction) -> Unit,
    onMoveAction: (Int, Int) -> Unit,
    onSaveColors: (List<Int>) -> Unit,
    onResetDefaults: () -> Unit,
    onDismiss: () -> Unit,
) {
    val curatedSwatches = remember(currentInkColorArgb) {
        (listOf(currentInkColorArgb) + listOf(
            0xFF0B6E7A.toInt(),
            0xFF102A3A.toInt(),
            0xFFEF4444.toInt(),
            0xFFF59E0B.toInt(),
            0xFF2563EB.toInt(),
            0xFF10B981.toInt(),
            0xFF8B5CF6.toInt(),
            0xFFEC4899.toInt(),
            0xFFFFFFFF.toInt(),
            0xFF000000.toInt(),
            0xFF14B8A6.toInt(),
        )).distinct()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Customize Stylus Menu", fontWeight = FontWeight.Bold)
                TextButton(
                    onClick = onResetDefaults,
                    modifier = Modifier.testTag("stylus_customizer_reset")
                ) {
                    Icon(Icons.Default.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Reset")
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Radial Wheel Order (${activeActions.size}/8 • Min 3)",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
                activeActions.forEachIndexed { index, item ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "${index + 1}. ${item.glyph} ${item.shortLabel}",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                enabled = index > 0,
                                onClick = { onMoveAction(index, -1) },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Move earlier")
                            }
                            IconButton(
                                enabled = index < activeActions.lastIndex,
                                onClick = { onMoveAction(index, 1) },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Move later")
                            }
                        }
                    }
                }

                HorizontalDivider()

                Text(
                    text = "Pick Actions (Tap to Add / Remove)",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    StylusQuickMenuAction.entries.forEach { action ->
                        val selected = action in activeActions
                        FilterChip(
                            selected = selected,
                            onClick = { onToggleAction(action) },
                            label = { Text("${action.glyph} ${action.shortLabel}") },
                            modifier = Modifier.testTag("stylus_pick_${action.name.lowercase()}")
                        )
                    }
                }

                HorizontalDivider()

                Text(
                    text = "Quick Color Dots (${activeColors.size}/6)",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    curatedSwatches.forEach { argb ->
                        val selected = argb in activeColors
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(Color(argb))
                                .border(
                                    width = if (selected) 3.dp else 1.dp,
                                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                    shape = CircleShape
                                )
                                .clickable {
                                    val next = if (selected) {
                                        if (activeColors.size > 1) activeColors - argb else activeColors
                                    } else {
                                        (activeColors + argb).takeLast(6)
                                    }
                                    onSaveColors(next)
                                }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                modifier = Modifier.testTag("stylus_customizer_done")
            ) {
                Text("Done")
            }
        }
    )
}

@Composable
fun FirstStartInputDialog(
    onSelectMode: (InputDrawMode) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.first_start_title), fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { onSelectMode(InputDrawMode.FINGER_AND_PEN) }
                        .testTag("first_start_finger_card")
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(Icons.Default.Draw, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Column {
                            Text(stringResource(R.string.first_start_finger), fontWeight = FontWeight.Bold)
                            Text("Smooth strokes with finger, stylus & palm rejection", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { onSelectMode(InputDrawMode.PEN_ONLY) }
                        .testTag("first_start_pen_card")
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(Icons.Default.Edit, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Column {
                            Text(stringResource(R.string.first_start_pen_only), fontWeight = FontWeight.Bold)
                            Text("Ignore palm & fingers while stylus draws", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.clear_dialog_cancel)) }
        }
    )
}

@Composable
fun RateAppDialog(
    initialRating: Int,
    onSubmitRating: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    var stars by remember(initialRating) { mutableIntStateOf(if (initialRating > 0) initialRating else 5) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.rate_dialog_title), fontWeight = FontWeight.Bold) },
        text = {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("How is ScreenInk helping your notes & presentations?")
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    (1..5).forEach { value ->
                        Icon(
                            imageVector = Icons.Default.Star,
                            contentDescription = "$value stars",
                            tint = if (value <= stars) GoldPremium else MaterialTheme.colorScheme.outline,
                            modifier = Modifier
                                .size(38.dp)
                                .clickable { stars = value }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { onSubmitRating(stars) }) { Text("Submit") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.clear_dialog_cancel)) }
        }
    )
}

fun shareScreenInkApp(context: Context) {
    val shareIntent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(
            Intent.EXTRA_TEXT,
            "Try ScreenInk — draw over any app with floating pens, highlighter, paper templates, ruler, and study notebooks!"
        )
    }
    context.startActivity(Intent.createChooser(shareIntent, "Share ScreenInk"))
}
