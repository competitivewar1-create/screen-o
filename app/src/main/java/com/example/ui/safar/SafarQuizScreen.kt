package com.example.ui.safar

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.ssc.ActiveQuizSession
import com.example.data.ssc.AiExplainCard
import com.example.data.ssc.AiGeneratedMcq
import com.example.data.ssc.AuditedQuestionResult
import com.example.data.ssc.QuizSessionItem
import kotlin.math.roundToInt

@Composable
fun SafarQuizScreen(
    session: ActiveQuizSession,
    lang: String,
    isBookmarked: Boolean,
    secondaryPrompt: String?,
    hasPairedTranslation: Boolean = false,
    isTranslating: Boolean = false,
    translationError: String? = null,
    activeDepth: String = "simple",
    aiCard: AiExplainCard?,
    isAiLoading: Boolean,
    aiError: String?,
    ntpcUpgradeMcq: AiGeneratedMcq? = null,
    isNtpcUpgrading: Boolean = false,
    ntpcUpgradeError: String? = null,
    isNtpcSaved: Boolean = false,
    auditResult: AuditedQuestionResult? = null,
    isAuditing: Boolean = false,
    auditError: String? = null,
    onBackToMap: () -> Unit,
    onToggleBookmark: (String) -> Unit,
    onToggleLang: () -> Unit,
    onTranslateAi: (String) -> Unit = {},
    onSelectOption: (Int) -> Unit,
    onAskAi: (QuizSessionItem, String, Boolean) -> Unit,
    onUpgradeNtpc: (QuizSessionItem) -> Unit = {},
    onSaveNtpcMcq: (QuizSessionItem, AiGeneratedMcq) -> Unit = { _, _ -> },
    onAskTutorFollowUp: (QuizSessionItem, Int?) -> Unit = { _, _ -> },
    onAuditQuestion: (QuizSessionItem) -> Unit = {},
    onPrev: () -> Unit = {},
    onSkipOrNext: (() -> Unit)? = null,
    onNext: () -> Unit,
) {
    val zoom = LocalSafarZoom.current
    val effectiveSkipOrNext = onSkipOrNext ?: onNext
    val density = LocalDensity.current
    val swipeThresholdPx = remember(density) { with(density) { 72.dp.toPx() } }
    var dragOffsetPx by remember(session.currentIndex) { mutableFloatStateOf(0f) }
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
        // Top segmented bar + Save, AI Translate & Language pills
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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    val canPrev = session.currentIndex > 0
                    val canNext = session.currentIndex + 1 < session.items.size || session.answered
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(999.dp))
                            .clickable(enabled = canPrev, onClick = onPrev)
                            .padding(horizontal = 6.dp, vertical = 4.dp)
                            .testTag("safar_quiz_prev_btn"),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "‹",
                            color = if (canPrev) SafarColors.Ink else SafarColors.Muted.copy(alpha = 0.35f),
                            fontSize = (20f * zoom).sp,
                            fontWeight = FontWeight.Black,
                        )
                    }
                    Text(
                        text = "${session.currentIndex + 1} / ${session.items.size}",
                        color = SafarColors.Muted,
                        fontSize = (13.5f * zoom).sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(999.dp))
                            .clickable(enabled = canNext, onClick = {
                                if (session.answered) onNext() else effectiveSkipOrNext()
                            })
                            .padding(horizontal = 6.dp, vertical = 4.dp)
                            .testTag("safar_quiz_next_arrow_btn"),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "›",
                            color = if (canNext) SafarColors.Ink else SafarColors.Muted.copy(alpha = 0.35f),
                            fontSize = (20f * zoom).sp,
                            fontWeight = FontWeight.Black,
                        )
                    }
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (!hasPairedTranslation && !session.isCustomAiQuiz) {
                        SafarToolPill(
                            label = if (isTranslating) "⏳" else "🌐 AI",
                            onClick = { if (!isTranslating) onTranslateAi(item.id) },
                            tag = "safar_quiz_translate_btn",
                        )
                    }
                    SafarToolPill(
                        label = when (lang) { "en" -> "EN"; "bi" -> "HI+EN"; else -> "HI" },
                        onClick = onToggleLang,
                        tag = "safar_quiz_lang_btn",
                    )
                }
            }
        }

        // Scrollable quiz body (with left/right horizontal swipe support)
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .widthIn(max = 640.dp)
                .align(Alignment.CenterHorizontally)
                .pointerInput(session.currentIndex, session.answered, session.items.size) {
                    detectHorizontalDragGestures(
                        onDragStart = { dragOffsetPx = 0f },
                        onDragCancel = { dragOffsetPx = 0f },
                        onDragEnd = {
                            val total = dragOffsetPx
                            dragOffsetPx = 0f
                            when {
                                total < -swipeThresholdPx -> {
                                    if (session.answered) onNext() else effectiveSkipOrNext()
                                }
                                total > swipeThresholdPx -> {
                                    if (session.currentIndex > 0) onPrev()
                                }
                            }
                        },
                        onHorizontalDrag = { _, dragAmount ->
                            dragOffsetPx = (dragOffsetPx + dragAmount).coerceIn(-220f, 220f)
                        },
                    )
                }
                .graphicsLayer {
                    translationX = (dragOffsetPx * 0.25f).coerceIn(-64f, 64f)
                }
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp),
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
                    text = if (session.currentIndex > 0) "← स्वाइप: पिछला / अगला →" else "← स्वाइप: अगला / स्किप",
                    color = SafarColors.Muted.copy(alpha = 0.72f),
                    fontSize = (10.5f * zoom).sp,
                    textAlign = TextAlign.Center,
                )
            }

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
            if (!translationError.isNullOrBlank()) {
                Text(
                    text = translationError,
                    color = SafarColors.BadOutline,
                    fontSize = 12.sp,
                    textAlign = TextAlign.Center,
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
                        verticalArrangement = Arrangement.spacedBy(12.dp),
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

                        // Full AI Brain Action Bar (every question!)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            SafarToolPill(
                                label = "✨ Simple AI",
                                highlight = aiCard != null && activeDepth == "simple",
                                onClick = { onAskAi(item, "simple", false) },
                                tag = "safar_quiz_ai_btn",
                            )
                            SafarToolPill(
                                label = "🧠 Deep NTPC",
                                highlight = aiCard != null && activeDepth == "deep",
                                onClick = { onAskAi(item, "deep", false) },
                                tag = "safar_quiz_ai_deep_btn",
                            )
                            SafarToolPill(
                                label = if (isNtpcUpgrading) "⏳ Upgrading…" else "🔥 NTPC 2026 Q",
                                highlight = ntpcUpgradeMcq != null,
                                onClick = { if (!isNtpcUpgrading) onUpgradeNtpc(item) },
                                tag = "safar_quiz_ntpc_btn",
                            )
                            SafarToolPill(
                                label = "💬 Doubt?",
                                onClick = { onAskTutorFollowUp(item, session.selectedOrigIdx) },
                                tag = "safar_quiz_doubt_btn",
                            )
                            SafarToolPill(
                                label = when {
                                    isAuditing -> "⏳ Auditing…"
                                    auditResult != null -> "🛡️ Verified"
                                    else -> "🛡️ Audit"
                                },
                                highlight = auditResult != null,
                                onClick = { if (!isAuditing) onAuditQuestion(item) },
                                tag = "safar_quiz_audit_btn",
                            )
                            if (aiCard != null && !isAiLoading) {
                                SafarToolPill(
                                    label = "↻",
                                    onClick = { onAskAi(item, activeDepth, true) },
                                    tag = "safar_quiz_ai_refresh",
                                )
                            }
                        }

                        if (auditResult != null) {
                            val badgeCol = when (auditResult.verdict) {
                                "fixed_error" -> SafarColors.BadOutline
                                "verified" -> SafarColors.Mint
                                else -> SafarColors.Gold
                            }
                            val badgeTitle = when (auditResult.verdict) {
                                "fixed_error" -> "🛠 Specialist Fixed Error"
                                "verified" -> "✅ Specialist Verified"
                                else -> "✨ Specialist Upgraded"
                            }
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = badgeCol.copy(alpha = 0.14f),
                                border = BorderStroke(1.dp, badgeCol.copy(alpha = 0.5f)),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Text(
                                        text = "$badgeTitle · ${auditResult.issueSummary}",
                                        color = badgeCol,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    if (auditResult.memoryTrick.isNotBlank()) {
                                        Text(
                                            text = "💡 ${auditResult.memoryTrick}",
                                            color = SafarColors.Ink,
                                            fontSize = 12.sp,
                                        )
                                    }
                                    if (auditResult.examTrap.isNotBlank()) {
                                        Text(
                                            text = "⚠ ${auditResult.examTrap}",
                                            color = SafarColors.BadOutline,
                                            fontSize = 12.sp,
                                        )
                                    }
                                }
                            }
                        }
                        if (!auditError.isNullOrBlank()) {
                            Text(
                                text = auditError,
                                color = SafarColors.BadOutline,
                                fontSize = 12.sp,
                            )
                        }

                        if (isAiLoading) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.padding(vertical = 4.dp),
                            ) {
                                CircularProgressIndicator(
                                    color = SafarColors.Gold,
                                    strokeWidth = 2.5.dp,
                                    modifier = Modifier.size(20.dp),
                                )
                                Text(
                                    text = if (activeDepth == "deep") "Gemini Deep NTPC breakdown बना रहा है…" else "Gemini AI समझा रहा है…",
                                    color = SafarColors.Muted,
                                    fontSize = 13.5.sp,
                                )
                            }
                        } else if (aiCard != null) {
                            SafarFullAiExplainCard(card = aiCard, zoom = zoom)
                        }

                        if (!aiError.isNullOrBlank()) {
                            Text(aiError, color = SafarColors.BadOutline, fontSize = 12.5.sp)
                        }

                        // Inline interactive NTPC 2026 Upgraded Question card
                        if (!ntpcUpgradeError.isNullOrBlank()) {
                            Text(ntpcUpgradeError, color = SafarColors.BadOutline, fontSize = 12.5.sp)
                        }
                        if (ntpcUpgradeMcq != null) {
                            SafarNtpcUpgradeCard(
                                qid = item.id,
                                mcq = ntpcUpgradeMcq,
                                isSaved = isNtpcSaved,
                                zoom = zoom,
                                onSave = { onSaveNtpcMcq(item, ntpcUpgradeMcq) },
                            )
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
private fun SafarFullAiExplainCard(
    card: AiExplainCard,
    zoom: Float,
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = SafarColors.Pill,
        border = BorderStroke(1.2.dp, SafarColors.Gold.copy(alpha = 0.55f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp),
        ) {
            // Header: Concept Title + Difficulty + Depth badge
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "✨ ${card.conceptTitle.ifBlank { "AI Explanation" }}",
                    color = SafarColors.Gold,
                    fontWeight = FontWeight.Black,
                    fontSize = (14.5f * zoom).sp,
                    modifier = Modifier.weight(1f),
                )
                val diffColor = when (card.difficulty.lowercase()) {
                    "easy" -> SafarColors.Mint
                    "hard" -> SafarColors.Pink
                    else -> SafarColors.Cyan
                }
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = diffColor.copy(alpha = 0.2f),
                    border = BorderStroke(1.dp, diffColor.copy(alpha = 0.7f)),
                ) {
                    Text(
                        text = "${if (card.depth == "deep") "DEEP · " else ""}${card.difficulty}",
                        color = diffColor,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
            }

            if (card.topicTag.isNotBlank()) {
                Text(
                    text = "📌 ${card.topicTag}",
                    color = SafarColors.Muted,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                )
            }

            if (card.oneLiner.isNotBlank()) {
                Text(
                    text = card.oneLiner,
                    color = SafarColors.Ink,
                    fontSize = (13.8f * zoom).sp,
                    lineHeight = (20f * zoom).sp,
                    fontWeight = FontWeight.Bold,
                )
            }

            if (card.correctReason.isNotBlank()) {
                Text(
                    text = card.correctReason,
                    color = SafarColors.Ink.copy(alpha = 0.92f),
                    fontSize = (13.2f * zoom).sp,
                    lineHeight = (19.5f * zoom).sp,
                )
            }

            // Option-by-option breakdown
            if (card.optionsBreakdown.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text(
                        text = "Option-by-Option Breakdown",
                        color = SafarColors.Gold,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Black,
                    )
                    card.optionsBreakdown.forEach { ob ->
                        val tint = if (ob.isCorrect) SafarColors.Mint else SafarColors.Pink
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = tint.copy(alpha = 0.12f),
                            border = BorderStroke(1.dp, tint.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = "${if (ob.isCorrect) "✓" else "✕"} ${ob.option}: ${ob.why}",
                                color = SafarColors.Ink,
                                fontSize = (12.5f * zoom).sp,
                                lineHeight = (17.5f * zoom).sp,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                            )
                        }
                    }
                }
            }

            // Memory Trick
            if (card.memoryTrick.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = SafarColors.Mint.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, SafarColors.Mint.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "💡 Memory Trick: ${card.memoryTrick}",
                        color = SafarColors.Mint,
                        fontSize = (13f * zoom).sp,
                        lineHeight = (18.5f * zoom).sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(10.dp),
                    )
                }
            }

            // Exam Trap Warning
            if (card.examTrap.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = SafarColors.Pink.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, SafarColors.Pink.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "⚠ Exam Trap: ${card.examTrap}",
                        color = SafarColors.BadOutline,
                        fontSize = (12.8f * zoom).sp,
                        lineHeight = (18f * zoom).sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(10.dp),
                    )
                }
            }

            // Bonus Related Facts
            if (card.bonusFacts.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "⚡ Extra High-Yield Facts",
                        color = SafarColors.Cyan,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Black,
                    )
                    card.bonusFacts.forEach { fact ->
                        Text(
                            text = "• $fact",
                            color = SafarColors.Ink.copy(alpha = 0.90f),
                            fontSize = (12.5f * zoom).sp,
                            lineHeight = (18f * zoom).sp,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SafarNtpcUpgradeCard(
    qid: String,
    mcq: AiGeneratedMcq,
    isSaved: Boolean,
    zoom: Float,
    onSave: () -> Unit,
) {
    val shuffledOrder = remember(qid, mcq.prompt) { mcq.options.indices.shuffled() }
    var pickedOrigIdx by remember(qid, mcq.prompt) { mutableStateOf<Int?>(null) }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = SafarColors.Bg.copy(alpha = 0.85f),
        border = BorderStroke(1.5.dp, SafarColors.Gold),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "🔥 NTPC 2026 Level Upgrade",
                    color = SafarColors.Gold,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Black,
                    modifier = Modifier.weight(1f),
                )
                SafarToolPill(
                    label = if (isSaved) "✓ Saved" else "+ Save",
                    highlight = isSaved,
                    onClick = { if (!isSaved) onSave() },
                    tag = "safar_ntpc_save_btn",
                )
            }
            Text(
                text = mcq.prompt,
                color = SafarColors.Ink,
                fontSize = (13.5f * zoom).sp,
                lineHeight = (19.5f * zoom).sp,
                fontWeight = FontWeight.Bold,
            )
            shuffledOrder.forEach { origIdx ->
                val opt = mcq.options.getOrNull(origIdx).orEmpty()
                val answered = pickedOrigIdx != null
                val isCorrect = origIdx == 0
                val isPicked = pickedOrigIdx == origIdx
                val bg = when {
                    !answered -> SafarColors.Card
                    isCorrect -> SafarColors.OkDark
                    isPicked -> SafarColors.BadDark
                    else -> SafarColors.Card.copy(alpha = 0.45f)
                }
                val brd = when {
                    answered && isCorrect -> SafarColors.OkOutline
                    answered && isPicked -> SafarColors.BadOutline
                    else -> SafarColors.Border
                }
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = bg,
                    border = BorderStroke(1.dp, brd),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable(enabled = !answered) { pickedOrigIdx = origIdx },
                ) {
                    Text(
                        text = opt,
                        color = SafarColors.Ink,
                        fontSize = (12.8f * zoom).sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    )
                }
            }
            if (pickedOrigIdx != null && mcq.explanation.isNotBlank()) {
                Text(
                    text = "💡 ${mcq.explanation}",
                    color = SafarColors.Mint,
                    fontSize = (12.5f * zoom).sp,
                    lineHeight = (18f * zoom).sp,
                )
            }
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
            .heightIn(min = minHeightDp.dp)
            .testTag(tag),
    ) {
        Text(
            text = text,
            fontSize = (15.5f * zoom).sp,
            lineHeight = (21f * zoom).sp,
            fontWeight = FontWeight.ExtraBold,
            textAlign = TextAlign.Center,
            maxLines = 6,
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
    isLevelQuiz: Boolean = true,
    wrongCount: Int = 0,
    onNextLevel: () -> Unit,
    onRetryWrong: (() -> Unit)? = null,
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
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text = "★".repeat(stars.coerceIn(0, 3)) + "☆".repeat((3 - stars).coerceIn(0, 3)),
                color = SafarColors.Gold,
                fontSize = 68.sp,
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
                text = if (isLevelQuiz) {
                    when {
                        stars >= 3 -> "शानदार! $pct% सटीकता · 3 सितारे पक्के!"
                        stars == 2 -> "बढ़िया! $pct% सटीकता · अगला लेवल खुला!"
                        stars == 1 -> "अच्छी शुरुआत! $pct% सटीकता · अगला लेवल खुला!"
                        else -> "$pct% सटीकता · 50% लाकर अगला लेवल खोलें"
                    }
                } else {
                    when {
                        pct >= 85 -> "शानदार स्कोर! $pct% सटीकता"
                        pct >= 60 -> "बढ़िया अभ्यास! $pct% सटीकता"
                        else -> "$pct% सटीकता · गलत सवाल दोहराकर स्कोर बढ़ाएँ"
                    }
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
            Spacer(Modifier.height(6.dp))
            if (isLevelQuiz && hasNextLevel && stars >= 1) {
                SafarWhitePillButton(
                    text = "Next Level ▶",
                    onClick = onNextLevel,
                    tag = "safar_end_next_btn",
                )
            }
            if (wrongCount > 0 && onRetryWrong != null) {
                SafarColorPillButton(
                    text = "🔁 गलत सवाल दोहराएँ ($wrongCount)",
                    bgColor = SafarColors.Pink,
                    onClick = onRetryWrong,
                    heightDp = 56,
                    tag = "safar_end_retry_wrong_btn",
                )
            }
            SafarColorPillButton(
                text = "Play Again",
                bgColor = SafarColors.Purple,
                onClick = onPlayAgain,
                heightDp = 56,
                tag = "safar_end_replay_btn",
            )
            SafarColorPillButton(
                text = if (isLevelQuiz) "Back to Map" else "Back",
                bgColor = SafarColors.Pill,
                onClick = onBackToMap,
                heightDp = 54,
                tag = "safar_end_map_btn",
            )
        }
    }
}
