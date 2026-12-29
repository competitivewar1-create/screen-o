package com.example.ui.safar

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Assignment
import androidx.compose.material.icons.rounded.FactCheck
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.ssc.Diag100Report
import com.example.data.ssc.Diag100SetupConfig
import com.example.data.ssc.SscQuestionBank
import com.example.data.ssc.SscSubject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Clean Test Hub:
 *   1. Mock Test (Full 50 / 100 Q with negative marking -1/3 or -1/4 & timer)
 *   2. विषय जाँच (Subject Jaanch diagnostic test per subject)
 *   3. Past Attempts (tap to open report with "अब यह पढ़ें")
 */
@Composable
fun SafarTestHubScreen(
    bank: SscQuestionBank,
    diagSetup: Diag100SetupConfig,
    pastReports: List<Diag100Report>,
    lang: String,
    onUpdateDiagSetup: (Diag100SetupConfig) -> Unit,
    onStartMockTest: () -> Unit,
    onStartSubjectJaanch: (subjectIndex: Int, count: Int, hasNeg: Boolean) -> Unit,
    onOpenReport: (String) -> Unit,
    onOpenChapterRead: (subjectIndex: Int, chapterIndex: Int) -> Unit = { _, _ -> },
) {
    val zoom = LocalSafarZoom.current
    var activeTab by remember { mutableIntStateOf(0) } // 0=Subject, 1=Mock, 2=Analyze
    var jaanchCount by remember { mutableIntStateOf(25) }
    var jaanchNeg by remember { mutableStateOf(true) }
    val df = remember { SimpleDateFormat("dd MMM", Locale.getDefault()) }

    val coreSubjects = remember(bank) {
        bank.subjects.filter { !it.isPyqVault && it.questionCount >= 10 }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(SafarColors.Bg),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        item {
            Column(
                modifier = Modifier.fillMaxWidth().widthIn(max = 760.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "Test",
                    color = SafarColors.Ink,
                    fontSize = (22f * zoom).sp,
                    fontWeight = FontWeight.Black,
                )
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = SafarColors.Card,
                    border = BorderStroke(1.dp, SafarColors.Border),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        listOf(
                            "Subject" to "test_tab_subject",
                            "Mock Test" to "test_tab_mock",
                            "Analyze" to "test_tab_analyze",
                        ).forEachIndexed { idx, (label, tag) ->
                            val selected = activeTab == idx
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (selected) SafarColors.Accent else SafarColors.Card)
                                    .clickable { activeTab = idx }
                                    .padding(vertical = 10.dp)
                                    .testTag(tag),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = label,
                                    color = if (selected) SafarColors.AccentInk else SafarColors.Ink,
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }

        if (activeTab == 0) {
            // विषय जाँच (Subject Jaanch)
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = SafarColors.Card,
                    border = BorderStroke(1.dp, SafarColors.Border),
                    modifier = Modifier.fillMaxWidth().widthIn(max = 760.dp),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = "Pick a subject for a quick check",
                            color = SafarColors.Ink,
                            fontSize = (16f * zoom).sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            listOf(20, 25, 40).forEach { cnt ->
                                SafarToolPill(
                                    label = "$cnt Qs",
                                    highlight = jaanchCount == cnt,
                                    onClick = { jaanchCount = cnt },
                                    tag = "jaanch_cnt_$cnt",
                                )
                            }
                            SafarToolPill(
                                label = if (jaanchNeg) "-1/3 ON" else "-1/3 OFF",
                                highlight = jaanchNeg,
                                onClick = { jaanchNeg = !jaanchNeg },
                                tag = "jaanch_neg_toggle",
                            )
                        }
                    }
                }
            }

            itemsIndexed(coreSubjects, key = { _, s -> "sj_${s.index}" }) { _, subj ->
                SubjectTestCard(
                    subj = subj,
                    lang = lang,
                    questionCount = jaanchCount.coerceAtMost(subj.questionCount),
                    hasNeg = jaanchNeg,
                    onStart = { onStartSubjectJaanch(subj.index, jaanchCount.coerceAtMost(subj.questionCount), jaanchNeg) },
                )
            }
        } else if (activeTab == 1) {
            // Mock Test with negative marking
            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = SafarColors.Card,
                    border = BorderStroke(1.dp, SafarColors.Border),
                    modifier = Modifier.fillMaxWidth().widthIn(max = 760.dp),
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(Icons.Rounded.Assignment, contentDescription = null, tint = SafarColors.Accent)
                            Column {
                                Text(
                                    text = "Full Mock Test",
                                    color = SafarColors.Ink,
                                    fontSize = (19f * zoom).sp,
                                    fontWeight = FontWeight.Black,
                                )
                                Text(
                                    text = "Negative marking, timer & weak chapter report",
                                    color = SafarColors.Muted,
                                    fontSize = 13.sp,
                                )
                            }
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Questions", color = SafarColors.Muted, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                SafarToolPill("50 Qs (45 min)", highlight = diagSetup.count == 50, onClick = { onUpdateDiagSetup(diagSetup.copy(count = 50)) })
                                SafarToolPill("100 Qs (90 min)", highlight = diagSetup.count == 100, onClick = { onUpdateDiagSetup(diagSetup.copy(count = 100)) })
                            }
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Subjects", color = SafarColors.Muted, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                SafarToolPill("GK + Comp", highlight = diagSetup.scope == "mix", onClick = { onUpdateDiagSetup(diagSetup.copy(scope = "mix")) })
                                SafarToolPill("GK Only", highlight = diagSetup.scope == "gk", onClick = { onUpdateDiagSetup(diagSetup.copy(scope = "gk")) })
                                SafarToolPill("Computer", highlight = diagSetup.scope == "comp", onClick = { onUpdateDiagSetup(diagSetup.copy(scope = "comp")) })
                            }
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Negative Marking", color = SafarColors.Muted, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                SafarToolPill("NTPC (-1/3)", highlight = diagSetup.examStyle == "ntpc_2026" && diagSetup.hasNeg, onClick = { onUpdateDiagSetup(diagSetup.copy(examStyle = "ntpc_2026", hasNeg = true)) })
                                SafarToolPill("SSC (-1/4)", highlight = diagSetup.examStyle == "standard" && diagSetup.hasNeg, onClick = { onUpdateDiagSetup(diagSetup.copy(examStyle = "standard", hasNeg = true)) })
                                SafarToolPill("Off", highlight = !diagSetup.hasNeg, onClick = { onUpdateDiagSetup(diagSetup.copy(hasNeg = false)) })
                            }
                        }

                        SafarWhitePillButton(
                            text = "Start Mock Test",
                            onClick = onStartMockTest,
                            tag = "test_start_mock_btn",
                        )
                    }
                }
            }
        } else {
            item(key = "ext_mock_analyzer") {
                SafarExternalMockAnalyzerCard(
                    bank = bank,
                    lang = lang,
                    onOpenChapter = onOpenChapterRead,
                )
            }
        }

        if (pastReports.isNotEmpty()) {
            item {
                Text(
                    text = "Past Results",
                    color = SafarColors.Accent,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.fillMaxWidth().widthIn(max = 760.dp).padding(top = 6.dp),
                )
            }
            itemsIndexed(pastReports.take(10), key = { idx, r -> "rep_${idx}_${r.id}" }) { _, r ->
                val sc = if (r.score.isFinite()) r.score.roundToInt() else 0
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = SafarColors.Card,
                    border = BorderStroke(1.dp, SafarColors.Border),
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 760.dp)
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { onOpenReport(r.id) },
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${df.format(Date(r.ts))} · ${r.count} Qs",
                                color = SafarColors.Ink,
                                fontSize = (15.5f * zoom).sp,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "${r.correct} सही · ${r.wrong} गलत · ${r.accuracy}% सटीकता",
                                color = SafarColors.Muted,
                                fontSize = 12.5.sp,
                            )
                        }
                        Text(
                            text = "$sc / ${r.count}",
                            color = SafarColors.Accent,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Black,
                        )
                    }
                }
            }
        }

        item { Spacer(Modifier.height(20.dp)) }
    }
}

