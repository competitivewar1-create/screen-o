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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.WarningAmber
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.cgl.CglMistakeCategory
import com.example.data.cgl.CglStateSnapshot
import com.example.data.cgl.NtpcWeaknessAnalyzer
import com.example.data.cgl.cglFormatMinutes
import com.example.viewmodel.SscTutorUiState

@Composable
fun CglAnalyticsScreen(
    state: CglStateSnapshot,
    sscState: SscTutorUiState,
    onPracticeQids: (title: String, qids: List<String>) -> Unit,
    onPracticeChapter: (title: String, si: Int, gi: Int) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val bank = sscState.bank
    val bankSubjects = bank?.subjects.orEmpty()
    var selectedSubjFilter by remember { mutableStateOf<Int?>(null) } // null = All Existing Bank Subjects

    val report = remember(bank, sscState.progress, selectedSubjFilter) {
        NtpcWeaknessAnalyzer.analyze(bank, sscState.progress, subjectFilterIndex = selectedSubjFilter)
    }

    val totalFocusMin = remember(state.focusSessions) { state.focusSessions.sumOf { it.durationSec } / 60 }
    val mockTrend = remember(sscState.progress.diagReports, state.mockAnalyses) {
        if (sscState.progress.diagReports.isNotEmpty()) {
            sscState.progress.diagReports.take(8).reversed().mapIndexed { i, r ->
                "M${i + 1}" to r.accuracy.toFloat()
            }
        } else {
            state.mockAnalyses.take(8).reversed().map { it.dateIso.takeLast(5) to it.accuracyPct.toFloat() }
        }
    }
    val mistakeBreakdown = remember(state.mistakes) {
        CglMistakeCategory.entries.map { cat ->
            cat to state.mistakes.count { it.category == cat }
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
                    Text("Analytics & Weaknesses", color = CglColors.Text, fontSize = 20.sp, fontWeight = FontWeight.Black)
                    Text("Real stats from existing question bank & mocks", color = CglColors.TextMuted, fontSize = 12.sp)
                }
            }
        }

        // Subject filter across ALL existing bank subjects
        item {
            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CglChip("All (${bank?.allQuestions?.size ?: 0})", selected = selectedSubjFilter == null, accent = CglColors.Primary, onClick = { selectedSubjFilter = null })
                bankSubjects.forEach { s ->
                    CglChip(
                        s.name,
                        selected = selectedSubjFilter == s.index,
                        accent = if (s.isComp) CglColors.Secondary else CglColors.Success,
                        onClick = { selectedSubjFilter = s.index },
                    )
                }
            }
        }

        // Core KPI tiles (100% real data)
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                CglMetricTile("Practiced", "${report.attemptedQuestions}", "✓ ${report.totalCorrect} / ✕ ${report.totalWrong}", CglColors.Primary, modifier = Modifier.weight(1f))
                CglMetricTile("Accuracy", "${report.accuracyPct}%", if (report.avgSolveSec > 0) "${report.avgSolveSec}s avg/Q" else "No timing yet", CglColors.Success, modifier = Modifier.weight(1f))
                CglMetricTile("Study Time", cglFormatMinutes(totalFocusMin), "${report.dueSrsQids.size} rev due", CglColors.Secondary, modifier = Modifier.weight(1f))
            }
        }

        // Mock Accuracy Trend
        if (mockTrend.isNotEmpty()) {
            item {
                CglGlassCard(contentPadding = 16.dp) {
                    CglSectionHeader("Mock Accuracy Trend")
                    CglTrendLineChart(
                        labels = mockTrend.map { it.first },
                        values = mockTrend.map { it.second },
                        color = CglColors.Secondary,
                    )
                }
            }
        }

        // Weak Chapters Auto-Detection
        item {
            CglGlassCard(accent = CglColors.Warning, contentPadding = 15.dp) {
                CglSectionHeader("Weak Chapters (${report.weakChapters.size})")
                if (report.weakChapters.isEmpty()) {
                    Text("No weak chapters flagged yet — practice more questions to detect weak areas automatically.", color = CglColors.TextMuted, fontSize = 12.sp)
                } else {
                    report.weakChapters.take(6).forEach { ch ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = CglColors.Warning, modifier = Modifier.size(16.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(ch.chapterName, color = CglColors.Text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("${ch.subjectName} · ${ch.accuracyPct}% acc · ${ch.wrong} wrong", color = CglColors.TextMuted, fontSize = 11.sp)
                            }
                            CglChip("Fix", selected = true, accent = CglColors.Warning, onClick = {
                                onPracticeChapter(ch.chapterName, ch.subjectIndex, ch.chapterIndex)
                            })
                        }
                    }
                }
            }
        }

        // Low-Accuracy Topics & Slow-Solving Topics
        if (report.lowAccuracyTopics.isNotEmpty() || report.slowTopics.isNotEmpty()) {
            item {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    CglGlassCard(accent = CglColors.Danger, contentPadding = 13.dp, modifier = Modifier.weight(1f)) {
                        Text("Low Acc Topics", color = CglColors.Danger, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                        if (report.lowAccuracyTopics.isEmpty()) {
                            Text("None yet", color = CglColors.TextMuted, fontSize = 11.5.sp)
                        } else {
                            report.lowAccuracyTopics.take(5).forEach { t ->
                                Text("• ${t.topicName} (${t.accuracyPct}%)", color = CglColors.Text, fontSize = 11.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                    CglGlassCard(accent = CglColors.Secondary, contentPadding = 13.dp, modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Icon(Icons.Rounded.Schedule, contentDescription = null, tint = CglColors.Secondary, modifier = Modifier.size(14.dp))
                            Text("Slow Topics", color = CglColors.Secondary, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                        }
                        if (report.slowTopics.isEmpty()) {
                            Text("No timing yet", color = CglColors.TextMuted, fontSize = 11.5.sp)
                        } else {
                            report.slowTopics.take(5).forEach { t ->
                                Text("• ${t.topicName} (${t.avgTimeSec}s)", color = CglColors.Text, fontSize = 11.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
        }

        // Frequently Incorrect Questions (referenced by qid only!)
        if (report.frequentWrongQuestions.isNotEmpty()) {
            item {
                CglGlassCard(accent = CglColors.Danger, contentPadding = 15.dp) {
                    CglSectionHeader(
                        "Frequently Wrong (${report.frequentWrongQuestions.size})",
                        actionLabel = "Practice →",
                        onAction = { onPracticeQids("Frequent Mistakes", report.frequentWrongQuestions.map { it.qid }) },
                    )
                    report.frequentWrongQuestions.take(5).forEach { fw ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(fw.prompt, color = CglColors.Text, fontSize = 12.5.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                Text("${fw.wrongCount} wrong / ${fw.attempts} tries", color = CglColors.TextMuted, fontSize = 11.sp)
                            }
                            CglBadge("✕${fw.wrongCount}", CglColors.Danger)
                        }
                    }
                }
            }
        }

        // Topics Needing Revision
        if (report.revisionNeededTopics.isNotEmpty()) {
            item {
                CglGlassCard(accent = CglColors.Success, contentPadding = 14.dp) {
                    CglSectionHeader(
                        "Topics Needing Revision",
                        actionLabel = "Revise →",
                        onAction = { onPracticeQids("Due Revision", report.dueSrsQids) },
                    )
                    report.revisionNeededTopics.take(5).forEach { rt ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(rt.topicName, color = CglColors.Text, fontSize = 12.5.sp, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            CglBadge("${rt.dueRevisionCount} due", CglColors.Success)
                        }
                    }
                }
            }
        }

        // Mistake Notebook Category Breakdown
        if (mistakeBreakdown.isNotEmpty()) {
            item {
                val maxCat = mistakeBreakdown.maxOf { it.second }.coerceAtLeast(1)
                CglGlassCard(contentPadding = 16.dp) {
                    CglSectionHeader("Mistake Notebook Breakdown")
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

        // Chapter-Wise Performance (from real bank attempts)
        item {
            CglSectionHeader("Chapter-Wise Performance (${report.chapterPerfs.size})")
        }
        items(report.chapterPerfs.take(30), key = { "${it.subjectIndex}_${it.chapterIndex}" }) { ch ->
            CglGlassCard(contentPadding = 13.dp) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(ch.chapterName, color = CglColors.Text, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            "${ch.attemptedQuestions}/${ch.totalQuestions} Qs · ${if (ch.avgTimeSec > 0) "${ch.avgTimeSec}s/Q" else "no timing"}",
                            color = CglColors.TextMuted,
                            fontSize = 11.sp,
                        )
                    }
                    Text(
                        text = if (ch.totalAttempts > 0) "${ch.accuracyPct}%" else "New",
                        color = if (ch.isWeak) CglColors.Warning else if (ch.accuracyPct >= 75) CglColors.Success else CglColors.TextMuted,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    IconButton(onClick = { onPracticeChapter(ch.chapterName, ch.subjectIndex, ch.chapterIndex) }) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = "Practice Chapter", tint = CglColors.Primary)
                    }
                }
                Spacer(Modifier.height(2.dp))
                CglLinearMeter(
                    progress = if (ch.totalAttempts > 0) ch.accuracyPct / 100f else ch.coveragePct / 100f,
                    color = if (ch.isWeak) CglColors.Warning else if (ch.accuracyPct >= 75) CglColors.Success else CglColors.Primary,
                    height = 6.dp,
                )
            }
        }
    }
}
