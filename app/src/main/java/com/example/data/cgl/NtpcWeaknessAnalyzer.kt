package com.example.data.cgl

import com.example.data.ssc.SscProgressSnapshot
import com.example.data.ssc.SscQuestion
import com.example.data.ssc.SscQuestionBank
import kotlin.math.roundToInt

data class NtpcChapterPerf(
    val subjectIndex: Int,
    val chapterIndex: Int,
    val subjectName: String,
    val chapterName: String,
    val totalQuestions: Int,
    val attemptedQuestions: Int,
    val totalAttempts: Int,
    val correct: Int,
    val wrong: Int,
    val avgTimeSec: Int,
    val dueRevisionCount: Int,
) {
    val accuracyPct: Int
        get() = if (totalAttempts > 0) ((correct * 100f) / totalAttempts).roundToInt().coerceIn(0, 100) else 0

    val coveragePct: Int
        get() = if (totalQuestions > 0) ((attemptedQuestions * 100f) / totalQuestions).roundToInt().coerceIn(0, 100) else 0

    val isWeak: Boolean
        get() = (totalAttempts >= 2 && accuracyPct < 65) || (wrong >= 2 && wrong >= correct)
}

data class NtpcTopicPerf(
    val subjectIndex: Int,
    val chapterIndex: Int,
    val topicName: String,
    val chapterName: String,
    val totalQuestions: Int,
    val attempted: Int,
    val correct: Int,
    val wrong: Int,
    val avgTimeSec: Int,
    val dueRevisionCount: Int,
) {
    val accuracyPct: Int
        get() = if (attempted > 0) ((correct * 100f) / attempted).roundToInt().coerceIn(0, 100) else 0
}

data class NtpcFrequentWrongItem(
    val qid: String,
    val prompt: String,
    val sectionLabel: String,
    val wrongCount: Int,
    val attempts: Int,
    val avgTimeSec: Int,
)

data class NtpcWeaknessReport(
    val totalQuestions: Int = 0,
    val attemptedQuestions: Int = 0,
    val unattemptedCount: Int = 0,
    val totalAttempts: Int = 0,
    val totalCorrect: Int = 0,
    val totalWrong: Int = 0,
    val accuracyPct: Int = 0,
    val avgSolveSec: Int = 0,
    val wrongQids: List<String> = emptyList(),
    val bookmarkedQids: List<String> = emptyList(),
    val dueSrsQids: List<String> = emptyList(),
    val chapterPerfs: List<NtpcChapterPerf> = emptyList(),
    val weakChapters: List<NtpcChapterPerf> = emptyList(),
    val lowAccuracyTopics: List<NtpcTopicPerf> = emptyList(),
    val slowTopics: List<NtpcTopicPerf> = emptyList(),
    val revisionNeededTopics: List<NtpcTopicPerf> = emptyList(),
    val frequentWrongQuestions: List<NtpcFrequentWrongItem> = emptyList(),
    val difficultyCounts: Map<String, Int> = emptyMap(),
)

/**
 * Pure read-only analytics & weakness detection engine over the EXISTING SscQuestionBank
 * and its separate user tracking store (SscProgressSnapshot).
 * Never mutates, copies, or duplicates any question content.
 */
object NtpcWeaknessAnalyzer {

