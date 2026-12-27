package com.example.ui.cgl

import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.FactCheck
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.cgl.CglRepository
import com.example.ui.safar.SafarHostScreen
import com.example.ui.safar.SafarRoute
import com.example.ui.ssc.naya.NayaPalette
import com.example.viewmodel.SscTutorViewModel

private enum class CglTab(val label: String, val icon: ImageVector) {
    HOME("Home", Icons.Rounded.Home),
    PLANNER("Planner", Icons.Rounded.CalendarMonth),
    PRACTICE("Practice", Icons.Rounded.MenuBook),
    TESTS("Tests", Icons.Rounded.FactCheck),
    PROFILE("Profile", Icons.Rounded.Person),
}

private sealed interface CglSubRoute {
    data object None : CglSubRoute
    data object Analytics : CglSubRoute
    data object Timer : CglSubRoute
    data object Vocab : CglSubRoute
    data object Backlog : CglSubRoute
    data object Achievements : CglSubRoute
    data object Settings : CglSubRoute
    data object ThemeStudio : CglSubRoute
    data class SafarStudio(val initialRoute: SafarRoute) : CglSubRoute
}

@Composable
fun CglMainShellScreen(
    sscViewModel: SscTutorViewModel,
    githubRepoSlug: String,
    onOpenPdfLibrary: () -> Unit,
    onOpenCloudSyncSettings: () -> Unit,
) {
    val context = LocalContext.current
    val repo = remember(context) { CglRepository.getInstance(context) }
    val cglState by repo.state.collectAsStateWithLifecycle()
    val sscState by sscViewModel.uiState.collectAsStateWithLifecycle()
    val lastCloudSyncAt by sscViewModel.lastCloudSyncAt.collectAsStateWithLifecycle()

    var currentTab by remember { mutableStateOf(CglTab.HOME) }
    var subRoute by remember { mutableStateOf<CglSubRoute>(CglSubRoute.None) }

    val streakDays = remember(cglState.tasks, cglState.focusSessions, cglState.mockAnalyses) {
        repo.computeStudyStreakDays(cglState)
    }
    val achievements = remember(cglState) {
        repo.computeAchievements(cglState)
    }

    // Android Back Button handling across sub-routes & bottom tabs
    BackHandler(enabled = subRoute != CglSubRoute.None || currentTab != CglTab.HOME) {
        if (subRoute != CglSubRoute.None) {
            subRoute = CglSubRoute.None
        } else {
            currentTab = CglTab.HOME
        }
    }

    val activeCglPalette = remember(
        cglState.settings.themePresetId,
        cglState.settings.isDarkTheme,
        cglState.settings.customAccentHex,
    ) {
        resolveCglPalette(
            presetId = cglState.settings.themePresetId,
            darkTheme = cglState.settings.isDarkTheme,
            customAccentHex = cglState.settings.customAccentHex,
        )
    }
    val activeNayaPalette = remember(activeCglPalette) {
        NayaPalette(
            bg = activeCglPalette.bg,
            surface = activeCglPalette.surface,
            surfacePressed = activeCglPalette.surfaceElevated,
            hairline = activeCglPalette.border,
            ink = activeCglPalette.text,
            inkMuted = activeCglPalette.textMuted,
            inkFaint = activeCglPalette.textDim,
            accent = activeCglPalette.primary,
            accentInk = activeCglPalette.onPrimary,
            accentTint = activeCglPalette.primary.copy(alpha = if (activeCglPalette.isDark) 0.18f else 0.12f),
            accentSoft = activeCglPalette.primary.copy(alpha = if (activeCglPalette.isDark) 0.30f else 0.22f),
            sage = activeCglPalette.success,
            sageTint = activeCglPalette.success.copy(alpha = 0.16f),
            sageSoft = activeCglPalette.success.copy(alpha = 0.30f),
            danger = activeCglPalette.danger,
            dangerTint = activeCglPalette.danger.copy(alpha = 0.18f),
            dangerSoft = activeCglPalette.danger.copy(alpha = 0.34f),
            gold = activeCglPalette.warning,
            cardRadius = 24.dp,
            buttonRadius = 28.dp,
            optionRadius = 22.dp,
            isDark = activeCglPalette.isDark,
        )
    }

    CglTheme(
        darkTheme = cglState.settings.isDarkTheme,
        presetId = cglState.settings.themePresetId,
        customAccentHex = cglState.settings.customAccentHex,
    ) {
        when (val sr = subRoute) {
            is CglSubRoute.SafarStudio -> {
                SafarHostScreen(
                    viewModel = sscViewModel,
                    githubRepoSlug = githubRepoSlug,
                    initialRoute = sr.initialRoute,
                    overridePalette = activeNayaPalette,
                    onExitToShell = { subRoute = CglSubRoute.None },
                    onOpenPdfLibrary = onOpenPdfLibrary,
                    onOpenSettings = onOpenCloudSyncSettings,
                )
            }

            CglSubRoute.Analytics -> CglAnalyticsScreen(
                state = cglState,
                sscState = sscState,
                onPracticeQids = { title, qids ->
                    if (sscViewModel.startQidsQuiz(title, qids)) {
                        subRoute = CglSubRoute.SafarStudio(SafarRoute.QUIZ)
                    }
                },
                onPracticeChapter = { title, si, gi ->
                    if (sscViewModel.startSmartPracticeSession(title, "chapter", si, gi, "", "", 25, 0)) {
                        subRoute = CglSubRoute.SafarStudio(SafarRoute.QUIZ)
                    }
                },
                onBack = { subRoute = CglSubRoute.None },
            )

            CglSubRoute.Timer -> CglFocusTimerScreen(
                state = cglState,
                onUpdateActiveTimer = repo::updateActiveTimer,
                onSaveSession = repo::saveFocusSession,
                onBack = { subRoute = CglSubRoute.None },
            )

            CglSubRoute.Vocab -> CglVocabRevisionScreen(
                state = cglState,
                sscState = sscState,
                onPracticeQids = { title, qids ->
                    if (sscViewModel.startQidsQuiz(title, qids)) {
                        subRoute = CglSubRoute.SafarStudio(SafarRoute.QUIZ)
                    }
                },
                onRecallQids = { title, qids ->
                    if (sscViewModel.startQidsRecall(title, qids)) {
                        subRoute = CglSubRoute.SafarStudio(SafarRoute.RECALL)
                    }
                },
                onAddOrUpdateVocab = repo::addOrUpdateVocab,
                onDeleteVocab = repo::deleteVocab,
                onToggleDifficult = repo::toggleVocabDifficult,
                onReviewVocab = repo::reviewVocab,
                onBack = { subRoute = CglSubRoute.None },
            )

            CglSubRoute.Backlog -> CglBacklogScreen(
                state = cglState,
                onRescheduleTask = repo::rescheduleTask,
                onToggleTaskDone = repo::toggleTaskDone,
                onAutoDistributeBacklog = repo::autoDistributeBacklog,
                onBack = { subRoute = CglSubRoute.None },
            )

            CglSubRoute.Achievements -> CglAchievementsScreen(
                state = cglState,
                streakDays = streakDays,
                achievements = achievements,
                onBack = { subRoute = CglSubRoute.None },
            )

            CglSubRoute.Settings -> CglSettingsScreen(
                settings = cglState.settings,
                onUpdateSettings = repo::updateSettings,
                onOpenThemeStudio = { subRoute = CglSubRoute.ThemeStudio },
                onExportBackup = repo::exportBackupJson,
                onImportBackup = repo::importBackupJson,
                onBack = { subRoute = CglSubRoute.None },
            )

            CglSubRoute.ThemeStudio -> CglThemeStudioScreen(
                settings = cglState.settings,
                onUpdateSettings = repo::updateSettings,
                onBack = { subRoute = CglSubRoute.None },
            )

            CglSubRoute.None -> {
                val p = CglColors.current
                Scaffold(
                    containerColor = p.bg,
                    contentWindowInsets = WindowInsets(0, 0, 0, 0),
                    bottomBar = {
                        NavigationBar(
                            containerColor = p.surface,
                            contentColor = p.text,
                            tonalElevation = 0.dp,
                            windowInsets = WindowInsets.navigationBars,
                        ) {
                            CglTab.entries.forEach { tab ->
                                val selected = tab == currentTab
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { currentTab = tab },
                                    icon = { Icon(tab.icon, contentDescription = tab.label) },
                                    label = {
                                        Text(
                                            text = tab.label,
                                            fontSize = 11.sp,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                            maxLines = 1,
                                        )
                                    },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = Color.White,
                                        selectedTextColor = p.primary,
                                        indicatorColor = p.primary,
                                        unselectedIconColor = p.textMuted,
                                        unselectedTextColor = p.textMuted,
                                    ),
                                    modifier = Modifier.testTag("cgl_nav_${tab.name.lowercase()}"),
                                )
                            }
                        }
                    },
                ) { innerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(p.bg)
                            .padding(bottom = innerPadding.calculateBottomPadding()),
                    ) {
                        Crossfade(targetState = currentTab, label = "cgl_tab_transition") { tab ->
                            when (tab) {
                                CglTab.HOME -> CglHomeDashboardScreen(
                                    state = cglState,
                                    sscState = sscState,
                                    streakDays = streakDays,
                                    onToggleTheme = repo::toggleDarkTheme,
                                    onToggleTaskDone = repo::toggleTaskDone,
                                    onOpenTimer = { subRoute = CglSubRoute.Timer },
                                    onOpenPlanner = { currentTab = CglTab.PLANNER },
                                    onOpenBacklog = { subRoute = CglSubRoute.Backlog },
                                    onOpenVocab = { subRoute = CglSubRoute.Vocab },
                                    onOpenAnalytics = { subRoute = CglSubRoute.Analytics },
                                    onOpenMockTests = { currentTab = CglTab.TESTS },
                                    onOpenSafarQuiz = { subRoute = CglSubRoute.SafarStudio(SafarRoute.HOME) },
                                    onOpenMindMap = { subRoute = CglSubRoute.SafarStudio(SafarRoute.MIND_MAP) },
                                    onOpenAiTutor = { subRoute = CglSubRoute.SafarStudio(SafarRoute.AI_TUTOR) },
                                    onOpenSearch = { subRoute = CglSubRoute.SafarStudio(SafarRoute.SEARCH) },
                                )

                                CglTab.PLANNER -> CglPlannerScreen(
                                    state = cglState,
                                    onToggleTaskDone = repo::toggleTaskDone,
                                    onRescheduleTask = repo::rescheduleTask,
                                    onDeleteTask = repo::deleteTask,
                                    onAddTask = repo::addCustomTask,
                                    onGeneratePlan = { days -> repo.generateStudyPlan(daysAhead = days, replaceFuturePending = true) },
                                    onUpdateSettings = repo::updateSettings,
                                    onOpenBacklog = { subRoute = CglSubRoute.Backlog },
                                )

                                CglTab.PRACTICE -> CglPracticeScreen(
                                    state = cglState,
                                    sscState = sscState,
                                    onAddOrUpdateChapter = repo::addOrUpdateChapter,
                                    onToggleChapterDone = repo::toggleChapterCompleted,
                                    onDeleteChapter = repo::deleteChapter,
                                    onStartSmartPractice = { title, mode, si, gi, topic, diff, limit, timedMin ->
                                        if (sscViewModel.startSmartPracticeSession(title, mode, si, gi, topic, diff, limit, timedMin)) {
                                            subRoute = CglSubRoute.SafarStudio(
                                                if (timedMin > 0) SafarRoute.MOCK_EXAM else SafarRoute.QUIZ
                                            )
                                        }
                                    },
                                    onStartChapterRecall = { si, gi ->
                                        sscViewModel.startChapterRecall(si, gi)
                                        subRoute = CglSubRoute.SafarStudio(SafarRoute.RECALL)
                                    },
                                    onOpenSafarQuiz = { subRoute = CglSubRoute.SafarStudio(SafarRoute.HOME) },
                                    onOpenMindMap = { subRoute = CglSubRoute.SafarStudio(SafarRoute.MIND_MAP) },
                                    onOpenAiTutor = { subRoute = CglSubRoute.SafarStudio(SafarRoute.AI_TUTOR) },
                                    onOpenAuditHub = { subRoute = CglSubRoute.SafarStudio(SafarRoute.AUDIT) },
                                    onOpenPdfLibrary = onOpenPdfLibrary,
                                    onOpenVocab = { subRoute = CglSubRoute.Vocab },
                                    onOpenAnalytics = { subRoute = CglSubRoute.Analytics },
                                    onOpenSearch = { subRoute = CglSubRoute.SafarStudio(SafarRoute.SEARCH) },
                                    onOpenCustomQuiz = { subRoute = CglSubRoute.SafarStudio(SafarRoute.CUSTOM_QUIZ) },
                                    onOpenWeakHub = { subRoute = CglSubRoute.SafarStudio(SafarRoute.WEAK_HUB) },
                                    onOpenRevisionNotes = { subRoute = CglSubRoute.SafarStudio(SafarRoute.REVISION_NOTES) },
                                )

                                CglTab.TESTS -> {
                                    val wrongCount = remember(sscState.bank, sscState.progress) {
                                        com.example.data.cgl.NtpcWeaknessAnalyzer.analyze(sscState.bank, sscState.progress).wrongQids.size
                                    }
                                    CglTestsScreen(
                                        state = cglState,
                                        inAppMockReports = sscState.progress.diagReports,
                                        wrongBankCount = wrongCount,
                                        onLaunchInAppMock = { subRoute = CglSubRoute.SafarStudio(SafarRoute.MOCK_SETUP) },
                                        onLaunchCbtMock = { tier ->
                                            if (sscViewModel.startCbtMock(tier)) {
                                                subRoute = CglSubRoute.SafarStudio(SafarRoute.MOCK_EXAM)
                                            }
                                        },
                                        onOpenDiagReport = { reportId ->
                                            sscViewModel.openDiagReport(reportId)
                                            subRoute = CglSubRoute.SafarStudio(SafarRoute.MOCK_REPORT)
                                        },
                                        onPracticeWrongQids = {
                                            val wIds = com.example.data.cgl.NtpcWeaknessAnalyzer.analyze(sscState.bank, sscState.progress).wrongQids
                                            if (sscViewModel.startQidsQuiz("Wrong Qs Rescue", wIds)) {
                                                subRoute = CglSubRoute.SafarStudio(SafarRoute.QUIZ)
                                            }
                                        },
                                        onOpenFixes = { subRoute = CglSubRoute.SafarStudio(SafarRoute.FIXES) },
                                        onAddMockAnalysis = repo::addMockAnalysis,
                                        onDeleteMockAnalysis = repo::deleteMockAnalysis,
                                        onImportMockRaw = repo::importMockFromRawText,
                                        onAddMistake = repo::addMistake,
                                        onUpdateMistakeCategory = repo::updateMistakeCategory,
                                        onToggleMistakeResolved = repo::toggleMistakeResolved,
                                        onDeleteMistake = repo::deleteMistake,
                                    )
                                }

                                CglTab.PROFILE -> CglProfileScreen(
                                    state = cglState,
                                    streakDays = streakDays,
                                    lastCloudSyncAt = lastCloudSyncAt,
                                    onOpenAnalytics = { subRoute = CglSubRoute.Analytics },
                                    onOpenTimer = { subRoute = CglSubRoute.Timer },
                                    onOpenVocab = { subRoute = CglSubRoute.Vocab },
                                    onOpenBacklog = { subRoute = CglSubRoute.Backlog },
                                    onOpenAchievements = { subRoute = CglSubRoute.Achievements },
                                    onOpenSettings = { subRoute = CglSubRoute.Settings },
                                    onOpenThemeStudio = { subRoute = CglSubRoute.ThemeStudio },
                                    onOpenSearch = { subRoute = CglSubRoute.SafarStudio(SafarRoute.SEARCH) },
                                    onOpenSavedMistakes = { subRoute = CglSubRoute.SafarStudio(SafarRoute.SAVED_MISTAKES) },
                                    onOpenMoreHub = { subRoute = CglSubRoute.SafarStudio(SafarRoute.MORE) },
                                    onOpenPdfLibrary = onOpenPdfLibrary,
                                    onOpenCloudSyncSettings = onOpenCloudSyncSettings,
                                    onToggleTheme = repo::toggleDarkTheme,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
