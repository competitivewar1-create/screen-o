package com.example.ui.safar

import com.example.data.ssc.SscChapter
import com.example.data.ssc.SscProgressSnapshot
import com.example.data.ssc.SscQuestion
import com.example.data.ssc.SscQuestionBank
import com.example.data.ssc.SscSubject

/**
 * Journey World & 20-question Level builder matching Mera_Safar_Full__6__1a36d4a1.html exactly:
 *  - Groups Polity chapters into the 10 Constitution PARTS dividers
 *  - Splits Science into Biology, Physics, and Chemistry worlds
 *  - Chunks each chapter into 20-question levels (merges final tail < 5 into previous level)
 *  - Preserves exact underlying SscQuestion IDs and p1_ms_stars keys
 */
data class SafarWorld(
    val id: String,
    val title: String,
    val subjectIndex: Int,
    val colorIndex: Int,
    val levels: List<SafarLevel>,
    val totalQuestions: Int,
    val isPyqVault: Boolean = false,
) {
    val dividers: List<String>
        get() = levels.mapNotNull { it.divider.takeIf(String::isNotBlank) }.distinct()
}

data class SafarLevel(
    val id: String,          // matches HTML (subjectName|chapterName|n)
    val levelNumber: Int,    // 1-based across the world
    val partNumber: Int,     // 1-based inside chapter
    val chapterIndex: Int,
    val chapterTitle: String,
    val divider: String,
    val questions: List<SscQuestion>,
)

enum class SafarQuestionStatus { FRESH, WRONG, KNOWN, SEEN }

enum class SafarRoute {
    HOME,
    MAP,
    QUIZ,
    LEVEL_END,
    MORE,
    STUDY_PLAN,
    PROGRESS,
    REVISION_NOTES,
    SAVED_MISTAKES,
    MOCK_SETUP,
    MOCK_EXAM,
    MOCK_REPORT,
    FIXES,
    SEARCH,
    RECALL,
    WEAK_HUB,
    CUSTOM_QUIZ,
    AI_TUTOR,
    MIND_MAP,
    AUDIT,
    FLASHCARDS,
    CHAPTER_READ,
    PYQ_HUB,
}

enum class SafarMainTab(
    val labelHi: String,
    val subtitle: String,
    val tag: String,
) {
    HOME("Home", "Home", "nav_tab_home"),
    SEEKHEIN("Learn", "Chapters", "nav_tab_seekhein"),
    PYQ("PYQ", "Previous Year", "nav_tab_pyq"),
    REVISION("Revision", "Review", "nav_tab_revision"),
    TEST("Test", "Mock", "nav_tab_test"),
}

data class SafarWeakChapterRef(
    val subjectIndex: Int,
    val chapterIndex: Int,
    val subjectName: String,
    val chapterName: String,
    val wrongCount: Int,
)

private val YEAR_REGEX = Regex("\\b(202[0-9]|201[5-9])\\b")

fun extractQuestionYear(q: SscQuestion, subjectName: String = ""): String {
    val sources = listOf(q.currentLink, q.detail, q.topicTag, q.sectionLabel, subjectName)
    for (src in sources) {
        val m = YEAR_REGEX.find(src)
        if (m != null) return m.groupValues[1]
    }
    return ""
}

private val PYQ_MATCH_STOPWORDS = setOf(
    "and", "the", "for", "with", "from", "into", "age", "era", "part", "unit", "chapter",
    "india", "indian", "world", "ancient", "medieval", "modern", "basic", "basics", "types",
    "history", "polity", "geography", "economy", "science", "static", "general", "notes",
    "civilisation", "civilization", "empire", "dynasty", "system", "movement", "act", "acts",
    "और", "एवं", "तथा", "का", "की", "के", "में", "से", "पर", "व", "एक",
    "युग", "काल", "परिचय", "प्रमुख", "इतिहास", "भारत", "भारतीय", "विश्व",
    "प्राचीन", "मध्यकालीन", "आधुनिक", "सभ्यता", "धर्म", "अध्याय", "भाग", "मूल", "बातें",
)

/**
 * Matches PYQ questions relevant to a subject/chapter cleanly without cross-subject leakage.
 */
