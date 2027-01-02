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
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.LaunchedEffect
import com.example.data.ssc.SscEnglishEntry
import com.example.data.ssc.SscProgressSnapshot
import com.example.data.ssc.SscQuestion
import com.example.data.ssc.SscQuestionBank
import kotlin.math.roundToInt

/**
 * Exact Mera Safar v32 Flashcards screen (`cards()`):
 * - Header: "Flashcard n/N"
 * - Prompt card
 * - "जवाब देखें" reveal button
 * - Answer + Explanation card
 * - "दोबारा" (wrong/retry) and "आता है" (known) action row
 */
@Composable
fun SafarFlashcardsScreen(
    worlds: List<SafarWorld>,
    bank: SscQuestionBank,
    progress: SscProgressSnapshot,
    lang: String = "hi",
    onToggleLang: () -> Unit = {},
    onRecordResult: (qid: String, isCorrect: Boolean) -> Unit,
    onBack: () -> Unit,
) {
    val zoom = LocalSafarZoom.current
    var selectedWorldId by remember { mutableStateOf<String?>(null) }

    val cardPool = remember(selectedWorldId, bank, progress.memory, progress.bookmarks, worlds) {
        val base = if (selectedWorldId == null) {
            bank.allQuestions
        } else {
            val w = worlds.firstOrNull { it.id == selectedWorldId }
            if (w != null) bank.bySubject.getOrNull(w.subjectIndex).orEmpty() else bank.allQuestions
        }
        val wrong = base.filter { q ->
            val m = progress.memory[q.id]
            m != null && m.wrong > 0 && m.box < 3
        }
        val wrongIds = wrong.map { it.id }.toSet()
        val now = System.currentTimeMillis()
        val due = base.filter { q ->
            if (q.id in wrongIds) return@filter false
            val srs = progress.srsBoxes[q.id]
            if (srs != null) srs.nextDueTs <= now
            else {
                val m = progress.memory[q.id]
                m != null && (m.box == 0 || m.wrong > 0)
            }
        }
        val saved = base.filter { it.id in progress.bookmarks }
        val fresh = base.filter { it.id !in progress.attempts }
        val merged = (wrong + due + saved + fresh + base).distinctBy { it.id }
        merged.take(40)
    }

    var cardIdx by remember(selectedWorldId) { mutableIntStateOf(0) }
    var revealed by remember(cardIdx, selectedWorldId) { mutableStateOf(false) }
    var sessionDone by remember(selectedWorldId) { mutableIntStateOf(0) }
    var sessionKnown by remember(selectedWorldId) { mutableIntStateOf(0) }

    val current = cardPool.getOrNull(cardIdx)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SafarColors.Bg)
            .statusBarsPadding(),
    ) {
        SafarStickyHeader(
            title = if (cardPool.isEmpty()) "Flashcards" else "Flashcard ${cardIdx + 1}/${cardPool.size}",
            onBack = onBack,
            trailing = {
                SafarToolPill(
                    label = when (lang) { "en" -> "EN"; "bi" -> "HI+EN"; else -> "HI" },
                    highlight = lang != "hi",
                    tag = "flash_lang_toggle",
                    onClick = onToggleLang,
                )
            },
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .widthIn(max = 600.dp)
                .align(Alignment.CenterHorizontally)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Optional subject chip row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SafarToolPill(
                    label = "सभी (Smart)",
                    highlight = selectedWorldId == null,
                    tag = "flash_filter_all",
                    onClick = { selectedWorldId = null },
                )
                worlds.take(12).forEach { w ->
                    SafarToolPill(
                        label = w.title,
                        highlight = selectedWorldId == w.id,
                        tag = "flash_filter_${w.id}",
                        onClick = { selectedWorldId = w.id },
                    )
                }
            }

            // Progress strip
            if (cardPool.isNotEmpty()) {
                val frac = ((cardIdx + 1).toFloat() / cardPool.size.toFloat()).coerceIn(0f, 1f)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(SafarColors.SegTrack),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(frac)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(999.dp))
                            .background(SafarColors.Accent),
                    )
                }
            }

            if (current == null) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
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
                            text = if (sessionDone > 0) "बहुत बढ़िया! $sessionKnown/$sessionDone सही" else "अभी कोई कार्ड नहीं",
                            color = SafarColors.Ink,
                            fontSize = (20f * zoom).sp,
                            fontWeight = FontWeight.ExtraBold,
                            textAlign = TextAlign.Center,
                        )
                        Text(
                            text = "फिर से अभ्यास करने के लिए नीचे टैप करें।",
                            color = SafarColors.Muted,
                            fontSize = (14f * zoom).sp,
                            textAlign = TextAlign.Center,
                        )
                        SafarWhitePillButton(
                            text = "दोबारा शुरू करें",
                            tag = "flash_restart_btn",
                            onClick = {
                                cardIdx = 0
                                sessionDone = 0
                                sessionKnown = 0
                                revealed = false
                            },
                        )
                    }
                }
            } else {
                // Prompt card
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = SafarColors.Card,
                    border = BorderStroke(1.dp, SafarColors.Border),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("flash_prompt_card"),
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        val tagText = buildString {
                            if (current.topicName.isNotBlank()) append(current.topicName)
                            else if (current.sectionLabel.isNotBlank()) append(current.sectionLabel)
                            if (current.isPyq) {
                                if (isNotEmpty()) append(" · ")
                                append("PYQ")
                            }
                        }
                        if (tagText.isNotBlank()) {
                            Text(
                                text = tagText,
                                color = SafarColors.Accent,
                                fontSize = (12.5f * zoom).sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        val enEntry = bank.englishMap[current.id]
                        val mainPrompt = if (lang == "en" && !enEntry?.prompt.isNullOrBlank()) enEntry!!.prompt else current.prompt
                        val secPrompt = if (lang == "bi" && !enEntry?.prompt.isNullOrBlank() && enEntry!!.prompt != mainPrompt) enEntry.prompt else null
                        Text(
                            text = mainPrompt,
                            color = SafarColors.Ink,
                            fontSize = (19f * zoom).sp,
                            lineHeight = (27f * zoom).sp,
                            fontWeight = FontWeight.Bold,
                        )
                        if (!secPrompt.isNullOrBlank()) {
                            Text(
                                text = secPrompt,
                                color = SafarColors.Muted,
                                fontSize = (14.5f * zoom).sp,
                                lineHeight = (21f * zoom).sp,
                            )
                        }
                    }
                }

                if (!revealed) {
                    SafarWhitePillButton(
                        text = "जवाब देखें",
                        tag = "flash_reveal_btn",
                        onClick = { revealed = true },
                    )
                } else {
                    val enEntry = bank.englishMap[current.id]
                    val ansText = if (lang == "en" && !enEntry?.answer.isNullOrBlank()) {
                        enEntry!!.answer
                    } else {
                        current.correctAnswer
                    }
                    val secAns = if (lang == "bi" && !enEntry?.answer.isNullOrBlank() && enEntry!!.answer != ansText) enEntry.answer else null
                    val expRaw = current.explanation.ifBlank { current.detail }
                    val expText = if (lang == "en" && !enEntry?.explanation.isNullOrBlank()) enEntry!!.explanation else expRaw
                    val secExp = if (lang == "bi" && !enEntry?.explanation.isNullOrBlank() && enEntry!!.explanation != expText) enEntry.explanation else null

                    // Answer & explanation card
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = SafarColors.OkDark,
                        border = BorderStroke(1.2.dp, SafarColors.OkOutline),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("flash_answer_card"),
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = "✅ $ansText",
                                color = SafarColors.OkOutline,
                                fontSize = (17.5f * zoom).sp,
                                fontWeight = FontWeight.ExtraBold,
                            )
                            if (!secAns.isNullOrBlank()) {
                                Text(
                                    text = secAns,
                                    color = SafarColors.Ink,
                                    fontSize = (14.5f * zoom).sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                            if (expText.isNotBlank()) {
                                Text(
                                    text = expText,
                                    color = SafarColors.Ink,
                                    fontSize = (14.5f * zoom).sp,
                                    lineHeight = (21f * zoom).sp,
                                )
                            }
                            if (!secExp.isNullOrBlank()) {
                                Text(
                                    text = secExp,
                                    color = SafarColors.Muted,
                                    fontSize = (13.5f * zoom).sp,
                                    lineHeight = (20f * zoom).sp,
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = SafarColors.BadDark,
                            border = BorderStroke(1.2.dp, SafarColors.BadOutline),
                            modifier = Modifier
                                .weight(1f)
                                .height(56.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .clickable {
                                    onRecordResult(current.id, false)
                                    sessionDone += 1
                                    cardIdx += 1
                                }
                                .testTag("flash_again_btn"),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = "दोबारा",
                                    color = SafarColors.BadOutline,
                                    fontSize = (16f * zoom).sp,
                                    fontWeight = FontWeight.ExtraBold,
                                )
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = SafarColors.OkDark,
                            border = BorderStroke(1.2.dp, SafarColors.OkOutline),
                            modifier = Modifier
                                .weight(1f)
                                .height(56.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .clickable {
                                    onRecordResult(current.id, true)
                                    sessionDone += 1
                                    sessionKnown += 1
                                    cardIdx += 1
                                }
                                .testTag("flash_know_btn"),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = "आता है",
                                    color = SafarColors.OkOutline,
                                    fontSize = (16f * zoom).sp,
                                    fontWeight = FontWeight.ExtraBold,
                                )
                            }
                        }
                    }
                }
            }

            if (sessionDone > 0 && current != null) {
                Text(
                    text = "इस सेशन में: $sessionKnown/$sessionDone आता है",
                    color = SafarColors.Muted,
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                )
            }

            Spacer(Modifier.height(92.dp))
        }
    }
}

