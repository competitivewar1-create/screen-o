package com.example.ai

import android.content.Context
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject

private const val TAG = "SscGeminiCoach"
private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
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

sealed interface AiCoachUiState {
    data object Idle : AiCoachUiState
    data object Loading : AiCoachUiState
    data class Streaming(val text: String) : AiCoachUiState
    data class CoachReady(val report: SscCoachReport) : AiCoachUiState
    data class LineFactsReady(val pack: ChapterLineFactsPack) : AiCoachUiState
    data class TextReady(val title: String, val answerText: String) : AiCoachUiState
    data class HtmlEditApplied(
        val summary: String,
        val appliedOpsCount: Int,
        val failedTargets: List<String> = emptyList(),
    ) : AiCoachUiState
    data class Error(val message: String) : AiCoachUiState
}

data class SscCoachReport(
    val readinessLabel: String,
    val coachSummary: String,
    val weakFocus: String,
    val easyWins: String,
    val recommendedAction: String,
    val suggestedSubjectIndex: Int,
    val suggestedMode: String,
    val actionSteps: List<String>,
    val rawJson: String,
)

data class GeneratedLineMcq(
    val prompt: String,
    val options: List<String>,
    val explanation: String,
)

data class ChapterLineFactsPack(
    val subjectName: String,
    val chapterName: String,
    val lineFacts: List<String>,
    val mcqs: List<GeneratedLineMcq>,
    val rawJson: String,
)

data class SscLocalAttemptSummary(
    val hasQuizData: Boolean = false,
    val attemptsCount: Int = 0,
    val correctCount: Int = 0,
    val wrongCount: Int = 0,
    val accuracyPercent: Int = 0,
    val weakCount: Int = 0,
    val masteredCount: Int = 0,
    val readCount: Int = 0,
    val bookmarkCount: Int = 0,
    val activeDay: Int = 1,
)

object SscStudyTelemetryParser {
    fun summarizeLocalStorage(localStorageJson: String): SscLocalAttemptSummary {
        if (localStorageJson.isBlank() || localStorageJson == "{}") {
            return SscLocalAttemptSummary()
        }
        return runCatching {
            val root = JSONObject(localStorageJson)
            val attObj = parseInnerObject(root.opt("p1_att"))
            val memObj = parseInnerObject(root.opt("p1_mem"))
            val boxObj = parseInnerObject(root.opt("r_box"))
            val readObj = parseInnerObject(root.opt("r_read"))
            val bmObj = parseInnerObject(root.opt("r_bm"))
            val activeDay = root.optString("ssc_plan_day", "1").toIntOrNull()?.coerceIn(1, 7) ?: 1

            var attempts = 0
            var correct = 0
            var wrong = 0
            attObj?.keys()?.forEach { k ->
                val item = attObj.optJSONObject(k)
                if (item != null) {
                    val a = item.optInt("a", 0)
                    val c = item.optInt("c", 0)
                    attempts += a
                    correct += c
                    wrong += (a - c).coerceAtLeast(0)
                }
            }

            val weakIds = HashSet<String>()
            val masteredIds = HashSet<String>()
            memObj?.keys()?.forEach { k ->
                val box = memObj.optJSONObject(k)?.optInt("b", 0) ?: 0
                if (box >= 3) masteredIds.add(k) else weakIds.add(k)
            }
            boxObj?.keys()?.forEach { k ->
                val box = boxObj.optJSONObject(k)?.optInt("b", 0) ?: 0
                if (box >= 3) masteredIds.add(k)
                if (box == 0) weakIds.add(k)
            }
            weakIds.removeAll(masteredIds)

            val readCount = readObj?.length() ?: 0
            val bmCount = bmObj?.length() ?: 0
            val acc = if (attempts > 0) ((correct * 100f) / attempts).toInt().coerceIn(0, 100) else 0
            SscLocalAttemptSummary(
                hasQuizData = attempts > 0 || readCount > 0 || bmCount > 0 || masteredIds.isNotEmpty(),
                attemptsCount = attempts,
                correctCount = correct,
                wrongCount = wrong,
                accuracyPercent = acc,
                weakCount = weakIds.size,
                masteredCount = masteredIds.size,
                readCount = readCount,
                bookmarkCount = bmCount,
                activeDay = activeDay
            )
        }.getOrDefault(SscLocalAttemptSummary())
    }

