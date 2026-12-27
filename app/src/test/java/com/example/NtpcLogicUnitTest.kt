package com.example

import com.example.data.cgl.CglChapter
import com.example.data.cgl.CglStateSnapshot
import com.example.data.cgl.CglSubject
import com.example.data.cgl.CglVocabEntry
import com.example.data.cgl.NtpcWeaknessAnalyzer
import com.example.data.ssc.AttemptStat
import com.example.data.ssc.MemoryStat
import com.example.data.ssc.SscChapter
import com.example.data.ssc.SscProgressSnapshot
import com.example.data.ssc.SscQuestion
import com.example.data.ssc.SscQuestionBank
import com.example.data.ssc.SscSubject
import com.example.data.ssc.SrsBoxStat
import androidx.compose.ui.graphics.toArgb
import com.example.ui.cgl.CglAccentSwatches
import com.example.ui.cgl.CglThemePresets
import com.example.ui.cgl.resolveCglPalette
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure JVM unit tests for NTPC analytics, weakness detection, SRS intervals,
 * XP/level calculation, and the 10-Theme global Theme Studio palette resolver.
 * Runs deterministically without requiring network-fetched Robolectric SDK jars.
 */
class NtpcLogicUnitTest {

    @Test
    fun `theme studio provides 10 unique presets with distinct dark and light palettes`() {
        assertEquals(10, CglThemePresets.size)
        val ids = CglThemePresets.map { it.id }.toSet()
        assertEquals("All 10 theme preset IDs must be unique", 10, ids.size)
        assertEquals(9, CglAccentSwatches.size)

        for (preset in CglThemePresets) {
            val dark = resolveCglPalette(preset.id, darkTheme = true, customAccentHex = 0L)
            val light = resolveCglPalette(preset.id, darkTheme = false, customAccentHex = 0L)
            assertTrue("${preset.id} dark flag", dark.isDark)
            assertTrue("${preset.id} light flag", !light.isDark)
            assertNotEquals("${preset.id} dark/light bg must differ", dark.bg, light.bg)

            val customAccent = 0xFFEC4899L
            val overridden = resolveCglPalette(preset.id, darkTheme = true, customAccentHex = customAccent)
            assertEquals("Custom accent must override preset primary", customAccent, overridden.primary.toArgb().toLong() and 0xFFFFFFFFL)
        }
    }

