package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ScreenInkSettingsStore
import com.example.model.AppLanguage
import com.example.model.AppThemeMode
import com.example.model.FloatingButtonStyle
import com.example.model.InputDrawMode
import com.example.model.MascotId
import com.example.model.PersonalizationSettings
import com.example.model.ToolbarDockEdge
import com.example.model.ToolbarItemId
import com.example.model.ToolbarSize
import com.example.ui.components.MascotAvatar
import com.example.ui.components.StylusMenuCustomizerDialog
import com.example.ui.components.ThemeModeSegmentedRow

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Slider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.example.model.HandwritingLanguageOption
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PersonalizeScreen(
    settings: PersonalizationSettings,
    isPremium: Boolean,
    settingsStore: ScreenInkSettingsStore,
    onSelectTheme: (AppThemeMode) -> Unit,
    onOpenPremium: () -> Unit,
    onOpenFutureFeatures: () -> Unit = {},
    onReplayOnboarding: () -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)
    var showStylusMenuCustomizer by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.home_personalize_title), fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.minimumInteractiveComponentSize().testTag("personalize_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        }
    ) { innerPadding ->
        Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 680.dp)
                    .align(Alignment.TopCenter),
                contentPadding = PaddingValues(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    SectionCard(title = stringResource(R.string.theme_label)) {
                        ThemeModeSegmentedRow(
                            themeMode = settings.themeMode,
                            onSelectThemeMode = onSelectTheme
                        )
                        ToggleSettingRow(
                            label = "Custom Theme Creator" + if (!isPremium) " (Pro)" else "",
                            checked = settings.customTheme.enabled,
                            onCheckedChange = { enabled ->
                                if (!isPremium) {
                                    onOpenPremium()
                                } else {
                                    settingsStore.setCustomTheme(settings.customTheme.copy(enabled = enabled))
                                }
                            }
                        )
                        if (settings.customTheme.enabled) {
                            val accentSwatches = listOf(
                                0xFF0B6E7A.toInt(), 0xFF2563EB.toInt(), 0xFF7C3AED.toInt(),
                                0xFFDB2777.toInt(), 0xFFEA580C.toInt(), 0xFF16A34A.toInt()
                            )
                            val bgSwatches = listOf(
                                0xFFEBF4FB.toInt() to 0xFFFFFFFF.toInt(),
                                0xFFFDF2F8.toInt() to 0xFFFFFFFF.toInt(),
                                0xFFF0FDF4.toInt() to 0xFFFFFFFF.toInt(),
                                0xFF0F172A.toInt() to 0xFF1E293B.toInt(),
                                0xFF18181B.toInt() to 0xFF27272A.toInt(),
                            )
                            Text("Accent Primary Color", style = MaterialTheme.typography.labelMedium)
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
                            Text("Canvas & Surface Tone", style = MaterialTheme.typography.labelMedium)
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
                }

                item {
                    SectionCard(title = stringResource(R.string.personalize_language)) {
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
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

                // Any-Language Pen Handwriting Auto-Correct
                item {
                    SectionCard(title = "Pen Auto-Correct (Any Language)") {
                        ToggleSettingRow(
                            label = "Enable Auto-Correct for handwritten pen text by default",
                            checked = settings.autoCorrectHandwriting,
                            onCheckedChange = { settingsStore.setAutoCorrectHandwriting(it) }
                        )
                        Text(
                            text = "Recognition & Spell-Check Language",
                            style = MaterialTheme.typography.labelLarge
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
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

                item {
                    SectionCard(title = stringResource(R.string.personalize_touch_stylus)) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(
                                    selected = settings.inputDrawMode == InputDrawMode.FINGER_AND_PEN,
                                    onClick = { settingsStore.setInputDrawMode(InputDrawMode.FINGER_AND_PEN) },
                                    label = { Text(stringResource(R.string.first_start_finger)) },
                                    modifier = Modifier.testTag("input_finger_pen_chip")
                                )
                                FilterChip(
                                    selected = settings.inputDrawMode == InputDrawMode.PEN_ONLY,
                                    onClick = { settingsStore.setInputDrawMode(InputDrawMode.PEN_ONLY) },
                                    label = { Text(stringResource(R.string.first_start_pen_only)) },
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
                                label = "Finger scrolls while stylus draws" + if (!isPremium) " (Pro)" else "",
                                checked = settings.fingerScrollEnabled,
                                onCheckedChange = { enabled ->
                                    if (!isPremium) onOpenPremium() else settingsStore.setFingerScroll(enabled)
                                }
                            )
                            ToggleSettingRow(
                                label = "Stylus long-press point menu (shows right where pen points)",
                                checked = settings.penShortcutRingEnabled,
                                onCheckedChange = { enabled -> settingsStore.setPenShortcutRing(enabled) }
                            )
                            OutlinedButton(
                                onClick = { showStylusMenuCustomizer = true },
                                modifier = Modifier.fillMaxWidth().testTag("customize_stylus_menu_button")
                            ) {
                                Text("Customize Stylus Point Menu (${settings.stylusQuickMenuActions.size}/18 tools)")
                            }
                        }
                    }
                }

                item {
                    SectionCard(title = "Floating Button Types & Smart Bar") {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Floating Button Type", style = MaterialTheme.typography.labelLarge)
                            Text(
                                text = "Tap floating button to switch Pen / Touch, long-press for quick options",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            FloatingButtonStyle.entries.chunked(2).forEach { pair ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    pair.forEach { style ->
                                        val selected = settings.floatingButtonStyle == style
                                        Surface(
                                            shape = RoundedCornerShape(14.dp),
                                            color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                            border = BorderStroke(
                                                width = if (selected) 2.dp else 1.dp,
                                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
                                            ),
                                            modifier = Modifier
                                                .weight(1f)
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
                                                        maxLines = 1
                                                    )
                                                    Text(
                                                        text = style.subtitle,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        maxLines = 1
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
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Glass Transparency Opacity", style = MaterialTheme.typography.labelLarge)
                                Text(
                                    text = "${(settings.toolbarOpacity * 100f).roundToInt()}%",
                                    style = MaterialTheme.typography.labelMedium,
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
                                label = "All-Visible Pen Box Bar (shows nibs, colors & 0.5/0.7/1.2 dots)",
                                checked = settings.penBoxLayoutEnabled,
                                onCheckedChange = { settingsStore.setPenBoxLayoutEnabled(it) }
                            )
                            ToggleSettingRow(
                                label = "Smart Auto-Fade (dims gently when idle, brightens on touch)",
                                checked = settings.smartAutoFadeToolbar,
                                onCheckedChange = { settingsStore.setSmartAutoFadeToolbar(it) }
                            )
                            ToggleSettingRow(
                                label = "Shrink floating toolbar to 2 tools" + if (!isPremium) " (Pro)" else "",
                                checked = settings.shrinkToolbarToTwoTools,
                                onCheckedChange = { shrink ->
                                    if (!isPremium && shrink) onOpenPremium() else settingsStore.setShrinkToolbarToTwoTools(shrink)
                                }
                            )
                            ToggleSettingRow(
                                label = "Clear screen ink when switching to Use Screen" + if (!isPremium) " (Pro)" else "",
                                checked = settings.clearOnSwitchToHand,
                                onCheckedChange = { clear ->
                                    if (!isPremium && clear) onOpenPremium() else settingsStore.setClearOnSwitchToHand(clear)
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
                            Text("Default Dock Edge", style = MaterialTheme.typography.labelLarge)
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

                            val cap = ToolbarItemId.entries.size
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Overlay Tools (${settings.toolbarOrder.size}/$cap)",
                                    style = MaterialTheme.typography.labelLarge
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    OutlinedButton(onClick = {
                                        settingsStore.enableAllToolbarTools(true)
                                    }) {
                                        Text("All 29")
                                    }
                                    OutlinedButton(onClick = settingsStore::resetToolbarOrder) {
                                        Icon(Icons.Default.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                            Text(
                                text = "Enabled on Floating Bar (tap arrows to reorder)",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            settings.toolbarOrder.forEachIndexed { index, item ->
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 2.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Checkbox(
                                                checked = true,
                                                onCheckedChange = {
                                                    settingsStore.toggleToolbarTool(item, true)
                                                }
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
                                    text = "Available to Add (${disabledTools.size} more)",
                                    style = MaterialTheme.typography.labelLarge
                                )
                                disabledTools.forEach { item ->
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable {
                                                settingsStore.toggleToolbarTool(item, true)
                                            }
                                            .testTag("add_overlay_tool_${item.name.lowercase()}")
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(item.shortLabel, style = MaterialTheme.typography.bodyMedium)
                                            Text(
                                                text = "+ Add",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                item {
                    SectionCard(title = stringResource(R.string.personalize_mascots)) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = "5 free mascots included • 7 extra with ScreenInk Pro",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            MascotId.entries.chunked(3).forEach { rowMascots ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    rowMascots.forEach { mascot ->
                                        val locked = mascot.isPremium && !isPremium
                                        val selected = settings.selectedMascot == mascot
                                        Surface(
                                            shape = RoundedCornerShape(16.dp),
                                            color = if (selected) MaterialTheme.colorScheme.primaryContainer
                                            else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                            border = BorderStroke(
                                                width = if (selected) 2.dp else 1.dp,
                                                color = if (selected) MaterialTheme.colorScheme.primary
                                                else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
                                            ),
                                            modifier = Modifier
                                                .weight(1f)
                                                .clip(RoundedCornerShape(16.dp))
                                                .clickable {
                                                    if (locked) onOpenPremium() else settingsStore.setSelectedMascot(mascot)
                                                }
                                                .testTag("mascot_card_${mascot.name.lowercase()}")
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(10.dp),
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                MascotAvatar(mascot = mascot, size = 48.dp, locked = locked)
                                                Text(
                                                    text = mascot.displayName,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    maxLines = 1
                                                )
                                            }
                                        }
                                    }
                                    repeat(3 - rowMascots.size) { Spacer(Modifier.weight(1f)) }
                                }
                            }
                        }
                    }
                }

                item {
                    OutlinedButton(
                        onClick = onOpenFutureFeatures,
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("personalize_future_hub_button")
                    ) {
                        Text("Search, Backup, Version History & Feature Flags")
                    }
                    Spacer(Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = onReplayOnboarding,
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Replay 5-Screen Onboarding")
                    }
                    Spacer(Modifier.height(20.dp))
                }
            }
        }
    }

    if (showStylusMenuCustomizer) {
        StylusMenuCustomizerDialog(
            activeActions = settings.stylusQuickMenuActions,
            activeColors = settings.stylusQuickMenuColors,
            currentInkColorArgb = settings.stylusQuickMenuColors.firstOrNull() ?: 0xFF0B6E7A.toInt(),
            onToggleAction = settingsStore::toggleStylusQuickMenuAction,
            onMoveAction = settingsStore::moveStylusQuickMenuAction,
            onSaveColors = settingsStore::setStylusQuickMenuColors,
            onResetDefaults = settingsStore::resetStylusQuickMenuDefaults,
            onDismiss = { showStylusMenuCustomizer = false }
        )
    }
}

@Composable
private fun SectionCard(
    title: String,
    content: @Composable () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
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
            modifier = Modifier.weight(1f).padding(end = 8.dp)
        )
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
