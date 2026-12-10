package com.example.ui

import android.graphics.BitmapFactory
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Collections
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.R
import com.example.model.AppThemeMode
import com.example.model.HomeTab
import com.example.model.HomeWorkspaceModule
import com.example.model.MascotId
import com.example.model.SavedDrawingSummary
import com.example.model.WhiteboardDraftSummary
import com.example.model.defaultEnabledHomeModules
import com.example.ui.components.MascotAvatar
import com.example.ui.components.ThemeModeSegmentedRow
import com.example.ui.theme.GoldPremium
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.text.DateFormat
import java.util.Date

private data class NavTabMeta(
    val tab: HomeTab,
    val labelRes: Int,
    val icon: ImageVector,
    val requiredModule: HomeWorkspaceModule? = null,
)

private val homeNavTabs = listOf(
    NavTabMeta(HomeTab.STUDIO, R.string.tab_studio, Icons.Default.Draw, null),
    NavTabMeta(HomeTab.PDF_STUDIO, R.string.tab_pdf_studio, Icons.Default.PictureAsPdf, HomeWorkspaceModule.PDF_STUDIO),
    NavTabMeta(HomeTab.NOTEBOOKS, R.string.tab_notebooks, Icons.AutoMirrored.Filled.MenuBook, HomeWorkspaceModule.NOTEBOOKS),
    NavTabMeta(HomeTab.STUDY_TIMER, R.string.tab_study_timer, Icons.Default.Timer, HomeWorkspaceModule.STUDY_TIMER),
)

