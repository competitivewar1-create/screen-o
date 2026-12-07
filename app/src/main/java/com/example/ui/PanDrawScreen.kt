package com.example.ui

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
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
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.R
import com.example.model.RecognitionUiState
import com.example.overlay.ScreenDrawOverlayService
import com.example.ui.canvas.PanDrawCanvas
import com.example.ui.components.ActivePopover
import com.example.ui.components.BottomStudioDock
import com.example.ui.components.CanvasStylePopoverContent
import com.example.ui.components.ClearCanvasConfirmDialog
import com.example.ui.components.ColorPalettePopoverContent
import com.example.ui.components.ExportPopoverContent
import com.example.ui.components.HandwritingOptionsPopoverContent
import com.example.ui.components.ModeToggleAndRecognizeStrip
import com.example.ui.components.OverlayPermissionDialog
import com.example.ui.components.PhotoOverlayPopoverContent
import com.example.ui.components.RecognitionCandidatesCard
import com.example.ui.components.ShapesPopoverContent
import com.example.ui.components.StrokeWidthPopoverContent
import com.example.ui.components.StudioIconButton
import com.example.ui.components.StudioPillSurface
import com.example.ui.components.StudioPopoverContainer
import com.example.ui.components.TopStudioBar
import com.example.util.ImageUtils
import com.example.viewmodel.PanDrawViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun PanDrawScreen(
    viewModel: PanDrawViewModel = viewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val overlayRunning by ScreenDrawOverlayService.isRunning.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var activePopover by remember { mutableStateOf(ActivePopover.NONE) }
    var showClearDialog by remember { mutableStateOf(false) }
    var showOverlayPermissionDialog by remember { mutableStateOf(false) }
    var awaitingOverlaySettingsReturn by remember { mutableStateOf(false) }
    var canvasSize by remember { mutableStateOf(IntSize(1080, 1920)) }

    val savedMsg = stringResource(R.string.export_saved_message)
    val exportErrMsg = stringResource(R.string.export_error_message)
    val photoErrMsg = stringResource(R.string.photo_load_error)
    val emptyInkMsg = stringResource(R.string.recognition_empty_prompt)
    val copiedToast = stringResource(R.string.recognition_copied_toast)
    val overlayStartedMsg = stringResource(R.string.overlay_started_message)
    val overlayStoppedMsg = stringResource(R.string.overlay_stopped_message)

    LaunchedEffect(overlayRunning) {
        viewModel.setOverlayActive(overlayRunning)
    }

    fun startOverlayServiceWithNotificationCheck(launchAfterPermission: () -> Unit) {
        if (!Settings.canDrawOverlays(context)) {
            showOverlayPermissionDialog = true
            return
        }
        ScreenDrawOverlayService.start(context)
        scope.launch { snackbarHostState.showSnackbar(overlayStartedMsg) }
        launchAfterPermission()
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ ->
        startOverlayServiceWithNotificationCheck {}
    }

    fun requestStartOverlay() {
        if (!Settings.canDrawOverlays(context)) {
            showOverlayPermissionDialog = true
            return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            startOverlayServiceWithNotificationCheck {}
        }
    }

    // Resume observer: automatically activate overlay if user just granted Display Over Other Apps in Settings
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME && awaitingOverlaySettingsReturn) {
                awaitingOverlaySettingsReturn = false
                if (Settings.canDrawOverlays(context)) {
                    requestStartOverlay()
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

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

    BackHandler(
        enabled = activePopover != ActivePopover.NONE ||
            uiState.isUiHidden ||
            uiState.recognitionUiState !is RecognitionUiState.Idle
    ) {
        when {
            uiState.recognitionUiState !is RecognitionUiState.Idle -> viewModel.dismissRecognition()
            activePopover != ActivePopover.NONE -> activePopover = ActivePopover.NONE
            uiState.isUiHidden -> viewModel.toggleUiHidden()
        }
    }

    fun togglePopover(target: ActivePopover) {
        activePopover = if (activePopover == target) ActivePopover.NONE else target
    }

    fun exportPng(fullBounds: Boolean) {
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
                    elements = uiState.elements,
                    exportFullBounds = fullBounds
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

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier.navigationBarsPadding().padding(bottom = 86.dp)
            )
        }
    ) { _ ->
        Box(modifier = Modifier.fillMaxSize()) {
            // 1. Full-bleed infinite pan & draw canvas
            PanDrawCanvas(
                elements = uiState.elements,
                activeElement = uiState.activeElement,
                activeTool = uiState.activeTool,
                canvasStyle = uiState.canvasStyle,
                zoom = uiState.zoom,
                panOffset = uiState.panOffset,
                overlayPhoto = uiState.overlayPhoto,
                eraserWidth = uiState.eraserWidth,
                eraserCursorWorld = uiState.eraserCursorWorld,
                onViewportSized = { size ->
                    canvasSize = size
                    viewModel.onViewportSized(size)
                },
                onPanZoom = viewModel::panAndZoom,
                onStartStroke = { pt ->
                    if (activePopover != ActivePopover.NONE) {
                        activePopover = ActivePopover.NONE
                    }
                    viewModel.startStrokeOrErase(pt)
                },
                onUpdateStroke = viewModel::updateStrokeOrErase,
                onFinishStroke = viewModel::finishStrokeOrErase,
                onCancelStroke = viewModel::cancelActiveStroke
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

            // 3. Top Floating Toolbar + Over App Toggle
            AnimatedVisibility(
                visible = !uiState.isUiHidden,
                enter = fadeIn() + slideInVertically(initialOffsetY = { -it }),
                exit = fadeOut() + slideOutVertically(targetOffsetY = { -it }),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
            ) {
                TopStudioBar(
                    canUndo = uiState.canUndo,
                    canRedo = uiState.canRedo,
                    hasPhoto = uiState.overlayPhoto != null,
                    zoom = uiState.zoom,
                    isExporting = uiState.isExporting,
                    isOverlayActive = uiState.isOverlayActive,
                    onUndo = viewModel::undo,
                    onRedo = viewModel::redo,
                    onImportPhoto = {
                        activePopover = ActivePopover.NONE
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    onTogglePhotoPanel = { togglePopover(ActivePopover.PHOTO_OVERLAY) },
                    onToggleCanvasStyle = { togglePopover(ActivePopover.CANVAS_STYLE) },
                    onResetView = viewModel::resetView,
                    onToggleOverlay = { enable ->
                        activePopover = ActivePopover.NONE
                        if (enable) {
                            requestStartOverlay()
                        } else {
                            ScreenDrawOverlayService.stop(context)
                            scope.launch { snackbarHostState.showSnackbar(overlayStoppedMsg) }
                        }
                    },
                    onToggleExport = { togglePopover(ActivePopover.EXPORT) },
                    onClearRequest = {
                        activePopover = ActivePopover.NONE
                        showClearDialog = true
                    },
                    onHideUi = {
                        activePopover = ActivePopover.NONE
                        viewModel.toggleUiHidden()
                    }
                )
            }

            // 4. Focus Mode Restore Pill
            AnimatedVisibility(
                visible = uiState.isUiHidden,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(12.dp)
            ) {
                StudioPillSurface {
                    StudioIconButton(
                        icon = Icons.Default.Visibility,
                        contentDescription = stringResource(R.string.action_show_ui),
                        onClick = viewModel::toggleUiHidden,
                        testTag = "show_ui_button"
                    )
                }
            }

            // 5. Top-anchored popovers
            val isTopPopover = activePopover == ActivePopover.CANVAS_STYLE ||
                activePopover == ActivePopover.PHOTO_OVERLAY ||
                activePopover == ActivePopover.EXPORT
            StudioPopoverContainer(
                visible = isTopPopover && !uiState.isUiHidden,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 112.dp)
            ) {
                when (activePopover) {
                    ActivePopover.CANVAS_STYLE -> CanvasStylePopoverContent(
                        currentStyle = uiState.canvasStyle,
                        onSelectStyle = { style ->
                            viewModel.selectCanvasStyle(style)
                        }
                    )
                    ActivePopover.PHOTO_OVERLAY -> uiState.overlayPhoto?.let { photo ->
                        PhotoOverlayPopoverContent(
                            opacity = photo.opacity,
                            onOpacityChange = viewModel::updatePhotoOpacity,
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
                    }
                    ActivePopover.EXPORT -> ExportPopoverContent(
                        onSaveViewport = { exportPng(fullBounds = false) },
                        onSaveFullArtwork = { exportPng(fullBounds = true) },
                        onShareDrawing = { shareDrawing() }
                    )
                    else -> Unit
                }
            }

            // 6. Bottom Mode Toggle + Popovers + Studio Dock + Recognition Candidates
            AnimatedVisibility(
                visible = !uiState.isUiHidden,
                enter = fadeIn() + slideInVertically(initialOffsetY = { it }),
                exit = fadeOut() + slideOutVertically(targetOffsetY = { it }),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    RecognitionCandidatesCard(
                        uiState = uiState.recognitionUiState,
                        onApplyCandidate = { candidate ->
                            viewModel.applyRecognitionCandidate(candidate, replaceInk = true)
                        },
                        onCopyCandidate = { candidate ->
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("PanDraw Text", candidate.text))
                            scope.launch { snackbarHostState.showSnackbar(copiedToast) }
                        },
                        onDismiss = viewModel::dismissRecognition
                    )

                    val isBottomPopover = activePopover == ActivePopover.STROKE_SIZE ||
                        activePopover == ActivePopover.COLOR_PALETTE ||
                        activePopover == ActivePopover.SHAPES ||
                        activePopover == ActivePopover.HANDWRITING_OPTIONS

                    StudioPopoverContainer(
                        visible = isBottomPopover,
                        modifier = Modifier.padding(bottom = 2.dp)
                    ) {
                        when (activePopover) {
                            ActivePopover.STROKE_SIZE -> StrokeWidthPopoverContent(
                                activeTool = uiState.activeTool,
                                strokeWidth = uiState.activeStrokeWidth,
                                selectedColor = uiState.selectedColor,
                                onWidthChange = viewModel::updateStrokeWidth
                            )
                            ActivePopover.COLOR_PALETTE -> ColorPalettePopoverContent(
                                selectedColor = uiState.selectedColor,
                                onSelectColor = { color ->
                                    viewModel.selectColor(color)
                                    activePopover = ActivePopover.NONE
                                }
                            )
                            ActivePopover.SHAPES -> ShapesPopoverContent(
                                activeShape = uiState.activeShape,
                                onSelectShape = { shape ->
                                    viewModel.selectShape(shape)
                                    activePopover = ActivePopover.NONE
                                }
                            )
                            ActivePopover.HANDWRITING_OPTIONS -> HandwritingOptionsPopoverContent(
                                inkStyle = uiState.handwritingInkStyle,
                                recognitionMode = uiState.handwritingMode,
                                onSelectInkStyle = viewModel::selectHandwritingInkStyle,
                                onSelectRecognitionMode = viewModel::selectHandwritingMode,
                                onRecognizeClick = {
                                    activePopover = ActivePopover.NONE
                                    viewModel.recognizeCurrentInk(emptyInkMsg)
                                }
                            )
                            else -> Unit
                        }
                    }

                    ModeToggleAndRecognizeStrip(
                        activeTool = uiState.activeTool,
                        onSelectMode = { modeTool ->
                            activePopover = ActivePopover.NONE
                            viewModel.selectTool(modeTool)
                        },
                        onRecognizeInk = {
                            activePopover = ActivePopover.NONE
                            viewModel.recognizeCurrentInk(emptyInkMsg)
                        }
                    )

                    BottomStudioDock(
                        activeTool = uiState.activeTool,
                        activeShape = uiState.activeShape,
                        selectedColor = uiState.selectedColor,
                        activeStrokeWidth = uiState.activeStrokeWidth,
                        activePopover = activePopover,
                        onSelectTool = { tool ->
                            activePopover = ActivePopover.NONE
                            viewModel.selectTool(tool)
                        },
                        onTogglePopover = ::togglePopover,
                        onZoomIn = { viewModel.zoomByStep(1.35f) },
                        onZoomOut = { viewModel.zoomByStep(1f / 1.35f) }
                    )
                }
            }
        }
    }

    if (showClearDialog) {
        ClearCanvasConfirmDialog(
            onConfirm = {
                viewModel.clearAllInk()
                showClearDialog = false
            },
            onDismiss = { showClearDialog = false }
        )
    }

    if (showOverlayPermissionDialog) {
        OverlayPermissionDialog(
            onGrantSettings = {
                showOverlayPermissionDialog = false
                awaitingOverlaySettingsReturn = true
                val intent = Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:${context.packageName}")
                )
                context.startActivity(intent)
            },
            onDismiss = { showOverlayPermissionDialog = false }
        )
    }
}
