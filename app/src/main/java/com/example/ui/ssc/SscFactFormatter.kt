package com.example.ui.ssc

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Newspaper
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.StudioSage

/**
 * Structured representation of all book facts for a single question.
 * Zero facts are discarded — dense paragraphs are cleanly split into scannable
 * sections: Direct Answer, Key Facts bullets, Exam Points / Tricks, and Current Link.
 */
data class StructuredBookNotes(
    val directAnswer: String,
    val keyPoints: List<String>,
    val examNotes: List<String>,
    val trickNote: String,
    val currentLink: String,
    val secondaryText: String,
) {
    val totalExtraCount: Int
        get() = keyPoints.size + examNotes.size +
            (if (trickNote.isNotBlank()) 1 else 0) +
            (if (currentLink.isNotBlank()) 1 else 0)

    val hasExtraContent: Boolean
        get() = keyPoints.isNotEmpty() ||
            examNotes.isNotEmpty() ||
            trickNote.isNotBlank() ||
            currentLink.isNotBlank() ||
            secondaryText.isNotBlank()
}

object SscFactFormatter {

    private val examPinSplitRegex = Regex("📌\\s*(?:परीक्षा उपयोगी बिंदु|महत्वपूर्ण बिंदु|Exam Point|Key Point)?\\s*[:：]?\\s*")
    private val bulletSplitRegex = Regex("\\s*(?:\\n+|•|·|\\s\\|\\s|(?<=[।!?])\\s+|(?<=\\.)\\s+(?=[A-Z0-9\\u0900-\\u097F])|(?<=\\)|:|\\s)(?=\\d{1,2}\\.\\s+)|;\\s+)")
    private val topicBoilerplateRegex = Regex("^💻\\s*Topic:.*$", RegexOption.IGNORE_CASE)
    private val examNoteCueRegex = Regex(
        "^(?:याद रखने की ट्रिक|याद रखें|ध्यान रहे|ध्यान रखें|महत्वपूर्ण|परीक्षा में|अधिक सटीक|विवादित बिंदु|विशेष नोट|नोट|ट्रिक|Trick|Note|Tip|Remember|Important)\\s*[:：—–-]?\\s*",
        RegexOption.IGNORE_CASE
    )
    private val inlinePinRegex = Regex("^(?:📌\\s*)?(?:परीक्षा उपयोगी बिंदु|महत्वपूर्ण बिंदु)\\s*[:：]\\s*")
    private val leadingCorrectAnswerRegex = Regex("^(?:सही उत्तर|Correct Answer)\\s*[:：]\\s*", RegexOption.IGNORE_CASE)

    fun format(
        explanation: String,
        detail: String,
        extra: String,
        correctAnswer: String,
        smartHook: String = "",
        currentLink: String = "",
        secondaryExplanation: String? = null,
    ): StructuredBookNotes {
        val rawExp = explanation.trim()
        val dedupedDetail = dedupeExplanationDetail(rawExp, detail)
        val dedupedExtra = dedupeExplanationExtra(extra, rawExp, dedupedDetail)

        // Direct 1-line summary — concise, stripping redundant "सही उत्तर:" if obvious
        val direct = rawExp.ifBlank {
            if (correctAnswer.isNotBlank()) correctAnswer else ""
        }.let { s ->
            val stripped = s.replace(leadingCorrectAnswerRegex, "").trim()
            if (stripped.isNotBlank() && correctAnswer.isNotBlank() && normExpText(stripped) == normExpText(correctAnswer)) {
                correctAnswer
            } else {
                s
            }
        }

        val seenNorm = LinkedHashSet<String>()
        if (direct.isNotBlank()) seenNorm.add(normExpText(direct))
        if (correctAnswer.isNotBlank()) seenNorm.add(normExpText(correctAnswer))

        val keyPoints = ArrayList<String>()
        val examNotes = ArrayList<String>()

        fun addUnique(target: MutableList<String>, rawChunk: String) {
            var c = rawChunk
                .replace(Regex("^[•·\\-*–—]+\\s*"), "")
                .replace(inlinePinRegex, "")
                .trim()
                .trimEnd('|', ';')
                .trim()
            if (c.length < 3) return
            if (topicBoilerplateRegex.matches(c)) return
            // Skip pure "In '...', the correct answer is '...'" fluff when direct answer is already shown
            if (c.startsWith("In '", ignoreCase = true) && c.contains("the correct answer is", ignoreCase = true) && direct.isNotBlank()) {
                return
            }
            val n = normExpText(c)
            if (n.isEmpty()) return
            if (n.length >= 12 && seenNorm.any { it == n || (it.length > 24 && it.contains(n)) }) return
            if (n.length >= 12) seenNorm.add(n)
            target.add(c)
        }

        // Split detail at explicit 📌 exam-point markers first so they land cleanly in Exam Points
        if (dedupedDetail.isNotBlank()) {
            val pinSections = dedupedDetail.split(examPinSplitRegex)
            val mainBody = pinSections.firstOrNull().orEmpty()
            val pinnedTail = pinSections.drop(1)

            for (chunk in splitIntoReadableChunks(mainBody)) {
                if (examNoteCueRegex.containsMatchIn(chunk)) {
                    addUnique(examNotes, chunk)
                } else {
                    addUnique(keyPoints, chunk)
                }
            }
            for (pinBlock in pinnedTail) {
                for (chunk in splitIntoReadableChunks(pinBlock)) {
                    addUnique(examNotes, chunk)
                }
            }
        }

        // Extra (x) goes cleanly into exam notes or trick — never dumped into raw paragraph
        val trickFromExtra = if (dedupedExtra.isNotBlank()) {
            val extraChunks = splitIntoReadableChunks(dedupedExtra)
            if (extraChunks.size == 1) {
                extraChunks.first()
            } else {
                extraChunks.forEach { addUnique(examNotes, it) }
                ""
            }
        } else {
            ""
        }

        val finalTrick = when {
            trickFromExtra.isNotBlank() && normExpText(trickFromExtra) !in seenNorm -> trickFromExtra
            smartHook.isNotBlank() -> smartHook.trim()
            else -> ""
        }

        return StructuredBookNotes(
            directAnswer = direct,
            keyPoints = keyPoints,
            examNotes = examNotes,
            trickNote = finalTrick,
            currentLink = currentLink.trim(),
            secondaryText = secondaryExplanation?.trim().orEmpty(),
        )
    }

