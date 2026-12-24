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
import androidx.compose.foundation.layout.IntrinsicSize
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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Newspaper
import androidx.compose.material.icons.filled.Style
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.graphics.PathEffect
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
import com.example.data.ssc.SscDomain
import com.example.data.ssc.SscSubScreen
import com.example.data.ssc.SscSubject
import com.example.data.ssc.SubjectProgressStats
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.StudioSage
import com.example.ui.theme.TerracottaSecondary
import com.example.viewmodel.SscTutorUiState
import com.example.viewmodel.SscTutorViewModel
import java.util.Locale

@Composable
fun SscDashboardScreen(
    state: SscTutorUiState,
    viewModel: SscTutorViewModel,
) {
    val bank = state.bank ?: return
    val ov = state.overallStats
    val fixPack = state.progress.fixPack
    val lastRead = state.progress.lastRead
    val staticGkSubjects = remember(bank.subjects) { bank.subjects.filter { it.domain == SscDomain.STATIC_GK } }
    val caSubjects = remember(bank.subjects) { bank.subjects.filter { it.domain == SscDomain.CURRENT_AFFAIRS } }
    val pyqSubjects = remember(bank.subjects) { bank.subjects.filter { it.domain == SscDomain.PYQ_MOCK } }
    val compSubjects = remember(bank.subjects) { bank.subjects.filter { it.domain == SscDomain.COMPUTER } }
    var selectedShelf by remember { mutableStateOf("static") }
    val totalFormatted = remember(bank.allQuestions.size) {
        String.format(Locale.US, "%,d", bank.allQuestions.size)
    }
    val searchShortLabel = remember(bank.allQuestions.size) {
        val k = bank.allQuestions.size / 1000.0
        String.format(Locale.US, "Search %.1fK", k)
    }
    val modeLabel = when (state.lang) {
        "bi" -> "HI + EN"
        "en" -> "ENGLISH"
        else -> "हिंदी"
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Aurora Hero Readiness Card
        item {
            Surface(
                shape = RoundedCornerShape(26.dp),
                shadowElevation = 6.dp,
                color = Color.Transparent,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                colors = listOf(
                                    Color(0xFF1E3A8A),
                                    Color(0xFF2563EB),
                                    Color(0xFF0D9488)
                                )
                            )
                        )
                ) {
                    // Subtle decorative aurora glow orbs
                    Canvas(modifier = Modifier.matchParentSize()) {
                        drawCircle(
                            color = Color.White.copy(alpha = 0.08f),
                            radius = size.minDimension * 0.58f,
                            center = Offset(size.width * 0.92f, size.height * 0.08f)
                        )
                        drawCircle(
                            color = Color(0xFF38BDF8).copy(alpha = 0.16f),
                            radius = size.minDimension * 0.42f,
                            center = Offset(size.width * 0.12f, size.height * 0.98f)
                        )
                        drawCircle(
                            color = Color(0xFF5EEAD4).copy(alpha = 0.12f),
                            radius = size.minDimension * 0.25f,
                            center = Offset(size.width * 0.72f, size.height * 0.75f)
                        )
                    }

                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Glowing readiness ring
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.size(84.dp)) {
                                Canvas(Modifier.fillMaxSize()) {
                                    val halo = Stroke(width = 14.dp.toPx(), cap = StrokeCap.Round)
                                    val st = Stroke(width = 8.dp.toPx(), cap = StrokeCap.Round)
                                    val sweep = (ov.readiness / 100f).coerceIn(0f, 1f) * 360f
                                    drawArc(Color.White.copy(alpha = 0.14f), 0f, 360f, false, style = st)
                                    if (sweep > 0f) {
                                        drawArc(Color(0xFF5EEAD4).copy(alpha = 0.24f), -90f, sweep, false, style = halo)
                                        drawArc(Color.White, -90f, sweep, false, style = st)
                                    }
                                }
                                Surface(
                                    shape = CircleShape,
                                    color = Color.White.copy(alpha = 0.12f),
                                    modifier = Modifier.size(62.dp)
                                ) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center
                                    ) {
                                        Text(
                                            text = "${ov.readiness}%",
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontSize = 18.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = Color.White
                                        )
                                        Text(
                                            text = "READY",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White.copy(alpha = 0.86f),
                                            fontSize = 8.sp,
                                            letterSpacing = 0.8.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }

                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Surface(
                                    shape = CircleShape,
                                    color = Color.White.copy(alpha = 0.18f),
                                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f))
                                ) {
                                    Text(
                                        text = "$modeLabel • SSC + CA + COMP",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 10.sp,
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                                    )
                                }
                                Text(
                                    text = "$totalFormatted Qs • ${bank.subjects.size} Subjects",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = Color.White,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = Color.White.copy(alpha = 0.16f),
                                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.18f))
                                    ) {
                                        Text(
                                            text = "🔥 ${state.studyStreakDays}d streak",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = Color.White.copy(alpha = 0.16f),
                                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.18f))
                                    ) {
                                        Text(
                                            text = "🏆 Best ${state.progress.bestStreak}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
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
                val subjVis = visualForSubject(lSubj)
                item {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                        shadowElevation = 2.dp,
                        border = BorderStroke(1.dp, subjVis.start.copy(alpha = 0.28f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .clickable { viewModel.openChapterReader(lSubj.index, lChap.index) }
                            .testTag("ssc_continue_read_card")
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Brush.linearGradient(listOf(subjVis.start, subjVis.end))),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.AutoMirrored.Filled.MenuBook, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
                            }
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    "CONTINUE READING",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = subjVis.start,
                                    letterSpacing = 0.6.sp
                                )
                                Text(
                                    "${lSubj.name} › ${lChap.name}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(subjVis.start.copy(alpha = 0.12f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Resume", tint = subjVis.start, modifier = Modifier.size(20.dp))
                            }
                        }
                    }
                }
            }
        }

        // Latest Test Fixes Report Card Banner
        if (fixPack != null) {
            val isPending = fixPack.pendingCount > 0
            val fixColor = if (isPending) TerracottaSecondary else StudioSage
            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 2.dp,
                    border = BorderStroke(1.dp, fixColor.copy(alpha = 0.42f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .clickable { viewModel.navigateTo(SscSubScreen.FIXES) }
                        .testTag("ssc_latest_fixes_banner")
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.weight(1f)) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(fixColor.copy(alpha = 0.16f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Default.Build, contentDescription = "Fixes", tint = fixColor, modifier = Modifier.size(20.dp))
                                }
                                Column {
                                    Text("Latest Test Fix Report Card", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
                                    Text(
                                        "Score ${fixPack.score}/100 • ${fixPack.pendingCount} Pending / ${fixPack.fixedCount} Fixed",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Surface(
                                shape = CircleShape,
                                color = fixColor.copy(alpha = 0.14f)
                            ) {
                                Text(
                                    text = if (isPending) "FIX" else "DONE",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = fixColor,
                                    fontWeight = FontWeight.ExtraBold,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                )
                            }
                        }
                        LinearProgressIndicator(
                            progress = { fixPack.progressFraction },
                            modifier = Modifier.fillMaxWidth().height(7.dp).clip(CircleShape),
                            color = StudioSage,
                            trackColor = fixColor.copy(alpha = 0.14f),
                        )
                    }
                }
            }
        }

        // Permanently Saved AI Questions Quiz Banner
        if (state.progress.savedAiBank.isNotEmpty()) {
            val savedCount = state.progress.savedAiBank.size
            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 2.dp,
                    border = BorderStroke(1.dp, StudioSage.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .clickable { viewModel.startSavedAiQuiz() }
                        .testTag("ssc_saved_ai_quiz_banner")
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(StudioSage.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.AutoAwesome, contentDescription = "Saved AI Quiz", tint = StudioSage, modifier = Modifier.size(20.dp))
                        }
                        Column(Modifier.weight(1f)) {
                            Text("⭐ Saved AI Questions ($savedCount)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
                            Text(
                                "Permanent cloud-synced AI questions — tap to play quiz",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Play", tint = StudioSage)
                    }
                }
            }
        }

        // Power Mode Bento Grid
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    BentoActionCard(
                        icon = Icons.Default.EmojiEvents,
                        title = "100-Marks Test",
                        subtitle = "50Q×2 / 100Q×1 + Plan",
                        gradStart = Color(0xFF2563EB),
                        gradEnd = Color(0xFF4F46E5),
                        modifier = Modifier.weight(1f).testTag("ssc_open_diag100_btn"),
                        onClick = { viewModel.navigateTo(SscSubScreen.DIAG_SETUP) }
                    )
                    BentoActionCard(
                        icon = Icons.Default.AutoAwesome,
                        title = "AI GK Tutor",
                        subtitle = "Plan • Tests • Chat • Lab",
                        gradStart = Color(0xFF7C3AED),
                        gradEnd = Color(0xFFDB2777),
                        modifier = Modifier.weight(1f).testTag("ssc_open_ai_tutor_btn"),
                        onClick = { viewModel.navigateTo(SscSubScreen.AI_TUTOR) }
                    )
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    BentoActionCard(
                        icon = Icons.Default.Psychology,
                        title = "Recall (${state.dueRecallCount})",
                        subtitle = "SRS Leitner Flashcards",
                        gradStart = Color(0xFF059669),
                        gradEnd = Color(0xFF0D9488),
                        modifier = Modifier.weight(1f).testTag("ssc_open_recall_btn"),
                        onClick = { viewModel.navigateTo(SscSubScreen.RECALL) }
                    )
                    BentoActionCard(
                        icon = Icons.Default.Warning,
                        title = "Weak Hub (${ov.weakCount})",
                        subtitle = "Priority rescue & triage",
                        gradStart = Color(0xFFEA580C),
                        gradEnd = Color(0xFFE11D48),
                        modifier = Modifier.weight(1f).testTag("ssc_open_weak_hub_btn"),
                        onClick = { viewModel.navigateTo(SscSubScreen.WEAK_HUB) }
                    )
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Surface(
                        onClick = { viewModel.navigateTo(SscSubScreen.CUSTOM_QUIZ) },
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        shadowElevation = 1.5.dp,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.24f)),
                        modifier = Modifier.weight(1f).testTag("ssc_open_custom_quiz_btn")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Tune, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(7.dp))
                            Text("Custom Quiz", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, maxLines = 1)
                        }
                    }
                    Surface(
                        onClick = { viewModel.navigateTo(SscSubScreen.SEARCH) },
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        shadowElevation = 1.5.dp,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.24f)),
                        modifier = Modifier.weight(1f).testTag("ssc_open_search_btn")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Search, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(7.dp))
                            Text(searchShortLabel, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, maxLines = 1)
                        }
                    }
                }
            }
        }

        // Testbook-style Clean Domain Switcher: Static GK | Current Affairs | PYQ & Mock | Computer | All
        item {
            Spacer(Modifier.height(4.dp))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Study Library (Zero Clutter)",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        Triple("static", "Static GK (${staticGkSubjects.size})", Color(0xFF2563EB)),
                        Triple("ca", "Current Affairs (${caSubjects.size})", Color(0xFFEA580C)),
                        Triple("pyq", "PYQ & Mock (${pyqSubjects.size})", Color(0xFFDC2626)),
                        Triple("comp", "Computer (${compSubjects.size})", Color(0xFF0284C7)),
                        Triple("all", "All (${bank.subjects.size})", Color(0xFF059669)),
                    ).forEach { (id, label, color) ->
                        val active = selectedShelf == id
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = if (active) color else MaterialTheme.colorScheme.surface,
                            border = BorderStroke(
                                1.dp,
                                if (active) color else MaterialTheme.colorScheme.outline.copy(alpha = 0.22f)
                            ),
                            shadowElevation = if (active) 2.dp else 0.dp,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(999.dp))
                                .clickable { selectedShelf = id }
                                .testTag("ssc_shelf_$id")
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (active) FontWeight.ExtraBold else FontWeight.SemiBold,
                                color = if (active) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp)
                            )
                        }
                    }
                }
            }
        }

        // Static GK Core Section
        if (selectedShelf == "static" || selectedShelf == "all") {
            val staticQs = staticGkSubjects.sumOf { it.questionCount }
            item {
                SectionHeader(
                    title = "Static GK Books (${staticGkSubjects.size})",
                    subtitle = "${String.format(Locale.US, "%,d", staticQs)} Qs • Topic-wise",
                    isComp = false
                )
            }
            items(staticGkSubjects, key = { "st_${it.index}" }) { subj ->
                SubjectRowCard(
                    subject = subj,
                    stats = state.subjectStats[subj.index],
                    lang = state.lang,
                    onOpenChapters = { viewModel.openSubject(subj.index) },
                    onStartQuiz = { viewModel.startSubjectQuiz(subj.index, 20, "smart") }
                )
            }
        }

        // Current Affairs Section (Cleanly Separated!)
        if (selectedShelf == "ca" || selectedShelf == "all") {
            val caQs = caSubjects.sumOf { it.questionCount }
            item {
                Spacer(Modifier.height(2.dp))
                SectionHeader(
                    title = "Current Affairs 2026 (${caSubjects.size})",
                    subtitle = "${String.format(Locale.US, "%,d", caQs)} Separate",
                    isComp = false
                )
            }
            items(caSubjects, key = { "ca_${it.index}" }) { subj ->
                SubjectRowCard(
                    subject = subj,
                    stats = state.subjectStats[subj.index],
                    lang = state.lang,
                    onOpenChapters = { viewModel.openSubject(subj.index) },
                    onStartQuiz = { viewModel.startSubjectQuiz(subj.index, 20, "smart") }
                )
            }
        }

        // PYQ & Mock Combos Section
        if (selectedShelf == "pyq" || selectedShelf == "all") {
            val pyqQs = pyqSubjects.sumOf { it.questionCount }
            item {
                Spacer(Modifier.height(2.dp))
                SectionHeader(
                    title = "PYQ & Exam Combos (${pyqSubjects.size})",
                    subtitle = "${String.format(Locale.US, "%,d", pyqQs)} Qs",
                    isComp = false
                )
            }
            items(pyqSubjects, key = { "pyq_${it.index}" }) { subj ->
                SubjectRowCard(
                    subject = subj,
                    stats = state.subjectStats[subj.index],
                    lang = state.lang,
                    onOpenChapters = { viewModel.openSubject(subj.index) },
                    onStartQuiz = { viewModel.startSubjectQuiz(subj.index, 20, "smart") }
                )
            }
        }

        // Computer Awareness Section
        if (selectedShelf == "comp" || selectedShelf == "all") {
            item {
                Spacer(Modifier.height(2.dp))
                SectionHeader(
                    title = "Computer Awareness (${compSubjects.size})",
                    subtitle = "${String.format(Locale.US, "%,d", bank.compQuestionCount)} Bilingual",
                    isComp = true
                )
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
        }

        item { Spacer(Modifier.height(24.dp)) }
    }
}

