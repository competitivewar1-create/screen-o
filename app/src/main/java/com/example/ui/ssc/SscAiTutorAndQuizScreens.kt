package com.example.ui.ssc

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.ssc.SscSubScreen
import com.example.ui.theme.StudioSage
import com.example.ui.theme.TerracottaSecondary
import com.example.viewmodel.SscTutorUiState
import com.example.viewmodel.SscTutorViewModel

@Composable
fun SscQuizScreen(
    state: SscTutorUiState,
    viewModel: SscTutorViewModel,
) {
    val context = LocalContext.current
    val tts = remember(context) { SscTtsHelper(context) }
    DisposableEffect(Unit) { onDispose { tts.shutdown() } }

    val quiz = state.activeQuiz ?: return
    if (quiz.isFinished) {
        val total = quiz.items.size
        val acc = if (total > 0) ((quiz.correctCount * 100f) / total).toInt() else 0
        Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(Icons.Default.CheckCircle, contentDescription = null, tint = StudioSage, modifier = Modifier.size(56.dp))
                    Text("Quiz Complete!", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold)
                    Text("${quiz.correctCount} / $total Correct ($acc%)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("✓ ${quiz.correctCount}", color = StudioSage, fontWeight = FontWeight.Bold)
                        Text("✗ ${quiz.wrongCount}", color = TerracottaSecondary, fontWeight = FontWeight.Bold)
                        if (quiz.skippedCount > 0) Text("⏭ ${quiz.skippedCount}", color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.Bold)
                        if (quiz.bestSessionStreak > 1) Text("🔥 ${quiz.bestSessionStreak}", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                    }
                    if (quiz.newlyMasteredCount > 0) {
                        Text("🎉 ${quiz.newlyMasteredCount} newly mastered (Easy)", color = StudioSage, style = MaterialTheme.typography.bodyMedium)
                    }
                    if (quiz.isFixQuiz) {
                        Text("Sahi answer wale sawaal Fix Report Card me auto-clear ho gaye!", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (quiz.wrongIds.isNotEmpty()) {
                        OutlinedButton(
                            onClick = viewModel::retryWrongFromQuiz,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().testTag("quiz_retry_wrong_btn")
                        ) {
                            Text("Retry Wrong / Skipped (${quiz.wrongIds.size})", fontWeight = FontWeight.Bold)
                        }
                    }
                    Button(
                        onClick = viewModel::exitQuiz,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Done")
                    }
                }
            }
        }
        return
    }

    val item = quiz.items.getOrNull(quiz.currentIndex) ?: return
    LaunchedEffect(quiz.currentIndex, state.lang) {
        viewModel.prefetchTranslationForActiveAndNext(quiz.items, quiz.currentIndex)
    }
    val isBm = item.id in state.progress.bookmarks
    val isKnown = item.id in state.progress.known
    val depth = state.aiExplainActiveDepth[item.id] ?: "simple"
    val cache = state.progress.aiExplainCache[item.id]
    val hasPair = viewModel.hasPairedLanguage(item.id)
    val secOptions = viewModel.getSecondaryOptions(item.id, item.options)
    val secExp = viewModel.getSecondaryExplanation(item.id, listOf(item.explanation, item.detail).filter(String::isNotBlank).joinToString(" • "))

    Column(modifier = Modifier.fillMaxSize()) {
        LinearProgressIndicator(
            progress = { (quiz.currentIndex + 1).toFloat() / quiz.items.size.toFloat() },
            modifier = Modifier.fillMaxWidth().height(5.dp),
            color = MaterialTheme.colorScheme.primary
        )

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Q ${quiz.currentIndex + 1}/${quiz.items.size} • ✓${quiz.correctCount} ✗${quiz.wrongCount}",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                        if (quiz.currentStreak >= 2) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.primaryContainer
                            ) {
                                Text(
                                    text = "🔥 ${quiz.currentStreak}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = viewModel::toggleQuizAutoAdvance) {
                            Icon(
                                Icons.Default.Bolt,
                                contentDescription = "Toggle auto-advance",
                                tint = if (quiz.autoAdvance) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                            )
                        }
                        IconButton(onClick = {
                            val txt = if (quiz.answered) "${item.prompt}. Answer: ${item.options.firstOrNull().orEmpty()}" else item.prompt
                            tts.speak(txt, state.lang)
                        }) {
                            Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = "Listen")
                        }
                        IconButton(onClick = { viewModel.toggleBookmark(item.id) }) {
                            Icon(
                                if (isBm) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                                contentDescription = "Bookmark",
                                tint = if (isBm) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                            )
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (item.isComp) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.secondaryContainer
                    ) {
                        Text(
                            text = (if (item.isComp) "💻 Computer • " else "📚 GK • ") + item.sectionLabel.take(36),
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    SscLevelBadge(level = item.level)
                    if (!hasPair && state.bank?.byId?.containsKey(item.id) == true) {
                        Spacer(Modifier.weight(1f))
                        SscTranslatePill(
                            label = "HI / EN",
                            isTranslating = item.id in state.translatingIds,
                            onClick = { viewModel.translateQuestionById(item.id) }
                        )
                    }
                }
            }

            item {
                val secondaryPrompt = viewModel.getSecondaryPrompt(item.id, item.prompt)
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 2.dp,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.14f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = item.prompt,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            lineHeight = MaterialTheme.typography.titleLarge.lineHeight
                        )
                        if (secondaryPrompt != null) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.14f))
                            Text(
                                text = secondaryPrompt,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            }

            items(item.shuffledOrder.withIndex().toList(), key = { "${quiz.currentIndex}_${it.value}" }) { (pos, origIdx) ->
                val isSelected = quiz.selectedOrigIdx == origIdx
                val isCorrectOpt = origIdx == 0
                val bg = when {
                    !quiz.answered -> MaterialTheme.colorScheme.surface
                    isCorrectOpt -> StudioSage.copy(alpha = 0.14f)
                    isSelected -> TerracottaSecondary.copy(alpha = 0.14f)
                    else -> MaterialTheme.colorScheme.surface
                }
                val borderCol = when {
                    !quiz.answered -> MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)
                    isCorrectOpt -> StudioSage
                    isSelected -> TerracottaSecondary
                    else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.14f)
                }
                val badgeBg = when {
                    !quiz.answered -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                    isCorrectOpt -> StudioSage
                    isSelected -> TerracottaSecondary
                    else -> MaterialTheme.colorScheme.surfaceVariant
                }
                val badgeFg = when {
                    quiz.answered && (isCorrectOpt || isSelected) -> androidx.compose.ui.graphics.Color.White
                    else -> MaterialTheme.colorScheme.primary
                }
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = bg,
                    shadowElevation = if (!quiz.answered) 1.5.dp else 0.dp,
                    border = BorderStroke(if (quiz.answered && (isCorrectOpt || isSelected)) 2.dp else 1.dp, borderCol),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable(enabled = !quiz.answered) { viewModel.answerQuizOption(origIdx) }
                        .testTag("quiz_opt_$pos")
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(badgeBg),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = when {
                                    quiz.answered && isCorrectOpt -> "✓"
                                    quiz.answered && isSelected -> "✗"
                                    else -> ('A' + pos).toString()
                                },
                                fontWeight = FontWeight.ExtraBold,
                                color = badgeFg,
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                        val primaryOpt = item.options.getOrNull(origIdx).orEmpty()
                        val secOpt = secOptions?.getOrNull(origIdx)?.takeIf { it.isNotBlank() && !it.equals(primaryOpt, ignoreCase = true) }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = primaryOpt,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (quiz.answered && (isCorrectOpt || isSelected)) FontWeight.Bold else FontWeight.Medium,
                            )
                            if (secOpt != null) {
                                Text(
                                    text = secOpt,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }

            if (quiz.answered) {
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { viewModel.toggleKnown(item.id) },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(if (isKnown) "Easy ✓" else "Mark Easy")
                        }
                        OutlinedButton(
                            onClick = { viewModel.markHard(item.id) },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Mark Hard", color = TerracottaSecondary)
                        }
                    }
                }
                item {
                    SscAiExplainPanel(
                        qid = item.id,
                        activeDepth = depth,
                        cachedSimple = cache?.get("simple"),
                        cachedDeep = cache?.get("deep"),
                        isLoadingSimple = "${item.id}:simple" in state.aiExplainLoadingIds,
                        isLoadingDeep = "${item.id}:deep" in state.aiExplainLoadingIds,
                        errorMsg = state.aiExplainErrors[item.id],
                        onRequestExplain = { d, f -> viewModel.requestAiExplain(item, d, f) },
                        preloadedExplanation = item.explanation,
                        preloadedDetail = item.detail,
                        preloadedExtra = item.extra,
                        correctAnswer = item.options.firstOrNull().orEmpty(),
                        secondaryExplanation = secExp,
                        level = item.level,
                        currentLink = viewModel.currentLinkFor(item.si, item.currentLink, item.isComp),
                        smartHook = viewModel.smartHookFor(item.prompt, item.level, item.si, item.isComp),
                        relatedFacts = remember(item.id, state.lang) { viewModel.getRelatedFacts(item.si, item.gi, item.id, 2) },
                        onRequestNtpcUpgrade = { viewModel.upgradeQuizItemToNtpc2026(item) },
                        isUpgradingNtpc = item.id in state.ntpcUpgradingIds,
                        ntpcMcq = state.ntpcUpgradedMcqs[item.id],
                        ntpcError = state.ntpcUpgradeErrors[item.id],
                        isSavedInQuiz = viewModel.isAiMcqSavedInQuiz(item.id, state.ntpcUpgradedMcqs[item.id]),
                        onSaveToQuiz = {
                            state.ntpcUpgradedMcqs[item.id]?.let { mcq ->
                                viewModel.saveAiMcqToQuizBank(item.id, item.si, item.gi, item.isComp, mcq)
                            }
                        },
                        onRemoveSavedFromQuiz = {
                            viewModel.removeSavedAiQuestionBySource(item.id, state.ntpcUpgradedMcqs[item.id])
                        },
                    )
                }
            }
        }

        Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 3.dp, modifier = Modifier.fillMaxWidth()) {
            if (!quiz.answered) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        if (quiz.autoAdvance) "⚡ Auto-Next ON" else "Tap an option to answer",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedButton(
                        onClick = viewModel::skipQuizQuestion,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("quiz_skip_btn")
                    ) {
                        Text("Skip")
                        Spacer(Modifier.width(4.dp))
                        Icon(Icons.Default.SkipNext, contentDescription = null, modifier = Modifier.size(16.dp))
                    }
                }
            } else {
                Button(
                    onClick = viewModel::nextQuizQuestion,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp)
                        .testTag("quiz_next_btn")
                ) {
                    Text(
                        if (quiz.currentIndex + 1 >= quiz.items.size) "Finish Quiz" else "Next Question",
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
fun SscAiTutorScreen(
    state: SscTutorUiState,
    viewModel: SscTutorViewModel,
) {
    val tabs = listOf("Diagnosis", "Test Maker", "Ask Tutor", "Chapter Lab")
    Column(modifier = Modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = state.aiTutorTab) {
            tabs.forEachIndexed { idx, label ->
                Tab(
                    selected = state.aiTutorTab == idx,
                    onClick = { viewModel.setAiTutorTab(idx) },
                    text = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelMedium) }
                )
            }
        }
        AnimatedVisibility(visible = !state.aiGlobalError.isNullOrBlank()) {
            Surface(
                color = MaterialTheme.colorScheme.errorContainer,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 6.dp),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(
                    state.aiGlobalError.orEmpty(),
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(10.dp)
                )
            }
        }
        when (state.aiTutorTab) {
            0 -> AiDiagnosisTab(state, viewModel)
            1 -> AiTestMakerTab(state, viewModel)
            2 -> AiChatTab(state, viewModel)
            else -> AiChapterLabTab(state, viewModel)
        }
    }
}

