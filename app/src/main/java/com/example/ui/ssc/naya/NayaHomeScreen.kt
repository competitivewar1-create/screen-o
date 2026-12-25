package com.example.ui.ssc.naya

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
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
 * Multi-theme Home Screen integrating ALL 3 selected design concepts side by side:
 *  - COBALT: Circular goal ring + glowing pill CTA + 2 side-by-side quick tiles
 *  - EMERALD: Soft calm rounded hero card + gold streak badge + horizontal progress bar
 *  - OBSIDIAN: High-contrast AMOLED Swiss layout + oversized bold numeral + hairline 01/02/03 index
 *
 * All 3 support Dark + Light mode + HI/EN/BI toggle and reach every GK + PDF Reader feature.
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
    val activeStyle = NayaTokens.Style
    val isDark = NayaTokens.IsDark
    val controls = LocalNayaControls.current

    val ov = state.overallStats
    val isEn = state.lang == "en"
    val pendingFixes = state.progress.fixPack?.pendingCount ?: 0
    val dueRecall = state.dueRecallCount
    val weakCount = ov.weakCount
    val totalRead = ov.readCount
    val totalQs = ov.totalQuestions.takeIf { it > 0 } ?: 11181
    val dailyGoal = 30
    val dailyDone = ov.todayCount
    val goalFraction = (dailyDone.toFloat() / dailyGoal.toFloat()).coerceIn(0f, 1f)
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
        dailyDone > 0 -> if (isEn) "$dailyDone today • $totalRead read" else "आज $dailyDone प्रश्न हुए • कुल $totalRead पढ़े"
        else -> if (isEn) "One short lesson is waiting for you" else "आज का एक छोटा पाठ आपका इंतज़ार कर रहा है"
    }

    val primaryButtonLabel = when {
        pendingFixes > 0 -> if (isEn) "Fix now" else "अभी सुधारें"
        dueRecall >= 5 -> if (isEn) "Start review" else "दोहराना शुरू करें"
        else -> if (isEn) "Start now" else "अभी शुरू करें"
    }

    val launchPrimary: () -> Unit = {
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
    }

    val langLabel = when (state.lang) {
        "hi" -> "हिं"
        "en" -> "EN"
        else -> "हिं+E"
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
                    text = if (isEn) "Loading questions..." else "प्रश्न तैयार हो रहे हैं",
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
                    text = if (isEn) "Could not load data" else "डेटा खुल नहीं पाया",
                    color = NayaTokens.Ink,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = state.bankError.orEmpty(),
                    color = NayaTokens.InkMuted,
                    fontSize = 15.sp,
                )
                NayaPrimaryButton(
                    text = if (isEn) "Retry" else "दोबारा कोशिश करें",
                    onClick = viewModel::retryLoad,
                )
            }
            return@Box
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
        ) {
            // Top bar: Wordmark + 3-dot live style switcher + Dark/Light + HI/EN + Sync
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = when (activeStyle) {
                            NayaDesignStyle.OBSIDIAN -> "GK · PDF"
                            else -> if (isEn) "STUDY" else "स्वाध्याय"
                        },
                        color = NayaTokens.Ink,
                        fontFamily = if (activeStyle == NayaDesignStyle.OBSIDIAN) JetBrainsMonoFontFamily else null,
                        fontSize = if (activeStyle == NayaDesignStyle.OBSIDIAN) 14.sp else 19.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = if (activeStyle == NayaDesignStyle.OBSIDIAN) 1.5.sp else 0.2.sp,
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        // Live 3-dot theme style switcher (Cobalt / Emerald / Obsidian)
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(NayaTokens.Surface)
                                .border(1.dp, NayaTokens.Hairline, RoundedCornerShape(999.dp))
                                .padding(horizontal = 4.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            NayaDesignStyle.entries.forEach { st ->
                                val selected = st == activeStyle
                                Box(
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .clickable { controls.onSelectStyle(st) }
                                        .testTag("home_style_${st.id}"),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(if (selected) 14.dp else 9.dp)
                                            .clip(CircleShape)
                                            .background(st.swatch)
                                            .border(
                                                width = if (selected) 2.dp else 0.dp,
                                                color = if (selected) NayaTokens.Ink else st.swatch,
                                                shape = CircleShape,
                                            )
                                    )
                                }
                            }
                        }

                        // Dark / Light toggle
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(CircleShape)
                                .clickable { controls.onToggleDark() }
                                .padding(8.dp)
                                .testTag("home_dark_toggle"),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = if (isDark) Icons.Outlined.LightMode else Icons.Outlined.DarkMode,
                                contentDescription = if (isDark) "Light mode" else "Dark mode",
                                tint = NayaTokens.InkMuted,
                                modifier = Modifier.size(19.dp),
                            )
                        }

                        // HI / EN / BI toggle
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = ripple(color = NayaTokens.Saffron),
                                    onClick = viewModel::toggleLanguage,
                                )
                                .padding(horizontal = 8.dp, vertical = 8.dp)
                                .testTag("naya_lang_toggle"),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = langLabel,
                                color = NayaTokens.InkMuted,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }

                        // Cloud sync dot
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(CircleShape)
                                .clickable(enabled = !isSyncing) { viewModel.syncNow(false) }
                                .padding(8.dp)
                                .testTag("naya_sync_btn"),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (isSyncing) {
                                CircularProgressIndicator(
                                    color = NayaTokens.Saffron,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(13.dp),
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .size(9.dp)
                                        .clip(CircleShape)
                                        .background(syncDotColor)
                                )
                            }
                        }
                    }
                }
            }

            // Style-specific HERO section — all 3 concepts genuinely look different!
            item {
                when (activeStyle) {
                    NayaDesignStyle.COBALT -> CobaltHeroSection(
                        isEn = isEn,
                        dailyDone = dailyDone,
                        dailyGoal = dailyGoal,
                        goalFraction = goalFraction,
                        accuracy = ov.accuracy,
                        streakDays = state.studyStreakDays,
                        dueRecall = dueRecall,
                        primaryLabel = primaryButtonLabel,
                        onPrimaryClick = launchPrimary,
                        onOpenRecall = { viewModel.navigateTo(SscSubScreen.RECALL) },
                        onOpenPdf = onOpenPdfViewer,
                    )
                    NayaDesignStyle.EMERALD -> EmeraldHeroSection(
                        isEn = isEn,
                        focusTitle = focusTitle,
                        focusSubtitle = focusSubtitle,
                        dailyDone = dailyDone,
                        dailyGoal = dailyGoal,
                        goalFraction = goalFraction,
                        streakDays = state.studyStreakDays,
                        accuracy = ov.accuracy,
                        primaryLabel = primaryButtonLabel,
                        onPrimaryClick = launchPrimary,
                    )
                    NayaDesignStyle.OBSIDIAN -> ObsidianHeroSection(
                        isEn = isEn,
                        totalRead = totalRead,
                        totalQs = totalQs,
                        dailyDone = dailyDone,
                        dailyGoal = dailyGoal,
                        goalFraction = goalFraction,
                        accuracy = ov.accuracy,
                        streakDays = state.studyStreakDays,
                        focusTitle = focusTitle,
                        primaryLabel = "$primaryButtonLabel →",
                        onPrimaryClick = launchPrimary,
                    )
                }
                Spacer(Modifier.height(26.dp))
            }

            // Unified quick index — EVERY existing GK + PDF Reader feature stays 1 tap away
            item {
                if (activeStyle == NayaDesignStyle.OBSIDIAN) {
                    HorizontalDivider(color = NayaTokens.Hairline, thickness = 1.dp)
                } else {
                    NayaSectionLabel(if (isEn) "All Tools" else "सभी सेक्शन")
                    Spacer(Modifier.height(10.dp))
                }
            }

            val indexNum: (Int) -> String? = { i ->
                if (activeStyle == NayaDesignStyle.OBSIDIAN) String.format("%02d", i) else null
            }

            item {
                HomeFeatureRow(
                    index = indexNum(1),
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
                            .clip(RoundedCornerShape(NayaTokens.CardRadius))
                            .background(NayaTokens.Surface)
                            .border(1.dp, NayaTokens.Hairline, RoundedCornerShape(NayaTokens.CardRadius))
                            .padding(horizontal = 16.dp, vertical = 6.dp)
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
                                    .padding(vertical = 12.dp)
                                    .testTag("naya_subj_${subj.index}"),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = label,
                                    color = NayaTokens.Ink,
                                    fontSize = 16.5.sp,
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
                    HomeFeatureRow(
                        index = indexNum(2),
                        title = if (isEn) "Fix Mistakes" else "गलतियाँ सुधारें",
                        meta = "$pendingFixes",
                        metaAccent = true,
                        tag = "naya_row_fixes",
                        onClick = { viewModel.navigateTo(SscSubScreen.FIXES) },
                    )
                }
            }
            item {
                HomeFeatureRow(
                    index = indexNum(3),
                    title = if (isEn) "Mock Test" else "मॉक परीक्षा",
                    meta = if (state.progress.diagReports.isNotEmpty()) {
                        if (isEn) "${state.progress.diagReports.size} done" else "${state.progress.diagReports.size} दिए"
                    } else if (isEn) "100 marks" else "100 अंक",
                    tag = "naya_row_mock",
                    onClick = { viewModel.navigateTo(SscSubScreen.DIAG_SETUP) },
                )
            }
            item {
                HomeFeatureRow(
                    index = indexNum(4),
                    title = if (isEn) "Recall Cards" else "याद कार्ड",
                    meta = if (dueRecall > 0) {
                        if (isEn) "$dueRecall due" else "$dueRecall बाकी"
                    } else if (isEn) "All clear" else "सब याद",
                    tag = "naya_row_recall",
                    onClick = { viewModel.navigateTo(SscSubScreen.RECALL) },
                )
            }
            item {
                HomeFeatureRow(
                    index = indexNum(5),
                    title = if (isEn) "Weak Questions" else "कमज़ोर प्रश्न",
                    meta = if (weakCount > 0) "$weakCount" else "",
                    tag = "naya_row_weak",
                    onClick = { viewModel.navigateTo(SscSubScreen.WEAK_HUB) },
                )
            }
            item {
                HomeFeatureRow(
                    index = indexNum(6),
                    title = if (isEn) "Custom Test" else "अपना टेस्ट",
                    meta = "",
                    tag = "naya_row_custom",
                    onClick = { viewModel.navigateTo(SscSubScreen.CUSTOM_QUIZ) },
                )
            }
            item {
                HomeFeatureRow(
                    index = indexNum(7),
                    title = if (isEn) "Search" else "खोजें",
                    meta = "$totalQs",
                    tag = "naya_row_search",
                    onClick = { viewModel.navigateTo(SscSubScreen.SEARCH) },
                )
            }
            item {
                HomeFeatureRow(
                    index = indexNum(8),
                    title = if (isEn) "AI Tutor" else "AI गुरु",
                    meta = "",
                    tag = "naya_row_ai",
                    onClick = { viewModel.navigateTo(SscSubScreen.AI_TUTOR) },
                )
            }
            item {
                HomeFeatureRow(
                    index = indexNum(9),
                    title = if (isEn) "PDF Reader" else "PDF पढ़ें",
                    meta = "",
                    metaAccent = true,
                    tag = "naya_row_pdf",
                    onClick = onOpenPdfViewer,
                )
            }
            item {
                HomeFeatureRow(
                    index = indexNum(10),
                    title = if (isEn) "Settings" else "सेटिंग",
                    meta = "",
                    tag = "naya_row_settings",
                    onClick = onOpenSettings,
                )
            }

            if (state.progress.savedAiBank.isNotEmpty()) {
                item {
                    Spacer(Modifier.height(18.dp))
                    Surface(
                        color = NayaTokens.Surface,
                        shape = RoundedCornerShape(NayaTokens.CardRadius),
                        border = BorderStroke(1.dp, NayaTokens.Hairline),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(NayaTokens.CardRadius))
                            .clickable(onClick = viewModel::startSavedAiQuiz)
                            .testTag("naya_saved_ai_row"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = if (isEn) "Saved AI Questions" else "सहेजे गए AI प्रश्न",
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
                }
            }

            item { Spacer(Modifier.height(28.dp)) }
        }
    }
}

