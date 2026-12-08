package com.example.ui

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.FriendRoomRepository
import com.example.model.CanvasLayer
import com.example.model.CanvasStyle
import com.example.model.DrawingElement
import com.example.model.DrawingTool
import com.example.platform.CollaborationRole
import com.example.ui.canvas.PanDrawCanvas
import com.example.ui.theme.InkSwatchPalette
import kotlinx.coroutines.launch
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FriendRoomScreen(
    friendRoomRepo: FriendRoomRepository,
    isPremium: Boolean,
    snackbarHostState: SnackbarHostState,
    onOpenPremium: () -> Unit,
    onBack: () -> Unit,
) {
    val roomState by friendRoomRepo.state.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    @Suppress("DEPRECATION")
    val clipboard = LocalClipboardManager.current

    var roomCodeInput by remember { mutableStateOf("") }
    var activeStrokePoints by remember { mutableStateOf<List<Offset>>(emptyList()) }
    var selectedColor by remember { mutableStateOf(InkSwatchPalette[1]) }
    var localError by remember { mutableStateOf<String?>(null) }

    val mergeLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val json = runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            }.getOrNull()
            if (json.isNullOrBlank()) {
                scope.launch { snackbarHostState.showSnackbar("Could not read session file") }
            } else {
                val mergedCount = friendRoomRepo.mergeRoomSnapshotJson(json)
                scope.launch {
                    if (mergedCount >= 0) {
                        snackbarHostState.showSnackbar("CRDT merged $mergedCount shared strokes")
                    } else {
                        snackbarHostState.showSnackbar("Invalid ScreenInk session file")
                    }
                }
            }
        }
    }

    val activeRoomCode = roomState.roomCode.takeIf { roomState.isJoined && it.isNotBlank() }

    BackHandler {
        if (activeRoomCode != null) {
            friendRoomRepo.leaveRoom()
        } else {
            onBack()
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = activeRoomCode?.let { "Room $it" } ?: stringResource(R.string.home_friend_title),
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = {
                            if (activeRoomCode != null) friendRoomRepo.leaveRoom() else onBack()
                        },
                        modifier = Modifier.minimumInteractiveComponentSize().testTag("friend_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        }
    ) { innerPadding ->
        if (activeRoomCode == null) {
            Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 560.dp)
                        .align(Alignment.TopCenter)
                        .verticalScroll(rememberScrollState())
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Image(
                        painter = painterResource(R.drawable.img_friend_collab_1796660839930),
                        contentDescription = stringResource(R.string.home_friend_title),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(180.dp)
                            .clip(RoundedCornerShape(22.dp))
                    )

                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text("Host a Room", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(
                                text = "Share only your drawings in real time — never your personal screen content.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Button(
                                onClick = {
                                    if (!isPremium) {
                                        onOpenPremium()
                                    } else {
                                        localError = friendRoomRepo.hostRoom(isPremium = true).exceptionOrNull()?.message
                                    }
                                },
                                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("friend_host_button")
                            ) {
                                if (!isPremium) {
                                    Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("Unlock Pro to Host Room")
                                } else {
                                    Icon(Icons.Default.AddCircleOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("Create 6-Digit Room Code")
                                }
                            }
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text("Join with Room Code", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            OutlinedTextField(
                                value = roomCodeInput,
                                onValueChange = { roomCodeInput = it.uppercase().take(6) },
                                label = { Text("Enter 6-char code") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().testTag("friend_join_input")
                            )
                            OutlinedButton(
                                onClick = {
                                    localError = friendRoomRepo.joinRoom(roomCodeInput).exceptionOrNull()?.message
                                },
                                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("friend_join_button")
                            ) {
                                Icon(Icons.Default.GroupAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Join Friend Room")
                            }
                        }
                    }

                    localError?.let { err ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.errorContainer
                        ) {
                            Text(
                                text = err,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }

                    roomState.statusNotice?.let { notice ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Text(
                                text = notice,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                }
            }
        } else {
            val activePreviewElement = activeStrokePoints.takeIf { it.isNotEmpty() }?.let { pts ->
                DrawingElement.InkStroke(
                    id = -1L,
                    layerId = 1L,
                    points = pts,
                    colorArgb = selectedColor.toArgb(),
                    strokeWidth = 7f
                )
            }

            Column(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 2.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.clickable {
                                clipboard.setText(AnnotatedString(activeRoomCode))
                                scope.launch { snackbarHostState.showSnackbar("Copied room code $activeRoomCode") }
                            }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text("Code: $activeRoomCode", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                Icon(Icons.Default.ContentCopy, contentDescription = "Copy room code", modifier = Modifier.size(14.dp))
                            }
                        }
                        CollaborationRole.entries.forEach { role ->
                            FilterChip(
                                selected = roomState.role == role,
                                onClick = { friendRoomRepo.setRole(role) },
                                label = { Text(role.label) },
                                modifier = Modifier.testTag("friend_role_${role.name.lowercase()}")
                            )
                        }
                        OutlinedButton(onClick = { friendRoomRepo.simulateFriendStroke() }) {
                            Text("Peer Stroke")
                        }
                        OutlinedButton(
                            onClick = {
                                val json = friendRoomRepo.exportRoomSnapshotJson()
                                val dir = File(context.cacheDir, "share_cache").apply { mkdirs() }
                                val outFile = File(dir, "room_${activeRoomCode}.screenink.json").apply { writeText(json) }
                                val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
                                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "application/json"
                                    putExtra(Intent.EXTRA_STREAM, uri)
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                context.startActivity(Intent.createChooser(shareIntent, "Export .screenink.json Session"))
                            },
                            modifier = Modifier.testTag("friend_export_session_button")
                        ) {
                            Icon(Icons.Default.FileDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(".screenink.json")
                        }
                        OutlinedButton(
                            onClick = { mergeLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) },
                            modifier = Modifier.testTag("friend_merge_session_button")
                        ) {
                            Icon(Icons.Default.FileUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Merge")
                        }
                        OutlinedButton(onClick = {
                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, "Join my ScreenInk Friend Room: $activeRoomCode")
                            }
                            context.startActivity(Intent.createChooser(shareIntent, "Invite Friend"))
                        }) {
                            Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Invite")
                        }
                        if (roomState.role != CollaborationRole.VIEWER) {
                            IconButton(onClick = friendRoomRepo::clearRoom) {
                                Icon(Icons.Default.DeleteSweep, contentDescription = "Clear shared board")
                            }
                        }
                    }
                }

                if (roomState.role == CollaborationRole.VIEWER) {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Viewer mode active — drawing disabled (switch role to Editor or Host to draw).",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                        )
                    }
                }

                val isReadOnlyViewer = roomState.role == CollaborationRole.VIEWER

                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    PanDrawCanvas(
                        layers = remember { listOf(CanvasLayer(1L, "Shared Layer")) },
                        elements = roomState.sharedElements,
                        activeElement = activePreviewElement,
                        activeTool = DrawingTool.PEN,
                        canvasStyle = CanvasStyle.PAPER,
                        zoom = 1f,
                        panOffset = Offset.Zero,
                        overlayPhoto = null,
                        isDrawingVisible = true,
                        isCanvasLocked = isReadOnlyViewer,
                        eraserWidth = 24f,
                        eraserCursorWorld = null,
                        onViewportSized = {},
                        onPanZoom = { _, _, _ -> },
                        onStartStroke = { pt -> if (!isReadOnlyViewer) activeStrokePoints = listOf(pt) },
                        onUpdateStrokeBatch = { pts -> if (!isReadOnlyViewer) activeStrokePoints = activeStrokePoints + pts },
                        onFinishStroke = {
                            if (!isReadOnlyViewer && activeStrokePoints.size >= 2) {
                                friendRoomRepo.addLocalElement(
                                    DrawingElement.InkStroke(
                                        id = System.currentTimeMillis(),
                                        layerId = 1L,
                                        points = activeStrokePoints,
                                        colorArgb = selectedColor.toArgb(),
                                        strokeWidth = 7f
                                    )
                                )
                            }
                            activeStrokePoints = emptyList()
                        },
                        onCancelStroke = { activeStrokePoints = emptyList() },
                        onStylusEraseStart = {},
                        onStylusEraseMove = {},
                        onStylusEraseFinish = {},
                        onTapText = {},
                        onLockedAttempt = {
                            scope.launch { snackbarHostState.showSnackbar("Viewer mode is read-only") }
                        }
                    )

                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(14.dp)
                            .clip(RoundedCornerShape(24.dp))
                            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.94f))
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        InkSwatchPalette.take(7).forEach { swatch ->
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(swatch)
                                    .clickable { selectedColor = swatch }
                            )
                        }
                    }
                }
            }
        }
    }
}
