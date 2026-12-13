package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.VerticalSplit
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.CanvasStyle
import com.example.model.NotebookSummary
import com.example.ui.theme.InkSwatchPalette
import androidx.compose.ui.graphics.toArgb
import com.example.viewmodel.NotebookViewModel

@Composable
fun SplitWorkspaceHost(
    primaryTitle: String,
    notebooks: List<NotebookSummary>,
    notebookViewModel: NotebookViewModel,
    onExitSplit: () -> Unit,
    primaryPane: @Composable () -> Unit,
    companionPane: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    val notebookState by notebookViewModel.uiState.collectAsStateWithLifecycle()
    var splitRatio by remember { mutableFloatStateOf(0.52f) }
    var swapped by remember { mutableStateOf(false) }
    var showNotebookPicker by remember { mutableStateOf(false) }

    // Ensure a companion notebook is always loaded when entering Split View
    LaunchedEffect(notebooks) {
        if (notebookState.notebookId == null) {
            val first = notebooks.firstOrNull()
            if (first != null) {
                notebookViewModel.openNotebook(first.id)
            } else {
                notebookViewModel.createNotebook(
                    title = "Split Companion Notes",
                    subject = "Study",
                    coverColorArgb = InkSwatchPalette.first().toArgb(),
                    defaultStyle = CanvasStyle.RULED,
                    folderId = null,
                    onCreated = {}
                )
            }
        }
    }

    BackHandler {
        notebookViewModel.flushSaveNow()
        onExitSplit()
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Slim Split-Screen Control Header
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)),
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .displayCutoutPadding()
                .testTag("split_workspace_header")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.VerticalSplit,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "Split Workspace",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "• $primaryTitle",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )

                // Switch companion notebook pill
                Box {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { showNotebookPicker = true }
                            .testTag("split_switch_notebook_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.MenuBook,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = notebookState.title.ifBlank { "Notes" },
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    DropdownMenu(
                        expanded = showNotebookPicker,
                        onDismissRequest = { showNotebookPicker = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("+ New Companion Notebook") },
                            leadingIcon = { Icon(Icons.Default.Add, contentDescription = null) },
                            onClick = {
                                showNotebookPicker = false
                                notebookViewModel.createNotebook(
                                    title = "$primaryTitle Notes",
                                    subject = "Split Notes",
                                    coverColorArgb = InkSwatchPalette.first().toArgb(),
                                    defaultStyle = CanvasStyle.RULED,
                                    folderId = null,
                                    onCreated = {}
                                )
                            }
                        )
                        if (notebooks.isNotEmpty()) {
                            HorizontalDivider()
                        }
                        notebooks.forEach { nb ->
                            DropdownMenuItem(
                                text = {
                                    val prefix = if (nb.id == notebookState.notebookId) "✓ " else ""
                                    Text("$prefix${nb.title} (${nb.pageCount}p)")
                                },
                                onClick = {
                                    showNotebookPicker = false
                                    notebookViewModel.flushSaveNow()
                                    notebookViewModel.openNotebook(nb.id)
                                }
                            )
                        }
                    }
                }

                // Cycle split ratio (52/48 -> 62/38 -> 40/60)
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable {
                            splitRatio = when {
                                splitRatio < 0.45f -> 0.52f
                                splitRatio < 0.58f -> 0.62f
                                else -> 0.40f
                            }
                        }
                        .testTag("split_ratio_button")
                ) {
                    val pctA = (splitRatio * 100).toInt()
                    Text(
                        text = "$pctA/${100 - pctA}",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                    )
                }

                IconButton(
                    onClick = { swapped = !swapped },
                    modifier = Modifier.size(34.dp).testTag("split_swap_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.SwapHoriz,
                        contentDescription = "Swap split panes",
                        modifier = Modifier.size(18.dp)
                    )
                }

                IconButton(
                    onClick = {
                        notebookViewModel.flushSaveNow()
                        onExitSplit()
                    },
                    modifier = Modifier.size(34.dp).testTag("split_exit_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Close Split View",
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            val isSideBySide = maxWidth >= 640.dp
            val firstWeight = splitRatio.coerceIn(0.32f, 0.68f)
            val secondWeight = (1f - firstWeight).coerceIn(0.32f, 0.68f)

            if (isSideBySide) {
                Row(modifier = Modifier.fillMaxSize()) {
                    Box(
                        modifier = Modifier
                            .weight(if (swapped) secondWeight else firstWeight)
                            .fillMaxHeight()
                    ) {
                        if (swapped) companionPane() else primaryPane()
                    }
                    VerticalDivider(
                        thickness = 2.dp,
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
                    )
                    Box(
                        modifier = Modifier
                            .weight(if (swapped) firstWeight else secondWeight)
                            .fillMaxHeight()
                    ) {
                        if (swapped) primaryPane() else companionPane()
                    }
                }
            } else {
                Column(modifier = Modifier.fillMaxSize()) {
                    Box(
                        modifier = Modifier
                            .weight(if (swapped) secondWeight else firstWeight)
                            .fillMaxWidth()
                    ) {
                        if (swapped) companionPane() else primaryPane()
                    }
                    HorizontalDivider(
                        thickness = 2.dp,
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
                    )
                    Box(
                        modifier = Modifier
                            .weight(if (swapped) firstWeight else secondWeight)
                            .fillMaxWidth()
                    ) {
                        if (swapped) primaryPane() else companionPane()
                    }
                }
            }
        }
    }
}
