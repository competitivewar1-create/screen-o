package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ai.configureAppCheck
import com.example.data.GitHubUpdateChecker
import com.example.data.LocalStudySuiteRepository
import com.example.data.ScreenInkSettingsStore
import com.example.data.UpdateCheckResult
import com.example.data.WorkspaceStorageStats
import com.example.data.local.PanDrawDatabase
import com.example.model.AppThemeMode
import com.example.model.GitHubReleaseInfo
import com.example.ui.PdfEditorScreen
import com.example.ui.PdfLibraryTab
import com.example.ui.PersonalizeScreen
import com.example.ui.StudyHomeScreen
import com.example.ui.StudyHomeTab
import com.example.ui.components.GitHubUpdatePopupDialog
import com.example.ui.ssc.SscTutorHostScreen
import com.example.ui.theme.AtelierTheme
import com.example.util.AppUpdateNotifier
import com.example.viewmodel.PdfStudioViewModel
import com.example.viewmodel.SscTutorViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class StudyRoute {
    HOME,
    GK_STUDIO,
    PDF_EDITOR,
    SETTINGS,
}

class MainActivity : ComponentActivity() {

    private val pdfViewModel: PdfStudioViewModel by viewModels {
        PdfStudioViewModel.factory(applicationContext)
    }
    private val sscTutorViewModel: SscTutorViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureAppCheck(this, intent)
        enableEdgeToEdge()

