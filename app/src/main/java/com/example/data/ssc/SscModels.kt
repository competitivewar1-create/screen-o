package com.example.data.ssc

data class SscQuestion(
    val id: String,
    val subjectIndex: Int,
    val chapterIndex: Int,
    val subIndex: Int,
    val sectionLabel: String,
    val refLabel: String,
    val prompt: String,
    val options: List<String>, // index 0 is ALWAYS the correct answer
    val explanation: String,
    val detail: String,
    val extra: String,
    val topicTag: String,
    val pageLabel: String,
    val isPyq: Boolean,
    val isComp: Boolean,
    val level: String = "mod", // "easy" | "mod" | "hard"
    val currentLink: String = "",
    val topicName: String = "",
    val subTopicName: String = "",
) {
    val correctAnswer: String get() = options.firstOrNull().orEmpty()
}

data class SscEnglishEntry(
    val prompt: String,
    val options: List<String>,
    val answer: String,
    val explanation: String,
    val detail: String,
    val extra: String,
    val topicTag: String,
)

enum class SscDomain {
    STATIC_GK,
    CURRENT_AFFAIRS,
    PYQ_MOCK,
    COMPUTER,
}

data class SscTopicGroup(
    val index: Int,
    val name: String,
    val subTopicNames: List<String>,
    val questionIds: List<String>,
    val questionCount: Int,
)

data class SscChapter(
    val index: Int,
    val subjectIndex: Int,
    val name: String,
    val nameEn: String,
    val ref: String,
    val tag: String,
    val questionCount: Int,
    val isComp: Boolean,
    val topics: List<SscTopicGroup> = emptyList(),
)

data class SscSubject(
    val index: Int,
    val name: String,
    val nameEn: String,
    val title: String,
    val isPyq: Boolean,
    val isComp: Boolean,
    val chapters: List<SscChapter>,
    val questionCount: Int,
    val isCombo: Boolean = false,
    val isPyqVault: Boolean = false,
) {
    val domain: SscDomain
        get() = when {
            isComp -> SscDomain.COMPUTER
            isPyqVault || isCombo || name.contains("PYQ", ignoreCase = true) -> SscDomain.PYQ_MOCK
            name.contains("करेंट", ignoreCase = true) ||
                nameEn.contains("Current Affairs", ignoreCase = true) ||
                name.contains(" CA", ignoreCase = true) -> SscDomain.CURRENT_AFFAIRS
            else -> SscDomain.STATIC_GK
        }
}

data class SscQuestionBank(
    val subjects: List<SscSubject>,
    val allQuestions: List<SscQuestion>,
    val byId: Map<String, SscQuestion>,
    val bySubject: List<List<SscQuestion>>,
    val byChapter: List<List<List<SscQuestion>>>,
    val englishMap: Map<String, SscEnglishEntry>,
) {
    val gkSubjectCount: Int get() = subjects.count { !it.isComp }
    val compSubjectCount: Int get() = subjects.count { it.isComp }
    val gkQuestionCount: Int get() = allQuestions.count { !it.isComp }
    val compQuestionCount: Int get() = allQuestions.count { it.isComp }
}

data class AttemptStat(
    val attempts: Int = 0,
    val correct: Int = 0,
    val wrong: Int = 0,
    val lastOk: Int = 0,
    val timestamp: Long = 0L,
    val chapter: String = "",
    val chosenOption: Int = -1,
    val timeTakenMs: Long = 0L,
    val mode: String = "",
)

data class MemoryStat(
    val box: Int = 0,
    val wrong: Int = 0,
    val correct: Int = 0,
    val timestamp: Long = 0L,
)

data class SubjectProgressStats(
    val subjectIndex: Int,
    val total: Int,
    val attempted: Int,
    val correct: Int,
    val wrong: Int,
    val mastered: Int,
    val weak: Int,
    val read: Int,
    val bookmarked: Int,
) {
    val accuracy: Int
        get() = if (attempted > 0) ((correct * 100f) / attempted).toInt().coerceIn(0, 100) else 0
}

data class OverallProgressStats(
    val totalQuestions: Int = 0,
    val attemptedQuestions: Int = 0,
    val totalAttempts: Int = 0,
    val totalCorrect: Int = 0,
    val totalWrong: Int = 0,
    val masteredCount: Int = 0,
    val weakCount: Int = 0,
    val readCount: Int = 0,
    val bookmarkCount: Int = 0,
    val todayCount: Int = 0,
    val accuracy: Int = 0,
    val readiness: Int = 0,
)

data class AiOptionBreakdown(
    val option: String,
    val isCorrect: Boolean,
    val why: String,
)

