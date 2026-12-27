package com.example.data.cgl

import android.content.Context
import com.example.data.local.PanDrawDatabase
import com.example.data.local.StudySessionEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.Calendar
import java.util.UUID

/**
 * Single offline-first repository for the RRB NTPC Study Management & Productivity suite.
 * Persists atomically to app-private JSON (with SharedPreferences mirror) and records completed
 * focus sessions into the existing Room StudySessionDao so storage stats and backups include them.
 * Zero mock stats — every metric is derived strictly from saved user activity.
 */
class CglRepository private constructor(context: Context) {

    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val stateFile = File(appContext.filesDir, FILE_NAME)
    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val studyDao by lazy { PanDrawDatabase.getInstance(appContext).studySessionDao() }

    private val _state = MutableStateFlow(loadInitialState())
    val state: StateFlow<CglStateSnapshot> = _state.asStateFlow()

    init {
        runBacklogCarryForward()
    }

    private fun loadInitialState(): CglStateSnapshot {
        val raw = runCatching {
            if (stateFile.exists()) stateFile.readText(Charsets.UTF_8) else null
        }.getOrNull()?.takeIf { it.isNotBlank() }
            ?: prefs.getString(KEY_MIRROR, null)?.takeIf { it.isNotBlank() }
        val decoded = raw?.let { runCatching { decodeState(it) }.getOrNull() }
        if (decoded != null) return decoded
        // Fresh user: real pre-seeded syllabus + clean initial 7-day automatic plan
        val seeded = CglStateSnapshot(chapters = defaultNtpcChapters())
        val withPlan = generatePlanInternal(seeded, daysAhead = 7, startIso = cglTodayIso(), replaceFuturePending = true)
        persistAsync(withPlan)
        return withPlan
    }

    private fun update(transform: (CglStateSnapshot) -> CglStateSnapshot) {
        synchronized(this) {
            val next = transform(_state.value).copy(updatedAt = System.currentTimeMillis())
            _state.value = next
            persistAsync(next)
        }
    }

    private fun persistAsync(snapshot: CglStateSnapshot) {
        ioScope.launch {
            runCatching {
                val json = encodeState(snapshot)
                val tmp = File(appContext.filesDir, "$FILE_NAME.tmp")
                tmp.writeText(json, Charsets.UTF_8)
                if (!tmp.renameTo(stateFile)) {
                    stateFile.writeText(json, Charsets.UTF_8)
                    tmp.delete()
                }
                if (json.length < 350_000) {
                    prefs.edit().putString(KEY_MIRROR, json).apply()
                }
            }
        }
    }

    // ─── Theme & Settings ────────────────────────────────────────────────────

    fun toggleDarkTheme() = update { it.copy(settings = it.settings.copy(isDarkTheme = !it.settings.isDarkTheme)) }

    fun updateSettings(settings: CglPlannerSettings) = update { it.copy(settings = settings) }

    // ─── Chapters (Add / Edit / Delete / Toggle Complete / Record Quiz Stats) ─

    fun addOrUpdateChapter(chapter: CglChapter) = update { snap ->
        val exists = snap.chapters.any { it.id == chapter.id }
        val nextChapters = if (exists) {
            snap.chapters.map { if (it.id == chapter.id) chapter else it }
        } else {
            snap.chapters + chapter
        }
        snap.copy(chapters = nextChapters)
    }

    fun deleteChapter(chapterId: String) = update { snap ->
        snap.copy(chapters = snap.chapters.filterNot { it.id == chapterId })
    }

    fun toggleChapterCompleted(chapterId: String) = update { snap ->
        val ch = snap.chapters.firstOrNull { it.id == chapterId } ?: return@update snap
        val nowDone = !ch.completed
        val nextChapters = snap.chapters.map { if (it.id == chapterId) it.copy(completed = nowDone) else it }
        val rewardKey = "chapter_done_$chapterId"
        val (nextXp, nextRewards) = if (nowDone && rewardKey !in snap.rewardedKeys) {
            (snap.xpTotal + 60) to (snap.rewardedKeys + rewardKey)
        } else {
            snap.xpTotal to snap.rewardedKeys
        }
        snap.copy(chapters = nextChapters, xpTotal = nextXp, rewardedKeys = nextRewards)
    }

    fun recordChapterPractice(chapterId: String, attemptedDelta: Int, correctDelta: Int, avgSec: Int) = update { snap ->
        if (attemptedDelta <= 0) return@update snap
        val nextChapters = snap.chapters.map { ch ->
            if (ch.id != chapterId) ch
            else {
                val newAtt = ch.attempted + attemptedDelta
                val newCor = (ch.correct + correctDelta).coerceAtMost(newAtt)
                val newAvg = if (ch.avgTimeSec == 0) avgSec else ((ch.avgTimeSec + avgSec) / 2)
                ch.copy(attempted = newAtt, correct = newCor, avgTimeSec = newAvg)
            }
        }
        snap.copy(chapters = nextChapters)
    }

    // ─── Backlog Carry-Forward (NEVER deletes unfinished tasks!) ─────────────

    fun runBacklogCarryForward() {
        val today = cglTodayIso()
        update { snap ->
            var changed = false
            val updatedTasks = snap.tasks.map { t ->
                if (t.status == CglTaskStatus.PENDING && t.dateIso < today) {
                    changed = true
                    t.copy(status = CglTaskStatus.BACKLOG)
                } else t
            }
            if (!changed && snap.lastBacklogCheckIso == today) snap
            else snap.copy(tasks = updatedTasks, lastBacklogCheckIso = today)
        }
    }

