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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material3.AlertDialog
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

    // Exact v32 theme (Dark / Light / Sepia), persisted under "ms_theme"
    var themeMode by remember {
        val initial = SafarThemeMode.fromKey(uiPrefs.getString("ms_theme", "dark"))
        SafarColors.applyTheme(initial)
        mutableStateOf(initial)
    }
    var pickCountStr by remember {
        mutableStateOf(uiPrefs.getString("ms_n", "20").orEmpty().ifBlank { "20" })
    }
    var wrongReasons by remember {
        mutableStateOf(loadWrongReasons(uiPrefs.getString("ms_why", null)))
    }
    var activeNavSheet by remember { mutableStateOf(SafarNavSheet.NONE) }

    fun setTheme(mode: SafarThemeMode) {
        themeMode = mode
        SafarColors.applyTheme(mode)
        uiPrefs.edit().putString("ms_theme", mode.key).apply()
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
    var skipFilterPopup by remember { mutableStateOf(uiPrefs.getBoolean("skip_filter_popup", false)) }
    var starsMap by remember { mutableStateOf<Map<String, Int>>(emptyMap()) }
    var examDateIso by remember { mutableStateOf("") }
    var selectedWorldId by remember { mutableStateOf<String?>(null) }
    var mindMapInitialWorldId by remember { mutableStateOf<String?>(null) }
    var pendingLevel by remember { mutableStateOf<SafarLevel?>(null) }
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
        if (activeNavSheet != SafarNavSheet.NONE) {
            activeNavSheet = SafarNavSheet.NONE
            return true
        }
        if (pendingLevel != null) {
            pendingLevel = null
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
        enabled = activeNavSheet != SafarNavSheet.NONE ||
            pendingLevel != null ||
            route != SafarRoute.HOME ||
            onExitToShell != null
    ) {
        popRoute()
    }

    val activePalette = SafarPalettes.forMode(themeMode)
    val effectivePalette = overridePalette ?: remember(themeMode) { buildSafarNayaPalette(activePalette) }

    SafarTheme(zoom = zoom, themeMode = themeMode) {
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

                fun launchFilteredLevel(lvl: SafarLevel, filter: String, limit: Int? = null) {
                    val base = safarFilterQuestions(lvl.questions, filter, state.progress)
                        .ifEmpty { lvl.questions }
                    val finalLimit = (limit ?: base.size).coerceIn(1, base.size.coerceAtLeast(1))
                    val pool = if (finalLimit < base.size) base.shuffled().take(finalLimit) else base
                    activeLevel = lvl
                    lastQuizReplay = "${lvl.chapterTitle} · L${lvl.levelNumber}" to pool
                    lastLevelSavedId = null
                    pendingLevel = null
                    viewModel.startFilteredQuiz(
                        title = "${lvl.chapterTitle} · L${lvl.levelNumber}",
                        questions = pool,
                        limit = pool.size,
                    )
                    pushRoute(SafarRoute.QUIZ)
                }

                fun launchFullChapter(lvl: SafarLevel) {
                    val world = selectedWorld
                    val chQs = if (world != null) {
                        bank.byChapter.getOrNull(world.subjectIndex)?.getOrNull(lvl.chapterIndex).orEmpty()
                    } else emptyList()
                    val pool = chQs.ifEmpty { lvl.questions }
                    activeLevel = null
                    lastQuizReplay = "📚 ${lvl.chapterTitle} (${pool.size}Q)" to pool
                    pendingLevel = null
                    viewModel.startFilteredQuiz(
                        title = "📚 ${lvl.chapterTitle} (${pool.size}Q)",
                        questions = pool,
                        limit = pool.size,
                    )
                    pushRoute(SafarRoute.QUIZ)
                }

                fun launchSmartPractice() {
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
                    val smartPool = (due.take(8) + wrong.take(6) + weakUnseen.take(6) + remaining + bank.allQuestions)
                        .distinctBy { it.id }
                        .take(20)
                    if (smartPool.isNotEmpty()) {
                        activeLevel = null
                        lastQuizReplay = "⚡ Smart Practice" to smartPool
                        viewModel.startFilteredQuiz(
                            title = "⚡ Smart Practice",
                            questions = smartPool,
                            limit = smartPool.size,
                        )
                        pushRoute(SafarRoute.QUIZ)
                    }
                }

                val hideNav = route == SafarRoute.QUIZ ||
                    route == SafarRoute.MOCK_EXAM ||
                    route == SafarRoute.LEVEL_END ||
                    route == SafarRoute.FLASHCARDS ||
                    pendingLevel != null

                val mainContent: @Composable (Modifier) -> Unit = { contentMod ->
                    Box(modifier = contentMod) {
                        when (route) {
                            SafarRoute.HOME -> {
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
                                    onSmartPractice = { launchSmartPractice() },
                                    onOpenWorld = { w ->
                                        selectedWorldId = w.id
                                        pushRoute(SafarRoute.MAP)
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
                                    onOpenStudyPlan = { pushRoute(SafarRoute.STUDY_PLAN) },
                                    onOpenProgress = { pushRoute(SafarRoute.PROGRESS) },
                                    onOpenRevisionNotes = {
                                        mindMapInitialWorldId = null
                                        pushRoute(SafarRoute.REVISION_NOTES)
                                    },
                                    onOpenFlashcards = { pushRoute(SafarRoute.FLASHCARDS) },
                                    onOpenSaved = {
                                        savedOrMistakesIsSaved = true
                                        pushRoute(SafarRoute.SAVED_MISTAKES)
                                    },
                                    onOpenMistakes = {
                                        savedOrMistakesIsSaved = false
                                        pushRoute(SafarRoute.SAVED_MISTAKES)
                                    },
                                    onOpenSync = onOpenSettings,
                                    onOpenBackup = onOpenSettings,
                                )
                            }

                            SafarRoute.MAP -> {
                                val world = selectedWorld ?: run {
                                    route = SafarRoute.HOME
                                    return@Box
                                }
                                SafarMapScreen(
                                    world = world,
                                    starsMap = effectiveStarsMap,
                                    streakDays = state.studyStreakDays,
                                    askFilterEnabled = !skipFilterPopup,
                                    onToggleAskFilter = {
                                        val nextSkip = !skipFilterPopup
                                        skipFilterPopup = nextSkip
                                        uiPrefs.edit().putBoolean("skip_filter_popup", nextSkip).apply()
                                    },
                                    onBack = { popRoute() },
                                    onSelectLevel = { lvl ->
                                        val wrongC = lvl.questions.count { safarQuestionStatus(it.id, state.progress) == SafarQuestionStatus.WRONG }
                                        val knownC = lvl.questions.count { safarQuestionStatus(it.id, state.progress) == SafarQuestionStatus.KNOWN }
                                        if (skipFilterPopup || (wrongC == 0 && knownC == 0)) {
                                            launchFilteredLevel(lvl, "all")
                                        } else {
                                            pendingLevel = lvl
                                        }
                                    },
                                    onStartSubjectTest = { chosenLimit ->
                                        val pool = bank.bySubject.getOrNull(world.subjectIndex).orEmpty()
                                        val pickedLimit = chosenLimit.coerceIn(1, pool.size.coerceAtLeast(1))
                                        activeLevel = null
                                        lastQuizReplay = "${world.title} Test ($pickedLimit Q)" to pool
                                        viewModel.startFilteredQuiz(
                                            title = "${world.title} Test (${pickedLimit}Q)",
                                            questions = pool.shuffled(),
                                            limit = pickedLimit,
                                        )
                                        pushRoute(SafarRoute.QUIZ)
                                    },
                                    onOpenMindMap = {
                                        mindMapInitialWorldId = world.id
                                        pushRoute(SafarRoute.MIND_MAP)
                                    },
                                    onPrevWorld = visibleWorlds.indexOfFirst { it.id == world.id }
                                        .takeIf { it > 0 }
                                        ?.let { idx -> { selectedWorldId = visibleWorlds[idx - 1].id } },
                                    onNextWorld = visibleWorlds.indexOfFirst { it.id == world.id }
                                        .takeIf { it in 0 until visibleWorlds.lastIndex }
                                        ?.let { idx -> { selectedWorldId = visibleWorlds[idx + 1].id } },
                                )
                            }

                            SafarRoute.QUIZ -> {
                                val aq = state.activeQuiz
                                if (aq == null || aq.items.isEmpty()) {
                                    LaunchedEffect(Unit) { popRoute() }
                                } else {
                                    val item = aq.items.getOrNull(aq.currentIndex)
                                    val secPrompt = if (item != null) viewModel.getSecondaryPrompt(item.id, item.prompt) else null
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
                                        secondaryPrompt = secPrompt,
                                        hasPairedTranslation = item != null && viewModel.hasPairedLanguage(item.id),
                                        isTranslating = item != null && item.id in state.translatingIds,
                                        translationError = item?.let { state.translationErrors[it.id] },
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
                                        onTranslateAi = { qid -> viewModel.translateQuestionById(qid, silent = false) },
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
                                        if (nextLvl != null) launchFilteredLevel(nextLvl, "all")
                                        else popRoute()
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
                                            launchFilteredLevel(lvl, "all")
                                        } else if (replay != null && replay.second.isNotEmpty()) {
                                            viewModel.startFilteredQuiz(
                                                title = replay.first,
                                                questions = replay.second.shuffled(),
                                                limit = replay.second.size,
                                            )
                                            pushRoute(SafarRoute.QUIZ)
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
                                    onPracticeChapter = { title, qs ->
                                        activeLevel = null
                                        lastQuizReplay = title to qs
                                        viewModel.startFilteredQuiz(title = title, questions = qs, limit = qs.size)
                                        pushRoute(SafarRoute.QUIZ)
                                    },
                                    onToggleBookmark = viewModel::toggleBookmark,
                                    onBack = { popRoute() },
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
                                        activeLevel = null
                                        lastQuizReplay = title to qs
                                        viewModel.startFilteredQuiz(title = title, questions = qs, limit = qs.size)
                                        pushRoute(SafarRoute.QUIZ)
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
                                        activeLevel = null
                                        val replayTitle = if (savedOrMistakesIsSaved) "Saved Quiz (${list.size})" else "Mistakes Rescue (${list.size})"
                                        lastQuizReplay = replayTitle to list
                                        viewModel.startFilteredQuiz(
                                            title = replayTitle,
                                            questions = list.shuffled(),
                                            limit = list.size,
                                        )
                                        pushRoute(SafarRoute.QUIZ)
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

                // Exact v32 responsive shell: left vertical rail on >= 900.dp, bottom floating nav pill otherwise
                if (isWideRail && !hideNav) {
                    androidx.compose.foundation.layout.Row(modifier = Modifier.fillMaxSize()) {
                        SafarDesktopRail(
                            activeSheet = activeNavSheet,
                            onBack = { popRoute() },
                            onHome = { pushRoute(SafarRoute.HOME) },
                            onToggleSheet = { target ->
                                activeNavSheet = if (activeNavSheet == target) SafarNavSheet.NONE else target
                            },
                        )
                        mainContent(Modifier.weight(1f).fillMaxHeight())
                    }
                } else {
                    mainContent(Modifier.fillMaxSize())
                    if (!hideNav) {
                        SafarFloatingNavBar(
                            activeSheet = activeNavSheet,
                            onBack = { popRoute() },
                            onHome = { pushRoute(SafarRoute.HOME) },
                            onToggleSheet = { target ->
                                activeNavSheet = if (activeNavSheet == target) SafarNavSheet.NONE else target
                            },
                            modifier = Modifier.align(Alignment.BottomCenter),
                        )
                    }
                }

                // Exact v32 2-column popup `#sheet` menu for Read / Test / More
                if (activeNavSheet != SafarNavSheet.NONE && !hideNav) {
                    val sheetItems = when (activeNavSheet) {
                        SafarNavSheet.READ -> listOf(
                            SafarSheetAction("Chapter Read", "sheet_chapter_read") { pushRoute(SafarRoute.CHAPTER_READ) },
                            SafarSheetAction("Search", "sheet_search") {
                                viewModel.navigateTo(SscSubScreen.SEARCH)
                                pushRoute(SafarRoute.SEARCH)
                            },
                            SafarSheetAction("Revision Notes", "sheet_notes") {
                                mindMapInitialWorldId = null
                                pushRoute(SafarRoute.REVISION_NOTES)
                            },
                            SafarSheetAction("Saved", "sheet_saved") {
                                savedOrMistakesIsSaved = true
                                pushRoute(SafarRoute.SAVED_MISTAKES)
                            },
                        )
                        SafarNavSheet.TEST -> listOf(
                            SafarSheetAction("Mock Test", "sheet_mock") {
                                viewModel.navigateTo(SscSubScreen.DIAG_SETUP)
                                pushRoute(SafarRoute.MOCK_SETUP)
                            },
                            SafarSheetAction("Custom Quiz", "sheet_custom") {
                                viewModel.navigateTo(SscSubScreen.CUSTOM_QUIZ)
                                pushRoute(SafarRoute.CUSTOM_QUIZ)
                            },
                            SafarSheetAction("Daily Revision", "sheet_revision") {
                                viewModel.navigateTo(SscSubScreen.RECALL)
                                pushRoute(SafarRoute.RECALL)
                            },
                            SafarSheetAction("Mistakes", "sheet_mistakes") {
                                savedOrMistakesIsSaved = false
                                pushRoute(SafarRoute.SAVED_MISTAKES)
                            },
                        )
                        SafarNavSheet.MORE -> listOf(
                            SafarSheetAction("Progress", "sheet_progress") { pushRoute(SafarRoute.PROGRESS) },
                            SafarSheetAction("Study Plan", "sheet_plan") { pushRoute(SafarRoute.STUDY_PLAN) },
                            SafarSheetAction("Flashcards", "sheet_flashcards") { pushRoute(SafarRoute.FLASHCARDS) },
                            SafarSheetAction("AI GK Tutor", "sheet_ai_tutor") {
                                viewModel.navigateTo(SscSubScreen.AI_TUTOR)
                                pushRoute(SafarRoute.AI_TUTOR)
                            },
                            SafarSheetAction("PDF Reader", "sheet_pdf", onOpenPdfLibrary),
                            SafarSheetAction("Settings & Sync", "sheet_settings", onOpenSettings),
                            SafarSheetAction("A−", "sheet_zoom_out") { updateZoom(-0.1f) },
                            SafarSheetAction("A+", "sheet_zoom_in") { updateZoom(0.1f) },
                            SafarSheetAction("Theme: ${themeMode.label}", "sheet_theme") { cycleTheme() },
                            SafarSheetAction("GK Audit", "sheet_audit") { pushRoute(SafarRoute.AUDIT) },
                        )
                        SafarNavSheet.NONE -> emptyList()
                    }
                    SafarNavSheetOverlay(
                        items = sheetItems,
                        onDismiss = { activeNavSheet = SafarNavSheet.NONE },
                    )
                }

                // Exact v32 `window.pickFilter` full-screen selector before starting a level
                pendingLevel?.let { lvl ->
                    val allC = lvl.questions.size
                    val freshC = lvl.questions.count { safarQuestionStatus(it.id, state.progress) == SafarQuestionStatus.FRESH }
                    val wrongC = lvl.questions.count { safarQuestionStatus(it.id, state.progress) == SafarQuestionStatus.WRONG }
                    val knownC = lvl.questions.count { safarQuestionStatus(it.id, state.progress) == SafarQuestionStatus.KNOWN }
                    val fullChCount = selectedWorld?.let { w ->
                        bank.byChapter.getOrNull(w.subjectIndex)?.getOrNull(lvl.chapterIndex)?.size ?: 0
                    } ?: 0
                    SafarQuizFilterOverlay(
                        levelTitle = "${lvl.chapterTitle} · Level ${lvl.levelNumber}",
                        allCount = allC,
                        freshCount = freshC,
                        wrongCount = wrongC,
                        knownCount = knownC,
                        fullChapterCount = fullChCount,
                        initialPickCount = pickCountStr,
                        skipNextTime = skipFilterPopup,
                        onToggleSkipNextTime = {
                            val nextSkip = !skipFilterPopup
                            skipFilterPopup = nextSkip
                            uiPrefs.edit().putBoolean("skip_filter_popup", nextSkip).apply()
                        },
                        onPick = { mode, limit ->
                            val savedStr = if (limit >= allC && mode == "all") "सभी" else limit.toString()
                            pickCountStr = savedStr
                            uiPrefs.edit().putString("ms_n", savedStr).apply()
                            launchFilteredLevel(lvl, mode, limit)
                        },
                        onPlayFullChapter = if (fullChCount > allC) { { launchFullChapter(lvl) } } else null,
                        onDismiss = { pendingLevel = null },
                    )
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
    onBack: () -> Unit,
    onHome: () -> Unit,
    onToggleSheet: (SafarNavSheet) -> Unit,
) {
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
            RailBtn(label = "Home", isBack = false, selected = activeSheet == SafarNavSheet.NONE, onClick = onHome, tag = "rail_home")
            RailBtn(label = "Read", isBack = false, selected = activeSheet == SafarNavSheet.READ, onClick = { onToggleSheet(SafarNavSheet.READ) }, tag = "rail_read")
            RailBtn(label = "Test", isBack = false, selected = activeSheet == SafarNavSheet.TEST, onClick = { onToggleSheet(SafarNavSheet.TEST) }, tag = "rail_test")
            RailBtn(label = "More", isBack = false, selected = activeSheet == SafarNavSheet.MORE, onClick = { onToggleSheet(SafarNavSheet.MORE) }, tag = "rail_more")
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
            .statusBarsPadding(),
    ) {
        SafarStickyHeader(title = title, onBack = onBack)
        Box(
            modifier = Modifier
                .weight(1f)
                .padding(bottom = 78.dp),
        ) {
            content()
        }
    }
}