@Composable
fun HomeScreen(
    activeTab: HomeTab,
    themeMode: AppThemeMode,
    isOverlayActive: Boolean,
    isPremium: Boolean = false,
    selectedMascot: MascotId = MascotId.TEAL_FOX,
    activeWorkspaceProfile: com.example.model.WorkspaceProfile = com.example.model.WorkspaceProfile.FULL_STUDIO,
    enabledModules: List<HomeWorkspaceModule> = defaultEnabledHomeModules,
    drawingHistory: List<SavedDrawingSummary>,
    autoSaveDraft: WhiteboardDraftSummary?,
    studyTodayMinutes: Int,
    isTimerRunning: Boolean,
    captureCount: Int = 0,
    signedInAccountLabel: String? = null,
    snackbarHostState: SnackbarHostState,
    onSelectTab: (HomeTab) -> Unit,
    onSelectThemeMode: (AppThemeMode) -> Unit,
    onToggleOverlay: (Boolean) -> Unit,
    onStartButtonClicked: () -> Unit = { onToggleOverlay(!isOverlayActive) },
    onSelectWorkspaceProfile: (com.example.model.WorkspaceProfile) -> Unit = {},
    onToggleHomeModule: (HomeWorkspaceModule) -> Unit = {},
    onEnableAllHomeModules: () -> Unit = {},
    onOpenCaptureVault: () -> Unit = {},
    onOpenFriendRoom: () -> Unit = {},
    onOpenPersonalize: () -> Unit = {},
    onOpenAllFeatures: () -> Unit = {},
    onOpenFutureFeatures: () -> Unit = {},
    onOpenPremium: () -> Unit = {},
    onOpenRateDialog: () -> Unit = {},
    onShareApp: () -> Unit = {},
    onOpenAppUpdates: () -> Unit = {},
    onOpenWhiteboard: () -> Unit,
    onAnnotateScreenshot: () -> Unit,
    onResumeDraft: () -> Unit,
    onDiscardDraft: () -> Unit,
    onOpenSavedDrawing: (Long) -> Unit,
    onDeleteSavedDrawing: (Long) -> Unit,
    pdfContent: @Composable () -> Unit,
    notebooksContent: @Composable () -> Unit,
    timerContent: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    var showCustomizeDialog by remember { mutableStateOf(false) }

    val visibleTabs = remember(enabledModules, activeTab) {
        homeNavTabs.filter { meta ->
            meta.requiredModule == null || meta.requiredModule in enabledModules || meta.tab == activeTab
        }
    }

    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryColor = MaterialTheme.colorScheme.secondary
    val bgColor = MaterialTheme.colorScheme.background

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .drawBehind {
                drawRect(color = bgColor)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(primaryColor.copy(alpha = 0.11f), Color.Transparent),
                        center = Offset(size.width * 0.9f, size.height * 0.08f),
                        radius = size.width * 0.72f
                    ),
                    center = Offset(size.width * 0.9f, size.height * 0.08f),
                    radius = size.width * 0.72f
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(secondaryColor.copy(alpha = 0.08f), Color.Transparent),
                        center = Offset(size.width * 0.1f, size.height * 0.78f),
                        radius = size.width * 0.62f
                    ),
                    center = Offset(size.width * 0.1f, size.height * 0.78f),
                    radius = size.width * 0.62f
                )
            }
    ) {
        val useNavRail = maxWidth >= 720.dp
        val showNavChrome = visibleTabs.size >= 2

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!useNavRail && showNavChrome) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                        tonalElevation = 6.dp
                    ) {
                        visibleTabs.forEach { meta ->
                            val label = stringResource(meta.labelRes)
                            NavigationBarItem(
                                selected = activeTab == meta.tab,
                                onClick = { onSelectTab(meta.tab) },
                                icon = { Icon(imageVector = meta.icon, contentDescription = label) },
                                label = {
                                    Text(text = label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                },
                                modifier = Modifier.testTag("nav_tab_${meta.tab.name.lowercase()}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useNavRail && showNavChrome) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                        header = {
                            MascotAvatar(
                                mascot = selectedMascot,
                                size = 44.dp,
                                modifier = Modifier
                                    .padding(vertical = 8.dp)
                                    .clip(CircleShape)
                                    .clickable { onOpenPersonalize() }
                            )
                        }
                    ) {
                        Spacer(Modifier.height(8.dp))
                        visibleTabs.forEach { meta ->
                            val label = stringResource(meta.labelRes)
                            NavigationRailItem(
                                selected = activeTab == meta.tab,
                                onClick = { onSelectTab(meta.tab) },
                                icon = { Icon(imageVector = meta.icon, contentDescription = label) },
                                label = {
                                    Text(text = label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                },
                                modifier = Modifier
                                    .padding(vertical = 4.dp)
                                    .testTag("nav_tab_${meta.tab.name.lowercase()}")
                            )
                        }
                    }
                    VerticalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
                }

                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    Crossfade(
                        targetState = activeTab,
                        label = "home_tab_crossfade"
                    ) { tab ->
                        when (tab) {
                            HomeTab.STUDIO -> StudioDashboardContent(
                                themeMode = themeMode,
                                isOverlayActive = isOverlayActive,
                                isPremium = isPremium,
                                selectedMascot = selectedMascot,
                                activeWorkspaceProfile = activeWorkspaceProfile,
                                enabledModules = enabledModules,
                                drawingHistory = drawingHistory,
                                autoSaveDraft = autoSaveDraft,
                                studyTodayMinutes = studyTodayMinutes,
                                isTimerRunning = isTimerRunning,
                                captureCount = captureCount,
                                signedInAccountLabel = signedInAccountLabel,
                                onSelectThemeMode = onSelectThemeMode,
                                onStartButtonClicked = onStartButtonClicked,
                                onSelectWorkspaceProfile = onSelectWorkspaceProfile,
                                onOpenCustomizeHome = { showCustomizeDialog = true },
                                onOpenCaptureVault = onOpenCaptureVault,
                                onOpenFriendRoom = onOpenFriendRoom,
                                onOpenNotebooks = { onSelectTab(HomeTab.NOTEBOOKS) },
                                onOpenPdfStudio = { onSelectTab(HomeTab.PDF_STUDIO) },
                                onOpenPersonalize = onOpenPersonalize,
                                onOpenAllFeatures = onOpenAllFeatures,
                                onOpenFutureFeatures = onOpenFutureFeatures,
                                onOpenPremium = onOpenPremium,
                                onOpenRateDialog = onOpenRateDialog,
                                onShareApp = onShareApp,
                                onOpenAppUpdates = onOpenAppUpdates,
                                onOpenWhiteboard = onOpenWhiteboard,
                                onAnnotateScreenshot = onAnnotateScreenshot,
                                onResumeDraft = onResumeDraft,
                                onDiscardDraft = onDiscardDraft,
                                onOpenSavedDrawing = onOpenSavedDrawing,
                                onDeleteSavedDrawing = onDeleteSavedDrawing,
                                onOpenStudyTimer = { onSelectTab(HomeTab.STUDY_TIMER) }
                            )
                            HomeTab.PDF_STUDIO -> pdfContent()
                            HomeTab.NOTEBOOKS -> notebooksContent()
                            HomeTab.STUDY_TIMER -> timerContent()
                        }
                    }
                }
            }
        }
    }

    if (showCustomizeDialog) {
        CustomizeHomeModulesDialog(
            enabledModules = enabledModules,
            onToggleModule = onToggleHomeModule,
            onEnableAll = onEnableAllHomeModules,
            onDismiss = { showCustomizeDialog = false }
        )
    }
}

