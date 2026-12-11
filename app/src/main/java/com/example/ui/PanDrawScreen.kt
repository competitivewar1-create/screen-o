package com.example.ui

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.model.AppThemeMode
import com.example.model.CanvasWorkspaceMode
import com.example.model.DrawingElement
import com.example.model.DrawingTool
import com.example.model.EraserMode
import com.example.model.PersonalizationSettings
import com.example.model.SavedPenPreset
import com.example.model.ShapeType
import com.example.model.StylusQuickMenuAction
import com.example.ui.canvas.PanDrawCanvas
import com.example.ui.components.ActivePopover
import com.example.ui.components.BottomStudioDock
import com.example.ui.components.CanvasMinimap
import com.example.ui.components.ClearCanvasConfirmDialog
import com.example.ui.components.ColorPalettePopoverContent
import com.example.ui.components.ExportPopoverContent
import com.example.ui.components.LassoSelectionActionBar
import com.example.ui.components.LayersPopoverContent
import com.example.ui.components.PenShortcutRingOverlay
import com.example.ui.components.SaveDrawingDialog
import com.example.ui.components.ShapesPopoverContent
import com.example.ui.components.StickersPopoverContent
import com.example.ui.components.StickyNoteDialog
import com.example.ui.components.StrokeWidthPopoverContent
import com.example.ui.components.StudioGridPopoverContent
import com.example.ui.components.StudioIconButton
import com.example.ui.components.StudioPillSurface
import com.example.ui.components.StudioPopoverContainer
import com.example.ui.components.TextAnnotationDialog
import com.example.ui.components.TopStudioBar
import com.example.ui.components.ZoomPresetsPopoverContent
import com.example.util.ImageUtils
import com.example.viewmodel.PanDrawViewModel
import androidx.compose.ui.graphics.toArgb
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt
import androidx.compose.foundation.background
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.text.font.FontWeight
import com.example.platform.AiExecutionResult
import com.example.platform.UnconfiguredCloudAiProvider
import com.example.ui.components.AutoShapeSuggestionBanner
import com.example.ui.components.HandwritingAutoCorrectBanner
import kotlinx.coroutines.delay

