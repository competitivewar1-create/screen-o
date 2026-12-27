package com.example.ui.cgl

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.cgl.CglActiveTimerState
import com.example.data.cgl.CglReminderScheduler
import com.example.data.cgl.CglStateSnapshot
import com.example.data.cgl.CglSubject
import com.example.data.cgl.CglTimerMode
import com.example.data.cgl.cglFormatDuration
import com.example.data.cgl.cglFormatMinutes
import com.example.data.cgl.cglOffsetIso
import com.example.data.cgl.cglTodayIso
import com.example.ui.theme.JetBrainsMonoFontFamily
import kotlinx.coroutines.delay

@Composable
fun CglFocusTimerScreen(
    state: CglStateSnapshot,
    onUpdateActiveTimer: (CglActiveTimerState) -> Unit,
    onSaveSession: (subject: CglSubject, chapterName: String, mode: CglTimerMode, durationSec: Int, startedAtMs: Long) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val timer = state.activeTimer
    var elapsedSec by remember(timer.startedAtMs, timer.accumulatedSec, timer.isRunning) {
        mutableIntStateOf(
            if (timer.isRunning && timer.startedAtMs > 0L) {
                timer.accumulatedSec + ((System.currentTimeMillis() - timer.startedAtMs) / 1000L).toInt().coerceAtLeast(0)
            } else timer.accumulatedSec
        )
    }
    var statusNotice by remember { mutableStateOf<String?>(null) }

    // Accurate wall-clock tick loop (survives app minimization cleanly!)
    LaunchedEffect(timer.isRunning, timer.startedAtMs, timer.accumulatedSec, timer.targetDurationSec, timer.mode) {
        while (timer.isRunning && timer.startedAtMs > 0L) {
            val nowElapsed = timer.accumulatedSec + ((System.currentTimeMillis() - timer.startedAtMs) / 1000L).toInt().coerceAtLeast(0)
            elapsedSec = nowElapsed
            if (timer.mode != CglTimerMode.STOPWATCH && nowElapsed >= timer.targetDurationSec) {
                if (!timer.isBreakPhase) {
                    onSaveSession(timer.subject, timer.chapterName, timer.mode, timer.targetDurationSec, timer.startedAtMs)
                    statusNotice = "Focus complete! Time for a ${timer.breakMinutes}-minute break."
                    CglReminderScheduler.showNotification(
                        context,
                        "Focus Session Complete!",
                        "Saved ${timer.targetDurationSec / 60} min of ${timer.subject.shortName}. Take a ${timer.breakMinutes}-minute break.",
                        notifId = 2202,
                    )
                } else {
                    onUpdateActiveTimer(timer.copy(isRunning = false, isBreakPhase = false, accumulatedSec = 0, startedAtMs = 0L))
                    statusNotice = "Break over — ready for the next session!"
                }
                break
            }
            delay(500L)
        }
    }

    val today = remember { cglTodayIso() }
    val weekStart = remember(today) { cglOffsetIso(-6, today) }
    val monthStart = remember(today) { cglOffsetIso(-29, today) }
    val dailyMin = remember(state.focusSessions, today) { state.focusSessions.filter { it.dayIso == today }.sumOf { it.durationSec } / 60 }
    val weeklyMin = remember(state.focusSessions, weekStart) { state.focusSessions.filter { it.dayIso >= weekStart }.sumOf { it.durationSec } / 60 }
    val monthlyMin = remember(state.focusSessions, monthStart) { state.focusSessions.filter { it.dayIso >= monthStart }.sumOf { it.durationSec } / 60 }

    val subjectChapters = remember(state.chapters, timer.subject) {
        state.chapters.filter { it.subject == timer.subject }
    }
    val displaySec = if (timer.mode == CglTimerMode.STOPWATCH) elapsedSec else (timer.targetDurationSec - elapsedSec).coerceAtLeast(0)
    val ringProgress = if (timer.mode == CglTimerMode.STOPWATCH) {
        ((elapsedSec % 3600) / 3600f).coerceIn(0f, 1f)
    } else {
        (elapsedSec.toFloat() / timer.targetDurationSec.coerceAtLeast(1)).coerceIn(0f, 1f)
    }
    val accent = if (timer.isBreakPhase) CglColors.Success else Color(timer.subject.colorHex)

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(CglColors.Bg)
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 48.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = CglColors.Text)
                }
                Column {
                    Text("Focus Timer", color = CglColors.Text, fontSize = 20.sp, fontWeight = FontWeight.Black)
                    Text("Runs accurately even when minimized", color = CglColors.TextMuted, fontSize = 12.sp)
                }
            }
        }

        // Mode Switcher
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CglTimerMode.entries.forEach { m ->
                    CglChip(
                        label = m.label,
                        selected = timer.mode == m,
                        accent = accent,
                        onClick = {
                            if (!timer.isRunning) {
                                val target = when (m) {
                                    CglTimerMode.POMODORO -> 25 * 60
                                    CglTimerMode.CUSTOM -> timer.targetDurationSec.coerceAtLeast(5 * 60)
                                    CglTimerMode.STOPWATCH -> 60 * 60
                                }
                                onUpdateActiveTimer(timer.copy(mode = m, targetDurationSec = target, accumulatedSec = 0, isBreakPhase = false))
                                elapsedSec = 0
                            }
                        },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        if (statusNotice != null) {
            item {
                CglGlassCard(accent = CglColors.Success, contentPadding = 12.dp, onClick = { statusNotice = null }) {
                    Text(statusNotice!!, color = CglColors.Text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        // Giant Circular Focus Gauge
        item {
            CglGlassCard(accent = accent, highlighted = true, contentPadding = 24.dp) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    CglBadge(
                        if (timer.isBreakPhase) "Break Phase" else "${timer.subject.shortName} · ${timer.mode.label}",
                        accent,
                    )
                    CglRingGauge(
                        progress = ringProgress,
                        color = accent,
                        size = 210.dp,
                        strokeWidth = 12.dp,
                        centerLabel = cglFormatDuration(displaySec),
                        centerSub = if (timer.isRunning) "Focusing…" else "Paused",
                    )
                    if (timer.chapterName.isNotBlank()) {
                        Text(timer.chapterName, color = CglColors.TextMuted, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            shape = CircleShape,
                            color = CglColors.SurfaceElevated,
                            modifier = Modifier.size(52.dp).clip(CircleShape),
                            onClick = {
                                onUpdateActiveTimer(timer.copy(isRunning = false, accumulatedSec = 0, startedAtMs = 0L, isBreakPhase = false))
                                elapsedSec = 0
                            },
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Rounded.Refresh, contentDescription = "Reset", tint = CglColors.Text)
                            }
                        }
                        Button(
                            onClick = {
                                if (timer.isRunning) {
                                    onUpdateActiveTimer(timer.copy(isRunning = false, accumulatedSec = elapsedSec, startedAtMs = 0L))
                                } else {
                                    onUpdateActiveTimer(timer.copy(isRunning = true, startedAtMs = System.currentTimeMillis()))
                                }
                            },
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color.White),
                            modifier = Modifier.size(72.dp).testTag("focus_play_pause_btn"),
                        ) {
                            Icon(
                                imageVector = if (timer.isRunning) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = if (timer.isRunning) "Pause" else "Start",
                                modifier = Modifier.size(34.dp),
                            )
                        }
                        Surface(
                            shape = CircleShape,
                            color = CglColors.SurfaceElevated,
                            modifier = Modifier.size(52.dp).clip(CircleShape),
                            onClick = {
                                if (elapsedSec >= 15) {
                                    onSaveSession(timer.subject, timer.chapterName, timer.mode, elapsedSec, timer.startedAtMs)
                                    elapsedSec = 0
                                    statusNotice = "Session saved to history & Room DB!"
                                }
                            },
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Rounded.Save, contentDescription = "Save Session", tint = CglColors.Success)
                            }
                        }
                    }
                    if (!timer.isRunning && timer.mode != CglTimerMode.STOPWATCH) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                "Duration: ${timer.targetDurationSec / 60} min  •  Break: ${timer.breakMinutes} min",
                                color = CglColors.TextMuted,
                                fontSize = 12.sp,
                                fontFamily = JetBrainsMonoFontFamily,
                            )
                            Slider(
                                value = (timer.targetDurationSec / 60f).coerceIn(5f, 120f),
                                onValueChange = { m -> onUpdateActiveTimer(timer.copy(targetDurationSec = m.toInt() * 60, accumulatedSec = 0)) },
                                valueRange = 5f..120f,
                            )
                        }
                    }
                }
            }
        }

        // Subject & Chapter Selectors
        item {
            CglSectionHeader("Subject & Chapter")
            Spacer(Modifier.height(4.dp))
            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CglSubject.entries.forEach { s ->
                    CglChip(
                        s.shortName,
                        selected = timer.subject == s,
                        accent = Color(s.colorHex),
                        onClick = { onUpdateActiveTimer(timer.copy(subject = s, chapterName = "")) },
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                subjectChapters.take(10).forEach { ch ->
                    CglChip(
                        ch.name,
                        selected = timer.chapterName == ch.name,
                        accent = accent,
                        onClick = { onUpdateActiveTimer(timer.copy(chapterName = ch.name)) },
                    )
                }
            }
        }

        // Daily / Weekly / Monthly Summary
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                CglMetricTile("Today", cglFormatMinutes(dailyMin), "focus", CglColors.Primary, modifier = Modifier.weight(1f))
                CglMetricTile("Weekly", cglFormatMinutes(weeklyMin), "7 days", CglColors.Secondary, modifier = Modifier.weight(1f))
                CglMetricTile("Monthly", cglFormatMinutes(monthlyMin), "30 days", CglColors.Success, modifier = Modifier.weight(1f))
            }
        }

        // Session History
        item {
            CglSectionHeader("Recent Sessions (${state.focusSessions.size})")
        }
        if (state.focusSessions.isEmpty()) {
            item {
                CglGlassCard {
                    CglEmptyState("No focus sessions logged", "Start a timer and save it to track daily, weekly, and monthly hours.")
                }
            }
        } else {
            items(state.focusSessions.take(15), key = { it.id }) { s ->
                CglGlassCard(accent = Color(s.subject.colorHex), contentPadding = 12.dp) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${s.subject.shortName}${if (s.chapterName.isNotBlank()) " · ${s.chapterName}" else ""}", color = CglColors.Text, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold)
                            Text("${s.dayIso} · ${s.mode.label}", color = CglColors.TextMuted, fontSize = 11.5.sp)
                        }
                        CglBadge(cglFormatMinutes((s.durationSec / 60).coerceAtLeast(1)), Color(s.subject.colorHex))
                    }
                }
            }
        }
    }
}
