package com.example.platform

import androidx.compose.ui.geometry.Offset
import com.example.model.DrawingElement
import com.example.model.ShapeType
import com.example.model.ToolbarItemId
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

enum class FeatureStatus(val label: String) {
    IMPLEMENTED("Implemented"),
    EXPERIMENTAL("Experimental"),
    PLANNED_CLOUD("Planned / Cloud"),
}

data class FeatureFlags(
    val strokeSmoothingEnabled: Boolean = true,
    val pressureSensitivityEnabled: Boolean = true,
    val autoShapeRecognitionEnabled: Boolean = true,
    val gradientInkEnabled: Boolean = true,
    val penBoxToolbarEnabled: Boolean = true,
    val offlineAiAssistantEnabled: Boolean = true,
    val autoVersionHistoryEnabled: Boolean = true,
)

data class FeatureCapability(
    val id: String,
    val title: String,
    val description: String,
    val category: String,
    val status: FeatureStatus,
    val requiresPro: Boolean = false,
    val flagKey: String? = null,
)

data class ModularToolDescriptor(
    val id: ToolbarItemId,
    val category: String,
    val requiresPro: Boolean,
    val supportsOverlay: Boolean = true,
    val supportsWhiteboard: Boolean = true,
)

object ModularToolRegistry {
    val allDescriptors: List<ModularToolDescriptor> = ToolbarItemId.entries.map { id ->
        val category = when (id) {
            ToolbarItemId.PEN, ToolbarItemId.FOUNTAIN, ToolbarItemId.CALLIGRAPHY, ToolbarItemId.PENCIL, ToolbarItemId.PALETTE -> "Pen Box"
            ToolbarItemId.HIGHLIGHTER, ToolbarItemId.ERASER, ToolbarItemId.PIXEL_ERASER, ToolbarItemId.CLEAR_ALL -> "Ink & Erase"
            ToolbarItemId.LINE, ToolbarItemId.ARROW, ToolbarItemId.DOUBLE_ARROW, ToolbarItemId.RECT, ToolbarItemId.CIRCLE -> "Shapes"
            ToolbarItemId.TEXT, ToolbarItemId.LASSO, ToolbarItemId.STICKERS, ToolbarItemId.AUTO_CORRECT -> "Smart Tools"
            ToolbarItemId.LASER, ToolbarItemId.RAINBOW_LASER -> "Laser"
            ToolbarItemId.PAPER, ToolbarItemId.RULER -> "Paper & Guides"
            else -> "Overlay Actions"
        }
        val proOnly = id in setOf(
            ToolbarItemId.FOUNTAIN,
            ToolbarItemId.CALLIGRAPHY,
            ToolbarItemId.PENCIL,
            ToolbarItemId.RULER,
            ToolbarItemId.TIMER,
        )
        ModularToolDescriptor(id = id, category = category, requiresPro = proOnly)
    }

    fun filterForTier(isPremium: Boolean): List<ModularToolDescriptor> =
        if (isPremium) allDescriptors else allDescriptors.filterNot { it.requiresPro }
}

