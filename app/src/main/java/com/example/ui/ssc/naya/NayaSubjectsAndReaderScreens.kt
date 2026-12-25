package com.example.ui.ssc.naya

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.viewmodel.SscTutorUiState
import com.example.viewmodel.SscTutorViewModel

@Composable
fun NayaSubjectChaptersScreen(
    state: SscTutorUiState,
    viewModel: SscTutorViewModel,
) {
    val isEn = state.lang == "en"
    val subj = state.bank?.subjects?.getOrNull(state.selectedSubjectIndex)
    if (subj == null) {
        NayaEmptyState(
            title = if (isEn) "Subject not found" else "विषय नहीं मिला",
            subtitle = if (isEn) "Please go back and pick another subject." else "कृपया वापस जाकर दूसरा विषय चुनें।",
        )
        return
    }
    val st = state.subjectStats[subj.index]
    val title = nayaCleanText(if (isEn && subj.nameEn.isNotBlank()) subj.nameEn else subj.name)
    val readCount = st?.read ?: 0
    val acc = st?.accuracy ?: 0

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(NayaTokens.Bg),
        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 20.dp),
    ) {
        item {
            Text(
                text = if (isEn) {
                    "$readCount / ${subj.questionCount} read  •  $acc% acc  •  ${subj.chapters.size} chapters"
                } else {
                    "$readCount / ${subj.questionCount} पढ़े  •  सटीकता $acc%  •  ${subj.chapters.size} अध्याय"
                },
                color = NayaTokens.InkFaint,
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 12.5.sp,
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = title,
                color = NayaTokens.Ink,
                fontSize = 30.sp,
                lineHeight = 38.sp,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(20.dp))
            NayaPrimaryButton(
                text = if (isEn) "Start Subject Quiz" else "इस विषय का टेस्ट शुरू करें",
                onClick = { viewModel.startSubjectQuiz(subj.index, limit = 20) },
                tag = "naya_subj_start_quiz",
            )
            Spacer(Modifier.height(28.dp))
            NayaSectionLabel(if (isEn) "Chapters" else "अध्याय")
            Spacer(Modifier.height(8.dp))
            NayaRule()
        }

        itemsIndexed(
            items = subj.chapters,
            key = { i, ch -> "naya_ch_${subj.index}_${i}_${ch.index}" },
        ) { idx, chap ->
            val chapQs = state.bank.byChapter.getOrNull(subj.index)?.getOrNull(chap.index).orEmpty()
            val chapRead = chapQs.count { it.id in state.progress.reads }
            val frac = if (chapQs.isNotEmpty()) chapRead.toFloat() / chapQs.size else 0f
            val chName = nayaCleanText(if (isEn && chap.nameEn.isNotBlank()) chap.nameEn else chap.name)
            NayaListRow(
                leadingIndex = (idx + 1).toString().padStart(2, '0'),
                title = chName,
                meta = "$chapRead/${chap.questionCount}",
                progressFraction = frac,
                tag = "naya_chap_${chap.index}",
                onClick = { viewModel.openChapterReader(subj.index, chap.index, studyMode = "notes") },
            )
        }
        item { Spacer(Modifier.height(32.dp)) }
    }
}

