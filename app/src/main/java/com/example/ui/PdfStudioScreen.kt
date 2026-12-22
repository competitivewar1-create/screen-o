package com.example.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Bookmarks
import androidx.compose.material.icons.filled.Brightness4
import androidx.compose.material.icons.filled.BorderColor
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Collections
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.CropSquare
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.DriveFileMove
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FitScreen
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FormatUnderlined
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.NoteAdd
import androidx.compose.material.icons.filled.PanTool
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.VerticalSplit
import androidx.compose.material.icons.filled.ViewDay
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.asComposeColorFilter
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.model.CanvasStyle
import com.example.model.DrawingElement
import com.example.model.DrawingTool
import com.example.model.NotebookFolderSummary
import com.example.model.PdfDocumentSummary
import com.example.model.PdfReadingMode
import com.example.model.PdfReadingTheme
import com.example.model.PenStyle
import com.example.model.PersonalizationSettings
import com.example.model.ShapeType
import com.example.model.StylusQuickMenuAction
import com.example.ui.canvas.PanDrawCanvas
import com.example.ui.components.ActivePopover
import com.example.ui.components.ColorPalettePopoverContent
import com.example.ui.components.EraserBlockButton
import com.example.ui.components.HighlighterNibButton
import com.example.ui.components.NibInstrumentButton
import com.example.ui.components.PenShortcutRingOverlay
import com.example.ui.components.ShapesPopoverContent
import com.example.ui.components.StrokeWidthPopoverContent
import com.example.ui.components.StudioIconButton
import com.example.ui.components.StudioPillSurface
import com.example.ui.components.StudioPopoverContainer
import com.example.ui.components.TextAnnotationDialog
import com.example.util.ImageUtils
import com.example.util.PdfUtils
import com.example.viewmodel.PdfStudioViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date
import kotlin.math.roundToInt

private val AdobeCrimson = Color(0xFFD93829)

private fun buildReadingThemeMatrix(theme: PdfReadingTheme): ColorMatrix? = when (theme) {
    PdfReadingTheme.DAY -> null
    PdfReadingTheme.SEPIA -> ColorMatrix(
        floatArrayOf(
            0.96f, 0f, 0f, 0f, 0f,
            0f, 0.90f, 0f, 0f, 0f,
            0f, 0f, 0.78f, 0f, 0f,
            0f, 0f, 0f, 1f, 0f,
        )
    )
    PdfReadingTheme.NIGHT -> ColorMatrix(
        floatArrayOf(
            -0.92f, 0f, 0f, 0f, 240f,
            0f, -0.92f, 0f, 0f, 240f,
            0f, 0f, -0.90f, 0f, 244f,
            0f, 0f, 0f, 1f, 0f,
        )
    )
}

