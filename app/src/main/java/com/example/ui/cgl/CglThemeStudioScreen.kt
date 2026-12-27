package com.example.ui.cgl

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.cgl.CglPlannerSettings

@Composable
fun CglThemeStudioScreen(
    settings: CglPlannerSettings,
    onUpdateSettings: (CglPlannerSettings) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val activePreset = CglThemePresets.firstOrNull { it.id == settings.themePresetId }
        ?: CglThemePresets.first()
    val presetPairs = CglThemePresets.chunked(2)
    val accentRows = CglAccentSwatches.chunked(3)

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(CglColors.Bg)
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 48.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("theme_studio_back_btn")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = CglColors.Text)
                    }
                    Column {
                        Text("Theme Studio", color = CglColors.Text, fontSize = 20.sp, fontWeight = FontWeight.Black)
                        Text("Applies across all screens & quizzes", color = CglColors.TextMuted, fontSize = 12.sp)
                    }
                }
                IconButton(
                    onClick = {
                        onUpdateSettings(
                            settings.copy(
                                themePresetId = "dark_academia",
                                isDarkTheme = true,
                                customAccentHex = 0L,
                            )
                        )
                    },
                    modifier = Modifier.testTag("theme_studio_reset_btn"),
                ) {
                    Icon(Icons.Rounded.RestartAlt, contentDescription = "Reset Theme", tint = CglColors.TextMuted)
                }
            }
        }

        // Live Preview Card
        item {
            CglGlassCard(accent = CglColors.Primary, highlighted = true, contentPadding = 16.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text("LIVE PREVIEW", color = CglColors.Primary, fontSize = 10.5.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 0.8.sp)
                        Text(activePreset.name, color = CglColors.Text, fontSize = 18.sp, fontWeight = FontWeight.Black)
                        Text(
                            "${if (settings.isDarkTheme) "Dark" else "Light"} Mode · ${activePreset.tagline}",
                            color = CglColors.TextMuted,
                            fontSize = 12.sp,
                        )
                    }
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(CglColors.Primary.copy(alpha = 0.18f))
                            .border(1.dp, CglColors.Primary.copy(alpha = 0.45f), CircleShape),
                    ) {
                        Icon(Icons.Rounded.Palette, contentDescription = null, tint = CglColors.Primary, modifier = Modifier.size(22.dp))
                    }
                }
                CglLinearMeter(progress = 0.72f, color = CglColors.Primary, height = 7.dp)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CglBadge("Primary", CglColors.Primary)
                    CglBadge("Secondary", CglColors.Secondary)
                    CglBadge("Success", CglColors.Success)
                    CglBadge("Alert", CglColors.Warning)
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CglChip("Active Pill", selected = true, onClick = {}, modifier = Modifier.weight(1f))
                    CglChip("Surface Pill", selected = false, onClick = {}, modifier = Modifier.weight(1f))
                }
            }
        }

        // Dark / Light Mode Toggle
        item {
            CglGlassCard(contentPadding = 14.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f)) {
                        Icon(
                            imageVector = if (settings.isDarkTheme) Icons.Rounded.DarkMode else Icons.Rounded.LightMode,
                            contentDescription = null,
                            tint = if (settings.isDarkTheme) CglColors.Primary else CglColors.Warning,
                        )
                        Column {
                            Text(
                                text = if (settings.isDarkTheme) "Dark Mode" else "Light Mode",
                                color = CglColors.Text,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                            )
                            Text("Comfortable reading polarity for every theme", color = CglColors.TextMuted, fontSize = 11.5.sp)
                        }
                    }
                    Switch(
                        checked = settings.isDarkTheme,
                        onCheckedChange = { onUpdateSettings(settings.copy(isDarkTheme = it)) },
                        modifier = Modifier.testTag("theme_studio_dark_switch"),
                    )
                }
            }
        }

        // 10 Theme Presets Grid
        item {
            CglSectionHeader("10 Crafted Themes")
        }
        presetPairs.forEach { pair ->
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    pair.forEach { preset ->
                        val isSelected = preset.id == activePreset.id
                        val bgPreview = Color(if (settings.isDarkTheme) preset.darkBg else preset.lightBg)
                        val surfacePreview = Color(if (settings.isDarkTheme) preset.darkSurface else preset.lightSurface)
                        val borderPreview = Color(if (settings.isDarkTheme) preset.darkBorder else preset.lightBorder)
                        val primaryPreview = Color(if (settings.isDarkTheme) preset.primaryDark else preset.primaryLight)
                        val secondaryPreview = Color(preset.secondary)

                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = CglColors.Surface,
                            border = BorderStroke(
                                width = if (isSelected) 2.dp else 1.dp,
                                color = if (isSelected) CglColors.Primary else CglColors.Border,
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(16.dp))
                                .clickable { onUpdateSettings(settings.copy(themePresetId = preset.id)) }
                                .testTag("theme_preset_${preset.id}"),
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                // Mini palette swatch strip
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(28.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(bgPreview)
                                        .border(1.dp, borderPreview, RoundedCornerShape(8.dp))
                                        .padding(horizontal = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                ) {
                                    Box(modifier = Modifier.size(16.dp).clip(CircleShape).background(surfacePreview).border(0.8.dp, borderPreview, CircleShape))
                                    Box(modifier = Modifier.size(16.dp).clip(CircleShape).background(primaryPreview))
                                    Box(modifier = Modifier.size(16.dp).clip(CircleShape).background(secondaryPreview))
                                    Spacer(Modifier.weight(1f))
                                    if (isSelected) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier.size(18.dp).clip(CircleShape).background(CglColors.Primary),
                                        ) {
                                            Icon(Icons.Rounded.Check, contentDescription = "Selected", tint = Color.White, modifier = Modifier.size(12.dp))
                                        }
                                    }
                                }
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = preset.name,
                                        color = CglColors.Text,
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = preset.tagline,
                                        color = if (isSelected) CglColors.Primary else CglColors.TextMuted,
                                        fontSize = 11.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Custom Accent Overrides
        item {
            CglSectionHeader("Custom Accent Color")
            Text(
                "Override the primary accent of any theme across buttons, rings, tabs & quizzes.",
                color = CglColors.TextMuted,
                fontSize = 12.sp,
            )
        }
        accentRows.forEach { rowItems ->
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    rowItems.forEach { (label, hex) ->
                        val isSelected = settings.customAccentHex == hex
                        val swatchColor = if (hex == 0L) {
                            Color(if (settings.isDarkTheme) activePreset.primaryDark else activePreset.primaryLight)
                        } else Color(hex)

                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (isSelected) swatchColor.copy(alpha = 0.16f) else CglColors.Surface,
                            border = BorderStroke(
                                width = if (isSelected) 1.6.dp else 1.dp,
                                color = if (isSelected) swatchColor else CglColors.Border,
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { onUpdateSettings(settings.copy(customAccentHex = hex)) }
                                .testTag("theme_accent_${label.lowercase()}"),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(7.dp),
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(18.dp)
                                        .clip(CircleShape)
                                        .background(swatchColor),
                                ) {
                                    if (isSelected) {
                                        Icon(Icons.Rounded.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(12.dp))
                                    }
                                }
                                Text(
                                    text = label,
                                    color = CglColors.Text,
                                    fontSize = 12.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }

        item {
            Spacer(Modifier.height(4.dp))
            CglGlassCard(
                accent = CglColors.Secondary,
                contentPadding = 14.dp,
                onClick = {
                    onUpdateSettings(
                        settings.copy(
                            themePresetId = "dark_academia",
                            isDarkTheme = true,
                            customAccentHex = 0L,
                        )
                    )
                },
                modifier = Modifier.testTag("theme_studio_reset_card"),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    Icon(Icons.Rounded.RestartAlt, contentDescription = null, tint = CglColors.Secondary, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.size(8.dp))
                    Text("Reset to Default (Dark Academia)", color = CglColors.Text, fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
