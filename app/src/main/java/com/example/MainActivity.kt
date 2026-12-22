package com.example

import android.Manifest
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.content.res.Resources
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.content.ContextCompat
import androidx.credentials.CredentialManager
import android.content.SharedPreferences
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ai.configureAppCheck
import com.example.bluetooth.BtMouseActionBridge
import com.example.cloud.HtmlCloudSyncManager
import com.example.cloud.attemptAutoSignIn
import com.example.data.BackupManager
import com.example.data.GitHubUpdateChecker
import com.example.data.LocalStudySuiteRepository
import com.example.data.OverlayCaptureRepository
import com.example.data.ScreenInkSettingsStore
import com.example.data.WorkspaceStorageStats
import com.example.data.local.PanDrawDatabase
import com.example.model.AppDestination
import com.example.model.AppThemeMode
import com.example.model.CanvasWorkspaceMode
import com.example.model.GitHubReleaseInfo
import com.example.model.HomeTab
import com.example.overlay.ScreenDrawOverlayService
import com.example.ui.BluetoothMouseScreen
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
import com.example.ui.components.OverlayPermissionDialog
import com.example.ui.ssc.SscTutorHostScreen
import com.example.ui.theme.AtelierTheme
import com.example.util.ImageUtils
import com.example.viewmodel.BluetoothMouseViewModel
import com.example.viewmodel.HtmlStudioViewModel
import com.example.viewmodel.NotebookViewModel
import com.example.viewmodel.PanDrawViewModel
import com.example.viewmodel.PdfStudioViewModel
import com.example.viewmodel.SscTutorViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

private const val PREFS_NAME = "atelier_app_prefs"
private const val LEGACY_PREFS_NAME = "pandraw_prefs"
private const val KEY_THEME_MODE = "theme_mode"
private const val KEY_LAST_DEST = "last_dest"
private const val KEY_LAST_TAB = "last_tab"
private const val KEY_LAST_PDF_ID = "last_pdf_id"
private const val KEY_LAST_NOTEBOOK_ID = "last_notebook_id"
private const val KEY_LAST_HTML_ID = "last_html_id"

private fun openMigratedAppPrefs(context: Context): SharedPreferences {
    val target = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    if (target.all.isEmpty()) {
        val legacy = context.getSharedPreferences(LEGACY_PREFS_NAME, Context.MODE_PRIVATE)
        if (legacy.all.isNotEmpty()) {
            target.edit().apply {
                legacy.getString(KEY_THEME_MODE, null)?.let { putString(KEY_THEME_MODE, it) }
                legacy.getString(KEY_LAST_DEST, null)?.let { putString(KEY_LAST_DEST, it) }
                legacy.getString(KEY_LAST_TAB, null)?.let { putString(KEY_LAST_TAB, it) }
                if (legacy.contains(KEY_LAST_PDF_ID)) {
                    putLong(KEY_LAST_PDF_ID, legacy.getLong(KEY_LAST_PDF_ID, -1L))
                }
                if (legacy.contains(KEY_LAST_NOTEBOOK_ID)) {
                    putLong(KEY_LAST_NOTEBOOK_ID, legacy.getLong(KEY_LAST_NOTEBOOK_ID, -1L))
                }
            }.apply()
        }
    }
    return target
}

private class LocaleAwareActivityContext(
    base: Context,
    private val localizedResources: Resources,
) : ContextWrapper(base) {
    override fun getResources(): Resources = localizedResources
}

class MainActivity : ComponentActivity() {

    companion object {
        const val EXTRA_ACTION = "com.example.EXTRA_ACTION"
        const val ACTION_REQUEST_OVERLAY = "request_overlay"
        const val ACTION_OPEN_NOTEBOOKS = "open_notebooks"
        const val ACTION_OPEN_CAPTURE_VAULT = "open_capture_vault"
    }

    private val pendingLaunchAction = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureAppCheck(this, intent)
        enableEdgeToEdge()
        pendingLaunchAction.value = intent?.getStringExtra(EXTRA_ACTION)
        setContent {
            AtelierApp(
                launchAction = pendingLaunchAction.value,
                onConsumeLaunchAction = { pendingLaunchAction.value = null }
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.hasExtra("FIREBASE_APPCHECK_DEBUG_TOKEN")) {
            configureAppCheck(this, intent)
        }
        pendingLaunchAction.value = intent.getStringExtra(EXTRA_ACTION)
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val code = event.keyCode
        if (code == KeyEvent.KEYCODE_VOLUME_UP || code == KeyEvent.KEYCODE_VOLUME_DOWN) {
            if (event.action == KeyEvent.ACTION_DOWN) {
                if (BtMouseActionBridge.handleVolumeKey(isVolumeUp = code == KeyEvent.KEYCODE_VOLUME_UP)) {
                    return true
                }
            } else if (event.action == KeyEvent.ACTION_UP) {
                if (BtMouseActionBridge.handleVolumeKeyConsumeOnly()) {
                    return true
                }
            }
        }
        return super.dispatchKeyEvent(event)
    }
}