object FeatureRegistry {
    val capabilities: List<FeatureCapability> = listOf(
        // Implemented Core & Pro
        FeatureCapability(
            id = "pen_box_overlay",
            title = "All-Visible Pen Box Floating Bar",
            description = "Transparent Pen Box overlay with illustrated nibs, direct color grid & 3 thickness dots.",
            category = "Overlay",
            status = FeatureStatus.IMPLEMENTED,
            requiresPro = false,
            flagKey = "penBoxToolbarEnabled"
        ),
        FeatureCapability(
            id = "unlimited_nibs_patterns",
            title = "Fountain, Calligraphy, Pencil & Gradient Ink",
            description = "Velocity/pressure nibs, solid/dashed/dotted strokes & dual-color gradient ink blends.",
            category = "Drawing Engine",
            status = FeatureStatus.IMPLEMENTED,
            requiresPro = true,
            flagKey = "gradientInkEnabled"
        ),
        FeatureCapability(
            id = "any_lang_autocorrect",
            title = "Multilingual Handwriting Auto-Correct",
            description = "On-device ML Kit digital ink recognition + dictionary spell correction in 11 languages.",
            category = "AI Ink",
            status = FeatureStatus.IMPLEMENTED,
            requiresPro = false
        ),
        FeatureCapability(
            id = "svg_vector_export",
            title = "SVG Vector Export & PNG / PDF Export",
            description = "Export scalable crisp SVG vectors, transparent PNG artwork, and multi-page PDFs.",
            category = "Export",
            status = FeatureStatus.IMPLEMENTED,
            requiresPro = false
        ),
        FeatureCapability(
            id = "pdf_studio_pro",
            title = "PDF Merge, Split Range & Page Reorder",
            description = "Annotate PDFs, reorder pages, split page ranges, and merge two PDFs directly on device.",
            category = "PDF Studio",
            status = FeatureStatus.IMPLEMENTED,
            requiresPro = true
        ),
        FeatureCapability(
            id = "notebook_folders_merge",
            title = "Smart Notebooks, Folders & Folder PDF Merge",
            description = "Organize multi-page notebooks in folders with Cornell, Music, Isometric & Blueprint paper.",
            category = "Notebooks",
            status = FeatureStatus.IMPLEMENTED,
            requiresPro = true
        ),
        FeatureCapability(
            id = "version_history_backup",
            title = "Document Version History & Full JSON Backup",
            description = "Room v4 automatic snapshot recovery, offline full-text search & full JSON import/export.",
            category = "Reliability",
            status = FeatureStatus.IMPLEMENTED,
            requiresPro = false,
            flagKey = "autoVersionHistoryEnabled"
        ),
        FeatureCapability(
            id = "local_collab_export",
            title = "Local Friend Room & CRDT Session Export",
            description = "Drawing-only P2P room sync + exportable conflict-free .screenink.json session files.",
            category = "Collaboration",
            status = FeatureStatus.IMPLEMENTED,
            requiresPro = true
        ),
        // Experimental Local Engines (Toggleable via Feature Flags)
        FeatureCapability(
            id = "auto_shape_snap",
            title = "Freehand Auto-Shape Recognition",
            description = "Detects hand-drawn circles, rectangles, lines, and arrows and offers one-tap beautify.",
            category = "Experimental Engine",
            status = FeatureStatus.EXPERIMENTAL,
            requiresPro = false,
            flagKey = "autoShapeRecognitionEnabled"
        ),
        FeatureCapability(
            id = "pressure_stroke_smoothing",
            title = "Chaikin Stroke Smoothing & Stylus Pressure",
            description = "Adaptive corner smoothing and hardware stylus pressure weighting per stroke.",
            category = "Experimental Engine",
            status = FeatureStatus.EXPERIMENTAL,
            requiresPro = false,
            flagKey = "strokeSmoothingEnabled"
        ),
        FeatureCapability(
            id = "offline_math_summary_ai",
            title = "Offline AI: Math Solver, Summary & Mind Map",
            description = "Evaluate handwritten/typed math equations, extract key note bullets & study outlines offline.",
            category = "On-Device AI",
            status = FeatureStatus.EXPERIMENTAL,
            requiresPro = false,
            flagKey = "offlineAiAssistantEnabled"
        ),
        // Planned Cloud Integrations (Honest status - not configured)
        FeatureCapability(
            id = "cloud_llm_assistant",
            title = "Cloud Generative LLM & Semantic Diagramming",
            description = "Requires external cloud/Firebase AI backend configuration (not connected on this build).",
            category = "Cloud Provider",
            status = FeatureStatus.PLANNED_CLOUD,
            requiresPro = true
        ),
        FeatureCapability(
            id = "cloud_realtime_sync",
            title = "Cross-Device Cloud Sync & Live Internet Rooms",
            description = "Requires external CloudSyncProvider credentials (currently local backup & offline sessions only).",
            category = "Cloud Provider",
            status = FeatureStatus.PLANNED_CLOUD,
            requiresPro = true
        ),
    )

