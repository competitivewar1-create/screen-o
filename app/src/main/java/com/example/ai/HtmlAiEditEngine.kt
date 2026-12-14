package com.example.ai

import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi

enum class HtmlEditOpType(val wireName: String) {
    REPLACE_EXACT("replace_exact"),
    INSERT_BEFORE("insert_before"),
    INSERT_AFTER("insert_after"),
    DELETE_EXACT("delete_exact"),
    INJECT_STYLE("inject_style"),
    INJECT_SCRIPT("inject_script"),
    PREPEND_BODY("prepend_body"),
    APPEND_BODY("append_body");

    companion object {
        fun fromWire(value: String): HtmlEditOpType {
            val norm = value.trim().lowercase()
            return entries.firstOrNull { it.wireName == norm } ?: INJECT_SCRIPT
        }
    }
}

data class HtmlPatchOp(
    val type: HtmlEditOpType,
    val target: String = "",
    val content: String = "",
    val idHint: String = "",
)

data class HtmlEditPlan(
    val summary: String,
    val mode: String, // "full_rewrite" or "patch_ops"
    val fullHtml: String = "",
    val operations: List<HtmlPatchOp> = emptyList(),
)

@JsonClass(generateAdapter = true)
internal data class HtmlPatchOpDto(
    val type: String? = null,
    val target: String? = null,
    val content: String? = null,
    val idHint: String? = null,
)

@JsonClass(generateAdapter = true)
internal data class HtmlEditPlanDto(
    val summary: String? = null,
    val mode: String? = null,
    val fullHtml: String? = null,
    val operations: List<HtmlPatchOpDto>? = null,
)

data class HtmlPatchResult(
    val updatedHtml: String,
    val appliedCount: Int,
    val failedTargets: List<String>,
)

data class HtmlEditHistoryEntry(
    val label: String,
    val previousHtml: String,
    val timestamp: Long = System.currentTimeMillis(),
)

data class HtmlEditTurn(
    val userPrompt: String,
    val assistantSummary: String,
)

object HtmlAiEditEngine {

    private val moshi: Moshi by lazy { Moshi.Builder().build() }
    private val planAdapter by lazy { moshi.adapter(HtmlEditPlanDto::class.java) }

    private val STOP_WORDS = setOf(
        "the", "and", "for", "with", "that", "this", "from", "into", "make", "change",
        "update", "edit", "html", "css", "page", "file", "karo", "kr", "kro", "mein",
        "me", "ko", "ki", "ka", "ke", "hai", "aur", "bhi", "koi", "kuch", "add", "new",
        "please", "banao", "bana", "do", "de", "skte", "sake", "power", "powerful"
    )

    fun extractPromptKeywords(prompt: String): List<String> {
        return Regex("[\\p{L}\\p{N}_-]{3,}")
            .findAll(prompt.lowercase())
            .map { it.value }
            .filterNot { it in STOP_WORDS }
            .distinct()
            .take(10)
            .toList()
    }

