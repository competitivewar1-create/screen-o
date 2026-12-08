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
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Close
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
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import com.example.R
import com.example.model.AppThemeMode
import com.example.model.HomeTab
import com.example.model.MascotId
import com.example.model.SavedDrawingSummary
import com.example.model.WhiteboardDraftSummary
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
)

private val homeNavTabs = listOf(
    NavTabMeta(HomeTab.STUDIO, R.string.tab_studio, Icons.Default.Draw),
    NavTabMeta(HomeTab.PDF_STUDIO, R.string.tab_pdf_studio, Icons.Default.PictureAsPdf),
    NavTabMeta(HomeTab.NOTEBOOKS, R.string.tab_notebooks, Icons.AutoMirrored.Filled.MenuBook),
    NavTabMeta(HomeTab.STUDY_TIMER, R.string.tab_study_timer, Icons.Default.Timer),
)

@Composable
fun HomeScreen(
    activeTab: HomeTab,
    themeMode: AppThemeMode,
    isOverlayActive: Boolean,
    isPremium: Boolean = false,
    selectedMascot: MascotId = MascotId.TEAL_FOX,
    drawingHistory: List<SavedDrawingSummary>,
    autoSaveDraft: WhiteboardDraftSummary?,
    studyTodayMinutes: Int,
    isTimerRunning: Boolean,
    snackbarHostState: SnackbarHostState,
    onSelectTab: (HomeTab) -> Unit,
    onSelectThemeMode: (AppThemeMode) -> Unit,
    onToggleOverlay: (Boolean) -> Unit,
    onStartButtonClicked: () -> Unit = { onToggleOverlay(!isOverlayActive) },
    onOpenFriendRoom: () -> Unit = {},
    onOpenPersonalize: () -> Unit = {},
    onOpenAllFeatures: () -> Unit = {},
    onOpenFutureFeatures: () -> Unit = {},
    onOpenPremium: () -> Unit = {},
    onOpenRateDialog: () -> Unit = {},
    onShareApp: () -> Unit = {},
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
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 720.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!useNavRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 4.dp
                    ) {
                        homeNavTabs.forEach { meta ->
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
                if (useNavRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        header = {
                            MascotAvatar(
                                mascot = selectedMascot,
                                size = 44.dp,
                                modifier = Modifier.padding(vertical = 8.dp).clickable { onOpenPersonalize() }
                            )
                        }
                    ) {
                        Spacer(Modifier.height(8.dp))
                        homeNavTabs.forEach { meta ->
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
                                drawingHistory = drawingHistory,
                                autoSaveDraft = autoSaveDraft,
                                studyTodayMinutes = studyTodayMinutes,
                                isTimerRunning = isTimerRunning,
                                onSelectThemeMode = onSelectThemeMode,
                                onStartButtonClicked = onStartButtonClicked,
                                onOpenFriendRoom = onOpenFriendRoom,
                                onOpenNotebooks = { onSelectTab(HomeTab.NOTEBOOKS) },
                                onOpenPersonalize = onOpenPersonalize,
                                onOpenAllFeatures = onOpenAllFeatures,
                                onOpenFutureFeatures = onOpenFutureFeatures,
                                onOpenPremium = onOpenPremium,
                                onOpenRateDialog = onOpenRateDialog,
                                onShareApp = onShareApp,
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
}

@Composable
private fun StudioDashboardContent(
    themeMode: AppThemeMode,
    isOverlayActive: Boolean,
    isPremium: Boolean,
    selectedMascot: MascotId,
    drawingHistory: List<SavedDrawingSummary>,
    autoSaveDraft: WhiteboardDraftSummary?,
    studyTodayMinutes: Int,
    isTimerRunning: Boolean,
    onSelectThemeMode: (AppThemeMode) -> Unit,
    onStartButtonClicked: () -> Unit,
    onOpenFriendRoom: () -> Unit,
    onOpenNotebooks: () -> Unit,
    onOpenPersonalize: () -> Unit,
    onOpenAllFeatures: () -> Unit,
    onOpenFutureFeatures: () -> Unit,
    onOpenPremium: () -> Unit,
    onOpenRateDialog: () -> Unit,
    onShareApp: () -> Unit,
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
                        .weight(0.5f)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    HomeHeader(isOverlayActive = isOverlayActive, selectedMascot = selectedMascot, onMascotClick = onOpenPersonalize)
                    ScreenInkHeroStartCard(isOverlayActive = isOverlayActive, onStartClicked = onStartButtonClicked)
                    if (autoSaveDraft != null) {
                        ResumeDraftCard(autoSaveDraft, onResumeDraft, onDiscardDraft)
                    }
                    ScreenInkActionGrid(
                        isPremium = isPremium,
                        onOpenFriendRoom = onOpenFriendRoom,
                        onOpenNotebooks = onOpenNotebooks,
                        onOpenPersonalize = onOpenPersonalize,
                        onOpenAllFeatures = onOpenAllFeatures,
                        onOpenFutureFeatures = onOpenFutureFeatures,
                        onOpenPremium = onOpenPremium,
                        onOpenRateDialog = onOpenRateDialog,
                        onShareApp = onShareApp,
                        onOpenWhiteboard = onOpenWhiteboard,
                        onAnnotateScreenshot = onAnnotateScreenshot
                    )
                    StudyFocusShortcutCard(studyTodayMinutes, isTimerRunning, onOpenStudyTimer)
                    ThemeModeSegmentedRow(themeMode = themeMode, onSelectThemeMode = onSelectThemeMode)
                }

                Column(
                    modifier = Modifier.weight(0.5f).fillMaxHeight(),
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
                    .widthIn(max = 600.dp)
                    .align(Alignment.TopCenter),
                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    HomeHeader(
                        isOverlayActive = isOverlayActive,
                        selectedMascot = selectedMascot,
                        onMascotClick = onOpenPersonalize
                    )
                }
                item {
                    ScreenInkHeroStartCard(
                        isOverlayActive = isOverlayActive,
                        onStartClicked = onStartButtonClicked
                    )
                }
                if (autoSaveDraft != null) {
                    item { ResumeDraftCard(autoSaveDraft, onResumeDraft, onDiscardDraft) }
                }
                item {
                    ScreenInkActionGrid(
                        isPremium = isPremium,
                        onOpenFriendRoom = onOpenFriendRoom,
                        onOpenNotebooks = onOpenNotebooks,
                        onOpenPersonalize = onOpenPersonalize,
                        onOpenAllFeatures = onOpenAllFeatures,
                        onOpenFutureFeatures = onOpenFutureFeatures,
                        onOpenPremium = onOpenPremium,
                        onOpenRateDialog = onOpenRateDialog,
                        onShareApp = onShareApp,
                        onOpenWhiteboard = onOpenWhiteboard,
                        onAnnotateScreenshot = onAnnotateScreenshot
                    )
                }
                item {
                    StudyFocusShortcutCard(studyTodayMinutes, isTimerRunning, onOpenStudyTimer)
                }
                item {
                    ThemeModeSegmentedRow(themeMode = themeMode, onSelectThemeMode = onSelectThemeMode)
                }
                item {
                    Spacer(Modifier.height(2.dp))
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
            }
        }
    }
}