    fun byStatus(status: FeatureStatus): List<FeatureCapability> =
        capabilities.filter { it.status == status }

    fun compatibilityCheck(flag: String, flags: FeatureFlags): Boolean = when (flag) {
        "strokeSmoothingEnabled" -> flags.strokeSmoothingEnabled
        "pressureSensitivityEnabled" -> flags.pressureSensitivityEnabled
        "autoShapeRecognitionEnabled" -> flags.autoShapeRecognitionEnabled
        "gradientInkEnabled" -> flags.gradientInkEnabled
        "penBoxToolbarEnabled" -> flags.penBoxToolbarEnabled
        "offlineAiAssistantEnabled" -> flags.offlineAiAssistantEnabled
        "autoVersionHistoryEnabled" -> flags.autoVersionHistoryEnabled
        else -> true
    }
}

sealed class AiExecutionResult {
    data class Success(val providerName: String, val output: String, val detail: String = "") : AiExecutionResult()
    data class NotConfigured(val providerName: String, val reason: String) : AiExecutionResult()
}

data class RecognizedShapeCandidate(
    val shapeType: ShapeType,
    val start: Offset,
    val end: Offset,
    val confidence: Float,
    val label: String,
)

interface AiProvider {
    val providerId: String
    val displayName: String
    val isConfigured: Boolean
    fun summarize(title: String, lines: List<String>): AiExecutionResult
    fun evaluateMath(expression: String): AiExecutionResult
    fun buildMindMapOutline(title: String, lines: List<String>): AiExecutionResult
}

class UnconfiguredCloudAiProvider : AiProvider {
    override val providerId: String = "cloud_llm_unconfigured"
    override val displayName: String = "Cloud AI Provider"
    override val isConfigured: Boolean = false

    override fun summarize(title: String, lines: List<String>): AiExecutionResult =
        AiExecutionResult.NotConfigured(
            displayName,
            "Cloud AI requires Firebase AI Logic in the Gemini Study Lab. Switch to the On-Device AI Engine for offline tools."
        )

    override fun evaluateMath(expression: String): AiExecutionResult =
        AiExecutionResult.NotConfigured(
            displayName,
            "Cloud AI provider is not configured. Using offline math parser instead."
        )

    override fun buildMindMapOutline(title: String, lines: List<String>): AiExecutionResult =
        AiExecutionResult.NotConfigured(
            displayName,
            "Cloud AI provider is not configured. Use On-Device Mind Map Extractor."
        )
}

object LocalOfflineAiService : AiProvider {
    override val providerId: String = "local_offline_engine"
    override val displayName: String = "ScreenInk On-Device Engine"
    override val isConfigured: Boolean = true

    override fun summarize(title: String, lines: List<String>): AiExecutionResult {
        val cleaned = lines
            .flatMap { it.split(Regex("[\\n.!?;]+")) }
            .map { it.trim() }
            .filter { it.length >= 4 }
            .distinct()

        if (cleaned.isEmpty()) {
            return AiExecutionResult.Success(
                displayName,
                "Add text annotations or auto-corrected handwriting to summarize \"$title\"."
            )
        }

        val freq = mutableMapOf<String, Int>()
        val stopWords = setOf("the", "and", "for", "with", "that", "this", "from", "are", "was", "were", "into", "have", "your")
        cleaned.forEach { sentence ->
            sentence.lowercase()
                .split(Regex("[^\\p{L}\\p{N}]+"))
                .filter { it.length >= 3 && it !in stopWords }
                .forEach { token -> freq[token] = (freq[token] ?: 0) + 1 }
        }

        val ranked = cleaned
            .sortedByDescending { s ->
                val isAction = s.contains("todo", ignoreCase = true) ||
                    s.contains("important", ignoreCase = true) ||
                    s.contains("remember", ignoreCase = true) ||
                    s.contains("exam", ignoreCase = true)
                val keywordScore = s.lowercase()
                    .split(Regex("[^\\p{L}\\p{N}]+"))
                    .sumOf { freq[it] ?: 0 }
                keywordScore + if (isAction) 5 else 0
            }
            .take(5)

        val topKeywords = freq.entries
            .sortedByDescending { it.value }
            .take(5)
            .joinToString(", ") { it.key }

        val bullets = ranked.joinToString("\n") { "• $it" }
        val detail = if (topKeywords.isNotBlank()) "Key Topics: $topKeywords" else "${cleaned.size} notes analyzed offline"
        return AiExecutionResult.Success(displayName, bullets, detail)
    }

