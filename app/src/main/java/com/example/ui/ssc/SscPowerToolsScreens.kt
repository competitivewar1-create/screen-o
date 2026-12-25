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
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.ssc.SscSubScreen
import com.example.ui.theme.StudioSage
import com.example.ui.theme.TerracottaSecondary
import com.example.viewmodel.SscTutorUiState
import com.example.viewmodel.SscTutorViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SscSearchScreen(
    state: SscTutorUiState,
    viewModel: SscTutorViewModel,
) {
    val context = LocalContext.current
    val tts = remember(context) { SscTtsHelper(context) }
    DisposableEffect(Unit) { onDispose { tts.shutdown() } }

    LaunchedEffect(Unit) {
        if (state.searchResults.isEmpty() && state.searchQuery.isBlank()) {
            viewModel.setSearchFilter(state.searchFilter)
        }
    }

    val results = state.searchResults
    Column(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = state.searchQuery,
                onValueChange = viewModel::updateSearchQuery,
                placeholder = { Text("Search ${state.bank?.allQuestions?.size ?: 11181} Qs (Hindi / English / Topic)...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                trailingIcon = {
                    if (state.searchQuery.isNotEmpty()) {
                        IconButton(onClick = { viewModel.updateSearchQuery("") }) {
                            Icon(Icons.Default.Close, contentDescription = "Clear search")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("ssc_search_input")
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                listOf(
                    "all" to "All",
                    "gk" to "GK",
                    "comp" to "Computer",
                    "weak" to "Weak",
                    "saved" to "Saved",
                    "unread" to "Unread"
                ).forEach { (key, label) ->
                    FilterChip(
                        selected = state.searchFilter == key,
                        onClick = { viewModel.setSearchFilter(key) },
                        label = { Text(label) },
                        modifier = Modifier.testTag("ssc_search_filter_$key")
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Showing ${results.size}${if (results.size >= 80) "+" else ""} matches",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (results.isNotEmpty()) {
                    TextButton(
                        onClick = viewModel::launchQuizFromSearchResults,
                        modifier = Modifier.testTag("ssc_search_quiz_btn")
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Quiz Results", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (results.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 48.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            "Koi matching question nahi mila. Doosra word try karein.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            items(results, key = { "sr_${it.id}" }) { rawQ ->
                val q = viewModel.getDisplayQuestion(rawQ)
                val isBm = q.id in state.progress.bookmarks
                val isKnown = q.id in state.progress.known
                val depth = state.aiExplainActiveDepth[q.id] ?: "simple"
                val cache = state.progress.aiExplainCache[q.id]

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.22f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = if (q.isComp) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.secondaryContainer
                            ) {
                                Text(
                                    text = (if (q.isComp) "💻 Computer" else "📚 GK") + " • " + q.sectionLabel.take(32),
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            Row {
                                IconButton(onClick = { tts.speak("${q.prompt}. Answer: ${q.correctAnswer}", state.lang) }) {
                                    Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = "Listen", modifier = Modifier.size(18.dp))
                                }
                                IconButton(onClick = { viewModel.toggleBookmark(q.id) }) {
                                    Icon(
                                        if (isBm) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                                        contentDescription = "Bookmark",
                                        tint = if (isBm) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }

                        val secPrompt = viewModel.getSecondaryPrompt(q.id, q.prompt)
                        val secAns = viewModel.getSecondaryAnswer(q.id, q.correctAnswer)
                        val secExp = viewModel.getSecondaryExplanation(q.id, listOf(q.explanation, q.detail).filter(String::isNotBlank).joinToString(" • "))
                        val hasPair = viewModel.hasPairedLanguage(q.id)
                        Text(q.prompt, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        if (secPrompt != null) {
                            Text(secPrompt, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        } else if (!hasPair) {
                            SscTranslatePill(
                                label = "HI / EN",
                                isTranslating = q.id in state.translatingIds,
                                onClick = { viewModel.translateQuestionById(q.id) }
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = StudioSage.copy(alpha = 0.12f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "✓ ${q.correctAnswer}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = StudioSage,
                                    fontWeight = FontWeight.Bold
                                )
                                if (secAns != null) {
                                    Text(secAns, style = MaterialTheme.typography.bodySmall, color = StudioSage.copy(alpha = 0.85f))
                                }
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { viewModel.toggleKnown(q.id) },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(if (isKnown) "Known ✓" else "Easy / Know", maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = { viewModel.markHard(q.id) },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Hard / Weak", color = TerracottaSecondary, maxLines = 1)
                            }
                        }
                        SscAiExplainPanel(
                            qid = q.id,
                            activeDepth = depth,
                            cachedSimple = cache?.get("simple"),
                            cachedDeep = cache?.get("deep"),
                            isLoadingSimple = "${q.id}:simple" in state.aiExplainLoadingIds,
                            isLoadingDeep = "${q.id}:deep" in state.aiExplainLoadingIds,
                            errorMsg = state.aiExplainErrors[q.id],
                            onRequestExplain = { d, f -> viewModel.requestAiExplainForBankQuestion(rawQ, d, f) },
                            preloadedExplanation = q.explanation,
                            preloadedDetail = q.detail,
                            preloadedExtra = q.extra,
                            correctAnswer = q.correctAnswer,
                            secondaryExplanation = secExp,
                            topicTag = q.topicTag,
                            level = q.level,
                            currentLink = viewModel.currentLinkFor(q.subjectIndex, q.currentLink, q.isComp),
                            smartHook = viewModel.smartHookFor(q.prompt, q.level, q.subjectIndex, q.isComp),
                            onRequestNtpcUpgrade = { viewModel.upgradeQuestionToNtpc2026(rawQ) },
                            isUpgradingNtpc = q.id in state.ntpcUpgradingIds,
                            ntpcMcq = state.ntpcUpgradedMcqs[q.id],
                            ntpcError = state.ntpcUpgradeErrors[q.id],
                            isSavedInQuiz = viewModel.isAiMcqSavedInQuiz(q.id, state.ntpcUpgradedMcqs[q.id]),
                            onSaveToQuiz = {
                                state.ntpcUpgradedMcqs[q.id]?.let { mcq ->
                                    viewModel.saveAiMcqToQuizBank(q.id, q.subjectIndex, q.chapterIndex, q.isComp, mcq)
                                }
                            },
                            onRemoveSavedFromQuiz = {
                                viewModel.removeSavedAiQuestionBySource(q.id, state.ntpcUpgradedMcqs[q.id])
                            },
                        )
                    }
                }
            }
            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}

@Composable
fun SscRecallScreen(
    state: SscTutorUiState,
    viewModel: SscTutorViewModel,
) {
    val context = LocalContext.current
    val tts = remember(context) { SscTtsHelper(context) }
    DisposableEffect(Unit) { onDispose { tts.shutdown() } }

    val rec = state.activeRecall
    if (rec == null) {
        // Recall Hub Launcher
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Icon(Icons.Default.Psychology, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(28.dp))
                            Column {
                                Text("Spaced Repetition Recall", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
                                Text("${state.dueRecallCount} cards due for memory review today", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                        Text(
                            "Leitner memory boxes synced with your website: Again (10m) → Hard (1d) → Good (2–21d) → Easy (30d).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                        )
                        Button(
                            onClick = { viewModel.startDueRecall(30) },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().testTag("recall_start_due_btn")
                        ) {
                            Text("Start Due Recall (${state.dueRecallCount.coerceAtLeast(1)})", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = TerracottaSecondary.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, TerracottaSecondary.copy(alpha = 0.4f)),
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { viewModel.startWeakRecall(30) }
                    ) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Weak Cards", fontWeight = FontWeight.Bold)
                            Text("${state.overallStats.weakCount} cards", style = MaterialTheme.typography.bodySmall, color = TerracottaSecondary)
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)),
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { viewModel.startBookmarkedRecall(30) }
                    ) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Saved Cards", fontWeight = FontWeight.Bold)
                            Text("${state.overallStats.bookmarkCount} cards", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
            item {
                OutlinedButton(
                    onClick = { viewModel.navigateTo(SscSubScreen.CUSTOM_QUIZ) },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.Tune, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Open Custom Multi-Subject Quiz Builder")
                }
            }
            item {
                OutlinedButton(
                    onClick = { viewModel.navigateTo(SscSubScreen.WEAK_HUB) },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.Warning, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Open Global Weak Zone & Triage Hub")
                }
            }
        }
        return
    }

    if (rec.isFinished) {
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
                    Text("Recall Session Done!", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold)
                    Text("Graded: ${rec.gradedCount} • Good/Easy: ${rec.easyCount} • Again/Hard: ${rec.hardCount}", textAlign = TextAlign.Center)
                    Button(onClick = viewModel::exitRecall, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                        Text("Back to Hub")
                    }
                }
            }
        }
        return
    }

    val item = rec.items.getOrNull(rec.currentIndex) ?: return
    LaunchedEffect(rec.currentIndex, state.lang) {
        viewModel.prefetchTranslationForActiveAndNext(rec.items, rec.currentIndex)
    }
    val isBm = item.id in state.progress.bookmarks
    val depth = state.aiExplainActiveDepth[item.id] ?: "simple"
    val cache = state.progress.aiExplainCache[item.id]
    val hasPair = viewModel.hasPairedLanguage(item.id)
    val secExp = viewModel.getSecondaryExplanation(item.id, listOf(item.explanation, item.detail).filter(String::isNotBlank).joinToString(" • "))

    Column(modifier = Modifier.fillMaxSize()) {
        LinearProgressIndicator(
            progress = { (rec.currentIndex + 1).toFloat() / rec.items.size.toFloat() },
            modifier = Modifier.fillMaxWidth().height(5.dp)
        )
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("${rec.currentIndex + 1} / ${rec.items.size} • ${rec.title}", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    Row {
                        IconButton(onClick = {
                            val txt = if (rec.showAnswer) "${item.prompt}. Answer: ${item.options.firstOrNull().orEmpty()}" else item.prompt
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
            }
            item {
                val secPrompt = viewModel.getSecondaryPrompt(item.id, item.prompt)
                val secAns = viewModel.getSecondaryAnswer(item.id, item.options.firstOrNull().orEmpty())
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 4.dp,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(enabled = !rec.showAnswer) { viewModel.revealRecallAnswer() }
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(5.dp)
                                .background(
                                    androidx.compose.ui.graphics.Brush.horizontalGradient(
                                        listOf(MaterialTheme.colorScheme.primary, StudioSage)
                                    )
                                )
                        )
                        Column(
                            modifier = Modifier.padding(22.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(item.sectionLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                            Text(item.prompt, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            if (secPrompt != null) {
                                Text(secPrompt, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            } else if (!hasPair) {
                                SscTranslatePill(
                                    label = "HI / EN",
                                    isTranslating = item.id in state.translatingIds,
                                    onClick = { viewModel.translateQuestionById(item.id) }
                                )
                            }
                            AnimatedVisibility(visible = rec.showAnswer) {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = StudioSage.copy(alpha = 0.14f),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Text(
                                                text = "✓ ${item.options.firstOrNull().orEmpty()}",
                                                style = MaterialTheme.typography.titleMedium,
                                                color = StudioSage,
                                                fontWeight = FontWeight.ExtraBold
                                            )
                                            if (secAns != null) {
                                                Text(secAns, style = MaterialTheme.typography.bodySmall, color = StudioSage.copy(alpha = 0.85f))
                                            }
                                        }
                                    }
                                }
                            }
                        if (!rec.showAnswer) {
                            Spacer(Modifier.height(10.dp))
                            Text(
                                "Tap card or button below to reveal answer",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        }
                    }
                }
            }
            if (rec.showAnswer) {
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
            if (!rec.showAnswer) {
                Button(
                    onClick = viewModel::revealRecallAnswer,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().padding(14.dp).testTag("recall_reveal_btn")
                ) {
                    Text("Show Answer", fontWeight = FontWeight.Bold)
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    RecallGradeBtn("Again\n10m", TerracottaSecondary, Modifier.weight(1f)) { viewModel.gradeRecall(0) }
                    RecallGradeBtn("Hard\n1d", MaterialTheme.colorScheme.tertiary, Modifier.weight(1f)) { viewModel.gradeRecall(1) }
                    RecallGradeBtn("Good\n2-21d", MaterialTheme.colorScheme.primary, Modifier.weight(1f)) { viewModel.gradeRecall(2) }
                    RecallGradeBtn("Easy\n30d", StudioSage, Modifier.weight(1f)) { viewModel.gradeRecall(3) }
                }
            }
        }
    }
}

@Composable
private fun RecallGradeBtn(
    label: String,
    color: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Button(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        colors = ButtonDefaults.buttonColors(containerColor = color),
        contentPadding = PaddingValues(vertical = 10.dp, horizontal = 4.dp),
        modifier = modifier
    ) {
        Text(label, textAlign = TextAlign.Center, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun SscWeakHubScreen(
    state: SscTutorUiState,
    viewModel: SscTutorViewModel,
) {
    val bank = state.bank ?: return
    val ov = state.overallStats
    val sortedSubs = bank.subjects.mapNotNull { s ->
        val st = state.subjectStats[s.index] ?: return@mapNotNull null
        s to st
    }.sortedWith(compareByDescending<Pair<com.example.data.ssc.SscSubject, com.example.data.ssc.SubjectProgressStats>> { it.second.weak }.thenBy { it.second.accuracy })

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = TerracottaSecondary.copy(alpha = 0.12f),
                border = BorderStroke(1.dp, TerracottaSecondary.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Weak Zone Command Center", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
                    Text(
                        "Weak: ${ov.weakCount} • Easy/Mastered: ${ov.masteredCount} • Unseen: ${(ov.totalQuestions - ov.attemptedQuestions).coerceAtLeast(0)}",
                        style = MaterialTheme.typography.bodySmall
                    )
                    // Stacked proportion bar
                    val tot = ov.totalQuestions.coerceAtLeast(1).toFloat()
                    Row(
                        modifier = Modifier.fillMaxWidth().height(10.dp).clip(CircleShape).background(MaterialTheme.colorScheme.outline.copy(alpha = 0.18f))
                    ) {
                        val mastW = (ov.masteredCount / tot).coerceAtLeast(0f)
                        val weakW = (ov.weakCount / tot).coerceAtLeast(0f)
                        if (mastW > 0f) Box(Modifier.weight(mastW.coerceAtLeast(0.01f)).height(10.dp).background(StudioSage))
                        if (weakW > 0f) Box(Modifier.weight(weakW.coerceAtLeast(0.01f)).height(10.dp).background(TerracottaSecondary))
                        Box(Modifier.weight((1f - mastW - weakW).coerceAtLeast(0.01f)).height(10.dp))
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { viewModel.startSmartMixedQuiz("weak", 25) },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        ) { Text("Rescue Quiz") }
                        OutlinedButton(
                            onClick = { viewModel.startWeakRecall(25) },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        ) { Text("Weak Recall") }
                    }
                }
            }
        }
        item { Text("Subject Priority Order (Weakest First)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold) }
        items(sortedSubs, key = { "wh_${it.first.index}" }) { (subj, st) ->
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(subj.name, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Weak: ${st.weak} • Easy: ${st.mastered} • Acc: ${st.accuracy}%",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (st.weak > 0) TerracottaSecondary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedButton(onClick = { viewModel.openSubject(subj.index) }) { Text("Read") }
                            Button(onClick = { viewModel.startSubjectQuiz(subj.index, 20, "weak") }) { Text("Fix") }
                        }
                    }
                    LinearProgressIndicator(
                        progress = { (st.accuracy / 100f).coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape),
                        color = if (st.accuracy >= 70) StudioSage else if (st.accuracy >= 45) MaterialTheme.colorScheme.primary else TerracottaSecondary
                    )
                }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SscCustomQuizScreen(
    state: SscTutorUiState,
    viewModel: SscTutorViewModel,
) {
    val bank = state.bank ?: return
    val cfg = state.customQuizCfg
    val matchCountState = produceState(0, cfg, state.progress, bank) {
        value = withContext(Dispatchers.Default) {
            viewModel.getCustomQuizCandidates().size
        }
    }
    val matchCount = matchCountState.value

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Custom Multi-Subject Quiz Builder", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)

                    Text("Scope", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("all" to "GK + Computer", "gk" to "GK Only", "comp" to "Computer Only").forEach { (k, lbl) ->
                            FilterChip(
                                selected = cfg.scope == k,
                                onClick = { viewModel.updateCustomQuizCfg(cfg.copy(scope = k)) },
                                label = { Text(lbl) }
                            )
                        }
                    }

                    Text("Filter Status", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        listOf(
                            "all" to "All",
                            "weak" to "Weak",
                            "unattempted" to "Unattempted",
                            "unread" to "Unread",
                            "bookmarked" to "Saved",
                            "known" to "Known"
                        ).forEach { (k, lbl) ->
                            FilterChip(
                                selected = cfg.statusFilter == k,
                                onClick = { viewModel.updateCustomQuizCfg(cfg.copy(statusFilter = k)) },
                                label = { Text(lbl) }
                            )
                        }
                    }

                    Text("Question Count", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(10, 20, 30, 50, 100).forEach { cnt ->
                            FilterChip(
                                selected = cfg.count == cnt,
                                onClick = { viewModel.updateCustomQuizCfg(cfg.copy(count = cnt)) },
                                label = { Text("$cnt Qs") }
                            )
                        }
                    }

                    Text("Pick Subjects (leave empty = all)", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        bank.subjects.forEach { s ->
                            FilterChip(
                                selected = s.index in cfg.selectedSubjects,
                                onClick = { viewModel.toggleCustomQuizSubject(s.index) },
                                label = { Text(s.name, maxLines = 1) }
                            )
                        }
                    }

                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("NTPC 2026 Level Priority", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                            Text("CA 2026, PYQ & tricky statement Qs first", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(
                            checked = cfg.examStyle == "ntpc_2026",
                            onCheckedChange = {
                                viewModel.updateCustomQuizCfg(cfg.copy(examStyle = if (it) "ntpc_2026" else "standard"))
                            }
                        )
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Shuffle Questions", style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = cfg.shuffle, onCheckedChange = { viewModel.updateCustomQuizCfg(cfg.copy(shuffle = it)) })
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Auto-Next after Correct Answer", style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = cfg.autoAdvance, onCheckedChange = { viewModel.updateCustomQuizCfg(cfg.copy(autoAdvance = it)) })
                    }

                    Button(
                        onClick = viewModel::launchCustomFilteredQuiz,
                        enabled = matchCount > 0 && !state.isPreparingQuiz,
                        shape = RoundedCornerShape(16.dp),
                        contentPadding = PaddingValues(vertical = 14.dp),
                        modifier = Modifier.fillMaxWidth().testTag("custom_quiz_launch_btn")
                    ) {
                        if (state.isPreparingQuiz) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.width(8.dp))
                        }
                        Text(if (state.isPreparingQuiz) "Preparing Quiz..." else "Start Quiz ($matchCount matching)", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
