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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.cgl.CglPlannerSettings
import com.example.data.cgl.CglStateSnapshot
import com.example.data.cgl.CglStudyTask
import com.example.data.cgl.CglSubject
import com.example.data.cgl.CglTaskStatus
import com.example.data.cgl.CglTaskType
import com.example.data.cgl.cglFormatMinutes
import com.example.data.cgl.cglOffsetIso
import com.example.data.cgl.cglShortDateLabel
import com.example.data.cgl.cglShortWeekday
import com.example.data.cgl.cglTodayIso
import java.util.Calendar

private enum class PlannerRange(val label: String, val days: Int) {
    DAILY("Daily", 1),
    WEEKLY("Weekly", 7),
    MONTHLY("Monthly", 30),
}

@Composable
fun CglPlannerScreen(
    state: CglStateSnapshot,
    onToggleTaskDone: (String) -> Unit,
    onRescheduleTask: (String, String) -> Unit,
    onDeleteTask: (String) -> Unit,
    onAddTask: (CglStudyTask) -> Unit,
    onGeneratePlan: (days: Int) -> Unit,
    onUpdateSettings: (CglPlannerSettings) -> Unit,
    onOpenBacklog: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val today = remember { cglTodayIso() }
    var range by remember { mutableStateOf(PlannerRange.WEEKLY) }
    var selectedDateIso by remember { mutableStateOf(today) }
    var showAddDialog by remember { mutableStateOf(false) }
    var showConfigDialog by remember { mutableStateOf(false) }

    val dateList = remember(range, today) {
        (0 until range.days).map { cglOffsetIso(it, today) }
    }
    val visibleTasks = remember(state.tasks, range, selectedDateIso, today) {
        when (range) {
            PlannerRange.DAILY -> state.tasks.filter { it.dateIso == selectedDateIso }
            PlannerRange.WEEKLY -> state.tasks.filter { it.dateIso in dateList }
            PlannerRange.MONTHLY -> state.tasks.filter { it.dateIso >= today && it.dateIso <= cglOffsetIso(29, today) }
        }.sortedWith(compareBy<CglStudyTask> { it.dateIso }.thenByDescending { it.priority })
    }
    val groupedByDate = remember(visibleTasks) { visibleTasks.groupBy { it.dateIso } }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(CglColors.Bg)
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Study Planner", color = CglColors.Text, fontSize = 22.sp, fontWeight = FontWeight.Black)
                    Text(
                        "${state.settings.dailyStudyHours}h/day · Auto carry-forward active",
                        color = CglColors.TextMuted,
                        fontSize = 12.5.sp,
                    )
                }
                Row {
                    IconButton(onClick = { showConfigDialog = true }, modifier = Modifier.testTag("planner_config_btn")) {
                        Icon(Icons.Rounded.Tune, contentDescription = "Configure Schedule", tint = CglColors.Text)
                    }
                    IconButton(onClick = { showAddDialog = true }, modifier = Modifier.testTag("planner_add_task_btn")) {
                        Icon(Icons.Rounded.Add, contentDescription = "Add Task", tint = CglColors.Primary)
                    }
                }
            }
        }

        // Range Switcher + Auto-Generate button
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PlannerRange.entries.forEach { r ->
                    CglChip(
                        label = r.label,
                        selected = range == r,
                        onClick = { range = r },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { onGeneratePlan(range.days) },
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = CglColors.Primary, contentColor = Color.White),
                    modifier = Modifier.weight(1f).testTag("planner_auto_generate_btn"),
                ) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.size(6.dp))
                    Text("Auto-Generate ${range.label}", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
                if (state.pendingBacklog.isNotEmpty()) {
                    CglChip(
                        label = "Backlog (${state.pendingBacklog.size})",
                        selected = false,
                        accent = CglColors.Danger,
                        icon = Icons.Rounded.History,
                        onClick = onOpenBacklog,
                    )
                }
            }
        }

        // Date strip for Daily view
        if (range == PlannerRange.DAILY) {
            item {
                val weekStrip = remember(today) { (0..6).map { cglOffsetIso(it, today) } }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    weekStrip.forEach { iso ->
                        val isSel = iso == selectedDateIso
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (isSel) CglColors.Primary else CglColors.Surface,
                            border = BorderStroke(1.dp, if (isSel) CglColors.Primary else CglColors.Border),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { selectedDateIso = iso },
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Text(cglShortWeekday(iso), color = if (isSel) Color.White else CglColors.TextMuted, fontSize = 11.sp)
                                Text(iso.takeLast(2), color = if (isSel) Color.White else CglColors.Text, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }

        if (groupedByDate.isEmpty()) {
            item {
                CglGlassCard {
                    CglEmptyState(
                        title = "No tasks scheduled",
                        subtitle = "Tap Auto-Generate to schedule chapters, daily GK recall, Current Affairs, and Sunday Mock.",
                        icon = Icons.Rounded.CalendarMonth,
                        actionLabel = "Generate Plan",
                        onAction = { onGeneratePlan(range.days) },
                    )
                }
            }
        } else {
            groupedByDate.forEach { (dateIso, tasksForDay) ->
                val doneCount = tasksForDay.count { it.status == CglTaskStatus.DONE }
                val totalMin = tasksForDay.sumOf { it.durationMinutes }
                item(key = "hdr_$dateIso") {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = if (dateIso == today) "Today · ${cglShortDateLabel(dateIso)}"
                            else "${cglShortWeekday(dateIso)}, ${cglShortDateLabel(dateIso)}",
                            color = if (dateIso == today) CglColors.Primary else CglColors.Text,
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "$doneCount/${tasksForDay.size} · ${cglFormatMinutes(totalMin)}",
                            color = CglColors.TextMuted,
                            fontSize = 12.sp,
                        )
                    }
                }
                items(tasksForDay, key = { it.id }) { task ->
                    val isDone = task.status == CglTaskStatus.DONE
                    val accent = Color(task.subject.colorHex)
                    CglGlassCard(accent = if (isDone) CglColors.Success else accent, contentPadding = 13.dp) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            IconButton(onClick = { onToggleTaskDone(task.id) }) {
                                Icon(
                                    imageVector = if (isDone) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                    contentDescription = "Toggle Done",
                                    tint = if (isDone) CglColors.Success else CglColors.TextMuted,
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = task.title,
                                    color = if (isDone) CglColors.TextMuted else CglColors.Text,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    textDecoration = if (isDone) TextDecoration.LineThrough else TextDecoration.None,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text("${task.subject.shortName} · ${task.durationMinutes}m", color = CglColors.TextMuted, fontSize = 11.5.sp)
                                    CglBadge("+${task.taskType.xpReward} XP", accent)
                                }
                            }
                            if (!isDone) {
                                IconButton(onClick = { onRescheduleTask(task.id, cglOffsetIso(1, task.dateIso)) }) {
                                    Icon(Icons.Rounded.Schedule, contentDescription = "Move +1 Day", tint = CglColors.Secondary, modifier = Modifier.size(20.dp))
                                }
                            }
                            IconButton(onClick = { onDeleteTask(task.id) }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete Task", tint = CglColors.TextDim, modifier = Modifier.size(20.dp))
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        var title by remember { mutableStateOf("") }
        var subject by remember { mutableStateOf(CglSubject.GA) }
        var duration by remember { mutableFloatStateOf(60f) }
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            containerColor = CglColors.Surface,
            title = { Text("Add Study Task", color = CglColors.Text, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Task title") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        CglSubject.entries.forEach { s ->
                            CglChip(label = s.shortName, selected = subject == s, accent = Color(s.colorHex), onClick = { subject = s })
                        }
                    }
                    Text("Duration: ${duration.toInt()} minutes", color = CglColors.TextMuted, fontSize = 13.sp)
                    Slider(value = duration, onValueChange = { duration = it }, valueRange = 15f..180f, steps = 10)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (title.isNotBlank()) {
                        onAddTask(
                            CglStudyTask(
                                dateIso = selectedDateIso,
                                title = title.trim(),
                                subject = subject,
                                taskType = CglTaskType.CUSTOM,
                                durationMinutes = duration.toInt(),
                                priority = 4,
                            )
                        )
                        showAddDialog = false
                    }
                }) { Text("Save", color = CglColors.Primary, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) { Text("Cancel", color = CglColors.TextMuted) }
            },
        )
    }

    if (showConfigDialog) {
        var hours by remember { mutableFloatStateOf(state.settings.dailyStudyHours) }
        var chapterDays by remember { mutableIntStateOf(state.settings.defaultChapterDays) }
        var gkRecall by remember { mutableFloatStateOf(state.settings.dailyGkRecallMin.toFloat()) }
        var caMin by remember { mutableFloatStateOf(state.settings.dailyCaMin.toFloat()) }
        var holiday by remember { mutableIntStateOf(state.settings.weeklyHolidayDayOfWeek) }
        AlertDialog(
            onDismissRequest = { showConfigDialog = false },
            containerColor = CglColors.Surface,
            title = { Text("Planner Preferences", color = CglColors.Text, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Daily Study Hours: ${"%.1f".format(hours)}h", color = CglColors.Text, fontSize = 13.sp)
                    Slider(value = hours, onValueChange = { hours = it }, valueRange = 2f..12f, steps = 19)
                    Text("Default Chapter Duration", color = CglColors.Text, fontSize = 13.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(1, 2, 3).forEach { d ->
                            CglChip("${d}d", selected = chapterDays == d, onClick = { chapterDays = d })
                        }
                    }
                    Text("Daily GK Recall: ${gkRecall.toInt()}m", color = CglColors.Text, fontSize = 13.sp)
                    Slider(value = gkRecall, onValueChange = { gkRecall = it }, valueRange = 0f..90f, steps = 5)
                    Text("Daily Current Affairs: ${caMin.toInt()}m", color = CglColors.Text, fontSize = 13.sp)
                    Slider(value = caMin, onValueChange = { caMin = it }, valueRange = 0f..90f, steps = 5)
                    Text("Weekly Holiday", color = CglColors.Text, fontSize = 13.sp)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        CglChip("None", selected = holiday == -1, onClick = { holiday = -1 })
                        CglChip("Sat", selected = holiday == Calendar.SATURDAY, onClick = { holiday = Calendar.SATURDAY })
                        CglChip("Sun", selected = holiday == Calendar.SUNDAY, onClick = { holiday = Calendar.SUNDAY })
                        CglChip("Mon", selected = holiday == Calendar.MONDAY, onClick = { holiday = Calendar.MONDAY })
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    onUpdateSettings(
                        state.settings.copy(
                            dailyStudyHours = hours,
                            defaultChapterDays = chapterDays,
                            dailyGkRecallMin = gkRecall.toInt(),
                            dailyCaMin = caMin.toInt(),
                            weeklyHolidayDayOfWeek = holiday,
                        )
                    )
                    onGeneratePlan(7)
                    showConfigDialog = false
                }) { Text("Save & Replan", color = CglColors.Primary, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showConfigDialog = false }) { Text("Cancel", color = CglColors.TextMuted) }
            },
        )
    }
}
