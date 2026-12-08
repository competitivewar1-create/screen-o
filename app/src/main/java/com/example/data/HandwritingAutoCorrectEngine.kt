package com.example.data

import android.content.Context
import android.view.textservice.SentenceSuggestionsInfo
import android.view.textservice.SpellCheckerSession
import android.view.textservice.SuggestionsInfo
import android.view.textservice.TextInfo
import android.view.textservice.TextServicesManager
import com.example.model.AppLanguage
import com.example.model.DrawingElement
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.common.model.RemoteModelManager
import com.google.mlkit.vision.digitalink.DigitalInkRecognition
import com.google.mlkit.vision.digitalink.DigitalInkRecognitionModel
import com.google.mlkit.vision.digitalink.DigitalInkRecognitionModelIdentifier
import com.google.mlkit.vision.digitalink.DigitalInkRecognizerOptions
import com.google.mlkit.vision.digitalink.Ink
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.text.Normalizer
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

data class HandwritingRecognitionOutput(
    val rawText: String,
    val correctedText: String,
    val candidates: List<String>,
    val languageTag: String,
    val usedMlKit: Boolean,
)

/**
 * Multilingual auto-correct engine supporting any Unicode script / language
 * (English, Hindi/Devanagari, Hinglish, Spanish, French, German, Portuguese, etc.)
 * via Unicode NFKC normalization, punctuation/case cleanup, multilingual fuzzy
 * Damerau-Levenshtein dictionary correction, and Android's SpellCheckerSession when available.
 */
object TextAutoCorrector {

    private val commonMisspellings: Map<String, String> = mapOf(
        // English high-frequency typos
        "teh" to "the",
        "hte" to "the",
        "adn" to "and",
        "nad" to "and",
        "nadn" to "and",
        "taht" to "that",
        "waht" to "what",
        "whta" to "what",
        "wiht" to "with",
        "whit" to "with",
        "thsi" to "this",
        "tihs" to "this",
        "helo" to "hello",
        "helllo" to "hello",
        "hllo" to "hello",
        "wrld" to "world",
        "wrold" to "world",
        "wolrd" to "world",
        "recieve" to "receive",
        "beleive" to "believe",
        "seperate" to "separate",
        "definately" to "definitely",
        "occured" to "occurred",
        "untill" to "until",
        "becuase" to "because",
        "beacuse" to "because",
        "freind" to "friend",
        "frend" to "friend",
        "im" to "I'm",
        "i'm" to "I'm",
        "dont" to "don't",
        "cant" to "can't",
        "wont" to "won't",
        "didnt" to "didn't",
        "isnt" to "isn't",
        "thx" to "thanks",
        "thanx" to "thanks",
        "pls" to "please",
        "plz" to "please",
        "tommorow" to "tomorrow",
        "tomorow" to "tomorrow",
        "studdy" to "study",
        "notess" to "notes",
        "notebok" to "notebook",
        "skreen" to "screen",
        "drwa" to "draw",
        "drawng" to "drawing",
        "penn" to "pen",
        "wright" to "write",
        "writting" to "writing",
        "langauge" to "language",
        "languge" to "language",
        "autcorect" to "autocorrect",
        "autocorect" to "autocorrect",
        "importnat" to "important",
        "exmaple" to "example",
        "queston" to "question",
        "answr" to "answer",
        "chaper" to "chapter",
        "summry" to "summary",
        // Hindi Devanagari common corrections
        "नमसत" to "नमस्ते",
        "नमसते" to "नमस्ते",
        "धनयवाद" to "धन्यवाद",
        "कपय" to "कृपया",
        "किपय" to "कृपया",
        "सकल" to "स्कूल",
        "परशन" to "प्रश्न",
        "उतर" to "उत्तर",
        "लिख" to "लिखा",
        "पढ" to "पढ़ाई",
        "समझ" to "समझना",
        // Hinglish
        "namste" to "namaste",
        "nmaste" to "namaste",
        "dhanyvad" to "dhanyawad",
        "shukriyaa" to "shukriya",
        "likho" to "likho",
        "kro" to "karo",
        "hein" to "hain",
        // Spanish / French / German
        "holla" to "hola",
        "grasias" to "gracias",
        "buenos" to "buenos",
        "mercii" to "merci",
        "bonjur" to "bonjour",
        "bomjour" to "bonjour",
        "dankke" to "danke",
        "haloo" to "hallo",
        "obrigado" to "obrigado",
    )

