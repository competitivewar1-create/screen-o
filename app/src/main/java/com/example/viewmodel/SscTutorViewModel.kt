package com.example.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.SscNativeTutorAiService
import com.example.cloud.CloudSyncUiState
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.example.data.ssc.ActiveDiag100Exam
import com.example.data.ssc.ActiveQuizSession
import com.example.data.ssc.ActiveRecallSession
import com.example.data.ssc.AiChatMessage
import com.example.data.ssc.AiCustomTest
import com.example.data.ssc.AiExplainCard
import com.example.data.ssc.AiGeneratedMcq
import com.example.data.ssc.AiMindMapBranch
import com.example.data.ssc.AiMindMapSubNode
import com.example.data.ssc.AiMindMapTree
import com.example.data.ssc.AuditedQuestionResult
import com.example.data.ssc.CustomQuizConfig
import com.example.data.ssc.DayActivityPoint
import com.example.data.ssc.Diag100Report
import com.example.data.ssc.Diag100ReviewItem
import com.example.data.ssc.Diag100SectionSplit
import com.example.data.ssc.Diag100SetupConfig
import com.example.data.ssc.Diag100SubjectStat
import com.example.data.ssc.Diag100WeakChapter
import com.example.data.ssc.OverallProgressStats
import com.example.data.ssc.QuizSessionItem
import com.example.data.ssc.ReaderPrefs
import com.example.data.ssc.SscEnglishEntry
import com.example.data.ssc.SscProgressSnapshot
import com.example.data.ssc.SscQuestion
import com.example.data.ssc.SscQuestionBank
import com.example.data.ssc.SscSubject
import com.example.data.ssc.SscQuestionBankRepository
import com.example.data.ssc.SscSubScreen
import com.example.data.ssc.SscSyncedProgressStore
import com.example.data.ssc.DailyCoachBrief
import com.example.data.ssc.SscSmartCoachEngine
import com.example.data.ssc.SubjectProgressStats
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.roundToInt
import kotlin.random.Random

data class SscTutorUiState(
    val isLoadingBank: Boolean = true,
    val bankError: String? = null,
    val bank: SscQuestionBank? = null,
    val progress: SscProgressSnapshot = SscProgressSnapshot(),
    val overallStats: OverallProgressStats = OverallProgressStats(),
    val subjectStats: Map<Int, SubjectProgressStats> = emptyMap(),
    val coachBrief: DailyCoachBrief? = null,
    val currentScreen: SscSubScreen = SscSubScreen.DASHBOARD,
    val screenStack: List<SscSubScreen> = emptyList(),
    val selectedSubjectIndex: Int = 0,
    val selectedChapterIndex: Int = 0,
    val lang: String = "bi", // "hi" | "en" | "bi" (HI+EN)
    val activeQuiz: ActiveQuizSession? = null,
    val diagSetup: Diag100SetupConfig = Diag100SetupConfig(),
    val activeDiagExam: ActiveDiag100Exam? = null,
    val viewedReportId: String? = null,
    val aiTutorTab: Int = 0, // 0=Diagnosis, 1=Test Maker, 2=Ask Tutor, 3=Chapter Lab
    val aiExplainLoadingIds: Set<String> = emptySet(),
    val aiExplainErrors: Map<String, String> = emptyMap(),
    val aiExplainActiveDepth: Map<String, String> = emptyMap(), // qid -> "simple" | "deep"
    val isAnalyzingDiagId: String? = null,
    val diagAiError: String? = null,
    val isGeneratingPlan: Boolean = false,
    val isGeneratingTest: Boolean = false,
    val isChatting: Boolean = false,
    val isGeneratingChapKey: String? = null,
    val aiGlobalError: String? = null,
    val statusBanner: String? = null,
    val isSyncingNow: Boolean = false,
    // Advanced Power Features
    val searchQuery: String = "",
    val searchFilter: String = "all", // "all" | "gk" | "comp" | "weak" | "saved" | "unread"
    val searchResults: List<SscQuestion> = emptyList(),
    val last7Days: List<DayActivityPoint> = emptyList(),
    val studyStreakDays: Int = 0,
    val dueRecallCount: Int = 0,
    val activeRecall: ActiveRecallSession? = null,
    val customQuizCfg: CustomQuizConfig = CustomQuizConfig(),
    val readerPrefs: ReaderPrefs = ReaderPrefs(),
    val lastKnownUndoId: String? = null,
    val quizAutoAdvance: Boolean = false,
    val mistakeQuestions: List<SscQuestion> = emptyList(),
    val savedQuestions: List<SscQuestion> = emptyList(),
    val dueQuestions: List<SscQuestion> = emptyList(),
    val wrongReasonCounts: Map<String, Int> = emptyMap(),
    // Universal Bilingual Translation & NTPC 2026 Level Upgrade
    val translatingIds: Set<String> = emptySet(),
    val translationErrors: Map<String, String> = emptyMap(),
    val isBatchTranslating: Boolean = false,
    val ntpcUpgradingIds: Set<String> = emptySet(),
    val ntpcUpgradedMcqs: Map<String, AiGeneratedMcq> = emptyMap(),
    val ntpcUpgradeErrors: Map<String, String> = emptyMap(),
    // AI Mind Map Trees & Smart Mistake Rescue
    val aiMindMaps: Map<String, AiMindMapTree> = emptyMap(),
    val isGeneratingMindMapKey: String? = null,
    val aiMindMapError: String? = null,
    val isGeneratingRescue: Boolean = false,
    // NTPC GK Subject Specialist Question Audit & Upgrade
    val auditedQuestions: Map<String, AuditedQuestionResult> = emptyMap(),
    val auditingQuestionIds: Set<String> = emptySet(),
    val auditErrors: Map<String, String> = emptyMap(),
    val isBatchAuditing: Boolean = false,
    val batchAuditDone: Int = 0,
    val batchAuditTotal: Int = 0,
)

class SscTutorViewModel(application: Application) : AndroidViewModel(application) {

    private val progressStore = SscSyncedProgressStore(application)
    private val aiService = SscNativeTutorAiService(application)

    private val _uiState = MutableStateFlow(SscTutorUiState())
    val uiState: StateFlow<SscTutorUiState> = _uiState.asStateFlow()

    val syncState: StateFlow<CloudSyncUiState> = progressStore.syncState
    val lastCloudSyncAt: StateFlow<Long> = progressStore.lastCloudSyncAt

    private var timerJob: Job? = null
    private var autoAdvanceJob: Job? = null
    private var statsJob: Job? = null
    private var searchJob: Job? = null
    private var batchAuditJob: Job? = null
    private var lastLoadedAtMs: Long = 0L
    private var quizQuestionStartedAtMs: Long = 0L

    private val uiPrefs = application.getSharedPreferences("ssc_ui_prefs", android.content.Context.MODE_PRIVATE)
    private val mindMapPrefs = application.getSharedPreferences("ssc_ai_mindmaps", android.content.Context.MODE_PRIVATE)
    private val auditPrefs = application.getSharedPreferences("ssc_audited_questions", android.content.Context.MODE_PRIVATE)

    init {
        val savedLang = uiPrefs.getString("ui_lang", "bi")?.takeIf { it in setOf("hi", "en", "bi") } ?: "bi"
        val savedAutoAdv = uiPrefs.getBoolean("quiz_auto_advance", false)
        val cachedMaps = loadCachedAiMindMaps()
        val cachedAudits = loadCachedAuditedQuestions()
        _uiState.update {
            it.copy(
                lang = savedLang,
                quizAutoAdvance = savedAutoAdv,
                aiMindMaps = cachedMaps,
                auditedQuestions = cachedAudits,
            )
        }
        loadInitialData()
        progressStore.startRealtimeSync()
        viewModelScope.launch {
            progressStore.observeProgressSnapshots().collect { snap ->
                val cur = _uiState.value
                if (cur.bank != null && snap != cur.progress) {
                    val syncedLang = snap.preferredLang.takeIf { it in setOf("hi", "en", "bi") }
                    if (syncedLang != null && syncedLang != cur.lang) {
                        uiPrefs.edit().putString("ui_lang", syncedLang).apply()
                        _uiState.update { it.copy(lang = syncedLang) }
                    }
                    updateSnapshot(snap)
                }
            }
        }
    }

