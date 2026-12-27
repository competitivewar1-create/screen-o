package com.example.ui.safar

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.ssc.AuditedQuestionResult
import com.example.data.ssc.SscQuestion
import com.example.data.ssc.SscQuestionBank
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun SafarAuditScreen(
    bank: SscQuestionBank,
    auditedQuestions: Map<String, AuditedQuestionResult>,
    auditingQuestionIds: Set<String>,
    auditErrors: Map<String, String>,
    isBatchAuditing: Boolean,
    batchAuditDone: Int,
    batchAuditTotal: Int,
    onAuditSingle: (SscQuestion) -> Unit,
    onRunBatchAudit: (List<SscQuestion>, Int) -> Unit,
    onCancelBatch: () -> Unit,
    onPracticeAudited: (subjectIndex: Int?) -> Unit,
    onPracticeFlagged: (title: String, questions: List<SscQuestion>) -> Unit,
    onBack: () -> Unit,
) {
    val zoom = LocalSafarZoom.current
    var selectedSubjectIndex by remember { mutableStateOf<Int?>(null) }
    var overviewFilter by remember { mutableStateOf("all") } // all | gk | comp | needs_fix
    var flagFilter by remember(selectedSubjectIndex) { mutableStateOf<AuditFlag?>(null) }
    var showAuditedOnly by remember(selectedSubjectIndex) { mutableStateOf(false) }

    var report by remember { mutableStateOf<GlobalBankAuditReport?>(null) }
    var flaggedItems by remember { mutableStateOf<List<FlaggedQuestionItem>>(emptyList()) }
    var isScanning by remember { mutableStateOf(true) }

    LaunchedEffect(bank, auditedQuestions.size) {
        isScanning = true
        val built = withContext(Dispatchers.Default) {
            SafarQuestionAuditor.buildGlobalReport(bank, auditedQuestions)
        }
        report = built
        isScanning = false
    }

    LaunchedEffect(bank, selectedSubjectIndex, auditedQuestions.size, flagFilter, showAuditedOnly) {
        val si = selectedSubjectIndex ?: run {
            flaggedItems = emptyList()
            return@LaunchedEffect
        }
        val items = withContext(Dispatchers.Default) {
            SafarQuestionAuditor.getFlaggedForSubject(
                bank = bank,
                subjectIndex = si,
                auditedMap = auditedQuestions,
                filter = flagFilter,
                showAuditedOnly = showAuditedOnly,
                maxItems = 80,
            )
        }
        flaggedItems = items
    }

    BackHandler(enabled = selectedSubjectIndex != null) {
        selectedSubjectIndex = null
    }

    val activeSummary = selectedSubjectIndex?.let { si ->
        report?.subjectSummaries?.firstOrNull { it.subjectIndex == si }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SafarColors.HomeGradient)
            .statusBarsPadding(),
    ) {
        SafarStickyHeader(
            title = activeSummary?.let { "🛡️ ${it.title}" } ?: "🛡️ GK Specialist Audit",
            onBack = {
                if (selectedSubjectIndex != null) selectedSubjectIndex = null else onBack()
            },
            trailing = {
                if (isBatchAuditing) {
                    SafarToolPill(
                        label = "⏹ Stop ($batchAuditDone/$batchAuditTotal)",
                        highlight = true,
                        onClick = onCancelBatch,
                        tag = "audit_stop_batch_btn",
                    )
                } else if ((report?.totalAiAudited ?: 0) > 0) {
                    SafarToolPill(
                        label = "▶ Audited (${if (activeSummary != null) activeSummary.aiAuditedCount else report?.totalAiAudited ?: 0})",
                        highlight = true,
                        onClick = { onPracticeAudited(selectedSubjectIndex) },
                        tag = "audit_practice_audited_btn",
                    )
                }
            },
        )

        if (isScanning && report == null) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    CircularProgressIndicator(color = SafarColors.Mint)
                    Text(
                        text = "सभी 20 विषयों का Audit हो रहा है...",
                        color = SafarColors.Ink,
                        fontSize = (15f * zoom).sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
            return@Column
        }

        val currentReport = report ?: return@Column

        if (selectedSubjectIndex == null) {
            val filteredSubjects = remember(currentReport, overviewFilter) {
                currentReport.subjectSummaries.filter { s ->
                    when (overviewFilter) {
                        "gk" -> !s.isComp
                        "comp" -> s.isComp
                        "needs_fix" -> s.weakExpCount > 0 || s.fragmentCount > 0 || s.missingOptCount > 0 || s.textIssueCount > 0
                        else -> true
                    }
                }.sortedBy { it.readinessPct }
            }

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .widthIn(max = 640.dp)
                    .align(Alignment.CenterHorizontally),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 100.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    Surface(
                        shape = RoundedCornerShape(26.dp),
                        color = SafarColors.Card,
                        border = BorderStroke(1.5.dp, SafarColors.Mint.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = "NTPC GK QUALITY SCORE",
                                        color = SafarColors.Mint,
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        letterSpacing = 1.sp,
                                    )
                                    Text(
                                        text = "${currentReport.overallReadinessPct}% Exam Ready",
                                        color = SafarColors.Ink,
                                        fontSize = (24f * zoom).sp,
                                        fontWeight = FontWeight.Black,
                                    )
                                    Text(
                                        text = "${currentReport.totalQuestions} Unique Qs · ${currentReport.totalSubjects} विषय",
                                        color = SafarColors.Muted,
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = SafarColors.Mint.copy(alpha = 0.16f),
                                ) {
                                    Text(
                                        text = "🛡️\n${currentReport.totalAiAudited} AI",
                                        color = SafarColors.Mint,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Black,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    )
                                }
                            }

                            LinearProgressIndicator(
                                progress = { currentReport.overallReadinessPct / 100f },
                                color = SafarColors.Mint,
                                trackColor = SafarColors.SegTrack,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(10.dp)
                                    .clip(RoundedCornerShape(999.dp)),
                            )

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                AuditStatChip("🛠 Fixed", "${currentReport.totalErrorsFixed}", SafarColors.Mint)
                                AuditStatChip("⚠ Weak Exp", "${currentReport.totalWeakExp}", SafarColors.Gold)
                                AuditStatChip("✂ Fragment Q", "${currentReport.totalFragments}", SafarColors.Orange)
                                AuditStatChip("🌐 No EN", "${currentReport.totalMissingEn}", SafarColors.Cyan)
                                AuditStatChip("🔢 <4 Opts", "${currentReport.totalMissingOpt}", SafarColors.BadOutline)
                            }

                            Text(
                                text = "पहले ही बैंक से गलत pH उत्तर, अधूरे 3-option CA सवाल, डुप्लीकेट QIDs, OCR त्रुटियाँ व 'Fatman'/बुक लीक्स साफ़ किए जा चुके हैं। नीचे किसी भी विषय को खोलकर AI Specialist से सवाल जाँचें और अपग्रेड करें।",
                                color = SafarColors.Muted,
                                fontSize = 12.sp,
                                lineHeight = 17.sp,
                            )
                        }
                    }
                }

                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        SafarToolPill(
                            label = "सभी (${currentReport.subjectSummaries.size})",
                            highlight = overviewFilter == "all",
                            onClick = { overviewFilter = "all" },
                            tag = "audit_filter_all",
                        )
                        SafarToolPill(
                            label = "GK Subjects",
                            highlight = overviewFilter == "gk",
                            onClick = { overviewFilter = "gk" },
                            tag = "audit_filter_gk",
                        )
                        SafarToolPill(
                            label = "Computer",
                            highlight = overviewFilter == "comp",
                            onClick = { overviewFilter = "comp" },
                            tag = "audit_filter_comp",
                        )
                        SafarToolPill(
                            label = "Needs Fix",
                            highlight = overviewFilter == "needs_fix",
                            onClick = { overviewFilter = "needs_fix" },
                            tag = "audit_filter_needs_fix",
                        )
                    }
                }

                items(filteredSubjects, key = { it.subjectIndex }) { sum ->
                    val accent = when {
                        sum.readinessPct >= 88 -> SafarColors.Mint
                        sum.readinessPct >= 72 -> SafarColors.Gold
                        else -> SafarColors.Orange
                    }
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = SafarColors.Card,
                        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { selectedSubjectIndex = sum.subjectIndex }
                            .testTag("audit_subject_${sum.subjectIndex}"),
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = sum.title,
                                    color = SafarColors.Ink,
                                    fontSize = (16f * zoom).sp,
                                    fontWeight = FontWeight.Black,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    text = "${sum.readinessPct}%",
                                    color = accent,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Black,
                                )
                            }
                            LinearProgressIndicator(
                                progress = { sum.readinessPct / 100f },
                                color = accent,
                                trackColor = SafarColors.SegTrack,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(7.dp)
                                    .clip(RoundedCornerShape(999.dp)),
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                AuditTinyTag("${sum.totalQuestions} Qs", SafarColors.Muted)
                                if (sum.aiAuditedCount > 0) AuditTinyTag("✨ ${sum.aiAuditedCount} AI", SafarColors.Mint)
                                if (sum.weakExpCount > 0) AuditTinyTag("Exp ${sum.weakExpCount}", SafarColors.Gold)
                                if (sum.fragmentCount > 0) AuditTinyTag("Frag ${sum.fragmentCount}", SafarColors.Orange)
                                if (sum.missingOptCount > 0) AuditTinyTag("Opt ${sum.missingOptCount}", SafarColors.BadOutline)
                                if (sum.textIssueCount > 0) AuditTinyTag("Txt ${sum.textIssueCount}", SafarColors.BadOutline)
                                if (sum.missingEnCount > 0) AuditTinyTag("NoEN ${sum.missingEnCount}", SafarColors.Cyan)
                            }
                        }
                    }
                }
            }
        } else if (activeSummary != null) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .widthIn(max = 640.dp)
                    .align(Alignment.CenterHorizontally),
            ) {
                // Batch Audit Progress Banner
                if (isBatchAuditing) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = SafarColors.Purple.copy(alpha = 0.25f),
                        border = BorderStroke(1.dp, SafarColors.Purple),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = "🤖 GK Specialist AI Audit चल रहा है: $batchAuditDone / $batchAuditTotal",
                                color = SafarColors.Ink,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                            )
                            LinearProgressIndicator(
                                progress = {
                                    if (batchAuditTotal > 0) batchAuditDone.toFloat() / batchAuditTotal else 0f
                                },
                                color = SafarColors.Mint,
                                trackColor = SafarColors.SegTrack,
                                modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(999.dp)),
                            )
                        }
                    }
                }

                // Filter Strip
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    SafarToolPill(
                        label = "सभी Flags",
                        highlight = !showAuditedOnly && flagFilter == null,
                        onClick = { showAuditedOnly = false; flagFilter = null },
                        tag = "audit_sub_filter_all",
                    )
                    SafarToolPill(
                        label = "✅ AI Audited (${activeSummary.aiAuditedCount})",
                        highlight = showAuditedOnly,
                        onClick = { showAuditedOnly = true; flagFilter = null },
                        tag = "audit_sub_filter_audited",
                    )
                    AuditFlag.entries.forEach { f ->
                        SafarToolPill(
                            label = f.shortLabel,
                            highlight = !showAuditedOnly && flagFilter == f,
                            onClick = { showAuditedOnly = false; flagFilter = f },
                            tag = "audit_sub_flag_${f.name.lowercase()}",
                        )
                    }
                }

                // Action Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val unauditedBatch = flaggedItems.filter { it.audited == null }.map { it.question }
                    if (unauditedBatch.isNotEmpty() && !isBatchAuditing) {
                        SafarToolPill(
                            label = "🤖 AI Audit Top 5",
                            highlight = true,
                            onClick = { onRunBatchAudit(unauditedBatch, 5) },
                            tag = "audit_run_batch_5_btn",
                        )
                        SafarToolPill(
                            label = "▶ Quiz These (${unauditedBatch.size.coerceAtMost(20)})",
                            onClick = {
                                onPracticeFlagged(
                                    "${activeSummary.title} Audit Qs",
                                    unauditedBatch.take(20),
                                )
                            },
                            tag = "audit_quiz_flagged_btn",
                        )
                    }
                }

                LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 100.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (flaggedItems.isEmpty()) {
                        item {
                            Surface(
                                shape = RoundedCornerShape(22.dp),
                                color = SafarColors.Card,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = if (showAuditedOnly) {
                                        "अभी इस विषय में कोई AI-audited सवाल नहीं है। ऊपर 'AI Audit Top 5' दबाएँ या किसी सवाल पर टैप करें।"
                                    } else {
                                        "🎉 इस फ़िल्टर में कोई समस्या नहीं मिली! यह सेक्शन साफ़ है।"
                                    },
                                    color = SafarColors.Muted,
                                    fontSize = 14.sp,
                                    lineHeight = 20.sp,
                                    modifier = Modifier.padding(20.dp),
                                )
                            }
                        }
                    }

                    items(flaggedItems, key = { it.question.id }) { item ->
                        AuditQuestionCard(
                            item = item,
                            isLoading = item.question.id in auditingQuestionIds,
                            errorText = auditErrors[item.question.id],
                            onAudit = { onAuditSingle(item.question) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AuditQuestionCard(
    item: FlaggedQuestionItem,
    isLoading: Boolean,
    errorText: String?,
    onAudit: () -> Unit,
) {
    val zoom = LocalSafarZoom.current
    val q = item.question
    val aud = item.audited
    val borderColor = when (aud?.verdict) {
        "fixed_error" -> SafarColors.BadOutline
        "verified" -> SafarColors.Mint
        "upgraded" -> SafarColors.Gold
        else -> SafarColors.Border
    }

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = SafarColors.Card,
        border = BorderStroke(1.2.dp, borderColor.copy(alpha = 0.6f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = q.sectionLabel,
                    color = SafarColors.Muted,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (aud != null) {
                    val vLabel = when (aud.verdict) {
                        "fixed_error" -> "🛠 Error Fixed"
                        "verified" -> "✅ Verified"
                        else -> "✨ Upgraded"
                    }
                    val vCol = when (aud.verdict) {
                        "fixed_error" -> SafarColors.BadOutline
                        "verified" -> SafarColors.Mint
                        else -> SafarColors.Gold
                    }
                    AuditTinyTag(vLabel, vCol)
                }
            }

            if (item.flags.isNotEmpty() && aud == null) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    item.flags.forEach { f ->
                        val fc = when (f) {
                            AuditFlag.MISSING_OPTION, AuditFlag.TEXT_ISSUE -> SafarColors.BadOutline
                            AuditFlag.WEAK_EXP -> SafarColors.Gold
                            AuditFlag.FRAGMENT_PROMPT -> SafarColors.Orange
                            AuditFlag.MISSING_DETAIL -> SafarColors.Purple
                            AuditFlag.MISSING_EN -> SafarColors.Cyan
                        }
                        AuditTinyTag(f.label, fc)
                    }
                }
            }

            Text(
                text = aud?.upgradedPrompt?.ifBlank { q.prompt } ?: q.prompt,
                color = SafarColors.Ink,
                fontSize = (15f * zoom).sp,
                lineHeight = (22f * zoom).sp,
                fontWeight = FontWeight.Bold,
            )

            val showAnswer = aud?.upgradedOptions?.firstOrNull() ?: q.correctAnswer
            Text(
                text = "✓ $showAnswer",
                color = SafarColors.Mint,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
            )

            val showExp = aud?.explanation?.ifBlank { q.explanation } ?: q.explanation
            if (showExp.isNotBlank()) {
                Text(
                    text = showExp,
                    color = SafarColors.Ink.copy(alpha = 0.86f),
                    fontSize = 12.5.sp,
                    lineHeight = 18.sp,
                )
            }

            if (aud != null) {
                if (aud.issueSummary.isNotBlank()) {
                    Text(
                        text = "📋 Audit Note: ${aud.issueSummary}",
                        color = SafarColors.Gold,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                if (aud.memoryTrick.isNotBlank()) {
                    Text(
                        text = "💡 Trick: ${aud.memoryTrick}",
                        color = SafarColors.Mint,
                        fontSize = 12.sp,
                    )
                }
                if (aud.examTrap.isNotBlank()) {
                    Text(
                        text = "⚠ Trap: ${aud.examTrap}",
                        color = SafarColors.BadOutline,
                        fontSize = 12.sp,
                    )
                }
                if (aud.extraFacts.isNotEmpty()) {
                    Text(
                        text = "📌 " + aud.extraFacts.joinToString(" • "),
                        color = SafarColors.Cyan,
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                    )
                }
            }

            if (!errorText.isNullOrBlank()) {
                Text(
                    text = errorText,
                    color = SafarColors.BadOutline,
                    fontSize = 12.sp,
                )
            }

            Spacer(Modifier.height(2.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SafarToolPill(
                    label = when {
                        isLoading -> "⏳ Specialist Auditing…"
                        aud != null -> "🔄 Re-Audit"
                        else -> "🤖 AI Audit & Perfect"
                    },
                    highlight = aud == null && !isLoading,
                    onClick = { if (!isLoading) onAudit() },
                    tag = "audit_single_btn_${q.id}",
                )
            }
        }
    }
}

@Composable
private fun AuditStatChip(label: String, value: String, color: Color) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = color.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.4f)),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(text = value, color = color, fontSize = 14.sp, fontWeight = FontWeight.Black)
            Text(text = label, color = SafarColors.Ink.copy(alpha = 0.85f), fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun AuditTinyTag(label: String, color: Color) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = color.copy(alpha = 0.15f),
    ) {
        Text(
            text = label,
            color = color,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
        )
    }
}
