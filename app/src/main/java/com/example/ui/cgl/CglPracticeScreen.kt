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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FiberNew
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.cgl.CglChapter
import com.example.data.cgl.CglStateSnapshot
import com.example.data.cgl.CglSubject
import com.example.data.cgl.NtpcWeaknessAnalyzer
import com.example.data.ssc.SscChapter
import com.example.viewmodel.SscTutorUiState

@Composable
fun CglPracticeScreen(
    state: CglStateSnapshot,
    sscState: SscTutorUiState,
    onAddOrUpdateChapter: (CglChapter) -> Unit,
    onToggleChapterDone: (String) -> Unit,
    onDeleteChapter: (String) -> Unit,
    onStartSmartPractice: (title: String, mode: String, si: Int?, gi: Int?, topic: String, difficulty: String, limit: Int, timedMin: Int) -> Unit,
    onStartChapterRecall: (si: Int, gi: Int) -> Unit,
    onOpenSafarQuiz: () -> Unit,
    onOpenMindMap: () -> Unit,
    onOpenAiTutor: () -> Unit,
    onOpenAuditHub: () -> Unit,
    onOpenPdfLibrary: () -> Unit,
    onOpenVocab: () -> Unit,
    onOpenAnalytics: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenCustomQuiz: () -> Unit,
    onOpenWeakHub: () -> Unit,
    onOpenRevisionNotes: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var mainTab by remember { mutableIntStateOf(0) } // 0 = Existing Question Bank, 1 = Planner Syllabus
    var selectedBankSubjIdx by remember { mutableIntStateOf(0) }
    var selectedSubject by remember { mutableStateOf(CglSubject.GA) }
    var editingChapter by remember { mutableStateOf<CglChapter?>(null) }
    var showAddChapter by remember { mutableStateOf(false) }
    var topicPickerChapter by remember { mutableStateOf<SscChapter?>(null) }

    val bank = sscState.bank
    val globalReport = remember(bank, sscState.progress) {
        NtpcWeaknessAnalyzer.analyze(bank, sscState.progress)
    }
    val bankSubjects = bank?.subjects.orEmpty()
    val safeBankIdx = selectedBankSubjIdx.coerceIn(0, (bankSubjects.size - 1).coerceAtLeast(0))
    val activeBankSubject = bankSubjects.getOrNull(safeBankIdx)
    val subjectReport = remember(bank, sscState.progress, safeBankIdx) {
        if (bank != null && activeBankSubject != null) {
            NtpcWeaknessAnalyzer.analyze(bank, sscState.progress, subjectFilterIndex = activeBankSubject.index)
        } else null
    }
    val chapPerfMap = remember(subjectReport) {
        subjectReport?.chapterPerfs?.associateBy { it.chapterIndex }.orEmpty()
    }

    val plannerChapters = remember(state.chapters, selectedSubject) {
        state.chapters.filter { it.subject == selectedSubject }
    }
    val plannerDone = plannerChapters.count { it.completed }
    val plannerFrac = if (plannerChapters.isNotEmpty()) plannerDone.toFloat() / plannerChapters.size else 0f
    val accent = Color(selectedSubject.colorHex)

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
                    Text("Smart Practice", color = CglColors.Text, fontSize = 22.sp, fontWeight = FontWeight.Black)
                    Text(
                        "${globalReport.totalQuestions} saved Qs · ${globalReport.attemptedQuestions} practiced · ${globalReport.accuracyPct}% acc",
                        color = CglColors.TextMuted,
                        fontSize = 12.5.sp,
                    )
                }
                if (mainTab == 1) {
                    IconButton(onClick = { showAddChapter = true }, modifier = Modifier.testTag("practice_add_chapter_btn")) {
                        Icon(Icons.Rounded.Add, contentDescription = "Add Chapter", tint = CglColors.Primary)
                    }
                }
            }
        }

        // Learning Studios Strip
        item {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                CglChip("Full Map", selected = true, accent = CglColors.Success, icon = Icons.Rounded.Quiz, onClick = onOpenSafarQuiz, tag = "open_safar_quiz_btn")
                CglChip("Search", accent = CglColors.Primary, icon = Icons.Rounded.Search, onClick = onOpenSearch, tag = "open_search_btn")
                CglChip("Custom Quiz", accent = CglColors.Secondary, icon = Icons.Rounded.Tune, onClick = onOpenCustomQuiz, tag = "open_custom_quiz_btn")
                CglChip("Weak Hub", accent = CglColors.Warning, icon = Icons.Rounded.WarningAmber, onClick = onOpenWeakHub, tag = "open_weak_hub_btn")
                CglChip("Notes", accent = CglColors.Primary, icon = Icons.Rounded.MenuBook, onClick = onOpenRevisionNotes, tag = "open_revision_notes_btn")
                CglChip("Mind Map", accent = CglColors.Secondary, icon = Icons.Rounded.Hub, onClick = onOpenMindMap, tag = "open_mindmap_btn")
                CglChip("Revision", accent = CglColors.Primary, icon = Icons.Rounded.MenuBook, onClick = onOpenVocab)
                CglChip("AI Tutor", accent = CglColors.Warning, icon = Icons.Rounded.AutoAwesome, onClick = onOpenAiTutor)
                CglChip("GK Audit", accent = CglColors.Primary, icon = Icons.Rounded.Shield, onClick = onOpenAuditHub)
                CglChip("PDFs", accent = CglColors.Secondary, icon = Icons.Rounded.PictureAsPdf, onClick = onOpenPdfLibrary)
                CglChip("Analytics", accent = CglColors.Success, icon = Icons.Rounded.BarChart, onClick = onOpenAnalytics)
            }
        }

        // Smart Practice Modes (existing question bank only — ZERO duplication!)
        item {
            CglSectionHeader("Instant Practice Modes (Existing Bank)")
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PracticeModeTile(
                        title = "Random Mix",
                        sub = "${globalReport.totalQuestions} Qs",
                        icon = Icons.Rounded.Shuffle,
                        accent = CglColors.Primary,
                        onClick = { onStartSmartPractice("Random Mix", "random", null, null, "", "", 25, 0) },
                        modifier = Modifier.weight(1f).testTag("practice_mode_random"),
                    )
                    PracticeModeTile(
                        title = "Incorrect",
                        sub = "${globalReport.wrongQids.size} Qs",
                        icon = Icons.Rounded.ErrorOutline,
                        accent = CglColors.Danger,
                        onClick = { onStartSmartPractice("Incorrect Practice", "wrong", null, null, "", "", 25, 0) },
                        modifier = Modifier.weight(1f).testTag("practice_mode_wrong"),
                    )
                    PracticeModeTile(
                        title = "Unattempted",
                        sub = "${globalReport.unattemptedCount} Qs",
                        icon = Icons.Rounded.FiberNew,
                        accent = CglColors.Secondary,
                        onClick = { onStartSmartPractice("Unattempted Qs", "unattempted", null, null, "", "", 25, 0) },
                        modifier = Modifier.weight(1f).testTag("practice_mode_unattempted"),
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PracticeModeTile(
                        title = "Bookmarked",
                        sub = "${globalReport.bookmarkedQids.size} Qs",
                        icon = Icons.Rounded.Bookmark,
                        accent = CglColors.Warning,
                        onClick = { onStartSmartPractice("Bookmarked Qs", "bookmarked", null, null, "", "", 25, 0) },
                        modifier = Modifier.weight(1f).testTag("practice_mode_bookmarked"),
                    )
                    PracticeModeTile(
                        title = "Timed 15m",
                        sub = "20 Qs · Exam",
                        icon = Icons.Rounded.Timer,
                        accent = CglColors.Primary,
                        onClick = { onStartSmartPractice("Timed Sprint", "random", null, null, "", "", 20, 15) },
                        modifier = Modifier.weight(1f).testTag("practice_mode_timed"),
                    )
                    PracticeModeTile(
                        title = "Revision",
                        sub = "${globalReport.dueSrsQids.size} due",
                        icon = Icons.Rounded.History,
                        accent = CglColors.Success,
                        onClick = { onStartSmartPractice("Due Revision", "revision", null, null, "", "", 25, 0) },
                        modifier = Modifier.weight(1f).testTag("practice_mode_revision"),
                    )
                }
                // Difficulty row
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val easyCnt = globalReport.difficultyCounts["easy"] ?: 0
                    val modCnt = globalReport.difficultyCounts["mod"] ?: 0
                    val hardCnt = globalReport.difficultyCounts["hard"] ?: 0
                    CglChip("Easy ($easyCnt)", accent = CglColors.Success, icon = Icons.Rounded.Speed, onClick = {
                        onStartSmartPractice("Easy Drill", "difficulty", null, null, "", "easy", 25, 0)
                    }, modifier = Modifier.weight(1f))
                    CglChip("Mod ($modCnt)", accent = CglColors.Warning, icon = Icons.Rounded.Speed, onClick = {
                        onStartSmartPractice("Moderate Drill", "difficulty", null, null, "", "mod", 25, 0)
                    }, modifier = Modifier.weight(1f))
                    CglChip("Hard ($hardCnt)", accent = CglColors.Danger, icon = Icons.Rounded.Speed, onClick = {
                        onStartSmartPractice("Hard Drill", "difficulty", null, null, "", "hard", 25, 0)
                    }, modifier = Modifier.weight(1f))
                }
            }
        }

        // Main Switch: Question Bank vs Editable Planner Syllabus
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CglChip("Question Bank (${bankSubjects.size})", selected = mainTab == 0, onClick = { mainTab = 0 }, modifier = Modifier.weight(1f))
                CglChip("Planner Chapters (${state.chapters.size})", selected = mainTab == 1, accent = CglColors.Secondary, onClick = { mainTab = 1 }, modifier = Modifier.weight(1f))
            }
        }

        if (mainTab == 0) {
            if (bankSubjects.isEmpty()) {
                item {
                    CglGlassCard {
                        CglEmptyState("Loading question bank...", "All existing subjects & chapters will appear here automatically.")
                    }
                }
            } else {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        bankSubjects.forEachIndexed { idx, s ->
                            CglChip(
                                label = "${s.name} (${s.questionCount})",
                                selected = idx == safeBankIdx,
                                accent = if (s.isComp) CglColors.Primary else CglColors.Success,
                                onClick = { selectedBankSubjIdx = idx },
                            )
                        }
                    }
                }

                if (activeBankSubject != null) {
                    val isCompSubj = activeBankSubject.isComp
                    item {
                        val sAcc = if (isCompSubj) CglColors.Primary else CglColors.Success
                        CglGlassCard(accent = sAcc, highlighted = true, contentPadding = 14.dp) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text(activeBankSubject.name, color = CglColors.Text, fontSize = 16.sp, fontWeight = FontWeight.Black)
                                    Text(
                                        "${activeBankSubject.questionCount} Qs · ${subjectReport?.attemptedQuestions ?: 0} practiced · ${subjectReport?.accuracyPct ?: 0}% acc",
                                        color = CglColors.TextMuted,
                                        fontSize = 12.sp,
                                    )
                                }
                                CglChip("Practice 25", selected = true, accent = sAcc, icon = Icons.Rounded.PlayArrow, onClick = {
                                    onStartSmartPractice(activeBankSubject.name, "random", activeBankSubject.index, null, "", "", 25, 0)
                                })
                            }
                        }
                    }

                    items(activeBankSubject.chapters, key = { "bank_${activeBankSubject.index}_${it.index}" }) { ch ->
                        val sAcc = if (isCompSubj) CglColors.Primary else CglColors.Success
                        val perf = chapPerfMap[ch.index]
                        val chColor = if (perf?.isWeak == true) CglColors.Warning else sAcc
                        CglGlassCard(accent = chColor, contentPadding = 13.dp) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(ch.name, color = CglColors.Text, fontSize = 14.5.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                        Text(
                                            buildString {
                                                append("${ch.questionCount} Qs")
                                                if (ch.topics.isNotEmpty()) append(" · ${ch.topics.size} topics")
                                                if (perf != null && perf.attemptedQuestions > 0) {
                                                    append(" · ${perf.accuracyPct}% acc")
                                                    if (perf.avgTimeSec > 0) append(" · ${perf.avgTimeSec}s/Q")
                                                }
                                            },
                                            color = CglColors.TextMuted,
                                            fontSize = 11.5.sp,
                                        )
                                    }
                                    if (perf?.isWeak == true) CglBadge("Weak", CglColors.Warning)
                                }
                                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    CglChip("Practice", selected = true, accent = chColor, onClick = {
                                        onStartSmartPractice(ch.name, "chapter", activeBankSubject.index, ch.index, "", "", ch.questionCount.coerceAtMost(30), 0)
                                    })
                                    if (ch.topics.isNotEmpty()) {
                                        CglChip("Topics (${ch.topics.size})", accent = CglColors.Secondary, onClick = {
                                            topicPickerChapter = ch
                                        })
                                    }
                                    CglChip("Timed 15m", accent = CglColors.Primary, onClick = {
                                        onStartSmartPractice("${ch.name} Timed", "chapter", activeBankSubject.index, ch.index, "", "", ch.questionCount.coerceAtMost(20), 15)
                                    })
                                    CglChip("Recall", accent = CglColors.Success, onClick = {
                                        onStartChapterRecall(activeBankSubject.index, ch.index)
                                    })
                                }
                            }
                        }
                    }
                }
            }
        } else {
            // Existing editable Planner Syllabus tab (1/2/3-day chapters)
            item {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    CglSubject.entries.forEach { s ->
                        CglChip(label = s.shortName, selected = selectedSubject == s, accent = Color(s.colorHex), onClick = { selectedSubject = s })
                    }
                }
            }
            item {
                CglGlassCard(accent = accent, highlighted = true, contentPadding = 16.dp) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        CglRingGauge(
                            progress = plannerFrac,
                            color = accent,
                            size = 62.dp,
                            strokeWidth = 6.dp,
                            centerLabel = "${(plannerFrac * 100).toInt()}%",
                            centerSub = "done",
                        )
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(selectedSubject.displayName, color = CglColors.Text, fontSize = 16.sp, fontWeight = FontWeight.Black)
                            Text("$plannerDone/${plannerChapters.size} chapters completed", color = CglColors.TextMuted, fontSize = 12.sp)
                        }
                    }
                }
            }
            items(plannerChapters, key = { it.id }) { ch ->
                CglGlassCard(
                    accent = if (ch.completed) CglColors.Success else if (ch.isWeak) CglColors.Warning else accent,
                    contentPadding = 13.dp,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        IconButton(onClick = { onToggleChapterDone(ch.id) }) {
                            Icon(
                                imageVector = if (ch.completed) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                contentDescription = "Complete Chapter",
                                tint = if (ch.completed) CglColors.Success else CglColors.TextMuted,
                            )
                        }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(ch.name, color = CglColors.Text, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                CglBadge("${ch.durationDays}d", accent)
                                CglBadge(
                                    when (ch.difficulty) { 1 -> "Easy"; 3 -> "Hard"; else -> "Med" },
                                    if (ch.difficulty == 3) CglColors.Danger else CglColors.Secondary,
                                )
                                if (ch.isWeak) CglBadge("Weak", CglColors.Warning)
                            }
                        }
                        IconButton(onClick = { editingChapter = ch }) {
                            Icon(Icons.Rounded.Edit, contentDescription = "Edit Chapter", tint = CglColors.TextMuted, modifier = Modifier.size(19.dp))
                        }
                        IconButton(onClick = { onDeleteChapter(ch.id) }) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete Chapter", tint = CglColors.TextDim, modifier = Modifier.size(19.dp))
                        }
                    }
                }
            }
        }
    }

    // Topic-wise practice picker using existing chapter topics
    val tChap = topicPickerChapter
    if (tChap != null) {
        AlertDialog(
            onDismissRequest = { topicPickerChapter = null },
            containerColor = CglColors.Surface,
            title = { Text(tChap.name, color = CglColors.Text, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Choose a topic to practice existing questions:", color = CglColors.TextMuted, fontSize = 12.sp)
                    tChap.topics.take(12).forEach { tp ->
                        CglGlassCard(
                            contentPadding = 11.dp,
                            onClick = {
                                onStartSmartPractice(tp.name, "topic", tChap.subjectIndex, tChap.index, tp.name, "", tp.questionCount.coerceAtMost(30), 0)
                                topicPickerChapter = null
                            },
                        ) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text(tp.name, color = CglColors.Text, fontSize = 13.sp, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                CglBadge("${tp.questionCount}Q", CglColors.Secondary)
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { topicPickerChapter = null }) { Text("Close", color = CglColors.Primary) } },
        )
    }

    val dialogTarget = editingChapter ?: if (showAddChapter) {
        CglChapter(subject = selectedSubject, name = "", isCustom = true)
    } else null
    if (dialogTarget != null) {
        var name by remember(dialogTarget.id) { mutableStateOf(dialogTarget.name) }
        var diff by remember(dialogTarget.id) { mutableIntStateOf(dialogTarget.difficulty) }
        var pri by remember(dialogTarget.id) { mutableIntStateOf(dialogTarget.priority) }
        var dur by remember(dialogTarget.id) { mutableIntStateOf(dialogTarget.durationDays) }
        AlertDialog(
            onDismissRequest = { editingChapter = null; showAddChapter = false },
            containerColor = CglColors.Surface,
            title = { Text(if (editingChapter != null) "Edit Chapter" else "Add Chapter", color = CglColors.Text, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Chapter Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Text("Duration", color = CglColors.TextMuted, fontSize = 12.5.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(1, 2, 3).forEach { d -> CglChip("${d} Day", selected = dur == d, onClick = { dur = d }) }
                    }
                    Text("Difficulty", color = CglColors.TextMuted, fontSize = 12.5.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(1 to "Easy", 2 to "Medium", 3 to "Hard").forEach { (v, lbl) -> CglChip(lbl, selected = diff == v, onClick = { diff = v }) }
                    }
                    Text("Priority (1–5)", color = CglColors.TextMuted, fontSize = 12.5.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        (1..5).forEach { p -> CglChip("$p", selected = pri == p, onClick = { pri = p }) }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (name.isNotBlank()) {
                        onAddOrUpdateChapter(dialogTarget.copy(name = name.trim(), difficulty = diff, priority = pri, durationDays = dur))
                        editingChapter = null
                        showAddChapter = false
                    }
                }) { Text("Save", color = CglColors.Primary, fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { editingChapter = null; showAddChapter = false }) { Text("Cancel", color = CglColors.TextMuted) } },
        )
    }
}

@Composable
private fun PracticeModeTile(
    title: String,
    sub: String,
    icon: ImageVector,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    CglGlassCard(accent = accent, onClick = onClick, contentPadding = 12.dp, modifier = modifier) {
        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
            Text(title, color = CglColors.Text, fontSize = 12.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(sub, color = CglColors.TextMuted, fontSize = 11.sp, maxLines = 1)
        }
    }
}