fun findRelatedPyqsForChapter(
    bank: SscQuestionBank,
    subjectIndex: Int,
    chapter: SscChapter,
    chapterQuestions: List<SscQuestion>,
): List<SscQuestion> {
    val directPyqs = chapterQuestions.filter { it.isPyq }
    if (directPyqs.size >= 5) return directPyqs

    val subj = bank.subjects.getOrNull(subjectIndex)
    val subjName = subj?.name.orEmpty().lowercase()
    val subjEn = subj?.nameEn.orEmpty().lowercase()
    val chName = chapter.name.lowercase()
    val chEn = chapter.nameEn.lowercase()

    // Never allow Computer subjects (e.g. "कंप्यूटर मूल बातें व इतिहास") to leak into GK subjects.
    val pyqSubjects = bank.subjects.filter { ps ->
        if (subj?.isComp == true) ps.isPyqVault || ps.isComp
        else ps.isPyqVault && !ps.isComp
    }
    val matchingSubjIndices = pyqSubjects.filter { ps ->
        val pName = (ps.name + " " + ps.nameEn).lowercase()
        when {
            subj?.isComp == true -> ps.isComp || pName.contains("computer") || pName.contains("कंप्यूटर")
            subjName.contains("राजव्यवस्था") || subjEn.contains("polity") -> pName.contains("राजव्यवस्था") || pName.contains("polity")
            subjName.contains("इतिहास") || subjEn.contains("history") -> pName.contains("इतिहास") || pName.contains("history")
            subjName.contains("भूगोल") || subjEn.contains("geography") -> pName.contains("भूगोल") || pName.contains("geography")
            subjName.contains("अर्थ") || subjEn.contains("econom") -> pName.contains("अर्थ") || pName.contains("econom")
            subjName.contains("पर्यावरण") || subjEn.contains("environ") -> pName.contains("पर्यावरण") || pName.contains("ecology")
            subjName.contains("करेंट") || subjEn.contains("current") -> pName.contains("करेंट") || pName.contains("current")
            subjName.contains("स्टैटिक") || subjEn.contains("static") -> pName.contains("स्टैटिक") || pName.contains("static")
            subjName.contains("जीव") || chName.contains("जीव") || chEn.contains("bio") -> pName.contains("जीव") || pName.contains("biology")
            subjName.contains("भौतिक") || chName.contains("भौतिक") || chEn.contains("phys") -> pName.contains("भौतिक") || pName.contains("physics")
            subjName.contains("रसायन") || chName.contains("रसायन") || chEn.contains("chem") -> pName.contains("रसायन") || pName.contains("chemistry")
            subjName.contains("विज्ञान") || subjEn.contains("science") ->
                pName.contains("जीव") || pName.contains("भौतिक") || pName.contains("रसायन") ||
                    pName.contains("biology") || pName.contains("physics") || pName.contains("chemistry")
            else -> false
        }
    }.map { it.index }.toSet()

    val poolFromMatchingSubjs = matchingSubjIndices.flatMap { si -> bank.bySubject.getOrNull(si).orEmpty() }
    val rawKeywords = (chapter.name + " " + chapter.nameEn)
        .lowercase()
        .split(Regex("[\\s,&/·\\-():]+"))
        .map { it.trim() }
        .filter { it.length >= 3 && it !in PYQ_MATCH_STOPWORDS }
        .distinct()

    val asciiRegexes = rawKeywords
        .filter { kw -> kw.all { it in 'a'..'z' || it in '0'..'9' } }
        .map { kw -> Regex("\\b${Regex.escape(kw)}\\b") }
    val unicodeKeywords = rawKeywords
        .filterNot { kw -> kw.all { it in 'a'..'z' || it in '0'..'9' } }

    val chapterSpecific = if (asciiRegexes.isNotEmpty() || unicodeKeywords.isNotEmpty()) {
        poolFromMatchingSubjs.filter { q ->
            val hay = (q.prompt + " " + q.sectionLabel).lowercase()
            unicodeKeywords.any { kw -> hay.contains(kw) } ||
                asciiRegexes.any { re -> re.containsMatchIn(hay) }
        }
    } else emptyList()

    return (directPyqs + chapterSpecific).distinctBy { it.id }
}

private val POLITY_PARTS: List<Pair<String, List<Int>>> = listOf(
    "प्रस्तावना व परिचय" to listOf(0, 1, 2, 17),
    "भाग 1–2: संघ व नागरिकता" to listOf(3),
    "भाग 3: मौलिक अधिकार" to listOf(4),
    "भाग 4–4A: निदेशक तत्व व कर्तव्य" to listOf(5),
    "भाग 5: संघ" to listOf(6, 7, 8, 12),
    "भाग 6: राज्य" to listOf(9),
    "भाग 9–9A: स्थानीय सरकार" to listOf(13),
    "भाग 11: केंद्र-राज्य संबंध" to listOf(10),
    "भाग 18 व 20: आपातकाल, संशोधन" to listOf(11),
    "निकाय व कानून" to listOf(14, 15, 16),
)

