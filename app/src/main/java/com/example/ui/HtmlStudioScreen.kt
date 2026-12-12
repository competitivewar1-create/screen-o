package com.example.ui

import android.annotation.SuppressLint
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DriveFileMove
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.NoteAlt
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.Web
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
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
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.model.HtmlDocumentSummary
import com.example.model.HtmlReaderTheme
import com.example.model.NotebookFolderSummary
import com.example.util.HtmlStarterTemplate
import com.example.viewmodel.HtmlStudioViewModel
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.text.DateFormat
import java.util.Date
import kotlin.math.roundToInt

@Composable
fun HtmlLibraryTab(
    documents: List<HtmlDocumentSummary>,
    isImporting: Boolean,
    folders: List<NotebookFolderSummary> = emptyList(),
    onImportHtml: () -> Unit,
    onCreateFromTemplate: (String, HtmlStarterTemplate) -> Unit,
    onCreateFromRawHtml: (String, String) -> Unit,
    onOpenHtml: (Long) -> Unit,
    onRenameHtml: (Long, String) -> Unit,
    onMoveHtmlToFolder: (Long, Long?) -> Unit,
    onToggleFavoriteHtml: (Long) -> Unit,
    onDeleteHtml: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    var showCreateDialog by remember { mutableStateOf(false) }
    var renamingDoc by remember { mutableStateOf<HtmlDocumentSummary?>(null) }
    var movingDoc by remember { mutableStateOf<HtmlDocumentSummary?>(null) }
    var pendingDeleteDoc by remember { mutableStateOf<HtmlDocumentSummary?>(null) }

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
                        text = stringResource(R.string.tab_html_studio),
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Open & run interactive .html files with automatic scroll, form & localStorage state saving",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.width(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedButton(
                        onClick = { showCreateDialog = true },
                        modifier = Modifier.testTag("create_html_button")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Create")
                    }
                    Button(
                        onClick = onImportHtml,
                        enabled = !isImporting,
                        modifier = Modifier.testTag("import_html_button")
                    ) {
                        if (isImporting) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Default.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.html_import_button))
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
                                .size(64.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Web,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(34.dp)
                            )
                        }
                        Spacer(Modifier.height(14.dp))
                        Text(
                            text = stringResource(R.string.html_empty_title),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = stringResource(R.string.html_empty_desc),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.widthIn(max = 440.dp)
                        )
                        Spacer(Modifier.height(20.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(onClick = onImportHtml) {
                                Icon(Icons.Default.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Open .html File")
                            }
                            OutlinedButton(onClick = { showCreateDialog = true }) {
                                Icon(Icons.Default.Code, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Starter Template")
                            }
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
                        HtmlDocumentCard(
                            doc = doc,
                            onOpen = { onOpenHtml(doc.id) },
                            onToggleFavorite = { onToggleFavoriteHtml(doc.id) },
                            onRename = { renamingDoc = doc },
                            onMoveToFolder = { movingDoc = doc },
                            onDelete = { pendingDeleteDoc = doc }
                        )
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        var titleInput by remember { mutableStateOf("") }
        var selectedTemplate by remember { mutableStateOf(HtmlStarterTemplate.STUDY_TRACKER) }
        var customMode by remember { mutableStateOf(false) }
        var rawHtmlInput by remember { mutableStateOf("<!DOCTYPE html>\n<html>\n<body>\n  <h2>My HTML App</h2>\n</body>\n</html>") }
        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            title = { Text("New HTML Workspace") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = titleInput,
                        onValueChange = { titleInput = it },
                        label = { Text("Title") },
                        placeholder = { Text(selectedTemplate.title) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = !customMode,
                            onClick = { customMode = false },
                            label = { Text("Templates") }
                        )
                        FilterChip(
                            selected = customMode,
                            onClick = { customMode = true },
                            label = { Text("Paste HTML") }
                        )
                    }
                    if (!customMode) {
                        HtmlStarterTemplate.entries.forEach { tpl ->
                            val selected = selectedTemplate == tpl
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                border = BorderStroke(
                                    width = if (selected) 1.5.dp else 1.dp,
                                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { selectedTemplate = tpl }
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text(tpl.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text(tpl.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    } else {
                        OutlinedTextField(
                            value = rawHtmlInput,
                            onValueChange = { rawHtmlInput = it },
                            label = { Text("HTML Source") },
                            minLines = 5,
                            maxLines = 9,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showCreateDialog = false
                        val finalTitle = titleInput.trim()
                        if (customMode) {
                            onCreateFromRawHtml(finalTitle.ifBlank { "Custom HTML" }, rawHtmlInput)
                        } else {
                            onCreateFromTemplate(finalTitle.ifBlank { selectedTemplate.title }, selectedTemplate)
                        }
                    }
                ) { Text("Create & Open") }
            },
            dismissButton = {
                TextButton(onClick = { showCreateDialog = false }) { Text("Cancel") }
            }
        )
    }

    renamingDoc?.let { doc ->
        var newTitle by remember(doc.id) { mutableStateOf(doc.title) }
        AlertDialog(
            onDismissRequest = { renamingDoc = null },
            title = { Text("Rename HTML App") },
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
                        if (clean.isNotEmpty()) onRenameHtml(doc.id, clean)
                        renamingDoc = null
                    }
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { renamingDoc = null }) { Text("Cancel") }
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
                                onMoveHtmlToFolder(doc.id, null)
                                movingDoc = null
                            }
                    ) { Text("No Folder", modifier = Modifier.padding(12.dp)) }
                    folders.forEach { folder ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (doc.folderId == folder.id) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    onMoveHtmlToFolder(doc.id, folder.id)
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
                TextButton(onClick = { movingDoc = null }) { Text("Cancel") }
            }
        )
    }

    pendingDeleteDoc?.let { doc ->
        AlertDialog(
            onDismissRequest = { pendingDeleteDoc = null },
            title = { Text("Delete \"${doc.title}\"?") },
            text = { Text("Removes this HTML document and all its saved progress from Atelier.") },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteHtml(doc.id)
                        pendingDeleteDoc = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteDoc = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun HtmlDocumentCard(
    doc: HtmlDocumentSummary,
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
    val progressFrac = (doc.scrollPercent / 100f).coerceIn(0f, 1f)

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .clickable(onClick = onOpen)
            .testTag("html_card_${doc.id}")
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Web,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(24.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = doc.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${doc.scrollPercent.roundToInt()}% read • ${doc.interactionCount} actions • $dateStr",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(onClick = onToggleFavorite, modifier = Modifier.minimumInteractiveComponentSize()) {
                    Icon(
                        imageVector = if (doc.isFavorite) Icons.Default.Star else Icons.Default.StarBorder,
                        contentDescription = "Favorite HTML",
                        tint = if (doc.isFavorite) Color(0xFFD99126) else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Box {
                    IconButton(onClick = { menuExpanded = true }, modifier = Modifier.minimumInteractiveComponentSize()) {
                        Icon(Icons.Default.MoreVert, contentDescription = "HTML actions")
                    }
                    DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                        DropdownMenuItem(
                            text = { Text("Rename") },
                            leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null) },
                            onClick = { menuExpanded = false; onRename() }
                        )
                        DropdownMenuItem(
                            text = { Text("Move to Folder") },
                            leadingIcon = { Icon(Icons.Default.DriveFileMove, contentDescription = null) },
                            onClick = { menuExpanded = false; onMoveToFolder() }
                        )
                        DropdownMenuItem(
                            text = { Text("Delete", color = MaterialTheme.colorScheme.error) },
                            leadingIcon = { Icon(Icons.Default.DeleteOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
                            onClick = { menuExpanded = false; onDelete() }
                        )
                    }
                }
            }
            LinearProgressIndicator(
                progress = { progressFrac },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp)
                    .clip(CircleShape)
            )
        }
    }
}

