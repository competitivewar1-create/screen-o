package com.example.viewmodel

import android.content.Context
import android.content.SharedPreferences
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.LocalStudySuiteRepository
import com.example.data.StudySuiteRepository
import com.example.data.local.PanDrawDatabase
import com.example.model.DailyStudyBucket
import com.example.model.StudySessionRecord
import com.example.model.StudyTimerUiState
import com.example.model.TimerPhase
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class StudyTimerViewModel(
    private val repository: StudySuiteRepository? = null,
    private val prefs: SharedPreferences? = null,
    private val clockMillis: () -> Long = { System.currentTimeMillis() },
) : ViewModel() {

    private val _uiState = MutableStateFlow(StudyTimerUiState())
    val uiState: StateFlow<StudyTimerUiState> = _uiState.asStateFlow()

    private var tickerJob: Job? = null
    private var targetEndEpochMs: Long = 0L

    companion object {
        private const val PREFS_NAME = "pandraw_study_timer_prefs"
        private const val KEY_IS_RUNNING = "timer_running"
        private const val KEY_PHASE = "timer_phase"
        private const val KEY_TARGET_END = "timer_target_end"
        private const val KEY_REMAINING = "timer_remaining"
        private const val KEY_STUDY_MIN = "study_minutes"
        private const val KEY_BREAK_MIN = "break_minutes"
        private const val KEY_LABEL = "session_label"

        fun factory(context: Context): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    val appContext = context.applicationContext
                    val db = PanDrawDatabase.getInstance(appContext)
                    val repo = LocalStudySuiteRepository(
                        appContext,
                        db.notebookDao(),
                        db.pdfDocumentDao(),
                        db.studySessionDao()
                    )
                    val sharedPrefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    return StudyTimerViewModel(repo, sharedPrefs) as T
                }
            }

        fun formatDayKey(epochMs: Long): String {
            val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            return fmt.format(Date(epochMs))
        }
    }

    init {
        restoreFromPrefs()
        observeSessions()
        syncWithClock()
    }

    private fun observeSessions() {
        val repo = repository ?: return
        viewModelScope.launch {
            repo.studySessions.collect { sessions ->
                updateStatsFromSessions(sessions)
            }
        }
    }

    private fun updateStatsFromSessions(sessions: List<StudySessionRecord>) {
        val now = clockMillis()
        val todayKey = formatDayKey(now)
        val todayList = sessions.filter { it.dayKey == todayKey }
        val todayMinutes = todayList.sumOf { it.durationMinutes }
        val todayCount = todayList.size

        // Build rolling 7-day breakdown
        val cal = Calendar.getInstance().apply { timeInMillis = now }
        val dayShortFmt = SimpleDateFormat("EEE", Locale.getDefault())
        val byDay = sessions.groupBy { it.dayKey }
        val buckets = (6 downTo 0).map { daysAgo ->
            val dayCal = (cal.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -daysAgo) }
            val key = formatDayKey(dayCal.timeInMillis)
            val label = dayShortFmt.format(dayCal.time)
            val list = byDay[key].orEmpty()
            DailyStudyBucket(
                dayKey = key,
                dayLabel = label,
                totalMinutes = list.sumOf { it.durationMinutes },
                sessionCount = list.size
            )
        }

        // Compute consecutive streak ending today (or yesterday if none yet today)
        var streak = 0
        var offset = if ((byDay[todayKey]?.isNotEmpty() == true)) 0 else 1
        while (true) {
            val checkCal = (cal.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -offset) }
            val key = formatDayKey(checkCal.timeInMillis)
            if (byDay[key]?.isNotEmpty() == true) {
                streak++
                offset++
            } else {
                break
            }
        }

        _uiState.update {
            it.copy(
                todayMinutes = todayMinutes,
                todaySessions = todayCount,
                streakDays = streak,
                weeklyBuckets = buckets,
                recentSessions = sessions.take(15)
            )
        }
    }

    fun setStudyDurationMinutes(minutes: Int) {
        val clamped = minutes.coerceIn(5, 120)
        _uiState.update { state ->
            val updateRemaining = !state.isRunning && state.phase == TimerPhase.FOCUS
            val total = clamped * 60_000L
            state.copy(
                studyDurationMinutes = clamped,
                remainingMillis = if (updateRemaining) total else state.remainingMillis,
                totalPhaseMillis = if (updateRemaining) total else state.totalPhaseMillis
            )
        }
        saveToPrefs()
    }

    fun setBreakDurationMinutes(minutes: Int) {
        val clamped = minutes.coerceIn(1, 45)
        _uiState.update { state ->
            val updateRemaining = !state.isRunning && state.phase == TimerPhase.BREAK
            val total = clamped * 60_000L
            state.copy(
                breakDurationMinutes = clamped,
                remainingMillis = if (updateRemaining) total else state.remainingMillis,
                totalPhaseMillis = if (updateRemaining) total else state.totalPhaseMillis
            )
        }
        saveToPrefs()
    }

    fun setSessionLabel(label: String) {
        _uiState.update { it.copy(sessionLabel = label.take(36)) }
        saveToPrefs()
    }

    fun startOrResume() {
        val state = _uiState.value
        if (state.isRunning) return
        val rem = state.remainingMillis.coerceAtLeast(1_000L)
        targetEndEpochMs = clockMillis() + rem
        _uiState.update { it.copy(isRunning = true) }
        saveToPrefs()
        startTicker()
    }

    fun pause() {
        val state = _uiState.value
        if (!state.isRunning) return
        tickerJob?.cancel()
        val remaining = (targetEndEpochMs - clockMillis()).coerceAtLeast(0L)
        targetEndEpochMs = 0L
        _uiState.update { it.copy(isRunning = false, remainingMillis = remaining) }
        saveToPrefs()
    }

    fun reset() {
        tickerJob?.cancel()
        targetEndEpochMs = 0L
        _uiState.update { state ->
            val total = phaseDurationMillis(state.phase, state.studyDurationMinutes, state.breakDurationMinutes)
            state.copy(isRunning = false, remainingMillis = total, totalPhaseMillis = total)
        }
        saveToPrefs()
    }

    fun switchPhase(targetPhase: TimerPhase) {
        tickerJob?.cancel()
        targetEndEpochMs = 0L
        _uiState.update { state ->
            val total = phaseDurationMillis(targetPhase, state.studyDurationMinutes, state.breakDurationMinutes)
            state.copy(
                phase = targetPhase,
                isRunning = false,
                remainingMillis = total,
                totalPhaseMillis = total
            )
        }
        saveToPrefs()
    }

    fun syncWithClock() {
        val state = _uiState.value
        if (!state.isRunning || targetEndEpochMs <= 0L) return
        val now = clockMillis()
        val remaining = targetEndEpochMs - now
        if (remaining > 0L) {
            _uiState.update { it.copy(remainingMillis = remaining) }
            startTicker()
        } else {
            onPhaseCompleted(completedAt = targetEndEpochMs)
        }
    }

    private fun startTicker() {
        tickerJob?.cancel()
        tickerJob = viewModelScope.launch {
            while (_uiState.value.isRunning) {
                val now = clockMillis()
                val rem = targetEndEpochMs - now
                if (rem <= 0L) {
                    onPhaseCompleted(completedAt = targetEndEpochMs)
                    break
                } else {
                    _uiState.update { it.copy(remainingMillis = rem) }
                }
                delay(500L)
            }
        }
    }

    private fun onPhaseCompleted(completedAt: Long) {
        tickerJob?.cancel()
        val state = _uiState.value
        targetEndEpochMs = 0L

        if (state.phase == TimerPhase.FOCUS) {
            val repo = repository
            val label = state.sessionLabel.ifBlank { "Deep Study" }
            val durationMin = state.studyDurationMinutes
            val dayKey = formatDayKey(completedAt)
            if (repo != null) {
                viewModelScope.launch {
                    repo.recordStudySession(label, durationMin, completedAt, dayKey)
                }
            }
            val nextTotal = state.breakDurationMinutes * 60_000L
            _uiState.update {
                it.copy(
                    phase = TimerPhase.BREAK,
                    isRunning = false,
                    remainingMillis = nextTotal,
                    totalPhaseMillis = nextTotal
                )
            }
        } else {
            val nextTotal = state.studyDurationMinutes * 60_000L
            _uiState.update {
                it.copy(
                    phase = TimerPhase.FOCUS,
                    isRunning = false,
                    remainingMillis = nextTotal,
                    totalPhaseMillis = nextTotal
                )
            }
        }
        saveToPrefs()
    }

    private fun phaseDurationMillis(phase: TimerPhase, studyMin: Int, breakMin: Int): Long {
        return (if (phase == TimerPhase.FOCUS) studyMin else breakMin) * 60_000L
    }

    private fun saveToPrefs() {
        val p = prefs ?: return
        val s = _uiState.value
        p.edit()
            .putBoolean(KEY_IS_RUNNING, s.isRunning)
            .putString(KEY_PHASE, s.phase.name)
            .putLong(KEY_TARGET_END, targetEndEpochMs)
            .putLong(KEY_REMAINING, s.remainingMillis)
            .putInt(KEY_STUDY_MIN, s.studyDurationMinutes)
            .putInt(KEY_BREAK_MIN, s.breakDurationMinutes)
            .putString(KEY_LABEL, s.sessionLabel)
            .apply()
    }

    private fun restoreFromPrefs() {
        val p = prefs ?: return
        val studyMin = p.getInt(KEY_STUDY_MIN, 25).coerceIn(5, 120)
        val breakMin = p.getInt(KEY_BREAK_MIN, 5).coerceIn(1, 45)
        val phase = runCatching {
            TimerPhase.valueOf(p.getString(KEY_PHASE, TimerPhase.FOCUS.name) ?: TimerPhase.FOCUS.name)
        }.getOrDefault(TimerPhase.FOCUS)
        val running = p.getBoolean(KEY_IS_RUNNING, false)
        val savedTarget = p.getLong(KEY_TARGET_END, 0L)
        val total = phaseDurationMillis(phase, studyMin, breakMin)
        val savedRem = p.getLong(KEY_REMAINING, total).coerceIn(0L, total)
        val label = p.getString(KEY_LABEL, "Deep Study") ?: "Deep Study"

        targetEndEpochMs = if (running) savedTarget else 0L
        _uiState.update {
            it.copy(
                phase = phase,
                isRunning = running,
                studyDurationMinutes = studyMin,
                breakDurationMinutes = breakMin,
                remainingMillis = savedRem,
                totalPhaseMillis = total,
                sessionLabel = label
            )
        }
    }
}
