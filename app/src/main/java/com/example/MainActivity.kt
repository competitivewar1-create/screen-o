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
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.credentials.CredentialManager
import com.example.data.LocalBillingRepository
import com.example.data.LocalFriendRoomRepository
import com.example.data.LocalStudySuiteRepository
import com.example.data.OverlayCaptureRepository
import com.example.data.ScreenInkSettingsStore
import com.example.data.WorkspaceStorageStats
import com.example.data.local.PanDrawDatabase
import com.example.firebase.attemptAutoSignIn
import com.example.firebase.configureAppCheck
import com.example.firebase.safeAuthStateFlow
import com.example.firebase.safeCurrentFirebaseUser
import com.example.model.AppDestination
import com.example.model.AppThemeMode
import com.example.model.CanvasWorkspaceMode
import com.example.model.HomeTab
import com.example.model.defaultEnabledHomeModules
import com.example.overlay.ScreenDrawOverlayService
import com.example.ui.AllFeaturesScreen
import com.example.ui.CaptureVaultScreen
import com.example.ui.FriendRoomScreen
import com.example.ui.FutureFeaturesAndBackupScreen
import com.example.ui.HomeScreen
import com.example.ui.NotebookEditorScreen
import com.example.ui.NotebooksLibraryTab
import com.example.ui.OnboardingScreen
import com.example.ui.PanDrawScreen
import com.example.ui.PdfEditorScreen
import com.example.ui.PdfLibraryTab
import com.example.ui.PersonalizeScreen
import com.example.ui.PremiumScreen
import com.example.ui.ScreenAnnotationScreen
import com.example.ui.StudyTimerTab
import com.example.ui.components.AppUpdateDialog
import com.example.ui.components.FirstStartInputDialog
import com.example.ui.components.OverlayPermissionDialog
import com.example.ui.theme.PanDrawTheme
import com.example.util.ImageUtils
import com.example.viewmodel.AppUpdateViewModel
import com.example.viewmodel.NotebookViewModel
import com.example.viewmodel.PanDrawViewModel
import com.example.viewmodel.PdfStudioViewModel
import com.example.viewmodel.StudyTimerViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

private const val PREFS_NAME = "pandraw_prefs"
private const val KEY_THEME_MODE = "theme_mode"
private const val KEY_LAST_DEST = "last_dest"
private const val KEY_LAST_TAB = "last_tab"
private const val KEY_LAST_PDF_ID = "last_pdf_id"
private const val KEY_LAST_NOTEBOOK_ID = "last_notebook_id"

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
        // Configure App Check with launch intent before any UI, ViewModels, or Firebase operations.
        configureAppCheck(this, intent)
        enableEdgeToEdge()
        pendingLaunchAction.value = intent?.getStringExtra(EXTRA_ACTION)
        setContent {
            ScreenInkApp(
                launchAction = pendingLaunchAction.value,
                onConsumeLaunchAction = { pendingLaunchAction.value = null }
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        pendingLaunchAction.value = intent.getStringExtra(EXTRA_ACTION)
    }
}