    private fun parseInnerObject(raw: Any?): JSONObject? = when (raw) {
        is JSONObject -> raw
        is String -> if (raw.isBlank()) null else runCatching { JSONObject(raw) }.getOrNull()
        else -> null
    }
}

class SscGeminiCoachService(
    private val appContext: Context? = null,
) {

    private fun ensureFirebaseReady() {
        val ctx = appContext ?: return
        if (FirebaseApp.getApps(ctx).isEmpty()) {
            configureAppCheck(ctx, null)
        }
        if (FirebaseApp.getApps(ctx).isEmpty()) {
            val appIdRes = ctx.resources.getIdentifier("google_app_id", "string", ctx.packageName)
            val hasGoogleAppId = appIdRes != 0 && runCatching { ctx.getString(appIdRes).isNotBlank() }.getOrDefault(false)
            if (!hasGoogleAppId) {
                throw IllegalStateException(
                    "Firebase config (google-services.json) missing in this APK build. Install the latest AI Studio APK, or add app/google-services.json / GOOGLE_SERVICES_JSON secret in GitHub."
                )
            }
            throw IllegalStateException(
                "FirebaseApp could not initialize in this process. Please restart or reinstall the app."
            )
        }
    }

    private fun enrichAppCheckError(e: Exception): Exception {
        val ctx = appContext ?: return e
        val msg = e.message.orEmpty()
        val lower = msg.lowercase()
        if ("app check" !in lower && "403" !in lower && "attestation" !in lower) {
            return e
        }
        val status = getAppCheckStatus(ctx)
        val hint = when {
            !status.hasRecaptchaKey && !status.useDeviceDebugToken ->
                "APK lacks recaptcha_site_key. Open Settings -> Gemini AI App Check, enable Device Debug Token, and register the copied token in Firebase Console (${status.projectId})."
            status.useDeviceDebugToken ->
                "Device Debug Token (${status.deviceDebugToken}) must be added in Firebase Console (${status.projectId}) -> App Check -> Apps -> Manage debug tokens."
            else ->
                "Mode: ${status.providerLabel}. Sideloaded/debug APK reCAPTCHA can be rejected on some devices — open the AI Sparkle sheet or Settings -> Gemini AI App Check to switch to Device Debug Token and register it in Firebase (${status.projectId})."
        }
        return IllegalStateException("$msg\n\n[$hint]", e)
    }

    private val coachSchema = Schema.obj(
        properties = mapOf(
            "readinessLabel" to Schema.string(description = "Short Hindi/Hinglish readiness badge, e.g., मजबूत, मध्यम, या सुधार जरूरी"),
            "coachSummary" to Schema.string(description = "2-3 sentence Hindi/Hinglish analysis of user attempts, accuracy, easy vs weak pattern"),
            "weakFocus" to Schema.string(description = "Specific weak subjects/chapters and why to prioritize them now"),
            "easyWins" to Schema.string(description = "Easy or high-accuracy subjects/chapters to revise fast for confidence & bonus marks"),
            "recommendedAction" to Schema.string(description = "Clear 1-line next action label for the student"),
            "suggestedSubjectIndex" to Schema.integer(description = "0=Polity, 1=Science, 2=Geography, 3=History, 4=Static GK, 5=Environment, 6=Economy"),
            "suggestedMode" to Schema.enumeration(
                values = listOf("weak_quiz", "read_facts", "recall", "easy_boost"),
                description = "Best study mode next"
            ),
            "actionSteps" to Schema.array(
                items = Schema.string(),
                description = "3 to 4 crisp actionable bullet steps in Hindi/Hinglish"
            )
        )
    )

    private val lineFactsSchema = Schema.obj(
        properties = mapOf(
            "lineFacts" to Schema.array(
                items = Schema.string(),
                description = "8 to 12 crisp textbook one-liner facts in simple Hindi covering missed exam lines"
            ),
            "mcqs" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "prompt" to Schema.string(description = "SSC-style question in Hindi"),
                        "options" to Schema.array(
                            items = Schema.string(),
                            description = "Exactly 4 options where index 0 MUST be the correct answer"
                        ),
                        "explanation" to Schema.string(description = "Short 1-2 line Hindi explanation")
                    )
                ),
                description = "4 to 5 brand-new MCQs based on those line-by-line facts"
            )
        )
    )

    private val studyInstruction = content {
        text(
            "You are an expert SSC (CGL/CHSL/MTS/GD/GS) exam coach in India. " +
                "Write concise, motivating, crystal-clear Hindi (or simple Hinglish where helpful) answers tailored to Indian competitive exam aspirants. " +
                "Be accurate with dates, articles, amendments, scientific names, and static GK facts."
        )
    }

    private fun coachConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = coachSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig { thinkingLevel = level }
    }

    private fun lineFactsConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = lineFactsSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig { thinkingLevel = level }
    }

    private val htmlEditSchema = Schema.obj(
        properties = mapOf(
            "summary" to Schema.string(
                description = "Concise Hindi/Hinglish/English summary of the exact changes made to the HTML"
            ),
            "mode" to Schema.enumeration(
                values = listOf("patch_ops", "full_rewrite"),
                description = "Use patch_ops for surgical edits or large HTML files; full_rewrite only for small HTML (<20KB) needing complete redesign"
            ),
            "fullHtml" to Schema.string(
                description = "Complete <!DOCTYPE html>...</html> source ONLY when mode is full_rewrite; empty string when mode is patch_ops"
            ),
            "operations" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "type" to Schema.enumeration(
                            values = listOf(
                                "inject_style",
                                "inject_script",
                                "prepend_body",
                                "append_body",
                                "replace_exact",
                                "insert_before",
                                "insert_after",
                                "delete_exact"
                            ),
                            description = "Operation type"
                        ),
                        "idHint" to Schema.string(
                            description = "Stable kebab-case id for inject_style/inject_script (e.g. 'gemini-timer-css', 'gemini-timer-js') so follow-up edits update cleanly"
                        ),
                        "target" to Schema.string(
                            description = "Exact verbatim HTML/CSS/JS snippet from the source for replace_exact/insert_before/insert_after/delete_exact; empty for inject_* / prepend_body / append_body"
                        ),
                        "content" to Schema.string(
                            description = "Raw CSS (no <style> wrapper) for inject_style, raw JS (no <script> wrapper) for inject_script, or HTML/code replacement"
                        )
                    )
                ),
                description = "Ordered list of patch operations to apply sequentially"
            )
        ),
        optionalProperties = listOf("fullHtml", "operations")
    )

    private val newHtmlAppSchema = Schema.obj(
        properties = mapOf(
            "title" to Schema.string(description = "Short descriptive title for the HTML app"),
            "html" to Schema.string(description = "Complete self-contained single-file <!DOCTYPE html>...</html> with responsive CSS and vanilla JS")
        )
    )

    private val architectInstruction = content {
        text(
            "You are an elite Frontend & WebApp Architect embedded inside Atelier Android HTML Studio. " +
                "You can make ANY change to ANY HTML file: UI/UX redesigns, responsive mobile/tablet CSS, dark/neon themes, " +
                "new interactive widgets (timers, calculators, filters, progress dashboards, TTS, charts, keyboard/stylus shortcuts), " +
                "adding new quiz questions/flashcards/content, fixing JS runtime bugs, translations, or full rewrites.\n" +
                "RULES:\n" +
                "1. When source starts with LARGE_HTML_PATCH_MODE, NEVER choose mode='full_rewrite'; always use mode='patch_ops'.\n" +
                "2. Prefer inject_style (raw CSS, NO <style> tags) + inject_script (raw JS, NO <script> tags) + prepend_body/append_body whenever adding new styling, UI widgets, overrides, or features — these never fail target matching!\n" +
                "3. Give every inject_style / inject_script a clear idHint (e.g. 'gemini-pomodoro-css', 'gemini-pomodoro-js') and clean up/reuse IDs cleanly so follow-up edits replace the block in place.\n" +
                "4. When modifying existing markup/JS directly, use replace_exact/insert_before/insert_after with exact verbatim target snippets from the provided source (NEVER guess compacted lines).\n" +
                "5. Keep HTML valid, mobile-friendly, and non-destructive to existing localStorage keys and window.AtelierBridge."
        )
    }

    private fun htmlEditConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = htmlEditSchema
        maxOutputTokens = 8192
        thinkingConfig = thinkingConfig { thinkingLevel = level }
    }

    private fun newHtmlAppConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = newHtmlAppSchema
        maxOutputTokens = 8192
        thinkingConfig = thinkingConfig { thinkingLevel = level }
    }

    private fun chatConfig(level: ThinkingLevel) = generationConfig {
        maxOutputTokens = 2048
        thinkingConfig = thinkingConfig { thinkingLevel = level }
    }

    private val primaryHtmlEditModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL,
            generationConfig = htmlEditConfig(ThinkingLevel.LOW),
            systemInstruction = architectInstruction
        )
    }

    private val fallbackHtmlEditModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL,
            generationConfig = htmlEditConfig(ThinkingLevel.MINIMAL),
            systemInstruction = architectInstruction
        )
    }

    private val primaryNewHtmlModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL,
            generationConfig = newHtmlAppConfig(ThinkingLevel.LOW),
            systemInstruction = architectInstruction
        )
    }

    private val fallbackNewHtmlModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL,
            generationConfig = newHtmlAppConfig(ThinkingLevel.MINIMAL),
            systemInstruction = architectInstruction
        )
    }

    private val primaryCoachModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL,
            generationConfig = coachConfig(ThinkingLevel.LOW),
            systemInstruction = studyInstruction
        )
    }

    private val fallbackCoachModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL,
            generationConfig = coachConfig(ThinkingLevel.MINIMAL),
            systemInstruction = studyInstruction
        )
    }

    private val primaryFactsModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL,
            generationConfig = lineFactsConfig(ThinkingLevel.LOW),
            systemInstruction = studyInstruction
        )
    }

    private val fallbackFactsModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL,
            generationConfig = lineFactsConfig(ThinkingLevel.MINIMAL),
            systemInstruction = studyInstruction
        )
    }

    private val primaryTextModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL,
            generationConfig = chatConfig(ThinkingLevel.LOW),
            systemInstruction = studyInstruction
        )
    }

    private val fallbackTextModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL,
            generationConfig = chatConfig(ThinkingLevel.MINIMAL),
            systemInstruction = studyInstruction
        )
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

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T,
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model ($PRIMARY_MODEL) timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw enrichAppCheckError(e)
            }
            Log.w(TAG, "Primary model hit transient error; falling back to $FALLBACK_MODEL", e)
        }
        return try {
            withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
        } catch (e: TimeoutCancellationException) {
            throw e
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            throw enrichAppCheckError(e)
        }
    }

    suspend fun analyzeAttemptStats(statsJson: String): SscCoachReport {
        ensureFirebaseReady()
        val prompt = buildString {
            appendLine("Analyze this student's SSC Quiz & Reading telemetry JSON and give smart Weak vs Easy topic advice.")
            appendLine("Subjects index mapping: 0=Polity, 1=Science, 2=Geography, 3=History, 4=Static GK, 5=Environment, 6=Economy.")
            appendLine("Identify where accuracy is weak (needs weak_quiz/read_facts) vs where chapters are easy/strong (quick confidence boost).")
            appendLine("Telemetry JSON:")
            appendLine(statsJson.take(6000))
        }

        val jsonText = runWithFallback(primaryCoachModel, fallbackCoachModel) { model ->
            val buf = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buf.append(chunk.text.orEmpty())
            }
            buf.toString()
        }
        if (jsonText.isBlank()) {
            throw IllegalStateException("Gemini returned an empty study analysis.")
        }

        val obj = JSONObject(jsonText)
        val stepsArr = obj.optJSONArray("actionSteps") ?: JSONArray()
        val steps = (0 until stepsArr.length()).mapNotNull { idx ->
            stepsArr.optString(idx).trim().takeIf { it.isNotEmpty() }
        }
        return SscCoachReport(
            readinessLabel = obj.optString("readinessLabel", "तैयारी रिपोर्ट"),
            coachSummary = obj.optString("coachSummary", ""),
            weakFocus = obj.optString("weakFocus", ""),
            easyWins = obj.optString("easyWins", ""),
            recommendedAction = obj.optString("recommendedAction", "कमज़ोर सवालों का अभ्यास करें"),
            suggestedSubjectIndex = obj.optInt("suggestedSubjectIndex", 0).coerceIn(0, 6),
            suggestedMode = obj.optString("suggestedMode", "weak_quiz"),
            actionSteps = steps,
            rawJson = jsonText
        )
    }

    suspend fun generateChapterLineFactsAndQuiz(
        subjectName: String,
        chapterName: String,
        existingFacts: List<String> = emptyList(),
        weakSampleQuestions: List<String> = emptyList(),
    ): ChapterLineFactsPack {
        ensureFirebaseReady()
        val prompt = buildString {
            appendLine("Generate extra SSC GS Line-by-Line Revision Facts and MCQs for:")
            appendLine("Subject: $subjectName")
            appendLine("Chapter: $chapterName")
            appendLine("Focus especially on textbook lines (NCERT/Lucent/PYQ traps) commonly missed by MCQ banks.")
            if (existingFacts.isNotEmpty()) {
                appendLine("Already covered summary facts (do NOT repeat verbatim, add deeper missing line-by-line details):")
                existingFacts.take(10).forEach { appendLine("- $it") }
            }
            if (weakSampleQuestions.isNotEmpty()) {
                appendLine("Recent questions the student found tricky in this area:")
                weakSampleQuestions.take(6).forEach { appendLine("- $it") }
            }
            appendLine("IMPORTANT: In every MCQ's options array (length 4), options[0] MUST be the correct answer, and options[1..3] distractors (the quiz UI shuffles options automatically).")
        }

        val jsonText = runWithFallback(primaryFactsModel, fallbackFactsModel) { model ->
            val buf = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buf.append(chunk.text.orEmpty())
            }
            buf.toString()
        }
        if (jsonText.isBlank()) {
            throw IllegalStateException("Gemini returned empty chapter facts.")
        }

        val obj = JSONObject(jsonText)
        val factsArr = obj.optJSONArray("lineFacts") ?: JSONArray()
        val lineFacts = (0 until factsArr.length()).mapNotNull { idx ->
            factsArr.optString(idx).trim().takeIf { it.isNotEmpty() }
        }
        val mcqsArr = obj.optJSONArray("mcqs") ?: JSONArray()
        val mcqs = (0 until mcqsArr.length()).mapNotNull { idx ->
            val item = mcqsArr.optJSONObject(idx) ?: return@mapNotNull null
            val qPrompt = item.optString("prompt").trim()
            val optsArr = item.optJSONArray("options") ?: return@mapNotNull null
            val opts = (0 until optsArr.length()).mapNotNull { oIdx ->
                optsArr.optString(oIdx).trim().takeIf { it.isNotEmpty() }
            }.distinct()
            if (qPrompt.isBlank() || opts.size < 2) return@mapNotNull null
            val paddedOpts = if (opts.size >= 4) opts.take(4) else opts
            GeneratedLineMcq(
                prompt = qPrompt,
                options = paddedOpts,
                explanation = item.optString("explanation").trim()
            )
        }

        // Normalize clean JSON matching our HTML consumer schema
        val normalizedJson = JSONObject().apply {
            put("subjectName", subjectName)
            put("chapterName", chapterName)
            put("lineFacts", JSONArray(lineFacts))
            put(
                "mcqs",
                JSONArray().apply {
                    mcqs.forEach { m ->
                        put(
                            JSONObject().apply {
                                put("p", m.prompt)
                                put("o", JSONArray(m.options))
                                put("e", m.explanation)
                            }
                        )
                    }
                }
            )
        }.toString()

        return ChapterLineFactsPack(
            subjectName = subjectName,
            chapterName = chapterName,
            lineFacts = lineFacts,
            mcqs = mcqs,
            rawJson = normalizedJson
        )
    }

    suspend fun streamStudyHelp(
        userPrompt: String,
        telemetryContext: String,
        onChunk: (String) -> Unit,
    ): String {
        ensureFirebaseReady()
        val fullPrompt = buildString {
            appendLine("Student's current SSC preparation context:")
            appendLine(telemetryContext.take(3000))
            appendLine()
            appendLine("Student question / request:")
            appendLine(userPrompt.trim())
            appendLine()
            appendLine("Reply clearly in Hindi/Hinglish with bullet points or memory tricks where helpful.")
        }

        val finalText = runWithFallback(primaryTextModel, fallbackTextModel) { model ->
            val buf = StringBuilder()
            model.generateContentStream(fullPrompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buf.append(delta)
                    onChunk(buf.toString())
                }
            }
            buf.toString()
        }
        if (finalText.isBlank()) {
            throw IllegalStateException("Gemini returned an empty explanation.")
        }
        return finalText
    }

    data class HtmlArchitectOutcome(
        val summary: String,
        val patchResult: HtmlPatchResult,
    )

    suspend fun editHtmlWithArchitect(
        documentTitle: String,
        currentHtml: String,
        userInstruction: String,
        recentTurns: List<HtmlEditTurn> = emptyList(),
        consoleErrors: List<String> = emptyList(),
    ): HtmlArchitectOutcome {
        ensureFirebaseReady()
        val contextSource = HtmlAiEditEngine.buildHtmlContextForAi(
            rawHtml = currentHtml,
            userPrompt = userInstruction,
            consoleErrors = consoleErrors
        )

        val basePrompt = buildString {
            appendLine("Document Title: $documentTitle")
            if (recentTurns.isNotEmpty()) {
                appendLine("Previous AI Edit Turns (for multi-turn continuity):")
                recentTurns.takeLast(4).forEachIndexed { idx, t ->
                    appendLine("  Turn ${idx + 1} User: ${t.userPrompt}")
                    appendLine("  Turn ${idx + 1} Applied: ${t.assistantSummary}")
                }
                appendLine()
            }
            appendLine("User Request (fulfill completely and safely):")
            appendLine(userInstruction.trim())
            appendLine()
            appendLine("HTML Source Context:")
            appendLine(contextSource)
        }

        val planJson = runWithFallback(primaryHtmlEditModel, fallbackHtmlEditModel) { model ->
            val buf = StringBuilder()
            model.generateContentStream(basePrompt).collect { chunk ->
                buf.append(chunk.text.orEmpty())
            }
            buf.toString()
        }
        if (planJson.isBlank()) {
            throw IllegalStateException("Gemini returned an empty HTML edit plan.")
        }

        var plan = HtmlAiEditEngine.parseEditPlan(planJson)
        var result = HtmlAiEditEngine.applyEditPlan(currentHtml, plan)

        // Self-healing retry if exact target snippets didn't match
        if (result.appliedCount == 0 && result.failedTargets.isNotEmpty()) {
            val repairPrompt = buildString {
                appendLine("Your previous patch operations failed to match exact targets in '$documentTitle':")
                result.failedTargets.take(4).forEach { appendLine("  UNMATCHED TARGET: $it") }
                appendLine()
                appendLine("Original User Request: ${userInstruction.trim()}")
                appendLine("Fix this using inject_style, inject_script, prepend_body, append_body, or exact verbatim target snippets from the HTML Context below.")
                appendLine()
                appendLine(contextSource)
            }
            val repairJson = runWithFallback(primaryHtmlEditModel, fallbackHtmlEditModel) { model ->
                val buf = StringBuilder()
                model.generateContentStream(repairPrompt).collect { chunk ->
                    buf.append(chunk.text.orEmpty())
                }
                buf.toString()
            }
            if (repairJson.isNotBlank()) {
                plan = HtmlAiEditEngine.parseEditPlan(repairJson)
                result = HtmlAiEditEngine.applyEditPlan(currentHtml, plan)
            }
        }

        if (result.appliedCount == 0) {
            throw IllegalStateException(
                "Could not apply HTML patch cleanly (${result.failedTargets.firstOrNull() ?: "no operations returned"}). Try rephrasing slightly."
            )
        }
        return HtmlArchitectOutcome(summary = plan.summary, patchResult = result)
    }

    suspend fun generateNewHtmlApp(
        titleHint: String,
        userPrompt: String,
    ): Pair<String, String> {
        ensureFirebaseReady()
        val prompt = buildString {
            appendLine("Create a complete, polished, self-contained single-file HTML5 web app.")
            if (titleHint.isNotBlank()) {
                appendLine("Suggested Title: ${titleHint.trim()}")
            }
            appendLine("Requirements: Responsive mobile/tablet layout, clean CSS, persistent localStorage where appropriate, zero external CDN dependencies that break offline, and smooth interactive UI.")
            appendLine("App Specification:")
            appendLine(userPrompt.trim())
        }
        val jsonText = runWithFallback(primaryNewHtmlModel, fallbackNewHtmlModel) { model ->
            val buf = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buf.append(chunk.text.orEmpty())
            }
            buf.toString()
        }
        if (jsonText.isBlank()) {
            throw IllegalStateException("Gemini returned an empty HTML app.")
        }
        val obj = JSONObject(jsonText)
        val outTitle = obj.optString("title", titleHint.ifBlank { "AI HTML App" }).trim().ifBlank { "AI HTML App" }
        val outHtml = obj.optString("html", "").trim()
        if (outHtml.length < 30) {
            throw IllegalStateException("Gemini returned incomplete HTML.")
        }
        return outTitle to outHtml
    }
}
