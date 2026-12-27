package com.example.ui.safar

import com.example.data.ssc.AuditedQuestionResult
import com.example.data.ssc.SscQuestion
import com.example.data.ssc.SscQuestionBank

enum class AuditFlag(val label: String, val shortLabel: String) {
    MISSING_OPTION("अधूरे/डुप्लीकेट विकल्प", "Options"),
    WEAK_EXP("कमज़ोर व्याख्या", "Weak Exp"),
    FRAGMENT_PROMPT("अधूरा सवाल (Fragment)", "Fragment Q"),
    MISSING_DETAIL("डिटेल नोट अधूरा", "Detail"),
    MISSING_EN("अंग्रेज़ी अनुवाद नहीं", "No EN"),
    TEXT_ISSUE("टेक्स्ट/फ़ॉर्मैट त्रुटि", "Text"),
}

data class FlaggedQuestionItem(
    val question: SscQuestion,
    val flags: List<AuditFlag>,
    val severity: Int, // higher = fix first
    val audited: AuditedQuestionResult? = null,
)

data class SubjectAuditSummary(
    val subjectIndex: Int,
    val title: String,
    val isComp: Boolean,
    val totalQuestions: Int,
    val perfectQuestions: Int,
    val weakExpCount: Int,
    val fragmentCount: Int,
    val missingOptCount: Int,
    val missingDetailCount: Int,
    val missingEnCount: Int,
    val textIssueCount: Int,
    val aiAuditedCount: Int,
    val errorFixedCount: Int,
    val readinessPct: Int,
)

data class GlobalBankAuditReport(
    val totalQuestions: Int,
    val totalSubjects: Int,
    val overallReadinessPct: Int,
    val totalAiAudited: Int,
    val totalErrorsFixed: Int,
    val totalWeakExp: Int,
    val totalFragments: Int,
    val totalMissingEn: Int,
    val totalMissingOpt: Int,
    val subjectSummaries: List<SubjectAuditSummary>,
)

object SafarQuestionAuditor {

    private val LAZY_EXP_REGEX = Regex("^(सही उत्तर|उत्तर|Correct Answer)\\s*[:\\-]\\s*", RegexOption.IGNORE_CASE)
    private val GENERIC_CA_EXP_REGEX = Regex("सही उत्तर है \\(.*\\)।\\s*ध्यान दें:")
    private val TEXT_GLITCH_REGEX = Regex("fatman|पुस्तक के अनुसार|\\(\\s*बुक\\s*\\)|।\\s*।|undefined|\\bNaN\\b|\\ufffd|\\(p\\.\\s*\\d+", RegexOption.IGNORE_CASE)

    fun evaluateFlags(
        q: SscQuestion,
        hasEn: Boolean,
        audit: AuditedQuestionResult?,
    ): List<AuditFlag> {
        if (audit != null) return emptyList()
        val flags = ArrayList<AuditFlag>(4)

        val normOpts = q.options.map { it.trim().lowercase() }.filter { it.isNotEmpty() }
        if (q.options.size < 4 || normOpts.size != q.options.size || normOpts.toSet().size != normOpts.size) {
            flags.add(AuditFlag.MISSING_OPTION)
        }

        val exp = q.explanation.trim()
        if (exp.isEmpty() || exp.length < 28 || LAZY_EXP_REGEX.containsMatchIn(exp) || GENERIC_CA_EXP_REGEX.containsMatchIn(exp)) {
            flags.add(AuditFlag.WEAK_EXP)
        }

        val p = q.prompt.trim()
        if (p.length < 28 && !p.contains('?') && !p.contains('।')) {
            flags.add(AuditFlag.FRAGMENT_PROMPT)
        }

        val det = q.detail.trim()
        if (det.isEmpty() || det.length < 24) {
            flags.add(AuditFlag.MISSING_DETAIL)
        }

        if (!hasEn) {
            flags.add(AuditFlag.MISSING_EN)
        }

        val fullText = "${q.prompt} ${q.explanation} ${q.detail}"
        if (TEXT_GLITCH_REGEX.containsMatchIn(fullText)) {
            flags.add(AuditFlag.TEXT_ISSUE)
        }

        return flags
    }

    fun severityOf(flags: List<AuditFlag>): Int {
        var score = 0
        for (f in flags) {
            score += when (f) {
                AuditFlag.MISSING_OPTION -> 50
                AuditFlag.TEXT_ISSUE -> 40
                AuditFlag.WEAK_EXP -> 30
                AuditFlag.FRAGMENT_PROMPT -> 22
                AuditFlag.MISSING_DETAIL -> 12
                AuditFlag.MISSING_EN -> 6
            }
        }
        return score
    }

