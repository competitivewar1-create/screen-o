package com.example.ui.ssc

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.cloud.CloudSyncUiState
import com.example.data.ssc.SscSubScreen
import com.example.ui.ssc.naya.NayaAiTutorScreen
import com.example.ui.ssc.naya.NayaChapterReaderScreen
import com.example.ui.ssc.naya.NayaCustomQuizScreen
import com.example.ui.ssc.naya.NayaDiag100ExamScreen
import com.example.ui.ssc.naya.NayaDiag100ReportScreen
import com.example.ui.ssc.naya.NayaDiag100SetupScreen
import com.example.ui.ssc.naya.NayaFixesScreen
import com.example.ui.ssc.naya.NayaHomeScreen
import com.example.ui.ssc.naya.NayaQuizScreen
import com.example.ui.ssc.naya.NayaRecallScreen
import com.example.ui.ssc.naya.NayaSearchScreen
import com.example.ui.ssc.naya.NayaSubjectChaptersScreen
import com.example.ui.ssc.naya.NayaTheme
import com.example.ui.ssc.naya.NayaTokens
import com.example.ui.ssc.naya.NayaWeakHubScreen
import com.example.ui.ssc.naya.nayaCleanText
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.viewmodel.SscTutorViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SscTutorHostScreen(
    viewModel: SscTutorViewModel,
    onExitToHome: () -> Unit,
    onOpenPdfViewer: () -> Unit = onExitToHome,
    onOpenSettings: () -> Unit = onExitToHome,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val syncState by viewModel.syncState.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        viewModel.refreshProgressFromStore()
        viewModel.autoSyncIfSignedIn()
    }

    BackHandler {
        if (!viewModel.navigateBack()) {
            onExitToHome()
        }
    }

    NayaTheme {
        // Screen 1 — Saffron Editorial Home
        if (state.currentScreen == SscSubScreen.DASHBOARD) {
            NayaHomeScreen(
                state = state,
                syncState = syncState,
                viewModel = viewModel,
                onOpenPdfViewer = onOpenPdfViewer,
                onOpenSettings = onOpenSettings,
                modifier = modifier,
            )
            return@NayaTheme
        }

        val isEn = state.lang == "en"
        val subj = state.bank?.subjects?.getOrNull(state.selectedSubjectIndex)
        val subjTitle = nayaCleanText(if (isEn && !subj?.nameEn.isNullOrBlank()) subj?.nameEn.orEmpty() else subj?.name.orEmpty())
        val chap = subj?.chapters?.getOrNull(state.selectedChapterIndex)
        val chapTitle = nayaCleanText(if (isEn && !chap?.nameEn.isNullOrBlank()) chap?.nameEn.orEmpty() else chap?.name.orEmpty())

        val topTitle = when (state.currentScreen) {
            SscSubScreen.DASHBOARD -> if (isEn) "Study" else "स्वाध्याय"
            SscSubScreen.SEARCH -> if (isEn) "Search (${state.bank?.allQuestions?.size ?: 11181})" else "खोजें (${state.bank?.allQuestions?.size ?: 11181})"
            SscSubScreen.RECALL -> if (isEn) "Recall Cards" else "याद कार्ड"
            SscSubScreen.WEAK_HUB -> if (isEn) "Weak Questions" else "कमज़ोर प्रश्न"
            SscSubScreen.CUSTOM_QUIZ -> if (isEn) "Custom Test" else "अपना टेस्ट"
            SscSubScreen.SUBJECT_CHAPTERS -> subjTitle.ifBlank { if (isEn) "Chapters" else "अध्याय" }
            SscSubScreen.READ_CHAPTER -> chapTitle.ifBlank { if (isEn) "Study" else "अध्ययन" }
            SscSubScreen.QUIZ -> state.activeQuiz?.title ?: if (isEn) "Quiz" else "प्रश्नोत्तरी"
            SscSubScreen.DIAG_SETUP -> if (isEn) "Mock Test (100 Marks)" else "मॉक परीक्षा (100 अंक)"
            SscSubScreen.DIAG_EXAM -> if (isEn) "Live Mock Test" else "मॉक परीक्षा जारी"
            SscSubScreen.DIAG_REPORT -> if (isEn) "Test Report" else "परीक्षा परिणाम"
            SscSubScreen.FIXES -> if (isEn) "Fix Mistakes" else "गलतियाँ सुधारें"
            SscSubScreen.AI_TUTOR -> if (isEn) "AI Tutor" else "AI गुरु"
        }

        val showBottomBar = state.currentScreen !in setOf(SscSubScreen.DIAG_EXAM, SscSubScreen.QUIZ) &&
            !(state.currentScreen == SscSubScreen.RECALL && state.activeRecall != null)

        val pendingFixes = state.progress.fixPack?.pendingCount ?: 0
        val isSyncing = state.isSyncingNow || syncState is CloudSyncUiState.Syncing
        val langLabel = when (state.lang) {
            "hi" -> "हिं"
            "en" -> "EN"
            else -> "हिं+EN"
        }

        Scaffold(
            modifier = modifier.fillMaxSize(),
            containerColor = NayaTokens.Bg,
            contentWindowInsets = WindowInsets.safeDrawing,
            topBar = {
                Column(modifier = Modifier.background(NayaTokens.Bg)) {
                    TopAppBar(
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = NayaTokens.Bg,
                            navigationIconContentColor = NayaTokens.Ink,
                            titleContentColor = NayaTokens.Ink,
                        ),
                        navigationIcon = {
                            IconButton(
                                onClick = {
                                    if (!viewModel.navigateBack()) onExitToHome()
                                },
                                modifier = Modifier.testTag("ssc_top_back_btn")
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = if (isEn) "Back" else "वापस",
                                    tint = NayaTokens.Ink,
                                )
                            }
                        },
                        title = {
                            Column {
                                Text(
                                    text = topTitle,
                                    color = NayaTokens.Ink,
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                val subtitle = when (syncState) {
                                    is CloudSyncUiState.Syncing -> if (isEn) "Syncing..." else "सिंक हो रहा है..."
                                    is CloudSyncUiState.Success -> if (isEn) "Synced" else "सिंक है"
                                    is CloudSyncUiState.Error -> if (isEn) "Offline" else "ऑफ़लाइन"
                                    CloudSyncUiState.Idle -> if (isEn) {
                                        "${state.overallStats.todayCount} today • ${state.studyStreakDays}d streak"
                                    } else {
                                        "आज ${state.overallStats.todayCount} • ${state.studyStreakDays} दिन लगातार"
                                    }
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(6.dp)
                                            .clip(CircleShape)
                                            .background(
                                                when (syncState) {
                                                    is CloudSyncUiState.Success -> NayaTokens.Sage
                                                    is CloudSyncUiState.Error -> NayaTokens.Danger
                                                    is CloudSyncUiState.Syncing -> NayaTokens.Saffron
                                                    CloudSyncUiState.Idle -> NayaTokens.InkFaint
                                                }
                                            )
                                    )
                                    Text(
                                        text = subtitle,
                                        color = NayaTokens.InkFaint,
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontSize = 11.5.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        },
                        actions = {
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable(onClick = viewModel::toggleLanguage)
                                    .padding(horizontal = 10.dp, vertical = 8.dp)
                                    .testTag("ssc_lang_toggle_btn"),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = langLabel,
                                    color = if (state.lang == "bi") NayaTokens.Saffron else NayaTokens.InkMuted,
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable(enabled = !isSyncing) { viewModel.syncNow(false) }
                                    .padding(horizontal = 10.dp, vertical = 8.dp)
                                    .testTag("ssc_sync_now_btn"),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (isSyncing) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(14.dp),
                                        strokeWidth = 2.dp,
                                        color = NayaTokens.Saffron,
                                    )
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(
                                                when (syncState) {
                                                    is CloudSyncUiState.Success -> NayaTokens.Sage
                                                    is CloudSyncUiState.Error -> NayaTokens.Danger
                                                    else -> NayaTokens.InkFaint
                                                }
                                            )
                                    )
                                }
                            }
                        }
                    )
                    HorizontalDivider(color = NayaTokens.Hairline, thickness = 1.dp)
                }
            },
            bottomBar = {
                if (showBottomBar) {
                    Column(modifier = Modifier.background(NayaTokens.Bg)) {
                        HorizontalDivider(color = NayaTokens.Hairline, thickness = 1.dp)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            NayaNavItem(
                                label = if (isEn) "Home" else "होम",
                                selected = state.currentScreen in setOf(
                                    SscSubScreen.DASHBOARD,
                                    SscSubScreen.SUBJECT_CHAPTERS,
                                    SscSubScreen.READ_CHAPTER,
                                ),
                                badge = null,
                                tag = "ssc_nav_home",
                                onClick = { viewModel.navigateTo(SscSubScreen.DASHBOARD, clearStack = true) },
                            )
                            NayaNavItem(
                                label = if (isEn) "Search" else "खोज",
                                selected = state.currentScreen == SscSubScreen.SEARCH,
                                badge = null,
                                tag = "ssc_nav_search",
                                onClick = { viewModel.navigateTo(SscSubScreen.SEARCH, clearStack = true) },
                            )
                            NayaNavItem(
                                label = if (isEn) "Recall" else "याद",
                                selected = state.currentScreen in setOf(
                                    SscSubScreen.RECALL,
                                    SscSubScreen.CUSTOM_QUIZ,
                                    SscSubScreen.WEAK_HUB,
                                ),
                                badge = state.dueRecallCount.takeIf { it > 0 }?.coerceAtMost(99)?.toString(),
                                tag = "ssc_nav_recall",
                                onClick = { viewModel.navigateTo(SscSubScreen.RECALL, clearStack = true) },
                            )
                            NayaNavItem(
                                label = if (isEn) "Tests" else "टेस्ट",
                                selected = state.currentScreen in setOf(
                                    SscSubScreen.DIAG_SETUP,
                                    SscSubScreen.DIAG_REPORT,
                                    SscSubScreen.FIXES,
                                ),
                                badge = pendingFixes.takeIf { it > 0 }?.coerceAtMost(99)?.toString(),
                                tag = "ssc_nav_tests",
                                onClick = { viewModel.navigateTo(SscSubScreen.DIAG_SETUP, clearStack = true) },
                            )
                            NayaNavItem(
                                label = if (isEn) "AI" else "AI गुरु",
                                selected = state.currentScreen == SscSubScreen.AI_TUTOR,
                                badge = null,
                                tag = "ssc_nav_ai",
                                onClick = { viewModel.navigateTo(SscSubScreen.AI_TUTOR, clearStack = true) },
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(NayaTokens.Bg)
                    .padding(innerPadding),
                contentAlignment = Alignment.TopCenter,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 880.dp)
                ) {
                    AnimatedVisibility(visible = !state.statusBanner.isNullOrBlank()) {
                        Surface(
                            color = NayaTokens.Surface,
                            shape = RoundedCornerShape(6.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 6.dp),
                        ) {
                            Row(
                                modifier = Modifier.padding(start = 14.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = state.statusBanner.orEmpty(),
                                    color = NayaTokens.Ink,
                                    fontSize = 13.5.sp,
                                    modifier = Modifier.weight(1f),
                                )
                                if (state.lastKnownUndoId != null) {
                                    TextButton(onClick = viewModel::undoLastKnown) {
                                        Text(
                                            if (isEn) "UNDO" else "पूर्ववत",
                                            color = NayaTokens.Saffron,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                }
                                IconButton(onClick = viewModel::dismissBanner) {
                                    Icon(
                                        Icons.Default.Close,
                                        contentDescription = "Dismiss",
                                        tint = NayaTokens.InkMuted,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                    }

                    when {
                        state.isLoadingBank -> {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(14.dp),
                                ) {
                                    CircularProgressIndicator(color = NayaTokens.Saffron, strokeWidth = 2.5.dp)
                                    Text(
                                        text = if (isEn) "Loading questions..." else "प्रश्न तैयार हो रहे हैं...",
                                        color = NayaTokens.InkMuted,
                                        fontSize = 16.sp,
                                    )
                                }
                            }
                        }
                        state.bankError != null -> {
                            Box(
                                Modifier
                                    .fillMaxSize()
                                    .padding(24.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(14.dp),
                                ) {
                                    Text(
                                        text = state.bankError.orEmpty(),
                                        color = NayaTokens.Danger,
                                        fontSize = 15.sp,
                                    )
                                    Button(
                                        onClick = viewModel::retryLoad,
                                        shape = RoundedCornerShape(6.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = NayaTokens.Saffron,
                                            contentColor = NayaTokens.SaffronInk,
                                        ),
                                    ) {
                                        Text(if (isEn) "Retry" else "दोबारा कोशिश करें", fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                        else -> {
                            Crossfade(
                                targetState = state.currentScreen,
                                label = "ssc_screen_fade",
                                modifier = Modifier.weight(1f),
                            ) { screen ->
                                when (screen) {
                                    SscSubScreen.DASHBOARD -> NayaHomeScreen(state, syncState, viewModel, onOpenPdfViewer, onOpenSettings)
                                    SscSubScreen.SEARCH -> NayaSearchScreen(state, viewModel)
                                    SscSubScreen.RECALL -> NayaRecallScreen(state, viewModel)
                                    SscSubScreen.WEAK_HUB -> NayaWeakHubScreen(state, viewModel)
                                    SscSubScreen.CUSTOM_QUIZ -> NayaCustomQuizScreen(state, viewModel)
                                    SscSubScreen.SUBJECT_CHAPTERS -> NayaSubjectChaptersScreen(state, viewModel)
                                    SscSubScreen.READ_CHAPTER -> NayaChapterReaderScreen(state, viewModel)
                                    SscSubScreen.QUIZ -> NayaQuizScreen(state, viewModel)
                                    SscSubScreen.DIAG_SETUP -> NayaDiag100SetupScreen(state, viewModel)
                                    SscSubScreen.DIAG_EXAM -> NayaDiag100ExamScreen(state, viewModel)
                                    SscSubScreen.DIAG_REPORT -> NayaDiag100ReportScreen(state, viewModel)
                                    SscSubScreen.FIXES -> NayaFixesScreen(state, viewModel)
                                    SscSubScreen.AI_TUTOR -> NayaAiTutorScreen(state, viewModel)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NayaNavItem(
    label: String,
    selected: Boolean,
    badge: String?,
    tag: String,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(6.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .testTag(tag),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = label,
                color = if (selected) NayaTokens.Saffron else NayaTokens.InkMuted,
                fontSize = 14.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
            )
            if (badge != null) {
                Text(
                    text = badge,
                    color = if (selected) NayaTokens.Saffron else NayaTokens.InkFaint,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
        Box(
            modifier = Modifier
                .size(width = if (selected) 18.dp else 0.dp, height = 2.dp)
                .background(NayaTokens.Saffron)
        )
    }
}