@Composable
private fun StudioDashboardContent(
    themeMode: AppThemeMode,
    isOverlayActive: Boolean,
    isPremium: Boolean,
    selectedMascot: MascotId,
    activeWorkspaceProfile: com.example.model.WorkspaceProfile,
    enabledModules: List<HomeWorkspaceModule>,
    drawingHistory: List<SavedDrawingSummary>,
    autoSaveDraft: WhiteboardDraftSummary?,
    studyTodayMinutes: Int,
    isTimerRunning: Boolean,
    captureCount: Int,
    signedInAccountLabel: String?,
    onSelectThemeMode: (AppThemeMode) -> Unit,
    onStartButtonClicked: () -> Unit,
    onSelectWorkspaceProfile: (com.example.model.WorkspaceProfile) -> Unit,
    onOpenCustomizeHome: () -> Unit,
    onOpenCaptureVault: () -> Unit,
    onOpenFriendRoom: () -> Unit,
    onOpenNotebooks: () -> Unit,
    onOpenPdfStudio: () -> Unit,
    onOpenPersonalize: () -> Unit,
    onOpenAllFeatures: () -> Unit,
    onOpenFutureFeatures: () -> Unit,
    onOpenPremium: () -> Unit,
    onOpenRateDialog: () -> Unit,
    onShareApp: () -> Unit,
    onOpenAppUpdates: () -> Unit,
    onOpenWhiteboard: () -> Unit,
    onAnnotateScreenshot: () -> Unit,
    onResumeDraft: () -> Unit,
    onDiscardDraft: () -> Unit,
    onOpenSavedDrawing: (Long) -> Unit,
    onDeleteSavedDrawing: (Long) -> Unit,
    onOpenStudyTimer: () -> Unit,
) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isTwoPane = maxWidth >= 680.dp

        if (isTwoPane) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 24.dp, vertical = 18.dp),
                horizontalArrangement = Arrangement.spacedBy(24.dp)
            ) {
                Column(
                    modifier = Modifier
                        .weight(0.54f)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    HomeHeader(
                        isOverlayActive = isOverlayActive,
                        isPremium = isPremium,
                        selectedMascot = selectedMascot,
                        onMascotClick = onOpenPersonalize,
                        onCustomizeClick = onOpenCustomizeHome,
                        onProBadgeClick = onOpenPremium
                    )
                    if (HomeWorkspaceModule.OVERLAY in enabledModules) {
                        ScreenInkHeroStartCard(
                            isOverlayActive = isOverlayActive,
                            showWhiteboardQuickJump = HomeWorkspaceModule.WHITEBOARD in enabledModules,
                            onStartClicked = onStartButtonClicked,
                            onOpenWhiteboard = onOpenWhiteboard
                        )
                    }
                    if (autoSaveDraft != null) {
                        ResumeDraftCard(autoSaveDraft, onResumeDraft, onDiscardDraft)
                    }
                    BentoWorkspaceSection(
                        activeWorkspaceProfile = activeWorkspaceProfile,
                        enabledModules = enabledModules,
                        isPremium = isPremium,
                        studyTodayMinutes = studyTodayMinutes,
                        isTimerRunning = isTimerRunning,
                        captureCount = captureCount,
                        signedInAccountLabel = signedInAccountLabel,
                        onSelectWorkspaceProfile = onSelectWorkspaceProfile,
                        onOpenCustomizeHome = onOpenCustomizeHome,
                        onOpenCaptureVault = onOpenCaptureVault,
                        onOpenWhiteboard = onOpenWhiteboard,
                        onAnnotateScreenshot = onAnnotateScreenshot,
                        onOpenNotebooks = onOpenNotebooks,
                        onOpenPdfStudio = onOpenPdfStudio,
                        onOpenStudyTimer = onOpenStudyTimer,
                        onOpenFriendRoom = onOpenFriendRoom,
                        onOpenPersonalize = onOpenPersonalize,
                        onOpenAllFeatures = onOpenAllFeatures,
                        onOpenFutureFeatures = onOpenFutureFeatures,
                        onOpenPremium = onOpenPremium
                    )
                    ThemeModeSegmentedRow(themeMode = themeMode, onSelectThemeMode = onSelectThemeMode)
                    StudioFooterActions(
                        onOpenRateDialog = onOpenRateDialog,
                        onShareApp = onShareApp,
                        onOpenAppUpdates = onOpenAppUpdates
                    )
                }

                Column(
                    modifier = Modifier
                        .weight(0.46f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    HistorySectionHeader(count = drawingHistory.size)
                    HistoryListContent(
                        drawingHistory = drawingHistory,
                        onOpenSavedDrawing = onOpenSavedDrawing,
                        onDeleteSavedDrawing = onDeleteSavedDrawing,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 620.dp)
                    .align(Alignment.TopCenter),
                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                item {
                    HomeHeader(
                        isOverlayActive = isOverlayActive,
                        isPremium = isPremium,
                        selectedMascot = selectedMascot,
                        onMascotClick = onOpenPersonalize,
                        onCustomizeClick = onOpenCustomizeHome,
                        onProBadgeClick = onOpenPremium
                    )
                }
                if (HomeWorkspaceModule.OVERLAY in enabledModules) {
                    item {
                        ScreenInkHeroStartCard(
                            isOverlayActive = isOverlayActive,
                            showWhiteboardQuickJump = HomeWorkspaceModule.WHITEBOARD in enabledModules,
                            onStartClicked = onStartButtonClicked,
                            onOpenWhiteboard = onOpenWhiteboard
                        )
                    }
                }
                if (autoSaveDraft != null) {
                    item { ResumeDraftCard(autoSaveDraft, onResumeDraft, onDiscardDraft) }
                }
                item {
                    BentoWorkspaceSection(
                        activeWorkspaceProfile = activeWorkspaceProfile,
                        enabledModules = enabledModules,
                        isPremium = isPremium,
                        studyTodayMinutes = studyTodayMinutes,
                        isTimerRunning = isTimerRunning,
                        captureCount = captureCount,
                        signedInAccountLabel = signedInAccountLabel,
                        onSelectWorkspaceProfile = onSelectWorkspaceProfile,
                        onOpenCustomizeHome = onOpenCustomizeHome,
                        onOpenCaptureVault = onOpenCaptureVault,
                        onOpenWhiteboard = onOpenWhiteboard,
                        onAnnotateScreenshot = onAnnotateScreenshot,
                        onOpenNotebooks = onOpenNotebooks,
                        onOpenPdfStudio = onOpenPdfStudio,
                        onOpenStudyTimer = onOpenStudyTimer,
                        onOpenFriendRoom = onOpenFriendRoom,
                        onOpenPersonalize = onOpenPersonalize,
                        onOpenAllFeatures = onOpenAllFeatures,
                        onOpenFutureFeatures = onOpenFutureFeatures,
                        onOpenPremium = onOpenPremium
                    )
                }
                item {
                    ThemeModeSegmentedRow(themeMode = themeMode, onSelectThemeMode = onSelectThemeMode)
                }
                item {
                    HistorySectionHeader(count = drawingHistory.size)
                }
                if (drawingHistory.isEmpty()) {
                    item { EmptyHistoryCard() }
                } else {
                    items(items = drawingHistory, key = { it.id }) { summary ->
                        SavedDrawingCard(
                            summary = summary,
                            onOpen = { onOpenSavedDrawing(summary.id) },
                            onDelete = { onDeleteSavedDrawing(summary.id) }
                        )
                    }
                }
                item {
                    StudioFooterActions(
                        onOpenRateDialog = onOpenRateDialog,
                        onShareApp = onShareApp,
                        onOpenAppUpdates = onOpenAppUpdates
                    )
                }
            }
        }
    }
}

