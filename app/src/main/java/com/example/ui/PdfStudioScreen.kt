package com.example.ui

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Collections
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FitScreen
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.DriveFileMove
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.model.CanvasStyle
import com.example.model.DrawingTool
import com.example.model.NotebookFolderSummary
import com.example.model.PdfDocumentSummary
import com.example.model.PersonalizationSettings
import com.example.model.ShapeType
import com.example.model.StylusQuickMenuAction
import com.example.ui.canvas.PanDrawCanvas
import com.example.ui.components.ActivePopover
import com.example.ui.components.BottomStudioDock
import com.example.ui.components.ColorPalettePopoverContent
import com.example.ui.components.PenShortcutRingOverlay
import com.example.ui.components.ShapesPopoverContent
import com.example.ui.components.StrokeWidthPopoverContent
import com.example.ui.components.StudioIconButton
import com.example.ui.components.StudioPillSurface
import com.example.ui.components.StudioPopoverContainer
import com.example.ui.components.TextAnnotationDialog
import com.example.viewmodel.PdfStudioViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date
import kotlin.math.roundToInt

@Composable
fun PdfLibraryTab(
    documents: List<PdfDocumentSummary>,
    isImporting: Boolean,
    captureCount: Int = 0,
    folders: List<NotebookFolderSummary> = emptyList(),
    onImportPdf: () -> Unit,
    onOpenCaptureVault: () -> Unit = {},
    onOpenPdf: (Long) -> Unit,
    onRenamePdf: (Long, String) -> Unit = { _, _ -> },
    onMovePdfToFolder: (Long, Long?) -> Unit = { _, _ -> },
    onToggleFavoritePdf: (Long) -> Unit = {},
    onDeletePdf: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    var renamingDoc by remember { mutableStateOf<PdfDocumentSummary?>(null) }
    var movingDoc by remember { mutableStateOf<PdfDocumentSummary?>(null) }
    var pendingDeleteDoc by remember { mutableStateOf<PdfDocumentSummary?>(null) }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val columns = when {
            maxWidth >= 960.dp -> 3
            maxWidth >= 600.dp -> 2
            else -> 1
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = stringResource(R.string.tab_pdf_studio),
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Annotate multi-page PDFs or convert stored Screen/Paper captures",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.width(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedButton(
                        onClick = onOpenCaptureVault,
                        modifier = Modifier.testTag("pdf_from_captures_button")
                    ) {
                        Icon(Icons.Default.Collections, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Captures ($captureCount)")
                    }
                    Button(
                        onClick = onImportPdf,
                        enabled = !isImporting,
                        modifier = Modifier.testTag("import_pdf_button")
                    ) {
                        if (isImporting) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Default.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.pdf_import_button))
                    }
                }
            }

            if (documents.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.PictureAsPdf,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(48.dp)
                        )
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = stringResource(R.string.pdf_empty_title),
                            style = MaterialTheme.typography.titleLarge
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = stringResource(R.string.pdf_empty_desc),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.widthIn(max = 420.dp)
                        )
                        Spacer(Modifier.height(18.dp))
                        OutlinedButton(onClick = onImportPdf) {
                            Icon(Icons.Default.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(R.string.pdf_import_button))
                        }
                    }
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(columns),
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(bottom = 24.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(documents, key = { it.id }) { doc ->
                        PdfDocumentCard(
                            doc = doc,
                            onOpen = { onOpenPdf(doc.id) },
                            onToggleFavorite = { onToggleFavoritePdf(doc.id) },
                            onRename = { renamingDoc = doc },
                            onMoveToFolder = { movingDoc = doc },
                            onDelete = { pendingDeleteDoc = doc }
                        )
                    }
                }
            }
        }
    }

    renamingDoc?.let { doc ->
        var newTitle by remember(doc.id) { mutableStateOf(doc.title) }
        AlertDialog(
            onDismissRequest = { renamingDoc = null },
            title = { Text("Rename PDF") },
            text = {
                OutlinedTextField(
                    value = newTitle,
                    onValueChange = { newTitle = it },
                    label = { Text("Document title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val clean = newTitle.trim()
                        if (clean.isNotEmpty()) onRenamePdf(doc.id, clean)
                        renamingDoc = null
                    }
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { renamingDoc = null }) {
                    Text(stringResource(R.string.clear_dialog_cancel))
                }
            }
        )
    }

    movingDoc?.let { doc ->
        AlertDialog(
            onDismissRequest = { movingDoc = null },
            title = { Text("Move \"${doc.title}\"") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (doc.folderId == null) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                onMovePdfToFolder(doc.id, null)
                                movingDoc = null
                            }
                    ) {
                        Text("No Folder", modifier = Modifier.padding(12.dp))
                    }
                    folders.forEach { folder ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (doc.folderId == folder.id) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    onMovePdfToFolder(doc.id, folder.id)
                                    movingDoc = null
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Default.Folder, contentDescription = null, modifier = Modifier.size(18.dp))
                                Text(folder.name)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { movingDoc = null }) { Text(stringResource(R.string.clear_dialog_cancel)) }
            }
        )
    }

    pendingDeleteDoc?.let { doc ->
        AlertDialog(
            onDismissRequest = { pendingDeleteDoc = null },
            title = { Text("Delete \"${doc.title}\"?") },
            text = { Text("Removes this imported PDF and its annotations from ScreenInk. Your original file outside the app is untouched.") },
            confirmButton = {
                Button(
                    onClick = {
                        onDeletePdf(doc.id)
                        pendingDeleteDoc = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteDoc = null }) {
                    Text(stringResource(R.string.clear_dialog_cancel))
                }
            }
        )
    }
}

