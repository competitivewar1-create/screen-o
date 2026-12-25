package com.example.data.ssc

import java.util.Locale

enum class CoachActionType {
    FIX_TEST_MISTAKES,
    REVIEW_DUE_RECALL,
    RESCUE_WEAK_CHAPTER,
    LEARN_NEXT_TOPIC,
}

data class CoachRecommendation(
    val type: CoachActionType,
    val badge: String,
    val title: String,
    val reason: String,
    val durationLabel: String,
    val ctaLabel: String,
    val subjectIndex: Int,
    val chapterIndex: Int,
    val topicName: String = "",
    val questionIds: List<String> = emptyList(),
)

data class CoachMissionStep(
    val id: String,
    val order: Int,
    val title: String,
    val subtitle: String,
    val doneLabel: String,
    val isDone: Boolean,
    val estMinutes: Int,
    val actionType: CoachActionType,
    val subjectIndex: Int,
    val chapterIndex: Int,
    val topicName: String = "",
)

data class SubjectDiagnosis(
    val subject: SscSubject,
    val accuracy: Int,
    val attempted: Int,
    val read: Int,
    val mastered: Int,
    val weak: Int,
    val status: String, // "Needs Focus" | "Improving" | "Strong" | "New"
    val weakestChapterIndex: Int,
    val weakestChapterName: String,
)

data class DailyCoachBrief(
    val headline: String,
    val subline: String,
    val dailyGoal: Int,
    val todayDone: Int,
    val primaryAction: CoachRecommendation,
    val missionSteps: List<CoachMissionStep>,
    val focusSubjects: List<SubjectDiagnosis>,
    val masteredSubjectsCount: Int,
)

/**
 * Pure deterministic, offline-first personal study coach.
 * Analyzes real synced progress (p1_att, p1_mem, r_box, r_read, p1_know, p1_diag_fixes, p1_daily)
 * to tell the student WHAT to study, WHY to study it, and WHAT to do next — zero guesswork.
 */
object SscSmartCoachEngine {

    const val DEFAULT_DAILY_GOAL = 30