    private val coreDictionary: List<String> = listOf(
        // English study & drawing words
        "hello", "world", "notes", "notebook", "study", "screen", "draw", "drawing", "sketch",
        "pencil", "pen", "fountain", "calligraphy", "highlighter", "eraser", "lasso", "ruler",
        "color", "palette", "paper", "grid", "important", "example", "question", "answer",
        "chapter", "summary", "review", "today", "tomorrow", "meeting", "project", "homework",
        "science", "math", "history", "physics", "chemistry", "biology", "english", "language",
        "friend", "share", "export", "save", "clean", "smart", "auto", "correct", "write",
        "please", "thanks", "welcome", "quick", "focus", "timer", "break", "good", "morning",
        "evening", "night", "start", "stop", "lock", "clear", "undo", "redo", "zoom",
        // Hindi Devanagari vocabulary
        "नमस्ते", "धन्यवाद", "कृपया", "स्कूल", "किताब", "अध्याय", "प्रश्न", "उत्तर",
        "परीक्षा", "गणित", "विज्ञान", "इतिहास", "हिंदी", "लेखन", "चित्र", "रंग", "कलम",
        // Hinglish / Hindi Romanized
        "namaste", "dhanyawad", "kya", "kaise", "hai", "hain", "karo", "likho", "padho", "samjho",
        // Spanish
        "hola", "gracias", "por", "favor", "amigo", "nota", "libro", "clase", "escuela", "dibujo",
        // French
        "bonjour", "merci", "ami", "cahier", "dessin", "ecole", "crayon", "couleur", "salut",
        // German
        "hallo", "danke", "bitte", "freund", "schule", "heft", "stift", "farbe", "zeichnen",
    )

    fun autoCorrect(raw: String, languageTag: String = "auto"): String {
        val normalized = Normalizer.normalize(raw.trim(), Normalizer.Form.NFKC)
        if (normalized.isEmpty()) return ""

        // Collapse stray spaces before punctuation & normalize runs of whitespace
        val spaceCleaned = normalized
            .replace(Regex("\\s+"), " ")
            .replace(Regex("\\s+([,.!?;:।])"), "$1")
            .trim()

        val tokens = spaceCleaned.split(" ")
        val correctedTokens = tokens.mapIndexed { idx, token ->
            correctToken(token, isSentenceStart = idx == 0)
        }
        return correctedTokens.joinToString(" ")
    }

    private fun correctToken(token: String, isSentenceStart: Boolean): String {
        if (token.isBlank()) return token
        // Preserve leading/trailing punctuation around word
        val match = Regex("^([\"'(\\[{]*)(.+?)([\"')\\]}.,!?;:।]*)$").find(token) ?: return token
        val prefix = match.groupValues[1]
        val core = match.groupValues[2]
        val suffix = match.groupValues[3]

        if (core.any { it.isDigit() } || core.length <= 1) {
            val single = if (core == "i" && core.length == 1) "I" else core
            return prefix + single + suffix
        }

        val lower = core.lowercase(Locale.ROOT)
        val replacement = commonMisspellings[lower] ?: findBestDictionaryMatch(lower)
        val finalCore = if (replacement != null) {
            matchOriginalCase(core, replacement, isSentenceStart)
        } else {
            if (isSentenceStart && core.first().isLetter() && core.first().isLowerCase() &&
                core.none { it.isUpperCase() }
            ) {
                core.replaceFirstChar { it.uppercaseChar() }
            } else {
                core
            }
        }
        return prefix + finalCore + suffix
    }

    private fun matchOriginalCase(original: String, corrected: String, isSentenceStart: Boolean): String {
        if (corrected == "I'm" || corrected == "I") return corrected
        return when {
            original.all { it.isUpperCase() } -> corrected.uppercase(Locale.ROOT)
            original.firstOrNull()?.isUpperCase() == true || isSentenceStart ->
                corrected.replaceFirstChar { it.uppercaseChar() }
            else -> corrected
        }
    }

    private fun findBestDictionaryMatch(lowerWord: String): String? {
        if (lowerWord.length < 3) return null
        if (coreDictionary.contains(lowerWord)) return lowerWord
        val maxAllowedDist = if (lowerWord.length >= 6) 2 else 1
        var bestWord: String? = null
        var bestDist = maxAllowedDist + 1
        for (candidate in coreDictionary) {
            if (abs(candidate.length - lowerWord.length) > maxAllowedDist) continue
            // Compare only matching scripts (Latin vs Devanagari)
            if (isDevanagari(lowerWord) != isDevanagari(candidate)) continue
            val d = damerauLevenshtein(lowerWord, candidate)
            if (d < bestDist) {
                bestDist = d
                bestWord = candidate
                if (d == 1) break
            }
        }
        return if (bestDist <= maxAllowedDist) bestWord else null
    }

