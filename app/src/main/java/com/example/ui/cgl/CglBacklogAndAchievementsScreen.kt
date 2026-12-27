package com.example.ui.cgl

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.cgl.CglAchievementDef
import com.example.data.cgl.CglStateSnapshot
import com.example.data.cgl.cglFormatMinutes
import com.example.data.cgl.cglOffsetIso
import com.example.data.cgl.cglTodayIso

@Composable
fun CglBacklogScreen(
    state: CglStateSnapshot,
    onRescheduleTask: (String, String) -> Unit,
    onToggleTaskDone: (String) -> Unit,
    onAutoDistributeBacklog: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val today = remember { cglTodayIso() }
    val tomorrow = remember(today) { cglOffsetIso(1, today) }
    val backlog = remember(state.tasks, state.chapters) {
        state.pendingBacklog.sortedByDescending { t ->
            val weak = state.chapters.firstOrNull { it.id == t.chapterId }?.isWeak == true
            t.priority * 10 + (if (weak) 25 else 0)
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
                Column {
                    Text("Backlog Manager", color = CglColors.Text, fontSize = 20.sp, fontWeight = FontWeight.Black)
                    Text("Unfinished tasks are never silently deleted", color = CglColors.TextMuted, fontSize = 12.sp)
                }
            }
        }

        item {
            CglGlassCard(accent = CglColors.Danger, highlighted = true, contentPadding = 16.dp) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column {
                        Text("Pending Workload", color = CglColors.TextMuted, fontSize = 12.sp)
                        Text("${backlog.size} tasks · ${cglFormatMinutes(state.pendingBacklogMinutes)}", color = CglColors.Text, fontSize = 20.sp, fontWeight = FontWeight.Black)
                    }
                    if (backlog.isNotEmpty()) {
                        Button(
                            onClick = onAutoDistributeBacklog,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = CglColors.Primary, contentColor = Color.White),
                        ) {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.size(4.dp))
                            Text("Smart Fit")
                        }
                    }
                }
            }
        }

        if (backlog.isEmpty()) {
            item {
                CglGlassCard {
                    CglEmptyState("Backlog Clear!", "Every scheduled task is on track. Keep up the momentum!", icon = Icons.Rounded.History)
                }
            }
        } else {
            items(backlog, key = { it.id }) { t ->
                val isWeak = state.chapters.firstOrNull { it.id == t.chapterId }?.isWeak == true
                CglGlassCard(accent = if (isWeak) CglColors.Danger else CglColors.Warning, contentPadding = 14.dp) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(t.title, color = CglColors.Text, fontSize = 14.5.sp, fontWeight = FontWeight.Bold)
                            Text("Original date: ${t.originalDateIso} · ${t.subject.shortName} · ${t.durationMinutes}m", color = CglColors.TextMuted, fontSize = 11.5.sp)
                            if (isWeak) CglBadge("Weak Priority", CglColors.Danger)
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CglChip("Today", selected = true, accent = CglColors.Primary, icon = Icons.Rounded.Schedule, onClick = { onRescheduleTask(t.id, today) })
                        CglChip("Tomorrow", onClick = { onRescheduleTask(t.id, tomorrow) })
                        CglChip("Done", accent = CglColors.Success, icon = Icons.Rounded.CheckCircle, onClick = { onToggleTaskDone(t.id) })
                    }
                }
            }
        }
    }
}

@Composable
fun CglAchievementsScreen(
    state: CglStateSnapshot,
    streakDays: Int,
    achievements: List<CglAchievementDef>,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val unlockedCount = achievements.count { it.unlocked }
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
                Column {
                    Text("Achievements & XP", color = CglColors.Text, fontSize = 20.sp, fontWeight = FontWeight.Black)
                    Text("$unlockedCount/${achievements.size} badges unlocked", color = CglColors.TextMuted, fontSize = 12.sp)
                }
            }
        }

        item {
            CglGlassCard(accent = CglColors.Primary, highlighted = true, contentPadding = 18.dp) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    CglRingGauge(
                        progress = state.levelProgress,
                        color = CglColors.Primary,
                        size = 72.dp,
                        strokeWidth = 7.dp,
                        centerLabel = "L${state.level}",
                        centerSub = "${state.xpTotal} XP",
                    )
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Level ${state.level} Scholar", color = CglColors.Text, fontSize = 18.sp, fontWeight = FontWeight.Black)
                        Text("Current streak: ${streakDays}d · Duplicate XP strictly blocked", color = CglColors.TextMuted, fontSize = 12.sp)
                        CglLinearMeter(state.levelProgress, CglColors.Primary, height = 7.dp)
                    }
                }
            }
        }

        items(achievements, key = { it.id }) { a ->
            CglGlassCard(accent = if (a.unlocked) CglColors.Success else CglColors.Primary, contentPadding = 14.dp) {
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Icon(
                        Icons.Rounded.EmojiEvents,
                        contentDescription = null,
                        tint = if (a.unlocked) CglColors.Warning else CglColors.TextDim,
                        modifier = Modifier.size(28.dp),
                    )
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(a.title, color = CglColors.Text, fontSize = 14.5.sp, fontWeight = FontWeight.Bold)
                            CglBadge(if (a.unlocked) "Unlocked" else "+${a.xpBonus} XP", if (a.unlocked) CglColors.Success else CglColors.Primary)
                        }
                        Text(a.description, color = CglColors.TextMuted, fontSize = 12.sp)
                        CglLinearMeter(a.progressFrac, if (a.unlocked) CglColors.Success else CglColors.Secondary, height = 6.dp)
                        Text("${a.current.coerceAtMost(a.target)} / ${a.target}", color = CglColors.TextDim, fontSize = 11.sp)
                    }
                }
            }
        }
    }
}
