package com.example.ui.ssc.naya

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.ssc.SscSubScreen
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.viewmodel.SscTutorUiState
import com.example.viewmodel.SscTutorViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

private fun fmtTimer(sec: Int): String {
    val s = sec.coerceAtLeast(0)
    return "%02d:%02d".format(s / 60, s % 60)
}

@Composable
fun NayaDiag100SetupScreen(
    state: SscTutorUiState,
    viewModel: SscTutorViewModel,
) {
    val isEn = state.lang == "en"
    val cfg = state.diagSetup
    val pendingFixes = state.progress.fixPack?.pendingCount ?: 0
    val df = remember { SimpleDateFormat("dd MMM", Locale.getDefault()) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(NayaTokens.Bg),
        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 22.dp),
        verticalArrangement = Arrangement.spacedBy(22.dp),
    ) {
        item {
            NayaSectionLabel(if (isEn) "Full Diagnostic Mock" else "मॉक परीक्षा")
            Spacer(Modifier.height(8.dp))
            Text(
                text = if (isEn) "Test under real exam rules" else "असली परीक्षा की तरह अभ्यास",
                color = NayaTokens.Ink,
                fontSize = 30.sp,
                lineHeight = 38.sp,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = if (isEn) "Negative marking, live timer, and full AI diagnosis."
                else "नेगेटिव मार्किंग, टाइमर और पूरी परिणाम रिपोर्ट।",
                color = NayaTokens.InkMuted,
                fontSize = 16.sp,
            )
        }

        item {
            NayaRule()
            Spacer(Modifier.height(16.dp))
            NayaSectionLabel(if (isEn) "Questions" else "प्रश्नों की संख्या")
            Spacer(Modifier.height(8.dp))
            NayaFilterStrip(
                options = listOf("50" to (if (isEn) "50 Qs" else "50 प्रश्न"), "100" to (if (isEn) "100 Qs" else "100 प्रश्न")),
                selectedKey = cfg.count.toString(),
                onSelect = { viewModel.updateDiagSetup(cfg.copy(count = it.toIntOrNull() ?: 50)) },
            )
            Spacer(Modifier.height(18.dp))
            NayaSectionLabel(if (isEn) "Section" else "विषय क्षेत्र")
            Spacer(Modifier.height(8.dp))
            NayaFilterStrip(
                options = listOf(
                    "mix" to (if (isEn) "GK + Computer" else "GK + कंप्यूटर"),
                    "gk" to (if (isEn) "GK Only" else "केवल GK"),
                    "comp" to (if (isEn) "Computer" else "कंप्यूटर"),
                ),
                selectedKey = cfg.scope,
                onSelect = { viewModel.updateDiagSetup(cfg.copy(scope = it)) },
            )
            Spacer(Modifier.height(18.dp))
            NayaSectionLabel(if (isEn) "Pattern" else "नियम")
            Spacer(Modifier.height(8.dp))
            NayaFilterStrip(
                options = listOf(
                    "ntpc_2026" to (if (isEn) "NTPC (1/3 neg)" else "NTPC (-1/3)"),
                    "standard" to (if (isEn) "SSC (1/4 neg)" else "SSC (-1/4)"),
                ),
                selectedKey = cfg.examStyle,
                onSelect = { viewModel.updateDiagSetup(cfg.copy(examStyle = it)) },
            )
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                NayaInlineAction(
                    label = if (cfg.hasNeg) (if (isEn) "Neg: ON" else "नेगेटिव: चालू") else (if (isEn) "Neg: OFF" else "नेगेटिव: बंद"),
                    accent = cfg.hasNeg,
                    onClick = { viewModel.updateDiagSetup(cfg.copy(hasNeg = !cfg.hasNeg)) },
                )
                NayaInlineAction(
                    label = if (cfg.hasTimer) (if (isEn) "Timer: ON" else "टाइमर: चालू") else (if (isEn) "Timer: OFF" else "टाइमर: बंद"),
                    accent = cfg.hasTimer,
                    onClick = { viewModel.updateDiagSetup(cfg.copy(hasTimer = !cfg.hasTimer)) },
                )
            }
        }

        item {
            NayaPrimaryButton(
                text = if (isEn) "Start Mock Test →" else "मॉक परीक्षा शुरू करें →",
                onClick = viewModel::startDiag100Test,
                tag = "naya_diag_start_btn",
            )
            if (pendingFixes > 0) {
                Spacer(Modifier.height(10.dp))
                NayaGhostButton(
                    text = if (isEn) "Fix $pendingFixes Pending Mistakes" else "$pendingFixes गलतियाँ सुधारें",
                    onClick = { viewModel.navigateTo(SscSubScreen.FIXES) },
                    modifier = Modifier.fillMaxWidth(),
                    accent = true,
                )
            }
        }

        if (state.progress.diagReports.isNotEmpty()) {
            item {
                NayaSectionLabel(if (isEn) "Past Attempts" else "पिछली परीक्षाएँ")
                Spacer(Modifier.height(6.dp))
                NayaRule()
            }
            itemsIndexed(
                items = state.progress.diagReports,
                key = { i, r -> "naya_dr_${i}_${r.id}" },
            ) { _, r ->
                val sc = if (r.score.isFinite()) r.score.roundToInt() else 0
                NayaListRow(
                    title = "${df.format(Date(r.ts))} • ${r.count} ${if (isEn) "Qs" else "प्रश्न"}",
                    subtitle = if (isEn) "${r.correct} ok • ${r.wrong} wrong • ${r.accuracy}% acc"
                    else "${r.correct} सही • ${r.wrong} गलत • सटीकता ${r.accuracy}%",
                    meta = "$sc/${r.count}",
                    metaAccent = r.accuracy >= 65,
                    onClick = { viewModel.openDiagReport(r.id) },
                )
            }
        }
    }
}