        setContent {
            AtelierStudyRoot(
                pdfViewModel = pdfViewModel,
                sscTutorViewModel = sscTutorViewModel,
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        configureAppCheck(this, intent)
    }

    override fun onStop() {
        pdfViewModel.persistCurrentPdf()
        super.onStop()
    }
}

@Composable
private fun AtelierStudyRoot(
    pdfViewModel: PdfStudioViewModel,
    sscTutorViewModel: SscTutorViewModel,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val settingsStore = remember { ScreenInkSettingsStore(context.applicationContext) }
    val studyRepo = remember {
        val db = PanDrawDatabase.getInstance(context.applicationContext)
        LocalStudySuiteRepository(
            context = context.applicationContext,
            notebookDao = db.notebookDao(),
            pdfDao = db.pdfDocumentDao(),
            studyDao = db.studySessionDao(),
            drawingDao = db.savedDrawingDao(),
            htmlDao = db.htmlDocumentDao(),
        )
    }

    val settings by settingsStore.settings.collectAsStateWithLifecycle()
    val pdfDocuments by pdfViewModel.pdfDocuments.collectAsStateWithLifecycle()
    val pdfUiState by pdfViewModel.uiState.collectAsStateWithLifecycle()

    var route by rememberSaveable { mutableStateOf(StudyRoute.GK_STUDIO) }
    var homeTab by rememberSaveable { mutableStateOf(StudyHomeTab.GK_STUDIO) }
    var availableUpdate by remember { mutableStateOf<GitHubReleaseInfo?>(null) }
    var showUpdateDialog by remember { mutableStateOf(false) }
    var shownUpdateDialogTag by rememberSaveable { mutableStateOf("") }
    var updateCheckTrigger by remember { mutableStateOf(0) }
    var storageStats by remember { mutableStateOf(WorkspaceStorageStats()) }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val elapsed = System.currentTimeMillis() - settingsStore.settings.value.lastUpdateCheckAt
                if (settingsStore.settings.value.autoCheckUpdates && elapsed >= 60 * 60 * 1000L) {
                    updateCheckTrigger += 1
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val resolvedRepoSlug = remember(settings.githubRepoSlug) {
        GitHubUpdateChecker.resolveRepoSlug(settings.githubRepoSlug)
    }

    LaunchedEffect(settings.autoCheckUpdates, resolvedRepoSlug, updateCheckTrigger) {
        if (!settings.autoCheckUpdates || resolvedRepoSlug.isBlank()) return@LaunchedEffect
        delay(800L)
        val result = GitHubUpdateChecker.checkForUpdate(resolvedRepoSlug)
        settingsStore.setLastUpdateCheckAt(System.currentTimeMillis())
        if (result is UpdateCheckResult.UpdateAvailable) {
            val release = result.release
            if (release.tagName != settingsStore.settings.value.dismissedReleaseTag) {
                availableUpdate = release
                if (shownUpdateDialogTag != release.tagName) {
                    shownUpdateDialogTag = release.tagName
                    showUpdateDialog = true
                }
                AppUpdateNotifier.notifyOnceIfAllowed(context, release)
            }
        }
    }

    LaunchedEffect(route) {
        if (route == StudyRoute.SETTINGS) {
            storageStats = studyRepo.calculateStorageStats()
        }
    }

    val pdfImportErr = stringResource(R.string.pdf_import_error)
    val pdfPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
            }
            pdfViewModel.importPdf(uri) { newId ->
                if (newId != null) {
                    route = StudyRoute.PDF_EDITOR
                } else {
                    scope.launch { snackbarHostState.showSnackbar(pdfImportErr) }
                }
            }
        }
    }

    val darkTheme = when (settings.themeMode) {
        AppThemeMode.DARK -> true
        AppThemeMode.LIGHT -> false
        AppThemeMode.SYSTEM -> isSystemInDarkTheme()
    }

    AtelierTheme(
        darkTheme = darkTheme,
        customTheme = settings.customTheme,
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            when (route) {
                StudyRoute.HOME -> {
                    StudyHomeScreen(
                        activeTab = homeTab,
                        themeMode = settings.themeMode,
                        pdfDocuments = pdfDocuments,
                        availableUpdate = availableUpdate,
                        snackbarHostState = snackbarHostState,
                        onSelectTab = { homeTab = it },
                        onToggleTheme = {
                            val next = if (darkTheme) AppThemeMode.LIGHT else AppThemeMode.DARK
                            settingsStore.setThemeMode(next)
                        },
                        onOpenSettings = { route = StudyRoute.SETTINGS },
                        onOpenGkStudio = { route = StudyRoute.GK_STUDIO },
                        onImportPdf = { pdfPickerLauncher.launch(arrayOf("application/pdf")) },
                        onOpenPdf = { id ->
                            pdfViewModel.openPdf(id) { ok ->
                                if (ok) route = StudyRoute.PDF_EDITOR
                            }
                        },
                        onInstallUpdate = { info ->
                            AppUpdateNotifier.openReleaseInBrowser(context, info)
                        },
                        onDismissUpdate = {
                            availableUpdate?.tagName?.let(settingsStore::setDismissedReleaseTag)
                            availableUpdate = null
                            showUpdateDialog = false
                        },
                        pdfContent = {
                            PdfLibraryTab(
                                documents = pdfDocuments,
                                isImporting = pdfUiState.isImporting,
                                onImportPdf = { pdfPickerLauncher.launch(arrayOf("application/pdf")) },
                                onOpenPdf = { id ->
                                    pdfViewModel.openPdf(id) { ok ->
                                        if (ok) route = StudyRoute.PDF_EDITOR
                                    }
                                },
                                onRenamePdf = pdfViewModel::renamePdf,
                                onMovePdfToFolder = pdfViewModel::movePdfToFolder,
                                onToggleFavoritePdf = pdfViewModel::toggleFavoritePdf,
                                onDeletePdf = pdfViewModel::deletePdf,
                            )
                        },
                    )
                }

                StudyRoute.GK_STUDIO -> {
                    SscTutorHostScreen(
                        viewModel = sscTutorViewModel,
                        onExitToHome = {
                            homeTab = StudyHomeTab.GK_STUDIO
                            route = StudyRoute.HOME
                        },
                        onOpenPdfViewer = {
                            homeTab = StudyHomeTab.PDF_VIEWER
                            route = StudyRoute.HOME
                        },
                        onOpenSettings = {
                            route = StudyRoute.SETTINGS
                        },
                    )
                }

                StudyRoute.PDF_EDITOR -> {
                    PdfEditorScreen(
                        viewModel = pdfViewModel,
                        snackbarHostState = snackbarHostState,
                        onNavigateBack = {
                            homeTab = StudyHomeTab.PDF_VIEWER
                            route = StudyRoute.HOME
                        },
                        settings = settings,
                        isSplitViewActive = false,
                        onToggleSplitView = null,
                        onToggleStylusMenuAction = { settingsStore.toggleStylusQuickMenuAction(it) },
                        onMoveStylusMenuAction = settingsStore::moveStylusQuickMenuAction,
                        onSaveStylusMenuColors = settingsStore::setStylusQuickMenuColors,
                        onResetStylusMenu = settingsStore::resetStylusQuickMenuDefaults,
                    )
                }

                StudyRoute.SETTINGS -> {
                    PersonalizeScreen(
                        settings = settings,
                        settingsStore = settingsStore,
                        storageStats = storageStats,
                        onSelectTheme = settingsStore::setThemeMode,
                        onRestoreVersionSnapshot = {},
                        onReplayOnboarding = {},
                        onUpdateAvailable = { release ->
                            availableUpdate = release
                            showUpdateDialog = true
                            AppUpdateNotifier.notifyOnceIfAllowed(context, release)
                        },
                        onBack = { route = StudyRoute.HOME },
                    )
                }
            }

            if (route == StudyRoute.SETTINGS || route == StudyRoute.GK_STUDIO) {
                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(16.dp),
                )
            }

            val popupRelease = availableUpdate
            if (showUpdateDialog && popupRelease != null) {
                GitHubUpdatePopupDialog(
                    release = popupRelease,
                    onInstall = {
                        showUpdateDialog = false
                        AppUpdateNotifier.openReleaseInBrowser(context, popupRelease)
                    },
                    onLater = { showUpdateDialog = false },
                    onSkipVersion = {
                        settingsStore.setDismissedReleaseTag(popupRelease.tagName)
                        availableUpdate = null
                        showUpdateDialog = false
                    },
                )
            }
        }
    }
}