private fun readingDeskColor(theme: PdfReadingTheme): Color = when (theme) {
    PdfReadingTheme.DAY -> Color(0xFFEAE8F1)
    PdfReadingTheme.SEPIA -> Color(0xFFE0D7C3)
    PdfReadingTheme.NIGHT -> Color(0xFF0E0E13)
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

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
                        text = "Continuous reader, Day/Sepia/Night modes, bookmarks & ink markup",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.width(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedButton(
                        onClick = onOpenCaptureVault,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.testTag("pdf_from_captures_button")
                    ) {
                        Icon(Icons.Default.Collections, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Captures ($captureCount)")
                    }
                    Button(
                        onClick = onImportPdf,
                        enabled = !isImporting,
                        shape = RoundedCornerShape(14.dp),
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
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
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
                        Box(
                            modifier = Modifier
                                .size(68.dp)
                                .clip(RoundedCornerShape(20.dp))
                                .background(AdobeCrimson.copy(alpha = 0.12f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.PictureAsPdf,
                                contentDescription = null,
                                tint = AdobeCrimson,
                                modifier = Modifier.size(34.dp)
                            )
                        }
                        Spacer(Modifier.height(14.dp))
                        Text(
                            text = stringResource(R.string.pdf_empty_title),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = stringResource(R.string.pdf_empty_desc),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.widthIn(max = 420.dp)
                        )
                        Spacer(Modifier.height(18.dp))
                        Button(onClick = onImportPdf, shape = RoundedCornerShape(14.dp)) {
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
            text = { Text("Removes this imported PDF and its annotations from Atelier. Your original file outside the app is untouched.") },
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
    val progressFraction = ((doc.lastOpenedPage + 1).toFloat() / doc.pageCount.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onOpen)
            .testTag("pdf_card_${doc.id}")
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(AdobeCrimson.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.PictureAsPdf,
                        contentDescription = null,
                        tint = AdobeCrimson,
                        modifier = Modifier.size(24.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        text = doc.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Page ${doc.lastOpenedPage + 1} of ${doc.pageCount} • $dateStr",
                        style = MaterialTheme.typography.bodySmall,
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
            LinearProgressIndicator(
                progress = { progressFraction },
                color = AdobeCrimson,
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(CircleShape)
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PdfEditorScreen(
    viewModel: PdfStudioViewModel,
    snackbarHostState: SnackbarHostState,
    onNavigateBack: () -> Unit,
    settings: PersonalizationSettings = PersonalizationSettings(),
    isSplitViewActive: Boolean = false,
    onToggleSplitView: (() -> Unit)? = null,
    onToggleStylusMenuAction: (StylusQuickMenuAction) -> Unit = {},
    onMoveStylusMenuAction: (Int, Int) -> Unit = { _, _ -> },
    onSaveStylusMenuColors: (List<Int>) -> Unit = {},
    onResetStylusMenu: () -> Unit = {},
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val allDocs by viewModel.pdfDocuments.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    var activePopover by remember { mutableStateOf(ActivePopover.NONE) }
    var isUiHidden by remember { mutableStateOf(false) }
    var isCanvasLocked by remember { mutableStateOf(false) }
    var showOverflowMenu by remember { mutableStateOf(false) }
    var showClearDialog by remember { mutableStateOf(false) }
    var showExportDialog by remember { mutableStateOf(false) }
    var showPageToolsDialog by remember { mutableStateOf(false) }
    var showInsertNotePageDialog by remember { mutableStateOf(false) }
    var showJumpDialog by remember { mutableStateOf(false) }
    var showThumbnailsSheet by remember { mutableStateOf(false) }
    var showBookmarksSheet by remember { mutableStateOf(false) }
    var showShortcutRing by remember { mutableStateOf(false) }
    var shortcutRingAnchor by remember { mutableStateOf<Offset?>(null) }
    var containerRootOrigin by remember { mutableStateOf(Offset.Zero) }
    var pendingAutoFullscreen by remember { mutableStateOf(false) }
    var lastAnnotationCompletedToken by remember { mutableIntStateOf(0) }

    val listState = rememberLazyListState(initialFirstVisibleItemIndex = uiState.currentPageIndex.coerceAtLeast(0))
    var continuousZoom by remember { mutableFloatStateOf(1f) }
    var continuousPanX by remember { mutableFloatStateOf(0f) }

    val exportedSavedMsg = stringResource(R.string.pdf_export_saved)
    val exportErrMsg = stringResource(R.string.pdf_export_error)

    val deskColor = readingDeskColor(uiState.readingTheme)
    val androidThemeFilter = remember(uiState.readingTheme) {
        buildReadingThemeMatrix(uiState.readingTheme)?.let { ColorMatrixColorFilter(it) }
    }
    val composeThemeFilter = remember(androidThemeFilter) {
        androidThemeFilter?.asComposeColorFilter()
    }

    val hasBlockingOverlay = activePopover != ActivePopover.NONE ||
        showShortcutRing ||
        showOverflowMenu ||
        showClearDialog ||
        showExportDialog ||
        showPageToolsDialog ||
        showInsertNotePageDialog ||
        showJumpDialog ||
        showThumbnailsSheet ||
        showBookmarksSheet ||
        uiState.pendingTextDraft != null
    val latestHasBlockingOverlay by rememberUpdatedState(hasBlockingOverlay)
    val latestIsAnnotateMode by rememberUpdatedState(uiState.isAnnotateMode)

    // Sync Android system bars with Focus/Fullscreen mode and restore on screen exit
    LaunchedEffect(isUiHidden, activity) {
        val window = activity?.window ?: return@LaunchedEffect
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        if (isUiHidden) {
            controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.systemBars())
        } else {
            controller.show(WindowInsetsCompat.Type.systemBars())
        }
    }
    DisposableEffect(activity) {
        onDispose {
            val window = activity?.window ?: return@onDispose
            WindowCompat.getInsetsController(window, window.decorView)
                .show(WindowInsetsCompat.Type.systemBars())
        }
    }

    // Automatically enter fullscreen shortly after finishing an annotation stroke/erase/comment
    LaunchedEffect(pendingAutoFullscreen, lastAnnotationCompletedToken) {
        if (!pendingAutoFullscreen) return@LaunchedEffect
        delay(1600L)
        if (pendingAutoFullscreen && latestIsAnnotateMode && !latestHasBlockingOverlay) {
            isUiHidden = true
        }
        pendingAutoFullscreen = false
    }

    // Keep continuous scroll aligned to the page when returning from Annotate mode
    var wasAnnotating by remember { mutableStateOf(uiState.isAnnotateMode) }
    LaunchedEffect(uiState.isAnnotateMode, uiState.readingMode) {
        if (wasAnnotating && !uiState.isAnnotateMode && uiState.readingMode == PdfReadingMode.CONTINUOUS) {
            val target = uiState.currentPageIndex.coerceIn(0, (uiState.pageCount - 1).coerceAtLeast(0))
            listState.scrollToItem(target)
        }
        wasAnnotating = uiState.isAnnotateMode
    }

    // Track visible page while scrolling in Continuous Read Mode
    val firstVisiblePage by remember {
        derivedStateOf { listState.firstVisibleItemIndex }
    }
    LaunchedEffect(firstVisiblePage, uiState.readingMode, uiState.isAnnotateMode) {
        if (!uiState.isAnnotateMode && uiState.readingMode == PdfReadingMode.CONTINUOUS) {
            viewModel.updateVisibleContinuousPage(firstVisiblePage)
        }
    }

    BackHandler {
        when {
            uiState.pendingTextDraft != null -> viewModel.dismissTextDraft()
            showShortcutRing -> showShortcutRing = false
            showThumbnailsSheet -> showThumbnailsSheet = false
            showBookmarksSheet -> showBookmarksSheet = false
            showJumpDialog -> showJumpDialog = false
            showClearDialog -> showClearDialog = false
            showExportDialog -> showExportDialog = false
            showInsertNotePageDialog -> showInsertNotePageDialog = false
            showPageToolsDialog -> showPageToolsDialog = false
            activePopover != ActivePopover.NONE -> activePopover = ActivePopover.NONE
            isUiHidden -> isUiHidden = false
            uiState.isAnnotateMode -> viewModel.toggleAnnotateMode(false)
            else -> {
                viewModel.persistCurrentPdf()
                onNavigateBack()
            }
        }
    }

    fun togglePopover(target: ActivePopover) {
        pendingAutoFullscreen = false
        activePopover = if (activePopover == target) ActivePopover.NONE else target
    }

    fun scheduleAutoFullscreenAfterAnnotation() {
        if (uiState.isAnnotateMode && !isUiHidden && uiState.activeTool != DrawingTool.PAN) {
            pendingAutoFullscreen = true
            lastAnnotationCompletedToken++
        }
    }

    fun jumpAndScrollToPage(pageIdx: Int) {
        val clamped = pageIdx.coerceIn(0, (uiState.pageCount - 1).coerceAtLeast(0))
        viewModel.jumpToPage(clamped)
        if (!uiState.isAnnotateMode && uiState.readingMode == PdfReadingMode.CONTINUOUS) {
            scope.launch { listState.animateScrollToItem(clamped) }
        }
    }

    Scaffold(
        containerColor = deskColor,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .navigationBarsPadding()
                    .padding(bottom = 92.dp)
            )
        }
    ) { _ ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(deskColor)
                .onGloballyPositioned { containerRootOrigin = it.positionInRoot() }
        ) {
            val isTabletLayout = maxWidth >= 720.dp
            val maxPopoverHeight = (maxHeight * 0.52f).coerceIn(220.dp, 400.dp)

            if (!uiState.isAnnotateMode && uiState.readingMode == PdfReadingMode.CONTINUOUS) {
                // Adobe Reader Continuous Vertical Scroll Mode
                val transformState = rememberTransformableState { zoomChange, panChange, _ ->
                    val nextZoom = (continuousZoom * zoomChange).coerceIn(1f, 3.0f)
                    continuousZoom = nextZoom
                    continuousPanX = if (nextZoom <= 1.02f) 0f else (continuousPanX + panChange.x).coerceIn(-600f, 600f)
                }

                LazyColumn(
                    state = listState,
                    contentPadding = PaddingValues(
                        top = if (isUiHidden) 24.dp else 88.dp,
                        bottom = if (isUiHidden) 32.dp else 132.dp,
                        start = if (isTabletLayout) 36.dp else 12.dp,
                        end = if (isTabletLayout) 36.dp else 12.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .fillMaxSize()
                        .transformable(state = transformState, lockRotationOnZoomPan = true)
                        .graphicsLayer {
                            scaleX = continuousZoom
                            scaleY = continuousZoom
                            translationX = continuousPanX
                        }
                ) {
                    items(count = uiState.pageCount, key = { it }) { pageIdx ->
                        LaunchedEffect(pageIdx, uiState.filePath) {
                            viewModel.loadPageForContinuousView(pageIdx)
                        }
                        val cachedPhoto = uiState.renderedPagesCache[pageIdx]
                        val cropBounds = if (uiState.isSmartCropEnabled) uiState.cropBoundsByPage[pageIdx] else null
                        val pageElements = uiState.annotationsByPage[pageIdx].orEmpty()
                        val isBookmarked = uiState.bookmarks.any { it.pageIndex == pageIdx }
                        val croppedBitmap = remember(cachedPhoto, cropBounds) {
                            if (cachedPhoto != null && cropBounds != null &&
                                (cropBounds.left > 0.01f || cropBounds.top > 0.01f || cropBounds.right < 0.99f || cropBounds.bottom < 0.99f)
                            ) {
                                val src = cachedPhoto.bitmap
                                val cx = (cropBounds.left * src.width).roundToInt().coerceIn(0, src.width - 2)
                                val cy = (cropBounds.top * src.height).roundToInt().coerceIn(0, src.height - 2)
                                val cw = ((cropBounds.width() * src.width).roundToInt()).coerceIn(2, src.width - cx)
                                val ch = ((cropBounds.height() * src.height).roundToInt()).coerceIn(2, src.height - cy)
                                android.graphics.Bitmap.createBitmap(src, cx, cy, cw, ch).asImageBitmap()
                            } else {
                                cachedPhoto?.imageBitmap
                            }
                        }
                        val aspect = if (cachedPhoto != null && cachedPhoto.worldHeight > 0f) {
                            val rawAspect = cachedPhoto.worldWidth / cachedPhoto.worldHeight
                            val cropRatio = if (cropBounds != null && cropBounds.height() > 0.1f) {
                                cropBounds.width() / cropBounds.height()
                            } else 1f
                            (rawAspect * cropRatio).coerceIn(0.45f, 2.0f)
                        } else {
                            0.72f
                        }

                        var pageCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 820.dp)
                                .shadow(6.dp, RoundedCornerShape(8.dp))
                                .clip(RoundedCornerShape(8.dp))
                                .background(
                                    when (uiState.readingTheme) {
                                        PdfReadingTheme.DAY -> Color.White
                                        PdfReadingTheme.SEPIA -> Color(0xFFF6EFDE)
                                        PdfReadingTheme.NIGHT -> Color(0xFF1A1A20)
                                    }
                                )
                                .onGloballyPositioned { pageCoords = it }
                                .pointerInput(pageIdx, settings.penShortcutRingEnabled) {
                                    detectTapGestures(
                                        onTap = {
                                            pendingAutoFullscreen = false
                                            activePopover = ActivePopover.NONE
                                            isUiHidden = !isUiHidden
                                        },
                                        onLongPress = { localOffset ->
                                            if (settings.penShortcutRingEnabled) {
                                                pendingAutoFullscreen = false
                                                activePopover = ActivePopover.NONE
                                                viewModel.jumpToPage(pageIdx)
                                                val rootPt = pageCoords?.localToRoot(localOffset)
                                                shortcutRingAnchor = rootPt?.let { it - containerRootOrigin }
                                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                showShortcutRing = true
                                            }
                                        }
                                    )
                                }
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(aspect)
                            ) {
                                if (croppedBitmap != null) {
                                    Image(
                                        bitmap = croppedBitmap,
                                        contentDescription = "PDF Page ${pageIdx + 1}",
                                        contentScale = ContentScale.FillBounds,
                                        colorFilter = composeThemeFilter,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                } else {
                                    Box(
                                        modifier = Modifier.fillMaxSize(),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(28.dp))
                                    }
                                }

                                // Vector Annotations Overlay scaled from PDF world width (1000f)
                                if (pageElements.isNotEmpty() && cachedPhoto != null) {
                                    Canvas(modifier = Modifier.fillMaxSize()) {
                                        val fullW = if (cropBounds != null && cropBounds.width() > 0.1f) {
                                            size.width / cropBounds.width()
                                        } else size.width
                                        val fullH = if (cropBounds != null && cropBounds.height() > 0.1f) {
                                            size.height / cropBounds.height()
                                        } else size.height
                                        val offsetX = if (cropBounds != null) -cropBounds.left * fullW else 0f
                                        val offsetY = if (cropBounds != null) -cropBounds.top * fullH else 0f
                                        val scale = fullW / PdfUtils.PDF_PAGE_WORLD_WIDTH
                                        drawIntoCanvas { canvas ->
                                            val native = canvas.nativeCanvas
                                            native.save()
                                            native.translate(offsetX + fullW / 2f, offsetY + fullH / 2f)
                                            native.scale(scale, scale)
                                            for (el in pageElements) {
                                                if (!(el is DrawingElement.InkStroke && el.isLaser)) {
                                                    ImageUtils.drawElementToAndroidCanvas(native, el, 1f)
                                                }
                                            }
                                            native.restore()
                                        }
                                    }
                                }
                            }

                            // Subtle page badge + quick annotate shortcut in corner
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = Color.Black.copy(alpha = 0.52f),
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(10.dp)
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable {
                                        pendingAutoFullscreen = false
                                        viewModel.jumpToPage(pageIdx)
                                        viewModel.toggleAnnotateMode(true)
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    if (isBookmarked) {
                                        Icon(
                                            Icons.Default.Bookmark,
                                            contentDescription = "Bookmarked",
                                            tint = AdobeCrimson,
                                            modifier = Modifier.size(13.dp)
                                        )
                                    }
                                    Text(
                                        text = "${pageIdx + 1}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    if (pageElements.isNotEmpty()) {
                                        Text(
                                            text = "• ${pageElements.size}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color(0xFFFCD34D)
                                        )
                                    }
                                    Icon(
                                        Icons.Default.Edit,
                                        contentDescription = "Annotate page ${pageIdx + 1}",
                                        tint = Color.White.copy(alpha = 0.9f),
                                        modifier = Modifier.size(12.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                // Single-Page Reader OR Active Adobe Annotate Mode Canvas
                val effectiveTool = if (uiState.isAnnotateMode) uiState.activeTool else DrawingTool.PAN
                PanDrawCanvas(
                    layers = viewModel.defaultLayers,
                    elements = uiState.currentElements,
                    activeElement = uiState.activeElement,
                    activeTool = effectiveTool,
                    canvasStyle = CanvasStyle.PAPER,
                    customDeskColor = deskColor,
                    overlayPhotoColorFilter = androidThemeFilter,
                    zoom = uiState.zoom,
                    panOffset = uiState.panOffset,
                    overlayPhoto = uiState.renderedPagePhoto,
                    isDrawingVisible = true,
                    isCanvasLocked = isCanvasLocked || !uiState.isAnnotateMode,
                    eraserWidth = uiState.eraserWidth,
                    eraserCursorWorld = uiState.eraserCursorWorld,
                    inputDrawMode = settings.inputDrawMode,
                    palmRejectionEnabled = settings.palmRejectionEnabled,
                    penButtonEraserEnabled = settings.penButtonEraserEnabled,
                    fingerScrollEnabled = settings.fingerScrollEnabled,
                    penShortcutRingEnabled = settings.penShortcutRingEnabled,
                    onViewportSized = viewModel::onViewportSized,
                    onPanZoom = viewModel::panAndZoom,
                    onStartStroke = { pt ->
                        pendingAutoFullscreen = false
                        if (activePopover != ActivePopover.NONE) activePopover = ActivePopover.NONE
                        if (uiState.isAnnotateMode) viewModel.startStrokeOrErase(pt)
                    },
                    onUpdateStrokeBatch = viewModel::updateStrokeBatch,
                    onFinishStroke = {
                        viewModel.finishStrokeOrErase()
                        scheduleAutoFullscreenAfterAnnotation()
                    },
                    onCancelStroke = viewModel::cancelActiveStroke,
                    onStylusEraseStart = { pt ->
                        pendingAutoFullscreen = false
                        if (activePopover != ActivePopover.NONE) activePopover = ActivePopover.NONE
                        if (uiState.isAnnotateMode) viewModel.stylusEraseStart(pt)
                    },
                    onStylusEraseMove = viewModel::stylusEraseMove,
                    onStylusEraseFinish = {
                        viewModel.stylusEraseFinish()
                        scheduleAutoFullscreenAfterAnnotation()
                    },
                    onTapText = { pt ->
                        pendingAutoFullscreen = false
                        if (activePopover != ActivePopover.NONE) activePopover = ActivePopover.NONE
                        if (uiState.isAnnotateMode) viewModel.openTextDraftAt(pt)
                    },
                    onLockedAttempt = {
                        if (!uiState.isAnnotateMode) {
                            scope.launch { snackbarHostState.showSnackbar("Tap Annotate to draw or add comments") }
                        } else {
                            scope.launch { snackbarHostState.showSnackbar("PDF annotations locked") }
                        }
                    },
                    onOpenShortcutRing = { pt ->
                        pendingAutoFullscreen = false
                        activePopover = ActivePopover.NONE
                        shortcutRingAnchor = pt
                        showShortcutRing = true
                    },
                    isFullscreen = isUiHidden,
                    allowFingerLongPressMenu = true,
                    onSingleTapWhenLocked = {
                        pendingAutoFullscreen = false
                        activePopover = ActivePopover.NONE
                        isUiHidden = !isUiHidden
                    }
                )
            }

            if (uiState.isLoadingPage && (uiState.isAnnotateMode || uiState.readingMode == PdfReadingMode.SINGLE_PAGE)) {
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
                    delay(2400L)
                    showFullscreenHint = false
                } else {
                    showFullscreenHint = false
                }
            }

            // Fullscreen restore pill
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
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 4.dp)) {
                        StudioIconButton(
                            icon = Icons.Default.Tune,
                            contentDescription = "Quick Point Menu",
                            onClick = {
                                pendingAutoFullscreen = false
                                shortcutRingAnchor = null
                                showShortcutRing = true
                            },
                            tint = MaterialTheme.colorScheme.primary,
                            testTag = "pdf_fullscreen_quick_menu_button"
                        )
                        StudioIconButton(
                            icon = Icons.Default.FullscreenExit,
                            contentDescription = stringResource(R.string.action_show_ui),
                            onClick = {
                                pendingAutoFullscreen = false
                                isUiHidden = false
                            },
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
                        text = if (uiState.isAnnotateMode) {
                            "Focus Mode • Long-press page for radial tools & shapes"
                        } else {
                            "Focus Mode • Tap page for toolbar, long-press for quick tools"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                    )
                }
            }

            // Adobe Acrobat Top Chrome Bar
            AnimatedVisibility(
                visible = !isUiHidden,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .displayCutoutPadding()
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                StudioPillSurface(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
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
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = uiState.title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = buildString {
                                    append("Page ${uiState.currentPageIndex + 1} of ${uiState.pageCount.coerceAtLeast(1)}")
                                    if (uiState.isAnnotateMode) append(" • Annotating")
                                    else append(" • ${uiState.readingTheme.label}")
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }

                        // Jump-to-page quick chip
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { showJumpDialog = true }
                                .testTag("pdf_jump_page_chip")
                        ) {
                            Text(
                                text = "${uiState.currentPageIndex + 1}/${uiState.pageCount.coerceAtLeast(1)}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }

                        // Continuous / Single Page Toggle
                        StudioIconButton(
                            icon = if (uiState.readingMode == PdfReadingMode.CONTINUOUS) Icons.Default.ViewDay else Icons.Default.CropSquare,
                            contentDescription = "Switch reading mode",
                            onClick = {
                                val next = if (uiState.readingMode == PdfReadingMode.CONTINUOUS) {
                                    PdfReadingMode.SINGLE_PAGE
                                } else {
                                    PdfReadingMode.CONTINUOUS
                                }
                                viewModel.setReadingMode(next)
                            },
                            testTag = "pdf_reading_mode_button"
                        )

                        // Bookmark current page
                        StudioIconButton(
                            icon = if (uiState.isCurrentPageBookmarked) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                            contentDescription = "Bookmark page",
                            tint = if (uiState.isCurrentPageBookmarked) AdobeCrimson else MaterialTheme.colorScheme.onSurface,
                            onClick = {
                                viewModel.toggleBookmarkForCurrentPage()
                                scope.launch {
                                    snackbarHostState.showSnackbar(
                                        if (!uiState.isCurrentPageBookmarked) "Bookmarked Page ${uiState.currentPageIndex + 1}"
                                        else "Removed bookmark"
                                    )
                                }
                            },
                            testTag = "pdf_bookmark_button"
                        )

                        // Split Workspace Toggle (PDF + Notebook side-by-side)
                        if (onToggleSplitView != null) {
                            StudioIconButton(
                                icon = Icons.Default.VerticalSplit,
                                contentDescription = if (isSplitViewActive) "Exit Split Workspace" else "Split with Notebook",
                                tint = if (isSplitViewActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                onClick = onToggleSplitView,
                                testTag = "pdf_split_view_button"
                            )
                        }

                        if (uiState.isExporting) {
                            Box(modifier = Modifier.size(44.dp), contentAlignment = Alignment.Center) {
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

                        Box {
                            StudioIconButton(
                                icon = Icons.Default.MoreVert,
                                contentDescription = "More PDF options",
                                onClick = { showOverflowMenu = true },
                                testTag = "pdf_more_menu_button"
                            )
                            DropdownMenu(expanded = showOverflowMenu, onDismissRequest = { showOverflowMenu = false }) {
                                DropdownMenuItem(
                                    text = { Text("Outline & Bookmarks (${uiState.bookmarks.size})") },
                                    leadingIcon = { Icon(Icons.Default.Bookmarks, contentDescription = null) },
                                    onClick = {
                                        showOverflowMenu = false
                                        showBookmarksSheet = true
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Page Thumbnails") },
                                    leadingIcon = { Icon(Icons.Default.GridView, contentDescription = null) },
                                    onClick = {
                                        showOverflowMenu = false
                                        viewModel.loadThumbnails()
                                        showThumbnailsSheet = true
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Insert Note Page After P.${uiState.currentPageIndex + 1}") },
                                    leadingIcon = { Icon(Icons.Default.NoteAdd, contentDescription = null) },
                                    onClick = {
                                        showOverflowMenu = false
                                        showInsertNotePageDialog = true
                                    }
                                )
                                DropdownMenuItem(
                                    text = {
                                        Text(if (uiState.isSmartCropEnabled) "Smart Margin Crop: ON" else "Smart Margin Crop: OFF")
                                    },
                                    leadingIcon = {
                                        Icon(
                                            Icons.Default.Crop,
                                            contentDescription = null,
                                            tint = if (uiState.isSmartCropEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                        )
                                    },
                                    onClick = {
                                        showOverflowMenu = false
                                        viewModel.toggleSmartCrop()
                                        scope.launch {
                                            snackbarHostState.showSnackbar(
                                                if (!uiState.isSmartCropEnabled) "Smart margin crop enabled"
                                                else "Showing original page margins"
                                            )
                                        }
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Reorder / Split / Merge") },
                                    leadingIcon = { Icon(Icons.Default.Tune, contentDescription = null) },
                                    onClick = {
                                        showOverflowMenu = false
                                        showPageToolsDialog = true
                                    }
                                )
                                if (uiState.isAnnotateMode || uiState.readingMode == PdfReadingMode.SINGLE_PAGE) {
                                    DropdownMenuItem(
                                        text = { Text("Fit Page to Screen") },
                                        leadingIcon = { Icon(Icons.Default.FitScreen, contentDescription = null) },
                                        onClick = {
                                            showOverflowMenu = false
                                            viewModel.fitPageToViewport()
                                        }
                                    )
                                } else {
                                    DropdownMenuItem(
                                        text = { Text("Reset Zoom (100%)") },
                                        leadingIcon = { Icon(Icons.Default.FitScreen, contentDescription = null) },
                                        onClick = {
                                            showOverflowMenu = false
                                            continuousZoom = 1f
                                            continuousPanX = 0f
                                        }
                                    )
                                }
                                DropdownMenuItem(
                                    text = { Text("Focus / Fullscreen") },
                                    leadingIcon = { Icon(Icons.Default.Fullscreen, contentDescription = null) },
                                    onClick = {
                                        showOverflowMenu = false
                                        activePopover = ActivePopover.NONE
                                        isUiHidden = true
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Clear Page Annotations", color = MaterialTheme.colorScheme.error) },
                                    leadingIcon = { Icon(Icons.Default.DeleteSweep, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
                                    onClick = {
                                        showOverflowMenu = false
                                        showClearDialog = true
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // Bottom Adobe Reader Scrubber OR Adobe Annotate Toolbar
            AnimatedVisibility(
                visible = !isUiHidden,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .displayCutoutPadding()
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    val isBottomPopover = activePopover == ActivePopover.STROKE_SIZE ||
                        activePopover == ActivePopover.COLOR_PALETTE ||
                        activePopover == ActivePopover.SHAPES

                    StudioPopoverContainer(
                        visible = uiState.isAnnotateMode && isBottomPopover,
                        maxPopoverHeight = maxPopoverHeight,
                        modifier = Modifier.padding(bottom = 6.dp)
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
                            else -> Unit
                        }
                    }

                    if (uiState.isAnnotateMode) {
                        // Adobe Annotate Compact Dock
                        AdobeAnnotateBar(
                            activeTool = uiState.activeTool,
                            activePenStyle = uiState.activePenStyle,
                            activeShape = uiState.activeShape,
                            selectedColor = uiState.selectedColor,
                            canUndo = uiState.canUndo,
                            canRedo = uiState.canRedo,
                            canPrev = uiState.currentPageIndex > 0,
                            canNext = uiState.currentPageIndex < uiState.pageCount - 1,
                            onSelectTool = { tool ->
                                pendingAutoFullscreen = false
                                activePopover = ActivePopover.NONE
                                viewModel.selectTool(tool)
                            },
                            onSelectUnderline = {
                                pendingAutoFullscreen = false
                                activePopover = ActivePopover.NONE
                                viewModel.selectUnderlineTool()
                            },
                            onToggleShapesPopover = { togglePopover(ActivePopover.SHAPES) },
                            onToggleStrokePopover = { togglePopover(ActivePopover.STROKE_SIZE) },
                            onToggleColorPopover = { togglePopover(ActivePopover.COLOR_PALETTE) },
                            onUndo = {
                                pendingAutoFullscreen = false
                                viewModel.undo()
                            },
                            onRedo = {
                                pendingAutoFullscreen = false
                                viewModel.redo()
                            },
                            onPrevPage = {
                                pendingAutoFullscreen = false
                                viewModel.previousPage()
                            },
                            onNextPage = {
                                pendingAutoFullscreen = false
                                viewModel.nextPage()
                            },
                            onDoneAnnotating = {
                                pendingAutoFullscreen = false
                                activePopover = ActivePopover.NONE
                                viewModel.persistCurrentPdf()
                                viewModel.toggleAnnotateMode(false)
                                isUiHidden = true
                            }
                        )
                    } else {
                        // Adobe Reader Bottom Scrubber & Action Bar
                        AdobeReaderBottomBar(
                            currentPage = uiState.currentPageIndex,
                            pageCount = uiState.pageCount.coerceAtLeast(1),
                            readingTheme = uiState.readingTheme,
                            readingMode = uiState.readingMode,
                            bookmarkCount = uiState.bookmarks.size,
                            onScrubToPage = { jumpAndScrollToPage(it) },
                            onOpenThumbnails = {
                                viewModel.loadThumbnails()
                                showThumbnailsSheet = true
                            },
                            onOpenBookmarks = { showBookmarksSheet = true },
                            onCycleTheme = viewModel::cycleReadingTheme,
                            onPrevPage = { jumpAndScrollToPage(uiState.currentPageIndex - 1) },
                            onNextPage = { jumpAndScrollToPage(uiState.currentPageIndex + 1) },
                            onEnterAnnotate = {
                                pendingAutoFullscreen = false
                                viewModel.toggleAnnotateMode(true)
                            }
                        )
                    }
                }
            }
        }
    }

    // Page Thumbnails Modal Sheet
    if (showThumbnailsSheet) {
        ModalBottomSheet(onDismissRequest = { showThumbnailsSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Page Thumbnails (${uiState.pageCount})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        TextButton(onClick = {
                            showThumbnailsSheet = false
                            showInsertNotePageDialog = true
                        }) {
                            Text("+ Note Page")
                        }
                        TextButton(onClick = {
                            showThumbnailsSheet = false
                            showPageToolsDialog = true
                        }) {
                            Text("Tools")
                        }
                    }
                }
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 104.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(380.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(count = uiState.pageCount, key = { it }) { idx ->
                        val isCurrent = idx == uiState.currentPageIndex
                        val thumb = uiState.pageThumbnails[idx]
                        val annCount = uiState.annotationsByPage[idx].orEmpty().size
                        val bookmarked = uiState.bookmarks.any { it.pageIndex == idx }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(
                                width = if (isCurrent) 2.dp else 1.dp,
                                color = if (isCurrent) AdobeCrimson else MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
                            ),
                            modifier = Modifier
                                .aspectRatio(0.75f)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    showThumbnailsSheet = false
                                    jumpAndScrollToPage(idx)
                                }
                        ) {
                            Box(modifier = Modifier.fillMaxSize()) {
                                if (thumb != null) {
                                    Image(
                                        bitmap = thumb,
                                        contentDescription = "Page ${idx + 1}",
                                        contentScale = ContentScale.Crop,
                                        colorFilter = composeThemeFilter,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                } else {
                                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                        Text("${idx + 1}", style = MaterialTheme.typography.titleMedium)
                                    }
                                }
                                if (bookmarked) {
                                    Icon(
                                        Icons.Default.Bookmark,
                                        contentDescription = null,
                                        tint = AdobeCrimson,
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(4.dp)
                                            .size(16.dp)
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = Color.Black.copy(alpha = 0.6f),
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .padding(4.dp)
                                ) {
                                    Text(
                                        text = if (annCount > 0) "${idx + 1} • $annCount" else "${idx + 1}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
            }
        }
    }

    // Outline, Bookmarks & Sticky Comments Drawer Sheet
    if (showBookmarksSheet) {
        var drawerTab by remember { mutableStateOf(0) } // 0=Bookmarks, 1=Outline, 2=Comments
        var editingBookmark by remember { mutableStateOf<com.example.model.PdfBookmarkItem?>(null) }
        val textComments = remember(uiState.annotationsByPage) {
            uiState.annotationsByPage.entries
                .sortedBy { it.key }
                .flatMap { (pageIdx, els) ->
                    els.filterIsInstance<DrawingElement.TextElement>().map { pageIdx to it.text }
                }
        }
        val outlineEntries = remember(uiState.annotationsByPage, uiState.bookmarks) {
            val allPages = (uiState.annotationsByPage.filterValues { it.isNotEmpty() }.keys +
                uiState.bookmarks.map { it.pageIndex }).distinct().sorted()
            allPages.map { p ->
                val annCount = uiState.annotationsByPage[p].orEmpty().size
                val bmLabel = uiState.bookmarks.firstOrNull { it.pageIndex == p }?.label
                val preview = uiState.annotationsByPage[p].orEmpty()
                    .filterIsInstance<DrawingElement.TextElement>()
                    .firstOrNull()?.text
                Triple(p, bmLabel ?: "Page ${p + 1}", if (annCount > 0) "$annCount markups${if (preview != null) " • $preview" else ""}" else "Bookmarked")
            }
        }
        ModalBottomSheet(onDismissRequest = { showBookmarksSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Outline, Bookmarks & Notes", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Button(
                        onClick = { viewModel.toggleBookmarkForCurrentPage() },
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(
                            if (uiState.isCurrentPageBookmarked) Icons.Default.Check else Icons.Default.Bookmark,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(if (uiState.isCurrentPageBookmarked) "Bookmarked" else "Bookmark P.${uiState.currentPageIndex + 1}")
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = drawerTab == 0,
                        onClick = { drawerTab = 0 },
                        label = { Text("Bookmarks (${uiState.bookmarks.size})") }
                    )
                    FilterChip(
                        selected = drawerTab == 1,
                        onClick = { drawerTab = 1 },
                        label = { Text("Outline (${outlineEntries.size})") }
                    )
                    FilterChip(
                        selected = drawerTab == 2,
                        onClick = { drawerTab = 2 },
                        label = { Text("Comments (${textComments.size})") }
                    )
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(300.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    when (drawerTab) {
                        0 -> {
                            if (uiState.bookmarks.isEmpty()) {
                                item {
                                    Text(
                                        text = "Tap the bookmark icon on any page to save and label key sections.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(vertical = 12.dp)
                                    )
                                }
                            } else {
                                items(uiState.bookmarks, key = { "bm_${it.pageIndex}" }) { bm ->
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable {
                                                showBookmarksSheet = false
                                                jumpAndScrollToPage(bm.pageIndex)
                                            }
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Icon(Icons.Default.Bookmark, contentDescription = null, tint = AdobeCrimson)
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(bm.label, fontWeight = FontWeight.SemiBold)
                                                Text("Page ${bm.pageIndex + 1}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                            IconButton(onClick = { editingBookmark = bm }) {
                                                Icon(Icons.Default.Edit, contentDescription = "Rename bookmark")
                                            }
                                            IconButton(onClick = { viewModel.removeBookmark(bm.pageIndex) }) {
                                                Icon(Icons.Default.DeleteOutline, contentDescription = "Remove bookmark")
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        1 -> {
                            if (outlineEntries.isEmpty()) {
                                item {
                                    Text(
                                        text = "Annotated or bookmarked pages appear here as a quick document outline.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(vertical = 12.dp)
                                    )
                                }
                            } else {
                                items(outlineEntries, key = { "out_${it.first}" }) { (pageIdx, title, sub) ->
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable {
                                                showBookmarksSheet = false
                                                jumpAndScrollToPage(pageIdx)
                                            }
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Surface(
                                                shape = RoundedCornerShape(8.dp),
                                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                                            ) {
                                                Text(
                                                    text = "P.${pageIdx + 1}",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                                )
                                            }
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(title, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                                                Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        else -> {
                            if (textComments.isEmpty()) {
                                item {
                                    Text(
                                        text = "Place Text comments while annotating to see them indexed here.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(vertical = 12.dp)
                                    )
                                }
                            } else {
                                items(textComments) { (pageIdx, commentText) ->
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable {
                                                showBookmarksSheet = false
                                                jumpAndScrollToPage(pageIdx)
                                            }
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Icon(Icons.Default.TextFields, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text("Page ${pageIdx + 1}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                                Text(commentText, style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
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

        editingBookmark?.let { target ->
            var labelInput by remember(target) { mutableStateOf(target.label) }
            AlertDialog(
                onDismissRequest = { editingBookmark = null },
                title = { Text("Label Bookmark (Page ${target.pageIndex + 1})") },
                text = {
                    OutlinedTextField(
                        value = labelInput,
                        onValueChange = { labelInput = it },
                        label = { Text("Section / Chapter Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                },
                confirmButton = {
                    Button(onClick = {
                        viewModel.renameBookmark(target.pageIndex, labelInput)
                        editingBookmark = null
                    }) { Text("Save") }
                },
                dismissButton = {
                    TextButton(onClick = { editingBookmark = null }) { Text("Cancel") }
                }
            )
        }
    }

    if (showJumpDialog) {
        var pageInput by remember { mutableStateOf((uiState.currentPageIndex + 1).toString()) }
        AlertDialog(
            onDismissRequest = { showJumpDialog = false },
            title = { Text("Go to Page") },
            text = {
                OutlinedTextField(
                    value = pageInput,
                    onValueChange = { pageInput = it.filter(Char::isDigit) },
                    label = { Text("Page (1–${uiState.pageCount.coerceAtLeast(1)})") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    val target = (pageInput.toIntOrNull() ?: 1) - 1
                    showJumpDialog = false
                    jumpAndScrollToPage(target)
                }) { Text("Go") }
            },
            dismissButton = {
                TextButton(onClick = { showJumpDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showShortcutRing) {
        fun activateAnnotation(selectAction: () -> Unit) {
            pendingAutoFullscreen = false
            activePopover = ActivePopover.NONE
            if (!uiState.isAnnotateMode) {
                viewModel.toggleAnnotateMode(true)
            }
            selectAction()
        }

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
                    StylusQuickMenuAction.PEN -> activateAnnotation { viewModel.selectTool(DrawingTool.PEN) }
                    StylusQuickMenuAction.HIGHLIGHTER -> activateAnnotation { viewModel.selectTool(DrawingTool.HIGHLIGHTER) }
                    StylusQuickMenuAction.ERASER -> activateAnnotation { viewModel.selectTool(DrawingTool.ERASER) }
                    StylusQuickMenuAction.LASSO -> scope.launch { snackbarHostState.showSnackbar("Lasso is available in Whiteboard & Notebook") }
                    StylusQuickMenuAction.LASER -> activateAnnotation { viewModel.selectTool(DrawingTool.LASER) }
                    StylusQuickMenuAction.LINE -> activateAnnotation { viewModel.selectShape(ShapeType.LINE) }
                    StylusQuickMenuAction.ARROW -> activateAnnotation { viewModel.selectShape(ShapeType.ARROW) }
                    StylusQuickMenuAction.RECTANGLE -> activateAnnotation { viewModel.selectShape(ShapeType.RECTANGLE) }
                    StylusQuickMenuAction.CIRCLE -> activateAnnotation { viewModel.selectShape(ShapeType.OVAL) }
                    StylusQuickMenuAction.TEXT -> activateAnnotation { viewModel.selectTool(DrawingTool.TEXT) }
                    StylusQuickMenuAction.STICKER -> activateAnnotation { viewModel.selectTool(DrawingTool.STICKER) }
                    StylusQuickMenuAction.PAN -> {
                        pendingAutoFullscreen = false
                        viewModel.selectTool(DrawingTool.PAN)
                    }
                    StylusQuickMenuAction.UNDO -> {
                        pendingAutoFullscreen = false
                        viewModel.undo()
                    }
                    StylusQuickMenuAction.REDO -> {
                        pendingAutoFullscreen = false
                        viewModel.redo()
                    }
                    StylusQuickMenuAction.TOGGLE_FULLSCREEN -> {
                        pendingAutoFullscreen = false
                        isUiHidden = !isUiHidden
                    }
                    StylusQuickMenuAction.RULER -> scope.launch { snackbarHostState.showSnackbar("Ruler is available in Whiteboard & Notebook") }
                    StylusQuickMenuAction.AUTO_CORRECT -> scope.launch { snackbarHostState.showSnackbar("Auto-Correct is available in Whiteboard & Notebook") }
                    StylusQuickMenuAction.CLEAR -> {
                        pendingAutoFullscreen = false
                        showClearDialog = true
                    }
                }
            },
            onSelectTool = { tool -> activateAnnotation { viewModel.selectTool(tool) } },
            onUndo = viewModel::undo,
            onSelectColor = { color -> activateAnnotation { viewModel.selectColor(color) } },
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
            onConfirm = { text, fontSize, hasBackdrop ->
                viewModel.commitTextDraft(text, fontSize, hasBackdrop)
                scheduleAutoFullscreenAfterAnnotation()
            },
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
                ) { Text("Clear Page") }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) { Text(stringResource(R.string.clear_dialog_cancel)) }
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
                            text = "Original PDF Preserved: Exporting creates a brand-new annotated copy in Downloads/Atelier without overwriting your source PDF.",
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
                TextButton(onClick = { showExportDialog = false }) { Text(stringResource(R.string.clear_dialog_cancel)) }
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
                    Text("Reorder Current Page", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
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

                    Text("Split Page Range", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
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
                        Text("Merge with Another PDF", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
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

    if (showInsertNotePageDialog) {
        val noteTemplates = listOf(
            CanvasStyle.RULED to "Ruled Lines",
            CanvasStyle.DOT_GRID to "Dot Grid",
            CanvasStyle.DRAFT_GRID to "Square Grid",
            CanvasStyle.PAPER to "Blank Paper",
            CanvasStyle.CORNELL to "Cornell Study",
        )
        AlertDialog(
            onDismissRequest = { showInsertNotePageDialog = false },
            title = { Text("Insert Note Page After P.${uiState.currentPageIndex + 1}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Choose a paper style for the inserted note page. Existing annotations on later pages stay aligned automatically.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    noteTemplates.forEach { (style, label) ->
                        OutlinedButton(
                            onClick = {
                                showInsertNotePageDialog = false
                                viewModel.insertNotePageAfterCurrent(style) { ok ->
                                    scope.launch {
                                        snackbarHostState.showSnackbar(
                                            if (ok) "$label note page inserted" else "Could not insert note page"
                                        )
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxWidth().testTag("pdf_insert_note_${style.name.lowercase()}")
                        ) {
                            Text(label)
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showInsertNotePageDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun AdobeReaderBottomBar(
    currentPage: Int,
    pageCount: Int,
    readingTheme: PdfReadingTheme,
    readingMode: PdfReadingMode,
    bookmarkCount: Int,
    onScrubToPage: (Int) -> Unit,
    onOpenThumbnails: () -> Unit,
    onOpenBookmarks: () -> Unit,
    onCycleTheme: () -> Unit,
    onPrevPage: () -> Unit,
    onNextPage: () -> Unit,
    onEnterAnnotate: () -> Unit,
) {
    StudioPillSurface(modifier = Modifier.widthIn(max = 680.dp)) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            if (pageCount > 1) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (readingMode == PdfReadingMode.SINGLE_PAGE) {
                        StudioIconButton(
                            icon = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                            contentDescription = "Previous page",
                            enabled = currentPage > 0,
                            onClick = onPrevPage,
                            testTag = "pdf_prev_page_button"
                        )
                    }
                    Slider(
                        value = currentPage.toFloat(),
                        onValueChange = { onScrubToPage(it.roundToInt()) },
                        valueRange = 0f..(pageCount - 1).coerceAtLeast(1).toFloat(),
                        modifier = Modifier.weight(1f)
                    )
                    if (readingMode == PdfReadingMode.SINGLE_PAGE) {
                        StudioIconButton(
                            icon = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = "Next page",
                            enabled = currentPage < pageCount - 1,
                            onClick = onNextPage,
                            testTag = "pdf_next_page_button"
                        )
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    StudioIconButton(
                        icon = Icons.Default.GridView,
                        contentDescription = "Page Thumbnails",
                        onClick = onOpenThumbnails,
                        testTag = "pdf_thumbnails_button"
                    )
                    StudioIconButton(
                        icon = Icons.AutoMirrored.Filled.FormatListBulleted,
                        contentDescription = "Bookmarks & Comments ($bookmarkCount)",
                        onClick = onOpenBookmarks,
                        testTag = "pdf_bookmarks_sheet_button"
                    )
                    FilterChip(
                        selected = readingTheme != PdfReadingTheme.DAY,
                        onClick = onCycleTheme,
                        leadingIcon = { Icon(Icons.Default.Brightness4, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text(readingTheme.label) },
                        modifier = Modifier.testTag("pdf_theme_cycle_button")
                    )
                }

                Button(
                    onClick = onEnterAnnotate,
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AdobeCrimson,
                        contentColor = Color.White
                    ),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                    modifier = Modifier.testTag("pdf_annotate_toggle_button")
                ) {
                    Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Annotate", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun AdobeAnnotateBar(
    activeTool: DrawingTool,
    activePenStyle: PenStyle,
    activeShape: ShapeType,
    selectedColor: Color,
    canUndo: Boolean,
    canRedo: Boolean,
    canPrev: Boolean,
    canNext: Boolean,
    onSelectTool: (DrawingTool) -> Unit,
    onSelectUnderline: () -> Unit,
    onToggleShapesPopover: () -> Unit,
    onToggleStrokePopover: () -> Unit,
    onToggleColorPopover: () -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onPrevPage: () -> Unit,
    onNextPage: () -> Unit,
    onDoneAnnotating: () -> Unit,
) {
    StudioPillSurface {
        Row(
            modifier = Modifier
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            AnnotateToolButton(
                icon = Icons.Default.PanTool,
                label = "Pan",
                selected = activeTool == DrawingTool.PAN,
                onClick = { onSelectTool(DrawingTool.PAN) }
            )
            NibInstrumentButton(
                instrument = activePenStyle,
                label = when (activePenStyle) {
                    PenStyle.PENCIL -> "Pencil"
                    PenStyle.FOUNTAIN -> "Fountain"
                    PenStyle.CALLIGRAPHY -> "Chisel"
                    PenStyle.BRUSH -> "Brush"
                    PenStyle.NORMAL -> "Pen"
                },
                inkColor = selectedColor,
                selected = activeTool == DrawingTool.PEN,
                onClick = {
                    if (activeTool == DrawingTool.PEN) onToggleStrokePopover() else onSelectTool(DrawingTool.PEN)
                },
                testTag = "pdf_pen_tool_button"
            )
            HighlighterNibButton(
                label = "Highlight",
                inkColor = selectedColor,
                selected = activeTool == DrawingTool.HIGHLIGHTER,
                onClick = {
                    if (activeTool == DrawingTool.HIGHLIGHTER) onToggleStrokePopover() else onSelectTool(DrawingTool.HIGHLIGHTER)
                },
                testTag = "pdf_highlighter_tool_button"
            )
            AnnotateToolButton(
                icon = Icons.Default.FormatUnderlined,
                label = "Underline",
                selected = activeTool == DrawingTool.SHAPE && activeShape == ShapeType.UNDERLINE,
                onClick = onSelectUnderline
            )
            AnnotateToolButton(
                icon = Icons.Default.TextFields,
                label = "Comment",
                selected = activeTool == DrawingTool.TEXT,
                onClick = { onSelectTool(DrawingTool.TEXT) }
            )
            AnnotateToolButton(
                icon = Icons.Outlined.Category,
                label = "Shapes",
                selected = activeTool == DrawingTool.SHAPE && activeShape != ShapeType.UNDERLINE,
                onClick = onToggleShapesPopover
            )
            EraserBlockButton(
                label = "Eraser",
                selected = activeTool == DrawingTool.ERASER,
                onClick = {
                    if (activeTool == DrawingTool.ERASER) onToggleStrokePopover() else onSelectTool(DrawingTool.ERASER)
                },
                testTag = "pdf_eraser_tool_button"
            )

            // Color Dot
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onToggleColorPopover)
                    .testTag("pdf_color_button")
            ) {
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(selectedColor)
                        .border(2.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(8.dp))
                )
            }

            // Stroke / Settings button
            StudioIconButton(
                icon = Icons.Default.Tune,
                contentDescription = "Stroke Width & Opacity",
                onClick = onToggleStrokePopover,
                testTag = "pdf_stroke_button"
            )

            StudioIconButton(
                icon = Icons.AutoMirrored.Filled.Undo,
                contentDescription = "Undo",
                enabled = canUndo,
                onClick = onUndo,
                testTag = "pdf_undo_button"
            )
            StudioIconButton(
                icon = Icons.AutoMirrored.Filled.Redo,
                contentDescription = "Redo",
                enabled = canRedo,
                onClick = onRedo,
                testTag = "pdf_redo_button"
            )
            StudioIconButton(
                icon = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                contentDescription = "Prev page",
                enabled = canPrev,
                onClick = onPrevPage,
                testTag = "pdf_prev_page_button"
            )
            StudioIconButton(
                icon = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = "Next page",
                enabled = canNext,
                onClick = onNextPage,
                testTag = "pdf_next_page_button"
            )

            Button(
                onClick = onDoneAnnotating,
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                modifier = Modifier.testTag("pdf_done_annotating_button")
            ) {
                Text("Done", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun AnnotateToolButton(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(13.dp),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
        border = if (selected) BorderStroke(1.4.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)) else null,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(13.dp))
            .clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}
