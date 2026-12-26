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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.ssc.ActiveQuizSession
import com.example.data.ssc.AiExplainCard
import com.example.data.ssc.QuizSessionItem
import kotlin.math.roundToInt

@Composable
fun SafarQuizScreen(
    session: ActiveQuizSession,
    lang: String,
    isBookmarked: Boolean,
    secondaryPrompt: String?,
    aiCard: AiExplainCard?,
    isAiLoading: Boolean,
    aiError: String?,
    onBackToMap: () -> Unit,
    onToggleBookmark: (String) -> Unit,
    onToggleLang: () -> Unit,
    onSelectOption: (Int) -> Unit,
    onAskAi: (QuizSessionItem) -> Unit,
    onNext: () -> Unit,
) {
    val zoom = LocalSafarZoom.current
    val item = session.items.getOrNull(session.currentIndex) ?: return
    val useSingleCol = item.options.any { it.length > 70 }
    val segments = 10
    val filledSeg = ((session.currentIndex + if (session.answered) 1 else 0) * segments / session.items.size.coerceAtLeast(1))
        .coerceIn(0, segments)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SafarColors.Bg)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        // Top segmented bar + Save & Language pills
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 640.dp)
                .align(Alignment.CenterHorizontally)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(999.dp))
                    .clickable(onClick = onBackToMap)
                    .padding(vertical = 8.dp)
                    .testTag("safar_quiz_progress_bar"),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                repeat(segments) { seg ->
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(10.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(if (seg < filledSeg) SafarColors.Mint else SafarColors.SegTrack),
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SafarToolPill(
                    label = if (isBookmarked) "★ Saved" else "☆ Save",
                    highlight = isBookmarked,
                    onClick = { onToggleBookmark(item.id) },
                    tag = "safar_quiz_save_btn",
                )
                Text(
                    text = "${session.currentIndex + 1} / ${session.items.size}",
                    color = SafarColors.Muted,
                    fontSize = (13.5f * zoom).sp,
                    fontWeight = FontWeight.Bold,
                )
                SafarToolPill(
                    label = when (lang) { "en" -> "EN"; "bi" -> "HI+EN"; else -> "HI" },
                    onClick = onToggleLang,
                    tag = "safar_quiz_lang_btn",
                )
            }
        }

        // Scrollable quiz body
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .widthIn(max = 640.dp)
                .align(Alignment.CenterHorizontally)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = session.title,
                color = SafarColors.Gold,
                fontSize = (13f * zoom).sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )

            Text(
                text = item.prompt,
                color = SafarColors.Ink,
                fontSize = (22f * zoom).sp,
                lineHeight = (30f * zoom).sp,
                fontWeight = FontWeight.Black,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )

            if (!secondaryPrompt.isNullOrBlank()) {
                Text(
                    text = secondaryPrompt,
                    color = SafarColors.Muted,
                    fontSize = (14.5f * zoom).sp,
                    lineHeight = (20f * zoom).sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            Spacer(Modifier.height(4.dp))

            // 2x2 colorful option grid (auto-switches to 1 column for long options)
            val order = item.shuffledOrder.ifEmpty { item.options.indices.toList() }
            if (useSingleCol) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    order.forEachIndexed { pos, origIdx ->
                        SafarOptionTile(
                            text = item.options.getOrNull(origIdx).orEmpty(),
                            baseColor = SafarColors.OptionColors[pos % SafarColors.OptionColors.size],
                            isAnswered = session.answered,
                            isCorrect = origIdx == 0,
                            isSelected = session.selectedOrigIdx == origIdx,
                            minHeightDp = 72,
                            tag = "safar_opt_$pos",
                            onClick = { onSelectOption(origIdx) },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            } else {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    order.chunked(2).forEachIndexed { rowIdx, pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            pair.forEachIndexed { colIdx, origIdx ->
                                val pos = rowIdx * 2 + colIdx
                                SafarOptionTile(
                                    text = item.options.getOrNull(origIdx).orEmpty(),
                                    baseColor = SafarColors.OptionColors[pos % SafarColors.OptionColors.size],
                                    isAnswered = session.answered,
                                    isCorrect = origIdx == 0,
                                    isSelected = session.selectedOrigIdx == origIdx,
                                    minHeightDp = 126,
                                    tag = "safar_opt_$pos",
                                    onClick = { onSelectOption(origIdx) },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            if (pair.size == 1) {
                                Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }
            }

            if (session.answered) {
                val isOk = session.selectedOrigIdx == 0
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = SafarColors.Card,
                    border = BorderStroke(2.dp, if (isOk) SafarColors.Mint else SafarColors.Pink),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = if (isOk) "✓ बिल्कुल सही!" else "✕ सही उत्तर: ${item.options.firstOrNull().orEmpty()}",
                            color = if (isOk) SafarColors.Mint else SafarColors.BadOutline,
                            fontSize = (16f * zoom).sp,
                            fontWeight = FontWeight.Black,
                        )
                        val noteParts = remember(item.id, item.explanation, item.detail) {
                            listOf(item.explanation, item.detail, item.extra)
                                .filter(String::isNotBlank)
                                .joinToString("\n")
                                .split(Regex("[।\\n•|;]+"))
                                .map { it.trim().trimEnd('.', '।', ',', ';') }
                                .filter { it.length >= 10 && !it.contains("अन्य विकल्प गलत") }
                                .distinct()
                                .take(6)
                        }
                        if (noteParts.size >= 2) {
                            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                Text(
                                    text = "मुख्य फ़ैक्ट्स (Split)",
                                    color = SafarColors.Gold,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Black,
                                )
                                noteParts.forEach { pt ->
                                    Text(
                                        text = "• $pt",
                                        color = SafarColors.Ink,
                                        fontSize = (14f * zoom).sp,
                                        lineHeight = (20f * zoom).sp,
                                    )
                                }
                            }
                        } else if (noteParts.isNotEmpty()) {
                            Text(
                                text = noteParts.first(),
                                color = SafarColors.Ink,
                                fontSize = (14.5f * zoom).sp,
                                lineHeight = (21f * zoom).sp,
                            )
                        }
                        if (aiCard != null) {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = SafarColors.Pill,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text(
                                        text = "✨ ${aiCard.conceptTitle.ifBlank { "AI Explanation" }}",
                                        color = SafarColors.Gold,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = (14f * zoom).sp,
                                    )
                                    if (aiCard.oneLiner.isNotBlank()) {
                                        Text(aiCard.oneLiner, color = SafarColors.Ink, fontSize = (13.5f * zoom).sp)
                                    }
                                    if (aiCard.memoryTrick.isNotBlank()) {
                                        Text("💡 ${aiCard.memoryTrick}", color = SafarColors.Mint, fontSize = (13f * zoom).sp)
                                    }
                                }
                            }
                        } else if (isAiLoading) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                CircularProgressIndicator(
                                    color = SafarColors.Gold,
                                    strokeWidth = 2.5.dp,
                                    modifier = Modifier.height(20.dp),
                                )
                                Text("AI समझा रहा है…", color = SafarColors.Muted, fontSize = 13.5.sp)
                            }
                        } else {
                            SafarToolPill(
                                label = "✨ AI Explain",
                                highlight = true,
                                onClick = { onAskAi(item) },
                                tag = "safar_quiz_ai_btn",
                            )
                        }
                        if (!aiError.isNullOrBlank()) {
                            Text(aiError, color = SafarColors.BadOutline, fontSize = 12.5.sp)
                        }
                    }
                }

                SafarWhitePillButton(
                    text = if (session.currentIndex + 1 >= session.items.size) "See Result" else "Next",
                    onClick = onNext,
                    tag = "safar_quiz_next_btn",
                )
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun SafarOptionTile(
    text: String,
    baseColor: Color,
    isAnswered: Boolean,
    isCorrect: Boolean,
    isSelected: Boolean,
    minHeightDp: Int,
    tag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val zoom = LocalSafarZoom.current
    val bgColor = when {
        !isAnswered -> baseColor
        isCorrect -> SafarColors.OkDark
        isSelected -> SafarColors.BadDark
        else -> baseColor
    }
    val border = when {
        isAnswered && isCorrect -> BorderStroke(3.dp, SafarColors.OkOutline)
        isAnswered && isSelected && !isCorrect -> BorderStroke(3.dp, SafarColors.BadOutline)
        else -> null
    }
    val alpha = if (isAnswered && !isCorrect && !isSelected) 0.30f else 1f

    Button(
        onClick = { if (!isAnswered) onClick() },
        shape = RoundedCornerShape(28.dp),
        border = border,
        colors = ButtonDefaults.buttonColors(
            containerColor = bgColor,
            contentColor = SafarColors.Ink,
        ),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp),
        modifier = modifier
            .alpha(alpha)
            .height(minHeightDp.dp)
            .testTag(tag),
    ) {
        Text(
            text = text,
            fontSize = (16f * zoom).sp,
            lineHeight = (21f * zoom).sp,
            fontWeight = FontWeight.ExtraBold,
            textAlign = TextAlign.Center,
            maxLines = 4,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun SafarLevelEndScreen(
    title: String,
    correct: Int,
    total: Int,
    stars: Int,
    hasNextLevel: Boolean,
    onNextLevel: () -> Unit,
    onPlayAgain: () -> Unit,
    onBackToMap: () -> Unit,
) {
    val zoom = LocalSafarZoom.current
    val pct = if (total > 0) ((correct * 100f) / total).roundToInt() else 0
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(SafarColors.HomeGradient)
            .padding(horizontal = 24.dp, vertical = 32.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 520.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                text = "★".repeat(stars.coerceIn(0, 3)) + "☆".repeat((3 - stars).coerceIn(0, 3)),
                color = SafarColors.Gold,
                fontSize = 72.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 6.sp,
                modifier = Modifier.testTag("safar_end_stars"),
            )
            Text(
                text = "$correct / $total सही",
                color = SafarColors.Ink,
                fontSize = (34f * zoom).sp,
                fontWeight = FontWeight.Black,
            )
            Text(
                text = when {
                    stars >= 3 -> "शानदार! $pct% सटीकता · 3 सितारे पक्के!"
                    stars == 2 -> "बढ़िया! $pct% सटीकता · अगला लेवल खुला!"
                    stars == 1 -> "अच्छी शुरुआत! $pct% सटीकता · अगला लेवल खुला!"
                    else -> "$pct% सटीकता · 50% लाकर अगला लेवल खोलें"
                },
                color = SafarColors.Muted,
                fontSize = (15.5f * zoom).sp,
                textAlign = TextAlign.Center,
            )
            Text(
                text = title,
                color = SafarColors.Mint,
                fontSize = (14f * zoom).sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(10.dp))
            if (hasNextLevel && stars >= 1) {
                SafarWhitePillButton(
                    text = "Next Level ▶",
                    onClick = onNextLevel,
                    tag = "safar_end_next_btn",
                )
            }
            SafarColorPillButton(
                text = "Play Again",
                bgColor = SafarColors.Purple,
                onClick = onPlayAgain,
                heightDp = 58,
                tag = "safar_end_replay_btn",
            )
            SafarColorPillButton(
                text = "Back to Map",
                bgColor = SafarColors.Pill,
                onClick = onBackToMap,
                heightDp = 56,
                tag = "safar_end_map_btn",
            )
        }
    }
}