/**
 * Exact Mera Safar v32 Chapter Read screen (`reader()` + `study()`):
 *   1. Subject list
 *   2. Chapter list with `%` completion progress bar
 *   3. Read view (15 questions per page with ✅ answer + explanation, "Read More", and "▶ Practice")
 */
@Composable
fun SafarChapterReadScreen(
    worlds: List<SafarWorld>,
    bank: SscQuestionBank,
    progress: SscProgressSnapshot,
    lang: String = "bi",
    initialSubjectIndex: Int = -1,
    initialChapterIndex: Int = -1,
    initialStatusFilter: SafarQuestionStatusFilter = SafarQuestionStatusFilter.ALL,
    overrideQuestions: List<SscQuestion>? = null,
    overrideTitle: String? = null,
    englishLookup: (String) -> SscEnglishEntry? = { bank.englishMap[it] },
    showTopHeader: Boolean = true,
    onToggleLang: () -> Unit = {},
    onChapterOpened: (subjectIndex: Int, chapterIndex: Int) -> Unit = { _, _ -> },
    onTranslateBatch: (List<String>) -> Unit = {},
    isBatchTranslating: Boolean = false,
    onPracticeChapter: (title: String, questions: List<SscQuestion>) -> Unit,
    onToggleBookmark: (String) -> Unit,
    onBack: () -> Unit,
) {
    val zoom = LocalSafarZoom.current
    val speech = rememberSafarSpeechController()
    var selectedWorld by remember(initialSubjectIndex, worlds) {
        mutableStateOf(
            if (initialSubjectIndex >= 0) worlds.firstOrNull { it.subjectIndex == initialSubjectIndex } else null
        )
    }
    var selectedChapter by remember(initialSubjectIndex, initialChapterIndex, overrideQuestions, overrideTitle, bank) {
        val initialCh = when {
            !overrideQuestions.isNullOrEmpty() -> {
                Triple(
                    initialChapterIndex.coerceAtLeast(0),
                    overrideTitle?.takeIf { it.isNotBlank() } ?: "Level Reading",
                    overrideQuestions,
                )
            }
            initialSubjectIndex >= 0 && initialChapterIndex >= 0 -> {
                val chQs = bank.byChapter.getOrNull(initialSubjectIndex)?.getOrNull(initialChapterIndex).orEmpty()
                if (chQs.isNotEmpty()) {
                    val chName = bank.subjects.getOrNull(initialSubjectIndex)
                        ?.chapters?.getOrNull(initialChapterIndex)?.name
                        ?: "Chapter ${initialChapterIndex + 1}"
                    Triple(initialChapterIndex, chName, chQs)
                } else null
            }
            else -> null
        }
        mutableStateOf<Triple<Int, String, List<SscQuestion>>?>(initialCh)
    }
    var statusFilter by remember(initialSubjectIndex, initialChapterIndex, initialStatusFilter) {
        mutableStateOf(initialStatusFilter)
    }
    var visibleCount by remember(selectedChapter, statusFilter) { mutableIntStateOf(15) }

    val activeSubjectIndex = selectedWorld?.subjectIndex ?: initialSubjectIndex
    val activeSubjectObj = remember(activeSubjectIndex, bank) {
        if (activeSubjectIndex >= 0) bank.subjects.getOrNull(activeSubjectIndex) else null
    }
    val filteredChapterQs = remember(
        selectedChapter,
        statusFilter,
        activeSubjectObj,
        progress.attempts,
        progress.bookmarks,
        progress.known,
    ) {
        val ch = selectedChapter ?: return@remember emptyList()
        val sName = activeSubjectObj?.name.orEmpty()
        val isVault = activeSubjectObj?.isPyqVault ?: false
        ch.third.filter {
            matchesStatusFilter(it, statusFilter, progress, sName, ch.second, isVault)
        }
    }

    LaunchedEffect(selectedWorld?.subjectIndex, selectedChapter?.first) {
        val si = selectedWorld?.subjectIndex ?: initialSubjectIndex
        val gi = selectedChapter?.first
        if (si >= 0 && gi != null && gi >= 0) {
            onChapterOpened(si, gi)
        }
    }

    val isDirectOpen = !overrideQuestions.isNullOrEmpty() || (initialSubjectIndex >= 0 && initialChapterIndex >= 0)
    val handleBack = {
        speech.stop()
        when {
            selectedChapter != null && !isDirectOpen -> selectedChapter = null
            selectedWorld != null && initialSubjectIndex < 0 -> selectedWorld = null
            else -> onBack()
        }
    }

    BackHandler(enabled = showTopHeader || selectedChapter != null || selectedWorld != null) {
        handleBack()
    }

    val headerTitle = when {
        selectedChapter != null -> selectedChapter!!.second
        selectedWorld != null -> selectedWorld!!.title
        else -> "अध्याय पढ़ें"
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SafarColors.Bg)
            .then(if (showTopHeader) Modifier.statusBarsPadding() else Modifier),
    ) {
        if (showTopHeader || selectedWorld != null || selectedChapter != null) {
            SafarStickyHeader(
                title = headerTitle,
                onBack = handleBack,
                trailing = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        if (speech.isSpeaking) {
                            SafarToolPill(
                                label = "⏹",
                                highlight = true,
                                tag = "chapter_read_stop_audio",
                                onClick = { speech.stop() },
                            )
                        }
                        SafarToolPill(
                            label = when (lang) { "en" -> "EN"; "bi" -> "HI+EN"; else -> "HI" },
                            highlight = lang != "hi",
                            tag = "chapter_read_lang_btn",
                            onClick = onToggleLang,
                        )
                        if (selectedChapter != null && filteredChapterQs.isNotEmpty()) {
                            SafarToolPill(
                                label = "▶ Test (${filteredChapterQs.size})",
                                highlight = true,
                                tag = "chapter_read_practice_btn",
                                onClick = {
                                    val ch = selectedChapter ?: return@SafarToolPill
                                    val quizTitle = if (statusFilter == SafarQuestionStatusFilter.ALL) {
                                        ch.second
                                    } else {
                                        "${ch.second} · ${statusFilter.label}"
                                    }
                                    onPracticeChapter(quizTitle, filteredChapterQs)
                                },
                            )
                        }
                    }
                },
            )
        }

        when {
            // Level 1: Subject List
            selectedWorld == null -> {
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .widthIn(max = 620.dp)
                        .align(Alignment.CenterHorizontally),
                    contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 8.dp, bottom = 104.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    itemsIndexed(worlds, key = { _, w -> w.id }) { _, world ->
                        val subjectQs = bank.bySubject.getOrNull(world.subjectIndex).orEmpty()
                        val done = subjectQs.count { it.id in progress.attempts }
                        val pct = if (subjectQs.isNotEmpty()) ((done * 100f) / subjectQs.size).roundToInt() else 0
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = SafarColors.Card,
                            border = BorderStroke(1.dp, SafarColors.Border),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .clickable { selectedWorld = world }
                                .testTag("read_world_${world.id}"),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(3.dp),
                                ) {
                                    Text(
                                        text = world.title,
                                        color = SafarColors.Ink,
                                        fontSize = (16f * zoom).sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = "$done / ${world.totalQuestions} सवाल पढ़े/हल ($pct%)",
                                        color = SafarColors.Muted,
                                        fontSize = (12.5f * zoom).sp,
                                    )
                                }
                                Text(
                                    text = "›",
                                    color = SafarColors.Accent,
                                    fontSize = 24.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                }
            }

            // Level 2: Chapter List with % progress bars
            selectedChapter == null -> {
                val world = selectedWorld!!
                val chapters = remember(world, bank) {
                    val subject = bank.subjects.getOrNull(world.subjectIndex)
                    val chIndices = world.levels.map { it.chapterIndex }.distinct()
                    chIndices.mapNotNull { chIdx ->
                        val chQs = bank.byChapter.getOrNull(world.subjectIndex)?.getOrNull(chIdx).orEmpty()
                        if (chQs.isEmpty()) return@mapNotNull null
                        val chName = subject?.chapters?.getOrNull(chIdx)?.name
                            ?: world.levels.firstOrNull { it.chapterIndex == chIdx }?.chapterTitle
                            ?: "Chapter ${chIdx + 1}"
                        Triple(chIdx, chName, chQs)
                    }
                }

                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .widthIn(max = 620.dp)
                        .align(Alignment.CenterHorizontally),
                    contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 8.dp, bottom = 104.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    itemsIndexed(chapters, key = { _, ch -> ch.first }) { _, ch ->
                        val done = ch.third.count { it.id in progress.attempts }
                        val pct = if (ch.third.isNotEmpty()) ((done * 100f) / ch.third.size).roundToInt() else 0
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = SafarColors.Card,
                            border = BorderStroke(1.dp, SafarColors.Border),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .clickable { selectedChapter = ch }
                                .testTag("read_chapter_${ch.first}"),
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = ch.second,
                                        color = SafarColors.Ink,
                                        fontSize = (15.5f * zoom).sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f).padding(end = 8.dp),
                                    )
                                    Text(
                                        text = "${ch.third.size} Q · $pct%",
                                        color = SafarColors.Accent,
                                        fontSize = (12.5f * zoom).sp,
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
                                            .background(SafarColors.Mint),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Level 3: Paginated Chapter Reading Cards (15 per page + Read More + Practice)
            else -> {
                val ch = selectedChapter!!
                val slice = filteredChapterQs.take(visibleCount)
                val remaining = (filteredChapterQs.size - slice.size).coerceAtLeast(0)
                val missingEnglishIds = remember(slice, lang, progress.aiTranslations) {
                    if (lang == "hi") emptyList()
                    else slice.map { it.id }.filter { id -> englishLookup(id)?.prompt.isNullOrBlank() }
                }

                // Automatically make visible chapter questions bilingual with Gemini AI
                LaunchedEffect(ch.second, statusFilter, visibleCount, lang) {
                    if (lang != "hi" && missingEnglishIds.isNotEmpty() && !isBatchTranslating) {
                        onTranslateBatch(missingEnglishIds.take(5))
                    }
                }

                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .widthIn(max = 680.dp)
                        .align(Alignment.CenterHorizontally),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 104.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item(key = "read_status_bar") {
                        SafarStatusFilterBar(
                            selected = statusFilter,
                            onSelect = {
                                statusFilter = it
                                visibleCount = 15
                            },
                            label = if (statusFilter == SafarQuestionStatusFilter.ALL) {
                                "Filter · ${filteredChapterQs.size} Qs"
                            } else {
                                "Filter (${statusFilter.label}) · ${filteredChapterQs.size} of ${ch.third.size} Qs"
                            },
                            tagPrefix = "chapter_read_status",
                        )
                    }

                    if (filteredChapterQs.isEmpty()) {
                        item(key = "read_empty_filter") {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = SafarColors.Card,
                                border = BorderStroke(1.dp, SafarColors.Border),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(22.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Text(
                                        text = "No matching questions in '${statusFilter.label}' filter",
                                        color = SafarColors.Ink,
                                        fontSize = (15f * zoom).sp,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Text(
                                        text = "Only questions matching the selected filter are shown.",
                                        color = SafarColors.Muted,
                                        fontSize = 13.sp,
                                    )
                                    SafarToolPill(
                                        label = "Reset to All",
                                        highlight = true,
                                        tag = "chapter_read_reset_all",
                                        onClick = { statusFilter = SafarQuestionStatusFilter.ALL },
                                    )
                                }
                            }
                        }
                    }

                    if (lang != "hi" && missingEnglishIds.isNotEmpty()) {
                        item(key = "read_translate_batch") {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "${filteredChapterQs.size} Qs",
                                    color = SafarColors.Muted,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                SafarToolPill(
                                    label = if (isBatchTranslating) "AI Bilingual…" else "Translate (AI)",
                                    highlight = false,
                                    tag = "chapter_read_translate_btn",
                                    onClick = {
                                        if (!isBatchTranslating) onTranslateBatch(missingEnglishIds.take(5))
                                    },
                                )
                            }
                        }
                    }

                    itemsIndexed(slice, key = { _, q -> q.id }) { idx, q ->
                        val isSaved = q.id in progress.bookmarks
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
                                val enEntry = englishLookup(q.id)
                                val pText = if (lang == "en" && !enEntry?.prompt.isNullOrBlank()) enEntry!!.prompt else q.prompt
                                val secP = if (lang == "bi" && !enEntry?.prompt.isNullOrBlank() && !enEntry!!.prompt.equals(pText, ignoreCase = true)) enEntry.prompt else null
                                val aText = if (lang == "en" && !enEntry?.answer.isNullOrBlank()) enEntry!!.answer else q.correctAnswer
                                val secA = if (lang == "bi" && !enEntry?.answer.isNullOrBlank() && !enEntry!!.answer.equals(aText, ignoreCase = true)) enEntry.answer else null
                                val expRaw = q.explanation.ifBlank { q.detail }
                                val eText = if (lang == "en" && !enEntry?.explanation.isNullOrBlank()) enEntry!!.explanation else expRaw
                                val secE = if (lang == "bi" && !enEntry?.explanation.isNullOrBlank() && !enEntry!!.explanation.equals(eText, ignoreCase = true)) enEntry.explanation else null

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.Top,
                                ) {

                                    Column(
                                        modifier = Modifier.weight(1f).padding(end = 8.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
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
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        val speechId = "read_${q.id}"
                                        val speakingHere = speech.isSpeaking && speech.activeId == speechId
                                        val speechBody = listOf(pText, "Answer: $aText", eText.take(240)).filter { it.isNotBlank() }.joinToString(". ")
                                        SafarToolPill(
                                            label = if (speakingHere) "⏹" else "🔊",
                                            highlight = speakingHere,
                                            tag = "read_audio_${q.id}",
                                            onClick = { speech.speak(speechId, speechBody) },
                                        )
                                        Box(
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .clip(RoundedCornerShape(10.dp))
                                                .clickable { onToggleBookmark(q.id) }
                                                .padding(4.dp)
                                                .testTag("read_save_${q.id}"),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Text(
                                                text = if (isSaved) "★" else "☆",
                                                color = if (isSaved) SafarColors.Accent else SafarColors.Muted,
                                                fontSize = 21.sp,
                                            )
                                        }
                                    }
                                }
                                Text(
                                    text = "सही उत्तर: $aText" + (if (!secA.isNullOrBlank()) " / $secA" else ""),
                                    color = SafarColors.OkOutline,
                                    fontSize = (15.5f * zoom).sp,
                                    lineHeight = (22f * zoom).sp,
                                    fontWeight = FontWeight.ExtraBold,
                                )
                                if (eText.isNotBlank()) {
                                    Text(
                                        text = eText,
                                        color = SafarColors.Ink.copy(alpha = 0.88f),
                                        fontSize = (14.5f * zoom).sp,
                                        lineHeight = (21.5f * zoom).sp,
                                    )
                                }
                                if (!secE.isNullOrBlank()) {
                                    Text(
                                        text = secE,
                                        color = SafarColors.Muted,
                                        fontSize = (13.2f * zoom).sp,
                                        lineHeight = (19f * zoom).sp,
                                    )
                                }
                            }
                        }
                    }

                    if (remaining > 0) {
                        item(key = "read_more") {
                            SafarColorPillButton(
                                text = "Read More (+${remaining.coerceAtMost(15)} / $remaining बाकी)",
                                bgColor = SafarColors.Card,
                                tag = "chapter_read_more_btn",
                                onClick = { visibleCount += 15 },
                            )
                        }
                    }

                    if (filteredChapterQs.isNotEmpty()) {
                        item(key = "practice_footer") {
                            val quizTitle = if (statusFilter == SafarQuestionStatusFilter.ALL) {
                                ch.second
                            } else {
                                "${ch.second} · ${statusFilter.label}"
                            }
                            SafarWhitePillButton(
                                text = "▶ इस अध्याय का Test दें (${filteredChapterQs.size} Qs)",
                                tag = "chapter_read_practice_footer_btn",
                                onClick = { onPracticeChapter(quizTitle, filteredChapterQs) },
                            )
                        }
                    }
                }
            }
        }
    }
}