    @Test
    fun `weakness analyzer flags weak chapters slow topics frequent wrong and due SRS`() {
        val q0 = SscQuestion(
            id = "q_0",
            subjectIndex = 0,
            chapterIndex = 0,
            subIndex = 0,
            sectionLabel = "Polity · Articles",
            refLabel = "Art 32",
            prompt = "Article 32 deals with?",
            options = listOf("Constitutional Remedies", "Equality", "Speech", "Religion"),
            explanation = "Heart and soul of Constitution",
            detail = "",
            extra = "",
            topicTag = "polity",
            pageLabel = "p1",
            isPyq = true,
            isComp = false,
            level = "hard",
            topicName = "Articles",
        )
        val q1 = SscQuestion(
            id = "q_1",
            subjectIndex = 0,
            chapterIndex = 0,
            subIndex = 1,
            sectionLabel = "Polity · Articles",
            refLabel = "Art 14",
            prompt = "Article 14 deals with?",
            options = listOf("Equality before Law", "Remedies", "Education", "Property"),
            explanation = "Right to Equality",
            detail = "",
            extra = "",
            topicTag = "polity",
            pageLabel = "p1",
            isPyq = true,
            isComp = false,
            level = "mod",
            topicName = "Articles",
        )
        val q2 = SscQuestion(
            id = "q_2",
            subjectIndex = 0,
            chapterIndex = 1,
            subIndex = 0,
            sectionLabel = "History · Mauryan",
            refLabel = "321 BCE",
            prompt = "Founder of Mauryan Empire?",
            options = listOf("Chandragupta", "Ashoka", "Bindusara", "Harsha"),
            explanation = "Founded with help of Chanakya",
            detail = "",
            extra = "",
            topicTag = "history",
            pageLabel = "p2",
            isPyq = false,
            isComp = false,
            level = "easy",
            topicName = "Mauryan",
        )

        val ch0 = SscChapter(index = 0, subjectIndex = 0, name = "Indian Polity", nameEn = "Indian Polity", ref = "P1", tag = "polity", questionCount = 2, isComp = false)
        val ch1 = SscChapter(index = 1, subjectIndex = 0, name = "Ancient History", nameEn = "Ancient History", ref = "H1", tag = "history", questionCount = 1, isComp = false)
        val subj = SscSubject(index = 0, name = "Static GK", nameEn = "Static GK", title = "Static GK", isPyq = false, isComp = false, chapters = listOf(ch0, ch1), questionCount = 3)
        val bank = SscQuestionBank(
            subjects = listOf(subj),
            allQuestions = listOf(q0, q1, q2),
            byId = mapOf(q0.id to q0, q1.id to q1, q2.id to q2),
            bySubject = listOf(listOf(q0, q1, q2)),
            byChapter = listOf(listOf(listOf(q0, q1), listOf(q2))),
            englishMap = emptyMap(),
        )

        val nowMs = 1_800_000_000_000L
        val snap = SscProgressSnapshot(
            attempts = mapOf(
                q0.id to AttemptStat(attempts = 3, correct = 0, wrong = 3, lastOk = 0, timeTakenMs = 45_000L),
                q1.id to AttemptStat(attempts = 2, correct = 0, wrong = 2, lastOk = 0, timeTakenMs = 55_000L),
                q2.id to AttemptStat(attempts = 2, correct = 2, wrong = 0, lastOk = 1, timeTakenMs = 12_000L),
            ),
            memory = mapOf(q0.id to MemoryStat(box = 0, wrong = 3, correct = 0, timestamp = nowMs)),
            srsBoxes = mapOf(q0.id to SrsBoxStat(box = 0, lastTs = nowMs - 86_400_000L, nextDueTs = nowMs - 1000L)),
            bookmarks = setOf(q2.id),
        )

        val report = NtpcWeaknessAnalyzer.analyze(bank, snap, nowMs = nowMs)
        assertEquals(3, report.totalQuestions)
        assertEquals(3, report.attemptedQuestions)
        assertEquals(0, report.unattemptedCount)
        assertEquals(7, report.totalAttempts)
        assertEquals(2, report.totalCorrect)
        assertEquals(5, report.totalWrong)
        assertEquals(listOf("q_0", "q_1"), report.wrongQids)
        assertEquals(listOf("q_2"), report.bookmarkedQids)
        assertEquals(listOf("q_0"), report.dueSrsQids)
        assertEquals("Indian Polity", report.weakChapters.single().chapterName)
        assertEquals("Articles", report.lowAccuracyTopics.single().topicName)
        assertEquals("Articles", report.slowTopics.first().topicName)
        assertEquals("q_0", report.frequentWrongQuestions.first().qid)
        assertEquals(1, report.difficultyCounts["hard"])
        assertEquals(1, report.difficultyCounts["mod"])
        assertEquals(1, report.difficultyCounts["easy"])
    }

    @Test
    fun `spaced repetition intervals and level XP progress match spec`() {
        assertEquals(listOf(1, 3, 7, 15, 30), CglVocabEntry.INTERVAL_DAYS)
        val snap = CglStateSnapshot(xpTotal = 600)
        assertEquals(3, snap.level)
        assertEquals(100, snap.xpIntoLevel)

        val weakCh = CglChapter(subject = CglSubject.GA, name = "Polity", attempted = 10, correct = 5)
        val strongCh = CglChapter(subject = CglSubject.SCIENCE, name = "Physics", attempted = 10, correct = 9)
        assertTrue(weakCh.isWeak)
        assertTrue(!strongCh.isWeak)
    }
}
