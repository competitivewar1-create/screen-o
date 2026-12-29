package com.example.ui.safar

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material3.AlertDialog
import androidx.compose.ui.zIndex
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.ssc.SscQuestion
import com.example.data.ssc.SscSubScreen
import com.example.data.ssc.SscSyncedProgressStore
import com.example.ui.ssc.naya.LocalNayaPalette
import com.example.ui.ssc.naya.NayaAiTutorScreen
import com.example.ui.ssc.naya.NayaCustomQuizScreen
import com.example.ui.ssc.naya.NayaDiag100ExamScreen
import com.example.ui.ssc.naya.NayaDiag100ReportScreen
import com.example.ui.ssc.naya.NayaDiag100SetupScreen
import com.example.ui.ssc.naya.NayaFixesScreen
import com.example.ui.ssc.naya.NayaPalette
import com.example.ui.ssc.naya.NayaRecallScreen
import com.example.ui.ssc.naya.NayaSearchScreen
import com.example.ui.ssc.naya.NayaWeakHubScreen
import com.example.viewmodel.SscTutorViewModel
import kotlinx.coroutines.launch
import org.json.JSONObject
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
    accentTint = p.accent.copy(alpha = 0.16f),
    accentSoft = p.accent.copy(alpha = 0.28f),
    sage = p.mint,
    sageTint = p.mint.copy(alpha = 0.16f),
    sageSoft = p.mint.copy(alpha = 0.30f),
    danger = p.badOutline,
    dangerTint = p.badDark.copy(alpha = 0.36f),
    dangerSoft = p.badOutline.copy(alpha = 0.35f),
    gold = p.gold,
    cardRadius = 18.dp,
    buttonRadius = 16.dp,
    optionRadius = 16.dp,
    isDark = p.isDark,
)

private fun loadWrongReasons(rawJson: String?): Map<String, String> {
    if (rawJson.isNullOrBlank()) return emptyMap()
    return runCatching {
        val obj = JSONObject(rawJson)
        val out = LinkedHashMap<String, String>(obj.length())
        val keys = obj.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            val v = obj.optString(k, "")
            if (v.isNotBlank()) out[k] = v
        }
        out
    }.getOrDefault(emptyMap())
}

private data class PendingQuizLaunch(
    val title: String,
    val questions: List<SscQuestion>,
    val level: SafarLevel? = null,
    val fullChapterQuestions: List<SscQuestion> = emptyList(),
)

