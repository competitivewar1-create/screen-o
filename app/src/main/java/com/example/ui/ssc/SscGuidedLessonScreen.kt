package com.example.ui.ssc

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.School
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.ssc.SscQuestion
import com.example.data.ssc.SscSmartCoachEngine
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.StudioAmber
import com.example.ui.theme.StudioCoral
import com.example.ui.theme.StudioSage
import com.example.viewmodel.SscTutorUiState
import com.example.viewmodel.SscTutorViewModel

private enum class GuidedPhase {
    TEACH,
    CHECK,
    SUMMARY,
}

/**
 * Flagship Self-Teaching, Self-Checking Lesson Flow:
 * 1. TEACH: Clean concept slide with bulleted book facts, exam note, trick, and TTS.
 * 2. CHECK: Immediately verifies understanding with a real shuffled MCQ.
 * 3. ADAPTIVE RETRY: Missed questions re-enter the lesson queue until mastered; every result syncs to cloud/web.
 */
@Composable
fun GuidedTeachCheckMode(
    items: List<SscQuestion>,
    chapterTitle: String,
    topicTitle: String,
    state: SscTutorUiState,
    viewModel: SscTutorViewModel,
    accent: Color,
    onSpeak: (String) -> Unit,
    onLaunchTimedQuiz: () -> Unit,
    onSwitchToNotes: () -> Unit,
) {
    var batchSeed by remember(chapterTitle, topicTitle) { mutableIntStateOf(0) }
    val lessonBatch = remember(items, batchSeed) {
        // Pick up to 8 high-priority concepts (weak first, then unread, then review)
        val snap = state.progress
        val picked = SscSmartCoachEngine.pickGuidedLessonBatch(items, snap, batchSize = 8)
        picked.ifEmpty { items.take(8) }
    }

    val queue = remember(lessonBatch) {
        mutableStateListOf<Pair<SscQuestion, Boolean>>().apply {
            lessonBatch.forEach { add(it to false) } // Pair(question, isRetry)
        }
    }
    var stepIndex by remember(lessonBatch) { mutableIntStateOf(0) }
    var phase by remember(lessonBatch) { mutableStateOf(GuidedPhase.TEACH) }
    var firstTryCorrect by remember(lessonBatch) { mutableIntStateOf(0) }
    var firstTryTotal by remember(lessonBatch) { mutableIntStateOf(0) }
    var retriesMastered by remember(lessonBatch) { mutableIntStateOf(0) }
    var showAiHelper by remember(stepIndex, lessonBatch) { mutableStateOf(false) }

    val totalPlanned = lessonBatch.size.coerceAtLeast(1)
    val currentEntry = queue.getOrNull(stepIndex)

    if (lessonBatch.isEmpty()) {
        Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            Text("Is topic mein abhi koi concept nahi hai.", style = MaterialTheme.typography.bodyMedium)
        }
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Calm Progress Header
        if (phase != GuidedPhase.SUMMARY && currentEntry != null) {
            val isRetry = currentEntry.second
            val displayNum = (stepIndex + 1).coerceAtMost(queue.size)
            val progressFrac = (stepIndex.toFloat() / queue.size.coerceAtLeast(1).toFloat()).coerceIn(0.04f, 1f)

            Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = when {
                            isRetry -> StudioAmber.copy(alpha = 0.14f)
                            phase == GuidedPhase.CHECK -> accent.copy(alpha = 0.14f)
                            else -> StudioSage.copy(alpha = 0.14f)
                        }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = when {
                                    isRetry -> Icons.Default.Refresh
                                    phase == GuidedPhase.CHECK -> Icons.Default.Quiz
                                    else -> Icons.Default.School
                                },
                                contentDescription = null,
                                tint = when {
                                    isRetry -> StudioAmber
                                    phase == GuidedPhase.CHECK -> accent
                                    else -> StudioSage
                                },
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = when {
                                    isRetry && phase == GuidedPhase.CHECK -> "RETRY CHECK"
                                    isRetry -> "RE-LEARN"
                                    phase == GuidedPhase.CHECK -> "STEP 2 • CHECK"
                                    else -> "STEP 1 • LEARN"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 0.6.sp,
                                color = when {
                                    isRetry -> StudioAmber
                                    phase == GuidedPhase.CHECK -> accent
                                    else -> StudioSage
                                },
                            )
                        }
                    }
                    Text(
                        text = "$displayNum / ${queue.size}",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                LinearProgressIndicator(
                    progress = { progressFrac },
                    modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape),
                    color = if (phase == GuidedPhase.CHECK) accent else StudioSage,
                    trackColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                )
            }
        }

        AnimatedContent(
            targetState = Triple(phase, stepIndex, currentEntry?.first?.id ?: "done"),
            transitionSpec = {
                (fadeIn() + slideInHorizontally { it / 6 }) togetherWith (fadeOut() + slideOutHorizontally { -it / 6 })
            },
            label = "guided_lesson_step",
            modifier = Modifier.weight(1f)
        ) { (curPhase, _, _) ->
            when {
                curPhase == GuidedPhase.SUMMARY || currentEntry == null -> {
                    val accPct = if (firstTryTotal > 0) ((firstTryCorrect * 100f) / firstTryTotal).toInt() else 0
                    GuidedSummaryCard(
                        title = topicTitle.ifBlank { chapterTitle },
                        learnedCount = totalPlanned,
                        accuracyPct = accPct,
                        retriesFixed = retriesMastered,
                        accent = accent,
                        hasMoreInChapter = items.size > lessonBatch.size,
                        onNextLesson = { batchSeed++ },
                        onTimedQuiz = onLaunchTimedQuiz,
                        onViewNotes = onSwitchToNotes,
                    )
                }
                curPhase == GuidedPhase.TEACH -> {
                    val rawQ = currentEntry.first
                    val q = viewModel.getDisplayQuestion(rawQ)
                    val isRetry = currentEntry.second
                    val secPrompt = viewModel.getSecondaryPrompt(rawQ.id, q.prompt)
                    val secAns = viewModel.getSecondaryAnswer(rawQ.id, q.correctAnswer)
                    val secExp = viewModel.getSecondaryExplanation(
                        rawQ.id,
                        listOf(q.explanation, q.detail).filter(String::isNotBlank).joinToString(" • ")
                    )
                    val notes = remember(rawQ.id, q.explanation, q.detail, q.extra, q.correctAnswer, secExp) {
                        SscFactFormatter.format(
                            explanation = q.explanation,
                            detail = q.detail,
                            extra = q.extra,
                            correctAnswer = q.correctAnswer,
                            smartHook = viewModel.smartHookFor(q.prompt, q.level, q.subjectIndex, q.isComp),
                            currentLink = viewModel.currentLinkFor(q.subjectIndex, q.currentLink, q.isComp),
                            secondaryExplanation = secExp,
                        )
                    }
                    val isBm = q.id in state.progress.bookmarks

                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(24.dp),
                            color = MaterialTheme.colorScheme.surface,
                            shadowElevation = 3.dp,
                            border = BorderStroke(
                                1.dp,
                                if (isRetry) StudioAmber.copy(alpha = 0.45f)
                                else MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier.weight(1f).fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .verticalScroll(rememberScrollState())
                                    .padding(20.dp),
                                verticalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (rawQ.topicName.isNotBlank()) {
                                        Text(
                                            text = rawQ.topicName,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = accent,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                    } else {
                                        Spacer(Modifier.weight(1f))
                                    }
                                    Row {
                                        IconButton(onClick = { onSpeak("${q.prompt}. ${q.correctAnswer}. ${notes.keyPoints.take(2).joinToString(". ")}") }) {
                                            Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = "Listen concept", modifier = Modifier.size(19.dp))
                                        }
                                        IconButton(onClick = { viewModel.toggleBookmark(q.id) }) {
                                            Icon(
                                                if (isBm) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                                                contentDescription = "Save concept",
                                                tint = if (isBm) accent else MaterialTheme.colorScheme.outline,
                                                modifier = Modifier.size(19.dp)
                                            )
                                        }
                                    }
                                }

                                // Core Concept Prompt
                                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                    Text(
                                        text = q.prompt,
                                        style = MaterialTheme.typography.titleLarge,
                                        fontSize = 20.sp,
                                        lineHeight = 27.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    if (secPrompt != null) {
                                        Text(
                                            text = secPrompt,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }

                                // Clean Key Takeaway Answer Box
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = StudioSage.copy(alpha = 0.10f),
                                    border = BorderStroke(1.dp, StudioSage.copy(alpha = 0.30f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Text(
                                            text = "YAAD RAKHO • CORE ANSWER",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontSize = 10.sp,
                                            letterSpacing = 0.8.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = StudioSage
                                        )
                                        Text(
                                            text = q.correctAnswer,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = StudioSage
                                        )
                                        if (secAns != null) {
                                            Text(
                                                text = secAns,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = StudioSage.copy(alpha = 0.85f)
                                            )
                                        }
                                    }
                                }

                                // Structured Facts & Exam Points (zero wall of text!)
                                StructuredBookNotesView(
                                    notes = notes,
                                    showDirectSummary = normExpText(notes.directAnswer) != normExpText(q.correctAnswer),
                                    bodyFontSize = 13.5.sp,
                                    accentColor = accent,
                                )

                                // Optional AI Deep Hint
                                OutlinedButton(
                                    onClick = { showAiHelper = !showAiHelper },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(if (showAiHelper) "Hide AI Coach" else "Aur Aasan Bhasha Mein Samjho (AI)")
                                }

                                AnimatedVisibility(visible = showAiHelper) {
                                    val depth = state.aiExplainActiveDepth[q.id] ?: "deep"
                                    val cache = state.progress.aiExplainCache[q.id]
                                    SscAiExplainPanel(
                                        qid = q.id,
                                        activeDepth = depth,
                                        cachedSimple = cache?.get("simple"),
                                        cachedDeep = cache?.get("deep"),
                                        isLoadingSimple = "${q.id}:simple" in state.aiExplainLoadingIds,
                                        isLoadingDeep = "${q.id}:deep" in state.aiExplainLoadingIds,
                                        errorMsg = state.aiExplainErrors[q.id],
                                        onRequestExplain = { d, force -> viewModel.requestAiExplainForBankQuestion(rawQ, d, force) },
                                        preloadedExplanation = q.explanation,
                                        preloadedDetail = q.detail,
                                        preloadedExtra = q.extra,
                                        correctAnswer = q.correctAnswer,
                                        secondaryExplanation = secExp,
                                        topicTag = q.topicTag,
                                        level = q.level,
                                        currentLink = viewModel.currentLinkFor(q.subjectIndex, q.currentLink, q.isComp),
                                        smartHook = viewModel.smartHookFor(q.prompt, q.level, q.subjectIndex, q.isComp),
                                    )
                                }
                            }
                        }

                        // Primary CTA: Teach -> Check
                        Button(
                            onClick = { phase = GuidedPhase.CHECK },
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = accent),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp)
                                .testTag("guided_ready_check_btn")
                        ) {
                            Text(
                                text = "Samajh Aa Gaya — Check Me",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White
                            )
                            Spacer(Modifier.width(8.dp))
                            Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                        }
                    }
                }
                else -> {
                    val rawQ = currentEntry.first
                    val q = viewModel.getDisplayQuestion(rawQ)
                    val isRetry = currentEntry.second
                    val order = remember(rawQ.id, stepIndex) { q.options.indices.shuffled() }
                    var selectedOrig by remember(rawQ.id, stepIndex) { mutableIntStateOf(-1) }
                    val answered = selectedOrig >= 0
                    val isCorrectPicked = selectedOrig == 0

                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(22.dp),
                                color = MaterialTheme.colorScheme.surface,
                                shadowElevation = 2.dp,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(
                                        text = if (isRetry) "Phir se try karo — ab sahi hoga!" else "Ab bina dekhe sahi option chuno",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isRetry) StudioAmber else accent
                                    )
                                    Text(
                                        text = q.prompt,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontSize = 18.sp,
                                        lineHeight = 25.sp,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                }
                            }

                            order.forEachIndexed { pos, origIdx ->
                                val optText = q.options.getOrNull(origIdx).orEmpty()
                                val isRight = origIdx == 0
                                val isSelected = selectedOrig == origIdx
                                val bg = when {
                                    !answered -> MaterialTheme.colorScheme.surface
                                    isRight -> StudioSage.copy(alpha = 0.13f)
                                    isSelected -> StudioCoral.copy(alpha = 0.12f)
                                    else -> MaterialTheme.colorScheme.surface.copy(alpha = 0.65f)
                                }
                                val borderCol = when {
                                    !answered -> MaterialTheme.colorScheme.outlineVariant
                                    isRight -> StudioSage
                                    isSelected -> StudioCoral
                                    else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                                }
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = bg,
                                    border = BorderStroke(if (answered && (isRight || isSelected)) 1.8.dp else 1.dp, borderCol),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(16.dp))
                                        .clickable(enabled = !answered) {
                                            selectedOrig = origIdx
                                            val ok = origIdx == 0
                                            if (!isRetry) {
                                                firstTryTotal++
                                                if (ok) firstTryCorrect++
                                            } else if (ok) {
                                                retriesMastered++
                                            }
                                            // Save & auto-sync attempt + mark read to Firestore & Web!
                                            viewModel.recordInlinePracticeAttempt(rawQ.id, ok)
                                            if (ok) {
                                                viewModel.markRead(rawQ.id, true)
                                            } else {
                                                viewModel.markHard(rawQ.id)
                                                // Queue concept back into this session so user genuinely masters it
                                                if (queue.size < totalPlanned + 5) {
                                                    queue.add(rawQ to true)
                                                }
                                            }
                                        }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(30.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    when {
                                                        answered && isRight -> StudioSage
                                                        answered && isSelected -> StudioCoral
                                                        else -> MaterialTheme.colorScheme.surfaceVariant
                                                    }
                                                ),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = when {
                                                    answered && isRight -> "✓"
                                                    answered && isSelected -> "✗"
                                                    else -> "${'A' + pos}"
                                                },
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = if (answered && (isRight || isSelected)) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Text(
                                            text = optText,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = if (answered && (isRight || isSelected)) FontWeight.Bold else FontWeight.Medium,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }

                            AnimatedVisibility(visible = answered) {
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = if (isCorrectPicked) StudioSage.copy(alpha = 0.11f) else StudioCoral.copy(alpha = 0.09f),
                                    border = BorderStroke(1.dp, (if (isCorrectPicked) StudioSage else StudioCoral).copy(alpha = 0.35f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text(
                                            text = if (isCorrectPicked) "Bilkul sahi! Progress saved & synced." else "Koi baat nahi — isko lesson ke end mein phir check karenge.",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = if (isCorrectPicked) StudioSage else StudioCoral
                                        )
                                        if (q.explanation.isNotBlank()) {
                                            Text(
                                                text = q.explanation,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (answered) {
                            Button(
                                onClick = {
                                    if (stepIndex + 1 < queue.size) {
                                        stepIndex++
                                        phase = GuidedPhase.TEACH
                                    } else {
                                        phase = GuidedPhase.SUMMARY
                                    }
                                },
                                shape = RoundedCornerShape(16.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = if (isCorrectPicked) StudioSage else accent),
                                modifier = Modifier.fillMaxWidth().height(54.dp)
                            ) {
                                Text(
                                    text = if (stepIndex + 1 < queue.size) "Next Concept" else "See My Verdict",
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White
                                )
                                Spacer(Modifier.width(8.dp))
                                Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                            }
                        } else {
                            OutlinedButton(
                                onClick = { phase = GuidedPhase.TEACH },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.AutoMirrored.Filled.MenuBook, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Concept Ek Baar Aur Dekho")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GuidedSummaryCard(
    title: String,
    learnedCount: Int,
    accuracyPct: Int,
    retriesFixed: Int,
    accent: Color,
    hasMoreInChapter: Boolean,
    onNextLesson: () -> Unit,
    onTimedQuiz: () -> Unit,
    onViewNotes: () -> Unit,
) {
    val verdict = when {
        accuracyPct >= 85 -> "Solid grip! Ab timed test se speed lock karo."
        accuracyPct >= 60 -> "Achhi shuruaat — agla lesson continue karo, confidence aur badhega."
        else -> "Weak concepts weak-list mein save ho gaye hain; kal Memory Check mein phir aayenge."
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(26.dp),
            color = Color.Transparent,
            shadowElevation = 4.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Brush.linearGradient(listOf(Color(0xFF161513), Color(0xFF281A13))))
                    .padding(22.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Surface(
                        shape = CircleShape,
                        color = Color.White.copy(alpha = 0.16f),
                        modifier = Modifier.size(52.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Default.EmojiEvents, contentDescription = null, tint = Color.White, modifier = Modifier.size(26.dp))
                        }
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "LESSON COMPLETE",
                            style = MaterialTheme.typography.labelSmall,
                            letterSpacing = 1.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White.copy(alpha = 0.8f)
                        )
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White
                        )
                        Text(
                            text = verdict,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.86f)
                        )
                    }
                    HorizontalDivider(color = Color.White.copy(alpha = 0.18f))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        SummaryStatPill("Learned", "$learnedCount", Modifier.weight(1f))
                        SummaryStatPill("First-Try", "$accuracyPct%", Modifier.weight(1f))
                        SummaryStatPill("Fixed", "$retriesFixed", Modifier.weight(1f))
                    }
                }
            }
        }

        Button(
            onClick = if (hasMoreInChapter) onNextLesson else onTimedQuiz,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth().height(54.dp)
        ) {
            Text(
                text = if (hasMoreInChapter) "Continue Next Micro-Lesson" else "Take Timed Chapter Quiz",
                fontWeight = FontWeight.ExtraBold
            )
            Spacer(Modifier.width(8.dp))
            Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp))
        }

        OutlinedButton(
            onClick = onTimedQuiz,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().height(48.dp)
        ) {
            Icon(Icons.Default.Quiz, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Verify With Timed Quiz", fontWeight = FontWeight.Bold)
        }

        OutlinedButton(
            onClick = onViewNotes,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().height(48.dp)
        ) {
            Icon(Icons.AutoMirrored.Filled.MenuBook, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Browse Full Structured Notes", fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun SummaryStatPill(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color.White.copy(alpha = 0.14f),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 18.sp,
                fontWeight = FontWeight.ExtraBold,
                color = Color.White
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.8f)
            )
        }
    }
}
