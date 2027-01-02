package com.example.ui.safar

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.size
import com.example.data.ssc.AiPlanBlock
import com.example.data.ssc.AiTutorPlan
import com.example.data.ssc.DayActivityPoint
import com.example.data.ssc.SscProgressSnapshot
import com.example.data.ssc.SscQuestion
import com.example.data.ssc.SubjectProgressStats
import java.text.SimpleDateFormat
import java.util.Locale
import kotlin.math.ceil

data class SafarFeatureTile(
    val title: String,
    val subtitle: String,
    val tag: String,
    val onClick: () -> Unit,
)

@Composable
fun SafarMoreFeaturesScreen(
    tiles: List<SafarFeatureTile>,
    onBack: () -> Unit,
) {
    val zoom = LocalSafarZoom.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SafarColors.HomeGradient)
            .statusBarsPadding(),
    ) {
        SafarStickyHeader(title = "More Features", onBack = onBack)
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .widthIn(max = 640.dp)
                .align(Alignment.CenterHorizontally),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 112.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            itemsIndexed(
                items = tiles.chunked(2),
                key = { idx, _ -> "feat_row_$idx" },
            ) { rowIdx, pair ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    pair.forEachIndexed { colIdx, tile ->
                        val colorIdx = rowIdx * 2 + colIdx
                        val bg = SafarColors.FeatureColors[colorIdx % SafarColors.FeatureColors.size]
                        Surface(
                            shape = RoundedCornerShape(28.dp),
                            color = bg,
                            modifier = Modifier
                                .weight(1f)
                                .height(126.dp)
                                .clip(RoundedCornerShape(28.dp))
                                .clickable(onClick = tile.onClick)
                                .testTag(tile.tag),
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = tile.title,
                                    color = SafarColors.Ink,
                                    fontSize = (18f * zoom).sp,
                                    fontWeight = FontWeight.Black,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = tile.subtitle,
                                    color = SafarColors.Ink.copy(alpha = 0.88f),
                                    fontSize = (12.5f * zoom).sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
            }
            item {
                Spacer(Modifier.height(6.dp))
                SafarWhitePillButton(
                    text = "‹ मेरा सफ़र",
                    onClick = onBack,
                    tag = "safar_more_home_btn",
                )
            }
        }
    }
}

