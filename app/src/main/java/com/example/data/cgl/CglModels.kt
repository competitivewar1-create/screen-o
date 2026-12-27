package com.example.data.cgl

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.UUID

/**
 * Focused RRB NTPC subject set (no Maths, no English, no SSC).
 */
enum class CglSubject(val id: String, val displayName: String, val shortName: String, val colorHex: Long) {
    GA("ga", "General Awareness & Static GK", "Static GK", 0xFFF59E0B),
    SCIENCE("science", "General Science", "Science", 0xFF22C55E),
    REASONING("reasoning", "General Intelligence & Reasoning", "Reasoning", 0xFF3B82F6),
    COMPUTER_CA("computer_ca", "Current Affairs & Computer", "CA & Comp", 0xFF8B5CF6);

    companion object {
        fun fromId(id: String?): CglSubject = when (id?.lowercase()) {
            "science" -> SCIENCE
            "reasoning" -> REASONING
            "computer_ca", "comp", "ca" -> COMPUTER_CA
            else -> GA
        }
    }
}

enum class CglTaskType(val label: String, val xpReward: Int) {
    CHAPTER("Chapter Study", 45),
    GK_RECALL("GK Active Recall", 30),
    CURRENT_AFFAIRS("Current Affairs", 25),
    MOCK_TEST("NTPC Full Mock", 100),
    REVISION("Spaced Revision", 30),
    CUSTOM("Custom Task", 25);

    companion object {
        fun fromName(name: String?): CglTaskType = when (name) {
            "MATHS_RECALL" -> GK_RECALL
            else -> entries.firstOrNull { it.name == name } ?: CHAPTER
        }
    }
}

enum class CglTaskStatus {
    PENDING,
    DONE,
    BACKLOG;

    companion object {
        fun fromName(name: String?): CglTaskStatus = entries.firstOrNull { it.name == name } ?: PENDING
    }
}

enum class CglMistakeCategory(val id: String, val label: String, val colorHex: Long) {
    CONCEPTUAL("conceptual", "Conceptual", 0xFF8B5CF6),
    FACT_MIXUP("calculation", "Fact Mix-up", 0xFFF59E0B),
    SILLY("silly", "Silly Mistake", 0xFFEF4444),
    TIME_MGMT("time", "Time Management", 0xFF3B82F6),
    GUESSWORK("guesswork", "Guesswork", 0xFFEC4899),
    KNOWLEDGE_GAP("gap", "Knowledge Gap", 0xFF14B8A6);

    companion object {
        fun fromId(id: String?): CglMistakeCategory = entries.firstOrNull { it.id == id } ?: CONCEPTUAL
    }
}

enum class CglTimerMode(val label: String) {
    POMODORO("Pomodoro"),
    STOPWATCH("Stopwatch"),
    CUSTOM("Custom");

    companion object {
        fun fromName(name: String?): CglTimerMode = entries.firstOrNull { it.name == name } ?: POMODORO
    }
}

data class CglChapter(
    val id: String = UUID.randomUUID().toString(),
    val subject: CglSubject,
    val name: String,
    val difficulty: Int = 2,      // 1 Easy, 2 Medium, 3 Hard
    val priority: Int = 3,        // 1 Low .. 5 Critical
    val durationDays: Int = 2,    // 1, 2, or 3 days
    val completed: Boolean = false,
    val attempted: Int = 0,
    val correct: Int = 0,
    val avgTimeSec: Int = 0,
    val isCustom: Boolean = false,
) {
    val accuracyPct: Int
        get() = if (attempted > 0) ((correct * 100f) / attempted).toInt().coerceIn(0, 100) else 0

    val isWeak: Boolean
        get() = (attempted >= 5 && accuracyPct < 65) || (difficulty == 3 && !completed && priority >= 4)
}