data class AiExplainCard(
    val conceptTitle: String = "",
    val topicTag: String = "",
    val difficulty: String = "Medium",
    val oneLiner: String = "",
    val correctReason: String = "",
    val optionsBreakdown: List<AiOptionBreakdown> = emptyList(),
    val memoryTrick: String = "",
    val examTrap: String = "",
    val bonusFacts: List<String> = emptyList(),
    val depth: String = "simple",
    val timestamp: Long = 0L,
)

data class Diag100SectionSplit(
    val total: Int = 0,
    val correct: Int = 0,
    val wrong: Int = 0,
    val skipped: Int = 0,
    val rawMarks: Double = 0.0,
    val negMarks: Double = 0.0,
    val score: Double = 0.0,
    val maxMarks: Double = 0.0,
    val accuracy: Int = 0,
)

data class Diag100SubjectStat(
    val si: Int,
    val name: String,
    val isComp: Boolean,
    val total: Int,
    val correct: Int,
    val wrong: Int,
    val skipped: Int,
    val score: Double,
    val maxMarks: Double,
    val accuracy: Int,
)

data class Diag100WeakChapter(
    val si: Int,
    val gi: Int,
    val subject: String,
    val chapter: String,
    val isComp: Boolean,
    val wrong: Int,
    val skipped: Int,
    val total: Int,
)

data class Diag100ReviewItem(
    val id: String,
    val si: Int,
    val gi: Int,
    val isComp: Boolean,
    val status: String, // "ok" | "bad" | "skip"
    val selOrigIdx: Int,
    val timeMs: Long = 0L,
)

data class Diag100PriorityItem(
    val topic: String,
    val subject: String,
    val subjectIndex: Int,
    val priority: String,
    val why: String,
    val howToStudy: String,
)

data class Diag100WeekDay(
    val day: String,
    val focus: String,
)

data class Diag100Rx(
    val headline: String = "",
    val marksToTarget: String = "",
    val verdict: String = "",
    val mustStudyNow: List<Diag100PriorityItem> = emptyList(),
    val easyBoosters: List<String> = emptyList(),
    val computerAdvice: String = "",
    val weekPlan: List<Diag100WeekDay> = emptyList(),
)

data class Diag100Report(
    val id: String,
    val ts: Long,
    val count: Int,
    val scope: String, // "mix" | "gk" | "comp"
    val perQ: Double,
    val negPen: Double,
    val hasNeg: Boolean,
    val timeSec: Int,
    val correct: Int,
    val wrong: Int,
    val skipped: Int,
    val rawMarks: Double,
    val negMarks: Double,
    val score: Double,
    val accuracy: Int,
    val gk: Diag100SectionSplit,
    val comp: Diag100SectionSplit,
    val subjects: List<Diag100SubjectStat>,
    val weakChaps: List<Diag100WeakChapter>,
    val review: List<Diag100ReviewItem>,
    val aiRx: Diag100Rx? = null,
    val examStyle: String = "ntpc_2026", // "ntpc_2026" | "standard"
)

data class FixItem(
    val id: String,
    val si: Int,
    val gi: Int,
    val isComp: Boolean,
    val origStatus: String, // "bad" | "skip"
    val selOrigIdx: Int,
    val fixed: Boolean,
    val fixedAt: Long,
)

data class FixTask(
    val tid: String,
    val topic: String,
    val subject: String,
    val subjectIndex: Int,
    val priority: String,
    val why: String,
    val how: String,
    val done: Boolean,
)

data class FixPack(
    val testId: String,
    val testTs: Long,
    val score: Double,
    val count: Int,
    val scope: String,
    val gk: Diag100SectionSplit,
    val comp: Diag100SectionSplit,
    val items: List<FixItem>,
    val tasks: List<FixTask>,
    val updatedAt: Long,
) {
    val totalItems: Int get() = items.size
    val fixedCount: Int get() = items.count { it.fixed }
    val pendingCount: Int get() = items.count { !it.fixed }
    val wrongPending: Int get() = items.count { !it.fixed && it.origStatus == "bad" }
    val skipPending: Int get() = items.count { !it.fixed && it.origStatus == "skip" }
    val gkPending: Int get() = items.count { !it.fixed && !it.isComp }
    val compPending: Int get() = items.count { !it.fixed && it.isComp }
    val doneTasksCount: Int get() = tasks.count { it.done }
    val progressFraction: Float
        get() = if (items.isEmpty()) 1f else (fixedCount.toFloat() / items.size.toFloat()).coerceIn(0f, 1f)
}

data class AiGeneratedMcq(
    val bankId: String? = null,
    val prompt: String,
    val options: List<String>,
    val explanation: String,
    val diff: String = "Medium",
)

