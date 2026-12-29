package com.example.ui.safar

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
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
import com.example.data.ssc.SscProgressSnapshot
import com.example.data.ssc.SscQuestion
import com.example.data.ssc.SscQuestionBank
import com.example.data.ssc.SscSubject
import kotlin.math.roundToInt

private enum class PyqExamFilter(val label: String, val tagToken: String?) {
    ALL("सभी परीक्षाएँ", null),
    NTPC_GL("NTPC CBT-1 GL", "NTPC CBT-1 GL"),
    NTPC_UG("NTPC CBT-1 UG", "NTPC CBT-1 UG"),
    GROUP_D_GK("Group-D GK", "Group-D GK"),
    GROUP_D_SCI("Group-D Science", "Group-D Science"),
}

private enum class PyqCategoryTab(val label: String) {
    ALL("सभी विषय"),
    GK("सामान्य ज्ञान"),
    SCIENCE("विज्ञान"),
    CA_COMP("CA · कंप्यूटर"),
}

private enum class PyqBrowseMode(val label: String) {
    SUBJECTS("📚 विषय-वार"),
    CHAPTERS("📑 अध्याय-वार"),
}

private data class PyqChapterEntry(
    val world: SafarWorld,
    val subj: SscSubject,
    val chapter: SscChapter,
    val chapterOrder: Int,
    val questions: List<SscQuestion>,
    val examSources: List<String>,
)

private fun classifyPyqCategory(subjectEn: String, isComp: Boolean): PyqCategoryTab = when {
    isComp || subjectEn.contains("Current Affairs", ignoreCase = true) -> PyqCategoryTab.CA_COMP
    subjectEn.contains("Physics", ignoreCase = true) ||
        subjectEn.contains("Chemistry", ignoreCase = true) ||
        subjectEn.contains("Biology", ignoreCase = true) -> PyqCategoryTab.SCIENCE
    else -> PyqCategoryTab.GK
}

private fun extractExamSources(qs: List<SscQuestion>): List<String> = buildList {
    if (qs.any { it.topicTag.contains("NTPC CBT-1 GL", ignoreCase = true) }) add("NTPC GL")
    if (qs.any { it.topicTag.contains("NTPC CBT-1 UG", ignoreCase = true) }) add("NTPC UG")
    if (qs.any { it.topicTag.contains("Group-D GK", ignoreCase = true) }) add("Group-D GK")
    if (qs.any { it.topicTag.contains("Group-D Science", ignoreCase = true) }) add("Group-D Sci")
}

