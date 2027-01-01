package com.example.ui.safar

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.ssc.SscChapter
import com.example.data.ssc.SscEnglishEntry
import com.example.data.ssc.SscProgressSnapshot
import com.example.data.ssc.SscQuestion
import com.example.data.ssc.SscQuestionBank
import com.example.data.ssc.SscSubject
import kotlin.math.roundToInt

private enum class PyqExamFilter(val label: String, val tagToken: String?) {
    ALL("All", null),
    NTPC_GL("NTPC CBT-1 GL", "NTPC CBT-1 GL"),
    NTPC_UG("NTPC CBT-1 UG", "NTPC CBT-1 UG"),
    GROUP_D_GK("Group-D GK", "Group-D GK"),
    GROUP_D_SCI("Group-D Science", "Group-D Science"),
}

private data class PyqChapterCardData(
    val chapter: SscChapter,
    val questions: List<SscQuestion>,
    val solvedCount: Int,
)

private data class PyqSubjectCardData(
    val subject: SscSubject,
    val questions: List<SscQuestion>,
    val solvedCount: Int,
    val chapters: List<PyqChapterCardData>,
)

/**
 * PYQ hub flow:
 *   Exam → Year → Subject → Chapter → Read (inline bilingual) / Practice (1-tap quiz)
 * Also preserves direct Read / Practice at Subject level for quick revision.
 */