@Composable
private fun PdfDocumentCard(
    doc: PdfDocumentSummary,
    onOpen: () -> Unit,
    onToggleFavorite: () -> Unit,
    onRename: () -> Unit,
    onMoveToFolder: () -> Unit,
    onDelete: () -> Unit,
) {
    val dateStr = remember(doc.updatedAt) {
        DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(doc.updatedAt))
    }
    var menuExpanded by remember { mutableStateOf(false) }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onOpen)
            .testTag("pdf_card_${doc.id}")
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.PictureAsPdf,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(24.dp)
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = doc.title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${doc.pageCount} pages • Page ${doc.lastOpenedPage + 1} • $dateStr",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(
                onClick = onToggleFavorite,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Icon(
                    imageVector = if (doc.isFavorite) Icons.Default.Star else Icons.Default.StarBorder,
                    contentDescription = "Favorite PDF",
                    tint = if (doc.isFavorite) Color(0xFFD99126) else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Box {
                IconButton(
                    onClick = { menuExpanded = true },
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(Icons.Default.MoreVert, contentDescription = "PDF actions")
                }
                DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                    DropdownMenuItem(
                        text = { Text("Rename") },
                        leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null) },
                        onClick = {
                            menuExpanded = false
                            onRename()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Move to Folder") },
                        leadingIcon = { Icon(Icons.Default.DriveFileMove, contentDescription = null) },
                        onClick = {
                            menuExpanded = false
                            onMoveToFolder()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Delete", color = MaterialTheme.colorScheme.error) },
                        leadingIcon = { Icon(Icons.Default.DeleteOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
                        onClick = {
                            menuExpanded = false
                            onDelete()
                        }
                    )
                }
            }
        }
    }
}

