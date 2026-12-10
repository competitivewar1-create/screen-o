package com.example.ui

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Collections
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Screenshot
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items as lazyListItems
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Videocam
import com.example.model.CaptureKind
import com.example.model.OverlayCaptureItem
import com.example.model.RecordedLessonItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.text.DateFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class CaptureFilter { ALL, SCREEN, PAPER, VIDEOS }

@Composable
fun CaptureVaultScreen(
    captures: List<OverlayCaptureItem>,
    recordings: List<RecordedLessonItem> = emptyList(),
    snackbarHostState: SnackbarHostState,
    onRenameCapture: (String, String) -> Unit,
    onDeleteCapture: (String) -> Unit,
    onSaveToPhotos: (OverlayCaptureItem) -> Unit,
    onShareImage: (OverlayCaptureItem) -> Unit,
    onAnnotateInWhiteboard: (OverlayCaptureItem) -> Unit,
    onCreatePdf: (title: String, orderedItems: List<OverlayCaptureItem>, openInStudio: Boolean) -> Unit,
    onPlayRecording: (RecordedLessonItem) -> Unit = {},
    onShareRecording: (RecordedLessonItem) -> Unit = {},
    onDeleteRecording: (String) -> Unit = {},
    onStartOverlay: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBack)

    var filter by remember { mutableStateOf(CaptureFilter.ALL) }
    val selectedOrderIds = remember { mutableStateListOf<String>() }
    var previewItem by remember { mutableStateOf<OverlayCaptureItem?>(null) }
    var renameTarget by remember { mutableStateOf<OverlayCaptureItem?>(null) }
    var showPdfDialog by remember { mutableStateOf(false) }

    val filteredCaptures = remember(captures, filter) {
        when (filter) {
            CaptureFilter.ALL -> captures
            CaptureFilter.SCREEN -> captures.filter { it.kind == CaptureKind.SCREEN }
            CaptureFilter.PAPER -> captures.filter { it.kind == CaptureKind.PAPER }
            CaptureFilter.VIDEOS -> emptyList()
        }
    }

    val captureMap = remember(captures) { captures.associateBy { it.id } }
    val selectedItemsOrdered = remember(selectedOrderIds.toList(), captureMap) {
        selectedOrderIds.mapNotNull { captureMap[it] }
    }

    fun toggleSelection(id: String) {
        if (id in selectedOrderIds) {
            selectedOrderIds.remove(id)
        } else {
            selectedOrderIds.add(id)
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        bottomBar = {
            AnimatedVisibility(visible = captures.isNotEmpty() && filter != CaptureFilter.VIDEOS) {
                Surface(
                    tonalElevation = 6.dp,
                    shadowElevation = 6.dp,
                    color = MaterialTheme.colorScheme.surface
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (selectedItemsOrdered.isEmpty()) {
                                    "Tap ✓ on captures or make PDF of all"
                                } else {
                                    "${selectedItemsOrdered.size} page${if (selectedItemsOrdered.size == 1) "" else "s"} selected for PDF"
                                },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (selectedItemsOrdered.isEmpty()) {
                                    "${filteredCaptures.size} ready in this view"
                                } else {
                                    "Ordered #1 to #${selectedItemsOrdered.size}"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (selectedItemsOrdered.isNotEmpty()) {
                            TextButton(onClick = { selectedOrderIds.clear() }) {
                                Text("Clear")
                            }
                        }
                        Button(
                            onClick = {
                                if (selectedItemsOrdered.isEmpty()) {
                                    selectedOrderIds.clear()
                                    selectedOrderIds.addAll(filteredCaptures.map { it.id })
                                }
                                if (selectedOrderIds.isNotEmpty()) {
                                    showPdfDialog = true
                                }
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("capture_vault_make_pdf_button")
                        ) {
                            Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (selectedItemsOrdered.isEmpty()) "All → PDF" else "Make PDF (${selectedItemsOrdered.size})",
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            val gridColumns = when {
                maxWidth >= 920.dp -> 4
                maxWidth >= 620.dp -> 3
                else -> 2
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("capture_vault_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Capture Vault",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${captures.size} shots • ${recordings.size} lesson videos",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (filteredCaptures.isNotEmpty()) {
                        OutlinedButton(
                            onClick = {
                                if (selectedItemsOrdered.size == filteredCaptures.size) {
                                    selectedOrderIds.clear()
                                } else {
                                    selectedOrderIds.clear()
                                    selectedOrderIds.addAll(filteredCaptures.map { it.id })
                                }
                            },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(Icons.Default.SelectAll, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(5.dp))
                            Text(if (selectedItemsOrdered.size == filteredCaptures.size) "None" else "All")
                        }
                    }
                }

                // Filter bar
                val screenCount = remember(captures) { captures.count { it.kind == CaptureKind.SCREEN } }
                val paperCount = remember(captures) { captures.count { it.kind == CaptureKind.PAPER } }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = filter == CaptureFilter.ALL,
                        onClick = { filter = CaptureFilter.ALL },
                        label = { Text("All (${captures.size})") }
                    )
                    FilterChip(
                        selected = filter == CaptureFilter.SCREEN,
                        onClick = { filter = CaptureFilter.SCREEN },
                        label = { Text("Screen ($screenCount)") }
                    )
                    FilterChip(
                        selected = filter == CaptureFilter.PAPER,
                        onClick = { filter = CaptureFilter.PAPER },
                        label = { Text("Paper ($paperCount)") }
                    )
                    FilterChip(
                        selected = filter == CaptureFilter.VIDEOS,
                        onClick = { filter = CaptureFilter.VIDEOS },
                        label = { Text("Videos (${recordings.size})") },
                        modifier = Modifier.testTag("capture_filter_videos")
                    )
                }

                // Selected sequence reorder bar
                AnimatedVisibility(visible = selectedItemsOrdered.isNotEmpty()) {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        itemsIndexed(selectedItemsOrdered, key = { _, item -> "sel_${item.id}" }) { index, item ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.primaryContainer,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = "#${index + 1} ${item.kind.label}",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                    if (index > 0) {
                                        Icon(
                                            imageVector = Icons.Default.ArrowUpward,
                                            contentDescription = "Move earlier",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier
                                                .size(18.dp)
                                                .clickable {
                                                    val moved = selectedOrderIds.removeAt(index)
                                                    selectedOrderIds.add(index - 1, moved)
                                                }
                                        )
                                    }
                                    if (index < selectedOrderIds.lastIndex) {
                                        Icon(
                                            imageVector = Icons.Default.ArrowDownward,
                                            contentDescription = "Move later",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier
                                                .size(18.dp)
                                                .clickable {
                                                    val moved = selectedOrderIds.removeAt(index)
                                                    selectedOrderIds.add(index + 1, moved)
                                                }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (filter == CaptureFilter.VIDEOS) {
                    if (recordings.isEmpty()) {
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
                                Icon(
                                    imageVector = Icons.Default.Videocam,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(44.dp)
                                )
                                Spacer(Modifier.height(12.dp))
                                Text("No lesson recordings yet", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = "Start the drawing overlay and tap Snap -> Record Lesson + Mic (or use the Floating Hub) to save MP4 lessons here.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.widthIn(max = 420.dp)
                                )
                                Spacer(Modifier.height(18.dp))
                                Button(
                                    onClick = onStartOverlay,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Start Drawing Overlay")
                                }
                            }
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            contentPadding = PaddingValues(bottom = 24.dp)
                        ) {
                            lazyListItems(recordings, key = { it.id }) { rec ->
                                RecordedLessonCard(
                                    item = rec,
                                    onPlay = { onPlayRecording(rec) },
                                    onShare = { onShareRecording(rec) },
                                    onDelete = { onDeleteRecording(rec.id) }
                                )
                            }
                        }
                    }
                } else if (filteredCaptures.isEmpty()) {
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
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Collections,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(32.dp)
                                )
                            }
                            Spacer(Modifier.height(14.dp))
                            Text(
                                text = "No stored captures yet",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "While the floating drawing overlay is active, tap 📸 Snap to save either the full Screen, a Cropped Region, or clean Paper directly into this Vault, then combine them into multi-page PDFs.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.widthIn(max = 420.dp)
                            )
                            Spacer(Modifier.height(18.dp))
                            Button(
                                onClick = onStartOverlay,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.height(48.dp)
                            ) {
                                Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Start Drawing Overlay")
                            }
                        }
                    }
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(gridColumns),
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(bottom = 24.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(filteredCaptures, key = { it.id }) { item ->
                            val selectionIndex = selectedOrderIds.indexOf(item.id)
                            CaptureCard(
                                item = item,
                                selectionOrder = if (selectionIndex >= 0) selectionIndex + 1 else null,
                                onCardClick = { previewItem = item },
                                onToggleSelect = { toggleSelection(item.id) },
                                onDelete = {
                                    selectedOrderIds.remove(item.id)
                                    onDeleteCapture(item.id)
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    previewItem?.let { item ->
        CapturePreviewDialog(
            item = item,
            onDismiss = { previewItem = null },
            onAnnotate = {
                previewItem = null
                onAnnotateInWhiteboard(item)
            },
            onMakeSinglePdf = {
                previewItem = null
                selectedOrderIds.clear()
                selectedOrderIds.add(item.id)
                showPdfDialog = true
            },
            onRename = {
                previewItem = null
                renameTarget = item
            },
            onSavePhotos = {
                onSaveToPhotos(item)
            },
            onShare = {
                onShareImage(item)
            },
            onDelete = {
                previewItem = null
                selectedOrderIds.remove(item.id)
                onDeleteCapture(item.id)
            }
        )
    }

    renameTarget?.let { item ->
        var text by remember(item.id) { mutableStateOf(item.title) }
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text("Rename Capture") },
            text = {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text("Capture title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onRenameCapture(item.id, text)
                        renameTarget = null
                    },
                    enabled = text.isNotBlank()
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showPdfDialog && selectedItemsOrdered.isNotEmpty()) {
        val stamp = remember { SimpleDateFormat("MMM d HHmm", Locale.getDefault()).format(Date()) }
        var pdfTitle by remember(selectedItemsOrdered.size) {
            mutableStateOf("ScreenInk Notes $stamp")
        }
        AlertDialog(
            onDismissRequest = { showPdfDialog = false },
            title = { Text("Create PDF (${selectedItemsOrdered.size} page${if (selectedItemsOrdered.size == 1) "" else "s"})") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = pdfTitle,
                        onValueChange = { pdfTitle = it },
                        label = { Text("PDF File Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        text = "Page Order",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                    selectedItemsOrdered.forEachIndexed { idx, item ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "${idx + 1}.",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = item.title,
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = {
                                        val moved = selectedOrderIds.removeAt(idx)
                                        selectedOrderIds.add(idx - 1, moved)
                                    },
                                    enabled = idx > 0,
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(Icons.Default.ArrowUpward, contentDescription = "Move up", modifier = Modifier.size(16.dp))
                                }
                                IconButton(
                                    onClick = {
                                        val moved = selectedOrderIds.removeAt(idx)
                                        selectedOrderIds.add(idx + 1, moved)
                                    },
                                    enabled = idx < selectedItemsOrdered.lastIndex,
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(Icons.Default.ArrowDownward, contentDescription = "Move down", modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Button(
                        onClick = {
                            val cleanTitle = pdfTitle.trim().ifEmpty { "ScreenInk Captures" }
                            showPdfDialog = false
                            onCreatePdf(cleanTitle, selectedItemsOrdered, true)
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Create & Open in PDF Studio")
                    }
                    OutlinedButton(
                        onClick = {
                            val cleanTitle = pdfTitle.trim().ifEmpty { "ScreenInk Captures" }
                            showPdfDialog = false
                            onCreatePdf(cleanTitle, selectedItemsOrdered, false)
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Save PDF & Share")
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { showPdfDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun CaptureCard(
    item: OverlayCaptureItem,
    selectionOrder: Int?,
    onCardClick: () -> Unit,
    onToggleSelect: () -> Unit,
    onDelete: () -> Unit,
) {
    val thumb by produceState<ImageBitmap?>(initialValue = null, key1 = item.filePath) {
        value = withContext(Dispatchers.IO) {
            val f = File(item.filePath)
            if (!f.exists()) return@withContext null
            val opts = BitmapFactory.Options().apply { inSampleSize = 2 }
            BitmapFactory.decodeFile(f.absolutePath, opts)?.asImageBitmap()
        }
    }
    val dateLabel = remember(item.createdAt) {
        DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(item.createdAt))
    }
    val isSelected = selectionOrder != null

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
        border = BorderStroke(
            width = if (isSelected) 2.dp else 1.dp,
            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onCardClick)
            .testTag("capture_card_${item.id}")
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(0.8f)
                    .background(MaterialTheme.colorScheme.surfaceVariant)
            ) {
                val bmp = thumb
                if (bmp != null) {
                    Image(
                        bitmap = bmp,
                        contentDescription = item.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                // Kind pill (top-left)
                Surface(
                    shape = CircleShape,
                    color = Color(0xCC0F2433),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = if (item.kind == CaptureKind.SCREEN) Icons.Default.Screenshot else Icons.Default.PictureAsPdf,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = item.kind.label,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        if (item.paperColorArgb != null) {
                            Box(
                                modifier = Modifier
                                    .size(9.dp)
                                    .clip(CircleShape)
                                    .background(Color(item.paperColorArgb))
                            )
                        }
                    }
                }

                // Selection toggle (top-right)
                Surface(
                    shape = CircleShape,
                    color = if (isSelected) MaterialTheme.colorScheme.primary else Color(0x990F2433),
                    border = BorderStroke(1.5.dp, Color.White),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                        .minimumInteractiveComponentSize()
                        .size(28.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onToggleSelect)
                        .testTag("capture_select_${item.id}")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        if (selectionOrder != null) {
                            Text(
                                text = "$selectionOrder",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = "Select for PDF",
                                tint = Color.White.copy(alpha = 0.7f),
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = dateLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.DeleteOutline,
                        contentDescription = "Delete capture",
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun CapturePreviewDialog(
    item: OverlayCaptureItem,
    onDismiss: () -> Unit,
    onAnnotate: () -> Unit,
    onMakeSinglePdf: () -> Unit,
    onRename: () -> Unit,
    onSavePhotos: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit,
) {
    val fullBmp by produceState<ImageBitmap?>(initialValue = null, key1 = item.filePath) {
        value = withContext(Dispatchers.IO) {
            val f = File(item.filePath)
            if (!f.exists()) null else BitmapFactory.decodeFile(f.absolutePath)?.asImageBitmap()
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = item.title,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onRename) {
                    Icon(Icons.Default.Edit, contentDescription = "Rename")
                }
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(260.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                    contentAlignment = Alignment.Center
                ) {
                    val bmp = fullBmp
                    if (bmp != null) {
                        Image(
                            bitmap = bmp,
                            contentDescription = item.title,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
                Text(
                    text = "${item.kind.label} Capture • ${item.width}×${item.height} px",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Button(
                    onClick = onMakeSinglePdf,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Make PDF")
                }
                OutlinedButton(
                    onClick = onAnnotate,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.Draw, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Annotate in Whiteboard")
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onSavePhotos,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Photos")
                    }
                    OutlinedButton(
                        onClick = onShare,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Share")
                    }
                }
                TextButton(
                    onClick = onDelete,
                    modifier = Modifier.align(Alignment.End)
                ) {
                    Icon(Icons.Default.DeleteOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                    Spacer(Modifier.width(4.dp))
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

@Composable
private fun RecordedLessonCard(
    item: RecordedLessonItem,
    onPlay: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit,
) {
    val totalSec = (item.durationMs / 1000L).coerceAtLeast(1L)
    val durationText = String.format(Locale.getDefault(), "%02d:%02d", totalSec / 60L, totalSec % 60L)
    val dateText = remember(item.createdAt) {
        DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(item.createdAt))
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("recording_card_${item.id}")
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
                    .background(MaterialTheme.colorScheme.primaryContainer)
                    .clickable(onClick = onPlay),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.PlayArrow,
                    contentDescription = "Play lesson video",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(26.dp)
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "$durationText • $dateText",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (item.hasAudio) {
                        Icon(
                            imageVector = Icons.Default.Mic,
                            contentDescription = "Includes Microphone Audio",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }
            IconButton(
                onClick = onShare,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Icon(Icons.Default.Share, contentDescription = "Share lesson video")
            }
            IconButton(
                onClick = onDelete,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Icon(
                    imageVector = Icons.Default.DeleteOutline,
                    contentDescription = "Delete lesson video",
                    tint = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}
