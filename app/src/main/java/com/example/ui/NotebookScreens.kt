package com.example.ui

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.DriveFileMove
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.NoteAdd
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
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
import com.example.data.DrawingSerializer
import com.example.model.CanvasStyle
import com.example.model.DrawingTool
import com.example.model.EraserMode
import com.example.model.NotebookFolderSummary
import com.example.model.NotebookSummary
import com.example.model.PersonalizationSettings
import com.example.model.SavedPenPreset
import com.example.model.ShapeType
import com.example.model.StylusQuickMenuAction
import com.example.ui.canvas.PanDrawCanvas
import com.example.ui.components.ActivePopover
import com.example.ui.components.BottomStudioDock
import com.example.ui.components.ColorPalettePopoverContent
import com.example.ui.components.HandwritingAutoCorrectBanner
import com.example.ui.components.LassoSelectionActionBar
import com.example.ui.components.PenShortcutRingOverlay
import com.example.ui.components.ShapesPopoverContent
import com.example.ui.components.StickersPopoverContent
import com.example.ui.components.StickyNoteDialog
import com.example.ui.components.StrokeWidthPopoverContent
import com.example.ui.components.StudioIconButton
import com.example.ui.components.StudioPillSurface
import com.example.ui.components.StudioPopoverContainer
import com.example.ui.components.TextAnnotationDialog
import com.example.ui.theme.InkSwatchPalette
import com.example.util.ImageUtils
import com.example.viewmodel.NotebookViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date
import kotlin.math.roundToInt

