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
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.ssc.SscProgressSnapshot
import com.example.data.ssc.SscQuestion
import com.example.data.ssc.SscQuestionBank
import java.text.SimpleDateFormat
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.roundToInt

private enum class HomePyqExamChip(val label: String, val tagToken: String?) {
    ALL("सभी परीक्षाएँ", null),
    NTPC_GL("NTPC CBT-1 GL", "NTPC CBT-1 GL"),
    NTPC_UG("NTPC CBT-1 UG", "NTPC CBT-1 UG"),
    GROUP_D_GK("Group-D GK", "Group-D GK"),
    GROUP_D_SCI("Group-D Science", "Group-D Science"),
}

private enum class HomePyqCatChip(val label: String) {
    ALL("सभी विषय"),
    GK("सामान्य ज्ञान"),
    SCI("विज्ञान"),
    CA_COMP("CA · कंप्यूटर"),
}

private fun classifyWebPyqCat(subjectEn: String, isComp: Boolean): HomePyqCatChip = when {
    isComp || subjectEn.contains("Current Affairs", ignoreCase = true) -> HomePyqCatChip.CA_COMP
    subjectEn.contains("Physics", ignoreCase = true) ||
        subjectEn.contains("Chemistry", ignoreCase = true) ||
        subjectEn.contains("Biology", ignoreCase = true) -> HomePyqCatChip.SCI
    else -> HomePyqCatChip.GK
}

private fun webPyqExamBadges(qs: List<SscQuestion>): List<String> = buildList {
    if (qs.any { it.topicTag.contains("NTPC CBT-1 GL", ignoreCase = true) }) add("NTPC GL")
    if (qs.any { it.topicTag.contains("NTPC CBT-1 UG", ignoreCase = true) }) add("NTPC UG")
    if (qs.any { it.topicTag.contains("Group-D GK", ignoreCase = true) }) add("Group-D GK")
    if (qs.any { it.topicTag.contains("Group-D Science", ignoreCase = true) }) add("Group-D Sci")
}

/**
 * Web-Exact Home Screen (`home()` in docs/index.html):
 * - Resume Unfinished Quiz Banner & Latest 100-Marks Fix Card
 * - Calm Focus Hero Card (`🎯 आज का स्मार्ट अभ्यास`) with `.stat3` counters, progress bar,
 *   100-Marks Full Test + Custom Quiz + AI GK Tutor gradient CTAs, Smart Practice + Quiz (25),
 *   and 🟢 Easy / 🟡 Moderate / 🔴 Hard combo strip
 * - Grouped Subject Sections matching `.home-sec-head` & `.subj-row`:
 *     1. 📚 SSC GK, Core & Current Affairs
 *     2. 💻 Computer Awareness (Merged)
 *     3. 🚂 Subject-wise RRB PYQ Bank (with exam + category filters & filter Read/Quiz)
 */