@Composable
private fun CobaltHeroSection(
    isEn: Boolean,
    dailyDone: Int,
    dailyGoal: Int,
    goalFraction: Float,
    accuracy: Int,
    streakDays: Int,
    dueRecall: Int,
    primaryLabel: String,
    onPrimaryClick: () -> Unit,
    onOpenRecall: () -> Unit,
    onOpenPdf: () -> Unit,
) {
    val accent = NayaTokens.Saffron
    val track = NayaTokens.Hairline
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier.size(190.dp),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val stroke = 14.dp.toPx()
                drawArc(
                    color = track,
                    startAngle = -90f,
                    sweepAngle = 360f,
                    useCenter = false,
                    style = Stroke(width = stroke, cap = StrokeCap.Round),
                )
                drawArc(
                    color = accent,
                    startAngle = -90f,
                    sweepAngle = (goalFraction.coerceAtLeast(0.03f)) * 360f,
                    useCenter = false,
                    style = Stroke(width = stroke, cap = StrokeCap.Round),
                )
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "$dailyDone / $dailyGoal",
                    color = NayaTokens.Ink,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 30.sp,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = if (isEn) "Today's Goal" else "आज का लक्ष्य",
                    color = NayaTokens.InkMuted,
                    fontSize = 13.5.sp,
                )
            }
        }
        Spacer(Modifier.height(14.dp))
        Text(
            text = if (isEn) "${streakDays}d streak  ·  $accuracy% accurate" else "$streakDays दिन स्ट्रीक  ·  $accuracy% सटीक",
            color = NayaTokens.InkFaint,
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 12.5.sp,
        )
        Spacer(Modifier.height(22.dp))
        NayaPrimaryButton(
            text = primaryLabel,
            onClick = onPrimaryClick,
            tag = "naya_primary_cta",
        )
        Spacer(Modifier.height(14.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = NayaTokens.Surface,
                border = BorderStroke(1.dp, NayaTokens.Hairline),
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(18.dp))
                    .clickable(onClick = onOpenRecall),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = "$dueRecall",
                        color = NayaTokens.Sage,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = if (isEn) "Revision due" else "रिवीजन बाकी",
                        color = NayaTokens.InkMuted,
                        fontSize = 13.sp,
                    )
                }
            }
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = NayaTokens.Surface,
                border = BorderStroke(1.dp, NayaTokens.Hairline),
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(18.dp))
                    .clickable(onClick = onOpenPdf),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = "PDF",
                        color = NayaTokens.Saffron,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = if (isEn) "Open Reader" else "रीडर खोलें",
                        color = NayaTokens.InkMuted,
                        fontSize = 13.sp,
                    )
                }
            }
        }
    }
}

