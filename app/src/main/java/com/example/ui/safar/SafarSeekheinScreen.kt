package com.example.ui.safar

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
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
 * Clean Seekhein (सीखें) flow:
 *   Subject (bilingual) → Chapter (bilingual) → [पढ़ें | Practice | PYQ]
 * Zero popup overlays.
 */
@Composable
fun SafarSeekheinScreen(
    bank: SscQuestionBank,
    progress: SscProgressSnapshot,
    lang: String,
    initialSubjectIndex: Int = -1,
    onReadChapter: (subjectIndex: Int, chapterIndex: Int) -> Unit,
    onPracticeChapter: (title: String, questions: List<SscQuestion>) -> Unit,
    onPracticePyqForChapter: (title: String, questions: List<SscQuestion>) -> Unit,
) {
    val zoom = LocalSafarZoom.current
    var selectedSubjectIndex by remember(initialSubjectIndex) { mutableIntStateOf(initialSubjectIndex) }
    var searchQuery by remember { mutableStateOf("") }

    BackHandler(enabled = selectedSubjectIndex >= 0) {
        selectedSubjectIndex = -1
        searchQuery = ""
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

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SafarColors.Bg),
    ) {
        if (selectedSubject == null) {
            // Level 1: Subject List (bilingual HI + EN)
            val q = searchQuery.trim().lowercase()
            val gkList = remember(coreSubjects, q) {
                coreSubjects.filter { !it.isComp && (q.isEmpty() || it.name.lowercase().contains(q) || it.nameEn.lowercase().contains(q)) }
            }
            val compList = remember(coreSubjects, q) {
                coreSubjects.filter { it.isComp && (q.isEmpty() || it.name.lowercase().contains(q) || it.nameEn.lowercase().contains(q)) }
            }
            val pyqList = remember(pyqSubjects, q) {
                pyqSubjects.filter { q.isEmpty() || it.name.lowercase().contains(q) || it.nameEn.lowercase().contains(q) }
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 760.dp)
                    .align(Alignment.CenterHorizontally),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Learn · Subjects",
                            color = SafarColors.Ink,
                            fontSize = (22f * zoom).sp,
                            fontWeight = FontWeight.Black,
                        )
                        Text(
                            text = "Subject → Chapter → Read / Practice / PYQ",
                            color = SafarColors.Muted,
                            fontSize = (13.5f * zoom).sp,
                        )
                    }
                }

                item {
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

                if (gkList.isNotEmpty()) {
                    item {
                        SectionHeading(title = "सामान्य ज्ञान व करेंट अफेयर्स · Core GK & CA (${gkList.size})")
                    }
                    itemsIndexed(gkList, key = { _, s -> "sk_gk_${s.index}" }) { _, subj ->
                        SeekheinSubjectCard(
                            subj = subj,
                            bank = bank,
                            progress = progress,
                            lang = lang,
                            onClick = {
                                selectedSubjectIndex = subj.index
                                searchQuery = ""
                            },
                        )
                    }
                }

                if (compList.isNotEmpty()) {
                    item {
                        Spacer(Modifier.height(4.dp))
                        SectionHeading(title = "कंप्यूटर ज्ञान · Computer (${compList.size})")
                    }
                    itemsIndexed(compList, key = { _, s -> "sk_cp_${s.index}" }) { _, subj ->
                        SeekheinSubjectCard(
                            subj = subj,
                            bank = bank,
                            progress = progress,
                            lang = lang,
                            onClick = {
                                selectedSubjectIndex = subj.index
                                searchQuery = ""
                            },
                        )
                    }
                }

                if (pyqList.isNotEmpty()) {
                    item {
                        Spacer(Modifier.height(4.dp))
                        SectionHeading(title = "पिछले प्रश्न बैंक · RRB PYQ Subjects (${pyqList.size})")
                    }
                    itemsIndexed(pyqList, key = { _, s -> "sk_pyq_${s.index}" }) { _, subj ->
                        SeekheinSubjectCard(
                            subj = subj,
                            bank = bank,
                            progress = progress,
                            lang = lang,
                            onClick = {
                                selectedSubjectIndex = subj.index
                                searchQuery = ""
                            },
                        )
                    }
                }

                item { Spacer(Modifier.height(20.dp)) }
            }
        } else {
            // Level 2: Chapter List with inline पढ़ें / Practice / PYQ buttons
            val q = searchQuery.trim().lowercase()
            val chaptersWithQs = remember(selectedSubject, bank, q) {
                selectedSubject.chapters.mapNotNull { ch ->
                    val qs = bank.byChapter.getOrNull(selectedSubject.index)?.getOrNull(ch.index).orEmpty()
                    if (qs.isEmpty()) return@mapNotNull null
                    if (q.isNotEmpty() && !ch.name.lowercase().contains(q) && !ch.nameEn.lowercase().contains(q)) {
                        return@mapNotNull null
                    }
                    ch to qs
                }
            }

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
                        fontSize = (19f * zoom).sp,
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
            }

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .widthIn(max = 760.dp)
                    .align(Alignment.CenterHorizontally),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (selectedSubject.chapters.size > 6) {
                    item {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text("अध्याय खोजें…", color = SafarColors.Muted, fontSize = 14.sp) },
                            leadingIcon = {
                                Icon(Icons.Rounded.Search, contentDescription = "Search", tint = SafarColors.Muted)
                            },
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
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }

                itemsIndexed(chaptersWithQs, key = { _, pair -> "ch_${selectedSubject.index}_${pair.first.index}" }) { idx, (ch, chQs) ->
                    SeekheinChapterCard(
                        orderNo = idx + 1,
                        subject = selectedSubject,
                        chapter = ch,
                        chapterQuestions = chQs,
                        bank = bank,
                        progress = progress,
                        lang = lang,
                        onRead = { onReadChapter(selectedSubject.index, ch.index) },
                        onPractice = {
                            onPracticeChapter(
                                "${safarCleanName(ch.name)}",
                                chQs,
                            )
                        },
                        onPyq = {
                            val pyqs = findRelatedPyqsForChapter(bank, selectedSubject.index, ch, chQs)
                            if (pyqs.isNotEmpty()) {
                                onPracticePyqForChapter("PYQ · ${safarCleanName(ch.name)}", pyqs)
                            }
                        },
                    )
                }

                item { Spacer(Modifier.height(24.dp)) }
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
    bank: SscQuestionBank,
    progress: SscProgressSnapshot,
    lang: String,
    onClick: () -> Unit,
) {
    val zoom = LocalSafarZoom.current
    val qs = remember(subj.index, bank) { bank.bySubject.getOrNull(subj.index).orEmpty() }
    val done = remember(qs, progress.attempts) { qs.count { it.id in progress.attempts } }
    val pct = if (qs.isNotEmpty()) ((done * 100f) / qs.size).roundToInt() else 0
    val primaryName = if (lang == "en" && subj.nameEn.isNotBlank()) subj.nameEn else safarCleanName(subj.name)
    val secondaryName = when {
        lang == "bi" && subj.nameEn.isNotBlank() && !subj.nameEn.equals(primaryName, ignoreCase = true) -> subj.nameEn
        lang == "en" && subj.nameEn.isNotBlank() -> safarCleanName(subj.name)
        else -> ""
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = SafarColors.Card,
        border = BorderStroke(1.dp, SafarColors.Border),
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .testTag("seekhein_subj_${subj.index}"),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(
                    modifier = Modifier.weight(1f).padding(end = 10.dp),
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
            Text(
                text = "${subj.chapters.size} अध्याय · $done / ${qs.size} सवाल",
                color = SafarColors.Muted,
                fontSize = (12.5f * zoom).sp,
            )
        }
    }
}

@Composable
private fun SeekheinChapterCard(
    orderNo: Int,
    subject: SscSubject,
    chapter: SscChapter,
    chapterQuestions: List<SscQuestion>,
    bank: SscQuestionBank,
    progress: SscProgressSnapshot,
    lang: String,
    onRead: () -> Unit,
    onPractice: () -> Unit,
    onPyq: () -> Unit,
) {
    val zoom = LocalSafarZoom.current
    val done = remember(chapterQuestions, progress.attempts) {
        chapterQuestions.count { it.id in progress.attempts }
    }
    val pct = if (chapterQuestions.isNotEmpty()) ((done * 100f) / chapterQuestions.size).roundToInt() else 0
    val pyqCount = remember(subject.index, chapter.index, chapterQuestions.size) {
        findRelatedPyqsForChapter(bank, subject.index, chapter, chapterQuestions).size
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
        color = SafarColors.Card,
        border = BorderStroke(1.dp, SafarColors.Border),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("seekhein_ch_${subject.index}_${chapter.index}"),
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
                    text = "$done/${chapterQuestions.size}",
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

            // Exactly 3 clear chapter actions: पढ़ें | Practice | PYQ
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
