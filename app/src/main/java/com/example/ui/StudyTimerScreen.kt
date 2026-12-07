package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Coffee
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.DailyStudyBucket
import com.example.model.StudyTimerUiState
import com.example.model.TimerPhase
import java.text.DateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToInt

@Composable
fun StudyTimerTab(
    state: StudyTimerUiState,
    onStartOrResume: () -> Unit,
    onPause: () -> Unit,
    onReset: () -> Unit,
    onSwitchPhase: (TimerPhase) -> Unit,
    onStudyMinutesChange: (Int) -> Unit,
    onBreakMinutesChange: (Int) -> Unit,
    onSessionLabelChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isTwoPane = maxWidth >= 720.dp

        if (isTwoPane) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 24.dp, vertical = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(24.dp)
            ) {
                Column(
                    modifier = Modifier
                        .weight(0.48f)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    TimerControlCard(
                        state = state,
                        onStartOrResume = onStartOrResume,
                        onPause = onPause,
                        onReset = onReset,
                        onSwitchPhase = onSwitchPhase,
                        onStudyMinutesChange = onStudyMinutesChange,
                        onBreakMinutesChange = onBreakMinutesChange,
                        onSessionLabelChange = onSessionLabelChange
                    )
                }

                Column(
                    modifier = Modifier
                        .weight(0.52f)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    StudyStatsPanel(state = state)
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                TimerControlCard(
                    state = state,
                    onStartOrResume = onStartOrResume,
                    onPause = onPause,
                    onReset = onReset,
                    onSwitchPhase = onSwitchPhase,
                    onStudyMinutesChange = onStudyMinutesChange,
                    onBreakMinutesChange = onBreakMinutesChange,
                    onSessionLabelChange = onSessionLabelChange
                )
                StudyStatsPanel(state = state)
            }
        }
    }
}

@Composable
private fun TimerControlCard(
    state: StudyTimerUiState,
    onStartOrResume: () -> Unit,
    onPause: () -> Unit,
    onReset: () -> Unit,
    onSwitchPhase: (TimerPhase) -> Unit,
    onStudyMinutesChange: (Int) -> Unit,
    onBreakMinutesChange: (Int) -> Unit,
    onSessionLabelChange: (String) -> Unit,
) {
    val accent = if (state.phase == TimerPhase.FOCUS) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.secondary
    }
    val progress = if (state.totalPhaseMillis > 0L) {
        (state.remainingMillis.toFloat() / state.totalPhaseMillis.toFloat()).coerceIn(0f, 1f)
    } else 0f

    val totalSeconds = (state.remainingMillis / 1000L).coerceAtLeast(0L)
    val mins = totalSeconds / 60L
    val secs = totalSeconds % 60L
    val timeText = String.format(Locale.US, "%02d:%02d", mins, secs)

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 3.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PhasePill(
                    label = stringResource(R.string.timer_focus_phase),
                    icon = Icons.Default.Timer,
                    selected = state.phase == TimerPhase.FOCUS,
                    onClick = { onSwitchPhase(TimerPhase.FOCUS) },
                    modifier = Modifier.weight(1f).testTag("timer_focus_phase_button")
                )
                PhasePill(
                    label = stringResource(R.string.timer_break_phase),
                    icon = Icons.Default.Coffee,
                    selected = state.phase == TimerPhase.BREAK,
                    onClick = { onSwitchPhase(TimerPhase.BREAK) },
                    modifier = Modifier.weight(1f).testTag("timer_break_phase_button")
                )
            }

            // Circular Focus Ring
            Box(
                modifier = Modifier.size(210.dp),
                contentAlignment = Alignment.Center
            ) {
                val trackColor = MaterialTheme.colorScheme.surfaceVariant
                Canvas(modifier = Modifier.fillMaxSize().padding(10.dp)) {
                    val strokeW = 14.dp.toPx()
                    drawArc(
                        color = trackColor,
                        startAngle = -90f,
                        sweepAngle = 360f,
                        useCenter = false,
                        style = Stroke(width = strokeW, cap = StrokeCap.Round)
                    )
                    drawArc(
                        color = accent,
                        startAngle = -90f,
                        sweepAngle = 360f * progress,
                        useCenter = false,
                        style = Stroke(width = strokeW, cap = StrokeCap.Round)
                    )
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = timeText,
                        style = MaterialTheme.typography.displayMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (state.phase == TimerPhase.FOCUS) state.sessionLabel else "Recharge",
                        style = MaterialTheme.typography.labelLarge,
                        color = accent
                    )
                }
            }

            // Start / Pause / Reset Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = if (state.isRunning) onPause else onStartOrResume,
                    modifier = Modifier.weight(1f).testTag("timer_start_pause_button")
                ) {
                    Icon(
                        imageVector = if (state.isRunning) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = when {
                            state.isRunning -> stringResource(R.string.timer_pause)
                            state.remainingMillis < state.totalPhaseMillis -> stringResource(R.string.timer_resume)
                            else -> stringResource(R.string.timer_start)
                        }
                    )
                }
                OutlinedButton(
                    onClick = onReset,
                    modifier = Modifier.testTag("timer_reset_button")
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.timer_reset))
                }
            }

            OutlinedTextField(
                value = state.sessionLabel,
                onValueChange = onSessionLabelChange,
                label = { Text("Study Session Topic") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            // Presets
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(15, 25, 45, 60).forEach { preset ->
                    FilterChip(
                        selected = state.studyDurationMinutes == preset,
                        onClick = { onStudyMinutesChange(preset) },
                        label = { Text("${preset}m") },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Custom Focus & Break sliders
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Focus Duration", style = MaterialTheme.typography.labelLarge)
                    Text("${state.studyDurationMinutes} min", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                }
                Slider(
                    value = state.studyDurationMinutes.toFloat(),
                    onValueChange = { onStudyMinutesChange(it.roundToInt()) },
                    valueRange = 5f..120f,
                    modifier = Modifier.testTag("study_duration_slider")
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Break Duration", style = MaterialTheme.typography.labelLarge)
                    Text("${state.breakDurationMinutes} min", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary)
                }
                Slider(
                    value = state.breakDurationMinutes.toFloat(),
                    onValueChange = { onBreakMinutesChange(it.roundToInt()) },
                    valueRange = 1f..45f,
                    modifier = Modifier.testTag("break_duration_slider")
                )
            }
        }
    }
}

