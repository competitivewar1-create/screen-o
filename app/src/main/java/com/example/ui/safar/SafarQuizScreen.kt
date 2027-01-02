package com.example.ui.safar

import android.app.Activity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material3.HorizontalDivider
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.ssc.ActiveQuizSession
import com.example.data.ssc.AiExplainCard
import com.example.data.ssc.AiGeneratedMcq
import com.example.data.ssc.AuditedQuestionResult
import com.example.data.ssc.QuizSessionItem
import kotlin.math.roundToInt

/**
 * Clean, calm, single-question focus quiz screen:
 *   - 1 question per screen
 *   - 4 bilingual options
 *   - Save (☆/★) + HI+EN / HI / EN toggle + progress bar
 *   - Immediate bilingual explanation after answering
 *   - Zero popup dialogs or toolbar clutter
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
    secondaryExplanation: String? = null,
    hasPairedTranslation: Boolean = false,
    isTranslating: Boolean = false,
    translationError: String? = null,
    activeDepth: String = "simple",
    aiCard: AiExplainCard? = null,
    isAiLoading: Boolean = false,
    aiError: String? = null,
    ntpcUpgradeMcq: AiGeneratedMcq? = null,
    isNtpcUpgrading: Boolean = false,
    ntpcUpgradeError: String? = null,
    isNtpcSaved: Boolean = false,
    auditResult: AuditedQuestionResult? = null,
    isAuditing: Boolean = false,
    auditError: String? = null,
    themeIcon: String = "☀️",
    onToggleAutoAdvance: () -> Unit = {},
    onCycleTheme: () -> Unit = {},
    onSaveAndExit: () -> Unit = {},
    onBackToMap: () -> Unit,
    onToggleBookmark: (String) -> Unit,
    onToggleLang: () -> Unit,
    onTranslateAi: (String) -> Unit = {},
    onSelectOption: (Int) -> Unit,
    onAskAi: (QuizSessionItem, String, Boolean) -> Unit = { _, _, _ -> },
    onUpgradeNtpc: (QuizSessionItem) -> Unit = {},
    onSaveNtpcMcq: (QuizSessionItem, AiGeneratedMcq) -> Unit = { _, _ -> },
    onAskTutorFollowUp: (QuizSessionItem, Int?) -> Unit = { _, _ -> },
    onAuditQuestion: (QuizSessionItem) -> Unit = {},
    onPrev: () -> Unit = {},
    onSkipOrNext: (() -> Unit)? = null,
    onChangeZoom: (Float) -> Unit = {},
    onNext: () -> Unit,
) {
    val zoom = LocalSafarZoom.current
    val effectiveSkipOrNext = onSkipOrNext ?: onNext
    val density = LocalDensity.current
    val view = LocalView.current
    val swipeThresholdPx = remember(density) { with(density) { 64.dp.toPx() } }
    var dragOffsetPx by remember(session.currentIndex) { mutableFloatStateOf(0f) }
    var isFullScreen by remember { mutableStateOf(false) }
    var showAnalysisPopup by remember(session.currentIndex) { mutableStateOf(false) }

    // Real immersive full-screen system bar toggle while active inside Quiz
    DisposableEffect(isFullScreen, view) {
        val window = (view.context as? Activity)?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        if (isFullScreen && controller != null) {
            controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.systemBars())
        }
        onDispose {
            controller?.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    val item = session.items.getOrNull(session.currentIndex) ?: return

    val activePrompt = displayPrompt?.takeIf(String::isNotBlank) ?: item.prompt
    val activeOptions = if (displayOptions != null && displayOptions.size == item.options.size) displayOptions else item.options
    val activeExplanation = displayExplanation?.takeIf(String::isNotBlank) ?: item.explanation

    // Automatically generate Hindi "why" + related facts for stub explanations once answered
    LaunchedEffect(item.id, session.answered) {
        if (session.answered && aiCard == null && !isAiLoading && aiError == null && isStubExplanation(item.explanation)) {
            onAskAi(item, "simple", false)
        }
    }

    val progressFrac = ((session.currentIndex + if (session.answered) 1 else 0).toFloat() / session.items.size.coerceAtLeast(1).toFloat())
        .coerceIn(0f, 1f)

    // Live elapsed timer for Estimated Completion Time (ETA)
    var elapsedSec by remember(session.title, session.items.size) { mutableIntStateOf(0) }
    LaunchedEffect(session.title, session.items.size, session.isFinished) {
        if (session.isFinished) return@LaunchedEffect
        while (true) {
            delay(1000L)
            elapsedSec += 1
        }
    }
    val completedRaw = (session.correctCount + session.wrongCount + session.skippedCount)
    val completedCount = maxOf(completedRaw, session.currentIndex + if (session.answered) 1 else 0)
        .coerceAtMost(session.items.size)
    val remainingQs = (session.items.size - completedCount).coerceAtLeast(0)
    val avgSecPerQ = if (completedCount > 0 && elapsedSec > 0) {
        (elapsedSec.toFloat() / completedCount.toFloat()).coerceIn(5f, 180f)
    } else 30f
    val etaSec = (remainingQs * avgSecPerQ).roundToInt()
    val etaLabel = when {
        remainingQs == 0 -> "Done!"
        etaSec < 60 -> "~${etaSec}s left"
        etaSec < 3600 -> {
            val m = etaSec / 60
            val sec = etaSec % 60
            if (m >= 5 || sec == 0) "~${m}m left" else "~${m}m ${sec}s left"
        }
        else -> "~${etaSec / 3600}h ${(etaSec % 3600) / 60}m left"
    }
    val elapsedLabel = "%d:%02d".format(elapsedSec / 60, elapsedSec % 60)
    val paceLabel = if (completedCount > 0) " · ~${avgSecPerQ.roundToInt()}s/Q" else " · est. 30s/Q"

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SafarColors.Bg)
            .then(if (isFullScreen) Modifier else Modifier.statusBarsPadding().navigationBarsPadding()),
    ) {
        // Minimal focus header: Close | Progress count | Lang | Full-Screen | Save
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = if (isFullScreen) 820.dp else 680.dp)
                .align(Alignment.CenterHorizontally)
                .padding(horizontal = 14.dp, vertical = if (isFullScreen) 6.dp else 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FocusToolButton("✕", "Close quiz", onBackToMap, "safar_quiz_close_btn")
                Column(
                    modifier = Modifier.weight(1f).padding(horizontal = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = "${session.currentIndex + 1} / ${session.items.size}",
                        color = SafarColors.Ink,
                        fontSize = (15f * zoom).sp,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    if (!isFullScreen) {
                        Text(
                            text = session.title,
                            color = SafarColors.Muted,
                            fontSize = 11.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                SafarToolPill(
                    label = when (lang) { "en" -> "EN"; "bi" -> "HI+EN"; else -> "HI" },
                    highlight = lang == "bi",
                    onClick = onToggleLang,
                    tag = "safar_quiz_lang_btn",
                )
                FocusToolButton(
                    text = if (isFullScreen) "⤡" else "⤢",
                    desc = if (isFullScreen) "Exit full screen" else "Full screen",
                    onClick = { isFullScreen = !isFullScreen },
                    tag = "safar_quiz_fullscreen_btn",
                    highlight = isFullScreen,
                )
                FocusToolButton(
                    text = if (isBookmarked) "★" else "☆",
                    desc = "Bookmark question",
                    onClick = { onToggleBookmark(item.id) },
                    tag = "safar_quiz_save_btn",
                    highlight = isBookmarked,
                )
            }

            // Smooth single-accent progress bar + Estimated Completion Timer
            val animatedProgress by animateFloatAsState(
                targetValue = progressFrac,
                animationSpec = tween(durationMillis = 180),
                label = "quiz_progress",
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(SafarColors.SegTrack)
                    .testTag("safar_quiz_progress_bar"),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(animatedProgress)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(999.dp))
                        .background(SafarColors.Accent),
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("safar_quiz_eta_row"),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "⏱ $etaLabel · $elapsedLabel$paceLabel",
                    color = SafarColors.Accent,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "Swipe ← / →",
                    color = SafarColors.Muted,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }

            // Compact font size + theme + live AI bilingual status row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SafarToolPill(
                        label = "A-",
                        onClick = { onChangeZoom((zoom - 0.1f).coerceIn(0.85f, 1.55f)) },
                        tag = "safar_quiz_font_dec",
                    )
                    Text(
                        text = "${(zoom * 100).roundToInt()}%",
                        color = SafarColors.Muted,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    SafarToolPill(
                        label = "A+",
                        onClick = { onChangeZoom((zoom + 0.1f).coerceIn(0.85f, 1.55f)) },
                        tag = "safar_quiz_font_inc",
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    when {
                        lang != "hi" && isTranslating -> {
                            Text(
                                text = "AI bilingual…",
                                color = SafarColors.Accent,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        lang != "hi" && !hasPairedTranslation && translationError != null -> {
                            SafarToolPill(
                                label = "Retry AI",
                                onClick = { onTranslateAi(item.id) },
                                tag = "safar_quiz_ai_retry_btn",
                            )
                        }
                        lang != "hi" && !hasPairedTranslation -> {
                            SafarToolPill(
                                label = "Make Bilingual",
                                highlight = true,
                                onClick = { onTranslateAi(item.id) },
                                tag = "safar_quiz_ai_translate_btn",
                            )
                        }
                    }
                    SafarToolPill(
                        label = if (session.autoAdvance) "Auto ON" else "Auto OFF",
                        highlight = session.autoAdvance,
                        onClick = onToggleAutoAdvance,
                        tag = "safar_quiz_autoadvance_btn",
                    )
                    SafarToolPill(
                        label = themeIcon,
                        onClick = onCycleTheme,
                        tag = "safar_quiz_theme_btn",
                    )
                }
            }
        }

        // Scrollable single-question body
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .widthIn(max = 680.dp)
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
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Question prompt (large bilingual font)
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = activePrompt,
                    color = SafarColors.Ink,
                    fontSize = (22.5f * zoom).sp,
                    lineHeight = (31.5f * zoom).sp,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (!secondaryPrompt.isNullOrBlank()) {
                    Text(
                        text = secondaryPrompt,
                        color = SafarColors.Muted,
                        fontSize = (15.5f * zoom).sp,
                        lineHeight = (22.5f * zoom).sp,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            Spacer(Modifier.height(4.dp))

            // 4 single-column bilingual options
            val order = item.shuffledOrder.ifEmpty { activeOptions.indices.toList() }
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                order.forEachIndexed { pos, origIdx ->
                    val letter = ('A' + pos).toString()
                    val optText = activeOptions.getOrNull(origIdx).orEmpty()
                    val secOpt = secondaryOptions?.getOrNull(origIdx)?.takeIf {
                        lang == "bi" && it.isNotBlank() && !it.equals(optText, ignoreCase = true)
                    }
                    SafarV32OptionRow(
                        letter = letter,
                        text = optText,
                        secondaryText = secOpt,
                        isAnswered = session.answered,
                        isCorrect = origIdx == 0,
                        isSelected = session.selectedOrigIdx == origIdx,
                        tag = "safar_opt_$pos",
                        onClick = { onSelectOption(origIdx) },
                    )
                }
            }

            // Analysis stays hidden by default after answering; opens in a large-font popup on demand
            if (session.answered) {
                val isOk = session.selectedOrigIdx == 0
                val hasPreloadedExp = activeExplanation.isNotBlank() && !isStubExplanation(activeExplanation)
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (isOk) SafarColors.OkDark else SafarColors.BadDark,
                    border = BorderStroke(1.2.dp, if (isOk) SafarColors.OkOutline else SafarColors.BadOutline),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = if (isOk) "✓ Correct!" else "✕ Correct Answer: ${activeOptions.firstOrNull().orEmpty()}",
                        color = if (isOk) SafarColors.OkOutline else SafarColors.BadOutline,
                        fontSize = (15.5f * zoom).sp,
                        fontWeight = FontWeight.Black,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    )
                }

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = SafarColors.Accent.copy(alpha = 0.14f),
                    border = BorderStroke(1.5.dp, SafarColors.Accent),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { showAnalysisPopup = true }
                        .testTag("safar_show_analysis_btn"),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = if (isOk) "👁 Show Analysis" else "👁 Show Analysis (Wrong)",
                            color = SafarColors.Ink,
                            fontSize = (15.5f * zoom).sp,
                            fontWeight = FontWeight.ExtraBold,
                        )
                    }
                }

                SafarWhitePillButton(
                    text = if (session.currentIndex + 1 >= session.items.size) "See Result" else "Next Question →",
                    onClick = {
                        showAnalysisPopup = false
                        onNext()
                    },
                    tag = "safar_quiz_next_btn",
                )

                if (showAnalysisPopup) {
                    Dialog(
                        onDismissRequest = { showAnalysisPopup = false },
                        properties = DialogProperties(usePlatformDefaultWidth = false),
                    ) {
                        Surface(
                            shape = RoundedCornerShape(22.dp),
                            color = SafarColors.Card,
                            border = BorderStroke(1.4.dp, SafarColors.Border),
                            modifier = Modifier
                                .fillMaxWidth(0.94f)
                                .widthIn(max = 640.dp)
                                .heightIn(max = 680.dp)
                                .testTag("safar_analysis_popup"),
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                // Popup header with inline Font Size controls + Close button
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(SafarColors.Bg)
                                        .padding(horizontal = 16.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = "Analysis",
                                        color = SafarColors.Ink,
                                        fontSize = 18.sp,
                                        fontWeight = FontWeight.Black,
                                    )
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        SafarToolPill(
                                            label = "A-",
                                            onClick = { onChangeZoom((zoom - 0.1f).coerceIn(0.85f, 1.55f)) },
                                            tag = "safar_analysis_font_dec",
                                        )
                                        Text(
                                            text = "${(zoom * 100).roundToInt()}%",
                                            color = SafarColors.Accent,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                        )
                                        SafarToolPill(
                                            label = "A+",
                                            onClick = { onChangeZoom((zoom + 0.1f).coerceIn(0.85f, 1.55f)) },
                                            tag = "safar_analysis_font_inc",
                                        )
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .size(36.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(SafarColors.Pill)
                                                .clickable { showAnalysisPopup = false }
                                                .semantics { contentDescription = "Close analysis" }
                                                .testTag("safar_analysis_close_btn"),
                                        ) {
                                            Text(
                                                text = "✕",
                                                color = SafarColors.Ink,
                                                fontSize = 15.sp,
                                                fontWeight = FontWeight.Black,
                                            )
                                        }
                                    }
                                }
                                HorizontalDivider(color = SafarColors.Border)

                                // Spacious large-font scrollable analysis content
                                Column(
                                    modifier = Modifier
                                        .weight(1f, fill = false)
                                        .fillMaxWidth()
                                        .verticalScroll(rememberScrollState())
                                        .padding(horizontal = 20.dp, vertical = 16.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = SafarColors.OkDark,
                                        border = BorderStroke(1.dp, SafarColors.OkOutline.copy(alpha = 0.7f)),
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Text(
                                            text = "✓ Correct Answer: ${activeOptions.firstOrNull().orEmpty()}",
                                            color = SafarColors.OkOutline,
                                            fontSize = (18.5f * zoom).sp,
                                            lineHeight = (26f * zoom).sp,
                                            fontWeight = FontWeight.Black,
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                        )
                                    }
                                    if (hasPreloadedExp) {
                                        Text(
                                            text = activeExplanation,
                                            color = SafarColors.Ink,
                                            fontSize = (19.5f * zoom).sp,
                                            lineHeight = (30f * zoom).sp,
                                            fontWeight = FontWeight.Medium,
                                        )
                                    }
                                    if (!secondaryExplanation.isNullOrBlank() && !isStubExplanation(secondaryExplanation)) {
                                        Text(
                                            text = secondaryExplanation,
                                            color = SafarColors.Muted,
                                            fontSize = (17f * zoom).sp,
                                            lineHeight = (26f * zoom).sp,
                                        )
                                    }
                                    SafarAiExplainCardView(
                                        aiCard = aiCard,
                                        isLoading = isAiLoading,
                                        error = aiError,
                                        onRequestExplain = { onAskAi(item, "simple", true) },
                                        onRequestDeep = { onAskAi(item, "deep", false) },
                                        tagPrefix = "quiz_ai_exp",
                                        hasPreloadedExplanation = hasPreloadedExp,
                                    )
                                }

                                HorizontalDivider(color = SafarColors.Border)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(SafarColors.Bg)
                                        .padding(horizontal = 16.dp, vertical = 12.dp),
                                    horizontalArrangement = Arrangement.End,
                                ) {
                                    SafarWhitePillButton(
                                        text = "Hide & Continue",
                                        onClick = { showAnalysisPopup = false },
                                        tag = "safar_hide_analysis_btn",
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    SafarColorPillButton(
                        text = "‹ Prev",
                        bgColor = SafarColors.Card,
                        enabled = session.currentIndex > 0,
                        heightDp = 48,
                        tag = "safar_quiz_prev_btn",
                        onClick = onPrev,
                        modifier = Modifier.weight(1f),
                    )
                    SafarColorPillButton(
                        text = if (session.currentIndex + 1 >= session.items.size) "Skip & Finish" else "Skip ›",
                        bgColor = SafarColors.Card,
                        enabled = true,
                        heightDp = 48,
                        tag = "safar_quiz_next_arrow_btn",
                        onClick = effectiveSkipOrNext,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            Spacer(Modifier.height(20.dp))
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
        shape = RoundedCornerShape(12.dp),
        color = if (highlight) SafarColors.SelBg else SafarColors.Card,
        border = BorderStroke(1.dp, if (highlight) SafarColors.Accent else SafarColors.Border),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .size(width = 48.dp, height = 48.dp)
            .semantics { contentDescription = desc }
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .testTag(tag),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = text,
                color = if (highlight) SafarColors.Accent else SafarColors.Ink,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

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
        isCorrect -> SafarColors.OkOutline.copy(alpha = 0.22f)
        isSelected -> SafarColors.BadOutline.copy(alpha = 0.22f)
        else -> SafarColors.Pill
    }
    val alpha = if (isAnswered && !isCorrect && !isSelected) 0.5f else 1f

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = bgColor,
        border = BorderStroke(1.2.dp, borderColor),
        modifier = Modifier
            .fillMaxWidth()
            .alpha(alpha)
            .heightIn(min = 64.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(enabled = !isAnswered, onClick = onClick)
            .testTag(tag),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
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
                    fontSize = 14.5.sp,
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
                    fontSize = (16.5f * zoom).sp,
                    lineHeight = (23f * zoom).sp,
                    fontWeight = FontWeight.SemiBold,
                )
                if (!secondaryText.isNullOrBlank()) {
                    Text(
                        text = secondaryText,
                        color = SafarColors.Muted,
                        fontSize = (13.5f * zoom).sp,
                        lineHeight = (19f * zoom).sp,
                    )
                }
            }
        }
    }
}

data class SafarQuizReviewEntry(
    val number: Int,
    val prompt: String,
    val selectedAnswer: String?,
    val correctAnswer: String,
    val explanation: String,
    val isCorrect: Boolean,
    val wasSkipped: Boolean,
)

/**
 * Clean Quiz Result screen:
 *   - Clear Score (correct / total + %)
 *   - Weak chapter breakdown + Read / Practice CTA
 *   - Expandable Question-by-Question Answer Review
 *   - Retry wrong / Play again / Home actions
 */