data class SavedAiQuestion(
    val id: String,
    val srcId: String,
    val si: Int,
    val gi: Int,
    val isComp: Boolean,
    val prompt: String,
    val options: List<String>,
    val explanation: String,
    val diff: String = "Hard",
    val level: String = "hard",
    val ts: Long = System.currentTimeMillis(),
)

data class AiCustomTest(
    val id: String,
    val title: String,
    val difficulty: String,
    val topic: String,
    val summary: String,
    val si: Int,
    val source: String,
    val ts: Long,
    val mcqs: List<AiGeneratedMcq>,
)

data class AiPlanBlock(
    val label: String,
    val minutes: Int,
    val mode: String,
    val subjectIndex: Int,
    val chapterHint: String,
    val goal: String,
)

data class AiTutorPlan(
    val greeting: String,
    val focusReason: String,
    val totalMinutes: Int,
    val blocks: List<AiPlanBlock>,
    val ts: Long,
)

data class AiChatMessage(
    val role: String, // "user" | "assistant"
    val text: String,
    val followUps: List<String> = emptyList(),
    val ts: Long = System.currentTimeMillis(),
)

data class AiChapterPack(
    val key: String,
    val facts: List<String>,
    val mcqs: List<AiGeneratedMcq>,
    val ts: Long,
)

data class AiMindMapSubNode(
    val term: String,
    val detail: String,
)

data class AiMindMapBranch(
    val title: String,
    val summary: String,
    val subNodes: List<AiMindMapSubNode> = emptyList(),
    val memoryHook: String = "",
    val examTrap: String = "",
)

data class AiMindMapTree(
    val key: String,
    val title: String,
    val centralSummary: String,
    val branches: List<AiMindMapBranch>,
    val mcqs: List<AiGeneratedMcq> = emptyList(),
    val ts: Long = System.currentTimeMillis(),
)

data class SrsBoxStat(
    val box: Int = 0,
    val lastTs: Long = 0L,
    val nextDueTs: Long = 0L,
)

data class LastReadPointer(
    val subjectIndex: Int = 0,
    val chapterIndex: Int = 0,
    val timestamp: Long = 0L,
)

data class SscProgressSnapshot(
    val attempts: Map<String, AttemptStat> = emptyMap(),
    val memory: Map<String, MemoryStat> = emptyMap(),
    val srsBoxes: Map<String, SrsBoxStat> = emptyMap(),
    val bookmarks: Set<String> = emptySet(),
    val reads: Set<String> = emptySet(),
    val known: Set<String> = emptySet(),
    val dailyCounts: Map<String, Int> = emptyMap(),
    val bestStreak: Int = 0,
    val lastRead: LastReadPointer? = null,
    val diagReports: List<Diag100Report> = emptyList(),
    val fixPack: FixPack? = null,
    val aiExplainCache: Map<String, Map<String, AiExplainCard>> = emptyMap(), // qid -> ("simple"/"deep" -> card)
    val aiCustomTests: List<AiCustomTest> = emptyList(),
    val aiChat: List<AiChatMessage> = emptyList(),
    val aiPlan: AiTutorPlan? = null,
    val aiChapterPacks: Map<String, AiChapterPack> = emptyMap(),
    val aiCoachReportJson: String = "",
    val aiTranslations: Map<String, SscEnglishEntry> = emptyMap(), // qid -> paired HI/EN translation
    val savedAiBank: List<SavedAiQuestion> = emptyList(), // p1_saved_ai_bank (permanently saved AI MCQs)
    val preferredLang: String = "", // p1_prefs.optStyle / lang ("hi" | "en" | "bi")
    val wrongReasons: Map<String, String> = emptyMap(), // p1_wrong_reasons (qid -> concept|silly|guess|time)
    val safarStars: Map<String, Int> = emptyMap(), // p1_ms_stars (levelId -> 0..3)
    val safarExamDate: String = "", // p1_ms_exam (YYYY-MM-DD)
    val dailyTarget: Int = 50, // p1_prefs.dailyTarget
)

enum class SscSubScreen {
    DASHBOARD,
    SEARCH,
    RECALL,
    WEAK_HUB,
    CUSTOM_QUIZ,
    SUBJECT_CHAPTERS,
    READ_CHAPTER,
    QUIZ,
    DIAG_SETUP,
    DIAG_EXAM,
    DIAG_REPORT,
    FIXES,
    AI_TUTOR,
}

data class QuizSessionItem(
    val id: String,
    val si: Int,
    val gi: Int,
    val isComp: Boolean,
    val sectionLabel: String,
    val prompt: String,
    val options: List<String>, // index 0 = correct answer
    val shuffledOrder: List<Int>, // indices into options
    val explanation: String,
    val detail: String,
    val extra: String,
    val pageLabel: String,
    val refLabel: String,
    val level: String = "mod",
    val currentLink: String = "",
)

