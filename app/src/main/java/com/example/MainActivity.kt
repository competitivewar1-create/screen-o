package com.example

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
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
import com.example.model.AppDestination
import com.example.model.AppThemeMode
import com.example.model.HomeTab
import com.example.overlay.ScreenDrawOverlayService
import com.example.ui.HomeScreen
import com.example.ui.NotebookEditorScreen
import com.example.ui.NotebooksLibraryTab
import com.example.ui.PanDrawScreen
import com.example.ui.PdfEditorScreen
import com.example.ui.PdfLibraryTab
import com.example.ui.StudyTimerTab
import com.example.ui.components.OverlayPermissionDialog
import com.example.ui.theme.PanDrawTheme
import com.example.util.ImageUtils
import com.example.viewmodel.NotebookViewModel
import com.example.viewmodel.PanDrawViewModel
import com.example.viewmodel.PdfStudioViewModel
import com.example.viewmodel.StudyTimerViewModel
import kotlinx.coroutines.launch

private const val PREFS_NAME = "pandraw_prefs"
private const val KEY_THEME_MODE = "theme_mode"
private const val KEY_LAST_DEST = "last_dest"
private const val KEY_LAST_TAB = "last_tab"
private const val KEY_LAST_PDF_ID = "last_pdf_id"
private const val KEY_LAST_NOTEBOOK_ID = "last_notebook_id"

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            PanDrawApp()
        }
    }
}

