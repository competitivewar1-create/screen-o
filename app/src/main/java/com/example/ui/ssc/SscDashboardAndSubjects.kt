package com.example.ui.ssc

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Computer
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.ssc.CoachActionType
import com.example.data.ssc.CoachMissionStep
import com.example.data.ssc.CoachRecommendation
import com.example.data.ssc.SscDomain
import com.example.data.ssc.SscSmartCoachEngine
import com.example.data.ssc.SscSubScreen
import com.example.data.ssc.SscSubject
import com.example.data.ssc.SubjectDiagnosis
import com.example.data.ssc.SubjectProgressStats
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.StudioAmber
import com.example.ui.theme.StudioCoral
import com.example.ui.theme.StudioSage
import com.example.viewmodel.SscTutorUiState
import com.example.viewmodel.SscTutorViewModel
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun SscDashboardScreen(
    state: SscTutorUiState,
    viewModel: SscTutorViewModel,
) {
    val bank = state.bank ?: return
    val ov = state.overallStats
    val coachBrief = state.coachBrief ?: remember(bank, state.progress, state.subjectStats, ov, state.dueRecallCount, state.lang) {
        SscSmartCoachEngine.buildBrief(
            bank = bank,
            snap = state.progress,
            subjectStats = state.subjectStats,
            overall = ov,
            dueRecallCount = state.dueRecallCount,
            lang = state.lang,
        )
    }

    val staticGkSubjects = remember(bank.subjects) { bank.subjects.filter { it.domain == SscDomain.STATIC_GK } }
    val caSubjects = remember(bank.subjects) { bank.subjects.filter { it.domain == SscDomain.CURRENT_AFFAIRS } }
    val pyqSubjects = remember(bank.subjects) { bank.subjects.filter { it.domain == SscDomain.PYQ_MOCK } }
    val compSubjects = remember(bank.subjects) { bank.subjects.filter { it.domain == SscDomain.COMPUTER } }
    var selectedShelf by remember { mutableStateOf("static") }

    fun executeCoachAction(rec: CoachRecommendation) {
        when (rec.type) {
            CoachActionType.FIX_TEST_MISTAKES -> viewModel.navigateTo(SscSubScreen.FIXES)
            CoachActionType.REVIEW_DUE_RECALL -> viewModel.navigateTo(SscSubScreen.RECALL)
            CoachActionType.RESCUE_WEAK_CHAPTER,
            CoachActionType.LEARN_NEXT_TOPIC -> viewModel.openChapterReader(
                subjectIndex = rec.subjectIndex,
                chapterIndex = rec.chapterIndex,
                topicName = rec.topicName,
                studyMode = "guided",
            )
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 1. Flagship Personal Coach Hero ("Tell Me Exactly What To Do Right Now")
        item {
            CoachHeroCard(
                readiness = ov.readiness,
                streakDays = state.studyStreakDays,
                todayDone = coachBrief.todayDone,
                dailyGoal = coachBrief.dailyGoal,
                headline = coachBrief.headline,
                subline = coachBrief.subline,
                primary = coachBrief.primaryAction,
                onStartPrimary = { executeCoachAction(coachBrief.primaryAction) },
            )
        }

        // 2. Today's 3-Step Guided Mission Checklist (Auto-updates as you study!)
        item {
            TodayMissionCard(
                steps = coachBrief.missionSteps,
                onTapStep = { step ->
                    when {
                        step.id == "verify" -> viewModel.startChapterQuiz(step.subjectIndex, step.chapterIndex, 15)
                        step.actionType == CoachActionType.FIX_TEST_MISTAKES -> viewModel.navigateTo(SscSubScreen.FIXES)
                        step.actionType == CoachActionType.REVIEW_DUE_RECALL -> {
                            if (state.dueRecallCount > 0) viewModel.navigateTo(SscSubScreen.RECALL)
                            else viewModel.navigateTo(SscSubScreen.WEAK_HUB)
                        }
                        else -> viewModel.openChapterReader(
                            subjectIndex = step.subjectIndex,
                            chapterIndex = step.chapterIndex,
                            topicName = step.topicName,
                            studyMode = "guided",
                        )
                    }
                }
            )
        }

        // 3. Auto-Diagnosis Strip ("Where To Focus")
        if (coachBrief.focusSubjects.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.ssc_dash_coach_diagnosis),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                        )
                        Text(
                            text = stringResource(R.string.ssc_dash_mastered_weak, ov.masteredCount, ov.weakCount),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        coachBrief.focusSubjects.forEach { diag ->
                            DiagnosisMiniCard(
                                diag = diag,
                                lang = state.lang,
                                onClick = {
                                    viewModel.openChapterReader(
                                        subjectIndex = diag.subject.index,
                                        chapterIndex = diag.weakestChapterIndex,
                                        studyMode = "guided",
                                    )
                                }
                            )
                        }
                    }
                }
            }
        }

        // 4. Saved AI Questions / Latest Fixes Contextual Banner (only when active)
        val activeFixPack = state.progress.fixPack
        if (activeFixPack != null && activeFixPack.pendingCount > 0) {
            val pending = activeFixPack.pendingCount
            val score = if (activeFixPack.score.isFinite()) activeFixPack.score.roundToInt() else 0
            item {
                ContextualBanner(
                    icon = Icons.Default.Build,
                    accent = StudioAmber,
                    title = stringResource(R.string.ssc_dash_mistakes_pending, pending),
                    subtitle = stringResource(R.string.ssc_dash_mistakes_subtitle, score),
                    tag = stringResource(R.string.ssc_dash_tag_fix),
                    onClick = { viewModel.navigateTo(SscSubScreen.FIXES) }
                )
            }
        }
        if (state.progress.savedAiBank.isNotEmpty()) {
            val savedCount = state.progress.savedAiBank.size
            item {
                ContextualBanner(
                    icon = Icons.Default.AutoAwesome,
                    accent = StudioSage,
                    title = stringResource(R.string.ssc_dash_saved_ai_title, savedCount),
                    subtitle = stringResource(R.string.ssc_dash_saved_ai_subtitle),
                    tag = stringResource(R.string.ssc_dash_tag_play),
                    onClick = { viewModel.startSavedAiQuiz() }
                )
            }
        }

        // 5. Sleek Neutral Quick Actions Bar (no loud rainbow boxes!)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                QuickToolTile(
                    icon = Icons.Default.EmojiEvents,
                    label = stringResource(R.string.ssc_dash_quick_mock),
                    modifier = Modifier.weight(1f).testTag("ssc_open_diag100_btn"),
                    onClick = { viewModel.navigateTo(SscSubScreen.DIAG_SETUP) }
                )
                QuickToolTile(
                    icon = Icons.Default.AutoAwesome,
                    label = stringResource(R.string.ssc_dash_quick_ai_tutor),
                    modifier = Modifier.weight(1f).testTag("ssc_open_ai_tutor_btn"),
                    onClick = { viewModel.navigateTo(SscSubScreen.AI_TUTOR) }
                )
                QuickToolTile(
                    icon = Icons.Default.Tune,
                    label = stringResource(R.string.ssc_dash_quick_custom),
                    modifier = Modifier.weight(1f).testTag("ssc_open_custom_quiz_btn"),
                    onClick = { viewModel.navigateTo(SscSubScreen.CUSTOM_QUIZ) }
                )
                QuickToolTile(
                    icon = Icons.Default.Search,
                    label = stringResource(R.string.ssc_dash_quick_search),
                    modifier = Modifier.weight(1f).testTag("ssc_open_search_btn"),
                    onClick = { viewModel.navigateTo(SscSubScreen.SEARCH) }
                )
            }
        }

        // 6. Clean Study Library Switcher (Static GK | Current Affairs | PYQ & Mock | Computer | All)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.ssc_dash_study_library),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    Text(
                        text = stringResource(R.string.ssc_dash_qs_synced, String.format(Locale.US, "%,d", bank.allQuestions.size)),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        "static" to stringResource(R.string.ssc_dash_shelf_static, staticGkSubjects.size),
                        "ca" to stringResource(R.string.ssc_dash_shelf_ca, caSubjects.size),
                        "pyq" to stringResource(R.string.ssc_dash_shelf_pyq, pyqSubjects.size),
                        "comp" to stringResource(R.string.ssc_dash_shelf_comp, compSubjects.size),
                        "all" to stringResource(R.string.ssc_dash_shelf_all, bank.subjects.size),
                    ).forEach { (id, label) ->
                        val active = selectedShelf == id
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                            border = BorderStroke(
                                1.dp,
                                if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(999.dp))
                                .clickable { selectedShelf = id }
                                .testTag("ssc_shelf_$id")
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                color = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp)
                            )
                        }
                    }
                }
            }
        }

        if (selectedShelf == "static" || selectedShelf == "all") {
            item {
                CleanSectionLabel(
                    stringResource(R.string.ssc_dash_sec_static_title),
                    stringResource(R.string.ssc_dash_sec_static_meta, staticGkSubjects.sumOf { it.questionCount })
                )
            }
            items(staticGkSubjects, key = { "st_${it.index}" }) { subj ->
                CleanSubjectCard(
                    subject = subj,
                    stats = state.subjectStats[subj.index],
                    lang = state.lang,
                    onOpen = { viewModel.openSubject(subj.index) },
                    onStartQuiz = { viewModel.startSubjectQuiz(subj.index, 20, "smart") },
                )
            }
        }

        if (selectedShelf == "ca" || selectedShelf == "all") {
            item {
                CleanSectionLabel(
                    stringResource(R.string.ssc_dash_sec_ca_title),
                    stringResource(R.string.ssc_dash_sec_ca_meta, caSubjects.sumOf { it.questionCount })
                )
            }
            items(caSubjects, key = { "ca_${it.index}" }) { subj ->
                CleanSubjectCard(
                    subject = subj,
                    stats = state.subjectStats[subj.index],
                    lang = state.lang,
                    onOpen = { viewModel.openSubject(subj.index) },
                    onStartQuiz = { viewModel.startSubjectQuiz(subj.index, 20, "smart") },
                )
            }
        }

        if (selectedShelf == "pyq" || selectedShelf == "all") {
            item {
                CleanSectionLabel(
                    stringResource(R.string.ssc_dash_sec_pyq_title),
                    stringResource(R.string.ssc_dash_sec_pyq_meta, pyqSubjects.sumOf { it.questionCount })
                )
            }
            items(pyqSubjects, key = { "pyq_${it.index}" }) { subj ->
                CleanSubjectCard(
                    subject = subj,
                    stats = state.subjectStats[subj.index],
                    lang = state.lang,
                    onOpen = { viewModel.openSubject(subj.index) },
                    onStartQuiz = { viewModel.startSubjectQuiz(subj.index, 20, "smart") },
                )
            }
        }

        if (selectedShelf == "comp" || selectedShelf == "all") {
            item {
                CleanSectionLabel(
                    stringResource(R.string.ssc_dash_sec_comp_title),
                    stringResource(R.string.ssc_dash_sec_comp_meta, bank.compQuestionCount)
                )
            }
            items(compSubjects, key = { "co_${it.index}" }) { subj ->
                CleanSubjectCard(
                    subject = subj,
                    stats = state.subjectStats[subj.index],
                    lang = state.lang,
                    onOpen = { viewModel.openSubject(subj.index) },
                    onStartQuiz = { viewModel.startSubjectQuiz(subj.index, 20, "smart") },
                )
            }
        }

        item { Spacer(Modifier.height(24.dp)) }
    }
}

