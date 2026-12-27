package com.example.ui.cgl

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.cgl.CglMistakeCategory
import com.example.data.cgl.CglStateSnapshot
import com.example.data.cgl.CglSubject
import com.example.data.cgl.cglFormatMinutes
import com.example.viewmodel.SscTutorUiState

@Composable
fun CglAnalyticsScreen(
    state: CglStateSnapshot,
    sscState: SscTutorUiState,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var selectedSubject by remember { mutableStateOf(CglSubject.GA) }
    val chapters = remember(state.chapters, selectedSubject) { state.chapters.filter { it.subject == selectedSubject } }
    val accent = Color(selectedSubject.colorHex)

    // Merge real GK bank stats for General Awareness tab
    val attempted = if (selectedSubject == CglSubject.GA) {
        chapters.sumOf { it.attempted } + sscState.overallStats.attemptedQuestions
    } else chapters.sumOf { it.attempted }
    val correct = if (selectedSubject == CglSubject.GA) {
        chapters.sumOf { it.correct } + sscState.overallStats.totalCorrect
    } else chapters.sumOf { it.correct }
    val incorrect = if (selectedSubject == CglSubject.GA) {
        (chapters.sumOf { it.attempted - it.correct }).coerceAtLeast(0) + sscState.overallStats.totalWrong
    } else (attempted - correct).coerceAtLeast(0)
    val accuracy = if (selectedSubject == CglSubject.GA && chapters.sumOf { it.attempted } == 0) {
        sscState.overallStats.accuracy
    } else if (attempted > 0) ((correct * 100f) / attempted).toInt() else 0

    val focusMin = remember(state.focusSessions, selectedSubject) {
        state.focusSessions.filter { it.subject == selectedSubject }.sumOf { it.durationSec } / 60
    }
    val avgSec = remember(chapters) {
        val withTime = chapters.filter { it.avgTimeSec > 0 }
        if (withTime.isEmpty()) 0 else withTime.sumOf { it.avgTimeSec } / withTime.size
    }

    val strongTopics = chapters.filter { it.attempted >= 5 && it.accuracyPct >= 75 }
    val weakTopics = chapters.filter { it.isWeak }

    val mockTrend = remember(state.mockAnalyses) { state.mockAnalyses.take(8).reversed() }
    val mistakeBreakdown = remember(state.mistakes, selectedSubject) {
        CglMistakeCategory.entries.map { cat ->
            cat to state.mistakes.count { it.subject == selectedSubject && it.category == cat }
        }.filter { it.second > 0 }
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
                    Text("Performance Analytics", color = CglColors.Text, fontSize = 20.sp, fontWeight = FontWeight.Black)
                    Text("Live metrics from chapters, mocks & GK bank", color = CglColors.TextMuted, fontSize = 12.sp)
                }
            }
        }

        item {
            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CglSubject.entries.forEach { s ->
                    CglChip(s.shortName, selected = selectedSubject == s, accent = Color(s.colorHex), onClick = { selectedSubject = s })
                }
            }
        }

        // Core KPI tiles
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                CglMetricTile("Attempted", "$attempted", "✓ $correct / ✕ $incorrect", accent, modifier = Modifier.weight(1f))
                CglMetricTile("Accuracy", "$accuracy%", if (avgSec > 0) "${avgSec}s avg" else "No timing", CglColors.Success, modifier = Modifier.weight(1f))
                CglMetricTile("Focus Time", cglFormatMinutes(focusMin), "${chapters.count { it.completed }}/${chapters.size} ch", CglColors.Secondary, modifier = Modifier.weight(1f))
            }
        }

        // Previous Mock Comparison Trend
        if (mockTrend.isNotEmpty()) {
            item {
                CglGlassCard(contentPadding = 16.dp) {
                    CglSectionHeader("Mock Improvement Trend")
                    CglTrendLineChart(
                        labels = mockTrend.map { it.dateIso.takeLast(5) },
                        values = mockTrend.map { it.accuracyPct.toFloat() },
                        color = accent,
                    )
                }
            }
        }

        // Mistake Category Breakdown
        if (mistakeBreakdown.isNotEmpty()) {
            item {
                val maxCat = mistakeBreakdown.maxOf { it.second }.coerceAtLeast(1)
                CglGlassCard(contentPadding = 16.dp) {
                    CglSectionHeader("Mistake Breakdown (${selectedSubject.shortName})")
                    mistakeBreakdown.forEach { (cat, cnt) ->
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(cat.label, color = CglColors.Text, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                                Text("$cnt", color = Color(cat.colorHex), fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            }
                            CglLinearMeter(progress = cnt.toFloat() / maxCat, color = Color(cat.colorHex), height = 7.dp)
                        }
                    }
                }
            }
        }

        // Strong & Weak Auto-Detection
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                CglGlassCard(accent = CglColors.Success, contentPadding = 14.dp, modifier = Modifier.weight(1f)) {
                    Text("Strong Topics (${strongTopics.size})", color = CglColors.Success, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                    if (strongTopics.isEmpty()) Text("Solve ≥5 Qs with ≥75% acc", color = CglColors.TextMuted, fontSize = 11.5.sp)
                    strongTopics.take(4).forEach { Text("• ${it.name}", color = CglColors.Text, fontSize = 12.sp) }
                }
                CglGlassCard(accent = CglColors.Warning, contentPadding = 14.dp, modifier = Modifier.weight(1f)) {
                    Text("Weak Topics (${weakTopics.size})", color = CglColors.Warning, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                    if (weakTopics.isEmpty()) Text("No weak chapters flagged", color = CglColors.TextMuted, fontSize = 11.5.sp)
                    weakTopics.take(4).forEach { Text("• ${it.name}", color = CglColors.Text, fontSize = 12.sp) }
                }
            }
        }

        // Chapter-Wise Performance Bars
        item {
            CglSectionHeader("Chapter-Wise Performance")
        }
        items(chapters, key = { it.id }) { ch ->
            CglGlassCard(contentPadding = 13.dp) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(ch.name, color = CglColors.Text, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    Text(
                        text = if (ch.completed) "Done" else if (ch.attempted > 0) "${ch.accuracyPct}% (${ch.attempted}Q)" else "Pending",
                        color = if (ch.completed) CglColors.Success else if (ch.isWeak) CglColors.Warning else CglColors.TextMuted,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Spacer(Modifier.height(2.dp))
                CglLinearMeter(
                    progress = if (ch.completed) 1f else if (ch.attempted > 0) ch.accuracyPct / 100f else 0f,
                    color = if (ch.completed) CglColors.Success else if (ch.isWeak) CglColors.Warning else accent,
                    height = 6.dp,
                )
            }
        }
    }
}
