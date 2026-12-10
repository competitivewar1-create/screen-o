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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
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
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Stroke Stabilizer (Smoothing)", style = MaterialTheme.typography.labelLarge)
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
                            Text("1-Tap Workspace Mode", style = MaterialTheme.typography.labelLarge)
                            Row(
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                com.example.model.WorkspaceProfile.entries.forEach { profile ->
                                    FilterChip(
                                        selected = settings.workspaceProfile == profile,
                                        onClick = { settingsStore.applyWorkspaceProfile(profile) },
                                        label = { Text("${profile.glyph} ${profile.title}") },
                                        modifier = Modifier.testTag("personalize_profile_${profile.name.lowercase()}")
                                    )
                                }
                            }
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
                    SectionCard(title = "Floating Button Studio & Smart Bar") {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            FloatingButtonLivePreviewCard(settings = settings)

                            Text("Floating Button Type", style = MaterialTheme.typography.labelLarge)
                            Text(
                                text = "Tap floating button for All-In-One Hub, long-press to customize, double-tap to switch Draw / Screen",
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
                                Text("Floating Button Size", style = MaterialTheme.typography.labelLarge)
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
                                Text("Floating Button Opacity", style = MaterialTheme.typography.labelLarge)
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

                            Text("Floating Button Accent Color", style = MaterialTheme.typography.labelLarge)
                            val floatingAccents = listOf(
                                0xFF0B6E7A.toInt(),
                                0xFF2563EB.toInt(),
                                0xFF7C3AED.toInt(),
                                0xFFEC4899.toInt(),
                                0xFFFF5A36.toInt(),
                                0xFF059669.toInt(),
                                0xFFF59E0B.toInt(),
                                0xFF0F172A.toInt(),
                            )
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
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
                                label = "Show Floating Button labels & Draw/Screen badge",
                                checked = settings.floatingButtonShowLabel,
                                onCheckedChange = { settingsStore.setFloatingButtonShowLabel(it) }
                            )
                            ToggleSettingRow(
                                label = "Snap Floating Button cleanly to screen edge after drag",
                                checked = settings.floatingButtonEdgeSnap,
                                onCheckedChange = { settingsStore.setFloatingButtonEdgeSnap(it) }
                            )
                            ToggleSettingRow(
                                label = "Double-tap Floating Button to toggle Draw ↔ Screen",
                                checked = settings.floatingButtonDoubleTapToggle,
                                onCheckedChange = { settingsStore.setFloatingButtonDoubleTapToggle(it) }
                            )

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
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("floating_button_live_preview_card")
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
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Live Overlay Preview • ${settings.floatingButtonStyle.displayName}",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${settings.floatingButtonSizeDp}dp • ${(buttonAlpha * 100).roundToInt()}% opacity • Tap preview to test mode",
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
                    .height(104.dp)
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
                            modifier = Modifier.fillMaxWidth().padding(end = 6.dp)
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
