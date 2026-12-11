package com.example.ui

import android.graphics.BitmapFactory
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.DriveFileMove
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Screenshot
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.R
import com.example.model.AppThemeMode
import com.example.model.CanvasWorkspaceMode
import com.example.model.DocumentSortOrder
import com.example.model.HomeFilterType
import com.example.model.HomeTab
import com.example.model.HomeWorkspaceModule
import com.example.model.MascotId
import com.example.model.NotebookFolderSummary
import com.example.model.NotebookSummary
import com.example.model.PdfDocumentSummary
import com.example.model.SavedDrawingSummary
import com.example.model.WhiteboardDraftSummary
import com.example.model.WorkspaceProfile
import com.example.model.defaultEnabledHomeModules
import com.example.ui.theme.InkSwatchPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.text.DateFormat
import java.util.Date

private data class NavTabMeta(
    val tab: HomeTab,
    val labelRes: Int,
    val icon: ImageVector,
)

private val homeNavTabs = listOf(
    NavTabMeta(HomeTab.STUDIO, R.string.tab_studio, Icons.Default.Home),
    NavTabMeta(HomeTab.NOTEBOOKS, R.string.tab_notebooks, Icons.AutoMirrored.Filled.MenuBook),
    NavTabMeta(HomeTab.PDF_STUDIO, R.string.tab_pdf_studio, Icons.Default.PictureAsPdf),
    NavTabMeta(HomeTab.STUDY_TIMER, R.string.tab_study_timer, Icons.Default.Timer),
)

private enum class DocKind(val label: String) {
    NOTEBOOK("Notebook"),
    DRAWING("Drawing"),
    WHITEBOARD("Whiteboard"),
    MARKUP("Screen Markup"),
    PDF("PDF"),
}

private data class UnifiedDocumentItem(
    val key: String,
    val rawId: Long,
    val kind: DocKind,
    val title: String,
    val subtitle: String,
    val updatedAt: Long,
    val folderId: Long?,
    val isFavorite: Boolean,
    val thumbnailPath: String? = null,
    val accentColorArgb: Int? = null,
)

