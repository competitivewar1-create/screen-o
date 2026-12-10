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
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Collections
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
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
import com.example.model.WorkspaceProfile
import com.example.model.defaultEnabledHomeModules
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
    activeWorkspaceProfile: WorkspaceProfile = WorkspaceProfile.FULL_STUDIO,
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
    onSelectWorkspaceProfile: (WorkspaceProfile) -> Unit = {},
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
                        colors = listOf(primaryColor.copy(alpha = 0.08f), Color.Transparent),
                        center = Offset(size.width * 0.92f, size.height * 0.06f),
                        radius = size.width * 0.65f
                    ),
                    center = Offset(size.width * 0.92f, size.height * 0.06f),
                    radius = size.width * 0.65f
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(secondaryColor.copy(alpha = 0.05f), Color.Transparent),
                        center = Offset(size.width * 0.08f, size.height * 0.86f),
                        radius = size.width * 0.55f
                    ),
                    center = Offset(size.width * 0.08f, size.height * 0.86f),
                    radius = size.width * 0.55f
                )
            }
    ) {
        val useNavRail = maxWidth >= 720.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!useNavRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                        tonalElevation = 3.dp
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
                        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f)
                    ) {
                        Spacer(Modifier.height(12.dp))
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
                    VerticalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                ) {
                    Crossfade(
                        targetState = activeTab,
                        label = "home_tab_crossfade"
                    ) { tab ->
                        when (tab) {
                            HomeTab.STUDIO -> StudioHomeContent(
                                isOverlayActive = isOverlayActive,
                                drawingHistory = drawingHistory,
                                autoSaveDraft = autoSaveDraft,
                                captureCount = captureCount,
                                signedInAccountLabel = signedInAccountLabel,
                                onStartButtonClicked = onStartButtonClicked,
                                onOpenWhiteboard = onOpenWhiteboard,
                                onAnnotateScreenshot = onAnnotateScreenshot,
                                onOpenCaptureVault = onOpenCaptureVault,
                                onOpenFutureFeatures = onOpenFutureFeatures,
                                onOpenFriendRoom = onOpenFriendRoom,
                                onOpenPersonalize = onOpenPersonalize,
                                onOpenAppUpdates = onOpenAppUpdates,
                                onResumeDraft = onResumeDraft,
                                onDiscardDraft = onDiscardDraft,
                                onOpenSavedDrawing = onOpenSavedDrawing,
                                onDeleteSavedDrawing = onDeleteSavedDrawing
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
private fun StudioHomeContent(
    isOverlayActive: Boolean,
    drawingHistory: List<SavedDrawingSummary>,
    autoSaveDraft: WhiteboardDraftSummary?,
    captureCount: Int,
    signedInAccountLabel: String?,
    onStartButtonClicked: () -> Unit,
    onOpenWhiteboard: () -> Unit,
    onAnnotateScreenshot: () -> Unit,
    onOpenCaptureVault: () -> Unit,
    onOpenFutureFeatures: () -> Unit,
    onOpenFriendRoom: () -> Unit,
    onOpenPersonalize: () -> Unit,
    onOpenAppUpdates: () -> Unit,
    onResumeDraft: () -> Unit,
    onDiscardDraft: () -> Unit,
    onOpenSavedDrawing: (Long) -> Unit,
    onDeleteSavedDrawing: (Long) -> Unit,
) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isTwoPane = maxWidth >= 700.dp

        if (isTwoPane) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 24.dp, vertical = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(24.dp)
            ) {
                Column(
                    modifier = Modifier
                        .weight(0.52f)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    CleanHomeTopBar(
                        isOverlayActive = isOverlayActive,
                        onOpenAiAndCloud = onOpenFutureFeatures,
                        onOpenSettings = onOpenPersonalize
                    )
                    OverlayHeroCard(
                        isOverlayActive = isOverlayActive,
                        onStartClicked = onStartButtonClicked,
                        onOpenWhiteboard = onOpenWhiteboard,
                        onAnnotateScreenshot = onAnnotateScreenshot
                    )
                    if (autoSaveDraft != null) {
                        CompactDraftBanner(autoSaveDraft, onResumeDraft, onDiscardDraft)
                    }
                    QuickToolsRow(
                        captureCount = captureCount,
                        signedInAccountLabel = signedInAccountLabel,
                        onOpenCaptureVault = onOpenCaptureVault,
                        onOpenFutureFeatures = onOpenFutureFeatures,
                        onOpenFriendRoom = onOpenFriendRoom
                    )
                    MinimalVersionFooter(onOpenAppUpdates = onOpenAppUpdates)
                }

                Column(
                    modifier = Modifier
                        .weight(0.48f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    SketchesHeader(count = drawingHistory.size)
                    if (drawingHistory.isEmpty()) {
                        EmptySketchesState(modifier = Modifier.fillMaxWidth())
                    } else {
                        LazyColumn(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(drawingHistory, key = { it.id }) { summary ->
                                SketchHistoryRow(
                                    summary = summary,
                                    onOpen = { onOpenSavedDrawing(summary.id) },
                                    onDelete = { onDeleteSavedDrawing(summary.id) }
                                )
                            }
                        }
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 580.dp)
                    .align(Alignment.TopCenter),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                item {
                    CleanHomeTopBar(
                        isOverlayActive = isOverlayActive,
                        onOpenAiAndCloud = onOpenFutureFeatures,
                        onOpenSettings = onOpenPersonalize
                    )
                }
                item {
                    OverlayHeroCard(
                        isOverlayActive = isOverlayActive,
                        onStartClicked = onStartButtonClicked,
                        onOpenWhiteboard = onOpenWhiteboard,
                        onAnnotateScreenshot = onAnnotateScreenshot
                    )
                }
                if (autoSaveDraft != null) {
                    item {
                        CompactDraftBanner(autoSaveDraft, onResumeDraft, onDiscardDraft)
                    }
                }
                item {
                    QuickToolsRow(
                        captureCount = captureCount,
                        signedInAccountLabel = signedInAccountLabel,
                        onOpenCaptureVault = onOpenCaptureVault,
                        onOpenFutureFeatures = onOpenFutureFeatures,
                        onOpenFriendRoom = onOpenFriendRoom
                    )
                }
                item {
                    SketchesHeader(count = drawingHistory.size)
                }
                if (drawingHistory.isEmpty()) {
                    item { EmptySketchesState() }
                } else {
                    items(drawingHistory, key = { it.id }) { summary ->
                        SketchHistoryRow(
                            summary = summary,
                            onOpen = { onOpenSavedDrawing(summary.id) },
                            onDelete = { onDeleteSavedDrawing(summary.id) }
                        )
                    }
                }
                item {
                    MinimalVersionFooter(onOpenAppUpdates = onOpenAppUpdates)
                }
            }
        }
    }
}

@Composable
private fun CleanHomeTopBar(
    isOverlayActive: Boolean,
    onOpenAiAndCloud: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )
            AnimatedVisibility(visible = isOverlayActive, enter = fadeIn(), exit = fadeOut()) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary)
                        )
                        Text(
                            text = "LIVE",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            IconButton(
                onClick = onOpenAiAndCloud,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("home_future_hub_card")
            ) {
                Icon(
                    imageVector = Icons.Default.AutoAwesome,
                    contentDescription = "AI, Cloud & Updates",
                    tint = MaterialTheme.colorScheme.primary
                )
            }
            IconButton(
                onClick = onOpenSettings,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("home_personalize_card")
            ) {
                Icon(
                    imageVector = Icons.Default.Tune,
                    contentDescription = "Customize & Settings",
                    tint = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@Composable
private fun OverlayHeroCard(
    isOverlayActive: Boolean,
    onStartClicked: () -> Unit,
    onOpenWhiteboard: () -> Unit,
    onAnnotateScreenshot: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
        border = BorderStroke(
            1.dp,
            if (isOverlayActive) MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
            else MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("home_overlay_card")
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (isOverlayActive) MaterialTheme.colorScheme.errorContainer
                    else MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(48.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (isOverlayActive) Icons.Default.Stop else Icons.Default.Draw,
                            contentDescription = null,
                            tint = if (isOverlayActive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = stringResource(R.string.home_overlay_title),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = stringResource(
                            if (isOverlayActive) R.string.home_overlay_desc_on else R.string.home_overlay_desc_off
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Button(
                onClick = onStartClicked,
                shape = RoundedCornerShape(16.dp),
                colors = if (isOverlayActive) {
                    ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
                } else {
                    ButtonDefaults.buttonColors()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("home_start_overlay_button")
            ) {
                Icon(
                    imageVector = if (isOverlayActive) Icons.Default.Stop else Icons.Default.PlayArrow,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = stringResource(if (isOverlayActive) R.string.home_stop_button else R.string.home_start_button),
                    fontWeight = FontWeight.Bold
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onOpenWhiteboard,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("home_whiteboard_card")
                ) {
                    Icon(Icons.Default.Draw, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Whiteboard", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                OutlinedButton(
                    onClick = onAnnotateScreenshot,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("home_screenshot_card")
                ) {
                    Icon(Icons.Default.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Markup Photo", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable
private fun QuickToolsRow(
    captureCount: Int,
    signedInAccountLabel: String?,
    onOpenCaptureVault: () -> Unit,
    onOpenFutureFeatures: () -> Unit,
    onOpenFriendRoom: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        CompactStudioChipCard(
            icon = Icons.Default.Collections,
            title = "Vault",
            subtitle = if (captureCount == 0) "Captures" else "$captureCount saved",
            onClick = onOpenCaptureVault,
            testTag = "home_capture_vault_card",
            modifier = Modifier.weight(1f)
        )
        CompactStudioChipCard(
            icon = Icons.Default.AutoAwesome,
            title = "AI & Cloud",
            subtitle = if (signedInAccountLabel != null) "Synced" else "Gemini",
            onClick = onOpenFutureFeatures,
            testTag = "home_ai_cloud_card",
            modifier = Modifier.weight(1f)
        )
        CompactStudioChipCard(
            icon = Icons.Default.Groups,
            title = "Room",
            subtitle = "Co-draw",
            onClick = onOpenFriendRoom,
            testTag = "home_friend_card",
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun CompactStudioChipCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.22f)),
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .minimumInteractiveComponentSize()
            .testTag(testTag)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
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

@Composable
private fun CompactDraftBanner(
    draft: WhiteboardDraftSummary,
    onResume: () -> Unit,
    onDiscard: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("resume_draft_card")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Restore,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Resume \"${draft.title}\"",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${draft.elementCount} strokes unsaved",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            TextButton(
                onClick = onResume,
                modifier = Modifier.testTag("resume_draft_button")
            ) {
                Text("Resume", fontWeight = FontWeight.Bold)
            }
            IconButton(
                onClick = onDiscard,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("discard_draft_button")
            ) {
                Icon(Icons.Default.Close, contentDescription = "Discard draft", modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
private fun SketchesHeader(count: Int) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "Recent Sketches",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )
        if (count > 0) {
            Text(
                text = "$count",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun EmptySketchesState(modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.7f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Layers,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
            }
            Text(
                text = "Your saved whiteboards and annotated photos will appear here.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun SketchHistoryRow(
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
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.22f)),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onOpen)
            .testTag("history_card_${summary.id}")
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(width = 64.dp, height = 48.dp)
                    .clip(RoundedCornerShape(12.dp))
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
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = summary.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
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

@Composable
private fun MinimalVersionFooter(
    onOpenAppUpdates: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp, bottom = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        TextButton(
            onClick = onOpenAppUpdates,
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("home_updates_card")
        ) {
            Icon(
                imageVector = Icons.Default.SystemUpdate,
                contentDescription = null,
                modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = "ScreenInk v${BuildConfig.VERSION_NAME} • Check for Updates",
                style = MaterialTheme.typography.labelMedium
            )
        }
    }
}