    private fun splitIntoReadableChunks(raw: String): List<String> {
        val text = raw.trim()
        if (text.isEmpty()) return emptyList()

        // First split cleanly on explicit structural separators (bullets, pipes, newlines, numbered items, sentences)
        val initial = text.split(bulletSplitRegex)
            .map { it.trim() }
            .filter { it.length >= 2 }

        // Further break any very long single block (> 140 chars) at Hindi/English clauses if possible
        val refined = ArrayList<String>(initial.size)
        for (part in initial) {
            if (part.length > 150 && part.contains(" | ")) {
                part.split(" | ").map(String::trim).filter(String::isNotBlank).forEach(refined::add)
            } else {
                refined.add(part)
            }
        }
        return refined
    }
}

/**
 * Renders structured book facts with generous spacing, crisp bullet dots,
 * golden Exam Point / Trick callouts, and isolated 2025–26 Current Link chips.
 * Used identically across Chapter Notes, Flashcards, Practice Solutions, and Explain Panels.
 */
@Composable
fun StructuredBookNotesView(
    notes: StructuredBookNotes,
    modifier: Modifier = Modifier,
    showDirectSummary: Boolean = true,
    bodyFontSize: TextUnit = 13.sp,
    accentColor: Color = MaterialTheme.colorScheme.primary,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(9.dp),
    ) {
        if (showDirectSummary && notes.directAnswer.isNotBlank()) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = StudioSage.copy(alpha = 0.10f),
                border = BorderStroke(1.dp, StudioSage.copy(alpha = 0.24f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 9.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Icon(
                        imageVector = Icons.Default.Bolt,
                        contentDescription = null,
                        tint = StudioSage,
                        modifier = Modifier.padding(top = 2.dp).size(15.dp),
                    )
                    Text(
                        text = notes.directAnswer,
                        fontSize = bodyFontSize,
                        lineHeight = (bodyFontSize.value + 5f).sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        if (notes.keyPoints.isNotEmpty()) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = "KEY BOOK FACTS (${notes.keyPoints.size})",
                    style = MaterialTheme.typography.labelSmall,
                    letterSpacing = 0.7.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = accentColor,
                )
                notes.keyPoints.forEach { fact ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(9.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Box(
                            modifier = Modifier
                                .padding(top = 7.dp)
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(accentColor.copy(alpha = 0.85f))
                        )
                        Text(
                            text = fact,
                            fontSize = bodyFontSize,
                            lineHeight = (bodyFontSize.value + 5f).sp,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.92f),
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }

        if (notes.examNotes.isNotEmpty()) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = Color(0xFFF59E0B).copy(alpha = 0.09f),
                border = BorderStroke(1.dp, Color(0xFFF59E0B).copy(alpha = 0.28f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(11.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.PushPin,
                            contentDescription = null,
                            tint = Color(0xFFD97706),
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = "EXAM POINTS & NOTES",
                            style = MaterialTheme.typography.labelSmall,
                            letterSpacing = 0.6.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color(0xFFB45309),
                        )
                    }
                    notes.examNotes.forEach { pt ->
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            Text(
                                text = "•",
                                fontWeight = FontWeight.ExtraBold,
                                color = Color(0xFFD97706),
                                fontSize = bodyFontSize,
                            )
                            Text(
                                text = pt,
                                fontSize = bodyFontSize,
                                lineHeight = (bodyFontSize.value + 5f).sp,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.92f),
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
        }

        if (notes.trickNote.isNotBlank()) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.22f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Icon(
                        imageVector = Icons.Default.Lightbulb,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.padding(top = 1.dp).size(16.dp),
                    )
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Memory Trick / Hook",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.secondary,
                        )
                        Text(
                            text = notes.trickNote,
                            fontSize = (bodyFontSize.value - 0.5f).sp,
                            lineHeight = (bodyFontSize.value + 4.5f).sp,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        }

        if (notes.currentLink.isNotBlank()) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = Color(0xFF0284C7).copy(alpha = 0.09f),
                border = BorderStroke(1.dp, Color(0xFF0284C7).copy(alpha = 0.28f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Icon(
                        imageVector = Icons.Default.Newspaper,
                        contentDescription = null,
                        tint = Color(0xFF0284C7),
                        modifier = Modifier.padding(top = 1.dp).size(15.dp),
                    )
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Current Affairs Link (2025–26)",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color(0xFF0369A1),
                        )
                        Text(
                            text = notes.currentLink,
                            fontSize = (bodyFontSize.value - 0.5f).sp,
                            lineHeight = (bodyFontSize.value + 4.5f).sp,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        }

        if (notes.secondaryText.isNotBlank()) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = notes.secondaryText,
                    fontSize = (bodyFontSize.value - 0.5f).sp,
                    lineHeight = (bodyFontSize.value + 4.5f).sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(10.dp),
                )
            }
        }
    }
}
