package com.example.ui.ssc

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Computer
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.ssc.DayActivityPoint
import com.example.data.ssc.SscSubScreen
import com.example.data.ssc.SscSubject
import com.example.data.ssc.SubjectProgressStats
import com.example.ui.theme.StudioSage
import com.example.ui.theme.TerracottaSecondary
import com.example.viewmodel.SscTutorUiState
import com.example.viewmodel.SscTutorViewModel

@Composable
fun SscDashboardScreen(
    state: SscTutorUiState,
    viewModel: SscTutorViewModel,
) {
    val bank = state.bank ?: return
    val ov = state.overallStats
    val fixPack = state.progress.fixPack
    val lastRead = state.progress.lastRead
    val gkSubjects = bank.subjects.filter { !it.isComp }
    val compSubjects = bank.subjects.filter { it.isComp }
    val ringBg = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.22f)
    val ringFg = MaterialTheme.colorScheme.onPrimary

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Rich Hero Analytics Card with Readiness Ring + Streaks
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                MaterialTheme.colorScheme.primary,
                                MaterialTheme.colorScheme.tertiary.copy(alpha = 0.88f)
                            )
                        )
                    )
                    .padding(18.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(78.dp)) {
                            Canvas(Modifier.fillMaxSize()) {
                                val st = Stroke(width = 8.dp.toPx(), cap = StrokeCap.Round)
                                drawArc(ringBg, 0f, 360f, false, style = st)
                                drawArc(ringFg, -90f, (ov.readiness / 100f).coerceIn(0f, 1f) * 360f, false, style = st)
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = "${ov.readiness}%",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = ringFg
                                )
                                Text(
                                    text = "READY",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ringFg.copy(alpha = 0.8f),
                                    fontSize = 9.sp
                                )
                            }
                        }

                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "SSC + COMPUTER MASTER",
                                style = MaterialTheme.typography.labelSmall,
                                color = ringFg.copy(alpha = 0.85f),
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${bank.allQuestions.size} Qs • ${bank.subjects.size} Subjects",
                                style = MaterialTheme.typography.titleMedium,
                                color = ringFg,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = ringFg.copy(alpha = 0.16f)
                                ) {
                                    Text(
                                        text = "🔥 ${state.studyStreakDays}d streak",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ringFg,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = ringFg.copy(alpha = 0.16f)
                                ) {
                                    Text(
                                        text = "Best ${state.progress.bestStreak}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ringFg,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        HeroMetricTile("Easy", ov.masteredCount.toString(), Modifier.weight(1f))
                        HeroMetricTile("Weak", ov.weakCount.toString(), Modifier.weight(1f))
                        HeroMetricTile("Acc", "${ov.accuracy}%", Modifier.weight(1f))
                        HeroMetricTile("Today", ov.todayCount.toString(), Modifier.weight(1f))
                        HeroMetricTile("Read", ov.readCount.toString(), Modifier.weight(1f))
                    }
                }
            }
        }

        // 7-Day Activity Chart
        if (state.last7Days.isNotEmpty()) {
            item {
                WeeklyActivityCard(state.last7Days, ov.todayCount)
            }
        }

        // Continue Last Read Spotlight
        if (lastRead != null) {
            val lSubj = bank.subjects.getOrNull(lastRead.subjectIndex)
            val lChap = lSubj?.chapters?.getOrNull(lastRead.chapterIndex)
            if (lSubj != null && lChap != null) {
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { viewModel.openChapterReader(lSubj.index, lChap.index) }
                            .testTag("ssc_continue_read_card")
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.AutoMirrored.Filled.MenuBook, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Column(Modifier.weight(1f)) {
                                Text("Continue Reading", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                Text("${lSubj.name} › ${lChap.name}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Resume")
                        }
                    }
                }
            }
        }

        // Latest Test Fixes Report Card Banner
        if (fixPack != null) {
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = if (fixPack.pendingCount > 0) TerracottaSecondary.copy(alpha = 0.12f) else StudioSage.copy(alpha = 0.14f),
                    border = BorderStroke(
                        1.dp,
                        if (fixPack.pendingCount > 0) TerracottaSecondary.copy(alpha = 0.45f) else StudioSage.copy(alpha = 0.45f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .clickable { viewModel.navigateTo(SscSubScreen.FIXES) }
                        .testTag("ssc_latest_fixes_banner")
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(
                                    Icons.Default.Build,
                                    contentDescription = "Fixes",
                                    tint = if (fixPack.pendingCount > 0) TerracottaSecondary else StudioSage
                                )
                                Column {
                                    Text("Latest Test Fix Report Card", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text(
                                        "Score ${fixPack.score}/100 • ${fixPack.pendingCount} Pending / ${fixPack.fixedCount} Fixed",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Open fixes")
                        }
                        LinearProgressIndicator(
                            progress = { fixPack.progressFraction },
                            modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape),
                            color = StudioSage,
                            trackColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f),
                        )
                    }
                }
            }
        }

        // Power Mode Bento Grid (Matches all HTML power workflows!)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    BentoActionCard(
                        icon = Icons.Default.EmojiEvents,
                        title = "100-Marks Test",
                        subtitle = "50Q×2 / 100Q×1 + AI Plan",
                        accent = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f).testTag("ssc_open_diag100_btn"),
                        onClick = { viewModel.navigateTo(SscSubScreen.DIAG_SETUP) }
                    )
                    BentoActionCard(
                        icon = Icons.Default.AutoAwesome,
                        title = "AI GK Tutor",
                        subtitle = "Plan • Tests • Chat • Lab",
                        accent = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.weight(1f).testTag("ssc_open_ai_tutor_btn"),
                        onClick = { viewModel.navigateTo(SscSubScreen.AI_TUTOR) }
                    )
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    BentoActionCard(
                        icon = Icons.Default.Psychology,
                        title = "Recall (${state.dueRecallCount})",
                        subtitle = "SRS Leitner Flashcards",
                        accent = StudioSage,
                        modifier = Modifier.weight(1f).testTag("ssc_open_recall_btn"),
                        onClick = { viewModel.navigateTo(SscSubScreen.RECALL) }
                    )
                    BentoActionCard(
                        icon = Icons.Default.Warning,
                        title = "Weak Hub (${ov.weakCount})",
                        subtitle = "Priority rescue & triage",
                        accent = TerracottaSecondary,
                        modifier = Modifier.weight(1f).testTag("ssc_open_weak_hub_btn"),
                        onClick = { viewModel.navigateTo(SscSubScreen.WEAK_HUB) }
                    )
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(
                        onClick = { viewModel.navigateTo(SscSubScreen.CUSTOM_QUIZ) },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f).testTag("ssc_open_custom_quiz_btn")
                    ) {
                        Icon(Icons.Default.Tune, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Custom Quiz", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = { viewModel.navigateTo(SscSubScreen.SEARCH) },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f).testTag("ssc_open_search_btn")
                    ) {
                        Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Search 10.5K", maxLines = 1)
                    }
                }
            }
        }

        // GK Subjects Section
        item {
            SectionHeader("SSC GK & PYQ (${gkSubjects.size})", "${bank.gkQuestionCount} Qs", false)
        }
        items(gkSubjects, key = { "gk_${it.index}" }) { subj ->
            SubjectRowCard(
                subject = subj,
                stats = state.subjectStats[subj.index],
                lang = state.lang,
                onOpenChapters = { viewModel.openSubject(subj.index) },
                onStartQuiz = { viewModel.startSubjectQuiz(subj.index, 20, "smart") }
            )
        }

        // Computer Awareness Section
        item {
            Spacer(Modifier.height(6.dp))
            SectionHeader("Computer Awareness (${compSubjects.size})", "${bank.compQuestionCount} Bilingual", true)
        }
        items(compSubjects, key = { "co_${it.index}" }) { subj ->
            SubjectRowCard(
                subject = subj,
                stats = state.subjectStats[subj.index],
                lang = state.lang,
                onOpenChapters = { viewModel.openSubject(subj.index) },
                onStartQuiz = { viewModel.startSubjectQuiz(subj.index, 20, "smart") }
            )
        }

        item { Spacer(Modifier.height(24.dp)) }
    }
}