@Composable
private fun ScreenInkApp(
    launchAction: String?,
    onConsumeLaunchAction: () -> Unit,
) {
    val activityContext = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val prefs = remember(activityContext) {
        activityContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }
    val settingsStore = remember(activityContext) { ScreenInkSettingsStore(activityContext.applicationContext) }
    val billingRepo = remember(activityContext) { LocalBillingRepository(activityContext.applicationContext) }
    val friendRoomRepo = remember { LocalFriendRoomRepository() }
    val captureRepo = remember(activityContext) { OverlayCaptureRepository.getInstance(activityContext.applicationContext) }
    val studySuiteRepo = remember(activityContext.applicationContext) {
        val db = PanDrawDatabase.getInstance(activityContext.applicationContext)
        LocalStudySuiteRepository(
            context = activityContext.applicationContext,
            notebookDao = db.notebookDao(),
            pdfDao = db.pdfDocumentDao(),
            studyDao = db.studySessionDao(),
            drawingDao = db.savedDrawingDao()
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
    val studyTimerViewModel: StudyTimerViewModel = viewModel(
        factory = remember(activityContext.applicationContext) {
            StudyTimerViewModel.factory(activityContext.applicationContext)
        }
    )
    val appUpdateViewModel: AppUpdateViewModel = viewModel(
        factory = remember(activityContext.applicationContext) {
            AppUpdateViewModel.factory(activityContext.applicationContext)
        }
    )

    val settings by settingsStore.settings.collectAsStateWithLifecycle()
    val onboardingCompleted by settingsStore.onboardingCompleted.collectAsStateWithLifecycle()
    val firstStartChosen by settingsStore.firstStartModeChosen.collectAsStateWithLifecycle()
    val billingState by billingRepo.state.collectAsStateWithLifecycle()

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val drawingHistory by viewModel.drawingHistory.collectAsStateWithLifecycle()
    val autoSaveDraft by viewModel.autoSaveDraftSummary.collectAsStateWithLifecycle()
    val pdfDocuments by pdfViewModel.pdfDocuments.collectAsStateWithLifecycle()
    val pdfEditorState by pdfViewModel.uiState.collectAsStateWithLifecycle()
    val notebooks by notebookViewModel.notebooks.collectAsStateWithLifecycle()
    val notebookFolders by notebookViewModel.folders.collectAsStateWithLifecycle()
    val notebookEditorState by notebookViewModel.uiState.collectAsStateWithLifecycle()
    val timerState by studyTimerViewModel.uiState.collectAsStateWithLifecycle()
    val overlayRunning by ScreenDrawOverlayService.isRunning.collectAsStateWithLifecycle()
    val captures by captureRepo.captures.collectAsStateWithLifecycle()
    val recordings by captureRepo.recordings.collectAsStateWithLifecycle()
    val initialAuthUser = remember(activityContext) { safeCurrentFirebaseUser(activityContext) }
    val currentUser by remember(activityContext) { safeAuthStateFlow(activityContext) }
        .collectAsStateWithLifecycle(initialValue = initialAuthUser)

    LaunchedEffect(settings) {
        viewModel.applyPersonalizationSettings(settings)
        notebookViewModel.applyPersonalizationSettings(settings)
    }

    val storageStats by produceState(
        initialValue = WorkspaceStorageStats(),
        uiState.currentDestination,
        drawingHistory.size,
        notebooks.size,
        pdfDocuments.size,
        captures.size
    ) {
        if (uiState.currentDestination == AppDestination.PERSONALIZE) {
            value = withContext(Dispatchers.IO) { studySuiteRepo.calculateStorageStats() }
        }
    }

    LaunchedEffect(Unit) {
        val credentialManager = runCatching { CredentialManager.create(activityContext) }.getOrNull()
        if (credentialManager != null) {
            attemptAutoSignIn(
                context = activityContext,
                credentialManager = credentialManager,
                onAuthSuccess = {},
                onUnauthenticated = {},
                scope = scope
            )
        }
    }

    val autoPromptPending by appUpdateViewModel.autoPromptPending.collectAsStateWithLifecycle()

    var showOverlayPermissionDialog by remember { mutableStateOf(false) }
    var showFirstStartDialog by remember { mutableStateOf(false) }
    var showAppUpdateDialog by remember { mutableStateOf(false) }
    var awaitingOverlaySettingsReturn by remember { mutableStateOf(false) }
    var hasOverlayPerm by remember { mutableStateOf(Settings.canDrawOverlays(activityContext)) }

    LaunchedEffect(onboardingCompleted) {
        if (onboardingCompleted) {
            appUpdateViewModel.autoCheckOnLaunch()
        }
    }

    LaunchedEffect(autoPromptPending) {
        if (autoPromptPending) {
            showAppUpdateDialog = true
            appUpdateViewModel.consumeAutoPrompt()
        }
    }

    val localizedContext = remember(activityContext, settings.language) {
        val locale = Locale.forLanguageTag(settings.language.code)
        val config = Configuration(activityContext.resources.configuration).apply {
            setLocale(locale)
        }
        val res = activityContext.createConfigurationContext(config).resources
        LocaleAwareActivityContext(activityContext, res)
    }

    LaunchedEffect(billingState.isPremium) {
        viewModel.setPremiumEntitlement(billingState.isPremium)
        notebookViewModel.setPremiumEntitlement(billingState.isPremium)
        pdfViewModel.setPremiumEntitlement(billingState.isPremium)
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

        val savedTabName = prefs.getString(KEY_LAST_TAB, HomeTab.STUDIO.name)
        val restoredTab = HomeTab.entries.firstOrNull { it.name == savedTabName } ?: HomeTab.STUDIO
        viewModel.selectHomeTab(restoredTab)

        val savedDestName = prefs.getString(KEY_LAST_DEST, AppDestination.HOME.name)
        when (savedDestName) {
            AppDestination.WHITEBOARD.name -> viewModel.restoreAutoSavedDraft()
            AppDestination.PDF_EDITOR.name -> {
                val pdfId = prefs.getLong(KEY_LAST_PDF_ID, -1L)
                if (pdfId > 0L) {
                    pdfViewModel.openPdf(pdfId) { ok ->
                        if (ok) viewModel.setDestination(AppDestination.PDF_EDITOR)
                    }
                }
            }
            AppDestination.NOTEBOOK_EDITOR.name -> {
                val nbId = prefs.getLong(KEY_LAST_NOTEBOOK_ID, -1L)
                if (nbId > 0L) {
                    notebookViewModel.openNotebook(nbId) { ok ->
                        if (ok) viewModel.setDestination(AppDestination.NOTEBOOK_EDITOR)
                    }
                }
            }
            else -> Unit
        }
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

    LaunchedEffect(settings, billingState.isPremium) {
        if (overlayRunning) {
            ScreenDrawOverlayService.start(activityContext)
        }
    }

    val overlayStartedMsg = localizedContext.getString(R.string.overlay_started_message)
    val overlayStoppedMsg = localizedContext.getString(R.string.overlay_stopped_message)
    val photoErrMsg = localizedContext.getString(R.string.photo_load_error)
    val pdfImportErrMsg = localizedContext.getString(R.string.pdf_import_error)

    fun persistNavigationState(dest: AppDestination, tab: HomeTab) {
        val safeDest = when (dest) {
            AppDestination.HOME, AppDestination.WHITEBOARD, AppDestination.PDF_EDITOR, AppDestination.NOTEBOOK_EDITOR -> dest
            else -> AppDestination.HOME
        }
        prefs.edit()
            .putString(KEY_LAST_DEST, safeDest.name)
            .putString(KEY_LAST_TAB, tab.name)
            .putLong(KEY_LAST_PDF_ID, pdfEditorState.documentId ?: -1L)
            .putLong(KEY_LAST_NOTEBOOK_ID, notebookEditorState.notebookId ?: -1L)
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
                    studyTimerViewModel.syncWithClock()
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

    val darkTheme = when (settings.themeMode) {
        AppThemeMode.DARK -> true
        AppThemeMode.LIGHT -> false
        AppThemeMode.SYSTEM -> isSystemInDarkTheme()
    }

    CompositionLocalProvider(LocalContext provides localizedContext) {
        PanDrawTheme(darkTheme = darkTheme, customTheme = settings.customTheme) {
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
                        onToggleHomeModule = { module -> settingsStore.toggleHomeWorkspaceModule(module) },
                        onSelectAllModules = { settingsStore.setEnabledHomeModules(defaultEnabledHomeModules) },
                        onSelectInputMode = { mode -> settingsStore.confirmFirstStartInputMode(mode) },
                        onToggleAutoCorrect = settingsStore::setAutoCorrectHandwriting,
                        onToggleStylusMenu = settingsStore::setPenShortcutRing,
                        onToggleSmartFadeBar = settingsStore::setSmartAutoFadeToolbar,
                        onSelectThemeMode = ::updateThemeMode
                    )

                    AppDestination.HOME -> HomeScreen(
                        activeTab = uiState.activeHomeTab,
                        themeMode = settings.themeMode,
                        isOverlayActive = uiState.isOverlayActive,
                        isPremium = billingState.isPremium,
                        selectedMascot = settings.selectedMascot,
                        activeWorkspaceProfile = settings.workspaceProfile,
                        enabledModules = settings.enabledHomeModules,
                        drawingHistory = drawingHistory,
                        notebooks = notebooks,
                        pdfDocuments = pdfDocuments,
                        folders = notebookFolders,
                        isGridView = settings.dashboardGridView,
                        autoSaveDraft = autoSaveDraft,
                        studyTodayMinutes = timerState.todayMinutes,
                        isTimerRunning = timerState.isRunning,
                        captureCount = captures.size,
                        signedInAccountLabel = currentUser?.displayName?.takeIf { it.isNotBlank() } ?: currentUser?.email,
                        snackbarHostState = snackbarHostState,
                        onSelectTab = { tab ->
                            viewModel.selectHomeTab(tab)
                            prefs.edit().putString(KEY_LAST_TAB, tab.name).apply()
                        },
                        onSelectThemeMode = ::updateThemeMode,
                        onToggleGridView = settingsStore::setDashboardGridView,
                        onToggleOverlay = ::toggleOverlay,
                        onStartButtonClicked = {
                            if (uiState.isOverlayActive) {
                                toggleOverlay(false)
                            } else if (!firstStartChosen) {
                                showFirstStartDialog = true
                            } else {
                                toggleOverlay(true)
                            }
                        },
                        onSelectWorkspaceProfile = { profile ->
                            settingsStore.applyWorkspaceProfile(profile)
                            scope.launch {
                                snackbarHostState.showSnackbar("Switched to ${profile.title}")
                            }
                        },
                        onToggleHomeModule = { module -> settingsStore.toggleHomeWorkspaceModule(module) },
                        onEnableAllHomeModules = { settingsStore.setEnabledHomeModules(defaultEnabledHomeModules) },
                        onOpenCaptureVault = { viewModel.setDestination(AppDestination.CAPTURE_VAULT) },
                        onOpenFriendRoom = { viewModel.setDestination(AppDestination.FRIEND_ROOM) },
                        onOpenPersonalize = { viewModel.setDestination(AppDestination.PERSONALIZE) },
                        onOpenAllFeatures = { viewModel.setDestination(AppDestination.ALL_FEATURES) },
                        onOpenFutureFeatures = { viewModel.setDestination(AppDestination.FUTURE_FEATURES) },
                        onOpenPremium = { viewModel.setDestination(AppDestination.PREMIUM) },
                        onOpenRateDialog = {},
                        onShareApp = {},
                        onOpenAppUpdates = { showAppUpdateDialog = true },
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
                                isPremium = billingState.isPremium,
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
                                },
                                onOpenPremium = { viewModel.setDestination(AppDestination.PREMIUM) }
                            )
                        },
                        timerContent = {
                            StudyTimerTab(
                                state = timerState,
                                onStartOrResume = studyTimerViewModel::startOrResume,
                                onPause = studyTimerViewModel::pause,
                                onReset = studyTimerViewModel::reset,
                                onSwitchPhase = studyTimerViewModel::switchPhase,
                                onStudyMinutesChange = studyTimerViewModel::setStudyDurationMinutes,
                                onBreakMinutesChange = studyTimerViewModel::setBreakDurationMinutes,
                                onSessionLabelChange = studyTimerViewModel::setSessionLabel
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
                        isPremium = billingState.isPremium,
                        settings = settings,
                        onSavePenPreset = { preset -> settingsStore.addPenPreset(preset, billingState.isPremium) },
                        onSavePalette = { name, colors -> settingsStore.addColorPalette(name, colors, billingState.isPremium) },
                        onDeletePalette = settingsStore::deleteColorPalette,
                        onAddCustomSticker = { glyph -> settingsStore.addCustomSticker(glyph, billingState.isPremium) },
                        onOpenPremium = { viewModel.setDestination(AppDestination.PREMIUM) },
                        onToggleStylusMenuAction = { action -> settingsStore.toggleStylusQuickMenuAction(action) },
                        onMoveStylusMenuAction = settingsStore::moveStylusQuickMenuAction,
                        onSaveStylusMenuColors = settingsStore::setStylusQuickMenuColors,
                        onResetStylusMenu = settingsStore::resetStylusQuickMenuDefaults
                    )

                    AppDestination.PDF_EDITOR -> PdfEditorScreen(
                        viewModel = pdfViewModel,
                        snackbarHostState = snackbarHostState,
                        onNavigateBack = {
                            prefs.edit().putString(KEY_LAST_DEST, AppDestination.HOME.name).apply()
                            viewModel.selectHomeTab(HomeTab.PDF_STUDIO)
                            viewModel.setDestination(AppDestination.HOME)
                        },
                        isPremium = billingState.isPremium,
                        settings = settings,
                        onToggleStylusMenuAction = { action -> settingsStore.toggleStylusQuickMenuAction(action) },
                        onMoveStylusMenuAction = settingsStore::moveStylusQuickMenuAction,
                        onSaveStylusMenuColors = settingsStore::setStylusQuickMenuColors,
                        onResetStylusMenu = settingsStore::resetStylusQuickMenuDefaults
                    )

                    AppDestination.NOTEBOOK_EDITOR -> NotebookEditorScreen(
                        viewModel = notebookViewModel,
                        snackbarHostState = snackbarHostState,
                        onNavigateBack = {
                            prefs.edit().putString(KEY_LAST_DEST, AppDestination.HOME.name).apply()
                            viewModel.selectHomeTab(HomeTab.NOTEBOOKS)
                            viewModel.setDestination(AppDestination.HOME)
                        },
                        isPremium = billingState.isPremium,
                        settings = settings,
                        onSavePenPreset = { preset -> settingsStore.addPenPreset(preset, billingState.isPremium) },
                        onSavePalette = { name, colors -> settingsStore.addColorPalette(name, colors, billingState.isPremium) },
                        onDeletePalette = settingsStore::deleteColorPalette,
                        onAddCustomSticker = { glyph -> settingsStore.addCustomSticker(glyph, billingState.isPremium) },
                        onOpenPremium = { viewModel.setDestination(AppDestination.PREMIUM) },
                        onToggleStylusMenuAction = { action -> settingsStore.toggleStylusQuickMenuAction(action) },
                        onMoveStylusMenuAction = settingsStore::moveStylusQuickMenuAction,
                        onSaveStylusMenuColors = settingsStore::setStylusQuickMenuColors,
                        onResetStylusMenu = settingsStore::resetStylusQuickMenuDefaults
                    )

                    AppDestination.FRIEND_ROOM -> FriendRoomScreen(
                        friendRoomRepo = friendRoomRepo,
                        isPremium = billingState.isPremium,
                        snackbarHostState = snackbarHostState,
                        onOpenPremium = { viewModel.setDestination(AppDestination.PREMIUM) },
                        onBack = { viewModel.setDestination(AppDestination.HOME) }
                    )

                    AppDestination.PERSONALIZE -> PersonalizeScreen(
                        settings = settings,
                        isPremium = billingState.isPremium,
                        settingsStore = settingsStore,
                        storageStats = storageStats,
                        onSelectTheme = ::updateThemeMode,
                        onOpenPremium = { viewModel.setDestination(AppDestination.PREMIUM) },
                        onOpenFutureFeatures = { viewModel.setDestination(AppDestination.FUTURE_FEATURES) },
                        onReplayOnboarding = {
                            settingsStore.reopenOnboarding()
                            viewModel.setDestination(AppDestination.ONBOARDING)
                        },
                        onBack = { viewModel.setDestination(AppDestination.HOME) }
                    )

                    AppDestination.ALL_FEATURES -> AllFeaturesScreen(
                        isPremium = billingState.isPremium,
                        onOpenPremium = { viewModel.setDestination(AppDestination.PREMIUM) },
                        onBack = { viewModel.setDestination(AppDestination.HOME) }
                    )

                    AppDestination.FUTURE_FEATURES -> FutureFeaturesAndBackupScreen(
                        settings = settings,
                        isPremium = billingState.isPremium,
                        settingsStore = settingsStore,
                        signedInUser = currentUser,
                        snackbarHostState = snackbarHostState,
                        onOpenDrawing = { drawingId ->
                            prefs.edit().putString(KEY_LAST_DEST, AppDestination.WHITEBOARD.name).apply()
                            viewModel.openSavedDrawing(drawingId)
                        },
                        onOpenNotebook = { nbId ->
                            notebookViewModel.openNotebook(nbId) { ok ->
                                if (ok) {
                                    prefs.edit()
                                        .putLong(KEY_LAST_NOTEBOOK_ID, nbId)
                                        .putString(KEY_LAST_DEST, AppDestination.NOTEBOOK_EDITOR.name)
                                        .apply()
                                    viewModel.setDestination(AppDestination.NOTEBOOK_EDITOR)
                                }
                            }
                        },
                        onOpenPdf = { pdfId ->
                            pdfViewModel.openPdf(pdfId) { ok ->
                                if (ok) {
                                    prefs.edit()
                                        .putLong(KEY_LAST_PDF_ID, pdfId)
                                        .putString(KEY_LAST_DEST, AppDestination.PDF_EDITOR.name)
                                        .apply()
                                    viewModel.setDestination(AppDestination.PDF_EDITOR)
                                }
                            }
                        },
                        onRestoreVersionSnapshot = { version ->
                            viewModel.restoreVersionSnapshot(version)
                        },
                        onOpenPremium = { viewModel.setDestination(AppDestination.PREMIUM) },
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
                                    if (ok) "Saved to Pictures/ScreenInk" else "Could not save image"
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
                                            scope.launch { snackbarHostState.showSnackbar("Saved PDF to Downloads/ScreenInk") }
                                        }
                                    }
                                } else {
                                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "application/pdf"
                                        putExtra(Intent.EXTRA_STREAM, uri)
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    }
                                    activityContext.startActivity(Intent.createChooser(shareIntent, "Share Captures PDF"))
                                    snackbarHostState.showSnackbar("PDF saved to Downloads/ScreenInk")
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

                    AppDestination.PREMIUM -> PremiumScreen(
                        billingState = billingState,
                        billingRepo = billingRepo,
                        onBack = { viewModel.setDestination(AppDestination.HOME) }
                    )
                }
            }

            if (showFirstStartDialog) {
                FirstStartInputDialog(
                    onSelectMode = { mode ->
                        showFirstStartDialog = false
                        settingsStore.confirmFirstStartInputMode(mode)
                        toggleOverlay(true)
                    },
                    onDismiss = { showFirstStartDialog = false }
                )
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

            if (showAppUpdateDialog) {
                AppUpdateDialog(
                    viewModel = appUpdateViewModel,
                    onNotify = { msg ->
                        scope.launch { snackbarHostState.showSnackbar(msg) }
                    },
                    onDismiss = { showAppUpdateDialog = false }
                )
            }
        }
    }
}
