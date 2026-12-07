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
import com.example.overlay.ScreenDrawOverlayService
import com.example.ui.HomeScreen
import com.example.ui.PanDrawScreen
import com.example.ui.components.OverlayPermissionDialog
import com.example.ui.theme.PanDrawTheme
import com.example.util.ImageUtils
import com.example.viewmodel.PanDrawViewModel
import kotlinx.coroutines.launch

private const val PREFS_NAME = "pandraw_prefs"
private const val KEY_THEME_MODE = "theme_mode"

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

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val drawingHistory by viewModel.drawingHistory.collectAsStateWithLifecycle()
    val overlayRunning by ScreenDrawOverlayService.isRunning.collectAsStateWithLifecycle()

    var showOverlayPermissionDialog by remember { mutableStateOf(false) }
    var awaitingOverlaySettingsReturn by remember { mutableStateOf(false) }

    val overlayStartedMsg = stringResource(R.string.overlay_started_message)
    val overlayStoppedMsg = stringResource(R.string.overlay_stopped_message)
    val photoErrMsg = stringResource(R.string.photo_load_error)

    LaunchedEffect(Unit) {
        val savedName = prefs.getString(KEY_THEME_MODE, AppThemeMode.DARK.name)
        val restored = AppThemeMode.entries.firstOrNull { it.name == savedName } ?: AppThemeMode.DARK
        viewModel.setThemeMode(restored)
    }

    LaunchedEffect(overlayRunning) {
        viewModel.setOverlayActive(overlayRunning)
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
            if (event == Lifecycle.Event.ON_RESUME && awaitingOverlaySettingsReturn) {
                awaitingOverlaySettingsReturn = false
                if (Settings.canDrawOverlays(context)) {
                    toggleOverlay(true)
                }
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
                    themeMode = uiState.themeMode,
                    isOverlayActive = uiState.isOverlayActive,
                    drawingHistory = drawingHistory,
                    snackbarHostState = snackbarHostState,
                    onSelectThemeMode = ::updateThemeMode,
                    onToggleOverlay = ::toggleOverlay,
                    onOpenWhiteboard = { viewModel.openNewWhiteboard() },
                    onAnnotateScreenshot = {
                        homePhotoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    onOpenSavedDrawing = { id -> viewModel.openSavedDrawing(id) },
                    onDeleteSavedDrawing = { id -> viewModel.deleteSavedDrawing(id) }
                )

                AppDestination.WHITEBOARD -> PanDrawScreen(
                    viewModel = viewModel,
                    snackbarHostState = snackbarHostState,
                    onSelectThemeMode = ::updateThemeMode,
                    onToggleOverlay = ::toggleOverlay,
                    onNavigateHome = viewModel::navigateToHome
                )
            }
        }

        if (showOverlayPermissionDialog) {
            OverlayPermissionDialog(
                onGrantSettings = {
                    showOverlayPermissionDialog = false
                    awaitingOverlaySettingsReturn = true
                    val intent = Intent(
                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:${context.packageName}")
                    )
                    context.startActivity(intent)
                },
                onDismiss = { showOverlayPermissionDialog = false }
            )
        }
    }
}
