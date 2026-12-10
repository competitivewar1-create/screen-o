package com.example.data

import android.graphics.Bitmap
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout

enum class AiStudyMode(val label: String) {
    MATH_SOLVER("Math Solver"),
    NOTE_SUMMARIZER("Note Summarizer"),
    FLASHCARDS("Flashcards"),
}

sealed interface AiStreamChunk {
    data class Partial(val text: String, val modelName: String) : AiStreamChunk
    data class Completed(val text: String, val modelName: String) : AiStreamChunk
}

object AiStudyPromptBuilder {
    fun buildHeadline(mode: AiStudyMode): String = when (mode) {
        AiStudyMode.MATH_SOLVER -> "Gemini Math Solution"
        AiStudyMode.NOTE_SUMMARIZER -> "Gemini Study Summary"
        AiStudyMode.FLASHCARDS -> "Gemini Study Flashcards"
    }

    fun buildInstructionText(mode: AiStudyMode, rawInput: String, hasImage: Boolean): String {
        val cleaned = rawInput.trim()
        return when (mode) {
            AiStudyMode.MATH_SOLVER -> buildString {
                append("Solve the math problem clearly with step-by-step reasoning and highlight the final answer.")
                if (hasImage) append(" Read any handwritten or printed equations from the attached image carefully.")
                if (cleaned.isNotEmpty()) append("\n\nProblem / Question:\n$cleaned")
            }
            AiStudyMode.NOTE_SUMMARIZER -> buildString {
                append("Summarize these study notes into crisp, exam-ready bullet points: 1) Core Concepts, 2) Key Formulas/Definitions, 3) Quick Revision Takeaways.")
                if (hasImage) append(" Also transcribe and incorporate key details from the attached study image.")
                if (cleaned.isNotEmpty()) append("\n\nNotes:\n$cleaned")
            }
            AiStudyMode.FLASHCARDS -> buildString {
                append("Generate 5 concise Q&A study flashcards tailored for quick recall. Format each clearly as Q1/A1, Q2/A2, etc.")
                if (hasImage) append(" Base flashcards on both the attached image and the topic/notes below.")
                if (cleaned.isNotEmpty()) append("\n\nTopic / Notes:\n$cleaned")
            }
        }
    }
}

class FirebaseAiStudyRepository {
    companion object {
        private const val TAG = "FirebaseAiStudyRepo"
        const val PRIMARY_MODEL_NAME = "gemini-4-hydrogen"
        const val FALLBACK_MODEL_NAME = "gemini-3.5-flash-lite"
        private const val PRIMARY_TIMEOUT_MS = 25_000L
        private const val FALLBACK_TIMEOUT_MS = 35_000L

        private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
        private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
        private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
            "unavailable",
            "overloaded",
            "high demand",
            "resource exhausted",
            "resource_exhausted",
            "quota",
            "rate limit",
            "too many requests",
            "deadline exceeded",
        )
    }

    private val sharedSystemInstruction by lazy {
        content {
            text("You are ScreenInk's concise, accurate study assistant for students and teachers. Keep explanations clear, well-structured, and easy to read on mobile.")
        }
    }

    private fun createModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = sharedSystemInstruction
        )

    private val primaryModel by lazy {
        // gemini-4-hydrogen supports LOW/MEDIUM/HIGH (MINIMAL returns HTTP 400).
        createModel(modelName = PRIMARY_MODEL_NAME, level = ThinkingLevel.LOW)
    }

    private val fallbackModel by lazy {
        createModel(modelName = FALLBACK_MODEL_NAME, level = ThinkingLevel.MINIMAL)
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private fun buildContent(mode: AiStudyMode, input: String, image: Bitmap?): Content {
        val promptText = AiStudyPromptBuilder.buildInstructionText(mode, input, hasImage = image != null)
        return content {
            if (image != null) {
                image(image)
            }
            text(promptText)
        }
    }

    fun streamStudyHelp(
        mode: AiStudyMode,
        input: String,
        attachedImage: Bitmap? = null,
    ): Flow<AiStreamChunk> = flow {
        require(input.isNotBlank() || attachedImage != null) {
            "Enter a question/notes or attach a screenshot first."
        }
        check(runCatching { FirebaseApp.getInstance() }.isSuccess) {
            "Firebase is not configured in this APK build (google-services.json was missing when built). Export the APK from AI Studio or add GOOGLE_SERVICES_JSON in GitHub Actions secrets."
        }
        val requestContent = buildContent(mode, input, attachedImage)

        suspend fun runStream(model: GenerativeModel, modelName: String): String {
            val accumulated = StringBuilder()
            model.generateContentStream(requestContent).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    accumulated.append(delta)
                    emit(AiStreamChunk.Partial(accumulated.toString(), modelName))
                }
            }
            return accumulated.toString()
        }

        var usedModel = PRIMARY_MODEL_NAME
        val finalText = try {
            withTimeout(PRIMARY_TIMEOUT_MS) {
                runStream(primaryModel, PRIMARY_MODEL_NAME)
            }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model ($PRIMARY_MODEL_NAME) timed out after ${PRIMARY_TIMEOUT_MS}ms; failing over to $FALLBACK_MODEL_NAME", e)
            usedModel = FALLBACK_MODEL_NAME
            withTimeout(FALLBACK_TIMEOUT_MS) {
                runStream(fallbackModel, FALLBACK_MODEL_NAME)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model ($PRIMARY_MODEL_NAME) hit transient error; failing over to $FALLBACK_MODEL_NAME", e)
            usedModel = FALLBACK_MODEL_NAME
            withTimeout(FALLBACK_TIMEOUT_MS) {
                runStream(fallbackModel, FALLBACK_MODEL_NAME)
            }
        }

        if (finalText.isBlank()) {
            throw IllegalStateException("Gemini returned an empty response. Please refine your prompt and try again.")
        }
        emit(AiStreamChunk.Completed(finalText, usedModel))
    }
}