private class AtelierHtmlBridge(
    private val onStateUpdate: (scrollY: Int, scrollPercent: Float, localStorageJson: String, domStateJson: String, delta: Int) -> Unit,
) {
    @JavascriptInterface
    fun postProgress(
        scrollY: Int,
        scrollPercent: Float,
        localStorageJson: String,
        domStateJson: String,
        interactionDelta: Int,
    ) {
        onStateUpdate(scrollY, scrollPercent, localStorageJson, domStateJson, interactionDelta)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun HtmlViewerScreen(
    viewModel: HtmlStudioViewModel,
    snackbarHostState: SnackbarHostState,
    onNavigateBack: () -> Unit,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var showBookmarksSheet by remember { mutableStateOf(false) }
    var showSourceDialog by remember { mutableStateOf(false) }
    var showResetDialog by remember { mutableStateOf(false) }
    var showMoreMenu by remember { mutableStateOf(false) }
    var showFindBar by remember { mutableStateOf(false) }
    var findQuery by remember { mutableStateOf("") }

    BackHandler {
        when {
            showFindBar -> {
                showFindBar = false
                webViewRef?.clearMatches()
            }
            showBookmarksSheet -> showBookmarksSheet = false
            showSourceDialog -> showSourceDialog = false
            showResetDialog -> showResetDialog = false
            else -> {
                viewModel.persistCurrentHtml()
                onNavigateBack()
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            viewModel.persistCurrentHtml()
        }
    }

    LaunchedEffect(uiState.zoomPercent, webViewRef) {
        webViewRef?.settings?.textZoom = uiState.zoomPercent
    }

    LaunchedEffect(uiState.readerTheme, webViewRef) {
        webViewRef?.evaluateJavascript(buildThemeInjectJs(uiState.readerTheme), null)
    }

    val bridge = remember(viewModel) {
        AtelierHtmlBridge { scrollY, scrollPct, lsJson, domJson, delta ->
            viewModel.updateProgressSnapshot(
                scrollY = scrollY,
                scrollPercent = scrollPct,
                localStorageJson = lsJson,
                domStateJson = domJson,
                interactionDelta = delta,
                persistImmediately = delta > 0
            )
        }
    }

    Scaffold(
        containerColor = when (uiState.readerTheme) {
            HtmlReaderTheme.DAY -> MaterialTheme.colorScheme.background
            HtmlReaderTheme.SEPIA -> Color(0xFFF4ECD8)
            HtmlReaderTheme.NIGHT -> Color(0xFF141418)
        },
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            Column {
                TopAppBar(
                    title = {
                        Column {
                            Text(
                                text = uiState.title,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "${uiState.scrollPercent.roundToInt()}% • ${uiState.interactionCount} saved actions",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (uiState.lastSavedAt != null) {
                                    Icon(
                                        imageVector = Icons.Default.CheckCircle,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(12.dp)
                                    )
                                }
                            }
                        }
                    },
                    navigationIcon = {
                        IconButton(
                            onClick = {
                                viewModel.persistCurrentHtml()
                                onNavigateBack()
                            },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("html_back_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                        }
                    },
                    actions = {
                        IconButton(onClick = { showFindBar = !showFindBar }) {
                            Icon(Icons.Default.Search, contentDescription = "Find in HTML")
                        }
                        IconButton(
                            onClick = {
                                viewModel.addBookmark()
                                scope.launch { snackbarHostState.showSnackbar("Progress spot bookmarked") }
                            },
                            modifier = Modifier.testTag("html_bookmark_add_button")
                        ) {
                            Icon(Icons.Default.BookmarkAdd, contentDescription = "Bookmark current position")
                        }
                        IconButton(
                            onClick = { showBookmarksSheet = true },
                            modifier = Modifier.testTag("html_bookmarks_notes_button")
                        ) {
                            Icon(Icons.Default.NoteAlt, contentDescription = "Bookmarks & Notes")
                        }
                        Box {
                            IconButton(onClick = { showMoreMenu = true }) {
                                Icon(Icons.Default.MoreVert, contentDescription = "HTML options")
                            }
                            DropdownMenu(expanded = showMoreMenu, onDismissRequest = { showMoreMenu = false }) {
                                HtmlReaderTheme.entries.forEach { theme ->
                                    DropdownMenuItem(
                                        text = {
                                            val prefix = if (uiState.readerTheme == theme) "✓ " else ""
                                            Text("${prefix}Theme: ${theme.label}")
                                        },
                                        onClick = {
                                            showMoreMenu = false
                                            viewModel.setReaderTheme(theme)
                                        }
                                    )
                                }
                                HorizontalDivider()
                                DropdownMenuItem(
                                    text = { Text("Zoom In (${uiState.zoomPercent}%)") },
                                    leadingIcon = { Icon(Icons.Default.ZoomIn, contentDescription = null) },
                                    onClick = {
                                        showMoreMenu = false
                                        viewModel.setZoomPercent(uiState.zoomPercent + 15)
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Zoom Out") },
                                    leadingIcon = { Icon(Icons.Default.ZoomOut, contentDescription = null) },
                                    onClick = {
                                        showMoreMenu = false
                                        viewModel.setZoomPercent(uiState.zoomPercent - 15)
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Edit HTML Source") },
                                    leadingIcon = { Icon(Icons.Default.Code, contentDescription = null) },
                                    onClick = {
                                        showMoreMenu = false
                                        showSourceDialog = true
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Reload Page") },
                                    leadingIcon = { Icon(Icons.Default.Refresh, contentDescription = null) },
                                    onClick = {
                                        showMoreMenu = false
                                        viewModel.triggerReload()
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Reset Saved Progress", color = MaterialTheme.colorScheme.error) },
                                    leadingIcon = { Icon(Icons.Default.RestartAlt, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
                                    onClick = {
                                        showMoreMenu = false
                                        showResetDialog = true
                                    }
                                )
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f)
                    )
                )
                LinearProgressIndicator(
                    progress = { (uiState.scrollPercent / 100f).coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                )
                AnimatedVisibility(visible = showFindBar) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = findQuery,
                                onValueChange = { q ->
                                    findQuery = q
                                    webViewRef?.findAllAsync(q)
                                },
                                placeholder = { Text("Find text in page...") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = { webViewRef?.findNext(true) }) { Text("Next") }
                            IconButton(onClick = {
                                showFindBar = false
                                findQuery = ""
                                webViewRef?.clearMatches()
                            }) {
                                Icon(Icons.Default.Close, contentDescription = "Close find")
                            }
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (uiState.isLoading) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            } else {
                val preparedHtml = remember(uiState.htmlContent, uiState.reloadGeneration) {
                    injectInitialLocalStorageSeed(
                        rawHtml = uiState.htmlContent,
                        localStorageJson = uiState.savedLocalStorageJson
                    )
                }

                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { ctx ->
                        WebView(ctx).apply {
                            settings.javaScriptEnabled = true
                            settings.domStorageEnabled = true
                            settings.databaseEnabled = true
                            settings.useWideViewPort = true
                            settings.loadWithOverviewMode = true
                            settings.builtInZoomControls = true
                            settings.displayZoomControls = false
                            settings.allowFileAccess = false
                            settings.allowContentAccess = false
                            settings.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                            settings.textZoom = uiState.zoomPercent
                            addJavascriptInterface(bridge, "AtelierBridge")
                            webChromeClient = WebChromeClient()
                            webViewClient = object : WebViewClient() {
                                override fun shouldOverrideUrlLoading(
                                    view: WebView?,
                                    request: WebResourceRequest?,
                                ): Boolean {
                                    val url = request?.url?.toString().orEmpty()
                                    return url.startsWith("file:", ignoreCase = true) ||
                                        url.startsWith("content:", ignoreCase = true)
                                }

                                override fun onPageFinished(view: WebView?, url: String?) {
                                    super.onPageFinished(view, url)
                                    val snapshot = viewModel.uiState.value
                                    view?.evaluateJavascript(
                                        buildStateRestoreAndObserverJs(
                                            scrollY = snapshot.lastScrollY,
                                            domStateJson = snapshot.savedDomStateJson,
                                            theme = snapshot.readerTheme
                                        ),
                                        null
                                    )
                                }
                            }
                            webViewRef = this
                            loadDataWithBaseURL(
                                "https://atelier.local/doc_${uiState.documentId ?: 0L}.html",
                                preparedHtml,
                                "text/html",
                                "UTF-8",
                                null
                            )
                            tag = uiState.reloadGeneration
                        }
                    },
                    update = { view ->
                        view.settings.textZoom = uiState.zoomPercent
                        if (view.tag != uiState.reloadGeneration) {
                            view.tag = uiState.reloadGeneration
                            view.loadDataWithBaseURL(
                                "https://atelier.local/doc_${uiState.documentId ?: 0L}.html",
                                preparedHtml,
                                "text/html",
                                "UTF-8",
                                null
                            )
                        }
                    }
                )
            }
        }
    }

    if (showBookmarksSheet) {
        ModalBottomSheet(onDismissRequest = { showBookmarksSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Saved Progress, Bookmarks & Notes", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    TextButton(onClick = { viewModel.addBookmark() }) {
                        Text("+ Add Spot")
                    }
                }
                OutlinedTextField(
                    value = uiState.notesText,
                    onValueChange = viewModel::updateNotes,
                    label = { Text("Session Notes (auto-saved)") },
                    minLines = 2,
                    maxLines = 5,
                    modifier = Modifier.fillMaxWidth()
                )
                HorizontalDivider()
                if (uiState.bookmarks.isEmpty()) {
                    Text(
                        text = "No saved scroll spots yet. Tap the bookmark icon in the top bar anytime while reading or using this HTML app.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 8.dp)
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.height(220.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(uiState.bookmarks, key = { it.id }) { bm ->
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable {
                                        webViewRef?.evaluateJavascript("window.scrollTo({top:${bm.scrollY},behavior:'smooth'});", null)
                                        showBookmarksSheet = false
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(Icons.Default.Bookmark, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(bm.label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                                        Text("${bm.scrollPercent.roundToInt()}% scrolled", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    IconButton(onClick = { viewModel.removeBookmark(bm.id) }) {
                                        Icon(Icons.Default.DeleteOutline, contentDescription = "Remove bookmark")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showSourceDialog) {
        var editedSource by remember(uiState.htmlContent) { mutableStateOf(uiState.htmlContent) }
        AlertDialog(
            onDismissRequest = { showSourceDialog = false },
            title = { Text("Edit HTML Source") },
            text = {
                OutlinedTextField(
                    value = editedSource,
                    onValueChange = { editedSource = it },
                    textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                    minLines = 10,
                    maxLines = 16,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showSourceDialog = false
                        viewModel.saveEditedHtmlSource(editedSource) { ok ->
                            scope.launch {
                                snackbarHostState.showSnackbar(if (ok) "HTML updated & reloaded" else "Failed to save HTML")
                            }
                        }
                    }
                ) { Text("Save & Run") }
            },
            dismissButton = {
                TextButton(onClick = { showSourceDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            title = { Text("Reset saved progress?") },
            text = { Text("Clears saved scroll position, form inputs, and localStorage progress for this HTML file.") },
            confirmButton = {
                Button(
                    onClick = {
                        showResetDialog = false
                        viewModel.resetProgress()
                        scope.launch { snackbarHostState.showSnackbar("Progress cleared") }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("Reset") }
            },
            dismissButton = {
                TextButton(onClick = { showResetDialog = false }) { Text("Cancel") }
            }
        )
    }
}

private fun injectInitialLocalStorageSeed(rawHtml: String, localStorageJson: String): String {
    val safeJson = JSONObject.quote(localStorageJson.ifBlank { "{}" })
    val seedScript = """
        <script>
        (function(){
          try {
            var seed = JSON.parse($safeJson);
            if (seed && typeof seed === 'object') {
              Object.keys(seed).forEach(function(k){
                try { localStorage.setItem(k, seed[k]); } catch(e){}
              });
            }
          } catch(e) {}
        })();
        </script>
    """.trimIndent()
    return when {
        rawHtml.contains("<head>", ignoreCase = true) ->
            rawHtml.replaceFirst(Regex("(?i)<head>"), "<head>\n$seedScript")
        rawHtml.contains("<body>", ignoreCase = true) ->
            rawHtml.replaceFirst(Regex("(?i)<body>"), "<body>\n$seedScript")
        else -> "$seedScript\n$rawHtml"
    }
}

private fun buildThemeInjectJs(theme: HtmlReaderTheme): String {
    val css = when (theme) {
        HtmlReaderTheme.DAY -> ""
        HtmlReaderTheme.SEPIA -> "html { filter: sepia(0.32) contrast(0.96) brightness(0.97) !important; }"
        HtmlReaderTheme.NIGHT -> "html { filter: invert(0.90) hue-rotate(180deg) !important; background:#111 !important; } img, video, canvas { filter: invert(1) hue-rotate(180deg) !important; }"
    }
    val quotedCss = JSONObject.quote(css)
    return """
        (function(){
          var el = document.getElementById('__atelier_theme_css');
          if(!el){ el = document.createElement('style'); el.id = '__atelier_theme_css'; (document.head || document.documentElement).appendChild(el); }
          el.textContent = $quotedCss;
        })();
    """.trimIndent()
}

private fun buildStateRestoreAndObserverJs(
    scrollY: Int,
    domStateJson: String,
    theme: HtmlReaderTheme,
): String {
    val quotedDom = JSONObject.quote(domStateJson.ifBlank { "{}" })
    val themeJs = buildThemeInjectJs(theme)
    return """
        (function(){
          $themeJs
          try {
            var domState = JSON.parse($quotedDom);
            if (domState && typeof domState === 'object') {
              var fields = document.querySelectorAll('input, textarea, select, details, [contenteditable="true"]');
              fields.forEach(function(el, idx){
                var key = (el.id ? ('#' + el.id) : (el.name ? ('@' + el.name + '_' + idx) : ('idx_' + idx)));
                if (!(key in domState)) return;
                var val = domState[key];
                var tag = el.tagName.toLowerCase();
                if (tag === 'details') { el.open = !!val; }
                else if (el.getAttribute('contenteditable') === 'true') { el.innerHTML = val; }
                else if (tag === 'input' && (el.type === 'checkbox' || el.type === 'radio')) { el.checked = !!val; }
                else { el.value = val; }
              });
            }
          } catch(e) {}

          if ($scrollY > 0) {
            setTimeout(function(){ window.scrollTo(0, $scrollY); }, 80);
          }

          if (window.__atelierObserved) return;
          window.__atelierObserved = true;

          function captureDom(){
            var out = {};
            var fields = document.querySelectorAll('input, textarea, select, details, [contenteditable="true"]');
            fields.forEach(function(el, idx){
              var key = (el.id ? ('#' + el.id) : (el.name ? ('@' + el.name + '_' + idx) : ('idx_' + idx)));
              var tag = el.tagName.toLowerCase();
              if (tag === 'details') out[key] = !!el.open;
              else if (el.getAttribute('contenteditable') === 'true') out[key] = el.innerHTML;
              else if (tag === 'input' && (el.type === 'checkbox' || el.type === 'radio')) out[key] = !!el.checked;
              else out[key] = el.value || '';
            });
            return JSON.stringify(out);
          }

          function captureStorage(){
            var obj = {};
            try {
              for (var i = 0; i < localStorage.length; i++) {
                var k = localStorage.key(i);
                obj[k] = localStorage.getItem(k);
              }
            } catch(e) {}
            return JSON.stringify(obj);
          }

          var timer = null;
          function emit(delta){
            if (!window.AtelierBridge) return;
            var sy = Math.round(window.scrollY || document.documentElement.scrollTop || 0);
            var maxScroll = Math.max(1, (document.documentElement.scrollHeight || 1) - window.innerHeight);
            var pct = Math.min(100, Math.max(0, (sy / maxScroll) * 100));
            window.AtelierBridge.postProgress(sy, pct, captureStorage(), captureDom(), delta);
          }
          function schedule(delta){
            clearTimeout(timer);
            timer = setTimeout(function(){ emit(delta); }, 180);
          }

          window.addEventListener('scroll', function(){ schedule(0); }, { passive: true });
          document.addEventListener('input', function(){ schedule(1); }, true);
          document.addEventListener('change', function(){ emit(1); }, true);
          document.addEventListener('click', function(ev){
            var t = ev.target;
            if (t && (t.tagName === 'BUTTON' || t.tagName === 'A' || t.closest('button') || t.getAttribute('onclick'))) {
              setTimeout(function(){ emit(1); }, 80);
            }
          }, true);
          document.addEventListener('toggle', function(){ emit(1); }, true);

          try {
            var origSet = Storage.prototype.setItem;
            Storage.prototype.setItem = function(){
              origSet.apply(this, arguments);
              schedule(1);
            };
          } catch(e) {}
        })();
    """.trimIndent()
}
