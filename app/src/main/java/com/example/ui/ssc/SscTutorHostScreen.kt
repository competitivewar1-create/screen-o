package com.example.ui.ssc

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.foundation.clickable
import androidx.compose.foundation.BorderStroke
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.cloud.CloudSyncUiState
import com.example.data.ssc.SscSubScreen
import com.example.ui.theme.StudioSage
import com.example.ui.theme.TerracottaSecondary
import com.example.viewmodel.SscTutorViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SscTutorHostScreen(
    viewModel: SscTutorViewModel,
    onExitToHome: () -> Unit,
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

    val topTitle = when (state.currentScreen) {
        SscSubScreen.DASHBOARD -> "Atelier GK Studio"
        SscSubScreen.SEARCH -> "Global Search (${state.bank?.allQuestions?.size ?: 11181})"
        SscSubScreen.RECALL -> "Spaced Recall"
        SscSubScreen.WEAK_HUB -> "Weak Zone & Triage"
        SscSubScreen.CUSTOM_QUIZ -> "Custom Quiz Builder"
        SscSubScreen.SUBJECT_CHAPTERS -> state.bank?.subjects?.getOrNull(state.selectedSubjectIndex)?.name ?: "Chapters"
        SscSubScreen.READ_CHAPTER -> state.bank?.subjects?.getOrNull(state.selectedSubjectIndex)
            ?.chapters?.getOrNull(state.selectedChapterIndex)?.name ?: "Study Studio"
        SscSubScreen.QUIZ -> state.activeQuiz?.title ?: "Quiz"
        SscSubScreen.DIAG_SETUP -> "100-Marks Full Test"
        SscSubScreen.DIAG_EXAM -> "Live Mock Exam"
        SscSubScreen.DIAG_REPORT -> "Score & AI Report"
        SscSubScreen.FIXES -> "Latest Test Fixes"
        SscSubScreen.AI_TUTOR -> "AI GK Tutor"
    }

    val showBottomBar = state.currentScreen !in setOf(SscSubScreen.DIAG_EXAM, SscSubScreen.QUIZ) &&
        !(state.currentScreen == SscSubScreen.RECALL && state.activeRecall != null)

    val pendingFixes = state.progress.fixPack?.pendingCount ?: 0

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            Column {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                    ),
                    navigationIcon = {
                        IconButton(
                            onClick = {
                                if (!viewModel.navigateBack()) onExitToHome()
                            },
                            modifier = Modifier.testTag("ssc_top_back_btn")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                        }
                    },
                    title = {
                        Column {
                            Text(
                                text = topTitle,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val subtitle = when (syncState) {
                                is CloudSyncUiState.Syncing -> "Cloud syncing..."
                                is CloudSyncUiState.Success -> "Synced with Web & HTML"
                                is CloudSyncUiState.Error -> "Offline / Sign in to sync"
                                CloudSyncUiState.Idle -> "${state.overallStats.todayCount} today • 🔥 ${state.studyStreakDays}d streak"
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(
                                            when (syncState) {
                                                is CloudSyncUiState.Success -> StudioSage
                                                is CloudSyncUiState.Error -> TerracottaSecondary
                                                is CloudSyncUiState.Syncing -> MaterialTheme.colorScheme.primary
                                                CloudSyncUiState.Idle -> MaterialTheme.colorScheme.outline
                                            }
                                        )
                                )
                                Text(
                                    text = subtitle,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    },
                    actions = {
                        Surface(
                            onClick = viewModel::toggleLanguage,
                            shape = CircleShape,
                            color = if (state.lang == "bi") MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(
                                1.dp,
                                if (state.lang == "bi") MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                                else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
                            ),
                            modifier = Modifier
                                .padding(end = 2.dp)
                                .testTag("ssc_lang_toggle_btn")
                        ) {
                            Box(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = when (state.lang) {
                                        "bi" -> "HI+EN"
                                        "hi" -> "हिंदी"
                                        else -> "EN"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (state.lang == "bi") MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                        IconButton(
                            onClick = { viewModel.syncNow(false) },
                            enabled = !state.isSyncingNow && syncState !is CloudSyncUiState.Syncing,
                            modifier = Modifier.testTag("ssc_sync_now_btn")
                        ) {
                            when {
                                state.isSyncingNow || syncState is CloudSyncUiState.Syncing ->
                                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                syncState is CloudSyncUiState.Success ->
                                    Icon(Icons.Default.CloudDone, contentDescription = "Synced", tint = StudioSage)
                                syncState is CloudSyncUiState.Error ->
                                    Icon(Icons.Default.CloudOff, contentDescription = "Sync error", tint = TerracottaSecondary)
                                else ->
                                    Icon(Icons.Default.CloudSync, contentDescription = "Sync now")
                            }
                        }
                    }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.16f), thickness = 1.dp)
            }
        },
        bottomBar = {
            if (showBottomBar) {
                Column {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.16f), thickness = 1.dp)
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 6.dp
                    ) {
                    NavigationBarItem(
                        selected = state.currentScreen in setOf(SscSubScreen.DASHBOARD, SscSubScreen.SUBJECT_CHAPTERS, SscSubScreen.READ_CHAPTER),
                        onClick = { viewModel.navigateTo(SscSubScreen.DASHBOARD, clearStack = true) },
                        icon = { Icon(Icons.Default.Home, contentDescription = "Home") },
                        label = { Text("Home", maxLines = 1) },
                        modifier = Modifier.testTag("ssc_nav_home")
                    )
                    NavigationBarItem(
                        selected = state.currentScreen == SscSubScreen.SEARCH,
                        onClick = { viewModel.navigateTo(SscSubScreen.SEARCH, clearStack = true) },
                        icon = { Icon(Icons.Default.Search, contentDescription = "Search") },
                        label = { Text("Search", maxLines = 1) },
                        modifier = Modifier.testTag("ssc_nav_search")
                    )
                    NavigationBarItem(
                        selected = state.currentScreen in setOf(SscSubScreen.RECALL, SscSubScreen.CUSTOM_QUIZ, SscSubScreen.WEAK_HUB),
                        onClick = { viewModel.navigateTo(SscSubScreen.RECALL, clearStack = true) },
                        icon = {
                            BadgedBox(
                                badge = {
                                    if (state.dueRecallCount > 0) {
                                        Badge { Text(state.dueRecallCount.coerceAtMost(99).toString()) }
                                    }
                                }
                            ) {
                                Icon(Icons.Default.Psychology, contentDescription = "Recall")
                            }
                        },
                        label = { Text("Recall", maxLines = 1) },
                        modifier = Modifier.testTag("ssc_nav_recall")
                    )
                    NavigationBarItem(
                        selected = state.currentScreen in setOf(SscSubScreen.DIAG_SETUP, SscSubScreen.DIAG_REPORT, SscSubScreen.FIXES),
                        onClick = { viewModel.navigateTo(SscSubScreen.DIAG_SETUP, clearStack = true) },
                        icon = {
                            BadgedBox(
                                badge = {
                                    if (pendingFixes > 0) {
                                        Badge(containerColor = TerracottaSecondary) {
                                            Text(pendingFixes.coerceAtMost(99).toString())
                                        }
                                    }
                                }
                            ) {
                                Icon(Icons.Default.EmojiEvents, contentDescription = "Tests")
                            }
                        },
                        label = { Text("Tests", maxLines = 1) },
                        modifier = Modifier.testTag("ssc_nav_tests")
                    )
                    NavigationBarItem(
                        selected = state.currentScreen == SscSubScreen.AI_TUTOR,
                        onClick = { viewModel.navigateTo(SscSubScreen.AI_TUTOR, clearStack = true) },
                        icon = { Icon(Icons.Default.AutoAwesome, contentDescription = "AI Tutor") },
                        label = { Text("AI Tutor", maxLines = 1) },
                        modifier = Modifier.testTag("ssc_nav_ai")
                    )
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 880.dp)
            ) {
                AnimatedVisibility(visible = state.isPreparingQuiz || !state.statusBanner.isNullOrBlank()) {
                    Surface(
                        color = if (state.isPreparingQuiz) MaterialTheme.colorScheme.secondaryContainer
                        else MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 6.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            if (state.isPreparingQuiz) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                Spacer(Modifier.width(8.dp))
                            }
                            Text(
                                text = if (state.isPreparingQuiz) "Preparing quiz..." else state.statusBanner.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = if (state.isPreparingQuiz) MaterialTheme.colorScheme.onSecondaryContainer
                                else MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.weight(1f)
                            )
                            if (!state.isPreparingQuiz && state.lastKnownUndoId != null) {
                                TextButton(onClick = viewModel::undoLastKnown) {
                                    Text("UNDO", fontWeight = FontWeight.ExtraBold)
                                }
                            }
                            if (!state.isPreparingQuiz) {
                                IconButton(onClick = viewModel::dismissBanner) {
                                    Icon(Icons.Default.Close, contentDescription = "Dismiss", modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }

                when {
                    state.isLoadingBank -> {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                CircularProgressIndicator()
                                Text(
                                    text = "Loading 11,181 SSC + CA + Computer questions...",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                    state.bankError != null -> {
                        Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Text(
                                    text = state.bankError.orEmpty(),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.error
                                )
                                Button(onClick = viewModel::retryLoad) {
                                    Text("Retry")
                                }
                            }
                        }
                    }
                    else -> {
                        Crossfade(
                            targetState = state.currentScreen,
                            label = "ssc_screen_fade",
                            modifier = Modifier.weight(1f)
                        ) { screen ->
                            when (screen) {
                                SscSubScreen.DASHBOARD -> SscDashboardScreen(state, viewModel)
                                SscSubScreen.SEARCH -> SscSearchScreen(state, viewModel)
                                SscSubScreen.RECALL -> SscRecallScreen(state, viewModel)
                                SscSubScreen.WEAK_HUB -> SscWeakHubScreen(state, viewModel)
                                SscSubScreen.CUSTOM_QUIZ -> SscCustomQuizScreen(state, viewModel)
                                SscSubScreen.SUBJECT_CHAPTERS -> SscSubjectChaptersScreen(state, viewModel)
                                SscSubScreen.READ_CHAPTER -> SscChapterReaderScreen(state, viewModel)
                                SscSubScreen.QUIZ -> SscQuizScreen(state, viewModel)
                                SscSubScreen.DIAG_SETUP -> SscDiag100SetupScreen(state, viewModel)
                                SscSubScreen.DIAG_EXAM -> SscDiag100ExamScreen(state, viewModel)
                                SscSubScreen.DIAG_REPORT -> SscDiag100ReportScreen(state, viewModel)
                                SscSubScreen.FIXES -> SscFixesScreen(state, viewModel)
                                SscSubScreen.AI_TUTOR -> SscAiTutorScreen(state, viewModel)
                            }
                        }
                    }
                }
            }
        }
    }
}
