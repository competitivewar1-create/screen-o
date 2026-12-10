package com.example.ui

import android.content.Intent
import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.BookmarkAdded
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.RestorePage
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.data.AiStudyMode
import com.example.data.BackupManager
import com.example.data.CloudSyncRepository
import com.example.data.OfflineDocumentSearchEngine
import com.example.data.OfflineSearchHit
import com.example.data.ScreenInkSettingsStore
import com.example.data.local.DocumentVersionEntity
import com.example.data.local.PanDrawDatabase
import com.example.firebase.GoogleSignInButton
import com.example.firebase.signOutWithCleanup
import com.example.model.PersonalizationSettings
import com.example.ui.components.AppUpdateSectionContent
import com.example.util.ImageUtils
import com.example.viewmodel.AiStudyUiState
import com.example.viewmodel.AiStudyViewModel
import com.example.viewmodel.AppUpdateViewModel
import com.example.viewmodel.CloudStreamState
import com.example.viewmodel.CloudSyncViewModel
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.DateFormat
import java.util.Date

@Suppress("UNUSED_PARAMETER")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FutureFeaturesAndBackupScreen(
    settings: PersonalizationSettings,
    isPremium: Boolean,
    settingsStore: ScreenInkSettingsStore,
    signedInUser: FirebaseUser?,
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
    val localDb = remember(context) { PanDrawDatabase.getInstance(context.applicationContext) }
    val aiStudyViewModel: AiStudyViewModel = viewModel()
    val appUpdateViewModel: AppUpdateViewModel = viewModel(
        factory = remember(context.applicationContext) {
            AppUpdateViewModel.factory(context.applicationContext)
        }
    )
    val aiUiState by aiStudyViewModel.uiState.collectAsStateWithLifecycle()

    var searchQuery by remember { mutableStateOf("") }
    var searchResults by remember { mutableStateOf<List<OfflineSearchHit>>(emptyList()) }
    var versions by remember { mutableStateOf<List<DocumentVersionEntity>>(emptyList()) }
    var aiStudyMode by remember { mutableStateOf(AiStudyMode.MATH_SOLVER) }
    var aiStudyInput by remember { mutableStateOf("Solve 3x + 7 = 22") }
    var attachedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var isBackingUp by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        versions = withContext(Dispatchers.IO) {
            localDb.documentVersionDao().getAllRecent().take(20)
        }
    }

    LaunchedEffect(searchQuery) {
        searchResults = if (searchQuery.isBlank()) {
            emptyList()
        } else {
            OfflineDocumentSearchEngine.searchAll(localDb, searchQuery)
        }
    }

    val aiImagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val bmp = ImageUtils.loadBitmapFromUri(context, uri)
                if (bmp != null) {
                    attachedBitmap = bmp
                } else {
                    snackbarHostState.showSnackbar("Could not load selected study image")
                }
            }
        }
    }

    val restoreBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                isBackingUp = true
                val result = runCatching { BackupManager.importBackupFromUri(context, localDb, uri) }
                isBackingUp = false
                result.onSuccess { res ->
                    versions = withContext(Dispatchers.IO) {
                        localDb.documentVersionDao().getAllRecent().take(20)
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

    val refreshVersions: () -> Unit = {
        scope.launch {
            versions = withContext(Dispatchers.IO) {
                localDb.documentVersionDao().getAllRecent().take(20)
            }
        }
    }

    val onAiModeSelect: (AiStudyMode) -> Unit = { mode ->
        aiStudyMode = mode
        aiStudyViewModel.clearResult()
        aiStudyInput = when (mode) {
            AiStudyMode.MATH_SOLVER -> "Solve 3x + 7 = 22"
            AiStudyMode.NOTE_SUMMARIZER -> "Photosynthesis: light reactions in thylakoids convert light energy to ATP and NADPH; Calvin cycle fixes CO2 into glucose."
            AiStudyMode.FLASHCARDS -> "Newton's Three Laws of Motion"
        }
    }

    val onPickImage: () -> Unit = {
        aiImagePickerLauncher.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
        )
    }

    val onExportJsonClick: () -> Unit = {
        scope.launch {
            isBackingUp = true
            val result = runCatching { BackupManager.exportFullBackup(context, localDb) }
            isBackingUp = false
            result.onSuccess { res ->
                val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", res.cacheFile)
                val intent = Intent(Intent.ACTION_SEND).apply {
                    type = "application/json"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                context.startActivity(Intent.createChooser(intent, "Export ScreenInk Backup"))
                if (res.savedToDownloads) {
                    snackbarHostState.showSnackbar("Saved ${res.fileName} (${res.totalRecords} items)")
                }
            }.onFailure { err ->
                snackbarHostState.showSnackbar(err.message ?: "Backup failed")
            }
        }
    }

    if (signedInUser != null) {
        val uid = signedInUser.uid
        key(uid) {
            val cloudSyncViewModel: CloudSyncViewModel = viewModel(
                key = uid,
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY]) {
                            "APPLICATION_KEY missing from CreationExtras"
                        }
                        val firestoreDb = FirebaseFirestore.getInstance(
                            app.getString(R.string.firestore_database_id)
                        )
                        CloudSyncViewModel(
                            repository = CloudSyncRepository(firestoreDb),
                            localDb = PanDrawDatabase.getInstance(app),
                            currentUserId = uid,
                            displayName = signedInUser.displayName ?: "ScreenInk User",
                            email = signedInUser.email
                        )
                    }
                }
            )
            CleanHubScaffold(
                snackbarHostState = snackbarHostState,
                signedInUser = signedInUser,
                cloudSyncViewModel = cloudSyncViewModel,
                appUpdateViewModel = appUpdateViewModel,
                searchQuery = searchQuery,
                onSearchQueryChange = { searchQuery = it },
                searchResults = searchResults,
                versions = versions,
                onRefreshVersions = refreshVersions,
                aiStudyMode = aiStudyMode,
                onAiStudyModeChange = onAiModeSelect,
                aiStudyInput = aiStudyInput,
                onAiStudyInputChange = { aiStudyInput = it },
                attachedBitmap = attachedBitmap,
                onPickAiImage = onPickImage,
                onClearAiImage = { attachedBitmap = null },
                aiUiState = aiUiState,
                onRunAiStudy = { aiStudyViewModel.generateStudyHelp(aiStudyMode, aiStudyInput, attachedBitmap) },
                isBackingUp = isBackingUp,
                onExportJson = onExportJsonClick,
                onLaunchJsonRestore = { restoreBackupLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) },
                onOpenDrawing = onOpenDrawing,
                onOpenNotebook = onOpenNotebook,
                onOpenPdf = onOpenPdf,
                onRestoreVersionSnapshot = onRestoreVersionSnapshot,
                onBack = onBack
            )
        }
    } else {
        CleanHubScaffold(
            snackbarHostState = snackbarHostState,
            signedInUser = null,
            cloudSyncViewModel = null,
            appUpdateViewModel = appUpdateViewModel,
            searchQuery = searchQuery,
            onSearchQueryChange = { searchQuery = it },
            searchResults = searchResults,
            versions = versions,
            onRefreshVersions = refreshVersions,
            aiStudyMode = aiStudyMode,
            onAiStudyModeChange = onAiModeSelect,
            aiStudyInput = aiStudyInput,
            onAiStudyInputChange = { aiStudyInput = it },
            attachedBitmap = attachedBitmap,
            onPickAiImage = onPickImage,
            onClearAiImage = { attachedBitmap = null },
            aiUiState = aiUiState,
            onRunAiStudy = { aiStudyViewModel.generateStudyHelp(aiStudyMode, aiStudyInput, attachedBitmap) },
            isBackingUp = isBackingUp,
            onExportJson = onExportJsonClick,
            onLaunchJsonRestore = { restoreBackupLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) },
            onOpenDrawing = onOpenDrawing,
            onOpenNotebook = onOpenNotebook,
            onOpenPdf = onOpenPdf,
            onRestoreVersionSnapshot = onRestoreVersionSnapshot,
            onBack = onBack
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CleanHubScaffold(
    snackbarHostState: SnackbarHostState,
    signedInUser: FirebaseUser?,
    cloudSyncViewModel: CloudSyncViewModel?,
    appUpdateViewModel: AppUpdateViewModel,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    searchResults: List<OfflineSearchHit>,
    versions: List<DocumentVersionEntity>,
    onRefreshVersions: () -> Unit,
    aiStudyMode: AiStudyMode,
    onAiStudyModeChange: (AiStudyMode) -> Unit,
    aiStudyInput: String,
    onAiStudyInputChange: (String) -> Unit,
    attachedBitmap: Bitmap?,
    onPickAiImage: () -> Unit,
    onClearAiImage: () -> Unit,
    aiUiState: AiStudyUiState,
    onRunAiStudy: () -> Unit,
    isBackingUp: Boolean,
    onExportJson: () -> Unit,
    onLaunchJsonRestore: () -> Unit,
    onOpenDrawing: (Long) -> Unit,
    onOpenNotebook: (Long) -> Unit,
    onOpenPdf: (Long) -> Unit,
    onRestoreVersionSnapshot: (DocumentVersionEntity) -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) {
        runCatching { CredentialManager.create(context) }.getOrNull()
    }
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    val tabs = listOf("Gemini AI", "Search & Backup", "Updates")

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            Column {
                TopAppBar(
                    title = { Text("AI, Cloud & Updates", fontWeight = FontWeight.Bold) },
                    navigationIcon = {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("future_back_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background
                    )
                )
                PrimaryTabRow(
                    selectedTabIndex = selectedTab,
                    containerColor = MaterialTheme.colorScheme.background
                ) {
                    tabs.forEachIndexed { index, title ->
                        Tab(
                            selected = selectedTab == index,
                            onClick = { selectedTab = index },
                            text = {
                                Text(
                                    text = title,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    fontWeight = if (selectedTab == index) FontWeight.Bold else FontWeight.Medium
                                )
                            },
                            modifier = Modifier.testTag("hub_tab_$index")
                        )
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
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 680.dp)
                    .align(Alignment.TopCenter),
                contentPadding = PaddingValues(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                when (selectedTab) {
                    0 -> {
                        item {
                            GeminiStudySection(
                                aiStudyMode = aiStudyMode,
                                onAiStudyModeChange = onAiStudyModeChange,
                                aiStudyInput = aiStudyInput,
                                onAiStudyInputChange = onAiStudyInputChange,
                                attachedBitmap = attachedBitmap,
                                onPickAiImage = onPickAiImage,
                                onClearAiImage = onClearAiImage,
                                aiUiState = aiUiState,
                                onRunAiStudy = onRunAiStudy,
                                cloudSyncViewModel = cloudSyncViewModel,
                                snackbarHostState = snackbarHostState
                            )
                        }
                    }

                    1 -> {
                        item {
                            OfflineSearchSection(
                                searchQuery = searchQuery,
                                onSearchQueryChange = onSearchQueryChange,
                                searchResults = searchResults,
                                versions = versions,
                                onOpenDrawing = onOpenDrawing,
                                onOpenNotebook = onOpenNotebook,
                                onOpenPdf = onOpenPdf,
                                onRestoreVersionSnapshot = onRestoreVersionSnapshot
                            )
                        }

                        item {
                            CloudAndLocalBackupSection(
                                signedInUser = signedInUser,
                                cloudSyncViewModel = cloudSyncViewModel,
                                credentialManager = credentialManager,
                                snackbarHostState = snackbarHostState,
                                isBackingUp = isBackingUp,
                                onExportJson = onExportJson,
                                onLaunchJsonRestore = onLaunchJsonRestore,
                                onRefreshVersions = onRefreshVersions
                            )
                        }

                        if (versions.isNotEmpty()) {
                            item {
                                VersionHistorySection(
                                    versions = versions,
                                    onRestoreVersionSnapshot = onRestoreVersionSnapshot
                                )
                            }
                        }
                    }

                    else -> {
                        item {
                            HubCard(
                                title = "App Updates",
                                icon = Icons.Default.SystemUpdate
                            ) {
                                AppUpdateSectionContent(
                                    viewModel = appUpdateViewModel,
                                    onNotify = { msg ->
                                        scope.launch { snackbarHostState.showSnackbar(msg) }
                                    }
                                )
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
private fun GeminiStudySection(
    aiStudyMode: AiStudyMode,
    onAiStudyModeChange: (AiStudyMode) -> Unit,
    aiStudyInput: String,
    onAiStudyInputChange: (String) -> Unit,
    attachedBitmap: Bitmap?,
    onPickAiImage: () -> Unit,
    onClearAiImage: () -> Unit,
    aiUiState: AiStudyUiState,
    onRunAiStudy: () -> Unit,
    cloudSyncViewModel: CloudSyncViewModel?,
    snackbarHostState: SnackbarHostState,
) {
    val scope = rememberCoroutineScope()
    HubCard(
        title = "Gemini AI Study Assistant",
        icon = Icons.Default.AutoAwesome
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AiStudyMode.entries.forEach { mode ->
                FilterChip(
                    selected = aiStudyMode == mode,
                    onClick = { onAiStudyModeChange(mode) },
                    label = { Text(mode.label, maxLines = 1) }
                )
            }
        }

        OutlinedTextField(
            value = aiStudyInput,
            onValueChange = onAiStudyInputChange,
            label = {
                Text(
                    when (aiStudyMode) {
                        AiStudyMode.MATH_SOLVER -> "Enter math equation or word problem"
                        AiStudyMode.NOTE_SUMMARIZER -> "Paste notes to summarize"
                        AiStudyMode.FLASHCARDS -> "Enter topic for flashcards"
                    }
                )
            },
            maxLines = 4,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("hub_math_input")
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedButton(
                onClick = onPickAiImage,
                modifier = Modifier
                    .height(48.dp)
                    .testTag("ai_attach_image_button")
            ) {
                Icon(Icons.Default.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(if (attachedBitmap == null) "Photo" else "Change")
            }

            Button(
                enabled = aiUiState !is AiStudyUiState.Loading,
                onClick = onRunAiStudy,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("hub_solve_math_button")
            ) {
                if (aiUiState is AiStudyUiState.Loading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Thinking...")
                } else {
                    Text(
                        when (aiStudyMode) {
                            AiStudyMode.MATH_SOLVER -> "Solve"
                            AiStudyMode.NOTE_SUMMARIZER -> "Summarize"
                            AiStudyMode.FLASHCARDS -> "Create Flashcards"
                        }
                    )
                }
            }
        }

        attachedBitmap?.let { bmp ->
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = "Attached study photo",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(52.dp)
                            .clip(RoundedCornerShape(10.dp))
                    )
                    Text(
                        text = "Photo attached",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = onClearAiImage,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "Remove attached photo")
                    }
                }
            }
        }

        when (val state = aiUiState) {
            AiStudyUiState.Idle -> Unit
            AiStudyUiState.Loading -> {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        Text("Generating response...", style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }

            is AiStudyUiState.Streaming -> {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.75f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ai_study_output_card")
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = state.headline,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = state.text,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }

            is AiStudyUiState.Success -> {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ai_study_output_card")
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = state.headline,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = state.text,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        if (cloudSyncViewModel != null) {
                            OutlinedButton(
                                onClick = {
                                    cloudSyncViewModel.saveAiStudyNote(
                                        mode = state.mode,
                                        prompt = state.prompt,
                                        headline = state.headline,
                                        body = state.text
                                    ) { res ->
                                        scope.launch {
                                            res.onSuccess {
                                                snackbarHostState.showSnackbar("Saved study note to Cloud!")
                                            }.onFailure { err ->
                                                snackbarHostState.showSnackbar(err.localizedMessage ?: "Failed to save note")
                                            }
                                        }
                                    }
                                },
                                modifier = Modifier.testTag("save_ai_study_note_button")
                            ) {
                                Icon(Icons.Default.BookmarkAdded, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Save to Cloud Notes")
                            }
                        }
                    }
                }
            }

            is AiStudyUiState.Error -> {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ai_study_error_card")
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Request Error",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                        Text(
                            text = state.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                }
            }
        }

        if (cloudSyncViewModel != null) {
            val savedNotesState by cloudSyncViewModel.aiStudyNotes.collectAsStateWithLifecycle()
            when (val ns = savedNotesState) {
                is CloudStreamState.Success -> {
                    if (ns.data.isNotEmpty()) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                        Text(
                            text = "Saved Cloud Notes (${ns.data.size})",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        ns.data.take(6).forEach { note ->
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.Top,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Text(
                                            text = "${note.resolvedMode().label} • ${note.headline}",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = note.body,
                                            style = MaterialTheme.typography.bodySmall,
                                            maxLines = 3,
                                            overflow = TextOverflow.Ellipsis,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            cloudSyncViewModel.deleteAiStudyNote(note.id) { res ->
                                                scope.launch {
                                                    res.onSuccess { snackbarHostState.showSnackbar("Study note removed") }
                                                        .onFailure { err -> snackbarHostState.showSnackbar(err.localizedMessage ?: "Delete failed") }
                                                }
                                            }
                                        },
                                        modifier = Modifier.minimumInteractiveComponentSize()
                                    ) {
                                        Icon(Icons.Default.DeleteOutline, contentDescription = "Delete study note", tint = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        }
                    }
                }

                is CloudStreamState.Error -> {
                    Text(ns.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }

                CloudStreamState.Loading -> Unit
            }
        }
    }
}

@Composable
private fun OfflineSearchSection(
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    searchResults: List<OfflineSearchHit>,
    versions: List<DocumentVersionEntity>,
    onOpenDrawing: (Long) -> Unit,
    onOpenNotebook: (Long) -> Unit,
    onOpenPdf: (Long) -> Unit,
    onRestoreVersionSnapshot: (DocumentVersionEntity) -> Unit,
) {
    HubCard(
        title = "Search Documents",
        icon = Icons.Default.Search
    ) {
        OutlinedTextField(
            value = searchQuery,
            onValueChange = onSearchQueryChange,
            label = { Text("Search boards, notebooks, PDFs") },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("global_search_input")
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
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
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
                        text = "${hit.sourceType} • ${hit.title}",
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

@Composable
private fun CloudAndLocalBackupSection(
    signedInUser: FirebaseUser?,
    cloudSyncViewModel: CloudSyncViewModel?,
    credentialManager: CredentialManager?,
    snackbarHostState: SnackbarHostState,
    isBackingUp: Boolean,
    onExportJson: () -> Unit,
    onLaunchJsonRestore: () -> Unit,
    onRefreshVersions: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    HubCard(
        title = "Cloud Sync & Local Backup",
        icon = Icons.Default.Backup
    ) {
        if (signedInUser == null || cloudSyncViewModel == null) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.CloudOff, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text(
                            text = "Sign in with Google to back up drawings, notebooks, and AI study notes across devices.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    GoogleSignInButton(
                        onAuthSuccess = {
                            scope.launch {
                                snackbarHostState.showSnackbar("Signed in! Cloud sync is ready.")
                            }
                        },
                        onAuthError = { msg ->
                            scope.launch {
                                snackbarHostState.showSnackbar(msg)
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        } else {
            val profileState by cloudSyncViewModel.userProfile.collectAsStateWithLifecycle()
            val backupsState by cloudSyncViewModel.cloudBackups.collectAsStateWithLifecycle()
            val isCloudBusy by cloudSyncViewModel.isBusy.collectAsStateWithLifecycle()
            var syncTitle by remember { mutableStateOf("ScreenInk Backup") }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("cloud_signed_in_banner")
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            Icons.Default.CloudDone,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Column {
                            Text(
                                text = signedInUser.displayName ?: "Signed In",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                            val subtitle = when (val ps = profileState) {
                                is CloudStreamState.Success -> ps.data?.lastSyncSummary ?: signedInUser.email ?: "Connected"
                                is CloudStreamState.Error -> ps.message
                                CloudStreamState.Loading -> "Syncing profile..."
                            }
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    TextButton(
                        onClick = {
                            signOutWithCleanup(
                                credentialManager = credentialManager,
                                scope = scope,
                                onSignOutComplete = {
                                    scope.launch {
                                        snackbarHostState.showSnackbar("Signed out of Cloud Sync")
                                    }
                                }
                            )
                        },
                        modifier = Modifier.testTag("cloud_sign_out_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Sign Out")
                    }
                }
            }

            OutlinedTextField(
                value = syncTitle,
                onValueChange = { syncTitle = it },
                label = { Text("Cloud Snapshot Name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Button(
                enabled = !isCloudBusy,
                onClick = {
                    cloudSyncViewModel.syncWorkspaceToCloud(syncTitle) { result ->
                        scope.launch {
                            result.onSuccess { summary ->
                                snackbarHostState.showSnackbar("Cloud backup saved: $summary")
                            }.onFailure { err ->
                                snackbarHostState.showSnackbar(err.localizedMessage ?: "Cloud sync failed")
                            }
                        }
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("cloud_sync_now_button")
            ) {
                if (isCloudBusy) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Syncing...")
                } else {
                    Icon(Icons.Default.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Sync Workspace to Cloud")
                }
            }

            when (val bs = backupsState) {
                CloudStreamState.Loading -> {
                    Text("Loading cloud backups...", style = MaterialTheme.typography.bodySmall)
                }

                is CloudStreamState.Error -> {
                    Text(
                        text = bs.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                is CloudStreamState.Success -> {
                    if (bs.data.isEmpty()) {
                        Text(
                            text = "No cloud snapshots yet.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        bs.data.take(6).forEach { record ->
                            val ts = record.updatedAt ?: record.createdAt ?: Timestamp.now()
                            val dateLabel = DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(ts.toDate())
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(record.title, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                        Text("${record.summary} • $dateLabel", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    OutlinedButton(
                                        enabled = !isCloudBusy,
                                        onClick = {
                                            cloudSyncViewModel.restoreFromCloud(record) { res ->
                                                scope.launch {
                                                    res.onSuccess { out ->
                                                        onRefreshVersions()
                                                        snackbarHostState.showSnackbar("Restored ${out.drawingsRestored} boards & ${out.notebooksRestored} notebooks")
                                                    }.onFailure { err ->
                                                        snackbarHostState.showSnackbar(err.localizedMessage ?: "Restore failed")
                                                    }
                                                }
                                            }
                                        }
                                    ) {
                                        Text("Restore")
                                    }
                                    IconButton(
                                        enabled = !isCloudBusy,
                                        onClick = {
                                            cloudSyncViewModel.deleteCloudBackup(record.id) { res ->
                                                scope.launch {
                                                    res.onSuccess { snackbarHostState.showSnackbar("Cloud backup deleted") }
                                                        .onFailure { err -> snackbarHostState.showSnackbar(err.localizedMessage ?: "Delete failed") }
                                                }
                                            }
                                        },
                                        modifier = Modifier.minimumInteractiveComponentSize()
                                    ) {
                                        Icon(Icons.Default.DeleteOutline, contentDescription = "Delete cloud backup", tint = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Button(
                enabled = !isBackingUp,
                onClick = onExportJson,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("export_full_backup_button")
            ) {
                Text("Export JSON")
            }
            OutlinedButton(
                enabled = !isBackingUp,
                onClick = onLaunchJsonRestore,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("import_full_backup_button")
            ) {
                Icon(Icons.Default.Restore, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Restore JSON")
            }
        }
    }
}

@Composable
private fun VersionHistorySection(
    versions: List<DocumentVersionEntity>,
    onRestoreVersionSnapshot: (DocumentVersionEntity) -> Unit,
) {
    HubCard(
        title = "Document Snapshots (${versions.size})",
        icon = Icons.Default.History
    ) {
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

@Composable
private fun HubCard(
    title: String,
    icon: ImageVector,
    content: @Composable () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.16f))
            content()
        }
    }
}