@Composable
fun SafarPyqHubScreen(
    pyqWorlds: List<SafarWorld>,
    bank: SscQuestionBank,
    starsMap: Map<String, Int>,
    progress: SscProgressSnapshot,
    streakDays: Int,
    onBack: () -> Unit,
    onOpenWorld: (SafarWorld) -> Unit,
    onStartFilteredQuiz: (title: String, questions: List<SscQuestion>) -> Unit,
) {
    val zoom = LocalSafarZoom.current
    var browseMode by remember { mutableStateOf(PyqBrowseMode.SUBJECTS) }
    var selectedExam by remember { mutableStateOf(PyqExamFilter.ALL) }
    var selectedCategory by remember { mutableStateOf(PyqCategoryTab.ALL) }
    var selectedChapterSubjIndex by remember { mutableIntStateOf(-1) }

    val totalPyqQuestions = remember(pyqWorlds) { pyqWorlds.sumOf { it.totalQuestions } }
    val totalPyqChapters = remember(pyqWorlds, bank) {
        pyqWorlds.sumOf { w -> bank.subjects.getOrNull(w.subjectIndex)?.chapters?.size ?: 0 }
    }
    val solvedPyqCount = remember(pyqWorlds, bank, progress.attempts) {
        pyqWorlds.sumOf { w ->
            bank.bySubject.getOrNull(w.subjectIndex).orEmpty().count { it.id in progress.attempts }
        }
    }

    val filteredCards = remember(pyqWorlds, bank, selectedExam, selectedCategory) {
        pyqWorlds.mapNotNull { w ->
            val subj = bank.subjects.getOrNull(w.subjectIndex) ?: return@mapNotNull null
            if (selectedCategory != PyqCategoryTab.ALL && classifyPyqCategory(subj.nameEn, subj.isComp) != selectedCategory) {
                return@mapNotNull null
            }
            val subjQs = bank.bySubject.getOrNull(w.subjectIndex).orEmpty()
            val examToken = selectedExam.tagToken
            val examQs = if (examToken == null) {
                subjQs
            } else {
                subjQs.filter { it.topicTag.contains(examToken, ignoreCase = true) }
            }
            if (examQs.isEmpty()) return@mapNotNull null
            Triple(w, subj, examQs to extractExamSources(subjQs))
        }
    }

    val chapterEntries = remember(filteredCards, bank, selectedExam, selectedChapterSubjIndex) {
        val examToken = selectedExam.tagToken
        val out = ArrayList<PyqChapterEntry>(80)
        filteredCards.forEach { (w, subj, _) ->
            if (selectedChapterSubjIndex >= 0 && subj.index != selectedChapterSubjIndex) return@forEach
            val chapLists = bank.byChapter.getOrNull(subj.index).orEmpty()
            subj.chapters.forEachIndexed { gi, chap ->
                val raw = chapLists.getOrNull(gi).orEmpty()
                val chQs = if (examToken == null) raw else raw.filter { it.topicTag.contains(examToken, ignoreCase = true) }
                if (chQs.isNotEmpty()) {
                    out.add(
                        PyqChapterEntry(
                            world = w,
                            subj = subj,
                            chapter = chap,
                            chapterOrder = gi + 1,
                            questions = chQs,
                            examSources = extractExamSources(chQs),
                        )
                    )
                }
            }
        }
        out
    }

    val visiblePool = remember(browseMode, filteredCards, chapterEntries) {
        if (browseMode == PyqBrowseMode.CHAPTERS && selectedChapterSubjIndex >= 0) {
            chapterEntries.flatMap { it.questions }.distinctBy { it.id }
        } else {
            filteredCards.flatMap { it.third.first }.distinctBy { it.id }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SafarColors.Bg)
            .statusBarsPadding(),
    ) {
        SafarStickyHeader(
            title = "RRB PYQ Bank",
            streakDays = streakDays,
            onBack = onBack,
        )

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .widthIn(max = 640.dp)
                .align(Alignment.CenterHorizontally),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Hero Summary Card
            item {
                val solvedPct = if (totalPyqQuestions > 0) ((solvedPyqCount * 100f) / totalPyqQuestions).roundToInt() else 0
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = SafarColors.Card,
                    border = BorderStroke(1.dp, SafarColors.Accent.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("pyq_hub_summary_card"),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "🚂 RRB PYQ Bank",
                                color = SafarColors.Ink,
                                fontSize = (18f * zoom).sp,
                                fontWeight = FontWeight.Black,
                            )
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = SafarColors.Mint.copy(alpha = 0.16f),
                            ) {
                                Text(
                                    text = "${pyqWorlds.size} विषय · $totalPyqChapters अध्याय",
                                    color = SafarColors.Mint,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                )
                            }
                        }
                        Text(
                            text = "$totalPyqQuestions पिछले वर्षों के प्रश्न विषय-वार व अध्याय-वार (NTPC GL & UG 2025 + Group-D GK & Science)।",
                            color = SafarColors.Muted,
                            fontSize = (13f * zoom).sp,
                            lineHeight = (19f * zoom).sp,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(7.dp)
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(SafarColors.Border),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth((solvedPct / 100f).coerceIn(0f, 1f))
                                        .fillMaxHeight()
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(SafarColors.Mint),
                                )
                            }
                            Text(
                                text = "$solvedPyqCount / $totalPyqQuestions ($solvedPct%)",
                                color = SafarColors.Ink,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }

            // View Mode Switch: Subject-wise vs Chapter-wise
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    PyqBrowseMode.entries.forEach { mode ->
                        val active = browseMode == mode
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (active) SafarColors.Accent else SafarColors.Card,
                            border = BorderStroke(1.dp, if (active) SafarColors.Accent else SafarColors.Border),
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { browseMode = mode }
                                .testTag("pyq_mode_${mode.name.lowercase()}"),
                        ) {
                            Box(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = mode.label,
                                    color = if (active) SafarColors.AccentInk else SafarColors.Ink,
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
            }

            // Exam Filter Row & Category Row
            item {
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
                                tag = "pyq_exam_${exam.name.lowercase()}",
                                onClick = { selectedExam = exam },
                            )
                        }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        PyqCategoryTab.entries.forEach { cat ->
                            SafarToolPill(
                                label = cat.label,
                                highlight = selectedCategory == cat,
                                tag = "pyq_cat_${cat.name.lowercase()}",
                                onClick = {
                                    selectedCategory = cat
                                    selectedChapterSubjIndex = -1
                                },
                            )
                        }
                    }
                    if (browseMode == PyqBrowseMode.CHAPTERS && filteredCards.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            SafarToolPill(
                                label = "सभी (${filteredCards.size})",
                                highlight = selectedChapterSubjIndex < 0,
                                tag = "pyq_ch_subj_all",
                                onClick = { selectedChapterSubjIndex = -1 },
                            )
                            filteredCards.forEach { (_, subj, pair) ->
                                val shortName = subj.name.replace(" PYQ", "")
                                SafarToolPill(
                                    label = "$shortName (${subj.chapters.size})",
                                    highlight = selectedChapterSubjIndex == subj.index,
                                    tag = "pyq_ch_subj_${subj.index}",
                                    onClick = { selectedChapterSubjIndex = subj.index },
                                )
                            }
                        }
                    }
                }
            }

            // Quick Practice Button for current filter
            if (visiblePool.isNotEmpty()) {
                item {
                    val quickTitle = buildString {
                        append("⚡ PYQ क्विज़")
                        if (selectedExam != PyqExamFilter.ALL) append(" · ${selectedExam.label}")
                        if (browseMode == PyqBrowseMode.CHAPTERS && selectedChapterSubjIndex >= 0) {
                            bank.subjects.getOrNull(selectedChapterSubjIndex)?.let { append(" · ${it.name}") }
                        } else if (selectedCategory != PyqCategoryTab.ALL) {
                            append(" · ${selectedCategory.label}")
                        }
                    }
                    SafarWhitePillButton(
                        text = "▶ $quickTitle (${visiblePool.size}Q)",
                        onClick = { onStartFilteredQuiz(quickTitle, visiblePool) },
                        tag = "pyq_hub_quick_quiz_btn",
                    )
                }
            }

            // Empty state if exam+category has no overlap
            if ((browseMode == PyqBrowseMode.SUBJECTS && filteredCards.isEmpty()) ||
                (browseMode == PyqBrowseMode.CHAPTERS && chapterEntries.isEmpty())
            ) {
                item {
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
                                text = "इस फ़िल्टर में कोई प्रश्न उपलब्ध नहीं है",
                                color = SafarColors.Ink,
                                fontSize = (15f * zoom).sp,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "कृपया 'सभी परीक्षाएँ' या कोई अन्य श्रेणी चुनें।",
                                color = SafarColors.Muted,
                                fontSize = (13f * zoom).sp,
                            )
                        }
                    }
                }
            }

            if (browseMode == PyqBrowseMode.SUBJECTS) {
                // Subject-wise PYQ World Cards
                itemsIndexed(
                    items = filteredCards,
                    key = { _, triple -> "pyq_world_${triple.first.id}" },
                ) { idx, (world, subj, pair) ->
                    val (examQs, examSources) = pair
                    val solvedInFilter = remember(examQs, progress.attempts) {
                        examQs.count { it.id in progress.attempts }
                    }
                    val starsEarned = remember(world, starsMap) {
                        world.levels.sumOf { starsMap[it.id] ?: 0 }
                    }
                    val accentBar = when (idx % 4) {
                        0 -> SafarColors.Accent
                        1 -> SafarColors.Mint
                        2 -> SafarColors.Gold
                        else -> SafarColors.Purple
                    }

                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = SafarColors.Card,
                        border = BorderStroke(1.dp, SafarColors.Border),
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(16.dp))
                            .clickable {
                                if (selectedExam == PyqExamFilter.ALL) {
                                    onOpenWorld(world)
                                } else {
                                    onStartFilteredQuiz("${world.title} · ${selectedExam.label}", examQs)
                                }
                            }
                            .testTag("pyq_subject_card_${world.id}"),
                    ) {
                        Row(modifier = Modifier.fillMaxWidth()) {
                            Box(
                                modifier = Modifier
                                    .width(5.dp)
                                    .height(114.dp)
                                    .background(accentBar),
                            )
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(2.dp),
                                    ) {
                                        Text(
                                            text = subj.name,
                                            color = SafarColors.Ink,
                                            fontSize = (17f * zoom).sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        if (subj.nameEn.isNotBlank()) {
                                            Text(
                                                text = subj.nameEn,
                                                color = SafarColors.Muted,
                                                fontSize = (12f * zoom).sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                    Text(
                                        text = "›",
                                        color = SafarColors.Muted,
                                        fontSize = 24.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(start = 8.dp),
                                    )
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = "${examQs.size} PYQs · ${subj.chapters.size} अध्याय · ${world.levels.size} सेट",
                                        color = SafarColors.Accent,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = "$solvedInFilter हल · ⭐ $starsEarned",
                                        color = SafarColors.Muted,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    examSources.take(2).forEach { src ->
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = SafarColors.Pill,
                                            border = BorderStroke(1.dp, SafarColors.Border),
                                        ) {
                                            Text(
                                                text = src,
                                                color = SafarColors.Ink,
                                                fontSize = 10.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                                            )
                                        }
                                    }
                                    Spacer(Modifier.weight(1f))
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = SafarColors.Gold.copy(alpha = 0.14f),
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .clip(RoundedCornerShape(999.dp))
                                            .clickable {
                                                selectedChapterSubjIndex = subj.index
                                                browseMode = PyqBrowseMode.CHAPTERS
                                            }
                                            .testTag("pyq_chapters_btn_${world.id}"),
                                    ) {
                                        Text(
                                            text = "📑 अध्याय (${subj.chapters.size})",
                                            color = SafarColors.Gold,
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        )
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = SafarColors.Accent.copy(alpha = 0.14f),
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .clip(RoundedCornerShape(999.dp))
                                            .clickable {
                                                onStartFilteredQuiz(
                                                    "${world.title}${if (selectedExam != PyqExamFilter.ALL) " · ${selectedExam.label}" else ""}",
                                                    examQs,
                                                )
                                            }
                                            .testTag("pyq_quick_start_${world.id}"),
                                    ) {
                                        Text(
                                            text = "▶ क्विज़",
                                            color = SafarColors.Accent,
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                // Chapter-wise PYQ Cards
                itemsIndexed(
                    items = chapterEntries,
                    key = { _, item -> "pyq_chap_${item.subj.index}_${item.chapter.index}" },
                ) { idx, entry ->
                    val solvedInCh = remember(entry.questions, progress.attempts) {
                        entry.questions.count { it.id in progress.attempts }
                    }
                    val accentBar = when (idx % 4) {
                        0 -> SafarColors.Mint
                        1 -> SafarColors.Accent
                        2 -> SafarColors.Gold
                        else -> SafarColors.Purple
                    }
                    val quizTitle = "${entry.subj.name} › ${entry.chapter.name}${if (selectedExam != PyqExamFilter.ALL) " · ${selectedExam.label}" else ""}"

                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = SafarColors.Card,
                        border = BorderStroke(1.dp, SafarColors.Border),
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { onStartFilteredQuiz(quizTitle, entry.questions) }
                            .testTag("pyq_chap_card_${entry.subj.index}_${entry.chapter.index}"),
                    ) {
                        Row(modifier = Modifier.fillMaxWidth()) {
                            Box(
                                modifier = Modifier
                                    .width(5.dp)
                                    .height(104.dp)
                                    .background(accentBar),
                            )
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = SafarColors.Pill,
                                        border = BorderStroke(1.dp, SafarColors.Border),
                                    ) {
                                        Text(
                                            text = entry.subj.name,
                                            color = SafarColors.Gold,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                        )
                                    }
                                    Text(
                                        text = "${entry.questions.size} PYQs · $solvedInCh हल",
                                        color = SafarColors.Mint,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                                Text(
                                    text = "${entry.chapterOrder}. ${entry.chapter.name}",
                                    color = SafarColors.Ink,
                                    fontSize = (16f * zoom).sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    entry.examSources.forEach { src ->
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = SafarColors.Pill,
                                            border = BorderStroke(1.dp, SafarColors.Border),
                                        ) {
                                            Text(
                                                text = src,
                                                color = SafarColors.Muted,
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                                            )
                                        }
                                    }
                                    Spacer(Modifier.weight(1f))
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = SafarColors.Accent.copy(alpha = 0.14f),
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .clip(RoundedCornerShape(999.dp))
                                            .clickable { onStartFilteredQuiz(quizTitle, entry.questions) }
                                            .testTag("pyq_chap_quiz_${entry.subj.index}_${entry.chapter.index}"),
                                    ) {
                                        Text(
                                            text = "▶ क्विज़",
                                            color = SafarColors.Accent,
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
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
