package com.example.ui.ssc.naya

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.viewmodel.SscTutorUiState
import com.example.viewmodel.SscTutorViewModel

@Composable
fun NayaSearchScreen(
    state: SscTutorUiState,
    viewModel: SscTutorViewModel,
) {
    val isEn = state.lang == "en"
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(NayaTokens.Bg),
        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 20.dp),
    ) {
        item {
            OutlinedTextField(
                value = state.searchQuery,
                onValueChange = viewModel::updateSearchQuery,
                placeholder = {
                    Text(
                        if (isEn) "Search 11,181 questions..." else "11,181 प्रश्नों में खोजें...",
                        color = NayaTokens.InkFaint,
                    )
                },
                singleLine = true,
                shape = RoundedCornerShape(6.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = NayaTokens.Surface,
                    unfocusedContainerColor = NayaTokens.Surface,
                    focusedBorderColor = NayaTokens.Saffron,
                    unfocusedBorderColor = NayaTokens.Hairline,
                    focusedTextColor = NayaTokens.Ink,
                    unfocusedTextColor = NayaTokens.Ink,
                    cursorColor = NayaTokens.Saffron,
                ),
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(14.dp))
            NayaFilterStrip(
                options = listOf(
                    "all" to (if (isEn) "All" else "सब"),
                    "gk" to "GK",
                    "comp" to (if (isEn) "Computer" else "कंप्यूटर"),
                    "weak" to (if (isEn) "Weak" else "कमज़ोर"),
                    "saved" to (if (isEn) "Saved" else "सहेजे"),
                    "unread" to (if (isEn) "Unread" else "अपठित"),
                ),
                selectedKey = state.searchFilter,
                onSelect = viewModel::setSearchFilter,
            )
            Spacer(Modifier.height(12.dp))
            if (state.searchResults.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (isEn) "${state.searchResults.size} matches" else "${state.searchResults.size} प्रश्न मिले",
                        color = NayaTokens.InkFaint,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 12.5.sp,
                    )
                    NayaInlineAction(
                        label = if (isEn) "Quiz these →" else "इनका टेस्ट →",
                        accent = true,
                        onClick = viewModel::launchQuizFromSearchResults,
                    )
                }
            }
            NayaRule()
        }

        if (state.searchResults.isEmpty()) {
            item {
                NayaEmptyState(
                    title = if (isEn) "No matching questions" else "कोई प्रश्न नहीं मिला",
                    subtitle = if (isEn) "Type a keyword like Article, CPU, or River." else "कोई शब्द लिखें, जैसे अनुच्छेद, नदी या CPU।",
                )
            }
        } else {
            itemsIndexed(
                items = state.searchResults.take(80),
                key = { i, q -> "naya_sr_${i}_${q.id}" },
            ) { _, rawQ ->
                val dq = viewModel.getDisplayQuestion(rawQ)
                val isSaved = rawQ.id in state.progress.bookmarks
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
                            text = dq.sectionLabel,
                            color = NayaTokens.InkFaint,
                            fontSize = 12.sp,
                            modifier = Modifier.weight(1f),
                        )
                        NayaInlineAction(
                            label = if (isSaved) (if (isEn) "Saved" else "सहेजा") else (if (isEn) "Save" else "सहेजें"),
                            accent = isSaved,
                            onClick = { viewModel.toggleBookmark(rawQ.id) },
                        )
                    }
                    Text(dq.prompt, color = NayaTokens.Ink, fontSize = 17.5.sp, lineHeight = 25.sp)
                    NayaExplainNote(
                        label = if (isEn) "Answer" else "उत्तर",
                        body = dq.correctAnswer,
                        accentColor = NayaTokens.Sage,
                    )
                }
                NayaRule()
            }
        }
    }
}