@Suppress("UNUSED_PARAMETER")
@Composable
fun HomeScreen(
    activeTab: HomeTab,
    themeMode: AppThemeMode,
    isOverlayActive: Boolean,
    isPremium: Boolean = false,
    selectedMascot: MascotId = MascotId.TEAL_FOX,
    activeWorkspaceProfile: WorkspaceProfile = WorkspaceProfile.FULL_STUDIO,
    enabledModules: List<HomeWorkspaceModule> = defaultEnabledHomeModules,
    drawingHistory: List<SavedDrawingSummary>,
    notebooks: List<NotebookSummary> = emptyList(),
    pdfDocuments: List<PdfDocumentSummary> = emptyList(),
    folders: List<NotebookFolderSummary> = emptyList(),
    isGridView: Boolean = true,
    autoSaveDraft: WhiteboardDraftSummary?,
    studyTodayMinutes: Int,
    isTimerRunning: Boolean,
    captureCount: Int = 0,
    signedInAccountLabel: String? = null,
    snackbarHostState: SnackbarHostState,
    onSelectTab: (HomeTab) -> Unit,
    onSelectThemeMode: (AppThemeMode) -> Unit,
    onToggleGridView: (Boolean) -> Unit = {},
    onToggleOverlay: (Boolean) -> Unit,
    onStartButtonClicked: () -> Unit = { onToggleOverlay(!isOverlayActive) },
    onSelectWorkspaceProfile: (WorkspaceProfile) -> Unit = {},
    onToggleHomeModule: (HomeWorkspaceModule) -> Unit = {},
    onEnableAllHomeModules: () -> Unit = {},
    onOpenCaptureVault: () -> Unit = {},
    onOpenFriendRoom: () -> Unit = {},
    onOpenPersonalize: () -> Unit = {},
    onOpenAllFeatures: () -> Unit = {},
    onOpenFutureFeatures: () -> Unit = {},
    onOpenPremium: () -> Unit = {},
    onOpenRateDialog: () -> Unit = {},
    onShareApp: () -> Unit = {},
    onOpenAppUpdates: () -> Unit = {},
    onOpenNotebookStudio: () -> Unit = { onSelectTab(HomeTab.NOTEBOOKS) },
    onOpenDrawingStudio: () -> Unit = {},
    onOpenWhiteboard: () -> Unit,
    onOpenScreenAnnotation: () -> Unit = {},
    onImportPdfFromHome: () -> Unit = { onSelectTab(HomeTab.PDF_STUDIO) },
    onAnnotateScreenshot: () -> Unit,
    onResumeDraft: () -> Unit,
    onDiscardDraft: () -> Unit,
    onOpenSavedDrawing: (Long) -> Unit,
    onRenameSavedDrawing: (Long, String) -> Unit = { _, _ -> },
    onDuplicateSavedDrawing: (Long) -> Unit = {},
    onMoveSavedDrawingToFolder: (Long, Long?) -> Unit = { _, _ -> },
    onToggleFavoriteSavedDrawing: (Long) -> Unit = {},
    onDeleteSavedDrawing: (Long) -> Unit,
    onOpenNotebook: (Long) -> Unit = {},
    onRenameNotebook: (Long, String, String, Int) -> Unit = { _, _, _, _ -> },
    onDuplicateNotebook: (Long) -> Unit = {},
    onMoveNotebookToFolder: (Long, Long?) -> Unit = { _, _ -> },
    onToggleFavoriteNotebook: (Long) -> Unit = {},
    onDeleteNotebook: (Long) -> Unit = {},
    onOpenPdf: (Long) -> Unit = {},
    onRenamePdf: (Long, String) -> Unit = { _, _ -> },
    onMovePdfToFolder: (Long, Long?) -> Unit = { _, _ -> },
    onToggleFavoritePdf: (Long) -> Unit = {},
    onDeletePdf: (Long) -> Unit = {},
    onCreateFolder: (String, Int) -> Unit = { _, _ -> },
    onRenameFolder: (Long, String) -> Unit = { _, _ -> },
    onDeleteFolder: (Long) -> Unit = {},
    pdfContent: @Composable () -> Unit,
    notebooksContent: @Composable () -> Unit,
    timerContent: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        val useNavRail = maxWidth >= 720.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!useNavRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 2.dp
                    ) {
                        homeNavTabs.forEach { meta ->
                            val label = stringResource(meta.labelRes)
                            NavigationBarItem(
                                selected = activeTab == meta.tab,
                                onClick = { onSelectTab(meta.tab) },
                                icon = { Icon(imageVector = meta.icon, contentDescription = label) },
                                label = {
                                    Text(text = label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                },
                                modifier = Modifier.testTag("nav_tab_${meta.tab.name.lowercase()}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useNavRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        Spacer(Modifier.height(14.dp))
                        homeNavTabs.forEach { meta ->
                            val label = stringResource(meta.labelRes)
                            NavigationRailItem(
                                selected = activeTab == meta.tab,
                                onClick = { onSelectTab(meta.tab) },
                                icon = { Icon(imageVector = meta.icon, contentDescription = label) },
                                label = {
                                    Text(text = label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                },
                                modifier = Modifier
                                    .padding(vertical = 4.dp)
                                    .testTag("nav_tab_${meta.tab.name.lowercase()}")
                            )
                        }
                    }
                    VerticalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                ) {
                    Crossfade(
                        targetState = activeTab,
                        label = "home_tab_crossfade"
                    ) { tab ->
                        when (tab) {
                            HomeTab.STUDIO -> DashboardContent(
                                isOverlayActive = isOverlayActive,
                                isGridView = isGridView,
                                drawingHistory = drawingHistory,
                                notebooks = notebooks,
                                pdfDocuments = pdfDocuments,
                                folders = folders,
                                autoSaveDraft = autoSaveDraft,
                                captureCount = captureCount,
                                onToggleGridView = onToggleGridView,
                                onOpenNotebookStudio = onOpenNotebookStudio,
                                onOpenDrawingStudio = onOpenDrawingStudio,
                                onOpenWhiteboard = onOpenWhiteboard,
                                onOpenScreenAnnotation = onOpenScreenAnnotation,
                                onImportPdfFromHome = onImportPdfFromHome,
                                onAnnotateScreenshot = onAnnotateScreenshot,
                                onOpenPersonalize = onOpenPersonalize,
                                onOpenFutureFeatures = onOpenFutureFeatures,
                                onOpenAppUpdates = onOpenAppUpdates,
                                onResumeDraft = onResumeDraft,
                                onDiscardDraft = onDiscardDraft,
                                onOpenSavedDrawing = onOpenSavedDrawing,
                                onRenameSavedDrawing = onRenameSavedDrawing,
                                onDuplicateSavedDrawing = onDuplicateSavedDrawing,
                                onMoveSavedDrawingToFolder = onMoveSavedDrawingToFolder,
                                onToggleFavoriteSavedDrawing = onToggleFavoriteSavedDrawing,
                                onDeleteSavedDrawing = onDeleteSavedDrawing,
                                onOpenNotebook = onOpenNotebook,
                                onRenameNotebook = onRenameNotebook,
                                onDuplicateNotebook = onDuplicateNotebook,
                                onMoveNotebookToFolder = onMoveNotebookToFolder,
                                onToggleFavoriteNotebook = onToggleFavoriteNotebook,
                                onDeleteNotebook = onDeleteNotebook,
                                onOpenPdf = onOpenPdf,
                                onRenamePdf = onRenamePdf,
                                onMovePdfToFolder = onMovePdfToFolder,
                                onToggleFavoritePdf = onToggleFavoritePdf,
                                onDeletePdf = onDeletePdf,
                                onCreateFolder = onCreateFolder,
                                onRenameFolder = onRenameFolder,
                                onDeleteFolder = onDeleteFolder
                            )
                            HomeTab.PDF_STUDIO -> pdfContent()
                            HomeTab.NOTEBOOKS -> notebooksContent()
                            HomeTab.STUDY_TIMER -> timerContent()
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DashboardContent(
    isOverlayActive: Boolean,
    isGridView: Boolean,
    drawingHistory: List<SavedDrawingSummary>,
    notebooks: List<NotebookSummary>,
    pdfDocuments: List<PdfDocumentSummary>,
    folders: List<NotebookFolderSummary>,
    autoSaveDraft: WhiteboardDraftSummary?,
    captureCount: Int,
    onToggleGridView: (Boolean) -> Unit,
    onOpenNotebookStudio: () -> Unit,
    onOpenDrawingStudio: () -> Unit,
    onOpenWhiteboard: () -> Unit,
    onOpenScreenAnnotation: () -> Unit,
    onImportPdfFromHome: () -> Unit,
    onAnnotateScreenshot: () -> Unit,
    onOpenPersonalize: () -> Unit,
    onOpenFutureFeatures: () -> Unit,
    onOpenAppUpdates: () -> Unit,
    onResumeDraft: () -> Unit,
    onDiscardDraft: () -> Unit,
    onOpenSavedDrawing: (Long) -> Unit,
    onRenameSavedDrawing: (Long, String) -> Unit,
    onDuplicateSavedDrawing: (Long) -> Unit,
    onMoveSavedDrawingToFolder: (Long, Long?) -> Unit,
    onToggleFavoriteSavedDrawing: (Long) -> Unit,
    onDeleteSavedDrawing: (Long) -> Unit,
    onOpenNotebook: (Long) -> Unit,
    onRenameNotebook: (Long, String, String, Int) -> Unit,
    onDuplicateNotebook: (Long) -> Unit,
    onMoveNotebookToFolder: (Long, Long?) -> Unit,
    onToggleFavoriteNotebook: (Long) -> Unit,
    onDeleteNotebook: (Long) -> Unit,
    onOpenPdf: (Long) -> Unit,
    onRenamePdf: (Long, String) -> Unit,
    onMovePdfToFolder: (Long, Long?) -> Unit,
    onToggleFavoritePdf: (Long) -> Unit,
    onDeletePdf: (Long) -> Unit,
    onCreateFolder: (String, Int) -> Unit,
    onRenameFolder: (Long, String) -> Unit,
    onDeleteFolder: (Long) -> Unit,
) {
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedFolderId by rememberSaveable { mutableStateOf<Long?>(null) }
    var activeFilter by rememberSaveable { mutableStateOf(HomeFilterType.ALL) }
    var sortOrder by rememberSaveable { mutableStateOf(DocumentSortOrder.DATE_DESC) }
    var showNewDocMenu by remember { mutableStateOf(false) }
    var showSortMenu by remember { mutableStateOf(false) }
    var showCreateFolderDialog by remember { mutableStateOf(false) }
    var renamingFolder by remember { mutableStateOf<NotebookFolderSummary?>(null) }
    var pendingDeleteFolder by remember { mutableStateOf<NotebookFolderSummary?>(null) }

    var renamingItem by remember { mutableStateOf<UnifiedDocumentItem?>(null) }
    var movingItem by remember { mutableStateOf<UnifiedDocumentItem?>(null) }
    var pendingDeleteItem by remember { mutableStateOf<UnifiedDocumentItem?>(null) }

    val unifiedDocs = remember(notebooks, drawingHistory, pdfDocuments, searchQuery, selectedFolderId, activeFilter, sortOrder) {
        val list = buildList {
            notebooks.forEach { nb ->
                add(
                    UnifiedDocumentItem(
                        key = "nb_${nb.id}",
                        rawId = nb.id,
                        kind = DocKind.NOTEBOOK,
                        title = nb.title,
                        subtitle = "${nb.subject} • ${nb.pageCount} pg",
                        updatedAt = nb.updatedAt,
                        folderId = nb.folderId,
                        isFavorite = nb.isFavorite,
                        accentColorArgb = nb.coverColorArgb
                    )
                )
            }
            drawingHistory.forEach { dr ->
                val kind = when (dr.workspaceMode) {
                    CanvasWorkspaceMode.DRAWING_STUDIO -> DocKind.DRAWING
                    CanvasWorkspaceMode.SCREENSHOT_MARKUP -> DocKind.MARKUP
                    CanvasWorkspaceMode.INFINITE_WHITEBOARD -> DocKind.WHITEBOARD
                }
                add(
                    UnifiedDocumentItem(
                        key = "dr_${dr.id}",
                        rawId = dr.id,
                        kind = kind,
                        title = dr.title,
                        subtitle = "${dr.elementCount} items",
                        updatedAt = dr.updatedAt,
                        folderId = dr.folderId,
                        isFavorite = dr.isFavorite,
                        thumbnailPath = dr.thumbnailPath
                    )
                )
            }
            pdfDocuments.forEach { pdf ->
                add(
                    UnifiedDocumentItem(
                        key = "pdf_${pdf.id}",
                        rawId = pdf.id,
                        kind = DocKind.PDF,
                        title = pdf.title,
                        subtitle = "${pdf.pageCount} pages",
                        updatedAt = pdf.updatedAt,
                        folderId = pdf.folderId,
                        isFavorite = pdf.isFavorite
                    )
                )
            }
        }
        val filtered = list.filter { item ->
            val matchesQuery = searchQuery.isBlank() ||
                item.title.contains(searchQuery, ignoreCase = true) ||
                item.subtitle.contains(searchQuery, ignoreCase = true) ||
                item.kind.label.contains(searchQuery, ignoreCase = true)
            val matchesFolder = selectedFolderId == null || item.folderId == selectedFolderId
            val matchesType = when (activeFilter) {
                HomeFilterType.ALL -> true
                HomeFilterType.NOTEBOOKS -> item.kind == DocKind.NOTEBOOK
                HomeFilterType.DRAWINGS -> item.kind == DocKind.DRAWING
                HomeFilterType.WHITEBOARDS -> item.kind == DocKind.WHITEBOARD || item.kind == DocKind.MARKUP
                HomeFilterType.PDFS -> item.kind == DocKind.PDF
                HomeFilterType.FAVORITES -> item.isFavorite
            }
            matchesQuery && matchesFolder && matchesType
        }
        when (sortOrder) {
            DocumentSortOrder.DATE_DESC -> filtered.sortedByDescending { it.updatedAt }
            DocumentSortOrder.NAME_ASC -> filtered.sortedBy { it.title.lowercase() }
            DocumentSortOrder.TYPE -> filtered.sortedWith(compareBy({ it.kind.label }, { -it.updatedAt }))
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val width = maxWidth
        val workspaceCols = if (width >= 900.dp) 4 else 2
        val docGridCols = when {
            !isGridView -> 1
            width >= 1020.dp -> 4
            width >= 680.dp -> 3
            width >= 480.dp -> 2
            else -> 1
        }

        LazyVerticalGrid(
            columns = GridCells.Fixed(docGridCols),
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 1280.dp)
                .align(Alignment.TopCenter),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 18.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Top Header
            item(span = { GridItemSpan(maxLineSpan) }) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.ic_screenink_brand_1796977260525),
                            contentDescription = "ScreenInk logo",
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(12.dp))
                        )
                        Column {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.app_name),
                                    style = MaterialTheme.typography.headlineMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                AnimatedVisibility(visible = isOverlayActive, enter = fadeIn(), exit = fadeOut()) {
                                    Surface(
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.primaryContainer
                                    ) {
                                        Text(
                                            text = "LIVE",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                            }
                            Text(
                                text = "Writing, Drawing, Infinite Canvas & Screen Studio",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box {
                            Button(
                                onClick = { showNewDocMenu = true },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .height(44.dp)
                                    .testTag("home_new_document_button")
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("New")
                            }
                            DropdownMenu(
                                expanded = showNewDocMenu,
                                onDismissRequest = { showNewDocMenu = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Notebook Studio") },
                                    leadingIcon = { Icon(Icons.AutoMirrored.Filled.MenuBook, contentDescription = null) },
                                    onClick = {
                                        showNewDocMenu = false
                                        onOpenNotebookStudio()
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Drawing Studio") },
                                    leadingIcon = { Icon(Icons.Default.Brush, contentDescription = null) },
                                    onClick = {
                                        showNewDocMenu = false
                                        onOpenDrawingStudio()
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Infinite Whiteboard") },
                                    leadingIcon = { Icon(Icons.Default.Draw, contentDescription = null) },
                                    onClick = {
                                        showNewDocMenu = false
                                        onOpenWhiteboard()
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Screen Annotation") },
                                    leadingIcon = { Icon(Icons.Default.Screenshot, contentDescription = null) },
                                    onClick = {
                                        showNewDocMenu = false
                                        onOpenScreenAnnotation()
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Import PDF") },
                                    leadingIcon = { Icon(Icons.Default.PictureAsPdf, contentDescription = null) },
                                    onClick = {
                                        showNewDocMenu = false
                                        onImportPdfFromHome()
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Annotate Screenshot") },
                                    leadingIcon = { Icon(Icons.Default.AddPhotoAlternate, contentDescription = null) },
                                    onClick = {
                                        showNewDocMenu = false
                                        onAnnotateScreenshot()
                                    }
                                )
                            }
                        }

                        IconButton(
                            onClick = onOpenFutureFeatures,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("home_future_hub_card")
                        ) {
                            Icon(
                                imageVector = Icons.Default.AutoAwesome,
                                contentDescription = "Cloud & Tools",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        IconButton(
                            onClick = onOpenPersonalize,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("home_personalize_card")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Tune,
                                contentDescription = "Settings",
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            // Four Equal-Importance Workspace Cards
            item(span = { GridItemSpan(maxLineSpan) }) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Workspaces",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    val cards = listOf(
                        WorkspaceCardSpec(
                            title = "Notebook Studio",
                            subtitle = "Pages, templates & PDFs",
                            imageRes = R.drawable.img_ws_notebook_1796977240611,
                            testTag = "home_notebook_studio_card",
                            onClick = onOpenNotebookStudio
                        ),
                        WorkspaceCardSpec(
                            title = "Drawing Studio",
                            subtitle = "Brushes, layers & export",
                            imageRes = R.drawable.img_ws_drawing_1796977245597,
                            testTag = "home_drawing_studio_card",
                            onClick = onOpenDrawingStudio
                        ),
                        WorkspaceCardSpec(
                            title = "Infinite Whiteboard",
                            subtitle = "Stickies, connectors & notes",
                            imageRes = R.drawable.img_ws_whiteboard_1796977242113,
                            testTag = "home_whiteboard_card",
                            onClick = onOpenWhiteboard
                        ),
                        WorkspaceCardSpec(
                            title = "Screen Annotation",
                            subtitle = if (isOverlayActive) "Overlay active • $captureCount captures" else "Floating ink & screenshots",
                            imageRes = R.drawable.img_ws_screen_1796977241197,
                            testTag = "home_screenshot_card",
                            onClick = onOpenScreenAnnotation
                        )
                    )
                    cards.chunked(workspaceCols).forEach { rowCards ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            rowCards.forEach { card ->
                                EqualWorkspaceCard(
                                    spec = card,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }

            if (autoSaveDraft != null) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    CompactDraftBanner(autoSaveDraft, onResumeDraft, onDiscardDraft)
                }
            }

            // Search, Sort, Grid/List & Folders Bar
            item(span = { GridItemSpan(maxLineSpan) }) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text("Search notebooks, drawings, boards & PDFs...") },
                            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                            trailingIcon = {
                                if (searchQuery.isNotEmpty()) {
                                    IconButton(onClick = { searchQuery = "" }) {
                                        Icon(Icons.Default.Close, contentDescription = "Clear search")
                                    }
                                }
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("home_search_input")
                        )
                        Box {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)),
                                modifier = Modifier
                                    .height(52.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { showSortMenu = true }
                                    .testTag("home_sort_button")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.Sort, contentDescription = "Sort", modifier = Modifier.size(18.dp))
                                    Text(sortOrder.label, style = MaterialTheme.typography.labelLarge)
                                }
                            }
                            DropdownMenu(expanded = showSortMenu, onDismissRequest = { showSortMenu = false }) {
                                DocumentSortOrder.entries.forEach { order ->
                                    DropdownMenuItem(
                                        text = { Text(order.label) },
                                        onClick = {
                                            sortOrder = order
                                            showSortMenu = false
                                        }
                                    )
                                }
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)),
                            modifier = Modifier
                                .size(52.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { onToggleGridView(!isGridView) }
                                .testTag("home_view_toggle")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (isGridView) Icons.AutoMirrored.Filled.ViewList else Icons.Default.GridView,
                                    contentDescription = if (isGridView) "Switch to list view" else "Switch to grid view"
                                )
                            }
                        }
                    }

                    // Folders bar
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FilterChip(
                            selected = selectedFolderId == null,
                            onClick = { selectedFolderId = null },
                            label = { Text("All Folders") }
                        )
                        folders.forEach { folder ->
                            FilterChip(
                                selected = selectedFolderId == folder.id,
                                onClick = {
                                    selectedFolderId = if (selectedFolderId == folder.id) null else folder.id
                                },
                                leadingIcon = { Icon(Icons.Default.Folder, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                label = { Text(folder.name) },
                                trailingIcon = {
                                    Row {
                                        IconButton(onClick = { renamingFolder = folder }, modifier = Modifier.size(20.dp)) {
                                            Icon(Icons.Default.Edit, contentDescription = "Rename folder", modifier = Modifier.size(13.dp))
                                        }
                                        IconButton(onClick = { pendingDeleteFolder = folder }, modifier = Modifier.size(20.dp)) {
                                            Icon(Icons.Default.DeleteOutline, contentDescription = "Delete folder", modifier = Modifier.size(14.dp))
                                        }
                                    }
                                }
                            )
                        }
                        OutlinedButton(
                            onClick = { showCreateFolderDialog = true },
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Default.CreateNewFolder, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Folder", style = MaterialTheme.typography.labelMedium)
                        }
                    }

                    // Document type filter chips
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        HomeFilterType.entries.forEach { filter ->
                            FilterChip(
                                selected = activeFilter == filter,
                                onClick = { activeFilter = filter },
                                label = { Text(filter.label) },
                                modifier = Modifier.testTag("home_filter_${filter.name.lowercase()}")
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Recent Documents",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${unifiedDocs.size} items",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (unifiedDocs.isEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    EmptyDocumentsState()
                }
            } else {
                items(unifiedDocs, key = { it.key }) { item ->
                    UnifiedDocumentCard(
                        item = item,
                        isGrid = isGridView,
                        onOpen = {
                            when (item.kind) {
                                DocKind.NOTEBOOK -> onOpenNotebook(item.rawId)
                                DocKind.DRAWING, DocKind.WHITEBOARD, DocKind.MARKUP -> onOpenSavedDrawing(item.rawId)
                                DocKind.PDF -> onOpenPdf(item.rawId)
                            }
                        },
                        onToggleFavorite = {
                            when (item.kind) {
                                DocKind.NOTEBOOK -> onToggleFavoriteNotebook(item.rawId)
                                DocKind.DRAWING, DocKind.WHITEBOARD, DocKind.MARKUP -> onToggleFavoriteSavedDrawing(item.rawId)
                                DocKind.PDF -> onToggleFavoritePdf(item.rawId)
                            }
                        },
                        onRename = { renamingItem = item },
                        onDuplicate = if (item.kind != DocKind.PDF) {
                            {
                                when (item.kind) {
                                    DocKind.NOTEBOOK -> onDuplicateNotebook(item.rawId)
                                    DocKind.DRAWING, DocKind.WHITEBOARD, DocKind.MARKUP -> onDuplicateSavedDrawing(item.rawId)
                                    DocKind.PDF -> Unit
                                }
                            }
                        } else null,
                        onMoveToFolder = { movingItem = item },
                        onDelete = { pendingDeleteItem = item }
                    )
                }
            }

            item(span = { GridItemSpan(maxLineSpan) }) {
                MinimalVersionFooter(onOpenAppUpdates = onOpenAppUpdates)
            }
        }
    }

    if (showCreateFolderDialog) {
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCreateFolderDialog = false },
            title = { Text("New Folder") },
            text = {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Folder name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val clean = name.trim()
                        if (clean.isNotEmpty()) onCreateFolder(clean, InkSwatchPalette[1].toArgb())
                        showCreateFolderDialog = false
                    }
                ) { Text("Create") }
            },
            dismissButton = {
                TextButton(onClick = { showCreateFolderDialog = false }) { Text("Cancel") }
            }
        )
    }

    renamingFolder?.let { folder ->
        var newName by remember(folder.id) { mutableStateOf(folder.name) }
        AlertDialog(
            onDismissRequest = { renamingFolder = null },
            title = { Text("Rename Folder") },
            text = {
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    label = { Text("Folder name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val clean = newName.trim()
                        if (clean.isNotEmpty()) onRenameFolder(folder.id, clean)
                        renamingFolder = null
                    }
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { renamingFolder = null }) { Text("Cancel") }
            }
        )
    }

    pendingDeleteFolder?.let { folder ->
        AlertDialog(
            onDismissRequest = { pendingDeleteFolder = null },
            title = { Text("Delete folder \"${folder.name}\"?") },
            text = { Text("Documents inside this folder will remain in All Folders and will not be deleted.") },
            confirmButton = {
                Button(
                    onClick = {
                        if (selectedFolderId == folder.id) selectedFolderId = null
                        onDeleteFolder(folder.id)
                        pendingDeleteFolder = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteFolder = null }) { Text("Cancel") }
            }
        )
    }

    renamingItem?.let { item ->
        var newTitle by remember(item.key) { mutableStateOf(item.title) }
        AlertDialog(
            onDismissRequest = { renamingItem = null },
            title = { Text("Rename ${item.kind.label}") },
            text = {
                OutlinedTextField(
                    value = newTitle,
                    onValueChange = { newTitle = it },
                    label = { Text("Title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val clean = newTitle.trim()
                        if (clean.isNotEmpty()) {
                            when (item.kind) {
                                DocKind.NOTEBOOK -> onRenameNotebook(item.rawId, clean, "General Notes", item.accentColorArgb ?: InkSwatchPalette[1].toArgb())
                                DocKind.DRAWING, DocKind.WHITEBOARD, DocKind.MARKUP -> onRenameSavedDrawing(item.rawId, clean)
                                DocKind.PDF -> onRenamePdf(item.rawId, clean)
                            }
                        }
                        renamingItem = null
                    }
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { renamingItem = null }) { Text("Cancel") }
            }
        )
    }

    movingItem?.let { item ->
        AlertDialog(
            onDismissRequest = { movingItem = null },
            title = { Text("Move \"${item.title}\"") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (item.folderId == null) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                when (item.kind) {
                                    DocKind.NOTEBOOK -> onMoveNotebookToFolder(item.rawId, null)
                                    DocKind.DRAWING, DocKind.WHITEBOARD, DocKind.MARKUP -> onMoveSavedDrawingToFolder(item.rawId, null)
                                    DocKind.PDF -> onMovePdfToFolder(item.rawId, null)
                                }
                                movingItem = null
                            }
                    ) {
                        Text("No Folder", modifier = Modifier.padding(12.dp))
                    }
                    folders.forEach { folder ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (item.folderId == folder.id) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    when (item.kind) {
                                        DocKind.NOTEBOOK -> onMoveNotebookToFolder(item.rawId, folder.id)
                                        DocKind.DRAWING, DocKind.WHITEBOARD, DocKind.MARKUP -> onMoveSavedDrawingToFolder(item.rawId, folder.id)
                                        DocKind.PDF -> onMovePdfToFolder(item.rawId, folder.id)
                                    }
                                    movingItem = null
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
                TextButton(onClick = { movingItem = null }) { Text("Cancel") }
            }
        )
    }

    pendingDeleteItem?.let { item ->
        AlertDialog(
            onDismissRequest = { pendingDeleteItem = null },
            title = { Text("Delete \"${item.title}\"?") },
            text = { Text("This action permanently deletes this ${item.kind.label.lowercase()} from your workspace.") },
            confirmButton = {
                Button(
                    onClick = {
                        when (item.kind) {
                            DocKind.NOTEBOOK -> onDeleteNotebook(item.rawId)
                            DocKind.DRAWING, DocKind.WHITEBOARD, DocKind.MARKUP -> onDeleteSavedDrawing(item.rawId)
                            DocKind.PDF -> onDeletePdf(item.rawId)
                        }
                        pendingDeleteItem = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteItem = null }) { Text("Cancel") }
            }
        )
    }
}

private data class WorkspaceCardSpec(
    val title: String,
    val subtitle: String,
    val imageRes: Int,
    val testTag: String,
    val onClick: () -> Unit,
)

@Composable
private fun EqualWorkspaceCard(
    spec: WorkspaceCardSpec,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
        shadowElevation = 2.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.28f)),
        modifier = modifier
            .height(172.dp)
            .clip(RoundedCornerShape(22.dp))
            .clickable(onClick = spec.onClick)
            .testTag(spec.testTag)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Image(
                painter = painterResource(id = spec.imageRes),
                contentDescription = spec.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(104.dp)
            )
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = spec.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = spec.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun UnifiedDocumentCard(
    item: UnifiedDocumentItem,
    isGrid: Boolean,
    onOpen: () -> Unit,
    onToggleFavorite: () -> Unit,
    onRename: () -> Unit,
    onDuplicate: (() -> Unit)?,
    onMoveToFolder: () -> Unit,
    onDelete: () -> Unit,
) {
    val thumbnailBitmap by produceState<ImageBitmap?>(initialValue = null, key1 = item.thumbnailPath) {
        value = withContext(Dispatchers.IO) {
            val path = item.thumbnailPath ?: return@withContext null
            val file = File(path)
            if (!file.exists()) return@withContext null
            BitmapFactory.decodeFile(file.absolutePath)?.asImageBitmap()
        }
    }
    val formattedDate = remember(item.updatedAt) {
        DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(item.updatedAt))
    }
    var menuExpanded by remember { mutableStateOf(false) }

    val kindIcon = when (item.kind) {
        DocKind.NOTEBOOK -> Icons.AutoMirrored.Filled.MenuBook
        DocKind.DRAWING -> Icons.Default.Brush
        DocKind.WHITEBOARD -> Icons.Default.Draw
        DocKind.MARKUP -> Icons.Default.Screenshot
        DocKind.PDF -> Icons.Default.PictureAsPdf
    }

    val cardTag = if (item.kind in listOf(DocKind.DRAWING, DocKind.WHITEBOARD, DocKind.MARKUP)) {
        "history_card_${item.rawId}"
    } else {
        "doc_card_${item.key}"
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onOpen)
            .testTag(cardTag)
    ) {
        if (isGrid) {
            Column {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(112.dp)
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                    contentAlignment = Alignment.Center
                ) {
                    val bmp = thumbnailBitmap
                    if (bmp != null) {
                        Image(
                            bitmap = bmp,
                            contentDescription = item.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Icon(
                            imageVector = kindIcon,
                            contentDescription = null,
                            tint = item.accentColorArgb?.let { Color(it) } ?: MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(34.dp)
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(8.dp)
                    ) {
                        Text(
                            text = item.kind.label,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
                Row(
                    modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = item.title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${item.subtitle} • $formattedDate",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(onClick = onToggleFavorite, modifier = Modifier.minimumInteractiveComponentSize()) {
                        Icon(
                            imageVector = if (item.isFavorite) Icons.Default.Star else Icons.Default.StarBorder,
                            contentDescription = "Favorite",
                            tint = if (item.isFavorite) Color(0xFFD99126) else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    DocumentMoreMenu(
                        expanded = menuExpanded,
                        onExpandChange = { menuExpanded = it },
                        onRename = onRename,
                        onDuplicate = onDuplicate,
                        onMoveToFolder = onMoveToFolder,
                        onDelete = onDelete
                    )
                }
            }
        } else {
            Row(
                modifier = Modifier.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 64.dp, height = 50.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                    contentAlignment = Alignment.Center
                ) {
                    val bmp = thumbnailBitmap
                    if (bmp != null) {
                        Image(
                            bitmap = bmp,
                            contentDescription = item.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Icon(
                            imageVector = kindIcon,
                            contentDescription = null,
                            tint = item.accentColorArgb?.let { Color(it) } ?: MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${item.kind.label} • ${item.subtitle} • $formattedDate",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(onClick = onToggleFavorite, modifier = Modifier.minimumInteractiveComponentSize()) {
                    Icon(
                        imageVector = if (item.isFavorite) Icons.Default.Star else Icons.Default.StarBorder,
                        contentDescription = "Favorite",
                        tint = if (item.isFavorite) Color(0xFFD99126) else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                DocumentMoreMenu(
                    expanded = menuExpanded,
                    onExpandChange = { menuExpanded = it },
                    onRename = onRename,
                    onDuplicate = onDuplicate,
                    onMoveToFolder = onMoveToFolder,
                    onDelete = onDelete
                )
            }
        }
    }
}

@Composable
private fun DocumentMoreMenu(
    expanded: Boolean,
    onExpandChange: (Boolean) -> Unit,
    onRename: () -> Unit,
    onDuplicate: (() -> Unit)?,
    onMoveToFolder: () -> Unit,
    onDelete: () -> Unit,
) {
    Box {
        IconButton(
            onClick = { onExpandChange(true) },
            modifier = Modifier.minimumInteractiveComponentSize()
        ) {
            Icon(Icons.Default.MoreVert, contentDescription = "Document actions")
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { onExpandChange(false) }) {
            DropdownMenuItem(
                text = { Text("Rename") },
                leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null) },
                onClick = {
                    onExpandChange(false)
                    onRename()
                }
            )
            if (onDuplicate != null) {
                DropdownMenuItem(
                    text = { Text("Duplicate") },
                    leadingIcon = { Icon(Icons.Default.ContentCopy, contentDescription = null) },
                    onClick = {
                        onExpandChange(false)
                        onDuplicate()
                    }
                )
            }
            DropdownMenuItem(
                text = { Text("Move to Folder") },
                leadingIcon = { Icon(Icons.Default.DriveFileMove, contentDescription = null) },
                onClick = {
                    onExpandChange(false)
                    onMoveToFolder()
                }
            )
            DropdownMenuItem(
                text = { Text("Delete", color = MaterialTheme.colorScheme.error) },
                leadingIcon = { Icon(Icons.Default.DeleteOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
                onClick = {
                    onExpandChange(false)
                    onDelete()
                }
            )
        }
    }
}

@Composable
private fun CompactDraftBanner(
    draft: WhiteboardDraftSummary,
    onResume: () -> Unit,
    onDiscard: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("resume_draft_card")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Restore,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Resume \"${draft.title}\"",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${draft.elementCount} items auto-saved",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            TextButton(
                onClick = onResume,
                modifier = Modifier.testTag("resume_draft_button")
            ) {
                Text("Resume", fontWeight = FontWeight.Bold)
            }
            IconButton(
                onClick = onDiscard,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("discard_draft_button")
            ) {
                Icon(Icons.Default.Close, contentDescription = "Discard draft", modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
private fun EmptyDocumentsState(modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Layers,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
            }
            Text(
                text = "Create a notebook, drawing, infinite whiteboard, or import a PDF to get started.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun MinimalVersionFooter(
    onOpenAppUpdates: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp, bottom = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        TextButton(
            onClick = onOpenAppUpdates,
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("home_updates_card")
        ) {
            Icon(
                imageVector = Icons.Default.SystemUpdate,
                contentDescription = null,
                modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = "ScreenInk v${BuildConfig.VERSION_NAME} • Check for Updates",
                style = MaterialTheme.typography.labelMedium
            )
        }
    }
}
