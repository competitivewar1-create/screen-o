package com.example.ui.ssc.naya

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.cloud.CloudSyncUiState
import com.example.data.ssc.CoachActionType
import com.example.data.ssc.SscSubScreen
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.viewmodel.SscTutorUiState
import com.example.viewmodel.SscTutorViewModel

/**
 * Screen 1 of the completely redesigned SSC/NTPC interface ("Saffron Editorial").
 * - Matte charcoal canvas, warm ivory typography, single burnt-saffron action.
 * - Very simple Hindi, large legible text, zero emojis, zero cluttered cards.
 * - Pure presentation layer: calls existing SscTutorViewModel functions untouched.
 */
@Composable
fun NayaHomeScreen(
    state: SscTutorUiState,
    syncState: CloudSyncUiState,
    viewModel: SscTutorViewModel,
    onOpenPdfViewer: () -> Unit,
    onOpenSettings: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val ov = state.overallStats
    val isEn = state.lang == "en"
    val pendingFixes = state.progress.fixPack?.pendingCount ?: 0
    val dueRecall = state.dueRecallCount
    val weakCount = ov.weakCount
    val totalRead = ov.readCount
    val totalQs = ov.totalQuestions.takeIf { it > 0 } ?: 11181
    val primary = state.coachBrief?.primaryAction
    var showSubjects by remember { mutableStateOf(false) }

    val focusTitle = nayaCleanText(when {
        pendingFixes > 0 -> if (isEn) "Fix $pendingFixes mistakes" else "$pendingFixes गलतियाँ सुधारें"
        primary?.type == CoachActionType.REVIEW_DUE_RECALL -> if (isEn) "Review due cards" else "याद कार्ड दोहराएँ"
        primary?.type == CoachActionType.RESCUE_WEAK_CHAPTER -> primary.title.removePrefix("Re-learn: ")
        primary != null && primary.title.isNotBlank() -> primary.title
        else -> if (isEn) "Start with Polity" else "संविधान से शुरू करें"
    })

    val focusSubtitle = when {
        pendingFixes > 0 -> if (isEn) "Wrong questions from your last mock test" else "पिछले मॉक टेस्ट के गलत प्रश्न बाकी हैं"
        dueRecall >= 5 -> if (isEn) "$dueRecall cards ready to recall" else "$dueRecall प्रश्न दोहराने के लिए तैयार हैं"
        ov.todayCount > 0 -> if (isEn) "${ov.todayCount} today • $totalRead read" else "आज ${ov.todayCount} प्रश्न हुए • कुल $totalRead पढ़े"
        else -> if (isEn) "One short lesson is waiting for you" else "आज का एक छोटा पाठ आपका इंतज़ार कर रहा है"
    }

    val primaryButtonLabel = when {
        pendingFixes > 0 -> if (isEn) "Fix now" else "अभी सुधारें"
        dueRecall >= 5 -> if (isEn) "Start review" else "दोहराना शुरू करें"
        else -> if (isEn) "Start reading" else "पढ़ना शुरू करें"
    }

    val langLabel = when (state.lang) {
        "hi" -> "हिं"
        "en" -> "EN"
        else -> "हिं+EN"
    }

    val isSyncing = state.isSyncingNow || syncState is CloudSyncUiState.Syncing
    val syncDotColor = when (syncState) {
        is CloudSyncUiState.Success -> NayaTokens.Sage
        is CloudSyncUiState.Error -> NayaTokens.Danger
        is CloudSyncUiState.Syncing -> NayaTokens.Saffron
        CloudSyncUiState.Idle -> NayaTokens.InkFaint
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(NayaTokens.Bg)
            .windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.TopCenter,
    ) {
        if (state.isLoadingBank) {
            Column(
                modifier = Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                CircularProgressIndicator(
                    color = NayaTokens.Saffron,
                    strokeWidth = 2.5.dp,
                    modifier = Modifier.size(32.dp),
                )
                Text(
                    text = "प्रश्न तैयार हो रहे हैं",
                    color = NayaTokens.InkMuted,
                    fontSize = 18.sp,
                )
            }
            return@Box
        }

        if (state.bankError != null) {
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(horizontal = 32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                Text(
                    text = "डेटा खुल नहीं पाया",
                    color = NayaTokens.Ink,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = state.bankError.orEmpty(),
                    color = NayaTokens.InkMuted,
                    fontSize = 15.sp,
                )
                Button(
                    onClick = viewModel::retryLoad,
                    shape = RoundedCornerShape(6.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = NayaTokens.Saffron,
                        contentColor = NayaTokens.SaffronInk,
                    ),
                    contentPadding = PaddingValues(horizontal = 32.dp, vertical = 14.dp),
                ) {
                    Text("दोबारा कोशिश करें", fontSize = 17.sp, fontWeight = FontWeight.Bold)
                }
            }
            return@Box
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(horizontal = 24.dp, vertical = 16.dp),
        ) {
            // Minimal quiet top bar: wordmark on left, language + sync dot on right
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 28.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = if (isEn) "STUDY" else "स्वाध्याय",
                        color = NayaTokens.InkMuted,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                        letterSpacing = 1.2.sp,
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(4.dp))
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = ripple(color = NayaTokens.Saffron),
                                    onClick = viewModel::toggleLanguage,
                                )
                                .padding(horizontal = 10.dp, vertical = 8.dp)
                                .testTag("naya_lang_toggle"),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = langLabel,
                                color = NayaTokens.InkMuted,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(4.dp))
                                .clickable(
                                    enabled = !isSyncing,
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = ripple(color = NayaTokens.Saffron),
                                    onClick = { viewModel.syncNow(false) },
                                )
                                .padding(horizontal = 10.dp, vertical = 8.dp)
                                .testTag("naya_sync_btn"),
                            contentAlignment = Alignment.Center,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                if (isSyncing) {
                                    CircularProgressIndicator(
                                        color = NayaTokens.Saffron,
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(12.dp),
                                    )
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(syncDotColor)
                                    )
                                }
                                Text(
                                    text = if (isSyncing) "सिंक..." else "सिंक",
                                    color = NayaTokens.InkMuted,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium,
                                )
                            }
                        }
                    }
                }
            }

            // Quiet single-line progress truth (no gauge, no badges)
            item {
                Text(
                    text = if (isEn) {
                        "$totalRead / $totalQs read  •  ${ov.accuracy}% acc  •  ${state.studyStreakDays}d streak"
                    } else {
                        "$totalRead / $totalQs पढ़े  •  सटीकता ${ov.accuracy}%  •  ${state.studyStreakDays} दिन लगातार"
                    },
                    color = NayaTokens.InkFaint,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 12.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(20.dp))
            }

            // Editorial Focal Headline — ONE thing to focus on right now
            item {
                Text(
                    text = focusTitle,
                    color = NayaTokens.Ink,
                    fontSize = 36.sp,
                    lineHeight = 44.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = focusSubtitle,
                    color = NayaTokens.InkMuted,
                    fontSize = 18.sp,
                    lineHeight = 26.sp,
                )
                Spacer(Modifier.height(28.dp))

                // ONE clear primary action button
                Button(
                    onClick = {
                        val action = primary
                        when (action?.type) {
                            CoachActionType.FIX_TEST_MISTAKES -> viewModel.navigateTo(SscSubScreen.FIXES)
                            CoachActionType.REVIEW_DUE_RECALL -> viewModel.navigateTo(SscSubScreen.RECALL)
                            CoachActionType.RESCUE_WEAK_CHAPTER,
                            CoachActionType.LEARN_NEXT_TOPIC -> viewModel.openChapterReader(
                                subjectIndex = action.subjectIndex,
                                chapterIndex = action.chapterIndex,
                                topicName = action.topicName,
                                studyMode = "guided",
                            )
                            null -> viewModel.openChapterReader(0, 0, studyMode = "guided")
                        }
                    },
                    shape = RoundedCornerShape(6.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = NayaTokens.Saffron,
                        contentColor = NayaTokens.SaffronInk,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(60.dp)
                        .testTag("naya_primary_cta"),
                ) {
                    Text(
                        text = primaryButtonLabel,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.3.sp,
                    )
                }
                Spacer(Modifier.height(40.dp))
            }

            // Quiet hairline-separated index — every existing feature reachable in 1 tap
            item {
                HorizontalDivider(color = NayaTokens.Hairline, thickness = 1.dp)
            }

            item {
                NayaIndexRow(
                    title = if (isEn) "Subjects" else "विषय",
                    meta = if (showSubjects) (if (isEn) "Hide" else "छुपाएँ") else "${state.bank?.subjects?.size ?: 20}",
                    metaAccent = showSubjects,
                    tag = "naya_row_subjects",
                    onClick = { showSubjects = !showSubjects },
                )
                AnimatedVisibility(visible = showSubjects) {
                    val subjects = state.bank?.subjects.orEmpty()
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(NayaTokens.Surface)
                            .padding(horizontal = 18.dp, vertical = 6.dp)
                    ) {
                        subjects.forEach { subj ->
                            val label = nayaCleanText(if (isEn && subj.nameEn.isNotBlank()) subj.nameEn else subj.name)
                            val st = state.subjectStats[subj.index]
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = ripple(color = NayaTokens.Saffron),
                                        onClick = { viewModel.openSubject(subj.index) },
                                    )
                                    .padding(vertical = 13.dp)
                                    .testTag("naya_subj_${subj.index}"),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = label,
                                    color = NayaTokens.Ink,
                                    fontSize = 17.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                Spacer(Modifier.width(12.dp))
                                Text(
                                    text = "${st?.read ?: 0}/${subj.questionCount}",
                                    color = NayaTokens.InkFaint,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 12.5.sp,
                                )
                            }
                            HorizontalDivider(color = NayaTokens.Hairline, thickness = 0.75.dp)
                        }
                    }
                }
            }
            if (pendingFixes > 0) {
                item {
                    NayaIndexRow(
                        title = if (isEn) "Fix Mistakes" else "गलतियाँ सुधारें",
                        meta = "$pendingFixes",
                        metaAccent = true,
                        tag = "naya_row_fixes",
                        onClick = { viewModel.navigateTo(SscSubScreen.FIXES) },
                    )
                }
            }
            item {
                NayaIndexRow(
                    title = if (isEn) "Mock Test" else "मॉक परीक्षा",
                    meta = if (state.progress.diagReports.isNotEmpty()) {
                        if (isEn) "${state.progress.diagReports.size} done" else "${state.progress.diagReports.size} दिए"
                    } else if (isEn) "100 marks" else "100 अंक",
                    tag = "naya_row_mock",
                    onClick = { viewModel.navigateTo(SscSubScreen.DIAG_SETUP) },
                )
            }
            item {
                NayaIndexRow(
                    title = if (isEn) "Recall Cards" else "याद कार्ड",
                    meta = if (dueRecall > 0) {
                        if (isEn) "$dueRecall due" else "$dueRecall बाकी"
                    } else if (isEn) "All clear" else "सब याद",
                    tag = "naya_row_recall",
                    onClick = { viewModel.navigateTo(SscSubScreen.RECALL) },
                )
            }
            item {
                NayaIndexRow(
                    title = if (isEn) "Weak Questions" else "कमज़ोर प्रश्न",
                    meta = if (weakCount > 0) "$weakCount" else "",
                    tag = "naya_row_weak",
                    onClick = { viewModel.navigateTo(SscSubScreen.WEAK_HUB) },
                )
            }
            item {
                NayaIndexRow(
                    title = if (isEn) "Custom Test" else "अपना टेस्ट",
                    meta = "",
                    tag = "naya_row_custom",
                    onClick = { viewModel.navigateTo(SscSubScreen.CUSTOM_QUIZ) },
                )
            }
            item {
                NayaIndexRow(
                    title = if (isEn) "Search" else "खोजें",
                    meta = "",
                    tag = "naya_row_search",
                    onClick = { viewModel.navigateTo(SscSubScreen.SEARCH) },
                )
            }
            item {
                NayaIndexRow(
                    title = if (isEn) "AI Tutor" else "AI गुरु",
                    meta = "",
                    tag = "naya_row_ai",
                    onClick = { viewModel.navigateTo(SscSubScreen.AI_TUTOR) },
                )
            }
            item {
                NayaIndexRow(
                    title = if (isEn) "PDF Reader" else "PDF पढ़ें",
                    meta = "",
                    tag = "naya_row_pdf",
                    onClick = onOpenPdfViewer,
                )
            }
            item {
                NayaIndexRow(
                    title = if (isEn) "Settings" else "सेटिंग",
                    meta = "",
                    tag = "naya_row_settings",
                    onClick = onOpenSettings,
                )
            }

            item {
                Spacer(Modifier.height(36.dp))
                // Quiet secondary readout for saved AI tests if user has any
                if (state.progress.savedAiBank.isNotEmpty()) {
                    Surface(
                        color = NayaTokens.Surface,
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(6.dp))
                            .clickable(onClick = viewModel::startSavedAiQuiz)
                            .testTag("naya_saved_ai_row"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "सहेजे गए AI प्रश्न",
                                color = NayaTokens.Ink,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Medium,
                            )
                            Text(
                                text = "${state.progress.savedAiBank.size}",
                                color = NayaTokens.Saffron,
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                    Spacer(Modifier.height(24.dp))
                }
            }
        }
    }
}

@Composable
private fun NayaIndexRow(
    title: String,
    meta: String,
    metaAccent: Boolean = false,
    tag: String,
    onClick: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = ripple(color = NayaTokens.Saffron),
                    onClick = onClick,
                )
                .padding(vertical = 18.dp)
                .testTag(tag),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = title,
                color = NayaTokens.Ink,
                fontSize = 21.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(12.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (meta.isNotBlank()) {
                    Text(
                        text = meta,
                        color = if (metaAccent) NayaTokens.Saffron else NayaTokens.InkMuted,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 14.sp,
                        fontWeight = if (metaAccent) FontWeight.Bold else FontWeight.Normal,
                    )
                }
                Text(
                    text = "→",
                    color = NayaTokens.InkFaint,
                    fontSize = 18.sp,
                )
            }
        }
        HorizontalDivider(color = NayaTokens.Hairline, thickness = 1.dp)
    }
}
