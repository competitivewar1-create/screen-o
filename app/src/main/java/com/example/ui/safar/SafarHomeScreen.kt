package com.example.ui.safar

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.FactCheck
import androidx.compose.material.icons.rounded.HistoryEdu
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SaveAlt
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.ssc.SscProgressSnapshot
import com.example.data.ssc.SscQuestionBank
import kotlin.math.roundToInt

/**
 * Clean, distraction-free Home screen for Mera Safar:
 *   1. Today's Goal (आज का लक्ष्य)
 *   2. Continue Card (जहाँ छोड़ा था) — unfinished quiz OR last opened chapter
 *   3. Exactly 4 main cards: सीखें (Seekhein), PYQ, रिवीज़न (Revision), टेस्ट (Test)
 */
@Composable
fun SafarHomeScreen(
    bank: SscQuestionBank,
    progress: SscProgressSnapshot,
    todayDone: Int,
    dailyTarget: Int = 50,
    streakDays: Int,
    accuracyPct: Int,
    dueRevisionCount: Int,
    savedCount: Int,
    mistakeCount: Int,
    hasUnfinishedQuiz: Boolean,
    unfinishedQuizTitle: String = "",
    unfinishedQuizProgress: String = "",
    onResumeQuiz: () -> Unit,
    onContinueLastChapter: (subjectIndex: Int, chapterIndex: Int) -> Unit,
    onOpenSeekhein: () -> Unit,
    onOpenPyq: () -> Unit,
    onOpenRevision: () -> Unit,
    onOpenTest: () -> Unit,
    onOpenProgress: () -> Unit = {},
    onOpenPdfLibrary: () -> Unit,
    onOpenBackup: () -> Unit,
) {
    val zoom = LocalSafarZoom.current
    val goalFrac = (todayDone.toFloat() / dailyTarget.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
    val goalPct = (goalFrac * 100f).roundToInt()

    val lastReadInfo = remember(progress.lastRead, bank) {
        val ptr = progress.lastRead ?: return@remember null
        val subj = bank.subjects.getOrNull(ptr.subjectIndex) ?: return@remember null
        val chap = subj.chapters.getOrNull(ptr.chapterIndex) ?: return@remember null
        Triple(ptr.subjectIndex, ptr.chapterIndex, subj to chap)
    }

    val pyqCount = remember(bank) {
        bank.subjects.filter { it.isPyqVault || it.isPyq }.sumOf { it.questionCount }
    }
    val revisionTotal = mistakeCount + dueRevisionCount + savedCount

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(SafarColors.Bg),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // 1. Today's Goal Card (आज का लक्ष्य)
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = SafarColors.Card,
                border = BorderStroke(1.dp, SafarColors.Border),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 760.dp)
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(20.dp))
                    .clickable(onClick = onOpenProgress)
                    .testTag("home_today_goal_card"),
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "Today's Goal",
                                color = SafarColors.Muted,
                                fontSize = (13.5f * zoom).sp,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "$todayDone / $dailyTarget Qs",
                                color = SafarColors.Ink,
                                fontSize = (28f * zoom).sp,
                                fontWeight = FontWeight.Black,
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = SafarColors.SelBg,
                        ) {
                            Text(
                                text = if (streakDays > 0) "${streakDays}d streak" else "$goalPct%",
                                color = SafarColors.Accent,
                                fontSize = (14.5f * zoom).sp,
                                fontWeight = FontWeight.ExtraBold,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(10.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(SafarColors.SegTrack),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(goalFrac)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(999.dp))
                                .background(SafarColors.Accent),
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = if (todayDone >= dailyTarget) "Goal reached!" else "${(dailyTarget - todayDone).coerceAtLeast(0)} Qs left",
                            color = if (todayDone >= dailyTarget) SafarColors.Mint else SafarColors.Muted,
                            fontSize = (13.5f * zoom).sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = "Accuracy: $accuracyPct% · Analytics ›",
                            color = SafarColors.Accent,
                            fontSize = (13.5f * zoom).sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }

        // 2. Continue Card ("जहाँ छोड़ा था")
        item {
            val isQuizResume = hasUnfinishedQuiz
            val titleText = when {
                isQuizResume -> unfinishedQuizTitle.ifBlank { "Resume unfinished quiz" }
                lastReadInfo != null -> {
                    val (subj, chap) = lastReadInfo.third
                    safarCleanName(chap.name).ifBlank { safarCleanName(subj.name) }
                }
                else -> "Start Learning"
            }
            val subText = when {
                isQuizResume -> "Unfinished Quiz · ${unfinishedQuizProgress.ifBlank { "Continue" }}"
                lastReadInfo != null -> {
                    val (subj, chap) = lastReadInfo.third
                    val en = chap.nameEn.ifBlank { subj.nameEn }
                    if (en.isNotBlank()) "${safarCleanName(subj.name)} · $en" else safarCleanName(subj.name)
                }
                else -> "Open your first subject to start today's goal"
            }

            Surface(
                shape = RoundedCornerShape(20.dp),
                color = SafarColors.SelBg,
                border = BorderStroke(1.2.dp, SafarColors.Accent.copy(alpha = 0.45f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 760.dp)
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(20.dp))
                    .clickable {
                        when {
                            isQuizResume -> onResumeQuiz()
                            lastReadInfo != null -> onContinueLastChapter(lastReadInfo.first, lastReadInfo.second)
                            else -> onOpenSeekhein()
                        }
                    }
                    .testTag("home_continue_card"),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(SafarColors.Accent),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = "Continue",
                            tint = SafarColors.AccentInk,
                            modifier = Modifier.size(28.dp),
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Text(
                            text = "Continue",
                            color = SafarColors.Accent,
                            fontSize = (12.5f * zoom).sp,
                            fontWeight = FontWeight.ExtraBold,
                        )
                        Text(
                            text = titleText,
                            color = SafarColors.Ink,
                            fontSize = (18f * zoom).sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = subText,
                            color = SafarColors.Muted,
                            fontSize = (13f * zoom).sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = "Open",
                        tint = SafarColors.Accent,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
        }

        // 3. Exactly 4 Primary Cards: सीखें, PYQ, रिवीज़न, टेस्ट
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 760.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Max),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    HomeMainCard(
                        icon = Icons.Rounded.MenuBook,
                        titleHi = "Learn",
                        titleEn = "Chapter-wise",
                        meta = "${bank.subjects.count { !it.isPyqVault }} Subjects · Read & Practice",
                        tag = "home_card_seekhein",
                        onClick = onOpenSeekhein,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                    )
                    HomeMainCard(
                        icon = Icons.Rounded.HistoryEdu,
                        titleHi = "PYQ",
                        titleEn = "Previous Year",
                        meta = "Exam → Year → Subject ($pyqCount)",
                        tag = "home_card_pyq",
                        onClick = onOpenPyq,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Max),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    HomeMainCard(
                        icon = Icons.Rounded.Bookmarks,
                        titleHi = "Revision",
                        titleEn = "Smart Review",
                        meta = if (revisionTotal > 0) "$mistakeCount wrong · $dueRevisionCount due" else "Mistakes · Saved · Due",
                        tag = "home_card_revision",
                        onClick = onOpenRevision,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                    )
                    HomeMainCard(
                        icon = Icons.Rounded.FactCheck,
                        titleHi = "Test",
                        titleEn = "Subject & Mock",
                        meta = "Timed Mock (-1/3)",
                        tag = "home_card_test",
                        onClick = onOpenTest,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                    )
                }
            }
        }

        // 4. Quiet Analytics / PDF / Backup Row
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 760.dp)
                    .padding(top = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                QuietUtilityChip(
                    icon = Icons.Rounded.FactCheck,
                    label = "Analytics",
                    tag = "home_analytics_chip",
                    onClick = onOpenProgress,
                    modifier = Modifier.weight(1f),
                )
                QuietUtilityChip(
                    icon = Icons.Rounded.PictureAsPdf,
                    label = "PDF Notes",
                    tag = "home_pdf_chip",
                    onClick = onOpenPdfLibrary,
                    modifier = Modifier.weight(1f),
                )
                QuietUtilityChip(
                    icon = Icons.Rounded.SaveAlt,
                    label = "Sync",
                    tag = "home_backup_chip",
                    onClick = onOpenBackup,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun HomeMainCard(
    icon: ImageVector,
    titleHi: String,
    titleEn: String,
    meta: String,
    tag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val zoom = LocalSafarZoom.current
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = SafarColors.Card,
        border = BorderStroke(1.dp, SafarColors.Border),
        modifier = modifier
            .heightIn(min = 160.dp)
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .testTag(tag),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(SafarColors.SelBg),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = titleHi,
                    tint = SafarColors.Accent,
                    modifier = Modifier.size(24.dp),
                )
            }
            Spacer(Modifier.height(14.dp))
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = titleHi,
                    color = SafarColors.Ink,
                    fontSize = (20f * zoom).sp,
                    lineHeight = (26f * zoom).sp,
                    fontWeight = FontWeight.Black,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = titleEn,
                    color = SafarColors.Accent,
                    fontSize = (12.5f * zoom).sp,
                    lineHeight = (16f * zoom).sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                )
                Text(
                    text = meta,
                    color = SafarColors.Muted,
                    fontSize = (12f * zoom).sp,
                    lineHeight = (16f * zoom).sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun QuietUtilityChip(
    icon: ImageVector,
    label: String,
    tag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = SafarColors.Card,
        border = BorderStroke(1.dp, SafarColors.Border),
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag(tag),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = SafarColors.Muted,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = label,
                color = SafarColors.Ink,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