    /**
     * Produces a compact, high-signal representation of ANY HTML file (from tiny 500-byte pages
     * up to multi-megabyte bundled quiz workspaces) without exploding Gemini token limits or
     * dropping critical <style>, <body>, or <script> UI logic.
     */
    fun buildHtmlContextForAi(
        rawHtml: String,
        userPrompt: String,
        consoleErrors: List<String> = emptyList(),
        maxChars: Int = 34_000,
    ): String {
        if (rawHtml.length <= 24_000) {
            return buildString {
                appendLine("FULL_HTML_MODE (file size ${rawHtml.length} chars):")
                if (consoleErrors.isNotEmpty()) {
                    appendLine("RECENT_WEBVIEW_CONSOLE_ERRORS:")
                    consoleErrors.takeLast(8).forEach { appendLine("  - $it") }
                    appendLine()
                }
                append(rawHtml)
            }
        }

        val keywords = extractPromptKeywords(userPrompt)
        val lines = rawHtml.lines()
        val compactedLines = ArrayList<String>(lines.size)
        val keywordHitIndices = LinkedHashSet<Int>()

        lines.forEachIndexed { idx, line ->
            if (keywords.isNotEmpty()) {
                val lower = line.lowercase()
                if (keywords.any { kw -> kw in lower }) {
                    for (offset in -2..2) {
                        val targetIdx = idx + offset
                        if (targetIdx in lines.indices) keywordHitIndices.add(targetIdx)
                    }
                }
            }
            val compact = if (line.length > 1800) {
                val head = line.take(360)
                val tail = line.takeLast(200)
                "/* [COMPACTED_DATA_LINE L${idx + 1}: ${line.length} chars omitted] */ $head /* ... */ $tail"
            } else {
                line
            }
            compactedLines.add(compact)
        }

        val fullCompacted = compactedLines.joinToString("\n")
        val header = buildString {
            appendLine("LARGE_HTML_PATCH_MODE (original size ${rawHtml.length} chars, ${lines.size} lines).")
            appendLine("IMPORTANT: Huge single-line data arrays are compacted as /* [COMPACTED_DATA_LINE ...] */.")
            appendLine("You MUST use mode=\"patch_ops\" (inject_style / inject_script / replace_exact / insert_before / insert_after / prepend_body / append_body) and NEVER return mode=\"full_rewrite\" for large files.")
            if (consoleErrors.isNotEmpty()) {
                appendLine("RECENT_WEBVIEW_CONSOLE_ERRORS:")
                consoleErrors.takeLast(8).forEach { appendLine("  - $it") }
            }
            appendLine()
        }

        val budget = (maxChars - header.length).coerceAtLeast(8_000)
        if (fullCompacted.length <= budget) {
            return header + fullCompacted
        }

        val sb = StringBuilder(header)
        var remaining = budget

        if (keywordHitIndices.isNotEmpty()) {
            sb.appendLine("=== KEYWORD_MATCHED_SECTIONS ===")
            remaining -= 35
            for (idx in keywordHitIndices) {
                val entry = "L${idx + 1}: ${compactedLines[idx]}\n"
                if (entry.length > remaining / 2) break
                sb.append(entry)
                remaining -= entry.length
            }
            sb.appendLine()
        }

        val headBudget = (remaining * 0.48).toInt().coerceAtLeast(3_000)
        val tailBudget = (remaining - headBudget - 120).coerceAtLeast(3_000)
        sb.appendLine("=== HEAD_AND_STYLES_AND_BODY ===")
        sb.appendLine(fullCompacted.take(headBudget))
        sb.appendLine("\n/* ... middle compacted lines omitted to fit budget ... */\n")
        sb.appendLine("=== SCRIPT_LOGIC_AND_DOCUMENT_END ===")
        sb.append(fullCompacted.takeLast(tailBudget))
        return sb.toString()
    }

    fun parseEditPlan(jsonText: String): HtmlEditPlan {
        val dto = planAdapter.fromJson(jsonText)
            ?: throw IllegalStateException("Could not parse HTML edit plan JSON.")
        val summary = dto.summary?.trim()?.takeIf { it.isNotBlank() } ?: "Updated HTML"
        val mode = dto.mode?.trim()?.lowercase()?.ifBlank { "patch_ops" } ?: "patch_ops"
        val fullHtml = dto.fullHtml.orEmpty()
        val ops = dto.operations.orEmpty().map { item ->
            HtmlPatchOp(
                type = HtmlEditOpType.fromWire(item.type ?: "inject_script"),
                target = item.target.orEmpty(),
                content = item.content.orEmpty(),
                idHint = item.idHint.orEmpty()
            )
        }
        return HtmlEditPlan(
            summary = summary,
            mode = mode,
            fullHtml = fullHtml,
            operations = ops
        )
    }

