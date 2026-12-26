package com.example.ui.safar

import com.example.data.ssc.SscProgressSnapshot
import com.example.data.ssc.SscQuestion
import com.example.data.ssc.SscQuestionBank
import com.example.data.ssc.SscQuestionBankRepository
import kotlin.math.abs

/**
 * Splits long/multi-fact questions across ALL subjects (Science, Polity, History, Geography, etc.)
 * into clean quick-revision facts, key=value mind-map nodes, and playable 4-option extra MCQs.
 * Zero duplicated asset data: derived deterministically from SscQuestionBank on Dispatchers.Default.
 */
data class SplitFactNode(
    val sourceId: String,
    val prompt: String,
    val answer: String,
    val facts: List<String>,
    val kvPairs: List<Pair<String, String>>,
    val isBig: Boolean,
    val isWeak: Boolean,
)

data class MindMapBranch(
    val key: String,
    val chapterIndex: Int,
    val title: String,
    val divider: String,
    val questionCount: Int,
    val bigCount: Int,
    val weakCount: Int,
    val masteredCount: Int,
    val factNodes: List<SplitFactNode>,
    val extraQuestions: List<SscQuestion>,
    val topKvChips: List<Pair<String, String>>,
) {
    val totalFacts: Int get() = factNodes.sumOf { it.facts.size.coerceAtLeast(1) }
    val masteryPct: Int
        get() = if (questionCount > 0) ((masteredCount * 100f) / questionCount.toFloat()).toInt().coerceIn(0, 100) else 0
}

data class SubjectMindMap(
    val worldId: String,
    val subjectIndex: Int,
    val title: String,
    val totalQuestions: Int,
    val totalBig: Int,
    val totalFacts: Int,
    val totalExtraQs: Int,
    val masteredPct: Int,
    val branches: List<MindMapBranch>,
)

object SafarMindMapEngine {

    private val FILLER_REGEX = Regex(
        "(इसलिए\\s+अन्य\\s+विकल्प\\s+गलत|इसलिए\\s+[^।\\.]+विकल्प\\s+गलत|अतः\\s+अन्य\\s+विकल्प|other\\s+options\\s+are\\s+incorrect|therefore\\s+option)",
        RegexOption.IGNORE_CASE,
    )

    private val SPLIT_SENTENCE_REGEX = Regex("[।\\n•|;]+")

    private val KV_REGEX = Regex("^([\\p{L}\\p{N}\\s()/'\"\\-–]{2,34})\\s*[:=–—]\\s*([\\p{L}\\p{N}\\s(),/'\"+\\-%]{2,48})$")

    private val REMEMBER_PREFIX = Regex("^(याद रखें|नोट|टिप|मुख्य बात|महत्वपूर्ण|Remember|Note|Tip)\\s*[:\\-–]\\s*", RegexOption.IGNORE_CASE)

    fun isBigQuestion(q: SscQuestion): Boolean {
        val totalLen = q.prompt.length + q.explanation.length + q.detail.length + q.extra.length
        return totalLen >= 200 || q.detail.length >= 110
    }

    /**
     * Splits explanation/detail/extra into clean, deduplicated bullet points.
     */
    fun extractFacts(q: SscQuestion): List<String> {
        val raw = listOf(q.explanation, q.detail, q.extra)
            .filter { it.isNotBlank() }
            .joinToString("\n")
        if (raw.isBlank()) return emptyList()

        val seen = HashSet<String>()
        val out = ArrayList<String>(6)

        val chunks = raw.split(SPLIT_SENTENCE_REGEX)
        for (chunk in chunks) {
            val cleaned = chunk
                .replace(REMEMBER_PREFIX, "")
                .replace(Regex("^\\s*[-*▪▸►]+\\s*"), "")
                .trim()
                .trimEnd('.', '।', ',', ';')
            if (cleaned.length < 10) continue
            if (FILLER_REGEX.containsMatchIn(cleaned)) continue
            val norm = cleaned.lowercase().replace(Regex("\\s+"), " ")
            // Skip facts that merely repeat the prompt + answer verbatim
            if (norm == q.correctAnswer.lowercase().trim()) continue
            if (seen.add(norm)) {
                out.add(cleaned)
            }
            if (out.size >= 7) break
        }
        return out
    }

