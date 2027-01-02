package com.example.ui.safar

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.ssc.SscQuestion
import com.example.data.ssc.SscSubScreen
import com.example.ui.ssc.naya.LocalNayaPalette
import com.example.ui.ssc.naya.NayaAiTutorScreen
import com.example.ui.ssc.naya.NayaDiag100ExamScreen
import com.example.ui.ssc.naya.NayaDiag100ReportScreen
import com.example.ui.ssc.naya.NayaFixesScreen
import com.example.ui.ssc.naya.NayaPalette
import com.example.ui.ssc.naya.NayaWeakHubScreen
import com.example.viewmodel.SscTutorViewModel
import kotlin.math.roundToInt

private fun buildSafarNayaPalette(p: SafarPalette) = NayaPalette(
    bg = p.bg,
    surface = p.card,
    surfacePressed = p.pill,
    hairline = p.border,
    ink = p.ink,
    inkMuted = p.muted,
    inkFaint = p.muted.copy(alpha = 0.72f),
    accent = p.accent,
    accentInk = p.accentInk,
    accentTint = p.selBg,
    accentSoft = p.accent,
    sage = p.mint,
    sageTint = p.okDark,
    sageSoft = p.okOutline,
    danger = p.badOutline,
    dangerTint = p.badDark,
    dangerSoft = p.badOutline,
    gold = p.gold,
    cardRadius = 16.dp,
    buttonRadius = 14.dp,
    optionRadius = 14.dp,
    isDark = p.isDark,
)

/**
 * Clean, distraction-free Mera Safar shell:
 *   - Phone (< 900.dp): Top bar + active tab + Bottom nav bar
 *   - Laptop/Tablet (>= 900.dp): Left side rail + Top bar + active tab
 *   - 5 calm tabs: आज (Home), सीखें (Seekhein), PYQ, रिवीज़न (Revision), टेस्ट (Test)
 *   - Zero popup overlays, zero clutter, single accent color, bilingual by default.
 */