    private fun isDevanagari(s: String): Boolean =
        s.any { it in '\u0900'..'\u097F' }

    fun damerauLevenshtein(a: String, b: String): Int {
        val n = a.length
        val m = b.length
        if (n == 0) return m
        if (m == 0) return n
        val dp = Array(n + 1) { IntArray(m + 1) }
        for (i in 0..n) dp[i][0] = i
        for (j in 0..m) dp[0][j] = j
        for (i in 1..n) {
            for (j in 1..m) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                var best = min(min(dp[i - 1][j] + 1, dp[i][j - 1] + 1), dp[i - 1][j - 1] + cost)
                if (i > 1 && j > 1 && a[i - 1] == b[j - 2] && a[i - 2] == b[j - 1]) {
                    best = min(best, dp[i - 2][j - 2] + cost)
                }
                dp[i][j] = best
            }
        }
        return dp[n][m]
    }
}

class HandwritingAutoCorrectEngine(private val context: Context) {

    private val modelManager: RemoteModelManager by lazy { RemoteModelManager.getInstance() }

    suspend fun recognizeAndAutoCorrect(
        elements: List<DrawingElement.InkStroke>,
        languageTag: String,
        fallbackAppLanguage: AppLanguage = AppLanguage.EN,
    ): HandwritingRecognitionOutput? {
        val rawStrokes = elements
            .filter { !it.isLaser && it.points.isNotEmpty() }
            .map { stroke -> stroke.points.map { it.x to it.y } }
        return recognizePointStrokes(rawStrokes, languageTag, fallbackAppLanguage)
    }

    suspend fun recognizePointStrokes(
        strokes: List<List<Pair<Float, Float>>>,
        languageTag: String,
        fallbackAppLanguage: AppLanguage = AppLanguage.EN,
    ): HandwritingRecognitionOutput? = withContext(Dispatchers.Default) {
        if (strokes.isEmpty()) return@withContext null
        val resolvedTag = resolveLanguageTag(languageTag, fallbackAppLanguage)

        val mlKitCandidates = tryMlKitRecognize(strokes, resolvedTag)
        val candidates = if (mlKitCandidates.isNotEmpty()) {
            mlKitCandidates
        } else {
            val offlineGuess = offlineRecognizeStrokes(strokes)
            if (offlineGuess.isNotBlank()) listOf(offlineGuess) else emptyList()
        }

        val raw = candidates.firstOrNull()?.trim().orEmpty()
        if (raw.isBlank()) return@withContext null

        val osCorrected = tryAndroidSpellChecker(raw, resolvedTag) ?: raw
        val corrected = TextAutoCorrector.autoCorrect(osCorrected, resolvedTag)

        HandwritingRecognitionOutput(
            rawText = raw,
            correctedText = corrected.ifBlank { raw },
            candidates = (listOf(corrected) + candidates).distinct().take(5),
            languageTag = resolvedTag,
            usedMlKit = mlKitCandidates.isNotEmpty()
        )
    }

    private fun resolveLanguageTag(requested: String, appLang: AppLanguage): String {
        val clean = requested.trim()
        if (clean.isNotBlank() && !clean.equals("auto", ignoreCase = true)) {
            return clean
        }
        return when (appLang) {
            AppLanguage.EN -> "en-US"
            AppLanguage.HI -> "hi"
            AppLanguage.ES -> "es"
            AppLanguage.FR -> "fr"
            AppLanguage.DE -> "de"
        }
    }