@Composable
fun SafarStudyPlanScreen(
    examDateIso: String,
    todayDone: Int,
    dailyTarget: Int,
    dueRevisionCount: Int,
    weakWorlds: List<Pair<SafarWorld, Int>>,
    totalPendingCoreQs: Int = 0,
    streakDays: Int = 0,
    aiPlan: AiTutorPlan? = null,
    isGeneratingPlan: Boolean = false,
    aiPlanError: String? = null,
    onUpdateDailyTarget: (Int) -> Unit = {},
    onOpenAiCoach: () -> Unit = {},
    onGenerateAiPlan: () -> Unit = {},
    onOpenAiPlanBlock: (AiPlanBlock) -> Unit = {},
    onSaveExamDate: (String) -> Unit,
    onStartDueRevision: () -> Unit,
    onOpenWorld: (SafarWorld) -> Unit,
    onBack: () -> Unit,
) {
    val zoom = LocalSafarZoom.current
    var draftDate by remember(examDateIso) { mutableStateOf(examDateIso) }
    var dateFeedback by remember(examDateIso) { mutableStateOf<String?>(null) }
    val dateRegex = remember { Regex("^\\d{4}-\\d{2}-\\d{2}$") }
    val daysLeft = remember(examDateIso) {
        if (!dateRegex.matches(examDateIso)) null
        else runCatching {
            val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false }
            val dt = fmt.parse(examDateIso) ?: return@runCatching null
            val diff = dt.time - System.currentTimeMillis()
            ceil(diff.toDouble() / 86_400_000.0).toInt().coerceAtLeast(0)
        }.getOrNull()
    }
    val recommendedPace = remember(daysLeft, totalPendingCoreQs) {
        if (daysLeft != null && daysLeft > 0 && totalPendingCoreQs > 0) {
            ceil(totalPendingCoreQs.toDouble() / daysLeft.toDouble()).toInt().coerceIn(10, 250)
        } else null
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SafarColors.Bg)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        SafarStickyHeader(title = "Study Plan", streakDays = streakDays, onBack = onBack)
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .widthIn(max = 640.dp)
                .align(Alignment.CenterHorizontally),
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 10.dp, bottom = 112.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (streakDays > 0 && todayDone < dailyTarget) {
                item(key = "plan_streak_risk") {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = SafarColors.BadDark,
                        border = BorderStroke(1.dp, SafarColors.BadOutline.copy(alpha = 0.6f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("safar_plan_streak_alert"),
                    ) {
                        Text(
                            text = "🔥 ${streakDays}-day streak at risk — solve ${(dailyTarget - todayDone).coerceAtLeast(1)} more Qs today to protect it!",
                            color = SafarColors.Ink,
                            fontSize = (13.5f * zoom).sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                        )
                    }
                }
            }

            item {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = SafarColors.Card,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = "आज: $todayDone / $dailyTarget सवाल",
                            color = SafarColors.Gold,
                            fontSize = (24f * zoom).sp,
                            fontWeight = FontWeight.Black,
                        )
                        val frac = (todayDone.toFloat() / dailyTarget.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(10.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(SafarColors.SegTrack),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(frac)
                                    .height(10.dp)
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(SafarColors.Mint),
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Daily Goal:",
                                color = SafarColors.Muted,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold,
                            )
                            listOf(25, 50, 100).forEach { preset ->
                                SafarToolPill(
                                    label = "$preset Qs",
                                    highlight = dailyTarget == preset,
                                    onClick = { onUpdateDailyTarget(preset) },
                                    tag = "safar_plan_goal_$preset",
                                )
                            }
                        }
                        if (daysLeft != null) {
                            Text(
                                text = "परीक्षा में $daysLeft दिन बाकी ($examDateIso)",
                                color = SafarColors.Ink,
                                fontSize = (15f * zoom).sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        if (recommendedPace != null) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "$totalPendingCoreQs core Qs left · ~$recommendedPace Qs/day pace",
                                    color = SafarColors.Muted,
                                    fontSize = 12.5.sp,
                                    modifier = Modifier.weight(1f).padding(end = 8.dp),
                                )
                                if (dailyTarget != recommendedPace) {
                                    SafarToolPill(
                                        label = "Set Goal $recommendedPace",
                                        highlight = true,
                                        onClick = { onUpdateDailyTarget(recommendedPace) },
                                        tag = "safar_plan_apply_pace",
                                    )
                                }
                            }
                        }
                        SafarToolPill(
                            label = "✨ Ask AI Coach",
                            highlight = true,
                            onClick = onOpenAiCoach,
                            tag = "safar_plan_open_ai_coach",
                        )
                    }
                }
            }

            item {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = SafarColors.Card,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = "परीक्षा की तारीख (YYYY-MM-DD)",
                            color = SafarColors.Ink,
                            fontSize = (15f * zoom).sp,
                            fontWeight = FontWeight.Bold,
                        )
                        OutlinedTextField(
                            value = draftDate,
                            onValueChange = { draftDate = it },
                            placeholder = { Text("2026-08-15", color = SafarColors.Muted) },
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = SafarColors.Pill,
                                unfocusedContainerColor = SafarColors.Pill,
                                focusedBorderColor = SafarColors.Gold,
                                unfocusedBorderColor = SafarColors.Border,
                                focusedTextColor = SafarColors.Ink,
                                unfocusedTextColor = SafarColors.Ink,
                                cursorColor = SafarColors.Gold,
                            ),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        SafarWhitePillButton(
                            text = "Save Exam Date",
                            onClick = {
                                val candidate = draftDate.trim()
                                val valid = candidate.isEmpty() || (dateRegex.matches(candidate) && runCatching {
                                    SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false }.parse(candidate)
                                }.getOrNull() != null)
                                if (valid) {
                                    onSaveExamDate(candidate)
                                    dateFeedback = if (candidate.isEmpty()) "Exam date cleared" else "Saved: $candidate"
                                } else {
                                    dateFeedback = "Enter date as YYYY-MM-DD (e.g. 2026-08-15)"
                                }
                            },
                            tag = "safar_plan_save_date",
                        )
                        if (!dateFeedback.isNullOrBlank()) {
                            Text(
                                text = dateFeedback.orEmpty(),
                                color = if (dateFeedback!!.startsWith("Enter")) SafarColors.BadOutline else SafarColors.OkOutline,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
            }

            item {
                SafarColorPillButton(
                    text = "Daily Revision शुरू करें ($dueRevisionCount due)",
                    bgColor = SafarColors.Cyan,
                    enabled = dueRevisionCount > 0,
                    onClick = onStartDueRevision,
                    tag = "safar_plan_rev_btn",
                )
            }

            // Gemini AI Smart Study Plan Card
            item {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = SafarColors.Card,
                    border = BorderStroke(1.5.dp, SafarColors.Gold.copy(alpha = 0.6f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "✨ AI Smart Plan",
                                color = SafarColors.Gold,
                                fontSize = (17f * zoom).sp,
                                fontWeight = FontWeight.Black,
                            )
                            SafarToolPill(
                                label = when {
                                    isGeneratingPlan -> "⏳ बना रहा…"
                                    aiPlan != null -> "↻ Refresh"
                                    else -> "✨ बनाएँ"
                                },
                                highlight = aiPlan == null,
                                onClick = { if (!isGeneratingPlan) onGenerateAiPlan() },
                                tag = "safar_ai_plan_btn",
                            )
                        }
                        if (isGeneratingPlan) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                CircularProgressIndicator(
                                    color = SafarColors.Gold,
                                    strokeWidth = 2.5.dp,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    text = "आपकी कमज़ोरी के हिसाब से आज का AI प्लान बन रहा है…",
                                    color = SafarColors.Muted,
                                    fontSize = 13.sp,
                                )
                            }
                        } else if (aiPlan != null) {
                            Text(
                                text = aiPlan.greeting,
                                color = SafarColors.Ink,
                                fontSize = (14.5f * zoom).sp,
                                fontWeight = FontWeight.Bold,
                            )
                            if (aiPlan.focusReason.isNotBlank()) {
                                Text(
                                    text = aiPlan.focusReason,
                                    color = SafarColors.Muted,
                                    fontSize = (13f * zoom).sp,
                                )
                            }
                            aiPlan.blocks.forEach { block ->
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = SafarColors.Pill,
                                    border = BorderStroke(1.dp, SafarColors.Border),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(16.dp))
                                        .clickable { onOpenAiPlanBlock(block) },
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Text(
                                                text = block.label,
                                                color = SafarColors.Ink,
                                                fontSize = (13.5f * zoom).sp,
                                                fontWeight = FontWeight.ExtraBold,
                                            )
                                            if (block.goal.isNotBlank()) {
                                                Text(
                                                    text = block.goal,
                                                    color = SafarColors.Muted,
                                                    fontSize = 12.sp,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                        }
                                        Text(
                                            text = "${block.minutes}m ›",
                                            color = SafarColors.Mint,
                                            fontSize = 12.5.sp,
                                            fontWeight = FontWeight.Black,
                                            modifier = Modifier.padding(start = 8.dp),
                                        )
                                    }
                                }
                            }
                        } else {
                            Text(
                                text = "आपके रियल टेस्ट डेटा और गलतियों को देखकर Gemini AI 45–60 मिनट का सटीक दैनिक प्लान बनाएगा।",
                                color = SafarColors.Muted,
                                fontSize = (13f * zoom).sp,
                            )
                        }
                        if (!aiPlanError.isNullOrBlank()) {
                            Text(aiPlanError, color = SafarColors.BadOutline, fontSize = 12.sp)
                        }
                    }
                }
            }

            if (weakWorlds.isNotEmpty()) {
                item {
                    Text(
                        text = "कमज़ोर विषय (पहले पढ़ें)",
                        color = SafarColors.Muted,
                        fontSize = (14f * zoom).sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
                itemsIndexed(weakWorlds, key = { _, p -> "weak_w_${p.first.id}" }) { _, (world, acc) ->
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = SafarColors.Card,
                        border = BorderStroke(1.dp, SafarColors.Accent.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(20.dp))
                            .clickable { onOpenWorld(world) },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = world.title,
                                color = SafarColors.Ink,
                                fontWeight = FontWeight.Black,
                                fontSize = (16.5f * zoom).sp,
                                modifier = Modifier.weight(1f).padding(end = 10.dp),
                            )
                            Text(
                                text = "$acc% Acc ›",
                                color = SafarColors.Accent,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = (14f * zoom).sp,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SafarProgressScreen(
    totalAnswered: Int,
    uniqueSolved: Int = totalAnswered,
    totalQuestions: Int = 0,
    accuracyPct: Int,
    masteredCount: Int,
    weakCount: Int = 0,
    readinessPct: Int = 0,
    streakDays: Int,
    last7Days: List<DayActivityPoint>,
    worlds: List<SafarWorld>,
    subjectStats: Map<Int, SubjectProgressStats>,
    starsMap: Map<String, Int>,
    progress: SscProgressSnapshot? = null,
    wrongReasonCounts: Map<String, Int> = emptyMap(),
    onOpenWorld: (SafarWorld) -> Unit = {},
    onPracticeWeakLevel: ((SafarWorld, SafarLevel) -> Unit)? = null,
    onOpenWeakHub: () -> Unit = {},
    onOpenAiPlan: () -> Unit = {},
    onBack: () -> Unit,
) {
    val zoom = LocalSafarZoom.current
    val maxDay = (last7Days.maxOfOrNull { it.count } ?: 1).coerceAtLeast(1)

    // Compute TRUE per-world metrics (so split worlds like Biology/Physics/Chemistry never share the same %)
    data class WorldAnalytics(
        val world: SafarWorld,
        val doneLevels: Int,
        val uniqueSolved: Int,
        val totalAttempts: Int,
        val accuracy: Int,
        val weakCount: Int,
    )
    val worldAnalytics = remember(worlds, starsMap, subjectStats, progress) {
        worlds.map { w ->
            val doneLevels = w.levels.count { (starsMap[it.id] ?: 0) > 0 }
            if (progress != null) {
                var uSolved = 0
                var attSum = 0
                var okSum = 0
                var wWeak = 0
                val seen = HashSet<String>(w.totalQuestions)
                w.levels.forEach { lvl ->
                    lvl.questions.forEach { q ->
                        if (!seen.add(q.id)) return@forEach
                        val a = progress.attempts[q.id]
                        if (a != null && a.attempts > 0) {
                            uSolved++
                            attSum += a.attempts
                            okSum += a.correct
                        }
                        val m = progress.memory[q.id]
                        if (m != null && q.id !in progress.known && (m.wrong > 0 || m.box == 0)) {
                            wWeak++
                        }
                    }
                }
                val acc = if (attSum > 0) ((okSum * 100f) / attSum).toInt().coerceIn(0, 100) else 0
                WorldAnalytics(w, doneLevels, uSolved, attSum, acc, wWeak)
            } else {
                val st = subjectStats[w.subjectIndex]
                WorldAnalytics(
                    world = w,
                    doneLevels = doneLevels,
                    uniqueSolved = st?.attempted ?: 0,
                    totalAttempts = st?.attempted ?: 0,
                    accuracy = st?.accuracy ?: 0,
                    weakCount = st?.weak ?: 0,
                )
            }
        }
    }

    val weakLevels = remember(worlds, progress) {
        if (progress == null) emptyList()
        else worlds.flatMap { w ->
            w.levels.mapNotNull { lvl ->
                val bad = lvl.questions.count { q ->
                    val m = progress.memory[q.id]
                    m != null && q.id !in progress.known && m.wrong > 0 && m.box < 3
                }
                if (bad > 0) Triple(w, lvl, bad) else null
            }
        }.sortedByDescending { it.third }.take(5)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SafarColors.Bg)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        SafarStickyHeader(title = "Progress & Analysis", streakDays = streakDays, onBack = onBack)
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .widthIn(max = 640.dp)
                .align(Alignment.CenterHorizontally),
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 10.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    StatBubble(
                        value = "$uniqueSolved",
                        label = if (totalQuestions > 0) "/ $totalQuestions Solved" else "Solved",
                        color = SafarColors.Accent,
                        modifier = Modifier.weight(1f),
                    )
                    StatBubble("$accuracyPct%", "Accuracy", SafarColors.Cyan, Modifier.weight(1f))
                    StatBubble("$masteredCount", "Mastered", SafarColors.Mint, Modifier.weight(1f))
                }
            }

            item {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = SafarColors.Card,
                    border = BorderStroke(1.dp, SafarColors.Gold.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column {
                                Text(
                                    text = "Exam Readiness: $readinessPct%",
                                    color = SafarColors.Gold,
                                    fontSize = (17f * zoom).sp,
                                    fontWeight = FontWeight.Black,
                                )
                                Text(
                                    text = "Attempts: $totalAnswered · Weak: $weakCount",
                                    color = SafarColors.Muted,
                                    fontSize = 12.5.sp,
                                )
                            }
                            SafarToolPill(
                                label = "✨ Study Plan",
                                highlight = true,
                                onClick = onOpenAiPlan,
                                tag = "progress_open_ai_plan",
                            )
                        }
                        if (weakCount > 0) {
                            SafarWhitePillButton(
                                text = "Practice Weak Topics ($weakCount) →",
                                tag = "progress_fix_weak_btn",
                                onClick = onOpenWeakHub,
                            )
                        }
                    }
                }
            }

            item {
                val timed = remember(progress) {
                    progress?.attempts?.values?.filter { it.timeTakenMs > 0L }.orEmpty()
                }
                val fastCnt = timed.count { it.timeTakenMs <= 8_000L }
                val steadyCnt = timed.count { it.timeTakenMs in 8_001L..35_000L }
                val slowCnt = timed.count { it.timeTakenMs > 35_000L }
                val avgSec = if (timed.isNotEmpty()) {
                    ((timed.sumOf { it.timeTakenMs }.toDouble() / timed.size.toDouble()) / 1000.0).toInt()
                } else 0
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = SafarColors.Card,
                    border = BorderStroke(1.dp, SafarColors.Border),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("progress_speed_card"),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "⏱ Speed & Pace Diagnostics",
                                color = SafarColors.Ink,
                                fontSize = (15.5f * zoom).sp,
                                fontWeight = FontWeight.Black,
                            )
                            Text(
                                text = if (timed.isNotEmpty()) "Avg ~${avgSec}s / Q" else "No timing yet",
                                color = SafarColors.Cyan,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                            )
                        }
                        if (timed.isEmpty()) {
                            Text(
                                text = "Practice a quiz or mock test to measure per-question solving speed.",
                                color = SafarColors.Muted,
                                fontSize = 12.5.sp,
                            )
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                StatBubble("$fastCnt", "Fast ≤8s", SafarColors.Mint, Modifier.weight(1f))
                                StatBubble("$steadyCnt", "Steady", SafarColors.Cyan, Modifier.weight(1f))
                                StatBubble("$slowCnt", "Slow >35s", SafarColors.BadOutline, Modifier.weight(1f))
                            }
                        }
                    }
                }
            }

            if (wrongReasonCounts.isNotEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = SafarColors.Card,
                        border = BorderStroke(1.dp, SafarColors.Border),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(
                                text = "Mistake Pattern Breakdown",
                                color = SafarColors.Ink,
                                fontSize = (15.5f * zoom).sp,
                                fontWeight = FontWeight.Black,
                            )
                            val labels = listOf(
                                "concept" to "Concept Gap",
                                "silly" to "Silly Error",
                                "guess" to "Wild Guess",
                                "time" to "Time Pressure",
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                labels.forEach { (key, title) ->
                                    val cnt = wrongReasonCounts[key] ?: 0
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = SafarColors.Pill,
                                        border = BorderStroke(1.dp, if (cnt > 0) SafarColors.Accent.copy(alpha = 0.4f) else SafarColors.Border),
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 10.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(2.dp),
                                        ) {
                                            Text(
                                                text = "$cnt",
                                                color = if (cnt > 0) SafarColors.Accent else SafarColors.Muted,
                                                fontSize = 16.sp,
                                                fontWeight = FontWeight.Black,
                                            )
                                            Text(
                                                text = title,
                                                color = SafarColors.Muted,
                                                fontSize = 10.5.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = SafarColors.Card,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = "पिछले 7 दिन",
                            color = SafarColors.Ink,
                            fontSize = (16f * zoom).sp,
                            fontWeight = FontWeight.Black,
                        )
                        if (last7Days.all { it.count == 0 }) {
                            Text(
                                text = "अभी कोई हालिया प्रयास नहीं है। आज का पहला क्विज़ शुरू करें!",
                                color = SafarColors.Muted,
                                fontSize = 13.sp,
                            )
                        } else {
                            last7Days.forEach { pt ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Text(
                                        text = pt.label,
                                        color = SafarColors.Muted,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.width(34.dp),
                                    )
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(14.dp)
                                            .clip(RoundedCornerShape(999.dp))
                                            .background(SafarColors.SegTrack),
                                    ) {
                                        val frac = (pt.count.toFloat() / maxDay.toFloat()).coerceIn(0f, 1f)
                                        if (frac > 0f) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth(frac)
                                                    .height(14.dp)
                                                    .clip(RoundedCornerShape(999.dp))
                                                    .background(SafarColors.Mint),
                                            )
                                        }
                                    }
                                    Text(
                                        text = "${pt.count}",
                                        color = SafarColors.Ink,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        textAlign = TextAlign.End,
                                        modifier = Modifier.width(32.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (weakLevels.isNotEmpty()) {
                item {
                    Text(
                        text = "Weakest Chapters (Tap to Practice)",
                        color = SafarColors.Muted,
                        fontSize = (14f * zoom).sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
                itemsIndexed(weakLevels, key = { i, t -> "weak_lvl_${i}_${t.second.id}" }) { _, (w, lvl, bad) ->
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = SafarColors.Card,
                        border = BorderStroke(1.dp, SafarColors.BadOutline.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(18.dp))
                            .clickable {
                                if (onPracticeWeakLevel != null) onPracticeWeakLevel(w, lvl) else onOpenWorld(w)
                            },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                                Text(lvl.chapterTitle, color = SafarColors.Ink, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("${w.title} · L${lvl.levelNumber} (${lvl.questions.size} Qs)", color = SafarColors.Muted, fontSize = 12.sp)
                            }
                            Text("$bad weak · Quiz ›", color = SafarColors.BadOutline, fontSize = 12.5.sp, fontWeight = FontWeight.Black)
                        }
                    }
                }
            }

            item {
                Text(
                    text = "विषय-वार प्रगति (टैप करके खोलें)",
                    color = SafarColors.Muted,
                    fontSize = (14f * zoom).sp,
                    fontWeight = FontWeight.Bold,
                )
            }

            itemsIndexed(worldAnalytics, key = { _, wa -> "prog_${wa.world.id}" }) { idx, wa ->
                val w = wa.world
                val accent = SafarColors.WorldColors[idx % SafarColors.WorldColors.size]
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = SafarColors.Card,
                    border = BorderStroke(1.5.dp, accent.copy(alpha = 0.6f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .clickable { onOpenWorld(w) },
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
                            Text(w.title, color = SafarColors.Ink, fontWeight = FontWeight.ExtraBold, fontSize = (16f * zoom).sp, modifier = Modifier.weight(1f))
                            Text(
                                text = if (wa.totalAttempts > 0) "${wa.accuracy}% सटीक" else "शुरू नहीं",
                                color = if (wa.totalAttempts > 0) SafarColors.Gold else SafarColors.Muted,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.5.sp,
                            )
                        }
                        Text(
                            text = "${wa.doneLevels}/${w.levels.size} भाग · ${wa.uniqueSolved}/${w.totalQuestions} सवाल${if (wa.weakCount > 0) " · ${wa.weakCount} कमज़ोर" else ""}",
                            color = SafarColors.Muted,
                            fontSize = 12.sp,
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(SafarColors.SegTrack),
                        ) {
                            val frac = (wa.uniqueSolved.toFloat() / w.totalQuestions.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(frac)
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(accent),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatBubble(value: String, label: String, color: androidx.compose.ui.graphics.Color, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = SafarColors.Card,
        border = BorderStroke(1.2.dp, color.copy(alpha = 0.5f)),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(vertical = 15.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(value, color = color, fontSize = 22.sp, fontWeight = FontWeight.Black)
            Text(label, color = SafarColors.Muted, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
fun SafarSavedOrMistakesScreen(
    title: String,
    questions: List<SscQuestion>,
    bookmarkedIds: Set<String>,
    isMistakesMode: Boolean = false,
    showTopHeader: Boolean = true,
    isGeneratingAiRescue: Boolean = false,
    aiRescueError: String? = null,
    onGenerateAiRescue: (() -> Unit)? = null,
    onStartQuiz: () -> Unit,
    onToggleBookmark: (String) -> Unit,
    onBack: () -> Unit,
) {
    val zoom = LocalSafarZoom.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SafarColors.Bg)
            .then(if (showTopHeader) Modifier.statusBarsPadding() else Modifier),
    ) {
        if (showTopHeader) {
            SafarStickyHeader(title = "$title (${questions.size})", onBack = onBack)
        }
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .widthIn(max = 640.dp)
                .align(Alignment.CenterHorizontally),
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 10.dp, bottom = 112.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (questions.isNotEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SafarWhitePillButton(
                            text = "इनका क्विज़ शुरू करें (${questions.size.coerceAtMost(30)})",
                            onClick = onStartQuiz,
                            tag = "safar_list_quiz_btn",
                        )
                        if (isMistakesMode && onGenerateAiRescue != null) {
                            SafarColorPillButton(
                                text = if (isGeneratingAiRescue) "⏳ AI Rescue टेस्ट बना रहा…" else "🧠 AI NTPC 2026 Rescue Test बनाएँ",
                                bgColor = SafarColors.Purple,
                                enabled = !isGeneratingAiRescue,
                                onClick = onGenerateAiRescue,
                                heightDp = 52,
                                tag = "safar_ai_rescue_btn",
                            )
                        }
                        if (!aiRescueError.isNullOrBlank()) {
                            Text(
                                text = aiRescueError,
                                color = SafarColors.BadOutline,
                                fontSize = 12.sp,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
            } else {
                item {
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = SafarColors.Card,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = "अभी यहाँ कोई सवाल नहीं है।",
                            color = SafarColors.Muted,
                            fontSize = (16f * zoom).sp,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(28.dp),
                        )
                    }
                }
            }
            itemsIndexed(questions.take(100), key = { idx, q -> "sm_${idx}_${q.id}" }) { _, q ->
                val saved = q.id in bookmarkedIds
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = SafarColors.Card,
                    modifier = Modifier.fillMaxWidth(),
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
                                text = safarCleanName(q.sectionLabel),
                                color = SafarColors.Gold,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            SafarToolPill(
                                label = if (saved) "★" else "☆",
                                highlight = saved,
                                onClick = { onToggleBookmark(q.id) },
                            )
                        }
                        Text(q.prompt, color = SafarColors.Ink, fontSize = (15.5f * zoom).sp, fontWeight = FontWeight.Bold)
                        Text("✓ ${q.correctAnswer}", color = SafarColors.Mint, fontSize = (14f * zoom).sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

@Composable
fun SafarRevisionNotesScreen(
    worlds: List<SafarWorld>,
    onStartLevel: (SafarWorld, SafarLevel) -> Unit,
    onBack: () -> Unit,
) {
    val zoom = LocalSafarZoom.current
    var selectedWorld by remember(worlds) { mutableStateOf(worlds.firstOrNull()) }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SafarColors.Bg)
            .statusBarsPadding(),
    ) {
        SafarStickyHeader(title = "Revision Notes", onBack = onBack)
        if (worlds.isNotEmpty()) {
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .widthIn(max = 640.dp)
                    .align(Alignment.CenterHorizontally),
                contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 8.dp, bottom = 112.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        worlds.chunked(2).forEach { pair ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                pair.forEach { w ->
                                    SafarToolPill(
                                        label = w.title,
                                        highlight = selectedWorld?.id == w.id,
                                        onClick = { selectedWorld = w },
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                                if (pair.size == 1) Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }
                val active = selectedWorld ?: worlds.first()
                itemsIndexed(active.levels, key = { _, lvl -> "note_${lvl.id}" }) { _, lvl ->
                    val sampleFacts = lvl.questions.take(4)
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = SafarColors.Card,
                        modifier = Modifier.fillMaxWidth(),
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
                                    text = "L${lvl.levelNumber} · ${lvl.chapterTitle}",
                                    color = SafarColors.Gold,
                                    fontSize = (15f * zoom).sp,
                                    fontWeight = FontWeight.Black,
                                    modifier = Modifier.weight(1f),
                                )
                                SafarToolPill(
                                    label = "Quiz ▶",
                                    onClick = { onStartLevel(active, lvl) },
                                )
                            }
                            sampleFacts.forEach { q ->
                                Text(
                                    text = "• ${q.prompt} → ${q.correctAnswer}",
                                    color = SafarColors.Ink,
                                    fontSize = (13.5f * zoom).sp,
                                    lineHeight = (19f * zoom).sp,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