@Composable
private fun PhasePill(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun StudyStatsPanel(state: StudyTimerUiState) {
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text(
            text = stringResource(R.string.timer_stats_title),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            StatKpiCard(
                label = "Today",
                value = "${state.todayMinutes}m",
                accent = MaterialTheme.colorScheme.primary,
                modifier = Modifier.weight(1f)
            )
            StatKpiCard(
                label = "Sessions",
                value = "${state.todaySessions}",
                accent = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.weight(1f)
            )
            StatKpiCard(
                label = "Streak",
                value = "${state.streakDays}d",
                accent = Color(0xFF10B981),
                modifier = Modifier.weight(1f)
            )
        }

        // 7-Day Bar Chart
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("7-Day Study Minutes", style = MaterialTheme.typography.titleMedium)
                WeeklyStudyChart(buckets = state.weeklyBuckets)
            }
        }

        // Recent Completed Sessions
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Recent Completed Sessions", style = MaterialTheme.typography.titleMedium)
                if (state.recentSessions.isEmpty()) {
                    Text(
                        text = "Complete a focus session to log your study history here.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    state.recentSessions.take(8).forEach { session ->
                        val dateStr = DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(session.completedAt))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.LocalFireDepartment,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Column {
                                    Text(session.label, style = MaterialTheme.typography.labelLarge)
                                    Text(dateStr, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            Text(
                                text = "+${session.durationMinutes} min",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatKpiCard(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = accent)
        }
    }
}

@Composable
private fun WeeklyStudyChart(buckets: List<DailyStudyBucket>) {
    if (buckets.isEmpty()) {
        Text("No data yet", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        return
    }
    val maxMin = max(30, buckets.maxOf { it.totalMinutes })
    val barColor = MaterialTheme.colorScheme.primary
    val trackColor = MaterialTheme.colorScheme.surfaceVariant

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(110.dp)
        ) {
            val count = buckets.size.coerceAtLeast(1)
            val slotW = size.width / count
            val barW = (slotW * 0.48f).coerceAtMost(36.dp.toPx())
            buckets.forEachIndexed { idx, bucket ->
                val x = slotW * idx + (slotW - barW) / 2f
                drawRoundRect(
                    color = trackColor,
                    topLeft = Offset(x, 0f),
                    size = Size(barW, size.height),
                    cornerRadius = CornerRadius(10f, 10f)
                )
                val ratio = (bucket.totalMinutes.toFloat() / maxMin.toFloat()).coerceIn(0f, 1f)
                val barH = (size.height * ratio).coerceAtLeast(if (bucket.totalMinutes > 0) 8f else 0f)
                if (barH > 0f) {
                    drawRoundRect(
                        color = barColor,
                        topLeft = Offset(x, size.height - barH),
                        size = Size(barW, barH),
                        cornerRadius = CornerRadius(10f, 10f)
                    )
                }
            }
        }
        Row(modifier = Modifier.fillMaxWidth()) {
            buckets.forEach { bucket ->
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(bucket.dayLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        text = if (bucket.totalMinutes > 0) "${bucket.totalMinutes}m" else "–",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}