@Composable
fun PanDrawScreen(
    viewModel: PanDrawViewModel,
    snackbarHostState: SnackbarHostState,
    onSelectThemeMode: (AppThemeMode) -> Unit,
    onToggleOverlay: (Boolean) -> Unit,
    onNavigateHome: () -> Unit,
    isPremium: Boolean = false,
    settings: PersonalizationSettings = PersonalizationSettings(),
    onSavePenPreset: (SavedPenPreset) -> Unit = {},
    onSavePalette: (String, List<Int>) -> Unit = { _, _ -> },
    onDeletePalette: (String) -> Unit = {},
    onAddCustomSticker: (String) -> Unit = {},
    onOpenPremium: () -> Unit = {},
    onToggleStylusMenuAction: (StylusQuickMenuAction) -> Unit = {},
    onMoveStylusMenuAction: (Int, Int) -> Unit = { _, _ -> },
    onSaveStylusMenuColors: (List<Int>) -> Unit = {},
    onResetStylusMenu: () -> Unit = {},
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current

    var activePopover by remember { mutableStateOf(ActivePopover.NONE) }
    var showClearDialog by remember { mutableStateOf(false) }
    var showSaveDialog by remember { mutableStateOf(false) }
    var showShortcutRing by remember { mutableStateOf(false) }
    var shortcutRingAnchor by remember { mutableStateOf<Offset?>(null) }
    var showAiDialog by remember { mutableStateOf(false) }
    var canvasSize by remember { mutableStateOf(IntSize(1080, 1920)) }
    var dockDragOffset by remember { mutableStateOf(Offset.Zero) }

    LaunchedEffect(settings.handwritingLanguageTag) {
        viewModel.setHandwritingLanguageTag(settings.handwritingLanguageTag)
    }

    LaunchedEffect(settings.featureFlags) {
        viewModel.applyFeatureFlags(settings.featureFlags)
    }

    LaunchedEffect(uiState.elements.size, uiState.autoCorrectPenEnabled) {
        if (!uiState.autoCorrectPenEnabled) return@LaunchedEffect
        val lastStroke = uiState.elements.lastOrNull() as? com.example.model.DrawingElement.InkStroke
        if (lastStroke != null && !lastStroke.isLaser && !lastStroke.isHighlighter) {
            delay(1150L)
            viewModel.recognizeAndAutoCorrectStrokes(
                context = context,
                fallbackLanguage = settings.language
            )
        }
    }

    val savedMsg = stringResource(R.string.export_saved_message)
    val historySavedMsg = stringResource(R.string.history_saved_message)
    val exportErrMsg = stringResource(R.string.export_error_message)
    val photoErrMsg = stringResource(R.string.photo_load_error)
    val lockedToastMsg = stringResource(R.string.layer_locked_toast)

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val bitmap = ImageUtils.loadBitmapFromUri(context, uri)
                if (bitmap != null) {
                    viewModel.setOverlayPhoto(bitmap)
                } else {
                    snackbarHostState.showSnackbar(photoErrMsg)
                }
            }
        }
    }

    val insertImageLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val bitmap = ImageUtils.loadBitmapFromUri(context, uri)
                if (bitmap != null) {
                    viewModel.insertImageElement(bitmap) {
                        scope.launch { snackbarHostState.showSnackbar(lockedToastMsg) }
                    }
                } else {
                    snackbarHostState.showSnackbar(photoErrMsg)
                }
            }
        }
    }

    BackHandler {
        when {
            uiState.pendingTextDraft != null -> viewModel.dismissTextDraft()
            uiState.pendingStickyDraft != null -> viewModel.dismissStickyDraft()
            showClearDialog -> showClearDialog = false
            showSaveDialog -> showSaveDialog = false
            activePopover != ActivePopover.NONE -> activePopover = ActivePopover.NONE
            uiState.isUiHidden -> viewModel.toggleUiHidden()
            else -> onNavigateHome()
        }
    }

    fun togglePopover(target: ActivePopover) {
        activePopover = if (activePopover == target) ActivePopover.NONE else target
    }

    fun exportPng(fullBounds: Boolean, transparentBackground: Boolean = false) {
        activePopover = ActivePopover.NONE
        viewModel.setExporting(true)
        scope.launch {
            val bitmap = withContext(Dispatchers.Default) {
                ImageUtils.renderCanvasToBitmap(
                    viewportWidth = canvasSize.width,
                    viewportHeight = canvasSize.height,
                    zoom = uiState.zoom,
                    panOffset = uiState.panOffset,
                    canvasStyle = uiState.canvasStyle,
                    overlayPhoto = uiState.overlayPhoto,
                    layers = uiState.layers,
                    elements = uiState.elements,
                    exportFullBounds = fullBounds,
                    transparentBackground = transparentBackground
                )
            }
            val saved = ImageUtils.saveBitmapToGallery(context, bitmap)
            bitmap.recycle()
            viewModel.setExporting(false)
            snackbarHostState.showSnackbar(if (saved) savedMsg else exportErrMsg)
        }
    }

    fun shareDrawing() {
        activePopover = ActivePopover.NONE
        viewModel.setExporting(true)
        scope.launch {
            val bitmap = withContext(Dispatchers.Default) {
                ImageUtils.renderCanvasToBitmap(
                    viewportWidth = canvasSize.width,
                    viewportHeight = canvasSize.height,
                    zoom = uiState.zoom,
                    panOffset = uiState.panOffset,
                    canvasStyle = uiState.canvasStyle,
                    overlayPhoto = uiState.overlayPhoto,
                    layers = uiState.layers,
                    elements = uiState.elements,
                    exportFullBounds = uiState.elements.isNotEmpty() || uiState.overlayPhoto != null
                )
            }
            val shareUri = ImageUtils.createShareUri(context, bitmap)
            bitmap.recycle()
            viewModel.setExporting(false)
            if (shareUri != null) {
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "image/png"
                    putExtra(Intent.EXTRA_STREAM, shareUri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                context.startActivity(Intent.createChooser(shareIntent, "Share PanDraw"))
            } else {
                snackbarHostState.showSnackbar(exportErrMsg)
            }
        }
    }

    fun exportSvg() {
        activePopover = ActivePopover.NONE
        viewModel.exportCurrentCanvasSvg(context = context, saveToDownloads = true) { result ->
            scope.launch {
                if (result.savedToDownloads || result.shareUri != null) {
                    snackbarHostState.showSnackbar("SVG exported: ${result.fileName}")
                } else {
                    snackbarHostState.showSnackbar(exportErrMsg)
                }
            }
        }
    }

    fun exportPdf() {
        activePopover = ActivePopover.NONE
        viewModel.exportCurrentCanvasPdf(context = context, saveToDownloads = true) { result ->
            scope.launch {
                if (result?.savedToDevice == true) {
                    snackbarHostState.showSnackbar("Saved PDF to Downloads/ScreenInk")
                } else {
                    snackbarHostState.showSnackbar(exportErrMsg)
                }
            }
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier.navigationBarsPadding().padding(bottom = 88.dp)
            )
        }
    ) { _ ->
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isTabletLayout = maxWidth >= 720.dp
            val maxPopoverHeight = (maxHeight * 0.56f).coerceIn(220.dp, 440.dp)
            val maxXPx = with(density) { (maxWidth * 0.36f).toPx() }
            val maxYPx = with(density) { (maxHeight * 0.65f).toPx() }

            // 1. Full-bleed infinite pan & draw canvas
            PanDrawCanvas(
                layers = uiState.layers,
                elements = uiState.elements,
                activeElement = uiState.activeElement,
                activeTool = uiState.activeTool,
                canvasStyle = uiState.canvasStyle,
                zoom = uiState.zoom,
                panOffset = uiState.panOffset,
                overlayPhoto = uiState.overlayPhoto,
                isDrawingVisible = uiState.isDrawingVisible,
                isCanvasLocked = uiState.isCanvasLocked,
                eraserWidth = uiState.eraserWidth,
                eraserCursorWorld = uiState.eraserCursorWorld,
                isPremium = isPremium,
                inputDrawMode = settings.inputDrawMode,
                palmRejectionEnabled = settings.palmRejectionEnabled,
                penButtonEraserEnabled = settings.penButtonEraserEnabled,
                fingerScrollEnabled = settings.fingerScrollEnabled,
                penShortcutRingEnabled = settings.penShortcutRingEnabled,
                lassoSelection = uiState.lassoSelection,
                lassoPolygon = uiState.lassoPolygon,
                rulerState = uiState.rulerState,
                paperSize = uiState.paperSize,
                strokeSmoothingEnabled = settings.featureFlags.strokeSmoothingEnabled,
                pressureSensitivityEnabled = settings.featureFlags.pressureSensitivityEnabled,
                onStrokePressure = viewModel::recordStrokePressure,
                isFullscreen = uiState.isUiHidden,
                onViewportSized = { size ->
                    canvasSize = size
                    viewModel.onViewportSized(size)
                },
                onPanZoom = viewModel::panAndZoom,
                onStartStroke = { pt ->
                    if (activePopover != ActivePopover.NONE) {
                        activePopover = ActivePopover.NONE
                    }
                    viewModel.startStrokeOrErase(pt) {
                        scope.launch { snackbarHostState.showSnackbar(lockedToastMsg) }
                    }
                },
                onUpdateStrokeBatch = viewModel::updateStrokeBatch,
                onFinishStroke = viewModel::finishStrokeOrErase,
                onCancelStroke = viewModel::cancelActiveStroke,
                onStylusEraseStart = { pt ->
                    if (activePopover != ActivePopover.NONE) {
                        activePopover = ActivePopover.NONE
                    }
                    viewModel.stylusEraseStart(pt) {
                        scope.launch { snackbarHostState.showSnackbar(lockedToastMsg) }
                    }
                },
                onStylusEraseMove = viewModel::stylusEraseMove,
                onStylusEraseFinish = viewModel::stylusEraseFinish,
                onTapText = { pt ->
                    if (activePopover != ActivePopover.NONE) {
                        activePopover = ActivePopover.NONE
                    }
                    viewModel.openTextDraftAt(pt) {
                        scope.launch { snackbarHostState.showSnackbar(lockedToastMsg) }
                    }
                },
                onLockedAttempt = {
                    scope.launch { snackbarHostState.showSnackbar(lockedToastMsg) }
                },
                onTwoFingerUndo = viewModel::undo,
                onThreeFingerRedo = {
                    if (isPremium) viewModel.redo() else onOpenPremium()
                },
                onStraightenActiveStroke = viewModel::straightenActiveStroke,
                onOpenShortcutRing = { pt ->
                    shortcutRingAnchor = pt
                    showShortcutRing = true
                },
                onMoveRuler = viewModel::moveRuler,
                onExpireLasers = viewModel::expireOldLaserStrokes,
                selectedObjectId = uiState.selectedObjectId,
                onTapSticky = { pt ->
                    if (activePopover != ActivePopover.NONE) activePopover = ActivePopover.NONE
                    viewModel.openStickyDraftAt(pt) {
                        scope.launch { snackbarHostState.showSnackbar(lockedToastMsg) }
                    }
                },
                onObjectTapOrStartDrag = viewModel::onObjectTapOrStartDrag,
                onObjectDragDelta = viewModel::onObjectDragDelta,
                onObjectDragEnd = viewModel::onObjectDragEnd,
            )

            // Scrim to dismiss open popovers
            if (activePopover != ActivePopover.NONE) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { activePopover = ActivePopover.NONE }
                )
            }

            // 2. Subtle first-launch gesture hint
            AnimatedVisibility(
                visible = !uiState.hasInteracted && uiState.elements.isEmpty() && !uiState.isUiHidden,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(horizontal = 24.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
                    tonalElevation = 2.dp
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.TouchApp,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.gesture_hint),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            // 3. Top Floating Toolbar
            AnimatedVisibility(
                visible = !uiState.isUiHidden,
                enter = fadeIn() + slideInVertically(initialOffsetY = { -it }),
                exit = fadeOut() + slideOutVertically(targetOffsetY = { -it }),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .displayCutoutPadding()
            ) {
                TopStudioBar(
                    canUndo = uiState.canUndo,
                    canRedo = uiState.canRedo,
                    hasPhoto = uiState.overlayPhoto != null,
                    layerCount = uiState.layers.size,
                    zoom = uiState.zoom,
                    isExporting = uiState.isExporting,
                    isSavingHistory = uiState.isSavingHistory,
                    onNavigateHome = onNavigateHome,
                    onUndo = viewModel::undo,
                    onRedo = viewModel::redo,
                    onImportPhoto = {
                        activePopover = ActivePopover.NONE
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    onToggleLayers = { togglePopover(ActivePopover.LAYERS) },
                    onToggleStudioGrid = { togglePopover(ActivePopover.STUDIO_GRID) },
                    onToggleZoomPresets = { togglePopover(ActivePopover.ZOOM_PRESETS) },
                    onSaveHistoryRequest = {
                        activePopover = ActivePopover.NONE
                        showSaveDialog = true
                    },
                    onToggleExport = { togglePopover(ActivePopover.EXPORT) },
                    onClearRequest = {
                        activePopover = ActivePopover.NONE
                        showClearDialog = true
                    },
                    onHideUi = {
                        activePopover = ActivePopover.NONE
                        viewModel.toggleUiHidden()
                    },
                    onOpenAiStudio = {
                        activePopover = ActivePopover.NONE
                        showAiDialog = true
                    }
                )
            }

            // 4. Status badges (Active Tool / Locked / Ink Hidden) below top bar on left
            val activeToolSummary = when (uiState.activeTool) {
                DrawingTool.PAN -> stringResource(R.string.tool_pan)
                DrawingTool.PEN -> "${uiState.activePenStyle.uiLabel} • ${uiState.penWidth.roundToInt()}px"
                DrawingTool.CALLIGRAPHY -> "${stringResource(R.string.tool_calligraphy)} • ${uiState.calligraphyWidth.roundToInt()}px"
                DrawingTool.HIGHLIGHTER -> "${stringResource(R.string.tool_highlighter)} • ${(uiState.highlighterOpacity * 100f).roundToInt()}%"
                DrawingTool.SHAPE -> {
                    val shapeName = when (uiState.activeShape) {
                        ShapeType.LINE -> stringResource(R.string.shape_line)
                        ShapeType.ARROW -> stringResource(R.string.shape_arrow)
                        ShapeType.DOUBLE_ARROW -> stringResource(R.string.shape_double_arrow)
                        ShapeType.CONNECTOR -> stringResource(R.string.shape_connector)
                        ShapeType.UNDERLINE -> stringResource(R.string.shape_underline)
                        ShapeType.RECTANGLE -> stringResource(R.string.shape_rect)
                        ShapeType.OVAL -> stringResource(R.string.shape_oval)
                    }
                    "$shapeName • ${uiState.shapeWidth.roundToInt()}px"
                }
                DrawingTool.TEXT -> "${stringResource(R.string.tool_text)} • ${uiState.textFontSize.roundToInt()}px"
                DrawingTool.STICKY_NOTE -> stringResource(R.string.tool_sticky_note)
                DrawingTool.ERASER -> "${stringResource(R.string.tool_eraser)} • ${uiState.eraserWidth.roundToInt()}px"
                DrawingTool.LASER -> "${stringResource(R.string.tool_laser)} • ${uiState.laserMode.name.lowercase()}"
                DrawingTool.LASSO -> stringResource(R.string.tool_lasso)
                DrawingTool.STICKER -> "${stringResource(R.string.tool_sticker)} ${uiState.activeSticker}"
            }

            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .statusBarsPadding()
                    .displayCutoutPadding()
                    .padding(top = 68.dp, start = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AnimatedVisibility(visible = !uiState.isUiHidden && activePopover == ActivePopover.NONE) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.92f),
                        modifier = Modifier.testTag("workspace_mode_badge")
                    ) {
                        Text(
                            text = uiState.workspaceMode.label,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
                AnimatedVisibility(visible = !uiState.isUiHidden && activePopover == ActivePopover.NONE) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.90f),
                        tonalElevation = 2.dp,
                        modifier = Modifier.testTag("active_tool_status_chip")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (uiState.activeTool == DrawingTool.ERASER || uiState.activeTool == DrawingTool.PAN) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            uiState.selectedColor
                                        }
                                    )
                            )
                            Text(
                                text = activeToolSummary,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
                AnimatedVisibility(visible = uiState.isCanvasLocked && !uiState.isUiHidden) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.94f),
                        modifier = Modifier
                            .clickable { viewModel.toggleCanvasLocked() }
                            .testTag("locked_status_chip")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(14.dp))
                            Text("Locked (Tap to Unlock)", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
                AnimatedVisibility(visible = !uiState.isDrawingVisible && !uiState.isUiHidden) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.94f),
                        modifier = Modifier
                            .clickable { viewModel.toggleDrawingVisible() }
                            .testTag("hidden_ink_status_chip")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Default.VisibilityOff, contentDescription = null, modifier = Modifier.size(14.dp))
                            Text("Ink Hidden", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
                AnimatedVisibility(
                    visible = uiState.lastAutoSavedAt != null && !uiState.isUiHidden && activePopover == ActivePopover.NONE
                ) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
                        tonalElevation = 1.dp,
                        modifier = Modifier.testTag("whiteboard_autosaved_chip")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = stringResource(R.string.autosave_saved_label),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // 5. Corner Minimap (below top bar on right when content exists)
            AnimatedVisibility(
                visible = uiState.showMinimap &&
                    !uiState.isUiHidden &&
                    activePopover == ActivePopover.NONE &&
                    (uiState.elements.isNotEmpty() || uiState.overlayPhoto != null),
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(top = 68.dp, end = 12.dp)
            ) {
                CanvasMinimap(
                    elements = uiState.elements,
                    overlayPhoto = uiState.overlayPhoto,
                    zoom = uiState.zoom,
                    panOffset = uiState.panOffset,
                    viewportSize = canvasSize,
                    onFitContent = viewModel::fitContentToViewport
                )
            }

            // 6. Fullscreen Mode Restore & Quick Menu Pill + Hint
            var showFullscreenHint by remember { mutableStateOf(false) }
            LaunchedEffect(uiState.isUiHidden) {
                if (uiState.isUiHidden) {
                    showFullscreenHint = true
                    delay(2800L)
                    showFullscreenHint = false
                } else {
                    showFullscreenHint = false
                }
            }

            AnimatedVisibility(
                visible = uiState.isUiHidden,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .displayCutoutPadding()
                    .padding(12.dp)
            ) {
                StudioPillSurface {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    ) {
                        StudioIconButton(
                            icon = Icons.Default.Tune,
                            contentDescription = "Open Quick Point Menu",
                            onClick = {
                                shortcutRingAnchor = null
                                showShortcutRing = true
                            },
                            tint = MaterialTheme.colorScheme.primary,
                            testTag = "fullscreen_quick_menu_button"
                        )
                        StudioIconButton(
                            icon = Icons.Default.FullscreenExit,
                            contentDescription = stringResource(R.string.action_show_ui),
                            onClick = viewModel::toggleUiHidden,
                            testTag = "show_ui_button"
                        )
                    }
                }
            }

            AnimatedVisibility(
                visible = showFullscreenHint && uiState.isUiHidden,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 24.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                    tonalElevation = 4.dp
                ) {
                    Text(
                        text = "Fullscreen • Long-press anywhere for Quick Menu",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                    )
                }
            }

            // 7. Top-anchored popovers
            val isTopPopover = activePopover == ActivePopover.STUDIO_GRID ||
                activePopover == ActivePopover.LAYERS ||
                activePopover == ActivePopover.ZOOM_PRESETS ||
                activePopover == ActivePopover.EXPORT
            StudioPopoverContainer(
                visible = isTopPopover && !uiState.isUiHidden,
                maxPopoverHeight = maxPopoverHeight,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .displayCutoutPadding()
                    .padding(top = 68.dp)
            ) {
                when (activePopover) {
                    ActivePopover.STUDIO_GRID -> StudioGridPopoverContent(
                        themeMode = uiState.themeMode,
                        currentStyle = uiState.canvasStyle,
                        snapToGrid = uiState.snapToGrid,
                        dashedStroke = uiState.dashedStroke,
                        showMinimap = uiState.showMinimap,
                        isOverlayActive = uiState.isOverlayActive,
                        onSelectThemeMode = onSelectThemeMode,
                        onSelectStyle = viewModel::selectCanvasStyle,
                        onToggleSnap = viewModel::toggleSnapToGrid,
                        onToggleDashed = viewModel::toggleDashedStroke,
                        onToggleMinimap = viewModel::toggleMinimap,
                        onToggleOverlay = { enable ->
                            activePopover = ActivePopover.NONE
                            onToggleOverlay(enable)
                        },
                        isPremium = isPremium,
                        rulerVisible = uiState.rulerState.isVisible,
                        angleSnap15 = uiState.angleSnap15,
                        onToggleRuler = viewModel::toggleRuler,
                        onToggleAngleSnap15 = viewModel::toggleAngleSnap15,
                        onOpenPremium = {
                            activePopover = ActivePopover.NONE
                            onOpenPremium()
                        },
                        paperSize = uiState.paperSize,
                        onSelectPaperSize = viewModel::selectPaperSize
                    )
                    ActivePopover.LAYERS -> LayersPopoverContent(
                        layers = uiState.layers,
                        activeLayerId = uiState.activeLayerId,
                        overlayPhoto = uiState.overlayPhoto,
                        onAddLayer = viewModel::addLayer,
                        onSelectLayer = viewModel::selectLayer,
                        onToggleLayerVisibility = viewModel::toggleLayerVisibility,
                        onToggleLayerLock = viewModel::toggleLayerLock,
                        onUpdateLayerOpacity = viewModel::updateLayerOpacity,
                        onDeleteLayer = viewModel::deleteLayer,
                        onPhotoOpacityChange = viewModel::updatePhotoOpacity,
                        onTogglePhotoVisibility = viewModel::togglePhotoVisibility,
                        onCenterPhoto = {
                            viewModel.resetView()
                            activePopover = ActivePopover.NONE
                        },
                        onReplacePhoto = {
                            activePopover = ActivePopover.NONE
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        onClearPhoto = {
                            viewModel.clearOverlayPhoto()
                            activePopover = ActivePopover.NONE
                        }
                    )
                    ActivePopover.ZOOM_PRESETS -> ZoomPresetsPopoverContent(
                        currentZoom = uiState.zoom,
                        onSelectZoom = { z ->
                            viewModel.zoomTo(z)
                            activePopover = ActivePopover.NONE
                        },
                        onResetView = {
                            viewModel.resetView()
                            activePopover = ActivePopover.NONE
                        },
                        onFitContent = {
                            viewModel.fitContentToViewport()
                            activePopover = ActivePopover.NONE
                        }
                    )
                    ActivePopover.EXPORT -> ExportPopoverContent(
                        onSaveViewport = { exportPng(fullBounds = false, transparentBackground = false) },
                        onSaveFullArtwork = { exportPng(fullBounds = true, transparentBackground = false) },
                        onSaveTransparent = { exportPng(fullBounds = true, transparentBackground = true) },
                        onSaveToHistory = {
                            activePopover = ActivePopover.NONE
                            showSaveDialog = true
                        },
                        onShareDrawing = { shareDrawing() },
                        onExportSvg = { exportSvg() },
                        onExportPdf = { exportPdf() },
                        onSaveVersionSnapshot = {
                            activePopover = ActivePopover.NONE
                            viewModel.saveVersionSnapshot(context, "Manual Recovery Snapshot") {
                                scope.launch { snackbarHostState.showSnackbar("Recovery snapshot saved") }
                            }
                        }
                    )
                    else -> Unit
                }
            }

            // 8. Draggable + Minimizable Bottom Dock + Bottom-anchored Popovers
            AnimatedVisibility(
                visible = !uiState.isUiHidden,
                enter = fadeIn() + slideInVertically(initialOffsetY = { it }),
                exit = fadeOut() + slideOutVertically(targetOffsetY = { it }),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .displayCutoutPadding()
                    .offset {
                        IntOffset(
                            dockDragOffset.x.roundToInt(),
                            dockDragOffset.y.roundToInt()
                        )
                    }
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    uiState.recognizedShapeSuggestion?.let { candidate ->
                        AutoShapeSuggestionBanner(
                            candidate = candidate,
                            onApply = viewModel::applyRecognizedShapeSuggestion,
                            onDismiss = viewModel::dismissRecognizedShapeSuggestion,
                            modifier = Modifier.padding(bottom = 8.dp)
                        )
                    }

                    uiState.pendingHandwriting?.let { pending ->
                        HandwritingAutoCorrectBanner(
                            pending = pending,
                            onAccept = { edited -> viewModel.acceptPendingHandwriting(edited) },
                            onDismiss = viewModel::dismissPendingHandwriting,
                            modifier = Modifier.padding(bottom = 8.dp)
                        )
                    }

                    val selectedObject = remember(uiState.selectedObjectId, uiState.elements) {
                        uiState.selectedObjectId?.let { id -> uiState.elements.firstOrNull { it.id == id } }
                    }
                    if (selectedObject != null) {
                        StudioPillSurface(modifier = Modifier.padding(bottom = 6.dp).testTag("selected_object_bar")) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = if (selectedObject is DrawingElement.StickyNoteElement) "Sticky Note • Drag/Resize" else "Image • Drag/Resize",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 4.dp)
                                )
                                if (selectedObject is DrawingElement.StickyNoteElement) {
                                    TextButton(
                                        onClick = { viewModel.openStickyDraftAt(selectedObject.position + Offset(10f, 10f)) },
                                        modifier = Modifier.testTag("edit_selected_sticky_button")
                                    ) {
                                        Text("Edit")
                                    }
                                }
                                TextButton(
                                    onClick = viewModel::deleteSelectedObject,
                                    modifier = Modifier.testTag("delete_selected_object_button")
                                ) {
                                    Text("Delete", color = MaterialTheme.colorScheme.error)
                                }
                                TextButton(onClick = viewModel::clearSelectedObject) {
                                    Text("Done")
                                }
                            }
                        }
                    }

                    uiState.lassoSelection?.let { sel ->
                        LassoSelectionActionBar(
                            count = sel.selectedIds.size,
                            onDuplicate = viewModel::duplicateLassoSelection,
                            onDelete = viewModel::deleteLassoSelection,
                            onDone = viewModel::clearLassoSelection,
                            onAutoCorrectText = {
                                viewModel.recognizeAndAutoCorrectStrokes(
                                    context = context,
                                    fallbackLanguage = settings.language,
                                    onNoneFound = {
                                        scope.launch { snackbarHostState.showSnackbar("Draw or select handwritten words first") }
                                    }
                                )
                            },
                            modifier = Modifier.padding(bottom = 6.dp)
                        )
                    }

                    val isBottomPopover = activePopover == ActivePopover.STROKE_SIZE ||
                        activePopover == ActivePopover.COLOR_PALETTE ||
                        activePopover == ActivePopover.SHAPES ||
                        activePopover == ActivePopover.STICKERS

                    StudioPopoverContainer(
                        visible = isBottomPopover && !uiState.isToolbarMinimized,
                        maxPopoverHeight = maxPopoverHeight,
                        modifier = Modifier.padding(bottom = 4.dp)
                    ) {
                        when (activePopover) {
                            ActivePopover.STROKE_SIZE -> StrokeWidthPopoverContent(
                                activeTool = uiState.activeTool,
                                strokeWidth = uiState.activeStrokeWidth,
                                selectedColor = uiState.selectedColor,
                                inkOpacity = uiState.inkOpacity,
                                highlighterOpacity = uiState.highlighterOpacity,
                                dashedStroke = uiState.dashedStroke,
                                onWidthChange = viewModel::updateStrokeWidth,
                                onHighlighterOpacityChange = viewModel::updateHighlighterOpacity,
                                onToggleDashed = viewModel::toggleDashedStroke,
                                isPremium = isPremium,
                                activePenStyle = uiState.activePenStyle,
                                activeLinePattern = uiState.activeLinePattern,
                                activeLaserMode = uiState.laserMode,
                                activeEraserMode = uiState.eraserMode,
                                myPens = settings.myPens,
                                onSelectPenStyle = viewModel::selectPenStyle,
                                onSelectLinePattern = viewModel::selectLinePattern,
                                onSelectLaserMode = viewModel::selectLaserMode,
                                onSelectEraserMode = { mode ->
                                    if (mode == EraserMode.CLEAR_ALL) {
                                        activePopover = ActivePopover.NONE
                                        showClearDialog = true
                                    } else {
                                        viewModel.selectEraserMode(mode)
                                    }
                                },
                                onApplyPenPreset = { preset ->
                                    viewModel.applyPenPreset(preset)
                                    activePopover = ActivePopover.NONE
                                },
                                onSaveCurrentPen = {
                                    onSavePenPreset(
                                        SavedPenPreset(
                                            id = "pen_${System.currentTimeMillis()}",
                                            name = "${uiState.activePenStyle.name.take(4)} ${uiState.penWidth.roundToInt()}px",
                                            colorArgb = uiState.selectedColor.toArgb(),
                                            penStyle = uiState.activePenStyle,
                                            linePattern = uiState.activeLinePattern,
                                            strokeWidth = uiState.penWidth
                                        )
                                    )
                                    scope.launch { snackbarHostState.showSnackbar("Saved pen to My Pens") }
                                },
                                onOpenPremium = {
                                    activePopover = ActivePopover.NONE
                                    onOpenPremium()
                                },
                                autoCorrectPenEnabled = uiState.autoCorrectPenEnabled,
                                handwritingLanguageTag = uiState.handwritingLanguageTag,
                                onToggleAutoCorrectPen = viewModel::toggleAutoCorrectPen,
                                onSelectHandwritingLanguage = viewModel::setHandwritingLanguageTag,
                                onConvertRecentInk = {
                                    activePopover = ActivePopover.NONE
                                    viewModel.recognizeAndAutoCorrectStrokes(
                                        context = context,
                                        fallbackLanguage = settings.language,
                                        onNoneFound = {
                                            scope.launch { snackbarHostState.showSnackbar("Write some strokes with Pen first") }
                                        }
                                    )
                                },
                                gradientInkEnabled = uiState.gradientInkEnabled,
                                gradientSecondaryColor = uiState.gradientSecondaryColor,
                                onToggleGradientInk = viewModel::toggleGradientInk,
                                onSelectGradientSecondaryColor = viewModel::setGradientSecondaryColor,
                                onSelectColor = viewModel::selectColor,
                                onInkOpacityChange = viewModel::updateInkOpacity,
                                onOpenColorPicker = { activePopover = ActivePopover.COLOR_PALETTE }
                            )
                            ActivePopover.COLOR_PALETTE -> ColorPalettePopoverContent(
                                selectedColor = uiState.selectedColor,
                                inkOpacity = uiState.inkOpacity,
                                recentColors = uiState.recentColors,
                                onSelectColor = viewModel::selectColor,
                                onOpacityChange = viewModel::updateInkOpacity,
                                isPremium = isPremium,
                                savedPalettes = settings.savedPalettes,
                                onSavePalette = onSavePalette,
                                onDeletePalette = onDeletePalette,
                                onOpenPremium = {
                                    activePopover = ActivePopover.NONE
                                    onOpenPremium()
                                }
                            )
                            ActivePopover.SHAPES -> ShapesPopoverContent(
                                activeShape = uiState.activeShape,
                                shapeFilled = uiState.shapeFilled,
                                shapeAspectLocked = uiState.shapeAspectLocked,
                                onSelectShape = { shape ->
                                    viewModel.selectShape(shape)
                                    activePopover = ActivePopover.NONE
                                },
                                onToggleFilled = viewModel::toggleShapeFilled,
                                onToggleAspectLocked = viewModel::toggleShapeAspectLocked
                            )
                            ActivePopover.STICKERS -> StickersPopoverContent(
                                activeSticker = uiState.activeSticker,
                                stickers = settings.customStickers,
                                isPremium = isPremium,
                                onSelectSticker = { glyph ->
                                    viewModel.selectSticker(glyph)
                                    activePopover = ActivePopover.NONE
                                },
                                onAddCustomSticker = onAddCustomSticker,
                                onOpenPremium = {
                                    activePopover = ActivePopover.NONE
                                    onOpenPremium()
                                }
                            )
                            else -> Unit
                        }
                    }

                    BottomStudioDock(
                        activeTool = uiState.activeTool,
                        activeShape = uiState.activeShape,
                        selectedColor = uiState.selectedColor,
                        inkOpacity = uiState.inkOpacity,
                        highlighterOpacity = uiState.highlighterOpacity,
                        activeStrokeWidth = uiState.activeStrokeWidth,
                        isToolbarMinimized = uiState.isToolbarMinimized,
                        isCanvasLocked = uiState.isCanvasLocked,
                        isDrawingVisible = uiState.isDrawingVisible,
                        isTabletLayout = isTabletLayout,
                        activePopover = activePopover,
                        onSelectTool = { tool ->
                            activePopover = ActivePopover.NONE
                            viewModel.selectTool(tool)
                        },
                        onSelectShape = { shape ->
                            activePopover = ActivePopover.NONE
                            viewModel.selectShape(shape)
                        },
                        onTogglePopover = ::togglePopover,
                        onToggleMinimize = {
                            activePopover = ActivePopover.NONE
                            viewModel.toggleToolbarMinimized()
                        },
                        onToggleCanvasLock = viewModel::toggleCanvasLocked,
                        onToggleDrawingVisible = viewModel::toggleDrawingVisible,
                        onZoomIn = { viewModel.zoomByStep(1.35f) },
                        onZoomOut = { viewModel.zoomByStep(1f / 1.35f) },
                        onDockDrag = { delta ->
                            dockDragOffset = Offset(
                                x = (dockDragOffset.x + delta.x).coerceIn(-maxXPx, maxXPx),
                                y = (dockDragOffset.y + delta.y).coerceIn(-maxYPx, 24f)
                            )
                        },
                        barOpacity = settings.toolbarOpacity,
                        showPenBoxQuickStrip = settings.penBoxLayoutEnabled,
                        onQuickSelectColor = viewModel::selectColor,
                        onQuickSelectStrokeWidth = viewModel::updateStrokeWidth,
                        onToggleFullscreen = {
                            activePopover = ActivePopover.NONE
                            viewModel.toggleUiHidden()
                        },
                        showStickyTool = uiState.workspaceMode == CanvasWorkspaceMode.INFINITE_WHITEBOARD ||
                            uiState.workspaceMode == CanvasWorkspaceMode.DRAWING_STUDIO,
                        onInsertImage = {
                            activePopover = ActivePopover.NONE
                            insertImageLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                    )
                }
            }
        }
    }

    uiState.pendingStickyDraft?.let { draft ->
        StickyNoteDialog(
            draft = draft,
            onConfirm = { text, colorArgb ->
                viewModel.commitStickyDraft(text, colorArgb)
            },
            onDismiss = viewModel::dismissStickyDraft
        )
    }

    uiState.pendingTextDraft?.let { draft ->
        TextAnnotationDialog(
            draft = draft,
            onConfirm = { text, fontSize, hasBackdrop ->
                viewModel.commitTextDraft(text, fontSize, hasBackdrop)
            },
            onDismiss = viewModel::dismissTextDraft
        )
    }

    if (showSaveDialog) {
        SaveDrawingDialog(
            initialTitle = uiState.currentDrawingTitle,
            onConfirm = { title ->
                showSaveDialog = false
                viewModel.saveCurrentDrawing(
                    title = title,
                    viewportWidth = canvasSize.width,
                    viewportHeight = canvasSize.height
                ) { ok ->
                    scope.launch {
                        snackbarHostState.showSnackbar(if (ok) historySavedMsg else exportErrMsg)
                    }
                }
            },
            onDismiss = { showSaveDialog = false }
        )
    }

    if (showShortcutRing) {
        PenShortcutRingOverlay(
            anchorScreen = shortcutRingAnchor,
            actions = settings.stylusQuickMenuActions,
            quickColors = settings.stylusQuickMenuColors,
            activeTool = uiState.activeTool,
            activeShape = uiState.activeShape,
            selectedColor = uiState.selectedColor,
            isUiHidden = uiState.isUiHidden,
            onExecuteAction = { action ->
                when (action) {
                    StylusQuickMenuAction.PEN -> viewModel.selectTool(DrawingTool.PEN)
                    StylusQuickMenuAction.HIGHLIGHTER -> viewModel.selectTool(DrawingTool.HIGHLIGHTER)
                    StylusQuickMenuAction.ERASER -> viewModel.selectTool(DrawingTool.ERASER)
                    StylusQuickMenuAction.LASSO -> viewModel.selectTool(DrawingTool.LASSO)
                    StylusQuickMenuAction.LASER -> viewModel.selectTool(DrawingTool.LASER)
                    StylusQuickMenuAction.LINE -> viewModel.selectShape(ShapeType.LINE)
                    StylusQuickMenuAction.ARROW -> viewModel.selectShape(ShapeType.ARROW)
                    StylusQuickMenuAction.RECTANGLE -> viewModel.selectShape(ShapeType.RECTANGLE)
                    StylusQuickMenuAction.CIRCLE -> viewModel.selectShape(ShapeType.OVAL)
                    StylusQuickMenuAction.TEXT -> viewModel.selectTool(DrawingTool.TEXT)
                    StylusQuickMenuAction.STICKER -> viewModel.selectTool(DrawingTool.STICKER)
                    StylusQuickMenuAction.PAN -> viewModel.selectTool(DrawingTool.PAN)
                    StylusQuickMenuAction.UNDO -> viewModel.undo()
                    StylusQuickMenuAction.REDO -> viewModel.redo()
                    StylusQuickMenuAction.TOGGLE_FULLSCREEN -> viewModel.toggleUiHidden()
                    StylusQuickMenuAction.RULER -> {
                        if (!isPremium) onOpenPremium() else viewModel.toggleRuler()
                    }
                    StylusQuickMenuAction.AUTO_CORRECT -> {
                        viewModel.toggleAutoCorrectPen()
                        viewModel.recognizeAndAutoCorrectStrokes(
                            context = context,
                            fallbackLanguage = settings.language
                        )
                    }
                    StylusQuickMenuAction.CLEAR -> showClearDialog = true
                }
            },
            onSelectTool = viewModel::selectTool,
            onUndo = viewModel::undo,
            onSelectColor = viewModel::selectColor,
            onToggleActionSlot = onToggleStylusMenuAction,
            onMoveActionSlot = onMoveStylusMenuAction,
            onSaveQuickColors = onSaveStylusMenuColors,
            onResetMenu = onResetStylusMenu,
            onDismiss = { showShortcutRing = false }
        )
    }

    if (showClearDialog) {
        ClearCanvasConfirmDialog(
            activeLayerName = uiState.activeLayer?.name ?: "Layer",
            onClearLayer = {
                viewModel.clearActiveLayer()
                showClearDialog = false
            },
            onClearAll = {
                viewModel.clearAllInk()
                showClearDialog = false
            },
            onDismiss = { showClearDialog = false }
        )
    }

    if (showAiDialog) {
        OfflineStudyAiDialog(
            onSummarize = viewModel::summarizeBoardOffline,
            onBuildMindMap = viewModel::buildMindMapOffline,
            onSolveMath = viewModel::evaluateMathOffline,
            onInsertNote = { content ->
                viewModel.insertAiTextNoteOnCanvas(content)
                showAiDialog = false
                scope.launch { snackbarHostState.showSnackbar("Added AI note to canvas") }
            },
            onDismiss = { showAiDialog = false }
        )
    }
}

