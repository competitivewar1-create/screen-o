package com.example.ui

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.RestorePage
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.example.data.AiStudyMode
import com.example.data.AiStudyRepository
import com.example.data.AiStudyResponse
import com.example.data.BackupManager
import com.example.data.CloudBackupStatus
import com.example.data.OfflineDocumentSearchEngine
import com.example.data.OfflineSearchHit
import com.example.data.PlaceholderAiStudyRepository
import com.example.data.ScreenInkSettingsStore
import com.example.data.UnconfiguredCloudBackupGateway
import com.example.data.local.DocumentVersionEntity
import com.example.data.local.PanDrawDatabase
import com.example.model.PersonalizationSettings
import com.example.platform.FeatureFlags
import com.example.platform.FeatureRegistry
import com.example.platform.FeatureStatus
import com.example.platform.ModularToolRegistry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.DateFormat
import java.util.Date

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FutureFeaturesAndBackupScreen(
    settings: PersonalizationSettings,
    isPremium: Boolean,
    settingsStore: ScreenInkSettingsStore,
    snackbarHostState: SnackbarHostState,
    onOpenDrawing: (Long) -> Unit,
    onOpenNotebook: (Long) -> Unit,
    onOpenPdf: (Long) -> Unit,
    onRestoreVersionSnapshot: (DocumentVersionEntity) -> Unit,
    onOpenPremium: () -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val db = remember(context) { PanDrawDatabase.getInstance(context.applicationContext) }

    val aiStudyRepo: AiStudyRepository = remember { PlaceholderAiStudyRepository() }

    var searchQuery by remember { mutableStateOf("") }
    var searchResults by remember { mutableStateOf<List<OfflineSearchHit>>(emptyList()) }
    var versions by remember { mutableStateOf<List<DocumentVersionEntity>>(emptyList()) }
    var aiStudyMode by remember { mutableStateOf(AiStudyMode.MATH_SOLVER) }
    var aiStudyInput by remember { mutableStateOf("15% of 240") }
    var aiStudyResponse by remember { mutableStateOf<AiStudyResponse?>(null) }
    var isBackingUp by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        versions = withContext(Dispatchers.IO) {
            db.documentVersionDao().getAllRecent().take(20)
        }
    }

    LaunchedEffect(searchQuery) {
        searchResults = if (searchQuery.isBlank()) {
            emptyList()
        } else {
            OfflineDocumentSearchEngine.searchAll(db, searchQuery)
        }
    }

    val restoreBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                isBackingUp = true
                val result = runCatching { BackupManager.importBackupFromUri(context, db, uri) }
                isBackingUp = false
                result.onSuccess { res ->
                    versions = withContext(Dispatchers.IO) {
                        db.documentVersionDao().getAllRecent().take(20)
                    }
                    snackbarHostState.showSnackbar(
                        "Restored ${res.drawingsRestored} boards, ${res.foldersRestored} folders, ${res.notebooksRestored} notebooks"
                    )
                }.onFailure { err ->
                    snackbarHostState.showSnackbar(err.message ?: "Restore failed")
                }
            }
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text("Search, Backup & AI Lab", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.minimumInteractiveComponentSize().testTag("future_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        }
    ) { innerPadding ->
        Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 720.dp)
                    .align(Alignment.TopCenter),
                contentPadding = PaddingValues(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // 1. Offline Full-Text Search
                item {
                    HubCard(
                        title = "Offline Global Document Search",
                        icon = Icons.Default.Search
                    ) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            label = { Text("Search drawings, notebooks, PDFs & snapshots") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("global_search_input")
                        )
                        if (searchQuery.isNotBlank() && searchResults.isEmpty()) {
                            Text(
                                text = "No matching items found locally for \"$searchQuery\".",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        searchResults.forEach { hit ->
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable {
                                        when (hit.sourceType) {
                                            "Drawing" -> onOpenDrawing(hit.primaryId)
                                            "Notebook" -> onOpenNotebook(hit.primaryId)
                                            "PDF" -> onOpenPdf(hit.primaryId)
                                            "Version" -> versions.firstOrNull { it.id == hit.secondaryId }?.let(onRestoreVersionSnapshot)
                                        }
                                    }
                                    .testTag("search_hit_${hit.sourceType.lowercase()}_${hit.primaryId}")
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text(
                                        text = "${hit.sourceType.uppercase()} • ${hit.title}",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = hit.snippet,
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }

                // 2. Full JSON Backup & Restore + Cloud Sync Status
                item {
                    HubCard(
                        title = "Backup, Restore & Sync Status",
                        icon = Icons.Default.Backup
                    ) {
                        val backupStatus = UnconfiguredCloudBackupGateway.status()
                        val statusMsg = when (backupStatus) {
                            is CloudBackupStatus.NotConfigured -> backupStatus.message
                            is CloudBackupStatus.Connected -> "Cloud sync active for ${backupStatus.accountLabel}"
                        }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.CloudOff, contentDescription = null, modifier = Modifier.size(18.dp))
                                Text(
                                    text = statusMsg,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                enabled = !isBackingUp,
                                onClick = {
                                    scope.launch {
                                        isBackingUp = true
                                        val result = runCatching { BackupManager.exportFullBackup(context, db) }
                                        isBackingUp = false
                                        result.onSuccess { res ->
                                            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", res.cacheFile)
                                            val intent = Intent(Intent.ACTION_SEND).apply {
                                                type = "application/json"
                                                putExtra(Intent.EXTRA_STREAM, uri)
                                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                            }
                                            context.startActivity(Intent.createChooser(intent, "Export ScreenInk Full Backup"))
                                            if (res.savedToDownloads) {
                                                snackbarHostState.showSnackbar("Saved ${res.fileName} (${res.totalRecords} items) to Downloads/ScreenInk")
                                            }
                                        }.onFailure { err ->
                                            snackbarHostState.showSnackbar(err.message ?: "Backup failed")
                                        }
                                    }
                                },
                                modifier = Modifier.weight(1f).testTag("export_full_backup_button")
                            ) {
                                Text("Export JSON")
                            }
                            OutlinedButton(
                                enabled = !isBackingUp,
                                onClick = { restoreBackupLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) },
                                modifier = Modifier.weight(1f).testTag("import_full_backup_button")
                            ) {
                                Icon(Icons.Default.Restore, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Restore JSON")
                            }
                        }
                    }
                }

                // 3. Smart Ink / AI Study Helper (Firebase-ready interface with sample notice)
                item {
                    HubCard(
                        title = "AI Study Helper (Math, Summary & Flashcards)",
                        icon = Icons.Default.AutoAwesome
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                            modifier = Modifier.fillMaxWidth().testTag("ai_firebase_notice_banner")
                        ) {
                            Text(
                                text = aiStudyRepo.noticeText,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(10.dp)
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            AiStudyMode.entries.forEach { mode ->
                                FilterChip(
                                    selected = aiStudyMode == mode,
                                    onClick = {
                                        aiStudyMode = mode
                                        aiStudyResponse = null
                                        aiStudyInput = when (mode) {
                                            AiStudyMode.MATH_SOLVER -> "15% of 240"
                                            AiStudyMode.NOTE_SUMMARIZER -> "Photosynthesis & Light Reactions notes"
                                            AiStudyMode.FLASHCARDS -> "Newton Laws of Motion"
                                        }
                                    },
                                    label = { Text(mode.label, maxLines = 1) }
                                )
                            }
                        }

                        OutlinedTextField(
                            value = aiStudyInput,
                            onValueChange = { aiStudyInput = it },
                            label = {
                                Text(
                                    when (aiStudyMode) {
                                        AiStudyMode.MATH_SOLVER -> "Enter math equation or word problem"
                                        AiStudyMode.NOTE_SUMMARIZER -> "Paste or type notes to summarize"
                                        AiStudyMode.FLASHCARDS -> "Enter topic or study notes for flashcards"
                                    }
                                )
                            },
                            maxLines = 3,
                            modifier = Modifier.fillMaxWidth().testTag("hub_math_input")
                        )

                        Button(
                            onClick = {
                                scope.launch {
                                    aiStudyResponse = when (aiStudyMode) {
                                        AiStudyMode.MATH_SOLVER -> aiStudyRepo.solveMath(aiStudyInput)
                                        AiStudyMode.NOTE_SUMMARIZER -> aiStudyRepo.summarizeNotes(aiStudyInput)
                                        AiStudyMode.FLASHCARDS -> aiStudyRepo.generateFlashcards(aiStudyInput)
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("hub_solve_math_button")
                        ) {
                            Text(
                                when (aiStudyMode) {
                                    AiStudyMode.MATH_SOLVER -> "Run Math Solver (Sample)"
                                    AiStudyMode.NOTE_SUMMARIZER -> "Generate Summary (Sample)"
                                    AiStudyMode.FLASHCARDS -> "Create Flashcards (Sample)"
                                }
                            )
                        }

                        aiStudyResponse?.let { res ->
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f),
                                modifier = Modifier.fillMaxWidth().testTag("ai_study_output_card")
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = res.headline,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                    Text(
                                        text = res.body,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                    if (res.isSamplePlaceholder) {
                                        Text(
                                            text = "Notice: Sample output shown because Firebase AI Logic setup was not enabled.",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // 4. Document Version Recovery Snapshots
                item {
                    HubCard(
                        title = "Document Version Recovery (${versions.size})",
                        icon = Icons.Default.History
                    ) {
                        if (versions.isEmpty()) {
                            Text(
                                text = "No snapshots saved yet. Save a Recovery Snapshot from the Whiteboard Export menu.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            versions.take(8).forEach { snap ->
                                val stamp = remember(snap.createdAt) {
                                    DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(snap.createdAt))
                                }
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(snap.title, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                            Text("${snap.summary} • $stamp", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        OutlinedButton(onClick = { onRestoreVersionSnapshot(snap) }) {
                                            Icon(Icons.Default.RestorePage, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Restore")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // 5. Experimental Engine Feature Flags
                item {
                    val flags = settings.featureFlags
                    HubCard(
                        title = "Engine Feature Flags",
                        icon = Icons.Default.Science
                    ) {
                        FlagSwitchRow(
                            label = "Chaikin Stroke Smoothing",
                            checked = flags.strokeSmoothingEnabled,
                            onCheckedChange = {
                                settingsStore.setFeatureFlags(flags.copy(strokeSmoothingEnabled = it))
                            }
                        )
                        FlagSwitchRow(
                            label = "Stylus Pressure Sensitivity",
                            checked = flags.pressureSensitivityEnabled,
                            onCheckedChange = {
                                settingsStore.setFeatureFlags(flags.copy(pressureSensitivityEnabled = it))
                            }
                        )
                        FlagSwitchRow(
                            label = "Freehand Auto-Shape Snap Suggestion",
                            checked = flags.autoShapeRecognitionEnabled,
                            onCheckedChange = {
                                settingsStore.setFeatureFlags(flags.copy(autoShapeRecognitionEnabled = it))
                            }
                        )
                        FlagSwitchRow(
                            label = "All-Visible Pen Box Toolbar Mode",
                            checked = settings.penBoxLayoutEnabled,
                            onCheckedChange = {
                                settingsStore.setPenBoxLayoutEnabled(it)
                            }
                        )
                    }
                }

                // 6. Modular Platform Capability Registry
                item {
                    Text(
                        text = "Platform Registry (${ModularToolRegistry.allDescriptors.size} modular tools)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }

                items(FeatureRegistry.capabilities, key = { it.id }) { cap ->
                    val statusTint = when (cap.status) {
                        FeatureStatus.IMPLEMENTED -> MaterialTheme.colorScheme.primary
                        FeatureStatus.EXPERIMENTAL -> MaterialTheme.colorScheme.secondary
                        FeatureStatus.PLANNED_CLOUD -> MaterialTheme.colorScheme.onSurfaceVariant
                    }
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                if (cap.requiresPro && !isPremium) onOpenPremium()
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = when (cap.status) {
                                    FeatureStatus.IMPLEMENTED -> Icons.Default.Verified
                                    FeatureStatus.EXPERIMENTAL -> Icons.Default.Science
                                    FeatureStatus.PLANNED_CLOUD -> Icons.Default.CloudOff
                                },
                                contentDescription = cap.status.label,
                                tint = statusTint,
                                modifier = Modifier.size(22.dp)
                            )
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(cap.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    if (cap.requiresPro && !isPremium) {
                                        Icon(Icons.Default.Lock, contentDescription = "Pro", modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.primary)
                                    }
                                }
                                Text(cap.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("${cap.status.label} • ${cap.category}", style = MaterialTheme.typography.labelSmall, color = statusTint)
                            }
                        }
                    }
                }

                item { Spacer(Modifier.height(16.dp)) }
            }
        }
    }
}

@Composable
private fun HubCard(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    content: @Composable () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
            content()
        }
    }
}

@Composable
private fun FlagSwitchRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f).padding(end = 8.dp))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
