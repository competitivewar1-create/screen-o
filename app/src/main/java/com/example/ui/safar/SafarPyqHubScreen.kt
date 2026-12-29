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
import com.example.data.ssc.SscEnglishEntry
import com.example.data.ssc.SscProgressSnapshot
import com.example.data.ssc.SscQuestion
import com.example.data.ssc.SscQuestionBank
import com.example.data.ssc.SscSubject
import kotlin.math.roundToInt

private enum class PyqExamFilter(val label: String, val tagToken: String?) {
    ALL("सभी", null),
    NTPC_GL("NTPC CBT-1 GL", "NTPC CBT-1 GL"),
    NTPC_UG("NTPC CBT-1 UG", "NTPC CBT-1 UG"),
    GROUP_D_GK("Group-D GK", "Group-D GK"),
    GROUP_D_SCI("Group-D Science", "Group-D Science"),
}

private data class PyqSubjectCardData(
    val subject: SscSubject,
    val questions: List<SscQuestion>,
    val solvedCount: Int,
)

/**
 * Clean PYQ flow matching Mera Safar spec:
 *   Exam → साल (Year) → Subject → Direct पढ़ें (inline bilingual read) / Practice (1-tap quiz)
 * Single calm accent color, large Hindi font, zero popup dialogs.
 */