    override fun evaluateMath(expression: String): AiExecutionResult {
        val solved = solveMathExpression(expression)
            ?: return AiExecutionResult.Success(
                displayName,
                "Could not parse equation. Try examples like: (24 + 16) * 3, 2^8, sqrt(144), 15% of 200",
                "Local recursive-descent math evaluator"
            )
        return AiExecutionResult.Success(
            providerName = displayName,
            output = solved,
            detail = "Computed offline without internet"
        )
    }

    override fun buildMindMapOutline(title: String, lines: List<String>): AiExecutionResult {
        val cleanTitle = title.ifBlank { "Study Board" }
        val items = lines
            .flatMap { it.lines() }
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinct()

        if (items.isEmpty()) {
            return AiExecutionResult.Success(
                displayName,
                "[$cleanTitle]\n ├─ Write or type key concepts first\n └─ Then generate a structured outline offline"
            )
        }

        val sb = StringBuilder()
        sb.appendLine("🧠 $cleanTitle")
        val grouped = items.chunked(3)
        grouped.forEachIndexed { gIdx, chunk ->
            val branchPrefix = if (gIdx == grouped.lastIndex) "└─" else "├─"
            val branchTitle = chunk.first().take(36)
            sb.appendLine(" $branchPrefix $branchTitle")
            chunk.drop(1).forEachIndexed { cIdx, sub ->
                val childPrefix = if (gIdx == grouped.lastIndex) "   " else "│  "
                val subConnector = if (cIdx == chunk.drop(1).lastIndex) "└─" else "├─"
                sb.appendLine(" $childPrefix $subConnector $sub")
            }
        }
        return AiExecutionResult.Success(
            displayName,
            sb.toString().trimEnd(),
            "${items.size} nodes organized offline"
        )
    }

    /**
     * Evaluates mathematical expressions like `24 * 5`, `(12 + 8) / 4`, `2^8`, `sqrt(144)`, `15% of 200`.
     */
    fun solveMathExpression(rawInput: String): String? {
        var cleaned = rawInput.trim()
            .replace("×", "*")
            .replace("÷", "/")
            .replace("−", "-")
            .replace("=", " ")
            .trim()
        if (cleaned.isBlank()) return null

        val percentMatch = Regex("""(\d+(?:\.\d+)?)\s*%\s*of\s*(\d+(?:\.\d+)?)""", RegexOption.IGNORE_CASE)
            .find(cleaned)
        if (percentMatch != null) {
            val pct = percentMatch.groupValues[1].toDoubleOrNull() ?: return null
            val base = percentMatch.groupValues[2].toDoubleOrNull() ?: return null
            val res = (pct / 100.0) * base
            return "$cleaned = ${formatNumber(res)}"
        }

        cleaned = cleaned.replace(Regex("""\s+"""), "")
        if (cleaned.length > 64) return null

        val parser = MathParser(cleaned)
        val value = runCatching { parser.parse() }.getOrNull() ?: return null
        if (!value.isFinite() || !parser.atEnd()) return null
        return "${rawInput.trim().removeSuffix("=").trim()} = ${formatNumber(value)}"
    }

    private fun formatNumber(v: Double): String {
        val rounded = v.toLong()
        return if (abs(v - rounded.toDouble()) < 1e-9) {
            rounded.toString()
        } else {
            String.format("%.4f", v).trimEnd('0').trimEnd('.')
        }
    }

    private class MathParser(private val s: String) {
        private var pos = 0

