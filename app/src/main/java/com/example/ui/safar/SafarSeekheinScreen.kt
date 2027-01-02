package com.example.ui.safar

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.CheckBoxOutlineBlank
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.HistoryEdu
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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

/**
 * Seekhein (Learn) flow with full quiz-start parity to PYQ Hub + Multi-Select:
 *   - Status Filter (All / Unattempted / Wrong / Saved / Mastered)
 *   - Questions per Practice (10 / 25 / 50 / 100 / All / Custom)
 *   - Single-tap Practice & Multi-Select across both Subjects and Chapters
 */
@Composable
fun SafarSeekheinScreen(
    bank: SscQuestionBank,
    progress: SscProgressSnapshot,
    lang: String,
    initialSubjectIndex: Int = -1,
    quizCount: Int = 25,
    statusFilter: SafarQuestionStatusFilter = SafarQuestionStatusFilter.ALL,
    onStatusFilterChange: ((SafarQuestionStatusFilter) -> Unit)? = null,
    onUpdateQuizCount: (Int) -> Unit = {},
    onReadChapter: (subjectIndex: Int, chapterIndex: Int, statusFilter: SafarQuestionStatusFilter) -> Unit,
    onPracticeChapter: (title: String, questions: List<SscQuestion>) -> Unit,
    onPracticePyqForChapter: (title: String, questions: List<SscQuestion>) -> Unit,
    onReadLevel: ((SafarLevel, SafarQuestionStatusFilter) -> Unit)? = null,
) {
    val zoom = LocalSafarZoom.current
    var selectedSubjectIndex by remember(initialSubjectIndex) { mutableIntStateOf(initialSubjectIndex) }
    var viewMode by remember(selectedSubjectIndex) { mutableIntStateOf(0) } // 0 = Chapters, 1 = Levels
    var searchQuery by remember { mutableStateOf("") }
    var localStatusFilter by remember { mutableStateOf(statusFilter) }
    val activeStatus = if (onStatusFilterChange != null) statusFilter else localStatusFilter
    fun setStatus(next: SafarQuestionStatusFilter) {
        localStatusFilter = next
        onStatusFilterChange?.invoke(next)
    }

    // Multi-select state for Subjects level and Chapters level
    var multiSelectSubjectsMode by remember { mutableStateOf(false) }
    var selectedSubjectIds by remember { mutableStateOf(emptySet<Int>()) }

    var multiSelectChaptersMode by remember(selectedSubjectIndex) { mutableStateOf(false) }
    var selectedChapterIds by remember(selectedSubjectIndex) { mutableStateOf(emptySet<Int>()) }
    var userToggledGroups by remember(selectedSubjectIndex) { mutableStateOf<Set<String>?>(null) }

    BackHandler(
        enabled = selectedSubjectIndex >= 0 || multiSelectSubjectsMode || selectedSubjectIds.isNotEmpty(),
    ) {
        when {
            selectedSubjectIndex >= 0 && (multiSelectChaptersMode || selectedChapterIds.isNotEmpty()) -> {
                multiSelectChaptersMode = false
                selectedChapterIds = emptySet()
            }
            selectedSubjectIndex >= 0 -> {
                selectedSubjectIndex = -1
                searchQuery = ""
            }
            else -> {
                multiSelectSubjectsMode = false
                selectedSubjectIds = emptySet()
            }
        }
    }

    val coreSubjects = remember(bank) {
        bank.subjects.filter { !it.isPyqVault && it.questionCount > 0 }
    }
    val pyqSubjects = remember(bank) {
        bank.subjects.filter { it.isPyqVault && it.questionCount > 0 }
    }

    val selectedSubject: SscSubject? = if (selectedSubjectIndex >= 0) {
        bank.subjects.getOrNull(selectedSubjectIndex)
    } else null

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(SafarColors.Bg),
    ) {
        if (selectedSubject == null) {
            // Level 1: Subject List with Status Filter, Question Count Bar & Multi-Select
            val q = searchQuery.trim().lowercase()

            val gkEntries = remember(coreSubjects, bank, q, activeStatus, progress.attempts, progress.bookmarks, progress.known) {
                coreSubjects.mapNotNull { subj ->
                    if (subj.isComp) return@mapNotNull null
                    if (q.isNotEmpty() && !subj.name.lowercase().contains(q) && !subj.nameEn.lowercase().contains(q)) {
                        return@mapNotNull null
                    }
                    val filteredQs = bank.bySubject.getOrNull(subj.index).orEmpty()
                        .filter { matchesStatusFilter(it, activeStatus, progress, subj.name, "", subj.isPyqVault) }
                    if (filteredQs.isEmpty()) return@mapNotNull null
                    subj to filteredQs
                }
            }
            val compEntries = remember(coreSubjects, bank, q, activeStatus, progress.attempts, progress.bookmarks, progress.known) {
                coreSubjects.mapNotNull { subj ->
                    if (!subj.isComp) return@mapNotNull null
                    if (q.isNotEmpty() && !subj.name.lowercase().contains(q) && !subj.nameEn.lowercase().contains(q)) {
                        return@mapNotNull null
                    }
                    val filteredQs = bank.bySubject.getOrNull(subj.index).orEmpty()
                        .filter { matchesStatusFilter(it, activeStatus, progress, subj.name, "", subj.isPyqVault) }
                    if (filteredQs.isEmpty()) return@mapNotNull null
                    subj to filteredQs
                }
            }
            val pyqEntries = remember(pyqSubjects, bank, q, activeStatus, progress.attempts, progress.bookmarks, progress.known) {
                pyqSubjects.mapNotNull { subj ->
                    if (q.isNotEmpty() && !subj.name.lowercase().contains(q) && !subj.nameEn.lowercase().contains(q)) {
                        return@mapNotNull null
                    }
                    val filteredQs = bank.bySubject.getOrNull(subj.index).orEmpty()
                        .filter { matchesStatusFilter(it, activeStatus, progress, subj.name, "", subj.isPyqVault) }
                    if (filteredQs.isEmpty()) return@mapNotNull null
                    subj to filteredQs
                }
            }

            val allVisibleEntries = remember(gkEntries, compEntries, pyqEntries) {
                gkEntries + compEntries + pyqEntries
            }
            val selectedSubjectEntries = remember(allVisibleEntries, selectedSubjectIds) {
                allVisibleEntries.filter { it.first.index in selectedSubjectIds }
            }
            val selectedSubjectPooledQs = remember(selectedSubjectEntries) {
                selectedSubjectEntries.flatMap { it.second }.distinctBy { it.id }
            }

            fun toggleSubjectSelection(subjIdx: Int) {
                selectedSubjectIds = if (subjIdx in selectedSubjectIds) {
                    val next = selectedSubjectIds - subjIdx
                    if (next.isEmpty()) multiSelectSubjectsMode = false
                    next
                } else {
                    multiSelectSubjectsMode = true
                    selectedSubjectIds + subjIdx
                }
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 760.dp)
                    .align(Alignment.TopCenter),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 14.dp,
                    bottom = if (selectedSubjectIds.isNotEmpty()) 104.dp else 28.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item(key = "sk_header") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(
                            modifier = Modifier.weight(1f).padding(end = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = "Learn · Subjects",
                                color = SafarColors.Ink,
                                fontSize = (22f * zoom).sp,
                                fontWeight = FontWeight.Black,
                            )
                            Text(
                                text = "Filter, choose count or multi-select subjects to practice.",
                                color = SafarColors.Muted,
                                fontSize = (13.5f * zoom).sp,
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = if (multiSelectSubjectsMode) SafarColors.Accent else SafarColors.Pill,
                            border = if (multiSelectSubjectsMode) null else BorderStroke(1.dp, SafarColors.Border),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(999.dp))
                                .clickable {
                                    multiSelectSubjectsMode = !multiSelectSubjectsMode
                                    if (!multiSelectSubjectsMode) selectedSubjectIds = emptySet()
                                }
                                .testTag("seekhein_subj_multiselect_btn"),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Checklist,
                                    contentDescription = "Multi-select subjects",
                                    tint = if (multiSelectSubjectsMode) SafarColors.AccentInk else SafarColors.Accent,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = if (selectedSubjectIds.isNotEmpty()) "Selected (${selectedSubjectIds.size})"
                                    else if (multiSelectSubjectsMode) "Done"
                                    else "Multi-Select",
                                    color = if (multiSelectSubjectsMode) SafarColors.AccentInk else SafarColors.Ink,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                }

                item(key = "sk_search") {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = {
                            Text("Search subjects (e.g. Polity, Science, History)", color = SafarColors.Muted, fontSize = 14.sp)
                        },
                        leadingIcon = {
                            Icon(Icons.Rounded.Search, contentDescription = "Search", tint = SafarColors.Muted)
                        },
                        trailingIcon = if (searchQuery.isNotEmpty()) {
                            {
                                Icon(
                                    Icons.Rounded.Close,
                                    contentDescription = "Clear",
                                    tint = SafarColors.Muted,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clickable { searchQuery = "" },
                                )
                            }
                        } else null,
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = SafarColors.Card,
                            unfocusedContainerColor = SafarColors.Card,
                            focusedBorderColor = SafarColors.Accent,
                            unfocusedBorderColor = SafarColors.Border,
                            focusedTextColor = SafarColors.Ink,
                            unfocusedTextColor = SafarColors.Ink,
                            cursorColor = SafarColors.Accent,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("seekhein_search_input"),
                    )
                }

                item(key = "sk_status_bar") {
                    SafarStatusFilterBar(
                        selected = activeStatus,
                        onSelect = ::setStatus,
                        label = "Status Filter",
                        tagPrefix = "seekhein_status",
                    )
                }

                item(key = "sk_qcnt_bar") {
                    SafarQuizCountBar(
                        selectedCount = quizCount,
                        onSelectCount = onUpdateQuizCount,
                        label = "Questions per Practice",
                        tagPrefix = "seekhein_qcnt",
                    )
                }

                if (multiSelectSubjectsMode && allVisibleEntries.isNotEmpty()) {
                    item(key = "sk_subj_multi_controls") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            SafarToolPill(
                                label = "Select All (${allVisibleEntries.size})",
                                highlight = selectedSubjectIds.size == allVisibleEntries.size,
                                tag = "seekhein_subj_select_all",
                                onClick = {
                                    selectedSubjectIds = allVisibleEntries.mapTo(HashSet()) { it.first.index }
                                },
                            )
                            if (gkEntries.isNotEmpty()) {
                                SafarToolPill(
                                    label = "+ Core GK (${gkEntries.size})",
                                    highlight = false,
                                    tag = "seekhein_subj_select_gk",
                                    onClick = {
                                        selectedSubjectIds = selectedSubjectIds + gkEntries.map { it.first.index }
                                    },
                                )
                            }
                            if (compEntries.isNotEmpty()) {
                                SafarToolPill(
                                    label = "+ Computer (${compEntries.size})",
                                    highlight = false,
                                    tag = "seekhein_subj_select_comp",
                                    onClick = {
                                        selectedSubjectIds = selectedSubjectIds + compEntries.map { it.first.index }
                                    },
                                )
                            }
                            if (selectedSubjectIds.isNotEmpty()) {
                                SafarToolPill(
                                    label = "Clear",
                                    highlight = false,
                                    tag = "seekhein_subj_clear",
                                    onClick = { selectedSubjectIds = emptySet() },
                                )
                            }
                        }
                    }
                }

                if (allVisibleEntries.isEmpty()) {
                    item(key = "sk_empty") {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = SafarColors.Card,
                            border = BorderStroke(1.dp, SafarColors.Border),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Text(
                                    text = "No matching questions in '${activeStatus.label}' filter",
                                    color = SafarColors.Ink,
                                    fontSize = (15.5f * zoom).sp,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = "Try switching status to 'All' or clearing search.",
                                    color = SafarColors.Muted,
                                    fontSize = 13.5.sp,
                                )
                                if (activeStatus != SafarQuestionStatusFilter.ALL) {
                                    SafarToolPill(
                                        label = "Reset to All",
                                        highlight = true,
                                        tag = "seekhein_subj_reset_all",
                                        onClick = { setStatus(SafarQuestionStatusFilter.ALL) },
                                    )
                                }
                            }
                        }
                    }
                } else {
                    if (gkEntries.isNotEmpty()) {
                        item(key = "sk_sec_gk") {
                            SectionHeading(title = "सामान्य ज्ञान व करेंट अफेयर्स · Core GK & CA (${gkEntries.size})")
                        }
                        itemsIndexed(gkEntries, key = { _, p -> "sk_gk_${p.first.index}" }) { _, (subj, filteredQs) ->
                            SeekheinSubjectCard(
                                subj = subj,
                                filteredQs = filteredQs,
                                bank = bank,
                                progress = progress,
                                lang = lang,
                                isSelected = subj.index in selectedSubjectIds,
                                multiSelectActive = multiSelectSubjectsMode,
                                onToggleSelect = { toggleSubjectSelection(subj.index) },
                                onPracticeDirect = {
                                    val lbl = if (lang == "en" && subj.nameEn.isNotBlank()) subj.nameEn else safarCleanName(subj.name)
                                    val title = if (activeStatus == SafarQuestionStatusFilter.ALL) lbl else "$lbl · ${activeStatus.label}"
                                    onPracticeChapter(title, filteredQs)
                                },
                                onClick = {
                                    if (multiSelectSubjectsMode) {
                                        toggleSubjectSelection(subj.index)
                                    } else {
                                        selectedSubjectIndex = subj.index
                                        searchQuery = ""
                                    }
                                },
                            )
                        }
                    }

                    if (compEntries.isNotEmpty()) {
                        item(key = "sk_sec_comp") {
                            Spacer(Modifier.height(4.dp))
                            SectionHeading(title = "कंप्यूटर ज्ञान · Computer (${compEntries.size})")
                        }
                        itemsIndexed(compEntries, key = { _, p -> "sk_cp_${p.first.index}" }) { _, (subj, filteredQs) ->
                            SeekheinSubjectCard(
                                subj = subj,
                                filteredQs = filteredQs,
                                bank = bank,
                                progress = progress,
                                lang = lang,
                                isSelected = subj.index in selectedSubjectIds,
                                multiSelectActive = multiSelectSubjectsMode,
                                onToggleSelect = { toggleSubjectSelection(subj.index) },
                                onPracticeDirect = {
                                    val lbl = if (lang == "en" && subj.nameEn.isNotBlank()) subj.nameEn else safarCleanName(subj.name)
                                    val title = if (activeStatus == SafarQuestionStatusFilter.ALL) lbl else "$lbl · ${activeStatus.label}"
                                    onPracticeChapter(title, filteredQs)
                                },
                                onClick = {
                                    if (multiSelectSubjectsMode) {
                                        toggleSubjectSelection(subj.index)
                                    } else {
                                        selectedSubjectIndex = subj.index
                                        searchQuery = ""
                                    }
                                },
                            )
                        }
                    }

                    if (pyqEntries.isNotEmpty()) {
                        item(key = "sk_sec_pyq") {
                            Spacer(Modifier.height(4.dp))
                            SectionHeading(title = "पिछले प्रश्न बैंक · RRB PYQ Subjects (${pyqEntries.size})")
                        }
                        itemsIndexed(pyqEntries, key = { _, p -> "sk_pyq_${p.first.index}" }) { _, (subj, filteredQs) ->
                            SeekheinSubjectCard(
                                subj = subj,
                                filteredQs = filteredQs,
                                bank = bank,
                                progress = progress,
                                lang = lang,
                                isSelected = subj.index in selectedSubjectIds,
                                multiSelectActive = multiSelectSubjectsMode,
                                onToggleSelect = { toggleSubjectSelection(subj.index) },
                                onPracticeDirect = {
                                    val lbl = if (lang == "en" && subj.nameEn.isNotBlank()) subj.nameEn else safarCleanName(subj.name)
                                    val title = if (activeStatus == SafarQuestionStatusFilter.ALL) lbl else "$lbl · ${activeStatus.label}"
                                    onPracticeChapter(title, filteredQs)
                                },
                                onClick = {
                                    if (multiSelectSubjectsMode) {
                                        toggleSubjectSelection(subj.index)
                                    } else {
                                        selectedSubjectIndex = subj.index
                                        searchQuery = ""
                                    }
                                },
                            )
                        }
                    }
                }

                item(key = "sk_bottom_sp") { Spacer(Modifier.height(20.dp)) }
            }

            // Floating Multi-Select Start Bar for Subjects
            AnimatedVisibility(
                visible = selectedSubjectIds.isNotEmpty(),
                enter = slideInVertically { it } + fadeIn(),
                exit = slideOutVertically { it } + fadeOut(),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .widthIn(max = 760.dp)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            ) {
                val targetCnt = formatQuizCountLabel(selectedSubjectPooledQs.size, quizCount)
                val multiTitle = buildString {
                    if (selectedSubjectEntries.size <= 2) {
                        append(selectedSubjectEntries.joinToString(" + ") { safarCleanName(it.first.name) })
                    } else {
                        append("${selectedSubjectEntries.size} Subjects Mix")
                    }
                    if (activeStatus != SafarQuestionStatusFilter.ALL) append(" · ${activeStatus.label}")
                }
                SafarMultiSelectActionBar(
                    headline = "${selectedSubjectEntries.size} Subjects · ${selectedSubjectPooledQs.size} Qs",
                    primaryLabel = "Start Practice ($targetCnt Qs)",
                    primaryTag = "seekhein_subj_start_multi",
                    onPrimaryClick = {
                        if (selectedSubjectPooledQs.isNotEmpty()) {
                            onPracticeChapter(multiTitle, selectedSubjectPooledQs)
                        }
                    },
                    onClear = {
                        selectedSubjectIds = emptySet()
                        multiSelectSubjectsMode = false
                    },
                )
            }
        } else {
            // Level 2: Chapter List with Status Filter, Quiz Count Bar, Subject Summary & Multi-Select
            val q = searchQuery.trim().lowercase()
            val chaptersWithQs = remember(
                selectedSubject, bank, q, activeStatus,
                progress.attempts, progress.bookmarks, progress.known,
            ) {
                selectedSubject.chapters.mapNotNull { ch ->
                    val allChQs = bank.byChapter.getOrNull(selectedSubject.index)?.getOrNull(ch.index).orEmpty()
                    if (allChQs.isEmpty()) return@mapNotNull null
                    if (q.isNotEmpty() && !ch.name.lowercase().contains(q) && !ch.nameEn.lowercase().contains(q)) {
                        return@mapNotNull null
                    }
                    val filteredChQs = allChQs.filter {
                        matchesStatusFilter(it, activeStatus, progress, selectedSubject.name, ch.name, selectedSubject.isPyqVault)
                    }
                    if (filteredChQs.isEmpty()) return@mapNotNull null
                    Triple(ch, allChQs, filteredChQs)
                }
            }

            val subjectWorlds = remember(selectedSubject.index, bank) {
                buildSafarWorlds(bank).filter { it.subjectIndex == selectedSubject.index }
            }
            val filteredLevelsByWorld = remember(
                subjectWorlds, q, activeStatus, progress.attempts, progress.bookmarks, progress.known,
            ) {
                subjectWorlds.mapNotNull { w ->
                    val lvls = w.levels.mapNotNull { lvl ->
                        if (q.isNotEmpty()) {
                            val hay = "${lvl.chapterTitle} level ${lvl.levelNumber} l${lvl.levelNumber}".lowercase()
                            if (!hay.contains(q)) return@mapNotNull null
                        }
                        val filteredQs = lvl.questions.filter { qItem ->
                            matchesStatusFilter(qItem, activeStatus, progress, selectedSubject.name, lvl.chapterTitle, selectedSubject.isPyqVault)
                        }
                        if (filteredQs.isEmpty()) return@mapNotNull null
                        lvl to filteredQs
                    }
                    if (lvls.isEmpty()) null else w to lvls
                }
            }

            val subjectAllQs = remember(selectedSubject, bank) {
                bank.bySubject.getOrNull(selectedSubject.index).orEmpty().distinctBy { it.id }
            }
            val subjectFilteredQs = remember(chaptersWithQs) {
                chaptersWithQs.flatMap { it.third }.distinctBy { it.id }
            }
            val subjectAllSolved = remember(subjectAllQs, progress.attempts) {
                subjectAllQs.count { isQuestionAttempted(it.id, progress) }
            }
            val allSubjectChapters = remember(selectedSubject, bank) {
                selectedSubject.chapters.mapNotNull { ch ->
                    val allChQs = bank.byChapter.getOrNull(selectedSubject.index)?.getOrNull(ch.index).orEmpty()
                    if (allChQs.isEmpty()) null else Triple(ch, allChQs, allChQs)
                }
            }
            val fullGroupById = remember(selectedSubject, allSubjectChapters, progress.attempts) {
                resolveSubjectGroups(
                    subj = selectedSubject,
                    items = allSubjectChapters,
                    chapterOf = { it.first },
                    questionsOf = { it.second },
                    isSolved = { isQuestionAttempted(it.id, progress) },
                ).associateBy { it.id }
            }
            val subjDisplayName = if (lang == "en" && selectedSubject.nameEn.isNotBlank()) {
                selectedSubject.nameEn
            } else safarCleanName(selectedSubject.name)
            val subjQuizLabel = if (activeStatus == SafarQuestionStatusFilter.ALL) {
                subjDisplayName
            } else "$subjDisplayName · ${activeStatus.label}"

            val selectedChapterTriples = remember(chaptersWithQs, selectedChapterIds) {
                chaptersWithQs.filter { it.first.index in selectedChapterIds }
            }
            val selectedChapterPooledQs = remember(selectedChapterTriples) {
                selectedChapterTriples.flatMap { it.third }.distinctBy { it.id }
            }
            val selectedChapterPooledPyqs = remember(selectedChapterTriples, bank, selectedSubject.index, activeStatus, progress.attempts, progress.bookmarks, progress.known) {
                selectedChapterTriples
                    .flatMap { (ch, allChQs, _) ->
                        findRelatedPyqsForChapter(bank, selectedSubject.index, ch, allChQs)
                            .filter { matchesStatusFilter(it, activeStatus, progress, selectedSubject.name, ch.name, isPyqVault = true) }
                    }
                    .distinctBy { it.id }
            }

            fun toggleChapterSelection(chIdx: Int) {
                selectedChapterIds = if (chIdx in selectedChapterIds) {
                    val next = selectedChapterIds - chIdx
                    if (next.isEmpty()) multiSelectChaptersMode = false
                    next
                } else {
                    multiSelectChaptersMode = true
                    selectedChapterIds + chIdx
                }
            }

            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 760.dp)
                        .align(Alignment.CenterHorizontally)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = SafarColors.Card,
                        border = BorderStroke(1.dp, SafarColors.Border),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                selectedSubjectIndex = -1
                                searchQuery = ""
                            }
                            .testTag("seekhein_back_btn"),
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                                contentDescription = "Back to subjects",
                                tint = SafarColors.Ink,
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = safarCleanName(selectedSubject.name),
                            color = SafarColors.Ink,
                            fontSize = (18.5f * zoom).sp,
                            fontWeight = FontWeight.Black,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (selectedSubject.nameEn.isNotBlank()) {
                            Text(
                                text = selectedSubject.nameEn,
                                color = SafarColors.Muted,
                                fontSize = 12.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    if (subjectFilteredQs.isNotEmpty()) {
                        SafarToolPill(
                            label = "Practice All",
                            highlight = true,
                            tag = "seekhein_ch_practice_all_header",
                            onClick = { onPracticeChapter(subjQuizLabel, subjectFilteredQs) },
                        )
                    }
                }

                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .widthIn(max = 760.dp)
                        .align(Alignment.CenterHorizontally),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 4.dp,
                        bottom = if (selectedChapterIds.isNotEmpty()) 112.dp else 28.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item(key = "sk_ch_mode_switch") {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = SafarColors.Card,
                            border = BorderStroke(1.dp, SafarColors.Border),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(4.dp),
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                listOf(0 to "Chapters", 1 to "Levels").forEach { (idx, label) ->
                                    val selected = viewMode == idx
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .minimumInteractiveComponentSize()
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(if (selected) SafarColors.Accent else SafarColors.Card)
                                            .clickable {
                                                viewMode = idx
                                                if (idx == 1) {
                                                    multiSelectChaptersMode = false
                                                    selectedChapterIds = emptySet()
                                                }
                                            }
                                            .padding(vertical = 8.dp)
                                            .testTag(if (idx == 0) "seekhein_mode_chapters" else "seekhein_mode_levels"),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = label,
                                            color = if (selected) SafarColors.AccentInk else SafarColors.Ink,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    item(key = "sk_ch_search") {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text("Search chapters or levels…", color = SafarColors.Muted, fontSize = 14.sp) },
                            leadingIcon = {
                                Icon(Icons.Rounded.Search, contentDescription = "Search", tint = SafarColors.Muted)
                            },
                            trailingIcon = if (searchQuery.isNotEmpty()) {
                                {
                                    Icon(
                                        Icons.Rounded.Close,
                                        contentDescription = "Clear",
                                        tint = SafarColors.Muted,
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .clickable { searchQuery = "" },
                                    )
                                }
                            } else null,
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = SafarColors.Card,
                                unfocusedContainerColor = SafarColors.Card,
                                focusedBorderColor = SafarColors.Accent,
                                unfocusedBorderColor = SafarColors.Border,
                                focusedTextColor = SafarColors.Ink,
                                unfocusedTextColor = SafarColors.Ink,
                                cursorColor = SafarColors.Accent,
                            ),
                            modifier = Modifier.fillMaxWidth().testTag("seekhein_ch_search_input"),
                        )
                    }

                    item(key = "sk_ch_filters") {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            SafarStatusFilterBar(
                                selected = activeStatus,
                                onSelect = ::setStatus,
                                label = "Status",
                                tagPrefix = "seekhein_ch_status",
                            )
                            SafarQuizCountBar(
                                selectedCount = quizCount,
                                onSelectCount = onUpdateQuizCount,
                                label = "Questions per Practice",
                                tagPrefix = "seekhein_ch_qcnt",
                            )
                        }
                    }

                    if (subjectFilteredQs.isNotEmpty()) {
                        item(key = "sk_ch_summary") {
                            val subjTotal = subjectAllQs.size.coerceAtLeast(1)
                            val subjPct = ((subjectAllSolved * 100f) / subjTotal).roundToInt()
                            val summaryLeft = if (activeStatus == SafarQuestionStatusFilter.ALL) {
                                "${chaptersWithQs.size} chapters · ${subjectFilteredQs.size} Q"
                            } else {
                                "${chaptersWithQs.size} chapters · ${subjectFilteredQs.size} ${activeStatus.label}"
                            }
                            val summaryRight = if (activeStatus == SafarQuestionStatusFilter.ALL) {
                                "$subjectAllSolved solved ($subjPct%)"
                            } else {
                                "$subjectAllSolved/${subjectAllQs.size} solved ($subjPct%)"
                            }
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
                                            text = summaryLeft,
                                            color = SafarColors.Ink,
                                            fontSize = (15f * zoom).sp,
                                            fontWeight = FontWeight.ExtraBold,
                                        )
                                        Text(
                                            text = summaryRight,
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
                                                    multiSelectChaptersMode = !multiSelectChaptersMode
                                                    if (!multiSelectChaptersMode) selectedChapterIds = emptySet()
                                                }
                                                .testTag("seekhein_ch_multiselect_btn"),
                                        ) {
                                            Box(
                                                modifier = Modifier.padding(vertical = 10.dp),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Text(
                                                    text = if (selectedChapterIds.isNotEmpty()) "Selected (${selectedChapterIds.size})"
                                                    else if (multiSelectChaptersMode) "Done Selecting"
                                                    else "Multi-Select",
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
                                                    onPracticeChapter(subjQuizLabel, subjectFilteredQs)
                                                }
                                                .testTag("seekhein_ch_practice_mixed"),
                                        ) {
                                            Box(
                                                modifier = Modifier.padding(vertical = 10.dp),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Text(
                                                    text = "Practice Mixed (${formatQuizCountLabel(subjectFilteredQs.size, quizCount)})",
                                                    color = SafarColors.AccentInk,
                                                    fontSize = (13.5f * zoom).sp,
                                                    fontWeight = FontWeight.ExtraBold,
                                                )
                                            }
                                        }
                                    }
                                    if (multiSelectChaptersMode) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .horizontalScroll(rememberScrollState()),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            SafarToolPill(
                                                label = "Select All (${chaptersWithQs.size})",
                                                highlight = selectedChapterIds.size == chaptersWithQs.size,
                                                tag = "seekhein_ch_select_all",
                                                onClick = {
                                                    selectedChapterIds = chaptersWithQs.mapTo(HashSet()) { it.first.index }
                                                },
                                            )
                                            if (selectedChapterIds.isNotEmpty()) {
                                                SafarToolPill(
                                                    label = "Clear",
                                                    highlight = false,
                                                    tag = "seekhein_ch_clear",
                                                    onClick = { selectedChapterIds = emptySet() },
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (viewMode == 1) {
                        if (filteredLevelsByWorld.isEmpty()) {
                            item(key = "sk_lvl_empty") {
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = SafarColors.Card,
                                    border = BorderStroke(1.dp, SafarColors.Border),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Column(
                                        modifier = Modifier.padding(20.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        Text(
                                            text = "No levels match '${activeStatus.label}' filter yet.",
                                            color = SafarColors.Muted,
                                            fontSize = (14.5f * zoom).sp,
                                        )
                                        if (activeStatus != SafarQuestionStatusFilter.ALL) {
                                            SafarToolPill(
                                                label = "Reset to All",
                                                highlight = true,
                                                tag = "seekhein_lvl_reset_all",
                                                onClick = { setStatus(SafarQuestionStatusFilter.ALL) },
                                            )
                                        }
                                    }
                                }
                            }
                        } else {
                            filteredLevelsByWorld.forEach { (w, lvlPairs) ->
                                if (subjectWorlds.size > 1) {
                                    item(key = "sk_lvl_w_${w.id}") {
                                        SectionHeading(title = "${w.title} (${lvlPairs.size} levels)")
                                    }
                                }
                                itemsIndexed(lvlPairs, key = { _, pair -> "sk_lvl_${pair.first.id}" }) { _, (lvl, filteredQs) ->
                                    val stars = maxOf(
                                        progress.safarStars[lvl.id] ?: 0,
                                        safarDerivedStars(lvl, progress),
                                    )
                                    val starsStr = "★".repeat(stars) + "☆".repeat((3 - stars).coerceAtLeast(0))
                                    val quizTitle = if (activeStatus == SafarQuestionStatusFilter.ALL) {
                                        lvl.chapterTitle
                                    } else {
                                        "${lvl.chapterTitle} · ${activeStatus.label}"
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(16.dp),
                                        color = SafarColors.Card,
                                        border = BorderStroke(1.dp, SafarColors.Border),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("seekhein_lvl_card_${lvl.id}"),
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
                                                    text = "Level ${lvl.levelNumber} · ${lvl.chapterTitle}",
                                                    color = SafarColors.Ink,
                                                    fontSize = (15f * zoom).sp,
                                                    fontWeight = FontWeight.Bold,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f).padding(end = 8.dp),
                                                )
                                                Text(
                                                    text = starsStr,
                                                    color = if (stars > 0) SafarColors.Gold else SafarColors.Muted,
                                                    fontSize = 14.sp,
                                                    fontWeight = FontWeight.Bold,
                                                )
                                            }
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Text(
                                                    text = if (activeStatus == SafarQuestionStatusFilter.ALL) {
                                                        "${lvl.questions.size} Qs"
                                                    } else {
                                                        "${filteredQs.size} of ${lvl.questions.size} Qs (${activeStatus.label})"
                                                    },
                                                    color = SafarColors.Muted,
                                                    fontSize = 12.5.sp,
                                                )
                                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                    SafarToolPill(
                                                        label = "Read (${filteredQs.size})",
                                                        highlight = false,
                                                        onClick = {
                                                            if (onReadLevel != null) {
                                                                onReadLevel(lvl, activeStatus)
                                                            } else {
                                                                onReadChapter(selectedSubject.index, lvl.chapterIndex, activeStatus)
                                                            }
                                                        },
                                                        tag = "seekhein_lvl_read_${lvl.id}",
                                                    )
                                                    SafarToolPill(
                                                        label = "Quiz (${filteredQs.size})",
                                                        highlight = true,
                                                        onClick = { onPracticeChapter(quizTitle, filteredQs) },
                                                        tag = "seekhein_lvl_quiz_${lvl.id}",
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    } else if (chaptersWithQs.isEmpty()) {
                        item(key = "sk_ch_empty") {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = SafarColors.Card,
                                border = BorderStroke(1.dp, SafarColors.Border),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(20.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Text(
                                        text = "No chapters match '${activeStatus.label}' filter yet.",
                                        color = SafarColors.Muted,
                                        fontSize = (14.5f * zoom).sp,
                                    )
                                    if (activeStatus != SafarQuestionStatusFilter.ALL) {
                                        SafarToolPill(
                                            label = "Reset to All",
                                            highlight = true,
                                            tag = "seekhein_ch_reset_all",
                                            onClick = { setStatus(SafarQuestionStatusFilter.ALL) },
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        val chapterGroups = resolveSubjectGroups(
                            subj = selectedSubject,
                            items = chaptersWithQs,
                            chapterOf = { it.first },
                            questionsOf = { it.third },
                            isSolved = { isQuestionAttempted(it.id, progress) },
                        )
                        val visibleGroupIds = chapterGroups.mapTo(HashSet()) { it.id }
                        val firstGroupId = chapterGroups.firstOrNull()?.id
                        val activeExpandedIds = when {
                            q.isNotEmpty() -> visibleGroupIds
                            userToggledGroups == null -> setOfNotNull(firstGroupId)
                            else -> userToggledGroups!!.intersect(visibleGroupIds)
                                .ifEmpty { setOfNotNull(firstGroupId) }
                        }
                        val chapterOrderMap = HashMap<Int, Int>(chaptersWithQs.size)
                        var orderCounter = 1
                        chapterGroups.forEach { grp ->
                            grp.items.forEach { triple ->
                                chapterOrderMap[triple.first.index] = orderCounter++
                            }
                        }

                        itemsIndexed(
                            chapterGroups,
                            key = { _, grp -> "sk_grp_${selectedSubject.index}_${grp.id}" },
                        ) { gIdx, grp ->
                            val isExpanded = grp.id in activeExpandedIds
                            val grpTitle = grp.displayTitle(lang)
                            val grpSub = grp.displaySubtitle(lang)
                            val chCountLbl = if (grp.items.size == 1) "1 chapter" else "${grp.items.size} chapters"
                            val fullGrp = fullGroupById[grp.id]
                            val grpSolved = fullGrp?.solvedCount ?: grp.solvedCount
                            val grpTotal = fullGrp?.questions?.size ?: grp.questions.size
                            val grpPct = fullGrp?.progressPct ?: grp.progressPct
                            val grpCountLbl = if (activeStatus == SafarQuestionStatusFilter.ALL) {
                                "$chCountLbl · ${grp.questions.size} Q"
                            } else {
                                "$chCountLbl · ${grp.questions.size} ${activeStatus.label}"
                            }
                            val grpChIndices = grp.items.mapTo(HashSet()) { it.first.index }
                            val allGrpSelected = grpChIndices.isNotEmpty() && grpChIndices.all { it in selectedChapterIds }
                            val grpQuizLabel = buildString {
                                append(subjDisplayName)
                                append(" · ")
                                append(grpTitle)
                                if (activeStatus != SafarQuestionStatusFilter.ALL) append(" · ${activeStatus.label}")
                            }

                            SafarExpandableGroupCard(
                                groupId = "sk_${grp.id}",
                                orderNo = gIdx + 1,
                                title = grpTitle,
                                subtitle = grpSub,
                                countLabel = grpCountLbl,
                                solvedCount = grpSolved,
                                totalQuestions = grpTotal,
                                progressPct = grpPct,
                                expanded = isExpanded,
                                zoom = zoom,
                                onToggleExpand = {
                                    val base = activeExpandedIds.toMutableSet()
                                    if (!base.add(grp.id)) base.remove(grp.id)
                                    userToggledGroups = base
                                },
                                onPracticeGroup = {
                                    if (grp.questions.isNotEmpty()) {
                                        onPracticeChapter(grpQuizLabel, grp.questions)
                                    }
                                },
                                multiSelectActive = multiSelectChaptersMode,
                                allGroupSelected = allGrpSelected,
                                onToggleSelectGroup = {
                                    selectedChapterIds = if (allGrpSelected) {
                                        val next = selectedChapterIds - grpChIndices
                                        if (next.isEmpty()) multiSelectChaptersMode = false
                                        next
                                    } else {
                                        multiSelectChaptersMode = true
                                        selectedChapterIds + grpChIndices
                                    }
                                },
                            ) {
                                grp.items.forEach { (ch, allChQs, filteredChQs) ->
                                    val isSelected = ch.index in selectedChapterIds
                                    SeekheinChapterCard(
                                        orderNo = chapterOrderMap[ch.index] ?: 1,
                                        subject = selectedSubject,
                                        chapter = ch,
                                        allChapterQuestions = allChQs,
                                        filteredQuestions = filteredChQs,
                                        bank = bank,
                                        progress = progress,
                                        lang = lang,
                                        statusFilter = activeStatus,
                                        isSelected = isSelected,
                                        multiSelectActive = multiSelectChaptersMode,
                                        onToggleSelect = { toggleChapterSelection(ch.index) },
                                        onCardTap = {
                                            if (multiSelectChaptersMode) toggleChapterSelection(ch.index)
                                        },
                                        onRead = { onReadChapter(selectedSubject.index, ch.index, activeStatus) },
                                        onPractice = {
                                            val chTitle = safarCleanName(ch.name)
                                            val title = if (activeStatus == SafarQuestionStatusFilter.ALL) chTitle
                                            else "$chTitle · ${activeStatus.label}"
                                            onPracticeChapter(title, filteredChQs)
                                        },
                                        onPyq = {
                                            val rawPyqs = findRelatedPyqsForChapter(bank, selectedSubject.index, ch, allChQs)
                                            val pyqs = rawPyqs.filter {
                                                matchesStatusFilter(it, activeStatus, progress, selectedSubject.name, ch.name, isPyqVault = true)
                                            }
                                            if (pyqs.isNotEmpty()) {
                                                val pyqTitle = if (activeStatus == SafarQuestionStatusFilter.ALL) {
                                                    "PYQ · ${safarCleanName(ch.name)}"
                                                } else {
                                                    "PYQ · ${safarCleanName(ch.name)} · ${activeStatus.label}"
                                                }
                                                onPracticePyqForChapter(pyqTitle, pyqs)
                                            }
                                        },
                                    )
                                }
                            }
                        }
                    }

                    item(key = "sk_ch_sp") { Spacer(Modifier.height(24.dp)) }
                }
            }

            // Floating Multi-Select Start Bar for Chapters
            AnimatedVisibility(
                visible = selectedChapterIds.isNotEmpty(),
                enter = slideInVertically { it } + fadeIn(),
                exit = slideOutVertically { it } + fadeOut(),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .widthIn(max = 760.dp)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            ) {
                val targetCnt = formatQuizCountLabel(selectedChapterPooledQs.size, quizCount)
                val targetPyqCnt = formatQuizCountLabel(selectedChapterPooledPyqs.size, quizCount)
                val multiTitle = buildString {
                    append(subjDisplayName)
                    append(" · ${selectedChapterTriples.size} Chapters")
                    if (activeStatus != SafarQuestionStatusFilter.ALL) append(" · ${activeStatus.label}")
                }
                SafarMultiSelectActionBar(
                    headline = "${selectedChapterTriples.size} Chapters · ${selectedChapterPooledQs.size} Qs",
                    primaryLabel = "Practice ($targetCnt Qs)",
                    primaryTag = "seekhein_ch_start_multi",
                    onPrimaryClick = {
                        if (selectedChapterPooledQs.isNotEmpty()) {
                            onPracticeChapter(multiTitle, selectedChapterPooledQs)
                        }
                    },
                    secondaryLabel = if (selectedChapterPooledPyqs.isNotEmpty()) "PYQ ($targetPyqCnt)" else null,
                    secondaryTag = "seekhein_ch_start_multi_pyq",
                    onSecondaryClick = {
                        if (selectedChapterPooledPyqs.isNotEmpty()) {
                            onPracticePyqForChapter("PYQ · $multiTitle", selectedChapterPooledPyqs)
                        }
                    },
                    onClear = {
                        selectedChapterIds = emptySet()
                        multiSelectChaptersMode = false
                    },
                )
            }
        }
    }
}

@Composable
private fun SafarMultiSelectActionBar(
    headline: String,
    primaryLabel: String,
    primaryTag: String,
    onPrimaryClick: () -> Unit,
    secondaryLabel: String? = null,
    secondaryTag: String = "",
    onSecondaryClick: () -> Unit = {},
    onClear: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = SafarColors.Card,
        border = BorderStroke(1.5.dp, SafarColors.Accent),
        tonalElevation = 6.dp,
        shadowElevation = 8.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = SafarColors.Pill,
                border = BorderStroke(1.dp, SafarColors.Border),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = onClear)
                    .testTag("${primaryTag}_clear"),
            ) {
                Box(
                    modifier = Modifier.padding(10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Clear selection",
                        tint = SafarColors.Ink,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = headline,
                    color = SafarColors.Ink,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (!secondaryLabel.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = SafarColors.Pill,
                    border = BorderStroke(1.dp, SafarColors.Border),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(onClick = onSecondaryClick)
                        .testTag(secondaryTag),
                ) {
                    Text(
                        text = secondaryLabel,
                        color = SafarColors.Ink,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 11.dp),
                    )
                }
            }
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = SafarColors.Accent,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(onClick = onPrimaryClick)
                    .testTag(primaryTag),
            ) {
                Text(
                    text = primaryLabel,
                    color = SafarColors.AccentInk,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
                )
            }
        }
    }
}

