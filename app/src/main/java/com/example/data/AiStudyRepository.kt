package com.example.data

import com.example.platform.LocalOfflineAiService

enum class AiStudyMode(val label: String) {
    MATH_SOLVER("Math Solver"),
    NOTE_SUMMARIZER("Note Summarizer"),
    FLASHCARDS("Flashcards"),
}

data class AiStudyResponse(
    val mode: AiStudyMode,
    val headline: String,
    val body: String,
    val isSamplePlaceholder: Boolean,
    val firebaseNotice: String,
)

interface AiStudyRepository {
    val isLiveFirebaseConnected: Boolean
    val noticeText: String
    suspend fun solveMath(prompt: String): AiStudyResponse
    suspend fun summarizeNotes(notesText: String): AiStudyResponse
    suspend fun generateFlashcards(topicOrNotes: String): AiStudyResponse
}

/**
 * Placeholder implementation used when Firebase AI Logic setup was declined.
 * Clearly labels every output as a sample response and never calls remote LLM endpoints.
 */
class PlaceholderAiStudyRepository : AiStudyRepository {
    override val isLiveFirebaseConnected: Boolean = false
    override val noticeText: String =
        "Sample Mode: Cloud Gemini AI & Firestore Sync require Firebase setup (currently declined). Responses below are sample placeholders."

    override suspend fun solveMath(prompt: String): AiStudyResponse {
        val clean = prompt.trim().ifEmpty { "2x + 6 = 14" }
        val localCalc = LocalOfflineAiService.solveMathExpression(clean)
        val body = if (localCalc != null) {
            "Sample Breakdown:\n• Input: $clean\n• Calculated value: $localCalc\n• Full step-by-step AI explanations will appear here once Firebase AI Logic is enabled."
        } else {
            "Sample Solution (Example for \"$clean\"):\n• Step 1: Isolate the variable term\n• Step 2: Simplify both sides\n• Sample Answer: x = 4\n\nConnect Firebase in AI Studio to solve arbitrary handwritten equations with Gemini."
        }
        return AiStudyResponse(
            mode = AiStudyMode.MATH_SOLVER,
            headline = "Sample Math Solver Output",
            body = body,
            isSamplePlaceholder = true,
            firebaseNotice = noticeText
        )
    }

    override suspend fun summarizeNotes(notesText: String): AiStudyResponse {
        val clean = notesText.trim().ifEmpty { "Cell respiration & ATP cycle notes" }
        val preview = clean.take(80)
        return AiStudyResponse(
            mode = AiStudyMode.NOTE_SUMMARIZER,
            headline = "Sample Study Summary",
            body = "Sample Summary for \"$preview\":\n• Key Concept 1: Core definitions & formulas grouped for revision\n• Key Concept 2: High-priority exam takeaways extracted\n• Action Item: Review highlighted diagrams before test\n\nEnable Firebase to generate live Gemini summaries from your notes and slides.",
            isSamplePlaceholder = true,
            firebaseNotice = noticeText
        )
    }

    override suspend fun generateFlashcards(topicOrNotes: String): AiStudyResponse {
        val clean = topicOrNotes.trim().ifEmpty { "Physics Motion Laws" }
        return AiStudyResponse(
            mode = AiStudyMode.FLASHCARDS,
            headline = "Sample Study Flashcards",
            body = "Sample Flashcards ($clean):\n\nQ1: What is the core principle covered in \"$clean\"?\nA1: Sample card answer — enable Firebase to auto-generate flashcards from your ink & PDFs.\n\nQ2: Which formula or rule should you memorize first?\nA2: Sample revision prompt — verify definitions and solve 2 practice problems.",
            isSamplePlaceholder = true,
            firebaseNotice = noticeText
        )
    }
}

sealed interface CloudBackupStatus {
    data class NotConfigured(val message: String) : CloudBackupStatus
    data class Connected(val accountLabel: String) : CloudBackupStatus
}

interface CloudBackupGateway {
    val isConfigured: Boolean
    fun status(): CloudBackupStatus
}

object UnconfiguredCloudBackupGateway : CloudBackupGateway {
    override val isConfigured: Boolean = false

    override fun status(): CloudBackupStatus = CloudBackupStatus.NotConfigured(
        "Cloud Sync is disabled because Firebase setup was declined. Your drawings, notebooks & captures stay safely backed up locally via Export / Restore JSON."
    )
}