        fun atEnd(): Boolean = pos >= s.length

        fun parse(): Double = parseExpression()

        private fun parseExpression(): Double {
            var x = parseTerm()
            while (pos < s.length) {
                when (s[pos]) {
                    '+' -> { pos++; x += parseTerm() }
                    '-' -> { pos++; x -= parseTerm() }
                    else -> break
                }
            }
            return x
        }

        private fun parseTerm(): Double {
            var x = parsePower()
            while (pos < s.length) {
                when (s[pos]) {
                    '*' -> { pos++; x *= parsePower() }
                    '/' -> { pos++; val d = parsePower(); if (d == 0.0) return Double.NaN; x /= d }
                    else -> break
                }
            }
            return x
        }

        private fun parsePower(): Double {
            var x = parseFactor()
            if (pos < s.length && s[pos] == '^') {
                pos++
                x = x.pow(parsePower())
            }
            return x
        }

        private fun parseFactor(): Double {
            if (pos < s.length && s[pos] == '+') { pos++; return parseFactor() }
            if (pos < s.length && s[pos] == '-') { pos++; return -parseFactor() }
            if (pos < s.length && s[pos] == '(') {
                pos++
                val inner = parseExpression()
                if (pos < s.length && s[pos] == ')') pos++
                return inner
            }
            if (s.startsWith("sqrt(", pos, ignoreCase = true)) {
                pos += 5
                val inner = parseExpression()
                if (pos < s.length && s[pos] == ')') pos++
                return if (inner < 0.0) Double.NaN else sqrt(inner)
            }
            if (s.startsWith("sin(", pos, ignoreCase = true)) {
                pos += 4
                val inner = parseExpression()
                if (pos < s.length && s[pos] == ')') pos++
                return sin(Math.toRadians(inner))
            }
            if (s.startsWith("cos(", pos, ignoreCase = true)) {
                pos += 4
                val inner = parseExpression()
                if (pos < s.length && s[pos] == ')') pos++
                return cos(Math.toRadians(inner))
            }
            val start = pos
            while (pos < s.length && (s[pos].isDigit() || s[pos] == '.')) pos++
            if (start == pos) throw IllegalArgumentException("Expected number at $pos")
            var num = s.substring(start, pos).toDouble()
            if (pos < s.length && s[pos] == '%') {
                pos++
                num /= 100.0
            }
            return num
        }
    }