@Composable
private fun OfflineStudyAiDialog(
    onSummarize: () -> AiExecutionResult,
    onBuildMindMap: () -> AiExecutionResult,
    onSolveMath: (String) -> AiExecutionResult,
    onInsertNote: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var mathInput by remember { mutableStateOf("(24 + 16) * 3 - sqrt(144)") }
    var aiResult by remember { mutableStateOf<AiExecutionResult?>(null) }
    val cloudNote = remember {
        (UnconfiguredCloudAiProvider().summarize("", emptyList()) as AiExecutionResult.NotConfigured).reason
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("ScreenInk Study Lab (On-Device)", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = cloudNote,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { aiResult = onSummarize() },
                        modifier = Modifier.weight(1f).testTag("ai_summarize_board_button")
                    ) {
                        Text("Summarize")
                    }
                    OutlinedButton(
                        onClick = { aiResult = onBuildMindMap() },
                        modifier = Modifier.weight(1f).testTag("ai_mindmap_board_button")
                    ) {
                        Text("Mind Map")
                    }
                }
                OutlinedTextField(
                    value = mathInput,
                    onValueChange = { mathInput = it },
                    label = { Text("Math / Percentage Expression") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("ai_math_input")
                )
                Button(
                    onClick = { aiResult = onSolveMath(mathInput) },
                    modifier = Modifier.fillMaxWidth().testTag("ai_solve_math_button")
                ) {
                    Text("Solve Offline")
                }

                aiResult?.let { res ->
                    HorizontalDivider()
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            when (res) {
                                is AiExecutionResult.Success -> {
                                    Text(res.providerName, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                    Text(res.output, style = MaterialTheme.typography.bodyMedium)
                                    if (res.detail.isNotBlank()) {
                                        Text(
                                            res.detail,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    TextButton(
                                        onClick = { onInsertNote(res.output) },
                                        modifier = Modifier.align(Alignment.End).testTag("ai_insert_note_button")
                                    ) {
                                        Text("Insert onto Canvas")
                                    }
                                }
                                is AiExecutionResult.NotConfigured -> {
                                    Text(res.providerName, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                    Text(res.reason, style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}
