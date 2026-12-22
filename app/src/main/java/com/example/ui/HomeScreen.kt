package com.example.ui

import android.graphics.BitmapFactory
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.DriveFileMove
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Mouse
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Screenshot
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Web
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.R
import com.example.data.OfflineDocumentSearchEngine
import com.example.data.OfflineSearchHit
import com.example.data.local.PanDrawDatabase
import com.example.model.AppThemeMode
import com.example.model.CanvasWorkspaceMode
import com.example.model.DocumentSortOrder
import com.example.model.GitHubReleaseInfo
import com.example.model.HomeFilterType
import com.example.model.HomeTab
import com.example.model.HtmlDocumentSummary
import com.example.model.NotebookFolderSummary
import com.example.model.NotebookSummary
import com.example.model.PdfDocumentSummary
import com.example.model.SavedDrawingSummary
import com.example.model.WhiteboardDraftSummary
import com.example.ui.theme.InkSwatchPalette
import com.example.ui.theme.StudioSage
import com.example.ui.theme.TerracottaSecondary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File
import java.text.DateFormat
import java.util.Date
import kotlin.math.roundToInt

private data class NavTabMeta(
    val tab: HomeTab,
    val labelRes: Int,
    val shortLabel: String,
    val icon: ImageVector,
)

private val homeNavTabs = listOf(
    NavTabMeta(HomeTab.STUDIO, R.string.tab_studio, "Studio", Icons.Default.Home),
    NavTabMeta(HomeTab.NOTEBOOKS, R.string.tab_notebooks, "Notes", Icons.AutoMirrored.Filled.MenuBook),
    NavTabMeta(HomeTab.PDF_STUDIO, R.string.tab_pdf_studio, "PDF", Icons.Default.PictureAsPdf),
    NavTabMeta(HomeTab.HTML_STUDIO, R.string.tab_html_studio, "HTML", Icons.Default.Web),
)

private enum class DocKind(val label: String) {
    NOTEBOOK("NOTEBOOK"),
    DRAWING("DRAWING"),
    WHITEBOARD("BOARD"),
    MARKUP("MARKUP"),
    PDF("PDF"),
    HTML("HTML APP"),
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
    val progressFraction: Float? = null,
)