    fun analyze(
        bank: SscQuestionBank?,
        snap: SscProgressSnapshot,
        subjectFilterIndex: Int? = null,
        nowMs: Long = System.currentTimeMillis(),
    ): NtpcWeaknessReport {
        if (bank == null) return NtpcWeaknessReport()

        val questions: List<SscQuestion> = if (subjectFilterIndex != null) {
            bank.bySubject.getOrNull(subjectFilterIndex).orEmpty()
        } else {
            bank.allQuestions
        }
        if (questions.isEmpty()) return NtpcWeaknessReport()

        val diffCounts = HashMap<String, Int>(4)
        val wrongQids = ArrayList<String>()
        val bookmarkedQids = ArrayList<String>()
        val dueSrsQids = ArrayList<String>()
        val freqWrong = ArrayList<NtpcFrequentWrongItem>()

        var attemptedQs = 0
        var totalAtt = 0
        var totalOk = 0
        var totalBad = 0
        var timeSumMs = 0L
        var timeSamples = 0

        data class ChapAcc(
            val si: Int,
            val gi: Int,
            val sName: String,
            val cName: String,
            var totalQ: Int = 0,
            var attQ: Int = 0,
            var att: Int = 0,
            var ok: Int = 0,
            var bad: Int = 0,
            var msSum: Long = 0L,
            var msCnt: Int = 0,
            var due: Int = 0,
        )

        data class TopicAcc(
            val si: Int,
            val gi: Int,
            val topic: String,
            val cName: String,
            var totalQ: Int = 0,
            var att: Int = 0,
            var ok: Int = 0,
            var bad: Int = 0,
            var msSum: Long = 0L,
            var msCnt: Int = 0,
            var due: Int = 0,
        )

        val byChap = HashMap<String, ChapAcc>()
        val byTopic = HashMap<String, TopicAcc>()

        for (q in questions) {
            diffCounts[q.level] = (diffCounts[q.level] ?: 0) + 1

            val sObj = bank.subjects.getOrNull(q.subjectIndex)
            val cObj = sObj?.chapters?.getOrNull(q.chapterIndex)
            val sName = sObj?.name ?: "Subject"
            val cName = cObj?.name ?: "Chapter"
            val cKey = "${q.subjectIndex}:${q.chapterIndex}"
            val chap = byChap.getOrPut(cKey) { ChapAcc(q.subjectIndex, q.chapterIndex, sName, cName) }
            chap.totalQ++

            val topicLabel = q.topicName.ifBlank { q.topicTag.ifBlank { cName } }
            val tKey = "$cKey|$topicLabel"
            val topic = byTopic.getOrPut(tKey) { TopicAcc(q.subjectIndex, q.chapterIndex, topicLabel, cName) }
            topic.totalQ++

            val a = snap.attempts[q.id]
            val m = snap.memory[q.id]
            val box = snap.srsBoxes[q.id]
            val isBm = q.id in snap.bookmarks
            if (isBm) bookmarkedQids.add(q.id)

            val isDue = (box != null && box.nextDueTs <= nowMs) ||
                (box == null && m != null && (m.box == 0 || m.wrong > 0))
            if (isDue) {
                dueSrsQids.add(q.id)
                chap.due++
                topic.due++
            }

            val isWrong = (a != null && a.wrong > 0 && a.lastOk == 0) ||
                (m != null && m.wrong > 0 && m.box < 3 && q.id !in snap.known)
            if (isWrong) wrongQids.add(q.id)

            if (a != null && a.attempts > 0) {
                attemptedQs++
                totalAtt += a.attempts
                totalOk += a.correct
                totalBad += a.wrong
                chap.attQ++
                chap.att += a.attempts
                chap.ok += a.correct
                chap.bad += a.wrong
                topic.att += a.attempts
                topic.ok += a.correct
                topic.bad += a.wrong

                if (a.timeTakenMs > 0L) {
                    timeSumMs += a.timeTakenMs
                    timeSamples++
                    chap.msSum += a.timeTakenMs
                    chap.msCnt++
                    topic.msSum += a.timeTakenMs
                    topic.msCnt++
                }
                if (a.wrong > 0) {
                    freqWrong.add(
                        NtpcFrequentWrongItem(
                            qid = q.id,
                            prompt = q.prompt,
                            sectionLabel = q.sectionLabel,
                            wrongCount = maxOf(a.wrong, m?.wrong ?: 0),
                            attempts = a.attempts,
                            avgTimeSec = if (a.timeTakenMs > 0L) (a.timeTakenMs / 1000L).toInt() else 0,
                        )
                    )
                }
            }
        }

        val chapterPerfs = byChap.values.map { c ->
            NtpcChapterPerf(
                subjectIndex = c.si,
                chapterIndex = c.gi,
                subjectName = c.sName,
                chapterName = c.cName,
                totalQuestions = c.totalQ,
                attemptedQuestions = c.attQ,
                totalAttempts = c.att,
                correct = c.ok,
                wrong = c.bad,
                avgTimeSec = if (c.msCnt > 0) ((c.msSum / c.msCnt) / 1000L).toInt() else 0,
                dueRevisionCount = c.due,
            )
        }.sortedWith(
            compareByDescending<NtpcChapterPerf> { it.isWeak }
                .thenByDescending { it.wrong }
                .thenBy { if (it.totalAttempts > 0) it.accuracyPct else 101 }
        )

        val topicPerfs = byTopic.values.map { t ->
            NtpcTopicPerf(
                subjectIndex = t.si,
                chapterIndex = t.gi,
                topicName = t.topic,
                chapterName = t.cName,
                totalQuestions = t.totalQ,
                attempted = t.att,
                correct = t.ok,
                wrong = t.bad,
                avgTimeSec = if (t.msCnt > 0) ((t.msSum / t.msCnt) / 1000L).toInt() else 0,
                dueRevisionCount = t.due,
            )
        }

        val weakChapters = chapterPerfs.filter { it.isWeak }.take(12)
        val lowAccTopics = topicPerfs
            .filter { it.attempted >= 2 && it.accuracyPct < 70 }
            .sortedWith(compareBy<NtpcTopicPerf> { it.accuracyPct }.thenByDescending { it.wrong })
            .take(12)
        val slowTopics = topicPerfs
            .filter { it.avgTimeSec > 0 && it.attempted >= 2 }
            .sortedByDescending { it.avgTimeSec }
            .take(10)
        val revTopics = topicPerfs
            .filter { it.dueRevisionCount > 0 }
            .sortedByDescending { it.dueRevisionCount }
            .take(12)

        return NtpcWeaknessReport(
            totalQuestions = questions.size,
            attemptedQuestions = attemptedQs,
            unattemptedCount = (questions.size - attemptedQs).coerceAtLeast(0),
            totalAttempts = totalAtt,
            totalCorrect = totalOk,
            totalWrong = totalBad,
            accuracyPct = if (totalAtt > 0) ((totalOk * 100f) / totalAtt).roundToInt().coerceIn(0, 100) else 0,
            avgSolveSec = if (timeSamples > 0) ((timeSumMs / timeSamples) / 1000L).toInt() else 0,
            wrongQids = wrongQids,
            bookmarkedQids = bookmarkedQids,
            dueSrsQids = dueSrsQids,
            chapterPerfs = chapterPerfs,
            weakChapters = weakChapters,
            lowAccuracyTopics = lowAccTopics,
            slowTopics = slowTopics,
            revisionNeededTopics = revTopics,
            frequentWrongQuestions = freqWrong.sortedWith(
                compareByDescending<NtpcFrequentWrongItem> { it.wrongCount }
                    .thenByDescending { it.attempts }
            ).take(25),
            difficultyCounts = diffCounts,
        )
    }
}