@Composable
fun SafarHomeScreen(
    worlds: List<SafarWorld>,
    starsMap: Map<String, Int>,
    progress: SscProgressSnapshot,
    totalQuestions: Int,
    todayDone: Int,
    streakDays: Int,
    dueRevisionCount: Int,
    savedCount: Int,
    mistakeCount: Int,
    examDateIso: String,
    hasUnfinishedQuiz: Boolean,
    isSyncing: Boolean = false,
    bank: SscQuestionBank? = null,
    onSmartPractice: () -> Unit,
    onOpenWorld: (SafarWorld) -> Unit,
    onOpenSubjectRead: (Int) -> Unit = {},
    onStartFilteredQuiz: (title: String, questions: List<SscQuestion>) -> Unit = { _, _ -> },
    onResumeQuiz: () -> Unit,
    onOpenDailyRevision: () -> Unit,
    onOpenMockTest: () -> Unit,
    onOpenFixes: () -> Unit = {},
    onOpenStudyPlan: () -> Unit,
    onOpenProgress: () -> Unit,
    onOpenSaved: () -> Unit,
    onOpenMistakes: () -> Unit,
    onOpenPyqHub: () -> Unit = {},
    onOpenBackup: () -> Unit,
    onOpenCustomQuiz: () -> Unit = {},
    onOpenAiTutor: () -> Unit = {},
    onOpenAudit: () -> Unit = {},
) {
    val zoom = LocalSafarZoom.current
    var pyqExam by remember { mutableStateOf(HomePyqExamChip.ALL) }
    var pyqCat by remember { mutableStateOf(HomePyqCatChip.ALL) }

    val compSubjectIndices = remember(bank) {
        if (bank == null) emptySet()
        else bank.subjects.filter { it.isComp }.mapTo(HashSet()) { it.index }
    }
    val coreGkWorlds = remember(worlds, compSubjectIndices) {
        worlds.filter { !it.isPyqVault && it.subjectIndex !in compSubjectIndices }
    }
    val compWorlds = remember(worlds, compSubjectIndices) {
        worlds.filter { !it.isPyqVault && it.subjectIndex in compSubjectIndices }
    }
    val pyqWorlds = remember(worlds) { worlds.filter { it.isPyqVault } }

    val easyQs = remember(bank) { bank?.allQuestions?.filter { it.level == "easy" }.orEmpty() }
    val modQs = remember(bank) { bank?.allQuestions?.filter { it.level == "mod" }.orEmpty() }
    val hardQs = remember(bank) { bank?.allQuestions?.filter { it.level == "hard" }.orEmpty() }
    val remainingPool = remember(bank, progress.known) {
        bank?.allQuestions?.filter { it.id !in progress.known }.orEmpty().ifEmpty { bank?.allQuestions.orEmpty() }
    }

    val coreGkTotal = remember(coreGkWorlds) { coreGkWorlds.sumOf { it.totalQuestions } }
    val coreGkRem = remember(coreGkWorlds, bank, progress.known) {
        coreGkWorlds.sumOf { w ->
            val qs = bank?.bySubject?.getOrNull(w.subjectIndex).orEmpty()
            qs.count { it.id !in progress.known }
        }
    }
    val compTotal = remember(compWorlds) { compWorlds.sumOf { it.totalQuestions } }
    val compRem = remember(compWorlds, bank, progress.known) {
        compWorlds.sumOf { w ->
            val qs = bank?.bySubject?.getOrNull(w.subjectIndex).orEmpty()
            qs.count { it.id !in progress.known }
        }
    }
    val pyqTotal = remember(pyqWorlds) { pyqWorlds.sumOf { it.totalQuestions } }
    val pyqKnown = remember(pyqWorlds, bank, progress.known) {
        pyqWorlds.sumOf { w ->
            val qs = bank?.bySubject?.getOrNull(w.subjectIndex).orEmpty()
            qs.count { it.id in progress.known }
        }
    }
    val pyqRem = (pyqTotal - pyqKnown).coerceAtLeast(0)

    val filteredPyqEntries = remember(pyqWorlds, bank, pyqExam, pyqCat) {
        val tok = pyqExam.tagToken
        pyqWorlds.mapNotNull { w ->
            val subj = bank?.subjects?.getOrNull(w.subjectIndex)
            if (pyqCat != HomePyqCatChip.ALL) {
                val cat = classifyWebPyqCat(subj?.nameEn.orEmpty(), subj?.isComp == true)
                if (cat != pyqCat) return@mapNotNull null
            }
            val subjQs = bank?.bySubject?.getOrNull(w.subjectIndex).orEmpty()
            val list = if (tok == null) subjQs else subjQs.filter { it.topicTag.contains(tok, ignoreCase = true) }
            if (tok != null && list.isEmpty()) return@mapNotNull null
            val badges = webPyqExamBadges(subjQs)
            Triple(w, list, badges)
        }
    }
    val filteredPyqPool = remember(filteredPyqEntries) {
        filteredPyqEntries.flatMap { it.second }
    }

    val daysToExam = remember(examDateIso) {
        if (examDateIso.isBlank()) 0
        else runCatching {
            val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            val dt = fmt.parse(examDateIso) ?: return@runCatching 0
            ceil((dt.time - System.currentTimeMillis()) / 86_400_000.0).toInt().coerceAtLeast(0)
        }.getOrDefault(0)
    }

    val coveredCount = progress.attempts.size
    val masteredCount = progress.known.size
    val remainingCount = (totalQuestions - masteredCount).coerceAtLeast(0)
    val masteryPct = if (totalQuestions > 0) (masteredCount.toFloat() / totalQuestions.toFloat()).coerceIn(0f, 1f) else 0f
    val dailyGoal = 50

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(SafarColors.Bg)
            .widthIn(max = 860.dp),
        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 10.dp, bottom = 36.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // 1. Unfinished Quiz Banner
        if (hasUnfinishedQuiz) {
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = SafarColors.OkDark,
                    border = BorderStroke(1.5.dp, SafarColors.OkOutline.copy(alpha = 0.7f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable(onClick = onResumeQuiz)
                        .testTag("safar_resume_btn"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "▶ अधूरा क्विज़ जारी रखें",
                            color = SafarColors.OkOutline,
                            fontSize = (14.5f * zoom).sp,
                            fontWeight = FontWeight.ExtraBold,
                        )
                        Text(
                            text = "खोलें ›",
                            color = SafarColors.Ink,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }

        // 2. Latest 100-Marks Fixes Card (Web home() line 1534)
        val fixPack = progress.fixPack
        if (fixPack != null) {
            item {
                val pend = fixPack.pendingCount
                val tot = (fixPack.fixedCount + fixPack.pendingCount).coerceAtLeast(1)
                val fixFrac = (fixPack.fixedCount.toFloat() / tot.toFloat()).coerceIn(0f, 1f)
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = if (pend == 0) SafarColors.OkDark else SafarColors.Card,
                    border = BorderStroke(1.dp, if (pend == 0) SafarColors.OkOutline else SafarColors.Gold),
                    modifier = Modifier.fillMaxWidth(),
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
                                text = "🛠️ Latest Test Fixes (${fixPack.score.roundToInt()}/${fixPack.count})",
                                color = SafarColors.Ink,
                                fontSize = (14f * zoom).sp,
                                fontWeight = FontWeight.ExtraBold,
                            )
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = if (pend == 0) SafarColors.OkDark else SafarColors.BadDark,
                                border = BorderStroke(1.dp, if (pend == 0) SafarColors.OkOutline else SafarColors.BadOutline),
                            ) {
                                Text(
                                    text = if (pend == 0) "✓ All Fixed" else "$pend Ready to Fix",
                                    color = if (pend == 0) SafarColors.OkOutline else SafarColors.BadOutline,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                                )
                            }
                        }
                        WebProgressBar(fraction = fixFrac)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            WebGradientPillButton(
                                text = "🛠️ Open Fix Card (${fixPack.fixedCount}/$tot)",
                                brush = Brush.linearGradient(listOf(Color(0xFF10B981), Color(0xFF06B6D4))),
                                textColor = Color.White,
                                onClick = onOpenFixes,
                                tag = "home_open_fixes_btn",
                                modifier = Modifier.weight(1f),
                            )
                            SafarColorPillButton(
                                text = "🏆 New Test",
                                bgColor = SafarColors.Pill,
                                heightDp = 48,
                                tag = "home_new_diag_btn",
                                onClick = onOpenMockTest,
                                modifier = Modifier.weight(0.8f),
                            )
                        }
                    }
                }
            }
        }

        // 3. Single Calm Focus Hero Card (Web `.card.hero` — `🎯 आज का स्मार्ट अभ्यास`)
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = SafarColors.Card,
                border = BorderStroke(1.2.dp, SafarColors.Accent),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("safar_xp_card"),
            ) {
                Column(
                    modifier = Modifier
                        .background(SafarColors.HeroBrush)
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "🎯 आज का स्मार्ट अभ्यास",
                            color = SafarColors.Ink,
                            fontSize = (16.5f * zoom).sp,
                            fontWeight = FontWeight.Black,
                            modifier = Modifier.weight(1f),
                        )
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = SafarColors.OkDark,
                            border = BorderStroke(1.dp, SafarColors.OkOutline.copy(alpha = 0.5f)),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable(onClick = onOpenProgress)
                                .testTag("home_progress_chip"),
                        ) {
                            Text(
                                text = "📊 ${(masteryPct * 100f).roundToInt()}% पक्का",
                                color = SafarColors.OkOutline,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            )
                        }
                    }

                    // Web .stat3 3-Tile Summary
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        WebHeroStatTile(
                            value = "$coveredCount",
                            label = "💾 हल/पढ़े",
                            valueColor = SafarColors.Ink,
                            modifier = Modifier.weight(1f),
                        )
                        WebHeroStatTile(
                            value = "$masteredCount",
                            label = "✅ पक्के",
                            valueColor = SafarColors.Mint,
                            modifier = Modifier.weight(1f),
                        )
                        WebHeroStatTile(
                            value = "$remainingCount",
                            label = "🔥 बचे हुए",
                            valueColor = SafarColors.Accent,
                            modifier = Modifier.weight(1f),
                        )
                    }

                    WebProgressBar(fraction = masteryPct)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = if (daysToExam > 0) {
                                "🔥 आज: $todayDone / $dailyGoal सवाल · 📅 Exam $daysToExam दिन में"
                            } else {
                                "🔥 आज: $todayDone / $dailyGoal सवाल · 🔥 $streakDays दिन स्ट्रीक"
                            },
                            color = SafarColors.Muted,
                            fontSize = (12f * zoom).sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f),
                        )
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = SafarColors.Pill,
                            border = BorderStroke(1.dp, SafarColors.Border),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable(onClick = onOpenStudyPlan)
                                .testTag("home_plan_btn"),
                        ) {
                            Text(
                                text = "📅 लक्ष्य",
                                color = SafarColors.Ink,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                            )
                        }
                    }

                    // Primary Web CTA Row: 100-Marks Full Test | Custom Quiz | AI GK Tutor
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        WebGradientPillButton(
                            text = "🏆 100-Marks",
                            brush = Brush.linearGradient(listOf(Color(0xFFF59E0B), Color(0xFFEF4444))),
                            textColor = Color.White,
                            onClick = onOpenMockTest,
                            tag = "safar_pill_mock",
                            modifier = Modifier.weight(1f),
                        )
                        WebGradientPillButton(
                            text = "🎛️ कस्टम क्विज़",
                            brush = SafarColors.AccentBrush,
                            textColor = Color.White,
                            onClick = onOpenCustomQuiz,
                            tag = "safar_home_custom_quiz_btn",
                            modifier = Modifier.weight(1f),
                        )
                        WebGradientPillButton(
                            text = "🤖 AI Tutor",
                            brush = Brush.linearGradient(listOf(SafarColors.Accent2, SafarColors.Accent)),
                            textColor = Color.White,
                            onClick = onOpenAiTutor,
                            tag = "safar_pill_ai",
                            modifier = Modifier.weight(1f),
                        )
                    }

                    // Secondary Smart Practice + Quick Quiz (25)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        WebGradientPillButton(
                            text = "⚡ स्मार्ट प्रैक्टिस ($remainingCount बचे)",
                            brush = Brush.linearGradient(listOf(Color(0xFF159A5D), Color(0xFF1FC77B))),
                            textColor = Color.White,
                            onClick = onSmartPractice,
                            tag = "safar_smart_practice_btn",
                            modifier = Modifier.weight(1.35f),
                        )
                        WebGradientPillButton(
                            text = "🎯 क्विज़ (25)",
                            brush = Brush.linearGradient(listOf(SafarColors.Accent, SafarColors.Accent)),
                            textColor = SafarColors.AccentInk,
                            onClick = {
                                if (remainingPool.isNotEmpty()) {
                                    onStartFilteredQuiz("🎯 तेज़ अभ्यास (25)", remainingPool.shuffled().take(25))
                                } else {
                                    onSmartPractice()
                                }
                            },
                            tag = "home_quick25_btn",
                            modifier = Modifier.weight(1f),
                        )
                    }

                    // Web .lvl-combo-strip (Easy | Moderate | Hard)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        WebLevelComboButton(
                            title = "🟢 Easy",
                            countText = "${easyQs.size} Qs",
                            tint = SafarColors.OkOutline,
                            onClick = {
                                if (easyQs.isNotEmpty()) {
                                    onStartFilteredQuiz("🟢 Easy Foundation", easyQs.shuffled().take(30))
                                }
                            },
                            tag = "home_lvl_easy",
                            modifier = Modifier.weight(1f),
                        )
                        WebLevelComboButton(
                            title = "🟡 Moderate",
                            countText = "${modQs.size} Qs",
                            tint = SafarColors.Gold,
                            onClick = {
                                if (modQs.isNotEmpty()) {
                                    onStartFilteredQuiz("🟡 Moderate CBT-1", modQs.shuffled().take(30))
                                }
                            },
                            tag = "home_lvl_mod",
                            modifier = Modifier.weight(1f),
                        )
                        WebLevelComboButton(
                            title = "🔴 Hard",
                            countText = "${hardQs.size} Qs",
                            tint = SafarColors.BadOutline,
                            onClick = {
                                if (hardQs.isNotEmpty()) {
                                    onStartFilteredQuiz("🔴 Hard CBT-2", hardQs.shuffled().take(30))
                                }
                            },
                            tag = "home_lvl_hard",
                            modifier = Modifier.weight(1f),
                        )
                    }

                    // Quick Review Row
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        SafarToolPill(
                            label = "🔁 रिवीज़न ($dueRevisionCount)",
                            highlight = dueRevisionCount > 0,
                            tag = "safar_pill_revision",
                            onClick = onOpenDailyRevision,
                        )
                        SafarToolPill(
                            label = "⭐ सहेजे ($savedCount)",
                            highlight = false,
                            tag = "safar_pill_saved",
                            onClick = onOpenSaved,
                        )
                        SafarToolPill(
                            label = "🔴 कमज़ोर ($mistakeCount)",
                            highlight = mistakeCount > 0,
                            tag = "safar_pill_mistakes",
                            onClick = onOpenMistakes,
                        )
                        SafarToolPill(
                            label = "✅ GK ऑडिट",
                            highlight = false,
                            tag = "safar_pill_audit",
                            onClick = onOpenAudit,
                        )
                    }
                }
            }
        }

        // 4. Section 1: SSC GK, Core & Current Affairs (.home-sec-head + .subj-row)
        item {
            WebSectionHeader(
                title = "📚 SSC GK, Core & Current Affairs",
                subtitle = "$coreGkRem / $coreGkTotal बचे",
                tint = SafarColors.Accent,
            )
        }
        itemsIndexed(
            items = coreGkWorlds,
            key = { _, w -> "web_core_${w.id}" },
        ) { _, world ->
            val subjQs = bank?.bySubject?.getOrNull(world.subjectIndex).orEmpty()
            WebSubjectRowCard(
                world = world,
                questionList = subjQs,
                chapterCount = bank?.subjects?.getOrNull(world.subjectIndex)?.chapters?.size
                    ?: world.levels.distinctBy { it.chapterIndex }.size,
                progress = progress,
                examBadges = emptyList(),
                onRead = { onOpenSubjectRead(world.subjectIndex) },
                onQuiz = { onOpenWorld(world) },
            )
        }

        // 5. Section 2: Computer Awareness (Merged) (.home-sec-head.comp)
        if (compWorlds.isNotEmpty()) {
            item {
                WebSectionHeader(
                    title = "💻 Computer Awareness (Merged)",
                    subtitle = "$compRem / $compTotal बचे",
                    tint = SafarColors.Mint,
                )
            }
            itemsIndexed(
                items = compWorlds,
                key = { _, w -> "web_comp_${w.id}" },
            ) { _, world ->
                val subjQs = bank?.bySubject?.getOrNull(world.subjectIndex).orEmpty()
                WebSubjectRowCard(
                    world = world,
                    questionList = subjQs,
                    chapterCount = bank?.subjects?.getOrNull(world.subjectIndex)?.chapters?.size
                        ?: world.levels.distinctBy { it.chapterIndex }.size,
                    progress = progress,
                    examBadges = emptyList(),
                    onRead = { onOpenSubjectRead(world.subjectIndex) },
                    onQuiz = { onOpenWorld(world) },
                )
            }
        }

        // 6. Section 3: Subject-wise RRB PYQ Bank (.home-sec-head.pyq + .pyq-vault-card + .subj-row)
        if (pyqWorlds.isNotEmpty()) {
            item {
                WebSectionHeader(
                    title = "🚂 Subject-wise RRB PYQ Bank",
                    subtitle = "$pyqRem / $pyqTotal बचे · ${pyqWorlds.size} विषय",
                    tint = SafarColors.Gold,
                )
            }
            item {
                val pyqFrac = if (pyqTotal > 0) (pyqKnown.toFloat() / pyqTotal.toFloat()).coerceIn(0f, 1f) else 0f
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = SafarColors.Card,
                    border = BorderStroke(1.2.dp, SafarColors.Gold.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("safar_pyq_hub_card"),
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
                                text = "🚂 NTPC GL & UG (2025) · Group-D",
                                color = SafarColors.Ink,
                                fontSize = (14.5f * zoom).sp,
                                fontWeight = FontWeight.Black,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = "$pyqTotal PYQs",
                                color = SafarColors.Gold,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.ExtraBold,
                            )
                        }

                        WebProgressBar(fraction = pyqFrac)

                        // Exam Filter Chips
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            HomePyqExamChip.entries.forEach { chip ->
                                SafarToolPill(
                                    label = chip.label,
                                    highlight = pyqExam == chip,
                                    tag = "home_pyq_exam_${chip.name.lowercase()}",
                                    onClick = { pyqExam = chip },
                                )
                            }
                        }

                        // Category Filter Chips
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            HomePyqCatChip.entries.forEach { cat ->
                                SafarToolPill(
                                    label = cat.label,
                                    highlight = pyqCat == cat,
                                    tag = "home_pyq_cat_${cat.name.lowercase()}",
                                    onClick = { pyqCat = cat },
                                )
                            }
                        }

                        // Filter Quiz + Hub Actions
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            WebGradientPillButton(
                                text = "🎯 फ़िल्टर क्विज़ (${filteredPyqPool.size})",
                                brush = SafarColors.AccentBrush,
                                textColor = Color.White,
                                enabled = filteredPyqPool.isNotEmpty(),
                                onClick = {
                                    onStartFilteredQuiz(
                                        "🚂 RRB PYQ · ${pyqExam.label}",
                                        filteredPyqPool.shuffled().take(30),
                                    )
                                },
                                tag = "home_pyq_filter_quiz",
                                modifier = Modifier.weight(1.2f),
                            )
                            SafarColorPillButton(
                                text = "📑 सभी अध्याय Hub",
                                bgColor = SafarColors.Pill,
                                heightDp = 48,
                                tag = "home_pyq_open_hub",
                                onClick = onOpenPyqHub,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }

            itemsIndexed(
                items = filteredPyqEntries,
                key = { _, triple -> "web_pyq_${triple.first.id}" },
            ) { _, (world, filteredList, badges) ->
                val chCount = bank?.subjects?.getOrNull(world.subjectIndex)?.chapters?.size
                    ?: world.levels.distinctBy { it.chapterIndex }.size
                WebSubjectRowCard(
                    world = world,
                    questionList = filteredList,
                    chapterCount = chCount,
                    progress = progress,
                    examBadges = badges,
                    onRead = { onOpenSubjectRead(world.subjectIndex) },
                    onQuiz = {
                        if (pyqExam == HomePyqExamChip.ALL) {
                            onOpenWorld(world)
                        } else {
                            onStartFilteredQuiz(
                                "${world.title} · ${pyqExam.label}",
                                filteredList,
                            )
                        }
                    },
                )
            }
        }

        // 7. Bottom Quick Utility Row (Web home() line 1637)
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SafarColorPillButton(
                    text = "⭐ बुकमार्क ($savedCount)",
                    bgColor = SafarColors.Card,
                    heightDp = 48,
                    tag = "home_footer_saved",
                    onClick = onOpenSaved,
                    modifier = Modifier.weight(1f),
                )
                SafarColorPillButton(
                    text = "💾 बैकअप & Sync",
                    bgColor = SafarColors.Card,
                    heightDp = 48,
                    tag = "home_footer_backup",
                    onClick = onOpenBackup,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun WebHeroStatTile(
    value: String,
    label: String,
    valueColor: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(13.dp),
        color = SafarColors.Pill,
        border = BorderStroke(1.dp, SafarColors.Border),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = value,
                color = valueColor,
                fontSize = 18.sp,
                fontWeight = FontWeight.Black,
                maxLines = 1,
            )
            Text(
                text = label,
                color = SafarColors.Muted,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun WebProgressBar(
    fraction: Float,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(8.dp)
            .clip(RoundedCornerShape(999.dp))
            .background(SafarColors.Pill),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(fraction.coerceIn(0f, 1f))
                .fillMaxHeight()
                .clip(RoundedCornerShape(999.dp))
                .background(SafarColors.ProgressBrush),
        )
    }
}