    fun buildBrief(
        bank: SscQuestionBank,
        snap: SscProgressSnapshot,
        subjectStats: Map<Int, SubjectProgressStats>,
        overall: OverallProgressStats,
        dueRecallCount: Int,
        lang: String,
    ): DailyCoachBrief {
        val now = System.currentTimeMillis()
        val pendingFixes = snap.fixPack?.items?.filter { !it.fixed }.orEmpty()

        // 1. Diagnose every subject and find weakest chapter in a SINGLE pass
        var weakestChapterInfo: WeakChapterRef? = null
        val diagnoses = bank.subjects.mapNotNull { subj ->
            val st = subjectStats[subj.index] ?: return@mapNotNull null
            val qs = bank.bySubject.getOrNull(subj.index).orEmpty()
            if (qs.isEmpty()) return@mapNotNull null

            var worstChap: SscChapter? = null
            var worstWeak = -1
            var worstUnread = -1
            val subjChapters = bank.byChapter.getOrNull(subj.index)
            for (ch in subj.chapters) {
                val chQs = subjChapters?.getOrNull(ch.index).orEmpty()
                var weakCnt = 0
                var unreadCnt = 0
                for (q in chQs) {
                    if (isQuestionWeak(q.id, snap)) weakCnt++
                    if (q.id !in snap.reads) unreadCnt++
                }
                if (weakCnt > worstWeak || (weakCnt == worstWeak && unreadCnt > worstUnread)) {
                    worstWeak = weakCnt
                    worstUnread = unreadCnt
                    worstChap = ch
                }
                val prevWeakest = weakestChapterInfo
                if (weakCnt > 0 && (prevWeakest == null || weakCnt > prevWeakest.weakCount)) {
                    val topicCounts = HashMap<String, Int>()
                    var topTopic = ""
                    var topTopicCount = 0
                    for (q in chQs) {
                        if (isQuestionWeak(q.id, snap)) {
                            val nextCnt = (topicCounts[q.topicName] ?: 0) + 1
                            topicCounts[q.topicName] = nextCnt
                            if (nextCnt > topTopicCount) {
                                topTopicCount = nextCnt
                                topTopic = q.topicName
                            }
                        }
                    }
                    weakestChapterInfo = WeakChapterRef(
                        si = subj.index,
                        gi = ch.index,
                        subjectName = subj.nameEn.ifBlank { subj.name },
                        chapterName = ch.nameEn.ifBlank { ch.name },
                        topicName = topTopic,
                        weakCount = weakCnt,
                    )
                }
            }

            val status = when {
                st.attempted == 0 && st.read == 0 -> "New"
                st.weak >= 3 || (st.attempted >= 5 && st.accuracy < 60) -> "Needs Focus"
                st.attempted >= 10 && st.accuracy >= 80 -> "Strong"
                else -> "Improving"
            }
            SubjectDiagnosis(
                subject = subj,
                accuracy = st.accuracy,
                attempted = st.attempted,
                read = st.read,
                mastered = st.mastered,
                weak = st.weak,
                status = status,
                weakestChapterIndex = worstChap?.index ?: 0,
                weakestChapterName = worstChap?.name ?: "",
            )
        }

        // Top 3 subjects needing immediate focus (real weak first, then partially read core GK)
        val focusSubjects = diagnoses
            .filter { it.status == "Needs Focus" || (it.status == "Improving" && it.weak > 0) }
            .sortedWith(
                compareByDescending<SubjectDiagnosis> { it.weak }
                    .thenBy { it.accuracy }
            )
            .ifEmpty {
                diagnoses
                    .filter { it.subject.domain == SscDomain.STATIC_GK && it.read < it.subject.questionCount }
                    .sortedBy { it.subject.index }
            }
            .take(3)

        // 2. Find next natural unread lesson (stops immediately on first unread chapter)
        val nextLesson = findNextUnreadLesson(bank, snap, lang)

        // 4. Decide #1 Next Best Action
        val primaryAction = when {
            pendingFixes.isNotEmpty() -> {
                val firstFix = pendingFixes.first()
                CoachRecommendation(
                    type = CoachActionType.FIX_TEST_MISTAKES,
                    badge = "PRIORITY • TEST FIX",
                    title = "Fix ${pendingFixes.size} wrong questions",
                    reason = "Clearing recent mock mistakes is the fastest way to jump +8 to +12 marks.",
                    durationLabel = "~${(pendingFixes.size * 0.8).toInt().coerceIn(3, 15)} min",
                    ctaLabel = "Fix Mistakes Now",
                    subjectIndex = firstFix.si,
                    chapterIndex = firstFix.gi,
                    questionIds = pendingFixes.map { it.id },
                )
            }
            dueRecallCount >= 5 -> {
                val est = (dueRecallCount.coerceAtMost(20) * 0.4).toInt().coerceIn(3, 10)
                CoachRecommendation(
                    type = CoachActionType.REVIEW_DUE_RECALL,
                    badge = "MEMORY CHECK • SRS",
                    title = "Review $dueRecallCount fading concepts",
                    reason = "Quick active recall locks these facts into long-term memory before you forget them.",
                    durationLabel = "~$est min",
                    ctaLabel = "Start Memory Check",
                    subjectIndex = nextLesson.subjectIndex,
                    chapterIndex = nextLesson.chapterIndex,
                )
            }
            weakestChapterInfo != null && weakestChapterInfo.weakCount >= 3 -> {
                CoachRecommendation(
                    type = CoachActionType.RESCUE_WEAK_CHAPTER,
                    badge = "WEAK ZONE • ${weakestChapterInfo.subjectName.uppercase(Locale.ROOT)}",
                    title = "Re-learn: ${weakestChapterInfo.chapterName}",
                    reason = "${weakestChapterInfo.weakCount} concepts missed here. We'll teach them first, then re-test you.",
                    durationLabel = "~8 min • ${weakestChapterInfo.weakCount.coerceAtMost(8)} concepts",
                    ctaLabel = "Teach & Fix Chapter",
                    subjectIndex = weakestChapterInfo.si,
                    chapterIndex = weakestChapterInfo.gi,
                    topicName = weakestChapterInfo.topicName,
                )
            }
            else -> nextLesson
        }

        // 5. Build Today's 3-Step Guided Mission (live auto-checkmarks!)
        val todayDone = overall.todayCount
        val learnDone = overall.readCount > 0 && todayDone >= 5
        val reviseDone = dueRecallCount == 0 && (overall.weakCount == 0 || todayDone >= 15)
        val verifyDone = todayDone >= 25 || (snap.diagReports.any { it.ts > now - 86_400_000L })

        val missionSteps = listOf(
            CoachMissionStep(
                id = "learn",
                order = 1,
                title = "Learn: ${nextLesson.title.removePrefix("Learn: ")}",
                subtitle = if (nextLesson.topicName.isNotBlank()) "Guided Teach → Check (${nextLesson.topicName})" else "Step-by-step concept lesson",
                doneLabel = "Learned",
                isDone = learnDone,
                estMinutes = 8,
                actionType = CoachActionType.LEARN_NEXT_TOPIC,
                subjectIndex = nextLesson.subjectIndex,
                chapterIndex = nextLesson.chapterIndex,
                topicName = nextLesson.topicName,
            ),
            CoachMissionStep(
                id = "revise",
                order = 2,
                title = if (dueRecallCount > 0) "Revise $dueRecallCount due cards" else "Clear weak concepts",
                subtitle = if (overall.weakCount > 0) "${overall.weakCount} marked hard / wrong" else "Spaced memory locked in",
                doneLabel = "Revised",
                isDone = reviseDone,
                estMinutes = 6,
                actionType = if (pendingFixes.isNotEmpty()) CoachActionType.FIX_TEST_MISTAKES else CoachActionType.REVIEW_DUE_RECALL,
                subjectIndex = weakestChapterInfo?.si ?: nextLesson.subjectIndex,
                chapterIndex = weakestChapterInfo?.gi ?: nextLesson.chapterIndex,
            ),
            CoachMissionStep(
                id = "verify",
                order = 3,
                title = "Self-check quiz (15 Qs)",
                subtitle = "Verify what you learned under exam timing",
                doneLabel = "Checked",
                isDone = verifyDone,
                estMinutes = 7,
                actionType = CoachActionType.LEARN_NEXT_TOPIC,
                subjectIndex = nextLesson.subjectIndex,
                chapterIndex = nextLesson.chapterIndex,
                topicName = nextLesson.topicName,
            ),
        )

        val headline = when {
            todayDone >= DEFAULT_DAILY_GOAL -> "Daily target crushed"
            todayDone >= 10 -> "Strong momentum today"
            pendingFixes.isNotEmpty() -> "Let's fix your last mistakes"
            dueRecallCount >= 5 -> "Quick revision keeps you sharp"
            else -> "Your next lesson is ready"
        }

        val subline = when {
            todayDone >= DEFAULT_DAILY_GOAL -> "Take a timed mock or keep learning ahead of schedule."
            else -> "${(DEFAULT_DAILY_GOAL - todayDone).coerceAtLeast(0)} Qs left for today's goal • ${overall.readCount} read • ${overall.accuracy}% acc"
        }

        return DailyCoachBrief(
            headline = headline,
            subline = subline,
            dailyGoal = DEFAULT_DAILY_GOAL,
            todayDone = todayDone,
            primaryAction = primaryAction,
            missionSteps = missionSteps,
            focusSubjects = focusSubjects,
            masteredSubjectsCount = diagnoses.count { it.status == "Strong" },
        )
    }

