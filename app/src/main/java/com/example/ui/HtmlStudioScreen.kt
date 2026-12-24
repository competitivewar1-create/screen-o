package com.example.ui

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Message
import android.view.View
import android.webkit.ConsoleMessage
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.BorderColor
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.DriveFileMove
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.NoteAlt
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.VerticalSplit
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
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
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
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
import com.example.ai.SscStudyTelemetryParser
import com.example.model.HtmlDocumentSummary
import com.example.model.HtmlReaderTheme
import com.example.model.NotebookFolderSummary
import com.example.ui.components.HtmlAiCoachSheet
import com.example.util.HtmlStarterTemplate
import com.example.util.HtmlUtils
import com.example.viewmodel.HtmlStudioViewModel
import kotlinx.coroutines.launch
import org.json.JSONArray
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
    onGenerateWithAi: (String, String) -> Unit = { _, _ -> },
    onOpenHtml: (Long) -> Unit,
    onExportHtml: (HtmlDocumentSummary) -> Unit = {},
    onShareHtml: (HtmlDocumentSummary) -> Unit = {},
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
                            onExport = { onExportHtml(doc) },
                            onShare = { onShareHtml(doc) },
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
        var createMode by remember { mutableStateOf(0) } // 0=Templates, 1=Paste HTML, 2=AI Build
        var rawHtmlInput by remember { mutableStateOf("<!DOCTYPE html>\n<html>\n<body>\n  <h2>My HTML App</h2>\n</body>\n</html>") }
        var aiPromptInput by remember { mutableStateOf("") }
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
                        placeholder = { Text(if (createMode == 2) "AI Generated HTML App" else selectedTemplate.title) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = createMode == 0,
                            onClick = { createMode = 0 },
                            label = { Text("Templates") }
                        )
                        FilterChip(
                            selected = createMode == 1,
                            onClick = { createMode = 1 },
                            label = { Text("Paste HTML") }
                        )
                        FilterChip(
                            selected = createMode == 2,
                            onClick = { createMode = 2 },
                            leadingIcon = { Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            label = { Text("Build with AI") },
                            modifier = Modifier.testTag("create_html_ai_mode_chip")
                        )
                    }
                    when (createMode) {
                        0 -> {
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
                        }
                        1 -> {
                            OutlinedTextField(
                                value = rawHtmlInput,
                                onValueChange = { rawHtmlInput = it },
                                label = { Text("HTML Source") },
                                minLines = 5,
                                maxLines = 9,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        else -> {
                            OutlinedTextField(
                                value = aiPromptInput,
                                onValueChange = { aiPromptInput = it },
                                label = { Text("Describe the HTML app Gemini should build") },
                                placeholder = { Text("e.g., Interactive SSC Reasoning timer quiz with dark mode, score chart & explanations") },
                                minLines = 4,
                                maxLines = 8,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("create_html_ai_prompt_input")
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showCreateDialog = false
                        val finalTitle = titleInput.trim()
                        when (createMode) {
                            1 -> onCreateFromRawHtml(finalTitle.ifBlank { "Custom HTML" }, rawHtmlInput)
                            2 -> onGenerateWithAi(finalTitle, aiPromptInput.trim())
                            else -> onCreateFromTemplate(finalTitle.ifBlank { selectedTemplate.title }, selectedTemplate)
                        }
                    },
                    enabled = createMode != 2 || aiPromptInput.isNotBlank()
                ) { Text(if (createMode == 2) "Generate & Open" else "Create & Open") }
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
    onExport: () -> Unit,
    onShare: () -> Unit,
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
                            text = { Text("Export .html File") },
                            leadingIcon = { Icon(Icons.Default.Download, contentDescription = null) },
                            onClick = { menuExpanded = false; onExport() }
                        )
                        DropdownMenuItem(
                            text = { Text("Share .html File") },
                            leadingIcon = { Icon(Icons.Default.Share, contentDescription = null) },
                            onClick = { menuExpanded = false; onShare() }
                        )
                        HorizontalDivider()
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

private tailrec fun findHostActivity(context: Context): Activity? = when (context) {
    is Activity -> context
    is ContextWrapper -> findHostActivity(context.baseContext)
    else -> null
}

private val EXTERNAL_ALLOWED_SCHEMES = setOf("http", "https", "mailto", "tel", "sms")

private fun isSameLocalDocumentUrl(rawUrl: String?, expectedDocUrl: String): Boolean {
    if (rawUrl.isNullOrBlank()) return false
    val uri = runCatching { Uri.parse(rawUrl) }.getOrNull() ?: return false
    val expected = runCatching { Uri.parse(expectedDocUrl) }.getOrNull() ?: return false
    return uri.scheme.equals(expected.scheme, ignoreCase = true) &&
        uri.host.equals(expected.host, ignoreCase = true) &&
        uri.path == expected.path &&
        uri.port == expected.port
}

private fun openExternalUrlInBrowser(context: Context, uri: Uri): Boolean {
    val scheme = uri.scheme?.lowercase().orEmpty()
    if (scheme !in EXTERNAL_ALLOWED_SCHEMES) return false
    val intent = Intent(Intent.ACTION_VIEW, uri).apply {
        if (scheme == "http" || scheme == "https") {
            addCategory(Intent.CATEGORY_BROWSABLE)
        }
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    return runCatching {
        context.startActivity(intent)
        true
    }.getOrDefault(false)
}

private class AtelierHtmlBridge(
    private val onStateUpdate: (scrollY: Int, scrollPercent: Float, localStorageJson: String, domStateJson: String, delta: Int) -> Unit,
    private val onFullscreenChange: (Boolean) -> Unit = {},
    private val isFullscreenProvider: () -> Boolean = { false },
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

    @JavascriptInterface
    fun setFullscreen(fullscreen: Boolean) {
        onFullscreenChange(fullscreen)
    }

    @JavascriptInterface
    fun isNativeFullscreen(): Boolean = isFullscreenProvider()
}

private class AtelierAiBridge(
    private val onAnalyzeProgress: (statsJson: String) -> Unit,
    private val onGenerateChapterFacts: (reqJson: String) -> Unit,
    private val onAskQuestion: (reqJson: String) -> Unit,
) {
    @JavascriptInterface
    fun requestCoachAnalysis(statsJson: String) {
        onAnalyzeProgress(statsJson)
    }

    @JavascriptInterface
    fun requestChapterLineFacts(reqJson: String) {
        onGenerateChapterFacts(reqJson)
    }

    @JavascriptInterface
    fun requestQuestionHelp(reqJson: String) {
        onAskQuestion(reqJson)
    }
}

private data class HtmlConsoleEntry(
    val level: String,
    val message: String,
    val line: Int,
)

private data class HtmlInkStroke(
    val points: List<Offset>,
    val color: Color,
    val widthDp: Float,
    val isHighlighter: Boolean,
)

@OptIn(ExperimentalMaterial3Api::class)
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun HtmlViewerScreen(
    viewModel: HtmlStudioViewModel,
    snackbarHostState: SnackbarHostState,
    onNavigateBack: () -> Unit,
    onDocumentOpened: (Long) -> Unit = {},
    isSplitViewActive: Boolean = false,
    onToggleSplitView: (() -> Unit)? = null,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val aiState by viewModel.aiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var showBookmarksSheet by remember { mutableStateOf(false) }
    var showAiCoachSheet by remember { mutableStateOf(false) }
    var showCodeSplit by remember { mutableStateOf(false) }
    var showConsoleDrawer by remember { mutableStateOf(false) }
    var editedSource by remember(uiState.documentId, uiState.htmlContent) { mutableStateOf(uiState.htmlContent) }
    val consoleLogs = remember(uiState.documentId) { mutableStateListOf<HtmlConsoleEntry>() }

    val exportHtmlLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/html")
    ) { uri ->
        if (uri != null) {
            val overrideContent = if (showCodeSplit) editedSource else null
            viewModel.exportCurrentHtmlToUri(context, uri, contentOverride = overrideContent) { ok ->
                scope.launch {
                    snackbarHostState.showSnackbar(
                        if (ok) "Exported ${HtmlUtils.sanitizeHtmlFileName(uiState.title)}"
                        else "Could not export HTML file"
                    )
                }
            }
        }
    }

    val importNewHtmlLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            viewModel.importHtml(uri) { docId ->
                if (docId != null) {
                    onDocumentOpened(docId)
                    scope.launch { snackbarHostState.showSnackbar("Imported & opened HTML file") }
                } else {
                    scope.launch { snackbarHostState.showSnackbar("Could not open selected HTML file") }
                }
            }
        }
    }

    val replaceHtmlLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.replaceCurrentHtmlFromUri(context, uri) { ok, fileTitle ->
                scope.launch {
                    snackbarHostState.showSnackbar(
                        if (ok) "Loaded ${fileTitle ?: "HTML"} (Undo available)"
                        else "Could not read selected HTML file"
                    )
                }
            }
        }
    }

    // Transparent Ink Overlay State
    var isInkOverlayActive by remember { mutableStateOf(false) }
    var showInkStrokes by remember { mutableStateOf(true) }
    var isInkHighlighter by remember { mutableStateOf(false) }
    var isInkEraser by remember { mutableStateOf(false) }
    var activeInkColor by remember { mutableStateOf(Color(0xFF1C4ED8)) }
    val committedInkStrokes = remember(uiState.documentId) { mutableStateListOf<HtmlInkStroke>() }
    var liveInkPoints by remember { mutableStateOf<List<Offset>>(emptyList()) }

    var showResetDialog by remember { mutableStateOf(false) }
    var showMoreMenu by remember { mutableStateOf(false) }
    var showFindBar by remember { mutableStateOf(false) }
    var findQuery by remember { mutableStateOf("") }
    var isFullscreen by remember { mutableStateOf(false) }
    var customFullscreenView by remember { mutableStateOf<View?>(null) }
    var customViewCallback by remember { mutableStateOf<WebChromeClient.CustomViewCallback?>(null) }
    val hostActivity = remember(context) { findHostActivity(context) }

    LaunchedEffect(isFullscreen, customFullscreenView) {
        val activeFull = isFullscreen || customFullscreenView != null
        val window = hostActivity?.window
        if (window != null) {
            val controller = WindowCompat.getInsetsController(window, window.decorView)
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            if (activeFull) {
                controller.hide(WindowInsetsCompat.Type.systemBars())
            } else {
                controller.show(WindowInsetsCompat.Type.systemBars())
            }
        }
        webViewRef?.evaluateJavascript(
            "window.__onNativeFullscreenChanged && window.__onNativeFullscreenChanged($isFullscreen);",
            null
        )
    }

    BackHandler {
        when {
            customFullscreenView != null -> {
                customViewCallback?.onCustomViewHidden()
                customFullscreenView = null
                customViewCallback = null
                isFullscreen = false
            }
            isFullscreen -> isFullscreen = false
            showFindBar -> {
                showFindBar = false
                webViewRef?.clearMatches()
            }
            isInkOverlayActive -> isInkOverlayActive = false
            showCodeSplit -> showCodeSplit = false
            showAiCoachSheet -> showAiCoachSheet = false
            showBookmarksSheet -> showBookmarksSheet = false
            showResetDialog -> showResetDialog = false
            else -> {
                viewModel.persistCurrentHtml()
                onNavigateBack()
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            val window = hostActivity?.window
            if (window != null) {
                WindowCompat.getInsetsController(window, window.decorView)
                    .show(WindowInsetsCompat.Type.systemBars())
            }
            customViewCallback?.onCustomViewHidden()
            viewModel.persistCurrentHtml()
        }
    }

    LaunchedEffect(uiState.zoomPercent, webViewRef) {
        webViewRef?.settings?.textZoom = uiState.zoomPercent
    }

    LaunchedEffect(uiState.readerTheme, webViewRef) {
        webViewRef?.evaluateJavascript(buildThemeInjectJs(uiState.readerTheme), null)
    }

    val allowNativeBridges = uiState.isTrustedBundledAsset
    val docBaseUrl = if (allowNativeBridges) {
        "https://atelier.local/doc_${uiState.documentId ?: 0L}.html"
    } else {
        "https://doc-${uiState.documentId ?: 0L}.untrusted.atelier.invalid/index.html"
    }

    fun isBridgeCallAllowed(): Boolean = viewModel.uiState.value.isTrustedBundledAsset

    fun runIfOnTrustedPage(action: (WebView) -> Unit) {
        val targetView = webViewRef ?: return
        targetView.post {
            if (isBridgeCallAllowed() && isSameLocalDocumentUrl(targetView.url, docBaseUrl)) {
                action(targetView)
            }
        }
    }

    val bridge = remember(viewModel, docBaseUrl) {
        AtelierHtmlBridge(
            onStateUpdate = { scrollY, scrollPct, lsJson, domJson, delta ->
                if (!isBridgeCallAllowed()) return@AtelierHtmlBridge
                runIfOnTrustedPage {
                    viewModel.updateProgressSnapshot(
                        scrollY = scrollY,
                        scrollPercent = scrollPct,
                        localStorageJson = lsJson,
                        domStateJson = domJson,
                        interactionDelta = delta,
                        persistImmediately = delta > 0
                    )
                }
            },
            onFullscreenChange = { full ->
                if (!isBridgeCallAllowed()) return@AtelierHtmlBridge
                runIfOnTrustedPage { isFullscreen = full }
            },
            isFullscreenProvider = { isBridgeCallAllowed() && isFullscreen }
        )
    }

    val aiBridge = remember(viewModel, docBaseUrl) {
        AtelierAiBridge(
            onAnalyzeProgress = { statsJson ->
                if (!isBridgeCallAllowed()) return@AtelierAiBridge
                runIfOnTrustedPage {
                    viewModel.analyzeStudyProgress(
                        statsJson = statsJson,
                        onSuccessJson = { resultJson ->
                            runIfOnTrustedPage { v ->
                                v.evaluateJavascript(
                                    "window.__onGeminiCoachResult && window.__onGeminiCoachResult(${JSONObject.quote(resultJson)});",
                                    null
                                )
                            }
                        },
                        onErrorMsg = { err ->
                            runIfOnTrustedPage { v ->
                                v.evaluateJavascript(
                                    "window.__onGeminiAiError && window.__onGeminiAiError(${JSONObject.quote(err)});",
                                    null
                                )
                            }
                        }
                    )
                }
            },
            onGenerateChapterFacts = { reqJson ->
                if (!isBridgeCallAllowed()) return@AtelierAiBridge
                runIfOnTrustedPage {
                    val obj = runCatching { JSONObject(reqJson) }.getOrNull()
                    val subj = obj?.optString("subjectName", "SSC GS").orEmpty().ifBlank { "SSC GS" }
                    val chap = obj?.optString("chapterName", "General").orEmpty().ifBlank { "General" }
                    val existingArr = obj?.optJSONArray("existingFacts") ?: JSONArray()
                    val existing = (0 until existingArr.length()).mapNotNull { existingArr.optString(it).takeIf { s -> s.isNotBlank() } }
                    val weakArr = obj?.optJSONArray("weakSamples") ?: JSONArray()
                    val weakSamples = (0 until weakArr.length()).mapNotNull { weakArr.optString(it).takeIf { s -> s.isNotBlank() } }
                    viewModel.generateLineFactsAndQuiz(
                        subjectName = subj,
                        chapterName = chap,
                        existingFacts = existing,
                        weakSampleQuestions = weakSamples,
                        onSuccessJson = { resultJson ->
                            runIfOnTrustedPage { v ->
                                v.evaluateJavascript(
                                    "window.__onGeminiChapterResult && window.__onGeminiChapterResult(${JSONObject.quote(resultJson)});",
                                    null
                                )
                            }
                        },
                        onErrorMsg = { err ->
                            runIfOnTrustedPage { v ->
                                v.evaluateJavascript(
                                    "window.__onGeminiAiError && window.__onGeminiAiError(${JSONObject.quote(err)});",
                                    null
                                )
                            }
                        }
                    )
                }
            },
            onAskQuestion = { reqJson ->
                if (!isBridgeCallAllowed()) return@AtelierAiBridge
                runIfOnTrustedPage {
                    val obj = runCatching { JSONObject(reqJson) }.getOrNull()
                    val title = obj?.optString("title", "AI Help").orEmpty().ifBlank { "AI Help" }
                    val prompt = obj?.optString("prompt", "").orEmpty().ifBlank { reqJson }
                    val ctx = obj?.optString("context", "").orEmpty()
                    viewModel.askStudyCoach(
                        title = title,
                        userPrompt = prompt,
                        telemetryContext = ctx,
                        onSuccessText = { ans ->
                            runIfOnTrustedPage { v ->
                                v.evaluateJavascript(
                                    "window.__onGeminiHelpResult && window.__onGeminiHelpResult(${JSONObject.quote(ans)});",
                                    null
                                )
                            }
                        },
                        onErrorMsg = { err ->
                            runIfOnTrustedPage { v ->
                                v.evaluateJavascript(
                                    "window.__onGeminiAiError && window.__onGeminiAiError(${JSONObject.quote(err)});",
                                    null
                                )
                            }
                        }
                    )
                }
            }
        )
    }

    Scaffold(
        containerColor = when (uiState.readerTheme) {
            HtmlReaderTheme.DAY -> MaterialTheme.colorScheme.background
            HtmlReaderTheme.SEPIA -> Color(0xFFF4ECD8)
            HtmlReaderTheme.NIGHT -> Color(0xFF141418)
        },
        contentWindowInsets = if (isFullscreen || customFullscreenView != null) {
            WindowInsets(0, 0, 0, 0)
        } else {
            WindowInsets.safeDrawing
        },
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            if (!isFullscreen && customFullscreenView == null) {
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
                        IconButton(
                            onClick = { showAiCoachSheet = true },
                            modifier = Modifier.testTag("html_ai_coach_button")
                        ) {
                            Icon(
                                Icons.Default.AutoAwesome,
                                contentDescription = "Gemini AI HTML Architect & Coach",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        if (uiState.undoEditCount > 0) {
                            IconButton(
                                onClick = {
                                    viewModel.undoLastHtmlEdit { ok, label ->
                                        scope.launch {
                                            snackbarHostState.showSnackbar(
                                                if (ok) "Reverted: ${label.orEmpty()}" else "Could not revert HTML"
                                            )
                                        }
                                    }
                                },
                                modifier = Modifier.testTag("html_undo_edit_button")
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Filled.Undo,
                                    contentDescription = "Undo Last HTML Edit",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        IconButton(
                            onClick = { isFullscreen = !isFullscreen },
                            modifier = Modifier.testTag("html_fullscreen_toggle")
                        ) {
                            Icon(
                                imageVector = if (isFullscreen) Icons.Default.FullscreenExit else Icons.Default.Fullscreen,
                                contentDescription = if (isFullscreen) "Exit Full Screen" else "Full Screen"
                            )
                        }
                        IconButton(
                            onClick = {
                                isInkOverlayActive = !isInkOverlayActive
                                if (isInkOverlayActive) showInkStrokes = true
                            },
                            modifier = Modifier.testTag("html_ink_overlay_toggle")
                        ) {
                            Icon(
                                Icons.Default.Brush,
                                contentDescription = "Toggle Ink Overlay on HTML",
                                tint = if (isInkOverlayActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                            )
                        }
                        IconButton(
                            onClick = { showCodeSplit = !showCodeSplit },
                            modifier = Modifier.testTag("html_live_editor_toggle")
                        ) {
                            Icon(
                                Icons.Default.Code,
                                contentDescription = "Live Code Editor & Console",
                                tint = if (showCodeSplit) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                            )
                        }
                        if (onToggleSplitView != null) {
                            IconButton(
                                onClick = onToggleSplitView,
                                modifier = Modifier.testTag("html_split_view_button")
                            ) {
                                Icon(
                                    Icons.Default.VerticalSplit,
                                    contentDescription = if (isSplitViewActive) "Exit Split Workspace" else "Split with Notebook",
                                    tint = if (isSplitViewActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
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
                            IconButton(
                                onClick = { showMoreMenu = true },
                                modifier = Modifier.testTag("html_more_menu_button")
                            ) {
                                Icon(Icons.Default.MoreVert, contentDescription = "HTML options")
                            }
                            DropdownMenu(expanded = showMoreMenu, onDismissRequest = { showMoreMenu = false }) {
                                DropdownMenuItem(
                                    text = { Text("Export .html File") },
                                    leadingIcon = { Icon(Icons.Default.Download, contentDescription = null) },
                                    onClick = {
                                        showMoreMenu = false
                                        exportHtmlLauncher.launch(HtmlUtils.sanitizeHtmlFileName(uiState.title))
                                    },
                                    modifier = Modifier.testTag("html_export_menu_item")
                                )
                                DropdownMenuItem(
                                    text = { Text("Share .html File") },
                                    leadingIcon = { Icon(Icons.Default.Share, contentDescription = null) },
                                    onClick = {
                                        showMoreMenu = false
                                        val overrideContent = if (showCodeSplit) editedSource else null
                                        viewModel.prepareShareCurrentHtml(context, contentOverride = overrideContent) { shareUri, docTitle ->
                                            if (shareUri != null) {
                                                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                                    type = "text/html"
                                                    putExtra(Intent.EXTRA_STREAM, shareUri)
                                                    putExtra(Intent.EXTRA_SUBJECT, HtmlUtils.sanitizeHtmlFileName(docTitle))
                                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                                }
                                                context.startActivity(Intent.createChooser(shareIntent, "Share HTML File"))
                                            } else {
                                                scope.launch { snackbarHostState.showSnackbar("Could not prepare HTML file to share") }
                                            }
                                        }
                                    },
                                    modifier = Modifier.testTag("html_share_menu_item")
                                )
                                DropdownMenuItem(
                                    text = { Text("Import New .html") },
                                    leadingIcon = { Icon(Icons.Default.UploadFile, contentDescription = null) },
                                    onClick = {
                                        showMoreMenu = false
                                        importNewHtmlLauncher.launch(arrayOf("text/html", "application/xhtml+xml", "text/plain", "*/*"))
                                    },
                                    modifier = Modifier.testTag("html_import_new_menu_item")
                                )
                                DropdownMenuItem(
                                    text = { Text("Replace HTML from File") },
                                    leadingIcon = { Icon(Icons.Default.FileOpen, contentDescription = null) },
                                    onClick = {
                                        showMoreMenu = false
                                        replaceHtmlLauncher.launch(arrayOf("text/html", "application/xhtml+xml", "text/plain", "*/*"))
                                    },
                                    modifier = Modifier.testTag("html_replace_import_menu_item")
                                )
                                HorizontalDivider()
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
                                    text = { Text(if (showCodeSplit) "Hide Live Code Editor" else "Live Code Editor & Console") },
                                    leadingIcon = { Icon(Icons.Default.Code, contentDescription = null) },
                                    onClick = {
                                        showMoreMenu = false
                                        showCodeSplit = !showCodeSplit
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text(if (isFullscreen) "Exit Full Screen" else "Full Screen Mode") },
                                    leadingIcon = {
                                        Icon(
                                            if (isFullscreen) Icons.Default.FullscreenExit else Icons.Default.Fullscreen,
                                            contentDescription = null
                                        )
                                    },
                                    onClick = {
                                        showMoreMenu = false
                                        isFullscreen = !isFullscreen
                                    }
                                )
                                if (uiState.undoEditCount > 0) {
                                    DropdownMenuItem(
                                        text = { Text("Undo Last HTML Edit (${uiState.undoEditCount})") },
                                        leadingIcon = { Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = null) },
                                        onClick = {
                                            showMoreMenu = false
                                            viewModel.undoLastHtmlEdit { ok, label ->
                                                scope.launch {
                                                    snackbarHostState.showSnackbar(
                                                        if (ok) "Reverted: ${label.orEmpty()}" else "Could not revert HTML"
                                                    )
                                                }
                                            }
                                        }
                                    )
                                }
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

                @Composable
                fun HtmlWebAndInkPane(paneModifier: Modifier) {
                    Box(modifier = paneModifier) {
                        key(uiState.documentId, allowNativeBridges) {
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
                                        settings.setSupportMultipleWindows(true)
                                        settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                            settings.safeBrowsingEnabled = true
                                        }
                                        settings.textZoom = uiState.zoomPercent
                                        if (allowNativeBridges) {
                                            addJavascriptInterface(bridge, "AtelierBridge")
                                            addJavascriptInterface(aiBridge, "AtelierAiBridge")
                                        } else {
                                            setOnScrollChangeListener { v, _, scrollY, _, _ ->
                                                val webView = v as? WebView ?: return@setOnScrollChangeListener
                                                val totalHeightPx = webView.contentHeight * webView.resources.displayMetrics.density
                                                val maxScroll = (totalHeightPx - webView.height).coerceAtLeast(1f)
                                                val pct = ((scrollY / maxScroll) * 100f).coerceIn(0f, 100f)
                                                val snapshot = viewModel.uiState.value
                                                viewModel.updateProgressSnapshot(
                                                    scrollY = scrollY,
                                                    scrollPercent = pct,
                                                    localStorageJson = snapshot.savedLocalStorageJson,
                                                    domStateJson = snapshot.savedDomStateJson,
                                                    interactionDelta = 0,
                                                    persistImmediately = false
                                                )
                                            }
                                        }
                                        webChromeClient = object : WebChromeClient() {
                                            override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
                                                if (view != null) {
                                                    customFullscreenView = view
                                                    customViewCallback = callback
                                                    isFullscreen = true
                                                }
                                            }

                                            override fun onHideCustomView() {
                                                customFullscreenView = null
                                                customViewCallback = null
                                                isFullscreen = false
                                            }

                                            override fun onCreateWindow(
                                                view: WebView?,
                                                isDialog: Boolean,
                                                isUserGesture: Boolean,
                                                resultMsg: Message?,
                                            ): Boolean {
                                                val hitExtra = view?.hitTestResult?.extra
                                                if (!hitExtra.isNullOrBlank()) {
                                                    val uri = runCatching { Uri.parse(hitExtra) }.getOrNull()
                                                    if (uri != null && openExternalUrlInBrowser(ctx, uri)) {
                                                        return false
                                                    }
                                                }
                                                val transport = resultMsg?.obj as? WebView.WebViewTransport ?: return false
                                                val tempWebView = WebView(ctx).apply {
                                                    settings.javaScriptEnabled = false
                                                    settings.allowFileAccess = false
                                                    settings.allowContentAccess = false
                                                    webViewClient = object : WebViewClient() {
                                                        override fun shouldOverrideUrlLoading(
                                                            popupView: WebView?,
                                                            request: WebResourceRequest?,
                                                        ): Boolean {
                                                            request?.url?.let { openExternalUrlInBrowser(ctx, it) }
                                                            popupView?.stopLoading()
                                                            popupView?.destroy()
                                                            return true
                                                        }
                                                    }
                                                }
                                                transport.webView = tempWebView
                                                resultMsg.sendToTarget()
                                                return true
                                            }

                                            override fun onConsoleMessage(consoleMessage: ConsoleMessage?): Boolean {
                                                if (consoleMessage != null) {
                                                    val lvl = when (consoleMessage.messageLevel()) {
                                                        ConsoleMessage.MessageLevel.ERROR -> "ERR"
                                                        ConsoleMessage.MessageLevel.WARNING -> "WARN"
                                                        else -> "LOG"
                                                    }
                                                    consoleLogs.add(
                                                        HtmlConsoleEntry(
                                                            level = lvl,
                                                            message = consoleMessage.message(),
                                                            line = consoleMessage.lineNumber()
                                                        )
                                                    )
                                                    if (consoleLogs.size > 120) consoleLogs.removeAt(0)
                                                }
                                                return super.onConsoleMessage(consoleMessage)
                                            }
                                        }
                                        webViewClient = object : WebViewClient() {
                                            override fun shouldOverrideUrlLoading(
                                                view: WebView?,
                                                request: WebResourceRequest?,
                                            ): Boolean {
                                                val uri = request?.url ?: return true
                                                val url = uri.toString()
                                                if (isSameLocalDocumentUrl(url, docBaseUrl)) {
                                                    return false
                                                }
                                                val scheme = uri.scheme?.lowercase().orEmpty()
                                                if (scheme in EXTERNAL_ALLOWED_SCHEMES) {
                                                    openExternalUrlInBrowser(ctx, uri)
                                                }
                                                return true
                                            }

                                            override fun onPageStarted(
                                                view: WebView?,
                                                url: String?,
                                                favicon: android.graphics.Bitmap?,
                                            ) {
                                                super.onPageStarted(view, url, favicon)
                                                if (!url.isNullOrBlank() &&
                                                    !url.equals("about:blank", ignoreCase = true) &&
                                                    !isSameLocalDocumentUrl(url, docBaseUrl)
                                                ) {
                                                    view?.stopLoading()
                                                    val uri = runCatching { Uri.parse(url) }.getOrNull()
                                                    if (uri != null) {
                                                        openExternalUrlInBrowser(ctx, uri)
                                                    }
                                                }
                                            }

                                            override fun onPageFinished(view: WebView?, url: String?) {
                                                super.onPageFinished(view, url)
                                                if (!isSameLocalDocumentUrl(url, docBaseUrl)) return
                                                val snapshot = viewModel.uiState.value
                                                view?.evaluateJavascript(
                                                    buildStateRestoreAndObserverJs(
                                                        scrollY = snapshot.lastScrollY,
                                                        domStateJson = snapshot.savedDomStateJson,
                                                        theme = snapshot.readerTheme,
                                                        enableBridgeObserver = allowNativeBridges
                                                    ),
                                                    null
                                                )
                                            }
                                        }
                                        webViewRef = this
                                        loadDataWithBaseURL(
                                            docBaseUrl,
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
                                            docBaseUrl,
                                            preparedHtml,
                                            "text/html",
                                            "UTF-8",
                                            null
                                        )
                                    }
                                },
                                onRelease = { view ->
                                    view.stopLoading()
                                    view.setOnScrollChangeListener(null)
                                    if (allowNativeBridges) {
                                        view.removeJavascriptInterface("AtelierBridge")
                                        view.removeJavascriptInterface("AtelierAiBridge")
                                    }
                                    if (webViewRef === view) {
                                        webViewRef = null
                                    }
                                    view.destroy()
                                }
                            )
                        }

                        // Render Ink Strokes over HTML WebView
                        if (showInkStrokes && (committedInkStrokes.isNotEmpty() || liveInkPoints.isNotEmpty() || isInkOverlayActive)) {
                            val gestureModifier = if (isInkOverlayActive) {
                                Modifier.pointerInput(isInkHighlighter, isInkEraser, activeInkColor) {
                                    detectDragGestures(
                                        onDragStart = { start ->
                                            if (isInkEraser) {
                                                committedInkStrokes.removeAll { stroke ->
                                                    stroke.points.any { (it - start).getDistance() < 28f }
                                                }
                                            } else {
                                                liveInkPoints = listOf(start)
                                            }
                                        },
                                        onDrag = { change, _ ->
                                            change.consume()
                                            val pos = change.position
                                            if (isInkEraser) {
                                                committedInkStrokes.removeAll { stroke ->
                                                    stroke.points.any { (it - pos).getDistance() < 28f }
                                                }
                                            } else {
                                                liveInkPoints = liveInkPoints + pos
                                            }
                                        },
                                        onDragEnd = {
                                            if (!isInkEraser && liveInkPoints.isNotEmpty()) {
                                                committedInkStrokes.add(
                                                    HtmlInkStroke(
                                                        points = liveInkPoints,
                                                        color = activeInkColor,
                                                        widthDp = if (isInkHighlighter) 18f else 4f,
                                                        isHighlighter = isInkHighlighter
                                                    )
                                                )
                                            }
                                            liveInkPoints = emptyList()
                                        },
                                        onDragCancel = { liveInkPoints = emptyList() }
                                    )
                                }
                            } else Modifier

                            Canvas(modifier = Modifier.fillMaxSize().then(gestureModifier)) {
                                fun drawStroke(pts: List<Offset>, color: Color, widthDp: Float, isHi: Boolean) {
                                    if (pts.isEmpty()) return
                                    val path = Path().apply {
                                        moveTo(pts.first().x, pts.first().y)
                                        for (i in 1 until pts.size) {
                                            lineTo(pts[i].x, pts[i].y)
                                        }
                                    }
                                    drawPath(
                                        path = path,
                                        color = color.copy(alpha = if (isHi) 0.34f else 0.94f),
                                        style = Stroke(
                                            width = widthDp.dp.toPx(),
                                            cap = StrokeCap.Round,
                                            join = StrokeJoin.Round
                                        )
                                    )
                                }
                                committedInkStrokes.forEach { s ->
                                    drawStroke(s.points, s.color, s.widthDp, s.isHighlighter)
                                }
                                if (liveInkPoints.isNotEmpty()) {
                                    drawStroke(
                                        liveInkPoints,
                                        activeInkColor,
                                        if (isInkHighlighter) 18f else 4f,
                                        isInkHighlighter
                                    )
                                }
                            }
                        }

                        // Compact Floating Ink Toolbar over HTML
                        AnimatedVisibility(
                            visible = isInkOverlayActive,
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .navigationBarsPadding()
                                .padding(bottom = 14.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(22.dp),
                                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.95f),
                                tonalElevation = 6.dp,
                                shadowElevation = 8.dp,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)),
                                modifier = Modifier.testTag("html_ink_toolbar")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .horizontalScroll(rememberScrollState())
                                        .padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    FilterChip(
                                        selected = !isInkHighlighter && !isInkEraser,
                                        onClick = { isInkHighlighter = false; isInkEraser = false },
                                        leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                        label = { Text("Pen") }
                                    )
                                    FilterChip(
                                        selected = isInkHighlighter && !isInkEraser,
                                        onClick = { isInkHighlighter = true; isInkEraser = false },
                                        leadingIcon = { Icon(Icons.Default.BorderColor, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                        label = { Text("Hi-Lite") }
                                    )
                                    FilterChip(
                                        selected = isInkEraser,
                                        onClick = { isInkEraser = !isInkEraser },
                                        label = { Text("Erase") }
                                    )
                                    val inkSwatches = listOf(
                                        Color(0xFF1C4ED8),
                                        Color(0xFFD94E34),
                                        Color(0xFF158062),
                                        Color(0xFFD98A1A),
                                        Color(0xFF141619)
                                    )
                                    inkSwatches.forEach { col ->
                                        Box(
                                            modifier = Modifier
                                                .size(26.dp)
                                                .clip(CircleShape)
                                                .background(col)
                                                .border(
                                                    width = if (activeInkColor == col && !isInkEraser) 2.5.dp else 1.dp,
                                                    color = if (activeInkColor == col && !isInkEraser) MaterialTheme.colorScheme.onSurface else Color.White,
                                                    shape = CircleShape
                                                )
                                                .clickable {
                                                    activeInkColor = col
                                                    isInkEraser = false
                                                }
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            if (committedInkStrokes.isNotEmpty()) {
                                                committedInkStrokes.removeAt(committedInkStrokes.lastIndex)
                                            }
                                        },
                                        enabled = committedInkStrokes.isNotEmpty()
                                    ) {
                                        Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = "Undo HTML ink")
                                    }
                                    IconButton(onClick = { showInkStrokes = !showInkStrokes }) {
                                        Icon(
                                            if (showInkStrokes) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                            contentDescription = "Toggle ink visibility"
                                        )
                                    }
                                    IconButton(
                                        onClick = { committedInkStrokes.clear() },
                                        enabled = committedInkStrokes.isNotEmpty()
                                    ) {
                                        Icon(Icons.Default.DeleteSweep, contentDescription = "Clear HTML ink")
                                    }
                                    TextButton(onClick = { isInkOverlayActive = false }) {
                                        Text("Done")
                                    }
                                }
                            }
                        }

                        val activeCustomView = customFullscreenView
                        if (activeCustomView != null) {
                            AndroidView(
                                factory = { activeCustomView },
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Color.Black)
                            )
                        }

                        if (isFullscreen || activeCustomView != null) {
                            Surface(
                                onClick = {
                                    if (activeCustomView != null) {
                                        customViewCallback?.onCustomViewHidden()
                                        customFullscreenView = null
                                        customViewCallback = null
                                    }
                                    isFullscreen = false
                                },
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.86f),
                                shadowElevation = 6.dp,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(top = 12.dp, end = 12.dp)
                                    .minimumInteractiveComponentSize()
                                    .testTag("html_exit_fullscreen_pill")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.FullscreenExit,
                                        contentDescription = "Exit Full Screen",
                                        tint = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = "Exit Full",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }

                if (showCodeSplit) {
                    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                        val sideBySide = maxWidth >= 680.dp

                        @Composable
                        fun CodeAndConsolePane(paneMod: Modifier) {
                            Surface(
                                color = MaterialTheme.colorScheme.surface,
                                modifier = paneMod
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Live HTML / CSS / JS",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Row(
                                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            IconButton(
                                                onClick = {
                                                    replaceHtmlLauncher.launch(arrayOf("text/html", "application/xhtml+xml", "text/plain", "*/*"))
                                                },
                                                modifier = Modifier.testTag("html_editor_import_button")
                                            ) {
                                                Icon(Icons.Default.UploadFile, contentDescription = "Import HTML into editor", modifier = Modifier.size(18.dp))
                                            }
                                            IconButton(
                                                onClick = {
                                                    exportHtmlLauncher.launch(HtmlUtils.sanitizeHtmlFileName(uiState.title))
                                                },
                                                modifier = Modifier.testTag("html_editor_export_button")
                                            ) {
                                                Icon(Icons.Default.Download, contentDescription = "Export edited HTML", modifier = Modifier.size(18.dp))
                                            }
                                            FilterChip(
                                                selected = showConsoleDrawer,
                                                onClick = { showConsoleDrawer = !showConsoleDrawer },
                                                leadingIcon = { Icon(Icons.Default.Terminal, contentDescription = null, modifier = Modifier.size(15.dp)) },
                                                label = { Text("Console (${consoleLogs.size})") },
                                                modifier = Modifier.testTag("html_console_toggle")
                                            )
                                            Button(
                                                onClick = {
                                                    viewModel.saveEditedHtmlSource(editedSource) { ok ->
                                                        scope.launch {
                                                            snackbarHostState.showSnackbar(
                                                                if (ok) "Saved & reloaded live preview" else "Failed to save HTML"
                                                            )
                                                        }
                                                    }
                                                },
                                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                                modifier = Modifier.testTag("html_live_run_button")
                                            ) {
                                                Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("Run & Save")
                                            }
                                        }
                                    }

                                    OutlinedTextField(
                                        value = editedSource,
                                        onValueChange = { editedSource = it },
                                        textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .weight(1f)
                                            .testTag("html_live_source_input")
                                    )

                                    AnimatedVisibility(visible = showConsoleDrawer) {
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = Color(0xFF141820),
                                            border = BorderStroke(1.dp, Color(0xFF2B3242)),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(128.dp)
                                        ) {
                                            Column(modifier = Modifier.fillMaxSize().padding(8.dp)) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Text(
                                                        text = "JS CONSOLE",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = FontWeight.Bold,
                                                        color = Color(0xFF94A3B8)
                                                    )
                                                    Text(
                                                        text = "Clear",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = Color(0xFF6B98FF),
                                                        modifier = Modifier.clickable { consoleLogs.clear() }
                                                    )
                                                }
                                                Spacer(Modifier.height(4.dp))
                                                if (consoleLogs.isEmpty()) {
                                                    Text(
                                                        text = "No console output yet. Call console.log(...) in your script.",
                                                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                                                        color = Color(0xFF64748B)
                                                    )
                                                } else {
                                                    LazyColumn(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                                        items(consoleLogs) { entry ->
                                                            val lvlColor = when (entry.level) {
                                                                "ERR" -> Color(0xFFF87171)
                                                                "WARN" -> Color(0xFFFBBF24)
                                                                else -> Color(0xFF60A5FA)
                                                            }
                                                            Text(
                                                                text = "[${entry.level}:${entry.line}] ${entry.message}",
                                                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                                                                color = lvlColor
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        if (sideBySide) {
                            Row(modifier = Modifier.fillMaxSize()) {
                                CodeAndConsolePane(Modifier.weight(0.46f).fillMaxHeight())
                                VerticalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
                                HtmlWebAndInkPane(Modifier.weight(0.54f).fillMaxHeight())
                            }
                        } else {
                            Column(modifier = Modifier.fillMaxSize()) {
                                HtmlWebAndInkPane(Modifier.weight(0.54f).fillMaxWidth())
                                HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
                                CodeAndConsolePane(Modifier.weight(0.46f).fillMaxWidth())
                            }
                        }
                    }
                } else {
                    HtmlWebAndInkPane(Modifier.fillMaxSize())
                }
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

    if (showAiCoachSheet) {
        val telemetry = remember(uiState.savedLocalStorageJson) {
            SscStudyTelemetryParser.summarizeLocalStorage(uiState.savedLocalStorageJson)
        }
        val errLogs = remember(consoleLogs.size) {
            consoleLogs.filter { it.level == "ERR" }.map { "[L${it.line}] ${it.message}" }
        }
        HtmlAiCoachSheet(
            documentTitle = uiState.title,
            telemetry = telemetry,
            aiState = aiState,
            htmlSizeChars = uiState.htmlContent.length,
            consoleErrors = errLogs,
            undoEditCount = uiState.undoEditCount,
            onEditHtml = { instruction ->
                consoleLogs.clear()
                viewModel.applyAiHtmlEdit(
                    instruction = instruction,
                    consoleErrors = errLogs
                )
            },
            onUndoHtmlEdit = {
                viewModel.undoLastHtmlEdit { ok, label ->
                    scope.launch {
                        snackbarHostState.showSnackbar(
                            if (ok) "Reverted: ${label.orEmpty()}" else "Could not revert HTML"
                        )
                    }
                }
            },
            onAnalyzeAttempts = {
                val statsJson = JSONObject().apply {
                    put("attemptsCount", telemetry.attemptsCount)
                    put("correctCount", telemetry.correctCount)
                    put("wrongCount", telemetry.wrongCount)
                    put("accuracyPercent", telemetry.accuracyPercent)
                    put("weakCount", telemetry.weakCount)
                    put("masteredCount", telemetry.masteredCount)
                    put("readCount", telemetry.readCount)
                    put("bookmarkCount", telemetry.bookmarkCount)
                }.toString()
                viewModel.analyzeStudyProgress(statsJson)
            },
            onGenerateChapterFacts = { subj, chap ->
                viewModel.generateLineFactsAndQuiz(
                    subjectName = subj,
                    chapterName = chap
                )
            },
            onAskQuestion = { q ->
                val ctx = "Attempts: ${telemetry.attemptsCount}, Accuracy: ${telemetry.accuracyPercent}%, Weak: ${telemetry.weakCount}, Mastered: ${telemetry.masteredCount}, Read: ${telemetry.readCount}"
                viewModel.askStudyCoach(
                    title = "Gemini AI Answer",
                    userPrompt = q,
                    telemetryContext = ctx
                )
            },
            onDismiss = { showAiCoachSheet = false }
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
    val headIdx = rawHtml.indexOf("<head>", ignoreCase = true)
    if (headIdx >= 0) {
        val insertAt = headIdx + "<head>".length
        return rawHtml.substring(0, insertAt) + "\n" + seedScript + rawHtml.substring(insertAt)
    }
    val bodyIdx = rawHtml.indexOf("<body>", ignoreCase = true)
    if (bodyIdx >= 0) {
        val insertAt = bodyIdx + "<body>".length
        return rawHtml.substring(0, insertAt) + "\n" + seedScript + rawHtml.substring(insertAt)
    }
    return "$seedScript\n$rawHtml"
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
    enableBridgeObserver: Boolean,
): String {
    val quotedDom = JSONObject.quote(domStateJson.ifBlank { "{}" })
    val themeJs = buildThemeInjectJs(theme)
    val baseRestore = """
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
    """.trimIndent()
    if (!enableBridgeObserver) {
        return "$baseRestore\n})();"
    }
    return """
          $baseRestore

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