@Composable
fun NayaDiag100ExamScreen(
    state: SscTutorUiState,
    viewModel: SscTutorViewModel,
) {
    val isEn = state.lang == "en"
    val exam = state.activeDiagExam ?: return
    val idx = exam.currentIndex.coerceIn(0, exam.items.lastIndex)
    val item = exam.items[idx]
    val rawQ = state.bank?.byId?.get(item.id)
    val displayQ = rawQ?.let { viewModel.getDisplayQuestion(it) }
    val primaryPrompt = displayQ?.prompt?.takeIf(String::isNotBlank) ?: item.prompt
    val primaryOptions = if (displayQ != null && displayQ.options.size == item.options.size) displayQ.options else item.options
    val secondaryPrompt = viewModel.getSecondaryPrompt(item.id, primaryPrompt)
    val secondaryOptions = viewModel.getSecondaryOptions(item.id, primaryOptions)
    val selected = exam.answers[idx]
    val isMarked = idx in exam.markedReview
    var showPalette by remember { mutableStateOf(false) }
    val letters = listOf("A", "B", "C", "D")

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(NayaTokens.Bg),
    ) {
        NayaProgressHairline(fraction = (idx + 1).toFloat() / exam.items.size.toFloat())
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "${idx + 1} / ${exam.items.size}",
                color = NayaTokens.Saffron,
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
            )
            if (exam.hasTimer) {
                Text(
                    text = fmtTimer(exam.remainingSeconds),
                    color = if (exam.remainingSeconds < 180) NayaTokens.Danger else NayaTokens.Ink,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
            NayaInlineAction(
                label = if (showPalette) (if (isEn) "Hide Grid" else "छुपाएँ") else (if (isEn) "Questions" else "सूची"),
                accent = showPalette,
                onClick = { showPalette = !showPalette },
            )
        }
        NayaRule()

        if (showPalette) {
            var paletteFilter by remember { mutableStateOf("all") }
            val answeredCnt = exam.answers.size
            val markedCnt = exam.markedReview.size
            val unansweredCnt = (exam.items.size - answeredCnt).coerceAtLeast(0)
            val filteredIndices = remember(paletteFilter, exam.items.size, exam.answers, exam.markedReview) {
                exam.items.indices.filter { qIdx ->
                    when (paletteFilter) {
                        "answered" -> exam.answers.containsKey(qIdx)
                        "marked" -> qIdx in exam.markedReview
                        "unanswered" -> !exam.answers.containsKey(qIdx)
                        else -> true
                    }
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                NayaFilterStrip(
                    options = listOf(
                        "all" to (if (isEn) "All (${exam.items.size})" else "सभी (${exam.items.size})"),
                        "answered" to (if (isEn) "Done ($answeredCnt)" else "हल ($answeredCnt)"),
                        "marked" to (if (isEn) "Marked ($markedCnt)" else "चिह्नित ($markedCnt)"),
                        "unanswered" to (if (isEn) "Left ($unansweredCnt)" else "बाकी ($unansweredCnt)"),
                    ),
                    selectedKey = paletteFilter,
                    onSelect = { paletteFilter = it },
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
                )
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 48.dp),
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 20.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(filteredIndices.size, key = { pos -> "pal_${filteredIndices[pos]}" }) { pos ->
                        val qIdx = filteredIndices[pos]
                        val ans = exam.answers.containsKey(qIdx)
                        val mark = qIdx in exam.markedReview
                        val cur = qIdx == idx
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(48.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(
                                    when {
                                        cur -> NayaTokens.Saffron
                                        mark -> NayaTokens.SaffronTint
                                        ans -> NayaTokens.SageTint
                                        else -> NayaTokens.Surface
                                    }
                                )
                                .border(
                                    1.dp,
                                    when {
                                        cur -> NayaTokens.Saffron
                                        mark -> NayaTokens.Saffron
                                        ans -> NayaTokens.Sage
                                        else -> NayaTokens.Hairline
                                    },
                                    RoundedCornerShape(8.dp),
                                )
                                .clickable {
                                    viewModel.jumpToDiagQuestion(qIdx)
                                    showPalette = false
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "${qIdx + 1}",
                                color = if (cur) NayaTokens.SaffronInk else NayaTokens.Ink,
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 24.dp, vertical = 20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        NayaSectionLabel(item.sectionLabel)
                        Row {
                            NayaInlineAction(
                                label = if (isMarked) (if (isEn) "Marked" else "चिह्नित") else (if (isEn) "Mark" else "चिह्न"),
                                accent = isMarked,
                                onClick = { viewModel.toggleDiagReviewMark(idx) },
                            )
                            if (selected != null) {
                                NayaInlineAction(
                                    label = if (isEn) "Clear" else "हटाएँ",
                                    onClick = { viewModel.clearDiagAnswer(idx) },
                                )
                            }
                        }
                    }
                }
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = primaryPrompt,
                            color = NayaTokens.Ink,
                            fontSize = 21.sp,
                            lineHeight = 30.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        if (!secondaryPrompt.isNullOrBlank()) {
                            Text(
                                text = secondaryPrompt,
                                color = NayaTokens.InkMuted,
                                fontSize = 15.sp,
                                lineHeight = 22.sp,
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                }
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        item.shuffledOrder.forEachIndexed { pos, origIdx ->
                            val primOpt = primaryOptions.getOrNull(origIdx).orEmpty()
                            val secOpt = secondaryOptions?.getOrNull(origIdx)?.takeIf {
                                state.lang == "bi" && it.isNotBlank() && !it.equals(primOpt, ignoreCase = true)
                            }
                            NayaOptionRow(
                                letter = letters.getOrElse(pos) { "${pos + 1}" },
                                text = primOpt,
                                secondaryText = secOpt,
                                optionState = if (selected == origIdx) NayaOptionState.SELECTED else NayaOptionState.IDLE,
                                enabled = true,
                                onClick = { viewModel.selectDiagAnswer(idx, origIdx) },
                            )
                        }
                    }
                }
            }
        }

    var showSubmitConfirm by remember { mutableStateOf(false) }

    if (showSubmitConfirm) {
        val answeredCount = exam.answers.size
        val markedCount = exam.markedReview.size
        val skippedCount = (exam.items.size - answeredCount).coerceAtLeast(0)
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { showSubmitConfirm = false },
            containerColor = NayaTokens.Surface,
            titleContentColor = NayaTokens.Ink,
            textContentColor = NayaTokens.InkMuted,
            title = {
                Text(
                    text = if (isEn) "Submit exam?" else "परीक्षा जमा करें?",
                    fontWeight = FontWeight.Bold,
                )
            },
            text = {
                Text(
                    if (isEn) "Answered: $answeredCount • Marked: $markedCount • Unanswered: $skippedCount.\nYou can't edit after submitting."
                    else "हल किए: $answeredCount • चिह्नित: $markedCount • छोड़े: $skippedCount।\nजमा करने के बाद बदल नहीं सकेंगे।"
                )
            },
            confirmButton = {
                androidx.compose.material3.TextButton(
                    onClick = {
                        showSubmitConfirm = false
                        viewModel.submitDiag100Exam()
                    }
                ) {
                    Text(
                        if (isEn) "Submit" else "जमा करें",
                        color = NayaTokens.Saffron,
                        fontWeight = FontWeight.Bold,
                    )
                }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(onClick = { showSubmitConfirm = false }) {
                    Text(if (isEn) "Cancel" else "रद्द करें", color = NayaTokens.Ink)
                }
            },
        )
    }

        NayaRule()
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(NayaTokens.Bg)
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            NayaGhostButton(
                text = "←",
                onClick = { viewModel.jumpToDiagQuestion(idx - 1) },
                enabled = idx > 0,
            )
            if (idx < exam.items.lastIndex) {
                NayaPrimaryButton(
                    text = if (isEn) "Next →" else "अगला →",
                    onClick = { viewModel.jumpToDiagQuestion(idx + 1) },
                    modifier = Modifier.weight(1f),
                )
            } else {
                NayaPrimaryButton(
                    text = if (isEn) "Submit Exam" else "परीक्षा जमा करें",
                    onClick = { showSubmitConfirm = true },
                    modifier = Modifier.weight(1f),
                )
            }
            if (idx < exam.items.lastIndex) {
                NayaGhostButton(
                    text = if (isEn) "Submit" else "जमा",
                    onClick = { showSubmitConfirm = true },
                    accent = true,
                )
            }
        }
    }
}