@Suppress("UNUSED_PARAMETER")
@Composable
fun HomeScreen(
    activeTab: HomeTab,
    themeMode: AppThemeMode,
    isOverlayActive: Boolean,
    drawingHistory: List<SavedDrawingSummary>,
    notebooks: List<NotebookSummary> = emptyList(),
    pdfDocuments: List<PdfDocumentSummary> = emptyList(),
    htmlDocuments: List<HtmlDocumentSummary> = emptyList(),
    folders: List<NotebookFolderSummary> = emptyList(),
    isGridView: Boolean = true,
    autoSaveDraft: WhiteboardDraftSummary?,
    captureCount: Int = 0,
    availableUpdate: GitHubReleaseInfo? = null,
    snackbarHostState: SnackbarHostState,
    onSelectTab: (HomeTab) -> Unit,
    onSelectThemeMode: (AppThemeMode) -> Unit,
    onToggleGridView: (Boolean) -> Unit = {},
    onToggleOverlay: (Boolean) -> Unit,
    onDismissUpdate: () -> Unit = {},
    onInstallUpdate: (GitHubReleaseInfo) -> Unit = {},
    onOpenCaptureVault: () -> Unit = {},
    onOpenPersonalize: () -> Unit = {},
    onOpenNotebookStudio: () -> Unit = { onSelectTab(HomeTab.NOTEBOOKS) },
    onOpenDrawingStudio: () -> Unit = {},
    onOpenWhiteboard: () -> Unit,
    onOpenScreenAnnotation: () -> Unit = {},
    onImportPdfFromHome: () -> Unit = { onSelectTab(HomeTab.PDF_STUDIO) },
    onOpenHtmlStudio: () -> Unit = { onSelectTab(HomeTab.HTML_STUDIO) },
    onOpenSscTutor: () -> Unit = {},
    onOpenBluetoothMouse: () -> Unit = {},
    onImportHtmlFromHome: () -> Unit = { onSelectTab(HomeTab.HTML_STUDIO) },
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
    onOpenHtml: (Long) -> Unit = {},
    onRenameHtml: (Long, String) -> Unit = { _, _ -> },
    onMoveHtmlToFolder: (Long, Long?) -> Unit = { _, _ -> },
    onToggleFavoriteHtml: (Long) -> Unit = {},
    onDeleteHtml: (Long) -> Unit = {},
    onCreateFolder: (String, Int) -> Unit = { _, _ -> },
    onRenameFolder: (Long, String) -> Unit = { _, _ -> },
    onDeleteFolder: (Long) -> Unit = {},
    pdfContent: @Composable () -> Unit,
    notebooksContent: @Composable () -> Unit,
    htmlContent: @Composable () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val isDark = when (themeMode) {
        AppThemeMode.DARK -> true
        AppThemeMode.LIGHT -> false
        AppThemeMode.SYSTEM -> isSystemInDarkTheme()
    }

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
                    FloatingObsidianDock(
                        activeTab = activeTab,
                        isDark = isDark,
                        onSelectTab = onSelectTab
                    )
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
                        Image(
                            painter = painterResource(id = R.drawable.ic_atelier_cobalt_icon_1797085915740),
                            contentDescription = "Atelier icon",
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(10.dp))
                        )
                        Spacer(Modifier.height(14.dp))
                        homeNavTabs.forEach { meta ->
                            val label = stringResource(meta.labelRes)
                            NavigationRailItem(
                                selected = activeTab == meta.tab,
                                onClick = { onSelectTab(meta.tab) },
                                icon = { Icon(imageVector = meta.icon, contentDescription = label) },
                                label = {
                                    Text(text = meta.shortLabel, maxLines = 1, overflow = TextOverflow.Ellipsis)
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
                                htmlDocuments = htmlDocuments,
                                folders = folders,
                                autoSaveDraft = autoSaveDraft,
                                captureCount = captureCount,
                                availableUpdate = availableUpdate,
                                onDismissUpdate = onDismissUpdate,
                                onInstallUpdate = onInstallUpdate,
                                onToggleGridView = onToggleGridView,
                                onOpenNotebookStudio = onOpenNotebookStudio,
                                onOpenDrawingStudio = onOpenDrawingStudio,
                                onOpenWhiteboard = onOpenWhiteboard,
                                onOpenScreenAnnotation = onOpenScreenAnnotation,
                                onImportPdfFromHome = onImportPdfFromHome,
                                onOpenPdfTab = { onSelectTab(HomeTab.PDF_STUDIO) },
                                onOpenHtmlStudio = onOpenHtmlStudio,
                                onOpenSscTutor = onOpenSscTutor,
                                onOpenBluetoothMouse = onOpenBluetoothMouse,
                                onImportHtmlFromHome = onImportHtmlFromHome,
                                onAnnotateScreenshot = onAnnotateScreenshot,
                                onOpenCaptureVault = onOpenCaptureVault,
                                onOpenPersonalize = onOpenPersonalize,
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
                                onOpenHtml = onOpenHtml,
                                onRenameHtml = onRenameHtml,
                                onMoveHtmlToFolder = onMoveHtmlToFolder,
                                onToggleFavoriteHtml = onToggleFavoriteHtml,
                                onDeleteHtml = onDeleteHtml,
                                onCreateFolder = onCreateFolder,
                                onRenameFolder = onRenameFolder,
                                onDeleteFolder = onDeleteFolder
                            )
                            HomeTab.PDF_STUDIO -> pdfContent()
                            HomeTab.NOTEBOOKS -> notebooksContent()
                            HomeTab.HTML_STUDIO -> htmlContent()
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FloatingObsidianDock(
    activeTab: HomeTab,
    isDark: Boolean,
    onSelectTab: (HomeTab) -> Unit,
) {
    val dockContainer = if (isDark) Color(0xFF181D27) else Color(0xFF141619)
    val dockBorder = if (isDark) Color(0xFF2D3546) else Color(0xFF2B2E36)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 18.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(30.dp),
            color = dockContainer,
            shadowElevation = 8.dp,
            border = BorderStroke(1.dp, dockBorder),
            modifier = Modifier.widthIn(max = 460.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                homeNavTabs.forEach { meta ->
                    val selected = activeTab == meta.tab
                    val label = stringResource(meta.labelRes)
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(24.dp))
                            .clickable { onSelectTab(meta.tab) }
                            .minimumInteractiveComponentSize()
                            .testTag("nav_tab_${meta.tab.name.lowercase()}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = meta.icon,
                                contentDescription = label,
                                tint = if (selected) MaterialTheme.colorScheme.onPrimary else Color(0xFF9EA4B0),
                                modifier = Modifier.size(19.dp)
                            )
                            if (selected) {
                                Spacer(Modifier.width(5.dp))
                                Text(
                                    text = meta.shortLabel,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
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
    htmlDocuments: List<HtmlDocumentSummary>,
    folders: List<NotebookFolderSummary>,
    autoSaveDraft: WhiteboardDraftSummary?,
    captureCount: Int,
    availableUpdate: GitHubReleaseInfo?,
    onDismissUpdate: () -> Unit,
    onInstallUpdate: (GitHubReleaseInfo) -> Unit,
    onToggleGridView: (Boolean) -> Unit,
    onOpenNotebookStudio: () -> Unit,
    onOpenDrawingStudio: () -> Unit,
    onOpenWhiteboard: () -> Unit,
    onOpenScreenAnnotation: () -> Unit,
    onImportPdfFromHome: () -> Unit,
    onOpenPdfTab: () -> Unit,
    onOpenHtmlStudio: () -> Unit,
    onOpenSscTutor: () -> Unit,
    onOpenBluetoothMouse: () -> Unit,
    onImportHtmlFromHome: () -> Unit,
    onAnnotateScreenshot: () -> Unit,
    onOpenCaptureVault: () -> Unit,
    onOpenPersonalize: () -> Unit,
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
    onOpenHtml: (Long) -> Unit,
    onRenameHtml: (Long, String) -> Unit,
    onMoveHtmlToFolder: (Long, Long?) -> Unit,
    onToggleFavoriteHtml: (Long) -> Unit,
    onDeleteHtml: (Long) -> Unit,
    onCreateFolder: (String, Int) -> Unit,
    onRenameFolder: (Long, String) -> Unit,
    onDeleteFolder: (Long) -> Unit,
) {
    var searchExpanded by rememberSaveable { mutableStateOf(false) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedFolderId by rememberSaveable { mutableStateOf<Long?>(null) }
    var activeFilter by rememberSaveable { mutableStateOf(HomeFilterType.ALL) }
    var sortOrder by rememberSaveable { mutableStateOf(DocumentSortOrder.DATE_DESC) }
    var showNewDocMenu by remember { mutableStateOf(false) }
    var showFolderMenu by remember { mutableStateOf(false) }
    var showSortMenu by remember { mutableStateOf(false) }
    var showCreateFolderDialog by remember { mutableStateOf(false) }
    var renamingFolder by remember { mutableStateOf<NotebookFolderSummary?>(null) }
    var pendingDeleteFolder by remember { mutableStateOf<NotebookFolderSummary?>(null) }

    var renamingItem by remember { mutableStateOf<UnifiedDocumentItem?>(null) }
    var movingItem by remember { mutableStateOf<UnifiedDocumentItem?>(null) }
    var pendingDeleteItem by remember { mutableStateOf<UnifiedDocumentItem?>(null) }

    val unifiedDocs = remember(
        notebooks, drawingHistory, pdfDocuments, htmlDocuments,
        searchQuery, selectedFolderId, activeFilter, sortOrder
    ) {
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
                val frac = if (pdf.pageCount > 0) ((pdf.lastOpenedPage + 1).toFloat() / pdf.pageCount.toFloat()).coerceIn(0f, 1f) else null
                add(
                    UnifiedDocumentItem(
                        key = "pdf_${pdf.id}",
                        rawId = pdf.id,
                        kind = DocKind.PDF,
                        title = pdf.title,
                        subtitle = "P.${pdf.lastOpenedPage + 1}/${pdf.pageCount}",
                        updatedAt = pdf.updatedAt,
                        folderId = pdf.folderId,
                        isFavorite = pdf.isFavorite,
                        progressFraction = frac
                    )
                )
            }
            htmlDocuments.forEach { html ->
                val pct = html.scrollPercent.roundToInt().coerceIn(0, 100)
                val sub = if (html.hasSavedState) "$pct% read • ${html.interactionCount} saves" else "HTML Runner"
                add(
                    UnifiedDocumentItem(
                        key = "html_${html.id}",
                        rawId = html.id,
                        kind = DocKind.HTML,
                        title = html.title,
                        subtitle = sub,
                        updatedAt = html.updatedAt,
                        folderId = html.folderId,
                        isFavorite = html.isFavorite,
                        progressFraction = (html.scrollPercent / 100f).coerceIn(0f, 1f)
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
                HomeFilterType.HTML -> item.kind == DocKind.HTML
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

    val context = LocalContext.current
    val db = remember(context) { PanDrawDatabase.getInstance(context) }
    val deepSearchHits by produceState<List<OfflineSearchHit>>(
        initialValue = emptyList(),
        key1 = searchQuery
    ) {
        val q = searchQuery.trim()
        if (q.length < 2) {
            value = emptyList()
            return@produceState
        }
        delay(180)
        value = runCatching {
            OfflineDocumentSearchEngine.searchAll(db, q)
                .filter { it.sourceType != "Version" }
                .take(8)
        }.getOrDefault(emptyList())
    }

    val openDoc: (UnifiedDocumentItem) -> Unit = { item ->
        when (item.kind) {
            DocKind.NOTEBOOK -> onOpenNotebook(item.rawId)
            DocKind.DRAWING, DocKind.WHITEBOARD, DocKind.MARKUP -> onOpenSavedDrawing(item.rawId)
            DocKind.PDF -> onOpenPdf(item.rawId)
            DocKind.HTML -> onOpenHtml(item.rawId)
        }
    }

    val openSearchHit: (OfflineSearchHit) -> Unit = { hit ->
        when (hit.sourceType) {
            "Notebook" -> onOpenNotebook(hit.primaryId)
            "Drawing" -> onOpenSavedDrawing(hit.primaryId)
            "PDF" -> onOpenPdf(hit.primaryId)
            "HTML" -> onOpenHtml(hit.primaryId)
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val width = maxWidth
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
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Architectural Masthead Header
            item(span = { GridItemSpan(maxLineSpan) }) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(11.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.ic_atelier_cobalt_icon_1797085915740),
                                contentDescription = "Atelier logo",
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(RoundedCornerShape(12.dp))
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = stringResource(R.string.app_name).uppercase(),
                                        style = MaterialTheme.typography.headlineMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Box(
                                        modifier = Modifier
                                            .size(7.dp)
                                            .clip(CircleShape)
                                            .background(TerracottaSecondary)
                                    )
                                    AnimatedVisibility(visible = isOverlayActive, enter = fadeIn(), exit = fadeOut()) {
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = StudioSage.copy(alpha = 0.18f)
                                        ) {
                                            Text(
                                                text = "LIVE",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = StudioSage,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }
                                Text(
                                    text = "STUDIO WORKSPACE • ${unifiedDocs.size} FILES",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            OutlinedIconBadgeButton(
                                icon = if (searchExpanded) Icons.Default.Close else Icons.Default.Search,
                                contentDescription = "Search workspace",
                                onClick = {
                                    searchExpanded = !searchExpanded
                                    if (!searchExpanded) searchQuery = ""
                                },
                                modifier = Modifier.testTag("home_search_toggle")
                            )
                            OutlinedIconBadgeButton(
                                icon = if (isGridView) Icons.AutoMirrored.Filled.ViewList else Icons.Default.GridView,
                                contentDescription = if (isGridView) "List view" else "Grid view",
                                onClick = { onToggleGridView(!isGridView) },
                                modifier = Modifier.testTag("home_view_toggle")
                            )
                            OutlinedIconBadgeButton(
                                icon = Icons.Default.Tune,
                                contentDescription = "Settings",
                                onClick = onOpenPersonalize,
                                modifier = Modifier.testTag("home_personalize_card")
                            )
                            Box {
                                Button(
                                    onClick = { showNewDocMenu = true },
                                    shape = RoundedCornerShape(14.dp),
                                    contentPadding = PaddingValues(horizontal = 13.dp, vertical = 10.dp),
                                    modifier = Modifier
                                        .height(42.dp)
                                        .testTag("home_new_document_button")
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("New", fontWeight = FontWeight.Bold)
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
                                    HorizontalDivider()
                                    DropdownMenuItem(
                                        text = { Text("Import PDF") },
                                        leadingIcon = { Icon(Icons.Default.PictureAsPdf, contentDescription = null) },
                                        onClick = {
                                            showNewDocMenu = false
                                            onImportPdfFromHome()
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Open HTML File") },
                                        leadingIcon = { Icon(Icons.Default.Web, contentDescription = null) },
                                        onClick = {
                                            showNewDocMenu = false
                                            onImportHtmlFromHome()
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
                                    DropdownMenuItem(
                                        text = { Text("Capture Vault ($captureCount)") },
                                        leadingIcon = { Icon(Icons.Default.PhotoLibrary, contentDescription = null) },
                                        onClick = {
                                            showNewDocMenu = false
                                            onOpenCaptureVault()
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Wireless BT Mouse") },
                                        leadingIcon = { Icon(Icons.Default.Mouse, contentDescription = null) },
                                        onClick = {
                                            showNewDocMenu = false
                                            onOpenBluetoothMouse()
                                        }
                                    )
                                }
                            }
                        }
                    }

                    AnimatedVisibility(
                        visible = searchExpanded,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut()
                    ) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text("Search notebooks, drawings, PDFs & HTML apps...") },
                            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                            trailingIcon = {
                                if (searchQuery.isNotEmpty()) {
                                    IconButton(onClick = { searchQuery = "" }) {
                                        Icon(Icons.Default.Close, contentDescription = "Clear search")
                                    }
                                }
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("home_search_input")
                        )
                    }
                }
            }

            // GitHub Auto-Update Banner
            if (availableUpdate != null) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    GitHubUpdateBanner(
                        release = availableUpdate,
                        onInstall = { onInstallUpdate(availableUpdate) },
                        onDismiss = onDismissUpdate
                    )
                }
            }

            // Resume Draft or Continue Spotlight
            val latestDoc = unifiedDocs.firstOrNull()
            if (autoSaveDraft != null) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    CompactDraftBanner(autoSaveDraft, onResumeDraft, onDiscardDraft)
                }
            } else if (latestDoc != null && searchQuery.isBlank() && activeFilter == HomeFilterType.ALL && selectedFolderId == null) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    ContinueSpotlightCard(
                        item = latestDoc,
                        onOpen = { openDoc(latestDoc) }
                    )
                }
            }

            // Architectural Hero Launchpad Banner + Asymmetric Studio Bento
            item(span = { GridItemSpan(maxLineSpan) }) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    HeroStudioLaunchpad(
                        onOpenNotebookStudio = onOpenNotebookStudio,
                        onOpenDrawingStudio = onOpenDrawingStudio
                    )

                    // Asymmetric 2-Column Bento: Infinite Whiteboard + Screen Annotation/Capture Vault
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        InfiniteWhiteboardBentoTile(
                            onClick = onOpenWhiteboard,
                            modifier = Modifier
                                .weight(1f)
                                .height(166.dp)
                                .testTag("home_whiteboard_card")
                        )
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .height(166.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            ScreenAnnotationCompactTile(
                                isOverlayActive = isOverlayActive,
                                onClick = onOpenScreenAnnotation,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                                    .testTag("home_screenshot_card")
                            )
                            QuickSnapVaultTile(
                                captureCount = captureCount,
                                onAnnotateScreenshot = onAnnotateScreenshot,
                                onOpenVault = onOpenCaptureVault,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                            )
                        }
                    }

                    // Native SSC + Computer AI Tutor Hero Card (No HTML / WebView needed!)
                    Surface(
                        onClick = onOpenSscTutor,
                        shape = RoundedCornerShape(22.dp),
                        color = Color.Transparent,
                        shadowElevation = 6.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("home_ssc_native_tutor_card")
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    Brush.linearGradient(
                                        colors = listOf(
                                            Color(0xFF1E3A8A),
                                            Color(0xFF2563EB),
                                            Color(0xFF0D9488)
                                        )
                                    )
                                )
                                .padding(horizontal = 16.dp, vertical = 16.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(RoundedCornerShape(15.dp))
                                        .background(Color.White.copy(alpha = 0.2f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.AutoAwesome,
                                        contentDescription = "SSC Computer AI Tutor",
                                        tint = Color.White,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = "SSC + Computer AI Tutor",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = Color.White
                                        )
                                        Surface(
                                            shape = CircleShape,
                                            color = Color.White.copy(alpha = 0.22f)
                                        ) {
                                            Text(
                                                text = "HI+EN",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = Color.White,
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        text = "11,121 Qs • 19 Subjects • NTPC CA 2026 • AI Plan",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color.White.copy(alpha = 0.88f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(Color.White.copy(alpha = 0.18f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                        contentDescription = "Open native SSC tutor",
                                        tint = Color.White
                                    )
                                }
                            }
                        }
                    }

                    // Wireless Bluetooth HID Mouse & Trackpad Hero Card
                    Surface(
                        onClick = onOpenBluetoothMouse,
                        shape = RoundedCornerShape(22.dp),
                        color = Color.Transparent,
                        shadowElevation = 5.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("home_bt_mouse_card")
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    Brush.linearGradient(
                                        colors = listOf(
                                            Color(0xFF0F172A),
                                            Color(0xFF1E293B),
                                            Color(0xFF0F766E)
                                        )
                                    )
                                )
                                .padding(horizontal = 16.dp, vertical = 14.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(46.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(Color.White.copy(alpha = 0.16f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Mouse,
                                        contentDescription = "Wireless Bluetooth Mouse",
                                        tint = Color(0xFF5EEAD4),
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = "Wireless BT Mouse",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = Color.White
                                        )
                                        Surface(
                                            shape = CircleShape,
                                            color = Color(0xFF5EEAD4).copy(alpha = 0.22f)
                                        ) {
                                            Text(
                                                text = "BT HID",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = Color(0xFF99F6E4),
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        text = "Use phone as wireless mouse & remote on your tablet",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color.White.copy(alpha = 0.85f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(Color.White.copy(alpha = 0.14f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                        contentDescription = "Open Bluetooth mouse",
                                        tint = Color.White
                                    )
                                }
                            }
                        }
                    }

                    // Illustrated Reader & Interactive HTML Cards
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        IllustratedFeatureCard(
                            imageRes = R.drawable.img_pdf_editorial_art_1797085917888,
                            badge = if (pdfDocuments.isEmpty()) "READER" else "${pdfDocuments.size} PDFS",
                            title = "PDF Reader & Editor",
                            subtitle = "Continuous, Sepia & markups",
                            badgeColor = TerracottaSecondary,
                            onClick = if (pdfDocuments.isEmpty()) onImportPdfFromHome else onOpenPdfTab,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("home_pdf_quick_card")
                        )
                        IllustratedFeatureCard(
                            imageRes = R.drawable.img_html_code_art_1797085917479,
                            badge = if (htmlDocuments.isEmpty()) "RUNNER" else "${htmlDocuments.size} APPS",
                            title = "Interactive HTML",
                            subtitle = "Save scroll, forms & state",
                            badgeColor = StudioSage,
                            onClick = onOpenHtmlStudio,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("home_html_quick_card")
                        )
                    }
                }
            }

            // Library Section Header + Folder & Sort Controls
            item(span = { GridItemSpan(maxLineSpan) }) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(width = 4.dp, height = 18.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary)
                            )
                            Text(
                                text = "Recent & Library",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box {
                                val selectedFolderName = folders.firstOrNull { it.id == selectedFolderId }?.name ?: "All Folders"
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (selectedFolderId != null) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { showFolderMenu = true }
                                        .testTag("home_folder_dropdown")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Icon(Icons.Default.Folder, contentDescription = null, modifier = Modifier.size(14.dp))
                                        Text(
                                            text = selectedFolderName,
                                            style = MaterialTheme.typography.labelMedium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.widthIn(max = 105.dp)
                                        )
                                        Icon(Icons.Default.KeyboardArrowDown, contentDescription = null, modifier = Modifier.size(15.dp))
                                    }
                                }
                                DropdownMenu(expanded = showFolderMenu, onDismissRequest = { showFolderMenu = false }) {
                                    DropdownMenuItem(
                                        text = { Text("All Folders") },
                                        onClick = {
                                            selectedFolderId = null
                                            showFolderMenu = false
                                        }
                                    )
                                    folders.forEach { folder ->
                                        DropdownMenuItem(
                                            text = { Text(folder.name) },
                                            leadingIcon = { Icon(Icons.Default.Folder, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                            trailingIcon = {
                                                Row {
                                                    IconButton(onClick = {
                                                        showFolderMenu = false
                                                        renamingFolder = folder
                                                    }, modifier = Modifier.size(28.dp)) {
                                                        Icon(Icons.Default.Edit, contentDescription = "Rename", modifier = Modifier.size(15.dp))
                                                    }
                                                    IconButton(onClick = {
                                                        showFolderMenu = false
                                                        pendingDeleteFolder = folder
                                                    }, modifier = Modifier.size(28.dp)) {
                                                        Icon(Icons.Default.DeleteOutline, contentDescription = "Delete", modifier = Modifier.size(15.dp))
                                                    }
                                                }
                                            },
                                            onClick = {
                                                selectedFolderId = folder.id
                                                showFolderMenu = false
                                            }
                                        )
                                    }
                                    HorizontalDivider()
                                    DropdownMenuItem(
                                        text = { Text("New Folder...") },
                                        leadingIcon = { Icon(Icons.Default.CreateNewFolder, contentDescription = null) },
                                        onClick = {
                                            showFolderMenu = false
                                            showCreateFolderDialog = true
                                        }
                                    )
                                }
                            }

                            Box {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { showSortMenu = true }
                                        .testTag("home_sort_button")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(Icons.AutoMirrored.Filled.Sort, contentDescription = "Sort", modifier = Modifier.size(14.dp))
                                        Text(sortOrder.label, style = MaterialTheme.typography.labelMedium)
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
                        }
                    }

                    // Architectural Tab Strip
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        HomeFilterType.entries.forEach { filter ->
                            val selected = activeFilter == filter
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (selected) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.surface,
                                border = BorderStroke(
                                    width = 1.dp,
                                    color = if (selected) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
                                ),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { activeFilter = filter }
                                    .testTag("home_filter_${filter.name.lowercase()}")
                            ) {
                                Text(
                                    text = filter.label,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (selected) MaterialTheme.colorScheme.background else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 13.dp, vertical = 7.dp)
                                )
                            }
                        }
                    }
                }
            }

            if (searchQuery.trim().length >= 2 && deepSearchHits.isNotEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("home_deep_search_results")
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Search,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "Deep Content Matches (${deepSearchHits.size})",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            deepSearchHits.forEach { hit ->
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable { openSearchHit(hit) }
                                        .testTag("deep_search_hit_${hit.sourceType.lowercase()}_${hit.primaryId}")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = MaterialTheme.colorScheme.primaryContainer
                                        ) {
                                            Text(
                                                text = hit.sourceType,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                            )
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = hit.title,
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = hit.snippet.replace('\n', ' '),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                            contentDescription = "Open matched document",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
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
                        onOpen = { openDoc(item) },
                        onToggleFavorite = {
                            when (item.kind) {
                                DocKind.NOTEBOOK -> onToggleFavoriteNotebook(item.rawId)
                                DocKind.DRAWING, DocKind.WHITEBOARD, DocKind.MARKUP -> onToggleFavoriteSavedDrawing(item.rawId)
                                DocKind.PDF -> onToggleFavoritePdf(item.rawId)
                                DocKind.HTML -> onToggleFavoriteHtml(item.rawId)
                            }
                        },
                        onRename = { renamingItem = item },
                        onDuplicate = if (item.kind != DocKind.PDF && item.kind != DocKind.HTML) {
                            {
                                when (item.kind) {
                                    DocKind.NOTEBOOK -> onDuplicateNotebook(item.rawId)
                                    DocKind.DRAWING, DocKind.WHITEBOARD, DocKind.MARKUP -> onDuplicateSavedDrawing(item.rawId)
                                    else -> Unit
                                }
                            }
                        } else null,
                        onMoveToFolder = { movingItem = item },
                        onDelete = { pendingDeleteItem = item }
                    )
                }
            }

            item(span = { GridItemSpan(maxLineSpan) }) {
                MinimalVersionFooter()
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
                                DocKind.HTML -> onRenameHtml(item.rawId, clean)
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
                                    DocKind.HTML -> onMoveHtmlToFolder(item.rawId, null)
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
                                        DocKind.HTML -> onMoveHtmlToFolder(item.rawId, folder.id)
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
                            DocKind.HTML -> onDeleteHtml(item.rawId)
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

@Composable
private fun OutlinedIconBadgeButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
        modifier = modifier
            .size(42.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .minimumInteractiveComponentSize()
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                modifier = Modifier.size(19.dp)
            )
        }
    }
}