    /**
     * Picks the best bite-sized micro-lesson batch (6–8 concepts) inside a chapter/topic:
     * weak/missed items first, then unread items in original book order, finally review items.
     */
    fun pickGuidedLessonBatch(
        candidates: List<SscQuestion>,
        snap: SscProgressSnapshot,
        batchSize: Int = 8,
    ): List<SscQuestion> {
        if (candidates.isEmpty()) return emptyList()
        val weak = candidates.filter { isQuestionWeak(it.id, snap) }
        val unread = candidates.filter { it.id !in snap.reads && !isQuestionWeak(it.id, snap) }
        val rest = candidates.filter { it.id in snap.reads && !isQuestionWeak(it.id, snap) }
        return (weak + unread + rest).take(batchSize)
    }

    private fun isQuestionWeak(qid: String, snap: SscProgressSnapshot): Boolean {
        val m = snap.memory[qid]
        val a = snap.attempts[qid]
        return (m != null && (m.box == 0 || m.wrong > 0)) || (a != null && a.wrong > a.correct / 2)
    }

    private data class WeakChapterRef(
        val si: Int,
        val gi: Int,
        val subjectName: String,
        val chapterName: String,
        val topicName: String,
        val weakCount: Int,
    )

    private fun findNextUnreadLesson(
        bank: SscQuestionBank,
        snap: SscProgressSnapshot,
        lang: String,
    ): CoachRecommendation {
        val seen = HashSet<Long>(64)

        fun tryChapter(si: Int, gi: Int): CoachRecommendation? {
            val packKey = (si.toLong() shl 32) or (gi.toLong() and 0xffffffffL)
            if (!seen.add(packKey)) return null
            val subj = bank.subjects.getOrNull(si) ?: return null
            val chap = subj.chapters.getOrNull(gi) ?: return null
            val qs = bank.byChapter.getOrNull(si)?.getOrNull(gi).orEmpty()
            var firstUnread: SscQuestion? = null
            var unreadInTopic = 0
            for (q in qs) {
                if (q.id !in snap.reads) {
                    if (firstUnread == null) {
                        firstUnread = q
                        unreadInTopic = 1
                    } else if (firstUnread.topicName.isBlank() || q.topicName == firstUnread.topicName) {
                        unreadInTopic++
                    }
                }
            }
            val unreadQ = firstUnread ?: return null
            val firstTopic = unreadQ.topicName
            val chLabel = if (lang == "en" && chap.nameEn.isNotBlank()) chap.nameEn else chap.name
            val sLabel = if (lang == "en" && subj.nameEn.isNotBlank()) subj.nameEn else subj.name
            return CoachRecommendation(
                type = CoachActionType.LEARN_NEXT_TOPIC,
                badge = "NEXT LESSON • ${sLabel.uppercase(Locale.ROOT)}",
                title = if (firstTopic.isNotBlank()) firstTopic else chLabel,
                reason = "From $chLabel — bite-sized Teach → Check lesson ($unreadInTopic unread left).",
                durationLabel = "~8 min • ${unreadInTopic.coerceAtMost(8)} concepts",
                ctaLabel = "Start Guided Lesson",
                subjectIndex = si,
                chapterIndex = gi,
                topicName = firstTopic,
            )
        }

        snap.lastRead?.let { lr ->
            tryChapter(lr.subjectIndex, lr.chapterIndex)?.let { return it }
        }
        for (s in bank.subjects) {
            if (s.domain == SscDomain.STATIC_GK) {
                for (c in s.chapters) {
                    tryChapter(s.index, c.index)?.let { return it }
                }
            }
        }
        for (s in bank.subjects) {
            for (c in s.chapters) {
                tryChapter(s.index, c.index)?.let { return it }
            }
        }

        val fallbackSubj = bank.subjects.firstOrNull()
        val fallbackChap = fallbackSubj?.chapters?.firstOrNull()
        return CoachRecommendation(
            type = CoachActionType.LEARN_NEXT_TOPIC,
            badge = "REVISION",
            title = fallbackChap?.name ?: "Core GK Revision",
            reason = "Review your bookmarked and core concepts to stay exam-ready.",
            durationLabel = "~6 min",
            ctaLabel = "Start Guided Revision",
            subjectIndex = fallbackSubj?.index ?: 0,
            chapterIndex = fallbackChap?.index ?: 0,
        )
    }
}