private val SCIENCE_SPLITS = listOf(
    "जीव विज्ञान" to listOf("जीव", "biology", "बायो", "पादप", "जंतु", "कोशिका", "रोग", "विटामिन"),
    "भौतिकी" to listOf("भौतिक", "physics", "बल", "ऊर्जा", "प्रकाश", "ध्वनि", "विद्युत", "चुंबक", "मात्रक"),
    "रसायन विज्ञान" to listOf("रसायन", "chemistry", "अम्ल", "धातु", "परमाणु", "तत्व", "आवर्त", "अभिक्रिया"),
)

fun buildSafarWorlds(bank: SscQuestionBank): List<SafarWorld> {
    val worlds = ArrayList<SafarWorld>(bank.subjects.size + 2)
    var colorCursor = 0

    bank.subjects.forEach { subj ->
        val rawName = subj.name.trim()
        val isPolity = !subj.isPyqVault && rawName.contains("राजव्यवस्था")
        val isScience = !subj.isPyqVault && rawName.contains("विज्ञान") && !rawName.contains("जीव") && !rawName.contains("भौतिक") && !rawName.contains("रसायन")

        if (isScience && subj.chapters.size >= 6) {
            val buckets = SCIENCE_SPLITS.map { (title, _) -> title to mutableListOf<Pair<Int, List<SscQuestion>>>() }
            subj.chapters.forEach { ch ->
                val qs = bank.byChapter.getOrNull(subj.index)?.getOrNull(ch.index).orEmpty()
                if (qs.isEmpty()) return@forEach
                val key = (ch.name + " " + ch.ref + " " + ch.tag).lowercase()
                val idx = SCIENCE_SPLITS.indexOfFirst { (_, words) -> words.any { key.contains(it) } }
                buckets[if (idx >= 0) idx else 0].second.add(ch.index to qs)
            }
            buckets.forEach { (sciTitle, chPairs) ->
                if (chPairs.isEmpty()) return@forEach
                val levels = buildLevelsFromChapters(
                    subjectKey = rawName,
                    subject = subj,
                    chapterSubset = chPairs.map { it.first },
                    bank = bank,
                    dividerMap = emptyMap(),
                )
                if (levels.isNotEmpty()) {
                    worlds.add(
                        SafarWorld(
                            id = "${subj.index}:$sciTitle",
                            title = sciTitle,
                            subjectIndex = subj.index,
                            colorIndex = colorCursor++,
                            levels = levels,
                            totalQuestions = levels.sumOf { it.questions.size },
                            isPyqVault = subj.isPyqVault,
                        )
                    )
                }
            }
        } else {
            val dividerMap = HashMap<Int, String>()
            val orderedChapters = if (isPolity && subj.chapters.size == 18) {
                POLITY_PARTS.flatMap { (divLabel, idxs) ->
                    idxs.forEach { dividerMap[it] = divLabel }
                    idxs
                }
            } else {
                subj.chapters.indices.toList()
            }
            val levels = buildLevelsFromChapters(
                subjectKey = rawName,
                subject = subj,
                chapterSubset = orderedChapters,
                bank = bank,
                dividerMap = dividerMap,
            )
            if (levels.isNotEmpty()) {
                worlds.add(
                    SafarWorld(
                        id = "${subj.index}",
                        title = safarCleanName(rawName),
                        subjectIndex = subj.index,
                        colorIndex = colorCursor++,
                        levels = levels,
                        totalQuestions = levels.sumOf { it.questions.size },
                        isPyqVault = subj.isPyqVault,
                    )
                )
            }
        }
    }
    return worlds
}

