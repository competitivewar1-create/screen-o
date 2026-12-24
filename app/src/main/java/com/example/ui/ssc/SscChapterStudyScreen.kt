package com.example.ui.ssc

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Style
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.ssc.SscQuestion
import com.example.data.ssc.SscSubScreen
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.StudioSage
import com.example.ui.theme.TerracottaSecondary
import com.example.viewmodel.SscTutorUiState
import com.example.viewmodel.SscTutorViewModel

private data class StudyModeItem(
    val id: String,
    val label: String,
    val icon: ImageVector,
)

private val studyModes = listOf(
    StudyModeItem("guided", "Learn", Icons.Default.School),
    StudyModeItem("notes", "Notes", Icons.AutoMirrored.Filled.MenuBook),
    StudyModeItem("oneliner", "1-Liner", Icons.AutoMirrored.Filled.FormatListBulleted),
    StudyModeItem("practice", "Test", Icons.Default.Quiz),
)

/**
 * Testbook-style 4-mode Chapter Study Studio:
 * - Notes: Topic-grouped, airy Q + crisp Answer + collapsible structured Book Facts & AI drawer
 * - One-Liner: Fast scannable revision list (tap any row to peek its Book Facts)
 * - Cards: Focused single-card flashcard review with Know / Hard grading
 * - Practice: Interactive Testbook MCQ practice inside the chapter or micro-topic
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SscChapterReaderScreen(
    state: SscTutorUiState,
    viewModel: SscTutorViewModel,
) {
    val bank = state.bank ?: return
    val subj = bank.subjects.getOrNull(state.selectedSubjectIndex) ?: return
    val chapter = subj.chapters.getOrNull(state.selectedChapterIndex) ?: return
    val allQs = bank.byChapter.getOrNull(state.selectedSubjectIndex)?.getOrNull(state.selectedChapterIndex).orEmpty()
    val prefs = state.readerPrefs
    val visual = visualForSubject(subj)

    val context = LocalContext.current
    val tts = remember(context) { SscTtsHelper(context) }
    DisposableEffect(Unit) { onDispose { tts.shutdown() } }

    var showFiltersDrawer by remember { mutableStateOf(false) }
    var revealedIds by remember(chapter.index, subj.index) { mutableStateOf<Set<String>>(emptySet()) }
    var expandedFactIds by remember(chapter.index, subj.index) { mutableStateOf<Set<String>>(emptySet()) }
    var openAiIds by remember(chapter.index, subj.index) { mutableStateOf<Set<String>>(emptySet()) }

    val topics = chapter.topics
    // Guard against stale selected topic name when switching chapters
    val activeTopicName = remember(prefs.selectedTopicName, topics) {
        if (prefs.selectedTopicName.isNotBlank() && topics.any { it.name == prefs.selectedTopicName }) {
            prefs.selectedTopicName
        } else {
            ""
        }
    }

    val filteredQs = remember(allQs, activeTopicName, prefs.filter, prefs.levelFilter, state.progress) {
        val snap = state.progress
        allQs.filter { q ->
            val topicOk = activeTopicName.isEmpty() || q.topicName == activeTopicName
            val levelOk = prefs.levelFilter == "all" || q.level == prefs.levelFilter
            val statusOk = when (prefs.filter) {
                "unread" -> q.id !in snap.reads
                "weak" -> {
                    val m = snap.memory[q.id]
                    val a = snap.attempts[q.id]
                    (m != null && (m.box == 0 || m.wrong > 0)) || (a != null && a.wrong > a.correct / 2)
                }
                "saved" -> q.id in snap.bookmarks
                "known" -> q.id in snap.known
                else -> true
            }
            topicOk && levelOk && statusOk
        }
    }

    val activeReadCount = remember(filteredQs, state.progress.reads) {
        filteredQs.count { it.id in state.progress.reads }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Compact sticky Testbook header: Mode switcher + Topic micro-lesson pills
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 1.dp,
            shadowElevation = 2.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Row 1: 4-mode segmented pill bar + Filter/Tools toggle
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                        modifier = Modifier.weight(1f)
                    ) {
                        Row(
                            modifier = Modifier.padding(3.dp),
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            studyModes.forEach { mode ->
                                val selected = prefs.studyMode == mode.id
                                Surface(
                                    shape = RoundedCornerShape(11.dp),
                                    color = if (selected) MaterialTheme.colorScheme.surface else Color.Transparent,
                                    shadowElevation = if (selected) 1.5.dp else 0.dp,
                                    modifier = Modifier
                                        .weight(1f)
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(11.dp))
                                        .clickable { viewModel.setReaderStudyMode(mode.id) }
                                        .testTag("ssc_study_mode_${mode.id}")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(vertical = 8.dp, horizontal = 2.dp),
                                        horizontalArrangement = Arrangement.Center,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = mode.icon,
                                            contentDescription = mode.label,
                                            tint = if (selected) visual.start else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(Modifier.width(3.dp))
                                        Text(
                                            text = mode.label,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontSize = 10.5.sp,
                                            fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
                                            color = if (selected) visual.start else MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }

                    IconButton(
                        onClick = { showFiltersDrawer = !showFiltersDrawer },
                        modifier = Modifier.testTag("ssc_reader_filter_toggle")
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(11.dp))
                                .background(
                                    if (showFiltersDrawer || prefs.filter != "all" || prefs.levelFilter != "all") {
                                        visual.start.copy(alpha = 0.14f)
                                    } else {
                                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
                                    }
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Tune,
                                contentDescription = "Study filters and tools",
                                tint = if (showFiltersDrawer || prefs.filter != "all" || prefs.levelFilter != "all") {
                                    visual.start
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                // Row 2: Micro-Topic Chips (only when chapter has >1 topic!)
                if (topics.size > 1) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TopicChip(
                            label = "All (${allQs.size})",
                            selected = activeTopicName.isEmpty(),
                            accent = visual.start,
                            onClick = { viewModel.setReaderTopic("") }
                        )
                        topics.forEach { t ->
                            TopicChip(
                                label = "${t.name} (${t.questionCount})",
                                selected = activeTopicName == t.name,
                                accent = visual.start,
                                onClick = { viewModel.setReaderTopic(t.name) }
                            )
                        }
                    }
                }

                // Collapsible Tools & Filters Drawer
                AnimatedVisibility(
                    visible = showFiltersDrawer,
                    enter = expandVertically(),
                    exit = shrinkVertically()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.14f))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(onClick = viewModel::toggleHideAnswers) {
                                Icon(
                                    if (prefs.hideAnswers) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = "Hide/Show answers",
                                    tint = if (prefs.hideAnswers) visual.start else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(onClick = viewModel::toggleReaderBilingual) {
                                Icon(
                                    Icons.Default.Translate,
                                    contentDescription = "Bilingual inline toggle",
                                    tint = if (state.lang == "bi" || prefs.showBilingual) visual.start else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(onClick = viewModel::cycleReaderFontScale) {
                                Icon(Icons.Default.TextFields, contentDescription = "Font size")
                            }
                            IconButton(onClick = { viewModel.batchMarkRead(filteredQs.map { it.id }) }) {
                                Icon(Icons.Default.DoneAll, contentDescription = "Mark visible read", tint = StudioSage)
                            }
                            IconButton(onClick = {
                                viewModel.setAiTutorTab(3)
                                viewModel.navigateTo(SscSubScreen.AI_TUTOR)
                            }) {
                                Icon(Icons.Default.AutoAwesome, contentDescription = "Open Chapter Lab", tint = MaterialTheme.colorScheme.primary)
                            }
                        }

                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("all" to "All", "unread" to "Unread", "weak" to "Weak", "saved" to "Saved", "known" to "Known").forEach { (k, lbl) ->
                                FilterChip(
                                    selected = prefs.filter == k,
                                    onClick = { viewModel.setReaderFilter(k) },
                                    label = { Text(lbl) }
                                )
                            }
                        }

                        val eCnt = remember(allQs) { allQs.count { it.level == "easy" } }
                        val mCnt = remember(allQs) { allQs.count { it.level == "mod" } }
                        val hCnt = remember(allQs) { allQs.count { it.level == "hard" } }
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(
                                "all" to "All Levels",
                                "easy" to "Easy ($eCnt)",
                                "mod" to "Mod ($mCnt)",
                                "hard" to "Hard ($hCnt)"
                            ).forEach { (lv, lbl) ->
                                FilterChip(
                                    selected = prefs.levelFilter == lv,
                                    onClick = { viewModel.setReaderLevelFilter(lv) },
                                    label = { Text(lbl) }
                                )
                            }
                        }

                        val missingInView = remember(filteredQs, state.progress.aiTranslations) {
                            filteredQs.count { !viewModel.hasPairedLanguage(it.id) }
                        }
                        if (missingInView > 0) {
                            SscTranslatePill(
                                label = if (state.isBatchTranslating) "Translating..." else "Translate next 5 ($missingInView left)",
                                isTranslating = state.isBatchTranslating,
                                onClick = { viewModel.translateVisibleBatch(filteredQs.map { it.id }, 5) }
                            )
                        }
                    }
                }

                // Slim chapter/topic progress summary row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = buildString {
                            append(activeTopicName.ifBlank { "All topics" })
                            append(" • ${filteredQs.size} items • $activeReadCount read")
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "Font ${((prefs.fontScaleSp) * 100).toInt()}%",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                    )
                }
            }
        }

        // Body content per selected Testbook study mode
        if (filteredQs.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize().padding(28.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("No questions match this filter.", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    OutlinedButton(onClick = {
                        viewModel.setReaderFilter("all")
                        viewModel.setReaderLevelFilter("all")
                        viewModel.setReaderTopic("")
                    }) {
                        Text("Reset Filters")
                    }
                }
            }
        } else {
            when (prefs.studyMode) {
                "guided", "cards" -> GuidedTeachCheckMode(
                    items = filteredQs,
                    chapterTitle = chapter.name,
                    topicTitle = activeTopicName,
                    state = state,
                    viewModel = viewModel,
                    accent = visual.start,
                    onSpeak = { text -> tts.speak(text, state.lang) },
                    onLaunchTimedQuiz = {
                        viewModel.startFilteredQuiz(
                            title = activeTopicName.ifBlank { chapter.name },
                            questions = filteredQs,
                            limit = filteredQs.size.coerceAtMost(20)
                        )
                    },
                    onSwitchToNotes = { viewModel.setReaderStudyMode("notes") },
                )
                "oneliner" -> OneLinerStudyList(
                    items = filteredQs,
                    state = state,
                    viewModel = viewModel,
                    accent = visual.start,
                    expandedFactIds = expandedFactIds,
                    onToggleFact = { qid ->
                        expandedFactIds = if (qid in expandedFactIds) expandedFactIds - qid else expandedFactIds + qid
                    },
                    onSpeak = { text -> tts.speak(text, state.lang) },
                )
                "practice" -> InlinePracticeMcqMode(
                    items = filteredQs,
                    topicTitle = activeTopicName.ifBlank { chapter.name },
                    state = state,
                    viewModel = viewModel,
                    accent = visual.start,
                    onLaunchFullQuiz = {
                        viewModel.startFilteredQuiz(
                            title = activeTopicName.ifBlank { chapter.name },
                            questions = filteredQs,
                            limit = filteredQs.size.coerceAtMost(30)
                        )
                    }
                )
                else -> StructuredNotesList(
                    items = filteredQs,
                    state = state,
                    viewModel = viewModel,
                    accent = visual.start,
                    revealedIds = revealedIds,
                    onReveal = { qid -> revealedIds = revealedIds + qid },
                    expandedFactIds = expandedFactIds,
                    onToggleFact = { qid ->
                        expandedFactIds = if (qid in expandedFactIds) expandedFactIds - qid else expandedFactIds + qid
                    },
                    openAiIds = openAiIds,
                    onToggleAi = { qid ->
                        openAiIds = if (qid in openAiIds) openAiIds - qid else openAiIds + qid
                    },
                    onSpeak = { text -> tts.speak(text, state.lang) },
                )
            }
        }
    }
}

@Composable
private fun TopicChip(
    label: String,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = if (selected) accent else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
        border = BorderStroke(1.dp, if (selected) accent else MaterialTheme.colorScheme.outline.copy(alpha = 0.16f)),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(999.dp))
            .clickable(onClick = onClick)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
            color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
        )
    }
}

@Composable
private fun SectionBannerHeader(
    title: String,
    subtitle: String?,
    accent: Color,
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = accent.copy(alpha = 0.08f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.22f)),
        modifier = Modifier.fillMaxWidth().padding(top = 6.dp)
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.ExtraBold,
                color = accent,
            )
            if (!subtitle.isNullOrBlank() && subtitle != title) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/**
 * Mode 1: Clean Testbook-style Notes Reader.
 * Every card stays calm & compact by default (Q + Crisp Answer).
 * Full bulleted Book Facts & AI Deep Tutor expand smoothly on tap!
 */