    /**
     * Extracts crisp key -> value pairs (e.g., "साइटो" -> "कोशिका", "42वां संशोधन" -> "1976").
     */
    fun extractKvPairs(facts: List<String>, q: SscQuestion): List<Pair<String, String>> {
        val pairs = ArrayList<Pair<String, String>>(6)
        val seenKeys = HashSet<String>()
        for (fact in facts) {
            // Also split comma-separated "A = B, C = D" snippets inside "याद रखें: ..."
            val subParts = if (fact.contains("=") || fact.contains(":")) fact.split(",") else listOf(fact)
            for (part in subParts) {
                val m = KV_REGEX.find(part.trim()) ?: continue
                val key = m.groupValues[1].trim().trim('"', '\'', '“', '”')
                val value = m.groupValues[2].trim().trim('"', '\'', '“', '”', '.')
                if (key.length !in 2..32 || value.length !in 2..44) continue
                if (key.equals(value, ignoreCase = true)) continue
                val kNorm = key.lowercase()
                if (seenKeys.add(kNorm)) {
                    pairs.add(key to value)
                }
            }
        }
        // Always avoid duplicating the exact main answer pair
        val ansLow = q.correctAnswer.lowercase().trim()
        return pairs.filterNot { it.second.lowercase() == ansLow && it.first.length < 4 }.take(4)
    }

    /**
     * Generates real 4-option Extra Practice MCQs from extracted key-value facts using sibling
     * values from the same chapter as distractors (zero made-up gibberish options).
     */
    fun buildExtraQuestions(
        chapterQuestions: List<SscQuestion>,
        factNodes: List<SplitFactNode>,
        chapterTitle: String,
    ): List<SscQuestion> {
        val sampleQ = chapterQuestions.firstOrNull() ?: return emptyList()
        val allPairs = ArrayList<Triple<String, String, SplitFactNode>>()
        val valuePool = LinkedHashSet<String>()

        factNodes.forEach { node ->
            node.kvPairs.forEach { (k, v) ->
                allPairs.add(Triple(k, v, node))
                if (v.length in 2..38) valuePool.add(v)
            }
        }
        // Also borrow real chapter answers to keep distractors topical and accurate
        chapterQuestions.forEach { q ->
            val ans = q.correctAnswer.trim()
            if (ans.length in 2..38) valuePool.add(ans)
        }
        val poolList = valuePool.toList()
        if (poolList.size < 4) return emptyList()

        val seenPrompts = HashSet<String>()
        val extraOut = ArrayList<SscQuestion>()

        for ((idx, triple) in allPairs.withIndex()) {
            val (key, value, node) = triple
            val promptNorm = key.lowercase()
            if (!seenPrompts.add(promptNorm)) continue
            if (value.length !in 2..44) continue

            val distractors = ArrayList<String>(3)
            val start = abs(key.hashCode() + idx) % poolList.size
            var offset = 0
            while (distractors.size < 3 && offset < poolList.size) {
                val cand = poolList[(start + offset) % poolList.size]
                offset++
                if (!cand.equals(value, ignoreCase = true) && distractors.none { it.equals(cand, ignoreCase = true) }) {
                    distractors.add(cand)
                }
            }
            if (distractors.size < 3) continue

            val extraPrompt = if (key.any { it in '\u0900'..'\u097F' }) {
                "⚡ त्वरित तथ्य ($chapterTitle): \"$key\" का सही संबंध/अर्थ क्या है?"
            } else {
                "⚡ Quick Fact ($chapterTitle): What does \"$key\" match/mean?"
            }
            val options = listOf(value) + distractors
            val qid = "ext_${SscQuestionBankRepository.computeQid(extraPrompt, value)}"
            extraOut.add(
                SscQuestion(
                    id = qid,
                    subjectIndex = sampleQ.subjectIndex,
                    chapterIndex = sampleQ.chapterIndex,
                    subIndex = 0,
                    sectionLabel = "⚡ Extra Fact · $chapterTitle",
                    refLabel = "Split from ${node.sourceId}",
                    prompt = extraPrompt,
                    options = options,
                    explanation = "$key = $value",
                    detail = "मूल सवाल: ${node.prompt} → ${node.answer}",
                    extra = node.facts.firstOrNull().orEmpty(),
                    topicTag = "Quick Fact",
                    pageLabel = "",
                    isPyq = false,
                    isComp = sampleQ.isComp,
                    level = "easy",
                )
            )
            if (extraOut.size >= 25) break
        }
        return extraOut
    }