@Composable
fun PdfEditorScreen(
    viewModel: PdfStudioViewModel,
    snackbarHostState: SnackbarHostState,
    onNavigateBack: () -> Unit,
    isPremium: Boolean = false,
    settings: PersonalizationSettings = PersonalizationSettings(),
    onToggleStylusMenuAction: (StylusQuickMenuAction) -> Unit = {},
    onMoveStylusMenuAction: (Int, Int) -> Unit = { _, _ -> },
    onSaveStylusMenuColors: (List<Int>) -> Unit = {},
    onResetStylusMenu: () -> Unit = {},
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val allDocs by viewModel.pdfDocuments.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current

    var activePopover by remember { mutableStateOf(ActivePopover.NONE) }
    var isToolbarMinimized by remember { mutableStateOf(false) }
    var isUiHidden by remember { mutableStateOf(false) }
    var isCanvasLocked by remember { mutableStateOf(false) }
    var isDrawingVisible by remember { mutableStateOf(true) }
    var showClearDialog by remember { mutableStateOf(false) }
    var showExportDialog by remember { mutableStateOf(false) }
    var showPageToolsDialog by remember { mutableStateOf(false) }
    var showShortcutRing by remember { mutableStateOf(false) }
    var shortcutRingAnchor by remember { mutableStateOf<Offset?>(null) }
    var dockDragOffset by remember { mutableStateOf(Offset.Zero) }

    val exportedSavedMsg = stringResource(R.string.pdf_export_saved)
    val exportErrMsg = stringResource(R.string.pdf_export_error)

    BackHandler {
        when {
            uiState.pendingTextDraft != null -> viewModel.dismissTextDraft()
            showShortcutRing -> showShortcutRing = false
            showClearDialog -> showClearDialog = false
            showExportDialog -> showExportDialog = false
            showPageToolsDialog -> showPageToolsDialog = false
            activePopover != ActivePopover.NONE -> activePopover = ActivePopover.NONE
            isUiHidden -> isUiHidden = false
            else -> {
                viewModel.persistCurrentPdf()
                onNavigateBack()
            }
        }
    }

    fun togglePopover(target: ActivePopover) {
        activePopover = if (activePopover == target) ActivePopover.NONE else target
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
            val maxPopoverHeight = (maxHeight * 0.54f).coerceIn(220.dp, 420.dp)
            val maxXPx = with(density) { (maxWidth * 0.36f).toPx() }
            val maxYPx = with(density) { (maxHeight * 0.65f).toPx() }

            PanDrawCanvas(
                layers = viewModel.defaultLayers,
                elements = uiState.currentElements,
                activeElement = uiState.activeElement,
                activeTool = uiState.activeTool,
                canvasStyle = CanvasStyle.DARK_BOARD,
                zoom = uiState.zoom,
                panOffset = uiState.panOffset,
                overlayPhoto = uiState.renderedPagePhoto,
                isDrawingVisible = isDrawingVisible,
                isCanvasLocked = isCanvasLocked,
                eraserWidth = uiState.eraserWidth,
                eraserCursorWorld = uiState.eraserCursorWorld,
                isPremium = isPremium,
                inputDrawMode = settings.inputDrawMode,
                palmRejectionEnabled = settings.palmRejectionEnabled,
                penButtonEraserEnabled = settings.penButtonEraserEnabled,
                fingerScrollEnabled = settings.fingerScrollEnabled,
                penShortcutRingEnabled = settings.penShortcutRingEnabled,
                onViewportSized = viewModel::onViewportSized,
                onPanZoom = viewModel::panAndZoom,
                onStartStroke = { pt ->
                    if (activePopover != ActivePopover.NONE) activePopover = ActivePopover.NONE
                    viewModel.startStrokeOrErase(pt)
                },
                onUpdateStrokeBatch = viewModel::updateStrokeBatch,
                onFinishStroke = viewModel::finishStrokeOrErase,
                onCancelStroke = viewModel::cancelActiveStroke,
                onStylusEraseStart = { pt ->
                    if (activePopover != ActivePopover.NONE) activePopover = ActivePopover.NONE
                    viewModel.stylusEraseStart(pt)
                },
                onStylusEraseMove = viewModel::stylusEraseMove,
                onStylusEraseFinish = viewModel::stylusEraseFinish,
                onTapText = { pt ->
                    if (activePopover != ActivePopover.NONE) activePopover = ActivePopover.NONE
                    viewModel.openTextDraftAt(pt)
                },
                onLockedAttempt = {
                    scope.launch { snackbarHostState.showSnackbar("PDF annotations locked") }
                },
                onOpenShortcutRing = { pt ->
                    shortcutRingAnchor = pt
                    showShortcutRing = true
                },
                isFullscreen = isUiHidden
            )

            if (uiState.isLoadingPage) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }

            if (activePopover != ActivePopover.NONE) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clickable(
                            interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                            indication = null
                        ) { activePopover = ActivePopover.NONE }
                )
            }

            var showFullscreenHint by remember { mutableStateOf(false) }
            LaunchedEffect(isUiHidden) {
                if (isUiHidden) {
                    showFullscreenHint = true
                    delay(2800L)
                    showFullscreenHint = false
                } else {
                    showFullscreenHint = false
                }
            }

            AnimatedVisibility(
                visible = isUiHidden,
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
                            testTag = "pdf_fullscreen_quick_menu_button"
                        )
                        StudioIconButton(
                            icon = Icons.Default.FullscreenExit,
                            contentDescription = stringResource(R.string.action_show_ui),
                            onClick = { isUiHidden = false },
                            testTag = "pdf_show_ui_button"
                        )
                    }
                }
            }

            AnimatedVisibility(
                visible = showFullscreenHint && isUiHidden,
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

            // Top Studio Bar for PDF Navigation & Export
            AnimatedVisibility(
                visible = !isUiHidden,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .displayCutoutPadding()
                    .padding(horizontal = 10.dp, vertical = 8.dp)
            ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
            StudioPillSurface(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    StudioIconButton(
                        icon = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back to PDF Studio",
                        onClick = {
                            viewModel.persistCurrentPdf()
                            onNavigateBack()
                        },
                        testTag = "pdf_back_button"
                    )
                    Text(
                        text = uiState.title,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.widthIn(max = if (isTabletLayout) 220.dp else 110.dp)
                    )
                    StudioIconButton(
                        icon = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                        contentDescription = "Previous page",
                        enabled = uiState.currentPageIndex > 0,
                        onClick = viewModel::previousPage,
                        testTag = "pdf_prev_page_button"
                    )
                    Text(
                        text = "${uiState.currentPageIndex + 1}/${uiState.pageCount.coerceAtLeast(1)}",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    StudioIconButton(
                        icon = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = "Next page",
                        enabled = uiState.currentPageIndex < uiState.pageCount - 1,
                        onClick = viewModel::nextPage,
                        testTag = "pdf_next_page_button"
                    )
                    StudioIconButton(
                        icon = Icons.AutoMirrored.Filled.Undo,
                        contentDescription = stringResource(R.string.action_undo),
                        enabled = uiState.canUndo,
                        onClick = viewModel::undo,
                        testTag = "pdf_undo_button"
                    )
                    StudioIconButton(
                        icon = Icons.AutoMirrored.Filled.Redo,
                        contentDescription = stringResource(R.string.action_redo),
                        enabled = uiState.canRedo,
                        onClick = viewModel::redo,
                        testTag = "pdf_redo_button"
                    )
                    StudioIconButton(
                        icon = Icons.Default.FitScreen,
                        contentDescription = "Fit page",
                        onClick = viewModel::fitPageToViewport,
                        testTag = "pdf_fit_page_button"
                    )
                    StudioIconButton(
                        icon = Icons.Default.DeleteSweep,
                        contentDescription = "Clear page annotations",
                        onClick = { showClearDialog = true },
                        testTag = "pdf_clear_page_button"
                    )
                    StudioIconButton(
                        icon = Icons.Default.Tune,
                        contentDescription = "PDF Page Reorder, Merge & Split",
                        onClick = { showPageToolsDialog = true },
                        testTag = "pdf_page_tools_button"
                    )
                    if (uiState.isExporting) {
                        Box(modifier = Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        }
                    } else {
                        StudioIconButton(
                            icon = Icons.Default.Share,
                            contentDescription = "Save & Share Annotated PDF",
                            onClick = { showExportDialog = true },
                            testTag = "pdf_export_button"
                        )
                    }
                }
            }
            StudioPillSurface {
                StudioIconButton(
                    icon = Icons.Default.Fullscreen,
                    contentDescription = stringResource(R.string.action_hide_ui),
                    onClick = {
                        activePopover = ActivePopover.NONE
                        isUiHidden = true
                    },
                    testTag = "pdf_fullscreen_button"
                )
            }
            }
            }

            // Auto-saved status indicator badge
            AnimatedVisibility(
                visible = uiState.lastSavedAt != null && !isUiHidden,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .statusBarsPadding()
                    .displayCutoutPadding()
                    .padding(top = 68.dp, start = 14.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = stringResource(R.string.autosave_saved_label),
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }
            }

            // Bottom Drawing Toolbar
            AnimatedVisibility(
                visible = !isUiHidden,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .displayCutoutPadding()
                    .offset {
                        IntOffset(dockDragOffset.x.roundToInt(), dockDragOffset.y.roundToInt())
                    }
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    val isBottomPopover = activePopover == ActivePopover.STROKE_SIZE ||
                        activePopover == ActivePopover.COLOR_PALETTE ||
                        activePopover == ActivePopover.SHAPES ||
                        activePopover == ActivePopover.STICKERS

                    StudioPopoverContainer(
                        visible = isBottomPopover && !isToolbarMinimized,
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
                                activePenStyle = uiState.activePenStyle,
                                activeLinePattern = uiState.activeLinePattern,
                                activeEraserMode = uiState.eraserMode,
                                onSelectPenStyle = viewModel::selectPenStyle,
                                onSelectLinePattern = viewModel::selectLinePattern,
                                onSelectEraserMode = { mode ->
                                    if (mode == com.example.model.EraserMode.CLEAR_ALL) {
                                        activePopover = ActivePopover.NONE
                                        showClearDialog = true
                                    } else {
                                        viewModel.selectEraserMode(mode)
                                    }
                                },
                                onSelectColor = viewModel::selectColor,
                                onInkOpacityChange = viewModel::updateInkOpacity,
                                onOpenColorPicker = { activePopover = ActivePopover.COLOR_PALETTE }
                            )
                            ActivePopover.COLOR_PALETTE -> ColorPalettePopoverContent(
                                selectedColor = uiState.selectedColor,
                                inkOpacity = uiState.inkOpacity,
                                recentColors = uiState.recentColors,
                                onSelectColor = viewModel::selectColor,
                                onOpacityChange = viewModel::updateInkOpacity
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
                            ActivePopover.STICKERS -> com.example.ui.components.StickersPopoverContent(
                                activeSticker = uiState.activeSticker,
                                onSelectSticker = { glyph ->
                                    viewModel.selectSticker(glyph)
                                    activePopover = ActivePopover.NONE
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
                        isToolbarMinimized = isToolbarMinimized,
                        isCanvasLocked = isCanvasLocked,
                        isDrawingVisible = isDrawingVisible,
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
                            isToolbarMinimized = !isToolbarMinimized
                        },
                        onToggleCanvasLock = { isCanvasLocked = !isCanvasLocked },
                        onToggleDrawingVisible = { isDrawingVisible = !isDrawingVisible },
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
                        showUnderlineShortcut = true,
                        onSelectUnderline = {
                            activePopover = ActivePopover.NONE
                            viewModel.selectUnderlineTool()
                        },
                        onToggleFullscreen = {
                            activePopover = ActivePopover.NONE
                            isUiHidden = true
                        }
                    )
                }
            }
        }
    }

    if (showShortcutRing) {
        PenShortcutRingOverlay(
            anchorScreen = shortcutRingAnchor,
            actions = settings.stylusQuickMenuActions,
            quickColors = settings.stylusQuickMenuColors,
            activeTool = uiState.activeTool,
            activeShape = uiState.activeShape,
            selectedColor = uiState.selectedColor,
            isUiHidden = isUiHidden,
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
                    StylusQuickMenuAction.TOGGLE_FULLSCREEN -> isUiHidden = !isUiHidden
                    StylusQuickMenuAction.RULER -> {
                        scope.launch { snackbarHostState.showSnackbar("Ruler is available in Whiteboard & Notebook") }
                    }
                    StylusQuickMenuAction.AUTO_CORRECT -> {
                        scope.launch { snackbarHostState.showSnackbar("Pen Auto-Correct is available in Whiteboard & Notebook") }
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

    uiState.pendingTextDraft?.let { draft ->
        TextAnnotationDialog(
            draft = draft,
            onConfirm = viewModel::commitTextDraft,
            onDismiss = viewModel::dismissTextDraft
        )
    }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            title = { Text("Clear PDF page ${uiState.currentPageIndex + 1}?") },
            text = { Text("This clears drawings on the current PDF page only. You can undo this action.") },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.clearCurrentPage()
                        showClearDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Clear Page")
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) {
                    Text(stringResource(R.string.clear_dialog_cancel))
                }
            }
        )
    }

    if (showExportDialog) {
        AlertDialog(
            onDismissRequest = { showExportDialog = false },
            title = { Text("Save & Share Annotated Copy") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)
                    ) {
                        Text(
                            text = "Original PDF Preserved: Exporting creates a brand-new annotated copy in Downloads/ScreenInk without overwriting your source PDF.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                    Button(
                        onClick = {
                            showExportDialog = false
                            viewModel.exportAnnotatedPdf(saveToDownloads = true) { result ->
                                scope.launch {
                                    snackbarHostState.showSnackbar(
                                        if (result?.savedToDevice == true) exportedSavedMsg else exportErrMsg
                                    )
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth().testTag("pdf_save_downloads_button")
                    ) {
                        Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Save Annotated Copy")
                    }
                    OutlinedButton(
                        onClick = {
                            showExportDialog = false
                            viewModel.exportAnnotatedPdf(saveToDownloads = true) { result ->
                                val uri = result?.shareUri
                                if (uri != null) {
                                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "application/pdf"
                                        putExtra(Intent.EXTRA_STREAM, uri)
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    }
                                    context.startActivity(Intent.createChooser(shareIntent, "Share Annotated PDF"))
                                } else {
                                    scope.launch { snackbarHostState.showSnackbar(exportErrMsg) }
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth().testTag("pdf_share_button")
                    ) {
                        Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Export & Share Copy")
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showExportDialog = false }) {
                    Text(stringResource(R.string.clear_dialog_cancel))
                }
            }
        )
    }

    if (showPageToolsDialog) {
        var splitStartInput by remember(uiState.currentPageIndex) {
            mutableStateOf((uiState.currentPageIndex + 1).toString())
        }
        var splitEndInput by remember(uiState.pageCount) {
            mutableStateOf(uiState.pageCount.coerceAtLeast(1).toString())
        }
        val otherPdfs = allDocs.filter { it.id != uiState.documentId }
        AlertDialog(
            onDismissRequest = { showPageToolsDialog = false },
            title = { Text("PDF Page Tools (${uiState.currentPageIndex + 1}/${uiState.pageCount.coerceAtLeast(1)})") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Reorder Current Page",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                viewModel.moveCurrentPage(-1) { ok ->
                                    scope.launch {
                                        snackbarHostState.showSnackbar(if (ok) "Moved page backward" else "Cannot move earlier")
                                    }
                                }
                            },
                            enabled = uiState.currentPageIndex > 0,
                            modifier = Modifier.weight(1f)
                        ) { Text("Move Earlier") }
                        OutlinedButton(
                            onClick = {
                                viewModel.moveCurrentPage(1) { ok ->
                                    scope.launch {
                                        snackbarHostState.showSnackbar(if (ok) "Moved page forward" else "Cannot move later")
                                    }
                                }
                            },
                            enabled = uiState.currentPageIndex < uiState.pageCount - 1,
                            modifier = Modifier.weight(1f)
                        ) { Text("Move Later") }
                    }

                    Text(
                        "Split Page Range",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = splitStartInput,
                            onValueChange = { splitStartInput = it.filter(Char::isDigit) },
                            label = { Text("From") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = splitEndInput,
                            onValueChange = { splitEndInput = it.filter(Char::isDigit) },
                            label = { Text("To") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Button(
                        onClick = {
                            val s = splitStartInput.toIntOrNull() ?: 1
                            val e = splitEndInput.toIntOrNull() ?: uiState.pageCount.coerceAtLeast(1)
                            showPageToolsDialog = false
                            viewModel.splitPageRange(s, e, "${uiState.title} (${s}-${e})") { newId ->
                                scope.launch {
                                    snackbarHostState.showSnackbar(if (newId != null) "Split PDF created" else "Split failed")
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Split Range into New PDF") }

                    if (otherPdfs.isNotEmpty()) {
                        Text(
                            "Merge with Another PDF",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        otherPdfs.take(3).forEach { target ->
                            OutlinedButton(
                                onClick = {
                                    showPageToolsDialog = false
                                    viewModel.mergeWithDocument(target.id, "${uiState.title} + ${target.title}") { newId ->
                                        scope.launch {
                                            snackbarHostState.showSnackbar(if (newId != null) "Merged into new PDF" else "Merge failed")
                                        }
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Merge + ${target.title}", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showPageToolsDialog = false }) { Text("Done") }
            }
        )
    }
}