    fun rescheduleTask(taskId: String, targetDateIso: String) = update { snap ->
        snap.copy(
            tasks = snap.tasks.map { t ->
                if (t.id == taskId) t.copy(
                    dateIso = targetDateIso,
                    status = if (t.status == CglTaskStatus.BACKLOG) CglTaskStatus.PENDING else t.status,
                ) else t
            }
        )
    }

    fun autoDistributeBacklog() = update { snap ->
        val backlog = snap.tasks.filter { it.status == CglTaskStatus.BACKLOG }
            .sortedByDescending { t ->
                val isWeak = snap.chapters.firstOrNull { it.id == t.chapterId }?.isWeak == true
                t.priority * 10 + (if (isWeak) 25 else 0)
            }
        if (backlog.isEmpty()) return@update snap
        val dailyCapMin = (snap.settings.dailyStudyHours * 60).toInt().coerceAtLeast(120)
        val loadByDate = snap.tasks
            .filter { it.status == CglTaskStatus.PENDING }
            .groupBy { it.dateIso }
            .mapValues { (_, list) -> list.sumOf { it.durationMinutes } }
            .toMutableMap()

        val reassigned = HashMap<String, String>()
        val today = cglTodayIso()
        for (item in backlog) {
            var placed = false
            for (d in 0..13) {
                val iso = cglOffsetIso(d, today)
                if (cglDayOfWeek(iso) == snap.settings.weeklyHolidayDayOfWeek) continue
                val curLoad = loadByDate[iso] ?: 0
                if (curLoad + item.durationMinutes <= dailyCapMin + 30) {
                    reassigned[item.id] = iso
                    loadByDate[iso] = curLoad + item.durationMinutes
                    placed = true
                    break
                }
            }
            if (!placed) reassigned[item.id] = today
        }
        snap.copy(
            tasks = snap.tasks.map { t ->
                val newDate = reassigned[t.id]
                if (newDate != null) t.copy(dateIso = newDate, status = CglTaskStatus.PENDING) else t
            }
        )
    }

    // ─── Task Management & Duplicate-XP Guard ────────────────────────────────

    fun addCustomTask(task: CglStudyTask) = update { snap ->
        snap.copy(tasks = snap.tasks + task)
    }

    fun deleteTask(taskId: String) = update { snap ->
        snap.copy(tasks = snap.tasks.filterNot { it.id == taskId })
    }

    fun toggleTaskDone(taskId: String) = update { snap ->
        val task = snap.tasks.firstOrNull { it.id == taskId } ?: return@update snap
        val markingDone = task.status != CglTaskStatus.DONE
        val now = System.currentTimeMillis()
        val nextTasks = snap.tasks.map { t ->
            if (t.id == taskId) {
                t.copy(
                    status = if (markingDone) CglTaskStatus.DONE else CglTaskStatus.PENDING,
                    completedAt = if (markingDone) now else 0L,
                )
            } else t
        }
        val rewardKey = "task_done_${task.id}"
        var nextXp = snap.xpTotal
        var nextRewards = snap.rewardedKeys
        if (markingDone && rewardKey !in nextRewards) {
            nextXp += task.taskType.xpReward
            nextRewards = nextRewards + rewardKey
        }
        // Daily target bonus check (only once per day!)
        val today = cglTodayIso()
        val todayTasks = nextTasks.filter { it.dateIso == today }
        val dailyBonusKey = "daily_target_$today"
        if (todayTasks.isNotEmpty() && todayTasks.all { it.status == CglTaskStatus.DONE } && dailyBonusKey !in nextRewards) {
            nextXp += 50
            nextRewards = nextRewards + dailyBonusKey
        }
        snap.copy(tasks = nextTasks, xpTotal = nextXp, rewardedKeys = nextRewards)
    }

    // ─── Automatic Study Planner Engine ──────────────────────────────────────

    fun generateStudyPlan(daysAhead: Int = 7, replaceFuturePending: Boolean = true) = update { snap ->
        generatePlanInternal(snap, daysAhead, cglTodayIso(), replaceFuturePending)
    }

