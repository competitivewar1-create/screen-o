package com.example.ui.ssc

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
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Computer
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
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
    val gkSubjects = bank.subjects.filter { !it.isComp }
    val compSubjects = bank.subjects.filter { it.isComp }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Hero KPI Banner
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                MaterialTheme.colorScheme.primary,
                                MaterialTheme.colorScheme.tertiary.copy(alpha = 0.85f)
                            )
                        )
                    )
                    .padding(18.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "NATIVE SSC + COMPUTER HUB",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.82f),
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${bank.allQuestions.size} Questions • ${bank.subjects.size} Subjects",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onPrimary,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.18f)
                        ) {
                            Text(
                                text = "${ov.readiness}% Ready",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onPrimary,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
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
                    }
                }
            }
        }

        // Latest Test Fixes Card Banner
        if (fixPack != null) {
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = if (fixPack.pendingCount > 0) {
                        TerracottaSecondary.copy(alpha = 0.12f)
                    } else {
                        StudioSage.copy(alpha = 0.14f)
                    },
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
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    Icons.Default.Build,
                                    contentDescription = "Fixes",
                                    tint = if (fixPack.pendingCount > 0) TerracottaSecondary else StudioSage,
                                    modifier = Modifier.size(20.dp)
                                )
                                Column {
                                    Text(
                                        text = "Latest Test Fix Report Card",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "Score ${fixPack.score}/100 • ${fixPack.pendingCount} Pending / ${fixPack.fixedCount} Fixed",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Open fixes")
                        }
                        LinearProgressIndicator(
                            progress = { fixPack.progressFraction },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(CircleShape),
                            color = StudioSage,
                            trackColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f),
                        )
                    }
                }
            }
        }

        // Primary Actions Row
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = { viewModel.navigateTo(SscSubScreen.DIAG_SETUP) },
                        shape = RoundedCornerShape(16.dp),
                        contentPadding = PaddingValues(vertical = 14.dp, horizontal = 12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("ssc_open_diag100_btn")
                    ) {
                        Icon(Icons.Default.EmojiEvents, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("100-Marks Test", fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Button(
                        onClick = { viewModel.navigateTo(SscSubScreen.AI_TUTOR) },
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.secondary,
                            contentColor = MaterialTheme.colorScheme.onSecondary
                        ),
                        contentPadding = PaddingValues(vertical = 14.dp, horizontal = 12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("ssc_open_ai_tutor_btn")
                    ) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("AI GK Tutor", fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { viewModel.startSmartMixedQuiz("weak", 20) },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("ssc_weak_quiz_btn")
                    ) {
                        Text("Weak Rescue", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    OutlinedButton(
                        onClick = { viewModel.startSmartMixedQuiz("comp", 20) },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("ssc_comp_quiz_btn")
                    ) {
                        Text("Computer Quiz", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    OutlinedButton(
                        onClick = { viewModel.startSmartMixedQuiz("bookmarked", 20) },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("ssc_bm_quiz_btn")
                    ) {
                        Text("Saved (${ov.bookmarkCount})", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }

        // GK Subjects Section
        item {
            SectionHeader(
                title = "SSC GK & PYQ (${gkSubjects.size})",
                subtitle = "${bank.gkQuestionCount} Questions",
                isComp = false
            )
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
            SectionHeader(
                title = "Computer Awareness (${compSubjects.size})",
                subtitle = "${bank.compQuestionCount} Bilingual Questions",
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

        item { Spacer(Modifier.height(24.dp)) }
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
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onPrimary
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f)
            )
        }
    }
}

@Composable
private fun SectionHeader(title: String, subtitle: String, isComp: Boolean) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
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
    val masteredFrac = if (subject.questionCount > 0) {
        ((stats?.mastered ?: 0).toFloat() / subject.questionCount.toFloat()).coerceIn(0f, 1f)
    } else 0f

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onOpenChapters)
            .testTag("ssc_subject_card_${subject.index}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = buildString {
                            append("${subject.chapters.size} chapters • ${subject.questionCount} Qs")
                            if (stats != null && stats.attempted > 0) {
                                append(" • ${stats.accuracy}% acc")
                            }
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    IconButton(
                        onClick = onStartQuiz,
                        modifier = Modifier.testTag("ssc_subject_quiz_${subject.index}")
                    ) {
                        Icon(
                            Icons.Default.PlayArrow,
                            contentDescription = "Start quiz for $label",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    Icon(
                        Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = "Open chapters",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.align(Alignment.CenterVertically)
                    )
                }
            }
            LinearProgressIndicator(
                progress = { masteredFrac },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp)
                    .clip(CircleShape),
                color = if (subject.isComp) MaterialTheme.colorScheme.primary else StudioSage,
                trackColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.16f),
            )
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
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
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
        items(subj.chapters, key = { "ch_${subj.index}_${it.index}" }) { chap ->
            val chapName = if (state.lang == "en" && chap.nameEn.isNotBlank()) chap.nameEn else chap.name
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
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(chapName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text(
                            text = "${chap.questionCount} questions • ${chap.ref}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = { viewModel.startChapterQuiz(subj.index, chap.index, 25) }) {
                        Icon(Icons.Default.PlayArrow, contentDescription = "Quiz chapter", tint = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }
    }
}

@Composable
fun SscChapterReaderScreen(
    state: SscTutorUiState,
    viewModel: SscTutorViewModel,
) {
    val bank = state.bank ?: return
    val qs = bank.byChapter.getOrNull(state.selectedSubjectIndex)?.getOrNull(state.selectedChapterIndex).orEmpty()
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = { viewModel.startChapterQuiz(state.selectedSubjectIndex, state.selectedChapterIndex, 25) },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.Quiz, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Chapter Quiz (${qs.size})")
                }
                OutlinedButton(
                    onClick = {
                        viewModel.setAiTutorTab(3)
                        viewModel.navigateTo(SscSubScreen.AI_TUTOR)
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Chapter Lab")
                }
            }
        }
        items(qs, key = { it.id }) { rawQ ->
            val q = viewModel.getDisplayQuestion(rawQ)
            val isBm = q.id in state.progress.bookmarks
            val isRead = q.id in state.progress.reads
            val depth = state.aiExplainActiveDepth[q.id] ?: "simple"
            val cache = state.progress.aiExplainCache[q.id]

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Text(
                            text = q.prompt,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f)
                        )
                        Row {
                            IconButton(onClick = { viewModel.markRead(q.id, !isRead) }) {
                                Icon(
                                    Icons.Default.CheckCircle,
                                    contentDescription = if (isRead) "Marked read" else "Mark read",
                                    tint = if (isRead) StudioSage else MaterialTheme.colorScheme.outline
                                )
                            }
                            IconButton(onClick = { viewModel.toggleBookmark(q.id) }) {
                                Icon(
                                    if (isBm) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                                    contentDescription = "Bookmark",
                                    tint = if (isBm) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                                )
                            }
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = StudioSage.copy(alpha = 0.14f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "✓ ${q.correctAnswer}",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                            color = StudioSage,
                            modifier = Modifier.padding(10.dp)
                        )
                    }

                    val note = listOf(q.explanation, q.detail).filter(String::isNotBlank).joinToString("\n")
                    if (note.isNotBlank()) {
                        Text(note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }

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