@Composable
fun NayaRecallScreen(
    state: SscTutorUiState,
    viewModel: SscTutorViewModel,
) {
    val isEn = state.lang == "en"
    val session = state.activeRecall

    if (session != null && !session.isFinished && session.items.isNotEmpty()) {
        val idx = session.currentIndex.coerceIn(0, session.items.lastIndex)
        val item = session.items[idx]
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(NayaTokens.Bg),
        ) {
            NayaProgressHairline(fraction = (idx + 1).toFloat() / session.items.size.toFloat())
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 24.dp, vertical = 28.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "${idx + 1} / ${session.items.size}",
                            color = NayaTokens.Saffron,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        NayaInlineAction(
                            label = if (isEn) "Exit" else "बाहर",
                            onClick = viewModel::exitRecall,
                        )
                    }
                }
                item {
                    Text(
                        text = item.prompt,
                        color = NayaTokens.Ink,
                        fontSize = 24.sp,
                        lineHeight = 34.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                if (session.showAnswer) {
                    item {
                        NayaExplainNote(
                            label = if (isEn) "Answer" else "उत्तर",
                            body = item.options.firstOrNull().orEmpty(),
                            secondaryBody = item.explanation.takeIf { it.isNotBlank() },
                            accentColor = NayaTokens.Sage,
                        )
                    }
                }
            }
            NayaRule()
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(NayaTokens.Bg)
                    .navigationBarsPadding()
                    .padding(horizontal = 24.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (!session.showAnswer) {
                    NayaPrimaryButton(
                        text = if (isEn) "Show Answer" else "उत्तर देखें",
                        onClick = viewModel::revealRecallAnswer,
                    )
                } else {
                    Text(
                        text = if (isEn) "How well did you remember?" else "कितनी अच्छी तरह याद था?",
                        color = NayaTokens.InkMuted,
                        fontSize = 13.5.sp,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        NayaGhostButton(
                            text = if (isEn) "Again" else "फिर",
                            onClick = { viewModel.gradeRecall(0) },
                            modifier = Modifier.weight(1f),
                        )
                        NayaGhostButton(
                            text = if (isEn) "Hard" else "कठिन",
                            onClick = { viewModel.gradeRecall(1) },
                            modifier = Modifier.weight(1f),
                        )
                        NayaGhostButton(
                            text = if (isEn) "Good" else "ठीक",
                            onClick = { viewModel.gradeRecall(2) },
                            accent = true,
                            modifier = Modifier.weight(1f),
                        )
                        NayaGhostButton(
                            text = if (isEn) "Easy" else "आसान",
                            onClick = { viewModel.gradeRecall(3) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
        return
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(NayaTokens.Bg),
        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 22.dp),
    ) {
        item {
            NayaSectionLabel(if (isEn) "Spaced Recall" else "याद कार्ड")
            Spacer(Modifier.height(8.dp))
            Text(
                text = if (isEn) "${state.dueRecallCount} due today" else "${state.dueRecallCount} कार्ड दोहराने हैं",
                color = NayaTokens.Ink,
                fontSize = 32.sp,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = if (isEn) "Short active recall locks facts into long-term memory."
                else "थोड़ा-थोड़ा दोहराने से तथ्य लंबे समय तक याद रहते हैं।",
                color = NayaTokens.InkMuted,
                fontSize = 16.sp,
            )
            Spacer(Modifier.height(22.dp))
            NayaPrimaryButton(
                text = if (isEn) "Start Due Recall →" else "दोहराना शुरू करें →",
                onClick = { viewModel.startDueRecall(30) },
                enabled = state.dueRecallCount > 0,
            )
            Spacer(Modifier.height(28.dp))
            NayaRule()
            NayaListRow(
                title = if (isEn) "Weak Cards" else "कमज़ोर कार्ड",
                meta = "${state.overallStats.weakCount}",
                onClick = { viewModel.startWeakRecall(30) },
            )
            NayaListRow(
                title = if (isEn) "Saved Bookmarks" else "सहेजे गए कार्ड",
                meta = "${state.overallStats.bookmarkCount}",
                onClick = { viewModel.startBookmarkedRecall(30) },
            )
        }
    }
}

@Composable
fun NayaWeakHubScreen(
    state: SscTutorUiState,
    viewModel: SscTutorViewModel,
) {
    val isEn = state.lang == "en"
    val weakTotal = state.overallStats.weakCount
    val subjects = state.bank?.subjects.orEmpty()
        .mapNotNull { subj ->
            val st = state.subjectStats[subj.index] ?: return@mapNotNull null
            if (st.weak > 0) subj to st else null
        }
        .sortedByDescending { it.second.weak }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(NayaTokens.Bg),
        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 22.dp),
    ) {
        item {
            NayaSectionLabel(if (isEn) "Weak Zone" else "कमज़ोर प्रश्न")
            Spacer(Modifier.height(8.dp))
            Text(
                text = if (isEn) "$weakTotal weak questions" else "$weakTotal प्रश्न सुधारने हैं",
                color = NayaTokens.Ink,
                fontSize = 32.sp,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(20.dp))
            NayaPrimaryButton(
                text = if (isEn) "Quiz Weak Questions →" else "कमज़ोर प्रश्नों का टेस्ट →",
                onClick = { viewModel.startSmartMixedQuiz(mode = "weak", limit = 20) },
                enabled = weakTotal > 0,
            )
            Spacer(Modifier.height(28.dp))
            if (subjects.isNotEmpty()) {
                NayaSectionLabel(if (isEn) "By Subject" else "विषय के अनुसार")
                Spacer(Modifier.height(6.dp))
                NayaRule()
            }
        }
        itemsIndexed(subjects, key = { i, p -> "naya_wk_${i}_${p.first.index}" }) { _, (subj, st) ->
            val title = nayaCleanText(if (isEn && subj.nameEn.isNotBlank()) subj.nameEn else subj.name)
            NayaListRow(
                title = title,
                subtitle = if (isEn) "Accuracy ${st.accuracy}%" else "सटीकता ${st.accuracy}%",
                meta = "${st.weak}",
                metaAccent = true,
                onClick = { viewModel.startSubjectQuiz(subj.index, limit = 20, mode = "weak") },
            )
        }
    }
}

@Composable
fun NayaCustomQuizScreen(
    state: SscTutorUiState,
    viewModel: SscTutorViewModel,
) {
    val isEn = state.lang == "en"
    val cfg = state.customQuizCfg
    val matching = viewModel.getCustomQuizCandidates().size

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(NayaTokens.Bg),
        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 22.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        item {
            NayaSectionLabel(if (isEn) "Custom Test Builder" else "अपना टेस्ट")
            Spacer(Modifier.height(8.dp))
            Text(
                text = if (isEn) "$matching questions ready" else "$matching प्रश्न उपलब्ध",
                color = NayaTokens.Ink,
                fontSize = 30.sp,
                fontWeight = FontWeight.Bold,
            )
        }
        item {
            NayaRule()
            Spacer(Modifier.height(16.dp))
            NayaSectionLabel(if (isEn) "Scope" else "क्षेत्र")
            Spacer(Modifier.height(8.dp))
            NayaFilterStrip(
                options = listOf(
                    "all" to (if (isEn) "All" else "सब"),
                    "gk" to "GK",
                    "comp" to (if (isEn) "Computer" else "कंप्यूटर"),
                ),
                selectedKey = cfg.scope,
                onSelect = { viewModel.updateCustomQuizCfg(cfg.copy(scope = it)) },
            )
            Spacer(Modifier.height(18.dp))
            NayaSectionLabel(if (isEn) "Filter" else "स्थिति")
            Spacer(Modifier.height(8.dp))
            NayaFilterStrip(
                options = listOf(
                    "all" to (if (isEn) "All" else "सब"),
                    "weak" to (if (isEn) "Weak" else "कमज़ोर"),
                    "unread" to (if (isEn) "Unread" else "अपठित"),
                    "bookmarked" to (if (isEn) "Saved" else "सहेजे"),
                ),
                selectedKey = cfg.statusFilter,
                onSelect = { viewModel.updateCustomQuizCfg(cfg.copy(statusFilter = it)) },
            )
            Spacer(Modifier.height(18.dp))
            NayaSectionLabel(if (isEn) "Length" else "संख्या")
            Spacer(Modifier.height(8.dp))
            NayaFilterStrip(
                options = listOf("10" to "10", "20" to "20", "30" to "30", "50" to "50"),
                selectedKey = cfg.count.toString(),
                onSelect = { viewModel.updateCustomQuizCfg(cfg.copy(count = it.toIntOrNull() ?: 20)) },
            )
        }
        item {
            NayaPrimaryButton(
                text = if (isEn) "Start Custom Test →" else "टेस्ट शुरू करें →",
                onClick = viewModel::launchCustomFilteredQuiz,
                enabled = matching > 0,
            )
        }
    }
}