    private fun generatePlanInternal(
        snap: CglStateSnapshot,
        daysAhead: Int,
        startIso: String,
        replaceFuturePending: Boolean,
    ): CglStateSnapshot {
        val settings = snap.settings
        val keptTasks = snap.tasks.filter { t ->
            // NEVER discard done, backlog, or past tasks!
            t.status == CglTaskStatus.DONE ||
                t.status == CglTaskStatus.BACKLOG ||
                t.dateIso < startIso ||
                (!replaceFuturePending && t.dateIso >= startIso)
        }
        val existingFutureByDate = keptTasks
            .filter { it.status == CglTaskStatus.PENDING && it.dateIso >= startIso }
            .groupBy { it.dateIso }

        // Sort incomplete chapters: weak first -> subject priority -> chapter priority -> difficulty
        val candidateChapters = snap.chapters
            .filter { !it.completed }
            .sortedByDescending { ch ->
                val subjPri = settings.subjectPriorities[ch.subject] ?: 3
                (if (ch.isWeak) 50 else 0) + subjPri * 6 + ch.priority * 4 + ch.difficulty * 2
            }

        // Expand chapters into day-part slots (1, 2, or 3 days each)
        val chapterQueue = ArrayDeque<Pair<CglChapter, Int>>()
        candidateChapters.forEach { ch ->
            val parts = ch.durationDays.coerceIn(1, 3)
            for (p in 1..parts) chapterQueue.addLast(ch to p)
        }

        val dailyBudgetMin = (settings.dailyStudyHours * 60).toInt().coerceAtLeast(90)
        val generated = ArrayList<CglStudyTask>()

        for (offset in 0 until daysAhead) {
            val dateIso = cglOffsetIso(offset, startIso)
            val dow = cglDayOfWeek(dateIso)
            if (dow == settings.weeklyHolidayDayOfWeek) continue
            if (!replaceFuturePending && !existingFutureByDate[dateIso].isNullOrEmpty()) continue

            var remainingMin = dailyBudgetMin

            // Weekly full-length mock test on configured mock day (default Sunday)
            if (dow == settings.mockTestDayOfWeek) {
                generated.add(
                    CglStudyTask(
                        dateIso = dateIso,
                        originalDateIso = dateIso,
                        title = "Full-Length RRB NTPC Mock Test + Analysis",
                        subject = CglSubject.GA,
                        taskType = CglTaskType.MOCK_TEST,
                        durationMinutes = 120,
                        priority = 5,
                    )
                )
                remainingMin -= 120
            }

            // Daily GK Active Recall
            if (settings.dailyGkRecallMin > 0 && remainingMin >= settings.dailyGkRecallMin) {
                generated.add(
                    CglStudyTask(
                        dateIso = dateIso,
                        originalDateIso = dateIso,
                        title = "Daily GK Active Recall",
                        subject = CglSubject.GA,
                        taskType = CglTaskType.GK_RECALL,
                        durationMinutes = settings.dailyGkRecallMin,
                        priority = 5,
                    )
                )
                remainingMin -= settings.dailyGkRecallMin
            }

            // Daily Current Affairs
            if (settings.dailyCaMin > 0 && remainingMin >= settings.dailyCaMin) {
                generated.add(
                    CglStudyTask(
                        dateIso = dateIso,
                        originalDateIso = dateIso,
                        title = "Daily Current Affairs & Static Notes",
                        subject = CglSubject.GA,
                        taskType = CglTaskType.CURRENT_AFFAIRS,
                        durationMinutes = settings.dailyCaMin,
                        priority = 4,
                    )
                )
                remainingMin -= settings.dailyCaMin
            }

            // Fill remaining budget with priority-ordered chapter study blocks
            while (remainingMin >= 45 && chapterQueue.isNotEmpty()) {
                val (ch, part) = chapterQueue.removeFirst()
                val slotMin = remainingMin.coerceAtMost(90)
                val totalParts = ch.durationDays.coerceIn(1, 3)
                val partSuffix = if (totalParts > 1) " (Part $part/$totalParts)" else ""
                generated.add(
                    CglStudyTask(
                        dateIso = dateIso,
                        originalDateIso = dateIso,
                        title = "${ch.name}$partSuffix",
                        subject = ch.subject,
                        chapterId = ch.id,
                        chapterName = ch.name,
                        taskType = CglTaskType.CHAPTER,
                        durationMinutes = slotMin,
                        priority = if (ch.isWeak) 5 else ch.priority,
                        dayPart = part,
                        totalParts = totalParts,
                    )
                )
                remainingMin -= slotMin
            }
        }
        return snap.copy(tasks = keptTasks + generated)
    }

    // ─── Focus Timer (Timestamp-Accurate Background Survival!) ────────────────

    fun updateActiveTimer(timer: CglActiveTimerState) = update { it.copy(activeTimer = timer) }

    fun saveFocusSession(
        subject: CglSubject,
        chapterName: String,
        mode: CglTimerMode,
        durationSec: Int,
        startedAtMs: Long,
    ) {
        if (durationSec < 15) return
        val now = System.currentTimeMillis()
        val dayIso = cglTodayIso()
        val session = CglFocusSession(
            subject = subject,
            chapterName = chapterName,
            mode = mode,
            durationSec = durationSec,
            startedAt = startedAtMs.takeIf { it > 0L } ?: (now - durationSec * 1000L),
            completedAt = now,
            dayIso = dayIso,
        )
        update { snap ->
            val rewardKey = "focus_${session.id}"
            val xpGain = (durationSec / 300).coerceIn(5, 80) // 5..80 XP proportional to real minutes
            snap.copy(
                focusSessions = listOf(session) + snap.focusSessions,
                xpTotal = snap.xpTotal + xpGain,
                rewardedKeys = snap.rewardedKeys + rewardKey,
                activeTimer = CglActiveTimerState(
                    mode = snap.activeTimer.mode,
                    subject = subject,
                    chapterName = chapterName,
                    targetDurationSec = snap.activeTimer.targetDurationSec,
                    breakMinutes = snap.activeTimer.breakMinutes,
                ),
            )
        }
        // Mirror into existing Room study_sessions table
        ioScope.launch {
            runCatching {
                studyDao.insert(
                    StudySessionEntity(
                        label = "${subject.shortName}${if (chapterName.isNotBlank()) " · $chapterName" else ""}",
                        durationMinutes = (durationSec / 60).coerceAtLeast(1),
                        completedAt = now,
                        dayKey = dayIso,
                    )
                )
            }
        }
    }

