package com.example.ui

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.example.BuildConfig
import com.example.R
import com.example.data.BackupManager
import com.example.data.ScreenInkSettingsStore
import com.example.data.WorkspaceStorageStats
import com.example.data.local.DocumentVersionEntity
import com.example.data.local.PanDrawDatabase
import com.example.model.AppLanguage
import com.example.model.AppThemeMode
import com.example.model.AutoBackupFrequency
import com.example.model.CanvasStyle
import com.example.model.FloatingButtonStyle
import com.example.model.HandwritingLanguageOption
import com.example.model.InputDrawMode
import com.example.model.PenStyle
import com.example.model.PersonalizationSettings
import com.example.model.ToolbarDockEdge
import com.example.model.ToolbarItemId
import com.example.model.ToolbarSize
import com.example.ui.components.CloudSyncSettingsSection
import com.example.ui.components.StylusMenuCustomizerDialog
import com.example.ui.components.ThemeModeSegmentedRow
import com.example.ui.theme.InkSwatchPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import com.example.ai.getAppCheckStatus
import com.example.ai.setCustomDeviceDebugToken
import com.example.ai.setUseDeviceDebugTokenMode
import com.example.ai.testAppCheckToken
import com.example.data.GitHubUpdateChecker
import com.example.model.GitHubReleaseInfo
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import java.security.MessageDigest
import java.text.DateFormat
import java.util.Date
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PersonalizeScreen(
    settings: PersonalizationSettings,
    settingsStore: ScreenInkSettingsStore,
    storageStats: WorkspaceStorageStats = WorkspaceStorageStats(),
    onSelectTheme: (AppThemeMode) -> Unit,
    onRestoreVersionSnapshot: (DocumentVersionEntity) -> Unit = {},
    onReplayOnboarding: () -> Unit = {},
    onUpdateAvailable: (GitHubReleaseInfo) -> Unit = {},
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)
    var showStylusMenuCustomizer by remember { mutableStateOf(false) }
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var toolbarToolsExpanded by rememberSaveable { mutableStateOf(false) }

    val tabs = listOf("Overlay & Button", "Pen & Stylus", "Theme & App")

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            Column {
                TopAppBar(
                    title = { Text("Settings", fontWeight = FontWeight.Bold) },
                    navigationIcon = {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("personalize_back_button")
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
                            modifier = Modifier.testTag("settings_tab_$index")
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
                            OverlayButtonSettingsSection(
                                settings = settings,
                                settingsStore = settingsStore,
                                toolbarToolsExpanded = toolbarToolsExpanded,
                                onToggleToolbarToolsExpanded = { toolbarToolsExpanded = !toolbarToolsExpanded }
                            )
                        }
                    }

                    1 -> {
                        item {
                            DefaultPenAndPaperSection(
                                settings = settings,
                                settingsStore = settingsStore
                            )
                        }
                        item {
                            PenAndStylusSection(
                                settings = settings,
                                settingsStore = settingsStore,
                                onOpenStylusMenuCustomizer = { showStylusMenuCustomizer = true }
                            )
                        }
                        item {
                            HandwritingLanguageSection(
                                settings = settings,
                                settingsStore = settingsStore
                            )
                        }
                    }

                    else -> {
                        item {
                            AppearanceAndLanguageSection(
                                settings = settings,
                                settingsStore = settingsStore,
                                onSelectTheme = onSelectTheme
                            )
                        }
                        item {
                            AutosaveAndExportSection(
                                settings = settings,
                                settingsStore = settingsStore
                            )
                        }
                        item {
                            GitHubAutoUpdateSection(
                                settings = settings,
                                settingsStore = settingsStore,
                                onUpdateAvailable = onUpdateAvailable
                            )
                        }
                        item {
                            GeminiAiAppCheckSection()
                        }
                        item {
                            CloudSyncSettingsSection()
                        }
                        item {
                            BackupAndRecoverySection(
                                settings = settings,
                                settingsStore = settingsStore,
                                onReplayOnboarding = onReplayOnboarding,
                                onRestoreVersionSnapshot = onRestoreVersionSnapshot
                            )
                        }
                        item {
                            StorageAndAppInfoSection(
                                storageStats = storageStats
                            )
                        }
                    }
                }

                item { Spacer(Modifier.height(16.dp)) }
            }
        }
    }

    if (showStylusMenuCustomizer) {
        StylusMenuCustomizerDialog(
            activeActions = settings.stylusQuickMenuActions,
            activeColors = settings.stylusQuickMenuColors,
            currentInkColorArgb = settings.stylusQuickMenuColors.firstOrNull() ?: 0xFF1C4ED8.toInt(),
            onToggleAction = settingsStore::toggleStylusQuickMenuAction,
            onMoveAction = settingsStore::moveStylusQuickMenuAction,
            onSaveColors = settingsStore::setStylusQuickMenuColors,
            onResetDefaults = settingsStore::resetStylusQuickMenuDefaults,
            onDismiss = { showStylusMenuCustomizer = false }
        )
    }
}

