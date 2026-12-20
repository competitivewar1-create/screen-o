package com.example.ui.ssc

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.ssc.AiExplainCard
import com.example.ui.theme.StudioSage
import com.example.ui.theme.TerracottaSecondary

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
) {
    val activeCard = if (activeDepth == "deep") cachedDeep else cachedSimple
    val isLoading = if (activeDepth == "deep") isLoadingDeep else isLoadingSimple
    val hasAny = cachedSimple != null || cachedDeep != null || isLoadingSimple || isLoadingDeep || errorMsg != null
    val clipboard = LocalClipboardManager.current

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (!hasAny) {
            OutlinedButton(
                onClick = { onRequestExplain("simple", false) },
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.primary),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("ai_explain_btn_$qid")
            ) {
                Icon(Icons.Default.AutoAwesome, contentDescription = "AI Explain", modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("AI Tutor Explain (Trick + Options)", fontWeight = FontWeight.SemiBold)
            }
            return@Column
        }

        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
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
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Default.AutoAwesome,
                                contentDescription = "Gemini Tutor",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Column {
                            Text(
                                text = activeCard?.conceptTitle?.ifBlank { "AI Tutor Card" } ?: "AI Tutor Card",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            val diffLabel = activeCard?.difficulty.orEmpty()
                            if (diffLabel.isNotBlank()) {
                                val diffColor = when (diffLabel.lowercase()) {
                                    "easy" -> StudioSage
                                    "hard" -> TerracottaSecondary
                                    else -> MaterialTheme.colorScheme.primary
                                }
                                Text(
                                    text = buildString {
                                        append(diffLabel)
                                        if (!activeCard?.topicTag.isNullOrBlank()) append(" • ").append(activeCard?.topicTag)
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = diffColor,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (activeCard != null) {
                            IconButton(
                                onClick = {
                                    val copyText = buildString {
                                        appendLine(activeCard.conceptTitle)
                                        if (activeCard.oneLiner.isNotBlank()) appendLine(activeCard.oneLiner)
                                        if (activeCard.correctReason.isNotBlank()) appendLine(activeCard.correctReason)
                                        if (activeCard.memoryTrick.isNotBlank()) appendLine("Trick: ${activeCard.memoryTrick}")
                                        if (activeCard.examTrap.isNotBlank()) appendLine("Trap: ${activeCard.examTrap}")
                                    }
                                    clipboard.setText(AnnotatedString(copyText))
                                },
                                modifier = Modifier.testTag("ai_copy_$qid")
                            ) {
                                Icon(Icons.Default.ContentCopy, contentDescription = "Copy explanation", modifier = Modifier.size(18.dp))
                            }
                        }
                        IconButton(
                            onClick = { onRequestExplain(activeDepth, true) },
                            modifier = Modifier.testTag("ai_refresh_$qid")
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = "Regenerate explanation", modifier = Modifier.size(18.dp))
                        }
                    }
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    FilterChip(
                        selected = activeDepth != "deep",
                        onClick = { onRequestExplain("simple", false) },
                        label = { Text("Simple") },
                        modifier = Modifier.testTag("ai_depth_simple_$qid")
                    )
                    FilterChip(
                        selected = activeDepth == "deep",
                        onClick = { onRequestExplain("deep", false) },
                        label = { Text("Deep") },
                        modifier = Modifier.testTag("ai_depth_deep_$qid")
                    )
                }

                if (isLoading) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        Text(
                            text = if (activeDepth == "deep") "Deep breakdown ban raha hai..." else "Quick AI explanation ban raha hai...",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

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
                                Text("Retry")
                            }
                        }
                    }
                }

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

                    if (activeCard.correctReason.isNotBlank()) {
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
                                        MaterialTheme.colorScheme.surface.copy(alpha = 0.8f)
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
                                    Text("Exam Trap", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = TerracottaSecondary)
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
            }
        }
    }
}