    fun buildGlobalReport(
        bank: SscQuestionBank,
        auditedMap: Map<String, AuditedQuestionResult>,
    ): GlobalBankAuditReport {
        val summaries = ArrayList<SubjectAuditSummary>(bank.subjects.size)
        var totalQ = 0
        var totalAi = 0
        var totalFixed = 0
        var totalWeak = 0
        var totalFrag = 0
        var totalNoEn = 0
        var totalMissOpt = 0
        var weightedScoreSum = 0.0

        bank.subjects.forEachIndexed { si, subj ->
            val qs = bank.bySubject.getOrNull(si).orEmpty()
            var weakC = 0
            var fragC = 0
            var optC = 0
            var detC = 0
            var enC = 0
            var txtC = 0
            var aiC = 0
            var fixC = 0
            var perfectC = 0
            var qScoreSum = 0.0

            for (q in qs) {
                val aud = auditedMap[q.id]
                if (aud != null) {
                    aiC++
                    if (aud.verdict == "fixed_error") fixC++
                    perfectC++
                    qScoreSum += 100.0
                    continue
                }
                val hasEn = bank.englishMap.containsKey(q.id)
                val flags = evaluateFlags(q, hasEn, null)
                if (AuditFlag.WEAK_EXP in flags) weakC++
                if (AuditFlag.FRAGMENT_PROMPT in flags) fragC++
                if (AuditFlag.MISSING_OPTION in flags) optC++
                if (AuditFlag.MISSING_DETAIL in flags) detC++
                if (AuditFlag.MISSING_EN in flags) enC++
                if (AuditFlag.TEXT_ISSUE in flags) txtC++

                // Quality score per question (0..100) — English missing is soft (-8), weak exp (-28), fragment (-18), missing opt (-45)
                var score = 100.0
                if (AuditFlag.MISSING_OPTION in flags) score -= 45.0
                if (AuditFlag.TEXT_ISSUE in flags) score -= 35.0
                if (AuditFlag.WEAK_EXP in flags) score -= 28.0
                if (AuditFlag.FRAGMENT_PROMPT in flags) score -= 18.0
                if (AuditFlag.MISSING_DETAIL in flags) score -= 10.0
                if (AuditFlag.MISSING_EN in flags) score -= 8.0
                val clamped = score.coerceIn(0.0, 100.0)
                qScoreSum += clamped
                if (flags.none { it != AuditFlag.MISSING_EN }) perfectC++
            }

            val pct = if (qs.isEmpty()) 100 else (qScoreSum / qs.size).toInt().coerceIn(0, 100)
            totalQ += qs.size
            totalAi += aiC
            totalFixed += fixC
            totalWeak += weakC
            totalFrag += fragC
            totalNoEn += enC
            totalMissOpt += optC
            weightedScoreSum += qScoreSum

            summaries.add(
                SubjectAuditSummary(
                    subjectIndex = si,
                    title = subj.name,
                    isComp = subj.isComp,
                    totalQuestions = qs.size,
                    perfectQuestions = perfectC,
                    weakExpCount = weakC,
                    fragmentCount = fragC,
                    missingOptCount = optC,
                    missingDetailCount = detC,
                    missingEnCount = enC,
                    textIssueCount = txtC,
                    aiAuditedCount = aiC,
                    errorFixedCount = fixC,
                    readinessPct = pct,
                )
            )
        }

        val overallPct = if (totalQ == 0) 100 else (weightedScoreSum / totalQ).toInt().coerceIn(0, 100)
        return GlobalBankAuditReport(
            totalQuestions = totalQ,
            totalSubjects = bank.subjects.size,
            overallReadinessPct = overallPct,
            totalAiAudited = totalAi,
            totalErrorsFixed = totalFixed,
            totalWeakExp = totalWeak,
            totalFragments = totalFrag,
            totalMissingEn = totalNoEn,
            totalMissingOpt = totalMissOpt,
            subjectSummaries = summaries,
        )
    }

    fun getFlaggedForSubject(
        bank: SscQuestionBank,
        subjectIndex: Int,
        auditedMap: Map<String, AuditedQuestionResult>,
        filter: AuditFlag? = null,
        showAuditedOnly: Boolean = false,
        maxItems: Int = 80,
    ): List<FlaggedQuestionItem> {
        val qs = bank.bySubject.getOrNull(subjectIndex).orEmpty()
        if (showAuditedOnly) {
            return qs.mapNotNull { q ->
                val aud = auditedMap[q.id] ?: return@mapNotNull null
                FlaggedQuestionItem(q, emptyList(), 0, aud)
            }.sortedByDescending { it.audited?.auditedAt ?: 0L }.take(maxItems)
        }
        val items = ArrayList<FlaggedQuestionItem>(qs.size.coerceAtMost(maxItems * 2))
        for (q in qs) {
            val aud = auditedMap[q.id]
            val flags = evaluateFlags(q, bank.englishMap.containsKey(q.id), aud)
            if (filter != null && filter !in flags) continue
            if (filter == null && flags.isEmpty()) continue
            items.add(FlaggedQuestionItem(q, flags, severityOf(flags), aud))
        }
        return items.sortedByDescending { it.severity }.take(maxItems)
    }
}
