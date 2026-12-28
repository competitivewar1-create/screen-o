package com.example.ui.safar

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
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
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

/**
 * Exact Mera Safar v32 focus quiz UI (#skin + #qtools + .qmeta + .why + single-column A/B/C/D options).
 */
@Composable
fun SafarQuizScreen(
    session: ActiveQuizSession,
    lang: String,
    isBookmarked: Boolean,
    displayPrompt: String? = null,
    displayOptions: List<String>? = null,
    displayExplanation: String? = null,
    secondaryPrompt: String?,
    secondaryOptions: List<String>? = null,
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
    wrongReason: String = "",
    onSetWrongReason: (String, String) -> Unit = { _, _ -> },
    onCycleTheme: () -> Unit = {},
    onSaveAndExit: () -> Unit = {},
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

    val activePrompt = displayPrompt?.takeIf(String::isNotBlank) ?: item.prompt
    val activeOptions = if (displayOptions != null && displayOptions.size == item.options.size) displayOptions else item.options
    val activeExplanation = displayExplanation?.takeIf(String::isNotBlank) ?: item.explanation

    // Live per-question timer + adaptive ETA (baseline 20s/Q, auto-adjusts faster as you answer quickly!)
    var elapsedSec by remember(session.currentIndex, item.id) { mutableIntStateOf(0) }
    var recordedPaceSamples by remember(session.title, session.items.size) { mutableStateOf(emptyList<Int>()) }
    var recordedIndices by remember(session.title, session.items.size) { mutableStateOf(emptySet<Int>()) }

    LaunchedEffect(session.currentIndex, item.id, session.answered) {
        if (session.answered) {
            if (session.currentIndex !in recordedIndices) {
                recordedIndices = recordedIndices + session.currentIndex
                val sample = elapsedSec.coerceIn(2, 90)
                recordedPaceSamples = recordedPaceSamples + sample
            }
            return@LaunchedEffect
        }
        while (true) {
            delay(1000L)
            elapsedSec += 1
        }
    }

    val baselineSecPerQ = 20f
    val currentPaceSec = remember(recordedPaceSamples) {
        if (recordedPaceSamples.isEmpty()) {
            baselineSecPerQ
        } else {
            val avg = recordedPaceSamples.average().toFloat()
            val weight = (recordedPaceSamples.size / 3f).coerceIn(0f, 1f)
            (baselineSecPerQ * (1f - weight) + avg * weight).coerceIn(3f, 90f)
        }
    }
    val remainingCount = (session.items.size - session.currentIndex - if (session.answered) 1 else 0).coerceAtLeast(0)
    val etaSeconds = if (remainingCount <= 0) 0 else {
        val deduct = if (!session.answered) elapsedSec.coerceAtMost(currentPaceSec.roundToInt()) else 0
        ((remainingCount * currentPaceSec) - deduct).roundToInt().coerceAtLeast(1)
    }
    val isFasterThanBaseline = recordedPaceSamples.isNotEmpty() && currentPaceSec < baselineSecPerQ - 0.5f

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
        // Floating focus toolbar matching v32 `#qtools`: ✕ | ☆ Save | 💾 | 🎨 Theme
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 640.dp)
                .align(Alignment.CenterHorizontally)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FocusToolButton("✕", "Close quiz", onBackToMap, "safar_quiz_close_btn")
                Spacer(Modifier.weight(1f))
                FocusToolButton(
                    text = if (isBookmarked) "★" else "☆",
                    desc = "Bookmark question",
                    onClick = { onToggleBookmark(item.id) },
                    tag = "safar_quiz_save_btn",
                    highlight = isBookmarked,
                )
                FocusToolButton("💾", "Save progress and exit", onSaveAndExit, "safar_quiz_save_exit_btn")
                FocusToolButton("🎨", "Switch theme", onCycleTheme, "safar_quiz_theme_btn")
            }

            // Segmented 10-bar progress strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(999.dp))
                    .clickable(onClick = onBackToMap)
                    .padding(vertical = 4.dp)
                    .testTag("safar_quiz_progress_bar"),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                repeat(segments) { seg ->
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(7.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(if (seg < filledSeg) SafarColors.Mint else SafarColors.SegTrack),
                    )
                }
            }

            // v32 `.qmeta` row: counter + adaptive ETA (20s/Q baseline) + live timer + offline HI/EN toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "${session.currentIndex + 1} / ${session.items.size}",
                        color = SafarColors.Muted,
                        fontSize = (14f * zoom).sp,
                        fontWeight = FontWeight.Bold,
                    )
                    if (remainingCount > 0) {
                        Text(
                            text = "⏳ ETA ~${formatSafarEta(etaSeconds)} · ${currentPaceSec.roundToInt()}s/Q",
                            color = if (isFasterThanBaseline) SafarColors.OkOutline else SafarColors.Accent,
                            fontSize = (11.5f * zoom).sp,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.testTag("safar_quiz_eta"),
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "⏱ ${elapsedSec}s",
                        color = SafarColors.Muted,
                        fontSize = (13.5f * zoom).sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.testTag("safar_quiz_timer"),
                    )
                    SafarToolPill(
                        label = when (lang) { "en" -> "EN"; "bi" -> "HI+EN"; else -> "HI" },
                        highlight = lang != "hi",
                        onClick = onToggleLang,
                        tag = "safar_quiz_lang_btn",
                    )
                }
            }
        }

        // Scrollable quiz body with swipe left/right navigation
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
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = session.title,
                color = SafarColors.Accent,
                fontSize = (12.5f * zoom).sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )

            Text(
                text = activePrompt,
                color = SafarColors.Ink,
                fontSize = (21f * zoom).sp,
                lineHeight = (29f * zoom).sp,
                fontWeight = FontWeight.ExtraBold,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
            )

            if (!secondaryPrompt.isNullOrBlank()) {
                Text(
                    text = secondaryPrompt,
                    color = SafarColors.Muted,
                    fontSize = (14.5f * zoom).sp,
                    lineHeight = (20f * zoom).sp,
                    modifier = Modifier.fillMaxWidth(),
                )
            } else if (lang != "hi" && !hasPairedTranslation && !session.isCustomAiQuiz) {
                Text(
                    text = "Offline: Hindi only (English not bundled for this question)",
                    color = SafarColors.Muted.copy(alpha = 0.78f),
                    fontSize = 11.5.sp,
                )
            }

            Spacer(Modifier.height(4.dp))

            // Single-column options matching v32 `#skin` (`::before` A/B/C/D badge, minHeight 62.dp)
            val order = item.shuffledOrder.ifEmpty { activeOptions.indices.toList() }
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                order.forEachIndexed { pos, origIdx ->
                    val letter = ('A' + pos).toString()
                    val secOpt = secondaryOptions?.getOrNull(origIdx)?.takeIf {
                        lang == "bi" && it.isNotBlank() && !it.equals(activeOptions.getOrNull(origIdx), ignoreCase = true)
                    }
                    SafarV32OptionRow(
                        letter = letter,
                        text = activeOptions.getOrNull(origIdx).orEmpty(),
                        secondaryText = secOpt,
                        isAnswered = session.answered,
                        isCorrect = origIdx == 0,
                        isSelected = session.selectedOrigIdx == origIdx,
                        tag = "safar_opt_$pos",
                        onClick = { onSelectOption(origIdx) },
                    )
                }
            }

            if (session.answered) {
                val isOk = session.selectedOrigIdx == 0
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = SafarColors.Card,
                    border = BorderStroke(1.dp, if (isOk) SafarColors.OkOutline else SafarColors.BadOutline),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        // Exact v32 "गलती क्यों?" mistake-reason chips on wrong answer
                        if (!isOk) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = "गलती क्यों?",
                                    color = SafarColors.Muted,
                                    fontSize = (13f * zoom).sp,
                                    fontWeight = FontWeight.Bold,
                                )
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    listOf("पता नहीं था", "Confuse हुआ", "जल्दबाज़ी").forEach { reason ->
                                        val selected = wrongReason == reason
                                        Surface(
                                            shape = RoundedCornerShape(999.dp),
                                            color = if (selected) SafarColors.Accent else SafarColors.Bg,
                                            border = BorderStroke(1.dp, if (selected) SafarColors.Accent else SafarColors.Border),
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .clip(RoundedCornerShape(999.dp))
                                                .clickable { onSetWrongReason(item.id, reason) }
                                                .testTag("why_${reason.hashCode()}"),
                                        ) {
                                            Text(
                                                text = reason,
                                                color = if (selected) SafarColors.AccentInk else SafarColors.Ink,
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        Text(
                            text = if (isOk) "✓ बिल्कुल सही!" else "✕ सही उत्तर: ${activeOptions.firstOrNull().orEmpty()}",
                            color = if (isOk) SafarColors.OkOutline else SafarColors.BadOutline,
                            fontSize = (15.5f * zoom).sp,
                            fontWeight = FontWeight.Black,
                        )

                        val noteParts = remember(item.id, activeExplanation, item.detail, item.extra) {
                            listOf(activeExplanation, item.detail, item.extra)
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
                                    text = "मुख्य फ़ैक्ट्स",
                                    color = SafarColors.Accent,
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

                        // Full AI Brain Action Bar (preserved seamlessly)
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
                                "verified" -> SafarColors.OkOutline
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
                            Text(auditError, color = SafarColors.BadOutline, fontSize = 12.sp)
                        }

                        if (isAiLoading) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.padding(vertical = 4.dp),
                            ) {
                                CircularProgressIndicator(
                                    color = SafarColors.Accent,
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

            // Compact Prev / Skip footer
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SafarColorPillButton(
                    text = "‹ Previous",
                    bgColor = SafarColors.Card,
                    enabled = session.currentIndex > 0,
                    heightDp = 48,
                    tag = "safar_quiz_prev_btn",
                    onClick = onPrev,
                    modifier = Modifier.weight(1f),
                )
                SafarColorPillButton(
                    text = if (session.answered) "Next ›" else "Skip ›",
                    bgColor = SafarColors.Card,
                    enabled = session.currentIndex + 1 < session.items.size || session.answered,
                    heightDp = 48,
                    tag = "safar_quiz_next_arrow_btn",
                    onClick = { if (session.answered) onNext() else effectiveSkipOrNext() },
                    modifier = Modifier.weight(1f),
                )
            }

            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun FocusToolButton(
    text: String,
    desc: String,
    onClick: () -> Unit,
    tag: String,
    highlight: Boolean = false,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (highlight) SafarColors.SelBg else SafarColors.Card,
        border = BorderStroke(1.dp, if (highlight) SafarColors.Accent else SafarColors.Border),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .size(width = 48.dp, height = 46.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag(tag),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = text,
                color = if (highlight) SafarColors.Gold else SafarColors.Ink,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

/**
 * Exact Mera Safar v32 option row:
 *   Single column, minHeight 62.dp, 16.dp radius, 34.dp rounded-10.dp letter badge (A/B/C/D).
 */
@Composable
private fun SafarV32OptionRow(
    letter: String,
    text: String,
    secondaryText: String? = null,
    isAnswered: Boolean,
    isCorrect: Boolean,
    isSelected: Boolean,
    tag: String,
    onClick: () -> Unit,
) {
    val zoom = LocalSafarZoom.current
    val bgColor = when {
        !isAnswered -> SafarColors.Card
        isCorrect -> SafarColors.OkDark
        isSelected -> SafarColors.BadDark
        else -> SafarColors.Card
    }
    val borderColor = when {
        !isAnswered -> SafarColors.Border
        isCorrect -> SafarColors.OkOutline
        isSelected -> SafarColors.BadOutline
        else -> SafarColors.Border
    }
    val badgeBg = when {
        !isAnswered -> SafarColors.Pill
        isCorrect -> SafarColors.OkOutline.copy(alpha = 0.25f)
        isSelected -> SafarColors.BadOutline.copy(alpha = 0.25f)
        else -> SafarColors.Pill
    }
    val alpha = if (isAnswered && !isCorrect && !isSelected) 0.45f else 1f

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = bgColor,
        border = BorderStroke(1.2.dp, borderColor),
        modifier = Modifier
            .fillMaxWidth()
            .alpha(alpha)
            .heightIn(min = 62.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(enabled = !isAnswered, onClick = onClick)
            .testTag(tag),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(badgeBg),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = when {
                        isAnswered && isCorrect -> "✓"
                        isAnswered && isSelected -> "✕"
                        else -> letter
                    },
                    color = when {
                        isAnswered && isCorrect -> SafarColors.OkOutline
                        isAnswered && isSelected -> SafarColors.BadOutline
                        else -> SafarColors.Ink
                    },
                    fontSize = 14.sp,
                    fontWeight = FontWeight.ExtraBold,
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = text,
                    color = SafarColors.Ink,
                    fontSize = (15.5f * zoom).sp,
                    lineHeight = (22f * zoom).sp,
                    fontWeight = FontWeight.SemiBold,
                )
                if (!secondaryText.isNullOrBlank()) {
                    Text(
                        text = secondaryText,
                        color = SafarColors.Muted,
                        fontSize = (12.8f * zoom).sp,
                        lineHeight = (18f * zoom).sp,
                    )
                }
            }
        }
    }
}

@Composable
private fun SafarFullAiExplainCard(
    card: AiExplainCard,
    zoom: Float,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = SafarColors.Pill,
        border = BorderStroke(1.dp, SafarColors.Accent.copy(alpha = 0.55f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "✨ ${card.conceptTitle.ifBlank { "AI Explanation" }}",
                    color = SafarColors.Accent,
                    fontWeight = FontWeight.Black,
                    fontSize = (14.5f * zoom).sp,
                    modifier = Modifier.weight(1f),
                )
                val diffColor = when (card.difficulty.lowercase()) {
                    "easy" -> SafarColors.OkOutline
                    "hard" -> SafarColors.BadOutline
                    else -> SafarColors.Gold
                }
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = diffColor.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, diffColor.copy(alpha = 0.6f)),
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
                Text("📌 ${card.topicTag}", color = SafarColors.Muted, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
            }
            if (card.oneLiner.isNotBlank()) {
                Text(card.oneLiner, color = SafarColors.Ink, fontSize = (13.8f * zoom).sp, fontWeight = FontWeight.Bold)
            }
            if (card.correctReason.isNotBlank()) {
                Text(card.correctReason, color = SafarColors.Ink.copy(alpha = 0.92f), fontSize = (13.2f * zoom).sp)
            }
            if (card.optionsBreakdown.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text("Option-by-Option Breakdown", color = SafarColors.Accent, fontSize = 11.5.sp, fontWeight = FontWeight.Black)
                    card.optionsBreakdown.forEach { ob ->
                        val tint = if (ob.isCorrect) SafarColors.OkOutline else SafarColors.BadOutline
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = tint.copy(alpha = 0.12f),
                            border = BorderStroke(1.dp, tint.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = "${if (ob.isCorrect) "✓" else "✕"} ${ob.option}: ${ob.why}",
                                color = SafarColors.Ink,
                                fontSize = (12.5f * zoom).sp,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                            )
                        }
                    }
                }
            }
            if (card.memoryTrick.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = SafarColors.OkDark,
                    border = BorderStroke(1.dp, SafarColors.OkOutline.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "💡 Memory Trick: ${card.memoryTrick}",
                        color = SafarColors.OkOutline,
                        fontSize = (13f * zoom).sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(10.dp),
                    )
                }
            }
            if (card.examTrap.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = SafarColors.BadDark,
                    border = BorderStroke(1.dp, SafarColors.BadOutline.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "⚠ Exam Trap: ${card.examTrap}",
                        color = SafarColors.BadOutline,
                        fontSize = (12.8f * zoom).sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(10.dp),
                    )
                }
            }
            if (card.bonusFacts.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("⚡ Extra High-Yield Facts", color = SafarColors.Accent, fontSize = 11.5.sp, fontWeight = FontWeight.Black)
                    card.bonusFacts.forEach { fact ->
                        Text("• $fact", color = SafarColors.Ink.copy(alpha = 0.9f), fontSize = (12.5f * zoom).sp)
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
        shape = RoundedCornerShape(16.dp),
        color = SafarColors.Bg,
        border = BorderStroke(1.2.dp, SafarColors.Accent),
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
            Text(mcq.prompt, color = SafarColors.Ink, fontSize = (13.5f * zoom).sp, fontWeight = FontWeight.Bold)
            shuffledOrder.forEach { origIdx ->
                val opt = mcq.options.getOrNull(origIdx).orEmpty()
                val answered = pickedOrigIdx != null
                val isCorrect = origIdx == 0
                val isPicked = pickedOrigIdx == origIdx
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = when {
                        !answered -> SafarColors.Card
                        isCorrect -> SafarColors.OkDark
                        isPicked -> SafarColors.BadDark
                        else -> SafarColors.Card.copy(alpha = 0.5f)
                    },
                    border = BorderStroke(
                        1.dp,
                        when {
                            answered && isCorrect -> SafarColors.OkOutline
                            answered && isPicked -> SafarColors.BadOutline
                            else -> SafarColors.Border
                        },
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(enabled = !answered) { pickedOrigIdx = origIdx },
                ) {
                    Text(opt, color = SafarColors.Ink, fontSize = (12.8f * zoom).sp, modifier = Modifier.padding(12.dp))
                }
            }
            if (pickedOrigIdx != null && mcq.explanation.isNotBlank()) {
                Text("💡 ${mcq.explanation}", color = SafarColors.OkOutline, fontSize = (12.5f * zoom).sp)
            }
        }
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
    weakChapters: List<Pair<String, Int>> = emptyList(),
    onNextLevel: () -> Unit,
    onRetryWrong: (() -> Unit)? = null,
    onPlayAgain: () -> Unit,
    onBackToMap: () -> Unit,
) {
    val zoom = LocalSafarZoom.current
    val pct = if (total > 0) ((correct * 100f) / total).roundToInt() else 0
    val xpEarned = total * 2 + correct * 8
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(SafarColors.Bg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 28.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 460.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "★".repeat(stars.coerceIn(0, 3)) + "☆".repeat((3 - stars).coerceIn(0, 3)),
                color = SafarColors.Gold,
                fontSize = 58.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 6.sp,
                modifier = Modifier.testTag("safar_end_stars"),
            )
            Text(
                text = "$correct / $total सही",
                color = SafarColors.Ink,
                fontSize = (32f * zoom).sp,
                fontWeight = FontWeight.Black,
            )
            Text(
                text = if (isLevelQuiz) {
                    if (stars >= 1) "लेवल पूरा! ($pct%)" else "आधे सही कीजिए ($pct%), तभी अगला लेवल खुलेगा"
                } else {
                    "$pct% सटीकता · $title"
                },
                color = SafarColors.Muted,
                fontSize = (15f * zoom).sp,
                textAlign = TextAlign.Center,
            )
            // Exact v32 XP + Weak Chapters card
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = SafarColors.Card,
                border = BorderStroke(1.dp, SafarColors.Border),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = "+$xpEarned XP",
                        color = SafarColors.OkOutline,
                        fontSize = (20f * zoom).sp,
                        fontWeight = FontWeight.Black,
                    )
                    weakChapters.take(3).forEach { (chap, cnt) ->
                        Text(
                            text = "कमज़ोर: $chap ($cnt)",
                            color = SafarColors.BadOutline,
                            fontSize = (13.5f * zoom).sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }

            Spacer(Modifier.height(4.dp))
            if (isLevelQuiz && hasNextLevel && stars >= 1) {
                SafarWhitePillButton(
                    text = "Next Level",
                    onClick = onNextLevel,
                    tag = "safar_end_next_btn",
                )
            }
            if (wrongCount > 0 && onRetryWrong != null) {
                SafarColorPillButton(
                    text = "🔁 गलत सवाल दोहराएँ ($wrongCount)",
                    bgColor = SafarColors.Card,
                    onClick = onRetryWrong,
                    heightDp = 52,
                    tag = "safar_end_retry_wrong_btn",
                )
            }
            SafarColorPillButton(
                text = "Play Again",
                bgColor = SafarColors.Card,
                onClick = onPlayAgain,
                heightDp = 52,
                tag = "safar_end_replay_btn",
            )
            SafarColorPillButton(
                text = if (isLevelQuiz) "Map" else "My Journey",
                bgColor = SafarColors.Pill,
                onClick = onBackToMap,
                heightDp = 50,
                tag = "safar_end_map_btn",
            )
        }
    }
}