@Composable
private fun OverlayButtonSettingsSection(
    settings: PersonalizationSettings,
    settingsStore: ScreenInkSettingsStore,
    toolbarToolsExpanded: Boolean,
    onToggleToolbarToolsExpanded: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        SectionCard(title = "Floating Button") {
            FloatingButtonLivePreviewCard(settings = settings)

            Text("Style", style = MaterialTheme.typography.labelLarge)
            FloatingButtonStyle.entries.chunked(2).forEach { pair ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    pair.forEach { style ->
                        val selected = settings.floatingButtonStyle == style
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (selected) MaterialTheme.colorScheme.primaryContainer
                            else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            border = BorderStroke(
                                width = if (selected) 2.dp else 1.dp,
                                color = if (selected) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { settingsStore.setFloatingButtonStyle(style) }
                                .testTag("floating_btn_style_${style.name.lowercase()}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(text = style.glyph, style = MaterialTheme.typography.titleMedium)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = style.displayName,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = style.subtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (selected) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = "Selected floating button type",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Button Size", style = MaterialTheme.typography.labelLarge)
                Text(
                    text = "${settings.floatingButtonSizeDp} dp",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Slider(
                value = settings.floatingButtonSizeDp.toFloat(),
                onValueChange = { settingsStore.setFloatingButtonSizeDp(it.roundToInt()) },
                valueRange = 44f..78f,
                modifier = Modifier.testTag("floating_btn_size_slider")
            )
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("Compact" to 46, "Standard" to 54, "Large" to 64, "XL" to 74).forEach { (label, dpVal) ->
                    FilterChip(
                        selected = kotlin.math.abs(settings.floatingButtonSizeDp - dpVal) <= 2,
                        onClick = { settingsStore.setFloatingButtonSizeDp(dpVal) },
                        label = { Text("$label (${dpVal}dp)") },
                        modifier = Modifier.testTag("floating_btn_size_chip_$dpVal")
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Button Opacity", style = MaterialTheme.typography.labelLarge)
                Text(
                    text = "${(settings.floatingButtonOpacity * 100f).roundToInt()}%",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Slider(
                value = settings.floatingButtonOpacity,
                onValueChange = { settingsStore.setFloatingButtonOpacity(it) },
                valueRange = 0.35f..1.0f,
                modifier = Modifier.testTag("floating_btn_opacity_slider")
            )

            Text("Accent Color", style = MaterialTheme.typography.labelLarge)
            val floatingAccents = listOf(
                0xFF1C4ED8.toInt(),
                0xFFD94E34.toInt(),
                0xFF6D5BD0.toInt(),
                0xFF158062.toInt(),
                0xFFD98A1A.toInt(),
                0xFFD93829.toInt(),
                0xFF161A22.toInt(),
                0xFF0E7490.toInt(),
            )
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                floatingAccents.forEach { argb ->
                    val selected = settings.floatingButtonAccentArgb == argb
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable { settingsStore.setFloatingButtonAccentArgb(argb) }
                            .testTag("floating_btn_accent_${Integer.toHexString(argb)}")
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(if (selected) 36.dp else 30.dp)
                                .clip(CircleShape)
                                .background(Color(argb))
                                .border(
                                    width = if (selected) 3.dp else 1.5.dp,
                                    color = if (selected) MaterialTheme.colorScheme.onSurface else Color.White.copy(alpha = 0.8f),
                                    shape = CircleShape
                                )
                        ) {
                            if (selected) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = "Selected floating button color",
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }

            ToggleSettingRow(
                label = "Show Draw / Screen labels",
                checked = settings.floatingButtonShowLabel,
                onCheckedChange = { settingsStore.setFloatingButtonShowLabel(it) }
            )
            ToggleSettingRow(
                label = "Snap button to screen edge",
                checked = settings.floatingButtonEdgeSnap,
                onCheckedChange = { settingsStore.setFloatingButtonEdgeSnap(it) }
            )
            ToggleSettingRow(
                label = "Auto-tuck idle handle to screen edge",
                checked = settings.autoTuckEdgeHandle,
                onCheckedChange = { settingsStore.setAutoTuckEdgeHandle(it) }
            )
            ToggleSettingRow(
                label = "Double-tap to toggle Draw ↔ Screen",
                checked = settings.floatingButtonDoubleTapToggle,
                onCheckedChange = { settingsStore.setFloatingButtonDoubleTapToggle(it) }
            )
        }

        SectionCard(title = "Overlay Toolbar") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Glass Opacity", style = MaterialTheme.typography.labelLarge)
                Text(
                    text = "${(settings.toolbarOpacity * 100f).roundToInt()}%",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Slider(
                value = settings.toolbarOpacity,
                onValueChange = { settingsStore.setToolbarOpacity(it) },
                valueRange = 0.32f..0.98f,
                modifier = Modifier.testTag("toolbar_opacity_slider")
            )
            ToggleSettingRow(
                label = "Pen Box bar (quick nibs & colors)",
                checked = settings.penBoxLayoutEnabled,
                onCheckedChange = { settingsStore.setPenBoxLayoutEnabled(it) }
            )
            ToggleSettingRow(
                label = "Smart auto-fade when idle",
                checked = settings.smartAutoFadeToolbar,
                onCheckedChange = { settingsStore.setSmartAutoFadeToolbar(it) }
            )
            ToggleSettingRow(
                label = "Shrink bar to 2 tools",
                checked = settings.shrinkToolbarToTwoTools,
                onCheckedChange = { shrink ->
                    settingsStore.setShrinkToolbarToTwoTools(shrink)
                }
            )
            ToggleSettingRow(
                label = "Clear ink when switching to Screen",
                checked = settings.clearOnSwitchToHand,
                onCheckedChange = { clear ->
                    settingsStore.setClearOnSwitchToHand(clear)
                }
            )

            Text("Toolbar Size", style = MaterialTheme.typography.labelLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ToolbarSize.entries.forEach { size ->
                    FilterChip(
                        selected = settings.toolbarSize == size,
                        onClick = { settingsStore.setToolbarSize(size) },
                        label = { Text(size.name.lowercase().replaceFirstChar { it.uppercase() }) }
                    )
                }
            }

            Text("Dock Edge", style = MaterialTheme.typography.labelLarge)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ToolbarDockEdge.entries.forEach { edge ->
                    FilterChip(
                        selected = settings.toolbarDockEdge == edge,
                        onClick = { settingsStore.setToolbarDockEdge(edge) },
                        label = { Text(edge.name.lowercase().replaceFirstChar { it.uppercase() }) }
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.16f))

            val cap = ToolbarItemId.entries.size
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable(onClick = onToggleToolbarToolsExpanded)
                    .minimumInteractiveComponentSize()
                    .testTag("toggle_toolbar_tools_list")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Customize Toolbar Tools (${settings.toolbarOrder.size}/$cap)",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = if (toolbarToolsExpanded) "Tap to collapse" else "Tap to add, remove, or reorder tools",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Icon(
                        imageVector = if (toolbarToolsExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = null
                    )
                }
            }

            AnimatedVisibility(visible = toolbarToolsExpanded) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { settingsStore.enableAllToolbarTools() },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Enable All $cap")
                        }
                        OutlinedButton(onClick = settingsStore::resetToolbarOrder) {
                            Icon(Icons.Default.RestartAlt, contentDescription = "Reset order", modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Reset")
                        }
                    }

                    settings.toolbarOrder.forEachIndexed { index, item ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 8.dp, vertical = 2.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Checkbox(
                                        checked = true,
                                        onCheckedChange = { settingsStore.toggleToolbarTool(item) }
                                    )
                                    Text(
                                        text = "${index + 1}. ${item.shortLabel}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                                Row {
                                    IconButton(
                                        onClick = { settingsStore.moveToolbarItem(index, -1) },
                                        enabled = index > 0
                                    ) {
                                        Icon(Icons.Default.ArrowUpward, contentDescription = "Move up")
                                    }
                                    IconButton(
                                        onClick = { settingsStore.moveToolbarItem(index, 1) },
                                        enabled = index < settings.toolbarOrder.lastIndex
                                    ) {
                                        Icon(Icons.Default.ArrowDownward, contentDescription = "Move down")
                                    }
                                }
                            }
                        }
                    }

                    val disabledTools = ToolbarItemId.entries.filter { it !in settings.toolbarOrder }
                    if (disabledTools.isNotEmpty()) {
                        Text(
                            text = "Available (${disabledTools.size} more)",
                            style = MaterialTheme.typography.labelLarge
                        )
                        disabledTools.forEach { item ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { settingsStore.toggleToolbarTool(item) }
                                    .testTag("add_overlay_tool_${item.name.lowercase()}")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(item.shortLabel, style = MaterialTheme.typography.bodyMedium)
                                    Text(
                                        text = "+ Add",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PenAndStylusSection(
    settings: PersonalizationSettings,
    settingsStore: ScreenInkSettingsStore,
    onOpenStylusMenuCustomizer: () -> Unit,
) {
    SectionCard(title = stringResource(R.string.personalize_touch_stylus)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = settings.inputDrawMode == InputDrawMode.FINGER_AND_PEN,
                onClick = { settingsStore.setInputDrawMode(InputDrawMode.FINGER_AND_PEN) },
                label = { Text(stringResource(R.string.input_mode_finger_stylus)) },
                modifier = Modifier.testTag("input_finger_pen_chip")
            )
            FilterChip(
                selected = settings.inputDrawMode == InputDrawMode.PEN_ONLY,
                onClick = { settingsStore.setInputDrawMode(InputDrawMode.PEN_ONLY) },
                label = { Text(stringResource(R.string.input_mode_stylus_only)) },
                modifier = Modifier.testTag("input_pen_only_chip")
            )
        }
        ToggleSettingRow("Palm rejection", settings.palmRejectionEnabled) {
            settingsStore.setPalmRejection(it)
        }
        ToggleSettingRow("Stylus button erases", settings.penButtonEraserEnabled) {
            settingsStore.setPenButtonEraser(it)
        }
        ToggleSettingRow(
            label = "Finger scrolls while stylus draws",
            checked = settings.fingerScrollEnabled,
            onCheckedChange = { enabled -> settingsStore.setFingerScroll(enabled) }
        )
        ToggleSettingRow(
            label = "Stylus long-press point menu",
            checked = settings.penShortcutRingEnabled,
            onCheckedChange = { enabled -> settingsStore.setPenShortcutRing(enabled) }
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Stroke Stabilizer", style = MaterialTheme.typography.labelLarge)
            Text(
                text = "${(settings.strokeStabilizerAmount * 100f).roundToInt()}%",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
        }
        Slider(
            value = settings.strokeStabilizerAmount,
            onValueChange = { settingsStore.setStrokeStabilizerAmount(it) },
            valueRange = 0f..1f,
            modifier = Modifier.testTag("stroke_stabilizer_slider")
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Stylus Pressure Curve", style = MaterialTheme.typography.labelLarge)
            Text(
                text = String.format("%.1fx", settings.pressureCurveIntensity),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
        }
        Slider(
            value = settings.pressureCurveIntensity,
            onValueChange = { settingsStore.setPressureCurveIntensity(it) },
            valueRange = 0.4f..1.8f,
            modifier = Modifier.testTag("pressure_curve_slider")
        )

        OutlinedButton(
            onClick = onOpenStylusMenuCustomizer,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("customize_stylus_menu_button")
        ) {
            Text("Customize Point Menu (${settings.stylusQuickMenuActions.size}/18 tools)")
        }
    }
}

@Composable
private fun HandwritingLanguageSection(
    settings: PersonalizationSettings,
    settingsStore: ScreenInkSettingsStore,
) {
    SectionCard(title = "Handwriting Auto-Correct") {
        ToggleSettingRow(
            label = "Auto-clean handwritten pen text",
            checked = settings.autoCorrectHandwriting,
            onCheckedChange = { settingsStore.setAutoCorrectHandwriting(it) }
        )
        Text(
            text = "Recognition Language",
            style = MaterialTheme.typography.labelLarge
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            HandwritingLanguageOption.entries.forEach { option ->
                FilterChip(
                    selected = settings.handwritingLanguageTag == option.tag,
                    onClick = { settingsStore.setHandwritingLanguageTag(option.tag) },
                    label = { Text(option.displayLabel) },
                    modifier = Modifier.testTag("hw_lang_chip_${option.tag}")
                )
            }
        }
    }
}

@Composable
private fun AppearanceAndLanguageSection(
    settings: PersonalizationSettings,
    settingsStore: ScreenInkSettingsStore,
    onSelectTheme: (AppThemeMode) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        SectionCard(title = stringResource(R.string.theme_label)) {
            ThemeModeSegmentedRow(
                themeMode = settings.themeMode,
                onSelectThemeMode = onSelectTheme
            )
            ToggleSettingRow(
                label = "Custom Accent Theme",
                checked = settings.customTheme.enabled,
                onCheckedChange = { enabled ->
                    settingsStore.setCustomTheme(settings.customTheme.copy(enabled = enabled))
                }
            )
            if (settings.customTheme.enabled) {
                val accentSwatches = listOf(
                    0xFF1C4ED8.toInt(), 0xFFD94E34.toInt(), 0xFF6D5BD0.toInt(),
                    0xFF158062.toInt(), 0xFFD98A1A.toInt(), 0xFF0E7490.toInt()
                )
                val bgSwatches = listOf(
                    0xFFEBF4FB.toInt() to 0xFFFFFFFF.toInt(),
                    0xFFFDF2F8.toInt() to 0xFFFFFFFF.toInt(),
                    0xFFF0FDF4.toInt() to 0xFFFFFFFF.toInt(),
                    0xFF0F172A.toInt() to 0xFF1E293B.toInt(),
                    0xFF18181B.toInt() to 0xFF27272A.toInt(),
                )
                Text("Accent Color", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    accentSwatches.forEach { argb ->
                        val selected = settings.customTheme.primaryArgb == argb
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(Color(argb))
                                .border(
                                    width = if (selected) 3.dp else 1.dp,
                                    color = if (selected) MaterialTheme.colorScheme.onSurface else Color.Transparent,
                                    shape = CircleShape
                                )
                                .clickable {
                                    settingsStore.setCustomTheme(settings.customTheme.copy(primaryArgb = argb))
                                }
                        )
                    }
                }
                Text("Background Tone", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    bgSwatches.forEachIndexed { idx, (bgArgb, surfArgb) ->
                        val isDarkPreset = idx >= 3
                        val selected = settings.customTheme.backgroundArgb == bgArgb
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(Color(bgArgb))
                                .border(
                                    width = if (selected) 3.dp else 1.5.dp,
                                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                    shape = CircleShape
                                )
                                .clickable {
                                    settingsStore.setCustomTheme(
                                        settings.customTheme.copy(
                                            backgroundArgb = bgArgb,
                                            surfaceArgb = surfArgb,
                                            isDark = isDarkPreset
                                        )
                                    )
                                }
                        )
                    }
                }
            }
        }

        SectionCard(title = stringResource(R.string.personalize_language)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AppLanguage.entries.forEach { lang ->
                    FilterChip(
                        selected = settings.language == lang,
                        onClick = { settingsStore.setLanguage(lang) },
                        label = { Text(lang.nativeLabel) },
                        modifier = Modifier.testTag("lang_chip_${lang.code}")
                    )
                }
            }
        }
    }
}

@Composable
private fun DefaultPenAndPaperSection(
    settings: PersonalizationSettings,
    settingsStore: ScreenInkSettingsStore,
) {
    SectionCard(title = "Default Pen & Paper Templates") {
        Text("Default Pen Type", style = MaterialTheme.typography.labelLarge)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            PenStyle.entries.forEach { style ->
                FilterChip(
                    selected = settings.defaultPenStyle == style,
                    onClick = { settingsStore.setDefaultPenStyle(style) },
                    label = { Text(style.uiLabel) },
                    modifier = Modifier.testTag("default_pen_style_${style.name.lowercase()}")
                )
            }
        }

        Text("Default Pen Color", style = MaterialTheme.typography.labelLarge)
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            InkSwatchPalette.take(8).forEach { swatch ->
                val argb = swatch.toArgb()
                val selected = settings.defaultPenColorArgb == argb
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .clickable { settingsStore.setDefaultPenColorArgb(argb) }
                ) {
                    Box(
                        modifier = Modifier
                            .size(if (selected) 34.dp else 28.dp)
                            .clip(CircleShape)
                            .background(swatch)
                            .border(
                                width = if (selected) 3.dp else 1.dp,
                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
                                shape = CircleShape
                            )
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Default Thickness", style = MaterialTheme.typography.labelLarge)
            Text(
                text = "${settings.defaultPenThickness.roundToInt()} pt",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
        }
        Slider(
            value = settings.defaultPenThickness,
            onValueChange = { settingsStore.setDefaultPenThickness(it) },
            valueRange = 2f..28f,
            modifier = Modifier.testTag("default_pen_thickness_slider")
        )

        Text("Default Whiteboard & Note Paper", style = MaterialTheme.typography.labelLarge)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val templates = listOf(
                CanvasStyle.PAPER to "Blank",
                CanvasStyle.RULED to "Ruled",
                CanvasStyle.DOT_GRID to "Dotted",
                CanvasStyle.DRAFT_GRID to "Grid",
                CanvasStyle.CORNELL to "Cornell",
                CanvasStyle.DARK_BOARD to "Dark"
            )
            templates.forEach { (style, label) ->
                FilterChip(
                    selected = settings.defaultPaperTemplate == style,
                    onClick = { settingsStore.setDefaultPaperTemplate(style) },
                    label = { Text(label) },
                    modifier = Modifier.testTag("default_paper_${style.name.lowercase()}")
                )
            }
        }
    }
}

@Composable
private fun AutosaveAndExportSection(
    settings: PersonalizationSettings,
    settingsStore: ScreenInkSettingsStore,
) {
    SectionCard(title = "Autosave & Export") {
        ToggleSettingRow(
            label = "Autosave active documents & boards",
            checked = settings.autosaveEnabled,
            onCheckedChange = { settingsStore.setAutosaveEnabled(it) }
        )

        Text("Default Export Format", style = MaterialTheme.typography.labelLarge)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("PNG", "PDF").forEach { fmt ->
                FilterChip(
                    selected = settings.exportDefaultFormat == fmt,
                    onClick = { settingsStore.setExportDefaultFormat(fmt) },
                    label = { Text(fmt) },
                    modifier = Modifier.testTag("export_format_${fmt.lowercase()}")
                )
            }
        }

        Text("Export Resolution Scale", style = MaterialTheme.typography.labelLarge)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(1.0f to "1x Standard", 2.0f to "2x High Res", 3.0f to "3x Print").forEach { (scale, label) ->
                FilterChip(
                    selected = kotlin.math.abs(settings.exportScaleMultiplier - scale) < 0.1f,
                    onClick = { settingsStore.setExportScaleMultiplier(scale) },
                    label = { Text(label) }
                )
            }
        }
    }
}

@Composable
private fun BackupAndRecoverySection(
    settings: PersonalizationSettings,
    settingsStore: ScreenInkSettingsStore,
    onReplayOnboarding: () -> Unit,
    onRestoreVersionSnapshot: (DocumentVersionEntity) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val db = remember(context) { PanDrawDatabase.getInstance(context) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var recentVersions by remember { mutableStateOf<List<DocumentVersionEntity>>(emptyList()) }

    LaunchedEffect(Unit) {
        recentVersions = withContext(Dispatchers.IO) {
            db.documentVersionDao().getAllRecent().filter { it.docType == "whiteboard" }.take(5)
        }
    }

    val importBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    BackupManager.importBackupFromUri(context, db, uri)
                }.onSuccess { outcome ->
                    statusMessage = "Restored ${outcome.notebooksRestored} notebooks, ${outcome.drawingsRestored} drawings & boards, and ${outcome.foldersRestored} folders."
                    recentVersions = withContext(Dispatchers.IO) {
                        db.documentVersionDao().getAllRecent().filter { it.docType == "whiteboard" }.take(5)
                    }
                }.onFailure { err ->
                    statusMessage = err.message ?: "Could not import selected backup file."
                }
            }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        SectionCard(title = "Backup & Restore") {
            Text(
                text = "Export a portable .atelier.json archive of all notebooks, drawings, boards, PDFs, and recovery snapshots, or restore an existing backup.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = {
                        scope.launch {
                            runCatching {
                                BackupManager.exportFullBackup(context, db)
                            }.onSuccess { outcome ->
                                statusMessage = if (outcome.savedToDownloads) {
                                    "Saved ${outcome.fileName} (${outcome.totalRecords} records) to Downloads/Atelier."
                                } else {
                                    "Created backup ${outcome.fileName} (${outcome.totalRecords} records)."
                                }
                                runCatching {
                                    val shareUri = FileProvider.getUriForFile(
                                        context,
                                        "${context.packageName}.fileprovider",
                                        outcome.cacheFile
                                    )
                                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "application/json"
                                        putExtra(Intent.EXTRA_STREAM, shareUri)
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    }
                                    context.startActivity(Intent.createChooser(shareIntent, "Share Atelier Backup"))
                                }
                            }.onFailure { err ->
                                statusMessage = err.message ?: "Backup export failed."
                            }
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("settings_export_backup_button")
                ) {
                    Icon(Icons.Default.Backup, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Export Backup")
                }

                OutlinedButton(
                    onClick = { importBackupLauncher.launch(arrayOf("application/json", "*/*")) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("settings_import_backup_button")
                ) {
                    Icon(Icons.Default.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Import Backup")
                }
            }

            if (statusMessage != null) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = statusMessage.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

            Text(
                text = "Scheduled Auto-Backup",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AutoBackupFrequency.entries.forEach { freq ->
                    FilterChip(
                        selected = settings.autoBackupFrequency == freq,
                        onClick = { settingsStore.setAutoBackupFrequency(freq) },
                        label = { Text(freq.label) },
                        modifier = Modifier.testTag("auto_backup_freq_${freq.name.lowercase()}")
                    )
                }
            }
            val lastBackupLabel = remember(settings.lastAutoBackupAt) {
                if (settings.lastAutoBackupAt <= 0L) {
                    "Last auto-backup: Never run"
                } else {
                    "Last auto-backup: ${
                        DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT)
                            .format(Date(settings.lastAutoBackupAt))
                    }"
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = lastBackupLabel,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                TextButton(
                    onClick = {
                        scope.launch {
                            runCatching {
                                BackupManager.runScheduledAutoBackupIfDue(
                                    context = context,
                                    db = db,
                                    settingsStore = settingsStore,
                                    forceNow = true
                                )
                            }.onSuccess { outcome ->
                                if (outcome != null) {
                                    statusMessage = "Auto-backup saved ${outcome.fileName} (${outcome.totalRecords} records)."
                                }
                            }.onFailure { err ->
                                statusMessage = err.message ?: "Auto-backup failed."
                            }
                        }
                    },
                    modifier = Modifier.testTag("settings_run_autobackup_now")
                ) {
                    Text("Run Now")
                }
            }

            OutlinedButton(
                onClick = onReplayOnboarding,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_replay_onboarding_button")
            ) {
                Icon(Icons.Default.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Replay Welcome Setup")
            }
        }

        SectionCard(title = "Document Version Recovery") {
            if (recentVersions.isEmpty()) {
                Text(
                    text = "No recovery snapshots saved yet. Save a recovery snapshot from any Drawing or Whiteboard export menu.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                recentVersions.forEach { version ->
                    val timeStr = remember(version.createdAt) {
                        DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT)
                            .format(Date(version.createdAt))
                    }
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.History,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = version.title,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${version.summary} • $timeStr",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            TextButton(onClick = { onRestoreVersionSnapshot(version) }) {
                                Text("Restore")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StorageAndAppInfoSection(
    storageStats: WorkspaceStorageStats,
) {
    fun fmtBytes(bytes: Long): String {
        val kb = bytes / 1024.0
        val mb = kb / 1024.0
        return when {
            mb >= 1.0 -> String.format("%.2f MB", mb)
            kb >= 1.0 -> String.format("%.0f KB", kb)
            else -> "$bytes B"
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        SectionCard(title = "Storage Information") {
            StorageBreakdownRow("Total Workspace Data", fmtBytes(storageStats.totalBytes), highlight = true)
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.16f))
            StorageBreakdownRow("Imported & Annotated PDFs", fmtBytes(storageStats.pdfsBytes))
            StorageBreakdownRow("Screen & Paper Captures", fmtBytes(storageStats.capturesBytes))
            StorageBreakdownRow("Canvas Images & Thumbnails", fmtBytes(storageStats.canvasAssetsBytes))
            StorageBreakdownRow("Notebooks & Boards Database", fmtBytes(storageStats.databaseBytes))
        }

        SectionCard(title = "App Information") {
            StorageBreakdownRow("Application", "Atelier Digital Workspace")
            StorageBreakdownRow("Version", "v${BuildConfig.VERSION_NAME} (build ${BuildConfig.CI_BUILD_NUMBER})")
            if (BuildConfig.GITHUB_REPO.isNotBlank()) {
                StorageBreakdownRow("GitHub Source", BuildConfig.GITHUB_REPO)
            }
            Text(
                text = "Local-first storage keeps all notebooks, drawings, whiteboards, PDFs, and HTML apps saved reliably on your device.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun GitHubAutoUpdateSection(
    settings: PersonalizationSettings,
    settingsStore: ScreenInkSettingsStore,
    onUpdateAvailable: (GitHubReleaseInfo) -> Unit = {},
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val effectiveDefaultRepo = remember(settings.githubRepoSlug) {
        GitHubUpdateChecker.resolveRepoSlug(settings.githubRepoSlug)
    }
    var repoInput by remember {
        mutableStateOf(settings.githubRepoSlug.ifBlank { BuildConfig.GITHUB_REPO })
    }
    LaunchedEffect(settings.githubRepoSlug) {
        if (repoInput.isBlank() && settings.githubRepoSlug.isNotBlank()) {
            repoInput = settings.githubRepoSlug
        }
    }
    var isChecking by remember { mutableStateOf(false) }
    var checkMessage by remember { mutableStateOf<String?>(null) }
    var foundRelease by remember { mutableStateOf<GitHubReleaseInfo?>(null) }

    SectionCard(title = "GitHub Auto-Update") {
        Text(
            text = "Every push to GitHub builds a new APK release. Keep auto-check enabled to get an instant prompt when a newer build is published.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        @Suppress("DEPRECATION")
        val clipboardManager = LocalClipboardManager.current
        val signingSha1 = remember(context) { getAppSigningSha1(context) }
        StorageBreakdownRow(
            label = "Installed Build",
            value = "v${BuildConfig.VERSION_NAME} (b${BuildConfig.CI_BUILD_NUMBER})",
            highlight = true
        )
        if (BuildConfig.BUILD_COMMIT_SHA.isNotBlank()) {
            StorageBreakdownRow(
                label = "Build Commit",
                value = BuildConfig.BUILD_COMMIT_SHA
            )
        }
        if (signingSha1.isNotBlank()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable {
                        clipboardManager.setText(AnnotatedString(signingSha1))
                        Toast.makeText(context, "Signing SHA-1 copied", Toast.LENGTH_SHORT).show()
                    }
                    .padding(vertical = 4.dp)
                    .testTag("copy_signing_sha1_row"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    StorageBreakdownRow(
                        label = "Signing SHA-1 (tap to copy)",
                        value = signingSha1.take(20) + "…"
                    )
                }
                Icon(
                    imageVector = Icons.Default.ContentCopy,
                    contentDescription = "Copy Signing SHA-1",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
        ToggleSettingRow(
            label = "Auto-check GitHub Releases on launch",
            checked = settings.autoCheckUpdates,
            onCheckedChange = { settingsStore.setAutoCheckUpdates(it) }
        )
        OutlinedTextField(
            value = repoInput,
            onValueChange = {
                repoInput = it
                settingsStore.setGithubRepoSlug(it)
            },
            label = { Text("GitHub Repository (owner/repo)") },
            placeholder = { Text("username/atelier-android") },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("github_repo_input")
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Button(
                onClick = {
                    val slug = GitHubUpdateChecker.resolveRepoSlug(repoInput)
                    if (slug.isBlank()) {
                        checkMessage = "Enter your GitHub owner/repo above to check Releases."
                        return@Button
                    }
                    settingsStore.setGithubRepoSlug(repoInput)
                    isChecking = true
                    checkMessage = null
                    scope.launch {
                        val result = GitHubUpdateChecker.checkForUpdate(slug)
                        isChecking = false
                        settingsStore.setLastUpdateCheckAt(System.currentTimeMillis())
                        when (result) {
                            is com.example.data.UpdateCheckResult.UpdateAvailable -> {
                                foundRelease = result.release
                                checkMessage = "New release found: ${result.release.tagName}"
                                onUpdateAvailable(result.release)
                            }
                            is com.example.data.UpdateCheckResult.UpToDate -> {
                                foundRelease = null
                                checkMessage = if (!result.latestTag.isNullOrBlank()) {
                                    "You are up to date (${result.latestTag})."
                                } else {
                                    "You are up to date."
                                }
                            }
                            is com.example.data.UpdateCheckResult.RepoNotConfigured -> {
                                foundRelease = null
                                checkMessage = "Enter your GitHub owner/repo above to check Releases."
                            }
                            is com.example.data.UpdateCheckResult.Error -> {
                                foundRelease = null
                                checkMessage = result.message
                            }
                        }
                    }
                },
                enabled = !isChecking,
                modifier = Modifier
                    .weight(1f)
                    .testTag("check_github_updates_button")
            ) {
                if (isChecking) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                } else {
                    Icon(Icons.Default.SystemUpdate, contentDescription = null, modifier = Modifier.size(18.dp))
                }
                Spacer(Modifier.width(6.dp))
                Text("Check Now")
            }

            if (foundRelease != null) {
                OutlinedButton(
                    onClick = {
                        val url = foundRelease?.apkDownloadUrl?.ifBlank { foundRelease?.htmlUrl.orEmpty() }.orEmpty()
                        if (url.isNotBlank()) {
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                            }
                        }
                    },
                    modifier = Modifier.testTag("download_github_update_button")
                ) {
                    Text("Download APK")
                }
            }
        }
        if (checkMessage != null) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = checkMessage.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(10.dp)
                )
            }
        } else if (effectiveDefaultRepo.isNotBlank()) {
            Text(
                text = "Watching public releases at $effectiveDefaultRepo/releases",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            Text(
                text = "AI Studio APK builds start with no linked repo — enter your public owner/repo above or install from GitHub Actions once.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Text(
            text = "Updates download via Chrome for Android security. If Android reports a package conflict when updating from an older build, export a backup below, uninstall once, and install the GitHub APK.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

private fun getAppSigningSha1(context: Context): String {
    return runCatching {
        val pm = context.packageManager
        val certs = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            @Suppress("DEPRECATION")
            val info = pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNING_CERTIFICATES)
            val signers = info.signingInfo?.apkContentsSigners
            signers?.firstOrNull()?.toByteArray()
        } else {
            @Suppress("DEPRECATION")
            val info = pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNATURES)
            @Suppress("DEPRECATION")
            info.signatures?.firstOrNull()?.toByteArray()
        } ?: return ""
        val digest = MessageDigest.getInstance("SHA-1").digest(certs)
        digest.joinToString(":") { "%02X".format(it) }
    }.getOrDefault("")
}

@Composable
private fun GeminiAiAppCheckSection() {
    val context = LocalContext.current
    @Suppress("DEPRECATION")
    val clipboardManager = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    var status by remember { mutableStateOf(getAppCheckStatus(context)) }
    var tokenInput by remember(status.deviceDebugToken) { mutableStateOf(status.deviceDebugToken) }
    var diagMessage by remember { mutableStateOf<String?>(null) }
    var isTesting by remember { mutableStateOf(false) }

    SectionCard(title = "Gemini AI App Check") {
        Text(
            text = "For sideloaded debug APKs on a personal phone or tablet, switch on Device Debug Token, copy your tablet's UUID below, and register it under Firebase App Check -> Manage debug tokens.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        StorageBreakdownRow(
            label = "Active Mode",
            value = status.providerLabel,
            highlight = true
        )
        StorageBreakdownRow(
            label = "Firebase Config",
            value = if (status.firebaseInitialized) {
                if (status.hasRecaptchaKey) "Ready (reCAPTCHA Key OK)" else "Ready (No reCAPTCHA Key)"
            } else {
                "Missing google-services.json"
            }
        )
        if (status.projectId.isNotBlank()) {
            StorageBreakdownRow(
                label = "Firebase Project",
                value = status.projectId
            )
        }
        ToggleSettingRow(
            label = "Use Device Debug Token (Phone/Tablet)",
            checked = status.useDeviceDebugToken,
            onCheckedChange = { enabled ->
                status = setUseDeviceDebugTokenMode(context, enabled)
                tokenInput = status.deviceDebugToken
                diagMessage = if (enabled) {
                    "Device Debug Token enabled. Copy the UUID below, add it in Firebase Console -> App Check -> Manage debug tokens, then restart the app."
                } else {
                    "Switched back to automatic reCAPTCHA Enterprise mode. Restart the app to apply cleanly."
                }
            }
        )
        if (status.useDeviceDebugToken || status.deviceDebugToken.isNotBlank()) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Tablet Debug Token UUID",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    SelectionContainer {
                        Text(
                            text = status.deviceDebugToken.ifBlank { "Tap toggle above to generate UUID" },
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
            OutlinedTextField(
                value = tokenInput,
                onValueChange = { tokenInput = it },
                label = { Text("Custom / Saved Debug Token UUID") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("app_check_debug_token_input")
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        val tok = status.deviceDebugToken.ifBlank { tokenInput.trim() }
                        if (tok.isNotBlank()) {
                            clipboardManager.setText(AnnotatedString(tok))
                            Toast.makeText(context, "Debug token copied", Toast.LENGTH_SHORT).show()
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("settings_copy_debug_token_button")
                ) {
                    Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Copy UUID")
                }
                OutlinedButton(
                    onClick = {
                        if (setCustomDeviceDebugToken(context, tokenInput)) {
                            status = setUseDeviceDebugTokenMode(context, true)
                            tokenInput = status.deviceDebugToken
                            diagMessage = "Custom debug token saved. Restart app to apply cleanly."
                        } else {
                            diagMessage = "Enter a valid non-empty UUID token."
                        }
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Save UUID")
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = {
                    isTesting = true
                    diagMessage = null
                    scope.launch {
                        val res = testAppCheckToken(context)
                        isTesting = false
                        diagMessage = res.fold(
                            onSuccess = { tok -> "App Check token obtained (${tok.take(14)}...). Now test Gemini in HTML Studio." },
                            onFailure = { exc -> "App Check token failed: ${exc.localizedMessage}" }
                        )
                    }
                },
                enabled = !isTesting,
                modifier = Modifier
                    .weight(1f)
                    .testTag("test_app_check_button")
            ) {
                if (isTesting) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(6.dp))
                }
                Text("Test App Check")
            }
            if (status.projectId.isNotBlank()) {
                OutlinedButton(
                    onClick = {
                        val url = "https://console.firebase.google.com/project/${status.projectId}/appcheck/apps"
                        runCatching {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                        }
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Firebase Console")
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End
        ) {
            TextButton(
                onClick = {
                    val launchIntent = context.packageManager.getLaunchIntentForPackage(context.packageName)
                    val comp = launchIntent?.component
                    if (comp != null) {
                        context.startActivity(Intent.makeRestartActivityTask(comp))
                    }
                }
            ) {
                Icon(Icons.Default.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Restart App to Apply")
            }
        }
        if (diagMessage != null) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = diagMessage.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(10.dp)
                )
            }
        }
    }
}

@Composable
private fun StorageBreakdownRow(
    label: String,
    value: String,
    highlight: Boolean = false,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = if (highlight) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = if (highlight) FontWeight.Bold else FontWeight.Normal
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = if (highlight) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun SectionCard(
    title: String,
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
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            content()
        }
    }
}

@Composable
private fun ToggleSettingRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier
                .weight(1f)
                .padding(end = 8.dp)
        )
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun FloatingButtonLivePreviewCard(
    settings: PersonalizationSettings,
) {
    var previewDrawMode by remember { mutableStateOf(true) }
    val accentColor = Color(settings.floatingButtonAccentArgb)
    val scale = (settings.floatingButtonSizeDp / 54f).coerceIn(0.82f, 1.38f)
    val buttonAlpha = settings.floatingButtonOpacity.coerceIn(0.35f, 1f)
    val stateColor = if (previewDrawMode) Color(0xFF10B981) else accentColor
    val toolGlyph = if (previewDrawMode) "✎" else "✋"

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("floating_button_live_preview_card")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Preview • ${settings.floatingButtonStyle.displayName}",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${settings.floatingButtonSizeDp}dp • ${(buttonAlpha * 100).roundToInt()}% opacity",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                FilterChip(
                    selected = previewDrawMode,
                    onClick = { previewDrawMode = !previewDrawMode },
                    label = { Text(if (previewDrawMode) "✎ Draw" else "✋ Screen") },
                    modifier = Modifier.testTag("floating_btn_preview_mode_chip")
                )
            }

            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(96.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(
                        Brush.linearGradient(
                            listOf(
                                Color(0xFF0F172A),
                                Color(0xFF1E293B),
                                accentColor.copy(alpha = 0.45f)
                            )
                        )
                    )
                    .clickable { previewDrawMode = !previewDrawMode }
            ) {
                when (settings.floatingButtonStyle) {
                    FloatingButtonStyle.SPLIT_CAPSULE -> {
                        Surface(
                            shape = RoundedCornerShape(28.dp),
                            color = Color(0xFF0F172A).copy(alpha = buttonAlpha),
                            border = BorderStroke(1.5.dp, accentColor.copy(alpha = 0.8f)),
                            modifier = Modifier.height((46f * scale).dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = stateColor,
                                    modifier = Modifier.size((32f * scale).dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(toolGlyph, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                                if (settings.floatingButtonShowLabel) {
                                    Text(
                                        text = if (previewDrawMode) "Draw" else "App",
                                        color = Color.White,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(accentColor)
                                        .border(1.5.dp, Color.White, CircleShape)
                                )
                                Surface(
                                    shape = CircleShape,
                                    color = Color.White.copy(alpha = 0.14f),
                                    modifier = Modifier.size((30f * scale).dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text("⊞", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }

                    FloatingButtonStyle.GLASS_PILL -> {
                        Surface(
                            shape = RoundedCornerShape(26.dp),
                            color = Color(0xFF132238).copy(alpha = (buttonAlpha * 0.88f).coerceIn(0.35f, 0.96f)),
                            border = BorderStroke(1.5.dp, Color.White.copy(alpha = 0.35f)),
                            modifier = Modifier.height((44f * scale).dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(toolGlyph, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                                if (settings.floatingButtonShowLabel) {
                                    Text(
                                        text = if (previewDrawMode) "Hub • Draw" else "Hub • Screen",
                                        color = Color.White,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(accentColor)
                                        .border(1.5.dp, Color.White, CircleShape)
                                )
                            }
                        }
                    }

                    FloatingButtonStyle.ORB_BUBBLE -> {
                        val orbSize = settings.floatingButtonSizeDp.dp
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(orbSize)
                                .alpha(buttonAlpha)
                                .clip(CircleShape)
                                .background(
                                    Brush.radialGradient(
                                        listOf(accentColor, Color(0xFF0F172A))
                                    )
                                )
                                .border(2.5.dp, Color.White.copy(alpha = 0.8f), CircleShape)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size((settings.floatingButtonSizeDp * 0.62f).dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.22f))
                            ) {
                                Text(toolGlyph, color = Color.White, fontSize = (16f * scale).sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    FloatingButtonStyle.NEON_RING -> {
                        val ringSize = settings.floatingButtonSizeDp.dp
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(ringSize)
                                .alpha(buttonAlpha)
                                .clip(CircleShape)
                                .background(Color(0xFF06101D).copy(alpha = 0.88f))
                                .border(3.dp, accentColor, CircleShape)
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(toolGlyph, color = Color.White, fontSize = (15f * scale).sp, fontWeight = FontWeight.Bold)
                                if (settings.floatingButtonShowLabel) {
                                    Text(
                                        text = if (previewDrawMode) "INK" else "APP",
                                        color = Color(0xFFBAE6FD),
                                        fontSize = 8.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }

                    FloatingButtonStyle.EDGE_HANDLE -> {
                        Box(
                            contentAlignment = Alignment.CenterEnd,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(end = 6.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(topStart = 18.dp, bottomStart = 18.dp, topEnd = 6.dp, bottomEnd = 6.dp),
                                color = accentColor.copy(alpha = buttonAlpha),
                                border = BorderStroke(1.5.dp, Color.White.copy(alpha = 0.55f)),
                                modifier = Modifier
                                    .width((36f * scale).dp)
                                    .height((66f * scale).dp)
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center,
                                    modifier = Modifier.padding(4.dp)
                                ) {
                                    Text(toolGlyph, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                                    Text("◀", color = Color.White.copy(alpha = 0.85f), fontSize = 10.sp)
                                }
                            }
                        }
                    }

                    FloatingButtonStyle.MINI_DOCK -> {
                        Surface(
                            shape = RoundedCornerShape(24.dp),
                            color = Color(0xFF0F172A).copy(alpha = buttonAlpha),
                            border = BorderStroke(1.5.dp, accentColor.copy(alpha = 0.7f)),
                            modifier = Modifier.height((44f * scale).dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                listOf(
                                    toolGlyph to stateColor,
                                    "⌫" to Color.White.copy(alpha = 0.14f),
                                    "📸" to Color.White.copy(alpha = 0.14f),
                                    "🎛" to accentColor,
                                    "⊞" to Color.White.copy(alpha = 0.18f),
                                ).forEach { (glyph, bg) ->
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size((32f * scale).dp)
                                            .clip(CircleShape)
                                            .background(bg)
                                    ) {
                                        Text(glyph, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
