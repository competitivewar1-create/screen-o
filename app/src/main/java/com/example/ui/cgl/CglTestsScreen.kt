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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import com.example.data.cgl.CglMistakeCategory
import com.example.data.cgl.CglMistakeItem
import com.example.data.cgl.CglMockAnalysis
import com.example.data.cgl.CglStateSnapshot
import com.example.data.cgl.CglSubject
import com.example.data.cgl.cglFormatMinutes
import com.example.data.cgl.cglTodayIso

import com.example.data.ssc.Diag100Report
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun CglTestsScreen(
    state: CglStateSnapshot,
    inAppMockReports: List<Diag100Report>,
    wrongBankCount: Int,
    onLaunchInAppMock: () -> Unit,
    onLaunchCbtMock: (tier: Int) -> Unit,
    onOpenDiagReport: (String) -> Unit,
    onPracticeWrongQids: () -> Unit,
    onOpenFixes: () -> Unit,
    onAddMockAnalysis: (CglMockAnalysis) -> Unit,
    onDeleteMockAnalysis: (String) -> Unit,
    onImportMockRaw: (String) -> Result<CglMockAnalysis>,
    onAddMistake: (CglMistakeItem) -> Unit,
    onUpdateMistakeCategory: (String, CglMistakeCategory) -> Unit,
    onToggleMistakeResolved: (String) -> Unit,
    onDeleteMistake: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var activeTab by remember { mutableStateOf(0) } // 0 = Mocks, 1 = Mistake Notebook
    var selectedCategory by remember { mutableStateOf<CglMistakeCategory?>(null) }
    var showAddMock by remember { mutableStateOf(false) }
    var showImportDialog by remember { mutableStateOf(false) }
    var showAddMistake by remember { mutableStateOf(false) }
    var importFeedback by remember { mutableStateOf<String?>(null) }

    val filteredMistakes = remember(state.mistakes, selectedCategory) {
        if (selectedCategory == null) state.mistakes else state.mistakes.filter { it.category == selectedCategory }
    }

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
                    Text("Tests & Analysis", color = CglColors.Text, fontSize = 22.sp, fontWeight = FontWeight.Black)
                    Text("Mocks, 6-type mistake notebook & CSV/JSON import", color = CglColors.TextMuted, fontSize = 12.5.sp)
                }
                IconButton(onClick = { showImportDialog = true }, modifier = Modifier.testTag("tests_import_btn")) {
                    Icon(Icons.Rounded.FileUpload, contentDescription = "Import Mock Data", tint = CglColors.Secondary)
                }
            }
        }

        // Launch RRB NTPC CBT-1 / CBT-2 / Sprint using EXISTING question bank
        item {
            CglGlassCard(accent = CglColors.Primary, highlighted = true, contentPadding = 16.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("RRB NTPC Mock Engine", color = CglColors.Text, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        Text(
                            "${inAppMockReports.size} reports saved · Timer, Palette, Mark for Review & -⅓ marking",
                            color = CglColors.TextMuted,
                            fontSize = 12.sp,
                        )
                    }
                    Button(
                        onClick = onLaunchInAppMock,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = CglColors.Primary, contentColor = Color.White),
                        modifier = Modifier.testTag("launch_inapp_mock_btn"),
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.size(4.dp))
                        Text("Custom", fontWeight = FontWeight.Bold)
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CglChip("CBT-1 · 100Q", selected = true, accent = CglColors.Success, onClick = { onLaunchCbtMock(1) }, modifier = Modifier.weight(1f), tag = "launch_cbt1_btn")
                    CglChip("CBT-2 · 120Q", selected = true, accent = CglColors.Secondary, onClick = { onLaunchCbtMock(2) }, modifier = Modifier.weight(1f), tag = "launch_cbt2_btn")
                    CglChip("Sprint · 50Q", accent = CglColors.Warning, onClick = { onLaunchCbtMock(0) }, modifier = Modifier.weight(1f), tag = "launch_sprint_btn")
                }
            }
        }

        // Tabs: Mock Analysis | Mistake Notebook
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CglChip("Mocks (${inAppMockReports.size + state.mockAnalyses.size})", selected = activeTab == 0, onClick = { activeTab = 0 }, modifier = Modifier.weight(1f))
                CglChip("Mistakes (${state.mistakes.size})", selected = activeTab == 1, accent = CglColors.Danger, onClick = { activeTab = 1 }, modifier = Modifier.weight(1f))
            }
        }

        if (importFeedback != null) {
            item {
                CglGlassCard(accent = CglColors.Success, contentPadding = 12.dp, onClick = { importFeedback = null }) {
                    Text(importFeedback!!, color = CglColors.Text, fontSize = 12.5.sp)
                }
            }
        }

        if (activeTab == 0) {
            item {
                Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CglChip("+ Log Mock", selected = true, accent = CglColors.Secondary, icon = Icons.Rounded.Add, onClick = { showAddMock = true })
                    CglChip("Fix Mistakes Pack", accent = CglColors.Danger, icon = Icons.Rounded.Build, onClick = onOpenFixes, tag = "tests_fix_mistakes_pack_btn")
                    CglChip("Import CSV / JSON", accent = CglColors.Primary, icon = Icons.Rounded.FileUpload, onClick = { showImportDialog = true })
                }
            }

            if (state.mockAnalyses.size >= 2) {
                item {
                    val ordered = state.mockAnalyses.take(8).reversed()
                    CglGlassCard(contentPadding = 15.dp) {
                        CglSectionHeader("Score Trend")
                        CglTrendLineChart(
                            labels = ordered.map { it.dateIso.takeLast(5) },
                            values = ordered.map { it.scoredMarks.toFloat() },
                            color = CglColors.Secondary,
                        )
                    }
                }
            }

            if (inAppMockReports.isNotEmpty()) {
                item { CglSectionHeader("In-App CBT Reports (${inAppMockReports.size})") }
                items(inAppMockReports, key = { "inapp_${it.id}" }) { rep ->
                    val dateStr = remember(rep.ts) {
                        SimpleDateFormat("dd MMM · HH:mm", Locale.getDefault()).format(Date(rep.ts))
                    }
                    CglGlassCard(
                        accent = CglColors.Success,
                        contentPadding = 14.dp,
                        onClick = { onOpenDiagReport(rep.id) },
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("NTPC ${rep.count}Q Mock · $dateStr", color = CglColors.Text, fontSize = 14.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("Tap for full scorecard, subject & chapter analysis", color = CglColors.TextMuted, fontSize = 11.5.sp)
                            }
                            CglBadge("${"%.1f".format(rep.score)} / ${(rep.count * rep.perQ).toInt()}", CglColors.Success)
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            CglBadge("✓ ${rep.correct}", CglColors.Success)
                            CglBadge("✕ ${rep.wrong}", CglColors.Danger)
                            CglBadge("– ${rep.skipped}", CglColors.TextMuted)
                            CglBadge("${rep.accuracy}% acc", CglColors.Primary)
                            CglBadge(cglFormatMinutes(rep.timeSec / 60), CglColors.Secondary)
                        }
                    }
                }
            }

            if (wrongBankCount > 0) {
                item {
                    CglGlassCard(accent = CglColors.Danger, onClick = onPracticeWrongQids, contentPadding = 13.dp) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("$wrongBankCount Wrong Bank Questions Ready to Rescue", color = CglColors.Text, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                            CglBadge("Practice →", CglColors.Danger)
                        }
                    }
                }
            }

            if (state.mockAnalyses.isEmpty() && inAppMockReports.isEmpty()) {
                item {
                    CglGlassCard {
                        CglEmptyState(
                            title = "No mock tests analyzed yet",
                            subtitle = "Launch CBT-1 (100Q) or CBT-2 (120Q) from your existing bank, log a score manually, or import CSV/JSON.",
                            icon = Icons.Rounded.Assessment,
                            actionLabel = "Start CBT-1 Mock",
                            onAction = { onLaunchCbtMock(1) },
                        )
                    }
                }
            } else if (state.mockAnalyses.isNotEmpty()) {
                item { CglSectionHeader("Logged / Imported Mocks (${state.mockAnalyses.size})") }
                items(state.mockAnalyses, key = { it.id }) { m ->
                    CglGlassCard(accent = CglColors.Secondary, contentPadding = 14.dp) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(m.title, color = CglColors.Text, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("${m.dateIso} · ${m.source} · ${cglFormatMinutes(m.totalTimeSec / 60)}", color = CglColors.TextMuted, fontSize = 11.5.sp)
                            }
                            CglBadge("${"%.1f".format(m.scoredMarks)} / ${m.totalMarks.toInt()}", CglColors.Secondary)
                            IconButton(onClick = { onDeleteMockAnalysis(m.id) }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete Mock", tint = CglColors.TextDim, modifier = Modifier.size(19.dp))
                            }
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            CglBadge("✓ ${m.correct}", CglColors.Success)
                            CglBadge("✕ ${m.incorrect}", CglColors.Danger)
                            CglBadge("– ${m.unattempted}", CglColors.TextMuted)
                            CglBadge("${m.accuracyPct}% acc", CglColors.Primary)
                        }
                        if (m.notes.isNotBlank()) {
                            Text(m.notes, color = CglColors.TextMuted, fontSize = 12.5.sp)
                        }
                    }
                }
            }
        } else {
            // Mistake Notebook Tab (6 exact categories!)
            item {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("6-Category Mistake Notebook", color = CglColors.Text, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    CglChip("+ Add Mistake", selected = true, accent = CglColors.Danger, icon = Icons.Rounded.Add, onClick = { showAddMistake = true })
                }
            }
            item {
                Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    CglChip("All (${state.mistakes.size})", selected = selectedCategory == null, onClick = { selectedCategory = null })
                    CglMistakeCategory.entries.forEach { cat ->
                        val cnt = state.mistakes.count { it.category == cat }
                        CglChip("${cat.label} ($cnt)", selected = selectedCategory == cat, accent = Color(cat.colorHex), onClick = { selectedCategory = cat })
                    }
                }
            }
            if (filteredMistakes.isEmpty()) {
                item {
                    CglGlassCard {
                        CglEmptyState(
                            title = "No mistakes in this category",
                            subtitle = "Log tricky mock questions with the root cause (Conceptual, Calculation, Silly, Time, Guesswork, or Knowledge Gap).",
                            actionLabel = "Add Mistake",
                            onAction = { showAddMistake = true },
                        )
                    }
                }
            } else {
                items(filteredMistakes, key = { it.id }) { mi ->
                    val catColor = Color(mi.category.colorHex)
                    CglGlassCard(accent = if (mi.resolved) CglColors.Success else catColor, contentPadding = 14.dp) {
                        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            IconButton(onClick = { onToggleMistakeResolved(mi.id) }) {
                                Icon(
                                    imageVector = if (mi.resolved) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                    contentDescription = "Resolve Mistake",
                                    tint = if (mi.resolved) CglColors.Success else CglColors.TextMuted,
                                )
                            }
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(mi.questionText, color = CglColors.Text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                                if (mi.selectedAnswer.isNotBlank() || mi.correctAnswer.isNotBlank()) {
                                    Text(
                                        "You: ${mi.selectedAnswer.ifBlank { "-" }}  •  Correct: ${mi.correctAnswer}",
                                        color = CglColors.Success,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                }
                                if (mi.detailedSolution.isNotBlank()) {
                                    Text(mi.detailedSolution, color = CglColors.TextMuted, fontSize = 12.sp, lineHeight = 17.sp)
                                }
                                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    CglBadge(mi.subject.shortName, Color(mi.subject.colorHex))
                                    CglMistakeCategory.entries.forEach { cat ->
                                        CglChip(
                                            label = cat.label.substringBefore(" "),
                                            selected = mi.category == cat,
                                            accent = Color(cat.colorHex),
                                            onClick = { onUpdateMistakeCategory(mi.id, cat) },
                                        )
                                    }
                                }
                            }
                            IconButton(onClick = { onDeleteMistake(mi.id) }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete Mistake", tint = CglColors.TextDim, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddMock) {
        var title by remember { mutableStateOf("") }
        var total by remember { mutableStateOf("100") }
        var score by remember { mutableStateOf("") }
        var correct by remember { mutableStateOf("") }
        var wrong by remember { mutableStateOf("") }
        var unatt by remember { mutableStateOf("") }
        var timeMin by remember { mutableStateOf("90") }
        var notes by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddMock = false },
            containerColor = CglColors.Surface,
            title = { Text("Log Mock Analysis", color = CglColors.Text, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(title, { title = it }, label = { Text("Mock Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(score, { score = it }, label = { Text("Score") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(total, { total = it }, label = { Text("Total") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(correct, { correct = it }, label = { Text("Right") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(wrong, { wrong = it }, label = { Text("Wrong") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(unatt, { unatt = it }, label = { Text("Skip") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    OutlinedTextField(timeMin, { timeMin = it }, label = { Text("Time (min)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(notes, { notes = it }, label = { Text("Key takeaway") }, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (title.isNotBlank()) {
                        onAddMockAnalysis(
                            CglMockAnalysis(
                                title = title.trim(),
                                dateIso = cglTodayIso(),
                                totalMarks = total.toDoubleOrNull() ?: 100.0,
                                scoredMarks = score.toDoubleOrNull() ?: 0.0,
                                correct = correct.toIntOrNull() ?: 0,
                                incorrect = wrong.toIntOrNull() ?: 0,
                                unattempted = unatt.toIntOrNull() ?: 0,
                                totalTimeSec = (timeMin.toIntOrNull() ?: 90) * 60,
                                source = "MANUAL",
                                notes = notes.trim(),
                            )
                        )
                        showAddMock = false
                    }
                }) { Text("Save", color = CglColors.Primary, fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { showAddMock = false }) { Text("Cancel", color = CglColors.TextMuted) } },
        )
    }

    if (showImportDialog) {
        var raw by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showImportDialog = false },
            containerColor = CglColors.Surface,
            title = { Text("Import External Mock Data", color = CglColors.Text, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Testbook does not expose an automatic public API. Paste exported CSV or JSON below to import any mock result cleanly:\n\nCSV: Title,YYYY-MM-DD,Total,Score,Correct,Wrong,Unatt,TimeMin",
                        color = CglColors.TextMuted,
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                    )
                    OutlinedTextField(
                        value = raw,
                        onValueChange = { raw = it },
                        placeholder = { Text("NTPC Mock 1,2026-12-27,100,76.5,82,12,6,85") },
                        minLines = 4,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val res = onImportMockRaw(raw)
                    importFeedback = res.fold(
                        onSuccess = { "Imported '${it.title}' (${it.scoredMarks}/${it.totalMarks.toInt()})." },
                        onFailure = { "Import failed: ${it.message}" },
                    )
                    showImportDialog = false
                }) { Text("Import", color = CglColors.Primary, fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { showImportDialog = false }) { Text("Cancel", color = CglColors.TextMuted) } },
        )
    }

    if (showAddMistake) {
        var qText by remember { mutableStateOf("") }
        var selAns by remember { mutableStateOf("") }
        var corAns by remember { mutableStateOf("") }
        var sol by remember { mutableStateOf("") }
        var subj by remember { mutableStateOf(CglSubject.GA) }
        var cat by remember { mutableStateOf(CglMistakeCategory.CONCEPTUAL) }
        AlertDialog(
            onDismissRequest = { showAddMistake = false },
            containerColor = CglColors.Surface,
            title = { Text("Add to Mistake Notebook", color = CglColors.Text, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(qText, { qText = it }, label = { Text("Question / Concept") }, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(selAns, { selAns = it }, label = { Text("Your Ans") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(corAns, { corAns = it }, label = { Text("Correct Ans") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    OutlinedTextField(sol, { sol = it }, label = { Text("Detailed Solution") }, modifier = Modifier.fillMaxWidth())
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        CglSubject.entries.forEach { s -> CglChip(s.shortName, selected = subj == s, accent = Color(s.colorHex), onClick = { subj = s }) }
                    }
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        CglMistakeCategory.entries.forEach { c -> CglChip(c.label.substringBefore(" "), selected = cat == c, accent = Color(c.colorHex), onClick = { cat = c }) }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (qText.isNotBlank() && corAns.isNotBlank()) {
                        onAddMistake(
                            CglMistakeItem(
                                subject = subj,
                                questionText = qText.trim(),
                                selectedAnswer = selAns.trim(),
                                correctAnswer = corAns.trim(),
                                detailedSolution = sol.trim(),
                                category = cat,
                            )
                        )
                        showAddMistake = false
                    }
                }) { Text("Save", color = CglColors.Primary, fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { showAddMistake = false }) { Text("Cancel", color = CglColors.TextMuted) } },
        )
    }
}
