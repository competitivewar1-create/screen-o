package com.example

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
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
import com.example.data.OverlayCaptureRepository
import com.example.data.ScreenInkSettingsStore
import com.example.data.UpdateCheckResult
import com.example.data.WorkspaceStorageStats
import com.example.data.local.PanDrawDatabase
import com.example.model.AppDestination
import com.example.model.AppThemeMode
import com.example.model.GitHubReleaseInfo
import com.example.model.HomeTab
import com.example.model.HtmlDocumentSummary
import com.example.overlay.ScreenDrawOverlayService
import com.example.ui.CaptureVaultScreen
import com.example.ui.HomeScreen
import com.example.ui.HtmlLibraryTab
import com.example.ui.HtmlViewerScreen
import com.example.ui.NotebookEditorScreen
import com.example.ui.NotebooksLibraryTab
import com.example.ui.OnboardingScreen
import com.example.ui.PanDrawScreen
import com.example.ui.PdfEditorScreen
import com.example.ui.PdfLibraryTab
import com.example.ui.PersonalizeScreen
import com.example.ui.ScreenAnnotationScreen
import com.example.ui.SplitWorkspaceHost
import com.example.ui.components.GitHubUpdatePopupDialog
import com.example.ui.ssc.SscTutorHostScreen
import com.example.ui.theme.AtelierTheme
import com.example.util.AppUpdateNotifier
import com.example.util.HtmlUtils
import com.example.util.ImageUtils
import com.example.viewmodel.HtmlStudioViewModel
import com.example.viewmodel.NotebookViewModel
import com.example.viewmodel.PanDrawViewModel
import com.example.viewmodel.PdfStudioViewModel
import com.example.viewmodel.SscTutorViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    companion object {
        const val EXTRA_ACTION = "com.example.EXTRA_ACTION"
        const val ACTION_REQUEST_OVERLAY = "request_overlay"
        const val ACTION_OPEN_NOTEBOOKS = "open_notebooks"
        const val ACTION_OPEN_CAPTURE_VAULT = "open_capture_vault"
    }

    private val panDrawViewModel: PanDrawViewModel by viewModels {
        PanDrawViewModel.factory(applicationContext)
    }
    private val notebookViewModel: NotebookViewModel by viewModels {
        NotebookViewModel.factory(applicationContext)
    }
    private val pdfViewModel: PdfStudioViewModel by viewModels {
        PdfStudioViewModel.factory(applicationContext)
    }
    private val htmlViewModel: HtmlStudioViewModel by viewModels {
        HtmlStudioViewModel.factory(applicationContext)
    }
    private val sscTutorViewModel: SscTutorViewModel by viewModels()

    private val pendingIntentAction = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureAppCheck(this, intent)
        pendingIntentAction.value = intent?.getStringExtra(EXTRA_ACTION)
        enableEdgeToEdge()

        setContent {
            AtelierAppRoot(
                panDrawViewModel = panDrawViewModel,
                notebookViewModel = notebookViewModel,
                pdfViewModel = pdfViewModel,
                htmlViewModel = htmlViewModel,
                sscTutorViewModel = sscTutorViewModel,
                pendingAction = pendingIntentAction.value,
                onActionHandled = { pendingIntentAction.value = null }
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        configureAppCheck(this, intent)
        pendingIntentAction.value = intent.getStringExtra(EXTRA_ACTION)
    }

    override fun onStop() {
        panDrawViewModel.flushAutoSaveNow()
        notebookViewModel.flushSaveNow()
        pdfViewModel.persistCurrentPdf()
        htmlViewModel.persistCurrentHtml()
        super.onStop()
    }
}