@Composable
fun NayaChapterReaderScreen(
    state: SscTutorUiState,
    viewModel: SscTutorViewModel,
) {
    val isEn = state.lang == "en"
    val bank = state.bank ?: return
    val subj = bank.subjects.getOrNull(state.selectedSubjectIndex) ?: return
    val chap = subj.chapters.getOrNull(state.selectedChapterIndex) ?: return
    val allQs = bank.byChapter.getOrNull(subj.index)?.getOrNull(chap.index).orEmpty()
    val prefs = state.readerPrefs
    val revealedIds = remember(subj.index, chap.index) { mutableStateMapOf<String, Boolean>() }

    val filteredQs = remember(allQs, prefs.filter, state.progress.reads, state.progress.bookmarks, state.progress.known, state.progress.attempts) {
        allQs.filter { q ->
            when (prefs.filter) {
                "unread" -> q.id !in state.progress.reads
                "weak" -> {
                    val a = state.progress.attempts[q.id]
                    a != null && a.wrong > 0 && q.id !in state.progress.known
                }
                "saved" -> q.id in state.progress.bookmarks
                "known" -> q.id in state.progress.known
                else -> true
            }
        }
    }

    val readInChap = allQs.count { it.id in state.progress.reads }
    val chapName = nayaCleanText(if (isEn && chap.nameEn.isNotBlank()) chap.nameEn else chap.name)
    val fontScale = prefs.fontScaleSp.coerceIn(0.9f, 1.3f)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(NayaTokens.Bg),
        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 18.dp),
    ) {
        item {
            Text(
                text = if (isEn) "$readInChap / ${allQs.size} read" else "$readInChap / ${allQs.size} पढ़े",
                color = NayaTokens.InkFaint,
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 12.5.sp,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = chapName,
                color = NayaTokens.Ink,
                fontSize = 26.sp,
                lineHeight = 34.sp,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(14.dp))
            NayaProgressHairline(
                fraction = if (allQs.isNotEmpty()) readInChap.toFloat() / allQs.size else 0f,
            )
            Spacer(Modifier.height(18.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                NayaPrimaryButton(
                    text = if (isEn) "Take Chapter Quiz" else "अध्याय टेस्ट दें",
                    onClick = { viewModel.startChapterQuiz(subj.index, chap.index, limit = 25) },
                    modifier = Modifier.weight(1f),
                    tag = "naya_reader_quiz_btn",
                )
            }
            Spacer(Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                NayaFilterStrip(
                    options = listOf(
                        "all" to (if (isEn) "All" else "सब"),
                        "unread" to (if (isEn) "Unread" else "अपठित"),
                        "weak" to (if (isEn) "Weak" else "कमज़ोर"),
                        "saved" to (if (isEn) "Saved" else "सहेजे"),
                    ),
                    selectedKey = prefs.filter,
                    onSelect = viewModel::setReaderFilter,
                    modifier = Modifier.weight(1f),
                )
                NayaInlineAction(
                    label = if (prefs.hideAnswers) (if (isEn) "Show Ans" else "उत्तर दिखाएँ") else (if (isEn) "Hide Ans" else "उत्तर छुपाएँ"),
                    accent = prefs.hideAnswers,
                    onClick = viewModel::toggleHideAnswers,
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                NayaInlineAction(
                    label = if (isEn) "Font A+" else "फ़ॉन्ट A+",
                    onClick = viewModel::cycleReaderFontScale,
                )
                NayaInlineAction(
                    label = if (isEn) "Mark All Read" else "सब पढ़ा चिह्नित करें",
                    onClick = { viewModel.batchMarkRead(filteredQs.map { it.id }) },
                )
            }
            NayaRule()
        }

        if (filteredQs.isEmpty()) {
            item {
                NayaEmptyState(
                    title = if (isEn) "No questions here" else "यहाँ कोई प्रश्न नहीं मिला",
                    subtitle = if (isEn) "Try switching the filter to All." else "फ़िल्टर बदलकर 'सब' चुनें।",
                )
            }
        } else {
            itemsIndexed(
                items = filteredQs,
                key = { i, q -> "naya_rq_${i}_${q.id}" },
            ) { idx, rawQ ->
                val dq = viewModel.getDisplayQuestion(rawQ)
                val secPrompt = viewModel.getSecondaryPrompt(rawQ.id, dq.prompt)
                val secAns = viewModel.getSecondaryAnswer(rawQ.id, dq.correctAnswer)
                val isRead = rawQ.id in state.progress.reads
                val isSaved = rawQ.id in state.progress.bookmarks
                val isKnown = rawQ.id in state.progress.known
                val showAns = !prefs.hideAnswers || (revealedIds[rawQ.id] == true)
                val isLoadingAi = "${rawQ.id}:simple" in state.aiExplainLoadingIds
                val aiCard = state.progress.aiExplainCache[rawQ.id]?.get("simple")

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "${(idx + 1).toString().padStart(2, '0')}" + if (isRead) (if (isEn) " • READ" else " • पढ़ा") else "",
                            color = if (isRead) NayaTokens.Sage else NayaTokens.InkFaint,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 11.5.sp,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                            NayaInlineAction(
                                label = if (isSaved) (if (isEn) "Saved" else "सहेजा") else (if (isEn) "Save" else "सहेजें"),
                                accent = isSaved,
                                onClick = { viewModel.toggleBookmark(rawQ.id) },
                            )
                            NayaInlineAction(
                                label = if (isKnown) (if (isEn) "Known" else "आता है") else (if (isEn) "Know" else "सीखा"),
                                accent = isKnown,
                                onClick = { viewModel.toggleKnown(rawQ.id) },
                            )
                        }
                    }

                    Text(
                        text = dq.prompt,
                        color = NayaTokens.Ink,
                        fontSize = (18.5f * fontScale).sp,
                        lineHeight = (27f * fontScale).sp,
                        fontWeight = FontWeight.Medium,
                    )
                    if (!secPrompt.isNullOrBlank()) {
                        Text(
                            text = secPrompt,
                            color = NayaTokens.InkMuted,
                            fontSize = (14f * fontScale).sp,
                            lineHeight = (21f * fontScale).sp,
                        )
                    }

                    if (showAns) {
                        NayaExplainNote(
                            label = if (isEn) "Answer" else "उत्तर",
                            body = dq.correctAnswer,
                            secondaryBody = listOfNotNull(secAns, dq.explanation.takeIf { it.isNotBlank() }).joinToString("\n").ifBlank { null },
                            accentColor = NayaTokens.Sage,
                        )
                    } else {
                        Text(
                            text = if (isEn) "Tap to reveal answer" else "उत्तर देखने के लिए दबाएँ",
                            color = NayaTokens.Saffron,
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clickable {
                                    revealedIds[rawQ.id] = true
                                    viewModel.markRead(rawQ.id, true)
                                }
                                .padding(vertical = 8.dp),
                        )
                    }

                    if (aiCard != null) {
                        NayaExplainNote(
                            label = if (isEn) "AI Note" else "AI व्याख्या",
                            body = listOf(aiCard.oneLiner, aiCard.correctReason, aiCard.memoryTrick)
                                .filter { it.isNotBlank() }
                                .joinToString("\n"),
                            accentColor = NayaTokens.Saffron,
                        )
                    } else {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clickable(enabled = !isLoadingAi) {
                                        viewModel.requestAiExplainForBankQuestion(rawQ, depth = "simple")
                                    }
                                    .padding(vertical = 4.dp),
                            ) {
                                if (isLoadingAi) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(12.dp),
                                        strokeWidth = 2.dp,
                                        color = NayaTokens.Saffron,
                                    )
                                }
                                Text(
                                    text = if (isLoadingAi) (if (isEn) "Explaining..." else "समझा रहा है...")
                                    else (if (isEn) "AI Explain" else "AI व्याख्या"),
                                    color = NayaTokens.InkMuted,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium,
                                )
                            }
                            if (!isRead) {
                                NayaInlineAction(
                                    label = if (isEn) "Mark Read" else "पढ़ा मानें",
                                    accent = true,
                                    onClick = { viewModel.markRead(rawQ.id, true) },
                                )
                            }
                        }
                    }
                }
                NayaRule()
            }
        }
        item { Spacer(Modifier.height(32.dp)) }
    }
}