@Composable
private fun WeeklyActivityCard(days: List<DayActivityPoint>, todayCount: Int) {
    val maxCnt = days.maxOfOrNull { it.count }?.coerceAtLeast(10) ?: 10
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.22f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("7-Day Practice Rhythm", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                Text("Today: $todayCount Qs", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
            }
            Row(
                modifier = Modifier.fillMaxWidth().height(72.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.Bottom
            ) {
                days.forEachIndexed { idx, d ->
                    val frac = (d.count.toFloat() / maxCnt.toFloat()).coerceIn(0.08f, 1f)
                    val isToday = idx == days.lastIndex
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                        if (d.count > 0) {
                            Text("${d.count}", fontSize = 9.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.Bold)
                        }
                        Box(
                            modifier = Modifier
                                .width(18.dp)
                                .height((40f * frac).dp)
                                .clip(RoundedCornerShape(topStart = 5.dp, topEnd = 5.dp))
                                .background(
                                    when {
                                        d.count == 0 -> MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)
                                        isToday -> MaterialTheme.colorScheme.primary
                                        else -> StudioSage
                                    }
                                )
                        )
                        Spacer(Modifier.height(3.dp))
                        Text(
                            d.label,
                            style = MaterialTheme.typography.labelSmall,
                            fontSize = 10.sp,
                            fontWeight = if (isToday) FontWeight.ExtraBold else FontWeight.Normal
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BentoActionCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = accent.copy(alpha = 0.1f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(accent.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
            }
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun HeroMetricTile(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.14f),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(value, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.onPrimary, maxLines = 1)
            Text(label, style = MaterialTheme.typography.labelSmall, fontSize = 10.sp, color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f))
        }
    }
}

@Composable
private fun SectionHeader(title: String, subtitle: String, isComp: Boolean) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (isComp) {
                Icon(Icons.Default.Computer, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
            } else {
                Icon(Icons.AutoMirrored.Filled.MenuBook, contentDescription = null, tint = TerracottaSecondary, modifier = Modifier.size(18.dp))
            }
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        }
        Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun SubjectRowCard(
    subject: SscSubject,
    stats: SubjectProgressStats?,
    lang: String,
    onOpenChapters: () -> Unit,
    onStartQuiz: () -> Unit,
) {
    val label = if (lang == "en" && subject.nameEn.isNotBlank()) subject.nameEn else subject.name
    val tot = subject.questionCount.coerceAtLeast(1).toFloat()
    val easyFrac = ((stats?.mastered ?: 0) / tot).coerceIn(0f, 1f)
    val weakFrac = ((stats?.weak ?: 0) / tot).coerceIn(0f, 1f)

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.24f)),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onOpenChapters)
            .testTag("ssc_subject_card_${subject.index}")
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(label, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        text = buildString {
                            append("${subject.chapters.size} ch • ${subject.questionCount} Qs")
                            if (stats != null) {
                                if (stats.read > 0) append(" • ${stats.read} read")
                                if (stats.weak > 0) append(" • ${stats.weak} weak")
                                if (stats.attempted > 0) append(" • ${stats.accuracy}%")
                            }
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onStartQuiz, modifier = Modifier.testTag("ssc_subject_quiz_${subject.index}")) {
                        Icon(Icons.Default.PlayArrow, contentDescription = "Start quiz for $label", tint = MaterialTheme.colorScheme.primary)
                    }
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Open chapters", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            // Stacked Easy + Weak micro-bar
            Row(
                modifier = Modifier.fillMaxWidth().height(5.dp).clip(CircleShape).background(MaterialTheme.colorScheme.outline.copy(alpha = 0.14f))
            ) {
                if (easyFrac > 0f) Box(Modifier.weight(easyFrac.coerceAtLeast(0.01f)).height(5.dp).background(StudioSage))
                if (weakFrac > 0f) Box(Modifier.weight(weakFrac.coerceAtLeast(0.01f)).height(5.dp).background(TerracottaSecondary))
                Box(Modifier.weight((1f - easyFrac - weakFrac).coerceAtLeast(0.01f)).height(5.dp))
            }
        }
    }
}

