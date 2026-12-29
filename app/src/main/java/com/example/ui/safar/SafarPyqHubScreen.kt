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
import com.example.data.ssc.SscProgressSnapshot
import com.example.data.ssc.SscQuestion
import com.example.data.ssc.SscQuestionBank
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

private fun classifyPyqCategory(subjectEn: String, isComp: Boolean): PyqCategoryTab = when {
    isComp || subjectEn.contains("Current Affairs", ignoreCase = true) -> PyqCategoryTab.CA_COMP
    subjectEn.contains("Physics", ignoreCase = true) ||
        subjectEn.contains("Chemistry", ignoreCase = true) ||
        subjectEn.contains("Biology", ignoreCase = true) -> PyqCategoryTab.SCIENCE
    else -> PyqCategoryTab.GK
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
    var selectedExam by remember { mutableStateOf(PyqExamFilter.ALL) }
    var selectedCategory by remember { mutableStateOf(PyqCategoryTab.ALL) }

    val totalPyqQuestions = remember(pyqWorlds) { pyqWorlds.sumOf { it.totalQuestions } }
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
            val examSources = buildList {
                if (subjQs.any { it.topicTag.contains("NTPC CBT-1 GL", ignoreCase = true) }) add("NTPC GL")
                if (subjQs.any { it.topicTag.contains("NTPC CBT-1 UG", ignoreCase = true) }) add("NTPC UG")
                if (subjQs.any { it.topicTag.contains("Group-D GK", ignoreCase = true) }) add("Group-D GK")
                if (subjQs.any { it.topicTag.contains("Group-D Science", ignoreCase = true) }) add("Group-D Sci")
            }
            Triple(w, subj, examQs to examSources)
        }
    }

    val visiblePool = remember(filteredCards) {
        filteredCards.flatMap { it.third.first }.distinctBy { it.id }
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
                                text = "📚 Subject-wise RRB PYQ Bank",
                                color = SafarColors.Ink,
                                fontSize = (17.5f * zoom).sp,
                                fontWeight = FontWeight.Black,
                            )
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = SafarColors.Mint.copy(alpha = 0.16f),
                            ) {
                                Text(
                                    text = "${pyqWorlds.size} विषय",
                                    color = SafarColors.Mint,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                )
                            }
                        }
                        Text(
                            text = "$totalPyqQuestions पिछले वर्षों के प्रश्न (NTPC CBT-1 GL & UG 2025 + Group-D GK & Science) सटीक व्याख्या व शिफ्ट आँकड़ों के साथ।",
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

            // Exam Filter Row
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
                                onClick = { selectedCategory = cat },
                            )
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
                        if (selectedCategory != PyqCategoryTab.ALL) append(" · ${selectedCategory.label}")
                    }
                    SafarWhitePillButton(
                        text = "▶ $quickTitle (${visiblePool.size}Q)",
                        onClick = { onStartFilteredQuiz(quickTitle, visiblePool) },
                        tag = "pyq_hub_quick_quiz_btn",
                    )
                }
            }

            // Empty state if exam+category has no overlap
            if (filteredCards.isEmpty()) {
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
                                text = "इस फ़िल्टर में कोई विषय उपलब्ध नहीं है",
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
                                .height(106.dp)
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
                                examSources.forEach { src ->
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
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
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
        }
    }
}
