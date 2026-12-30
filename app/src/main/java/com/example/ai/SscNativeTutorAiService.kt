package com.example.ai

import android.content.Context
import android.graphics.Bitmap
import android.util.Log
import com.example.data.ssc.AiChatMessage
import com.example.data.ssc.AiChapterPack
import com.example.data.ssc.AiCustomTest
import com.example.data.ssc.AiExplainCard
import com.example.data.ssc.AiGeneratedMcq
import com.example.data.ssc.AiMindMapBranch
import com.example.data.ssc.AiMindMapSubNode
import com.example.data.ssc.AiMindMapTree
import com.example.data.ssc.AiOptionBreakdown
import com.example.data.ssc.AiPlanBlock
import com.example.data.ssc.AiTutorPlan
import com.example.data.ssc.AuditedQuestionResult
import com.example.data.ssc.Diag100PriorityItem
import com.example.data.ssc.Diag100Report
import com.example.data.ssc.Diag100Rx
import com.example.data.ssc.Diag100WeekDay
import com.example.data.ssc.SscEnglishEntry
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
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
import java.util.UUID

private const val TAG = "SscNativeTutorAi"
private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_PHRASES = listOf(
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

/**
 * Pure Native Kotlin Firebase AI Logic service powering the SSC + Computer Study Hub
 * without any WebView or HTML dependency.
 */
class SscNativeTutorAiService(
    private val appContext: Context,
) {

    private val studySystemInstruction = content {
        text(
            "You are an expert RRB NTPC (CBT-1 & CBT-2, 2025–2026 pattern) + SSC (CGL/CHSL/MTS) GK, Current Affairs 2026 & Computer Awareness personal tutor in India. " +
                "Focus on modern exam trends: Statement I & II questions, Assertion–Reason (कथन–कारण), exception traps ('कौन-सा नहीं है?'), chronological ordering, match-the-following, close distractors, and 1/3rd negative marking risk control. " +
                "Reply in crisp, accurate, bilingual-friendly simple Hindi/English (Hindi primary with key English terms in brackets when helpful). " +
                "Double-check dates, articles, amendments, scientific facts, 2026 awards/summits/sports/indices, shortcuts, protocols, ports, and OSI/memory layers."
        )
    }

    private fun jsonConfig(schema: Schema, maxTokens: Int, level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = schema
        maxOutputTokens = maxTokens
        thinkingConfig = thinkingConfig { thinkingLevel = level }
    }

    private val explainSchema = Schema.obj(
        properties = mapOf(
            "conceptTitle" to Schema.string(description = "Short 3-6 word concept title"),
            "topicTag" to Schema.string(description = "Sub-topic tag"),
            "difficulty" to Schema.enumeration(listOf("Easy", "Medium", "Hard"), description = "SSC exam difficulty"),
            "oneLiner" to Schema.string(description = "Crisp 1-line summary answer"),
            "correctReason" to Schema.string(description = "Why the correct option is right (2-4 crisp sentences)"),
            "optionsBreakdown" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "option" to Schema.string(),
                        "status" to Schema.enumeration(listOf("correct", "wrong")),
                        "why" to Schema.string()
                    )
                ),
                description = "Brief 1-line reason for every option"
            ),
            "memoryTrick" to Schema.string(description = "Memorable Hindi/Hinglish mnemonic or shortcut trick"),
            "examTrap" to Schema.string(description = "Common SSC trap or confusion warning"),
            "bonusFacts" to Schema.array(items = Schema.string(), description = "2 to 4 related high-yield exam facts")
        )
    )

    private val diagRxSchema = Schema.obj(
        properties = mapOf(
            "headline" to Schema.string(description = "Short motivating verdict headline in Hindi/Hinglish"),
            "marksToTarget" to Schema.string(description = "Exact marks gap to reach 80/100"),
            "verdict" to Schema.string(description = "2-3 sentences analyzing GK vs Computer score balance"),
            "mustStudyNow" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "topic" to Schema.string(),
                        "subject" to Schema.string(),
                        "subjectIndex" to Schema.integer(),
                        "priority" to Schema.enumeration(listOf("High", "Medium")),
                        "why" to Schema.string(),
                        "howToStudy" to Schema.string()
                    )
                ),
                description = "3 to 5 highest-impact topics to study right now"
            ),
            "easyBoosters" to Schema.array(items = Schema.string(), description = "2 to 3 quick topics for +8 to +12 marks"),
            "computerAdvice" to Schema.string(description = "Specific 1-2 line Computer Awareness strategy"),
            "weekPlan" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "day" to Schema.string(),
                        "focus" to Schema.string()
                    )
                ),
                description = "7-day focused study roadmap"
            )
        )
    )

    private val customTestSchema = Schema.obj(
        properties = mapOf(
            "title" to Schema.string(),
            "summary" to Schema.string(),
            "mcqs" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "p" to Schema.string(description = "SSC-style MCQ prompt"),
                        "o" to Schema.array(items = Schema.string(), description = "Exactly 4 options where index 0 MUST be correct"),
                        "e" to Schema.string(description = "Crisp 1-2 line explanation"),
                        "diff" to Schema.enumeration(listOf("Easy", "Medium", "Hard"))
                    )
                )
            )
        )
    )

    private val dailyPlanSchema = Schema.obj(
        properties = mapOf(
            "greeting" to Schema.string(),
            "focusReason" to Schema.string(),
            "totalMinutes" to Schema.integer(),
            "blocks" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "label" to Schema.string(),
                        "minutes" to Schema.integer(),
                        "mode" to Schema.enumeration(listOf("weak_quiz", "fixes", "diag_100", "read_facts", "easy_boost")),
                        "subjectIndex" to Schema.integer(),
                        "chapterHint" to Schema.string(),
                        "goal" to Schema.string()
                    )
                )
            )
        )
    )

    private val chatSchema = Schema.obj(
        properties = mapOf(
            "reply" to Schema.string(description = "Clear, concise, formatted Hindi/Hinglish tutor reply"),
            "followUps" to Schema.array(items = Schema.string(), description = "3 short follow-up prompt chips")
        )
    )

    private val chapLabSchema = Schema.obj(
        properties = mapOf(
            "facts" to Schema.array(items = Schema.string(), description = "8 to 10 high-yield one-liner facts"),
            "mcqs" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "p" to Schema.string(),
                        "o" to Schema.array(items = Schema.string(), description = "Exactly 4 options; index 0 MUST be correct"),
                        "e" to Schema.string()
                    )
                ),
                description = "4 to 5 fresh MCQs"
            )
        )
    )

    private val translationSchema = Schema.obj(
        properties = mapOf(
            "p" to Schema.string(description = "Translated question prompt"),
            "o" to Schema.array(items = Schema.string(), description = "Translated options in EXACT same order (index 0 stays correct)"),
            "a" to Schema.string(description = "Translated correct answer (matches o[0])"),
            "e" to Schema.string(description = "Translated concise explanation"),
            "d" to Schema.string(description = "Translated detailed note (empty if source empty)")
        )
    )

    private val singleNtpcMcqSchema = Schema.obj(
        properties = mapOf(
            "p" to Schema.string(description = "Modern RRB NTPC 2025-26 bilingual (Hindi + English) statement/assertion-reason/tricky MCQ prompt"),
            "o" to Schema.array(items = Schema.string(), description = "Exactly 4 options where index 0 MUST be the exact correct answer"),
            "e" to Schema.string(description = "Crisp explanation highlighting why wrong statements/options fail and the exam trap"),
            "diff" to Schema.enumeration(listOf("Medium", "Hard"))
        )
    )

    private val aiMindMapSchema = Schema.obj(
        properties = mapOf(
            "title" to Schema.string(description = "Crisp Mind Map title in Hindi/Hinglish"),
            "centralSummary" to Schema.string(description = "1-line big-picture exam takeaway"),
            "branches" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "title" to Schema.string(description = "Short 2-4 word branch heading"),
                        "summary" to Schema.string(description = "Crisp 1-line concept summary"),
                        "subNodes" to Schema.array(
                            items = Schema.obj(
                                properties = mapOf(
                                    "term" to Schema.string(description = "Short keyword/article/formula/date"),
                                    "detail" to Schema.string(description = "Crisp 1-line fact")
                                )
                            ),
                            description = "3 to 5 crisp sub-nodes"
                        ),
                        "memoryHook" to Schema.string(description = "Short memorable Hindi/Hinglish mnemonic trick"),
                        "examTrap" to Schema.string(description = "Common RRB NTPC/SSC confusion or trap warning")
                    )
                ),
                description = "5 to 6 core concept branches covering the topic completely"
            ),
            "mcqs" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "p" to Schema.string(description = "Tricky NTPC 2026-style bilingual MCQ prompt"),
                        "o" to Schema.array(items = Schema.string(), description = "Exactly 4 options where index 0 MUST be correct"),
                        "e" to Schema.string(description = "Crisp 1-line explanation"),
                        "diff" to Schema.enumeration(listOf("Easy", "Medium", "Hard"))
                    )
                ),
                description = "3 high-yield practice MCQs testing these branches"
            )
        )
    )

    private val questionAuditSchema = Schema.obj(
        properties = mapOf(
            "verdict" to Schema.enumeration(
                listOf("verified", "upgraded", "fixed_error"),
                description = "verified if factually accurate & crisp; upgraded if accurate but prompt/options/explanation needed polish; fixed_error if answer key/date/fact had an error"
            ),
            "issueSummary" to Schema.string(description = "1-line Hindi/Hinglish diagnosis of what was checked or fixed"),
            "upgradedPrompt" to Schema.string(description = "Exam-grade RRB NTPC 2026 bilingual-friendly question prompt (convert short fragments into full crisp questions)"),
            "upgradedOptions" to Schema.array(items = Schema.string(), description = "Exactly 4 close, realistic options where index 0 MUST be the verified correct answer"),
            "explanation" to Schema.string(description = "Teacher-grade explanation: core concept, why correct option is right, and why the other 3 options are wrong"),
            "memoryTrick" to Schema.string(description = "Short memorable Hindi/Hinglish mnemonic or recall hook"),
            "examTrap" to Schema.string(description = "Common NTPC/SSC confusion or negative-marking trap to watch out for"),
            "extraFacts" to Schema.array(items = Schema.string(), description = "2 to 4 verified high-yield related exam facts"),
            "level" to Schema.enumeration(listOf("easy", "mod", "hard")),
            "teacherNote" to Schema.string(description = "1-line revision advice from an NTPC GK subject specialist")
        )
    )

    private fun makeModels(schema: Schema, maxTokens: Int): Pair<GenerativeModel, GenerativeModel> {
        val primary = Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL,
            generationConfig = jsonConfig(schema, maxTokens, ThinkingLevel.LOW),
            systemInstruction = studySystemInstruction
        )
        val fallback = Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL,
            generationConfig = jsonConfig(schema, maxTokens, ThinkingLevel.MINIMAL),
            systemInstruction = studySystemInstruction
        )
        return primary to fallback
    }

    private val explainModels by lazy { makeModels(explainSchema, 4096) }
    private val diagRxModels by lazy { makeModels(diagRxSchema, 4096) }
    private val testModels by lazy { makeModels(customTestSchema, 8192) }
    private val planModels by lazy { makeModels(dailyPlanSchema, 3072) }
    private val chatModels by lazy { makeModels(chatSchema, 3072) }
    private val chapModels by lazy { makeModels(chapLabSchema, 4096) }
    private val aiMindMapModels by lazy { makeModels(aiMindMapSchema, 6144) }
    private val ntpcUpgradeModels by lazy { makeModels(singleNtpcMcqSchema, 2048) }
    private val auditModels by lazy { makeModels(questionAuditSchema, 4096) }
    private val externalMockSchema = Schema.obj(
        properties = mapOf(
            "headline" to Schema.string(description = "Crisp 1-line diagnosis of this mock attempt"),
            "detectedScore" to Schema.string(description = "Score / accuracy / percentile spotted in the screenshots or text, or empty string if absent"),
            "weakTopics" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "topic" to Schema.string(description = "Specific weak subject or chapter name"),
                        "subjectIndex" to Schema.integer(description = "Matching subjectIndex from provided catalog, or -1 if none"),
                        "chapterIndex" to Schema.integer(description = "Matching 0-based chapterIndex if known, else 0"),
                        "reason" to Schema.string(description = "Short actionable reason why this needs revision"),
                        "priority" to Schema.enumeration(listOf("High", "Medium", "Low")),
                    )
                ),
                description = "3 to 6 weak topics ranked by impact on score"
            ),
            "studyPlan" to Schema.array(
                items = Schema.string(),
                description = "3 to 5 crisp concrete action steps to study next"
            ),
        )
    )
    private val externalMockModels by lazy { makeModels(externalMockSchema, 4096) }
    private val fastTranslateModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL,
            generationConfig = jsonConfig(translationSchema, 2048, ThinkingLevel.MINIMAL),
            systemInstruction = content {
                text("You are a precise bilingual Hindi <-> English competitive exam translator. Preserve numbers, years, acronyms, articles, proper nouns, and option order EXACTLY. Never add extra commentary.")
            }
        )
    }

    private fun ensureFirebaseReady() {
        if (FirebaseApp.getApps(appContext).isEmpty()) {
            configureAppCheck(appContext, null)
        }
        if (FirebaseApp.getApps(appContext).isEmpty()) {
            throw IllegalStateException("Firebase initialize nahi ho paya. App restart karke try karein.")
        }
    }

    private fun enrichError(e: Exception): Exception {
        val msg = e.message.orEmpty()
        val lower = msg.lowercase()
        if ("app check" !in lower && "403" !in lower && "401" !in lower && "attestation" !in lower) return e
        val status = getAppCheckStatus(appContext)
        val hint = if (status.useDeviceDebugToken) {
            "Device Debug Token (${status.deviceDebugToken}) Firebase Console (${status.projectId}) → App Check me add karein."
        } else {
            "Mode: ${status.providerLabel}. Agar APK sideloaded hai to Settings → Gemini AI App Check me Device Debug Token on karke Firebase Console (${status.projectId}) me register karein."
        }
        return IllegalStateException("$msg\n\n[$hint]", e)
    }

    private fun isTransient(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val m = e.message.orEmpty().lowercase()
            if ("app check" in m || NON_TRANSIENT_HTTP_REGEX.containsMatchIn(m)) return false
            return TRANSIENT_HTTP_REGEX.containsMatchIn(m) || TRANSIENT_PHRASES.any { it in m }
        }
        return false
    }

    private suspend fun streamJson(pair: Pair<GenerativeModel, GenerativeModel>, prompt: String): JSONObject {
        ensureFirebaseReady()
        val raw = try {
            withTimeout(PRIMARY_TIMEOUT_MS) { collectStream(pair.first, prompt) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out; using fallback $FALLBACK_MODEL")
            try {
                withTimeout(FALLBACK_TIMEOUT_MS) { collectStream(pair.second, prompt) }
            } catch (fe: CancellationException) {
                throw fe
            } catch (fe: Exception) {
                throw enrichError(fe)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransient(e)) throw enrichError(e)
            Log.w(TAG, "Primary model transient failure; falling back to $FALLBACK_MODEL", e)
            try {
                withTimeout(FALLBACK_TIMEOUT_MS) { collectStream(pair.second, prompt) }
            } catch (fe: CancellationException) {
                throw fe
            } catch (fe: Exception) {
                throw enrichError(fe)
            }
        }
        if (raw.isBlank()) throw IllegalStateException("Gemini returned an empty response.")
        return JSONObject(raw)
    }

    private suspend fun collectStream(model: GenerativeModel, prompt: String): String {
        val sb = StringBuilder()
        model.generateContentStream(prompt).collect { chunk ->
            sb.append(chunk.text.orEmpty())
        }
        return sb.toString()
    }

    suspend fun explainQuestion(
        promptText: String,
        options: List<String>,
        correctAnswer: String,
        existingNote: String,
        sectionLabel: String,
        depth: String, // "simple" | "deep"
        lang: String, // "hi" | "en"
    ): AiExplainCard {
        val depthNote = if (depth == "deep") {
            "Give a DEEP, high-yield SSC/RRB NTPC breakdown: clearly explain WHY the correct answer is right, compare every option, reveal how exams frame traps on this fact, give a sharp Hindi memory trick, and list 4-5 crisp related exam facts in bonusFacts."
        } else {
            "Give a crisp, exam-ready explanation with: (1) correctReason clearly explaining WHY this answer is right in 2-3 simple sentences, (2) 3-4 high-yield related exam facts in bonusFacts, and (3) a short memoryTrick if useful."
        }
        val langNote = when (lang) {
            "en" -> "Write primarily in clear simple English."
            else -> "Write ALL fields (oneLiner, correctReason, bonusFacts, memoryTrick, examTrap, optionsBreakdown.why) in clear, simple HINDI (Devanagari script), keeping important English technical terms/acronyms/years in brackets where helpful."
        }
        val req = buildString {
            appendLine(depthNote)
            appendLine(langNote)
            appendLine("Section: $sectionLabel")
            appendLine("Question: $promptText")
            appendLine("Options (first is correct): ${options.joinToString(" | ")}")
            appendLine("Correct Answer: $correctAnswer")
            if (existingNote.isNotBlank()) appendLine("Reference Note: ${existingNote.take(800)}")
        }
        val obj = streamJson(explainModels, req)
        val optArr = obj.optJSONArray("optionsBreakdown") ?: JSONArray()
        val breakdown = (0 until optArr.length()).mapNotNull { i ->
            val o = optArr.optJSONObject(i) ?: return@mapNotNull null
            val text = o.optString("option").trim()
            if (text.isEmpty()) return@mapNotNull null
            AiOptionBreakdown(
                option = text,
                isCorrect = o.optString("status").contains("correct", ignoreCase = true),
                why = o.optString("why").trim(),
            )
        }
        val bonusArr = obj.optJSONArray("bonusFacts") ?: JSONArray()
        val bonus = (0 until bonusArr.length()).mapNotNull { bonusArr.optString(it).trim().takeIf(String::isNotEmpty) }
        return AiExplainCard(
            conceptTitle = obj.optString("conceptTitle").trim(),
            topicTag = obj.optString("topicTag").trim(),
            difficulty = obj.optString("difficulty", "Medium").trim(),
            oneLiner = obj.optString("oneLiner").trim(),
            correctReason = obj.optString("correctReason").trim(),
            optionsBreakdown = breakdown,
            memoryTrick = obj.optString("memoryTrick").trim(),
            examTrap = obj.optString("examTrap").trim(),
            bonusFacts = bonus,
            depth = if (depth == "deep") "deep" else "simple",
            timestamp = System.currentTimeMillis(),
        )
    }

    suspend fun analyzeDiag100(report: Diag100Report): Diag100Rx {
        val summary = JSONObject().apply {
            put("score", "${report.score}/100")
            put("scope", report.scope)
            put("count", report.count)
            put("correct", report.correct)
            put("wrong", report.wrong)
            put("skipped", report.skipped)
            put("accuracy", "${report.accuracy}%")
            put("gk", "${report.gk.score}/${report.gk.maxMarks} (${report.gk.accuracy}%)")
            put("comp", "${report.comp.score}/${report.comp.maxMarks} (${report.comp.accuracy}%)")
            put("weakChaps", JSONArray().apply {
                report.weakChaps.take(8).forEach { w ->
                    put("${w.subject} - ${w.chapter} (wrong=${w.wrong}, skip=${w.skipped}, comp=${w.isComp})")
                }
            })
            put("subjects", JSONArray().apply {
                report.subjects.forEach { s ->
                    put("${s.si}:${s.name} ${s.score}/${s.maxMarks} (${s.accuracy}%)")
                }
            })
        }
        val patternTag = if (report.examStyle == "ntpc_2026") "RRB NTPC 2026 CBT (-1/3 neg)" else "SSC (-1/4 neg)"
        val req = "Analyze this $patternTag GK + Current Affairs + Computer 100-marks test result and prescribe EXACTLY what the student should study next in simple Hindi/Hinglish (mention NTPC statement/trap accuracy and -1/3 negative marking control if applicable). Use subjectIndex 0..19 (index 18 = RRB NTPC 2026 CA, index 19 = NTPC + SSC Combo). Include 3-5 mustStudyNow items and 7 day items in weekPlan.\nTest JSON: $summary"
        val obj = streamJson(diagRxModels, req)
        val msArr = obj.optJSONArray("mustStudyNow") ?: JSONArray()
        val ms = (0 until msArr.length()).mapNotNull { i ->
            val x = msArr.optJSONObject(i) ?: return@mapNotNull null
            Diag100PriorityItem(
                topic = x.optString("topic").trim(),
                subject = x.optString("subject").trim(),
                subjectIndex = x.optInt("subjectIndex", 0).coerceIn(0, 19),
                priority = x.optString("priority", "High").trim(),
                why = x.optString("why").trim(),
                howToStudy = x.optString("howToStudy").trim(),
            ).takeIf { it.topic.isNotBlank() }
        }
        val ebArr = obj.optJSONArray("easyBoosters") ?: JSONArray()
        val eb = (0 until ebArr.length()).mapNotNull { ebArr.optString(it).trim().takeIf(String::isNotEmpty) }
        val wpArr = obj.optJSONArray("weekPlan") ?: JSONArray()
        val wp = (0 until wpArr.length()).mapNotNull { i ->
            val d = wpArr.optJSONObject(i) ?: return@mapNotNull null
            Diag100WeekDay(d.optString("day", "Day ${i + 1}").trim(), d.optString("focus").trim())
        }
        return Diag100Rx(
            headline = obj.optString("headline").trim(),
            marksToTarget = obj.optString("marksToTarget").trim(),
            verdict = obj.optString("verdict").trim(),
            mustStudyNow = ms,
            easyBoosters = eb,
            computerAdvice = obj.optString("computerAdvice").trim(),
            weekPlan = wp,
        )
    }

    suspend fun generateCustomTest(
        subjectName: String,
        subjectIndex: Int,
        topic: String,
        difficulty: String,
        count: Int,
        telemetryContext: String,
    ): AiCustomTest {
        val safeCount = count.coerceIn(5, 20)
        val ntpcStyleGuide = if (difficulty.contains("NTPC", ignoreCase = true) || difficulty.equals("Hard", ignoreCase = true)) {
            "EXAM PATTERN: Modern RRB NTPC 2025-2026 CBT-1 / CBT-2 level! Mix: (a) Statement I & II / Assertion-Reason ('कथन I और II' -> केवल 1 / केवल 2 / दोनों / कोई नहीं), (b) Exception ('निम्न में से कौन-सा सही नहीं है?'), (c) Match/Chronology/Sequence, and (d) Tricky close distractors. NO trivial one-word recall."
        } else {
            "Mix crisp factual + conceptual MCQs matching recent Railway/SSC CBT exams."
        }
        val req = buildString {
            appendLine("Create a $safeCount-question BILINGUAL (Hindi + English) competitive exam MCQ test.")
            appendLine("Subject: $subjectName")
            if (topic.isNotBlank()) appendLine("Topic focus: $topic")
            appendLine("Difficulty: $difficulty")
            appendLine(ntpcStyleGuide)
            appendLine("Student telemetry: ${telemetryContext.take(1500)}")
            appendLine("CRITICAL: For every MCQ, options array length MUST be 4 and options[0] MUST be the exact correct answer (app shuffles automatically). Write BOTH Hindi and English cleanly in each prompt (e.g. Hindi sentence + newline + English sentence).")
        }
        val obj = streamJson(testModels, req)
        val mArr = obj.optJSONArray("mcqs") ?: JSONArray()
        val mcqs = (0 until mArr.length()).mapNotNull { i ->
            val m = mArr.optJSONObject(i) ?: return@mapNotNull null
            val oArr = m.optJSONArray("o") ?: return@mapNotNull null
            val opts = (0 until oArr.length()).mapNotNull { oArr.optString(it).trim().takeIf(String::isNotEmpty) }.distinct()
            val p = m.optString("p").trim()
            if (p.isBlank() || opts.size < 2) return@mapNotNull null
            AiGeneratedMcq(
                prompt = p,
                options = if (opts.size >= 4) opts.take(4) else opts,
                explanation = m.optString("e").trim(),
                diff = m.optString("diff", difficulty).trim(),
            )
        }
        if (mcqs.isEmpty()) throw IllegalStateException("AI could not generate valid MCQs. Try again.")
        return AiCustomTest(
            id = "ait_${UUID.randomUUID().toString().take(8)}",
            title = obj.optString("title", "$subjectName · $difficulty").trim(),
            difficulty = difficulty,
            topic = topic.ifBlank { subjectName },
            summary = obj.optString("summary").trim(),
            si = subjectIndex,
            source = "ai_native",
            ts = System.currentTimeMillis(),
            mcqs = mcqs,
        )
    }

    suspend fun generateDailyPlan(telemetryContext: String): AiTutorPlan {
        val req = buildString {
            appendLine("Create a practical 45-60 minute daily SSC GK + Computer study plan personalized from this student's real stats.")
            appendLine("Allowed block modes: weak_quiz, fixes, diag_100, read_facts, easy_boost.")
            appendLine("Telemetry: ${telemetryContext.take(2500)}")
        }
        val obj = streamJson(planModels, req)
        val bArr = obj.optJSONArray("blocks") ?: JSONArray()
        val blocks = (0 until bArr.length()).mapNotNull { i ->
            val b = bArr.optJSONObject(i) ?: return@mapNotNull null
            AiPlanBlock(
                label = b.optString("label", "Study").trim(),
                minutes = b.optInt("minutes", 15).coerceIn(5, 60),
                mode = b.optString("mode", "weak_quiz").trim(),
                subjectIndex = b.optInt("subjectIndex", 0).coerceIn(0, 19),
                chapterHint = b.optString("chapterHint").trim(),
                goal = b.optString("goal").trim(),
            )
        }
        return AiTutorPlan(
            greeting = obj.optString("greeting", "Aaj ka smart plan ready hai!").trim(),
            focusReason = obj.optString("focusReason").trim(),
            totalMinutes = obj.optInt("totalMinutes", blocks.sumOf { it.minutes }.coerceAtLeast(30)),
            blocks = blocks,
            ts = System.currentTimeMillis(),
        )
    }

    suspend fun chatWithTutor(telemetryContext: String, history: List<AiChatMessage>): AiChatMessage {
        val convo = history.takeLast(12).joinToString("\n") { m ->
            (if (m.role == "user") "Student: " else "Tutor: ") + m.text
        }
        val req = buildString {
            appendLine("Personalize your reply using the student's live SSC GK + Computer stats.")
            appendLine("Give mnemonics, exam traps, short quizzes, or exact study tips clearly in Hindi/Hinglish.")
            appendLine("Stats: ${telemetryContext.take(2000)}")
            appendLine("Conversation:\n$convo")
        }
        val obj = streamJson(chatModels, req)
        val fusArr = obj.optJSONArray("followUps") ?: JSONArray()
        val fus = (0 until fusArr.length()).mapNotNull { fusArr.optString(it).trim().takeIf(String::isNotEmpty) }.take(3)
        val reply = obj.optString("reply").trim().ifBlank { "Dobara poochhein, main ready hoon!" }
        return AiChatMessage(
            role = "assistant",
            text = reply,
            followUps = fus,
            ts = System.currentTimeMillis(),
        )
    }

    suspend fun generateChapterPack(
        key: String,
        subjectName: String,
        chapterName: String,
        sampleWeakPrompts: List<String>,
    ): AiChapterPack {
        val req = buildString {
            appendLine("Generate 8-10 high-yield one-liner revision facts and 4-5 SSC MCQs for:")
            appendLine("Subject: $subjectName")
            appendLine("Chapter: $chapterName")
            if (sampleWeakPrompts.isNotEmpty()) {
                appendLine("Focus around these tricky questions:")
                sampleWeakPrompts.take(5).forEach { appendLine("- $it") }
            }
            appendLine("CRITICAL: Every MCQ options array must have 4 options with index 0 being the correct answer.")
        }
        val obj = streamJson(chapModels, req)
        val fArr = obj.optJSONArray("facts") ?: JSONArray()
        val facts = (0 until fArr.length()).mapNotNull { fArr.optString(it).trim().takeIf(String::isNotEmpty) }
        val mArr = obj.optJSONArray("mcqs") ?: JSONArray()
        val mcqs = (0 until mArr.length()).mapNotNull { i ->
            val m = mArr.optJSONObject(i) ?: return@mapNotNull null
            val oArr = m.optJSONArray("o") ?: return@mapNotNull null
            val opts = (0 until oArr.length()).mapNotNull { oArr.optString(it).trim().takeIf(String::isNotEmpty) }.distinct()
            val p = m.optString("p").trim()
            if (p.isBlank() || opts.size < 2) return@mapNotNull null
            AiGeneratedMcq(
                prompt = p,
                options = if (opts.size >= 4) opts.take(4) else opts,
                explanation = m.optString("e").trim(),
            )
        }
        return AiChapterPack(key = key, facts = facts, mcqs = mcqs, ts = System.currentTimeMillis())
    }

    /**
     * Ultra-fast HI <-> EN bilingual question translation using gemini-3.5-flash-lite (MINIMAL thinking).
     * Preserves option index alignment so index 0 stays the correct answer.
     */
    suspend fun translateQuestion(
        promptText: String,
        options: List<String>,
        correctAnswer: String,
        explanation: String,
        detail: String,
        targetLang: String, // "en" | "hi"
    ): SscEnglishEntry {
        ensureFirebaseReady()
        val langName = if (targetLang == "hi") "natural exam-grade Hindi (Devanagari script)" else "natural exam-grade English"
        val req = buildString {
            appendLine("Translate this Indian competitive exam (RRB NTPC / SSC) question into $langName.")
            appendLine("Keep exact same number and order of options (options[0] MUST remain the translation of the correct answer).")
            appendLine("Prompt: $promptText")
            appendLine("Options JSON: ${JSONArray(options)}")
            appendLine("Correct Answer: $correctAnswer")
            if (explanation.isNotBlank()) appendLine("Explanation: ${explanation.take(500)}")
            if (detail.isNotBlank()) appendLine("Detail: ${detail.take(700)}")
        }
        val raw = try {
            withTimeout(22_000L) { collectStream(fastTranslateModel, req) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            throw enrichError(e)
        }
        if (raw.isBlank()) throw IllegalStateException("Empty translation response.")
        val obj = JSONObject(raw)
        val oArr = obj.optJSONArray("o") ?: JSONArray()
        val transOpts = (0 until oArr.length()).map { oArr.optString(it, "").trim() }
        val ans = obj.optString("a").trim().ifBlank { transOpts.firstOrNull().orEmpty() }
        return SscEnglishEntry(
            prompt = obj.optString("p").trim(),
            options = if (transOpts.size == options.size) transOpts else emptyList(),
            answer = ans,
            explanation = obj.optString("e").trim(),
            detail = obj.optString("d").trim(),
            extra = "",
            topicTag = "",
        )
    }

    /**
     * Converts any direct factual question into a modern RRB NTPC 2025-26 CBT-1/CBT-2 question
     * (Statement I & II / Assertion-Reason / Exception / close distractors) in bilingual HI + EN.
     */
    suspend fun upgradeToNtpc2026Question(
        promptText: String,
        options: List<String>,
        correctAnswer: String,
        existingNote: String,
        sectionLabel: String,
    ): AiGeneratedMcq {
        val req = buildString {
            appendLine("Transform this direct GK/CA/Computer fact into ONE modern RRB NTPC 2025-2026 CBT-1/CBT-2 level question.")
            appendLine("Choose the best format: Statement I & Statement II (कथन I और II -> केवल I / केवल II / दोनों / दोनों नहीं), Assertion-Reason (अभिकथन-कारण), OR tricky Exception ('कौन-सा सही नहीं है?').")
            appendLine("Include BOTH Hindi and English cleanly in the prompt (Hindi first, then newline, then English).")
            appendLine("CRITICAL: options length MUST be exactly 4, and options[0] MUST be the exact correct answer. Use realistic close distractors.")
            appendLine("Section: $sectionLabel")
            appendLine("Base Question: $promptText")
            appendLine("Base Options: ${options.joinToString(" | ")}")
            appendLine("Correct Fact: $correctAnswer")
            if (existingNote.isNotBlank()) appendLine("Verified Note: ${existingNote.take(800)}")
        }
        val obj = streamJson(ntpcUpgradeModels, req)
        val oArr = obj.optJSONArray("o") ?: JSONArray()
        val opts = (0 until oArr.length()).mapNotNull { oArr.optString(it).trim().takeIf(String::isNotEmpty) }.distinct()
        val p = obj.optString("p").trim()
        if (p.isBlank() || opts.size < 2) throw IllegalStateException("NTPC question transform failed. Retry.")
        return AiGeneratedMcq(
            prompt = p,
            options = if (opts.size >= 4) opts.take(4) else opts,
            explanation = obj.optString("e").trim(),
            diff = obj.optString("diff", "Hard").trim(),
        )
    }

    /**
     * Generates a true semantic AI Mind Map Tree (root summary -> 5-6 core branches ->
     * 3-5 crisp sub-nodes each + memoryHook + examTrap + 3 high-yield MCQs) for any
     * subject or chapter using Firebase AI Logic streaming.
     */
    suspend fun generateAiMindMap(
        key: String,
        subjectName: String,
        chapterName: String,
        sampleTopicsOrPrompts: List<String>,
        lang: String,
    ): AiMindMapTree {
        val langGuide = when (lang) {
            "en" -> "Write primarily in crisp English."
            "bi" -> "Write in crisp bilingual Hindi + English (key terms in English brackets)."
            else -> "Write in crisp simple Hindi/Hinglish (keep articles, formulas, English technical words intact)."
        }
        val scopeLabel = if (chapterName.isBlank()) "Complete Subject: $subjectName" else "$subjectName → Chapter: $chapterName"
        val req = buildString {
            appendLine("Build an ultra-memorable exam-focused Mind Map Tree for RRB NTPC 2026 & SSC.")
            appendLine("Scope: $scopeLabel")
            appendLine(langGuide)
            appendLine("Structure: 5 to 6 logical branches (like a real mind-map tree), each with 3 to 5 ultra-crisp subNodes (term + short detail), a sharp Hindi/Hinglish memoryHook mnemonic, and a real examTrap warning.")
            if (sampleTopicsOrPrompts.isNotEmpty()) {
                appendLine("Ground the tree around these real topics/questions from the student's bank:")
                sampleTopicsOrPrompts.take(12).forEach { appendLine("- ${it.take(160)}") }
            }
            appendLine("Also add 3 tricky high-yield MCQs (options length MUST be exactly 4; index 0 MUST be the exact correct answer).")
        }
        val obj = streamJson(aiMindMapModels, req)
        val bArr = obj.optJSONArray("branches") ?: JSONArray()
        val branches = (0 until bArr.length()).mapNotNull { bi ->
            val b = bArr.optJSONObject(bi) ?: return@mapNotNull null
            val bTitle = b.optString("title").trim()
            if (bTitle.isBlank()) return@mapNotNull null
            val snArr = b.optJSONArray("subNodes") ?: JSONArray()
            val subNodes = (0 until snArr.length()).mapNotNull { si ->
                val sn = snArr.optJSONObject(si) ?: return@mapNotNull null
                val term = sn.optString("term").trim()
                val detail = sn.optString("detail").trim()
                if (term.isBlank() && detail.isBlank()) null
                else AiMindMapSubNode(term = term.ifBlank { detail.take(28) }, detail = detail)
            }
            AiMindMapBranch(
                title = bTitle,
                summary = b.optString("summary").trim(),
                subNodes = subNodes,
                memoryHook = b.optString("memoryHook").trim(),
                examTrap = b.optString("examTrap").trim(),
            )
        }
        if (branches.isEmpty()) throw IllegalStateException("AI Mind Map khali aaya. Dobara try karein.")
        val mArr = obj.optJSONArray("mcqs") ?: JSONArray()
        val mcqs = (0 until mArr.length()).mapNotNull { mi ->
            val m = mArr.optJSONObject(mi) ?: return@mapNotNull null
            val oArr = m.optJSONArray("o") ?: return@mapNotNull null
            val opts = (0 until oArr.length()).mapNotNull { oArr.optString(it).trim().takeIf(String::isNotEmpty) }.distinct()
            val p = m.optString("p").trim()
            if (p.isBlank() || opts.size < 2) return@mapNotNull null
            AiGeneratedMcq(
                prompt = p,
                options = if (opts.size >= 4) opts.take(4) else opts,
                explanation = m.optString("e").trim(),
                diff = m.optString("diff", "Medium").trim(),
            )
        }
        return AiMindMapTree(
            key = key,
            title = obj.optString("title").trim().ifBlank { chapterName.ifBlank { subjectName } },
            centralSummary = obj.optString("centralSummary").trim(),
            branches = branches,
            mcqs = mcqs,
            ts = System.currentTimeMillis(),
        )
    }

    /**
     * Acts as a strict RRB NTPC GK Subject Specialist & Teacher: verifies factual accuracy,
     * checks answer key, upgrades short/fragment prompts into exam-grade bilingual MCQs,
     * strengthens distractors, writes complete option-aware explanation, memory trick,
     * exam trap, and related high-yield revision facts.
     */
    suspend fun auditAndUpgradeQuestion(
        qid: String,
        subjectIndex: Int,
        chapterIndex: Int,
        subjectName: String,
        sectionLabel: String,
        prompt: String,
        options: List<String>,
        explanation: String,
        lang: String,
    ): AuditedQuestionResult {
        val langGuide = when (lang) {
            "en" -> "Write primarily in crisp English (keep Hindi terms in brackets if helpful)."
            "bi" -> "Write in crisp bilingual Hindi + English."
            else -> "Write primarily in clear simple Hindi/Hinglish (keep standard English technical terms, articles, units, formulas accurate)."
        }
        val req = buildString {
            appendLine("AUDIT & PERFECT this RRB NTPC GK/CA/Computer MCQ as a senior Subject Specialist & Teacher:")
            appendLine("Subject: $subjectName | Section: $sectionLabel")
            appendLine("Current Prompt: $prompt")
            appendLine("Current Options (index 0 is claimed CORRECT): ${options.mapIndexed { i, o -> "[$i] $o" }.joinToString(" | ")}")
            appendLine("Current Explanation: ${explanation.ifBlank { "(MISSING)" }}")
            appendLine()
            appendLine("Strict Specialist Checklist:")
            appendLine("1. Verify factual correctness (dates, Articles, Amendments, formulas, units, SI, geography extremes, current facts 2025-2026). If index 0 is WRONG or outdated, mark verdict='fixed_error' and put the TRUE answer at index 0.")
            appendLine("2. If the prompt is a short fragment (like 'RBC का आकार' or 'सबसे प्राचीन वेद'), mark verdict='upgraded' and rewrite it as a complete, crystal-clear exam question.")
            appendLine("3. Provide EXACTLY 4 realistic, non-duplicate, balanced options (no 'All of the above' laziness unless genuinely tested).")
            appendLine("4. Write a teacher-grade explanation covering why option[0] is right AND briefly eliminating the other 3 options.")
            appendLine("5. Add a sharp memoryTrick, real examTrap warning, 2-4 verified extraFacts, and a 1-line teacherNote.")
            appendLine(langGuide)
        }
        val obj = streamJson(auditModels, req)
        val rawVerdict = obj.optString("verdict", "upgraded").trim()
        val verdict = if (rawVerdict in setOf("verified", "upgraded", "fixed_error")) rawVerdict else "upgraded"
        val upArr = obj.optJSONArray("upgradedOptions") ?: JSONArray()
        val parsedOpts = (0 until upArr.length())
            .mapNotNull { upArr.optString(it).trim().takeIf(String::isNotEmpty) }
            .distinct()
        val finalOpts = if (parsedOpts.size >= 4) parsedOpts.take(4) else options.ifEmpty { parsedOpts }
        val efArr = obj.optJSONArray("extraFacts") ?: JSONArray()
        val extraFacts = (0 until efArr.length())
            .mapNotNull { efArr.optString(it).trim().takeIf(String::isNotEmpty) }
            .take(5)
        val rawLvl = obj.optString("level", "mod").trim().lowercase()
        val level = if (rawLvl in setOf("easy", "mod", "hard")) rawLvl else "mod"
        return AuditedQuestionResult(
            qid = qid,
            subjectIndex = subjectIndex,
            chapterIndex = chapterIndex,
            verdict = verdict,
            issueSummary = obj.optString("issueSummary").trim().ifBlank { "NTPC विशेषज्ञ द्वारा जाँचा गया" },
            upgradedPrompt = obj.optString("upgradedPrompt").trim().ifBlank { prompt },
            upgradedOptions = finalOpts,
            explanation = obj.optString("explanation").trim().ifBlank { explanation },
            memoryTrick = obj.optString("memoryTrick").trim(),
            examTrap = obj.optString("examTrap").trim(),
            extraFacts = extraFacts,
            level = level,
            teacherNote = obj.optString("teacherNote").trim(),
            auditedAt = System.currentTimeMillis(),
        )
    }

    private suspend fun streamContentJson(pair: Pair<GenerativeModel, GenerativeModel>, payload: Content): JSONObject {
        ensureFirebaseReady()
        suspend fun run(model: GenerativeModel): String {
            val sb = StringBuilder()
            model.generateContentStream(payload).collect { chunk ->
                sb.append(chunk.text.orEmpty())
            }
            return sb.toString()
        }
        val raw = try {
            withTimeout(PRIMARY_TIMEOUT_MS) { run(pair.first) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "External mock analysis timed out on primary; falling back to $FALLBACK_MODEL")
            try {
                withTimeout(FALLBACK_TIMEOUT_MS) { run(pair.second) }
            } catch (fe: CancellationException) {
                throw fe
            } catch (fe: Exception) {
                throw enrichError(fe)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransient(e)) throw enrichError(e)
            Log.w(TAG, "External mock analysis transient failure; falling back to $FALLBACK_MODEL", e)
            try {
                withTimeout(FALLBACK_TIMEOUT_MS) { run(pair.second) }
            } catch (fe: CancellationException) {
                throw fe
            } catch (fe: Exception) {
                throw enrichError(fe)
            }
        }
        if (raw.isBlank()) throw IllegalStateException("Gemini returned an empty analysis.")
        return JSONObject(raw)
    }

    /**
     * Multimodal external mock test analyzer (e.g., Testbook/Oliveboard screenshots + pasted score/wrong questions).
     * Never requires third-party login credentials.
     */
    suspend fun analyzeExternalMock(
        images: List<Bitmap>,
        pastedText: String,
        subjectCatalog: List<Triple<Int, String, String>>,
        lang: String,
    ): ExternalMockAnalysis {
        val langGuide = when (lang) {
            "en" -> "Write in clear simple English."
            "bi" -> "Write in crisp bilingual-friendly simple Hinglish/Hindi with key English subject terms."
            else -> "Write in clear simple Hindi/Hinglish."
        }
        val catalogText = subjectCatalog.joinToString("\n") { (idx, hi, en) ->
            "$idx: $hi ($en)"
        }
        val instructions = buildString {
            appendLine("Analyze this student's external mock test (e.g., Testbook / RRB NTPC / SSC) from the attached screenshots and/or pasted text.")
            appendLine("1. Identify score, accuracy, negative marks, time spent, or wrong sections/questions visible.")
            appendLine("2. Rank 3 to 6 specific weak topics (High/Medium/Low priority) that will boost marks fastest.")
            appendLine("3. For each weak topic, pick the closest matching subjectIndex from the app's subject catalog below (or -1 if not present, like Quant/Reasoning).")
            appendLine("4. Give 3 to 5 crisp, concrete study steps for the next 2-3 days.")
            appendLine(langGuide)
            appendLine()
            appendLine("App Subject Catalog (subjectIndex: Name):")
            appendLine(catalogText)
            if (pastedText.isNotBlank()) {
                appendLine()
                appendLine("Pasted mock summary / wrong questions:")
                appendLine(pastedText.take(6000))
            }
        }
        val payload = content {
            images.take(4).forEach { bmp -> image(bmp) }
            text(instructions)
        }
        val obj = streamContentJson(externalMockModels, payload)
        val weakArr = obj.optJSONArray("weakTopics") ?: JSONArray()
        val validIndices = subjectCatalog.map { it.first }.toSet()
        val weakTopics = (0 until weakArr.length()).mapNotNull { i ->
            val w = weakArr.optJSONObject(i) ?: return@mapNotNull null
            val topic = w.optString("topic").trim()
            if (topic.isBlank()) return@mapNotNull null
            val rawSi = w.optInt("subjectIndex", -1)
            val safeSi = if (rawSi in validIndices) rawSi else -1
            ExternalMockWeakTopic(
                topic = topic,
                subjectIndex = safeSi,
                chapterIndex = w.optInt("chapterIndex", 0).coerceAtLeast(0),
                reason = w.optString("reason").trim(),
                priority = w.optString("priority", "Medium").trim().ifBlank { "Medium" },
            )
        }
        val planArr = obj.optJSONArray("studyPlan") ?: JSONArray()
        val studyPlan = (0 until planArr.length())
            .mapNotNull { planArr.optString(it).trim().takeIf(String::isNotEmpty) }
        return ExternalMockAnalysis(
            headline = obj.optString("headline").trim().ifBlank { "Mock analysis complete" },
            detectedScore = obj.optString("detectedScore").trim(),
            weakTopics = weakTopics,
            studyPlan = studyPlan,
        )
    }
}

data class ExternalMockWeakTopic(
    val topic: String,
    val subjectIndex: Int,
    val chapterIndex: Int,
    val reason: String,
    val priority: String,
)

data class ExternalMockAnalysis(
    val headline: String,
    val detectedScore: String,
    val weakTopics: List<ExternalMockWeakTopic>,
    val studyPlan: List<String>,
)