data class ActiveQuizSession(
    val title: String,
    val items: List<QuizSessionItem>,
    val currentIndex: Int = 0,
    val selectedOrigIdx: Int? = null,
    val answered: Boolean = false,
    val correctCount: Int = 0,
    val wrongCount: Int = 0,
    val skippedCount: Int = 0,
    val currentStreak: Int = 0,
    val bestSessionStreak: Int = 0,
    val wrongIds: List<String> = emptyList(),
    val newlyMasteredCount: Int = 0,
    val autoAdvance: Boolean = false,
    val isFinished: Boolean = false,
    val isFixQuiz: Boolean = false,
    val isCustomAiQuiz: Boolean = false,
    val returnScreen: SscSubScreen = SscSubScreen.DASHBOARD,
    val answersByIndex: Map<Int, Int> = emptyMap(),
)

data class ActiveRecallSession(
    val title: String,
    val items: List<QuizSessionItem>,
    val currentIndex: Int = 0,
    val showAnswer: Boolean = false,
    val gradedCount: Int = 0,
    val easyCount: Int = 0,
    val hardCount: Int = 0,
    val isFinished: Boolean = false,
)

data class CustomQuizConfig(
    val selectedSubjects: Set<Int> = emptySet(), // empty = all subjects matching examSource
    val selectedChapters: Set<String> = emptySet(), // "si:gi" keys; empty = all chapters
    val examSource: String = "all", // "all" | "core" | "comp" | "pyq" | "ntpc_gl" | "ntpc_ug" | "group_d"
    val difficultyLevels: Set<String> = emptySet(), // empty = all; "easy" | "mod" | "hard"
    val scope: String = "all", // "all" | "gk" | "comp"
    val statusFilter: String = "all", // "all" | "weak" | "unattempted" | "unread" | "bookmarked" | "known"
    val count: Int = 20, // 0 = all matching
    val shuffle: Boolean = true,
    val autoAdvance: Boolean = false,
    val examStyle: String = "ntpc_2026", // "ntpc_2026" | "standard"
)

data class ActiveDiag100Exam(
    val count: Int, // 50 or 100
    val scope: String, // "mix" | "gk" | "comp"
    val perQ: Double,
    val negPen: Double,
    val hasNeg: Boolean,
    val hasTimer: Boolean,
    val totalSeconds: Int,
    val remainingSeconds: Int,
    val items: List<QuizSessionItem>,
    val currentIndex: Int = 0,
    val answers: Map<Int, Int> = emptyMap(), // itemIndex -> origOptIdx
    val markedReview: Set<Int> = emptySet(),
    val visitedIndices: Set<Int> = setOf(0),
    val perQuestionMs: Map<Int, Long> = emptyMap(),
    val questionStartedAt: Long = System.currentTimeMillis(),
    val startedAt: Long = System.currentTimeMillis(),
    val examStyle: String = "ntpc_2026",
)

data class Diag100SetupConfig(
    val count: Int = 50,
    val scope: String = "mix",
    val hasNeg: Boolean = true,
    val hasTimer: Boolean = true,
    val examStyle: String = "ntpc_2026", // "ntpc_2026" (1/3 neg, 90m) | "standard" (1/4 neg, 60m)
)

data class DayActivityPoint(
    val dateKey: String,
    val label: String,
    val count: Int,
)

data class ReaderPrefs(
    val hideAnswers: Boolean = false,
    val showBilingual: Boolean = true,
    val fontScaleSp: Float = 1f, // 0.9f, 1f, 1.15f, 1.3f
    val filter: String = "all", // "all" | "unread" | "weak" | "saved" | "known"
    val levelFilter: String = "all", // "all" | "easy" | "mod" | "hard"
    val selectedTopicName: String = "", // "" = All topics inside chapter
    val studyMode: String = "guided", // "guided" | "notes" | "oneliner" | "practice"
)

data class AuditedQuestionResult(
    val qid: String,
    val subjectIndex: Int,
    val chapterIndex: Int,
    val verdict: String, // "verified" | "upgraded" | "fixed_error"
    val issueSummary: String,
    val upgradedPrompt: String,
    val upgradedOptions: List<String>, // index 0 = correct answer
    val explanation: String,
    val memoryTrick: String = "",
    val examTrap: String = "",
    val extraFacts: List<String> = emptyList(),
    val level: String = "mod",
    val teacherNote: String = "",
    val auditedAt: Long = System.currentTimeMillis(),
)
