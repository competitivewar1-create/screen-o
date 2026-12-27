package com.example.ui.cgl

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.cgl.CglPlannerSettings
import com.example.data.cgl.CglReminderScheduler
import com.example.data.cgl.CglStateSnapshot
import com.example.data.cgl.CglSubject
import com.example.data.cgl.cglFormatMinutes

@Composable
fun CglProfileScreen(
    state: CglStateSnapshot,
    streakDays: Int,
    lastCloudSyncAt: Long,
    onOpenAnalytics: () -> Unit,
    onOpenTimer: () -> Unit,
    onOpenVocab: () -> Unit,
    onOpenBacklog: () -> Unit,
    onOpenAchievements: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenThemeStudio: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenSavedMistakes: () -> Unit,
    onOpenMoreHub: () -> Unit,
    onOpenPdfLibrary: () -> Unit,
    onOpenCloudSyncSettings: () -> Unit,
    onToggleTheme: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val totalFocusMin = remember(state.focusSessions) { state.focusSessions.sumOf { it.durationSec } / 60 }
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(CglColors.Bg)
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            CglGlassCard(accent = CglColors.Primary, highlighted = true, contentPadding = 18.dp) {
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    CglRingGauge(
                        progress = state.levelProgress,
                        color = CglColors.Primary,
                        size = 70.dp,
                        strokeWidth = 7.dp,
                        centerLabel = "L${state.level}",
                        centerSub = "level",
                    )
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(state.settings.userName, color = CglColors.Text, fontSize = 20.sp, fontWeight = FontWeight.Black)
                        Text("${state.xpTotal} XP · ${streakDays}d Streak · ${cglFormatMinutes(totalFocusMin)}", color = CglColors.TextMuted, fontSize = 12.5.sp)
                        if (state.settings.examDateIso.isNotBlank()) {
                            CglBadge("Exam: ${state.settings.examDateIso}", CglColors.Secondary)
                        }
                    }
                }
            }
        }

        item {
            CglSectionHeader("Study Hubs")
        }
        item { ProfileNavCard("Theme Studio (10 Themes)", "Presets, Dark/Light & custom accent colors", Icons.Rounded.Palette, CglColors.Primary, onOpenThemeStudio) }
        item { ProfileNavCard("Subject Analytics", "Charts, weak topics & accuracy", Icons.Rounded.BarChart, CglColors.Secondary, onOpenAnalytics) }
        item { ProfileNavCard("Question Search", "Search entire preserved question bank", Icons.Rounded.Search, CglColors.Primary, onOpenSearch) }
        item { ProfileNavCard("Saved & Mistakes", "Bookmarked questions & past errors", Icons.Rounded.Bookmark, CglColors.Warning, onOpenSavedMistakes) }
        item { ProfileNavCard("Full Progress & More Hub", "Legacy tools, stats, map & study plan", Icons.Rounded.Dashboard, CglColors.Secondary, onOpenMoreHub) }
        item { ProfileNavCard("Focus Timer", "Pomodoro, Stopwatch & history", Icons.Rounded.Timer, CglColors.Primary, onOpenTimer) }
        item { ProfileNavCard("Revision Center", "Wrong, Bookmarks & 1/3/7/15/30d SRS", Icons.Rounded.MenuBook, CglColors.Success, onOpenVocab) }
        item { ProfileNavCard("Backlog Manager", "${state.pendingBacklog.size} pending tasks carried forward", Icons.Rounded.History, CglColors.Danger, onOpenBacklog) }
        item { ProfileNavCard("Achievements & XP", "Badges, milestones & streak", Icons.Rounded.EmojiEvents, CglColors.Warning, onOpenAchievements) }
        item { ProfileNavCard("PDF Studio & Notes", "Annotated PDFs & study library", Icons.Rounded.PictureAsPdf, CglColors.Secondary, onOpenPdfLibrary) }

        item { CglSectionHeader("Account & System") }
        item {
            ProfileNavCard(
                "Firebase Cloud Sync",
                if (lastCloudSyncAt > 0L) "Connected & syncing" else "Sign in / restore cloud backup",
                Icons.Rounded.CloudDone,
                CglColors.Success,
                onOpenCloudSyncSettings,
            )
        }
        item { ProfileNavCard("NTPC Planner Settings", "Theme, targets, reminders & JSON backup", Icons.Rounded.Settings, CglColors.Primary, onOpenSettings) }
        item {
            CglGlassCard(contentPadding = 14.dp) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Dark Mode", color = CglColors.Text, fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold)
                    Switch(checked = state.settings.isDarkTheme, onCheckedChange = { onToggleTheme() })
                }
            }
        }
    }
}