@Composable
private fun SubjectTestCard(
    subj: SscSubject,
    lang: String,
    questionCount: Int,
    hasNeg: Boolean,
    onStart: () -> Unit,
) {
    val zoom = LocalSafarZoom.current
    val primary = if (lang == "en" && subj.nameEn.isNotBlank()) subj.nameEn else safarCleanName(subj.name)
    val secondary = if (lang == "bi" && subj.nameEn.isNotBlank() && !subj.nameEn.equals(primary, ignoreCase = true)) subj.nameEn else ""

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = SafarColors.Card,
        border = BorderStroke(1.dp, SafarColors.Border),
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 760.dp)
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onStart)
            .testTag("test_subj_card_${subj.index}"),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.FactCheck,
                contentDescription = null,
                tint = SafarColors.Accent,
                modifier = Modifier.size(24.dp),
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = primary,
                    color = SafarColors.Ink,
                    fontSize = (16.5f * zoom).sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = buildString {
                        if (secondary.isNotBlank()) append("$secondary · ")
                        append("$questionCount Qs")
                        if (hasNeg) append(" · -1/3")
                    },
                    color = SafarColors.Muted,
                    fontSize = 12.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = SafarColors.SelBg,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = "Start", tint = SafarColors.Accent, modifier = Modifier.size(16.dp))
                    Text("शुरू", color = SafarColors.Accent, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold)
                }
            }
        }
    }
}