    fun buildSubjectMindMap(
        world: SafarWorld,
        bank: SscQuestionBank,
        snap: SscProgressSnapshot,
    ): SubjectMindMap {
        val groupedByChapter = world.levels.groupBy { it.chapterIndex }
        val branches = ArrayList<MindMapBranch>(groupedByChapter.size)
        var totalQs = 0
        var totalBig = 0
        var totalFacts = 0
        var totalExtra = 0
        var totalMastered = 0

        groupedByChapter.forEach { (chIdx, lvls) ->
            val firstLvl = lvls.first()
            val qs = lvls.flatMap { it.questions }
            if (qs.isEmpty()) return@forEach

            var bigCount = 0
            var weakCount = 0
            var masteredCount = 0
            val factNodes = ArrayList<SplitFactNode>(qs.size)
            val chapterKv = LinkedHashMap<String, String>()

            qs.forEach { q ->
                val mem = snap.memory[q.id]
                val isWeak = mem != null && mem.wrong > 0 && mem.box < 3
                val isMastered = q.id in snap.known || (mem != null && mem.box >= 3)
                if (isWeak) weakCount++
                if (isMastered) masteredCount++

                val facts = extractFacts(q)
                val kv = extractKvPairs(facts, q)
                val isBig = isBigQuestion(q) || facts.size >= 3
                if (isBig) bigCount++
                kv.forEach { (k, v) -> if (chapterKv.size < 10) chapterKv.putIfAbsent(k, v) }

                factNodes.add(
                    SplitFactNode(
                        sourceId = q.id,
                        prompt = q.prompt,
                        answer = q.correctAnswer,
                        facts = facts,
                        kvPairs = kv,
                        isBig = isBig,
                        isWeak = isWeak,
                    )
                )
            }

            val extras = buildExtraQuestions(qs, factNodes, firstLvl.chapterTitle)
            val branchFactsCount = factNodes.sumOf { it.facts.size.coerceAtLeast(1) }

            totalQs += qs.size
            totalBig += bigCount
            totalFacts += branchFactsCount
            totalExtra += extras.size
            totalMastered += masteredCount

            branches.add(
                MindMapBranch(
                    key = "${world.id}_ch_$chIdx",
                    chapterIndex = chIdx,
                    title = firstLvl.chapterTitle,
                    divider = firstLvl.divider,
                    questionCount = qs.size,
                    bigCount = bigCount,
                    weakCount = weakCount,
                    masteredCount = masteredCount,
                    factNodes = factNodes,
                    extraQuestions = extras,
                    topKvChips = chapterKv.entries.map { it.key to it.value },
                )
            )
        }

        return SubjectMindMap(
            worldId = world.id,
            subjectIndex = world.subjectIndex,
            title = world.title,
            totalQuestions = totalQs,
            totalBig = totalBig,
            totalFacts = totalFacts,
            totalExtraQs = totalExtra,
            masteredPct = if (totalQs > 0) ((totalMastered * 100f) / totalQs.toFloat()).toInt().coerceIn(0, 100) else 0,
            branches = branches,
        )
    }
}