@Composable
fun NotebooksLibraryTab(
    notebooks: List<NotebookSummary>,
    onCreateNotebook: (title: String, subject: String, coverColorArgb: Int, defaultStyle: CanvasStyle, folderId: Long?) -> Unit,
    onRenameNotebook: (id: Long, title: String, subject: String, coverColorArgb: Int) -> Unit,
    onDeleteNotebook: (Long) -> Unit,
    onOpenNotebook: (Long) -> Unit,
    folders: List<NotebookFolderSummary> = emptyList(),
    onCreateFolder: (name: String, colorArgb: Int) -> Unit = { _, _ -> },
    onRenameFolder: (folderId: Long, name: String) -> Unit = { _, _ -> },
    onDeleteFolder: (Long) -> Unit = {},
    onMoveNotebookToFolder: (notebookId: Long, folderId: Long?) -> Unit = { _, _ -> },
    onToggleFavoriteNotebook: (Long) -> Unit = {},
    onDuplicateNotebook: (Long) -> Unit = {},
    @Suppress("UNUSED_PARAMETER") isPremium: Boolean = false,
    onMergeFolderPdf: ((folderId: Long, folderName: String) -> Unit)? = null,
    @Suppress("UNUSED_PARAMETER") onOpenPremium: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedFolderId by remember { mutableStateOf<Long?>(null) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var showCreateFolderDialog by remember { mutableStateOf(false) }
    var renamingFolder by remember { mutableStateOf<NotebookFolderSummary?>(null) }
    var pendingDeleteFolder by remember { mutableStateOf<NotebookFolderSummary?>(null) }
    var editingNotebook by remember { mutableStateOf<NotebookSummary?>(null) }
    var movingNotebook by remember { mutableStateOf<NotebookSummary?>(null) }
    var pendingDeleteNotebook by remember { mutableStateOf<NotebookSummary?>(null) }

    val filtered = remember(notebooks, searchQuery, selectedFolderId) {
        notebooks.filter { nb ->
            val matchesFolder = selectedFolderId == null || nb.folderId == selectedFolderId
            val matchesQuery = searchQuery.isBlank() ||
                nb.title.contains(searchQuery, ignoreCase = true) ||
                nb.subject.contains(searchQuery, ignoreCase = true)
            matchesFolder && matchesQuery
        }
    }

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
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = stringResource(R.string.tab_notebooks),
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Multi-page handwriting notebooks organized in folders & PDF export",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.width(8.dp))
                OutlinedButton(
                    onClick = { showCreateFolderDialog = true },
                    modifier = Modifier.testTag("create_folder_button")
                ) {
                    Icon(Icons.Default.CreateNewFolder, contentDescription = "Create folder", modifier = Modifier.size(18.dp))
                }
                Spacer(Modifier.width(8.dp))
                Button(
                    onClick = { showCreateDialog = true },
                    modifier = Modifier.testTag("create_notebook_button")
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.notebook_create_button))
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilterChip(
                    selected = selectedFolderId == null,
                    onClick = { selectedFolderId = null },
                    label = { Text("All Notes") },
                    modifier = Modifier.testTag("folder_chip_all")
                )
                folders.forEach { folder ->
                    FilterChip(
                        selected = selectedFolderId == folder.id,
                        onClick = {
                            selectedFolderId = if (selectedFolderId == folder.id) null else folder.id
                        },
                        leadingIcon = { Icon(Icons.Default.Folder, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text("${folder.name} (${folder.notebookCount})") },
                        trailingIcon = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = { renamingFolder = folder },
                                    modifier = Modifier.size(20.dp)
                                ) {
                                    Icon(Icons.Default.Edit, contentDescription = "Rename folder", modifier = Modifier.size(13.dp))
                                }
                                IconButton(
                                    onClick = { pendingDeleteFolder = folder },
                                    modifier = Modifier.size(20.dp)
                                ) {
                                    Icon(Icons.Default.DeleteOutline, contentDescription = "Delete folder", modifier = Modifier.size(14.dp))
                                }
                            }
                        },
                        modifier = Modifier.testTag("folder_chip_${folder.id}")
                    )
                }
                val activeFolder = folders.firstOrNull { it.id == selectedFolderId }
                if (activeFolder != null && onMergeFolderPdf != null) {
                    OutlinedButton(
                        onClick = { onMergeFolderPdf(activeFolder.id, activeFolder.name) },
                        modifier = Modifier.testTag("merge_folder_pdf_button")
                    ) {
                        Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Merge Folder PDF")
                    }
                }
            }

            if (notebooks.isNotEmpty()) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search notebooks by title or subject...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth().widthIn(max = 520.dp)
                )
            }

            if (filtered.isEmpty()) {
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
                            imageVector = Icons.AutoMirrored.Filled.MenuBook,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(48.dp)
                        )
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = stringResource(R.string.notebook_empty_title),
                            style = MaterialTheme.typography.titleLarge
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = stringResource(R.string.notebook_empty_desc),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.widthIn(max = 420.dp)
                        )
                        Spacer(Modifier.height(18.dp))
                        OutlinedButton(onClick = { showCreateDialog = true }) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.notebook_create_button))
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
                    items(filtered, key = { it.id }) { nb ->
                        NotebookCard(
                            notebook = nb,
                            onOpen = { onOpenNotebook(nb.id) },
                            onToggleFavorite = { onToggleFavoriteNotebook(nb.id) },
                            onRename = { editingNotebook = nb },
                            onDuplicate = { onDuplicateNotebook(nb.id) },
                            onMoveToFolder = { movingNotebook = nb },
                            onDelete = { pendingDeleteNotebook = nb }
                        )
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        NotebookEditorDialog(
            dialogTitle = "New Notebook",
            initialTitle = "",
            initialSubject = "Study Notes",
            initialColorArgb = InkSwatchPalette[1].toArgb(),
            showTemplatePicker = true,
            onConfirm = { title, subject, colorArgb, style ->
                showCreateDialog = false
                onCreateNotebook(title, subject, colorArgb, style, selectedFolderId)
            },
            onDismiss = { showCreateDialog = false }
        )
    }

    if (showCreateFolderDialog) {
        var folderName by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCreateFolderDialog = false },
            title = { Text("New Folder") },
            text = {
                OutlinedTextField(
                    value = folderName,
                    onValueChange = { folderName = it },
                    label = { Text("Folder name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("folder_name_input")
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val trimmed = folderName.trim()
                        if (trimmed.isNotEmpty()) {
                            onCreateFolder(trimmed, InkSwatchPalette[1].toArgb())
                        }
                        showCreateFolderDialog = false
                    },
                    modifier = Modifier.testTag("confirm_folder_button")
                ) { Text("Create") }
            },
            dismissButton = {
                TextButton(onClick = { showCreateFolderDialog = false }) {
                    Text(stringResource(R.string.clear_dialog_cancel))
                }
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
                TextButton(onClick = { renamingFolder = null }) {
                    Text(stringResource(R.string.clear_dialog_cancel))
                }
            }
        )
    }

    pendingDeleteFolder?.let { folder ->
        AlertDialog(
            onDismissRequest = { pendingDeleteFolder = null },
            title = { Text("Delete folder \"${folder.name}\"?") },
            text = { Text("Notebooks inside this folder will stay in All Notes and will not be deleted.") },
            confirmButton = {
                Button(
                    onClick = {
                        if (selectedFolderId == folder.id) selectedFolderId = null
                        onDeleteFolder(folder.id)
                        pendingDeleteFolder = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("Delete Folder") }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteFolder = null }) {
                    Text(stringResource(R.string.clear_dialog_cancel))
                }
            }
        )
    }

    movingNotebook?.let { nb ->
        AlertDialog(
            onDismissRequest = { movingNotebook = null },
            title = { Text("Move \"${nb.title}\"") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (nb.folderId == null) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                onMoveNotebookToFolder(nb.id, null)
                                movingNotebook = null
                            }
                    ) {
                        Text("No Folder (All Notes)", modifier = Modifier.padding(12.dp), style = MaterialTheme.typography.bodyMedium)
                    }
                    folders.forEach { folder ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (nb.folderId == folder.id) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    onMoveNotebookToFolder(nb.id, folder.id)
                                    movingNotebook = null
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Default.Folder, contentDescription = null, modifier = Modifier.size(18.dp))
                                Text(folder.name, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { movingNotebook = null }) { Text(stringResource(R.string.clear_dialog_cancel)) }
            }
        )
    }

    pendingDeleteNotebook?.let { nb ->
        AlertDialog(
            onDismissRequest = { pendingDeleteNotebook = null },
            title = { Text("Delete \"${nb.title}\"?") },
            text = { Text("This permanently deletes the notebook and all ${nb.pageCount} pages.") },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteNotebook(nb.id)
                        pendingDeleteNotebook = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteNotebook = null }) {
                    Text(stringResource(R.string.clear_dialog_cancel))
                }
            }
        )
    }

    editingNotebook?.let { nb ->
        NotebookEditorDialog(
            dialogTitle = "Rename Notebook",
            initialTitle = nb.title,
            initialSubject = nb.subject,
            initialColorArgb = nb.coverColorArgb,
            showTemplatePicker = false,
            onConfirm = { title, subject, colorArgb, _ ->
                editingNotebook = null
                onRenameNotebook(nb.id, title, subject, colorArgb)
            },
            onDismiss = { editingNotebook = null }
        )
    }
}