@Composable
fun SafarLevelEndScreen(
    title: String,
    correct: Int,
    total: Int,
    stars: Int,
    hasNextLevel: Boolean = false,
    isLevelQuiz: Boolean = false,
    wrongCount: Int = 0,
    weakChapters: List<Pair<String, Int>> = emptyList(),
    weakChapterRefs: List<SafarWeakChapterRef> = emptyList(),
    reviewItems: List<SafarQuizReviewEntry> = emptyList(),
    lang: String = "bi",
    quizCount: Int = 25,
    completionPush: SafarTopicCompletionPush? = null,
    onStartRemainingChapter: ((SafarTopicCompletionPush) -> Unit)? = null,
    onStartRemainingGroup: ((SafarTopicCompletionPush) -> Unit)? = null,
    nextSuggestion: SafarNextSuggestion? = null,
    onStartNextSuggestion: ((SafarNextSuggestion) -> Unit)? = null,
    onReadNextSuggestion: ((SafarNextSuggestion) -> Unit)? = null,
    onReadWeakChapter: ((SafarWeakChapterRef) -> Unit)? = null,
    onPracticeWeakChapter: ((SafarWeakChapterRef) -> Unit)? = null,
    onNextLevel: () -> Unit = {},
    onRetryWrong: (() -> Unit)? = null,
    onPlayAgain: () -> Unit,
    onBackToMap: () -> Unit,
) {
    val zoom = LocalSafarZoom.current
    val pct = if (total > 0) ((correct * 100f) / total).roundToInt() else 0
    val isLowScore = pct < 60 && wrongCount > 0 && onRetryWrong != null
    val topWeak = weakChapterRefs.firstOrNull()
    var showReview by remember(title, total, correct, reviewItems.size) { mutableStateOf(false) }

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
                .widthIn(max = 520.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text = title,
                color = SafarColors.Muted,
                fontSize = (14.5f * zoom).sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "$correct / $total Correct",
                color = SafarColors.Ink,
                fontSize = (36f * zoom).sp,
                fontWeight = FontWeight.Black,
                modifier = Modifier.testTag("safar_end_score"),
            )
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = if (isLowScore) SafarColors.BadOutline.copy(alpha = 0.12f) else SafarColors.SelBg,
            ) {
                Text(
                    text = "$pct% Accuracy",
                    color = if (isLowScore) SafarColors.BadOutline else SafarColors.Accent,
                    fontSize = (15f * zoom).sp,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                )
            }

            if (isLowScore) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = SafarColors.BadOutline.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, SafarColors.BadOutline.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = "Review weak spots first, or move ahead to the next chapter when ready.",
                            color = SafarColors.Ink,
                            fontSize = (13.5f * zoom).sp,
                            fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        SafarColorPillButton(
                            text = "Retry Wrong ($wrongCount)",
                            bgColor = SafarColors.Card,
                            onClick = onRetryWrong!!,
                            heightDp = 48,
                            tag = "safar_end_retry_wrong_priority_btn",
                        )
                    }
                }
            }

            if (completionPush != null) {
                val chLeft = completionPush.remainingChapterQuestions.size
                val grpLeft = completionPush.remainingGroupQuestions.size
                val showGroupStrip = completionPush.groupTotalChapters > 1 ||
                    completionPush.groupTotal > completionPush.chapterTotal
                val chNudge = when {
                    chLeft == 0 -> if (lang == "en") {
                        "Chapter 100% done! ${completionPush.groupRemainingChapters} chapter(s) left in ${completionPush.groupTitle}."
                    } else {
                        "यह चैप्टर 100% पूरा हो गया! ${completionPush.groupTitle} में अभी ${completionPush.groupRemainingChapters} चैप्टर बचे हैं।"
                    }
                    lang == "en" -> if (completionPush.chapterPct >= 65) {
                        "Almost done! Only $chLeft Q${if (chLeft == 1) "" else "s"} left in this chapter."
                    } else {
                        "$chLeft Q${if (chLeft == 1) "" else "s"} left — keep going to finish this chapter!"
                    }
                    completionPush.chapterPct >= 65 ->
                        "बस थोड़ा और करो! सिर्फ $chLeft सवाल बाकी — यह चैप्टर खत्म हो जाएगा!"
                    else ->
                        "$chLeft सवाल बचे हैं — थोड़ा और करो, यह चैप्टर खत्म हो जाएगा!"
                }
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = SafarColors.Card,
                    border = BorderStroke(1.5.dp, SafarColors.Accent.copy(alpha = 0.65f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("safar_end_push_card"),
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = if (chLeft > 0) "MOMENTUM · KEEP GOING" else "GROUP MOMENTUM · ALMOST DONE",
                            color = SafarColors.Accent,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 0.6.sp,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = completionPush.chapterTitle,
                                color = SafarColors.Ink,
                                fontSize = (16f * zoom).sp,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f).padding(end = 8.dp),
                            )
                            Text(
                                text = "${completionPush.chapterSolved}/${completionPush.chapterTotal} (${completionPush.chapterPct}%)",
                                color = if (chLeft == 0) SafarColors.OkOutline else SafarColors.Accent,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.ExtraBold,
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(SafarColors.Pill),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .fillMaxWidth((completionPush.chapterPct / 100f).coerceIn(0f, 1f))
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(if (chLeft == 0) SafarColors.OkOutline else SafarColors.Accent),
                            )
                        }
                        Text(
                            text = chNudge,
                            color = SafarColors.Ink,
                            fontSize = (13.5f * zoom).sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        if (chLeft > 0 && onStartRemainingChapter != null) {
                            val chBatch = if (quizCount in 1 until chLeft) quizCount else chLeft
                            val btnText = if (quizCount in 1 until chLeft) {
                                "Start Remaining ($chBatch of $chLeft left) →"
                            } else {
                                "Start Remaining ($chLeft) →"
                            }
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = SafarColors.Accent,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { onStartRemainingChapter(completionPush) }
                                    .testTag("safar_end_push_chapter_btn"),
                            ) {
                                Box(
                                    modifier = Modifier.padding(vertical = 12.dp, horizontal = 14.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = btnText,
                                        color = SafarColors.AccentInk,
                                        fontSize = (14f * zoom).sp,
                                        fontWeight = FontWeight.ExtraBold,
                                    )
                                }
                            }
                        }

                        if (showGroupStrip) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = SafarColors.Bg,
                                border = BorderStroke(1.dp, SafarColors.Border),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = "${completionPush.groupTitle} · ${completionPush.groupRemainingChapters}/${completionPush.groupTotalChapters} ch left",
                                            color = SafarColors.Ink,
                                            fontSize = 12.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f).padding(end = 8.dp),
                                        )
                                        Text(
                                            text = "${completionPush.groupSolved}/${completionPush.groupTotal} · ${completionPush.groupPct}%",
                                            color = SafarColors.Muted,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(5.dp)
                                            .clip(RoundedCornerShape(999.dp))
                                            .background(SafarColors.Pill),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxHeight()
                                                .fillMaxWidth((completionPush.groupPct / 100f).coerceIn(0f, 1f))
                                                .clip(RoundedCornerShape(999.dp))
                                                .background(SafarColors.Accent.copy(alpha = 0.78f)),
                                        )
                                    }
                                    if (grpLeft > 0 && onStartRemainingGroup != null) {
                                        val grpBatch = if (quizCount in 1 until grpLeft) quizCount else grpLeft
                                        val grpBtnText = if (quizCount in 1 until grpLeft) {
                                            "Finish Group ($grpBatch of $grpLeft Q) →"
                                        } else {
                                            "Finish Group ($grpLeft Q) →"
                                        }
                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            color = SafarColors.Pill,
                                            border = BorderStroke(1.dp, SafarColors.Border),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .minimumInteractiveComponentSize()
                                                .clip(RoundedCornerShape(10.dp))
                                                .clickable { onStartRemainingGroup(completionPush) }
                                                .testTag("safar_end_push_group_btn"),
                                        ) {
                                            Box(
                                                modifier = Modifier.padding(vertical = 10.dp, horizontal = 12.dp),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Text(
                                                    text = grpBtnText,
                                                    color = SafarColors.Ink,
                                                    fontSize = 13.sp,
                                                    fontWeight = FontWeight.ExtraBold,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (nextSuggestion != null && onStartNextSuggestion != null) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = SafarColors.Card,
                    border = BorderStroke(1.5.dp, SafarColors.Accent),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("safar_end_next_card"),
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = "UP NEXT · ${nextSuggestion.eyebrow.uppercase()}",
                            color = SafarColors.Accent,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 0.6.sp,
                        )
                        Text(
                            text = nextSuggestion.title,
                            color = SafarColors.Ink,
                            fontSize = (17f * zoom).sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = nextSuggestion.subtitle,
                            color = SafarColors.Muted,
                            fontSize = (13f * zoom).sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            if (onReadNextSuggestion != null) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = SafarColors.Pill,
                                    border = BorderStroke(1.dp, SafarColors.Border),
                                    modifier = Modifier
                                        .weight(1f)
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable { onReadNextSuggestion(nextSuggestion) }
                                        .testTag("safar_end_next_read_btn"),
                                ) {
                                    Box(
                                        modifier = Modifier.padding(vertical = 12.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = "Read",
                                            color = SafarColors.Ink,
                                            fontSize = (14f * zoom).sp,
                                            fontWeight = FontWeight.ExtraBold,
                                        )
                                    }
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = SafarColors.Accent,
                                modifier = Modifier
                                    .weight(if (onReadNextSuggestion != null) 1.5f else 1f)
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { onStartNextSuggestion(nextSuggestion) }
                                    .testTag("safar_end_next_start_btn"),
                            ) {
                                Box(
                                    modifier = Modifier.padding(vertical = 12.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = "Start Next →",
                                        color = SafarColors.AccentInk,
                                        fontSize = (14f * zoom).sp,
                                        fontWeight = FontWeight.ExtraBold,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Weak chapter card + "Read This Chapter" / "Practice Weakest" CTA
            if (topWeak != null || weakChapters.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = SafarColors.Card,
                    border = BorderStroke(1.dp, SafarColors.Border),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = "Weak Chapters",
                            color = SafarColors.Muted,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        if (weakChapterRefs.isNotEmpty()) {
                            weakChapterRefs.take(3).forEach { ref ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                        Text(
                                            text = ref.chapterName,
                                            color = SafarColors.Ink,
                                            fontSize = (15.5f * zoom).sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = ref.subjectName,
                                            color = SafarColors.Muted,
                                            fontSize = 12.5.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    Text(
                                        text = "${ref.wrongCount} wrong",
                                        color = SafarColors.BadOutline,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                    )
                                }
                            }
                            if (topWeak != null && onReadWeakChapter != null) {
                                Spacer(Modifier.height(2.dp))
                                SafarWhitePillButton(
                                    text = "Read This Chapter →",
                                    onClick = { onReadWeakChapter(topWeak) },
                                    tag = "safar_end_read_weak_btn",
                                )
                            }
                            if (topWeak != null && onPracticeWeakChapter != null) {
                                SafarColorPillButton(
                                    text = "Practice Weakest Topic →",
                                    bgColor = SafarColors.Pill,
                                    heightDp = 48,
                                    onClick = { onPracticeWeakChapter(topWeak) },
                                    tag = "safar_end_practice_weak_btn",
                                )
                            }
                        } else {
                            weakChapters.take(3).forEach { (chap, cnt) ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = chap,
                                        color = SafarColors.Ink,
                                        fontSize = (15f * zoom).sp,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.weight(1f).padding(end = 8.dp),
                                    )
                                    Text(
                                        text = "$cnt wrong",
                                        color = SafarColors.BadOutline,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (reviewItems.isNotEmpty()) {
                SafarColorPillButton(
                    text = if (showReview) "Hide Answer Review ▲" else "Review Answers (${reviewItems.size}) ▼",
                    bgColor = SafarColors.Pill,
                    heightDp = 48,
                    onClick = { showReview = !showReview },
                    tag = "safar_end_review_toggle_btn",
                )
                AnimatedVisibility(visible = showReview) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        reviewItems.forEach { entry ->
                            val statusColor = when {
                                entry.isCorrect -> SafarColors.OkOutline
                                entry.wasSkipped -> SafarColors.Muted
                                else -> SafarColors.BadOutline
                            }
                            val statusLabel = when {
                                entry.isCorrect -> "✓ Correct"
                                entry.wasSkipped -> "Skipped"
                                else -> "✕ Wrong"
                            }
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = SafarColors.Card,
                                border = BorderStroke(1.dp, statusColor.copy(alpha = 0.45f)),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = "Q${entry.number}",
                                            color = SafarColors.Muted,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                        )
                                        Text(
                                            text = statusLabel,
                                            color = statusColor,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                        )
                                    }
                                    Text(
                                        text = entry.prompt,
                                        color = SafarColors.Ink,
                                        fontSize = (14.5f * zoom).sp,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    if (!entry.isCorrect && !entry.selectedAnswer.isNullOrBlank()) {
                                        Text(
                                            text = "Your Answer: ${entry.selectedAnswer}",
                                            color = SafarColors.BadOutline,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                    }
                                    Text(
                                        text = "Correct: ${entry.correctAnswer}",
                                        color = SafarColors.OkOutline,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    if (entry.explanation.isNotBlank()) {
                                        Text(
                                            text = entry.explanation,
                                            color = SafarColors.Muted,
                                            fontSize = 12.5.sp,
                                            lineHeight = 18.sp,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (!isLowScore && wrongCount > 0 && onRetryWrong != null) {
                SafarColorPillButton(
                    text = "Retry Wrong ($wrongCount)",
                    bgColor = SafarColors.Card,
                    onClick = onRetryWrong,
                    heightDp = 52,
                    tag = "safar_end_retry_wrong_btn",
                )
            }
            SafarColorPillButton(
                text = "Practice Again",
                bgColor = SafarColors.Card,
                onClick = onPlayAgain,
                heightDp = 52,
                tag = "safar_end_replay_btn",
            )
            SafarColorPillButton(
                text = "Go Home",
                bgColor = SafarColors.Pill,
                onClick = onBackToMap,
                heightDp = 50,
                tag = "safar_end_home_btn",
            )
        }
    }
}