@Composable
private fun ProfileNavCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    onClick: () -> Unit,
) {
    CglGlassCard(accent = accent, contentPadding = 14.dp, onClick = onClick) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(icon, contentDescription = null, tint = accent)
            Column(modifier = Modifier.weight(1f)) {
                Text(title, color = CglColors.Text, fontSize = 14.5.sp, fontWeight = FontWeight.Bold)
                Text(subtitle, color = CglColors.TextMuted, fontSize = 12.sp)
            }
        }
    }
}

@Composable
fun CglSettingsScreen(
    settings: CglPlannerSettings,
    onUpdateSettings: (CglPlannerSettings) -> Unit,
    onOpenThemeStudio: () -> Unit,
    onExportBackup: () -> String,
    onImportBackup: (String) -> Result<Unit>,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var name by remember(settings.userName) { mutableStateOf(settings.userName) }
    var examDate by remember(settings.examDateIso) { mutableStateOf(settings.examDateIso) }
    var dailyHours by remember(settings.dailyStudyHours) { mutableFloatStateOf(settings.dailyStudyHours) }
    var notifEnabled by remember(settings.notificationsEnabled) { mutableStateOf(settings.notificationsEnabled) }
    var backupDialogText by remember { mutableStateOf<String?>(null) }
    var importDialogOpen by remember { mutableStateOf(false) }
    var feedback by remember { mutableStateOf<String?>(null) }

    val notifPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            notifEnabled = true
            CglReminderScheduler.scheduleDailyReminder(context, true, settings.reminderHour, settings.reminderMinute)
            onUpdateSettings(settings.copy(notificationsEnabled = true))
            feedback = "Daily reminders enabled!"
        } else {
            feedback = "Notification permission denied — enable it in Android Settings."
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(CglColors.Bg)
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 48.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = CglColors.Text)
                }
                Text("NTPC Settings & Backup", color = CglColors.Text, fontSize = 20.sp, fontWeight = FontWeight.Black)
            }
        }

        if (feedback != null) {
            item {
                CglGlassCard(accent = CglColors.Success, contentPadding = 12.dp, onClick = { feedback = null }) {
                    Text(feedback!!, color = CglColors.Text, fontSize = 12.5.sp)
                }
            }
        }

        item {
            CglGlassCard(contentPadding = 16.dp) {
                CglSectionHeader("Profile & Target")
                OutlinedTextField(name, { name = it }, label = { Text("Display Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(examDate, { examDate = it }, label = { Text("RRB NTPC Exam Date (YYYY-MM-DD)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Text("Daily Study Target: ${"%.1f".format(dailyHours)} hours", color = CglColors.Text, fontSize = 13.sp)
                Slider(value = dailyHours, onValueChange = { dailyHours = it }, valueRange = 2f..12f, steps = 19)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Dark Mode", color = CglColors.Text, fontSize = 14.sp)
                    Switch(checked = settings.isDarkTheme, onCheckedChange = { onUpdateSettings(settings.copy(isDarkTheme = it)) })
                }
                val activePresetName = CglThemePresets.firstOrNull { it.id == settings.themePresetId }?.name ?: "Dark Academia"
                CglChip(
                    label = "Theme Studio · $activePresetName",
                    selected = true,
                    accent = CglColors.Secondary,
                    icon = Icons.Rounded.Palette,
                    onClick = onOpenThemeStudio,
                )
                CglChip("Save Profile & Targets", selected = true, onClick = {
                    onUpdateSettings(settings.copy(userName = name.ifBlank { "Aspirant" }, examDateIso = examDate.trim(), dailyStudyHours = dailyHours))
                    feedback = "Profile & targets saved."
                })
            }
        }

        item {
            CglGlassCard(contentPadding = 16.dp) {
                CglSectionHeader("Subject Priorities")
                CglSubject.entries.forEach { subj ->
                    val cur = settings.subjectPriorities[subj] ?: 3
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(subj.shortName, color = CglColors.Text, fontSize = 13.5.sp, fontWeight = FontWeight.Medium)
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            (1..5).forEach { p ->
                                CglChip("$p", selected = cur == p, accent = Color(subj.colorHex), onClick = {
                                    val next = settings.subjectPriorities.toMutableMap().apply { put(subj, p) }
                                    onUpdateSettings(settings.copy(subjectPriorities = next))
                                })
                            }
                        }
                    }
                }
            }
        }

        item {
            CglGlassCard(contentPadding = 16.dp) {
                CglSectionHeader("Daily Reminders")
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Study, Backlog & Mock Alerts", color = CglColors.Text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        Text("Scheduled at %02d:%02d daily".format(settings.reminderHour, settings.reminderMinute), color = CglColors.TextMuted, fontSize = 12.sp)
                    }
                    Switch(
                        checked = notifEnabled,
                        onCheckedChange = { wantOn ->
                            if (wantOn && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !CglReminderScheduler.hasNotificationPermission(context)) {
                                notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                notifEnabled = wantOn
                                CglReminderScheduler.scheduleDailyReminder(context, wantOn, settings.reminderHour, settings.reminderMinute)
                                onUpdateSettings(settings.copy(notificationsEnabled = wantOn))
                                feedback = if (wantOn) "Reminders enabled." else "Reminders disabled."
                            }
                        },
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(6, 7, 9, 18, 20).forEach { h ->
                        CglChip("${h}:00", selected = settings.reminderHour == h, onClick = {
                            val next = settings.copy(reminderHour = h, reminderMinute = 0)
                            onUpdateSettings(next)
                            if (notifEnabled) CglReminderScheduler.scheduleDailyReminder(context, true, h, 0)
                        })
                    }
                }
            }
        }

        item {
            CglGlassCard(contentPadding = 16.dp) {
                CglSectionHeader("Data Backup (JSON)")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CglChip("Export JSON", selected = true, accent = CglColors.Secondary, onClick = { backupDialogText = onExportBackup() }, modifier = Modifier.weight(1f))
                    CglChip("Restore JSON", accent = CglColors.Primary, onClick = { importDialogOpen = true }, modifier = Modifier.weight(1f))
                }
            }
        }
    }

    if (backupDialogText != null) {
        AlertDialog(
            onDismissRequest = { backupDialogText = null },
            containerColor = CglColors.Surface,
            title = { Text("Backup JSON Snapshot", color = CglColors.Text, fontWeight = FontWeight.Bold) },
            text = { OutlinedTextField(backupDialogText!!, {}, readOnly = true, maxLines = 10, modifier = Modifier.fillMaxWidth()) },
            confirmButton = { TextButton(onClick = { backupDialogText = null }) { Text("Close", color = CglColors.Primary) } },
        )
    }

    if (importDialogOpen) {
        var raw by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { importDialogOpen = false },
            containerColor = CglColors.Surface,
            title = { Text("Restore Backup JSON", color = CglColors.Text, fontWeight = FontWeight.Bold) },
            text = { OutlinedTextField(raw, { raw = it }, label = { Text("Paste exported JSON") }, minLines = 5, modifier = Modifier.fillMaxWidth()) },
            confirmButton = {
                TextButton(onClick = {
                    val res = onImportBackup(raw)
                    feedback = res.fold(onSuccess = { "Backup restored successfully." }, onFailure = { "Restore failed: ${it.message}" })
                    importDialogOpen = false
                }) { Text("Restore", color = CglColors.Primary, fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { importDialogOpen = false }) { Text("Cancel", color = CglColors.TextMuted) } },
        )
    }
}