@Composable
private fun HomeHeader(
    isOverlayActive: Boolean,
    selectedMascot: MascotId,
    onMascotClick: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            MascotAvatar(
                mascot = selectedMascot,
                size = 48.dp,
                modifier = Modifier.clickable(onClick = onMascotClick).testTag("home_mascot_avatar")
            )
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = stringResource(R.string.home_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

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
                            .size(8.dp)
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
    }
}

@Composable
private fun ScreenInkHeroStartCard(
    isOverlayActive: Boolean,
    onStartClicked: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
        shadowElevation = 2.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth().testTag("home_overlay_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Image(
                painter = painterResource(R.drawable.img_onboarding_hero_1796660855567),
                contentDescription = stringResource(R.string.app_name),
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(140.dp)
                    .clip(RoundedCornerShape(18.dp))
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                    Text(
                        text = stringResource(R.string.home_overlay_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = stringResource(
                            if (isOverlayActive) R.string.home_overlay_desc_on else R.string.home_overlay_desc_off
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Button(
                    onClick = onStartClicked,
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isOverlayActive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                        contentColor = Color.White
                    ),
                    modifier = Modifier.height(48.dp).testTag("home_start_overlay_button")
                ) {
                    Icon(
                        imageVector = if (isOverlayActive) Icons.Default.Stop else Icons.Default.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = stringResource(if (isOverlayActive) R.string.home_stop_button else R.string.home_start_button),
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun ScreenInkActionGrid(
    isPremium: Boolean,
    onOpenFriendRoom: () -> Unit,
    onOpenNotebooks: () -> Unit,
    onOpenPersonalize: () -> Unit,
    onOpenAllFeatures: () -> Unit,
    onOpenFutureFeatures: () -> Unit,
    onOpenPremium: () -> Unit,
    onOpenRateDialog: () -> Unit,
    onShareApp: () -> Unit,
    onOpenWhiteboard: () -> Unit,
    onAnnotateScreenshot: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            HomeMenuCard(
                icon = Icons.Default.Groups,
                title = stringResource(R.string.home_friend_title),
                subtitle = "Real-time room",
                accent = MaterialTheme.colorScheme.primary,
                onClick = onOpenFriendRoom,
                testTag = "home_friend_card",
                modifier = Modifier.weight(1f)
            )
            HomeMenuCard(
                icon = Icons.AutoMirrored.Filled.MenuBook,
                title = stringResource(R.string.tab_notebooks),
                subtitle = "Folders & PDF",
                accent = MaterialTheme.colorScheme.primary,
                onClick = onOpenNotebooks,
                testTag = "home_notebook_card",
                modifier = Modifier.weight(1f)
            )
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            HomeMenuCard(
                icon = Icons.Default.Palette,
                title = stringResource(R.string.home_personalize_title),
                subtitle = "Mascots & bar",
                accent = MaterialTheme.colorScheme.primary,
                onClick = onOpenPersonalize,
                testTag = "home_personalize_card",
                modifier = Modifier.weight(1f)
            )
            HomeMenuCard(
                icon = Icons.Default.Apps,
                title = stringResource(R.string.home_features_title),
                subtitle = "Tools & tips",
                accent = MaterialTheme.colorScheme.primary,
                onClick = onOpenAllFeatures,
                testTag = "home_all_features_card",
                modifier = Modifier.weight(1f)
            )
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            HomeMenuCard(
                icon = Icons.Default.Draw,
                title = stringResource(R.string.home_whiteboard_title),
                subtitle = "Infinite canvas",
                accent = MaterialTheme.colorScheme.primary,
                onClick = onOpenWhiteboard,
                testTag = "home_whiteboard_card",
                modifier = Modifier.weight(1f)
            )
            HomeMenuCard(
                icon = Icons.Default.AddPhotoAlternate,
                title = stringResource(R.string.home_screenshot_title),
                subtitle = "Annotate image",
                accent = MaterialTheme.colorScheme.primary,
                onClick = onAnnotateScreenshot,
                testTag = "home_screenshot_card",
                modifier = Modifier.weight(1f)
            )
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            HomeMenuCard(
                icon = Icons.Default.WorkspacePremium,
                title = stringResource(R.string.home_premium_title),
                subtitle = if (isPremium) "Pro Active" else "30 undo & nibs",
                accent = GoldPremium,
                onClick = onOpenPremium,
                testTag = "home_premium_card",
                modifier = Modifier.weight(1.2f)
            )
            HomeMenuCard(
                icon = Icons.Default.Star,
                title = stringResource(R.string.home_rate_title),
                subtitle = "5★",
                accent = GoldPremium,
                onClick = onOpenRateDialog,
                testTag = "home_rate_card",
                modifier = Modifier.weight(0.9f)
            )
            HomeMenuCard(
                icon = Icons.Default.Share,
                title = stringResource(R.string.home_share_title),
                subtitle = "Invite",
                accent = MaterialTheme.colorScheme.primary,
                onClick = onShareApp,
                testTag = "home_share_card",
                modifier = Modifier.weight(0.9f)
            )
        }
        HomeMenuCard(
            icon = Icons.Default.History,
            title = "Search, Backup & AI Lab",
            subtitle = "Offline Search • JSON Backup • Version Recovery",
            accent = MaterialTheme.colorScheme.primary,
            onClick = onOpenFutureFeatures,
            testTag = "home_future_hub_card",
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun HomeMenuCard(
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
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(accent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(imageVector = icon, contentDescription = title, tint = accent, modifier = Modifier.size(20.dp))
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
private fun ResumeDraftCard(
    draft: WhiteboardDraftSummary,
    onResume: () -> Unit,
    onDiscard: () -> Unit,
) {
    val formattedDate = remember(draft.updatedAt) {
        DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(draft.updatedAt))
    }
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)),
        modifier = Modifier.fillMaxWidth().testTag("resume_draft_card")
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(imageVector = Icons.Default.Restore, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.autosave_resume_title),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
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
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                modifier = Modifier.testTag("resume_draft_button")
            ) { Text("Resume") }
            IconButton(
                onClick = onDiscard,
                modifier = Modifier.minimumInteractiveComponentSize().testTag("discard_draft_button")
            ) {
                Icon(imageVector = Icons.Default.Close, contentDescription = "Discard auto-saved draft")
            }
        }
    }
}

@Composable
private fun StudyFocusShortcutCard(
    todayMinutes: Int,
    isTimerRunning: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .testTag("studio_study_chip")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(imageVector = Icons.Default.Timer, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Column {
                    Text(text = "Today's Study Focus", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text(
                        text = if (isTimerRunning) "Timer running • Tap to open" else "$todayMinutes min logged today",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Text(
                text = "${todayMinutes}m",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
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
            Icon(imageVector = Icons.Default.History, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
            Text(text = stringResource(R.string.home_history_title), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
        if (count > 0) {
            Text(text = "$count saved", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(imageVector = Icons.Default.Layers, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(28.dp))
            Text(text = stringResource(R.string.home_history_empty), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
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
                    .size(width = 74.dp, height = 54.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                val bmp = thumbnailBitmap
                if (bmp != null) {
                    Image(bitmap = bmp, contentDescription = summary.title, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                } else {
                    Icon(imageVector = Icons.Default.Draw, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
                }
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(text = summary.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(text = "$formattedDate • ${summary.elementCount} items", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            }
            IconButton(
                onClick = onDelete,
                modifier = Modifier.minimumInteractiveComponentSize().testTag("delete_history_${summary.id}")
            ) {
                Icon(imageVector = Icons.Default.DeleteOutline, contentDescription = "Delete saved drawing", tint = MaterialTheme.colorScheme.error)
            }
        }
    }
}
