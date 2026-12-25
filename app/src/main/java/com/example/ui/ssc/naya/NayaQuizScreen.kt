package com.example.ui.ssc.naya

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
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

@Composable
fun NayaQuizScreen(
    state: SscTutorUiState,
    viewModel: SscTutorViewModel,
) {
    val isEn = state.lang == "en"
    val session = state.activeQuiz
    if (session == null || session.items.isEmpty()) {
        NayaEmptyState(
            title = if (isEn) "No quiz active" else "कोई प्रश्नोत्तरी सक्रिय नहीं है",
            subtitle = if (isEn) "Pick a subject or start a quick test from home." else "होम से कोई विषय चुनें या टेस्ट शुरू करें।",
            actionLabel = if (isEn) "Go Home" else "होम पर जाएँ",
            onAction = { viewModel.navigateTo(SscSubScreen.DASHBOARD, clearStack = true) },
        )
        return
    }

    if (session.isFinished) {
        val total = session.items.size
        val attempted = session.correctCount + session.wrongCount
        val acc = if (attempted > 0) (session.correctCount * 100) / attempted else 0

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(NayaTokens.Bg),
            contentPadding = PaddingValues(horizontal = 24.dp, vertical = 28.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            item {
                NayaSectionLabel(if (isEn) "Quiz Complete" else "परिणाम")
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "$acc%",
                    color = NayaTokens.Ink,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 56.sp,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = if (isEn) {
                        "${session.correctCount} correct out of $total"
                    } else {
                        "$total में से ${session.correctCount} सही उत्तर"
                    },
                    color = NayaTokens.InkMuted,
                    fontSize = 18.sp,
                )
            }
            item {
                NayaRule()
                Spacer(Modifier.height(18.dp))
                NayaStatLine(
                    items = listOf(
                        "${session.correctCount}" to (if (isEn) "Correct" else "सही"),
                        "${session.wrongCount}" to (if (isEn) "Wrong" else "गलत"),
                        "${session.skippedCount}" to (if (isEn) "Skipped" else "छोड़े"),
                        "${session.bestSessionStreak}" to (if (isEn) "Best Run" else "लगातार"),
                    )
                )
                Spacer(Modifier.height(18.dp))
                NayaRule()
            }
            item {
                if (session.wrongIds.isNotEmpty()) {
                    NayaPrimaryButton(
                        text = if (isEn) "Retry ${session.wrongIds.size} wrong" else "${session.wrongIds.size} गलत प्रश्न दोबारा करें",
                        onClick = viewModel::retryWrongFromQuiz,
                        tag = "naya_quiz_retry_wrong",
                    )
                    Spacer(Modifier.height(12.dp))
                }
                NayaGhostButton(
                    text = if (isEn) "Back to Home" else "होम पर वापस जाएँ",
                    onClick = { viewModel.exitQuiz() },
                    modifier = Modifier.fillMaxWidth(),
                    accent = session.wrongIds.isEmpty(),
                    tag = "naya_quiz_finish_home",
                )
            }
        }
        return
    }

    val idx = session.currentIndex.coerceIn(0, session.items.lastIndex)
    val item = session.items[idx]
    val total = session.items.size
    val progress = (idx + 1).toFloat() / total.toFloat()
    val secondaryPrompt = viewModel.getSecondaryPrompt(item.id, item.prompt)
    val secondaryOpts = viewModel.getSecondaryOptions(item.id, item.options)
    val secondaryExp = viewModel.getSecondaryExplanation(item.id, item.explanation)
    val isBookmarked = item.id in state.progress.bookmarks
    val isLoadingAi = "${item.id}:simple" in state.aiExplainLoadingIds
    val aiCard = state.progress.aiExplainCache[item.id]?.get("simple")
    val letters = listOf("A", "B", "C", "D")

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(NayaTokens.Bg),
    ) {
        // Razor-thin progress hairline directly under header
        NayaProgressHairline(fraction = progress, height = 2.5.dp)

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 24.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Minimal meta row
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "${idx + 1} / $total",
                        color = NayaTokens.Saffron,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = if (isEn) "${session.correctCount} ok • ${session.wrongCount} wrong"
                            else "${session.correctCount} सही • ${session.wrongCount} गलत",
                            color = NayaTokens.InkFaint,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 12.sp,
                        )
                        Spacer(Modifier.width(8.dp))
                        NayaInlineAction(
                            label = if (isBookmarked) (if (isEn) "Saved" else "सहेजा") else (if (isEn) "Save" else "सहेजें"),
                            accent = isBookmarked,
                            onClick = { viewModel.toggleBookmark(item.id) },
                        )
                    }
                }
            }

            // Large calm Devanagari question prompt
            item {
                Text(
                    text = item.prompt,
                    color = NayaTokens.Ink,
                    fontSize = 22.sp,
                    lineHeight = 31.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                if (!secondaryPrompt.isNullOrBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = secondaryPrompt,
                        color = NayaTokens.InkMuted,
                        fontSize = 15.5.sp,
                        lineHeight = 23.sp,
                    )
                }
                Spacer(Modifier.height(8.dp))
            }

            // 4 clean editorial options
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    item.shuffledOrder.forEachIndexed { pos, origIdx ->
                        val optText = item.options.getOrNull(origIdx).orEmpty()
                        val secText = secondaryOpts?.getOrNull(origIdx)
                        val optState = when {
                            !session.answered -> NayaOptionState.IDLE
                            origIdx == 0 -> NayaOptionState.CORRECT
                            origIdx == session.selectedOrigIdx -> NayaOptionState.WRONG
                            else -> NayaOptionState.DIMMED
                        }
                        NayaOptionRow(
                            letter = letters.getOrElse(pos) { "${pos + 1}" },
                            text = optText,
                            secondaryText = secText,
                            optionState = optState,
                            enabled = !session.answered,
                            tag = "naya_quiz_opt_$pos",
                            onClick = { viewModel.answerQuizOption(origIdx) },
                        )
                    }
                }
            }

            // Explanation note (only after answering)
            item {
                AnimatedVisibility(visible = session.answered) {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Spacer(Modifier.height(6.dp))
                        val expBody = listOf(item.explanation, item.detail).firstOrNull { it.isNotBlank() }.orEmpty()
                        if (expBody.isNotBlank()) {
                            NayaExplainNote(
                                label = if (isEn) "Explanation" else "व्याख्या",
                                body = expBody,
                                secondaryBody = secondaryExp,
                                accentColor = if (session.selectedOrigIdx == 0) NayaTokens.Sage else NayaTokens.Saffron,
                            )
                        }
                        if (aiCard != null) {
                            NayaExplainNote(
                                label = if (isEn) "AI Deep Note" else "AI सरल व्याख्या",
                                body = listOf(aiCard.oneLiner, aiCard.correctReason, aiCard.memoryTrick)
                                    .filter { it.isNotBlank() }
                                    .joinToString("\n\n"),
                                accentColor = NayaTokens.Saffron,
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable(enabled = !isLoadingAi) {
                                        viewModel.requestAiExplain(item, depth = "simple")
                                    }
                                    .padding(vertical = 8.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    if (isLoadingAi) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(14.dp),
                                            strokeWidth = 2.dp,
                                            color = NayaTokens.Saffron,
                                        )
                                    }
                                    Text(
                                        text = when {
                                            isLoadingAi -> if (isEn) "Asking AI..." else "AI समझा रहा है..."
                                            else -> if (isEn) "Explain simpler with AI →" else "AI से सरल व्याख्या →"
                                        },
                                        color = NayaTokens.Saffron,
                                        fontSize = 14.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Single calm pinned bottom action bar
        NayaRule()
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(NayaTokens.Bg)
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (!session.answered) {
                NayaGhostButton(
                    text = if (isEn) "Skip" else "छोड़ें",
                    onClick = viewModel::skipQuizQuestion,
                    tag = "naya_quiz_skip",
                )
                NayaPrimaryButton(
                    text = if (isEn) "Pick an option" else "एक उत्तर चुनें",
                    onClick = {},
                    enabled = false,
                    modifier = Modifier.weight(1f),
                )
            } else {
                val isLast = idx == total - 1
                NayaPrimaryButton(
                    text = when {
                        isLast && isEn -> "See Result →"
                        isLast -> "परिणाम देखें →"
                        isEn -> "Next Question →"
                        else -> "अगला प्रश्न →"
                    },
                    onClick = viewModel::nextQuizQuestion,
                    tag = "naya_quiz_next",
                )
            }
        }
    }
}