@Composable
private fun HomeHeader(
    isOverlayActive: Boolean,
    isPremium: Boolean,
    selectedMascot: MascotId,
    onMascotClick: () -> Unit,
    onCustomizeClick: () -> Unit,
    onProBadgeClick: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.weight(1f)
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                tonalElevation = 2.dp
            ) {
                MascotAvatar(
                    mascot = selectedMascot,
                    size = 46.dp,
                    modifier = Modifier
                        .padding(2.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onMascotClick)
                        .testTag("home_mascot_avatar")
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        fontWeight = FontWeight.Bold
                    )
                    if (isPremium) {
                        Surface(
                            shape = CircleShape,
                            color = GoldPremium.copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, GoldPremium.copy(alpha = 0.55f)),
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable(onClick = onProBadgeClick)
                        ) {
                            Text(
                                text = "PRO",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = GoldPremium,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
                Text(
                    text = stringResource(R.string.home_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AnimatedVisibility(visible = isOverlayActive, enter = fadeIn(), exit = fadeOut()) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary)
                        )
                        Text(
                            text = "LIVE",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
                tonalElevation = 1.dp,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(CircleShape)
                    .clickable(onClick = onCustomizeClick)
                    .testTag("home_customize_button")
            ) {
                Box(
                    modifier = Modifier.size(42.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Tune,
                        contentDescription = "Customize Home Modules",
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ScreenInkHeroStartCard(
    isOverlayActive: Boolean,
    showWhiteboardQuickJump: Boolean,
    onStartClicked: () -> Unit,
    onOpenWhiteboard: () -> Unit,
) {
    val deepHeroBrush = Brush.linearGradient(
        colors = listOf(
            Color(0xFF0A2A36),
            Color(0xFF0B5C68),
            Color(0xFF137C89)
        )
    )

    Surface(
        shape = RoundedCornerShape(28.dp),
        color = Color.Transparent,
        tonalElevation = 4.dp,
        shadowElevation = 6.dp,
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("home_overlay_card")
    ) {
        Box(
            modifier = Modifier
                .background(deepHeroBrush)
                .drawBehind {
                    val step = 28.dp.toPx()
                    val dotColor = Color.White.copy(alpha = 0.08f)
                    var x = step * 0.5f
                    while (x < size.width) {
                        var y = step * 0.5f
                        while (y < size.height) {
                            drawCircle(color = dotColor, radius = 1.4.dp.toPx(), center = Offset(x, y))
                            y += step
                        }
                        x += step
                    }
                }
                .padding(18.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = Color.White.copy(alpha = 0.14f)
                        ) {
                            Text(
                                text = if (isOverlayActive) "OVERLAY RUNNING" else "FLOATING STUDIO",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFFBDF3F8),
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                        Text(
                            text = stringResource(R.string.home_overlay_title),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Text(
                            text = stringResource(
                                if (isOverlayActive) R.string.home_overlay_desc_on else R.string.home_overlay_desc_off
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.82f),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Image(
                        painter = painterResource(R.drawable.img_onboarding_hero_1796660855567),
                        contentDescription = stringResource(R.string.app_name),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(width = 104.dp, height = 88.dp)
                            .clip(RoundedCornerShape(18.dp))
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(
                        onClick = onStartClicked,
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isOverlayActive) MaterialTheme.colorScheme.error else Color.White,
                            contentColor = if (isOverlayActive) Color.White else Color(0xFF0A2A36)
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("home_start_overlay_button")
                    ) {
                        Icon(
                            imageVector = if (isOverlayActive) Icons.Default.Stop else Icons.Default.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = stringResource(if (isOverlayActive) R.string.home_stop_button else R.string.home_start_button),
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    if (showWhiteboardQuickJump) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = Color.White.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.28f)),
                            modifier = Modifier
                                .height(48.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .clickable(onClick = onOpenWhiteboard)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Draw,
                                    contentDescription = "Quick Whiteboard",
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "Board",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color.White
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BentoWorkspaceSection(
    activeWorkspaceProfile: com.example.model.WorkspaceProfile,
    enabledModules: List<HomeWorkspaceModule>,
    isPremium: Boolean,
    studyTodayMinutes: Int,
    isTimerRunning: Boolean,
    captureCount: Int,
    signedInAccountLabel: String?,
    onSelectWorkspaceProfile: (com.example.model.WorkspaceProfile) -> Unit,
    onOpenCustomizeHome: () -> Unit,
    onOpenCaptureVault: () -> Unit,
    onOpenWhiteboard: () -> Unit,
    onAnnotateScreenshot: () -> Unit,
    onOpenNotebooks: () -> Unit,
    onOpenPdfStudio: () -> Unit,
    onOpenStudyTimer: () -> Unit,
    onOpenFriendRoom: () -> Unit,
    onOpenPersonalize: () -> Unit,
    onOpenAllFeatures: () -> Unit,
    onOpenFutureFeatures: () -> Unit,
    onOpenPremium: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // 1-Tap Workspace Modes
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            com.example.model.WorkspaceProfile.entries.forEach { profile ->
                FilterChip(
                    selected = activeWorkspaceProfile == profile,
                    onClick = { onSelectWorkspaceProfile(profile) },
                    label = {
                        Text(
                            text = "${profile.glyph} ${profile.title}",
                            maxLines = 1
                        )
                    },
                    modifier = Modifier.testTag("home_profile_chip_${profile.name.lowercase()}")
                )
            }
        }

        // Section Header with Customize Trigger
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Your Workspace",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable(onClick = onOpenCustomizeHome)
                    .minimumInteractiveComponentSize()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Tune,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "Customize",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        // Primary Bento Canvas Row (Whiteboard + Annotate Screenshot/Image)
        val hasWhiteboard = HomeWorkspaceModule.WHITEBOARD in enabledModules
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (hasWhiteboard) {
                FeaturedCanvasBentoTile(
                    onClick = onOpenWhiteboard,
                    modifier = Modifier.weight(1.15f)
                )
            }
            ImageAnnotateBentoTile(
                onClick = onAnnotateScreenshot,
                modifier = Modifier.weight(if (hasWhiteboard) 0.85f else 1f)
            )
        }

        // Dynamic Studio Modules Grid (Honors User Onboarding Selection)
        val activeStudioTiles = buildList {
            add(
                StudioTileSpec(
                    icon = Icons.Default.Collections,
                    title = "Capture Vault",
                    subtitle = if (captureCount == 0) "Screen & Paper → PDF" else "$captureCount stored • Make PDF",
                    badge = if (captureCount > 0) "$captureCount" else "VAULT",
                    accent = Color(0xFF0284C7),
                    testTag = "home_capture_vault_card",
                    onClick = onOpenCaptureVault
                )
            )
            if (HomeWorkspaceModule.NOTEBOOKS in enabledModules) {
                add(
                    StudioTileSpec(
                        icon = Icons.AutoMirrored.Filled.MenuBook,
                        title = stringResource(R.string.tab_notebooks),
                        subtitle = "Folders & PDF merge",
                        badge = null,
                        accent = MaterialTheme.colorScheme.primary,
                        testTag = "home_notebook_card",
                        onClick = onOpenNotebooks
                    )
                )
            }
            if (HomeWorkspaceModule.PDF_STUDIO in enabledModules) {
                add(
                    StudioTileSpec(
                        icon = Icons.Default.PictureAsPdf,
                        title = stringResource(R.string.tab_pdf_studio),
                        subtitle = "Markup & reorder pages",
                        badge = null,
                        accent = Color(0xFFE11D48),
                        testTag = "home_pdf_card",
                        onClick = onOpenPdfStudio
                    )
                )
            }
            if (HomeWorkspaceModule.FRIEND_ROOM in enabledModules) {
                add(
                    StudioTileSpec(
                        icon = Icons.Default.Groups,
                        title = stringResource(R.string.home_friend_title),
                        subtitle = "Live shared strokes",
                        badge = "LOCAL",
                        accent = Color(0xFF0284C7),
                        testTag = "home_friend_card",
                        onClick = onOpenFriendRoom
                    )
                )
            }
            if (HomeWorkspaceModule.STUDY_TIMER in enabledModules) {
                add(
                    StudioTileSpec(
                        icon = Icons.Default.Timer,
                        title = "Study Focus",
                        subtitle = if (isTimerRunning) "Session running" else "$studyTodayMinutes min logged",
                        badge = "${studyTodayMinutes}m",
                        accent = Color(0xFF059669),
                        testTag = "studio_study_chip",
                        onClick = onOpenStudyTimer
                    )
                )
            }
        }

        activeStudioTiles.chunked(2).forEach { pair ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                pair.forEach { spec ->
                    BentoModuleCard(
                        spec = spec,
                        modifier = Modifier.weight(1f)
                    )
                }
                if (pair.size == 1) {
                    Spacer(Modifier.weight(1f))
                }
            }
        }

        // Studio Craft & Intelligence Section
        Text(
            text = "Craft & Pro Studio",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.padding(top = 4.dp)
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            BentoCompactCard(
                icon = Icons.Default.Palette,
                title = stringResource(R.string.home_personalize_title),
                subtitle = "Stylus ring & mascots",
                accent = MaterialTheme.colorScheme.primary,
                onClick = onOpenPersonalize,
                testTag = "home_personalize_card",
                modifier = Modifier.weight(1f)
            )
            BentoCompactCard(
                icon = Icons.Default.Apps,
                title = stringResource(R.string.home_features_title),
                subtitle = "29 tools & shortcuts",
                accent = MaterialTheme.colorScheme.secondary,
                onClick = onOpenAllFeatures,
                testTag = "home_all_features_card",
                modifier = Modifier.weight(1f)
            )
        }

        // Premium Spotlight Card
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = if (isPremium) MaterialTheme.colorScheme.surface else GoldPremium.copy(alpha = 0.12f),
            border = BorderStroke(1.dp, GoldPremium.copy(alpha = 0.55f)),
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .clickable(onClick = onOpenPremium)
                .testTag("home_premium_card")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = GoldPremium.copy(alpha = 0.22f),
                    modifier = Modifier.size(44.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.WorkspacePremium,
                            contentDescription = null,
                            tint = GoldPremium,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.home_premium_title),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (isPremium) "Pro Active • 30 undo steps, brushes, ruler & folders unlocked"
                        else "Unlock 29 toolbar tools, custom nibs, ruler & code free10",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = "Open Pro",
                    tint = GoldPremium,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        // Offline Search, Version History & AI Lab Pill Banner
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 1.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .clickable(onClick = onOpenFutureFeatures)
                .testTag("home_future_hub_card")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.13f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.AutoAwesome,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Gemini AI, Cloud Sync & Search",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (signedInAccountLabel != null) {
                            "Synced as $signedInAccountLabel • AI Study Lab & OCR"
                        } else {
                            "Gemini AI Study Lab • Sign in for Cloud Backup"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = "Open AI & Backup Lab",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun FeaturedCanvasBentoTile(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val gridColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.32f)),
        modifier = modifier
            .height(132.dp)
            .clip(RoundedCornerShape(24.dp))
            .clickable(onClick = onClick)
            .testTag("home_whiteboard_card")
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawBehind {
                    val spacing = 18.dp.toPx()
                    var x = spacing
                    while (x < size.width) {
                        var y = spacing
                        while (y < size.height) {
                            drawCircle(color = gridColor, radius = 1.2.dp.toPx(), center = Offset(x, y))
                            y += spacing
                        }
                        x += spacing
                    }
                }
                .padding(16.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(13.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Draw,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Text(
                            text = "CANVAS",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = stringResource(R.string.home_whiteboard_title),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Infinite paper, ruler & SVG",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun ImageAnnotateBentoTile(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
        modifier = modifier
            .height(132.dp)
            .clip(RoundedCornerShape(24.dp))
            .clickable(onClick = onClick)
            .testTag("home_screenshot_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(13.dp))
                    .background(MaterialTheme.colorScheme.secondaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.AddPhotoAlternate,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(21.dp)
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = stringResource(R.string.home_screenshot_title),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Import & mark up photo",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

private data class StudioTileSpec(
    val icon: ImageVector,
    val title: String,
    val subtitle: String,
    val badge: String?,
    val accent: Color,
    val testTag: String,
    val onClick: () -> Unit,
)

@Composable
private fun BentoModuleCard(
    spec: StudioTileSpec,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.36f)),
        modifier = modifier
            .clip(RoundedCornerShape(22.dp))
            .clickable(onClick = spec.onClick)
            .testTag(spec.testTag)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(spec.accent.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = spec.icon,
                        contentDescription = spec.title,
                        tint = spec.accent,
                        modifier = Modifier.size(20.dp)
                    )
                }
                if (spec.badge != null) {
                    Surface(
                        shape = CircleShape,
                        color = spec.accent.copy(alpha = 0.14f)
                    ) {
                        Text(
                            text = spec.badge,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = spec.accent,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = spec.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = spec.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun BentoCompactCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    accent: Color,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.36f)),
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(13.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(accent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = accent,
                    modifier = Modifier.size(19.dp)
                )
            }
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun StudioFooterActions(
    onOpenRateDialog: () -> Unit,
    onShareApp: () -> Unit,
    onOpenAppUpdates: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.8f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
                modifier = Modifier
                    .weight(1f)
                    .clip(CircleShape)
                    .clickable(onClick = onOpenRateDialog)
                    .minimumInteractiveComponentSize()
                    .testTag("home_rate_card")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Star,
                        contentDescription = null,
                        tint = GoldPremium,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "Rate ScreenInk",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.8f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
                modifier = Modifier
                    .weight(1f)
                    .clip(CircleShape)
                    .clickable(onClick = onShareApp)
                    .minimumInteractiveComponentSize()
                    .testTag("home_share_card")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Share,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "Share Studio",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
            modifier = Modifier
                .fillMaxWidth()
                .clip(CircleShape)
                .clickable(onClick = onOpenAppUpdates)
                .minimumInteractiveComponentSize()
                .testTag("home_updates_card")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.SystemUpdate,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "Check for App Updates • v${BuildConfig.VERSION_NAME}",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@Composable
private fun CustomizeHomeModulesDialog(
    enabledModules: List<HomeWorkspaceModule>,
    onToggleModule: (HomeWorkspaceModule) -> Unit,
    onEnableAll: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Customize Home Workspace",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Choose which studios appear on your Home screen and navigation bar.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(4.dp))
                HomeWorkspaceModule.entries.forEach { module ->
                    val checked = module in enabledModules
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (checked) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        border = BorderStroke(
                            1.dp,
                            if (checked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onToggleModule(module) }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = module.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = module.subtitle,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Surface(
                                shape = CircleShape,
                                color = if (checked) MaterialTheme.colorScheme.primary else Color.Transparent,
                                border = if (checked) null else BorderStroke(1.5.dp, MaterialTheme.colorScheme.outline),
                                modifier = Modifier.size(22.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    if (checked) {
                                        Icon(
                                            imageVector = Icons.Default.Check,
                                            contentDescription = "Enabled",
                                            tint = MaterialTheme.colorScheme.onPrimary,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onEnableAll) {
                Text("Enable All")
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) {
                Text("Done")
            }
        }
    )
}

@Composable
private fun ResumeDraftCard(
    draft: WhiteboardDraftSummary,
    onResume: () -> Unit,
    onDiscard: () -> Unit,
) {
    val formattedDate = remember(draft.updatedAt) {
        DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(draft.updatedAt))
    }
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.48f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("resume_draft_card")
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Restore,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.autosave_resume_title),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${draft.title} • ${draft.elementCount} items • $formattedDate",
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Button(
                onClick = onResume,
                shape = RoundedCornerShape(14.dp),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                modifier = Modifier.testTag("resume_draft_button")
            ) {
                Text("Resume", fontWeight = FontWeight.SemiBold)
            }
            IconButton(
                onClick = onDiscard,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("discard_draft_button")
            ) {
                Icon(imageVector = Icons.Default.Close, contentDescription = "Discard auto-saved draft")
            }
        }
    }
}

@Composable
private fun HistorySectionHeader(count: Int) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(
                imageVector = Icons.Default.History,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = stringResource(R.string.home_history_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }
        if (count > 0) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceVariant
            ) {
                Text(
                    text = "$count saved",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }
    }
}

@Composable
private fun HistoryListContent(
    drawingHistory: List<SavedDrawingSummary>,
    onOpenSavedDrawing: (Long) -> Unit,
    onDeleteSavedDrawing: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (drawingHistory.isEmpty()) {
        EmptyHistoryCard(modifier = modifier)
    } else {
        LazyColumn(modifier = modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(items = drawingHistory, key = { it.id }) { summary ->
                SavedDrawingCard(
                    summary = summary,
                    onOpen = { onOpenSavedDrawing(summary.id) },
                    onDelete = { onDeleteSavedDrawing(summary.id) }
                )
            }
        }
    }
}

@Composable
private fun EmptyHistoryCard(modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Layers,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(24.dp)
                )
            }
            Text(
                text = stringResource(R.string.home_history_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun SavedDrawingCard(
    summary: SavedDrawingSummary,
    onOpen: () -> Unit,
    onDelete: () -> Unit,
) {
    val thumbnailBitmap by produceState<ImageBitmap?>(initialValue = null, key1 = summary.thumbnailPath) {
        value = withContext(Dispatchers.IO) {
            val path = summary.thumbnailPath ?: return@withContext null
            val file = File(path)
            if (!file.exists()) return@withContext null
            BitmapFactory.decodeFile(file.absolutePath)?.asImageBitmap()
        }
    }
    val formattedDate = remember(summary.updatedAt) {
        DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(summary.updatedAt))
    }
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .clickable(onClick = onOpen)
            .testTag("history_card_${summary.id}")
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(width = 76.dp, height = 56.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                val bmp = thumbnailBitmap
                if (bmp != null) {
                    Image(
                        bitmap = bmp,
                        contentDescription = summary.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        imageVector = Icons.Default.Draw,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = summary.title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "$formattedDate • ${summary.elementCount} items",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
            IconButton(
                onClick = onDelete,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("delete_history_${summary.id}")
            ) {
                Icon(
                    imageVector = Icons.Default.DeleteOutline,
                    contentDescription = "Delete saved drawing",
                    tint = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}