@Composable
private fun AtelierAppRoot(
    panDrawViewModel: PanDrawViewModel,
    notebookViewModel: NotebookViewModel,
    pdfViewModel: PdfStudioViewModel,
    htmlViewModel: HtmlStudioViewModel,
    sscTutorViewModel: SscTutorViewModel,
    pendingAction: String?,
    onActionHandled: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val settingsStore = remember { ScreenInkSettingsStore(context.applicationContext) }
    val captureRepository = remember { OverlayCaptureRepository.getInstance(context.applicationContext) }
    val studyRepo = remember {
        val db = PanDrawDatabase.getInstance(context.applicationContext)
        LocalStudySuiteRepository(
            context = context.applicationContext,
            notebookDao = db.notebookDao(),
            pdfDao = db.pdfDocumentDao(),
            studyDao = db.studySessionDao(),
            drawingDao = db.savedDrawingDao(),
            htmlDao = db.htmlDocumentDao()
        )
    }

    val settings by settingsStore.settings.collectAsStateWithLifecycle()
    val onboardingCompleted by settingsStore.onboardingCompleted.collectAsStateWithLifecycle()
    val isOverlayRunning by ScreenDrawOverlayService.isRunning.collectAsStateWithLifecycle()
    val captures by captureRepository.captures.collectAsStateWithLifecycle()
    val recordings by captureRepository.recordings.collectAsStateWithLifecycle()

    val panState by panDrawViewModel.uiState.collectAsStateWithLifecycle()
    val drawingHistory by panDrawViewModel.drawingHistory.collectAsStateWithLifecycle()
    val autoSaveDraft by panDrawViewModel.autoSaveDraftSummary.collectAsStateWithLifecycle()
    val notebooks by notebookViewModel.notebooks.collectAsStateWithLifecycle()
    val folders by notebookViewModel.folders.collectAsStateWithLifecycle()
    val pdfDocuments by pdfViewModel.pdfDocuments.collectAsStateWithLifecycle()
    val pdfUiState by pdfViewModel.uiState.collectAsStateWithLifecycle()
    val htmlDocuments by htmlViewModel.htmlDocuments.collectAsStateWithLifecycle()
    val htmlUiState by htmlViewModel.uiState.collectAsStateWithLifecycle()

    var hasOverlayPermission by remember { mutableStateOf(Settings.canDrawOverlays(context)) }
    var isSplitViewActive by rememberSaveable { mutableStateOf(false) }
    var availableUpdate by remember { mutableStateOf<GitHubReleaseInfo?>(null) }
    var showUpdateDialog by remember { mutableStateOf(false) }
    var shownUpdateDialogTag by rememberSaveable { mutableStateOf("") }
    var updateCheckTrigger by remember { mutableStateOf(0) }
    var storageStats by remember { mutableStateOf(WorkspaceStorageStats()) }
    var pendingExportHtmlDoc by remember { mutableStateOf<HtmlDocumentSummary?>(null) }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasOverlayPermission = Settings.canDrawOverlays(context)
                captureRepository.reload()
                panDrawViewModel.setOverlayActive(ScreenDrawOverlayService.isRunning.value)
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

    LaunchedEffect(isOverlayRunning) {
        panDrawViewModel.setOverlayActive(isOverlayRunning)
    }

    LaunchedEffect(settings) {
        panDrawViewModel.applyPersonalizationSettings(settings)
        notebookViewModel.applyPersonalizationSettings(settings)
    }

    LaunchedEffect(onboardingCompleted) {
        if (!onboardingCompleted && panState.currentDestination == AppDestination.HOME) {
            panDrawViewModel.setDestination(AppDestination.ONBOARDING)
        } else if (onboardingCompleted && panState.currentDestination == AppDestination.ONBOARDING) {
            panDrawViewModel.setDestination(AppDestination.HOME)
        }
    }

    LaunchedEffect(panState.currentDestination) {
        if (panState.currentDestination == AppDestination.PERSONALIZE) {
            storageStats = studyRepo.calculateStorageStats()
        }
        if (panState.currentDestination != AppDestination.PDF_EDITOR &&
            panState.currentDestination != AppDestination.HTML_STUDIO
        ) {
            isSplitViewActive = false
        }
    }

    val pdfImportErr = stringResource(R.string.pdf_import_error)
    val htmlImportErr = stringResource(R.string.html_import_error)
    val photoLoadErr = stringResource(R.string.photo_load_error)
    val overlayStartedMsg = stringResource(R.string.overlay_started_message)
    val overlayStoppedMsg = stringResource(R.string.overlay_stopped_message)

    fun openOverlayPermissionSettings() {
        val intent = Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:${context.packageName}")
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }
    }

    fun openAppInfoSettings() {
        val intent = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.parse("package:${context.packageName}")
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }
    }

    fun toggleOverlay(enable: Boolean) {
        if (enable) {
            if (!Settings.canDrawOverlays(context)) {
                openOverlayPermissionSettings()
                scope.launch {
                    snackbarHostState.showSnackbar("Enable Display over other apps to start overlay")
                }
                return
            }
            ScreenDrawOverlayService.start(context)
            panDrawViewModel.setOverlayActive(true)
            scope.launch { snackbarHostState.showSnackbar(overlayStartedMsg) }
        } else {
            ScreenDrawOverlayService.stop(context)
            panDrawViewModel.setOverlayActive(false)
            scope.launch { snackbarHostState.showSnackbar(overlayStoppedMsg) }
        }
    }

    LaunchedEffect(pendingAction) {
        when (pendingAction) {
            MainActivity.ACTION_REQUEST_OVERLAY -> {
                if (Settings.canDrawOverlays(context)) {
                    ScreenDrawOverlayService.start(context)
                } else {
                    panDrawViewModel.setDestination(AppDestination.SCREEN_ANNOTATION)
                }
                onActionHandled()
            }
            MainActivity.ACTION_OPEN_NOTEBOOKS -> {
                panDrawViewModel.selectHomeTab(HomeTab.NOTEBOOKS)
                panDrawViewModel.setDestination(AppDestination.HOME)
                onActionHandled()
            }
            MainActivity.ACTION_OPEN_CAPTURE_VAULT -> {
                panDrawViewModel.setDestination(AppDestination.CAPTURE_VAULT)
                onActionHandled()
            }
        }
    }

    val pdfPickerLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            pdfViewModel.importPdf(uri) { newId ->
                if (newId != null) {
                    panDrawViewModel.setDestination(AppDestination.PDF_EDITOR)
                } else {
                    scope.launch { snackbarHostState.showSnackbar(pdfImportErr) }
                }
            }
        }
    }

    val htmlPickerLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            htmlViewModel.importHtml(uri) { newId ->
                if (newId != null) {
                    panDrawViewModel.setDestination(AppDestination.HTML_STUDIO)
                } else {
                    scope.launch { snackbarHostState.showSnackbar(htmlImportErr) }
                }
            }
        }
    }

    val htmlExportLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/html")
    ) { uri ->
        val doc = pendingExportHtmlDoc
        pendingExportHtmlDoc = null
        if (uri != null && doc != null) {
            htmlViewModel.exportHtmlByIdToUri(context, doc.id, uri) { ok ->
                scope.launch {
                    snackbarHostState.showSnackbar(
                        if (ok) "Exported ${HtmlUtils.sanitizeHtmlFileName(doc.title)}"
                        else "Could not export HTML file"
                    )
                }
            }
        }
    }

    val screenshotPickerLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val bmp = ImageUtils.loadBitmapFromUri(context, uri)
                if (bmp != null) {
                    panDrawViewModel.openNewWhiteboard(
                        importedPhoto = bmp,
                        settings = settings,
                        workspaceMode = com.example.model.CanvasWorkspaceMode.SCREENSHOT_MARKUP
                    )
                } else {
                    snackbarHostState.showSnackbar(photoLoadErr)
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
        customTheme = settings.customTheme
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            when (panState.currentDestination) {
                AppDestination.ONBOARDING -> {
                    OnboardingScreen(
                        hasOverlayPermission = hasOverlayPermission,
                        onRequestOverlayPermission = ::openOverlayPermissionSettings,
                        onOpenAppInfo = ::openAppInfoSettings,
                        onComplete = {
                            settingsStore.completeOnboarding()
                            panDrawViewModel.setDestination(AppDestination.HOME)
                        },
                        settings = settings,
                        onSelectInputMode = settingsStore::setInputDrawMode,
                        onSelectThemeMode = settingsStore::setThemeMode
                    )
                }

                AppDestination.HOME -> {
                    HomeScreen(
                        activeTab = panState.activeHomeTab,
                        themeMode = settings.themeMode,
                        isOverlayActive = isOverlayRunning,
                        drawingHistory = drawingHistory,
                        notebooks = notebooks,
                        pdfDocuments = pdfDocuments,
                        htmlDocuments = htmlDocuments,
                        folders = folders,
                        isGridView = settings.dashboardGridView,
                        autoSaveDraft = autoSaveDraft,
                        captureCount = captures.size,
                        availableUpdate = availableUpdate,
                        snackbarHostState = snackbarHostState,
                        onSelectTab = panDrawViewModel::selectHomeTab,
                        onSelectThemeMode = settingsStore::setThemeMode,
                        onToggleGridView = settingsStore::setDashboardGridView,
                        onToggleOverlay = ::toggleOverlay,
                        onDismissUpdate = {
                            availableUpdate?.tagName?.let(settingsStore::setDismissedReleaseTag)
                            availableUpdate = null
                            showUpdateDialog = false
                        },
                        onInstallUpdate = { info ->
                            AppUpdateNotifier.openReleaseInBrowser(context, info)
                        },
                        onOpenCaptureVault = { panDrawViewModel.setDestination(AppDestination.CAPTURE_VAULT) },
                        onOpenPersonalize = { panDrawViewModel.setDestination(AppDestination.PERSONALIZE) },
                        onOpenNotebookStudio = { panDrawViewModel.selectHomeTab(HomeTab.NOTEBOOKS) },
                        onOpenDrawingStudio = { panDrawViewModel.openNewDrawingStudio(settings = settings) },
                        onOpenWhiteboard = { panDrawViewModel.openNewWhiteboard(settings = settings) },
                        onOpenScreenAnnotation = { panDrawViewModel.setDestination(AppDestination.SCREEN_ANNOTATION) },
                        onImportPdfFromHome = { pdfPickerLauncher.launch(arrayOf("application/pdf")) },
                        onOpenHtmlStudio = { panDrawViewModel.selectHomeTab(HomeTab.HTML_STUDIO) },
                        onOpenSscTutor = { panDrawViewModel.setDestination(AppDestination.SSC_TUTOR) },
                        onImportHtmlFromHome = { htmlPickerLauncher.launch(arrayOf("text/html", "application/xhtml+xml")) },
                        onAnnotateScreenshot = {
                            screenshotPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        onResumeDraft = { panDrawViewModel.restoreAutoSavedDraft() },
                        onDiscardDraft = panDrawViewModel::discardAutoSavedDraft,
                        onOpenSavedDrawing = { id -> panDrawViewModel.openSavedDrawing(id) },
                        onRenameSavedDrawing = panDrawViewModel::renameDrawing,
                        onDuplicateSavedDrawing = { id -> panDrawViewModel.duplicateDrawing(id) },
                        onMoveSavedDrawingToFolder = panDrawViewModel::moveDrawingToFolder,
                        onToggleFavoriteSavedDrawing = panDrawViewModel::toggleFavoriteDrawing,
                        onDeleteSavedDrawing = panDrawViewModel::deleteSavedDrawing,
                        onOpenNotebook = { id ->
                            notebookViewModel.openNotebook(id) { ok ->
                                if (ok) panDrawViewModel.setDestination(AppDestination.NOTEBOOK_EDITOR)
                            }
                        },
                        onRenameNotebook = notebookViewModel::renameNotebook,
                        onDuplicateNotebook = { id -> notebookViewModel.duplicateNotebook(id) },
                        onMoveNotebookToFolder = notebookViewModel::moveNotebookToFolder,
                        onToggleFavoriteNotebook = notebookViewModel::toggleFavoriteNotebook,
                        onDeleteNotebook = notebookViewModel::deleteNotebook,
                        onOpenPdf = { id ->
                            pdfViewModel.openPdf(id) { ok ->
                                if (ok) panDrawViewModel.setDestination(AppDestination.PDF_EDITOR)
                            }
                        },
                        onRenamePdf = pdfViewModel::renamePdf,
                        onMovePdfToFolder = pdfViewModel::movePdfToFolder,
                        onToggleFavoritePdf = pdfViewModel::toggleFavoritePdf,
                        onDeletePdf = pdfViewModel::deletePdf,
                        onOpenHtml = { id ->
                            htmlViewModel.openHtml(id) { ok ->
                                if (ok) panDrawViewModel.setDestination(AppDestination.HTML_STUDIO)
                            }
                        },
                        onRenameHtml = htmlViewModel::renameHtml,
                        onMoveHtmlToFolder = htmlViewModel::moveHtmlToFolder,
                        onToggleFavoriteHtml = htmlViewModel::toggleFavoriteHtml,
                        onDeleteHtml = htmlViewModel::deleteHtml,
                        onCreateFolder = { name, color -> notebookViewModel.createFolder(name, color) },
                        onRenameFolder = notebookViewModel::renameFolder,
                        onDeleteFolder = notebookViewModel::deleteFolder,
                        pdfContent = {
                            PdfLibraryTab(
                                documents = pdfDocuments,
                                isImporting = pdfUiState.isImporting,
                                captureCount = captures.size,
                                folders = folders,
                                onImportPdf = { pdfPickerLauncher.launch(arrayOf("application/pdf")) },
                                onOpenCaptureVault = { panDrawViewModel.setDestination(AppDestination.CAPTURE_VAULT) },
                                onOpenPdf = { id ->
                                    pdfViewModel.openPdf(id) { ok ->
                                        if (ok) panDrawViewModel.setDestination(AppDestination.PDF_EDITOR)
                                    }
                                },
                                onRenamePdf = pdfViewModel::renamePdf,
                                onMovePdfToFolder = pdfViewModel::movePdfToFolder,
                                onToggleFavoritePdf = pdfViewModel::toggleFavoritePdf,
                                onDeletePdf = pdfViewModel::deletePdf
                            )
                        },
                        notebooksContent = {
                            NotebooksLibraryTab(
                                notebooks = notebooks,
                                folders = folders,
                                onCreateNotebook = { title, subject, color, style, folderId ->
                                    notebookViewModel.createNotebook(title, subject, color, style, folderId) { id ->
                                        if (id != null) {
                                            panDrawViewModel.setDestination(AppDestination.NOTEBOOK_EDITOR)
                                        }
                                    }
                                },
                                onRenameNotebook = notebookViewModel::renameNotebook,
                                onDeleteNotebook = notebookViewModel::deleteNotebook,
                                onOpenNotebook = { id ->
                                    notebookViewModel.openNotebook(id) { ok ->
                                        if (ok) panDrawViewModel.setDestination(AppDestination.NOTEBOOK_EDITOR)
                                    }
                                },
                                onCreateFolder = { name, color -> notebookViewModel.createFolder(name, color) },
                                onRenameFolder = notebookViewModel::renameFolder,
                                onDeleteFolder = notebookViewModel::deleteFolder,
                                onMoveNotebookToFolder = notebookViewModel::moveNotebookToFolder,
                                onToggleFavoriteNotebook = notebookViewModel::toggleFavoriteNotebook,
                                onDuplicateNotebook = { id -> notebookViewModel.duplicateNotebook(id) },
                                onMergeFolderPdf = { folderId, folderName ->
                                    notebookViewModel.exportFolderAsPdf(folderId, folderName, true) { res ->
                                        scope.launch {
                                            snackbarHostState.showSnackbar(
                                                if (res?.savedToDevice == true) "Exported $folderName PDF"
                                                else "Could not export folder PDF"
                                            )
                                        }
                                    }
                                }
                            )
                        },
                        htmlContent = {
                            HtmlLibraryTab(
                                documents = htmlDocuments,
                                isImporting = htmlUiState.isImporting,
                                folders = folders,
                                onImportHtml = { htmlPickerLauncher.launch(arrayOf("text/html", "application/xhtml+xml")) },
                                onCreateFromTemplate = { title, template ->
                                    htmlViewModel.createFromTemplate(title, template) { id ->
                                        if (id != null) panDrawViewModel.setDestination(AppDestination.HTML_STUDIO)
                                    }
                                },
                                onCreateFromRawHtml = { title, raw ->
                                    htmlViewModel.createFromRawHtml(title, raw) { id ->
                                        if (id != null) panDrawViewModel.setDestination(AppDestination.HTML_STUDIO)
                                    }
                                },
                                onGenerateWithAi = { titleHint, prompt ->
                                    htmlViewModel.generateHtmlAppWithAi(
                                        titleHint = titleHint,
                                        prompt = prompt,
                                        onResult = { id ->
                                            if (id != null) panDrawViewModel.setDestination(AppDestination.HTML_STUDIO)
                                        },
                                        onErrorMsg = { msg ->
                                            scope.launch { snackbarHostState.showSnackbar(msg) }
                                        }
                                    )
                                },
                                onOpenHtml = { id ->
                                    htmlViewModel.openHtml(id) { ok ->
                                        if (ok) panDrawViewModel.setDestination(AppDestination.HTML_STUDIO)
                                    }
                                },
                                onExportHtml = { doc ->
                                    pendingExportHtmlDoc = doc
                                    htmlExportLauncher.launch(HtmlUtils.sanitizeHtmlFileName(doc.title))
                                },
                                onShareHtml = { doc ->
                                    htmlViewModel.prepareShareHtmlById(context, doc.id) { uri, title ->
                                        if (uri != null) {
                                            val share = Intent(Intent.ACTION_SEND).apply {
                                                type = "text/html"
                                                putExtra(Intent.EXTRA_STREAM, uri)
                                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                            }
                                            context.startActivity(Intent.createChooser(share, "Share $title"))
                                        }
                                    }
                                },
                                onRenameHtml = htmlViewModel::renameHtml,
                                onMoveHtmlToFolder = htmlViewModel::moveHtmlToFolder,
                                onToggleFavoriteHtml = htmlViewModel::toggleFavoriteHtml,
                                onDeleteHtml = htmlViewModel::deleteHtml
                            )
                        }
                    )
                }

                AppDestination.WHITEBOARD -> {
                    PanDrawScreen(
                        viewModel = panDrawViewModel,
                        snackbarHostState = snackbarHostState,
                        onSelectThemeMode = settingsStore::setThemeMode,
                        onToggleOverlay = ::toggleOverlay,
                        onNavigateHome = { panDrawViewModel.navigateToHome() },
                        settings = settings,
                        onSavePenPreset = { settingsStore.addPenPreset(it) },
                        onSavePalette = { name, colors -> settingsStore.addColorPalette(name, colors) },
                        onDeletePalette = settingsStore::deleteColorPalette,
                        onAddCustomSticker = { settingsStore.addCustomSticker(it) },
                        onToggleStylusMenuAction = { settingsStore.toggleStylusQuickMenuAction(it) },
                        onMoveStylusMenuAction = settingsStore::moveStylusQuickMenuAction,
                        onSaveStylusMenuColors = settingsStore::setStylusQuickMenuColors,
                        onResetStylusMenu = settingsStore::resetStylusQuickMenuDefaults
                    )
                }

                AppDestination.NOTEBOOK_EDITOR -> {
                    NotebookEditorScreen(
                        viewModel = notebookViewModel,
                        snackbarHostState = snackbarHostState,
                        onNavigateBack = {
                            notebookViewModel.flushSaveNow()
                            panDrawViewModel.setDestination(AppDestination.HOME)
                        },
                        settings = settings,
                        onSavePenPreset = { settingsStore.addPenPreset(it) },
                        onSavePalette = { name, colors -> settingsStore.addColorPalette(name, colors) },
                        onDeletePalette = settingsStore::deleteColorPalette,
                        onAddCustomSticker = { settingsStore.addCustomSticker(it) },
                        onToggleStylusMenuAction = { settingsStore.toggleStylusQuickMenuAction(it) },
                        onMoveStylusMenuAction = settingsStore::moveStylusQuickMenuAction,
                        onSaveStylusMenuColors = settingsStore::setStylusQuickMenuColors,
                        onResetStylusMenu = settingsStore::resetStylusQuickMenuDefaults
                    )
                }

                AppDestination.PDF_EDITOR -> {
                    val primaryPane: @Composable () -> Unit = {
                        PdfEditorScreen(
                            viewModel = pdfViewModel,
                            snackbarHostState = snackbarHostState,
                            onNavigateBack = {
                                isSplitViewActive = false
                                panDrawViewModel.selectHomeTab(HomeTab.PDF_STUDIO)
                                panDrawViewModel.setDestination(AppDestination.HOME)
                            },
                            settings = settings,
                            isSplitViewActive = isSplitViewActive,
                            onToggleSplitView = { isSplitViewActive = !isSplitViewActive },
                            onToggleStylusMenuAction = { settingsStore.toggleStylusQuickMenuAction(it) },
                            onMoveStylusMenuAction = settingsStore::moveStylusQuickMenuAction,
                            onSaveStylusMenuColors = settingsStore::setStylusQuickMenuColors,
                            onResetStylusMenu = settingsStore::resetStylusQuickMenuDefaults
                        )
                    }
                    if (isSplitViewActive) {
                        SplitWorkspaceHost(
                            primaryTitle = pdfUiState.title,
                            notebooks = notebooks,
                            notebookViewModel = notebookViewModel,
                            onExitSplit = { isSplitViewActive = false },
                            primaryPane = primaryPane,
                            companionPane = {
                                NotebookEditorScreen(
                                    viewModel = notebookViewModel,
                                    snackbarHostState = snackbarHostState,
                                    onNavigateBack = { isSplitViewActive = false },
                                    settings = settings,
                                    onSavePenPreset = { settingsStore.addPenPreset(it) },
                                    onSavePalette = { name, colors -> settingsStore.addColorPalette(name, colors) },
                                    onDeletePalette = settingsStore::deleteColorPalette,
                                    onAddCustomSticker = { settingsStore.addCustomSticker(it) },
                                    onToggleStylusMenuAction = { settingsStore.toggleStylusQuickMenuAction(it) },
                                    onMoveStylusMenuAction = settingsStore::moveStylusQuickMenuAction,
                                    onSaveStylusMenuColors = settingsStore::setStylusQuickMenuColors,
                                    onResetStylusMenu = settingsStore::resetStylusQuickMenuDefaults
                                )
                            }
                        )
                    } else {
                        primaryPane()
                    }
                }

                AppDestination.HTML_STUDIO -> {
                    val primaryPane: @Composable () -> Unit = {
                        HtmlViewerScreen(
                            viewModel = htmlViewModel,
                            snackbarHostState = snackbarHostState,
                            onNavigateBack = {
                                isSplitViewActive = false
                                panDrawViewModel.selectHomeTab(HomeTab.HTML_STUDIO)
                                panDrawViewModel.setDestination(AppDestination.HOME)
                            },
                            isSplitViewActive = isSplitViewActive,
                            onToggleSplitView = { isSplitViewActive = !isSplitViewActive }
                        )
                    }
                    if (isSplitViewActive) {
                        SplitWorkspaceHost(
                            primaryTitle = htmlUiState.title,
                            notebooks = notebooks,
                            notebookViewModel = notebookViewModel,
                            onExitSplit = { isSplitViewActive = false },
                            primaryPane = primaryPane,
                            companionPane = {
                                NotebookEditorScreen(
                                    viewModel = notebookViewModel,
                                    snackbarHostState = snackbarHostState,
                                    onNavigateBack = { isSplitViewActive = false },
                                    settings = settings,
                                    onSavePenPreset = { settingsStore.addPenPreset(it) },
                                    onSavePalette = { name, colors -> settingsStore.addColorPalette(name, colors) },
                                    onDeletePalette = settingsStore::deleteColorPalette,
                                    onAddCustomSticker = { settingsStore.addCustomSticker(it) },
                                    onToggleStylusMenuAction = { settingsStore.toggleStylusQuickMenuAction(it) },
                                    onMoveStylusMenuAction = settingsStore::moveStylusQuickMenuAction,
                                    onSaveStylusMenuColors = settingsStore::setStylusQuickMenuColors,
                                    onResetStylusMenu = settingsStore::resetStylusQuickMenuDefaults
                                )
                            }
                        )
                    } else {
                        primaryPane()
                    }
                }

                AppDestination.SCREEN_ANNOTATION -> {
                    ScreenAnnotationScreen(
                        isOverlayActive = isOverlayRunning,
                        hasOverlayPermission = hasOverlayPermission,
                        settings = settings,
                        captures = captures,
                        onToggleOverlay = ::toggleOverlay,
                        onOpenOverlaySettings = ::openOverlayPermissionSettings,
                        onOpenAppInfo = ::openAppInfoSettings,
                        onPickScreenshotToAnnotate = {
                            screenshotPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        onAnnotateCapture = { item ->
                            scope.launch {
                                val bmp = captureRepository.loadCaptureBitmap(item)
                                if (bmp != null) {
                                    panDrawViewModel.openNewWhiteboard(
                                        importedPhoto = bmp,
                                        settings = settings,
                                        workspaceMode = com.example.model.CanvasWorkspaceMode.SCREENSHOT_MARKUP
                                    )
                                } else {
                                    snackbarHostState.showSnackbar(photoLoadErr)
                                }
                            }
                        },
                        onOpenCaptureVault = { panDrawViewModel.setDestination(AppDestination.CAPTURE_VAULT) },
                        onOpenOverlaySettingsTab = { panDrawViewModel.setDestination(AppDestination.PERSONALIZE) },
                        onBack = { panDrawViewModel.setDestination(AppDestination.HOME) }
                    )
                }

                AppDestination.CAPTURE_VAULT -> {
                    CaptureVaultScreen(
                        captures = captures,
                        recordings = recordings,
                        snackbarHostState = snackbarHostState,
                        onRenameCapture = { id, title ->
                            scope.launch { captureRepository.renameCapture(id, title) }
                        },
                        onDeleteCapture = { id ->
                            scope.launch { captureRepository.deleteCapture(id) }
                        },
                        onSaveToPhotos = { item ->
                            scope.launch {
                                val ok = captureRepository.saveToPhotosGallery(item)
                                snackbarHostState.showSnackbar(
                                    if (ok) "Saved capture to Photos" else "Could not save capture"
                                )
                            }
                        },
                        onShareImage = { item ->
                            scope.launch {
                                val uri = captureRepository.getShareImageUri(item)
                                if (uri != null) {
                                    val share = Intent(Intent.ACTION_SEND).apply {
                                        type = "image/png"
                                        putExtra(Intent.EXTRA_STREAM, uri)
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    }
                                    context.startActivity(Intent.createChooser(share, "Share Capture"))
                                }
                            }
                        },
                        onAnnotateInWhiteboard = { item ->
                            scope.launch {
                                val bmp = captureRepository.loadCaptureBitmap(item)
                                if (bmp != null) {
                                    panDrawViewModel.openNewWhiteboard(
                                        importedPhoto = bmp,
                                        settings = settings,
                                        workspaceMode = com.example.model.CanvasWorkspaceMode.SCREENSHOT_MARKUP
                                    )
                                } else {
                                    snackbarHostState.showSnackbar(photoLoadErr)
                                }
                            }
                        },
                        onCreatePdf = { title, items, openInStudio ->
                            scope.launch {
                                val res = captureRepository.exportCapturesAsPdf(title, items, saveToDownloads = true)
                                if (res?.savedToDevice == true) {
                                    snackbarHostState.showSnackbar("Saved PDF to Downloads/Atelier")
                                    if (openInStudio) {
                                        panDrawViewModel.selectHomeTab(HomeTab.PDF_STUDIO)
                                        panDrawViewModel.setDestination(AppDestination.HOME)
                                    }
                                } else {
                                    snackbarHostState.showSnackbar("Could not create PDF")
                                }
                            }
                        },
                        onPlayRecording = { rec ->
                            scope.launch {
                                val uri = captureRepository.getRecordingUri(rec)
                                if (uri != null) {
                                    val play = Intent(Intent.ACTION_VIEW).apply {
                                        setDataAndType(uri, "video/mp4")
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    }
                                    runCatching { context.startActivity(play) }
                                }
                            }
                        },
                        onShareRecording = { rec ->
                            scope.launch {
                                val uri = captureRepository.getRecordingUri(rec)
                                if (uri != null) {
                                    val share = Intent(Intent.ACTION_SEND).apply {
                                        type = "video/mp4"
                                        putExtra(Intent.EXTRA_STREAM, uri)
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    }
                                    context.startActivity(Intent.createChooser(share, "Share Lesson Video"))
                                }
                            }
                        },
                        onDeleteRecording = { id ->
                            scope.launch { captureRepository.deleteRecording(id) }
                        },
                        onStartOverlay = { toggleOverlay(true) },
                        onBack = { panDrawViewModel.setDestination(AppDestination.HOME) }
                    )
                }

                AppDestination.PERSONALIZE -> {
                    PersonalizeScreen(
                        settings = settings,
                        settingsStore = settingsStore,
                        storageStats = storageStats,
                        onSelectTheme = settingsStore::setThemeMode,
                        onRestoreVersionSnapshot = { version ->
                            panDrawViewModel.restoreVersionSnapshot(version)
                        },
                        onReplayOnboarding = {
                            settingsStore.reopenOnboarding()
                            panDrawViewModel.setDestination(AppDestination.ONBOARDING)
                        },
                        onUpdateAvailable = { release ->
                            availableUpdate = release
                            showUpdateDialog = true
                            AppUpdateNotifier.notifyOnceIfAllowed(context, release)
                        },
                        onBack = { panDrawViewModel.setDestination(AppDestination.HOME) }
                    )
                }

                AppDestination.SSC_TUTOR -> {
                    SscTutorHostScreen(
                        viewModel = sscTutorViewModel,
                        onExitToHome = { panDrawViewModel.setDestination(AppDestination.HOME) }
                    )
                }
            }

            if (panState.currentDestination == AppDestination.ONBOARDING ||
                panState.currentDestination == AppDestination.PERSONALIZE ||
                panState.currentDestination == AppDestination.SCREEN_ANNOTATION ||
                panState.currentDestination == AppDestination.SSC_TUTOR
            ) {
                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(16.dp)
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
                    onLater = {
                        showUpdateDialog = false
                    },
                    onSkipVersion = {
                        settingsStore.setDismissedReleaseTag(popupRelease.tagName)
                        availableUpdate = null
                        showUpdateDialog = false
                    }
                )
            }
        }
    }
}
