package com.example.ui.safar

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.ssc.SscProgressSnapshot
import com.example.data.ssc.SscQuestionBank
import java.text.SimpleDateFormat
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.roundToInt

private enum class HomeContentTab(val label: String) {
    CORE("📚 मुख्य विषय"),
    PYQ("🚂 RRB PYQ"),
    COMPUTER("💻 कंप्यूटर"),
    TOOLS("🛠️ टूल्स"),
}

private enum class HomePyqExamChip(val label: String, val tagToken: String?) {
    ALL("सभी", null),
    NTPC_GL("NTPC GL", "NTPC CBT-1 GL"),
    NTPC_UG("NTPC UG", "NTPC CBT-1 UG"),
    GROUP_D("Group-D", "Group-D"),
}

/**
 * Redesigned First-Page Dashboard for Mera Safar:
 * - Compact Header + Unified Command Hero (Goal Ring, XP Level, Readiness Score, Smart + Custom CTAs)
 * - Horizontal Quick Launch Strip
 * - 4 Mode Tabs: Core GK | RRB PYQ Bank | Unified Computer | Study Tools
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
    themeMode: SafarThemeMode = SafarThemeMode.DARK,
    lang: String = "hi",
    onSelectTheme: (SafarThemeMode) -> Unit = {},
    onZoomChange: (Float) -> Unit = {},
    onSelectLang: (String) -> Unit = {},
    onOpenPdf: () -> Unit = {},
    onSmartPractice: () -> Unit,
    onOpenWorld: (SafarWorld) -> Unit,
    onResumeQuiz: () -> Unit,
    onOpenDailyRevision: () -> Unit,
    onOpenMockTest: () -> Unit,
    onOpenStudyPlan: () -> Unit,
    onOpenProgress: () -> Unit,
    onOpenRevisionNotes: () -> Unit,
    onOpenFlashcards: () -> Unit,
    onOpenSaved: () -> Unit,
    onOpenMistakes: () -> Unit,
    onOpenPyqHub: () -> Unit = {},
    onOpenSync: () -> Unit,
    onOpenBackup: () -> Unit,
    bank: SscQuestionBank? = null,
    onOpenCustomQuiz: () -> Unit = {},
    onOpenChapterRead: () -> Unit = {},
    onOpenMindMap: () -> Unit = {},
    onOpenSearch: () -> Unit = {},
    onOpenAudit: () -> Unit = {},
    onOpenAiTutor: () -> Unit = {},
) {
    val zoom = LocalSafarZoom.current
    var activeTab by rememberSaveable { mutableStateOf(HomeContentTab.CORE) }
    var homePyqExam by remember { mutableStateOf(HomePyqExamChip.ALL) }

    val compSubjectIndices = remember(bank) {
        if (bank == null) emptySet()
        else bank.subjects.filter { it.isComp }.mapTo(HashSet()) { it.index }
    }
    val coreGkWorlds = remember(worlds, compSubjectIndices) {
        worlds.filter { !it.isPyqVault && it.subjectIndex !in compSubjectIndices }
    }
    val compWorlds = remember(worlds, compSubjectIndices) {
        worlds.filter { it.subjectIndex in compSubjectIndices }
    }
    val pyqWorlds = remember(worlds) { worlds.filter { it.isPyqVault } }
    val pyqQuestionCount = remember(pyqWorlds) { pyqWorlds.sumOf { it.totalQuestions } }

    val filteredPyqWorlds = remember(pyqWorlds, bank, homePyqExam) {
        val tok = homePyqExam.tagToken
        pyqWorlds.mapNotNull { w ->
            val subjQs = bank?.bySubject?.getOrNull(w.subjectIndex).orEmpty()
            val qCnt = when {
                bank == null || tok == null -> w.totalQuestions
                else -> subjQs.count { it.topicTag.contains(tok, ignoreCase = true) }
            }
            if (tok != null && qCnt == 0) return@mapNotNull null
            w to qCnt
        }
    }

    val xp = remember(progress.attempts) {
        var totalAtt = 0
        var totalOk = 0
        progress.attempts.values.forEach { a ->
            totalAtt += a.attempts
            totalOk += a.correct
        }
        totalAtt * 2 + totalOk * 8
    }
    val userLevel = xp / 500 + 1
    val xpToNext = 500 - (xp % 500)
    val dailyGoal = 50
    val goalFrac = (todayDone.toFloat() / dailyGoal.toFloat()).coerceIn(0f, 1f)

    val daysToExam = remember(examDateIso) {
        if (examDateIso.isBlank()) 0
        else runCatching {
            val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            val dt = fmt.parse(examDateIso) ?: return@runCatching 0
            ceil((dt.time - System.currentTimeMillis()) / 86_400_000.0).toInt().coerceAtLeast(0)
        }.getOrDefault(0)
    }

    val last7Accuracy = remember(progress.attempts) {
        val cutoff = System.currentTimeMillis() - 7L * 86_400_000L
        var att = 0
        var ok = 0
        progress.attempts.values.forEach { a ->
            if (a.timestamp >= cutoff) {
                att += a.attempts
                ok += a.correct
            }
        }
        if (att == 0) {
            progress.attempts.values.forEach { a ->
                att += a.attempts
                ok += a.correct
            }
        }
        if (att > 0) (ok * 100f) / att else 0f
    }

    val coverPct = remember(progress.known, totalQuestions) {
        if (totalQuestions > 0) (progress.known.size * 100f) / totalQuestions else 0f
    }
    val readinessScore = ((coverPct + last7Accuracy) / 2f).roundToInt().coerceIn(0, 100)

    val weakestRows = remember(worlds, progress.known, progress.memory) {
        worlds.mapNotNull { w ->
            var k = 0
            var x = 0
            val seen = HashSet<String>(w.totalQuestions)
            w.levels.forEach { lvl ->
                lvl.questions.forEach { q ->
                    if (!seen.add(q.id)) return@forEach
                    val m = progress.memory[q.id]
                    when {
                        q.id in progress.known -> k++
                        m != null && m.wrong > 0 && m.box < 3 -> x++
                    }
                }
            }
            if (k + x == 0) null else w to ((k * 100f) / (k + x)).roundToInt()
        }.sortedBy { it.second }.take(4)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(SafarColors.Bg),
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp)
                .align(Alignment.TopCenter)
                .statusBarsPadding(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // 1. Clean Top Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SafarQuickControlsButton(
                        themeMode = themeMode,
                        zoom = zoom,
                        lang = lang,
                        onSelectTheme = onSelectTheme,
                        onZoomChange = onZoomChange,
                        onSelectLang = onSelectLang,
                        onOpenPdf = onOpenPdf,
                        onOpenSettings = onOpenSync,
                    )
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .testTag("safar_home_title"),
                    ) {
                        Text(
                            text = buildAnnotatedString {
                                withStyle(
                                    SpanStyle(
                                        color = SafarColors.Ink,
                                        fontSize = (22f * zoom).sp,
                                        fontWeight = FontWeight.Black,
                                    )
                                ) {
                                    append("मेरा सफ़र ")
                                }
                                withStyle(
                                    SpanStyle(
                                        color = SafarColors.Accent,
                                        fontSize = (12f * zoom).sp,
                                        fontWeight = FontWeight.ExtraBold,
                                    )
                                ) {
                                    append("v32")
                                }
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = if (daysToExam > 0) {
                                "$totalQuestions प्रश्न · Exam $daysToExam दिन में"
                            } else {
                                "$totalQuestions प्रश्न · NTPC + Group-D"
                            },
                            color = SafarColors.Muted,
                            fontSize = (11.5f * zoom).sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = SafarColors.Card,
                        border = BorderStroke(1.dp, SafarColors.Gold.copy(alpha = 0.45f)),
                    ) {
                        Text(
                            text = "🔥 $streakDays दिन${if (isSyncing) " ⏳" else ""}",
                            color = SafarColors.Gold,
                            fontSize = (13f * zoom).sp,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier
                                .padding(horizontal = 11.dp, vertical = 6.dp)
                                .testTag("safar_streak_badge"),
                        )
                    }
                }
            }

            // 2. Resume Unfinished Quiz Banner (if present)
            if (hasUnfinishedQuiz) {
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = SafarColors.Mint.copy(alpha = 0.14f),
                        border = BorderStroke(1.5.dp, SafarColors.Mint.copy(alpha = 0.65f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(16.dp))
                            .clickable(onClick = onResumeQuiz)
                            .testTag("safar_resume_btn"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 13.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "▶ अधूरा क्विज़ जारी रखें",
                                color = SafarColors.Mint,
                                fontSize = (15f * zoom).sp,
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

            // 3. Unified Command Hero Card
            item {
                val ringTrack = SafarColors.HeatEmpty
                val ringFill = SafarColors.Mint
                val remaining = (totalQuestions - progress.known.size).coerceAtLeast(0)
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = SafarColors.Card,
                    border = BorderStroke(1.dp, SafarColors.Accent.copy(alpha = 0.4f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("safar_xp_card"),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier.size(74.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    val stroke = 8.dp.toPx()
                                    drawArc(
                                        color = ringTrack,
                                        startAngle = 0f,
                                        sweepAngle = 360f,
                                        useCenter = false,
                                        style = Stroke(width = stroke),
                                    )
                                    drawArc(
                                        color = ringFill,
                                        startAngle = -90f,
                                        sweepAngle = 360f * goalFrac,
                                        useCenter = false,
                                        style = Stroke(width = stroke, cap = StrokeCap.Round),
                                    )
                                }
                                Text(
                                    text = "$todayDone/$dailyGoal",
                                    color = SafarColors.Ink,
                                    fontSize = (13f * zoom).sp,
                                    fontWeight = FontWeight.ExtraBold,
                                )
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Text(
                                    text = "Level $userLevel · $xp XP",
                                    color = SafarColors.Ink,
                                    fontSize = (16f * zoom).sp,
                                    fontWeight = FontWeight.Black,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = if (todayDone >= dailyGoal) {
                                        "🏅 आज का लक्ष्य पूरा!"
                                    } else {
                                        "अगला लेवल: $xpToNext XP · लक्ष्य $dailyGoal/दिन"
                                    },
                                    color = if (todayDone >= dailyGoal) SafarColors.OkOutline else SafarColors.Muted,
                                    fontSize = (12.5f * zoom).sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = SafarColors.Pill,
                                border = BorderStroke(1.dp, SafarColors.Border),
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    Text(
                                        text = "$readinessScore",
                                        color = SafarColors.Mint,
                                        fontSize = (18f * zoom).sp,
                                        fontWeight = FontWeight.Black,
                                    )
                                    Text(
                                        text = "तैयारी/100",
                                        color = SafarColors.Muted,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }
                        }

                        // Compact 3-Metric Strip
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            HeroStatTile(
                                value = "${progress.attempts.size}",
                                label = "हल किए",
                                accent = SafarColors.Ink,
                                modifier = Modifier.weight(1f),
                            )
                            HeroStatTile(
                                value = "${progress.known.size}",
                                label = "पक्के",
                                accent = SafarColors.Mint,
                                modifier = Modifier.weight(1f),
                            )
                            HeroStatTile(
                                value = "$remaining",
                                label = "बचे हुए",
                                accent = SafarColors.Gold,
                                modifier = Modifier.weight(1f),
                            )
                        }

                        // Dual Primary CTAs: Smart Practice + Custom Quiz
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = SafarColors.Accent,
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .height(50.dp)
                                    .clip(RoundedCornerShape(999.dp))
                                    .clickable(onClick = onSmartPractice)
                                    .testTag("safar_smart_practice_btn"),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = "⚡ Smart Practice",
                                        color = SafarColors.AccentInk,
                                        fontSize = 14.5.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        maxLines = 1,
                                    )
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = SafarColors.Pill,
                                border = BorderStroke(1.dp, SafarColors.Accent.copy(alpha = 0.55f)),
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .height(50.dp)
                                    .clip(RoundedCornerShape(999.dp))
                                    .clickable(onClick = onOpenCustomQuiz)
                                    .testTag("safar_home_custom_quiz_btn"),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = "🎛️ Custom Quiz",
                                        color = SafarColors.Accent,
                                        fontSize = 14.5.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 4. Horizontal Quick-Launch Strip
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    SafarToolPill(
                        label = "🔁 रिवीज़न ($dueRevisionCount)",
                        highlight = dueRevisionCount > 0,
                        tag = "safar_pill_revision",
                        onClick = onOpenDailyRevision,
                    )
                    SafarToolPill(
                        label = "📝 100-Mock",
                        highlight = false,
                        tag = "safar_pill_mock",
                        onClick = onOpenMockTest,
                    )
                    SafarToolPill(
                        label = "❌ गलतियाँ ($mistakeCount)",
                        highlight = false,
                        tag = "safar_pill_mistakes",
                        onClick = onOpenMistakes,
                    )
                    SafarToolPill(
                        label = "⭐ सहेजे ($savedCount)",
                        highlight = false,
                        tag = "safar_pill_saved",
                        onClick = onOpenSaved,
                    )
                    SafarToolPill(
                        label = "🃏 फ़्लैशकार्ड",
                        highlight = false,
                        tag = "safar_pill_flashcards",
                        onClick = onOpenFlashcards,
                    )
                    SafarToolPill(
                        label = "📖 अध्याय पढ़ें",
                        highlight = false,
                        tag = "safar_pill_chapter_read",
                        onClick = onOpenChapterRead,
                    )
                }
            }

            // 5. Clean First-Page Section Switcher Tabs
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    HomeContentTab.entries.forEach { tab ->
                        val active = activeTab == tab
                        val countBadge = when (tab) {
                            HomeContentTab.CORE -> "${coreGkWorlds.size}"
                            HomeContentTab.PYQ -> "${pyqWorlds.size}"
                            HomeContentTab.COMPUTER -> "${compWorlds.size}"
                            HomeContentTab.TOOLS -> ""
                        }
                        val pillText = if (countBadge.isNotEmpty()) "${tab.label} ($countBadge)" else tab.label
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (active) SafarColors.Accent else SafarColors.Card,
                            border = BorderStroke(1.dp, if (active) SafarColors.Accent else SafarColors.Border),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { activeTab = tab }
                                .testTag("home_tab_${tab.name.lowercase()}"),
                        ) {
                            Text(
                                text = pillText,
                                color = if (active) SafarColors.AccentInk else SafarColors.Ink,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            )
                        }
                    }
                }
            }

            // 6. Active First-Page Tab Content
            when (activeTab) {
                HomeContentTab.CORE -> {
                    if (weakestRows.isNotEmpty()) {
                        item {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = SafarColors.Card,
                                border = BorderStroke(1.dp, SafarColors.Border),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(
                                        text = "📊 फोकस सुधारें (सबसे कमज़ोर विषय)",
                                        color = SafarColors.Ink,
                                        fontSize = (14f * zoom).sp,
                                        fontWeight = FontWeight.ExtraBold,
                                    )
                                    weakestRows.forEach { (w, pct) ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .minimumInteractiveComponentSize()
                                                .clip(RoundedCornerShape(10.dp))
                                                .clickable { onOpenWorld(w) }
                                                .padding(vertical = 4.dp, horizontal = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        ) {
                                            Text(
                                                text = w.title,
                                                color = SafarColors.Ink,
                                                fontSize = (13f * zoom).sp,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f),
                                            )
                                            Box(
                                                modifier = Modifier
                                                    .width(86.dp)
                                                    .height(7.dp)
                                                    .clip(RoundedCornerShape(999.dp))
                                                    .background(SafarColors.Border),
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxWidth((pct / 100f).coerceIn(0f, 1f))
                                                        .fillMaxHeight()
                                                        .clip(RoundedCornerShape(999.dp))
                                                        .background(SafarColors.OkOutline),
                                                )
                                            }
                                            Text(
                                                text = "$pct%",
                                                color = SafarColors.Muted,
                                                fontSize = 12.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.width(36.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    itemsIndexed(
                        items = coreGkWorlds,
                        key = { _, w -> "core_world_${w.id}" },
                    ) { idx, world ->
                        HomeSubjectWorldCard(
                            world = world,
                            starsMap = starsMap,
                            accentColor = when (idx % 4) {
                                0 -> SafarColors.Accent
                                1 -> SafarColors.Mint
                                2 -> SafarColors.Gold
                                else -> SafarColors.Purple
                            },
                            questionCountOverride = world.totalQuestions,
                            onClick = { onOpenWorld(world) },
                        )
                    }
                }

                HomeContentTab.PYQ -> {
                    item {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = SafarColors.Card,
                            border = BorderStroke(1.5.dp, SafarColors.Gold.copy(alpha = 0.6f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(16.dp))
                                .clickable(onClick = onOpenPyqHub)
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
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "🚂 RRB PYQ Hub (विषय व अध्याय-वार)",
                                            color = SafarColors.Ink,
                                            fontSize = (16f * zoom).sp,
                                            fontWeight = FontWeight.Black,
                                        )
                                        Text(
                                            text = "$pyqQuestionCount PYQs · ${pyqWorlds.size} विषय · NTPC GL/UG & Group-D",
                                            color = SafarColors.Gold,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                    Text(
                                        text = "खोलें ›",
                                        color = SafarColors.Gold,
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                    )
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    HomePyqExamChip.entries.forEach { chip ->
                                        SafarToolPill(
                                            label = chip.label,
                                            highlight = homePyqExam == chip,
                                            tag = "home_pyq_exam_${chip.name.lowercase()}",
                                            onClick = { homePyqExam = chip },
                                        )
                                    }
                                }
                            }
                        }
                    }

                    itemsIndexed(
                        items = filteredPyqWorlds,
                        key = { _, pair -> "home_pyq_${pair.first.id}" },
                    ) { idx, (world, qCount) ->
                        HomeSubjectWorldCard(
                            world = world,
                            starsMap = starsMap,
                            accentColor = when (idx % 4) {
                                0 -> SafarColors.Gold
                                1 -> SafarColors.Accent
                                2 -> SafarColors.Mint
                                else -> SafarColors.Purple
                            },
                            questionCountOverride = qCount,
                            onClick = { onOpenWorld(world) },
                        )
                    }
                }

                HomeContentTab.COMPUTER -> {
                    item {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = SafarColors.Card,
                            border = BorderStroke(1.dp, SafarColors.Mint.copy(alpha = 0.55f)),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(
                                    text = "💻 कंप्यूटर जागरूकता (संपूर्ण एक स्थान पर)",
                                    color = SafarColors.Ink,
                                    fontSize = (16f * zoom).sp,
                                    fontWeight = FontWeight.Black,
                                )
                                Text(
                                    text = "सभी कंप्यूटर अध्याय व RRB NTPC कंप्यूटर PYQ महा-संग्रह यहीं एक साथ उपलब्ध हैं।",
                                    color = SafarColors.Muted,
                                    fontSize = 12.5.sp,
                                    lineHeight = 18.sp,
                                )
                            }
                        }
                    }

                    itemsIndexed(
                        items = compWorlds,
                        key = { _, w -> "comp_world_${w.id}" },
                    ) { idx, world ->
                        HomeSubjectWorldCard(
                            world = world,
                            starsMap = starsMap,
                            accentColor = if (world.isPyqVault) SafarColors.Gold else if (idx % 2 == 0) SafarColors.Mint else SafarColors.Accent,
                            questionCountOverride = world.totalQuestions,
                            onClick = { onOpenWorld(world) },
                        )
                    }
                }

                HomeContentTab.TOOLS -> {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                HomeToolButton("🎯 Study Plan", onOpenStudyPlan, "safar_pill_plan", Modifier.weight(1f))
                                HomeToolButton("📊 Progress", onOpenProgress, "safar_pill_progress", Modifier.weight(1f))
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                HomeToolButton("📖 Chapter Read", onOpenChapterRead, "safar_pill_read", Modifier.weight(1f))
                                HomeToolButton("🧠 Mind Map", onOpenMindMap, "safar_pill_mindmap", Modifier.weight(1f))
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                HomeToolButton("📒 Revision Notes", onOpenRevisionNotes, "safar_pill_notes", Modifier.weight(1f))
                                HomeToolButton("🔍 Search All Qs", onOpenSearch, "safar_pill_search", Modifier.weight(1f))
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                HomeToolButton("✅ GK Quality Audit", onOpenAudit, "safar_pill_audit", Modifier.weight(1f))
                                HomeToolButton("🤖 AI GK Tutor", onOpenAiTutor, "safar_pill_ai", Modifier.weight(1f))
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                HomeToolButton("☁️ Sync", onOpenSync, "safar_pill_sync", Modifier.weight(1f))
                                HomeToolButton("💾 Backup", onOpenBackup, "safar_pill_backup", Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroStatTile(
    value: String,
    label: String,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = SafarColors.Pill,
        border = BorderStroke(1.dp, SafarColors.Border),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 9.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = value,
                color = accent,
                fontSize = 16.sp,
                fontWeight = FontWeight.Black,
                maxLines = 1,
            )
            Text(
                text = label,
                color = SafarColors.Muted,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun HomeSubjectWorldCard(
    world: SafarWorld,
    starsMap: Map<String, Int>,
    accentColor: Color,
    questionCountOverride: Int,
    onClick: () -> Unit,
) {
    val zoom = LocalSafarZoom.current
    val doneCount = remember(world, starsMap) { world.levels.count { (starsMap[it.id] ?: 0) > 0 } }
    val starSum = remember(world, starsMap) { world.levels.sumOf { starsMap[it.id] ?: 0 } }
    val chapCount = remember(world) { world.levels.distinctBy { it.chapterIndex }.size }
    val pct = if (world.levels.isNotEmpty()) ((doneCount * 100f) / world.levels.size).roundToInt() else 0

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = SafarColors.Card,
        border = BorderStroke(1.dp, SafarColors.Border),
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag("safar_world_${world.id}"),
    ) {
        Row(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .width(5.dp)
                    .height(84.dp)
                    .background(accentColor),
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = world.title,
                        color = SafarColors.Ink,
                        fontSize = (17f * zoom).sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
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
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "$questionCountOverride Qs · $chapCount अध्याय · $doneCount/${world.levels.size} लेवल",
                        color = SafarColors.Muted,
                        fontSize = (12.5f * zoom).sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = "⭐ $starSum ($pct%)",
                        color = accentColor,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}

@Composable
private fun HomeToolButton(
    label: String,
    onClick: () -> Unit,
    tag: String,
    modifier: Modifier = Modifier,
) {
    val zoom = LocalSafarZoom.current
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = SafarColors.Card,
        border = BorderStroke(1.dp, SafarColors.Border),
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag(tag),
    ) {
        Text(
            text = label,
            color = SafarColors.Ink,
            fontSize = (13.5f * zoom).sp,
            fontWeight = FontWeight.Bold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
        )
    }
}