@Composable
private fun CoachHeroCard(
    readiness: Int,
    streakDays: Int,
    todayDone: Int,
    dailyGoal: Int,
    headline: String,
    subline: String,
    primary: CoachRecommendation,
    onStartPrimary: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(26.dp),
        color = Color.Transparent,
        shadowElevation = 6.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        listOf(Color(0xFF0F172A), Color(0xFF1E293B), Color(0xFF1E3A8A))
                    )
                )
        ) {
            Canvas(modifier = Modifier.matchParentSize()) {
                drawCircle(
                    color = Color(0xFF60A5FA).copy(alpha = 0.12f),
                    radius = size.minDimension * 0.65f,
                    center = Offset(size.width * 0.94f, size.height * 0.12f)
                )
                drawCircle(
                    color = Color(0xFF34D399).copy(alpha = 0.08f),
                    radius = size.minDimension * 0.45f,
                    center = Offset(size.width * 0.06f, size.height * 0.95f)
                )
            }

            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Top row: Readiness ring + Daily Goal & Streak
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(62.dp)) {
                        Canvas(Modifier.fillMaxSize()) {
                            val st = Stroke(width = 6.dp.toPx(), cap = StrokeCap.Round)
                            val sweep = (readiness / 100f).coerceIn(0f, 1f) * 360f
                            drawArc(Color.White.copy(alpha = 0.14f), 0f, 360f, false, style = st)
                            if (sweep > 0f) {
                                drawArc(Color(0xFF34D399), -90f, sweep, false, style = st)
                            }
                        }
                        Text(
                            text = "$readiness%",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White,
                        )
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            text = headline,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = subline,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.78f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = stringResource(R.string.ssc_dash_today_progress, todayDone, dailyGoal),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF93C5FD),
                            )
                            Text(
                                text = "•",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.35f)
                            )
                            Text(
                                text = stringResource(R.string.ssc_dash_streak_days, streakDays),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF6EE7B7),
                            )
                        }
                    }
                }

                // Hairline divider
                HorizontalDivider(color = Color.White.copy(alpha = 0.12f))

                // Next Best Step Spotlight
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = primary.badge,
                            style = MaterialTheme.typography.labelSmall,
                            fontSize = 10.sp,
                            letterSpacing = 0.9.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color(0xFF93C5FD),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = primary.durationLabel,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 10.5.sp,
                            color = Color.White.copy(alpha = 0.72f)
                        )
                    }
                    Text(
                        text = primary.title,
                        style = MaterialTheme.typography.titleLarge,
                        fontSize = 20.sp,
                        lineHeight = 25.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = primary.reason,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.78f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Crisp High-Contrast Primary CTA
                Button(
                    onClick = onStartPrimary,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color.White,
                        contentColor = Color(0xFF0F172A),
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("coach_primary_cta_btn")
                ) {
                    Icon(Icons.Default.School, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = primary.ctaLabel,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    Spacer(Modifier.width(6.dp))
                    Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(16.dp))
                }
            }
        }
    }
}

