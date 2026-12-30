package com.example.ui.safar

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.ssc.AiExplainCard

/**
 * Returns true when a question only carries the auto-generated answer stub
 * (e.g. "✓ सटीक उत्तर: ... (प्रमुख भिन्न विकल्प: ...)") instead of a real explanation.
 */
fun isStubExplanation(text: String?): Boolean {
    val t = text?.trim().orEmpty()
    if (t.isEmpty()) return true
    if (t.startsWith("✓ सटीक उत्तर") || t.contains("प्रमुख भिन्न विकल्प")) return true
    return t.length < 40
}

/**
 * Compact, high-readability Hindi explanation + related exam facts card.
 */
@Composable
fun SafarAiExplainCardView(
    aiCard: AiExplainCard?,
    isLoading: Boolean,
    error: String?,
    onRequestExplain: () -> Unit,
    onRequestDeep: (() -> Unit)? = null,
    tagPrefix: String = "ai_exp",
    hasPreloadedExplanation: Boolean = false,
) {
    val zoom = LocalSafarZoom.current

    when {
        aiCard != null -> {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = SafarColors.SelBg,
                border = BorderStroke(1.dp, SafarColors.Accent.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "क्यों सही है? (AI व्याख्या)",
                            color = SafarColors.Accent,
                            fontSize = (13f * zoom).sp,
                            fontWeight = FontWeight.Black,
                        )
                        if (onRequestDeep != null && aiCard.depth != "deep" && !isLoading) {
                            SafarToolPill(
                                label = "Deep + Facts",
                                onClick = onRequestDeep,
                                tag = "${tagPrefix}_deep_btn",
                            )
                        }
                    }

                    val reason = aiCard.correctReason.ifBlank { aiCard.oneLiner }
                    if (reason.isNotBlank()) {
                        Text(
                            text = reason,
                            color = SafarColors.Ink,
                            fontSize = (14.8f * zoom).sp,
                            lineHeight = (22f * zoom).sp,
                            fontWeight = FontWeight.Medium,
                        )
                    }

                    if (aiCard.bonusFacts.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "संबंधित तथ्य (Related Facts):",
                                color = SafarColors.Accent,
                                fontSize = (13f * zoom).sp,
                                fontWeight = FontWeight.ExtraBold,
                            )
                            aiCard.bonusFacts.forEach { fact ->
                                Text(
                                    text = "• $fact",
                                    color = SafarColors.Ink.copy(alpha = 0.92f),
                                    fontSize = (14f * zoom).sp,
                                    lineHeight = (20.5f * zoom).sp,
                                )
                            }
                        }
                    }

                    if (aiCard.memoryTrick.isNotBlank()) {
                        Text(
                            text = "ट्रिक: ${aiCard.memoryTrick}",
                            color = SafarColors.OkOutline,
                            fontSize = (13.6f * zoom).sp,
                            lineHeight = (19.5f * zoom).sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }

                    if (aiCard.examTrap.isNotBlank()) {
                        Text(
                            text = "ध्यान दें (Exam Trap): ${aiCard.examTrap}",
                            color = SafarColors.BadOutline,
                            fontSize = (13.4f * zoom).sp,
                            lineHeight = (19f * zoom).sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }

                    if (isLoading) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(14.dp),
                                strokeWidth = 2.dp,
                                color = SafarColors.Accent,
                            )
                            Text(
                                text = "Updating deeper facts…",
                                color = SafarColors.Muted,
                                fontSize = 12.sp,
                            )
                        }
                    }
                }
            }
        }

        isLoading -> {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = SafarColors.SelBg,
                border = BorderStroke(1.dp, SafarColors.Accent.copy(alpha = 0.3f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = SafarColors.Accent,
                    )
                    Text(
                        text = "हिंदी व्याख्या और संबंधित तथ्य बन रहे हैं…",
                        color = SafarColors.Accent,
                        fontSize = (13.5f * zoom).sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }

        !error.isNullOrBlank() -> {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "AI व्याख्या अभी नहीं मिली",
                    color = SafarColors.BadOutline,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f).padding(end = 8.dp),
                )
                SafarToolPill(
                    label = "Retry AI",
                    highlight = true,
                    onClick = onRequestExplain,
                    tag = "${tagPrefix}_retry_btn",
                )
            }
        }

        else -> {
            SafarToolPill(
                label = if (hasPreloadedExplanation) "Deep + Facts (AI)" else "हिंदी व्याख्या + Facts (AI)",
                highlight = !hasPreloadedExplanation,
                onClick = onRequestExplain,
                tag = "${tagPrefix}_load_btn",
            )
        }
    }
}