@Composable
private fun AtelierApp(
    launchAction: String?,
    onConsumeLaunchAction: () -> Unit,
) {
    val activityContext = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val prefs = remember(activityContext) {
        openMigratedAppPrefs(activityContext.applicationContext)
    }
    val settingsStore = remember(activityContext) { ScreenInkSettingsStore(activityContext.applicationContext) }
    val captureRepo = remember(activityContext) { OverlayCaptureRepository.getInstance(activityContext.applicationContext) }
    val studySuiteRepo = remember(activityContext.applicationContext) {
        val db = PanDrawDatabase.getInstance(activityContext.applicationContext)
        LocalStudySuiteRepository(
            context = activityContext.applicationContext,
            notebookDao = db.notebookDao(),
            pdfDao = db.pdfDocumentDao(),
            studyDao = db.studySessionDao(),
            drawingDao = db.savedDrawingDao(),
            htmlDao = db.htmlDocumentDao()
        )
    }

    val viewModel: PanDrawViewModel = viewModel(
        factory = remember(activityContext.applicationContext) {
            PanDrawViewModel.factory(activityContext.applicationContext)
        }
    )
    val pdfViewModel: PdfStudioViewModel = viewModel(
        factory = remember(activityContext.applicationContext) {
            PdfStudioViewModel.factory(activityContext.applicationContext)
        }
    )
    val notebookViewModel: NotebookViewModel = viewModel(
        factory = remember(activityContext.applicationContext) {
            NotebookViewModel.factory(activityContext.applicationContext)
        }
    )
    val htmlViewModel: HtmlStudioViewModel = viewModel(
        factory = remember(activityContext.applicationContext) {
            HtmlStudioViewModel.factory(activityContext.applicationContext)
        }
    )
    val sscTutorViewModel: SscTutorViewModel = viewModel()
    val bluetoothMouseViewModel: BluetoothMouseViewModel = viewModel(
        factory = remember(activityContext.applicationContext) {
            BluetoothMouseViewModel.factory(activityContext.applicationContext as android.app.Application)
        }
    )

    val settings by settingsStore.settings.collectAsStateWithLifecycle()
    val onboardingCompleted by settingsStore.onboardingCompleted.collectAsStateWithLifecycle()

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val drawingHistory by viewModel.drawingHistory.collectAsStateWithLifecycle()
    val autoSaveDraft by viewModel.autoSaveDraftSummary.collectAsStateWithLifecycle()
    val pdfDocuments by pdfViewModel.pdfDocuments.collectAsStateWithLifecycle()
    val pdfEditorState by pdfViewModel.uiState.collectAsStateWithLifecycle()
    val htmlDocuments by htmlViewModel.htmlDocuments.collectAsStateWithLifecycle()
    val htmlEditorState by htmlViewModel.uiState.collectAsStateWithLifecycle()
    val notebooks by notebookViewModel.notebooks.collectAsStateWithLifecycle()
    val notebookFolders by notebookViewModel.folders.collectAsStateWithLifecycle()
    val notebookEditorState by notebookViewModel.uiState.collectAsStateWithLifecycle()
    val overlayRunning by ScreenDrawOverlayService.isRunning.collectAsStateWithLifecycle()
    val captures by captureRepo.captures.collectAsStateWithLifecycle()
    val recordings by captureRepo.recordings.collectAsStateWithLifecycle()

    var availableUpdate by remember { mutableStateOf<GitHubReleaseInfo?>(null) }
    var showUpdatePopup by remember { mutableStateOf(false) }
    var sessionDismissedPopupTag by remember { mutableStateOf("") }
    var isCheckingUpdates by remember { mutableStateOf(false) }
    var isSplitWorkspaceActive by remember { mutableStateOf(false) }

    LaunchedEffect(uiState.currentDestination) {
        if (uiState.currentDestination !in setOf(AppDestination.PDF_EDITOR, AppDestination.HTML_STUDIO)) {
            isSplitWorkspaceActive = false
        }
    }

    LaunchedEffect(settings) {
        viewModel.applyPersonalizationSettings(settings)
        notebookViewModel.applyPersonalizationSettings(settings)
    }

    LaunchedEffect(settings.autoBackupFrequency) {
        runCatching {
            BackupManager.runScheduledAutoBackupIfDue(
                context = activityContext.applicationContext,
                db = PanDrawDatabase.getInstance(activityContext.applicationContext),
                settingsStore = settingsStore
            )
        }
    }

    LaunchedEffect(Unit) {
        val appCtx = activityContext.applicationContext
        val credManager = CredentialManager.create(activityContext)
        attemptAutoSignIn(
            context = activityContext,
            credentialManager = credManager,
            scope = scope,
            onAuthSuccess = {
                scope.launch {
                    val dao = PanDrawDatabase.getInstance(appCtx).htmlDocumentDao()
                    HtmlCloudSyncManager.getInstance(appCtx).syncAllNow(dao, preferCloudOnly = false)
                }
            },
            onUnauthenticated = {
                // Offline-first app: stay signed out quietly without interrupting local usage
            }
        )
    }

    LaunchedEffect(settings.autoCheckUpdates, settings.githubRepoSlug, settings.dismissedReleaseTag) {
        if (!settings.autoCheckUpdates) {
            availableUpdate = null
            showUpdatePopup = false
            return@LaunchedEffect
        }
        val slug = GitHubUpdateChecker.resolveRepoSlug(settings.githubRepoSlug)
        if (slug.isBlank() || isCheckingUpdates) return@LaunchedEffect
        isCheckingUpdates = true
        try {
            val checkResult = GitHubUpdateChecker.checkForUpdate(slug)
            settingsStore.setLastUpdateCheckAt(System.currentTimeMillis())
            val resolved = when (checkResult) {
                is com.example.data.UpdateCheckResult.UpdateAvailable -> {
                    checkResult.release.takeIf { it.tagName != settings.dismissedReleaseTag }
                }
                else -> null
            }
            availableUpdate = resolved
            if (resolved != null && resolved.tagName != sessionDismissedPopupTag) {
                showUpdatePopup = true
            }
        } finally {
            isCheckingUpdates = false
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            val latestSettings = settingsStore.settings.value
            if (event == Lifecycle.Event.ON_START && latestSettings.autoCheckUpdates && !isCheckingUpdates) {
                val slug = GitHubUpdateChecker.resolveRepoSlug(latestSettings.githubRepoSlug)
                val stale = (System.currentTimeMillis() - latestSettings.lastUpdateCheckAt) > 20_000L
                if (slug.isNotBlank() && stale) {
                    scope.launch {
                        isCheckingUpdates = true
                        try {
                            val checkResult = GitHubUpdateChecker.checkForUpdate(slug)
                            settingsStore.setLastUpdateCheckAt(System.currentTimeMillis())
                            if (checkResult is com.example.data.UpdateCheckResult.UpdateAvailable) {
                                val rel = checkResult.release
                                if (rel.tagName != latestSettings.dismissedReleaseTag) {
                                    availableUpdate = rel
                                    if (rel.tagName != sessionDismissedPopupTag) {
                                        showUpdatePopup = true
                                    }
                                }
                            }
                        } finally {
                            isCheckingUpdates = false
                        }
                    }
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val storageStats by produceState(
        initialValue = WorkspaceStorageStats(),
        uiState.currentDestination,
        drawingHistory.size,
        notebooks.size,
        pdfDocuments.size,
        htmlDocuments.size,
        captures.size
    ) {
        if (uiState.currentDestination == AppDestination.PERSONALIZE) {
            value = withContext(Dispatchers.IO) { studySuiteRepo.calculateStorageStats() }
        }
    }

    var showOverlayPermissionDialog by remember { mutableStateOf(false) }
    var awaitingOverlaySettingsReturn by remember { mutableStateOf(false) }
    var hasOverlayPerm by remember { mutableStateOf(Settings.canDrawOverlays(activityContext)) }

    val localizedContext = remember(activityContext, settings.language) {
        val locale = Locale.forLanguageTag(settings.language.code)
        val config = Configuration(activityContext.resources.configuration).apply {
            setLocale(locale)
        }
        val res = activityContext.createConfigurationContext(config).resources
        LocaleAwareActivityContext(activityContext, res)
    }

    LaunchedEffect(Unit) {
        val savedName = prefs.getString(KEY_THEME_MODE, settings.themeMode.name)
        val restoredTheme = AppThemeMode.entries.firstOrNull { it.name == savedName } ?: AppThemeMode.LIGHT
        viewModel.setThemeMode(restoredTheme)
        settingsStore.setThemeMode(restoredTheme)

        if (!onboardingCompleted) {
            viewModel.setDestination(AppDestination.ONBOARDING)
            return@LaunchedEffect
        }

        viewModel.selectHomeTab(HomeTab.STUDIO)
        viewModel.setDestination(AppDestination.HOME)
    }

    LaunchedEffect(launchAction) {
        when (launchAction) {
            MainActivity.ACTION_REQUEST_OVERLAY -> {
                settingsStore.completeOnboarding()
                viewModel.setDestination(AppDestination.HOME)
                showOverlayPermissionDialog = !Settings.canDrawOverlays(activityContext)
                onConsumeLaunchAction()
            }
            MainActivity.ACTION_OPEN_NOTEBOOKS -> {
                settingsStore.completeOnboarding()
                viewModel.selectHomeTab(HomeTab.NOTEBOOKS)
                viewModel.setDestination(AppDestination.HOME)
                onConsumeLaunchAction()
            }
            MainActivity.ACTION_OPEN_CAPTURE_VAULT -> {
                settingsStore.completeOnboarding()
                captureRepo.reload()
                viewModel.setDestination(AppDestination.CAPTURE_VAULT)
                onConsumeLaunchAction()
            }
            else -> Unit
        }
    }

    LaunchedEffect(overlayRunning) {
        viewModel.setOverlayActive(overlayRunning)
    }

    LaunchedEffect(settings) {
        if (overlayRunning) {
            ScreenDrawOverlayService.start(activityContext)
        }
    }

    val overlayStartedMsg = localizedContext.getString(R.string.overlay_started_message)
    val overlayStoppedMsg = localizedContext.getString(R.string.overlay_stopped_message)
    val photoErrMsg = localizedContext.getString(R.string.photo_load_error)
    val pdfImportErrMsg = localizedContext.getString(R.string.pdf_import_error)
    val htmlImportErrMsg = localizedContext.getString(R.string.html_import_error)

    fun persistNavigationState(dest: AppDestination, tab: HomeTab) {
        val safeDest = when (dest) {
            AppDestination.HOME, AppDestination.WHITEBOARD, AppDestination.PDF_EDITOR,
            AppDestination.NOTEBOOK_EDITOR, AppDestination.HTML_STUDIO -> dest
            else -> AppDestination.HOME
        }
        prefs.edit()
            .putString(KEY_LAST_DEST, safeDest.name)
            .putString(KEY_LAST_TAB, tab.name)
            .putLong(KEY_LAST_PDF_ID, pdfEditorState.documentId ?: -1L)
            .putLong(KEY_LAST_NOTEBOOK_ID, notebookEditorState.notebookId ?: -1L)
            .putLong(KEY_LAST_HTML_ID, htmlEditorState.documentId ?: -1L)
            .apply()
    }

    fun updateThemeMode(mode: AppThemeMode) {
        viewModel.setThemeMode(mode)
        settingsStore.setThemeMode(mode)
        prefs.edit().putString(KEY_THEME_MODE, mode.name).apply()
    }

    fun openOverlayPermissionSettings() {
        awaitingOverlaySettingsReturn = true
        val primaryIntent = Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:${activityContext.packageName}")
        )
        runCatching { activityContext.startActivity(primaryIntent) }
            .onFailure {
                runCatching {
                    activityContext.startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION))
                }
            }
    }

    fun openAppDetailsSettings() {
        awaitingOverlaySettingsReturn = true
        val infoIntent = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.parse("package:${activityContext.packageName}")
        )
        runCatching { activityContext.startActivity(infoIntent) }
    }

    fun startOverlayService() {
        if (!Settings.canDrawOverlays(activityContext)) {
            showOverlayPermissionDialog = true
            return
        }
        ScreenDrawOverlayService.start(activityContext)
        scope.launch { snackbarHostState.showSnackbar(overlayStartedMsg) }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ ->
        startOverlayService()
    }

    fun toggleOverlay(enable: Boolean) {
        if (!enable) {
            ScreenDrawOverlayService.stop(activityContext)
            scope.launch { snackbarHostState.showSnackbar(overlayStoppedMsg) }
            return
        }
        if (!Settings.canDrawOverlays(activityContext)) {
            showOverlayPermissionDialog = true
            return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(activityContext, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            startOverlayService()
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    hasOverlayPerm = Settings.canDrawOverlays(activityContext)
                    captureRepo.reload()
                    if (awaitingOverlaySettingsReturn) {
                        awaitingOverlaySettingsReturn = false
                        if (Settings.canDrawOverlays(activityContext) && onboardingCompleted) {
                            toggleOverlay(true)
                        }
                    }
                }
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> {
                    viewModel.flushAutoSaveNow()
                    pdfViewModel.persistCurrentPdf()
                    notebookViewModel.flushSaveNow()
                    htmlViewModel.persistCurrentHtml()
                    persistNavigationState(
                        dest = viewModel.uiState.value.currentDestination,
                        tab = viewModel.uiState.value.activeHomeTab
                    )
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val homePhotoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val bitmap = ImageUtils.loadBitmapFromUri(activityContext, uri)
                if (bitmap != null) {
                    prefs.edit().putString(KEY_LAST_DEST, AppDestination.WHITEBOARD.name).apply()
                    viewModel.openNewWhiteboard(
                        importedPhoto = bitmap,
                        settings = settings,
                        workspaceMode = CanvasWorkspaceMode.SCREENSHOT_MARKUP
                    )
                } else {
                    snackbarHostState.showSnackbar(photoErrMsg)
                }
            }
        }
    }

    val pdfPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                activityContext.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            pdfViewModel.importPdf(uri) { docId ->
                if (docId != null) {
                    prefs.edit()
                        .putLong(KEY_LAST_PDF_ID, docId)
                        .putString(KEY_LAST_DEST, AppDestination.PDF_EDITOR.name)
                        .apply()
                    viewModel.setDestination(AppDestination.PDF_EDITOR)
                } else {
                    scope.launch { snackbarHostState.showSnackbar(pdfImportErrMsg) }
                }
            }
        }
    }

    val htmlPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                activityContext.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            htmlViewModel.importHtml(uri) { docId ->
                if (docId != null) {
                    prefs.edit()
                        .putLong(KEY_LAST_HTML_ID, docId)
                        .putString(KEY_LAST_DEST, AppDestination.HTML_STUDIO.name)
                        .apply()
                    viewModel.setDestination(AppDestination.HTML_STUDIO)
                } else {
                    scope.launch { snackbarHostState.showSnackbar(htmlImportErrMsg) }
                }
            }
        }
    }

    var pendingExportHtmlDoc by remember { mutableStateOf<com.example.model.HtmlDocumentSummary?>(null) }
    val htmlLibraryExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/html")
    ) { uri ->
        val doc = pendingExportHtmlDoc
        pendingExportHtmlDoc = null
        if (uri != null && doc != null) {
            htmlViewModel.exportHtmlByIdToUri(activityContext, doc.id, uri) { ok ->
                scope.launch {
                    snackbarHostState.showSnackbar(
                        if (ok) "Exported ${com.example.util.HtmlUtils.sanitizeHtmlFileName(doc.title)}"
                        else "Could not export HTML file"
                    )
                }
            }
        }
    }

    val darkTheme = when (settings.themeMode) {
        AppThemeMode.DARK -> true
        AppThemeMode.LIGHT -> false
        AppThemeMode.SYSTEM -> isSystemInDarkTheme()
    }

    CompositionLocalProvider(LocalContext provides localizedContext) {
        AtelierTheme(darkTheme = darkTheme, customTheme = settings.customTheme) {
            AnimatedContent(
                targetState = uiState.currentDestination,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "app_destination_transition"
            ) { destination ->
                when (destination) {
                    AppDestination.ONBOARDING -> OnboardingScreen(
                        hasOverlayPermission = hasOverlayPerm,
                        onRequestOverlayPermission = ::openOverlayPermissionSettings,
                        onOpenAppInfo = ::openAppDetailsSettings,
                        onComplete = {
                            settingsStore.completeOnboarding()
                            viewModel.setDestination(AppDestination.HOME)
                        },
                        settings = settings,
                        onSelectInputMode = { mode -> settingsStore.setInputDrawMode(mode) },
                        onSelectThemeMode = ::updateThemeMode
                    )

                    AppDestination.HOME -> HomeScreen(
                        activeTab = uiState.activeHomeTab,
                        themeMode = settings.themeMode,
                        isOverlayActive = uiState.isOverlayActive,
                        drawingHistory = drawingHistory,
                        notebooks = notebooks,
                        pdfDocuments = pdfDocuments,
                        htmlDocuments = htmlDocuments,
                        folders = notebookFolders,
                        isGridView = settings.dashboardGridView,
                        autoSaveDraft = autoSaveDraft,
                        captureCount = captures.size,
                        availableUpdate = availableUpdate,
                        snackbarHostState = snackbarHostState,
                        onSelectTab = { tab ->
                            viewModel.selectHomeTab(tab)
                            prefs.edit().putString(KEY_LAST_TAB, tab.name).apply()
                        },
                        onSelectThemeMode = ::updateThemeMode,
                        onToggleGridView = settingsStore::setDashboardGridView,
                        onToggleOverlay = ::toggleOverlay,
                        onDismissUpdate = {
                            availableUpdate?.let { settingsStore.setDismissedReleaseTag(it.tagName) }
                            availableUpdate = null
                            showUpdatePopup = false
                        },
                        onInstallUpdate = { release ->
                            val targetUrl = release.apkDownloadUrl.ifBlank { release.htmlUrl }
                            if (targetUrl.isNotBlank()) {
                                runCatching {
                                    activityContext.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(targetUrl)))
                                }.onFailure {
                                    scope.launch { snackbarHostState.showSnackbar("No browser app found to open release") }
                                }
                            }
                        },
                        onOpenCaptureVault = { viewModel.setDestination(AppDestination.CAPTURE_VAULT) },
                        onOpenPersonalize = { viewModel.setDestination(AppDestination.PERSONALIZE) },
                        onOpenNotebookStudio = {
                            viewModel.selectHomeTab(HomeTab.NOTEBOOKS)
                            prefs.edit().putString(KEY_LAST_TAB, HomeTab.NOTEBOOKS.name).apply()
                        },
                        onOpenDrawingStudio = {
                            prefs.edit().putString(KEY_LAST_DEST, AppDestination.WHITEBOARD.name).apply()
                            viewModel.openNewDrawingStudio(settings = settings)
                        },
                        onOpenWhiteboard = {
                            prefs.edit().putString(KEY_LAST_DEST, AppDestination.WHITEBOARD.name).apply()
                            viewModel.openNewWhiteboard(
                                settings = settings,
                                workspaceMode = CanvasWorkspaceMode.INFINITE_WHITEBOARD
                            )
                        },
                        onOpenScreenAnnotation = {
                            captureRepo.reload()
                            viewModel.setDestination(AppDestination.SCREEN_ANNOTATION)
                        },
                        onImportPdfFromHome = { pdfPickerLauncher.launch(arrayOf("application/pdf")) },
                        onOpenHtmlStudio = {
                            viewModel.selectHomeTab(HomeTab.HTML_STUDIO)
                            prefs.edit().putString(KEY_LAST_TAB, HomeTab.HTML_STUDIO.name).apply()
                        },
                        onOpenSscTutor = {
                            sscTutorViewModel.refreshProgressFromStore()
                            prefs.edit().putString(KEY_LAST_DEST, AppDestination.SSC_TUTOR.name).apply()
                            viewModel.setDestination(AppDestination.SSC_TUTOR)
                        },
                        onOpenBluetoothMouse = {
                            viewModel.setDestination(AppDestination.BLUETOOTH_MOUSE)
                        },
                        onImportHtmlFromHome = {
                            htmlPickerLauncher.launch(arrayOf("text/html", "application/xhtml+xml", "text/plain", "*/*"))
                        },
                        onAnnotateScreenshot = {
                            homePhotoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        onResumeDraft = {
                            viewModel.restoreAutoSavedDraft { restored ->
                                if (restored) {
                                    prefs.edit().putString(KEY_LAST_DEST, AppDestination.WHITEBOARD.name).apply()
                                }
                            }
                        },
                        onDiscardDraft = viewModel::discardAutoSavedDraft,
                        onOpenSavedDrawing = { id ->
                            prefs.edit().putString(KEY_LAST_DEST, AppDestination.WHITEBOARD.name).apply()
                            viewModel.openSavedDrawing(id)
                        },
                        onRenameSavedDrawing = viewModel::renameDrawing,
                        onDuplicateSavedDrawing = { id ->
                            viewModel.duplicateDrawing(id) { newId ->
                                if (newId != null) {
                                    scope.launch { snackbarHostState.showSnackbar("Document duplicated") }
                                }
                            }
                        },
                        onMoveSavedDrawingToFolder = viewModel::moveDrawingToFolder,
                        onToggleFavoriteSavedDrawing = viewModel::toggleFavoriteDrawing,
                        onDeleteSavedDrawing = { id -> viewModel.deleteSavedDrawing(id) },
                        onOpenNotebook = { id ->
                            notebookViewModel.openNotebook(id) { ok ->
                                if (ok) {
                                    prefs.edit()
                                        .putLong(KEY_LAST_NOTEBOOK_ID, id)
                                        .putString(KEY_LAST_DEST, AppDestination.NOTEBOOK_EDITOR.name)
                                        .apply()
                                    viewModel.setDestination(AppDestination.NOTEBOOK_EDITOR)
                                }
                            }
                        },
                        onRenameNotebook = notebookViewModel::renameNotebook,
                        onDuplicateNotebook = { id ->
                            notebookViewModel.duplicateNotebook(id) { newId ->
                                if (newId != null) {
                                    scope.launch { snackbarHostState.showSnackbar("Notebook duplicated") }
                                }
                            }
                        },
                        onMoveNotebookToFolder = notebookViewModel::moveNotebookToFolder,
                        onToggleFavoriteNotebook = notebookViewModel::toggleFavoriteNotebook,
                        onDeleteNotebook = notebookViewModel::deleteNotebook,
                        onOpenPdf = { docId ->
                            pdfViewModel.openPdf(docId) { ok ->
                                if (ok) {
                                    prefs.edit()
                                        .putLong(KEY_LAST_PDF_ID, docId)
                                        .putString(KEY_LAST_DEST, AppDestination.PDF_EDITOR.name)
                                        .apply()
                                    viewModel.setDestination(AppDestination.PDF_EDITOR)
                                } else {
                                    scope.launch { snackbarHostState.showSnackbar(pdfImportErrMsg) }
                                }
                            }
                        },
                        onRenamePdf = pdfViewModel::renamePdf,
                        onMovePdfToFolder = pdfViewModel::movePdfToFolder,
                        onToggleFavoritePdf = pdfViewModel::toggleFavoritePdf,
                        onDeletePdf = pdfViewModel::deletePdf,
                        onOpenHtml = { docId ->
                            htmlViewModel.openHtml(docId) { ok ->
                                if (ok) {
                                    prefs.edit()
                                        .putLong(KEY_LAST_HTML_ID, docId)
                                        .putString(KEY_LAST_DEST, AppDestination.HTML_STUDIO.name)
                                        .apply()
                                    viewModel.setDestination(AppDestination.HTML_STUDIO)
                                } else {
                                    scope.launch { snackbarHostState.showSnackbar(htmlImportErrMsg) }
                                }
                            }
                        },
                        onRenameHtml = htmlViewModel::renameHtml,
                        onMoveHtmlToFolder = htmlViewModel::moveHtmlToFolder,
                        onToggleFavoriteHtml = htmlViewModel::toggleFavoriteHtml,
                        onDeleteHtml = htmlViewModel::deleteHtml,
                        onCreateFolder = notebookViewModel::createFolder,
                        onRenameFolder = notebookViewModel::renameFolder,
                        onDeleteFolder = notebookViewModel::deleteFolder,
                        pdfContent = {
                            PdfLibraryTab(
                                documents = pdfDocuments,
                                isImporting = pdfEditorState.isImporting,
                                captureCount = captures.size,
                                folders = notebookFolders,
                                onImportPdf = { pdfPickerLauncher.launch(arrayOf("application/pdf")) },
                                onOpenCaptureVault = { viewModel.setDestination(AppDestination.CAPTURE_VAULT) },
                                onOpenPdf = { docId ->
                                    pdfViewModel.openPdf(docId) { ok ->
                                        if (ok) {
                                            prefs.edit()
                                                .putLong(KEY_LAST_PDF_ID, docId)
                                                .putString(KEY_LAST_DEST, AppDestination.PDF_EDITOR.name)
                                                .apply()
                                            viewModel.setDestination(AppDestination.PDF_EDITOR)
                                        } else {
                                            scope.launch { snackbarHostState.showSnackbar(pdfImportErrMsg) }
                                        }
                                    }
                                },
                                onRenamePdf = pdfViewModel::renamePdf,
                                onMovePdfToFolder = pdfViewModel::movePdfToFolder,
                                onToggleFavoritePdf = pdfViewModel::toggleFavoritePdf,
                                onDeletePdf = { docId -> pdfViewModel.deletePdf(docId) }
                            )
                        },
                        notebooksContent = {
                            NotebooksLibraryTab(
                                notebooks = notebooks,
                                folders = notebookFolders,
                                onCreateFolder = notebookViewModel::createFolder,
                                onRenameFolder = notebookViewModel::renameFolder,
                                onDeleteFolder = notebookViewModel::deleteFolder,
                                onCreateNotebook = { title, subject, coverColorArgb, defaultStyle, folderId ->
                                    notebookViewModel.createNotebook(title, subject, coverColorArgb, defaultStyle, folderId) { id ->
                                        prefs.edit()
                                            .putLong(KEY_LAST_NOTEBOOK_ID, id)
                                            .putString(KEY_LAST_DEST, AppDestination.NOTEBOOK_EDITOR.name)
                                            .apply()
                                        viewModel.setDestination(AppDestination.NOTEBOOK_EDITOR)
                                    }
                                },
                                onRenameNotebook = notebookViewModel::renameNotebook,
                                onDeleteNotebook = notebookViewModel::deleteNotebook,
                                onMoveNotebookToFolder = notebookViewModel::moveNotebookToFolder,
                                onToggleFavoriteNotebook = notebookViewModel::toggleFavoriteNotebook,
                                onDuplicateNotebook = { id ->
                                    notebookViewModel.duplicateNotebook(id) { newId ->
                                        if (newId != null) {
                                            scope.launch { snackbarHostState.showSnackbar("Notebook duplicated") }
                                        }
                                    }
                                },
                                onOpenNotebook = { id ->
                                    notebookViewModel.openNotebook(id) { ok ->
                                        if (ok) {
                                            prefs.edit()
                                                .putLong(KEY_LAST_NOTEBOOK_ID, id)
                                                .putString(KEY_LAST_DEST, AppDestination.NOTEBOOK_EDITOR.name)
                                                .apply()
                                            viewModel.setDestination(AppDestination.NOTEBOOK_EDITOR)
                                        }
                                    }
                                },
                                onMergeFolderPdf = { folderId, folderName ->
                                    notebookViewModel.exportFolderAsPdf(folderId, folderName) { result ->
                                        val uri = result?.shareUri
                                        if (uri != null) {
                                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                                type = "application/pdf"
                                                putExtra(Intent.EXTRA_STREAM, uri)
                                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                            }
                                            activityContext.startActivity(Intent.createChooser(shareIntent, "Share Merged Folder PDF"))
                                        } else {
                                            scope.launch { snackbarHostState.showSnackbar("No notebooks in folder to merge") }
                                        }
                                    }
                                }
                            )
                        },
                        htmlContent = {
                            HtmlLibraryTab(
                                documents = htmlDocuments,
                                isImporting = htmlEditorState.isImporting,
                                folders = notebookFolders,
                                onImportHtml = {
                                    htmlPickerLauncher.launch(arrayOf("text/html", "application/xhtml+xml", "text/plain", "*/*"))
                                },
                                onCreateFromTemplate = { title, template ->
                                    htmlViewModel.createFromTemplate(title, template) { docId ->
                                        if (docId != null) {
                                            prefs.edit()
                                                .putLong(KEY_LAST_HTML_ID, docId)
                                                .putString(KEY_LAST_DEST, AppDestination.HTML_STUDIO.name)
                                                .apply()
                                            viewModel.setDestination(AppDestination.HTML_STUDIO)
                                        }
                                    }
                                },
                                onCreateFromRawHtml = { title, raw ->
                                    htmlViewModel.createFromRawHtml(title, raw) { docId ->
                                        if (docId != null) {
                                            prefs.edit()
                                                .putLong(KEY_LAST_HTML_ID, docId)
                                                .putString(KEY_LAST_DEST, AppDestination.HTML_STUDIO.name)
                                                .apply()
                                            viewModel.setDestination(AppDestination.HTML_STUDIO)
                                        }
                                    }
                                },
                                onGenerateWithAi = { titleHint, aiPrompt ->
                                    htmlViewModel.generateHtmlAppWithAi(
                                        titleHint = titleHint,
                                        prompt = aiPrompt,
                                        onResult = { docId ->
                                            if (docId != null) {
                                                prefs.edit()
                                                    .putLong(KEY_LAST_HTML_ID, docId)
                                                    .putString(KEY_LAST_DEST, AppDestination.HTML_STUDIO.name)
                                                    .apply()
                                                viewModel.setDestination(AppDestination.HTML_STUDIO)
                                            }
                                        },
                                        onErrorMsg = { err ->
                                            scope.launch { snackbarHostState.showSnackbar(err) }
                                        }
                                    )
                                },
                                onOpenHtml = { docId ->
                                    htmlViewModel.openHtml(docId) { ok ->
                                        if (ok) {
                                            prefs.edit()
                                                .putLong(KEY_LAST_HTML_ID, docId)
                                                .putString(KEY_LAST_DEST, AppDestination.HTML_STUDIO.name)
                                                .apply()
                                            viewModel.setDestination(AppDestination.HTML_STUDIO)
                                        } else {
                                            scope.launch { snackbarHostState.showSnackbar(htmlImportErrMsg) }
                                        }
                                    }
                                },
                                onRenameHtml = htmlViewModel::renameHtml,
                                onExportHtml = { doc ->
                                    pendingExportHtmlDoc = doc
                                    htmlLibraryExportLauncher.launch(
                                        com.example.util.HtmlUtils.sanitizeHtmlFileName(doc.title)
                                    )
                                },
                                onShareHtml = { doc ->
                                    htmlViewModel.prepareShareHtmlById(activityContext, doc.id) { shareUri, docTitle ->
                                        if (shareUri != null) {
                                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                                type = "text/html"
                                                putExtra(Intent.EXTRA_STREAM, shareUri)
                                                putExtra(
                                                    Intent.EXTRA_SUBJECT,
                                                    com.example.util.HtmlUtils.sanitizeHtmlFileName(docTitle)
                                                )
                                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                            }
                                            activityContext.startActivity(Intent.createChooser(shareIntent, "Share HTML File"))
                                        } else {
                                            scope.launch { snackbarHostState.showSnackbar("Could not prepare HTML file to share") }
                                        }
                                    }
                                },
                                onMoveHtmlToFolder = htmlViewModel::moveHtmlToFolder,
                                onToggleFavoriteHtml = htmlViewModel::toggleFavoriteHtml,
                                onDeleteHtml = htmlViewModel::deleteHtml
                            )
                        }
                    )

                    AppDestination.WHITEBOARD -> PanDrawScreen(
                        viewModel = viewModel,
                        snackbarHostState = snackbarHostState,
                        onSelectThemeMode = ::updateThemeMode,
                        onToggleOverlay = ::toggleOverlay,
                        onNavigateHome = {
                            prefs.edit().putString(KEY_LAST_DEST, AppDestination.HOME.name).apply()
                            viewModel.navigateToHome()
                        },
                        settings = settings,
                        onSavePenPreset = settingsStore::addPenPreset,
                        onSavePalette = settingsStore::addColorPalette,
                        onDeletePalette = settingsStore::deleteColorPalette,
                        onAddCustomSticker = settingsStore::addCustomSticker,
                        onToggleStylusMenuAction = { action -> settingsStore.toggleStylusQuickMenuAction(action) },
                        onMoveStylusMenuAction = settingsStore::moveStylusQuickMenuAction,
                        onSaveStylusMenuColors = settingsStore::setStylusQuickMenuColors,
                        onResetStylusMenu = settingsStore::resetStylusQuickMenuDefaults
                    )

                    AppDestination.PDF_EDITOR -> {
                        val navigateBackFromPdf: () -> Unit = {
                            isSplitWorkspaceActive = false
                            prefs.edit().putString(KEY_LAST_DEST, AppDestination.HOME.name).apply()
                            viewModel.selectHomeTab(HomeTab.PDF_STUDIO)
                            viewModel.setDestination(AppDestination.HOME)
                        }
                        if (isSplitWorkspaceActive) {
                            SplitWorkspaceHost(
                                primaryTitle = pdfEditorState.title,
                                notebooks = notebooks,
                                notebookViewModel = notebookViewModel,
                                onExitSplit = { isSplitWorkspaceActive = false },
                                primaryPane = {
                                    PdfEditorScreen(
                                        viewModel = pdfViewModel,
                                        snackbarHostState = snackbarHostState,
                                        onNavigateBack = navigateBackFromPdf,
                                        settings = settings,
                                        isSplitViewActive = true,
                                        onToggleSplitView = { isSplitWorkspaceActive = false },
                                        onToggleStylusMenuAction = { action -> settingsStore.toggleStylusQuickMenuAction(action) },
                                        onMoveStylusMenuAction = settingsStore::moveStylusQuickMenuAction,
                                        onSaveStylusMenuColors = settingsStore::setStylusQuickMenuColors,
                                        onResetStylusMenu = settingsStore::resetStylusQuickMenuDefaults
                                    )
                                },
                                companionPane = {
                                    NotebookEditorScreen(
                                        viewModel = notebookViewModel,
                                        snackbarHostState = snackbarHostState,
                                        onNavigateBack = { isSplitWorkspaceActive = false },
                                        settings = settings,
                                        onSavePenPreset = settingsStore::addPenPreset,
                                        onSavePalette = settingsStore::addColorPalette,
                                        onDeletePalette = settingsStore::deleteColorPalette,
                                        onAddCustomSticker = settingsStore::addCustomSticker,
                                        onToggleStylusMenuAction = { action -> settingsStore.toggleStylusQuickMenuAction(action) },
                                        onMoveStylusMenuAction = settingsStore::moveStylusQuickMenuAction,
                                        onSaveStylusMenuColors = settingsStore::setStylusQuickMenuColors,
                                        onResetStylusMenu = settingsStore::resetStylusQuickMenuDefaults
                                    )
                                }
                            )
                        } else {
                            PdfEditorScreen(
                                viewModel = pdfViewModel,
                                snackbarHostState = snackbarHostState,
                                onNavigateBack = navigateBackFromPdf,
                                settings = settings,
                                isSplitViewActive = false,
                                onToggleSplitView = { isSplitWorkspaceActive = true },
                                onToggleStylusMenuAction = { action -> settingsStore.toggleStylusQuickMenuAction(action) },
                                onMoveStylusMenuAction = settingsStore::moveStylusQuickMenuAction,
                                onSaveStylusMenuColors = settingsStore::setStylusQuickMenuColors,
                                onResetStylusMenu = settingsStore::resetStylusQuickMenuDefaults
                            )
                        }
                    }

                    AppDestination.NOTEBOOK_EDITOR -> NotebookEditorScreen(
                        viewModel = notebookViewModel,
                        snackbarHostState = snackbarHostState,
                        onNavigateBack = {
                            prefs.edit().putString(KEY_LAST_DEST, AppDestination.HOME.name).apply()
                            viewModel.selectHomeTab(HomeTab.NOTEBOOKS)
                            viewModel.setDestination(AppDestination.HOME)
                        },
                        settings = settings,
                        onSavePenPreset = settingsStore::addPenPreset,
                        onSavePalette = settingsStore::addColorPalette,
                        onDeletePalette = settingsStore::deleteColorPalette,
                        onAddCustomSticker = settingsStore::addCustomSticker,
                        onToggleStylusMenuAction = { action -> settingsStore.toggleStylusQuickMenuAction(action) },
                        onMoveStylusMenuAction = settingsStore::moveStylusQuickMenuAction,
                        onSaveStylusMenuColors = settingsStore::setStylusQuickMenuColors,
                        onResetStylusMenu = settingsStore::resetStylusQuickMenuDefaults
                    )

                    AppDestination.PERSONALIZE -> PersonalizeScreen(
                        settings = settings,
                        settingsStore = settingsStore,
                        storageStats = storageStats,
                        onSelectTheme = ::updateThemeMode,
                        onRestoreVersionSnapshot = { version ->
                            viewModel.restoreVersionSnapshot(version)
                            prefs.edit().putString(KEY_LAST_DEST, AppDestination.WHITEBOARD.name).apply()
                        },
                        onReplayOnboarding = {
                            settingsStore.reopenOnboarding()
                            viewModel.setDestination(AppDestination.ONBOARDING)
                        },
                        onUpdateAvailable = { release ->
                            availableUpdate = release
                            sessionDismissedPopupTag = ""
                            showUpdatePopup = true
                        },
                        onBack = { viewModel.setDestination(AppDestination.HOME) }
                    )

                    AppDestination.CAPTURE_VAULT -> CaptureVaultScreen(
                        captures = captures,
                        recordings = recordings,
                        snackbarHostState = snackbarHostState,
                        onRenameCapture = { id, title ->
                            scope.launch { captureRepo.renameCapture(id, title) }
                        },
                        onDeleteCapture = { id ->
                            scope.launch {
                                captureRepo.deleteCapture(id)
                                snackbarHostState.showSnackbar("Capture deleted")
                            }
                        },
                        onSaveToPhotos = { item ->
                            scope.launch {
                                val ok = captureRepo.saveToPhotosGallery(item)
                                snackbarHostState.showSnackbar(
                                    if (ok) "Saved to Pictures/Atelier" else "Could not save image"
                                )
                            }
                        },
                        onShareImage = { item ->
                            scope.launch {
                                val uri = captureRepo.getShareImageUri(item)
                                if (uri != null) {
                                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "image/png"
                                        putExtra(Intent.EXTRA_STREAM, uri)
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    }
                                    activityContext.startActivity(Intent.createChooser(shareIntent, "Share Capture"))
                                } else {
                                    snackbarHostState.showSnackbar("Capture file not found")
                                }
                            }
                        },
                        onAnnotateInWhiteboard = { item ->
                            scope.launch {
                                val bmp = captureRepo.loadCaptureBitmap(item)
                                if (bmp != null) {
                                    prefs.edit().putString(KEY_LAST_DEST, AppDestination.WHITEBOARD.name).apply()
                                    viewModel.openNewWhiteboard(
                                        importedPhoto = bmp,
                                        settings = settings,
                                        workspaceMode = CanvasWorkspaceMode.SCREENSHOT_MARKUP
                                    )
                                } else {
                                    snackbarHostState.showSnackbar(photoErrMsg)
                                }
                            }
                        },
                        onCreatePdf = { title, orderedItems, openInStudio ->
                            scope.launch {
                                val result = captureRepo.exportCapturesAsPdf(title, orderedItems, saveToDownloads = true)
                                val uri = result?.shareUri
                                if (result == null || uri == null) {
                                    snackbarHostState.showSnackbar("Could not create PDF")
                                    return@launch
                                }
                                if (openInStudio) {
                                    pdfViewModel.importPdf(uri) { docId ->
                                        if (docId != null) {
                                            prefs.edit()
                                                .putLong(KEY_LAST_PDF_ID, docId)
                                                .putString(KEY_LAST_DEST, AppDestination.PDF_EDITOR.name)
                                                .apply()
                                            viewModel.setDestination(AppDestination.PDF_EDITOR)
                                        } else {
                                            scope.launch { snackbarHostState.showSnackbar("Saved PDF to Downloads/Atelier") }
                                        }
                                    }
                                } else {
                                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "application/pdf"
                                        putExtra(Intent.EXTRA_STREAM, uri)
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    }
                                    activityContext.startActivity(Intent.createChooser(shareIntent, "Share Captures PDF"))
                                    snackbarHostState.showSnackbar("PDF saved to Downloads/Atelier")
                                }
                            }
                        },
                        onPlayRecording = { rec ->
                            scope.launch {
                                val uri = captureRepo.getRecordingUri(rec)
                                if (uri != null) {
                                    val playIntent = Intent(Intent.ACTION_VIEW).apply {
                                        setDataAndType(uri, "video/mp4")
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    }
                                    runCatching {
                                        activityContext.startActivity(Intent.createChooser(playIntent, "Play Lesson Video"))
                                    }.onFailure {
                                        snackbarHostState.showSnackbar("No video player app found")
                                    }
                                } else {
                                    snackbarHostState.showSnackbar("Recording file not found")
                                }
                            }
                        },
                        onShareRecording = { rec ->
                            scope.launch {
                                val uri = captureRepo.getRecordingUri(rec)
                                if (uri != null) {
                                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "video/mp4"
                                        putExtra(Intent.EXTRA_STREAM, uri)
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    }
                                    activityContext.startActivity(Intent.createChooser(shareIntent, "Share Lesson Video"))
                                } else {
                                    snackbarHostState.showSnackbar("Recording file not found")
                                }
                            }
                        },
                        onDeleteRecording = { id ->
                            scope.launch {
                                captureRepo.deleteRecording(id)
                                snackbarHostState.showSnackbar("Recording deleted")
                            }
                        },
                        onStartOverlay = {
                            if (uiState.isOverlayActive) {
                                scope.launch { snackbarHostState.showSnackbar("Overlay is already active") }
                            } else {
                                toggleOverlay(true)
                            }
                        },
                        onBack = { viewModel.setDestination(AppDestination.HOME) }
                    )

                    AppDestination.SCREEN_ANNOTATION -> ScreenAnnotationScreen(
                        isOverlayActive = uiState.isOverlayActive,
                        hasOverlayPermission = hasOverlayPerm,
                        settings = settings,
                        captures = captures,
                        onToggleOverlay = ::toggleOverlay,
                        onOpenOverlaySettings = ::openOverlayPermissionSettings,
                        onOpenAppInfo = ::openAppDetailsSettings,
                        onPickScreenshotToAnnotate = {
                            homePhotoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        onAnnotateCapture = { item ->
                            scope.launch {
                                val bmp = captureRepo.loadCaptureBitmap(item)
                                if (bmp != null) {
                                    prefs.edit().putString(KEY_LAST_DEST, AppDestination.WHITEBOARD.name).apply()
                                    viewModel.openNewWhiteboard(
                                        importedPhoto = bmp,
                                        settings = settings,
                                        workspaceMode = CanvasWorkspaceMode.SCREENSHOT_MARKUP
                                    )
                                } else {
                                    snackbarHostState.showSnackbar(photoErrMsg)
                                }
                            }
                        },
                        onOpenCaptureVault = { viewModel.setDestination(AppDestination.CAPTURE_VAULT) },
                        onOpenOverlaySettingsTab = { viewModel.setDestination(AppDestination.PERSONALIZE) },
                        onBack = { viewModel.setDestination(AppDestination.HOME) }
                    )

                    AppDestination.HTML_STUDIO -> {
                        val navigateBackFromHtml: () -> Unit = {
                            isSplitWorkspaceActive = false
                            prefs.edit().putString(KEY_LAST_DEST, AppDestination.HOME.name).apply()
                            viewModel.selectHomeTab(HomeTab.HTML_STUDIO)
                            viewModel.setDestination(AppDestination.HOME)
                        }
                        if (isSplitWorkspaceActive) {
                            SplitWorkspaceHost(
                                primaryTitle = htmlEditorState.title,
                                notebooks = notebooks,
                                notebookViewModel = notebookViewModel,
                                onExitSplit = { isSplitWorkspaceActive = false },
                                primaryPane = {
                                    HtmlViewerScreen(
                                        viewModel = htmlViewModel,
                                        snackbarHostState = snackbarHostState,
                                        isSplitViewActive = true,
                                        onToggleSplitView = { isSplitWorkspaceActive = false },
                                        onDocumentOpened = { docId ->
                                            prefs.edit().putLong(KEY_LAST_HTML_ID, docId).apply()
                                        },
                                        onNavigateBack = navigateBackFromHtml
                                    )
                                },
                                companionPane = {
                                    NotebookEditorScreen(
                                        viewModel = notebookViewModel,
                                        snackbarHostState = snackbarHostState,
                                        onNavigateBack = { isSplitWorkspaceActive = false },
                                        settings = settings,
                                        onSavePenPreset = settingsStore::addPenPreset,
                                        onSavePalette = settingsStore::addColorPalette,
                                        onDeletePalette = settingsStore::deleteColorPalette,
                                        onAddCustomSticker = settingsStore::addCustomSticker,
                                        onToggleStylusMenuAction = { action -> settingsStore.toggleStylusQuickMenuAction(action) },
                                        onMoveStylusMenuAction = settingsStore::moveStylusQuickMenuAction,
                                        onSaveStylusMenuColors = settingsStore::setStylusQuickMenuColors,
                                        onResetStylusMenu = settingsStore::resetStylusQuickMenuDefaults
                                    )
                                }
                            )
                        } else {
                            HtmlViewerScreen(
                                viewModel = htmlViewModel,
                                snackbarHostState = snackbarHostState,
                                isSplitViewActive = false,
                                onToggleSplitView = { isSplitWorkspaceActive = true },
                                onDocumentOpened = { docId ->
                                    prefs.edit().putLong(KEY_LAST_HTML_ID, docId).apply()
                                },
                                onNavigateBack = navigateBackFromHtml
                            )
                        }
                    }

                    AppDestination.SSC_TUTOR -> SscTutorHostScreen(
                        viewModel = sscTutorViewModel,
                        onExitToHome = {
                            prefs.edit().putString(KEY_LAST_DEST, AppDestination.HOME.name).apply()
                            viewModel.setDestination(AppDestination.HOME)
                        }
                    )

                    AppDestination.BLUETOOTH_MOUSE -> BluetoothMouseScreen(
                        viewModel = bluetoothMouseViewModel,
                        onNavigateBack = {
                            viewModel.setDestination(AppDestination.HOME)
                        }
                    )
                }
            }

            if (showOverlayPermissionDialog) {
                OverlayPermissionDialog(
                    onGrantSettings = {
                        showOverlayPermissionDialog = false
                        openOverlayPermissionSettings()
                    },
                    onOpenAppInfo = {
                        showOverlayPermissionDialog = false
                        openAppDetailsSettings()
                    },
                    onDismiss = { showOverlayPermissionDialog = false }
                )
            }

            val popupRelease = availableUpdate
            if (showUpdatePopup && popupRelease != null) {
                GitHubUpdatePopupDialog(
                    release = popupRelease,
                    onInstall = {
                        sessionDismissedPopupTag = popupRelease.tagName
                        showUpdatePopup = false
                        val targetUrl = popupRelease.apkDownloadUrl.ifBlank { popupRelease.htmlUrl }
                        if (targetUrl.isNotBlank()) {
                            runCatching {
                                activityContext.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(targetUrl)))
                            }.onFailure {
                                scope.launch { snackbarHostState.showSnackbar("No browser app found to open release") }
                            }
                        }
                    },
                    onLater = {
                        sessionDismissedPopupTag = popupRelease.tagName
                        showUpdatePopup = false
                    },
                    onSkipVersion = {
                        settingsStore.setDismissedReleaseTag(popupRelease.tagName)
                        availableUpdate = null
                        showUpdatePopup = false
                    }
                )
            }
        }
    }
}