@Composable
private fun StructuredNotesList(
    items: List<SscQuestion>,
    state: SscTutorUiState,
    viewModel: SscTutorViewModel,
    accent: Color,
    revealedIds: Set<String>,
    onReveal: (String) -> Unit,
    expandedFactIds: Set<String>,
    onToggleFact: (String) -> Unit,
    openAiIds: Set<String>,
    onToggleAi: (String) -> Unit,
    onSpeak: (String) -> Unit,
) {
    val prefs = state.readerPrefs
    val promptSp = (14.5f * prefs.fontScaleSp).sp
    val bodySp = (13.5f * prefs.fontScaleSp).sp

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        itemsIndexed(items, key = { _, q -> q.id }) { idx, rawQ ->
            val prev = items.getOrNull(idx - 1)
            val showHeader = prev == null || prev.topicName != rawQ.topicName || prev.subTopicName != rawQ.subTopicName

            val q = viewModel.getDisplayQuestion(rawQ)
            val secPrompt = viewModel.getSecondaryPrompt(rawQ.id, q.prompt)
            val secAns = viewModel.getSecondaryAnswer(rawQ.id, q.correctAnswer)
            val secExp = viewModel.getSecondaryExplanation(
                rawQ.id,
                listOf(q.explanation, q.detail).filter(String::isNotBlank).joinToString(" • ")
            )
            val isBm = q.id in state.progress.bookmarks
            val isRead = q.id in state.progress.reads
            val isKnown = q.id in state.progress.known
            val ansHidden = prefs.hideAnswers && q.id !in revealedIds
            val factsExpanded = q.id in expandedFactIds
            val aiExpanded = q.id in openAiIds

            val formattedNotes = remember(rawQ.id, q.explanation, q.detail, q.extra, q.correctAnswer, secExp) {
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

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (showHeader && (rawQ.topicName.isNotBlank() || rawQ.subTopicName.isNotBlank())) {
                    SectionBannerHeader(
                        title = rawQ.topicName.ifBlank { rawQ.subTopicName },
                        subtitle = rawQ.subTopicName.takeIf { it.isNotBlank() && it != rawQ.topicName },
                        accent = accent,
                    )
                }

                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 1.5.dp,
                    border = BorderStroke(
                        1.dp,
                        if (isKnown) StudioSage.copy(alpha = 0.4f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.14f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
                        Box(
                            modifier = Modifier
                                .width(4.dp)
                                .fillMaxHeight()
                                .background(if (isKnown) StudioSage else accent.copy(alpha = 0.65f))
                        )
                        Column(
                            modifier = Modifier.weight(1f).padding(13.dp),
                            verticalArrangement = Arrangement.spacedBy(9.dp)
                        ) {
                            // Top Meta + Compact Actions
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = "#${idx + 1}",
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    SscLevelBadge(level = q.level)
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(onClick = { onSpeak("${q.prompt}. ${if (!ansHidden) q.correctAnswer else ""}") }) {
                                        Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = "Listen", modifier = Modifier.size(18.dp))
                                    }
                                    IconButton(onClick = { viewModel.markRead(q.id, !isRead) }) {
                                        Icon(
                                            Icons.Default.CheckCircle,
                                            contentDescription = if (isRead) "Marked read" else "Mark read",
                                            tint = if (isRead) StudioSage else MaterialTheme.colorScheme.outline,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    IconButton(onClick = { viewModel.toggleBookmark(q.id) }) {
                                        Icon(
                                            if (isBm) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                                            contentDescription = "Bookmark",
                                            tint = if (isBm) accent else MaterialTheme.colorScheme.outline,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }

                            // Question text
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = q.prompt,
                                    fontSize = promptSp,
                                    lineHeight = (promptSp.value + 5.5f).sp,
                                    fontWeight = FontWeight.Bold
                                )
                                if (secPrompt != null) {
                                    Text(
                                        text = secPrompt,
                                        fontSize = (bodySp.value - 0.5f).sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }

                            // Answer strip
                            if (ansHidden) {
                                OutlinedButton(
                                    onClick = { onReveal(q.id) },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(Icons.Default.Visibility, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Tap to Reveal Answer")
                                }
                            } else {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = StudioSage.copy(alpha = 0.11f),
                                    border = BorderStroke(1.dp, StudioSage.copy(alpha = 0.28f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(Modifier.padding(horizontal = 11.dp, vertical = 9.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(
                                            text = "✓ ${q.correctAnswer}",
                                            fontSize = bodySp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = StudioSage
                                        )
                                        if (secAns != null) {
                                            Text(
                                                text = secAns,
                                                fontSize = (bodySp.value - 1f).sp,
                                                color = StudioSage.copy(alpha = 0.85f)
                                            )
                                        }
                                    }
                                }
                            }

                            // Calm action row: Book Facts drawer toggle + AI Deep toggle + Know/Hard
                            if (!ansHidden) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    val extraCnt = formattedNotes.totalExtraCount
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = if (factsExpanded) accent.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                                        border = BorderStroke(1.dp, if (factsExpanded) accent.copy(alpha = 0.35f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.14f)),
                                        modifier = Modifier
                                            .weight(1f)
                                            .minimumInteractiveComponentSize()
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable { onToggleFact(q.id) }
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 8.dp),
                                            horizontalArrangement = Arrangement.Center,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                if (factsExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                                contentDescription = null,
                                                tint = if (factsExpanded) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(Modifier.width(4.dp))
                                            Text(
                                                text = if (extraCnt > 0) "Book Facts ($extraCnt)" else "Notes",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = if (factsExpanded) accent else MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = if (aiExpanded) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                                        border = BorderStroke(1.dp, if (aiExpanded) MaterialTheme.colorScheme.primary.copy(alpha = 0.4f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.14f)),
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable { onToggleAi(q.id) }
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(
                                                Icons.Default.AutoAwesome,
                                                contentDescription = "AI Tutor Explain",
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Text(
                                                text = "AI",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                }

                                // Expanded Structured Book Facts (zero wall of text!)
                                AnimatedVisibility(visible = factsExpanded) {
                                    Column(
                                        modifier = Modifier.padding(top = 4.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.12f))
                                        StructuredBookNotesView(
                                            notes = formattedNotes,
                                            showDirectSummary = normExpText(formattedNotes.directAnswer) != normExpText(q.correctAnswer),
                                            bodyFontSize = (bodySp.value - 0.5f).sp,
                                            accentColor = accent,
                                        )
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            OutlinedButton(
                                                onClick = { viewModel.toggleKnown(q.id) },
                                                shape = RoundedCornerShape(10.dp),
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Text(if (isKnown) "Easy ✓" else "I Know This", maxLines = 1)
                                            }
                                            OutlinedButton(
                                                onClick = { viewModel.markHard(q.id) },
                                                shape = RoundedCornerShape(10.dp),
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Text("Mark Hard", color = TerracottaSecondary, maxLines = 1)
                                            }
                                        }
                                    }
                                }

                                // Collapsible AI Deep Explain + NTPC 2026 Upgrade
                                AnimatedVisibility(visible = aiExpanded) {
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
                                        modifier = Modifier.padding(top = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
}

/**
 * Mode 2: Fast Testbook One-Liner Rapid Revision Sheet.
 * Compact Q -> Answer rows grouped under Topic headings; tap any row to expand structured Book Facts!
 */
@Composable
private fun OneLinerStudyList(
    items: List<SscQuestion>,
    state: SscTutorUiState,
    viewModel: SscTutorViewModel,
    accent: Color,
    expandedFactIds: Set<String>,
    onToggleFact: (String) -> Unit,
    onSpeak: (String) -> Unit,
) {
    val bodySp = (13.5f * state.readerPrefs.fontScaleSp).sp
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        itemsIndexed(items, key = { _, q -> "ol_${q.id}" }) { idx, rawQ ->
            val prev = items.getOrNull(idx - 1)
            val showHeader = prev == null || prev.topicName != rawQ.topicName
            val q = viewModel.getDisplayQuestion(rawQ)
            val expanded = q.id in expandedFactIds
            val notes = remember(rawQ.id, q.explanation, q.detail, q.extra, q.correctAnswer) {
                SscFactFormatter.format(
                    explanation = q.explanation,
                    detail = q.detail,
                    extra = q.extra,
                    correctAnswer = q.correctAnswer,
                    smartHook = viewModel.smartHookFor(q.prompt, q.level, q.subjectIndex, q.isComp),
                    currentLink = viewModel.currentLinkFor(q.subjectIndex, q.currentLink, q.isComp),
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (showHeader && rawQ.topicName.isNotBlank()) {
                    SectionBannerHeader(title = rawQ.topicName, subtitle = null, accent = accent)
                }
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(
                        1.dp,
                        if (expanded) accent.copy(alpha = 0.35f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.12f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onToggleFact(q.id) }
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = accent.copy(alpha = 0.12f),
                            ) {
                                Text(
                                    text = "${idx + 1}",
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = accent,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(
                                    text = q.prompt,
                                    fontSize = bodySp,
                                    lineHeight = (bodySp.value + 4.5f).sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = "→ ${q.correctAnswer}",
                                    fontSize = bodySp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = StudioSage
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                val isRead = q.id in state.progress.reads
                                val isBm = q.id in state.progress.bookmarks
                                IconButton(onClick = { viewModel.markRead(q.id, !isRead) }) {
                                    Icon(
                                        Icons.Default.CheckCircle,
                                        contentDescription = if (isRead) "Marked read" else "Mark read",
                                        tint = if (isRead) StudioSage else MaterialTheme.colorScheme.outline,
                                        modifier = Modifier.size(17.dp)
                                    )
                                }
                                IconButton(onClick = { viewModel.toggleBookmark(q.id) }) {
                                    Icon(
                                        if (isBm) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                                        contentDescription = "Bookmark",
                                        tint = if (isBm) accent else MaterialTheme.colorScheme.outline,
                                        modifier = Modifier.size(17.dp)
                                    )
                                }
                                IconButton(onClick = { onSpeak("${q.prompt}. ${q.correctAnswer}") }) {
                                    Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = "Listen", modifier = Modifier.size(17.dp))
                                }
                            }
                        }

                        AnimatedVisibility(visible = expanded) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.14f))
                                StructuredBookNotesView(
                                    notes = notes,
                                    showDirectSummary = normExpText(notes.directAnswer) != normExpText(q.correctAnswer),
                                    bodyFontSize = (bodySp.value - 0.5f).sp,
                                    accentColor = accent,
                                )
                            }
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
}

/**
 * Mode 3: Focused Single-Card Flashcard Mode.
 * Zero scrolling wall — one concept card at a time with Prev/Next and structured Book Facts.
 */
@Composable
private fun FlashcardStudyMode(
    items: List<SscQuestion>,
    state: SscTutorUiState,
    viewModel: SscTutorViewModel,
    accent: Color,
    onSpeak: (String) -> Unit,
) {
    var index by remember(items.size) { mutableIntStateOf(0) }
    val safeIdx = index.coerceIn(0, (items.size - 1).coerceAtLeast(0))
    val rawQ = items[safeIdx]
    val q = viewModel.getDisplayQuestion(rawQ)
    var showAnswer by remember(rawQ.id) { mutableStateOf(false) }

    val notes = remember(rawQ.id, q.explanation, q.detail, q.extra, q.correctAnswer) {
        SscFactFormatter.format(
            explanation = q.explanation,
            detail = q.detail,
            extra = q.extra,
            correctAnswer = q.correctAnswer,
            smartHook = viewModel.smartHookFor(q.prompt, q.level, q.subjectIndex, q.isComp),
            currentLink = viewModel.currentLinkFor(q.subjectIndex, q.currentLink, q.isComp),
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Progress
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "${safeIdx + 1} / ${items.size}",
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 12.sp,
                fontWeight = FontWeight.ExtraBold,
                color = accent
            )
            LinearProgressIndicator(
                progress = { (safeIdx + 1).toFloat() / items.size.coerceAtLeast(1).toFloat() },
                modifier = Modifier.weight(1f).height(7.dp).clip(CircleShape),
                color = accent,
                trackColor = accent.copy(alpha = 0.14f)
            )
            SscLevelBadge(level = q.level)
        }

        // Scrollable single focus card
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 4.dp,
            border = BorderStroke(1.2.dp, accent.copy(alpha = 0.25f)),
            modifier = Modifier.weight(1f).fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                if (rawQ.topicName.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = accent.copy(alpha = 0.10f)
                    ) {
                        Text(
                            text = rawQ.topicName,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = accent,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                        )
                    }
                }

                Text(
                    text = q.prompt,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    lineHeight = 25.sp
                )

                val secPrompt = viewModel.getSecondaryPrompt(rawQ.id, q.prompt)
                if (secPrompt != null) {
                    Text(
                        text = secPrompt,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    IconButton(onClick = { onSpeak("${q.prompt}. ${if (showAnswer) q.correctAnswer else ""}") }) {
                        Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = "Listen")
                    }
                    val isBm = q.id in state.progress.bookmarks
                    IconButton(onClick = { viewModel.toggleBookmark(q.id) }) {
                        Icon(
                            if (isBm) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                            contentDescription = "Bookmark",
                            tint = if (isBm) accent else MaterialTheme.colorScheme.outline
                        )
                    }
                }

                if (!showAnswer) {
                    Spacer(Modifier.weight(1f))
                    Button(
                        onClick = { showAnswer = true },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().height(50.dp)
                    ) {
                        Icon(Icons.Default.Visibility, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Show Answer & Book Facts", fontWeight = FontWeight.Bold)
                    }
                } else {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = StudioSage.copy(alpha = 0.13f),
                        border = BorderStroke(1.dp, StudioSage.copy(alpha = 0.34f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("ANSWER", style = MaterialTheme.typography.labelSmall, color = StudioSage, fontWeight = FontWeight.ExtraBold)
                            Text(
                                text = q.correctAnswer,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = StudioSage
                            )
                        }
                    }

                    StructuredBookNotesView(
                        notes = notes,
                        showDirectSummary = normExpText(notes.directAnswer) != normExpText(q.correctAnswer),
                        accentColor = accent,
                    )
                }
            }
        }

        // Bottom Controls
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = { if (safeIdx > 0) index = safeIdx - 1 },
                enabled = safeIdx > 0
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Previous card")
            }
            OutlinedButton(
                onClick = {
                    viewModel.markHard(q.id)
                    if (safeIdx + 1 < items.size) index = safeIdx + 1
                },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1f)
            ) {
                Text("Hard", color = TerracottaSecondary, fontWeight = FontWeight.Bold)
            }
            Button(
                onClick = {
                    viewModel.markRead(q.id, true)
                    if (safeIdx + 1 < items.size) index = safeIdx + 1
                },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1f)
            ) {
                Text("Got It", fontWeight = FontWeight.Bold)
            }
            IconButton(
                onClick = { if (safeIdx + 1 < items.size) index = safeIdx + 1 },
                enabled = safeIdx + 1 < items.size
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "Next card")
            }
        }
    }
}

/**
 * Mode 4: Inline Testbook-style Topic MCQ Practice.
 * Gives instant green/red feedback + structured Solution Sheet right inside the chapter.
 */
@Composable
private fun InlinePracticeMcqMode(
    items: List<SscQuestion>,
    topicTitle: String,
    state: SscTutorUiState,
    viewModel: SscTutorViewModel,
    accent: Color,
    onLaunchFullQuiz: () -> Unit,
) {
    var sessionSeed by remember { mutableIntStateOf(0) }
    var currentIdx by remember(items, sessionSeed) { mutableIntStateOf(0) }
    var okCount by remember(items, sessionSeed) { mutableIntStateOf(0) }
    var badCount by remember(items, sessionSeed) { mutableIntStateOf(0) }
    var selectedOrig by remember(currentIdx, items, sessionSeed) { mutableIntStateOf(-1) }

    val safeIdx = currentIdx.coerceIn(0, (items.size - 1).coerceAtLeast(0))
    val rawQ = items[safeIdx]
    val q = viewModel.getDisplayQuestion(rawQ)
    val order = remember(rawQ.id, sessionSeed) { q.options.indices.shuffled() }
    val answered = selectedOrig >= 0

    val notes = remember(rawQ.id, q.explanation, q.detail, q.extra, q.correctAnswer) {
        SscFactFormatter.format(
            explanation = q.explanation,
            detail = q.detail,
            extra = q.extra,
            correctAnswer = q.correctAnswer,
            smartHook = viewModel.smartHookFor(q.prompt, q.level, q.subjectIndex, q.isComp),
            currentLink = viewModel.currentLinkFor(q.subjectIndex, q.currentLink, q.isComp),
        )
    }

    LaunchedEffect(safeIdx) {
        // Keep safe
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Top Score Bar
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.14f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Q ${safeIdx + 1} / ${items.size}",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = accent
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(shape = CircleShape, color = StudioSage.copy(alpha = 0.14f)) {
                        Text(
                            "✓ $okCount",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = StudioSage,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                    Surface(shape = CircleShape, color = TerracottaSecondary.copy(alpha = 0.14f)) {
                        Text(
                            "✗ $badCount",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = TerracottaSecondary,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
                IconButton(onClick = { sessionSeed++ }) {
                    Icon(Icons.Default.Refresh, contentDescription = "Restart practice", modifier = Modifier.size(18.dp))
                }
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Question Card
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 2.dp,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.14f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        SscLevelBadge(level = q.level)
                        if (rawQ.topicName.isNotBlank()) {
                            Text(
                                text = rawQ.topicName,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Text(
                        text = q.prompt,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        lineHeight = 23.sp
                    )
                    val secPrompt = viewModel.getSecondaryPrompt(rawQ.id, q.prompt)
                    if (secPrompt != null) {
                        Text(secPrompt, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            // Options
            order.forEachIndexed { pos, origIdx ->
                val optText = q.options.getOrNull(origIdx).orEmpty()
                val isCorrect = origIdx == 0
                val isSelected = selectedOrig == origIdx
                val bg = when {
                    !answered -> MaterialTheme.colorScheme.surface
                    isCorrect -> StudioSage.copy(alpha = 0.14f)
                    isSelected -> TerracottaSecondary.copy(alpha = 0.14f)
                    else -> MaterialTheme.colorScheme.surface.copy(alpha = 0.7f)
                }
                val border = when {
                    !answered -> MaterialTheme.colorScheme.outline.copy(alpha = 0.18f)
                    isCorrect -> StudioSage
                    isSelected -> TerracottaSecondary
                    else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.10f)
                }
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = bg,
                    border = BorderStroke(if (answered && (isCorrect || isSelected)) 1.6.dp else 1.dp, border),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable(enabled = !answered) {
                            selectedOrig = origIdx
                            val isOk = origIdx == 0
                            if (isOk) okCount++ else badCount++
                            viewModel.recordInlinePracticeAttempt(rawQ.id, isOk)
                        }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 13.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(
                                    when {
                                        answered && isCorrect -> StudioSage
                                        answered && isSelected -> TerracottaSecondary
                                        else -> accent.copy(alpha = 0.10f)
                                    }
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = when {
                                    answered && isCorrect -> "✓"
                                    answered && isSelected -> "✗"
                                    else -> "${'A' + pos}"
                                },
                                fontSize = 12.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (answered && (isCorrect || isSelected)) Color.White else accent
                            )
                        }
                        Text(
                            text = optText,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = if (answered && (isCorrect || isSelected)) FontWeight.Bold else FontWeight.Medium,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Structured Testbook Solution Sheet
            AnimatedVisibility(visible = answered) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, (if (selectedOrig == 0) StudioSage else TerracottaSecondary).copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = if (selectedOrig == 0) "Sahi Jawab! — Detailed Solution" else "Incorrect — Book Solution",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (selectedOrig == 0) StudioSage else TerracottaSecondary
                        )
                        StructuredBookNotesView(
                            notes = notes,
                            showDirectSummary = true,
                            accentColor = accent,
                        )
                    }
                }
            }
        }

        // Bottom Controls
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = onLaunchFullQuiz,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1f)
            ) {
                Text("Timed Quiz", maxLines = 1)
            }
            Button(
                onClick = {
                    if (safeIdx + 1 < items.size) currentIdx = safeIdx + 1
                    else onLaunchFullQuiz()
                },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1.3f)
            ) {
                Text(if (safeIdx + 1 < items.size) "Next Question" else "Finish & Score", fontWeight = FontWeight.Bold)
                Spacer(Modifier.width(4.dp))
                Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(16.dp))
            }
        }
    }
}