@Composable
private fun NotebookCard(
    notebook: NotebookSummary,
    onOpen: () -> Unit,
    onToggleFavorite: () -> Unit,
    onRename: () -> Unit,
    onDuplicate: () -> Unit,
    onMoveToFolder: () -> Unit,
    onDelete: () -> Unit,
) {
    val dateStr = remember(notebook.updatedAt) {
        DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(notebook.updatedAt))
    }
    val spineColor = Color(notebook.coverColorArgb)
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
            .testTag("notebook_card_${notebook.id}")
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(width = 14.dp, height = 56.dp)
                    .clip(RoundedCornerShape(7.dp))
                    .background(spineColor)
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = notebook.title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${notebook.subject} • ${notebook.pageCount} page${if (notebook.pageCount == 1) "" else "s"}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = dateStr,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(
                onClick = onToggleFavorite,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Icon(
                    imageVector = if (notebook.isFavorite) Icons.Default.Star else Icons.Default.StarBorder,
                    contentDescription = "Favorite notebook",
                    tint = if (notebook.isFavorite) Color(0xFFD99126) else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Box {
                IconButton(
                    onClick = { menuExpanded = true },
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(Icons.Default.MoreVert, contentDescription = "Notebook actions")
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
                        text = { Text("Duplicate") },
                        leadingIcon = { Icon(Icons.Default.ContentCopy, contentDescription = null) },
                        onClick = {
                            menuExpanded = false
                            onDuplicate()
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
private fun NotebookEditorDialog(
    dialogTitle: String,
    initialTitle: String,
    initialSubject: String,
    initialColorArgb: Int,
    showTemplatePicker: Boolean,
    onConfirm: (title: String, subject: String, colorArgb: Int, defaultStyle: CanvasStyle) -> Unit,
    onDismiss: () -> Unit,
) {
    var title by remember { mutableStateOf(initialTitle) }
    var subject by remember { mutableStateOf(initialSubject) }
    var colorArgb by remember { mutableIntStateOf(initialColorArgb) }
    var selectedStyle by remember { mutableStateOf(CanvasStyle.RULED) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(dialogTitle) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Notebook title") },
                    placeholder = { Text("e.g. Organic Chemistry") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("notebook_title_input")
                )
                OutlinedTextField(
                    value = subject,
                    onValueChange = { subject = it },
                    label = { Text("Subject / Folder") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("notebook_subject_input")
                )
                Text("Cover Color", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    InkSwatchPalette.drop(1).take(6).forEach { swatch ->
                        val argb = swatch.toArgb()
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(swatch)
                                .border(
                                    width = if (colorArgb == argb) 3.dp else 1.dp,
                                    color = if (colorArgb == argb) MaterialTheme.colorScheme.onSurface else Color.Transparent,
                                    shape = CircleShape
                                )
                                .clickable { colorArgb = argb }
                        )
                    }
                }
                if (showTemplatePicker) {
                    Text("Default Page Background", style = MaterialTheme.typography.labelLarge)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val options = listOf(
                            CanvasStyle.RULED to "Ruled",
                            CanvasStyle.DOT_GRID to "Dots",
                            CanvasStyle.DRAFT_GRID to "Grid",
                            CanvasStyle.PAPER to "Blank",
                            CanvasStyle.DARK_BOARD to "Dark"
                        )
                        options.forEach { (style, label) ->
                            FilterChip(
                                selected = selectedStyle == style,
                                onClick = { selectedStyle = style },
                                label = { Text(label) }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(title, subject, colorArgb, selectedStyle) },
                modifier = Modifier.testTag("confirm_notebook_button")
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.clear_dialog_cancel))
            }
        }
    )
}

@Composable
fun NotebookEditorScreen(
    viewModel: NotebookViewModel,
    snackbarHostState: SnackbarHostState,
    onNavigateBack: () -> Unit,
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
    var isToolbarMinimized by remember { mutableStateOf(false) }
    var isUiHidden by remember { mutableStateOf(false) }
    var isCanvasLocked by remember { mutableStateOf(false) }
    var isDrawingVisible by remember { mutableStateOf(true) }
    var showBackgroundDialog by remember { mutableStateOf(false) }
    var showClearDialog by remember { mutableStateOf(false) }
    var showPagesModal by remember { mutableStateOf(false) }
    var showRenameNotebookDialog by remember { mutableStateOf(false) }
    var pendingDeletePageIndex by remember { mutableStateOf<Int?>(null) }
    var showShortcutRing by remember { mutableStateOf(false) }
    var shortcutRingAnchor by remember { mutableStateOf<Offset?>(null) }
    var dockDragOffset by remember { mutableStateOf(Offset.Zero) }

    val insertImageLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val bmp = ImageUtils.loadBitmapFromUri(context, uri)
                if (bmp != null) {
                    viewModel.insertImageOnPage(context, bmp)
                } else {
                    snackbarHostState.showSnackbar("Could not load selected image")
                }
            }
        }
    }

    LaunchedEffect(settings.handwritingLanguageTag) {
        viewModel.setHandwritingLanguageTag(settings.handwritingLanguageTag)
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

    BackHandler {
        when {
            uiState.pendingStickyDraft != null -> viewModel.dismissStickyDraft()
            uiState.pendingTextDraft != null -> viewModel.dismissTextDraft()
            showPagesModal -> showPagesModal = false
            showRenameNotebookDialog -> showRenameNotebookDialog = false
            pendingDeletePageIndex != null -> pendingDeletePageIndex = null
            showShortcutRing -> showShortcutRing = false
            showBackgroundDialog -> showBackgroundDialog = false
            showClearDialog -> showClearDialog = false
            activePopover != ActivePopover.NONE -> activePopover = ActivePopover.NONE
            isUiHidden -> isUiHidden = false
            else -> {
                viewModel.flushSaveNow()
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
                layers = uiState.layers,
                elements = uiState.elements,
                activeElement = uiState.activeElement,
                activeTool = uiState.activeTool,
                canvasStyle = uiState.canvasStyle,
                zoom = uiState.zoom,
                panOffset = uiState.panOffset,
                overlayPhoto = null,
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
                lassoSelection = uiState.lassoSelection,
                lassoPolygon = uiState.lassoPolygon,
                rulerState = uiState.rulerState,
                isFullscreen = isUiHidden,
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
                onTapSticky = { pt ->
                    if (activePopover != ActivePopover.NONE) activePopover = ActivePopover.NONE
                    viewModel.openStickyDraftAt(pt)
                },
                onLockedAttempt = {
                    scope.launch { snackbarHostState.showSnackbar("Notebook page locked") }
                },
                onTwoFingerUndo = viewModel::undo,
                onThreeFingerRedo = viewModel::redo,
                onStraightenActiveStroke = viewModel::straightenActiveStroke,
                onOpenShortcutRing = { pt ->
                    shortcutRingAnchor = pt
                    showShortcutRing = true
                },
                onMoveRuler = viewModel::moveRuler,
                onExpireLasers = viewModel::expireOldLaserStrokes
            )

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
                            testTag = "notebook_fullscreen_quick_menu_button"
                        )
                        StudioIconButton(
                            icon = Icons.Default.FullscreenExit,
                            contentDescription = stringResource(R.string.action_show_ui),
                            onClick = { isUiHidden = false },
                            testTag = "notebook_show_ui_button"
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

            // Top Bar + Page Switcher Strip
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
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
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
                            contentDescription = "Back to Notebooks",
                            onClick = {
                                viewModel.flushSaveNow()
                                onNavigateBack()
                            },
                            testTag = "notebook_back_button"
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { showRenameNotebookDialog = true }
                                .padding(horizontal = 6.dp, vertical = 4.dp)
                                .testTag("notebook_title_rename_button")
                        ) {
                            Text(
                                text = uiState.title,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.widthIn(max = if (isTabletLayout) 200.dp else 100.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = "Rename notebook",
                                modifier = Modifier.size(14.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        StudioIconButton(
                            icon = Icons.AutoMirrored.Filled.Undo,
                            contentDescription = stringResource(R.string.action_undo),
                            enabled = uiState.canUndo,
                            onClick = viewModel::undo,
                            testTag = "notebook_undo_button"
                        )
                        StudioIconButton(
                            icon = Icons.AutoMirrored.Filled.Redo,
                            contentDescription = stringResource(R.string.action_redo),
                            enabled = uiState.canRedo,
                            onClick = viewModel::redo,
                            testTag = "notebook_redo_button"
                        )
                        StudioIconButton(
                            icon = Icons.Default.Tune,
                            contentDescription = "Page background",
                            onClick = { showBackgroundDialog = true },
                            testTag = "notebook_background_button"
                        )
                        StudioIconButton(
                            icon = Icons.Default.Layers,
                            contentDescription = "Manage pages",
                            onClick = { showPagesModal = true },
                            testTag = "notebook_pages_manager_button"
                        )
                        StudioIconButton(
                            icon = Icons.Default.NoteAdd,
                            contentDescription = "Add page",
                            onClick = viewModel::addPage,
                            testTag = "notebook_add_page_button"
                        )
                        StudioIconButton(
                            icon = Icons.Default.Share,
                            contentDescription = "Share notebook as PDF",
                            onClick = {
                                viewModel.exportCurrentNotebookAsPdf { result ->
                                    val uri = result?.shareUri
                                    if (uri != null) {
                                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                            type = "application/pdf"
                                            putExtra(Intent.EXTRA_STREAM, uri)
                                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                        }
                                        context.startActivity(Intent.createChooser(shareIntent, "Share Notebook PDF"))
                                    } else {
                                        scope.launch { snackbarHostState.showSnackbar("Could not export notebook PDF") }
                                    }
                                }
                            },
                            testTag = "notebook_share_pdf_button"
                        )
                        StudioIconButton(
                            icon = Icons.Default.DeleteSweep,
                            contentDescription = "Clear page",
                            onClick = { showClearDialog = true },
                            testTag = "notebook_clear_page_button"
                        )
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
                        testTag = "notebook_fullscreen_button"
                    )
                }
                }

                // Multi-page selector pills + Auto-saved status
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    uiState.pages.forEachIndexed { index, _ ->
                        val selected = index == uiState.activePageIndex
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (selected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.surface.copy(alpha = 0.88f)
                            },
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { viewModel.selectPage(index) }
                                .testTag("notebook_page_chip_${index + 1}")
                        ) {
                            Text(
                                text = "Page ${index + 1}",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }

                    if (uiState.pages.size > 1) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { pendingDeletePageIndex = uiState.activePageIndex }
                        ) {
                            Icon(
                                imageVector = Icons.Default.DeleteOutline,
                                contentDescription = "Delete active page",
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp).size(16.dp)
                            )
                        }
                    }

                    AnimatedVisibility(visible = uiState.lastSavedAt != null, enter = fadeIn(), exit = fadeOut()) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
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
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        }
                    }
                }
            }
            }

            // Bottom Drawing Dock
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
                    uiState.pendingHandwriting?.let { pending ->
                        HandwritingAutoCorrectBanner(
                            pending = pending,
                            onAccept = { edited -> viewModel.acceptPendingHandwriting(edited) },
                            onDismiss = viewModel::dismissPendingHandwriting,
                            modifier = Modifier.padding(bottom = 8.dp)
                        )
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
                        showStickyTool = true,
                        onInsertImage = {
                            activePopover = ActivePopover.NONE
                            insertImageLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        onToggleFullscreen = {
                            activePopover = ActivePopover.NONE
                            isUiHidden = true
                        }
                    )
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
                            StylusQuickMenuAction.RULER -> viewModel.toggleRuler()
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
        }
    }

    uiState.pendingTextDraft?.let { draft ->
        TextAnnotationDialog(
            draft = draft,
            onConfirm = viewModel::commitTextDraft,
            onDismiss = viewModel::dismissTextDraft
        )
    }

    uiState.pendingStickyDraft?.let { draft ->
        StickyNoteDialog(
            draft = draft,
            onConfirm = viewModel::commitStickyDraft,
            onDismiss = viewModel::dismissStickyDraft
        )
    }

    if (showRenameNotebookDialog) {
        var newTitle by remember(uiState.title) { mutableStateOf(uiState.title) }
        var newSubject by remember(uiState.subject) { mutableStateOf(uiState.subject) }
        AlertDialog(
            onDismissRequest = { showRenameNotebookDialog = false },
            title = { Text("Rename Notebook") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = newTitle,
                        onValueChange = { newTitle = it },
                        label = { Text("Notebook title") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = newSubject,
                        onValueChange = { newSubject = it },
                        label = { Text("Subject") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val nbId = uiState.notebookId
                        if (nbId != null) {
                            viewModel.renameNotebook(nbId, newTitle, newSubject, InkSwatchPalette[1].toArgb())
                        }
                        showRenameNotebookDialog = false
                    }
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showRenameNotebookDialog = false }) {
                    Text(stringResource(R.string.clear_dialog_cancel))
                }
            }
        )
    }

    if (showPagesModal) {
        AlertDialog(
            onDismissRequest = { showPagesModal = false },
            title = { Text("Pages (${uiState.pages.size})") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                viewModel.addPage()
                                showPagesModal = false
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.NoteAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Add Page")
                        }
                        OutlinedButton(
                            onClick = {
                                viewModel.duplicateCurrentPage()
                                showPagesModal = false
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Duplicate")
                        }
                    }
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 320.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        itemsIndexed(uiState.pages, key = { _, p -> p.id }) { index, page ->
                            val isSelected = index == uiState.activePageIndex
                            val itemCount = remember(page.payloadJson, isSelected, uiState.elements.size) {
                                if (isSelected) uiState.elements.size
                                else runCatching { DrawingSerializer.decode(page.payloadJson)?.elements?.size ?: 0 }.getOrDefault(0)
                            }
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                                border = if (isSelected) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable {
                                        viewModel.selectPage(index)
                                        showPagesModal = false
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(width = 32.dp, height = 40.dp)
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(
                                                if (page.canvasStyle == CanvasStyle.DARK_BOARD || page.canvasStyle == CanvasStyle.BLUEPRINT)
                                                    Color(0xFF1E293B) else Color(0xFFFAF8F2)
                                            )
                                            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f), RoundedCornerShape(6.dp)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "${index + 1}",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = if (page.canvasStyle == CanvasStyle.DARK_BOARD || page.canvasStyle == CanvasStyle.BLUEPRINT)
                                                Color.White else Color.Black
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("Page ${index + 1}", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                                        Text(
                                            text = "${page.canvasStyle.name.lowercase().replace('_', ' ')} • $itemCount items",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    IconButton(
                                        onClick = { viewModel.reorderPages(index, index - 1) },
                                        enabled = index > 0,
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(Icons.Default.ArrowUpward, contentDescription = "Move page up", modifier = Modifier.size(16.dp))
                                    }
                                    IconButton(
                                        onClick = { viewModel.reorderPages(index, index + 1) },
                                        enabled = index < uiState.pages.lastIndex,
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(Icons.Default.ArrowDownward, contentDescription = "Move page down", modifier = Modifier.size(16.dp))
                                    }
                                    IconButton(
                                        onClick = { viewModel.duplicatePageAt(index) },
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(Icons.Default.ContentCopy, contentDescription = "Duplicate page", modifier = Modifier.size(16.dp))
                                    }
                                    if (uiState.pages.size > 1) {
                                        IconButton(
                                            onClick = { pendingDeletePageIndex = index },
                                            modifier = Modifier.size(32.dp)
                                        ) {
                                            Icon(Icons.Default.DeleteOutline, contentDescription = "Delete page", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(16.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showPagesModal = false }) { Text("Done") }
            }
        )
    }

    pendingDeletePageIndex?.let { pageIdx ->
        AlertDialog(
            onDismissRequest = { pendingDeletePageIndex = null },
            title = { Text("Delete Page ${pageIdx + 1}?") },
            text = { Text("This permanently deletes Page ${pageIdx + 1} from this notebook.") },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deletePageAt(pageIdx)
                        pendingDeletePageIndex = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeletePageIndex = null }) {
                    Text(stringResource(R.string.clear_dialog_cancel))
                }
            }
        )
    }

    if (showBackgroundDialog) {
        AlertDialog(
            onDismissRequest = { showBackgroundDialog = false },
            title = { Text("Page Background & Ruler") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    val styles = listOf(
                        CanvasStyle.PAPER to stringResource(R.string.canvas_paper),
                        CanvasStyle.RULED to stringResource(R.string.canvas_ruled),
                        CanvasStyle.DRAFT_GRID to stringResource(R.string.canvas_grid),
                        CanvasStyle.DOT_GRID to stringResource(R.string.canvas_dots),
                        CanvasStyle.ISOMETRIC to "Isometric",
                        CanvasStyle.CORNELL to "Cornell Notes",
                        CanvasStyle.MUSIC_STAFF to "Music Staff",
                        CanvasStyle.BLUEPRINT to stringResource(R.string.canvas_blueprint),
                        CanvasStyle.DARK_BOARD to stringResource(R.string.canvas_dark),
                    )
                    styles.forEach { (style, label) ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (uiState.canvasStyle == style) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable {
                                    viewModel.changePageBackground(style)
                                    showBackgroundDialog = false
                                }
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                            )
                        }
                    }
                    OutlinedButton(
                        onClick = {
                            viewModel.toggleRuler()
                            showBackgroundDialog = false
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(if (uiState.rulerState.isVisible) "Hide Interactive Ruler" else "Show Interactive Ruler")
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showBackgroundDialog = false }) {
                    Text(stringResource(R.string.clear_dialog_cancel))
                }
            }
        )
    }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            title = { Text("Clear Page ${uiState.activePageIndex + 1}?") },
            text = { Text("Erase all strokes and text on this notebook page? You can undo this action.") },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.clearPageInk()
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
}
