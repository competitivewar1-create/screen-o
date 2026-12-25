package com.example.ui.ssc

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.ssc.Diag100SetupConfig
import com.example.data.ssc.SscSubScreen
import com.example.ui.theme.StudioSage
import com.example.ui.theme.TerracottaSecondary
import com.example.viewmodel.SscTutorUiState
import com.example.viewmodel.SscTutorViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SscDiag100SetupScreen(
    state: SscTutorUiState,
    viewModel: SscTutorViewModel,
) {
    val cfg = state.diagSetup
    val history = state.progress.diagReports

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.EmojiEvents, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Column {
                            Text("100-Marks Full Diagnostic Test", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text("Test k baad Gemini AI batayega ki Ab Kya Padhna Hai!", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }

                    Text("Exam Pattern & Level", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = cfg.examStyle == "ntpc_2026",
                            onClick = { viewModel.updateDiagSetup(cfg.copy(examStyle = "ntpc_2026")) },
                            label = { Text("🔥 NTPC 2026 CBT (-1/3)") },
                            modifier = Modifier.testTag("diag_style_ntpc")
                        )
                        FilterChip(
                            selected = cfg.examStyle == "standard",
                            onClick = { viewModel.updateDiagSetup(cfg.copy(examStyle = "standard")) },
                            label = { Text("Standard SSC (-25%)") },
                            modifier = Modifier.testTag("diag_style_std")
                        )
                    }

                    Text("Question Format", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    val time100 = if (cfg.examStyle == "ntpc_2026") "90 min" else "60 min"
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = cfg.count == 50,
                            onClick = { viewModel.updateDiagSetup(cfg.copy(count = 50)) },
                            label = { Text("50Q × 2 Marks (45 min)") },
                            modifier = Modifier.testTag("diag_cfg_50")
                        )
                        FilterChip(
                            selected = cfg.count == 100,
                            onClick = { viewModel.updateDiagSetup(cfg.copy(count = 100)) },
                            label = { Text("100Q × 1 Mark ($time100)") },
                            modifier = Modifier.testTag("diag_cfg_100")
                        )
                    }

                    Text("Section Scope", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = cfg.scope == "mix",
                            onClick = { viewModel.updateDiagSetup(cfg.copy(scope = "mix")) },
                            label = { Text("GK + CA + Computer") },
                            modifier = Modifier.testTag("diag_scope_mix")
                        )
                        FilterChip(
                            selected = cfg.scope == "gk",
                            onClick = { viewModel.updateDiagSetup(cfg.copy(scope = "gk")) },
                            label = { Text("GK Only") }
                        )
                        FilterChip(
                            selected = cfg.scope == "comp",
                            onClick = { viewModel.updateDiagSetup(cfg.copy(scope = "comp")) },
                            label = { Text("Computer Only") }
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val negTxt = if (cfg.examStyle == "ntpc_2026") "Negative Marking (-1/3rd NTPC)" else "Negative Marking (-25%)"
                        Text(negTxt, style = MaterialTheme.typography.bodyMedium)
                        Switch(
                            checked = cfg.hasNeg,
                            onCheckedChange = { viewModel.updateDiagSetup(cfg.copy(hasNeg = it)) }
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Countdown Timer", style = MaterialTheme.typography.bodyMedium)
                        Switch(
                            checked = cfg.hasTimer,
                            onCheckedChange = { viewModel.updateDiagSetup(cfg.copy(hasTimer = it)) }
                        )
                    }

                    Button(
                        onClick = viewModel::startDiag100Test,
                        enabled = !state.isPreparingQuiz,
                        shape = RoundedCornerShape(16.dp),
                        contentPadding = PaddingValues(vertical = 14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("diag_start_exam_btn")
                    ) {
                        if (state.isPreparingQuiz) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Default.EmojiEvents, contentDescription = null, modifier = Modifier.size(18.dp))
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(
                            if (state.isPreparingQuiz) "Preparing Test..." else
                                if (cfg.examStyle == "ntpc_2026") "Start NTPC 2026 Test" else "Start 100-Marks Test",
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        if (history.isNotEmpty()) {
            item {
                Text("Score History (${history.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            }
            item {
                // Visual Bar Chart of Recent Scores
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(120.dp)
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        history.take(7).reversed().forEach { rec ->
                            val frac = (rec.score / 100.0).toFloat().coerceIn(0.05f, 1f)
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Bottom,
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { viewModel.openDiagReport(rec.id) }
                            ) {
                                Text(
                                    text = rec.score.toInt().toString(),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(Modifier.height(4.dp))
                                Box(
                                    modifier = Modifier
                                        .width(22.dp)
                                        .height((68f * frac).dp)
                                        .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp))
                                        .background(if (rec.score >= 70) StudioSage else MaterialTheme.colorScheme.primary)
                                )
                            }
                        }
                    }
                }
            }
            items(history, key = { it.id }) { rec ->
                val dateTxt = remember(rec.ts) {
                    SimpleDateFormat("dd MMM, hh:mm a", Locale.US).format(Date(rec.ts))
                }
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { viewModel.openDiagReport(rec.id) }
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${rec.score} / 100 Marks", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(
                                "${rec.scope.uppercase()} • ${rec.count}Q • Acc ${rec.accuracy}% • $dateTxt",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        TextButton(onClick = { viewModel.openDiagReport(rec.id) }) {
                            Text("Report")
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SscDiag100ExamScreen(
    state: SscTutorUiState,
    viewModel: SscTutorViewModel,
) {
    val exam = state.activeDiagExam ?: return
    val item = exam.items.getOrNull(exam.currentIndex) ?: return
    var showGrid by remember { mutableStateOf(false) }
    var showSubmitConfirm by remember { mutableStateOf(false) }

    LaunchedEffect(exam.currentIndex, state.lang) {
        viewModel.prefetchTranslationForActiveAndNext(exam.items, exam.currentIndex)
    }

    val mins = exam.remainingSeconds / 60
    val secs = exam.remainingSeconds % 60
    val timerText = String.format(Locale.US, "%02d:%02d", mins, secs)
    val selectedOrig = exam.answers[exam.currentIndex]
    val isMarked = exam.currentIndex in exam.markedReview
    val hasPair = viewModel.hasPairedLanguage(item.id)
    val secPrompt = viewModel.getSecondaryPrompt(item.id, item.prompt)
    val secOptions = viewModel.getSecondaryOptions(item.id, item.options)

    Column(modifier = Modifier.fillMaxSize()) {
        // Sticky Exam Status Header
        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Q ${exam.currentIndex + 1} / ${exam.items.size} • Ans ${exam.answers.size}",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (exam.hasTimer) {
                        Icon(
                            Icons.Default.Timer,
                            contentDescription = "Time left",
                            tint = if (exam.remainingSeconds < 300) TerracottaSecondary else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = timerText,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (exam.remainingSeconds < 300) TerracottaSecondary else MaterialTheme.colorScheme.onSurface
                        )
                    }
                    IconButton(onClick = { showGrid = !showGrid }) {
                        Icon(Icons.Default.GridView, contentDescription = "Toggle question grid")
                    }
                    TextButton(
                        onClick = { showSubmitConfirm = true },
                        modifier = Modifier.testTag("diag_submit_btn")
                    ) {
                        Text("Submit", fontWeight = FontWeight.ExtraBold)
                    }
                }
            }
        }

        AnimatedVisibility(visible = showGrid) {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(10.dp),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
            ) {
                FlowRow(
                    modifier = Modifier.padding(10.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    exam.items.indices.forEach { idx ->
                        val ans = exam.answers.containsKey(idx)
                        val mk = idx in exam.markedReview
                        val cur = idx == exam.currentIndex
                        val bg = when {
                            cur -> MaterialTheme.colorScheme.primary
                            mk -> TerracottaSecondary
                            ans -> StudioSage
                            else -> MaterialTheme.colorScheme.surfaceVariant
                        }
                        val fg = if (cur || mk || ans) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(34.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(bg)
                                .clickable {
                                    viewModel.jumpToDiagQuestion(idx)
                                    showGrid = false
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text("${idx + 1}", style = MaterialTheme.typography.labelSmall, color = fg, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (item.isComp) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.secondaryContainer
                    ) {
                        val patternTag = if (exam.examStyle == "ntpc_2026") " • NTPC -1/3" else ""
                        Text(
                            text = (if (item.isComp) "Computer • ${item.sectionLabel}" else "GK • ${item.sectionLabel}") + patternTag,
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    if (!hasPair) {
                        SscTranslatePill(
                            label = "HI / EN",
                            isTranslating = item.id in state.translatingIds,
                            onClick = { viewModel.translateQuestionById(item.id) }
                        )
                    }
                }
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = item.prompt,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    if (secPrompt != null) {
                        Text(
                            text = secPrompt,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            items(item.shuffledOrder.withIndex().toList(), key = { "${exam.currentIndex}_${it.value}" }) { (pos, origIdx) ->
                val isSelected = selectedOrig == origIdx
                val optText = item.options.getOrNull(origIdx).orEmpty()
                val secOptText = secOptions?.getOrNull(origIdx)?.takeIf { it.isNotBlank() && !it.equals(optText, ignoreCase = true) }
                val letter = ('A' + pos).toString()
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                    border = BorderStroke(
                        width = if (isSelected) 2.dp else 1.dp,
                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { viewModel.selectDiagAnswer(exam.currentIndex, origIdx) }
                        .testTag("diag_opt_$pos")
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = letter,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(optText, style = MaterialTheme.typography.bodyMedium)
                            if (secOptText != null) {
                                Text(secOptText, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }

        // Bottom Navigation Controls
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 3.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = { viewModel.jumpToDiagQuestion(exam.currentIndex - 1) },
                    enabled = exam.currentIndex > 0,
                    shape = RoundedCornerShape(12.dp)
                ) { Text("Prev") }

                IconButton(onClick = { viewModel.toggleDiagReviewMark(exam.currentIndex) }) {
                    Icon(
                        Icons.Default.Flag,
                        contentDescription = "Mark for review",
                        tint = if (isMarked) TerracottaSecondary else MaterialTheme.colorScheme.outline
                    )
                }

                TextButton(
                    onClick = { viewModel.clearDiagAnswer(exam.currentIndex) },
                    enabled = selectedOrig != null
                ) { Text("Clear") }

                Spacer(Modifier.weight(1f))

                if (exam.currentIndex < exam.items.lastIndex) {
                    Button(
                        onClick = { viewModel.jumpToDiagQuestion(exam.currentIndex + 1) },
                        shape = RoundedCornerShape(12.dp)
                    ) { Text("Next") }
                } else {
                    Button(
                        onClick = { showSubmitConfirm = true },
                        shape = RoundedCornerShape(12.dp)
                    ) { Text("Finish") }
                }
            }
        }
    }

    if (showSubmitConfirm) {
        AlertDialog(
            onDismissRequest = { showSubmitConfirm = false },
            title = { Text("Submit 100-Marks Test?") },
            text = {
                Text("Answered: ${exam.answers.size}/${exam.items.size} • Unanswered: ${exam.items.size - exam.answers.size}. Submit karne par AI Report + Fix Card turant banega.")
            },
            confirmButton = {
                Button(onClick = {
                    showSubmitConfirm = false
                    viewModel.submitDiag100Exam()
                }) { Text("Submit & Analyze") }
            },
            dismissButton = {
                TextButton(onClick = { showSubmitConfirm = false }) { Text("Keep Going") }
            }
        )
    }
}

@Composable
fun SscDiag100ReportScreen(
    state: SscTutorUiState,
    viewModel: SscTutorViewModel,
) {
    val report = state.progress.diagReports.firstOrNull { it.id == state.viewedReportId }
        ?: state.progress.diagReports.firstOrNull()
    val bank = state.bank ?: return
    if (report == null) {
        Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            Text("No report found yet.")
        }
        return
    }
    val rx = report.aiRx
    val isAnalyzing = state.isAnalyzingDiagId == report.id
    var reviewFilter by remember { mutableStateOf("bad") }
    val ringColor = if (report.score >= 70) StudioSage else if (report.score >= 45) MaterialTheme.colorScheme.primary else TerracottaSecondary
    val trackColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Score Ring Hero
        item {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.22f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(136.dp)) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val stroke = Stroke(width = 14.dp.toPx(), cap = StrokeCap.Round)
                            drawArc(color = trackColor, startAngle = 0f, sweepAngle = 360f, useCenter = false, style = stroke)
                            val sweep = ((report.score / 100.0).toFloat().coerceIn(0f, 1f)) * 360f
                            drawArc(color = ringColor, startAngle = -90f, sweepAngle = sweep, useCenter = false, style = stroke)
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "${report.score}",
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = ringColor
                            )
                            Text("out of 100", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        ReportPill("Correct", report.correct.toString(), StudioSage)
                        ReportPill("Wrong", report.wrong.toString(), TerracottaSecondary)
                        ReportPill("Skip", report.skipped.toString(), MaterialTheme.colorScheme.onSurfaceVariant)
                        ReportPill("Acc", "${report.accuracy}%", MaterialTheme.colorScheme.primary)
                    }

                    if (report.gk.total > 0 || report.comp.total > 0) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            if (report.gk.total > 0) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Column(Modifier.padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text("GK Section", style = MaterialTheme.typography.labelSmall)
                                        Text("${report.gk.score}/${report.gk.maxMarks}", fontWeight = FontWeight.Bold)
                                        Text("Acc ${report.gk.accuracy}%", style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                            if (report.comp.total > 0) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Column(Modifier.padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text("Computer", style = MaterialTheme.typography.labelSmall)
                                        Text("${report.comp.score}/${report.comp.maxMarks}", fontWeight = FontWeight.Bold)
                                        Text("Acc ${report.comp.accuracy}%", style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                        }
                    }

                    Button(
                        onClick = { viewModel.navigateTo(SscSubScreen.FIXES) },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("diag_report_open_fixes_btn")
                    ) {
                        Icon(Icons.Default.Build, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Open Fix Report Card (${report.wrong + report.skipped} Ready)", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Gemini AI Prescription Card
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text("Ab Kya Padhna Hai? (AI Plan)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        }
                        IconButton(onClick = { viewModel.generateDiag100AiRx(report) }, enabled = !isAnalyzing) {
                            Icon(Icons.Default.Refresh, contentDescription = "Refresh AI analysis")
                        }
                    }

                    if (isAnalyzing) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                            Text("Gemini aapka test analyze kar raha hai...", style = MaterialTheme.typography.bodySmall)
                        }
                    } else if (!state.diagAiError.isNullOrBlank()) {
                        Text(state.diagAiError.orEmpty(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                        OutlinedButton(onClick = { viewModel.generateDiag100AiRx(report) }) { Text("Retry AI Analysis") }
                    } else if (rx != null) {
                        if (rx.headline.isNotBlank()) {
                            Text(rx.headline, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
                        }
                        if (rx.marksToTarget.isNotBlank()) {
                            Text("Target 80+: ${rx.marksToTarget}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                        }
                        if (rx.verdict.isNotBlank()) {
                            Text(rx.verdict, style = MaterialTheme.typography.bodySmall)
                        }
                        if (rx.mustStudyNow.isNotEmpty()) {
                            Text("Sabse Pehle Ye Padho:", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = TerracottaSecondary)
                            rx.mustStudyNow.forEach { p ->
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text("${p.priority} • ${p.topic}", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                                        if (p.why.isNotBlank()) Text(p.why, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        if (p.howToStudy.isNotBlank()) Text("Tip: ${p.howToStudy}", style = MaterialTheme.typography.bodySmall, color = StudioSage)
                                    }
                                }
                            }
                        }
                        if (rx.easyBoosters.isNotEmpty()) {
                            Text("Quick +Marks Boosters:", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = StudioSage)
                            rx.easyBoosters.forEach { b -> Text("• $b", style = MaterialTheme.typography.bodySmall) }
                        }
                        if (rx.computerAdvice.isNotBlank()) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Computer Advice: ${rx.computerAdvice}", style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(10.dp))
                            }
                        }
                        if (rx.weekPlan.isNotEmpty()) {
                            Text("7-Day Roadmap:", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                            rx.weekPlan.forEach { d ->
                                Text("• ${d.day}: ${d.focus}", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    } else {
                        Button(onClick = { viewModel.generateDiag100AiRx(report) }) {
                            Text("Generate AI Study Plan")
                        }
                    }
                }
            }
        }

        // Subject Accuracy Bars
        if (report.subjects.isNotEmpty()) {
            item { Text("Subject Breakdown", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold) }
            items(report.subjects, key = { "rs_${it.si}" }) { s ->
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(s.name, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                        Text("${s.score}/${s.maxMarks} (${s.accuracy}%)", style = MaterialTheme.typography.bodySmall)
                    }
                    LinearProgressIndicator(
                        progress = { (s.accuracy / 100f).coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape),
                        color = if (s.accuracy >= 70) StudioSage else if (s.accuracy >= 45) MaterialTheme.colorScheme.primary else TerracottaSecondary
                    )
                }
            }
        }

        // Review Questions
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = reviewFilter == "bad", onClick = { reviewFilter = "bad" }, label = { Text("Wrong (${report.wrong})") })
                FilterChip(selected = reviewFilter == "skip", onClick = { reviewFilter = "skip" }, label = { Text("Skip (${report.skipped})") })
                FilterChip(selected = reviewFilter == "all", onClick = { reviewFilter = "all" }, label = { Text("All (${report.review.size})") })
            }
        }
        val filteredRev = report.review.filter { reviewFilter == "all" || it.status == reviewFilter }
        items(filteredRev, key = { "rev_${it.id}" }) { r ->
            val rawQ = bank.byId[r.id] ?: return@items
            val q = viewModel.getDisplayQuestion(rawQ)
            val depth = state.aiExplainActiveDepth[q.id] ?: "simple"
            val cache = state.progress.aiExplainCache[q.id]
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    val secPrompt = viewModel.getSecondaryPrompt(q.id, q.prompt)
                    val secExp = viewModel.getSecondaryExplanation(q.id, listOf(q.explanation, q.detail).filter(String::isNotBlank).joinToString(" • "))
                    val hasPair = viewModel.hasPairedLanguage(q.id)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
                        Text(q.prompt, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        if (!hasPair) {
                            Spacer(Modifier.width(6.dp))
                            SscTranslatePill(
                                label = "HI/EN",
                                isTranslating = q.id in state.translatingIds,
                                onClick = { viewModel.translateQuestionById(q.id) }
                            )
                        }
                    }
                    if (secPrompt != null) {
                        Text(secPrompt, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text("✓ ${q.correctAnswer}", style = MaterialTheme.typography.bodySmall, color = StudioSage, fontWeight = FontWeight.SemiBold)
                    SscAiExplainPanel(
                        qid = q.id,
                        activeDepth = depth,
                        cachedSimple = cache?.get("simple"),
                        cachedDeep = cache?.get("deep"),
                        isLoadingSimple = "${q.id}:simple" in state.aiExplainLoadingIds,
                        isLoadingDeep = "${q.id}:deep" in state.aiExplainLoadingIds,
                        errorMsg = state.aiExplainErrors[q.id],
                        onRequestExplain = { d, f -> viewModel.requestAiExplainForBankQuestion(rawQ, d, f) },
                        preloadedExplanation = q.explanation,
                        preloadedDetail = q.detail,
                        preloadedExtra = q.extra,
                        correctAnswer = q.correctAnswer,
                        secondaryExplanation = secExp,
                        topicTag = q.topicTag,
                        level = q.level,
                        currentLink = viewModel.currentLinkFor(q.subjectIndex, q.currentLink, q.isComp),
                        smartHook = viewModel.smartHookFor(q.prompt, q.level, q.subjectIndex, q.isComp),
                        onRequestNtpcUpgrade = { viewModel.upgradeQuestionToNtpc2026(rawQ) },
                        isUpgradingNtpc = q.id in state.ntpcUpgradingIds,
                        ntpcMcq = state.ntpcUpgradedMcqs[q.id],
                        ntpcError = state.ntpcUpgradeErrors[q.id],
                        isSavedInQuiz = viewModel.isAiMcqSavedInQuiz(q.id, state.ntpcUpgradedMcqs[q.id]),
                        onSaveToQuiz = {
                            state.ntpcUpgradedMcqs[q.id]?.let { mcq ->
                                viewModel.saveAiMcqToQuizBank(q.id, q.subjectIndex, q.chapterIndex, q.isComp, mcq)
                            }
                        },
                        onRemoveSavedFromQuiz = {
                            viewModel.removeSavedAiQuestionBySource(q.id, state.ntpcUpgradedMcqs[q.id])
                        },
                    )
                }
            }
        }
        item { Spacer(Modifier.height(20.dp)) }
    }
}

@Composable
private fun ReportPill(label: String, value: String, color: androidx.compose.ui.graphics.Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, color = color)
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
    }
}