@Composable
private fun SectionHeading(title: String) {
    Text(
        text = title,
        color = SafarColors.Accent,
        fontSize = 13.sp,
        fontWeight = FontWeight.ExtraBold,
        modifier = Modifier.padding(top = 6.dp, bottom = 2.dp),
    )
}

@Composable
private fun SeekheinSubjectCard(
    subj: SscSubject,
    filteredQs: List<SscQuestion>,
    bank: SscQuestionBank,
    progress: SscProgressSnapshot,
    lang: String,
    isSelected: Boolean,
    multiSelectActive: Boolean,
    onToggleSelect: () -> Unit,
    onPracticeDirect: () -> Unit,
    onClick: () -> Unit,
) {
    val zoom = LocalSafarZoom.current
    val allQs = remember(subj.index, bank) { bank.bySubject.getOrNull(subj.index).orEmpty() }
    val done = remember(allQs, progress.attempts) { allQs.count { isQuestionAttempted(it.id, progress) } }
    val pct = if (allQs.isNotEmpty()) ((done * 100f) / allQs.size).roundToInt() else 0
    val primaryName = if (lang == "en" && subj.nameEn.isNotBlank()) subj.nameEn else safarCleanName(subj.name)
    val secondaryName = when {
        lang == "bi" && subj.nameEn.isNotBlank() && !subj.nameEn.equals(primaryName, ignoreCase = true) -> subj.nameEn
        lang == "en" && subj.nameEn.isNotBlank() -> safarCleanName(subj.name)
        else -> ""
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = if (isSelected) SafarColors.Accent.copy(alpha = 0.08f) else SafarColors.Card,
        border = BorderStroke(if (isSelected) 1.5.dp else 1.dp, if (isSelected) SafarColors.Accent else SafarColors.Border),
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .testTag("seekhein_subj_${subj.index}"),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(onClick = onToggleSelect)
                        .padding(6.dp)
                        .testTag("seekhein_subj_check_${subj.index}"),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (isSelected) Icons.Rounded.CheckBox else Icons.Rounded.CheckBoxOutlineBlank,
                        contentDescription = if (isSelected) "Deselect $primaryName" else "Select $primaryName",
                        tint = if (isSelected) SafarColors.Accent else SafarColors.Muted,
                        modifier = Modifier.size(22.dp),
                    )
                }
                Column(
                    modifier = Modifier.weight(1f).padding(horizontal = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = primaryName,
                        color = SafarColors.Ink,
                        fontSize = (18f * zoom).sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (secondaryName.isNotBlank()) {
                        Text(
                            text = secondaryName,
                            color = SafarColors.Muted,
                            fontSize = (13f * zoom).sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Text(
                    text = "$pct%",
                    color = SafarColors.Accent,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.ExtraBold,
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
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val countLabel = if (filteredQs.size == allQs.size) {
                    "${subj.chapters.size} अध्याय · $done / ${allQs.size} सवाल"
                } else {
                    "${subj.chapters.size} अध्याय · ${filteredQs.size} match · $done/${allQs.size} solved"
                }
                Text(
                    text = countLabel,
                    color = SafarColors.Muted,
                    fontSize = (12.5f * zoom).sp,
                    modifier = Modifier.weight(1f).padding(end = 8.dp),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!multiSelectActive) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        SafarToolPill(
                            label = "Chapters",
                            highlight = false,
                            tag = "seekhein_subj_chapters_${subj.index}",
                            onClick = onClick,
                        )
                        SafarToolPill(
                            label = "Practice",
                            highlight = true,
                            tag = "seekhein_subj_practice_${subj.index}",
                            onClick = onPracticeDirect,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SeekheinChapterCard(
    orderNo: Int,
    subject: SscSubject,
    chapter: SscChapter,
    allChapterQuestions: List<SscQuestion>,
    filteredQuestions: List<SscQuestion>,
    bank: SscQuestionBank,
    progress: SscProgressSnapshot,
    lang: String,
    statusFilter: SafarQuestionStatusFilter = SafarQuestionStatusFilter.ALL,
    isSelected: Boolean,
    multiSelectActive: Boolean,
    onToggleSelect: () -> Unit,
    onCardTap: () -> Unit,
    onRead: () -> Unit,
    onPractice: () -> Unit,
    onPyq: () -> Unit,
) {
    val zoom = LocalSafarZoom.current
    val done = remember(allChapterQuestions, progress.attempts) {
        allChapterQuestions.count { isQuestionAttempted(it.id, progress) }
    }
    val pct = if (allChapterQuestions.isNotEmpty()) ((done * 100f) / allChapterQuestions.size).roundToInt() else 0
    val pyqCount = remember(subject.index, chapter.index, allChapterQuestions.size, statusFilter, progress.attempts, progress.bookmarks, progress.known) {
        findRelatedPyqsForChapter(bank, subject.index, chapter, allChapterQuestions)
            .count { matchesStatusFilter(it, statusFilter, progress, subject.name, chapter.name, isPyqVault = true) }
    }
    val chHi = safarCleanName(chapter.name)
    val primaryTitle = if (lang == "en" && chapter.nameEn.isNotBlank()) chapter.nameEn else chHi
    val secondaryTitle = when {
        lang == "bi" && chapter.nameEn.isNotBlank() && !chapter.nameEn.equals(chHi, ignoreCase = true) -> chapter.nameEn
        lang == "en" && chapter.nameEn.isNotBlank() -> chHi
        else -> ""
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = if (isSelected) SafarColors.Accent.copy(alpha = 0.08f) else SafarColors.Card,
        border = BorderStroke(if (isSelected) 1.5.dp else 1.dp, if (isSelected) SafarColors.Accent else SafarColors.Border),
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (multiSelectActive) Modifier.clip(RoundedCornerShape(18.dp)).clickable(onClick = onCardTap)
                else Modifier
            )
            .testTag("seekhein_ch_${subject.index}_${chapter.index}"),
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
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(onClick = onToggleSelect)
                        .padding(6.dp)
                        .testTag("seekhein_ch_check_${subject.index}_${chapter.index}"),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (isSelected) Icons.Rounded.CheckBox else Icons.Rounded.CheckBoxOutlineBlank,
                        contentDescription = if (isSelected) "Deselect $primaryTitle" else "Select $primaryTitle",
                        tint = if (isSelected) SafarColors.Accent else SafarColors.Muted,
                        modifier = Modifier.size(22.dp),
                    )
                }
                Column(
                    modifier = Modifier.weight(1f).padding(horizontal = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = "$orderNo. $primaryTitle",
                        color = SafarColors.Ink,
                        fontSize = (17.5f * zoom).sp,
                        lineHeight = (24f * zoom).sp,
                        fontWeight = FontWeight.Bold,
                    )
                    if (secondaryTitle.isNotBlank()) {
                        Text(
                            text = secondaryTitle,
                            color = SafarColors.Muted,
                            fontSize = (13f * zoom).sp,
                        )
                    }
                }
                Text(
                    text = if (filteredQuestions.size == allChapterQuestions.size) {
                        "$done/${allChapterQuestions.size}"
                    } else "${filteredQuestions.size} match · $done/${allChapterQuestions.size}",
                    color = SafarColors.Muted,
                    fontSize = 12.5.sp,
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
                        .fillMaxWidth((pct / 100f).coerceIn(0f, 1f))
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(999.dp))
                        .background(SafarColors.Accent),
                )
            }

            // 3 clear chapter actions: पढ़ें | Practice | PYQ
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ChapterActionButton(
                    icon = Icons.Rounded.MenuBook,
                    label = "पढ़ें",
                    primary = true,
                    tag = "ch_read_${subject.index}_${chapter.index}",
                    onClick = onRead,
                    modifier = Modifier.weight(1f),
                )
                ChapterActionButton(
                    icon = Icons.Rounded.PlayArrow,
                    label = "Practice",
                    primary = false,
                    tag = "ch_prac_${subject.index}_${chapter.index}",
                    onClick = onPractice,
                    modifier = Modifier.weight(1f),
                )
                ChapterActionButton(
                    icon = Icons.Rounded.HistoryEdu,
                    label = if (pyqCount > 0) "PYQ ($pyqCount)" else "PYQ",
                    primary = false,
                    enabled = pyqCount > 0,
                    tag = "ch_pyq_${subject.index}_${chapter.index}",
                    onClick = onPyq,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun ChapterActionButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    primary: Boolean,
    enabled: Boolean = true,
    tag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = when {
            !enabled -> SafarColors.Pill.copy(alpha = 0.5f)
            primary -> SafarColors.Accent
            else -> SafarColors.Pill
        },
        border = if (primary) null else BorderStroke(1.dp, SafarColors.Border),
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(12.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .testTag(tag),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = when {
                    !enabled -> SafarColors.Muted.copy(alpha = 0.5f)
                    primary -> SafarColors.AccentInk
                    else -> SafarColors.Accent
                },
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = label,
                color = when {
                    !enabled -> SafarColors.Muted.copy(alpha = 0.5f)
                    primary -> SafarColors.AccentInk
                    else -> SafarColors.Ink
                },
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