@Composable
private fun EmeraldHeroSection(
    isEn: Boolean,
    focusTitle: String,
    focusSubtitle: String,
    dailyDone: Int,
    dailyGoal: Int,
    goalFraction: Float,
    streakDays: Int,
    accuracy: Int,
    primaryLabel: String,
    onPrimaryClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = NayaTokens.SaffronTint,
        border = BorderStroke(1.dp, NayaTokens.Hairline),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(22.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = NayaTokens.Gold.copy(alpha = 0.16f),
                ) {
                    Text(
                        text = if (isEn) "$streakDays day streak" else "$streakDays दिन लगातार",
                        color = NayaTokens.Gold,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }
                Text(
                    text = "$accuracy%",
                    color = NayaTokens.SaffronSoft,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
            Text(
                text = focusTitle,
                color = NayaTokens.Ink,
                fontSize = 28.sp,
                lineHeight = 35.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = focusSubtitle,
                color = NayaTokens.InkMuted,
                fontSize = 15.sp,
            )
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(NayaTokens.Surface)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(goalFraction.coerceAtLeast(0.03f))
                            .height(10.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(NayaTokens.Saffron)
                    )
                }
                Text(
                    text = if (isEn) "$dailyDone / $dailyGoal done today" else "आज $dailyDone / $dailyGoal प्रश्न पूरे",
                    color = NayaTokens.InkFaint,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 12.sp,
                )
            }
            NayaPrimaryButton(
                text = primaryLabel,
                onClick = onPrimaryClick,
                tag = "naya_primary_cta",
            )
        }
    }
}