data class CglStudyTask(
    val id: String = UUID.randomUUID().toString(),
    val dateIso: String,
    val originalDateIso: String = dateIso,
    val title: String,
    val subject: CglSubject,
    val chapterId: String? = null,
    val chapterName: String = "",
    val taskType: CglTaskType = CglTaskType.CHAPTER,
    val durationMinutes: Int = 60,
    val priority: Int = 3,
    val status: CglTaskStatus = CglTaskStatus.PENDING,
    val dayPart: Int = 1,
    val totalParts: Int = 1,
    val notes: String = "",
    val completedAt: Long = 0L,
)

data class CglFocusSession(
    val id: String = UUID.randomUUID().toString(),
    val subject: CglSubject,
    val chapterName: String = "",
    val mode: CglTimerMode = CglTimerMode.POMODORO,
    val durationSec: Int,
    val startedAt: Long,
    val completedAt: Long,
    val dayIso: String,
)

data class CglMistakeItem(
    val id: String = UUID.randomUUID().toString(),
    val mockId: String = "",
    val mockTitle: String = "",
    val subject: CglSubject,
    val chapterName: String = "",
    val questionText: String,
    val selectedAnswer: String = "",
    val correctAnswer: String,
    val detailedSolution: String = "",
    val category: CglMistakeCategory = CglMistakeCategory.CONCEPTUAL,
    val timeSpentSec: Int = 0,
    val resolved: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
)

data class CglMockSubjectScore(
    val subject: CglSubject,
    val scoredMarks: Double,
    val totalMarks: Double,
    val correct: Int,
    val incorrect: Int,
    val unattempted: Int,
    val timeSec: Int,
)

data class CglMockAnalysis(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val dateIso: String,
    val totalMarks: Double = 100.0,
    val scoredMarks: Double = 0.0,
    val correct: Int = 0,
    val incorrect: Int = 0,
    val unattempted: Int = 0,
    val totalTimeSec: Int = 5400,
    val source: String = "MANUAL", // IN_APP | MANUAL | CSV_IMPORT | JSON_IMPORT
    val subjectScores: List<CglMockSubjectScore> = emptyList(),
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis(),
) {
    val accuracyPct: Int
        get() {
            val att = correct + incorrect
            return if (att > 0) ((correct * 100f) / att).toInt().coerceIn(0, 100) else 0
        }
}

/**
 * Spaced-repetition GK Fact / Static Term Card (1d / 3d / 7d / 15d).
 */
data class CglVocabEntry(
    val id: String = UUID.randomUUID().toString(),
    val word: String,          // Term / Article / Year / Formula / Concept
    val hindiMeaning: String,  // Hindi fact / answer
    val englishMeaning: String,// English / Short detail
    val example: String = "",  // Context / PYQ note
    val mnemonic: String = "", // Memory trick
    val isDifficult: Boolean = false,
    val intervalStage: Int = 0, // 0 -> 1d, 1 -> 3d, 2 -> 7d, 3 -> 15d, 4 -> 30d
    val nextReviewIso: String = cglTodayIso(),
    val lastReviewedAt: Long = 0L,
    val reviewCount: Int = 0,
) {
    companion object {
        val INTERVAL_DAYS = listOf(1, 3, 7, 15, 30)
    }

    val intervalLabel: String
        get() = "${INTERVAL_DAYS.getOrElse(intervalStage) { 30 }}d"
}

data class CglAchievementDef(
    val id: String,
    val title: String,
    val description: String,
    val xpBonus: Int,
    val target: Int,
    val current: Int,
) {
    val unlocked: Boolean get() = current >= target
    val progressFrac: Float get() = if (target > 0) (current.toFloat() / target).coerceIn(0f, 1f) else 0f
}

data class CglActiveTimerState(
    val isRunning: Boolean = false,
    val mode: CglTimerMode = CglTimerMode.POMODORO,
    val subject: CglSubject = CglSubject.GA,
    val chapterName: String = "",
    val startedAtMs: Long = 0L,
    val accumulatedSec: Int = 0,
    val targetDurationSec: Int = 25 * 60,
    val breakMinutes: Int = 5,
    val isBreakPhase: Boolean = false,
)