private fun encodeWrongReasons(map: Map<String, String>): String {
    val obj = JSONObject()
    map.forEach { (k, v) ->
        if (v.isNotBlank()) obj.put(k, v)
    }
    return obj.toString()
}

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
    val scope = rememberCoroutineScope()
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val lastCloudSyncAt by viewModel.lastCloudSyncAt.collectAsStateWithLifecycle()
    val progressStore = remember(context) { SscSyncedProgressStore(context.applicationContext) }
    val uiPrefs = remember(context) {
        context.applicationContext.getSharedPreferences("safar_ui_prefs", Context.MODE_PRIVATE)
    }

    // Multi-theme + Accent gradient persisted under "ms_theme" and "ms_accent"
    var themeMode by remember {
        val initial = SafarThemeMode.fromKey(uiPrefs.getString("ms_theme", "dark"))
        val initialAcc = SafarAccentPreset.fromKey(uiPrefs.getString("ms_accent", "default"))
        SafarColors.applyTheme(initial, initialAcc)
        mutableStateOf(initial)
    }
    var accentPreset by remember {
        mutableStateOf(SafarAccentPreset.fromKey(uiPrefs.getString("ms_accent", "default")))
    }
    var showCustomizerDialog by remember { mutableStateOf(false) }
    var activeWebTab by remember { mutableStateOf(SafarWebTab.HOME) }
    var librarySubTab by remember { mutableIntStateOf(0) } // 0=Search, 1=Saved, 2=Mistakes, 3=AI, 4=Tools
    var chapterReadInitialSubjectIndex by remember { mutableIntStateOf(-1) }

    var pickCountStr by remember {
        mutableStateOf(uiPrefs.getString("ms_n", "20").orEmpty().ifBlank { "20" })
    }
    var wrongReasons by remember {
        mutableStateOf(loadWrongReasons(uiPrefs.getString("ms_why", null)))
    }
    var activeNavSheet by remember { mutableStateOf(SafarNavSheet.NONE) }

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

    fun cycleTheme() = setTheme(themeMode.next())

    fun setWrongReason(qid: String, reason: String) {
        val next = wrongReasons.toMutableMap()
        if (next[qid] == reason) next.remove(qid) else next[qid] = reason
        wrongReasons = next
        uiPrefs.edit().putString("ms_why", encodeWrongReasons(next)).apply()
    }

    val defaultPagesUrl = remember(githubRepoSlug) {
        val slug = com.example.data.GitHubUpdateChecker.resolveRepoSlug(githubRepoSlug)
        val parts = slug.split("/")
        if (parts.size == 2 && parts[0].isNotBlank() && parts[1].isNotBlank()) {
            "https://${parts[0].lowercase()}.github.io/${parts[1]}/"
        } else ""
    }
    var showWebUrlDialog by remember { mutableStateOf(false) }
    var webUrlDraft by remember { mutableStateOf("") }
    var webUrlErr by remember { mutableStateOf<String?>(null) }

    fun launchExternalBrowser(url: String) {
        val clean = url.trim()
        val uri = android.net.Uri.parse(clean)
        val chromeIntent = android.content.Intent(android.content.Intent.ACTION_VIEW, uri).apply {
            addCategory(android.content.Intent.CATEGORY_BROWSABLE)
            setPackage("com.android.chrome")
            addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val openedInChrome = runCatching {
            context.startActivity(chromeIntent)
            true
        }.getOrDefault(false)
        if (!openedInChrome) {
            val fallbackIntent = android.content.Intent(android.content.Intent.ACTION_VIEW, uri).apply {
                addCategory(android.content.Intent.CATEGORY_BROWSABLE)
                addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            runCatching {
                context.startActivity(android.content.Intent.createChooser(fallbackIntent, "Open in Browser"))
            }
        }
    }

    var route by remember(initialRoute) { mutableStateOf(initialRoute) }
    var routeStack by remember { mutableStateOf(emptyList<SafarRoute>()) }
    var zoom by remember { mutableFloatStateOf(uiPrefs.getFloat("zoom", 1.0f).coerceIn(0.8f, 1.5f)) }
    var gkOnlyMode by remember { mutableStateOf(uiPrefs.getBoolean("gk_only", false)) }
    var starsMap by remember { mutableStateOf<Map<String, Int>>(emptyMap()) }
    var examDateIso by remember { mutableStateOf("") }
    var selectedWorldId by remember { mutableStateOf<String?>(null) }
    var mindMapInitialWorldId by remember { mutableStateOf<String?>(null) }
    var pendingQuiz by remember { mutableStateOf<PendingQuizLaunch?>(null) }
    var activeLevel by remember { mutableStateOf<SafarLevel?>(null) }
    var lastQuizReplay by remember { mutableStateOf<Pair<String, List<SscQuestion>>?>(null) }
    var lastLevelStars by remember { mutableStateOf(0) }
    var lastLevelSavedId by remember { mutableStateOf<String?>(null) }
    var savedOrMistakesIsSaved by remember { mutableStateOf(true) }

    LaunchedEffect(Unit) {
        starsMap = progressStore.loadSafarStars()
        examDateIso = progressStore.loadSafarExamDate()
        viewModel.autoSyncIfSignedIn(force = true)
    }

    LaunchedEffect(lastCloudSyncAt, state.progress.attempts.size, state.progress.known.size) {
        starsMap = progressStore.loadSafarStars()
        examDateIso = progressStore.loadSafarExamDate()
    }

    fun pushRoute(target: SafarRoute) {
        activeNavSheet = SafarNavSheet.NONE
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
        if (showCustomizerDialog) {
            showCustomizerDialog = false
            return true
        }
        if (activeNavSheet != SafarNavSheet.NONE) {
            activeNavSheet = SafarNavSheet.NONE
            return true
        }
        if (pendingQuiz != null) {
            pendingQuiz = null
            return true
        }
        if (route == SafarRoute.HOME && activeWebTab != SafarWebTab.HOME) {
            activeWebTab = SafarWebTab.HOME
            return true
        }
        if (routeStack.isEmpty()) {
            if (onExitToShell != null) {
                onExitToShell()
                return true
            }
            if (route != SafarRoute.HOME) {
                route = SafarRoute.HOME
                return true
            }
            return false
        }
        val prev = routeStack.last()
        routeStack = routeStack.dropLast(1)
        route = prev
        return true
    }

    LaunchedEffect(state.currentScreen, state.activeQuiz?.isFinished, state.activeDiagExam) {
        when (state.currentScreen) {
            SscSubScreen.QUIZ -> {
                val aq = state.activeQuiz
                if (aq != null && aq.isFinished) {
                    val pct = if (aq.items.isNotEmpty()) ((aq.correctCount * 100f) / aq.items.size).roundToInt() else 0
                    val earned = when {
                        pct >= 90 -> 3
                        pct >= 70 -> 2
                        pct >= 50 -> 1
                        else -> 0
                    }
                    lastLevelStars = earned
                    val lvl = activeLevel
                    if (lvl != null && earned > 0 && lastLevelSavedId != "${lvl.id}:${aq.items.size}:${aq.correctCount}") {
                        lastLevelSavedId = "${lvl.id}:${aq.items.size}:${aq.correctCount}"
                        starsMap = progressStore.saveSafarStar(lvl.id, earned)
                    }
                    if (route != SafarRoute.LEVEL_END) route = SafarRoute.LEVEL_END
                } else if (aq != null && route != SafarRoute.QUIZ) {
                    pushRoute(SafarRoute.QUIZ)
                }
            }
            SscSubScreen.DIAG_SETUP -> if (route == SafarRoute.FIXES || route == SafarRoute.MOCK_REPORT) pushRoute(SafarRoute.MOCK_SETUP)
            SscSubScreen.DIAG_EXAM -> if (state.activeDiagExam != null && route != SafarRoute.MOCK_EXAM) pushRoute(SafarRoute.MOCK_EXAM)
            SscSubScreen.DIAG_REPORT -> if (route == SafarRoute.MOCK_EXAM || route == SafarRoute.MOCK_SETUP) pushRoute(SafarRoute.MOCK_REPORT)
            SscSubScreen.FIXES -> if (route == SafarRoute.MOCK_SETUP || route == SafarRoute.MOCK_REPORT) pushRoute(SafarRoute.FIXES)
            SscSubScreen.AI_TUTOR -> if (route != SafarRoute.AI_TUTOR) pushRoute(SafarRoute.AI_TUTOR)
            else -> Unit
        }
    }

    fun updateZoom(delta: Float) {
        val next = (zoom + delta).coerceIn(0.8f, 1.5f)
        zoom = next
        uiPrefs.edit().putFloat("zoom", next).apply()
    }

    BackHandler(
        enabled = showCustomizerDialog ||
            activeNavSheet != SafarNavSheet.NONE ||
            pendingQuiz != null ||
            route != SafarRoute.HOME ||
            activeWebTab != SafarWebTab.HOME ||
            onExitToShell != null
    ) {
        popRoute()
    }

    val activePalette = SafarPalettes.forMode(themeMode, accentPreset)
    val effectivePalette = overridePalette ?: remember(themeMode, accentPreset) { buildSafarNayaPalette(activePalette) }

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
                                    .size(96.dp)
                                    .clip(RoundedCornerShape(24.dp)),
                            )
                            Text(
                                text = "मेरा सफ़र v32",
                                color = activePalette.ink,
                                fontSize = 30.sp,
                                fontWeight = FontWeight.Black,
                            )
                            CircularProgressIndicator(color = activePalette.accent)
                            Text("बस एक पल — सवाल तैयार हो रहे हैं…", color = activePalette.muted, fontSize = 14.sp)
                        }
                    }
                    return@BoxWithConstraints
                }

                val allWorlds = remember(bank) { buildSafarWorlds(bank) }
                val effectiveStarsMap = remember(allWorlds, starsMap, state.progress) {
                    safarEffectiveStarsMap(allWorlds, starsMap, state.progress)
                }
                val visibleWorlds = remember(allWorlds, gkOnlyMode, bank) {
                    if (gkOnlyMode) {
                        allWorlds.filter { w -> bank.subjects.getOrNull(w.subjectIndex)?.isComp != true }
                    } else {
                        allWorlds
                    }
                }
                val coreVisibleWorlds = remember(visibleWorlds) {
                    visibleWorlds.filter { !it.isPyqVault }
                }
                val pyqWorlds = remember(allWorlds) {
                    allWorlds.filter { it.isPyqVault }
                }
                val selectedWorld = remember(selectedWorldId, allWorlds) {
                    allWorlds.firstOrNull { it.id == selectedWorldId } ?: visibleWorlds.firstOrNull()
                }
                val mistakeQuestions = remember(bank, state.progress.memory) {
                    bank.allQuestions.filter { q ->
                        val m = state.progress.memory[q.id]
                        m != null && m.wrong > 0 && m.box < 3
                    }
                }
                val savedQuestions = remember(bank, state.progress.bookmarks) {
                    bank.allQuestions.filter { q -> q.id in state.progress.bookmarks }
                }

                fun launchFilteredQuiz(
                    title: String,
                    baseQuestions: List<SscQuestion>,
                    filter: String,
                    limit: Int?,
                    level: SafarLevel? = null,
                    shuffle: Boolean = true,
                ) {
                    val base = safarFilterQuestions(baseQuestions, filter, state.progress)
                        .ifEmpty { baseQuestions }
                    val finalLimit = (limit ?: base.size).coerceIn(1, base.size.coerceAtLeast(1))
                    val pool = when {
                        shuffle && finalLimit < base.size -> base.shuffled().take(finalLimit)
                        shuffle -> base.shuffled()
                        else -> base.take(finalLimit)
                    }
                    activeLevel = level
                    lastQuizReplay = title to pool
                    lastLevelSavedId = null
                    pendingQuiz = null
                    viewModel.startFilteredQuiz(
                        title = title,
                        questions = pool,
                        limit = pool.size,
                        shuffle = shuffle,
                    )
                    pushRoute(SafarRoute.QUIZ)
                }

                fun openQuizPicker(
                    title: String,
                    questions: List<SscQuestion>,
                    level: SafarLevel? = null,
                    fullChapterQuestions: List<SscQuestion> = emptyList(),
                ) {
                    if (questions.isEmpty()) return
                    activeNavSheet = SafarNavSheet.NONE
                    pendingQuiz = PendingQuizLaunch(
                        title = title,
                        questions = questions.distinctBy { it.id },
                        level = level,
                        fullChapterQuestions = fullChapterQuestions.distinctBy { it.id },
                    )
                }

                fun openSmartPracticePicker() {
                    val now = System.currentTimeMillis()
                    val due = bank.allQuestions.filter { q ->
                        val srs = state.progress.srsBoxes[q.id]
                        if (srs != null) {
                            srs.nextDueTs <= now
                        } else {
                            val m = state.progress.memory[q.id]
                            m != null && (m.box == 0 || m.wrong > 0)
                        }
                    }.shuffled()
                    val wrong = mistakeQuestions.shuffled()
                    val weakSubjIndices = visibleWorlds.mapNotNull { w ->
                        val st = state.subjectStats[w.subjectIndex]
                        if (st == null || st.attempted == 0) null else w.subjectIndex to st.accuracy
                    }.sortedBy { it.second }.take(2).map { it.first }.toSet()
                    val weakUnseen = bank.allQuestions.filter { q ->
                        q.subjectIndex in weakSubjIndices && q.id !in state.progress.attempts
                    }.shuffled()
                    val remaining = bank.allQuestions.filter { q -> q.id !in state.progress.attempts }.shuffled()
                    val smartPool = (due + wrong + weakUnseen + remaining + bank.allQuestions).distinctBy { it.id }
                    openQuizPicker(title = "⚡ Smart Practice", questions = smartPool)
                }

                val currentNavSection = when (route) {
                    SafarRoute.HOME, SafarRoute.MAP -> SafarNavSheet.NONE
                    SafarRoute.CHAPTER_READ, SafarRoute.SEARCH, SafarRoute.REVISION_NOTES, SafarRoute.MIND_MAP -> SafarNavSheet.READ
                    SafarRoute.MOCK_SETUP, SafarRoute.CUSTOM_QUIZ, SafarRoute.RECALL, SafarRoute.FIXES, SafarRoute.WEAK_HUB, SafarRoute.SAVED_MISTAKES, SafarRoute.PYQ_HUB -> SafarNavSheet.TEST
                    else -> SafarNavSheet.MORE
                }

                val hideNav = route == SafarRoute.QUIZ ||
                    route == SafarRoute.MOCK_EXAM ||
                    route == SafarRoute.LEVEL_END ||
                    route == SafarRoute.FLASHCARDS ||
                    pendingQuiz != null

                val mainContent: @Composable (Modifier) -> Unit = { contentMod ->
                    Box(modifier = contentMod) {
                        when (route) {
                            SafarRoute.HOME -> {
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(activePalette.bg)
                                        .navigationBarsPadding(),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    SafarWebTopBar(
                                        activeTab = activeWebTab,
                                        solvedCount = state.progress.attempts.size,
                                        masteredCount = state.progress.known.size,
                                        totalCount = bank.allQuestions.size,
                                        streakDays = state.studyStreakDays,
                                        isSyncing = state.isSyncingNow,
                                        themeMode = themeMode,
                                        onSelectTab = { activeWebTab = it },
                                        onOpenSavedProgress = {
                                            activeWebTab = SafarWebTab.LIBRARY
                                            librarySubTab = 1
                                        },
                                        onOpenSync = onOpenSettings,
                                        onCycleTheme = { cycleTheme() },
                                        onOpenCustomizer = { showCustomizerDialog = true },
                                    )

                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxWidth(),
                                        contentAlignment = Alignment.TopCenter,
                                    ) {
                                        when (activeWebTab) {
                                            SafarWebTab.HOME -> {
                                                SafarHomeScreen(
                                                    worlds = visibleWorlds,
                                                    starsMap = effectiveStarsMap,
                                                    progress = state.progress,
                                                    totalQuestions = bank.allQuestions.size,
                                                    todayDone = state.overallStats.todayCount,
                                                    streakDays = state.studyStreakDays,
                                                    dueRevisionCount = state.dueRecallCount,
                                                    savedCount = savedQuestions.size,
                                                    mistakeCount = mistakeQuestions.size,
                                                    examDateIso = examDateIso,
                                                    hasUnfinishedQuiz = state.activeQuiz != null && state.activeQuiz?.isFinished == false,
                                                    isSyncing = state.isSyncingNow,
                                                    bank = bank,
                                                    onSmartPractice = { openSmartPracticePicker() },
                                                    onOpenWorld = { w ->
                                                        selectedWorldId = w.id
                                                        pushRoute(SafarRoute.MAP)
                                                    },
                                                    onOpenSubjectRead = { subjIdx ->
                                                        chapterReadInitialSubjectIndex = subjIdx
                                                        pushRoute(SafarRoute.CHAPTER_READ)
                                                    },
                                                    onStartFilteredQuiz = { title, qs ->
                                                        openQuizPicker(title = title, questions = qs)
                                                    },
                                                    onResumeQuiz = { pushRoute(SafarRoute.QUIZ) },
                                                    onOpenDailyRevision = {
                                                        viewModel.navigateTo(SscSubScreen.RECALL)
                                                        pushRoute(SafarRoute.RECALL)
                                                    },
                                                    onOpenMockTest = {
                                                        viewModel.navigateTo(SscSubScreen.DIAG_SETUP)
                                                        pushRoute(SafarRoute.MOCK_SETUP)
                                                    },
                                                    onOpenFixes = {
                                                        viewModel.navigateTo(SscSubScreen.FIXES)
                                                        pushRoute(SafarRoute.FIXES)
                                                    },
                                                    onOpenStudyPlan = { pushRoute(SafarRoute.STUDY_PLAN) },
                                                    onOpenProgress = { pushRoute(SafarRoute.PROGRESS) },
                                                    onOpenSaved = {
                                                        savedOrMistakesIsSaved = true
                                                        pushRoute(SafarRoute.SAVED_MISTAKES)
                                                    },
                                                    onOpenMistakes = {
                                                        savedOrMistakesIsSaved = false
                                                        pushRoute(SafarRoute.SAVED_MISTAKES)
                                                    },
                                                    onOpenPyqHub = { pushRoute(SafarRoute.PYQ_HUB) },
                                                    onOpenBackup = onOpenSettings,
                                                    onOpenCustomQuiz = {
                                                        activeWebTab = SafarWebTab.PRACTICE
                                                    },
                                                    onOpenAiTutor = {
                                                        activeWebTab = SafarWebTab.LIBRARY
                                                        librarySubTab = 3
                                                    },
                                                    onOpenAudit = { pushRoute(SafarRoute.AUDIT) },
                                                )
                                            }

                                            SafarWebTab.READ -> {
                                                Column(
                                                    modifier = Modifier
                                                        .fillMaxSize()
                                                        .widthIn(max = 860.dp),
                                                ) {
                                                    Row(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .horizontalScroll(rememberScrollState())
                                                            .padding(horizontal = 12.dp, vertical = 8.dp),
                                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                    ) {
                                                        SafarToolPill(
                                                            label = "📖 अध्याय",
                                                            highlight = true,
                                                            tag = "read_sub_chapters",
                                                            onClick = {},
                                                        )
                                                        SafarToolPill(
                                                            label = "📒 नोट्स",
                                                            highlight = false,
                                                            tag = "read_sub_notes",
                                                            onClick = {
                                                                mindMapInitialWorldId = null
                                                                pushRoute(SafarRoute.REVISION_NOTES)
                                                            },
                                                        )
                                                        SafarToolPill(
                                                            label = "🧠 Mind Map",
                                                            highlight = false,
                                                            tag = "read_sub_mindmap",
                                                            onClick = {
                                                                mindMapInitialWorldId = null
                                                                pushRoute(SafarRoute.MIND_MAP)
                                                            },
                                                        )
                                                        SafarToolPill(
                                                            label = "🃏 फ़्लैशकार्ड",
                                                            highlight = false,
                                                            tag = "read_sub_flashcards",
                                                            onClick = { pushRoute(SafarRoute.FLASHCARDS) },
                                                        )
                                                        SafarToolPill(
                                                            label = "📄 PDF",
                                                            highlight = false,
                                                            tag = "read_sub_pdf",
                                                            onClick = onOpenPdfLibrary,
                                                        )
                                                    }
                                                    Box(modifier = Modifier.weight(1f)) {
                                                        SafarChapterReadScreen(
                                                            worlds = visibleWorlds,
                                                            bank = bank,
                                                            progress = state.progress,
                                                            lang = state.lang,
                                                            initialSubjectIndex = -1,
                                                            showTopHeader = false,
                                                            onToggleLang = viewModel::toggleLanguage,
                                                            onPracticeChapter = { title, qs ->
                                                                openQuizPicker(title = title, questions = qs)
                                                            },
                                                            onToggleBookmark = viewModel::toggleBookmark,
                                                            onBack = { activeWebTab = SafarWebTab.HOME },
                                                        )
                                                    }
                                                }
                                            }

                                            SafarWebTab.PRACTICE -> {
                                                Column(
                                                    modifier = Modifier
                                                        .fillMaxSize()
                                                        .widthIn(max = 860.dp),
                                                ) {
                                                    Row(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .horizontalScroll(rememberScrollState())
                                                            .padding(horizontal = 12.dp, vertical = 8.dp),
                                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                    ) {
                                                        SafarToolPill(
                                                            label = "🎛️ कस्टम क्विज़",
                                                            highlight = true,
                                                            tag = "prac_sub_custom",
                                                            onClick = {},
                                                        )
                                                        SafarToolPill(
                                                            label = "🏆 100-Marks",
                                                            highlight = false,
                                                            tag = "prac_sub_mock",
                                                            onClick = {
                                                                viewModel.navigateTo(SscSubScreen.DIAG_SETUP)
                                                                pushRoute(SafarRoute.MOCK_SETUP)
                                                            },
                                                        )
                                                        SafarToolPill(
                                                            label = "🚂 RRB PYQ Hub",
                                                            highlight = false,
                                                            tag = "prac_sub_pyq",
                                                            onClick = { pushRoute(SafarRoute.PYQ_HUB) },
                                                        )
                                                        SafarToolPill(
                                                            label = "🔁 रिकॉल (${state.dueRecallCount})",
                                                            highlight = false,
                                                            tag = "prac_sub_recall",
                                                            onClick = {
                                                                viewModel.navigateTo(SscSubScreen.RECALL)
                                                                pushRoute(SafarRoute.RECALL)
                                                            },
                                                        )
                                                        SafarToolPill(
                                                            label = "⚡ स्मार्ट",
                                                            highlight = false,
                                                            tag = "prac_sub_smart",
                                                            onClick = { openSmartPracticePicker() },
                                                        )
                                                    }
                                                    Box(modifier = Modifier.weight(1f)) {
                                                        NayaCustomQuizScreen(state = state, viewModel = viewModel)
                                                    }
                                                }
                                            }

                                            SafarWebTab.LIBRARY -> {
                                                Column(
                                                    modifier = Modifier
                                                        .fillMaxSize()
                                                        .widthIn(max = 860.dp),
                                                ) {
                                                    Row(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .horizontalScroll(rememberScrollState())
                                                            .padding(horizontal = 12.dp, vertical = 8.dp),
                                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                    ) {
                                                        SafarToolPill(
                                                            label = "🔍 खोजें",
                                                            highlight = librarySubTab == 0,
                                                            tag = "lib_sub_search",
                                                            onClick = { librarySubTab = 0 },
                                                        )
                                                        SafarToolPill(
                                                            label = "⭐ सहेजे (${savedQuestions.size})",
                                                            highlight = librarySubTab == 1,
                                                            tag = "lib_sub_saved",
                                                            onClick = { librarySubTab = 1 },
                                                        )
                                                        SafarToolPill(
                                                            label = "🔴 कमज़ोर (${mistakeQuestions.size})",
                                                            highlight = librarySubTab == 2,
                                                            tag = "lib_sub_mistakes",
                                                            onClick = { librarySubTab = 2 },
                                                        )
                                                        SafarToolPill(
                                                            label = "🤖 AI Tutor",
                                                            highlight = librarySubTab == 3,
                                                            tag = "lib_sub_ai",
                                                            onClick = { librarySubTab = 3 },
                                                        )
                                                        SafarToolPill(
                                                            label = "🧰 टूल्स",
                                                            highlight = librarySubTab == 4,
                                                            tag = "lib_sub_tools",
                                                            onClick = { librarySubTab = 4 },
                                                        )
                                                    }
                                                    Box(modifier = Modifier.weight(1f)) {
                                                        when (librarySubTab) {
                                                            0 -> NayaSearchScreen(state = state, viewModel = viewModel)
                                                            1 -> SafarSavedOrMistakesScreen(
                                                                title = "⭐ बुकमार्क",
                                                                questions = savedQuestions,
                                                                bookmarkedIds = state.progress.bookmarks,
                                                                isMistakesMode = false,
                                                                showTopHeader = false,
                                                                isGeneratingAiRescue = false,
                                                                aiRescueError = null,
                                                                onGenerateAiRescue = null,
                                                                onStartQuiz = {
                                                                    openQuizPicker(title = "Saved Quiz", questions = savedQuestions)
                                                                },
                                                                onToggleBookmark = viewModel::toggleBookmark,
                                                                onBack = { librarySubTab = 0 },
                                                            )
                                                            2 -> SafarSavedOrMistakesScreen(
                                                                title = "🔴 कमज़ोर / गलतियाँ",
                                                                questions = mistakeQuestions,
                                                                bookmarkedIds = state.progress.bookmarks,
                                                                isMistakesMode = true,
                                                                showTopHeader = false,
                                                                isGeneratingAiRescue = state.isGeneratingRescue,
                                                                aiRescueError = state.aiGlobalError,
                                                                onGenerateAiRescue = {
                                                                    activeLevel = null
                                                                    viewModel.generateAndLaunchMistakeRescue(mistakeQuestions) {
                                                                        pushRoute(SafarRoute.QUIZ)
                                                                    }
                                                                },
                                                                onStartQuiz = {
                                                                    openQuizPicker(title = "Mistakes Rescue", questions = mistakeQuestions)
                                                                },
                                                                onToggleBookmark = viewModel::toggleBookmark,
                                                                onBack = { librarySubTab = 0 },
                                                            )
                                                            3 -> NayaAiTutorScreen(state = state, viewModel = viewModel)
                                                            else -> LazyColumn(
                                                                modifier = Modifier.fillMaxSize(),
                                                                contentPadding = PaddingValues(14.dp),
                                                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                                            ) {
                                                                val tools = listOf(
                                                                    "📊 प्रगति रिपोर्ट (Progress)" to { pushRoute(SafarRoute.PROGRESS) },
                                                                    "📅 स्टडी प्लान & लक्ष्य" to { pushRoute(SafarRoute.STUDY_PLAN) },
                                                                    "🛠️ 100-Marks Fix Card" to {
                                                                        viewModel.navigateTo(SscSubScreen.FIXES)
                                                                        pushRoute(SafarRoute.FIXES)
                                                                    },
                                                                    "🎯 कमज़ोर प्रश्न Hub" to {
                                                                        viewModel.navigateTo(SscSubScreen.WEAK_HUB)
                                                                        pushRoute(SafarRoute.WEAK_HUB)
                                                                    },
                                                                    "✅ GK क्वालिटी ऑडिट (${state.auditedQuestions.size})" to { pushRoute(SafarRoute.AUDIT) },
                                                                    "📄 PDF किताब व नोट्स" to onOpenPdfLibrary,
                                                                    "🎨 थीम स्टूडियो (${SafarThemeMode.entries.size} Themes)" to { showCustomizerDialog = true },
                                                                    "☁️ क्लाउड Sync & बैकअप" to onOpenSettings,
                                                                )
                                                                items(tools.size) { idx ->
                                                                    val (label, act) = tools[idx]
                                                                    SafarColorPillButton(
                                                                        text = label,
                                                                        bgColor = SafarColors.Card,
                                                                        heightDp = 54,
                                                                        tag = "lib_tool_$idx",
                                                                        onClick = act,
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
                            }

                            SafarRoute.PYQ_HUB -> {
                                SafarPyqHubScreen(
                                    pyqWorlds = pyqWorlds,
                                    bank = bank,
                                    starsMap = effectiveStarsMap,
                                    progress = state.progress,
                                    streakDays = state.studyStreakDays,
                                    onBack = { popRoute() },
                                    onOpenWorld = { w ->
                                        selectedWorldId = w.id
                                        pushRoute(SafarRoute.MAP)
                                    },
                                    onStartFilteredQuiz = { title, qs ->
                                        openQuizPicker(title = title, questions = qs)
                                    },
                                )
                            }

                            SafarRoute.MAP -> {
                                val world = selectedWorld ?: run {
                                    route = SafarRoute.HOME
                                    return@Box
                                }
                                val siblingWorlds = if (world.isPyqVault) pyqWorlds else coreVisibleWorlds
                                SafarMapScreen(
                                    world = world,
                                    starsMap = effectiveStarsMap,
                                    streakDays = state.studyStreakDays,
                                    onBack = { popRoute() },
                                    onSelectLevel = { lvl ->
                                        val fullChQs = bank.byChapter.getOrNull(world.subjectIndex)?.getOrNull(lvl.chapterIndex).orEmpty()
                                        openQuizPicker(
                                            title = "${lvl.chapterTitle} · Level ${lvl.levelNumber}",
                                            questions = lvl.questions,
                                            level = lvl,
                                            fullChapterQuestions = fullChQs,
                                        )
                                    },
                                    onStartSubjectTest = {
                                        val pool = bank.bySubject.getOrNull(world.subjectIndex).orEmpty()
                                        openQuizPicker(
                                            title = "${world.title} Test",
                                            questions = pool,
                                        )
                                    },
                                    onOpenMindMap = {
                                        mindMapInitialWorldId = world.id
                                        pushRoute(SafarRoute.MIND_MAP)
                                    },
                                    onPrevWorld = siblingWorlds.indexOfFirst { it.id == world.id }
                                        .takeIf { it > 0 }
                                        ?.let { idx -> { selectedWorldId = siblingWorlds[idx - 1].id } },
                                    onNextWorld = siblingWorlds.indexOfFirst { it.id == world.id }
                                        .takeIf { it in 0 until siblingWorlds.lastIndex }
                                        ?.let { idx -> { selectedWorldId = siblingWorlds[idx + 1].id } },
                                )
                            }

                            SafarRoute.QUIZ -> {
                                val aq = state.activeQuiz
                                if (aq == null || aq.items.isEmpty()) {
                                    LaunchedEffect(Unit) { popRoute() }
                                } else {
                                    val item = aq.items.getOrNull(aq.currentIndex)
                                    val rawQ = item?.let { bank.byId[it.id] }
                                    val enEntry = item?.let { bank.englishMap[it.id] }
                                    val hasPreloadedEn = enEntry != null && enEntry.prompt.isNotBlank()
                                    val liveDisplayPrompt = when {
                                        item == null -> null
                                        state.lang == "en" && hasPreloadedEn -> enEntry!!.prompt
                                        rawQ != null -> rawQ.prompt
                                        else -> item.prompt
                                    }
                                    val liveDisplayOptions = when {
                                        item == null -> null
                                        state.lang == "en" && enEntry != null && enEntry.options.size == item.options.size && enEntry.options.all(String::isNotBlank) -> enEntry.options
                                        rawQ != null && rawQ.options.size == item.options.size -> rawQ.options
                                        else -> item.options
                                    }
                                    val liveDisplayExplanation = when {
                                        item == null -> null
                                        state.lang == "en" && !enEntry?.explanation.isNullOrBlank() -> enEntry!!.explanation
                                        rawQ != null && rawQ.explanation.isNotBlank() -> rawQ.explanation
                                        else -> item.explanation
                                    }
                                    val secPrompt = if (item != null && state.lang == "bi" && hasPreloadedEn) {
                                        val cand = enEntry!!.prompt.trim()
                                        if (cand.equals(liveDisplayPrompt?.trim(), ignoreCase = true)) null else cand
                                    } else null
                                    val secOptions = if (item != null && state.lang == "bi" && enEntry != null && enEntry.options.size == item.options.size && enEntry.options.all(String::isNotBlank)) {
                                        enEntry.options
                                    } else null

                                    val activeDepth = item?.let { state.aiExplainActiveDepth[it.id] } ?: "simple"
                                    val aiCard = item?.let {
                                        state.progress.aiExplainCache[it.id]?.get(activeDepth)
                                            ?: state.progress.aiExplainCache[it.id]?.get("simple")
                                            ?: state.progress.aiExplainCache[it.id]?.get("deep")
                                    }
                                    val loadingKey = item?.let { "${it.id}:$activeDepth" }
                                    val ntpcMcq = item?.let { state.ntpcUpgradedMcqs[it.id] }
                                    SafarQuizScreen(
                                        session = aq,
                                        lang = state.lang,
                                        isBookmarked = item != null && item.id in state.progress.bookmarks,
                                        displayPrompt = liveDisplayPrompt,
                                        displayOptions = liveDisplayOptions,
                                        displayExplanation = liveDisplayExplanation,
                                        secondaryPrompt = secPrompt,
                                        secondaryOptions = secOptions,
                                        hasPairedTranslation = hasPreloadedEn,
                                        activeDepth = activeDepth,
                                        aiCard = aiCard,
                                        isAiLoading = loadingKey != null && loadingKey in state.aiExplainLoadingIds,
                                        aiError = item?.let { state.aiExplainErrors[it.id] },
                                        ntpcUpgradeMcq = ntpcMcq,
                                        isNtpcUpgrading = item != null && item.id in state.ntpcUpgradingIds,
                                        ntpcUpgradeError = item?.let { state.ntpcUpgradeErrors[it.id] },
                                        isNtpcSaved = item != null && viewModel.isAiMcqSavedInQuiz(item.id, ntpcMcq),
                                        auditResult = item?.let { state.auditedQuestions[it.id] },
                                        isAuditing = item != null && item.id in state.auditingQuestionIds,
                                        auditError = item?.let { state.auditErrors[it.id] },
                                        wrongReason = item?.let { wrongReasons[it.id].orEmpty() }.orEmpty(),
                                        onSetWrongReason = { qid, reason -> setWrongReason(qid, reason) },
                                        onCycleTheme = { cycleTheme() },
                                        onSaveAndExit = { pushRoute(SafarRoute.HOME) },
                                        onBackToMap = {
                                            viewModel.exitQuiz()
                                            popRoute()
                                        },
                                        onToggleBookmark = viewModel::toggleBookmark,
                                        onToggleLang = viewModel::toggleLanguage,
                                        onTranslateAi = {},
                                        onSelectOption = { origIdx ->
                                            if (!aq.answered) viewModel.answerQuizOption(origIdx)
                                        },
                                        onAskAi = { qi, depth, force -> viewModel.requestAiExplain(qi, depth = depth, forceRefresh = force) },
                                        onUpgradeNtpc = viewModel::upgradeQuizItemToNtpc2026,
                                        onSaveNtpcMcq = { qi, mcq ->
                                            viewModel.saveAiMcqToQuizBank(qi.id, qi.si, qi.gi, qi.isComp, mcq)
                                        },
                                        onAskTutorFollowUp = { qi, chosenOrig ->
                                            viewModel.askTutorAboutQuestion(qi, chosenOrig)
                                            pushRoute(SafarRoute.AI_TUTOR)
                                        },
                                        onAuditQuestion = { qi -> viewModel.auditQuizItemById(qi.id) },
                                        onPrev = viewModel::prevQuizQuestion,
                                        onSkipOrNext = {
                                            if (aq.answered) viewModel.nextQuizQuestion() else viewModel.skipQuizQuestion()
                                        },
                                        onNext = viewModel::nextQuizQuestion,
                                    )
                                }
                            }

                            SafarRoute.LEVEL_END -> {
                                val aq = state.activeQuiz
                                val world = selectedWorld
                                val lvl = activeLevel
                                val nextLvl = if (world != null && lvl != null) {
                                    val idx = world.levels.indexOfFirst { it.id == lvl.id }
                                    if (idx >= 0) world.levels.getOrNull(idx + 1) else null
                                } else null
                                val weakChapters = remember(aq?.wrongIds, bank) {
                                    val counts = LinkedHashMap<String, Int>()
                                    aq?.wrongIds.orEmpty().forEach { qid ->
                                        val q = bank.byId[qid] ?: return@forEach
                                        val chName = bank.subjects.getOrNull(q.subjectIndex)
                                            ?.chapters?.getOrNull(q.chapterIndex)?.name
                                            ?: q.sectionLabel.ifBlank { "Other" }
                                        counts[chName] = (counts[chName] ?: 0) + 1
                                    }
                                    counts.entries.sortedByDescending { it.value }.take(3).map { it.key to it.value }
                                }
                                SafarLevelEndScreen(
                                    title = aq?.title ?: (lvl?.chapterTitle ?: "लेवल पूरा"),
                                    correct = aq?.correctCount ?: 0,
                                    total = aq?.items?.size ?: 0,
                                    stars = lastLevelStars,
                                    hasNextLevel = nextLvl != null,
                                    isLevelQuiz = lvl != null,
                                    wrongCount = aq?.wrongIds?.size ?: 0,
                                    weakChapters = weakChapters,
                                    onNextLevel = {
                                        if (nextLvl != null) {
                                            val fullCh = world?.let { bank.byChapter.getOrNull(it.subjectIndex)?.getOrNull(nextLvl.chapterIndex).orEmpty() }.orEmpty()
                                            openQuizPicker("${nextLvl.chapterTitle} · Level ${nextLvl.levelNumber}", nextLvl.questions, nextLvl, fullCh)
                                        } else popRoute()
                                    },
                                    onRetryWrong = if ((aq?.wrongIds?.size ?: 0) > 0) {
                                        {
                                            viewModel.retryWrongFromQuiz()
                                            pushRoute(SafarRoute.QUIZ)
                                        }
                                    } else null,
                                    onPlayAgain = {
                                        val replay = lastQuizReplay
                                        if (lvl != null) {
                                            val fullCh = world?.let { bank.byChapter.getOrNull(it.subjectIndex)?.getOrNull(lvl.chapterIndex).orEmpty() }.orEmpty()
                                            openQuizPicker("${lvl.chapterTitle} · Level ${lvl.levelNumber}", lvl.questions, lvl, fullCh)
                                        } else if (replay != null && replay.second.isNotEmpty()) {
                                            openQuizPicker(replay.first, replay.second)
                                        } else {
                                            popRoute()
                                        }
                                    },
                                    onBackToMap = {
                                        viewModel.exitQuiz()
                                        route = if (selectedWorld != null) SafarRoute.MAP else SafarRoute.HOME
                                        routeStack = if (route == SafarRoute.MAP) listOf(SafarRoute.HOME) else emptyList()
                                    },
                                )
                            }

                            SafarRoute.FLASHCARDS -> {
                                SafarFlashcardsScreen(
                                    worlds = visibleWorlds,
                                    bank = bank,
                                    progress = state.progress,
                                    lang = state.lang,
                                    onToggleLang = viewModel::toggleLanguage,
                                    onRecordResult = { qid, ok ->
                                        viewModel.recordInlinePracticeAttempt(qid, ok)
                                    },
                                    onBack = { popRoute() },
                                )
                            }

                            SafarRoute.CHAPTER_READ -> {
                                SafarChapterReadScreen(
                                    worlds = visibleWorlds,
                                    bank = bank,
                                    progress = state.progress,
                                    lang = state.lang,
                                    initialSubjectIndex = chapterReadInitialSubjectIndex,
                                    onToggleLang = viewModel::toggleLanguage,
                                    onPracticeChapter = { title, qs ->
                                        openQuizPicker(title = title, questions = qs)
                                    },
                                    onToggleBookmark = viewModel::toggleBookmark,
                                    onBack = {
                                        chapterReadInitialSubjectIndex = -1
                                        popRoute()
                                    },
                                )
                            }

                            SafarRoute.MORE -> {
                                val tiles = listOf(
                                    SafarFeatureTile("Chapter Read", "अध्याय-वार पढ़ें", "feat_read") {
                                        pushRoute(SafarRoute.CHAPTER_READ)
                                    },
                                    SafarFeatureTile("Flashcards", "तेज़ रिवीज़न कार्ड", "feat_cards") {
                                        pushRoute(SafarRoute.FLASHCARDS)
                                    },
                                    SafarFeatureTile("Mock Test", "असली परीक्षा नियम", "feat_mock") {
                                        viewModel.navigateTo(SscSubScreen.DIAG_SETUP)
                                        pushRoute(SafarRoute.MOCK_SETUP)
                                    },
                                    SafarFeatureTile("Fix Mistakes", "${state.progress.fixPack?.pendingCount ?: 0} बाकी", "feat_fixes") {
                                        viewModel.navigateTo(SscSubScreen.FIXES)
                                        pushRoute(SafarRoute.FIXES)
                                    },
                                    SafarFeatureTile("AI Tutor", "योजना व प्रश्न पूछें", "feat_ai") {
                                        viewModel.navigateTo(SscSubScreen.AI_TUTOR)
                                        pushRoute(SafarRoute.AI_TUTOR)
                                    },
                                    SafarFeatureTile("Recall Cards", "${state.dueRecallCount} due", "feat_recall") {
                                        viewModel.navigateTo(SscSubScreen.RECALL)
                                        pushRoute(SafarRoute.RECALL)
                                    },
                                    SafarFeatureTile("Weak Questions", "${state.overallStats.weakCount} सुधारें", "feat_weak") {
                                        viewModel.navigateTo(SscSubScreen.WEAK_HUB)
                                        pushRoute(SafarRoute.WEAK_HUB)
                                    },
                                    SafarFeatureTile("Custom Quiz", "अपना टेस्ट बनाएँ", "feat_custom") {
                                        viewModel.navigateTo(SscSubScreen.CUSTOM_QUIZ)
                                        pushRoute(SafarRoute.CUSTOM_QUIZ)
                                    },
                                    SafarFeatureTile("Search", "सभी सवाल खोजें", "feat_search") {
                                        viewModel.navigateTo(SscSubScreen.SEARCH)
                                        pushRoute(SafarRoute.SEARCH)
                                    },
                                    SafarFeatureTile("Mind Map", "सभी विषय · फ़ैक्ट्स व Extra Qs", "feat_mindmap") {
                                        mindMapInitialWorldId = null
                                        pushRoute(SafarRoute.MIND_MAP)
                                    },
                                    SafarFeatureTile("GK Audit", "${state.auditedQuestions.size} AI Audited · क्वालिटी चेक", "feat_audit") {
                                        pushRoute(SafarRoute.AUDIT)
                                    },
                                    SafarFeatureTile("PDF Reader", "किताब व नोट्स", "feat_pdf", onOpenPdfLibrary),
                                    SafarFeatureTile("Settings & Sync", "क्लाउड व बैकअप", "feat_settings", onOpenSettings),
                                )
                                SafarMoreFeaturesScreen(tiles = tiles, onBack = { popRoute() })
                            }

                            SafarRoute.STUDY_PLAN -> {
                                val weakWorlds = visibleWorlds.mapNotNull { w ->
                                    val st = state.subjectStats[w.subjectIndex] ?: return@mapNotNull null
                                    if (st.attempted == 0) null else w to st.accuracy
                                }.sortedBy { it.second }.take(5)
                                SafarStudyPlanScreen(
                                    examDateIso = examDateIso,
                                    todayDone = state.overallStats.todayCount,
                                    dailyTarget = 50,
                                    dueRevisionCount = state.dueRecallCount,
                                    weakWorlds = weakWorlds,
                                    aiPlan = state.progress.aiPlan,
                                    isGeneratingPlan = state.isGeneratingPlan,
                                    aiPlanError = state.aiGlobalError,
                                    onGenerateAiPlan = viewModel::generateDailyPlan,
                                    onOpenAiPlanBlock = { block ->
                                        when (block.mode) {
                                            "fixes" -> {
                                                viewModel.navigateTo(SscSubScreen.FIXES)
                                                pushRoute(SafarRoute.FIXES)
                                            }
                                            "diag_100" -> {
                                                viewModel.navigateTo(SscSubScreen.DIAG_SETUP)
                                                pushRoute(SafarRoute.MOCK_SETUP)
                                            }
                                            "read_facts" -> {
                                                val w = allWorlds.firstOrNull { it.subjectIndex == block.subjectIndex }
                                                mindMapInitialWorldId = w?.id
                                                pushRoute(SafarRoute.MIND_MAP)
                                            }
                                            "easy_boost" -> {
                                                viewModel.startSmartMixedQuiz("easy_boost", 20)
                                                pushRoute(SafarRoute.QUIZ)
                                            }
                                            else -> {
                                                viewModel.startSmartMixedQuiz("weak", 20)
                                                pushRoute(SafarRoute.QUIZ)
                                            }
                                        }
                                    },
                                    onSaveExamDate = { iso ->
                                        examDateIso = iso
                                        scope.launch { progressStore.saveSafarExamDate(iso) }
                                    },
                                    onStartDueRevision = {
                                        viewModel.startDueRecall(20)
                                        pushRoute(SafarRoute.RECALL)
                                    },
                                    onOpenWorld = { w ->
                                        selectedWorldId = w.id
                                        pushRoute(SafarRoute.MAP)
                                    },
                                    onBack = { popRoute() },
                                )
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
                                    worlds = visibleWorlds,
                                    subjectStats = state.subjectStats,
                                    starsMap = effectiveStarsMap,
                                    progress = state.progress,
                                    onOpenWorld = { w ->
                                        selectedWorldId = w.id
                                        pushRoute(SafarRoute.MAP)
                                    },
                                    onOpenWeakHub = {
                                        viewModel.navigateTo(SscSubScreen.WEAK_HUB)
                                        pushRoute(SafarRoute.WEAK_HUB)
                                    },
                                    onOpenAiPlan = { pushRoute(SafarRoute.STUDY_PLAN) },
                                    onBack = { popRoute() },
                                )
                            }

                            SafarRoute.REVISION_NOTES, SafarRoute.MIND_MAP -> {
                                SafarMindMapScreen(
                                    worlds = allWorlds,
                                    initialWorldId = mindMapInitialWorldId,
                                    bank = bank,
                                    progress = state.progress,
                                    generatingChapKey = state.isGeneratingChapKey,
                                    aiMindMaps = state.aiMindMaps,
                                    generatingMindMapKey = state.isGeneratingMindMapKey,
                                    aiMindMapError = state.aiMindMapError,
                                    onStartQuiz = { title, qs ->
                                        openQuizPicker(title = title, questions = qs)
                                    },
                                    onStartAiMcqsQuiz = { title, mcqs, si, gi, isComp ->
                                        activeLevel = null
                                        viewModel.launchAiMcqsQuiz(title, mcqs, si, gi, isComp)
                                        pushRoute(SafarRoute.QUIZ)
                                    },
                                    onGenerateAiPack = viewModel::generateChapterLabPack,
                                    onGenerateAiMindMap = viewModel::generateAiMindMap,
                                    onDismissMindMapError = viewModel::clearAiMindMapError,
                                    onSaveAiMcq = viewModel::saveAiMcqToQuizBank,
                                    onBack = { popRoute() },
                                )
                            }

                            SafarRoute.SAVED_MISTAKES -> {
                                val list = if (savedOrMistakesIsSaved) savedQuestions else mistakeQuestions
                                SafarSavedOrMistakesScreen(
                                    title = if (savedOrMistakesIsSaved) "Saved" else "Mistakes",
                                    questions = list,
                                    bookmarkedIds = state.progress.bookmarks,
                                    isMistakesMode = !savedOrMistakesIsSaved,
                                    isGeneratingAiRescue = state.isGeneratingRescue,
                                    aiRescueError = if (!savedOrMistakesIsSaved) state.aiGlobalError else null,
                                    onGenerateAiRescue = if (!savedOrMistakesIsSaved) {
                                        {
                                            activeLevel = null
                                            viewModel.generateAndLaunchMistakeRescue(list) {
                                                pushRoute(SafarRoute.QUIZ)
                                            }
                                        }
                                    } else null,
                                    onStartQuiz = {
                                        val replayTitle = if (savedOrMistakesIsSaved) "Saved Quiz" else "Mistakes Rescue"
                                        openQuizPicker(title = replayTitle, questions = list)
                                    },
                                    onToggleBookmark = viewModel::toggleBookmark,
                                    onBack = { popRoute() },
                                )
                            }

                            SafarRoute.MOCK_SETUP -> SafarSubWrapper("Mock Test", { popRoute() }) {
                                NayaDiag100SetupScreen(state = state, viewModel = viewModel)
                            }
                            SafarRoute.MOCK_EXAM -> Column(
                                Modifier.fillMaxSize().background(activePalette.bg).statusBarsPadding()
                            ) {
                                NayaDiag100ExamScreen(state = state, viewModel = viewModel)
                            }
                            SafarRoute.MOCK_REPORT -> SafarSubWrapper("Mock Report", { popRoute() }) {
                                NayaDiag100ReportScreen(state = state, viewModel = viewModel)
                            }
                            SafarRoute.FIXES -> SafarSubWrapper("Fix Mistakes", { popRoute() }) {
                                NayaFixesScreen(state = state, viewModel = viewModel)
                            }
                            SafarRoute.SEARCH -> SafarSubWrapper("Search", { popRoute() }) {
                                NayaSearchScreen(state = state, viewModel = viewModel)
                            }
                            SafarRoute.RECALL -> SafarSubWrapper("Daily Revision", { popRoute() }) {
                                NayaRecallScreen(state = state, viewModel = viewModel)
                            }
                            SafarRoute.WEAK_HUB -> SafarSubWrapper("Weak Questions", { popRoute() }) {
                                NayaWeakHubScreen(state = state, viewModel = viewModel)
                            }
                            SafarRoute.CUSTOM_QUIZ -> SafarSubWrapper("Custom Quiz", { popRoute() }) {
                                NayaCustomQuizScreen(state = state, viewModel = viewModel)
                            }
                            SafarRoute.AI_TUTOR -> SafarSubWrapper("AI Tutor", { popRoute() }) {
                                NayaAiTutorScreen(state = state, viewModel = viewModel)
                            }
                            SafarRoute.AUDIT -> SafarAuditScreen(
                                bank = bank,
                                auditedQuestions = state.auditedQuestions,
                                auditingQuestionIds = state.auditingQuestionIds,
                                auditErrors = state.auditErrors,
                                isBatchAuditing = state.isBatchAuditing,
                                batchAuditDone = state.batchAuditDone,
                                batchAuditTotal = state.batchAuditTotal,
                                onAuditSingle = viewModel::auditQuestion,
                                onRunBatchAudit = viewModel::runBatchAudit,
                                onCancelBatch = viewModel::cancelBatchAudit,
                                onPracticeAudited = { si ->
                                    viewModel.launchAuditedQuiz(si)
                                    pushRoute(SafarRoute.QUIZ)
                                },
                                onPracticeFlagged = { title, qs ->
                                    activeLevel = null
                                    viewModel.startFilteredQuiz(title = title, questions = qs, limit = qs.size)
                                    pushRoute(SafarRoute.QUIZ)
                                },
                                onBack = { popRoute() },
                            )
                        }
                    }
                }

                // Clean full-screen Web shell when on HOME (4 Web TopTabs handle Read/Practice/Library);
                // keep floating pill nav ONLY on secondary screens when desired? No — Web interface has NO bottom pill overlay blocking content!
                mainContent(Modifier.fillMaxSize())

                if (showCustomizerDialog) {
                    SafarCustomizerDialog(
                        themeMode = themeMode,
                        accentPreset = accentPreset,
                        zoom = zoom,
                        lang = state.lang,
                        onSelectTheme = { setTheme(it) },
                        onSelectAccent = { setAccent(it) },
                        onSetZoom = { next ->
                            val clamped = next.coerceIn(0.8f, 1.5f)
                            zoom = clamped
                            uiPrefs.edit().putFloat("zoom", clamped).apply()
                        },
                        onSelectLang = { viewModel.setLanguage(it) },
                        onResetDefault = {
                            setAccent(SafarAccentPreset.DEFAULT)
                            setTheme(SafarThemeMode.DARK)
                            zoom = 1.0f
                            uiPrefs.edit().putFloat("zoom", 1.0f).apply()
                        },
                        onOpenPdf = onOpenPdfLibrary,
                        onOpenSync = onOpenSettings,
                        onDismiss = { showCustomizerDialog = false },
                    )
                }

                // Universal pre-quiz filter selector shown BEFORE EVERY quiz starts
                pendingQuiz?.let { req ->
                    var selectedDiff by remember(req) { mutableStateOf("all") }
                    val easyC = remember(req.questions) { req.questions.count { it.level == "easy" } }
                    val modC = remember(req.questions) { req.questions.count { it.level == "mod" } }
                    val hardC = remember(req.questions) { req.questions.count { it.level == "hard" } }
                    val diffPool = remember(req.questions, selectedDiff) {
                        if (selectedDiff == "all") req.questions else req.questions.filter { it.level == selectedDiff }
                    }
                    val allC = diffPool.size
                    val freshC = diffPool.count { safarQuestionStatus(it.id, state.progress) == SafarQuestionStatus.FRESH }
                    val wrongC = diffPool.count { safarQuestionStatus(it.id, state.progress) == SafarQuestionStatus.WRONG }
                    val knownC = diffPool.count { safarQuestionStatus(it.id, state.progress) == SafarQuestionStatus.KNOWN }
                    val fullChCount = req.fullChapterQuestions.size
                    Box(modifier = Modifier.fillMaxSize().zIndex(30f)) {
                        SafarQuizFilterOverlay(
                            levelTitle = req.title,
                            allCount = allC,
                            freshCount = freshC,
                            wrongCount = wrongC,
                            knownCount = knownC,
                            fullChapterCount = fullChCount,
                            initialPickCount = pickCountStr,
                            selectedDifficulty = selectedDiff,
                            easyCount = easyC,
                            modCount = modC,
                            hardCount = hardC,
                            onSelectDifficulty = { selectedDiff = it },
                            onPickCustom = { mode, limit, shuffle ->
                                val savedStr = if (limit >= allC && mode == "all") "सभी" else limit.toString()
                                pickCountStr = savedStr
                                uiPrefs.edit().putString("ms_n", savedStr).apply()
                                launchFilteredQuiz(
                                    title = req.title,
                                    baseQuestions = diffPool,
                                    filter = mode,
                                    limit = limit,
                                    level = req.level,
                                    shuffle = shuffle,
                                )
                            },
                            onPick = { mode, limit ->
                                val savedStr = if (limit >= allC && mode == "all") "सभी" else limit.toString()
                                pickCountStr = savedStr
                                uiPrefs.edit().putString("ms_n", savedStr).apply()
                                launchFilteredQuiz(
                                    title = req.title,
                                    baseQuestions = diffPool,
                                    filter = mode,
                                    limit = limit,
                                    level = req.level,
                                )
                            },
                            onPlayFullChapter = if (fullChCount > req.questions.size) {
                                {
                                    openQuizPicker(
                                        title = "📚 पूरा अध्याय (${req.level?.chapterTitle ?: req.title})",
                                        questions = req.fullChapterQuestions,
                                    )
                                }
                            } else null,
                            onDismiss = { pendingQuiz = null },
                        )
                    }
                }

                if (showWebUrlDialog) {
                    AlertDialog(
                        onDismissRequest = { showWebUrlDialog = false },
                        containerColor = activePalette.card,
                        titleContentColor = activePalette.ink,
                        textContentColor = activePalette.muted,
                        title = { Text("🌐 Web App Link सेट करें", fontWeight = FontWeight.Black) },
                        text = {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    "अपना Web App लिंक डालें — यह सीधे बाहर Google Chrome में खुलेगा।",
                                    fontSize = 13.5.sp,
                                )
                                OutlinedTextField(
                                    value = webUrlDraft,
                                    onValueChange = {
                                        webUrlDraft = it
                                        webUrlErr = null
                                    },
                                    placeholder = { Text("https://username.github.io/repo/", color = activePalette.muted) },
                                    singleLine = true,
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedContainerColor = activePalette.pill,
                                        unfocusedContainerColor = activePalette.pill,
                                        focusedBorderColor = activePalette.accent,
                                        unfocusedBorderColor = activePalette.border,
                                        focusedTextColor = activePalette.ink,
                                        unfocusedTextColor = activePalette.ink,
                                        cursorColor = activePalette.accent,
                                    ),
                                )
                                if (!webUrlErr.isNullOrBlank()) {
                                    Text(webUrlErr!!, color = activePalette.badOutline, fontSize = 12.sp)
                                }
                            }
                        },
                        confirmButton = {
                            TextButton(
                                onClick = {
                                    val clean = webUrlDraft.trim()
                                    if (clean.startsWith("https://") || clean.startsWith("http://")) {
                                        uiPrefs.edit().putString("web_app_url", clean).apply()
                                        showWebUrlDialog = false
                                        launchExternalBrowser(clean)
                                    } else {
                                        webUrlErr = "कृपया https:// से शुरू होने वाला सही लिंक डालें।"
                                    }
                                }
                            ) {
                                Text("Save & Open ↗", color = activePalette.accent, fontWeight = FontWeight.Bold)
                            }
                        },
                        dismissButton = {
                            TextButton(onClick = { showWebUrlDialog = false }) {
                                Text("रद्द करें", color = activePalette.ink)
                            }
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun SafarDesktopRail(
    activeSheet: SafarNavSheet,
    currentSection: SafarNavSheet = SafarNavSheet.NONE,
    onBack: () -> Unit,
    onHome: () -> Unit,
    onToggleSheet: (SafarNavSheet) -> Unit,
) {
    val highlightTab = if (activeSheet != SafarNavSheet.NONE) activeSheet else currentSection
    Surface(
        color = SafarColors.Card,
        border = BorderStroke(1.dp, SafarColors.Border),
        modifier = Modifier
            .width(84.dp)
            .fillMaxHeight(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(vertical = 16.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            RailBtn(label = null, isBack = true, selected = false, onClick = onBack, tag = "rail_back")
            Spacer(Modifier.height(6.dp))
            RailBtn(label = "Home", isBack = false, selected = highlightTab == SafarNavSheet.NONE, onClick = onHome, tag = "rail_home")
            RailBtn(label = "Read", isBack = false, selected = highlightTab == SafarNavSheet.READ, onClick = { onToggleSheet(SafarNavSheet.READ) }, tag = "rail_read")
            RailBtn(label = "Test", isBack = false, selected = highlightTab == SafarNavSheet.TEST, onClick = { onToggleSheet(SafarNavSheet.TEST) }, tag = "rail_test")
            RailBtn(label = "More", isBack = false, selected = highlightTab == SafarNavSheet.MORE, onClick = { onToggleSheet(SafarNavSheet.MORE) }, tag = "rail_more")
        }
    }
}

@Composable
private fun RailBtn(
    label: String?,
    isBack: Boolean,
    selected: Boolean,
    onClick: () -> Unit,
    tag: String,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .height(50.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) SafarColors.SelBg else Color.Transparent)
            .clickable(onClick = onClick)
            .testTag(tag),
        contentAlignment = Alignment.Center,
    ) {
        if (isBack) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                contentDescription = "Back",
                tint = SafarColors.Ink,
                modifier = Modifier.size(24.dp),
            )
        } else if (label != null) {
            Text(
                text = label,
                color = if (selected) SafarColors.Accent else SafarColors.Ink,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
            )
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
