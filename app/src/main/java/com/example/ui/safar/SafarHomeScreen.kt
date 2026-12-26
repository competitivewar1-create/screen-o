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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.ui.res.painterResource
import com.example.R
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun SafarHomeScreen(
    worlds: List<SafarWorld>,
    starsMap: Map<String, Int>,
    streakDays: Int,
    dueRevisionCount: Int,
    savedCount: Int,
    mistakeCount: Int,
    hasUnfinishedQuiz: Boolean,
    gkOnlyMode: Boolean,
    isSyncing: Boolean = false,
    onToggleGkOnly: () -> Unit,
    onOpenWorld: (SafarWorld) -> Unit,
    onResumeQuiz: () -> Unit,
    onOpenMore: () -> Unit,
    onOpenDailyRevision: () -> Unit,
    onOpenMockTest: () -> Unit,
    onOpenStudyPlan: () -> Unit,
    onOpenProgress: () -> Unit,
    onOpenRevisionNotes: () -> Unit,
    onOpenSaved: () -> Unit,
    onOpenMistakes: () -> Unit,
    onOpenPdfLibrary: () -> Unit,
    onOpenWebApp: () -> Unit,
    onOpenMindMap: () -> Unit,
    onOpenSync: () -> Unit,
    onOpenBackup: () -> Unit,
    coachHeadline: String = "",
    coachSubtitle: String = "",
    onOpenAiTutor: () -> Unit = {},
    onOpenWeakRescue: () -> Unit = {},
) {
    val zoom = LocalSafarZoom.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(SafarColors.HomeGradient),
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp)
                .align(Alignment.TopCenter)
                .statusBarsPadding(),
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 112.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Image(
                            painter = painterResource(R.drawable.ic_mera_safar_logo_1798275703548),
                            contentDescription = "Mera Safar Logo",
                            modifier = Modifier
                                .size(46.dp)
                                .clip(RoundedCornerShape(14.dp)),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Mera Safar",
                                color = SafarColors.Ink,
                                fontSize = (26f * zoom).sp,
                                fontWeight = FontWeight.Black,
                                letterSpacing = (-0.4).sp,
                                maxLines = 1,
                            )
                            Text(
                                text = if (gkOnlyMode) "GK सफ़र · केवल सामान्य ज्ञान" else "पूरा सफ़र · सभी विषय",
                                color = SafarColors.Muted,
                                fontSize = (12.5f * zoom).sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                            )
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = SafarColors.Gold,
                        modifier = Modifier.testTag("safar_streak_badge"),
                    ) {
                        Text(
                            text = "🔥 $streakDays दिन",
                            color = SafarColors.GoldInk,
                            fontSize = (14f * zoom).sp,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        )
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SafarToolPill(
                        label = if (gkOnlyMode) "✓ GK Only" else "GK Only",
                        highlight = gkOnlyMode,
                        onClick = onToggleGkOnly,
                        tag = "safar_gk_only_pill",
                    )
                    SafarToolPill(
                        label = "🧠 Mind Map",
                        onClick = onOpenMindMap,
                        tag = "safar_top_mindmap_pill",
                    )
                    SafarToolPill(
                        label = "📄 PDF Reader",
                        onClick = onOpenPdfLibrary,
                        tag = "safar_top_pdf_pill",
                    )
                    SafarToolPill(
                        label = "🌐 Web App",
                        onClick = onOpenWebApp,
                        tag = "safar_top_webapp_pill",
                    )
                    if (isSyncing) {
                        SafarToolPill(
                            label = "⏳ Syncing…",
                            onClick = onOpenSync,
                            tag = "safar_top_syncing_pill",
                        )
                    }
                }
            }

            if (coachHeadline.isNotBlank()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = SafarColors.Card,
                        border = BorderStroke(1.5.dp, SafarColors.Gold.copy(alpha = 0.65f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("safar_ai_coach_card"),
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = "✨ AI COACH",
                                color = SafarColors.Gold,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Black,
                                letterSpacing = 1.sp,
                            )
                            Text(
                                text = coachHeadline,
                                color = SafarColors.Ink,
                                fontSize = (15f * zoom).sp,
                                fontWeight = FontWeight.Black,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (coachSubtitle.isNotBlank()) {
                                Text(
                                    text = coachSubtitle,
                                    color = SafarColors.Muted,
                                    fontSize = (12.5f * zoom).sp,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                SafarToolPill(
                                    label = "💬 AI Tutor",
                                    highlight = true,
                                    onClick = onOpenAiTutor,
                                    tag = "safar_coach_tutor_btn",
                                )
                                SafarToolPill(
                                    label = "🌳 AI Mind Map",
                                    onClick = onOpenMindMap,
                                    tag = "safar_coach_mindmap_btn",
                                )
                                if (mistakeCount > 0) {
                                    SafarToolPill(
                                        label = "🎯 Weak ($mistakeCount)",
                                        onClick = onOpenWeakRescue,
                                        tag = "safar_coach_weak_btn",
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (hasUnfinishedQuiz) {
                item {
                    SafarWhitePillButton(
                        text = "▶ Resume Quiz",
                        onClick = onResumeQuiz,
                        tag = "safar_resume_btn",
                    )
                }
            }

            itemsIndexed(
                items = worlds,
                key = { _, w -> "world_${w.id}" },
            ) { idx, world ->
                val doneCount = world.levels.count { (starsMap[it.id] ?: 0) > 0 }
                val starSum = world.levels.sumOf { starsMap[it.id] ?: 0 }
                val totalLevels = world.levels.size.coerceAtLeast(1)
                val fraction = (doneCount.toFloat() / totalLevels.toFloat()).coerceIn(0f, 1f)
                val cardBg = SafarColors.WorldColors[idx % SafarColors.WorldColors.size]

                Surface(
                    shape = RoundedCornerShape(28.dp),
                    color = cardBg,
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(28.dp))
                        .clickable { onOpenWorld(world) }
                        .testTag("safar_world_${world.id}"),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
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
                                    fontSize = (21f * zoom).sp,
                                    fontWeight = FontWeight.Black,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "$doneCount / ${world.levels.size} लेवल · ★ $starSum · ${world.totalQuestions} सवाल",
                                    color = SafarColors.Ink.copy(alpha = 0.90f),
                                    fontSize = (13.5f * zoom).sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Text(
                                text = "›",
                                color = SafarColors.Ink,
                                fontSize = 30.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(start = 8.dp),
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(SafarColors.Ink.copy(alpha = 0.25f)),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(fraction)
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(SafarColors.Ink),
                            )
                        }
                    }
                }
            }

            item {
                Spacer(Modifier.height(4.dp))
                SafarWhitePillButton(
                    text = "More Features",
                    onClick = onOpenMore,
                    tag = "safar_more_features_btn",
                )
            }

            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    SafarToolPill(
                        label = "Daily Revision ($dueRevisionCount)",
                        highlight = dueRevisionCount > 0,
                        onClick = onOpenDailyRevision,
                        tag = "safar_pill_revision",
                    )
                    SafarToolPill(label = "Mock Test", onClick = onOpenMockTest, tag = "safar_pill_mock")
                    SafarToolPill(label = "Study Plan", onClick = onOpenStudyPlan, tag = "safar_pill_plan")
                    SafarToolPill(label = "Progress", onClick = onOpenProgress, tag = "safar_pill_progress")
                    SafarToolPill(label = "Revision Notes", onClick = onOpenRevisionNotes, tag = "safar_pill_notes")
                }
            }

            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    SafarToolPill(
                        label = "Saved ($savedCount)",
                        onClick = onOpenSaved,
                        tag = "safar_pill_saved",
                    )
                    SafarToolPill(
                        label = "Mistakes ($mistakeCount)",
                        onClick = onOpenMistakes,
                        tag = "safar_pill_mistakes",
                    )
                    SafarToolPill(label = "PDF Reader", onClick = onOpenPdfLibrary, tag = "safar_pill_pdf")
                    SafarToolPill(label = "Sync", onClick = onOpenSync, tag = "safar_pill_sync")
                    SafarToolPill(label = "Backup", onClick = onOpenBackup, tag = "safar_pill_backup")
                }
            }
        }
    }
}