@Composable
fun NayaDiag100ReportScreen(
    state: SscTutorUiState,
    viewModel: SscTutorViewModel,
    onReadWeakChapter: ((subjectIndex: Int, chapterIndex: Int) -> Unit)? = null,
) {
    val isEn = state.lang == "en"
    val report = state.progress.diagReports.firstOrNull { it.id == state.viewedReportId }
        ?: state.progress.diagReports.firstOrNull()
    if (report == null) {
        NayaEmptyState(
            title = if (isEn) "No report yet" else "कोई परिणाम नहीं है",
            subtitle = if (isEn) "Complete a mock test to view your analysis." else "रिपोर्ट देखने के लिए एक मॉक परीक्षा दें।",
        )
        return
    }
    val scoreInt = if (report.score.isFinite()) report.score.roundToInt() else 0
    val isAnalyzing = state.isAnalyzingDiagId == report.id

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(NayaTokens.Bg),
        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 22.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        item {
            NayaSectionLabel(if (isEn) "Score Report" else "परीक्षा परिणाम")
            Spacer(Modifier.height(8.dp))
            Text(
                text = "$scoreInt / ${report.count}",
                color = NayaTokens.Ink,
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 48.sp,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = if (isEn) "Accuracy ${report.accuracy}%  •  Time ${fmtTimer(report.timeSec)}"
                else "सटीकता ${report.accuracy}%  •  समय ${fmtTimer(report.timeSec)}",
                color = NayaTokens.InkMuted,
                fontSize = 16.sp,
            )
        }
        item {
            val secPerQ = (report.timeSec.toFloat() / report.count.coerceAtLeast(1)).roundToInt()
            val posMarks = ((report.rawMarks) * 100.0).roundToInt() / 100.0
            val negMarks = ((report.negMarks) * 100.0).roundToInt() / 100.0
            val netMarks = ((report.score) * 100.0).roundToInt() / 100.0
            NayaRule()
            Spacer(Modifier.height(14.dp))
            NayaStatLine(
                items = listOf(
                    "${report.correct}" to (if (isEn) "Correct" else "सही"),
                    "${report.wrong}" to (if (isEn) "Wrong" else "गलत"),
                    "${report.skipped}" to (if (isEn) "Skipped" else "छोड़े"),
                    "${secPerQ}s/Q" to (if (isEn) "Pace" else "गति"),
                )
            )
            Spacer(Modifier.height(12.dp))
            NayaStatLine(
                items = listOf(
                    "+$posMarks" to (if (isEn) "Positive" else "सही अंक"),
                    "-$negMarks" to (if (isEn) "Negative" else "कटौती"),
                    "$netMarks" to (if (isEn) "Net Score" else "कुल अंक"),
                    "${report.gk.accuracy}%" to "GK",
                )
            )
            Spacer(Modifier.height(14.dp))
            NayaRule()
        }
        item {
            val topWeak = report.weakChaps.firstOrNull()
            if (topWeak != null && onReadWeakChapter != null) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(NayaTokens.Surface)
                        .border(1.dp, NayaTokens.Hairline, RoundedCornerShape(14.dp))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    NayaSectionLabel(if (isEn) "Weakest Chapter" else "सबसे कमज़ोर अध्याय")
                    Text(
                        text = "${topWeak.subject} › ${topWeak.chapter}",
                        color = NayaTokens.Ink,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = if (isEn) "${topWeak.wrong} wrong · ${topWeak.skipped} skipped"
                        else "${topWeak.wrong} गलत · ${topWeak.skipped} छोड़े",
                        color = NayaTokens.InkMuted,
                        fontSize = 13.sp,
                    )
                    NayaPrimaryButton(
                        text = if (isEn) "Read This Now →" else "अब यह पढ़ें →",
                        onClick = { onReadWeakChapter(topWeak.si, topWeak.gi) },
                        tag = "diag_report_read_weak_btn",
                    )
                }
                Spacer(Modifier.height(12.dp))
            }
            if ((report.wrong + report.skipped) > 0) {
                NayaPrimaryButton(
                    text = if (isEn) "Practice Mock Mistakes (${report.wrong + report.skipped}) →"
                    else "मॉक गलतियों का अभ्यास (${report.wrong + report.skipped}) →",
                    onClick = { viewModel.startDiagReportMistakesQuiz(report) },
                    tag = "diag_report_practice_mistakes_btn",
                )
                Spacer(Modifier.height(10.dp))
            }
            NayaGhostButton(
                text = if (isEn) "Fix Wrong Questions →" else "गलत प्रश्न सुधारें →",
                onClick = { viewModel.navigateTo(SscSubScreen.FIXES) },
                modifier = Modifier.fillMaxWidth(),
                accent = true,
            )
            Spacer(Modifier.height(10.dp))
            NayaGhostButton(
                text = when {
                    isAnalyzing -> if (isEn) "Analyzing..." else "विश्लेषण जारी..."
                    else -> if (isEn) "AI Report" else "AI विश्लेषण"
                },
                enabled = !isAnalyzing,
                onClick = { viewModel.generateDiag100AiRx(report) },
                modifier = Modifier.fillMaxWidth().testTag("diag_ai_report_button"),
            )
            val aiErr = state.aiGlobalError?.takeIf { it.isNotBlank() }
            if (aiErr != null) {
                Spacer(Modifier.height(10.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(NayaTokens.DangerTint)
                        .border(1.dp, NayaTokens.Danger.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                        .testTag("diag_ai_error_banner"),
                ) {
                    Text(
                        text = if (isEn) "AI analysis failed: $aiErr" else "AI विश्लेषण नहीं हो पाया: $aiErr",
                        color = NayaTokens.DangerSoft,
                        fontSize = 13.sp,
                        lineHeight = 19.sp,
                    )
                }
            }
        }
        report.aiRx?.let { rx ->
            item {
                val summaryParts = buildList {
                    if (rx.headline.isNotBlank()) add(rx.headline)
                    if (rx.marksToTarget.isNotBlank()) {
                        add(if (isEn) "Target gap: ${rx.marksToTarget}" else "लक्ष्य अंतर: ${rx.marksToTarget}")
                    }
                    if (rx.verdict.isNotBlank()) add(rx.verdict)
                }
                NayaExplainNote(
                    label = if (isEn) "AI Diagnosis" else "AI सुझाव",
                    body = summaryParts.joinToString("\n\n"),
                )
            }
            if (rx.mustStudyNow.isNotEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        NayaSectionLabel(if (isEn) "Must Study Now" else "अभी ज़रूर पढ़ें")
                        rx.mustStudyNow.forEach { p ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(NayaTokens.Surface)
                                    .border(1.dp, NayaTokens.Hairline, RoundedCornerShape(14.dp))
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = nayaCleanText(p.topic),
                                        color = NayaTokens.Ink,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.weight(1f),
                                    )
                                    if (p.priority.isNotBlank()) {
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = p.priority.uppercase(Locale.getDefault()),
                                            color = NayaTokens.Saffron,
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                }
                                if (p.subject.isNotBlank()) {
                                    Text(
                                        text = nayaCleanText(p.subject),
                                        color = NayaTokens.InkMuted,
                                        fontSize = 12.sp,
                                    )
                                }
                                if (p.why.isNotBlank()) {
                                    Text(
                                        text = nayaCleanText(p.why),
                                        color = NayaTokens.Ink,
                                        fontSize = 13.sp,
                                        lineHeight = 19.sp,
                                    )
                                }
                                if (p.howToStudy.isNotBlank()) {
                                    Text(
                                        text = (if (isEn) "How: " else "कैसे पढ़ें: ") + nayaCleanText(p.howToStudy),
                                        color = NayaTokens.Sage,
                                        fontSize = 13.sp,
                                        lineHeight = 19.sp,
                                    )
                                }
                            }
                        }
                    }
                }
            }
            if (rx.easyBoosters.isNotEmpty()) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(NayaTokens.SageTint)
                            .border(1.dp, NayaTokens.Sage.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        NayaSectionLabel(if (isEn) "Easy Mark Boosters" else "आसान अंक बढ़ाने के तरीके")
                        rx.easyBoosters.forEach { tip ->
                            if (tip.isNotBlank()) {
                                Text(
                                    text = "• ${nayaCleanText(tip)}",
                                    color = NayaTokens.Ink,
                                    fontSize = 13.sp,
                                    lineHeight = 20.sp,
                                )
                            }
                        }
                    }
                }
            }
            if (rx.computerAdvice.isNotBlank()) {
                item {
                    NayaExplainNote(
                        label = if (isEn) "Computer / Strategy Tip" else "रणनीति सुझाव",
                        body = nayaCleanText(rx.computerAdvice),
                    )
                }
            }
            if (rx.weekPlan.isNotEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        NayaSectionLabel(if (isEn) "7-Day Recovery Plan" else "7 दिन का सुधार प्लान")
                        NayaRule()
                        rx.weekPlan.forEach { d ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 6.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.Top,
                            ) {
                                Text(
                                    text = nayaCleanText(d.day),
                                    color = NayaTokens.Saffron,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.width(68.dp),
                                )
                                Text(
                                    text = nayaCleanText(d.focus),
                                    color = NayaTokens.Ink,
                                    fontSize = 14.sp,
                                    lineHeight = 20.sp,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            NayaRule()
                        }
                    }
                }
            }
        }
        if (report.subjects.isNotEmpty()) {
            item {
                NayaSectionLabel(if (isEn) "By Subject" else "विषय के अनुसार")
                Spacer(Modifier.height(6.dp))
                NayaRule()
            }
            itemsIndexed(report.subjects, key = { i, s -> "naya_ds_${i}_${s.si}" }) { _, s ->
                Column(modifier = Modifier.padding(vertical = 12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(nayaCleanText(s.name), color = NayaTokens.Ink, fontSize = 16.sp, modifier = Modifier.weight(1f))
                        Text(
                            "${s.correct}/${s.total} • ${s.accuracy}%",
                            color = NayaTokens.InkMuted,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 13.sp,
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    NayaProgressHairline(
                        fraction = s.accuracy / 100f,
                        color = if (s.accuracy >= 65) NayaTokens.Sage else NayaTokens.Saffron,
                    )
                }
                NayaRule()
            }
        }
    }
}