    // ─── Mock Test Analysis & 6-Category Mistake Notebook ────────────────────

    fun addMockAnalysis(analysis: CglMockAnalysis) = update { snap ->
        val rewardKey = "mock_${analysis.id}"
        val xpGain = if (rewardKey !in snap.rewardedKeys) 85 else 0
        snap.copy(
            mockAnalyses = listOf(analysis) + snap.mockAnalyses,
            xpTotal = snap.xpTotal + xpGain,
            rewardedKeys = snap.rewardedKeys + rewardKey,
        )
    }

    fun deleteMockAnalysis(mockId: String) = update { snap ->
        snap.copy(
            mockAnalyses = snap.mockAnalyses.filterNot { it.id == mockId },
            mistakes = snap.mistakes.filterNot { it.mockId == mockId },
        )
    }

    fun addMistake(item: CglMistakeItem) = update { snap ->
        snap.copy(mistakes = listOf(item) + snap.mistakes)
    }

    fun updateMistakeCategory(mistakeId: String, category: CglMistakeCategory) = update { snap ->
        snap.copy(mistakes = snap.mistakes.map { if (it.id == mistakeId) it.copy(category = category) else it })
    }

    fun toggleMistakeResolved(mistakeId: String) = update { snap ->
        val m = snap.mistakes.firstOrNull { it.id == mistakeId } ?: return@update snap
        val nowResolved = !m.resolved
        val rk = "mistake_fix_$mistakeId"
        val (nxp, nrk) = if (nowResolved && rk !in snap.rewardedKeys) (snap.xpTotal + 15) to (snap.rewardedKeys + rk)
        else snap.xpTotal to snap.rewardedKeys
        snap.copy(
            mistakes = snap.mistakes.map { if (it.id == mistakeId) it.copy(resolved = nowResolved) else it },
            xpTotal = nxp,
            rewardedKeys = nrk,
        )
    }

    fun deleteMistake(mistakeId: String) = update { snap ->
        snap.copy(mistakes = snap.mistakes.filterNot { it.id == mistakeId })
    }