@Composable
fun SafarHostScreen(
    viewModel: SscTutorViewModel,
    githubRepoSlug: String = "",
    initialRoute: SafarRoute = SafarRoute.HOME,
    overridePalette: NayaPalette? = null,
    onExitToShell: (() -> Unit)? = null,
    onOpenPdfLibrary: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val context = LocalContext.current
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val uiPrefs = remember(context) {
        context.applicationContext.getSharedPreferences("safar_ui_prefs", Context.MODE_PRIVATE)
    }

    var themeMode by remember {
        val saved = uiPrefs.getString("ms_theme", "light")
        mutableStateOf(SafarThemeMode.fromKey(saved))
    }
    var accentPreset by remember {
        val savedAcc = uiPrefs.getString("ms_accent", "default")
        mutableStateOf(SafarAccentPreset.fromKey(savedAcc))
    }
    var showCustomizer by remember { mutableStateOf(false) }
    var zoom by remember { mutableFloatStateOf(uiPrefs.getFloat("zoom", 1.08f).coerceIn(0.85f, 1.55f)) }
    var quizCount by remember { mutableIntStateOf(uiPrefs.getInt("quiz_count", 25).coerceIn(0, 2000)) }
    var examDateIso by remember { mutableStateOf(uiPrefs.getString("safar_exam_date_iso", "") ?: "") }
    LaunchedEffect(state.progress.safarExamDate) {
        val synced = state.progress.safarExamDate
        if (synced.isNotBlank() && synced != examDateIso) {
            examDateIso = synced
            uiPrefs.edit().putString("safar_exam_date_iso", synced).apply()
        }
    }

    remember(themeMode, accentPreset) {
        SafarColors.applyTheme(themeMode, accentPreset)
        true
    }

    fun updateZoom(next: Float) {
        val clamped = next.coerceIn(0.85f, 1.55f)
        zoom = clamped
        uiPrefs.edit().putFloat("zoom", clamped).apply()
    }

    fun updateQuizCount(next: Int) {
        val clamped = if (next <= 0) 0 else next.coerceIn(1, 2000)
        quizCount = clamped
        uiPrefs.edit().putInt("quiz_count", clamped).apply()
    }

    var activeTab by remember { mutableStateOf(SafarMainTab.HOME) }
    var route by remember(initialRoute) { mutableStateOf(initialRoute) }
    var routeStack by remember { mutableStateOf(emptyList<SafarRoute>()) }
    var chapterReadSubjectIndex by remember { mutableIntStateOf(-1) }
    var chapterReadChapterIndex by remember { mutableIntStateOf(-1) }
    var learnStatusFilter by remember { mutableStateOf(SafarQuestionStatusFilter.ALL) }
    var chapterReadStatusFilter by remember { mutableStateOf(SafarQuestionStatusFilter.ALL) }
    var chapterReadLevelQuestions by remember { mutableStateOf<List<SscQuestion>?>(null) }
    var chapterReadLevelTitle by remember { mutableStateOf<String?>(null) }
    var revisionInitialTab by remember { mutableIntStateOf(0) }
    var lastQuizReplay by remember { mutableStateOf<Pair<String, List<SscQuestion>>?>(null) }
    var lastQuizSourceLevelId by remember { mutableStateOf<String?>(null) }
    var lastQuizSourceWorldId by remember { mutableStateOf<String?>(null) }

    fun setTheme(mode: SafarThemeMode) {
        themeMode = mode
        SafarColors.applyTheme(mode, accentPreset)
        uiPrefs.edit().putString("ms_theme", mode.key).apply()
    }

    fun setAccent(preset: SafarAccentPreset) {
        accentPreset = preset
        SafarColors.applyTheme(themeMode, preset)
        uiPrefs.edit().putString("ms_accent", preset.key).apply()
    }

    fun openCustomizer() { showCustomizer = true }

    LaunchedEffect(Unit) {
        viewModel.autoSyncIfSignedIn(force = false)
    }

    fun pushRoute(target: SafarRoute) {
        if (target == SafarRoute.HOME) {
            route = SafarRoute.HOME
            routeStack = emptyList()
            return
        }
        if (route != target) {
            routeStack = routeStack + route
            route = target
        }
    }

    fun popRoute(): Boolean {
        val current = route
        if (current == SafarRoute.MOCK_EXAM) {
            viewModel.navigateBack()
        }
        if (current == SafarRoute.HOME && activeTab != SafarMainTab.HOME) {
            activeTab = SafarMainTab.HOME
            return true
        }
        if (routeStack.isEmpty()) {
            if (onExitToShell != null) {
                onExitToShell()
                return true
            }
            if (current != SafarRoute.HOME) {
                route = SafarRoute.HOME
                if (current == SafarRoute.MOCK_REPORT || current == SafarRoute.FIXES || current == SafarRoute.MOCK_EXAM) {
                    viewModel.navigateTo(SscSubScreen.DASHBOARD, clearStack = true)
                }
                return true
            }
            return false
        }
        val prev = routeStack.last()
        routeStack = routeStack.dropLast(1)
        route = prev
        if (prev == SafarRoute.HOME && (current == SafarRoute.MOCK_REPORT || current == SafarRoute.FIXES || current == SafarRoute.MOCK_EXAM)) {
            viewModel.navigateTo(SscSubScreen.DASHBOARD, clearStack = true)
        }
        return true
    }

    fun openChapterRead(
        subjectIndex: Int,
        chapterIndex: Int,
        statusFilter: SafarQuestionStatusFilter = SafarQuestionStatusFilter.ALL,
    ) {
        if (subjectIndex >= 0 && chapterIndex >= 0) {
            viewModel.saveLastReadChapter(subjectIndex, chapterIndex)
        }
        chapterReadLevelQuestions = null
        chapterReadLevelTitle = null
        chapterReadSubjectIndex = subjectIndex
        chapterReadChapterIndex = chapterIndex
        chapterReadStatusFilter = statusFilter
        pushRoute(SafarRoute.CHAPTER_READ)
    }

    fun openLevelRead(
        level: SafarLevel,
        statusFilter: SafarQuestionStatusFilter = SafarQuestionStatusFilter.ALL,
    ) {
        val subjIdx = level.questions.firstOrNull()?.subjectIndex ?: -1
        if (subjIdx >= 0 && level.chapterIndex >= 0) {
            viewModel.saveLastReadChapter(subjIdx, level.chapterIndex)
        }
        chapterReadSubjectIndex = subjIdx
        chapterReadChapterIndex = level.chapterIndex
        chapterReadStatusFilter = statusFilter
        chapterReadLevelQuestions = level.questions
        chapterReadLevelTitle = "Level ${level.levelNumber} · ${level.chapterTitle}"
        pushRoute(SafarRoute.CHAPTER_READ)
    }

    fun launchQuizDirectly(
        title: String,
        questions: List<SscQuestion>,
        maxCount: Int = quizCount,
        shuffle: Boolean = true,
        sourceLevelId: String? = null,
        sourceWorldId: String? = null,
    ) {
        val unique = questions.distinctBy { it.id }
        if (unique.isEmpty()) return
        val ordered = if (shuffle) unique.shuffled() else unique
        val pool = if (maxCount > 0 && ordered.size > maxCount) {
            ordered.take(maxCount)
        } else {
            ordered
        }
        lastQuizReplay = title to pool
        lastQuizSourceLevelId = sourceLevelId
        lastQuizSourceWorldId = sourceWorldId
        viewModel.startFilteredQuiz(
            title = title,
            questions = pool,
            limit = pool.size,
            shuffle = shuffle,
        )
        pushRoute(SafarRoute.QUIZ)
    }

    // Track actual ViewModel screen/session transitions cleanly without breaking manual Back
    var lastObservedSubScreen by remember { mutableStateOf(state.currentScreen) }
    var lastObservedQuiz by remember { mutableStateOf(state.activeQuiz) }
    var lastObservedDiag by remember { mutableStateOf(state.activeDiagExam) }

    LaunchedEffect(state.currentScreen, state.activeQuiz, state.activeDiagExam) {
        val subChanged = state.currentScreen != lastObservedSubScreen
        val quizChanged = state.activeQuiz !== lastObservedQuiz
        val diagChanged = state.activeDiagExam !== lastObservedDiag

        when (state.currentScreen) {
            SscSubScreen.QUIZ -> {
                val aq = state.activeQuiz
                if (aq != null && aq.isFinished) {
                    if (route != SafarRoute.LEVEL_END) {
                        route = SafarRoute.LEVEL_END
                        routeStack = routeStack.filterNot { it == SafarRoute.QUIZ || it == SafarRoute.LEVEL_END }
                    }
                } else if (aq != null && (quizChanged || subChanged)) {
                    if (route == SafarRoute.LEVEL_END) {
                        route = SafarRoute.QUIZ
                        routeStack = routeStack.filterNot { it == SafarRoute.QUIZ || it == SafarRoute.LEVEL_END }
                    } else if (route != SafarRoute.QUIZ) {
                        pushRoute(SafarRoute.QUIZ)
                    }
                }
            }
            SscSubScreen.DIAG_EXAM -> {
                if (state.activeDiagExam != null && (diagChanged || subChanged) && route != SafarRoute.MOCK_EXAM) {
                    pushRoute(SafarRoute.MOCK_EXAM)
                }
            }
            SscSubScreen.DIAG_REPORT -> {
                if (subChanged) {
                    if (route == SafarRoute.MOCK_EXAM) {
                        route = SafarRoute.MOCK_REPORT
                        routeStack = routeStack.filterNot { it == SafarRoute.MOCK_EXAM }
                    } else if (route != SafarRoute.MOCK_REPORT) {
                        pushRoute(SafarRoute.MOCK_REPORT)
                    }
                }
            }
            SscSubScreen.FIXES -> {
                if (subChanged && route != SafarRoute.FIXES) {
                    pushRoute(SafarRoute.FIXES)
                }
            }
            SscSubScreen.DIAG_SETUP -> {
                if (subChanged && lastObservedSubScreen == SscSubScreen.FIXES) {
                    activeTab = SafarMainTab.TEST
                    route = SafarRoute.HOME
                    routeStack = emptyList()
                }
            }
            else -> Unit
        }

        lastObservedSubScreen = state.currentScreen
        lastObservedQuiz = state.activeQuiz
        lastObservedDiag = state.activeDiagExam
    }

    BackHandler(
        enabled = route != SafarRoute.HOME || activeTab != SafarMainTab.HOME || onExitToShell != null,
    ) {
        popRoute()
    }

    val activePalette = SafarPalettes.forMode(themeMode, accentPreset)
    val effectivePalette = overridePalette ?: remember(themeMode, accentPreset) { buildSafarNayaPalette(activePalette) }
    val tabSaveableHolder = rememberSaveableStateHolder()

    SafarTheme(zoom = zoom, themeMode = themeMode, accentPreset = accentPreset) {
        CompositionLocalProvider(LocalNayaPalette provides effectivePalette) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .background(activePalette.bg),
            ) {
                val isWideRail = maxWidth >= 900.dp
                val bank = state.bank

                if (state.isLoadingBank || bank == null) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(activePalette.bg)
                            .padding(32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
                    ) {
                        if (state.bankError != null) {
                            Text(
                                text = state.bankError ?: "डेटा लोड नहीं हुआ",
                                color = activePalette.badOutline,
                                fontSize = 16.sp,
                                textAlign = TextAlign.Center,
                            )
                            SafarWhitePillButton(
                                text = "दोबारा कोशिश करें",
                                onClick = viewModel::retryLoad,
                            )
                        } else {
                            Image(
                                painter = painterResource(R.drawable.ic_mera_safar_logo_1798275703548),
                                contentDescription = "Mera Safar Logo",
                                modifier = Modifier
                                    .size(84.dp)
                                    .clip(RoundedCornerShape(20.dp)),
                            )
                            Text(
                                text = "मेरा सफ़र",
                                color = activePalette.ink,
                                fontSize = 28.sp,
                                fontWeight = FontWeight.Black,
                            )
                            CircularProgressIndicator(color = activePalette.accent)
                            Text(
                                text = "सवाल तैयार हो रहे हैं…",
                                color = activePalette.muted,
                                fontSize = 14.5.sp,
                            )
                        }
                    }
                    return@BoxWithConstraints
                }

                val allWorlds = remember(bank) { buildSafarWorlds(bank) }
                val coreWorlds = remember(allWorlds) { allWorlds.filter { !it.isPyqVault } }
                val pyqWorlds = remember(allWorlds) { allWorlds.filter { it.isPyqVault } }

                val mistakeQuestions = state.mistakeQuestions
                val savedQuestions = state.savedQuestions
                val dueQuestions = state.dueQuestions

                val topBarTitle = when (activeTab) {
                    SafarMainTab.HOME -> "Mera Safar"
                    SafarMainTab.SEEKHEIN -> "Learn"
                    SafarMainTab.PYQ -> "PYQ"
                    SafarMainTab.REVISION -> "Revision"
                    SafarMainTab.TEST -> "Test"
                }

                val activeTabContent: @Composable (Modifier) -> Unit = { mod ->
                    Box(modifier = mod) {
                        Crossfade(
                            targetState = activeTab,
                            animationSpec = tween(durationMillis = 160),
                            label = "safar_tab_fade",
                        ) { currentTab ->
                            tabSaveableHolder.SaveableStateProvider(currentTab.name) {
                                when (currentTab) {
                                    SafarMainTab.HOME -> {
                                        val aq = state.activeQuiz
                                        val hasUnfinished = aq != null && !aq.isFinished && aq.items.isNotEmpty()
                                        SafarHomeScreen(
                                            bank = bank,
                                            progress = state.progress,
                                            todayDone = state.overallStats.todayCount,
                                            dailyTarget = state.progress.dailyTarget,
                                            streakDays = state.studyStreakDays,
                                            accuracyPct = state.overallStats.accuracy,
                                            dueRevisionCount = dueQuestions.size,
                                            savedCount = savedQuestions.size,
                                            mistakeCount = mistakeQuestions.size,
                                            hasUnfinishedQuiz = hasUnfinished,
                                            unfinishedQuizTitle = aq?.title.orEmpty(),
                                            unfinishedQuizProgress = if (hasUnfinished && aq != null) {
                                                "${aq.currentIndex + 1} / ${aq.items.size} Qs"
                                            } else "",
                                            onResumeQuiz = { pushRoute(SafarRoute.QUIZ) },
                                            onContinueLastChapter = { si, gi -> openChapterRead(si, gi) },
                                            onOpenSeekhein = { activeTab = SafarMainTab.SEEKHEIN },
                                            onOpenPyq = { activeTab = SafarMainTab.PYQ },
                                            onOpenRevision = {
                                                revisionInitialTab = when {
                                                    dueQuestions.isNotEmpty() -> 2
                                                    mistakeQuestions.isNotEmpty() -> 0
                                                    else -> 1
                                                }
                                                activeTab = SafarMainTab.REVISION
                                            },
                                            onOpenTest = { activeTab = SafarMainTab.TEST },
                                            onOpenProgress = { pushRoute(SafarRoute.PROGRESS) },
                                            onOpenPdfLibrary = onOpenPdfLibrary,
                                            onOpenBackup = onOpenSettings,
                                        )
                                    }

                                    SafarMainTab.SEEKHEIN -> {
                                        SafarSeekheinScreen(
                                            bank = bank,
                                            progress = state.progress,
                                            lang = state.lang,
                                            quizCount = quizCount,
                                            statusFilter = learnStatusFilter,
                                            onStatusFilterChange = { learnStatusFilter = it },
                                            onUpdateQuizCount = ::updateQuizCount,
                                            onReadChapter = { si, gi, filter -> openChapterRead(si, gi, filter) },
                                            onPracticeChapter = { title, qs ->
                                                launchQuizDirectly(title = title, questions = qs, maxCount = quizCount)
                                            },
                                            onPracticePyqForChapter = { title, qs ->
                                                launchQuizDirectly(title = title, questions = qs, maxCount = quizCount)
                                            },
                                            onReadLevel = { lvl, filter -> openLevelRead(lvl, filter) },
                                        )
                                    }

                                    SafarMainTab.PYQ -> {
                                        SafarPyqHubScreen(
                                            bank = bank,
                                            pyqWorlds = pyqWorlds,
                                            progress = state.progress,
                                            lang = state.lang,
                                            englishLookup = viewModel::getPairedEntry,
                                            showBackButton = false,
                                            quizCount = quizCount,
                                            onUpdateQuizCount = ::updateQuizCount,
                                            onToggleBookmark = viewModel::toggleBookmark,
                                            onPracticeQuestions = { title, qs ->
                                                launchQuizDirectly(title = title, questions = qs, maxCount = quizCount)
                                            },
                                            onTranslateBatch = { qids -> viewModel.translateVisibleBatch(qids, maxCount = 5) },
                                            isBatchTranslating = state.isBatchTranslating,
                                            onExplainBatch = { qids -> viewModel.explainVisibleBatch(qids, maxCount = 3) },
                                            onExplainOne = { rawQ -> viewModel.requestAiExplainForBankQuestion(rawQ, depth = "simple", forceRefresh = true) },
                                            explainingIds = state.aiExplainLoadingIds,
                                            explainErrors = state.aiExplainErrors,
                                        )
                                    }

                                    SafarMainTab.REVISION -> {
                                        SafarRevisionScreen(
                                            mistakeQuestions = mistakeQuestions,
                                            savedQuestions = savedQuestions,
                                            dueQuestions = dueQuestions,
                                            englishLookup = viewModel::getPairedEntry,
                                            bookmarkedIds = state.progress.bookmarks,
                                            lang = state.lang,
                                            initialTab = revisionInitialTab,
                                            quizCount = quizCount,
                                            wrongReasons = state.progress.wrongReasons,
                                            aiExplainCache = state.progress.aiExplainCache,
                                            aiExplainLoadingIds = state.aiExplainLoadingIds,
                                            onSetWrongReason = viewModel::setWrongReason,
                                            onExplainOne = { rawQ -> viewModel.requestAiExplainForBankQuestion(rawQ, depth = "simple", forceRefresh = true) },
                                            onUpdateQuizCount = ::updateQuizCount,
                                            onPracticeList = { title, qs ->
                                                launchQuizDirectly(title = title, questions = qs, maxCount = quizCount)
                                            },
                                            onOpenFlashcards = { pushRoute(SafarRoute.FLASHCARDS) },
                                            onToggleBookmark = viewModel::toggleBookmark,
                                        )
                                    }

                                    SafarMainTab.TEST -> {
                                        SafarTestHubScreen(
                                            bank = bank,
                                            diagSetup = state.diagSetup,
                                            pastReports = state.progress.diagReports,
                                            lang = state.lang,
                                            progress = state.progress,
                                            weakCount = state.overallStats.weakCount,
                                            onUpdateDiagSetup = viewModel::updateDiagSetup,
                                            onStartMockTest = viewModel::startDiag100Test,
                                            onStartSubjectJaanch = { si, count, hasNeg, statusFilter ->
                                                viewModel.startSubjectJaanchTest(listOf(si), count = count, hasNeg = hasNeg, statusFilter = statusFilter)
                                            },
                                            onOpenReport = { reportId ->
                                                viewModel.openDiagReport(reportId)
                                                pushRoute(SafarRoute.MOCK_REPORT)
                                            },
                                            onOpenProgress = { pushRoute(SafarRoute.PROGRESS) },
                                            onOpenWeakHub = { pushRoute(SafarRoute.WEAK_HUB) },
                                            onOpenChapterRead = { si, gi -> openChapterRead(si, gi) },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Crossfade(
                    targetState = route,
                    animationSpec = tween(durationMillis = 180),
                    label = "safar_route_fade",
                ) { activeRoute ->
                    when (activeRoute) {
                    SafarRoute.HOME -> {
                        if (isWideRail) {
                            Row(modifier = Modifier.fillMaxSize().background(activePalette.bg)) {
                                SafarSideNavRail(
                                    activeTab = activeTab,
                                    onSelectTab = { activeTab = it },
                                    onOpenBackup = onOpenSettings,
                                )
                                Column(modifier = Modifier.weight(1f).fillMaxSize()) {
                                    SafarCleanTopBar(
                                        title = topBarTitle,
                                        lang = state.lang,
                                        themeMode = themeMode,
                                        isSyncing = state.isSyncingNow,
                                        onToggleLang = viewModel::toggleLanguage,
                                        onCycleTheme = ::openCustomizer,
                                        onOpenBackup = onOpenSettings,
                                    )
                                    activeTabContent(Modifier.weight(1f).fillMaxWidth())
                                }
                            }
                        } else {
                            Column(modifier = Modifier.fillMaxSize().background(activePalette.bg)) {
                                SafarCleanTopBar(
                                    title = topBarTitle,
                                    lang = state.lang,
                                    themeMode = themeMode,
                                    isSyncing = state.isSyncingNow,
                                    onToggleLang = viewModel::toggleLanguage,
                                    onCycleTheme = ::openCustomizer,
                                    onOpenBackup = onOpenSettings,
                                )
                                activeTabContent(Modifier.weight(1f).fillMaxWidth())
                                SafarBottomNavBar(
                                    activeTab = activeTab,
                                    onSelectTab = { activeTab = it },
                                )
                            }
                        }
                    }

                    SafarRoute.QUIZ -> {
                        val aq = state.activeQuiz
                        if (aq == null || aq.items.isEmpty()) {
                            if (activeRoute == route) {
                                LaunchedEffect(Unit) { popRoute() }
                            }
                        } else {
                            val item = aq.items.getOrNull(aq.currentIndex)
                            val rawQ = item?.let { bank.byId[it.id] }
                            val pairedEntry = item?.let { viewModel.getPairedEntry(it.id) }
                            val hasPaired = pairedEntry != null && pairedEntry.prompt.isNotBlank()

                            // Silently prefetch English translation for active and next question when online
                            LaunchedEffect(aq.currentIndex, item?.id, state.lang) {
                                viewModel.prefetchTranslationForActiveAndNext(aq.items, aq.currentIndex)
                            }

                            val liveDisplayPrompt = when {
                                item == null -> null
                                rawQ != null -> viewModel.getDisplayQuestion(rawQ).prompt
                                else -> item.prompt
                            }
                            val liveDisplayOptions = when {
                                item == null -> null
                                rawQ != null -> {
                                    val dq = viewModel.getDisplayQuestion(rawQ)
                                    if (dq.options.size == item.options.size) dq.options else item.options
                                }
                                else -> item.options
                            }
                            val liveDisplayExplanation = when {
                                item == null -> null
                                rawQ != null -> {
                                    val dq = viewModel.getDisplayQuestion(rawQ)
                                    dq.explanation.ifBlank { dq.detail }.ifBlank { item.explanation }
                                }
                                else -> item.explanation
                            }
                            val secPrompt = if (item != null && !liveDisplayPrompt.isNullOrBlank()) {
                                viewModel.getSecondaryPrompt(item.id, liveDisplayPrompt)
                            } else null
                            val secOptions = if (item != null && liveDisplayOptions != null) {
                                viewModel.getSecondaryOptions(item.id, liveDisplayOptions)
                            } else null
                            val secExplanation = if (item != null && liveDisplayExplanation != null) {
                                viewModel.getSecondaryExplanation(item.id, liveDisplayExplanation)
                            } else null

                            SafarQuizScreen(
                                session = aq,
                                lang = state.lang,
                                isBookmarked = item != null && item.id in state.progress.bookmarks,
                                displayPrompt = liveDisplayPrompt,
                                displayOptions = liveDisplayOptions,
                                displayExplanation = liveDisplayExplanation,
                                secondaryPrompt = secPrompt,
                                secondaryOptions = secOptions,
                                secondaryExplanation = secExplanation,
                                hasPairedTranslation = hasPaired,
                                isTranslating = item != null && item.id in state.translatingIds,
                                translationError = item?.let { state.translationErrors[it.id] },
                                activeDepth = item?.let { state.aiExplainActiveDepth[it.id] } ?: "simple",
                                aiCard = item?.let { qItem ->
                                    val d = state.aiExplainActiveDepth[qItem.id] ?: "simple"
                                    state.progress.aiExplainCache[qItem.id]?.get(d)
                                        ?: state.progress.aiExplainCache[qItem.id]?.get("deep")
                                        ?: state.progress.aiExplainCache[qItem.id]?.get("simple")
                                },
                                isAiLoading = item != null && (
                                    "${item.id}:simple" in state.aiExplainLoadingIds ||
                                        "${item.id}:deep" in state.aiExplainLoadingIds
                                    ),
                                aiError = item?.let { state.aiExplainErrors[it.id] },
                                wrongReason = item?.let { state.progress.wrongReasons[it.id].orEmpty() }.orEmpty(),
                                themeIcon = themeMode.icon,
                                onSetWrongReason = viewModel::setWrongReason,
                                onToggleAutoAdvance = viewModel::toggleQuizAutoAdvance,
                                onCycleTheme = ::openCustomizer,
                                onBackToMap = { popRoute() },
                                onToggleBookmark = viewModel::toggleBookmark,
                                onToggleLang = viewModel::toggleLanguage,
                                onTranslateAi = { qid -> viewModel.translateQuestionById(qid, silent = false) },
                                onAskAi = { qItem, depth, force -> viewModel.requestAiExplain(qItem, depth, force) },
                                onSelectOption = { origIdx ->
                                    if (!aq.answered) viewModel.answerQuizOption(origIdx)
                                },
                                onPrev = viewModel::prevQuizQuestion,
                                onSkipOrNext = {
                                    if (aq.answered) viewModel.nextQuizQuestion() else viewModel.skipQuizQuestion()
                                },
                                onChangeZoom = { updateZoom(it) },
                                onNext = viewModel::nextQuizQuestion,
                            )
                        }
                    }

                    SafarRoute.LEVEL_END -> {
                        val aq = state.activeQuiz
                        val weakChapterRefs = remember(aq?.wrongIds, bank) {
                            val counts = LinkedHashMap<Pair<Int, Int>, Int>()
                            aq?.wrongIds.orEmpty().forEach { qid ->
                                val q = bank.byId[qid] ?: return@forEach
                                val key = q.subjectIndex to q.chapterIndex
                                counts[key] = (counts[key] ?: 0) + 1
                            }
                            counts.entries
                                .sortedByDescending { it.value }
                                .take(3)
                                .map { (key, cnt) ->
                                    val subj = bank.subjects.getOrNull(key.first)
                                    val chName = subj?.chapters?.getOrNull(key.second)?.name
                                        ?: "Chapter ${key.second + 1}"
                                    SafarWeakChapterRef(
                                        subjectIndex = key.first,
                                        chapterIndex = key.second,
                                        subjectName = subj?.name.orEmpty(),
                                        chapterName = chName,
                                        wrongCount = cnt,
                                    )
                                }
                        }
                        val reviewItems = remember(aq?.items, aq?.answersByIndex, state.lang, state.progress.wrongReasons, bank) {
                            aq?.items.orEmpty().mapIndexed { qIdx, qItem ->
                                val chosenOrig = aq?.answersByIndex?.get(qIdx)
                                val rawQ = bank.byId[qItem.id]
                                val dispQ = rawQ?.let { viewModel.getDisplayQuestion(it) }
                                val dPrompt = dispQ?.prompt?.takeIf(String::isNotBlank) ?: qItem.prompt
                                val dOpts = if (dispQ != null && dispQ.options.size == qItem.options.size) dispQ.options else qItem.options
                                val dExp = dispQ?.let { it.explanation.ifBlank { it.detail } }?.takeIf(String::isNotBlank)
                                    ?: qItem.explanation
                                val rLabel = when (state.progress.wrongReasons[qItem.id]) {
                                    "concept" -> "Concept Gap"
                                    "silly" -> "Silly Error"
                                    "guess" -> "Guess"
                                    "time" -> "Time"
                                    else -> ""
                                }
                                SafarQuizReviewEntry(
                                    number = qIdx + 1,
                                    prompt = dPrompt,
                                    selectedAnswer = chosenOrig?.let { dOpts.getOrNull(it) },
                                    correctAnswer = dOpts.firstOrNull().orEmpty(),
                                    explanation = dExp,
                                    isCorrect = chosenOrig == 0,
                                    wasSkipped = chosenOrig == null,
                                    wrongReasonLabel = rLabel,
                                )
                            }
                        }
                        val total = aq?.items?.size ?: 0
                        val correct = aq?.correctCount ?: 0
                        val pct = if (total > 0) ((correct * 100f) / total).roundToInt() else 0
                        val stars = when {
                            pct >= 90 -> 3
                            pct >= 70 -> 2
                            pct >= 50 -> 1
                            else -> 0
                        }
                        val finishedQuestions = remember(aq?.items, bank) {
                            aq?.items.orEmpty().mapNotNull { bank.byId[it.id] }
                        }
                        val attemptedIds = remember(state.progress.attempts, aq?.items, aq?.answersByIndex) {
                            buildSet {
                                state.progress.attempts.forEach { (id, stat) ->
                                    if (stat.attempts > 0) add(id)
                                }
                                aq?.answersByIndex?.keys?.forEach { idx ->
                                    aq.items.getOrNull(idx)?.id?.let(::add)
                                }
                            }
                        }
                        val completionPush = remember(finishedQuestions, attemptedIds, state.lang, bank) {
                            resolveTopicCompletionPush(
                                bank = bank,
                                currentQuestions = finishedQuestions,
                                attemptedIds = attemptedIds,
                                lang = state.lang,
                            )
                        }
                        val nextSuggestion = remember(
                            finishedQuestions, lastQuizSourceLevelId, lastQuizSourceWorldId, state.lang, bank, allWorlds,
                        ) {
                            resolveNextQuizSuggestion(
                                bank = bank,
                                worlds = allWorlds,
                                currentQuestions = finishedQuestions,
                                sourceLevelId = lastQuizSourceLevelId,
                                sourceWorldId = lastQuizSourceWorldId,
                                lang = state.lang,
                            )
                        }
                        LaunchedEffect(aq?.title, lastQuizSourceLevelId, stars) {
                            val lvlId = lastQuizSourceLevelId
                            if (!lvlId.isNullOrBlank() && stars > 0) {
                                viewModel.saveSafarStar(lvlId, stars)
                            } else if (aq != null) {
                                viewModel.flushCloudSync()
                            }
                        }
                        if (aq != null && aq.items.isNotEmpty()) {
                            SafarLevelEndScreen(
                                title = aq.title.ifBlank { "Practice Complete" },
                                correct = correct,
                                total = total,
                                stars = stars,
                                wrongCount = aq.wrongIds.size,
                                weakChapterRefs = weakChapterRefs,
                                reviewItems = reviewItems,
                                lang = state.lang,
                                quizCount = quizCount,
                                completionPush = completionPush,
                                onStartRemainingChapter = { push ->
                                    routeStack = routeStack.filterNot { it == SafarRoute.QUIZ || it == SafarRoute.LEVEL_END }
                                    launchQuizDirectly(
                                        title = push.chapterTitle,
                                        questions = push.remainingChapterQuestions,
                                        maxCount = quizCount,
                                        shuffle = true,
                                        sourceLevelId = null,
                                        sourceWorldId = null,
                                    )
                                },
                                onStartRemainingGroup = { push ->
                                    routeStack = routeStack.filterNot { it == SafarRoute.QUIZ || it == SafarRoute.LEVEL_END }
                                    launchQuizDirectly(
                                        title = push.groupTitle,
                                        questions = push.remainingGroupQuestions,
                                        maxCount = quizCount,
                                        shuffle = true,
                                        sourceLevelId = null,
                                        sourceWorldId = null,
                                    )
                                },
                                nextSuggestion = nextSuggestion,
                                onStartNextSuggestion = { next ->
                                    routeStack = routeStack.filterNot { it == SafarRoute.QUIZ || it == SafarRoute.LEVEL_END }
                                    launchQuizDirectly(
                                        title = next.title,
                                        questions = next.questions,
                                        maxCount = if (next.levelId != null) next.questions.size else quizCount,
                                        shuffle = true,
                                        sourceLevelId = next.levelId,
                                        sourceWorldId = next.worldId,
                                    )
                                },
                                onReadNextSuggestion = { next ->
                                    viewModel.exitQuiz()
                                    route = SafarRoute.HOME
                                    routeStack = emptyList()
                                    openChapterRead(next.subjectIndex, next.chapterIndex)
                                },
                                onReadWeakChapter = { ref ->
                                    viewModel.exitQuiz()
                                    route = SafarRoute.HOME
                                    routeStack = emptyList()
                                    openChapterRead(ref.subjectIndex, ref.chapterIndex)
                                },
                                onPracticeWeakChapter = { ref ->
                                    if (viewModel.startWeakChapterQuiz(ref.subjectIndex, ref.chapterIndex)) {
                                        routeStack = routeStack.filterNot { it == SafarRoute.QUIZ || it == SafarRoute.LEVEL_END }
                                        route = SafarRoute.QUIZ
                                    }
                                },
                                onRetryWrong = if (aq.wrongIds.isNotEmpty()) {
                                    {
                                        viewModel.retryWrongFromQuiz()
                                        routeStack = routeStack.filterNot { it == SafarRoute.QUIZ || it == SafarRoute.LEVEL_END }
                                        route = SafarRoute.QUIZ
                                    }
                                } else null,
                                onPlayAgain = {
                                    val currentPool = aq.items.mapNotNull { bank.byId[it.id] }
                                    val replay = if (currentPool.isNotEmpty()) {
                                        aq.title to currentPool
                                    } else {
                                        lastQuizReplay
                                    }
                                    if (replay != null && replay.second.isNotEmpty()) {
                                        routeStack = routeStack.filterNot { it == SafarRoute.QUIZ || it == SafarRoute.LEVEL_END }
                                        lastQuizReplay = replay
                                        viewModel.startFilteredQuiz(
                                            title = replay.first,
                                            questions = replay.second.shuffled(),
                                            limit = replay.second.size,
                                            shuffle = true,
                                        )
                                        route = SafarRoute.QUIZ
                                    } else {
                                        popRoute()
                                    }
                                },
                                onBackToMap = {
                                    route = SafarRoute.HOME
                                    routeStack = emptyList()
                                    viewModel.exitQuiz()
                                },
                            )
                        }
                    }

                    SafarRoute.CHAPTER_READ -> {
                        SafarChapterReadScreen(
                            worlds = allWorlds.ifEmpty { coreWorlds },
                            bank = bank,
                            progress = state.progress,
                            lang = state.lang,
                            initialSubjectIndex = chapterReadSubjectIndex,
                            initialChapterIndex = chapterReadChapterIndex,
                            initialStatusFilter = chapterReadStatusFilter,
                            overrideQuestions = chapterReadLevelQuestions,
                            overrideTitle = chapterReadLevelTitle,
                            englishLookup = viewModel::getPairedEntry,
                            showTopHeader = true,
                            onToggleLang = viewModel::toggleLanguage,
                            onChapterOpened = { si, gi -> viewModel.saveLastReadChapter(si, gi) },
                            onTranslateBatch = { qids -> viewModel.translateVisibleBatch(qids, maxCount = 5) },
                            isBatchTranslating = state.isBatchTranslating,
                            onPracticeChapter = { title, qs ->
                                launchQuizDirectly(title = title, questions = qs, maxCount = quizCount)
                            },
                            onToggleBookmark = viewModel::toggleBookmark,
                            onBack = {
                                chapterReadSubjectIndex = -1
                                chapterReadChapterIndex = -1
                                chapterReadStatusFilter = SafarQuestionStatusFilter.ALL
                                chapterReadLevelQuestions = null
                                chapterReadLevelTitle = null
                                popRoute()
                            },
                        )
                    }

                    SafarRoute.FLASHCARDS -> {
                        SafarFlashcardsScreen(
                            worlds = coreWorlds.ifEmpty { allWorlds },
                            bank = bank,
                            progress = state.progress,
                            lang = state.lang,
                            onToggleLang = viewModel::toggleLanguage,
                            onRecordResult = { qid, ok -> viewModel.recordInlinePracticeAttempt(qid, ok) },
                            onBack = { popRoute() },
                        )
                    }

                    SafarRoute.PYQ_HUB -> {
                        SafarPyqHubScreen(
                            bank = bank,
                            pyqWorlds = pyqWorlds,
                            progress = state.progress,
                            lang = state.lang,
                            englishLookup = viewModel::getPairedEntry,
                            showBackButton = true,
                            quizCount = quizCount,
                            onUpdateQuizCount = ::updateQuizCount,
                            onBack = { popRoute() },
                            onToggleBookmark = viewModel::toggleBookmark,
                            onPracticeQuestions = { title, qs ->
                                launchQuizDirectly(title = title, questions = qs, maxCount = quizCount)
                            },
                            onTranslateBatch = { qids -> viewModel.translateVisibleBatch(qids, maxCount = 5) },
                            isBatchTranslating = state.isBatchTranslating,
                            onExplainBatch = { qids -> viewModel.explainVisibleBatch(qids, maxCount = 3) },
                            onExplainOne = { rawQ -> viewModel.requestAiExplainForBankQuestion(rawQ, depth = "simple", forceRefresh = true) },
                            explainingIds = state.aiExplainLoadingIds,
                            explainErrors = state.aiExplainErrors,
                        )
                    }

                    SafarRoute.MOCK_EXAM -> {
                        Column(
                            Modifier
                                .fillMaxSize()
                                .background(activePalette.bg)
                                .statusBarsPadding(),
                        ) {
                            NayaDiag100ExamScreen(state = state, viewModel = viewModel)
                        }
                    }

                    SafarRoute.MOCK_REPORT -> {
                        SafarSubWrapper("Result Report", { popRoute() }) {
                            NayaDiag100ReportScreen(
                                state = state,
                                viewModel = viewModel,
                                onReadWeakChapter = { si, gi ->
                                    route = SafarRoute.HOME
                                    routeStack = emptyList()
                                    openChapterRead(si, gi)
                                },
                                onOpenAiCoach = { pushRoute(SafarRoute.AI_TUTOR) },
                            )
                        }
                    }

                    SafarRoute.FIXES -> {
                        SafarSubWrapper("Fix Mistakes", { popRoute() }) {
                            NayaFixesScreen(state = state, viewModel = viewModel)
                        }
                    }

                    SafarRoute.PROGRESS -> {
                        SafarProgressScreen(
                            totalAnswered = state.overallStats.totalAttempts,
                            uniqueSolved = state.overallStats.attemptedQuestions,
                            totalQuestions = state.overallStats.totalQuestions,
                            accuracyPct = state.overallStats.accuracy,
                            masteredCount = state.overallStats.masteredCount,
                            weakCount = state.overallStats.weakCount,
                            readinessPct = state.overallStats.readiness,
                            streakDays = state.studyStreakDays,
                            last7Days = state.last7Days,
                            worlds = coreWorlds.ifEmpty { allWorlds },
                            subjectStats = state.subjectStats,
                            starsMap = state.progress.safarStars,
                            progress = state.progress,
                            wrongReasonCounts = state.wrongReasonCounts,
                            onOpenWorld = { w ->
                                openChapterRead(w.subjectIndex, w.levels.firstOrNull()?.chapterIndex ?: 0)
                            },
                            onPracticeWeakLevel = { w, lvl ->
                                if (viewModel.startWeakChapterQuiz(w.subjectIndex, lvl.chapterIndex)) {
                                    pushRoute(SafarRoute.QUIZ)
                                }
                            },
                            onOpenWeakHub = { pushRoute(SafarRoute.WEAK_HUB) },
                            onOpenAiPlan = { pushRoute(SafarRoute.STUDY_PLAN) },
                            onBack = { popRoute() },
                        )
                    }

                    SafarRoute.WEAK_HUB -> {
                        SafarSubWrapper("Weak Topics", { popRoute() }) {
                            NayaWeakHubScreen(state = state, viewModel = viewModel)
                        }
                    }

                    SafarRoute.STUDY_PLAN -> {
                        val weakWorlds = remember(coreWorlds, state.subjectStats) {
                            coreWorlds
                                .mapNotNull { w ->
                                    val st = state.subjectStats[w.subjectIndex]
                                    if (st != null && st.attempted > 0) w to st.accuracy else null
                                }
                                .sortedBy { it.second }
                                .take(5)
                        }
                        val totalPendingCoreQs = remember(bank, state.progress.attempts) {
                            bank.allQuestions.count { q ->
                                val subj = bank.subjects.getOrNull(q.subjectIndex)
                                subj != null && !subj.isPyqVault && q.id !in state.progress.attempts
                            }
                        }
                        SafarStudyPlanScreen(
                            examDateIso = examDateIso,
                            todayDone = state.overallStats.todayCount,
                            dailyTarget = state.progress.dailyTarget,
                            dueRevisionCount = dueQuestions.size,
                            weakWorlds = weakWorlds,
                            totalPendingCoreQs = totalPendingCoreQs,
                            streakDays = state.studyStreakDays,
                            aiPlan = state.progress.aiPlan,
                            isGeneratingPlan = state.isGeneratingPlan,
                            aiPlanError = state.aiGlobalError,
                            onUpdateDailyTarget = viewModel::setDailyTarget,
                            onOpenAiCoach = { pushRoute(SafarRoute.AI_TUTOR) },
                            onGenerateAiPlan = viewModel::generateDailyPlan,
                            onOpenAiPlanBlock = { block ->
                                openChapterRead(block.subjectIndex.coerceAtLeast(0), 0)
                            },
                            onSaveExamDate = { iso ->
                                val trimmed = iso.trim()
                                examDateIso = trimmed
                                uiPrefs.edit().putString("safar_exam_date_iso", trimmed).apply()
                                viewModel.saveSafarExamDate(trimmed)
                            },
                            onStartDueRevision = {
                                if (dueQuestions.isNotEmpty()) {
                                    launchQuizDirectly("Due Revision", dueQuestions, maxCount = quizCount)
                                }
                            },
                            onOpenWorld = { w ->
                                openChapterRead(w.subjectIndex, w.levels.firstOrNull()?.chapterIndex ?: 0)
                            },
                            onBack = { popRoute() },
                        )
                    }

                    SafarRoute.AI_TUTOR -> {
                        SafarSubWrapper("AI Study Coach", { popRoute() }) {
                            NayaAiTutorScreen(state = state, viewModel = viewModel)
                        }
                    }

                    else -> {
                        // Safety fallback to clean Home shell if any legacy route is requested
                        if (activeRoute == route) {
                            LaunchedEffect(activeRoute) {
                                route = SafarRoute.HOME
                                routeStack = emptyList()
                            }
                        }
                    }
                    }
                }

                if (showCustomizer) {
                    SafarCustomizerDialog(
                        themeMode = themeMode,
                        accentPreset = accentPreset,
                        zoom = zoom,
                        lang = state.lang,
                        onSelectTheme = ::setTheme,
                        onSelectAccent = ::setAccent,
                        onSetZoom = ::updateZoom,
                        onSelectLang = viewModel::setLanguage,
                        onResetDefault = {
                            setTheme(SafarThemeMode.LIGHT)
                            setAccent(SafarAccentPreset.DEFAULT)
                            updateZoom(1.08f)
                        },
                        onOpenPdf = onOpenPdfLibrary,
                        onOpenSync = onOpenSettings,
                        onDismiss = { showCustomizer = false },
                    )
                }
            }
        }
    }
}

@Composable
private fun SafarSubWrapper(
    title: String,
    onBack: () -> Unit,
    content: @Composable () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SafarColors.Bg)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        SafarStickyHeader(title = title, onBack = onBack)
        Box(modifier = Modifier.weight(1f)) {
            content()
        }
    }
}