@Composable
fun NayaFixesScreen(
    state: SscTutorUiState,
    viewModel: SscTutorViewModel,
) {
    val isEn = state.lang == "en"
    val pack = state.progress.fixPack
    val bank = state.bank
    var filter by remember { mutableStateOf("pending") }

    if (pack == null || pack.items.isEmpty()) {
        NayaEmptyState(
            title = if (isEn) "All clear" else "कोई गलती बाकी नहीं है",
            subtitle = if (isEn) "Take a mock test to track mistakes here." else "मॉक परीक्षा देने के बाद गलत प्रश्न यहाँ दिखेंगे।",
            actionLabel = if (isEn) "Open Mock Test" else "मॉक परीक्षा खोलें",
            onAction = { viewModel.navigateTo(SscSubScreen.DIAG_SETUP) },
        )
        return
    }

    val shown = remember(pack, filter) {
        pack.items.filter {
            when (filter) {
                "pending" -> !it.fixed
                "bad" -> it.origStatus == "bad"
                "skip" -> it.origStatus == "skip"
                "fixed" -> it.fixed
                else -> true
            }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(NayaTokens.Bg),
        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 22.dp),
    ) {
        item {
            Text(
                text = if (isEn) "${pack.pendingCount} remaining" else "${pack.pendingCount} प्रश्न बाकी",
                color = NayaTokens.Ink,
                fontSize = 32.sp,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = if (isEn) "${pack.fixedCount} of ${pack.totalItems} fixed"
                else "${pack.totalItems} में से ${pack.fixedCount} सुधार लिए गए",
                color = NayaTokens.InkMuted,
                fontSize = 16.sp,
            )
            Spacer(Modifier.height(14.dp))
            NayaProgressHairline(fraction = pack.progressFraction, color = NayaTokens.Sage)
            Spacer(Modifier.height(20.dp))
            NayaPrimaryButton(
                text = if (isEn) "Start Fix Quiz →" else "सुधार टेस्ट शुरू करें →",
                onClick = { viewModel.launchFixQuiz(filter) },
                enabled = pack.pendingCount > 0,
            )
            Spacer(Modifier.height(16.dp))
            NayaFilterStrip(
                options = listOf(
                    "pending" to (if (isEn) "Pending" else "बाकी"),
                    "bad" to (if (isEn) "Wrong" else "गलत"),
                    "skip" to (if (isEn) "Skipped" else "छोड़े"),
                    "fixed" to (if (isEn) "Fixed" else "सुधरे"),
                ),
                selectedKey = filter,
                onSelect = { filter = it },
            )
            NayaRule()
        }
        itemsIndexed(shown, key = { i, it -> "naya_fx_${i}_${it.id}" }) { _, fi ->
            val q = bank?.byId?.get(fi.id) ?: return@itemsIndexed
            val dq = viewModel.getDisplayQuestion(q)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 18.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = when {
                            fi.fixed -> if (isEn) "FIXED" else "सुधरा"
                            fi.origStatus == "bad" -> if (isEn) "WRONG" else "गलत"
                            else -> if (isEn) "SKIPPED" else "छोड़ा"
                        },
                        color = if (fi.fixed) NayaTokens.Sage else NayaTokens.Danger,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    NayaInlineAction(
                        label = if (fi.fixed) (if (isEn) "Undo" else "वापस") else (if (isEn) "Mark Fixed" else "सुधरा मानें"),
                        accent = !fi.fixed,
                        onClick = { viewModel.toggleFixItem(fi.id) },
                    )
                }
                Text(dq.prompt, color = NayaTokens.Ink, fontSize = 17.5.sp, lineHeight = 25.sp)
                NayaExplainNote(
                    label = if (isEn) "Correct Answer" else "सही उत्तर",
                    body = dq.correctAnswer,
                    secondaryBody = dq.explanation.takeIf { it.isNotBlank() },
                    accentColor = NayaTokens.Sage,
                )
            }
            NayaRule()
        }
        item { Spacer(Modifier.height(28.dp)) }
    }
}
