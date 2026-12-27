package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.cgl.CglRepository
import com.example.data.cgl.CglStudyTask
import com.example.data.cgl.CglSubject
import com.example.data.cgl.CglTaskStatus
import com.example.data.cgl.CglTaskType
import com.example.data.cgl.CglTimerMode
import com.example.data.cgl.CglVocabEntry
import com.example.data.cgl.NtpcWeaknessAnalyzer
import com.example.data.cgl.cglOffsetIso
import com.example.data.cgl.cglTodayIso
import com.example.data.ssc.AttemptStat
import com.example.data.ssc.MemoryStat
import com.example.data.ssc.SscProgressSnapshot
import com.example.data.ssc.SscQuestionBankRepository
import com.example.data.ssc.SrsBoxStat
import com.example.ui.cgl.CglThemePresets
import com.example.ui.cgl.resolveCglPalette
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class NtpcSystemIntegrationTest {

    private val context: Context
        get() = ApplicationProvider.getApplicationContext()

    @Test
    fun `existing question bank loads intact with unique valid IDs`() = runBlocking {
        val result = SscQuestionBankRepository.loadBank(context)
        assertTrue("Bank should load successfully: ${result.exceptionOrNull()}", result.isSuccess)
        val bank = result.getOrThrow()
        assertTrue("Bank must contain subjects", bank.subjects.isNotEmpty())
        assertTrue("Bank must contain questions", bank.allQuestions.isNotEmpty())

        val seenIds = HashSet<String>(bank.allQuestions.size)
        for (q in bank.allQuestions) {
            assertTrue("Question ID must not be blank", q.id.isNotBlank())
            assertTrue("Duplicate question ID detected: ${q.id}", seenIds.add(q.id))
            assertTrue("Question options must not be empty for ${q.id}", q.options.isNotEmpty())
            assertTrue("Answer option[0] must not be blank for ${q.id}", q.options[0].isNotBlank())
        }
    }

    @Test
    fun `weakness analyzer detects weak chapters slow topics wrong and due SRS`() = runBlocking {
        val bank = SscQuestionBankRepository.loadBank(context).getOrThrow()
        val firstChapterQuestions = bank.allQuestions.take(3)
        assertTrue("Need at least 3 questions in bank", firstChapterQuestions.size >= 3)

        val q0 = firstChapterQuestions[0]
        val q1 = firstChapterQuestions[1]
        val q2 = firstChapterQuestions[2]
        val nowMs = System.currentTimeMillis()

        val progress = SscProgressSnapshot(
            attempts = mapOf(
                q0.id to AttemptStat(attempts = 3, correct = 0, wrong = 3, lastOk = 0, timeTakenMs = 45_000L),
                q1.id to AttemptStat(attempts = 2, correct = 0, wrong = 2, lastOk = 0, timeTakenMs = 55_000L),
                q2.id to AttemptStat(attempts = 2, correct = 2, wrong = 0, lastOk = 1, timeTakenMs = 12_000L),
            ),
            memory = mapOf(
                q0.id to MemoryStat(box = 0, wrong = 3, correct = 0, timestamp = nowMs),
            ),
            srsBoxes = mapOf(
                q0.id to SrsBoxStat(box = 0, lastTs = nowMs - 86_400_000L, nextDueTs = nowMs - 1000L),
            ),
            bookmarks = setOf(q2.id),
        )

        val report = NtpcWeaknessAnalyzer.analyze(bank, progress, nowMs = nowMs)
        assertEquals(bank.allQuestions.size, report.totalQuestions)
        assertEquals(3, report.attemptedQuestions)
        assertEquals(bank.allQuestions.size - 3, report.unattemptedCount)
        assertEquals(7, report.totalAttempts)
        assertEquals(2, report.totalCorrect)
        assertEquals(5, report.totalWrong)
        assertTrue("q0 must be in wrongQids", q0.id in report.wrongQids)
        assertTrue("q1 must be in wrongQids", q1.id in report.wrongQids)
        assertTrue("q2 must be in bookmarkedQids", q2.id in report.bookmarkedQids)
        assertTrue("q0 must be due for SRS revision", q0.id in report.dueSrsQids)
        assertTrue("Weak chapters should be detected", report.weakChapters.isNotEmpty())
        assertTrue("Slow topics should be detected from timeTakenMs", report.slowTopics.isNotEmpty())
        assertTrue("Frequent wrong questions must rank q0 first", report.frequentWrongQuestions.firstOrNull()?.qid == q0.id)
    }

    @Test
    fun `repository prevents duplicate XP preserves backlog and persists theme studio settings`() {
        val repo = CglRepository.getInstance(context)
        val today = cglTodayIso()
        val yesterday = cglOffsetIso(-1, today)

        // 1. Add custom task & verify duplicate-XP guard
        val taskId = "test_task_xp_guard"
        val task = CglStudyTask(
            id = taskId,
            dateIso = today,
            title = "Static GK Articles Drill",
            subject = CglSubject.GA,
            taskType = CglTaskType.GK_RECALL,
            durationMinutes = 30,
        )
        repo.addCustomTask(task)
        val xpBefore = repo.state.value.xpTotal
        repo.toggleTaskDone(taskId)
        val xpAfterFirstDone = repo.state.value.xpTotal
        assertTrue("Marking task done must award XP", xpAfterFirstDone >= xpBefore + task.taskType.xpReward)

        // Undo & redo must NOT double-award XP for the same task
        repo.toggleTaskDone(taskId)
        repo.toggleTaskDone(taskId)
        assertEquals("Re-completing same task must not duplicate XP", xpAfterFirstDone, repo.state.value.xpTotal)

        // 2. Backlog carry-forward NEVER deletes unfinished past tasks
        val pastTaskId = "test_backlog_task"
        repo.addCustomTask(
            CglStudyTask(
                id = pastTaskId,
                dateIso = yesterday,
                title = "Unfinished Past Revision",
                subject = CglSubject.SCIENCE,
                status = CglTaskStatus.PENDING,
            )
        )
        repo.runBacklogCarryForward()
        val movedTask = repo.state.value.tasks.firstOrNull { it.id == pastTaskId }
        assertTrue("Past pending task must remain present", movedTask != null)
        assertEquals("Past pending task must move to BACKLOG", CglTaskStatus.BACKLOG, movedTask!!.status)

        // Reschedule restores to PENDING on new date
        val tomorrow = cglOffsetIso(1, today)
        repo.rescheduleTask(pastTaskId, tomorrow)
        val rescheduled = repo.state.value.tasks.first { it.id == pastTaskId }
        assertEquals(tomorrow, rescheduled.dateIso)
        assertEquals(CglTaskStatus.PENDING, rescheduled.status)

        // 3. Focus session persists
        val sessionsBefore = repo.state.value.focusSessions.size
        repo.saveFocusSession(CglSubject.REASONING, "Syllogism", CglTimerMode.POMODORO, 1500, System.currentTimeMillis() - 1_500_000L)
        assertEquals(sessionsBefore + 1, repo.state.value.focusSessions.size)

        // 4. Spaced repetition follows 1/3/7/15/30-day cycle
        val vocabId = "test_vocab_srs"
        repo.addOrUpdateVocab(
            CglVocabEntry(
                id = vocabId,
                word = "Article 32",
                hindiMeaning = "संवैधानिक उपचारों का अधिकार",
                englishMeaning = "Right to Constitutional Remedies",
                intervalStage = 0,
                nextReviewIso = today,
            )
        )
        val expectedStages = listOf(1, 2, 3, 4, 4)
        for (expected in expectedStages) {
            repo.reviewVocab(vocabId, remembered = true)
            val entry = repo.state.value.vocabEntries.first { it.id == vocabId }
            assertEquals("SRS stage progression mismatch", expected, entry.intervalStage)
        }
        assertEquals(listOf(1, 3, 7, 15, 30), CglVocabEntry.INTERVAL_DAYS)

        // 5. CSV mock import parses accurately
        val csvRes = repo.importMockFromRawText("NTPC CBT-1 Test,2026-12-27,100,78.5,82,11,7,88")
        assertTrue("CSV import should succeed: ${csvRes.exceptionOrNull()}", csvRes.isSuccess)
        val imported = csvRes.getOrThrow()
        assertEquals("NTPC CBT-1 Test", imported.title)
        assertEquals(82, imported.correct)
        assertEquals(11, imported.incorrect)

        // 6. Theme Studio settings (10 themes + Dark/Light + custom accent) persist across JSON export/import
        assertEquals(10, CglThemePresets.size)
        val targetSettings = repo.state.value.settings.copy(
            themePresetId = "forest_scholar",
            isDarkTheme = false,
            customAccentHex = 0xFFEC4899,
        )
        repo.updateSettings(targetSettings)
        val exportedJson = repo.exportBackupJson()

        // Mutate away then restore backup
        repo.updateSettings(targetSettings.copy(themePresetId = "dark_academia", isDarkTheme = true, customAccentHex = 0L))
        val restoreRes = repo.importBackupJson(exportedJson)
        assertTrue("Backup JSON restore should succeed: ${restoreRes.exceptionOrNull()}", restoreRes.isSuccess)

        val restored = repo.state.value.settings
        assertEquals("forest_scholar", restored.themePresetId)
        assertFalse(restored.isDarkTheme)
        assertEquals(0xFFEC4899L, restored.customAccentHex)

        val forestLight = resolveCglPalette("forest_scholar", darkTheme = false, customAccentHex = 0xFFEC4899L)
        val defaultDark = resolveCglPalette("dark_academia", darkTheme = true, customAccentHex = 0L)
        assertNotEquals("Different themes must resolve distinct backgrounds", forestLight.bg, defaultDark.bg)
        assertNotEquals("Custom accent must override default accent", forestLight.primary, defaultDark.primary)

        // Clean up temporary test records
        repo.deleteTask(taskId)
        repo.deleteTask(pastTaskId)
        repo.deleteVocab(vocabId)
        repo.deleteMockAnalysis(imported.id)
    }
}
