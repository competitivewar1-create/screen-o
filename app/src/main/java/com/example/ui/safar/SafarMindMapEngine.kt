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

data class SubjectOverviewSummary(
    val worldId: String,
    val subjectIndex: Int,
    val title: String,
    val isComp: Boolean,
    val chapterCount: Int,
    val totalQuestions: Int,
    val totalBig: Int,
    val totalFacts: Int,
    val totalExtraQs: Int,
    val weakCount: Int,
    val masteredCount: Int,
    val masteredPct: Int,
    val previewChapters: List<String>,
    val previewKvChips: List<Pair<String, String>>,
)

data class GlobalFactHit(
    val worldId: String,
    val worldTitle: String,
    val chapterTitle: String,
    val isComp: Boolean,
    val colorIndex: Int,
    val node: SplitFactNode,
)

object SafarMindMapEngine {

    private val FILLER_REGEX = Regex(
        "(इसलिए\\s+अन्य\\s+विकल्प\\s+गलत|इसलिए\\s+[^।\\.]+विकल्प\\s+गलत|अतः\\s+अन्य\\s+विकल्प|अन्य\\s+विकल्प|other\\s+options\\s+are\\s+incorrect|therefore\\s+option)",
        RegexOption.IGNORE_CASE,
    )

    private val SPLIT_SENTENCE_REGEX = Regex("[।\\n•|;]+")

    // Include \p{M} so Devanagari vowel matras (ा, ि, ी, ु, ू, े, ै, ो, ौ, ्, ं, ँ) match properly!
    private val KV_REGEX = Regex(
        "^([\\p{L}\\p{M}\\p{N}\\s()/'\"’\\-–]{2,36})\\s*[:=–—]\\s*([\\p{L}\\p{M}\\p{N}\\s(),/'\"’{}+\\-–%\\.]{2,52})$"
    )

    private val REMEMBER_PREFIX = Regex(
        "^(याद\\s*रखें|नोट|टिप|मुख्य\\s*बात|महत्वपूर्ण|परीक्षा\\s*उपयोगी\\s*बिंदु|सही\\s*उत्तर|Correct\\s*Answer|Remember|Note|Tip)\\s*[:\\-–—]?\\s*",
        RegexOption.IGNORE_CASE,
    )

    private val LEADING_DECOR = Regex("^[\\s\\-*▪▸►📌💡⚡✓•✅🔥⭐🎯🔹🔸]+")

    private val NOISE_KEYS = setOf(
        "सही उत्तर", "उत्तर", "correct answer", "answer", "note", "नोट",
        "tip", "टिप", "याद रखें", "remember", "अन्य विकल्प", "मूल प्रश्न",
        "व्याख्या", "explanation", "परीक्षा उपयोगी बिंदु", "exam point",
        "example", "उदाहरण", "विशेष", "मुख्य बिंदु", "key point", "defeated",
        "title", "hint", "detail", "extra", "question", "प्रश्न",
    )

    private data class CachedParsedQ(
        val facts: List<String>,
        val kvPairs: List<Pair<String, String>>,
        val isBig: Boolean,
    )

    private val parsedCache = HashMap<String, CachedParsedQ>(12_000)

    private fun parseQuestion(q: SscQuestion): CachedParsedQ {
        parsedCache[q.id]?.let { return it }
        val facts = extractFacts(q)
        val kv = extractKvPairs(facts, q)
        val isBig = isBigQuestion(q) || facts.size >= 3
        val parsed = CachedParsedQ(facts = facts, kvPairs = kv, isBig = isBig)
        synchronized(parsedCache) {
            if (parsedCache.size > 16_000) parsedCache.clear()
            parsedCache[q.id] = parsed
        }
        return parsed
    }

    fun isBigQuestion(q: SscQuestion): Boolean {
        val totalLen = q.prompt.length + q.explanation.length + q.detail.length + q.extra.length
        return totalLen >= 180 || q.detail.length >= 100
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
        val out = ArrayList<String>(7)
        val ansLow = q.correctAnswer.lowercase().trim()

        val chunks = raw.split(SPLIT_SENTENCE_REGEX)
        for (chunk in chunks) {
            val cleaned = chunk
                .replace(LEADING_DECOR, "")
                .replace(REMEMBER_PREFIX, "")
                .trim()
                .trimEnd('.', '।', ',', ';')
            if (cleaned.length < 8) continue
            if (FILLER_REGEX.containsMatchIn(cleaned)) continue
            val norm = cleaned.lowercase().replace(Regex("\\s+"), " ")
            if (norm == ansLow || norm == "correct answer" || norm == "सही उत्तर") continue
            if (seen.add(norm)) {
                out.add(cleaned)
            }
            if (out.size >= 7) break
        }
        return out
    }

