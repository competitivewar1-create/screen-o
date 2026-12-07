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
import com.example.model.InputDrawMode
import com.example.model.MascotId
import com.example.model.PersonalizationSettings
import com.example.model.ToolbarDockEdge
import com.example.model.ToolbarItemId
import com.example.model.ToolbarSize
import com.example.ui.components.MascotAvatar
import com.example.ui.components.ThemeModeSegmentedRow

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PersonalizeScreen(
    settings: PersonalizationSettings,
    isPremium: Boolean,
    settingsStore: ScreenInkSettingsStore,
    onSelectTheme: (AppThemeMode) -> Unit,
    onOpenPremium: () -> Unit,
    onReplayOnboarding: () -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)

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
                                label = "Stylus long-press shortcut ring" + if (!isPremium) " (Pro)" else "",
                                checked = settings.penShortcutRingEnabled,
                                onCheckedChange = { enabled ->
                                    if (!isPremium) onOpenPremium() else settingsStore.setPenShortcutRing(enabled)
                                }
                            )
                        }
                    }
                }

                item {
                    SectionCard(title = stringResource(R.string.personalize_toolbar)) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Overlay Button Order", style = MaterialTheme.typography.labelLarge)
                                OutlinedButton(onClick = settingsStore::resetToolbarOrder) {
                                    Icon(Icons.Default.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Reset")
                                }
                            }
                            settings.toolbarOrder.forEachIndexed { index, item ->
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "${index + 1}. ${item.name.lowercase().replaceFirstChar { it.uppercase() }}",
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Medium
                                        )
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
