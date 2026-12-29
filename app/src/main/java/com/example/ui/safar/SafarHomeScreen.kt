package com.example.ui.safar

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import java.text.SimpleDateFormat
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.roundToInt

/**
 * Exact Mera Safar v32 home screen mirroring home(), premium(), and dash()
 * from Mera_Safar_v32__1__0b9647e3.html.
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
) {
    val zoom = LocalSafarZoom.current
    val coreWorlds = remember(worlds) { worlds.filter { !it.isPyqVault } }
    val pyqWorlds = remember(worlds) { worlds.filter { it.isPyqVault } }
    val pyqQuestionCount = remember(pyqWorlds) { pyqWorlds.sumOf { it.totalQuestions } }

    // Compute exact v32 XP, Level, Readiness Score, and weakest subjects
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
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Header: Top-left Quick Controls (Theme / Size / Lang) | "मेरा सफ़र v32" | "🔥 X दिन"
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
                    Text(
                        text = buildAnnotatedString {
                            withStyle(
                                SpanStyle(
                                    color = SafarColors.Ink,
                                    fontSize = (23f * zoom).sp,
                                    fontWeight = FontWeight.Black,
                                )
                            ) {
                                append("मेरा सफ़र ")
                            }
                            withStyle(
                                SpanStyle(
                                    color = SafarColors.Accent,
                                    fontSize = (12.5f * zoom).sp,
                                    fontWeight = FontWeight.ExtraBold,
                                )
                            ) {
                                append("v32")
                            }
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("safar_home_title"),
                    )
                    Text(
                        text = "🔥 $streakDays दिन${if (isSyncing) " · ⏳" else ""}",
                        color = SafarColors.Gold,
                        fontSize = (14f * zoom).sp,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.testTag("safar_streak_badge"),
                    )
                }
            }

            // Premium Daily Goal Ring Card
            item {
                val ringTrack = SafarColors.HeatEmpty
                val ringFill = SafarColors.Mint
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = SafarColors.Card,
                    border = BorderStroke(1.dp, SafarColors.Border),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("safar_xp_card"),
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier.size(86.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val stroke = 9.dp.toPx()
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
                                fontSize = (14.5f * zoom).sp,
                                fontWeight = FontWeight.ExtraBold,
                            )
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                text = "Level $userLevel",
                                color = SafarColors.Ink,
                                fontSize = (17f * zoom).sp,
                                fontWeight = FontWeight.Black,
                            )
                            Text(
                                text = "$xp XP · अगले level में $xpToNext",
                                color = SafarColors.Muted,
                                fontSize = (13.5f * zoom).sp,
                                fontWeight = FontWeight.Medium,
                            )
                            Text(
                                text = if (todayDone >= dailyGoal) "🏅 आज का goal पूरा" else "आज का goal: $dailyGoal सवाल",
                                color = if (todayDone >= dailyGoal) SafarColors.OkOutline else SafarColors.Ink,
                                fontSize = (13.5f * zoom).sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }

            // Primary Action: ⚡ Smart Practice
            item {
                SafarWhitePillButton(
                    text = "⚡ Smart Practice",
                    onClick = onSmartPractice,
                    tag = "safar_smart_practice_btn",
                )
            }

            // Readiness Score Card
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = SafarColors.Card,
                    border = BorderStroke(1.dp, SafarColors.Border),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = if (daysToExam > 0) "तैयारी score · Exam $daysToExam दिन में" else "तैयारी score",
                            color = SafarColors.Muted,
                            fontSize = (13f * zoom).sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = buildAnnotatedString {
                                withStyle(
                                    SpanStyle(
                                        color = SafarColors.Ink,
                                        fontSize = (38f * zoom).sp,
                                        fontWeight = FontWeight.Black,
                                    )
                                ) {
                                    append("$readinessScore")
                                }
                                withStyle(
                                    SpanStyle(
                                        color = SafarColors.Muted,
                                        fontSize = (18f * zoom).sp,
                                        fontWeight = FontWeight.Bold,
                                    )
                                ) {
                                    append(" / 100")
                                }
                            }
                        )
                        Text(
                            text = "app के सवालों पर आधारित अंदाज़ा",
                            color = SafarColors.Muted,
                            fontSize = (12f * zoom).sp,
                        )
                    }
                }
            }

            // Today's Plan Card (आज का plan)
            item {
                val weakestWorld = weakestRows.firstOrNull()?.first ?: coreWorlds.firstOrNull() ?: worlds.firstOrNull()
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = SafarColors.Card,
                    border = BorderStroke(1.dp, SafarColors.Border),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = "आज का plan",
                            color = SafarColors.Ink,
                            fontSize = (15.5f * zoom).sp,
                            fontWeight = FontWeight.ExtraBold,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            HomeToolButton(
                                label = "Revision · $dueRevisionCount",
                                onClick = onOpenDailyRevision,
                                tag = "safar_plan_rev_quick",
                                modifier = Modifier.weight(1f),
                            )
                            HomeToolButton(
                                label = if (weakestRows.isNotEmpty() && weakestWorld != null) {
                                    "कमज़ोर: ${weakestWorld.title}"
                                } else {
                                    "पहला test दें"
                                },
                                onClick = {
                                    if (weakestWorld != null) onOpenWorld(weakestWorld)
                                    else onOpenMockTest()
                                },
                                tag = "safar_plan_weak_quick",
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }

            // Weakest Accuracy Card
            if (weakestRows.isNotEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = SafarColors.Card,
                        border = BorderStroke(1.dp, SafarColors.Border),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(
                                text = "Accuracy (सबसे कमज़ोर पहले)",
                                color = SafarColors.Ink,
                                fontSize = (15f * zoom).sp,
                                fontWeight = FontWeight.ExtraBold,
                            )
                            weakestRows.forEach { (w, pct) ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onOpenWorld(w) }
                                        .padding(vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Text(
                                        text = w.title,
                                        color = SafarColors.Ink,
                                        fontSize = (13.5f * zoom).sp,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Box(
                                        modifier = Modifier
                                            .width(96.dp)
                                            .height(8.dp)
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
                                        fontSize = (13f * zoom).sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.width(38.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Subject-wise RRB PYQ Bank Hub Entry Card
            if (pyqWorlds.isNotEmpty()) {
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
                        Row(modifier = Modifier.fillMaxWidth()) {
                            Box(
                                modifier = Modifier
                                    .width(5.dp)
                                    .height(86.dp)
                                    .background(SafarColors.Gold),
                            )
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(3.dp),
                                ) {
                                    Text(
                                        text = "📚 Subject-wise RRB PYQ Bank",
                                        color = SafarColors.Ink,
                                        fontSize = (18f * zoom).sp,
                                        fontWeight = FontWeight.Black,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = "${pyqWorlds.size} विषय · $pyqQuestionCount PYQs · व्याख्या सहित",
                                        color = SafarColors.Gold,
                                        fontSize = (13f * zoom).sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = "NTPC CBT-1 GL (2025) · Group-D GK & Science",
                                        color = SafarColors.Muted,
                                        fontSize = (11.5f * zoom).sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Text(
                                    text = "›",
                                    color = SafarColors.Gold,
                                    fontSize = 26.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(start = 8.dp),
                                )
                            }
                        }
                    }
                }
            }

            // Subject World Cards (#171d26 surface + 5.dp left border #8fb4ff)
            itemsIndexed(
                items = coreWorlds,
                key = { _, w -> "world_${w.id}" },
            ) { _, world ->
                val doneCount = world.levels.count { (starsMap[it.id] ?: 0) > 0 }
                val starSum = world.levels.sumOf { starsMap[it.id] ?: 0 }

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = SafarColors.Card,
                    border = BorderStroke(1.dp, SafarColors.Border),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { onOpenWorld(world) }
                        .testTag("safar_world_${world.id}"),
                ) {
                    Row(modifier = Modifier.fillMaxWidth()) {
                        Box(
                            modifier = Modifier
                                .width(5.dp)
                                .height(78.dp)
                                .background(SafarColors.Accent),
                        )
                        Row(
                            modifier = Modifier
                                .weight(1f)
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
                                    fontSize = (18.5f * zoom).sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "$doneCount / ${world.levels.size} लेवल · ⭐ $starSum",
                                    color = SafarColors.Muted,
                                    fontSize = (13.5f * zoom).sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Text(
                                text = "›",
                                color = SafarColors.Muted,
                                fontSize = 26.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(start = 8.dp),
                            )
                        }
                    }
                }
            }

            // Resume Quiz button (if unfinished)
            if (hasUnfinishedQuiz) {
                item {
                    Spacer(Modifier.height(4.dp))
                    SafarWhitePillButton(
                        text = "▶ Resume Quiz",
                        onClick = onResumeQuiz,
                        tag = "safar_resume_btn",
                    )
                }
            }

            // Tool Grid Row 1 (matches v32 `.tools`)
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        HomeToolButton("🔁 Daily Revision ($dueRevisionCount)", onOpenDailyRevision, "safar_pill_revision", Modifier.weight(1f))
                        HomeToolButton("📝 Mock Test", onOpenMockTest, "safar_pill_mock", Modifier.weight(1f))
                    }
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
                        HomeToolButton("📒 Revision Notes", onOpenRevisionNotes, "safar_pill_notes", Modifier.weight(1f))
                        HomeToolButton("🃏 Flashcards", onOpenFlashcards, "safar_pill_flashcards", Modifier.weight(1f))
                    }
                }
            }

            // Tool Grid Row 2 (matches v32 second `.tools`)
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        HomeToolButton("⭐ Saved ($savedCount)", onOpenSaved, "safar_pill_saved", Modifier.weight(1f))
                        HomeToolButton("❌ Mistakes ($mistakeCount)", onOpenMistakes, "safar_pill_mistakes", Modifier.weight(1f))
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