data class CglPlannerSettings(
    val userName: String = "Aspirant",
    val isDarkTheme: Boolean = true,
    val dailyStudyHours: Float = 6.0f,
    val defaultChapterDays: Int = 2,
    val weeklyHolidayDayOfWeek: Int = -1, // Calendar.MONDAY..SUNDAY or -1 for none
    val mockTestDayOfWeek: Int = Calendar.SUNDAY,
    val notificationsEnabled: Boolean = false,
    val reminderHour: Int = 7,
    val reminderMinute: Int = 0,
    val examDateIso: String = "",
    val subjectPriorities: Map<CglSubject, Int> = mapOf(
        CglSubject.GA to 5,
        CglSubject.SCIENCE to 5,
        CglSubject.REASONING to 4,
        CglSubject.COMPUTER_CA to 4,
    ),
    val dailyGkRecallMin: Int = 30,
    val dailyCaMin: Int = 30,
    val dailyFactTarget: Int = 15,
    val themePresetId: String = "dark_academia",
    val customAccentHex: Long = 0L, // 0L = use theme preset's default primary accent
)

data class CglStateSnapshot(
    val settings: CglPlannerSettings = CglPlannerSettings(),
    val chapters: List<CglChapter> = defaultNtpcChapters(),
    val tasks: List<CglStudyTask> = emptyList(),
    val focusSessions: List<CglFocusSession> = emptyList(),
    val mockAnalyses: List<CglMockAnalysis> = emptyList(),
    val mistakes: List<CglMistakeItem> = emptyList(),
    val vocabEntries: List<CglVocabEntry> = emptyList(),
    val xpTotal: Int = 0,
    val rewardedKeys: Set<String> = emptySet(),
    val activeTimer: CglActiveTimerState = CglActiveTimerState(),
    val lastBacklogCheckIso: String = "",
    val updatedAt: Long = System.currentTimeMillis(),
) {
    val level: Int get() = (xpTotal / 250) + 1
    val xpIntoLevel: Int get() = xpTotal % 250
    val levelProgress: Float get() = xpIntoLevel / 250f
    val pendingBacklog: List<CglStudyTask> get() = tasks.filter { it.status == CglTaskStatus.BACKLOG }
    val pendingBacklogMinutes: Int get() = pendingBacklog.sumOf { it.durationMinutes }
}

fun cglTodayIso(): String =
    SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

fun cglOffsetIso(daysFromToday: Int, baseIso: String = cglTodayIso()): String {
    val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    val cal = Calendar.getInstance()
    runCatching { fmt.parse(baseIso)?.let { cal.time = it } }
    cal.add(Calendar.DAY_OF_YEAR, daysFromToday)
    return fmt.format(cal.time)
}

fun cglDayOfWeek(iso: String): Int {
    val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    val cal = Calendar.getInstance()
    runCatching { fmt.parse(iso)?.let { cal.time = it } }
    return cal.get(Calendar.DAY_OF_WEEK)
}

fun cglShortDateLabel(iso: String): String {
    val inFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    val outFmt = SimpleDateFormat("dd MMM", Locale.getDefault())
    return runCatching { inFmt.parse(iso)?.let { outFmt.format(it) } }.getOrNull() ?: iso
}

fun cglShortWeekday(iso: String): String {
    val inFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    val outFmt = SimpleDateFormat("EEE", Locale.getDefault())
    return runCatching { inFmt.parse(iso)?.let { outFmt.format(it) } }.getOrNull() ?: iso
}

fun cglFormatDuration(totalSec: Int): String {
    val s = totalSec.coerceAtLeast(0)
    val h = s / 3600
    val m = (s % 3600) / 60
    val sec = s % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, sec) else "%02d:%02d".format(m, sec)
}