@Composable
private fun ObsidianHeroSection(
    isEn: Boolean,
    totalRead: Int,
    totalQs: Int,
    dailyDone: Int,
    dailyGoal: Int,
    goalFraction: Float,
    accuracy: Int,
    streakDays: Int,
    focusTitle: String,
    primaryLabel: String,
    onPrimaryClick: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "$dailyDone",
                color = NayaTokens.Ink,
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 68.sp,
                lineHeight = 68.sp,
                fontWeight = FontWeight.Bold,
            )
            Column(horizontalAlignment = Alignment.End, modifier = Modifier.padding(bottom = 10.dp)) {
                Text(
                    text = "/ $dailyGoal",
                    color = NayaTokens.Saffron,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = if (isEn) "$accuracy% acc · ${streakDays}d" else "$accuracy% · $streakDays दिन",
                    color = NayaTokens.InkMuted,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 12.5.sp,
                )
            }
        }
        Text(
            text = "$focusTitle  ·  $totalRead/$totalQs",
            color = NayaTokens.InkMuted,
            fontSize = 15.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(14.dp))
        NayaProgressHairline(fraction = goalFraction.coerceAtLeast(0.02f), height = 3.dp)
        Spacer(Modifier.height(20.dp))
        Button(
            onClick = onPrimaryClick,
            shape = RoundedCornerShape(8.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = NayaTokens.Saffron,
                contentColor = NayaTokens.SaffronInk,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(58.dp)
                .testTag("naya_primary_cta"),
        ) {
            Text(
                text = primaryLabel,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun HomeFeatureRow(
    index: String?,
    title: String,
    meta: String,
    metaAccent: Boolean = false,
    tag: String,
    onClick: () -> Unit,
) {
    val activeStyle = NayaTokens.Style
    if (activeStyle == NayaDesignStyle.OBSIDIAN) {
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
                    .padding(vertical = 17.dp)
                    .testTag(tag),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                if (index != null) {
                    Text(
                        text = index,
                        color = NayaTokens.InkFaint,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 12.5.sp,
                        modifier = Modifier.width(26.dp),
                    )
                }
                Text(
                    text = title,
                    color = NayaTokens.Ink,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (meta.isNotBlank()) {
                    Text(
                        text = meta,
                        color = if (metaAccent) NayaTokens.Saffron else NayaTokens.InkMuted,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 13.5.sp,
                        fontWeight = if (metaAccent) FontWeight.Bold else FontWeight.Normal,
                    )
                }
                Text("→", color = NayaTokens.InkFaint, fontSize = 17.sp)
            }
            HorizontalDivider(color = NayaTokens.Hairline, thickness = 1.dp)
        }
    } else {
        Surface(
            shape = RoundedCornerShape(NayaTokens.CardRadius.coerceAtLeast(12.dp)),
            color = NayaTokens.Surface,
            border = BorderStroke(1.dp, NayaTokens.Hairline),
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp)
                .clip(RoundedCornerShape(NayaTokens.CardRadius.coerceAtLeast(12.dp)))
                .minimumInteractiveComponentSize()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = ripple(color = NayaTokens.Saffron),
                    onClick = onClick,
                )
                .testTag(tag),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = title,
                    color = NayaTokens.Ink,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(12.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (meta.isNotBlank()) {
                        Text(
                            text = meta,
                            color = if (metaAccent) NayaTokens.Saffron else NayaTokens.InkMuted,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 13.5.sp,
                            fontWeight = if (metaAccent) FontWeight.Bold else FontWeight.Normal,
                        )
                    }
                    Text("→", color = NayaTokens.InkFaint, fontSize = 17.sp)
                }
            }
        }
    }
}