@Composable
private fun AiDiagnosisTab(state: SscTutorUiState, viewModel: SscTutorViewModel) {
    val plan = state.progress.aiPlan
    val ov = state.overallStats
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Aaj Ka Personal AI Study Plan", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        "Readiness ${ov.readiness}% • Accuracy ${ov.accuracy}% • Weak ${ov.weakCount} • Pending Fixes ${state.progress.fixPack?.pendingCount ?: 0}",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Button(
                        onClick = viewModel::generateDailyPlan,
                        enabled = !state.isGeneratingPlan,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.testTag("ai_gen_plan_btn")
                    ) {
                        if (state.isGeneratingPlan) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                            Spacer(Modifier.width(8.dp))
                        } else {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                        }
                        Text(if (plan == null) "Generate Smart Plan" else "Refresh Plan")
                    }
                }
            }
        }
        if (plan != null) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (plan.greeting.isNotBlank()) Text(plan.greeting, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    if (plan.focusReason.isNotBlank()) Text(plan.focusReason, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            items(plan.blocks.withIndex().toList(), key = { "pb_${it.index}" }) { (_, b) ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${b.label} (${b.minutes} min)", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                            if (b.goal.isNotBlank()) Text(b.goal, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        OutlinedButton(onClick = {
                            when (b.mode) {
                                "fixes" -> viewModel.navigateTo(SscSubScreen.FIXES)
                                "diag_100" -> viewModel.navigateTo(SscSubScreen.DIAG_SETUP)
                                "read_facts" -> viewModel.openSubject(b.subjectIndex)
                                "easy_boost" -> viewModel.startSubjectQuiz(b.subjectIndex, 15, "easy_boost")
                                else -> viewModel.startSubjectQuiz(b.subjectIndex, 15, "weak")
                            }
                        }) { Text("Start") }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AiTestMakerTab(state: SscTutorUiState, viewModel: SscTutorViewModel) {
    val bank = state.bank ?: return
    var selectedSi by remember { mutableIntStateOf(-1) }
    var showSubjMenu by remember { mutableStateOf(false) }
    var topic by remember { mutableStateOf("") }
    var difficulty by remember { mutableStateOf("NTPC 2026") }
    var count by remember { mutableIntStateOf(10) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Custom AI Test Maker (HI + EN)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Box {
                        OutlinedButton(onClick = { showSubjMenu = true }, modifier = Modifier.fillMaxWidth()) {
                            Text(if (selectedSi < 0) "All GK + Computer Mix" else bank.subjects.getOrNull(selectedSi)?.name ?: "Subject")
                        }
                        DropdownMenu(expanded = showSubjMenu, onDismissRequest = { showSubjMenu = false }) {
                            DropdownMenuItem(text = { Text("All GK + Computer Mix") }, onClick = { selectedSi = -1; showSubjMenu = false })
                            bank.subjects.forEach { s ->
                                DropdownMenuItem(text = { Text(s.name) }, onClick = { selectedSi = s.index; showSubjMenu = false })
                            }
                        }
                    }
                    OutlinedTextField(
                        value = topic,
                        onValueChange = { topic = it },
                        label = { Text("Specific Topic (optional, e.g. Articles, OSI Layer)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("NTPC 2026", "Hard", "Medium", "Easy", "Mixed").forEach { d ->
                            FilterChip(selected = difficulty == d, onClick = { difficulty = d }, label = { Text(if (d == "NTPC 2026") "🔥 NTPC 2026" else d) })
                        }
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(5, 10, 15, 20).forEach { c ->
                            FilterChip(selected = count == c, onClick = { count = c }, label = { Text("$c Qs") })
                        }
                    }
                    Button(
                        onClick = { viewModel.generateCustomAiTest(selectedSi, topic, difficulty, count) },
                        enabled = !state.isGeneratingTest,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().testTag("ai_create_test_btn")
                    ) {
                        if (state.isGeneratingTest) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                            Spacer(Modifier.width(8.dp))
                        }
                        Text("Generate Test with Gemini")
                    }
                }
            }
        }
        if (state.progress.aiCustomTests.isNotEmpty()) {
            item { Text("Saved AI Tests (${state.progress.aiCustomTests.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold) }
            items(state.progress.aiCustomTests, key = { it.id }) { t ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(t.title, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                            Text("${t.mcqs.size} Qs • ${t.difficulty}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Button(onClick = { viewModel.launchCustomAiTest(t) }) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Play")
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AiChatTab(state: SscTutorUiState, viewModel: SscTutorViewModel) {
    var input by remember { mutableStateOf("") }
    val msgs = state.progress.aiChat
    val quickPrompts = listOf(
        "Mera sabse weak topic kya hai?",
        "OSI 7 layers ka mnemonic do",
        "Polity Articles 12-51 quick revision",
        "Mujhe 3 tough Computer questions pucho"
    )

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Personal SSC + Computer Tutor", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
            if (msgs.isNotEmpty()) {
                IconButton(onClick = viewModel::clearChatHistory) {
                    Icon(Icons.Default.DeleteOutline, contentDescription = "Clear chat", modifier = Modifier.size(18.dp))
                }
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (msgs.isEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Kuch bhi pucho — mnemonics, doubts, quiz, ya study strategy:", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            quickPrompts.forEach { qp ->
                                FilterChip(selected = false, onClick = { viewModel.sendChatMessage(qp) }, label = { Text(qp) })
                            }
                        }
                    }
                }
            }
            items(msgs.withIndex().toList(), key = { "cm_${it.index}_${it.value.ts}" }) { (_, m) ->
                val isUser = m.role == "user"
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = if (isUser) Alignment.End else Alignment.Start,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = if (isUser) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    ) {
                        Text(
                            text = m.text,
                            color = if (isUser) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                    if (!isUser && m.followUps.isNotEmpty()) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            m.followUps.forEach { fu ->
                                FilterChip(selected = false, onClick = { viewModel.sendChatMessage(fu) }, label = { Text(fu) })
                            }
                        }
                    }
                }
            }
            if (state.isChatting) {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        Text("Tutor soch raha hai...", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }

        Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 2.dp, modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.padding(10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    placeholder = { Text("Ask GK or Computer doubt...") },
                    singleLine = true,
                    modifier = Modifier.weight(1f).testTag("ai_chat_input")
                )
                IconButton(
                    onClick = {
                        val txt = input
                        input = ""
                        viewModel.sendChatMessage(txt)
                    },
                    enabled = input.isNotBlank() && !state.isChatting,
                    modifier = Modifier.testTag("ai_chat_send_btn")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send")
                }
            }
        }
    }
}