    private suspend fun tryMlKitRecognize(
        strokes: List<List<Pair<Float, Float>>>,
        languageTag: String,
    ): List<String> {
        return try {
            val identifier = DigitalInkRecognitionModelIdentifier.fromLanguageTag(languageTag)
                ?: DigitalInkRecognitionModelIdentifier.fromLanguageTag("en-US")
                ?: return emptyList()
            val model = DigitalInkRecognitionModel.builder(identifier).build()

            val downloaded = isOrDownloadModel(model)
            if (!downloaded) return emptyList()

            val inkBuilder = Ink.builder()
            var timestamp = 100L
            for (pts in strokes) {
                if (pts.isEmpty()) continue
                val strokeBuilder = Ink.Stroke.builder()
                for ((px, py) in pts) {
                    strokeBuilder.addPoint(Ink.Point.create(px, py, timestamp))
                    timestamp += 12L
                }
                inkBuilder.addStroke(strokeBuilder.build())
            }
            val recognizer = DigitalInkRecognition.getClient(
                DigitalInkRecognizerOptions.builder(model).build()
            )
            val result = withTimeoutOrNull(3500L) {
                suspendCancellableCoroutine { cont ->
                    recognizer.recognize(inkBuilder.build())
                        .addOnSuccessListener { res ->
                            if (cont.isActive) cont.resume(res.candidates.map { it.text })
                        }
                        .addOnFailureListener {
                            if (cont.isActive) cont.resume(emptyList())
                        }
                }
            }.orEmpty()
            recognizer.close()
            result
        } catch (_: Throwable) {
            emptyList()
        }
    }

    private suspend fun isOrDownloadModel(model: DigitalInkRecognitionModel): Boolean {
        val alreadyDownloaded = withTimeoutOrNull(1200L) {
            suspendCancellableCoroutine { cont ->
                modelManager.isModelDownloaded(model)
                    .addOnSuccessListener { ok -> if (cont.isActive) cont.resume(ok) }
                    .addOnFailureListener { if (cont.isActive) cont.resume(false) }
            }
        } ?: false
        if (alreadyDownloaded) return true

        val conditions = DownloadConditions.Builder().build()
        return withTimeoutOrNull(4500L) {
            suspendCancellableCoroutine { cont ->
                modelManager.download(model, conditions)
                    .addOnSuccessListener { if (cont.isActive) cont.resume(true) }
                    .addOnFailureListener { if (cont.isActive) cont.resume(false) }
            }
        } ?: false
    }

    private suspend fun tryAndroidSpellChecker(text: String, languageTag: String): String? {
        return withTimeoutOrNull(900L) {
            withContext(Dispatchers.Main) {
                try {
                    val tsm = context.getSystemService(Context.TEXT_SERVICES_MANAGER_SERVICE) as? TextServicesManager
                        ?: return@withContext null
                    val locale = Locale.forLanguageTag(languageTag)
                    suspendCancellableCoroutine<String?> { cont ->
                        val listener = object : SpellCheckerSession.SpellCheckerSessionListener {
                            override fun onGetSuggestions(results: Array<out SuggestionsInfo>?) {
                                if (!cont.isActive) return
                                val words = text.split(Regex("\\s+")).toMutableList()
                                results?.forEachIndexed { idx, info ->
                                    if (idx in words.indices && info != null && info.suggestionsCount > 0) {
                                        val top = info.getSuggestionAt(0)
                                        if (!top.isNullOrBlank()) words[idx] = top
                                    }
                                }
                                cont.resume(words.joinToString(" "))
                            }

                            override fun onGetSentenceSuggestions(results: Array<out SentenceSuggestionsInfo>?) {
                                if (!cont.isActive) return
                                val ssi = results?.firstOrNull()
                                if (ssi == null || ssi.suggestionsCount == 0) {
                                    cont.resume(null)
                                    return
                                }
                                val sb = StringBuilder(text)
                                // Apply replacements from back to front so offsets remain valid
                                val edits = (0 until ssi.suggestionsCount).mapNotNull { i ->
                                    val info = ssi.getSuggestionsInfoAt(i)
                                    val offset = ssi.getOffsetAt(i)
                                    val len = ssi.getLengthAt(i)
                                    val looksTypo = (info.suggestionsAttributes and SuggestionsInfo.RESULT_ATTR_LOOKS_LIKE_TYPO) != 0
                                    val top = if (info.suggestionsCount > 0) info.getSuggestionAt(0) else null
                                    if (looksTypo && !top.isNullOrBlank() && offset >= 0 && offset + len <= sb.length) {
                                        Triple(offset, len, top)
                                    } else {
                                        null
                                    }
                                }.sortedByDescending { it.first }
                                for ((offset, len, replacement) in edits) {
                                    sb.replace(offset, offset + len, replacement)
                                }
                                cont.resume(sb.toString())
                            }
                        }
                        val session = tsm.newSpellCheckerSession(null, locale, listener, false)
                        if (session == null) {
                            if (cont.isActive) cont.resume(null)
                        } else {
                            session.getSentenceSuggestions(arrayOf(TextInfo(text)), 3)
                            cont.invokeOnCancellation { runCatching { session.close() } }
                        }
                    }
                } catch (_: Throwable) {
                    null
                }
            }
        }
    }