fun cglFormatMinutes(min: Int): String {
    val safe = min.coerceAtLeast(0)
    val h = safe / 60
    val m = safe % 60
    return when {
        h > 0 && m > 0 -> "${h}h ${m}m"
        h > 0 -> "${h}h"
        else -> "${m}m"
    }
}

/**
 * Focused RRB NTPC syllabus (General Awareness, Science, Reasoning, Current Affairs & Computer).
 * Strictly NO Maths, NO English, NO SSC.
 */
fun defaultNtpcChapters(): List<CglChapter> = listOf(
    // GENERAL AWARENESS & STATIC GK
    CglChapter(id = "ga_polity", subject = CglSubject.GA, name = "Indian Polity & Constitution", difficulty = 2, priority = 5, durationDays = 3),
    CglChapter(id = "ga_ancient", subject = CglSubject.GA, name = "Ancient History", difficulty = 2, priority = 4, durationDays = 2),
    CglChapter(id = "ga_medieval", subject = CglSubject.GA, name = "Medieval History", difficulty = 2, priority = 4, durationDays = 2),
    CglChapter(id = "ga_modern", subject = CglSubject.GA, name = "Modern History & Freedom Struggle", difficulty = 2, priority = 5, durationDays = 3),
    CglChapter(id = "ga_indgeo", subject = CglSubject.GA, name = "Indian Geography", difficulty = 2, priority = 5, durationDays = 2),
    CglChapter(id = "ga_worldgeo", subject = CglSubject.GA, name = "World Geography", difficulty = 2, priority = 3, durationDays = 2),
    CglChapter(id = "ga_econ", subject = CglSubject.GA, name = "Indian Economy & Five-Year Plans", difficulty = 3, priority = 4, durationDays = 2),
    CglChapter(id = "ga_rail", subject = CglSubject.GA, name = "Indian Railways & Transport GK", difficulty = 1, priority = 5, durationDays = 1),
    CglChapter(id = "ga_static", subject = CglSubject.GA, name = "Static GK (Awards, Books, Dances)", difficulty = 2, priority = 5, durationDays = 3),
    CglChapter(id = "ga_orgs", subject = CglSubject.GA, name = "UN & International Organizations", difficulty = 1, priority = 4, durationDays = 1),
    CglChapter(id = "ga_sports", subject = CglSubject.GA, name = "Sports, Trophies & Stadiums", difficulty = 1, priority = 4, durationDays = 1),
    CglChapter(id = "ga_env", subject = CglSubject.GA, name = "Environment, Ecology & National Parks", difficulty = 2, priority = 4, durationDays = 2),
    // GENERAL SCIENCE (Physics, Chemistry, Biology)
    CglChapter(id = "sc_units", subject = CglSubject.SCIENCE, name = "Physics: Units, Motion & Force", difficulty = 2, priority = 5, durationDays = 2),
    CglChapter(id = "sc_light", subject = CglSubject.SCIENCE, name = "Physics: Light, Optics & Sound", difficulty = 2, priority = 5, durationDays = 2),
    CglChapter(id = "sc_elec", subject = CglSubject.SCIENCE, name = "Physics: Electricity & Magnetism", difficulty = 3, priority = 4, durationDays = 2),
    CglChapter(id = "sc_heat", subject = CglSubject.SCIENCE, name = "Physics: Work, Energy & Heat", difficulty = 2, priority = 4, durationDays = 1),
    CglChapter(id = "sc_atom", subject = CglSubject.SCIENCE, name = "Chemistry: Atomic Structure & Periodic Table", difficulty = 2, priority = 5, durationDays = 2),
    CglChapter(id = "sc_acids", subject = CglSubject.SCIENCE, name = "Chemistry: Acids, Bases, Salts & pH", difficulty = 2, priority = 5, durationDays = 1),
    CglChapter(id = "sc_metals", subject = CglSubject.SCIENCE, name = "Chemistry: Metals, Non-Metals & Alloys", difficulty = 2, priority = 4, durationDays = 2),
    CglChapter(id = "sc_carbon", subject = CglSubject.SCIENCE, name = "Chemistry: Carbon Compounds & Daily Use", difficulty = 2, priority = 3, durationDays = 1),
    CglChapter(id = "sc_cell", subject = CglSubject.SCIENCE, name = "Biology: Cell & Tissues", difficulty = 2, priority = 4, durationDays = 1),
    CglChapter(id = "sc_human", subject = CglSubject.SCIENCE, name = "Biology: Human Body Systems", difficulty = 2, priority = 5, durationDays = 3),
    CglChapter(id = "sc_disease", subject = CglSubject.SCIENCE, name = "Biology: Vitamins, Nutrition & Diseases", difficulty = 1, priority = 5, durationDays = 2),
    CglChapter(id = "sc_plant", subject = CglSubject.SCIENCE, name = "Biology: Plant Kingdom & Classification", difficulty = 2, priority = 4, durationDays = 2),
    // REASONING (General Intelligence)
    CglChapter(id = "r_analogy", subject = CglSubject.REASONING, name = "Analogy", difficulty = 1, priority = 4, durationDays = 1),
    CglChapter(id = "r_class", subject = CglSubject.REASONING, name = "Classification (Odd One Out)", difficulty = 1, priority = 3, durationDays = 1),
    CglChapter(id = "r_series", subject = CglSubject.REASONING, name = "Number & Alphabet Series", difficulty = 2, priority = 5, durationDays = 2),
    CglChapter(id = "r_coding", subject = CglSubject.REASONING, name = "Coding-Decoding", difficulty = 2, priority = 5, durationDays = 1),
    CglChapter(id = "r_blood", subject = CglSubject.REASONING, name = "Blood Relations", difficulty = 2, priority = 4, durationDays = 1),
    CglChapter(id = "r_dir", subject = CglSubject.REASONING, name = "Direction & Distance", difficulty = 1, priority = 4, durationDays = 1),
    CglChapter(id = "r_syll", subject = CglSubject.REASONING, name = "Syllogism & Statements", difficulty = 2, priority = 5, durationDays = 2),
    CglChapter(id = "r_venn", subject = CglSubject.REASONING, name = "Venn Diagram", difficulty = 1, priority = 4, durationDays = 1),
    CglChapter(id = "r_nonverb", subject = CglSubject.REASONING, name = "Non-Verbal & Mirror/Water Images", difficulty = 2, priority = 3, durationDays = 1),
    CglChapter(id = "r_puzzle", subject = CglSubject.REASONING, name = "Seating Arrangement & Puzzles", difficulty = 3, priority = 4, durationDays = 2),
    // CURRENT AFFAIRS & COMPUTER
    CglChapter(id = "cc_ca2026", subject = CglSubject.COMPUTER_CA, name = "Current Affairs 2025–2026", difficulty = 2, priority = 5, durationDays = 2),
    CglChapter(id = "cc_schemes", subject = CglSubject.COMPUTER_CA, name = "Govt Schemes, Budget & Appointments", difficulty = 2, priority = 5, durationDays = 2),
    CglChapter(id = "cc_comp_base", subject = CglSubject.COMPUTER_CA, name = "Computer Basics & Memory", difficulty = 1, priority = 4, durationDays = 1),
    CglChapter(id = "cc_os", subject = CglSubject.COMPUTER_CA, name = "Operating System & MS Office", difficulty = 2, priority = 4, durationDays = 1),
    CglChapter(id = "cc_net", subject = CglSubject.COMPUTER_CA, name = "Internet, Networking & Abbreviations", difficulty = 2, priority = 4, durationDays = 1),
    CglChapter(id = "cc_shortcuts", subject = CglSubject.COMPUTER_CA, name = "Shortcut Keys & Generations", difficulty = 1, priority = 3, durationDays = 1),
)
