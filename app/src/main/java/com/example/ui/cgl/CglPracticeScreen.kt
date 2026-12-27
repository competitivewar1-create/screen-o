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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Shield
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.cgl.CglChapter
import com.example.data.cgl.CglStateSnapshot
import com.example.data.cgl.CglSubject
import com.example.viewmodel.SscTutorUiState

@Composable
fun CglPracticeScreen(
    state: CglStateSnapshot,
    sscState: SscTutorUiState,
    onAddOrUpdateChapter: (CglChapter) -> Unit,
    onToggleChapterDone: (String) -> Unit,
    onDeleteChapter: (String) -> Unit,
    onOpenSafarQuiz: () -> Unit,
    onOpenMindMap: () -> Unit,
    onOpenAiTutor: () -> Unit,
    onOpenAuditHub: () -> Unit,
    onOpenPdfLibrary: () -> Unit,
    onOpenVocab: () -> Unit,
    onOpenAnalytics: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var selectedSubject by remember { mutableStateOf(CglSubject.GA) }
    var editingChapter by remember { mutableStateOf<CglChapter?>(null) }
    var showAddChapter by remember { mutableStateOf(false) }

    val subjectChapters = remember(state.chapters, selectedSubject) {
        state.chapters.filter { it.subject == selectedSubject }
    }
    val completedCount = subjectChapters.count { it.completed }
    val completionFrac = if (subjectChapters.isNotEmpty()) completedCount.toFloat() / subjectChapters.size else 0f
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
                Column {
                    Text("Practice & Subjects", color = CglColors.Text, fontSize = 22.sp, fontWeight = FontWeight.Black)
                    Text("Syllabi, 11,177 GK Qs, Mind Map & Tools", color = CglColors.TextMuted, fontSize = 12.5.sp)
                }
                IconButton(onClick = { showAddChapter = true }, modifier = Modifier.testTag("practice_add_chapter_btn")) {
                    Icon(Icons.Rounded.Add, contentDescription = "Add Chapter", tint = CglColors.Primary)
                }
            }
        }

        // Integrated Existing Mera Safar Study Tools Strip (Preserves 100% of prior work!)
        item {
            CglSectionHeader("Learning Studios")
            Spacer(Modifier.height(2.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                CglChip("GK Bank (${sscState.overallStats.totalQuestions})", selected = true, accent = CglColors.Success, icon = Icons.Rounded.Quiz, onClick = onOpenSafarQuiz, tag = "open_safar_quiz_btn")
                CglChip("Mind Map", accent = CglColors.Secondary, icon = Icons.Rounded.Hub, onClick = onOpenMindMap, tag = "open_mindmap_btn")
                CglChip("GK Facts SRS", accent = CglColors.Primary, icon = Icons.Rounded.MenuBook, onClick = onOpenVocab)
                CglChip("AI Tutor", accent = CglColors.Warning, icon = Icons.Rounded.AutoAwesome, onClick = onOpenAiTutor)
                CglChip("GK Audit", accent = CglColors.Primary, icon = Icons.Rounded.Shield, onClick = onOpenAuditHub)
                CglChip("PDF Reader", accent = CglColors.Secondary, icon = Icons.Rounded.PictureAsPdf, onClick = onOpenPdfLibrary)
                CglChip("Analytics", accent = CglColors.Success, icon = Icons.Rounded.BarChart, onClick = onOpenAnalytics)
            }
        }

        // 4 Subject Tabs
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                CglSubject.entries.forEach { s ->
                    CglChip(
                        label = s.shortName,
                        selected = selectedSubject == s,
                        accent = Color(s.colorHex),
                        onClick = { selectedSubject = s },
                        tag = "subject_tab_${s.id}",
                    )
                }
            }
        }

        // Subject Dashboard Hero
        item {
            CglGlassCard(accent = accent, highlighted = true, contentPadding = 16.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    CglRingGauge(
                        progress = completionFrac,
                        color = accent,
                        size = 64.dp,
                        strokeWidth = 6.dp,
                        centerLabel = "${(completionFrac * 100).toInt()}%",
                        centerSub = "done",
                    )
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(selectedSubject.displayName, color = CglColors.Text, fontSize = 17.sp, fontWeight = FontWeight.Black)
                        Text(
                            "$completedCount/${subjectChapters.size} chapters completed · ${subjectChapters.count { it.isWeak }} weak",
                            color = CglColors.TextMuted,
                            fontSize = 12.5.sp,
                        )
                        if (selectedSubject == CglSubject.GA) {
                            CglChip(
                                label = "Practice 11,177 GK Questions →",
                                selected = true,
                                accent = accent,
                                onClick = onOpenSafarQuiz,
                            )
                        }
                    }
                }
            }
        }

        item {
            CglSectionHeader("${selectedSubject.shortName} Chapters (${subjectChapters.size})", actionLabel = "+ Add", onAction = { showAddChapter = true })
        }

        items(subjectChapters, key = { it.id }) { ch ->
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
                        Text(ch.name, color = CglColors.Text, fontSize = 14.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            CglBadge("${ch.durationDays}d", accent)
                            CglBadge(
                                when (ch.difficulty) { 1 -> "Easy"; 3 -> "Hard"; else -> "Med" },
                                if (ch.difficulty == 3) CglColors.Danger else CglColors.Secondary,
                            )
                            if (ch.isWeak) CglBadge("Weak", CglColors.Warning)
                            if (ch.attempted > 0) Text("${ch.accuracyPct}%", color = CglColors.TextMuted, fontSize = 11.5.sp)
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
                        listOf(1 to "Easy", 2 to "Medium", 3 to "Hard").forEach { (v, lbl) ->
                            CglChip(lbl, selected = diff == v, onClick = { diff = v })
                        }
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
            dismissButton = {
                TextButton(onClick = { editingChapter = null; showAddChapter = false }) { Text("Cancel", color = CglColors.TextMuted) }
            },
        )
    }
}