@Composable
fun SafarPyqHubScreen(
    bank: SscQuestionBank,
    pyqWorlds: List<SafarWorld>,
    progress: SscProgressSnapshot,
    lang: String,
    englishLookup: (String) -> SscEnglishEntry?,
    showBackButton: Boolean = false,
    onBack: () -> Unit = {},
    onToggleBookmark: (String) -> Unit,
    onPracticeQuestions: (title: String, questions: List<SscQuestion>) -> Unit,
    onTranslateBatch: (List<String>) -> Unit = {},
    isBatchTranslating: Boolean = false,
) {
    val zoom = LocalSafarZoom.current
    var selectedExam by remember { mutableStateOf(PyqExamFilter.ALL) }
    var selectedYear by remember { mutableStateOf("ALL") }
    var readingSubject by remember { mutableStateOf<Pair<String, List<SscQuestion>>?>(null) }
    var visibleReadCount by remember(readingSubject) { mutableIntStateOf(15) }

    BackHandler(enabled = readingSubject != null || showBackButton) {
        if (readingSubject != null) {
            readingSubject = null
        } else {
            onBack()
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

    val subjectCards = remember(pyqSubjects, bank, progress.attempts, selectedExam, effectiveYear) {
        val token = selectedExam.tagToken
        pyqSubjects.mapNotNull { subj ->
            val subjQs = bank.bySubject.getOrNull(subj.index).orEmpty()
            val filtered = subjQs.filter { q ->
                val examOk = token == null || q.topicTag.contains(token, ignoreCase = true)
                val yearOk = effectiveYear == "ALL" || extractQuestionYear(q, subj.name) == effectiveYear
                examOk && yearOk
            }
            if (filtered.isEmpty()) return@mapNotNull null
            val solved = filtered.count { it.id in progress.attempts }
            PyqSubjectCardData(subj, filtered, solved)
        }
    }

    val totalFilteredQs = remember(subjectCards) { subjectCards.sumOf { it.questions.size } }
    val totalFilteredSolved = remember(subjectCards) { subjectCards.sumOf { it.solvedCount } }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SafarColors.Bg)
            .then(if (showBackButton) Modifier.statusBarsPadding() else Modifier),
    ) {
        if (readingSubject != null) {
            val (readTitle, readQs) = readingSubject!!
            val slice = readQs.take(visibleReadCount)
            val remaining = (readQs.size - slice.size).coerceAtLeast(0)
            val missingEnglishIds = remember(slice, lang, progress.aiTranslations) {
                if (lang == "hi") emptyList()
                else slice.map { it.id }.filter { id -> englishLookup(id)?.prompt.isNullOrBlank() }
            }

            // Automatically make visible PYQ questions bilingual with Gemini AI
            LaunchedEffect(readTitle, visibleReadCount, lang) {
                if (lang != "hi" && missingEnglishIds.isNotEmpty() && !isBatchTranslating) {
                    onTranslateBatch(missingEnglishIds.take(5))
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
                            onPracticeQuestions(readTitle, readQs.take(25))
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
                if (lang != "hi" && missingEnglishIds.isNotEmpty()) {
                    item(key = "pyq_translate_batch") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "${readQs.size} PYQs",
                                color = SafarColors.Muted,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                            SafarToolPill(
                                label = if (isBatchTranslating) "AI Bilingual…" else "Translate (AI)",
                                highlight = false,
                                tag = "pyq_read_translate_btn",
                                onClick = {
                                    if (!isBatchTranslating) onTranslateBatch(missingEnglishIds.take(5))
                                },
                            )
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
                    item(key = "pyq_read_more") {
                        SafarColorPillButton(
                            text = "और पढ़ें (+${remaining.coerceAtMost(15)} / $remaining बाकी)",
                            bgColor = SafarColors.Card,
                            tag = "pyq_read_more_btn",
                            onClick = { visibleReadCount += 15 },
                        )
                    }
                }

                item(key = "pyq_read_practice_footer") {
                    SafarWhitePillButton(
                        text = "Practice शुरू करें (${readQs.size.coerceAtMost(25)} सवाल)",
                        tag = "pyq_read_practice_footer",
                        onClick = { onPracticeQuestions(readTitle, readQs.take(25)) },
                    )
                }
            }
            return@Column
        }

        if (showBackButton) {
            SafarStickyHeader(
                title = "PYQ बैंक",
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
            // Header Summary
            item(key = "pyq_header") {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "पिछले वर्षों के प्रश्न (PYQ)",
                        color = SafarColors.Ink,
                        fontSize = (22f * zoom).sp,
                        fontWeight = FontWeight.Black,
                    )
                    Text(
                        text = "Exam → साल → Subject चुनें और सीधे पढ़ें या Practice करें।",
                        color = SafarColors.Muted,
                        fontSize = (14f * zoom).sp,
                    )
                }
            }

            // Step 1: Exam
            item(key = "pyq_step_exam") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "1. Exam चुनें",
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

            // Step 2: साल (Year)
            item(key = "pyq_step_year") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "2. साल चुनें",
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
                            label = "सभी साल",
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

            // Compact filter summary + direct practice CTA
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
                                    text = "$totalFilteredQs सवाल · ${subjectCards.size} विषय",
                                    color = SafarColors.Ink,
                                    fontSize = (15f * zoom).sp,
                                    fontWeight = FontWeight.ExtraBold,
                                )
                                Text(
                                    text = "$totalFilteredSolved हल ($pct%)",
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

            // Step 3: Subject
            item(key = "pyq_step_subject_heading") {
                Text(
                    text = "3. Subject चुनें",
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
                                text = "इस फ़िल्टर में कोई PYQ नहीं मिला",
                                color = SafarColors.Ink,
                                fontSize = (15.5f * zoom).sp,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "'सभी' या दूसरा साल चुनकर देखें।",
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
                                    if (!subName.isNullOrBlank()) {
                                        Text(
                                            text = subName,
                                            color = SafarColors.Muted,
                                            fontSize = (13f * zoom).sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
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
                                    text = "${data.solvedCount} हल",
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
                                            readingSubject = filterLabel to data.questions
                                        }
                                        .testTag("pyq_read_btn_${subj.index}"),
                                ) {
                                    Box(
                                        modifier = Modifier.padding(vertical = 11.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = "पढ़ें",
                                            color = SafarColors.Ink,
                                            fontSize = (14.5f * zoom).sp,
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
                                            onPracticeQuestions(filterLabel, data.questions.shuffled().take(25))
                                        }
                                        .testTag("pyq_practice_btn_${subj.index}"),
                                ) {
                                    Box(
                                        modifier = Modifier.padding(vertical = 11.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = "Practice",
                                            color = SafarColors.AccentInk,
                                            fontSize = (14.5f * zoom).sp,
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