@Composable
private fun TodayMissionCard(
    steps: List<CoachMissionStep>,
    onTapStep: (CoachMissionStep) -> Unit,
) {
    val doneCount = steps.count { it.isDone }
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shadowElevation = 1.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Text(
                        text = stringResource(R.string.ssc_dash_guided_plan),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    Text(
                        text = stringResource(R.string.ssc_dash_guided_plan_sub),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Surface(
                    shape = CircleShape,
                    color = if (doneCount == steps.size) StudioSage.copy(alpha = 0.14f) else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                ) {
                    Text(
                        text = "$doneCount/${steps.size}",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (doneCount == steps.size) StudioSage else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                    )
                }
            }

            LinearProgressIndicator(
                progress = { doneCount.toFloat() / steps.size.coerceAtLeast(1).toFloat() },
                modifier = Modifier.fillMaxWidth().height(5.dp).clip(CircleShape),
                color = StudioSage,
                trackColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
            )

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                steps.forEach { step ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (step.isDone) StudioSage.copy(alpha = 0.06f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
                        border = BorderStroke(
                            1.dp,
                            if (step.isDone) StudioSage.copy(alpha = 0.25f) else Color.Transparent
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onTapStep(step) }
                            .testTag("coach_mission_${step.id}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(if (step.isDone) StudioSage else MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)),
                                contentAlignment = Alignment.Center
                            ) {
                                if (step.isDone) {
                                    Icon(Icons.Default.Check, contentDescription = "Done", tint = Color.White, modifier = Modifier.size(16.dp))
                                } else {
                                    Text(
                                        text = "${step.order}",
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = step.title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold,
                                    textDecoration = if (step.isDone) TextDecoration.LineThrough else null,
                                    color = if (step.isDone) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = if (step.isDone) "${step.doneLabel} ✓" else "${step.subtitle} • ~${step.estMinutes} min",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (step.isDone) StudioSage else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Icon(
                                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = "Open step",
                                tint = if (step.isDone) StudioSage else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DiagnosisMiniCard(
    diag: SubjectDiagnosis,
    lang: String,
    onClick: () -> Unit,
) {
    val accent = when (diag.status) {
        "Needs Focus" -> StudioCoral
        "Strong" -> StudioSage
        else -> StudioAmber
    }
    val visual = visualForSubject(diag.subject)
    val label = if (lang == "en" && diag.subject.nameEn.isNotBlank()) diag.subject.nameEn else diag.subject.name

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .width(210.dp)
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(visual.glyph, fontSize = 18.sp)
                Surface(shape = CircleShape, color = accent.copy(alpha = 0.12f)) {
                    Text(
                        text = diag.status,
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = accent,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = diag.weakestChapterName.ifBlank { "${diag.read}/${diag.subject.questionCount} read" },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            LinearProgressIndicator(
                progress = { (diag.read.toFloat() / diag.subject.questionCount.coerceAtLeast(1).toFloat()).coerceIn(0.03f, 1f) },
                modifier = Modifier.fillMaxWidth().height(4.dp).clip(CircleShape),
                color = accent,
                trackColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
            )
            Text(
                text = if (diag.weak > 0) "${diag.weak} weak • Tap to re-learn" else "Start guided lesson →",
                style = MaterialTheme.typography.labelSmall,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Bold,
                color = accent,
            )
        }
    }
}

@Composable
private fun ContextualBanner(
    icon: ImageVector,
    accent: Color,
    title: String,
    subtitle: String,
    tag: String,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(accent.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(19.dp))
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Surface(shape = CircleShape, color = accent.copy(alpha = 0.12f)) {
                Text(
                    text = tag,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = accent,
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                )
            }
        }
    }
}

@Composable
private fun QuickToolTile(
    icon: ImageVector,
    label: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 12.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.09f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = label, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun CleanSectionLabel(title: String, subtitle: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.ExtraBold)
        Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun CleanSubjectCard(
    subject: SscSubject,
    stats: SubjectProgressStats?,
    lang: String,
    onOpen: () -> Unit,
    onStartQuiz: () -> Unit,
) {
    val visual = visualForSubject(subject)
    val label = if (lang == "en" && subject.nameEn.isNotBlank()) subject.nameEn else subject.name
    val secLabel = if (lang == "bi" && subject.nameEn.isNotBlank() && subject.nameEn != label) subject.nameEn else null
    val totalTopics = remember(subject.chapters) { subject.chapters.sumOf { it.topics.size } }
    val tot = subject.questionCount.coerceAtLeast(1).toFloat()
    val easyFrac = ((stats?.mastered ?: 0) / tot).coerceIn(0f, 1f)
    val weakFrac = ((stats?.weak ?: 0) / tot).coerceIn(0f, 1f)

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onOpen)
            .testTag("ssc_subject_card_${subject.index}")
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(13.dp))
                        .background(visual.start.copy(alpha = 0.11f)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(visual.glyph, fontSize = 20.sp)
                }

                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (secLabel != null) {
                        Text(
                            text = secLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Text(
                        text = buildString {
                            append("${subject.chapters.size} ch • $totalTopics topics • ${subject.questionCount} Qs")
                            if (stats != null && stats.attempted > 0) append(" • ${stats.accuracy}% acc")
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                IconButton(
                    onClick = onStartQuiz,
                    modifier = Modifier.testTag("ssc_subject_quiz_${subject.index}")
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.09f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Default.PlayArrow,
                            contentDescription = "Quick quiz $label",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
            ) {
                if (easyFrac > 0f) {
                    Box(Modifier.weight(easyFrac.coerceAtLeast(0.02f)).height(5.dp).clip(CircleShape).background(StudioSage))
                }
                if (weakFrac > 0f) {
                    Box(Modifier.weight(weakFrac.coerceAtLeast(0.02f)).height(5.dp).clip(CircleShape).background(StudioCoral))
                }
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
    val visual = visualForSubject(subj)
    var expandedChapterIndices by remember(subj.index) { mutableStateOf<Set<Int>>(emptySet()) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(visual.start.copy(alpha = 0.12f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(visual.glyph, fontSize = 22.sp)
                        }
                        Column(Modifier.weight(1f)) {
                            Text(
                                if (state.lang == "en" && subj.nameEn.isNotBlank()) subj.nameEn else subj.name,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold
                            )
                            val totalTopics = subj.chapters.sumOf { it.topics.size }
                            Text(
                                "${subj.chapters.size} Chapters • $totalTopics Topics • ${subj.questionCount} Qs",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { viewModel.startSubjectQuiz(subj.index, 25, "smart") },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Quiz, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Smart Quiz", fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = { viewModel.startSubjectQuiz(subj.index, 20, "weak") },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Fix Weak")
                        }
                    }
                }
            }
        }

        items(subj.chapters, key = { "ch_${subj.index}_${it.index}" }) { chap ->
            val chapName = if (state.lang == "en" && chap.nameEn.isNotBlank()) chap.nameEn else chap.name
            val chapSec = if (state.lang == "bi" && chap.nameEn.isNotBlank() && chap.nameEn != chapName) chap.nameEn else null
            val chapQs = bank.byChapter.getOrNull(subj.index)?.getOrNull(chap.index).orEmpty()
            val readCnt = chapQs.count { it.id in state.progress.reads }
            val hasMultiTopics = chap.topics.size > 1
            val isExpanded = chap.index in expandedChapterIndices

            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, if (isExpanded) MaterialTheme.colorScheme.primary.copy(alpha = 0.35f) else MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .clickable { viewModel.openChapterReader(subj.index, chap.index, studyMode = "guided") }
                    .testTag("ssc_chap_${subj.index}_${chap.index}")
            ) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.10f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                String.format(Locale.US, "%02d", chap.index + 1),
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(chapName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            if (chapSec != null) {
                                Text(chapSec, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text(
                                text = buildString {
                                    if (hasMultiTopics) append("${chap.topics.size} topics • ")
                                    append("$readCnt/${chap.questionCount} learned")
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Row {
                            IconButton(onClick = { viewModel.openChapterReader(subj.index, chap.index, studyMode = "notes") }) {
                                Icon(Icons.AutoMirrored.Filled.MenuBook, contentDescription = "Open Notes", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            IconButton(onClick = { viewModel.startChapterQuiz(subj.index, chap.index, 25) }) {
                                Icon(Icons.Default.PlayArrow, contentDescription = "Quiz chapter", tint = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }

                    if (chap.questionCount > 0) {
                        LinearProgressIndicator(
                            progress = { (readCnt.toFloat() / chap.questionCount.toFloat()).coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth().height(5.dp).clip(CircleShape),
                            color = StudioSage,
                            trackColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                        )
                    }

                    if (hasMultiTopics) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    expandedChapterIndices = if (isExpanded) {
                                        expandedChapterIndices - chap.index
                                    } else {
                                        expandedChapterIndices + chap.index
                                    }
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (isExpanded) "Hide ${chap.topics.size} Topics" else "Browse ${chap.topics.size} Micro-Lessons",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Icon(
                                    if (isExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                    contentDescription = "Toggle topics",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }

                        AnimatedVisibility(visible = isExpanded) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                chap.topics.forEach { topic ->
                                    val tRead = topic.questionIds.count { it in state.progress.reads }
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = MaterialTheme.colorScheme.background,
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .minimumInteractiveComponentSize()
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable {
                                                viewModel.openChapterReader(
                                                    subjectIndex = subj.index,
                                                    chapterIndex = chap.index,
                                                    topicName = topic.name,
                                                    studyMode = "guided"
                                                )
                                            }
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                Text(
                                                    text = topic.name,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    fontWeight = FontWeight.Bold,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = "$tRead/${topic.questionCount} learned • Guided Teach → Check",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            Icon(
                                                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                                contentDescription = "Start topic",
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(18.dp)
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
        item { Spacer(Modifier.height(24.dp)) }
    }
}