    /**
     * Modular CSV/JSON import for external mock platforms (e.g., exported Testbook/sheet data).
     * CSV format: title,date(yyyy-MM-dd),totalMarks,scoredMarks,correct,incorrect,unattempted,timeMin
     */
    fun importMockFromRawText(raw: String): Result<CglMockAnalysis> {
        val trimmed = raw.trim()
        if (trimmed.isBlank()) return Result.failure(IllegalArgumentException("Empty import data"))
        return runCatching {
            val analysis = if (trimmed.startsWith("{")) {
                val o = JSONObject(trimmed)
                val scores = ArrayList<CglMockSubjectScore>()
                val arr = o.optJSONArray("subjectScores")
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        val so = arr.getJSONObject(i)
                        scores.add(
                            CglMockSubjectScore(
                                subject = CglSubject.fromId(so.optString("subject")),
                                scoredMarks = so.optDouble("scoredMarks", 0.0),
                                totalMarks = so.optDouble("totalMarks", 50.0),
                                correct = so.optInt("correct", 0),
                                incorrect = so.optInt("incorrect", 0),
                                unattempted = so.optInt("unattempted", 0),
                                timeSec = so.optInt("timeSec", 900),
                            )
                        )
                    }
                }
                CglMockAnalysis(
                    title = o.optString("title", "Imported Mock Test").ifBlank { "Imported Mock Test" },
                    dateIso = o.optString("dateIso", cglTodayIso()).ifBlank { cglTodayIso() },
                    totalMarks = o.optDouble("totalMarks", 100.0),
                    scoredMarks = o.optDouble("scoredMarks", 0.0),
                    correct = o.optInt("correct", 0),
                    incorrect = o.optInt("incorrect", 0),
                    unattempted = o.optInt("unattempted", 0),
                    totalTimeSec = o.optInt("totalTimeSec", 3600),
                    source = "JSON_IMPORT",
                    subjectScores = scores,
                    notes = o.optString("notes", ""),
                )
            } else {
                val line = trimmed.lines().firstOrNull { it.isNotBlank() && !it.lowercase().startsWith("title,") }
                    ?: error("No data row found")
                val cols = line.split(",").map { it.trim() }
                require(cols.size >= 6) { "Expected: title,date,totalMarks,scoredMarks,correct,incorrect[,unattempted,timeMin]" }
                CglMockAnalysis(
                    title = cols[0].ifBlank { "Imported Mock Test" },
                    dateIso = cols.getOrNull(1)?.takeIf { it.matches(Regex("\\d{4}-\\d{2}-\\d{2}")) } ?: cglTodayIso(),
                    totalMarks = cols.getOrNull(2)?.toDoubleOrNull() ?: 100.0,
                    scoredMarks = cols.getOrNull(3)?.toDoubleOrNull() ?: 0.0,
                    correct = cols.getOrNull(4)?.toIntOrNull() ?: 0,
                    incorrect = cols.getOrNull(5)?.toIntOrNull() ?: 0,
                    unattempted = cols.getOrNull(6)?.toIntOrNull() ?: 0,
                    totalTimeSec = ((cols.getOrNull(7)?.toIntOrNull() ?: 60) * 60),
                    source = "CSV_IMPORT",
                )
            }
            addMockAnalysis(analysis)
            analysis
        }
    }

    // ─── Spaced Repetition GK Facts (1d / 3d / 7d / 15d) ─────────────────────

    fun addOrUpdateVocab(entry: CglVocabEntry) = update { snap ->
        val exists = snap.vocabEntries.any { it.id == entry.id }
        val next = if (exists) snap.vocabEntries.map { if (it.id == entry.id) entry else it }
        else listOf(entry) + snap.vocabEntries
        snap.copy(vocabEntries = next)
    }

    fun deleteVocab(vocabId: String) = update { snap ->
        snap.copy(vocabEntries = snap.vocabEntries.filterNot { it.id == vocabId })
    }

    fun toggleVocabDifficult(vocabId: String) = update { snap ->
        snap.copy(vocabEntries = snap.vocabEntries.map { if (it.id == vocabId) it.copy(isDifficult = !it.isDifficult) else it })
    }

    fun reviewVocab(vocabId: String, remembered: Boolean) = update { snap ->
        val v = snap.vocabEntries.firstOrNull { it.id == vocabId } ?: return@update snap
        val nextStage = if (remembered) (v.intervalStage + 1).coerceAtMost(4) else 0
        val days = CglVocabEntry.INTERVAL_DAYS[nextStage]
        val nextIso = cglOffsetIso(days)
        val rk = "vocab_${vocabId}_${cglTodayIso()}"
        val (nxp, nrk) = if (rk !in snap.rewardedKeys) (snap.xpTotal + 8) to (snap.rewardedKeys + rk)
        else snap.xpTotal to snap.rewardedKeys
        snap.copy(
            vocabEntries = snap.vocabEntries.map {
                if (it.id == vocabId) it.copy(
                    intervalStage = nextStage,
                    nextReviewIso = nextIso,
                    lastReviewedAt = System.currentTimeMillis(),
                    reviewCount = it.reviewCount + 1,
                ) else it
            },
            xpTotal = nxp,
            rewardedKeys = nrk,
        )
    }

    // ─── Computed Real Analytics, Streak & Achievements ──────────────────────

    fun computeStudyStreakDays(snap: CglStateSnapshot = _state.value): Int {
        val activeDays = HashSet<String>()
        snap.tasks.filter { it.status == CglTaskStatus.DONE }.forEach { activeDays.add(it.dateIso) }
        snap.focusSessions.filter { it.durationSec >= 60 }.forEach { activeDays.add(it.dayIso) }
        snap.mockAnalyses.forEach { activeDays.add(it.dateIso) }
        if (activeDays.isEmpty()) return 0
        var streak = 0
        val today = cglTodayIso()
        val startOffset = if (today in activeDays) 0 else if (cglOffsetIso(-1, today) in activeDays) -1 else return 0
        var d = startOffset
        while (cglOffsetIso(d, today) in activeDays && streak < 365) {
            streak++
            d--
        }
        return streak
    }

    fun computeAchievements(snap: CglStateSnapshot = _state.value): List<CglAchievementDef> {
        val doneTasks = snap.tasks.count { it.status == CglTaskStatus.DONE }
        val totalFocusMin = snap.focusSessions.sumOf { it.durationSec } / 60
        val doneChapters = snap.chapters.count { it.completed }
        val mocks = snap.mockAnalyses.size
        val streak = computeStudyStreakDays(snap)
        val vocabReviewed = snap.vocabEntries.count { it.reviewCount > 0 }
        val resolvedMistakes = snap.mistakes.count { it.resolved }
        return listOf(
            CglAchievementDef("first_task", "First Step", "Complete your first scheduled study task", 25, 1, doneTasks),
            CglAchievementDef("task_master", "Consistent Planner", "Complete 25 study tasks", 120, 25, doneTasks),
            CglAchievementDef("focus_1h", "Deep Focus I", "Log 60 minutes in Focus Timer", 40, 60, totalFocusMin),
            CglAchievementDef("focus_10h", "Library Scholar", "Log 600 minutes in Focus Timer", 200, 600, totalFocusMin),
            CglAchievementDef("ch_5", "Syllabus Climber", "Mark 5 RRB NTPC chapters complete", 100, 5, doneChapters),
            CglAchievementDef("streak_7", "7-Day Warrior", "Keep a 7-day study streak", 150, 7, streak),
            CglAchievementDef("mock_3", "Test Veteran", "Analyze 3 mock tests", 120, 3, mocks),
            CglAchievementDef("fact_20", "Fact Master", "Review 20 GK fact cards", 80, 20, vocabReviewed),
            CglAchievementDef("mistake_10", "Error Hunter", "Resolve 10 mistake notebook entries", 90, 10, resolvedMistakes),
        )
    }

    // ─── Backup Export / Import ──────────────────────────────────────────────

    fun exportBackupJson(): String = encodeState(_state.value)

    fun importBackupJson(jsonText: String): Result<Unit> = runCatching {
        val decoded = decodeState(jsonText)
        update { decoded }
    }

    // ─── JSON Serialization ──────────────────────────────────────────────────

    private fun encodeState(s: CglStateSnapshot): String = JSONObject().apply {
        put("version", 1)
        put("xpTotal", s.xpTotal)
        put("lastBacklogCheckIso", s.lastBacklogCheckIso)
        put("updatedAt", s.updatedAt)
        put("rewardedKeys", JSONArray(s.rewardedKeys.toList()))
        put("settings", JSONObject().apply {
            val st = s.settings
            put("userName", st.userName)
            put("isDarkTheme", st.isDarkTheme)
            put("dailyStudyHours", st.dailyStudyHours.toDouble())
            put("defaultChapterDays", st.defaultChapterDays)
            put("weeklyHolidayDayOfWeek", st.weeklyHolidayDayOfWeek)
            put("mockTestDayOfWeek", st.mockTestDayOfWeek)
            put("notificationsEnabled", st.notificationsEnabled)
            put("reminderHour", st.reminderHour)
            put("reminderMinute", st.reminderMinute)
            put("examDateIso", st.examDateIso)
            put("dailyGkRecallMin", st.dailyGkRecallMin)
            put("dailyCaMin", st.dailyCaMin)
            put("dailyFactTarget", st.dailyFactTarget)
            put("themePresetId", st.themePresetId)
            put("customAccentHex", st.customAccentHex)
            put("subjectPriorities", JSONObject().apply {
                st.subjectPriorities.forEach { (k, v) -> put(k.id, v) }
            })
        })
        put("activeTimer", JSONObject().apply {
            val t = s.activeTimer
            put("isRunning", t.isRunning)
            put("mode", t.mode.name)
            put("subject", t.subject.id)
            put("chapterName", t.chapterName)
            put("startedAtMs", t.startedAtMs)
            put("accumulatedSec", t.accumulatedSec)
            put("targetDurationSec", t.targetDurationSec)
            put("breakMinutes", t.breakMinutes)
            put("isBreakPhase", t.isBreakPhase)
        })
        put("chapters", JSONArray().apply {
            s.chapters.forEach { c ->
                put(JSONObject().apply {
                    put("id", c.id); put("subject", c.subject.id); put("name", c.name)
                    put("difficulty", c.difficulty); put("priority", c.priority); put("durationDays", c.durationDays)
                    put("completed", c.completed); put("attempted", c.attempted); put("correct", c.correct)
                    put("avgTimeSec", c.avgTimeSec); put("isCustom", c.isCustom)
                })
            }
        })
        put("tasks", JSONArray().apply {
            s.tasks.forEach { t ->
                put(JSONObject().apply {
                    put("id", t.id); put("dateIso", t.dateIso); put("originalDateIso", t.originalDateIso)
                    put("title", t.title); put("subject", t.subject.id); put("chapterId", t.chapterId ?: "")
                    put("chapterName", t.chapterName); put("taskType", t.taskType.name); put("durationMinutes", t.durationMinutes)
                    put("priority", t.priority); put("status", t.status.name); put("dayPart", t.dayPart)
                    put("totalParts", t.totalParts); put("notes", t.notes); put("completedAt", t.completedAt)
                })
            }
        })
        put("focusSessions", JSONArray().apply {
            s.focusSessions.forEach { f ->
                put(JSONObject().apply {
                    put("id", f.id); put("subject", f.subject.id); put("chapterName", f.chapterName)
                    put("mode", f.mode.name); put("durationSec", f.durationSec); put("startedAt", f.startedAt)
                    put("completedAt", f.completedAt); put("dayIso", f.dayIso)
                })
            }
        })
        put("mockAnalyses", JSONArray().apply {
            s.mockAnalyses.forEach { m ->
                put(JSONObject().apply {
                    put("id", m.id); put("title", m.title); put("dateIso", m.dateIso)
                    put("totalMarks", m.totalMarks); put("scoredMarks", m.scoredMarks); put("correct", m.correct)
                    put("incorrect", m.incorrect); put("unattempted", m.unattempted); put("totalTimeSec", m.totalTimeSec)
                    put("source", m.source); put("notes", m.notes); put("createdAt", m.createdAt)
                    put("subjectScores", JSONArray().apply {
                        m.subjectScores.forEach { sc ->
                            put(JSONObject().apply {
                                put("subject", sc.subject.id); put("scoredMarks", sc.scoredMarks)
                                put("totalMarks", sc.totalMarks); put("correct", sc.correct)
                                put("incorrect", sc.incorrect); put("unattempted", sc.unattempted); put("timeSec", sc.timeSec)
                            })
                        }
                    })
                })
            }
        })
        put("mistakes", JSONArray().apply {
            s.mistakes.forEach { mi ->
                put(JSONObject().apply {
                    put("id", mi.id); put("mockId", mi.mockId); put("mockTitle", mi.mockTitle)
                    put("subject", mi.subject.id); put("chapterName", mi.chapterName); put("questionText", mi.questionText)
                    put("selectedAnswer", mi.selectedAnswer); put("correctAnswer", mi.correctAnswer)
                    put("detailedSolution", mi.detailedSolution); put("category", mi.category.id)
                    put("timeSpentSec", mi.timeSpentSec); put("resolved", mi.resolved); put("createdAt", mi.createdAt)
                })
            }
        })
        put("vocabEntries", JSONArray().apply {
            s.vocabEntries.forEach { v ->
                put(JSONObject().apply {
                    put("id", v.id); put("word", v.word); put("hindiMeaning", v.hindiMeaning)
                    put("englishMeaning", v.englishMeaning); put("example", v.example); put("mnemonic", v.mnemonic)
                    put("isDifficult", v.isDifficult); put("intervalStage", v.intervalStage)
                    put("nextReviewIso", v.nextReviewIso); put("lastReviewedAt", v.lastReviewedAt)
                    put("reviewCount", v.reviewCount)
                })
            }
        })
    }.toString()

    private fun decodeState(raw: String): CglStateSnapshot {
        val o = JSONObject(raw)
        val rewards = HashSet<String>()
        o.optJSONArray("rewardedKeys")?.let { a -> for (i in 0 until a.length()) rewards.add(a.getString(i)) }
        val stObj = o.optJSONObject("settings")
        val priMap = mutableMapOf(
            CglSubject.GA to 5, CglSubject.SCIENCE to 5, CglSubject.REASONING to 4, CglSubject.COMPUTER_CA to 4
        )
        stObj?.optJSONObject("subjectPriorities")?.let { po ->
            CglSubject.entries.forEach { subj -> if (po.has(subj.id)) priMap[subj] = po.optInt(subj.id, 3) }
        }
        val settings = if (stObj != null) CglPlannerSettings(
            userName = stObj.optString("userName", "Aspirant"),
            isDarkTheme = stObj.optBoolean("isDarkTheme", true),
            dailyStudyHours = stObj.optDouble("dailyStudyHours", 6.0).toFloat(),
            defaultChapterDays = stObj.optInt("defaultChapterDays", 2),
            weeklyHolidayDayOfWeek = stObj.optInt("weeklyHolidayDayOfWeek", -1),
            mockTestDayOfWeek = stObj.optInt("mockTestDayOfWeek", Calendar.SUNDAY),
            notificationsEnabled = stObj.optBoolean("notificationsEnabled", false),
            reminderHour = stObj.optInt("reminderHour", 7),
            reminderMinute = stObj.optInt("reminderMinute", 0),
            examDateIso = stObj.optString("examDateIso", ""),
            subjectPriorities = priMap,
            dailyGkRecallMin = stObj.optInt("dailyGkRecallMin", stObj.optInt("dailyMathsRecallMin", 30)),
            dailyCaMin = stObj.optInt("dailyCaMin", 30),
            dailyFactTarget = stObj.optInt("dailyFactTarget", stObj.optInt("dailyVocabTarget", 15)),
            themePresetId = stObj.optString("themePresetId", "dark_academia").ifBlank { "dark_academia" },
            customAccentHex = stObj.optLong("customAccentHex", 0L),
        ) else CglPlannerSettings()

        val tObj = o.optJSONObject("activeTimer")
        val activeTimer = if (tObj != null) CglActiveTimerState(
            isRunning = tObj.optBoolean("isRunning", false),
            mode = CglTimerMode.fromName(tObj.optString("mode")),
            subject = CglSubject.fromId(tObj.optString("subject")),
            chapterName = tObj.optString("chapterName", ""),
            startedAtMs = tObj.optLong("startedAtMs", 0L),
            accumulatedSec = tObj.optInt("accumulatedSec", 0),
            targetDurationSec = tObj.optInt("targetDurationSec", 25 * 60),
            breakMinutes = tObj.optInt("breakMinutes", 5),
            isBreakPhase = tObj.optBoolean("isBreakPhase", false),
        ) else CglActiveTimerState()

        val chapters = ArrayList<CglChapter>()
        o.optJSONArray("chapters")?.let { a ->
            for (i in 0 until a.length()) {
                val c = a.getJSONObject(i)
                chapters.add(CglChapter(
                    id = c.optString("id", UUID.randomUUID().toString()),
                    subject = CglSubject.fromId(c.optString("subject")),
                    name = c.optString("name"),
                    difficulty = c.optInt("difficulty", 2),
                    priority = c.optInt("priority", 3),
                    durationDays = c.optInt("durationDays", 2),
                    completed = c.optBoolean("completed", false),
                    attempted = c.optInt("attempted", 0),
                    correct = c.optInt("correct", 0),
                    avgTimeSec = c.optInt("avgTimeSec", 0),
                    isCustom = c.optBoolean("isCustom", false),
                ))
            }
        }
        val tasks = ArrayList<CglStudyTask>()
        o.optJSONArray("tasks")?.let { a ->
            for (i in 0 until a.length()) {
                val t = a.getJSONObject(i)
                tasks.add(CglStudyTask(
                    id = t.optString("id", UUID.randomUUID().toString()),
                    dateIso = t.optString("dateIso", cglTodayIso()),
                    originalDateIso = t.optString("originalDateIso", t.optString("dateIso", cglTodayIso())),
                    title = t.optString("title"),
                    subject = CglSubject.fromId(t.optString("subject")),
                    chapterId = t.optString("chapterId").takeIf { it.isNotBlank() },
                    chapterName = t.optString("chapterName", ""),
                    taskType = CglTaskType.fromName(t.optString("taskType")),
                    durationMinutes = t.optInt("durationMinutes", 60),
                    priority = t.optInt("priority", 3),
                    status = CglTaskStatus.fromName(t.optString("status")),
                    dayPart = t.optInt("dayPart", 1),
                    totalParts = t.optInt("totalParts", 1),
                    notes = t.optString("notes", ""),
                    completedAt = t.optLong("completedAt", 0L),
                ))
            }
        }
        val sessions = ArrayList<CglFocusSession>()
        o.optJSONArray("focusSessions")?.let { a ->
            for (i in 0 until a.length()) {
                val f = a.getJSONObject(i)
                sessions.add(CglFocusSession(
                    id = f.optString("id", UUID.randomUUID().toString()),
                    subject = CglSubject.fromId(f.optString("subject")),
                    chapterName = f.optString("chapterName", ""),
                    mode = CglTimerMode.fromName(f.optString("mode")),
                    durationSec = f.optInt("durationSec", 0),
                    startedAt = f.optLong("startedAt", 0L),
                    completedAt = f.optLong("completedAt", 0L),
                    dayIso = f.optString("dayIso", cglTodayIso()),
                ))
            }
        }
        val mocks = ArrayList<CglMockAnalysis>()
        o.optJSONArray("mockAnalyses")?.let { a ->
            for (i in 0 until a.length()) {
                val m = a.getJSONObject(i)
                val scList = ArrayList<CglMockSubjectScore>()
                m.optJSONArray("subjectScores")?.let { sa ->
                    for (j in 0 until sa.length()) {
                        val sc = sa.getJSONObject(j)
                        scList.add(CglMockSubjectScore(
                            subject = CglSubject.fromId(sc.optString("subject")),
                            scoredMarks = sc.optDouble("scoredMarks", 0.0),
                            totalMarks = sc.optDouble("totalMarks", 50.0),
                            correct = sc.optInt("correct", 0),
                            incorrect = sc.optInt("incorrect", 0),
                            unattempted = sc.optInt("unattempted", 0),
                            timeSec = sc.optInt("timeSec", 900),
                        ))
                    }
                }
                mocks.add(CglMockAnalysis(
                    id = m.optString("id", UUID.randomUUID().toString()),
                    title = m.optString("title"),
                    dateIso = m.optString("dateIso", cglTodayIso()),
                    totalMarks = m.optDouble("totalMarks", 100.0),
                    scoredMarks = m.optDouble("scoredMarks", 0.0),
                    correct = m.optInt("correct", 0),
                    incorrect = m.optInt("incorrect", 0),
                    unattempted = m.optInt("unattempted", 0),
                    totalTimeSec = m.optInt("totalTimeSec", 3600),
                    source = m.optString("source", "MANUAL"),
                    subjectScores = scList,
                    notes = m.optString("notes", ""),
                    createdAt = m.optLong("createdAt", System.currentTimeMillis()),
                ))
            }
        }
        val mistakes = ArrayList<CglMistakeItem>()
        o.optJSONArray("mistakes")?.let { a ->
            for (i in 0 until a.length()) {
                val mi = a.getJSONObject(i)
                mistakes.add(CglMistakeItem(
                    id = mi.optString("id", UUID.randomUUID().toString()),
                    mockId = mi.optString("mockId", ""),
                    mockTitle = mi.optString("mockTitle", ""),
                    subject = CglSubject.fromId(mi.optString("subject")),
                    chapterName = mi.optString("chapterName", ""),
                    questionText = mi.optString("questionText"),
                    selectedAnswer = mi.optString("selectedAnswer", ""),
                    correctAnswer = mi.optString("correctAnswer", ""),
                    detailedSolution = mi.optString("detailedSolution", ""),
                    category = CglMistakeCategory.fromId(mi.optString("category")),
                    timeSpentSec = mi.optInt("timeSpentSec", 0),
                    resolved = mi.optBoolean("resolved", false),
                    createdAt = mi.optLong("createdAt", System.currentTimeMillis()),
                ))
            }
        }
        val vocab = ArrayList<CglVocabEntry>()
        o.optJSONArray("vocabEntries")?.let { a ->
            for (i in 0 until a.length()) {
                val v = a.getJSONObject(i)
                vocab.add(CglVocabEntry(
                    id = v.optString("id", UUID.randomUUID().toString()),
                    word = v.optString("word"),
                    hindiMeaning = v.optString("hindiMeaning", ""),
                    englishMeaning = v.optString("englishMeaning", ""),
                    example = v.optString("example", ""),
                    mnemonic = v.optString("mnemonic", ""),
                    isDifficult = v.optBoolean("isDifficult", false),
                    intervalStage = v.optInt("intervalStage", 0).coerceIn(0, 4),
                    nextReviewIso = v.optString("nextReviewIso", cglTodayIso()),
                    lastReviewedAt = v.optLong("lastReviewedAt", 0L),
                    reviewCount = v.optInt("reviewCount", 0),
                ))
            }
        }
        return CglStateSnapshot(
            settings = settings,
            chapters = if (chapters.isEmpty()) defaultNtpcChapters() else chapters,
            tasks = tasks,
            focusSessions = sessions,
            mockAnalyses = mocks,
            mistakes = mistakes,
            vocabEntries = vocab,
            xpTotal = o.optInt("xpTotal", 0),
            rewardedKeys = rewards,
            activeTimer = activeTimer,
            lastBacklogCheckIso = o.optString("lastBacklogCheckIso", ""),
            updatedAt = o.optLong("updatedAt", System.currentTimeMillis()),
        )
    }

    companion object {
        private const val PREFS_NAME = "ntpc_study_prefs"
        private const val KEY_MIRROR = "ntpc_state_mirror_v1"
        private const val FILE_NAME = "ntpc_study_state_v1.json"

        @Volatile
        private var INSTANCE: CglRepository? = null

        fun getInstance(context: Context): CglRepository =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: CglRepository(context.applicationContext).also { INSTANCE = it }
            }
    }
}