private fun buildLevelsFromChapters(
    subjectKey: String,
    subject: SscSubject,
    chapterSubset: List<Int>,
    bank: SscQuestionBank,
    dividerMap: Map<Int, String>,
): List<SafarLevel> {
    val out = ArrayList<SafarLevel>()
    var levelNo = 1
    chapterSubset.forEach { chIdx ->
        val ch = subject.chapters.getOrNull(chIdx) ?: return@forEach
        val qs = bank.byChapter.getOrNull(subject.index)?.getOrNull(chIdx).orEmpty()
        if (qs.isEmpty()) return@forEach
        val chTitle = safarCleanName(ch.name)
        val div = dividerMap[chIdx].orEmpty().ifBlank {
            if (subject.isPyqVault) chTitle else ""
        }

        // Build 1 level per REAL chapter part (topic group) with its exact question count
        if (ch.topics.isNotEmpty()) {
            var part = 1
            val usedIds = HashSet<String>(qs.size)
            ch.topics.forEach { topic ->
                val partQs = topic.questionIds.mapNotNull { qid -> bank.byId[qid] }
                if (partQs.isEmpty()) return@forEach
                partQs.forEach { usedIds.add(it.id) }
                val cleanTopic = safarCleanName(topic.name)
                val levelTitle = when {
                    subject.isPyqVault && cleanTopic.isNotBlank() -> cleanTopic
                    ch.topics.size == 1 -> chTitle
                    cleanTopic.isBlank() || cleanTopic == "पूरा अध्याय" || cleanTopic.equals(chTitle, ignoreCase = true) -> chTitle
                    else -> "$chTitle · $cleanTopic"
                }
                out.add(
                    SafarLevel(
                        id = "$subjectKey|${ch.name}|$part",
                        levelNumber = levelNo++,
                        partNumber = part++,
                        chapterIndex = chIdx,
                        chapterTitle = levelTitle,
                        divider = div,
                        questions = partQs,
                    )
                )
            }
            // Safety: include any chapter questions not referenced in topics so nothing is ever lost
            val leftover = qs.filter { it.id !in usedIds }
            if (leftover.isNotEmpty()) {
                out.add(
                    SafarLevel(
                        id = "$subjectKey|${ch.name}|$part",
                        levelNumber = levelNo++,
                        partNumber = part,
                        chapterIndex = chIdx,
                        chapterTitle = chTitle,
                        divider = div,
                        questions = leftover,
                    )
                )
            }
        } else {
            out.add(
                SafarLevel(
                    id = "$subjectKey|${ch.name}|1",
                    levelNumber = levelNo++,
                    partNumber = 1,
                    chapterIndex = chIdx,
                    chapterTitle = chTitle,
                    divider = div,
                    questions = qs,
                )
            )
        }
    }
    return out
}

fun safarQuestionStatus(qid: String, snap: SscProgressSnapshot): SafarQuestionStatus {
    val mem = snap.memory[qid]
    if (mem != null && mem.wrong > 0 && mem.box < 3) return SafarQuestionStatus.WRONG
    if (qid in snap.known) return SafarQuestionStatus.KNOWN
    if (snap.attempts.containsKey(qid) || mem != null) return SafarQuestionStatus.SEEN
    return SafarQuestionStatus.FRESH
}

fun safarFilterQuestions(
    list: List<SscQuestion>,
    filter: String,
    snap: SscProgressSnapshot,
): List<SscQuestion> = when (filter) {
    "fresh" -> list.filter { safarQuestionStatus(it.id, snap) == SafarQuestionStatus.FRESH }
    "wrong" -> list.filter { safarQuestionStatus(it.id, snap) == SafarQuestionStatus.WRONG }
    "known" -> list.filter { safarQuestionStatus(it.id, snap) == SafarQuestionStatus.KNOWN }
    else -> list
}

/**
 * Derives level stars (0..3) from pre-existing p1_att / p1_mem / p1_know progress
 * so old progress saved before Mera Safar immediately unlocks levels and displays stars.
 */
fun safarDerivedStars(level: SafarLevel, snap: SscProgressSnapshot): Int {
    if (level.questions.isEmpty()) return 0
    var touched = 0
    var okCount = 0
    level.questions.forEach { q ->
        val att = snap.attempts[q.id]
        val mem = snap.memory[q.id]
        val isKnown = q.id in snap.known
        when {
            isKnown -> {
                touched++
                okCount++
            }
            att != null && att.attempts > 0 -> {
                touched++
                if (att.lastOk == 1 || (att.correct > 0 && att.correct >= att.wrong)) okCount++
            }
            mem != null -> {
                touched++
                if (mem.box >= 1) okCount++
            }
        }
    }
    val coverage = touched.toFloat() / level.questions.size.toFloat()
    if (coverage < 0.5f) return 0
    val scorePct = (okCount * 100f) / level.questions.size.toFloat()
    return when {
        scorePct >= 90f -> 3
        scorePct >= 70f -> 2
        scorePct >= 50f -> 1
        else -> 0
    }
}

fun safarEffectiveStarsMap(
    worlds: List<SafarWorld>,
    savedStars: Map<String, Int>,
    snap: SscProgressSnapshot,
): Map<String, Int> {
    val out = HashMap<String, Int>(savedStars.size + 64)
    out.putAll(savedStars)
    worlds.forEach { w ->
        w.levels.forEach { lvl ->
            val prev = out[lvl.id] ?: 0
            if (prev < 3) {
                val derived = safarDerivedStars(lvl, snap)
                if (derived > prev) out[lvl.id] = derived
            }
        }
    }
    return out
}