    /**
     * Extracts crisp key -> value pairs for Hindi (with matras) & English across ALL 20 subjects.
     * E.g., "कैबिनेट मिशन योजना" -> "1946", "अनुच्छेद 32" -> "संवैधानिक उपचार", "Ctrl + C" -> "Copy".
     */
    fun extractKvPairs(facts: List<String>, q: SscQuestion): List<Pair<String, String>> {
        val pairs = ArrayList<Pair<String, String>>(6)
        val seenKeys = HashSet<String>()
        val ansLow = q.correctAnswer.lowercase().trim()

        for (fact in facts) {
            // Handle "A = B, C = D" style inline lists when safe
            val subParts = if (fact.count { it == '=' } >= 2 || (fact.contains(":") && fact.count { it == ',' } in 1..4 && fact.length < 130)) {
                fact.split(",")
            } else {
                listOf(fact)
            }
            for (part in subParts) {
                val trimmed = part.replace(LEADING_DECOR, "").trim()
                // Support arrow split "concept → meaning" when concise
                val arrowIdx = trimmed.indexOf('→')
                val (rawKey, rawVal) = if (arrowIdx in 3..34 && trimmed.length - arrowIdx in 3..52 && !trimmed.contains("सही उत्तर")) {
                    trimmed.substring(0, arrowIdx) to trimmed.substring(arrowIdx + 1)
                } else {
                    val m = KV_REGEX.find(trimmed) ?: continue
                    m.groupValues[1] to m.groupValues[2]
                }
                val key = rawKey.trim().trim('"', '\'', '“', '”', '‘', '’', '(', ')')
                val value = rawVal.trim().trim('"', '\'', '“', '”', '‘', '’', '.', '।')
                if (key.length !in 2..34 || value.length !in 2..48) continue
                val kNorm = key.lowercase().replace(Regex("\\s+"), " ")
                if (kNorm in NOISE_KEYS) continue
                if (kNorm.startsWith("सही उत्तर") || kNorm.startsWith("correct answer") || kNorm.startsWith("मूल सवाल")) continue
                if (kNorm == value.lowercase()) continue
                if (value.lowercase() == ansLow && key.length < 4) continue
                if (seenKeys.add(kNorm)) {
                    pairs.add(key to value)
                }
            }
        }
        return pairs.take(4)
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
                if (v.length in 2..42) valuePool.add(v)
            }
        }
        chapterQuestions.forEach { q ->
            val ans = q.correctAnswer.trim()
            if (ans.length in 2..42) valuePool.add(ans)
        }
        val poolList = valuePool.toList()
        if (poolList.size < 4) return emptyList()

        val seenPrompts = HashSet<String>()
        val extraOut = ArrayList<SscQuestion>()

        for ((idx, triple) in allPairs.withIndex()) {
            val (key, value, node) = triple
            val promptNorm = key.lowercase()
            if (!seenPrompts.add(promptNorm)) continue
            if (value.length !in 2..46) continue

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

    /**
     * Fast overview summaries for ALL worlds (all 20 subjects / 22 worlds including Science split & Computer).
     */
    fun buildAllOverviews(
        worlds: List<SafarWorld>,
        bank: SscQuestionBank,
        snap: SscProgressSnapshot,
    ): List<SubjectOverviewSummary> {
        return worlds.map { world ->
            val isComp = bank.subjects.getOrNull(world.subjectIndex)?.isComp == true
            val groupedByChapter = world.levels.groupBy { it.chapterIndex }
            var totalQs = 0
            var totalBig = 0
            var totalFacts = 0
            var totalExtraEst = 0
            var weakCount = 0
            var masteredCount = 0
            val previewKv = LinkedHashMap<String, String>()

            groupedByChapter.values.forEach { lvls ->
                val qs = lvls.flatMap { it.questions }
                if (qs.isEmpty()) return@forEach
                val chPairs = HashSet<String>()
                val chValues = HashSet<String>()
                qs.forEach { q ->
                    totalQs++
                    val mem = snap.memory[q.id]
                    if (mem != null && mem.wrong > 0 && mem.box < 3) weakCount++
                    if (q.id in snap.known || (mem != null && mem.box >= 3)) masteredCount++
                    val parsed = parseQuestion(q)
                    if (parsed.isBig) totalBig++
                    totalFacts += parsed.facts.size.coerceAtLeast(1)
                    val ans = q.correctAnswer.trim()
                    if (ans.length in 2..42) chValues.add(ans.lowercase())
                    parsed.kvPairs.forEach { (k, v) ->
                        chPairs.add(k.lowercase())
                        if (v.length in 2..42) chValues.add(v.lowercase())
                        if (previewKv.size < 4) previewKv.putIfAbsent(k, v)
                    }
                }
                if (chValues.size >= 4) {
                    totalExtraEst += chPairs.size.coerceAtMost(25)
                }
            }

            val previewChapters = groupedByChapter.values
                .mapNotNull { it.firstOrNull()?.chapterTitle }
                .take(4)

            SubjectOverviewSummary(
                worldId = world.id,
                subjectIndex = world.subjectIndex,
                title = world.title,
                isComp = isComp,
                chapterCount = groupedByChapter.size,
                totalQuestions = totalQs,
                totalBig = totalBig,
                totalFacts = totalFacts,
                totalExtraQs = totalExtraEst,
                weakCount = weakCount,
                masteredCount = masteredCount,
                masteredPct = if (totalQs > 0) ((masteredCount * 100f) / totalQs.toFloat()).toInt().coerceIn(0, 100) else 0,
                previewChapters = previewChapters,
                previewKvChips = previewKv.entries.map { it.key to it.value },
            )
        }
    }

    /**
     * Cross-subject search across ALL 20 subjects' split facts and prompts.
     */
    fun searchAllSubjects(
        worlds: List<SafarWorld>,
        bank: SscQuestionBank,
        snap: SscProgressSnapshot,
        query: String,
        maxResults: Int = 50,
    ): List<GlobalFactHit> {
        val qLower = query.trim().lowercase()
        if (qLower.length < 2) return emptyList()
        val hits = ArrayList<GlobalFactHit>(maxResults)
        for (world in worlds) {
            val isComp = bank.subjects.getOrNull(world.subjectIndex)?.isComp == true
            for (lvl in world.levels) {
                for (q in lvl.questions) {
                    val parsed = parseQuestion(q)
                    val match = q.prompt.lowercase().contains(qLower) ||
                        q.correctAnswer.lowercase().contains(qLower) ||
                        lvl.chapterTitle.lowercase().contains(qLower) ||
                        parsed.facts.any { it.lowercase().contains(qLower) } ||
                        parsed.kvPairs.any { it.first.lowercase().contains(qLower) || it.second.lowercase().contains(qLower) }
                    if (match) {
                        val mem = snap.memory[q.id]
                        val isWeak = mem != null && mem.wrong > 0 && mem.box < 3
                        hits.add(
                            GlobalFactHit(
                                worldId = world.id,
                                worldTitle = world.title,
                                chapterTitle = lvl.chapterTitle,
                                isComp = isComp,
                                colorIndex = world.colorIndex,
                                node = SplitFactNode(
                                    sourceId = q.id,
                                    prompt = q.prompt,
                                    answer = q.correctAnswer,
                                    facts = parsed.facts,
                                    kvPairs = parsed.kvPairs,
                                    isBig = parsed.isBig,
                                    isWeak = isWeak,
                                ),
                            )
                        )
                        if (hits.size >= maxResults) return hits
                    }
                }
            }
        }
        return hits
    }

    fun buildAllExtraSampleQuiz(
        worlds: List<SafarWorld>,
        limit: Int = 25,
    ): List<SscQuestion> {
        val perWorld = ArrayList<List<SscQuestion>>(worlds.size)
        worlds.forEach { w ->
            val grouped = w.levels.groupBy { it.chapterIndex }
            val worldExtras = ArrayList<SscQuestion>()
            for ((_, lvls) in grouped) {
                val qs = lvls.flatMap { it.questions }
                if (qs.isEmpty()) continue
                val nodes = qs.take(40).map { q ->
                    val parsed = parseQuestion(q)
                    SplitFactNode(q.id, q.prompt, q.correctAnswer, parsed.facts, parsed.kvPairs, parsed.isBig, false)
                }
                worldExtras.addAll(buildExtraQuestions(qs, nodes, lvls.first().chapterTitle).take(4))
                if (worldExtras.size >= 8) break
            }
            if (worldExtras.isNotEmpty()) perWorld.add(worldExtras.shuffled())
        }
        val out = ArrayList<SscQuestion>(limit)
        var round = 0
        while (out.size < limit && round < 10) {
            var added = false
            for (list in perWorld) {
                if (round < list.size) {
                    out.add(list[round])
                    added = true
                    if (out.size >= limit) break
                }
            }
            if (!added) break
            round++
        }
        return out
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

                val parsed = parseQuestion(q)
                if (parsed.isBig) bigCount++
                parsed.kvPairs.forEach { (k, v) -> if (chapterKv.size < 12) chapterKv.putIfAbsent(k, v) }

                factNodes.add(
                    SplitFactNode(
                        sourceId = q.id,
                        prompt = q.prompt,
                        answer = q.correctAnswer,
                        facts = parsed.facts,
                        kvPairs = parsed.kvPairs,
                        isBig = parsed.isBig,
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
