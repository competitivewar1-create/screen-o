package com.example.ui.ssc

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.ssc.AiExplainCard
import com.example.data.ssc.AiGeneratedMcq
import com.example.ui.theme.StudioSage
import com.example.ui.theme.TerracottaSecondary

/**
 * Compact 48dp-touch-target inline pill for 1-tap live HI <-> EN translation
 * when a question is missing its paired language in the local bank.
 */
@Composable
fun SscTranslatePill(
    label: String,
    isTranslating: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)),
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(999.dp))
            .clickable(enabled = !isTranslating, onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            if (isTranslating) {
                CircularProgressIndicator(
                    modifier = Modifier.size(13.dp),
                    strokeWidth = 1.8.dp,
                    color = MaterialTheme.colorScheme.primary
                )
            } else {
                Icon(
                    imageVector = Icons.Default.Translate,
                    contentDescription = "Translate",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(13.dp)
                )
            }
            Text(
                text = if (isTranslating) "Translating..." else label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
fun SscLevelBadge(level: String, modifier: Modifier = Modifier) {
    val norm = when (level.lowercase()) {
        "easy" -> "easy"
        "hard" -> "hard"
        else -> "mod"
    }
    val (bg, fg, label) = when (norm) {
        "easy" -> Triple(StudioSage.copy(alpha = 0.16f), StudioSage, "● Easy")
        "hard" -> Triple(TerracottaSecondary.copy(alpha = 0.18f), TerracottaSecondary, "● Hard")
        else -> Triple(Color(0xFFF59E0B).copy(alpha = 0.16f), Color(0xFFD97706), "● Mod")
    }
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = bg,
        border = BorderStroke(1.dp, fg.copy(alpha = 0.36f)),
        modifier = modifier
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.ExtraBold,
            color = fg,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
        )
    }
}

/**
 * Always-visible Pre-loaded Quick Explain + 1-tap Deep AI Explain + NTPC 2026 Level Question Upgrader.
 * Every question in the 11,181-question bank displays Level, Why Correct, Concept/Detail,
 * Trick/Smart Hook, Current/2025-26 Exam Link, and Related Chapter Facts instantly offline.
 */
internal fun normExpText(raw: String): String =
    raw.lowercase()
        .replace(Regex("[\\s।.,;:!?—–\\-()\"'“”‘’•·]+"), " ")
        .trim()

internal fun dedupeExplanationDetail(explanation: String, detail: String): String {
    val e = explanation.trim()
    var d = detail.trim()
    if (d.isEmpty()) return ""
    if (e.isNotEmpty()) {
        val eClean = e.trimEnd('।', '.', ' ', '\n', '\t')
        when {
            d.startsWith(e, ignoreCase = true) ->
                d = d.substring(e.length).trimStart('।', '.', ' ', '\n', '\t', '—', '-', '–')
            eClean.isNotEmpty() && d.startsWith(eClean, ignoreCase = true) ->
                d = d.substring(eClean.length).trimStart('।', '.', ' ', '\n', '\t', '—', '-', '–')
        }
        if (d.startsWith("(") && d.endsWith(")")) {
            var depth = 0
            var balancedOuter = true
            for (i in d.indices) {
                if (d[i] == '(') depth++ else if (d[i] == ')') depth--
                if (depth == 0 && i < d.lastIndex) {
                    balancedOuter = false
                    break
                }
            }
            if (balancedOuter) d = d.substring(1, d.length - 1).trim()
        }
        val ne = normExpText(e)
        val nd = normExpText(d)
        if (nd.isEmpty() || (ne.isNotEmpty() && (nd == ne || (nd.length >= 10 && ne.contains(nd))))) {
            return ""
        }
        val parts = d.split(Regex("(?<=[।.!?])\\s+|\\n+")).map(String::trim).filter(String::isNotEmpty)
        if (parts.isNotEmpty()) {
            val np0 = normExpText(parts[0])
            if (np0.length >= 10 && (np0 == ne || ne.contains(np0))) {
                d = parts.drop(1).joinToString(" ").trim()
            }
        }
    }
    val seen = mutableSetOf<String>()
    val kept = mutableListOf<String>()
    for (line in d.split('\n')) {
        val segs = line.split(Regex("(?<=[।.!?])\\s+")).map(String::trim).filter(String::isNotEmpty)
        val keptLine = mutableListOf<String>()
        for (seg in segs) {
            val ns = normExpText(seg)
            if (ns.length >= 14) {
                if (seen.add(ns)) keptLine.add(seg)
            } else {
                keptLine.add(seg)
            }
        }
        if (keptLine.isNotEmpty()) kept.add(keptLine.joinToString(" "))
    }
    return kept.joinToString("\n").trim()
}