@Composable
private fun WeeklyActivityCard(days: List<DayActivityPoint>, todayCount: Int) {
    val maxCnt = days.maxOfOrNull { it.count }?.coerceAtLeast(10) ?: 10
    val weekTotal = days.sumOf { it.count }
    val avgCnt = (weekTotal / days.size.coerceAtLeast(1)).toFloat()
    val avgLineColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 2.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.14f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column {
                    Text("7-Day Practice Rhythm", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
                    Text(
                        "Weekly total: $weekTotal Qs",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                ) {
                    Text(
                        "Today: $todayCount",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }

            Box(modifier = Modifier.fillMaxWidth().height(86.dp)) {
                // Subtle dashed average reference line
                if (avgCnt > 0f) {
                    val avgFrac = (avgCnt / maxCnt.toFloat()).coerceIn(0.1f, 0.92f)
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 18.dp)
                    ) {
                        val y = size.height * (1f - avgFrac)
                        drawLine(
                            color = avgLineColor,
                            start = Offset(0f, y),
                            end = Offset(size.width, y),
                            strokeWidth = 1.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.Bottom
                ) {
                    days.forEachIndexed { idx, d ->
                        val frac = (d.count.toFloat() / maxCnt.toFloat()).coerceIn(0.10f, 1f)
                        val isToday = idx == days.lastIndex
                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (d.count > 0) "${d.count}" else "",
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 9.sp,
                                color = if (isToday) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(Modifier.height(2.dp))
                            Box(
                                modifier = Modifier
                                    .width(20.dp)
                                    .height((46f * frac).dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(
                                        when {
                                            d.count == 0 -> Brush.verticalGradient(
                                                listOf(
                                                    MaterialTheme.colorScheme.outline.copy(alpha = 0.16f),
                                                    MaterialTheme.colorScheme.outline.copy(alpha = 0.1f)
                                                )
                                            )
                                            isToday -> Brush.verticalGradient(
                                                listOf(Color(0xFF2563EB), Color(0xFF4F46E5))
                                            )
                                            else -> Brush.verticalGradient(
                                                listOf(Color(0xFF10B981), Color(0xFF059669))
                                            )
                                        }
                                    )
                            )
                            Spacer(Modifier.height(5.dp))
                            Text(
                                d.label,
                                style = MaterialTheme.typography.labelSmall,
                                fontSize = 10.sp,
                                color = if (isToday) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = if (isToday) FontWeight.ExtraBold else FontWeight.Medium
                            )
                        }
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
    gradStart: Color,
    gradEnd: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 2.dp,
        border = BorderStroke(1.dp, gradStart.copy(alpha = 0.24f)),
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        listOf(
                            gradStart.copy(alpha = 0.10f),
                            gradEnd.copy(alpha = 0.04f)
                        )
                    )
                )
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(13.dp))
                            .background(Brush.linearGradient(listOf(gradStart, gradEnd))),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
                    }
                    Icon(
                        Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = null,
                        tint = gradStart.copy(alpha = 0.7f),
                        modifier = Modifier.size(18.dp)
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun HeroMetricTile(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(13.dp),
        color = Color.White.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 3.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                value,
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 14.sp,
                fontWeight = FontWeight.ExtraBold,
                color = Color.White,
                maxLines = 1
            )
            Text(
                label,
                style = MaterialTheme.typography.labelSmall,
                fontSize = 9.5.sp,
                color = Color.White.copy(alpha = 0.86f),
                maxLines = 1
            )
        }
    }
}

@Composable
private fun SectionHeader(title: String, subtitle: String, isComp: Boolean) {
    val accent = if (isComp) Color(0xFF0284C7) else Color(0xFFEA580C)
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(accent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    if (isComp) Icons.Default.Computer else Icons.AutoMirrored.Filled.MenuBook,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(16.dp)
                )
            }
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
        }
        Surface(
            shape = CircleShape,
            color = accent.copy(alpha = 0.12f)
        ) {
            Text(
                subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = accent,
                fontWeight = FontWeight.ExtraBold,
                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
            )
        }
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
    val visual = visualForSubject(subject)
    val label = if (lang == "en" && subject.nameEn.isNotBlank()) subject.nameEn else subject.name
    val secondaryLabel = if (lang == "bi" && subject.nameEn.isNotBlank() && subject.nameEn != label) {
        subject.nameEn
    } else null
    val tot = subject.questionCount.coerceAtLeast(1).toFloat()
    val easyFrac = ((stats?.mastered ?: 0) / tot).coerceIn(0f, 1f)
    val weakFrac = ((stats?.weak ?: 0) / tot).coerceIn(0f, 1f)
    val isHighlighted = visual.badge == "NEW"

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = if (isHighlighted) 3.dp else 1.5.dp,
        border = BorderStroke(
            width = if (isHighlighted) 1.5.dp else 1.dp,
            color = if (isHighlighted) visual.start.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.14f)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onOpenChapters)
            .testTag("ssc_subject_card_${subject.index}")
    ) {
        Column(modifier = Modifier.padding(13.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Vibrant gradient emoji tile
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Brush.linearGradient(listOf(visual.start, visual.end))),
                    contentAlignment = Alignment.Center
                ) {
                    Text(visual.glyph, fontSize = 22.sp)
                }

                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            label,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (visual.badge != null) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = visual.start.copy(alpha = 0.16f)
                            ) {
                                Text(
                                    visual.badge,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = visual.start,
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    if (secondaryLabel != null) {
                        Text(
                            secondaryLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = buildString {
                                append("${subject.chapters.size} ch • ${subject.questionCount} Qs")
                                if (stats != null) {
                                    if (stats.read > 0) append(" • ${stats.read} read")
                                    if (stats.weak > 0) append(" • ${stats.weak} weak")
                                }
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (stats != null && stats.attempted > 0) {
                            Surface(
                                shape = CircleShape,
                                color = (if (stats.accuracy >= 70) StudioSage else TerracottaSecondary).copy(alpha = 0.14f)
                            ) {
                                Text(
                                    "${stats.accuracy}%",
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (stats.accuracy >= 70) StudioSage else TerracottaSecondary,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                )
                            }
                        }
                    }
                }

                // Tinted circular play button (IconButton keeps 48.dp touch target)
                IconButton(
                    onClick = onStartQuiz,
                    modifier = Modifier.testTag("ssc_subject_quiz_${subject.index}")
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(visual.start.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Default.PlayArrow,
                            contentDescription = "Start quiz for $label",
                            tint = visual.start,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            // Smooth capsule Easy + Weak progress bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.12f))
            ) {
                if (easyFrac > 0f) {
                    Box(Modifier.weight(easyFrac.coerceAtLeast(0.015f)).height(6.dp).clip(CircleShape).background(StudioSage))
                }
                if (weakFrac > 0f) {
                    Box(Modifier.weight(weakFrac.coerceAtLeast(0.015f)).height(6.dp).clip(CircleShape).background(TerracottaSecondary))
                }
                Box(Modifier.weight((1f - easyFrac - weakFrac).coerceAtLeast(0.01f)).height(6.dp))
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
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 2.dp,
                border = BorderStroke(1.dp, visual.start.copy(alpha = 0.25f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(Brush.linearGradient(listOf(visual.start, visual.end))),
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
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Quiz, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Smart Quiz")
                        }
                        OutlinedButton(
                            onClick = { viewModel.startSubjectQuiz(subj.index, 20, "weak") },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Weak Only")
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
                shadowElevation = 1.5.dp,
                border = BorderStroke(1.dp, if (isExpanded) visual.start.copy(alpha = 0.35f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.14f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .clickable { viewModel.openChapterReader(subj.index, chap.index, studyMode = "notes") }
                    .testTag("ssc_chap_${subj.index}_${chap.index}")
            ) {
                Column(Modifier.padding(13.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    Brush.linearGradient(
                                        listOf(visual.start.copy(alpha = 0.16f), visual.end.copy(alpha = 0.12f))
                                    )
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                String.format(Locale.US, "%02d", chap.index + 1),
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = visual.start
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
                                    append("$readCnt/${chap.questionCount} read")
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Row {
                            IconButton(onClick = { viewModel.openChapterReader(subj.index, chap.index, studyMode = "oneliner") }) {
                                Icon(Icons.AutoMirrored.Filled.MenuBook, contentDescription = "One-liner revision", tint = MaterialTheme.colorScheme.primary)
                            }
                            IconButton(onClick = { viewModel.startChapterQuiz(subj.index, chap.index, 25) }) {
                                Icon(Icons.Default.PlayArrow, contentDescription = "Quiz chapter", tint = visual.start)
                            }
                        }
                    }

                    if (chap.questionCount > 0) {
                        LinearProgressIndicator(
                            progress = { (readCnt.toFloat() / chap.questionCount.toFloat()).coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth().height(5.dp).clip(CircleShape),
                            color = StudioSage,
                            trackColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.12f)
                        )
                    }

                    // Expandable Topic Micro-Lesson Directory
                    if (hasMultiTopics) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = visual.start.copy(alpha = 0.08f),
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
                                    text = if (isExpanded) "Hide ${chap.topics.size} Book Topics" else "Browse ${chap.topics.size} Book Topics (Micro-Lessons)",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = visual.start
                                )
                                Icon(
                                    if (isExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                    contentDescription = "Toggle topics",
                                    tint = visual.start,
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
                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.10f)),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .minimumInteractiveComponentSize()
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable {
                                                viewModel.openChapterReader(
                                                    subjectIndex = subj.index,
                                                    chapterIndex = chap.index,
                                                    topicName = topic.name,
                                                    studyMode = "notes"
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
                                                    text = buildString {
                                                        append("$tRead/${topic.questionCount} read")
                                                        if (topic.subTopicNames.isNotEmpty()) {
                                                            append(" • ${topic.subTopicNames.size} subtopics")
                                                        }
                                                    },
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            Icon(
                                                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                                contentDescription = "Open topic",
                                                tint = visual.start,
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