    private fun loadInitialData() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingBank = true, bankError = null) }
            val bankRes = SscQuestionBankRepository.loadBank(getApplication())
            bankRes.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isLoadingBank = false,
                        bankError = err.localizedMessage ?: "Question bank load nahi ho paya."
                    )
                }
                return@launch
            }
            val bank = bankRes.getOrThrow()
            val snap = progressStore.loadSnapshot()
            applyBankAndSnapshot(bank, snap)
            autoSyncIfSignedIn()
        }
    }

    private var lastAutoSyncAttemptAt: Long = 0L

    fun autoSyncIfSignedIn(force: Boolean = false) {
        val now = System.currentTimeMillis()
        if (!force && now - lastAutoSyncAttemptAt < 45_000L) return
        val user = runCatching { Firebase.auth.currentUser }.getOrNull() ?: return
        if (user.uid.isBlank() || _uiState.value.isSyncingNow || syncState.value is CloudSyncUiState.Syncing) return
        lastAutoSyncAttemptAt = now
        viewModelScope.launch {
            _uiState.update { it.copy(isSyncingNow = true) }
            try {
                progressStore.syncNow(preferCloudOnly = false)
                    .onSuccess {
                        val bank = _uiState.value.bank
                        val mergedSnap = progressStore.loadSnapshot()
                        if (bank != null) applyBankAndSnapshot(bank, mergedSnap)
                    }
            } finally {
                _uiState.update { it.copy(isSyncingNow = false) }
            }
        }
    }

    fun retryLoad() = loadInitialData()

    fun refreshProgressFromStore(force: Boolean = false) {
        val bank = _uiState.value.bank ?: return
        val now = System.currentTimeMillis()
        if (!force && now - lastLoadedAtMs < 1_500L) return
        viewModelScope.launch {
            val snap = progressStore.loadSnapshot()
            applyBankAndSnapshot(bank, snap)
        }
    }

    private fun applyBankAndSnapshot(bank: SscQuestionBank, snap: SscProgressSnapshot) {
        lastLoadedAtMs = System.currentTimeMillis()
        val syncedLang = snap.preferredLang.takeIf { it in setOf("hi", "en", "bi") }
        val lang = if (syncedLang != null && syncedLang != _uiState.value.lang) {
            uiPrefs.edit().putString("ui_lang", syncedLang).apply()
            _uiState.update { it.copy(lang = syncedLang) }
            syncedLang
        } else {
            _uiState.value.lang
        }
        // Update snapshot reference immediately only if bank wasn't loaded yet
        statsJob?.cancel()
        statsJob = viewModelScope.launch {
            val computed = withContext(Dispatchers.Default) {
                computeStatsBundle(bank, snap, lang)
            }
            _uiState.update {
                it.copy(
                    isLoadingBank = false,
                    bank = bank,
                    progress = snap,
                    subjectStats = computed.subjStats,
                    overallStats = computed.overall,
                    last7Days = computed.days7,
                    studyStreakDays = computed.streak,
                    dueRecallCount = computed.due,
                    coachBrief = computed.brief,
                    mistakeQuestions = computed.mistakes,
                    savedQuestions = computed.saved,
                    dueQuestions = computed.dueList,
                    wrongReasonCounts = computed.reasonCounts,
                )
            }
        }
    }

    private fun updateSnapshot(snap: SscProgressSnapshot) {
        val bank = _uiState.value.bank ?: return
        val lang = _uiState.value.lang
        lastLoadedAtMs = System.currentTimeMillis()
        // Immediately reflect snap so toggles feel instant, while heavy stats run on Default
        _uiState.update { it.copy(progress = snap) }
        statsJob?.cancel()
        statsJob = viewModelScope.launch {
            val computed = withContext(Dispatchers.Default) {
                computeStatsBundle(bank, snap, lang)
            }
            _uiState.update {
                it.copy(
                    subjectStats = computed.subjStats,
                    overallStats = computed.overall,
                    last7Days = computed.days7,
                    studyStreakDays = computed.streak,
                    dueRecallCount = computed.due,
                    coachBrief = computed.brief,
                    mistakeQuestions = computed.mistakes,
                    savedQuestions = computed.saved,
                    dueQuestions = computed.dueList,
                    wrongReasonCounts = computed.reasonCounts,
                )
            }
        }
    }

    private fun computeStatsBundle(
        bank: SscQuestionBank,
        snap: SscProgressSnapshot,
        lang: String,
    ): ComputedStatsBundle {
        val subjStats = computeSubjectStats(bank, snap)
        val overall = computeOverallStats(bank, snap)
        val (days7, streak) = computeActivityAndStreak(snap.dailyCounts)
        val now = System.currentTimeMillis()
        val mistakes = ArrayList<SscQuestion>()
        val saved = ArrayList<SscQuestion>()
        val dueList = ArrayList<SscQuestion>()
        bank.allQuestions.forEach { q ->
            val m = snap.memory[q.id]
            if (m != null && q.id !in snap.known && m.wrong > 0 && m.box < 3) {
                mistakes.add(q)
            }
            if (q.id in snap.bookmarks) {
                saved.add(q)
            }
            val srs = snap.srsBoxes[q.id]
            if (srs != null) {
                if (srs.nextDueTs <= now) dueList.add(q)
            } else if (m != null && (m.box == 0 || m.wrong > 0)) {
                dueList.add(q)
            }
        }
        val reasonCounts = HashMap<String, Int>()
        snap.wrongReasons.forEach { (qid, reason) ->
            if (bank.byId.containsKey(qid) && reason.isNotBlank()) {
                reasonCounts[reason] = (reasonCounts[reason] ?: 0) + 1
            }
        }
        val brief = SscSmartCoachEngine.buildBrief(
            bank = bank,
            snap = snap,
            subjectStats = subjStats,
            overall = overall,
            dueRecallCount = dueList.size,
            lang = lang,
        )
        return ComputedStatsBundle(
            subjStats = subjStats,
            overall = overall,
            days7 = days7,
            streak = streak,
            due = dueList.size,
            brief = brief,
            mistakes = mistakes,
            saved = saved,
            dueList = dueList,
            reasonCounts = reasonCounts,
        )
    }

    private data class ComputedStatsBundle(
        val subjStats: Map<Int, SubjectProgressStats>,
        val overall: OverallProgressStats,
        val days7: List<DayActivityPoint>,
        val streak: Int,
        val due: Int,
        val brief: DailyCoachBrief,
        val mistakes: List<SscQuestion>,
        val saved: List<SscQuestion>,
        val dueList: List<SscQuestion>,
        val reasonCounts: Map<String, Int>,
    )

    private fun computeActivityAndStreak(daily: Map<String, Int>): Pair<List<DayActivityPoint>, Int> {
        val keyFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val lblFmt = SimpleDateFormat("EEE", Locale.US)
        val todayCal = Calendar.getInstance()
        val cal = todayCal.clone() as Calendar
        val points = ArrayList<DayActivityPoint>(7)
        cal.add(Calendar.DAY_OF_YEAR, -6)
        for (i in 0..6) {
            val time = cal.time
            points.add(DayActivityPoint(keyFmt.format(time), lblFmt.format(time).take(2), daily[keyFmt.format(time)] ?: 0))
            cal.add(Calendar.DAY_OF_YEAR, 1)
        }
        var streak = 0
        val streakCal = todayCal
        for (offset in 0..90) {
            val cnt = daily[keyFmt.format(streakCal.time)] ?: 0
            if (cnt > 0) streak++
            else if (offset > 0) break
            streakCal.add(Calendar.DAY_OF_YEAR, -1)
        }
        return points to streak
    }

    private fun computeDueRecallCount(bank: SscQuestionBank, snap: SscProgressSnapshot): Int {
        val now = System.currentTimeMillis()
        var cnt = 0
        snap.srsBoxes.forEach { (qid, box) ->
            if (bank.byId.containsKey(qid) && box.nextDueTs <= now) cnt++
        }
        snap.memory.forEach { (qid, mem) ->
            if (bank.byId.containsKey(qid) && qid !in snap.srsBoxes && (mem.box == 0 || mem.wrong > 0)) cnt++
        }
        return cnt
    }

    private fun computeSubjectStats(
        bank: SscQuestionBank,
        snap: SscProgressSnapshot,
    ): Map<Int, SubjectProgressStats> {
        val map = HashMap<Int, SubjectProgressStats>(bank.subjects.size)
        bank.subjects.forEach { subj ->
            val list = bank.bySubject.getOrNull(subj.index).orEmpty()
            var attempted = 0
            var correct = 0
            var wrong = 0
            var mastered = 0
            var weak = 0
            var read = 0
            var bm = 0
            list.forEach { q ->
                val a = snap.attempts[q.id]
                if (a != null && a.attempts > 0) {
                    attempted += a.attempts
                    correct += a.correct
                    wrong += a.wrong
                }
                val m = snap.memory[q.id]
                val isKnown = q.id in snap.known
                if (isKnown || (m != null && m.box >= 3)) {
                    mastered++
                } else if (m != null && (m.wrong > 0 || m.box == 0)) {
                    weak++
                }
                if (q.id in snap.reads) read++
                if (q.id in snap.bookmarks) bm++
            }
            map[subj.index] = SubjectProgressStats(
                subjectIndex = subj.index,
                total = list.size,
                attempted = attempted,
                correct = correct,
                wrong = wrong,
                mastered = mastered,
                weak = weak,
                read = read,
                bookmarked = bm,
            )
        }
        return map
    }

    private fun computeOverallStats(
        bank: SscQuestionBank,
        snap: SscProgressSnapshot,
    ): OverallProgressStats {
        var attemptedQs = 0
        var totalAtt = 0
        var totalOk = 0
        var totalBad = 0
        val touchedIds = HashSet<String>(snap.attempts.size + snap.reads.size + snap.known.size)
        snap.attempts.forEach { (qid, a) ->
            if (bank.byId.containsKey(qid) && a.attempts > 0) {
                attemptedQs++
                touchedIds.add(qid)
                totalAtt += a.attempts
                totalOk += a.correct
                totalBad += a.wrong
            }
        }
        snap.reads.forEach { qid ->
            if (bank.byId.containsKey(qid)) touchedIds.add(qid)
        }
        snap.known.forEach { qid ->
            if (bank.byId.containsKey(qid)) touchedIds.add(qid)
        }
        val masteredIds = HashSet<String>(snap.known.size + snap.memory.size)
        var weak = 0
        snap.known.forEach { qid ->
            if (bank.byId.containsKey(qid)) masteredIds.add(qid)
        }
        snap.memory.forEach { (qid, m) ->
            if (bank.byId.containsKey(qid)) {
                if (m.box >= 3) {
                    masteredIds.add(qid)
                } else if (qid !in snap.known && (m.wrong > 0 || m.box == 0)) {
                    weak++
                }
            }
        }
        val acc = if (totalAtt > 0) ((totalOk * 100f) / totalAtt).roundToInt().coerceIn(0, 100) else 0
        val coverage = if (bank.allQuestions.isNotEmpty()) {
            (touchedIds.size.toFloat() / bank.allQuestions.size * 100f).coerceIn(0f, 100f)
        } else 0f
        val readiness = (acc * 0.65f + coverage * 0.35f).roundToInt().coerceIn(0, 100)
        val today = snap.dailyCounts[SscSyncedProgressStore.todayDateKey()] ?: 0
        return OverallProgressStats(
            totalQuestions = bank.allQuestions.size,
            attemptedQuestions = attemptedQs,
            totalAttempts = totalAtt,
            totalCorrect = totalOk,
            totalWrong = totalBad,
            masteredCount = masteredIds.size,
            weakCount = weak,
            readCount = snap.reads.count { bank.byId.containsKey(it) },
            bookmarkCount = snap.bookmarks.count { bank.byId.containsKey(it) },
            todayCount = today,
            accuracy = acc,
            readiness = readiness,
        )
    }

    // ---- Navigation ----

    fun navigateTo(screen: SscSubScreen, clearStack: Boolean = false) {
        _uiState.update { st ->
            if (st.currentScreen == screen) return@update st
            val nextStack = if (clearStack) emptyList() else st.screenStack + st.currentScreen
            st.copy(currentScreen = screen, screenStack = nextStack, aiGlobalError = null)
        }
    }

    fun navigateBack(): Boolean {
        val st = _uiState.value
        if (st.currentScreen == SscSubScreen.DASHBOARD) return false
        if (st.currentScreen == SscSubScreen.DIAG_EXAM) {
            stopDiagTimer()
            _uiState.update { it.copy(activeDiagExam = null) }
        }
        val stack = st.screenStack
        if (stack.isNotEmpty()) {
            _uiState.update {
                it.copy(
                    currentScreen = stack.last(),
                    screenStack = stack.dropLast(1),
                    aiGlobalError = null
                )
            }
        } else {
            _uiState.update { it.copy(currentScreen = SscSubScreen.DASHBOARD, screenStack = emptyList()) }
        }
        return true
    }

    fun openSubject(subjectIndex: Int) {
        _uiState.update { it.copy(selectedSubjectIndex = subjectIndex) }
        navigateTo(SscSubScreen.SUBJECT_CHAPTERS)
    }

    fun openChapterReader(
        subjectIndex: Int,
        chapterIndex: Int,
        topicName: String = "",
        studyMode: String? = null,
    ) {
        _uiState.update { st ->
            st.copy(
                selectedSubjectIndex = subjectIndex,
                selectedChapterIndex = chapterIndex,
                readerPrefs = st.readerPrefs.copy(
                    selectedTopicName = topicName,
                    studyMode = studyMode ?: st.readerPrefs.studyMode,
                ),
            )
        }
        viewModelScope.launch { updateSnapshot(progressStore.saveLastRead(subjectIndex, chapterIndex)) }
        navigateTo(SscSubScreen.READ_CHAPTER)
    }

    fun saveLastReadChapter(subjectIndex: Int, chapterIndex: Int) {
        if (subjectIndex < 0 || chapterIndex < 0) return
        viewModelScope.launch {
            updateSnapshot(progressStore.saveLastRead(subjectIndex, chapterIndex))
        }
    }

    fun selectChapterForLab(subjectIndex: Int, chapterIndex: Int) {
        _uiState.update {
            it.copy(selectedSubjectIndex = subjectIndex, selectedChapterIndex = chapterIndex)
        }
    }

    fun setAiTutorTab(tab: Int) {
        _uiState.update { it.copy(aiTutorTab = tab.coerceIn(0, 3), aiGlobalError = null) }
    }

    fun setLanguage(code: String) {
        val nextLang = if (code == "en" || code == "bi") code else "hi"
        _uiState.update { it.copy(lang = nextLang) }
        uiPrefs.edit().putString("ui_lang", nextLang).apply()
        viewModelScope.launch {
            runCatching { progressStore.setPreferredLanguage(nextLang) }
        }
        val st = _uiState.value
        val bank = st.bank ?: return
        viewModelScope.launch {
            val brief = withContext(Dispatchers.Default) {
                SscSmartCoachEngine.buildBrief(
                    bank = bank,
                    snap = st.progress,
                    subjectStats = st.subjectStats,
                    overall = st.overallStats,
                    dueRecallCount = st.dueRecallCount,
                    lang = nextLang,
                )
            }
            _uiState.update { if (it.lang == nextLang) it.copy(coachBrief = brief) else it }
        }
    }

    fun toggleLanguage() {
        val nextLang = when (_uiState.value.lang) {
            "hi" -> "en"
            "en" -> "bi"
            else -> "hi"
        }
        setLanguage(nextLang)
    }

    fun dismissBanner() {
        _uiState.update { it.copy(statusBanner = null, aiGlobalError = null) }
    }

    // ---- Cloud Sync ----

    fun syncNow(preferCloudOnly: Boolean = false) {
        if (_uiState.value.isSyncingNow || syncState.value is CloudSyncUiState.Syncing) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSyncingNow = true) }
            try {
                val res = progressStore.syncNow(preferCloudOnly)
                res.onSuccess { summary ->
                    val bank = _uiState.value.bank
                    val snap = progressStore.loadSnapshot()
                    if (bank != null) applyBankAndSnapshot(bank, snap)
                    _uiState.update {
                        it.copy(
                            statusBanner = "Sync complete: ${summary.uploadedCount} ↑ • ${summary.restoredCount} ↓"
                        )
                    }
                }.onFailure { err ->
                    _uiState.update {
                        it.copy(
                            statusBanner = err.localizedMessage ?: "Sync failed. Google Sign-In check karein."
                        )
                    }
                }
            } finally {
                _uiState.update { it.copy(isSyncingNow = false) }
            }
        }
    }

    fun flushCloudSync() {
        progressStore.flushCloudSync()
    }

    fun saveSafarStar(levelId: String, stars: Int) {
        if (levelId.isBlank() || stars <= 0) return
        viewModelScope.launch {
            updateSnapshot(progressStore.saveSafarStar(levelId, stars))
            progressStore.flushCloudSync()
        }
    }

    fun saveSafarExamDate(isoDate: String) {
        viewModelScope.launch {
            updateSnapshot(progressStore.saveSafarExamDate(isoDate))
            progressStore.flushCloudSync()
        }
    }

    fun setDailyTarget(target: Int) {
        val safe = target.coerceIn(10, 250)
        viewModelScope.launch {
            updateSnapshot(progressStore.setDailyTarget(safe))
            progressStore.flushCloudSync()
        }
    }

    // ---- Reading Helpers ----

    fun toggleBookmark(qid: String) {
        viewModelScope.launch { updateSnapshot(progressStore.toggleBookmark(qid)) }
    }

    fun markRead(qid: String, isRead: Boolean = true) {
        viewModelScope.launch { updateSnapshot(progressStore.markRead(qid, isRead)) }
    }

    fun toggleKnown(qid: String) {
        val wasKnown = qid in _uiState.value.progress.known
        viewModelScope.launch {
            updateSnapshot(progressStore.toggleKnown(qid))
            _uiState.update {
                it.copy(
                    lastKnownUndoId = if (!wasKnown) qid else null,
                    statusBanner = if (!wasKnown) "Marked Easy/Known (tap Undo to revert)" else null
                )
            }
        }
    }

    fun undoLastKnown() {
        val qid = _uiState.value.lastKnownUndoId ?: return
        viewModelScope.launch {
            updateSnapshot(progressStore.undoKnown(qid))
            _uiState.update { it.copy(lastKnownUndoId = null, statusBanner = "Undo done!") }
        }
    }

    fun markHard(qid: String) {
        viewModelScope.launch {
            updateSnapshot(progressStore.markHard(qid))
            _uiState.update { it.copy(statusBanner = "Marked Hard — added to Weak & Recall Due!") }
        }
    }

    fun recordInlinePracticeAttempt(qid: String, isCorrect: Boolean) {
        val q = _uiState.value.bank?.byId?.get(qid)
        val chapterKey = if (q != null) "${q.subjectIndex}:${q.chapterIndex}" else ""
        viewModelScope.launch {
            val (snap, newlyMastered) = progressStore.recordAttempt(
                qid = qid,
                ok = isCorrect,
                bumpDaily = true,
                chapter = chapterKey,
                chosenOption = if (isCorrect) 0 else -1,
                mode = "inline",
            )
            updateSnapshot(snap)
            if (newlyMastered) {
                _uiState.update { it.copy(statusBanner = "Mastered! Moved to Box 3 & synced to cloud.") }
            }
        }
    }

    fun batchMarkRead(qids: Collection<String>) {
        if (qids.isEmpty()) return
        viewModelScope.launch {
            updateSnapshot(progressStore.batchMarkRead(qids, true))
            _uiState.update { it.copy(statusBanner = "${qids.size} cards marked Read ✓") }
        }
    }

    fun toggleHideAnswers() {
        _uiState.update { it.copy(readerPrefs = it.readerPrefs.copy(hideAnswers = !it.readerPrefs.hideAnswers)) }
    }

    fun toggleReaderBilingual() {
        _uiState.update { it.copy(readerPrefs = it.readerPrefs.copy(showBilingual = !it.readerPrefs.showBilingual)) }
    }

    fun cycleReaderFontScale() {
        val next = when {
            _uiState.value.readerPrefs.fontScaleSp < 0.95f -> 1f
            _uiState.value.readerPrefs.fontScaleSp < 1.1f -> 1.15f
            _uiState.value.readerPrefs.fontScaleSp < 1.25f -> 1.3f
            else -> 0.9f
        }
        _uiState.update { it.copy(readerPrefs = it.readerPrefs.copy(fontScaleSp = next)) }
    }

    fun setReaderFilter(filter: String) {
        _uiState.update { it.copy(readerPrefs = it.readerPrefs.copy(filter = filter)) }
    }

    fun setReaderLevelFilter(levelFilter: String) {
        _uiState.update { it.copy(readerPrefs = it.readerPrefs.copy(levelFilter = levelFilter)) }
    }

    fun setReaderTopic(topicName: String) {
        _uiState.update { it.copy(readerPrefs = it.readerPrefs.copy(selectedTopicName = topicName)) }
    }

    fun setReaderStudyMode(studyMode: String) {
        _uiState.update { it.copy(readerPrefs = it.readerPrefs.copy(studyMode = studyMode)) }
    }

    fun smartHookFor(prompt: String, level: String, subjectIndex: Int, isComp: Boolean): String {
        if (Regex("अनुच्छेद|Article", RegexOption.IGNORE_CASE).containsMatchIn(prompt)) return "Article Hook: पहले भाग पहचानो (III=मूल अधिकार, IV=DPSP, IV-A=कर्तव्य, V=संघ) — 2 options तुरंत कटेंगे।"
        if (Regex("संशोधन|Amendment", RegexOption.IGNORE_CASE).containsMatchIn(prompt)) return "Amendment Hook: नंबर + वर्ष + मुख्य बदलाव (42nd-1976, 44th-1978, 86th-2002, 106th-2023) के जोड़े बनाएं।"
        if (Regex("विटामिन|Vitamin|रोग|Disease", RegexOption.IGNORE_CASE).containsMatchIn(prompt)) return "Bio Hook: नाम ↔ कमी से रोग ↔ स्रोत (ADEK वसा-घुलनशील, BC जल-घुलनशील)।"
        if (Regex("युद्ध|Battle|संधि|Treaty|अधिनियम|Act|क्रांति|Revolt", RegexOption.IGNORE_CASE).containsMatchIn(prompt)) return "Timeline Hook: इस घटना को ठीक पहले/बाद की घटना से जोड़कर याद रखें।"
        if (Regex("नदी|River|बांध|Dam|दर्रा|Pass|झील|Lake|उद्यान|Park", RegexOption.IGNORE_CASE).containsMatchIn(prompt)) return "Map Hook: राज्य + दिशा/तट नक्शे पर रखकर याद रखें।"
        if (Regex("RBI|GDP|बजट|Budget|कर|Tax|बैंक|Bank", RegexOption.IGNORE_CASE).containsMatchIn(prompt)) return "Eco Hook: संस्था ↔ मुख्यालय ↔ कार्य/दर; Fiscal=सरकार, Monetary=RBI।"
        if (Regex("मात्रक|Unit|दर्पण|Lens|सूत्र|Formula", RegexOption.IGNORE_CASE).containsMatchIn(prompt)) return "Physics Hook: SI मात्रक + सूत्र + 1 दैनिक उदाहरण साथ याद रखें।"
        if (Regex("अम्ल|Acid|क्षार|Base|मिश्रधातु|Alloy", RegexOption.IGNORE_CASE).containsMatchIn(prompt)) return "Chem Hook: रासायनिक नाम ↔ सूत्र ↔ मुख्य उपयोग साथ दोहराएँ।"
        if (isComp && Regex("shortcut|ctrl|alt|shift|key|formula|=", RegexOption.IGNORE_CASE).containsMatchIn(prompt)) {
            return "Shortcut Hook: Key combo व उसका exact action एक जोड़ी की तरह दोहराएँ।"
        }
        return ""
    }

    fun currentLinkFor(subjectIndex: Int, currentLink: String, isComp: Boolean): String {
        // Only show Current Affairs link when a genuine curated link exists on the question.
        return currentLink.trim()
    }

    // ---- Global Bilingual Search ----

    fun updateSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
        recomputeSearch(debounceMs = 120L)
    }

    fun setSearchFilter(filter: String) {
        _uiState.update { it.copy(searchFilter = filter) }
        recomputeSearch(debounceMs = 0L)
    }

    private fun recomputeSearch(debounceMs: Long = 0L) {
        val st = _uiState.value
        val bank = st.bank ?: return
        val qLower = st.searchQuery.trim().lowercase(Locale.ROOT)
        val filter = st.searchFilter
        val snap = st.progress
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            if (debounceMs > 0L) delay(debounceMs)
            val filtered = withContext(Dispatchers.Default) {
                bank.allQuestions.asSequence().filter { q ->
                    val scopeOk = when (filter) {
                        "gk" -> !q.isComp
                        "comp" -> q.isComp
                        "weak" -> {
                            val m = snap.memory[q.id]
                            val a = snap.attempts[q.id]
                            (m != null && (m.box == 0 || m.wrong > 0)) || (a != null && a.wrong > a.correct / 2)
                        }
                        "saved" -> q.id in snap.bookmarks
                        "unread" -> q.id !in snap.reads
                        else -> true
                    }
                    if (!scopeOk) return@filter false
                    if (qLower.length < 2) return@filter true
                    val en = getPairedEntry(q.id)
                    q.prompt.lowercase(Locale.ROOT).contains(qLower) ||
                        q.correctAnswer.lowercase(Locale.ROOT).contains(qLower) ||
                        q.explanation.lowercase(Locale.ROOT).contains(qLower) ||
                        q.topicTag.lowercase(Locale.ROOT).contains(qLower) ||
                        q.sectionLabel.lowercase(Locale.ROOT).contains(qLower) ||
                        (en != null && (en.prompt.lowercase(Locale.ROOT).contains(qLower) || en.answer.lowercase(Locale.ROOT).contains(qLower)))
                }.take(80).toList()
            }
            _uiState.update { it.copy(searchResults = filtered) }
        }
    }

    fun launchQuizFromSearchResults() {
        val results = _uiState.value.searchResults
        if (results.isEmpty()) return
        launchQuizSession(
            title = "Search Quiz (${results.size.coerceAtMost(30)})",
            items = results.shuffled().take(30).map(::toQuizItem),
            returnScreen = SscSubScreen.SEARCH,
        )
    }

    // ---- Leitner SRS Recall Flashcards ----

    fun startDueRecall(limit: Int = 30) {
        val bank = _uiState.value.bank ?: return
        val snap = _uiState.value.progress
        val now = System.currentTimeMillis()
        val due = bank.allQuestions.filter { q ->
            val box = snap.srsBoxes[q.id]
            val mem = snap.memory[q.id]
            (box != null && box.nextDueTs <= now) || (box == null && mem != null && (mem.box == 0 || mem.wrong > 0))
        }.ifEmpty {
            bank.allQuestions.filter { it.id in snap.bookmarks }.ifEmpty { bank.allQuestions.shuffled() }
        }
        startRecallSession("SRS Due Recall", due.shuffled().take(limit))
    }

    fun startWeakRecall(limit: Int = 30) {
        val bank = _uiState.value.bank ?: return
        val snap = _uiState.value.progress
        val list = pickSmartPool(bank.allQuestions, snap, "weak", limit)
        startRecallSession("Weak Cards Recall", list)
    }

    fun startBookmarkedRecall(limit: Int = 30) {
        val bank = _uiState.value.bank ?: return
        val snap = _uiState.value.progress
        val list = bank.allQuestions.filter { it.id in snap.bookmarks }.ifEmpty { return }
        startRecallSession("Saved Cards Recall", list.shuffled().take(limit))
    }

    fun startChapterRecall(si: Int, gi: Int, limit: Int = 30) {
        val bank = _uiState.value.bank ?: return
        val list = bank.byChapter.getOrNull(si)?.getOrNull(gi).orEmpty()
        if (list.isEmpty()) return
        val name = bank.subjects.getOrNull(si)?.chapters?.getOrNull(gi)?.name ?: "Chapter"
        startRecallSession("Recall · $name", list.shuffled().take(limit))
    }

    fun startFilteredRecall(title: String, questions: List<SscQuestion>, limit: Int = 30) {
        if (questions.isEmpty()) return
        startRecallSession(title, questions.shuffled().take(limit))
    }

    private fun startRecallSession(title: String, qs: List<SscQuestion>) {
        if (qs.isEmpty()) return
        _uiState.update {
            it.copy(activeRecall = ActiveRecallSession(title = title, items = qs.map(::toQuizItem)))
        }
        navigateTo(SscSubScreen.RECALL)
    }

    fun revealRecallAnswer() {
        _uiState.update { st ->
            st.copy(activeRecall = st.activeRecall?.copy(showAnswer = true))
        }
    }

    fun gradeRecall(grade: Int) {
        val rec = _uiState.value.activeRecall ?: return
        val item = rec.items.getOrNull(rec.currentIndex) ?: return
        val isLast = rec.currentIndex + 1 >= rec.items.size
        _uiState.update {
            it.copy(
                activeRecall = rec.copy(
                    currentIndex = if (isLast) rec.currentIndex else rec.currentIndex + 1,
                    showAnswer = false,
                    gradedCount = rec.gradedCount + 1,
                    easyCount = rec.easyCount + if (grade >= 2) 1 else 0,
                    hardCount = rec.hardCount + if (grade <= 1) 1 else 0,
                    isFinished = isLast,
                )
            )
        }
        viewModelScope.launch { updateSnapshot(progressStore.gradeRecall(item.id, grade)) }
    }

    fun exitRecall() {
        _uiState.update { it.copy(activeRecall = null) }
        navigateBack()
    }

    // ---- Custom Multi-Subject & Multi-Chapter Quiz Builder ----

    fun updateCustomQuizCfg(cfg: CustomQuizConfig) {
        _uiState.update { it.copy(customQuizCfg = cfg) }
    }

    fun toggleCustomQuizSubject(si: Int) {
        val curCfg = _uiState.value.customQuizCfg
        val cur = curCfg.selectedSubjects
        val next = if (si in cur) cur - si else cur + si
        val prunedChapters = if (next.isEmpty()) {
            curCfg.selectedChapters
        } else {
            curCfg.selectedChapters.filterTo(LinkedHashSet()) { key ->
                key.substringBefore(':').toIntOrNull()?.let { it in next } == true
            }
        }
        _uiState.update {
            it.copy(
                customQuizCfg = it.customQuizCfg.copy(
                    selectedSubjects = next,
                    selectedChapters = prunedChapters,
                )
            )
        }
    }

    fun toggleCustomQuizChapter(si: Int, gi: Int) {
        val key = "$si:$gi"
        val cur = _uiState.value.customQuizCfg.selectedChapters
        val next = if (key in cur) cur - key else cur + key
        _uiState.update { it.copy(customQuizCfg = it.customQuizCfg.copy(selectedChapters = next)) }
    }

    fun toggleCustomQuizDifficulty(level: String) {
        val cur = _uiState.value.customQuizCfg.difficultyLevels
        val next = if (level in cur) cur - level else cur + level
        _uiState.update { it.copy(customQuizCfg = it.customQuizCfg.copy(difficultyLevels = next)) }
    }

    fun resetCustomQuizCfg() {
        _uiState.update { it.copy(customQuizCfg = CustomQuizConfig()) }
    }

    fun matchesCustomExamSource(q: SscQuestion, subj: SscSubject?, examSource: String): Boolean {
        return when (examSource) {
            "core" -> subj != null && !subj.isComp && !subj.isPyqVault
            "comp" -> q.isComp || subj?.isComp == true
            "pyq" -> subj?.isPyqVault == true
            "ntpc_gl" -> q.topicTag.contains("NTPC CBT-1 GL", ignoreCase = true)
            "ntpc_ug" -> q.topicTag.contains("NTPC CBT-1 UG", ignoreCase = true)
            "group_d" -> q.topicTag.contains("Group-D", ignoreCase = true)
            else -> true
        }
    }

    fun getCustomQuizCandidates(): List<SscQuestion> {
        val st = _uiState.value
        val bank = st.bank ?: return emptyList()
        val cfg = st.customQuizCfg
        val snap = st.progress
        return bank.allQuestions.filter { q ->
            if (cfg.scope == "gk" && q.isComp) return@filter false
            if (cfg.scope == "comp" && !q.isComp) return@filter false
            val subj = bank.subjects.getOrNull(q.subjectIndex)
            if (!matchesCustomExamSource(q, subj, cfg.examSource)) return@filter false
            if (cfg.selectedSubjects.isNotEmpty() && q.subjectIndex !in cfg.selectedSubjects) return@filter false
            if (cfg.selectedChapters.isNotEmpty() && "${q.subjectIndex}:${q.chapterIndex}" !in cfg.selectedChapters) return@filter false
            if (cfg.difficultyLevels.isNotEmpty() && q.level !in cfg.difficultyLevels) return@filter false
            when (cfg.statusFilter) {
                "weak" -> {
                    val m = snap.memory[q.id]
                    val a = snap.attempts[q.id]
                    (m != null && (m.box == 0 || m.wrong > 0)) || (a != null && a.wrong > a.correct / 2)
                }
                "unattempted" -> (snap.attempts[q.id]?.attempts ?: 0) == 0
                "unread" -> q.id !in snap.reads
                "bookmarked" -> q.id in snap.bookmarks
                "known" -> q.id in snap.known
                else -> true
            }
        }
    }

    fun launchCustomFilteredQuiz() {
        val cfg = _uiState.value.customQuizCfg
        val snap = _uiState.value.progress
        val pool = getCustomQuizCandidates()
        if (pool.isEmpty()) {
            _uiState.update { it.copy(statusBanner = "इस फ़िल्टर में कोई प्रश्न नहीं मिला!") }
            return
        }
        val targetCount = if (cfg.count <= 0) pool.size else cfg.count.coerceIn(1, pool.size)
        val list = if (cfg.examStyle == "ntpc_2026") {
            val picked = pickNtpc2026Pool(pool, snap, targetCount)
            if (cfg.shuffle) picked else pool.filter { it.id in picked.mapTo(HashSet()) { x -> x.id } }
        } else {
            (if (cfg.shuffle) pool.shuffled() else pool).take(targetCount)
        }
        _uiState.update { it.copy(quizAutoAdvance = cfg.autoAdvance) }
        val tag = if (cfg.examStyle == "ntpc_2026") "NTPC 2026 Custom" else "Custom Quiz"
        launchQuizSession(
            title = "$tag (${list.size})",
            items = list.map(::toQuizItem),
            returnScreen = SscSubScreen.CUSTOM_QUIZ,
        )
    }

    private fun hasDevanagari(text: String): Boolean = text.any { it in '\u0900'..'\u097F' }

    fun getPairedEntry(qId: String): SscEnglishEntry? {
        val st = _uiState.value
        return st.bank?.englishMap?.get(qId) ?: st.progress.aiTranslations[qId]
    }

    fun hasPairedLanguage(qId: String): Boolean {
        val pair = getPairedEntry(qId)
        return pair != null && pair.prompt.isNotBlank()
    }

    fun getDisplayQuestion(q: SscQuestion): SscQuestion {
        val st = _uiState.value
        val paired = getPairedEntry(q.id) ?: return q
        val sourceIsHindi = hasDevanagari(q.prompt)
        val wantEnglishPrimary = st.lang == "en"
        val wantHindiPrimary = st.lang == "hi"
        val shouldSwap = (wantEnglishPrimary && sourceIsHindi) || (wantHindiPrimary && !sourceIsHindi)
        if (!shouldSwap) return q
        val nextOpts = if (paired.options.size == q.options.size && paired.options.all(String::isNotBlank)) {
            paired.options
        } else {
            q.options
        }
        return q.copy(
            prompt = paired.prompt.ifBlank { q.prompt },
            options = nextOpts,
            explanation = paired.explanation.ifBlank { q.explanation },
            detail = paired.detail.ifBlank { q.detail },
            extra = paired.extra.ifBlank { q.extra },
            topicTag = paired.topicTag.ifBlank { q.topicTag },
        )
    }

    fun getSecondaryPrompt(qId: String, primaryPrompt: String): String? {
        val st = _uiState.value
        if (st.lang != "bi" && !st.readerPrefs.showBilingual) return null
        val pairedPrompt = getPairedEntry(qId)?.prompt?.trim().orEmpty()
        return if (pairedPrompt.isNotBlank() && !pairedPrompt.equals(primaryPrompt.trim(), ignoreCase = true)) {
            pairedPrompt
        } else {
            null
        }
    }

    fun getSecondaryAnswer(qId: String, primaryAnswer: String): String? {
        val st = _uiState.value
        if (st.lang != "bi" && !st.readerPrefs.showBilingual) return null
        val paired = getPairedEntry(qId) ?: return null
        val pairedAns = paired.answer.ifBlank { paired.options.firstOrNull().orEmpty() }.trim()
        return if (pairedAns.isNotBlank() && !pairedAns.equals(primaryAnswer.trim(), ignoreCase = true)) {
            pairedAns
        } else {
            null
        }
    }

    fun getSecondaryOptions(qId: String, primaryOptions: List<String>): List<String>? {
        val st = _uiState.value
        if (st.lang != "bi" && !st.readerPrefs.showBilingual) return null
        val paired = getPairedEntry(qId) ?: return null
        if (paired.options.size == primaryOptions.size && paired.options.all(String::isNotBlank)) {
            return paired.options
        }
        val pairedAns = paired.answer.trim()
        if (pairedAns.isNotBlank() && primaryOptions.isNotEmpty()) {
            return List(primaryOptions.size) { idx -> if (idx == 0) pairedAns else "" }
        }
        return null
    }

    private fun normExpText(s: String): String =
        s.lowercase().replace(Regex("[\\s.,;:!?•\\-–—()\\[\\]]+"), " ").trim()

    private fun dedupeExplanationDetail(explanation: String, detail: String): String {
        val det = detail.trim()
        if (det.isEmpty()) return ""
        val nExp = normExpText(explanation)
        val nDet = normExpText(det)
        return if (nDet.isEmpty() || nExp.contains(nDet)) "" else det
    }

    fun getSecondaryExplanation(qId: String, primaryExplanation: String): String? {
        val st = _uiState.value
        if (st.lang != "bi" && !st.readerPrefs.showBilingual) return null
        val paired = getPairedEntry(qId) ?: return null
        val cleanPairedDet = dedupeExplanationDetail(paired.explanation, paired.detail)
        val sec = listOf(paired.explanation.trim(), cleanPairedDet).filter(String::isNotBlank).joinToString(" • ").trim()
        val nSec = normExpText(sec)
        val nPrim = normExpText(primaryExplanation)
        return if (sec.isNotBlank() && nSec != nPrim) sec else null
    }

    fun translateQuestionById(qid: String, silent: Boolean = false) {
        val st = _uiState.value
        if (hasPairedLanguage(qid) || qid in st.translatingIds) return
        val rawQ = st.bank?.byId?.get(qid) ?: return
        val targetLang = if (hasDevanagari(rawQ.prompt)) "en" else "hi"
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    translatingIds = it.translatingIds + qid,
                    translationErrors = it.translationErrors - qid,
                )
            }
            try {
                val entry = aiService.translateQuestion(
                    promptText = rawQ.prompt,
                    options = rawQ.options,
                    correctAnswer = rawQ.correctAnswer,
                    explanation = rawQ.explanation,
                    detail = rawQ.detail,
                    targetLang = targetLang,
                )
                val snap = progressStore.saveAiTranslation(qid, entry)
                updateSnapshot(snap)
                _uiState.update { it.copy(translatingIds = it.translatingIds - qid) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        translatingIds = it.translatingIds - qid,
                        translationErrors = if (silent) it.translationErrors else it.translationErrors + (qid to (e.localizedMessage ?: "Translate error")),
                        statusBanner = if (silent) it.statusBanner else (e.localizedMessage ?: "Translation fail hua, retry karein.")
                    )
                }
            }
        }
    }

    fun translateVisibleBatch(qids: List<String>, maxCount: Int = 5) {
        val st = _uiState.value
        if (st.isBatchTranslating) return
        val missing = qids.filter { !hasPairedLanguage(it) && it !in st.translatingIds && st.bank?.byId?.containsKey(it) == true }.take(maxCount)
        if (missing.isEmpty()) {
            _uiState.update { it.copy(statusBanner = "Sab visible questions pehle se bilingual hain ✓") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isBatchTranslating = true) }
            var done = 0
            for (qid in missing) {
                val rawQ = _uiState.value.bank?.byId?.get(qid) ?: continue
                val targetLang = if (hasDevanagari(rawQ.prompt)) "en" else "hi"
                _uiState.update { it.copy(translatingIds = it.translatingIds + qid) }
                try {
                    val entry = aiService.translateQuestion(
                        promptText = rawQ.prompt,
                        options = rawQ.options,
                        correctAnswer = rawQ.correctAnswer,
                        explanation = rawQ.explanation,
                        detail = rawQ.detail,
                        targetLang = targetLang,
                    )
                    updateSnapshot(progressStore.saveAiTranslation(qid, entry))
                    done++
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    // keep going for remaining cards
                } finally {
                    _uiState.update { it.copy(translatingIds = it.translatingIds - qid) }
                }
            }
            _uiState.update {
                it.copy(
                    isBatchTranslating = false,
                    statusBanner = if (done > 0) "$done questions HI+EN bilingual save ho gaye ✓" else "Translate nahi ho paya. Network check karein."
                )
            }
        }
    }

    fun prefetchTranslationForActiveAndNext(items: List<QuizSessionItem>, index: Int) {
        if (_uiState.value.lang == "hi") return
        val targets = (index..index + 3).mapNotNull { items.getOrNull(it) }
        targets.forEach { item ->
            val rawQ = _uiState.value.bank?.byId?.get(item.id)
            if (rawQ != null && !hasPairedLanguage(item.id) && item.id !in _uiState.value.translatingIds) {
                translateQuestionById(item.id, silent = true)
            }
        }
    }

    fun upgradeQuestionToNtpc2026(rawQ: SscQuestion) {
        upgradeQuizItemToNtpc2026(toQuizItem(rawQ))
    }

    fun upgradeQuizItemToNtpc2026(item: QuizSessionItem) {
        val st = _uiState.value
        if (item.id in st.ntpcUpgradingIds) return
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    ntpcUpgradingIds = it.ntpcUpgradingIds + item.id,
                    ntpcUpgradeErrors = it.ntpcUpgradeErrors - item.id,
                )
            }
            try {
                val upgraded = aiService.upgradeToNtpc2026Question(
                    promptText = item.prompt,
                    options = item.options,
                    correctAnswer = item.options.firstOrNull().orEmpty(),
                    existingNote = listOf(item.explanation, item.detail).filter(String::isNotBlank).joinToString(" "),
                    sectionLabel = item.sectionLabel,
                )
                _uiState.update {
                    it.copy(
                        ntpcUpgradingIds = it.ntpcUpgradingIds - item.id,
                        ntpcUpgradedMcqs = it.ntpcUpgradedMcqs + (item.id to upgraded),
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        ntpcUpgradingIds = it.ntpcUpgradingIds - item.id,
                        ntpcUpgradeErrors = it.ntpcUpgradeErrors + (item.id to (e.localizedMessage ?: "NTPC upgrade failed.")),
                    )
                }
            }
        }
    }

    fun isAiMcqSavedInQuiz(srcId: String, mcq: AiGeneratedMcq?): Boolean {
        if (mcq == null) return false
        return _uiState.value.progress.savedAiBank.any { it.srcId == srcId && it.prompt == mcq.prompt }
    }

    fun saveAiMcqToQuizBank(srcId: String, si: Int, gi: Int, isComp: Boolean, mcq: AiGeneratedMcq) {
        if (mcq.options.size < 2 || mcq.prompt.isBlank()) return
        val existing = _uiState.value.progress.savedAiBank.any { it.srcId == srcId && it.prompt == mcq.prompt }
        if (existing) {
            _uiState.update { it.copy(statusBanner = "Pehle se Quiz bank me saved hai!") }
            return
        }
        val newId = "ai_${SscQuestionBankRepository.computeQid(mcq.prompt, mcq.options.first())}"
        val lvl = when (mcq.diff.lowercase()) {
            "easy" -> "easy"
            "medium", "mod" -> "mod"
            else -> "hard"
        }
        val saved = com.example.data.ssc.SavedAiQuestion(
            id = newId,
            srcId = srcId,
            si = si,
            gi = gi,
            isComp = isComp,
            prompt = mcq.prompt,
            options = mcq.options.take(4),
            explanation = mcq.explanation,
            diff = mcq.diff.ifBlank { "Hard" },
            level = lvl,
            ts = System.currentTimeMillis(),
        )
        viewModelScope.launch {
            val snap = progressStore.saveAiQuestionToBank(saved)
            _uiState.update {
                it.copy(
                    progress = snap,
                    statusBanner = "AI Question permanently Quiz me add ho gaya! (${snap.savedAiBank.size})",
                )
            }
        }
    }

    fun removeSavedAiQuestionBySource(srcId: String, mcq: AiGeneratedMcq?) {
        if (mcq == null) return
        val hit = _uiState.value.progress.savedAiBank.firstOrNull { it.srcId == srcId && it.prompt == mcq.prompt } ?: return
        removeSavedAiQuestion(hit.id)
    }

    fun removeSavedAiQuestion(id: String) {
        viewModelScope.launch {
            val snap = progressStore.removeAiQuestionFromBank(id)
            _uiState.update {
                it.copy(
                    progress = snap,
                    statusBanner = "AI Question Quiz bank se hata diya.",
                )
            }
        }
    }

    fun startSavedAiQuiz() {
        val saved = _uiState.value.progress.savedAiBank
        if (saved.isEmpty()) {
            _uiState.update { it.copy(statusBanner = "Abhi koi AI Question save nahi hai.") }
            return
        }
        val items = saved.shuffled().map { q ->
            val order = q.options.indices.shuffled(Random(System.nanoTime() xor q.id.hashCode().toLong()))
            QuizSessionItem(
                id = q.id,
                si = q.si,
                gi = q.gi,
                isComp = q.isComp,
                sectionLabel = "⭐ AI Saved Question",
                prompt = q.prompt,
                options = q.options,
                shuffledOrder = order,
                explanation = q.explanation,
                detail = "",
                extra = "",
                pageLabel = "",
                refLabel = "",
                level = q.level,
                currentLink = "",
            )
        }
        launchQuizSession(
            title = "⭐ Saved AI Questions (${items.size})",
            items = items,
            returnScreen = _uiState.value.currentScreen,
        )
    }

    private fun pickNtpc2026Pool(
        source: List<SscQuestion>,
        snap: SscProgressSnapshot,
        limit: Int,
    ): List<SscQuestion> {
        if (source.isEmpty()) return emptyList()
        val keywords = listOf(
            "नहीं", "असत्य", "कथन", "सुमेलित", "सही", "क्रम", "अधिनियम", "संशोधन", "अनुच्छेद", "योजना", "सूचकांक", "पुरस्कार",
            "not", "incorrect", "statement", "match", "arrange", "chronolog", "year", "article", "amendment", "scheme", "index", "award", "summit", "2025", "2026"
        )
        fun scoreOf(q: SscQuestion): Double {
            var s = Random.nextDouble(0.0, 2.5)
            if (q.isPyq) s += 3.0
            if (q.subjectIndex == 18 || q.subjectIndex == 7) s += 3.5 // CA 2026 + NTPC 2025 PYQ
            if (q.isComp) s += 1.0
            val m = snap.memory[q.id]
            val a = snap.attempts[q.id]
            if ((m != null && (m.box == 0 || m.wrong > 0)) || (a != null && a.wrong > a.correct / 2)) s += 2.2
            val pLower = q.prompt.lowercase()
            if (keywords.any { pLower.contains(it) }) s += 1.8
            if (q.prompt.length >= 65) s += 0.9
            if (q.detail.length >= 80) s += 0.6
            return s
        }
        return source.sortedByDescending(::scoreOf).take(limit.coerceIn(1, source.size)).shuffled()
    }

    // ---- Quiz Builders & Runner ----

    private fun toQuizItem(rawQ: SscQuestion): QuizSessionItem {
        val audit = _uiState.value.auditedQuestions[rawQ.id]
        val q = getDisplayQuestion(rawQ)
        val useOpts = if (audit != null && audit.upgradedOptions.size >= 4) audit.upgradedOptions else q.options
        val usePrompt = if (audit != null && audit.upgradedPrompt.isNotBlank()) audit.upgradedPrompt else q.prompt
        val useExp = if (audit != null && audit.explanation.isNotBlank()) audit.explanation else q.explanation
        val useDetail = if (audit != null) {
            buildString {
                if (audit.explanation.isNotBlank()) append(audit.explanation)
                if (audit.memoryTrick.isNotBlank()) {
                    if (isNotEmpty()) append("\n\n")
                    append("💡 Trick: ").append(audit.memoryTrick)
                }
                if (audit.examTrap.isNotBlank()) {
                    if (isNotEmpty()) append("\n")
                    append("⚠ Trap: ").append(audit.examTrap)
                }
                if (audit.teacherNote.isNotBlank()) {
                    if (isNotEmpty()) append("\n")
                    append("🎓 Specialist: ").append(audit.teacherNote)
                }
            }.ifBlank { q.detail }
        } else q.detail
        val useExtra = if (audit != null && audit.extraFacts.isNotEmpty()) {
            audit.extraFacts.joinToString(" • ")
        } else q.extra
        val useLevel = audit?.level?.takeIf { it in setOf("easy", "mod", "hard") } ?: q.level
        val order = useOpts.indices.shuffled(Random(System.nanoTime() xor q.id.hashCode().toLong()))
        return QuizSessionItem(
            id = q.id,
            si = q.subjectIndex,
            gi = q.chapterIndex,
            isComp = q.isComp,
            sectionLabel = q.sectionLabel,
            prompt = usePrompt,
            options = useOpts,
            shuffledOrder = order,
            explanation = useExp,
            detail = useDetail,
            extra = useExtra,
            pageLabel = "",
            refLabel = "",
            level = useLevel,
            currentLink = q.currentLink,
        )
    }

    fun startSubjectQuiz(subjectIndex: Int, limit: Int = 20, mode: String = "smart") {
        val bank = _uiState.value.bank ?: return
        val snap = _uiState.value.progress
        val pool = bank.bySubject.getOrNull(subjectIndex).orEmpty()
        if (pool.isEmpty()) return
        val subjName = bank.subjects.getOrNull(subjectIndex)?.name ?: "Subject"
        val picked = pickSmartPool(pool, snap, mode, limit)
        launchQuizSession(
            title = "$subjName · ${mode.replace('_', ' ').uppercase()}",
            items = picked.map(::toQuizItem),
            returnScreen = _uiState.value.currentScreen,
        )
    }

    fun startChapterQuiz(subjectIndex: Int, chapterIndex: Int, limit: Int = 25) {
        val bank = _uiState.value.bank ?: return
        val chap = bank.byChapter.getOrNull(subjectIndex)?.getOrNull(chapterIndex).orEmpty()
        if (chap.isEmpty()) return
        val chapName = bank.subjects.getOrNull(subjectIndex)?.chapters?.getOrNull(chapterIndex)?.name ?: "Chapter"
        launchQuizSession(
            title = chapName,
            items = chap.shuffled().take(limit).map(::toQuizItem),
            returnScreen = _uiState.value.currentScreen,
        )
    }

    fun startFilteredQuiz(title: String, questions: List<SscQuestion>, limit: Int = 25, shuffle: Boolean = true) {
        if (questions.isEmpty()) return
        val picked = if (shuffle) questions.shuffled().take(limit) else questions.take(limit)
        launchQuizSession(
            title = title,
            items = picked.map(::toQuizItem),
            returnScreen = _uiState.value.currentScreen,
        )
    }

    /**
     * Connects Smart Practice directly to the EXISTING SscQuestionBank (zero duplication).
     * Modes: "chapter" | "topic" | "difficulty" | "random" | "wrong" | "unattempted" | "bookmarked" | "revision"
     * When timedMinutes > 0, runs in the exam-style timed runner (ActiveDiag100Exam).
     */
    fun startSmartPracticeSession(
        title: String,
        mode: String,
        subjectIndex: Int? = null,
        chapterIndex: Int? = null,
        topicName: String = "",
        difficulty: String = "",
        limit: Int = 25,
        timedMinutes: Int = 0,
    ): Boolean {
        val bank = _uiState.value.bank ?: return false
        val snap = _uiState.value.progress
        val now = System.currentTimeMillis()
        val basePool: List<SscQuestion> = when {
            subjectIndex != null && chapterIndex != null ->
                bank.byChapter.getOrNull(subjectIndex)?.getOrNull(chapterIndex).orEmpty()
            subjectIndex != null ->
                bank.bySubject.getOrNull(subjectIndex).orEmpty()
            else -> bank.allQuestions
        }
        val filtered = when (mode) {
            "topic" -> if (topicName.isBlank()) basePool else basePool.filter {
                it.topicName.equals(topicName, ignoreCase = true) ||
                    it.topicTag.equals(topicName, ignoreCase = true)
            }
            "difficulty" -> if (difficulty.isBlank()) basePool else basePool.filter { it.level == difficulty }
            "wrong" -> basePool.filter { q ->
                val a = snap.attempts[q.id]
                val m = snap.memory[q.id]
                (a != null && a.wrong > 0 && a.lastOk == 0) ||
                    (m != null && m.wrong > 0 && m.box < 3 && q.id !in snap.known)
            }
            "unattempted" -> basePool.filter { (snap.attempts[it.id]?.attempts ?: 0) == 0 }
            "bookmarked" -> basePool.filter { it.id in snap.bookmarks }
            "revision" -> basePool.filter { q ->
                val box = snap.srsBoxes[q.id]
                val m = snap.memory[q.id]
                (box != null && box.nextDueTs <= now) ||
                    (box == null && m != null && (m.box == 0 || m.wrong > 0))
            }
            else -> basePool
        }
        if (filtered.isEmpty()) {
            _uiState.update { it.copy(statusBanner = "Iss filter mein koi question available nahi hai.") }
            return false
        }
        val picked = filtered.shuffled().take(limit.coerceIn(1, filtered.size))
        if (timedMinutes > 0) {
            val totalSec = (timedMinutes * 60).coerceAtLeast(60)
            stopDiagTimer()
            _uiState.update {
                it.copy(
                    activeDiagExam = ActiveDiag100Exam(
                        count = picked.size,
                        scope = "mix",
                        perQ = 1.0,
                        negPen = 1.0 / 3.0,
                        hasNeg = true,
                        hasTimer = true,
                        totalSeconds = totalSec,
                        remainingSeconds = totalSec,
                        items = picked.map(::toQuizItem),
                        examStyle = "ntpc_2026",
                    )
                )
            }
            startDiagTimer()
            navigateTo(SscSubScreen.DIAG_EXAM)
        } else {
            launchQuizSession(
                title = "$title (${picked.size})",
                items = picked.map(::toQuizItem),
                returnScreen = _uiState.value.currentScreen,
            )
        }
        return true
    }

    fun startQidsQuiz(title: String, qids: List<String>, limit: Int = 25): Boolean {
        val bank = _uiState.value.bank ?: return false
        val qs = qids.distinct().mapNotNull { bank.byId[it] }
        if (qs.isEmpty()) {
            _uiState.update { it.copy(statusBanner = "Iss list mein koi question nahi mila.") }
            return false
        }
        val picked = qs.shuffled().take(limit.coerceIn(1, qs.size))
        launchQuizSession(
            title = "$title (${picked.size})",
            items = picked.map(::toQuizItem),
            returnScreen = _uiState.value.currentScreen,
        )
        return true
    }

    fun startQidsRecall(title: String, qids: List<String>, limit: Int = 25): Boolean {
        val bank = _uiState.value.bank ?: return false
        val qs = qids.distinct().mapNotNull { bank.byId[it] }
        if (qs.isEmpty()) {
            _uiState.update { it.copy(statusBanner = "Revision ke liye koi card available nahi hai.") }
            return false
        }
        startRecallSession("$title (${qs.size.coerceAtMost(limit)})", qs.shuffled().take(limit.coerceIn(1, qs.size)))
        return true
    }

    /**
     * Launch RRB NTPC CBT-1 (100 Qs · 90m), CBT-2 (120 Qs · 90m), or Quick Sprint (50 Qs · 45m)
     * directly from the existing read-only SscQuestionBank.
     */
    fun startCbtMock(tier: Int, scope: String = "mix"): Boolean {
        val bank = _uiState.value.bank ?: return false
        val snap = _uiState.value.progress
        val targetCount = when (tier) {
            2 -> 120
            0 -> 50
            else -> 100
        }
        val totalSec = if (tier == 0) 45 * 60 else 90 * 60
        val gkAll = bank.allQuestions.filter { !it.isComp }
        val compAll = bank.allQuestions.filter { it.isComp }
        val chosenRaw = when (scope) {
            "gk" -> pickNtpc2026Pool(gkAll, snap, targetCount)
            "comp" -> pickNtpc2026Pool(compAll, snap, targetCount)
            else -> {
                val compCount = when (tier) { 2 -> 24; 0 -> 10; else -> 20 }
                val caCount = when (tier) { 2 -> 22; 0 -> 10; else -> 18 }
                val caPool = bank.bySubject.getOrNull(18).orEmpty()
                val coreGk = gkAll.filter { it.subjectIndex != 18 }
                val gkCount = (targetCount - compCount - caCount).coerceAtLeast(0)
                (pickNtpc2026Pool(coreGk, snap, gkCount) +
                    pickNtpc2026Pool(caPool, snap, caCount) +
                    pickNtpc2026Pool(compAll, snap, compCount)).shuffled()
            }
        }
        if (chosenRaw.isEmpty()) return false
        val perQ = if (tier == 0) 2.0 else 1.0
        val negPen = perQ / 3.0
        stopDiagTimer()
        _uiState.update {
            it.copy(
                activeDiagExam = ActiveDiag100Exam(
                    count = chosenRaw.size,
                    scope = scope,
                    perQ = perQ,
                    negPen = negPen,
                    hasNeg = true,
                    hasTimer = true,
                    totalSeconds = totalSec,
                    remainingSeconds = totalSec,
                    items = chosenRaw.map(::toQuizItem),
                    examStyle = "ntpc_2026",
                )
            )
        }
        startDiagTimer()
        navigateTo(SscSubScreen.DIAG_EXAM)
        return true
    }

    fun startSmartMixedQuiz(mode: String = "weak", limit: Int = 20) {
        val bank = _uiState.value.bank ?: return
        val snap = _uiState.value.progress
        val picked = pickSmartPool(bank.allQuestions, snap, mode, limit)
        val label = when (mode) {
            "weak" -> "Weak Questions Rescue"
            "bookmarked" -> "Bookmarked Revision"
            "easy_boost" -> "Easy Boost Quick Quiz"
            "comp" -> "Computer Awareness Mix"
            else -> "Smart GK + Computer Mix"
        }
        launchQuizSession(
            title = label,
            items = picked.map(::toQuizItem),
            returnScreen = _uiState.value.currentScreen,
        )
    }

    private fun pickSmartPool(
        source: List<SscQuestion>,
        snap: SscProgressSnapshot,
        mode: String,
        limit: Int,
    ): List<SscQuestion> {
        val filtered = when (mode) {
            "weak", "weak_quiz" -> source.filter { q ->
                val m = snap.memory[q.id]
                val a = snap.attempts[q.id]
                (m != null && (m.box == 0 || m.wrong > 0)) || (a != null && a.wrong > a.correct / 2)
            }.ifEmpty { source }
            "bookmarked" -> source.filter { it.id in snap.bookmarks }.ifEmpty { source }
            "easy_boost" -> source.filter { q ->
                val m = snap.memory[q.id]
                m != null && m.box >= 1 && m.box < 3
            }.ifEmpty { source }
            "comp" -> source.filter { it.isComp }.ifEmpty { source }
            else -> source
        }
        return filtered.shuffled().take(limit.coerceIn(1, filtered.size))
    }

    fun launchFixQuiz(filter: String = "all") {
        val bank = _uiState.value.bank ?: return
        val pack = _uiState.value.progress.fixPack ?: return
        val targets = pack.items.filter { it ->
            if (it.fixed) return@filter false
            when (filter) {
                "wrong" -> it.origStatus == "bad"
                "skip" -> it.origStatus == "skip"
                "gk" -> !it.isComp
                "comp" -> it.isComp
                else -> true
            }
        }
        val items = targets.mapNotNull { bank.byId[it.id] }.map(::toQuizItem)
        if (items.isEmpty()) {
            _uiState.update { it.copy(statusBanner = "Iss filter me sab fixes complete ho gaye! 🎉") }
            return
        }
        launchQuizSession(
            title = "Fix Quiz · ${filter.uppercase()} (${items.size})",
            items = items,
            isFixQuiz = true,
            returnScreen = SscSubScreen.FIXES,
        )
    }

    fun launchCustomAiTest(test: AiCustomTest) {
        val items = test.mcqs.mapIndexed { idx, m ->
            val order = m.options.indices.shuffled(Random(System.nanoTime() + idx))
            QuizSessionItem(
                id = m.bankId ?: "${test.id}_q$idx",
                si = test.si.coerceAtLeast(0),
                gi = 0,
                isComp = false,
                sectionLabel = "AI Test · ${m.diff}",
                prompt = m.prompt,
                options = m.options,
                shuffledOrder = order,
                explanation = m.explanation,
                detail = "",
                extra = "",
                pageLabel = "",
                refLabel = test.title,
            )
        }
        if (items.isEmpty()) return
        launchQuizSession(
            title = test.title,
            items = items,
            isCustomAiQuiz = true,
            returnScreen = SscSubScreen.AI_TUTOR,
        )
    }

    private fun launchQuizSession(
        title: String,
        items: List<QuizSessionItem>,
        isFixQuiz: Boolean = false,
        isCustomAiQuiz: Boolean = false,
        returnScreen: SscSubScreen = SscSubScreen.DASHBOARD,
    ) {
        if (items.isEmpty()) return
        autoAdvanceJob?.cancel()
        quizQuestionStartedAtMs = System.currentTimeMillis()
        _uiState.update {
            it.copy(
                activeQuiz = ActiveQuizSession(
                    title = title,
                    items = items,
                    autoAdvance = it.quizAutoAdvance,
                    returnScreen = returnScreen,
                    isFixQuiz = isFixQuiz,
                    isCustomAiQuiz = isCustomAiQuiz,
                )
            )
        }
        navigateTo(SscSubScreen.QUIZ)
    }

    fun toggleQuizAutoAdvance() {
        val next = !_uiState.value.quizAutoAdvance
        uiPrefs.edit().putBoolean("quiz_auto_advance", next).apply()
        _uiState.update { st ->
            st.copy(
                quizAutoAdvance = next,
                activeQuiz = st.activeQuiz?.copy(autoAdvance = next),
            )
        }
    }

    fun setWrongReason(qid: String, reason: String) {
        viewModelScope.launch {
            val snap = progressStore.setWrongReason(qid, reason)
            updateSnapshot(snap)
        }
    }

    fun answerQuizOption(origOptIdx: Int) {
        val qState = _uiState.value.activeQuiz ?: return
        if (qState.answered || qState.isFinished) return
        val item = qState.items.getOrNull(qState.currentIndex) ?: return
        val isOk = origOptIdx == 0
        val nextStreak = if (isOk) qState.currentStreak + 1 else 0
        val nextBest = maxOf(qState.bestSessionStreak, nextStreak)
        val nextWrongIds = if (!isOk && item.id !in qState.wrongIds) qState.wrongIds + item.id else qState.wrongIds
        _uiState.update {
            it.copy(
                activeQuiz = qState.copy(
                    selectedOrigIdx = origOptIdx,
                    answered = true,
                    correctCount = qState.correctCount + if (isOk) 1 else 0,
                    wrongCount = qState.wrongCount + if (!isOk) 1 else 0,
                    currentStreak = nextStreak,
                    bestSessionStreak = nextBest,
                    wrongIds = nextWrongIds,
                    answersByIndex = qState.answersByIndex + (qState.currentIndex to origOptIdx),
                )
            )
        }
        if (isOk && nextBest > _uiState.value.progress.bestStreak) {
            viewModelScope.launch { updateSnapshot(progressStore.updateBestStreak(nextBest)) }
        }
        if (!qState.isCustomAiQuiz || _uiState.value.bank?.byId?.containsKey(item.id) == true) {
            val elapsedMs = if (quizQuestionStartedAtMs > 0L) {
                (System.currentTimeMillis() - quizQuestionStartedAtMs).coerceIn(100L, 600_000L)
            } else 0L
            val chapterKey = "${item.si}:${item.gi}"
            viewModelScope.launch {
                val (snap, newMast) = progressStore.recordAttempt(
                    qid = item.id,
                    ok = isOk,
                    bumpDaily = true,
                    chapter = chapterKey,
                    chosenOption = origOptIdx,
                    timeTakenMs = elapsedMs,
                    mode = "practice",
                )
                updateSnapshot(snap)
                if (newMast) {
                    _uiState.update { st ->
                        st.copy(
                            activeQuiz = st.activeQuiz?.let { aq ->
                                aq.copy(newlyMasteredCount = aq.newlyMasteredCount + 1)
                            }
                        )
                    }
                }
            }
        }
        if (isOk && qState.autoAdvance) {
            autoAdvanceJob?.cancel()
            autoAdvanceJob = viewModelScope.launch {
                delay(950L)
                if (_uiState.value.activeQuiz?.currentIndex == qState.currentIndex &&
                    _uiState.value.activeQuiz?.answered == true
                ) {
                    nextQuizQuestion()
                }
            }
        }
    }

    fun skipQuizQuestion() {
        val qState = _uiState.value.activeQuiz ?: return
        if (qState.answered || qState.isFinished) return
        autoAdvanceJob?.cancel()
        val item = qState.items.getOrNull(qState.currentIndex)
        val nextWrongIds = if (item != null && item.id !in qState.wrongIds) qState.wrongIds + item.id else qState.wrongIds
        if (qState.currentIndex + 1 >= qState.items.size) {
            _uiState.update {
                it.copy(
                    activeQuiz = qState.copy(
                        skippedCount = qState.skippedCount + 1,
                        wrongIds = nextWrongIds,
                        isFinished = true
                    )
                )
            }
            progressStore.flushCloudSync()
        } else {
            val nextIdx = qState.currentIndex + 1
            val prevAns = qState.answersByIndex[nextIdx]
            quizQuestionStartedAtMs = System.currentTimeMillis()
            _uiState.update {
                it.copy(
                    activeQuiz = qState.copy(
                        currentIndex = nextIdx,
                        skippedCount = qState.skippedCount + 1,
                        wrongIds = nextWrongIds,
                        selectedOrigIdx = prevAns,
                        answered = prevAns != null,
                    )
                )
            }
        }
    }

    fun retryWrongFromQuiz() {
        val qState = _uiState.value.activeQuiz ?: return
        val wrongItems = qState.items.filter { it.id in qState.wrongIds }
        if (wrongItems.isEmpty()) return
        launchQuizSession(
            title = "Retry Wrong (${wrongItems.size})",
            items = wrongItems.shuffled(),
            isFixQuiz = qState.isFixQuiz,
            isCustomAiQuiz = qState.isCustomAiQuiz,
            returnScreen = qState.returnScreen,
        )
    }

    fun nextQuizQuestion() {
        autoAdvanceJob?.cancel()
        val qState = _uiState.value.activeQuiz ?: return
        if (qState.currentIndex + 1 >= qState.items.size) {
            _uiState.update { it.copy(activeQuiz = qState.copy(isFinished = true)) }
            progressStore.flushCloudSync()
        } else {
            val nextIdx = qState.currentIndex + 1
            val prevAns = qState.answersByIndex[nextIdx]
            quizQuestionStartedAtMs = System.currentTimeMillis()
            _uiState.update {
                it.copy(
                    activeQuiz = qState.copy(
                        currentIndex = nextIdx,
                        selectedOrigIdx = prevAns,
                        answered = prevAns != null,
                    )
                )
            }
        }
    }

    fun prevQuizQuestion() {
        autoAdvanceJob?.cancel()
        val qState = _uiState.value.activeQuiz ?: return
        if (qState.isFinished || qState.currentIndex <= 0) return
        val prevIdx = qState.currentIndex - 1
        val prevAns = qState.answersByIndex[prevIdx]
        quizQuestionStartedAtMs = System.currentTimeMillis()
        _uiState.update {
            it.copy(
                activeQuiz = qState.copy(
                    currentIndex = prevIdx,
                    selectedOrigIdx = prevAns,
                    answered = prevAns != null,
                )
            )
        }
    }

    fun exitQuiz() {
        val target = _uiState.value.activeQuiz?.returnScreen ?: SscSubScreen.DASHBOARD
        _uiState.update { it.copy(activeQuiz = null) }
        navigateTo(target, clearStack = target == SscSubScreen.DASHBOARD)
    }

    // ---- 100-Marks Diagnostic Mock Test ----

    fun updateDiagSetup(cfg: Diag100SetupConfig) {
        _uiState.update { it.copy(diagSetup = cfg) }
    }

    fun startDiag100Test() {
        val bank = _uiState.value.bank ?: return
        val cfg = _uiState.value.diagSetup
        val snap = _uiState.value.progress
        val isNtpc = cfg.examStyle == "ntpc_2026"
        val gkAll = bank.allQuestions.filter { !it.isComp }
        val compAll = bank.allQuestions.filter { it.isComp }

        val chosenRaw = when (cfg.scope) {
            "gk" -> if (isNtpc) pickNtpc2026Pool(gkAll, snap, cfg.count) else gkAll.shuffled().take(cfg.count)
            "comp" -> if (isNtpc) pickNtpc2026Pool(compAll, snap, cfg.count) else compAll.shuffled().take(cfg.count)
            else -> {
                val safeCount = cfg.count.coerceAtLeast(10)
                val compCount = (safeCount * 0.20f).toInt().coerceIn(1, compAll.size.coerceAtLeast(1))
                val caPool = bank.bySubject.getOrNull(18).orEmpty()
                val caCount = if (isNtpc && caPool.isNotEmpty()) (safeCount * 0.18f).toInt().coerceIn(0, caPool.size) else 0
                val coreGk = gkAll.filter { it.subjectIndex != 18 }
                val gkCount = (safeCount - compCount - caCount).coerceAtLeast(0)
                if (isNtpc) {
                    (pickNtpc2026Pool(coreGk, snap, gkCount) +
                        pickNtpc2026Pool(caPool, snap, caCount) +
                        pickNtpc2026Pool(compAll, snap, compCount)).shuffled()
                } else {
                    (gkAll.shuffled().take((safeCount - compCount).coerceAtLeast(0)) + compAll.shuffled().take(compCount)).shuffled()
                }
            }
        }
        if (chosenRaw.isEmpty()) return
        val perQ = if (cfg.count == 50) 2.0 else 1.0
        val negPen = if (!cfg.hasNeg) 0.0 else if (isNtpc) perQ / 3.0 else perQ * 0.25
        val totalSec = when {
            cfg.count == 50 -> 45 * 60
            cfg.count == 100 && isNtpc -> 90 * 60
            cfg.count == 100 -> 60 * 60
            else -> (chosenRaw.size * (if (isNtpc) 54 else 36)).coerceAtLeast(600)
        }

        _uiState.update {
            it.copy(
                activeDiagExam = ActiveDiag100Exam(
                    count = chosenRaw.size,
                    scope = cfg.scope,
                    perQ = perQ,
                    negPen = negPen,
                    hasNeg = cfg.hasNeg,
                    hasTimer = cfg.hasTimer,
                    totalSeconds = totalSec,
                    remainingSeconds = totalSec,
                    items = chosenRaw.map(::toQuizItem),
                    examStyle = cfg.examStyle,
                )
            )
        }
        startDiagTimer()
        navigateTo(SscSubScreen.DIAG_EXAM)
    }

    fun startSubjectJaanchTest(
        subjectIndices: List<Int>,
        count: Int = 25,
        hasNeg: Boolean = true,
        statusFilter: String = "all",
    ): Boolean {
        val bank = _uiState.value.bank ?: return false
        val snap = _uiState.value.progress
        val rawPool = subjectIndices.flatMap { si -> bank.bySubject.getOrNull(si).orEmpty() }.distinctBy { it.id }
        val pool = when (statusFilter) {
            "unattempted" -> rawPool.filter { it.id !in snap.attempts }
            "wrong" -> rawPool.filter { q ->
                val st = snap.attempts[q.id]
                st != null && st.wrong > 0 && st.lastOk == 0
            }
            "saved" -> rawPool.filter { it.id in snap.bookmarks }
            "mastered" -> rawPool.filter { q ->
                val st = snap.attempts[q.id]
                q.id in snap.known || (st != null && st.correct > 0 && st.lastOk == 1)
            }
            else -> rawPool
        }
        if (pool.isEmpty()) return false
        val picked = pickNtpc2026Pool(pool, snap, count.coerceIn(1, pool.size))
        val perQ = 1.0
        val negPen = if (hasNeg) perQ / 3.0 else 0.0
        val totalSec = (picked.size * 54).coerceAtLeast(300)
        stopDiagTimer()
        _uiState.update {
            it.copy(
                activeDiagExam = ActiveDiag100Exam(
                    count = picked.size,
                    scope = if (pool.all { q -> q.isComp }) "comp" else "gk",
                    perQ = perQ,
                    negPen = negPen,
                    hasNeg = hasNeg,
                    hasTimer = true,
                    totalSeconds = totalSec,
                    remainingSeconds = totalSec,
                    items = picked.map(::toQuizItem),
                    examStyle = "ntpc_2026",
                )
            )
        }
        startDiagTimer()
        navigateTo(SscSubScreen.DIAG_EXAM)
        return true
    }

    private fun startDiagTimer() {
        stopDiagTimer()
        timerJob = viewModelScope.launch {
            while (true) {
                delay(1000L)
                val exam = _uiState.value.activeDiagExam ?: break
                if (!exam.hasTimer) continue
                if (exam.remainingSeconds <= 1) {
                    submitDiag100Exam()
                    break
                }
                _uiState.update {
                    it.copy(activeDiagExam = exam.copy(remainingSeconds = exam.remainingSeconds - 1))
                }
            }
        }
    }

    private fun stopDiagTimer() {
        timerJob?.cancel()
        timerJob = null
    }

    private fun accumulateDiagDwell(exam: ActiveDiag100Exam, now: Long = System.currentTimeMillis()): Map<Int, Long> {
        val elapsed = (now - exam.questionStartedAt).coerceIn(0L, 600_000L)
        val prev = exam.perQuestionMs[exam.currentIndex] ?: 0L
        return exam.perQuestionMs + (exam.currentIndex to (prev + elapsed))
    }

    fun selectDiagAnswer(index: Int, origOptIdx: Int) {
        _uiState.update { st ->
            val exam = st.activeDiagExam ?: return@update st
            st.copy(
                activeDiagExam = exam.copy(
                    answers = exam.answers + (index to origOptIdx),
                    visitedIndices = exam.visitedIndices + index,
                )
            )
        }
    }

    fun clearDiagAnswer(index: Int) {
        _uiState.update { st ->
            val exam = st.activeDiagExam ?: return@update st
            st.copy(activeDiagExam = exam.copy(answers = exam.answers - index))
        }
    }

    fun toggleDiagReviewMark(index: Int) {
        _uiState.update { st ->
            val exam = st.activeDiagExam ?: return@update st
            val next = if (index in exam.markedReview) exam.markedReview - index else exam.markedReview + index
            st.copy(activeDiagExam = exam.copy(markedReview = next))
        }
    }

    fun jumpToDiagQuestion(index: Int) {
        val now = System.currentTimeMillis()
        _uiState.update { st ->
            val exam = st.activeDiagExam ?: return@update st
            val nextIdx = index.coerceIn(0, exam.items.lastIndex)
            val updatedMs = if (nextIdx != exam.currentIndex) accumulateDiagDwell(exam, now) else exam.perQuestionMs
            st.copy(
                activeDiagExam = exam.copy(
                    currentIndex = nextIdx,
                    visitedIndices = exam.visitedIndices + nextIdx,
                    perQuestionMs = updatedMs,
                    questionStartedAt = if (nextIdx != exam.currentIndex) now else exam.questionStartedAt,
                )
            )
        }
    }

    fun markAndNextDiag(index: Int) {
        val now = System.currentTimeMillis()
        _uiState.update { st ->
            val exam = st.activeDiagExam ?: return@update st
            val nextIdx = (index + 1).coerceIn(0, exam.items.lastIndex)
            val updatedMs = if (nextIdx != exam.currentIndex) accumulateDiagDwell(exam, now) else exam.perQuestionMs
            st.copy(
                activeDiagExam = exam.copy(
                    markedReview = exam.markedReview + index,
                    currentIndex = nextIdx,
                    visitedIndices = exam.visitedIndices + index + nextIdx,
                    perQuestionMs = updatedMs,
                    questionStartedAt = if (nextIdx != exam.currentIndex) now else exam.questionStartedAt,
                )
            )
        }
    }

    fun submitDiag100Exam() {
        val exam = _uiState.value.activeDiagExam ?: return
        val bank = _uiState.value.bank ?: return
        stopDiagTimer()
        val finalDwell = accumulateDiagDwell(exam, System.currentTimeMillis())

        var ok = 0
        var bad = 0
        var skip = 0
        var gkTot = 0; var gkOk = 0; var gkBad = 0; var gkSkip = 0
        var coTot = 0; var coOk = 0; var coBad = 0; var coSkip = 0

        data class SubAcc(var tot: Int = 0, var ok: Int = 0, var bad: Int = 0, var skip: Int = 0)
        val bySub = HashMap<Int, SubAcc>()
        val byChap = HashMap<String, Diag100WeakChapter>()
        val review = ArrayList<Diag100ReviewItem>(exam.items.size)

        exam.items.forEachIndexed { idx, item ->
            val sel = exam.answers[idx]
            val status = when {
                sel == null -> "skip"
                sel == 0 -> "ok"
                else -> "bad"
            }
            when (status) {
                "ok" -> ok++
                "bad" -> bad++
                else -> skip++
            }
            if (item.isComp) {
                coTot++
                if (status == "ok") coOk++ else if (status == "bad") coBad++ else coSkip++
            } else {
                gkTot++
                if (status == "ok") gkOk++ else if (status == "bad") gkBad++ else gkSkip++
            }
            val sa = bySub.getOrPut(item.si) { SubAcc() }
            sa.tot++
            if (status == "ok") sa.ok++ else if (status == "bad") sa.bad++ else sa.skip++

            if (status != "ok") {
                val cKey = "${item.si}_${item.gi}"
                val prev = byChap[cKey]
                val sName = bank.subjects.getOrNull(item.si)?.name ?: "Subject"
                val cName = bank.subjects.getOrNull(item.si)?.chapters?.getOrNull(item.gi)?.name ?: "Chapter"
                byChap[cKey] = Diag100WeakChapter(
                    si = item.si,
                    gi = item.gi,
                    subject = sName,
                    chapter = cName,
                    isComp = item.isComp,
                    wrong = (prev?.wrong ?: 0) + if (status == "bad") 1 else 0,
                    skipped = (prev?.skipped ?: 0) + if (status == "skip") 1 else 0,
                    total = (prev?.total ?: 0) + 1,
                )
            }
            review.add(
                Diag100ReviewItem(
                    id = item.id,
                    si = item.si,
                    gi = item.gi,
                    isComp = item.isComp,
                    status = status,
                    selOrigIdx = sel ?: -1,
                    timeMs = (finalDwell[idx] ?: 0L).coerceIn(0L, 600_000L),
                )
            )
        }

        fun split(tot: Int, c: Int, w: Int, sk: Int): Diag100SectionSplit {
            val raw = c * exam.perQ
            val neg = w * exam.negPen
            val score = ((raw - neg) * 100.0).roundToInt() / 100.0
            val att = c + w
            return Diag100SectionSplit(
                total = tot,
                correct = c,
                wrong = w,
                skipped = sk,
                rawMarks = raw,
                negMarks = neg,
                score = score,
                maxMarks = tot * exam.perQ,
                accuracy = if (att > 0) ((c * 100f) / att).roundToInt() else 0,
            )
        }

        val rawMarks = ok * exam.perQ
        val negMarks = bad * exam.negPen
        val finalScore = ((rawMarks - negMarks) * 100.0).roundToInt() / 100.0
        val att = ok + bad
        val accuracy = if (att > 0) ((ok * 100f) / att).roundToInt() else 0
        val timeUsed = ((System.currentTimeMillis() - exam.startedAt) / 1000L).toInt().coerceAtLeast(1)

        val subjStats = bySub.entries.map { (si, s) ->
            val sObj = bank.subjects.getOrNull(si)
            val sAtt = s.ok + s.bad
            Diag100SubjectStat(
                si = si,
                name = sObj?.name ?: "Subject $si",
                isComp = sObj?.isComp == true,
                total = s.tot,
                correct = s.ok,
                wrong = s.bad,
                skipped = s.skip,
                score = ((s.ok * exam.perQ - s.bad * exam.negPen) * 100.0).roundToInt() / 100.0,
                maxMarks = s.tot * exam.perQ,
                accuracy = if (sAtt > 0) ((s.ok * 100f) / sAtt).roundToInt() else 0,
            )
        }.sortedBy { it.accuracy }

        val weakChaps = byChap.values
            .sortedByDescending { it.wrong * 2 + it.skipped }
            .take(10)

        val report = Diag100Report(
            id = "d100_${System.currentTimeMillis()}",
            ts = System.currentTimeMillis(),
            count = exam.count,
            scope = exam.scope,
            perQ = exam.perQ,
            negPen = exam.negPen,
            hasNeg = exam.hasNeg,
            timeSec = timeUsed,
            correct = ok,
            wrong = bad,
            skipped = skip,
            rawMarks = rawMarks,
            negMarks = negMarks,
            score = finalScore,
            accuracy = accuracy,
            gk = split(gkTot, gkOk, gkBad, gkSkip),
            comp = split(coTot, coOk, coBad, coSkip),
            subjects = subjStats,
            weakChaps = weakChaps,
            review = review,
            examStyle = exam.examStyle,
        )

        _uiState.update {
            it.copy(
                activeDiagExam = null,
                viewedReportId = report.id,
                currentScreen = SscSubScreen.DIAG_REPORT,
                screenStack = listOf(SscSubScreen.DASHBOARD, SscSubScreen.DIAG_SETUP),
            )
        }

        viewModelScope.launch {
            // Save all answered mock items atomically in ONE Room write + ONE cloud sync schedule
            val answeredCount = review.count { it.status != "skip" }.coerceAtLeast(1)
            val avgMs = ((timeUsed * 1000L) / answeredCount).coerceIn(0L, 600_000L)
            val batch = review.filter { it.status != "skip" }.map { r ->
                SscSyncedProgressStore.AttemptEntry(
                    qid = r.id,
                    ok = r.status == "ok",
                    chapter = "${r.si}:${r.gi}",
                    chosenOption = r.selOrigIdx,
                    timeTakenMs = r.timeMs.takeIf { it > 0L } ?: avgMs,
                    mode = "mock",
                )
            }
            if (batch.isNotEmpty()) {
                progressStore.recordAttemptBatch(batch, bumpDaily = true)
            }
            val snap = progressStore.saveDiag100Report(report)
            updateSnapshot(snap)
            // Automatically run Gemini AI prescription right after finishing the 100-marks test!
            generateDiag100AiRx(report)
        }
    }

    fun openDiagReport(reportId: String) {
        _uiState.update { it.copy(viewedReportId = reportId, diagAiError = null) }
        navigateTo(SscSubScreen.DIAG_REPORT)
    }

    fun startDiagReportMistakesQuiz(report: Diag100Report): Boolean {
        val bank = _uiState.value.bank ?: return false
        val mistakeIds = report.review
            .filter { it.status == "bad" || it.status == "skip" }
            .map { it.id }
            .distinct()
        val items = mistakeIds.mapNotNull { bank.byId[it] }.map(::toQuizItem)
        if (items.isEmpty()) return false
        launchQuizSession(
            title = "Mock Mistakes (${items.size})",
            items = items,
            isFixQuiz = true,
            returnScreen = SscSubScreen.DIAG_REPORT,
        )
        return true
    }

    fun startWeakChapterQuiz(subjectIndex: Int, chapterIndex: Int, limit: Int = 20): Boolean {
        val bank = _uiState.value.bank ?: return false
        val snap = _uiState.value.progress
        val chapterQs = bank.byChapter.getOrNull(subjectIndex)?.getOrNull(chapterIndex).orEmpty()
        if (chapterQs.isEmpty()) return false
        val weakFirst = chapterQs.sortedByDescending { q ->
            val m = snap.memory[q.id]
            val a = snap.attempts[q.id]
            when {
                m != null && q.id !in snap.known && m.wrong > 0 -> 100 + m.wrong
                a == null || a.attempts == 0 -> 50
                else -> 0
            }
        }
        val picked = weakFirst.take(limit.coerceIn(1, weakFirst.size)).shuffled()
        val chapName = bank.subjects.getOrNull(subjectIndex)?.chapters?.getOrNull(chapterIndex)?.name ?: "Chapter Practice"
        launchQuizSession(
            title = chapName,
            items = picked.map(::toQuizItem),
            returnScreen = _uiState.value.currentScreen,
        )
        return true
    }

    fun generateDiag100AiRx(report: Diag100Report) {
        if (_uiState.value.isAnalyzingDiagId == report.id) return
        viewModelScope.launch {
            _uiState.update { it.copy(isAnalyzingDiagId = report.id, diagAiError = null) }
            try {
                val rx = aiService.analyzeDiag100(report)
                val snap = progressStore.updateDiag100AiRx(report.id, rx)
                updateSnapshot(snap)
                _uiState.update { it.copy(isAnalyzingDiagId = null) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isAnalyzingDiagId = null,
                        diagAiError = e.localizedMessage ?: "AI analysis failed."
                    )
                }
            }
        }
    }

    // ---- Fixes Screen ----

    fun toggleFixItem(qid: String) {
        viewModelScope.launch { updateSnapshot(progressStore.toggleFixItem(qid)) }
    }

    fun toggleFixTask(tid: String) {
        viewModelScope.launch { updateSnapshot(progressStore.toggleFixTask(tid)) }
    }

    fun rebuildFixesFromLatest() {
        val latest = _uiState.value.progress.diagReports.firstOrNull() ?: return
        viewModelScope.launch {
            updateSnapshot(progressStore.rebuildFixesFromReport(latest))
            _uiState.update { it.copy(statusBanner = "Latest test se Fix Report Card refreshed!") }
        }
    }

    // ---- AI Explain Card (Per Question) ----

    fun setExplainDepth(qid: String, depth: String) {
        _uiState.update {
            it.copy(aiExplainActiveDepth = it.aiExplainActiveDepth + (qid to depth))
        }
    }

    fun requestAiExplain(q: QuizSessionItem, depth: String = "simple", forceRefresh: Boolean = false) {
        val dKey = if (depth == "deep") "deep" else "simple"
        setExplainDepth(q.id, dKey)
        if (!forceRefresh && _uiState.value.progress.aiExplainCache[q.id]?.containsKey(dKey) == true) {
            return
        }
        val loadingKey = "${q.id}:$dKey"
        if (loadingKey in _uiState.value.aiExplainLoadingIds) return
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    aiExplainLoadingIds = it.aiExplainLoadingIds + loadingKey,
                    aiExplainErrors = it.aiExplainErrors - q.id,
                )
            }
            try {
                val card = aiService.explainQuestion(
                    promptText = q.prompt,
                    options = q.options,
                    correctAnswer = q.options.firstOrNull().orEmpty(),
                    existingNote = listOf(q.explanation, q.detail).filter(String::isNotBlank).joinToString(" "),
                    sectionLabel = q.sectionLabel,
                    depth = dKey,
                    lang = _uiState.value.lang,
                )
                val snap = progressStore.saveAiExplainCard(q.id, card)
                updateSnapshot(snap)
                _uiState.update { it.copy(aiExplainLoadingIds = it.aiExplainLoadingIds - loadingKey) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        aiExplainLoadingIds = it.aiExplainLoadingIds - loadingKey,
                        aiExplainErrors = it.aiExplainErrors + (q.id to (e.localizedMessage ?: "AI Explain error"))
                    )
                }
            }
        }
    }

    fun requestAiExplainForBankQuestion(rawQ: SscQuestion, depth: String = "simple", forceRefresh: Boolean = false) {
        requestAiExplain(toQuizItem(rawQ), depth, forceRefresh)
    }

    private var explainBatchJob: Job? = null

    fun explainVisibleBatch(qids: List<String>, maxCount: Int = 3) {
        val bank = _uiState.value.bank ?: return
        val targets = qids.distinct()
            .filter { id ->
                _uiState.value.progress.aiExplainCache[id]?.containsKey("simple") != true &&
                    "${id}:simple" !in _uiState.value.aiExplainLoadingIds
            }
            .take(maxCount)
        if (targets.isEmpty() || explainBatchJob?.isActive == true) return
        explainBatchJob = viewModelScope.launch {
            for (qid in targets) {
                val rawQ = bank.byId[qid] ?: continue
                if (_uiState.value.progress.aiExplainCache[qid]?.containsKey("simple") == true) continue
                val loadingKey = "$qid:simple"
                _uiState.update {
                    it.copy(
                        aiExplainLoadingIds = it.aiExplainLoadingIds + loadingKey,
                        aiExplainErrors = it.aiExplainErrors - qid,
                    )
                }
                try {
                    val card = aiService.explainQuestion(
                        promptText = rawQ.prompt,
                        options = rawQ.options,
                        correctAnswer = rawQ.correctAnswer,
                        existingNote = listOf(rawQ.explanation, rawQ.detail).filter(String::isNotBlank).joinToString(" "),
                        sectionLabel = rawQ.sectionLabel,
                        depth = "simple",
                        lang = if (_uiState.value.lang == "en") "en" else "hi",
                    )
                    val snap = progressStore.saveAiExplainCard(qid, card)
                    updateSnapshot(snap)
                    _uiState.update { it.copy(aiExplainLoadingIds = it.aiExplainLoadingIds - loadingKey) }
                } catch (e: CancellationException) {
                    _uiState.update { it.copy(aiExplainLoadingIds = it.aiExplainLoadingIds - loadingKey) }
                    throw e
                } catch (e: Exception) {
                    _uiState.update {
                        it.copy(
                            aiExplainLoadingIds = it.aiExplainLoadingIds - loadingKey,
                            aiExplainErrors = it.aiExplainErrors + (qid to (e.localizedMessage ?: "AI Explain error")),
                        )
                    }
                    // Stop batch early if network/auth/rate-limit error hits
                    break
                }
            }
        }
    }

    // ---- Complete AI GK Tutor ----

    private fun buildTelemetrySummary(): String {
        val st = _uiState.value
        val bank = st.bank ?: return "{}"
        val ov = st.overallStats
        val weakSubs = st.subjectStats.values
            .filter { it.attempted > 0 }
            .sortedBy { it.accuracy }
            .take(5)
            .map { "${bank.subjects.getOrNull(it.subjectIndex)?.name}: ${it.accuracy}% (${it.wrong} wrong)" }
        val strongSubs = st.subjectStats.values
            .filter { it.attempted > 0 }
            .sortedByDescending { it.accuracy }
            .take(3)
            .map { "${bank.subjects.getOrNull(it.subjectIndex)?.name}: ${it.accuracy}%" }
        return JSONObject().apply {
            put("readiness", "${ov.readiness}%")
            put("accuracy", "${ov.accuracy}%")
            put("attempted", ov.attemptedQuestions)
            put("mastered", ov.masteredCount)
            put("weak", ov.weakCount)
            put("today", ov.todayCount)
            put("pendingFixes", st.progress.fixPack?.pendingCount ?: 0)
            put("latestDiagScore", st.progress.diagReports.firstOrNull()?.score ?: "none")
            put("weakSubjects", JSONArray(weakSubs))
            put("strongSubjects", JSONArray(strongSubs))
        }.toString()
    }

    fun generateDailyPlan() {
        if (_uiState.value.isGeneratingPlan) return
        viewModelScope.launch {
            _uiState.update { it.copy(isGeneratingPlan = true, aiGlobalError = null) }
            try {
                val plan = aiService.generateDailyPlan(buildTelemetrySummary())
                updateSnapshot(progressStore.saveAiPlan(plan))
                _uiState.update { it.copy(isGeneratingPlan = false) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isGeneratingPlan = false,
                        aiGlobalError = e.localizedMessage ?: "Plan generate nahi ho paya."
                    )
                }
            }
        }
    }

    fun generateCustomAiTest(subjectIndex: Int, topic: String, difficulty: String, count: Int) {
        if (_uiState.value.isGeneratingTest) return
        val bank = _uiState.value.bank ?: return
        val subjName = if (subjectIndex < 0) "SSC GK + Computer Mix" else bank.subjects.getOrNull(subjectIndex)?.name ?: "SSC GK"
        viewModelScope.launch {
            _uiState.update { it.copy(isGeneratingTest = true, aiGlobalError = null) }
            try {
                val test = aiService.generateCustomTest(
                    subjectName = subjName,
                    subjectIndex = subjectIndex.coerceAtLeast(0),
                    topic = topic,
                    difficulty = difficulty,
                    count = count,
                    telemetryContext = buildTelemetrySummary(),
                )
                updateSnapshot(progressStore.saveAiCustomTest(test))
                _uiState.update { it.copy(isGeneratingTest = false, statusBanner = "AI Test ready: ${test.title}") }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isGeneratingTest = false,
                        aiGlobalError = e.localizedMessage ?: "AI Test generate nahi ho paya."
                    )
                }
            }
        }
    }

    fun sendChatMessage(text: String) {
        val clean = text.trim()
        if (clean.isEmpty() || _uiState.value.isChatting) return
        val userMsg = AiChatMessage(role = "user", text = clean)
        val updatedHistory = _uiState.value.progress.aiChat + userMsg
        viewModelScope.launch {
            _uiState.update { it.copy(isChatting = true, aiGlobalError = null) }
            updateSnapshot(progressStore.saveAiChat(updatedHistory))
            try {
                val reply = aiService.chatWithTutor(buildTelemetrySummary(), updatedHistory)
                updateSnapshot(progressStore.saveAiChat(updatedHistory + reply))
                _uiState.update { it.copy(isChatting = false) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isChatting = false,
                        aiGlobalError = e.localizedMessage ?: "Tutor reply nahi aa paya."
                    )
                }
            }
        }
    }

    fun clearChatHistory() {
        viewModelScope.launch { updateSnapshot(progressStore.saveAiChat(emptyList())) }
    }

    fun generateChapterLabPack(subjectIndex: Int, chapterIndex: Int) {
        val bank = _uiState.value.bank ?: return
        val key = "${subjectIndex}_$chapterIndex"
        if (_uiState.value.isGeneratingChapKey == key) return
        val subj = bank.subjects.getOrNull(subjectIndex) ?: return
        val chap = subj.chapters.getOrNull(chapterIndex) ?: return
        val samples = bank.byChapter.getOrNull(subjectIndex)?.getOrNull(chapterIndex).orEmpty()
            .filter { (_uiState.value.progress.attempts[it.id]?.wrong ?: 0) > 0 }
            .ifEmpty { bank.byChapter.getOrNull(subjectIndex)?.getOrNull(chapterIndex).orEmpty() }
            .take(5)
            .map { it.prompt }
        viewModelScope.launch {
            _uiState.update { it.copy(isGeneratingChapKey = key, aiGlobalError = null) }
            try {
                val pack = aiService.generateChapterPack(key, subj.name, chap.name, samples)
                updateSnapshot(progressStore.saveAiChapterPack(pack))
                _uiState.update { it.copy(isGeneratingChapKey = null) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isGeneratingChapKey = null,
                        aiGlobalError = e.localizedMessage ?: "Chapter Lab generate nahi ho paya."
                    )
                }
            }
        }
    }

    // ---- AI Mind Map Trees (Subject & Chapter) ----

    fun clearAiMindMapError() {
        _uiState.update { it.copy(aiMindMapError = null) }
    }

    fun generateAiMindMap(
        key: String,
        subjectIndex: Int,
        chapterIndex: Int = -1,
        worldTitle: String = "",
    ) {
        if (_uiState.value.isGeneratingMindMapKey == key) return
        val bank = _uiState.value.bank ?: return
        val subj = bank.subjects.getOrNull(subjectIndex)
        val subjName = worldTitle.ifBlank { subj?.name ?: "General Knowledge" }
        val chapName = if (chapterIndex >= 0) subj?.chapters?.getOrNull(chapterIndex)?.name.orEmpty() else ""
        val pool = if (chapterIndex >= 0) {
            bank.byChapter.getOrNull(subjectIndex)?.getOrNull(chapterIndex).orEmpty()
        } else {
            bank.bySubject.getOrNull(subjectIndex).orEmpty()
        }
        val samples = pool
            .sortedByDescending { (_uiState.value.progress.attempts[it.id]?.wrong ?: 0) }
            .take(10)
            .map { "${it.prompt} → ${it.correctAnswer}" }
            .ifEmpty { subj?.chapters?.take(10)?.map { it.name }.orEmpty() }

        viewModelScope.launch {
            _uiState.update { it.copy(isGeneratingMindMapKey = key, aiMindMapError = null) }
            try {
                val tree = aiService.generateAiMindMap(
                    key = key,
                    subjectName = subjName,
                    chapterName = chapName,
                    sampleTopicsOrPrompts = samples,
                    lang = _uiState.value.lang,
                )
                val updated = _uiState.value.aiMindMaps + (key to tree)
                persistAiMindMap(key, tree)
                _uiState.update {
                    it.copy(
                        aiMindMaps = updated,
                        isGeneratingMindMapKey = null,
                        statusBanner = "✨ AI Mind Map ready: ${tree.title}",
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isGeneratingMindMapKey = null,
                        aiMindMapError = e.localizedMessage ?: "AI Mind Map nahi ban paya. Retry karein.",
                    )
                }
            }
        }
    }

    private fun persistAiMindMap(key: String, tree: AiMindMapTree) {
        viewModelScope.launch(Dispatchers.IO) {
            val obj = JSONObject().apply {
                put("key", tree.key)
                put("title", tree.title)
                put("centralSummary", tree.centralSummary)
                put("ts", tree.ts)
                put("branches", JSONArray().apply {
                    tree.branches.forEach { b ->
                        put(JSONObject().apply {
                            put("title", b.title)
                            put("summary", b.summary)
                            put("memoryHook", b.memoryHook)
                            put("examTrap", b.examTrap)
                            put("subNodes", JSONArray().apply {
                                b.subNodes.forEach { sn ->
                                    put(JSONObject().apply {
                                        put("term", sn.term)
                                        put("detail", sn.detail)
                                    })
                                }
                            })
                        })
                    }
                })
                put("mcqs", JSONArray().apply {
                    tree.mcqs.forEach { m ->
                        put(JSONObject().apply {
                            put("p", m.prompt)
                            put("o", JSONArray(m.options))
                            put("e", m.explanation)
                            put("diff", m.diff)
                        })
                    }
                })
            }
            mindMapPrefs.edit().putString("mm_$key", obj.toString()).apply()
        }
    }

    private fun loadCachedAiMindMaps(): Map<String, AiMindMapTree> {
        val out = HashMap<String, AiMindMapTree>()
        mindMapPrefs.all.forEach { (prefKey, raw) ->
            if (!prefKey.startsWith("mm_")) return@forEach
            val jsonStr = raw as? String ?: return@forEach
            runCatching {
                val obj = JSONObject(jsonStr)
                val bArr = obj.optJSONArray("branches") ?: JSONArray()
                val branches = (0 until bArr.length()).mapNotNull { bi ->
                    val b = bArr.optJSONObject(bi) ?: return@mapNotNull null
                    val snArr = b.optJSONArray("subNodes") ?: JSONArray()
                    val subNodes = (0 until snArr.length()).mapNotNull { si ->
                        val sn = snArr.optJSONObject(si) ?: return@mapNotNull null
                        AiMindMapSubNode(sn.optString("term"), sn.optString("detail"))
                    }
                    AiMindMapBranch(
                        title = b.optString("title"),
                        summary = b.optString("summary"),
                        subNodes = subNodes,
                        memoryHook = b.optString("memoryHook"),
                        examTrap = b.optString("examTrap"),
                    )
                }
                val mArr = obj.optJSONArray("mcqs") ?: JSONArray()
                val mcqs = (0 until mArr.length()).mapNotNull { mi ->
                    val m = mArr.optJSONObject(mi) ?: return@mapNotNull null
                    val oArr = m.optJSONArray("o") ?: return@mapNotNull null
                    val opts = (0 until oArr.length()).mapNotNull { oArr.optString(it).takeIf(String::isNotBlank) }
                    if (opts.size < 2) null
                    else AiGeneratedMcq(prompt = m.optString("p"), options = opts, explanation = m.optString("e"), diff = m.optString("diff", "Medium"))
                }
                val k = obj.optString("key").ifBlank { prefKey.removePrefix("mm_") }
                if (branches.isNotEmpty()) {
                    out[k] = AiMindMapTree(
                        key = k,
                        title = obj.optString("title"),
                        centralSummary = obj.optString("centralSummary"),
                        branches = branches,
                        mcqs = mcqs,
                        ts = obj.optLong("ts", 0L),
                    )
                }
            }
        }
        return out
    }

    // ---- Launch Any AI-Generated MCQs Directly in Quiz Screen ----

    fun launchAiMcqsQuiz(
        title: String,
        mcqs: List<AiGeneratedMcq>,
        si: Int = 0,
        gi: Int = 0,
        isComp: Boolean = false,
    ) {
        if (mcqs.isEmpty()) return
        val items = mcqs.mapIndexed { idx, m ->
            val order = m.options.indices.shuffled(Random(System.nanoTime() + idx))
            QuizSessionItem(
                id = m.bankId ?: "aimm_${si}_${gi}_${m.prompt.hashCode()}",
                si = si.coerceAtLeast(0),
                gi = gi.coerceAtLeast(0),
                isComp = isComp,
                sectionLabel = "✨ AI · ${m.diff}",
                prompt = m.prompt,
                options = m.options,
                shuffledOrder = order,
                explanation = m.explanation,
                detail = "",
                extra = "",
                pageLabel = "",
                refLabel = title,
            )
        }
        launchQuizSession(
            title = title,
            items = items,
            isCustomAiQuiz = true,
            returnScreen = _uiState.value.currentScreen,
        )
    }

    // ---- Jump to AI Tutor With a Specific Question Doubt ----

    fun askTutorAboutQuestion(item: QuizSessionItem, chosenOrigIdx: Int?) {
        val chosenText = chosenOrigIdx?.let { item.options.getOrNull(it) }.orEmpty()
        val correctText = item.options.firstOrNull().orEmpty()
        val prompt = buildString {
            append("Is sawaal mein mujhe confusion hai — crisp Hindi trick, exam trap aur related NTPC facts samjhao:\n")
            append("Q: ${item.prompt}\n")
            append("Sahi jawab: $correctText")
            if (chosenText.isNotBlank() && chosenOrigIdx != 0) {
                append("\nMaine galat chuna tha: $chosenText")
            }
        }
        _uiState.update { it.copy(aiTutorTab = 2, aiGlobalError = null) }
        navigateTo(SscSubScreen.AI_TUTOR)
        sendChatMessage(prompt)
    }

    // ---- AI Mistake Rescue Quiz (Generates Targeted NTPC 2026 Test From Wrong Questions) ----

    fun generateAndLaunchMistakeRescue(wrongQuestions: List<SscQuestion>, onLaunched: () -> Unit = {}) {
        if (_uiState.value.isGeneratingRescue || wrongQuestions.isEmpty()) return
        val topWrong = wrongQuestions.take(8)
        val topicSummary = topWrong.joinToString("; ") { "${it.sectionLabel}: ${it.prompt.take(70)} (Ans: ${it.correctAnswer.take(30)})" }
        val dominantSi = topWrong.groupingBy { it.subjectIndex }.eachCount().maxByOrNull { it.value }?.key ?: 0
        val subjName = _uiState.value.bank?.subjects?.getOrNull(dominantSi)?.name ?: "SSC GK + Computer"
        viewModelScope.launch {
            _uiState.update { it.copy(isGeneratingRescue = true, aiGlobalError = null) }
            try {
                val test = aiService.generateCustomTest(
                    subjectName = subjName,
                    subjectIndex = dominantSi,
                    topic = "Student's exact wrong areas: $topicSummary",
                    difficulty = "Hard NTPC 2026",
                    count = 8,
                    telemetryContext = buildTelemetrySummary(),
                )
                updateSnapshot(progressStore.saveAiCustomTest(test))
                _uiState.update { it.copy(isGeneratingRescue = false) }
                launchCustomAiTest(test)
                onLaunched()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isGeneratingRescue = false,
                        aiGlobalError = e.localizedMessage ?: "AI Rescue Quiz nahi ban paya.",
                        statusBanner = e.localizedMessage ?: "AI Rescue Quiz nahi ban paya.",
                    )
                }
            }
        }
    }

    // ---- NTPC GK Subject Specialist Question Audit & Upgrade ----

    fun auditQuestion(rawQ: SscQuestion) {
        if (rawQ.id in _uiState.value.auditingQuestionIds) return
        val bank = _uiState.value.bank ?: return
        val subjName = bank.subjects.getOrNull(rawQ.subjectIndex)?.name ?: "General Knowledge"
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    auditingQuestionIds = it.auditingQuestionIds + rawQ.id,
                    auditErrors = it.auditErrors - rawQ.id,
                )
            }
            try {
                val res = aiService.auditAndUpgradeQuestion(
                    qid = rawQ.id,
                    subjectIndex = rawQ.subjectIndex,
                    chapterIndex = rawQ.chapterIndex,
                    subjectName = subjName,
                    sectionLabel = rawQ.sectionLabel,
                    prompt = rawQ.prompt,
                    options = rawQ.options,
                    explanation = rawQ.explanation,
                    lang = _uiState.value.lang,
                )
                persistAuditedQuestion(res)
                _uiState.update { st ->
                    val updatedQuiz = st.activeQuiz?.let { aq ->
                        val updatedItems = aq.items.map { item ->
                            if (item.id == rawQ.id && res.upgradedOptions.size >= 4) {
                                item.copy(
                                    prompt = res.upgradedPrompt.ifBlank { item.prompt },
                                    options = res.upgradedOptions,
                                    explanation = res.explanation.ifBlank { item.explanation },
                                    extra = res.extraFacts.joinToString(" • ").ifBlank { item.extra },
                                    level = res.level,
                                )
                            } else item
                        }
                        aq.copy(items = updatedItems)
                    }
                    st.copy(
                        auditedQuestions = st.auditedQuestions + (rawQ.id to res),
                        auditingQuestionIds = st.auditingQuestionIds - rawQ.id,
                        activeQuiz = updatedQuiz,
                        statusBanner = when (res.verdict) {
                            "fixed_error" -> "🛠 Error fixed: ${res.issueSummary.take(60)}"
                            "upgraded" -> "✨ Question upgraded: ${res.issueSummary.take(60)}"
                            else -> "✅ Specialist verified!"
                        },
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        auditingQuestionIds = it.auditingQuestionIds - rawQ.id,
                        auditErrors = it.auditErrors + (rawQ.id to (e.localizedMessage ?: "Audit fail. Retry karein.")),
                    )
                }
            }
        }
    }

    fun auditQuizItemById(qid: String) {
        val rawQ = _uiState.value.bank?.byId?.get(qid) ?: return
        auditQuestion(rawQ)
    }

    fun runBatchAudit(questions: List<SscQuestion>, limit: Int = 5) {
        if (_uiState.value.isBatchAuditing || questions.isEmpty()) return
        val bank = _uiState.value.bank ?: return
        val batch = questions.filter { it.id !in _uiState.value.auditedQuestions }.take(limit)
        if (batch.isEmpty()) return
        batchAuditJob?.cancel()
        batchAuditJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isBatchAuditing = true,
                    batchAuditDone = 0,
                    batchAuditTotal = batch.size,
                )
            }
            var done = 0
            for (q in batch) {
                val subjName = bank.subjects.getOrNull(q.subjectIndex)?.name ?: "General Knowledge"
                _uiState.update {
                    it.copy(
                        auditingQuestionIds = it.auditingQuestionIds + q.id,
                        auditErrors = it.auditErrors - q.id,
                    )
                }
                try {
                    val res = aiService.auditAndUpgradeQuestion(
                        qid = q.id,
                        subjectIndex = q.subjectIndex,
                        chapterIndex = q.chapterIndex,
                        subjectName = subjName,
                        sectionLabel = q.sectionLabel,
                        prompt = q.prompt,
                        options = q.options,
                        explanation = q.explanation,
                        lang = _uiState.value.lang,
                    )
                    persistAuditedQuestion(res)
                    done += 1
                    _uiState.update {
                        it.copy(
                            auditedQuestions = it.auditedQuestions + (q.id to res),
                            auditingQuestionIds = it.auditingQuestionIds - q.id,
                            batchAuditDone = done,
                        )
                    }
                } catch (e: CancellationException) {
                    _uiState.update { it.copy(auditingQuestionIds = it.auditingQuestionIds - q.id) }
                    throw e
                } catch (e: Exception) {
                    done += 1
                    _uiState.update {
                        it.copy(
                            auditingQuestionIds = it.auditingQuestionIds - q.id,
                            auditErrors = it.auditErrors + (q.id to (e.localizedMessage ?: "Audit failed")),
                            batchAuditDone = done,
                        )
                    }
                }
            }
            _uiState.update {
                it.copy(
                    isBatchAuditing = false,
                    statusBanner = "🛡️ Batch Audit complete ($done/${batch.size})",
                )
            }
        }
    }

    fun cancelBatchAudit() {
        batchAuditJob?.cancel()
        batchAuditJob = null
        _uiState.update {
            it.copy(
                isBatchAuditing = false,
                auditingQuestionIds = emptySet(),
            )
        }
    }

    fun clearAuditError(qid: String) {
        _uiState.update { it.copy(auditErrors = it.auditErrors - qid) }
    }

    fun launchAuditedQuiz(subjectIndex: Int? = null, title: String = "🛡️ Specialist Audited Qs") {
        val bank = _uiState.value.bank ?: return
        val ids = _uiState.value.auditedQuestions.values
            .filter { subjectIndex == null || it.subjectIndex == subjectIndex }
            .sortedByDescending { it.auditedAt }
            .map { it.qid }
        val qs = ids.mapNotNull { bank.byId[it] }
        if (qs.isEmpty()) return
        launchQuizSession(
            title = "$title (${qs.size})",
            items = qs.shuffled().map(::toQuizItem),
            returnScreen = _uiState.value.currentScreen,
        )
    }

    private fun persistAuditedQuestion(res: AuditedQuestionResult) {
        viewModelScope.launch(Dispatchers.IO) {
            val obj = JSONObject().apply {
                put("qid", res.qid)
                put("si", res.subjectIndex)
                put("gi", res.chapterIndex)
                put("verdict", res.verdict)
                put("issueSummary", res.issueSummary)
                put("upgradedPrompt", res.upgradedPrompt)
                put("upgradedOptions", JSONArray(res.upgradedOptions))
                put("explanation", res.explanation)
                put("memoryTrick", res.memoryTrick)
                put("examTrap", res.examTrap)
                put("extraFacts", JSONArray(res.extraFacts))
                put("level", res.level)
                put("teacherNote", res.teacherNote)
                put("auditedAt", res.auditedAt)
            }
            auditPrefs.edit().putString(res.qid, obj.toString()).apply()
        }
    }

    private fun loadCachedAuditedQuestions(): Map<String, AuditedQuestionResult> {
        val out = HashMap<String, AuditedQuestionResult>()
        auditPrefs.all.forEach { (k, v) ->
            val raw = v as? String ?: return@forEach
            runCatching {
                val obj = JSONObject(raw)
                val optsArr = obj.optJSONArray("upgradedOptions") ?: JSONArray()
                val opts = (0 until optsArr.length()).map { optsArr.optString(it) }.filter { it.isNotBlank() }
                val efArr = obj.optJSONArray("extraFacts") ?: JSONArray()
                val ef = (0 until efArr.length()).map { efArr.optString(it) }.filter { it.isNotBlank() }
                out[k] = AuditedQuestionResult(
                    qid = obj.optString("qid", k),
                    subjectIndex = obj.optInt("si", 0),
                    chapterIndex = obj.optInt("gi", 0),
                    verdict = obj.optString("verdict", "upgraded"),
                    issueSummary = obj.optString("issueSummary"),
                    upgradedPrompt = obj.optString("upgradedPrompt"),
                    upgradedOptions = opts,
                    explanation = obj.optString("explanation"),
                    memoryTrick = obj.optString("memoryTrick"),
                    examTrap = obj.optString("examTrap"),
                    extraFacts = ef,
                    level = obj.optString("level", "mod"),
                    teacherNote = obj.optString("teacherNote"),
                    auditedAt = obj.optLong("auditedAt", 0L),
                )
            }
        }
        return out
    }

    override fun onCleared() {
        batchAuditJob?.cancel()
        stopDiagTimer()
        super.onCleared()
    }
}