@Composable
private fun HeroStudioLaunchpad(
    onOpenNotebookStudio: () -> Unit,
    onOpenDrawingStudio: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(26.dp),
        shadowElevation = 4.dp,
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
        modifier = Modifier
            .fillMaxWidth()
            .height(176.dp)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Image(
                painter = painterResource(id = R.drawable.img_studio_hero_banner_1797085917209),
                contentDescription = "Atelier creative desk",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.horizontalGradient(
                            0.0f to Color(0xEB0E1117),
                            0.58f to Color(0xCC121722),
                            1.0f to Color(0x66121722)
                        )
                    )
            )
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(18.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = TerracottaSecondary
                ) {
                    Text(
                        text = "ATELIER STUDIO 2.0",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Write, Sketch & Annotate",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    Text(
                        text = "Notebooks, multi-layer art, PDF & interactive HTML",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.82f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(onClick = onOpenNotebookStudio)
                            .testTag("home_notebook_studio_card")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 13.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.AutoMirrored.Filled.MenuBook, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                            Text(
                                text = "Notebooks",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color.White.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.35f)),
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(onClick = onOpenDrawingStudio)
                            .testTag("home_drawing_studio_card")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 13.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Default.Brush, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                            Text(
                                text = "Draw Studio",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun InfiniteWhiteboardBentoTile(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val dotColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
    val accent = MaterialTheme.colorScheme.primary
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
        modifier = modifier
            .clip(RoundedCornerShape(22.dp))
            .clickable(onClick = onClick)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val step = 22.dp.toPx()
                var x = step
                while (x < size.width) {
                    var y = step
                    while (y < size.height) {
                        drawCircle(color = dotColor, radius = 1.6.dp.toPx(), center = Offset(x, y))
                        y += step
                    }
                    x += step
                }
                drawLine(
                    color = accent.copy(alpha = 0.25f),
                    start = Offset(size.width * 0.55f, size.height * 0.24f),
                    end = Offset(size.width * 0.85f, size.height * 0.44f),
                    strokeWidth = 2.dp.toPx()
                )
                drawCircle(color = accent.copy(alpha = 0.35f), radius = 6.dp.toPx(), center = Offset(size.width * 0.55f, size.height * 0.24f))
                drawCircle(color = TerracottaSecondary.copy(alpha = 0.45f), radius = 5.dp.toPx(), center = Offset(size.width * 0.85f, size.height * 0.44f))
            }
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(14.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Draw,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(21.dp)
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        text = "Infinite\nWhiteboard",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Stickies, shapes & pan",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun ScreenAnnotationCompactTile(
    isOverlayActive: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = if (isOverlayActive) StudioSage.copy(alpha = 0.14f) else MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
        border = BorderStroke(
            width = 1.dp,
            color = if (isOverlayActive) StudioSage.copy(alpha = 0.5f) else TerracottaSecondary.copy(alpha = 0.35f)
        ),
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (isOverlayActive) StudioSage else TerracottaSecondary),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.Screenshot, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Screen Ink",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
                Text(
                    text = if (isOverlayActive) "Overlay Live" else "Float toolbar",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun QuickSnapVaultTile(
    captureCount: Int,
    onAnnotateScreenshot: () -> Unit,
    onOpenVault: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = if (captureCount > 0) onOpenVault else onAnnotateScreenshot)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.PhotoLibrary,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Snaps & Vault",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
                Text(
                    text = if (captureCount > 0) "$captureCount saved captures" else "Mark up photo",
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
private fun IllustratedFeatureCard(
    imageRes: Int,
    badge: String,
    title: String,
    subtitle: String,
    badgeColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(82.dp)
            ) {
                Image(
                    painter = painterResource(id = imageRes),
                    contentDescription = title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Surface(
                    shape = RoundedCornerShape(7.dp),
                    color = badgeColor,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp)
                ) {
                    Text(
                        text = badge,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                    )
                }
            }
            Column(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Text(
                    text = subtitle,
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
private fun GitHubUpdateBanner(
    release: GitHubReleaseInfo,
    onInstall: () -> Unit,
    onDismiss: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.8f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("home_github_update_banner")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(MaterialTheme.colorScheme.primary),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.SystemUpdate, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Update Available • ${release.tagName}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = release.releaseName.ifBlank { "New GitHub build ready to install" },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            TextButton(onClick = onDismiss) { Text("Later") }
            Button(
                onClick = onInstall,
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                modifier = Modifier.testTag("home_install_update_button")
            ) {
                Text("Update", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun ContinueSpotlightCard(
    item: UnifiedDocumentItem,
    onOpen: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onOpen)
            .testTag("home_continue_spotlight")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.Restore, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    text = "CONTINUE • ${item.kind.label}",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = item.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
            Button(onClick = onOpen, shape = RoundedCornerShape(10.dp)) {
                Text("Resume")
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
        DocKind.HTML -> Icons.Default.Web
    }
    val accentTint = when (item.kind) {
        DocKind.NOTEBOOK -> item.accentColorArgb?.let { Color(it) } ?: MaterialTheme.colorScheme.primary
        DocKind.PDF -> TerracottaSecondary
        DocKind.HTML -> StudioSage
        else -> MaterialTheme.colorScheme.primary
    }

    val cardTag = if (item.kind in listOf(DocKind.DRAWING, DocKind.WHITEBOARD, DocKind.MARKUP)) {
        "history_card_${item.rawId}"
    } else {
        "doc_card_${item.key}"
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.42f)),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onOpen)
            .testTag(cardTag)
    ) {
        if (isGrid) {
            Column {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(102.dp)
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)),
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
                            tint = accentTint,
                            modifier = Modifier.size(34.dp)
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(7.dp),
                        color = accentTint,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(8.dp)
                    ) {
                        Text(
                            text = item.kind.label,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                        )
                    }
                }
                if (item.progressFraction != null) {
                    LinearProgressIndicator(
                        progress = { item.progressFraction },
                        color = accentTint,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp)
                    )
                }
                Row(
                    modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = item.title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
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
                            tint = if (item.isFavorite) Color(0xFFD98A1A) else MaterialTheme.colorScheme.onSurfaceVariant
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
                        .size(width = 60.dp, height = 48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(accentTint.copy(alpha = 0.14f)),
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
                            tint = accentTint,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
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
                        tint = if (item.isFavorite) Color(0xFFD98A1A) else MaterialTheme.colorScheme.onSurfaceVariant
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
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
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
            Button(
                onClick = onResume,
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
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
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Layers,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(21.dp)
                )
            }
            Text(
                text = "Tap New or pick any studio above to create a notebook, sketch, whiteboard, PDF, or HTML app.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun MinimalVersionFooter() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp, bottom = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = "ATELIER 2.0 • v${BuildConfig.VERSION_NAME} (b${BuildConfig.CI_BUILD_NUMBER})",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