    fun applyEditPlan(originalHtml: String, plan: HtmlEditPlan): HtmlPatchResult {
        if (plan.mode == "full_rewrite" && plan.fullHtml.trim().length >= 20) {
            // Guard against accidental truncation on large HTML workspaces
            if (originalHtml.length > 45_000 && plan.fullHtml.length < originalHtml.length * 0.4) {
                return HtmlPatchResult(
                    updatedHtml = originalHtml,
                    appliedCount = 0,
                    failedTargets = listOf("Refused full_rewrite on large HTML (${originalHtml.length} chars) to prevent data loss.")
                )
            }
            return HtmlPatchResult(
                updatedHtml = plan.fullHtml,
                appliedCount = 1,
                failedTargets = emptyList()
            )
        }

        var current = originalHtml
        var applied = 0
        val failedTargets = mutableListOf<String>()

        plan.operations.forEachIndexed { idx, op ->
            when (op.type) {
                HtmlEditOpType.REPLACE_EXACT -> {
                    val range = findBestMatchRange(current, op.target)
                    if (range != null) {
                        current = current.substring(0, range.first) + op.content + current.substring(range.last + 1)
                        applied++
                    } else {
                        failedTargets.add(op.target.take(120))
                    }
                }

                HtmlEditOpType.INSERT_BEFORE -> {
                    val range = findBestMatchRange(current, op.target)
                    if (range != null) {
                        current = current.substring(0, range.first) + op.content + "\n" + current.substring(range.first)
                        applied++
                    } else {
                        failedTargets.add(op.target.take(120))
                    }
                }

                HtmlEditOpType.INSERT_AFTER -> {
                    val range = findBestMatchRange(current, op.target)
                    if (range != null) {
                        current = current.substring(0, range.last + 1) + "\n" + op.content + current.substring(range.last + 1)
                        applied++
                    } else {
                        failedTargets.add(op.target.take(120))
                    }
                }

                HtmlEditOpType.DELETE_EXACT -> {
                    val range = findBestMatchRange(current, op.target)
                    if (range != null) {
                        current = current.substring(0, range.first) + current.substring(range.last + 1)
                        applied++
                    } else {
                        failedTargets.add(op.target.take(120))
                    }
                }

                HtmlEditOpType.INJECT_STYLE -> {
                    val css = op.content.trim()
                    if (css.isNotEmpty()) {
                        val safeId = sanitizeId(op.idHint.ifBlank { "gemini-ai-style-$idx" })
                        current = upsertTaggedBlock(
                            html = current,
                            tag = "style",
                            id = safeId,
                            body = css,
                            anchorRegex = Regex("</head>", RegexOption.IGNORE_CASE),
                            fallbackAnchorRegex = Regex("<body[^>]*>", RegexOption.IGNORE_CASE),
                            insertBeforeFallback = true
                        )
                        applied++
                    }
                }

                HtmlEditOpType.INJECT_SCRIPT -> {
                    val js = op.content.trim()
                    if (js.isNotEmpty()) {
                        val safeId = sanitizeId(op.idHint.ifBlank { "gemini-ai-script-$idx" })
                        current = upsertTaggedBlock(
                            html = current,
                            tag = "script",
                            id = safeId,
                            body = js,
                            anchorRegex = Regex("</body>", RegexOption.IGNORE_CASE),
                            fallbackAnchorRegex = Regex("</html>", RegexOption.IGNORE_CASE),
                            insertBeforeFallback = true
                        )
                        applied++
                    }
                }

                HtmlEditOpType.PREPEND_BODY -> {
                    val snippet = op.content.trim()
                    if (snippet.isNotEmpty()) {
                        val bodyOpen = Regex("<body[^>]*>", RegexOption.IGNORE_CASE).find(current)
                        current = if (bodyOpen != null) {
                            val insertAt = bodyOpen.range.last + 1
                            current.substring(0, insertAt) + "\n" + snippet + "\n" + current.substring(insertAt)
                        } else {
                            snippet + "\n" + current
                        }
                        applied++
                    }
                }

                HtmlEditOpType.APPEND_BODY -> {
                    val snippet = op.content.trim()
                    if (snippet.isNotEmpty()) {
                        val bodyClose = Regex("</body>", RegexOption.IGNORE_CASE).find(current)
                        current = if (bodyClose != null) {
                            current.substring(0, bodyClose.range.first) + "\n" + snippet + "\n" + current.substring(bodyClose.range.first)
                        } else {
                            current + "\n" + snippet
                        }
                        applied++
                    }
                }
            }
        }

        return HtmlPatchResult(
            updatedHtml = current,
            appliedCount = applied,
            failedTargets = failedTargets
        )
    }

    private fun sanitizeId(raw: String): String {
        val cleaned = raw.trim().replace(Regex("[^A-Za-z0-9_-]"), "-").trim('-')
        return cleaned.ifBlank { "gemini-ai-block" }
    }

    private fun upsertTaggedBlock(
        html: String,
        tag: String,
        id: String,
        body: String,
        anchorRegex: Regex,
        fallbackAnchorRegex: Regex,
        insertBeforeFallback: Boolean,
    ): String {
        val existingRegex = Regex(
            """<$tag\s+id=["']${Regex.escape(id)}["'][^>]*>[\s\S]*?</$tag>""",
            RegexOption.IGNORE_CASE
        )
        val block = "<$tag id=\"$id\">\n$body\n</$tag>"
        val existingMatch = existingRegex.find(html)
        if (existingMatch != null) {
            return html.substring(0, existingMatch.range.first) + block + html.substring(existingMatch.range.last + 1)
        }
        val primary = anchorRegex.find(html)
        if (primary != null) {
            return html.substring(0, primary.range.first) + "\n" + block + "\n" + html.substring(primary.range.first)
        }
        val fallback = fallbackAnchorRegex.find(html)
        if (fallback != null) {
            val pos = if (insertBeforeFallback) fallback.range.first else fallback.range.last + 1
            return html.substring(0, pos) + "\n" + block + "\n" + html.substring(pos)
        }
        return "$html\n$block"
    }

    internal fun findBestMatchRange(haystack: String, needle: String): IntRange? {
        if (needle.isEmpty()) return null
        val exactIdx = haystack.indexOf(needle)
        if (exactIdx >= 0) {
            return exactIdx until (exactIdx + needle.length)
        }
        // Fallback: flexible whitespace regex ignoring CRLF/indent differences
        val trimmed = needle.trim()
        if (trimmed.length < 4) return null
        val tokens = trimmed.split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (tokens.isEmpty() || tokens.size > 120) return null
        val pattern = tokens.joinToString("\\s+") { Regex.escape(it) }
        val match = runCatching { Regex(pattern).find(haystack) }.getOrNull()
        return match?.range
    }
}