internal fun dedupeExplanationExtra(extra: String, explanation: String, detail: String): String {
    val x = extra.trim()
    if (x.isEmpty()) return ""
    val nx = normExpText(x)
    if (nx.isEmpty()) return ""
    val ne = normExpText(explanation)
    val nd = normExpText(detail)
    if ((ne.isNotEmpty() && (nx == ne || (nx.length >= 12 && ne.contains(nx)))) ||
        (nd.isNotEmpty() && (nx == nd || (nx.length >= 12 && nd.contains(nx))))
    ) {
        return ""
    }
    return x
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SscAiExplainPanel(
    qid: String,
    activeDepth: String,
    cachedSimple: AiExplainCard?,
    cachedDeep: AiExplainCard?,
    isLoadingSimple: Boolean,
    isLoadingDeep: Boolean,
    errorMsg: String?,
    onRequestExplain: (depth: String, forceRefresh: Boolean) -> Unit,
    modifier: Modifier = Modifier,
    preloadedExplanation: String = "",
    preloadedDetail: String = "",
    preloadedExtra: String = "",
    correctAnswer: String = "",
    secondaryExplanation: String? = null,
    topicTag: String = "",
    level: String = "mod",
    currentLink: String = "",
    smartHook: String = "",
    relatedFacts: List<Pair<String, String>> = emptyList(),
    onRequestNtpcUpgrade: (() -> Unit)? = null,
    isUpgradingNtpc: Boolean = false,
    ntpcMcq: AiGeneratedMcq? = null,
    ntpcError: String? = null,
    isSavedInQuiz: Boolean = false,
    onSaveToQuiz: (() -> Unit)? = null,
    onRemoveSavedFromQuiz: (() -> Unit)? = null,
) {
    val activeCard = if (activeDepth == "deep") cachedDeep else cachedSimple
    val isLoading = if (activeDepth == "deep") isLoadingDeep else isLoadingSimple
    val cleanDetail = remember(preloadedExplanation, preloadedDetail) {
        dedupeExplanationDetail(preloadedExplanation, preloadedDetail)
    }
    val cleanExtra = remember(preloadedExtra, preloadedExplanation, cleanDetail) {
        dedupeExplanationExtra(preloadedExtra, preloadedExplanation, cleanDetail)
    }
    val hasPreloadedNotes = preloadedExplanation.isNotBlank() || cleanDetail.isNotBlank() ||
        cleanExtra.isNotBlank() || !secondaryExplanation.isNullOrBlank() || correctAnswer.isNotBlank()
    val clipboard = LocalClipboardManager.current
    val showingPreloadedQuick = activeDepth != "deep" && cachedSimple == null && !isLoadingSimple

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.24f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(13.dp),
                verticalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(
                                    if (activeDepth == "deep") MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                                    else StudioSage.copy(alpha = 0.15f)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (activeDepth == "deep") Icons.Default.AutoAwesome else Icons.Default.Lightbulb,
                                contentDescription = "Explain",
                                tint = if (activeDepth == "deep") MaterialTheme.colorScheme.primary else StudioSage,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = when {
                                        activeCard != null && activeCard.conceptTitle.isNotBlank() -> activeCard.conceptTitle
                                        activeDepth == "deep" -> "Deep AI Analysis"
                                        else -> "Quick Explain"
                                    },
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                SscLevelBadge(level = level)
                            }
                            val badgeText = when {
                                activeCard != null -> {
                                    val base = if (activeDepth == "deep") "Gemini Deep AI" else "Gemini Simple AI"
                                    if (activeCard.topicTag.isNotBlank()) "$base • ${activeCard.topicTag}" else base
                                }
                                showingPreloadedQuick && hasPreloadedNotes -> {
                                    if (topicTag.isNotBlank()) "Pre-loaded • $topicTag" else "Pre-loaded • Ready"
                                }
                                else -> "Tap Deep for full AI breakdown"
                            }
                            Text(
                                text = badgeText,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (activeDepth == "deep" || activeCard != null) MaterialTheme.colorScheme.primary else StudioSage,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = {
                                val copyText = if (activeCard != null) {
                                    buildString {
                                        appendLine(activeCard.conceptTitle)
                                        if (activeCard.oneLiner.isNotBlank()) appendLine(activeCard.oneLiner)
                                        if (activeCard.correctReason.isNotBlank()) appendLine(activeCard.correctReason)
                                        if (activeCard.memoryTrick.isNotBlank()) appendLine("Trick: ${activeCard.memoryTrick}")
                                        if (activeCard.examTrap.isNotBlank()) appendLine("Trap: ${activeCard.examTrap}")
                                    }
                                } else {
                                    listOf(
                                        correctAnswer.takeIf(String::isNotBlank)?.let { "Ans: $it" }.orEmpty(),
                                        preloadedExplanation,
                                        cleanDetail,
                                        cleanExtra
                                    ).filter(String::isNotBlank).joinToString("\n")
                                }
                                if (copyText.isNotBlank()) clipboard.setText(AnnotatedString(copyText))
                            },
                            modifier = Modifier.testTag("ai_copy_$qid")
                        ) {
                            Icon(Icons.Default.ContentCopy, contentDescription = "Copy explanation", modifier = Modifier.size(18.dp))
                        }
                        IconButton(
                            onClick = {
                                val target = if (activeDepth == "deep") "deep" else "simple"
                                onRequestExplain(target, true)
                            },
                            modifier = Modifier.testTag("ai_refresh_$qid")
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = "Upgrade or refresh with Gemini AI", modifier = Modifier.size(18.dp))
                        }
                    }
                }

                // Mode Chips: Quick (Pre-loaded), Deep (AI), and NTPC 2026 Level Q
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    FilterChip(
                        selected = activeDepth != "deep",
                        onClick = { onRequestExplain("simple", false) },
                        leadingIcon = {
                            Icon(Icons.Default.Lightbulb, contentDescription = null, modifier = Modifier.size(15.dp))
                        },
                        label = {
                            Text(if (cachedSimple != null) "Simple (AI)" else "Quick (Pre-loaded)")
                        },
                        modifier = Modifier.testTag("ai_depth_simple_$qid")
                    )
                    FilterChip(
                        selected = activeDepth == "deep",
                        onClick = { onRequestExplain("deep", false) },
                        leadingIcon = {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(15.dp))
                        },
                        label = {
                            Text(if (cachedDeep != null) "Deep (Saved)" else "Deep (AI)")
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        ),
                        modifier = Modifier.testTag("ai_depth_deep_$qid")
                    )
                    if (onRequestNtpcUpgrade != null) {
                        FilterChip(
                            selected = ntpcMcq != null,
                            onClick = onRequestNtpcUpgrade,
                            enabled = !isUpgradingNtpc,
                            leadingIcon = {
                                if (isUpgradingNtpc) {
                                    CircularProgressIndicator(modifier = Modifier.size(13.dp), strokeWidth = 1.8.dp)
                                } else {
                                    Icon(Icons.Default.Bolt, contentDescription = null, modifier = Modifier.size(15.dp))
                                }
                            },
                            label = {
                                Text(if (isUpgradingNtpc) "Making..." else "NTPC 2026 Q")
                            },
                            modifier = Modifier.testTag("ai_ntpc_upgrade_$qid")
                        )
                    }
                    if (onSaveToQuiz != null && ntpcMcq != null) {
                        FilterChip(
                            selected = isSavedInQuiz,
                            onClick = {
                                if (isSavedInQuiz && onRemoveSavedFromQuiz != null) onRemoveSavedFromQuiz()
                                else onSaveToQuiz()
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = if (isSavedInQuiz) Icons.Default.CheckCircle else Icons.Default.AutoAwesome,
                                    contentDescription = null,
                                    modifier = Modifier.size(15.dp)
                                )
                            },
                            label = {
                                Text(if (isSavedInQuiz) "Saved in Quiz" else "+ Save to Quiz")
                            },
                            modifier = Modifier.testTag("ai_save_quiz_$qid")
                        )
                    }
                }

                // Loading indicator for Gemini AI
                if (isLoading) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        Text(
                            text = if (activeDepth == "deep") "Deep NTPC breakdown (Options + Trap + Trick) ban raha hai..." else "AI Quick card upgrade ho raha hai...",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Error Box
                AnimatedVisibility(visible = !errorMsg.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = errorMsg.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                            OutlinedButton(onClick = { onRequestExplain(activeDepth, true) }) {
                                Text("Retry AI")
                            }
                        }
                    }
                }

                // Case 1: Instant Pre-loaded Explanation (always visible immediately!)
                if (showingPreloadedQuick) {
                    if (hasPreloadedNotes) {
                        val headline = preloadedExplanation.ifBlank {
                            if (correctAnswer.isNotBlank()) "Sahi uttar: $correctAnswer" else ""
                        }
                        if (headline.isNotBlank()) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = StudioSage.copy(alpha = 0.11f),
                                border = BorderStroke(1.dp, StudioSage.copy(alpha = 0.22f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = headline,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }
                        if (cleanDetail.isNotBlank()) {
                            Text(
                                text = cleanDetail,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        val hookText = cleanExtra.ifBlank { smartHook }
                        if (hookText.isNotBlank()) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = Color(0xFFF59E0B).copy(alpha = 0.11f),
                                border = BorderStroke(1.dp, Color(0xFFF59E0B).copy(alpha = 0.3f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "💡 Trick / Smart Hook: $hookText",
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.padding(9.dp)
                                )
                            }
                        }
                        if (currentLink.isNotBlank()) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = Color(0xFF0EA5E9).copy(alpha = 0.10f),
                                border = BorderStroke(1.dp, Color(0xFF0EA5E9).copy(alpha = 0.28f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "📰 Current / 2025–26 Exam Link: $currentLink",
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.padding(9.dp)
                                )
                            }
                        }
                        if (relatedFacts.isNotEmpty()) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(9.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = "🔗 Related Facts (Same Chapter)",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    relatedFacts.forEach { (fq, fa) ->
                                        Text(
                                            text = "• $fq → $fa",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                        }
                        if (!secondaryExplanation.isNullOrBlank()) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.16f))
                            Text(
                                text = secondaryExplanation,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.9f)
                            )
                        }
                    } else {
                        Text(
                            text = "Tap 'Deep (AI)' above for a full trick, options comparison & exam trap.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Case 2: Gemini AI Card (Simple upgraded OR Deep breakdown)
                if (activeCard != null && !isLoading) {
                    if (activeCard.oneLiner.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = activeCard.oneLiner,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }

                    val showCorrectReason = activeCard.correctReason.isNotBlank() &&
                        normExpText(activeCard.correctReason) != normExpText(activeCard.oneLiner)
                    if (showCorrectReason) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "Kyun sahi hai?",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = StudioSage
                            )
                            Text(
                                text = activeCard.correctReason,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }

                    if (activeCard.optionsBreakdown.isNotEmpty()) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                        Text(
                            text = "Options Breakdown",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            activeCard.optionsBreakdown.forEach { opt ->
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (opt.isCorrect) {
                                        StudioSage.copy(alpha = 0.12f)
                                    } else {
                                        MaterialTheme.colorScheme.surface.copy(alpha = 0.85f)
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(8.dp),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.Top
                                    ) {
                                        Icon(
                                            imageVector = if (opt.isCorrect) Icons.Default.CheckCircle else Icons.Default.Cancel,
                                            contentDescription = if (opt.isCorrect) "Correct option" else "Wrong option",
                                            tint = if (opt.isCorrect) StudioSage else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier
                                                .padding(top = 2.dp)
                                                .size(16.dp)
                                        )
                                        Column {
                                            Text(
                                                text = opt.option,
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold
                                            )
                                            if (opt.why.isNotBlank()) {
                                                Text(
                                                    text = opt.why,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (activeCard.memoryTrick.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Icon(
                                    Icons.Default.Lightbulb,
                                    contentDescription = "Memory trick",
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Column {
                                    Text("Memory Trick", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                    Text(activeCard.memoryTrick, style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }

                    if (activeCard.examTrap.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = TerracottaSecondary.copy(alpha = 0.14f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Icon(
                                    Icons.Default.Warning,
                                    contentDescription = "Exam trap",
                                    tint = TerracottaSecondary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Column {
                                    Text("NTPC Exam Trap", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = TerracottaSecondary)
                                    Text(activeCard.examTrap, style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }

                    if (activeCard.bonusFacts.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text("Extra High-Yield Facts", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                            activeCard.bonusFacts.forEach { fact ->
                                Text("• $fact", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                    Spacer(Modifier.height(2.dp))
                }

                // NTPC Upgrade Error
                AnimatedVisibility(visible = !ntpcError.isNullOrBlank()) {
                    Text(
                        text = "NTPC 2026 Q error: ${ntpcError.orEmpty()}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                // Interactive NTPC 2026 Upgraded Challenge Question (Statement I/II, Assertion-Reason, Exception)
                AnimatedVisibility(visible = ntpcMcq != null) {
                    if (ntpcMcq != null) {
                        NtpcChallengeMiniCard(
                            qid = qid,
                            mcq = ntpcMcq,
                            isSavedInQuiz = isSavedInQuiz,
                            onSaveToQuiz = onSaveToQuiz,
                            onRemoveSavedFromQuiz = onRemoveSavedFromQuiz,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun NtpcChallengeMiniCard(
    qid: String,
    mcq: AiGeneratedMcq,
    isSavedInQuiz: Boolean = false,
    onSaveToQuiz: (() -> Unit)? = null,
    onRemoveSavedFromQuiz: (() -> Unit)? = null,
) {
    val shuffledOrder = remember(qid, mcq.prompt) {
        mcq.options.indices.shuffled()
    }
    var selectedOrig by remember(qid, mcq.prompt) { mutableIntStateOf(-1) }
    val answered = selectedOrig >= 0

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.2.dp, TerracottaSecondary.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(Icons.Default.Bolt, contentDescription = null, tint = TerracottaSecondary, modifier = Modifier.size(16.dp))
                Text(
                    text = "NTPC 2026 Level Challenge • ${mcq.diff}",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = TerracottaSecondary
                )
            }
            Text(
                text = mcq.prompt,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold
            )
            shuffledOrder.forEachIndexed { pos, origIdx ->
                val optText = mcq.options.getOrNull(origIdx).orEmpty()
                val isCorrect = origIdx == 0
                val isSelected = selectedOrig == origIdx
                val bg: Color = when {
                    !answered -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                    isCorrect -> StudioSage.copy(alpha = 0.16f)
                    isSelected -> TerracottaSecondary.copy(alpha = 0.16f)
                    else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.2f)
                }
                val borderCol: Color = when {
                    !answered -> MaterialTheme.colorScheme.outline.copy(alpha = 0.22f)
                    isCorrect -> StudioSage
                    isSelected -> TerracottaSecondary
                    else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.14f)
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = bg,
                    border = BorderStroke(if (answered && (isCorrect || isSelected)) 1.5.dp else 1.dp, borderCol),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(enabled = !answered) { selectedOrig = origIdx }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = when {
                                answered && isCorrect -> "✓"
                                answered && isSelected -> "✗"
                                else -> "${'A' + pos}."
                            },
                            fontWeight = FontWeight.ExtraBold,
                            style = MaterialTheme.typography.labelMedium,
                            color = when {
                                answered && isCorrect -> StudioSage
                                answered && isSelected -> TerracottaSecondary
                                else -> MaterialTheme.colorScheme.primary
                            }
                        )
                        Text(optText, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                    }
                }
            }
            if (answered && mcq.explanation.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = StudioSage.copy(alpha = 0.1f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = mcq.explanation,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(9.dp)
                    )
                }
            }
            if (onSaveToQuiz != null) {
                OutlinedButton(
                    onClick = {
                        if (isSavedInQuiz && onRemoveSavedFromQuiz != null) onRemoveSavedFromQuiz()
                        else onSaveToQuiz()
                    },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth().testTag("ntpc_save_quiz_$qid")
                ) {
                    Icon(
                        imageVector = if (isSavedInQuiz) Icons.Default.CheckCircle else Icons.Default.AutoAwesome,
                        contentDescription = null,
                        tint = if (isSavedInQuiz) StudioSage else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (isSavedInQuiz) "Saved in Quiz · Remove" else "+ Save to Quiz (Permanent)",
                        color = if (isSavedInQuiz) StudioSage else MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}