@Composable
private fun PanDrawApp() {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val prefs = remember(context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    val viewModel: PanDrawViewModel = viewModel(
        factory = remember(context.applicationContext) {
            PanDrawViewModel.factory(context.applicationContext)
        }
    )
    val pdfViewModel: PdfStudioViewModel = viewModel(
        factory = remember(context.applicationContext) {
            PdfStudioViewModel.factory(context.applicationContext)
        }
    )
    val notebookViewModel: NotebookViewModel = viewModel(
        factory = remember(context.applicationContext) {
            NotebookViewModel.factory(context.applicationContext)
        }
    )
    val studyTimerViewModel: StudyTimerViewModel = viewModel(
        factory = remember(context.applicationContext) {
            StudyTimerViewModel.factory(context.applicationContext)
        }
    )

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val drawingHistory by viewModel.drawingHistory.collectAsStateWithLifecycle()
    val autoSaveDraft by viewModel.autoSaveDraftSummary.collectAsStateWithLifecycle()
    val pdfDocuments by pdfViewModel.pdfDocuments.collectAsStateWithLifecycle()
    val pdfEditorState by pdfViewModel.uiState.collectAsStateWithLifecycle()
    val notebooks by notebookViewModel.notebooks.collectAsStateWithLifecycle()
    val notebookEditorState by notebookViewModel.uiState.collectAsStateWithLifecycle()
    val timerState by studyTimerViewModel.uiState.collectAsStateWithLifecycle()
    val overlayRunning by ScreenDrawOverlayService.isRunning.collectAsStateWithLifecycle()

    var showOverlayPermissionDialog by remember { mutableStateOf(false) }
    var awaitingOverlaySettingsReturn by remember { mutableStateOf(false) }

    val overlayStartedMsg = stringResource(R.string.overlay_started_message)
    val overlayStoppedMsg = stringResource(R.string.overlay_stopped_message)
    val photoErrMsg = stringResource(R.string.photo_load_error)
    val pdfImportErrMsg = stringResource(R.string.pdf_import_error)

    LaunchedEffect(Unit) {
        val savedName = prefs.getString(KEY_THEME_MODE, AppThemeMode.DARK.name)
        val restoredTheme = AppThemeMode.entries.firstOrNull { it.name == savedName } ?: AppThemeMode.DARK
        viewModel.setThemeMode(restoredTheme)

        val savedTabName = prefs.getString(KEY_LAST_TAB, HomeTab.STUDIO.name)
        val restoredTab = HomeTab.entries.firstOrNull { it.name == savedTabName } ?: HomeTab.STUDIO
        viewModel.selectHomeTab(restoredTab)

        val savedDestName = prefs.getString(KEY_LAST_DEST, AppDestination.HOME.name)
        when (savedDestName) {
            AppDestination.WHITEBOARD.name -> {
                viewModel.restoreAutoSavedDraft()
            }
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

    LaunchedEffect(overlayRunning) {
        viewModel.setOverlayActive(overlayRunning)
    }

    fun persistNavigationState(dest: AppDestination, tab: HomeTab) {
        prefs.edit()
            .putString(KEY_LAST_DEST, dest.name)
            .putString(KEY_LAST_TAB, tab.name)
            .putLong(KEY_LAST_PDF_ID, pdfEditorState.documentId ?: -1L)
            .putLong(KEY_LAST_NOTEBOOK_ID, notebookEditorState.notebookId ?: -1L)
            .apply()
    }

    fun updateThemeMode(mode: AppThemeMode) {
        viewModel.setThemeMode(mode)
        prefs.edit().putString(KEY_THEME_MODE, mode.name).apply()
    }

    fun startOverlayService() {
        if (!Settings.canDrawOverlays(context)) {
            showOverlayPermissionDialog = true
            return
        }
        ScreenDrawOverlayService.start(context)
        scope.launch { snackbarHostState.showSnackbar(overlayStartedMsg) }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ ->
        startOverlayService()
    }

    fun toggleOverlay(enable: Boolean) {
        if (!enable) {
            ScreenDrawOverlayService.stop(context)
            scope.launch { snackbarHostState.showSnackbar(overlayStoppedMsg) }
            return
        }
        if (!Settings.canDrawOverlays(context)) {
            showOverlayPermissionDialog = true
            return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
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
                    studyTimerViewModel.syncWithClock()
                    if (awaitingOverlaySettingsReturn) {
                        awaitingOverlaySettingsReturn = false
                        if (Settings.canDrawOverlays(context)) {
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
                val bitmap = ImageUtils.loadBitmapFromUri(context, uri)
                if (bitmap != null) {
                    viewModel.openNewWhiteboard(importedPhoto = bitmap)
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
                context.contentResolver.takePersistableUriPermission(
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

    val darkTheme = when (uiState.themeMode) {
        AppThemeMode.DARK -> true
        AppThemeMode.LIGHT -> false
        AppThemeMode.SYSTEM -> isSystemInDarkTheme()
    }

    PanDrawTheme(darkTheme = darkTheme) {
        AnimatedContent(
            targetState = uiState.currentDestination,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "app_destination_transition"
        ) { destination ->
            when (destination) {
                AppDestination.HOME -> HomeScreen(
                    activeTab = uiState.activeHomeTab,
                    themeMode = uiState.themeMode,
                    isOverlayActive = uiState.isOverlayActive,
                    drawingHistory = drawingHistory,
                    autoSaveDraft = autoSaveDraft,
                    studyTodayMinutes = timerState.todayMinutes,
                    isTimerRunning = timerState.isRunning,
                    snackbarHostState = snackbarHostState,
                    onSelectTab = { tab ->
                        viewModel.selectHomeTab(tab)
                        prefs.edit().putString(KEY_LAST_TAB, tab.name).apply()
                    },
                    onSelectThemeMode = ::updateThemeMode,
                    onToggleOverlay = ::toggleOverlay,
                    onOpenWhiteboard = {
                        prefs.edit().putString(KEY_LAST_DEST, AppDestination.WHITEBOARD.name).apply()
                        viewModel.openNewWhiteboard()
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
                    onDeleteSavedDrawing = { id -> viewModel.deleteSavedDrawing(id) },
                    pdfContent = {
                        PdfLibraryTab(
                            documents = pdfDocuments,
                            isImporting = pdfEditorState.isImporting,
                            onImportPdf = {
                                pdfPickerLauncher.launch(arrayOf("application/pdf"))
                            },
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
                            onDeletePdf = { docId -> pdfViewModel.deletePdf(docId) }
                        )
                    },
                    notebooksContent = {
                        NotebooksLibraryTab(
                            notebooks = notebooks,
                            onCreateNotebook = { title, subject, coverColorArgb, defaultStyle ->
                                notebookViewModel.createNotebook(title, subject, coverColorArgb, defaultStyle) { id ->
                                    prefs.edit()
                                        .putLong(KEY_LAST_NOTEBOOK_ID, id)
                                        .putString(KEY_LAST_DEST, AppDestination.NOTEBOOK_EDITOR.name)
                                        .apply()
                                    viewModel.setDestination(AppDestination.NOTEBOOK_EDITOR)
                                }
                            },
                            onRenameNotebook = notebookViewModel::renameNotebook,
                            onDeleteNotebook = notebookViewModel::deleteNotebook,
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
                            }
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
                    }
                )

                AppDestination.PDF_EDITOR -> PdfEditorScreen(
                    viewModel = pdfViewModel,
                    snackbarHostState = snackbarHostState,
                    onNavigateBack = {
                        prefs.edit().putString(KEY_LAST_DEST, AppDestination.HOME.name).apply()
                        viewModel.selectHomeTab(HomeTab.PDF_STUDIO)
                        viewModel.setDestination(AppDestination.HOME)
                    }
                )

                AppDestination.NOTEBOOK_EDITOR -> NotebookEditorScreen(
                    viewModel = notebookViewModel,
                    snackbarHostState = snackbarHostState,
                    onNavigateBack = {
                        prefs.edit().putString(KEY_LAST_DEST, AppDestination.HOME.name).apply()
                        viewModel.selectHomeTab(HomeTab.NOTEBOOKS)
                        viewModel.setDestination(AppDestination.HOME)
                    }
                )
            }
        }

        if (showOverlayPermissionDialog) {
            OverlayPermissionDialog(
                onGrantSettings = {
                    showOverlayPermissionDialog = false
                    awaitingOverlaySettingsReturn = true
                    val primaryIntent = Intent(
                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:${context.packageName}")
                    )
                    runCatching { context.startActivity(primaryIntent) }
                        .onFailure {
                            runCatching {
                                context.startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION))
                            }
                        }
                },
                onOpenAppInfo = {
                    showOverlayPermissionDialog = false
                    awaitingOverlaySettingsReturn = true
                    val infoIntent = Intent(
                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.parse("package:${context.packageName}")
                    )
                    runCatching { context.startActivity(infoIntent) }
                },
                onDismiss = { showOverlayPermissionDialog = false }
            )
        }
    }
}