@Composable
fun SafarPyqHubScreen(
    bank: SscQuestionBank,
    pyqWorlds: List<SafarWorld>,
    progress: SscProgressSnapshot,
    lang: String,
    englishLookup: (String) -> SscEnglishEntry?,
    showBackButton: Boolean = false,
    quizCount: Int = 25,
    onUpdateQuizCount: (Int) -> Unit = {},
    onBack: () -> Unit = {},
    onToggleBookmark: (String) -> Unit,
    onPracticeQuestions: (title: String, questions: List<SscQuestion>) -> Unit,
    onTranslateBatch: (List<String>) -> Unit = {},
    isBatchTranslating: Boolean = false,
    onExplainBatch: (List<String>) -> Unit = {},
    onExplainOne: (SscQuestion) -> Unit = {},
    explainingIds: Set<String> = emptySet(),
    explainErrors: Map<String, String> = emptyMap(),
) {
    val zoom = LocalSafarZoom.current
    var selectedExam by remember { mutableStateOf(PyqExamFilter.ALL) }
    var selectedYear by remember { mutableStateOf("ALL") }
    var statusFilter by remember { mutableStateOf(SafarQuestionStatusFilter.ALL) }
    var selectedSubjectIdx by remember { mutableStateOf<Int?>(null) }
    var pyqExpandedGroups by remember(selectedSubjectIdx) { mutableStateOf<Set<String>?>(null) }
    var readingSubject by remember { mutableStateOf<Pair<String, List<SscQuestion>>?>(null) }
    var visibleReadCount by remember(readingSubject) { mutableIntStateOf(15) }

    BackHandler(enabled = readingSubject != null || selectedSubjectIdx != null || showBackButton) {
        when {
            readingSubject != null -> readingSubject = null
            selectedSubjectIdx != null -> selectedSubjectIdx = null
            else -> onBack()
        }
    }

    val pyqSubjects = remember(pyqWorlds, bank) {
        pyqWorlds.mapNotNull { w -> bank.subjects.getOrNull(w.subjectIndex) }
            .distinctBy { it.index }
    }

    // Collect available years dynamically from current exam pool (e.g. 2026, 2025)
    val availableYears = remember(pyqSubjects, bank, selectedExam) {
        val token = selectedExam.tagToken
        val yearCounts = LinkedHashMap<String, Int>()
        pyqSubjects.forEach { subj ->
            val subjQs = bank.bySubject.getOrNull(subj.index).orEmpty()
            subjQs.forEach { q ->
                if (token != null && !q.topicTag.contains(token, ignoreCase = true)) return@forEach
                val yr = extractQuestionYear(q, subj.name)
                if (yr.isNotBlank()) yearCounts[yr] = (yearCounts[yr] ?: 0) + 1
            }
        }
        yearCounts.entries.sortedByDescending { it.key }.map { it.key }
    }

    val effectiveYear = if (selectedYear != "ALL" && selectedYear !in availableYears) "ALL" else selectedYear

    val subjectCards = remember(
        pyqSubjects, bank, progress.attempts, progress.bookmarks, progress.known,
        selectedExam, effectiveYear, statusFilter,
    ) {
        val token = selectedExam.tagToken
        pyqSubjects.mapNotNull { subj ->
            val subjQs = bank.bySubject.getOrNull(subj.index).orEmpty()
            val filtered = subjQs.filter { q ->
                val examOk = token == null || q.topicTag.contains(token, ignoreCase = true)
                val yearOk = effectiveYear == "ALL" || extractQuestionYear(q, subj.name) == effectiveYear
                examOk && yearOk && matchesStatusFilter(
                    q = q,
                    filter = statusFilter,
                    progress = progress,
                    subjectName = subj.name,
                    isPyqVault = subj.isPyqVault,
                )
            }
            if (filtered.isEmpty()) return@mapNotNull null
            val byChap = filtered.groupBy { it.chapterIndex }
            val chapCards = subj.chapters.mapNotNull { ch ->
                val chQs = byChap[ch.index].orEmpty()
                if (chQs.isEmpty()) return@mapNotNull null
                val solved = chQs.count { it.id in progress.attempts }
                PyqChapterCardData(ch, chQs, solved)
            }
            val knownIdx = subj.chapters.mapTo(HashSet()) { it.index }
            val extraQs = filtered.filter { it.chapterIndex !in knownIdx }
            val allChapCards = if (extraQs.isNotEmpty()) {
                val otherCh = SscChapter(
                    index = -1,
                    subjectIndex = subj.index,
                    name = "अन्य PYQ",
                    nameEn = "Other PYQs",
                    ref = "",
                    tag = "",
                    questionCount = extraQs.size,
                    isComp = subj.isComp,
                )
                chapCards + PyqChapterCardData(otherCh, extraQs, extraQs.count { it.id in progress.attempts })
            } else {
                chapCards
            }
            val solved = filtered.count { it.id in progress.attempts }
            PyqSubjectCardData(subj, filtered, solved, allChapCards)
        }
    }

    val totalFilteredQs = remember(subjectCards) { subjectCards.sumOf { it.questions.size } }
    val totalFilteredSolved = remember(subjectCards) { subjectCards.sumOf { it.solvedCount } }
    val selectedCard = remember(subjectCards, selectedSubjectIdx) {
        selectedSubjectIdx?.let { si -> subjectCards.firstOrNull { it.subject.index == si } }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SafarColors.Bg)
            .then(if (showBackButton) Modifier.statusBarsPadding() else Modifier),
    ) {
        // 1) Reader View (Chapter or Subject PYQs)
        if (readingSubject != null) {
            val (readTitle, readQs) = readingSubject!!
            val slice = readQs.take(visibleReadCount)
            val remaining = (readQs.size - slice.size).coerceAtLeast(0)
            val missingEnglishIds = remember(slice, lang, progress.aiTranslations) {
                if (lang == "hi") emptyList()
                else slice.map { it.id }.filter { id -> englishLookup(id)?.prompt.isNullOrBlank() }
            }

            val missingExplainIds = remember(slice, progress.aiExplainCache) {
                slice.filter { q ->
                    progress.aiExplainCache[q.id]?.get("simple") == null && isStubExplanation(q.explanation)
                }.map { it.id }
            }
            val explainedCount = slice.size - missingExplainIds.size

            // Automatically make visible PYQ questions bilingual with Gemini AI
            LaunchedEffect(readTitle, visibleReadCount, lang) {
                if (lang != "hi" && missingEnglishIds.isNotEmpty() && !isBatchTranslating) {
                    onTranslateBatch(missingEnglishIds.take(5))
                }
            }

            // Automatically generate Hindi "why" + related facts for first visible stub PYQs
            LaunchedEffect(readTitle, visibleReadCount) {
                if (missingExplainIds.isNotEmpty()) {
                    onExplainBatch(missingExplainIds.take(3))
                }
            }

            SafarStickyHeader(
                title = readTitle,
                onBack = { readingSubject = null },
                trailing = {
                    SafarToolPill(
                        label = "Practice",
                        highlight = true,
                        tag = "pyq_read_practice_header",
                        onClick = {
                            onPracticeQuestions(readTitle, readQs)
                        },
                    )
                },
            )

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .widthIn(max = 680.dp)
                    .align(Alignment.CenterHorizontally),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 36.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item(key = "pyq_ai_tools_bar") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "व्याख्या: $explainedCount/${slice.size} ready",
                            color = SafarColors.Muted,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (missingExplainIds.isNotEmpty()) {
                                val anyBusy = explainingIds.any { it.endsWith(":simple") }
                                SafarToolPill(
                                    label = if (anyBusy) "AI व्याख्या…" else "हिंदी व्याख्या (+${missingExplainIds.size.coerceAtMost(5)})",
                                    highlight = true,
                                    tag = "pyq_read_explain_batch_btn",
                                    onClick = {
                                        if (!anyBusy) onExplainBatch(missingExplainIds.take(5))
                                    },
                                )
                            }
                            if (lang != "hi" && missingEnglishIds.isNotEmpty()) {
                                SafarToolPill(
                                    label = if (isBatchTranslating) "AI EN…" else "EN (AI)",
                                    highlight = false,
                                    tag = "pyq_read_translate_btn",
                                    onClick = {
                                        if (!isBatchTranslating) onTranslateBatch(missingEnglishIds.take(5))
                                    },
                                )
                            }
                        }
                    }
                }

                itemsIndexed(slice, key = { _, q -> "pyq_r_${q.id}" }) { idx, q ->
                    val isSaved = q.id in progress.bookmarks
                    val enEntry = englishLookup(q.id)
                    val pText = if (lang == "en" && !enEntry?.prompt.isNullOrBlank()) enEntry!!.prompt else q.prompt
                    val secP = if (lang == "bi" && !enEntry?.prompt.isNullOrBlank() && !enEntry!!.prompt.equals(pText, ignoreCase = true)) enEntry.prompt else null
                    val aText = if (lang == "en" && !enEntry?.answer.isNullOrBlank()) enEntry!!.answer else q.correctAnswer
                    val secA = if (lang == "bi" && !enEntry?.answer.isNullOrBlank() && !enEntry!!.answer.equals(aText, ignoreCase = true)) enEntry.answer else null
                    val expRaw = q.explanation.ifBlank { q.detail }
                    val eText = if (lang == "en" && !enEntry?.explanation.isNullOrBlank()) enEntry!!.explanation else expRaw
                    val secE = if (lang == "bi" && !enEntry?.explanation.isNullOrBlank() && !enEntry!!.explanation.equals(eText, ignoreCase = true)) enEntry.explanation else null
                    val yr = extractQuestionYear(q)

                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = SafarColors.Card,
                        border = BorderStroke(1.dp, SafarColors.Border),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top,
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f).padding(end = 8.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    if (yr.isNotBlank() || q.topicTag.isNotBlank()) {
                                        Text(
                                            text = listOfNotNull(
                                                yr.takeIf(String::isNotBlank),
                                                q.topicTag.takeIf(String::isNotBlank),
                                            ).joinToString(" · "),
                                            color = SafarColors.Accent,
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    Text(
                                        text = "${idx + 1}. $pText",
                                        color = SafarColors.Ink,
                                        fontSize = (17.5f * zoom).sp,
                                        lineHeight = (25f * zoom).sp,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    if (!secP.isNullOrBlank()) {
                                        Text(
                                            text = secP,
                                            color = SafarColors.Muted,
                                            fontSize = (14f * zoom).sp,
                                            lineHeight = (20f * zoom).sp,
                                        )
                                    }
                                }
                                Box(
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { onToggleBookmark(q.id) }
                                        .padding(6.dp)
                                        .testTag("pyq_save_${q.id}"),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = if (isSaved) "★" else "☆",
                                        color = if (isSaved) SafarColors.Accent else SafarColors.Muted,
                                        fontSize = 21.sp,
                                    )
                                }
                            }
                            Text(
                                text = "Answer: $aText" + (if (!secA.isNullOrBlank()) " / $secA" else ""),
                                color = SafarColors.OkOutline,
                                fontSize = (15.5f * zoom).sp,
                                lineHeight = (22f * zoom).sp,
                                fontWeight = FontWeight.ExtraBold,
                            )
                            val hasPreloaded = eText.isNotBlank() && !isStubExplanation(eText)
                            if (hasPreloaded) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = SafarColors.SelBg,
                                    border = BorderStroke(1.dp, SafarColors.Accent.copy(alpha = 0.28f)),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Text(
                                            text = "✓ Preloaded (Offline)",
                                            color = SafarColors.Accent,
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                        )
                                        Text(
                                            text = eText,
                                            color = SafarColors.Ink,
                                            fontSize = (14.5f * zoom).sp,
                                            lineHeight = (21.5f * zoom).sp,
                                        )
                                    }
                                }
                            }
                            if (!secE.isNullOrBlank() && !isStubExplanation(secE)) {
                                Text(
                                    text = secE,
                                    color = SafarColors.Muted,
                                    fontSize = (13.2f * zoom).sp,
                                    lineHeight = (19f * zoom).sp,
                                )
                            }
                            val aiCard = progress.aiExplainCache[q.id]?.get("deep")
                                ?: progress.aiExplainCache[q.id]?.get("simple")
                            val isExpLoading = "${q.id}:simple" in explainingIds || "${q.id}:deep" in explainingIds
                            SafarAiExplainCardView(
                                aiCard = aiCard,
                                isLoading = isExpLoading,
                                error = explainErrors[q.id],
                                onRequestExplain = { onExplainOne(q) },
                                tagPrefix = "pyq_exp_${q.id}",
                                hasPreloadedExplanation = hasPreloaded,
                            )
                            if (q.detail.isNotBlank()) {
                                Text(
                                    text = q.detail,
                                    color = SafarColors.Muted,
                                    fontSize = 11.8.sp,
                                )
                            }
                        }
                    }
                }

                if (remaining > 0) {
                    item(key = "pyq_read_more") {
                        SafarColorPillButton(
                            text = "Load more (+${remaining.coerceAtMost(15)} / $remaining left)",
                            bgColor = SafarColors.Card,
                            tag = "pyq_read_more_btn",
                            onClick = { visibleReadCount += 15 },
                        )
                    }
                }

                item(key = "pyq_read_practice_footer") {
                    val targetCnt = formatQuizCountLabel(readQs.size, quizCount)
                    SafarWhitePillButton(
                        text = "Start Practice ($targetCnt Qs)",
                        tag = "pyq_read_practice_footer",
                        onClick = { onPracticeQuestions(readTitle, readQs) },
                    )
                }
            }
            return@Column
        }

        // 2) Chapter Division View for a Selected PYQ Subject
        if (selectedSubjectIdx != null && selectedCard != null) {
            val subj = selectedCard.subject
            val subjDisplayName = if (lang == "en" && subj.nameEn.isNotBlank()) subj.nameEn else subj.name
            val subjFilterLabel = buildString {
                append(subjDisplayName)
                if (selectedExam != PyqExamFilter.ALL) append(" · ${selectedExam.label}")
                if (effectiveYear != "ALL") append(" · $effectiveYear")
            }
            val subjPct = if (selectedCard.questions.isNotEmpty()) {
                ((selectedCard.solvedCount * 100f) / selectedCard.questions.size).roundToInt()
            } else 0

            SafarStickyHeader(
                title = subjDisplayName,
                onBack = { selectedSubjectIdx = null },
                trailing = {
                    SafarToolPill(
                        label = "Practice All",
                        highlight = true,
                        tag = "pyq_subj_practice_all_header",
                        onClick = {
                            onPracticeQuestions(subjFilterLabel, selectedCard.questions)
                        },
                    )
                },
            )

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .widthIn(max = 720.dp)
                    .align(Alignment.CenterHorizontally),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // Keep Exam & Year filters handy right inside chapter view
                item(key = "pyq_ch_filters") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            PyqExamFilter.entries.forEach { exam ->
                                SafarToolPill(
                                    label = exam.label,
                                    highlight = selectedExam == exam,
                                    tag = "pyq_ch_exam_${exam.name.lowercase()}",
                                    onClick = { selectedExam = exam },
                                )
                            }
                        }
                        if (availableYears.size > 1) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                SafarToolPill(
                                    label = "All Years",
                                    highlight = effectiveYear == "ALL",
                                    tag = "pyq_ch_year_all",
                                    onClick = { selectedYear = "ALL" },
                                )
                                availableYears.forEach { yr ->
                                    SafarToolPill(
                                        label = yr,
                                        highlight = effectiveYear == yr,
                                        tag = "pyq_ch_year_$yr",
                                        onClick = { selectedYear = yr },
                                    )
                                }
                            }
                        }
                        SafarStatusFilterBar(
                            selected = statusFilter,
                            onSelect = { statusFilter = it },
                            label = "Status",
                            tagPrefix = "pyq_ch_status",
                        )
                        SafarQuizCountBar(
                            selectedCount = quizCount,
                            onSelectCount = onUpdateQuizCount,
                            label = "Questions per Practice",
                            tagPrefix = "pyq_ch_qcnt",
                        )
                    }
                }

                // Summary + All Chapters quick bar
                item(key = "pyq_ch_summary") {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = SafarColors.Card,
                        border = BorderStroke(1.dp, SafarColors.Border),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "${selectedCard.chapters.size} chapters · ${selectedCard.questions.size} Q",
                                    color = SafarColors.Ink,
                                    fontSize = (15f * zoom).sp,
                                    fontWeight = FontWeight.ExtraBold,
                                )
                                Text(
                                    text = "${selectedCard.solvedCount} solved ($subjPct%)",
                                    color = SafarColors.Accent,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(5.dp)
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(SafarColors.SegTrack),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth((subjPct / 100f).coerceIn(0f, 1f))
                                        .fillMaxHeight()
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(SafarColors.Accent),
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = SafarColors.Pill,
                                    border = BorderStroke(1.dp, SafarColors.Border),
                                    modifier = Modifier
                                        .weight(1f)
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable {
                                            readingSubject = subjFilterLabel to selectedCard.questions
                                        }
                                        .testTag("pyq_ch_read_all_${subj.index}"),
                                ) {
                                    Box(
                                        modifier = Modifier.padding(vertical = 10.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = "Read All",
                                            color = SafarColors.Ink,
                                            fontSize = (14f * zoom).sp,
                                            fontWeight = FontWeight.ExtraBold,
                                        )
                                    }
                                }
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = SafarColors.Accent,
                                    modifier = Modifier
                                        .weight(1f)
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable {
                                            onPracticeQuestions(
                                                subjFilterLabel,
                                                selectedCard.questions,
                                            )
                                        }
                                        .testTag("pyq_ch_practice_all_${subj.index}"),
                                ) {
                                    Box(
                                        modifier = Modifier.padding(vertical = 10.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = "Practice Mixed",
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

                item(key = "pyq_ch_heading") {
                    Text(
                        text = if (subj.isComp && selectedCard.chapters.size == 1) "Topic Groups" else "Chapters & Groups",
                        color = SafarColors.Ink,
                        fontSize = (14.5f * zoom).sp,
                        fontWeight = FontWeight.ExtraBold,
                    )
                }

                if (subj.isComp && selectedCard.chapters.size == 1) {
                    val compGroups = resolveComputerPyqSectionGroups(
                        questions = selectedCard.questions,
                        isSolved = { it.id in progress.attempts },
                    )
                    val visibleIds = compGroups.mapTo(HashSet()) { it.id }
                    val firstId = compGroups.firstOrNull()?.id
                    val activeExpanded = if (pyqExpandedGroups == null) {
                        setOfNotNull(firstId)
                    } else {
                        pyqExpandedGroups!!.intersect(visibleIds).ifEmpty { setOfNotNull(firstId) }
                    }

                    itemsIndexed(
                        items = compGroups,
                        key = { _, grp -> "pyq_comp_grp_${subj.index}_${grp.id}" },
                    ) { gIdx, grp ->
                        val grpTitle = grp.displayTitle(lang)
                        val grpSub = grp.displaySubtitle(lang)
                        val setLbl = if (grp.items.size == 1) "1 set" else "${grp.items.size} sets"
                        val grpLabel = buildString {
                            append(grpTitle)
                            if (selectedExam != PyqExamFilter.ALL) append(" · ${selectedExam.label}")
                            if (effectiveYear != "ALL") append(" · $effectiveYear")
                        }

                        SafarExpandableGroupCard(
                            groupId = "pyq_${grp.id}",
                            orderNo = gIdx + 1,
                            title = grpTitle,
                            subtitle = grpSub,
                            countLabel = "$setLbl · ${grp.questions.size} Q",
                            solvedCount = grp.solvedCount,
                            totalQuestions = grp.questions.size,
                            progressPct = grp.progressPct,
                            expanded = grp.id in activeExpanded,
                            zoom = zoom,
                            onToggleExpand = {
                                val base = activeExpanded.toMutableSet()
                                if (!base.add(grp.id)) base.remove(grp.id)
                                pyqExpandedGroups = base
                            },
                            onPracticeGroup = {
                                if (grp.questions.isNotEmpty()) {
                                    onPracticeQuestions(grpLabel, grp.questions)
                                }
                            },
                        ) {
                            grp.items.forEachIndexed { sIdx, (setName, setQs) ->
                                val sSolved = setQs.count { it.id in progress.attempts }
                                val sPct = if (setQs.isNotEmpty()) ((sSolved * 100f) / setQs.size).roundToInt() else 0
                                val setLabel = buildString {
                                    append(setName)
                                    if (selectedExam != PyqExamFilter.ALL) append(" · ${selectedExam.label}")
                                    if (effectiveYear != "ALL") append(" · $effectiveYear")
                                }
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = SafarColors.Card,
                                    border = BorderStroke(1.dp, SafarColors.Border),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("pyq_comp_set_${gIdx}_$sIdx"),
                                ) {
                                    Column(
                                        modifier = Modifier.padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.Top,
                                        ) {
                                            Text(
                                                text = setName,
                                                color = SafarColors.Ink,
                                                fontSize = (14.5f * zoom).sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f).padding(end = 8.dp),
                                            )
                                            Text(
                                                text = "${setQs.size} Q",
                                                color = SafarColors.Accent,
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                            )
                                        }
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .height(4.dp)
                                                    .clip(RoundedCornerShape(999.dp))
                                                    .background(SafarColors.SegTrack),
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxWidth((sPct / 100f).coerceIn(0f, 1f))
                                                        .fillMaxHeight()
                                                        .clip(RoundedCornerShape(999.dp))
                                                        .background(SafarColors.Accent),
                                                )
                                            }
                                            Text(
                                                text = "$sSolved solved",
                                                color = SafarColors.Muted,
                                                fontSize = 11.5.sp,
                                                fontWeight = FontWeight.SemiBold,
                                            )
                                        }
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        ) {
                                            Surface(
                                                shape = RoundedCornerShape(10.dp),
                                                color = SafarColors.Pill,
                                                border = BorderStroke(1.dp, SafarColors.Border),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .minimumInteractiveComponentSize()
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .clickable { readingSubject = setLabel to setQs },
                                            ) {
                                                Box(
                                                    modifier = Modifier.padding(vertical = 9.dp),
                                                    contentAlignment = Alignment.Center,
                                                ) {
                                                    Text("Read", color = SafarColors.Ink, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold)
                                                }
                                            }
                                            Surface(
                                                shape = RoundedCornerShape(10.dp),
                                                color = SafarColors.Accent,
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .minimumInteractiveComponentSize()
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .clickable { onPracticeQuestions(setLabel, setQs) },
                                            ) {
                                                Box(
                                                    modifier = Modifier.padding(vertical = 9.dp),
                                                    contentAlignment = Alignment.Center,
                                                ) {
                                                    Text("Practice", color = SafarColors.AccentInk, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    val pyqGroups = resolveSubjectGroups(
                        subj = subj,
                        items = selectedCard.chapters,
                        chapterOf = { it.chapter },
                        questionsOf = { it.questions },
                        isSolved = { it.id in progress.attempts },
                    )
                    val visibleIds = pyqGroups.mapTo(HashSet()) { it.id }
                    val firstId = pyqGroups.firstOrNull()?.id
                    val activeExpanded = if (pyqExpandedGroups == null) {
                        setOfNotNull(firstId)
                    } else {
                        pyqExpandedGroups!!.intersect(visibleIds).ifEmpty { setOfNotNull(firstId) }
                    }
                    val orderMap = HashMap<Int, Int>(selectedCard.chapters.size)
                    var ord = 1
                    pyqGroups.forEach { grp ->
                        grp.items.forEach { chData ->
                            orderMap[chData.chapter.index] = ord++
                        }
                    }

                    itemsIndexed(
                        items = pyqGroups,
                        key = { _, grp -> "pyq_grp_${subj.index}_${grp.id}" },
                    ) { gIdx, grp ->
                        val grpTitle = grp.displayTitle(lang)
                        val grpSub = grp.displaySubtitle(lang)
                        val chLbl = if (grp.items.size == 1) "1 chapter" else "${grp.items.size} chapters"
                        val grpLabel = buildString {
                            append(subjDisplayName)
                            append(" · ")
                            append(grpTitle)
                            if (selectedExam != PyqExamFilter.ALL) append(" · ${selectedExam.label}")
                            if (effectiveYear != "ALL") append(" · $effectiveYear")
                        }

                        SafarExpandableGroupCard(
                            groupId = "pyq_${grp.id}",
                            orderNo = gIdx + 1,
                            title = grpTitle,
                            subtitle = grpSub,
                            countLabel = "$chLbl · ${grp.questions.size} Q",
                            solvedCount = grp.solvedCount,
                            totalQuestions = grp.questions.size,
                            progressPct = grp.progressPct,
                            expanded = grp.id in activeExpanded,
                            zoom = zoom,
                            onToggleExpand = {
                                val base = activeExpanded.toMutableSet()
                                if (!base.add(grp.id)) base.remove(grp.id)
                                pyqExpandedGroups = base
                            },
                            onPracticeGroup = {
                                if (grp.questions.isNotEmpty()) {
                                    onPracticeQuestions(grpLabel, grp.questions)
                                }
                            },
                        ) {
                            grp.items.forEach { chData ->
                                val ch = chData.chapter
                                val chName = if (lang == "en" && ch.nameEn.isNotBlank()) ch.nameEn else ch.name
                                val chSub = if (lang == "bi" && ch.nameEn.isNotBlank() && !ch.nameEn.equals(ch.name, ignoreCase = true)) {
                                    ch.nameEn
                                } else null
                                val chPct = if (chData.questions.isNotEmpty()) {
                                    ((chData.solvedCount * 100f) / chData.questions.size).roundToInt()
                                } else 0
                                val chLabel = buildString {
                                    append(chName)
                                    if (selectedExam != PyqExamFilter.ALL) append(" · ${selectedExam.label}")
                                    if (effectiveYear != "ALL") append(" · $effectiveYear")
                                }

                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = SafarColors.Card,
                                    border = BorderStroke(1.dp, SafarColors.Border),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("pyq_chapter_card_${subj.index}_${ch.index}"),
                                ) {
                                    Column(
                                        modifier = Modifier.padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.Top,
                                        ) {
                                            Column(
                                                modifier = Modifier.weight(1f).padding(end = 8.dp),
                                                verticalArrangement = Arrangement.spacedBy(2.dp),
                                            ) {
                                                Text(
                                                    text = "${orderMap[ch.index] ?: 1}. $chName",
                                                    color = SafarColors.Ink,
                                                    fontSize = (15.5f * zoom).sp,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                                if (!chSub.isNullOrBlank()) {
                                                    Text(
                                                        text = chSub,
                                                        color = SafarColors.Muted,
                                                        fontSize = (12.5f * zoom).sp,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                    )
                                                }
                                            }
                                            Text(
                                                text = "${chData.questions.size} Q",
                                                color = SafarColors.Accent,
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                            )
                                        }

                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .height(5.dp)
                                                    .clip(RoundedCornerShape(999.dp))
                                                    .background(SafarColors.SegTrack),
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxWidth((chPct / 100f).coerceIn(0f, 1f))
                                                        .fillMaxHeight()
                                                        .clip(RoundedCornerShape(999.dp))
                                                        .background(SafarColors.Accent),
                                                )
                                            }
                                            Text(
                                                text = "${chData.solvedCount} solved",
                                                color = SafarColors.Muted,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.SemiBold,
                                            )
                                        }

                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        ) {
                                            Surface(
                                                shape = RoundedCornerShape(12.dp),
                                                color = SafarColors.Pill,
                                                border = BorderStroke(1.dp, SafarColors.Border),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .minimumInteractiveComponentSize()
                                                    .clip(RoundedCornerShape(12.dp))
                                                    .clickable {
                                                        readingSubject = chLabel to chData.questions
                                                    }
                                                    .testTag("pyq_ch_read_${subj.index}_${ch.index}"),
                                            ) {
                                                Box(
                                                    modifier = Modifier.padding(vertical = 10.dp),
                                                    contentAlignment = Alignment.Center,
                                                ) {
                                                    Text(
                                                        text = "Read",
                                                        color = SafarColors.Ink,
                                                        fontSize = (13.5f * zoom).sp,
                                                        fontWeight = FontWeight.ExtraBold,
                                                    )
                                                }
                                            }
                                            Surface(
                                                shape = RoundedCornerShape(12.dp),
                                                color = SafarColors.Accent,
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .minimumInteractiveComponentSize()
                                                    .clip(RoundedCornerShape(12.dp))
                                                    .clickable {
                                                        onPracticeQuestions(chLabel, chData.questions)
                                                    }
                                                    .testTag("pyq_ch_practice_${subj.index}_${ch.index}"),
                                            ) {
                                                Box(
                                                    modifier = Modifier.padding(vertical = 10.dp),
                                                    contentAlignment = Alignment.Center,
                                                ) {
                                                    Text(
                                                        text = "Practice",
                                                        color = SafarColors.AccentInk,
                                                        fontSize = (13.5f * zoom).sp,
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
            }
            return@Column
        }

        // 3) Subject List View (Exam → Year → Subject → Chapters)
        if (showBackButton) {
            SafarStickyHeader(
                title = "PYQ Bank",
                onBack = onBack,
            )
        }

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .widthIn(max = 720.dp)
                .align(Alignment.CenterHorizontally),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item(key = "pyq_header") {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Previous Year Questions (PYQ)",
                        color = SafarColors.Ink,
                        fontSize = (22f * zoom).sp,
                        fontWeight = FontWeight.Black,
                    )
                    Text(
                        text = "Exam → Year → Subject → Chapter. Read bilingual explanations or practice.",
                        color = SafarColors.Muted,
                        fontSize = (14f * zoom).sp,
                    )
                }
            }

            item(key = "pyq_step_exam") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "1. Choose Exam",
                        color = SafarColors.Ink,
                        fontSize = (14.5f * zoom).sp,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        PyqExamFilter.entries.forEach { exam ->
                            SafarToolPill(
                                label = exam.label,
                                highlight = selectedExam == exam,
                                tag = "pyq_exam_${exam.name.lowercase()}",
                                onClick = { selectedExam = exam },
                            )
                        }
                    }
                }
            }

            item(key = "pyq_step_year") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "2. Choose Year",
                        color = SafarColors.Ink,
                        fontSize = (14.5f * zoom).sp,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        SafarToolPill(
                            label = "All Years",
                            highlight = effectiveYear == "ALL",
                            tag = "pyq_year_all",
                            onClick = { selectedYear = "ALL" },
                        )
                        availableYears.forEach { yr ->
                            SafarToolPill(
                                label = yr,
                                highlight = effectiveYear == yr,
                                tag = "pyq_year_$yr",
                                onClick = { selectedYear = yr },
                            )
                        }
                    }
                }
            }

            item(key = "pyq_status_filter_bar") {
                SafarStatusFilterBar(
                    selected = statusFilter,
                    onSelect = { statusFilter = it },
                    label = "3. Status Filter",
                    tagPrefix = "pyq_status",
                )
            }

            item(key = "pyq_quiz_count_bar") {
                SafarQuizCountBar(
                    selectedCount = quizCount,
                    onSelectCount = onUpdateQuizCount,
                    label = "Questions per Practice",
                    tagPrefix = "pyq_qcnt",
                )
            }

            if (totalFilteredQs > 0) {
                item(key = "pyq_summary_bar") {
                    val pct = ((totalFilteredSolved * 100f) / totalFilteredQs).roundToInt()
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = SafarColors.Card,
                        border = BorderStroke(1.dp, SafarColors.Border),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "$totalFilteredQs Qs · ${subjectCards.size} subjects",
                                    color = SafarColors.Ink,
                                    fontSize = (15f * zoom).sp,
                                    fontWeight = FontWeight.ExtraBold,
                                )
                                Text(
                                    text = "$totalFilteredSolved solved ($pct%)",
                                    color = SafarColors.Accent,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(SafarColors.SegTrack),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth((pct / 100f).coerceIn(0f, 1f))
                                        .fillMaxHeight()
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(SafarColors.Accent),
                                )
                            }
                        }
                    }
                }
            }

            item(key = "pyq_step_subject_heading") {
                Text(
                    text = "3. Choose Subject",
                    color = SafarColors.Ink,
                    fontSize = (14.5f * zoom).sp,
                    fontWeight = FontWeight.ExtraBold,
                )
            }

            if (subjectCards.isEmpty()) {
                item(key = "pyq_empty") {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = SafarColors.Card,
                        border = BorderStroke(1.dp, SafarColors.Border),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = "No PYQs found for this filter",
                                color = SafarColors.Ink,
                                fontSize = (15.5f * zoom).sp,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "Try 'All' or another year.",
                                color = SafarColors.Muted,
                                fontSize = 13.5.sp,
                            )
                        }
                    }
                }
            } else {
                itemsIndexed(
                    items = subjectCards,
                    key = { _, item -> "pyq_subj_${item.subject.index}" },
                ) { _, data ->
                    val subj = data.subject
                    val displayName = when {
                        lang == "en" && subj.nameEn.isNotBlank() -> subj.nameEn
                        else -> subj.name
                    }
                    val subName = when {
                        lang == "bi" && subj.nameEn.isNotBlank() && !subj.nameEn.equals(subj.name, ignoreCase = true) -> subj.nameEn
                        else -> null
                    }
                    val pct = if (data.questions.isNotEmpty()) ((data.solvedCount * 100f) / data.questions.size).roundToInt() else 0
                    val hasMultiChapters = data.chapters.size > 1
                    val filterLabel = buildString {
                        append(displayName)
                        if (selectedExam != PyqExamFilter.ALL) append(" · ${selectedExam.label}")
                        if (effectiveYear != "ALL") append(" · $effectiveYear")
                    }

                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = SafarColors.Card,
                        border = BorderStroke(1.dp, SafarColors.Border),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .clickable(enabled = hasMultiChapters) {
                                selectedSubjectIdx = subj.index
                            }
                            .testTag("pyq_subject_card_${subj.index}"),
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top,
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f).padding(end = 8.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    Text(
                                        text = displayName,
                                        color = SafarColors.Ink,
                                        fontSize = (17.5f * zoom).sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    val metaLine = buildString {
                                        if (!subName.isNullOrBlank()) {
                                            append(subName)
                                            append(" · ")
                                        }
                                        append(
                                            if (data.chapters.size == 1) "1 chapter"
                                            else "${data.chapters.size} chapters"
                                        )
                                    }
                                    Text(
                                        text = metaLine,
                                        color = SafarColors.Muted,
                                        fontSize = (13f * zoom).sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Text(
                                    text = "${data.questions.size} Q",
                                    color = SafarColors.Accent,
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(5.dp)
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(SafarColors.SegTrack),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth((pct / 100f).coerceIn(0f, 1f))
                                            .fillMaxHeight()
                                            .clip(RoundedCornerShape(999.dp))
                                            .background(SafarColors.Accent),
                                    )
                                }
                                Text(
                                    text = "${data.solvedCount} solved",
                                    color = SafarColors.Muted,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                if (hasMultiChapters) {
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = SafarColors.Accent,
                                        modifier = Modifier
                                            .weight(1.25f)
                                            .minimumInteractiveComponentSize()
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable {
                                                selectedSubjectIdx = subj.index
                                            }
                                            .testTag("pyq_chapters_btn_${subj.index}"),
                                    ) {
                                        Box(
                                            modifier = Modifier.padding(vertical = 11.dp),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Text(
                                                text = "Chapters (${data.chapters.size})",
                                                color = SafarColors.AccentInk,
                                                fontSize = (14f * zoom).sp,
                                                fontWeight = FontWeight.ExtraBold,
                                            )
                                        }
                                    }
                                }
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = SafarColors.Pill,
                                    border = BorderStroke(1.dp, SafarColors.Border),
                                    modifier = Modifier
                                        .weight(1f)
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable {
                                            readingSubject = filterLabel to data.questions
                                        }
                                        .testTag("pyq_read_btn_${subj.index}"),
                                ) {
                                    Box(
                                        modifier = Modifier.padding(vertical = 11.dp),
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
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (hasMultiChapters) SafarColors.Pill else SafarColors.Accent,
                                    border = if (hasMultiChapters) BorderStroke(1.dp, SafarColors.Border) else null,
                                    modifier = Modifier
                                        .weight(1f)
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable {
                                            onPracticeQuestions(filterLabel, data.questions)
                                        }
                                        .testTag("pyq_practice_btn_${subj.index}"),
                                ) {
                                    Box(
                                        modifier = Modifier.padding(vertical = 11.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = "Practice",
                                            color = if (hasMultiChapters) SafarColors.Ink else SafarColors.AccentInk,
                                            fontSize = (14f * zoom).sp,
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
}