    companion object {
        /**
         * Fast offline geometric stroke classifier fallback used when ML Kit Digital Ink model
         * is still downloading or offline. Groups overlapping strokes into characters and classifies
         * basic Latin glyphs by closure, aspect ratio, stroke count, and directional dominance.
         */
        fun offlineRecognizeStrokes(strokes: List<List<Pair<Float, Float>>>): String {
            if (strokes.isEmpty()) return ""
            data class GlyphCluster(
                val strokes: MutableList<List<Pair<Float, Float>>>,
                var minX: Float,
                var minY: Float,
                var maxX: Float,
                var maxY: Float,
            )

            val sorted = strokes.filter { it.isNotEmpty() }.sortedBy { s -> s.minOf { it.first } }
            if (sorted.isEmpty()) return ""

            val avgHeight = sorted.map { pts ->
                (pts.maxOf { it.second } - pts.minOf { it.second }).coerceAtLeast(12f)
            }.average().toFloat().coerceAtLeast(24f)

            val clusters = mutableListOf<GlyphCluster>()
            for (s in sorted) {
                val sMinX = s.minOf { it.first }
                val sMaxX = s.maxOf { it.first }
                val sMinY = s.minOf { it.second }
                val sMaxY = s.maxOf { it.second }
                val prev = clusters.lastOrNull()
                if (prev != null && sMinX <= prev.maxX + avgHeight * 0.25f &&
                    sMaxX >= prev.minX - avgHeight * 0.25f
                ) {
                    prev.strokes.add(s)
                    prev.minX = min(prev.minX, sMinX)
                    prev.minY = min(prev.minY, sMinY)
                    prev.maxX = max(prev.maxX, sMaxX)
                    prev.maxY = max(prev.maxY, sMaxY)
                } else {
                    clusters.add(GlyphCluster(mutableListOf(s), sMinX, sMinY, sMaxX, sMaxY))
                }
            }

            val sb = StringBuilder()
            clusters.forEachIndexed { idx, cl ->
                if (idx > 0) {
                    val gap = cl.minX - clusters[idx - 1].maxX
                    if (gap > avgHeight * 0.72f) sb.append(' ')
                }
                sb.append(classifyCluster(cl.strokes, cl.minX, cl.minY, cl.maxX, cl.maxY))
            }
            return sb.toString()
        }

        private fun classifyCluster(
            strokes: List<List<Pair<Float, Float>>>,
            minX: Float,
            minY: Float,
            maxX: Float,
            maxY: Float,
        ): Char {
            val w = (maxX - minX).coerceAtLeast(1f)
            val h = (maxY - minY).coerceAtLeast(1f)
            val ratio = w / h
            val firstStroke = strokes.first()
            val start = firstStroke.first()
            val end = firstStroke.last()
            val pathLen = strokes.sumOf { pts ->
                var len = 0.0
                for (i in 1 until pts.size) {
                    len += hypot((pts[i].first - pts[i - 1].first).toDouble(), (pts[i].second - pts[i - 1].second).toDouble())
                }
                len
            }.toFloat()
            val closed = hypot(end.first - start.first, end.second - start.second) < max(w, h) * 0.38f && pathLen > (w + h) * 1.4f

            return when {
                strokes.size >= 3 -> 'H'
                strokes.size == 2 -> {
                    val s2 = strokes[1]
                    val s2H = s2.maxOf { it.second } - s2.minOf { it.second }
                    val s2W = s2.maxOf { it.first } - s2.minOf { it.first }
                    when {
                        s2H < h * 0.25f && s2W < w * 0.4f -> 'i'
                        s2W > s2H * 1.5f -> 't'
                        else -> 'x'
                    }
                }
                closed -> 'o'
                ratio < 0.34f -> 'l'
                ratio > 2.2f -> '-'
                abs(end.second - start.second) < h * 0.25f && start.first < minX + w * 0.45f -> 'u'
                end.first > start.first + w * 0.4f && end.second > minY + h * 0.55f -> 'n'
                start.first > end.first && end.first < minX + w * 0.5f -> 'c'
                else -> {
                    val angle = abs(atan2((end.second - start.second).toDouble(), (end.first - start.first).toDouble()))
                    if (angle < 0.45) 's' else 'a'
                }
            }
        }
    }
}