@Composable
fun SscSubjectChaptersScreen(
    state: SscTutorUiState,
    viewModel: SscTutorViewModel,
) {
    val bank = state.bank ?: return
    val subj = bank.subjects.getOrNull(state.selectedSubjectIndex) ?: return
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { viewModel.startSubjectQuiz(subj.index, 25, "smart") }, shape = RoundedCornerShape(14.dp), modifier = Modifier.weight(1f)) {
                    Icon(Icons.Default.Quiz, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Smart Quiz")
                }
                OutlinedButton(onClick = { viewModel.startSubjectQuiz(subj.index, 20, "weak") }, shape = RoundedCornerShape(14.dp), modifier = Modifier.weight(1f)) {
                    Text("Weak Only")
                }
            }
        }
        items(subj.chapters, key = { "ch_${subj.index}_${it.index}" }) { chap ->
            val chapName = if (state.lang == "en" && chap.nameEn.isNotBlank()) chap.nameEn else chap.name
            val chapQs = bank.byChapter.getOrNull(subj.index)?.getOrNull(chap.index).orEmpty()
            val readCnt = chapQs.count { it.id in state.progress.reads }
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { viewModel.openChapterReader(subj.index, chap.index) }
                    .testTag("ssc_chap_${subj.index}_${chap.index}")
            ) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(chapName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Text(
                                text = "$readCnt/${chap.questionCount} read • ${chap.ref}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Row {
                            IconButton(onClick = { viewModel.startChapterRecall(subj.index, chap.index, 25) }) {
                                Icon(Icons.Default.Psychology, contentDescription = "Recall chapter", tint = StudioSage)
                            }
                            IconButton(onClick = { viewModel.startChapterQuiz(subj.index, chap.index, 25) }) {
                                Icon(Icons.Default.PlayArrow, contentDescription = "Quiz chapter", tint = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                    if (chap.questionCount > 0) {
                        LinearProgressIndicator(
                            progress = { (readCnt.toFloat() / chap.questionCount.toFloat()).coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth().height(4.dp).clip(CircleShape),
                            color = StudioSage,
                            trackColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.14f)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SscChapterReaderScreen(
    state: SscTutorUiState,
    viewModel: SscTutorViewModel,
) {
    val bank = state.bank ?: return
    val allQs = bank.byChapter.getOrNull(state.selectedSubjectIndex)?.getOrNull(state.selectedChapterIndex).orEmpty()
    val prefs = state.readerPrefs
    val context = LocalContext.current
    val tts = remember(context) { SscTtsHelper(context) }
    DisposableEffect(Unit) { onDispose { tts.shutdown() } }

    var revealedIds by remember { mutableStateOf<Set<String>>(emptySet()) }

    val filteredQs = remember(allQs, prefs.filter, state.progress) {
        val snap = state.progress
        allQs.filter { q ->
            when (prefs.filter) {
                "unread" -> q.id !in snap.reads
                "weak" -> {
                    val m = snap.memory[q.id]
                    val a = snap.attempts[q.id]
                    (m != null && (m.box == 0 || m.wrong > 0)) || (a != null && a.wrong > a.correct / 2)
                }
                "saved" -> q.id in snap.bookmarks
                "known" -> q.id in snap.known
                else -> true
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Power Reader Toolbar
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { viewModel.startChapterQuiz(state.selectedSubjectIndex, state.selectedChapterIndex, 25) },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Quiz, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("Quiz (${filteredQs.size})", maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = { viewModel.startChapterRecall(state.selectedSubjectIndex, state.selectedChapterIndex, 25) },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Psychology, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("Recall", maxLines = 1)
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = viewModel::toggleHideAnswers) {
                            Icon(
                                if (prefs.hideAnswers) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = "Hide/Show answers",
                                tint = if (prefs.hideAnswers) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = viewModel::toggleReaderBilingual) {
                            Icon(
                                Icons.Default.Translate,
                                contentDescription = "Bilingual inline toggle",
                                tint = if (prefs.showBilingual) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = viewModel::cycleReaderFontScale) {
                            Icon(Icons.Default.TextFields, contentDescription = "Font size")
                        }
                        IconButton(onClick = { viewModel.batchMarkRead(filteredQs.map { it.id }) }) {
                            Icon(Icons.Default.DoneAll, contentDescription = "Mark all visible read", tint = StudioSage)
                        }
                        IconButton(onClick = {
                            viewModel.setAiTutorTab(3)
                            viewModel.navigateTo(SscSubScreen.AI_TUTOR)
                        }) {
                            Icon(Icons.Default.AutoAwesome, contentDescription = "Open Chapter Lab", tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("all" to "All", "unread" to "Unread", "weak" to "Weak", "saved" to "Saved", "known" to "Known").forEach { (k, lbl) ->
                            FilterChip(
                                selected = prefs.filter == k,
                                onClick = { viewModel.setReaderFilter(k) },
                                label = { Text(lbl) }
                            )
                        }
                    }
                }
            }
        }

        items(filteredQs, key = { it.id }) { rawQ ->
            val q = viewModel.getDisplayQuestion(rawQ)
            val enAlt = if (prefs.showBilingual && state.lang == "hi") bank.englishMap[rawQ.id] else null
            val isBm = q.id in state.progress.bookmarks
            val isRead = q.id in state.progress.reads
            val isKnown = q.id in state.progress.known
            val ansHidden = prefs.hideAnswers && q.id !in revealedIds
            val depth = state.aiExplainActiveDepth[q.id] ?: "simple"
            val cache = state.progress.aiExplainCache[q.id]
            val promptSp = (15f * prefs.fontScaleSp).sp
            val bodySp = (13.5f * prefs.fontScaleSp).sp

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, if (isKnown) StudioSage.copy(alpha = 0.4f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(q.prompt, fontSize = promptSp, fontWeight = FontWeight.Bold)
                            if (enAlt != null && enAlt.prompt.isNotBlank() && enAlt.prompt != q.prompt) {
                                Text(enAlt.prompt, fontSize = bodySp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        Row {
                            IconButton(onClick = { tts.speak("${q.prompt}. ${if (!ansHidden) q.correctAnswer else ""}", state.lang) }) {
                                Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = "Listen", modifier = Modifier.size(18.dp))
                            }
                            IconButton(onClick = { viewModel.markRead(q.id, !isRead) }) {
                                Icon(
                                    Icons.Default.CheckCircle,
                                    contentDescription = if (isRead) "Marked read" else "Mark read",
                                    tint = if (isRead) StudioSage else MaterialTheme.colorScheme.outline,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            IconButton(onClick = { viewModel.toggleBookmark(q.id) }) {
                                Icon(
                                    if (isBm) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                                    contentDescription = "Bookmark",
                                    tint = if (isBm) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }

                    if (ansHidden) {
                        OutlinedButton(
                            onClick = { revealedIds = revealedIds + q.id },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.Visibility, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Tap to Reveal Answer")
                        }
                    } else {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = StudioSage.copy(alpha = 0.14f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(Modifier.padding(10.dp)) {
                                Text("✓ ${q.correctAnswer}", fontSize = bodySp, fontWeight = FontWeight.Bold, color = StudioSage)
                                if (enAlt != null && enAlt.answer.isNotBlank() && enAlt.answer != q.correctAnswer) {
                                    Text(enAlt.answer, fontSize = bodySp * 0.92f, color = StudioSage.copy(alpha = 0.8f))
                                }
                            }
                        }
                        val note = listOf(q.explanation, q.detail).filter(String::isNotBlank).joinToString("\n")
                        if (note.isNotBlank()) {
                            Text(note, fontSize = bodySp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { viewModel.toggleKnown(q.id) },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(if (isKnown) "Easy ✓" else "I Know This", maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = { viewModel.markHard(q.id) },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Mark Hard", color = TerracottaSecondary, maxLines = 1)
                        }
                    }

                    AnimatedVisibility(visible = !ansHidden) {
                        SscAiExplainPanel(
                            qid = q.id,
                            activeDepth = depth,
                            cachedSimple = cache?.get("simple"),
                            cachedDeep = cache?.get("deep"),
                            isLoadingSimple = "${q.id}:simple" in state.aiExplainLoadingIds,
                            isLoadingDeep = "${q.id}:deep" in state.aiExplainLoadingIds,
                            errorMsg = state.aiExplainErrors[q.id],
                            onRequestExplain = { d, force -> viewModel.requestAiExplainForBankQuestion(rawQ, d, force) }
                        )
                    }
                }
            }
        }
    }
}
