package com.example.ui.safar

import com.example.data.ssc.SscQuestion
import com.example.data.ssc.SscQuestionBank

/**
 * Recommendation shown on the Quiz End analysis screen for seamless forward progress.
 */
data class SafarNextSuggestion(
    val eyebrow: String,        // "Next Level" | "Next Chapter" | "Next Subject"
    val title: String,
    val subtitle: String,
    val subjectIndex: Int,
    val chapterIndex: Int,
    val worldId: String? = null,
    val levelId: String? = null,
    val questions: List<SscQuestion>,
    val isPyqVault: Boolean = false,
)

/**
 * Resolves the best sequential next level or chapter after completing any quiz:
 *  1. If quiz came from a specific level, suggest the next level in that world (or next world).
 *  2. Otherwise, find the dominant (subjectIndex, chapterIndex) from the finished questions
 *     and advance along that subject's grouped chapter order (e.g. Ancient -> Medieval -> Modern).
 *  3. If finishing the final chapter of a subject, roll smoothly into the next subject.
 */
fun resolveNextQuizSuggestion(
    bank: SscQuestionBank,
    worlds: List<SafarWorld>,
    currentQuestions: List<SscQuestion>,
    sourceLevelId: String? = null,
    sourceWorldId: String? = null,
    lang: String = "bi",
): SafarNextSuggestion? {
    // 1) Explicit level-based progression
    if (!sourceLevelId.isNullOrBlank()) {
        val world = if (!sourceWorldId.isNullOrBlank()) {
            worlds.firstOrNull { it.id == sourceWorldId }
        } else {
            worlds.firstOrNull { w -> w.levels.any { it.id == sourceLevelId } }
        }
        if (world != null) {
            val idx = world.levels.indexOfFirst { it.id == sourceLevelId }
            if (idx >= 0) {
                val nextLvl = world.levels.getOrNull(idx + 1)
                if (nextLvl != null && nextLvl.questions.isNotEmpty()) {
                    val sub = buildString {
                        append(world.title)
                        if (nextLvl.divider.isNotBlank()) append(" · ").append(nextLvl.divider)
                        append(" · Level ").append(nextLvl.levelNumber)
                        append(" · ").append(nextLvl.questions.size).append(" Q")
                    }
                    return SafarNextSuggestion(
                        eyebrow = "Next Level",
                        title = nextLvl.chapterTitle,
                        subtitle = sub,
                        subjectIndex = world.subjectIndex,
                        chapterIndex = nextLvl.chapterIndex,
                        worldId = world.id,
                        levelId = nextLvl.id,
                        questions = nextLvl.questions,
                        isPyqVault = world.isPyqVault,
                    )
                }
                // End of world -> suggest first level of next world of same vault type
                val sameVaultWorlds = worlds.filter { it.isPyqVault == world.isPyqVault && it.levels.isNotEmpty() }
                val wPos = sameVaultWorlds.indexOfFirst { it.id == world.id }
                val nextWorld = sameVaultWorlds.getOrNull(wPos + 1)
                val firstLvl = nextWorld?.levels?.firstOrNull()
                if (nextWorld != null && firstLvl != null && firstLvl.questions.isNotEmpty()) {
                    val sub = buildString {
                        append(nextWorld.title)
                        append(" · Level ").append(firstLvl.levelNumber)
                        append(" · ").append(firstLvl.questions.size).append(" Q")
                    }
                    return SafarNextSuggestion(
                        eyebrow = "Next Subject",
                        title = firstLvl.chapterTitle,
                        subtitle = sub,
                        subjectIndex = nextWorld.subjectIndex,
                        chapterIndex = firstLvl.chapterIndex,
                        worldId = nextWorld.id,
                        levelId = firstLvl.id,
                        questions = firstLvl.questions,
                        isPyqVault = nextWorld.isPyqVault,
                    )
                }
            }
        }
    }

    // 2) Dominant chapter progression following grouped study order
    if (currentQuestions.isEmpty()) return null
    val counts = LinkedHashMap<Pair<Int, Int>, Int>()
    currentQuestions.forEach { q ->
        val key = q.subjectIndex to q.chapterIndex
        counts[key] = (counts[key] ?: 0) + 1
    }
    val dominant = counts.entries.maxByOrNull { it.value }?.key ?: return null
    val subj = bank.subjects.getOrNull(dominant.first) ?: return null

    val orderedWithGroups = buildOrderedChaptersWithGroup(bank, subj)
    val pos = orderedWithGroups.indexOfFirst { it.first.index == dominant.second }

    if (pos >= 0 && pos + 1 < orderedWithGroups.size) {
        val (nextCh, groupLabel, qs) = orderedWithGroups[pos + 1]
        val chTitle = if (lang == "en" && nextCh.nameEn.isNotBlank()) nextCh.nameEn else safarCleanName(nextCh.name)
        val subjLabel = if (lang == "en" && subj.nameEn.isNotBlank()) subj.nameEn else safarCleanName(subj.name)
        val sub = buildString {
            append(subjLabel)
            if (groupLabel.isNotBlank() && !groupLabel.equals(subjLabel, ignoreCase = true)) {
                append(" · ").append(groupLabel)
            }
            append(" · ").append(qs.size).append(" Q")
        }
        return SafarNextSuggestion(
            eyebrow = "Next Chapter",
            title = chTitle,
            subtitle = sub,
            subjectIndex = subj.index,
            chapterIndex = nextCh.index,
            questions = qs,
            isPyqVault = subj.isPyqVault,
        )
    }

    // 3) End of subject -> first chapter of next subject of same type
    val sameTypeSubjs = bank.subjects.filter { it.isPyqVault == subj.isPyqVault && it.questionCount > 0 }
    val sPos = sameTypeSubjs.indexOfFirst { it.index == subj.index }
    val nextSubj = if (sPos >= 0) sameTypeSubjs.getOrNull(sPos + 1) else null
    if (nextSubj != null) {
        val firstEntry = buildOrderedChaptersWithGroup(bank, nextSubj).firstOrNull()
        if (firstEntry != null) {
            val (firstCh, groupLabel, qs) = firstEntry
            val chTitle = if (lang == "en" && firstCh.nameEn.isNotBlank()) firstCh.nameEn else safarCleanName(firstCh.name)
            val subjLabel = if (lang == "en" && nextSubj.nameEn.isNotBlank()) nextSubj.nameEn else safarCleanName(nextSubj.name)
            val sub = buildString {
                append(subjLabel)
                if (groupLabel.isNotBlank() && !groupLabel.equals(subjLabel, ignoreCase = true)) {
                    append(" · ").append(groupLabel)
                }
                append(" · ").append(qs.size).append(" Q")
            }
            return SafarNextSuggestion(
                eyebrow = "Next Subject",
                title = chTitle,
                subtitle = sub,
                subjectIndex = nextSubj.index,
                chapterIndex = firstCh.index,
                questions = qs,
                isPyqVault = nextSubj.isPyqVault,
            )
        }
    }

    return null
}

private fun buildOrderedChaptersWithGroup(
    bank: SscQuestionBank,
    subj: com.example.data.ssc.SscSubject,
): List<Triple<com.example.data.ssc.SscChapter, String, List<SscQuestion>>> {
    val nonEmpty = subj.chapters.mapNotNull { ch ->
        val qs = bank.byChapter.getOrNull(subj.index)?.getOrNull(ch.index).orEmpty()
        if (qs.isEmpty()) null else ch to qs
    }
    if (nonEmpty.isEmpty()) return emptyList()
    val groups = resolveSubjectGroups(
        subj = subj,
        items = nonEmpty,
        chapterOf = { it.first },
        questionsOf = { it.second },
        isSolved = { false },
    )
    return groups.flatMap { grp ->
        grp.items.map { (ch, qs) ->
            Triple(ch, grp.titleHi, qs)
        }
    }
}