    /**
     * Classifies freehand ink points into straight Line, Arrow, Oval/Circle, or Rectangle.
     */
    fun recognizeDrawnShape(points: List<Offset>): RecognizedShapeCandidate? {
        if (points.size < 6) return null
        val first = points.first()
        val last = points.last()

        val minX = points.minOf { it.x }
        val maxX = points.maxOf { it.x }
        val minY = points.minOf { it.y }
        val maxY = points.maxOf { it.y }
        val w = maxX - minX
        val h = maxY - minY
        val diag = hypot(w, h)
        if (diag < 28f) return null

        var pathLen = 0f
        for (i in 1 until points.size) {
            pathLen += (points[i] - points[i - 1]).getDistance()
        }
        val endDist = (last - first).getDistance()

        // 1. Check Straight Line: path length close to endpoint distance
        if (endDist > diag * 0.72f && pathLen <= endDist * 1.16f) {
            return RecognizedShapeCandidate(
                shapeType = ShapeType.LINE,
                start = first,
                end = last,
                confidence = (endDist / max(1f, pathLen)).coerceIn(0.7f, 0.99f),
                label = "Straight Line"
            )
        }

        // 2. Check Closed Shape (Circle / Oval vs Rectangle)
        val isClosed = endDist <= diag * 0.36f && pathLen > diag * 1.6f
        if (isClosed) {
            val cx = (minX + maxX) / 2f
            val cy = (minY + maxY) / 2f
            val rx = (w / 2f).coerceAtLeast(10f)
            val ry = (h / 2f).coerceAtLeast(10f)

            val radialErrors = points.map { pt ->
                val norm = hypot((pt.x - cx) / rx, (pt.y - cy) / ry)
                abs(norm - 1f)
            }
            val meanRadialErr = radialErrors.average().toFloat()

            val rectEdgeErrors = points.map { pt ->
                val dxEdge = min(abs(pt.x - minX), abs(pt.x - maxX)) / max(1f, w)
                val dyEdge = min(abs(pt.y - minY), abs(pt.y - maxY)) / max(1f, h)
                min(dxEdge, dyEdge)
            }
            val meanRectErr = rectEdgeErrors.average().toFloat()

            return if (meanRadialErr <= meanRectErr && meanRadialErr < 0.24f) {
                val isCircle = abs(w - h) <= max(w, h) * 0.22f
                val side = max(w, h)
                val start = if (isCircle) Offset(cx - side / 2f, cy - side / 2f) else Offset(minX, minY)
                val end = if (isCircle) Offset(cx + side / 2f, cy + side / 2f) else Offset(maxX, maxY)
                RecognizedShapeCandidate(
                    shapeType = ShapeType.OVAL,
                    start = start,
                    end = end,
                    confidence = (1f - meanRadialErr).coerceIn(0.65f, 0.96f),
                    label = if (isCircle) "Circle" else "Oval"
                )
            } else if (meanRectErr < 0.16f) {
                RecognizedShapeCandidate(
                    shapeType = ShapeType.RECTANGLE,
                    start = Offset(minX, minY),
                    end = Offset(maxX, maxY),
                    confidence = (1f - meanRectErr).coerceIn(0.65f, 0.95f),
                    label = "Rectangle"
                )
            } else {
                null
            }
        }

        // 3. Check Arrow heuristic (significant first->final shaft followed by short return stroke head)
        val splitIdx = (points.size * 0.68f).toInt().coerceIn(2, points.lastIndex - 1)
        val tip = points[splitIdx]
        val shaftLen = (tip - first).getDistance()
        if (shaftLen > diag * 0.60f && (last - tip).getDistance() < shaftLen * 0.45f) {
            return RecognizedShapeCandidate(
                shapeType = ShapeType.ARROW,
                start = first,
                end = tip,
                confidence = 0.78f,
                label = "Arrow"
            )
        }

        return null
    }
}

enum class CollaborationRole(val label: String) {
    HOST("Host"),
    EDITOR("Editor"),
    VIEWER("Viewer"),
}

sealed interface CloudSyncStatus {
    data class LocalOnly(val message: String) : CloudSyncStatus
    data class ExportedSession(val pathOrLabel: String, val elementCount: Int) : CloudSyncStatus
}

interface CloudSyncProvider {
    val providerName: String
    val isRemoteConfigured: Boolean
    fun status(): CloudSyncStatus
    fun mergeConflictFree(
        local: List<DrawingElement>,
        remote: List<DrawingElement>,
    ): List<DrawingElement>
}

object LocalOnlyCloudSyncProvider : CloudSyncProvider {
    override val providerName: String = "Local Device Storage & Session Snapshots"
    override val isRemoteConfigured: Boolean = false

    override fun status(): CloudSyncStatus = CloudSyncStatus.LocalOnly(
        "Local-only session sync active. Sign in with Google in Search, Cloud & Gemini AI Lab for Firestore backup."
    )

    override fun mergeConflictFree(
        local: List<DrawingElement>,
        remote: List<DrawingElement>,
    ): List<DrawingElement> {
        val byId = LinkedHashMap<Long, DrawingElement>()
        local.forEach { byId[it.id] = it }
        remote.forEach { r ->
            val existing = byId[r.id]
            if (existing == null) {
                byId[r.id] = r
            } else {
                val existingTime = (existing as? DrawingElement.InkStroke)?.createdAtMs ?: 0L
                val remoteTime = (r as? DrawingElement.InkStroke)?.createdAtMs ?: 0L
                if (remoteTime >= existingTime) {
                    byId[r.id] = r
                }
            }
        }
        return byId.values.toList()
    }
}