@Composable
private fun AiChapterLabTab(state: SscTutorUiState, viewModel: SscTutorViewModel) {
    val bank = state.bank ?: return
    val subj = bank.subjects.getOrNull(state.selectedSubjectIndex) ?: bank.subjects.first()
    val chap = subj.chapters.getOrNull(state.selectedChapterIndex) ?: subj.chapters.first()
    val key = "${subj.index}_${chap.index}"
    val pack = state.progress.aiChapterPacks[key]
    val isLoading = state.isGeneratingChapKey == key
    var showSubjMenu by remember { mutableStateOf(false) }
    var showChapMenu by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Chapter Deep Lab (AI Facts + MCQs)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Box {
                        OutlinedButton(onClick = { showSubjMenu = true }, modifier = Modifier.fillMaxWidth()) {
                            Text(subj.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        DropdownMenu(expanded = showSubjMenu, onDismissRequest = { showSubjMenu = false }) {
                            bank.subjects.forEach { s ->
                                DropdownMenuItem(text = { Text(s.name) }, onClick = {
                                    viewModel.selectChapterForLab(s.index, 0)
                                    showSubjMenu = false
                                })
                            }
                        }
                    }
                    Box {
                        OutlinedButton(onClick = { showChapMenu = true }, modifier = Modifier.fillMaxWidth()) {
                            Text(chap.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        DropdownMenu(expanded = showChapMenu, onDismissRequest = { showChapMenu = false }) {
                            subj.chapters.forEach { c ->
                                DropdownMenuItem(text = { Text(c.name) }, onClick = {
                                    viewModel.selectChapterForLab(subj.index, c.index)
                                    showChapMenu = false
                                })
                            }
                        }
                    }
                    Button(
                        onClick = { viewModel.generateChapterLabPack(subj.index, chap.index) },
                        enabled = !isLoading,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (isLoading) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                            Spacer(Modifier.width(8.dp))
                        }
                        Text(if (pack == null) "Generate One-Liners + MCQs" else "Regenerate Chapter Pack")
                    }
                }
            }
        }
        if (pack != null) {
            if (pack.facts.isNotEmpty()) {
                item { Text("High-Yield One-Liners (${pack.facts.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold) }
                items(pack.facts.withIndex().toList(), key = { "lf_${it.index}" }) { (_, f) ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("• $f", style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(12.dp))
                    }
                }
            }
            if (pack.mcqs.isNotEmpty()) {
                item { Text("Fresh AI MCQs (${pack.mcqs.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold) }
                items(pack.mcqs.withIndex().toList(), key = { "lm_${it.index}" }) { (_, m) ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(m.prompt, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                            Text("✓ ${m.options.firstOrNull().orEmpty()}", color = StudioSage, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                            if (m.explanation.isNotBlank()) Text(m.explanation, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}