@Composable
private fun WebGradientPillButton(
    text: String,
    brush: Brush,
    textColor: Color,
    onClick: () -> Unit,
    tag: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .height(48.dp)
            .clip(RoundedCornerShape(14.dp))
            .then(
                if (enabled) Modifier.background(brush) else Modifier.background(SafarColors.Pill)
            )
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 8.dp)
            .testTag(tag),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            color = if (enabled) textColor else SafarColors.Muted,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.ExtraBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun WebLevelComboButton(
    title: String,
    countText: String,
    tint: Color,
    onClick: () -> Unit,
    tag: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = tint.copy(alpha = 0.10f),
        border = BorderStroke(1.dp, tint.copy(alpha = 0.42f)),
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .testTag(tag),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 9.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = title,
                color = tint,
                fontSize = 12.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
            )
            Text(
                text = countText,
                color = SafarColors.Muted,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun WebSectionHeader(
    title: String,
    subtitle: String,
    tint: Color,
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = tint.copy(alpha = 0.12f),
        border = BorderStroke(1.dp, tint.copy(alpha = 0.34f)),
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = title,
                color = SafarColors.Ink,
                fontSize = 14.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = subtitle,
                color = SafarColors.Muted,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

@Composable
private fun WebSubjectRowCard(
    world: SafarWorld,
    questionList: List<SscQuestion>,
    chapterCount: Int,
    progress: SscProgressSnapshot,
    examBadges: List<String>,
    onRead: () -> Unit,
    onQuiz: () -> Unit,
) {
    val zoom = LocalSafarZoom.current
    val total = questionList.size.coerceAtLeast(if (world.isPyqVault) 0 else world.totalQuestions)
    val known = remember(questionList, progress.known) {
        questionList.count { it.id in progress.known }
    }
    val rem = (total - known).coerceAtLeast(0)
    val pct = if (total > 0) ((known * 100f) / total).roundToInt() else 0

    Surface(
        shape = RoundedCornerShape(15.dp),
        color = SafarColors.Card,
        border = BorderStroke(1.dp, SafarColors.Border),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("safar_world_${world.id}"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Main info (tap opens Chapter Read directly to this subject like Web `onclick="openSubjectRead(si)"`)
            Column(
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = onRead)
                    .padding(vertical = 2.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Text(
                    text = world.title,
                    color = SafarColors.Ink,
                    fontSize = (15f * zoom).sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "$chapterCount अध्याय · $rem/$total बचे · $pct%",
                    color = SafarColors.Accent,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                )
                if (examBadges.isNotEmpty()) {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        examBadges.forEach { bg ->
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = SafarColors.Gold.copy(alpha = 0.14f),
                                border = BorderStroke(1.dp, SafarColors.Gold.copy(alpha = 0.4f)),
                            ) {
                                Text(
                                    text = bg,
                                    color = SafarColors.Gold,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                )
                            }
                        }
                    }
                }
                WebProgressBar(fraction = if (total > 0) known.toFloat() / total.toFloat() else 0f)
            }

            // Right .subj-row-acts (`📖` Read & `🎯` Quiz buttons, >= 48.dp touch target)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = SafarColors.Pill,
                    border = BorderStroke(1.dp, SafarColors.Border),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(onClick = onRead)
                        .testTag("subj_read_${world.id}"),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(text = "📖", fontSize = 16.sp)
                    }
                }
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(SafarColors.AccentBrush)
                        .clickable(onClick = onQuiz)
                        .testTag("subj_quiz_${world.id}"),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(text = "🎯", fontSize = 16.sp)
                }
            }
        }
    }
}
