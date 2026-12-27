package com.example.ui.cgl

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.cgl.CglStateSnapshot
import com.example.data.cgl.CglTaskStatus
import com.example.data.cgl.cglDayOfWeek
import com.example.data.cgl.cglFormatMinutes
import com.example.data.cgl.cglOffsetIso
import com.example.data.cgl.cglShortDateLabel
import com.example.data.cgl.cglShortWeekday
import com.example.data.cgl.cglTodayIso
import com.example.viewmodel.SscTutorUiState
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@Composable
fun CglHomeDashboardScreen(
    state: CglStateSnapshot,
    sscState: SscTutorUiState,
    streakDays: Int,
    onToggleTheme: () -> Unit,
    onToggleTaskDone: (String) -> Unit,
    onOpenTimer: () -> Unit,
    onOpenPlanner: () -> Unit,
    onOpenBacklog: () -> Unit,
    onOpenVocab: () -> Unit,
    onOpenAnalytics: () -> Unit,
    onOpenMockTests: () -> Unit,
    onOpenSafarQuiz: () -> Unit,
    onOpenMindMap: () -> Unit,
    onOpenAiTutor: () -> Unit,
    onOpenSearch: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val today = remember { cglTodayIso() }
    val dateLabel = remember { SimpleDateFormat("EEEE, dd MMM", Locale.getDefault()).format(Date()) }
    val greeting = remember {
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        when {
            hour < 12 -> "Good Morning"
            hour < 17 -> "Good Afternoon"
            else -> "Good Evening"
        }
    }

    val todayTasks = remember(state.tasks, today) {
        state.tasks.filter { it.dateIso == today }.sortedByDescending { it.priority }
    }
    val doneTodayCount = todayTasks.count { it.status == CglTaskStatus.DONE }
    val completionPct = if (todayTasks.isNotEmpty()) ((doneTodayCount * 100f) / todayTasks.size).toInt() else 0

    val todayFocusMin = remember(state.focusSessions, today) {
        state.focusSessions.filter { it.dayIso == today }.sumOf { it.durationSec } / 60
    }
    val totalFocusMin = remember(state.focusSessions) {
        state.focusSessions.sumOf { it.durationSec } / 60
    }
    val targetMin = (state.settings.dailyStudyHours * 60).toInt().coerceAtLeast(60)
    val targetFrac = (todayFocusMin.toFloat() / targetMin).coerceIn(0f, 1f)

    val weekDays = remember(state.focusSessions, today) {
        (6 downTo 0).map { back ->
            val iso = cglOffsetIso(-back, today)
            val mins = state.focusSessions.filter { it.dayIso == iso }.sumOf { it.durationSec } / 60f
            cglShortWeekday(iso).take(3) to mins
        }
    }

    val bankReport = remember(sscState.bank, sscState.progress) {
        com.example.data.cgl.NtpcWeaknessAnalyzer.analyze(sscState.bank, sscState.progress)
    }
    val weakChapters = remember(state.chapters) { state.chapters.filter { it.isWeak }.take(4) }
    val backlogTasks = state.pendingBacklog
    val dueVocabCount = remember(state.vocabEntries, today, bankReport.dueSrsQids.size) {
        state.vocabEntries.count { it.nextReviewIso <= today } + bankReport.dueSrsQids.size
    }

    val nextMockDate = remember(state.settings.mockTestDayOfWeek, today) {
        (0..6).map { cglOffsetIso(it, today) }
            .firstOrNull { cglDayOfWeek(it) == state.settings.mockTestDayOfWeek }
            ?: cglOffsetIso(6, today)
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(CglColors.Bg)
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Header: Greeting + Date + Theme & Timer shortcuts
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "$greeting, ${state.settings.userName}",
                        color = CglColors.Text,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Black,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(text = dateLabel, color = CglColors.TextMuted, fontSize = 13.sp)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    IconButton(onClick = onToggleTheme, modifier = Modifier.testTag("home_theme_toggle")) {
                        Icon(
                            imageVector = if (CglColors.current.isDark) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                            contentDescription = "Switch Theme",
                            tint = CglColors.Warning,
                        )
                    }
                    IconButton(onClick = onOpenTimer, modifier = Modifier.testTag("home_timer_btn")) {
                        Icon(Icons.Rounded.Timer, contentDescription = "Focus Timer", tint = CglColors.Primary)
                    }
                }
            }
        }

        // Hero Card: Today's Target Ring + Level / XP / Streak
        item {
            CglGlassCard(accent = CglColors.Primary, highlighted = true, contentPadding = 18.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    CglRingGauge(
                        progress = targetFrac,
                        color = if (targetFrac >= 1f) CglColors.Success else CglColors.Primary,
                        size = 82.dp,
                        strokeWidth = 8.dp,
                        centerLabel = "${(targetFrac * 100).toInt()}%",
                        centerSub = "target",
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            CglBadge("LVL ${state.level}", CglColors.Primary)
                            CglBadge("${state.xpTotal} XP", CglColors.Secondary)
                        }
                        Text(
                            text = "${cglFormatMinutes(todayFocusMin)} / ${cglFormatMinutes(targetMin)}",
                            color = CglColors.Text,
                            fontSize = 19.sp,
                            fontWeight = FontWeight.Black,
                        )
                        Text(
                            text = "Today's Tasks: $doneTodayCount/${todayTasks.size} ($completionPct%)",
                            color = CglColors.TextMuted,
                            fontSize = 12.5.sp,
                        )
                        CglLinearMeter(progress = state.levelProgress, color = CglColors.Primary, height = 6.dp)
                        Text(
                            text = "${250 - state.xpIntoLevel} XP to Level ${state.level + 1}",
                            color = CglColors.TextDim,
                            fontSize = 11.sp,
                        )
                    }
                }
            }
        }

        // Key Metric Row
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                CglMetricTile(
                    label = "Streak",
                    value = "${streakDays}d",
                    sub = if (streakDays > 0) "Active" else "Start today",
                    accent = CglColors.Warning,
                    icon = Icons.Rounded.LocalFireDepartment,
                    modifier = Modifier.weight(1f),
                )
                CglMetricTile(
                    label = "Total Study",
                    value = cglFormatMinutes(totalFocusMin),
                    sub = "${state.focusSessions.size} sessions",
                    accent = CglColors.Secondary,
                    icon = Icons.Rounded.Timer,
                    onClick = onOpenTimer,
                    modifier = Modifier.weight(1f),
                )
                CglMetricTile(
                    label = "GK Bank",
                    value = "${sscState.overallStats.attemptedQuestions}",
                    sub = "${sscState.overallStats.accuracy}% acc",
                    accent = CglColors.Success,
                    icon = Icons.Rounded.Quiz,
                    onClick = onOpenSafarQuiz,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        // Quick Actions Strip
        item {
            CglSectionHeader("Quick Actions")
            Spacer(Modifier.height(2.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                QuickActionCard("Focus Timer", Icons.Rounded.Timer, CglColors.Primary, onOpenTimer)
                QuickActionCard("Search Qs", Icons.Rounded.Search, CglColors.Secondary, onOpenSearch)
                QuickActionCard("GK Quiz", Icons.Rounded.Quiz, CglColors.Success, onOpenSafarQuiz)
                QuickActionCard("Mind Map", Icons.Rounded.Hub, CglColors.Secondary, onOpenMindMap)
                QuickActionCard("AI Tutor", Icons.Rounded.AutoAwesome, CglColors.Warning, onOpenAiTutor)
                QuickActionCard("Revision ($dueVocabCount)", Icons.Rounded.MenuBook, CglColors.Primary, onOpenVocab)
                QuickActionCard("Analytics", Icons.Rounded.BarChart, CglColors.Secondary, onOpenAnalytics)
            }
        }

        // Pending Backlog Alert (if any)
        if (backlogTasks.isNotEmpty()) {
            item {
                CglGlassCard(
                    accent = CglColors.Danger,
                    highlighted = true,
                    onClick = onOpenBacklog,
                    contentPadding = 14.dp,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(CglColors.Danger.copy(alpha = 0.16f)),
                        ) {
                            Icon(Icons.Rounded.History, contentDescription = null, tint = CglColors.Danger)
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${backlogTasks.size} Pending Backlog Task${if (backlogTasks.size > 1) "s" else ""}",
                                color = CglColors.Text,
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "${cglFormatMinutes(state.pendingBacklogMinutes)} carried forward · Tap to reschedule",
                                color = CglColors.TextMuted,
                                fontSize = 12.sp,
                            )
                        }
                        CglBadge("Fix", CglColors.Danger)
                    }
                }
            }
        }

        // Weekly Study Chart
        item {
            CglGlassCard(contentPadding = 16.dp) {
                CglSectionHeader("Weekly Study Minutes", actionLabel = "Analytics →", onAction = onOpenAnalytics)
                CglWeeklyBarChart(
                    labels = weekDays.map { it.first },
                    values = weekDays.map { it.second },
                    accent = CglColors.Primary,
                    unitSuffix = "m",
                )
            }
        }

        // Today's Scheduled Tasks
        item {
            CglSectionHeader("Today's Schedule (${doneTodayCount}/${todayTasks.size})", actionLabel = "Planner →", onAction = onOpenPlanner)
        }
        if (todayTasks.isEmpty()) {
            item {
                CglGlassCard {
                    CglEmptyState(
                        title = "No tasks scheduled for today",
                        subtitle = "Generate a smart daily plan tailored to your hours and weak chapters.",
                        actionLabel = "Open Planner",
                        onAction = onOpenPlanner,
                    )
                }
            }
        } else {
            items(todayTasks.take(6), key = { it.id }) { task ->
                val isDone = task.status == CglTaskStatus.DONE
                val subjColor = Color(task.subject.colorHex)
                CglGlassCard(
                    accent = if (isDone) CglColors.Success else subjColor,
                    contentPadding = 13.dp,
                    onClick = { onToggleTaskDone(task.id) },
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            imageVector = if (isDone) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                            contentDescription = if (isDone) "Completed" else "Mark Done",
                            tint = if (isDone) CglColors.Success else CglColors.TextMuted,
                            modifier = Modifier.size(24.dp),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = task.title,
                                color = if (isDone) CglColors.TextMuted else CglColors.Text,
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                textDecoration = if (isDone) TextDecoration.LineThrough else TextDecoration.None,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "${task.subject.shortName} · ${task.durationMinutes} min · +${task.taskType.xpReward} XP",
                                color = CglColors.TextMuted,
                                fontSize = 12.sp,
                            )
                        }
                        CglBadge(task.taskType.label.substringBefore(" "), subjColor)
                    }
                }
            }
        }

        // Upcoming Mock Test Card
        item {
            CglGlassCard(accent = CglColors.Secondary, onClick = onOpenMockTests, contentPadding = 15.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text("UPCOMING MOCK TEST", color = CglColors.Secondary, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 0.7.sp)
                        Text(
                            text = if (nextMockDate == today) "Today · Full-Length NTPC Mock" else "${cglShortWeekday(nextMockDate)}, ${cglShortDateLabel(nextMockDate)}",
                            color = CglColors.Text,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "${state.mockAnalyses.size} analyzed · Last score: ${state.mockAnalyses.firstOrNull()?.let { "${it.scoredMarks.toInt()}/${it.totalMarks.toInt()}" } ?: "None yet"}",
                            color = CglColors.TextMuted,
                            fontSize = 12.sp,
                        )
                    }
                    Icon(Icons.Rounded.TrendingUp, contentDescription = null, tint = CglColors.Secondary, modifier = Modifier.size(26.dp))
                }
            }
        }

        // Real Weak Chapters Callout (from existing question bank attempts + planner)
        if (bankReport.weakChapters.isNotEmpty() || weakChapters.isNotEmpty()) {
            item {
                CglGlassCard(accent = CglColors.Warning, contentPadding = 15.dp) {
                    CglSectionHeader("Priority Weak Chapters", actionLabel = "View All", onAction = onOpenAnalytics)
                    bankReport.weakChapters.take(4).forEach { ch ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = CglColors.Warning, modifier = Modifier.size(16.dp))
                            Text(ch.chapterName, color = CglColors.Text, fontSize = 13.5.sp, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            CglBadge("${ch.accuracyPct}%", CglColors.Warning)
                        }
                    }
                    if (bankReport.weakChapters.isEmpty()) {
                        weakChapters.forEach { ch ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = CglColors.Warning, modifier = Modifier.size(16.dp))
                                Text(ch.name, color = CglColors.Text, fontSize = 13.5.sp, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                CglBadge(if (ch.attempted > 0) "${ch.accuracyPct}%" else "Hard", CglColors.Warning)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickActionCard(
    label: String,
    icon: ImageVector,
    accent: Color,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = CglColors.Surface,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.32f)),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .width(104.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(accent.copy(alpha = 0.16f)),
            ) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
            }
            Text(
                text = label,
                color = CglColors.Text,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
